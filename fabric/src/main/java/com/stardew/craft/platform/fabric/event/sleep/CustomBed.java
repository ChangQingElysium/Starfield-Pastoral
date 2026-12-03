package com.stardew.craft.platform.fabric.event.sleep;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerPlayer;
import java.util.Optional;

public interface CustomBed {
    boolean isBed(BlockState state, BlockGetter level, BlockPos pos, LivingEntity sleeper);
    Direction getBedDirection(BlockState state, LevelReader level, BlockPos pos);
    void setBedOccupied(BlockState state, Level level, BlockPos pos, LivingEntity sleeper, boolean occupied);
    Optional<ServerPlayer.RespawnPosAngle> getRespawnPosition(BlockState state, EntityType<?> type,
            LevelReader level, BlockPos pos, float yaw);

    static boolean allows(BlockState state, BlockGetter level, BlockPos pos, LivingEntity sleeper) {
        return state.getBlock() instanceof CustomBed bed ? bed.isBed(state, level, pos, sleeper)
                : state.getBlock() instanceof BedBlock;
    }
}
