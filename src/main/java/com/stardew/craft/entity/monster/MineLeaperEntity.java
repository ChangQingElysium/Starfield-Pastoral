package com.stardew.craft.entity.monster;

import com.stardew.craft.combat.MonsterStats;
import com.stardew.craft.combat.skill.runtime.WeaponSkillMovementControl;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.monster.MineMonsterSight;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterDefinition;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.MonsterStatResolver;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class MineLeaperEntity extends StardewMonsterEntity {
    public static final String ID = "leaper";
    public static final int IDLE = 0, LEAP = 1, LAND = 2;
    static final int LEAP_TICKS = 15;
    private static final double[] APEX_HEIGHTS = {3, 2, 1, .5};
    private static final ResourceLocation DEFINITION = new ResourceLocation("stardewcraft", ID);
    private Leap leap;
    private int leapTick;
    private int restMs;

    private record Leap(Vec3 from, Vec3 to, double height) {
        Vec3 position(int tick) {
            double progress = tick / (double) LEAP_TICKS;
            return tick == LEAP_TICKS ? to : from.lerp(to, progress).add(0, height * Math.sin(Math.PI * progress), 0);
        }
    }

    public MineLeaperEntity(EntityType<? extends MineLeaperEntity> type, Level level) {
        super(type, level);
    }

    @Override protected ResourceLocation definitionId() { return DEFINITION; }
    @Override protected void registerGoals() {}
    @Override public boolean isPushable() { return false; }
    @Override public void push(Entity other) {}
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(.45); }

    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var source = MonsterStatResolver.base(definition, context, random);
        var stats = source.combat();
        // Spider already counts as difficulty one. Apply only the additional mine difficulty.
        if (context.difficulty() > 1 && (context.source() == MonsterSpawnContext.Source.ORDINARY_MINE
                || context.source() == MonsterSpawnContext.Source.SKULL_CAVERN)) {
            var harder = MonsterStatResolver.dangerous(definition.health(), stats, context.difficulty() - 1);
            setSourceMaximumAndRefill(harder.initialHealth());
            replaceCombatStats(harder.combat());
        } else {
            setInitialHealth(source.initialHealth());
            replaceCombatStats(MonsterStats.builder().damage(stats.getDamage()).resilience(stats.getResilience())
                    .missChance(stats.getMissChance()).experience(stats.getExperience()).isDangerous(true).build());
        }
        addTag("sd_mob_leaper");
        restMs = random.nextInt(1000, 1500);
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        // Position updates arrive every tick; keep them aligned with the synced launch and landing clips.
        super.lerpTo(x, y, z, yaw, pitch, 1, teleport);
    }

    @Override public void travel(Vec3 input) {
        if (leap == null) super.travel(Vec3.ZERO);
        else setDeltaMovement(Vec3.ZERO);
    }

    @Override protected void customServerAiStep() {
        var server = (ServerLevel) level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(server, MonsterSpawnContext.Source.WORLD, 55));
        if (!isAlive()) return;
        boolean locked = WeaponSkillMovementControl.isLocked(this, server.getGameTime());
        if (leap != null) {
            if (locked) finishLeap(false);
            else advanceLeap();
        } else if (onGround() && !locked) {
            if (phase() == LAND && phaseTicks >= 5) startAction(IDLE, false);
            restMs -= 50;
            if (restMs <= 0) chooseLeap();
        }
        for (var player : server.players()) {
            if (validTarget(player) && getBoundingBox().intersects(player.getBoundingBox())) {
                var attack = MonsterDamageSource.contact(this);
                player.hurt(attack, attack.baseDamage());
            }
        }
    }

    private boolean validTarget(Player player) {
        var context = monsterState().context();
        return player.isAlive() && !player.isSpectator() && !player.isCreative()
                && (context.generation() == null || context.isOnFloor(player.blockPosition()));
    }

    private void chooseLeap() {
        var context = monsterState().context();
        var layout = context.generation() == null ? null : OrdinaryMineLayout.load((ServerLevel) level(), context.address());
        BlockPos here = blockPosition();
        int standingY = layout == null ? here.getY() : layout.position(context.address(), 0, 0).getY();
        var target = level().getNearestPlayer(getX(), getY(), getZ(), 5,
                entity -> entity instanceof Player player && validTarget(player) && MineMonsterSight.sees(this, player, 5));
        if (target != null) {
            boolean toward = random.nextFloat() < .6F;
            BlockPos center = toward ? target.blockPosition() : here;
            var tile = new BlockPos(center.getX() + random.nextInt(-1, 2), standingY, center.getZ() + random.nextInt(-1, 2));
            if (tryLeap(tile, layout)) {
                restMs = toward ? random.nextInt(1250, 1500) : random.nextInt(100, 200);
                return;
            }
        }
        for (int i = 0; i < 8; i++) {
            int dx = random.nextInt(-4, 5), dz = random.nextInt(-4, 5);
            if ((dx != 0 || dz != 0) && tryLeap(new BlockPos(here.getX() + dx, standingY, here.getZ() + dz), layout)) {
                restMs = random.nextInt(600, 1500);
                return;
            }
        }
        restMs = random.nextInt(250, 500);
    }

    private boolean tryLeap(BlockPos tile, OrdinaryMineLayout layout) {
        if (layout != null) {
            var context = monsterState().context();
            if (!context.isOnFloor(tile)) return false;
            var origin = layout.position(context.address(), 0, 0);
            int x = tile.getX() - origin.getX(), z = tile.getZ() - origin.getZ();
            var cell = layout.cell(x, z);
            if (cell == null || !cell.reachable() || !cell.solid() || layout.blocksSight(x, z)) return false;
        }
        return startLeap(tile);
    }

    boolean startLeap(BlockPos tile) {
        Vec3 to = Vec3.atBottomCenterOf(tile);
        if (!canStand(to)) return false;
        Vec3 from = position();
        for (double height : APEX_HEIGHTS) {
            var candidate = new Leap(from, to, height);
            if (!canTraverse(candidate)) continue;
            leap = candidate;
            leapTick = 0;
            setDeltaMovement(Vec3.ZERO);
            setOnGround(false);
            var direction = to.subtract(from);
            if (direction.horizontalDistanceSqr() > 1e-6) {
                float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
                setYRot(yaw);
                yBodyRot = yaw;
                setYHeadRot(yaw);
            }
            startAction(LEAP, true);
            playSound(ModSounds.CROW_FLAP.get(), .65F, 1F);
            return true;
        }
        return false;
    }

    private boolean canStand(Vec3 feet) {
        var body = getBoundingBox().move(feet.subtract(position()));
        if (!MonsterSpace.loaded(this, body.move(0, -.0625, 0))
                || !level().getFluidState(BlockPos.containing(feet)).isEmpty()
                || MonsterSpace.blocks(this, body, Vec3.ZERO) != null) return false;
        var support = MonsterSpace.blocks(this, body, new Vec3(0, -.0625, 0));
        return support != null && support.normal().y > 0;
    }

    private boolean canTraverse(Leap candidate) {
        Vec3 previous = candidate.from();
        var room = monsterState().context();
        for (int tick = 1; tick <= LEAP_TICKS; tick++) {
            Vec3 next = candidate.position(tick);
            if ((room.generation() != null && !room.isOnFloor(BlockPos.containing(next)))
                    || !clearStep(getBoundingBox().move(previous.subtract(position())), next.subtract(previous), tick == LEAP_TICKS))
                return false;
            previous = next;
        }
        return true;
    }

    private boolean clearStep(AABB body, Vec3 step, boolean landing) {
        var collision = MonsterSpace.blocks(this, body, step);
        return collision == null || landing && collision.fraction() >= 1 - 1e-7 && collision.normal().y > 0;
    }

    void advanceLeap() {
        int nextTick = leapTick + 1;
        Vec3 next = leap.position(nextTick);
        boolean landing = nextTick == LEAP_TICKS;
        if (!clearStep(getBoundingBox(), next.subtract(position()), landing) || landing && !canStand(next)) {
            finishLeap(false);
            return;
        }
        setPos(next.x, next.y, next.z);
        leapTick = nextTick;
        if (landing) finishLeap(true);
    }

    private void finishLeap(boolean landed) {
        leap = null;
        leapTick = 0;
        setDeltaMovement(Vec3.ZERO);
        if (landed) {
            setOnGround(true);
            if (!level().getEntities(this, getBoundingBox(), other -> other instanceof StardewMonsterEntity mob && mob.isAlive()).isEmpty())
                restMs = 100;
            startAction(LAND, true);
        } else {
            // A block was placed along an airborne path. Drop at the last safe position.
            restMs = 100;
            startAction(IDLE, true);
        }
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return (phase() == LEAP && !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD))
                || super.isInvulnerableTo(source);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        float previous = getHealth();
        boolean accepted = super.hurt(source, amount);
        if (accepted && isAlive() && getHealth() < previous && level() instanceof ServerLevel server) {
            server.sendParticles(new DustParticleOptions(new Vector3f(.24F, .59F, .60F), .65F),
                    getX(), getY() + .27, getZ(), server.getRandom().nextInt(1, 3), .14, .08, .14, .055);
        }
        return accepted;
    }

    @Override protected void onFinalDeath(DamageSource source) {
        leap = null;
        startAction(IDLE, false);
        playSound(ModSounds.MONSTER_CRAB_DEATH.get(), .85F, 1F);
        ((ServerLevel) level()).sendParticles(new DustParticleOptions(new Vector3f(.45F, .13F, .13F), .92F),
                getX(), getY() + .25, getZ(), 20, .26, .20, .26, .035);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("LeapRestMs", restMs);
        if (leap != null) {
            var flight = new CompoundTag();
            writePosition(flight, "From", leap.from());
            writePosition(flight, "To", leap.to());
            flight.putDouble("Height", leap.height());
            flight.putInt("Tick", leapTick);
            tag.put("Leap", flight);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        restMs = Math.max(0, tag.getInt("LeapRestMs"));
        leap = null;
        leapTick = 0;
        if (phase() != LEAP) return;
        var flight = tag.getCompound("Leap");
        int tick = flight.getInt("Tick");
        double height = flight.getDouble("Height");
        if (tag.contains("Leap") && tick >= 0 && tick < LEAP_TICKS && height > 0 && height <= 3) {
            leap = new Leap(readPosition(flight, "From"), readPosition(flight, "To"), height);
            leapTick = tick;
        } else {
            finishLeap(false);
        }
    }

    private static void writePosition(CompoundTag tag, String prefix, Vec3 position) {
        tag.putDouble(prefix + "X", position.x);
        tag.putDouble(prefix + "Y", position.y);
        tag.putDouble(prefix + "Z", position.z);
    }

    private static Vec3 readPosition(CompoundTag tag, String prefix) {
        return new Vec3(tag.getDouble(prefix + "X"), tag.getDouble(prefix + "Y"), tag.getDouble(prefix + "Z"));
    }
}
