package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** Hospital/7 follows the uniform's forearm until release. The original sprite spins 7.5 degrees per 60 Hz update. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class MaruClinicSample implements EventCommand {
    private static final int FLIGHT_TICKS = 28;
    private static final ResourceLocation RESIDUE = new ResourceLocation(
            StardewCraft.MODID, "textures/event/maru/sample_residue.png");
    private static EventActorEntity owner;
    private static Vec3 grip, release, impact;
    private static int started;
    private static boolean shattered;

    public static void track(EventActorEntity actor, NativeNpcPose pose, float yaw, float groundOffset, float partial) {
        if (!actor.getMainHandItem().is(ModBlocks.BEAKER.get().asItem())) return;
        if (owner != actor) {
            owner = actor;
            release = null;
            shattered = false;
        }
        var neck = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.25F, 12.3F, -1.6F));
        grip = actor.getPosition(partial).add(new Vec3(neck.x / 16, (neck.y + groundOffset) / 16, neck.z / 16)
                .yRot((float) Math.toRadians(180 - yaw)));
    }

    @Override public void start(EventPlayer scene) {
        if (!(scene.getActor("maru") instanceof EventActorEntity maru)) return;
        release = maru == owner && grip != null ? grip : maru.position().add(-.35, 1.15, .18);
        owner = maru;
        impact = maru.position().add(0, .016, 1);
        started = scene.presentationTick();
        shattered = false;
    }
    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (owner == null) return;
        var scene = EventPlayer.get();
        if (!scene.isRunning() || scene.getActor("maru") != owner) {
            owner = null;
            grip = release = impact = null;
            return;
        }
        if (release == null || shattered || scene.presentationTick() - started < FLIGHT_TICKS) return;
        shattered = true;
        var level = owner.level();
        level.playLocalSound(impact.x, impact.y, impact.z, ModSounds.BREAKING_GLASS.get(), SoundSource.NEUTRAL, 1, 1, false);
        var chips = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
        for (int i = 0; i < 10; i++) {
            double angle = i * 2.4;
            level.addParticle(chips, impact.x, impact.y + .05, impact.z,
                    .10 * Math.cos(angle), .04 + .015 * (i % 4), .10 * Math.sin(angle));
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || owner == null) return;
        var scene = EventPlayer.get();
        if (!scene.isRunning() || scene.getActor("maru") != owner) return;
        float partial = event.getPartialTick();
        double age = release == null ? 0 : Math.max(0, scene.presentationTick() - started + partial);
        if (shattered && age < FLIGHT_TICKS + 14) return; // original 700 ms delay for the settled sprite
        Vec3 center = grip;
        if (release != null) {
            double t = Math.min(1, age / FLIGHT_TICKS);
            center = release.lerp(impact, t).add(0, 3.5 * t * (1 - t), 0);
        }
        if (center == null) return;
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        var stack = event.getPoseStack();
        var delta = center.subtract(event.getCamera().getPosition());
        int light = LevelRenderer.getLightColor(owner.level(), BlockPos.containing(center));
        stack.pushPose();
        stack.translate(delta.x, delta.y, delta.z);
        if (shattered) {
            var vertices = buffers.getBuffer(RenderType.entityTranslucent(RESIDUE));
            var mat = stack.last();
            for (int i = 0; i < 4; i++) {
                int u = i >= 2 ? 1 : 0, v = i == 1 || i == 2 ? 1 : 0;
                PortVertex.of(vertices).addVertex(mat, (u - .5F) * .88F, 0, (v - .5F) * .88F)
                        .setColor(173,216,230,255).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light).setNormal(mat,0,1,0).endVertex();
            }
        } else {
            stack.mulPose(Axis.ZP.rotationDegrees((float) age * 22.5F));
            stack.scale(.49F,.49F,.49F);
            stack.translate(-.5,-.58,-.5);
            mc.getBlockRenderer().renderSingleBlock(ModBlocks.BEAKER.get().defaultBlockState(), stack, buffers, light, OverlayTexture.NO_OVERLAY);
        }
        stack.popPose();
    }
}
