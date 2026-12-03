package com.stardew.craft.item.cosmetic;

import com.google.gson.Gson;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/** Original character-creation choices, in sprite order, limited to registered garments. */
public final class StartingClothing {
    public static final String DEFAULT_SHIRT = "(S)1000";
    public static final String DEFAULT_PANTS = "(P)0";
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

    public static void equipOnce(PlayerStardewData data, String shirt, String pants) {
        if (data.hasMailFlag(RECEIVED)) return;
        equipIfEmpty(data, StardewCosmeticSlot.SHIRT, shirt);
        equipIfEmpty(data, StardewCosmeticSlot.PANTS, pants);
        data.addMailFlag(RECEIVED);
    }

    private static void equipIfEmpty(PlayerStardewData data, StardewCosmeticSlot slot, String id) {
        var choices = choices(slot);
        if (!slot.equipped(data).isEmpty() || choices.isEmpty()) return;
        var item = choices.stream().filter(choice -> choice.qualifiedId().equals(id))
                .findFirst().orElse(com.stardew.craft.port.PortJava.getFirst(choices));
        slot.equip(data, new ItemStack(item));
    }
}
