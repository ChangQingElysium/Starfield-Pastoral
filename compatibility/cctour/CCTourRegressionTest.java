package com.stardew.craft.cutscene.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.server.EventSeenData;
import java.io.DataInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Uses production path planning and native collision shapes; never starts a game or writes a save. */
class CCTourRegressionTest {
    @BeforeAll static void bootstrap() throws Exception {
        // Plain JUnit does not run ModLauncher's Event subclass transformer. The
        // vanilla bootstrap registers Forge network listeners even without a connection.
        // Supply only their normal inherited listener lists; no network is used here.
        var helper = net.minecraftforge.eventbus.api.EventListenerHelper.class
                .getDeclaredMethod("getListenerListInternal", Class.class, boolean.class);
        helper.setAccessible(true);
        prepareForgeListeners(net.minecraftforge.network.NetworkEvent.class, helper);
        for (var type : net.minecraftforge.network.NetworkEvent.class.getDeclaredClasses()) {
            if (net.minecraftforge.eventbus.api.Event.class.isAssignableFrom(type)) prepareForgeListeners(type, helper);
        }
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
    }

    private static void prepareForgeListeners(Class<?> type, Method helper) throws Exception {
        if (type != net.minecraftforge.eventbus.api.Event.class) prepareForgeListeners(type.getSuperclass(), helper);
        helper.invoke(null, type, true);
    }

