package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortBlockProperties;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.network.ObjectDialogueService;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** Backwoods_GraveSite is a public map change. Its inscription is personal. */
@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = "stardewcraft")
public final class WoodlandMemorialBlock extends MapDecorStaticBlock {
    public static final String EVENT = "abigail_woodland_rescue";
    public static final String WORLD_STATE = "golemGrave";
    public static final BlockPos SITE = new BlockPos(-138, 68, -174);

    public WoodlandMemorialBlock() {
        super(PortBlockProperties.ofFullCopy(Blocks.STONE).noOcclusion().strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK), "stardewcraft:block/decor/woodland_memorial/exposed");
    }

    public static boolean install(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return false;
        var block = ModBlocks.WOODLAND_MEMORIAL.get();
        var main = block.defaultBlockState().setValue(FACING, Direction.SOUTH);
        var old = level.getBlockState(SITE);
        var upper = level.getBlockState(SITE.above());
        if (!level.getBlockState(SITE.below()).isFaceSturdy(level, SITE.below(), Direction.UP)
                || (!old.equals(main) && !available(old))
                || (!upper.equals(main.setValue(PART, Part.EXTENSION)) && !available(upper))) return false;
        if (old.equals(main) && upper.equals(main.setValue(PART, Part.EXTENSION))) return true;
        if (!old.equals(main) && !level.setBlock(SITE, main, 2)) return false;
        if (block.placeExtensions(level, SITE, main)) return true;
        if (!old.equals(main)) replaceStructureCell(level, SITE, old, 3);
        return false;
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onWatched(net.minecraftforge.event.level.ChunkWatchEvent.Watch event) {
        var level = event.getLevel();
        if (level.dimension() == ModDimensions.STARDEW_VALLEY && event.getPos().equals(new net.minecraft.world.level.ChunkPos(SITE))
                && EventSeenData.get(level).hasWorldState(WORLD_STATE)) install(level);
    }

    private static boolean available(BlockState state) {
        return state.isAir() || state.is(Blocks.SNOW) || state.is(Blocks.GRASS);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !SITE.equals(findMainPos(level, pos, state)))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader) {
            var seen = EventSeenData.get(reader.serverLevel());
            if (!seen.hasWorldState(WORLD_STATE) || !seen.hasSeen(reader.getUUID(), EVENT)) return InteractionResult.PASS;
            ObjectDialogueService.show(reader, List.of(Component.translatable("event.abigail.rescue.inscription"),
                    Component.translatable("event.abigail.rescue.epitaph")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
