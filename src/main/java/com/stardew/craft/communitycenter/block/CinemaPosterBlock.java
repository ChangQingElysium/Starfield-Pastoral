package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.CinemaWallPrintPayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaPosterBlock extends Block implements EntityBlock, PortBlockInteraction {
    private static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, 3);
    private static final IntegerProperty PRINT = IntegerProperty.create("print", 0, 11);
    private static final BooleanProperty UPCOMING = BooleanProperty.create("upcoming");
    private static final int[][] PROGRAM = {{0, 2, 1, 5}, {6, 3, 7, 4}};
    private static final String TEXT = "stardewcraft.cinema.poster.";
    private static final VoxelShape[][] SHAPES = shapes();

    public CinemaPosterBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    private static VoxelShape[][] shapes() {
        var result = new VoxelShape[4][4];
        for (int piece = 0; piece < 4; piece++) {
            boolean left = piece % 2 == 0;
            boolean top = piece >= 2;
            var shape = box(left ? 7 : 0, 0, 12, left ? 16 : 8, top ? 7 : 16, 16);
            if (top) shape = Shapes.or(shape, box(left ? 9 : 0, 7, 10, left ? 16 : 6, 11, 16));
            var facing = Direction.NORTH;
            for (int turn = 0; turn < 4; turn++) {
                result[piece][facing.get2DDataValue()] = ModelVoxelShapeCache.rotateY(shape, turn);
                facing = facing.getClockWise();
            }
        }
        return result;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PIECE)][state.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue()];
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, PIECE, PRINT, UPCOMING);
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    /** Project dates use day 1 for first spring. Winter previews the following year's spring. */
    static int movie(int day, int built, boolean upcoming) {
        int season = (day - 1) / 28 + (upcoming ? 1 : 0);
        return PROGRAM[Math.floorMod(season / 4 - (built - 1) / 112, 2)][season % 4];
    }

    public static int movie(ServerPlayer viewer, boolean upcoming) {
        var data = CommunityCenterSavedData.get(viewer.serverLevel());
        var id = viewer.getUUID();
        var record = data.getAddonData(id, CCStoryFlags.CINEMA_RECORD);
        int today = StardewTimeManager.get().getAbsoluteDay();
        // An unbuilt theatre can preview the calendar without claiming a cinema for the farm.
        int built = record == null ? 0 : record.getInt("BuildDay");
        return movie(today, built > 0 ? built : 1, upcoming);
    }

    public static void showProgramme(ServerPlayer viewer, boolean upcoming) {
        String film = TEXT + movie(viewer, upcoming);
        var title = Component.translatable(film + ".title");
        if (upcoming) ObjectDialogueService.show(viewer, TEXT + "coming", title);
        else ObjectDialogueService.show(viewer, List.of(Component.translatable(TEXT + "now", title),
                Component.translatable(TEXT + "synopsis", Component.translatable(film + ".description"))));
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer viewer && CCStoryFlags.farmHasFlag(viewer, CCStoryFlags.CC_MOVIE_THEATER))
            showProgramme(viewer, state.getValue(UPCOMING));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PIECE) == 0 ? new Display(pos, state) : null;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return displayTicker(level, type);
    }

    static <T extends BlockEntity> BlockEntityTicker<T> displayTicker(Level level, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.CINEMA_POSTER.get()) return null;
        return (world, pos, block, entity) -> {
            if (world.getGameTime() % 20 == 0 && entity instanceof Display display)
                display.refresh((ServerLevel) world);
        };
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        var chunk = event.getChunk();
        // Older builder cases were plain blocks. Materialize their display on the first chunk send.
        chunk.findBlocks(state -> state.getBlock() instanceof CinemaWallPosterBlock
                        && state.getValue(CinemaWallPosterBlock.PART) == CinemaWallPosterBlock.Part.MAIN,
                (pos, state) -> chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE));
        for (var entity : chunk.getBlockEntities().values()) {
            if (entity instanceof Display display) display.show(event.getPlayer(), true);
        }
    }

    public static final class Display extends BlockEntity {
        private final Map<UUID, Integer> shown = new HashMap<>();

        public Display(BlockPos pos, BlockState state) {
            super(ModBlockEntities.CINEMA_POSTER.get(), pos, state);
        }

        private void refresh(ServerLevel world) {
            var viewers = world.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false);
            shown.keySet().removeIf(id -> viewers.stream().noneMatch(p -> p.getUUID().equals(id)));
            for (var viewer : viewers) show(viewer, false);
        }

        private void show(ServerPlayer viewer, boolean initial) {
            var state = getBlockState();
            if (state.getBlock() instanceof CinemaWallPosterBlock wall) {
                boolean upcoming = wall.upcoming(viewer.serverLevel(), worldPosition, state);
                int film = movie(viewer, upcoming);
                Integer old = shown.put(viewer.getUUID(), film);
                if (initial || old == null || old != film)
                    PacketDistributor.sendToPlayer(viewer, new CinemaWallPrintPayload(worldPosition, film));
                return;
            }
            int print = state.getValue(PRINT);
            if (CCStoryFlags.farmHasFlag(viewer, CCStoryFlags.CC_MOVIE_THEATER)) {
                print = movie(viewer, state.getValue(UPCOMING));
                if (print < 4 && "ru_ru".equalsIgnoreCase(viewer.getLanguage())) print += 8;
            }
            Integer old = shown.put(viewer.getUUID(), print);
            if (initial || old == null || old != print)
                viewer.connection.send(new ClientboundBlockUpdatePacket(worldPosition, state.setValue(PRINT, print)));
        }
    }
}
