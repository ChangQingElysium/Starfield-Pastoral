package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.nature.ForageBlock;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.client.gui.archive.ArchiveTheme;
import com.stardew.craft.monster.MonsterSourceLoot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/**
 * "地点": one page per place, listing what grows wild there by season (our forage zones) and what its artifact spots
 * give (our artifact spot tables). R on a forageable or a dig find leads to the places that give it.
 */
final class LocationPages {
    private static final ResourceLocation FORAGE = ArchiveKit.gui("common/skill_icon_foraging.png");
    private static final ResourceLocation MINE = ArchiveKit.gui("common/skill_icon_mining.png");
    /** Page order: the valley first, then the island, the "anywhere" table last. */
    private static final List<String> ORDER = List.of("town", "beach", "forest", "mountain", "busstop", "backwoods",
            "railroad", "woods", "desert", "farm", "islandwest", "islandnorth", "islandsouth", "islandsoutheast", "default");
    private static final List<String> FORAGE_FALLBACK = List.of("backwoods", "beach", "bus_stop", "desert", "forest",
            "mountain", "railroad", "secret_woods", "town");

    /** {@code season} is 0–3, or -1 for all year; {@code share} is its part of that season's spawns. */
    record Forage(ItemStack stack, int season, double share) {}

    record Dig(ItemStack stack, double chance, boolean gated) {}

    record Place(String key, int dailyMin, int dailyMax, List<Forage> forage, List<Dig> digs, boolean randomArtifact) {
        List<ItemStack> outputs() {
            List<ItemStack> out = new ArrayList<>();
            Set<Item> seen = new LinkedHashSet<>();
            for (Forage f : forage) if (seen.add(f.stack().getItem())) out.add(f.stack());
            for (Dig d : digs) if (seen.add(d.stack().getItem())) out.add(d.stack());
            return out;
        }

        ItemStack icon() {
            if (!forage.isEmpty()) return forage.get(0).stack();
            return digs.isEmpty() ? ItemStack.EMPTY : digs.get(0).stack();
        }
    }

    private LocationPages() {
    }

    static void addAll(List<ArchivePage> pages) {
        Map<String, int[]> daily = new LinkedHashMap<>();
        Map<String, List<Forage>> forage = new LinkedHashMap<>();
        Map<String, List<Dig>> digs = new LinkedHashMap<>();
        Set<String> randomArtifact = new LinkedHashSet<>();
        try {
            readForage(daily, forage);
        } catch (RuntimeException e) {
            StardewCraft.LOGGER.warn("Archive: forage zones unavailable", e);
        }
        try {
            readDigs(digs, randomArtifact);
        } catch (RuntimeException e) {
            StardewCraft.LOGGER.warn("Archive: artifact spots unavailable", e);
        }
        Set<String> keys = new LinkedHashSet<>(ORDER);
        keys.addAll(forage.keySet());
        keys.addAll(digs.keySet());
        for (String key : keys) {
            List<Forage> f = forage.getOrDefault(key, List.of());
            List<Dig> d = digs.getOrDefault(key, List.of());
            if (f.isEmpty() && d.isEmpty()) continue;
            int[] day = daily.getOrDefault(key, new int[]{0, 0});
            pages.add(new ArchivePage(ItemStack.EMPTY, ArchivePage.Kind.LOCATION, null,
                    new Place(key, day[0], day[1], List.copyOf(f), List.copyOf(d), randomArtifact.contains(key)), 0, 1));
        }
    }

