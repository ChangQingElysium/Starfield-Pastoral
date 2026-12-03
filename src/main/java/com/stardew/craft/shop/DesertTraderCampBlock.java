package com.stardew.craft.shop;

import com.google.gson.Gson;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.time.StardewTimeManager;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraft.world.phys.shapes.*;

public final class DesertTraderCampBlock extends Block implements PortBlockInteraction {
    record Cell(int[] offset, double[][] boxes, boolean lamp, boolean counter) {
        BlockPos pos() {
            return CamelMerchantEvents.POS.offset(offset[0], offset[1], offset[2]);
        }
    }

    static <T> T resource(String file, Class<T> type) {
        try (var input = DesertTraderCampBlock.class.getResourceAsStream("/data/stardewcraft/desert_trader/" + file + ".json");
             var reader = new InputStreamReader(Objects.requireNonNull(input), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, type);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load desert trader " + file, e);
        }
    }

    static final Cell[] CELLS = resource("cells", Cell[].class);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, CELLS.length - 1);
    private static final VoxelShape[] SHAPES = new VoxelShape[CELLS.length];
    static {
        for (int i = 0; i < CELLS.length; i++) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : CELLS[i].boxes()) {
                shape = Shapes.joinUnoptimized(shape, box(b[0],b[1],b[2],b[3],b[4],b[5]), BooleanOp.OR);
            }
            SHAPES[i] = shape.optimize();
        }
    }

    public DesertTraderCampBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000).sound(SoundType.WOOD)
                .pushReaction(PushReaction.BLOCK).lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 12 : 0));
        registerDefaultState(defaultBlockState().setValue(PART, 0).setValue(BlockStateProperties.LIT, false));
    }

    @Override public String getDescriptionId() { return "entity.stardewcraft.camel_merchant"; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, BlockStateProperties.LIT);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!CELLS[state.getValue(PART)].counter()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && CamelMerchantEvents.isMerchantHere())
            CamelMerchantEvents.openDesertTradeShop(visitor);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static boolean lampsLit() {
        var time = StardewTimeManager.get();
        int hour = switch (time.getCurrentSeason()) { case 2 -> 18; case 3 -> 16; default -> 19; };
        return time.getCurrentTime() >= hour * 60;
    }

    static BlockState state(int part, boolean dark) {
        return ModBlocks.DESERT_TRADER_CAMP.get().defaultBlockState().setValue(PART, part)
                .setValue(BlockStateProperties.LIT, dark && CELLS[part].lamp());
    }
}
