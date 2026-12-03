package com.stardew.craft.block.decor;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A flat decor block that only occupies the MAIN cell — no extensions are placed.
 * The model may visually extend beyond the single block, but neighbouring cells
 * remain free so other blocks can be placed on top of / next to the carpet.
 */
public class CarpetDecorBlock extends MapDecorStaticBlock {

    public CarpetDecorBlock(Properties properties, String modelId) {
        super(properties, modelId);
    }

    @javax.annotation.Nullable
    public BlockState carpetForPlacement(net.minecraft.world.item.context.UseOnContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(PART, Part.MAIN);
    }

    @Override
    protected Set<CellOffset> localOccupiedOffsets() {
        return Set.of(CellOffset.ZERO);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // A thin rug can overhang several cells while occupying only its origin.
        // Keep the support floor walkable to NPCs across the whole rug.
        if (context instanceof EntityCollisionContext entity) {
            var walker = entity.getEntity();
            if (walker instanceof StardewNpcEntity || walker instanceof EventActorEntity || walker instanceof EventPlayerActorEntity) {
                return Shapes.empty();
            }
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    /** Existing block-based rugs are converted lazily the first time furniture is placed on them. */
    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem blockItem
                && !(blockItem.getBlock() instanceof CarpetDecorBlock)) {
            com.stardew.craft.entity.decor.CarpetPlacementService.migratePlacedBlock(level, pos, state, player);
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().getItem() instanceof BlockItem blockItem
                && !(blockItem.getBlock() instanceof CarpetDecorBlock);
    }
}
