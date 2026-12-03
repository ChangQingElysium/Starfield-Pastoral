package com.stardew.craft.shop;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import java.util.EnumSet;
import java.util.function.Supplier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;

/** Town/3917589 remodels the public saloon once, including in pre-existing towns. */
public final class SaloonSportsRoom extends SavedData {
    public static final BlockPos TELEVISION = new BlockPos(49, 37, -2);
    public static final String DATA_KEY = "stardewcraft_saloon_sports_room";
    public static final BlockPos EAST_CHAIR = new BlockPos(53, 36, 2);
    private boolean installed;
    private boolean panelled;
    public static final BlockPos WALL_BALL = new BlockPos(48, 39, -2);
    public static final BlockPos TEAM_FRAMES = new BlockPos(51, 38, -2);

    public static final BlockPos TEAM_HELMET = new BlockPos(47, 39, -2);
    public static final BlockPos WALL_LAMP = new BlockPos(50, 39, -2);
    public static final BlockPos TEAM_PENNANT = new BlockPos(47, 38, -2);

    private enum Addition {
        EAST_SEAT("EastChairDelivered", EAST_CHAIR, () -> ModBlocks.DINING_CHAIR_WOOD.get().defaultBlockState()
                .setValue(MapDecorStaticBlock.FACING, Direction.WEST).setValue(DyeableChairBlock.COLOR, 4)),
        HELMET("HelmetDelivered", TEAM_HELMET, () -> wallState(ModBlocks.SALOON_TEAM_HELMET.get())),
        LAMP("CentralLampDelivered", WALL_LAMP, () -> wallState(ModBlocks.LIGHT_1.get())),
        PENNANT("PennantDelivered", TEAM_PENNANT, () -> wallState(ModBlocks.SALOON_TEAM_PENNANT.get())),
        BALL("WallBallDelivered", WALL_BALL, () -> wallState(ModBlocks.SALOON_WALL_GRIDBALL.get())),
        FRAMES("TeamFramesDelivered", TEAM_FRAMES, () -> wallState(ModBlocks.SALOON_TEAM_FRAMES.get()));

        final String saveKey;
        final BlockPos position;
        final Supplier<BlockState> state;

        Addition(String saveKey, BlockPos position, Supplier<BlockState> state) {
            this.saveKey = saveKey;
            this.position = position;
            this.state = state;
        }
    }

    private final EnumSet<Addition> delivered = EnumSet.noneOf(Addition.class);

    private static BlockState wallState(Block block) {
        return block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
    }

    public static SaloonSportsRoom load(CompoundTag tag, HolderLookup.Provider provider) {
        var room = new SaloonSportsRoom();
        room.installed = tag.getBoolean("Installed");
        room.panelled = tag.getBoolean("Panelled");
        for (var addition : Addition.values())
            if (tag.getBoolean(addition.saveKey)) room.delivered.add(addition);
        return room;
    }

