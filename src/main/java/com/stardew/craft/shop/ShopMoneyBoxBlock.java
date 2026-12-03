package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.ResortVisitors;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Ranch and saloon scenery from GameLocation.setUpLocationSpecificFlair, sprite 777. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ShopMoneyBoxBlock extends Block {
    private static final List<BlockPos> RANCH_COUNTER_TOP = List.of(new BlockPos(-88, 35, 22), new BlockPos(-89, 35, 22));
    private static final List<BlockPos> SALOON_COUNTER_TOP = List.of(new BlockPos(25, 37, 12));
    private static final VoxelShape SHAPE = Block.box(1.5, 0, 1, 14.5, 8, 15);

    public ShopMoneyBoxBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    static boolean isRanchBox(ServerLevel level, BlockPos pos) {
        return RANCH_COUNTER_TOP.contains(pos) && level.getBlockState(pos).is(ModBlocks.MARNIE_MONEY_BOX.get());
    }

    static boolean isSaloonBox(ServerLevel level, BlockPos pos) {
        return SALOON_COUNTER_TOP.contains(pos) && level.getBlockState(pos).is(ModBlocks.MARNIE_MONEY_BOX.get());
    }

    @SubscribeEvent
    public static void updateCounters(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0) return;
        if (level.hasChunkAt(com.stardew.craft.port.PortJava.getFirst(RANCH_COUNTER_TOP))) {
            updateCounter(level, RANCH_COUNTER_TOP, !MarnieService.inRanch(NpcSpawnManager.getTrackedNpc(level, "marnie"))
                    && ResortVisitors.visitingToday(level, "marnie"));
        }
        if (level.hasChunkAt(com.stardew.craft.port.PortJava.getFirst(SALOON_COUNTER_TOP))) {
            updateCounter(level, SALOON_COUNTER_TOP, SaloonService.awayOnIsland(level));
        }
    }

    private static void updateCounter(ServerLevel level, List<BlockPos> positions, boolean needsBox) {
        for (var pos : positions) {
            boolean existing = level.getBlockState(pos).is(ModBlocks.MARNIE_MONEY_BOX.get());
            var counter = pos.below();
            if (needsBox && (existing || level.isEmptyBlock(pos))
                    && level.getBlockState(counter).is(ModBlocks.SPRUCE_COUNTER.get())
                    && level.getBlockEntity(counter) instanceof TableDisplayBlockEntity table && !table.hasDisplayItem()) {
                if (!existing) level.setBlockAndUpdate(pos, ModBlocks.MARNIE_MONEY_BOX.get().defaultBlockState());
                needsBox = false;
            } else if (existing) {
                level.removeBlock(pos, false);
            }
        }
    }
}
