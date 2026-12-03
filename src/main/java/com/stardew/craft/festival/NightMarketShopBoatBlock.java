package com.stardew.craft.festival;

import com.google.gson.Gson;
import com.stardew.craft.festival.nightmarket.NightMarketShopService;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

abstract class NightMarketShopBoatBlock extends NightMarketBoatBlock implements PortBlockInteraction {
    private record Panel(BlockPos position, int open, int closed) {}
    private final Panel[] shutter;

    NightMarketShopBoatBlock(Palette palette, SoundType material, String data) {
        super(palette, material);
        shutter = loadShutter(data);
    }

    private static Panel[] loadShutter(String data) {
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                NightMarketShopBoatBlock.class.getResourceAsStream(data + "shutter.json")), StandardCharsets.UTF_8)) {
            return java.util.Arrays.stream(new Gson().fromJson(reader, int[][].class))
                    .map(v -> new Panel(new BlockPos(v[0], v[1], v[2]), v[3], v[4])).toArray(Panel[]::new);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Reading boat shutter at " + data, e);
        }
    }

    public void applyShutter(ServerLevel level, boolean closed) {
        for (Panel panel : shutter) {
            BlockState state = level.getBlockState(panel.position());
            if (state.is(this)
                    && state.getValue(palette().property) == (closed ? panel.open() : panel.closed())) {
                level.setBlock(panel.position(), state.setValue(palette().property, closed ? panel.closed() : panel.open()),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        for (Panel panel : shutter) {
            if (panel.closed() == state.getValue(palette().property)) {
                if (player instanceof ServerPlayer customer) NightMarketShopService.canOpenBoatShop(customer);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }
}