    private static JsonObject event() throws Exception {
        try (var input = CCTourRegressionTest.class.getResourceAsStream("/data/stardewcraft/cutscene_events/lewis_cc_tour.json")) {
            assertNotNull(input);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static List<JsonObject> commands(JsonObject root) {
        var result = new ArrayList<JsonObject>();
        for (var value : root.getAsJsonArray("commands")) {
            var command = value.getAsJsonObject(); result.add(command);
            if (command.has("commands")) result.addAll(commands(command));
        }
        return result;
    }

    @Test void everyAuthoredWalkReachesItsDestinationInTheShippedTownAndInterior() throws Exception {
        var level = allocate(RouteLevel.class); level.world = new ShippedGeometry();
        var actors = new HashMap<String, RouteMob>(); int walks = 0;
        for (var command : commands(event())) {
            String kind = command.get("cmd").getAsString();
            if (kind.equals("teleport_cc")) { level.interior = true; actors.clear(); continue; }
            if (!kind.equals("spawn_actor") && !kind.equals("move_actor") && !kind.equals("navigate_actor")) continue;
            String tag = command.get("actor").getAsString();
            var end = new Vec3(command.get("x").getAsDouble(), command.get("y").getAsDouble(), command.get("z").getAsDouble());
            if (kind.equals("spawn_actor")) {
                var actor = allocate(RouteMob.class); actor.place(end); actors.put(tag, actor);
                assertTrue(level.noCollision(actor, actor.getBoundingBox()), "Actor spawn intersects shipped geometry: " + command);
            } else {
                var actor = actors.get(tag); assertNotNull(actor, command.toString());
                var path = plan(level, actor, end);
                assertFalse(path.isEmpty(), "Walk aborts instead of completing the tour: " + command);
                actor.place(path.get(path.size() - 1)); walks++;
            }
        }
        assertEquals(10, walks);
    }

    @Test void reproducesTheOldBlockedDoorAndUnsupportedStairDestinations() throws Exception {
        var level = allocate(RouteLevel.class); level.world = new ShippedGeometry();
        var actor = allocate(RouteMob.class); actor.place(new Vec3(54.5, 66, -47.5));
        assertTrue(plan(level, actor, new Vec3(54.5, 66, -48.5)).isEmpty());
        assertTrue(plan(level, actor, new Vec3(54.5, 67, -50.5)).isEmpty());
        level.interior = true; actor.place(new Vec3(7.5, 3, 38.5));
        assertTrue(plan(level, actor, new Vec3(16.5, 3, 38.5)).isEmpty());
    }

    @Test void arrivalWaitsForTheActualRoomAnchorAndPosition() {
        var origin = new Vec3(18816, 69, 18816);
        assertFalse(TeleportCCCommand.hasArrived(new Vec3(54.5, 66, -47.5), origin, (x, z) -> true));
        assertFalse(TeleportCCCommand.hasArrived(new Vec3(54.5, 66, -47.5), null, (x, z) -> true));
        assertTrue(TeleportCCCommand.hasArrived(origin.add(16.5, 1, 37.5), origin, (x, z) -> true));
        assertFalse(TeleportCCCommand.hasArrived(origin.add(16.5, 1, 237.5), origin, (x, z) -> true));
        assertFalse(TeleportCCCommand.hasArrived(origin.add(16.5, 1, 37.5), origin,
                (x, z) -> x != ((int) origin.x >> 4) || z != ((int) origin.z >> 4)));
    }

    @Test void legacySeenRecordSurvivesCanonicalizationAndSaveReload() throws Exception {
        var previous = EventRegistry.getRawJsonMap();
        try {
            EventRegistry.loadFromJsonStrings(Map.of("lewis_cc_tour", event().toString()));
            var player = UUID.randomUUID(); var raw = new CompoundTag(); var row = new CompoundTag();
            var ids = new net.minecraft.nbt.ListTag(); ids.add(net.minecraft.nbt.StringTag.valueOf("611439"));
            row.putUUID("UUID", player); row.put("Events", ids); raw.putInt("PlayerCount", 1); raw.put("Player_0", row);
            var seen = EventSeenData.load(raw, RegistryAccess.EMPTY);
            assertTrue(seen.hasSeen(player, "lewis_cc_tour"));
            var loaded = EventSeenData.load(seen.save(new CompoundTag()), RegistryAccess.EMPTY);
            assertTrue(loaded.hasSeen(player, "lewis_cc_tour"));
            assertTrue(loaded.hasSeen(player, "611439"));
        } finally { EventRegistry.loadFromJsonStrings(previous); }
    }

    @SuppressWarnings("unchecked")
    private static List<Vec3> plan(ClientLevel level, Mob actor, Vec3 end) throws Exception {
        Method method = NavigateActorCommand.class.getDeclaredMethod("buildPath", ClientLevel.class, Mob.class, Vec3.class, Vec3.class);
        method.setAccessible(true);
        return (List<Vec3>) method.invoke(null, level, actor, actor.position(), end);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe"); Field field = unsafe.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
    }

    private static final class RouteMob extends Mob {
        RouteMob(ClientLevel level) { super(EntityType.ZOMBIE, level); }
        // Route planning only needs the actor's position/box. Avoid constructing
        // unrelated Forge capability/fluid registries in this plain-JVM fixture.
        void place(Vec3 pos) throws Exception {
            for (var entry : Map.of("position", pos, "blockPosition", BlockPos.containing(pos),
                    "bb", new AABB(pos.x - .3, pos.y, pos.z - .3, pos.x + .3, pos.y + 1.8, pos.z + .3)).entrySet()) {
                Field field = Entity.class.getDeclaredField(entry.getKey()); field.setAccessible(true); field.set(this, entry.getValue());
            }
        }
        @Override public float maxUpStep() { return 1; }
        @Override public boolean isDescending() { return false; }
        @Override public net.minecraft.world.item.ItemStack getMainHandItem() { return net.minecraft.world.item.ItemStack.EMPTY; }
    }

    private static final class RouteLevel extends ClientLevel {
        ShippedGeometry world; boolean interior;
        private RouteLevel() { super(null, null, null, null, 0, 0, null, null, false, 0); }
        @Override public boolean hasChunkAt(BlockPos pos) { return true; }
        @Override public BlockState getBlockState(BlockPos pos) { return world.block(pos, interior); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public BlockGetter getChunkForCollisions(int x, int z) { return this; }
        @Override public WorldBorder getWorldBorder() { return new WorldBorder(); }
        @Override public int getMinBuildHeight() { return -64; }
        @Override public int getHeight() { return 384; }
        @Override public Supplier<ProfilerFiller> getProfilerSupplier() { return () -> InactiveProfiler.INSTANCE; }
        @Override public List<VoxelShape> getEntityCollisions(Entity entity, AABB box) { return List.of(); }
    }

    private static final class ShippedGeometry {
        final Map<BlockPos, BlockState> town = new HashMap<>();
        final Map<String, BlockState> states = new HashMap<>();
        final Map<Long, CompoundTag> chunks = new HashMap<>();
        final Map<String, byte[]> regions = new HashMap<>();
        CompoundTag schematic; int[] ids; Map<Integer, String> palette;

        BlockState block(BlockPos pos, boolean interior) {
            try {
                return interior ? state(interiorState(pos)) : town.computeIfAbsent(pos.immutable(), key -> {
                    try { return state(townState(key)); } catch (Exception e) { throw new IllegalStateException(e); }
                });
            } catch (Exception e) { throw new IllegalStateException("Could not read shipped collision at " + pos, e); }
        }

        private BlockState state(String value) {
            return states.computeIfAbsent(value, key -> {
                String id = key.split("\\[")[0];
                // These project blocks inherit Block's full-cube collision, including all styles.
                if (List.of("stardewcraft:dirt", "stardewcraft:grass_block", "stardewcraft:flooring_block", "stardewcraft:wallpaper_block", "stardewcraft:small_bush").contains(id))
                    return Blocks.STONE.defaultBlockState();
                assertFalse(id.startsWith("stardewcraft:"), "Unreviewed mod collision in fixture: " + key);
                // Vanilla 1.20 NBT loading ignores this 1.21-only barrier property.
                if (key.equals("minecraft:barrier[waterlogged=false]")) return Blocks.BARRIER.defaultBlockState();
                try { return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), key, true).blockState(); }
                catch (Exception e) { throw new IllegalStateException(key, e); }
            });
        }

        private String townState(BlockPos pos) throws Exception {
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
            long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
            CompoundTag chunk = chunks.get(key);
            if (chunk == null) {
                String region = "/pregen/stardew_valley/region/r." + (cx >> 5) + "." + (cz >> 5) + ".mca";
                byte[] raw = regions.get(region);
                if (raw == null) { try (var input = getClass().getResourceAsStream(region)) { assertNotNull(input, region); raw = input.readAllBytes(); } regions.put(region, raw); }
                var bytes = ByteBuffer.wrap(raw); int offset = (bytes.getInt(4 * ((cx & 31) + (cz & 31) * 32)) >>> 8) * 4096;
                assertTrue(offset > 0 && raw[offset + 4] == 2);
                try (var input = new DataInputStream(new InflaterInputStream(new java.io.ByteArrayInputStream(raw, offset + 5, bytes.getInt(offset) - 1)))) {
                    chunk = NbtIo.read(input); chunks.put(key, chunk);
                }
            }
            for (var value : chunk.getList("sections", 10)) {
                var section = (CompoundTag) value; if (section.getByte("Y") != pos.getY() >> 4) continue;
                var blocks = section.getCompound("block_states"); var choices = blocks.getList("palette", 10); long[] data = blocks.getLongArray("data");
                int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(choices.size() - 1)), per = 64 / bits;
                int index = (pos.getY() & 15) * 256 + (pos.getZ() & 15) * 16 + (pos.getX() & 15);
                var selected = choices.getCompound(data.length == 0 ? 0 : (int) ((data[index / per] >>> ((index % per) * bits)) & ((1L << bits) - 1)));
                var properties = selected.getCompound("Properties"); var entries = new ArrayList<String>();
                for (String property : properties.getAllKeys()) entries.add(property + "=" + properties.getString(property));
                return selected.getString("Name") + (entries.isEmpty() ? "" : "[" + String.join(",", entries) + "]");
            }
            return "minecraft:air";
        }

        private String interiorState(BlockPos pos) throws Exception {
            if (schematic == null) {
                try (var stream = getClass().getResourceAsStream("/data/stardewcraft/structures/interior/community_center_ruins.schem");
                     var input = new DataInputStream(new GZIPInputStream(stream))) {
                    schematic = NbtIo.read(input).getCompound("Schematic");
                }
                var blocks = schematic.getCompound("Blocks"); palette = new HashMap<>(); var choices = blocks.getCompound("Palette");
                for (String name : choices.getAllKeys()) palette.put(choices.getInt(name), name);
                ids = new int[schematic.getShort("Width") * schematic.getShort("Height") * schematic.getShort("Length")];
                int cursor = 0, number = 0, shift = 0;
                for (byte b : blocks.getByteArray("Data")) { number |= (b & 127) << shift; if ((b & 128) != 0) shift += 7; else { ids[cursor++] = number; number = 0; shift = 0; } }
                assertEquals(ids.length, cursor);
            }
            int x = pos.getX(), y = pos.getY(), z = pos.getZ(), w = schematic.getShort("Width"), h = schematic.getShort("Height"), l = schematic.getShort("Length");
            return x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= l ? "minecraft:air" : palette.get(ids[(y * l + z) * w + x]);
        }
    }
}
