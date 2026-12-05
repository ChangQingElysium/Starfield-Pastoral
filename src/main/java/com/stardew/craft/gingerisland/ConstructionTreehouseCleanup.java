package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import com.stardew.craft.port.PortNbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;

@EventBusSubscriber(modid="stardewcraft")
public final class ConstructionTreehouseCleanup {
    private static final ResourceLocation KEY = new ResourceLocation("stardewcraft","removed_construction_treehouse");
    private record Cell(BlockPos pos, BlockState state, CompoundTag item) {}
    private static List<Cell> template;
    private ConstructionTreehouseCleanup() {}

    @SubscribeEvent public static void whenVisible(ChunkWatchEvent.Watch event) {
        var level = event.getLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY && level.dimension() != IslandInstanceSlots.DIMENSION) return;
        var origin = IslandInstanceSlots.translation(level,event.getPos().getWorldPosition());
        int x = event.getPos().x - (origin.getX() >> 4), z = event.getPos().z - (origin.getZ() >> 4);
        if (x < 18 || x > 19 || z < 114 || z > 115) return;
        String site = level.dimension().location() + "/" + origin.asLong();
        var storage = level.getServer().getCommandStorage();
        var done = storage.get(KEY);
        if (done.contains(site)) return;
        if (!level.hasChunksAt(origin.offset(292,105,1829),origin.offset(308,119,1843))) return;
        removeIfIntact(level,origin);
        done.putBoolean(site,true);
        storage.set(KEY,done);
    }

    static boolean removeIfIntact(ServerLevel level,BlockPos origin) {
        if (template == null) template = load(level);
        // A customized copy remains intact, including its supports and the contents of either pot.
        boolean intact = template.stream().allMatch(cell -> matches(level,cell,origin.offset(cell.pos)));
        if (intact) {
            for (var cell : template) {
                var pos = origin.offset(cell.pos);
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return intact;
    }

    private static boolean matches(ServerLevel level,Cell cell,BlockPos pos) {
        if (level.getBlockState(pos) != cell.state) return false;
        var be = level.getBlockEntity(pos);
        if (cell.item == null) return be == null;
        if (!(be instanceof DecoratedPotBlockEntity pot)) return false;
        var tag = pot.saveWithoutMetadata();
        // 1.20.1 pots have four brick faces and no inventory. Preserve decorated
        // pots, capabilities and any other mod-owned persistent data.
        if (tag.contains("ForgeData", Tag.TAG_COMPOUND) && tag.getCompound("ForgeData").isEmpty())
            tag.remove("ForgeData");
        return pot.getDecorations().equals(DecoratedPotBlockEntity.Decorations.EMPTY)
                && tag.getAllKeys().stream().allMatch("sherds"::equals);
    }

    private static List<Cell> load(ServerLevel level) {
        try (var input = Objects.requireNonNull(ConstructionTreehouseCleanup.class.getResourceAsStream("/pregen/stardew_valley/removed_treehouse.nbt"))) {
            var tag = PortNbtIo.readCompressed(input,new NbtAccounter(1 << 20));
            var palette = tag.getList("palette",Tag.TAG_COMPOUND);
            var result = new ArrayList<Cell>();
            for (var raw : tag.getList("blocks",Tag.TAG_COMPOUND)) {
                var row = (CompoundTag)raw;
                var p = row.getIntArray("pos");
                result.add(new Cell(new BlockPos(p[0],p[1],p[2]),NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                        palette.getCompound(row.getInt("state"))),row.contains("item") ? row.getCompound("item") : null));
            }
            return List.copyOf(result);
        } catch (IOException e) { throw new IllegalStateException("Reading legacy construction treehouse",e); }
    }
}
