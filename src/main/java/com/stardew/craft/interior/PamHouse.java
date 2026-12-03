package com.stardew.craft.interior;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.VesselSignBlock;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.StructureLoader;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** World-shared replacement of Pam and Penny's trailer after the community upgrade. */
public final class PamHouse {
    public static final String UPGRADE_FLAG = "pamHouseUpgrade";
    private static final String ANONYMOUS_TOPIC = "pamHouseUpgradeAnonymous";
    private static final String DEDICATION_EVENT = "pam_house_dedication";
    private static final String FAITH_EVENT = "pam_house_faith";
    private static final BlockPos FAITH_SIGN = new BlockPos(93, 23, -7);
    public static final BlockPos ROOM = new BlockPos(66, 22, -22);
    public static final BlockPos INSIDE_DOOR = ROOM.offset(11, 1, 26);
    public static final BlockPos STREET_EXIT = new BlockPos(73, 64, 10);
    public static final String RETIRED_EXIT = "pam_house_retired_exit";
    private static final BlockPos ROOM_END = ROOM.offset(29, 10, 26);
    private static final BlockPos FACADE = new BlockPos(66, 64, 0);
    private static final Vec3 OUTSIDE_DOOR = new Vec3(73, 64, 8.5);
    private static final ResourceLocation INSTALLATION = id("pam_house_installation");
    private static final ResourceLocation ROOM_ASSET = id("interior/pam_house_authored.schem");
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private PamHouse() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft", path);
    }

    public static boolean installed(ServerLevel level) {
        return level != null && level.dimension() == ModDimensions.STARDEW_VALLEY
                && level.getServer().getCommandStorage().get(INSTALLATION).getBoolean("street_level_house");
    }

    public static boolean inFormerInterior(BlockPos position) {
        return InteriorRegionRegistry.fixedInteriorIdAt(position).equals("trailer");
    }

    /** Reveal the shared room fixture before the first frame, including when the viewer skips. */
    public static boolean prepareScene(ServerPlayer player, String eventId) {
        if ("penny_clean_trailer".equals(eventId) || "penny_taste_test".equals(eventId)) {
            var level = player.serverLevel();
            boolean upgraded = installed(level);
            String room = upgraded ? "pam_house" : "trailer";
            var penny = com.stardew.craft.npc.runtime.NpcSpawnManager.getTrackedNpc(level, "penny");
            if (penny == null || !penny.isAlive() || penny.isInvisible()
                    || !room.equals(InteriorRegionRegistry.fixedInteriorIdAt(player.blockPosition()))
                    || !room.equals(InteriorRegionRegistry.fixedInteriorIdAt(penny.blockPosition()))) return false;
            var sink = upgraded ? new BlockPos(77, 28, -17) : new BlockPos(72, 35, 1);
            var kitchen = Vec3.atBottomCenterOf(sink.south());
            var door = upgraded ? Vec3.atBottomCenterOf(INSIDE_DOOR.north()) : new Vec3(72.5, 35, 5.4);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.cutscene.network.CutsceneAnchorPayload("penny_kitchen", kitchen.x, kitchen.y, kitchen.z));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(upgraded ? "penny_house_entry" : "penny_trailer_entry", door.x, door.y, door.z));
            return true;
        }
        if ("special_order_pam_potato_juice".equals(eventId)) {
            boolean upgraded = installed(player.serverLevel());
            if (upgraded == inFormerInterior(player.blockPosition())) return false;
            var counter = com.stardew.craft.specialorder.SpecialOrderDropBoxAnchor.pamKitchenCounter(upgraded);
            var spot = Vec3.atBottomCenterOf(counter.south());
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.cutscene.network.CutsceneAnchorPayload("pam_juice_counter", spot.x, spot.y, spot.z));
            return true;
        }
        if (!FAITH_EVENT.equals(eventId)) return true;
        ServerLevel level = player.serverLevel();
        if (!installed(level) || !level.hasChunkAt(FAITH_SIGN)) return false;
        var current = level.getBlockState(FAITH_SIGN);
        Block vessel = ModBlocks.SIGN_OF_THE_VESSEL.get();
        if (current.is(vessel)) return true;
        if (!current.isAir() || level.getBlockEntity(FAITH_SIGN) != null) return false;
        var fixedSign = vessel.defaultBlockState()
                .setValue(VesselSignBlock.FIXED, true)
                .setValue(MapDecorStaticBlock.FACING, Direction.WEST);
        return fixedSign.canSurvive(level, FAITH_SIGN)
                && level.getEntities((Entity) null, new AABB(FAITH_SIGN), entity -> !entity.isSpectator()).isEmpty()
                && level.setBlockAndUpdate(FAITH_SIGN, fixedSign);
    }

    /** The original ending also starts the named topic if the player skips before choosing. */
    public static void finishDedication(ServerPlayer player, String eventId) {
        if (!DEDICATION_EVENT.equals(eventId)) return;
        var dialogue = com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.getServer());
        if (!dialogue.isActive(player.getUUID(), ANONYMOUS_TOPIC)
                && !dialogue.isActive(player.getUUID(), UPGRADE_FLAG)) {
            dialogue.activate(player.getUUID(), UPGRADE_FLAG);
        }
    }

    /** Run near the parcel on the server thread, including when opening a save with the upgrade flag. */
    public static void installIfReady(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || level.getGameTime() % 40 != 0
                || installed(level) || level.players().stream().noneMatch(
                        player -> player.position().distanceToSqr(OUTSIDE_DOOR) < 48 * 48)
                || !CCStoryFlags.anyPlayerHasFlag(UPGRADE_FLAG)) return;

        tryInstall(level);
    }

    /** Check the parcel before collecting payment, even from across the valley. */
    public static boolean canScheduleUpgrade(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || installed(level)) return false;
        // The street and the future interior each occupy only a few chunks.
        loadSiteChunks(level);
        return changes(level, "pam_cottage", FACADE, false, false) != null && canPlaceRoom(level, false);
    }

    private static void loadSiteChunks(ServerLevel level) {
        for (int cx = 65 >> 4; cx <= ROOM_END.getX() >> 4; cx++)
            for (int cz = -22 >> 4; cz <= 9 >> 4; cz++) level.getChunk(cx, cz);
    }

    public static boolean tryInstall(ServerLevel level) {
        if (installed(level)) return true;
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return false;
        loadSiteChunks(level);
        var storage = level.getServer().getCommandStorage();
        var status = storage.get(INSTALLATION).copy();
        boolean raised = status.getBoolean("authored_house");
        boolean legacy = status.getBoolean("installed") || status.getBoolean("room_placed");
        Map<BlockPos, FacadeCell> replacements;
        if (raised) {
            replacements = changes(level, "pam_cottage_level", FACADE, true, true);
        } else if (legacy) {
            replacements = changes(level, "pam_cottage_migration", new BlockPos(65, 22, -22), true, true);
            if (replacements != null && !status.getBoolean("installed")) {
                var street = changes(level, "pam_cottage", FACADE, true, false);
                if (street == null) return false;
                replacements.putAll(street);
            }
        } else {
            replacements = changes(level, "pam_cottage", FACADE, true, false);
        }
        if (replacements == null) return false;
        if (!legacy && !status.getBoolean("authored_room")) {
            if (!canPlaceRoom(level, true) || !StructureLoader.loadAndPlaceWithResult(level, ROOM_ASSET, ROOM)) return false;
            status.putBoolean("authored_room", true);
            storage.set(INSTALLATION, status.copy());
        }
        for (var entry : replacements.entrySet()) {
            if (!entry.getValue().place(level, entry.getKey())) return false;
        }
        status.putBoolean("installed", true);
        status.putBoolean("authored_house", true);
        status.putBoolean("street_level_house", true);
        storage.set(INSTALLATION, status);
        return true;
    }

    /** Fresh orders require the original parcel. A previously purchased house retains player edits. */
    private static Map<BlockPos, FacadeCell> changes(ServerLevel level, String prefix, BlockPos origin,
                                                      boolean occupants, boolean preserveEdits) {
        var before = readFacade(level, prefix + "_before", origin);
        var after = readFacade(level, prefix + "_after", origin);
        if (before.isEmpty() || !before.keySet().equals(after.keySet())) return null;
        var replacements = new LinkedHashMap<BlockPos, FacadeCell>();
        for (var entry : after.entrySet()) {
            var pos = entry.getKey();
            var current = level.getBlockState(pos);
            if (entry.getValue().matches(level, pos, current)) continue;
            if (!before.get(pos).matches(level, pos, current)) {
                if (preserveEdits) continue;
                return null;
            }
            if (occupants && !level.getEntities((Entity) null, new AABB(pos), entity -> !entity.isSpectator()).isEmpty()) return null;
            replacements.put(pos, entry.getValue());
        }
        return replacements;
    }

    private static boolean canPlaceRoom(ServerLevel level, boolean checkOccupants) {
        for (var pos : BlockPos.betweenClosed(ROOM, ROOM_END)) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(ModBlocks.DIRT.get())
                    || level.getBlockEntity(pos) != null) return false;
        }
        return !checkOccupants || level.getEntities((Entity) null,
                new AABB(Vec3.atLowerCornerOf(ROOM), Vec3.atLowerCornerOf(ROOM_END.offset(1, 1, 1))),
                entity -> !entity.isSpectator()).isEmpty();
    }

    private static Map<BlockPos, FacadeCell> readFacade(ServerLevel level, String name, BlockPos origin) {
        var template = level.getStructureManager().get(id("interior/" + name)).orElse(null);
        if (template == null) return Map.of();
        var data = template.save(new CompoundTag());
        var palette = data.getList("palette", Tag.TAG_COMPOUND);
        var decoded = new BlockState[palette.size()];
        for (int i = 0; i < palette.size(); i++) {
            decoded[i] = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(i));
        }
        var cells = new LinkedHashMap<BlockPos, FacadeCell>();
        for (var raw : data.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) raw;
            var pos = block.getList("pos", Tag.TAG_INT);
            cells.put(origin.offset(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
                    new FacadeCell(decoded[block.getInt("state")],
                            block.contains("nbt", Tag.TAG_COMPOUND) ? block.getCompound("nbt") : null));
        }
        return cells;
    }

    private record FacadeCell(BlockState state, CompoundTag nbt) {
        boolean place(ServerLevel level, BlockPos pos) {
            if (level.getBlockState(pos) != state && !level.setBlock(pos, state, UPDATE_FLAGS)) return false;
            if (nbt != null) {
                var entity = BlockEntity.loadStatic(pos, state, nbt, level.registryAccess());
                if (entity == null) return false;
                level.setBlockEntity(entity);
                entity.setChanged();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
            return true;
        }

        boolean matches(ServerLevel level, BlockPos pos, BlockState actual) {
            if (actual.getBlock() == state.getBlock() && state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
                actual = actual.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, state.getValue(net.minecraft.world.level.block.DoorBlock.OPEN));
            if (actual != state) return false;
            var existing = level.getBlockEntity(pos);
            if (nbt == null) return existing == null;
            if (existing == null) return false;
            var data = nbt.copy();
            data.putInt("x", pos.getX());
            data.putInt("y", pos.getY());
            data.putInt("z", pos.getZ());
            var baseline = BlockEntity.loadStatic(pos, state, data, level.registryAccess());
            return baseline != null && existing.saveWithFullMetadata(level.registryAccess())
                    .equals(baseline.saveWithFullMetadata(level.registryAccess()));
        }
    }
}
