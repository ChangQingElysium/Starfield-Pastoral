package com.stardew.craft.farm;

import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.monster.MonsterSourceLoot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;

/** Event 690006. A receipt travels in the same player save as the egg, including across interrupted visits. */
public final class MarlonSlimeVisit {
    public static final String EVENT = "marlon_slime_hutch";
    private static final String RECEIVED = "MarlonSlimeEggReceived";
    private static final String PENDING = "MarlonSlimeEggPending";

    private MarlonSlimeVisit() {}

    public static boolean eligible(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.slimeHutchBuilt() && farm.getOwnerUUID().equals(player.getUUID());
    }

    public static boolean received(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(RECEIVED);
    }

    public static void award(ServerPlayer player) {
        if (!eligible(player) || received(player)) return;
        var egg = MonsterSourceLoot.item("680", 1);
        if (egg.isEmpty()) return;
        var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!player.getInventory().add(egg)) data.putBoolean(PENDING, true);
        data.putBoolean(RECEIVED, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        player.inventoryMenu.broadcastChanges();
    }

    // Opening a container during the dialogue would close the cutscene screen. Also handles reconnect.
    public static void deliverOverflow(ServerPlayer player) {
        var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!data.getBoolean(PENDING) || player.containerMenu != player.inventoryMenu
                || !player.isAlive() || ServerCutsceneTracker.isActive(player.getUUID())) return;
        var egg = MonsterSourceLoot.item("680", 1);
        if (!egg.isEmpty() && (player.getInventory().add(egg) || player.openMenu(new SimpleMenuProvider(
                (id, inventory, viewer) -> new ParcelOverflowMenu(id, inventory, egg), egg.getHoverName())).isPresent()))
            data.remove(PENDING);
    }
}
