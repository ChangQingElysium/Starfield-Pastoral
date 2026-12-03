package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.terrain.TerrainWorldUpgrade;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** A dry training and changing room opening onto the bottom landing of the east spa stair. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class BathhouseWeightRoom extends SavedData {
    private static final BlockPos LANDING = new BlockPos(-16, 80, -184);
    private boolean finished;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0 || !level.hasChunkAt(LANDING)
                || !level.hasChunkAt(new BlockPos(-19, 85, -179))
                || !level.hasChunkAt(new BlockPos(-17, 80, -175))
                || !level.hasChunkAt(new BlockPos(-7, 80, -175))) return;
        var data = level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(BathhouseWeightRoom::new,
                BathhouseWeightRoom::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(BathhouseWeightRoom::new,
                BathhouseWeightRoom::load)), "stardewcraft_bathhouse_weight_room");
        if (data.finished) {
            for (var player : level.players()) {
                if (!player.isSpectator() && inside(player.blockPosition()))
                    NpcDialogueEventData.get(level.getServer()).activate(player.getUUID(), "firstVisit_BathHouse_MensLocker");
            }
            return;
        }
        if (!level.getBlockState(new BlockPos(-19, 85, -179)).is(Blocks.SPRUCE_DOOR)
                || !level.getBlockState(new BlockPos(-23, 85, -174)).is(Blocks.BIRCH_DOOR)) return;

        Map<BlockPos, BlockState> room = layout();
        // Inspect the complete footprint before changing anything in an existing save.
        for (var entry : room.entrySet()) {
            var pos = entry.getKey();
            var existing = level.getBlockState(pos);
            var before = original(pos);
            // The map installer and the legacy chunk upgrader vary dirt with this same seed.
            if ((existing != before && existing != TerrainWorldUpgrade.varied(before, level.getSeed(), pos))
                    || level.getBlockEntity(pos) != null) {
                data.finished = true;
                data.setDirty();
                StardewCraft.LOGGER.info("Preserved modified spa footprint at {}", pos);
                return;
            }
        }
        room.forEach((pos, state) -> level.setBlock(pos, state, 2));
        data.finished = true;
        data.setDirty();
    }

    public static boolean inside(BlockPos pos) {
        return pos != null && pos.getX() >= -17 && pos.getX() <= -7 && pos.getY() >= 80
                && pos.getY() <= 82 && pos.getZ() >= -184 && pos.getZ() <= -175;
    }

    private static BlockState original(BlockPos pos) {
        if (pos.getZ() == -184) return Blocks.PRISMARINE_BRICKS.defaultBlockState();
        if (pos.getX() <= -12 && pos.getZ() <= -181 && pos.getY() <= 80)
            return Blocks.PRISMARINE.defaultBlockState();
        return ModBlocks.DIRT.get().defaultBlockState();
    }

    private static Map<BlockPos, BlockState> layout() {
        var room = new LinkedHashMap<BlockPos, BlockState>();
        for (int z = -183; z <= -175; z++) {
            // The southern lockers sit below the original garden and its pond liner.
            int ceiling = z <= -179 ? 83 : 82;
            for (int x = -17; x <= -7; x++) {
                boolean wall = x == -17 || x == -7 || z == -183 || z == -175;
                for (int y = 79; y <= ceiling; y++) {
                    var block = Blocks.AIR;
                    if (y == 79) block = x == -15 || z == -178 ? Blocks.SMOOTH_QUARTZ : Blocks.PRISMARINE_BRICKS;
                    else if (y == ceiling) block = Blocks.SMOOTH_STONE;
                    else if (wall) block = y == 80 ? Blocks.DARK_PRISMARINE : Blocks.LIGHT_BLUE_TERRACOTTA;
                    room.put(new BlockPos(x, y, z), block.defaultBlockState());
                }
            }
        }
        for (int z = -184; z <= -183; z++) {
            for (int y = 80; y <= 81; y++) room.put(new BlockPos(-16, y, z), Blocks.AIR.defaultBlockState());
        }
        for (int x : new int[]{-16, -12, -8}) {
            room.put(new BlockPos(x, 83, -181), Blocks.SEA_LANTERN.defaultBlockState());
            room.put(new BlockPos(x, 82, -177), Blocks.SEA_LANTERN.defaultBlockState());
        }
        // North-wall rack, two weight plates and the red upholstered bench in front of it.
        var plate = Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        for (int x : new int[]{-11, -9}) room.put(new BlockPos(x, 81, -182), plate);
        room.put(new BlockPos(-10, 81, -182), Blocks.CHAIN.defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        for (int z : new int[]{-181, -180}) {
            room.put(new BlockPos(-10, 80, z), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            room.put(new BlockPos(-10, 81, z), Blocks.RED_CARPET.defaultBlockState());
        }
        // Vented locker fronts with solid backs. The aisle stays open between the bench and the doors.
        for (int x = -13; x <= -8; x++) {
            var front = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
            room.put(new BlockPos(x, 80, -176), front);
            room.put(new BlockPos(x, 81, -176), front.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
        for (int x = -13; x <= -11; x++)
            room.put(new BlockPos(x, 80, -178), Blocks.SPRUCE_SLAB.defaultBlockState());
        return room;
    }

    private static BathhouseWeightRoom load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new BathhouseWeightRoom();
        data.finished = tag.getBoolean("Finished");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Finished", finished);
        return tag;
    }
}
