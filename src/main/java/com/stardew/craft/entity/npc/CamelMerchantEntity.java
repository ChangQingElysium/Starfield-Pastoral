package com.stardew.craft.entity.npc;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Fixed merchant. The server chooses the original ten-minute greeting or closed-eye pose. */
@SuppressWarnings("null")
public class CamelMerchantEntity extends PathfinderMob {
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(CamelMerchantEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> GESTURE = SynchedEntityData.defineId(CamelMerchantEntity.class, EntityDataSerializers.INT);
    private int lastTenMinutes = -1;

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(START, -1L);
        this.entityData.define(GESTURE, 0);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            // Crown opening in the reviewed tent, relative to the front-window actor.
            if (level().getGameTime() % 10 == 0) {
                double roofZ = getZ() - 30.5 / 16;
                var counter = blockPosition().south();
                if (level().getBlockState(counter).is(com.stardew.craft.block.ModBlocks.DESERT_TRADER_CAMP.get()))
                    level().addParticle(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                            getX(), getY() + 4.08, roofZ, .004, .025, 0);
            }
            return;
        }
        int period = StardewTimeManager.get().getCurrentTime() / 10;
        if (period != lastTenMinutes && lastTenMinutes >= 0) {
            entityData.set(GESTURE, random.nextFloat() < .33F ? -1 : 100 + random.nextInt(700));
            entityData.set(START, level().getGameTime());
        }
        lastTenMinutes = period;
    }

    public boolean isGreeting() { return entityData.get(GESTURE) < 0; }
    public double gestureDuration() { return isGreeting() ? 1.10 : entityData.get(GESTURE) / 1000.0; }
    public double gestureAge(float partial) {
        long start = entityData.get(START);
        return start < 0 ? -1 : (level().getGameTime() - start + partial) / 20.0;
    }

    public CamelMerchantEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
        this.setInvulnerable(true);
        this.setNoAi(true);
        this.setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    /** 不可被推动（防止其他实体把它撞偏）。 */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
        // no-op：即使物理引擎尝试推动也忽略
    }

    /** 拦截原版默认右键流程，由 CamelMerchantEvents 处理。 */
    @Override
    public net.minecraft.world.InteractionResult mobInteract(
            net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand) {
        if (!getTags().contains("stardewcraft_camel_merchant")) return net.minecraft.world.InteractionResult.PASS;
        if (player instanceof net.minecraft.server.level.ServerPlayer visitor) {
            if (com.stardew.craft.shop.CamelMerchantEvents.canTrade(visitor)) {
                com.stardew.craft.shop.CamelMerchantEvents.openDesertTradeShop(visitor);
            } else {
                com.stardew.craft.network.ObjectDialogueService.show(visitor, "stardewcraft.desert.trader.greeting");
            }
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) {
        return false;
    }

}
