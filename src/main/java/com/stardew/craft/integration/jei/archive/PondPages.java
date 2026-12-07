package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.client.ClientJeiCatalog;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.integration.jei.FishPondInfoCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/**
 * "鱼塘": what a fish produces in a pond, grouped by the population each product needs. Uses the server's synced pond
 * table once it arrives, our own pond data before that.
 */
final class PondPages {
    private static final ResourceLocation FISH = ArchiveKit.gui("common/skill_icon_fishing.png");

    record Product(ItemStack output, int population, double chance, int min, int max, boolean bonus) {}

    record Pond(double dailyMin, double dailyMax, List<Product> products) {
        List<ItemStack> stacks() {
            return products.stream().map(Product::output).toList();
        }
    }

    private PondPages() {
    }

    static void addAll(List<ArchivePage> pages) {
        Map<Item, ItemStack> fish = new LinkedHashMap<>();
        Map<Item, double[]> daily = new LinkedHashMap<>();
        Map<Item, List<Product>> products = new LinkedHashMap<>();
        if (ClientJeiCatalog.isSynced()) {
            for (var e : ClientJeiCatalog.fishPonds()) {
                add(fish, daily, products, e.fish(), e.dailyMinChance(), e.dailyMaxChance(),
                        new Product(e.output(), e.requiredPopulation(), e.outputChance(), e.minCount(), e.maxCount(), e.bonusCountPossible()));
            }
        } else {
            for (var e : FishPondInfoCategory.buildAllEntries()) {
                add(fish, daily, products, e.fish(), e.dailyMinChance(), e.dailyMaxChance(),
                        new Product(e.output(), e.requiredPopulation(), e.outputChance(), e.minCount(), e.maxCount(), e.bonusCountPossible()));
            }
        }
        products.forEach((item, list) -> {
            list.sort(Comparator.comparingInt(Product::population).thenComparing(Comparator.comparingDouble(Product::chance).reversed()));
            double[] d = daily.get(item);
            pages.add(new ArchivePage(fish.get(item), ArchivePage.Kind.POND, null, new Pond(d[0], d[1], List.copyOf(list)), 0, 1));
        });
    }

    private static void add(Map<Item, ItemStack> fish, Map<Item, double[]> daily, Map<Item, List<Product>> products,
                            ItemStack fishStack, double min, double max, Product product) {
        if (fishStack.isEmpty() || product.output().isEmpty()) return;
        Item item = fishStack.getItem();
        fish.putIfAbsent(item, fishStack.copyWithCount(1));
        daily.merge(item, new double[]{min, max}, (a, b) -> new double[]{Math.min(a[0], b[0]), Math.max(a[1], b[1])});
        products.computeIfAbsent(item, k -> new ArrayList<>()).add(product);
    }

    static List<ItemStack> outputs(ArchivePage page) {
        return page.data() instanceof Pond p ? p.stacks() : List.of();
    }

    static void draw(ArchiveKit kit, ArchivePage page, int y) {
        if (!(page.data() instanceof Pond pond)) return;
        Component daily = pond.dailyMin() < pond.dailyMax() - 1e-6
                ? tr("pond_daily_range", pct(pond.dailyMin()), pct(pond.dailyMax()))
                : tr("pond_daily", pct(pond.dailyMax()));
        y = kit.open(X0, y, CW, FISH, 10, 10, tr("pond_products"), tr("kinds", pond.products().size()));
        y = kit.wrap(daily, X0 + 4, y, CW - 8, kit.theme.txt(), 2, 10) + 2;

        // One column for every chance.
        int cw = 0;
        for (Product p : pond.products()) cw = Math.max(cw, kit.width(pct(p.chance())));
        int row = 0, lastPopulation = -1;
        for (Product p : pond.products()) {
            if (p.population() != lastPopulation) {
                lastPopulation = p.population();
                kit.g.fill(X0 + 4, y + 4, X1 - 4, y + 5, kit.theme.colour("strip"));
                Component label = p.population() <= 1 ? tr("pond_any") : tr("pond_population", p.population());
                int lw = kit.width(label);
                kit.g.fill(X0 + 4, y, X0 + 4 + lw + 6, y + 10, kit.theme.colour("strip"));
                kit.text(label, X0 + 7, y + 1, kit.theme.sub());
                y += 12;
                row = 0;
            }
            if (row++ % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + 19, kit.theme.colour("strip"));
            kit.slotItems(List.of(p.output()), X0 + 4, y);
            int tx = X0 + 26, tw = X1 - 4 - cw - 6 - tx;
            kit.wrap(Component.literal(p.output().getHoverName().getString()), tx, y + 1, tw, kit.theme.txt(), 1, 10);
            kit.wrap(amount(p), tx, y + 10, tw, kit.theme.hint(), 1, 10);
            kit.rtext(pct(p.chance()), X1 - 4, y + 6, kit.theme.hint());
            y += 20;
        }
        y = kit.wrap(Component.translatable("stardewcraft.jei.fish_pond.cracker_double"), X0 + 4, y + 3, CW - 8,
                kit.theme.hint(), 2, 10);
        kit.close(y + 2);
    }

    private static Component amount(Product p) {
        if (p.bonus()) return Component.translatable("stardewcraft.jei.fish_pond.amount_plus", p.min());
        if (p.min() != p.max()) return Component.translatable("stardewcraft.jei.fish_pond.amount_range", p.min(), p.max());
        return Component.translatable("stardewcraft.jei.fish_pond.amount", p.min());
    }

    private static Component pct(double chance) {
        if (chance >= 0.995) return Component.literal("100%");
        if (chance >= 0.1) return Component.literal(Math.round(chance * 100) + "%");
        return Component.literal(String.format(Locale.ROOT, chance >= 0.01 ? "%.1f" : "%.2f", chance * 100)
                .replaceFirst("\\.?0+$", "") + "%");
    }
}
