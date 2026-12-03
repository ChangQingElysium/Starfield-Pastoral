package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;

import com.stardew.craft.port.PortVertex;
public final class EmilyCampingFire {
    // Woods (27,14) is the sprite's top left. The 29-pixel bed extends to its east.
    private static final Vec3 CENTRE = new Vec3(-228.09375, 68, 19.96875);
    private static final ModelResourceLocation HEARTH = new ModelResourceLocation(
            new ResourceLocation(StardewCraft.MODID, "event/emily_camp/hearth"), "standalone");
    private static final RenderType FLAME = RenderType.entityCutoutNoCull(
            new ResourceLocation(StardewCraft.MODID, "textures/event/emily_camp/flame.png"));
    private static FireLoop loop;

    private EmilyCampingFire() {}

    static void start(EventPlayer story) {
        clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        loop = new FireLoop(story, mc.level);
        mc.getSoundManager().play(loop);
    }

    public static void clear() {
        if (loop != null) {
            Minecraft.getInstance().getSoundManager().stop(loop);
            loop = null;
        }
    }

    static void render(RenderLevelStageEvent event, Minecraft mc, MultiBufferSource.BufferSource buffers) {
        if (loop == null || mc.level != loop.level) return;
        var pose = event.getPoseStack();
        var offset = CENTRE.subtract(event.getCamera().getPosition());
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-.5, 0, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                Blocks.AIR.defaultBlockState(), mc.getModelManager().getModel(HEARTH), 1, 1, 1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(CENTRE)), OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY, RenderType.cutout());
        pose.popPose();

        // Four frames, 50 ms each. The upright flame turns toward the shot while its foot stays in the wood.
        pose.translate(0, .24, 0);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(-offset.x, -offset.z)));
        int frame = Math.floorMod(mc.level.getGameTime() - loop.startTick, 4);
        var vertices = buffers.getBuffer(FLAME);
        var matrix = pose.last();
        for (int i = 0; i < 4; i++) {
            int u = i == 1 || i == 2 ? 1 : 0;
            int v = i < 2 ? 1 : 0;
            PortVertex.of(vertices).addVertex(matrix, (u - .5F) * 12 / 16, (1 - v) * 11 / 16F, 0)
                    .setColor(-1).setUv((frame + u) / 4F, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(matrix, 0, 1, 0).endVertex();
        }
        pose.popPose();
        buffers.endBatch(FLAME);
    }

    private static final class FireLoop extends AbstractTickableSoundInstance {
        private final EventPlayer story;
        private final ClientLevel level;
        private final long startTick;

        FireLoop(EventPlayer story, ClientLevel level) {
            super(ModSounds.CRACKLING_FIRE.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.story = story;
            this.level = level;
            startTick = level.getGameTime();
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            if (Minecraft.getInstance().level != level || !story.isRunning()) { stop(); return; }
            var farmer = story.getActor("farmer");
            // After the farmer enters the tent, the script removes their visible actor.
            double x = farmer == null ? -228 : farmer.getX();
            double z = farmer == null ? 16.48 : farmer.getZ();
            double distance = Math.hypot(x - (-229), z - 19);
            double fade = (level.getGameTime() - startTick) * .015 - .5;
            volume = (float) Math.pow(com.stardew.craft.port.PortJava.clamp(Math.min(fade, 1 - distance / 24), 0, 1), 5);
        }
    }
}
