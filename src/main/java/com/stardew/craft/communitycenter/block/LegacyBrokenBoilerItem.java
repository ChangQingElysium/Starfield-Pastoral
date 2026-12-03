package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.StardewBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** Old inventory stacks place the canonical block with its broken appearance. */
public final class LegacyBrokenBoilerItem extends StardewBlockItem {
    public LegacyBrokenBoilerItem(Properties properties) { super(ModBlocks.BROKEN_BOILER.get(),"stardewcraft.type.hidden",-1,properties); }
    @Override protected BlockState getPlacementState(BlockPlaceContext context) {
        var state=ModBlocks.BOILER_DECOR.get().getStateForPlacement(context);
        return state==null?null:state.setValue(CommunityBoilerBlock.PHASE,CommunityBoilerBlock.Phase.BROKEN);
    }
}
