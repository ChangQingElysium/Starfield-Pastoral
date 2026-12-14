package com.stardew.craft.block.casino;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Club.tmx front tiles 201/202 alternate the lamps. Four of its five cabinets have a ClubSlots action. */
public final class SlotMachineBlock extends CasinoInteractiveBlock {
    public static final BooleanProperty ALTERNATE_LAMP = BooleanProperty.create("alternate_lamp");
    private record Site(boolean playable, boolean alternateLamp) {}
    private static final Map<BlockPos, Site> CLUB_SITES = Map.of(
            new BlockPos(-236, 36, -164), new Site(true, true),
            new BlockPos(-234, 36, -164), new Site(true, true),
            new BlockPos(-232, 36, -164), new Site(true, false),
            new BlockPos(-236, 36, -161), new Site(true, false),
            new BlockPos(-234, 36, -161), new Site(false, true));

    public SlotMachineBlock(Properties properties) {
        super(properties, "stardewcraft:casino/slot_machine", 0, 0, 1, 15.5, 26, 15, Kind.SLOT_MACHINE);
        registerDefaultState(defaultBlockState().setValue(ALTERNATE_LAMP, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ALTERNATE_LAMP);
    }

    public static void restoreClubLamps(ServerLevel level) {
        for (var entry : CLUB_SITES.entrySet()) {
            var root = entry.getKey();
            if (!level.hasChunkAt(root)) continue;
            var lower = level.getBlockState(root);
            if (!lower.is(ModBlocks.SLOT_MACHINE.get()) || lower.getValue(PART) != Part.MAIN
                    || lower.getValue(FACING) != Direction.SOUTH) continue;
            boolean alternate = entry.getValue().alternateLamp();
            if (lower.getValue(ALTERNATE_LAMP) != alternate)
                level.setBlock(root, lower.setValue(ALTERNATE_LAMP, alternate), Block.UPDATE_CLIENTS);
            var upper = level.getBlockState(root.above());
            if (upper.is(lower.getBlock()) && upper.getValue(PART) == Part.EXTENSION
                    && upper.getValue(FACING) == Direction.SOUTH && upper.getValue(ALTERNATE_LAMP) != alternate)
                level.setBlock(root.above(), upper.setValue(ALTERNATE_LAMP, alternate), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return InteractionResult.PASS;
        var root = findMainPos(level, pos, state);
        var site = root == null ? null : CLUB_SITES.get(root);
        if (site == null || !site.playable()) return InteractionResult.PASS;
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos main, Player player) {
        return player.hasCorrectToolForDrops(level.getBlockState(main)) ? super.extensionRemovalDrop(level, main, player) : ItemStack.EMPTY;
    }
}
