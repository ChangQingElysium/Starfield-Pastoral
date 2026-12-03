package com.stardew.craft.client.model.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.animal.BaseCoopAnimalEntity;
import net.minecraft.resources.ResourceLocation;
import java.util.Objects;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

public class CoopAnimalGeoModel<T extends BaseCoopAnimalEntity> extends BlockbenchModel<T> {
	@Override
	public void pose(T entity, com.stardew.craft.client.npcnative.NativeNpcPose pose, float partialTick) {
		com.stardew.craft.client.cutscene.HaleyRanchAlbum.poseCow(entity,pose,partialTick);
	}

	@Override
	public ResourceLocation getModelResource(T animatable) {
		String path = Objects.requireNonNull(animatable.getVariant().modelPath(animatable.isBaby()));
		return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
	}

	@Override
	public ResourceLocation getTextureResource(T animatable) {
		String path = Objects.requireNonNull(animatable.getVariant().texturePath(animatable.isBaby()));
		return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
	}

	@Override
	public ResourceLocation getAnimationResource(T animatable) {
		String path = Objects.requireNonNull(animatable.getVariant().animationPath(animatable.isBaby()));
		return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
	}
}
