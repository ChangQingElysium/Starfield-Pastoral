package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** Junimo cage and departing outline from WizardHouse/112's temporary sprites. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class WizardSpell implements EventCommand {
    private static final RenderType LIGHT = RenderType.entityTranslucentEmissive(SdvItemGrabArt.CURSORS);
    private static WizardSpell active;
    private final boolean departing;
    private Entity owner;
    private Vec3 origin;
    private int startTick;

    public WizardSpell(boolean departing) { this.departing = departing; }

    @Override public void start(EventPlayer scene) {
        owner = scene.getSceneEntity(departing ? "wizard" : "cage_junimo");
        if (owner == null) return;
        origin = owner.position();
        startTick = scene.presentationTick();
        active = this;
    }
    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (active == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var scene = EventPlayer.get();
        var spell = active;
        if (!scene.isRunning() || !"wizard_e112".equals(scene.currentEvent().id())
                || (!spell.departing && scene.getSceneEntity("cage_junimo") != spell.owner)) {
            active = null;
            return;
        }
        float age = scene.presentationTick() - spell.startTick + event.getPartialTick();
        float size = 1 - age * .015F;
        if (spell.departing && size <= 0) {
            active = null;
            return;
        }
        var stack = event.getPoseStack();
        Vec3 pos = spell.origin.subtract(event.getCamera().getPosition());
        stack.pushPose();
        stack.translate(pos.x, pos.y, pos.z);
        stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
        if (spell.departing) {
            float frames = age * 3;
            stack.translate((2 * frames + .05F * frames * frames) / 64, .9 + frames / 32, 0);
            stack.scale(size, size, size);
            sprite(stack, 387, 1965, 16, 31, 1, 1.94F);
        } else {
            stack.translate(0, .45, -.43);
            sprite(stack, 325 + (int)(age / 1.2F) % 3 * 18, 1977, 18, 19, 1.12F, 1.19F);
            for (int i = 0; i < 4; i++) {
                int delay = i == 0 ? 0 : i * 4 + 1;
                if (age < delay) continue;
                float wave = .375F * (float)Math.sin((age - delay) * Math.PI / 20);
                stack.pushPose();
                stack.translate((i % 2 == 0 ? -.52 : .52) + (i == 0 || i == 3 ? wave : -wave),
                        (i < 2 ? .46 : -.34) - wave, .65);
                sprite(stack, 379, 1991, 5, 5, .31F, .31F);
                stack.popPose();
            }
        }
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch(LIGHT);
        stack.popPose();
    }

    private static void sprite(PoseStack stack, int u, int v, int w, int h, float width, float height) {
        var vertices = Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(LIGHT);
        for (int i = 0; i < 4; i++) {
            int right = i >= 2 ? 1 : 0, bottom = i == 1 || i == 2 ? 1 : 0;
            PortVertex.of(vertices).addVertex(stack.last(), (right - .5F) * width, (.5F - bottom) * height, 0)
                    .setColor(-1).setUv((u + right * w) / 704F, (v + bottom * h) / 2256F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(stack.last(), 0, 0, 1).endVertex();
        }
    }
}
