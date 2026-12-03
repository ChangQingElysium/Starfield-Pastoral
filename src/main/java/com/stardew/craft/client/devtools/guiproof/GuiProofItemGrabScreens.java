package com.stardew.craft.client.devtools.guiproof;

import com.stardew.craft.block.utility.ChestVariant;
import com.stardew.craft.client.gui.AnimalBirthNamingScreen;
import com.stardew.craft.client.gui.FarmPermissionClientCache;
import com.stardew.craft.client.gui.FarmRenameScreen;
import com.stardew.craft.client.gui.GilRewardScreen;
import com.stardew.craft.client.gui.MoneyContractTransferScreen;
import com.stardew.craft.client.gui.ReadingTextSettingsScreen;
import com.stardew.craft.client.gui.ShippingBinScreen;
import com.stardew.craft.client.gui.StardewSettingsScreen;
import com.stardew.craft.client.gui.StoneChestScreen;
import com.stardew.craft.client.gui.TotemNamingScreen;
import com.stardew.craft.client.gui.WoodenChestScreen;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsDropDown;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsList;
import com.stardew.craft.client.gui.festival.FairGrangeDisplayScreen;
import com.stardew.craft.client.gui.festival.FairStarTokenNumberSelectionScreen;
import com.stardew.craft.client.gui.festival.WinterStarGiftSelectionScreen;
import com.stardew.craft.client.gui.festival.WinterStarOverflowGiftScreen;
import com.stardew.craft.client.gui.menu.StardewGameMenuScreen;
import com.stardew.craft.client.gui.specialorder.SpecialOrderDropBoxScreen;
import com.stardew.craft.client.fishing.TreasureChestScreen;
import com.stardew.craft.communitycenter.client.BundleRewardScreen;
import com.stardew.craft.communitycenter.menu.BundleRewardMenu;
import com.stardew.craft.fishing.TreasureChestMenu;
import com.stardew.craft.menu.ChestMenuLayout;
import com.stardew.craft.menu.FairGrangeDisplayMenu;
import com.stardew.craft.menu.ShippingBinMenu;
import com.stardew.craft.menu.SpecialOrderDropBoxMenu;
import com.stardew.craft.menu.StardewGameMenu;
import com.stardew.craft.menu.StoneChestMenu;
import com.stardew.craft.menu.WoodenChestMenu;
import com.stardew.craft.network.payload.FarmPermSyncPayload;
import com.stardew.craft.network.payload.OpenAnimalBirthNamingPayload;
import com.stardew.craft.network.payload.OpenTotemNamingScreenPayload;
import com.stardew.craft.shop.GilRewardMenu;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;

import static com.stardew.craft.client.devtools.guiproof.GuiProofKit.CONTAINER_ID;
import static com.stardew.craft.client.devtools.guiproof.GuiProofKit.data;
import static com.stardew.craft.client.devtools.guiproof.GuiProofKit.fill;
import static com.stardew.craft.client.devtools.guiproof.GuiProofKit.inventory;
import static com.stardew.craft.client.devtools.guiproof.GuiProofKit.sampleItems;
import static com.stardew.craft.client.devtools.guiproof.GuiProofKit.stack;

/** Gallery 01–04: ItemGrabMenu family, NamingMenu, NumberSelectionMenu and options pages. */
@OnlyIn(Dist.CLIENT)
final class GuiProofItemGrabScreens {
    /** Wooden chest DataSlot 1 flags (WoodenChestMenu): 1 reward-only, 2 colour available, 4 3D preview. */
    private static final int REWARD_ONLY = 1, COLOR = 2, PREVIEW = 4;
    private static final int TAB_FARM = 3, TAB_OPTIONS = 8;

    private GuiProofItemGrabScreens() { }

