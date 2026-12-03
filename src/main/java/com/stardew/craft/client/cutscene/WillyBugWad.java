package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.fishpond.ClientFishPondFishRenderer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Event.specificTemporarySprite("WillyWad"), fitted to the beach's actual waterline. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WillyBugWad implements EventCommand {
    private static final ModelResourceLocation WAD = new ModelResourceLocation(new ResourceLocation("stardewcraft:event/willy/bug_wad"), "standalone");
    private static final BlockPos[] SPLASHES = {new BlockPos(85, 59, 132), new BlockPos(84, 59, 133), new BlockPos(86, 59, 133)};
    private static final int[] SPLASH_TICKS = {16, 14, 17};
    private static long started = -1;
    private static ItemStack herring = ItemStack.EMPTY;

    @Override public void start(EventPlayer player) {
        started = Minecraft.getInstance().level.getGameTime();
        herring = ModItems.HERRING.get().getDefaultInstance();
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    public static void clear() {
        started = -1;
        herring = ItemStack.EMPTY;
    }

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) { event.register(WAD); }
    }

    @SubscribeEvent public static void water(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (started < 0 || level == null || Minecraft.getInstance().isPaused()) return;
        long elapsed = level.getGameTime() - started;
        for (int i = 0; i < SPLASHES.length; i++) {
            if (Math.floorMod(elapsed, SPLASH_TICKS[i]) != 0) continue;
            var pos = SPLASHES[i];
            var fluid = level.getFluidState(pos);
            if (fluid.isEmpty()) continue;
            double x = pos.getX() + .5, y = pos.getY() + fluid.getHeight(level, pos), z = pos.getZ() + .5;
            level.addParticle(ParticleTypes.FISHING, x, y, z, .008, 0, -.008);
            for (int n = 0; n < 4; n++) level.addParticle(ParticleTypes.SPLASH, x + (level.random.nextDouble() - .5) * .36,
                    y + .03, z + (level.random.nextDouble() - .5) * .36, 0, .07, 0);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (started < 0 || mc.level == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        double age = mc.level.getGameTime() - started + event.getPartialTick();
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var sheet = Sheets.cutoutBlockSheet();
        int light = LevelRenderer.getLightColor(mc.level, new BlockPos(84, 60, 129));
        pose.pushPose();
        pose.translate(84.5-camera.x, 60.09-camera.y, 129.0-camera.z);
        double pulse = Math.sin(age * Math.PI / 8);
        pose.scale((float)(1.02 - .035*pulse), (float)(.92 + .06*pulse), (float)(1.02 - .02*pulse));
        pose.mulPose(Axis.ZP.rotationDegrees((float)(2.4 * pulse)));
        pose.translate(-.5, 0, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(sheet), null,
                mc.getModelManager().getModel(WAD), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        crate(pose, buffers, camera, 87.47, 130.20, -12, age / 10.0, light);
        crate(pose, buffers, camera, 88.44, 129.22, 14, age / 10.2, light);
        buffers.endBatch(sheet);
    }

    private static void crate(PoseStack pose, MultiBufferSource buffers, Vec3 camera, double x, double z,
                              float yaw, double phase, int light) {
        pose.pushPose();
        pose.translate(x-camera.x, 60-camera.y, z-camera.z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(.70f, .88f, .78f);
        pose.translate(-1, 0, -.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.FISH_MARKET_CRATE.get().defaultBlockState(),
                pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.translate(1, .43, .52);
        double kick = Math.max(0, Math.sin(phase * Math.PI * 2 / 3));
        pose.translate(0, .07 * kick, 0);
        ClientFishPondFishRenderer.renderFish(herring, pose, buffers, null, light, 8, (float)(5 + kick * 16),
                (float)(58 - kick * 13), .91f);
        pose.popPose();
    }
}
