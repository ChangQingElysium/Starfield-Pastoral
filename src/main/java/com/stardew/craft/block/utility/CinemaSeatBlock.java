package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.communitycenter.CinemaAuditorium;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class CinemaSeatBlock extends FloorDiningChairBlock implements PortBlockInteraction {
    public CinemaSeatBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                        .sound(SoundType.WOOL).pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/cinema/auditorium_seat", -3.0 / 16 + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var before = player.getVehicle();
        var result = super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof ServerPlayer viewer && viewer.getVehicle() instanceof SofaSeatEntity seat && before != seat) {
            for (var venue : CinemaAdmission.values()) {
                if (CinemaAuditorium.isSeat(viewer.serverLevel(), venue, seat.getSofaPos())) {
                    var screen = Vec3.atLowerCornerOf(CinemaAuditorium.origin(venue)).add(9, 5, 2);
                    viewer.lookAt(EntityAnchorArgument.Anchor.EYES, screen);
                    break;
                }
            }
        }
        return result;
    }
}
