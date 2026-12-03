package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.StardewBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

public final class VaultSafeItem extends StardewBlockItem {
    private final boolean legacy;
    public VaultSafeItem(boolean legacy,Properties properties){super(legacy?ModBlocks.BROKEN_SAFE_BOX.get():ModBlocks.SAFE_BOX.get(),legacy?"stardewcraft.type.hidden":"stardewcraft.type.furniture",-1,"block.stardewcraft.safe_box.desc",properties);this.legacy=legacy;}
    @Override public boolean canFitInsideContainerItems(){return false;}
    @Override protected BlockState getPlacementState(BlockPlaceContext context){
        var state=ModBlocks.SAFE_BOX.get().getStateForPlacement(context);
        if(state==null||!canPlace(context,state))return null;
        return legacy?state.setValue(VaultSafeBlock.PHASE,VaultSafeBlock.Phase.BROKEN):state;
    }
}
