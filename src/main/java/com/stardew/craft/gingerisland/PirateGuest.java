package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fixed party guests occupy their source tiles only for the duration of a gathering. */
public abstract class PirateGuest extends Entity {
    protected PirateGuest(EntityType<? extends PirateGuest> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
    }

    static <T extends PirateGuest> void populate(ServerLevel level, boolean present, EntityType<T> type, Vec3 feet) {
        var actors = level.getEntities(type, AABB.ofSize(feet.add(0, 1, 0), 1, 2, 1), Entity::isAlive);
        if (!present) {
            actors.forEach(Entity::discard);
        } else if (actors.isEmpty()) {
            var actor = type.create(level);
            if (actor != null) {
                actor.setPos(feet);
                if (level.noCollision(actor)) level.addFreshEntity(actor);
            }
        }
    }

    protected abstract void talk(ServerPlayer player);

    @Override public boolean isPickable() { return isAlive(); }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && PortEntities.canInteractWithEntity(visitor, this, 0)) talk(visitor);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
