package com.stardew.craft.block.utility;

import com.stardew.craft.menu.TailoringMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Emily's portable reward. The invitation gates only the public machine in HaleyHouse. */
public final class HomeSewingMachineBlock extends MapUtilityStaticBlock {
    public HomeSewingMachineBlock(Properties properties) {
        super(properties, "stardewcraft:block/utility/sewing_machine");
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART) == Part.EXTENSION) return super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof ServerPlayer farmer) {
            farmer.openMenu(new SimpleMenuProvider((id, inv, who) -> new TailoringMenu(id, inv, pos), getName()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
