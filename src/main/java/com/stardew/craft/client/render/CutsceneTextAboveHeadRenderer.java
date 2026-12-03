package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.stardew.craft.client.font.StardewFonts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class CutsceneTextAboveHeadRenderer {
    private static final ResourceLocation LEFT = new ResourceLocation(StardewCraft.MODID, "textures/gui/cutscene/text_above_head_left.png");
    private static final ResourceLocation MID = new ResourceLocation(StardewCraft.MODID, "textures/gui/cutscene/text_above_head_mid.png");
    private static final ResourceLocation RIGHT = new ResourceLocation(StardewCraft.MODID, "textures/gui/cutscene/text_above_head_right.png");
    private static final ResourceLocation TAIL = new ResourceLocation(StardewCraft.MODID, "textures/gui/cutscene/text_above_head_tail.png");

    private static final ResourceLocation HEART_FONT = new ResourceLocation(StardewCraft.MODID, "speech_heart");
    private static final int TEXT_COLOR = 0x4B2A12;
    private static final float WORLD_SCALE = 0.0125F;
    private static final float TEXT_SCALE = 1.4F;
    private static final int MAX_LINE_WIDTH = 160;
    private static final Map<Integer, Bubble> BUBBLES = new LinkedHashMap<>();

    private CutsceneTextAboveHeadRenderer() {
    }

    public static void show(int entityId, String text, int durationTicks, double offsetY) {
        BUBBLES.put(entityId, new Bubble(Component.literal(text), Math.max(1, durationTicks), offsetY));
    }

    public static void showTimed(int entityId, String text, int durationTicks) {
        showTimed(entityId, text, durationTicks, 0);
    }

    public static void showTimed(int entityId, String text, int durationTicks, double offsetY) {
        showTimed(entityId, Component.literal(text), durationTicks, offsetY);
    }

    public static void showTimed(int entityId, Component text, int durationTicks, double offsetY) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Bubble bubble = new Bubble(speechText(text), durationTicks, offsetY);
        bubble.startedIn = level;
        bubble.startTick = level.getGameTime();
        BUBBLES.put(entityId, bubble);
    }

    // SpriteText.drawString uses the Latin sheet and the original icon colors for both heart markers.
    static Component speechText(Component text) {
        var result = Component.empty();
        text.visit((style, part) -> {
            int start = 0;
            for (int i = 0; i < part.length(); i++) {
                if (part.charAt(i) != '<' && part.charAt(i) != '♡') continue;
                if (i > start) result.append(Component.literal(part.substring(start, i)).withStyle(style));
                result.append(Component.literal("♥").withStyle(style.withFont(HEART_FONT).withColor(0xFFFFFF)));
                start = i + 1;
            }
            if (start < part.length()) result.append(Component.literal(part.substring(start)).withStyle(style));
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    public static void tick(int entityId) {
        Bubble bubble = BUBBLES.get(entityId);
        if (bubble == null) {
            return;
        }
        bubble.elapsed++;
        int remaining = bubble.durationTicks - bubble.elapsed;
        if (remaining > 10) {
            bubble.alpha = Math.min(1.0F, bubble.alpha + 0.1F);
        } else {
            bubble.alpha = Math.max(0.0F, bubble.alpha - 0.04F);
        }
    }

    public static void hide(int entityId) {
        BUBBLES.remove(entityId);
    }

    public static void clear() {
        BUBBLES.clear();
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        if (BUBBLES.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            BUBBLES.clear();
            return;
        }

        Vec3 cameraPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick();

        for (var iterator = BUBBLES.entrySet().iterator(); iterator.hasNext();) {
            Map.Entry<Integer, Bubble> entry = iterator.next();
            Entity entity = level.getEntity(entry.getKey());
            Bubble bubble = entry.getValue();
            if (bubble.startedIn != null) {
                long age = level.getGameTime() - bubble.startTick;
                if (level != bubble.startedIn || age < 0 || age >= bubble.durationTicks) {
                    iterator.remove();
                    continue;
                }
                // Door traversal can precede delivery of the NPC tracking packet.
                if (entity == null) continue;
                bubble.alpha = Math.min(1f, Math.min((age + partial) / 4f, (bubble.durationTicks - age) / 6f));
            }
            if (entity == null || entity.isRemoved() || bubble.elapsed >= bubble.durationTicks) {
                iterator.remove();
                continue;
            }

            double x = Mth.lerp(partial, entity.xOld, entity.getX());
            double y = Mth.lerp(partial, entity.yOld, entity.getY()) + entity.getBbHeight() + 0.55D + bubble.offsetY;
            double z = Mth.lerp(partial, entity.zOld, entity.getZ());

            poseStack.pushPose();
            poseStack.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
            poseStack.mulPose(PortCamera.rotation(event.getCamera()));
            poseStack.scale(WORLD_SCALE, -WORLD_SCALE, WORLD_SCALE);
            renderBubble(poseStack, buffer, bubble.text, bubble.alpha);
            poseStack.popPose();
        }

        buffer.endBatch();
    }

    public static void renderBubble(PoseStack poseStack, MultiBufferSource.BufferSource buffer, Component line, float opacity) {
        int alpha = Math.round(255 * Mth.clamp(opacity, 0.0F, 1.0F));
        if (alpha < 4) return;
        Font font = StardewFonts.spriteTextColored();
        List<FormattedCharSequence> lines = font.split(line, MAX_LINE_WIDTH);
        if (lines.isEmpty()) return;
        int widest = 0;
        for (var row : lines) widest = Math.max(widest, font.width(row));
        float halfMiddle = Math.max(6, (float) Math.ceil(widest * TEXT_SCALE / 2));
        int rowHeight = StardewFonts.lineHeight(font);
        float textHeight = lines.size() * rowHeight * TEXT_SCALE;
        float height = Math.max(34, textHeight + 10);
        float bottom = 11;
        float top = bottom - height;
        drawEnd(poseStack, buffer, LEFT, -halfMiddle - 14, top, bottom, alpha);
        drawEnd(poseStack, buffer, RIGHT, halfMiddle, top, bottom, alpha);
        // The pointer replaces the central six source pixels of the bottom outline.
        drawSprite(poseStack, buffer, MID, -halfMiddle, top, 2 * halfMiddle, 2, 0, 1 / 17f, alpha);
        drawSprite(poseStack, buffer, MID, -halfMiddle, top + 2, 2 * halfMiddle, height - 4, 1 / 17f, 16 / 17f, alpha);
        if (halfMiddle > 6) {
            drawSprite(poseStack, buffer, MID, -halfMiddle, bottom - 2, halfMiddle - 6, 2, 16 / 17f, 1, alpha);
            drawSprite(poseStack, buffer, MID, 6, bottom - 2, halfMiddle - 6, 2, 16 / 17f, 1, alpha);
        }
        drawSprite(poseStack, buffer, TAIL, -6, bottom - 2, 12, 10, 0, 1, alpha);
        buffer.endBatch();

        poseStack.pushPose();
        poseStack.translate(0, top + (height - textHeight) / 2, 0.01F);
        poseStack.scale(TEXT_SCALE, TEXT_SCALE, 1);
        float y = 0;
        for (var row : lines) {
            font.drawInBatch(row, -font.width(row) / 2f, y, (alpha << 24) | TEXT_COLOR,
                    false, poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            y += rowHeight;
        }
        poseStack.popPose();
    }

    private static void drawEnd(PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                                ResourceLocation texture, float x, float top, float bottom, int alpha) {
        // Keep the original rounded corners at two world-render units per sprite pixel.
        drawSprite(poseStack, buffer, texture, x, top, 14, 12, 0, 6 / 17f, alpha);
        drawSprite(poseStack, buffer, texture, x, top + 12, 14, bottom - top - 24, 6 / 17f, 11 / 17f, alpha);
        drawSprite(poseStack, buffer, texture, x, bottom - 12, 14, 12, 11 / 17f, 1, alpha);
    }

    private static void drawSprite(PoseStack poseStack, MultiBufferSource.BufferSource buffer, ResourceLocation texture,
                                   float x, float y, float width, float height, float v0, float v1, int alpha) {
        if (alpha <= 0) {
            return;
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(texture));
        Matrix4f matrix = poseStack.last().pose();
        PortVertex.of(consumer).addVertex(matrix, x, y, 0.0F).setColor(255, 255, 255, alpha).setUv(0.0F, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(0, 0, 1).endVertex();
        PortVertex.of(consumer).addVertex(matrix, x, y + height, 0.0F).setColor(255, 255, 255, alpha).setUv(0.0F, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(0, 0, 1).endVertex();
        PortVertex.of(consumer).addVertex(matrix, x + width, y + height, 0.0F).setColor(255, 255, 255, alpha).setUv(1.0F, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(0, 0, 1).endVertex();
        PortVertex.of(consumer).addVertex(matrix, x + width, y, 0.0F).setColor(255, 255, 255, alpha).setUv(1.0F, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(0, 0, 1).endVertex();
    }

    private static final class Bubble {
        private final Component text;
        private final int durationTicks;
        private final double offsetY;
        private ClientLevel startedIn;
        private long startTick;
        private int elapsed;
        private float alpha;

        private Bubble(Component text, int durationTicks, double offsetY) {
            this.text = text;
            this.durationTicks = durationTicks;
            this.offsetY = offsetY;
        }
    }
}
