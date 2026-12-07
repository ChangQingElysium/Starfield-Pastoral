package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientJeiCatalog;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/**
 * "开出": what a geode, trove or box gives when opened, with the chance of each. Chances come from our own drop tables
 * ({@code data/stardewcraft/geode/drops}); the synced JEI catalog fills in geodes an addon or datapack adds.
 */
final class GeodePages {
    private static final ResourceLocation MINING = ArchiveKit.gui("common/skill_icon_mining.png");
    private static final String DIR = "/data/" + StardewCraft.MODID + "/geode/drops/";

    /** One possible result; {@code chance} is negative when unknown, {@code gated} when progress or flags change it. */
    record Odds(ItemStack stack, double chance, boolean gated) {}

    /** Everything one geode can give, best first, and whether the geode crusher takes it. */
    record Contents(List<Odds> odds, boolean crusher) {
        List<ItemStack> stacks() {
            return odds.stream().map(Odds::stack).toList();
        }
    }

    private GeodePages() {
    }

    /** Pages for every geode: bundled tables first, then synced ones the tables do not cover. */
    static void addAll(List<ArchivePage> pages) {
        Map<Item, Contents> all = new LinkedHashMap<>();
        for (String name : ArchiveBeings.jsonNames("/data/" + StardewCraft.MODID + "/geode/drops/geode.json")) {
            JsonObject table = ArchiveBeings.json(DIR + name + ".json");
            if (table == null || !table.has("inputs")) continue;
            Contents contents = read(table);
            if (contents.odds().isEmpty()) continue;
            for (JsonElement input : table.getAsJsonArray("inputs")) {
                Item geode = item(input.getAsString());
                if (geode != Items.AIR) all.putIfAbsent(geode, contents);
            }
        }
        Map<Item, Map<Item, ItemStack>> synced = new LinkedHashMap<>();
        Map<Item, Boolean> crusher = new LinkedHashMap<>();
        for (var entry : ClientJeiCatalog.geodes()) {
            Item geode = entry.geode().getItem();
            if (all.containsKey(geode) || entry.output().isEmpty()) continue;
            synced.computeIfAbsent(geode, k -> new LinkedHashMap<>()).putIfAbsent(entry.output().getItem(), entry.output().copy());
            crusher.merge(geode, entry.crusherAllowed(), Boolean::logicalOr);
        }
        synced.forEach((geode, outs) -> all.put(geode, new Contents(
                outs.values().stream().map(s -> new Odds(s, -1, false)).toList(), crusher.getOrDefault(geode, false))));
        all.forEach((geode, contents) ->
                pages.add(new ArchivePage(new ItemStack(geode), ArchivePage.Kind.GEODE, null, contents, 0, 1)));
    }

    static List<ItemStack> outputs(ArchivePage page) {
        return page.data() instanceof Contents c ? c.stacks() : List.of();
    }

    // ---- reading our drop tables (the math lives in GeodeOdds) -------------------------------------------------

    private static Contents read(JsonObject table) {
        GeodeOdds.Table odds = GeodeOdds.read(table);
        List<Odds> out = new ArrayList<>();
        for (GeodeOdds.Result r : odds.results()) {
            Item item = item(r.itemId());
            if (item != Items.AIR) out.add(new Odds(new ItemStack(item, r.count()), r.chance(), r.gated()));
        }
        return new Contents(List.copyOf(out), odds.crusher());
    }

    private static Item item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
    }

    private static Component chance(Odds odds) {
        return odds.chance() < 0 ? Component.empty()
                : Component.literal(BeingPages.percent(odds.chance()) + (odds.gated() ? "*" : ""));
    }

    // ---- drawing -----------------------------------------------------------------------------------------------

    static void draw(ArchiveKit kit, ArchivePage page, int y) {
        if (!(page.data() instanceof Contents contents)) return;
        y = kit.open(X0, y, CW, MINING, 10, 10, tr("geode_contents"), tr("kinds", contents.odds().size()));
        y -= 4;
        boolean anyGated = false;
        // One column for every bar: as wide as the widest chance.
        int cw = 0;
        for (Odds odds : contents.odds()) cw = Math.max(cw, kit.width(chance(odds)));
        for (int i = 0; i < contents.odds().size(); i++) {
            Odds odds = contents.odds().get(i);
            anyGated |= odds.gated();
            Component chance = chance(odds);
            int barW = 30, barX = X1 - 4 - cw - 4 - barW;
            boolean withBar = odds.chance() >= 0 && barX - (X0 + 25) >= 40;
            int tx = X0 + 25, tw = (withBar ? barX - 4 : X1 - 4 - cw - 4) - tx;
            // The slot already shows the count.
            Component name = Component.literal(odds.stack().getHoverName().getString());
            int lines = Math.min(2, Math.max(1, kit.lineCount(name, tw)));
            int h = lines == 1 ? 20 : 22;
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + h - 1, kit.theme.colour("strip"));
            int iy = y + (h - 20) / 2;
            kit.slotItems(List.of(odds.stack()), X0 + 4, iy);
            kit.wrap(name, tx, lines == 1 ? iy + 6 : y + 2, tw, kit.theme.txt(), 2, 10);
            if (withBar) kit.bar(barX, iy + 7, barW, (float) Math.sqrt(odds.chance()), kit.theme.colour("acc"));
            kit.rtext(chance, X1 - 4, iy + 6, kit.theme.hint());
            y += h;
        }
        if (anyGated) y = kit.wrap(tr("geode_gated"), X0 + 4, y + 3, CW - 8, kit.theme.hint(), 2, 10);
        y = kit.close(y + 2);

        // Whether the geode crusher takes it.
        ItemStack crusher = new ItemStack(com.stardew.craft.item.ModItems.GEODE_CRUSHER.get());
        y = kit.open(X0, y, CW, MINING, 10, 10, tr("geode_open"), null);
        kit.slotItems(List.of(crusher), X0 + 4, y);
        kit.wrap(tr(contents.crusher() ? "geode_crusher_yes" : "geode_crusher_no"), X0 + 26, y + 5, X1 - 4 - X0 - 26,
                kit.theme.txt(), 2, 10);
        kit.close(y + 20);
    }
}
