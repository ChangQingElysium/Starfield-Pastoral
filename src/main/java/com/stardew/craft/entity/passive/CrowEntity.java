package com.stardew.craft.entity.passive;

import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** A morning visitor. Crop loss is settled once by the farm, never by its animation. */
@SuppressWarnings("null")
public class CrowEntity extends Mob implements AnimatedModel {

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(CrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DETAIL =
            SynchedEntityData.defineId(CrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(CrowEntity.class, EntityDataSerializers.LONG);

    public static final int STATE_PECKING      = 0;
    public static final int STATE_FLYING_AWAY  = 1;
    public static final int STATE_SLEEPING     = 2;
    public static final int STATE_STOPPED      = 3;

    static final int STATE_WAKING = 4;
    static final int STATE_HOPPING = 5;

    private static final double FLEE_RANGE     = 4.0;
    private static final double FLEE_RANGE_SQR = FLEE_RANGE * FLEE_RANGE;
    private static final int    DEFAULT_LIFETIME_TICKS = 600; // 30s
    private static final int    MAX_FLEE_TICKS         = 200; // 10s safety

    // 速度常量（SDV 原版按 60fps，已换算到 20tps × 1block=64px）
    private static final double FLEE_VX  = 0.28;  // 水平 0.28 b/tick ≈ 5.6 b/s
    private static final double FLEE_VY  = 0.094; // 垂直 0.094 b/tick ≈ 1.88 b/s
    private static final double HOP_VY   = 0.32;  // 跳跃初速度
    private static final double GRAVITY  = 0.04;  // 自由下落
    private static final double AIR_FRIC = 0.7;   // 空中水平摩擦

    private int    lifetimeTicks    = DEFAULT_LIFETIME_TICKS;
    private int    stateTimer       = 0;
    private double fleeDirX         = 0.0;
    private double fleeDirZ         = 0.0;


    public CrowEntity(EntityType<? extends CrowEntity> type, Level level) {
        super(type, level);
        this.setInvulnerable(true);
        this.setNoAi(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, STATE_PECKING);
        this.entityData.define(DETAIL, 1);
        this.entityData.define(START, 0L);
    }

    public int getCrowState() { return entityData.get(DATA_STATE); }

    public void setCrowState(int state) {
        begin(state, state == STATE_PECKING ? 1 + random.nextInt(4) : 0, 0);
    }

    private void begin(int state, int detail, int elapsedTicks) {
        stateTimer = elapsedTicks;
        entityData.set(DATA_STATE, state);
        entityData.set(DETAIL, detail);
        entityData.set(START, level().getGameTime() - stateTimer);
    }

    public void setLifetimeTicks(int t) { this.lifetimeTicks = t; }

    @Override public boolean hurt(@Nonnull DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(@Nonnull net.minecraft.world.entity.Entity other) { /* noop */ }
    @Override protected void pushEntities() { /* noop */ }
    @Override public boolean removeWhenFarAway(double distSqr) { return true; }

    /** 关闭 vanilla travel()：手动管理 deltaMovement / 重力 / 摩擦。 */
    @Override
    public void travel(@Nonnull Vec3 input) { /* manual control in tick() */ }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        stateTimer++;
        if (lifetimeTicks > 0) {
            lifetimeTicks--;
            if (lifetimeTicks <= 0 && getCrowState() != STATE_FLYING_AWAY) {
                triggerFlee(null);
            }
        }
        // Rebase after chunk suspension. During normal ticking this value stays constant.
        entityData.set(START, level().getGameTime() - stateTimer);

        int state = getCrowState();
        if (state != STATE_FLYING_AWAY) {
            Player nearest = level().getNearestPlayer(this, FLEE_RANGE);
            if (nearest != null && distanceToSqr(nearest) <= FLEE_RANGE_SQR) {
                triggerFlee(nearest);
                state = STATE_FLYING_AWAY;
            }
        }

        switch (state) {
            case STATE_FLYING_AWAY -> tickFlee();
            case STATE_PECKING     -> tickPecking();
            case STATE_SLEEPING    -> tickSleeping();
            case STATE_WAKING, STATE_HOPPING -> {
                applyGroundedDecay();
                if (state == STATE_WAKING ? stateTimer >= 5 : onGround() && stateTimer >= 11) {
                    setCrowState(STATE_STOPPED);
                }
            }
            case STATE_STOPPED     -> tickStopped();
            default -> tickStopped();
        }
    }

    /* =================== 状态实现 =================== */

    private void triggerFlee(@Nullable Player player) {
        if (player != null) {
            Vec3 away = position().subtract(player.position());
            double len = Math.sqrt(away.x * away.x + away.z * away.z);
            if (len > 1.0e-3) {
                fleeDirX = away.x / len;
                fleeDirZ = away.z / len;
            } else {
                double a = random.nextDouble() * Math.PI * 2;
                fleeDirX = Math.cos(a);
                fleeDirZ = Math.sin(a);
            }
        } else {
            double a = random.nextDouble() * Math.PI * 2;
            fleeDirX = Math.cos(a);
            fleeDirZ = Math.sin(a);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-fleeDirX, fleeDirZ));
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;

        if (player != null && random.nextFloat() < 0.85F) {
            // SDV cue: "crow" — singular caw on flee
            level().playSound(null, getX(), getY(), getZ(),
                    ModSounds.CROW_CAW.get(),
                    SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        boolean low = getCrowState() == STATE_PECKING && CrowMotion.low(stateTimer * 50, entityData.get(DETAIL));
        begin(STATE_FLYING_AWAY, (low ? CrowMotion.LOW : 0) | (player == null ? CrowMotion.SLOW : 0), 0);
    }

    private void tickFlee() {
        Vec3 dv = new Vec3(fleeDirX * FLEE_VX, FLEE_VY, fleeDirZ * FLEE_VX);
        setDeltaMovement(dv);
        // 飞走时直接 setPos 穿过低矮障碍（避免被农田旁的栅栏卡住）
        setPos(getX() + dv.x, getY() + dv.y, getZ() + dv.z);

        if (CrowMotion.flap(stateTimer * 50, entityData.get(DETAIL))) {
            level().playSound(null, getX(), getY(), getZ(), ModSounds.CROW_FLAP.get(),
                    SoundSource.NEUTRAL, 0.55F, 1.0F);
        }

        if (getY() > level().getMaxBuildHeight() - 8 || stateTimer > MAX_FLEE_TICKS) {
            discard();
        }
    }

    private void tickPecking() {
        applyGroundedDecay();

        int count = entityData.get(DETAIL);
        if (CrowMotion.contact(stateTimer * 50, count)) {
            level().playSound(null, getX(), getY(), getZ(), ModSounds.SHINY4.get(),
                    SoundSource.NEUTRAL, 0.6F, 1.0F);
        }
        if (stateTimer * 50 >= CrowMotion.endPeck(count)) {
            setCrowState(random.nextBoolean() ? STATE_PECKING : STATE_STOPPED);
        }
    }

    private void tickSleeping() {
        applyGroundedDecay();
        // Three source frames per server tick.
        if (stateTimer >= 7 && random.nextDouble() < 1 - Math.pow(1 - 0.003, 3)) {
            setCrowState(STATE_WAKING);
        }
    }

    private void tickStopped() {
        applyGroundedDecay();
        if (!onGround()) return;

        if (random.nextDouble() < 1 - Math.pow(1 - 0.008, 3)) {
            switch (random.nextInt(5)) {
                case 0 -> setCrowState(STATE_SLEEPING);
                case 1 -> setCrowState(STATE_PECKING);
                case 2 -> hop();
                case 3 -> { flipYaw(); hop(); }
                case 4 -> triggerFlee(null);
                default -> { /* noop */ }
            }
        }
    }

    /** 手动重力 + 摩擦：travel() 已禁，所有非 flee 状态的物理靠这里。 */
    private void applyGroundedDecay() {
        Vec3 v = getDeltaMovement();
        if (onGround() && v.y <= 0.0) {
            setDeltaMovement(0, 0, 0);
        } else {
            setDeltaMovement(v.x * AIR_FRIC, v.y - GRAVITY, v.z * AIR_FRIC);
            move(MoverType.SELF, getDeltaMovement());
        }
    }

    private void hop() {
        setCrowState(STATE_HOPPING);
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x, HOP_VY, v.z);
    }

    private void flipYaw() {
        float yaw = getYRot() + 180.0F;
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
    }

    /* =================== 渲染 =================== */

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        double ticks = Math.max(0, level().getGameTime() - entityData.get(START) + partialTick);
        return CrowMotion.sample(getCrowState(), entityData.get(DETAIL), ticks * 50);
    }
    @Override public int modelTransitionTicks() { return 1; }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.0);
    }

    /* =================== 持久化 =================== */

    @Override
    public void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("CrowState", getCrowState());
        tag.putInt("LifetimeTicks", lifetimeTicks);
        tag.putInt("StateTimer", stateTimer);
        tag.putInt("CrowDetail", entityData.get(DETAIL));
        tag.putDouble("FleeDirX", fleeDirX);
        tag.putDouble("FleeDirZ", fleeDirZ);
    }

    @Override
    public void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("LifetimeTicks")) lifetimeTicks = tag.getInt("LifetimeTicks");
        int state = tag.getInt("CrowState");
        int detail = tag.getInt("CrowDetail");
        int elapsed = Math.max(0, tag.getInt("StateTimer"));
        if (state == STATE_PECKING) {
            if (!tag.contains("CrowDetail")) {
                detail = tag.getInt("TargetPecks") - tag.getInt("PeckCount");
                elapsed = 0;
            }
            detail = com.stardew.craft.port.PortJava.clamp(detail, 1, 4);
        }
        begin(state, detail, elapsed);
        if (tag.contains("FleeDirX"))      fleeDirX      = tag.getDouble("FleeDirX");
        if (tag.contains("FleeDirZ"))      fleeDirZ      = tag.getDouble("FleeDirZ");
    }

    /** 在指定坐标生成乌鸦（服务端调用）。 */
    public static CrowEntity spawnAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        CrowEntity crow = new CrowEntity(com.stardew.craft.entity.ModEntities.CROW.get(), level);
        crow.moveTo(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5,
                level.random.nextFloat() * 360.0F, 0);
        crow.setYHeadRot(crow.getYRot());
        crow.yBodyRot = crow.getYRot();
        crow.setCrowState(level.random.nextBoolean() ? STATE_PECKING : STATE_STOPPED);
        crow.setLifetimeTicks(DEFAULT_LIFETIME_TICKS);
        level.addFreshEntity(crow);
        return crow;
    }
}