    public static void install(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var data = level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(SaloonSportsRoom::new, SaloonSportsRoom::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(SaloonSportsRoom::new, SaloonSportsRoom::load)), DATA_KEY);
        if ((data.installed && data.panelled && data.delivered.size() == Addition.values().length) || level.isEmptyBlock(TELEVISION.below(2))) return;
        if (!data.installed) {
            installOriginalFurnishings(level);
            data.installed = true;
            data.setDirty();
        }
        if (!data.panelled && installPanelling(level)) {
            data.panelled = true;
            data.setDirty();
        }
        for (var addition : Addition.values()) {
            if (data.delivered.contains(addition)) continue;
            var state = addition.state.get();
            // A resident may already have toggled the central lamp. Keep that setting.
            var existing = level.getBlockState(addition.position);
            boolean lampPresent = addition == Addition.LAMP && existing.is(state.getBlock())
                    && existing.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                    && existing.getValue(MapDecorStaticBlock.FACING) == Direction.SOUTH;
            if (lampPresent || state.canSurvive(level, addition.position) && placeDecor(level, addition.position, state)) {
                if (addition == Addition.LAMP) retireOriginalLights(level, state);
                data.delivered.add(addition);
                data.setDirty();
            }
        }
    }

    private static boolean installPanelling(ServerLevel level) {
        // Only the central panel between the existing masonry returns is part of the remodel.
        for (int row = 0; row < 4; row++) {
            var previous = ModBlocks.getWallpaperStyleBlock(row == 0 ? "11" : "12").get()
                    .defaultBlockState().setValue(com.stardew.craft.block.utility.WallpaperBlock.SEGMENT, row % 3);
            var restored = ModBlocks.SALOON_SPORTS_PANELLING.get().panel(row);
            for (int x = 46; x <= 53; x++) {
                var pos = new BlockPos(x, 36 + row, -3);
                if (level.getBlockState(pos) == previous && level.getBlockEntity(pos) == null
                        && !level.setBlockAndUpdate(pos, restored)) return false;
            }
        }
        return true;
    }

    private static void retireOriginalLights(ServerLevel level, BlockState original) {
        for (int x : new int[]{47, 52}) {
            var old = new BlockPos(x, 38, -2);
            if (level.getBlockState(old) == original && level.getBlockEntity(old) == null)
                MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(old, false));
        }
    }

    private static void installOriginalFurnishings(ServerLevel level) {

        Block barrel = ModBlocks.BARREL.get(), wood = ModBlocks.WOOD_BUNDLE.get();
        clearOriginal(level, barrel, Direction.WEST, 51,3, 52,2, 53,3, 54,-1);
        clearOriginal(level, barrel, Direction.SOUTH, 48,-1, 49,-2, 52,-1, 53,-2, 53,0);
        clearOriginal(level, barrel, Direction.EAST, 46,2, 47,1, 48,3);
        clearOriginal(level, wood, Direction.SOUTH, 45,-1, 46,-1, 53,2);
        clearOriginal(level, wood, Direction.EAST, 45,2);
        clearOriginal(level, wood, Direction.WEST, 52,0, 52,1, 53,1, 53,4);

        furnishOnCabinet(level, TELEVISION, ModBlocks.TV_1.get());
        furnishOnCabinet(level, new BlockPos(51,37,-2), ModBlocks.RADIO.get());
        furnish(level, new BlockPos(53,36,-1), ModBlocks.POTTED_PLANT_1.get());
        furnish(level, new BlockPos(49,36,1), ModBlocks.CARPET_2.get());
        furnish(level, new BlockPos(47,36,3), ModBlocks.STOOL.get());
        furnish(level, new BlockPos(52,36,3), ModBlocks.STOOL.get());
    }

    private static void clearOriginal(ServerLevel level, Block block, Direction facing, int... coordinates) {
        var decor = (MapDecorStaticBlock) block;
        for (int i = 0; i < coordinates.length; i += 2) {
            var main = new BlockPos(coordinates[i], 36, coordinates[i + 1]);
            boolean original = decor.placementPositions(main, facing).stream().allMatch(cell -> {
                var state = level.getBlockState(cell);
                return state.is(block) && state.getValue(MapDecorStaticBlock.FACING) == facing
                        && state.getValue(MapDecorStaticBlock.PART) == (main.equals(cell)
                        ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION)
                        && level.getBlockEntity(cell) == null;
            });
            if (original) MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(main, false));
        }
    }

    private static void furnishOnCabinet(ServerLevel level, BlockPos pos, Block appliance) {
        if (!level.isEmptyBlock(pos.below()) || !level.isEmptyBlock(pos)) return;
        level.setBlockAndUpdate(pos.below(), ModBlocks.OAK_BEDSIDE_CABINET.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        furnish(level, pos, appliance);
    }

    private static void furnish(ServerLevel level, BlockPos pos, Block block) {
        var decor = (MapDecorStaticBlock) block;
        var state = decor.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        if (pos.equals(TELEVISION) && block == ModBlocks.TV_1.get())
            state = state.setValue(com.stardew.craft.block.tv.TVBlock.SPORTS_BROADCAST, true);
        placeDecor(level, pos, state);
    }

    private static boolean placeDecor(ServerLevel level, BlockPos pos, BlockState state) {
        var decor = (MapDecorStaticBlock) state.getBlock();
        // A chunk and its SavedData may reach disk separately. These town-only wall
        // pieces have no item form, so their exact matching cells can be recovered.
        boolean publicDisplay = decor instanceof com.stardew.craft.block.decor.WallDecalBlock;
        var extension = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        for (var cell : decor.placementPositions(pos, state.getValue(MapDecorStaticBlock.FACING))) {
            var existing = level.getBlockState(cell);
            if (!existing.isAir() && !(publicDisplay && existing == (cell.equals(pos) ? state : extension))) return false;
        }
        boolean needsMain = level.isEmptyBlock(pos);
        if (needsMain && !level.setBlockAndUpdate(pos, state)) return false;
        if (decor.placeExtensions(level, pos, state)) return true;
        if (needsMain) MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(pos, false));
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Installed", installed);
        tag.putBoolean("Panelled", panelled);
        for (var addition : delivered) tag.putBoolean(addition.saveKey, true);
        return tag;
    }
}
