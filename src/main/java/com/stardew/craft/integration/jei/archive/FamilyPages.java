package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientJeiCatalog;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.fishing.data.FishingDataManager;
import com.stardew.craft.fishing.data.SpawnFishRule;
import com.stardew.craft.integration.jei.ArtisanJeiRecipe;
import com.stardew.craft.integration.jei.ArtisanJeiRecipeFactory;
import com.stardew.craft.integration.jei.CookingRecipeCategory;
import com.stardew.craft.integration.jei.FishingInfoCategory;
import com.stardew.craft.integration.jei.JeiIngredientStacks;
import com.stardew.craft.integration.jei.MachineJeiRegistry;
import com.stardew.craft.integration.jei.StardewCraftingCategory;
import com.stardew.craft.item.IStardewItem;
import com.stardew.craft.item.cooking.CookingDishItem;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/** Family pages of the archive (v5 fish / cooking / machine layouts), each a port of its v5 frame. */
final class FamilyPages {
    private static final ResourceLocation FISH = ArchiveKit.gui("common/skill_icon_fishing.png");
    private static final ResourceLocation RAIN = ArchiveKit.gui("rainy.png");
    private static final ResourceLocation STAR = ArchiveKit.gui("common/skills_stardrop_icon_1_6.png");
    private static final ResourceLocation HOUSE = ArchiveKit.gui("common/skills_house_icon.png");
    private static final ResourceLocation HEART = ArchiveKit.gui("common/social_heart_filled.png");
    private static final ResourceLocation SEATS = ArchiveKit.gui("common/catalogue_tab_seats.png");
    private static final ResourceLocation NOTE = ArchiveKit.gui("junimo_note_icon.png");

    private static Map<String, List<SpawnFishRule>> fishRules = Map.of();
    private static Map<Item, CookingRecipeCategory.DisplayRecipe> cooking = Map.of();
    private static Map<Item, StardewCraftingCategory.DisplayRecipe> crafting = Map.of();

    private FamilyPages() {
    }

    /** One v5 processing row: rules with the same output item merged ("任意水果 → 果酒"). */
    record Row(List<ItemStack> inputs, int count, List<ItemStack> outputs, Component inLabel, Component outLabel, String time) {}

    record MachineData(MachineJeiRegistry.Machine machine, List<Row> rows) {}

    static void prepare() {
        Map<String, List<SpawnFishRule>> fish = new HashMap<>();
        try {
            for (SpawnFishRule rule : FishingDataManager.get().getAllFishRules()) {
                if (rule.itemId() != null) fish.computeIfAbsent(rule.itemId(), k -> new ArrayList<>()).add(rule);
            }
        } catch (RuntimeException e) {
            StardewCraft.LOGGER.warn("Archive: fishing rules unavailable", e);
        }
        fishRules = fish;
        Map<Item, CookingRecipeCategory.DisplayRecipe> cook = new HashMap<>();
        for (var recipe : CookingRecipeCategory.buildAllRecipes()) cook.putIfAbsent(recipe.output().getItem(), recipe);
        cooking = cook;
        Map<Item, StardewCraftingCategory.DisplayRecipe> craft = new HashMap<>();
        for (var recipe : StardewCraftingCategory.buildAllRecipes()) craft.putIfAbsent(recipe.output().getItem(), recipe);
        crafting = craft;
    }

    static StardewCraftingCategory.DisplayRecipe craftingOf(Item item) {
        return crafting.get(item);
    }

    static Iterable<CookingRecipeCategory.DisplayRecipe> cookingRecipes() {
        return cooking.values();
    }

    static Iterable<StardewCraftingCategory.DisplayRecipe> craftingRecipes() {
        return crafting.values();
    }

    static void addFamilyPages(ItemStack stack, List<ArchivePage> pages) {
        Item item = stack.getItem();
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        List<SpawnFishRule> rules = fishRules.get(id);
        if (rules != null && !rules.isEmpty()) pages.add(new ArchivePage(stack, ArchivePage.Kind.FISH, null, rules, 0, 1));
        var recipe = cooking.get(item);
        if (recipe != null) pages.add(new ArchivePage(stack, ArchivePage.Kind.COOKING, null, recipe, 0, 1));
        for (MachineJeiRegistry.Machine machine : MachineJeiRegistry.all()) {
            if (!machine.itemId().toString().equals(id)) continue;
            pages.add(new ArchivePage(stack, ArchivePage.Kind.MACHINE, null, new MachineData(machine, rows(ArtisanJeiRecipeFactory.build(machine))), 0, 1));
            break;
        }
    }

