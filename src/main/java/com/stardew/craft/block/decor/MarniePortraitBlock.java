package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;

/** AnimalShop's public portrait above Marnie's dresser (source tile 16,1). */
@EventBusSubscriber(modid = "stardewcraft")
public final class MarniePortraitBlock extends MapDecorWallStaticBlock {
    public static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 2);
    public static final BlockPos SITE = new BlockPos(-83, 36, 8);

    public MarniePortraitBlock() {
        super(Properties.of().strength(-1, 3600000).noLootTable().noCollission().noOcclusion()
                .sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK),
                "stardewcraft:event/leah/painting/marnie_classic", -12, 4, 13, 13, 27, 16);
        registerDefaultState(defaultBlockState().setValue(STYLE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STYLE);
    }

    public static int selected(EventSeenData seen) {
        // Source precedence also applies if a later spouse chose another style.
        for (int style = 0; style <= 2; style++) {
            if (seen.hasWorldState("m_painting" + style)) return style;
        }
        return -1;
    }

    public static void install(ServerLevel level, int style) {
        if (style < 0 || level.dimension() != ModDimensions.STARDEW_VALLEY || !level.hasChunkAt(SITE)) return;
        var block = ModBlocks.MARNIE_PORTRAIT.get();
        var main = block.defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(STYLE, style);
        var footprint = block.placementPositions(SITE, Direction.SOUTH);
        for (var cell : footprint) {
            var old = level.getBlockState(cell);
            var support = cell.north();
            if ((!old.isAir() && !old.is(block)) || !level.getBlockState(support).isFaceSturdy(level, support, Direction.SOUTH)) return;
        }
        var previous = level.getBlockState(SITE);
        if (!previous.equals(main) && !level.setBlock(SITE, main, 2 | 16)) return;
        if (!block.placeExtensions(level, SITE, main) && !previous.equals(main)) {
            replaceStructureCell(level, SITE, previous, 2);
        }
    }

    @SubscribeEvent
    public static void watched(ChunkWatchEvent.Watch event) {
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY && event.getPos().equals(new ChunkPos(SITE))) {
            install(event.getLevel(), selected(EventSeenData.get(event.getLevel())));
        }
    }
}
