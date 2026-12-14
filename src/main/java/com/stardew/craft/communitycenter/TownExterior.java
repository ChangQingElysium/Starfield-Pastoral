package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.block.CinemaWallPosterBlock;
import com.stardew.craft.block.decor.FramedMoviePosterBlock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Authored blocks and model data at street elevation. No writes to the shared town. */
public enum TownExterior {
    CENTER_OLD, CENTER_RESTORED, WAREHOUSE, CENTER_CINEMA, STORE, STORE_RUINS, STORE_CINEMA;

    private volatile Template template;

    public record Template(BlockPos origin, int width, int height, int depth,
                           BlockState[] cells, Map<Integer, CompoundTag> appearances) {
        public int index(BlockPos pos) {
            return ((pos.getY() - origin.getY()) * depth + pos.getZ() - origin.getZ()) * width + pos.getX() - origin.getX();
        }
    }

    public Template template() {
        var loaded = template;
        return loaded != null ? loaded : loadTemplate();
    }

    private synchronized Template loadTemplate() {
        if (template != null) return template;
        String path = "/data/stardewcraft/town_exteriors/" + name().toLowerCase(Locale.ROOT) + ".nbt";
        try (var stream = Objects.requireNonNull(TownExterior.class.getResourceAsStream(path), path)) {
            var root = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
            var palette = root.getList("palette", Tag.TAG_COMPOUND);
            var states = new BlockState[palette.size()];
            for (int i = 0; i<states.length; i++) {
                var entry = palette.getCompound(i);
                var id = ResourceLocation.parse(entry.getString("Name"));
                if (!BuiltInRegistries.BLOCK.containsKey(id)) throw new IllegalStateException("Missing block " + id);
                states[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), entry);
            }
            int[] ids = root.getIntArray("states"), base = root.getIntArray("origin"), size = root.getIntArray("size");
            if (ids.length != size[0]*size[1]*size[2]) throw new IllegalStateException("Incomplete exterior " + path);
            var cells = new BlockState[ids.length];
            for (int i = 0; i<ids.length; i++) cells[i] = states[ids[i]];
            var appearance = new HashMap<Integer, CompoundTag>();
            for (var item : root.getList("appearances", Tag.TAG_COMPOUND)) {
                var tag = (CompoundTag)item;
                appearance.put(tag.getInt("cell"), tag.getCompound("appearance"));
            }
            return template = new Template(new BlockPos(base[0], base[1], base[2]), size[0], size[1], size[2], cells, Map.copyOf(appearance));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not read " + path, e);
        }
    }

    public record View(TownExterior center, TownExterior store, boolean admitted, boolean shopOpen, boolean struck, int film, int upcoming) {
        public TownExterior building(BlockPos pos) {
            return pos.getX() < 90 ? center : store;
        }

        public BlockState state(BlockPos p) {
            var building = building(p);
            var t = building.template();
            var block = t.cells[t.index(p)];
            if (building == STORE_RUINS && struck && (shopDoor(p)
                    || block.is(Blocks.SPRUCE_WALL_SIGN) && shopDoor(p.north()))) return Blocks.AIR.defaultBlockState();
            if (building == STORE && shopDoor(p)) return block.setValue(BlockStateProperties.OPEN, shopOpen);
            if ((building == CENTER_CINEMA && CinemaBoxOfficeSite.COMMUNITY_CENTER.isDoor(p))
                    || (building == STORE_CINEMA && CinemaBoxOfficeSite.STORE.isDoor(p)))
                return block.setValue(BlockStateProperties.OPEN, admitted);
            if (block.getBlock() instanceof CinemaWallPosterBlock)
                return block.setValue(FramedMoviePosterBlock.FILM, nextPoster(p) ? upcoming : film);
            return block;
        }
    }

    public static boolean nextPoster(BlockPos pos) { return pos.getX() == 51 || pos.getX() == 104; }

    public static boolean shopDoor(BlockPos pos) {
        return pos.getX() >= 108 && pos.getX() <= 109 && pos.getZ() == -17 && pos.getY() >= 65 && pos.getY() <= 66;
    }

    public static boolean contains(BlockPos pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        return x >= 44 && x <= 74 && y >= 65 && y <= 78 && z >= -64 && z <= -47
                || x >= 92 && x <= 131 && y >= 63 && y <= 77 && z >= -35 && z <= -14;
    }
}