    static List<Row> rows(List<ArtisanJeiRecipe> rules) {
        Map<Object, List<ArtisanJeiRecipe>> groups = new java.util.LinkedHashMap<>();
        for (ArtisanJeiRecipe rule : rules) {
            if (rule.inputs().isEmpty() || rule.outputs().isEmpty() || rule.outputs().get(0).stacks().isEmpty()) continue;
            Item out = rule.outputs().get(0).stacks().get(0).getItem();
            groups.computeIfAbsent(java.util.List.of(out, rule.inputs().get(0).count()), k -> new ArrayList<>()).add(rule);
        }
        List<Row> rows = new ArrayList<>();
        for (List<ArtisanJeiRecipe> group : groups.values()) {
            List<ItemStack> inputs = new ArrayList<>(), outputs = new ArrayList<>();
            Set<Item> seen = new java.util.HashSet<>();
            int min = Integer.MAX_VALUE, max = 0, count = group.get(0).inputs().get(0).count();
            for (ArtisanJeiRecipe rule : group) {
                for (ItemStack in : rule.inputs().get(0).stacks()) if (seen.add(in.getItem())) inputs.add(in.copyWithCount(count));
                outputs.addAll(rule.outputs().get(0).stacks());
                if (rule.minutes() > 0) {
                    min = Math.min(min, rule.minutes());
                    max = Math.max(max, rule.minutes());
                }
            }
            String time = max == 0 ? "" : min == max ? duration(min) : duration(min) + "–" + duration(max);
            Item outItem = outputs.get(0).getItem();
            Component outLabel = group.size() > 1 ? Component.literal(new ItemStack(outItem).getHoverName().getString())
                    : Component.literal(outputs.get(0).getHoverName().getString());
            rows.add(new Row(inputs, count, outputs, inputLabel(inputs, count), outLabel, time));
        }
        return rows;
    }

    /** Extra header chips (v5), the same on every page of an item: rainy fish, placeable dish, two-cell block. */
    static List<Object[]> chips(ArchivePage page) {
        List<Object[]> out = new ArrayList<>();
        Item item = page.subject().getItem();
        List<SpawnFishRule> rules = fishRules.get(BuiltInRegistries.ITEM.getKey(item).toString());
        if (rules != null && !rules.isEmpty() && rules.stream().allMatch(r -> "rainy".equalsIgnoreCase(r.weather()))) {
            out.add(new Object[]{tr("rainy"), RAIN, 12, 8});
        }
        if (placedFood(item) != null) out.add(new Object[]{tr("placeable"), null, 0, 0});
        if (item instanceof BlockItem block && ArchiveKit.upperPart(block.getBlock().defaultBlockState()) != null) {
            out.add(new Object[]{tr("two_tall"), null, 0, 0});
        }
        CollectionPages.chips(page, out);
        return out;
    }

    static List<ItemStack> counted(JeiIngredientStacks.Input input) {
        return input.stacks().stream().map(s -> s.copyWithCount(input.count())).toList();
    }

    // ---- drawing -----------------------------------------------------------------------------------------

    static void draw(ArchiveKit kit, ArchivePage page, int y) {
        switch (page.kind()) {
            case FISH -> fish(kit, page, y);
            case COOKING -> cooking(kit, page, y);
            case MACHINE -> machine(kit, page, y);
            default -> CollectionPages.draw(kit, page, y);
        }
    }

    /** One banded label / value row whose value wraps; returns the y after it. */
    private static int valueRow(ArchiveKit kit, int y, int row, Component label, Component value, int lab) {
        int vx = X0 + 4 + lab, vw = X1 - 4 - vx;
        int lines = Math.max(1, kit.lineCount(value, vw));
        int h = 12 + 10 * (lines - 1);
        kit.band(X0, y, CW, row, h);
        kit.text(label, X0 + 4, y, kit.theme.sub());
        kit.wrap(value, vx, y, vw, kit.theme.txt(), lines, 10);
        return y + h;
    }

