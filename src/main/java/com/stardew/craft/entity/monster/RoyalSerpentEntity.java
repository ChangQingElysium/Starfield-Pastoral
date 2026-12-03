package com.stardew.craft.entity.monster;

import com.stardew.craft.monster.MonsterDefinition;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.MonsterStatResolver;
import com.stardew.craft.monster.RoyalSerpentTrail;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import java.util.List;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/** Royal Serpent's links all belong to one living, loot-bearing parent. */
public final class RoyalSerpentEntity extends MineSerpentEntity {
    public static final String ID = "royal_serpent";
    public static final int DISSOLVE_TICKS = 16;
    private static final EntityDataAccessor<Integer> SEGMENT_COUNT = SynchedEntityData.defineId(
            RoyalSerpentEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> BODY = SynchedEntityData.defineId(
            RoyalSerpentEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Vector3f> DEATH_DRIFT = SynchedEntityData.defineId(
            RoyalSerpentEntity.class, EntityDataSerializers.VECTOR3);
    private static final double[][] PUFF_OFFSETS = {{-.5, 0}, {.5, 0}, {0, -.5}, {0, 0}, {0, .5}};
    private final RoyalSerpentTrail trail = new RoyalSerpentTrail();
    private final Link[] links = new Link[RoyalSerpentTrail.MAX_SEGMENTS];
    private List<Vec3> centers = List.of();
    private long lastBodyCheck = Long.MIN_VALUE;
    private boolean deathPuffs;

    public RoyalSerpentEntity(EntityType<? extends MineSerpentEntity> type, Level level) {
        super(type, level);
        for (int index = 0; index < links.length; index++) links[index] = new Link(this);
        // As with the vanilla dragon, the client's part ids are derived from the parent packet.
        setId(ENTITY_COUNTER.getAndAdd(links.length + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (links == null) return;
        for (int index = 0; index < links.length; index++) links[index].setId(id + index + 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEGMENT_COUNT, 0);
        builder.define(BODY, new CompoundTag());
        builder.define(DEATH_DRIFT, new Vector3f());
    }

    @Override protected ResourceLocation definitionId() {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft", ID);
    }

    @Override
    protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        // Royal and ordinary Serpents share source base stats and drops. Only Royal
        // restores full max health after increasing it according to its birth length.
        super.configureSpawn(definition, context);
        addTag("sd_mob_royal_serpent");
        int segments = RoyalSerpentTrail.rollSegments(random);
        entityData.set(SEGMENT_COUNT, segments);
        var resolved = MonsterStatResolver.dangerous(definition.health() + 50 * segments,
                monsterState().stats(), context.difficulty());
        setSourceMaximumAndRefill(resolved.initialHealth());
        replaceCombatStats(resolved.combat());
        afterFlightStep();
    }

    public int segmentCount() { return entityData.get(SEGMENT_COUNT); }
    public int extendedLinks() { return centers.size(); }
    public Vec3 deathDrift() { return new Vec3(entityData.get(DEATH_DRIFT)); }

    @Override public boolean isMultipartEntity() { return true; }
    @Override public Link[] getParts() { return links; }

    @Override
    protected void afterFlightStep() {
        lastBodyCheck = level().getGameTime();
        Vec3 head = getBoundingBox().getCenter();
        trail.advance(head);
        var points = trail.segments(head, segmentCount());
        // A block may have changed since the head passed. Do not leave attackable
        // links inside that block or on its far side.
        int visible = 0;
        Vec3 previous = head;
        for (Vec3 point : points) {
            if (MonsterSpace.blocks(this, Link.bounds(previous), point.subtract(previous)) != null) break;
            visible++;
            previous = point;
        }
        positionLinks(points.subList(0, visible));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int index = 0; index < extendedLinks(); index++) links[index].tickInterpolation();
            return;
        }
        if (!isAlive()) {
            if (deathPuffs && deathTime >= 1 && deathTime <= PUFF_OFFSETS.length) emitDeathPuffs((ServerLevel)level());
            return;
        }
        // Block and position edits can also happen when flight is disabled or stunned.
        if (lastBodyCheck != level().getGameTime()) afterFlightStep();
        publishBody();
    }

    private void publishBody() {
        CompoundTag snapshot = new CompoundTag();
        snapshot.putLongArray("Centers", RoyalSerpentTrail.packRelative(centers));
        entityData.set(BODY, snapshot);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (level().isClientSide && BODY.equals(accessor)) {
            centers = RoyalSerpentTrail.unpackRelative(entityData.get(BODY).getLongArray("Centers"));
            for (int index = 0; index < extendedLinks(); index++) links[index].interpolateTo(centers.get(index));
            for (int index = extendedLinks(); index < links.length; index++) links[index].retract(position());
        }
    }

    private void positionLinks(List<Vec3> points) {
        centers = points;
        for (int index = 0; index < points.size(); index++) links[index].activate(points.get(index));
        for (int index = points.size(); index < links.length; index++) links[index].retract(position());
    }

    @Override
    protected void onFinalDeath(DamageSource source) {
        if (!(source.getEntity() instanceof Player player)) return;
        deathPuffs = true;
        Vec3 away = new Vec3(getX() - player.getX(), 0, getZ() - player.getZ()).normalize().scale(.1875);
        entityData.set(DEATH_DRIFT, away.toVector3f());
        playSound(ModSounds.SERPENT_DIE.get(), 1, (float)Math.pow(2, -.612 + random.nextDouble() * .685));
    }

    private void emitDeathPuffs(ServerLevel level) {
        int index = deathTime - 1;
        double scale = .9 - index * .1;
        int color = (int)(255 * scale) << 24 | (int)(144 * scale) << 16
                | (int)(238 * scale) << 8 | (int)(144 * scale);
        var type = index == 2 || index == 4 ? ModParticles.SERPENT_PUFF_SLOW.get() : ModParticles.SERPENT_PUFF.get();
        var particle = ColorParticleOption.create(type, color);
        Vec3 speed = deathDrift().scale(1 - index * .2);
        double[] offset = PUFF_OFFSETS[index];
        Vec3 head = getBoundingBox().getCenter();
        level.sendParticles(particle, head.x + offset[0], head.y, head.z + offset[1], 0, speed.x, 0, speed.z, 1);
        for (Vec3 part : centers) {
            level.sendParticles(particle, part.x + offset[0], part.y, part.z + offset[1], 0, speed.x, 0, speed.z, 1);
        }
        playSound(ModSounds.COWBOY_MONSTERHIT.get(), 1, (float)Math.pow(2, -.237 + random.nextDouble() * .506));
    }

    @Override
    public boolean intersectsBody(AABB bounds) {
        if (super.intersectsBody(bounds)) return true;
        for (Link link : links) {
            if (link.isPickable() && link.getBoundingBox().intersects(bounds)) return true;
        }
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        for (Link link : links) {
            if (link.extended) box = box.minmax(link.getBoundingBox().inflate(.35));
        }
        return box;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (segmentCount() > 0) {
            tag.putInt("RoyalSegments", segmentCount());
            tag.put("RoyalTrail", trail.save());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SEGMENT_COUNT, Math.clamp(tag.getInt("RoyalSegments"), 0, links.length));
        trail.load(tag.getCompound("RoyalTrail"));
        if (!level().isClientSide && isAlive()) {
            afterFlightStep();
            publishBody();
        }
    }

    public static final class Link extends PartEntity<RoyalSerpentEntity> {
        private static final EntityDimensions SIZE = EntityDimensions.fixed(.68F, .45F);
        private static final int NETWORK_LERP_TICKS = 3;
        private boolean extended;
        private Vec3 previousCenter, networkTarget;
        private int lerpTicks;

        private Link(RoyalSerpentEntity parent) {
            super(parent);
            refreshDimensions();
            retract(parent.position());
        }

        private static AABB bounds(Vec3 center) {
            return SIZE.makeBoundingBox(center.add(0, -SIZE.height() * .5, 0));
        }

        private void activate(Vec3 center) {
            setPos(center.add(0, -SIZE.height() * .5, 0));
            extended = true;
        }

        private void retract(Vec3 head) {
            setPos(head);
            setBoundingBox(new AABB(head, head));
            extended = false;
            lerpTicks = 0;
            previousCenter = head;
        }

        private void interpolateTo(Vec3 center) {
            if (!extended || center.distanceToSqr(getBoundingBox().getCenter()) > 4) {
                activate(center);
                previousCenter = center;
                lerpTicks = 0;
                return;
            }
            networkTarget = center;
            lerpTicks = NETWORK_LERP_TICKS;
        }

        private void tickInterpolation() {
            previousCenter = getBoundingBox().getCenter();
            if (lerpTicks > 0) {
                activate(previousCenter.lerp(networkTarget, 1.0 / lerpTicks));
                lerpTicks--;
            }
        }

        public Vec3 renderCenter(float partialTick) {
            return previousCenter.lerp(getBoundingBox().getCenter(), partialTick);
        }

        @Override public boolean isPickable() { return extended && getParent().isAlive(); }
        @Override public boolean is(Entity other) { return this == other || getParent() == other; }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public EntityDimensions getDimensions(Pose pose) { return SIZE; }
        @Override public boolean hurt(DamageSource source, float amount) {
            return isPickable() && getParent().hurt(source, amount);
        }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    }
}
