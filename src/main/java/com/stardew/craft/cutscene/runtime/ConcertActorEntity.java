package com.stardew.craft.cutscene.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** A member of the venue tableau. Town schedules and friendship refer to the real NPC. */
public final class ConcertActorEntity extends EventActorEntity {
    public ConcertActorEntity(EntityType<? extends ConcertActorEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean shouldBeSaved() {
        return !isRemoved();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasCustomAnimation()) tag.putString("Performance", getCustomAnimationName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide && !tag.getString("Performance").isEmpty()) {
            setCustomAnimation(tag.getString("Performance"), true);
        }
    }

    @Override
    public Component getName() {
        if ("concert_abigail_drums".equals(getNpcId())) return Component.translatable("entity.stardewcraft.npc.abigail");
        return getNpcId().startsWith("concert_") ? getType().getDescription() : super.getName();
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount == 1 && !level().isClientSide) {
            // Replacing the same structure can import its entities twice. Keep one seated/standing role at each mark.
            for (var other : level().getEntitiesOfClass(ConcertActorEntity.class, getBoundingBox(),
                    actor -> actor != this && actor.getId() < getId() && actor.distanceToSqr(this) < .001
                            && actor.getNpcId().equals(getNpcId()))) {
                discard();
                break;
            }
        }
    }
}
