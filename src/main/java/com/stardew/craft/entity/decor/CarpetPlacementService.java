package com.stardew.craft.entity.decor;

import com.stardew.craft.block.decor.CarpetDecorBlock;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;

/** Shared placement and old-block migration for entity-backed carpets. */
@SuppressWarnings("null")
public final class CarpetPlacementService {
    private CarpetPlacementService() {}

    public static InteractionResult place(CarpetDecorBlock carpet, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (context.getClickedFace() != Direction.UP || player == null || !player.getAbilities().mayBuild) {
            return InteractionResult.FAIL;
        }

        BlockPos supportPos = context.getClickedPos();
        BlockState support = level.getBlockState(supportPos);
        if (!support.isFaceSturdy(level, supportPos, Direction.UP)) {
            return InteractionResult.FAIL;
        }

        BlockPos anchorPos = supportPos.above();
        if (!level.getWorldBorder().isWithinBounds(anchorPos)) {
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel
                && !com.stardew.craft.event.FarmAreaProtectionEvents.canModifyDecorationAt(
                        serverPlayer, serverLevel, anchorPos)) {
            return InteractionResult.FAIL;
        }
        BlockState carpetState = carpet.carpetForPlacement(context);
        if (carpetState == null) return InteractionResult.FAIL;

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        CarpetEntity entity = create(level, anchorPos, carpetState);
        if (entity == null) return InteractionResult.FAIL;
        AABB overlapCheck = entity.getBoundingBox().deflate(0.02D, 0.0D, 0.02D);
        if (!level.getEntitiesOfClass(CarpetEntity.class, overlapCheck).isEmpty()) {
            return InteractionResult.FAIL;
        }

        if (!level.addFreshEntity(entity)) return InteractionResult.FAIL;
        var soundType = carpetState.getSoundType(level, anchorPos, player);
        level.playSound(null, anchorPos, soundType.getPlaceSound(), SoundSource.BLOCKS,
                (soundType.getVolume() + 1.0F) / 2.0F, soundType.getPitch() * 0.8F);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, anchorPos);
        com.stardew.craft.port.PortItemStacks.consume(context.getItemInHand(), 1, player);
        return InteractionResult.CONSUME;
    }

    public static CarpetEntity create(Level level, BlockPos anchor, BlockState state) {
        var entity = ModEntities.CARPET.get().create(level);
        if (entity != null) {
            entity.setPos(anchor.getX() + 0.5D, anchor.getY(), anchor.getZ() + 0.5D);
            entity.setCarpetState(state);
        }
        return entity;
    }

    public static void migratePlacedBlock(Level level, BlockPos pos, BlockState state, Player player) {
        if (level.isClientSide || !(state.getBlock() instanceof CarpetDecorBlock)) return;
        if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel
                && !com.stardew.craft.event.FarmAreaProtectionEvents.canModifyDecorationAt(
                        serverPlayer, serverLevel, pos)) {
            return;
        }
        CarpetEntity entity = create(level, pos, state);
        if (entity == null) return;
        if (!level.getEntitiesOfClass(CarpetEntity.class,
                entity.getBoundingBox().deflate(0.02D, 0.0D, 0.02D)).isEmpty()) {
            return;
        }
        level.removeBlock(pos, false);
        level.addFreshEntity(entity);
    }
}
