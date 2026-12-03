package com.stardew.craft.block.utility;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.sound.JukeboxData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class MiniJukeboxBlock extends MapDecorStaticBlock {
    public MiniJukeboxBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/jukebox");
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel server && !state.is(next.getBlock())) {
            JukeboxData.get(server).setTrack(pos, "");
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
