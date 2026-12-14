package com.stardew.craft.integration.jei;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.fishing.data.FishingDataManager;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.SecretNoteItem;
import com.stardew.craft.item.SpecificBaitItem;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.catalog.StardewItemCatalog;
import com.stardew.craft.item.catalog.StardewItemDisplayStacks;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.client.gui.WorkbenchScreen;
import com.stardew.craft.client.gui.WoodenChestScreen;
import com.stardew.craft.client.gui.StoneChestScreen;
import com.stardew.craft.client.gui.MiniForgeScreen;
import com.stardew.craft.client.gui.AquariumScreen;
import com.stardew.craft.client.gui.CookingPotScreen;
import com.stardew.craft.client.gui.ElevatorScreen;
import com.stardew.craft.client.gui.FishPondManagerScreen;
import com.stardew.craft.client.gui.ShippingBinScreen;
import com.stardew.craft.client.gui.SiloManagerScreen;
import com.stardew.craft.client.fishing.TreasureChestScreen;
import com.stardew.craft.client.gui.festival.FairGrangeDisplayScreen;
import com.stardew.craft.client.gui.menu.StardewGameMenuScreen;
import com.stardew.craft.client.gui.specialorder.SpecialOrderDropBoxScreen;
import com.stardew.craft.communitycenter.client.BundleRewardScreen;
import com.stardew.craft.communitycenter.client.BundleScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * JEI 插件 - 钓鱼信息展示
 * 这是可选依赖，当JEI不存在时不会加载
 */