    static void register(GuiProofRegistry r) {
        // ---- 01 ItemGrabMenu -------------------------------------------------------------------------------------
        r.add("itemgrab_wooden_chest", "WoodenChestScreen (SdvChestScreen)", () -> chest(ChestVariant.WOOD, 36, 3));
        r.add("itemgrab_big_chest", "WoodenChestScreen (SdvChestScreen)", () -> chest(ChestVariant.BIG_WOOD, 20, 3));
        r.add("itemgrab_junimo_chest", "WoodenChestScreen (SdvChestScreen)", () -> chest(ChestVariant.JUNIMO, 9, -1));
        r.add("itemgrab_enricher", "WoodenChestScreen (SdvChestScreen)", () -> {
            Inventory inv = inventory();
            WoodenChestMenu menu = WoodenChestMenu.enricherClient(CONTAINER_ID, inv);
            fill(menu, 0, List.of(stack("speed_gro", 1)));
            return new WoodenChestScreen(menu, inv, Component.translatable("item.stardewcraft.enricher"));
        });
        r.add("itemgrab_stone_chest_recovery", "StoneChestScreen (SdvChestScreen)", () -> {
            Inventory inv = inventory();
            StoneChestMenu menu = StoneChestMenu.recoveryClient(CONTAINER_ID, inv);
            data(menu, 0, 3);
            List<ItemStack> items = new ArrayList<>(sampleItems(20, 0));
            fill(menu, 0, items);
            fill(menu, ChestMenuLayout.NORMAL_CAPACITY, sampleItems(10, 11));
            return new StoneChestScreen(menu, inv, Component.translatable("container.stardew_craft.stone_chest"));
        });
        r.add("itemgrab_reward_only", "WoodenChestScreen (SdvChestScreen)", () -> {
            Inventory inv = inventory();
            WoodenChestMenu menu = new WoodenChestMenu(CONTAINER_ID, inv);
            data(menu, 1, REWARD_ONLY);
            fill(menu, 0, sampleItems(5, 14));
            return new WoodenChestScreen(menu, inv, Component.translatable("container.stardew_craft.mine_chest"));
        });
        r.add("itemgrab_shipping_bin", "ShippingBinScreen", () -> {
            Inventory inv = inventory();
            ShippingBinMenu menu = fill(new ShippingBinMenu(CONTAINER_ID, inv), 0, List.of(stack("pumpkin", 7)));
            return new ShippingBinScreen(menu, inv, Component.translatable("container.stardew_craft.shipping_bin"));
        });
        r.add("itemgrab_bundle_reward", "BundleRewardScreen", () -> {
            Inventory inv = inventory();
            BundleRewardMenu menu = fill(new BundleRewardMenu(CONTAINER_ID, inv), 0, sampleItems(4, 16));
            return new BundleRewardScreen(menu, inv, Component.translatable("stardewcraft.bundle.rewards"));
        });
        r.add("itemgrab_fishing_treasure", "TreasureChestScreen", () -> {
            Inventory inv = inventory();
            TreasureChestMenu menu = fill(new TreasureChestMenu(CONTAINER_ID, inv), 0, List.of(
                    stack("copper_ore", 8), stack("amethyst", 1), stack("bait", 15), stack("diamond", 1), stack("iron_bar", 2)));
            data(menu, 0, 0);
            return new ProofTreasureChestScreen(menu, inv, Component.translatable("stardewcraft.treasure.title"));
        });
        r.add("itemgrab_gil_reward", "GilRewardScreen", () -> {
            Inventory inv = inventory();
            GilRewardMenu menu = fill(new GilRewardMenu(CONTAINER_ID, inv), 0, sampleItems(18, 3));
            return new GilRewardScreen(menu, inv, Component.translatable("entity.stardewcraft.npc.gil"));
        });
        r.add("itemgrab_special_order_dropbox", "SpecialOrderDropBoxScreen", () -> {
            Inventory inv = inventory();
            SpecialOrderDropBoxMenu menu = fill(new SpecialOrderDropBoxMenu(CONTAINER_ID, inv), 0,
                    List.of(stack("salmon", 3), stack("catfish", 1), stack("sardine", 5)));
            return new SpecialOrderDropBoxScreen(menu, inv, Component.translatable("stardewcraft.special_orders.dropbox.willy_barrel"));
        });
        r.add("itemgrab_fair_grange", "FairGrangeDisplayScreen", () -> {
            Inventory inv = inventory();
            FairGrangeDisplayMenu menu = fill(new FairGrangeDisplayMenu(CONTAINER_ID, inv), 0, List.of(
                    stack("pumpkin", 1), stack("wine", 1), stack("truffle", 1), stack("cheese", 1), stack("melon", 1)));
            return new FairGrangeDisplayScreen(menu, inv, Component.translatable("stardewcraft.fair.grange.title"));
        });
        r.add("itemgrab_winter_star_gift", "WinterStarGiftSelectionScreen", () -> new WinterStarGiftSelectionScreen(
                "abigail", Component.translatable("entity.stardewcraft.npc.abigail").getString()));
        r.add("itemgrab_winter_star_overflow", "WinterStarOverflowGiftScreen",
                () -> new WinterStarOverflowGiftScreen("stardewcraft:amethyst", 1));

        // ---- 02 NamingMenu ----------------------------------------------------------------------------------------
        r.add("naming_animal_birth", "AnimalBirthNamingScreen",
                () -> new AnimalBirthNamingScreen(new OpenAnimalBirthNamingPayload(0L, "Daisy", "white_cow")))
                .then(1, s -> GuiProofKit.type(s, "Clover"));
        r.add("naming_totem", "TotemNamingScreen",
                () -> new TotemNamingScreen(new OpenTotemNamingScreenPayload(0L, "", "", 0)))
                .then(1, s -> GuiProofKit.type(s, zh() ? "星光" : "Starlight"));
        r.add("naming_farm_rename", "FarmRenameScreen",
                () -> new FarmRenameScreen(null, Component.translatable("building.stardewcraft.rename"),
                        zh() ? "大鸡舍" : "Big Coop", name -> { }));

        // ---- 03 NumberSelectionMenu -------------------------------------------------------------------------------
        r.add("number_money_transfer", "MoneyContractTransferScreen",
                () -> new MoneyContractTransferScreen(12345, GuiProofKit.SAMPLE_UUID, "Sebastian"))
                .then(1, s -> GuiProofKit.type(s, "15000"));
        r.add("number_star_tokens", "FairStarTokenNumberSelectionScreen",
                () -> new FairStarTokenNumberSelectionScreen(
                        Component.translatable("stardewcraft.fair.star_tokens.amount_question"), 50, 0, 999, 12));

        // ---- 04 Options ------------------------------------------------------------------------------------------
        r.add("options_settings", "StardewSettingsScreen", () -> new StardewSettingsScreen(null));
        r.add("options_settings_scrolled", "StardewSettingsScreen", () -> new StardewSettingsScreen(null))
                .then(1, s -> GuiProofKit.scrollDown(s, 6));
        r.add("options_reading_size", "ReadingTextSettingsScreen", () -> new ReadingTextSettingsScreen(null));

        // Game menu pages: client-only StardewGameMenu; tabs are opened with a real click on the tab icon.
        List<Object> savedPerm = new ArrayList<>();
        r.add("options_farm_permissions", "StardewGameMenuScreen (FarmManagementPage)", GuiProofItemGrabScreens::gameMenu)
                .before(() -> {
                    savedPerm.clear();
                    savedPerm.add(FarmPermissionClientCache.hasData());
                    savedPerm.add(FarmPermissionClientCache.getDefaultPerm());
                    savedPerm.add(new ArrayList<>(FarmPermissionClientCache.getPlayers()));
                })
                // The tab click sends RequestFarmPermPayload (read-only); the sample roster is seeded after its reply.
                .then(1, s -> clickTab(s, TAB_FARM))
                .then(8, s -> seedFarmPermissions())
                .then(10, GuiProofItemGrabScreens::openLastPermissionDropDown)
                .after(() -> {
                    if (savedPerm.size() == 3 && (Boolean) savedPerm.get(0)) {
                        @SuppressWarnings("unchecked")
                        List<FarmPermSyncPayload.PlayerPermEntry> players = (List<FarmPermSyncPayload.PlayerPermEntry>) savedPerm.get(2);
                        FarmPermissionClientCache.update((Integer) savedPerm.get(1), players);
                    }
                });
        r.add("options_game_menu_entry", "StardewGameMenuScreen (options tab)", GuiProofItemGrabScreens::gameMenu)
                .then(1, s -> clickTab(s, TAB_OPTIONS));
    }

