package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.WeatherManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The north entrance's buried-walnut hint. Its visit state never owns the walnut. */
@EventBusSubscriber(modid = "stardewcraft")
public final class NorthMarsupial extends Entity {
    static final BlockPos DIG = new BlockPos(161, 61, 1855);
    static final String SOURCE = "Buried_IslandNorth_26_81";
    private static final Vec3 PERCH = new Vec3(159.65, 66, 1855.68);
    private static final UUID ACTOR = UUID.fromString("2e47f5b0-5708-4258-9d44-ff3be722b257");
    private static final EntityDataAccessor<Long> TAKEOFF = SynchedEntityData.defineId(NorthMarsupial.class, EntityDataSerializers.LONG);
    public static final int FLIGHT_TICKS = 23;
    private UUID farm;
    private int day;

    public NorthMarsupial(EntityType<? extends NorthMarsupial> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() { this.entityData.define(TAKEOFF, -1L); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    public double flightAge(float partial) {
        long start = entityData.get(TAKEOFF);
        return start < 0 ? -1 : level().getGameTime() - start + (double) partial;
    }

    public static Vec3 offset(double ticks) {
        // Original 60 Hz sprite advances by (-3,-10) px, then adds .3 px/frame vertically.
        double frame = com.stardew.craft.port.PortJava.clamp(ticks * 3, 0, 68);
        return new Vec3(-3 * frame / 64, Math.max(0, frame * (10 - .15 * (frame - 1)) / 64), 0);
    }

    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().expandTowards(-3.2, 2.8, 0);
    }

    @SubscribeEvent public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var seen = new java.util.HashSet<BlockPos>();
            var sites = IslandInstanceSlots.get(level.getServer());
            for (var player : level.players()) {
                var at = player.blockPosition();
                var offset = IslandInstanceSlots.translation(level, at);
                // Slot 0 sits at a zero offset, so ownership (not the offset) identifies a site.
                if (sites.owner(at).isEmpty() || !seen.add(offset)) continue;
                var dig = DIG.offset(offset);
                if (level.hasChunkAt(dig) && level.isPositionEntityTicking(dig)) visit(level, offset);
            }
            return;
        }
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !level.isPositionEntityTicking(DIG)) return;
        visit(level, BlockPos.ZERO);
    }

    private static void visit(ServerLevel level, BlockPos offset) {
        var dig = DIG.offset(offset);
        var perch = PERCH.add(offset.getX(), offset.getY(), offset.getZ());
        var host = IslandWeather.host(level, dig);
        var actorId = actorId(level, host);
        var actor = actorId == null ? null : (NorthMarsupial) level.getEntity(actorId);
        int today = StardewTimeManager.get().getAbsoluteDay();
        if (!level.hasNearbyAlivePlayer(perch.x, perch.y, perch.z, 40) || host.isEmpty()) {
            if (actor != null) actor.discard();
            return;
        }
        UUID farm = host.get();
        if (actor != null && (!farm.equals(actor.farm) || actor.day != today)) {
            actor.discard();
            actor = null;
        }
        var nuts = GoldenWalnutData.get(level.getServer(), farm);
        if (actor != null && actor.entityData.get(TAKEOFF) >= 0) return;
        boolean visible = NorthTurtlePassage.open(nuts, level.getGameTime()) && (!nuts.isCollected(SOURCE)
                || returnsAfterDig(level.getServer().overworld().getSeed(), today, WeatherManager.isRaining(level, dig)));
        if (visible && actor == null) spawn(level, farm, offset);
        if (!visible && actor != null) actor.discard();
    }

    /** The authored copy keeps its fixed actor; every instance site gets one per owning farm. */
    private static UUID actorId(ServerLevel level, java.util.Optional<UUID> farm) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return ACTOR;
        return farm.map(id -> UUID.nameUUIDFromBytes((ACTOR + "/" + id).getBytes(java.nio.charset.StandardCharsets.UTF_8))).orElse(null);
    }

    static boolean returnsAfterDig(long worldSeed, int day, boolean raining) {
        return !raining && StardewDeterministicRandom.createFromDoubles(worldSeed, day, 978, 0, 0).nextDouble() < .1;
    }

    private static NorthMarsupial spawn(ServerLevel level, UUID farm, BlockPos offset) {
        var actor = ModEntities.NORTH_MARSUPIAL.get().create(level);
        if (actor == null) return null;
        actor.setUUID(actorId(level, java.util.Optional.of(farm)));
        actor.setPos(PERCH.add(offset.getX(), offset.getY(), offset.getZ()));
        actor.day = StardewTimeManager.get().getAbsoluteDay();
        actor.farm = farm;
        return level.addFreshEntity(actor) ? actor : null;
    }

    static void startled(ServerLevel level, UUID farm) {
        var offset = BlockPos.ZERO;
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var origin = IslandInstanceSlots.get(level.getServer()).origin(farm);
            if (origin.isEmpty()) return;
            offset = origin.get();
        }
        var actor = (NorthMarsupial) level.getEntity(actorId(level, java.util.Optional.of(farm)));
        if (actor != null && !farm.equals(actor.farm)) {
            actor.discard();
            actor = null;
        }
        if (actor == null) actor = spawn(level, farm, offset);
        if (actor != null) actor.entityData.set(TAKEOFF, level.getGameTime() + 14);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || entityData.get(TAKEOFF) < 0) return;
        long age = level.getGameTime() - entityData.get(TAKEOFF);
        if (age == 0) level.playSound(null, getX(), getY(), getZ(), ModSounds.CALDERA_MONKEY.get(), SoundSource.AMBIENT, 1, 1);
        if (age == FLIGHT_TICKS) {
            var leaves = position().add(offset(age));
            level.playSound(null, leaves.x, leaves.y, leaves.z, ModSounds.LEAFRUSTLE.get(), SoundSource.AMBIENT, 1, 1);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()),
                    leaves.x, leaves.y + .35, leaves.z, 12, .22, .18, .18, .045);
        }
    }
}
