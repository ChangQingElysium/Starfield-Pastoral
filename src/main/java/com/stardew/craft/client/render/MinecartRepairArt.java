package com.stardew.craft.client.render;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.minecart.MinecartRepair;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Work the town station's actual power unit, then test the cart on the existing northbound track. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class MinecartRepairArt {
    private static final Vec3 CONTACT = new Vec3(124.86, 64.42, 25.75);
    private static final Vec3 VALVE = new Vec3(125.62, 64.78, 25.52);
    private static final int TRANSPORT_END = 66;
    private static final int SEAT_END = 92;
    private static final int POWER_ON = 112;
    private static final int TEST_ROLL = 139;

    private MinecartRepairArt() {}

    private static String sceneId() {
        var scene = EventPlayer.get().currentEvent();
        return scene == null ? "" : scene.id();
    }

    static float testRoll() {
        if (!MinecartRepair.isScene(sceneId())) return 0;
        var mc = Minecraft.getInstance();
        float tick = EventPlayer.get().presentationTick() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        return 2.9F * smooth(tick, TEST_ROLL, 198);
    }

    private static float smooth(float tick, int start, int end) {
        float s = Mth.clamp((tick - start) / (end - start), 0, 1);
        return s * s * (3 - 2 * s);
    }

    private static double porterX(float tick) {
        return Mth.lerp(smooth(tick, 18, TRANSPORT_END), 128.1, 125.95);
    }

    private static Vec3 part(float tick, boolean joja) {
        Vec3 before;
        if (joja) {
            before = new Vec3(porterX(tick) - .38, 65.02, 26.52);
        } else {
            double progress = smooth(tick, 18, TRANSPORT_END);
            before = new Vec3(Mth.lerp(progress, 127.85, 125.22),
                    64.1 + Math.sin(progress * Math.PI) * .86 + progress * .81,
                    Mth.lerp(progress, 26.32, 26.52));
        }
        return before.lerp(CONTACT, smooth(tick, TRANSPORT_END, SEAT_END));
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        Vec3 camera = event.getCamera().getPosition();
        if (camera.distanceToSqr(CONTACT) > 48 * 48) return;
        if (!mc.level.getBlockState(MinecartRepair.POWER_UNIT).is(com.stardew.craft.block.ModBlocks.MINECART_POWER_UNIT.get())) return;
        String id = sceneId();
        boolean repairing = MinecartRepair.isScene(id);
        boolean joja = MinecartRepair.JOJA.equals(id);
        float tick = EventPlayer.get().presentationTick() + event.getPartialTick();
        boolean powered = repairing ? tick >= POWER_ON : ClientPlayerDataCache.hasMailFlag(CCStoryFlags.CC_BOILER_ROOM);

        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        if (repairing || powered) {
            Vec3 part = repairing ? part(tick, joja) : CONTACT;
            MountainWorksite.drawStone(pose, buffers, Blocks.IRON_BLOCK.defaultBlockState(),
                    part.x, part.y, part.z, 0, .28F, .21F, .34F);
        }
        var lamp = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, powered);
        MountainWorksite.drawStone(pose, buffers, lamp, 124.28, 64.65, 25.76, 0, .24F, .24F, .23F);
        if (joja) {
            double workTime = Math.max(0, Math.min(1.13, (tick - 78) / 20));
            float returning = smooth(tick, 71, 112);
            double grip = 1 - smooth(tick, TRANSPORT_END, 76);
            double stride = tick < TRANSPORT_END ? 1 - smooth(tick, 58, TRANSPORT_END)
                    : Math.sin(returning * Math.PI);
            float yaw = -90 + 180 * smooth(tick, 65, 77);
            double crouch = smooth(tick, 56, 77) * (1 - smooth(tick, 101, 129));
            MountainWorksite.drawMinecartCrew(pose, buffers, porterX(tick) + returning * 1.55,
                    tick / 20F, workTime, grip, stride, yaw, crouch);
            MountainWorksite.drawStone(pose, buffers, Blocks.LANTERN.defaultBlockState(),
                    127.4, 64, 26.4, 0, 1, 1, 1);
        }
        pose.popPose();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var scene = EventPlayer.get();
        String id = sceneId();
        if (mc.level == null || !MinecartRepair.isScene(id)) return;
        int tick = scene.presentationTick();
        if (MinecartRepair.JUNIMO.equals(id)) {
            moveHelper("minecart_power_helper", 0x6cab45, new Vec3(126.8, 64, 27.12),
                    new Vec3(125.1, 64, 26.7), tick, 4, CONTACT);
            moveHelper("minecart_rail_helper", 0xf2b943, new Vec3(123.6, 64, 27.5),
                    new Vec3(123.63, 64, 25.8), tick, 14, CONTACT);
            if (tick > 24 && tick < SEAT_END && tick % 4 == 0) {
                Vec3 p = part(tick, false);
                mc.level.addParticle(ParticleTypes.END_ROD, p.x, p.y + .12, p.z, 0, .022, 0);
            }
        }
        if (tick == 90 && MinecartRepair.JOJA.equals(id)) {
            MountainWorksite.sound(ModSounds.HAMMER.get(), CONTACT, .65F);
            for (int i = 0; i < 5; i++) {
                double angle = i * Math.PI * .4;
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, CONTACT.x, CONTACT.y + .21, CONTACT.z,
                        Math.cos(angle) * .07, .06, Math.sin(angle) * .07);
            }
        } else if (tick == SEAT_END && MinecartRepair.JUNIMO.equals(id)) {
            MountainWorksite.sound(ModSounds.JUNIMO_MEEP1.get(), CONTACT, .65F);
        }
        if (tick == POWER_ON) MountainWorksite.sound(ModSounds.STEAM.get(), VALVE, .68F);
        if (tick >= POWER_ON && tick < 161 && tick % 4 == 0)
            mc.level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, VALVE.x, VALVE.y, VALVE.z, 0, .045, 0);
        if (tick == TEST_ROLL + 3) {
            MountainWorksite.sound(net.minecraft.sounds.SoundEvents.MINECART_RIDING,
                    new Vec3(123.5, 64, 26.5), .48F);
        }
        if (tick == 163 || tick == 177)
            MountainWorksite.sound(ModSounds.CLANK.get(), new Vec3(123.5, 64, 26.5 - testRoll()), .25F);
    }

    static void moveHelper(String id, int color, Vec3 start, Vec3 end, int tick, int delay, Vec3 target) {
        var scene = EventPlayer.get();
        var mc = Minecraft.getInstance();
        var helper = scene.getActor(id);
        if (helper == null) {
            var junimo = new JunimoEntity(ModEntities.JUNIMO.get(), mc.level);
            junimo.setId(-((id.hashCode() & Integer.MAX_VALUE) + 1));
            junimo.setJunimoColor(color);
            junimo.setNoAi(true);
            junimo.setNoGravity(true);
            junimo.addTag("mountain_boulder_helper");
            junimo.setPos(start);
            mc.level.putNonPlayerEntity(junimo.getId(), junimo);
            scene.registerActor(id, junimo);
            helper = junimo;
        }
        Vec3 p = start.lerp(end, smooth(tick, 10 + delay, 62 + delay));
        helper.setPos(p.x, p.y + .16 * Math.abs(Math.sin((tick + delay) * .29)), p.z);
        float yaw = (float)Math.toDegrees(Math.atan2(p.x - target.x, target.z - p.z));
        helper.setYRot(yaw);
        helper.setYBodyRot(yaw);
        helper.setYHeadRot(yaw);
    }
}
