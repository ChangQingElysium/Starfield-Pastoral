package com.stardew.craft.client.render;

import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** WorldChangeEvent 10–12. All staging is local to the sleeping farmer. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class CinemaBuildNight {
    private static final Vec3 LEFT = new Vec3(51.48, 66, -46.92);
    private static final Vec3 RIGHT = new Vec3(57.48, 66, -46.92);
    private static final Vec3 DOOR = new Vec3(109, 65, -15.25);
    private static final BlockPos STORE_LIGHT = new BlockPos(109, 68, -14);
    private static final BlockPos WAREHOUSE_LIGHT = new BlockPos(54, 69, -46);
    private static ClientLevel litLevel;
    private static BlockPos light;

    private CinemaBuildNight() {}

    private static String scene() {
        var event = EventPlayer.get().currentEvent();
        return event == null ? "" : event.id();
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !FarmCinema.isBuildScene(scene())) return;
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        float tick = EventPlayer.get().presentationTick() + event.getPartialTick();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        if (FarmCinema.JOJA_NIGHT.equals(scene()))
            MountainWorksite.drawCinemaCrew(pose, Minecraft.getInstance().renderBuffers().bufferSource(), LEFT, RIGHT, tick / 20.0);
        else CommunityRepairArt.cinemaMagic(pose, tick);
        pose.popPose();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        String id = scene();
        boolean joja = FarmCinema.JOJA_NIGHT.equals(id);
        boolean junimo = FarmCinema.JUNIMO_NIGHT.equals(id);
        illuminate(level, joja ? WAREHOUSE_LIGHT : junimo ? STORE_LIGHT : null);
        if (level == null || mc.isPaused()) return;
        int t = EventPlayer.get().presentationTick();
        if (AbandonedJojaMart.STRIKE.equals(id) && t >= 121 && t < 129) {
            // Sixteen staggered grey puffs along the collapsing door, two per game tick.
            for (int i = 0; i < 2; i++) {
                double side = level.random.nextDouble() - .5;
                var dust = mc.particleEngine.createParticle(ParticleTypes.CLOUD,
                        DOOR.x + side * 1.8, DOOR.y + .12 + level.random.nextDouble() * .65, DOOR.z,
                        side * .06, .025 + level.random.nextDouble() * .03, .018);
                if (dust != null) { dust.setColor(.54f, .53f, .52f); dust.setLifetime(26); }
            }
        } else if (joja) {
            // Two alternating impacts per 1.13 s hammer cycle.
            int phase = Math.floorMod(t * 10 - 118, 226);
            if (phase < 10 || phase >= 113 && phase < 123) {
                var hit = (phase < 10 ? LEFT : RIGHT).add(-.48, .97, -1.1);
                MountainWorksite.sound(ModSounds.AXCHOP.get(), hit, .78f);
                level.addParticle(ParticleTypes.POOF, hit.x, hit.y, hit.z, 0, .02, .015);
            }
        } else if (junimo) {
            double angle = t * Math.PI / 20;
            var helper = new Vec3(109 + .25 * Math.sin(angle), 68.2 + .10 * Math.cos(angle), -14.6);
            MinecartRepairArt.moveHelper("cinema_helper", 0xf5c649, helper, helper, t, 0, helper.add(0, 0, 3));
            if (t % 16 == 0) MountainWorksite.sound(ModSounds.JUNIMO_MEEP1.get(), helper, .6f);
        }
    }

    private static void illuminate(ClientLevel level, BlockPos target) {
        if (light != null && (level != litLevel || !light.equals(target))) {
            if (litLevel.hasChunkAt(light) && litLevel.getBlockState(light) == Blocks.LIGHT.defaultBlockState())
                litLevel.setBlock(light, Blocks.AIR.defaultBlockState(), 3);
            light = null;
            litLevel = null;
        }
        if (target != null && level != null && light == null && level.hasChunkAt(target) && level.isEmptyBlock(target)) {
            level.setBlock(target, Blocks.LIGHT.defaultBlockState(), 3);
            light = target;
            litLevel = level;
        }
    }
}
