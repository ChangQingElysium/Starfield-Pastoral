package com.stardew.craft.client.model.block;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.TrashBinBlockEntity;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

@SuppressWarnings("null")
public class TrashBinGeoModel extends BlockbenchModel<TrashBinBlockEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "geo/block/utility/trash_bin.geo.json");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "animations/block/utility/trash_bin.animation.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/block/utility/town_trash_bin.png");

    @Override
    public void pose(TrashBinBlockEntity bin, com.stardew.craft.client.npcnative.NativeNpcPose pose, float partialTick) {
        double open = com.stardew.craft.cutscene.command.BinLidCommand.fraction(bin, partialTick);
        if (open > 0) {
            // Tip the loose lid onto the rear rim, leaving the front of the can within reach.
            pose.addPosition("bone2", 0, 4.4 * open, 4.2 * open);
            pose.blendRotation("bone2", -53 * open, 0, 0, 1);
        }
    }

    @Override
    public ResourceLocation getModelResource(TrashBinBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(TrashBinBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(TrashBinBlockEntity animatable) {
        return ANIMATION;
    }
}
