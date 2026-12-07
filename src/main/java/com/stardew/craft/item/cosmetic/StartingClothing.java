package com.stardew.craft.item.cosmetic;

import com.stardew.craft.port.PortItemData;
import com.google.gson.Gson;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/** Original character-creation choices, in sprite order, limited to registered garments. */
public final class StartingClothing {
    public static final String DEFAULT_SHIRT = "(S)1000";
    public static final String DEFAULT_PANTS = "(P)0";
    public static final int DEFAULT_STARTER_PANTS_COLOR = 0x2E55B7; // Farmer.pantsColor in character creation.
    private static final String RECEIVED = "startingClothesReceived";
    private record Sources(List<String> shirts, List<String> pants) {}
    private static final Sources SOURCES = load();
    private static final List<StardewCosmeticItem> SHIRTS = available(SOURCES.shirts(), StardewCosmeticSlot.SHIRT);
    private static final List<StardewCosmeticItem> PANTS = available(SOURCES.pants(), StardewCosmeticSlot.PANTS);

    private StartingClothing() {}

    private static Sources load() {
        var stream = StartingClothing.class.getResourceAsStream("/data/stardewcraft/tailoring/starting_clothing.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Sources.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read starting clothes", e);
        }
    }

    private static List<StardewCosmeticItem> available(List<String> ids, StardewCosmeticSlot slot) {
        return ids.stream().map(StardewCosmeticItem::byQualifiedId)
                .filter(item -> item != null && item.getCosmeticSlot() == slot).toList();
    }

    public static List<StardewCosmeticItem> choices(StardewCosmeticSlot slot) {
        return switch (slot) {
            case SHIRT -> SHIRTS;
            case PANTS -> PANTS;
            case HAT -> List.of();
        };
    }

    /**
     * Character creation's pants colour (CharacterCustomization pantsColorPicker) travels with the pants id as
     * "(P)n#RRGGBB", so farm submissions and stored join requests carry it without a new field.
     */
    public static String pantsChoice(String pantsId, int rgb) {
        return pantsId + "#" + String.format("%06X", rgb & 0xFFFFFF);
    }

    private static int pantsColor(String choice) {
        int hash = choice == null ? -1 : choice.indexOf('#');
        if (hash < 0) return DEFAULT_STARTER_PANTS_COLOR;
        try { return Integer.parseInt(choice.substring(hash + 1), 16) & 0xFFFFFF; }
        catch (NumberFormatException e) { return DEFAULT_STARTER_PANTS_COLOR; }
    }

    private static String pantsId(String choice) {
        int hash = choice == null ? -1 : choice.indexOf('#');
        return hash < 0 ? choice : choice.substring(0, hash);
    }

    public static void equipOnce(PlayerStardewData data, String shirt, String pants) {
        if (data.hasMailFlag(RECEIVED)) return;
        equipIfEmpty(data, StardewCosmeticSlot.SHIRT, shirt, DEFAULT_STARTER_PANTS_COLOR);
        equipIfEmpty(data, StardewCosmeticSlot.PANTS, pantsId(pants), pantsColor(pants));
        data.addMailFlag(RECEIVED);
    }

    public static ItemStack createStarterStack(StardewCosmeticItem item) {
        return createStarterStack(item, DEFAULT_STARTER_PANTS_COLOR);
    }

    public static ItemStack createStarterStack(StardewCosmeticItem item, int pantsRgb) {
        var stack = new ItemStack(item);
        if (item.getCosmeticSlot() == StardewCosmeticSlot.PANTS && PortItemData.has(stack, DataComponents.DYED_COLOR)) {
            PortItemData.set(stack, DataComponents.DYED_COLOR, new DyedItemColor(pantsRgb & 0xFFFFFF, true));
        }
        return stack;
    }

    private static void equipIfEmpty(PlayerStardewData data, StardewCosmeticSlot slot, String id, int pantsRgb) {
        var choices = choices(slot);
        if (!slot.equipped(data).isEmpty() || choices.isEmpty()) return;
        var item = choices.stream().filter(choice -> choice.qualifiedId().equals(id))
                .findFirst().orElse(choices.get(0));
        slot.equip(data, createStarterStack(item, pantsRgb));
    }
}
