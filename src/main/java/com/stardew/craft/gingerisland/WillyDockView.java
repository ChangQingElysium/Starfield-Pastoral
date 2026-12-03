package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A personal view of just the changed boat timbers, in the real fish shop. */
@EventBusSubscriber(modid = "stardewcraft")
public final class WillyDockView {
    private record Cell(BlockState broken, BlockState fixed) {
        BlockState forPlayer(BlockState actual, boolean repaired) {
            return actual == broken || actual == fixed ? (repaired ? fixed : broken) : actual;
        }
    }
    private record View(ServerLevel level, boolean fixed) {}
    private static final Map<UUID, View> views = new HashMap<>();
    private static Map<BlockPos, Cell> cells = Map.of();
    private WillyDockView() {}

    static Map<BlockPos, BlockState> read(ServerLevel level, String name) {
        var template = level.getStructureManager().get(new ResourceLocation(
                "stardewcraft", "ginger_island/willy_dock_" + name)).orElseThrow();
        var tag = template.save(new CompoundTag());
        var palette = tag.getList("palette", Tag.TAG_COMPOUND);
        var states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++)
            states[i] = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(i));
        var result = new HashMap<BlockPos, BlockState>();
        for (var raw : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            var p = entry.getList("pos", Tag.TAG_INT);
            result.put(WillyDockRooms.MIN.offset(p.getInt(0), p.getInt(1), p.getInt(2)), states[entry.getInt("state")]);
        }
        return result;
    }

    static void sync(ServerPlayer player, boolean fixed) {
        var view = new View(player.serverLevel(), fixed);
        if (view.equals(views.get(player.getUUID()))) return;
        if (cells.isEmpty()) {
            var broken = read(view.level, "damaged");
            var result = new HashMap<BlockPos, Cell>();
            read(view.level, "repair_changes").forEach((pos, state) -> result.put(pos, new Cell(broken.get(pos), state)));
            cells = Map.copyOf(result);
        }
        views.put(player.getUUID(), view);
        send(player, view, null, false);
    }

    private static void send(ServerPlayer player, View view, ChunkPos chunk, boolean restore) {
        if (player.level() != view.level) return;
        for (var entry : cells.entrySet()) {
            var pos = entry.getKey();
            if (chunk != null && (pos.getX() >> 4 != chunk.x || pos.getZ() >> 4 != chunk.z)) continue;
            if (!view.level.hasChunkAt(pos)) continue;
            var state = view.level.getBlockState(pos);
            player.connection.send(new ClientboundBlockUpdatePacket(pos, restore ? state : entry.getValue().forPlayer(state, view.fixed)));
        }
    }

    @SubscribeEvent public static void onChunkSent(ChunkWatchEvent.Watch event) {
        var view = views.get(event.getPlayer().getUUID());
        if (view != null && view.level == event.getLevel()) send(event.getPlayer(), view, event.getPos(), false);
    }

    public static BlockState collision(ServerPlayer player, BlockPos pos, BlockState actual) {
        var view = views.get(player.getUUID());
        if (view == null || view.level != player.level()) return actual;
        var cell = cells.get(pos);
        return cell == null ? actual : cell.forPlayer(actual, view.fixed);
    }

    static void clear(ServerPlayer player) {
        var old = views.remove(player.getUUID());
        if (old != null) send(player, old, null, true);
    }
    static void logout(UUID player) { views.remove(player); }
    static void stop() { views.clear(); cells = Map.of(); }
}