    // ---- fish (v5 fish) ----------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static void fish(ArchiveKit kit, ArchivePage page, int y) {
        List<SpawnFishRule> rules = (List<SpawnFishRule>) page.data();
        int lab = kit.labelColumn(List.of(tr("where"), tr("season_row"), tr("time"), tr("weather")));
        int vx = X0 + 4 + lab;
        // Locations, with spawn chance when below certain.
        Map<String, Float> places = new TreeMap<>();
        for (SpawnFishRule rule : rules) {
            for (String raw : FishingInfoCategory.ruleLocations(rule)) {
                places.merge(FishingInfoCategory.location(raw).getString(), rule.chance(), Math::max);
            }
        }
        MutableComponent where = Component.empty();
        int k = 0;
        for (var e : places.entrySet()) {
            if (k++ > 0) where.append(" · ");
            where.append(e.getKey());
            if (e.getValue() > 0 && e.getValue() < 1f) where.append(" (" + Math.round(e.getValue() * 100) + "%)");
        }
        if (places.isEmpty()) where.append(Component.translatable("stardewcraft.jei.location.any"));
        Set<String> seasons = new LinkedHashSet<>();
        boolean allSeasons = false;
        for (SpawnFishRule rule : rules) {
            if (rule.seasons() == null || rule.seasons().isEmpty()) allSeasons = true;
            else rule.seasons().forEach(s -> seasons.add(s.toLowerCase(Locale.ROOT)));
        }
        boolean rainy = rules.stream().allMatch(r -> "rainy".equalsIgnoreCase(r.weather()));
        boolean sunny = rules.stream().allMatch(r -> "sunny".equalsIgnoreCase(r.weather()));
        boolean caught = ClientPlayerDataCache.getFishCatchCount(BuiltInRegistries.ITEM.getKey(page.subject().getItem()).toString()) > 0;
        boolean hide = !caught && !ItemArchiveCategory.spoilers();
        y = kit.open(X0, y, CW, FISH, 10, 10, tr("appears"), hide ? null : rainy ? tr("rainy") : sunny ? tr("sunny") : null,
                caught ? null : ItemArchiveCategory.spoilers());
        if (hide) {
            // Lookup Anything style: a fish you have not caught keeps its conditions folded.
            int top = y;
            kit.slot(X0 + 4, top, 18);
            kit.text(Component.literal("?"), X0 + 11, top + 5, kit.theme.hint());
            int ty = kit.wrap(tr("fish_hidden"), X0 + 26, top + 1, X1 - 4 - X0 - 26, kit.theme.hint(), 3, 10);
            y = kit.close(Math.max(ty, top + 18) + 2);
        } else {
        y = valueRow(kit, y, 0, tr("where"), where, lab);
        // Seasons: four icons, missing ones dimmed, then "not in …" (on its own line when it does not fit).
        List<String> missing = new ArrayList<>();
        for (int s = 0; s < 4; s++) {
            String name = com.stardew.craft.client.gui.archive.ArchiveTheme.SEASONS[s];
            if (!allSeasons && !seasons.contains(name)) missing.add(name);
        }
        Component note = null;
        if (!missing.isEmpty() && missing.size() < 4) {
            MutableComponent names = Component.empty();
            for (int i = 0; i < missing.size(); i++) {
                if (i > 0) names.append(", ");
                names.append(Component.translatable("stardewcraft.season." + missing.get(i)));
            }
            note = tr("not_in", names);
        }
        int noteX = vx + 4 * 14 + 2;
        boolean noteBelow = note != null && noteX + kit.width(note) > X1 - 4;
        int noteLines = note == null ? 0 : noteBelow ? kit.lineCount(note, X1 - 4 - vx) : 0;
        kit.band(X0, y, CW, 1, 12 + 10 * noteLines);
        kit.text(tr("season_row"), X0 + 4, y, kit.theme.sub());
        for (int s = 0; s < 4; s++) {
            String name = com.stardew.craft.client.gui.archive.ArchiveTheme.SEASONS[s];
            ResourceLocation icon = ArchiveKit.gui(name + ".png");
            if (missing.contains(name)) kit.dimIcon(icon, vx + s * 14, y, 12, 8, 0.3f);
            else kit.icon(icon, vx + s * 14, y, 12, 8);
        }
        if (note != null && !noteBelow) kit.text(note, noteX, y, kit.theme.hint());
        if (noteBelow) kit.wrap(note, vx, y + 12, X1 - 4 - vx, kit.theme.hint(), noteLines, 10);
        y += 12 + 10 * noteLines;
        y = valueRow(kit, y, 2, tr("time"), fishTime(rules), lab);
        Component weather = rainy ? tr("when_rain") : sunny ? tr("when_sun") : tr("any_weather");
        kit.band(X0, y, CW, 3, 12);
        kit.text(tr("weather"), X0 + 4, y, kit.theme.sub());
        int wx = vx;
        if (rainy) {
            kit.icon(RAIN, wx, y, 12, 8);
            wx += 14;
        }
        kit.wrap(weather, wx, y, X1 - 4 - wx, kit.theme.txt(), 1, 10);
        y = kit.close(y + 12);
        }

