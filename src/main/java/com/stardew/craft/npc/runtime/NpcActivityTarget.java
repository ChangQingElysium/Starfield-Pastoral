package com.stardew.craft.npc.runtime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Optional existing scene surface used by a standing activity; never creates or changes blocks. */
public record NpcActivityTarget(BlockPos block,Vec3 surface,int splashPeriod) {
    public static boolean required(String point) {
        var p=NpcSupportTarget.point(point);return p!=null&&p.has("activity_target");
    }
    public static NpcActivityTarget resolve(ServerLevel level,String point) {
        var activePoint = com.stardew.craft.npc.data.NpcRoutePoints.activeId(level, point);
        var p=NpcSupportTarget.point(activePoint);if(p==null||!p.has("activity_target"))return null;
        var t=p.getAsJsonObject("activity_target");var block=new BlockPos(t.get("x").getAsInt(),t.get("y").getAsInt(),t.get("z").getAsInt());
        if (!level.hasChunkAt(block)) return null;
        var state = level.getBlockState(block);
        if (state.isAir()) return null;
        if (t.has("block")) {
            var expected = t.get("block").getAsString();
            var actual = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!actual.toString().equals(expected)) return null;
        }
        if (t.has("properties")) {
            for (var entry : t.getAsJsonObject("properties").entrySet()) {
                var property = state.getBlock().getStateDefinition().getProperty(entry.getKey());
                if (property == null || !state.getValue(property).equals(property.getValue(entry.getValue().getAsString()).orElse(null))) {
                    return null;
                }
            }
        }
        int splashPeriod = t.has("splash_period_ticks") ? t.get("splash_period_ticks").getAsInt() : 0;
        return new NpcActivityTarget(block,Vec3.atBottomCenterOf(block).add(0,t.get("surface_y").getAsDouble(),0),splashPeriod);
    }
    public void write(CompoundTag event) {
        event.putLong("activityTarget",block.asLong());event.putDouble("targetX",surface.x);event.putDouble("targetY",surface.y);event.putDouble("targetZ",surface.z);
        if (splashPeriod > 0) event.putInt("splashPeriod",splashPeriod);
    }
    public static boolean unchanged(ServerLevel level,CompoundTag event) {
        if(!event.contains("activityTarget"))return !required(event.getString("point"));
        var target=resolve(level,event.getString("point"));
        return target!=null&&target.block.asLong()==event.getLong("activityTarget")
                &&target.splashPeriod==event.getInt("splashPeriod")
                &&target.surface.distanceToSqr(new Vec3(event.getDouble("targetX"),event.getDouble("targetY"),event.getDouble("targetZ")))<1e-8;
    }

    public static void playEffects(ServerLevel level, CompoundTag event, long playTick) {
        // Clint's 16 original frames last two ticks each. Frame 9 is entry 14 and starts the impact.
        if ("clint_forge".equals(event.getString("action")) && playTick >= 0 && playTick % 32 == 28) {
            var anvil = BlockPos.of(event.getLong("activityTarget"));
            level.playSound(null, anvil, com.stardew.craft.sound.ModSounds.HAMMER.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, .75F, 1F);
            level.sendParticles(ParticleTypes.WAX_ON, event.getDouble("targetX"),
                    event.getDouble("targetY") + .025, event.getDouble("targetZ"), 2, .04, .015, .04, .05);
        }
        // Maru's two short beads of effort appear on frames 20 and 21 of the east-facing repair loop.
        if ("maru:tinker".equals(event.getString("definition")) && playTick >= 0) {
            long phase = playTick % 60;
            if (phase == 40 || phase == 52) {
                var bead = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(.98F, .97F, .88F), .32F);
                level.sendParticles(bead, event.getDouble("x") + (phase == 40 ? .18 : .04),
                        event.getDouble("y") + 1.98, event.getDouble("z") - .15, 0, -.15, .28, 0, .06);
            }
        }
        int period = event.getInt("splashPeriod");
        if (period <= 0 || playTick < 0 || playTick % period != period / 2) return;
        level.sendParticles(ParticleTypes.SPLASH, event.getDouble("targetX"), event.getDouble("targetY") + .22,
                event.getDouble("targetZ"), 5, .15, .035, .11, .025);
    }
}