@JeiPlugin
public class StardewJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_ID = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "jei_plugin");
    private static volatile IJeiRuntime runtime;

    /** The live JEI runtime, or null before JEI is ready. */
    public static IJeiRuntime runtime() {
        return runtime;
    }
    private static volatile List<com.stardew.craft.integration.jei.archive.ArchivePage> publishedBasePages = List.of();
    private static volatile List<com.stardew.craft.integration.jei.archive.ArchivePage> publishedGiftPages = List.of();

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_ID;
    }

    @Override
    public void registerCategories(@SuppressWarnings("null") IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        JeiPortraitCache.preload(guiHelper, JeiPortraitCache.SHOP_NPC_IDS);
        // The archive is registered first so it is the first tab for both R and U.
        for (var tab : com.stardew.craft.integration.jei.archive.ArchiveTab.values()) {
            registration.addRecipeCategories(new com.stardew.craft.integration.jei.archive.ItemArchiveCategory(tab));
        }

        // Crafting, cooking and machine recipes live in the archive tabs (制作 / 用途 / 机器 / 烹饪).
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        IIngredientManager ingredientManager = registration.getJeiHelpers().getIngredientManager();

        // Screen render and mouse events run inside the Stardew canvas.
        // JEI needs the same slot coordinates as the screen on both paths.
        registration.addGuiScreenHandler(com.stardew.craft.client.gui.ClothingDyeScreen.class, StardewJeiPlugin::fullScreenProperties);
        registerExtraAreas(registration, com.stardew.craft.client.gui.DyePotsScreen.class, com.stardew.craft.client.gui.DyePotsScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, com.stardew.craft.client.gui.TailoringScreen.class, com.stardew.craft.client.gui.TailoringScreen::jeiGuiExtraAreas);
        registerContainer(registration, AquariumScreen.class);
        registerContainer(registration, ElevatorScreen.class);
        registerContainer(registration, FishPondManagerScreen.class);
        registerContainer(registration, SiloManagerScreen.class);
        registerExtraAreas(registration, TreasureChestScreen.class, TreasureChestScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, SpecialOrderDropBoxScreen.class, SpecialOrderDropBoxScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, BundleRewardScreen.class, BundleRewardScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, com.stardew.craft.client.gui.GilRewardScreen.class,
                com.stardew.craft.client.gui.GilRewardScreen::jeiGuiExtraAreas);
        registration.addGuiScreenHandler(com.stardew.craft.forest.RaccoonRequestScreen.class, screen ->
                screen.showsInventory()
                        ? canvasProperties(screen, screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize())
                        : fullScreenProperties(screen));
        registration.addGuiScreenHandler(BundleScreen.class, screen -> {
            if (screen.width <= 1 || screen.height <= 1) return null;
            if (!screen.showsDonationInventory()) return fullScreenProperties(screen);
            return canvasProperties(screen, screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize());
        });

        registerExtraAreas(registration, WoodenChestScreen.class, WoodenChestScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, StoneChestScreen.class, StoneChestScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, MiniForgeScreen.class, MiniForgeScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, CookingPotScreen.class, CookingPotScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, ShippingBinScreen.class, ShippingBinScreen::jeiGuiExtraAreas);
        registerExtraAreas(registration, FairGrangeDisplayScreen.class, FairGrangeDisplayScreen::jeiGuiExtraAreas);

        // The V-menu is a real container now, but only its inventory and crafting tabs
        // should reserve space for JEI. Other tabs use the full screen for non-item UI.
        registration.addGuiScreenHandler(StardewGameMenuScreen.class, screen -> {
            if (!screen.shouldShowJei()) {
                return fullScreenProperties(screen);
            }
            JeiScreenBounds bounds = menuJeiBounds(screen.shouldShowJei(), screen.width, screen.height,
                    screen.jeiGuiLeft(), screen.jeiGuiTop(), screen.jeiGuiWidth(), screen.jeiGuiHeight());
            if (bounds == null) {
                return null;
            }
            return occupiedProperties(screen, bounds.left(), bounds.top(), bounds.width(), bounds.height(),
                    screen.jeiGuiExtraAreas());
        });
        registration.addGuiContainerHandler(StardewGameMenuScreen.class,
                new IGuiContainerHandler<StardewGameMenuScreen>() {
                    @Override
                    public List<Rect2i> getGuiExtraAreas(StardewGameMenuScreen screen) {
                        return screen.jeiGuiExtraAreas();
                    }

                    @Override
                    public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(
                            StardewGameMenuScreen screen, double mouseX, double mouseY) {
                        if (!screen.shouldShowJei()) {
                            return Optional.empty();
                        }
                        StardewGameMenuScreen.ClickableItem target = screen.jeiIngredientAt(mouseX, mouseY);
                        return target == null ? Optional.empty() : clickableIngredient(ingredientManager,
                                target.stack(), target.x(), target.y(), target.width(), target.height());
                    }
                });

        // Workbenches intentionally have no inventory slots, so JEI needs an explicit
        // ordinary-Screen bridge as well as clickable output ingredients.
        registration.addGuiScreenHandler(WorkbenchScreen.class, screen -> {
            if (screen.jeiGuiWidth() <= 0 || screen.jeiGuiHeight() <= 0) {
                return null;
            }
            return canvasProperties(screen, screen.jeiGuiLeft(), screen.jeiGuiTop(),
                    screen.jeiGuiWidth(), screen.jeiGuiHeight());
        });
        registration.addGlobalGuiHandler(new mezz.jei.api.gui.handlers.IGlobalGuiHandler() {
            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(double mouseX, double mouseY) {
                Minecraft minecraft = Minecraft.getInstance();
                if (!(minecraft.screen instanceof WorkbenchScreen screen)) {
                    return Optional.empty();
                }
                WorkbenchScreen.ClickableItem target = screen.jeiIngredientAt(mouseX, mouseY);
                return target == null ? Optional.empty() : clickableIngredient(ingredientManager,
                        target.stack(), target.x(), target.y(), target.width(), target.height());
            }
        });
    }

    private static <T extends AbstractContainerScreen<?>> void registerContainer(
            IGuiHandlerRegistration registration, Class<T> screenClass) {
        registration.addGuiScreenHandler(screenClass, screen -> canvasProperties(screen,
                screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize()));
    }

    private static <T extends AbstractContainerScreen<?>> void registerExtraAreas(
            IGuiHandlerRegistration registration, Class<T> screenClass, Function<T, List<Rect2i>> areas) {
        registration.addGuiScreenHandler(screenClass, screen -> occupiedProperties(screen,
                screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize(), areas.apply(screen)));
        registration.addGuiContainerHandler(screenClass, new IGuiContainerHandler<T>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(T screen) {
                return areas.apply(screen);
            }
        });
    }

    /**
     * Unsupported V-menu tabs deliberately claim the whole screen, leaving JEI no
     * legal overlay area even when a JEI version applies generic container handling.
     */
    static JeiScreenBounds menuJeiBounds(boolean showJei, int screenWidth, int screenHeight,
                                         int menuLeft, int menuTop, int menuWidth, int menuHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return null;
        }
        if (!showJei) {
            return new JeiScreenBounds(0, 0, screenWidth, screenHeight);
        }
        if (menuWidth <= 0 || menuHeight <= 0) {
            return null;
        }
        return new JeiScreenBounds(menuLeft, menuTop, menuWidth, menuHeight);
    }

    record JeiScreenBounds(int left, int top, int width, int height) {
    }

    private static Optional<IClickableIngredient<?>> clickableIngredient(IIngredientManager ingredientManager,
            ItemStack stack, int x, int y, int width, int height) {
        return ingredientManager.createClickableIngredient(stack, new Rect2i(x, y, width, height), true)
                .map(ingredient -> (IClickableIngredient<?>) ingredient);
    }

    private static IGuiProperties canvasProperties(Screen screen, int x, int y, int width, int height) {
        // JEI also queries the incoming screen before Minecraft has initialized its canvas.
        if (screen.width <= 1 || screen.height <= 1 || width <= 0 || height <= 0) return null;
        return new ScreenProperties(screen.getClass(), x, y, width, height, screen.width, screen.height);
    }

    private static IGuiProperties occupiedProperties(Screen screen, int x, int y, int width, int height,
                                                     List<Rect2i> controls) {
        int left = x, right = x + width;
        int top = y, bottom = y + height;
        for (Rect2i control : controls) {
            left = Math.min(left, control.getX());
            right = Math.max(right, control.getX() + control.getWidth());
            top = Math.min(top, control.getY());
            bottom = Math.max(bottom, control.getY() + control.getHeight());
        }
        return canvasProperties(screen, left, top, right - left, bottom - top);
    }

    private static IGuiProperties fullScreenProperties(Screen screen) {
        return canvasProperties(screen, 0, 0, screen.width, screen.height);
    }

    private record ScreenProperties(Class<? extends Screen> screenClass, int guiLeft, int guiTop,
                                    int guiXSize, int guiYSize, int screenWidth, int screenHeight)
            implements IGuiProperties {
    }

    /** Chinese and English names both find our items, villagers and monsters; flavoured goods are found by source. */
    @Override
    public void registerIngredientAliases(mezz.jei.api.registration.IIngredientAliasRegistration registration) {
        com.stardew.craft.integration.jei.archive.ArchiveAliases.register(registration);
    }

    /** Villagers and monsters are archive ingredients of their own (learned from Lookup Anything). */
    @Override
    public void registerIngredients(mezz.jei.api.registration.IModIngredientRegistration registration) {
        registration.register(com.stardew.craft.integration.jei.archive.ArchiveBeings.VILLAGER,
                com.stardew.craft.integration.jei.archive.ArchiveBeings.villagers(),
                new com.stardew.craft.integration.jei.archive.ArchiveBeings.VillagerHelper(),
                new com.stardew.craft.integration.jei.archive.ArchiveBeings.VillagerRenderer());
        registration.register(com.stardew.craft.integration.jei.archive.ArchiveBeings.MONSTER,
                com.stardew.craft.integration.jei.archive.ArchiveBeings.monsterList(),
                new com.stardew.craft.integration.jei.archive.ArchiveBeings.MonsterHelper(),
                new com.stardew.craft.integration.jei.archive.ArchiveBeings.MonsterRenderer());
    }

    @Override
    @SuppressWarnings("null")
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        // JEI uses Ingredient identity to deduplicate its item list and Recipe identity
        // for usage/recipe matching. Keep qualities distinct only in the former so all
        // display variants survive while every quality still shares the same recipes.
        QualitySubtypeInterpreter qualitySubtype = new QualitySubtypeInterpreter();
        for (Item item : StardewItemCatalog.visibleItems()) {
            if (StardewItemDisplayStacks.hasQualityVariants(item)) {
                registration.registerSubtypeInterpreter(item, qualitySubtype);
            } else if (item instanceof net.minecraft.world.item.BlockItem) {
                registration.registerSubtypeInterpreter(item, new BlockStateSubtypeInterpreter());
            }
        }
        registration.registerSubtypeInterpreter(ModItems.JELLY.get(), new PreserveSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.PICKLES.get(), new PreserveSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.ROE.get(), new PreserveSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.AGED_ROE.get(), new PreserveSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.DRIED_FRUIT.get(), new PreserveSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.DRIED_MUSHROOMS.get(), new PreserveSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.WINE.get(), new FlavoredDrinkSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.JUICE.get(), new FlavoredDrinkSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.TARGETED_BAIT.get(), new SpecificBaitSubtypeInterpreter());
        registration.registerSubtypeInterpreter(ModItems.SECRET_NOTE.get(), new SecretNoteSubtypeInterpreter());
        // The unbound base is hidden, so this item is absent from visibleItems().
        registration.registerSubtypeInterpreter(ModItems.JUNIMO_NOTE.get(), new BlockStateSubtypeInterpreter());
    }

    @Override
    @SuppressWarnings("null")
    public void registerExtraIngredients(@SuppressWarnings("null") IExtraIngredientRegistration registration) {
        registration.addExtraItemStacks(StardewItemCatalog.jeiExtraIngredientStacks());
    }

    @SuppressWarnings("null")
    @Override
    public void registerRecipes(@SuppressWarnings("null") IRecipeRegistration registration) {
        var archivePages = com.stardew.craft.integration.jei.archive.ArchivePages.basePages();
        byTab(archivePages).forEach((tab, pages) -> registration.addRecipes(tab.type, pages));
        publishedBasePages = List.copyOf(archivePages);
        var giftPages = com.stardew.craft.integration.jei.archive.ArchivePages.giftPages();
        if (!giftPages.isEmpty()) {
            registration.addRecipes(com.stardew.craft.integration.jei.archive.ArchiveTab.GIFTS.type, giftPages);
        }
        publishedGiftPages = List.copyOf(giftPages);
        StardewCraft.LOGGER.info("Registered {} archive pages and {} gift pages for JEI", archivePages.size(), giftPages.size());

        // Fishing information lives in the archive's 钓鱼 tab, fish pond products in its 鱼塘 tab.
        if (FishingDataManager.get().getAllFishRules().isEmpty()) {
            StardewCraft.LOGGER.warn("No fishing rules loaded when registering JEI recipes!");
        }

        // Shop catalogues live in the archive's 货单 tab.
        // Geode contents live in the archive's 开出 tab.


        // Hide items tagged stardewcraft:hidden
        hideTaggedItems(registration);
        hideUnboundSecretNote(registration);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        refreshSyncedRecipes();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    /** Refreshes the JEI categories backed by registries received in {@code DataRegistrySyncPayload}. */
    public static void refreshSyncedRecipes() {
        IJeiRuntime currentRuntime = runtime;
        if (currentRuntime == null) {
            return;
        }

        IRecipeManager recipeManager = currentRuntime.getRecipeManager();
        var giftPages = com.stardew.craft.integration.jei.archive.ArchivePages.giftPages();
        refreshRecipeTypeBySignature(recipeManager, com.stardew.craft.integration.jei.archive.ArchiveTab.GIFTS.type,
                publishedGiftPages, giftPages, com.stardew.craft.integration.jei.archive.ArchivePage::signature);
        publishedGiftPages = List.copyOf(giftPages);

        // Machine rules, crafting and cooking arrive with server data; rebuild the archive tabs that read them.
        var basePages = com.stardew.craft.integration.jei.archive.ArchivePages.basePages();
        var oldByTab = byTab(publishedBasePages);
        var newByTab = byTab(basePages);
        for (var tab : com.stardew.craft.integration.jei.archive.ArchiveTab.values()) {
            if (tab == com.stardew.craft.integration.jei.archive.ArchiveTab.GIFTS) continue;
            refreshRecipeTypeBySignature(recipeManager, tab.type, oldByTab.getOrDefault(tab, List.of()),
                    newByTab.getOrDefault(tab, List.of()), com.stardew.craft.integration.jei.archive.ArchivePage::signature);
        }
        publishedBasePages = List.copyOf(basePages);

        StardewCraft.LOGGER.info("Refreshed JEI from synced server content: {} archive pages", basePages.size());
    }

    private static Map<com.stardew.craft.integration.jei.archive.ArchiveTab, List<com.stardew.craft.integration.jei.archive.ArchivePage>> byTab(
            List<com.stardew.craft.integration.jei.archive.ArchivePage> pages) {
        Map<com.stardew.craft.integration.jei.archive.ArchiveTab, List<com.stardew.craft.integration.jei.archive.ArchivePage>> out = new LinkedHashMap<>();
        for (var page : pages) out.computeIfAbsent(com.stardew.craft.integration.jei.archive.ArchiveTab.of(page), k -> new ArrayList<>()).add(page);
        return out;
    }

    private static <T> void refreshRecipeTypeBySignature(
            IRecipeManager recipeManager,
            RecipeType<T> recipeType,
            List<T> previous,
            List<T> replacement,
            java.util.function.Function<T, String> signature
    ) {
        List<String> previousSignatures = previous.stream().map(signature).toList();
        List<String> replacementSignatures = replacement.stream().map(signature).toList();
        if (previousSignatures.equals(replacementSignatures)) return;
        if (!previous.isEmpty()) recipeManager.hideRecipes(recipeType, previous);
        if (!replacement.isEmpty()) recipeManager.addRecipes(recipeType, replacement);
    }

    @SuppressWarnings("null")
    @Override
    public void registerRecipeCatalysts(@SuppressWarnings("null") IRecipeCatalystRegistration registration) {
        // Fishing rods → the archive's fishing tab.
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.FISHING_ROD.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.FISH.type);
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.TRAINING_ROD.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.FISH.type);
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.FIBERGLASS_ROD.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.FISH.type);
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.IRIDIUM_ROD.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.FISH.type);
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.ADVANCED_IRIDIUM_ROD.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.FISH.type);

        // Geode crusher → the archive's geode contents tab.
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.GEODE_CRUSHER.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.GEODE.type);

        // Fish pond manager → the archive's fish pond tab.
        registration.addRecipeCatalyst(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.FISH_POND_MANAGER.get()), com.stardew.craft.integration.jei.archive.ArchiveTab.POND.type);

    }

    private static final class PreserveSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            String source = PreservesItem.getSubtypeKey(stack);
            return context == UidContext.Ingredient
                    ? new SourceQualitySubtype(source, QualityHelper.getQuality(stack))
                    : source;
        }

        @Override
        public String getLegacyStringSubtypeInfo(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            String source = PreservesItem.getSubtypeKey(stack);
            return context == UidContext.Ingredient
                    ? source + "|quality=" + QualityHelper.getQuality(stack)
                    : source;
        }
    }

    private static final class QualitySubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            if (context == UidContext.Recipe) {
                return null;
            }
            return new QualitySubtype(
                    QualityHelper.getQuality(stack),
                    StardewItemDisplayStacks.getFlowerColor(stack));
        }

        @Override
        public String getLegacyStringSubtypeInfo(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            if (context == UidContext.Recipe) {
                return "";
            }
            Integer color = StardewItemDisplayStacks.getFlowerColor(stack);
            return "quality=" + QualityHelper.getQuality(stack)
                    + (color == null ? "" : "|flower_color=" + color);
        }
    }

    private static final class SpecificBaitSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            String fishId = SpecificBaitItem.getTargetFishId(stack);
            return fishId == null || fishId.isBlank() ? "target=none" : "target=" + fishId;
        }

        @Override
        public String getLegacyStringSubtypeInfo(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            String fishId = SpecificBaitItem.getTargetFishId(stack);
            return fishId == null || fishId.isBlank() ? "target=none" : "target=" + fishId;
        }
    }

    private static final class FlavoredDrinkSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            String source = FlavoredArtisanDrinkItem.getSubtypeKey(stack);
            return context == UidContext.Ingredient
                    ? new SourceQualitySubtype(source, QualityHelper.getQuality(stack))
                    : source;
        }

        @Override
        public String getLegacyStringSubtypeInfo(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            String source = FlavoredArtisanDrinkItem.getSubtypeKey(stack);
            return context == UidContext.Ingredient
                    ? source + "|quality=" + QualityHelper.getQuality(stack)
                    : source;
        }
    }

    private record QualitySubtype(int quality, Integer flowerColor) {
    }

    private static final class BlockStateSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(ItemStack stack, UidContext context) {
            return context == UidContext.Ingredient
                    ? com.stardew.craft.gingerisland.GingerIslandVariantStacks.subtypeProperties(stack)
                    : null;
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            if (context != UidContext.Ingredient) return "";
            var state = com.stardew.craft.gingerisland.GingerIslandVariantStacks.subtypeProperties(stack);
            return new java.util.TreeMap<>(state.properties()).toString();
        }
    }

    private record SourceQualitySubtype(String source, int quality) {
    }

    private static final class SecretNoteSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            return SecretNoteItem.getVariantKey(stack);
        }

        @Override
        public String getLegacyStringSubtypeInfo(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") UidContext context) {
            return SecretNoteItem.getVariantKey(stack);
        }
    }

    @SuppressWarnings("null")
    private static void hideUnboundSecretNote(IRecipeRegistration registration) {
        registration.getIngredientManager().removeIngredientsAtRuntime(
                VanillaTypes.ITEM_STACK,
                List.of(new ItemStack(ModItems.SECRET_NOTE.get())));
    }

    /**
     * Hide items tagged with stardewcraft:hidden from JEI item list.
     */
    @SuppressWarnings("null")
    private static void hideTaggedItems(IRecipeRegistration registration) {
        List<ItemStack> toHide = new ArrayList<>();
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(ModTags.Items.HIDDEN)) {
            toHide.add(new ItemStack(holder.value()));
        }
        if (!toHide.isEmpty()) {
            var ingredientManager = registration.getIngredientManager();
            ingredientManager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toHide);
            StardewCraft.LOGGER.info("Hidden {} items from JEI (tag stardewcraft:hidden)", toHide.size());
        }
    }
}
