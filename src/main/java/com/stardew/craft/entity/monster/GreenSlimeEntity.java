package com.stardew.craft.entity.monster;

import com.stardew.craft.combat.MonsterStats;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import com.stardew.craft.monster.*;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.combat.equipment.EquipmentResolver;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.gingerisland.IslandTigerGrove;
import com.stardew.craft.mining.OrdinaryMineSpecialLoot;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.port.net.minecraft.core.particles.ColorParticleOption;
import com.stardew.craft.weather.ModParticles;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Grounded SDV movement with independent visual hops, never vanilla Slime splitting/AI. */
@SuppressWarnings("null")
public final class GreenSlimeEntity extends StardewMonsterEntity {
    public static final int REST = 0, WALK = 1, CHARGE = 2, DASH = 3, LAND = 4;
    private static final EntityDataAccessor<Integer> PRISM = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FACE = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> COURTSHIP = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANTENNA = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FROST_RUSH = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> FROST_RUSH_START = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.LONG);
    private ResourceLocation offspringDefinition;
    private int offspringColor;
    private boolean male, marked, focused, leftDrift;
    private int lastGrowthDay;
    private int ageTicks, residualAnimation, recoveryTicks;
    private double slideX, slideZ;
    private int slipperiness = 3;
    private int wanderDirection = 4;
    private int specialNumber;
    // Shared mine floors can predate a farm's unlock. Only successful rolls need an eligibility snapshot.
    private List<UUID> eggFarms = List.of();

    private static final int AQUA_SLIME = 9999899;

    // GreenSlime(position, mineLevel). Re-parsing Tiger Slime clears these drops,
    // and the offspring constructor never makes the gold roll.
    void rollGolden(int day) {
        if (random.nextDouble() >= .001) return;
        entityData.set(COLOR, 0xffff32);
        double again = .1 + Math.min(.55, (day / 28) * .08);
        do {
            monsterState().addBornDrop(new ResourceLocation("stardewcraft:gold_coin"));
        } while (random.nextDouble() < again);
    }

    private void aquaDrops() {
        entityData.set(COLOR, 0x00ffc8);
        var drops = new java.util.ArrayList<String>();
        if (random.nextDouble() < .02) drops.add("394");
        if (random.nextDouble() < .02) drops.add("60");
        if (random.nextDouble() < .02) drops.add("62");
        if (random.nextDouble() < .01) drops.add("797");
        while (random.nextBoolean()) drops.add("766");
        monsterState().replaceBornDrops(drops);
    }

    private void rollBirthEgg(int floor) {
        if (variant() == SlimeVariant.TIGER || floor >= 77377 && floor < 77387) return;
        if (random.nextDouble() >= (floor == AQUA_SLIME ? .03 : .01)) return;
        if (level() instanceof ServerLevel server)
            eggFarms = FarmInstanceRegistry.get(server.getServer()).getAllFarms().stream()
                    .filter(FarmInstance::slimeHutchBuilt).map(FarmInstance::getInstanceId).toList();
    }

    /** A visitor or environmental death still belongs to the host farm. Public
     * locations and shared mine floors use the credited farmer's progression. */
    public FarmInstance eggFarm(ServerPlayer killer) {
        if (!(level() instanceof ServerLevel server)) return null;
        var host = com.stardew.craft.farm.SlimeIncubation.hostFarm(server, blockPosition());
        if (host != null || killer == null) return host;
        return FarmInstanceRegistry.get(server.getServer()).getFarmForPlayer(killer.getUUID());
    }

    public void appendBirthEgg(ServerPlayer killer, List<String> drops) {
        if (eggFarms.isEmpty()) return;
        var farm = eggFarm(killer);
        if (farm == null || !eggFarms.contains(farm.getInstanceId())) return;
        int floor = sourceFloor();
        if (floor == AQUA_SLIME) drops.add("stardewcraft:blue_slime_egg");
        else switch (variant()) {
            case GREEN -> drops.add("stardewcraft:green_slime_egg");
            case FROST -> drops.add("stardewcraft:blue_slime_egg");
            case SLUDGE -> drops.add(variant().skull(floor) ? "stardewcraft:purple_slime_egg" : "stardewcraft:red_slime_egg");
            case TIGER -> { }
        }
    }

    private boolean firstGeneration = true;
    public int specialNumber() { return specialNumber; }
    private static final EntityDataAccessor<Integer> LAYERS =
            SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.INT);
    private long lastLayerHit = Long.MIN_VALUE;

    public int extraLayers() { return entityData.get(LAYERS); }

    public void setExtraLayers(int layers) {
        entityData.set(LAYERS, com.stardew.craft.port.PortJava.clamp(layers, 0, 4));
    }

    public int prismNumber() { return entityData.get(PRISM); }

    public void makePrismatic() {
        addTag("sd_mob_prismatic_slime");
        setSourceMaximumAndRefill(1000);
        var stats = monsterState().stats();
        replaceCombatStats(MonsterStats.builder().damage(35).resilience(stats.getResilience())
                .missChance(stats.getMissChance()).experience(stats.getExperience())
                .isDangerous(stats.isDangerous()).build());
        marked = false;
        removeTag(OrdinaryMineSpecialLoot.TAG);
        syncAntenna();
        entityData.set(PRISM, specialNumber);
    }
    public boolean firstGeneration() { return firstGeneration; }
    private final SlimeBreeding breeding = new SlimeBreeding(this);
    private static final EntityDataAccessor<Float> GROWTH = SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.FLOAT);

    public GreenSlimeEntity(EntityType<? extends GreenSlimeEntity> type, Level level) {
        super(type, level);
        addTag("sd_mob_slime");
        xpReward = 0; // CombatExperienceRules owns SDV combat XP; no duplicate vanilla orbs.
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1)
                .add(Attributes.ATTACK_DAMAGE, 0).add(Attributes.MOVEMENT_SPEED, .25)
                .add(Attributes.FOLLOW_RANGE, 64).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), .5);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(PRISM, -1);
        this.entityData.define(LAYERS, 0);
        this.entityData.define(FACE, (byte) 0);
        this.entityData.define(COURTSHIP, (byte) 0);
        this.entityData.define(COLOR, 0x55E01F);
        this.entityData.define(ANTENNA, 0);
        this.entityData.define(GROWTH, 1F);
        this.entityData.define(FROST_RUSH, false);
        this.entityData.define(FROST_RUSH_START, 0L);
    }
    @Override protected void registerGoals() {}

    // PORT(1.20.1): 1.21 LivingEntity#getDimensions is sleeping ? SLEEPING_DIMENSIONS : getDefaultDimensions(pose)
    // .scale(getScale()); 1.20.1 only has getDimensions.
    @Override public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return pose == net.minecraft.world.entity.Pose.SLEEPING ? SLEEPING_DIMENSIONS : getDefaultDimensions(pose).scale(getScale());
    }
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        return net.minecraft.world.entity.EntityDimensions.scalable(GreenSlimeRules.collisionWidth(antenna()) * growth(),
                GreenSlimeRules.collisionHeight(antenna()) * growth() + GreenSlimeRules.COLLISION_TOP_MARGIN);
    }
    @Override protected net.minecraft.world.phys.AABB makeBoundingBox() {
        // Entity's constructor positions us before LivingEntity creates its attributes.
        if (getAttributes() == null) return super.makeBoundingBox();
        return collisionBoxAtYaw(getYRot());
    }
    private net.minecraft.world.phys.AABB collisionBoxAtYaw(float yaw) {
        return GreenSlimeRules.collisionBox(getX(), getY(), getZ(), yaw, growth() * getScale(), antenna());
    }
    @Override public void setYRot(float yaw) {
        // Rotating a rectangular body also changes its AABB. Never expand it into a wall
        // after movement has already resolved collision using the previous orientation.
        if (getAttributes() != null && Float.isFinite(yaw)) {
            var box = collisionBoxAtYaw(yaw);
            if (!level().isClientSide && isAddedToWorld() && !level().noCollision(this, box)) return;
            super.setYRot(yaw);
            setBoundingBox(box);
        } else super.setYRot(yaw);
    }
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().expandTowards(0, extraLayers() * growth() * getScale(), 0).inflate(growth()*getScale());
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (GROWTH.equals(key) || ANTENNA.equals(key)) refreshDimensions();
    }

    public SlimeVariant variant() {
        if (getType() == com.stardew.craft.entity.ModEntities.TIGER_SLIME.get()) return SlimeVariant.TIGER;
        return getType() == com.stardew.craft.entity.ModEntities.FROST_JELLY.get() ? SlimeVariant.FROST
                : getType() == com.stardew.craft.entity.ModEntities.SLUDGE.get() ? SlimeVariant.SLUDGE : SlimeVariant.GREEN;
    }
    public boolean frostRush() { return entityData.get(FROST_RUSH); }

    @Override public void tick() {
        if (tickCount <= 1 && level() instanceof ServerLevel server
                && com.stardew.craft.farm.FarmSlimeRange.escaped(server, getUUID())) {
            discard();
            return;
        }
        if (level() instanceof ServerLevel server && tickCount % 20 == 0 && persistentWorldSlime()
                && com.stardew.craft.farm.SlimeHutchRoom.at(server, blockPosition()) == null) {
            // Free-range slimes may spend several mornings in unloaded chunks.
            int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
            if (lastGrowthDay == 0) lastGrowthDay = today;
            while (lastGrowthDay < today) {
                breeding.advanceDay();
                lastGrowthDay++;
            }
        }
        if (IslandTigerGrove.expired(this)) {
            discard();
            return;
        }
        super.tick();
        if (!level().isClientSide && initialized()) syncExpression();
    }

    public int faceFrame() { return entityData.get(FACE); }
    public int courtshipSignal() { return isAlive() ? entityData.get(COURTSHIP) : 0; }

    private void syncExpression() {
        int frame = 0;
        if (phase() == CHARGE) frame = 1;
        else if (focused) frame = 3;
        else if (sourceHitRecoveryActive() || hurtTime > 0) frame = 2;
        if (monsterState().stats().isDangerous() && variant() != SlimeVariant.TIGER) frame += 4;
        entityData.set(FACE, (byte) (breeding.adult() ? frame : -1));
        entityData.set(COURTSHIP, breeding.signal());
    }

    public float frostGlow(float partialTick) {
        if (!frostRush()) return 0;
        double step = ((level().getGameTime() - entityData.get(FROST_RUSH_START) + partialTick) * 3) % 14;
        return (float) com.stardew.craft.port.PortJava.clamp(step <= 7 ? step * .15 : 1 - (step - 7) * .15, 0, 1);
    }
    private int quarrySpeed;
    private double walkPixels() {
        return quarrySpeed>0 ? quarrySpeed : GreenSlimeRules.WALK_PIXELS + (frostRush() ? 2 : 0);
    }

    public void quarryMineral(boolean copper) {
        int value=random.nextInt(120,200);
        entityData.set(COLOR,copper ? (value<<16)|(value/2<<8)|value/4 : value*0x010101);
        quarrySpeed=copper ? (int)GreenSlimeRules.WALK_PIXELS+2 : 1;
        if (copper) setHealth(Math.max(1,(int)(getHealth()*.5f)));
        var ore=new ResourceLocation(copper ? "stardewcraft:copper_ore" : "stardewcraft:iron_ore");
        while (random.nextDouble()<.33) monsterState().addBornDrop(ore);
    }
    @Override protected ResourceLocation definitionId() {
        return offspringDefinition != null ? offspringDefinition : new ResourceLocation("stardewcraft", variant().id());
    }
    @Override protected boolean acceptsSavedDefinition(MonsterState saved) {
        // mateWith keeps the parent's name but parses a separate stat/drop table from birth RGB.
        // A witch can later recolor the slime, so its current tint cannot recover that table.
        if (saved.context().source() != MonsterSpawnContext.Source.OFFSPRING || variant() == SlimeVariant.TIGER)
            return saved.identity().equals(new ResourceLocation("stardewcraft", variant().id()));
        for (var table : SlimeVariant.values()) {
            if (table != SlimeVariant.TIGER
                    && saved.identity().equals(new ResourceLocation("stardewcraft", table.id()))) return true;
        }
        return false;
    }

    void initializeOffspring(MonsterSpawnContext context, int color) {
        if (variant() == SlimeVariant.TIGER) {
            offspringColor = 0xffffff;
            initialize(context);
            return;
        }
        offspringColor = color;
        offspringDefinition = new ResourceLocation("stardewcraft", SlimeVariant.offspringStats(color).id());
        initialize(context);
    }
    public void initialize(int floor) {
        if (!initialized() && level() instanceof ServerLevel server) {
            initialize(MonsterSpawnContext.capture(server, MonsterSpawnContext.Source.WORLD, floor));
        }
    }
    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        int floor = context.floor();
        specialNumber = random.nextInt(100);
        // parseMonsterInfo: base-drop rolls precede progression; source MaxHealth stays unchanged.
        var resolved = MonsterStatResolver.base(definition, context, random);
        int health = resolved.initialHealth(), damage = (int) resolved.combat().getDamage();
        int resilience = (int) resolved.combat().getResilience();
        float miss = resolved.combat().getMissChance();
        male = random.nextDouble() < .49;
        leftDrift = random.nextBoolean();
        breeding.initialize();
        boolean offspring = context.source() == MonsterSpawnContext.Source.OFFSPRING;
        entityData.set(COLOR, offspring ? offspringColor : variant().rollColor(random, floor));
        marked = !offspring && !variant().skull(floor) && random.nextDouble() < .01 && GreenSlimeRules.canBeMarked(variant() == SlimeVariant.TIGER ? 0 : floor);
        if (marked) {
            entityData.set(COLOR, variant().markedColor());
            addTag(OrdinaryMineSpecialLoot.TAG);
        }
        if (variant() == SlimeVariant.FROST) addTag("sd_tier_2");
        if (variant() == SlimeVariant.SLUDGE) addTag("sd_tier_3");
        if (!offspring && variant().skull(floor)) {
            health *= 2;
            addTag("sd_tier_skull");
            while (random.nextDouble() < .08) monsterState().addBornDrop(new ResourceLocation("stardewcraft:iridium_ore"));
            if (random.nextDouble() < .009) monsterState().addBornDrop(new ResourceLocation("stardewcraft:iridium_bar"));
        }
        if (variant() != SlimeVariant.TIGER) health = GreenSlimeRules.health(health, marked, male);
        if (!offspring && variant() != SlimeVariant.TIGER) {
            rollBirthEgg(floor);
            if (floor == AQUA_SLIME) {
                aquaDrops();
                health *= 2;
            } else {
                rollGolden(com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
            }
        }
        setInitialHealth(health);
        replaceCombatStats(MonsterStats.builder().damage(variant() == SlimeVariant.TIGER ? damage : GreenSlimeRules.damage(damage, marked, male))
                .resilience(resilience).missChance(miss).experience(definition.experience()).build());
        syncAntenna();
    }
    @Override protected void onDangerousSpawn(MonsterSpawnContext context) {
        int floor=context.floor();
        int color;
        if (floor<40) color=(random.nextInt(40,70)<<16)|(random.nextInt(100,190)<<8)|255;
        else if (floor<80) color=0x00b478;
        else if (floor<120) color=(random.nextInt(180,250)<<16)|0x1478;
        else color=(random.nextInt(120,180)<<16)|0x14ff;
        entityData.set(COLOR,color);
    }
    void setSourceStats(int health, int damage, int resilience, float miss) {
        setInitialHealth(health);
        var previous = monsterState().stats();
        replaceCombatStats(MonsterStats.builder().damage(damage).resilience(resilience)
                .missChance(miss).experience(previous.getExperience()).isDangerous(previous.isDangerous()).build());
    }
    public boolean male() { return male; }
    public int antenna() { return entityData.get(ANTENNA); }
    @Override public boolean addTag(String tag) {
        boolean added = super.addTag(tag);
        if (added && OrdinaryMineSpecialLoot.TAG.equals(tag)) syncAntenna();
        return added;
    }

    @Override public boolean removeTag(String tag) {
        boolean removed = super.removeTag(tag);
        if (removed && OrdinaryMineSpecialLoot.TAG.equals(tag)) syncAntenna();
        return removed;
    }

    void syncAntenna() {
        // Both the slime constructor and the room can award the special item.
        // Only the constructor roll changes the body color and combat stats.
        resize(growth(), GreenSlimeRules.antenna(male, getTags().contains(OrdinaryMineSpecialLoot.TAG), breeding.adult()));
    }
    SlimeBreeding breeding() { return breeding; }
    public void advanceSlimeDay(int day) {
        breeding.advanceDay();
        lastGrowthDay = day;
    }

    private boolean persistentWorldSlime() {
        return isPersistenceRequired() && initialized() && monsterState().context().generation() == null
                && !getTags().contains(com.stardew.craft.farm.WildernessFarmMonsterService.MOB_TAG);
    }

    @Override protected boolean shouldDespawnInPeaceful() {
        return !persistentWorldSlime() && super.shouldDespawnInPeaceful();
    }
    void growth(float value) { resize(value, antenna()); }

    private void resize(float size, int tip) {
        if (size == growth() && tip == antenna()) return;
        if (!isAddedToWorld()) {
            entityData.set(GROWTH, size);
            entityData.set(ANTENNA, tip);
            return;
        }
        // Vanilla refreshDimensions fits a square. A diagonally facing gel has a
        // wider rectangular footprint and can otherwise expand into a plinth.
        var next = GreenSlimeRules.collisionBox(getX(), getY(), getZ(), getYRot(), size * getScale(), tip);
        var feet = position();
        if (level().getBlockCollisions(this, next).iterator().hasNext()) {
            double dx = Math.max(0, next.getXsize() - getBoundingBox().getXsize());
            double dz = Math.max(0, next.getZsize() - getBoundingBox().getZsize());
            var center = next.getCenter();
            var search = net.minecraft.world.phys.shapes.Shapes.create(
                    net.minecraft.world.phys.AABB.ofSize(center, dx + 1e-5, 1e-6, dz + 1e-5));
            var clear = level().findFreePosition(this, search, center,
                    next.getXsize() + 1e-6, next.getYsize(), next.getZsize() + 1e-6);
            if (clear.isEmpty()) return; // Retry the desired growth after moving out of a narrow gap.
            var shift = clear.get().subtract(center).multiply(1, 0, 1);
            if (level().getBlockCollisions(this, next.move(shift)).iterator().hasNext()
                    || level().getBlockCollisions(this, getBoundingBox().expandTowards(shift)).iterator().hasNext()) return;
            feet = feet.add(shift);
        }
        entityData.set(GROWTH, size);
        entityData.set(ANTENNA, tip);
        setPos(feet);
    }
    public float growth() { return entityData.get(GROWTH); }
    /** BigSlime creates ordinary adults at a smaller permanent scale, not breeding babies. */
    void fromBigSlime(float scale,double x,double z) {
        breeding.adultScale(scale);slideX=x;slideZ=z;
    }
    void startChild() {
        marked = focused = false;
        firstGeneration = false; specialNumber = 0;
        removeTag(OrdinaryMineSpecialLoot.TAG);
        breeding.child();
        syncAntenna();
        syncExpression();
        slipperiness = 8;
    }
    public int sourceFloor() { return initialized() ? monsterState().context().floor() : 1; }
    public int color() { return entityData.get(COLOR); }

    /** WitchEvent changes the visible and inheritable color only. */
    public void applyWitchColor(int rgb) {
        entityData.set(COLOR, rgb);
    }
    void phase(int value) { startAction(value, false); }
    @Override protected void customServerAiStep() {
        initialize(variant() == SlimeVariant.FROST ? 40 : variant() == SlimeVariant.SLUDGE ? 80 : 1);
        ageTicks++;
        if (recoveryTicks > 0) recoveryTicks--;
        var nearest = level().getNearestPlayer(getX(), getY(), getZ(), focused ? 64 : 4,
                p -> p instanceof net.minecraft.world.entity.player.Player player && player.isAlive()
                        && !player.isCreative() && !player.isSpectator() && !player.hasEffect(ModMobEffects.AVOID_MONSTERS.get())
                        && com.stardew.craft.mining.QuarryPopulation.canTarget(this,player)
                        && sharesVolcanoRoom(player) && hasLineOfSight(player));
        if (nearest != null && (!nearest.isAlive() || nearest.isCreative() || nearest.isSpectator()
                || nearest.hasEffect(ModMobEffects.AVOID_MONSTERS.get()))) nearest = null;
        setTarget(nearest);
        var target = getTarget(); // Target events (including garlic oil) remain authoritative.
        if (phase() == CHARGE) {
            if (target == null) phase(REST);
            else if (phaseTicks >= GreenSlimeRules.CHARGE_TICKS) {
                Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                slideX = (int) (toward.x * (30 + random.nextInt(40)) / 2);
                slideZ = (int) (toward.z * (30 + random.nextInt(40)) / 2);
                slipperiness = 10;
                phase(DASH);
                playSound(ModSounds.MONSTER_SLIME_JUMP.get(), 1, 1);
            }
        }
        boolean mating = breeding.tick();
        if (mating) residualAnimation = 10;
        double beforeX = getX(), beforeZ = getZ();
        for (int step = 0; step < GreenSlimeRules.SOURCE_STEPS_PER_TICK; step++) {
            if (slideX != 0 || slideZ != 0) {
                double x = getX(), z = getZ();
                move(MoverType.SELF, new Vec3(slideX / 64, 0, slideZ / 64));
                boolean blocked = Math.abs(getX() - x - slideX / 64) > .00001
                        || Math.abs(getZ() - z - slideZ / 64) > .00001;
                slideX = GreenSlimeRules.decay(slideX, slipperiness, blocked);
                slideZ = GreenSlimeRules.decay(slideZ, slipperiness, blocked);
            } else if (!mating && target == null && recoveryTicks == 0 && phase() <= WALK) {
                // Monster.defaultMovementBehavior: jitteriness .01 * 1.8 per source frame,
                // four cardinal directions and two stop choices. MC adds ledge safety.
                if (random.nextDouble() < .018) wanderDirection = random.nextInt(6);
                if (wanderDirection < 4) {
                    double speed = walkPixels() / 64;
                    double dx = wanderDirection == 1 ? speed : wanderDirection == 3 ? -speed : 0;
                    double dz = wanderDirection == 2 ? speed : wanderDirection == 0 ? -speed : 0;
                    var wanderStep = new Vec3(dx, 0, dz);
                    var ground = net.minecraft.core.BlockPos.containing(getX() + dx, getY() - .05, getZ() + dz);
                    if (level().noCollision(this, getBoundingBox().move(wanderStep))
                            && !level().getBlockState(ground).getCollisionShape(level(), ground).isEmpty()) {
                        move(MoverType.SELF, wanderStep);
                        setYRot((float) Math.toDegrees(Math.atan2(-dx, dz))); yBodyRot = getYRot();
                    } else wanderDirection = 4;
                }
            } else if (!mating && target != null && phase() <= WALK && recoveryTicks == 0) {
                Vec3 delta = target.position().subtract(position());
                // Four-way pursuit; MC collision resolves actual walls, steps and uneven terrain.
                boolean horizontal = Math.abs(delta.x) > Math.abs(delta.z);
                double speed = walkPixels() / 64 * getAttributeValue(Attributes.MOVEMENT_SPEED) / .25;
                double dx = horizontal ? Math.signum(delta.x) * speed : 0;
                double dz = horizontal ? 0 : Math.signum(delta.z) * speed;
                move(MoverType.SELF, new Vec3(dx, 0, dz));
                if (horizontalCollision) move(MoverType.SELF, new Vec3(horizontal ? 0 : Math.signum(delta.x) * speed,
                        0, horizontal ? Math.signum(delta.z) * speed : 0));
                setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
                yBodyRot = getYRot();
                if (!focused && random.nextDouble() < .1) {
                    double drift = (leftDrift ? -1 : 1) * speed;
                    move(MoverType.SELF, new Vec3(horizontal ? 0 : drift, 0, horizontal ? drift : 0));
                    if (random.nextDouble() < .08) leftDrift = !leftDrift;
                } else if (extraLayers() == 0 && GreenSlimeRules.canCharge(ageTicks, focused) && random.nextDouble() < .01) {
                    boolean rush = variant().rushInsteadOfJump(variant() == SlimeVariant.FROST ? random.nextDouble() : 1);
                    if (rush && !frostRush()) entityData.set(FROST_RUSH_START, level().getGameTime());
                    entityData.set(FROST_RUSH, rush);
                    if (!rush) phase(CHARGE);
                }
            }
        }
        if (phase() == DASH && Math.abs(slideX) + Math.abs(slideZ) < 1) phase(LAND);
        if (phase() == LAND && phaseTicks >= 7) phase(REST);
        if (phase() <= WALK) {
            if (Math.abs(getX() - beforeX) + Math.abs(getZ() - beforeZ) > .0001) residualAnimation = 10;
            else if (residualAnimation > 0) residualAnimation--;
            phase(residualAnimation > 0 ? WALK : REST);
        }
        if (target instanceof ServerPlayer player && getBoundingBox().intersects(player.getBoundingBox())
                && !EquipmentResolver.getMergedStats(player).hasSlimeCharmer()) {
            // The common player boundary gates contact effects before this hit can trigger Yoba.
            var attack = MonsterDamageSource.contact(this);
            player.hurt(attack, attack.baseDamage());
        }
    }
    @Override public void onAcceptedContact(ServerPlayer player) { SlimeContactEffects.onAcceptedContact(this, player); }
    @Override public void knockback(double strength, double x, double z) {
        if (lastLayerHit != level().getGameTime()) super.knockback(strength, x, z);
    }

    public boolean layerIntercepts(DamageSource source) {
        return extraLayers() > 0 && (source.getEntity() != null
                || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION));
    }

    public void shedLayer(ServerLevel server, DamageSource source) {
        var origin = source.getSourcePosition();
        Vec3 direction = origin == null ? Vec3.ZERO : position().subtract(origin);
        com.stardew.craft.entity.projectile.DetachedSlimeEntity.launch(server, this, direction);
        setExtraLayers(extraLayers() - 1);
        lastLayerHit = server.getGameTime();
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        float before = getHealth();
        boolean accepted = super.hurt(source, amount);
        if (getHealth() < before && !level().isClientSide && isAlive()) {
            phase(REST);
            slideX = slideZ = 0;
            slipperiness = 3;
            recoveryTicks = 2;
            if (male && !focused && random.nextDouble() < .025) {
                focused = true;
                int damage = (int) getAttributeValue(Attributes.ATTACK_DAMAGE);
                var stats = monsterState().stats();
                replaceCombatStats(MonsterStats.builder().damage(damage + damage / 2).resilience(stats.getResilience())
                        .missChance(stats.getMissChance()).experience(stats.getExperience()).isDangerous(stats.isDangerous()).build());
            }
            shedChips(source);
        }
        return accepted;
    }
    private void shedChips(DamageSource source) {
        if (!(level() instanceof ServerLevel server)) return;
        var origin = source.getSourcePosition();
        double direction = origin == null ? random.nextDouble() * Math.PI * 2
                : Math.atan2(getZ() - origin.z, getX() - origin.x);
        var chip = ColorParticleOption.create(ModParticles.SLIME_CHIP.get(), 0xff000000 | color());
        for (int count = 1 + random.nextInt(2); count > 0; count--) {
            server.sendParticles(chip, getX(), getY() + .266, getZ(), 0,
                    random.nextInt(1 << 24), direction, variant() == SlimeVariant.TIGER ? 1 : 0, 1);
        }
    }

    /** Oversized GreenSlimes survive their first lethal hit. Keep their identity and mine ownership. */
    public boolean splitInsteadOfDeath(ServerLevel server, DamageSource source) {
        if (!initialized() || growth() <= 1.8f || source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)) return false;
        breeding.separate();
        setHealth(10);
        breeding.adultScale(growth() * 2 / 3);
        int floor = sourceFloor();
        var type = floor >= 80 ? ModEntities.SLUDGE : floor >= 40 ? ModEntities.FROST_JELLY : ModEntities.GREEN_SLIME;
        var origin = source.getSourcePosition();
        var away = origin == null ? Vec3.ZERO : position().subtract(origin).multiply(1, 0, 1).normalize().scale(30);
        int count = random.nextInt(3, 5);
        for (int i = 0; i < count; i++) {
            var child = type.get().create(server);
            if (child == null) continue;
            child.moveTo(getX() + i * getBoundingBox().getXsize(), getY(), getZ(), getYRot(), 0);
            child.initialize(monsterState().context().offspring());
            child.fromBigSlime(random.nextInt(70, 85) / 100f, away.x + random.nextInt(-20, 20), away.z + random.nextInt(-20, 20));
            if (server.getBlockCollisions(child, child.getBoundingBox()).iterator().hasNext()
                    || server.noCollision(child, child.getBoundingBox().move(0, -.1, 0))) child.setPos(position());
            if (isPersistenceRequired()) child.setPersistenceRequired();
            MonsterFactory.addOffspring(server, child);
        }
        return true;
    }

    @Override public void handleEntityEvent(byte event) {
        if (event != 60) super.handleEntityEvent(event);
    }

    @Override protected void onFinalDeath(DamageSource source) {
        breeding.separate();
        playSound(ModSounds.MONSTER_SLIME_HIT.get(), 1, 1);
        splash(0, 0, 0);
        splash(0, -.25, 0);
        splash(100, 0, .25);
        splash(200, .25, 0);
        IslandTigerGrove.onFinalDeath(this, source);
    }
    private void splash(int delay, double side, double forward) {
        var effect = ColorParticleOption.create(ModParticles.SLIME_DEATH.get(), 0xff000000 | color());
        ((ServerLevel) level()).sendParticles(effect, getX(), getY() + .5625, getZ(), 0, delay, side, forward, 1);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.MONSTER_SLIME_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.SLIMEDEAD.get(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SlimeGrowthDay", lastGrowthDay);
        tag.putFloat("SlimeFittedSize", growth());
        tag.putInt("SlimeFittedTip", antenna());
        breeding.save(tag);
        if (quarrySpeed>0) tag.putInt("QuarrySpeed",quarrySpeed);
        tag.putInt("SlimeColor", color());
        tag.putBoolean("SlimeFrostRush", frostRush());
        tag.putLong("SlimeFrostRushTicks", Math.max(0, level().getGameTime() - entityData.get(FROST_RUSH_START)));
        tag.putBoolean("SlimeMale", male);
        tag.putBoolean("SlimeMarked", marked);
        tag.putBoolean("SlimeFocused", focused);
        tag.putBoolean("SlimeLeftDrift", leftDrift);
        tag.putInt("SlimeAgeTicks", ageTicks);
        tag.putInt("SlimeWanderDirection", wanderDirection);
        tag.putInt("SlimeLayers", extraLayers());
        tag.putInt("SlimeSpecialNumber", specialNumber);
        if (!eggFarms.isEmpty()) {
            var farms = new ListTag();
            for (var farm : eggFarms) farms.add(NbtUtils.createUUID(farm));
            tag.put("BirthEggFarms", farms);
        }
        tag.putBoolean("SlimeFirstGeneration", firstGeneration);
        tag.putInt("SlimeRecoveryTicks", recoveryTicks);
        tag.putInt("SlimeResidualAnimation", residualAnimation);
        tag.putDouble("SlimeSlideX", slideX);
        tag.putDouble("SlimeSlideZ", slideZ);
        tag.putInt("SlimeSlipperiness", slipperiness);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        lastGrowthDay = tag.getInt("SlimeGrowthDay");
        breeding.load(tag);
        quarrySpeed=tag.getInt("QuarrySpeed");
        if (initialized()) entityData.set(COLOR, tag.getInt("SlimeColor"));
        entityData.set(FROST_RUSH, variant() == SlimeVariant.FROST && tag.getBoolean("SlimeFrostRush"));
        entityData.set(FROST_RUSH_START, level().getGameTime() - Math.max(0, tag.getLong("SlimeFrostRushTicks")));
        male = tag.getBoolean("SlimeMale"); marked = tag.getBoolean("SlimeMarked");
        if (tag.contains("SlimeFittedSize")) {
            // A confined juvenile may still be waiting for enough space on reload.
            resize(tag.getFloat("SlimeFittedSize"), tag.getInt("SlimeFittedTip"));
        } else syncAntenna();
        focused = tag.getBoolean("SlimeFocused"); leftDrift = tag.getBoolean("SlimeLeftDrift");
        ageTicks = tag.getInt("SlimeAgeTicks");
        setExtraLayers(tag.getInt("SlimeLayers"));
        specialNumber = tag.getInt("SlimeSpecialNumber");
        entityData.set(PRISM, getTags().contains("sd_mob_prismatic_slime") ? specialNumber : -1);
        eggFarms = tag.getList("BirthEggFarms", Tag.TAG_INT_ARRAY).stream().map(NbtUtils::loadUUID).toList();
        firstGeneration = !tag.contains("SlimeFirstGeneration") || tag.getBoolean("SlimeFirstGeneration");
        wanderDirection = tag.contains("SlimeWanderDirection") ? com.stardew.craft.port.PortJava.clamp(tag.getInt("SlimeWanderDirection"), 0, 5) : 4;
        recoveryTicks = tag.getInt("SlimeRecoveryTicks");
        residualAnimation = tag.getInt("SlimeResidualAnimation");
        slideX = tag.getDouble("SlimeSlideX"); slideZ = tag.getDouble("SlimeSlideZ");
        slipperiness = tag.contains("SlimeSlipperiness") ? tag.getInt("SlimeSlipperiness") : 3;
        if (initialized()) syncExpression();
    }
}