    // ---- helpers ------------------------------------------------------------------------------------------------

    static boolean zh() {
        return GuiProofKit.mc().getLanguageManager().getSelected().startsWith("zh");
    }

    /** Storage chest as WoodenChestMenu.variantClient, with the server's capability flags applied as a DataSlot sync. */
    private static Screen chest(ChestVariant variant, int items, int color) {
        Inventory inv = inventory();
        WoodenChestMenu menu = WoodenChestMenu.variantClient(CONTAINER_ID, inv, variant);
        data(menu, 1, (variant.dyeable ? COLOR : 0) | PREVIEW);
        if (color >= 0) data(menu, 0, color);
        fill(menu, 0, sampleItems(Math.min(items, variant.capacity), 0));
        return new WoodenChestScreen(menu, inv, Component.translatable("block.stardewcraft." + variant.id));
    }

    static Screen gameMenu() {
        Inventory inv = inventory();
        return new StardewGameMenuScreen(new StardewGameMenu(CONTAINER_ID, inv), inv, Component.empty());
    }

    /** Clicks the centre of a game-menu tab icon (private tabX/tabY/tabSize of StardewGameMenuScreen). */
    static void clickTab(Screen screen, int tab) {
        int x = (Integer) GuiProofKit.call(screen, "tabX", tab);
        int y = (Integer) GuiProofKit.call(screen, "tabY");
        int size = (Integer) GuiProofKit.call(screen, "tabSize");
        GuiProofKit.click(screen, x + size / 2.0, y + size / 2.0);
    }