    private static void readForage(Map<String, int[]> daily, Map<String, List<Forage>> out) {
        List<String> files = ArchiveBeings.jsonNames("/data/stardewcraft/forage_zones/town.json");
        if (files.isEmpty()) files = FORAGE_FALLBACK;
        for (String file : files) {
            JsonObject json = ArchiveBeings.json("/data/stardewcraft/forage_zones/" + file + ".json");
            if (json == null || !json.has("entries")) continue;
            String key = key(file);
            daily.put(key, new int[]{integer(json, "min_daily_spawn"), integer(json, "max_daily_spawn")});
            // Spawning picks an entry of the season at random, then keeps it with its chance: share = chance / sum.
            double[] sums = new double[5];
            List<Object[]> raw = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray("entries")) {
                JsonObject entry = element.getAsJsonObject();
                ItemStack stack = forageItem(entry.get("block").getAsString());
                if (stack.isEmpty()) continue;
                double chance = entry.has("chance") ? entry.get("chance").getAsDouble() : 1;
                List<Integer> seasons = new ArrayList<>();
                if (entry.has("seasons")) {
                    for (JsonElement s : entry.getAsJsonArray("seasons")) {
                        int index = List.of(ArchiveTheme.SEASONS).indexOf(s.getAsString().toLowerCase(Locale.ROOT));
                        if (index >= 0) seasons.add(index);
                    }
                }
                if (seasons.isEmpty() || seasons.size() == 4) seasons = List.of(-1);
                for (int season : seasons) {
                    raw.add(new Object[]{stack, season, chance});
                    sums[season + 1] += chance;
                }
            }
            // All-year entries also count in every season's pick.
            List<Forage> list = new ArrayList<>();
            for (Object[] r : raw) {
                int season = (int) r[1];
                double sum = season < 0 ? sums[0] : sums[season + 1] + sums[0];
                list.add(new Forage((ItemStack) r[0], season, sum <= 0 ? 0 : (double) r[2] / sum));
            }
            list.sort(Comparator.comparingInt((Forage f) -> f.season() < 0 ? 4 : f.season())
                    .thenComparing(Comparator.comparingDouble(Forage::share).reversed()));
            if (!list.isEmpty()) out.put(key, list);
        }
    }

    private static void readDigs(Map<String, List<Dig>> out, Set<String> randomArtifact) {
        for (String file : List.of("vanilla", "ginger_island")) {
            JsonObject json = ArchiveBeings.json("/data/stardewcraft/artifact_spots/" + file + ".json");
            if (json == null) continue;
            for (var location : json.entrySet()) {
                if (!location.getValue().isJsonArray()) continue;
                String key = key(location.getKey());
                List<Dig> list = out.computeIfAbsent(key, k -> new ArrayList<>());
                Set<Item> seen = new LinkedHashSet<>();
                for (JsonElement element : location.getValue().getAsJsonArray()) {
                    if (!element.isJsonObject()) continue;
                    JsonObject entry = element.getAsJsonObject();
                    if (!entry.has("ItemId") || entry.get("ItemId").isJsonNull()) continue;
                    String raw = entry.get("ItemId").getAsString();
                    if (raw.startsWith("RANDOM_ARTIFACT")) {
                        randomArtifact.add(key);
                        continue;
                    }
                    ItemStack stack = sourceItem(raw.substring(raw.lastIndexOf(' ') + 1));
                    if (stack.isEmpty() || !seen.add(stack.getItem())) continue;
                    double chance = entry.has("Chance") && !entry.get("Chance").isJsonNull() ? entry.get("Chance").getAsDouble() : 1;
                    boolean gated = entry.has("Condition") && !entry.get("Condition").isJsonNull()
                            && !entry.get("Condition").getAsString().isBlank();
                    list.add(new Dig(stack, chance, gated));
                }
                list.sort(Comparator.comparingDouble(Dig::chance).reversed());
            }
        }
    }

    /** One key for a place across our tables: "bus_stop" / "BusStop" → busstop, "secret_woods" / "Woods" → woods. */
    static String key(String raw) {
        String k = raw.toLowerCase(Locale.ROOT).replace("_", "");
        return k.equals("secretwoods") ? "woods" : k;
    }

    private static ItemStack forageItem(String blockId) {
        try {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(blockId));
            if (block instanceof ForageBlock forage) {
                ItemStack drop = forage.getAutomationDrop();
                if (!drop.isEmpty()) return drop.copyWithCount(1);
            }
            Item item = block.asItem();
            return item == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    private static ItemStack sourceItem(String id) {
        try {
            return MonsterSourceLoot.item(id, 1);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    private static int integer(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsInt() : 0;
    }

    static boolean isPlace(ArchivePage page) {
        return page.data() instanceof Place;
    }

    static List<ItemStack> outputs(ArchivePage page) {
        return page.data() instanceof Place p ? p.outputs() : List.of();
    }

    static Component name(String key) {
        return tr("place." + key);
    }

    static void draw(ArchiveKit kit, ArchivePage page) {
        if (!(page.data() instanceof Place place)) return;
        List<ArchiveKit.Chip> chips = new ArrayList<>();
        chips.add(new ArchiveKit.Chip(tr("tab.location")));
        ItemStack icon = place.icon();
        int y = BeingPages.plaqueHeader(kit, name(place.key()), chips, () -> {
            if (!icon.isEmpty()) kit.item(icon, X0 + 5, 12, 1f);
        });

        if (!place.forage().isEmpty()) {
            Component right = place.dailyMax() <= 0 ? null : place.dailyMin() == place.dailyMax()
                    ? tr("forage_daily", place.dailyMax()) : tr("forage_daily_range", place.dailyMin(), place.dailyMax());
            y = kit.open(X0, y, CW, FORAGE, 10, 10, tr("forage"), right);
            int cw = 0;
            for (Forage f : place.forage()) cw = Math.max(cw, kit.width(pct(f.share())));
            int row = 0, lastSeason = -2;
            for (Forage f : place.forage()) {
                if (f.season() != lastSeason) {
                    lastSeason = f.season();
                    y = groupLabel(kit, y, f.season() < 0 ? tr("forage_all_year") : Component.translatable("stardewcraft.season." + ArchiveTheme.SEASONS[f.season()]),
                            f.season() < 0 ? null : ArchiveKit.gui(ArchiveTheme.SEASONS[f.season()] + ".png"));
                    row = 0;
                }
                y = itemRow(kit, y, row++, f.stack(), null, pct(f.share()), cw);
            }
            y = kit.wrap(tr("forage_note"), X0 + 4, y + 3, CW - 8, kit.theme.hint(), 2, 10);
            y = kit.close(y + 2);
        }

        if (!place.digs().isEmpty() || place.randomArtifact()) {
            y = kit.open(X0, y, CW, MINE, 10, 10, tr("artifact_spot"), tr("kinds", place.digs().size()));
            y -= 4;
            int cw = 0;
            for (Dig d : place.digs()) cw = Math.max(cw, kit.width(pct(d.chance())));
            boolean anyGated = false;
            for (int i = 0; i < place.digs().size(); i++) {
                Dig d = place.digs().get(i);
                anyGated |= d.gated();
                y = itemRow(kit, y, i, d.stack(), d.gated() ? "*" : null, pct(d.chance()), cw);
            }
            if (place.randomArtifact()) y = kit.wrap(tr("dig_random_artifact"), X0 + 4, y + 3, CW - 8, kit.theme.txt(), 2, 10);
            y = kit.wrap(tr("dig_note"), X0 + 4, y + 3, CW - 8, kit.theme.hint(), 3, 10);
            if (anyGated) y = kit.wrap(tr("dig_gated"), X0 + 4, y + 1, CW - 8, kit.theme.hint(), 2, 10);
            if (!"default".equals(place.key())) y = kit.wrap(tr("dig_also_default"), X0 + 4, y + 1, CW - 8, kit.theme.hint(), 2, 10);
            kit.close(y + 2);
        }
    }

    private static int groupLabel(ArchiveKit kit, int y, Component label, ResourceLocation icon) {
        kit.g.fill(X0 + 4, y + 4, X1 - 4, y + 5, kit.theme.colour("strip"));
        int iw = icon == null ? 0 : 14;
        int lw = kit.width(label);
        kit.g.fill(X0 + 4, y, X0 + 4 + iw + lw + 6, y + 10, kit.theme.colour("strip"));
        if (icon != null) kit.icon(icon, X0 + 6, y + 1, 12, 8);
        kit.text(label, X0 + 7 + iw, y + 1, kit.theme.sub());
        return y + 12;
    }

    private static int itemRow(ArchiveKit kit, int y, int row, ItemStack stack, String mark, Component right, int cw) {
        if (row % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + 19, kit.theme.colour("strip"));
        kit.slotItems(List.of(stack), X0 + 4, y);
        int tx = X0 + 26, tw = X1 - 4 - cw - 6 - tx;
        String name = stack.getHoverName().getString() + (mark == null ? "" : " " + mark);
        kit.wrap(Component.literal(name), tx, y + 6, tw, kit.theme.txt(), 1, 10);
        kit.rtext(right, X1 - 4, y + 6, kit.theme.hint());
        return y + 20;
    }

    private static Component pct(double chance) {
        if (chance >= 0.995) return Component.literal("100%");
        if (chance >= 0.1) return Component.literal(Math.round(chance * 100) + "%");
        return Component.literal(String.format(Locale.ROOT, chance >= 0.01 ? "%.1f" : "%.2f", chance * 100)
                .replaceFirst("\\.?0+$", "") + "%");
    }
}
