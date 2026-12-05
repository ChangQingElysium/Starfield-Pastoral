package com.stardew.craft.client.devtools.guiproof;

import com.stardew.craft.animal.runtime.LivestockSpecies;
import com.stardew.craft.animal.runtime.LivestockUiData;
import com.stardew.craft.api.v1.building.StardewBuildingBuilders;
import com.stardew.craft.building.BuildingBlueprintRegistry;
import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.client.animal.LivestockManagementScreen;
import com.stardew.craft.client.animal.LivestockPurchaseScreen;
import com.stardew.craft.client.animal.LivestockShopScreen;
import com.stardew.craft.client.gui.AnimalQueryScreen;
import com.stardew.craft.client.gui.BuildingChoiceScreen;
import com.stardew.craft.client.gui.BuildingLedgerScreen;
import com.stardew.craft.client.gui.BuildingManagerScreen;
import com.stardew.craft.shop.CarpenterBlueprint;
import com.stardew.craft.client.gui.CarpenterMenuScreen;
import com.stardew.craft.client.gui.FishPondManagerScreen;
import com.stardew.craft.client.gui.SdvAnimalPageList;
import com.stardew.craft.client.gui.SdvCarpenterFrame;
import com.stardew.craft.client.gui.SiloManagerScreen;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.client.pet.PetScreen;
import com.stardew.craft.menu.AnimalQueryMenu;
import com.stardew.craft.menu.CoopManagerMenu;
import com.stardew.craft.menu.FishPondManagerMenu;
import com.stardew.craft.menu.SiloManagerMenu;
import com.stardew.craft.network.payload.OpenCarpenterMenuPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gallery 05_* (animals) and 06_* (buildings). Sample data mirrors
 * assets-src/gui/rework-2026-11/animals-buildings/tools/previews.py. Every tag is built client-side in the shape the
 * server sends; container menus get their DataSlot values through {@link GuiProofKit#data}. Opening and closing these
 * screens sends nothing (state-changing packets only fire from button clicks, which the steps here never press).
 */
@OnlyIn(Dist.CLIENT)
final class GuiProofAnimalScreens {
    private static final UUID HOME_BARN_3 = UUID.fromString("11111111-0000-4000-8000-000000000001");
    private static final UUID HOME_COOP_2 = UUID.fromString("11111111-0000-4000-8000-000000000002");
    private static final UUID HOME_BARN_1 = UUID.fromString("11111111-0000-4000-8000-000000000003");

    private GuiProofAnimalScreens() { }

    static void register(GuiProofRegistry r) {
        r.add("animals_query", "AnimalQueryScreen", () -> animalQuery());
        r.add("animals_query_sell", "AnimalQueryScreen", () -> animalQuery())
                .then(1, s -> {
                    // Same as pressing the sell icon: only opens the confirmation, nothing is sent.
                    GuiProofKit.set(s, "confirmingSell", true);
                    GuiProofKit.call(s, "relayout");
                });

        r.add("animals_livestock_shop", "LivestockShopScreen", () -> new LivestockShopScreen(shopOffer()))
                .then(2, s -> {
                    // Hover the cow tile (second tile of the first row) so its name/price scrolls show.
                    int x = (int) GuiProofKit.get(s, "x"), y = (int) GuiProofKit.get(s, "y"), w = (int) GuiProofKit.get(s, "w");
                    int bx = x + (w - 128) / 2;
                    hoverCanvas(s, bx + 10 + 32 + 16, y + 29 + 8);
                });

        r.add("animals_livestock_choose_breed_home", "BuildingChoiceScreen", () -> {
            var blocked = withPos(home(HOME_COOP_2, "coop", 2, "building.stardewcraft.coop_2", 2, 8), 112, 64, -38);
            blocked.putBoolean("Selectable", false);
            blocked.putBoolean("NoFloor", true);
            var available = withPos(home(UUID.fromString("11111111-0000-4000-8000-000000000004"),
                    "coop", 1, "building.stardewcraft.coop_1", 3, 4), 143, 64, -19);
            var full = withPos(home(UUID.fromString("11111111-0000-4000-8000-000000000005"),
                    "coop", 1, "building.stardewcraft.coop_1", 4, 4), 164, 64, -21);
            return BuildingChoiceScreen.purchase(null, List.of(blocked, full, available),
                    Component.translatable("entity.stardewcraft.blue_chicken"), null, ignored -> {});
        });

        r.add("animals_livestock_naming", "LivestockPurchaseScreen", () -> {
            CompoundTag offer = shopOffer();
            var shop = new LivestockShopScreen(offer);
            CompoundTag cow = offer.getList("Catalog", 10).getCompound(1);
            return new LivestockPurchaseScreen(shop, offer, cow, home(HOME_BARN_1, "barn", 2, "building.stardewcraft.barn_2", 3, 8));
        }).then(1, s -> {
            GuiProofKit.set(s, "name", "Buttercup");
            GuiProofKit.set(s, "failure", "livestock.stardewcraft.full");
            GuiProofKit.call(s, "relayout");
        });

        r.add("animals_livestock_management", "LivestockManagementScreen", () -> new LivestockManagementScreen(managementOffer()))
                .then(2, s -> {
                    int x = (int) GuiProofKit.get(s, "x"), y = (int) GuiProofKit.get(s, "y");
                    hoverCanvas(s, x + 60, SdvAnimalPageList.rowY(y + 42, 1) + 10);
                });

        r.add("animals_pet_adopt", "PetScreen", () -> new PetScreen(petOffer()))
                .then(2, s -> {
                    int x = (int) GuiProofKit.get(s, "x"), y = (int) GuiProofKit.get(s, "y");
                    hoverCanvas(s, x + 60, y + 28 + 13);
                });

        r.add("buildings_carpenter", "CarpenterMenuScreen", GuiProofAnimalScreens::carpenter);

        r.add("buildings_choice", "BuildingChoiceScreen", () -> {
            List<CompoundTag> homes = List.of(
                    withPos(home(HOME_COOP_2, "coop", 2, "building.stardewcraft.coop_2", 5, 8), 112, 64, -38),
                    withPos(home(HOME_BARN_3, "barn", 3, "building.stardewcraft.barn_3", 6, 12), 140, 64, -20),
                    withPos(home(UUID.fromString("11111111-0000-4000-8000-000000000004"), "coop", 1,
                            "building.stardewcraft.coop_1", 4, 4), 96, 64, -60));
            return new BuildingChoiceScreen(null, homes, animal("white_chicken"), home -> { });
        });

        r.add("buildings_silo", "SiloManagerScreen", () -> {
            var menu = new SiloManagerMenu(GuiProofKit.CONTAINER_ID, GuiProofKit.inventory());
            GuiProofKit.data(menu, 0, 1);   // formed
            GuiProofKit.data(menu, 1, 186); // hay
            GuiProofKit.data(menu, 2, 240); // capacity
            GuiProofKit.data(menu, 3, 0);   // canBuild
            GuiProofKit.data(menu, 4, 1);   // canManage
            return new SiloManagerScreen(menu, GuiProofKit.inventory(), Component.translatable("block.stardewcraft.silo_manager"));
        });

        r.add("buildings_fish_pond", "FishPondManagerScreen", () -> {
            var menu = new FishPondManagerMenu(GuiProofKit.CONTAINER_ID, GuiProofKit.inventory());
            int[] values = {
                    1, 0, rawId(GuiProofKit.stack("largemouth_bass", 1)), 6, 10, 24, 1, 1, 0,
                    rawId(firstNonEmpty(GuiProofKit.stack("hardwood", 10), GuiProofKit.stack("stone", 10))), 10, 0, 0,
                    1, 24, 4, 6, 1, 1, 4, 6, 1
            };
            for (int i = 0; i < values.length; i++) GuiProofKit.data(menu, i, values[i]);
            return new FishPondManagerScreen(menu, GuiProofKit.inventory(), Component.translatable("block.stardewcraft.fish_pond_manager"));
        });

        r.add("buildings_ledger", "BuildingLedgerScreen", GuiProofAnimalScreens::ledger)
                .then(2, s -> {
                    int ox = (int) GuiProofKit.call(s, "ox");
                    int top = (int) GuiProofKit.call(s, "listTop");
                    hoverCanvas(s, SdvCarpenterFrame.descTextX(ox) + 40, top + 28 + 12);
                });

        r.add("buildings_manager", "BuildingManagerScreen", () -> {
            var menu = new CoopManagerMenu(GuiProofKit.CONTAINER_ID, GuiProofKit.inventory());
            // currentTier, targetTier, canBuild, feed req/cur, autofeed req/cur, hopper req/cur, incubator req/cur,
            // interior req/cur, w, l, h, enclosed req/cur, door req, door count req/cur, interior space, animals,
            // capacity current/target (CoopManagerMenu DataSlot order).
            int[] values = {1, 2, 0, 4, 2, 0, 0, 0, 0, 0, 0, 60, 52, 6, 5, 3, 1, 1, 1, 1, 1, 1, 2, 4, 8};
            for (int i = 0; i < values.length; i++) GuiProofKit.data(menu, i, values[i]);
            return new BuildingManagerScreen(menu, GuiProofKit.inventory(), Component.translatable("block.stardewcraft.coop_manager"));
        });
    }

    // ---- 05 animals ---------------------------------------------------------------------------------------------

    private static Screen animalQuery() {
        // animalId, age 34, owned 34, matures 5, petted, friendship 610, reproduction on, no cracker, variant 0,
        // mood 1, fed, fullness 255, type cow
        var menu = new AnimalQueryMenu(GuiProofKit.CONTAINER_ID, GuiProofKit.inventory(), 1L, 34, 34, 5, true, 610,
                true, false, 0, 1, true, 255, "cow");
        GuiProofKit.data(menu, 13, 1188); // quoted sell price
        GuiProofKit.data(menu, 14, 1);    // reproduction toggle available
        var screen = new AnimalQueryScreen(menu, GuiProofKit.inventory(), Component.literal("Daisy"));
        CompoundTag portrait = new CompoundTag();
        portrait.putString("Kind", "query");
        portrait.putInt("Container", GuiProofKit.CONTAINER_ID);
        LivestockUiData.describe(portrait, "cow");
        screen.metadata(portrait); // what LivestockShopPayload delivers from the server
        return screen;
    }

    private static CompoundTag animal(String species) {
        CompoundTag row = new CompoundTag();
        LivestockUiData.describe(row, LivestockSpecies.parse(species));
        return row;
    }

    private static CompoundTag home(UUID id, String family, int tier, String titleKey, int used, int capacity) {
        CompoundTag row = new CompoundTag();
        row.putUUID("Id", id);
        row.putLong("Revision", 1);
        row.putString("Family", "stardewcraft:" + family);
        row.putInt("Tier", tier);
        row.putInt("Used", used);
        row.putInt("Capacity", capacity);
        row.putString("TitleKey", titleKey);
        ListTag allowed = new ListTag();
        for (LivestockSpecies species : LivestockSpecies.values())
            if (species.known() && species.family().getPath().equals(family) && species.minimumTier() <= tier)
                allowed.add(StringTag.valueOf(species.id()));
        row.put("AllowedSpecies", allowed);
        return row;
    }

    private static CompoundTag withPos(CompoundTag home, int x, int y, int z) {
        home.putInt("X", x);
        home.putInt("Y", y);
        home.putInt("Z", z);
        return home;
    }

    private static CompoundTag shopOffer() {
        CompoundTag offer = new CompoundTag();
        offer.putUUID("Nonce", GuiProofKit.SAMPLE_UUID);
        offer.putInt("Money", 2400);
        ListTag homes = new ListTag();
        homes.add(home(HOME_COOP_2, "coop", 2, "building.stardewcraft.coop_2", 5, 8));
        homes.add(home(HOME_BARN_1, "barn", 2, "building.stardewcraft.barn_2", 3, 8));
        offer.put("Homes", homes);
        ListTag catalog = new ListTag();
        String[] order = {"white_chicken", "white_cow", "goat", "duck", "sheep", "rabbit", "pig"};
        for (String id : order) {
            LivestockSpecies species = LivestockSpecies.parse(id);
            CompoundTag row = new CompoundTag();
            LivestockUiData.describe(row, species);
            row.putInt("Price", species.known() && species.price() > 0 ? species.price() : 1500);
            boolean open = id.equals("white_chicken") || id.equals("white_cow") || id.equals("goat");
            row.putBoolean("Available", open);
            row.putString("Reason", open ? "" : "unavailable");
            catalog.add(row);
        }
        offer.put("Catalog", catalog);
        return offer;
    }

    private static CompoundTag managedAnimal(String species, String name, UUID home, int friendship, boolean petted,
                                             boolean fed, int index) {
        CompoundTag row = animal(species);
        row.putUUID("Id", new UUID(0x2222L, index));
        row.putString("Name", name);
        row.putUUID("Home", home);
        row.putInt("Friendship", friendship);
        row.putBoolean("Petted", petted);
        row.putInt("Fullness", fed ? 255 : 80);
        row.putInt("Age", 20 + index * 7);
        row.putInt("MoodMessage", 1);
        row.putBoolean("Baby", false);
        row.putInt("SellPrice", 400 + index * 150);
        row.putBoolean("CanReproduce", !species.endsWith("chicken") && !species.equals("duck"));
        row.putBoolean("Reproduction", true);
        return row;
    }

    private static CompoundTag managementOffer() {
        CompoundTag offer = new CompoundTag();
        offer.putUUID("Nonce", GuiProofKit.SAMPLE_UUID);
        ListTag homes = new ListTag();
        homes.add(home(HOME_BARN_3, "barn", 3, "building.stardewcraft.barn_3", 4, 12));
        homes.add(home(HOME_COOP_2, "coop", 2, "building.stardewcraft.coop_2", 2, 8));
        homes.add(home(HOME_BARN_1, "barn", 1, "stardewcraft.robin.blueprint.barn.name", 1, 4));
        offer.put("Homes", homes);
        ListTag animals = new ListTag();
        animals.add(managedAnimal("white_cow", "Daisy", HOME_BARN_3, 610, true, true, 0));
        animals.add(managedAnimal("white_chicken", "Pip", HOME_COOP_2, 980, true, false, 1));
        animals.add(managedAnimal("goat", "Billy", HOME_BARN_3, 300, false, true, 2));
        animals.add(managedAnimal("duck", "Quackers", HOME_COOP_2, 120, false, false, 3));
        animals.add(managedAnimal("pig", "Truffles", HOME_BARN_3, 820, true, true, 4));
        animals.add(managedAnimal("sheep", "Wooly", HOME_BARN_1, 50, true, true, 5));
        offer.put("Animals", animals);
        offer.putString("Selected", "");
        return offer;
    }

    private static CompoundTag petOffer() {
        CompoundTag offer = new CompoundTag();
        offer.putUUID("Nonce", GuiProofKit.SAMPLE_UUID);
        offer.putString("Kind", "adopt");
        offer.putBoolean("CanChooseInitial", false);
        offer.putInt("Hardwood", 0);
        offer.putInt("Money", 26000);
        offer.putBoolean("Unlocked", true);
        offer.put("Pets", new ListTag());
        ListTag bowls = new ListTag();
        CompoundTag bowl = new CompoundTag();
        bowl.putLong("Position", new BlockPos(100, 64, -30).asLong());
        bowl.putString("Style", "wood");
        bowl.putBoolean("Full", false);
        bowls.add(bowl); // a free bowl -> "adoption_hint", as in the mock
        offer.put("Bowls", bowls);
        return offer;
    }

    // ---- 06 buildings -------------------------------------------------------------------------------------------

    private static Screen carpenter() {
        // Singleplayer: the integrated server's datapack catalog lives in this JVM; otherwise a stand-in barn.
        List<CarpenterBlueprint> blueprints = new ArrayList<>();
        for (var blueprint : BuildingBlueprintRegistry.forBuilder(StardewBuildingBuilders.ROBIN))
            blueprints.add(CarpenterBlueprint.from(blueprint));
        if (blueprints.isEmpty()) {
            GuiProof.LOG.warn("[guiproof] building blueprint catalog not loaded on this side; using a stand-in barn");
            blueprints.add(new CarpenterBlueprint("stardewcraft:barn", "stardewcraft.robin.blueprint.barn.name",
                    "stardewcraft.robin.blueprint.barn.desc", 6000,
                    List.of(new CarpenterBlueprint.MaterialEntry("stardewcraft:wood", 350),
                            new CarpenterBlueprint.MaterialEntry("stardewcraft:stone", 150)),
                    "stardewcraft:barn", false, 0, false));
        }
        int barn = 0;
        for (int i = 0; i < blueprints.size(); i++)
            if (blueprints.get(i).id().equals("stardewcraft:barn")) barn = i;
        var screen = new CarpenterMenuScreen(new OpenCarpenterMenuPayload(StardewBuildingBuilders.ROBIN.toString(), 12450,
                blueprints, BuildingBlueprintRegistry.revision(), false));
        GuiProofKit.set(screen, "selected", barn);
        return screen;
    }

    private static Screen ledger() {
        BlockPos manager = new BlockPos(140, 64, -20);
        var record = new BuildingRecord(HOME_BARN_3, GuiProofKit.SAMPLE_UUID_2, 0, new ResourceLocation("stardewcraft:barn"),
                BuildingRecord.Mode.PREFAB, new ResourceLocation("minecraft:overworld"), manager, manager, Direction.SOUTH,
                new BuildingBounds(manager.offset(-3, 0, -3), manager.offset(4, 6, 4)), BuildingRecord.Phase.READY, 3,
                BuildingRecord.Residence.VALID, 1, "");
        CompoundTag data = record.save();
        data.putUUID("Session", GuiProofKit.SAMPLE_UUID);
        data.putInt("Capacity", 12);
        data.putBoolean("CanDemolish", true);
        data.putBoolean("CanMove", true);
        data.putBoolean("CanUpgrade", true);
        data.putBoolean("Outdoors", true);
        ListTag animals = new ListTag();
        animals.add(managedAnimal("white_cow", "Daisy", HOME_BARN_3, 610, true, true, 0));
        animals.add(managedAnimal("goat", "Billy", HOME_BARN_3, 300, true, false, 1));
        animals.add(managedAnimal("white_chicken", "Pip", HOME_BARN_3, 980, false, true, 2));
        animals.add(managedAnimal("pig", "Truffles", HOME_BARN_3, 820, true, true, 3));
        animals.add(managedAnimal("sheep", "Wooly", HOME_BARN_3, 50, true, true, 4));
        animals.add(managedAnimal("goat", "Clover", HOME_BARN_3, 200, false, true, 5));
        data.put("Animals", animals);
        try {
            // Private constructor; the public BuildingLedgerScreen.show(data) would setScreen itself.
            Constructor<BuildingLedgerScreen> c = BuildingLedgerScreen.class.getDeclaredConstructor(CompoundTag.class, Screen.class);
            c.setAccessible(true);
            return c.newInstance(data, null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("guiproof: cannot build BuildingLedgerScreen", e);
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------------

    private static int rawId(ItemStack stack) {
        return stack.isEmpty() ? -1 : BuiltInRegistries.ITEM.getId(stack.getItem());
    }

    private static ItemStack firstNonEmpty(ItemStack a, ItemStack b) {
        return a.isEmpty() ? b : a;
    }

    /**
     * Hovers a point given in the screen's own design-canvas units (Stardew screens are drawn on the
     * StardewGuiViewport canvas, not on GUI-scaled coordinates): inverse of Viewport#rawMouseX/Y.
     */
    private static void hoverCanvas(Screen screen, double cx, double cy) {
        var mc = GuiProofKit.mc();
        var window = mc.getWindow();
        var vp = StardewGuiViewport.forScreen(screen, window);
        double rawX = (cx * vp.scale() + vp.x()) * window.getScreenWidth() / vp.projectedWidth();
        double rawY = (cy * vp.scale() + vp.y()) * window.getScreenHeight() / vp.projectedHeight();
        GLFW.glfwSetCursorPos(window.getWindow(), rawX, rawY);
        GuiProofKit.set(mc.mouseHandler, "xpos", rawX);
        GuiProofKit.set(mc.mouseHandler, "ypos", rawY);
    }
}
