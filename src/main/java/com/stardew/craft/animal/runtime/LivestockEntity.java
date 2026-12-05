package com.stardew.craft.animal.runtime;

import com.stardew.craft.entity.animal.CoopAnimalVariant;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.building.runtime.BuildingWorldData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Separate projection: no vanilla chicken egg timer, breeding, old AI or old daily reducer. */
public final class LivestockEntity extends PathfinderMob implements AnimatedModel {
    private static final EntityDataAccessor<Boolean> BABY = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EATING = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> SPECIES = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SHEARED = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.BOOLEAN);
    // Absolute game ticks let late observers join the current pose without replaying a reaction.
    private static final EntityDataAccessor<Long> REST = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> PECK = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.LONG);
    // Positive starts digging, negative starts the successful lift. Zero cancels either.
    private static final EntityDataAccessor<Long> ROOTING = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> HARVEST = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> PET = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<String> WATER_POSE = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Long> WATER_SINCE = SynchedEntityData.defineId(LivestockEntity.class, EntityDataSerializers.LONG);
    private double stride, strideAdvance, lastStep;
    private RabbitStride rabbitStride;
    private boolean repeatScenePeck, sceneEating;
    private double previousX = Double.NaN, previousZ;
    private double chickPhase, chickAdvance;
    private boolean quickSteps, passingDoor;
    public LivestockEntity(EntityType<? extends LivestockEntity> type, Level level) { super(type, level); setPersistenceRequired(); }
    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, .176).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), 1).add(Attributes.FOLLOW_RANGE, 16);
    }
    @Override protected void defineSynchedData() { super.defineSynchedData(); this.entityData.define(BABY, true); this.entityData.define(EATING, false); this.entityData.define(SPECIES, "white_chicken"); this.entityData.define(SHEARED, false);
        this.entityData.define(WATER_POSE, "");
        this.entityData.define(WATER_SINCE, 0L);
        this.entityData.define(REST, 0L);
        this.entityData.define(PECK, -100L);
        this.entityData.define(PET, -100L);
        this.entityData.define(ROOTING, 0L);
        this.entityData.define(HARVEST, -100L);
    }
    @Override public void onAddedToWorld() {
        super.onAddedToWorld();
        // A white chick matches both synced defaults, so its first spawn may send neither field.
        refreshDimensions();
    }
    @Override public boolean isBaby() { return entityData.get(BABY); }
    public void refresh(LivestockRecord record) { setAppearance(record.species(), record.baby()); entityData.set(SHEARED, record.produce().isEmpty()); refreshDimensions(); setCustomName(Component.literal(record.name())); }
    public void setAppearance(LivestockSpecies species, boolean baby) {
        if (!species.id().equals(entityData.get(SPECIES)) || baby != isBaby()) {
            // Growth changes the skeleton. Keep the sleep clock, but never replay a short
            // reaction from the previous body when the new animation set loads.
            entityData.set(PET, -100L);
            entityData.set(ROOTING, 0L);
            entityData.set(HARVEST, -100L);
            entityData.set(PECK, -100L);
            entityData.set(EATING, false);
        }
        entityData.set(SPECIES, species.id());
        entityData.set(BABY, baby);
    }
    public LivestockSpecies species() { return LivestockSpecies.parse(entityData.get(SPECIES)); }
    public CoopAnimalVariant asset() { return assetAt(level().getGameTime()); }

    CoopAnimalVariant assetAt(long tick) {
        var kind = species();
        if (kind != LivestockSpecies.SHEEP || isBaby() || !entityData.get(SHEARED)) return kind.asset();
        // The receipt clears wool immediately. Both rigs share the clip and meet at its
        // lowest pose (0.5 s). Automatic collection and reload have no hand-tool timestamp.
        long start = entityData.get(HARVEST);
        return start >= 0 && tick < start + 10 ? CoopAnimalVariant.SHEEP : CoopAnimalVariant.SHEARED_SHEEP;
    }
    @Override public EntityDimensions getDimensions(Pose pose) {
        if (pose == Pose.SLEEPING) return SLEEPING_DIMENSIONS;
        return getDefaultDimensions(pose);
    }

    public EntityDimensions getDefaultDimensions(Pose pose) {
        var body = species().dimensions(isBaby());
        return passingDoor ? LivestockOutdoors.doorwayBody(body) : body;
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) { super.onSyncedDataUpdated(accessor); if (accessor.equals(BABY) || accessor.equals(SPECIES)) { rabbitStride = null; refreshDimensions(); } }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean canBeLeashed(Player player) { return false; }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) { if (player.isShiftKeyDown()) LivestockManagement.open(serverPlayer,getUUID().toString()); else if (!LivestockProducts.interact(serverPlayer, this)) LivestockService.pet(serverPlayer, this); }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new LivestockNavigation(this, level);
    }

    private final LivestockBrain brain = new LivestockBrain(this);
    private LivestockMotion motionProfile() {
        return LivestockMotion.forAnimal(species(), isBaby());
    }

    public void setEating(boolean value) {
        if (value && !entityData.get(EATING) && motionProfile() != null) entityData.set(PECK, level().getGameTime());
        entityData.set(EATING, value);
    }

    /** Only scripted actors repeat a peck. Farm grazing always consumes a single serving. */
    public void scenePeck(boolean active, boolean loop) {
        sceneEating = active;
        repeatScenePeck = active && loop;
        setEating(false);
        setEating(active);
    }

    void startRooting() { entityData.set(ROOTING, level().getGameTime() + 1); }
    void finishRooting(boolean found) { entityData.set(ROOTING, found ? -(level().getGameTime() + 1) : 0L); }

    void reactToHarvest() {
        var motion = motionProfile();
        if (motion == null || motion.harvestSeconds() <= 0) return;
        getNavigation().stop();
        entityData.set(HARVEST, level().getGameTime());
    }

    boolean inHarvestAnimation() {
        var motion = motionProfile();
        long elapsed = level().getGameTime() - entityData.get(HARVEST);
        return motion != null && elapsed >= 0 && elapsed < motion.harvestSeconds() * 20;
    }

    void reactToPet() {
        if (motionProfile() != null) entityData.set(PET, level().getGameTime());
    }

    @Override public void push(Entity other) {
        // Two returning animals otherwise push each other sideways against opposite doorposts
        // indefinitely. Keep wall, player and ordinary pasture collisions intact.
        if (other instanceof LivestockEntity resident && (passingDoor || resident.passingDoor)) return;
        super.push(other);
    }

    @Override public void tick() {
        // Start squeezing on the approach cell, before the leading edge reaches the open leaf.
        boolean narrow = LivestockOutdoors.nearOpenDoor(level(), blockPosition());
        if (narrow != passingDoor) {
            passingDoor = narrow;
            refreshDimensions();
        }
        super.tick();
        brain.tick();
        if (!level().isClientSide) return;
        var motion = motionProfile();
        if (motion == null) return;
        // Scripted actors move between entity ticks, before Minecraft resets xo/zo.
        double distance = Math.hypot(getX() - previousX, getZ() - previousZ);
        previousX = getX();
        previousZ = getZ();
        lastStep = distance < .6 ? distance : 0;
        if (motion == LivestockMotion.RABBIT) {
            if (rabbitStride == null) rabbitStride = new RabbitStride(isBaby());
            rabbitStride.tick(distance);
            return;
        }
        strideAdvance = lastStep / motion.strideBlocks(lastStep > .085);
        stride += strideAdvance;
        if (isBaby() && motion.herd == null) {
            // Keep the same leading foot when changing gait. Limit cadence at navigation speed.
            quickSteps = lastStep > (quickSteps ? .025 : .035);
            chickAdvance = Math.min(.2, lastStep / (quickSteps ? .15 : .105));
            chickPhase = (chickPhase + chickAdvance) % 1;
        }
    }

    boolean isDuck() { return LivestockSpecies.DUCK.id().equals(entityData.get(SPECIES)); }

    boolean crossingWater(net.minecraft.core.BlockPos pos) { return brain.crossingWater(pos); }

    boolean afloat() { return !entityData.get(WATER_POSE).isEmpty(); }

    void waterPose(String pose) {
        if (pose.equals(entityData.get(WATER_POSE))) return;
        entityData.set(WATER_POSE, pose);
        entityData.set(WATER_SINCE, level().getGameTime());
    }

    @Override public void travel(net.minecraft.world.phys.Vec3 input) {
        if (!level().isClientSide && !entityData.get(WATER_POSE).isEmpty()) {
            setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            fallDistance = 0;
            return;
        }
        super.travel(input);
    }

    void updateRest(boolean asleep) {
        var motion = motionProfile();
        if (motion == null || asleep == (entityData.get(REST) > 0)) return;
        // Positive marks bedtime, negative marks waking, zero is an ordinary awake spawn.
        long stamp = level().getGameTime() + 1;
        if (asleep && tickCount == 1) stamp = Math.max(1, stamp - Math.round(motion.transition * 20) - 1);
        entityData.set(REST, asleep ? stamp : -stamp);
    }

    private ModelAnimation animalAnimation(LivestockMotion motion, float partialTick) {
        double now = level().getGameTime() + (double) partialTick;
        String water = entityData.get(WATER_POSE);
        if (!water.isEmpty()) {
            double time = Math.max(0, (now - entityData.get(WATER_SINCE)) / 20);
            return switch (water) {
                case "float", "swim" -> ModelAnimation.loop(water).withTime(time);
                default -> ModelAnimation.at(water, time);
            };
        }
        long rest = entityData.get(REST);
        double elapsed = Math.max(0, (now + 1 - Math.abs(rest)) / 20);
        boolean chick = isBaby() && motion.herd == null;
        double transition = motion.transition;
        if (rest > 0) return elapsed < transition ? ModelAnimation.at(motion.ostrich() ? "doze" : "settle", elapsed)
                : ModelAnimation.loop("sleep").withTime(elapsed + Math.floorMod(getUUID().hashCode(), 40) / 20.0);
        if (rest < 0 && elapsed < motion.wakeSeconds()) return ModelAnimation.at(motion.ostrich() ? "alert" : "wake", elapsed);
        if (motion == LivestockMotion.PIG) {
            long rooting = entityData.get(ROOTING);
            double time = Math.max(0, (now + 1 - Math.abs(rooting)) / 20);
            if (rooting > 0 && time < 1.5) return ModelAnimation.at("dig", time);
            if (rooting < 0 && time < .85) return ModelAnimation.at("snout_lift", time);
        }
        double harvest = (now - entityData.get(HARVEST)) / 20;
        if (harvest >= 0 && harvest < motion.harvestSeconds())
            return ModelAnimation.at(motion == LivestockMotion.SHEEP ? "shear" : "milk", harvest);
        double pet = (now - entityData.get(PET)) / 20;
        if (pet >= 0 && pet < motion.pet) return ModelAnimation.at("pet", pet);
        double eat = (now - entityData.get(PECK)) / 20;
        if (entityData.get(EATING) && eat >= 0) {
            if (motion.ostrich() && (repeatScenePeck || eat < motion.grazingSeconds()))
                return motion.ostrichFeed(eat, repeatScenePeck);
            if (repeatScenePeck) return ModelAnimation.loop("eat").withTime(eat);
            if (motion.herd != null && !sceneEating && eat < motion.grazingSeconds()) return ModelAnimation.at("graze", eat);
            if (eat < motion.eat) return ModelAnimation.at("eat", eat);
        }
        if (motion == LivestockMotion.RABBIT) {
            var hop = rabbitStride == null ? null : rabbitStride.sample(partialTick);
            return hop == null ? motion.idle(now, getUUID().hashCode()) : hop;
        }
        if (lastStep > .001) {
            if (chick) {
                double phase = chickPhase - chickAdvance * (1 - partialTick);
                if (phase < 0) phase++;
                return ModelAnimation.loop(quickSteps ? "follow" : "walk").withTime(phase * (quickSteps ? .4 : motion == LivestockMotion.DUCKLING ? .65 : .6));
            }
            double phase = stride - strideAdvance * (1 - partialTick);
            boolean fast = lastStep > .085;
            return motion.adultStep(fast, phase);
        }
        return motion.idle(now, getUUID().hashCode());
    }

    @Override public int modelTransitionTicks() { return motionProfile() != null ? 2 : 5; }

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        var motion = motionProfile();
        if (motion != null) return animalAnimation(motion, partialTick);
        if (entityData.get(EATING)) return ModelAnimation.loop("eat");
        // Remote livestock can move by position interpolation with zero horizontal velocity.
        boolean striding = moving || (onGround() && walkAnimation.speed(partialTick) > 0.04F);
        return ModelAnimation.loop(striding ? "walk" : "idle");
    }

}