        // Fishing card: difficulty bar and motion, size range.
        int difficulty = rules.stream().mapToInt(SpawnFishRule::difficulty).max().orElse(0);
        int minSize = rules.stream().mapToInt(SpawnFishRule::minFishSize).min().orElse(0);
        int maxSize = rules.stream().mapToInt(SpawnFishRule::maxFishSize).max().orElse(0);
        Component motion = Component.translatable(FishingInfoCategory.motionKey(rules.get(0).motionTypeId()));
        int lab2 = kit.labelColumn(List.of(tr("difficulty"), tr("size")));
        int bx = X0 + 4 + lab2, mw = kit.width(motion);
        int bw = X1 - 4 - mw - 6 - bx;
        y = kit.open(X0, y, CW, FISH, 10, 10, tr("fishing"), tr("difficulty_n", difficulty));
        kit.text(tr("difficulty"), X0 + 4, y, kit.theme.sub());
        if (bw >= 30) {
            kit.bar(bx, y + 2, Math.min(70, bw), Math.min(1f, difficulty / 100f), 0xFFC8283E);
            kit.text(motion, bx + Math.min(70, bw) + 4, y, kit.theme.txt());
            y += 12;
        } else {
            kit.bar(bx, y + 2, X1 - 4 - bx, Math.min(1f, difficulty / 100f), 0xFFC8283E);
            y = kit.wrap(motion, bx, y + 10, X1 - 4 - bx, kit.theme.txt(), 2, 10) + 2;
        }
        y = valueRow(kit, y, 1, tr("size"), Component.literal(minSize + " – " + maxSize), lab2);
        y = kit.close(y);

