package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** SamHouse/46 dropEgg: 800 ms flight followed by the persistent broken egg. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SamSnackEgg {
    private static final ModelResourceLocation EGG = model("block/utility/incubator_egg");
    private static final ModelResourceLocation BROKEN = model("event/sam_four_hearts/smashed_egg");
    private static Vec3 origin;
    private static int started;
    private static boolean landed;

    private SamSnackEgg() {}
    private static ModelResourceLocation model(String path) {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path), "standalone");
    }

    public static void drop(Vec3 position) {
        origin = position;
        started = EventPlayer.get().presentationTick();
        landed = false;
    }

    public static void clear() { origin = null; }

    private static boolean active() {
        var scene = EventPlayer.get();
        if (!scene.isRunning() || !"sam_house_four_hearts".equals(scene.currentEvent().id())) clear();
        return origin != null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!active() || landed || EventPlayer.get().presentationTick() - started < 16) return;
        landed = true;
        var level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(origin.x, origin.y, origin.z,
                ModSounds.SLIMEDEAD.get(), SoundSource.NEUTRAL, 1, 1, false);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !active()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double age = Math.max(0, EventPlayer.get().presentationTick() - started
                + event.getPartialTick().getGameTimeDeltaPartialTick(false));
        var offset = origin.subtract(event.getCamera().getPosition());
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(offset.x, offset.y + .025, offset.z);
        if (age < 16) {
            pose.translate(0, Math.max(.2, 1.08 + .22 * age - .018 * age * age), 0);
            pose.mulPose(Axis.ZP.rotationDegrees((float)age * 22.5F));
            pose.translate(-.5, -28.5 / 16, -.5);
        } else pose.translate(-.5, 0, -.5);
        var buffers = mc.renderBuffers().bufferSource();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), Blocks.AIR.defaultBlockState(),
                mc.getModelManager().getModel(age < 16 ? EGG : BROKEN), 1, 1, 1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(origin).above()),
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) { event.register(BROKEN); }
    }
}
