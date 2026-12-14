package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortEntities;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.animal.runtime.LivestockCare;
import com.stardew.craft.animal.runtime.LivestockDayState;
import com.stardew.craft.animal.runtime.LivestockRecord;
import com.stardew.craft.animal.runtime.LivestockProjection;
import com.stardew.craft.animal.runtime.LivestockSpecies;
import com.stardew.craft.animal.runtime.LivestockWorldData;
import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.BeeHouseBlockEntity;
import com.stardew.craft.blockentity.FruitTreeBlockEntity;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.tree.fruit.FruitTreeType;
import com.stardew.craft.fishpond.service.FishPondHusbandry;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.cutscene.server.ServerPreconditionEvaluator;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.cosmetic.StardewCosmeticItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import com.stardew.craft.item.cosmetic.StartingClothing;
import com.stardew.craft.network.payload.EquipmentActionPayload;
import com.stardew.craft.network.payload.WardrobeActionPayload;
import com.stardew.craft.item.equipment.StardewBootsItem;
import com.stardew.craft.secretnote.SecretNoteService;
import com.stardew.craft.secretnote.SecretNoteBuriedTreasureService;
import com.stardew.craft.mail.MailEntry;
import com.stardew.craft.mail.MailRegistry;
import com.stardew.craft.menu.TailoringMenu;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class TailoringGameTests {
    private static final String TEMPLATE = "ring_utilities";

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void oasisStocksOneDailyShirtAndFivePermanentBottoms(GameTestHelper h) {
        var first = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SandyCustomer"));
        var other = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "OasisGuest"));
        String shop = "OasisShop";
        var definition = com.stardew.craft.shop.ShopRegistry.get(shop);
        var clock = StardewTimeManager.get();
        int saved = clock.getAbsoluteDay();
        var rotation = new java.util.HashSet<String>();
        try {
            for (int day = 1; day <= 8; day++) {
                setDate(clock, day);
                var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop, definition, first);
                var clothing = stock.stream().filter(row -> {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new ResourceLocation(row.itemId()));
                    return item instanceof com.stardew.craft.item.cosmetic.StardewShirtItem;
                }).toList();
                h.assertTrue(clothing.size() == 1, "Sandy must offer exactly one daily shirt");
                var row = com.stardew.craft.port.PortJava.getFirst(clothing);
                var shirt = (StardewCosmeticItem)net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new ResourceLocation(row.itemId()));
                int id = Integer.parseInt(shirt.getVanillaId());
                h.assertTrue(id >= 1000 && id <= 1126 && row.price() == 1000 && row.stock() == Integer.MAX_VALUE, "Wrong shirt pool, price or stock");
                rotation.add(row.itemId());
                buyStock(h, first, shop, shirt, 1000);
                buyStock(h, other, shop, shirt, 1000);
            }
            h.assertTrue(rotation.size() > 1, "Oasis never rotated its shirt");
            for (var pants : List.of(ModItems.FARMER_PANTS, ModItems.SHORTS, ModItems.DRESS, ModItems.SKIRT, ModItems.PLEATED_SKIRT)) {
                buyStock(h, first, shop, pants.get(), 1000);
            }
        } finally {
            setDate(clock, saved);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void fruitDyesPantsAndSurvivesEquipmentSave(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Cloth"));
        var shop = com.stardew.craft.shop.ShopRegistry.get("OasisShop");
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("OasisShop", shop, farmer);
        for (String id : List.of("stardewcraft:farmer_pants", "stardewcraft:shorts", "stardewcraft:dress",
                "stardewcraft:skirt", "stardewcraft:pleated_skirt")) {
            h.assertTrue(stock.stream().anyMatch(entry -> entry.itemId().equals(id) && entry.price() == 1000),
                    "Missing Sandy stock for " + id);
        }
        var menu = new TailoringMenu(1, farmer.getInventory());
        menu.getSlot(0).set(new ItemStack(ModItems.CLOTH.get()));
        menu.getSlot(1).set(new ItemStack(ModItems.FAIRY_ROSE.get()));
        h.assertTrue(menu.preview().is(ModItems.DRESS.get()), "Fall flower must select the long skirt");
        var rose = new ItemStack(ModItems.FAIRY_ROSE.get());
        com.stardew.craft.port.net.minecraft.world.item.component.CustomData.update(com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                rose, tag -> tag.putInt("FlowerColor", 1));
        menu.getSlot(1).set(rose);
        h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(menu.preview(), 0) & 0xFFFFFF)
                == 0xBB00FF, "Harvested fairy rose lost its individual color");
        menu.getSlot(1).set(new ItemStack(ModItems.BLUEBERRY.get()));
        h.assertTrue(menu.preview().is(ModItems.SHORTS.get()), "Summer fruit must select shorts before farmer pants");
        menu.getSlot(1).set(new ItemStack(ModItems.STRAWBERRY.get()));
        var red = menu.preview();
        h.assertTrue(menu.validRecipe() && red.is(ModItems.FARMER_PANTS.get())
                && (com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(red, -1) & 0xFFFFFF) == 0xDC0000,
                "Fruit must match its original fruit category and dye fresh pants at full strength");
        menu.getSlot(0).set(red);
        menu.getSlot(1).set(new ItemStack(ModItems.BLUEBERRY.get()));
        var blue = menu.preview();
        h.assertTrue(menu.knownResult() && (com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(blue, -1) & 0xFFFFFF) == 0x2E55B7,
                "Blueberry must recolor the same garment");
        var data = PlayerDataManager.getPlayerData(farmer);
        data.setEquippedPantsStack(blue);
        var registries = h.getLevel().registryAccess();
        var loaded = com.stardew.craft.player.PlayerStardewData.fromNBT(data.toNBT(registries), farmer.getUUID(), registries);
        h.assertTrue(ItemStack.isSameItemSameTags(blue, loaded.getEquippedPantsStack()), "Saved dye lost");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 100)
    public static void dyedGarmentsKeepColorThroughWardrobe(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, ModBlocks.OAK_WARDROBE.get());
        var cabinet = (com.stardew.craft.blockentity.WardrobeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        record Outfit(Item ingredient, Item garment, String originalId, int gender, Function<FakePlayer, ItemStack> obtain) {
            Outfit(Item ingredient, Item garment, String originalId, int gender) { this(ingredient, garment, originalId, gender, null); }
            Outfit(Item ingredient, Item garment, String originalId) { this(ingredient, garment, originalId, 0); }
        }
        var outfits = new java.util.ArrayList<>(List.of(new Outfit(ModItems.TULIP.get(), ModItems.SKIRT.get(), "(P)3"),
                new Outfit(ModItems.SUMMER_SPANGLE.get(), ModItems.PLEATED_SKIRT.get(), "(P)4"),
                new Outfit(ModItems.STARFRUIT.get(), ModItems.GENIE_PANTS.get(), "(P)8"),
                new Outfit(ModItems.ANCIENT_FRUIT.get(), ModItems.GENIE_PANTS.get(), "(P)8"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)680", 1).getItem(), ModItems.BAGGY_PANTS.get(), "(P)10"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)857", 1).getItem(), ModItems.BAGGY_PANTS.get(), "(P)10"),
                new Outfit(ModItems.HONEY.get(), ModItems.SIMPLE_DRESS.get(), "(P)11"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)613", 1).getItem(), ModItems.RELAXED_FIT_PANTS.get(), "(P)12"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)634", 1).getItem(), ModItems.RELAXED_FIT_PANTS.get(), "(P)12"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)637", 1).getItem(), ModItems.RELAXED_FIT_PANTS.get(), "(P)12"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)638", 1).getItem(), ModItems.RELAXED_FIT_PANTS.get(), "(P)12"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)91", 1).getItem(), ModItems.RELAXED_FIT_PANTS.get(), "(P)12"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)834", 1).getItem(), ModItems.RELAXED_FIT_PANTS.get(), "(P)12"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)635", 1).getItem(), ModItems.RELAXED_FIT_SHORTS.get(), "(P)13"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)636", 1).getItem(), ModItems.RELAXED_FIT_SHORTS.get(), "(P)13"),
                new Outfit(VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("618")).getItem(), ModItems.SHIRT_AND_TIE.get(), "(S)1123"),
                new Outfit(ModItems.CORN.get(), ModItems.STRIPED_SHIRT.get(), "(S)1128"),
                new Outfit(ModItems.RUSTY_SPUR.get(), ModItems.COWBOY_PONCHO.get(), "(S)1131"),
                new Outfit(ModItems.WHEAT.get(), ModItems.CROP_TANK_TOP_M.get(), "(S)1132"),
                new Outfit(ModItems.WHEAT.get(), ModItems.CROP_TANK_TOP_F.get(), "(S)1133", 1),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)394", 1).getItem(), ModItems.BIKINI_TOP.get(), "(S)1134"),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)90", 1).getItem(), ModItems.EIGHTIES_SHIRT_F.get(), "(S)1136", 1),
                new Outfit(FishPondQualifiedItemService.createItemStack("(O)90", 1).getItem(), ModItems.EIGHTIES_SHIRT_M.get(), "(S)1152"),
                new Outfit(ModItems.ENERGY_TONIC.get(), ModItems.LETTERMAN_JACKET.get(), "(S)1137"),
                new Outfit(ModItems.MUSCLE_REMEDY.get(), ModItems.FAKE_MUSCLES_SHIRT.get(), "(S)1153"),
                new Outfit(VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("419")).getItem(), ModItems.ORANGE_GI.get(), "(S)1166"),
                new Outfit(ModItems.COFFEE_BEAN.get(), ModItems.FLANNEL_SHIRT.get(), "(S)1154"),
                new Outfit(ModItems.AMARANTH.get(), ModItems.CROP_TOP_SHIRT.get(), "(S)1141"),
                new Outfit(ModItems.SEA_CUCUMBER.get(), ModItems.TUBE_TOP.get(), "(S)1142"),
                new Outfit(ModItems.SUPER_CUCUMBER.get(), ModItems.TUBE_TOP.get(), "(S)1142")));
        var goldenCoconut = FishPondQualifiedItemService.createItemStack("(O)791", 1).getItem();
        outfits.add(new Outfit(goldenCoconut, ModItems.ISLAND_BIKINI.get(), "(S)1297", 0, p -> digIslandArtifact(h, p, goldenCoconut)));
        for (var crop : List.of(ModItems.RADISH.get(), ModItems.RED_CABBAGE.get(), ModItems.SUMMER_SQUASH.get())) {
            outfits.add(new Outfit(crop, ModItems.TANK_TOP_M.get(), "(S)1129", 0));
            outfits.add(new Outfit(crop, ModItems.TANK_TOP_F.get(), "(S)1130", 1));
        }
        for (var source : List.of("(O)392", "(O)393", "(O)397")) {
            outfits.add(new Outfit(FishPondQualifiedItemService.createItemStack(source, 1).getItem(), ModItems.STRAPPED_TOP.get(), "(S)1139"));
        }
        for (var crop : List.of(ModItems.EGGPLANT.get(), ModItems.ARTICHOKE.get(), ModItems.PUMPKIN.get(),
                ModItems.BOK_CHOY.get(), ModItems.YAM.get(), ModItems.BEET.get(), ModItems.BROCCOLI.get())) {
            outfits.add(new Outfit(crop, ModItems.BUTTON_DOWN_SHIRT.get(), "(S)1140"));
        }
        for (var key : List.of("24", "188", "190", "192", "248", "250", "271", "304", "815", "830", "Carrot")) {
            var vegetable = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey(key));
            outfits.add(new Outfit(vegetable.getItem(), ModItems.SHIRT_AND_BELT.get(), "(S)1159"));
        }
        // Specific river species can precede habitat rules. Salmon has its own shirt.
        for (var key : List.of("132", "138", "143", "145", "156", "164", "699", "704", "706", "Goby")) {
            var fish = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey(key));
            outfits.add(new Outfit(fish.getItem(), ModItems.FISH_SHIRT.get(), "(S)1158"));
        }
        for (var fertilizer : List.of(ModItems.BASIC_FERTILIZER, ModItems.BASIC_RETAINING_SOIL,
                ModItems.SPEED_GRO, ModItems.TREE_FERTILIZER, ModItems.HYPER_SPEED_GRO,
                ModItems.DELUXE_FERTILIZER, ModItems.DELUXE_RETAINING_SOIL)) {
            outfits.add(new Outfit(fertilizer.get(), ModItems.HIGH_WAISTED_SHIRT_BOTTOM.get(), "(S)1174"));
        }
        for (var quality : List.of(ModItems.QUALITY_FERTILIZER, ModItems.QUALITY_RETAINING_SOIL, ModItems.DELUXE_SPEED_GRO)) {
            outfits.add(new Outfit(quality.get(), ModItems.HIGH_WAISTED_SHIRT_TOP.get(), "(S)1175"));
        }
        outfits.add(new Outfit(ModItems.FIBER.get(), ModItems.BASIC_PULLOVER_M.get(), "(S)1176"));
        outfits.add(new Outfit(ModItems.WOOD_NORMAL.get(), ModItems.BASIC_PULLOVER_M.get(), "(S)1176"));
        outfits.add(new Outfit(ModItems.FIBER.get(), ModItems.BASIC_PULLOVER_F.get(), "(S)1177", 1));
        outfits.add(new Outfit(ModItems.WOOD_NORMAL.get(), ModItems.BASIC_PULLOVER_F.get(), "(S)1177", 1));
        for (var ore : List.of(ModItems.COPPER_ORE, ModItems.IRON_ORE, ModItems.GOLD_ORE, ModItems.RADIOACTIVE_ORE)) {
            outfits.add(new Outfit(ore.get(), ModItems.TURTLENECK_SWEATER.get(), "(S)1178"));
        }
        for (Item geode : List.of(ModItems.GEODE.get(), ModItems.OMNI_GEODE.get()))
            outfits.add(new Outfit(ModItems.ORPIMENT.get(), ModItems.SHIRT_WITH_BOW.get(), "(S)1191", 0, p -> crackGeode(h, p, geode, ModItems.ORPIMENT.get())));
        for (Item geode : List.of(ModItems.MAGMA_GEODE.get(), ModItems.OMNI_GEODE.get()))
            outfits.add(new Outfit(ModItems.TIGERSEYE.get(), ModItems.DARK_STRIPED_SHIRT.get(), "(S)1194", 0, p -> crackGeode(h, p, geode, ModItems.TIGERSEYE.get())));
        for (Item geode : List.of(ModItems.GEODE.get(), ModItems.OMNI_GEODE.get()))
            outfits.add(new Outfit(ModItems.SANDSTONE.get(), ModItems.BACKPACK_SHIRT.get(), "(S)1196", 0, p -> crackGeode(h, p, geode, ModItems.SANDSTONE.get())));
        for (Item geode : List.of(ModItems.MAGMA_GEODE.get(), ModItems.OMNI_GEODE.get()))
            outfits.add(new Outfit(ModItems.STAR_SHARDS.get(), ModItems.STAR_SHIRT.get(), "(S)1200", 0, p -> crackGeode(h, p, geode, ModItems.STAR_SHARDS.get())));
        for (Item vegetable : List.of(ModItems.PUMPKIN.get(), ModItems.RED_CABBAGE.get())) {
            outfits.add(new Outfit(vegetable, ModItems.SPORTS_SHIRT.get(), "(S)1209", 0,
                    p -> brewForTailoring(h, p, vegetable, ModItems.JUICE.get())));
        }
        Item bun = FishPondQualifiedItemService.createItemStack("(O)203", 1).getItem();
        outfits.add(new Outfit(bun, ModItems.HEART_SHIRT_1210.get(), "(S)1210", 0, p -> cookFriendshipDish(h, p,
                "shane", 7, "friendshipRecipeShaneStrangeBun", "strange_bun", "(O)203", "(O)246", "(O)722", "(O)308")));
        for (String shadow : List.of("shadow_brute", "shadow_sniper")) {
            outfits.add(new Outfit(bun, ModItems.HEART_SHIRT_1210.get(), "(S)1210", 0, p -> monsterDrop(shadow, 8, bun)));
        }
        for (var breed : List.of(LivestockSpecies.WHITE_CHICKEN, LivestockSpecies.BLUE_CHICKEN, LivestockSpecies.BROWN_CHICKEN)) {
            Item egg = breed == LivestockSpecies.BROWN_CHICKEN ? ModItems.EGG_BROWN.get() : ModItems.EGG_WHITE.get();
            outfits.add(new Outfit(egg, ModItems.PLAIN_OVERALLS.get(), "(S)1216", 0, p -> collectCoopProduct(h, p, breed, egg)));
        }
        for (var breed : List.of(LivestockSpecies.WHITE_COW, LivestockSpecies.BROWN_COW)) {
            var milk = ModItems.LARGE_MILK.get();
            outfits.add(new Outfit(milk, ModItems.SLEEVELESS_OVERALLS.get(), "(S)1217", 0, p -> harvestBarnProduct(h, p, breed, milk)));
        }
        for (var breed : List.of(LivestockSpecies.WHITE_CHICKEN, LivestockSpecies.BLUE_CHICKEN, LivestockSpecies.BROWN_CHICKEN)) {
            Item egg = breed == LivestockSpecies.BROWN_CHICKEN ? ModItems.LARGE_EGG_BROWN.get() : ModItems.LARGE_EGG_WHITE.get();
            outfits.add(new Outfit(egg, ModItems.CARDIGAN.get(), "(S)1218", 0, p -> collectCoopProduct(h, p, breed, egg)));
        }
        Item refinedQuartz = ModItems.REFINED_QUARTZ.get();
        for (var crystal : List.of(ModItems.QUARTZ, ModItems.FIRE_QUARTZ)) {
            outfits.add(new Outfit(refinedQuartz, ModItems.NECKLACE_SHIRT.get(), "(S)1220", 0, p -> {
                var quartz = collectMineral(h, p, crystal.get());
                return smeltForTailoring(h, p, quartz, refinedQuartz, 90, crystal == ModItems.FIRE_QUARTZ ? 3 : 1);
            }));
        }
        for (var junk : List.of(ModItems.BROKEN_CD, ModItems.BROKEN_GLASSES)) {
            outfits.add(new Outfit(refinedQuartz, ModItems.NECKLACE_SHIRT.get(), "(S)1220", 0, p -> {
                var recyclerPos = new BlockPos(4, 2, 4);
                h.setBlock(recyclerPos, ModBlocks.RECYCLING_MACHINE.get());
                var recycler = (com.stardew.craft.blockentity.RecyclingMachineBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(recyclerPos));
                h.assertTrue(recycler.tryInsertWithResult(junk.toStack(), p).inserted() && recycler.applyFairyDust(),
                        "Recycler rejected " + junk.get());
                var output = recycler.harvestOne();
                h.assertTrue(output.is(refinedQuartz), "Expected refined quartz from " + junk.get());
                return output;
            }));
        }
        outfits.add(new Outfit(refinedQuartz, ModItems.NECKLACE_SHIRT.get(), "(S)1220", 0, p -> monsterDrop("ghost", 11, refinedQuartz)));
        record Scroll(Item item, String monster, long seed) {}
        for (var scroll : List.of(new Scroll(ModItems.DWARF_SCROLL_I.get(), "bug", 76),
                new Scroll(ModItems.DWARF_SCROLL_II.get(), "dust_sprite", 2096),
                new Scroll(ModItems.DWARF_SCROLL_III.get(), "lava_bat", 52),
                new Scroll(ModItems.DWARF_SCROLL_IV.get(), "ghost", 1050))) {
            outfits.add(new Outfit(scroll.item(), ModItems.GOLD_TRIMMED_SHIRT.get(), "(S)1222", 0,
                    p -> monsterDrop(scroll.monster(), scroll.seed(), scroll.item())));
        }
        outfits.add(new Outfit(ModItems.GREEN_ALGAE.get(), ModItems.COLLARED_SHIRT.get(), "(S)1248", 0,
                p -> monsterDrop("green_slime", 3, ModItems.GREEN_ALGAE.get())));
        outfits.add(new Outfit(ModItems.WHITE_ALGAE.get(), ModItems.COLLARED_SHIRT.get(), "(S)1248", 0,
                p -> monsterDrop("bug", 38, ModItems.WHITE_ALGAE.get())));
        for (var id : List.of("372", "715", "717", "718", "719", "720", "723")) {
            var fish = FishPondQualifiedItemService.createItemStack("(O)" + id, 1).getItem();
            outfits.add(new Outfit(fish, ModItems.WHITE_COLLAR_SAILOR_SHIRT.get(), "(S)1261", 0, p -> {
                var prior = h.getLevel().getBiome(h.absolutePos(new BlockPos(3, 2, 4))).unwrapKey().orElseThrow();
                try {
                    com.stardew.craft.port.PortGameTests.setBiome(h, net.minecraft.world.level.biome.Biomes.OCEAN);
                    return potCatch(h, p, fish);
                } finally {
                    com.stardew.craft.port.PortGameTests.setBiome(h, prior);
                }
            }));
        }
        for (var shell : java.util.Map.of("718", ModBlocks.FORAGE_COCKLE,
                "719", ModBlocks.FORAGE_MUSSEL, "723", ModBlocks.FORAGE_OYSTER).entrySet()) {
            var fish = FishPondQualifiedItemService.createItemStack("(O)" + shell.getKey(), 1).getItem();
            outfits.add(new Outfit(fish, ModItems.WHITE_COLLAR_SAILOR_SHIRT.get(), "(S)1261", 0,
                    p -> gatherForage(h, p, shell.getValue().get(), "(O)" + shell.getKey())));
        }
        outfits.add(new Outfit(ModItems.TRUFFLE.get(), ModItems.DARK_BANDANA_SHIRT.get(), "(S)1262", 0, p -> digTruffle(h, p)));
        outfits.add(new Outfit(ModItems.TRUFFLE_OIL.get(), ModItems.DARK_BANDANA_SHIRT.get(), "(S)1262", 0,
                p -> pressOil(h, p, digTruffle(h, p), 360, ModItems.TRUFFLE_OIL.get())));
        var highlights = ModItems.DARK_HIGHLIGHT_SHIRT.get();
        var elixir = ModItems.LIFE_ELIXIR.get();
        var garlicOil = ModItems.OIL_OF_GARLIC.get();
        var musk = ModItems.MONSTER_MUSK.get();
        outfits.add(new Outfit(elixir, highlights, "(S)1263", 0, p -> craftCombatPotion(h, p, elixir, 380)));
        outfits.add(new Outfit(garlicOil, highlights, "(S)1263", 0, p -> craftCombatPotion(h, p, garlicOil, 3300)));
        outfits.add(new Outfit(elixir, highlights, "(S)1263", 0, p -> buyDwarfStock(h, p, elixir, 2000)));
        outfits.add(new Outfit(garlicOil, highlights, "(S)1263", 0, p -> buyDwarfStock(h, p, garlicOil, 3000)));
        outfits.add(new Outfit(elixir, highlights, "(S)1263", 0, p -> monsterDrop("iridium_bat", 8, elixir)));
        outfits.add(new Outfit(musk, highlights, "(S)1263", 0, p -> craftWizardMusk(h, p)));
        outfits.add(new Outfit(musk, highlights, "(S)1263", 0, p -> {
            var clock = StardewTimeManager.get();
            int date = clock.getAbsoluteDay();
            // The trade desk opens only at the valley stall on a visiting day, after the first book.
            var valley = java.util.Objects.requireNonNull(h.getLevel().getServer()
                    .getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
            var buyer = net.minecraftforge.common.util.FakePlayerFactory.get(valley, p.getGameProfile());
            var stall = com.stardew.craft.shop.BooksellerEvents.POS;
            buyer.setPos(stall.getX() + .5, stall.getY(), stall.getZ() + 1.5);
            var data = PlayerDataManager.getPlayerData(buyer);
            boolean read = data.hasMailFlag("read_a_book");
            data.addMailFlag("read_a_book");
            try {
                setDate(clock, com.stardew.craft.book.BooksellerSchedule.daysForSeason(h.getLevel(), 1, 0)[0]);
                return barter(h, buyer, "BooksellerTrade", musk, ModItems.SKILL_BOOK_4.toStack());
            } finally {
                setDate(clock, date);
                if (!read) data.removeMailFlag("read_a_book");
            }
        }));
        outfits.add(new Outfit(ModItems.DUCK_EGG.get(), ModItems.GREEN_JACKET_SHIRT.get(), "(S)1270", 0,
                p -> collectCoopProduct(h, p, LivestockSpecies.DUCK, ModItems.DUCK_EGG.get())));
        var pudding = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("604")).getItem();
        outfits.add(new Outfit(pudding, ModItems.SHORT_JACKET.get(), "(S)1271", 0,
                p -> cookTvDish(h, p, "plum_pudding", "(O)604", "(O)406", "(O)406", "(O)246", "(O)245")));
        var dots = ModItems.POLKA_DOT_SHIRT.get();
        outfits.add(new Outfit(ModItems.ROE.get(), dots, "(S)1272", 0, p -> pondRoe(h, p)));
        outfits.add(new Outfit(ModItems.VOID_MAYONNAISE.get(), dots, "(S)1272", 0, p -> {
            var egg = collectCoopProduct(h, p, LivestockSpecies.VOID_CHICKEN, ModItems.VOID_EGG.get());
            return mayonnaise(h, p, egg);
        }));
        outfits.add(new Outfit(ModItems.VOID_MAYONNAISE.get(), dots, "(S)1272", 0, p -> swampMayonnaise(h, p)));
        outfits.add(new Outfit(ModItems.ROE.get(), dots, "(S)1272", 0, p -> roeFromFishingTreasure(h, p)));
        var muffin = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("651")).getItem();
        outfits.add(new Outfit(muffin, ModItems.WHITE_DOT_SHIRT.get(), "(S)1273", 0,
                p -> cookTvDish(h, p, "poppyseed_muffin", "(O)651", "(O)376", "(O)246", "(O)245")));
        var salad = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("609")).getItem();
        outfits.add(new Outfit(salad, ModItems.SILKY_SHIRT.get(), "(S)1277", 0,
                p -> cookTvDish(h, p, "radish_salad", "(O)609", "(O)247", "(O)419", "(O)264")));
        var octopus = ModItems.OCTOPUS.get();
        var blueVest = ModItems.BLUE_BUTTONED_VEST.get();
        outfits.add(new Outfit(octopus, blueVest, "(S)1278", 0, p -> pondCatch(h, p, octopus)));
        for (var water : List.of("Beach", "IslandWest", "Submarine")) {
            outfits.add(new Outfit(octopus, blueVest, "(S)1278", 0, p -> fishFromRod(h, p, water, octopus)));
        }
        var greenVest = ModItems.GREEN_BUTTONED_VEST.get();
        var berry = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("396")).getItem();
        outfits.add(new Outfit(ModItems.RHUBARB.get(), greenVest, "(S)1281", 0,
                p -> growPurchasedSeed(h, p, "OasisShop", ModItems.RHUBARB_SEEDS.get(), 100,
                        ModBlocks.RHUBARB_CROP.get(), ModItems.RHUBARB.get(), 0)));
        outfits.add(new Outfit(berry, greenVest, "(S)1281", 0, p -> gatherForage(h, p, ModBlocks.FORAGE_SPICE_BERRY.get(), "(O)396")));
        outfits.add(new Outfit(berry, greenVest, "(S)1281", 0, p -> harvestWildSeed(h, p,
                ModBlocks.SUMMER_WILD_SEED_CROP.get(), ModBlocks.FORAGE_SPICE_BERRY.get(), "(O)396")));
        var chowder = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("727")).getItem();
        for (String milk : List.of("(O)184", "(O)186", "(O)436", "(O)438")) {
            outfits.add(new Outfit(chowder, ModItems.FRINGED_VEST.get(), "(S)1283", 0, p -> cookFriendshipDish(h, p,
                    "willy", 3, "friendshipRecipeWillyChowder", "chowder", "(O)727", "(O)372", milk)));
        }
        var agedRoe = ModItems.AGED_ROE.get();
        outfits.add(new Outfit(agedRoe, ModItems.GLOBBY_SHIRT.get(), "(S)1284", 0, p ->
                preserveIngredient(h, p, pondRoe(h, p), ModItems.SUNFISH.get(), agedRoe)));
        outfits.add(new Outfit(agedRoe, ModItems.GLOBBY_SHIRT.get(), "(S)1284", 0, p ->
                preserveIngredient(h, p, roeFromFishingTreasure(h, p), ModItems.SUNFISH.get(), agedRoe)));
        // Ocean crab-pot catches and fish with earlier individual recipes have their own products.
        for (var id : List.of("128", "129", "130", "131", "146", "147", "148", "150", "151", "701",
                "705", "708", "267", "836", "837", "838")) {
            var fish = FishPondQualifiedItemService.createItemStack("(O)" + id, 1).getItem();
            outfits.add(new Outfit(fish, ModItems.DYEABLE_SAILOR_SHIRT.get(), "(S)1259"));
        }
        Item diamond = ModItems.DIAMOND.get();
        outfits.add(new Outfit(diamond, ModItems.PENDANT_SHIRT.get(), "(S)1224", 0, p -> mineDrop(2, 0, diamond)));
        outfits.add(new Outfit(diamond, ModItems.PENDANT_SHIRT.get(), "(S)1224", 0, p -> monsterDrop("duggy", 1, diamond)));
        outfits.add(new Outfit(diamond, ModItems.PENDANT_SHIRT.get(), "(S)1224", 0, p -> {
            var seedGem = mineDrop(2, 0, diamond);
            var devicePos = new BlockPos(4, 2, 4);
            h.setBlock(devicePos, ModBlocks.CRYSTALARIUM.get());
            var machine = (com.stardew.craft.blockentity.CrystalariumBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(devicePos));
            h.assertTrue(machine.tryInsert(seedGem, p) && machine.applyFairyDust(), "Crystalarium rejected the mined diamond");
            var copy = machine.harvestOne();
            h.assertTrue(copy.is(diamond) && machine.getInput().is(diamond), "Crystalarium lost its diamond seed");
            return copy;
        }));
        var dyeChecks = new java.util.ArrayList<Runnable>();
        for (var outfit : outfits) {
            var farmer = travellingFarmer(h.getLevel(), "DyedClothing");
            PlayerDataManager.getPlayerData(farmer).setProfile("Tailor", "Cloth", outfit.gender());
            var sewing = new TailoringMenu(1, farmer.getInventory());
            sewing.getSlot(0).set(new ItemStack(ModItems.CLOTH.get()));
            sewing.getSlot(1).set(outfit.obtain() == null ? sewingMaterial(h, farmer, outfit.ingredient())
                    : outfit.obtain().apply(farmer));
            h.assertTrue(sewing.preview().is(outfit.garment()) && sewing.clickMenuButton(farmer, 0),
                    "Wrong seasonal recipe for " + outfit.originalId());
            h.runAfterDelay(31, () -> {
                sewing.broadcastChanges();
                var made = sewing.getCarried();
                var data = PlayerDataManager.getPlayerData(farmer);
                h.assertTrue(made.is(outfit.garment()) && data.hasMailFlag("tailored_" + outfit.originalId())
                        && sewing.getSlot(0).getItem().isEmpty() && sewing.getSlot(1).getItem().isEmpty(),
                        "Craft delivery failed for " + outfit.originalId());
                if (made.is(ModItems.COLLARED_SHIRT.get())) {
                    int expected = outfit.ingredient() == ModItems.WHITE_ALGAE.get() ? 0xffffff : 0x006400;
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == expected,
                            "Spool did not tint the newly sewn collared shirt");
                }
                if (made.is(ModItems.FLANNEL_SHIRT.get()) || made.is(ModItems.FAKE_MUSCLES_SHIRT.get())) {
                    int expected = made.is(ModItems.FLANNEL_SHIRT.get()) ? 0x824925 : 0xB8860B;
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == expected,
                            "New shirt lost the dye from its initial spool");
                }
                if (made.is(ModItems.SHIRT_WITH_BOW.get()) || made.is(ModItems.DARK_STRIPED_SHIRT.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0xff8000,
                            "Orange mineral did not tint the freshly sewn shirt");
                }
                if (made.is(ModItems.PLAIN_OVERALLS.get()) || made.is(ModItems.SLEEVELESS_OVERALLS.get()) || made.is(ModItems.CARDIGAN.get())
                        || made.is(ModItems.PENDANT_SHIRT.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0xffffff,
                            "White spools must color freshly sewn clothing white");
                }
                if (made.is(ModItems.GOLD_TRIMMED_SHIRT.get())) {
                    int color = java.util.Map.of(ModItems.DWARF_SCROLL_I.get(), 0xdc0000, ModItems.DWARF_SCROLL_II.get(), 0x0a8f00,
                            ModItems.DWARF_SCROLL_III.get(), 0x2e55b7, ModItems.DWARF_SCROLL_IV.get(), 0xffe600).get(outfit.ingredient());
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == color,
                            "The colored scroll did not dye the jersey " + outfit.ingredient());
                }
                if (made.is(ModItems.NECKLACE_SHIRT.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0x690fff,
                            "The refined quartz did not dye the jersey iridium purple");
                }
                if (made.is(ModItems.SPORTS_SHIRT.get())) {
                    int expected = outfit.ingredient() == ModItems.PUMPKIN.get() ? 0xff8000 : 0x7329b5;
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == expected,
                            "The sleeve dye lost its vegetable juice color");
                }
                if (made.is(ModItems.HEART_SHIRT_1210.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0xffa3ba,
                            "The strange bun did not dye the new heart pink");
                }
                if (made.is(ModItems.STAR_SHIRT.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0xffa3ba,
                            "Star shards did not dye the star pink");
                }
                if (made.is(ModItems.BACKPACK_SHIRT.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0xffdead,
                            "Sandstone did not color the jersey sand");
                }
                if (made.is(ModItems.SHIRT_AND_TIE.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xFFFFFF) == 0xDC0000,
                            "Fresh tie did not inherit the full red of bruschetta");
                }
                if (made.is(ModItems.COWBOY_PONCHO.get())) {
                    h.assertTrue((com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor.getOrDefault(made, 0) & 0xffffff) == 0x824925,
                            "Poncho did not retain the spur dye");
                }
                sewing.setCarried(ItemStack.EMPTY);
                sewing.getSlot(0).set(made);
                sewing.getSlot(1).set(new ItemStack(ModItems.BLUEBERRY.get()));
                // A blue fish can already give the shirt the exact blueberry shade.
                if (ItemStack.isSameItemSameTags(sewing.preview(), made)) {
                    sewing.getSlot(1).set(ModItems.RUBY.toStack());
                }
                var dyed = sewing.preview().copy();
                if (dyed.is(ModItems.BLUE_BUTTONED_VEST.get()) || dyed.is(ModItems.SILKY_SHIRT.get()) || dyed.is(ModItems.GREEN_JACKET_SHIRT.get())
                        || dyed.is(ModItems.POLKA_DOT_SHIRT.get()) || dyed.is(ModItems.WHITE_DOT_SHIRT.get()) || dyed.is(ModItems.SHORT_JACKET.get())
                        || dyed.is(ModItems.DARK_HIGHLIGHT_SHIRT.get()) || dyed.is(ModItems.WHITE_COLLAR_SAILOR_SHIRT.get()) || dyed.is(ModItems.DARK_BANDANA_SHIRT.get())
                        || dyed.is(ModItems.DYEABLE_SAILOR_SHIRT.get()) || dyed.is(ModItems.COLLARED_SHIRT.get()) || dyed.is(ModItems.DARK_STRIPED_SHIRT.get()) || dyed.is(ModItems.BACKPACK_SHIRT.get()) || dyed.is(ModItems.STAR_SHIRT.get())
                        || dyed.is(ModItems.SPORTS_SHIRT.get()) || dyed.is(ModItems.HEART_SHIRT_1210.get()) || dyed.is(ModItems.PLAIN_OVERALLS.get())
                        || dyed.is(ModItems.SLEEVELESS_OVERALLS.get()) || dyed.is(ModItems.CARDIGAN.get()) || dyed.is(ModItems.NECKLACE_SHIRT.get())
                        || dyed.is(ModItems.FRINGED_VEST.get()) || dyed.is(ModItems.GOLD_TRIMMED_SHIRT.get()) || dyed.is(ModItems.PENDANT_SHIRT.get())) {
                    var shirt = (com.stardew.craft.item.cosmetic.StardewShirtItem) dyed.getItem();
                    h.assertTrue(shirt.dyeMask() != null && shirt.itemLayerColor(dyed, 0) == 0xffffffff
                            && shirt.itemLayerColor(dyed, 1) == shirt.fabricColor(dyed), "Dye affected the fixed part of a layered garment");
                }
                if (dyed.is(ModItems.COWBOY_PONCHO.get())) {
                    var poncho = (com.stardew.craft.item.cosmetic.StardewShirtItem) dyed.getItem();
                    h.assertTrue(poncho.fabricColor(dyed) == 0xffffffff && poncho.itemLayerColor(dyed, 0) == 0xffffffff,
                            "The empty poncho dye layer recolored its woven pattern");
                }
                h.assertTrue(!ItemStack.isSameItemSameTags(dyed, made) && sewing.clickMenuButton(farmer, 0),
                        "Dyeing failed for " + outfit.originalId());
                dyeChecks.add(() -> {
                    sewing.broadcastChanges();
                    h.assertTrue(ItemStack.isSameItemSameTags(dyed, sewing.getCarried())
                            && com.stardew.craft.network.payload.EquipmentActionPayload.tryQuickEquip(farmer, sewing.getCarried()),
                            "Dyed garment failed quick equip");
                    var registry = h.getLevel().registryAccess();
                    var loaded = com.stardew.craft.player.PlayerStardewData.fromNBT(data.toNBT(registry), farmer.getUUID(), registry);
                    var slot = ((StardewCosmeticItem) dyed.getItem()).getCosmeticSlot();
                    h.assertTrue(ItemStack.isSameItemSameTags(dyed, slot.equipped(loaded)),
                            "Lost equipped garment on reload");
                    h.assertTrue(cabinet.addFromInventory(slot.equipped(loaded)), "Wardrobe rejected garment");
                    slot.equip(data, ItemStack.EMPTY);
                });
            });
        }
        h.runAfterDelay(62, () -> dyeChecks.forEach(Runnable::run));
        h.runAfterDelay(65, () -> {
            var registry = h.getLevel().registryAccess();
            var restored = new com.stardew.craft.blockentity.WardrobeBlockEntity(cabinet.getBlockPos(), cabinet.getBlockState());
            restored.load(cabinet.saveWithFullMetadata());
            h.assertTrue(restored.itemCount() == outfits.size(), "Lost wardrobe contents");
            for (var expected : cabinet.itemsView()) {
                h.assertTrue(ItemStack.isSameItemSameTags(expected, restored.removeAt(0)), "Lost stored dye");
            }
            h.succeed();
        });
    }

    private static ItemStack pondCatch(GameTestHelper h, FakePlayer farmer, Item fish) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 1, 4));
        var world = com.stardew.craft.fishpond.data.FishPondWorldData.get(level);
        var id = world.createOrUpdatePondAtManager(level, farmer.getUUID(), pos.north(), pos.west(), java.util.Set.of(),
                java.util.Set.of(pos.asLong()), pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
        var pond = world.getPond(id).orElseThrow();
        try {
            var stock = new ItemStack(fish);
            FishPondHusbandry.offer(level, pond, stock, farmer, 1);
            h.assertTrue(stock.isEmpty() && pond.currentPopulation() == 1, "Could not stock pond with " + fish);
            for (int day = 1; day <= 30 && pond.currentPopulation() < 2; day++) {
                FishPondHusbandry.applySingleDay(level, world, pond, day);
                if (pond.neededItemCount() > 0) {
                    var request = FishPondQualifiedItemService.createItemStack(pond.neededItemId(), pond.neededItemCount());
                    FishPondHusbandry.offer(level, pond, request, farmer, request.getCount());
                }
            }
            h.assertTrue(pond.currentPopulation() == 2, "Stocked fish did not reproduce: " + fish);
            var caught = FishPondHusbandry.pullFishForFishingRod(level, pos);
            h.assertTrue(caught.is(fish) && pond.currentPopulation() == 1, "Rod did not pull the new fish");
            return caught;
        } finally {
            world.removePond(id);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fallRiverSalmonMakeFadedDenim(GameTestHelper h) {
        var shirt = ModItems.FADED_DENIM_SHIRT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1279", shirt, p -> pondCatch(h, p, ModItems.SALMON.get())),
                new FixedOutfit("(S)1279", shirt, p -> riverSalmon(h, p, "pelican_town_river")),
                new FixedOutfit("(S)1279", shirt, p -> riverSalmon(h, p, "forest_river"))));
    }

    private static ItemStack riverSalmon(GameTestHelper h, FakePlayer farmer, String biome) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), hour = clock.getCurrentTime();
        var level = h.getLevel();
        var tile = h.absolutePos(new BlockPos(3, 2, 4));
        var previous = level.getBiome(tile).unwrapKey().orElseThrow();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            setDate(clock, 57);
            clock.setCurrentTime(9 * 60);
            com.stardew.craft.port.PortGameTests.setBiome(h, net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                    new ResourceLocation("stardewcraft", biome)));
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(tile));
            farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.IRIDIUM_ROD.toStack());
            PlayerDataManager.getPlayerData(farmer).addFishCatchCount("stardewcraft:sunfish", 1);
            var rng = RandomSource.create(139);
            for (int cast = 0; cast < 256; cast++) {
                var caught = com.stardew.craft.fishing.data.FishingDataManager.get().selectFish(farmer, level, tile, 5, rng);
                if (caught.isPresent() && caught.get().stack().is(ModItems.SALMON.get())) return caught.get().stack();
            }
            throw new AssertionError("No autumn salmon in " + biome);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            com.stardew.craft.port.PortGameTests.setBiome(h, previous);
            setDate(clock, date);
            clock.setCurrentTime(hour);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 40)
    public static void randomlyFoundRedVestCanBeDyedAndStored(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "RedVest"));
        com.stardew.craft.player.PlayerStardewDataAPI.setDailyLuckForToday(farmer, 0.1);
        var loot = com.stardew.craft.item.tool.PanItem.rollLoot(new BlockPos(2, 0, 2), 3, farmer, 205011, 4, ModItems.IRIDIUM_PAN.toStack());
        var item = (com.stardew.craft.item.cosmetic.StardewShirtItem) ModItems.RED_BUTTONED_VEST.get();
        var vest = loot.stream().filter(s -> s.is(item)).findFirst().orElseThrow();
        var sewing = new TailoringMenu(1, farmer.getInventory());
        sewing.getSlot(0).set(vest);
        sewing.getSlot(1).set(ModItems.BLUEBERRY.toStack());
        var dyed = sewing.preview().copy();
        h.assertTrue(dyed.is(item) && item.fabricColor(dyed) != item.fabricColor(vest) && item.itemLayerColor(dyed, 0) == 0xffffffff
                && item.itemLayerColor(dyed, 1) == item.fabricColor(dyed) && sewing.clickMenuButton(farmer, 0), "Red vest sleeve dye failed");
        h.runAfterDelay(31, () -> {
            sewing.broadcastChanges();
            var output = sewing.getCarried();
            h.assertTrue(ItemStack.isSameItemSameTags(output, dyed) && EquipmentActionPayload.tryQuickEquip(farmer, output),
                    "Could not wear dyed red vest");
            var pos = h.absolutePos(new BlockPos(2, 2, 2));
            var state = ModBlocks.OAK_WARDROBE.get().defaultBlockState();
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, state);
            var data = PlayerDataManager.getPlayerData(farmer);
            h.assertTrue(cabinet.addFromInventory(item.getCosmeticSlot().equipped(data)), "Could not store red vest");
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, state);
            var registry = h.getLevel().registryAccess();
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(ItemStack.isSameItemSameTags(dyed, reopened.removeAt(0)), "Lost red vest sleeve dye on reload");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void summerTomatoesMakeTheSleevelessTomatoShirt(GameTestHelper h) {
        var tomato = ModItems.TOMATO.get();
        var shirt = ModItems.TOMATO_SHIRT.get();
        var crop = ModBlocks.TOMATO_CROP.get();
        var seed = ModItems.TOMATO_SEEDS.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1282", shirt, p -> growPurchasedSeed(h, p, "SeedShop", seed, 50, crop, tomato, 1)),
                new FixedOutfit("(S)1282", shirt, p -> growPurchasedSeed(h, p, "JojaMart", seed, 62, crop, tomato, 1)),
                new FixedOutfit("(S)1282", shirt, p -> {
                    PlayerDataManager.getPlayerData(p).addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.JOJA_MEMBER);
                    return growPurchasedSeed(h, p, "JojaMart", seed, 50, crop, tomato, 1);
                })));
    }

    private static ItemStack growPurchasedSeed(GameTestHelper h, FakePlayer player, String shop, Item seed, int price,
                                                net.minecraft.world.level.block.Block crop, Item harvest, int season) {
        return growPurchasedSeed(h, player, () -> buyStock(h, player, shop, seed, price), crop, harvest, season);
    }

    private static ItemStack growPurchasedSeed(GameTestHelper h, FakePlayer player, java.util.function.Supplier<ItemStack> purchase,
                                                net.minecraft.world.level.block.Block crop, Item harvest, int season) {
        var clock = StardewTimeManager.get();
        int previous = clock.getCurrentSeason();
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 2, 5));
        var soil = root.below();
        var oldSoil = level.getBlockState(soil);
        var growth = com.stardew.craft.manager.CropGrowthManager.get(level);
        h.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(root.above()), "Seed plot is occupied");
        try {
            clock.setCurrentSeason(season);
            var bought = purchase.get();
            var seed = bought.getItem();
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, bought);
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root));
            level.setBlockAndUpdate(soil, ModBlocks.FARMLAND.get().defaultBlockState());
            var hit = new net.minecraft.world.phys.BlockHitResult(soil.getCenter(), Direction.UP, soil, false);
            bought.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
            h.assertTrue(bought.isEmpty() && level.getBlockState(root).is(crop), "Could not plant purchased " + seed);
            try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
                var plant = (com.stardew.craft.block.crop.StardewCropBlock) crop;
                for (int day = 0; day < 28 && !plant.isReadyForFarmComputer(valley.level, root, level.getBlockState(root)); day++) {
                    plant.growCropOneDay(valley.level, root, level.getBlockState(root), true, growth.getOrCreateState(level, root));
                }
                h.assertTrue(plant.tryHarvestByHand(level, root, level.getBlockState(root), player), "Daily growth did not yield " + harvest);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(root).inflate(2), e -> e.getItem().is(harvest));
            h.assertTrue(!drops.isEmpty(), "Harvest drop missing");
            var cropStack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copyWithCount(1);
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            return cropStack;
        } finally {
            if (level.getBlockState(root.above()).is(crop)) level.removeBlock(root.above(), false);
            level.removeBlock(root, false);
            level.setBlockAndUpdate(soil, oldSoil);
            growth.removeCrop(level, root);
            clock.setCurrentSeason(previous);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void firstEggHuntVictoryUnlocksTheStrawHatShop(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var player = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "HatWinner"));
            com.stardew.craft.money.SharedMoneyService.addMoney(player, 15000);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, player).stream()
                    .noneMatch(e -> e.itemId().equals("stardewcraft:straw_hat")), "Straw hat unlocked before first win");
            GameplayAccessibilityGameTests.claimPendingEggPrize(player, 1);
            h.assertTrue(player.getInventory().removeItem(0, 1).is(ModItems.STRAW_HAT.get()), "Pending first prize did not give a straw hat");
            var counter = new BlockPos(-145, 65, 130);
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(player, counter), "Hat mouse did not open");
            var hat = buyStock(h, player, "HatMouse", ModItems.STRAW_HAT.get(), 1000);
            h.assertTrue(EquipmentActionPayload.tryQuickEquip(player, hat), "Could not equip repurchased straw hat");
            GameplayAccessibilityGameTests.claimPendingEggPrize(player, 2);
            h.assertTrue(player.getInventory().countItem(ModItems.PRIZE_TICKET.get()) == 1, "Repeat egg hunt win should give a ticket");
        }
        h.succeed();
    }

    private static FakePlayer travellingFarmer(ServerLevel level, String name) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), name)) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(2, getInventory(), this);
                return java.util.OptionalInt.of(2);
            }

            @Override
            public void teleportTo(ServerLevel target, double x, double y, double z, float yaw, float pitch) {
                setServerLevel(target);
                setPos(x, y, z);
                setYRot(yaw);
                setXRot(pitch);
            }
        };
    }

    private static ItemStack fishFromRod(GameTestHelper h, FakePlayer farmer, String water, Item expected) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), hour = clock.getCurrentTime();
        var local = h.absolutePos(new BlockPos(3, 2, 4));
        var tickClock = (net.minecraft.world.level.storage.ServerLevelData)h.getLevel().getServer().overworld().getLevelData();
        long initialTick = tickClock.getGameTime();
        var previous = h.getLevel().getBiome(local).unwrapKey().orElseThrow();
        boolean desert = water.equals("calico_desert");
        var desertLevel = desert ? java.util.Objects.requireNonNull(farmer.server.getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)) : null;
        boolean localBiome = !desert && !water.equals("Submarine") && !water.equals("IslandWest");
        var storage = farmer.server.overworld().getDataStorage();
        var prior = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var fishingLevel = desert ? desertLevel : valley.level;
            var tile = switch (water) {
                case "calico_desert" -> new BlockPos(-248, 63, -191); // Northern desert pond in the shipped valley.
                case "IslandWest" -> new BlockPos(90, 60, 1919);
                case "Submarine" -> com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.POOL_MIN.offset(4, 0, 2);
                default -> local;
            };
            if (desert) h.assertTrue(fishingLevel.getFluidState(tile).is(net.minecraft.tags.FluidTags.WATER)
                    && fishingLevel.getBiome(tile).is(net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.BIOME, new ResourceLocation("stardewcraft", "calico_desert"))),
                    "Missing the authored northern Calico pond");
            if (localBiome) com.stardew.craft.port.PortGameTests.setBiome(h, water.equals("Beach") ? net.minecraft.world.level.biome.Biomes.OCEAN :
                    net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                            new ResourceLocation("stardewcraft", water)));
            if (water.equals("IslandWest")) h.assertTrue("IslandWest".equals(com.stardew.craft.gingerisland.IslandClimate
                    .authoredCoast(valley.level, tile)), "Not an island west fishing tile");
            setDate(clock, water.equals("Beach") ? 29 : 99);
            clock.setCurrentTime(water.equals("Submarine") ? 19 * 60 : 8 * 60);
            if (water.equals("Submarine")) {
                storage.set("stardew_festival_world", new com.stardew.craft.festival.FestivalWorldData());
                var world = com.stardew.craft.festival.FestivalWorldData.get(valley.level);
                var definition = com.stardew.craft.festival.FestivalRegistry.get("NightMarket").orElseThrow();
                world.getOrCreateOverlayState(definition.mapOverlayId()).begin(definition.id(), 1, 3, 15,
                        com.stardew.craft.festival.FestivalMapOverlayPhase.APPLIED);
                world.getOrCreateSession(definition, 1, 3, 15).setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.ENTRANCE_BOTTOM_POS.south()));
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 1000);
                com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.crossed(farmer, true);
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(farmer) == 1000, "Boarding charged before captain");
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.CAPTAIN_POS.east()));
                com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.openCaptain(farmer);
                com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.handleQuestionResponse(farmer, "yes");
                var session = world.getSession(definition.id()).orElseThrow();
                h.assertTrue(!session.submarine().canFish(valley.level.getGameTime()), "Pool opened while descending");
                // This test exercises the tailoring ingredient roll; voyage timing is tested separately.
                tickClock.setGameTime(initialTick + 500);
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(farmer) == 0, "Submarine fare was not collected");
                h.assertTrue(com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.isInsideSubmarineBounds(farmer.blockPosition()),
                        "Paid submarine tour did not reach its fishing room");
            } else {
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(tile));
            }
            farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.IRIDIUM_ROD.toStack());
            var data = PlayerDataManager.getPlayerData(farmer);
            data.addFishCatchCount("stardewcraft:sunfish", 1);
            data.addExperience(com.stardew.craft.player.SkillType.FISHING, 5000);
            var random = RandomSource.create(149);
            for (int cast = 0; cast < 1024; cast++) {
                var selection = com.stardew.craft.fishing.data.FishingDataManager.get()
                        .selectFish(farmer, fishingLevel, tile, 5, random);
                if (selection.isPresent() && selection.get().stack().is(expected)) return selection.get().stack();
            }
            throw new AssertionError("Rod did not yield " + expected + " in " + water);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            if (localBiome) com.stardew.craft.port.PortGameTests.setBiome(h, previous);
            if (water.equals("Submarine")) {
                storage.set("stardew_festival_world", prior);
                tickClock.setGameTime(initialTick);
            }
            setDate(clock, date);
            clock.setCurrentTime(hour);
        }
    }

    private static ItemStack roeFromFishingTreasure(GameTestHelper h, FakePlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        data.addExperience(com.stardew.craft.player.SkillType.FISHING, 4000);
        var loot = new java.util.ArrayList<ItemStack>();
        var random = RandomSource.create(812);
        for (int chest = 0; chest < 256 && loot.isEmpty(); chest++) {
            com.stardew.craft.book.BookAcquisitionService.recordFishingTreasureAndMaybeAddRoeBook(farmer, loot, random);
        }
        h.assertTrue(loot.size() == 1 && com.stardew.craft.port.PortJava.getFirst(loot).is(ModItems.BOOK_ROE.get()), "Fishing chests did not yield Jewels of the Sea");
        var book = loot.remove(0);
        book.finishUsingItem(h.getLevel(), farmer);
        for (int chest = 0; chest < 128 && loot.isEmpty(); chest++) {
            com.stardew.craft.book.BookPowerEffects.tryAddRoeTreasure(data, loot, ModItems.SUNFISH.toStack(), random);
        }
        h.assertTrue(loot.size() == 1 && com.stardew.craft.port.PortJava.getFirst(loot).is(ModItems.ROE.get()), "Book did not yield sunfish roe");
        return com.stardew.craft.port.PortJava.getFirst(loot);
    }

    private static ItemStack pondRoe(GameTestHelper h, FakePlayer farmer) {
        return collectPondOutput(h, farmer, ModItems.SUNFISH.get(), ModItems.ROE.get());
    }

    private static ItemStack collectPondOutput(GameTestHelper h, FakePlayer farmer, Item fish, Item product) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 1, 4));
        var world = com.stardew.craft.fishpond.data.FishPondWorldData.get(level);
        var bucket = pos.west();
        var id = world.createOrUpdatePondAtManager(level, farmer.getUUID(), pos.north(), bucket, java.util.Set.of(),
                java.util.Set.of(pos.asLong()), pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
        var pond = world.getPond(id).orElseThrow();
        try {
            var stock = new ItemStack(fish);
            FishPondHusbandry.offer(level, pond, stock, farmer, 1);
            h.assertTrue(stock.isEmpty(), "Could not stock " + fish);
            int limit = product == ModItems.PEARL.get() || fish == ModItems.STINGRAY.get() ? 730 : 100;
            for (int day = 1; day <= limit; day++) {
                FishPondHusbandry.applySingleDay(level, world, pond, day);
                if (!pond.hasCompletedRequest() && pond.neededItemCount() > 0) {
                    var payment = FishPondQualifiedItemService.createItemStack(pond.neededItemId(), pond.neededItemCount());
                    FishPondHusbandry.offer(level, pond, payment, farmer, payment.getCount());
                }
                if (FishPondHusbandry.createOutputStack(pond).is(product)) {
                    h.assertTrue(FishPondHusbandry.collectOutputAtBucket(level, bucket, farmer)
                            == FishPondHusbandry.OutputCollectResult.COLLECTED, "Bucket did not hand over " + product);
                    return farmer.getInventory().removeItem(0, 1);
                }
            }
            throw new AssertionError("No pond output appeared for " + fish);
        } finally {
            world.removePond(id);
        }
    }

    private static ItemStack swampMayonnaise(GameTestHelper h, FakePlayer farmer) {
        var level = h.getLevel();
        var tile = h.absolutePos(new BlockPos(3, 2, 4));
        var previous = level.getBiome(tile).unwrapKey().orElseThrow();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            com.stardew.craft.port.PortGameTests.setBiome(h, net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                    new ResourceLocation("stardewcraft", "witch_swamp")));
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(tile));
            farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.IRIDIUM_ROD.toStack());
            PlayerDataManager.getPlayerData(farmer).addFishCatchCount("stardewcraft:sunfish", 1);
            var rng = RandomSource.create(308);
            for (int cast = 0; cast < 128; cast++) {
                var caught = com.stardew.craft.fishing.data.FishingDataManager.get().selectFish(farmer, level, tile, 4, rng);
                if (caught.isPresent() && caught.get().stack().is(ModItems.VOID_MAYONNAISE.get())) return caught.get().stack();
            }
            throw new AssertionError("Swamp rod selection did not yield void mayonnaise");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            com.stardew.craft.port.PortGameTests.setBiome(h, previous);
        }
    }

    private static ItemStack harvestRipeCrop(GameTestHelper h, FakePlayer farmer,
                                              net.minecraft.world.level.block.Block crop, Item product, int season) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(5, 2, 5));
        var oldSoil = level.getBlockState(pos.below());
        h.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()), "Crop fixture needs clear space");
        var plant = (com.stardew.craft.block.crop.StardewCropBlock) crop;
        var growth = com.stardew.craft.manager.CropGrowthManager.get(level);
        var clock = StardewTimeManager.get();
        int oldSeason = clock.getCurrentSeason();
        try {
            clock.setCurrentSeason(season);
            farmer.setPos(pos.getCenter());
            level.setBlockAndUpdate(pos.below(), ModBlocks.FARMLAND.get().defaultBlockState());
            h.assertTrue(com.stardew.craft.farming.CropPlanting.place(level, pos, plant.defaultBlockState()),
                    "Could not plant " + product + " above " + level.getBlockState(pos.below())
                            + " in " + level.getBlockState(pos) + " / " + level.getBlockState(pos.above()));
            var state = growth.getOrCreateState(level, pos);
            // The GameTest server has no farm dimension or overnight clock. Start at harvest day.
            state.sourcePhases = true;
            state.sourcePhaseVersion = 1;
            state.phase = plant.getPhaseDaysForDisplay().length;
            state.regrowing = false;
            var ripe = level.getBlockState(pos).setValue(com.stardew.craft.block.crop.StardewCropBlock.AGE, 3);
            level.setBlock(pos, ripe, 2);
            plant.syncVisualStage(level, pos, state);
            var harvestState = level.getBlockState(pos);
            boolean harvestedCrop = plant.requiresScytheHarvest()
                    ? plant.tryHarvestByTool(level, pos, harvestState, farmer, false)
                    : plant.tryHarvestByHand(level, pos, harvestState, farmer);
            h.assertTrue(harvestedCrop, "Could not harvest " + product + " at " + harvestState);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(2), drop -> drop.getItem().is(product));
            h.assertTrue(!drops.isEmpty(), "Mature crop did not give " + product);
            var harvested = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copyWithCount(1);
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            return harvested;
        } finally {
            clock.setCurrentSeason(oldSeason);
            if (level.getBlockState(pos.above()).is(crop)) level.removeBlock(pos.above(), false);
            level.removeBlock(pos, false);
            growth.removeCrop(level, pos);
            level.setBlockAndUpdate(pos.below(), oldSoil);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void brewedTeaAndArtifactTrovesMakeFixedShirts(GameTestHelper h) {
        var shirt = ModItems.TRINKET_SHIRT.get();
        var trove = ModItems.ARTIFACT_TROVE.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1287", ModItems.TEA_SHIRT.get(), p -> {
                    var leaves = harvestTea(h, p, h.absolutePos(new BlockPos(5, 2, 5)));
                    return timedBrew(h, p, leaves, ModItems.GREEN_TEA.get(), 180);
                }),
                new FixedOutfit("(S)1288", shirt, p -> {
                    var level = h.getLevel();
                    var pos = h.absolutePos(new BlockPos(3, 2, 3));
                    var dog = com.stardew.craft.entity.ModEntities.PET.get().create(level);
                    var pet = new com.stardew.craft.pet.PetRecord(UUID.randomUUID(), p.getUUID(),
                            com.stardew.craft.pet.PetVariant.DOG0, "Trove", 1);
                    pet.friendship(1000);
                    dog.setPos(pos.getCenter());
                    for (int visit = 1; visit <= 256; visit++) {
                        pet.timesPet = visit;
                        dog.getRandom().setSeed(5189);
                        com.stardew.craft.pet.PetGifts.give(p, dog, pet);
                        if (!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                new net.minecraft.world.phys.AABB(pos).inflate(1), e -> e.getItem().is(trove)).isEmpty())
                            return takeMaterialDrop(h, pos, trove, 1);
                    }
                    throw new AssertionError("Max-friendship dog never gifted the trove");
                }),
                new FixedOutfit("(S)1288", shirt, p -> desertBarter(h, p, trove, ModItems.OMNI_GEODE.toStack(5))),
                new FixedOutfit("(S)1288", shirt, p -> {
                    var random = RandomSource.create(1288);
                    for (int chest = 0; chest < 512; chest++) {
                        var reward = com.stardew.craft.mining.SkullCavernTreasurePool.roll(random, p);
                        if (reward.is(trove)) {
                            h.assertTrue(reward.getCount() == 5, "Wrong cavern treasure stack");
                            return reward.copyWithCount(1);
                        }
                    }
                    throw new AssertionError("Cavern treasure never awarded troves");
                }),
                new FixedOutfit("(S)1288", shirt, p -> {
                    PlayerDataManager.getPlayerData(p).addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT);
                    var skull = com.stardew.craft.entity.ModEntities.HAUNTED_SKULL.get().create(h.getLevel());
                    var random = RandomSource.create(275);
                    for (int roll = 0; roll < 1024; roll++) {
                        for (var drop : com.stardew.craft.monster.MonsterExtraLoot.roll(skull, p, random)) {
                            if (drop.is(trove)) return drop;
                        }
                    }
                    throw new AssertionError("Vault completion did not unlock troves from haunted skulls");
                }),
                new FixedOutfit("(S)1288", shirt, p -> digIslandArtifact(h, p, trove)),
                new FixedOutfit("(S)1288", shirt, p -> {
                    var data = PlayerDataManager.getPlayerData(p);
                    for (int level = 29; level <= 29 + 9 * 32; level += 9) {
                        var prize = com.stardew.craft.shop.PrizeTicketRewardService.getNextAvailableReward(p, level).orElseThrow();
                        if (!prize.stack().is(trove)) continue;
                        data.setTicketPrizesClaimed(level);
                        p.getInventory().add(ModItems.PRIZE_TICKET.toStack());
                        com.stardew.craft.shop.PrizeTicketRewardService.handlePrizeTicketClaim(p);
                        h.assertTrue(p.getInventory().countItem(trove) == 5 && p.getInventory().countItem(ModItems.PRIZE_TICKET.get()) == 0,
                                "Ticket claim did not deliver five troves");
                        return p.getInventory().removeItem(p.getInventory().findSlotMatchingItem(new ItemStack(trove)), 1);
                    }
                    throw new AssertionError("Ticket preview never offered troves");
                })));
    }

    private static ItemStack harvestTea(GameTestHelper h, FakePlayer farmer, BlockPos pos) {
        var level = h.getLevel();
        var clock = StardewTimeManager.get();
        int oldDay = clock.getCurrentDay(), oldSeason = clock.getCurrentSeason();
        var oldSoil = level.getBlockState(pos.below());
        var manager = com.stardew.craft.manager.TeaBushManager.get(level);
        try {
            clock.setCurrentSeason(0);
            clock.setCurrentDay(1);
            level.setBlockAndUpdate(pos.below(), ModBlocks.DIRT.get().defaultBlockState());
            var bush = (com.stardew.craft.block.nature.TeaBushBlock) ModBlocks.TEA_BUSH.get();
            var sapling = ModItems.TEA_SAPLING.toStack();
            var hit = new net.minecraft.world.phys.BlockHitResult(pos.below().getCenter(), Direction.UP, pos.below(), false);
            // Stage a planted bush in the public test plot. Public players may harvest its leaves.
            var context = new net.minecraft.world.item.context.UseOnContext(level, null,
                    net.minecraft.world.InteractionHand.MAIN_HAND, sapling, hit);
            h.assertTrue(sapling.useOn(context).consumesAction() && sapling.isEmpty(), "Could not plant tea sapling");
            clock.setCurrentDay(22);
            manager.synchronize(level, pos);
            h.assertTrue(bush.interact(farmer, level, pos) && !manager.isReadyForHarvest(level, pos),
                    "Mature tea bush did not yield on day 22");
            return takeMaterialDrop(h, pos, ModItems.TEA_LEAVES.get(), 1);
        } finally {
            manager.remove(level, pos);
            level.removeBlock(pos.above(), false);
            level.removeBlock(pos, false);
            level.setBlockAndUpdate(pos.below(), oldSoil);
            clock.setCurrentDay(oldDay);
            clock.setCurrentSeason(oldSeason);
        }
    }

    private static ItemStack sewingMaterial(GameTestHelper h, FakePlayer farmer, Item item) {
        if (item == VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("618")).getItem()) {
            return cookTvDish(h, farmer, "bruschetta", "(O)618", "(O)216", "(O)247", "(O)256");
        }
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 4, 4));
        for (var forage : java.util.Map.of("(O)394", ModBlocks.FORAGE_RAINBOW_SHELL, "(O)90", ModBlocks.FORAGE_CACTUS_FRUIT,
                "(O)392", ModBlocks.FORAGE_NAUTILUS_SHELL, "(O)393", ModBlocks.FORAGE_CORAL, "(O)397", ModBlocks.FORAGE_SEA_URCHIN).entrySet()) {
            if (item == FishPondQualifiedItemService.createItemStack(forage.getKey(), 1).getItem()) {
                return gatherForage(h, farmer, forage.getValue().get(), forage.getKey());
            }
        }
        // Tiger trout are sterile. The cat's forest-river gift uses the original seasonal catch pool.
        if (item == ModItems.TIGER_TROUT.get()) {
            var clock = StardewTimeManager.get();
            int season = clock.getCurrentSeason(), minute = clock.getCurrentTime();
            try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
                clock.setCurrentSeason(2);
                clock.setCurrentTime(600);
                var random = RandomSource.create(699);
                for (int i = 0; i < 300; i++) {
                    var gift = com.stardew.craft.fishing.data.FishingDataManager.get().selectPetGift(farmer, valley.level, "Forest", random);
                    if (gift.is(item)) return gift;
                }
                throw new AssertionError("Autumn forest gift pool did not yield tiger trout");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            } finally {
                clock.setCurrentSeason(season);
                clock.setCurrentTime(minute);
            }
        }
        var object = VanillaObjectCatalog.resolve(new ItemStack(item));
        if (object != null && object.category() == -4) return pondCatch(h, farmer, item);
        if (object != null && "419".equals(object.key())) return buyStock(h, farmer, "SeedShop", item, 200);
        if (item == ModItems.ENERGY_TONIC.get() || item == ModItems.MUSCLE_REMEDY.get()) {
            return buyStock(h, farmer, "Hospital", item, 1000);
        }
        if (item == ModItems.QUALITY_FERTILIZER.get() || item == ModItems.QUALITY_RETAINING_SOIL.get() || item == ModItems.DELUXE_SPEED_GRO.get()) {
            var clock = StardewTimeManager.get();
            int year = clock.getCurrentYear();
            try {
                clock.setCurrentYear(2);
                return buyStock(h, farmer, "SeedShop", item, 150);
            } finally {
                clock.setCurrentYear(year);
            }
        }
        if (item == ModItems.COPPER_ORE.get()) return collectMinedOre(h, farmer, "751", 3, item, 1);
        if (item == ModItems.IRON_ORE.get()) return collectMinedOre(h, farmer, "290", 4, item, 1);
        if (item == ModItems.GOLD_ORE.get()) return collectMinedOre(h, farmer, "764", 8, item, 1);
        if (item == ModItems.RADIOACTIVE_ORE.get()) return collectMinedOre(h, farmer, "95", 25, item, 1);
        if (item == ModItems.WOOD_NORMAL.get()) return buyStock(h, farmer, "CarpenterShop", item, 10);
        if (item == ModItems.FIBER.get()) {
            farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.SCYTHE.toStack());
            for (int attempt = 0; attempt < 60; attempt++) {
                level.setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
                level.setBlockAndUpdate(pos, ModBlocks.WILD_WEEDS.get().defaultBlockState());
                com.stardew.craft.block.nature.WildWeedsBlock.cutWithScythe(level, pos, farmer);
                if (!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1),
                        entity -> entity.getItem().is(item)).isEmpty()) return takeMaterialDrop(h, pos, item, 1);
            }
            throw new AssertionError("Cutting weeds did not drop fiber");
        }
        if (item instanceof com.stardew.craft.item.FertilizerItem || item == ModItems.TREE_FERTILIZER.get()) {
            return craftFertilizer(h, farmer, item);
        }
        if (item == ModItems.RUSTY_SPUR.get()) return crackGeode(h, farmer, ModItems.ARTIFACT_TROVE.get(), item);
        var crops = java.util.Map.of(ModItems.WHEAT.get(), ModBlocks.WHEAT_CROP.get(), ModItems.CORN.get(), ModBlocks.CORN_CROP.get(),
                ModItems.RADISH.get(), ModBlocks.RADISH_CROP.get(), ModItems.RED_CABBAGE.get(), ModBlocks.RED_CABBAGE_CROP.get(),
                ModItems.SUMMER_SQUASH.get(), ModBlocks.SUMMER_SQUASH_CROP.get(), ModItems.COFFEE_BEAN.get(), ModBlocks.COFFEE_BEAN_CROP.get());
        if (crops.containsKey(item)) return harvestRipeCrop(h, farmer, crops.get(item), item, 1);
        if (object != null) {
            var springCrop = switch (object.key()) {
                case "24" -> ModBlocks.PARSNIP_CROP;
                case "188" -> ModBlocks.GREEN_BEAN_CROP;
                case "190" -> ModBlocks.CAULIFLOWER_CROP;
                case "192" -> ModBlocks.POTATO_CROP;
                case "248" -> ModBlocks.GARLIC_CROP;
                case "250" -> ModBlocks.KALE_CROP;
                case "271" -> ModBlocks.RICE_CROP;
                case "Carrot" -> ModBlocks.CARROT_CROP;
                default -> null;
            };
            if (springCrop != null) return harvestRipeCrop(h, farmer, springCrop.get(), item, 0);
            if (object.key().equals("304")) return harvestRipeCrop(h, farmer, ModBlocks.HOPS_CROP.get(), item, 1);
            if (object.key().equals("830")) return harvestRipeCrop(h, farmer, ModBlocks.TARO_ROOT_CROP.get(), item, 1);
            if (object.key().equals("815")) return harvestTea(h, farmer, h.absolutePos(new BlockPos(5, 2, 5)));
        }
        var autumn = java.util.Map.of(ModItems.EGGPLANT.get(), ModBlocks.EGGPLANT_CROP.get(),
                ModItems.ARTICHOKE.get(), ModBlocks.ARTICHOKE_CROP.get(), ModItems.PUMPKIN.get(), ModBlocks.PUMPKIN_CROP.get(),
                ModItems.BOK_CHOY.get(), ModBlocks.BOK_CHOY_CROP.get(), ModItems.YAM.get(), ModBlocks.YAM_CROP.get(),
                ModItems.BEET.get(), ModBlocks.BEET_CROP.get(), ModItems.BROCCOLI.get(), ModBlocks.BROCCOLI_CROP.get(),
                ModItems.AMARANTH.get(), ModBlocks.AMARANTH_CROP.get());
        if (autumn.containsKey(item)) return harvestRipeCrop(h, farmer, autumn.get(item), item, 2);
        if (item == ModItems.HONEY.get()) {
            h.setBlock(new BlockPos(4, 4, 4), ModBlocks.BEE_HOUSE.get());
            var hive = (BeeHouseBlockEntity) level.getBlockEntity(pos);
            BeeHouseBlockEntity.serverTick(level, pos, hive.getBlockState(), hive);
            h.assertTrue(hive.applyFairyDust(), "Bee house did not start producing honey");
            var honey = hive.harvestOne(farmer);
            level.removeBlock(pos, false);
            h.assertTrue(honey.is(item), "Bee house returned the wrong sewing material");
            return honey;
        }
        for (var type : FruitTreeType.values()) {
            if (type.fruitItem() != item) continue;
            var time = StardewTimeManager.get();
            int previousSeason = time.getCurrentSeason();
            try {
                time.setCurrentSeason(type.season());
                level.setBlockAndUpdate(pos, type.matureBlock().defaultBlockState());
                var tree = (FruitTreeBlockEntity) level.getBlockEntity(pos);
                tree.setNewlyMature(type);
                farmer.setPos(pos.getCenter());
                h.assertTrue(tree.harvestFruit(farmer), "Mature tree did not bear " + type.id());
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(7), entity -> entity.getItem().is(item));
                h.assertTrue(drops.size() == 1, "Expected one harvested " + type.id());
                var fruit = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
                com.stardew.craft.port.PortJava.getFirst(drops).discard();
                return fruit;
            } finally {
                time.setCurrentSeason(previousSeason);
                level.removeBlock(pos, false);
            }
        }
        return new ItemStack(item);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void squidInkAndShrimpCocktailsMakeFixedShirts(GameTestHelper h) {
        var ink = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("814")).getItem();
        var jacket = ModItems.MIDNIGHT_DOG_JACKET.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1285", jacket, p -> monsterDrop("squid_kid", 3, ink)),
                new FixedOutfit("(S)1285", jacket, p -> monsterDrop("blue_squid", 3, ink)),
                new FixedOutfit("(S)1285", jacket, p -> collectPondOutput(h, p, ModItems.SQUID.get(), ink)),
                new FixedOutfit("(S)1285", jacket, p -> collectPondOutput(h, p, ModItems.MIDNIGHT_SQUID.get(), ink)),
                new FixedOutfit("(S)1286", ModItems.SHRIMP_ENTHUSIAST_SHIRT.get(), p -> cookTvDish(h, p,
                        "shrimp_cocktail", "(O)733", "(O)720", "(O)256", "(O)16"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void wiltedBouquetsAndSeafoamMakeJackets(GameTestHelper h) {
        var suit = ModItems.DARKNESS_SUIT.get();
        var jacket = ModItems.MINERAL_DOG_JACKET.get();
        var bouquet = ModItems.WILTED_BOUQUET.get();
        var pudding = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("265")).getItem();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1289", suit, p -> smeltForTailoring(h, p, buyBouquet(h, p), bouquet, 10, 1)),
                new FixedOutfit("(S)1289", suit, p -> {
                    var flowers = buyBouquet(h, p);
                    var coal = openCoalBackpack(h, p);
                    p.getInventory().add(coal.copyWithCount(3));
                    var pos = new BlockPos(4, 2, 4);
                    h.setBlock(pos, ModBlocks.HEAVY_FURNACE.get());
                    var furnace = (com.stardew.craft.blockentity.HeavyFurnaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
                    furnace.tryInsertWithResult(flowers, p);
                    h.assertTrue(flowers.isEmpty() && p.getInventory().countItem(ModItems.COAL.get()) == 0
                            && furnace.getRemainingAbsMinutes() == 10 && furnace.applyFairyDust(), "Heavy furnace bouquet cost or duration changed");
                    var result = furnace.harvestOne();
                    h.assertTrue(result.is(bouquet) && result.getCount() == 1, "Heavy furnace should wilt one bouquet");
                    return result;
                }),
                new FixedOutfit("(S)1290", jacket, p -> {
                    var skill = com.stardew.craft.player.SkillType.FISHING;
                    var data = PlayerDataManager.getPlayerData(p);
                    com.stardew.craft.player.PlayerStardewDataAPI.addExperience(p, skill, 10000);
                    var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(p);
                    com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(p, levels);
                    h.assertTrue(data.getRawSkillLevel(skill) == 9 && data.isRecipeUnlocked("seafoam_pudding"),
                            "Fishing level nine did not teach seafoam pudding");
                    return cook(h, p, "seafoam_pudding", "(O)265", "(O)267", "(O)269", "(O)814");
                }),
                new FixedOutfit("(S)1290", jacket, p -> {
                    var random = RandomSource.create(265);
                    for (int chest = 0; chest < 2048; chest++) {
                        var reward = com.stardew.craft.mining.SkullCavernTreasurePool.roll(random, p);
                        if (reward.is(pudding)) return reward;
                    }
                    throw new AssertionError("No seafoam pudding from cavern treasure");
                }),
                new FixedOutfit("(S)1290", jacket, p -> moonlightPudding(h, p, pudding))));
    }

    private static ItemStack moonlightPudding(GameTestHelper h, FakePlayer player, Item pudding) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), hour = clock.getCurrentTime();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            setDate(clock, 56);
            clock.setCurrentTime(22 * 60);
            var festival = com.stardew.craft.festival.FestivalRegistry.get("summer28").orElseThrow();
            var session = com.stardew.craft.festival.FestivalWorldData.get(valley.level)
                    .getOrCreateSession(festival, 1, 1, 28);
            var previous = session.phase();
            try {
                session.setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
                session.addParticipant(player.getUUID());
                player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(new BlockPos(30, 61, 100)));
                h.assertTrue(com.stardew.craft.festival.ActiveFestivalShop.JELLIES.open(player), "Pierre's jelly festival stall did not open");
                String shop = "Festival_DanceOfTheMoonlightJellies_Pierre";
                var purchased = buyStock(h, player, shop, pudding, 5000);
                h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(player, shop, "stardewcraft:seafoam_pudding", 1) == 0,
                        "Jelly festival pudding did not sell out");
                return purchased;
            } finally {
                session.removeParticipant(player.getUUID());
                session.setPhase(previous);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            setDate(clock, date);
            clock.setCurrentTime(hour);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 470)
    public static void volcanoMushroomsAndGingerAleMakeIslandShirts(GameTestHelper h) {
        var cap = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("851")).getItem();
        var shirt = ModItems.MAGENTA_SHIRT.get();
        com.stardew.craft.gingerisland.VolcanoPartyGameTests.visitSupplyShop(h, merchant -> verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1291", shirt, p -> gatherForage(h, p, ModBlocks.FORAGE_MAGMA_CAP.get(), "(O)851")),
                new FixedOutfit("(S)1291", shirt, p -> monsterDrop("false_magma_cap", 1, cap)),
                new FixedOutfit("(S)1292", ModItems.GINGER_OVERALLS.get(), p -> {
                    p.setPos(merchant.position().add(0, 0, 1));
                    h.assertTrue(!com.stardew.craft.gingerisland.VolcanoMerchantEntity.canTrade(p), "Dwarf traded without guide");
                    PlayerDataManager.getPlayerData(p).addSpecialItem(com.stardew.craft.shop.DwarfService.SPECIAL_ITEM_ID);
                    h.assertTrue(com.stardew.craft.gingerisland.VolcanoMerchantEntity.canTrade(p)
                            && merchant.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(),
                            "Translated floor five merchant did not open");
                    return purchaseAndCook(h, p, "VolcanoShop", "ginger_ale", 1000, "(O)903",
                            "(O)829", "(O)829", "(O)829", "(O)245");
                }))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void islandDessertsSewBananaShirtAndYellowSuit(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        for (var milk : List.of("(O)184", "(O)186", "(O)436", "(O)438")) {
            cases.add(new FixedOutfit("(S)1293", ModItems.BANANA_SHIRT.get(), p -> {
                buyBananaPuddingRecipe(h, p);
                return cook(h, p, "banana_pudding", "(O)904", "(O)91", milk, "(O)245");
            }));
        }
        cases.add(new FixedOutfit("(S)1294", ModItems.YELLOW_SUIT.get(), p -> cookFriendshipDish(h, p, "leo", 7,
                "friendshipRecipeLeoMangoStickyRice", "mango_sticky_rice", "(O)905", "(O)834", "(O)88", "(O)423")));
        verifyFixedOutfits(h, cases);
    }

    private static ItemStack digIslandArtifact(GameTestHelper h, FakePlayer farmer, Item desired) {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var west = new BlockPos(90, 60, 1919);
            for (var tile : BlockPos.betweenClosed(west.offset(-10, 0, -10), west.offset(10, 0, 10))) {
                if (!"IslandWest".equals(com.stardew.craft.manager.ArtifactDropService.resolveLocation(valley.level, tile))) continue;
                for (var drop : com.stardew.craft.manager.ArtifactDropService.rollDrops(valley.level, tile, farmer, ModItems.HOE.toStack())) {
                    if (drop.is(desired)) return drop.copyWithCount(1);
                }
            }
            throw new AssertionError("Island West artifact spots did not yield " + desired);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void magicRockCandySewsPrismaticSprinkles(GameTestHelper h) {
        var shirt = ModItems.MAGIC_SPRINKLE_SHIRT.get();
        var garment = (com.stardew.craft.item.cosmetic.StardewShirtItem) shirt;
        h.assertTrue(garment.isPrismatic() && garment.dyeMask() != null, "Sprinkles missing prismatic mask");
        var candy = ModItems.MAGIC_ROCK_CANDY.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1997", shirt, p -> {
                    var clock = StardewTimeManager.get();
                    int old = clock.getAbsoluteDay();
                    try {
                        setDate(clock, 4);
                        return desertBarter(h, p, candy, ModItems.PRISMATIC_SHARD.toStack(3));
                    } finally {
                        setDate(clock, old);
                    }
                }),
                new FixedOutfit("(S)1997", shirt, p -> {
                    var clock = StardewTimeManager.get();
                    int old = clock.getAbsoluteDay();
                    try {
                        setDate(clock, 17);
                        return eggShopBarter(h, p, candy, ModItems.CALICO_EGG.toStack(250));
                    } finally {
                        setDate(clock, old);
                    }
                }),
                new FixedOutfit("(S)1997", shirt, p -> {
                    var skull = com.stardew.craft.entity.ModEntities.HAUNTED_SKULL.get().create(h.getLevel());
                    var random = RandomSource.create(279);
                    for (int roll = 0; roll < 8192; roll++) {
                        for (var drop : com.stardew.craft.monster.MonsterExtraLoot.roll(skull, p, random))
                            if (drop.is(candy)) return drop;
                    }
                    throw new AssertionError("No magic rock candy in haunted skull drops");
                })));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void clintOpensPannedBoxesForMysteryClothes(GameTestHelper h) {
        for (boolean golden : List.of(false, true)) {
            var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BoxTailor"));
            var data = PlayerDataManager.getPlayerData(farmer);
            data.addMailFlag("sawQiPlane");
            if (golden) {
                data.addMasteryExp(10000);
                h.assertTrue(data.claimMasteryReward(com.stardew.craft.player.SkillType.FORAGING), "Mastery missing");
            }
            var box = golden ? ModItems.GOLDEN_MYSTERY_BOX.get() : ModItems.MYSTERY_BOX.get();
            var bag = farmer.getInventory();
            var point = new BlockPos(18, 63, 21);
            int opened = 0;
            com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 25000);
            ItemStack shirt = ItemStack.EMPTY;
            ItemStack hat = ItemStack.EMPTY;
            for (int pan = 0; pan < 160000 && opened < 1000 && (shirt.isEmpty() || hat.isEmpty()); pan++) {
                for (var drop : com.stardew.craft.item.tool.PanItem.rollLoot(point, 3, farmer, pan, 4, ItemStack.EMPTY)) {
                    if (!drop.is(box)) continue;
                    bag.setItem(0, drop.copyWithCount(1));
                    com.stardew.craft.shop.GeodeLootService.handleGeodeCrack(farmer, 0);
                    com.stardew.craft.shop.GeodeLootService.handleGeodeClaim(farmer);
                    var reward = bag.removeItemNoUpdate(0);
                    opened++;
                    h.assertTrue(!reward.isEmpty() && data.getStat("MysteryBoxesOpened") == opened
                            && data.getStat("GeodesCracked") == opened
                            && com.stardew.craft.player.PlayerStardewDataAPI.getMoney(farmer) == 25000 - 25 * opened,
                            "Box counter, blacksmith fee or claim changed");
                    if (reward.is(ModItems.MYSTERY_HAT.get())) {
                        h.assertTrue(golden || opened > 10, "Regular box awarded the hat too early");
                        hat = reward;
                    }
                    if (reward.is(ModItems.MYSTERY_SHIRT.get())) {
                        h.assertTrue(golden || opened > 10, "Regular box awarded clothing too early");
                        shirt = reward;
                        break;
                    }
                }
            }
            h.assertTrue(shirt.is(ModItems.MYSTERY_SHIRT.get()) && EquipmentActionPayload.tryQuickEquip(farmer, shirt)
                    && data.getEquippedShirtStack().is(ModItems.MYSTERY_SHIRT.get()), "Could not obtain and wear the mystery shirt");
            var state = ModBlocks.OAK_WARDROBE.get().defaultBlockState();
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, state);
            h.assertTrue(cabinet.addFromInventory(data.getEquippedShirtStack()), "Wardrobe declined mystery shirt");
            data.setEquippedShirtStack(ItemStack.EMPTY);
            h.assertTrue(hat.is(ModItems.MYSTERY_HAT) && EquipmentActionPayload.tryQuickEquip(farmer, hat)
                    && cabinet.addFromInventory(data.getEquippedHatStack()), "Could not obtain or store mystery hat");
            data.setEquippedHatStack(ItemStack.EMPTY);
            var saved = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, state);
            var registry = h.getLevel().registryAccess();
            saved.load(cabinet.saveWithFullMetadata());
            h.assertTrue(saved.peek(1).is(ModItems.MYSTERY_HAT), "Mystery hat missing after wardrobe reload");
            var sewing = new TailoringMenu(1, bag);
            sewing.getSlot(0).set(saved.removeAt(0));
            sewing.getSlot(1).set(ModItems.BLUEBERRY.toStack());
            h.assertTrue(sewing.getSlot(0).getItem().is(ModItems.MYSTERY_SHIRT.get()) && !sewing.validRecipe(),
                    "Mystery shirt lost its fixed color");
        }
        h.succeed();
    }

    private static void buyBananaPuddingRecipe(GameTestHelper h, FakePlayer buyer) {
        withIslandFarm(h, buyer, level -> {
            var counter = com.stardew.craft.gingerisland.IslandTraderBlock.BASE.south();
            level.getChunkAt(counter);
            var before = level.getBlockState(counter);
            try {
                level.setBlockAndUpdate(counter, ModBlocks.ISLAND_TRADER.get().defaultBlockState()
                        .setValue(com.stardew.craft.gingerisland.IslandTraderBlock.PART, 27));
                buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                var data = PlayerDataManager.getPlayerData(buyer);
                h.assertTrue(!com.stardew.craft.gingerisland.IslandTraderBlock.canTrade(buyer), "Unbuilt trader sold a recipe");
                data.addMailFlag("Island_UpgradeTrader");
                h.assertTrue(com.stardew.craft.gingerisland.IslandTraderBlock.canTrade(buyer), "Completed counter unavailable");
                var shopId = "IslandTrade";
                var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shopId,
                        com.stardew.craft.shop.ShopRegistry.get(shopId), buyer);
                var id = "recipe:stardewcraft:banana_pudding";
                var entry = stock.stream().filter(row -> id.equals(row.itemId())).findFirst().orElseThrow();
                var request = new com.stardew.craft.network.payload.ShopPurchasePayload(shopId, stock.indexOf(entry), id, 1);
                var bones = ModItems.BONE_FRAGMENT.get();
                buyer.getInventory().add(new ItemStack(bones, 29));
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(request, serverContext(buyer));
                h.assertTrue(!data.isRecipeUnlocked("banana_pudding") && buyer.getInventory().countItem(bones) == 29,
                        "Island trader accepted a short payment");
                buyer.getInventory().add(new ItemStack(bones));
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(request, serverContext(buyer));
                h.assertTrue(data.isRecipeUnlocked("banana_pudding") && buyer.getInventory().countItem(bones) == 0,
                        "Thirty bone fragments did not teach banana pudding");
            } finally {
                level.setBlockAndUpdate(counter, before);
            }
            return null;
        });
    }

    private static <T> T withIslandFarm(GameTestHelper h, FakePlayer buyer,
                                        Function<net.minecraft.server.level.ServerLevel, T> visit) {
        var farms = FarmInstanceRegistry.get(h.getLevel().getServer());
        var farm = farms.createFarm(buyer.getUUID(), "Island", "Trader", FarmType.STANDARD);
        var previous = com.stardew.craft.interior.InteriorRegionRegistry.getCachedJson();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var regions = com.google.gson.JsonParser.parseString(previous).getAsJsonObject();
            // Cover the west ginger patches, turtle perch, trader, resort, first parrot and quay.
            var region = com.google.gson.JsonParser.parseString("""
                    {"dimension":"stardewcraft:stardew_valley","priority":1000000,"ledger_id":"Island",
                     "min":[89,45,1805],"max":[231,76,1923],"properties":{}}
                    """).getAsJsonObject();
            region.getAsJsonObject("properties").addProperty("stardewcraft:ginger_farm_instance", farm.getInstanceId().toString());
            regions.add("stardewcraft:tailoring_test_island", region);
            var walnutRoom = com.google.gson.JsonParser.parseString("""
                    {"dimension":"stardewcraft:stardew_valley","priority":1000001,"ledger_id":"QiNutRoom",
                     "min":[75,50,1860],"max":[89,58,1873],"properties":{}}
                    """).getAsJsonObject();
            walnutRoom.add("properties", region.getAsJsonObject("properties").deepCopy());
            regions.add("stardewcraft:tailoring_test_walnut_room", walnutRoom);
            com.stardew.craft.interior.InteriorRegionRegistry.applyFromJson(regions.toString());
            return visit.apply(valley.level);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            com.stardew.craft.interior.InteriorRegionRegistry.applyFromJson(previous);
            farms.deleteFarm(buyer.getUUID());
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void prismaticShardCanSewAllFiveGarments(GameTestHelper h) {
        var ids = List.of("(P)998", "(P)999", "(S)1223", "(S)1998", "(S)1999");
        for (int index = 0; index < ids.size(); index++) {
            var id = ids.get(index);
            var item = StardewCosmeticItem.byQualifiedId(id);
            var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "PrismTailor"));
            var sewing = new TailoringMenu(1, farmer.getInventory());
            var inv = farmer.getInventory();
            var shard = index == 0 ? crackGeode(h, farmer, ModItems.OMNI_GEODE.get(), ModItems.PRISMATIC_SHARD.get())
                    : ModItems.PRISMATIC_SHARD.toStack();
            sewing.getSlot(0).set(ModItems.CLOTH.toStack());
            sewing.getSlot(1).set(shard);
            h.assertTrue(item != null && sewing.validRecipe() && sewing.multipleResults() && !sewing.knownResult(),
                    "All five registered results are required for a mystery preview");
            for (int slot = 0; slot < 36; slot++) inv.setItem(slot, Items.COBBLESTONE.getDefaultInstance().copyWithCount(64));
            h.assertTrue(!sewing.clickMenuButton(farmer, 0) && sewing.getSlot(1).getItem().is(ModItems.PRISMATIC_SHARD.get()),
                    "Full bag should preserve the shard");
            inv.setItem(0, ItemStack.EMPTY);
            h.assertTrue(sewing.clickMenuButton(farmer, 0), "Five-result recipe did not start");
            long seed = 0;
            while (RandomSource.create(seed).nextInt(ids.size()) != index) seed++;
            long roll = seed;
            h.runAfterDelay(31, () -> {
                farmer.getRandom().setSeed(roll);
                sewing.broadcastChanges();
                var made = sewing.getCarried();
                var data = PlayerDataManager.getPlayerData(farmer);
                h.assertTrue(made.is(item) && sewing.getSlot(0).getItem().isEmpty() && sewing.getSlot(1).getItem().isEmpty()
                        && ids.stream().filter(k -> data.hasMailFlag("tailored_" + k)).toList().equals(List.of(id)),
                        "Random selection, ingredient payment or personal history incorrect for " + id);
                sewing.setCarried(ItemStack.EMPTY);
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, made), "Cannot wear " + id);
                var worn = item.getCosmeticSlot().equipped(data);
                var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
                h.assertTrue(worn.is(item) && cabinet.addFromInventory(worn), "Cannot store " + id);
                item.getCosmeticSlot().equip(data, ItemStack.EMPTY);
                var registry = h.getLevel().registryAccess();
                var saved = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, cabinet.getBlockState());
                saved.load(cabinet.saveWithFullMetadata());
                sewing.getSlot(0).set(saved.removeAt(0));
                sewing.getSlot(1).set(ModItems.BLUEBERRY.toStack());
                h.assertTrue(sewing.getSlot(0).getItem().is(item) && !sewing.validRecipe(), "Prismatic garment accepted a dye");
                sewing.getSlot(0).set(ModItems.CLOTH.toStack());
                sewing.getSlot(1).set(ModItems.PRISMATIC_SHARD.toStack());
                h.assertTrue(sewing.multipleResults() && !sewing.knownResult(), "Multiple results lost their mystery preview");
            });
        }
        h.runAfterDelay(34, h::succeed);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 450)
    public static void poiAndCurrySewTropicalShirts(GameTestHelper h) {
        var level = h.getLevel();
        var counter = new BlockPos(170, 60, 1892);
        var chunk = new net.minecraft.world.level.ChunkPos(counter);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isNaturalSpawningAllowed(counter), "Resort chunk loading"))
                .thenExecute(() -> {
                    try {
                        verifyFixedOutfits(h, List.of(
                                new FixedOutfit("(S)1295", ModItems.HOT_PINK_SHIRT.get(), p -> cookFriendshipDish(h, p, "leo", 3,
                                        "friendshipRecipeLeoPoi", "poi", "(O)906", "(O)830", "(O)830", "(O)830", "(O)830")),
                                new FixedOutfit("(S)1296", ModItems.TROPICAL_SUNRISE_SHIRT.get(),
                                        p -> withIslandFarm(h, p, island -> buyResortCurry(h, p, island, counter)))));
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                    }
                });
    }

    private static ItemStack buyResortCurry(GameTestHelper h, FakePlayer buyer,
                                            net.minecraft.server.level.ServerLevel island, BlockPos counter) {
        var clock = StardewTimeManager.get();
        int previousDay = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        var before = island.getBlockState(counter);
        var gus = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(island);
        try {
            PlayerDataManager.getPlayerData(buyer).addMailFlag("Island_Resort");
            for (int day = 1; day <= 112; day++) {
                setDate(clock, day);
                if (com.stardew.craft.gingerisland.ResortVisitors.visitingToday(island, "gus")) break;
            }
            h.assertTrue(com.stardew.craft.gingerisland.ResortVisitors.visitingToday(island, "gus"), "No Gus resort visit");
            island.setBlockAndUpdate(counter, com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_resort_carved_bar_counter").defaultBlockState());
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            gus.setNpcId("gus");
            gus.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.north()));
            h.assertTrue(island.addFreshEntity(gus), "Could not place Gus at his counter");
            clock.setCurrentTime(719);
            h.assertTrue(!com.stardew.craft.gingerisland.ResortBar.canTrade(buyer), "Bar served before noon");
            clock.setCurrentTime(720);
            h.assertTrue(com.stardew.craft.gingerisland.ResortBar.canTrade(buyer), "Gus unavailable at noon");
            return purchaseAndCook(h, buyer, "ResortBar", "tropical_curry", 2000, "(O)907", "(O)88", "(O)832", "(O)260");
        } finally {
            gus.discard();
            island.setBlockAndUpdate(counter, before);
            setDate(clock, previousDay);
            clock.setCurrentTime(minute);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fixedColorGarmentsRetainNativeMaterial(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(P)5", ModItems.DINOSAUR_PANTS.get(), p -> mayonnaise(h, p, ModItems.DINOSAUR_EGG.get())),
                new FixedOutfit("(P)6", ModItems.GRASS_SKIRT.get(), p -> hayStock(h, p)),
                new FixedOutfit("(S)1000", ModItems.CLASSIC_OVERALLS.get(), p -> cookTvDish(h, p, "complete_breakfast", "(O)201", "(O)194", "(O)184", "(O)210", "(O)211")),
                new FixedOutfit("(S)1163", ModItems.DENIM_JACKET.get(), p -> craftFieldSnack(h, p)),
                new FixedOutfit("(S)1164", ModItems.TRACK_JACKET.get(), p ->
                        cookTvDish(h, p, "pancakes", "(O)211", "(O)246", "(O)176")),
                new FixedOutfit("(S)1164", ModItems.TRACK_JACKET.get(), p -> cookSaloonRecipe(h, p, "pancakes", 100,
                        "(O)211", "(O)246", "(O)180")),
                new FixedOutfit("(S)1160", ModItems.GRAY_HOODIE.get(), p -> mineGem(h, p, "75", ModItems.GEODE.get())),
                new FixedOutfit("(S)1161", ModItems.BLUE_HOODIE.get(), p -> mineGem(h, p, "76", ModItems.FROZEN_GEODE.get())),
                new FixedOutfit("(S)1162", ModItems.RED_HOODIE.get(), p -> mineGem(h, p, "77", ModItems.MAGMA_GEODE.get())),
                new FixedOutfit("(S)1169", ModItems.STUDDED_VEST.get(), p -> {
                    var sewing = new TailoringMenu(1, p.getInventory());
                    sewing.getSlot(0).set(ModItems.CLOTH.toStack());
                    sewing.getSlot(1).set(new ItemStack(Blocks.OBSIDIAN));
                    h.assertTrue(!sewing.validRecipe(), "Building obsidian cannot replace a mineral specimen");
                    return crackGeode(h, p, ModItems.MAGMA_GEODE.get(), ModItems.OBSIDIAN.get());
                }),
                new FixedOutfit("(S)1169", ModItems.STUDDED_VEST.get(), p -> crackGeode(h, p, ModItems.OMNI_GEODE.get(), ModItems.OBSIDIAN.get())),
                new FixedOutfit("(S)1170", ModItems.GAUDY_SHIRT.get(), p -> crackGeode(h, p, ModItems.FROZEN_GEODE.get(), ModItems.SOAPSTONE.get())),
                new FixedOutfit("(S)1170", ModItems.GAUDY_SHIRT.get(), p -> crackGeode(h, p, ModItems.OMNI_GEODE.get(), ModItems.SOAPSTONE.get())),
                new FixedOutfit("(S)1167", ModItems.GRAY_VEST.get(), p -> collectMineral(h, p, ModItems.QUARTZ.get())),
                new FixedOutfit("(S)1168", ModItems.KELP_SHIRT.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_SEAWEED.get(), "(O)152")),
                new FixedOutfit("(S)1001", ModItems.SHIRT_1001.get(), p -> mineDrop(818, 129, ModItems.CLAY.get())),
                new FixedOutfit("(S)1002", ModItems.MINT_BLOUSE.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_DANDELION.get(), "(O)22")),
                new FixedOutfit("(S)1003", ModItems.DARK_SHIRT.get(), p -> monsterDrop("bat", 1003, ModItems.BAT_WING.get())),
                new FixedOutfit("(S)1004", ModItems.SKULL_SHIRT.get(), p -> mineDrop(816, 103, ModItems.PREHISTORIC_SKULL.get())),
                new FixedOutfit("(S)1005", ModItems.LIGHT_BLUE_SHIRT.get(), p -> mayonnaise(h, p, ModItems.EGG_WHITE.get())),
                new FixedOutfit("(S)1006", ModItems.TAN_STRIPED_SHIRT.get(), p -> monsterDrop("green_slime", 4, ModItems.SAP.get())),
                new FixedOutfit("(S)1007", ModItems.GREEN_OVERALLS.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_FIDDLEHEAD_FERN.get(), "(O)259")),
                new FixedOutfit("(S)1008", ModItems.GOOD_GRIEF_SHIRT.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_WILD_HORSERADISH.get(), "(O)16"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fixedShirtsFromFarmShopAndMine(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1009", ModItems.AQUAMARINE_SHIRT.get(), p -> mayonnaise(h, p, ModItems.DUCK_EGG.get())),
                new FixedOutfit("(S)1010", ModItems.SUIT_TOP.get(), p -> buyBouquet(h, p)),
                new FixedOutfit("(S)1011", ModItems.GREEN_BELTED_SHIRT.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_CAVE_CARROT.get(), "(O)78")),
                new FixedOutfit("(S)1012", ModItems.LIME_GREEN_STRIPED_SHIRT.get(), p -> collectCoopProduct(h, p, LivestockSpecies.DUCK, ModItems.DUCK_FEATHER.get())),
                new FixedOutfit("(S)1013", ModItems.RED_STRIPED_SHIRT.get(), p -> cookTvDish(h, p, "cranberry_candy", "(O)612", "(O)282", "(O)613", "(O)245")),
                new FixedOutfit("(S)1014", ModItems.SKELETON_SHIRT.get(), p -> monsterDrop("skeleton", 0, ModItems.BONE_FRAGMENT.get())),
                new FixedOutfit("(S)1015", ModItems.ORANGE_SHIRT.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_CHANTERELLE.get(), "(O)281")),
                new FixedOutfit("(S)1016", ModItems.NIGHT_SKY_SHIRT.get(), p -> cookFriendshipDish(h, p, "pierre", 3,
                        "friendshipRecipePierreBlueberryTart", "blueberry_tart", "(O)234", "(O)258", "(O)246", "(O)245", "(O)176")),
                new FixedOutfit("(S)1017", ModItems.MAYORAL_SUSPENDERS.get(), p -> cookFriendshipDish(h, p, "caroline", 7,
                        "friendshipRecipeCarolineVegetableMedley", "vegetable_medley", "(O)200", "(O)256", "(O)284")),
                new FixedOutfit("(S)1018", ModItems.BROWN_JACKET.get(), p -> crackGeode(h, p, ModItems.GEODE.get(), ModItems.MUDSTONE.get()))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fixedShirtsFromCookingAndForage(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1020", ModItems.GREEN_VEST.get(), p -> cookFriendshipDish(h, p, "clint", 7,
                        "friendshipRecipeClintBeanHotpot", "bean_hotpot", "(O)207", "(O)188", "(O)188")),
                new FixedOutfit("(S)1021", ModItems.YELLOW_AND_GREEN_SHIRT.get(), p -> cookTvDish(h, p, "omelet",
                        "(O)195", "(O)176", "(O)184")),
                new FixedOutfit("(S)1024", ModItems.SHIRT_1024.get(), p -> harvestBarnProduct(h, p, LivestockSpecies.GOAT, ModItems.GOAT_MILK.get())),
                new FixedOutfit("(S)1025", ModItems.SHIRT_1025.get(), p -> harvestBarnProduct(h, p, LivestockSpecies.GOAT, ModItems.LARGE_GOAT_MILK.get())),
                new FixedOutfit("(S)1026", ModItems.LIGHT_BLUE_STRIPED_SHIRT.get(), p -> cookFriendshipDish(h, p, "evelyn", 7,
                        "friendshipRecipeEvelynRicePudding", "rice_pudding", "(O)232", "(O)184", "(O)245", "(O)423")),
                new FixedOutfit("(S)1027", ModItems.PINK_STRIPED_SHIRT.get(), p -> monsterDrop("bug", 1027, ModItems.BUG_MEAT.get())),
                new FixedOutfit("(S)1029", ModItems.WORK_SHIRT.get(), p -> mineDrop(668, 1029, ModItems.STONE.get())),
                new FixedOutfit("(S)1030", ModItems.STORE_OWNERS_JACKET.get(), p -> cookFriendshipDish(h, p, "jodi", 3,
                        "friendshipRecipeJodiFriedCalamari", "fried_calamari", "(O)202", "(O)151", "(O)246", "(O)247")),
                new FixedOutfit("(S)1031", ModItems.SHIRT_1031.get(), p -> cookTvDish(h, p, "baked_fish", "(O)198",
                        "(O)145", "(O)132", "(O)246")),
                new FixedOutfit("(S)1032", ModItems.SHIRT_1032.get(), p -> harvestSalmonberry(h, p))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fixedShirtsFromGiftsAndArtifacts(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1033", ModItems.SHIRT_1033.get(), p -> cookFriendshipDish(h, p, "emily", 3,
                        "friendshipRecipeEmilySalad", "salad", "(O)196", "(O)20", "(O)22", "(O)419")),
                new FixedOutfit("(S)1034", ModItems.GREEN_TUNIC.get(), p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.ANCIENT_SWORD.get())),
                new FixedOutfit("(S)1035", ModItems.FANCY_RED_BLOUSE.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_HOLLY.get(), "(O)283")),
                new FixedOutfit("(S)1036", ModItems.SHIRT_1036.get(), p -> cookFriendshipDish(h, p, "linus", 3,
                        "friendshipRecipeLinusSashimi", "sashimi", "(O)227", "(O)145")),
                new FixedOutfit("(S)1037", ModItems.SHIRT_1037.get(), p -> cookTvDish(h, p, "maki_roll", "(O)228",
                        "(O)145", "(O)152", "(O)423")),
                new FixedOutfit("(S)1038", ModItems.PLAIN_SHIRT_M.get(), p -> harvestBarnProduct(h, p, LivestockSpecies.SHEEP,
                        ModItems.WOOL.get())),
                new FixedOutfit("(S)1039", ModItems.RETRO_RAINBOW_SHIRT.get(), p -> cookFriendshipDish(h, p, "jodi", 7,
                        "friendshipRecipeJodiIceCream", "ice_cream", "(O)233", "(O)184", "(O)245")),
                new FixedOutfit("(S)1042", ModItems.LIME_GREEN_TUNIC.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_LEEK.get(), "(O)20")),
                new FixedOutfit("(S)1044", ModItems.SHIRT_1044.get(), p -> harvestWildSeed(h, p, ModBlocks.WINTER_WILD_SEED_CROP.get(), ModBlocks.FORAGE_SNOW_YAM.get(), "(O)416"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fixedShirtsFromForestAndCoalCache(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1047", ModItems.SHIRT_1047.get(), p -> chopStump(h, p)),
                new FixedOutfit("(S)1048", ModItems.SHIRT_1048.get(), p -> openCoalBackpack(h, p)),
                new FixedOutfit("(S)1050", ModItems.SHIRT_1050.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_SWEET_PEA.get(), "(O)402")),
                new FixedOutfit("(S)1051", ModItems.SHIRT_1051.get(), p -> cookTvDish(h, p, "pink_cake", "(O)221",
                        "(O)254", "(O)246", "(O)245", "(O)176")),
                new FixedOutfit("(S)1052", ModItems.SHIRT_1052.get(), p -> cookTvDish(h, p, "lucky_lunch", "(O)204",
                        "(O)154", "(O)229", "(O)597")),
                new FixedOutfit("(S)1053", ModItems.SHIRT_1053.get(), p -> cookTvDish(h, p, "roasted_hazelnuts", "(O)607",
                        "(O)408", "(O)408", "(O)408")),
                new FixedOutfit("(S)1055", ModItems.SHIRT_1055.get(), p -> cookFriendshipDish(h, p, "george", 3,
                        "friendshipRecipeGeorgeFriedEel", "fried_eel", "(O)225", "(O)148", "(O)247")),
                new FixedOutfit("(S)1057", ModItems.SHIRT_1057.get(), p -> collectMineral(h, p, ModItems.FIRE_QUARTZ.get())),
                new FixedOutfit("(S)1058", ModItems.SHIRT_1058.get(), p -> cookTvDish(h, p, "blackberry_cobbler", "(O)611",
                        "(O)410", "(O)410", "(O)245", "(O)246")),
                new FixedOutfit("(S)1059", ModItems.SHIRT_1059.get(), p -> cookFriendshipDish(h, p, "robin", 7,
                        "friendshipRecipeRobinPumpkinSoup", "pumpkin_soup", "(O)236", "(O)276", "(O)184")),
                new FixedOutfit("(S)1061", ModItems.SHIRT_1061.get(), p -> cookTvDish(h, p, "bread", "(O)216", "(O)246")),
                new FixedOutfit("(S)1062", ModItems.SHIRT_1062.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.OPAL.get())),
                new FixedOutfit("(S)1063", ModItems.SHIRT_1063.get(), p -> cookFriendshipDish(h, p, "marnie", 7,
                        "friendshipRecipeMarnieRhubarbPie", "rhubarb_pie", "(O)222", "(O)252", "(O)246", "(O)245")),
                new FixedOutfit("(S)1064", ModItems.SHIRT_1064.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_CRYSTAL_FRUIT.get(), "(O)414")),
                new FixedOutfit("(S)1065", ModItems.SHIRT_1065.get(), p -> cookTvDish(h, p,
                        "artichoke_dip", "(O)605", "(O)274", "(O)184")),
                new FixedOutfit("(S)1066", ModItems.SHIRT_1066.get(), p -> pressMilk(h, p, LivestockSpecies.WHITE_COW, ModItems.MILK.get())),
                new FixedOutfit("(S)1067", ModItems.SHIRT_1067.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_DAFFODIL.get(), "(O)18")),
                new FixedOutfit("(S)1068", ModItems.SHIRT_1068.get(), p -> cookLevelThreeDish(h, p, com.stardew.craft.player.SkillType.FARMING,
                        "farmer_s_lunch", "(O)240", "(O)195", "(O)24")),
                new FixedOutfit("(S)1069", ModItems.SHIRT_1069.get(), p -> cookFriendshipDish(h, p, "clint", 3,
                        "friendshipRecipeClintAlgaeSoup", "algae_soup", "(O)456", "(O)153", "(O)153", "(O)153", "(O)153")),
                new FixedOutfit("(S)1070", ModItems.SHIRT_1070.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.FAIRY_STONE.get()))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fixedShirtsFromLivestockForageAndGeodes(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1071", ModItems.WHITE_OVERALLS_SHIRT.get(), p -> harvestBarnProduct(h, p,
                        LivestockSpecies.WHITE_COW, ModItems.MILK.get())),
                new FixedOutfit("(S)1072", ModItems.SHIRT_1072.get(), p -> cookTvDish(h, p,
                        "fruit_salad", "(O)610", "(O)258", "(O)254", "(O)634")),
                new FixedOutfit("(S)1073", ModItems.SHIRT_1073.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.THUNDER_EGG.get())),
                new FixedOutfit("(S)1074", ModItems.SHIRT_1074.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_COMMON_MUSHROOM.get(), "(O)404")),
                new FixedOutfit("(S)1075", ModItems.SHIRT_1075.get(), p -> craftLinusBait(h, p)),
                new FixedOutfit("(S)1077", ModItems.SHIRT_1077.get(), p -> receiveCookie(h, p)),
                new FixedOutfit("(S)1078", ModItems.SHIRT_1078.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_CROCUS.get(), "(O)418")),
                new FixedOutfit("(S)1079", ModItems.SHIRT_1079.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_BLACKBERRY.get(), "(O)410")),
                new FixedOutfit("(S)1081", ModItems.SHIRT_1081.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.ALAMITE.get())),
                new FixedOutfit("(S)1083", ModItems.SHIRT_1083.get(), p -> buyStock(h, p, "ShadowShop",
                        ModItems.VOID_EGG.get(), 5000)),
                new FixedOutfit("(S)1083", ModItems.SHIRT_1083.get(), p -> collectCoopProduct(h, p,
                        LivestockSpecies.VOID_CHICKEN, ModItems.VOID_EGG.get())),
                new FixedOutfit("(S)1085", ModItems.SHIRT_1085.get(), p -> mineGem(h, p, "4", ModItems.RUBY.get())),
                new FixedOutfit("(S)1086", ModItems.SHIRT_1086.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.SLATE.get())),
                new FixedOutfit("(S)1088", ModItems.SHIRT_1088.get(), p -> cookFriendshipDish(h, p, "caroline", 3,
                        "friendshipRecipeCarolineParsnipSoup", "parsnip_soup", "(O)199", "(O)24", "(O)184", "(O)419")),
                new FixedOutfit("(S)1089", ModItems.SHIRT_1089.get(), p -> mineGem(h, p, "8", ModItems.AMETHYST.get())),
                new FixedOutfit("(S)1093", ModItems.SHIRT_1093.get(), p -> pressMilk(h, p, LivestockSpecies.GOAT, ModItems.GOAT_MILK.get())),
                new FixedOutfit("(S)1094", ModItems.SHIRT_1094.get(), p -> collectMineral(h, p, ModItems.EARTH_CRYSTAL.get())),
                new FixedOutfit("(S)1095", ModItems.SHIRT_1095.get(), p -> collectCoopProduct(h, p,
                        LivestockSpecies.RABBIT, ModItems.RABBITS_FOOT.get())),
                new FixedOutfit("(S)1096", ModItems.SHIRT_1096.get(), p -> defeatGreenSlime(h, p)),
                new FixedOutfit("(S)1097", ModItems.SHIRT_1097.get(), p -> crackGeode(h, p, ModItems.MAGMA_GEODE.get(), ModItems.BASALT.get())),
                new FixedOutfit("(S)1098", ModItems.SHIRT_1098.get(), p -> crackGeode(h, p, ModItems.MAGMA_GEODE.get(), ModItems.NEPTUNITE.get())),
                new FixedOutfit("(S)1099", ModItems.SHIRT_1099.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_PURPLE_MUSHROOM.get(), "(O)422")),
                new FixedOutfit("(S)1100", ModItems.SHIRT_1100.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.CELESTINE.get())),
                new FixedOutfit("(S)1105", ModItems.SHIRT_1105.get(), p -> buyStock(h, p, "JojaMart", ModItems.JOJA_COLA.get(), 75)),
                new FixedOutfit("(S)1106", ModItems.SHIRT_1106.get(), p -> collectChargedBattery(h, p)),
                new FixedOutfit("(S)1144", ModItems.SHIRT_1144.get(), p -> mineGem(h, p, "12", ModItems.EMERALD.get())),
                new FixedOutfit("(S)1145", ModItems.SHIRT_1145.get(), p -> mineGem(h, p, "14", ModItems.AQUAMARINE.get())),
                new FixedOutfit("(S)1146", ModItems.SHIRT_1146.get(), p -> mineGem(h, p, "10", ModItems.TOPAZ.get())),
                new FixedOutfit("(S)1147", ModItems.SHIRT_1147.get(), p -> mineGem(h, p, "6", ModItems.JADE.get()))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void totemsMakeWearableMasks(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        var mask = ModItems.TOTEM_MASK.get();
        for (Item totem : List.of(ModItems.WARP_TOTEM_FARM.get(), ModItems.WARP_TOTEM_MOUNTAIN.get(),
                ModItems.WARP_TOTEM_BEACH.get(), ModItems.WARP_TOTEM_ISLAND.get(), ModItems.RAIN_TOTEM.get(),
                ModItems.TREASURE_TOTEM.get())) {
            cases.add(new FixedOutfit("(H)44", mask, p -> new ItemStack(totem)));
        }
        cases.add(new FixedOutfit("(H)44", mask, p -> desertBarter(h, p, ModItems.WARP_TOTEM_DESERT.get(),
                new ItemStack(ModItems.OMNI_GEODE.get(), 3))));
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void bombsAndArtifactsMakeJacketShirtAndHairBone(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        var stock = java.util.Map.of(ModItems.CHERRY_BOMB.get(), 450, ModItems.BOMB_ITEM.get(), 1000,
                ModItems.MEGA_BOMB.get(), 1600);
        stock.forEach((bomb, price) -> cases.add(new FixedOutfit("(S)1155", ModItems.BOMBER_JACKET.get(),
                p -> buyDwarfStock(h, p, bomb, price))));
        for (Item fossil : List.of(ModItems.PREHISTORIC_TOOL.get(), ModItems.PREHISTORIC_HANDAXE.get())) {
            cases.add(new FixedOutfit("(S)1156", ModItems.CAVEMAN_SHIRT.get(), p ->
                    crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), fossil)));
        }
        cases.add(new FixedOutfit("(H)49", ModItems.HAIR_BONE.get(), p -> mineDrop(816, 141, ModItems.PREHISTORIC_TIBIA.get())));
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void lakeAndPondFishMakeFishingVest(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        for (var key : List.of("136", "137", "140", "141", "142", "144", "698", "700", "702", "707", "734", "269")) {
            // This includes fish with both the river and pond or lake tags.
            var fish = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey(key));
            cases.add(new FixedOutfit("(S)1157", ModItems.FISHING_VEST.get(), p -> pondCatch(h, p, fish.getItem())));
        }
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void breastplatesFromMinedAndSmeltedOre(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1179", ModItems.IRIDIUM_ENERGY_SHIRT.get(), p -> collectMinedOre(h, p,
                        "765", 16, ModItems.IRIDIUM_ORE.get(), 1)),
                new FixedOutfit("(S)1148", ModItems.STEEL_BREASTPLATE.get(), p -> smeltMinedOre(h, p,
                        "290", 4, ModItems.IRON_ORE.get(), ModItems.IRON_BAR.get(), 120)),
                new FixedOutfit("(S)1149", ModItems.COPPER_BREASTPLATE.get(), p -> smeltMinedOre(h, p,
                        "751", 3, ModItems.COPPER_ORE.get(), ModItems.COPPER_BAR.get(), 30)),
                new FixedOutfit("(S)1150", ModItems.GOLD_BREASTPLATE.get(), p -> smeltMinedOre(h, p,
                        "764", 8, ModItems.GOLD_ORE.get(), ModItems.GOLD_BAR.get(), 300)),
                new FixedOutfit("(S)1151", ModItems.IRIDIUM_BREASTPLATE.get(), p -> smeltMinedOre(h, p,
                        "765", 16, ModItems.IRIDIUM_ORE.get(), ModItems.IRIDIUM_BAR.get(), 480))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void propellerHatFromMinersTreat(GameTestHelper h) {
        Item dish = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("243")).getItem();
        var cases = new java.util.ArrayList<FixedOutfit>();
        cases.add(new FixedOutfit("(H)68", ModItems.PROPELLER_HAT.get(), p -> buyDwarfStock(h, p, dish, 1000)));
        for (String milk : List.of("(O)184", "(O)186", "(O)436", "(O)438")) {
            cases.add(new FixedOutfit("(H)68", ModItems.PROPELLER_HAT.get(), p -> cookLevelThreeDish(h, p,
                    com.stardew.craft.player.SkillType.MINING, "miner_s_treat", "(O)243",
                    "(O)78", "(O)78", "(O)245", milk)));
        }
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void redPartyHatFromPizzaAndRedFireworks(GameTestHelper h) {
        var pizza = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("206")).getItem();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(H)57", ModItems.PARTY_HAT.get(), p -> buyStock(h, p, "Saloon", pizza, 600)),
                new FixedOutfit("(H)57", ModItems.PARTY_HAT.get(), p -> buyQiIngredient(h, p, ModItems.CASINO_FIREWORK_RED.get(), 1)),
                new FixedOutfit("(H)57", ModItems.PARTY_HAT.get(), p -> buyCasinoFirework(h, p, ModItems.CASINO_FIREWORK_RED.get()))));
    }

    private static ItemStack buyCasinoFirework(GameTestHelper h, FakePlayer farmer, Item firework) {
        var pos = com.stardew.craft.casino.CasinoAccessService.QI_COIN_MACHINE_MIN;
        farmer.setPos(pos.getCenter());
        com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 2000);
        for (int purchase = 0; purchase < 2; purchase++) {
            com.stardew.craft.casino.CasinoContentService.handleQuestionResponse(farmer,
                    com.stardew.craft.casino.CasinoContentService.BUY_QI_COINS_CONTEXT, "yes");
        }
        h.assertTrue(com.stardew.craft.casino.CasinoContentService.openCasinoShop(farmer)
                && PlayerDataManager.getPlayerData(farmer).getClubCoins() == 200, "Casino exchange failed");
        return buyStock(h, farmer, "Casino", firework, 200);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void blueAndGreenPartyHatsFromFireworksAndMeals(GameTestHelper h) {
        var blue = ModItems.BLUE_PARTY_HAT.get();
        var green = ModItems.GREEN_PARTY_HAT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(H)58", blue, p -> buyQiIngredient(h, p, ModItems.CASINO_FIREWORK_PURPLE.get(), 1)),
                new FixedOutfit("(H)58", blue, p -> buyCasinoFirework(h, p, ModItems.CASINO_FIREWORK_PURPLE.get())),
                new FixedOutfit("(H)59", green, p -> buyQiIngredient(h, p, ModItems.CASINO_FIREWORK_GREEN.get(), 1)),
                new FixedOutfit("(H)59", green, p -> buyCasinoFirework(h, p, ModItems.CASINO_FIREWORK_GREEN.get())),
                new FixedOutfit("(H)58", blue, p -> cookTvDish(h, p, "chocolate_cake", "(O)220",
                        "(O)246", "(O)245", "(O)176")),
                new FixedOutfit("(H)59", green, p -> cookFriendshipDish(h, p, "linus", 7,
                        "friendshipRecipeLinusFishTaco", "fish_taco", "(O)213", "(O)130", "(O)229", "(O)266", "(O)306")),
                new FixedOutfit("(H)58", blue, p -> buyDailyDish(h, p, "220")),
                new FixedOutfit("(H)59", green, p -> buyDailyDish(h, p, "213"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, batch = "desert_tailoring_stalls", timeoutTicks = 800)
    public static void festivalStallsProvideClothingAndTailoringArtifacts(GameTestHelper h) {
        var stalls = List.of(com.stardew.craft.festival.desert.DesertFestivalMap.tile(15, 40),
                com.stardew.craft.festival.desert.DesertFestivalMap.tile(26, 40));
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
        var requested = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        for (var stall : stalls) {
            var center = new net.minecraft.world.level.ChunkPos(stall);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                requested.add(new net.minecraft.world.level.ChunkPos(center.x + x, center.z + z));
            }
        }
        var forced = requested.stream().filter(chunk -> level.setChunkForced(chunk.x, chunk.z, true)).toList();
        // Entity ticking needs every chunk within two of the stall loaded; load them now rather than racing disk IO.
        for (var stall : stalls) {
            var center = new net.minecraft.world.level.ChunkPos(stall);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk(center.x + x, center.z + z);
        }
        h.onEachTick(() -> {
            boolean ready = stalls.stream().allMatch(pos -> level.isPositionEntityTicking(pos)
                    && level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong()));
            if (!ready && h.getTick() < 790) return;
            try {
                h.assertTrue(ready, "Stall chunks did not enter entity-ticking status in " + level.dimension() + ": " + stalls.stream().map(pos ->
                        level.isPositionEntityTicking(pos) + "/" + level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong())).toList());
                buyFestivalTailoringStock(h, level, stalls, "Alex", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("210")).getItem(), 10);
                buyFestivalTailoringStock(h, level, stalls, "Alex", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("194")).getItem(), 10);
                buyFestivalTailoringStock(h, level, stalls, "Pierre", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("246")).getItem(), 2);
                buyFestivalTailoringStock(h, level, stalls, "Pierre", ModItems.OIL.get(), 4);
                buyFestivalTailoringStock(h, level, stalls, "George", ModItems.COFFEE.get(), 10);
                buyFestivalTailoringStock(h, level, stalls, "Harvey", ModItems.COFFEE.get(), 10);
                buyFestivalTailoringStock(h, level, stalls, "Elliott", ModItems.TRICORN_HAT.get(), 100);
                buyFestivalTailoringStock(h, level, stalls, "Elliott", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("814")).getItem(), 30);
                var islandOwner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LeoHost"));
                withIslandFarm(h, islandOwner, island -> {
                    PlayerDataManager.getPlayerData(islandOwner).addMailFlag("addedParrotBoy");
                    PlayerDataManager.getPlayerData(islandOwner).addMailFlag("leoMoved");
                    try {
                        buyFestivalTailoringStock(h, level, stalls, "Leo", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("906")).getItem(), 20);
                        buyFestivalTailoringStock(h, level, stalls, "Leo", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("907")).getItem(), 30);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                    return null;
                });
                buyFestivalTailoringStock(h, level, stalls, "Caroline", ModItems.GREEN_TEA.get(), 10);
                buyFestivalTailoringStock(h, level, stalls, "George", ModItems.ARTIFACT_TROVE.get(), 10);
                buyFestivalTailoringStock(h, level, stalls, "Demetrius", VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("396")).getItem(), 10);
                buyFestivalTailoringStock(h, level, stalls, "Kent", ModItems.VANILLA_CATEGORY_ITEMS.get("hazelnut").get(), 10);
                buyFestivalTailoringStock(h, level, stalls, "George", ModItems.MOREL.get(), 30);
                buyFestivalTailoringStock(h, level, stalls, "Maru", ModItems.GOODNIGHT_SHIRT.get(), 25);
                buyFestivalTailoringStock(h, level, stalls, "Vincent", ModItems.CHIPPED_AMPHORA.get(), 1);
                buyFestivalTailoringStock(h, level, stalls, "Jas", ModItems.ANCIENT_DOLL.get(), 1);
                buyFestivalTailoringStock(h, level, stalls, "Jas", ModItems.MAGIC_ROCK_CANDY.get(), 300);
                h.succeed();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            } finally {
                forced.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
            }
        });
    }

    private static void buyFestivalTailoringStock(GameTestHelper h, ServerLevel level, List<BlockPos> stalls, String vendorName, Item expected, int cost) throws ReflectiveOperationException {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        String npcId = vendorName.toLowerCase(java.util.Locale.ROOT);
        var farmer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DesertTailor"));
        var data = PlayerDataManager.getPlayerData(farmer);
        data.addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT);
        try {
            clock.setCurrentTime(720);
            int stall = -1;
            for (int year = 1; year <= 80 && stall < 0; year++) {
                for (int day = 15; day <= 17 && stall < 0; day++) {
                    setDate(clock, (year - 1) * 112 + day);
                    stall = com.stardew.craft.festival.desert.DesertFestivalVendorService.vendorSlotFor(npcId);
                }
            }
            h.assertTrue(stall >= 0, "Absent festival vendor " + vendorName);
            var festival = com.stardew.craft.festival.FestivalRegistry.get("DesertFestival").orElseThrow();
            var session = com.stardew.craft.festival.FestivalWorldData.get(level)
                    .getOrCreateSession(festival, clock.getCurrentYear(), 0, clock.getCurrentDay());
            var priorPhase = session.phase();
            var stand = stalls.get(stall);
            level.getChunkAt(stand);
            // Villagers are singletons: a vendor already walking the valley staffs the stall in person.
            var resident = com.stardew.craft.npc.runtime.NpcSpawnManager.getTrackedNpc(level, npcId);
            boolean staffed = resident != null && resident.isAlive() && !resident.isRemoved();
            var vendor = staffed ? resident : new com.stardew.craft.entity.npc.StardewNpcEntity(
                    com.stardew.craft.entity.ModEntities.STARDEW_NPC.get(), level);
            var home = vendor.position();
            try {
                session.setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
                if (staffed) {
                    vendor.teleportTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5);
                } else {
                    vendor.setNpcId(npcId);
                    vendor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand));
                    h.assertTrue(level.addFreshEntity(vendor), "Could not place " + vendorName);
                }
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand.south(2)));
                h.assertTrue(com.stardew.craft.festival.desert.DesertFestivalService.isFestivalOpen(), "Festival not open for the dated session");
                h.assertTrue(PortEntities.canInteractWithBlock(farmer, stand.south(), 0), "Buyer out of reach of " + vendorName);
                h.assertTrue(level.getEntitiesOfClass(com.stardew.craft.entity.npc.StardewNpcEntity.class,
                        new net.minecraft.world.phys.AABB(stand).inflate(1.75, 2, 1.75)).contains(vendor), "Stall chunk is not tracking " + vendorName);
                String shop = "DesertFestival_" + vendorName, item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(expected).toString();
                h.assertTrue(com.stardew.craft.festival.desert.DesertFestivalVendorService.openVendorShop(farmer, stall),
                        "Could not open stall for " + vendorName);
                var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop,
                        com.stardew.craft.shop.ShopRegistry.get(shop), farmer);
                var row = stock.stream().filter(r -> item.equals(r.itemId()) && r.tradeItemCount() == cost
                        && "stardewcraft:calico_egg".equals(r.tradeItemId())).findFirst().orElseThrow();
                farmer.getInventory().add(new ItemStack(ModItems.CALICO_EGG.get(), cost));
                var context = serverContext(farmer);
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(new com.stardew.craft.network.payload.ShopPurchasePayload(
                        shop, stock.indexOf(row), item, 1), context);
                com.stardew.craft.network.payload.ShopPickupPayload.handle(
                        new com.stardew.craft.network.payload.ShopPickupPayload(item, 1, 0), context);
                h.assertTrue(farmer.getInventory().countItem(ModItems.CALICO_EGG.get()) == 0
                        && farmer.getInventory().getItem(0).is(expected), "Festival barter failed for " + item);
                if (expected instanceof com.stardew.craft.item.cosmetic.StardewHatItem) {
                    wearAndReopenHat(h, farmer, farmer.getInventory().removeItem(0, 1));
                }
            } finally {
                if (staffed) vendor.teleportTo(home.x, home.y, home.z);
                else vendor.discard();
                session.setPhase(priorPhase);
            }
        } finally {
            data.removeMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT);
            setDate(clock, date);
            clock.setCurrentTime(minute);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void mineralShirtsFromBlacksmithGeodes(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "StoneBlocks"));
        var sewing = new TailoringMenu(1, farmer.getInventory());
        sewing.getSlot(0).set(new ItemStack(ModItems.CLOTH.get()));
        for (Item buildingStone : List.of(Items.BASALT, Items.GRANITE, Items.CALCITE, Items.SANDSTONE)) {
            sewing.getSlot(1).set(new ItemStack(buildingStone));
            h.assertTrue(!sewing.validRecipe() && !sewing.clickMenuButton(farmer, 0),
                    "Building stone accepted as a geode mineral: " + buildingStone);
        }
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1229", ModItems.DOLL_SHIRT.get(), p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.ANCIENT_DOLL.get())),
                new FixedOutfit("(S)1229", ModItems.DOLL_SHIRT.get(), p -> fourCornersDoll(h, p)),
                new FixedOutfit("(S)1229", ModItems.DOLL_SHIRT.get(), p -> regionalArtifact(h, p, "town", "Town", ModItems.ANCIENT_DOLL.get())),
                new FixedOutfit("(S)1229", ModItems.DOLL_SHIRT.get(), p -> regionalArtifact(h, p, "forest", "Forest", ModItems.ANCIENT_DOLL.get())),
                new FixedOutfit("(S)1229", ModItems.DOLL_SHIRT.get(), p -> regionalArtifact(h, p, "mountain", "Mountain", ModItems.ANCIENT_DOLL.get())),
                new FixedOutfit("(S)1229", ModItems.DOLL_SHIRT.get(), p -> regionalArtifact(h, p, "bus_stop", "BusStop", ModItems.ANCIENT_DOLL.get())),
                new FixedOutfit("(S)1230", ModItems.JEWELRY_SHIRT.get(), p -> regionalArtifact(h, p, "forest", "Forest", ModItems.ELVISH_JEWELRY.get())),
                new FixedOutfit("(S)1230", ModItems.JEWELRY_SHIRT.get(), p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.ELVISH_JEWELRY.get())),
                new FixedOutfit("(S)1227", ModItems.ANTIQUITY_SHIRT.get(), p -> regionalArtifact(h, p, "town", "Town", ModItems.CHIPPED_AMPHORA.get())),
                new FixedOutfit("(S)1227", ModItems.ANTIQUITY_SHIRT.get(), p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.CHIPPED_AMPHORA.get())),
                new FixedOutfit("(S)1228", ModItems.SOFT_ARROW_SHIRT.get(), p -> regionalArtifact(h, p, "forest", "Forest", ModItems.ARROWHEAD.get())),
                new FixedOutfit("(S)1228", ModItems.SOFT_ARROW_SHIRT.get(), p -> regionalArtifact(h, p, "bus_stop", "BusStop", ModItems.ARROWHEAD.get())),
                new FixedOutfit("(S)1228", ModItems.SOFT_ARROW_SHIRT.get(), p -> regionalArtifact(h, p, "mountain", "Mountain", ModItems.ARROWHEAD.get())),
                new FixedOutfit("(S)1228", ModItems.SOFT_ARROW_SHIRT.get(), p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.ARROWHEAD.get())),
                new FixedOutfit("(S)1225", ModItems.HIGH_HEAT_SHIRT.get(), p -> {
                    com.stardew.craft.player.PlayerStardewDataAPI.applyStardewCraftingConditionUnlocks(p);
                    p.getInventory().add(ModItems.WOOD_NORMAL.toStack());
                    p.getInventory().add(new ItemStack(ModItems.SAP.get(), 2));
                    com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload.handle(
                            new com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload("torch", 1), serverContext(p));
                    var torch = p.containerMenu.getCarried();
                    h.assertTrue(torch.is(Items.TORCH) && torch.getCount() == 1 && p.getInventory().countItem(ModItems.SAP.get()) == 0
                            && p.getInventory().countItem(ModItems.WOOD_NORMAL.get()) == 0, "Default torch recipe failed");
                    p.containerMenu.setCarried(ItemStack.EMPTY);
                    return torch;
                }),
                new FixedOutfit("(S)1226", ModItems.FLAMES_SHIRT.get(), p -> cookFriendshipDish(h, p, "george", 7,
                        "friendshipRecipeGeorgeSpicyEel", "spicy_eel", "(O)226", "(O)148", "(O)260")),
                new FixedOutfit("(S)1226", ModItems.FLAMES_SHIRT.get(), p -> monsterDrop("serpent", 11,
                        FishPondQualifiedItemService.createItemStack("(O)226", 1).getItem())),
                new FixedOutfit("(S)1226", ModItems.FLAMES_SHIRT.get(), p -> monsterDrop("royal_serpent", 11,
                        FishPondQualifiedItemService.createItemStack("(O)226", 1).getItem())),
                new FixedOutfit("(S)1226", ModItems.FLAMES_SHIRT.get(), p -> desertBarter(h, p,
                        FishPondQualifiedItemService.createItemStack("(O)226", 1).getItem(), mineGem(h, p, "4", ModItems.RUBY.get()))),
                new FixedOutfit("(S)1221", ModItems.BELTED_COAT.get(), p -> cookFriendshipDish(h, p,
                        "demetrius", 7, "friendshipRecipeDemetriusAutumnsBounty", "autumn_s_bounty", "(O)235", "(O)280", "(O)276")),
                new FixedOutfit("(S)1219", ModItems.YOBA_SHIRT.get(), p -> monsterDrop("ghost", 0, ModItems.SOLAR_ESSENCE.get())),
                new FixedOutfit("(S)1219", ModItems.YOBA_SHIRT.get(), p -> buyKrobusEssence(h, p, ModItems.SOLAR_ESSENCE.get(), 80)),
                new FixedOutfit("(S)1215", ModItems.ARCANE_SHIRT.get(), p -> monsterDrop("shadow_brute", 0, ModItems.VOID_ESSENCE.get())),
                new FixedOutfit("(S)1215", ModItems.ARCANE_SHIRT.get(), p -> buyKrobusEssence(h, p, ModItems.VOID_ESSENCE.get(), 100)),
                new FixedOutfit("(S)1213", ModItems.CHEF_COAT.get(), p -> cookFriendshipDish(h, p,
                        "willy", 5, "friendshipRecipeWillyEscargot", "escargot", "(O)729", "(O)721", "(O)248")),
                new FixedOutfit("(S)1214", ModItems.SHIRT_O_THE_SEA.get(), p -> {
                    var hashbrowns = cookTvDish(h, p, "hashbrowns", "(O)210", "(O)192", "(O)247");
                    p.getInventory().add(hashbrowns);
                    return cookLevelThreeDish(h, p, com.stardew.craft.player.SkillType.FISHING,
                            "dish_o_the_sea", "(O)242", "(O)131", "(O)131");
                }),
                new FixedOutfit("(S)1211", ModItems.DARK_JACKET.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.FROZEN_TEAR.get())),
                new FixedOutfit("(S)1211", ModItems.DARK_JACKET.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.FROZEN_TEAR.get())),
                new FixedOutfit("(S)1211", ModItems.DARK_JACKET.get(), p -> monsterDrop("dust_sprite", 34, ModItems.FROZEN_TEAR.get())),
                new FixedOutfit("(S)1211", ModItems.DARK_JACKET.get(), p -> collectMineral(h, p, ModItems.FROZEN_TEAR.get())),
                new FixedOutfit("(S)1212", ModItems.SUNSET_SHIRT.get(), p -> cookTvDish(h, p,
                        "glazed_yams", "(O)208", "(O)280", "(O)245")),
                new FixedOutfit("(S)1207", ModItems.SLIME_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.PETRIFIED_SLIME.get())),
                new FixedOutfit("(S)1207", ModItems.SLIME_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.PETRIFIED_SLIME.get())),
                new FixedOutfit("(S)1208", ModItems.EXCAVATOR_SHIRT.get(), p -> mineDrop(816, 308, ModItems.NAUTILUS_FOSSIL.get())),
                new FixedOutfit("(S)1208", ModItems.EXCAVATOR_SHIRT.get(), p -> mineDrop(817, 152, ModItems.AMPHIBIAN_FOSSIL.get())),
                new FixedOutfit("(S)1208", ModItems.EXCAVATOR_SHIRT.get(), p -> mineDrop(816, 63, ModItems.PALM_FOSSIL.get())),
                new FixedOutfit("(S)1208", ModItems.EXCAVATOR_SHIRT.get(), p -> mineDrop(817, 3, ModItems.TRILOBITE.get())),
                new FixedOutfit("(S)1205", ModItems.GREEN_THUMB_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.JAMBORITE.get())),
                new FixedOutfit("(S)1205", ModItems.GREEN_THUMB_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.JAMBORITE.get())),
                new FixedOutfit("(S)1206", ModItems.BANDANA_SHIRT_1206.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.FLUORAPATITE.get())),
                new FixedOutfit("(S)1206", ModItems.BANDANA_SHIRT_1206.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.FLUORAPATITE.get())),
                new FixedOutfit("(S)1203", ModItems.BANDANA_SHIRT_1203.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.KYANITE.get())),
                new FixedOutfit("(S)1203", ModItems.BANDANA_SHIRT_1203.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.KYANITE.get())),
                new FixedOutfit("(S)1204", ModItems.VACATION_SHIRT.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_COCONUT.get(), "(O)88")),
                new FixedOutfit("(S)1204", ModItems.VACATION_SHIRT.get(), p -> buyMondayCoconut(h, p)),
                new FixedOutfit("(S)1201", ModItems.CLASSY_TOP_M.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.HELVITE.get())),
                new FixedOutfit("(S)1201", ModItems.CLASSY_TOP_M.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.HELVITE.get())),
                new FixedOutfit("(S)1199", ModItems.TOGA_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.MARBLE.get())),
                new FixedOutfit("(S)1199", ModItems.TOGA_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.MARBLE.get())),
                new FixedOutfit("(S)1197", ModItems.PURPLE_BLOUSE.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.FIRE_OPAL.get())),
                new FixedOutfit("(S)1197", ModItems.PURPLE_BLOUSE.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.FIRE_OPAL.get())),
                new FixedOutfit("(S)1198", ModItems.VINTAGE_POLO.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.HEMATITE.get())),
                new FixedOutfit("(S)1198", ModItems.VINTAGE_POLO.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.HEMATITE.get())),
                new FixedOutfit("(S)1195", ModItems.BANDANA_SHIRT_1195.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.JASPER.get())),
                new FixedOutfit("(S)1195", ModItems.BANDANA_SHIRT_1195.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.JASPER.get())),
                new FixedOutfit("(S)1193", ModItems.OCEAN_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.OCEAN_STONE.get())),
                new FixedOutfit("(S)1193", ModItems.OCEAN_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.OCEAN_STONE.get())),
                new FixedOutfit("(S)1192", ModItems.JESTER_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.PYRITE.get())),
                new FixedOutfit("(S)1192", ModItems.JESTER_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.PYRITE.get())),
                new FixedOutfit("(S)1189", ModItems.GREEN_BELTED_SHIRT_1189.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.MALACHITE.get())),
                new FixedOutfit("(S)1189", ModItems.GREEN_BELTED_SHIRT_1189.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.MALACHITE.get())),
                new FixedOutfit("(S)1190", ModItems.HAPPY_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.LEMON_STONE.get())),
                new FixedOutfit("(S)1190", ModItems.HAPPY_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.LEMON_STONE.get())),
                new FixedOutfit("(S)1187", ModItems.LEAFY_TOP.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.JAGOITE.get())),
                new FixedOutfit("(S)1187", ModItems.LEAFY_TOP.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.JAGOITE.get())),
                new FixedOutfit("(S)1188", ModItems.GOODNIGHT_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.LUNARITE.get())),
                new FixedOutfit("(S)1188", ModItems.GOODNIGHT_SHIRT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.LUNARITE.get())),
                new FixedOutfit("(S)1183", ModItems.GRAY_SUIT.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.ESPERITE.get())),
                new FixedOutfit("(S)1183", ModItems.GRAY_SUIT.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.ESPERITE.get())),
                new FixedOutfit("(S)1181", ModItems.SHIRT_1181.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.BARYTE.get())),
                new FixedOutfit("(S)1181", ModItems.SHIRT_1181.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.BARYTE.get())),
                new FixedOutfit("(S)1182", ModItems.SHIRT_1182.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.CALCITE.get())),
                new FixedOutfit("(S)1182", ModItems.SHIRT_1182.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.CALCITE.get())),
                new FixedOutfit("(S)1101", ModItems.SHIRT_1101.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.BIXITE.get())),
                new FixedOutfit("(S)1102", ModItems.SHIRT_1102.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.LIMESTONE_MINERAL.get())),
                new FixedOutfit("(S)1103", ModItems.SHIRT_1103.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.GHOST_CRYSTAL.get())),
                new FixedOutfit("(S)1104", ModItems.SHIRT_1104.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.GEMINITE.get())),
                new FixedOutfit("(S)1107", ModItems.SHIRT_1107.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.NEKOITE.get())),
                new FixedOutfit("(S)1113", ModItems.SHIRT_1113.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.DOLOMITE.get())),
                new FixedOutfit("(S)1115", ModItems.SHIRT_1115.get(), p -> crackGeode(h, p,
                        ModItems.FROZEN_GEODE.get(), ModItems.AERINITE.get())),
                new FixedOutfit("(S)1122", ModItems.SHIRT_1122.get(), p -> crackGeode(h, p,
                        ModItems.GEODE.get(), ModItems.GRANITE.get()))));
    }

    private static void verifyArtifactEntry(GameTestHelper h, String group, Item artifact) {
        var spot = com.stardew.craft.manager.ArtifactDropService.artifactSpotSnapshot().stream()
                .filter(pool -> pool.group().equals(group)).findFirst().orElseThrow();
        h.assertTrue(spot.entries().stream().flatMap(entry -> entry.items().stream())
                .anyMatch(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(artifact)::equals),
                "Missing " + group + " artifact spot entry for " + artifact);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void ancientDrumsAndGoldenRelicsMakeClothing(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var drum = ModItems.ANCIENT_DRUM.get();
        var mantle = ModItems.REGAL_MANTLE.get();
        var relic = ModItems.GOLDEN_RELIC.get();
        var shirt = ModItems.RELIC_SHIRT.get();
        for (var container : List.of(ModItems.ARTIFACT_TROVE.get(), ModItems.FROZEN_GEODE.get(), ModItems.OMNI_GEODE.get())) {
            outfits.add(new FixedOutfit("(S)1243", mantle, p -> crackGeode(h, p, container, drum)));
        }
        outfits.add(new FixedOutfit("(S)1243", mantle, p -> regionalArtifact(h, p, "bus_stop", "BusStop", drum)));
        outfits.add(new FixedOutfit("(S)1243", mantle, p -> regionalArtifact(h, p, "town", "Town", drum)));
        outfits.add(new FixedOutfit("(S)1243", mantle, p -> regionalArtifact(h, p, "forest", "Forest", drum)));
        outfits.add(new FixedOutfit("(S)1244", shirt, p -> regionalArtifact(h, p, "desert", "Desert", relic)));
        outfits.add(new FixedOutfit("(S)1244", shirt, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), relic)));
        verifyArtifactEntry(h, "UndergroundMine", drum);
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void troutSoupAndBoneFluteBecomeClothes(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var soup = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("219")).getItem();
        var ranger = ModItems.RANGER_UNIFORM.get();
        var vest = ModItems.BLUE_LONG_VEST.get();
        var flute = ModItems.BONE_FLUTE.get();
        outfits.add(new FixedOutfit("(S)1241", ranger, p -> buyStock(h, p, "FishShop", soup, 250)));
        outfits.add(new FixedOutfit("(S)1241", ranger, p -> cookTvDish(h, p, "trout_soup", "(O)219", "(O)138", "(O)153")));
        addTreasureOutfits(h, outfits, "(S)1242", vest, flute);
        outfits.add(new FixedOutfit("(S)1242", vest, p -> regionalArtifact(h, p, "forest", "Forest", flute)));
        outfits.add(new FixedOutfit("(S)1242", vest, p -> regionalArtifact(h, p, "town", "Town", flute)));
        outfits.add(new FixedOutfit("(S)1242", vest, p -> regionalArtifact(h, p, "mountain", "Mountain", flute)));
        verifyArtifactEntry(h, "UndergroundMine", flute);
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void beachArtifactsMakeUniforms(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var anchor = ModItems.ANCHOR.get();
        var captain = ModItems.CAPTAINS_UNIFORM.get();
        var glass = ModItems.GLASS_SHARDS.get();
        var officer = ModItems.OFFICER_UNIFORM.get();
        addTreasureOutfits(h, outfits, "(S)1239", captain, anchor);
        addTreasureOutfits(h, outfits, "(S)1240", officer, glass);
        outfits.add(new FixedOutfit("(S)1239", captain, p -> regionalArtifact(h, p, "beach", "Beach", anchor)));
        outfits.add(new FixedOutfit("(S)1240", officer, p -> regionalArtifact(h, p, "beach", "Beach", glass)));
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void fishingAchievementsUnlockTheTwoHatMouseCaps(GameTestHelper h) {
        checkFishingHat(h, 10, 24, ModItems.SOU_WESTER.get(), 1000);
        checkFishingHat(h, 24, 25, ModItems.OFFICIAL_CAP.get(), 2000);
        h.succeed();
    }

    private static void checkFishingHat(GameTestHelper h, int count, int achievement, Item hat, int price) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Mariner"));
        var data = PlayerDataManager.getPlayerData(farmer);
        var fish = VanillaObjectCatalog.entriesForCollection(1).stream().map(VanillaObjectCatalog::stackFor)
                .filter(stack -> !stack.isEmpty()).map(ItemStack::getItem).distinct().limit(count).toList();
        h.assertTrue(fish.size() == count, "Not enough registered fish species");
        for (var item : fish.subList(0, count - 1)) {
            com.stardew.craft.fishing.server.FishingCatchProgress.record(farmer, new ItemStack(item), 2);
        }
        var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(hat).toString();
        h.assertTrue(!com.stardew.craft.player.HatShopAchievements.earned(data, achievement)
                && com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer).stream()
                .noneMatch(row -> row.itemId().equals(id)), "Fishing hat unlocked early: " + id);
        com.stardew.craft.fishing.server.FishingCatchProgress.record(farmer, new ItemStack(com.stardew.craft.port.PortJava.getLast(fish)), 1);
        h.assertTrue(com.stardew.craft.player.HatShopAchievements.earned(data, achievement), "Missing achievement " + achievement);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.offset(0, 0, 1)));
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat mouse counter did not open");
            var purchase = buyStock(h, farmer, "HatMouse", hat, price);
            h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, purchase) && data.getEquippedHatStack().is(hat),
                    "Purchased fishing hat could not be equipped: " + id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void ancientSeedsAndDriedStarfishMakeClothing(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var seed = ModItems.ANCIENT_SEED.get();
        var suit = ModItems.BROWN_SUIT.get();
        var starfish = ModItems.DRIED_STARFISH.get();
        var golden = ModItems.GOLDEN_SHIRT.get();
        addTreasureOutfits(h, outfits, "(S)1237", suit, seed);
        addTreasureOutfits(h, outfits, "(S)1238", golden, starfish);
        outfits.add(new FixedOutfit("(S)1237", suit, p -> regionalArtifact(h, p, "forest", "Forest", seed)));
        outfits.add(new FixedOutfit("(S)1237", suit, p -> regionalArtifact(h, p, "mountain", "Mountain", seed)));
        outfits.add(new FixedOutfit("(S)1238", golden, p -> regionalArtifact(h, p, "beach", "Beach", starfish)));
        for (var bug : List.of("bug", "armored_bug", "fly", "grub")) {
            outfits.add(new FixedOutfit("(S)1237", suit, p -> monsterDrop(bug, bug.equals("grub") ? 52 : 91, seed)));
        }
        outfits.add(new FixedOutfit("(S)1237", suit, p -> {
            var menu = new TailoringMenu(1, p.getInventory());
            var packet = ModItems.ANCIENT_FRUIT_SEEDS.toStack();
            menu.getSlot(0).set(ModItems.CLOTH.toStack());
            menu.getSlot(1).set(packet.copy());
            h.assertTrue(!menu.preview().is(suit), "A seed packet counted as the seed artifact");
            var local = new BlockPos(4, 2, 4);
            h.setBlock(local, ModBlocks.DECONSTRUCTOR.get());
            var pos = h.absolutePos(local);
            var level = h.getLevel();
            var machine = (com.stardew.craft.blockentity.ReclamationMachineBlockEntity) level.getBlockEntity(pos);
            var clock = StardewTimeManager.get();
            int previous = clock.getCurrentTime();
            try {
                clock.setCurrentTime(360);
                h.assertTrue(machine.tryInsert(packet, p) && packet.isEmpty() && machine.getRemainingAbsMinutes() == 60,
                        "Deconstructor rejected the seed packet");
                clock.setCurrentTime(420);
                com.stardew.craft.blockentity.ReclamationMachineBlockEntity.serverTick(level, pos, level.getBlockState(pos), machine);
                var artifact = machine.harvestOne();
                h.assertTrue(artifact.is(seed) && artifact.getCount() == 1, "Seed packet did not return one ancient seed");
                return artifact;
            } finally {
                clock.setCurrentTime(previous);
            }
        }));
        verifyFixedOutfits(h, outfits);
    }

    private static void addTreasureOutfits(GameTestHelper h, List<FixedOutfit> cases, String id, Item garment, Item artifact) {
        var loot = new com.stardew.craft.fishing.data.TreasureLootManager();
        loot.loadFromBundledData();
        cases.add(new FixedOutfit(id, garment, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), artifact)));
        for (boolean golden : List.of(false, true)) {
            cases.add(new FixedOutfit(id, garment, p -> fishingChestArtifact(loot, p, golden, artifact)));
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fluffyAndSauceStainedShirts(GameTestHelper h) {
        var statue = ModItems.CHICKEN_STATUE.get();
        var fluffy = ModItems.FLUFFY_SHIRT.get();
        var stained = ModItems.SAUCE_STAINED_SHIRT.get();
        var spaghetti = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("224")).getItem();
        var loot = new com.stardew.craft.fishing.data.TreasureLootManager();
        loot.loadFromBundledData();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1235", fluffy, p -> farmArtifact(h, p, statue)),
                new FixedOutfit("(S)1235", fluffy, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), statue)),
                new FixedOutfit("(S)1235", fluffy, p -> fishingChestArtifact(loot, p, false, statue)),
                new FixedOutfit("(S)1235", fluffy, p -> fishingChestArtifact(loot, p, true, statue)),
                new FixedOutfit("(S)1236", stained, p -> cookFriendshipDish(h, p, "lewis", 3,
                        "friendshipRecipeLewisSpaghetti", "spaghetti", "(O)224", "(O)246", "(O)256")),
                new FixedOutfit("(S)1236", stained, p -> buyStock(h, p, "Saloon", spaghetti, 240))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void rustyArtifactsAndBugSteakMakeClothing(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var loot = new com.stardew.craft.fishing.data.TreasureLootManager();
        loot.loadFromBundledData();
        record Pattern(String sourceId, Item shirt, Item artifact, String region, String place) {}
        for (var pattern : List.of(
                new Pattern("(S)1233", ModItems.RUSTY_SHIRT.get(), ModItems.RUSTY_SPOON.get(), "town", "Town"),
                new Pattern("(S)1234", ModItems.CIRCUITBOARD_SHIRT.get(), ModItems.RUSTY_COG.get(), "mountain", "Mountain"))) {
            outfits.add(new FixedOutfit(pattern.sourceId(), pattern.shirt(),
                    p -> regionalArtifact(h, p, pattern.region(), pattern.place(), pattern.artifact())));
            outfits.add(new FixedOutfit(pattern.sourceId(), pattern.shirt(),
                    p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), pattern.artifact())));
            for (boolean golden : List.of(false, true)) {
                outfits.add(new FixedOutfit(pattern.sourceId(), pattern.shirt(),
                        p -> fishingChestArtifact(loot, p, golden, pattern.artifact())));
            }
        }
        outfits.add(new FixedOutfit("(H)89", ModItems.GOGGLES.get(), p -> {
            var data = PlayerDataManager.getPlayerData(p);
            h.assertTrue(!data.isRecipeUnlocked("bug_steak"), "Bug steak known before combat level one");
            com.stardew.craft.player.PlayerStardewDataAPI.addExperience(p, com.stardew.craft.player.SkillType.COMBAT, 100);
            var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(p);
            com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(p, levels);
            h.assertTrue(data.isRecipeUnlocked("bug_steak"), "Combat level one did not unlock bug steak");
            for (int seed = 0; seed < 10; seed++) {
                p.getInventory().add(monsterDrop("bug", seed, ModItems.BUG_MEAT.get()));
            }
            com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload.handle(
                    new com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload("bug_steak", 1), serverContext(p));
            var steak = p.containerMenu.getCarried();
            h.assertTrue(steak.is(ModItems.BUG_STEAK.get()) && p.getInventory().countItem(ModItems.BUG_MEAT.get()) == 0,
                    "Ten bug meat should make a steak");
            p.containerMenu.setCarried(ItemStack.EMPTY);
            return steak;
        }));
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void canvasJacketAndTrashCanShirt(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var stick = ModItems.CHEWING_STICK.get();
        var jacket = ModItems.CANVAS_JACKET.get();
        outfits.add(new FixedOutfit("(S)1231", jacket, p -> regionalArtifact(h, p, "town", "Town", stick)));
        outfits.add(new FixedOutfit("(S)1231", jacket, p -> regionalArtifact(h, p, "forest", "Forest", stick)));
        outfits.add(new FixedOutfit("(S)1231", jacket, p -> regionalArtifact(h, p, "mountain", "Mountain", stick)));
        outfits.add(new FixedOutfit("(S)1231", jacket, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), stick)));
        outfits.add(new FixedOutfit("(S)1231", jacket, p -> monsterDrop("duggy", 34, stick)));
        var loot = new com.stardew.craft.fishing.data.TreasureLootManager();
        loot.loadFromBundledData();
        for (boolean golden : List.of(false, true)) {
            outfits.add(new FixedOutfit("(S)1231", jacket, p -> fishingChestArtifact(loot, p, golden, stick)));
        }
        var junk = new java.util.LinkedHashMap<Item, ItemStack>();
        var random = RandomSource.create(1232);
        for (int n = 0; n < 100; n++) {
            var caught = com.stardew.craft.fishing.data.FishingDataManager.get().getRandomJunk(random);
            junk.putIfAbsent(caught.getItem(), caught);
        }
        for (Item item : List.of(ModItems.TRASH.get(), ModItems.DRIFTWOOD.get(), ModItems.BROKEN_GLASSES.get(),
                ModItems.BROKEN_CD.get(), ModItems.SOGGY_NEWSPAPER.get(), ModItems.JOJA_COLA.get())) {
            h.assertTrue(junk.containsKey(item), "Missing fishing junk " + item);
            boolean cola = item == ModItems.JOJA_COLA.get();
            outfits.add(new FixedOutfit(cola ? "(S)1105" : "(S)1232",
                    cola ? ModItems.SHIRT_1105.get() : ModItems.TRASH_CAN_SHIRT.get(), p -> junk.get(item).copy()));
        }
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void rareDiscsFromTroveBatAndFishingMakeNavyTuxedos(GameTestHelper h) {
        var loot = new com.stardew.craft.fishing.data.TreasureLootManager();
        loot.loadFromBundledData();
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var jacket = ModItems.NAVY_TUXEDO.get();
        outfits.add(new FixedOutfit("(S)1185", jacket, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.RARE_DISC.get())));
        outfits.add(new FixedOutfit("(S)1185", jacket, p -> {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(3, 2, 4));
            var bat = com.stardew.craft.entity.ModEntities.BAT.get().create(level);
            bat.setPos(pos.getCenter());
            bat.getRandom().setSeed(1360);
            bat.initialize(com.stardew.craft.monster.MonsterSpawnContext.capture(level,
                    com.stardew.craft.monster.MonsterSpawnContext.Source.ORDINARY_MINE, 35));
            h.assertTrue(bat.monsterState().bornDrops().contains("stardewcraft:rare_disc"), "Bat spawn roll: " + bat.monsterState().bornDrops());
            h.assertTrue(com.stardew.craft.monster.MonsterFactory.add(level, bat), "Could not spawn bat");
            bat.setHealth(1);
            p.setPos(bat.position().add(0, 0, 1));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.RUSTY_SWORD.toStack());
            MineStoneGameTests.withMiningDataLevel(h, () -> p.attack(bat));
            h.assertTrue(!bat.isAlive(), "Bat survived the sword");
            return takeMaterialDrop(h, bat.blockPosition(), ModItems.RARE_DISC.get(), 1);
        }));
        for (boolean golden : List.of(false, true)) {
            for (Item artifact : List.of(ModItems.ANCIENT_DOLL.get(), ModItems.ELVISH_JEWELRY.get())) {
                boolean doll = artifact == ModItems.ANCIENT_DOLL.get();
                outfits.add(new FixedOutfit(doll ? "(S)1229" : "(S)1230", doll ? ModItems.DOLL_SHIRT.get() : ModItems.JEWELRY_SHIRT.get(),
                        p -> fishingChestArtifact(loot, p, golden, artifact)));
            }
            outfits.add(new FixedOutfit("(S)1185", jacket, p -> {
                var random = RandomSource.create(108);
                for (int n = 0; n < 100; n++) {
                    h.assertTrue(loot.generateTreasure(2, golden, random, 5, 0, p).stream()
                            .noneMatch(drop -> drop.is(ModItems.RARE_DISC.get())), "Disc before finding an artifact");
                }
                com.stardew.craft.museum.MuseumQuestService.onItemReceived(p, ModItems.RUSTY_SPUR.toStack());
                for (int n = 0; n < 100; n++) {
                    h.assertTrue(loot.generateTreasure(1, golden, random, 5, 0, p).stream()
                            .noneMatch(drop -> drop.is(ModItems.RARE_DISC.get())), "Disc below fishing level two");
                }
                return fishingChestArtifact(loot, p, golden, ModItems.RARE_DISC.get());
            }));
        }
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void fishingChestDollsAndCookedEggsMakeTheirOwnShirts(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        var loot = new com.stardew.craft.fishing.data.TreasureLootManager();
        loot.loadFromBundledData();
        for (boolean yellow : List.of(false, true)) {
            var doll = yellow ? ModItems.STRANGE_DOLL_YELLOW.get() : ModItems.STRANGE_DOLL_GREEN.get();
            for (boolean golden : List.of(false, true)) {
                cases.add(new FixedOutfit(yellow ? "(S)1245" : "(S)1135",
                        yellow ? ModItems.BOBO_SHIRT.get() : ModItems.WUMBUS_SHIRT.get(), farmer -> {
                    var random = RandomSource.create(203);
                    for (int chest = 0; chest < 12000; chest++) {
                        for (var drop : loot.generateTreasure(10, golden, random, 5, 0, farmer)) {
                            if (drop.is(doll)) return drop.copyWithCount(1);
                        }
                    }
                    throw new AssertionError("Doll missing from fishing chests: " + doll + " golden=" + golden);
                }));
            }
        }
        for (String group : List.of("Farm", "Town", "Mountain", "Forest", "BusStop", "Beach", "UndergroundMine")) {
            verifyArtifactEntry(h, group, ModItems.STRANGE_DOLL_YELLOW.get());
        }
        for (String egg : List.of("176", "174", "180", "182", "305", "442", "289", "928")) {
            cases.add(new FixedOutfit("(S)1246", ModItems.FRIED_EGG_SHIRT.get(),
                    p -> cook(h, p, "fried_egg", "(O)194", "(O)" + egg)));
        }
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 440)
    public static void noteEighteenYieldsOneDollForBoboShirt(GameTestHelper h) {
        var pos = new BlockPos(-187, 63, -144);
        var level = h.getLevel();
        var chunk = new net.minecraft.world.level.ChunkPos(pos);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> {
            if (h.getTick() < 390) h.assertTrue(level.isNaturalSpawningAllowed(pos), "Waiting for desert note site");
        }).thenExecute(() -> {
            try {
                h.assertTrue(level.isNaturalSpawningAllowed(pos), "Desert note site did not load");
                verifyFixedOutfits(h, List.of(new FixedOutfit("(S)1245", ModItems.BOBO_SHIRT.get(),
                        p -> digYellowDoll(h, p, pos))));
            } finally {
                if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    private static ItemStack digYellowDoll(GameTestHelper h, FakePlayer p, BlockPos pos) {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var level = valley.level;
            var prior = level.getBlockState(pos);
            // The desert map uses the mod's terrain sand, not vanilla sand.
            var sand = com.stardew.craft.block.ModBlocks.SAND.get().defaultBlockState();
            try {
                level.setBlock(pos, sand, 2);
                p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.above()));
                h.assertTrue(!SecretNoteBuriedTreasureService.canDig(p, pos, sand), "Doll accessible before note 18");
                SecretNoteService.grantMagnifyingGlass(p);
                var data = PlayerDataManager.getPlayerData(p);
                SecretNoteService.unseenNotes(p).stream().filter(e -> e.getValue().vanillaNumber() != 18)
                        .forEach(e -> data.markSecretNoteSeen(e.getKey().toString()));
                var rng = RandomSource.create(18);
                ItemStack note = ItemStack.EMPTY;
                for (int attempt = 0; attempt < 128 && note.isEmpty(); attempt++) note = SecretNoteService.tryCreateUnseenNote(p, rng);
                h.assertTrue(!note.isEmpty() && SecretNoteService.readOne(p, note), "Failed to read note 18");
                h.assertTrue(!com.stardew.craft.item.tool.HoeItem.deniedOutsideFarm(p, pos),
                        "A charged hoe cannot dig note 18 in survival");
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                p.setItemInHand(hand, ModItems.HOE.toStack());
                var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
                p.getItemInHand(hand).useOn(new net.minecraft.world.item.context.UseOnContext(p, hand, hit));
                h.assertTrue(data.hasMailFlag("SecretNote18_done") && !SecretNoteBuriedTreasureService.canDig(p, pos, sand),
                        "Note 18 must pay out once");
                return takeMaterialDrop(h, pos.above(), ModItems.STRANGE_DOLL_YELLOW.get(), 1);
            } finally {
                level.setBlock(pos, prior, 2);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void survivalBurgersFromCookingAndBeachCratesMakeShirts(GameTestHelper h) {
        var garment = ModItems.BURGER_SHIRT.get();
        verifyFixedOutfits(h, List.of(new FixedOutfit("(S)1247", garment, p -> {
            var skill = com.stardew.craft.player.SkillType.FORAGING;
            var data = PlayerDataManager.getPlayerData(p);
            com.stardew.craft.player.PlayerStardewDataAPI.addExperience(p, skill, 4800);
            var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(p);
            com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(p, levels);
            h.assertTrue(data.getRawSkillLevel(skill) == 7 && !data.isRecipeUnlocked("survival_burger"), "Burger unlocked before foraging eight");
            com.stardew.craft.player.PlayerStardewDataAPI.addExperience(p, skill, 2100);
            levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(p);
            com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(p, levels);
            h.assertTrue(data.getRawSkillLevel(skill) == 8 && data.isRecipeUnlocked("survival_burger"), "Foraging eight did not teach the burger");
            return cook(h, p, "survival_burger", "(O)241", "(O)216", "(O)78", "(O)272");
        }), new FixedOutfit("(S)1247", garment, p -> beachCrateFood(h, p, "241", 1))));
    }

    private static ItemStack beachCrateFood(GameTestHelper h, FakePlayer farmer, String foodId, int day) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        var food = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey(foodId)).getItem();
        var state = ModBlocks.SUPPLY_CRATE.get().defaultBlockState();
        var origin = h.absolutePos(new BlockPos(1, 2, 1));
        try {
            setDate(clock, day);
            for (int tile = 0; tile < 256; tile++) {
                var pos = origin.offset(tile % 16, 0, tile / 16);
                for (var drop : net.minecraft.world.level.block.Block.getDrops(state, h.getLevel(), pos, null, farmer, ModItems.AXE.toStack())) {
                    if (drop.is(food)) return drop.copyWithCount(1);
                }
            }
            throw new AssertionError("Beach crate reward pool did not yield " + foodId);
        } finally {
            setDate(clock, date);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void cauliflowerAndCarpDishesMakeTheirPrintedShirts(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1249", ModItems.TOASTED_SHIRT.get(), p -> cookFriendshipDish(h, p, "pam", 3,
                        "friendshipRecipePamCheeseCauliflower", "cheese_cauliflower", "(O)197", "(O)190", "(O)424")),
                new FixedOutfit("(S)1250", ModItems.CARP_SHIRT.get(), p -> cookTvDish(h, p,
                        "carp_surprise", "(O)209", "(O)142", "(O)142", "(O)142", "(O)142")),
                new FixedOutfit("(S)1249", ModItems.TOASTED_SHIRT.get(), p -> buyDailyDish(h, p, "197")),
                new FixedOutfit("(S)1250", ModItems.CARP_SHIRT.get(), p -> buyDailyDish(h, p, "209")),
                new FixedOutfit("(S)1246", ModItems.FRIED_EGG_SHIRT.get(), p -> buyDailyDish(h, p, "194"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void hashbrownsAndTortillasMakeTheirPrintedShirts(GameTestHelper h) {
        var flannel = ModItems.RED_FLANNEL_SHIRT.get();
        var tortilla = ModItems.TORTILLA_SHIRT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1251", flannel, p -> cookTvDish(h, p, "hashbrowns", "(O)210", "(O)192", "(O)247")),
                new FixedOutfit("(S)1252", tortilla, p -> cookTvDish(h, p, "tortilla", "(O)229", "(O)270")),
                new FixedOutfit("(S)1251", flannel, p -> cookSaloonRecipe(h, p, "hashbrowns", 50, "(O)210", "(O)192", "(O)247")),
                new FixedOutfit("(S)1252", tortilla, p -> cookSaloonRecipe(h, p, "tortilla", 100, "(O)229", "(O)270")),
                new FixedOutfit("(S)1251", flannel, p -> buyDailyDish(h, p, "210")),
                new FixedOutfit("(S)1252", tortilla, p -> buyDailyDish(h, p, "229"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 70)
    public static void flourSugarAndLavaEelsMakeFestivalClothing(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        for (boolean sugar : List.of(false, true)) {
            var id = sugar ? "(S)1254" : "(S)1253";
            var garment = sugar ? ModItems.SUGAR_SHIRT.get() : ModItems.WARM_FLANNEL_SHIRT.get();
            var food = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey(sugar ? "245" : "246")).getItem();
            cases.add(new FixedOutfit(id, garment, p -> buyStock(h, p, "SeedShop", food, 100)));
            cases.add(new FixedOutfit(id, garment, p -> buyStock(h, p, "JojaMart", food, 125)));
            cases.add(new FixedOutfit(id, garment, p -> {
                PlayerDataManager.getPlayerData(p).addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.JOJA_MEMBER);
                return buyStock(h, p, "JojaMart", food, 100);
            }));
        }
        cases.add(new FixedOutfit("(H)45", ModItems.LOGO_CAP.get(), p -> pondCatch(h, p, ModItems.LAVA_EEL.get())));
        cases.add(new FixedOutfit("(H)45", ModItems.LOGO_CAP.get(), p -> {
            try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
                valley.dimension.set(valley.level, com.stardew.craft.core.ModDimensions.GINGER_CALDERA);
                var tile = new BlockPos(24, 93, 24);
                p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(tile));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.IRIDIUM_ROD.toStack());
                PlayerDataManager.getPlayerData(p).addFishCatchCount("stardewcraft:sunfish", 1);
                var fishing = com.stardew.craft.fishing.data.FishingDataManager.get();
                var rng = RandomSource.create(45);
                for (int cast = 0; cast < 300; cast++) {
                    var catchable = fishing.selectFish(p, valley.level, tile, 4, rng);
                    if (catchable.isPresent() && catchable.get().stack().is(ModItems.LAVA_EEL.get())) return catchable.get().stack();
                }
                throw new AssertionError("Caldera rod selection did not yield a lava eel");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }));
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void superMealsAndCookingOilMakeShirts(GameTestHelper h) {
        var green = ModItems.GREEN_FLANNEL_SHIRT.get();
        var stained = ModItems.OIL_STAINED_SHIRT.get();
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear();
        try {
            clock.setCurrentYear(Math.max(year, 2));
            verifyFixedOutfits(h, List.of(
                    new FixedOutfit("(S)1255", green, p -> cookFriendshipDish(h, p, "kent", 7,
                            "friendshipRecipeKentSuperMeal", "super_meal", "(O)237", "(O)278", "(O)282", "(O)274")),
                    new FixedOutfit("(S)1255", green, p -> buyDailyDish(h, p, "237")),
                    new FixedOutfit("(S)1255", green, p -> beachCrateFood(h, p, "237", 57)),
                    new FixedOutfit("(S)1256", stained, p -> buyStock(h, p, "SeedShop", ModItems.OIL.get(), 200)),
                    new FixedOutfit("(S)1256", stained, p -> pressOil(h, p, ModItems.CORN.toStack(), 1000)),
                    new FixedOutfit("(S)1256", stained, p -> pressOil(h, p, ModItems.SUNFLOWER.toStack(), 60)),
                    new FixedOutfit("(S)1256", stained, p -> pressOil(h, p, ModItems.SUNFLOWER_SEEDS.toStack(), 3200)),
                    new FixedOutfit("(S)1256", stained, p -> beachCrateFood(h, p, "247", 57)),
                    new FixedOutfit("(S)1253", ModItems.WARM_FLANNEL_SHIRT.get(), p -> beachCrateFood(h, p, "246", 57)),
                    new FixedOutfit("(S)1254", ModItems.SUGAR_SHIRT.get(), p -> beachCrateFood(h, p, "245", 57))));
        } finally {
            clock.setCurrentYear(year);
        }
    }

    private static ItemStack pressOil(GameTestHelper h, FakePlayer farmer, ItemStack seedOrCrop, int duration) {
        return pressOil(h, farmer, seedOrCrop, duration, ModItems.OIL.get());
    }

    private static ItemStack pressOil(GameTestHelper h, FakePlayer farmer, ItemStack input, int duration, Item expected) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), time = clock.getCurrentTime();
        var local = new BlockPos(3, 2, 3);
        h.setBlock(local, ModBlocks.OIL_MAKER.get());
        var pos = h.absolutePos(local);
        var press = (com.stardew.craft.blockentity.OilMakerBlockEntity) h.getLevel().getBlockEntity(pos);
        try {
            clock.setCurrentTime(StardewTimeManager.MORNING_START + 10);
            h.assertTrue(press.tryInsert(input, farmer) && input.isEmpty()
                    && press.getRemainingAbsMinutes() == duration, "Incorrect oil press input or duration");
            int perDay = com.stardew.craft.blockentity.TimedProductionBlockEntity.EFFECTIVE_MINUTES_PER_DAY;
            setDate(clock, date + (duration + 10) / perDay);
            int finish = StardewTimeManager.MORNING_START + (duration + 10) % perDay;
            clock.setCurrentTime(finish - 1);
            h.assertTrue(press.harvestOne().isEmpty(), "Oil could be taken early");
            clock.setCurrentTime(finish);
            com.stardew.craft.blockentity.OilMakerBlockEntity.serverTick(h.getLevel(), pos, press.getBlockState(), press);
            var oil = press.harvestOne();
            h.assertTrue(oil.is(expected) && press.harvestOne().isEmpty(), "Oil collection failed");
            return oil;
        } finally {
            setDate(clock, date);
            clock.setCurrentTime(time);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void slayerGoalsAwardAndUnlockGuildHats(GameTestHelper h) throws ReflectiveOperationException {
        record GuildHat(String goal, Item item, int threshold) {}
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var shop = com.stardew.craft.shop.ShopRegistry.get("AdventureShop");
            for (var reward : List.of(new GuildHat("Duggy", ModItems.HARD_HAT.get(), 30),
                    new GuildHat("Skeletons", ModItems.SKELETON_MASK.get(), 50),
                    new GuildHat("Dinos", ModItems.KNIGHTS_HELMET.get(), 50),
                    new GuildHat("Mummies", ModItems.ARCANE_HAT.get(), 100))) {
                var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "GuildTailor"));
                farmer.setPos(110, 60, -146);
                var data = PlayerDataManager.getPlayerData(farmer);
                var hat = reward.item();
                var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(hat).toString();
                data.addMonsterKills(reward.goal(), reward.threshold() - 1);
                h.assertTrue(!com.stardew.craft.shop.GilService.available(farmer, reward.goal())
                        && com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("AdventureShop", shop, farmer)
                        .stream().noneMatch(r -> id.equals(r.itemId())), id + " unlocked early");
                data.addMonsterKills(reward.goal(), 1);
                var menu = new com.stardew.craft.shop.GilRewardMenu(1, farmer.getInventory());
                menu.takeGoal(farmer, reward.goal());
                menu.takeGoal(farmer, reward.goal());
                h.assertTrue(data.hasMailFlag("Gil_" + reward.goal()) && farmer.getInventory().countItem(hat) == 1,
                        "Gil failed to award exactly one " + id);
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, farmer.getInventory().getItem(0))
                        && data.getEquippedHatStack().is(hat), "Could not wear " + id);
                var bought = buyStock(h, farmer, "AdventureShop", hat, 20000);
                var pos = h.absolutePos(new BlockPos(2, 2, 2));
                var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
                h.assertTrue(cabinet.addFromInventory(bought), "Could not store " + id);
                var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, cabinet.getBlockState());
                reopened.load(cabinet.saveWithFullMetadata());
                h.assertTrue(reopened.itemCount() == 1 && reopened.removeAt(0).is(hat), "Lost " + id + " on reload");
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void twentyFiveDistinctDishesUnlockPlumChapeau(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "PlumChef"));
            var data = PlayerDataManager.getPlayerData(farmer);
            var recipes = com.stardew.craft.data.OriginalCollectionRequirements.INSTANCE.cooking().subList(0, 25);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            for (var dish : recipes) data.unlockRecipe(dish);
            for (var dish : recipes.subList(0, 24))
                com.stardew.craft.player.PlayerStardewDataAPI.recordRecipeCrafted(farmer, dish, 2);
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer)
                    .stream().noneMatch(row -> row.itemId().equals("stardewcraft:plum_chapeau")), "Duplicate dishes counted towards Sous Chef");
            com.stardew.craft.player.PlayerStardewDataAPI.recordRecipeCrafted(farmer, com.stardew.craft.port.PortJava.getLast(recipes), 1);
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat mouse did not open");
            var hat = ModItems.PLUM_CHAPEAU.get();
            var bought = buyStock(h, farmer, "HatMouse", hat, 2000);
            h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, bought) && data.getEquippedHatStack().is(hat),
                    "Could not wear plum chapeau");
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            h.assertTrue(cabinet.addFromInventory(data.getEquippedHatStack()), "Could not store plum chapeau");
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            var registry = valley.level.registryAccess();
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.removeAt(0).is(hat), "Lost plum chapeau after reload");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void springOnionsAndMorelsMakePrintedShirts(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1257", ModItems.MOREL_SHIRT.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_MOREL.get(), "(O)257")),
                new FixedOutfit("(S)1257", ModItems.MOREL_SHIRT.get(), p -> harvestCaveMorel(h, p)),
                new FixedOutfit("(S)1258", ModItems.SPRING_SHIRT.get(), p -> gatherForage(h, p, ModBlocks.FORAGE_SPRING_ONION.get(), "(O)399"))));
    }

    private static ItemStack harvestCaveMorel(GameTestHelper h, FakePlayer farmer) {
        var local = new BlockPos(3, 2, 3);
        h.setBlock(local, ModBlocks.MUSHROOM_BOX.get());
        var pos = h.absolutePos(local);
        var level = h.getLevel();
        var cave = com.stardew.craft.manager.FarmCaveDailyService.class;
        var origin = pos.subtract(com.stardew.craft.port.PortJava.getFirst(com.stardew.craft.manager.FarmCaveDailyService.MUSHROOM_BOX_OFFSETS));
        var rng = RandomSource.create(257);
        try {
            var produce = cave.getDeclaredMethod("processMushrooms", net.minecraft.server.level.ServerLevel.class,
                    BlockPos.class, RandomSource.class);
            produce.setAccessible(true);
            for (int day = 0; day < 128; day++) {
                produce.invoke(null, level, origin, rng);
                var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit);
                var picked = farmer.getInventory().removeItem(0, 1);
                h.assertTrue(!picked.isEmpty(), "No mushroom from cave box");
                if (picked.is(ModItems.MOREL.get())) return picked;
            }
            throw new AssertionError("Cave box did not produce a morel");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void freshwaterCrabPotsMakeYellowRaincoats(GameTestHelper h) {
        var catches = new java.util.ArrayList<FixedOutfit>();
        for (var id : List.of("716", "721", "722")) {
            var fish = FishPondQualifiedItemService.createItemStack("(O)" + id, 1).getItem();
            catches.add(new FixedOutfit("(S)1260", ModItems.RAIN_COAT.get(), p -> potCatch(h, p, fish)));
        }
        verifyFixedOutfits(h, catches);
    }

    private static ItemStack potCatch(GameTestHelper h, FakePlayer farmer, Item fish) {
        var local = new BlockPos(3, 2, 4);
        var level = h.getLevel();
        var pos = h.absolutePos(local);
        h.setBlock(local, Blocks.WATER);
        h.setBlock(local, ModBlocks.CRAB_POT.get());
        var pot = (com.stardew.craft.blockentity.CrabPotBlockEntity) level.getBlockEntity(pos);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        try {
            for (int day = 0; day < 180; day++) {
                farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.BAIT.toStack());
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit);
                h.assertTrue(pot.hasBait(), "Could not bait crab pot");
                setDate(clock, today + day + 1);
                com.stardew.craft.blockentity.CrabPotBlockEntity.serverTick(level, pos, pot.getBlockState(), pot);
                if (!pot.isReady()) continue;
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit);
                var catchStack = farmer.getInventory().removeItem(0, 1);
                if (catchStack.is(fish)) return catchStack;
            }
            throw new AssertionError("No pot catch for " + fish);
        } finally {
            setDate(clock, today);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void minedAndPurchasedOmniGeodesMakeOmniShirts(GameTestHelper h) {
        var shirt = ModItems.OMNI_SHIRT.get();
        var geode = ModItems.OMNI_GEODE.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1264", shirt, p -> takeMaterialDrop(h, breakMiningNode(h, p, "819", 8), geode, 1)),
                new FixedOutfit("(S)1264", shirt, p -> monsterDrop("carbon_ghost", 0, geode)),
                new FixedOutfit("(S)1264", shirt, p -> monsterDrop("putrid_ghost", 0, geode)),
                new FixedOutfit("(S)1264", shirt, p -> weeklyGeode(h, p, "OasisShop", 3, 3, 500)),
                new FixedOutfit("(S)1264", shirt, p -> weeklyGeode(h, p, "ShadowShop", 2, 1, 300)),
                new FixedOutfit("(S)1264", shirt, p -> beachCrateFood(h, p, "749", 57))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void bridalAndOverallMaterialsMakeWearableGarments(GameTestHelper h) {
        var outfits = new java.util.ArrayList<FixedOutfit>();
        var bridal = ModItems.BRIDAL_SHIRT.get();
        var fan = ModItems.ORNAMENTAL_FAN.get();
        addTreasureOutfits(h, outfits, "(S)1265", bridal, fan);
        outfits.add(new FixedOutfit("(S)1265", bridal, p -> regionalArtifact(h, p, "forest", "Forest", fan)));
        outfits.add(new FixedOutfit("(S)1265", bridal, p -> regionalArtifact(h, p, "town", "Town", fan)));
        outfits.add(new FixedOutfit("(S)1265", bridal, p -> regionalArtifact(h, p, "beach", "Beach", fan)));
        var overall = ModItems.BROWN_OVERALLS.get();
        var forage = ModBlocks.FORAGE_HAZELNUT.get();
        outfits.add(new FixedOutfit("(S)1266", overall, p -> gatherForage(h, p, forage, "(O)408")));
        outfits.add(new FixedOutfit("(S)1266", overall, p -> harvestWildSeed(h, p, ModBlocks.FALL_WILD_SEED_CROP.get(), forage, "(O)408")));
        outfits.add(new FixedOutfit("(S)1266", overall, p -> shakeMapleForHazelnut(h, p)));
        verifyFixedOutfits(h, outfits);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 450)
    public static void winterRootsAndRiceMakeBowShirtsAndWhiteOveralls(GameTestHelper h) {
        // Check the real public quarry, including ItemEntity drops from the hoe.
        var quarry = new BlockPos(com.stardew.craft.communitycenter.quarry.QuarryAccessManager.QUARRY_MIN_X + 2,
                128, com.stardew.craft.communitycenter.quarry.QuarryAccessManager.QUARRY_MIN_Z + 2);
        var level = h.getLevel();
        var chunk = new net.minecraft.world.level.ChunkPos(quarry);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> {
            if (h.getTick() < 400) h.assertTrue(level.isPositionEntityTicking(quarry)
                    && level.areEntitiesLoaded(chunk.toLong()), "Waiting for quarry drops to be visible");
        }).thenExecute(() -> {
            try {
                h.assertTrue(level.isPositionEntityTicking(quarry) && level.areEntitiesLoaded(chunk.toLong()),
                        "Quarry item entities did not load");
                verifyWinterRootAndRiceOutfits(h, quarry);
            } finally {
                if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    private static void verifyWinterRootAndRiceOutfits(GameTestHelper h, BlockPos quarry) {
        var bow = ModItems.ORANGE_BOW_SHIRT.get();
        var bib = ModItems.WHITE_OVERALLS.get();
        var root = ModItems.VANILLA_CATEGORY_ITEMS.get("winter_root").get();
        var rice = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("423")).getItem();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1267", bow, p -> harvestWildSeed(h, p, ModBlocks.WINTER_WILD_SEED_CROP.get(), ModBlocks.FORAGE_WINTER_ROOT.get(), "(O)412")),
                new FixedOutfit("(S)1267", bow, p -> monsterDrop("frost_jelly", 3, root)),
                new FixedOutfit("(S)1267", bow, p -> winterRootFromValley(h, p, root, true, quarry)),
                new FixedOutfit("(S)1267", bow, p -> winterRootFromValley(h, p, root, false, quarry)),
                new FixedOutfit("(S)1268", bib, p -> buyStock(h, p, "SeedShop", rice, 200)),
                new FixedOutfit("(S)1268", bib, p -> buyStock(h, p, "JojaMart", rice, 250)),
                new FixedOutfit("(S)1268", bib, p -> {
                    PlayerDataManager.getPlayerData(p).addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.JOJA_MEMBER);
                    return buyStock(h, p, "JojaMart", rice, 200);
                })));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void cookedAndPurchasedFoodsMakeCamoDirtAndCrabShirts(GameTestHelper h) {
        var crab = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("732")).getItem();
        var shirt = ModItems.CRAB_CAKE_SHIRT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1274", ModItems.CAMO_SHIRT.get(), p -> cookTvDish(h, p, "stir_fry", "(O)606",
                        "(O)78", "(O)404", "(O)250", "(O)247")),
                new FixedOutfit("(S)1275", ModItems.DIRT_SHIRT.get(), p -> cookTvDish(h, p, "maple_bar", "(O)731",
                        "(O)724", "(O)245", "(O)246")),
                new FixedOutfit("(S)1276", shirt, p -> cookTvDish(h, p, "crab_cakes", "(O)732",
                        "(O)717", "(O)246", "(O)176", "(O)247")),
                new FixedOutfit("(S)1276", shirt, p -> monsterDrop("iridium_crab", 4096, crab)),
                new FixedOutfit("(S)1276", shirt, p -> festivalCrabCakes(h, p, crab)),
                new FixedOutfit("(S)1276", shirt, p -> {
                    var shop = com.stardew.craft.shop.ShopRegistry.get("Saloon");
                    h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("Saloon", shop, p).stream()
                            .noneMatch(row -> row.itemId().equals("stardewcraft:crab_cakes")), "Crab sale opened before Willy's event");
                    var event = EventRegistry.getById("711130");
                    var topic = event.rawCommands().stream().filter(cmd -> "add_conversation_topic".equals(cmd.get("cmd").getAsString())
                            && "willyCrabs".equals(cmd.get("id").getAsString())).findFirst().orElseThrow();
                    h.assertTrue(topic.get("days").getAsInt() == 4, "Willy's crab sale duration changed");
                    com.stardew.craft.npc.runtime.NpcDialogueEventData.get(p.server)
                            .activate(p.getUUID(), "willyCrabs", topic.get("days").getAsInt());
                    return buyStock(h, p, "Saloon", crab, 550);
                })));
    }

    private static ItemStack festivalCrabCakes(GameTestHelper h, FakePlayer player, Item crab) {
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        try {
            for (int year = 1; year <= 32; year++) {
                for (int day = 15; day <= 17; day++) {
                    setDate(clock, (year - 1) * 112 + day);
                    var shop = com.stardew.craft.shop.ShopRegistry.get("DesertFestival_EggShop");
                    var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("DesertFestival_EggShop", shop, player);
                    if (stock.stream().anyMatch(row -> row.itemId().equals("stardewcraft:crab_cakes"))) {
                        return eggShopBarter(h, player, crab, ModItems.CALICO_EGG.toStack(10));
                    }
                }
            }
            throw new AssertionError("Egg merchant never stocked crab cakes");
        } finally {
            setDate(clock, today);
        }
    }

    private static ItemStack winterRootFromValley(GameTestHelper h, FakePlayer farmer, Item root, boolean artifactSpot, BlockPos pos) {
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            setDate(clock, 85);
            if (artifactSpot) return regionalArtifact(h, farmer, "forest", "Forest", root);
            // The quarry permits survival tilling outside a farm, where winter forage can drop.
            PlayerDataManager.getPlayerData(farmer).addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_CRAFTS_ROOM);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.above()));
            var saved = valley.level.getBlockState(pos);
            var hoe = ModItems.HOE.toStack();
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            farmer.setItemInHand(hand, hoe);
            var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
            try {
                for (int i = 0; i < 512; i++) {
                    valley.level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
                    PlayerDataManager.getPlayerData(farmer).setEnergy(200);
                    farmer.getCooldowns().removeCooldown(hoe.getItem());
                    var result = hoe.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(farmer, hand, hit));
                    h.assertTrue(valley.level.getBlockState(pos).is(Blocks.FARMLAND), "Winter hoe " + result
                            + " left " + valley.level.getBlockState(pos) + " under " + valley.level.getBlockState(pos.above()));
                    var drops = valley.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(pos.above()).inflate(1), e -> e.getItem().is(root));
                    if (!drops.isEmpty()) {
                        var stack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
                        com.stardew.craft.port.PortJava.getFirst(drops).discard();
                        return stack;
                    }
                }
                throw new net.minecraft.gametest.framework.GameTestAssertException("Winter hoe swings did not yield a root; season="
                        + clock.getCurrentSeason() + ", sky=" + valley.level.canSeeSky(pos.above()) + ", blockDrops="
                        + valley.level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS));
            } finally {
                valley.level.setBlockAndUpdate(pos, saved);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            setDate(clock, today);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void bothCoffeeDrinksMakePourOverShirts(GameTestHelper h) {
        var shirt = ModItems.POUR_OVER_SHIRT.get();
        var coffee = ModItems.COFFEE.get();
        var espresso = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("253")).getItem();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1269", shirt, p -> buyStock(h, p, "Saloon", coffee, 300)),
                new FixedOutfit("(S)1269", shirt, p -> brewCoffee(h, p)),
                new FixedOutfit("(S)1269", shirt, p -> nightMarketCoffee(h, p)),
                new FixedOutfit("(S)1269", shirt, p -> {
                    var pos = new BlockPos(5, 2, 3);
                    h.setBlock(pos, ModBlocks.COFFEE_MAKER.get());
                    var machine = (com.stardew.craft.blockentity.CoffeeMakerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
                    machine.advanceDays(1);
                    return machine.harvestOne();
                }),
                new FixedOutfit("(S)1269", shirt, p -> cookSaloonRecipe(h, p, "triple_shot_espresso", 5000,
                        "(O)253", "(O)395", "(O)395", "(O)395")),
                new FixedOutfit("(S)1269", shirt, p -> desertBarter(h, p, espresso, ModItems.DIAMOND.toStack()))));
    }

    private static ItemStack brewCoffee(GameTestHelper h, FakePlayer farmer) {
        var pos = new BlockPos(5, 2, 3);
        h.setBlock(pos, ModBlocks.KEG.get());
        var keg = (com.stardew.craft.blockentity.KegBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var beans = ModItems.COFFEE_BEAN.toStack(4);
        h.assertTrue(!keg.tryInsert(beans, farmer) && beans.getCount() == 4, "Keg accepted too few beans");
        beans.grow(1);
        return timedBrew(h, farmer, beans, ModItems.COFFEE.get(), 120);
    }

    private static ItemStack timedBrew(GameTestHelper h, FakePlayer farmer, ItemStack input, Item expected, int minutes) {
        var pos = new BlockPos(5, 2, 3);
        h.setBlock(pos, ModBlocks.KEG.get());
        var keg = (com.stardew.craft.blockentity.KegBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var clock = StardewTimeManager.get();
        int hour = clock.getCurrentTime();
        try {
            clock.setCurrentTime(StardewTimeManager.MORNING_START);
            h.assertTrue(keg.tryInsert(input, farmer) && input.isEmpty(), "Keg did not consume input for " + expected);
            clock.setCurrentTime(StardewTimeManager.MORNING_START + minutes - 1);
            com.stardew.craft.blockentity.KegBlockEntity.serverTick(h.getLevel(), keg.getBlockPos(), keg.getBlockState(), keg);
            h.assertTrue(!keg.isReady(), "Keg finished early for " + expected);
            clock.setCurrentTime(StardewTimeManager.MORNING_START + minutes);
            com.stardew.craft.blockentity.KegBlockEntity.serverTick(h.getLevel(), keg.getBlockPos(), keg.getBlockState(), keg);
            var drink = keg.harvestOne();
            h.assertTrue(drink.is(expected), "Keg did not deliver " + expected + " at " + minutes);
            return drink;
        } finally {
            clock.setCurrentTime(hour);
        }
    }

    private static ItemStack nightMarketCoffee(GameTestHelper h, FakePlayer farmer) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        int hour = clock.getCurrentTime();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            setDate(clock, 99);
            clock.setCurrentTime(18 * 60);
            var festival = com.stardew.craft.festival.FestivalRegistry.get("NightMarket").orElseThrow();
            var session = com.stardew.craft.festival.FestivalWorldData.get(valley.level)
                    .getOrCreateSession(festival, clock.getCurrentYear(), clock.getCurrentSeason(), clock.getCurrentDay());
            var previous = session.phase();
            try {
                session.setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
                h.assertTrue(com.stardew.craft.festival.FestivalService.isPassiveFestivalOpen("NightMarket"), "Night market venue did not open");
                return com.stardew.craft.festival.nightmarket.NightMarketCoffeeGameTests.collectForTailoring(h, farmer);
            } finally {
                session.setPhase(previous);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            setDate(clock, date);
            clock.setCurrentTime(hour);
        }
    }

    private static ItemStack shakeMapleForHazelnut(GameTestHelper h, FakePlayer farmer) {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(4, 2, 3));
        var trees = com.stardew.craft.manager.WildTreeSeedManager.get(world);
        var maple = com.stardew.craft.tree.WildTrees.MAPLE;
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        var hazelnut = ModItems.VANILLA_CATEGORY_ITEMS.get("hazelnut").get();
        PlayerDataManager.getPlayerData(farmer).addExperience(com.stardew.craft.player.SkillType.FORAGING, 400);
        trees.trackTree(world, root, maple);
        try {
            for (int i = 0; i < 120; i++) {
                setDate(clock, 70 + i / 15 * 112 + i % 15);
                h.assertTrue(trees.shake(world, root, maple, farmer) && !trees.shake(world, root, maple, farmer),
                        "Maple shake limit did not follow the calendar");
                var drops = world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(root).inflate(1), e -> e.getItem().is(hazelnut));
                if (!drops.isEmpty()) {
                    var stack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
                    com.stardew.craft.port.PortJava.getFirst(drops).discard();
                    return stack;
                }
            }
            throw new AssertionError("Late fall maple yielded no hazelnuts");
        } finally {
            trees.untrackTree(world, root);
            setDate(clock, today);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void lifetimeIncomeUnlocksHatMouseStock(GameTestHelper h) throws ReflectiveOperationException {
        record IncomeHat(Item item, int achievement, int threshold, int price) {}
        var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
        var registry = h.getLevel().registryAccess();
        var counter = new BlockPos(-145, 65, 130);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            for (var hat : List.of(new IncomeHat(ModItems.GOOD_OL_CAP.get(), 0, 15000, 1000),
                    new IncomeHat(ModItems.COOL_CAP.get(), 2, 250000, 5000),
                    new IncomeHat(ModItems.BOWLER_HAT.get(), 3, 1000000, 10000),
                    new IncomeHat(ModItems.SOMBRERO.get(), 4, 10000000, 25000))) {
                var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "IncomeHat" + hat.achievement()));
                var data = PlayerDataManager.getPlayerData(farmer);
                var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(hat.item()).toString();
                var before = Math.toIntExact(hat.threshold() - 1L - data.getTotalMoneyEarned());
                com.stardew.craft.money.SharedMoneyService.addMoney(farmer, before);
                h.assertTrue(!com.stardew.craft.player.HatShopAchievements.earned(data, hat.achievement())
                        && com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer)
                        .stream().noneMatch(row -> row.itemId().equals(id)), id + " unlocked below its income threshold");
                com.stardew.craft.money.SharedMoneyService.addMoney(farmer, 1);
                h.assertTrue(com.stardew.craft.player.HatShopAchievements.earned(data, hat.achievement()), id + " income achievement missing");
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat mouse did not open");
                var bought = buyStock(h, farmer, "HatMouse", hat.item(), hat.price());
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, bought), "Could not equip " + id);
                var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
                h.assertTrue(cabinet.addFromInventory(data.getEquippedHatStack()), "Could not store " + id);
                var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
                reopened.load(cabinet.saveWithFullMetadata());
                h.assertTrue(reopened.removeAt(0).is(hat.item()), id + " changed after wardrobe reload");
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void completedShipmentCollectionAndFortyQuestsUnlockMasks(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "MaskBuyer"));
            var data = PlayerDataManager.getPlayerData(farmer);
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            var collection = VanillaObjectCatalog.entriesForCollection(0);
            var parsnip = VanillaObjectCatalog.entryByKey("24");
            h.assertTrue(collection.contains(parsnip), "Shipping collection omitted parsnip");
            for (var row : collection) {
                if (!row.equals(parsnip)) data.recordShippedItem(row.key(), 1);
            }
            for (int i = 0; i < 39; i++) data.getQuestManager().recordCompletedQuest(farmer);
            com.stardew.craft.shop.HatMouseShop.interact(farmer, counter);
            var before = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer);
            h.assertTrue(before.stream().noneMatch(row -> row.itemId().equals("stardewcraft:chicken_mask")
                    || row.itemId().equals("stardewcraft:goblin_mask")), "Mask unlocked before the final entry");
            com.stardew.craft.player.PlayerStardewDataAPI.recordOvernightShippedItems(farmer,
                    List.of(new com.stardew.craft.network.overnight.OvernightSettlementPayload.ShippedItem(
                            VanillaObjectCatalog.stackFor(parsnip), parsnip.category(), parsnip.basePrice())));
            data.getQuestManager().recordCompletedQuest(farmer);
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Could not open the forest counter");
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            for (var mask : List.of(ModItems.GOBLIN_MASK.get(), ModItems.CHICKEN_MASK.get())) {
                var purchase = buyStock(h, farmer, "HatMouse", mask, mask == ModItems.GOBLIN_MASK.get() ? 10000 : 2000);
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, purchase) && data.getEquippedHatStack().is(mask),
                        "Could not wear purchased mask");
                h.assertTrue(cabinet.addFromInventory(data.getEquippedHatStack()), "Could not store purchased mask");
                data.setEquippedHatStack(ItemStack.EMPTY);
            }
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            var registry = valley.level.registryAccess();
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.CHICKEN_MASK.get()))
                    && reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.GOBLIN_MASK.get())), "Wardrobe lost a mask");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void upgradedHouseAndThirtyCraftsUnlockSewnCaps(GameTestHelper h) throws ReflectiveOperationException {
        var server = h.getLevel().getServer();
        var farms = FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var storage = server.overworld().getDataStorage();
        var priorHomes = com.stardew.craft.farm.FarmhouseUpgrades.get(server);
        var farm = farms.createFarm(owner, "CapBuyer", "CapFarm", FarmType.STANDARD);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(owner, "CapBuyer"));
            var data = PlayerDataManager.getPlayerData(farmer);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            var counter = new BlockPos(-145, 65, 130);
            farm.markInitialized();
            // Reload a farm at each saved tier. Robin's paid construction is exercised in FarmhouseExteriorGameTests.
            var loadHomes = priorHomes.getClass().getDeclaredMethod("load", net.minecraft.nbt.CompoundTag.class); // PORT: 1.20.1 reads homes without a registry lookup
            loadHomes.setAccessible(true);
            var recipes = com.stardew.craft.data.OriginalCollectionRequirements.INSTANCE.crafting().subList(0, 30);
            for (var id : recipes.subList(0, 29)) data.recordRecipeCrafted(id, 2);
            for (int tier = 1; tier <= 2; tier++) {
                var homeRow = new net.minecraft.nbt.CompoundTag();
                homeRow.putUUID("Farm", farm.getInstanceId());
                homeRow.putInt("Tier", tier);
                var homes = new net.minecraft.nbt.ListTag();
                homes.add(homeRow);
                var tag = new net.minecraft.nbt.CompoundTag();
                tag.put("Homes", homes);
                storage.set("stardew_farmhouses", (com.stardew.craft.farm.FarmhouseUpgrades)
                        loadHomes.invoke(null, tag));
                if (tier == 1) {
                    data.setTicketPrizesClaimed(5);
                    var carpenter = com.stardew.craft.shop.ShopRegistry.get("CarpenterShop");
                    h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("CarpenterShop", carpenter, farmer).stream()
                            .noneMatch(row -> row.itemId().contains("blue_pinstripe")), "Beds sold before sixth ticket");
                    farmer.getInventory().add(ModItems.PRIZE_TICKET.toStack());
                    com.stardew.craft.shop.PrizeTicketRewardService.handlePrizeTicketClaim(farmer);
                    h.assertTrue(farmer.getInventory().countItem(ModItems.BLUE_PINSTRIPE_DOUBLE_BED.get()) == 1
                            && data.getTicketPrizesClaimed() == 6, "Upgraded house should receive the double bed");
                    h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("CarpenterShop", carpenter, farmer).stream()
                            .filter(row -> row.itemId().contains("blue_pinstripe") && row.price() == 500).count() == 2,
                            "Robin should restock both bed sizes for the upgraded house");
                    com.stardew.craft.player.HatShopAchievements.refresh(farmer);
                    h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer).stream()
                            .noneMatch(row -> row.itemId().equals("stardewcraft:hunters_cap")
                                    || row.itemId().equals("stardewcraft:trucker_hat")), "Cap unlocked at house tier one or 29 recipes");
                }
            }
            com.stardew.craft.player.PlayerStardewDataAPI.recordRecipeCrafted(farmer, com.stardew.craft.port.PortJava.getLast(recipes), 1);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat counter did not open");
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            for (var hat : List.of(ModItems.HUNTERS_CAP.get(), ModItems.TRUCKER_HAT.get())) {
                var purchase = buyStock(h, farmer, "HatMouse", hat, hat == ModItems.HUNTERS_CAP.get() ? 5000 : 2000);
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, purchase) && data.getEquippedHatStack().is(hat), "Could not wear cap");
                h.assertTrue(cabinet.addFromInventory(data.getEquippedHatStack()), "Could not store cap");
                data.setEquippedHatStack(ItemStack.EMPTY);
            }
            var registry = valley.level.registryAccess();
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.HUNTERS_CAP.get()))
                    && reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.TRUCKER_HAT.get())), "Wardrobe lost cap");
        } finally {
            storage.set("stardew_farmhouses", priorHomes);
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void fairPrizeBoothSellsOneFedora(GameTestHelper h) throws ReflectiveOperationException {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        var counter = new BlockPos(-10, 65, -11);
        var prior = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
        var storage = h.getLevel().getServer().overworld().getDataStorage();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "FairHat"));
            setDate(clock, 72);
            storage.set("stardew_festival_world", new com.stardew.craft.festival.FestivalWorldData());
            var world = com.stardew.craft.festival.FestivalWorldData.get(valley.level);
            var definition = com.stardew.craft.festival.FestivalRegistry.get("fall16").orElseThrow();
            var visit = world.getOrCreateSession(definition, clock.getCurrentYear(), clock.getCurrentSeason(), clock.getCurrentDay());
            visit.setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
            visit.addParticipant(farmer.getUUID());
            var id = com.stardew.craft.festival.FairFestivalService.STAR_TOKEN_SHOP_ID;
            String target = com.stardew.craft.festival.FairFestivalService.STAR_TOKEN_SHOP_TARGET_ID;
            com.stardew.craft.festival.FestivalInteractionBlocks.install(valley.level, counter, target, "fair_hat_test");
            try {
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.festival.FairFestivalService.STAR_TOKEN_PURCHASE_POS.south()));
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 25000);
                com.stardew.craft.festival.FairFestivalService.purchaseStarTokensFromNumberSelection(farmer, 500);
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getFairStarTokens(farmer) == 500, "Fair token purchase failed");
                h.assertTrue(com.stardew.craft.festival.FairFestivalService.openStarTokenShop(farmer), "Fair prize counter did not open");
                var hat = ModItems.FEDORA.get();
                var bought = buyStock(h, farmer, id, hat, 500);
                h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(farmer, id, "stardewcraft:fedora", 1) == 0,
                        "Fedora stock was not consumed");
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, bought), "Could not wear fair fedora");
                var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
                h.assertTrue(cabinet.addFromInventory(PlayerDataManager.getPlayerData(farmer).getEquippedHatStack()), "Could not store fair fedora");
                var registry = valley.level.registryAccess();
                var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
                reopened.load(cabinet.saveWithFullMetadata());
                h.assertTrue(reopened.removeAt(0).is(hat), "Lost fair fedora after reload");
            } finally {
                com.stardew.craft.festival.FestivalInteractionBlocks.remove(valley.level, counter, target);
            }
        } finally {
            storage.set("stardew_festival_world", prior);
            setDate(clock, date);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void finalOriginalDishUnlocksArcherAndChefHatsAndPandaCanBeStored(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "MasterChef"));
            var data = PlayerDataManager.getPlayerData(farmer);
            var recipes = com.stardew.craft.data.OriginalCollectionRequirements.INSTANCE.cooking();
            h.assertTrue(recipes.contains("omelet"), "Omelet missing from the source collection");
            for (var recipe : recipes) {
                if (recipe.equals("omelet")) continue;
                data.unlockRecipe(recipe);
                data.recordRecipeCrafted(recipe, 1);
            }
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            com.stardew.craft.shop.HatMouseShop.interact(farmer, counter);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer)
                    .stream().noneMatch(row -> row.itemId().equals("stardewcraft:archers_cap")
                            || row.itemId().equals("stardewcraft:chef_hat")), "Hat unlocked one dish early");
            cookTvDish(h, farmer, "omelet", "(O)195", "(O)176", "(O)184");
            h.assertTrue(com.stardew.craft.player.HatShopAchievements.earned(data, 17), "Final cooked dish did not unlock Gourmet Chef");
            com.stardew.craft.shop.HatMouseShop.interact(farmer, counter);
            var archer = buyStock(h, farmer, "HatMouse", ModItems.ARCHERS_CAP.get(), 4000);
            var chef = buyStock(h, farmer, "HatMouse", ModItems.CHEF_HAT.get(), 10000);
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            for (var item : List.of(archer, chef, ModItems.PANDA_HAT.toStack())) {
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, item), "Could not equip hat");
                h.assertTrue(cabinet.addFromInventory(data.getEquippedHatStack()), "Could not store hat");
                data.setEquippedHatStack(ItemStack.EMPTY);
            }
            var registry = valley.level.registryAccess();
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.ARCHERS_CAP.get()))
                    && reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.CHEF_HAT.get()))
                    && reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.PANDA_HAT.get())), "Lost hat on reload");
        }
        h.succeed();
    }

    private static ItemStack weeklyGeode(GameTestHelper h, FakePlayer buyer, String shop, int day, int limit, int price) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        String id = "stardewcraft:omni_geode";
        var store = com.stardew.craft.shop.ShopRegistry.get(shop);
        try {
            setDate(clock, day + 6);
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop, store, buyer)
                    .stream().noneMatch(row -> id.equals(row.itemId())), shop + " sold geodes a day early");
            setDate(clock, day + 7);
            var row = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop, store, buyer)
                    .stream().filter(r -> id.equals(r.itemId())).findFirst().orElseThrow();
            h.assertTrue(row.stock() == limit, "Incorrect weekly geode stock");
            var result = buyStock(h, buyer, shop, ModItems.OMNI_GEODE.get(), price);
            var visitor = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "GeodeCustomer"));
            h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(visitor, shop, id, limit) == limit - 1,
                    shop + " did not share stock with the next visitor");
            setDate(clock, day + 14);
            h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(visitor, shop, id, limit) == limit,
                    shop + " did not replenish stock next week");
            return result;
        } finally {
            setDate(clock, date);
        }
    }

    private static ItemStack cookSaloonRecipe(GameTestHelper h, FakePlayer farmer, String id, int price,
                                             String output, String... ingredients) {
        return purchaseAndCook(h, farmer, "Saloon", id, price, output, ingredients);
    }

    private static ItemStack purchaseAndCook(GameTestHelper h, FakePlayer farmer, String shop, String id,
                                              int price, String output, String... ingredients) {
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop,
                com.stardew.craft.shop.ShopRegistry.get(shop), farmer);
        var recipe = stock.stream().filter(r -> r.itemId().equals("recipe:stardewcraft:" + id)
                && r.price() == price).findFirst().orElseThrow();
        com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, price);
        com.stardew.craft.network.payload.ShopPurchasePayload.handle(new com.stardew.craft.network.payload.ShopPurchasePayload(
                shop, stock.indexOf(recipe), recipe.itemId(), 1), serverContext(farmer));
        h.assertTrue(PlayerDataManager.getPlayerData(farmer).isRecipeUnlocked(id)
                && com.stardew.craft.player.PlayerStardewDataAPI.getMoney(farmer) == 0, "Recipe purchase failed for " + id);
        return cook(h, farmer, id, output, ingredients);
    }

    private static ItemStack buyDailyDish(GameTestHelper h, FakePlayer farmer, String foodId) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        var source = VanillaObjectCatalog.entryByKey(foodId);
        var item = VanillaObjectCatalog.stackFor(source).getItem();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            for (int day = 1; day <= 1024; day++) {
                var dish = com.stardew.craft.block.utility.GarbageCanLootTable.dishOfTheDay(valley.level.getSeed() / 2L + day);
                if (dish != null && dish.item().is(item)) {
                    setDate(clock, day);
                    return buyStock(h, farmer, "Saloon", item, 2 * source.basePrice());
                }
            }
            throw new AssertionError("No daily special for " + foodId);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            setDate(clock, date);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void drinksMakeBlackLeatherJacket(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        var jacket = ModItems.BLACK_LEATHER_JACKET.get();
        var ingredients = java.util.Map.of(ModItems.WHEAT.get(), ModItems.BEER.get(), ModItems.HOPS.get(),
                ModItems.PALE_ALE.get(), ModItems.HONEY.get(), ModItems.MEAD.get(), ModItems.STARFRUIT.get(), ModItems.WINE.get());
        ingredients.forEach((ingredient, expected) -> cases.add(new FixedOutfit("(S)1138", jacket,
                farmer -> brewForTailoring(h, farmer, ingredient, expected))));
        cases.add(new FixedOutfit("(S)1138", jacket, farmer -> {
            var shop = com.stardew.craft.shop.ShopRegistry.get("ResortBar");
            var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("ResortBar", shop, farmer);
            var row = stock.stream().filter(entry -> entry.itemId().equals("stardewcraft:pina_colada")
                    && entry.price() == 600).findFirst().orElseThrow();
            return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(row.itemId())));
        }));
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void preservedProduceMakesFixedColorShirts(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1091", ModItems.SHIRT_1091.get(), p -> preserveCrop(h, p, ModItems.PARSNIP.get(), ModItems.PICKLES.get())),
                new FixedOutfit("(S)1091", ModItems.SHIRT_1091.get(), p -> preserveCrop(h, p, ModItems.CAULIFLOWER.get(), ModItems.PICKLES.get())),
                new FixedOutfit("(S)1092", ModItems.SHIRT_1092.get(), p -> preserveCrop(h, p, ModItems.BLUEBERRY.get(), ModItems.JELLY.get())),
                new FixedOutfit("(S)1092", ModItems.SHIRT_1092.get(), p -> preserveCrop(h, p, ModItems.STRAWBERRY.get(), ModItems.JELLY.get()))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void cookingRecipesMakeTailoredShirts(GameTestHelper h) {
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear();
        try {
            clock.setCurrentYear(Math.max(2, year));
            verifyFixedOutfits(h, List.of(
                    new FixedOutfit("(S)1186", ModItems.HOLIDAY_SHIRT.get(), p -> cookTvDish(h, p, "pumpkin_pie", "(O)608", "(O)276", "(O)246", "(O)184", "(O)245")),
                    new FixedOutfit("(S)1186", ModItems.HOLIDAY_SHIRT.get(), p -> cookTvDish(h, p, "pumpkin_pie", "(O)608", "(O)276", "(O)246", "(O)186", "(O)245")),
                    new FixedOutfit("(S)1186", ModItems.HOLIDAY_SHIRT.get(), p -> cookTvDish(h, p, "pumpkin_pie", "(O)608", "(O)276", "(O)246", "(O)436", "(O)245")),
                    new FixedOutfit("(S)1186", ModItems.HOLIDAY_SHIRT.get(), p -> cookTvDish(h, p, "pumpkin_pie", "(O)608", "(O)276", "(O)246", "(O)438", "(O)245")),
                    new FixedOutfit("(S)1184", ModItems.RED_TUXEDO.get(), p -> cookFriendshipDish(h, p, "emily", 7,
                            "friendshipRecipeEmilyRedPlate", "red_plate", "(O)230", "(O)266", "(O)264")),
                    new FixedOutfit("(S)1180", ModItems.TUNNELERS_JERSEY.get(), p -> cookFriendshipDish(h, p, "shane", 3,
                            "friendshipRecipeShanePepperPoppers", "pepper_poppers", "(O)215", "(O)260", "(O)424")),
                    new FixedOutfit("(S)1171", ModItems.OASIS_GOWN.get(), p -> cookFriendshipDish(h, p, "sandy", 7,
                            "friendshipRecipeSandyTomKhaSoup", "tom_kha_soup", "(O)218", "(O)88", "(O)720", "(O)404")),
                    new FixedOutfit("(S)1172", ModItems.BLACKSMITH_APRON.get(), p -> cookTvDish(h, p,
                            "fiddlehead_risotto", "(O)649", "(O)247", "(O)259", "(O)248")),
                    new FixedOutfit("(S)1165", ModItems.WHITE_GI.get(), p -> cookFriendshipDish(h, p, "marnie", 3,
                            "friendshipRecipeMarniePaleBroth", "pale_broth", "(O)457", "(O)157", "(O)157")),
                    new FixedOutfit("(S)1111", ModItems.SHIRT_1111.get(), p -> cookFriendshipDish(h, p, "kent", 3,
                            "friendshipRecipeKentCrispyBass", "crispy_bass", "(O)214", "(O)136", "(O)246", "(O)247")),
                    new FixedOutfit("(S)1112", ModItems.SHIRT_1112.get(), p -> cookFriendshipDish(h, p, "demetrius", 3,
                            "friendshipRecipeDemetriusFriedMushroom", "fried_mushroom", "(O)205", "(O)404", "(O)257", "(O)247")),
                    new FixedOutfit("(S)1114", ModItems.SHIRT_1114.get(), p -> cookFriendshipDish(h, p, "lewis", 7,
                            "friendshipRecipeLewisEggplantParmesan", "eggplant_parmesan", "(O)231", "(O)272", "(O)256")),
                    new FixedOutfit("(S)1116", ModItems.SHIRT_1116.get(), p -> cookFriendshipDish(h, p, "gus", 3,
                            "friendshipRecipeGusSalmonDinner", "salmon_dinner", "(O)212", "(O)139", "(O)300", "(O)250")),
                    new FixedOutfit("(S)1117", ModItems.SHIRT_1117.get(), p -> cookLevelThreeDish(h, p, com.stardew.craft.player.SkillType.COMBAT,
                            "roots_platter", "(O)244", "(O)78", "(O)412")),
                    new FixedOutfit("(S)1124", ModItems.SHIRT_1124.get(), p -> cookFriendshipDish(h, p, "willy", 7,
                            "friendshipRecipeWillyFishStew", "fish_stew", "(O)728", "(O)716", "(O)719", "(O)722", "(O)256")),
                    new FixedOutfit("(S)1125", ModItems.SHIRT_1125.get(), p -> cookFriendshipDish(h, p, "willy", 9,
                            "friendshipRecipeWillyLobsterBisque", "lobster_bisque", "(O)730", "(O)715", "(O)184")),
                    new FixedOutfit("(S)1125", ModItems.SHIRT_1125.get(), p -> cookTvDish(h, p,
                            "lobster_bisque", "(O)730", "(O)715", "(O)184")),
                    new FixedOutfit("(S)1126", ModItems.SHIRT_1126.get(), p -> cookTvDish(h, p,
                            "coleslaw", "(O)648", "(O)266", "(O)419", "(O)306"))));
        } finally {
            clock.setCurrentYear(year);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void panningCanAwardWearableHatsAndShirts(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "PanningClothes"));
        com.stardew.craft.player.PlayerStardewDataAPI.setDailyLuckForToday(farmer, 0.1);
        var point = new BlockPos(2, 0, 2);
        var pan = ModItems.IRIDIUM_PAN.toStack();
        // These panning counts exercise the original random cosmetic branches with this point and luck.
        record Reward(int panned, Item item) {}
        var rewards = List.of(
                new Reward(13893, ModItems.STAR_HELMET.get()),
                new Reward(21832, ModItems.FORAGERS_HAT.get()),
                new Reward(20706, ModItems.SWASHBUCKLER_HAT.get()),
                new Reward(2771, ModItems.RADIOACTIVE_GOGGLES.get()),
                new Reward(6472, ModItems.WITCH_HAT.get()),
                new Reward(6573, ModItems.FLOPPY_BEANIE.get()),
                new Reward(7786, ModItems.FISHING_HAT.get()),
                new Reward(25537, ModItems.BEANIE.get()),
                new Reward(34141, ModItems.FASHION_HAT.get()),
                new Reward(36384, ModItems.WEARABLE_DWARF_HELM.get()),
                new Reward(42433, ModItems.FLAT_TOPPED_HAT.get()),
                new Reward(48477, ModItems.BLUE_PARTY_HAT.get()),
                new Reward(59194, ModItems.BRIDAL_VEIL.get()),
                new Reward(60672, ModItems.GREEN_PARTY_HAT.get()),
                new Reward(130009, ModItems.PIRATE_HAT.get()),
                new Reward(31663, ModItems.SUNGLASSES.get()), new Reward(302128, ModItems.TUBE_TOP.get()),
                new Reward(17484, ModItems.SHIRT_1112.get()), new Reward(41821, ModItems.SHIRT_1113.get()),
                new Reward(17746, ModItems.SHIRT_1114.get()), new Reward(53032, ModItems.SHIRT_1115.get()),
                new Reward(52330, ModItems.SHIRT_1116.get()), new Reward(16016, ModItems.SHIRT_1117.get()),
                new Reward(35729, ModItems.SHIRT_1118.get()), new Reward(102109, ModItems.SHIRT_1119.get()),
                new Reward(130943, ModItems.SHIRT_1120.get()), new Reward(48832, ModItems.SHIRT_1121.get()),
                new Reward(20288, ModItems.SHIRT_1122.get()), new Reward(74484, ModItems.SHIRT_AND_TIE.get()),
                new Reward(81182, ModItems.SHIRT_1124.get()), new Reward(180812, ModItems.SHIRT_1125.get()),
                new Reward(39780, ModItems.SHIRT_1126.get()), new Reward(6075, ModItems.STRIPED_SHIRT.get()),
                new Reward(49995, ModItems.COWBOY_PONCHO.get()), new Reward(7406, ModItems.BIKINI_TOP.get()),
                new Reward(54860, ModItems.WUMBUS_SHIRT.get()), new Reward(109274, ModItems.LETTERMAN_JACKET.get()),
                new Reward(57862, ModItems.BLACK_LEATHER_JACKET.get()), new Reward(18646, ModItems.STRAPPED_TOP.get()),
                new Reward(12249, ModItems.BUTTON_DOWN_SHIRT.get()), new Reward(38773, ModItems.CROP_TOP_SHIRT.get()),
                new Reward(26387, ModItems.TIE_DYE_SHIRT.get()), new Reward(11021, ModItems.SHIRT_1144.get()),
                new Reward(160629, ModItems.SHIRT_1145.get()), new Reward(42240, ModItems.SHIRT_1146.get()),
                new Reward(121085, ModItems.SHIRT_1147.get()), new Reward(167493, ModItems.STEEL_BREASTPLATE.get()),
                new Reward(50013, ModItems.COPPER_BREASTPLATE.get()), new Reward(138496, ModItems.GOLD_BREASTPLATE.get()),
                new Reward(44688, ModItems.IRIDIUM_BREASTPLATE.get()), new Reward(6870, ModItems.FAKE_MUSCLES_SHIRT.get()),
                new Reward(75333, ModItems.FLANNEL_SHIRT.get()), new Reward(4569, ModItems.BOMBER_JACKET.get()),
                new Reward(225353, ModItems.CAVEMAN_SHIRT.get()), new Reward(124817, ModItems.HAIR_BONE.get()),
                new Reward(14380, ModItems.FISHING_VEST.get()), new Reward(65093, ModItems.FISH_SHIRT.get()),
                new Reward(190284, ModItems.SHIRT_AND_BELT.get()), new Reward(51271, ModItems.GRAY_HOODIE.get()),
                new Reward(168154, ModItems.BLUE_HOODIE.get()), new Reward(56426, ModItems.RED_HOODIE.get()),
                new Reward(67223, ModItems.DENIM_JACKET.get()), new Reward(249022, ModItems.TRACK_JACKET.get()),
                new Reward(65914, ModItems.WHITE_GI.get()), new Reward(145549, ModItems.ORANGE_GI.get()),
                new Reward(1750, ModItems.GRAY_VEST.get()), new Reward(49116, ModItems.KELP_SHIRT.get()),
                new Reward(22466, ModItems.STUDDED_VEST.get()), new Reward(72668, ModItems.GAUDY_SHIRT.get()),
                new Reward(125268, ModItems.OASIS_GOWN.get()), new Reward(100628, ModItems.BLACKSMITH_APRON.get()),
                new Reward(8751, ModItems.DYEABLE_NEAT_BOW_SHIRT.get()), new Reward(27609, ModItems.HIGH_WAISTED_SHIRT_BOTTOM.get()),
                new Reward(52835, ModItems.HIGH_WAISTED_SHIRT_TOP.get()), new Reward(73897, ModItems.TURTLENECK_SWEATER.get()),
                new Reward(3381, ModItems.IRIDIUM_ENERGY_SHIRT.get()), new Reward(144502, ModItems.TUNNELERS_JERSEY.get()),
                new Reward(164533, ModItems.SHIRT_1181.get()), new Reward(167617, ModItems.SHIRT_1182.get()),
                new Reward(24367, ModItems.GRAY_SUIT.get()), new Reward(3286, ModItems.RED_TUXEDO.get()),
                new Reward(113712, ModItems.NAVY_TUXEDO.get()), new Reward(1130, ModItems.HOLIDAY_SHIRT.get()),
                new Reward(174845, ModItems.LEAFY_TOP.get()), new Reward(124045, ModItems.GOODNIGHT_SHIRT.get()),
                new Reward(125301, ModItems.GREEN_BELTED_SHIRT_1189.get()), new Reward(66208, ModItems.HAPPY_SHIRT.get()),
                new Reward(34473, ModItems.PARTY_HAT.get()), new Reward(28565, ModItems.SHIRT_WITH_BOW.get()),
                new Reward(29158, ModItems.JESTER_SHIRT.get()), new Reward(112276, ModItems.PROPELLER_HAT.get()),
                new Reward(98188, ModItems.OCEAN_SHIRT.get()), new Reward(57191, ModItems.DARK_STRIPED_SHIRT.get()),
                new Reward(53721, ModItems.DARK_HIGHLIGHT_SHIRT.get()), new Reward(50829, ModItems.OMNI_SHIRT.get()),
                new Reward(46071, ModItems.BRIDAL_SHIRT.get()), new Reward(50535, ModItems.BROWN_OVERALLS.get()),
                new Reward(217019, ModItems.ORANGE_BOW_SHIRT.get()), new Reward(1235, ModItems.WHITE_OVERALLS.get()),
                new Reward(113278, ModItems.POUR_OVER_SHIRT.get()), new Reward(71337, ModItems.GREEN_JACKET_SHIRT.get()),
                new Reward(2750, ModItems.SHORT_JACKET.get()), new Reward(26658, ModItems.POLKA_DOT_SHIRT.get()),
                new Reward(96397, ModItems.WHITE_DOT_SHIRT.get()), new Reward(24904, ModItems.CAMO_SHIRT.get()),
                new Reward(11125, ModItems.DIRT_SHIRT.get()), new Reward(49093, ModItems.CRAB_CAKE_SHIRT.get()),
                new Reward(78580, ModItems.SILKY_SHIRT.get()), new Reward(39385, ModItems.BLUE_BUTTONED_VEST.get()),
                new Reward(103558, ModItems.FADED_DENIM_SHIRT.get()), new Reward(205011, ModItems.RED_BUTTONED_VEST.get()),
                new Reward(76156, ModItems.GREEN_BUTTONED_VEST.get()), new Reward(32725, ModItems.TOMATO_SHIRT.get()),
                new Reward(146071, ModItems.FRINGED_VEST.get()), new Reward(32217, ModItems.GLOBBY_SHIRT.get()),
                new Reward(101494, ModItems.MIDNIGHT_DOG_JACKET.get()), new Reward(32325, ModItems.SHRIMP_ENTHUSIAST_SHIRT.get()),
                new Reward(36009, ModItems.TEA_SHIRT.get()), new Reward(366026, ModItems.TRINKET_SHIRT.get()),
                new Reward(122194, ModItems.DARKNESS_SUIT.get()), new Reward(221699, ModItems.MINERAL_DOG_JACKET.get()),
                new Reward(91170, ModItems.WHITE_COLLAR_SAILOR_SHIRT.get()), new Reward(93211, ModItems.DARK_BANDANA_SHIRT.get()),
                new Reward(66846, ModItems.DYEABLE_SAILOR_SHIRT.get()), new Reward(56139, ModItems.RAIN_COAT.get()),
                new Reward(62746, ModItems.MOREL_SHIRT.get()), new Reward(60148, ModItems.SPRING_SHIRT.get()),
                new Reward(30008, ModItems.GREEN_FLANNEL_SHIRT.get()), new Reward(19269, ModItems.OIL_STAINED_SHIRT.get()),
                new Reward(55140, ModItems.LOGO_CAP.get()), new Reward(13628, ModItems.WARM_FLANNEL_SHIRT.get()),
                new Reward(109104, ModItems.SUGAR_SHIRT.get()), new Reward(18573, ModItems.RED_FLANNEL_SHIRT.get()), new Reward(160474, ModItems.TORTILLA_SHIRT.get()),
                new Reward(55395, ModItems.TOASTED_SHIRT.get()), new Reward(76644, ModItems.CARP_SHIRT.get()),
                new Reward(42972, ModItems.BURGER_SHIRT.get()), new Reward(229192, ModItems.COLLARED_SHIRT.get()),
                new Reward(21911, ModItems.BOBO_SHIRT.get()), new Reward(31768, ModItems.FRIED_EGG_SHIRT.get()),
                new Reward(296129, ModItems.REGAL_MANTLE.get()), new Reward(11228, ModItems.RELIC_SHIRT.get()),
                new Reward(66916, ModItems.RANGER_UNIFORM.get()), new Reward(6005, ModItems.BLUE_LONG_VEST.get()),
                new Reward(188557, ModItems.CAPTAINS_UNIFORM.get()), new Reward(106018, ModItems.OFFICER_UNIFORM.get()),
                new Reward(13568, ModItems.BROWN_SUIT.get()), new Reward(41496, ModItems.GOLDEN_SHIRT.get()),
                new Reward(499658, ModItems.FLUFFY_SHIRT.get()), new Reward(85393, ModItems.SAUCE_STAINED_SHIRT.get()),
                new Reward(111502, ModItems.RUSTY_SHIRT.get()), new Reward(57486, ModItems.CIRCUITBOARD_SHIRT.get()),
                new Reward(61069, ModItems.GOGGLES.get()),
                new Reward(24402, ModItems.CANVAS_JACKET.get()), new Reward(171611, ModItems.TRASH_CAN_SHIRT.get()),
                new Reward(14155, ModItems.DOLL_SHIRT.get()), new Reward(37445, ModItems.JEWELRY_SHIRT.get()),
                new Reward(11295, ModItems.ANTIQUITY_SHIRT.get()), new Reward(6942, ModItems.SOFT_ARROW_SHIRT.get()),
                new Reward(43996, ModItems.HIGH_HEAT_SHIRT.get()), new Reward(78080, ModItems.FLAMES_SHIRT.get()),
                new Reward(93021, ModItems.PRISMATIC_SHIRT.get()), new Reward(67919, ModItems.PENDANT_SHIRT.get()),
                new Reward(263828, ModItems.BELTED_COAT.get()), new Reward(3735, ModItems.GOLD_TRIMMED_SHIRT.get()),
                new Reward(177770, ModItems.YOBA_SHIRT.get()), new Reward(70074, ModItems.NECKLACE_SHIRT.get()),
                new Reward(68364, ModItems.SLEEVELESS_OVERALLS.get()), new Reward(15109, ModItems.CARDIGAN.get()),
                new Reward(183112, ModItems.ARCANE_SHIRT.get()), new Reward(40595, ModItems.PLAIN_OVERALLS.get()),
                new Reward(62608, ModItems.CHEF_COAT.get()), new Reward(75508, ModItems.SHIRT_O_THE_SEA.get()),
                new Reward(173719, ModItems.DARK_JACKET.get()), new Reward(21153, ModItems.SUNSET_SHIRT.get()),
                new Reward(147971, ModItems.SPORTS_SHIRT.get()), new Reward(137084, ModItems.HEART_SHIRT_1210.get()),
                new Reward(53254, ModItems.SLIME_SHIRT.get()), new Reward(37971, ModItems.EXCAVATOR_SHIRT.get()),
                new Reward(41059, ModItems.GREEN_THUMB_SHIRT.get()), new Reward(46041, ModItems.BANDANA_SHIRT_1206.get()),
                new Reward(98964, ModItems.BANDANA_SHIRT_1203.get()), new Reward(31266, ModItems.VACATION_SHIRT.get()),
                new Reward(158419, ModItems.SPOTTED_HEADSCARF.get()),
                new Reward(88098, ModItems.TOGA_SHIRT.get()), new Reward(75803, ModItems.STAR_SHIRT.get()),
                new Reward(51881, ModItems.BANDANA_SHIRT_1195.get()), new Reward(27160, ModItems.BACKPACK_SHIRT.get()),
                new Reward(11779, ModItems.PURPLE_BLOUSE.get()), new Reward(145968, ModItems.VINTAGE_POLO.get()));
        var local = new BlockPos(2, 2, 2);
        h.setBlock(local, ModBlocks.OAK_WARDROBE.get());
        var pos = h.absolutePos(local);
        farmer.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        var cabinet = (com.stardew.craft.blockentity.WardrobeBlockEntity) h.getLevel().getBlockEntity(pos);
        var context = serverContext(farmer);
        for (var reward : rewards) {
            var drops = com.stardew.craft.item.tool.PanItem.rollLoot(point, 3, farmer, reward.panned(), 4, pan);
            var garment = drops.stream().filter(s -> s.is(reward.item())).findFirst().orElseThrow(
                    () -> new AssertionError("Pan missed " + reward.item()));
            if (garment.is(ModItems.PRISMATIC_SHIRT.get())) {
                var shirt = (com.stardew.craft.item.cosmetic.StardewShirtItem) garment.getItem();
                var sewing = new TailoringMenu(1, farmer.getInventory());
                sewing.getSlot(0).set(garment.copy());
                sewing.getSlot(1).set(ModItems.BLUEBERRY.toStack());
                h.assertTrue(shirt.isPrismatic() && shirt.dyeMask() != null && sewing.fixedColorInFeed()
                        && !sewing.clickMenuButton(farmer, 0), "Prismatic mounting accepted ordinary dye");
            }
            h.assertTrue(farmer.getInventory().add(garment), "Could not pick up garment");
            var held = farmer.getInventory().getItem(0);
            var cosmetic = (StardewCosmeticItem) reward.item();
            var slot = cosmetic.getCosmeticSlot();
            h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, held)
                    && slot.equipped(PlayerDataManager.getPlayerData(farmer)).is(cosmetic), "Could not wear " + cosmetic);
            int slotType = slot == StardewCosmeticSlot.HAT ? EquipmentActionPayload.SLOT_HAT : EquipmentActionPayload.SLOT_SHIRT;
            EquipmentActionPayload.handle(new EquipmentActionPayload(slotType), context);
            farmer.inventoryMenu.clicked(36, 0, net.minecraft.world.inventory.ClickType.PICKUP, farmer);
            h.assertTrue(farmer.getInventory().getItem(0).is(cosmetic), "Could not remove " + cosmetic);
            WardrobeActionPayload.handle(new WardrobeActionPayload(pos, WardrobeActionPayload.ACTION_STORE_INVENTORY_SLOT, 0), context);
            h.assertTrue(farmer.getInventory().getItem(0).isEmpty(), "Garment stayed in inventory");
        }
        var registry = h.getLevel().registryAccess();
        var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, cabinet.getBlockState());
        reopened.load(cabinet.saveWithFullMetadata());
        h.assertTrue(reopened.itemCount() == rewards.size(), "Panning wardrobe count changed on reload");
        for (var reward : rewards) {
            h.assertTrue(ItemStack.isSameItemSameTags(reopened.removeAt(0), new ItemStack(reward.item())),
                    "Panned garment changed in wardrobe: " + reward.item());
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void dyeTheBowOfAPannedShirt(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BowTailor"));
        com.stardew.craft.player.PlayerStardewDataAPI.setDailyLuckForToday(farmer, 0.1);
        var drops = com.stardew.craft.item.tool.PanItem.rollLoot(new BlockPos(2, 0, 2), 3, farmer, 8751, 4, ModItems.IRIDIUM_PAN.toStack());
        var bow = drops.stream().filter(stack -> stack.is(ModItems.DYEABLE_NEAT_BOW_SHIRT.get())).findFirst().orElseThrow();
        var sewing = new TailoringMenu(1, farmer.getInventory());
        sewing.getSlot(0).set(bow.copy());
        sewing.getSlot(1).set(ModItems.BLUEBERRY.toStack());
        var expected = sewing.preview().copy();
        h.assertTrue(!ItemStack.isSameItemSameTags(bow, expected) && sewing.clickMenuButton(farmer, 0), "Panned bow did not accept dye");
        h.runAfterDelay(31, () -> {
            sewing.broadcastChanges();
            var dyed = sewing.getCarried();
            var shirt = (com.stardew.craft.item.cosmetic.StardewShirtItem) bow.getItem();
            h.assertTrue(ItemStack.isSameItemSameTags(expected, dyed) && shirt.itemLayerColor(dyed, 0) == 0xffffffff
                    && shirt.itemLayerColor(dyed, 1) != shirt.itemLayerColor(bow, 1), "Dye changed the wrong part of the bow shirt");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void feminineHelviteBlouseAndForagedMushroomHeadscarf(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(S)1202", ModItems.CLASSY_TOP_F.get(), p -> crackGeode(h, p,
                        ModItems.MAGMA_GEODE.get(), ModItems.HELVITE.get())),
                new FixedOutfit("(S)1202", ModItems.CLASSY_TOP_F.get(), p -> crackGeode(h, p,
                        ModItems.OMNI_GEODE.get(), ModItems.HELVITE.get())),
                new FixedOutfit("(H)52", ModItems.SPOTTED_HEADSCARF.get(), p -> gatherForage(h, p,
                        ModBlocks.FORAGE_RED_MUSHROOM.get(), "(O)420"))), 1);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void feminineWoolShirtUsesPersonalProfile(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(new FixedOutfit("(S)1041", ModItems.PLAIN_SHIRT_F.get(),
                p -> harvestBarnProduct(h, p, LivestockSpecies.SHEEP, ModItems.WOOL.get()))), 1);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void forestHatsRequirePersonalAchievements(GameTestHelper h) {
        var valley = h.getLevel();
        var farmer = new FakePlayer(valley, new GameProfile(UUID.randomUUID(), "HatCustomer"));
        var guest = new FakePlayer(valley, new GameProfile(UUID.randomUUID(), "HatVisitor"));
        var data = PlayerDataManager.getPlayerData(farmer);
        var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
        h.assertTrue(shop != null && com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, guest).isEmpty(),
                "A new customer saw unearned hats");
        var friendship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(valley);
        var villagers = List.of("robin", "maru", "elliott", "penny", "shane", "sam", "leah", "alex", "emily", "abigail");
        for (String npc : villagers) friendship.getOrCreate(farmer.getUUID(), npc).addPoints(1250, 2500);
        com.stardew.craft.player.HatShopAchievements.friendships(farmer);
        h.assertTrue(data.getMailForTomorrow().stream().filter("hatter"::equals).count() == 1, "First achievement invitation");
        friendship.getOrCreate(farmer.getUUID(), "abigail").addPoints(-100, 2500);
        var recipes = com.stardew.craft.data.OriginalCollectionRequirements.INSTANCE.crafting();
        for (var id : recipes.subList(0, recipes.size() - 1)) data.recordRecipeCrafted(id, 1);
        com.stardew.craft.player.HatShopAchievements.recipes(farmer);
        h.assertTrue(!com.stardew.craft.player.HatShopAchievements.earned(data, 22), "Craft master earned one recipe early");
        com.stardew.craft.player.PlayerStardewDataAPI.recordRecipeCrafted(farmer, com.stardew.craft.port.PortJava.getLast(recipes), 1);
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer);
        h.assertTrue(stock.stream().anyMatch(row -> row.itemId().equals("stardewcraft:santa_hat") && row.price() == 2000)
                && stock.stream().anyMatch(row -> row.itemId().equals("stardewcraft:gnomes_cap") && row.price() == 5000),
                "Missing earned hats or incorrect prices");
        h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, guest).isEmpty()
                && !com.stardew.craft.shop.HatMouseShop.canTrade(farmer), "Shared a personal unlock or traded outside the valley");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void skeletonPrintUsesOriginalBoneGroupAndPrecedence(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BoneGroup"));
        var sewing = new TailoringMenu(1, farmer.getInventory());
        sewing.getSlot(0).set(new ItemStack(ModItems.CLOTH.get()));
        for (int id : List.of(579, 582, 583, 584, 585, 820, 821, 822, 823, 824, 825, 826, 827, 828, 881)) {
            var source = com.stardew.craft.data.VanillaObjectCatalog.entryByKey(Integer.toString(id));
            var item = com.stardew.craft.data.VanillaObjectCatalog.stackFor(source);
            h.assertTrue(!item.isEmpty(), "Missing bone material " + id);
            sewing.getSlot(1).set(item);
            h.assertTrue(sewing.preview().is(ModItems.SKELETON_SHIRT.get()), "Wrong result for bone " + id);
        }
        for (int id : List.of(119, 580, 581, 586, 587, 588, 589)) {
            var item = com.stardew.craft.data.VanillaObjectCatalog.stackFor(
                    com.stardew.craft.data.VanillaObjectCatalog.entryByKey(Integer.toString(id)));
            h.assertTrue(!item.isEmpty(), "Missing earlier bone recipe ingredient " + id);
            sewing.getSlot(1).set(item);
            h.assertTrue(!sewing.preview().is(ModItems.SKELETON_SHIRT.get()), "Bone group hid earlier recipe " + id);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void eggAndMilkShirtsRequireTheirOriginalSpecificProducts(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "DairyShirts"));
        var sewing = new TailoringMenu(1, farmer.getInventory());
        sewing.getSlot(0).set(ModItems.CLOTH.toStack());
        for (Item other : List.of(ModItems.DUCK_EGG.get(), ModItems.OSTRICH_EGG.get(), ModItems.LARGE_GOAT_MILK.get())) {
            sewing.getSlot(1).set(new ItemStack(other));
            h.assertTrue(!sewing.preview().is(ModItems.PLAIN_OVERALLS.get()) && !sewing.preview().is(ModItems.SLEEVELESS_OVERALLS.get())
                    && !sewing.preview().is(ModItems.CARDIGAN.get()), "A broad egg or milk tag claimed a specific animal recipe");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void emilyClothingGiftKeepsFourPersonalRewards(GameTestHelper h) {
        var profile = new GameProfile(UUID.randomUUID(), "EmilyClothes");
        var farmer = new FakePlayer(h.getLevel(), profile);
        for (int i = 1; i < 36; i++) farmer.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        com.stardew.craft.item.cosmetic.EmilyClothingGift.award(farmer);
        var boots = farmer.getInventory().getItem(0);
        h.assertTrue(boots.is(ModItems.EMILYS_MAGIC_BOOTS.get()), "First gift missing");
        var stats = ((StardewBootsItem) boots.getItem()).getEquipmentStats(boots);
        h.assertTrue(stats.getDefense() == 4 && stats.getImmunity() == 4
                && EquipmentActionPayload.tryQuickEquip(farmer, boots), "Magic boot stats or slot changed");
        com.stardew.craft.item.cosmetic.EmilyClothingGift.award(farmer);
        h.assertTrue(farmer.getInventory().getItem(0).isEmpty(), "Replayed gift duplicated boots");

        var rejoined = new FakePlayer(h.getLevel(), profile) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(2, getInventory(), this);
                return java.util.OptionalInt.of(2);
            }
        };
        rejoined.getPersistentData().merge(farmer.getPersistentData().copy());
        com.stardew.craft.item.cosmetic.EmilyClothingGift.openPending(rejoined);
        h.assertTrue(rejoined.containerMenu instanceof com.stardew.craft.gingerisland.ParcelOverflowMenu,
                "Unclaimed clothing lost across logout");
        var grid = ((com.stardew.craft.gingerisland.ParcelOverflowMenu) rejoined.containerMenu).getContainer();
        var pants = ModItems.GENIE_PANTS.toStack();
        PortItemData.set(pants, com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR, new com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor(0x008FEF, true));
        var expected = List.of(ModItems.EMILYS_MAGIC_HAT.toStack(), ModItems.EMILYS_MAGIC_SHIRT.toStack(), pants);
        var wardrobe = new com.stardew.craft.blockentity.WardrobeBlockEntity(h.absolutePos(new BlockPos(2, 2, 2)), ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        var data = PlayerDataManager.getPlayerData(rejoined);
        for (int i = 0; i < expected.size(); i++) {
            var piece = grid.removeItemNoUpdate(i);
            h.assertTrue(ItemStack.isSameItemSameTags(piece, expected.get(i))
                    && EquipmentActionPayload.tryQuickEquip(rejoined, piece), "Wrong outfit piece or color " + i);
            var slot = ((StardewCosmeticItem) expected.get(i).getItem()).getCosmeticSlot();
            h.assertTrue(wardrobe.addFromInventory(slot.equipped(data)), "Could not store Emily's outfit");
            slot.equip(data, ItemStack.EMPTY);
        }
        var reg = h.getLevel().registryAccess();
        var saved = new com.stardew.craft.blockentity.WardrobeBlockEntity(wardrobe.getBlockPos(), wardrobe.getBlockState());
        saved.load(wardrobe.saveWithFullMetadata());
        for (var piece : expected) h.assertTrue(saved.itemsView().stream().anyMatch(stored ->
                ItemStack.isSameItemSameTags(stored, piece)), "Gift changed on wardrobe reload");
        rejoined.containerMenu = rejoined.inventoryMenu;
        com.stardew.craft.item.cosmetic.EmilyClothingGift.openPending(rejoined);
        h.assertTrue(rejoined.containerMenu == rejoined.inventoryMenu, "Overflows were duplicated");
        h.succeed();
    }

    private record FixedOutfit(String sourceId, Item garment, Function<FakePlayer, ItemStack> material) {}

    private static void verifyFixedOutfits(GameTestHelper h, List<FixedOutfit> outfits) {
        verifyFixedOutfits(h, outfits, 0);
    }

    private static void verifyFixedOutfits(GameTestHelper h, List<FixedOutfit> outfits, int gender) {
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, ModBlocks.OAK_WARDROBE.get());
        var cabinet = (com.stardew.craft.blockentity.WardrobeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        for (var outfit : outfits) {
            var farmer = travellingFarmer(h.getLevel(), "FixedColor");
            PlayerDataManager.getPlayerData(farmer).setProfile("Tailor", "Cloth", gender);
            var sewing = new TailoringMenu(1, farmer.getInventory());
            sewing.getSlot(0).set(new ItemStack(ModItems.CLOTH.get()));
            sewing.getSlot(1).set(outfit.material().apply(farmer));
            h.assertTrue(sewing.preview().is(outfit.garment()) && sewing.clickMenuButton(farmer, 0),
                    "Wrong recipe for " + outfit.sourceId() + " using " + sewing.getSlot(1).getItem());
            h.runAfterDelay(31, () -> {
                sewing.broadcastChanges();
                var made = sewing.getCarried();
                var data = PlayerDataManager.getPlayerData(farmer);
                h.assertTrue(made.is(outfit.garment()) && !PortItemData.has(made, com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR)
                        && sewing.getSlot(0).getItem().isEmpty() && sewing.getSlot(1).getItem().isEmpty()
                        && data.hasMailFlag("tailored_" + outfit.sourceId()), "Wrong delivery " + outfit.sourceId());
                sewing.setCarried(ItemStack.EMPTY);
                sewing.getSlot(0).set(made);
                sewing.getSlot(1).set(new ItemStack(ModItems.BLUEBERRY.get()));
                h.assertTrue(!sewing.validRecipe() && !sewing.clickMenuButton(farmer, 0), "Fixed color accepted dye");
                var garment = sewing.getSlot(0).remove(1);
                var slot = ((StardewCosmeticItem) garment.getItem()).getCosmeticSlot();
                h.assertTrue(com.stardew.craft.network.payload.EquipmentActionPayload.tryQuickEquip(farmer, garment)
                        && slot.equipped(data).is(outfit.garment()), "Wrong equipment slot");
                h.assertTrue(cabinet.addFromInventory(slot.equipped(data)), "Wardrobe rejected garment");
                slot.equip(data, ItemStack.EMPTY);
            });
        }
        h.runAfterDelay(34, () -> {
            var registry = h.getLevel().registryAccess();
            var saved = new com.stardew.craft.blockentity.WardrobeBlockEntity(cabinet.getBlockPos(), cabinet.getBlockState());
            saved.load(cabinet.saveWithFullMetadata());
            for (var outfit : outfits) {
                h.assertTrue(saved.itemsView().stream().anyMatch(s -> ItemStack.isSameItemSameTags(
                        s, new ItemStack(outfit.garment()))), "Lost garment on wardrobe reload");
            }
            h.succeed();
        });
    }

    private static ItemStack fishingChestArtifact(com.stardew.craft.fishing.data.TreasureLootManager loot, FakePlayer player,
                                                 boolean golden, Item artifact) {
        com.stardew.craft.museum.MuseumQuestService.onItemReceived(player, ModItems.RUSTY_SPUR.toStack());
        var random = RandomSource.create(108);
        for (int n = 0; n < 8192; n++) {
            for (var drop : loot.generateTreasure(2, golden, random, 5, 0, player)) {
                if (drop.is(artifact)) return drop.copyWithCount(1);
            }
        }
        throw new AssertionError("Fishing treasure did not yield " + artifact);
    }

    private static ItemStack fourCornersDoll(GameTestHelper h, FakePlayer farmer) {
        var farms = FarmInstanceRegistry.get(h.getLevel().getServer());
        var farm = farms.createFarm(farmer.getUUID(), "Tailor", "FourCorners", FarmType.FOUR_CORNERS);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var bobber = farm.getOrigin().offset(100, 25, 220);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(bobber));
            var data = PlayerDataManager.getPlayerData(farmer);
            data.addMailFlag("cursed_doll");
            var fishing = com.stardew.craft.fishing.data.FishingDataManager.get();
            var rng = RandomSource.create(45);
            for (int i = 0; i < 64; i++) {
                var caught = fishing.selectFish(farmer, valley.level, bobber, 3, rng);
                if (caught.isPresent() && caught.get().stack().is(ModItems.ANCIENT_DOLL.get())) {
                    var doll = caught.get().stack();
                    com.stardew.craft.fishing.server.FishingCatchProgress.record(farmer, doll, 1);
                    h.assertTrue(data.hasMailFlag("eric's_prank_1"), "Catching the cursed doll did not mark its one-time reward");
                    return doll;
                }
            }
            throw new AssertionError("Cursed doll did not bite on Four Corners Farm");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            farms.deleteFarm(farmer.getUUID());
        }
    }

    private static ItemStack farmArtifact(GameTestHelper h, FakePlayer farmer, Item wanted) {
        var farms = FarmInstanceRegistry.get(h.getLevel().getServer());
        var farm = farms.createFarm(farmer.getUUID(), "Tailor", "FarmSpot", FarmType.STANDARD);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var origin = farm.getOrigin().offset(32, 0, 32);
            h.assertTrue("Farm".equals(com.stardew.craft.manager.ArtifactDropService.resolveLocation(valley.level, origin)),
                    "Artifact test did not resolve to the owned farm");
            var hoe = ModItems.HOE.toStack();
            for (var position : BlockPos.betweenClosed(origin, origin.offset(63, 0, 63))) {
                for (var drop : com.stardew.craft.manager.ArtifactDropService.rollDrops(valley.level, position, farmer, hoe)) {
                    if (drop.is(wanted)) return drop;
                }
            }
            throw new AssertionError("Farm artifact spots did not yield " + wanted);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            farms.deleteFarm(farmer.getUUID());
        }
    }

    private static ItemStack regionalArtifact(GameTestHelper h, FakePlayer farmer, String regionId, String sourceName, Item wanted) {
        var region = com.stardew.craft.api.v1.world.StardewRegions.get(new ResourceLocation("stardewcraft", regionId)).orElseThrow();
        var hoe = ModItems.HOE.toStack();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            for (var box : region.includes()) {
                var low = box.min();
                var high = box.max();
                int y = (low.getY() + high.getY()) / 2;
                for (var tile : BlockPos.betweenClosed(low.getX(), y, low.getZ(), high.getX(), y, high.getZ())) {
                    if (!sourceName.equals(com.stardew.craft.manager.ArtifactDropService.resolveLocation(valley.level, tile))) continue;
                    for (var drop : com.stardew.craft.manager.ArtifactDropService.rollDrops(valley.level, tile, farmer, hoe)) {
                        if (drop.is(wanted)) return drop;
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        throw new AssertionError("No " + wanted + " in the " + sourceName + " artifact spot table");
    }

    private static ItemStack collectMineral(GameTestHelper h, FakePlayer farmer, Item mineral) {
        var pos = h.absolutePos(new BlockPos(2, 2, 4));
        var level = h.getLevel();
        var state = net.minecraft.world.level.block.Block.byItem(mineral).defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        PortBlockInteraction.stateUseWithoutItem(state, level, farmer, new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        int index = farmer.getInventory().findSlotMatchingItem(new ItemStack(mineral));
        h.assertTrue(index >= 0 && level.isEmptyBlock(pos), "Mineral pickup failed for " + mineral);
        return farmer.getInventory().removeItem(index, 1);
    }

    private static ItemStack chopStump(GameTestHelper h, FakePlayer farmer) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        var stump = (com.stardew.craft.block.decor.ResourceClumpBlock) ModBlocks.LARGE_STUMP.get();
        var state = stump.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        farmer.setItemInHand(hand, new ItemStack(ModItems.AXE.get()));
        com.stardew.craft.event.ResourceClumpEvents.onBlockBreak(
                new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, pos, state, farmer));
        h.assertTrue(level.getBlockState(pos).is(stump), "Basic axe destroyed a hardwood stump");
        farmer.setItemInHand(hand, new ItemStack(ModItems.COPPER_AXE.get()));
        stump.breakClump(level, pos, state, farmer);
        h.assertTrue(level.getBlockState(pos).isAir(), "Copper axe failed to fell the stump");
        return takeMaterialDrop(h, pos, ModItems.WOOD_HARD.get(), 2);
    }

    private static ItemStack openCoalBackpack(GameTestHelper h, FakePlayer farmer) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 4));
        var cache = ModBlocks.MINE_COAL_BACKPACK.get();
        var state = cache.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        PortBlockInteraction.stateUseWithoutItem(state, level, farmer, hit);
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit);
        return takeMaterialDrop(h, pos, ModItems.COAL.get(), 6);
    }

    private static ItemStack takeMaterialDrop(GameTestHelper h, BlockPos pos, Item expected, int expectedCount) {
        var drops = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1), entity -> entity.getItem().is(expected));
        h.assertTrue(drops.stream().mapToInt(entity -> entity.getItem().getCount()).sum() == expectedCount,
                "Wrong amount of " + expected + " dropped");
        var material = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copyWithCount(1);
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        return material;
    }

    private static ItemStack collectChargedBattery(GameTestHelper h, FakePlayer farmer) {
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        var level = h.getLevel();
        level.setBlockAndUpdate(pos, ModBlocks.LIGHTNING_ROD.get().defaultBlockState());
        var rod = (com.stardew.craft.blockentity.LightningRodBlockEntity) level.getBlockEntity(pos);
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay(), time = clock.getCurrentTime();
        try {
            clock.setCurrentTime(720);
            rod.startChargingFromStrike();
            h.assertTrue(rod.isWorking() && !rod.isReady(), "Newly struck rod should be charging");
            setDate(clock, today + 1);
            clock.setCurrentTime(360);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
            h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit).consumesAction() && !rod.isBusy(),
                    "Could not collect the charged rod next morning");
            var product = farmer.getInventory().removeItem(0, 1);
            h.assertTrue(product.is(ModItems.BATTERY_PACK.get()), "Lightning rod did not produce a battery");
            return product;
        } finally {
            setDate(clock, today);
            clock.setCurrentTime(time);
        }
    }

    private static ItemStack preserveCrop(GameTestHelper h, FakePlayer farmer, Item crop, Item expected) {
        return preserveIngredient(h, farmer, new ItemStack(crop), crop, expected);
    }

    private static ItemStack preserveIngredient(GameTestHelper h, FakePlayer farmer, ItemStack input, Item flavor, Item expected) {
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        var level = h.getLevel();
        level.setBlockAndUpdate(pos, ModBlocks.PRESERVES_JAR.get().defaultBlockState());
        var jar = (com.stardew.craft.blockentity.PreservesJarBlockEntity) level.getBlockEntity(pos);
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay(), time = clock.getCurrentTime();
        try {
            clock.setCurrentTime(360);
            h.assertTrue(jar.tryInsert(input, farmer) && input.isEmpty() && jar.isWorking(), "Jar refused " + flavor);
            int duration = expected == ModItems.CAVIAR.get() ? 6000 : 4000;
            int dayMinutes = com.stardew.craft.blockentity.TimedProductionBlockEntity.EFFECTIVE_MINUTES_PER_DAY;
            int ready = StardewTimeManager.MORNING_START + duration % dayMinutes;
            setDate(clock, today + duration / dayMinutes);
            clock.setCurrentTime(ready - 1);
            com.stardew.craft.blockentity.PreservesJarBlockEntity.serverTick(level, pos, jar.getBlockState(), jar);
            h.assertTrue(!jar.isReady(), "Preserves finished early");
            clock.setCurrentTime(ready);
            com.stardew.craft.blockentity.PreservesJarBlockEntity.serverTick(level, pos, jar.getBlockState(), jar);
            h.assertTrue(jar.isReady(), "Preserves not ready after " + duration + " minutes");
            var product = jar.harvestOne();
            var source = com.stardew.craft.item.artisan.PreservesItem.getSourceItemId(product);
            h.assertTrue(product.is(expected) && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(flavor).equals(source),
                    "Wrong preserved ingredient");
            return product;
        } finally {
            setDate(clock, today);
            clock.setCurrentTime(time);
        }
    }

    private static ItemStack mayonnaise(GameTestHelper h, FakePlayer farmer, Item egg) {
        return mayonnaise(h, farmer, new ItemStack(egg));
    }

    private static ItemStack mayonnaise(GameTestHelper h, FakePlayer farmer, ItemStack egg) {
        var pos = new BlockPos(5, 2, 3);
        h.setBlock(pos, ModBlocks.MAYONNAISE_MACHINE.get());
        var machine = (com.stardew.craft.blockentity.MayonnaiseMachineBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        h.assertTrue(machine.tryInsert(egg, farmer) && machine.applyFairyDust(), "Egg could not be processed");
        return machine.harvestOne();
    }

    private static ItemStack harvestSalmonberry(GameTestHelper h, FakePlayer player) {
        var level = h.getLevel();
        var time = StardewTimeManager.get();
        int today = time.getAbsoluteDay();
        var kind = com.stardew.craft.block.nature.BerryBushBlock.BerryKind.SALMONBERRY;
        try {
            setDate(time, 15);
            for (var local : BlockPos.betweenClosed(1, 2, 1, 5, 2, 5)) {
                var pos = h.absolutePos(local);
                if (!com.stardew.craft.block.nature.BerryBushBlock.hasBerriesToday(pos, kind, time.getAbsoluteDay())) continue;
                h.setBlock(local, ModBlocks.BERRY_BUSH.get());
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
                h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, player, hit).consumesAction(), "Ripe wild bush rejected harvest");
                var berry = player.getInventory().removeItem(0, 1);
                h.assertTrue(berry.is(ModItems.VANILLA_CATEGORY_ITEMS.get("salmonberry").get()), "Spring bush gave wrong berry");
                return berry;
            }
            throw new AssertionError("No ripe spring bush position");
        } finally {
            setDate(time, today);
        }
    }

    private static ItemStack mineGem(GameTestHelper h, FakePlayer farmer, String sourceId, Item expected) {
        return takeMaterialDrop(h, breakMiningNode(h, farmer, sourceId, 5), expected, 1);
    }

    private static BlockPos breakMiningNode(GameTestHelper h, FakePlayer farmer, String sourceId, int health) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var node = com.stardew.craft.mining.MineStoneMining.stateForSource(sourceId, health).orElseThrow();
        level.setBlockAndUpdate(pos.below(), ModBlocks.MINE_EARTH_SOIL.get().defaultBlockState());
        level.setBlockAndUpdate(pos, node);
        farmer.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        farmer.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        PlayerDataManager.getPlayerData(farmer).setEnergy(100);
        farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_PICKAXE));
        MineStoneGameTests.withMiningDataLevel(h, () ->
                h.assertTrue(farmer.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos), "Failed to mine gem node " + sourceId));
        return pos;
    }

    private static ItemStack collectMinedOre(GameTestHelper h, FakePlayer farmer, String sourceId, int health, Item ore, int count) {
        var level = h.getLevel();
        var batch = ItemStack.EMPTY;
        while (batch.getCount() < count) {
            var pos = breakMiningNode(h, farmer, sourceId, health);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(1), e -> e.getItem().is(ore));
            h.assertTrue(!drops.isEmpty(), "Mined node did not drop " + ore);
            for (var drop : drops) {
                if (batch.isEmpty()) batch = drop.getItem().copy();
                else batch.grow(drop.getItem().getCount());
                drop.discard();
            }
        }
        return batch.copyWithCount(count);
    }

    private static ItemStack smeltMinedOre(GameTestHelper h, FakePlayer farmer, String sourceId, int health,
                                          Item ore, Item ingot, int minutes) {
        var batch = collectMinedOre(h, farmer, sourceId, health, ore, 5);
        return smeltForTailoring(h, farmer, batch, ingot, minutes, 1);
    }

    private static ItemStack smeltForTailoring(GameTestHelper h, FakePlayer farmer, ItemStack batch, Item ingot,
                                              int minutes, int yield) {
        var level = h.getLevel();
        var coal = openCoalBackpack(h, farmer);
        var local = new BlockPos(4, 2, 4);
        h.setBlock(local, ModBlocks.FURNACE.get());
        var pos = h.absolutePos(local);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var furnace = (com.stardew.craft.blockentity.FurnaceBlockEntity) level.getBlockEntity(pos);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var clock = StardewTimeManager.get();
        int previous = clock.getCurrentTime();
        try {
            clock.setCurrentTime(360);
            farmer.setItemInHand(hand, batch);
            h.assertTrue(farmer.getInventory().add(coal), "Could not pick up furnace fuel");
            PortBlockInteraction.stateUseItemOn(level.getBlockState(pos), farmer.getItemInHand(hand), level, farmer, hand, hit);
            h.assertTrue(farmer.getItemInHand(hand).isEmpty() && furnace.getRemainingAbsMinutes() == minutes
                    && farmer.getInventory().countItem(ModItems.COAL.get()) == 0, "Wrong furnace cost or duration");
            clock.setCurrentTime(360 + minutes);
            com.stardew.craft.blockentity.FurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit).consumesAction(), "Could not harvest furnace");
            int slot = farmer.getInventory().findSlotMatchingItem(new ItemStack(ingot));
            h.assertTrue(slot >= 0 && farmer.getInventory().countItem(ingot) == yield, "Wrong furnace yield for " + ingot);
            return farmer.getInventory().removeItem(slot, 1);
        } finally {
            clock.setCurrentTime(previous);
        }
    }

    private static ItemStack brewForTailoring(GameTestHelper h, FakePlayer farmer, Item ingredient, Item expected) {
        var pos = new BlockPos(5, 2, 3);
        h.setBlock(pos, ModBlocks.KEG.get());
        var keg = (com.stardew.craft.blockentity.KegBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        h.assertTrue(keg.tryInsert(new ItemStack(ingredient), farmer) && keg.applyFairyDust(), "Keg rejected " + ingredient);
        var drink = keg.harvestOne();
        h.assertTrue(drink.is(expected), "Unexpected keg product " + drink);
        return drink;
    }

    private static ItemStack mineDrop(int nodeId, long seed, Item expected) {
        var node = new com.stardew.craft.mining.MineStoneMining.Context(nodeId, 1, 0, 0, 0, false, false,
                false, false, false, false, 0, 0, false);
        return com.stardew.craft.mining.MineStoneMining.roll(node, RandomSource.create(seed)).drops()
                .stream().filter(drop -> drop.is(expected)).findFirst().orElseThrow().copyWithCount(1);
    }

    private static ItemStack defeatGreenSlime(GameTestHelper h, FakePlayer farmer) {
        var pos = h.absolutePos(new BlockPos(3, 2, 4));
        var level = h.getLevel();
        var slime = com.stardew.craft.entity.ModEntities.GREEN_SLIME.get().create(level);
        slime.setPos(pos.getCenter());
        slime.getRandom().setSeed(0);
        slime.initialize(1);
        h.assertTrue(com.stardew.craft.monster.MonsterFactory.add(level, slime), "Slime did not spawn");
        slime.setHealth(1);
        farmer.setPos(slime.position().add(0, 0, 1));
        farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.RUSTY_SWORD.toStack());
        MineStoneGameTests.withMiningDataLevel(h, () -> farmer.attack(slime));
        h.assertTrue(!slime.isAlive(), "Sword did not defeat the injured slime");
        return takeMaterialDrop(h, pos, ModItems.SLIME_ITEM.get(), 1);
    }

    private static ItemStack monsterDrop(String species, long seed, Item expected) {
        var mob = com.stardew.craft.monster.MonsterDefinitions.require(new ResourceLocation("stardewcraft", species));
        return mob.rollDrops(RandomSource.create(seed)).stream().map(ResourceLocation::new)
                .map(net.minecraft.core.registries.BuiltInRegistries.ITEM::get)
                .filter(item -> item == expected).map(ItemStack::new).findFirst().orElseThrow();
    }

    private static ItemStack hayStock(GameTestHelper h, FakePlayer farmer) {
        var shop = com.stardew.craft.shop.ShopRegistry.get("AnimalShop");
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("AnimalShop", shop, farmer);
        h.assertTrue(stock.stream().anyMatch(row -> row.itemId().equals("stardewcraft:hay") && row.price() == 50),
                "Marnie is missing hay");
        return new ItemStack(ModItems.HAY.get());
    }

    private static ItemStack gatherForage(GameTestHelper h, FakePlayer farmer,
                                         net.minecraft.world.level.block.Block block, String qualifiedId) {
        var local = new BlockPos(4, 2, 3);
        h.setBlock(local.below(), Blocks.DIRT);
        h.setBlock(local, block);
        return collectForage(h, farmer, h.absolutePos(local), qualifiedId);
    }

    private static ItemStack harvestWildSeed(GameTestHelper h, FakePlayer farmer, net.minecraft.world.level.block.Block seeds,
                                             net.minecraft.world.level.block.Block forage, String id) {
        var local = new BlockPos(5, 2, 3);
        var pos = h.absolutePos(local);
        var level = h.getLevel();
        var crop = (com.stardew.craft.block.crop.WildSeedCropBlock) seeds;
        var mature = crop.defaultBlockState().setValue(com.stardew.craft.block.crop.StardewCropBlock.AGE,
                com.stardew.craft.block.crop.StardewCropBlock.MAX_AGE);
        h.setBlock(local.below(), Blocks.FARMLAND);
        for (int i = 0; i < 128; i++) {
            level.setBlock(pos, mature, 3);
            crop.growCropOneDay(level, pos, mature, true, new com.stardew.craft.manager.CropGrowthManager.CropGrowthState());
            if (level.getBlockState(pos).is(forage)) return collectForage(h, farmer, pos, id);
        }
        throw new AssertionError("Mature wild seeds never yielded " + id);
    }

    private static ItemStack collectForage(GameTestHelper h, FakePlayer farmer, BlockPos pos, String qualifiedId) {
        Item expected = FishPondQualifiedItemService.createItemStack(qualifiedId, 1).getItem();
        var level = h.getLevel();
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit);
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1), entity -> entity.getItem().is(expected));
        h.assertTrue(level.getBlockState(pos).isAir() && drops.size() == 1, "Foraging did not yield " + expected);
        var stack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
        com.stardew.craft.port.PortJava.getFirst(drops).discard();
        return stack;
    }

    private static ItemStack digTruffle(GameTestHelper h, FakePlayer farmer) {
        var level = h.getLevel();
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(farmer.getUUID(), "Tailor", "Pig", FarmType.STANDARD);
        var pos = farm.getFarmBoundsMin().offset(12, 2, 12);
        var anchor = pos.west(6);
        var home = BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(), PrefabDefinitions.BARN,
                BuildingRecord.Mode.SELF_BUILT, level.dimension().location(), anchor, anchor, Direction.SOUTH,
                new BuildingBounds(anchor, anchor.offset(2, 3, 2)));
        var buildings = BuildingWorldData.get(server);
        var animals = LivestockWorldData.get(server);
        var clock = StardewTimeManager.get();
        int time = clock.getCurrentTime(), season = clock.getCurrentSeason();
        String weather = WeatherManager.getCurrentWeather(level);
        var pig = new LivestockRecord(UUID.randomUUID(), farmer.getUUID(), farm.getInstanceId(), home.id(), "TrufflePig", 1024, 0,
                new LivestockCare(30, 30, 0, 255, 255, 2, 0, true)).species(LivestockSpecies.PIG).produce("truffle");
        try {
            h.assertTrue(buildings.register(home) == BuildingWorldData.Result.SUCCESS, "Could not register pig barn");
            for (int tier = 1; tier <= LivestockSpecies.PIG.minimumTier(); tier++) {
                h.assertTrue(buildings.acceptSelf(home.id(), home.revision(), tier) == BuildingWorldData.Result.SUCCESS, "Pig barn upgrade failed");
                home = buildings.find(home.id());
            }
            level.getChunkAt(pos);
            for (var tile : List.of(pos, pos.north(), pos.south(), pos.east(), pos.west())) {
                level.setBlock(tile.below(), Blocks.DIRT.defaultBlockState(), 3);
                level.setBlock(tile, Blocks.AIR.defaultBlockState(), 3);
            }
            animals.put(pig);
            clock.setCurrentTime(600);
            clock.setCurrentSeason(0);
            WeatherManager.setWeather(level, "Sun");
            h.assertTrue(com.stardew.craft.animal.runtime.LivestockTruffles.dig(level, pig, home, pos), "Mature pig could not dig");
            var ground = animals.eggs().stream().filter(product -> product.animal().equals(pig.id())).findFirst().orElseThrow();
            var projection = com.stardew.craft.entity.ModEntities.LIVESTOCK_PRODUCT.get().create(level);
            projection.setUUID(ground.id());
            projection.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(ground.position()));
            farmer.setPos(projection.position());
            projection.playerTouch(farmer);
            h.assertTrue(animals.egg(ground.id()) == null, "Collected truffle still registered on the ground");
            var truffle = farmer.getInventory().removeItem(0, 1);
            h.assertTrue(truffle.is(ModItems.TRUFFLE.get()), "Collected pig product was not a truffle");
            return truffle;
        } finally {
            clock.setCurrentTime(time);
            clock.setCurrentSeason(season);
            WeatherManager.setWeather(level, weather);
            animals.remove(pig.id());
            buildings.demolish(home.id());
            farms.deleteFarm(farmer.getUUID());
        }
    }

    private static ItemStack collectCoopProduct(GameTestHelper h, FakePlayer farmer, LivestockSpecies species, Item expected) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var farm = UUID.randomUUID();
        var coop = new BuildingRecord(UUID.randomUUID(), farm, 0, new net.minecraft.resources.ResourceLocation("stardewcraft:coop"),
                BuildingRecord.Mode.PREFAB, level.dimension().location(), pos, pos, Direction.SOUTH,
                new BuildingBounds(pos, pos.offset(3, 3, 3)), BuildingRecord.Phase.READY, Math.max(2, species.minimumTier()), BuildingRecord.Residence.VALID, 1, "");
        var animal = new LivestockRecord(UUID.randomUUID(), farmer.getUUID(), farm, coop.id(), "CoopAnimal", 1012, 0,
                new LivestockCare(30, 30, expected == ModItems.EGG_WHITE.get() || expected == ModItems.EGG_BROWN.get() ? 0 : 1000,
                        255, 255, 2, 0, true)).species(species);
        var products = new java.util.ArrayList<LivestockWorldData.Product>();
        for (int day = 1; day <= 112; day++) {
            animal = animal.withCare(animal.settledDay(), animal.care().pet(species, false, false));
            animal = LivestockDayState.settle(level, coop, animal, day, true, false, false, true,
                    com.stardew.craft.util.StardewDeterministicRandom.create(1012, day, 0), products, 0);
            for (var product : products) {
                var stack = PortItemStacks.parseOptional(level.registryAccess(), product.stackData());
                if (stack.is(expected)) return stack;
            }
            products.clear();
        }
        throw new AssertionError("Fed, mature " + species + " failed to produce " + expected);
    }

    private static ItemStack harvestBarnProduct(GameTestHelper h, FakePlayer farmer, LivestockSpecies species, Item expected) {
        var level = h.getLevel();
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(farmer.getUUID(), "Tailor", "Barn", FarmType.STANDARD);
        var buildings = BuildingWorldData.get(server);
        var livestock = LivestockWorldData.get(server);
        boolean shear = species == LivestockSpecies.SHEEP;
        var type = shear ? com.stardew.craft.entity.ModEntities.SHEEP.get()
                : species.family().equals(LivestockSpecies.WHITE_COW.family()) ? com.stardew.craft.entity.ModEntities.COW.get()
                : com.stardew.craft.entity.ModEntities.GOAT.get();
        var entity = type.create(level);
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var home = BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(), PrefabDefinitions.BARN,
                BuildingRecord.Mode.SELF_BUILT, level.dimension().location(), pos, pos, Direction.SOUTH,
                new BuildingBounds(pos, pos.offset(3, 3, 3)));
        try {
            h.assertTrue(buildings.register(home) == BuildingWorldData.Result.SUCCESS, "Test barn claim unavailable");
            for (int tier = 1; tier <= species.minimumTier(); tier++) {
                h.assertTrue(buildings.acceptSelf(home.id(), home.revision(), tier) == BuildingWorldData.Result.SUCCESS,
                        "Barn upgrade failed at tier " + tier);
                home = buildings.find(home.id());
            }
            var animal = new LivestockRecord(entity.getUUID(), farmer.getUUID(), farm.getInstanceId(), home.id(), "BarnAnimal", 1024, 0,
                    new LivestockCare(30, 30, expected == ModItems.LARGE_GOAT_MILK.get() || expected == ModItems.LARGE_MILK.get() ? 1000 : 0, 255, 255, 2, 0, true)).species(species);
            farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(shear ? ModItems.SHEARS.get() : ModItems.MILK_PAIL.get()));
            for (int day = 1; day <= 16; day++) {
                animal = LivestockDayState.settle(level, home, animal, day, true, false, false, true,
                        com.stardew.craft.util.StardewDeterministicRandom.create(1024, day, 0), new java.util.ArrayList<>(), 0);
                if (animal.produce().isEmpty()) continue;
                livestock.put(animal);
                LivestockProjection.refresh(entity, animal);
                entity.mobInteract(farmer, net.minecraft.world.InteractionHand.MAIN_HAND);
                animal = livestock.find(entity.getUUID());
                h.assertTrue(animal.produce().isEmpty(), "Tool failed to harvest " + species);
                for (int slot = 0; slot < 36; slot++) {
                    if (farmer.getInventory().getItem(slot).is(expected)) return farmer.getInventory().removeItem(slot, 1);
                }
            }
            throw new AssertionError("No " + expected + " after 16 days");
        } finally {
            livestock.remove(entity.getUUID());
            buildings.demolish(home.id());
            farms.deleteFarm(farmer.getUUID());
        }
    }

    private static ItemStack receiveCookie(GameTestHelper h, FakePlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        var time = StardewTimeManager.get();
        data.addMoney(Math.toIntExact(4999 - data.getTotalMoneyEarned()));
        time.syncDateTriggeredMailOnLogin(farmer);
        h.assertTrue(!data.getMailbox().contains("mom1"), "Mom sent cookies below 5000g lifetime earnings");
        data.addMoney(1);
        time.syncDateTriggeredMailOnLogin(farmer);
        h.assertTrue(data.getMailbox().contains("mom1") && MailRegistry.get("mom1").getMoney() == 0,
                "Expected the 5000g letter with cookies");
        data.setProfile("Tailor", "Cloth", 1);
        time.syncDateTriggeredMailOnLogin(farmer);
        h.assertTrue(!data.getMailbox().contains("dad1"), "Both parent letters queued for the same milestone");
        while (data.hasMailInMailbox() && !data.hasMailFlag("mom1")) com.stardew.craft.mail.MailService.openNextMail(farmer);
        var cookie = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("223"));
        for (int slot = 0; slot < 36; slot++) {
            var stack = farmer.getInventory().getItem(slot);
            if (!cookie.isEmpty() && stack.is(cookie.getItem()) && stack.getCount() == 1) return farmer.getInventory().removeItem(slot, 1);
        }
        throw new AssertionError("Opening Mom's letter did not deliver the cookie");
    }

    private static ItemStack craftLinusBait(GameTestHelper h, FakePlayer farmer) {
        var level = farmer.serverLevel();
        var event = EventRegistry.getById("26");
        var clock = StardewTimeManager.get();
        int time = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var session = new java.util.concurrent.atomic.AtomicLong();
        farmer.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(farmer.server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), farmer) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.unwrap(packet) instanceof com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                        && custom.payload() instanceof TriggerEventPayload start) session.set(start.sessionId());
            }
        };
        try {
            clock.setCurrentTime(20 * 60);
            WeatherManager.setWeather(level, "Sun");
            var friendship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level)
                    .getOrCreate(farmer.getUUID(), "linus");
            h.assertTrue(!ServerPreconditionEvaluator.evaluate(farmer, level, event.preconditions()), "Bait lesson started early");
            friendship.addPoints(1000, 2500);
            h.assertTrue(ServerPreconditionEvaluator.evaluate(farmer, level, event.preconditions())
                    && ServerCutsceneTracker.startEvent(farmer, event.id()), "Linus did not start the four-heart lesson");
            var commands = event.rawCommands();
            for (int i = 0; i < commands.size(); i++) {
                var cmd = commands.get(i);
                if ("add_recipe".equals(cmd.get("cmd").getAsString())) {
                    CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(event.id(), session.get(), i,
                            "add_recipe", cmd.get("recipe").getAsString()), serverContext(farmer));
                }
            }
        } finally {
            ServerCutsceneTracker.clear(farmer);
            clock.setCurrentTime(time);
            WeatherManager.setWeather(level, weather);
        }
        h.assertTrue(PlayerDataManager.getPlayerData(farmer).isRecipeUnlocked("wild_bait"), "Linus did not teach wild bait");
        farmer.getInventory().add(new ItemStack(ModItems.FIBER.get(), 10));
        farmer.getInventory().add(new ItemStack(ModItems.BUG_MEAT.get(), 5));
        farmer.getInventory().add(new ItemStack(ModItems.SLIME_ITEM.get(), 5));
        com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload.handle(
                new com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload("wild_bait", 1), serverContext(farmer));
        var bait = farmer.containerMenu.getCarried();
        h.assertTrue(bait.is(ModItems.WILD_BAIT.get()) && bait.getCount() == 5, "Crafting did not produce five wild bait");
        var spool = bait.split(1);
        farmer.getInventory().add(bait);
        farmer.containerMenu.setCarried(ItemStack.EMPTY);
        return spool;
    }

    private static ItemStack craftFertilizer(GameTestHelper h, FakePlayer farmer, Item item) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        var data = PlayerDataManager.getPlayerData(farmer);
        if (id.equals("deluxe_fertilizer") || id.equals("deluxe_retaining_soil") || id.equals("hyper_speed_gro")) {
            // The island and Qi shops sell these three recipes. Exercise crafting after the purchase.
            data.unlockRecipe(id);
        } else {
            var skill = item == ModItems.TREE_FERTILIZER.get() ? com.stardew.craft.player.SkillType.FORAGING
                    : com.stardew.craft.player.SkillType.FARMING;
            com.stardew.craft.player.PlayerStardewDataAPI.addExperience(farmer, skill, 15000);
            var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(farmer);
            com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(farmer, levels);
        }
        return craftKnownRecipe(h, farmer, item);
    }

    private static ItemStack craftKnownRecipe(GameTestHelper h, FakePlayer farmer, Item item) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        h.assertTrue(PlayerDataManager.getPlayerData(farmer).isRecipeUnlocked(id), "Missing crafting recipe " + id);
        for (var ingredient : com.stardew.craft.player.StardewCraftingRecipeData.toExpandedIngredients(id, false)) {
            h.assertTrue(farmer.getInventory().add(ingredient.getItems()[0].copyWithCount(1)), "Could not supply " + id);
        }
        com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload.handle(
                new com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload(id, 1), serverContext(farmer));
        var made = farmer.containerMenu.getCarried();
        h.assertTrue(made.is(item), "Crafting did not deliver " + id);
        farmer.containerMenu.setCarried(ItemStack.EMPTY);
        return made.copyWithCount(1);
    }

    private static ItemStack craftCombatPotion(GameTestHelper h, FakePlayer farmer, Item item, int experience) {
        var skill = com.stardew.craft.player.SkillType.COMBAT;
        com.stardew.craft.player.PlayerStardewDataAPI.addExperience(farmer, skill, experience);
        var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(farmer);
        com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(farmer, levels);
        return craftKnownRecipe(h, farmer, item);
    }

    private static ItemStack craftWizardMusk(GameTestHelper h, FakePlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        var world = com.stardew.craft.specialorder.SpecialOrderWorldData.get(h.getLevel());
        var definition = com.stardew.craft.specialorder.SpecialOrderDefinitions.get("Wizard2");
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        var order = com.stardew.craft.specialorder.SpecialOrderInstance.create(definition, 58, 64);
        order.setAccepted(true);
        order.addParticipant(farmer.getUUID());
        boolean hadCompleted = world.completedOrderIds().contains("Wizard2");
        world.active().add(order);
        try {
            setDate(clock, 58);
            com.stardew.craft.specialorder.SpecialOrderManager.recordMonsterSlain(farmer, "Prismatic Slime");
            var jelly = ModItems.PRISMATIC_JELLY.toStack();
            com.stardew.craft.specialorder.SpecialOrderManager.recordNpcDelivery(farmer, "wizard", jelly);
            h.assertTrue(order.complete() && jelly.isEmpty(), "Wizard rejected prismatic jelly");
            setDate(clock, 59);
            data.deliverTomorrowMail(59);
            while (data.hasMailInMailbox()) com.stardew.craft.mail.MailService.openNextMail(farmer);
            h.assertTrue(data.hasMailFlag("WizardReward"), "Wizard reward letter did not arrive");
            return craftKnownRecipe(h, farmer, ModItems.MONSTER_MUSK.get());
        } finally {
            world.active().remove(order);
            if (!hadCompleted) world.completedOrderIds().remove("Wizard2");
            world.setDirty();
            setDate(clock, date);
        }
    }

    private static ItemStack craftFieldSnack(GameTestHelper h, FakePlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        var skill = com.stardew.craft.player.SkillType.FORAGING;
        h.assertTrue(!data.isRecipeUnlocked("field_snack"), "Field snack known before foraging level one");
        com.stardew.craft.player.PlayerStardewDataAPI.addExperience(farmer, skill, 100);
        var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(farmer);
        com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(farmer, levels);
        h.assertTrue(data.getRawSkillLevel(skill) == 1 && data.isRecipeUnlocked("field_snack"), "Foraging did not teach field snack");
        for (var seed : List.of(ModItems.ACORN, ModItems.MAPLE_SEED, ModItems.PINE_CONE)) farmer.getInventory().add(seed.toStack());
        com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload.handle(
                new com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload("field_snack", 1), serverContext(farmer));
        var snack = farmer.containerMenu.getCarried();
        h.assertTrue(snack.is(ModItems.FIELD_SNACK.get()) && snack.getCount() == 1, "Field snack not crafted");
        farmer.containerMenu.setCarried(ItemStack.EMPTY);
        return snack;
    }

    private static ItemStack cookLevelThreeDish(GameTestHelper h, FakePlayer farmer, com.stardew.craft.player.SkillType skill,
                                                String recipe, String output, String... ingredients) {
        var data = PlayerDataManager.getPlayerData(farmer);
        h.assertTrue(!data.isRecipeUnlocked(recipe), "Known before level three: " + recipe);
        com.stardew.craft.player.PlayerStardewDataAPI.addExperience(farmer, skill, 770);
        var levels = com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(farmer);
        com.stardew.craft.player.PlayerStardewDataAPI.applySkillLevelRecipeUnlocks(farmer, levels);
        h.assertTrue(data.getRawSkillLevel(skill) == 3 && data.isRecipeUnlocked(recipe), "Level three did not teach " + recipe);
        return cook(h, farmer, recipe, output, ingredients);
    }

    private static ItemStack pressMilk(GameTestHelper h, FakePlayer farmer, LivestockSpecies species, Item milkItem) {
        var milk = harvestBarnProduct(h, farmer, species, milkItem);
        var local = new BlockPos(3, 2, 3);
        h.setBlock(local, ModBlocks.CHEESE_PRESS.get());
        var pos = h.absolutePos(local);
        var level = h.getLevel();
        var press = (com.stardew.craft.blockentity.CheesePressBlockEntity) level.getBlockEntity(pos);
        var clock = StardewTimeManager.get();
        int originalTime = clock.getCurrentTime();
        try {
            clock.setCurrentTime(360);
            h.assertTrue(press.tryInsert(milk, farmer) && !press.isReady(), "Cheese press did not take milk");
            clock.setCurrentTime(560);
            com.stardew.craft.blockentity.CheesePressBlockEntity.serverTick(level, pos, press.getBlockState(), press);
            h.assertTrue(press.isReady(), "Cheese press failed to finish in 200 minutes");
            return press.harvestOne();
        } finally {
            clock.setCurrentTime(originalTime);
        }
    }

    private static ItemStack crackGeode(GameTestHelper h, FakePlayer farmer, Item input, Item expected) {
        var data = PlayerDataManager.getPlayerData(farmer);
        int startingCount = data.getStat("GeodesCracked");
        int attempts = 8192; // An individual omni-geode mineral may be absent in several hundred rolls.
        com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 25 * attempts);
        for (int n = 1; n <= attempts; n++) {
            farmer.getInventory().setItem(0, new ItemStack(input));
            com.stardew.craft.shop.GeodeLootService.handleGeodeCrack(farmer, 0);
            com.stardew.craft.shop.GeodeLootService.handleGeodeClaim(farmer);
            h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(farmer) == (attempts - n) * 25
                    && data.getStat("GeodesCracked") == startingCount + n, "Blacksmith did not crack the geode");
            var treasure = farmer.getInventory().removeItemNoUpdate(0);
            if (treasure.is(expected)) return treasure.copyWithCount(1);
        }
        throw new AssertionError(input + " did not yield " + expected + " in " + attempts + " counter rolls");
    }

    private static ItemStack buyBouquet(GameTestHelper h, FakePlayer farmer) {
        String itemId = "stardewcraft:bouquet";
        var shop = com.stardew.craft.shop.ShopRegistry.get("SeedShop");
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("SeedShop", shop, farmer);
        h.assertTrue(stock.stream().noneMatch(row -> itemId.equals(row.itemId())), "Bouquet available too early");
        com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(farmer.serverLevel())
                .getOrCreate(farmer.getUUID(), "abigail").addPoints(2000, 2000);
        return buyStock(h, farmer, "SeedShop", ModItems.BOUQUET.get(), 200);
    }

    private static ItemStack buyDwarfStock(GameTestHelper h, FakePlayer farmer, Item item, int price) {
        var dwarf = new com.stardew.craft.entity.npc.StardewNpcEntity(com.stardew.craft.entity.ModEntities.STARDEW_NPC.get(), h.getLevel());
        dwarf.setNpcId("dwarf");
        h.assertTrue(com.stardew.craft.shop.DwarfService.handleDwarfInteraction(farmer, dwarf) == net.minecraft.world.InteractionResult.PASS,
                "Dwarf opened shop without translation guide");
        PlayerDataManager.getPlayerData(farmer).addSpecialItem(com.stardew.craft.shop.DwarfService.SPECIAL_ITEM_ID);
        h.assertTrue(com.stardew.craft.shop.DwarfService.handleDwarfInteraction(farmer, dwarf) == net.minecraft.world.InteractionResult.SUCCESS,
                "Dwarf did not open shop for guide owner");
        return buyStock(h, farmer, "DwarfShop", item, price);
    }

    private static ItemStack buyKrobusEssence(GameTestHelper h, FakePlayer buyer, Item essence, int price) {
        String shop = "ShadowShop", id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(essence).toString();
        var visitor = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SewerCustomer"));
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        try {
            setDate(clock, date + 1);
            var row = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop,
                    com.stardew.craft.shop.ShopRegistry.get(shop), buyer).stream()
                    .filter(item -> item.itemId().equals(id)).findFirst().orElseThrow();
            h.assertTrue(row.stock() == 10, "Incorrect daily essence stock");
            var material = buyStock(h, buyer, shop, essence, price);
            h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(visitor, shop, id, 10) == 9,
                    "Krobus's visitors did not share essence stock");
            setDate(clock, date + 2);
            h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(visitor, shop, id, 10) == 10,
                    "Krobus did not replenish essence the following day");
            return material;
        } finally {
            setDate(clock, date);
        }
    }

    private static ItemStack buyMondayCoconut(GameTestHelper h, FakePlayer buyer) {
        String shopId = "OasisShop", id = "stardewcraft:coconut";
        var shop = com.stardew.craft.shop.ShopRegistry.get(shopId);
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay();
        try {
            setDate(clock, 2);
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shopId, shop, buyer)
                    .stream().noneMatch(row -> row.itemId().equals(id)), "Sandy sold coconuts on Tuesday");
            setDate(clock, 8);
            var row = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shopId, shop, buyer)
                    .stream().filter(r -> r.itemId().equals(id)).findFirst().orElseThrow();
            h.assertTrue(row.stock() == 10, "Sandy should have ten coconuts on Monday");
            var coconut = FishPondQualifiedItemService.createItemStack("(O)88", 1);
            var result = buyStock(h, buyer, shopId, coconut.getItem(), 200);
            var second = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "OasisCustomer"));
            h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(second, shopId, id, 10) == 9,
                    "The two shoppers did not share Monday's coconuts");
            setDate(clock, 15);
            h.assertTrue(com.stardew.craft.shop.ShopStockTracker.getRemaining(second, shopId, id, 10) == 10,
                    "Sandy did not restock on the following Monday");
            return result;
        } finally {
            setDate(clock, date);
        }
    }

    private static ItemStack eggShopBarter(GameTestHelper h, FakePlayer buyer, Item wanted, ItemStack payment) {
        var clock = StardewTimeManager.get();
        var position = buyer.position();
        int minute = clock.getCurrentTime();
        var data = PlayerDataManager.getPlayerData(buyer);
        String vault = com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT;
        boolean wasUnlocked = data.hasMailFlag(vault);
        var prior = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
        var storage = buyer.server.overworld().getDataStorage();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            storage.set("stardew_festival_world", new com.stardew.craft.festival.FestivalWorldData());
            var world = com.stardew.craft.festival.FestivalWorldData.get(valley.level);
            var definition = com.stardew.craft.festival.FestivalRegistry.get("DesertFestival").orElseThrow();
            int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), day = clock.getCurrentDay();
            data.addMailFlag(vault);
            clock.setCurrentTime(12 * 60);
            world.getOrCreateOverlayState(definition.mapOverlayId()).begin(definition.id(), year, season, day,
                    com.stardew.craft.festival.FestivalMapOverlayPhase.APPLIED);
            world.getOrCreateSession(definition, year, season, day).setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.festival.desert.DesertFestivalService.EGG_SHOP_INTERACTION_POS.south()));
            h.assertTrue(com.stardew.craft.festival.desert.DesertFestivalService.canBuyFromEggShop(buyer),
                    "Egg merchant was closed at its festival counter");
            return barter(h, buyer, "DesertFestival_EggShop", wanted, payment);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            storage.set("stardew_festival_world", prior);
            if (!wasUnlocked) data.removeMailFlag(vault);
            clock.setCurrentTime(minute);
            buyer.setPos(position);
        }
    }

    static ItemStack desertBarter(GameTestHelper h, FakePlayer buyer, Item wanted, ItemStack payment) {
        var before = buyer.position();
        var clock = StardewTimeManager.get();
        int day = clock.getAbsoluteDay();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.shop.CamelMerchantEvents.POS.south(2)));
            if (!com.stardew.craft.shop.CamelMerchantEvents.isMerchantHere()) {
                h.assertTrue(!com.stardew.craft.shop.CamelMerchantEvents.canTrade(buyer), "Absent desert merchant served a customer");
                setDate(clock, day - 14);
            }
            h.assertTrue(com.stardew.craft.shop.CamelMerchantEvents.canTrade(buyer), "Desert counter unavailable");
            com.stardew.craft.shop.CamelMerchantEvents.openDesertTradeShop(buyer);
            return barter(h, buyer, "DesertTrade", wanted, payment);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            buyer.setPos(before);
            setDate(clock, day);
        }
    }

    private static ItemStack barter(GameTestHelper h, FakePlayer buyer, String shop, Item wanted, ItemStack payment) {
        var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        String id = registry.getKey(wanted).toString(), currency = registry.getKey(payment.getItem()).toString();
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop,
                com.stardew.craft.shop.ShopRegistry.get(shop), buyer);
        var entry = stock.stream().filter(row -> id.equals(row.itemId()) && currency.equals(row.tradeItemId())
                && row.tradeItemCount() == payment.getCount()).findFirst().orElseThrow();
        Item cost = payment.getItem();
        h.assertTrue(buyer.getInventory().add(payment), "Could not carry the trader payment");
        var context = serverContext(buyer);
        com.stardew.craft.network.payload.ShopPurchasePayload.handle(
                new com.stardew.craft.network.payload.ShopPurchasePayload(shop, stock.indexOf(entry), id, 1), context);
        com.stardew.craft.network.payload.ShopPickupPayload.handle(
                new com.stardew.craft.network.payload.ShopPickupPayload(id, 1, 0), context);
        int slot = buyer.getInventory().findSlotMatchingItem(new ItemStack(wanted));
        h.assertTrue(slot >= 0 && buyer.getInventory().countItem(cost) == 0, shop + " exchange failed for " + id);
        return buyer.getInventory().removeItem(slot, 1);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void nightMarketConeHatCostsChangeEachNight(GameTestHelper h) throws ReflectiveOperationException {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        var storage = h.getLevel().getServer().overworld().getDataStorage();
        var prior = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var buyer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "NightMarketHat"));
            var boat = com.stardew.craft.festival.nightmarket.NightMarketShopService.MAGIC_BOAT_POS;
            valley.level.getChunkAt(boat);
            // The festival counter is outside the GameTest arena's ticking chunks.
            var seller = new com.stardew.craft.cutscene.runtime.EventActorEntity(
                    com.stardew.craft.entity.ModEntities.EVENT_ACTOR.get(), valley.level) {
                @Override public boolean isAlwaysTicking() { return true; }
            };
            seller.setUUID(UUID.nameUUIDFromBytes("stardewcraft:night_market_magic_boat/seller".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            seller.setNpcId("desert_festival_egg_merchant");
            seller.moveTo(92.475, 60.659375, 154.85, 0, 0);
            h.assertTrue(valley.level.addFreshEntity(seller) && valley.level.getEntity(seller.getUUID()) == seller, "Boat seller was not tracked");
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(boat.south()));
            var guest = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "NightMarketSeeds"));
            guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(boat.south()));
            var seedIds = List.of("parsnip_seeds", "melon_seeds", "pumpkin_seeds");
            var seedPrices = List.of(20, 80, 100);
            var definition = com.stardew.craft.festival.FestivalRegistry.get("NightMarket").orElseThrow();
            storage.set("stardew_festival_world", new com.stardew.craft.festival.FestivalWorldData());
            var world = com.stardew.craft.festival.FestivalWorldData.get(valley.level);
            var prices = List.of(5000, 2500, 10000);
            for (int night = 1; night <= 3; night++) {
                setDate(clock, 98 + night);
                clock.setCurrentTime(17 * 60);
                int day = clock.getCurrentDay();
                world.getOrCreateOverlayState(definition.mapOverlayId()).begin(definition.id(), 1, 3, day,
                        com.stardew.craft.festival.FestivalMapOverlayPhase.APPLIED);
                world.getOrCreateSession(definition, 1, 3, day).setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
                h.assertTrue(com.stardew.craft.festival.nightmarket.NightMarketShopService.canOpenBoatShop(buyer),
                        "Magic boat failed to open on night " + night);
                com.stardew.craft.festival.nightmarket.NightMarketShopService.openMagicBoat(buyer);
                var purchase = buyStock(h, buyer, "Festival_NightMarket_MagicBoat_Day" + night, ModItems.CONE_HAT.get(), prices.get(night - 1));
                String shop = "Festival_NightMarket_MagicBoat_Day" + night;
                if (night == 1) {
                    var frog = buyStock(h, guest, shop, ModItems.STONE_FROG.get(), 500);
                    verifyStoneFrogPlacement(h, guest, frog);
                    guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(boat.south()));
                }
                String seedId = "stardewcraft:" + seedIds.get(night - 1);
                var seed = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new ResourceLocation(seedId));
                int price = seedPrices.get(night - 1);
                buyStock(h, guest, shop, seed, price);
                var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(
                        shop, com.stardew.craft.shop.ShopRegistry.get(shop), guest);
                int row = stock.indexOf(stock.stream().filter(item -> seedId.equals(item.itemId())).findFirst().orElseThrow());
                var order = new com.stardew.craft.network.payload.ShopPurchasePayload(shop, row, seedId, 1);
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(guest, price);
                guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(boat.south(20)));
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(order, serverContext(guest));
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(guest) == price, "Remote boat order charged guest");
                guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(boat.south()));
                clock.setCurrentTime(16 * 60 + 59);
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(order, serverContext(guest));
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(guest) == price, "Closed magic boat charged guest");
                clock.setCurrentTime(17 * 60);
                var otherShop = "Festival_NightMarket_MagicBoat_Day" + (night % 3 + 1);
                var otherStock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(otherShop,
                        com.stardew.craft.shop.ShopRegistry.get(otherShop), guest);
                var otherHat = otherStock.stream().filter(item -> item.itemId().equals("stardewcraft:cone_hat")).findFirst().orElseThrow();
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(guest, otherHat.price());
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(new com.stardew.craft.network.payload.ShopPurchasePayload(
                        otherShop, otherStock.indexOf(otherHat), otherHat.itemId(), 1), serverContext(guest));
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(guest) == otherHat.price(), "Stale night charged guest");
                if (night == 1) h.assertTrue(EquipmentActionPayload.tryQuickEquip(buyer, purchase), "Could not wear cone hat");
            }
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(boat, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            h.assertTrue(cabinet.addFromInventory(PlayerDataManager.getPlayerData(buyer).getEquippedHatStack()), "Could not store cone hat");
            var registry = valley.level.registryAccess();
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(boat, cabinet.getBlockState());
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.CONE_HAT.get())), "Wardrobe lost cone hat");
            seller.discard();
        } finally {
            storage.set("stardew_festival_world", prior);
            setDate(clock, date);
            clock.setCurrentTime(minute);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void weedsAndBothFarmGolemsDropLivingHat(GameTestHelper h) {
        var level = h.getLevel();
        var farmer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WeedHat"));
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos.below(), ModBlocks.GRASS_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(pos, ModBlocks.WILD_WEEDS.get().defaultBlockState());
        level.random.setSeed(209177L); // First double falls below the one-in-100,000 weed threshold.
        h.assertTrue(com.stardew.craft.block.nature.WildWeedsBlock.cutWithScythe(level, pos, farmer), "Scythe missed weeds");
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1), e -> e.getItem().is(ModItems.LIVING_HAT.get()));
        h.assertTrue(drops.size() == 1, "No living hat from a winning weed roll");
        var stack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
        com.stardew.craft.port.PortJava.getFirst(drops).discard();
        h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, stack), "Could not wear harvested hat");
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        h.assertTrue(cabinet.addFromInventory(PlayerDataManager.getPlayerData(farmer).getEquippedHatStack()), "Could not store living hat");
        var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, cabinet.getBlockState());
        reopened.load(cabinet.saveWithFullMetadata());
        h.assertTrue(reopened.itemsView().stream().anyMatch(item -> item.is(ModItems.LIVING_HAT.get())), "Wardrobe lost living hat");
        for (var type : List.of(com.stardew.craft.entity.ModEntities.WILDERNESS_GOLEM, com.stardew.craft.entity.ModEntities.IRIDIUM_GOLEM)) {
            var golem = type.get().create(level);
            var random = net.minecraft.util.RandomSource.create(golem.isIridium() ? 23243L : 209177L);
            var rewards = com.stardew.craft.monster.MonsterExtraLoot.roll(golem, null, random);
            h.assertTrue(rewards.stream().anyMatch(item -> item.is(ModItems.LIVING_HAT.get())), "Empty hat on winning " + type.getId() + " drop");
        }
        h.succeed();
    }

    private static void verifyStoneFrogPlacement(GameTestHelper h, FakePlayer player, ItemStack frog) {
        var level = player.serverLevel();
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get();
        var farm = farms.createFarm(player.getUUID(), "NightMarketSeeds", "Market Garden", com.stardew.craft.farm.FarmType.STANDARD);
        var floor = farm.getFarmTotemPos().offset(8, -1, 8);
        level.getChunkAt(floor);
        var oldFloor = level.getBlockState(floor);
        var pos = floor.above();
        var oldBase = level.getBlockState(pos);
        var oldTop = level.getBlockState(pos.above());
        try {
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            var hit = new net.minecraft.world.phys.BlockHitResult(floor.getCenter().add(0, .5, 0),
                    net.minecraft.core.Direction.UP, floor, false);
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            var area = new net.minecraft.world.phys.AABB(pos).inflate(2);
            for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.relative(facing, 2)));
                player.setYRot(facing.getOpposite().toYRot());
                player.setItemInHand(hand, frog.copy());
                var context = new net.minecraft.world.item.context.UseOnContext(player, hand, hit);
                level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
                h.assertTrue(!player.getItemInHand(hand).useOn(context).consumesAction() && level.getBlockState(pos).isAir(),
                        "Stone frog replaced an obstruction facing " + facing);
                level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
                h.assertTrue(player.getItemInHand(hand).useOn(context).consumesAction(),
                        "Purchased stone frog failed to place on the buyer's farm facing " + facing);
                var base = level.getBlockState(pos);
                var top = level.getBlockState(pos.above());
                h.assertTrue(base.is(ModBlocks.STONE_FROG.get()) && top.is(ModBlocks.STONE_FROG.get())
                        && base.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING) == facing
                        && !top.getCollisionShape(level, pos.above()).isEmpty(), "Invalid frog body or facing " + facing);
                var target = facing.getAxis() == net.minecraft.core.Direction.Axis.X ? pos.above() : pos;
                level.destroyBlock(target, true, player);
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                        entity -> entity.getItem().is(ModItems.STONE_FROG.get()));
                h.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                        && drops.stream().mapToInt(entity -> entity.getItem().getCount()).sum() == 1,
                        "Breaking the frog at " + target + " left reserved space or dropped the wrong quantity");
                drops.forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            level.setBlockAndUpdate(pos.above(), oldTop);
            level.setBlockAndUpdate(pos, oldBase);
            level.setBlockAndUpdate(floor, oldFloor);
            farms.deleteFarm(player.getUUID());
        }
    }

    private static ItemStack buyStock(GameTestHelper h, FakePlayer farmer, String shopId, Item expected, int price) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(expected).toString();
        var shop = com.stardew.craft.shop.ShopRegistry.get(shopId);
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shopId, shop, farmer);
        var entry = stock.stream().filter(row -> id.equals(row.itemId()) && row.price() == price).findFirst()
                .orElseThrow(() -> new AssertionError(shopId + " does not offer " + id + " at " + price));
        int pickupSlot = farmer.getInventory().getFreeSlot();
        h.assertTrue(pickupSlot >= 0, "No room to collect " + id);
        var context = serverContext(farmer);
        var currency = com.stardew.craft.shop.ShopCostService.currencyForShop(shopId);
        if (currency.equals(com.stardew.craft.api.v1.economy.StardewCurrencies.MONEY))
            com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, price);
        com.stardew.craft.network.payload.ShopPurchasePayload.handle(
                new com.stardew.craft.network.payload.ShopPurchasePayload(shopId, stock.indexOf(entry), id, 1), context);
        com.stardew.craft.network.payload.ShopPickupPayload.handle(
                new com.stardew.craft.network.payload.ShopPickupPayload(id, 1, pickupSlot), context);
        var purchased = farmer.getInventory().removeItem(pickupSlot, 1);
        h.assertTrue(purchased.is(expected) && com.stardew.craft.api.v1.economy.StardewCurrencies.balance(currency, farmer).orElse(-1) == 0,
                "Failed to buy " + id + " at " + shopId);
        return purchased;
    }

    private static com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext serverContext(FakePlayer farmer) {
        var type = com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext.class;
        return (com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext) java.lang.reflect.Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
                    case "player" -> farmer;
                    case "enqueueWork" -> {
                        ((Runnable) args[0]).run();
                        yield java.util.concurrent.CompletableFuture.completedFuture(null);
                    }
                    default -> throw new AssertionError(method.getName());
                });
    }

    private static ItemStack cookFriendshipDish(GameTestHelper h, FakePlayer farmer, String npc, int hearts,
                                                 String mailId, String recipe, String output, String... ingredients) {
        var friendship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(farmer.serverLevel())
                .getOrCreate(farmer.getUUID(), npc);
        friendship.addPoints(hearts * 250, 2500);
        var data = PlayerDataManager.getPlayerData(farmer);
        var time = StardewTimeManager.get();
        int today = time.getAbsoluteDay();
        try {
            for (int day = 1; day <= 7 && !data.isRecipeUnlocked(recipe); day++) {
                com.stardew.craft.npc.runtime.NpcFriendshipRecipeMailService.onNewDay(farmer);
                setDate(time, today + day);
                data.deliverTomorrowMail(time.getAbsoluteDay());
                while (data.hasMailInMailbox()) com.stardew.craft.mail.MailService.openNextMail(farmer);
            }
            h.assertTrue(data.hasMailFlag(mailId) && data.isRecipeUnlocked(recipe),
                    "Reading the friendship letters did not teach " + recipe);
        } finally {
            setDate(time, today);
        }
        return cook(h, farmer, recipe, output, ingredients);
    }

    private static ItemStack cookTvDish(GameTestHelper h, FakePlayer farmer, String recipe, String output, String... ingredients) {
        var weeks = com.stardew.craft.block.tv.TVChannelData.allCookingRecipeIds();
        int week = weeks.indexOf(recipe) + 1;
        h.assertTrue(week > 0, "Recipe missing from the TV schedule " + recipe);
        var time = StardewTimeManager.get();
        int today = time.getAbsoluteDay();
        try {
            setDate(time, week * 7);
            com.stardew.craft.network.payload.TVRecipeUnlockPayload.handle(
                    new com.stardew.craft.network.payload.TVRecipeUnlockPayload(recipe), serverContext(farmer));
            h.assertTrue(PlayerDataManager.getPlayerData(farmer).isRecipeUnlocked(recipe), "TV did not teach " + recipe);
        } finally {
            setDate(time, today);
        }
        return cook(h, farmer, recipe, output, ingredients);
    }

    private static void setDate(StardewTimeManager time, int absoluteDay) {
        int offset = absoluteDay - 1;
        time.setCurrentYear(offset / 112 + 1);
        time.setCurrentSeason(offset % 112 / 28);
        time.setCurrentDay(offset % 28 + 1);
    }

    private static ItemStack cook(GameTestHelper h, FakePlayer farmer, String recipe, String output, String... ingredients) {
        for (String ingredient : ingredients) {
            var source = VanillaObjectCatalog.entryByKey(ingredient.substring(3));
            var stack = VanillaObjectCatalog.stackFor(source);
            h.assertTrue(!stack.isEmpty(), "Missing cooking ingredient " + ingredient);
            farmer.getInventory().add(stack);
        }
        var id = new ResourceLocation("stardewcraft", recipe);
        farmer.containerMenu = new com.stardew.craft.menu.CookingPotMenu(2, farmer.getInventory());
        var context = serverContext(farmer);
        com.stardew.craft.network.payload.CookingPotCookSubmitPayload.handle(
                new com.stardew.craft.network.payload.CookingPotCookSubmitPayload(id.toString(), 1), context);
        var dish = farmer.containerMenu.getCarried();
        var source = VanillaObjectCatalog.resolve(dish);
        h.assertTrue(source != null && output.equals("(O)" + source.key()),
                "Expected " + output + " from " + recipe + ", received " + dish);
        farmer.containerMenu.setCarried(ItemStack.EMPTY);
        farmer.containerMenu = farmer.inventoryMenu;
        return dish;
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void dwarvenArtifactsAndSturgeonCaviarSewHats(GameTestHelper h) {
        var hats = new java.util.ArrayList<FixedOutfit>();
        for (var artifact : List.of(ModItems.DWARVISH_HELM.get(), ModItems.DWARF_GADGET.get())) {
            hats.add(new FixedOutfit("(H)46", ModItems.WEARABLE_DWARF_HELM.get(),
                    p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), artifact)));
        }
        hats.add(new FixedOutfit("(H)47", ModItems.FASHION_HAT.get(), p -> preserveIngredient(h, p,
                collectPondOutput(h, p, ModItems.STURGEON.get(), ModItems.ROE.get()), ModItems.STURGEON.get(), ModItems.CAVIAR.get())));
        verifyFixedOutfits(h, hats);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void purchasedAndCraftedFestivalLanternsSewPumpkinMasks(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        for (boolean craft : List.of(false, true)) cases.add(new FixedOutfit("(H)48", ModItems.PUMPKIN_MASK.get(), buyer -> {
            var clock = StardewTimeManager.get();
            int date = clock.getAbsoluteDay();
            var storage = buyer.server.overworld().getDataStorage();
            var prior = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
            try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
                setDate(clock, 83); // Fall 27
                storage.set("stardew_festival_world", new com.stardew.craft.festival.FestivalWorldData());
                var definition = com.stardew.craft.festival.FestivalRegistry.get("fall27").orElseThrow();
                var visit = com.stardew.craft.festival.FestivalWorldData.get(valley.level).getOrCreateSession(definition, 1, 2, 27);
                visit.setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
                visit.addParticipant(buyer.getUUID());
                buyer.setPos(-2.5, 64, -9.5);
                h.assertTrue(com.stardew.craft.festival.ActiveFestivalShop.SPIRITS.open(buyer), "Spirit's Eve counter did not open");
                String shop = "Festival_SpiritsEve_Pierre";
                var lantern = ModItems.SPIRIT_EVE_JACK_O_LANTERN.get();
                if (!craft) return buyStock(h, buyer, shop, lantern, 750);
                var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer(shop,
                        com.stardew.craft.shop.ShopRegistry.get(shop), buyer);
                var recipe = stock.stream().filter(entry -> "recipe:stardewcraft:spirit_eve_jack_o_lantern".equals(entry.itemId())
                        && entry.price() == 2000).findFirst().orElseThrow();
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(buyer, 2000);
                com.stardew.craft.network.payload.ShopPurchasePayload.handle(new com.stardew.craft.network.payload.ShopPurchasePayload(
                        shop, stock.indexOf(recipe), recipe.itemId(), 1), serverContext(buyer));
                h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(buyer) == 0, "Lantern recipe was not purchased");
                return craftKnownRecipe(h, buyer, lantern);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            } finally {
                storage.set("stardew_festival_world", prior);
                setDate(clock, date);
            }
        }));
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 70)
    public static void fourSeedsAndThreeTapperProductsSewKnitHats(GameTestHelper h) {
        var cases = new java.util.ArrayList<FixedOutfit>();
        for (var tree : List.of(com.stardew.craft.tree.WildTrees.OAK, com.stardew.craft.tree.WildTrees.MAPLE,
                com.stardew.craft.tree.WildTrees.PINE, com.stardew.craft.tree.WildTrees.MAHOGANY)) {
            cases.add(new FixedOutfit("(H)53", ModItems.BEANIE.get(), p -> harvestHatMaterial(h, p, tree, true)));
            if (tree != com.stardew.craft.tree.WildTrees.MAHOGANY) {
                cases.add(new FixedOutfit("(H)54", ModItems.FLOPPY_BEANIE.get(), p -> harvestHatMaterial(h, p, tree, false)));
            }
        }
        verifyFixedOutfits(h, cases);
    }

    private static ItemStack harvestHatMaterial(GameTestHelper h, FakePlayer farmer, com.stardew.craft.tree.WildTrees.Def tree, boolean seed) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 20, 3));
        var wood = root.above();
        var tapperPos = wood.east();
        var registry = com.stardew.craft.tree.prefab.PrefabTreeRegistry.get(level);
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        try {
            setDate(clock, 5);
            clock.setCurrentTime(StardewTimeManager.MORNING_START);
            level.setBlock(root, tree.modernRoot().get().defaultBlockState(), 2 | 16);
            level.setBlock(wood, tree.modernLog().get().defaultBlockState(), 2 | 16);
            registry.register(root, tree.id(), 1, java.util.Set.of(root, wood));
            h.assertTrue(com.stardew.craft.tree.WildTrees.markGeneratedModernTree(level, root, tree), "Missing live " + tree.id());
            if (seed) {
                com.stardew.craft.player.PlayerStardewDataAPI.addExperience(farmer, com.stardew.craft.player.SkillType.FORAGING, 500);
                com.stardew.craft.player.PlayerStardewDataAPI.applyPendingSkillLevelUps(farmer);
                var face = net.minecraft.core.Direction.EAST;
                var hit = new net.minecraft.world.phys.BlockHitResult(root.getCenter(), face, root, false);
                var event = new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(farmer,
                        net.minecraft.world.InteractionHand.MAIN_HAND, root, hit);
                level.random.setSeed(209177L);
                com.stardew.craft.event.WildTreeShakeEvents.onRightClickBlock(event);
                Item expected = com.stardew.craft.manager.WildTreeSeedManager.getSeedItem(tree);
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(root).inflate(1), e -> e.getItem().is(expected));
                h.assertTrue(event.isCanceled() && drops.size() == 1, "Shaking " + tree.id() + " failed to release seed");
                var result = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
                com.stardew.craft.port.PortJava.getFirst(drops).discard();
                return result;
            }
            var state = ModBlocks.TAPPER.get().defaultBlockState().setValue(
                    com.stardew.craft.block.utility.TapperBlock.FACING, net.minecraft.core.Direction.WEST);
            level.setBlock(tapperPos, state, 2 | 16);
            var tapper = (com.stardew.craft.blockentity.TapperBlockEntity) level.getBlockEntity(tapperPos);
            tapper.ensureCycleStarted(state);
            long deadline = tapper.stardewReadyAtAbsoluteMinute();
            h.assertTrue(tapper.hasProduct() && deadline > com.stardew.craft.blockentity.TimedProductionBlockEntity.getCurrentAbsMinute(),
                    "No tapper cycle for " + tree.id());
            int dayLength = com.stardew.craft.blockentity.TimedProductionBlockEntity.EFFECTIVE_MINUTES_PER_DAY;
            setDate(clock, (int) (deadline / dayLength) + 1);
            clock.setCurrentTime(StardewTimeManager.MORNING_START + (int) (deadline % dayLength));
            com.stardew.craft.blockentity.TapperBlockEntity.serverTick(level, tapperPos, state, tapper);
            return tapper.harvestOne();
        } finally {
            level.removeBlock(tapperPos, false);
            var registered = registry.getByRoot(root);
            if (registered != null) registry.unregister(registered);
            com.stardew.craft.manager.WildTreeSeedManager.get(level).untrackTree(level, root);
            level.removeBlock(wood, false);
            level.removeBlock(root, false);
            setDate(clock, date);
            clock.setCurrentTime(minute);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 70)
    public static void regionalRodCatchesSewFishingHatAndBlobfishMask(GameTestHelper h) {
        var catches = java.util.Map.of("158", "mines_20", "161", "mines_60", "165", "calico_desert",
                "795", "witch_swamp", "796", "mutant_bug_lair", "798", "Submarine", "799", "Submarine", "800", "Submarine");
        var cases = new java.util.ArrayList<FixedOutfit>();
        for (var species : catches.entrySet()) {
            var fish = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey(species.getKey())).getItem();
            boolean blob = species.getKey().equals("800");
            cases.add(new FixedOutfit(blob ? "(H)56" : "(H)55", blob ? ModItems.BLOBFISH_MASK.get() : ModItems.FISHING_HAT.get(),
                    p -> fishFromRod(h, p, species.getValue(), fish)));
        }
        verifyFixedOutfits(h, cases);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void saucesAndStuffingMakeFlatToppedHat(GameTestHelper h) {
        var hat = ModItems.FLAT_TOPPED_HAT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(H)63", hat, p -> cookFriendshipDish(h, p, "gus", 7,
                        "friendshipRecipeGusCranberrySauce", "cranberry_sauce", "(O)238", "(O)282", "(O)245")),
                new FixedOutfit("(H)63", hat, p -> cookFriendshipDish(h, p, "pam", 7,
                        "friendshipRecipePamStuffing", "stuffing", "(O)239", "(O)216", "(O)282", "(O)408")),
                new FixedOutfit("(H)63", hat, p -> buyDailyDish(h, p, "238")),
                new FixedOutfit("(H)63", hat, p -> buyDailyDish(h, p, "239"))));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void lastOriginalAchievementUnlocksElegantTurban(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "TurbanBuyer"));
            var data = PlayerDataManager.getPlayerData(farmer);
            for (int id : List.of(0, 1, 2, 3, 4, 5, 6, 7, 9, 11, 12, 13, 15, 16, 17, 18, 19, 20, 21,
                    22, 24, 25, 26, 27, 28, 29, 30, 31, 32, 34, 36, 37, 38, 39, 40, 41, 42, 44)) {
                data.setStat("achievement_" + id, 1);
            }
            data.setStat("hatShopUnlocked", 1);
            for (var book : com.stardew.craft.book.BookDefinition.all()) {
                if (book.wellReadPower() && !book.registryName().equals("book_roe")) data.setStat(book.statKey(), 1);
            }
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            com.stardew.craft.shop.HatMouseShop.interact(farmer, counter);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer)
                    .stream().noneMatch(row -> row.itemId().equals("stardewcraft:elegant_turban")), "Turban unlocked early");
            ModItems.BOOK_ROE.toStack().finishUsingItem(valley.level, farmer);
            com.stardew.craft.shop.HatMouseShop.interact(farmer, counter);
            var bought = buyStock(h, farmer, "HatMouse", ModItems.ELEGANT_TURBAN.get(), 50000);
            h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, bought), "Could not wear turban");
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            h.assertTrue(cabinet.addFromInventory(data.getEquippedHatStack()), "Could not store turban");
            data.setEquippedHatStack(ItemStack.EMPTY);
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            var registry = valley.level.registryAccess();
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.removeAt(0).is(ModItems.ELEGANT_TURBAN.get()), "Lost turban on reload");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 450)
    public static void rareSeedAndDesertRelicMakeTurbanAndMask(GameTestHelper h) {
        var ground = new BlockPos(-256, 60, -208);
        var level = h.getLevel();
        var chunk = new net.minecraft.world.level.ChunkPos(ground);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isNaturalSpawningAllowed(ground), "Desert chunk loading"))
                .thenExecute(() -> {
                    try {
                        verifyFixedOutfits(h, List.of(
                                new FixedOutfit("(H)65", ModItems.WHITE_TURBAN.get(), p -> growPurchasedSeed(h, p,
                                        () -> buySpringRareSeed(h, p), ModBlocks.SWEET_GEM_BERRY_CROP.get(), ModItems.SWEET_GEM_BERRY.get(), 2)),
                                new FixedOutfit("(H)67", ModItems.GOLDEN_MASK_HAT.get(), p -> digDesertMask(h, p, ground)),
                                new FixedOutfit("(H)67", ModItems.GOLDEN_MASK_HAT.get(), p ->
                                        crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.GOLDEN_MASK.get()))));
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                    }
                });
    }

    private static ItemStack buySpringRareSeed(GameTestHelper h, FakePlayer farmer) {
        return buyFridayCartItem(h, farmer, ModItems.RARE_SEED.get(), 1000);
    }

    private static ItemStack buyFridayCartItem(GameTestHelper h, FakePlayer farmer, Item item, int price) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            setDate(clock, 5);
            var shop = com.stardew.craft.shop.ShopRegistry.get("Traveler");
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
            if (item == ModItems.RED_FEZ.get()) {
                for (int week = 0; week < 160; week++) {
                    setDate(clock, 5 + 7 * week);
                    if (com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("Traveler", shop, farmer)
                            .stream().anyMatch(row -> row.itemId().equals(id) && row.stock() == 1)) break;
                }
            }
            clock.setCurrentTime(9 * 60);
            var cart = com.stardew.craft.entity.ModEntities.TRAVELING_CART.get().create(valley.level);
            cart.setPos(-134.5, 64, 21.5);
            cart.addTag("stardewcraft_traveling_cart");
            farmer.setPos(cart.position().add(1, 0, 0));
            var click = new net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract(
                    farmer, net.minecraft.world.InteractionHand.MAIN_HAND, cart);
            com.stardew.craft.shop.TravelingCartEvents.onEntityInteract(click);
            h.assertTrue(click.isCanceled() && click.getCancellationResult() == net.minecraft.world.InteractionResult.SUCCESS,
                    "Friday merchant did not handle interaction");
            return buyStock(h, farmer, "Traveler", item, price);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            setDate(clock, date);
            clock.setCurrentTime(minute);
        }
    }

    private static ItemStack digDesertMask(GameTestHelper h, FakePlayer farmer, BlockPos corner) {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var hoe = ModItems.HOE.toStack();
            var level = valley.level;
            for (var ground : BlockPos.betweenClosed(corner, corner.offset(15,0,15))) {
                if (!"Desert".equals(com.stardew.craft.manager.ArtifactDropService.resolveLocation(level, ground))) continue;
                if (com.stardew.craft.manager.ArtifactDropService.rollDrops(level, ground, farmer, hoe)
                        .stream().noneMatch(stack -> stack.is(ModItems.GOLDEN_MASK.get()))) continue;
                var marker = ground.above();
                if (!level.isEmptyBlock(marker) || level.getBlockEntity(ground) != null) continue;
                var oldGround = level.getBlockState(ground);
                try {
                    level.setBlockAndUpdate(ground, Blocks.SAND.defaultBlockState());
                    level.setBlockAndUpdate(marker, ModBlocks.ARTIFACT_SPOT.get().defaultBlockState());
                    farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(marker.east()));
                    h.assertTrue(com.stardew.craft.manager.ArtifactSpotDigService.dig(level, marker, farmer, hoe),
                            "Could not hoe desert artifact spot");
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(marker).inflate(1), entity -> entity.getItem().is(ModItems.GOLDEN_MASK.get()));
                    h.assertTrue(!drops.isEmpty(), "No golden mask drop");
                    var artifact = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copyWithCount(1);
                    drops.forEach(net.minecraft.world.entity.Entity::discard);
                    return artifact;
                } finally {
                    if (level.getBlockState(marker).is(ModBlocks.ARTIFACT_SPOT.get())) level.removeBlock(marker, false);
                    level.setBlockAndUpdate(ground, oldGround);
                }
            }
            throw new AssertionError("No golden mask in desert artifact spots");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 80)
    public static void pearlsAndGoldenPumpkinsSewVeilAndWitchHat(GameTestHelper h) {
        var veil = ModItems.BRIDAL_VEIL.get();
        var witch = ModItems.WITCH_HAT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(H)69", veil, p -> collectPondOutput(h, p, ModItems.BLOBFISH.get(), ModItems.PEARL.get())),
                new FixedOutfit("(H)69", veil, p -> festivalHatMaterial(h, p, "NightMarket", 99, () -> mermaidPearl(h, p))),
                new FixedOutfit("(H)69", veil, p -> festivalHatMaterial(h, p, "SquidFest", 96, () -> squidFestPearl(h, p))),
                new FixedOutfit("(H)69", veil, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.PEARL.get())),
                new FixedOutfit("(H)70", witch, p -> festivalHatMaterial(h, p, "fall27", 83, () -> mazePumpkin(h, p))),
                new FixedOutfit("(H)70", witch, p -> crackGeode(h, p, ModItems.ARTIFACT_TROVE.get(), ModItems.GOLDEN_PUMPKIN.get()))));
    }

    private static ItemStack festivalHatMaterial(GameTestHelper h, FakePlayer farmer, String festival, int date,
                                                  java.util.function.Supplier<ItemStack> takeReward) {
        var clock = StardewTimeManager.get();
        int oldDate = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        var prior = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
        var storage = farmer.server.overworld().getDataStorage();
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            setDate(clock, date);
            clock.setCurrentTime(festival.equals("SquidFest") ? 10 * 60 : festival.equals("fall27") ? 22 * 60 : 19 * 60);
            var world = new com.stardew.craft.festival.FestivalWorldData();
            storage.set("stardew_festival_world", world);
            var definition = com.stardew.craft.festival.FestivalRegistry.get(festival).orElseThrow();
            int season = clock.getCurrentSeason(), day = clock.getCurrentDay();
            if (!definition.mapOverlayId().isBlank()) {
                world.getOrCreateOverlayState(definition.mapOverlayId()).begin(festival, 1, season, day,
                        com.stardew.craft.festival.FestivalMapOverlayPhase.APPLIED);
            }
            var visit = world.getOrCreateSession(definition, 1, season, day);
            visit.setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
            visit.addParticipant(farmer.getUUID());
            return takeReward.get();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            storage.set("stardew_festival_world", prior);
            setDate(clock, oldDate);
            clock.setCurrentTime(minute);
        }
    }

    private static ItemStack squidFestPearl(GameTestHelper h, FakePlayer farmer) {
        var pos = new BlockPos(30, 60, 100);
        var level = farmer.serverLevel();
        var old = level.getBlockState(pos);
        try {
            level.setBlockAndUpdate(pos, ModBlocks.BIRCH_TABLE.get().defaultBlockState());
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.south()));
            for (int i = 0; i < 5; i++) com.stardew.craft.festival.squid.SquidFestService.onFishCaught(farmer, ModItems.SQUID.toStack(), 1);
            com.stardew.craft.festival.squid.SquidFestService.openBoothQuestion(farmer);
            com.stardew.craft.festival.squid.SquidFestService.handleQuestionResponse(farmer, "SquidFestBooth_Rewards");
            h.assertTrue(farmer.containerMenu instanceof com.stardew.craft.festival.squid.SquidFestRewards,
                    "Squid Fest did not open the prize parcel");
            var rewards = farmer.containerMenu;
            for (var prize : rewards.slots) {
                if (prize.hasItem() && prize.getItem().is(ModItems.PEARL.get())) {
                    rewards.quickMoveStack(farmer, prize.index);
                    break;
                }
            }
            int slot = farmer.getInventory().findSlotMatchingItem(ModItems.PEARL.toStack());
            h.assertTrue(slot >= 0, "Winter 12 five-squid tier did not grant a pearl");
            return farmer.getInventory().removeItem(slot, 1);
        } finally {
            level.setBlockAndUpdate(pos, old);
        }
    }

    private static ItemStack mermaidPearl(GameTestHelper h, FakePlayer farmer) {
        return com.stardew.craft.festival.nightmarket.NightMarketMermaidGameTests.collectForTailoring(h, farmer);
    }

    private static ItemStack mazePumpkin(GameTestHelper h, FakePlayer farmer) {
        var level = farmer.serverLevel();
        var pos = new BlockPos(67,66,-58);
        var old = level.getBlockState(pos);
        try {
            level.setBlockAndUpdate(pos, ModBlocks.WOODEN_CHEST.get().defaultBlockState());
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.south()));
            h.assertTrue(com.stardew.craft.festival.SpiritEveFestivalService.tryOpenGoldenPumpkinChest(farmer,pos), "Maze chest did not open");
            com.stardew.craft.festival.SpiritEveFestivalService.tryOpenGoldenPumpkinChest(farmer,pos);
            h.assertTrue(farmer.getInventory().countItem(ModItems.GOLDEN_PUMPKIN.get()) == 1, "Wrong odd-year maze reward");
            return farmer.getInventory().removeItem(farmer.getInventory().findSlotMatchingItem(ModItems.GOLDEN_PUMPKIN.toStack()),1);
        } finally {
            level.setBlockAndUpdate(pos,old);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 65)
    public static void pepperRexEggSewsDinosaurHood(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(new FixedOutfit("(H)43", ModItems.DINOSAUR_HAT.get(), farmer -> {
            var rex = com.stardew.craft.entity.ModEntities.PEPPER_REX.get().create(h.getLevel());
            var rewards = com.stardew.craft.monster.MonsterExtraLoot.roll(rex, farmer, RandomSource.create(209177L));
            return rewards.stream().filter(stack -> stack.is(ModItems.DINOSAUR_EGG.get())).findFirst().orElseThrow();
        })));
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 80)
    public static void fellingMatureMushroomDropsOneCap(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(4, 18, 4));
        var farmer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MushroomHat"));
        farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.west()));
        farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.AXE.toStack());
        var def = com.stardew.craft.tree.WildTrees.MUSHROOM;
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, false), "No packaged mushroom tree");
        var registry = com.stardew.craft.tree.prefab.PrefabTreeRegistry.get(level);
        var event = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, root, level.getBlockState(root), farmer);
        level.random.setSeed(209177L);
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeChopHandler.onBlockBreak(farmer, level, root, event)
                && registry.getByRoot(root).felled(), "Axe failed to fell mushroom tree");
        var stump = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, root, level.getBlockState(root), farmer);
        level.random.setSeed(209177L);
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeChopHandler.onBlockBreak(farmer, level, root, stump)
                && registry.getByRoot(root) == null, "Axe failed to clear mushroom stump");
        h.runAfterDelay(25, () -> {
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(root).inflate(18), item -> item.getItem().is(ModItems.MUSHROOM_CAP.get()));
            h.assertTrue(drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 1, "Expected one cap from tree and none from stump");
            var cap = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
            h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, cap), "Mushroom cap failed to equip");
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(root, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            h.assertTrue(cabinet.addFromInventory(PlayerDataManager.getPlayerData(farmer).getEquippedHatStack()), "Mushroom cap failed to store");
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(root, cabinet.getBlockState());
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.itemsView().stream().anyMatch(item -> item.is(ModItems.MUSHROOM_CAP.get())), "Wardrobe lost mushroom cap");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void startingClothesRespectChoicesAndExistingEquipment(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "StartingClothes"));
        var data = PlayerDataManager.getPlayerData(farmer);
        h.assertTrue(StartingClothing.choices(StardewCosmeticSlot.PANTS).size() == 4, "Wrong original starter pants");
        StartingClothing.equipOnce(data, "(S)1999", "(P)3");
        h.assertTrue(data.getEquippedShirtStack().is(ModItems.CLASSIC_OVERALLS.get())
                && data.getEquippedPantsStack().is(ModItems.SKIRT.get()), "Server accepted an ineligible choice or lost the chosen skirt");
        data.setEquippedShirtStack(ItemStack.EMPTY);
        var reg = h.getLevel().registryAccess();
        var saved = com.stardew.craft.player.PlayerStardewData.fromNBT(data.toNBT(reg), farmer.getUUID(), reg);
        StartingClothing.equipOnce(saved, "(S)1000", "(P)0");
        h.assertTrue(saved.getEquippedShirtStack().isEmpty() && saved.getEquippedPantsStack().is(ModItems.SKIRT.get()),
                "Re-entering creation minted new clothes");
        var other = PlayerDataManager.getPlayerData(UUID.randomUUID());
        other.setEquippedPantsStack(new ItemStack(ModItems.PRISMATIC_GENIE_PANTS.get()));
        StartingClothing.equipOnce(other, "(S)1002", "(P)0");
        h.assertTrue(other.getEquippedShirtStack().is(ModItems.MINT_BLOUSE.get()), "Chosen blouse was lost");
        h.assertTrue(other.getEquippedPantsStack().is(ModItems.PRISMATIC_GENIE_PANTS.get()), "Existing pants overwritten");
        var starters = StartingClothing.choices(StardewCosmeticSlot.SHIRT);
        h.assertTrue(starters.containsAll(List.of(ModItems.SHIRT_1022.get(), ModItems.SHIRT_1023.get(), ModItems.HEART_SHIRT.get())),
                "Creation-only shirts missing from the selection");
        var cabinetState = ModBlocks.OAK_WARDROBE.get().defaultBlockState();
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, cabinetState);
        for (var shirt : starters) {
            var playerId = UUID.randomUUID();
            var choice = new com.stardew.craft.player.PlayerStardewData(playerId);
            StartingClothing.equipOnce(choice, shirt.qualifiedId(), "(P)1");
            var restored = com.stardew.craft.player.PlayerStardewData.fromNBT(choice.toNBT(reg), playerId, reg);
            h.assertTrue(restored.getEquippedShirtStack().is(shirt) && cabinet.addFromInventory(restored.getEquippedShirtStack()),
                    "Could not equip, save or store starter " + shirt.qualifiedId());
        }
        var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, cabinetState);
        reopened.load(cabinet.saveWithFullMetadata());
        for (var shirt : starters) {
            h.assertTrue(reopened.removeAt(0).is(shirt), "Lost stored starter " + shirt.qualifiedId());
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void emilyGemDeliveriesEarnOneMachineTheNextMorning(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "GemTailor"));
        var data = PlayerDataManager.getPlayerData(farmer);
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        var world = com.stardew.craft.specialorder.SpecialOrderWorldData.get(h.getLevel());
        var definition = com.stardew.craft.specialorder.SpecialOrderDefinitions.get("Emily");
        var order = com.stardew.craft.specialorder.SpecialOrderInstance.create(definition, today, today + 6);
        boolean alreadyCompleted = world.completedOrderIds().contains("Emily");
        boolean alreadyAccepted = world.normalOrderAcceptedThisRefresh();
        data.addMailFlag(com.stardew.craft.specialorder.SpecialOrderManager.BOARD_UNLOCK_FLAG);
        world.setNormalOrderAcceptedThisRefresh(false);
        world.completedOrderIds().remove("Emily");
        world.available().add(order);
        try {
            com.stardew.craft.specialorder.SpecialOrderManager.accept(farmer, "Emily");
            h.assertTrue(order.accepted(), "Posted order could not be accepted at the board");
            for (var gem : List.of(ModItems.RUBY, ModItems.TOPAZ, ModItems.EMERALD, ModItems.JADE, ModItems.AMETHYST)) {
                var stack = gem.toStack(2);
                h.assertTrue(!data.getMailForTomorrow().contains("emilyStones"), "Early reward letter");
                var receipt = com.stardew.craft.specialorder.SpecialOrderManager.recordNpcDelivery(farmer, "Emily", stack);
                h.assertTrue(receipt.delivered() && stack.getCount() == 1, "Gem was not accepted exactly once");
            }
            h.assertTrue(order.complete() && data.getMailForTomorrow().contains("emilyStones"), "No reward after fifth gem");
            com.stardew.craft.mail.MailService.flushOnLogin(farmer);
            h.assertTrue(!data.getMailbox().contains("emilyStones"), "Same-day login delivered tomorrow's reward");
            setDate(clock, today + 1);
            com.stardew.craft.mail.MailService.flushOnLogin(farmer);
            h.assertTrue(data.getMailbox().contains("emilyStones"), "No letter next morning");
            while (data.hasMailInMailbox()) com.stardew.craft.mail.MailService.openNextMail(farmer);
            com.stardew.craft.mail.MailService.flushOnLogin(farmer);
            h.assertTrue(data.hasMailFlag("emilyStones") && !data.getMailbox().contains("emilyStones")
                    && farmer.getInventory().countItem(ModItems.SEWING_MACHINE.get()) == 1, "Wrong machine reward");
        } finally {
            setDate(clock, today);
            world.available().remove(order);
            world.active().remove(order);
            if (!alreadyCompleted) world.completedOrderIds().remove("Emily");
            else world.completedOrderIds().add("Emily");
            world.setNormalOrderAcceptedThisRefresh(alreadyAccepted);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void rewardFitsAndPacksInEveryDirection(GameTestHelper h) {
        var level = h.getLevel();
        var block = ModBlocks.SEWING_MACHINE.get();
        var mail = MailRegistry.get("emilyStones");
        h.assertTrue(mail != null && mail.getAttachedItems().equals(List.of(
                new MailEntry.AttachedItem("stardewcraft:sewing_machine", 1))), "Missing reward attachment");
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (var direction : Direction.Plane.HORIZONTAL) {
            var item = new ItemStack(ModItems.SEWING_MACHINE.get());
            var context = new DirectionalPlaceContext(level, pos, direction, item, Direction.UP);
            level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
            h.assertTrue(block.getStateForPlacement(context) == null, "Machine accepted an occupied upper cell");
            level.removeBlock(pos.above(), false);
            var placed = block.getStateForPlacement(context);
            h.assertTrue(placed != null && placed.getValue(MapDecorStaticBlock.FACING) == direction.getOpposite(),
                    "Wrong placement facing " + direction);
            level.setBlockAndUpdate(pos, placed);
            block.setPlacedBy(level, pos, placed, null, item);
            h.assertTrue(level.getBlockState(pos.above()).is(block), "Missing machine head");
            var farmer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Tailor"));
            block.playerWillDestroy(level, pos.above(), level.getBlockState(pos.above()), farmer);
            h.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()), "Machine left an orphan");
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(2));
            int count = drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(s -> s.is(item.getItem())).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(count == 1, "Packed " + count + " machines");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 90)
    public static void twoFarmersOwnMaterialsAndDiscoveries(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pos, ModBlocks.SEWING_MACHINE.get().defaultBlockState());
        var first = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Needle"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Spool"));
        first.setPos(pos.getCenter());
        other.setPos(pos.getCenter());
        var sewing = new TailoringMenu(1, first.getInventory(), pos);
        var cancelled = new TailoringMenu(2, other.getInventory(), pos);
        for (int i = 0; i < 36; i++) {
            var slot = sewing.getSlot(2 + i);
            int inventoryIndex = i < 27 ? i + 9 : i - 27;
            h.assertTrue(slot.container == first.getInventory() && slot.getContainerSlot() == inventoryIndex
                    && slot.x == TailoringMenu.LAYOUT.playerSlotX(i) && slot.y == TailoringMenu.LAYOUT.playerSlotY(i),
                    "Tailoring backpack diverged from the shared player layout at slot " + i);
        }
        sewing.getSlot(0).set(new ItemStack(ModItems.CLOTH.get(), 2));
        sewing.getSlot(1).set(new ItemStack(ModItems.CINDER_SHARD.get(), 2));
        cancelled.getSlot(0).set(new ItemStack(ModItems.SNEAKERS.get()));
        cancelled.getSlot(1).set(new ItemStack(ModItems.SPACE_BOOTS.get()));
        var boots = (StardewBootsItem) ModItems.SNEAKERS.get();
        var tailored = cancelled.preview();
        h.assertTrue(tailored.is(boots) && boots.getEquipmentStats(tailored).getDefense() == 4
                && boots.getEquipmentStats(tailored).getImmunity() == 4, "Lost donor stats or recipient appearance");
        for (int i = 0; i < 36; i++) first.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        h.assertTrue(!sewing.clickMenuButton(first, 0), "Full inventory accepted craft");
        first.getInventory().setItem(0, ItemStack.EMPTY);
        h.assertTrue(!sewing.knownResult() && sewing.clickMenuButton(first, 0), "First hat did not start");
        h.assertTrue(!sewing.clickMenuButton(first, 0), "Craft started twice");
        h.assertTrue(cancelled.clickMenuButton(other, 0), "Second player could not sew");
        cancelled.removed(other);
        h.assertTrue(other.getInventory().countItem(ModItems.SNEAKERS.get()) == 1
                && other.getInventory().countItem(ModItems.SPACE_BOOTS.get()) == 1, "Cancellation lost boots");
        h.runAfterDelay(31, () -> {
            sewing.broadcastChanges();
            h.assertTrue(sewing.getCarried().is(ModItems.SUNGLASSES.get()) && sewing.knownResult(),
                    "Hat delivery or personal preview failed");
            h.assertTrue(sewing.getSlot(0).getItem().getCount() == 1 && sewing.getSlot(1).getItem().getCount() == 1,
                    "Wrong ingredient consumption");
            h.assertTrue(!PlayerDataManager.getPlayerData(other).hasMailFlag("tailored_(H)88"), "Shared discovery");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void copperPanSwapsWithDesertTurbanAndKeepsEnchantments(GameTestHelper h) {
        var farmer = travellingFarmer(h.getLevel(), "PanHats");
        var data = PlayerDataManager.getPlayerData(farmer);
        var context = serverContext(farmer);
        var shop = com.stardew.craft.shop.ShopRegistry.get("FishShop");
        h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("FishShop", shop, farmer)
                .stream().noneMatch(row -> row.itemId().equals("stardewcraft:copper_pan")), "Pan sold before unlock");
        data.addMailFlag("ccFishTank");
        var pan = buyStock(h, farmer, "FishShop", ModItems.COPPER_PAN.get(), 2500);
        var registry = h.getLevel().registryAccess();
        pan.enchant(registry.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(com.stardew.craft.enchantment.StardewEnchantments.GENEROUS).value(), 1);
        PortItemData.set(pan, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Old pan"));
        com.stardew.craft.port.net.minecraft.world.item.component.CustomData.update(com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                pan, tag -> tag.putString("previousEnchantment", "archaeologist"));
        var expected = pan.copy();
        var hatSlot = new EquipmentActionPayload(EquipmentActionPayload.SLOT_HAT);
        farmer.containerMenu.setCarried(pan);
        EquipmentActionPayload.handle(hatSlot, context);
        h.assertTrue(data.getEquippedHatStack().is(ModItems.COPPER_PAN_HAT)
                && farmer.containerMenu.getCarried().isEmpty(), "Pan failed to equip exactly once");
        var turban = desertBarter(h, farmer, ModItems.GREEN_TURBAN.get(), ModItems.OMNI_GEODE.toStack(50));
        farmer.containerMenu.setCarried(turban);
        EquipmentActionPayload.handle(hatSlot, context);
        var restored = farmer.containerMenu.getCarried();
        h.assertTrue(data.getEquippedHatStack().is(ModItems.GREEN_TURBAN)
                && ItemStack.matches(restored, expected), "Swapping hats lost or changed the original tool");
        h.assertTrue(!EquipmentActionPayload.tryQuickEquip(farmer, restored)
                && ItemStack.matches(restored, expected), "Occupied slot consumed a shift-clicked pan");
        farmer.getInventory().setItem(0, restored);
        farmer.containerMenu.setCarried(ItemStack.EMPTY);
        EquipmentActionPayload.handle(hatSlot, context);
        farmer.getInventory().setItem(1, farmer.containerMenu.getCarried());
        farmer.containerMenu.setCarried(ItemStack.EMPTY);

        var localPos = new BlockPos(2, 2, 2);
        h.setBlock(localPos, ModBlocks.OAK_WARDROBE.get());
        var pos = h.absolutePos(localPos);
        farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.south()));
        var cabinet = (com.stardew.craft.blockentity.WardrobeBlockEntity) farmer.level().getBlockEntity(pos);
        for (int index = 0; index < 2; index++) {
            com.stardew.craft.network.payload.WardrobeActionPayload.handle(
                    new com.stardew.craft.network.payload.WardrobeActionPayload(pos,
                            com.stardew.craft.network.payload.WardrobeActionPayload.ACTION_STORE_INVENTORY_SLOT, index), context);
        }
        var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, cabinet.getBlockState());
        reopened.load(cabinet.saveWithFullMetadata());
        h.assertTrue(reopened.itemCount() == 2 && ItemStack.matches(reopened.peek(0), expected)
                && reopened.peek(1).is(ModItems.GREEN_TURBAN), "Wardrobe changed tool components or turban");
        com.stardew.craft.network.payload.WardrobeActionPayload.handle(
                new com.stardew.craft.network.payload.WardrobeActionPayload(pos,
                        com.stardew.craft.network.payload.WardrobeActionPayload.ACTION_TAKE_WARDROBE_INDEX, 0), context);
        h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, farmer.getInventory().getItem(0))
                && data.getEquippedHatStack().is(ModItems.COPPER_PAN_HAT), "Withdrawn pan could not be equipped");
        EquipmentActionPayload.handle(hatSlot, context);
        h.assertTrue(ItemStack.matches(farmer.containerMenu.getCarried(), expected), "Taking off pan lost its properties");
        h.succeed();
    }


    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void desertMagicHatsAlternateAndCoconutHelmetDropsOnce(GameTestHelper h) {
        var farmer = travellingFarmer(h.getLevel(), "MagicHats");
        var data = PlayerDataManager.getPlayerData(farmer);
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(h.absolutePos(new BlockPos(2, 2, 2)),
                ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        var clock = StardewTimeManager.get();
        int before = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        try {
            for (int day = 1; day <= 2; day++) {
                setDate(clock, day);
                var expected = day == 1 ? ModItems.MAGIC_COWBOY_HAT.get() : ModItems.MAGIC_TURBAN.get();
                String absent = day == 1 ? "stardewcraft:magic_turban" : "stardewcraft:magic_cowboy_hat";
                var shop = com.stardew.craft.shop.ShopRegistry.get("DesertTrade");
                h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("DesertTrade", shop, farmer)
                        .stream().noneMatch(row -> absent.equals(row.itemId())), "Both magic hats sold on one day");
                var bought = desertBarter(h, farmer, expected, ModItems.OMNI_GEODE.toStack(333));
                h.assertTrue(((com.stardew.craft.item.cosmetic.StardewHatItem) expected).isPrismatic()
                        && EquipmentActionPayload.tryQuickEquip(farmer, bought), "Could not equip prismatic reward");
                cabinet.addFromInventory(data.getEquippedHatStack());
                data.setEquippedHatStack(ItemStack.EMPTY);
            }
        } finally {
            setDate(clock, before);
            clock.setCurrentTime(minute);
        }

        withIslandFarm(h, farmer, level -> {
            var coconut = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("791")).getItem();
            var plain = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("88")).getItem();
            var counter = com.stardew.craft.gingerisland.IslandTraderBlock.BASE.south();
            var previous = level.getBlockState(counter);
            try {
                level.setBlockAndUpdate(counter, ModBlocks.ISLAND_TRADER.get().defaultBlockState()
                        .setValue(com.stardew.craft.gingerisland.IslandTraderBlock.PART, 27));
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                data.addMailFlag("Island_UpgradeTrader");
                farmer.getInventory().setItem(0, new ItemStack(coconut));
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 25);
                com.stardew.craft.shop.GeodeLootService.handleGeodeCrack(farmer, 0);
                com.stardew.craft.shop.GeodeLootService.handleGeodeClaim(farmer);
                h.assertTrue(!data.hasMailFlag("goldenCoconutHat"), "First walnut consumed the personal hat reward");
                boolean owned = false;
                for (int i = 0; i < 512; i++) {
                    var traded = barter(h, farmer, "IslandTrade", coconut, new ItemStack(plain, 10));
                    farmer.getInventory().setItem(0, traded);
                    com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, 25);
                    com.stardew.craft.shop.GeodeLootService.handleGeodeCrack(farmer, 0);
                    com.stardew.craft.shop.GeodeLootService.handleGeodeClaim(farmer);
                    var prize = farmer.getInventory().removeItemNoUpdate(0);
                    h.assertTrue(!prize.isEmpty() && !prize.is(coconut), "Paid coconut yielded no prize");
                    if (!prize.is(ModItems.GOLDEN_HELMET)) {
                        if (owned && i >= 128) break;
                        continue;
                    }
                    h.assertTrue(!owned && data.hasMailFlag("goldenCoconutHat")
                            && EquipmentActionPayload.tryQuickEquip(farmer, prize), "Repeated or lost golden helmet");
                    cabinet.addFromInventory(data.getEquippedHatStack());
                    data.setEquippedHatStack(ItemStack.EMPTY);
                    owned = true;
                }
                h.assertTrue(owned, "No golden helmet from island trader coconuts");
            } finally {
                level.setBlockAndUpdate(counter, previous);
            }
            return null;
        });
        var loaded = new com.stardew.craft.blockentity.WardrobeBlockEntity(cabinet.getBlockPos(), cabinet.getBlockState());
        var registry = h.getLevel().registryAccess();
        loaded.load(cabinet.saveWithFullMetadata());
        h.assertTrue(loaded.itemCount() == 3 && loaded.peek(0).is(ModItems.MAGIC_COWBOY_HAT)
                && loaded.peek(1).is(ModItems.MAGIC_TURBAN) && loaded.peek(2).is(ModItems.GOLDEN_HELMET),
                "Magic hats or golden helmet changed during wardrobe reload");
        h.succeed();
    }


    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void islandTraderExchangesGrownTaroForWeekdayHats(GameTestHelper h) {
        var buyer = travellingFarmer(h.getLevel(), "IslandHats");
        var clock = StardewTimeManager.get();
        int oldDay = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
        withIslandFarm(h, buyer, level -> {
            var counter = com.stardew.craft.gingerisland.IslandTraderBlock.BASE.south();
            var before = level.getBlockState(counter);
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            var data = PlayerDataManager.getPlayerData(buyer);
            try {
                level.setBlockAndUpdate(counter, ModBlocks.ISLAND_TRADER.get().defaultBlockState()
                        .setValue(com.stardew.craft.gingerisland.IslandTraderBlock.PART, 27));
                buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                h.assertTrue(!com.stardew.craft.gingerisland.IslandTraderBlock.canTrade(buyer), "Island counter opened early");
                data.addMailFlag("Island_UpgradeTrader");
                var root = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("830")).getItem();
                var seed = ModItems.VANILLA_CATEGORY_ITEMS.get("taro_tuber").get();
                var styles = List.of(ModItems.SMALL_CAP.get(), ModItems.BLUEBIRD_MASK.get(), ModItems.DELUXE_COWBOY_HAT.get());
                for (int index = 0; index < styles.size(); index++) {
                    var hat = styles.get(index);
                    setDate(clock, 29 + index * 2);
                    // Trade for tubers, plant and grow the complete payment. Keep harvests outside the quickbar
                    // while invoking the normal seed use on the test plot.
                    ItemStack payment = ItemStack.EMPTY;
                    for (int n = 0; n < 30; n++) {
                        var harvest = growPurchasedSeed(h, buyer, () -> {
                            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                            return barter(h, buyer, "IslandTrade", seed, ModItems.BONE_FRAGMENT.toStack(2));
                        }, ModBlocks.TARO_ROOT_CROP.get(), root, 1);
                        if (payment.isEmpty()) payment = harvest.copyWithCount(1);
                        else payment.grow(1);
                    }
                    buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                    var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("IslandTrade",
                            com.stardew.craft.shop.ShopRegistry.get("IslandTrade"), buyer);
                    for (var other : styles) {
                        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(other).toString();
                        h.assertTrue(stock.stream().anyMatch(row -> row.itemId().equals(id)) == (other == hat),
                                "Wrong weekday for " + id);
                    }
                    var item = barter(h, buyer, "IslandTrade", hat, payment);
                    h.assertTrue(EquipmentActionPayload.tryQuickEquip(buyer, item)
                            && cabinet.addFromInventory(data.getEquippedHatStack()), "Could not wear/store traded island hat");
                    data.setEquippedHatStack(ItemStack.EMPTY);
                }
                var loaded = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
                var registry = level.registryAccess();
                loaded.load(cabinet.saveWithFullMetadata());
                for (int i = 0; i < styles.size(); i++)
                    h.assertTrue(loaded.peek(i).is(styles.get(i)), "Lost island hat during wardrobe reload");
            } finally {
                setDate(clock, oldDay);
                clock.setCurrentTime(minute);
                level.setBlockAndUpdate(counter, before);
            }
            return null;
        });
        h.succeed();
    }


    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void smeltedRadioactiveBarSewsGoggles(GameTestHelper h) {
        verifyFixedOutfits(h, List.of(new FixedOutfit("(H)84", ModItems.RADIOACTIVE_GOGGLES.get(),
                p -> smeltMinedOre(h, p, "95", 25, ModItems.RADIOACTIVE_ORE.get(), ModItems.RADIOACTIVE_BAR.get(), 560))));
    }


    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void dragonTeethAndChallengeFruitSewPirateHatAndQiMask(GameTestHelper h) {
        var tooth = ModItems.DRAGON_TOOTH.get();
        var hat = ModItems.SWASHBUCKLER_HAT.get();
        verifyFixedOutfits(h, List.of(
                new FixedOutfit("(H)85", hat, farmer -> {
                    var level = h.getLevel();
                    var pos = h.absolutePos(new BlockPos(3, 2, 3));
                    h.setBlock(new BlockPos(3, 2, 3), ModBlocks.LOOSE_DRAGON_TOOTH.get());
                    farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.south()));
                    var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
                    h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, farmer, hit).consumesAction()
                            && level.isEmptyBlock(pos), "Could not gather the dragon tooth");
                    return farmer.getInventory().removeItem(0, 1);
                }),
                new FixedOutfit("(H)85", hat, farmer -> collectPondOutput(h, farmer, ModItems.STINGRAY.get(), tooth)),
                new FixedOutfit("(H)85", hat, farmer -> {
                    var monster = com.stardew.craft.monster.MonsterDefinitions.require(
                            new ResourceLocation("stardewcraft", "lava_lurk"));
                    var random = RandomSource.create(75);
                    for (int i = 0; i < 64; i++)
                        if (monster.rollDrops(random).contains("stardewcraft:dragon_tooth")) return new ItemStack(tooth);
                    throw new AssertionError("Lava lurk never dropped a tooth");
                }),
                new FixedOutfit("(H)86", ModItems.QI_MASK.get(), farmer -> withIslandFarm(h, farmer, level -> {
                    var clock = StardewTimeManager.get();
                    int date = clock.getAbsoluteDay(), minute = clock.getCurrentTime();
                    var board = com.stardew.craft.gingerisland.QiWalnutRoom.CHALLENGE_BOARD;
                    var oldBlock = level.getBlockState(board);
                    var data = PlayerDataManager.getPlayerData(farmer);
                    data.addMailFlag("Island_Turtle");
                    var farm = FarmInstanceRegistry.get(level.getServer()).getFarmForPlayer(farmer.getUUID());
                    com.stardew.craft.mining.GoldenWalnutData.get(level.getServer(), farm.getInstanceId()).discover(101);
                    try {
                        level.setBlockAndUpdate(board, com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_qi_challenge_board").defaultBlockState());
                        farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(board.south()));
                        h.assertTrue(com.stardew.craft.specialorder.QiChallengeOrders.isBoardReachable(farmer),
                                "Unlocked walnut room board not reachable");
                        var hit = new net.minecraft.world.phys.BlockHitResult(board.getCenter(), Direction.SOUTH, board, false);
                        for (int week = 0; week < 256; week++) {
                            setDate(clock, 1 + week * 7);
                            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(board), level, farmer, hit);
                            var offers = com.stardew.craft.specialorder.QiChallengeOrders.stateFor(farmer).orElseThrow();
                            if (offers.available().stream().anyMatch(order -> order.orderId().equals("QiChallenge2"))) {
                                com.stardew.craft.specialorder.SpecialOrderManager.accept(farmer, "QiChallenge2");
                                break;
                            }
                        }
                        h.assertTrue(com.stardew.craft.specialorder.QiChallengeOrders.isRuleActive(farmer, "DROP_QI_BEANS"),
                                "Weekly board never opened Qi's Crop");
                        var fruit = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("889")).getItem();
                        var bean = ModItems.VANILLA_CATEGORY_ITEMS.get("qi_bean").get();
                        return growPurchasedSeed(h, farmer, () -> crackGeode(h, farmer, ModItems.GEODE.get(), bean),
                                ModBlocks.QI_FRUIT_CROP.get(), fruit, 0);
                    } finally {
                        level.setBlockAndUpdate(board, oldBlock);
                        setDate(clock, date);
                        clock.setCurrentTime(minute);
                    }
                }))));
    }

    private static ItemStack buyQiIngredient(GameTestHelper h, FakePlayer farmer, Item item, int price) {
        return withIslandFarm(h, farmer, level -> {
            var farm = FarmInstanceRegistry.get(level.getServer()).getFarmForPlayer(farmer.getUUID());
            com.stardew.craft.mining.GoldenWalnutData.get(level.getServer(), farm.getInstanceId()).discover(101);
            PlayerDataManager.getPlayerData(farmer).addMailFlag("Island_Turtle");
            var shop = new BlockPos(87, 53, 1864);
            var previous = level.getBlockState(shop);
            try {
                level.setBlockAndUpdate(shop, ModBlocks.QI_GEM_SHOP.get().defaultBlockState());
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(shop.south()));
                var hit = new net.minecraft.world.phys.BlockHitResult(shop.getCenter(), Direction.SOUTH, shop, false);
                h.assertTrue(com.stardew.craft.gingerisland.QiGemShop.canTrade(farmer)
                        && PortBlockInteraction.stateUseWithoutItem(level.getBlockState(shop), level, farmer, hit).consumesAction(), "Walnut room shop unavailable");
                var currency = com.stardew.craft.api.v1.economy.StardewCurrencies.QI_GEMS;
                com.stardew.craft.api.v1.economy.StardewCurrencies.deposit(currency, farmer, price);
                return buyStock(h, farmer, "QiGemShop", item, price);
            } finally {
                level.setBlockAndUpdate(shop, previous);
            }
        });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 450)
    public static void walnutRoomSeedAndHoedGingerSewTwoIslandHats(GameTestHelper h) {
        var dirt = new BlockPos(91, 60, 1885);
        var chunk = new net.minecraft.world.level.ChunkPos(dirt);
        boolean forced = h.getLevel().setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(h.getLevel().isNaturalSpawningAllowed(dirt), "Ginger patch chunk loading"))
                .thenExecute(() -> {
                    try {
                        verifyFixedOutfits(h, List.of(
                                new FixedOutfit("(H)87", ModItems.STAR_HELMET.get(), p -> buyQiIngredient(h, p, ModItems.MUSHROOM_TREE_SEED.get(), 5)),
                                new FixedOutfit("(H)90", ModItems.FORAGERS_HAT.get(), p -> hoeIslandGinger(h, p, dirt))));
                    } finally {
                        if (forced) h.getLevel().setChunkForced(chunk.x, chunk.z, false);
                    }
                });
    }

    private static ItemStack hoeIslandGinger(GameTestHelper h, FakePlayer farmer, BlockPos dirt) {
        return withIslandFarm(h, farmer, level -> {
            var plant = dirt.above();
            var oldDirt = level.getBlockState(dirt);
            var oldPlant = level.getBlockState(plant);
            try {
                PlayerDataManager.getPlayerData(farmer).addMailFlag("Island_Turtle");
                level.setBlockAndUpdate(dirt, ModBlocks.DIRT.get().defaultBlockState());
                level.setBlockAndUpdate(plant, ModBlocks.WILD_GINGER.get().defaultBlockState());
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(plant.south()));
                farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.HOE.toStack());
                var hit = new net.minecraft.world.phys.BlockHitResult(dirt.getCenter(), Direction.UP, dirt, false);
                var ginger = VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("829")).getItem();
                var bounds = new net.minecraft.world.phys.AABB(plant).inflate(1);
                var oldDrops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds).stream()
                        .map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
                farmer.gameMode.useItemOn(farmer, level, farmer.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                h.assertTrue(level.isEmptyBlock(plant) && level.getBlockState(dirt).is(ModBlocks.DIRT.get()), "Hoe missed wild ginger");
                var fresh = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds,
                        entity -> entity.getItem().is(ginger) && !oldDrops.contains(entity.getUUID()));
                h.assertTrue(fresh.size() == 1 && com.stardew.craft.port.PortJava.getFirst(fresh).getItem().getCount() == 1,
                        "Hoe produced " + fresh.size() + " new ginger drops; nearby before " + oldDrops.size()
                                + ", block drops " + level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS));
                var result = com.stardew.craft.port.PortJava.getFirst(fresh).getItem().copy();
                com.stardew.craft.port.PortJava.getFirst(fresh).discard();
                return result;
            } finally {
                level.setBlockAndUpdate(dirt, oldDirt);
                level.setBlockAndUpdate(plant, oldPlant);
            }
        });
    }
    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 450)
    public static void tigerDropAndPersonalSummitMaskFitWardrobe(GameTestHelper h) {
        var level = h.getLevel();
        var pos = new BlockPos(7, 94, 34);
        var chunk = new net.minecraft.world.level.ChunkPos(pos);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isNaturalSpawningAllowed(pos), "Summit face chunk loading"))
                .thenExecute(() -> {
                    try {
                        var farmer = travellingFarmer(level, "IslandHats");
                        var visitor = travellingFarmer(level, "OtherIslandHats");
                        var mask = withIslandFarm(h, farmer, island ->
                                com.stardew.craft.gingerisland.IslandFarmOperatingGameTests.claimTailoringMask(h, island, farmer, visitor));
                        var tiger = com.stardew.craft.entity.ModEntities.TIGER_SLIME.get().create(level);
                        var loot = com.stardew.craft.monster.MonsterExtraLoot.roll(tiger, farmer, RandomSource.create(209177L));
                        var hat = loot.stream().filter(stack -> stack.is(ModItems.TIGER_HAT)).findFirst().orElseThrow();
                        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
                        var data = PlayerDataManager.getPlayerData(farmer);
                        for (var fitted : List.of(hat, mask)) {
                            h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, fitted)
                                    && cabinet.addFromInventory(data.getEquippedHatStack()), "Could not fit or store " + fitted);
                            data.setEquippedHatStack(ItemStack.EMPTY);
                        }
                        var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, cabinet.getBlockState());
                        reopened.load(cabinet.saveWithFullMetadata());
                        h.assertTrue(reopened.peek(0).is(ModItems.TIGER_HAT) && reopened.peek(1).is(ModItems.CALDERA_MASK),
                                "Wardrobe reload lost the tiger hat or summit mask");
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                    }
                    h.succeed();
                });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE, timeoutTicks = 450)
    public static void secretJournalEggSewsWarriorHelmet(GameTestHelper h) {
        var mark = new BlockPos(165, 61, 1808);
        var chunk = new net.minecraft.world.level.ChunkPos(mark);
        var level = h.getLevel();
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isNaturalSpawningAllowed(mark), "Volcano palm chunk loading"))
                .thenExecute(() -> {
                    try {
                        verifyFixedOutfits(h, List.of(new FixedOutfit("(H)93", ModItems.WARRIOR_HELMET.get(), farmer ->
                                withIslandFarm(h, farmer, island -> {
                                    var previous = island.getBlockState(mark);
                                    var above = island.getBlockState(mark.above());
                                    var farm = FarmInstanceRegistry.get(island.getServer()).getFarmForPlayer(farmer.getUUID());
                                    var ledger = com.stardew.craft.mining.GoldenWalnutData.get(island.getServer(), farm.getInstanceId());
                                    try {
                                        ledger.discover(1);
                                        ledger.beginFirstParrot(0);
                                        ledger.finishFirstParrot(60);
                                        island.setBlockAndUpdate(mark, net.minecraft.world.level.block.Blocks.SUSPICIOUS_SAND.defaultBlockState());
                                        island.setBlockAndUpdate(mark.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                                        var data = PlayerDataManager.getPlayerData(farmer);
                                        data.markSecretNoteSeen("stardewcraft:1010");
                                        farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(mark.south().above()));
                                        farmer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.HOE.toStack());
                                        var hit = new net.minecraft.world.phys.BlockHitResult(mark.getCenter(), Direction.UP, mark, false);
                                        farmer.gameMode.useItemOn(farmer, island, farmer.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                                        h.assertTrue(data.hasMailFlagForTomorrow("Island_N_BuriedTreasure"), "Journal mark did not award an egg");
                                        return takeMaterialDrop(h, mark.above(), ModItems.OSTRICH_EGG.get(), 1);
                                    } finally {
                                        island.setBlockAndUpdate(mark, previous);
                                        island.setBlockAndUpdate(mark.above(), above);
                                    }
                                }))));
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                    }
                });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void troutDerbyGoldenTagsAwardBucketHat(GameTestHelper h) {
        var farmer = travellingFarmer(h.getLevel(), "DerbyHat");
        var level = farmer.serverLevel();
        var booth = new BlockPos(-143, 64, 87);
        var state = level.getBlockState(booth);
        var hat = festivalHatMaterial(h, farmer, "TroutDerby", 48, () -> {
            try {
                level.setBlockAndUpdate(booth, ModBlocks.BIRCH_TABLE.get().defaultBlockState());
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(booth.south()));
                var inventory = farmer.getInventory();
                int capacity = com.stardew.craft.inventory.FarmBackpack.capacity(farmer);
                for (int slot = 0; slot < capacity; slot++) inventory.setItem(slot, new ItemStack(Items.STONE, 64));
                farmer.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ModItems.GOLDEN_TAG.toStack());
                int fullBagQuestion = com.stardew.craft.festival.trout.TroutDerbyService.openBoothQuestion(farmer);
                h.assertTrue(fullBagQuestion >= 0, "Trout Derby booth must be open");
                com.stardew.craft.festival.trout.TroutDerbyService.handleQuestionResponse(farmer, fullBagQuestion, "TroutDerbyBooth_Rewards");
                h.assertTrue(farmer.getOffhandItem().is(ModItems.GOLDEN_TAG.get())
                        && com.stardew.craft.player.PlayerStardewDataAPI.getStat(farmer, "GoldenTagsTurnedIn") == 0,
                        "A full starter backpack must preserve the offhand tag");
                inventory.clearContent();
                // Leave enough room for the complete eleven-prize rotation on every world seed.
                PlayerDataManager.getPlayerData(farmer).upgradeBackpack();
                int redeemed = 0;
                for (int catchNumber = 0; catchNumber < 180 && redeemed < 11; catchNumber++) {
                    if (!com.stardew.craft.festival.trout.TroutDerbyService.shouldAwardGoldenTag(farmer, ModItems.RAINBOW_TROUT.toStack(), 1)) continue;
                    com.stardew.craft.festival.trout.TroutDerbyService.awardGoldenTagWithoutTreasure(farmer);
                    int question = com.stardew.craft.festival.trout.TroutDerbyService.openBoothQuestion(farmer);
                    com.stardew.craft.festival.trout.TroutDerbyService.handleQuestionResponse(farmer, question, "TroutDerbyBooth_Rewards");
                    redeemed++;
                    h.assertTrue(farmer.getInventory().countItem(ModItems.GOLDEN_TAG.get()) == 0
                            && com.stardew.craft.player.PlayerStardewDataAPI.getStat(farmer, "GoldenTagsTurnedIn") == redeemed,
                            "Booth did not take exactly one golden tag");
                    if (redeemed == 1) h.assertTrue(farmer.getInventory().countItem(ModItems.TENT_KIT.get()) == 1, "Missing first tent kit");
                    int slot = farmer.getInventory().findSlotMatchingItem(ModItems.BUCKET_HAT.toStack());
                    if (slot >= 0) return farmer.getInventory().removeItem(slot, 1);
                }
                throw new AssertionError("Bucket hat absent from the ten-prize rotation");
            } finally {
                level.setBlockAndUpdate(booth, state);
            }
        });
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(booth, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, hat)
                && cabinet.addFromInventory(PlayerDataManager.getPlayerData(farmer).getEquippedHatStack()), "Could not store derby hat");
        var loaded = new com.stardew.craft.blockentity.WardrobeBlockEntity(booth, cabinet.getBlockState());
        loaded.load(cabinet.saveWithFullMetadata());
        h.assertTrue(loaded.peek(0).is(ModItems.BUCKET_HAT), "Derby hat lost on reload");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void ticketMachineAndTravelingMerchantSupplyNewHats(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var farmer = travellingFarmer(level, "TicketHats");
        // Keep all eleven prize-machine rewards while testing the hat unlock.
        PlayerDataManager.getPlayerData(farmer).upgradeBackpack();
        var cartBuyer = travellingFarmer(level, "FezShopper");
        var fez = buyFridayCartItem(h, cartBuyer, ModItems.RED_FEZ.get(), 8000);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            var counter = new BlockPos(-145, 65, 130);
            var machine = com.stardew.craft.shop.PrizeTicketMachineInstaller.MACHINE_POS;
            var data = PlayerDataManager.getPlayerData(farmer);
            com.stardew.craft.money.SharedMoneyService.addMoney(farmer, 15000);
            var previous = level.getBlockState(machine);
            try {
                level.setBlockAndUpdate(machine, ModBlocks.PRIZE_TICKET_MACHINE.get().defaultBlockState());
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(machine.south()));
                var hit = new net.minecraft.world.phys.BlockHitResult(machine.getCenter(), Direction.SOUTH, machine, false);
                h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(machine), level, farmer, hit).consumesAction(), "Prize machine did not open");
                GameplayAccessibilityGameTests.claimPendingEggPrize(farmer, 1);
                for (int year = 2; year <= 12; year++) {
                    h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer).stream()
                            .noneMatch(row -> row.itemId().equals("stardewcraft:sports_cap")), "Ticket cap on sale too early");
                    GameplayAccessibilityGameTests.claimPendingEggPrize(farmer, year);
                    h.assertTrue(farmer.getInventory().countItem(ModItems.PRIZE_TICKET.get()) == 1, "Repeat egg prize did not award ticket");
                    com.stardew.craft.network.payload.PrizeTicketClaimPayload.handle(
                            new com.stardew.craft.network.payload.PrizeTicketClaimPayload(), serverContext(farmer));
                    h.assertTrue(farmer.getInventory().countItem(ModItems.PRIZE_TICKET.get()) == 0, "Prize machine did not redeem ticket");
                    h.assertTrue(data.getTicketPrizesClaimed() == year - 1, "A ticket skipped a reward stage");
                    h.assertTrue(farmer.getInventory().countItem(ModItems.SPORTS_CAP.get()) == (year == 12 ? 1 : 0),
                            "Sports Cap should arrive on the eleventh ticket");
                    if (year == 7) {
                        h.assertTrue(farmer.getInventory().countItem(ModItems.BLUE_PINSTRIPE_BED.get()) == 1,
                                "Sixth ticket should grant the single bed");
                    }
                }
                int slot = farmer.getInventory().findSlotMatchingItem(ModItems.SPORTS_CAP.toStack());
                h.assertTrue(slot >= 0 && data.getTicketPrizesClaimed() == 11, "Missing cap after reaching original reward level 10");
                var prize = farmer.getInventory().removeItem(slot, 1);
                farmer.getInventory().setItem(slot, farmer.getInventory().removeItemNoUpdate(0));
                farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
                h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat mouse did not open");
                var repurchase = buyStock(h, farmer, "HatMouse", ModItems.SPORTS_CAP.get(), 1000);
                var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
                for (var stack : List.of(prize, repurchase, fez)) {
                    h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, stack)
                            && cabinet.addFromInventory(data.getEquippedHatStack()), "Hat did not fit or store");
                    data.setEquippedHatStack(ItemStack.EMPTY);
                }
                var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
                reopened.load(cabinet.saveWithFullMetadata());
                h.assertTrue(reopened.itemsView().stream().mapToInt(stack -> stack.is(ModItems.SPORTS_CAP) ? stack.getCount() : 0).sum() == 2
                        && reopened.itemsView().stream().anyMatch(stack -> stack.is(ModItems.RED_FEZ)), "Lost purchased hats");
            } finally {
                level.setBlockAndUpdate(machine, previous);
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void pinstripeBedsPlaceSleepAndDropOnce(GameTestHelper h) {
        var level = h.getLevel();
        var main = h.absolutePos(new BlockPos(8, 2, 8));
        var player = travellingFarmer(level, "BedTester");
        for (var bed : List.of(ModBlocks.BLUE_PINSTRIPE_BED.get(), ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get())) {
            boolean single = bed == ModBlocks.BLUE_PINSTRIPE_BED.get();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Direction across = facing.getClockWise(), length = facing.getOpposite();
                var farFoot = main.relative(across, single ? 1 : 2);
                var nearPillow = main.relative(length, 2);
                var farPillow = farFoot.relative(length, 2);
                for (var cell : bed.placementPositions(main, facing)) {
                    level.setBlock(cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    if (cell.getY() == main.getY())
                        level.setBlock(cell.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                }
                player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(main.above(3)));
                player.setYRot(facing.getOpposite().toYRot());
                var stack = new ItemStack(bed);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var ctx = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(main), Direction.UP, main.below(), false));
                level.removeBlock(farPillow.below(), false);
                h.assertTrue(bed.getStateForPlacement(ctx) == null, "Unsupported bed " + facing);
                level.setBlock(farPillow.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                h.assertTrue(((net.minecraft.world.item.BlockItem) stack.getItem()).place(ctx).consumesAction(), "Bed placement " + facing);
                var target = bed.sleepAnchor(level, farFoot, level.getBlockState(farFoot));
                h.assertTrue(target.equals(single ? nearPillow : farPillow)
                        && bed.sleepAnchor(level, main, level.getBlockState(main)).equals(nearPillow), "Pillow selection " + facing);
                player.startSleeping(target);
                var pillowCenter = net.minecraft.world.phys.Vec3.atBottomCenterOf(target).add(0, 14.0 / 16, 0).relative(across, single ? 0.5 : 0.0);
                h.assertTrue(player.isSleeping() && player.position().distanceToSqr(pillowCenter) < 1e-7, "Pillow offset " + facing);
                player.stopSleeping();
                bed.playerWillDestroy(level, farPillow, level.getBlockState(farPillow), player);
                h.assertTrue(bed.placementPositions(main, facing).stream().noneMatch(pos -> level.getBlockState(pos).is(bed)),
                        "Orphan bed part " + facing);
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(main).inflate(4), drop -> drop.getItem().is(bed.asItem()));
                h.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1, "Bed drop count " + facing);
                com.stardew.craft.port.PortJava.getFirst(drops).discard();
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void upgradedPansAreWearableAndKeepTheirToolComponents(GameTestHelper h) {
        var level = h.getLevel();
        var farmer = travellingFarmer(level, "PanUpgrade");
        var data = PlayerDataManager.getPlayerData(farmer);
        data.addMailFlag("ccFishTank");
        var pan = buyStock(h, farmer, "FishShop", ModItems.COPPER_PAN.get(), 2500);
        PortItemData.set(pan, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Tailor's pan"));
        pan.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(com.stardew.craft.enchantment.StardewEnchantments.GENEROUS).value(), 1);
        var clint = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
        farmer.setPos(104.5, 47, 25.5);
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        record Upgrade(Item bar, Item tool, Item hat, int price) {}
        for (var tier : List.of(
                new Upgrade(ModItems.IRON_BAR.get(), ModItems.STEEL_PAN.get(), ModItems.STEEL_PAN_HAT.get(), 5000),
                new Upgrade(ModItems.GOLD_BAR.get(), ModItems.GOLD_PAN.get(), ModItems.GOLD_PAN_HAT.get(), 10000),
                new Upgrade(ModItems.IRIDIUM_BAR.get(), ModItems.IRIDIUM_PAN.get(), ModItems.IRIDIUM_PAN_HAT.get(), 25000))) {
            var incoming = pan.copy();
            farmer.getInventory().add(pan);
            farmer.getInventory().add(new ItemStack(tier.bar(), 5));
            com.stardew.craft.player.PlayerStardewDataAPI.setMoney(farmer, tier.price());
            com.stardew.craft.shop.BlacksmithService.handleBlacksmithInteraction(farmer, clint);
            com.stardew.craft.shop.BlacksmithService.handleMenuChoice(farmer, 1);
            var offers = com.stardew.craft.shop.ToolUpgradeData.offers(farmer);
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(tier.tool());
            var offer = offers.stream().filter(entry -> entry.getValue().output().equals(id)).findFirst().orElseThrow();
            com.stardew.craft.network.payload.ShopPurchasePayload.handle(
                    new com.stardew.craft.network.payload.ShopPurchasePayload("ClintUpgrade", offers.indexOf(offer), id.toString(), 1), serverContext(farmer));
            h.assertTrue(data.getDaysLeftForToolUpgrade() == 2 && data.getToolBeingUpgraded().equals(id.toString())
                    && farmer.getInventory().countItem(tier.bar()) == 0 && com.stardew.craft.player.PlayerStardewDataAPI.getMoney(farmer) == 0,
                    "Clint did not accept this pan and five bars");
            for (int day = 0; day < 2; day++) com.stardew.craft.shop.BlacksmithService.onNewDay(farmer);
            com.stardew.craft.shop.BlacksmithService.handleBlacksmithInteraction(farmer, clint);
            int slot = farmer.getInventory().findSlotMatchingItem(offer.getValue().result(incoming));
            h.assertTrue(slot >= 0, "Clint did not deliver upgraded tool");
            var upgraded = farmer.getInventory().removeItem(slot, 1);
            var expected = upgraded.copy();
            h.assertTrue(upgraded.isEnchanted() && PortItemData.has(upgraded, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                    && EquipmentActionPayload.tryQuickEquip(farmer, upgraded) && data.getEquippedHatStack().is(tier.hat()), "Upgraded tool did not equip");
            EquipmentActionPayload.handle(new EquipmentActionPayload(EquipmentActionPayload.SLOT_HAT), serverContext(farmer));
            pan = farmer.containerMenu.getCarried();
            h.assertTrue(ItemStack.matches(pan, expected) && cabinet.addFromInventory(pan), "Removed pan changed or could not enter wardrobe");
            farmer.containerMenu.setCarried(ItemStack.EMPTY);
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(pos, cabinet.getBlockState());
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(ItemStack.matches(reopened.peek(reopened.itemCount() - 1), expected), "Stored pan lost upgrade or enchantment");
            cabinet = reopened;
            pan = cabinet.removeAt(cabinet.itemCount() - 1);
        }
        var fur = ModItems.RACCOON_HAT.toStack();
        h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, fur) && data.getEquippedHatStack().is(ModItems.RACCOON_HAT)
                && cabinet.addFromInventory(data.getEquippedHatStack()), "Raccoon hat fit or wardrobe failed");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void personalSummitAchievementUnlocksJunimoHat(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "JunimoBuyer"));
            var data = PlayerDataManager.getPlayerData(farmer);
            data.setStat("hatShopUnlocked", 1);
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer)
                    .stream().noneMatch(row -> row.itemId().equals("stardewcraft:junimo_hat")), "Hat unlocked without summit visit");
            data.setStat("achievement_44", 1);
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat mouse counter did not open");
            var bought = buyStock(h, farmer, "HatMouse", ModItems.JUNIMO_HAT.get(), 25000);
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            for (var hat : List.of(bought, ModItems.LEPRECHAUN_HAT.toStack())) {
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, hat)
                        && cabinet.addFromInventory(data.getEquippedHatStack()), "Cannot wear or store green hat");
                data.setEquippedHatStack(ItemStack.EMPTY);
            }
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            var registry = valley.level.registryAccess();
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.removeAt(1).is(ModItems.LEPRECHAUN_HAT) && reopened.removeAt(0).is(ModItems.JUNIMO_HAT),
                    "Green hats missing after wardrobe reload");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void returningTravelerAndLastBookUnlockPaperAndPageboyHats(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var farmer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "BookTraveler"));
            var data = PlayerDataManager.getPlayerData(farmer);
            var counter = new BlockPos(-145, 65, 130);
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            for (var book : com.stardew.craft.book.BookDefinition.all()) {
                if (book.wellReadPower() && !book.registryName().equals("book_roe")) data.setStat(book.statKey(), 1);
            }
            com.stardew.craft.player.HatShopAchievements.refresh(farmer);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, farmer).stream()
                    .noneMatch(row -> List.of("stardewcraft:paper_hat", "stardewcraft:pageboy_cap").contains(row.itemId())), "Hats appeared early");
            // A returning traveler from before these hats were added already has the successful landing receipt.
            data.addMailFlag(com.stardew.craft.gingerisland.WillyDockLanding.JOURNEY_FLAG);
            ModItems.BOOK_ROE.toStack().finishUsingItem(valley.level, farmer);
            h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(farmer, counter), "Hat mouse did not open");
            var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
            for (var item : List.of(ModItems.PAPER_HAT, ModItems.PAGEBOY_CAP)) {
                var purchase = buyStock(h, farmer, "HatMouse", item.get(), item == ModItems.PAPER_HAT ? 10000 : 5000);
                h.assertTrue(EquipmentActionPayload.tryQuickEquip(farmer, purchase) && cabinet.addFromInventory(data.getEquippedHatStack()),
                        "Purchased hat could not be worn or stored");
                data.setEquippedHatStack(ItemStack.EMPTY);
            }
            var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
            var registry = valley.level.registryAccess();
            reopened.load(cabinet.saveWithFullMetadata());
            h.assertTrue(reopened.removeAt(1).is(ModItems.PAGEBOY_CAP) && reopened.removeAt(0).is(ModItems.PAPER_HAT), "Lost hats on reload");
        }
        h.succeed();
    }

    private static void buyWearAndReopenHat(GameTestHelper h, FakePlayer buyer, Item item, int price) {
        var counter = new BlockPos(-145, 65, 130);
        buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
        h.assertTrue(com.stardew.craft.shop.HatMouseShop.interact(buyer, counter), "Hat mouse did not open");
        wearAndReopenHat(h, buyer, buyStock(h, buyer, "HatMouse", item, price));
    }

    private static void wearAndReopenHat(GameTestHelper h, FakePlayer buyer, ItemStack purchase) {
        var item = purchase.getItem();
        var counter = buyer.blockPosition();
        var data = PlayerDataManager.getPlayerData(buyer);
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        h.assertTrue(EquipmentActionPayload.tryQuickEquip(buyer, purchase) && cabinet.addFromInventory(data.getEquippedHatStack()),
                "Hat could not be worn and stored: " + item);
        data.setEquippedHatStack(ItemStack.EMPTY);
        var registry = buyer.level().registryAccess();
        var reopened = new com.stardew.craft.blockentity.WardrobeBlockEntity(counter, cabinet.getBlockState());
        reopened.load(cabinet.saveWithFullMetadata());
        h.assertTrue(reopened.removeAt(0).is(item), "Lost purchased hat " + item);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void returningLuauGuestAndTheaterPatronCanBuyTheirHats(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var buyer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "LuauGuest"));
            var data = PlayerDataManager.getPlayerData(buyer);
            data.setStat("hatShopUnlocked", 1);
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, buyer).stream()
                    .noneMatch(row -> List.of("stardewcraft:jester_hat", "stardewcraft:governors_hat").contains(row.itemId())), "Hats unlocked early");
            var due = new net.minecraft.nbt.CompoundTag();
            due.putInt("Year", 1);
            due.putInt("Reaction", 4);
            buyer.getPersistentData().put("stardewcraft_luau_tasting_due", due);
            com.stardew.craft.festival.LuauFestivalService.onPlayerLogin(buyer);
            buyWearAndReopenHat(h, buyer, ModItems.GOVERNORS_HAT.get(), 5000);
            data.setStat("achievement_36", 1);
            buyWearAndReopenHat(h, buyer, ModItems.JESTER_HAT.get(), 25000);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void dangerousMineBottomAndRaccoonAchievementUnlockHats(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var buyer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "DivingMiner"));
            var data = PlayerDataManager.getPlayerData(buyer);
            var farms = FarmInstanceRegistry.get(buyer.server);
            var farm = farms.createFarm(buyer.getUUID(), "DivingMiner", "Mining", FarmType.STANDARD);
            var rules = List.of("MINE_HARD");
            var shop = com.stardew.craft.shop.ShopRegistry.get("HatMouse");
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("HatMouse", shop, buyer).stream()
                    .noneMatch(row -> List.of("stardewcraft:white_bow", "stardewcraft:space_helmet").contains(row.itemId())), "Hats unlocked early");
            try {
                com.stardew.craft.mining.DangerousMines.onAccepted(buyer.server, farm.getInstanceId(), rules,
                        StardewTimeManager.get().getAbsoluteDay() + 7);
                var room = com.stardew.craft.mining.DangerousMines.destination(buyer, 120);
                valley.dimension.set(valley.level, com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING);
                com.stardew.craft.mining.OrdinaryMineRuntime.ensure(valley.level, room);
                buyer.setPos(com.stardew.craft.mining.OrdinaryMineLayout.load(valley.level, room).spawn(room));
                h.assertTrue(room.wing() > 0 && com.stardew.craft.mining.DangerousMines.recordArrival(buyer, room)
                        && com.stardew.craft.player.HatShopAchievements.earned(data, 41), "Dangerous level 120 did not grant achievement");
            } finally {
                valley.dimension.set(valley.level, com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
                farms.deleteFarm(buyer.getUUID());
            }
            buyWearAndReopenHat(h, buyer, ModItems.SPACE_HELMET.get(), 20000);
            data.setStat("achievement_39", 1);
            buyWearAndReopenHat(h, buyer, ModItems.WHITE_BOW.get(), 5000);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void threeSoulForgesUnlockTheInfinityCrown(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var buyer = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "InfinitySmith"));
            var data = PlayerDataManager.getPlayerData(buyer);
            var forge = new com.stardew.craft.menu.MiniForgeMenu(1, buyer.getInventory());
            buyer.getInventory().add(ModItems.CINDER_SHARD.toStack(60));
            var weapon = ModItems.GALAXY_SWORD.toStack();
            for (int souls = 1; souls <= 3; souls++) {
                h.assertTrue(!com.stardew.craft.player.HatShopAchievements.earned(data, 42), "Incomplete weapon granted Infinity Power");
                forge.getSlot(0).set(weapon);
                forge.getSlot(1).set(ModItems.GALAXY_SOUL.toStack());
                forge.clickMenuButton(buyer, com.stardew.craft.menu.MiniForgeMenu.ACTION_FORGE);
                weapon = forge.getCarried();
                forge.setCarried(ItemStack.EMPTY);
                h.assertTrue(weapon.is(souls == 3 ? ModItems.INFINITY_BLADE : ModItems.GALAXY_SWORD)
                        && buyer.getInventory().countItem(ModItems.CINDER_SHARD.get()) == 60 - souls * 20, "Invalid soul forge");
            }
            h.assertTrue(com.stardew.craft.player.HatShopAchievements.earned(data, 42), "Infinity weapon did not grant achievement");
            buyWearAndReopenHat(h, buyer, ModItems.INFINITY_CROWN.get(), 20000);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = TEMPLATE)
    public static void desertMasksAndGilAssessmentRewardsCanBeWornAndStored(GameTestHelper h) throws ReflectiveOperationException {
        var clock = StardewTimeManager.get();
        int oldDate = clock.getAbsoluteDay(), oldMinute = clock.getCurrentTime();
        var world = com.stardew.craft.festival.FestivalWorldData.get(h.getLevel());
        var storage = h.getLevel().getServer().overworld().getDataStorage();
        var mineData = com.stardew.craft.festival.desert.DesertFestivalMineService.get(h.getLevel());
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var visitor = new FakePlayer(valley.level, new GameProfile(UUID.randomUUID(), "DesertHatter"));
            setDate(clock, 15);
            clock.setCurrentTime(720);
            wearAndReopenHat(h, visitor, eggShopBarter(h, visitor, ModItems.MUMMY_MASK.get(), ModItems.CALICO_EGG.toStack(120)));
            wearAndReopenHat(h, visitor, eggShopBarter(h, visitor, ModItems.DARK_VELVET_BOW.get(), ModItems.CALICO_EGG.toStack(75)));
            var data = PlayerDataManager.getPlayerData(visitor);
            data.addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT);
            storage.set("stardew_festival_world", new com.stardew.craft.festival.FestivalWorldData());
            storage.set("stardew_desert_festival_mine", new com.stardew.craft.festival.desert.DesertFestivalMineService.MineData());
            var festival = com.stardew.craft.festival.FestivalRegistry.get("DesertFestival").orElseThrow();
            var state = com.stardew.craft.festival.FestivalWorldData.get(valley.level);
            state.getOrCreateOverlayState(festival.mapOverlayId()).begin(festival.id(), 1, 0, 15,
                    com.stardew.craft.festival.FestivalMapOverlayPhase.APPLIED);
            state.getOrCreateSession(festival, 1, 0, 15).setPhase(com.stardew.craft.festival.FestivalSessionPhase.OPEN);
            var counter = com.stardew.craft.festival.desert.DesertFestivalMap.tile(21, 8);
            visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            for (int floor = 125; floor <= 240; floor += 5) {
                com.stardew.craft.festival.desert.DesertFestivalMineService.recordFloorReached(visitor, floor - 1, floor, false);
            }
            com.stardew.craft.festival.desert.DesertFestivalMineService.handleMarlonRatingClaim(visitor);
            com.stardew.craft.festival.desert.DesertFestivalMineService.handleMarlonRatingClaim(visitor);
            h.assertTrue(data.hasMailFlag("DF_Gil_Hat") && visitor.getInventory().countItem(ModItems.GILS_HAT.get()) == 1,
                    "Rating 25 did not yield exactly one first Gil hat");
            int slot = visitor.getInventory().findSlotMatchingItem(ModItems.GILS_HAT.toStack());
            wearAndReopenHat(h, visitor, visitor.getInventory().removeItem(slot, 1));
            data.removeMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT);
        } finally {
            storage.set("stardew_festival_world", world);
            storage.set("stardew_desert_festival_mine", mineData);
            setDate(clock, oldDate);
            clock.setCurrentTime(oldMinute);
        }
        h.succeed();
    }

}
