package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.world.WitchAreaService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A shared tabletop position whose ink bottle is visible and selectable per visitor. */
public final class WitchInkwellBlock extends Block {
    private static final VoxelShape BOTTLE = Shapes.or(box(2, 0, 4, 12, 7, 12),
            box(4, 7, 5, 10, 10, 11), box(7, 10, 7, 12, 13, 9), box(10, 12, 7, 16, 15, 9));

    public WitchInkwellBlock(Properties properties) {
        super(properties.dynamicShape());
    }

    @Override
    public String getDescriptionId() {
        return ModItems.MAGIC_INK.get().getDescriptionId();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // The table renderer draws its baked block model only for visitors who can collect it.
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext pick && pick.getEntity() instanceof Player player) {
            boolean claimed = player instanceof ServerPlayer server ? WitchAreaService.hasClaimedMagicInk(server)
                    : player.isLocalPlayer() && com.stardew.craft.client.ClientPlayerDataCache.hasClaimedWitchInk();
            if (claimed) return Shapes.empty();
        }
        return BOTTLE;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (side == Direction.DOWN && !neighbor.is(ModBlocks.SPRUCE_TABLE.get())) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }
}
