package com.stardew.craft.client.particle;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.NightShrineConfirmation.Effect;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import com.stardew.craft.world.WitchArea;
import com.stardew.craft.world.WitchAreaService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class NightShrineRitual {
    private static final class Burst {
        final Effect effect;
        final UUID farmer;
        final Vec3 bowl;
        int age;
        Burst(Effect effect, UUID farmer) {
            this.effect = effect;
            this.farmer = farmer;
            bowl = switch (effect) {
                case MEMORY -> bowl(WitchAreaService.MEMORY_SHRINE, Direction.SOUTH);
                case DOVES -> bowl(WitchAreaService.SELFISHNESS_SHRINE, Direction.EAST);
                default -> bowl(WitchAreaService.NIGHT_SHRINE, Direction.WEST);
            };
        }
    }

    private static Vec3 bowl(BlockPos pos, Direction facing) {
        return Vec3.atBottomCenterOf(pos).add(facing.getStepX() * .46, .4, facing.getStepZ() * .46);
    }

    private static final List<Burst> bursts = new ArrayList<>();
    private static final Map<Vec3, Particle> flames = new HashMap<>();
    private static ClientLevel room;
    private static int frozenUntil;

    private static boolean inside(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.level.dimension() == ModDimensions.STARDEW_VALLEY
                && WitchArea.isInHut(mc.player.blockPosition());
    }

    public static void start(UUID farmer, Effect effect) {
        var mc = Minecraft.getInstance();
        if (!inside(mc)) return;
        if (room != mc.level) clear();
        room = mc.level;
        var burst = new Burst(effect, farmer);
        bursts.add(burst);
        if ((effect == Effect.NIGHT_ON || effect == Effect.MEMORY) && mc.player.getUUID().equals(farmer))
            frozenUntil = mc.player.tickCount + 30;
        var pos = burst.bowl;
        var flame = flames.get(pos);
        if (flame == null || !flame.isAlive()) {
            flame = mc.particleEngine.createParticle(ModParticles.WITCH_RITUAL_FLAME.get(), pos.x, pos.y + .2, pos.z, 0, 0, 0);
            if (flame != null) flames.put(pos, flame);
        }
    }

    public static float memoryPoseAge(Player player, float partial) {
        for (var burst : bursts)
            if (burst.effect == Effect.MEMORY && burst.farmer.equals(player.getUUID())) return burst.age + partial;
        return -1;
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (room != null && event.getEntity().level() == room && event.getEntity().tickCount < frozenUntil) {
            var input = event.getInput();
            input.forwardImpulse = input.leftImpulse = 0;
            input.jumping = false;
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (room == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level != room || !inside(mc)) { clear(); return; }
        if (mc.isPaused()) return;
        var it = bursts.iterator();
        while (it.hasNext()) {
            var burst = it.next();
            int tick = burst.age++;
            var pos = burst.bowl;
            int stop = (tick + 1) * 50;
            int from = tick * 50;
            boolean bats = burst.effect == Effect.NIGHT_ON;
            int smokeDelay = bats ? 60 : 25;
            var random = room.random;
            for (int i = (from + smokeDelay - 1) / smokeDelay; i < 20 && i * smokeDelay < stop; i++) {
                double drift = burst.effect == Effect.DOVES ? 3.0 / 64 : bats ? -.3 / 64 : 0;
                var smoke = mc.particleEngine.createParticle(ModParticles.WITCH_RITUAL_SMOKE.get(),
                        pos.x + (random.nextDouble() - .5) * .9, pos.y, pos.z + random.nextDouble() * .25,
                        drift, 1.5 / 64, 0);
                if (smoke != null && burst.effect == Effect.DOVES) smoke.setColor(.827F,.827F,.827F);
                if (smoke != null && burst.effect == Effect.MEMORY) smoke.setColor(.439F,.502F,.565F);
            }
            if (bats && tick == 10)
                room.playLocalSound(pos.x, pos.y, pos.z, ModSounds.BAT_SCREECH.get(), SoundSource.BLOCKS, 1, 1, false);
            if (bats && stop > 500) {
                for (int i = Math.max(0, (from - 500 + 24) / 25); i < 28 && 500 + i * 25 < stop; i++)
                    mc.particleEngine.createParticle(ModParticles.WITCH_RITUAL_BAT.get(), pos.x, pos.y + .75, pos.z,
                            batSpeed(random), batSpeed(random), 0);
            }
            if (burst.effect == Effect.MEMORY && tick < 16) wave(mc, pos, tick);
            int duration = burst.effect == Effect.MEMORY ? 1500 : bats ? 1200 : 500;
            if (stop >= duration) it.remove();
        }
    }

    private static void wave(Minecraft mc, Vec3 center, int tick) {
        int radius = tick + 1;
        for (int x = -radius; x < radius; x++) {
            for (int z = -radius; z < radius; z++) {
                if ((x + z) % 2 != 0 || (x != -radius && x != radius-1 && z != -radius && z != radius-1)) continue;
                var pos = center.add(x + .5, -.25, z + .5);
                if (!WitchArea.isInHut(BlockPos.containing(pos))) continue;
                var spark = mc.particleEngine.createParticle(ModParticles.WITCH_MEMORY_SPARK.get(), pos.x,pos.y,pos.z,0,0,0);
                if (spark != null) spark.setColor(tick == 0 ? 1 : 0, Math.max(0, 1 - 2F/radius), 1);
            }
        }
    }

    private static double batSpeed(RandomSource random) {
        return (1 + random.nextInt(4)) * (random.nextBoolean() ? 3.0 : -3.0) / 64;
    }

    private static void clear() {
        flames.values().forEach(Particle::remove);
        flames.clear();
        room = null;
        frozenUntil = 0;
        bursts.clear();
    }
}
