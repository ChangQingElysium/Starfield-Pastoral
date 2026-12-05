package com.stardew.craft.block.decor;

import com.stardew.craft.client.gui.quest.BillboardScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import javax.annotation.Nullable;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

public final class WallCalendarBlock extends MapDecorWallStaticBlock implements PaintedFurniture {
    public WallCalendarBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/wall_calendar", true);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        if (!context.getLevel().getFluidState(pos).isEmpty()
                || !context.getLevel().getFluidState(pos.above()).isEmpty()) return null;
        return super.getStateForPlacement(context);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (findMainPos(level, pos, state) == null) return InteractionResult.PASS;
        if (level.isClientSide) openCalendar();
        else if (player instanceof ServerPlayer viewer) BulletinBoardBlock.syncBoardVisit(viewer, true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @OnlyIn(Dist.CLIENT)
    private static void openCalendar() {
        Minecraft.getInstance().setScreen(new BillboardScreen(BillboardScreen.Mode.HOME_CALENDAR));
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockState(mainPos));
    }
}
