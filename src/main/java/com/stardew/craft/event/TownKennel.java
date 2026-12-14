package com.stardew.craft.event;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DogHouseBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.templates.TemplateBlockEntity;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Dusty's pen beside Alex's house in the installed valley. */
public final class TownKennel {
    public static final BlockPos BOWL = new BlockPos(43, 64, 9);

    private TownKennel() {}

    public static boolean isPresent(Level level) {
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY) || !level.hasChunkAt(BOWL)) return false;
        var house = ModBlocks.DOG_HOUSE.get();
        var main = level.getBlockState(BOWL);
        if (!main.is(house) || main.getValue(DogHouseBlock.CELL) != 0
                || main.getValue(DogHouseBlock.FACING) != Direction.SOUTH
                || main.getValue(DogHouseBlock.PART) != DogHouseBlock.Part.MAIN) return false;
        for (int cell = 1; cell <= 2; cell++) {
            var offset = DogHouseBlock.rotateOffset(DogHouseBlock.localOffset(cell), Direction.SOUTH);
            if (level.getBlockState(BOWL.offset(offset)) != house.displayStateAt(main, offset)) return false;
        }
        return true;
    }

    private record Change(BlockPos pos, BlockState state) {}

    static void upgrade(ServerLevel level, LevelChunk chunk) {
        if (!chunk.getBlockState(new BlockPos(41, 65, 8)).is(Blocks.STRIPPED_SPRUCE_WOOD)) return;
        // Validate the complete old building (including its hollow interior and roof materials)
        // before the first write. Nearby furniture and fence cells are outside the selection.
        List<Change> changes = new ArrayList<>();
        var blocks = level.holderLookup(Registries.BLOCK);
        for (var row : Legacy.CELLS) {
            int[] xyz = row.getIntArray("pos");
            var pos = new BlockPos(xyz[0], xyz[1], xyz[2]);
            var before = NbtUtils.readBlockState(blocks, row.getCompound("before"));
            if (chunk.getBlockState(pos) != before) return;
            var entity = chunk.getBlockEntity(pos);
            if (entity instanceof TemplateBlockEntity template && row.contains("data")) {
                if (!row.getCompound("data").equals(template.saveWithoutMetadata())) return;
            } else if (entity != null || row.contains("data")) return;
            var after = NbtUtils.readBlockState(blocks, row.getCompound("after"));
            if (before != after) changes.add(new Change(pos, after));
        }
        for (var change : changes) {
            level.setBlock(change.pos(), change.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
                    | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    private static final class Legacy {
        static final List<CompoundTag> CELLS = read();

        private static List<CompoundTag> read() {
            try (var in = TownKennel.class.getResourceAsStream("/pregen/stardew_valley/town_kennel_legacy.nbt")) {
                if (in == null) throw new IOException("Missing town kennel layout");
                return com.stardew.craft.port.PortNbtIo.readCompressed(in, new net.minecraft.nbt.NbtAccounter(1L << 20))
                        .getList("cells", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast).toList();
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read legacy town kennel", e);
            }
        }
    }
}
