package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.integration.jei.ArtisanJeiRecipe;
import com.stardew.craft.integration.jei.ArtisanJeiRecipeFactory;
import com.stardew.craft.integration.jei.CookingRecipeCategory;
import com.stardew.craft.integration.jei.JeiIngredientStacks;
import com.stardew.craft.integration.jei.MachineJeiRegistry;
import com.stardew.craft.integration.jei.StardewCraftingCategory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/**
 * The two directions the old recipe tabs used to answer, now inside the archive (Lookup Anything): "制作" says how an
 * item is made (crafting recipe, machines that produce it) and "用途" says what it goes into (dishes, crafted items,
 * machine products). Data comes from the same builders the old tabs used, so addon additions show up here too.
 */
final class UsagePages {
    private static final ResourceLocation HOUSE = ArchiveKit.gui("common/skills_house_icon.png");
    private static final ResourceLocation CRAFT = ArchiveKit.gui("common/game_menu_tab_4.png");
    private static final ResourceLocation NOTE = ArchiveKit.gui("junimo_note_icon.png");

    /** A machine that makes something: its rule row and the machine item. */
    record Made(ItemStack machine, Component machineName, FamilyPages.Row row) {}

    /** A machine product made from something. */
    record MachineUse(ItemStack machine, Component machineName, ItemStack output, String time) {}

    record Uses(List<ItemStack> dishes, List<ItemStack> crafted, List<MachineUse> machines) {
        boolean isEmpty() {
            return dishes.isEmpty() && crafted.isEmpty() && machines.isEmpty();
        }
    }

    private static Map<Item, List<Made>> madeBy = Map.of();
    private static Map<Item, Uses> uses = Map.of();

    private UsagePages() {
    }

    static void prepare() {
        Map<Item, List<Made>> made = new HashMap<>();
        Map<Item, Map<Item, ItemStack>> dishes = new HashMap<>(), crafted = new HashMap<>();
        Map<Item, Map<String, MachineUse>> machines = new HashMap<>();
        for (CookingRecipeCategory.DisplayRecipe recipe : FamilyPages.cookingRecipes()) {
            for (JeiIngredientStacks.Input input : recipe.inputs()) {
                for (ItemStack in : input.stacks()) {
                    dishes.computeIfAbsent(in.getItem(), k -> new LinkedHashMap<>()).putIfAbsent(recipe.output().getItem(), recipe.output());
                }
            }
        }
        for (StardewCraftingCategory.DisplayRecipe recipe : FamilyPages.craftingRecipes()) {
            for (JeiIngredientStacks.Input input : recipe.inputs()) {
                for (ItemStack in : input.stacks()) {
                    crafted.computeIfAbsent(in.getItem(), k -> new LinkedHashMap<>()).putIfAbsent(recipe.output().getItem(), recipe.output());
                }
            }
        }
        for (MachineJeiRegistry.Machine machine : MachineJeiRegistry.all()) {
            ItemStack machineStack = new ItemStack(BuiltInRegistries.ITEM.get(machine.itemId()));
            if (machineStack.isEmpty()) continue;
            Component machineName = Component.literal(machineStack.getHoverName().getString());
            List<ArtisanJeiRecipe> rules;
            try {
                rules = ArtisanJeiRecipeFactory.build(machine);
            } catch (RuntimeException e) {
                StardewCraft.LOGGER.debug("Archive: machine rules unavailable for {}", machine.id(), e);
                continue;
            }
            for (FamilyPages.Row row : FamilyPages.rows(rules)) {
                java.util.Set<Item> outs = new java.util.LinkedHashSet<>();
                for (ItemStack out : row.outputs()) outs.add(out.getItem());
                for (Item out : outs) made.computeIfAbsent(out, k -> new ArrayList<>()).add(new Made(machineStack, machineName, row));
            }
            for (ArtisanJeiRecipe rule : rules) {
                if (rule.outputs().isEmpty() || rule.outputs().get(0).stacks().isEmpty()) continue;
                ItemStack output = rule.outputs().get(0).stacks().get(0);
                for (ArtisanJeiRecipe.Input input : rule.inputs()) {
                    for (ItemStack in : input.stacks()) {
                        String key = machine.id() + "|" + BuiltInRegistries.ITEM.getKey(output.getItem());
                        machines.computeIfAbsent(in.getItem(), k -> new LinkedHashMap<>())
                                .putIfAbsent(key, new MachineUse(machineStack, machineName, output, FamilyPages.duration(rule.minutes())));
                    }
                }
            }
        }
        Map<Item, Uses> all = new HashMap<>();
        java.util.Set<Item> keys = new java.util.HashSet<>(dishes.keySet());
        keys.addAll(crafted.keySet());
        keys.addAll(machines.keySet());
        for (Item item : keys) {
            all.put(item, new Uses(
                    List.copyOf(dishes.getOrDefault(item, Map.of()).values()),
                    List.copyOf(crafted.getOrDefault(item, Map.of()).values()),
                    List.copyOf(machines.getOrDefault(item, Map.of()).values())));
        }
        madeBy = made;
        uses = all;
    }

