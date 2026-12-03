package com.stardew.craft.client.model.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

/**
 * Native Blockbench resource selection for {@link EventActorEntity}.
 * Reuses the same NPC model/texture/animation files based on npcId,
 * identical to {@link NpcGeoModel}.
 */
public class EventActorGeoModel extends BlockbenchModel<EventActorEntity> {


    @Override
    public ResourceLocation getModelResource(EventActorEntity entity) {
        String id = resolveNpcId(entity);
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "geo/entity/" + id + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(EventActorEntity entity) {
        String id = sharedArtwork(entity);
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "textures/entity/" + id + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(EventActorEntity entity) {
        String id = sharedArtwork(entity);
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "animations/entity/" + id + ".animation.json");
    }

    private static String sharedArtwork(EventActorEntity entity) {
        return com.stardew.craft.festival.IceFestivalMerchant.ownsModel(entity.getNpcId())
                ? "festival/desert_festival_traveling_cart" : resolveNpcId(entity);
    }

    private static String resolveNpcId(EventActorEntity entity) {
        String id = entity.getNpcId();
        return id.startsWith("desert_festival_") || com.stardew.craft.festival.IceFestivalMerchant.ownsModel(id) ? "festival/" + id
                : "npc/" + com.stardew.craft.client.npcnative.NativeNpcAssets.legacyId(id);
    }
}
