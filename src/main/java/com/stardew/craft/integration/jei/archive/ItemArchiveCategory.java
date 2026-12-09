package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.client.ClientArchiveCatalog;
import com.stardew.craft.client.ClientJeiCatalog;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.client.gui.archive.ArchiveTheme;
import com.stardew.craft.communitycenter.network.BundleClientData;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.npc.runtime.VanillaGiftTasteResolver;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Item archive pages, a direct port of the approved style frame v5 (docs/jei-overhaul/风格帧-v5-各类档案-本模组.png,
 * scratchpad style/v5.py): same coordinates, card construction, rows and icons. Only the page rim is simplified.
 * Everything shown comes from this mod — item models, block models, our data and our GUI icons.
 */
public final class ItemArchiveCategory implements IRecipeCategory<ArchivePage> {
    /** The overview tab; every tab has its own type, see {@link ArchiveTab}. */
    public static final RecipeType<ArchivePage> RECIPE_TYPE = ArchiveTab.OVERVIEW.type;
    public static final int W = 184, H = 246;
    static final int X0 = 9, X1 = W - 9, CW = X1 - X0;
    /** Shows every gift taste even when the player has not revealed it. Spoiler setting, off by default. */
    /** Show everything (client config); off hides what the player has not reached yet. */
    public static boolean spoilers() {
        try {
            return com.stardew.craft.Config.ARCHIVE_SHOW_SPOILERS.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    static void toggleSpoilers() {
        try {
            com.stardew.craft.Config.ARCHIVE_SHOW_SPOILERS.set(!spoilers());
            com.stardew.craft.Config.CLIENT_SPEC.save();
        } catch (IllegalStateException e) {
            com.stardew.craft.StardewCraft.LOGGER.debug("Archive: client config not loaded", e);
        }
    }

    private static final ResourceLocation COIN = ArchiveKit.gui("common/gold_coin_1_6.png");
    private static final ResourceLocation NOTE = ArchiveKit.gui("junimo_note_icon.png");
    private static final ResourceLocation GIFT = ArchiveKit.gui("common/social_gift_icon.png");
    private static final ResourceLocation TALK = ArchiveKit.gui("common/social_talk_icon.png");
    private static final ResourceLocation HEART = ArchiveKit.gui("common/social_heart_filled.png");
    private static final ResourceLocation HEART0 = ArchiveKit.gui("common/social_heart_empty.png");
    private static final ResourceLocation FARM = ArchiveKit.gui("common/skill_icon_farming.png");
    private static final ResourceLocation HOUSE = ArchiveKit.gui("common/skills_house_icon.png");
    private static final int[] TIER_COLOURS = {0xFFC8283E, 0xFFD8661E, 0xFF8A7458, 0xFF4A6890, 0xFF6A2A7C};
    private static final String[] TIER_KEYS = {"loved", "liked", "neutral", "disliked", "hated"};
    private static final int CROP_SIZE = 20;
    /** Item types that count toward the shipping collection. */
    private static final Set<String> SHIPPABLE = Set.of("crop", "fruit", "forage", "animal_product", "artisan_goods",
            "artisan_animal_quality", "fish", "crabpot", "mineral", "flower", "cooking_ingredient", "resource");

    private final IDrawable icon;
    private final ArchiveTab tab;

    public ItemArchiveCategory(ArchiveTab tab) {
        this.tab = tab;
        this.icon = new IDrawable() {
            @Override public int getWidth() { return 16; }
            @Override public int getHeight() { return 16; }
            @Override public void draw(GuiGraphics g, int x, int y) {
                // Monsters: our green slime model when a world is loaded, else one of their drops.
                if (tab == ArchiveTab.MONSTER && ArchiveBeings.drawMonster(g, "green_slime", x + 8, y + 15, 14)) return;
                if (tab.iconItem != null) g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(tab.iconItem)), x, y);
                else g.blit(tab.icon, x + (16 - tab.iconW) / 2, y + (16 - tab.iconH) / 2, 0, 0, tab.iconW, tab.iconH, tab.iconW, tab.iconH);
            }
        };
    }

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable("jei.stardewcraft.archive." + key, args);
    }

    @Override public RecipeType<ArchivePage> getRecipeType() { return tab.type; }
    @Override public Component getTitle() { return tr("tab." + tab.key()); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return (int) Math.ceil(W * scale()); }
    @Override public int getHeight() { return (int) Math.ceil(designHeight() * scale()); }

    /** Space JEI keeps around a recipe when its window fills the screen: 79 above (tabs, title, page bars, measured) plus the bottom border, GUI units. */
    private static final int JEI_CHROME = 92;
    /** JEI's default cap on the recipe window height ("recipeGuiHeight", GUI units). */
    private static final int JEI_MAX_HEIGHT = 350;
    /** The page may take this share of the screen width; JEI's ingredient list keeps the rest. */
    private static final float MAX_WIDTH_SHARE = 0.6f;

    /**
     * GUI units per design pixel. One, like every other GUI, so the page follows the player's GUI scale and its text
     * is the size of the rest of the game's text. Only a screen too narrow for the page shrinks it; a short screen
     * keeps the size and scrolls.
     */
    static float scale() {
        int width = (int) (net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth() * MAX_WIDTH_SHARE);
        return Math.min(1f, width / (float) W);
    }

    /** Page height in design pixels: the full v5 height when the screen allows, otherwise what fits; content scrolls. */
    static int designHeight() {
        int screen = Math.min(net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight(), JEI_MAX_HEIGHT);
        return Math.max(100, Math.min(H, (int) ((screen - JEI_CHROME) / scale())));
    }

    @Override public boolean needsRecipeBorder() { return false; }
    @Override public ResourceLocation getRegistryName(ArchivePage page) { return page.id(); }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ArchivePage page, IFocusGroup focuses) {
        // The subject is invisible: as an output on tabs that tell how to get it (R), as an input on tabs that tell
        // what it is for (U); pages about the thing itself answer both.
        for (RecipeIngredientRole role : List.of(RecipeIngredientRole.INPUT, RecipeIngredientRole.OUTPUT)) {
            if (role == RecipeIngredientRole.INPUT ? !tab.uses : !tab.sources) continue;
            if (page.data() instanceof ShopPages.Shop shop) {
                // R on a good finds the shops selling it; U on the shopkeeper or a trade good finds the shop.
                if (role == RecipeIngredientRole.OUTPUT) {
                    if (!shop.goods().isEmpty()) builder.addInvisibleIngredients(role).addItemStacks(shop.goods());
                } else {
                    if (!shop.trades().isEmpty()) builder.addInvisibleIngredients(role).addItemStacks(shop.trades());
                    if (ArchiveBeings.villagers().contains(new ArchiveBeings.Villager(shop.owner())))
                        builder.addInvisibleIngredients(role).addIngredient(ArchiveBeings.VILLAGER, new ArchiveBeings.Villager(shop.owner()));
                }
            } else if (page.data() instanceof ArchiveBeings.Villager v) builder.addInvisibleIngredients(role).addIngredient(ArchiveBeings.VILLAGER, v);
            else if (page.data() instanceof ArchiveBeings.Monster m) {
                builder.addInvisibleIngredients(role).addIngredient(ArchiveBeings.MONSTER, m);
                // R on anything a monster drops finds the monster.
                ArchiveBeings.MonsterInfo info = ArchiveBeings.monsters().get(m.id());
                if (role == RecipeIngredientRole.OUTPUT && info != null && !info.drops().isEmpty())
                    builder.addInvisibleIngredients(role).addItemStacks(info.drops().stream().map(ArchiveBeings.Drop::stack).toList());
            }
            else if (page.data() instanceof LocationPages.Place) {
                // R on anything that grows wild or is dug up somewhere finds the place.
                List<ItemStack> outs = LocationPages.outputs(page);
                if (role == RecipeIngredientRole.OUTPUT && !outs.isEmpty()) builder.addInvisibleIngredients(role).addItemStacks(outs);
            }
            else if ((page.kind() == ArchivePage.Kind.GEODE || page.kind() == ArchivePage.Kind.POND) && role == RecipeIngredientRole.OUTPUT) {
                // R on anything a geode or pond gives finds it; U on the geode or fish finds what it gives.
                List<ItemStack> outs = page.kind() == ArchivePage.Kind.GEODE ? GeodePages.outputs(page) : PondPages.outputs(page);
                if (!outs.isEmpty()) builder.addInvisibleIngredients(role).addItemStacks(outs);
            } else builder.addInvisibleIngredients(role).addItemStack(page.subject());
        }
    }

    @Override
    public void createRecipeExtras(mezz.jei.api.gui.widgets.IRecipeExtrasBuilder builder, ArchivePage page, IFocusGroup focuses) {
        ArchiveScrollBody body = new ArchiveScrollBody(this, page, com.stardew.craft.integration.jei.StardewJeiPlugin::runtime);
        builder.addWidget(body);
        builder.addInputHandler(body);
    }

    /** Draws header and body in content coordinates (the scroll body offsets them); returns the content bottom. */
    int drawContent(ArchiveKit kit, ArchivePage page) {
        if (ShopPages.isShop(page)) {
            ShopPages.draw(kit, page);
            return kit.bottom;
        }
        if (LocationPages.isPlace(page)) {
            LocationPages.draw(kit, page);
            return kit.bottom;
        }
        if (BeingPages.isBeing(page)) {
            BeingPages.draw(kit, page);
            return kit.bottom;
        }
        int y = header(kit, page);
        switch (page.kind()) {
            case OVERVIEW -> overview(kit, page, y);
            case GIFTS -> gifts(kit, page, y);
            case GROWING -> growing(kit, page, y);
            default -> FamilyPages.draw(kit, page, y);
        }
        return kit.bottom;
    }

    private static ResourceLocation itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static String typePath(ItemStack stack) {
        String key = StardewItemDataApi.getTypeKey(stack);
        return key.startsWith("stardewcraft.type.") ? key.substring("stardewcraft.type.".length()) : key;
    }

    private static Component seasonShort(int season) {
        return tr("season_short." + ArchiveTheme.SEASONS[season]);
    }

    private static ResourceLocation seasonIcon(int season) {
        return ArchiveKit.gui(ArchiveTheme.SEASONS[season] + ".png");
    }

    private static StardewCropBlock cropOf(ArchivePage page) {
        return page.crop() instanceof StardewCropBlock c ? c : ArchivePages.cropFor(page.subject().getItem());
    }

    private static int seasonMask(StardewCropBlock crop) {
        return crop == null ? -1 : ClientArchiveCatalog.snapshot().seasonMask(BuiltInRegistries.BLOCK.getKey(crop));
    }

    // ---- header (compact: 20 slot with the item at 1x, name once at 1x, chips, shipped seal) -----------------

    private int header(ArchiveKit kit, ArchivePage page) {
        ItemStack stack = page.subject();
        boolean shipped = ClientPlayerDataCache.hasShipped(itemId(stack).toString());
        List<ArchiveKit.Chip> chips = new ArrayList<>();
        String typeKey = StardewItemDataApi.getTypeKey(stack);
        if (!typeKey.isEmpty() && I18n.exists(typeKey)) chips.add(new ArchiveKit.Chip(Component.translatable(typeKey)));
        int mask = seasonMask(cropOf(page));
        for (int s = 0; s < 4 && mask > 0; s++) {
            if ((mask & (1 << s)) != 0) chips.add(new ArchiveKit.Chip(seasonShort(s), seasonIcon(s), 12, 8));
        }
        for (Object[] chip : FamilyPages.chips(page)) {
            chips.add(new ArchiveKit.Chip((Component) chip[0], (ResourceLocation) chip[1], (int) chip[2], (int) chip[3]));
        }
        return BeingPages.plaqueHeader(kit, stack.getHoverName(), chips, () -> kit.item(stack, X0 + 5, 12, 1f), shipped);
    }

    // ---- overview (v5 pumpkin_overview) ------------------------------------------------------------------

    private void overview(ArchiveKit kit, ArchivePage page, int y) {
        ItemStack stack = page.subject();
        String descKey = stack.getDescriptionId() + ".desc";
        if (I18n.exists(descKey)) {
            int top = y;
            y = kit.wrap(Component.translatable(descKey), X0 + 5, y, CW - 6, kit.theme.sub(), 8, 10);
            kit.g.fill(X0 + 1, top - 1, X0 + 2, y - 1, kit.theme.colour("acc"));
            kit.g.fill(X0 + 2, top - 1, X0 + 3, y - 1, kit.theme.colour("accHi"));
            y += 4;
        }
        y = priceCard(kit, stack, y);
        y = neededCard(kit, stack, y);
        sellersCard(kit, stack, y);
    }

    private int priceCard(ArchiveKit kit, ItemStack stack, int y) {
        int[] prices = new int[4];
        for (int q = 0; q < 4; q++) {
            ItemStack copy = stack.copy();
            if (q > 0) QualityHelper.setQuality(copy, q);
            prices[q] = StardewItemDataApi.getSellPrice(copy);
        }
        boolean sellable = prices[0] >= 0;
        boolean byQuality = sellable && (prices[3] != prices[0] || prices[1] != prices[0]);
        y = kit.open(X0, y, CW, COIN, 14, 13, tr("price"), byQuality ? tr("price_by_quality") : null);
        if (!sellable) {
            kit.text(tr("not_sellable"), X0 + 4, y, kit.theme.hint());
            return kit.close(y + 12);
        }
        int n = byQuality ? 4 : 1;
        int widest = 0;
        for (int q = 0; q < n; q++) widest = Math.max(widest, kit.width(Integer.toString(prices[q])));
        // Four wells in a row when the prices fit, otherwise two by two.
        int cols = n == 1 ? 1 : (CW - 8 - 6) / 4 >= widest + 19 ? 4 : 2;
        int pw = (CW - 8 - 2 * (cols - 1)) / cols;
        if (n == 1) pw = Math.min(CW - 8, widest + 22);
        for (int q = 0; q < n; q++) {
            int x = X0 + 4 + (q % cols) * (pw + 2), wy = y + (q / cols) * 16;
            kit.well(x, wy, pw, 14);
            int iw;
            if (q == 0) {
                kit.icon(COIN, x + 2, wy + 1, 14, 13);
                iw = 14;
            } else {
                kit.region(qualityStar(q), x + 2, wy + 1, 12, 12, 0, 0, 16, 16, 48, 48);
                iw = 12;
            }
            kit.text(Component.literal(Integer.toString(prices[q])), x + 3 + iw + 2, wy + 3, kit.theme.gold());
        }
        y += 16 * ((n + cols - 1) / cols) + 3;
        List<Component> buyers = buyers(stack);
        if (!buyers.isEmpty()) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < buyers.size(); i++) {
                if (i > 0) joined.append(" · ");
                joined.append(buyers.get(i));
            }
            y = kit.rows(X0, y, CW, List.<Component[]>of(new Component[]{tr("sell_to"), joined})) - 2;
        }
        return kit.close(y);
    }

    /** Shipping bin, then every shop that buys this item's type (synced shop rules). */
    private static List<Component> buyers(ItemStack stack) {
        List<Component> out = new ArrayList<>();
        out.add(tr("shipping_bin"));
        String type = StardewItemDataApi.getTypeKey(stack);
        String path = typePath(stack);
        List<ClientArchiveCatalog.Buyer> sorted = new ArrayList<>(ClientArchiveCatalog.snapshot().buyers());
        sorted.sort(java.util.Comparator.comparing((ClientArchiveCatalog.Buyer b) -> b.ownerNpcId().isBlank()));
        for (ClientArchiveCatalog.Buyer buyer : sorted) {
            if (buyer.typeKeys().contains(type) || buyer.typeKeys().contains(path)) {
                Component name = shopName(buyer.shopId(), buyer.ownerNpcId());
                if (out.stream().noneMatch(c -> c.getString().equals(name.getString()))) out.add(name);
            }
        }
        return out;
    }

    private record Need(boolean done, Component text, Component note, float fraction) {}

    private int neededCard(ArchiveKit kit, ItemStack stack, int y) {
        List<Need> needs = new ArrayList<>();
        String id = itemId(stack).toString();
        BundleClientData bundles = BundleClientData.INSTANCE;
        for (var bundle : bundles.catalog().bundlesById().values()) {
            for (int slot = 0; slot < bundle.totalSlots(); slot++) {
                var ingredient = bundle.ingredients().get(slot);
                if (!id.equals(ingredient.itemId())) continue;
                boolean done = bundles.isSlotComplete(bundle.bundleId(), slot);
                String area = bundles.catalog().areaDisplayNameKeys().getOrDefault(bundle.areaId(), "");
                needs.add(new Need(done, Component.translatable(bundle.displayNameKey()),
                        done ? tr("done") : Component.translatable(area), -1f));
                break;
            }
        }
        String type = typePath(stack);
        if (StardewItemDataApi.getSellPrice(stack) >= 0 && SHIPPABLE.contains(type)) {
            boolean shipped = ClientPlayerDataCache.hasShipped(id);
            needs.add(new Need(shipped, tr("shipping_collection"), shipped ? tr("done") : tr("not_shipped"), -1f));
        }
        if ("crop".equals(type) && ArchivePages.cropFor(stack.getItem()) != null) {
            int count = Math.min(15, ClientPlayerDataCache.getShippedCount(id));
            needs.add(new Need(count >= 15, tr("polyculture"), count >= 15 ? tr("done") : Component.literal(count + "/15"),
                    count >= 15 ? -1f : count / 15f));
        }
        if (needs.isEmpty()) return y;
        y = kit.open(X0, y, CW, NOTE, 15, 14, tr("needed"), null);
        for (int i = 0; i < needs.size(); i++) {
            Need need = needs.get(i);
            int noteW = kit.width(need.note()) + (need.fraction() >= 0 ? 30 : 0);
            int tw = X1 - 8 - noteW - (X0 + 17);
            int lines = Math.max(1, Math.min(3, kit.lineCount(need.text(), tw)));
            int h = 12 + 10 * (lines - 1);
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 2, X1 - 1, y + h - 3, kit.theme.colour("strip"));
            kit.check(X0 + 4, y - 1, need.done());
            kit.wrap(need.text(), X0 + 17, y, tw, need.done() ? kit.theme.sub() : kit.theme.txt(), lines, 10);
            if (need.fraction() >= 0) {
                kit.bar(X1 - 30, y + 2, 26, need.fraction(), kit.theme.colour("acc"));
                kit.rtext(need.note(), X1 - 33, y, kit.theme.hint());
            } else {
                kit.rtext(need.note(), X1 - 4, y, need.done() ? kit.theme.colour("ok") : kit.theme.hint());
            }
            y += h;
        }
        return kit.close(y);
    }

    /** Shops selling this item for coins: shopkeepers first, then cheapest; one row per shop name. */
    static List<ClientJeiCatalog.ShopEntry> sellers(Item item) {
        List<ClientJeiCatalog.ShopEntry> all = new ArrayList<>();
        for (ClientJeiCatalog.ShopEntry entry : ClientJeiCatalog.shops()) {
            if (entry.item().getItem() == item && entry.price() > 0 && entry.tradeItem().isEmpty()) all.add(entry);
        }
        all.sort(java.util.Comparator.comparing((ClientJeiCatalog.ShopEntry e) -> e.ownerNpcId() == null || e.ownerNpcId().isBlank())
                .thenComparingInt(ClientJeiCatalog.ShopEntry::price));
        Map<String, ClientJeiCatalog.ShopEntry> byName = new LinkedHashMap<>();
        for (var entry : all) byName.putIfAbsent(shopName(entry.shopId(), entry.ownerNpcId()).getString(), entry);
        return new ArrayList<>(byName.values());
    }

    private void sellersCard(ArchiveKit kit, ItemStack stack, int y) {
        Map<String, ClientJeiCatalog.ShopEntry> sellers = new LinkedHashMap<>();
        for (var entry : sellers(stack.getItem())) sellers.put(entry.shopId(), entry);
        if (sellers.isEmpty()) return;
        y = kit.open(X0, y, CW, TALK, 13, 11, tr("sold_by"), null);
        int row = 0;
        for (ClientJeiCatalog.ShopEntry entry : sellers.values()) {
            if (row % 2 == 1) kit.g.fill(X0 + 1, y - 2, X1 - 1, y + 9, kit.theme.colour("strip"));
            int x = X0 + 4;
            String owner = entry.ownerNpcId();
            if (owner != null && !owner.isBlank()) {
                kit.head(owner, x, y - 2);
                x += 14;
            }
            Component price = Component.literal(entry.price() + "g");
            int pw = kit.width(price);
            kit.wrap(shopName(entry.shopId(), owner), x, y, X1 - 8 - pw - x, kit.theme.txt(), 1, 10);
            kit.rtext(price, X1 - 4, y, kit.theme.gold());
            y += 12;
            row++;
        }
        kit.close(y);
    }

    private static ResourceLocation qualityStar(int quality) {
        String name = switch (quality) { case 1 -> "silver"; case 2 -> "gold"; default -> "iridium"; };
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/item/quality/" + name + "_star.png");
    }

    static Component npcName(String npcId) {
        String key = "entity.stardewcraft.npc." + npcId.toLowerCase(Locale.ROOT);
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(npcId);
    }

    /** Owner's name when the shop has one, else the shop's own name. */
    static Component shopName(String shopId, String ownerNpcId) {
        if (ownerNpcId != null && !ownerNpcId.isBlank()
                && I18n.exists("entity.stardewcraft.npc." + ownerNpcId.toLowerCase(Locale.ROOT))) {
            return npcName(ownerNpcId);
        }
        String key = "stardewcraft.jei.shop.name." + shopId;
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(shopId);
    }

    // ---- gifts (v4 gifts() with our icons) ---------------------------------------------------------------

    private void gifts(ArchiveKit kit, ArchivePage page, int y) {
        ClientArchiveCatalog.Snapshot catalog = ClientArchiveCatalog.snapshot();
        ResourceLocation id = itemId(page.subject());
        String token = VanillaGiftTasteResolver.objectToken(page.subject());
        List<List<String>> known = new ArrayList<>();
        int[] hidden = new int[5];
        int knownCount = 0, total = 0;
        for (int t = 0; t < 5; t++) known.add(new ArrayList<>());
        for (String npc : catalog.npcs()) {
            int taste = catalog.taste(id, npc);
            if (taste == ClientArchiveCatalog.NEUTRAL) continue;
            total++;
            boolean revealed = ClientPlayerDataCache.hasRevealedGiftTaste(npc, token);
            if (revealed) knownCount++;
            if (spoilers() || revealed) {
                known.get(taste).add(npc);
            } else {
                hidden[taste]++;
            }
        }
        int[] tiers = {0, 1, 3, 4};
        int tierLabel = 0;
        for (int t : tiers) tierLabel = Math.max(tierLabel, kit.width(tr("tier." + TIER_KEYS[t])));
        int perRow = Math.max(1, (CW - 20 - tierLabel) / 12);
        List<Integer> shown = new ArrayList<>();
        for (int t : tiers) if (!known.get(t).isEmpty() || hidden[t] > 0) shown.add(t);
        y = kit.open(X0, y, CW, GIFT, 14, 12, tr("gifts"), tr("known", knownCount, total),
                knownCount < total || spoilers() ? spoilers() : null);
        if (shown.isEmpty()) {
            kit.text(tr("no_tastes"), X0 + 4, y, kit.theme.hint());
            y += 12;
        }
        for (int i = 0; i < shown.size(); i++) {
            int t = shown.get(i);
            List<String> people = known.get(t);
            if (t <= 1) kit.icon(t == 0 ? HEART : HEART0, X0 + 5, y + 1, 7, 6);
            kit.text(tr("tier." + TIER_KEYS[t]), X0 + 16, y, TIER_COLOURS[t]);
            int hx = X0 + 16 + tierLabel + 4;
            int tierTop = y;
            if (people.size() == 1 && hidden[t] == 0) {
                kit.head(people.get(0), hx, y - 2);
                kit.wrap(npcName(people.get(0)), hx + 14, y, X1 - 4 - hx - 14, kit.theme.txt(), 1, 10);
                y += 16;
            } else {
                int n = people.size() + (hidden[t] > 0 ? 1 : 0);
                for (int k = 0; k < n; k++) {
                    int x = hx + (k % perRow) * 12, yy = y - 2 + (k / perRow) * 12;
                    if (k < people.size()) kit.head(people.get(k), x, yy);
                    else kit.unknownHead(x, yy);
                }
                y += 12 * ((n + perRow - 1) / perRow);
                if (hidden[t] > 0) y = kit.wrap(tr("hidden_more", hidden[t]), hx, y, X1 - 4 - hx, kit.theme.hint(), 3, 10);
                y += 4;
            }
            y = Math.max(y, tierTop + 16);
            if (i < shown.size() - 1) kit.rule(X0 + 4, y - 3, CW - 8);
        }
        y = kit.close(y) + 1;
        List<ArchiveKit.Chip> empty = new ArrayList<>();
        empty.add(new ArchiveKit.Chip(tr("tier.neutral")));
        for (int t : tiers) if (known.get(t).isEmpty() && hidden[t] == 0) empty.add(new ArchiveKit.Chip(tr("tier." + TIER_KEYS[t])));
        int x = X0 + 1 + kit.text(tr("tier.none"), X0 + 1, y + 2, kit.theme.hint()) + 3;
        y = kit.chips(x, y, X1, empty, kit.theme.hint()) + 5;
        if (!spoilers() && knownCount < total) {
            kit.icon(TALK, X0, y, 13, 11);
            kit.wrap(tr("spoiler_note"), X0 + 16, y + 1, CW - 16, kit.theme.hint(), 4, 10);
        }
    }

    // ---- growing (v5 pumpkin_growing) --------------------------------------------------------------------

    private void growing(ArchiveKit kit, ArchivePage page, int y) {
        if (!(page.crop() instanceof StardewCropBlock crop)) return;
        int[] phases = crop.getPhaseDaysForDisplay();
        int total = 0;
        for (int d : phases) total += Math.max(0, d);
        int mask = seasonMask(crop);
        int lastSow = Math.max(1, 28 - total);

        // Season card: four tabs, the 28-day ruler and the last sowing day.
        int first = -1, count = 0;
        for (int s = 0; s < 4; s++) if (mask > 0 && (mask & (1 << s)) != 0) { if (first < 0) first = s; count++; }
        Component right;
        if (mask < 0) right = tr("season_unknown");
        else if (count == 4) right = tr("all_year");
        else if (count == 1) right = tr("only", Component.translatable("stardewcraft.season." + ArchiveTheme.SEASONS[first]));
        else {
            MutableComponent joined = Component.empty();
            for (int s = 0, k = 0; s < 4; s++) if ((mask & (1 << s)) != 0) { if (k++ > 0) joined.append(" · "); joined.append(seasonShort(s)); }
            right = joined;
        }
        y = first >= 0 ? kit.open(X0, y, CW, seasonIcon(first), 12, 8, tr("seasons"), right)
                : kit.open(X0, y, CW, FARM, 10, 10, tr("seasons"), right);
        // Four tabs in a row when the names fit, otherwise two by two.
        int widest = 0;
        for (int s = 0; s < 4; s++) widest = Math.max(widest, kit.width(seasonShort(s)));
        int cols = (CW - 8 - 6) / 4 >= widest + 20 ? 4 : 2;
        int tw = (CW - 8 - 2 * (cols - 1)) / cols;
        for (int s = 0; s < 4; s++) {
            int x = X0 + 4 + (s % cols) * (tw + 2), ty = y + (s / cols) * 16;
            boolean lit = mask > 0 && (mask & (1 << s)) != 0;
            if (lit) kit.plaque(x, ty - 1, tw, 15);
            else kit.well(x, ty, tw, 13);
            if (lit) kit.icon(seasonIcon(s), x + 3, ty + 2, 12, 8);
            else kit.dimIcon(seasonIcon(s), x + 3, ty + 2, 12, 8, 0.4f);
            kit.text(seasonShort(s), x + 18, ty + 2, lit ? kit.theme.txt() : kit.theme.hint());
        }
        y += 16 * (4 / cols) + 2;
        int rx = X0 + 4 + (CW - 8 - 140) / 2;
        int sowable = mask == 15 ? 28 : mask < 0 ? 0 : lastSow;
        for (int d = 0; d < 28; d++) {
            boolean ok = d < sowable;
            int x = rx + d * 5;
            kit.g.fill(x, y, x + 4, y + 7, ok ? kit.theme.colour("ok") : kit.theme.colour("rule"));
            kit.g.fill(x, y, x + 4, y + 1, ok ? 0xFF9CCC5A : kit.theme.colour("strip"));
        }
        kit.text(Component.literal("1"), rx + 1, y + 10, kit.theme.hint());
        kit.rtext(Component.literal("28"), rx + 140, y + 10, kit.theme.hint());
        if (sowable > 0 && sowable < 28) {
            int mx = rx + (sowable - 1) * 5;
            int o = kit.theme.colour("o");
            kit.g.fill(mx - 1, y - 2, mx, y + 9, o);
            kit.g.fill(mx + 3, y - 2, mx + 4, y + 9, o);
            kit.g.fill(mx - 1, y - 2, mx + 4, y - 1, o);
            kit.g.fill(mx - 1, y + 8, mx + 4, y + 9, o);
            Component last = tr("last_sow", sowable);
            int lw = kit.width(last);
            int lx = Math.max(rx + 10, Math.min(rx + 140 - 14 - lw, mx + 1 - lw / 2));
            kit.text(last, lx, y + 10, kit.theme.txt());
        }
        y = kit.close(y + 20);

        // Growth card: our crop block in every phase, 3D with its upper cell, bottoms on one rule.
        int stages = phases.length + 1;
        BlockState[] states = new BlockState[stages];
        float[][] bounds = new float[stages][];
        float hmaxF = 0;
        for (int i = 0; i < stages; i++) {
            states[i] = stageState(crop, i, phases.length);
            bounds[i] = ArchiveKit.blockBounds(states[i]);
            hmaxF = Math.max(hmaxF, (bounds[i][1] - bounds[i][0]) * CROP_SIZE);
        }
        int hmax = Math.max(16, (int) Math.ceil(hmaxF));
        boolean regrow = crop.canRegrowForDisplay();
        y = kit.open(X0, y, CW, FARM, 10, 10, tr("growth"), tr("total_days", total));
        float cell = (CW - 8) / (float) stages;
        // Day labels; when a language's "N days" is wider than a column, the number alone (the title says days).
        boolean shortDays = false;
        for (int i = 0; i < phases.length; i++) if (kit.width(tr("days", phases[i])) > cell - 1) shortDays = true;
        int base = y + hmax;
        for (int i = 0; i < stages; i++) {
            float cx = X0 + 4 + cell * i + cell / 2f;
            kit.g.fill(Math.round(cx - Math.min(10, cell / 2 - 1)), base, Math.round(cx + Math.min(10, cell / 2 - 1)), base + 1, kit.theme.colour("rule"));
            kit.block(states[i], cx, base - bounds[i][1] * CROP_SIZE, CROP_SIZE);
            boolean ready = i == phases.length;
            Component label = ready ? tr("harvest") : shortDays ? Component.literal(Integer.toString(phases[i])) : tr("days", phases[i]);
            if (ready && kit.width(label) > cell - 1) label = Component.literal("✔");
            kit.text(label, Math.round(cx - kit.width(label) / 2f), base + 3, ready ? kit.theme.colour("ok") : kit.theme.sub());
        }
        y = kit.close(base + 14);

        // Seeds & harvest rows.
        List<Component[]> rows = new ArrayList<>();
        int min = crop.getHarvestMinForDisplay(), max = crop.getHarvestMaxForDisplay();
        Component perPlant = min == max ? tr("per_plant", min) : tr("per_plant_range", min, max);
        rows.add(new Component[]{tr("harvest"), (regrow ? tr("harvest_regrow", crop.getRegrowDaysForDisplay()) : tr("harvest_once"))
                .append(" · ").append(perPlant)});
        Item harvest = crop.getCropItemForDisplay();
        if (harvest != null && !com.stardew.craft.api.v1.internal.giant.GiantCropRegistry
                .forProduce(BuiltInRegistries.ITEM.getKey(harvest)).isEmpty()) {
            rows.add(new Component[]{tr("giant"), tr("giant_value", new ItemStack(harvest).getHoverName().getString())});
        }
        Item seed = crop.getSeedItemForDisplay();
        if (seed != null) {
            List<ClientJeiCatalog.ShopEntry> seedSellers = sellers(seed);
            if (!seedSellers.isEmpty()) {
                MutableComponent value = Component.empty();
                for (int k = 0; k < Math.min(3, seedSellers.size()); k++) {
                    var e = seedSellers.get(k);
                    if (k > 0) value.append(" · ");
                    value.append(shopName(e.shopId(), e.ownerNpcId()).getString() + " " + e.price() + "g");
                }
                if (seedSellers.size() > 3) value.append(" ").append(tr("more", seedSellers.size() - 3));
                rows.add(new Component[]{tr("seed"), value});
            }
        }
        y = kit.open(X0, y, CW, HOUSE, 10, 10, tr("seeds_harvest"), null);
        kit.close(kit.rows(X0, y, CW, rows) - 2);
    }

    /** Block state our crop shows in phase i (i == phaseCount means ready), mirroring the server's visual sync. */
    static BlockState stageState(StardewCropBlock crop, int phase, int phaseCount) {
        BlockState state = crop.defaultBlockState();
        if (phase >= phaseCount) {
            return state.setValue(StardewCropBlock.AGE, 3).setValue(StardewCropBlock.GROWTH_STAGE, Math.min(7, phaseCount + 1));
        }
        return state.setValue(StardewCropBlock.AGE, Math.min(phase, 2)).setValue(StardewCropBlock.GROWTH_STAGE, Math.min(7, phase + 1));
    }
}
