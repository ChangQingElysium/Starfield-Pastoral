package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/** Old blocks retain their model and pivot. Only owners with an inventory form can be retrieved. */
public final class GingerIslandLegacyAliasBlock extends MapDecorStaticBlock {
    private final GingerIslandAssets.BlockAsset asset;

    public GingerIslandLegacyAliasBlock(Properties properties, GingerIslandAssets.BlockAsset asset) {
        super(properties, asset.model());
        this.asset = asset;
    }

    public String catalogOwner() { return asset.catalog_owner(); }

    public ItemStack canonicalStack() {
        var owner = (GingerIslandStateDecorBlock) GingerIslandBlocks.get(catalogOwner());
        if (owner.asItem() == net.minecraft.world.item.Items.AIR) return ItemStack.EMPTY;
        // Repair/donation phases remain world progress, never pre-completed inventory items.
        if (!owner.hasBuildingVariants()) return new ItemStack(owner);
        return GingerIslandVariantStacks.nameStack(owner.stackForVisualState(
                asset.canonical_state().get(owner.visualStateProperty())));
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return canonicalStack();
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var stack = canonicalStack();
        return state.getValue(PART) == Part.MAIN && !stack.isEmpty() ? List.of(stack) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return canonicalStack();
    }
}
