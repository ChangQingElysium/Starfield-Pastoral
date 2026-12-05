package com.stardew.craft.entity.animal;

import com.stardew.craft.model.ModelAnimation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;

public class RabbitEntity extends BaseCoopAnimalEntity {
	public RabbitEntity(EntityType<? extends Animal> entityType, Level level) {
		super(entityType, level);
	}

	@Override
	public CoopAnimalVariant getVariant() {
		return CoopAnimalVariant.RABBIT;
	}

	@Override
	public ModelAnimation modelAnimation(boolean moving, float partialTick) {
		var animation = super.modelAnimation(moving, partialTick);
		return animation.clip().equals("walk") ? ModelAnimation.loop("hop") : animation;
	}
}
