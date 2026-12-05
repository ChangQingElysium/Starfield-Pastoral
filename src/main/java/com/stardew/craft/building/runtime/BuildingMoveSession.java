package com.stardew.craft.building.runtime;

import com.stardew.craft.greenhouse.GreenhouseBuildings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Owns move documents, in-place previews and recovery of legacy lifted buildings. */
public final class BuildingMoveSession {
    private BuildingMoveSession() {}

    public static boolean issue(ServerPlayer player, BuildingRecord record) {
        var active = lift(player.server, record.id());
        if (active != null && active.owner().equals(player.getUUID()) && ownsDocument(player, active)) {
            selectDocument(player, active.document());
            return true;
        }
        var document = new ItemStack(PrefabDefinitions.blueprintItem(record.family()));
        BuildingBlueprintItem.bindMove(document, record);
        var delivery = BuildingPurchasePlan.prepare(player.getInventory(), document, java.util.List.of());
        if (delivery == null || !begin(player, document, record)) {
            BuildingPlacementService.message(player, delivery == null ? "move_space" : "work_stale");
            return false;
        }
        delivery.apply(player.getInventory());
        selectDocument(player, BuildingDrafts.id(document));
        return true;
    }

    private static void selectDocument(ServerPlayer player, UUID draft) {
        var inventory = player.getInventory();
        int hotbar = net.minecraft.world.entity.player.Inventory.getSelectionSize();
        for (int i = 0; i < inventory.items.size(); i++) {
            if (!draft.equals(BuildingDrafts.id(inventory.getItem(i)))) continue;
            if (i >= hotbar) {
                int empty = inventory.getFreeSlot();
                if (empty < 0 || empty >= hotbar) break;
                inventory.setItem(empty, inventory.removeItemNoUpdate(i));
                inventory.setChanged();
                i = empty;
            }
            inventory.selected = i;
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(i));
            break;
        }
        boolean held = draft.equals(BuildingDrafts.id(player.getMainHandItem()))
                || draft.equals(BuildingDrafts.id(player.getOffhandItem()));
        BuildingPlacementService.message(player, held ? "move_hint" : "move_inventory");
    }

    static boolean cancelFromLedger(ServerPlayer player, BuildingMoveLift move) {
        if (!move.owner().equals(player.getUUID())
                || !restore(player.server, move.before().id(), move.owner(), move.document())) return false;
        BuildingBlueprintItem.consumeMoveDocuments(player, move.before().id());
        BuildingDrafts.get(player.server).synchronize(player);
        return true;
    }

    public static boolean begin(ServerPlayer player, ItemStack document, BuildingRecord record) {
        UUID draft = BuildingDrafts.id(document);
        if (draft == null || record == null || !(document.getItem() instanceof BuildingBlueprintItem item)
                || !record.family().equals(item.family()) || !record.equals(BuildingBlueprintItem.moving(player.serverLevel(), document))
                || record.phase() != BuildingRecord.Phase.READY
                || !record.dimension().equals(player.serverLevel().dimension().location())
                || !BuildingService.canManage(player, record)) return false;
        ServerLevel level = player.serverLevel();
        if (!level.hasChunksAt(record.claim().min(), record.claim().maxInclusive())) return false;
        var bounds = BuildingTransfer.contentBounds(record);
        if (!level.hasChunksAt(bounds.min(), bounds.maxInclusive())) return false;
        var move = new BuildingMoveLift(player.getUUID(), draft, record,
                BuildingMovePreview.capture(player, record), null);
        return BuildingWorldData.get(player.server).beginMoveLift(move) == BuildingWorldData.Result.SUCCESS;
    }

    public static BuildingMoveLift lift(MinecraftServer server, UUID building) {
        return BuildingWorldData.get(server).moveLift(building);
    }

    public static boolean restoreHeld(ServerPlayer player, ItemStack document) {
        var tag = BuildingBlueprintItem.draft(document);
        UUID draft = BuildingDrafts.id(document);
        if (draft == null || !tag.hasUUID("MoveBuilding")) return false;
        BuildingWorldData data = BuildingWorldData.peek(player.server);
        if (data == null || data.moveLift(tag.getUUID("MoveBuilding")) == null) return false;
        var move = data.moveLift(tag.getUUID("MoveBuilding"));
        if (!move.owner().equals(player.getUUID()) || !move.document().equals(draft)) return false;
        if (move.hidden() && !recoverSource(player.server, move, player)) return false;
        return data.finishMoveLift(move.before().id(), move.owner(), draft) != null;
    }

    public static void restoreOwner(ServerPlayer player) {
        for (BuildingMoveLift lift : BuildingWorldData.get(player.server).moveLifts()) {
            if (lift.owner().equals(player.getUUID())) {
                UUID building=lift.before().id();
                if(restore(player.server,building,lift.owner(),lift.document())) {
                    BuildingBlueprintItem.consumeMoveDocuments(player,building);
                }
            }
        }
    }

    public static void recoverAbandoned(MinecraftServer server) {
        BuildingWorldData data = BuildingWorldData.get(server);
        for (BuildingMoveLift lift : data.moveLifts()) {
            ServerPlayer player = server.getPlayerList().getPlayer(lift.owner());
            if (player != null && ownsDocument(player, lift)) {
                if (lift.hidden()) recoverSource(server, lift, null);
                continue;
            }
            restore(server, lift.before().id(), lift.owner(), lift.document());
        }
    }

    static boolean prepareSource(ServerPlayer player, BuildingMoveLift move) {
        load(player.serverLevel(), move.before().claim());
        return !move.hidden() || recoverSource(player.server, move, player);
    }

    // Convert an interrupted physical lift once. A rejected destination must never hide it again.
    private static final java.util.Map<UUID, BlockPos> conflicts = new java.util.WeakHashMap<>();

    private static boolean recoverSource(MinecraftServer server, BuildingMoveLift move, ServerPlayer actor) {
        var record = move.before();
        var level = level(server, record);
        if (level == null) return false;
        load(level, record.claim());
        var conflict = move.snapshot().restoreLift(level);
        if (conflict != null) {
            if (!conflict.equals(conflicts.put(move.document(), conflict))) {
                com.stardew.craft.StardewCraft.LOGGER.warn("Keeping legacy move {} until source cell {} is free", record.id(), conflict);
            }
            if (actor != null) {
                BuildingPlacementService.flashProblems(actor, java.util.List.of(conflict));
                com.stardew.craft.network.GlobalHudMessagePayload.sendTo(actor, net.minecraft.network.chat.Component.translatable(
                        "building.stardewcraft.work_collision", conflict.getX(), conflict.getY(), conflict.getZ()));
            }
            return false;
        }
        conflicts.remove(move.document());
        level.getChunkSource().save(true);
        BuildingWorldData.get(server).markSourceRestored(move);
        if (GreenhouseBuildings.isGreenhouse(record.family())) GreenhouseBuildings.ensurePortal(level, record);
        server.overworld().getDataStorage().save();
        return true;
    }

    private static boolean restore(
            MinecraftServer server, UUID building, UUID owner, UUID document) {
        BuildingWorldData data = BuildingWorldData.get(server);
        BuildingMoveLift lift = data.moveLift(building);
        if (lift == null || !lift.owner().equals(owner) || !lift.document().equals(document)) return false;
        if (lift.hidden() && !recoverSource(server, lift, null)) return false;
        return data.finishMoveLift(building, owner, document) != null;
    }

    private static boolean ownsDocument(ServerPlayer player, BuildingMoveLift lift) {
        var stacks = new java.util.ArrayList<ItemStack>(player.getInventory().items);
        stacks.add(player.getOffhandItem());
        stacks.add(player.containerMenu.getCarried());
        for (ItemStack stack : stacks) {
            var tag = BuildingBlueprintItem.draft(stack);
            if (stack.getItem() instanceof BuildingBlueprintItem
                    && lift.document().equals(BuildingDrafts.id(stack))
                    && tag.hasUUID("MoveBuilding")
                    && lift.before().id().equals(tag.getUUID("MoveBuilding"))) return true;
        }
        return false;
    }

    private static ServerLevel level(MinecraftServer server, BuildingRecord record) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension()));
    }

    private static void load(ServerLevel level, BuildingBounds bounds) {
        for (int x = bounds.min().getX() >> 4; x <= bounds.maxInclusive().getX() >> 4; x++) {
            for (int z = bounds.min().getZ() >> 4; z <= bounds.maxInclusive().getZ() >> 4; z++) {
                level.getChunk(x, z);
            }
        }
    }
}
