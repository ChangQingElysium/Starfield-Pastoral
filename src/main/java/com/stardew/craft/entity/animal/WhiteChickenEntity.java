package com.stardew.craft.entity.animal;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;

public class WhiteChickenEntity extends BaseCoopAnimalEntity {
	public WhiteChickenEntity(EntityType<? extends Animal> entityType, Level level) {
		super(entityType, level);
	}

    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> BROWN =
            net.minecraft.network.syncher.SynchedEntityData.defineId(WhiteChickenEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BROWN, false);
    }

    @Override public void setManagedAnimalType(String type) {
        super.setManagedAnimalType(type);
        entityData.set(BROWN, "brown_chicken".equals(type));
    }

    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(BROWN, "brown_chicken".equals(getManagedAnimalType()));
    }

    private boolean isBrown() {
        return entityData.get(BROWN);
    }

	@Override
	public CoopAnimalVariant getVariant() {
		return isBrown() ? CoopAnimalVariant.BROWN_CHICKEN : CoopAnimalVariant.WHITE_CHICKEN;
	}

}