    /** Machines already show their own crafting card, dishes their cooking page. */
    static void addPages(ItemStack stack, List<ArchivePage> pages) {
        Item item = stack.getItem();
        boolean machine = MachineJeiRegistry.all().stream().anyMatch(m -> m.itemId().equals(BuiltInRegistries.ITEM.getKey(item)));
        boolean crafting = !machine && FamilyPages.craftingOf(item) != null;
        if (crafting || madeBy.containsKey(item)) pages.add(new ArchivePage(stack, ArchivePage.Kind.MAKING, null));
        Uses use = uses.get(item);
        if (use != null && !use.isEmpty()) pages.add(new ArchivePage(stack, ArchivePage.Kind.USES, null));
    }

    static void draw(ArchiveKit kit, ArchivePage page, int y) {
        switch (page.kind()) {
            case MAKING -> making(kit, page, y);
            case USES -> uses(kit, page, y);
            case GEODE -> GeodePages.draw(kit, page, y);
            case POND -> PondPages.draw(kit, page, y);
            default -> { }
        }
    }

    // ---- making: crafting recipe and the machines that produce it -----------------------------------------

    private static void making(ArchiveKit kit, ArchivePage page, int y) {
        Item item = page.subject().getItem();
        boolean machine = MachineJeiRegistry.all().stream().anyMatch(m -> m.itemId().equals(BuiltInRegistries.ITEM.getKey(item)));
        StardewCraftingCategory.DisplayRecipe recipe = machine ? null : FamilyPages.craftingOf(item);
        if (recipe != null) {
            boolean learned = FamilyPages.known(recipe.recipeId());
            boolean hide = !learned && !ItemArchiveCategory.spoilers();
            y = kit.open(X0, y, CW, CRAFT, 16, 16, tr("crafting"), learned ? tr("learned") : tr("not_learned"),
                    learned ? null : ItemArchiveCategory.spoilers());
            int x = X0 + 4;
            for (JeiIngredientStacks.Input input : recipe.inputs()) {
                if (x + 18 > X1 - 4) {
                    x = X0 + 4;
                    y += 20;
                }
                if (hide) FamilyPages.hiddenSlot(kit, x, y);
                else kit.slotItems(FamilyPages.counted(input), x, y);
                x += 20;
            }
            y += 22;
            y = kit.wrap(recipe.unlockText().orElse(tr("learn_default")), X0 + 4, y, CW - 8, kit.theme.txt(), 3, 10);
            y = kit.wrap(tr("made_n", ClientPlayerDataCache.getRecipeCraftCount(recipe.recipeId())), X0 + 4, y, CW - 8,
                    kit.theme.hint(), 1, 10);
            y = kit.close(y + 2);
        }
        List<Made> made = madeBy.getOrDefault(item, List.of());
        if (made.isEmpty()) return;
        y = kit.open(X0, y, CW, NOTE, 15, 14, tr("made_in"), tr("kinds", made.size()));
        y -= 4;
        for (int i = 0; i < made.size(); i++) {
            Made m = made.get(i);
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + 21, kit.theme.colour("strip"));
            kit.slotItems(List.of(m.machine()), X0 + 4, y + 2);
            kit.sprite("arrow", X0 + 24, y + 7, 8, 7);
            kit.itemCycle(m.row().inputs(), X0 + 34, y + 2);
            int tx = X0 + 54;
            int timeW = m.row().time().isEmpty() ? 0 : kit.width(m.row().time()) + 4;
            kit.wrap(m.row().inLabel(), tx, y + 2, X1 - 4 - tx - timeW, kit.theme.txt(), 1, 10);
            kit.wrap(m.machineName(), tx, y + 11, X1 - 4 - tx - timeW, kit.theme.hint(), 1, 10);
            if (timeW > 0) kit.rtext(Component.literal(m.row().time()), X1 - 4, y + 7, kit.theme.hint());
            y += 22;
        }
        kit.close(y + 2);
    }

    // ---- uses: what it goes into --------------------------------------------------------------------------

    private static void uses(ArchiveKit kit, ArchivePage page, int y) {
        // Read now, not from the page: machine rules can arrive after the page was registered.
        Uses use = uses.getOrDefault(page.subject().getItem(), new Uses(List.of(), List.of(), List.of()));
        if (!use.dishes().isEmpty()) y = grid(kit, y, HOUSE, 10, 10, tr("used_cooking"), use.dishes());
        if (!use.crafted().isEmpty()) y = grid(kit, y, CRAFT, 16, 16, tr("used_crafting"), use.crafted());
        if (use.machines().isEmpty()) return;
        y = kit.open(X0, y, CW, NOTE, 15, 14, tr("used_machines"), tr("kinds", use.machines().size()));
        y -= 4;
        for (int i = 0; i < use.machines().size(); i++) {
            MachineUse m = use.machines().get(i);
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + 21, kit.theme.colour("strip"));
            kit.slotItems(List.of(m.machine()), X0 + 4, y + 2);
            kit.sprite("arrow", X0 + 24, y + 7, 8, 7);
            kit.slotItems(List.of(m.output()), X0 + 34, y + 2);
            int tx = X0 + 54;
            int timeW = m.time().isEmpty() ? 0 : kit.width(m.time()) + 4;
            kit.wrap(Component.literal(m.output().getHoverName().getString()), tx, y + 2, X1 - 4 - tx - timeW, kit.theme.txt(), 1, 10);
            kit.wrap(m.machineName(), tx, y + 11, X1 - 4 - tx - timeW, kit.theme.hint(), 1, 10);
            if (timeW > 0) kit.rtext(Component.literal(m.time()), X1 - 4, y + 7, kit.theme.hint());
            y += 22;
        }
        kit.close(y + 2);
    }

    /** A card of result slots, wrapping; each slot opens that item's archive when clicked. */
    private static int grid(ArchiveKit kit, int y, ResourceLocation icon, int iw, int ih, Component title, List<ItemStack> items) {
        y = kit.open(X0, y, CW, icon, iw, ih, title, tr("kinds", items.size()));
        int perRow = Math.max(1, (CW - 8 + 2) / 20);
        int x0 = X0 + 4 + (CW - 8 - (perRow * 20 - 2)) / 2;
        for (int i = 0; i < items.size(); i++) {
            kit.slotItems(List.of(items.get(i)), x0 + (i % perRow) * 20, y + (i / perRow) * 20);
        }
        return kit.close(y + ((items.size() + perRow - 1) / perRow) * 20);
    }
}
