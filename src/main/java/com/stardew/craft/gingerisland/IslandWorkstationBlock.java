package com.stardew.craft.gingerisland;

import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.cooking.service.CookingPotService;
import com.stardew.craft.menu.MiniForgeMenu;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Existing recipe and inventory services, with the island's authored collision and placement. */
public final class IslandWorkstationBlock extends MapDecorStaticBlock {
    public enum Kind { KITCHEN, FORGE }
    private final Kind kind;
    private record Cell(Direction facing, BlockPos offset) {}
    private final StateShapeCache<Cell, VoxelShape> collisions = new StateShapeCache<>();

    public IslandWorkstationBlock(Properties properties, String model, Kind kind) {
        super(properties, model);
        this.kind = kind;
    }

    public boolean isForge() { return kind == Kind.FORGE; }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null || !isForge()) return state;
        for (BlockPos cell : placementPositions(context.getClickedPos(), state.getValue(FACING))) {
            if (!context.getLevel().getFluidState(cell).isEmpty()) return null;
        }
        return state;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        if (!isForge()) return super.getCollisionShape(state, level, pos, context);
        BlockPos main = findMainPos(level, pos, state);
        if (main == null) return Shapes.empty();
        return collisions.get(new Cell(state.getValue(FACING), pos.subtract(main)),
                ignored -> Shapes.joinUnoptimized(getShape(state, level, pos, context), Shapes.block(), BooleanOp.AND).optimize());
    }

    /** Old full-box extensions no longer reserve the standing area or foundation. */
    public boolean canDiscardOrphan(LevelReader level, BlockPos pos, BlockState state) {
        if (!isForge() || !state.is(this) || state.getValue(PART) != Part.EXTENSION) return false;
        for (CellOffset offset : occupiedOffsets(state.getValue(FACING))) {
            if (!level.hasChunkAt(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()))) return false;
        }
        return findMainPos(level, pos, state) == null && level.getBlockEntity(pos) == null;
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return open(state, level, pos, player).consumesAction()
                ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        return player.isShiftKeyDown() ? InteractionResult.PASS : open(state, level, pos, player);
    }

    private InteractionResult open(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer actor)) return InteractionResult.PASS;
        BlockPos main = findMainPos(level, pos, state);
        if (main == null) return InteractionResult.PASS;
        if (kind == Kind.KITCHEN) {
            CookingPotService.openForPlayer(actor, main);
        } else {
            level.playSound(player, main, ModSounds.BIG_SELECT.get(), SoundSource.BLOCKS, 1, 1);
            // The player can reach a pipe several blocks away from the casting origin.
            actor.openMenu(new SimpleMenuProvider((id, inventory, who) -> new MiniForgeMenu(id, inventory)
                    .atWorkstation(ContainerLevelAccess.create(level, pos), this),
                    Component.translatable("container.stardewcraft.mini_forge")));
        }
        return InteractionResult.CONSUME;
    }
}
