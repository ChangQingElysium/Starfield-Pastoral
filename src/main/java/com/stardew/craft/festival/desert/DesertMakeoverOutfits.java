package com.stardew.craft.festival.desert;

import com.stardew.craft.port.PortItemData;
import com.google.gson.Gson;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.item.tool.PanItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import com.stardew.craft.lostandfound.LostAndFoundService;
import com.stardew.craft.network.payload.EquipmentActionPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

final class DesertMakeoverOutfits {
    record Part(String ItemId, String Color, String Gender) {
        ItemStack create() {
            var item = StardewCosmeticItem.byQualifiedId(ItemId);
            if (item == null) return ItemStack.EMPTY;
            var stack = new ItemStack(item);
            if (Color != null && item.getCosmeticSlot() != StardewCosmeticSlot.HAT) {
                int rgb = 0xFF0000;
                if (!Color.equals("Red")) {
                    var channels = Color.split(" ");
                    rgb = Integer.parseInt(channels[0]) << 16 | Integer.parseInt(channels[1]) << 8
                            | Integer.parseInt(channels[2]);
                }
                PortItemData.set(stack, DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
            }
            return stack;
        }
    }

    record Outfit(String Id, String Gender, List<Part> OutfitParts) {
        Part forSlot(StardewCosmeticSlot slot, String gender) {
            return OutfitParts.stream().filter(part -> part.ItemId.startsWith(slot.prefix())
                    && matchesGender(part.Gender, gender)).findFirst().orElse(null);
        }
    }

    private static final List<Outfit> OUTFITS = load();
    private static final Outfit TOGA = new Outfit("Toga", null, List.of(
            new Part("(H)LaurelWreathCrown", null, null), new Part("(P)3", "247 245 205", null),
            new Part("(S)1199", null, null)));

    private DesertMakeoverOutfits() {}

    private static List<Outfit> load() {
        var resource = DesertMakeoverOutfits.class.getResourceAsStream("/data/stardewcraft/tailoring/makeover_outfits.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(resource), StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(reader, Outfit[].class));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load desert festival outfits", e);
        }
    }

    private static boolean matchesGender(String required, String gender) {
        return required == null || required.equals(gender);
    }

    static Outfit select(long seed, int day, int year, int multiplayerId, int festivalDay,
                         String gender, String hat, String shirt) {
        var random = StardewDeterministicRandom.createFromDoubles(day, seed / 2, year, 0, 0);
        if (random.nextDouble() < .75) {
            random = StardewDeterministicRandom.createFromDoubles(day, seed / 2, year, multiplayerId, 0);
        }
        var candidates = OUTFITS.stream().filter(outfit -> matchesGender(outfit.Gender, gender)
                && outfit.OutfitParts.stream().noneMatch(part -> matchesGender(part.Gender, gender)
                && (part.ItemId.equals(hat) || part.ItemId.equals(shirt)))).toList();
        if (festivalDay == 2 && StardewDeterministicRandom.createFromDoubles(day, seed / 2, 0, 0, 0).nextDouble() < .03) return TOGA;
        return candidates.isEmpty() ? null : candidates.get(random.nextInt(candidates.size()));
    }

    private static String sourceId(ItemStack stack) {
        return stack.getItem() instanceof StardewCosmeticItem garment ? garment.qualifiedId() : "";
    }

    static void dress(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        var time = StardewTimeManager.get();
        var uuid = player.getUUID();
        int multiplayerId = (int) (uuid.getLeastSignificantBits() ^ uuid.getMostSignificantBits());
        String gender = data.isMale() ? "Male" : "Female";
        var outfit = select(player.server.overworld().getSeed(), time.getAbsoluteDay(), time.getCurrentYear(),
                multiplayerId, FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID),
                gender, sourceId(data.getEquippedHatStack()), sourceId(data.getEquippedShirtStack()));
        if (outfit == null) return;
        for (var slot : List.of(StardewCosmeticSlot.SHIRT, StardewCosmeticSlot.PANTS, StardewCosmeticSlot.HAT)) {
            Part part = outfit.forSlot(slot, gender);
            ItemStack next = part == null ? ItemStack.EMPTY : part.create();
            // An unimplemented source part must not take an existing garment away.
            if (part != null && next.isEmpty()) continue;
            ItemStack previous = PanItem.forInventory(slot.equipped(data));
            slot.equip(data, next);
            if (!previous.isEmpty()) {
                player.getInventory().add(previous);
                if (!previous.isEmpty()) LostAndFoundService.queueForPlayer(player.serverLevel(), uuid,
                        List.of(previous), time.getAbsoluteDay());
            }
        }
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) player.containerMenu.broadcastChanges();
        EquipmentActionPayload.syncEquipment(player, data);
    }

}
