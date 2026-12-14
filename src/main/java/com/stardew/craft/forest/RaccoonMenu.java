package com.stardew.craft.forest;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.inventory.FarmBackpack;
import com.stardew.craft.menu.ModMenuTypes;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.time.StardewTimeManager;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class RaccoonMenu extends AbstractContainerMenu {
    private static final Map<UUID, WeakReference<RaccoonMenu>> VISITS = new HashMap<>();
    final RaccoonRequest request;
    final ItemStack[] icons;
    final int kind;
    private final DataSlot submitted = DataSlot.standalone();
    private final ForestRaccoon actor;
    private final int openedDay;
    private final int completed;

    private RaccoonMenu(int id, Inventory inventory, ForestRaccoon actor, long seed, int completed,
                        int season, int mask) {
        super(ModMenuTypes.RACCOON_REQUEST.get(), id);
        this.actor = actor;
        this.completed = completed;
        openedDay = StardewTimeManager.get().getAbsoluteDay();
        request = RaccoonRequest.generate(seed, completed, season);
        kind = completed < 5 ? completed : RaccoonRequest.generator(seed, completed).nextInt(5);
        icons = new ItemStack[]{request.first().display(), request.second().display()};
        addDataSlot(submitted);
        submitted.set(mask);
        for (int i = 0; i < 36; i++) addSlot(new Slot(inventory, i, 32 + 18 * (i % 6), 35 + 18 * (i / 6)));
    }

    public static RaccoonMenu fromNetwork(int id, Inventory inv, net.minecraft.network.FriendlyByteBuf buf) {
        return new RaccoonMenu(id, inv, null, buf.readLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    static Component line(String key) { return Component.translatable("stardewcraft.raccoon." + key); }

    static void open(ServerPlayer player, ForestRaccoon actor) {
        open(player, actor, false);
    }

    private static void open(ServerPlayer player, ForestRaccoon actor, boolean greeted) {
        if (!actor.canServe(player)) return;
        var tag = RaccoonStump.family(player.server, actor.farm);
        if (claim(player, actor.farm, tag)) return;
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        int count = tag.getInt("TimesFed");
        if (count > 0 && today - tag.getInt("LastDeliveryDay") < 7) {
            say(player, count <= 5 ? "interim_" + count : "interim");
            return;
        }
        if (!greeted && (!tag.contains("TalkedDay") || today != tag.getInt("TalkedDay"))) {
            RaccoonDialogue.show(player, count < 5 ? "intro_" + count : "intro", () -> {
                if (clock.getAbsoluteDay() == today) open(player, actor, true);
            });
            return;
        }
        var reference = VISITS.get(actor.farm);
        var active = reference == null ? null : reference.get();
        if (active != null && active.openedDay == today && active.actor.isAlive()) {
            say(player, "busy");
            return;
        }
        int season = tag.contains("RequestSeason") ? tag.getInt("RequestSeason")
                : (clock.getCurrentSeason() + (clock.getCurrentDay() > 21 ? 1 : 0)) % 4;
        long seed = player.server.overworld().getSeed();
        int mask = tag.getInt("Submitted");
        // PORT(1.20.1): Forge opens extra-data menus through NetworkHooks, which returns no id.
        net.minecraftforge.network.NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inv, p) ->
                new RaccoonMenu(id, inv, actor, seed, count, season, mask),
                Component.translatable("entity.stardewcraft.forest_raccoon")), buf -> {
            buf.writeLong(seed);
            buf.writeVarInt(count);
            buf.writeVarInt(season);
            buf.writeVarInt(mask);
        });
        var menuId = player.containerMenu instanceof RaccoonMenu opened
                ? java.util.OptionalInt.of(opened.containerId) : java.util.OptionalInt.empty();
        if (menuId.isEmpty() || !(player.containerMenu instanceof RaccoonMenu menu)) return;
        VISITS.put(actor.farm, new WeakReference<>(menu));
        tag.putInt("RequestSeason", season);
        tag.putInt("TalkedDay", today);
        StardewFarmPersistentData.write(player.server, actor.farm, RaccoonStump.FAMILY, tag);
    }

    static void say(ServerPlayer player, String key) {
        PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(line(key)));
    }

    int mask() { return submitted.get(); }

    @Override public boolean stillValid(Player who) {
        if (!(who instanceof ServerPlayer player)) return true;
        var visit = actor == null ? null : VISITS.get(actor.farm);
        return visit != null && visit.get() == this && actor.canServe(player) && openedDay == StardewTimeManager.get().getAbsoluteDay();
    }

    @Override public boolean clickMenuButton(Player who, int index) {
        if (!(who instanceof ServerPlayer player) || index < 0 || index > 1 || player.containerMenu != this || !stillValid(player)) return false;
        int bit = 1 << index;
        var tag = RaccoonStump.family(player.server, actor.farm);
        if (tag.getInt("TimesFed") != completed || (tag.getInt("Submitted") & bit) != 0) return false;
        var ingredient = index == 0 ? request.first() : request.second();
        var carried = getCarried();
        if (!carried.isEmpty() && !ingredient.matches(carried)) return false;
        // Combine split stacks without consuming anything until the whole ingredient is available.
        int available = carried.getCount();
        for (var slot : slots) if (!FarmBackpack.locked(player, slot.getContainerSlot()) && ingredient.matches(slot.getItem()))
            available += slot.getItem().getCount();
        if (available < ingredient.count()) return false;

        int remaining = ingredient.count();
        int fromHand = Math.min(remaining, carried.getCount());
        if (fromHand > 0) carried.shrink(fromHand);
        remaining -= fromHand;
        for (var slot : slots) {
            if (remaining == 0) break;
            if (!FarmBackpack.locked(player, slot.getContainerSlot()) && ingredient.matches(slot.getItem()))
                remaining -= slot.remove(remaining).getCount();
        }
        player.getInventory().setChanged();
        int mask = tag.getInt("Submitted") | bit;
        if (mask == 3) {
            var reward = RaccoonRewards.forDelivery(player, actor.farm, completed + 1);
            tag.put("Reward_" + player.getUUID(), reward.save(new net.minecraft.nbt.CompoundTag()));
            tag.putInt("TimesFed", completed + 1);
            tag.putInt("LastDeliveryDay", openedDay);
            tag.remove("Submitted");
            tag.remove("TalkedDay");
            tag.remove("RequestSeason");
        } else tag.putInt("Submitted", mask);
        StardewFarmPersistentData.write(player.server, actor.farm, RaccoonStump.FAMILY, tag);
        submitted.set(mask);
        broadcastChanges();
        if (mask == 3 && completed >= 1 && completed <= 5) {
            var farms = FarmInstanceRegistry.get(player.server);
            for (var member : player.server.getPlayerList().getPlayers())
                if (actor.farm.equals(farms.getOwnerForPlayer(member.getUUID()))) member.sendSystemMessage(line("expanded"));
        }
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index >= 0 && index < slots.size() && !FarmBackpack.locked(player, index)) {
            var stack = slots.get(index).getItem();
            if (request.first().matches(stack)) clickMenuButton(player, 0);
            else if (request.second().matches(stack)) clickMenuButton(player, 1);
        }
        return ItemStack.EMPTY;
    }

    @Override public void removed(Player who) {
        super.removed(who);
        if (actor == null) return;
        var ref = VISITS.get(actor.farm);
        if (ref != null && ref.get() == this) VISITS.remove(actor.farm);
        if (mask() == 3 && who instanceof ServerPlayer player) {
            UUID farm = actor.farm;
            player.server.tell(new net.minecraft.server.TickTask(player.server.getTickCount() + 1, () -> {
                if (!player.hasDisconnected() && player.isAlive() && player.containerMenu == player.inventoryMenu)
                    claim(player, farm, RaccoonStump.family(player.server, farm));
            }));
        }
    }

    static boolean claim(ServerPlayer player, UUID farm, CompoundTag tag) {
        String key = "Reward_" + player.getUUID();
        if (!tag.contains(key)) return false;
        RaccoonDialogue.show(player, "receive", () -> {
            if (farm.equals(FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID())))
                deliver(player, farm, key);
        });
        return true;
    }

    private static void deliver(ServerPlayer player, UUID farm, String key) {
        var tag = RaccoonStump.family(player.server, farm);
        var reward = PortItemStacks.parseOptional(player.level().registryAccess(), tag.getCompound(key));
        if (reward.isEmpty()) return;
        tag.remove(key);
        StardewFarmPersistentData.write(player.server, farm, RaccoonStump.FAMILY, tag);
        var backpack = new net.minecraftforge.items.wrapper.RangedWrapper(
                new net.minecraftforge.items.wrapper.PlayerMainInvWrapper(player.getInventory()), 0, FarmBackpack.capacity(player));
        var remainder = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(backpack, reward, false);
        player.inventoryMenu.broadcastChanges();
        if (remainder.isEmpty()) {
            HoldUpItemPayload.sendTo(player, reward);
            ItemPickupHudPacket.sendTo(player, reward, reward.getCount(), false);
        } else {
            player.openMenu(new SimpleMenuProvider((id, inv, who) -> new ParcelOverflowMenu(id, inv, remainder), line("receive")));
        }
    }
}