        // Records: catches and fish pond.
        String id = BuiltInRegistries.ITEM.getKey(page.subject().getItem()).toString();
        List<Component[]> records = new ArrayList<>();
        records.add(new Component[]{tr("caught"), tr("caught_n", ClientPlayerDataCache.getFishCatchCount(id))});
        ItemStack product = ItemStack.EMPTY;
        boolean pond = false;
        for (var entry : ClientJeiCatalog.fishPonds()) {
            if (entry.fish().getItem() != page.subject().getItem()) continue;
            pond = true;
            if (product.isEmpty() || entry.requiredPopulation() < 1) product = entry.output();
        }
        records.add(new Component[]{tr("pond"), pond
                ? (product.isEmpty() ? tr("pond_yes") : tr("pond_product", product.getHoverName().getString()))
                : tr("pond_no")});
        y = kit.open(X0, y, CW, STAR, 12, 14, tr("records"), null);
        kit.close(kit.rows(X0, y, CW, records));
    }

    private static Component fishTime(List<SpawnFishRule> rules) {
        if (rules.stream().anyMatch(r -> r.timeRanges() == null || r.timeRanges().isEmpty())) {
            return Component.translatable("stardewcraft.jei.time.all_day");
        }
        Map<String, int[]> ranges = new TreeMap<>();
        for (SpawnFishRule rule : rules) {
            for (int[] r : rule.timeRanges()) if (r != null && r.length >= 2) ranges.putIfAbsent(String.format("%04d%04d", r[0], r[1]), r);
        }
        MutableComponent out = Component.empty();
        int k = 0;
        for (int[] r : ranges.values()) {
            if (k++ > 0) out.append(" / ");
            out.append(FishingInfoCategory.formatTime(r[0]) + " – " + FishingInfoCategory.formatTime(r[1]));
        }
        return out;
    }

    // ---- cooking (v5 cooking) ----------------------------------------------------------------------------

    static Block placedFood(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        ResourceLocation block = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "placed_food_" + id.getPath());
        return BuiltInRegistries.BLOCK.containsKey(block) ? BuiltInRegistries.BLOCK.get(block) : null;
    }

    /** A recipe ingredient the player has not learned yet: a grey "?" in an empty slot. */
    static void hiddenSlot(ArchiveKit kit, int x, int y) {
        kit.slot(x, y, 18);
        kit.text(Component.literal("?"), x + 7, y + 5, kit.theme.hint());
    }

    static boolean known(String recipeId) {
        if (recipeId == null) return false;
        if (ClientPlayerDataCache.hasRecipe(recipeId)) return true;
        int colon = recipeId.indexOf(':');
        return colon >= 0 && ClientPlayerDataCache.hasRecipe(recipeId.substring(colon + 1));
    }

    private static void cooking(ArchiveKit kit, ArchivePage page, int y) {
        var recipe = (CookingRecipeCategory.DisplayRecipe) page.data();
        boolean learned = known(recipe.recipeId().toString());
        boolean hide = !learned && !ItemArchiveCategory.spoilers();
        y = kit.open(X0, y, CW, HOUSE, 10, 10, tr("recipe"), learned ? tr("learned") : tr("not_learned"),
                learned ? null : ItemArchiveCategory.spoilers());
        int x = X0 + 4;
        Component anyNote = null;
        for (JeiIngredientStacks.Input input : recipe.inputs()) {
            if (hide) {
                hiddenSlot(kit, x, y);
                x += 20;
                continue;
            }
            kit.slotItems(counted(input), x, y);
            if (anyNote == null && input.stacks().stream().map(ItemStack::getItem).distinct().count() > 1) {
                anyNote = tr("any_one", input.stacks().stream().filter(st -> StardewItemDataApi.getSellPrice(st) > 0)
                        .min(java.util.Comparator.comparingInt(StardewItemDataApi::getSellPrice)).orElse(input.stacks().get(0))
                        .getHoverName().getString());
            }
            x += 20;
        }
        kit.sprite("arrow", x, y + 5, 8, 7);
        kit.slotItems(List.of(recipe.output()), x + 10, y);
        int tx = x + 34;
        int textBottom = y + 18;
        if (X1 - 4 - tx >= 36) {
            int ty = kit.wrap(tr("stove"), tx, y + 1, X1 - 4 - tx, kit.theme.txt(), 1, 10);
            if (anyNote != null) ty = kit.wrap(anyNote, tx, ty, X1 - 4 - tx, kit.theme.hint(), 2, 10);
            textBottom = Math.max(textBottom, ty);
            y = textBottom + 4;
        } else {
            y += 22;
            y = kit.wrap(tr("stove"), X0 + 4, y, CW - 8, kit.theme.txt(), 1, 10);
            if (anyNote != null) y = kit.wrap(anyNote, X0 + 4, y, CW - 8, kit.theme.hint(), 2, 10);
            y += 2;
        }
        int lab = kit.labelColumn(List.of(tr("learn")));
        int vx = X0 + 4 + lab;
        var teacher = recipe.unlockText().isPresent() ? java.util.Optional.<Object[]>empty()
                : com.stardew.craft.npc.runtime.NpcFriendshipRecipeMailService.teacherOf(recipe.recipeId().getPath());
        kit.text(tr("learn"), X0 + 4, y, kit.theme.sub());
        if (teacher.isPresent()) {
            // v5: head, "罗宾 7" + heart + "来信"
            String npc = (String) teacher.get()[0];
            kit.head(npc, vx, y - 2);
            int lx = vx + 14 + kit.text(Component.empty().append(ItemArchiveCategory.npcName(npc)).append(" " + teacher.get()[1]), vx + 14, y, kit.theme.txt());
            kit.icon(HEART, lx + 1, y + 1, 7, 6);
            kit.wrap(tr("letter"), lx + 10, y, X1 - 4 - lx - 10, kit.theme.txt(), 1, 10);
            y += 12;
        } else {
            y = kit.wrap(recipe.unlockText().orElse(tr("learn_default")), vx, y, X1 - 4 - vx, kit.theme.txt(), 3, 10) + 2;
        }
        y = kit.close(y);

        // Eating: energy and health bars, buff chips and how long they last.
        ItemStack stack = page.subject();
        int energy = recipe.energy(), health = recipe.health();
        if (stack.getItem() instanceof IStardewItem food) {
            energy = food.getEnergy(stack);
            health = food.getHealth(stack);
        }
        List<CookingDishItem.DishBuff> buffs = stack.getItem() instanceof CookingDishItem dish ? dish.getBuffs(stack) : List.of();
        int duration = 0;
        List<ArchiveKit.Chip> chips = new ArrayList<>();
        for (CookingDishItem.DishBuff buff : buffs) {
            duration = Math.max(duration, buff.durationTicks());
            chips.add(new ArchiveKit.Chip(Component.translatable(CookingDishItem.effectTranslationKeyFor(buff.type()))
                    .append(" " + (buff.amount() >= 0 ? "+" : "") + buff.amount())));
        }
        int seconds = duration / 20;
        Component lasts = seconds > 0 ? tr("duration", seconds / 60, seconds % 60) : null;
        y = kit.open(X0, y, CW, HEART, 7, 6, tr("eating"), lasts);
        Component e = Component.literal((energy >= 0 ? "+" : "") + energy), h = Component.literal((health >= 0 ? "+" : "") + health);
        int lab2 = kit.labelColumn(List.of(tr("energy"), tr("health")));
        int bx = X0 + 4 + lab2;
        int valueW = Math.max(kit.width(e), kit.width(h));
        int bw = Math.max(20, Math.min(70, X1 - 4 - valueW - 4 - bx));
        kit.text(tr("energy"), X0 + 4, y, kit.theme.sub());
        kit.bar(bx, y + 2, bw, Math.min(1f, energy / 270f), 0xFFE8B020);
        kit.text(e, bx + bw + 4, y, kit.theme.txt());
        kit.text(tr("health"), X0 + 4, y + 12, kit.theme.sub());
        kit.bar(bx, y + 14, bw, Math.min(1f, health / 120f), 0xFFD8402C);
        kit.text(h, bx + bw + 4, y + 12, kit.theme.txt());
        y += 24;
        if (!chips.isEmpty()) y = kit.chips(X0 + 4, y, X1 - 4, chips, kit.theme.txt()) + 4;
        y = kit.close(y);

        // Placing on a table: our placed-food block in 3D.
        Block placed = placedFood(stack.getItem());
        if (placed != null) {
            y = kit.open(X0, y, CW, SEATS, 16, 16, tr("placing"), tr("on_table"));
            BlockState state = placed.defaultBlockState();
            float[] b = ArchiveKit.blockBounds(state);
            float scale = Math.min(30f, 30f / Math.max(0.01f, b[1] - b[0]));
            kit.block(state, X0 + 30, y + 31 - b[1] * scale, scale);
            int ty = kit.wrap(tr("place_hint"), X0 + 60, y + 6, X1 - 4 - X0 - 60, kit.theme.txt(), 3, 10);
            ty = kit.wrap(tr("place_back"), X0 + 60, ty + 2, X1 - 4 - X0 - 60, kit.theme.hint(), 3, 10);
            kit.close(Math.max(y + 36, ty + 4));
        }
    }

    // ---- machine (v5 machine) ----------------------------------------------------------------------------

    private static void machine(ArchiveKit kit, ArchivePage page, int y) {
        MachineData data = (MachineData) page.data();
        ItemStack stack = page.subject();
        var recipe = crafting.get(stack.getItem());
        Component unlock = recipe == null ? null : recipe.unlockText().orElse(null);
        boolean learned = recipe != null && known(recipe.recipeId().toString());
        boolean hide = recipe != null && !learned && !ItemArchiveCategory.spoilers();
        y = kit.open(X0, y, CW, HOUSE, 10, 10, tr("crafting"), unlock, recipe == null || learned ? null : ItemArchiveCategory.spoilers());
        int top = y;
        int blockW = stack.getItem() instanceof BlockItem ? 52 : 0;
        if (recipe != null) {
            int x = X0 + 4;
            for (JeiIngredientStacks.Input input : recipe.inputs()) {
                if (x + 18 > X1 - 4 - blockW) {
                    x = X0 + 4;
                    y += 20;
                }
                if (hide) hiddenSlot(kit, x, y);
                else kit.slotItems(counted(input), x, y);
                x += 20;
            }
            y = kit.wrap(tr("made_n", ClientPlayerDataCache.getRecipeCraftCount(recipe.recipeId())), X0 + 4, y + 24,
                    X1 - 4 - blockW - X0 - 4, kit.theme.hint(), 2, 10);
        } else {
            y = kit.wrap(tr("not_craftable"), X0 + 4, y + 4, X1 - 4 - blockW - X0 - 4, kit.theme.hint(), 2, 10);
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            BlockState state = blockItem.getBlock().defaultBlockState();
            float[] b = ArchiveKit.blockBounds(state);
            float scale = Math.min(26f, 44f / Math.max(0.01f, b[1] - b[0]));
            kit.block(state, X1 - 6 - scale * 0.75f, top + 46 - b[1] * scale, scale);
            y = Math.max(y, top + 48);
        }
        y = kit.close(y + 2);

        // What it processes, one merged row per product (v5: "任意蔬菜 → 果汁").
        y = kit.open(X0, y, CW, NOTE, 15, 14, tr("processes"), tr("kinds", data.rows().size()));
        if (data.rows().isEmpty()) {
            kit.text(tr("nothing"), X0 + 4, y, kit.theme.hint());
            kit.close(y + 12);
            return;
        }
        int timeW = 0;
        for (Row row : data.rows()) timeW = Math.max(timeW, kit.width(row.time()));
        int labelsW = X1 - 4 - timeW - (timeW > 0 ? 4 : 0) - (X0 + 22) - 10 - 18;
        int inW = labelsW / 2, outW = labelsW - inW;
        int arrowX = X0 + 22 + inW + 1, outX = arrowX + 10;
        y -= 4;
        for (int i = 0; i < data.rows().size(); i++) {
            Row row = data.rows().get(i);
            // One line like v5; names that do not fit take a second line instead of being cut.
            int lines = Math.min(2, Math.max(kit.lineCount(row.inLabel(), inW - 2), kit.lineCount(row.outLabel(), outW - 2)));
            int h = lines == 1 ? 18 : 22;
            int ty = lines == 1 ? y + 4 : y + 1;
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + h - 1, kit.theme.colour("strip"));
            int iy = y + (h - 18) / 2;
            kit.itemCycle(row.inputs(), X0 + 4, iy);
            kit.wrap(row.inLabel(), X0 + 22, ty, inW - 2, kit.theme.sub(), 2, 10);
            kit.sprite("arrow", arrowX, iy + 5, 8, 7);
            kit.itemCycle(row.outputs(), outX, iy);
            kit.wrap(row.outLabel(), outX + 18, ty, outW - 2, kit.theme.txt(), 2, 10);
            kit.rtext(Component.literal(row.time()), X1 - 4, iy + 4, kit.theme.hint());
            y += h;
        }
        kit.close(y + 2);
    }

    static Component inputLabel(List<ItemStack> inputs, int count) {
        if (inputs.isEmpty()) return Component.empty();
        Component name;
        if (inputs.stream().map(ItemStack::getItem).distinct().count() > 1) {
            String type = StardewItemDataApi.getTypeKey(inputs.get(0));
            boolean same = inputs.stream().allMatch(s -> StardewItemDataApi.getTypeKey(s).equals(type));
            name = same && !type.isEmpty() && I18n.exists(type) ? tr("any_type", Component.translatable(type))
                    : tr("any_count", inputs.stream().map(ItemStack::getItem).distinct().count());
        } else {
            name = Component.literal(inputs.get(0).getHoverName().getString());
        }
        return count > 1 ? Component.empty().append(name).append("×" + count) : name;
    }

    static String duration(int minutes) {
        if (minutes <= 0) return "";
        int days = minutes / 1440, hours = (minutes % 1440) / 60, mins = minutes % 60;
        String d = I18n.get("jei.stardewcraft.archive.unit_day"), h = I18n.get("jei.stardewcraft.archive.unit_hour"),
                m = I18n.get("jei.stardewcraft.archive.unit_minute");
        if (days > 0) return days + d + (hours > 0 ? hours + h : "");
        if (hours > 0) return hours + h + (mins > 0 ? mins + m : "");
        return mins + m;
    }
}
