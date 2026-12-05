package com.stardew.craft.item;

import com.stardew.craft.api.v1.world.StardewLocations;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Applies the source furniture's placement rule in locations with a declared indoor/outdoor identity. */
public final class LocationFurnitureItem extends StardewBlockItem {
    private final boolean indoors;

    public LocationFurnitureItem(Block block, boolean indoors, Properties properties) {
        super(block, "stardewcraft.type.furniture", -1, properties);
        this.indoors = indoors;
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        var location = StardewLocations.find(context.getLevel(), context.getClickedPos());
        if (location.isPresent() && location.get().indoor() != indoors) return null;
        return super.getPlacementState(context);
    }
}
