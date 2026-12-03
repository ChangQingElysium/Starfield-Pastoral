package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class WillyDockIndicators {
    private static final RenderType ICON = RenderType.entityCutoutNoCull(new ResourceLocation(
            "stardewcraft", "textures/misc/willy_dock_repair.png"));
    private static int mask;
    private static java.lang.ref.WeakReference<ClientLevel> source = new java.lang.ref.WeakReference<>(null);
    private static long expires;
    private WillyDockIndicators() {}
    static void update(int missing) {
        var level = Minecraft.getInstance().level;
        source = new java.lang.ref.WeakReference<>(level);
        mask = missing;
        expires = level == null ? 0 : level.getGameTime() + 30;
    }

    public static boolean drawHint(net.minecraft.client.gui.GuiGraphics graphics) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || mc.options.hideGui
                || com.stardew.craft.cutscene.runtime.EventPlayer.get().isRunning()
                || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return false;
        var pos = hit.getBlockPos();
        String key;
        if (WillyDockRooms.door(mc.level, pos)) {
            key = mc.player.getZ() < WillyDockRooms.DOOR.getZ() + .5 ? "stardewcraft.portal.hint.exit"
                    : com.stardew.craft.client.ClientPlayerDataCache.hasMailFlag(WillyInvitation.LETTER)
                    ? "stardewcraft.portal.hint.enter" : "stardewcraft.portal.hint.locked";
        } else {
            if (source.get() != mc.level || mc.level.getGameTime() > expires) return false;
            var part = WillyDockService.partAt(mc.level, pos);
            if (part == null) return false;
            if ((mask & part.bit) != 0) key = "message.stardewcraft.willy_dock." + part.key + "_hint";
            else if ((mask & 8) != 0 && part == WillyDockService.Part.MACHINE) key = "stardewcraft.portal.hint.buy_ticket";
            else return false;
        }
        com.stardew.craft.client.hud.InteractionHintHud.render(graphics, com.stardew.craft.client.font.StardewFonts.small(),
                net.minecraft.network.chat.Component.translatable(key), net.minecraft.network.chat.Component.empty(), 0xe1bc68, 1);
        return true;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        var level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mask == 0 || source.get() != level
                || level == null || level.getGameTime() > expires
                || com.stardew.craft.cutscene.runtime.EventPlayer.get().isRunning()) return;
        double bob = .09 * Math.sin((level.getGameTime() + event.getPartialTick()) * .20);
        var buf = Minecraft.getInstance().renderBuffers().bufferSource();
        var ps = event.getPoseStack();
        var cam = event.getCamera().getPosition();
        for (var part : WillyDockService.Part.values()) {
            if ((part.bit & mask) == 0) continue;
            BlockPos pos = switch (part) {
                case HULL -> WillyDockService.HULL;
                case MACHINE -> WillyDockService.MACHINE;
                case ANCHOR -> WillyDockService.ANCHOR;
            };
            if (!pos.closerToCenterThan(cam, 24)) continue;
            ps.pushPose();
            ps.translate(pos.getX() + .5 - cam.x, pos.getY() + (part == WillyDockService.Part.MACHINE ? 2.35 : 1.35) + bob - cam.y,
                    pos.getZ() + .5 - cam.z);
            ps.mulPose(PortCamera.rotation(event.getCamera()));
            var pose = ps.last().pose();
            var vertices = buf.getBuffer(ICON);
            vertex(vertices, pose, -.09375F, .25F, 0, 0);
            vertex(vertices, pose, .09375F, .25F, 1, 0);
            vertex(vertices, pose, .09375F, -.25F, 1, 1);
            vertex(vertices, pose, -.09375F, -.25F, 0, 1);
            ps.popPose();
        }
        buf.endBatch(ICON);
    }

    private static void vertex(VertexConsumer v, Matrix4f pose, float x, float y, int u, int t) {
        PortVertex.of(v).addVertex(pose, x, y, 0).setColor(-1).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xf000f0).setNormal(0, 0, 1).endVertex();
    }
}
