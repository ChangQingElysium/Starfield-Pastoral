package com.stardew.craft.client.cutscene;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class JasGiftScene {
    private static final ModelResourceLocation SLIPPERS = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "event/shane/bunny_jewel_slippers"));
    private static Vec3 gift;
    private static int opened;

    private JasGiftScene() {}

    public record Cue(String state, double x, double y, double z) implements EventCommand {
        @Override public void start(EventPlayer player) {
            switch (state) {
                case "place" -> { gift = new Vec3(x, y, z); opened = -1; }
                case "open" -> {
                    opened = player.presentationTick();
                    var level = Minecraft.getInstance().level;
                    if (level != null && gift != null) {
                        for (int i = 0; i < 5; i++) {
                            double angle = 2 * Math.PI * i / 5;
                            level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                                    gift.x + Math.cos(angle) * .33, gift.y + .57, gift.z + Math.sin(angle) * .24,
                                    0, .012 + .004 * i, 0);
                        }
                    }
                }
                case "clear" -> gift = null;
                default -> throw new IllegalArgumentException("Unknown Jas gift state " + state);
            }
        }
        @Override public void tick(EventPlayer player) {}
        @Override public boolean isComplete() { return true; }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var story = EventPlayer.get();
        if (gift == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                || !story.isRunning() || !"shane_ranch_slippers".equals(story.currentEvent().id())
                || story.getActor("jas") == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var offset = gift.subtract(event.getCamera().getPosition());
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(gift));
        float elapsed = opened < 0 ? 0 : story.presentationTick() - opened
                + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        stack.pushPose();
        stack.scale(.84f, .84f, .84f);
        stack.translate(-.5, 0, -.5);
        GeorgeGiftParcels.drawRed(Mth.clamp(elapsed / 12f, 0, 1), stack, buffers, light);
        stack.popPose();
        if (elapsed >= 10 && elapsed < 40) {
            double rise = Mth.smoothstep(Mth.clamp((elapsed - 10) / 22f, 0, 1));
            stack.translate(0, .31 + .65 * rise, 0);
            stack.scale(.60f, .60f, .60f);
            stack.translate(-.5, 0, -.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                    null, mc.getModelManager().getModel(SLIPPERS), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        }
        stack.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }
}