    private static void seedFarmPermissions() {
        FarmPermissionClientCache.update(1, List.of(
                new FarmPermSyncPayload.PlayerPermEntry(GuiProofKit.SAMPLE_UUID, "Alex_Farmhand", -1),
                new FarmPermSyncPayload.PlayerPermEntry(GuiProofKit.SAMPLE_UUID_2, "Sebastian1999", 2)));
    }

    /** Opens the last player's permission drop-down with a real click (mock: Sebastian1999 expanded). */
    private static void openLastPermissionDropDown(Screen screen) {
        Object page = GuiProofKit.get(screen, "farmManagement");
        SdvOptionsList list = (SdvOptionsList) GuiProofKit.get(page, "list");
        int last = -1;
        for (int i = 0; i < list.options().size(); i++) if (list.options().get(i) instanceof SdvOptionsDropDown) last = i;
        int row = last - list.scrollIndex();
        if (last < 0 || row < 0 || row >= SdvOptionsList.SLOTS) {
            GuiProof.LOG.warn("[guiproof] options_farm_permissions: no visible drop-down to open");
            return;
        }
        var option = list.options().get(last);
        double x = list.slotX() + option.boundsX() + Math.max(1, option.boundsWidth() / 2);
        double y = list.slotY(row) + option.boundsY() + Math.max(1, option.boundsHeight() / 2);
        GuiProofKit.click(screen, x, y);
    }

    /**
     * TreasureChestScreen closes itself in init() unless the fishing catch presentation expects it. For the proof shot
     * only that guard is skipped: this runs SdvItemGrabScreen#init (the screen's real layout) and nothing else.
     */
    private static final class ProofTreasureChestScreen extends TreasureChestScreen {
        ProofTreasureChestScreen(TreasureChestMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title);
        }

        @Override
        protected void init() {
            try {
                MethodHandles.lookup()
                        .findSpecial(SdvItemGrabScreen.class, "init", MethodType.methodType(void.class), ProofTreasureChestScreen.class)
                        .invoke(this);
            } catch (Throwable t) {
                throw new IllegalStateException("guiproof: cannot lay out TreasureChestScreen", t);
            }
        }
    }
}
