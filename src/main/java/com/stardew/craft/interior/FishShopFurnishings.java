package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FishShopBaitTrayBlock;
import com.stardew.craft.block.decor.FishShopBaitTrayBlock.Stock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.NpcRoomSurfaceBlock;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.blockentity.DecorBlockEntity;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.templates.TemplateBlockEntity;
import com.stardew.craft.templates.TemplateContent;
import com.stardew.craft.templates.TemplateShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Fits out the authored shop and the separate shop interior visible through the pier windows. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FishShopFurnishings extends SavedData {
    private boolean installed;

    private static FishShopFurnishings data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(FishShopFurnishings::new,
                FishShopFurnishings::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(FishShopFurnishings::new,
                FishShopFurnishings::load)), "stardewcraft_fish_shop_room");
    }

    public static void resetForPregen(ServerLevel level) {
        var data = data(level);
        data.installed = false;
        data.setDirty();
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0 || !level.hasChunksAt(new BlockPos(59, 30, 140), new BlockPos(72, 64, 149))) return;
        var data = data(level);
        if (data.installed || !level.getBlockState(new BlockPos(61, 32, 142)).is(Blocks.LADDER)) return;
        decorateRoom(level);
        decoratePierWindow(level);
        data.installed = true;
        data.setDirty();
    }

    private static void decorateRoom(ServerLevel level) {
        for (int x = 59; x <= 72; x++) {
            wall(level, x, 31, 141, false);
            wall(level, x, 31, 148, false);
        }
        for (int z = 142; z <= 147; z++) {
            wall(level, 59, 31, z, false);
            wall(level, 72, 31, z, false);
            for (int x = 60; x <= 71; x++) {
                BlockPos floor = new BlockPos(x, 30, z);
                if (level.getBlockEntity(floor) instanceof DecorBlockEntity old
                        && "1".equals(old.getStyleId()) && old.getSegmentOverride() < 0)
                    level.setBlock(floor, floorAt(x, z), 2);
            }
        }
        BlockPos corner = new BlockPos(63, 31, 144);
        BlockState pot = level.getBlockState(corner.above());
        if (pot.is(ModBlocks.POTTED_PLANT_3.get()) && emptyTable(level, corner, ModBlocks.HOSPITAL_COUNTER.get())
                && level.isEmptyBlock(corner.north()) && level.isEmptyBlock(corner.north().above())
                && level.getBlockState(corner.north().below()).is(ModBlocks.FISH_SHOP_FLOOR.get())) {
            level.setBlock(corner.north(), level.getBlockState(corner), 2);
            level.setBlock(corner.north().above(), pot, 2);
            MapDecorStaticBlock.replaceStructureCell(level, corner.above(), Blocks.AIR.defaultBlockState(), 2);
        }
        // The old tank sits one cell too far to the right. Move all three seats of the back counter together.
        BlockPos left = corner.east();
        BlockState tank = level.getBlockState(left.east(2));
        if (emptyTable(level, left, ModBlocks.HOSPITAL_COUNTER.get()) && level.isEmptyBlock(left.above())
                && tank.is(ModBlocks.FISH_SHOP_COUNTER.get()) && tank.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                && tank.getValue(MapDecorStaticBlock.FACING) == Direction.NORTH
                && level.getBlockState(left.east()) == tank.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION)
                && level.isEmptyBlock(left.east().above()) && level.isEmptyBlock(left.east(2).above())) {
            var counter = level.getBlockState(left);
            MapDecorStaticBlock.replaceStructureCell(level, left, tank.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
            MapDecorStaticBlock.replaceStructureCell(level, left.east(), tank, 2);
            MapDecorStaticBlock.replaceStructureCell(level, left.east(2), counter, 2);
        }
        trays(level, 63, 32, 144, Direction.EAST, Stock.WEED, Stock.SHRIMP, Stock.CHUM);
        trays(level, 67, 32, 144, Direction.WEST, Stock.GRIT, Stock.WORMS, Stock.ROE);
        tabletop(level, new BlockPos(66, 32, 144), ModBlocks.HOSPITAL_COUNTER.get(), facing(ModBlocks.FISH_SHOP_TILL.get(), Direction.SOUTH));
        tabletop(level, new BlockPos(69, 32, 142), ModBlocks.BIRCH_TABLE.get(), facing(ModBlocks.FISH_SHOP_TACKLE_BOX.get(), Direction.SOUTH));
        wallDecor(level, new BlockPos(63, 33, 142), ModBlocks.SHIP_WHEEL_ORNAMENT.get());
        wallDecor(level, new BlockPos(68, 32, 142), ModBlocks.PAPER_CHECKLIST.get());
        porthole(level);
    }

    private static void decoratePierWindow(ServerLevel level) {
        if (!level.getBlockState(new BlockPos(63, 60, 142)).is(Blocks.LADDER)) return;
        for (int x = 62; x <= 71; x++) wall(level, x, 60, 141, true);
        for (int x = 63; x <= 71; x++) {
            for (int z = 142; z <= 147; z++) {
                var pos = new BlockPos(x, 59, z);
                if (level.getBlockState(pos).is(Blocks.SPRUCE_PLANKS)) level.setBlock(pos, floorAt(x, z), 2);
            }
        }
        trays(level, 64, 61, 144, Direction.EAST, Stock.WEED, Stock.SHRIMP, Stock.CHUM);
        trays(level, 68, 61, 144, Direction.WEST, Stock.GRIT, Stock.WORMS, Stock.ROE);
        tabletop(level, new BlockPos(67, 61, 143), ModBlocks.HOSPITAL_COUNTER.get(), facing(ModBlocks.FISH_SHOP_TILL.get(), Direction.SOUTH));
        tabletop(level, new BlockPos(69, 61, 142), ModBlocks.BIRCH_TABLE.get(), facing(ModBlocks.FISH_SHOP_TACKLE_BOX.get(), Direction.SOUTH));
    }

    private static BlockState floorAt(int x, int z) {
        return ModBlocks.FISH_SHOP_FLOOR.get().panel(Math.floorMod(x, 2) + 2 * Math.floorMod(z, 2));
    }

    private static void wall(ServerLevel level, int x, int bottom, int z, boolean pier) {
        Block wallpaper = ModBlocks.getWallpaperStyleBlock("11").get();
        for (int band = 0; band < NpcRoomSurfaceBlock.WALL_HEIGHT; band++) {
            var pos = new BlockPos(x, bottom + band, z);
            var old = level.getBlockState(pos);
            // Openings, door frames, saved furnishings and other finishes remain in place.
            if (level.getBlockEntity(pos) == null && (old.is(wallpaper)
                    || (!pier && band == 0 && old.is(Blocks.STRIPPED_SPRUCE_WOOD))))
                level.setBlock(pos, ModBlocks.FISH_SHOP_WALL.get().panel(band), 2);
        }
    }

    private static void porthole(ServerLevel level) {
        var pos = new BlockPos(67, 33, 142);
        BlockState old = level.getBlockState(pos);
        if (!old.is(ModBlocks.SHOP_WINDOW_1.get()) || old.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                || old.getValue(MapDecorStaticBlock.FACING) != Direction.SOUTH
                || level.getBlockState(pos.above()) != old.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION)
                || !level.getBlockState(pos.north()).is(ModBlocks.FISH_SHOP_WALL.get())
                || !level.getBlockState(pos.north(2)).is(ModBlocks.SAND.get())) return;
        MapDecorStaticBlock.replaceStructureCell(level, pos, Blocks.AIR.defaultBlockState(), 2);
        MapDecorStaticBlock.replaceStructureCell(level, pos.above(), Blocks.AIR.defaultBlockState(), 2);
        var orphan = pos.above().south();
        var extension = old.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        if (level.getBlockState(orphan) == extension.setValue(MapDecorStaticBlock.FACING, Direction.NORTH))
            MapDecorStaticBlock.replaceStructureCell(level, orphan, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos.north(2), Blocks.OCHRE_FROGLIGHT.defaultBlockState(), 3);
        level.setBlock(pos.north(), TemplateContent.TEMPLATE_BLOCKS.get(TemplateShape.ROUND_WINDOW).get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos.north()) instanceof TemplateBlockEntity window)
            window.setMaterial(Blocks.STRIPPED_OAK_WOOD.defaultBlockState());
    }

    private static BlockState facing(Block block, Direction direction) {
        return block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, direction);
    }

    private static void wallDecor(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        if (level.isEmptyBlock(pos) && level.getBlockState(pos.north()).is(ModBlocks.FISH_SHOP_WALL.get())
                && state.canSurvive(level, pos)) level.setBlock(pos, state, 3);
    }

    private static boolean emptyTable(ServerLevel level, BlockPos pos, Block table) {
        return level.getBlockState(pos).is(table) && level.getBlockEntity(pos) instanceof TableDisplayBlockEntity display
                && !display.hasDisplayItem() && display.getClothColor() == OakTableBlock.DEFAULT_CLOTH_COLOR;
    }

    private static void tabletop(ServerLevel level, BlockPos pos, Block table, BlockState decor) {
        if (level.isEmptyBlock(pos) && emptyTable(level, pos.below(), table)) level.setBlock(pos, decor, 3);
    }

    private static void trays(ServerLevel level, int x, int y, int z, Direction direction, Stock... stock) {
        var tray = facing(ModBlocks.FISH_SHOP_BAIT_TRAY.get(), direction);
        for (int i = 0; i < stock.length; i++)
            tabletop(level, new BlockPos(x, y, z + i), ModBlocks.HOSPITAL_COUNTER.get(), tray.setValue(FishShopBaitTrayBlock.STOCK, stock[i]));
    }

    private static FishShopFurnishings load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FishShopFurnishings();
        data.installed = tag.getBoolean("Installed");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Installed", installed);
        return tag;
    }
}
