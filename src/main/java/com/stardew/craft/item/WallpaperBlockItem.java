package com.stardew.craft.item;

import com.stardew.craft.block.utility.FarmhouseGridballWall;
import com.stardew.craft.block.utility.WallpaperBlock;
import com.stardew.craft.farm.FarmhouseWalls;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

public class WallpaperBlockItem extends StardewBlockItem {
    public WallpaperBlockItem(Block block, String itemTypeKey, Item.Properties properties) {
        super(block, itemTypeKey, -1, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var pos = context.getClickedPos();
        var surface = context.getLevel().getBlockState(pos).getBlock();
        if (surface instanceof FarmhouseGridballWall) return InteractionResult.FAIL;
        if (surface instanceof WallpaperBlock && getBlock() instanceof WallpaperBlock
                && FarmhouseWalls.atInteriorHeight(context.getLevel(), pos)) {
            if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    @Override
    public String getDescriptionId() {
        return "block.stardewcraft.wallpaper_block";
    }
}
