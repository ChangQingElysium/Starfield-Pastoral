package com.stardew.craft.item;

import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.book.BookDefinition;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import com.stardew.craft.item.cosmetic.StardewShirtItem.ShirtCut;
import com.stardew.craft.item.tool.WateringCanItem;
import com.stardew.craft.item.crop.fall.AmaranthItem;
import com.stardew.craft.item.crop.fall.AmaranthSeedItem;
import com.stardew.craft.item.crop.other.AncientFruitItem;
import com.stardew.craft.item.crop.other.AncientFruitSeedItem;
import com.stardew.craft.item.crop.fall.ArtichokeItem;
import com.stardew.craft.item.crop.fall.ArtichokeSeedItem;
import com.stardew.craft.item.crop.fall.BeetItem;
import com.stardew.craft.item.crop.fall.BeetSeedItem;
import com.stardew.craft.item.crop.spring.BlueJazzItem;
import com.stardew.craft.item.crop.spring.BlueJazzSeedItem;
import com.stardew.craft.item.crop.summer.BlueberryItem;
import com.stardew.craft.item.crop.summer.BlueberrySeedItem;
import com.stardew.craft.item.crop.fall.BokChoyItem;
import com.stardew.craft.item.crop.fall.BokChoySeedItem;
import com.stardew.craft.item.crop.fall.BroccoliItem;
import com.stardew.craft.item.crop.fall.BroccoliSeedItem;
import com.stardew.craft.item.crop.spring.CarrotItem;
import com.stardew.craft.item.crop.spring.CarrotSeedItem;
import com.stardew.craft.item.crop.spring.CauliflowerItem;
import com.stardew.craft.item.crop.spring.CauliflowerSeedItem;
import com.stardew.craft.item.crop.other.CoffeeBeanItem;
import com.stardew.craft.item.crop.other.CornItem;
import com.stardew.craft.item.crop.other.CornSeedItem;
import com.stardew.craft.item.crop.fall.CranberryItem;
import com.stardew.craft.item.crop.fall.CranberrySeedItem;
import com.stardew.craft.item.crop.fall.EggplantItem;
import com.stardew.craft.item.crop.fall.EggplantSeedItem;
import com.stardew.craft.item.crop.fall.FairyRoseItem;
import com.stardew.craft.item.crop.fall.FairyRoseSeedItem;
import com.stardew.craft.item.crop.spring.GarlicItem;
import com.stardew.craft.item.crop.spring.GarlicSeedItem;
import com.stardew.craft.item.crop.fall.GrapeItem;
import com.stardew.craft.item.crop.fall.GrapeSeedItem;
import com.stardew.craft.item.crop.spring.GreenBeanItem;
import com.stardew.craft.item.crop.spring.GreenBeanSeedItem;
import com.stardew.craft.item.crop.summer.HopsItem;
import com.stardew.craft.item.crop.summer.HopsSeedItem;
import com.stardew.craft.item.crop.summer.HotPepperItem;
import com.stardew.craft.item.crop.summer.HotPepperSeedItem;
import com.stardew.craft.item.crop.spring.KaleItem;
import com.stardew.craft.item.crop.spring.KaleSeedItem;
import com.stardew.craft.item.crop.summer.MelonItem;
import com.stardew.craft.item.crop.summer.MelonSeedItem;
import com.stardew.craft.item.crop.spring.ParsnipItem;
import com.stardew.craft.item.crop.spring.ParsnipSeedItem;
import com.stardew.craft.item.crop.spring.RiceShootItem;
import com.stardew.craft.item.crop.summer.PoppyItem;
import com.stardew.craft.item.crop.summer.PoppySeedItem;
import com.stardew.craft.item.crop.spring.PotatoItem;
import com.stardew.craft.item.crop.spring.PotatoSeedItem;
import com.stardew.craft.item.crop.winter.PowderMelonItem;
import com.stardew.craft.item.crop.winter.PowderMelonSeedItem;
import com.stardew.craft.item.crop.fall.PumpkinItem;
import com.stardew.craft.item.crop.fall.PumpkinSeedItem;
import com.stardew.craft.item.crop.fall.RareSeedItem;
import com.stardew.craft.item.crop.summer.RadishItem;
import com.stardew.craft.item.crop.summer.RadishSeedItem;
import com.stardew.craft.item.crop.summer.RedCabbageItem;
import com.stardew.craft.item.crop.summer.RedCabbageSeedItem;
import com.stardew.craft.item.crop.spring.RhubarbItem;
import com.stardew.craft.item.crop.spring.RhubarbSeedItem;
import com.stardew.craft.item.crop.summer.StarfruitItem;
import com.stardew.craft.item.crop.summer.StarfruitSeedItem;
import com.stardew.craft.item.crop.spring.StrawberryItem;
import com.stardew.craft.item.crop.spring.StrawberrySeedItem;
import com.stardew.craft.item.crop.fall.SweetGemBerryItem;
import com.stardew.craft.item.crop.summer.SummerSpangleItem;
import com.stardew.craft.item.crop.summer.SummerSpangleSeedItem;
import com.stardew.craft.item.crop.summer.SummerSquashItem;
import com.stardew.craft.item.crop.summer.SummerSquashSeedItem;
import com.stardew.craft.item.crop.other.SunflowerItem;
import com.stardew.craft.item.crop.other.SunflowerSeedItem;
import com.stardew.craft.item.crop.summer.TomatoItem;
import com.stardew.craft.item.crop.summer.TomatoSeedItem;
import com.stardew.craft.item.crop.spring.TulipItem;
import com.stardew.craft.item.crop.spring.TulipSeedItem;
import com.stardew.craft.item.crop.other.WheatItem;
import com.stardew.craft.item.crop.other.WheatSeedItem;
import com.stardew.craft.item.crop.fall.YamItem;
import com.stardew.craft.item.crop.fall.YamSeedItem;
import com.stardew.craft.item.artisan.ArtisanDrinkItem;
import com.stardew.craft.item.artisan.DriedMushroomsItem;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreserveType;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.artisan.SmokedFishItem;
import com.stardew.craft.item.cooking.CookingDishItem;
import com.stardew.craft.item.cooking.CookingDishRegistrar;
import com.stardew.craft.item.cooking.DesertFestivalCookDishRegistrar;
import com.stardew.craft.item.misc.GalaxySoulItem;
import com.stardew.craft.item.misc.GoldenPumpkinItem;
import com.stardew.craft.item.misc.IridiumMilkItem;
import com.stardew.craft.item.misc.LuckyPurpleShortsItem;
import com.stardew.craft.item.misc.LifeElixirItem;
import com.stardew.craft.item.misc.MagicRockCandyItem;
import com.stardew.craft.item.misc.AuctionPaddleItem;
import com.stardew.craft.item.misc.MoneyContractItem;
import com.stardew.craft.item.misc.StardropItem;
import com.stardew.craft.item.misc.StardropTeaItem;
import com.stardew.craft.item.tool.AutoFeedTroughUpgraderItem;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.PaintbrushItem;
import com.stardew.craft.item.tool.PointPlanWandItem;
import com.stardew.craft.item.tool.RouteEditorWandItem;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.item.tool.StardewAxeItem;
import com.stardew.craft.item.tool.StardewPickaxeItem;
import com.stardew.craft.tree.fruit.FruitTreeType;
// 楸肩被 - 娌虫祦
import com.stardew.craft.item.fish.river.*;
// 楸肩被 - 婀栨硦
import com.stardew.craft.item.fish.lake.*;
// 楸肩被 - 娴锋磱
import com.stardew.craft.item.fish.ocean.*;
// 楸肩被 - 鐗规畩浣嶇疆
import com.stardew.craft.item.fish.special.*;
// 楸肩被 - 浼犺
import com.stardew.craft.item.fish.legendary.*;
// 楸肩被 - 锜圭
import com.stardew.craft.item.fish.crabpot.*;
// 楸肩被 - 鏉傞」
import com.stardew.craft.item.fish.misc.*;
// 鍨冨溇
import com.stardew.craft.item.fishing.trash.TrashItem;
import com.stardew.craft.item.fishing.trash.JojaColaItem;
import com.stardew.craft.item.tree.TreeSeedItem;
import com.stardew.craft.item.block.WaterLanternItem;
import com.stardew.craft.item.block.ShadowFootprintBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Tiers;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredItem;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 鐗╁搧娉ㄥ唽绠＄悊鍣?
 */
@SuppressWarnings("null")
public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StardewCraft.MODID);

    public static final DeferredItem<Item> BACKPACK_UPGRADE = ITEMS.register("backpack_upgrade",
            () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<LegacyMapFixtureItem> LEGACY_MAP_FIXTURE =
            ITEMS.register("legacy_map_fixture", LegacyMapFixtureItem::new);
    static {
        for (String path : LegacyMapFixtureItem.blockPaths()) {
            ITEMS.addAlias(new net.minecraft.resources.ResourceLocation("stardewcraft", path),
                    LEGACY_MAP_FIXTURE.getId());
        }
    }
    public static final java.util.Map<String, DeferredItem<Item>> GINGER_ISLAND =
            com.stardew.craft.gingerisland.GingerIslandBlocks.registerItems(ITEMS);
    public static final DeferredItem<Item> GOURMAND_PLACER = ITEMS.register("gourmand_placer",
            () -> new com.stardew.craft.gingerisland.GourmandPlacementItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> BUTTERFLY_POWDER = ITEMS.register("butterfly_powder",
            () -> new ButterflyPowderItem(new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PET_BOWL_WOOD = ITEMS.register("pet_bowl_wood", () -> new StardewBlockItem(ModBlocks.PET_BOWL_WOOD.get(), "stardewcraft.type.utility", -1, new Item.Properties()));
    public static final DeferredItem<Item> PET_BOWL_STONE = ITEMS.register("pet_bowl_stone", () -> new StardewBlockItem(ModBlocks.PET_BOWL_STONE.get(), "stardewcraft.type.utility", -1, new Item.Properties()));
    public static final DeferredItem<Item> PET_BOWL_HAY = ITEMS.register("pet_bowl_hay", () -> new StardewBlockItem(ModBlocks.PET_BOWL_HAY.get(), "stardewcraft.type.utility", -1, new Item.Properties()));
    public static final DeferredItem<Item> PET_BOWL_WOOD_MOVE = ITEMS.register("pet_bowl_wood_move", () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.pet.PetBowlBuildings.family("wood"), new Item.Properties()));
    public static final DeferredItem<Item> PET_BOWL_STONE_MOVE = ITEMS.register("pet_bowl_stone_move", () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.pet.PetBowlBuildings.family("stone"), new Item.Properties()));
    public static final DeferredItem<Item> PET_BOWL_HAY_MOVE = ITEMS.register("pet_bowl_hay_move", () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.pet.PetBowlBuildings.family("hay"), new Item.Properties()));
    public static final java.util.Map<String, DeferredItem<Item>> SURFACE_FLOORS =
            com.stardew.craft.floor.SurfaceFloorItem.registerAll(ITEMS);
    public static final java.util.Map<String, DeferredItem<Item>> NATURAL_DECOR =
            com.stardew.craft.block.decor.NaturalDecorRegistry.items(ITEMS);
        public static final DeferredItem<Item> PLAYGROUND_SAND = ITEMS.register("playground_sand",
                        () -> new StardewBlockItem(ModBlocks.PLAYGROUND_SAND.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COMMUNITY_CENTER_CLOCK = ITEMS.register("community_center_clock",
                        () -> new StardewBlockItem(ModBlocks.COMMUNITY_CENTER_CLOCK.get(), "stardewcraft.type.building", -1, new Item.Properties()));
        public static final DeferredItem<Item> BIRD_SPRING_RIDER = ITEMS.register("bird_spring_rider",
                        () -> new StardewBlockItem(ModBlocks.BIRD_SPRING_RIDER.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ASPHALT_ROAD = ITEMS.register("asphalt_road",
                        () -> new StardewBlockItem(ModBlocks.ASPHALT_ROAD.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ROAD_DASH = ITEMS.register("road_dash",
                        () -> new StardewBlockItem(ModBlocks.ROAD_DASH.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ROAD_DOUBLE_LINE = ITEMS.register("road_double_line",
                        () -> new StardewBlockItem(ModBlocks.ROAD_DOUBLE_LINE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRASS_BLOCK = ITEMS.register("grass_block",
                        () -> new StardewBlockItem(ModBlocks.GRASS_BLOCK.get(), "stardewcraft.type.natural_ground", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DIRT = ITEMS.register("dirt",
                        () -> new StardewBlockItem(ModBlocks.DIRT.get(), "stardewcraft.type.natural_ground", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HARD_SOIL = ITEMS.register("hard_soil",
                        () -> new StardewBlockItem(ModBlocks.HARD_SOIL.get(), "stardewcraft.type.natural_ground", -1, "stardewcraft.hard_soil.description", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> INFERTILE_FARMLAND = ITEMS.register("infertile_farmland",
                        () -> new StardewBlockItem(ModBlocks.INFERTILE_FARMLAND.get(), "stardewcraft.type.natural_ground", -1, "stardewcraft.hard_soil.description", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SAND = ITEMS.register("sand",
                        () -> new StardewBlockItem(ModBlocks.SAND.get(), "stardewcraft.type.natural_ground", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SANDY_FARMLAND = ITEMS.register("sandy_farmland",
                        () -> new StardewBlockItem(ModBlocks.SANDY_FARMLAND.get(), "stardewcraft.type.natural_ground", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FARMLAND = ITEMS.register("farmland",
                        () -> new StardewBlockItem(ModBlocks.FARMLAND.get(), "stardewcraft.type.natural_ground", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LEANING_SHOVEL = ITEMS.register("leaning_shovel",
                        () -> new StardewBlockItem(ModBlocks.LEANING_SHOVEL.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OLD_PLANK = ITEMS.register("old_plank",
                        () -> new StardewBlockItem(ModBlocks.OLD_PLANK.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ROAD_SIGN = ITEMS.register("road_sign",
                        () -> new StardewBlockItem(ModBlocks.ROAD_SIGN.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RURAL_FENCE = ITEMS.register("rural_fence",
                        () -> new StardewBlockItem(ModBlocks.RURAL_FENCE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WOOD_FENCE = ITEMS.register("wood_fence",
                        () -> new StardewBlockItem(ModBlocks.WOOD_FENCE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HARDWOOD_FENCE = ITEMS.register("hardwood_fence",
                        () -> new StardewBlockItem(ModBlocks.HARDWOOD_FENCE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STONE_FENCE = ITEMS.register("stone_fence",
                        () -> new StardewBlockItem(ModBlocks.STONE_FENCE.get(), "stardewcraft.type.building", 2,
                                        "item.stardewcraft.stone_fence.desc",
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IRON_FENCE = ITEMS.register("iron_fence",
                        () -> new StardewBlockItem(ModBlocks.IRON_FENCE.get(), "stardewcraft.type.building", 6,
                                "item.stardewcraft.iron_fence.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FARM_GATE = ITEMS.register("farm_gate",
                        () -> new StardewBlockItem(ModBlocks.FARM_GATE.get(), "stardewcraft.type.building", 4,
                                "item.stardewcraft.farm_gate.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GARDEN_PLANTER = ITEMS.register("garden_planter",
                        () -> new StardewBlockItem(ModBlocks.GARDEN_PLANTER.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<net.minecraft.world.item.BlockItem> DESERT_CACTUS =
                ITEMS.register("desert_cactus", () -> new StardewBlockItem(ModBlocks.DESERT_CACTUS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> BLUE_FLOWERPOT = ITEMS.register("blue_flowerpot",
                        () -> new StardewBlockItem(ModBlocks.BLUE_FLOWERPOT.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PLAYGROUND_SLIDE = ITEMS.register("playground_slide",
                        () -> new StardewBlockItem(ModBlocks.PLAYGROUND_SLIDE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CLIMBING_FRAME = ITEMS.register("climbing_frame",
                        () -> new StardewBlockItem(ModBlocks.CLIMBING_FRAME.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ICE_CREAM_STAND = ITEMS.register("ice_cream_stand",
                        () -> new StardewBlockItem(ModBlocks.ICE_CREAM_STAND.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PLAZA_DISPLAY = ITEMS.register("plaza_display",
                        () -> new StardewBlockItem(ModBlocks.PLAZA_DISPLAY.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLACKSMITH_VENTILATOR = ITEMS.register("blacksmith_ventilator",
                        () -> new StardewBlockItem(ModBlocks.BLACKSMITH_VENTILATOR.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BUS = ITEMS.register("bus",
                        () -> new StardewBlockItem(ModBlocks.BUS.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DOUBLE_SWING = ITEMS.register("double_swing",
                        () -> new StardewBlockItem(ModBlocks.DOUBLE_SWING.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PARK_FOUNTAIN = ITEMS.register("park_fountain",
                        () -> new StardewBlockItem(ModBlocks.PARK_FOUNTAIN.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BIRD_HOUSE = ITEMS.register("bird_house",
                        () -> new StardewBlockItem(ModBlocks.BIRD_HOUSE.get(), "stardewcraft.type.furniture", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOOD_PET_BOWL = ITEMS.register("food_pet_bowl",
                        () -> new StardewBlockItem(ModBlocks.FOOD_PET_BOWL.get(), "stardewcraft.type.furniture", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WATER_PET_BOWL = ITEMS.register("water_pet_bowl",
                        () -> new StardewBlockItem(ModBlocks.WATER_PET_BOWL.get(), "stardewcraft.type.furniture", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CAT_TREE = ITEMS.register("cat_tree",
                        () -> new StardewBlockItem(ModBlocks.CAT_TREE.get(), "stardewcraft.type.furniture", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DOG_HOUSE = ITEMS.register("dog_house",
                        () -> new StardewBlockItem(ModBlocks.DOG_HOUSE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OLD_TIRE = ITEMS.register("old_tire",
                        () -> new StardewBlockItem(ModBlocks.OLD_TIRE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MANHOLE = ITEMS.register("manhole",
                        () -> new StardewBlockItem(ModBlocks.MANHOLE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TALL_GRAVESTONE = ITEMS.register("tall_gravestone",
                        () -> new StardewBlockItem(ModBlocks.TALL_GRAVESTONE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHORT_GRAVESTONE = ITEMS.register("short_gravestone",
                        () -> new StardewBlockItem(ModBlocks.SHORT_GRAVESTONE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OUTDOOR_TABLE = ITEMS.register("outdoor_table",
                        () -> new StardewBlockItem(ModBlocks.OUTDOOR_TABLE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PARK_BENCH = ITEMS.register("park_bench",
                        () -> new StardewBlockItem(ModBlocks.PARK_BENCH.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COMMUNITY_FISH_TANK = ITEMS.register("community_fish_tank",
            () -> new StardewBlockItem(ModBlocks.COMMUNITY_FISH_TANK.get(), "stardewcraft.type.furniture", -1,
                "block.stardewcraft.community_fish_tank.desc", new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> MODERN_FISH_TANK = ITEMS.register("modern_fish_tank",
                        () -> new StardewBlockItem(ModBlocks.MODERN_FISH_TANK.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.modern_fish_tank.description", new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> JUNGLE_FISH_TANK = ITEMS.register("jungle_fish_tank",
                        () -> new StardewBlockItem(ModBlocks.JUNGLE_FISH_TANK.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.jungle_fish_tank.description", new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> SMALL_FISH_TANK = ITEMS.register("small_fish_tank",
                        () -> new StardewBlockItem(ModBlocks.SMALL_FISH_TANK.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.small_fish_tank.description", new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> LARGE_FISH_TANK = ITEMS.register("large_fish_tank",
                        () -> new StardewBlockItem(ModBlocks.LARGE_FISH_TANK.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.aquarium.description", new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> EXOTIC_DOUBLE_BED = ITEMS.register("exotic_double_bed",
                        () -> new StardewBlockItem(ModBlocks.EXOTIC_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> TROPICAL_SINGLE_BED = ITEMS.register("tropical_single_bed",
                        () -> new com.stardew.craft.gingerisland.GingerIslandDecorBlockItem(ModBlocks.TROPICAL_SINGLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> MIDNIGHT_BEACH_BED = ITEMS.register("midnight_beach_bed",
                        () -> new StardewBlockItem(ModBlocks.MIDNIGHT_BEACH_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> MIDNIGHT_BEACH_DOUBLE_BED = ITEMS.register("midnight_beach_double_bed",
                        () -> new StardewBlockItem(ModBlocks.MIDNIGHT_BEACH_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> BLUE_PINSTRIPE_BED = ITEMS.register("blue_pinstripe_bed",
                        () -> new StardewBlockItem(ModBlocks.BLUE_PINSTRIPE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> BLUE_PINSTRIPE_DOUBLE_BED = ITEMS.register("blue_pinstripe_double_bed",
                        () -> new StardewBlockItem(ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> DELUXE_RED_DOUBLE_BED = ITEMS.register("deluxe_red_double_bed",
                        () -> new StardewBlockItem(ModBlocks.DELUXE_RED_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> BIRCH_DOUBLE_BED = ITEMS.register("birch_double_bed",
                        () -> new StardewBlockItem(ModBlocks.BIRCH_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> FISHER_DOUBLE_BED = ITEMS.register("fisher_double_bed",
                        () -> new StardewBlockItem(ModBlocks.FISHER_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> WIZARD_BED = ITEMS.register("wizard_bed",
                        () -> new StardewBlockItem(ModBlocks.WIZARD_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> RETRO_BED = ITEMS.register("retro_bed",
                        () -> new StardewBlockItem(ModBlocks.RETRO_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> JUNIMO_BED = ITEMS.register("junimo_bed",
                        () -> new StardewBlockItem(ModBlocks.JUNIMO_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> JOJA_BED = ITEMS.register("joja_bed",
                        () -> new StardewBlockItem(ModBlocks.JOJA_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> WILD_DOUBLE_BED = ITEMS.register("wild_double_bed",
                        () -> new StardewBlockItem(ModBlocks.WILD_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> MODERN_DOUBLE_BED = ITEMS.register("modern_double_bed",
                        () -> new StardewBlockItem(ModBlocks.MODERN_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1,
                                new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> AQUATIC_SANCTUARY = ITEMS.register("aquatic_sanctuary",
                        () -> new StardewBlockItem(ModBlocks.AQUATIC_SANCTUARY.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.aquatic_sanctuary.description", new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> DELUXE_FISH_TANK = ITEMS.register("deluxe_fish_tank",
                        () -> new StardewBlockItem(ModBlocks.DELUXE_FISH_TANK.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.deluxe_fish_tank.description", new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> FISH_MARKET_CRATE = ITEMS.register("fish_market_crate",
                        () -> new StardewBlockItem(ModBlocks.FISH_MARKET_CRATE.get(), "stardewcraft.type.furniture", -1,
                                "stardewcraft.fish_market_crate.description", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BOBBER_STYLE_MACHINE = ITEMS.register("bobber_style_machine",
                        () -> new StardewBlockItem(ModBlocks.BOBBER_STYLE_MACHINE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TICKET_MACHINE = ITEMS.register("ticket_machine",
                        () -> new StardewBlockItem(ModBlocks.TICKET_MACHINE.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRASS_SLAB = ITEMS.register("grass_slab",
                        () -> new StardewBlockItem(ModBlocks.GRASS_SLAB.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRASS_STAIRS = ITEMS.register("grass_stairs",
                        () -> new StardewBlockItem(ModBlocks.GRASS_STAIRS.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DARK_GRASS_SLAB = ITEMS.register("dark_grass_slab",
                        () -> new StardewBlockItem(ModBlocks.DARK_GRASS_SLAB.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DARK_GRASS_STAIRS = ITEMS.register("dark_grass_stairs",
                        () -> new StardewBlockItem(ModBlocks.DARK_GRASS_STAIRS.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DIRT_SLAB = ITEMS.register("dirt_slab",
                        () -> new StardewBlockItem(ModBlocks.DIRT_SLAB.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DIRT_STAIRS = ITEMS.register("dirt_stairs",
                        () -> new StardewBlockItem(ModBlocks.DIRT_STAIRS.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SAND_SLAB = ITEMS.register("sand_slab",
                        () -> new StardewBlockItem(ModBlocks.SAND_SLAB.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SAND_STAIRS = ITEMS.register("sand_stairs",
                        () -> new StardewBlockItem(ModBlocks.SAND_STAIRS.get(), "stardewcraft.type.natural_ground", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CLIFF_SLAB = ITEMS.register("cliff_slab",
                        () -> new StardewBlockItem(ModBlocks.CLIFF_SLAB.get(), "stardewcraft.type.natural_rock", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CLIFF_STAIRS = ITEMS.register("cliff_stairs",
                        () -> new StardewBlockItem(ModBlocks.CLIFF_STAIRS.get(), "stardewcraft.type.natural_rock", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CLIFF = ITEMS.register("cliff",
                        () -> new StardewBlockItem(ModBlocks.CLIFF.get(), "stardewcraft.type.natural_rock", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TOWN_PAVING = ITEMS.register("town_paving",
                        () -> new StardewBlockItem(ModBlocks.TOWN_PAVING.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PALE_PAVING = ITEMS.register("pale_paving",
                        () -> new StardewBlockItem(ModBlocks.PALE_PAVING.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TOWN_PAVING_STAIRS = ITEMS.register("town_paving_stairs",
                        () -> new StardewBlockItem(ModBlocks.TOWN_PAVING_STAIRS.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PLAZA_RED_BRICKS = ITEMS.register("plaza_red_bricks",
                        () -> new StardewBlockItem(ModBlocks.PLAZA_RED_BRICKS.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OCHRE_BRICKS = ITEMS.register("ochre_bricks",
                        () -> new StardewBlockItem(ModBlocks.OCHRE_BRICKS.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DARK_GRASS_BLOCK = ITEMS.register("dark_grass_block",
                        () -> new StardewBlockItem(ModBlocks.DARK_GRASS_BLOCK.get(), "stardewcraft.type.natural_ground", -1,
                                        new Item.Properties().stacksTo(999)));

        public static final java.util.Map<String, DeferredItem<Item>> COOKING_DISHES = CookingDishRegistrar.registerAll(ITEMS);
        public static final java.util.Map<String, DeferredItem<Item>> DESERT_FESTIVAL_COOK_DISHES = DesertFestivalCookDishRegistrar.registerAll(ITEMS);
                public static final java.util.Map<String, DeferredItem<Item>> VANILLA_CATEGORY_ITEMS = VanillaCategoryItemRegistrar.registerAll(ITEMS);
        public static final DeferredItem<Item> DRAGON_TOOTH = VANILLA_CATEGORY_ITEMS.get("dragon_tooth");
        public static final DeferredItem<Item> RICE = VANILLA_CATEGORY_ITEMS.get("rice");
        public static final DeferredItem<Item> UNMILLED_RICE = VANILLA_CATEGORY_ITEMS.get("unmilled_rice");
        public static final DeferredItem<Item> RICE_SHOOT = ITEMS.register("rice_shoot",
                        () -> new RiceShootItem(new Item.Properties().stacksTo(999)));

        private static Item.Properties blockItemProps() {
                return new Item.Properties().stacksTo(999);
        }

        private static DeferredItem<Item> blockItem(String name, DeferredBlock<?> block) {
                return blockItem(name, block, "stardewcraft.type.building");
        }

        private static DeferredItem<Item> blockItem(String name, DeferredBlock<?> block, String typeKey) {
                return ITEMS.register(name, () -> new StardewBlockItem(block.get(), typeKey, -1, blockItemProps()));
        }

        private static java.util.Map<String, DeferredItem<Item>> blockItems(java.util.Map<String, ? extends DeferredBlock<?>> blocks) {
                java.util.LinkedHashMap<String, DeferredItem<Item>> items = new java.util.LinkedHashMap<>();
                for (java.util.Map.Entry<String, ? extends DeferredBlock<?>> entry : blocks.entrySet()) {
                        items.put(entry.getKey(), blockItem(entry.getKey(), entry.getValue()));
                }
                return java.util.Collections.unmodifiableMap(items);
        }

        private static java.util.Map<String, DeferredItem<Item>> registerWallpaperStyleItems() {
                java.util.LinkedHashMap<String, DeferredItem<Item>> items = new java.util.LinkedHashMap<>();
                for (java.util.Map.Entry<String, ? extends DeferredBlock<?>> entry : ModBlocks.WALLPAPER_STYLES.entrySet()) {
                        String styleId = entry.getKey();
                        if ("0".equals(styleId)) {
                                continue;
                        }
                        items.put(styleId, ITEMS.register(com.stardew.craft.deco.WallpaperStyles.registryPath(styleId),
                                        () -> new WallpaperBlockItem(entry.getValue().get(), "stardewcraft.type.hidden",
                                                        new Item.Properties().stacksTo(999))));
                }
                return java.util.Collections.unmodifiableMap(items);
        }


        private static java.util.Map<String, DeferredItem<Item>> registerBooks() {
                java.util.LinkedHashMap<String, DeferredItem<Item>> books = new java.util.LinkedHashMap<>();
                for (BookDefinition definition : BookDefinition.all()) {
                        books.put(definition.registryName(), ITEMS.register(definition.registryName(),
                                        () -> new StardewBookItem(definition, new Item.Properties().stacksTo(999))));
                }
                return java.util.Collections.unmodifiableMap(books);
        }

        public static final java.util.Map<String, DeferredItem<Item>> BOOKS = registerBooks();
        public static final DeferredItem<Item> SKILL_BOOK_0 = BOOKS.get("skill_book_0");
        public static final DeferredItem<Item> SKILL_BOOK_1 = BOOKS.get("skill_book_1");
        public static final DeferredItem<Item> SKILL_BOOK_2 = BOOKS.get("skill_book_2");
        public static final DeferredItem<Item> SKILL_BOOK_3 = BOOKS.get("skill_book_3");
        public static final DeferredItem<Item> SKILL_BOOK_4 = BOOKS.get("skill_book_4");
        public static final DeferredItem<Item> PURPLE_BOOK = BOOKS.get("purple_book");
        public static final DeferredItem<Item> BOOK_ANIMAL_CATALOGUE = BOOKS.get("book_animal_catalogue");
        public static final DeferredItem<Item> BOOK_ARTIFACT = BOOKS.get("book_artifact");
        public static final DeferredItem<Item> BOOK_BOMBS = BOOKS.get("book_bombs");
        public static final DeferredItem<Item> BOOK_CRABBING = BOOKS.get("book_crabbing");
        public static final DeferredItem<Item> BOOK_DEFENSE = BOOKS.get("book_defense");
        public static final DeferredItem<Item> BOOK_DIAMONDS = BOOKS.get("book_diamonds");
        public static final DeferredItem<Item> BOOK_FRIENDSHIP = BOOKS.get("book_friendship");
        public static final DeferredItem<Item> BOOK_GRASS = BOOKS.get("book_grass");
        public static final DeferredItem<Item> BOOK_HORSE = BOOKS.get("book_horse");
        public static final DeferredItem<Item> BOOK_MARLON = BOOKS.get("book_marlon");
        public static final DeferredItem<Item> BOOK_MYSTERY = BOOKS.get("book_mystery");
        public static final DeferredItem<Item> BOOK_QUEEN_OF_SAUCE = BOOKS.get("book_queen_of_sauce");
        public static final DeferredItem<Item> BOOK_ROE = BOOKS.get("book_roe");
        public static final DeferredItem<Item> BOOK_SPEED = BOOKS.get("book_speed");
        public static final DeferredItem<Item> BOOK_SPEED2 = BOOKS.get("book_speed2");
        public static final DeferredItem<Item> BOOK_TRASH = BOOKS.get("book_trash");
        public static final DeferredItem<Item> BOOK_VOID = BOOKS.get("book_void");
        public static final DeferredItem<Item> BOOK_WILD_SEEDS = BOOKS.get("book_wild_seeds");
        public static final DeferredItem<Item> BOOK_WOODCUTTING = BOOKS.get("book_woodcutting");

        // 閲庤崏鏂瑰潡鐗╁搧锛氫富鍏ュ彛浣跨敤缁熶竴 wild_weeds銆?
        // 鏃?seasonal id 淇濈暀涓哄吋瀹瑰埆鍚嶏紙閬垮厤宸叉湁瀛樻。/鐗╁搧涓㈠け锛夈€?
        public static final DeferredItem<Item> SUPPLY_CRATE = ITEMS.register("supply_crate",
                () -> new WaterLanternItem(ModBlocks.SUPPLY_CRATE.get(), "stardewcraft.type.natural_aquatic", -1,
                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FARM_TWIG = blockItem("farm_twig", ModBlocks.FARM_TWIG, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> WILD_WEEDS = blockItem("wild_weeds", ModBlocks.WILD_WEEDS, "stardewcraft.type.natural_grass");
        static {
            for (String season : java.util.List.of("spring", "summer", "fall", "winter")) {
                int variants = season.equals("winter") ? 1 : 3;
                for (int variant = 0; variant < variants; variant++) {
                    var old = new net.minecraft.resources.ResourceLocation(
                            "stardewcraft", "wild_weeds_" + season + "_" + variant);
                    ITEMS.addAlias(old, WILD_WEEDS.getId());
                }
            }
        }

        public static final DeferredItem<Item> SMALL_BUSH = blockItem("small_bush", ModBlocks.SMALL_BUSH, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> BERRY_BUSH = blockItem("berry_bush", ModBlocks.BERRY_BUSH, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> SHADOW_FOOTPRINT = ITEMS.register("shadow_footprint",
                        () -> new ShadowFootprintBlockItem(ModBlocks.SHADOW_FOOTPRINT.get(), blockItemProps()));

        // 农场洞穴：蘑菇培养盆（无 CreativeTab 入口，按设计不可获取）
        public static final DeferredItem<Item> MUSHROOM_BOX = blockItem("mushroom_box", ModBlocks.MUSHROOM_BOX, "stardewcraft.type.utility");

        public static final DeferredItem<Item> LARGE_STUMP = blockItem("large_stump", ModBlocks.LARGE_STUMP, "stardewcraft.type.resource");
        public static final DeferredItem<Item> HOLLOW_LOG = blockItem("hollow_log", ModBlocks.HOLLOW_LOG, "stardewcraft.type.resource");
        public static final DeferredItem<Item> LARGE_BOULDER = blockItem("large_boulder", ModBlocks.LARGE_BOULDER, "stardewcraft.type.natural_rock");

        // 鏂瑰潡鐗╁搧锛堥噹鐢熸爲锛氭鏍戝師鍨嬶級
        // 鐭夸簳
        public static final DeferredItem<Item> MINE_BARRIER = blockItem("mine_barrier", ModBlocks.MINE_BARRIER);
        public static final DeferredItem<Item> MINE_BARREL = blockItem("mine_barrel", ModBlocks.MINE_BARREL);
        public static final DeferredItem<Item> MINE_CRATE = blockItem("mine_crate", ModBlocks.MINE_CRATE);
        public static final DeferredItem<Item> MINE_COAL_BACKPACK = ITEMS.register("mine_coal_backpack",
                        () -> new StardewBlockItem(ModBlocks.MINE_COAL_BACKPACK.get(), "stardewcraft.type.building", -1,
                                        blockItemProps()));

        public static final DeferredItem<Item> SKULL_SHRINE_WALL = ITEMS.register("skull_shrine_wall",
                        () -> new StardewBlockItem(ModBlocks.SKULL_SHRINE_WALL.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> SKULL_SHRINE_ALTAR = ITEMS.register("skull_shrine_altar",
                        () -> new StardewBlockItem(ModBlocks.SKULL_SHRINE_ALTAR.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> SKULL_CAVERN_DOOR = ITEMS.register("skull_cavern_door",
                        () -> new StardewBlockItem(ModBlocks.SKULL_CAVERN_DOOR.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> SKULL_WALL_BRAZIER = ITEMS.register("skull_wall_brazier",
                        () -> new StardewBlockItem(ModBlocks.SKULL_WALL_BRAZIER.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> SKULL_STALAGMITE = ITEMS.register("skull_stalagmite",
                        () -> new StardewBlockItem(ModBlocks.SKULL_STALAGMITE.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_SERPENT_PILLAR = ITEMS.register("mine_serpent_pillar",
                        () -> new StardewBlockItem(ModBlocks.MINE_SERPENT_PILLAR.get(), "stardewcraft.type.building", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_SPIRAL_COLUMN = ITEMS.register("mine_spiral_column",
                        () -> new StardewBlockItem(ModBlocks.MINE_SPIRAL_COLUMN.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_DESERT_WALL_RELIEF = ITEMS.register("mine_desert_wall_relief",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_WALL_RELIEF.get(), "stardewcraft.type.building", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_CHEST = ITEMS.register("mine_chest",
                        () -> new StardewBlockItem(ModBlocks.MINE_CHEST.get(), "stardewcraft.type.building", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_IRON_WINDOW = blockItem("mine_iron_window", ModBlocks.MINE_IRON_WINDOW);

        public static final DeferredItem<Item> MINE_TIMBER_SUPPORT = ITEMS.register("mine_timber_support",
                        () -> new StardewBlockItem(ModBlocks.MINE_TIMBER_SUPPORT.get(), "stardewcraft.type.building", -1,
                                        blockItemProps()));
        public static final DeferredItem<Item> MINE_BLOCKED_ENTRY = ITEMS.register("mine_blocked_entry",
                        () -> new StardewBlockItem(ModBlocks.MINE_BLOCKED_ENTRY.get(), "stardewcraft.type.building", -1,
                                        blockItemProps()));
        public static final DeferredItem<Item> GREEN_PANEL_DOOR = ITEMS.register("green_panel_door",
                        () -> new StardewBlockItem(ModBlocks.GREEN_PANEL_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RED_GLASS_DOOR = ITEMS.register("red_glass_door",
                        () -> new StardewBlockItem(ModBlocks.RED_GLASS_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_GLASS_DOOR = ITEMS.register("shop_glass_door",
                        () -> new StardewBlockItem(ModBlocks.SHOP_GLASS_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OWL_PENDANT = ITEMS.register("owl_pendant",
                        () -> new StardewBlockItem(ModBlocks.OWL_PENDANT.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HANGING_BASKET = ITEMS.register("hanging_basket",
                        () -> new StardewBlockItem(ModBlocks.HANGING_BASKET.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PALE_BLUE_WINDOW_GLASS = ITEMS.register("pale_blue_window_glass",
                        () -> new StardewBlockItem(ModBlocks.PALE_BLUE_WINDOW_GLASS.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PALE_CYAN_PLASTER = ITEMS.register("pale_cyan_plaster",
                        () -> new StardewBlockItem(ModBlocks.PALE_CYAN_PLASTER.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TEAL_PAINTED_TIMBER = ITEMS.register("teal_painted_timber",
                        () -> new StardewBlockItem(ModBlocks.TEAL_PAINTED_TIMBER.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLUE_GLASS_DOOR = ITEMS.register("blue_glass_door",
                        () -> new StardewBlockItem(ModBlocks.BLUE_GLASS_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRAY_METAL_SIDING = ITEMS.register("gray_metal_siding",
                        () -> new StardewBlockItem(ModBlocks.GRAY_METAL_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_WAREHOUSE_SIDING = ITEMS.register("joja_warehouse_siding",
                        () -> new StardewBlockItem(ModBlocks.JOJA_WAREHOUSE_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_MART_WALL = ITEMS.register("joja_mart_wall",
                        () -> new StardewBlockItem(ModBlocks.JOJA_MART_WALL.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VIOLET_ASHLAR = ITEMS.register("violet_ashlar",
                        () -> new StardewBlockItem(ModBlocks.VIOLET_ASHLAR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VIOLET_COPING = ITEMS.register("violet_coping",
                        () -> new StardewBlockItem(ModBlocks.VIOLET_COPING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VIOLET_COPING_SLAB = ITEMS.register("violet_coping_slab",
                        () -> new StardewBlockItem(ModBlocks.VIOLET_COPING_SLAB.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VIOLET_COURSE = ITEMS.register("violet_course",
                        () -> new StardewBlockItem(ModBlocks.VIOLET_COURSE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VIOLET_PAVING = ITEMS.register("violet_paving",
                        () -> new StardewBlockItem(ModBlocks.VIOLET_PAVING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRAY_BROWN_BRICKS = ITEMS.register("gray_brown_bricks",
                        () -> new StardewBlockItem(ModBlocks.GRAY_BROWN_BRICKS.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CHESTNUT_ROOF_TILES = ITEMS.register("chestnut_roof_tiles",
                        () -> new StardewBlockItem(ModBlocks.CHESTNUT_ROOF_TILES.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOREST_GREEN_SIDING = ITEMS.register("forest_green_siding",
                        () -> new StardewBlockItem(ModBlocks.FOREST_GREEN_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLACKSMITH_DOOR = ITEMS.register("blacksmith_door",
                        () -> new StardewBlockItem(ModBlocks.BLACKSMITH_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PURPLE_PANEL_DOOR = ITEMS.register("purple_panel_door",
                        () -> new StardewBlockItem(ModBlocks.PURPLE_PANEL_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LIBRARY_BOOK_SIGN = ITEMS.register("library_book_sign",
                        () -> new StardewBlockItem(ModBlocks.LIBRARY_BOOK_SIGN.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_MAGNIFYING_GLASS = ITEMS.register("wall_magnifying_glass",
                        () -> new StardewBlockItem(ModBlocks.WALL_MAGNIFYING_GLASS.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TIMBER_AWNING = ITEMS.register("timber_awning",
                        () -> new StardewBlockItem(ModBlocks.TIMBER_AWNING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CREAM_SIDING = ITEMS.register("cream_siding",
                        () -> new StardewBlockItem(ModBlocks.CREAM_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> OLD_COMMUNITY_CENTER_SIDING = ITEMS.register("old_community_center_siding",
                        () -> new StardewBlockItem(ModBlocks.OLD_COMMUNITY_CENTER_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LAVENDER_SIDING = ITEMS.register("lavender_siding",
                        () -> new StardewBlockItem(ModBlocks.LAVENDER_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TERRACOTTA_ROOF_TILES = ITEMS.register("terracotta_roof_tiles",
                        () -> new StardewBlockItem(ModBlocks.TERRACOTTA_ROOF_TILES.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DARK_BROWN_ROOF_TILES = ITEMS.register("dark_brown_roof_tiles",
                        () -> new StardewBlockItem(ModBlocks.DARK_BROWN_ROOF_TILES.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IVORY_SIDING = ITEMS.register("ivory_siding",
                        () -> new StardewBlockItem(ModBlocks.IVORY_SIDING.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BROWN_GLASS_DOOR = ITEMS.register("brown_glass_door",
                        () -> new StardewBlockItem(ModBlocks.BROWN_GLASS_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> RED_BROWN_DOOR = ITEMS.register("red_brown_door",
                        () -> new StardewBlockItem(ModBlocks.RED_BROWN_DOOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PIERRE_SIGN = ITEMS.register("pierre_sign",
                        () -> new StardewBlockItem(ModBlocks.PIERRE_SIGN.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SALOON_SIGN = ITEMS.register("saloon_sign",
                        () -> new StardewBlockItem(ModBlocks.SALOON_SIGN.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOOD_SPIRITS_SIGN = ITEMS.register("food_spirits_sign",
                        () -> new StardewBlockItem(ModBlocks.FOOD_SPIRITS_SIGN.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CLINIC_SIGN = ITEMS.register("clinic_sign",
                        () -> new StardewBlockItem(ModBlocks.CLINIC_SIGN.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHIP_WHEEL_ORNAMENT = ITEMS.register("ship_wheel_ornament",
                        () -> new StardewBlockItem(ModBlocks.SHIP_WHEEL_ORNAMENT.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IRIDIUM_WALL_ANCHOR = ITEMS.register("iridium_wall_anchor",
                        () -> new StardewBlockItem(ModBlocks.IRIDIUM_WALL_ANCHOR.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUN_WALL_ORNAMENT = ITEMS.register("sun_wall_ornament",
                        () -> new StardewBlockItem(ModBlocks.SUN_WALL_ORNAMENT.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> GRAY_GREEN_MASONRY = ITEMS.register("gray_green_masonry",
                        () -> new StardewBlockItem(ModBlocks.GRAY_GREEN_MASONRY.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRAY_VIOLET_ROOF_TILES = ITEMS.register("gray_violet_roof_tiles",
                        () -> new StardewBlockItem(ModBlocks.GRAY_VIOLET_ROOF_TILES.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BRICK_RED_ROOF_TILES = ITEMS.register("brick_red_roof_tiles",
                        () -> new StardewBlockItem(ModBlocks.BRICK_RED_ROOF_TILES.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLUE_GRAY_TIMBER = ITEMS.register("blue_gray_timber",
                        () -> new StardewBlockItem(ModBlocks.BLUE_GRAY_TIMBER.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PALE_BLUE_SIDING = ITEMS.register("pale_blue_siding",
                        () -> new StardewBlockItem(ModBlocks.PALE_BLUE_SIDING.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLUE_PAINTED_PLANKS = ITEMS.register("blue_painted_planks",
                        () -> new StardewBlockItem(ModBlocks.BLUE_PAINTED_PLANKS.get(), "stardewcraft.type.building", -1,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MINE_PLANKS = ITEMS.register("mine_planks",
                        () -> new StardewBlockItem(ModBlocks.MINE_PLANKS.get(), "stardewcraft.type.building", -1,
                                        blockItemProps()));
        public static final DeferredItem<Item> MINE_MASONRY = ITEMS.register("mine_masonry",
                        () -> new StardewBlockItem(ModBlocks.MINE_MASONRY.get(), "stardewcraft.type.building", -1,
                                        blockItemProps()));
        public static final DeferredItem<Item> MINE_STEP_STONE = ITEMS.register("mine_step_stone",
                        () -> new MineStepStoneItem(ModBlocks.MINE_STEP_STONE.get(),
                                        blockItemProps()));
        public static final DeferredItem<Item> GOLDEN_SMALL_CHEST = ITEMS.register("golden_small_chest",
                        () -> new StardewBlockItem(ModBlocks.GOLDEN_SMALL_CHEST.get(), "stardewcraft.type.building", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_RAIL = ITEMS.register("mine_rail",
                        () -> new StardewBlockItem(ModBlocks.MINE_RAIL.get(), "stardewcraft.type.building", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_RAIL_CURVE = ITEMS.register("mine_rail_curve",
                        () -> new StardewBlockItem(ModBlocks.MINE_RAIL_CURVE.get(), "stardewcraft.type.building", -1, blockItemProps()));
        public static final DeferredItem<Item> MINECART_POWER_UNIT = ITEMS.register("minecart_power_unit",
                        () -> new StardewBlockItem(ModBlocks.MINECART_POWER_UNIT.get(), "stardewcraft.type.building", -1, blockItemProps()));
        public static final DeferredItem<Item> COAL_MINECART = ITEMS.register("coal_minecart",
                        () -> new com.stardew.craft.item.mine.CoalMinecartItem(true, new Item.Properties()));
        public static final DeferredItem<Item> EMPTY_MINECART = ITEMS.register("empty_minecart",
                        () -> new com.stardew.craft.item.mine.CoalMinecartItem(false, new Item.Properties()));

        public static final DeferredItem<Item> MINE_STONE_32 = ITEMS.register("mine_stone_32",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_32.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_38 = ITEMS.register("mine_stone_38",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_38.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_40 = ITEMS.register("mine_stone_40",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_40.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_42 = ITEMS.register("mine_stone_42",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_42.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_668 = ITEMS.register("mine_stone_668",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_668.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_670 = ITEMS.register("mine_stone_670",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_670.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_751 = ITEMS.register("mine_stone_751",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_751.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_8 = ITEMS.register("mine_stone_8",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_8.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_10 = ITEMS.register("mine_stone_10",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_10.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_44 = ITEMS.register("mine_stone_44",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_44.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_34 = ITEMS.register("mine_stone_34",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_34.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_36 = ITEMS.register("mine_stone_36",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_36.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_48 = ITEMS.register("mine_stone_48",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_48.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_50 = ITEMS.register("mine_stone_50",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_50.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_52 = ITEMS.register("mine_stone_52",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_52.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_54 = ITEMS.register("mine_stone_54",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_54.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_290 = ITEMS.register("mine_stone_290",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_290.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_6 = ITEMS.register("mine_stone_6",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_6.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_14 = ITEMS.register("mine_stone_14",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_14.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_2 = ITEMS.register("mine_stone_2",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_2.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_56 = ITEMS.register("mine_stone_56",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_56.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_STONE_58 = ITEMS.register("mine_stone_58",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_58.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_760 = ITEMS.register("mine_stone_760",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_760.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_762 = ITEMS.register("mine_stone_762",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_762.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_764 = ITEMS.register("mine_stone_764",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_764.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_4 = ITEMS.register("mine_stone_4",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_4.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_12 = ITEMS.register("mine_stone_12",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_12.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_46 = ITEMS.register("mine_stone_46",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_46.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_765 = ITEMS.register("mine_stone_765",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_765.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_CALICO_EGG_STONE_0 = ITEMS.register("mine_stone_calico_egg_stone_0",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_CALICO_EGG_STONE_0.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_CALICO_EGG_STONE_1 = ITEMS.register("mine_stone_calico_egg_stone_1",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_CALICO_EGG_STONE_1.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_CALICO_EGG_STONE_2 = ITEMS.register("mine_stone_calico_egg_stone_2",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_CALICO_EGG_STONE_2.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_75 = ITEMS.register("mine_stone_75",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_75.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_76 = ITEMS.register("mine_stone_76",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_76.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_77 = ITEMS.register("mine_stone_77",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_77.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_95 = ITEMS.register("mine_stone_95",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_95.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_343 = ITEMS.register("mine_stone_343",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_343.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_450 = ITEMS.register("mine_stone_450",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_450.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_25 = ITEMS.register("mine_stone_25",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_25.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_816 = ITEMS.register("mine_stone_816",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_816.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_817 = ITEMS.register("mine_stone_817",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_817.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_818 = ITEMS.register("mine_stone_818",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_818.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_819 = ITEMS.register("mine_stone_819",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_819.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_843 = ITEMS.register("mine_stone_843",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_843.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_844 = ITEMS.register("mine_stone_844",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_844.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_845 = ITEMS.register("mine_stone_845",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_845.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_846 = ITEMS.register("mine_stone_846",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_846.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_847 = ITEMS.register("mine_stone_847",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_847.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_849 = ITEMS.register("mine_stone_849",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_849.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_850 = ITEMS.register("mine_stone_850",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_850.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_VOLCANO_GOLD_NODE = ITEMS.register("mine_stone_volcano_gold_node",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_VOLCANO_GOLD_NODE.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_VOLCANO_COAL_NODE0 = ITEMS.register("mine_stone_volcano_coal_node0",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_VOLCANO_COAL_NODE0.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_VOLCANO_COAL_NODE1 = ITEMS.register("mine_stone_volcano_coal_node1",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_VOLCANO_COAL_NODE1.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_BASIC_COAL_NODE0 = ITEMS.register("mine_stone_basic_coal_node0",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_BASIC_COAL_NODE0.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_STONE_BASIC_COAL_NODE1 = ITEMS.register("mine_stone_basic_coal_node1",
                        () -> new StardewBlockItem(ModBlocks.MINE_STONE_BASIC_COAL_NODE1.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_ROCK_CLUMP_752 = ITEMS.register("mine_rock_clump_752",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_752.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_ROCK_CLUMP_754 = ITEMS.register("mine_rock_clump_754",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_754.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_ROCK_CLUMP_756 = ITEMS.register("mine_rock_clump_756",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_756.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_ROCK_CLUMP_758 = ITEMS.register("mine_rock_clump_758",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_758.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_ROCK_CLUMP_672 = ITEMS.register("mine_rock_clump_672",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_672.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_ROCK_CLUMP_622 = ITEMS.register("mine_rock_clump_622",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_622.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_ROCK_CLUMP_148 = ITEMS.register("mine_rock_clump_148",
                        () -> new StardewBlockItem(ModBlocks.MINE_ROCK_CLUMP_148.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> MINE_EARTH_LOOSE_SOIL = ITEMS.register("mine_earth_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1,
                                        blockItemProps()));
        public static final DeferredItem<Item> MINE_EARTH_WALL = ITEMS.register("mine_earth_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_WALL.get(), "stardewcraft.type.natural_rock", -1,
                                        blockItemProps()));
        public static final DeferredItem<Item> MINE_EARTH_SOIL = ITEMS.register("mine_earth_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_SOIL.get(), "stardewcraft.type.natural_ground", -1,
                                        blockItemProps()));

        public static final DeferredItem<Item> MINE_EARTH_DARK_SOIL = ITEMS.register("mine_earth_dark_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_DARK_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_EARTH_DARK_LOOSE_SOIL = ITEMS.register("mine_earth_dark_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_DARK_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_EARTH_DARK_WALL = ITEMS.register("mine_earth_dark_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_DARK_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_FROST_DARK_SOIL = ITEMS.register("mine_frost_dark_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_FROST_DARK_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_FROST_DARK_LOOSE_SOIL = ITEMS.register("mine_frost_dark_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_FROST_DARK_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_FROST_DARK_WALL = ITEMS.register("mine_frost_dark_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_FROST_DARK_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_DARK_SOIL = ITEMS.register("mine_lava_dark_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_DARK_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_DARK_LOOSE_SOIL = ITEMS.register("mine_lava_dark_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_DARK_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_DARK_WALL = ITEMS.register("mine_lava_dark_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_DARK_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_DARK_SOIL = ITEMS.register("mine_desert_dark_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_DARK_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_DARK_LOOSE_SOIL = ITEMS.register("mine_desert_dark_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_DARK_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_DARK_WALL = ITEMS.register("mine_desert_dark_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_DARK_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_FROST_SOIL = ITEMS.register("mine_frost_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_FROST_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_FROST_LOOSE_SOIL = ITEMS.register("mine_frost_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_FROST_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_FROST_WALL = ITEMS.register("mine_frost_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_FROST_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_SOIL = ITEMS.register("mine_lava_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_LOOSE_SOIL = ITEMS.register("mine_lava_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_WALL = ITEMS.register("mine_lava_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_SOIL = ITEMS.register("mine_desert_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_LOOSE_SOIL = ITEMS.register("mine_desert_loose_soil",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_LOOSE_SOIL.get(), "stardewcraft.type.natural_ground", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_WALL = ITEMS.register("mine_desert_wall",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_WALL.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAMP = ITEMS.register("mine_lamp",
                        () -> new MineLampItem(ModBlocks.MINE_LAMP.get(), blockItemProps()));
        public static final DeferredItem<Item> MINE_CANOPY = ITEMS.register("mine_canopy",
                        () -> new StardewBlockItem(ModBlocks.MINE_CANOPY.get(), "stardewcraft.type.natural_grass", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_EARTH_WEEDS = ITEMS.register("mine_earth_weeds",
                        () -> new StardewBlockItem(ModBlocks.MINE_EARTH_WEEDS.get(), "stardewcraft.type.natural_grass", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_LAVA_WEEDS = ITEMS.register("mine_lava_weeds",
                        () -> new StardewBlockItem(ModBlocks.MINE_LAVA_WEEDS.get(), "stardewcraft.type.natural_grass", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_VINES = ITEMS.register("mine_vines",
                        () -> new StardewBlockItem(ModBlocks.MINE_VINES.get(), "stardewcraft.type.natural_grass", -1, blockItemProps()));
        public static final DeferredItem<Item> FROST_WALL_ICE = ITEMS.register("frost_wall_ice",
                        () -> new StardewBlockItem(ModBlocks.FROST_WALL_ICE.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> LAVA_MINE_VINES = ITEMS.register("lava_mine_vines",
                        () -> new StardewBlockItem(ModBlocks.LAVA_MINE_VINES.get(), "stardewcraft.type.natural_grass", -1, blockItemProps()));
        public static final DeferredItem<Item> MINE_DESERT_WALL_FLAKES = ITEMS.register("mine_desert_wall_flakes",
                        () -> new StardewBlockItem(ModBlocks.MINE_DESERT_WALL_FLAKES.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));
        public static final DeferredItem<Item> DESERT_WALL_CRUST = ITEMS.register("desert_wall_crust",
                        () -> new StardewBlockItem(ModBlocks.DESERT_WALL_CRUST.get(), "stardewcraft.type.natural_rock", -1, blockItemProps()));

        public static final DeferredItem<Item> ELEVATOR = blockItem("elevator", ModBlocks.ELEVATOR);

        // 鐭夸簳锛氫笅妤兼瀛愮墿鍝?
        public static final DeferredItem<Item> MINE_LADDER = ITEMS.register("mine_ladder", () -> new MineEntranceItem(ModBlocks.MINE_LADDER.get(), blockItemProps()));
        public static final DeferredItem<Item> STAIRCASE = ITEMS.register("staircase",
                        () -> new StaircaseItem(new Item.Properties().stacksTo(999)));

        // 鐭夸簳锛氬嚭鍙ｆ瀛愮墿鍝?
        public static final DeferredItem<Item> MINE_EXIT = ITEMS.register("mine_exit",
                        () -> new MineExitItem(ModBlocks.MINE_EXIT.get(),
                                        blockItemProps()));
        // 骷髅矿洞方块物品
        public static final DeferredItem<Item> GOURMAND_STATUE = ITEMS.register("gourmand_statue",
                () -> new com.stardew.craft.gingerisland.GingerIslandDecorBlockItem(ModBlocks.GOURMAND_STATUE.get(),
                        "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> CALICO_STATUE = blockItem("calico_statue", ModBlocks.CALICO_STATUE, "stardewcraft.type.furniture");
        // 鏂瑰潡鐗╁搧锛堥噹鐢熸爲锛氭鏍戝師鍨嬶級
                // 鏂瑰潡鐗╁搧锛堥噹鐢熸爲锛氭灚鏍戯級
                // 鏂瑰潡鐗╁搧锛堥噹鐢熸爲锛氭澗鏍戯級
                // 鏂瑰潡鐗╁搧锛堥噹鐢熸爲锛氭鑺卞績鏈級
                // 鏂瑰潡鐗╁搧锛堥噹鐢熸爲锛氱绉樻爲锛?
        public static final DeferredItem<Item> OAK_ROOT = blockItem("oak_root", ModBlocks.OAK_ROOT);
        public static final DeferredItem<Item> OAK_LOG = blockItem("oak_log", ModBlocks.OAK_LOG);
        public static final DeferredItem<Item> OAK_LEAVES = blockItem("oak_leaves", ModBlocks.OAK_LEAVES);
        public static final DeferredItem<Item> BLOSSOM_LEAVES = blockItem("blossom_leaves", ModBlocks.BLOSSOM_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> SEASONAL_BLOSSOM_LEAVES = blockItem("seasonal_blossom_leaves", ModBlocks.SEASONAL_BLOSSOM_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> FINE_LEAVES = blockItem("fine_leaves", ModBlocks.FINE_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> POINTED_LEAVES = blockItem("pointed_leaves", ModBlocks.POINTED_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> FOREST_LEAVES = blockItem("forest_leaves", ModBlocks.FOREST_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> BROADLEAF_LEAVES = blockItem("broadleaf_leaves", ModBlocks.BROADLEAF_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> PALM_LOG = blockItem("palm_log", ModBlocks.PALM_LOG);
        public static final DeferredItem<Item> PALM_WOOD = blockItem("palm_wood", ModBlocks.PALM_WOOD);
        public static final DeferredItem<Item> STRIPPED_PALM_LOG = blockItem("stripped_palm_log", ModBlocks.STRIPPED_PALM_LOG);
        public static final DeferredItem<Item> STRIPPED_PALM_WOOD = blockItem("stripped_palm_wood", ModBlocks.STRIPPED_PALM_WOOD);
        public static final DeferredItem<Item> PALM_LEAVES = blockItem("palm_leaves", ModBlocks.PALM_LEAVES, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> PALM_PLANKS = blockItem("palm_planks", ModBlocks.PALM_PLANKS);
        public static final DeferredItem<Item> PALM_PLANKS_STAIRS = blockItem("palm_planks_stairs", ModBlocks.PALM_PLANKS_STAIRS);
        public static final DeferredItem<Item> PALM_PLANKS_SLAB = blockItem("palm_planks_slab", ModBlocks.PALM_PLANKS_SLAB);
        public static final DeferredItem<Item> PALM_PLANKS_FENCE = blockItem("palm_planks_fence", ModBlocks.PALM_PLANKS_FENCE);
        public static final DeferredItem<Item> PALM_PLANKS_FENCE_GATE = blockItem("palm_planks_fence_gate", ModBlocks.PALM_PLANKS_FENCE_GATE);
        public static final DeferredItem<Item> PALM_TRAPDOOR = blockItem("palm_trapdoor", ModBlocks.PALM_TRAPDOOR);
        public static final DeferredItem<Item> PALM_COCONUT_BLOCK = blockItem("palm_coconut_block", ModBlocks.PALM_COCONUT_BLOCK, "stardewcraft.type.natural_grass");
        public static final DeferredItem<Item> OAK_LEAVES_QUESTION = blockItem("oak_leaves_question", ModBlocks.OAK_LEAVES_QUESTION);
        public static final DeferredItem<Item> OAK_BRANCH = blockItem("oak_branch", ModBlocks.OAK_BRANCH);

        public static final DeferredItem<Item> MAPLE_ROOT = blockItem("maple_root", ModBlocks.MAPLE_ROOT);
        public static final DeferredItem<Item> MAPLE_LOG = blockItem("maple_log", ModBlocks.MAPLE_LOG);
        public static final DeferredItem<Item> MAPLE_LEAVES = blockItem("maple_leaves", ModBlocks.MAPLE_LEAVES);
        public static final DeferredItem<Item> MAPLE_BRANCH = blockItem("maple_branch", ModBlocks.MAPLE_BRANCH);

        public static final DeferredItem<Item> PINE_ROOT = blockItem("pine_root", ModBlocks.PINE_ROOT);
        public static final DeferredItem<Item> PINE_LOG = blockItem("pine_log", ModBlocks.PINE_LOG);
        public static final DeferredItem<Item> PINE_LEAVES = blockItem("pine_leaves", ModBlocks.PINE_LEAVES);
        public static final DeferredItem<Item> PINE_BRANCH = blockItem("pine_branch", ModBlocks.PINE_BRANCH);

        public static final DeferredItem<Item> MAHOGANY_ROOT = blockItem("mahogany_root", ModBlocks.MAHOGANY_ROOT);
        public static final DeferredItem<Item> MAHOGANY_LOG = blockItem("mahogany_log", ModBlocks.MAHOGANY_LOG);
        public static final DeferredItem<Item> MAHOGANY_LEAVES = blockItem("mahogany_leaves", ModBlocks.MAHOGANY_LEAVES);
        public static final DeferredItem<Item> MAHOGANY_BRANCH = blockItem("mahogany_branch", ModBlocks.MAHOGANY_BRANCH);

        public static final DeferredItem<Item> MYSTIC_TREE_ROOT = blockItem("mystic_tree_root", ModBlocks.MYSTIC_TREE_ROOT);
        public static final DeferredItem<Item> MYSTIC_TREE_LOG = blockItem("mystic_tree_log", ModBlocks.MYSTIC_TREE_LOG);
        public static final DeferredItem<Item> MYSTIC_TREE_LEAVES = blockItem("mystic_tree_leaves", ModBlocks.MYSTIC_TREE_LEAVES);
        public static final DeferredItem<Item> MYSTIC_TREE_BRANCH = blockItem("mystic_tree_branch", ModBlocks.MYSTIC_TREE_BRANCH);

        public static final java.util.Map<String, DeferredItem<Item>> NEW_TREE_BUILDING_ITEMS =
                blockItems(ModBlocks.NEW_TREE_BUILDING_BLOCKS);

        // 鏂瑰潡鐗╁搧锛堝疄鐢ㄨ鏂斤級
        public static final DeferredItem<Item> DRUM_BLOCK = ITEMS.register("drum_block",
                        () -> new StardewBlockItem(ModBlocks.DRUM_BLOCK.get(), "stardewcraft.type.utility", 100,
                                        "item.stardewcraft.drum_block.description", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WOOD_SIGN = ITEMS.register("wood_sign",
                        () -> new WoodSignItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TAPPER = ITEMS.register("tapper",
                        () -> new TapperItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> KEG = ITEMS.register("keg",
                        () -> new StardewBlockItem(ModBlocks.KEG.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PRESERVES_JAR = ITEMS.register("preserves_jar",
                        () -> new StardewBlockItem(ModBlocks.PRESERVES_JAR.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DEHYDRATOR = ITEMS.register("dehydrator",
                        () -> new StardewBlockItem(ModBlocks.DEHYDRATOR.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BAIT_MAKER = ITEMS.register("bait_maker",
                        () -> new StardewBlockItem(ModBlocks.BAIT_MAKER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FISH_SMOKER = ITEMS.register("fish_smoker",
                        () -> new StardewBlockItem(ModBlocks.FISH_SMOKER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PRIZE_TICKET_MACHINE = ITEMS.register("prize_ticket_machine",
                        () -> new StardewBlockItem(ModBlocks.PRIZE_TICKET_MACHINE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DECONSTRUCTOR = ITEMS.register("deconstructor",
                () -> new StardewBlockItem(ModBlocks.DECONSTRUCTOR.get(), "stardewcraft.type.utility", -1,
                        "item.stardewcraft.deconstructor.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WOOD_CHIPPER = ITEMS.register("wood_chipper",
                () -> new StardewBlockItem(ModBlocks.WOOD_CHIPPER.get(), "stardewcraft.type.utility", -1,
                        "item.stardewcraft.wood_chipper.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RECYCLING_MACHINE = ITEMS.register("recycling_machine",
                        () -> new StardewBlockItem(ModBlocks.RECYCLING_MACHINE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COOKING_POT = ITEMS.register("cooking_pot",
                        () -> new StardewBlockItem(ModBlocks.COOKING_POT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CRYSTALARIUM = ITEMS.register("crystalarium",
                        () -> new StardewBlockItem(ModBlocks.CRYSTALARIUM.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SEED_MAKER = ITEMS.register("seed_maker",
                        () -> new StardewBlockItem(ModBlocks.SEED_MAKER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FURNACE = ITEMS.register("furnace",
                                        () -> new StardewBlockItem(ModBlocks.FURNACE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
                public static final DeferredItem<Item> CHARCOAL_KILN = ITEMS.register("charcoal_kiln",
                                                                        () -> new StardewBlockItem(ModBlocks.CHARCOAL_KILN.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        // ─── Mastery reward items ───
        public static final DeferredItem<Item> HEAVY_FURNACE = ITEMS.register("heavy_furnace",
                () -> new StardewBlockItem(ModBlocks.HEAVY_FURNACE.get(), "stardewcraft.type.utility", -1, "item.stardewcraft.heavy_furnace.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STATUE_OF_BLESSINGS = ITEMS.register("statue_of_blessings",
                () -> new StardewBlockItem(ModBlocks.STATUE_OF_BLESSINGS.get(), "stardewcraft.type.magic", -1, "item.stardewcraft.statue_of_blessings.desc", new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> UNCERTAINTY_STATUE = ITEMS.register("uncertainty_statue",
                () -> new StardewBlockItem(ModBlocks.UNCERTAINTY_STATUE.get(), "stardewcraft.type.magic", -1, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> STATUE_OF_DWARF_KING = ITEMS.register("statue_of_dwarf_king",
                () -> new StardewBlockItem(ModBlocks.STATUE_OF_DWARF_KING.get(), "stardewcraft.type.magic", -1, "item.stardewcraft.statue_of_dwarf_king.desc", new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ANVIL_MASTERY = ITEMS.register("anvil_mastery",
                () -> new StardewBlockItem(ModBlocks.ANVIL_MASTERY.get(), "stardewcraft.type.utility", -1, "item.stardewcraft.anvil_mastery.desc", new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> MINI_FORGE = ITEMS.register("mini_forge",
                () -> new StardewBlockItem(ModBlocks.MINI_FORGE.get(), "stardewcraft.type.utility", -1, "item.stardewcraft.mini_forge.desc", new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> TREASURE_TOTEM = ITEMS.register("treasure_totem",
                () -> new com.stardew.craft.item.mastery.TreasureTotemItem("stardewcraft.type.magic", 20, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHTNING_ROD = ITEMS.register("lightning_rod",
                        () -> new StardewBlockItem(ModBlocks.LIGHTNING_ROD.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

                public static final DeferredItem<Item> SOLAR_PANEL = ITEMS.register("solar_panel",
                                                () -> new StardewBlockItem(ModBlocks.SOLAR_PANEL.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SPECIAL_ORDERS_BOARD = ITEMS.register("special_orders_board",
                        () -> new StardewBlockItem(ModBlocks.SPECIAL_ORDERS_BOARD.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> GEODE_CRUSHER = ITEMS.register("geode_crusher",
                        () -> new StardewBlockItem(ModBlocks.GEODE_CRUSHER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MINI_OBELISK = ITEMS.register("mini_obelisk",
                        () -> new StardewBlockItem(ModBlocks.MINI_OBELISK.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SEWING_MACHINE = ITEMS.register("sewing_machine",
                        () -> new StardewBlockItem(ModBlocks.SEWING_MACHINE.get(), "stardewcraft.type.utility", -1,
                                        "block.stardewcraft.sewing_machine.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FARM_COMPUTER = ITEMS.register("farm_computer",
                        () -> new StardewBlockItem(ModBlocks.FARM_COMPUTER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONE_MILL = ITEMS.register("bone_mill",
                        () -> new StardewBlockItem(ModBlocks.BONE_MILL.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COFFEE_MAKER = ITEMS.register("coffee_maker",
                        () -> new StardewBlockItem(ModBlocks.COFFEE_MAKER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> ECTOPLASM = ITEMS.register("ectoplasm",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PRISMATIC_JELLY = ITEMS.register("prismatic_jelly",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MONSTER_MUSK = ITEMS.register("monster_musk",
                        () -> new MonsterMuskItem(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FIBER_SEEDS = ITEMS.register("fiber_seeds",
                        () -> new com.stardew.craft.item.crop.special.FiberSeedsItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SPRINKLER = ITEMS.register("sprinkler",
                        () -> new StardewBlockItem(ModBlocks.SPRINKLER.get(), "stardewcraft.type.utility", 100, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> QUALITY_SPRINKLER = ITEMS.register("quality_sprinkler",
                        () -> new StardewBlockItem(ModBlocks.QUALITY_SPRINKLER.get(), "stardewcraft.type.utility", 450, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> IRIDIUM_SPRINKLER = ITEMS.register("iridium_sprinkler",
                        () -> new StardewBlockItem(ModBlocks.IRIDIUM_SPRINKLER.get(), "stardewcraft.type.utility", 1000, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> GARDEN_POT = ITEMS.register("garden_pot",
                        () -> new StardewBlockItem(ModBlocks.GARDEN_POT.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

                public static final DeferredItem<Item> CASK = ITEMS.register("cask",
                                                () -> new StardewBlockItem(ModBlocks.CASK.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CHEESE_PRESS = ITEMS.register("cheese_press",
                                        () -> new StardewBlockItem(ModBlocks.CHEESE_PRESS.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

                public static final DeferredItem<Item> MAYONNAISE_MACHINE = ITEMS.register("mayonnaise_machine",
                                                                                () -> new StardewBlockItem(ModBlocks.MAYONNAISE_MACHINE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WICKED_STATUE = ITEMS.register("wicked_statue",
                        () -> new StardewBlockItem(ModBlocks.WICKED_STATUE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SLIME_EGG_PRESS = ITEMS.register("slime_egg_press",
                        () -> new StardewBlockItem(ModBlocks.SLIME_EGG_PRESS.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SLIME_INCUBATOR = ITEMS.register("slime_incubator",
                        () -> new StardewBlockItem(ModBlocks.SLIME_INCUBATOR.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> INCUBATOR = ITEMS.register("incubator",
                        () -> new StardewBlockItem(ModBlocks.INCUBATOR.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> OIL_MAKER = ITEMS.register("oil_maker",
                        () -> new StardewBlockItem(ModBlocks.OIL_MAKER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LOOM = ITEMS.register("loom",
                                                () -> new StardewBlockItem(ModBlocks.LOOM.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WORM_BIN = ITEMS.register("worm_bin",
                        () -> new StardewBlockItem(ModBlocks.WORM_BIN.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FEED_TROUGH = ITEMS.register("feed_trough",
                        () -> new StardewBlockItem(ModBlocks.FEED_TROUGH.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> AUTOFEED_TROUGH = ITEMS.register("autofeed_trough",
                        () -> new StardewBlockItem(ModBlocks.AUTOFEED_TROUGH.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> AUTO_GRABBER = ITEMS.register("auto_grabber",
                        () -> new StardewBlockItem(ModBlocks.AUTO_GRABBER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> AUTO_PETTER = ITEMS.register("auto_petter",
                        () -> new StardewBlockItem(ModBlocks.AUTO_PETTER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WOODEN_CHEST = ITEMS.register("wooden_chest",
                        () -> new StardewBlockItem(ModBlocks.WOODEN_CHEST.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STONE_CHEST = ITEMS.register("stone_chest",
                        () -> new StardewBlockItem(ModBlocks.STONE_CHEST.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BIG_CHEST = ITEMS.register("big_chest",
                () -> new StardewBlockItem(ModBlocks.BIG_CHEST.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BIG_STONE_CHEST = ITEMS.register("big_stone_chest",
                () -> new StardewBlockItem(ModBlocks.BIG_STONE_CHEST.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUNIMO_CHEST = ITEMS.register("junimo_chest",
                () -> new StardewBlockItem(ModBlocks.JUNIMO_CHEST.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FRIDGE = ITEMS.register("fridge",
                        () -> new StardewBlockItem(ModBlocks.FRIDGE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> MAILBOX = ITEMS.register("mailbox",
                        () -> new StardewBlockItem(ModBlocks.MAILBOX.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> MINI_SHIPPING_BIN = ITEMS.register("mini_shipping_bin",
                        () -> new StardewBlockItem(ModBlocks.MINI_SHIPPING_BIN.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SHIPPING_BIN = ITEMS.register("shipping_bin",
                        () -> new StardewBlockItem(ModBlocks.SHIPPING_BIN.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TRASH_BIN = ITEMS.register("trash_bin",
                        () -> new StardewBlockItem(ModBlocks.TRASH_BIN.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> HEATER = ITEMS.register("heater",
                        () -> new StardewBlockItem(ModBlocks.HEATER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> HAY_HOPPER = ITEMS.register("hay_hopper",
                        () -> new StardewBlockItem(ModBlocks.HAY_HOPPER.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FRIENDSHIP_DOOR = ITEMS.register("friendship_door",
                        () -> new FriendshipDoorItem(ModBlocks.FRIENDSHIP_DOOR.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> COOP_BLUEPRINT = ITEMS.register("coop_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.PrefabDefinitions.COOP, new Item.Properties()));
        public static final DeferredItem<Item> SILO_BLUEPRINT = ITEMS.register("silo_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.UtilityBuildings.SILO, new Item.Properties()));
        public static final DeferredItem<Item> CABIN_BLUEPRINT = ITEMS.register("cabin_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.UtilityBuildings.CABIN, new Item.Properties()));
        public static final java.util.Map<String,DeferredItem<Item>> CABIN_STYLE_BLUEPRINTS =
                com.stardew.craft.building.runtime.UtilityBuildings.CABIN_STYLES.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                        style -> style, style -> ITEMS.register("cabin_" + style + "_blueprint",
                                () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(
                                        new ResourceLocation("stardewcraft", "cabin_" + style), new Item.Properties()))));
        public static final DeferredItem<Item> CABIN_MANAGER = ITEMS.register("cabin_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.UtilityBuildings.CABIN, new Item.Properties()));
        public static final DeferredItem<Item> STABLE_BLUEPRINT = ITEMS.register("stable_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.UtilityBuildings.STABLE, new Item.Properties()));
        public static final DeferredItem<Item> STABLE_MANAGER = ITEMS.register("stable_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.UtilityBuildings.STABLE, new Item.Properties()));
        public static final DeferredItem<Item> SLIME_HUTCH_BLUEPRINT = ITEMS.register("slime_hutch_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.UtilityBuildings.SLIME_HUTCH, new Item.Properties()));
        public static final DeferredItem<Item> SLIME_HUTCH_MANAGER = ITEMS.register("slime_hutch_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.UtilityBuildings.SLIME_HUTCH, new Item.Properties()));
        public static final DeferredItem<Item> FISH_POND_BLUEPRINT = ITEMS.register("fish_pond_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.FishPondPrefabs.FAMILY, new Item.Properties()));
        public static final DeferredItem<Item> GREENHOUSE_BLUEPRINT = ITEMS.register("greenhouse_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.greenhouse.GreenhouseBuildings.FAMILY, new Item.Properties()));
        public static final DeferredItem<Item> COOP_UPGRADE_2_PERMIT = ITEMS.register("coop_upgrade_2_permit",
                        () -> new com.stardew.craft.building.runtime.BuildingUpgradePermitItem(com.stardew.craft.building.runtime.PrefabDefinitions.COOP, 2, new Item.Properties()));
        public static final DeferredItem<Item> COOP_UPGRADE_3_PERMIT = ITEMS.register("coop_upgrade_3_permit",
                        () -> new com.stardew.craft.building.runtime.BuildingUpgradePermitItem(com.stardew.craft.building.runtime.PrefabDefinitions.COOP, 3, new Item.Properties()));
        public static final DeferredItem<Item> BARN_UPGRADE_2_PERMIT = ITEMS.register("barn_upgrade_2_permit",
                        () -> new com.stardew.craft.building.runtime.BuildingUpgradePermitItem(com.stardew.craft.building.runtime.PrefabDefinitions.BARN, 2, new Item.Properties()));
        public static final DeferredItem<Item> BARN_UPGRADE_3_PERMIT = ITEMS.register("barn_upgrade_3_permit",
                        () -> new com.stardew.craft.building.runtime.BuildingUpgradePermitItem(com.stardew.craft.building.runtime.PrefabDefinitions.BARN, 3, new Item.Properties()));
        public static final DeferredItem<Item> COOP_MANAGER = ITEMS.register("coop_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.PrefabDefinitions.COOP, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FISH_POND_MANAGER = ITEMS.register("fish_pond_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.FishPondPrefabs.FAMILY, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> GREENHOUSE_MANAGER = ITEMS.register("greenhouse_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.greenhouse.GreenhouseBuildings.FAMILY, new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> BARN_BLUEPRINT = ITEMS.register("barn_blueprint",
                        () -> new com.stardew.craft.building.runtime.BuildingBlueprintItem(com.stardew.craft.building.runtime.PrefabDefinitions.BARN, new Item.Properties()));
        public static final DeferredItem<Item> BARN_MANAGER = ITEMS.register("barn_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.PrefabDefinitions.BARN, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SILO_MANAGER = ITEMS.register("silo_manager",
                        () -> new com.stardew.craft.building.runtime.BuildingManagerItem(com.stardew.craft.building.runtime.UtilityBuildings.SILO, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DELUXE_WORM_BIN = ITEMS.register("deluxe_worm_bin",
                        () -> new StardewBlockItem(ModBlocks.DELUXE_WORM_BIN.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BEE_HOUSE = ITEMS.register("bee_house",
                        () -> new StardewBlockItem(ModBlocks.BEE_HOUSE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CRAB_POT = ITEMS.register("crab_pot",
                        () -> new CrabPotItem(ModBlocks.CRAB_POT.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WATER_LANTERN = ITEMS.register("water_lantern",
                        () -> new WaterLanternItem(ModBlocks.WATER_LANTERN.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> POND_STONE = ITEMS.register("pond_stone",
                        () -> new StardewBlockItem(ModBlocks.POND_STONE.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FISH_POND_WATER = ITEMS.register("fish_pond_water",
                        () -> new FishPondWaterItem(ModBlocks.FISH_POND_WATER.get(), new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FISH_NET = ITEMS.register("fish_net",
                        () -> new FishNetItem(ModBlocks.FISH_NET.get(), new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FISH_POND_BUCKET = ITEMS.register("fish_pond_bucket",
                        () -> new StardewBlockItem(ModBlocks.FISH_POND_BUCKET.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> MUSEUM_EXHIBIT_STAND = ITEMS.register("museum_exhibit_stand",
                        () -> new StardewBlockItem(ModBlocks.MUSEUM_EXHIBIT_STAND.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> UPRIGHT_PIANO = ITEMS.register("upright_piano",
                        () -> new StardewBlockItem(ModBlocks.UPRIGHT_PIANO.get(), "stardewcraft.type.special_furniture", 999,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DARK_PIANO = ITEMS.register("dark_piano",
                        () -> new StardewBlockItem(ModBlocks.DARK_PIANO.get(), "stardewcraft.type.special_furniture", 999,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUNIMO_PLUSH = ITEMS.register("junimo_plush",
                        () -> new StardewBlockItem(ModBlocks.JUNIMO_PLUSH.get(), "stardewcraft.type.special_furniture", 4000,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STONE_JUNIMO = ITEMS.register("stone_junimo",
                        () -> new StardewBlockItem(ModBlocks.STONE_JUNIMO.get(), "stardewcraft.type.special_furniture", 50,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BED_1 = ITEMS.register("bed_1",
                        () -> new StardewBlockItem(ModBlocks.BED_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CHILD_BED = ITEMS.register("child_bed",
                        () -> new StardewBlockItem(ModBlocks.CHILD_BED.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BED_2 = ITEMS.register("bed_2",
                        () -> new StardewBlockItem(ModBlocks.BED_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STARRY_DOUBLE_BED = ITEMS.register("starry_double_bed",
                        () -> new StardewBlockItem(ModBlocks.STARRY_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STRAWBERRY_DOUBLE_BED = ITEMS.register("strawberry_double_bed",
                        () -> new StardewBlockItem(ModBlocks.STRAWBERRY_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PIRATE_DOUBLE_BED = ITEMS.register("pirate_double_bed",
                        () -> new StardewBlockItem(ModBlocks.PIRATE_DOUBLE_BED.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));


        public static final DeferredItem<Item> SOFA = ITEMS.register("sofa",
                        () -> new StardewBlockItem(ModBlocks.SOFA.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<UpholsteredSeatItem> JOJA_STOOL = ITEMS.register("joja_stool",
                        () -> new UpholsteredSeatItem(ModBlocks.IRON_STOOL.get(), UpholsteredSeatItem.LIGHT_BLUE));
        public static final DeferredItem<UpholsteredSeatItem> JOJA_CHAIR = ITEMS.register("joja_chair",
                        () -> new UpholsteredSeatItem(ModBlocks.METAL_CHAIR.get(), UpholsteredSeatItem.LIGHT_BLUE));
        public static final DeferredItem<UpholsteredSeatItem> JOJA_COUCH = ITEMS.register("joja_couch",
                        () -> new UpholsteredSeatItem(ModBlocks.SOFA.get(), UpholsteredSeatItem.LIGHT_BLUE));

        public static final DeferredItem<UpholsteredSeatItem> LONG_SOFA = ITEMS.register("long_sofa",
                        () -> new UpholsteredSeatItem(ModBlocks.SOFA.get(), com.stardew.craft.block.utility.WoodenChestColorPalette.SOFA_BROWN));

        public static final DeferredItem<UpholsteredSeatItem> RED_DINER_CHAIR = ITEMS.register("red_diner_chair",
                        () -> new UpholsteredSeatItem(ModBlocks.DINING_CHAIR_IRON.get(), UpholsteredSeatItem.RED));
        public static final DeferredItem<UpholsteredSeatItem> BLUE_DINER_CHAIR = ITEMS.register("blue_diner_chair",
                        () -> new UpholsteredSeatItem(ModBlocks.DINING_CHAIR_IRON.get(), UpholsteredSeatItem.BLUE));
        public static final DeferredItem<UpholsteredSeatItem> PINK_OFFICE_CHAIR = ITEMS.register("pink_office_chair",
                        () -> new UpholsteredSeatItem(ModBlocks.OFFICE_CHAIR_2.get(), UpholsteredSeatItem.PINK));
        public static final DeferredItem<UpholsteredSeatItem> PURPLE_OFFICE_CHAIR = ITEMS.register("purple_office_chair",
                        () -> new UpholsteredSeatItem(ModBlocks.OFFICE_CHAIR_2.get(), UpholsteredSeatItem.PURPLE));
        public static final DeferredItem<UpholsteredSeatItem> GREEN_OFFICE_STOOL = ITEMS.register("green_office_stool",
                        () -> new UpholsteredSeatItem(ModBlocks.OFFICE_STOOL.get(), UpholsteredSeatItem.GREEN));
        public static final DeferredItem<UpholsteredSeatItem> ORANGE_OFFICE_STOOL = ITEMS.register("orange_office_stool",
                        () -> new UpholsteredSeatItem(ModBlocks.OFFICE_STOOL.get(), UpholsteredSeatItem.ORANGE));
        public static final DeferredItem<UpholsteredSeatItem> GREEN_STOOL = ITEMS.register("green_stool",
                        () -> new UpholsteredSeatItem(ModBlocks.STOOL.get(), UpholsteredSeatItem.GREEN));
        public static final DeferredItem<UpholsteredSeatItem> BLUE_STOOL = ITEMS.register("blue_stool",
                        () -> new UpholsteredSeatItem(ModBlocks.IRON_STOOL.get(), UpholsteredSeatItem.TEAL));
        public static final DeferredItem<UpholsteredSeatItem> RED_COUCH = ITEMS.register("red_couch",
                        () -> new UpholsteredSeatItem(ModBlocks.SOFA.get(), UpholsteredSeatItem.RED));
        public static final DeferredItem<UpholsteredSeatItem> BLUE_COUCH = ITEMS.register("blue_couch",
                        () -> new UpholsteredSeatItem(ModBlocks.SOFA.get(), UpholsteredSeatItem.BLUE));

        public static final DeferredItem<Item> CHAIR_1 = ITEMS.register("chair_1",
                        () -> new StardewBlockItem(ModBlocks.CHAIR_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CHAIR_2 = ITEMS.register("chair_2",
                        () -> new StardewBlockItem(ModBlocks.CHAIR_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CHAIR_3 = ITEMS.register("chair_3",
                        () -> new StardewBlockItem(ModBlocks.CHAIR_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COUNTRY_LAMP = ITEMS.register("country_lamp",
                        () -> new StardewBlockItem(ModBlocks.COUNTRY_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOX_LAMP = ITEMS.register("box_lamp",
                        () -> new StardewBlockItem(ModBlocks.BOX_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_LAMP = ITEMS.register("joja_lamp",
                        () -> new StardewBlockItem(ModBlocks.JOJA_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JUNIMO_LAMP = ITEMS.register("junimo_lamp",
                        () -> new StardewBlockItem(ModBlocks.JUNIMO_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WIZARD_LAMP = ITEMS.register("wizard_lamp",
                        () -> new StardewBlockItem(ModBlocks.WIZARD_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RETRO_LAMP = ITEMS.register("retro_lamp",
                        () -> new StardewBlockItem(ModBlocks.RETRO_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MODERN_LAMP = ITEMS.register("modern_lamp",
                        () -> new StardewBlockItem(ModBlocks.MODERN_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> ORNATE_LAMP = ITEMS.register("ornate_lamp",
                        () -> new StardewBlockItem(ModBlocks.ORNATE_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CANDLE_LAMP = ITEMS.register("candle_lamp",
                        () -> new StardewBlockItem(ModBlocks.CANDLE_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> RETRO_FIREPLACE = ITEMS.register("retro_fireplace",
                        () -> new StardewBlockItem(ModBlocks.RETRO_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JUNIMO_FIREPLACE = ITEMS.register("junimo_fireplace",
                        () -> new StardewBlockItem(ModBlocks.JUNIMO_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WIZARD_FIREPLACE = ITEMS.register("wizard_fireplace",
                        () -> new StardewBlockItem(ModBlocks.WIZARD_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_FIREPLACE = ITEMS.register("joja_fireplace",
                        () -> new StardewBlockItem(ModBlocks.JOJA_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MONSTER_FIREPLACE = ITEMS.register("monster_fireplace",
                        () -> new StardewBlockItem(ModBlocks.MONSTER_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STONE_FIREPLACE = ITEMS.register("stone_fireplace",
                        () -> new StardewBlockItem(ModBlocks.STONE_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> ELEGANT_FIREPLACE = ITEMS.register("elegant_fireplace",
                        () -> new StardewBlockItem(ModBlocks.ELEGANT_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WOODSY_COUCH = ITEMS.register("woodsy_couch",
                        () -> new StardewBlockItem(ModBlocks.WOODSY_COUCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WIZARD_COUCH = ITEMS.register("wizard_couch",
                        () -> new StardewBlockItem(ModBlocks.WIZARD_COUCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MODERN_BENCH = ITEMS.register("modern_bench",
                        () -> new StardewBlockItem(ModBlocks.MODERN_BENCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAHOGANY_BENCH = ITEMS.register("mahogany_bench",
                        () -> new StardewBlockItem(ModBlocks.MAHOGANY_BENCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALNUT_BENCH = ITEMS.register("walnut_bench",
                        () -> new StyledFurnitureBlockItem(ModBlocks.WALNUT_BENCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999), "walnut", "oak", "birch"));
        public static final DeferredItem<Item> WALNUT_CHAIR = ITEMS.register("walnut_chair",
                        () -> new StardewBlockItem(ModBlocks.WALNUT_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAHOGANY_CHAIR = ITEMS.register("mahogany_chair",
                        () -> new StardewBlockItem(ModBlocks.MAHOGANY_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> COUNTRY_CHAIR = ITEMS.register("country_chair",
                        () -> new StardewBlockItem(ModBlocks.COUNTRY_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> KING_CHAIR = ITEMS.register("king_chair",
                        () -> new StardewBlockItem(ModBlocks.KING_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> METAL_CHAIR = ITEMS.register("metal_chair",
                        () -> new StardewBlockItem(ModBlocks.METAL_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STUMP_SEAT = ITEMS.register("stump_seat",
                        () -> new StardewBlockItem(ModBlocks.STUMP_SEAT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CUTE_CHAIR = ITEMS.register("cute_chair",
                        () -> new StardewBlockItem(ModBlocks.CUTE_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> GROOVY_CHAIR = ITEMS.register("groovy_chair",
                        () -> new StardewBlockItem(ModBlocks.GROOVY_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_CHAIR = ITEMS.register("winter_chair",
                        () -> new StardewBlockItem(ModBlocks.WINTER_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BREAKFAST_CHAIR = ITEMS.register("breakfast_chair",
                        () -> new StardewBlockItem(ModBlocks.BREAKFAST_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CARVED_DINING_CHAIR = ITEMS.register("carved_dining_chair",
                        () -> new StardewBlockItem(ModBlocks.CARVED_DINING_CHAIR.get(), "stardewcraft.type.furniture", -1, "item.stardewcraft.carved_dining_chair.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PLUSH_SEAT = ITEMS.register("plush_seat",
                        () -> new StardewBlockItem(ModBlocks.PLUSH_SEAT.get(), "stardewcraft.type.furniture", -1, "item.stardewcraft.plush_seat.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DARK_THRONE = ITEMS.register("dark_throne",
                        () -> new StardewBlockItem(ModBlocks.DARK_THRONE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_1 = ITEMS.register("light_1",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_2 = ITEMS.register("light_2",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> J_LIGHT = ITEMS.register("j_light",
                        () -> new StardewBlockItem(ModBlocks.J_LIGHT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_3 = ITEMS.register("light_3",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_4 = ITEMS.register("light_4",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_4.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_5 = ITEMS.register("light_5",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_5.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_6 = ITEMS.register("light_6",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_6.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_7 = ITEMS.register("light_7",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_7.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_8 = ITEMS.register("light_8",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_8.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LIGHT_9 = ITEMS.register("light_9",
                        () -> new StardewBlockItem(ModBlocks.LIGHT_9.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CUSHION = ITEMS.register("cushion",
                        () -> new CushionItem(ModBlocks.CUSHION.get(), com.stardew.craft.block.utility.CushionStyle.PLAIN));
        public static final DeferredItem<Item> JOJA_CUSHION = ITEMS.register("joja_cushion",
                        () -> new CushionItem(ModBlocks.CUSHION.get(), com.stardew.craft.block.utility.CushionStyle.JOJA));
        public static final DeferredItem<Item> RETRO_CUSHION = ITEMS.register("retro_cushion",
                        () -> new CushionItem(ModBlocks.CUSHION.get(), com.stardew.craft.block.utility.CushionStyle.RETRO));
        public static final DeferredItem<Item> JUNIMO_CUSHION = ITEMS.register("junimo_cushion",
                        () -> new CushionItem(ModBlocks.CUSHION.get(), com.stardew.craft.block.utility.CushionStyle.JUNIMO));
        public static final DeferredItem<Item> WIZARD_CUSHION = ITEMS.register("wizard_cushion",
                        () -> new CushionItem(ModBlocks.CUSHION.get(), com.stardew.craft.block.utility.CushionStyle.WIZARD));

        public static final DeferredItem<Item> OFFICE_STOOL = ITEMS.register("office_stool",
                        () -> new StardewBlockItem(ModBlocks.OFFICE_STOOL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> OFFICE_CHAIR_2 = ITEMS.register("office_chair_2",
                        () -> new StardewBlockItem(ModBlocks.OFFICE_CHAIR_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SINK_4 = ITEMS.register("sink_4",
                        () -> new StardewBlockItem(ModBlocks.SINK_4.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FLOOR_LAMP = ITEMS.register("floor_lamp",
                        () -> new StardewBlockItem(ModBlocks.FLOOR_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STREET_LAMP = ITEMS.register("street_lamp",
                        () -> new StardewBlockItem(ModBlocks.STREET_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TABLE_LAMP = ITEMS.register("table_lamp",
                        () -> new StardewBlockItem(ModBlocks.TABLE_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STOOL = ITEMS.register("stool",
                        () -> new StardewBlockItem(ModBlocks.STOOL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> IRON_STOOL = ITEMS.register("iron_stool",
                        () -> new StardewBlockItem(ModBlocks.IRON_STOOL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DINING_CHAIR_WOOD = ITEMS.register("dining_chair_wood",
                        () -> new StardewBlockItem(ModBlocks.DINING_CHAIR_WOOD.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> ARCADE_MACHINE = ITEMS.register("arcade_machine",
                        () -> new StardewBlockItem(ModBlocks.ARCADE_MACHINE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DINING_CHAIR_IRON = ITEMS.register("dining_chair_iron",
                        () -> new StardewBlockItem(ModBlocks.DINING_CHAIR_IRON.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PHOTO_FRAME = ITEMS.register("photo_frame",
                        () -> new StardewBlockItem(ModBlocks.PHOTO_FRAME.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BUDGET_TV = ITEMS.register("budget_tv",
                        () -> new StardewBlockItem(ModBlocks.BUDGET_TV.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TV_1 = ITEMS.register("tv_1",
                        () -> new StardewBlockItem(ModBlocks.TV_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> ART_PHOTO = ITEMS.register("art_photo",
                        () -> new StardewBlockItem(ModBlocks.ART_PHOTO.get(), "stardewcraft.type.furniture_painting",
                                        500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ART_PHOTO_2 = ITEMS.register("art_photo_2",
                        () -> new StardewBlockItem(ModBlocks.ART_PHOTO_2.get(), "stardewcraft.type.furniture_painting",
                                        500, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DUSTY_SKULL = ITEMS.register("dusty_skull",
                        () -> new StardewBlockItem(ModBlocks.DUSTY_SKULL.get(), "stardewcraft.type.furniture_painting",
                                        500, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> RETRO_TV = ITEMS.register("retro_tv",
                        () -> new StardewBlockItem(ModBlocks.RETRO_TV.get(), "stardewcraft.type.furniture", -1,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TV_2 = ITEMS.register("tv_2",
                        () -> new StardewBlockItem(ModBlocks.TV_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> OAK_TABLE = ITEMS.register("oak_table",
                        () -> new StardewBlockItem(ModBlocks.OAK_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SPRUCE_TABLE = ITEMS.register("spruce_table",
                        () -> new StardewBlockItem(ModBlocks.SPRUCE_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BIRCH_TABLE = ITEMS.register("birch_table",
                        () -> new StardewBlockItem(ModBlocks.BIRCH_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> COLORFUL_SET = ITEMS.register("colorful_set",
                        () -> new StardewBlockItem(ModBlocks.COLORFUL_SET.get(), "stardewcraft.type.furniture", 250, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PLAIN_TORCH = ITEMS.register("plain_torch",
                        () -> new StardewBlockItem(ModBlocks.PLAIN_TORCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STUMP_TORCH = ITEMS.register("stump_torch",
                        () -> new StardewBlockItem(ModBlocks.STUMP_TORCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CLOUDS_BANNER = ITEMS.register("clouds_banner",
                        () -> new StardewBlockItem(ModBlocks.CLOUDS_BANNER.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_PLANT_E = ITEMS.register("seasonal_plant_e",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_PLANT_E.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_PLANT_F = ITEMS.register("seasonal_plant_f",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_PLANT_F.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_PLANT_A = ITEMS.register("seasonal_plant_a",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_PLANT_A.get(), "stardewcraft.type.festival_decoration", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_PLANT_B = ITEMS.register("seasonal_plant_b",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_PLANT_B.get(), "stardewcraft.type.festival_decoration", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_PLANT_C = ITEMS.register("seasonal_plant_c",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_PLANT_C.get(), "stardewcraft.type.festival_decoration", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_PLANT_D = ITEMS.register("seasonal_plant_d",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_PLANT_D.get(), "stardewcraft.type.festival_decoration", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WALL_FLOWER = ITEMS.register("wall_flower",
                        () -> new StardewBlockItem(ModBlocks.WALL_FLOWER.get(), "stardewcraft.type.furniture", 400, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SMALL_WALL_FLOWER = ITEMS.register("small_wall_flower",
                        () -> new StardewBlockItem(ModBlocks.SMALL_WALL_FLOWER.get(), "stardewcraft.type.furniture", 400, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CEILING_LEAVES_A = ITEMS.register("ceiling_leaves_a",
                        () -> new StardewBlockItem(ModBlocks.CEILING_LEAVES_A.get(), "stardewcraft.type.furniture", 200, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CEILING_LEAVES_B = ITEMS.register("ceiling_leaves_b",
                        () -> new StardewBlockItem(ModBlocks.CEILING_LEAVES_B.get(), "stardewcraft.type.furniture", 200, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WALL_PALM = ITEMS.register("wall_palm",
                        () -> new StardewBlockItem(ModBlocks.WALL_PALM.get(), "stardewcraft.type.furniture", 500, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUNGLE_DECAL_A = ITEMS.register("jungle_decal_a",
                        () -> new StardewBlockItem(ModBlocks.JUNGLE_DECAL_A.get(), "stardewcraft.type.furniture", 400, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUNGLE_DECAL_B = ITEMS.register("jungle_decal_b",
                        () -> new StardewBlockItem(ModBlocks.JUNGLE_DECAL_B.get(), "stardewcraft.type.furniture", 400, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUNGLE_DECAL_C = ITEMS.register("jungle_decal_c",
                        () -> new StardewBlockItem(ModBlocks.JUNGLE_DECAL_C.get(), "stardewcraft.type.furniture", 400, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUNGLE_DECAL_D = ITEMS.register("jungle_decal_d",
                        () -> new StardewBlockItem(ModBlocks.JUNGLE_DECAL_D.get(), "stardewcraft.type.furniture", 400, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CEILING_LEAVES_C = ITEMS.register("ceiling_leaves_c",
                        () -> new StardewBlockItem(ModBlocks.CEILING_LEAVES_C.get(), "stardewcraft.type.furniture", 200, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CEILING_LEAVES_D = ITEMS.register("ceiling_leaves_d",
                        () -> new StardewBlockItem(ModBlocks.CEILING_LEAVES_D.get(), "stardewcraft.type.furniture", 200, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CEILING_LEAVES_E = ITEMS.register("ceiling_leaves_e",
                        () -> new StardewBlockItem(ModBlocks.CEILING_LEAVES_E.get(), "stardewcraft.type.furniture", 200, new Item.Properties().stacksTo(999)));


        public static final DeferredItem<Item> DECORATIVE_PITCHFORK = ITEMS.register("decorative_pitchfork",
                        () -> new StardewBlockItem(ModBlocks.DECORATIVE_PITCHFORK.get(), "stardewcraft.type.furniture", 250, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PASTEL_BANNER = ITEMS.register("pastel_banner",
                        () -> new StardewBlockItem(ModBlocks.PASTEL_BANNER.get(), "stardewcraft.type.festival_decoration", 500, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FLOWER_BASKET = ITEMS.register("flower_basket",
                        () -> new StardewBlockItem(ModBlocks.FLOWER_BASKET.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FLOWER_CLUSTER = ITEMS.register("flower_cluster",
                        () -> new StardewBlockItem(ModBlocks.FLOWER_CLUSTER.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SEASONAL_DECOR = ITEMS.register("seasonal_decor",
                        () -> new StardewBlockItem(ModBlocks.SEASONAL_DECOR.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LUAU_SOUP_POT = ITEMS.register("luau_soup_pot",
                        () -> new StardewBlockItem(ModBlocks.LUAU_SOUP_POT.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LUAU_TORCH = ITEMS.register("luau_torch",
                        () -> new StardewBlockItem(ModBlocks.LUAU_TORCH.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LUAU_SPEAKER = ITEMS.register("luau_speaker",
                        () -> new StardewBlockItem(ModBlocks.LUAU_SPEAKER.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LUAU_TOTEM = ITEMS.register("luau_totem",
                        () -> new StardewBlockItem(ModBlocks.LUAU_TOTEM.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_TREE = ITEMS.register("winter_star_tree",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_TREE.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_LARGE_RED_CANDY_CANE = ITEMS.register("winter_star_large_red_candy_cane",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_LARGE_RED_CANDY_CANE.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_LARGE_GREEN_CANDY_CANE = ITEMS.register("winter_star_large_green_candy_cane",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_LARGE_GREEN_CANDY_CANE.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_MIXED_CANDY_CANES = ITEMS.register("winter_star_mixed_candy_canes",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_MIXED_CANDY_CANES.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_RED_CANDY_CANES = ITEMS.register("winter_star_red_candy_canes",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_RED_CANDY_CANES.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_GREEN_CANDY_CANES = ITEMS.register("winter_star_green_candy_canes",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_GREEN_CANDY_CANES.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_PURPLE_GIFT_BOX = ITEMS.register("winter_star_purple_gift_box",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_PURPLE_GIFT_BOX.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_RED_GIFT_BOX = ITEMS.register("winter_star_red_gift_box",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_RED_GIFT_BOX.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_GREEN_GIFT_BOX = ITEMS.register("winter_star_green_gift_box",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_GREEN_GIFT_BOX.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WINTER_STAR_BLUE_GIFT_BOX = ITEMS.register("winter_star_blue_gift_box",
                        () -> new StardewBlockItem(ModBlocks.WINTER_STAR_BLUE_GIFT_BOX.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));



        public static final DeferredItem<Item> FAIR_WHEEL = ITEMS.register("fair_wheel",
                        () -> new StardewBlockItem(ModBlocks.FAIR_WHEEL.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SUIT_OF_ARMOR = ITEMS.register("suit_of_armor",
                        () -> new StardewBlockItem(ModBlocks.SUIT_OF_ARMOR.get(), "stardewcraft.type.festival_decoration", 50,
                                        "item.stardewcraft.suit_of_armor.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STONE_PARROT = ITEMS.register("stone_parrot",
                        () -> new StardewBlockItem(ModBlocks.STONE_PARROT.get(), "stardewcraft.type.festival_decoration", 50,
                                        "item.stardewcraft.stone_parrot.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LOG_SECTION = ITEMS.register("log_section",
                        () -> new StardewBlockItem(ModBlocks.LOG_SECTION.get(), "stardewcraft.type.festival_decoration", 175,
                                        "item.stardewcraft.log_section.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STONE_OWL_DECORATIVE = ITEMS.register("stone_owl_decorative",
                        () -> new StardewBlockItem(ModBlocks.STONE_OWL_DECORATIVE.get(), "stardewcraft.type.festival_decoration", 50,
                                        "item.stardewcraft.stone_owl_decorative.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> STONE_FROG = ITEMS.register("stone_frog",
                        () -> new StardewBlockItem(ModBlocks.STONE_FROG.get(), "stardewcraft.type.festival_decoration", 50,
                                        "item.stardewcraft.stone_frog.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FAIR_GRAVE_STONE = ITEMS.register("fair_grave_stone",
                        () -> new StardewBlockItem(ModBlocks.FAIR_GRAVE_STONE.get(), "stardewcraft.type.festival_decoration", -1,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SPIRIT_EVE_SPIDER_STATUE = ITEMS.register("spirit_eve_spider_statue",
                        () -> new StardewBlockItem(ModBlocks.SPIRIT_EVE_SPIDER_STATUE.get(), "stardewcraft.type.festival_decoration", -1,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SPIRIT_EVE_JACK_O_LANTERN = ITEMS.register("spirit_eve_jack_o_lantern",
                        () -> new StardewBlockItem(ModBlocks.SPIRIT_EVE_JACK_O_LANTERN.get(), "stardewcraft.type.festival_decoration", -1,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FAIR_GRILL = ITEMS.register("fair_grill",
                        () -> new StardewBlockItem(ModBlocks.FAIR_GRILL.get(), "stardewcraft.type.festival_decoration", -1,
                                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PLUSH_BUNNY = ITEMS.register("plush_bunny",
                        () -> new StardewBlockItem(ModBlocks.PLUSH_BUNNY.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> LAWN_FLAMINGO = ITEMS.register("lawn_flamingo",
                        () -> new StardewBlockItem(ModBlocks.LAWN_FLAMINGO.get(), "stardewcraft.type.festival_decoration", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> DESERT_FESTOON_POST = ITEMS.register("desert_festoon_post",
                        () -> new StardewBlockItem(ModBlocks.DESERT_FESTOON_POST.get(), "stardewcraft.type.festival_decoration", -1,
                                        "item.stardewcraft.desert_festoon_post.desc", new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> MEDICAL_PRIVACY_SCREEN = ITEMS.register("medical_privacy_screen",
                        () -> new MedicalPrivacyScreenItem(ModBlocks.MEDICAL_PRIVACY_SCREEN.get(), blockItemProps()));

        public static final DeferredItem<Item> HOLIDAY_RIBBON_POST = ITEMS.register("holiday_ribbon_post",
                        () -> new StardewBlockItem(ModBlocks.HOLIDAY_RIBBON_POST.get(), "stardewcraft.type.festival_decoration", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SPRUCE_COUNTER = ITEMS.register("spruce_counter",
                        () -> new StardewBlockItem(ModBlocks.SPRUCE_COUNTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> OAK_ROUND_TABLE = ITEMS.register("oak_round_table",
                        () -> new StardewBlockItem(ModBlocks.OAK_ROUND_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TABLE_LANTERN = ITEMS.register("table_lantern",
                        () -> new StardewBlockItem(ModBlocks.TABLE_LANTERN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SAMS_BOOMBOX = ITEMS.register("sams_boombox",
                        () -> new StardewBlockItem(ModBlocks.SAMS_BOOMBOX.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> JUKEBOX = ITEMS.register("jukebox",
                        () -> new StardewBlockItem(ModBlocks.JUKEBOX.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PINK_TABLECLOTH = ITEMS.register("pink_tablecloth",
                        () -> new com.stardew.craft.item.furniture.PinkTableclothItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> SKY_BLUE_TABLECLOTH = ITEMS.register("sky_blue_tablecloth",
                        () -> new com.stardew.craft.item.furniture.SkyBlueTableclothItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> FLORAL_TABLECLOTH = ITEMS.register("floral_tablecloth",
                        () -> new com.stardew.craft.item.furniture.FloralTableclothItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BLANK_TABLECLOTH = ITEMS.register("blank_tablecloth",
                        () -> new com.stardew.craft.item.furniture.BlankTableclothItem(new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> WALLPAPER_BLOCK = ITEMS.register("wallpaper_block",
                        () -> new WallpaperBlockItem(ModBlocks.getWallpaperStyleBlock("0").get(), "stardewcraft.type.utility",
                                        new Item.Properties().stacksTo(999)));

        public static final java.util.Map<String, DeferredItem<Item>> WALLPAPER_STYLE_ITEMS = registerWallpaperStyleItems();

        public static final DeferredItem<Item> FLOORING_BLOCK = ITEMS.register("flooring_block",
                        () -> new StardewBlockItem(ModBlocks.FLOORING_BLOCK.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(999)));

        // 鍦板浘瑁呴グ锛氱毊鍩冨皵鍟嗗簵锛堢涓€鎵癸級
        public static final DeferredItem<Item> SHOP_BASKET = ITEMS.register("shop_basket",
                        () -> new StardewBlockItem(ModBlocks.SHOP_BASKET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_PACK_BOX = ITEMS.register("shop_pack_box",
                        () -> new StardewBlockItem(ModBlocks.SHOP_PACK_BOX.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_COUNTER_1 = ITEMS.register("shop_counter_1",
                        () -> new StardewBlockItem(ModBlocks.SHOP_COUNTER_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_COUNTER_2 = ITEMS.register("shop_counter_2",
                        () -> new StardewBlockItem(ModBlocks.SHOP_COUNTER_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_COUNTER_3 = ITEMS.register("shop_counter_3",
                        () -> new StardewBlockItem(ModBlocks.SHOP_COUNTER_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_DISPLAY_GOODS = ITEMS.register("joja_display_goods",
                        () -> new JojaDisplayGoodsItem(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUPERMARKET_SHELF_1 = ITEMS.register("supermarket_shelf_1",
                        () -> new com.stardew.craft.block.decor.JojaShelfItem(false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUPERMARKET_SHELF_2 = ITEMS.register("supermarket_shelf_2",
                        () -> new com.stardew.craft.block.decor.JojaShelfItem(true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_SUPERMARKET_CRATE = ITEMS.register("joja_supermarket_crate",
                        () -> new StardewBlockItem(ModBlocks.JOJA_SUPERMARKET_CRATE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUPERMARKET_CART = ITEMS.register("supermarket_cart",
                        () -> new StardewBlockItem(ModBlocks.SUPERMARKET_CART.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOPPING_BASKET = ITEMS.register("shopping_basket",
                        () -> new StardewBlockItem(ModBlocks.SHOPPING_BASKET.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUPERMARKET_FREEZER = ITEMS.register("supermarket_freezer",
                        () -> new StardewBlockItem(ModBlocks.SUPERMARKET_FREEZER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_SHIPPING_BIN = ITEMS.register("shop_shipping_bin",
                        () -> new StardewBlockItem(ModBlocks.SHOP_SHIPPING_BIN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final java.util.List<DeferredItem<WallPanelItem>> WALL_PANELS = WallPanelItem.registerVariants();

        public static final java.util.List<DeferredItem<FloorDividerItem>> FLOOR_DIVIDERS = FloorDividerItem.registerVariants();

        public static final DeferredItem<Item> CARPET_1 = ITEMS.register("carpet_1",
                        () -> new StardewBlockItem(ModBlocks.CARPET_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_2 = ITEMS.register("carpet_2",
                        () -> new StardewBlockItem(ModBlocks.CARPET_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_3 = ITEMS.register("carpet_3",
                        () -> new StardewBlockItem(ModBlocks.CARPET_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_4 = ITEMS.register("carpet_4",
                        () -> new StardewBlockItem(ModBlocks.CARPET_4.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_5 = ITEMS.register("carpet_5",
                        () -> new StardewBlockItem(ModBlocks.CARPET_5.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_6 = ITEMS.register("carpet_6",
                        () -> new StardewBlockItem(ModBlocks.CARPET_6.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_7 = ITEMS.register("carpet_7",
                        () -> new StardewBlockItem(ModBlocks.CARPET_7.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WIZARD_STONE_FLOORING = ITEMS.register("wizard_stone_flooring",
                        () -> new StardewBlockItem(ModBlocks.WIZARD_STONE_FLOORING.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WOODCUT_RUG = ITEMS.register("woodcut_rug",
                        () -> new StardewBlockItem(ModBlocks.WOODCUT_RUG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_8 = ITEMS.register("carpet_8",
                        () -> new StardewBlockItem(ModBlocks.CARPET_8.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_9 = ITEMS.register("carpet_9",
                        () -> new StardewBlockItem(ModBlocks.CARPET_9.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_10 = ITEMS.register("carpet_10",
                        () -> new StardewBlockItem(ModBlocks.CARPET_10.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_11 = ITEMS.register("carpet_11",
                        () -> new StardewBlockItem(ModBlocks.CARPET_11.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_12 = ITEMS.register("carpet_12",
                        () -> new StardewBlockItem(ModBlocks.CARPET_12.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_13 = ITEMS.register("carpet_13",
                        () -> new StardewBlockItem(ModBlocks.CARPET_13.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_14 = ITEMS.register("carpet_14",
                        () -> new StardewBlockItem(ModBlocks.CARPET_14.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_15 = ITEMS.register("carpet_15",
                        () -> new StardewBlockItem(ModBlocks.CARPET_15.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_16 = ITEMS.register("carpet_16",
                        () -> new StardewBlockItem(ModBlocks.CARPET_16.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_17 = ITEMS.register("carpet_17",
                        () -> new StardewBlockItem(ModBlocks.CARPET_17.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_18 = ITEMS.register("carpet_18",
                        () -> new StardewBlockItem(ModBlocks.CARPET_18.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_19 = ITEMS.register("carpet_19",
                        () -> new StardewBlockItem(ModBlocks.CARPET_19.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_20 = ITEMS.register("carpet_20",
                        () -> new StardewBlockItem(ModBlocks.CARPET_20.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CARPET_21 = ITEMS.register("carpet_21",
                        () -> new StardewBlockItem(ModBlocks.CARPET_21.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_HANGING_SMALL_A = ITEMS.register("wall_hanging_small_a",
                        () -> new StardewBlockItem(ModBlocks.WALL_HANGING_SMALL_A.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_NOTICE_BOARD_SMALL = ITEMS.register("wall_notice_board_small",
                        () -> new StardewBlockItem(ModBlocks.WALL_NOTICE_BOARD_SMALL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_HANGING_SMALL_B = ITEMS.register("wall_hanging_small_b",
                        () -> new StardewBlockItem(ModBlocks.WALL_HANGING_SMALL_B.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_BULLETIN_NOTES = ITEMS.register("wall_bulletin_notes",
                        () -> new StardewBlockItem(ModBlocks.WALL_BULLETIN_NOTES.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_HANGING_STRIP = ITEMS.register("wall_hanging_strip",
                        () -> new StardewBlockItem(ModBlocks.WALL_HANGING_STRIP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_SWITCH_PANEL = ITEMS.register("wall_switch_panel",
                        () -> new StardewBlockItem(ModBlocks.WALL_SWITCH_PANEL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_HANGING_TRIPTYCH = ITEMS.register("wall_hanging_triptych",
                        () -> new StardewBlockItem(ModBlocks.WALL_HANGING_TRIPTYCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_HANGING_ORNAMENT = ITEMS.register("wall_hanging_ornament",
                        () -> new StardewBlockItem(ModBlocks.WALL_HANGING_ORNAMENT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_NOTICE_BOARD_MEDIUM = ITEMS.register("wall_notice_board_medium",
                        () -> new StardewBlockItem(ModBlocks.WALL_NOTICE_BOARD_MEDIUM.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_FRAME_WIDE = ITEMS.register("wall_frame_wide",
                        () -> new StardewBlockItem(ModBlocks.WALL_FRAME_WIDE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_FRAME_DOUBLE = ITEMS.register("wall_frame_double",
                        () -> new StardewBlockItem(ModBlocks.WALL_FRAME_DOUBLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_STICKY_NOTES = ITEMS.register("wall_sticky_notes",
                        () -> new StardewBlockItem(ModBlocks.WALL_STICKY_NOTES.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_POSTER_GAMEPAD = ITEMS.register("wall_poster_gamepad",
                        () -> new StardewBlockItem(ModBlocks.WALL_POSTER_GAMEPAD.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_POSTER_DOLPHIN = ITEMS.register("wall_poster_dolphin",
                        () -> new StardewBlockItem(ModBlocks.WALL_POSTER_DOLPHIN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_POSTER_GAME_CHARACTER = ITEMS.register("wall_poster_game_character",
                        () -> new StardewBlockItem(ModBlocks.WALL_POSTER_GAME_CHARACTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_OUTLET = ITEMS.register("wall_outlet",
                        () -> new StardewBlockItem(ModBlocks.WALL_OUTLET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_PHOTO_WHITE_HALL = ITEMS.register("wall_photo_white_hall",
                        () -> new StardewBlockItem(ModBlocks.WALL_PHOTO_WHITE_HALL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_BLACKSMITH_SIGN = ITEMS.register("wall_blacksmith_sign",
                        () -> new StardewBlockItem(ModBlocks.WALL_BLACKSMITH_SIGN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_BLACKSMITH_HAMMERS = ITEMS.register("wall_blacksmith_hammers",
                        () -> new StardewBlockItem(ModBlocks.WALL_BLACKSMITH_HAMMERS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FIRST_PAINTING = ITEMS.register("first_painting",
                        () -> new StardewBlockItem(ModBlocks.FIRST_PAINTING.get(), "stardewcraft.type.furniture_painting", 500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SQUID_KID_PAINTING = ITEMS.register("squid_kid_painting",
                        () -> new StardewBlockItem(ModBlocks.SQUID_KID_PAINTING.get(), "stardewcraft.type.furniture_painting", 500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MOUNTED_TROUT = ITEMS.register("mounted_trout",
                        () -> new StardewBlockItem(ModBlocks.MOUNTED_TROUT.get(), "stardewcraft.type.furniture_painting", 500,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CEILING_FLAGS = ITEMS.register("ceiling_flags",
                () -> new StardewBlockItem(ModBlocks.CEILING_FLAGS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> QUEEN_OF_THE_GEM_SEA = ITEMS.register("queen_of_the_gem_sea",
                        () -> new StardewBlockItem(ModBlocks.QUEEN_OF_THE_GEM_SEA.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DECORATIVE_LANTERN = ITEMS.register("decorative_lantern",
                        () -> new StardewBlockItem(ModBlocks.DECORATIVE_LANTERN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SMALL_CRYSTAL = ITEMS.register("small_crystal",
                        () -> new StardewBlockItem(ModBlocks.SMALL_CRYSTAL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MINERS_CREST = ITEMS.register("miners_crest",
                        () -> new StardewBlockItem(ModBlocks.MINERS_CREST.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HANGING_SHIELD = ITEMS.register("hanging_shield",
                        () -> new StardewBlockItem(ModBlocks.HANGING_SHIELD.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> NEEDLEPOINT_FLOWER = ITEMS.register("needlepoint_flower",
                        () -> new StardewBlockItem(ModBlocks.NEEDLEPOINT_FLOWER.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LITTLE_PHOTOS = ITEMS.register("little_photos",
                        () -> new StardewBlockItem(ModBlocks.LITTLE_PHOTOS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> A_NIGHT_ON_ECO_HILL = ITEMS.register("a_night_on_eco_hill",
                        () -> new StardewBlockItem(ModBlocks.A_NIGHT_ON_ECO_HILL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PIG_PAINTING = ITEMS.register("pig_painting",
                        () -> new StardewBlockItem(ModBlocks.PIG_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WITCH_BROOM = ITEMS.register("witch_broom",
                        () -> new StardewBlockItem(ModBlocks.WITCH_BROOM.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HANGING_FISH = ITEMS.register("hanging_fish",
                        () -> new StardewBlockItem(ModBlocks.HANGING_FISH.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JADE_HILLS = ITEMS.register("jade_hills",
                        () -> new StardewBlockItem(ModBlocks.JADE_HILLS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BURNT_OFFERING = ITEMS.register("burnt_offering",
                        () -> new StardewBlockItem(ModBlocks.BURNT_OFFERING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PRIMAL_MOTION = ITEMS.register("primal_motion",
                        () -> new StardewBlockItem(ModBlocks.PRIMAL_MOTION.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HIGHWAY_89 = ITEMS.register("highway_89",
                        () -> new StardewBlockItem(ModBlocks.HIGHWAY_89.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SPIRES = ITEMS.register("spires",
                        () -> new StardewBlockItem(ModBlocks.SPIRES.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUN_44 = ITEMS.register("sun_44",
                        () -> new StardewBlockItem(ModBlocks.SUN_44.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUN_45 = ITEMS.register("sun_45",
                        () -> new StardewBlockItem(ModBlocks.SUN_45.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LITTLE_TREE = ITEMS.register("little_tree",
                        () -> new StardewBlockItem(ModBlocks.LITTLE_TREE.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> THE_MUZZAMAROO = ITEMS.register("the_muzzamaroo",
                        () -> new StardewBlockItem(ModBlocks.THE_MUZZAMAROO.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PATHWAYS = ITEMS.register("pathways",
                        () -> new StardewBlockItem(ModBlocks.PATHWAYS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VANILLA_VILLA = ITEMS.register("vanilla_villa",
                        () -> new StardewBlockItem(ModBlocks.VANILLA_VILLA.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> KITEMASTER_95 = ITEMS.register("kitemaster_95",
                        () -> new StardewBlockItem(ModBlocks.KITEMASTER_95.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DANCING_GRASS = ITEMS.register("dancing_grass",
                        () -> new StardewBlockItem(ModBlocks.DANCING_GRASS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VGA_PARADISE = ITEMS.register("vga_paradise",
                        () -> new StardewBlockItem(ModBlocks.VGA_PARADISE.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALLFLOWER_PAL = ITEMS.register("wallflower_pal",
                        () -> new StardewBlockItem(ModBlocks.WALLFLOWER_PAL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CALICO_FALLS = ITEMS.register("calico_falls",
                        () -> new StardewBlockItem(ModBlocks.CALICO_FALLS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SKULL_POSTER = ITEMS.register("skull_poster",
                        () -> new StardewBlockItem(ModBlocks.SKULL_POSTER.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_COLA_LIGHT = ITEMS.register("joja_cola_light",
                        () -> new StardewBlockItem(ModBlocks.JOJA_COLA_LIGHT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOAT_PAINTING = ITEMS.register("boat_painting",
                        () -> new StardewBlockItem(ModBlocks.BOAT_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VISTA_PAINTING = ITEMS.register("vista_painting",
                        () -> new StardewBlockItem(ModBlocks.VISTA_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_CACTUS = ITEMS.register("wall_cactus",
                        () -> new StardewBlockItem(ModBlocks.WALL_CACTUS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_BASKET = ITEMS.register("wall_basket",
                        () -> new StardewBlockItem(ModBlocks.WALL_BASKET.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PYRAMID_DECAL = ITEMS.register("pyramid_decal",
                        () -> new StardewBlockItem(ModBlocks.PYRAMID_DECAL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLUEBERRIES_PAINTING = ITEMS.register("blueberries_painting",
                        () -> new StardewBlockItem(ModBlocks.BLUEBERRIES_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MONSTER_DANGLERS = ITEMS.register("monster_danglers",
                        () -> new StardewBlockItem(ModBlocks.MONSTER_DANGLERS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WORLD_MAP = ITEMS.register("world_map",
                        () -> new StardewBlockItem(ModBlocks.WORLD_MAP.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLUE_CITY = ITEMS.register("blue_city",
                        () -> new StardewBlockItem(ModBlocks.BLUE_CITY.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RED_EAGLE = nightMarketPainting("red_eagle", ModBlocks.RED_EAGLE);
        public static final DeferredItem<Item> PORTRAIT_OF_A_MERMAID = nightMarketPainting("portrait_of_a_mermaid", ModBlocks.PORTRAIT_OF_A_MERMAID);
        public static final DeferredItem<Item> SOLAR_KINGDOM = nightMarketPainting("solar_kingdom", ModBlocks.SOLAR_KINGDOM);
        public static final DeferredItem<Item> CLOUDS = nightMarketPainting("clouds", ModBlocks.CLOUDS);
        public static final DeferredItem<Item> THOUSAND_YEARS_FROM_NOW = nightMarketPainting("1000_years_from_now", ModBlocks.THOUSAND_YEARS_FROM_NOW);
        public static final DeferredItem<Item> THREE_TREES = nightMarketPainting("three_trees", ModBlocks.THREE_TREES);
        public static final DeferredItem<Item> THE_SERPENT = nightMarketPainting("the_serpent", ModBlocks.THE_SERPENT);
        public static final DeferredItem<Item> TROPICAL_FISH_173 = nightMarketPainting("tropical_fish_173", ModBlocks.TROPICAL_FISH_173);
        public static final DeferredItem<Item> LAND_OF_CLAY = nightMarketPainting("land_of_clay", ModBlocks.LAND_OF_CLAY);

        private static DeferredItem<Item> nightMarketPainting(String name, DeferredBlock<?> block) {
                return ITEMS.register(name,
                                () -> new StardewBlockItem(block.get(), "stardewcraft.type.furniture_painting", 1000,
                                                new Item.Properties().stacksTo(999)));
        }
        public static final DeferredItem<Item> SHOP_WINDOW_1 = ITEMS.register("shop_window_1",
                        () -> new StardewBlockItem(ModBlocks.SHOP_WINDOW_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHOP_WINDOW_2 = ITEMS.register("shop_window_2",
                        () -> new StardewBlockItem(ModBlocks.SHOP_WINDOW_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FIREPLACE_LARGE = ITEMS.register("fireplace_large",
                        () -> new StardewBlockItem(ModBlocks.BRICK_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)) {
                                @Override public void registerBlocks(java.util.Map<Block, Item> byBlock, Item item) {
                                        super.registerBlocks(byBlock, item);
                                        byBlock.put(ModBlocks.FIREPLACE_LARGE.get(), item);
                                }

                                @Override public void removeFromBlockToItemMap(java.util.Map<Block, Item> byBlock, Item item) {
                                        super.removeFromBlockToItemMap(byBlock, item);
                                        byBlock.remove(ModBlocks.FIREPLACE_LARGE.get(), item);
                                }
                        });
        public static final DeferredItem<Item> COMMUNITY_REWARDS_CHEST = ITEMS.register("community_rewards_chest",
                () -> new StardewBlockItem(ModBlocks.COMMUNITY_REWARDS_CHEST.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COMMUNITY_BULLETIN_BOARD = ITEMS.register("community_bulletin_board",
                () -> new StardewBlockItem(ModBlocks.COMMUNITY_BULLETIN_BOARD.get(), "stardewcraft.type.furniture", -1,
                        new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> COMMUNITY_FIREPLACE = ITEMS.register("community_fireplace",
                () -> new StardewBlockItem(ModBlocks.COMMUNITY_FIREPLACE.get(), "stardewcraft.type.furniture", -1,
                        "block.stardewcraft.community_fireplace.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONSAI_1 = ITEMS.register("bonsai_1",
                        () -> new StardewBlockItem(ModBlocks.BONSAI_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONSAI_2 = ITEMS.register("bonsai_2",
                        () -> new StardewBlockItem(ModBlocks.BONSAI_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONSAI_3 = ITEMS.register("bonsai_3",
                        () -> new StardewBlockItem(ModBlocks.BONSAI_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONSAI_4 = ITEMS.register("bonsai_4",
                        () -> new StardewBlockItem(ModBlocks.BONSAI_4.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONSAI_5_WALL = ITEMS.register("bonsai_5_wall",
                        () -> new StardewBlockItem(ModBlocks.BONSAI_5_WALL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONSAI_BUSH = ITEMS.register("bonsai_bush",
                        () -> new StardewBlockItem(ModBlocks.BONSAI_BUSH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COMPUTER = ITEMS.register("computer",
                        () -> new StardewBlockItem(ModBlocks.COMPUTER.get(), "stardewcraft.type.furniture", -1,
                                "block.stardewcraft.computer.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DESK_MOUSEPAD = ITEMS.register("desk_mousepad",
                        () -> new DeskMousepadItem(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SAILBOAT = ITEMS.register("sailboat",
                        () -> new StardewBlockItem(ModBlocks.SAILBOAT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DRESSER_1 = ITEMS.register("dresser_1",
                        () -> new StardewBlockItem(ModBlocks.DRESSER_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DRESSER_2 = ITEMS.register("dresser_2",
                        () -> new StardewBlockItem(ModBlocks.DRESSER_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DRESSER_3 = ITEMS.register("dresser_3",
                        () -> new StardewBlockItem(ModBlocks.DRESSER_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> REDWOOD_WARDROBE = ITEMS.register("redwood_wardrobe",
                        () -> new StardewBlockItem(ModBlocks.REDWOOD_WARDROBE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALNUT_WARDROBE = ITEMS.register("walnut_wardrobe",
                        () -> new StardewBlockItem(ModBlocks.WALNUT_WARDROBE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OAK_WARDROBE = ITEMS.register("oak_wardrobe",
                        () -> new StardewBlockItem(ModBlocks.OAK_WARDROBE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WEIGHT_BENCH = ITEMS.register("weight_bench",
                        () -> new StardewBlockItem(ModBlocks.WEIGHT_BENCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HAND_WEIGHTS = ITEMS.register("hand_weights",
                        () -> new StardewBlockItem(ModBlocks.HAND_WEIGHTS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TRAINING_BALL = ITEMS.register("training_ball",
                        () -> new StardewBlockItem(ModBlocks.TRAINING_BALL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OAK_BEDSIDE_CABINET = ITEMS.register("oak_bedside_cabinet",
                        () -> new StardewBlockItem(ModBlocks.OAK_BEDSIDE_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OAK_DRESSER = ITEMS.register("oak_dresser",
                        () -> new StardewBlockItem(ModBlocks.OAK_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> REDWOOD_BEDSIDE_CABINET = ITEMS.register("redwood_bedside_cabinet",
                        () -> new StardewBlockItem(ModBlocks.REDWOOD_BEDSIDE_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> REDWOOD_DRESSER = ITEMS.register("redwood_dresser",
                        () -> new StardewBlockItem(ModBlocks.REDWOOD_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALNUT_BEDSIDE_CABINET = ITEMS.register("walnut_bedside_cabinet",
                        () -> new StardewBlockItem(ModBlocks.WALNUT_BEDSIDE_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALNUT_DRESSER = ITEMS.register("walnut_dresser",
                        () -> new StardewBlockItem(ModBlocks.WALNUT_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WOOD_BUNDLE = ITEMS.register("wood_bundle",
                        () -> new StardewBlockItem(ModBlocks.WOOD_BUNDLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CC_SHIP_ANCHOR = ITEMS.register("cc_ship_anchor",
                        () -> new StardewBlockItem(ModBlocks.CC_SHIP_ANCHOR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SODA_MACHINE = ITEMS.register("soda_machine",
                        () -> new StardewBlockItem(ModBlocks.SODA_MACHINE.get(), "stardewcraft.type.utility", 0,
                                        "block.stardewcraft.soda_machine.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STARDEW_HERO_TROPHY = ITEMS.register("stardew_hero_trophy",
                        () -> new StardewBlockItem(ModBlocks.STARDEW_HERO_TROPHY.get(), "stardewcraft.type.furniture", 0,
                                        "block.stardewcraft.stardew_hero_trophy.desc", new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BARREL = ITEMS.register("barrel",
                        () -> new StardewBlockItem(ModBlocks.BARREL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> POTTED_PLANT_1 = ITEMS.register("potted_plant_1",
                        () -> new StardewBlockItem(ModBlocks.POTTED_PLANT_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> POTTED_PLANT_2 = ITEMS.register("potted_plant_2",
                        () -> new StardewBlockItem(ModBlocks.POTTED_PLANT_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> POTTED_PLANT_3 = ITEMS.register("potted_plant_3",
                        () -> new StardewBlockItem(ModBlocks.POTTED_PLANT_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> POTTED_PLANT_4 = ITEMS.register("potted_plant_4",
                        () -> new StardewBlockItem(ModBlocks.POTTED_PLANT_4.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> POTTED_PLANT_5 = ITEMS.register("potted_plant_5",
                        () -> new StardewBlockItem(ModBlocks.POTTED_PLANT_5.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> POTTED_PLANT_6 = ITEMS.register("potted_plant_6",
                        () -> new StardewBlockItem(ModBlocks.POTTED_PLANT_6.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SHRINE = ITEMS.register("shrine",
                        () -> new StardewBlockItem(ModBlocks.SHRINE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
        // ── 稻草人 / Rarecrow（item type=stardewcraft.type.scarecrow） ──
        public static final DeferredItem<Item> SCARECROW_0 = ITEMS.register("scarecrow_0",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_0.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_1 = ITEMS.register("scarecrow_1",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_1.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_2 = ITEMS.register("scarecrow_2",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_2.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_3 = ITEMS.register("scarecrow_3",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_3.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_4 = ITEMS.register("scarecrow_4",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_4.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_5 = ITEMS.register("scarecrow_5",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_5.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_6 = ITEMS.register("scarecrow_6",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_6.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_7 = ITEMS.register("scarecrow_7",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_7.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_8 = ITEMS.register("scarecrow_8",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_8.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SCARECROW_9 = ITEMS.register("scarecrow_9",
                        () -> new StardewBlockItem(ModBlocks.SCARECROW_9.get(), "stardewcraft.type.scarecrow", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JUNIMO_HUT_DECOR = ITEMS.register("junimo_hut_decor",
                        () -> new StardewBlockItem(ModBlocks.JUNIMO_HUT_DECOR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> INDUSTRIAL_PIPE = ITEMS.register("industrial_pipe",
                        () -> new StardewBlockItem(ModBlocks.INDUSTRIAL_PIPE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TOPIARY_TREE = ITEMS.register("topiary_tree",
                        () -> new StardewBlockItem(ModBlocks.TOPIARY_TREE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OBSIDIAN_VASE = ITEMS.register("obsidian_vase",
                        () -> new StardewBlockItem(ModBlocks.OBSIDIAN_VASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SINGING_STONE = ITEMS.register("singing_stone",
                        () -> new StardewBlockItem(ModBlocks.SINGING_STONE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SLOTH_SKELETON_LEFT = ITEMS.register("sloth_skeleton_left",
                        () -> new StardewBlockItem(ModBlocks.SLOTH_SKELETON_LEFT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SLOTH_SKELETON_MIDDLE = ITEMS.register("sloth_skeleton_middle",
                        () -> new StardewBlockItem(ModBlocks.SLOTH_SKELETON_MIDDLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SLOTH_SKELETON_RIGHT = ITEMS.register("sloth_skeleton_right",
                        () -> new StardewBlockItem(ModBlocks.SLOTH_SKELETON_RIGHT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SKELETON_DISPLAY = ITEMS.register("skeleton_display",
                        () -> new StardewBlockItem(ModBlocks.SKELETON_DISPLAY.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOJA_CRATE = ITEMS.register("joja_crate",
            () -> new StardewBlockItem(ModBlocks.JOJA_CRATE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STACKED_JOJA_CRATES = ITEMS.register("stacked_joja_crates",
            () -> new StardewBlockItem(ModBlocks.STACKED_JOJA_CRATES.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_VAULT = ITEMS.register("joja_vault",
            () -> new StardewBlockItem(ModBlocks.JOJA_VAULT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_COLA_TEA_TABLE = ITEMS.register("joja_cola_tea_table",
            () -> new StardewBlockItem(ModBlocks.JOJA_COLA_TEA_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LARGE_JOJA_CRATE = ITEMS.register("large_joja_crate",
            () -> new StardewBlockItem(ModBlocks.LARGE_JOJA_CRATE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_SHOPPING_CART = ITEMS.register("joja_shopping_cart",
            () -> new StardewBlockItem(ModBlocks.JOJA_SHOPPING_CART.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CASH_REGISTER = ITEMS.register("cash_register",
            () -> new StardewBlockItem(ModBlocks.CASH_REGISTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_COLA_CANS = ITEMS.register("joja_cola_cans",
            () -> new StardewBlockItem(ModBlocks.JOJA_COLA_CANS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_COLA_FRIDGE = ITEMS.register("joja_cola_fridge",
            () -> new StardewBlockItem(ModBlocks.JOJA_COLA_FRIDGE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CATALOGUE_CAULDRON = ITEMS.register("catalogue_cauldron",
            () -> new StardewBlockItem(ModBlocks.CATALOGUE_CAULDRON.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_STUDY = ITEMS.register("wizard_study",
            () -> new StardewBlockItem(ModBlocks.WIZARD_STUDY.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_TEA_TABLE = ITEMS.register("wizard_tea_table",
            () -> new StardewBlockItem(ModBlocks.WIZARD_TEA_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_BOOK_STACK = ITEMS.register("small_book_stack",
            () -> new StardewBlockItem(ModBlocks.SMALL_BOOK_STACK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOOK_STACK = ITEMS.register("book_stack",
            () -> new StardewBlockItem(ModBlocks.BOOK_STACK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LARGE_BOOK_STACK = ITEMS.register("large_book_stack",
            () -> new StardewBlockItem(ModBlocks.LARGE_BOOK_STACK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_BOOK_PILE = ITEMS.register("small_book_pile",
            () -> new StardewBlockItem(ModBlocks.SMALL_BOOK_PILE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOOK_PILE = ITEMS.register("book_pile",
            () -> new StardewBlockItem(ModBlocks.BOOK_PILE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LARGE_BOOK_PILE = ITEMS.register("large_book_pile",
            () -> new StardewBlockItem(ModBlocks.LARGE_BOOK_PILE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> COUPLE_ELIXIRS = ITEMS.register("couple_elixirs",
            () -> new StardewBlockItem(ModBlocks.COUPLE_ELIXIRS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ELIXIR_BUNDLE = ITEMS.register("elixir_bundle",
            () -> new StardewBlockItem(ModBlocks.ELIXIR_BUNDLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ELIXIR_TABLE = ITEMS.register("elixir_table",
            () -> new StardewBlockItem(ModBlocks.ELIXIR_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LONG_ELIXIR_TABLE = ITEMS.register("long_elixir_table",
            () -> new StardewBlockItem(ModBlocks.LONG_ELIXIR_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CRYSTAL_BALL = ITEMS.register("crystal_ball",
            () -> new StardewBlockItem(ModBlocks.CRYSTAL_BALL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_BOOK = ITEMS.register("wizard_book",
            () -> new StardewBlockItem(ModBlocks.WIZARD_BOOK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> FALLEN_WIZARD_BOOK = ITEMS.register("fallen_wizard_book",
            () -> new StardewBlockItem(ModBlocks.FALLEN_WIZARD_BOOK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SLEEPING_JUNIMO = ITEMS.register("sleeping_junimo",
            () -> new StardewBlockItem(ModBlocks.SLEEPING_JUNIMO.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LARGE_JUNIMO_HUT = ITEMS.register("large_junimo_hut",
            () -> new StardewBlockItem(ModBlocks.LARGE_JUNIMO_HUT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_JUNIMO_HUT = ITEMS.register("small_junimo_hut",
            () -> new StardewBlockItem(ModBlocks.SMALL_JUNIMO_HUT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_POT = ITEMS.register("junimo_pot",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_POT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_JUNIMO_POT = ITEMS.register("small_junimo_pot",
            () -> new StardewBlockItem(ModBlocks.SMALL_JUNIMO_POT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_BAG = ITEMS.register("junimo_bag",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_BAG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_BUNDLE_DECOR = ITEMS.register("junimo_bundle_decor",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_BUNDLE_DECOR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_TEA_TABLE = ITEMS.register("junimo_tea_table",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_TEA_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_PLAQUE = ITEMS.register("junimo_plaque",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_PLAQUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_TEA_TABLE = ITEMS.register("retro_tea_table",
            () -> new StardewBlockItem(ModBlocks.RETRO_TEA_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> GUILD_WALL_SWORD = ITEMS.register("guild_wall_sword",
            () -> new StardewBlockItem(ModBlocks.GUILD_WALL_SWORD.get(), "stardewcraft.type.furniture_painting", -1,
                    new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_HATCH = ITEMS.register("decorative_hatch",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_HATCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> IRIDIUM_KROBUS = ITEMS.register("iridium_krobus",
                        () -> new StardewBlockItem(ModBlocks.IRIDIUM_KROBUS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WUMBUS_STATUE = ITEMS.register("wumbus_statue",
                        () -> new StardewBlockItem(ModBlocks.WUMBUS_STATUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOBO_STATUE = ITEMS.register("bobo_statue",
                        () -> new StardewBlockItem(ModBlocks.BOBO_STATUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BEAR_STATUE = ITEMS.register("bear_statue",
                        () -> new StardewBlockItem(ModBlocks.BEAR_STATUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CHICKEN_DISPLAY = ITEMS.register("chicken_display",
                        () -> new StardewBlockItem(ModBlocks.CHICKEN_DISPLAY.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SMALL_PLANT = ITEMS.register("small_plant",
                        () -> new StardewBlockItem(ModBlocks.SMALL_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DECORATIVE_BOWL = ITEMS.register("decorative_bowl",
                        () -> new StardewBlockItem(ModBlocks.DECORATIVE_BOWL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> AMBER_LEAF_PLANT = ITEMS.register("amber_leaf_plant",
                        () -> new StardewBlockItem(ModBlocks.AMBER_LEAF_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ORANGE_BUD_PLANT = ITEMS.register("orange_bud_plant",
                        () -> new StardewBlockItem(ModBlocks.ORANGE_BUD_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WALL_CATALOGUE = ITEMS.register("wall_catalogue",
                        () -> new StardewBlockItem(ModBlocks.WALL_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CLOTHESLINE = ITEMS.register("clothesline",
                        () -> new LocationFurnitureItem(ModBlocks.CLOTHESLINE.get(), false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DECORATIVE_SWORD = ITEMS.register("decorative_sword",
                        () -> new StardewBlockItem(ModBlocks.DECORATIVE_SWORD.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WINE_TABLE = ITEMS.register("wine_table",
                        () -> new StardewBlockItem(ModBlocks.WINE_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SPIRITS_TABLE = ITEMS.register("spirits_table",
                        () -> new StardewBlockItem(ModBlocks.SPIRITS_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PLASTIC_LAWN_END_TABLE = ITEMS.register("plastic_lawn_end_table",
                        () -> new StardewBlockItem(ModBlocks.PLASTIC_LAWN_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TREE_COLUMN = ITEMS.register("tree_column",
                        () -> new StardewBlockItem(ModBlocks.TREE_COLUMN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ELEGANT_VASE = ITEMS.register("elegant_vase",
                        () -> new StardewBlockItem(ModBlocks.ELEGANT_VASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COAT_STAND = ITEMS.register("coat_stand",
                        () -> new LocationFurnitureItem(ModBlocks.COAT_STAND.get(), true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STANDING_GEODE = ITEMS.register("standing_geode",
                        () -> new StardewBlockItem(ModBlocks.STANDING_GEODE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CERAMIC_PILLAR = ITEMS.register("ceramic_pillar",
                        () -> new StardewBlockItem(ModBlocks.CERAMIC_PILLAR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PILLAR = ITEMS.register("pillar",
                        () -> new StardewBlockItem(ModBlocks.PILLAR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RADIO = ITEMS.register("radio",
                        () -> new StardewBlockItem(ModBlocks.RADIO.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOOK_STACK_1 = ITEMS.register("book_stack_1",
                        () -> new StardewBlockItem(ModBlocks.BOOK_STACK_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOOK_STACK_2 = ITEMS.register("book_stack_2",
                        () -> new StardewBlockItem(ModBlocks.BOOK_STACK_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOOK_STACK_3 = ITEMS.register("book_stack_3",
                        () -> new StardewBlockItem(ModBlocks.BOOK_STACK_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOOKSHELF_WALL = ITEMS.register("bookshelf_wall",
                        () -> new StardewBlockItem(ModBlocks.BOOKSHELF_WALL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOOKSHELF_TALL_1 = ITEMS.register("bookshelf_tall_1",
                        () -> new StardewBlockItem(ModBlocks.BOOKSHELF_TALL_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BOOKSHELF_TALL_2 = ITEMS.register("bookshelf_tall_2",
                        () -> new StardewBlockItem(ModBlocks.BOOKSHELF_TALL_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

        
    
    // 宸ュ叿 - 闀板垁
    public static final DeferredItem<Item> SCYTHE = ITEMS.register("scythe",
            () -> new ScytheItem(ScytheItem.Tier.NORMAL, new Item.Properties()));

    public static final DeferredItem<Item> GOLDEN_SCYTHE = ITEMS.register("golden_scythe",
            () -> new ScytheItem(ScytheItem.Tier.GOLD, new Item.Properties()));

    public static final DeferredItem<Item> IRIDIUM_SCYTHE = ITEMS.register("iridium_scythe",
            () -> new ScytheItem(ScytheItem.Tier.IRIDIUM, new Item.Properties()));

    // 宸ュ叿 - 鐣滅墽宸ュ叿锛堝崰妯★紝鏃犺€愪箙锛?
    public static final DeferredItem<Item> MILK_PAIL = ITEMS.register("milk_pail",
            () -> new SimpleStardewItem("stardewcraft.type.tool", -1, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> SHEARS = ITEMS.register("shears",
            () -> new SimpleStardewItem("stardewcraft.type.tool", -1, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> AUTOFEED_TROUGH_UPGRADER = ITEMS.register("autofeed_trough_upgrader",
            () -> new AutoFeedTroughUpgraderItem(new Item.Properties().stacksTo(64)));

    public static final DeferredItem<Item> PAINTBRUSH = ITEMS.register("paintbrush",
            () -> new PaintbrushItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> ROUTE_EDITOR_WAND = ITEMS.register("route_editor_wand",
            () -> new RouteEditorWandItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> POINT_PLAN_WAND = ITEMS.register("point_plan_wand",
            () -> new PointPlanWandItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> MAP_INTERACTION_POINT_WAND =
            ITEMS.register("map_interaction_point_wand",
                    () -> new PointPlanWandItem(
                            new Item.Properties().stacksTo(1),
                            PointPlanWandItem.EditorKind.MAP_INTERACTION));

    // Decoration icons are standalone items for shop/catalog usage.
    // They are intentionally hidden from creative tab population by using a non-listed type key.
    public static final DeferredItem<Item> WALLPAPER_ICON = ITEMS.register("wallpaper_icon",
            () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> FLOORING_ICON = ITEMS.register("flooring_icon",
            () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(1)));

    // Internal GenericTool-style entries used only by Clint's upgrade shop and completion flow.
    public static final DeferredItem<Item> COPPER_TRASH_CAN_UPGRADE = ITEMS.register("copper_trash_can_upgrade",
            () -> new TrashCanUpgradeItem(15, new Item.Properties()));
    public static final DeferredItem<Item> STEEL_TRASH_CAN_UPGRADE = ITEMS.register("steel_trash_can_upgrade",
            () -> new TrashCanUpgradeItem(30, new Item.Properties()));
    public static final DeferredItem<Item> GOLD_TRASH_CAN_UPGRADE = ITEMS.register("gold_trash_can_upgrade",
            () -> new TrashCanUpgradeItem(45, new Item.Properties()));
    public static final DeferredItem<Item> IRIDIUM_TRASH_CAN_UPGRADE = ITEMS.register("iridium_trash_can_upgrade",
            () -> new TrashCanUpgradeItem(60, new Item.Properties()));

    public static final DeferredItem<Item> SIGN_OF_THE_VESSEL =
            ITEMS.register("sign_of_the_vessel",
                    () -> new StardewBlockItem(ModBlocks.SIGN_OF_THE_VESSEL.get(),
                            "stardewcraft.type.furniture", 50, "stardewcraft.item.sign_of_the_vessel.description",
                            new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> STATUE_OF_ENDLESS_FORTUNE =
            ITEMS.register("statue_of_endless_fortune",
                    () -> new StardewBlockItem(
                            ModBlocks.STATUE_OF_ENDLESS_FORTUNE.get(),
                            "stardewcraft.type.utility", -1,
                            new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STATUE_OF_PERFECTION =
            ITEMS.register("statue_of_perfection",
                    () -> new StardewBlockItem(
                            ModBlocks.STATUE_OF_PERFECTION.get(),
                            "stardewcraft.type.utility", -1,
                            new Item.Properties().stacksTo(999)));

    // 宸ュ叿 - 闀愬瓙锛堟槦闇茶胺鍛藉悕锛氬熀纭€/閾?閽?閲?閾憋紱鍐呴儴 tier0-4 閫昏緫涓嶅彉锛?
    public static final DeferredItem<Item> PICKAXE = ITEMS.register("pickaxe",
            () -> new StardewPickaxeItem(0, Tiers.WOOD, 0.0F, new Item.Properties()));

    public static final DeferredItem<Item> COPPER_PICKAXE = ITEMS.register("copper_pickaxe",
            () -> new StardewPickaxeItem(1, Tiers.STONE, 0.0F, new Item.Properties()));

    public static final DeferredItem<Item> STEEL_PICKAXE = ITEMS.register("steel_pickaxe",
            () -> new StardewPickaxeItem(2, Tiers.IRON, 0.0F, new Item.Properties()));

    public static final DeferredItem<Item> GOLD_PICKAXE = ITEMS.register("gold_pickaxe",
            () -> new StardewPickaxeItem(3, Tiers.DIAMOND, 0.0F, new Item.Properties()));

    public static final DeferredItem<Item> IRIDIUM_PICKAXE = ITEMS.register("iridium_pickaxe",
            () -> new StardewPickaxeItem(4, Tiers.NETHERITE, 1.0F, new Item.Properties()));

    // 宸ュ叿 - 閿勫ご
    public static final DeferredItem<Item> HOE = ITEMS.register("hoe",
            () -> new HoeItem(HoeItem.Tier.STARTER, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> COPPER_HOE = ITEMS.register("copper_hoe",
            () -> new HoeItem(HoeItem.Tier.COPPER, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> STEEL_HOE = ITEMS.register("steel_hoe",
            () -> new HoeItem(HoeItem.Tier.STEEL, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> GOLD_HOE = ITEMS.register("gold_hoe",
            () -> new HoeItem(HoeItem.Tier.GOLD, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> IRIDIUM_HOE = ITEMS.register("iridium_hoe",
            () -> new HoeItem(HoeItem.Tier.IRIDIUM, new Item.Properties().stacksTo(1)));

    // 宸ュ叿 - 鍠峰６
    public static final DeferredItem<Item> WATERING_CAN = ITEMS.register("watering_can",
            () -> new WateringCanItem(WateringCanItem.Tier.STARTER, new Item.Properties()));
            
    public static final DeferredItem<Item> COPPER_WATERING_CAN = ITEMS.register("copper_watering_can",
            () -> new WateringCanItem(WateringCanItem.Tier.COPPER, new Item.Properties()));
            
    public static final DeferredItem<Item> STEEL_WATERING_CAN = ITEMS.register("steel_watering_can",
            () -> new WateringCanItem(WateringCanItem.Tier.STEEL, new Item.Properties()));
            
    public static final DeferredItem<Item> GOLD_WATERING_CAN = ITEMS.register("gold_watering_can",
            () -> new WateringCanItem(WateringCanItem.Tier.GOLD, new Item.Properties()));

    public static final DeferredItem<Item> IRIDIUM_WATERING_CAN = ITEMS.register("iridium_watering_can",
            () -> new WateringCanItem(WateringCanItem.Tier.IRIDIUM, new Item.Properties()));

    // 宸ュ叿 - 鏂уご
    public static final DeferredItem<Item> AXE = ITEMS.register("axe",
            () -> new StardewAxeItem(StardewAxeItem.Tier.STARTER, new Item.Properties()));

    public static final DeferredItem<Item> COPPER_AXE = ITEMS.register("copper_axe",
            () -> new StardewAxeItem(StardewAxeItem.Tier.COPPER, new Item.Properties()));

    public static final DeferredItem<Item> STEEL_AXE = ITEMS.register("steel_axe",
            () -> new StardewAxeItem(StardewAxeItem.Tier.STEEL, new Item.Properties()));

    public static final DeferredItem<Item> GOLD_AXE = ITEMS.register("gold_axe",
            () -> new StardewAxeItem(StardewAxeItem.Tier.GOLD, new Item.Properties()));

    public static final DeferredItem<Item> IRIDIUM_AXE = ITEMS.register("iridium_axe",
            () -> new StardewAxeItem(StardewAxeItem.Tier.IRIDIUM, new Item.Properties()));

    // 宸ュ叿 - 閽撻奔绔?
    // Keep legacy id `fishing_rod` as Bamboo Pole.
    public static final DeferredItem<Item> EXPLOSIVE_AMMO = ITEMS.register("explosive_ammo",
            () -> new SimpleStardewItem("stardewcraft.type.resource", 20, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SLINGSHOT = ITEMS.register("slingshot",
            () -> new com.stardew.craft.item.weapon.SlingshotItem(new Item.Properties()));

    public static final DeferredItem<Item> MASTER_SLINGSHOT = ITEMS.register("master_slingshot",
            () -> new com.stardew.craft.item.weapon.SlingshotItem(new Item.Properties(), true));

    public static final DeferredItem<Item> FISHING_ROD = ITEMS.register("fishing_rod",
            () -> new FishingRodItem(FishingRodItem.RodTier.BAMBOO_POLE, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> TRAINING_ROD = ITEMS.register("training_rod",
            () -> new FishingRodItem(FishingRodItem.RodTier.TRAINING_ROD, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> FIBERGLASS_ROD = ITEMS.register("fiberglass_rod",
            () -> new FishingRodItem(FishingRodItem.RodTier.FIBERGLASS_ROD, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> IRIDIUM_ROD = ITEMS.register("iridium_rod",
            () -> new FishingRodItem(FishingRodItem.RodTier.IRIDIUM_ROD, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> ADVANCED_IRIDIUM_ROD = ITEMS.register("advanced_iridium_rod",
            () -> new FishingRodItem(FishingRodItem.RodTier.ADVANCED_IRIDIUM_ROD, new Item.Properties().stacksTo(1)));

    // 法师塔指南针
    public static final DeferredItem<Item> WIZARD_TOWER_COMPASS = ITEMS.register("wizard_tower_compass",
            () -> new com.stardew.craft.item.tool.WizardTowerCompassItem(new Item.Properties().stacksTo(1)));

    // 淘金盘 — CC Fish Tank 奖励 + 铁匠 4 档升级
    public static final DeferredItem<Item> COPPER_PAN = ITEMS.register("copper_pan",
            () -> new com.stardew.craft.item.tool.PanItem(com.stardew.craft.item.tool.PanItem.Tier.COPPER, new Item.Properties()));
    public static final DeferredItem<Item> STEEL_PAN = ITEMS.register("steel_pan",
            () -> new com.stardew.craft.item.tool.PanItem(com.stardew.craft.item.tool.PanItem.Tier.STEEL, new Item.Properties()));
    public static final DeferredItem<Item> GOLD_PAN = ITEMS.register("gold_pan",
            () -> new com.stardew.craft.item.tool.PanItem(com.stardew.craft.item.tool.PanItem.Tier.GOLD, new Item.Properties()));
    public static final DeferredItem<Item> IRIDIUM_PAN = ITEMS.register("iridium_pan",
            () -> new com.stardew.craft.item.tool.PanItem(com.stardew.craft.item.tool.PanItem.Tier.IRIDIUM, new Item.Properties()));

    // 閽撻奔 - 楸奸サ (stackable)
    public static final DeferredItem<Item> BAIT = ITEMS.register("bait",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> MAGNET = ITEMS.register("magnet",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 15, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> CASINO_FIREWORK_RED = registerCasinoFirework(
            "casino_firework_red", 0xFF0000);
    public static final DeferredItem<Item> CASINO_FIREWORK_PURPLE = registerCasinoFirework(
            "casino_firework_purple", 0x800080);
    public static final DeferredItem<Item> CASINO_FIREWORK_GREEN = registerCasinoFirework(
            "casino_firework_green", 0x00AA00);

    public static final DeferredItem<Item> WILD_BAIT = ITEMS.register("wild_bait",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 15, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> ENRICHER = ITEMS.register("enricher",
            () -> new SimpleStardewItem("stardewcraft.type.misc", 200, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> PRESSURE_NOZZLE = ITEMS.register("pressure_nozzle",
            () -> new SimpleStardewItem("stardewcraft.type.misc", 200, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> QI_SEASONING = ITEMS.register("qi_seasoning",
            () -> new SimpleStardewItem("stardewcraft.type.cooking_ingredient", 200, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> PIERRES_MISSING_STOCKLIST = ITEMS.register("pierres_missing_stocklist",
            () -> new PierreStocklistItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> MAGIC_BAIT = ITEMS.register("magic_bait",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> DELUXE_BAIT = ITEMS.register("deluxe_bait",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> CHALLENGE_BAIT = ITEMS.register("challenge_bait",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> TARGETED_BAIT = ITEMS.register("targeted_bait",
            () -> new SpecificBaitItem(new Item.Properties().stacksTo(999)));

    // 閽撻奔 - 娓斿叿 (non-stackable)
    public static final DeferredItem<Item> SPINNER = ITEMS.register("spinner",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 250, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> DRESSED_SPINNER = ITEMS.register("dressed_spinner",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 500, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> TRAP_BOBBER = ITEMS.register("trap_bobber",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 200, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> CORK_BOBBER = ITEMS.register("cork_bobber",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 250, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> LEAD_BOBBER = ITEMS.register("lead_bobber",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 150, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> TREASURE_HUNTER = ITEMS.register("treasure_hunter",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 250, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> BARBED_HOOK = ITEMS.register("barbed_hook",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 500, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> CURIOSITY_LURE = ITEMS.register("curiosity_lure",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 500, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> QUALITY_BOBBER = ITEMS.register("quality_bobber",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 300, new Item.Properties().stacksTo(1).durability(20)));

    public static final DeferredItem<Item> SONAR_BOBBER = ITEMS.register("sonar_bobber",
            () -> new SimpleStardewItem("stardewcraft.type.fishing", 250, new Item.Properties().stacksTo(1).durability(20)));

    // 璧勬簮/鏉傞」
    public static final DeferredItem<Item> CLAY = ITEMS.register("clay",
            () -> new SimpleStardewItem("stardewcraft.type.resource", 20, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> FIBER = ITEMS.register("fiber",
            () -> new SimpleStardewItem("stardewcraft.type.resource", 1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> HAY = ITEMS.register("hay",
            () -> new SimpleStardewItem("stardewcraft.type.resource", 0, new Item.Properties().stacksTo(999)));

	// 鏈ㄦ潗锛堝榻?Stardew Valley锛氳祫婧愶級
	public static final DeferredItem<Item> WOOD_NORMAL = ITEMS.register("wood_normal",
			() -> new SimpleStardewItem("stardewcraft.type.resource", 2, new Item.Properties().stacksTo(999)));

	// 纭湪锛堝榻?Stardew Valley锛氳祫婧愶級
	public static final DeferredItem<Item> WOOD_HARD = ITEMS.register("wood_hard",
			() -> new SimpleStardewItem("stardewcraft.type.resource", 15, new Item.Properties().stacksTo(999)));

    // Vanilla object 348/341. Winter Star's generic return-gift pool requires
    // these exact base objects (not a fruit-specific wine or furniture block).
    public static final DeferredItem<Item> WINE = ITEMS.register("wine",
            () -> new FlavoredArtisanDrinkItem(PreserveType.WINE, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUICE = ITEMS.register("juice",
            () -> new FlavoredArtisanDrinkItem(PreserveType.JUICE, new Item.Properties().stacksTo(999)));
    /**
     * Retains retired source-specific IDs so existing worlds can load them.
     * These are hidden compatibility items; all new machine outputs use WINE/JUICE.
     */
    public static final java.util.Map<String, DeferredItem<Item>> LEGACY_FLAVORED_DRINKS =
            registerLegacyFlavoredDrinks();
    public static final DeferredItem<Item> TEA_SET = ITEMS.register("tea_set",
            () -> new SimpleStardewItem("stardewcraft.type.misc", 200, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> OAK_RESIN = ITEMS.register("oak_resin",
            () -> new SimpleStardewItem("stardewcraft.type.artisan_goods", 150, new Item.Properties().stacksTo(999)));

        // 鏍戞恫閲囬泦鍣ㄤ骇鐗╋紙瀵归綈鍘熺増 Stardew Valley锛?
        public static final DeferredItem<Item> MAPLE_SYRUP = ITEMS.register("maple_syrup",
                        () -> new EdibleSimpleStardewItem("stardewcraft.type.artisan_goods", 200, 50, 22, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PINE_TAR = ITEMS.register("pine_tar",
                        () -> new SimpleStardewItem("stardewcraft.type.artisan_goods", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SAP = ITEMS.register("sap",
                        () -> new EdibleSimpleStardewItem("stardewcraft.type.resource", 2, -2, 0, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MYSTIC_SYRUP = ITEMS.register("mystic_syrup",
                        () -> new EdibleSimpleStardewItem("stardewcraft.type.artisan_goods", 1000, 500, 225, true, new Item.Properties().stacksTo(999)));

        // Special item: permanently doubles produce for one farm animal (except pigs).
        public static final DeferredItem<Item> GOLDEN_ANIMAL_CRACKER = ITEMS.register("golden_animal_cracker",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 1000, new Item.Properties().stacksTo(999)));

        // Display stacks for the snack counter and the invited guest.
        public static final DeferredItem<Item> CINEMA_POPCORN = ITEMS.register("cinema_popcorn",
                        () -> new SimpleStardewItem("stardewcraft.type.hidden", 0, new Item.Properties()));
        public static final DeferredItem<Item> CINEMA_PIZZA = ITEMS.register("cinema_pizza",
                        () -> new SimpleStardewItem("stardewcraft.type.hidden", 0, new Item.Properties()));

        public static final DeferredItem<Item> MOVIE_TICKET = ITEMS.register("movie_ticket",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 500, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> PRIZE_TICKET = ITEMS.register("prize_ticket",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 0, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> CALICO_EGG = ITEMS.register("calico_egg",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 0, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> GOLDEN_TAG = ITEMS.register("golden_tag",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> MYSTERY_BOX = ITEMS.register("mystery_box",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 0, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLDEN_MYSTERY_BOX = ITEMS.register("golden_mystery_box",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 0, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STARDROP_TEA = ITEMS.register("stardrop_tea",
                        () -> new StardropTeaItem(new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> MONEY_CONTRACT = ITEMS.register("money_contract",
                        () -> new MoneyContractItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> AUCTION_PADDLE = ITEMS.register("auction_paddle",
                        () -> new AuctionPaddleItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> STARDROP = ITEMS.register("stardrop",
                        () -> new StardropItem(new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> IRIDIUM_MILK = ITEMS.register("iridium_milk",
                        () -> new IridiumMilkItem(new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> GALAXY_SOUL = ITEMS.register("galaxy_soul",
                        () -> new GalaxySoulItem(new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> GOLDEN_PUMPKIN = ITEMS.register("golden_pumpkin",
                        () -> new GoldenPumpkinItem(new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> FIELD_SNACK = ITEMS.register("field_snack",
                        () -> new StardewQualityItem("stardewcraft.type.cooking", 20, 18, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAGIC_ROCK_CANDY = ITEMS.register("magic_rock_candy",
                        () -> new MagicRockCandyItem(new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> GREEN_TEA = ITEMS.register("green_tea",
                        () -> new CookingDishItem(100, 5, java.util.List.of(
                                        new CookingDishItem.DishBuff(CookingDishItem.BuffType.MAX_ENERGY, 30, 360 * 20),
                                        new CookingDishItem.DishBuff(CookingDishItem.BuffType.SPEED, 1, 360 * 20)),
                                        new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> OIL_OF_GARLIC = ITEMS.register("oil_of_garlic",
                        () -> new CookingDishItem(1000, 80, java.util.List.of(
                                        new CookingDishItem.DishBuff(CookingDishItem.BuffType.AVOID_MONSTERS, 1, 600 * 20)),
                                        new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> LIFE_ELIXIR = ITEMS.register("life_elixir",
                        () -> new LifeElixirItem("stardewcraft.type.cooking", 250, 80, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PINA_COLADA = ITEMS.register("pina_colada",
                        () -> new CookingDishItem(300, 30, java.util.List.of(), new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> BUG_STEAK = ITEMS.register("bug_steak",
                        () -> new StardewQualityItem("stardewcraft.type.cooking", 50, 18, false, new Item.Properties().stacksTo(999), false, 0.68f));
        public static final DeferredItem<Item> TREASURE_CHEST = ITEMS.register("treasure_chest",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 5000, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PEARL = ITEMS.register("pearl",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 2500, new Item.Properties().stacksTo(999)));

        // Clinic medicine items (Harvey's hospital shop)
        public static final DeferredItem<Item> ENERGY_TONIC = ITEMS.register("energy_tonic",
                        () -> new StardewQualityItem("stardewcraft.type.misc", 500, 200, false, new Item.Properties().stacksTo(999), true, 0.0f));
        public static final DeferredItem<Item> MUSCLE_REMEDY = ITEMS.register("muscle_remedy",
                        () -> new com.stardew.craft.item.misc.MuscleRemedyItem("stardewcraft.type.misc", 500, 20, false, new Item.Properties().stacksTo(999)));

        // 鍔ㄧ墿浜х墿
        public static final DeferredItem<Item> EGG_WHITE = ITEMS.register("egg_white",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 50, 10, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> EGG_BROWN = ITEMS.register("egg_brown",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 50, 10, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LARGE_EGG_WHITE = ITEMS.register("large_egg_white",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 95, 15, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LARGE_EGG_BROWN = ITEMS.register("large_egg_brown",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 95, 15, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DUCK_EGG = ITEMS.register("duck_egg",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 95, 15, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VOID_EGG = ITEMS.register("void_egg",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 65, -15, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLDEN_EGG = ITEMS.register("golden_egg",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 500, 10, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OSTRICH_EGG = ITEMS.register("ostrich_egg",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 600, 15, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MILK = ITEMS.register("milk",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 125, 15, true, new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> LARGE_MILK = ITEMS.register("large_milk",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 190, 20, true, new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> GOAT_MILK = ITEMS.register("goat_milk",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 225, 25, true, new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> LARGE_GOAT_MILK = ITEMS.register("large_goat_milk",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 345, 35, true, new Item.Properties().stacksTo(999), true));
        public static final DeferredItem<Item> WOOL = ITEMS.register("wool",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 340, -300, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DUCK_FEATHER = ITEMS.register("duck_feather",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 250, -300, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RABBITS_FOOT = ITEMS.register("rabbits_foot",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 565, -300, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TRUFFLE = ITEMS.register("truffle",
                        () -> new StardewQualityItem("stardewcraft.type.animal_product", 625, 5, true, new Item.Properties().stacksTo(999)));

        // 鍔ㄧ墿宸ュ尃鐗╁搧锛堟湁鍝佽川锛?
        public static final DeferredItem<Item> CHEESE = ITEMS.register("cheese",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_animal_quality", 230, 50, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOAT_CHEESE = ITEMS.register("goat_cheese",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_animal_quality", 400, 50, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAYONNAISE = ITEMS.register("mayonnaise",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_animal_quality", 190, 20, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DINOSAUR_MAYONNAISE = ITEMS.register("dinosaur_mayonnaise",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_animal_quality", 800, 50, true, new Item.Properties().stacksTo(999)));

        // 鍔ㄧ墿宸ュ尃鐗╁搧锛堟棤鍝佽川锛?
        public static final DeferredItem<Item> DUCK_MAYONNAISE = ITEMS.register("duck_mayonnaise",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_goods", 375, 30, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> VOID_MAYONNAISE = ITEMS.register("void_mayonnaise",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_goods", 275, -30, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CLOTH = ITEMS.register("cloth",
                        () -> new ClothItem(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OIL = ITEMS.register("oil",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_goods", 100, 5, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TRUFFLE_OIL = ITEMS.register("truffle_oil",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_goods", 1065, 15, false, new Item.Properties().stacksTo(999)));

        // 宸ュ尃鐗╁搧 - 鑴辨按鏈轰骇鐗?
        public static final DeferredItem<Item> RAISINS = ITEMS.register("raisins",
                        () -> new StardewQualityItem("stardewcraft.type.artisan_goods", 600, 50, false, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DRIED_FRUIT = ITEMS.register("dried_fruit",
                        () -> new PreservesItem(PreserveType.DRIED_FRUIT, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DRIED_MUSHROOMS = ITEMS.register("dried_mushrooms",
                        () -> new DriedMushroomsItem(new Item.Properties().stacksTo(999)));

        // 宸ュ尃鐗╁搧 - 灏忔《浜х墿锛堥ギ鍝侊級
        public static final DeferredItem<Item> HONEY = ITEMS.register("honey",
                        () -> new HoneyItem("stardewcraft.type.artisan_goods", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JELLY = ITEMS.register("jelly",
                        () -> new PreservesItem(PreserveType.JELLY, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PICKLES = ITEMS.register("pickles",
                        () -> new PreservesItem(PreserveType.PICKLES, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ROE = ITEMS.register("roe",
                        () -> new PreservesItem(PreserveType.ROE, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> AGED_ROE = ITEMS.register("aged_roe",
                        () -> new PreservesItem(PreserveType.AGED_ROE, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CAVIAR = ITEMS.register("caviar",
                        () -> new PreservesItem(PreserveType.CAVIAR, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BEER = ITEMS.register("beer",
                        () -> new ArtisanDrinkItem(200, 50, 22, -1, 30 * 20, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PALE_ALE = ITEMS.register("pale_ale",
                        () -> new ArtisanDrinkItem(300, 50, 22, -1, 30 * 20, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MEAD = ITEMS.register("mead",
                        () -> new com.stardew.craft.item.artisan.PlaceableArtisanDrinkItem("mead", 300, 75, 33, -1, 30 * 20, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COFFEE = ITEMS.register("coffee",
                        () -> new ArtisanDrinkItem(150, 3, 1, 1, 83 * 20, new Item.Properties().stacksTo(999)));

        // 鐭夸簳璧勬簮锛堜綘宸叉妸璐村浘鏀惧湪 textures/item/resource 涓嬶級
        public static final DeferredItem<Item> COPPER_ORE = ITEMS.register("copper_ore",
                        () -> new CopperOreItem(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IRON_ORE = ITEMS.register("iron_ore",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 10, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLD_ORE = ITEMS.register("gold_ore",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 25, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IRIDIUM_ORE = ITEMS.register("iridium_ore",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> COPPER_BAR = ITEMS.register("copper_bar",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 60, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IRON_BAR = ITEMS.register("iron_bar",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 120, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLD_BAR = ITEMS.register("gold_bar",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 250, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> IRIDIUM_BAR = ITEMS.register("iridium_bar",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 1000, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> COAL = ITEMS.register("coal",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 15, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STONE = ITEMS.register("stone",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 2, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> REFINED_QUARTZ = ITEMS.register("refined_quartz",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> BATTERY_PACK = ITEMS.register("battery_pack",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CINDER_SHARD = ITEMS.register("cinder_shard",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> RADIOACTIVE_ORE = ITEMS.register("radioactive_ore",
                                        () -> new SimpleStardewItem("stardewcraft.type.resource", 300, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RADIOACTIVE_BAR = ITEMS.register("radioactive_bar",
                                        () -> new SimpleStardewItem("stardewcraft.type.resource", 3000, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> VOID_GHOST_PENDANT = ITEMS.register("void_ghost_pendant",
                () -> new SimpleStardewItem("stardewcraft.type.misc", 4500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MERMAIDS_PENDANT = ITEMS.register("mermaids_pendant",
                () -> new MermaidsPendantItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> BOUQUET = ITEMS.register("bouquet",
                                        () -> new SimpleStardewItem("stardewcraft.type.misc", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WILTED_BOUQUET = ITEMS.register("wilted_bouquet",
                                        () -> new SimpleStardewItem("stardewcraft.type.misc", 100, new Item.Properties().stacksTo(999)));

        // 鏅舵礊
        public static final DeferredItem<Item> GEODE = ITEMS.register("geode",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FROZEN_GEODE = ITEMS.register("frozen_geode",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAGMA_GEODE = ITEMS.register("magma_geode",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OMNI_GEODE = ITEMS.register("omni_geode",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", -1, new Item.Properties().stacksTo(999)));
        // 古物宝藏 (Artifact Trove, SDV O-275) — 与晶洞类似，开启后掉落随机古物
        public static final DeferredItem<Item> ARTIFACT_TROVE = ITEMS.register("artifact_trove",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 50, new Item.Properties().stacksTo(999)));

        // 鐭跨墿锛圡inerals锛?
        public static final DeferredItem<Item> QUARTZ = ITEMS.register("quartz",
                        () -> new StardewBlockItem(ModBlocks.QUARTZ.get(), "stardewcraft.type.mineral", 25,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> EARTH_CRYSTAL = ITEMS.register("earth_crystal",
                        () -> new StardewBlockItem(ModBlocks.EARTH_CRYSTAL.get(), "stardewcraft.type.mineral", 50,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FROZEN_TEAR = ITEMS.register("frozen_tear",
                        () -> new StardewBlockItem(ModBlocks.FROZEN_TEAR.get(), "stardewcraft.type.mineral", 75,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FIRE_QUARTZ = ITEMS.register("fire_quartz",
                        () -> new StardewBlockItem(ModBlocks.FIRE_QUARTZ.get(), "stardewcraft.type.mineral", 100,
                                        new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> EMERALD = ITEMS.register("emerald",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 250, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> AQUAMARINE = ITEMS.register("aquamarine",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 180, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RUBY = ITEMS.register("ruby",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 250, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> AMETHYST = ITEMS.register("amethyst",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TOPAZ = ITEMS.register("topaz",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 80, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JADE = ITEMS.register("jade",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DIAMOND = ITEMS.register("diamond",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 750, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PRISMATIC_SHARD = ITEMS.register("prismatic_shard",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 2000, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TIGERSEYE = ITEMS.register("tigerseye",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 275, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OPAL = ITEMS.register("opal",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FIRE_OPAL = ITEMS.register("fire_opal",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 350, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ALAMITE = ITEMS.register("alamite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BIXITE = ITEMS.register("bixite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 300, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BARYTE = ITEMS.register("baryte",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> AERINITE = ITEMS.register("aerinite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 125, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CALCITE = ITEMS.register("calcite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 75, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DOLOMITE = ITEMS.register("dolomite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 300, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ESPERITE = ITEMS.register("esperite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FLUORAPATITE = ITEMS.register("fluorapatite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GEMINITE = ITEMS.register("geminite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HELVITE = ITEMS.register("helvite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 450, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JAMBORITE = ITEMS.register("jamborite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JAGOITE = ITEMS.register("jagoite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 115, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> KYANITE = ITEMS.register("kyanite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 250, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LUNARITE = ITEMS.register("lunarite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MALACHITE = ITEMS.register("malachite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> NEPTUNITE = ITEMS.register("neptunite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 400, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LEMON_STONE = ITEMS.register("lemon_stone",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> NEKOITE = ITEMS.register("nekoite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 80, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ORPIMENT = ITEMS.register("orpiment",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 80, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PETRIFIED_SLIME = ITEMS.register("petrified_slime",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 120, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> THUNDER_EGG = ITEMS.register("thunder_egg",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PYRITE = ITEMS.register("pyrite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 120, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OCEAN_STONE = ITEMS.register("ocean_stone",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 220, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GHOST_CRYSTAL = ITEMS.register("ghost_crystal",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JASPER = ITEMS.register("jasper",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CELESTINE = ITEMS.register("celestine",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 125, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MARBLE = ITEMS.register("marble",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 110, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SANDSTONE = ITEMS.register("sandstone",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 60, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GRANITE = ITEMS.register("granite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 75, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BASALT = ITEMS.register("basalt",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 175, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> LIMESTONE_MINERAL = ITEMS.register("limestone_mineral",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 15, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SOAPSTONE = ITEMS.register("soapstone",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 120, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HEMATITE = ITEMS.register("hematite",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MUDSTONE = ITEMS.register("mudstone",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 25, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> OBSIDIAN = ITEMS.register("obsidian",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SLATE = ITEMS.register("slate",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 85, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FAIRY_STONE = ITEMS.register("fairy_stone",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 250, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STAR_SHARDS = ITEMS.register("star_shards",
                        () -> new SimpleStardewItem("stardewcraft.type.mineral", 500, new Item.Properties().stacksTo(999)));

        // 鍙ょ墿锛圓rtifacts锛?
        public static final DeferredItem<Item> DWARF_SCROLL_I = ITEMS.register("dwarf_scroll_i",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DWARF_SCROLL_II = ITEMS.register("dwarf_scroll_ii",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DWARF_SCROLL_III = ITEMS.register("dwarf_scroll_iii",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DWARF_SCROLL_IV = ITEMS.register("dwarf_scroll_iv",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 1, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DWARVISH_TRANSLATION_GUIDE = ITEMS.register("dwarvish_translation_guide",
                        () -> new DwarvishTranslationGuideItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> FOREST_MAGIC = ITEMS.register("forest_magic",
                        () -> new PowerSpecialItem(new Item.Properties().stacksTo(1).fireResistant(),
                                        PowerSpecialItemService.FOREST_MAGIC_FLAG,
                                        PowerSpecialItemService.FOREST_MAGIC_ID,
                                        PowerSpecialItem.Theme.FOREST));
        public static final DeferredItem<Item> CLUB_CARD = ITEMS.register("club_card",
                        () -> new PowerSpecialItem(new Item.Properties().stacksTo(1).fireResistant(),
                                        PowerSpecialItemService.CLUB_CARD_FLAG,
                                        PowerSpecialItemService.CLUB_CARD_ID,
                                        PowerSpecialItem.Theme.CLUB));
        public static final DeferredItem<Item> DARK_TALISMAN = ITEMS.register("dark_talisman",
                        () -> new PowerSpecialItem(new Item.Properties().stacksTo(1).fireResistant(),
                                        PowerSpecialItemService.DARK_TALISMAN_FLAG,
                                        PowerSpecialItemService.DARK_TALISMAN_ID,
                                        PowerSpecialItem.Theme.DARK));
        public static final DeferredItem<Item> MAGIC_INK = ITEMS.register("magic_ink",
                        () -> new PowerSpecialItem(new Item.Properties().stacksTo(1).fireResistant(),
                                        PowerSpecialItemService.MAGIC_INK_FLAG,
                                        PowerSpecialItemService.MAGIC_INK_ID,
                                        PowerSpecialItem.Theme.INK));
        public static final DeferredItem<Item> SPRING_ONION_MASTERY = ITEMS.register("spring_onion_mastery",
                        () -> new PowerSpecialItem(new Item.Properties().stacksTo(1).fireResistant(),
                                        PowerSpecialItemService.SPRING_ONION_MASTERY_FLAG,
                                        PowerSpecialItemService.SPRING_ONION_MASTERY_ID,
                                        PowerSpecialItem.Theme.ONION));
        public static final DeferredItem<Item> KEY_TO_THE_TOWN = ITEMS.register("key_to_the_town",
                        () -> new PowerSpecialItem(new Item.Properties().stacksTo(1).fireResistant(),
                                        PowerSpecialItemService.KEY_TO_THE_TOWN_FLAG,
                                        PowerSpecialItemService.KEY_TO_THE_TOWN_ID,
                                        PowerSpecialItem.Theme.TOWN));
        public static final DeferredItem<Item> SKULL_KEY = ITEMS.register("skull_key",
                        () -> new SkullKeyItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> MAGNIFYING_GLASS = ITEMS.register("magnifying_glass",
                        () -> new MagnifyingGlassItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> SPECIAL_CHARM = ITEMS.register("special_charm",
                        () -> new SpecialCharmItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> BEAR_KNOWLEDGE = ITEMS.register("bear_knowledge",
                        () -> new BearKnowledgeItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> SECRET_NOTE = ITEMS.register("secret_note",
                        () -> new SecretNoteItem(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> JOURNAL_SCRAP = ITEMS.register("journal_scrap",
                        () -> new SecretNoteItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> LOST_BOOK = ITEMS.register("lost_book",
                        () -> new LostBookItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ORNATE_NECKLACE = ITEMS.register("ornate_necklace",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0,
                                        new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> LOST_AXE = ITEMS.register("lost_axe",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0,
                                        new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> WAR_MEMENTO = ITEMS.register("war_memento",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> GOURMET_TOMATO_SALT = ITEMS.register("gourmet_tomato_salt",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> STARDEW_VALLEY_ROSE = ITEMS.register("stardew_valley_rose",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ADVANCED_TV_REMOTE = ITEMS.register("advanced_tv_remote",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ARCTIC_SHARD = ITEMS.register("arctic_shard",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> WRIGGLING_WORM = ITEMS.register("wriggling_worm",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> PIRATES_LOCKET = ITEMS.register("pirates_locket",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> BLACKBERRY_BASKET = ITEMS.register("blackberry_basket",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0,
                                        new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> RUSTY_KEY = ITEMS.register("rusty_key",
                        () -> new RustyKeyItem(new Item.Properties().stacksTo(1).fireResistant()));
        public static final DeferredItem<Item> CHIPPED_AMPHORA = ITEMS.register("chipped_amphora",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 40, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ARROWHEAD = ITEMS.register("arrowhead",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 40, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FAR_AWAY_STONE = ITEMS.register("far_away_stone",
                        () -> new SimpleStardewItem("stardewcraft.type.misc", 500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ANCIENT_DOLL = ITEMS.register("ancient_doll",
                        () -> new AncientDollOffering( new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ELVISH_JEWELRY = ITEMS.register("elvish_jewelry",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CHEWING_STICK = ITEMS.register("chewing_stick",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ORNAMENTAL_FAN = ITEMS.register("ornamental_fan",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 300, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DINOSAUR_EGG = ITEMS.register("dinosaur_egg",
                        () -> new StardewQualityItem("stardewcraft.type.artifact_quality", 350, -300, true, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RARE_DISC = ITEMS.register("rare_disc",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 300, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ANCIENT_SWORD = ITEMS.register("ancient_sword",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RUSTY_SPOON = ITEMS.register("rusty_spoon",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 25, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RUSTY_SPUR = ITEMS.register("rusty_spur",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 25, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> RUSTY_COG = ITEMS.register("rusty_cog",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 25, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> CHICKEN_STATUE = ITEMS.register("chicken_statue",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ANCIENT_SEED = ITEMS.register("ancient_seed",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 5, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PREHISTORIC_TOOL = ITEMS.register("prehistoric_tool",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DRIED_STARFISH = ITEMS.register("dried_starfish",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 40, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ANCHOR = ITEMS.register("anchor",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GLASS_SHARDS = ITEMS.register("glass_shards",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 20, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BONE_FLUTE = ITEMS.register("bone_flute",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PREHISTORIC_HANDAXE = ITEMS.register("prehistoric_handaxe",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DWARVISH_HELM = ITEMS.register("dwarvish_helm",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> DWARF_GADGET = ITEMS.register("dwarf_gadget",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ANCIENT_DRUM = ITEMS.register("ancient_drum",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLDEN_MASK = ITEMS.register("golden_mask",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 500, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLDEN_RELIC = ITEMS.register("golden_relic",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 250, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> GOLDEN_BOBBER = ITEMS.register("golden_bobber",
                        () -> new SimpleStardewItem("stardewcraft.type.quest", 0, new Item.Properties().stacksTo(999)));
        private static DeferredItem<Item> registerPants(String name, String sourceId, boolean dyeable) {
                return ITEMS.register(name, () -> {
                        var properties = new com.stardew.craft.port.PortItemProperties().stacksTo(1);
                        if (dyeable) properties.component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR,
                                        new com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor(0xFFEBCB, true));
                        return new com.stardew.craft.item.cosmetic.StardewPantsItem(sourceId, 50, properties);
                });
        }

        public static final DeferredItem<Item> FARMER_PANTS = registerPants("farmer_pants", "0", true);
        public static final DeferredItem<Item> SHORTS = registerPants("shorts", "1", true);
        public static final DeferredItem<Item> DRESS = registerPants("dress", "2", true);
        public static final DeferredItem<Item> SKIRT = registerPants("skirt", "3", true);
        public static final DeferredItem<Item> PLEATED_SKIRT = registerPants("pleated_skirt", "4", true);
        public static final DeferredItem<Item> DINOSAUR_PANTS = registerPants("dinosaur_pants", "5", false);
        public static final DeferredItem<Item> GRASS_SKIRT = registerPants("grass_skirt", "6", false);
        public static final DeferredItem<Item> LUAU_SKIRT = registerPants("luau_skirt", "7", false);
        public static final DeferredItem<Item> GENIE_PANTS = registerPants("genie_pants", "8", true);
        public static final DeferredItem<Item> TIGHT_PANTS = registerPants("tight_pants", "9", true);
        public static final DeferredItem<Item> BAGGY_PANTS = registerPants("baggy_pants", "10", true);
        public static final DeferredItem<Item> SIMPLE_DRESS = registerPants("simple_dress", "11", true);
        public static final DeferredItem<Item> RELAXED_FIT_PANTS = registerPants("relaxed_fit_pants", "12", true);
        public static final DeferredItem<Item> RELAXED_FIT_SHORTS = registerPants("relaxed_fit_shorts", "13", true);
        public static final DeferredItem<Item> POLKA_DOT_SHORTS = registerPants("polka_dot_shorts", "14", false);
        public static final DeferredItem<Item> PRISMATIC_PANTS = registerPants("prismatic_pants", "998", false);
        public static final DeferredItem<Item> PRISMATIC_GENIE_PANTS = registerPants("prismatic_genie_pants", "999", false);
        private static DeferredItem<Item> registerShirt(String name, String sourceId) {
                return registerShirt(name, sourceId, ShirtCut.SHORT_SLEEVES);
        }

        private static DeferredItem<Item> registerShirt(String name, String sourceId, ShirtCut cut) {
                return registerShirt(name, sourceId, cut, null);
        }

        private static DeferredItem<Item> registerShirt(String name, String sourceId, ShirtCut cut, Integer defaultDye) {
                return registerShirt(name, sourceId, cut, defaultDye, false);
        }

        private static DeferredItem<Item> registerShirt(String name, String sourceId, ShirtCut cut,
                        Integer defaultDye, boolean hasDyeMask) {
                return ITEMS.register(name, () -> {
                        var properties = new com.stardew.craft.port.PortItemProperties().stacksTo(1);
                        if (defaultDye != null) {
                                properties.component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR,
                                                new com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor(defaultDye, true));
                        }
                        return new StardewShirtItem(name, sourceId, 50, cut, hasDyeMask, properties);
                });
        }

        public static final DeferredItem<Item> CLASSIC_OVERALLS = registerShirt("classic_overalls", "1000");
        public static final DeferredItem<Item> SHIRT_1001 = registerShirt("shirt_1001", "1001");
        public static final DeferredItem<Item> MINT_BLOUSE = registerShirt("mint_blouse", "1002");
        public static final DeferredItem<Item> DARK_SHIRT = registerShirt("dark_shirt", "1003");
        public static final DeferredItem<Item> SKULL_SHIRT = registerShirt("skull_shirt", "1004");
        public static final DeferredItem<Item> LIGHT_BLUE_SHIRT = registerShirt("light_blue_shirt", "1005");
        public static final DeferredItem<Item> TAN_STRIPED_SHIRT = registerShirt("tan_striped_shirt", "1006");
        public static final DeferredItem<Item> GREEN_OVERALLS = registerShirt("green_overalls", "1007");
        public static final DeferredItem<Item> GOOD_GRIEF_SHIRT = registerShirt("good_grief_shirt", "1008");
        public static final DeferredItem<Item> AQUAMARINE_SHIRT = registerShirt("aquamarine_shirt", "1009");
        public static final DeferredItem<Item> SUIT_TOP = registerShirt("suit_top", "1010", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> GREEN_BELTED_SHIRT = registerShirt("green_belted_shirt", "1011");
        public static final DeferredItem<Item> LIME_GREEN_STRIPED_SHIRT = registerShirt("lime_green_striped_shirt", "1012");
        public static final DeferredItem<Item> RED_STRIPED_SHIRT = registerShirt("red_striped_shirt", "1013");
        public static final DeferredItem<Item> SKELETON_SHIRT = registerShirt("skeleton_shirt", "1014");
        public static final DeferredItem<Item> ORANGE_SHIRT = registerShirt("orange_shirt", "1015");
        public static final DeferredItem<Item> NIGHT_SKY_SHIRT = registerShirt("night_sky_shirt", "1016");
        public static final DeferredItem<Item> MAYORAL_SUSPENDERS = registerShirt("mayoral_suspenders", "1017");
        public static final DeferredItem<Item> BROWN_JACKET = registerShirt("brown_jacket", "1018", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SAILOR_SHIRT = registerShirt("sailor_shirt", "1019", ShirtCut.SAILOR);
        public static final DeferredItem<Item> GREEN_VEST = registerShirt("green_vest", "1020");
        public static final DeferredItem<Item> YELLOW_AND_GREEN_SHIRT = registerShirt("yellow_and_green_shirt", "1021");
        public static final DeferredItem<Item> SHIRT_1022 = registerShirt("shirt_1022", "1022");
        public static final DeferredItem<Item> SHIRT_1023 = registerShirt("shirt_1023", "1023");
        public static final DeferredItem<Item> SHIRT_1024 = registerShirt("shirt_1024", "1024");
        public static final DeferredItem<Item> SHIRT_1025 = registerShirt("shirt_1025", "1025");
        public static final DeferredItem<Item> LIGHT_BLUE_STRIPED_SHIRT = registerShirt("light_blue_striped_shirt", "1026");
        public static final DeferredItem<Item> PINK_STRIPED_SHIRT = registerShirt("pink_striped_shirt", "1027");
        public static final DeferredItem<Item> HEART_SHIRT = registerShirt("heart_shirt", "1028");
        public static final DeferredItem<Item> WORK_SHIRT = registerShirt("work_shirt", "1029");
        public static final DeferredItem<Item> STORE_OWNERS_JACKET = registerShirt("store_owners_jacket", "1030", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SHIRT_1031 = registerShirt("shirt_1031", "1031");
        public static final DeferredItem<Item> SHIRT_1032 = registerShirt("shirt_1032", "1032");
        public static final DeferredItem<Item> SHIRT_1033 = registerShirt("shirt_1033", "1033");
        public static final DeferredItem<Item> GREEN_TUNIC = registerShirt("green_tunic", "1034");
        public static final DeferredItem<Item> FANCY_RED_BLOUSE = registerShirt("fancy_red_blouse", "1035");
        public static final DeferredItem<Item> SHIRT_1036 = registerShirt("shirt_1036", "1036");
        public static final DeferredItem<Item> GOODNIGHT_SHIRT = registerShirt("goodnight_shirt", "1188");
        public static final DeferredItem<Item> SHIRT_1037 = registerShirt("shirt_1037", "1037");
        public static final DeferredItem<Item> PLAIN_SHIRT_M = registerShirt("plain_shirt_m", "1038");
        public static final DeferredItem<Item> TOGA_SHIRT = registerShirt("toga_shirt", "1199", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> RETRO_RAINBOW_SHIRT = registerShirt("retro_rainbow_shirt", "1039");
        public static final DeferredItem<Item> SHIRT_1040 = registerShirt("shirt_1040", "1040");
        public static final DeferredItem<Item> PLAIN_SHIRT_F = registerShirt("plain_shirt_f", "1041");
        public static final DeferredItem<Item> LIME_GREEN_TUNIC = registerShirt("lime_green_tunic", "1042");
        public static final DeferredItem<Item> SHIRT_1043 = registerShirt("shirt_1043", "1043");
        public static final DeferredItem<Item> SHIRT_1044 = registerShirt("shirt_1044", "1044");
        public static final DeferredItem<Item> CRAB_CAKE_SHIRT = registerShirt("crab_cake_shirt", "1276");
        public static final DeferredItem<Item> SHIRT_1045 = registerShirt("shirt_1045", "1045");
        public static final DeferredItem<Item> SHIRT_1046 = registerShirt("shirt_1046", "1046");
        public static final DeferredItem<Item> SHIRT_1047 = registerShirt("shirt_1047", "1047");
        public static final DeferredItem<Item> SHIRT_1048 = registerShirt("shirt_1048", "1048");
        public static final DeferredItem<Item> TUBE_TOP = registerShirt("tube_top", "1142", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> CROP_TANK_TOP_M = registerShirt("crop_tank_top_m", "1132", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> CROP_TANK_TOP_F = registerShirt("crop_tank_top_f", "1133", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> SHIRT_1049 = registerShirt("shirt_1049", "1049");
        public static final DeferredItem<Item> SHIRT_1050 = registerShirt("shirt_1050", "1050");
        public static final DeferredItem<Item> BASIC_PULLOVER_M = registerShirt("basic_pullover_m", "1176", ShirtCut.SHORT_SLEEVES, 0xFF0000);
        public static final DeferredItem<Item> BASIC_PULLOVER_F = registerShirt("basic_pullover_f", "1177", ShirtCut.SHORT_SLEEVES, 0xFF0000);
        public static final DeferredItem<Item> SOFT_EDGE_PULLOVER = registerShirt("soft_edge_pullover", "SoftEdgePullover", ShirtCut.SHORT_SLEEVES, 0xFF0000);
        public static final DeferredItem<Item> SHIRT_1051 = registerShirt("shirt_1051", "1051");
        public static final DeferredItem<Item> SHIRT_1052 = registerShirt("shirt_1052", "1052");
        public static final DeferredItem<Item> TURTLENECK_SWEATER = registerShirt("turtleneck_sweater", "1178", ShirtCut.TURTLENECK, 0xFF0000);
        public static final DeferredItem<Item> DARK_STRIPED_SHIRT = registerShirt("dark_striped_shirt", "1194", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> SHIRT_1053 = registerShirt("shirt_1053", "1053");
        public static final DeferredItem<Item> SHIRT_1054 = registerShirt("shirt_1054", "1054");
        public static final DeferredItem<Item> SHIRT_1055 = registerShirt("shirt_1055", "1055");
        public static final DeferredItem<Item> SHIRT_1056 = registerShirt("shirt_1056", "1056");
        public static final DeferredItem<Item> SLIME_SHIRT = registerShirt("slime_shirt", "1207");
        public static final DeferredItem<Item> EXCAVATOR_SHIRT = registerShirt("excavator_shirt", "1208", ShirtCut.FIELD_SATCHEL);
        public static final DeferredItem<Item> GRAY_SUIT = registerShirt("gray_suit", "1183", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> YELLOW_SUIT = registerShirt("yellow_suit", "1294", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SHIRT_1057 = registerShirt("shirt_1057", "1057");
        public static final DeferredItem<Item> SHIRT_1058 = registerShirt("shirt_1058", "1058");
        public static final DeferredItem<Item> WHITE_GI = registerShirt("white_gi", "1165", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> BLACK_LEATHER_JACKET = registerShirt("black_leather_jacket", "1138", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SHIRT_1059 = registerShirt("shirt_1059", "1059");
        public static final DeferredItem<Item> SHIRT_1060 = registerShirt("shirt_1060", "1060");
        public static final DeferredItem<Item> SHIRT_1086 = registerShirt("shirt_1086", "1086");
        public static final DeferredItem<Item> HIGH_WAISTED_SHIRT_BOTTOM = registerShirt("high_waisted_shirt_bottom", "1174", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> SHIRT_1061 = registerShirt("shirt_1061", "1061");
        public static final DeferredItem<Item> SHIRT_1062 = registerShirt("shirt_1062", "1062");
        public static final DeferredItem<Item> BROWN_OVERALLS = registerShirt("brown_overalls", "1266");
        public static final DeferredItem<Item> SUGAR_SHIRT = registerShirt("sugar_shirt", "1254");
        public static final DeferredItem<Item> SHIRT_1105 = registerShirt("shirt_1105", "1105");
        public static final DeferredItem<Item> OIL_STAINED_SHIRT = registerShirt("oil_stained_shirt", "1256", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> SHIRT_1063 = registerShirt("shirt_1063", "1063");
        public static final DeferredItem<Item> SHIRT_1064 = registerShirt("shirt_1064", "1064");
        public static final DeferredItem<Item> RAIN_COAT = registerShirt("rain_coat", "1260", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> SHIRT_1065 = registerShirt("shirt_1065", "1065");
        public static final DeferredItem<Item> SHIRT_1066 = registerShirt("shirt_1066", "1066");
        public static final DeferredItem<Item> CIRCUITBOARD_SHIRT = registerShirt("circuitboard_shirt", "1234");
        public static final DeferredItem<Item> SHIRT_1067 = registerShirt("shirt_1067", "1067");
        public static final DeferredItem<Item> SHIRT_1068 = registerShirt("shirt_1068", "1068");
        public static final DeferredItem<Item> CAVEMAN_SHIRT = registerShirt("caveman_shirt", "1156", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> SHIRT_1069 = registerShirt("shirt_1069", "1069");
        public static final DeferredItem<Item> SHIRT_1070 = registerShirt("shirt_1070", "1070");
        public static final DeferredItem<Item> OFFICER_UNIFORM = registerShirt("officer_uniform", "1240", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> WHITE_OVERALLS_SHIRT = registerShirt("white_overalls_shirt", "1071");
        public static final DeferredItem<Item> SHIRT_1072 = registerShirt("shirt_1072", "1072");
        public static final DeferredItem<Item> SHIRT_1073 = registerShirt("shirt_1073", "1073");
        public static final DeferredItem<Item> SHIRT_1074 = registerShirt("shirt_1074", "1074");
        public static final DeferredItem<Item> HAPPY_SHIRT = registerShirt("happy_shirt", "1190");
        public static final DeferredItem<Item> JESTER_SHIRT = registerShirt("jester_shirt", "1192");
        public static final DeferredItem<Item> SHIRT_1075 = registerShirt("shirt_1075", "1075");
        public static final DeferredItem<Item> SHIRT_1076 = registerShirt("shirt_1076", "1076");
        public static final DeferredItem<Item> SHIRT_1077 = registerShirt("shirt_1077", "1077");
        public static final DeferredItem<Item> SHIRT_1078 = registerShirt("shirt_1078", "1078");
        public static final DeferredItem<Item> CLASSY_TOP_F = registerShirt("classy_top_f", "1202");
        public static final DeferredItem<Item> FAKE_MUSCLES_SHIRT = registerShirt("fake_muscles_shirt", "1153", ShirtCut.SHORT_SLEEVES, 0xF9AE89);
        public static final DeferredItem<Item> SHIRT_1079 = registerShirt("shirt_1079", "1079");
        public static final DeferredItem<Item> SHIRT_1080 = registerShirt("shirt_1080", "1080");
        public static final DeferredItem<Item> DYEABLE_SAILOR_SHIRT = registerShirt("dyeable_sailor_shirt", "1259", ShirtCut.SAILOR, 0xFF0000, true);
        public static final DeferredItem<Item> SHIRT_1081 = registerShirt("shirt_1081", "1081");
        public static final DeferredItem<Item> SHIRT_1082 = registerShirt("shirt_1082", "1082");
        public static final DeferredItem<Item> TRASH_CAN_SHIRT = registerShirt("trash_can_shirt", "1232", ShirtCut.BIN_SHELL);
        public static final DeferredItem<Item> TUNNELERS_JERSEY = registerShirt("tunnelers_jersey", "1180");
        public static final DeferredItem<Item> CAMO_SHIRT = registerShirt("camo_shirt", "1274");
        public static final DeferredItem<Item> GREEN_BUTTONED_VEST = registerShirt("green_buttoned_vest", "1281", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> SHIRT_1083 = registerShirt("shirt_1083", "1083");
        public static final DeferredItem<Item> SHIRT_1084 = registerShirt("shirt_1084", "1084");
        public static final DeferredItem<Item> SHORT_JACKET = registerShirt("short_jacket", "1271", ShirtCut.OPEN_JACKET, 0xFF0000, true);
        public static final DeferredItem<Item> COLLARED_SHIRT = registerShirt("collared_shirt", "1248", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> SHIRT_1085 = registerShirt("shirt_1085", "1085");
        public static final DeferredItem<Item> SHIRT_1116 = registerShirt("shirt_1116", "1116");
        public static final DeferredItem<Item> SHIRT_1118 = registerShirt("shirt_1118", "1118");
        public static final DeferredItem<Item> SHIRT_1126 = registerShirt("shirt_1126", "1126");
        public static final DeferredItem<Item> SHIRT_1099 = registerShirt("shirt_1099", "1099");
        public static final DeferredItem<Item> SHIRT_1103 = registerShirt("shirt_1103", "1103");
        public static final DeferredItem<Item> SHIRT_1106 = registerShirt("shirt_1106", "1106");
        public static final DeferredItem<Item> SHIRT_1089 = registerShirt("shirt_1089", "1089");
        public static final DeferredItem<Item> NEAT_BOW_SHIRT = registerShirt("neat_bow_shirt", "1087");
        public static final DeferredItem<Item> SHIRT_1088 = registerShirt("shirt_1088", "1088");
        public static final DeferredItem<Item> SHIRT_1092 = registerShirt("shirt_1092", "1092");
        public static final DeferredItem<Item> SHIRT_1090 = registerShirt("shirt_1090", "1090");
        public static final DeferredItem<Item> SHIRT_1091 = registerShirt("shirt_1091", "1091");
        public static final DeferredItem<Item> SHIRT_1093 = registerShirt("shirt_1093", "1093");
        public static final DeferredItem<Item> SHIRT_1094 = registerShirt("shirt_1094", "1094");
        public static final DeferredItem<Item> SHIRT_1095 = registerShirt("shirt_1095", "1095");
        public static final DeferredItem<Item> SHIRT_1096 = registerShirt("shirt_1096", "1096");
        public static final DeferredItem<Item> SHIRT_1097 = registerShirt("shirt_1097", "1097");
        public static final DeferredItem<Item> SHIRT_1098 = registerShirt("shirt_1098", "1098", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> SHIRT_1100 = registerShirt("shirt_1100", "1100");
        public static final DeferredItem<Item> SHIRT_1101 = registerShirt("shirt_1101", "1101", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SHIRT_1102 = registerShirt("shirt_1102", "1102");
        public static final DeferredItem<Item> SHIRT_1104 = registerShirt("shirt_1104", "1104");
        public static final DeferredItem<Item> SHIRT_1107 = registerShirt("shirt_1107", "1107");
        public static final DeferredItem<Item> SHIRT_1108 = registerShirt("shirt_1108", "1108");
        public static final DeferredItem<Item> SHIRT_1109 = registerShirt("shirt_1109", "1109");
        public static final DeferredItem<Item> SHIRT_1110 = registerShirt("shirt_1110", "1110");
        public static final DeferredItem<Item> SHIRT_1111 = registerShirt("shirt_1111", "1111");
        public static final DeferredItem<Item> SHIRT_1112 = registerShirt("shirt_1112", "1112");
        public static final DeferredItem<Item> SHIRT_1113 = registerShirt("shirt_1113", "1113");
        public static final DeferredItem<Item> SHIRT_1114 = registerShirt("shirt_1114", "1114");
        public static final DeferredItem<Item> SHIRT_1115 = registerShirt("shirt_1115", "1115");
        public static final DeferredItem<Item> SHIRT_1117 = registerShirt("shirt_1117", "1117");
        public static final DeferredItem<Item> SHIRT_1119 = registerShirt("shirt_1119", "1119");
        public static final DeferredItem<Item> SHIRT_1120 = registerShirt("shirt_1120", "1120");
        public static final DeferredItem<Item> SHIRT_1121 = registerShirt("shirt_1121", "1121");
        public static final DeferredItem<Item> SHIRT_1122 = registerShirt("shirt_1122", "1122");
        public static final DeferredItem<Item> SHIRT_AND_TIE = registerShirt("shirt_and_tie", "1123", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> SHIRT_1124 = registerShirt("shirt_1124", "1124");
        public static final DeferredItem<Item> SHIRT_1125 = registerShirt("shirt_1125", "1125");
        public static final DeferredItem<Item> EMILYS_MAGIC_SHIRT = registerShirt("emilys_magic_shirt", "1127");
        public static final DeferredItem<Item> STRIPED_SHIRT = registerShirt("striped_shirt", "1128", ShirtCut.SHORT_SLEEVES, 0xFFEBCB);
        public static final DeferredItem<Item> TANK_TOP_M = registerShirt("tank_top_m", "1129", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> TANK_TOP_F = registerShirt("tank_top_f", "1130", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> COWBOY_PONCHO = registerShirt("cowboy_poncho", "1131", ShirtCut.PONCHO, 0xFFEBCB);
        public static final DeferredItem<Item> BIKINI_TOP = registerShirt("bikini_top", "1134", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> WUMBUS_SHIRT = registerShirt("wumbus_shirt", "1135");
        public static final DeferredItem<Item> EIGHTIES_SHIRT_F = registerShirt("eighties_shirt_f", "1136", ShirtCut.SHORT_SLEEVES, 0xFFEBCB);
        public static final DeferredItem<Item> LETTERMAN_JACKET = registerShirt("letterman_jacket", "1137", ShirtCut.LONG_SLEEVES, 0xCF2815, true);
        public static final DeferredItem<Item> STRAPPED_TOP = registerShirt("strapped_top", "1139", ShirtCut.SLEEVELESS, 0xFFEBCB);
        public static final DeferredItem<Item> BUTTON_DOWN_SHIRT = registerShirt("button_down_shirt", "1140", ShirtCut.SHORT_SLEEVES, 0xFFEBCB);
        public static final DeferredItem<Item> CROP_TOP_SHIRT = registerShirt("crop_top_shirt", "1141", ShirtCut.SHORT_SLEEVES, 0xFFEBCB);
        public static final DeferredItem<Item> TIE_DYE_SHIRT = registerShirt("tie_dye_shirt", "1143");
        public static final DeferredItem<Item> SHIRT_1144 = registerShirt("shirt_1144", "1144");
        public static final DeferredItem<Item> SHIRT_1145 = registerShirt("shirt_1145", "1145");
        public static final DeferredItem<Item> SHIRT_1146 = registerShirt("shirt_1146", "1146");
        public static final DeferredItem<Item> SHIRT_1147 = registerShirt("shirt_1147", "1147");
        public static final DeferredItem<Item> STEEL_BREASTPLATE = registerShirt("steel_breastplate", "1148", ShirtCut.BREASTPLATE);
        public static final DeferredItem<Item> COPPER_BREASTPLATE = registerShirt("copper_breastplate", "1149", ShirtCut.BREASTPLATE);
        public static final DeferredItem<Item> GOLD_BREASTPLATE = registerShirt("gold_breastplate", "1150", ShirtCut.BREASTPLATE);
        public static final DeferredItem<Item> IRIDIUM_BREASTPLATE = registerShirt("iridium_breastplate", "1151", ShirtCut.BREASTPLATE);
        public static final DeferredItem<Item> EIGHTIES_SHIRT_M = registerShirt("eighties_shirt_m", "1152", ShirtCut.SHORT_SLEEVES, 0xFFEBCB);
        public static final DeferredItem<Item> FLANNEL_SHIRT = registerShirt("flannel_shirt", "1154", ShirtCut.LONG_SLEEVES, 0xFFFFFF);
        public static final DeferredItem<Item> BOMBER_JACKET = registerShirt("bomber_jacket", "1155", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> FISHING_VEST = registerShirt("fishing_vest", "1157");
        public static final DeferredItem<Item> FISH_SHIRT = registerShirt("fish_shirt", "1158", ShirtCut.SHORT_SLEEVES, 0x96C864, true);
        public static final DeferredItem<Item> SHIRT_AND_BELT = registerShirt("shirt_and_belt", "1159", ShirtCut.SHORT_SLEEVES, 0xFFFFFF, true);
        public static final DeferredItem<Item> GRAY_HOODIE = registerShirt("gray_hoodie", "1160", ShirtCut.HOODIE);
        public static final DeferredItem<Item> BLUE_HOODIE = registerShirt("blue_hoodie", "1161", ShirtCut.HOODIE);
        public static final DeferredItem<Item> RED_HOODIE = registerShirt("red_hoodie", "1162", ShirtCut.HOODIE);
        public static final DeferredItem<Item> DENIM_JACKET = registerShirt("denim_jacket", "1163", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> TRACK_JACKET = registerShirt("track_jacket", "1164", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> ORANGE_GI = registerShirt("orange_gi", "1166", ShirtCut.SLEEVELESS, 0xFFFFFF, true);
        public static final DeferredItem<Item> GRAY_VEST = registerShirt("gray_vest", "1167", ShirtCut.WAISTCOAT);
        public static final DeferredItem<Item> KELP_SHIRT = registerShirt("kelp_shirt", "1168", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> STUDDED_VEST = registerShirt("studded_vest", "1169", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> GAUDY_SHIRT = registerShirt("gaudy_shirt", "1170", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> OASIS_GOWN = registerShirt("oasis_gown", "1171", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> BLACKSMITH_APRON = registerShirt("blacksmith_apron", "1172");
        public static final DeferredItem<Item> DYEABLE_NEAT_BOW_SHIRT = registerShirt("dyeable_neat_bow_shirt", "1173", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> HIGH_WAISTED_SHIRT_TOP = registerShirt("high_waisted_shirt_top", "1175", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> IRIDIUM_ENERGY_SHIRT = registerShirt("iridium_energy_shirt", "1179");
        public static final DeferredItem<Item> SHIRT_1181 = registerShirt("shirt_1181", "1181");
        public static final DeferredItem<Item> SHIRT_1182 = registerShirt("shirt_1182", "1182");
        public static final DeferredItem<Item> RED_TUXEDO = registerShirt("red_tuxedo", "1184", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> NAVY_TUXEDO = registerShirt("navy_tuxedo", "1185", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> HOLIDAY_SHIRT = registerShirt("holiday_shirt", "1186", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> LEAFY_TOP = registerShirt("leafy_top", "1187");
        public static final DeferredItem<Item> GREEN_BELTED_SHIRT_1189 = registerShirt("green_belted_shirt_1189", "1189");
        public static final DeferredItem<Item> SHIRT_WITH_BOW = registerShirt("shirt_with_bow", "1191", ShirtCut.SHORT_SLEEVES, 0xFF0000);
        public static final DeferredItem<Item> OCEAN_SHIRT = registerShirt("ocean_shirt", "1193");
        public static final DeferredItem<Item> BANDANA_SHIRT_1195 = registerShirt("bandana_shirt_1195", "1195");
        public static final DeferredItem<Item> BACKPACK_SHIRT = registerShirt("backpack_shirt", "1196", ShirtCut.FIELD_SATCHEL, 0xFF0000, true);
        public static final DeferredItem<Item> PURPLE_BLOUSE = registerShirt("purple_blouse", "1197");
        public static final DeferredItem<Item> VINTAGE_POLO = registerShirt("vintage_polo", "1198");
        public static final DeferredItem<Item> STAR_SHIRT = registerShirt("star_shirt", "1200", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> CLASSY_TOP_M = registerShirt("classy_top_m", "1201");
        public static final DeferredItem<Item> BANDANA_SHIRT_1203 = registerShirt("bandana_shirt_1203", "1203");
        public static final DeferredItem<Item> VACATION_SHIRT = registerShirt("vacation_shirt", "1204");
        public static final DeferredItem<Item> GREEN_THUMB_SHIRT = registerShirt("green_thumb_shirt", "1205");
        public static final DeferredItem<Item> BANDANA_SHIRT_1206 = registerShirt("bandana_shirt_1206", "1206");
        public static final DeferredItem<Item> SPORTS_SHIRT = registerShirt("sports_shirt", "1209", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> HEART_SHIRT_1210 = registerShirt("heart_shirt_1210", "1210", ShirtCut.SHORT_SLEEVES, 0xFFFFFF, true);
        public static final DeferredItem<Item> DARK_JACKET = registerShirt("dark_jacket", "1211", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SUNSET_SHIRT = registerShirt("sunset_shirt", "1212");
        public static final DeferredItem<Item> CHEF_COAT = registerShirt("chef_coat", "1213", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> SHIRT_O_THE_SEA = registerShirt("shirt_o_the_sea", "1214");
        public static final DeferredItem<Item> ARCANE_SHIRT = registerShirt("arcane_shirt", "1215");
        public static final DeferredItem<Item> PLAIN_OVERALLS = registerShirt("plain_overalls", "1216", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> SLEEVELESS_OVERALLS = registerShirt("sleeveless_overalls", "1217", ShirtCut.SLEEVELESS, 0xFF0000, true);
        public static final DeferredItem<Item> CARDIGAN = registerShirt("cardigan", "1218", ShirtCut.LONG_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> YOBA_SHIRT = registerShirt("yoba_shirt", "1219");
        public static final DeferredItem<Item> NECKLACE_SHIRT = registerShirt("necklace_shirt", "1220", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> BELTED_COAT = registerShirt("belted_coat", "1221", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> GOLD_TRIMMED_SHIRT = registerShirt("gold_trimmed_shirt", "1222", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> PRISMATIC_SHIRT = registerShirt("prismatic_shirt", "1223", ShirtCut.LONG_PENDANT, null, true);
        public static final DeferredItem<Item> PENDANT_SHIRT = registerShirt("pendant_shirt", "1224", ShirtCut.PENDANT, 0xFF0000, true);
        public static final DeferredItem<Item> HIGH_HEAT_SHIRT = registerShirt("high_heat_shirt", "1225");
        public static final DeferredItem<Item> FLAMES_SHIRT = registerShirt("flames_shirt", "1226");
        public static final DeferredItem<Item> ANTIQUITY_SHIRT = registerShirt("antiquity_shirt", "1227");
        public static final DeferredItem<Item> SOFT_ARROW_SHIRT = registerShirt("soft_arrow_shirt", "1228");
        public static final DeferredItem<Item> DOLL_SHIRT = registerShirt("doll_shirt", "1229");
        public static final DeferredItem<Item> JEWELRY_SHIRT = registerShirt("jewelry_shirt", "1230");
        public static final DeferredItem<Item> CANVAS_JACKET = registerShirt("canvas_jacket", "1231", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> RUSTY_SHIRT = registerShirt("rusty_shirt", "1233");
        public static final DeferredItem<Item> FLUFFY_SHIRT = registerShirt("fluffy_shirt", "1235");
        public static final DeferredItem<Item> SAUCE_STAINED_SHIRT = registerShirt("sauce_stained_shirt", "1236");
        public static final DeferredItem<Item> BROWN_SUIT = registerShirt("brown_suit", "1237", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> GOLDEN_SHIRT = registerShirt("golden_shirt", "1238");
        public static final DeferredItem<Item> CAPTAINS_UNIFORM = registerShirt("captains_uniform", "1239", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> RANGER_UNIFORM = registerShirt("ranger_uniform", "1241", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> BLUE_LONG_VEST = registerShirt("blue_long_vest", "1242", ShirtCut.LONG_WAISTCOAT);
        public static final DeferredItem<Item> REGAL_MANTLE = registerShirt("regal_mantle", "1243", ShirtCut.PONCHO);
        public static final DeferredItem<Item> RELIC_SHIRT = registerShirt("relic_shirt", "1244");
        public static final DeferredItem<Item> BOBO_SHIRT = registerShirt("bobo_shirt", "1245");
        public static final DeferredItem<Item> FRIED_EGG_SHIRT = registerShirt("fried_egg_shirt", "1246");
        public static final DeferredItem<Item> BURGER_SHIRT = registerShirt("burger_shirt", "1247");
        public static final DeferredItem<Item> TOASTED_SHIRT = registerShirt("toasted_shirt", "1249");
        public static final DeferredItem<Item> CARP_SHIRT = registerShirt("carp_shirt", "1250");
        public static final DeferredItem<Item> RED_FLANNEL_SHIRT = registerShirt("red_flannel_shirt", "1251", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> TORTILLA_SHIRT = registerShirt("tortilla_shirt", "1252");
        public static final DeferredItem<Item> WARM_FLANNEL_SHIRT = registerShirt("warm_flannel_shirt", "1253", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> GREEN_FLANNEL_SHIRT = registerShirt("green_flannel_shirt", "1255", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> MOREL_SHIRT = registerShirt("morel_shirt", "1257");
        public static final DeferredItem<Item> SPRING_SHIRT = registerShirt("spring_shirt", "1258");
        public static final DeferredItem<Item> WHITE_COLLAR_SAILOR_SHIRT = registerShirt("white_collar_sailor_shirt", "1261", ShirtCut.SAILOR, 0xFF0000, true);
        public static final DeferredItem<Item> DARK_BANDANA_SHIRT = registerShirt("dark_bandana_shirt", "1262", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> DARK_HIGHLIGHT_SHIRT = registerShirt("dark_highlight_shirt", "1263", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> OMNI_SHIRT = registerShirt("omni_shirt", "1264");
        public static final DeferredItem<Item> BRIDAL_SHIRT = registerShirt("bridal_shirt", "1265");
        public static final DeferredItem<Item> ORANGE_BOW_SHIRT = registerShirt("orange_bow_shirt", "1267");
        public static final DeferredItem<Item> WHITE_OVERALLS = registerShirt("white_overalls", "1268");
        public static final DeferredItem<Item> POUR_OVER_SHIRT = registerShirt("pour_over_shirt", "1269");
        public static final DeferredItem<Item> GREEN_JACKET_SHIRT = registerShirt("green_jacket_shirt", "1270", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> POLKA_DOT_SHIRT = registerShirt("polka_dot_shirt", "1272", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> WHITE_DOT_SHIRT = registerShirt("white_dot_shirt", "1273", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> DIRT_SHIRT = registerShirt("dirt_shirt", "1275");
        public static final DeferredItem<Item> SILKY_SHIRT = registerShirt("silky_shirt", "1277", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> BLUE_BUTTONED_VEST = registerShirt("blue_buttoned_vest", "1278", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> FADED_DENIM_SHIRT = registerShirt("faded_denim_shirt", "1279");
        public static final DeferredItem<Item> RED_BUTTONED_VEST = registerShirt("red_buttoned_vest", "1280", ShirtCut.SHORT_SLEEVES, 0xFF0000, true);
        public static final DeferredItem<Item> TOMATO_SHIRT = registerShirt("tomato_shirt", "1282", ShirtCut.SLEEVELESS);
        public static final DeferredItem<Item> FRINGED_VEST = registerShirt("fringed_vest", "1283", ShirtCut.WAISTCOAT, 0x0032C8, true);
        public static final DeferredItem<Item> GLOBBY_SHIRT = registerShirt("globby_shirt", "1284", ShirtCut.SHORT_SLEEVES, 0x0032C8);
        public static final DeferredItem<Item> MIDNIGHT_DOG_JACKET = registerShirt("midnight_dog_jacket", "1285", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> SHRIMP_ENTHUSIAST_SHIRT = registerShirt("shrimp_enthusiast_shirt", "1286");
        public static final DeferredItem<Item> TEA_SHIRT = registerShirt("tea_shirt", "1287");
        public static final DeferredItem<Item> TRINKET_SHIRT = registerShirt("trinket_shirt", "1288");
        public static final DeferredItem<Item> DARKNESS_SUIT = registerShirt("darkness_suit", "1289", ShirtCut.LONG_SLEEVES);
        public static final DeferredItem<Item> MINERAL_DOG_JACKET = registerShirt("mineral_dog_jacket", "1290", ShirtCut.OPEN_JACKET);
        public static final DeferredItem<Item> MAGENTA_SHIRT = registerShirt("magenta_shirt", "1291");
        public static final DeferredItem<Item> GINGER_OVERALLS = registerShirt("ginger_overalls", "1292");
        public static final DeferredItem<Item> BANANA_SHIRT = registerShirt("banana_shirt", "1293");
        public static final DeferredItem<Item> HOT_PINK_SHIRT = registerShirt("hot_pink_shirt", "1295");
        public static final DeferredItem<Item> TROPICAL_SUNRISE_SHIRT = registerShirt("tropical_sunrise_shirt", "1296");
        public static final DeferredItem<Item> ISLAND_BIKINI = registerShirt("island_bikini", "1297", ShirtCut.SLEEVELESS, 0xFFC300);
        public static final DeferredItem<Item> MAGIC_SPRINKLE_SHIRT = registerShirt("magic_sprinkle_shirt", "1997", ShirtCut.SHORT_SLEEVES, null, true);
        public static final DeferredItem<Item> PRISMATIC_SHIRT_DARK_SLEEVES = registerShirt("prismatic_shirt_dark_sleeves", "1998", ShirtCut.SHORT_SLEEVES, null, true);
        public static final DeferredItem<Item> PRISMATIC_SHIRT_LIGHT_SLEEVES = registerShirt("prismatic_shirt_light_sleeves", "1999", ShirtCut.SHORT_SLEEVES, null, true);
        public static final DeferredItem<Item> MYSTERY_SHIRT = registerShirt("mystery_shirt", "MysteryShirt");
        public static final DeferredItem<Item> TRIMMED_LUCKY_PURPLE_SHORTS = ITEMS.register("trimmed_lucky_purple_shorts",
                        () -> new com.stardew.craft.item.cosmetic.StardewPantsItem("15", 0, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> LUCKY_PURPLE_SHORTS = ITEMS.register("lucky_purple_shorts",
                        () -> new LuckyPurpleShortsItem(ModBlocks.LUCKY_PURPLE_SHORTS.get(), new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STRANGE_DOLL_GREEN = ITEMS.register("strange_doll_green",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 1000, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> STRANGE_DOLL_YELLOW = ITEMS.register("strange_doll_yellow",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 1000, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOSSILIZED_SPINE = ITEMS.register("fossilized_spine",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOSSILIZED_TAIL = ITEMS.register("fossilized_tail",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SNAKE_SKULL = ITEMS.register("snake_skull",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MUMMIFIED_FROG = ITEMS.register("mummified_frog",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TENT_KIT = ITEMS.register("tent_kit",
                        () -> new StardewBlockItem(ModBlocks.TENT_KIT.get(), "stardewcraft.type.resource", 200, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> COOKOUT_KIT = ITEMS.register("cookout_kit",
                        () -> new StardewBlockItem(ModBlocks.COOKOUT_KIT.get(), "stardewcraft.type.resource", 80, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MUMMIFIED_BAT = ITEMS.register("mummified_bat",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOSSILIZED_SKULL = ITEMS.register("fossilized_skull",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOSSILIZED_LEG = ITEMS.register("fossilized_leg",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FOSSILIZED_RIBS = ITEMS.register("fossilized_ribs",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SNAKE_VERTEBRAE = ITEMS.register("snake_vertebrae",
                        () -> new SimpleStardewItem("stardewcraft.type.resource", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SKULL_RECOVERY_HEART = ITEMS.register("skull_recovery_heart",
                        () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties()));

        public static final DeferredItem<Item> GOLDEN_WALNUT = ITEMS.register("golden_walnut",
                        () -> new SimpleStardewItem("stardewcraft.type.special", -1, new Item.Properties().stacksTo(999).fireResistant()));
        public static final DeferredItem<Item> FOREST_GOLD_COIN = ITEMS.register("gold_coin",
                        () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> QI_GEM = ITEMS.register("qi_gem",
                        () -> new SimpleStardewItem("stardewcraft.type.special", -1, new Item.Properties()));

        public static final DeferredItem<Item> PREHISTORIC_SCAPULA = ITEMS.register("prehistoric_scapula",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PREHISTORIC_TIBIA = ITEMS.register("prehistoric_tibia",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PREHISTORIC_SKULL = ITEMS.register("prehistoric_skull",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SKELETAL_HAND = ITEMS.register("skeletal_hand",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PREHISTORIC_RIB = ITEMS.register("prehistoric_rib",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PREHISTORIC_VERTEBRA = ITEMS.register("prehistoric_vertebra",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SKELETAL_TAIL = ITEMS.register("skeletal_tail",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> NAUTILUS_FOSSIL = ITEMS.register("nautilus_fossil",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 80, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> AMPHIBIAN_FOSSIL = ITEMS.register("amphibian_fossil",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 150, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PALM_FOSSIL = ITEMS.register("palm_fossil",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TRILOBITE = ITEMS.register("trilobite",
                        () -> new SimpleStardewItem("stardewcraft.type.artifact", 50, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> MIXED_SEEDS = ITEMS.register("mixed_seeds",
                        () -> new MixedSeedsItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> MIXED_FLOWER_SEEDS = ITEMS.register("mixed_flower_seeds",
                        () -> new MixedFlowerSeedsItem(new Item.Properties().stacksTo(999)));

        // SDV Wild Seeds (seasonal forage seeds) — IDs 495-498
        // SDV: Spring Seeds sell=35, Summer=55, Fall=45, Winter=30
        public static final DeferredItem<Item> SPRING_SEEDS = ITEMS.register("spring_seeds",
                        () -> new WildSeedsItem(0, 35, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> SUMMER_SEEDS = ITEMS.register("summer_seeds",
                        () -> new WildSeedsItem(1, 55, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> FALL_SEEDS = ITEMS.register("fall_seeds",
                        () -> new WildSeedsItem(2, 45, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> WINTER_SEEDS = ITEMS.register("winter_seeds",
                        () -> new WildSeedsItem(3, 30, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> GRASS_STARTER = ITEMS.register("grass_starter",
                                                () -> new GrassStarterItem(ModBlocks.PASTURE_GRASS, 50, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> BLUE_GRASS_STARTER = ITEMS.register("blue_grass_starter",
                                                () -> new GrassStarterItem(ModBlocks.BLUE_PASTURE_GRASS, 50, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> TEA_SAPLING = ITEMS.register("tea_sapling",
                        () -> new TeaSaplingItem(ModBlocks.TEA_BUSH, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> TEA_LEAVES = ITEMS.register("tea_leaves",
                        () -> new SimpleStardewItem("stardewcraft.type.crop", 50,
                                        new Item.Properties().stacksTo(999)));

        // 鏍戠瀛愶紙鏉ヨ嚜鏄熼湶璋凤細姗″瓙/鏋爲绉嶅瓙/鏉炬灉/妗冭姳蹇冩湪绉嶅瓙/绁炵鏍戠锛?
        public static final DeferredItem<Item> MOSSY_SEED = ITEMS.register("mossy_seed",
                        () -> new TreeSeedItem.Mossy(new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> ACORN = ITEMS.register("acorn",
                        () -> new TreeSeedItem(ModBlocks.WILD_OAK_SAPLING0, 20, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAPLE_SEED = ITEMS.register("maple_seed",
                        () -> new TreeSeedItem(ModBlocks.WILD_MAPLE_SAPLING0, 5, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> PINE_CONE = ITEMS.register("pine_cone",
                        () -> new TreeSeedItem(ModBlocks.WILD_PINE_SAPLING0, 5, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> MAHOGANY_SEED = ITEMS.register("mahogany_seed",
                        () -> new TreeSeedItem(ModBlocks.WILD_MAHOGANY_SAPLING0, 100, new Item.Properties().stacksTo(999)));
        public static final DeferredItem<Item> HORSE_FLUTE = ITEMS.register("horse_flute",
                        () -> new com.stardew.craft.horse.HorseFluteItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> MUSHROOM_TREE_SEED = ITEMS.register("mushroom_tree_seed",
                        () -> new TreeSeedItem(ModBlocks.MUSHROOM_TREE_SAPLING, 100, new Item.Properties().stacksTo(999)));

        public static final DeferredItem<Item> MYSTIC_TREE_SEED = ITEMS.register("mystic_tree_seed",
                        () -> new TreeSeedItem(ModBlocks.WILD_MYSTIC_TREE_SAPLING0, 100, new Item.Properties().stacksTo(999)));
        private static java.util.Map<FruitTreeType, DeferredItem<Item>> registerFruitTreeSaplings() {
                java.util.LinkedHashMap<FruitTreeType, DeferredItem<Item>> items = new java.util.LinkedHashMap<>();
                for (FruitTreeType type : FruitTreeType.values()) {
                        items.put(type, ITEMS.register(type.saplingItemId(),
                                        () -> new com.stardew.craft.item.tree.fruit.FruitTreeSaplingItem(
                                                        type,
                                                        ModBlocks.FRUIT_TREE_SAPLINGS.get(type),
                                                        new Item.Properties().stacksTo(999))));
                }
                return java.util.Collections.unmodifiableMap(items);
        }

        public static final java.util.Map<FruitTreeType, DeferredItem<Item>> FRUIT_TREE_SAPLINGS = registerFruitTreeSaplings();
        public static final DeferredItem<Item> CHERRY_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.CHERRY);
        public static final DeferredItem<Item> APRICOT_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.APRICOT);
        public static final DeferredItem<Item> ORANGE_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.ORANGE);
        public static final DeferredItem<Item> PEACH_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.PEACH);
        public static final DeferredItem<Item> POMEGRANATE_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.POMEGRANATE);
        public static final DeferredItem<Item> APPLE_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.APPLE);
        public static final DeferredItem<Item> BANANA_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.BANANA);
        public static final DeferredItem<Item> MANGO_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.MANGO);

    // 鑲ユ枡锛堝榻?Stardew Valley锛氬搧璐ㄧ被鑲ユ枡锛?
    public static final DeferredItem<Item> BASIC_FERTILIZER = ITEMS.register("basic_fertilizer",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.BASIC_FERTILIZER, 
                    2, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> QUALITY_FERTILIZER = ITEMS.register("quality_fertilizer",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.QUALITY_FERTILIZER, 
                    10, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DELUXE_FERTILIZER = ITEMS.register("deluxe_fertilizer",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.DELUXE_FERTILIZER, 
                    70, new Item.Properties().stacksTo(999)));

    // 鑲ユ枡锛堝榻?Stardew Valley锛氫繚婀垮湡澹わ級
    public static final DeferredItem<Item> BASIC_RETAINING_SOIL = ITEMS.register("basic_retaining_soil",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.BASIC_RETAINING_SOIL, 
                    4, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> QUALITY_RETAINING_SOIL = ITEMS.register("quality_retaining_soil",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.QUALITY_RETAINING_SOIL, 
                    5, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DELUXE_RETAINING_SOIL = ITEMS.register("deluxe_retaining_soil",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.DELUXE_RETAINING_SOIL, 
                    30, new Item.Properties().stacksTo(999)));

    // 鑲ユ枡锛堝榻?Stardew Valley锛氱敓闀挎縺绱狅級
    public static final DeferredItem<Item> SPEED_GRO = ITEMS.register("speed_gro",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.SPEED_GRO, 
                    20, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DELUXE_SPEED_GRO = ITEMS.register("deluxe_speed_gro",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.DELUXE_SPEED_GRO, 
                    40, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HYPER_SPEED_GRO = ITEMS.register("hyper_speed_gro",
            () -> new FertilizerItem(com.stardew.craft.block.FertilizerType.HYPER_SPEED_GRO, 
                    70, new Item.Properties().stacksTo(999)));

    // 鑲ユ枡锛堝榻?Stardew Valley锛氭爲鑲ワ級娉ㄦ剰锛氭爲鑲ヤ笉鐢ㄤ簬鑰曞湴锛屾殏鏃朵繚鐣橲impleStardewItem
    public static final DeferredItem<Item> TREE_FERTILIZER = ITEMS.register("tree_fertilizer",
            () -> new TreeFertilizerItem(10, new Item.Properties().stacksTo(999)));

    // 鎵撻€犵墿鍝?
    public static final DeferredItem<Item> FAIRY_DUST = ITEMS.register("fairy_dust",
            () -> new FairyDustItem(300, new Item.Properties().stacksTo(999)));

    // 绉嶅瓙
    public static final DeferredItem<Item> AMARANTH_SEEDS = ITEMS.register("amaranth_seeds",
            () -> new AmaranthSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ANCIENT_FRUIT_SEEDS = ITEMS.register("ancient_fruit_seeds",
            () -> new AncientFruitSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ARTICHOKE_SEEDS = ITEMS.register("artichoke_seeds",
            () -> new ArtichokeSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BEET_SEEDS = ITEMS.register("beet_seeds",
            () -> new BeetSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BLUE_JAZZ_SEEDS = ITEMS.register("blue_jazz_seeds",
            () -> new BlueJazzSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BLUEBERRY_SEEDS = ITEMS.register("blueberry_seeds",
            () -> new BlueberrySeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BOK_CHOY_SEEDS = ITEMS.register("bok_choy_seeds",
            () -> new BokChoySeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BROCCOLI_SEEDS = ITEMS.register("broccoli_seeds",
            () -> new BroccoliSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CARROT_SEEDS = ITEMS.register("carrot_seeds",
            () -> new CarrotSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CAULIFLOWER_SEEDS = ITEMS.register("cauliflower_seeds",
            () -> new CauliflowerSeedItem(new Item.Properties().stacksTo(999)));
    
    // 娉ㄦ剰锛氬挅鍟¤眴鑷繁灏辨槸绉嶅瓙锛屼笉闇€瑕佸崟鐙殑绉嶅瓙鐗╁搧
    
    public static final DeferredItem<Item> CORN_SEEDS = ITEMS.register("corn_seeds",
            () -> new CornSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CRANBERRY_SEEDS = ITEMS.register("cranberry_seeds",
            () -> new CranberrySeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> EGGPLANT_SEEDS = ITEMS.register("eggplant_seeds",
            () -> new EggplantSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> FAIRY_ROSE_SEEDS = ITEMS.register("fairy_rose_seeds",
            () -> new FairyRoseSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GARLIC_SEEDS = ITEMS.register("garlic_seeds",
            () -> new GarlicSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GRAPE_SEEDS = ITEMS.register("grape_seeds",
            () -> new GrapeSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GREEN_BEAN_SEEDS = ITEMS.register("green_bean_seeds",
            () -> new GreenBeanSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> HOPS_SEEDS = ITEMS.register("hops_seeds",
            () -> new HopsSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> HOT_PEPPER_SEEDS = ITEMS.register("hot_pepper_seeds",
            () -> new HotPepperSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> KALE_SEEDS = ITEMS.register("kale_seeds",
            () -> new KaleSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> MELON_SEEDS = ITEMS.register("melon_seeds",
            () -> new MelonSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PARSNIP_SEEDS = ITEMS.register("parsnip_seeds",
            () -> new ParsnipSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> POPPY_SEEDS = ITEMS.register("poppy_seeds",
            () -> new PoppySeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> POTATO_SEEDS = ITEMS.register("potato_seeds",
            () -> new PotatoSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> POWDER_MELON_SEEDS = ITEMS.register("powder_melon_seeds",
            () -> new PowderMelonSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PUMPKIN_SEEDS = ITEMS.register("pumpkin_seeds",
            () -> new PumpkinSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RADISH_SEEDS = ITEMS.register("radish_seeds",
            () -> new RadishSeedItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> RARE_SEED = ITEMS.register("rare_seed",
            () -> new RareSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RED_CABBAGE_SEEDS = ITEMS.register("red_cabbage_seeds",
            () -> new RedCabbageSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RHUBARB_SEEDS = ITEMS.register("rhubarb_seeds",
            () -> new RhubarbSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> STARFRUIT_SEEDS = ITEMS.register("starfruit_seeds",
            () -> new StarfruitSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> STRAWBERRY_SEEDS = ITEMS.register("strawberry_seeds",
            () -> new StrawberrySeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUMMER_SPANGLE_SEEDS = ITEMS.register("summer_spangle_seeds",
            () -> new SummerSpangleSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUMMER_SQUASH_SEEDS = ITEMS.register("summer_squash_seeds",
            () -> new SummerSquashSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUNFLOWER_SEEDS = ITEMS.register("sunflower_seeds",
            () -> new SunflowerSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TOMATO_SEEDS = ITEMS.register("tomato_seeds",
            () -> new TomatoSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TULIP_SEEDS = ITEMS.register("tulip_seeds",
            () -> new TulipSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> WHEAT_SEEDS = ITEMS.register("wheat_seeds",
            () -> new WheatSeedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> YAM_SEEDS = ITEMS.register("yam_seeds",
            () -> new YamSeedItem(new Item.Properties().stacksTo(999)));
    
    // 浣滅墿 (浣跨敤鍝佽川绯荤粺)
    public static final DeferredItem<Item> AMARANTH = ITEMS.register("amaranth",
            () -> new AmaranthItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ANCIENT_FRUIT = ITEMS.register("ancient_fruit",
            () -> new AncientFruitItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ARTICHOKE = ITEMS.register("artichoke",
            () -> new ArtichokeItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BEET = ITEMS.register("beet",
            () -> new BeetItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BLUE_JAZZ = ITEMS.register("blue_jazz",
            () -> new BlueJazzItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BLUEBERRY = ITEMS.register("blueberry",
            () -> new BlueberryItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BOK_CHOY = ITEMS.register("bok_choy",
            () -> new BokChoyItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BROCCOLI = ITEMS.register("broccoli",
            () -> new BroccoliItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CARROT = ITEMS.register("carrot",
            () -> new CarrotItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CAULIFLOWER = ITEMS.register("cauliflower",
            () -> new CauliflowerItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> COFFEE_BEAN = ITEMS.register("coffee_bean",
            () -> new CoffeeBeanItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CORN = ITEMS.register("corn",
            () -> new CornItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CRANBERRY = ITEMS.register("cranberry",
            () -> new CranberryItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> EGGPLANT = ITEMS.register("eggplant",
            () -> new EggplantItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> FAIRY_ROSE = ITEMS.register("fairy_rose",
            () -> new FairyRoseItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GARLIC = ITEMS.register("garlic",
            () -> new GarlicItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GRAPE = ITEMS.register("grape",
            () -> new GrapeItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GREEN_BEAN = ITEMS.register("green_bean",
            () -> new GreenBeanItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> HOPS = ITEMS.register("hops",
            () -> new HopsItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> HOT_PEPPER = ITEMS.register("hot_pepper",
            () -> new HotPepperItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> KALE = ITEMS.register("kale",
            () -> new KaleItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> MELON = ITEMS.register("melon",
            () -> new MelonItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PARSNIP = ITEMS.register("parsnip",
            () -> new ParsnipItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> POPPY = ITEMS.register("poppy",
            () -> new PoppyItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> POTATO = ITEMS.register("potato",
            () -> new PotatoItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> POWDER_MELON = ITEMS.register("powder_melon",
            () -> new PowderMelonItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PUMPKIN = ITEMS.register("pumpkin",
            () -> new PumpkinItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RADISH = ITEMS.register("radish",
            () -> new RadishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RED_CABBAGE = ITEMS.register("red_cabbage",
            () -> new RedCabbageItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RHUBARB = ITEMS.register("rhubarb",
            () -> new RhubarbItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> STARFRUIT = ITEMS.register("starfruit",
            () -> new StarfruitItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> STRAWBERRY = ITEMS.register("strawberry",
            () -> new StrawberryItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SWEET_GEM_BERRY = ITEMS.register("sweet_gem_berry",
            () -> new SweetGemBerryItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUMMER_SPANGLE = ITEMS.register("summer_spangle",
            () -> new SummerSpangleItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUMMER_SQUASH = ITEMS.register("summer_squash",
            () -> new SummerSquashItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUNFLOWER = ITEMS.register("sunflower",
            () -> new SunflowerItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TOMATO = ITEMS.register("tomato",
            () -> new TomatoItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TULIP = ITEMS.register("tulip",
            () -> new TulipItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> WHEAT = ITEMS.register("wheat",
            () -> new WheatItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> YAM = ITEMS.register("yam",
            () -> new YamItem(new Item.Properties().stacksTo(999)));
    
    // ==================== 楸肩被 ====================
    
    // 娌虫祦楸肩被
    public static final DeferredItem<Item> CHUB = ITEMS.register("chub",
            () -> new ChubItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BREAM = ITEMS.register("bream",
            () -> new BreamItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SMALLMOUTH_BASS = ITEMS.register("smallmouth_bass",
            () -> new SmallmouthBassItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CATFISH = ITEMS.register("catfish",
            () -> new CatfishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SHAD = ITEMS.register("shad",
            () -> new ShadItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TIGER_TROUT = ITEMS.register("tiger_trout",
            () -> new TigerTroutItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SALMON = ITEMS.register("salmon",
            () -> new SalmonItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> WALLEYE = ITEMS.register("walleye",
            () -> new WalleyeItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PIKE = ITEMS.register("pike",
            () -> new PikeItem(new Item.Properties().stacksTo(999)));
    
    // 婀栨硦楸肩被
    public static final DeferredItem<Item> LARGEMOUTH_BASS = ITEMS.register("largemouth_bass",
            () -> new LargemouthBassItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CARP = ITEMS.register("carp",
            () -> new CarpItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BULLHEAD = ITEMS.register("bullhead",
            () -> new BullheadItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> STURGEON = ITEMS.register("sturgeon",
            () -> new SturgeonItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RAINBOW_TROUT = ITEMS.register("rainbow_trout",
            () -> new RainbowTroutItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PERCH = ITEMS.register("perch",
            () -> new PerchItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUNFISH = ITEMS.register("sunfish",
            () -> new SunfishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> LINGCOD = ITEMS.register("lingcod",
            () -> new LingcodItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> MIDNIGHT_CARP = ITEMS.register("midnight_carp",
            () -> new MidnightCarpItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> WOODSKIP = ITEMS.register("woodskip",
            () -> new WoodskipItem(new Item.Properties().stacksTo(999)));
    
    // 娴锋磱楸肩被
    public static final DeferredItem<Item> SARDINE = ITEMS.register("sardine",
            () -> new SardineItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ANCHOVY = ITEMS.register("anchovy",
            () -> new AnchovyItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> HERRING = ITEMS.register("herring",
            () -> new HerringItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RED_SNAPPER = ITEMS.register("red_snapper",
            () -> new RedSnapperItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> RED_MULLET = ITEMS.register("red_mullet",
            () -> new RedMulletItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SEA_CUCUMBER = ITEMS.register("sea_cucumber",
            () -> new SeaCucumberItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SUPER_CUCUMBER = ITEMS.register("super_cucumber",
            () -> new SuperCucumberItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> FLOUNDER = ITEMS.register("flounder",
            () -> new FlounderItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> HALIBUT = ITEMS.register("halibut",
            () -> new HalibutItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> EEL = ITEMS.register("eel",
            () -> new EelItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> OCTOPUS = ITEMS.register("octopus",
            () -> new OctopusItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SQUID = ITEMS.register("squid",
            () -> new SquidItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TUNA = ITEMS.register("tuna",
            () -> new TunaItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> TILAPIA = ITEMS.register("tilapia",
            () -> new TilapiaItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PUFFERFISH = ITEMS.register("pufferfish",
            () -> new PufferfishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ALBACORE = ITEMS.register("albacore",
            () -> new AlbacoreItem(new Item.Properties().stacksTo(999)));
    
    // 鐗规畩浣嶇疆楸肩被
    public static final DeferredItem<Item> SANDFISH = ITEMS.register("sandfish",
            () -> new SandfishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SCORPION_CARP = ITEMS.register("scorpion_carp",
            () -> new ScorpionCarpItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> DORADO = ITEMS.register("dorado",
            () -> new DoradoItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GHOSTFISH = ITEMS.register("ghostfish",
            () -> new GhostfishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> STONEFISH = ITEMS.register("stonefish",
            () -> new StonefishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ICE_PIP = ITEMS.register("ice_pip",
            () -> new IcePipItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> LAVA_EEL = ITEMS.register("lava_eel",
            () -> new LavaEelItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> VOID_SALMON = ITEMS.register("void_salmon",
            () -> new VoidSalmonItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SLIMEJACK = ITEMS.register("slimejack",
            () -> new SlimejackItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> MIDNIGHT_SQUID = ITEMS.register("midnight_squid",
            () -> new MidnightSquidItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SPOOK_FISH = ITEMS.register("spook_fish",
            () -> new SpookFishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BLOBFISH = ITEMS.register("blobfish",
            () -> new BlobfishItem(new Item.Properties().stacksTo(999)));

    // 姜岛/河流补充鱼 (Ginger Island & Forest River)
    public static final DeferredItem<Item> GOBY = ITEMS.register("goby",
            () -> new com.stardew.craft.item.fish.river.GobyItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> LIONFISH = ITEMS.register("lionfish",
            () -> new com.stardew.craft.item.fish.special.LionfishItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> BLUE_DISCUS = ITEMS.register("blue_discus",
            () -> new com.stardew.craft.item.fish.special.BlueDiscusItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> STINGRAY = ITEMS.register("stingray",
            () -> new com.stardew.craft.item.fish.special.StingrayItem(new Item.Properties().stacksTo(999)));
    
    // 浼犺楸肩被
    public static final DeferredItem<Item> LEGEND = ITEMS.register("legend",
            () -> new LegendItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> GLACIERFISH = ITEMS.register("glacierfish",
            () -> new GlacierfishItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> CRIMSONFISH = ITEMS.register("crimsonfish",
            () -> new CrimsonfishItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> ANGLER = ITEMS.register("angler",
            () -> new AnglerItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> MUTANT_CARP = ITEMS.register("mutant_carp",
            () -> new MutantCarpItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> LEGEND_II = ITEMS.register("legend_ii",
            () -> new LegendIIItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> GLACIERFISH_JR = ITEMS.register("glacierfish_jr",
            () -> new GlacierfishJrItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> SON_OF_CRIMSONFISH = ITEMS.register("son_of_crimsonfish",
            () -> new SonOfCrimsonfishItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> MS_ANGLER = ITEMS.register("ms_angler",
            () -> new MsAnglerItem(new Item.Properties().stacksTo(1)));
    
    public static final DeferredItem<Item> RADIOACTIVE_CARP = ITEMS.register("radioactive_carp",
            () -> new RadioactiveCarpItem(new Item.Properties().stacksTo(1)));
    
    // 锜圭鐗╁搧
    public static final DeferredItem<Item> LOBSTER = ITEMS.register("lobster",
            () -> new LobsterItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CRAB = ITEMS.register("crab",
            () -> new CrabItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SHRIMP = ITEMS.register("shrimp",
            () -> new ShrimpItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CLAM = ITEMS.register("clam",
            () -> new ClamItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> MUSSEL = ITEMS.register("mussel",
            () -> new MusselItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> OYSTER = ITEMS.register("oyster",
            () -> new OysterItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> COCKLE = ITEMS.register("cockle",
            () -> new CockleItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> CRAYFISH = ITEMS.register("crayfish",
            () -> new CrayfishItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SNAIL = ITEMS.register("snail",
            () -> new SnailItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> PERIWINKLE = ITEMS.register("periwinkle",
            () -> new PeriwinkleItem(new Item.Properties().stacksTo(999)));

    // 鐔忛奔
    public static final DeferredItem<Item> SMOKED_CHUB = ITEMS.register("smoked_chub",
            () -> new SmokedFishItem(ModItems.CHUB::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_BREAM = ITEMS.register("smoked_bream",
            () -> new SmokedFishItem(ModItems.BREAM::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SMALLMOUTH_BASS = ITEMS.register("smoked_smallmouth_bass",
            () -> new SmokedFishItem(ModItems.SMALLMOUTH_BASS::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_CATFISH = ITEMS.register("smoked_catfish",
            () -> new SmokedFishItem(ModItems.CATFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SHAD = ITEMS.register("smoked_shad",
            () -> new SmokedFishItem(ModItems.SHAD::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_TIGER_TROUT = ITEMS.register("smoked_tiger_trout",
            () -> new SmokedFishItem(ModItems.TIGER_TROUT::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SALMON = ITEMS.register("smoked_salmon",
            () -> new SmokedFishItem(ModItems.SALMON::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_WALLEYE = ITEMS.register("smoked_walleye",
            () -> new SmokedFishItem(ModItems.WALLEYE::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_PIKE = ITEMS.register("smoked_pike",
            () -> new SmokedFishItem(ModItems.PIKE::get, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SMOKED_LARGEMOUTH_BASS = ITEMS.register("smoked_largemouth_bass",
            () -> new SmokedFishItem(ModItems.LARGEMOUTH_BASS::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_CARP = ITEMS.register("smoked_carp",
            () -> new SmokedFishItem(ModItems.CARP::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_BULLHEAD = ITEMS.register("smoked_bullhead",
            () -> new SmokedFishItem(ModItems.BULLHEAD::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_STURGEON = ITEMS.register("smoked_sturgeon",
            () -> new SmokedFishItem(ModItems.STURGEON::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_RAINBOW_TROUT = ITEMS.register("smoked_rainbow_trout",
            () -> new SmokedFishItem(ModItems.RAINBOW_TROUT::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_PERCH = ITEMS.register("smoked_perch",
            () -> new SmokedFishItem(ModItems.PERCH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SUNFISH = ITEMS.register("smoked_sunfish",
            () -> new SmokedFishItem(ModItems.SUNFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_LINGCOD = ITEMS.register("smoked_lingcod",
            () -> new SmokedFishItem(ModItems.LINGCOD::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_MIDNIGHT_CARP = ITEMS.register("smoked_midnight_carp",
            () -> new SmokedFishItem(ModItems.MIDNIGHT_CARP::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_WOODSKIP = ITEMS.register("smoked_woodskip",
            () -> new SmokedFishItem(ModItems.WOODSKIP::get, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SMOKED_SARDINE = ITEMS.register("smoked_sardine",
            () -> new SmokedFishItem(ModItems.SARDINE::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_ANCHOVY = ITEMS.register("smoked_anchovy",
            () -> new SmokedFishItem(ModItems.ANCHOVY::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_HERRING = ITEMS.register("smoked_herring",
            () -> new SmokedFishItem(ModItems.HERRING::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_RED_SNAPPER = ITEMS.register("smoked_red_snapper",
            () -> new SmokedFishItem(ModItems.RED_SNAPPER::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_RED_MULLET = ITEMS.register("smoked_red_mullet",
            () -> new SmokedFishItem(ModItems.RED_MULLET::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SEA_CUCUMBER = ITEMS.register("smoked_sea_cucumber",
            () -> new SmokedFishItem(ModItems.SEA_CUCUMBER::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SUPER_CUCUMBER = ITEMS.register("smoked_super_cucumber",
            () -> new SmokedFishItem(ModItems.SUPER_CUCUMBER::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_FLOUNDER = ITEMS.register("smoked_flounder",
            () -> new SmokedFishItem(ModItems.FLOUNDER::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_HALIBUT = ITEMS.register("smoked_halibut",
            () -> new SmokedFishItem(ModItems.HALIBUT::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_EEL = ITEMS.register("smoked_eel",
            () -> new SmokedFishItem(ModItems.EEL::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_OCTOPUS = ITEMS.register("smoked_octopus",
            () -> new SmokedFishItem(ModItems.OCTOPUS::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SQUID = ITEMS.register("smoked_squid",
            () -> new SmokedFishItem(ModItems.SQUID::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_TUNA = ITEMS.register("smoked_tuna",
            () -> new SmokedFishItem(ModItems.TUNA::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_TILAPIA = ITEMS.register("smoked_tilapia",
            () -> new SmokedFishItem(ModItems.TILAPIA::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_PUFFERFISH = ITEMS.register("smoked_pufferfish",
            () -> new SmokedFishItem(ModItems.PUFFERFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_ALBACORE = ITEMS.register("smoked_albacore",
            () -> new SmokedFishItem(ModItems.ALBACORE::get, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SMOKED_SANDFISH = ITEMS.register("smoked_sandfish",
            () -> new SmokedFishItem(ModItems.SANDFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SCORPION_CARP = ITEMS.register("smoked_scorpion_carp",
            () -> new SmokedFishItem(ModItems.SCORPION_CARP::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_DORADO = ITEMS.register("smoked_dorado",
            () -> new SmokedFishItem(ModItems.DORADO::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_GHOSTFISH = ITEMS.register("smoked_ghostfish",
            () -> new SmokedFishItem(ModItems.GHOSTFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_STONEFISH = ITEMS.register("smoked_stonefish",
            () -> new SmokedFishItem(ModItems.STONEFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_ICE_PIP = ITEMS.register("smoked_ice_pip",
            () -> new SmokedFishItem(ModItems.ICE_PIP::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_LAVA_EEL = ITEMS.register("smoked_lava_eel",
            () -> new SmokedFishItem(ModItems.LAVA_EEL::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_VOID_SALMON = ITEMS.register("smoked_void_salmon",
            () -> new SmokedFishItem(ModItems.VOID_SALMON::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SLIMEJACK = ITEMS.register("smoked_slimejack",
            () -> new SmokedFishItem(ModItems.SLIMEJACK::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_MIDNIGHT_SQUID = ITEMS.register("smoked_midnight_squid",
            () -> new SmokedFishItem(ModItems.MIDNIGHT_SQUID::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SPOOK_FISH = ITEMS.register("smoked_spook_fish",
            () -> new SmokedFishItem(ModItems.SPOOK_FISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_BLOBFISH = ITEMS.register("smoked_blobfish",
            () -> new SmokedFishItem(ModItems.BLOBFISH::get, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SMOKED_LEGEND = ITEMS.register("smoked_legend",
            () -> new SmokedFishItem(ModItems.LEGEND::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_GLACIERFISH = ITEMS.register("smoked_glacierfish",
            () -> new SmokedFishItem(ModItems.GLACIERFISH::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_CRIMSONFISH = ITEMS.register("smoked_crimsonfish",
            () -> new SmokedFishItem(ModItems.CRIMSONFISH::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_ANGLER = ITEMS.register("smoked_angler",
            () -> new SmokedFishItem(ModItems.ANGLER::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_MUTANT_CARP = ITEMS.register("smoked_mutant_carp",
            () -> new SmokedFishItem(ModItems.MUTANT_CARP::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_LEGEND_II = ITEMS.register("smoked_legend_ii",
            () -> new SmokedFishItem(ModItems.LEGEND_II::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_GLACIERFISH_JR = ITEMS.register("smoked_glacierfish_jr",
            () -> new SmokedFishItem(ModItems.GLACIERFISH_JR::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_SON_OF_CRIMSONFISH = ITEMS.register("smoked_son_of_crimsonfish",
            () -> new SmokedFishItem(ModItems.SON_OF_CRIMSONFISH::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_MS_ANGLER = ITEMS.register("smoked_ms_angler",
            () -> new SmokedFishItem(ModItems.MS_ANGLER::get, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SMOKED_RADIOACTIVE_CARP = ITEMS.register("smoked_radioactive_carp",
            () -> new SmokedFishItem(ModItems.RADIOACTIVE_CARP::get, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> SMOKED_LOBSTER = ITEMS.register("smoked_lobster",
            () -> new SmokedFishItem(ModItems.LOBSTER::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_CRAB = ITEMS.register("smoked_crab",
            () -> new SmokedFishItem(ModItems.CRAB::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SHRIMP = ITEMS.register("smoked_shrimp",
            () -> new SmokedFishItem(ModItems.SHRIMP::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_CLAM = ITEMS.register("smoked_clam",
            () -> new SmokedFishItem(ModItems.CLAM::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_MUSSEL = ITEMS.register("smoked_mussel",
            () -> new SmokedFishItem(ModItems.MUSSEL::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_OYSTER = ITEMS.register("smoked_oyster",
            () -> new SmokedFishItem(ModItems.OYSTER::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_COCKLE = ITEMS.register("smoked_cockle",
            () -> new SmokedFishItem(ModItems.COCKLE::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_CRAYFISH = ITEMS.register("smoked_crayfish",
            () -> new SmokedFishItem(ModItems.CRAYFISH::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_SNAIL = ITEMS.register("smoked_snail",
            () -> new SmokedFishItem(ModItems.SNAIL::get, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMOKED_PERIWINKLE = ITEMS.register("smoked_periwinkle",
            () -> new SmokedFishItem(ModItems.PERIWINKLE::get, new Item.Properties().stacksTo(999)));
    
    // 鏉傞」
    public static final DeferredItem<Item> SEAWEED = ITEMS.register("seaweed",
            () -> new SeaweedItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> GREEN_ALGAE = ITEMS.register("green_algae",
            () -> new GreenAlgaeItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> WHITE_ALGAE = ITEMS.register("white_algae",
            () -> new WhiteAlgaeItem(new Item.Properties().stacksTo(999)));

    // 鏉傞」 - 铇戣弴
    public static final DeferredItem<Item> COMMON_MUSHROOM = ITEMS.register("common_mushroom",
            () -> new StardewQualityItem("stardewcraft.type.misc", 40, 15, true, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> RED_MUSHROOM = ITEMS.register("red_mushroom",
            () -> new StardewQualityItem("stardewcraft.type.misc", 75, -20, true, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> PURPLE_MUSHROOM = ITEMS.register("purple_mushroom",
            () -> new StardewQualityItem("stardewcraft.type.misc", 250, 50, true, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> MOREL = ITEMS.register("morel",
            () -> new StardewQualityItem("stardewcraft.type.misc", 150, 8, true, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> CHANTERELLE = ITEMS.register("chanterelle",
            () -> new StardewQualityItem("stardewcraft.type.misc", 160, 30, true, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> MAGMA_CAP = ITEMS.register("magma_cap",
            () -> new StardewQualityItem("stardewcraft.type.misc", 400, 70, true, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SEA_JELLY = ITEMS.register("sea_jelly",
            () -> new SeaJellyItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> RIVER_JELLY = ITEMS.register("river_jelly",
            () -> new RiverJellyItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> CAVE_JELLY = ITEMS.register("cave_jelly",
            () -> new CaveJellyItem(new Item.Properties().stacksTo(999)));
    
    // 鍨冨溇鐗╁搧锛堥挀楸煎瀮鍦撅級
    public static final DeferredItem<Item> TRASH = ITEMS.register("trash",
            () -> new TrashItem(0, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> DRIFTWOOD = ITEMS.register("driftwood",
            () -> new TrashItem(0, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> SOGGY_NEWSPAPER = ITEMS.register("soggy_newspaper",
            () -> new TrashItem(0, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BROKEN_CD = ITEMS.register("broken_cd",
            () -> new TrashItem(0, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> BROKEN_GLASSES = ITEMS.register("broken_glasses",
            () -> new TrashItem(0, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> JOJA_COLA = ITEMS.register("joja_cola",
            () -> new JojaColaItem(new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ROTTEN_PLANT = ITEMS.register("rotten_plant",
            () -> new TrashItem(0, new Item.Properties().stacksTo(999)));
    
    // ========== 姝﹀櫒 ==========
    // 鍓戠被
    public static final DeferredItem<Item> RUSTY_SWORD = ITEMS.register("rusty_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("rusty_sword", new Item.Properties().stacksTo(1)));


    public static final DeferredItem<Item> STEEL_SMALLSWORD = ITEMS.register("steel_smallsword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("steel_smallsword", new Item.Properties().stacksTo(1)));

    // 鍖曢
    public static final DeferredItem<Item> CARVING_KNIFE = ITEMS.register("carving_knife",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("carving_knife", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> IRON_DIRK = ITEMS.register("iron_dirk",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("iron_dirk", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> WIND_SPIRE = ITEMS.register("wind_spire",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("wind_spire", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> ELF_BLADE = ITEMS.register("elf_blade",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("elf_blade", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> BURGLARS_SHANK = ITEMS.register("burglars_shank",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("burglars_shank", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> CRYSTAL_DAGGER = ITEMS.register("crystal_dagger",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("crystal_dagger", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> SHADOW_DAGGER = ITEMS.register("shadow_dagger",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("shadow_dagger", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> WICKED_KRIS = ITEMS.register("wicked_kris",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("wicked_kris", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> GALAXY_DAGGER = ITEMS.register("galaxy_dagger",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("galaxy_dagger", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> DWARF_DAGGER = ITEMS.register("dwarf_dagger",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("dwarf_dagger", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> IRIDIUM_NEEDLE = ITEMS.register("iridium_needle",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("iridium_needle", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> INFINITY_DAGGER = ITEMS.register("infinity_dagger",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("infinity_dagger", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> DRAGONTOOTH_SHIV = ITEMS.register("dragontooth_shiv",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("dragontooth_shiv", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> BROKEN_TRIDENT = ITEMS.register("broken_trident",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("broken_trident", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ELLIOTTS_PENCIL = ITEMS.register("elliotts_pencil",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("elliotts_pencil", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ABBYS_PLANCHETTE = ITEMS.register("abbys_planchette",
            () -> new com.stardew.craft.item.weapon.StardewDaggerItem("abbys_planchette", new Item.Properties().stacksTo(1)));

    // 妫嶆
    public static final DeferredItem<Item> DRAGONTOOTH_CLUB = ITEMS.register("dragontooth_club",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("dragontooth_club", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> RAPIER = ITEMS.register("rapier",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("rapier", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> THE_SLAMMER = ITEMS.register("the_slammer",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("the_slammer", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> DWARF_HAMMER = ITEMS.register("dwarf_hammer",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("dwarf_hammer", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> LEAD_ROD = ITEMS.register("lead_rod",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("lead_rod", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> KUDGEL = ITEMS.register("kudgel",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("kudgel", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> WOOD_CLUB = ITEMS.register("wood_club",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("wood_club", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> WOOD_MALLET = ITEMS.register("wood_mallet",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("wood_mallet", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> FEMUR = ITEMS.register("femur",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("femur", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ALEXS_BAT = ITEMS.register("alexs_bat",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("alexs_bat", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SAMS_OLD_GUITAR = ITEMS.register("sams_old_guitar",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("sams_old_guitar", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> MARUS_WRENCH = ITEMS.register("marus_wrench",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("marus_wrench", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> HARVEYS_MALLET = ITEMS.register("harveys_mallet",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("harveys_mallet", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> PENNYS_FRYER = ITEMS.register("pennys_fryer",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("pennys_fryer", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SEBS_LOST_MACE = ITEMS.register("sebs_lost_mace",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("sebs_lost_mace", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> GALAXY_HAMMER = ITEMS.register("galaxy_hammer",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("galaxy_hammer", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> INFINITY_GAVEL = ITEMS.register("infinity_gavel",
            () -> new com.stardew.craft.item.weapon.StardewClubItem("infinity_gavel", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> WOODEN_BLADE = ITEMS.register("wooden_blade",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("wooden_blade", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> PIRATE_SWORD = ITEMS.register("pirate_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("pirate_sword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> SILVER_SABER = ITEMS.register("silver_saber",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("silver_saber", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> CUTLASS = ITEMS.register("cutlass",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("cutlass", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> FOREST_SWORD = ITEMS.register("forest_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("forest_sword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> IRON_EDGE = ITEMS.register("iron_edge",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("iron_edge", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> LEAHS_WHITTLER = ITEMS.register("leahs_whittler",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("leahs_whittler", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> HALEYS_IRON = ITEMS.register("haleys_iron",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("haleys_iron", new Item.Properties().stacksTo(1)));

    // Lv.4
    public static final DeferredItem<Item> MEOWMERE = ITEMS.register("meowmere",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("meowmere", new Item.Properties().stacksTo(1)));

    // Lv.5
    public static final DeferredItem<Item> BONE_SWORD = ITEMS.register("bone_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("bone_sword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> CLAYMORE = ITEMS.register("claymore",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("claymore", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> NEPTUNES_GLAIVE = ITEMS.register("neptunes_glaive",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("neptunes_glaive", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> TEMPLARS_BLADE = ITEMS.register("templars_blade",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("templars_blade", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> INSECT_HEAD = ITEMS.register("insect_head",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("insect_head", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> OBSIDIAN_EDGE = ITEMS.register("obsidian_edge",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("obsidian_edge", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> OSSIFIED_BLADE = ITEMS.register("ossified_blade",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("ossified_blade", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> HOLY_BLADE = ITEMS.register("holy_blade",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("holy_blade", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> TEMPERED_BROADSWORD = ITEMS.register("tempered_broadsword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("tempered_broadsword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> YETI_TOOTH = ITEMS.register("yeti_tooth",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("yeti_tooth", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> STEEL_FALCHION = ITEMS.register("steel_falchion",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("steel_falchion", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> DARK_SWORD = ITEMS.register("dark_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("dark_sword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> LAVA_KATANA = ITEMS.register("lava_katana",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("lava_katana", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> DRAGONTOOTH_CUTLASS = ITEMS.register("dragontooth_cutlass",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("dragontooth_cutlass", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> DWARF_SWORD = ITEMS.register("dwarf_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("dwarf_sword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> GALAXY_SWORD = ITEMS.register("galaxy_sword",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("galaxy_sword", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> INFINITY_BLADE = ITEMS.register("infinity_blade",
            () -> new com.stardew.craft.item.weapon.StardewWeaponItem("infinity_blade", new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> WALL_PHOTO_FRAME = ITEMS.register("wall_photo_frame",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_PHOTO_FRAME.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALL_BONE_DECOR = ITEMS.register("wall_bone_decor",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_BONE_DECOR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DESK_STATIONERY = ITEMS.register("desk_stationery",
            () -> new StardewBlockItem(ModBlocks.DESK_STATIONERY.get(), "stardewcraft.type.furniture", -1,
                    new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_ENTRY = ITEMS.register("joja_entry",
            () -> new StardewBlockItem(ModBlocks.JOJA_ENTRY.get(),"stardewcraft.type.furniture",-1,"block.stardewcraft.joja_entry.desc",new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> JOJA_WALL_SIGN = ITEMS.register("joja_wall_sign",
            () -> new com.stardew.craft.item.block.JojaWallSignItem(new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> JOJA_JOIN_SIGN = ITEMS.register("joja_join_sign",
            () -> new StardewBlockItem(ModBlocks.JOJA_JOIN_SIGN.get(),"stardewcraft.type.furniture",-1,"block.stardewcraft.joja_join_sign.desc",new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> JOJA_COUNTER = ITEMS.register("joja_counter",
            () -> new StardewBlockItem(ModBlocks.JOJA_COUNTER.get(), "stardewcraft.type.furniture", -1,
                    "block.stardewcraft.joja_counter.desc", new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> KITCHEN_COUNTER = ITEMS.register("kitchen_counter",
            () -> new StyledFurnitureBlockItem(com.stardew.craft.block.ModBlocks.KITCHEN_COUNTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999), "doors", "drawers"));
    public static final DeferredItem<Item> TABLEWARE_PINK = ITEMS.register("tableware_pink",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TABLEWARE_PINK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> TABLEWARE_BLUE = ITEMS.register("tableware_blue",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TABLEWARE_BLUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALL_KITCHEN_CABINET = ITEMS.register("wall_kitchen_cabinet",
            () -> new StyledFurnitureBlockItem(com.stardew.craft.block.ModBlocks.WALL_KITCHEN_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999), "tins", "bowls"));

    // ──── Batch 3: 10 new furniture items ────
    public static final DeferredItem<Item> JOJA_VENDING_MACHINE = ITEMS.register("joja_vending_machine",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.JOJA_VENDING_MACHINE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WHITE_TEACUP = ITEMS.register("white_teacup",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WHITE_TEACUP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> POOL_TABLE = ITEMS.register("pool_table",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.POOL_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CLUB_COMPUTER = ITEMS.register("club_computer",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.CLUB_COMPUTER.get(), "stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> CALICO_JACK_TABLE = ITEMS.register("calico_jack_table",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.CALICO_JACK_TABLE.get(), "stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> SLOT_MACHINE = ITEMS.register("slot_machine",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.SLOT_MACHINE.get(), "stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> GLOBE = ITEMS.register("globe",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.GLOBE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> TELESCOPE = ITEMS.register("telescope",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TELESCOPE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BEAR_FIGURINE = ITEMS.register("bear_figurine",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BEAR_FIGURINE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_JUNIMO_PLUSH = ITEMS.register("small_junimo_plush",
            () -> new StardewBlockItem(ModBlocks.SMALL_JUNIMO_PLUSH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> FUTAN_RABBIT = ITEMS.register("futan_rabbit",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.FUTAN_RABBIT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STRAWBERRY_DECAL = ITEMS.register("strawberry_decal",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.STRAWBERRY_DECAL.get(),
                    "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MOONLIGHT_JELLIES_BANNER = registerWallPainting(
            "moonlight_jellies_banner", ModBlocks.MOONLIGHT_JELLIES_BANNER);
    public static final DeferredItem<Item> CLOUD_DECAL_1687 = registerWallPainting(
            "cloud_decal_1687", ModBlocks.CLOUD_DECAL_1687);
    public static final DeferredItem<Item> CLOUD_DECAL_1692 = registerWallPainting(
            "cloud_decal_1692", ModBlocks.CLOUD_DECAL_1692);
    public static final DeferredItem<Item> STARPORT_DECAL = registerWallPainting(
            "starport_decal", ModBlocks.STARPORT_DECAL);
    public static final DeferredItem<Item> NIGHT_SKY_DECAL_1 = registerWallPainting(
            "night_sky_decal_1", com.stardew.craft.block.ModBlocks.NIGHT_SKY_DECAL_1);
    public static final DeferredItem<Item> NIGHT_SKY_DECAL_2 = registerWallPainting(
            "night_sky_decal_2", com.stardew.craft.block.ModBlocks.NIGHT_SKY_DECAL_2);
    public static final DeferredItem<Item> NIGHT_SKY_DECAL_3 = registerWallPainting(
            "night_sky_decal_3", com.stardew.craft.block.ModBlocks.NIGHT_SKY_DECAL_3);
    public static final DeferredItem<Item> PIRATE_FLAG = ITEMS.register("pirate_flag",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.PIRATE_FLAG.get(),
                    "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));

    private static DeferredItem<Item> registerWallPainting(String id,
            java.util.function.Supplier<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(id, () -> new StardewBlockItem(block.get(),
                "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    }
    public static final DeferredItem<Item> ELECTRIC_PIANO = ITEMS.register("electric_piano",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.ELECTRIC_PIANO.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_CAULDRON = ITEMS.register("wizard_cauldron",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WIZARD_CAULDRON.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> GUITAR = ITEMS.register("guitar",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.GUITAR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MICROWAVE = ITEMS.register("microwave",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.MICROWAVE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> GRANDFATHER_CLOCK = ITEMS.register("grandfather_clock",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.GRANDFATHER_CLOCK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DRUM_SET = ITEMS.register("drum_set",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.DRUM_SET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINE_CABINET_1 = ITEMS.register("wine_cabinet_1",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WINE_CABINET_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINE_CABINET_2 = ITEMS.register("wine_cabinet_2",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WINE_CABINET_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINE_CABINET_3 = ITEMS.register("wine_cabinet_3",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WINE_CABINET_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> ALEX_POSTER_3 = ITEMS.register("alex_poster_3",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.ALEX_POSTER_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAH_POSTER_1 = ITEMS.register("leah_poster_1",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LEAH_POSTER_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAH_POSTER_2 = ITEMS.register("leah_poster_2",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LEAH_POSTER_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAH_POSTER_3 = ITEMS.register("leah_poster_3",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LEAH_POSTER_3.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    
    public static final DeferredItem<Item> DRIED_SUNFLOWERS = ITEMS.register("dried_sunflowers",
            () -> new StardewBlockItem(ModBlocks.DRIED_SUNFLOWERS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_TABLE = ITEMS.register("joja_table",
            () -> new StardewBlockItem(ModBlocks.JOJA_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_DRESSER = ITEMS.register("joja_dresser",
            () -> new StardewBlockItem(ModBlocks.JOJA_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LARGE_WIZARD_BOOKCASE = ITEMS.register("large_wizard_bookcase",
            () -> new StardewBlockItem(ModBlocks.LARGE_WIZARD_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_BOOKCASE = ITEMS.register("wizard_bookcase",
            () -> new StardewBlockItem(ModBlocks.WIZARD_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SHORT_WIZARD_BOOKCASE = ITEMS.register("short_wizard_bookcase",
            () -> new StardewBlockItem(ModBlocks.SHORT_WIZARD_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_WIZARD_BOOKCASE = ITEMS.register("small_wizard_bookcase",
            () -> new StardewBlockItem(ModBlocks.SMALL_WIZARD_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_DRESSER = ITEMS.register("wizard_dresser",
            () -> new StardewBlockItem(ModBlocks.WIZARD_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_BOOKCASE = ITEMS.register("junimo_bookcase",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_DRESSER = ITEMS.register("junimo_dresser",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_DRESSER = ITEMS.register("retro_dresser",
            () -> new StardewBlockItem(ModBlocks.RETRO_DRESSER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_BOOKCASE = ITEMS.register("retro_bookcase",
            () -> new StardewBlockItem(ModBlocks.RETRO_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_BOOKCASE = ITEMS.register("joja_bookcase",
            () -> new StardewBlockItem(ModBlocks.JOJA_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_COFFEE_TABLE = ITEMS.register("joja_coffee_table",
            () -> new StardewBlockItem(ModBlocks.JOJA_COFFEE_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_END_TABLE = ITEMS.register("joja_end_table",
            () -> new StardewBlockItem(ModBlocks.JOJA_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_TABLE = ITEMS.register("wizard_table",
            () -> new StardewBlockItem(ModBlocks.WIZARD_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_END_TABLE = ITEMS.register("wizard_end_table",
            () -> new StardewBlockItem(ModBlocks.WIZARD_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_TABLE = ITEMS.register("junimo_table",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_END_TABLE = ITEMS.register("junimo_end_table",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_TABLE = ITEMS.register("retro_table",
            () -> new StardewBlockItem(ModBlocks.RETRO_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_END_TABLE = ITEMS.register("retro_end_table",
            () -> new StardewBlockItem(ModBlocks.RETRO_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DESERT_END_TABLE = ITEMS.register("desert_end_table",
            () -> new StardewBlockItem(ModBlocks.DESERT_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DESERT_TABLE = ITEMS.register("desert_table",
            () -> new StardewBlockItem(ModBlocks.DESERT_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DESERT_CHAIR = ITEMS.register("desert_chair",
            () -> new StardewBlockItem(ModBlocks.DESERT_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CAT_STATUE = ITEMS.register("cat_statue",
            () -> new StardewBlockItem(ModBlocks.CAT_STATUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_BARREL = ITEMS.register("decorative_barrel",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_BARREL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINTER_BANNER = ITEMS.register("winter_banner",
            () -> new StardewBlockItem(ModBlocks.WINTER_BANNER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LARGE_LIGHT_STRING = ITEMS.register("large_light_string",
            () -> new StardewBlockItem(ModBlocks.LARGE_LIGHT_STRING.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_PINE = ITEMS.register("small_pine",
            () -> new StardewBlockItem(ModBlocks.SMALL_PINE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PORTHOLE = ITEMS.register("porthole",
            () -> new StardewBlockItem(ModBlocks.PORTHOLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOARDED_WINDOW = ITEMS.register("boarded_window",
            () -> new StardewBlockItem(ModBlocks.BOARDED_WINDOW.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> SMALL_WINDOW = ITEMS.register("small_window",
            () -> new StardewBlockItem(ModBlocks.SMALL_WINDOW.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> TRIANGLE_WINDOW = ITEMS.register("triangle_window",
            () -> new StardewBlockItem(ModBlocks.TRIANGLE_WINDOW.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CARVED_WINDOW = ITEMS.register("carved_window",
            () -> new StardewBlockItem(ModBlocks.CARVED_WINDOW.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> METAL_WINDOW = ITEMS.register("metal_window",
            () -> new StardewBlockItem(ModBlocks.METAL_WINDOW.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ORNATE_WINDOW = ITEMS.register("ornate_window",
            () -> new StardewBlockItem(ModBlocks.ORNATE_WINDOW.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINTER_HOLLY_PLANTER = ITEMS.register("winter_holly_planter",
            () -> new StardewBlockItem(ModBlocks.WINTER_HOLLY_PLANTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> FESTIVE_DINING_TABLE = ITEMS.register("festive_dining_table",
            () -> new StardewBlockItem(ModBlocks.FESTIVE_DINING_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_AXE = ITEMS.register("decorative_axe",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_AXE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MANICURED_PINE = ITEMS.register("manicured_pine",
            () -> new StardewBlockItem(ModBlocks.MANICURED_PINE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINTER_DINING_TABLE = ITEMS.register("winter_dining_table",
            () -> new StardewBlockItem(ModBlocks.WINTER_DINING_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> OAK_END_TABLE = ITEMS.register("oak_end_table",
            () -> new WoodEndTableItem(ModBlocks.OAK_END_TABLE.get(), 0));
    public static final DeferredItem<Item> BIRCH_END_TABLE = ITEMS.register("birch_end_table",
            () -> new WoodEndTableItem(ModBlocks.BIRCH_END_TABLE.get(), 2));
    public static final DeferredItem<Item> DIVINER_TABLE = ITEMS.register("diviner_table",
            () -> new StardewBlockItem(ModBlocks.DIVINER_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STONE_SLAB_TABLE = ITEMS.register("stone_slab_table",
            () -> new StardewBlockItem(ModBlocks.STONE_SLAB_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MAHOGANY_DINING_TABLE = ITEMS.register("mahogany_dining_table",
            () -> new StardewBlockItem(ModBlocks.MAHOGANY_DINING_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MODERN_DINING_TABLE = ITEMS.register("modern_dining_table",
            () -> new StardewBlockItem(ModBlocks.MODERN_DINING_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOUNTIFUL_DINING_TABLE = ITEMS.register("bountiful_dining_table",
            () -> new StardewBlockItem(ModBlocks.BOUNTIFUL_DINING_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SUN_TABLE = ITEMS.register("sun_table",
            () -> new StardewBlockItem(ModBlocks.SUN_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MOON_TABLE = ITEMS.register("moon_table",
            () -> new StardewBlockItem(ModBlocks.MOON_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MODERN_TABLE = ITEMS.register("modern_table",
            () -> new StardewBlockItem(ModBlocks.MODERN_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MODERN_TEA_TABLE = ITEMS.register("modern_tea_table",
            () -> new StardewBlockItem(ModBlocks.MODERN_TEA_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MODERN_END_TABLE = ITEMS.register("modern_end_table",
            () -> new StardewBlockItem(ModBlocks.MODERN_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PUB_TABLE = ITEMS.register("pub_table",
            () -> new StardewBlockItem(ModBlocks.PUB_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LUXURY_TABLE = ITEMS.register("luxury_table",
            () -> new StardewBlockItem(ModBlocks.LUXURY_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> NEOLITHIC_TABLE = ITEMS.register("neolithic_table",
            () -> new StardewBlockItem(ModBlocks.NEOLITHIC_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PUZZLE_TABLE = ITEMS.register("puzzle_table",
            () -> new StardewBlockItem(ModBlocks.PUZZLE_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINTER_TABLE = ITEMS.register("winter_table",
            () -> new StardewBlockItem(ModBlocks.WINTER_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CANDY_TABLE = ITEMS.register("candy_table",
            () -> new StardewBlockItem(ModBlocks.CANDY_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LUAU_TABLE = ITEMS.register("luau_table",
            () -> new StardewBlockItem(ModBlocks.LUAU_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DARK_TABLE = ITEMS.register("dark_table",
            () -> new StardewBlockItem(ModBlocks.DARK_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> COFFEE_TABLE = ITEMS.register("coffee_table",
            () -> new StardewBlockItem(ModBlocks.COFFEE_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> OAK_TEA_TABLE = ITEMS.register("oak_tea_table",
            () -> new StyledFurnitureBlockItem(ModBlocks.OAK_TEA_TABLE.get(), "stardewcraft.type.furniture", -1,
                    new Item.Properties().stacksTo(999), "oak", "walnut", "birch", "mahogany"));
    public static final DeferredItem<Item> WALNUT_TABLE = ITEMS.register("walnut_table",
            () -> new StardewBlockItem(ModBlocks.WALNUT_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALNUT_END_TABLE = ITEMS.register("walnut_end_table",
            () -> new WoodEndTableItem(ModBlocks.WALNUT_END_TABLE.get(), 1));
    public static final DeferredItem<Item> BLUE_GLAZE_CACTUS = ITEMS.register("blue_glaze_cactus",
            () -> new StardewBlockItem(ModBlocks.BLUE_GLAZE_CACTUS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> OCHRE_POTTED_TREE = ITEMS.register("ochre_potted_tree",
            () -> new StardewBlockItem(ModBlocks.OCHRE_POTTED_TREE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ARCHING_LEAF_PLANTER = ITEMS.register("arching_leaf_planter",
            () -> new StardewBlockItem(ModBlocks.ARCHING_LEAF_PLANTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> VARIEGATED_HOUSE_PLANT = ITEMS.register("variegated_house_plant",
            () -> new StardewBlockItem(ModBlocks.VARIEGATED_HOUSE_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RED_BOWL_HOUSE_PLANT = ITEMS.register("red_bowl_house_plant",
            () -> new StardewBlockItem(ModBlocks.RED_BOWL_HOUSE_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> TABLE_PLANT = ITEMS.register("table_plant",
            () -> new StardewBlockItem(ModBlocks.TABLE_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> GRANDMOTHER_END_TABLE = ITEMS.register("grandmother_end_table",
            () -> new StardewBlockItem(ModBlocks.GRANDMOTHER_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WINTER_END_TABLE = ITEMS.register("winter_end_table",
            () -> new StardewBlockItem(ModBlocks.WINTER_END_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ICY_BANNER = ITEMS.register("icy_banner",
            () -> new StardewBlockItem(ModBlocks.ICY_BANNER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> FROZEN_DREAMS = ITEMS.register("frozen_dreams",
            () -> new StardewBlockItem(ModBlocks.FROZEN_DREAMS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SUN_DUNES = ITEMS.register("sun_dunes",
            () -> new StardewBlockItem(ModBlocks.SUN_DUNES.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DESERT_FLAGS = ITEMS.register("desert_flags",
            () -> new StardewBlockItem(ModBlocks.DESERT_FLAGS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SAMS_SKATEBOARD = ITEMS.register("sams_skateboard",
            () -> new StardewBlockItem(ModBlocks.SAMS_SKATEBOARD.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_COLA_PAINTING = ITEMS.register("joja_cola_painting",
            () -> new StardewBlockItem(ModBlocks.JOJA_COLA_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MORRIS_PORTRAIT = ITEMS.register("morris_portrait",
            () -> new StardewBlockItem(ModBlocks.MORRIS_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_HQ_PAINTING = ITEMS.register("joja_hq_painting",
            () -> new StardewBlockItem(ModBlocks.JOJA_HQ_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_ELIXIR_SHELF = ITEMS.register("small_elixir_shelf",
            () -> new StardewBlockItem(ModBlocks.SMALL_ELIXIR_SHELF.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ELIXIR_SHELF = ITEMS.register("elixir_shelf",
            () -> new StardewBlockItem(ModBlocks.ELIXIR_SHELF.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SMALL_STACKED_ELIXIR_SHELF = ITEMS.register("small_stacked_elixir_shelf",
            () -> new StardewBlockItem(ModBlocks.SMALL_STACKED_ELIXIR_SHELF.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STACKED_ELIXIR_SHELF = ITEMS.register("stacked_elixir_shelf",
            () -> new StardewBlockItem(ModBlocks.STACKED_ELIXIR_SHELF.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RUNES_PAINTING = ITEMS.register("runes_painting",
            () -> new StardewBlockItem(ModBlocks.RUNES_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_TOWER_PAINTING = ITEMS.register("wizard_tower_painting",
            () -> new StardewBlockItem(ModBlocks.WIZARD_TOWER_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> VOID_SWIRLS = ITEMS.register("void_swirls",
            () -> new StardewBlockItem(ModBlocks.VOID_SWIRLS.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_WALL_BOOKSHELF = ITEMS.register("wizard_wall_bookshelf",
            () -> new StardewBlockItem(ModBlocks.WIZARD_WALL_BOOKSHELF.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_GLYPH = ITEMS.register("wizard_glyph",
            () -> new StardewBlockItem(ModBlocks.WIZARD_GLYPH.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_HUT_PAINTING = ITEMS.register("junimo_hut_painting",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_HUT_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_STARDROP_PAINTING = ITEMS.register("junimo_stardrop_painting",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_STARDROP_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_LITTLE_BUDDIES = ITEMS.register("junimo_little_buddies",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_LITTLE_BUDDIES.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JADE_HILLS_EXTENDED = ITEMS.register("jade_hills_extended",
            () -> new StardewBlockItem(ModBlocks.JADE_HILLS_EXTENDED.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_COMMUNITY_CENTER = ITEMS.register("junimo_community_center",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_COMMUNITY_CENTER.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_WALL_PLAQUE = ITEMS.register("junimo_wall_plaque",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_WALL_PLAQUE.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ABIGAIL_PORTRAIT = ITEMS.register("abigail_portrait",
            () -> new StardewBlockItem(ModBlocks.ABIGAIL_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> EMILY_PORTRAIT = ITEMS.register("emily_portrait",
            () -> new StardewBlockItem(ModBlocks.EMILY_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HALEY_PORTRAIT = ITEMS.register("haley_portrait",
            () -> new StardewBlockItem(ModBlocks.HALEY_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAH_PORTRAIT = ITEMS.register("leah_portrait",
            () -> new StardewBlockItem(ModBlocks.LEAH_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MARU_PORTRAIT = ITEMS.register("maru_portrait",
            () -> new StardewBlockItem(ModBlocks.MARU_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PENNY_PORTRAIT = ITEMS.register("penny_portrait",
            () -> new StardewBlockItem(ModBlocks.PENNY_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ALEX_PORTRAIT = ITEMS.register("alex_portrait",
            () -> new StardewBlockItem(ModBlocks.ALEX_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ELLIOTT_PORTRAIT = ITEMS.register("elliott_portrait",
            () -> new StardewBlockItem(ModBlocks.ELLIOTT_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HARVEY_PORTRAIT = ITEMS.register("harvey_portrait",
            () -> new StardewBlockItem(ModBlocks.HARVEY_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SAM_PORTRAIT = ITEMS.register("sam_portrait",
            () -> new StardewBlockItem(ModBlocks.SAM_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SEBASTIAN_PORTRAIT = ITEMS.register("sebastian_portrait",
            () -> new StardewBlockItem(ModBlocks.SEBASTIAN_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SHANE_PORTRAIT = ITEMS.register("shane_portrait",
            () -> new StardewBlockItem(ModBlocks.SHANE_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> KROBUS_PORTRAIT = ITEMS.register("krobus_portrait",
            () -> new StardewBlockItem(ModBlocks.KROBUS_PORTRAIT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_WALL_STAR = ITEMS.register("junimo_wall_star",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_WALL_STAR.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_BULLETIN_BOARD = ITEMS.register("junimo_bulletin_board",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_BULLETIN_BOARD.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAFY_WALL_PANEL = ITEMS.register("leafy_wall_panel",
            () -> new StardewBlockItem(ModBlocks.LEAFY_WALL_PANEL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LIGHT_LEAFY_WALL_PANEL = ITEMS.register("light_leafy_wall_panel",
            () -> new StardewBlockItem(ModBlocks.LIGHT_LEAFY_WALL_PANEL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DARK_LEAFY_WALL_PANEL = ITEMS.register("dark_leafy_wall_panel",
            () -> new StardewBlockItem(ModBlocks.DARK_LEAFY_WALL_PANEL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_BANNER = ITEMS.register("retro_banner",
            () -> new StardewBlockItem(ModBlocks.RETRO_BANNER.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> GROOVY_PAINTING = ITEMS.register("groovy_painting",
            () -> new StardewBlockItem(ModBlocks.GROOVY_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ABSTRACT_PAINTING = ITEMS.register("abstract_painting",
            () -> new StardewBlockItem(ModBlocks.ABSTRACT_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STARSHIP_PAINTING = ITEMS.register("starship_painting",
            () -> new StardewBlockItem(ModBlocks.STARSHIP_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BINARY_PAINTING = ITEMS.register("binary_painting",
            () -> new StardewBlockItem(ModBlocks.BINARY_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CHECKERS_PAINTING = ITEMS.register("checkers_painting",
            () -> new StardewBlockItem(ModBlocks.CHECKERS_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> UFO_PAINTING = ITEMS.register("ufo_painting",
            () -> new StardewBlockItem(ModBlocks.UFO_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_J_PAINTING = ITEMS.register("joja_j_painting",
            () -> new StardewBlockItem(ModBlocks.JOJA_J_PAINTING.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_COLA_ORNAMENT = ITEMS.register("joja_cola_ornament",
            () -> new StardewBlockItem(ModBlocks.JOJA_COLA_ORNAMENT.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_WIZARD_DOOR = ITEMS.register("decorative_wizard_door",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_WIZARD_DOOR.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_JUNIMO_DOOR = ITEMS.register("decorative_junimo_door",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_JUNIMO_DOOR.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_RETRO_DOOR = ITEMS.register("decorative_retro_door",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_RETRO_DOOR.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_DOOR_1 = ITEMS.register("decorative_door_1",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_DOOR_1.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_DOOR_2 = ITEMS.register("decorative_door_2",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_DOOR_2.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_DOOR_3 = ITEMS.register("decorative_door_3",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_DOOR_3.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_DOOR_4 = ITEMS.register("decorative_door_4",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_DOOR_4.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_DOOR_5 = ITEMS.register("decorative_door_5",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_DOOR_5.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_DOOR_6 = ITEMS.register("decorative_door_6",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_DOOR_6.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_LADDER = ITEMS.register("decorative_ladder",
            () -> new StyledFurnitureBlockItem(ModBlocks.DECORATIVE_LADDER.get(), "stardewcraft.type.furniture_painting", -1,
                    new Item.Properties().stacksTo(999), "oak", "walnut"));
    public static final DeferredItem<Item> WALL_CLOCK = ITEMS.register("wall_clock",
            () -> new StardewBlockItem(ModBlocks.WALL_CLOCK.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_SHOVEL = ITEMS.register("decorative_shovel",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_SHOVEL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DECORATIVE_JOJA_DOOR = ITEMS.register("decorative_joja_door",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_JOJA_DOOR.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_WALL_J = ITEMS.register("joja_wall_j",
            () -> new StardewBlockItem(ModBlocks.JOJA_WALL_J.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> COW_DECAL = ITEMS.register("cow_decal",
            () -> new StardewBlockItem(ModBlocks.COW_DECAL.get(), "stardewcraft.type.furniture_painting", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CHICKEN_DECAL = ITEMS.register("chicken_decal",
            () -> new StardewBlockItem(ModBlocks.CHICKEN_DECAL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> EXOTIC_PALACE = ITEMS.register("exotic_palace",
            () -> new StardewBlockItem(ModBlocks.EXOTIC_PALACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CLASSIC_LAMP = ITEMS.register("classic_lamp",
            () -> new StardewBlockItem(ModBlocks.CLASSIC_LAMP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CRYSTAL_CHAIR = ITEMS.register("crystal_chair",
            () -> new StardewBlockItem(ModBlocks.CRYSTAL_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> IRIDIUM_FIREPLACE = ITEMS.register("iridium_fireplace",
            () -> new StardewBlockItem(ModBlocks.IRIDIUM_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DESERT_FIREPLACE = ITEMS.register("desert_fireplace",
            () -> new StardewBlockItem(ModBlocks.DESERT_FIREPLACE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> TELEPHONE = ITEMS.register("telephone", () ->
            new StardewBlockItem(ModBlocks.TELEPHONE.get(), "stardewcraft.type.furniture", 1000,
                    "item.stardewcraft.telephone.description", new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> EMILY_DESERT_NIGHT = ITEMS.register("emily_desert_night",
            () -> new StardewBlockItem(ModBlocks.EMILY_DESERT_NIGHT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SHANE_METAL_CABINET = ITEMS.register("shane_metal_cabinet",
            () -> new StardewBlockItem(ModBlocks.SHANE_METAL_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SHANE_GREEN_MAT = ITEMS.register("shane_green_mat",
            () -> new StardewBlockItem(ModBlocks.SHANE_GREEN_MAT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HARVEY_BRASS_RUG = ITEMS.register("harvey_brass_rug",
            () -> new StardewBlockItem(ModBlocks.HARVEY_BRASS_RUG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SEBASTIAN_BLUE_ORNAMENT = ITEMS.register("sebastian_blue_ornament",
            () -> new StardewBlockItem(ModBlocks.SEBASTIAN_BLUE_ORNAMENT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SEBASTIAN_WASTEBASKET = ITEMS.register("sebastian_wastebasket",
            () -> new StardewBlockItem(ModBlocks.SEBASTIAN_WASTEBASKET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HALEY_COMPUTER_DESK = ITEMS.register("haley_computer_desk",
            () -> new StardewBlockItem(ModBlocks.HALEY_COMPUTER_DESK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HALEY_HEART = ITEMS.register("haley_heart",
            () -> new StardewBlockItem(ModBlocks.HALEY_HEART.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HALEY_HEART_RUG = ITEMS.register("haley_heart_rug",
            () -> new StardewBlockItem(ModBlocks.HALEY_HEART_RUG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> HALEY_ROUND_STOOL = ITEMS.register("haley_round_stool",
            () -> new StardewBlockItem(ModBlocks.HALEY_ROUND_STOOL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SPRING_WALL_BASKET = ITEMS.register("spring_wall_basket",
            () -> new StardewBlockItem(ModBlocks.SPRING_WALL_BASKET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> FRAMED_MOVIE_POSTER = ITEMS.register("framed_movie_poster",
            () -> moviePosterItem(ModBlocks.FRAMED_MOVIE_POSTER.get(), "stardewcraft.type.furniture", "item.stardewcraft.framed_movie_poster"));
    public static final DeferredItem<Item> CINEMA_SEDAN = ITEMS.register("cinema_sedan",
            () -> new StardewBlockItem(ModBlocks.CINEMA_SEDAN.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CINEMA_TICKET_PLAQUE = ITEMS.register("cinema_ticket_plaque",
            () -> new StardewBlockItem(ModBlocks.CINEMA_TICKET_PLAQUE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_CLOSED_NOTICE = ITEMS.register("joja_closed_notice",
            () -> new StardewBlockItem(ModBlocks.JOJA_CLOSED_NOTICE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CINEMA_TRAFFIC_CONE = ITEMS.register("cinema_traffic_cone",
            () -> new StardewBlockItem(ModBlocks.CINEMA_TRAFFIC_CONE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_FACADE_VENT = ITEMS.register("joja_facade_vent",
            () -> new StardewBlockItem(ModBlocks.JOJA_FACADE_VENT.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_WAREHOUSE_PLAQUE = ITEMS.register("joja_warehouse_plaque",
            () -> new StardewBlockItem(ModBlocks.JOJA_WAREHOUSE_PLAQUE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> COMMUNITY_TOWN_PLAQUE = ITEMS.register("community_town_plaque",
            () -> new StardewBlockItem(ModBlocks.COMMUNITY_TOWN_PLAQUE.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JOJA_WAREHOUSE_LOUVER = ITEMS.register("joja_warehouse_louver",
            () -> new StardewBlockItem(ModBlocks.JOJA_WAREHOUSE_LOUVER.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CINEMA_BILLBOARD = ITEMS.register("cinema_billboard",
            () -> new StardewBlockItem(ModBlocks.CINEMA_BILLBOARD.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CINEMA_WALL_POSTER = ITEMS.register("cinema_wall_poster",
            () -> new StardewBlockItem(ModBlocks.CINEMA_WALL_POSTER.get(), "stardewcraft.type.building", -1, new Item.Properties().stacksTo(999)));

    private static Item moviePosterItem(com.stardew.craft.block.decor.FramedMoviePosterBlock block, String type, String name) {
        return new StardewBlockItem(block, type, -1, new Item.Properties().stacksTo(999)) {
            @Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack stack) {
                int film = com.stardew.craft.block.decor.FramedMoviePosterBlock.film(stack);
                return net.minecraft.network.chat.Component.translatable(name,
                        net.minecraft.network.chat.Component.translatable("stardewcraft.cinema.poster." + film + ".title"));
            }
        };
    }
    public static final DeferredItem<Item> WINTER_TREE_DECAL = ITEMS.register("winter_tree_decal",
            () -> new StardewBlockItem(ModBlocks.WINTER_TREE_DECAL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CINEMA_HOUSE_PLANT = ITEMS.register("cinema_house_plant",
            () -> new StardewBlockItem(ModBlocks.CINEMA_HOUSE_PLANT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SERPENT_STATUE = ITEMS.register("serpent_statue",
            () -> new StardewBlockItem(ModBlocks.SERPENT_STATUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)) {
                @Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack stack) {
                    return com.stardew.craft.block.decor.SerpentStatueBlock.violet(stack)
                            ? net.minecraft.network.chat.Component.translatable("item.stardewcraft.serpent_statue.purple") : super.getName(stack);
                }
            });
    public static final DeferredItem<Item> HARVEST_MOON_PUMPKIN = ITEMS.register("harvest_moon_pumpkin",
            () -> new StardewBlockItem(ModBlocks.HARVEST_MOON_PUMPKIN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> AUTUMN_WALL_PUMPKIN = ITEMS.register("autumn_wall_pumpkin",
            () -> new StardewBlockItem(ModBlocks.AUTUMN_WALL_PUMPKIN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LONG_CACTUS = ITEMS.register("long_cactus",
            () -> new StardewBlockItem(ModBlocks.LONG_CACTUS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LONG_PALM = ITEMS.register("long_palm",
            () -> new StardewBlockItem(ModBlocks.LONG_PALM.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STUDIO_POTTED_PALM = ITEMS.register("studio_potted_palm",
            () -> new StardewBlockItem(ModBlocks.STUDIO_POTTED_PALM.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STUDIO_PAINT_PANS = ITEMS.register("studio_paint_pans",
            () -> new StardewBlockItem(ModBlocks.STUDIO_PAINT_PANS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAH_STUDIO_RUG = ITEMS.register("leah_studio_rug",
            () -> new StardewBlockItem(ModBlocks.LEAH_STUDIO_RUG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ELLIOTT_BOOKCASE = ITEMS.register("elliott_bookcase",
            () -> new StardewBlockItem(ModBlocks.ELLIOTT_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BUTTERFLY_HUTCH = ITEMS.register("butterfly_hutch",
            () -> new StardewBlockItem(ModBlocks.BUTTERFLY_HUTCH.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BROCHURE_CABINET = ITEMS.register("brochure_cabinet",
            () -> new StardewBlockItem(ModBlocks.BROCHURE_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_CABINET = ITEMS.register("retro_cabinet",
            () -> new StardewBlockItem(ModBlocks.RETRO_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> CHINA_CABINET = ITEMS.register("china_cabinet",
            () -> new StardewBlockItem(ModBlocks.CHINA_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ARTIST_BOOKCASE = ITEMS.register("artist_bookcase",
            () -> new StardewBlockItem(ModBlocks.ARTIST_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MODERN_BOOKCASE = ITEMS.register("modern_bookcase",
            () -> new StardewBlockItem(ModBlocks.MODERN_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DARK_BOOKCASE = ITEMS.register("dark_bookcase",
            () -> new StardewBlockItem(ModBlocks.DARK_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SHORT_BOOKCASE = ITEMS.register("short_bookcase",
            () -> new StardewBlockItem(ModBlocks.SHORT_BOOKCASE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RADIO_DESK = ITEMS.register("radio_desk",
            () -> new StardewBlockItem(ModBlocks.RADIO_DESK.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MODEL_PLANES = ITEMS.register("model_planes",
            () -> new StardewBlockItem(ModBlocks.MODEL_PLANES.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PERIODIC_TABLE = ITEMS.register("periodic_table",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.PERIODIC_TABLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MICROSCOPE = ITEMS.register("microscope",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.MICROSCOPE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BEAKER = ITEMS.register("beaker",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BEAKER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> TRAIN_PHOTO = ITEMS.register("train_photo",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TRAIN_PHOTO.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALL_PHOTO_1 = ITEMS.register("wall_photo_1",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_PHOTO_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PAPER_CHECKLIST = ITEMS.register("paper_checklist",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.PAPER_CHECKLIST.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SINE_WAVE_POSTER = ITEMS.register("sine_wave_poster",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.SINE_WAVE_POSTER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SCATTERED_PAPERS = ITEMS.register("scattered_papers",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.SCATTERED_PAPERS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SEBASTIAN_POSTER_1 = ITEMS.register("sebastian_poster_1",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.SEBASTIAN_POSTER_1.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SEBASTIAN_POSTER_2 = ITEMS.register("sebastian_poster_2",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.SEBASTIAN_POSTER_2.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOARD_GAME = ITEMS.register("board_game",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BOARD_GAME.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    // ── 新家具批次 ────────────────────────────────────────────────────────────
    public static final DeferredItem<Item> WALL_ADVENTURER_MAP = ITEMS.register("wall_adventurer_map",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_ADVENTURER_MAP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALL_BUOY = ITEMS.register("wall_buoy",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_BUOY.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALL_FISH_SIGN = ITEMS.register("wall_fish_sign",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_FISH_SIGN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WALL_ISLAND_MAP = ITEMS.register("wall_island_map",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WALL_ISLAND_MAP.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BEAR_SKIN_RUG = ITEMS.register("bear_skin_rug",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BEAR_SKIN_RUG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEANING_SWORD = ITEMS.register("leaning_sword",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LEANING_SWORD.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LEAH_SCULPTURE = ITEMS.register("leah_sculpture",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LEAH_SCULPTURE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> EASEL = ITEMS.register("easel",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.EASEL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BLUE_BEAR_PLUSHIE = ITEMS.register("blue_bear_plushie",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BLUE_BEAR_PLUSHIE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    // ── 图腾柱方块物品 ────────────────────────────────────────────────────
    public static final DeferredItem<Item> TOTEM_POLE_FARM = ITEMS.register("totem_pole_farm",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TOTEM_POLE_FARM.get(), "stardewcraft.type.magic", -1, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> TOTEM_POLE_MOUNTAIN = ITEMS.register("totem_pole_mountain",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TOTEM_POLE_MOUNTAIN.get(), "stardewcraft.type.magic", -1, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> TOTEM_POLE_BEACH = ITEMS.register("totem_pole_beach",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TOTEM_POLE_BEACH.get(), "stardewcraft.type.magic", -1, new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> TOTEM_POLE_DESERT = ITEMS.register("totem_pole_desert",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TOTEM_POLE_DESERT.get(), "stardewcraft.type.magic", -1, new Item.Properties().stacksTo(64)));

    // ── 传送图腾 ────────────────────────────────────────────────────────────
    public static final DeferredItem<Item> WARP_TOTEM_FARM = ITEMS.register("warp_totem_farm",
            () -> new com.stardew.craft.item.totem.TeleportTotemItem(com.stardew.craft.block.utility.totem.TotemType.FARM, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WARP_TOTEM_MOUNTAIN = ITEMS.register("warp_totem_mountain",
            () -> new com.stardew.craft.item.totem.TeleportTotemItem(com.stardew.craft.block.utility.totem.TotemType.MOUNTAIN, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WARP_TOTEM_BEACH = ITEMS.register("warp_totem_beach",
            () -> new com.stardew.craft.item.totem.TeleportTotemItem(com.stardew.craft.block.utility.totem.TotemType.BEACH, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WARP_TOTEM_DESERT = ITEMS.register("warp_totem_desert",
            () -> new com.stardew.craft.item.totem.TeleportTotemItem(com.stardew.craft.block.utility.totem.TotemType.DESERT, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WARP_TOTEM_ISLAND = ITEMS.register("warp_totem_island",
            () -> new com.stardew.craft.item.totem.TeleportTotemItem(com.stardew.craft.block.utility.totem.TotemType.ISLAND, new Item.Properties().stacksTo(999)));

    // ── 雨水图腾 ────────────────────────────────────────────────────────────
    public static final DeferredItem<Item> RAIN_TOTEM = ITEMS.register("rain_totem",
            () -> new com.stardew.craft.item.totem.RainTotemItem(new Item.Properties().stacksTo(999)));

    // 黄土
    public static final DeferredItem<Item> YELLOW_DIRT = blockItem("yellow_dirt", com.stardew.craft.block.ModBlocks.YELLOW_DIRT, "stardewcraft.type.natural_ground");
    // 独立动态地表斑点
    public static final DeferredItem<Item> ARTIFACT_SPOT = blockItem("artifact_spot", com.stardew.craft.block.ModBlocks.ARTIFACT_SPOT, "stardewcraft.type.natural_ground");
    public static final DeferredItem<Item> SEED_SPOT = blockItem("seed_spot", com.stardew.craft.block.ModBlocks.SEED_SPOT, "stardewcraft.type.natural_ground");


    // ── 怪物掉落物品 (Monster Loot) ────────────────────────────────────────
    public static final DeferredItem<Item> SLIME_ITEM = ITEMS.register("slime_item",
            () -> new SimpleStardewItem("stardewcraft.type.monster_loot", 5, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BAT_WING = ITEMS.register("bat_wing",
            () -> new SimpleStardewItem("stardewcraft.type.monster_loot", 15, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SOLAR_ESSENCE = ITEMS.register("solar_essence",
            () -> new SimpleStardewItem("stardewcraft.type.monster_loot", 40, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> VOID_ESSENCE = ITEMS.register("void_essence",
            () -> new SimpleStardewItem("stardewcraft.type.monster_loot", 50, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BONE_FRAGMENT = ITEMS.register("bone_fragment",
            () -> new SimpleStardewItem("stardewcraft.type.monster_loot", 12, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BUG_MEAT = ITEMS.register("bug_meat",
            () -> new SimpleStardewItem("stardewcraft.type.monster_loot", 8, new Item.Properties().stacksTo(999)));

    // ── 海滩拾取物 (Beach Forage) — 已由 VanillaCategoryItemRegistrar 注册 ──

    // ── 资源材料 (Resource Materials) ─────────────────────────────────────
    public static final DeferredItem<Item> MOSS = ITEMS.register("moss",
            () -> new SimpleStardewItem("stardewcraft.type.resource", 5, new Item.Properties().stacksTo(999)));

    // ── 炸弹系列 (Bombs) ──────────────────────────────────────────────────
    public static final DeferredItem<Item> CHERRY_BOMB = ITEMS.register("cherry_bomb",
            () -> new com.stardew.craft.item.bomb.StardewBombItem(com.stardew.craft.item.bomb.BombType.CHERRY_BOMB, 50, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOMB_ITEM = ITEMS.register("bomb_item",
            () -> new com.stardew.craft.item.bomb.StardewBombItem(com.stardew.craft.item.bomb.BombType.BOMB, 50, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MEGA_BOMB = ITEMS.register("mega_bomb",
            () -> new com.stardew.craft.item.bomb.StardewBombItem(com.stardew.craft.item.bomb.BombType.MEGA_BOMB, 50, new Item.Properties().stacksTo(999)));

    // ============ 饰品 (Trinkets, SDV 1.6 Mastery) ============
    public static final DeferredItem<Item> MAGIC_HAIR_DYE = ITEMS.register("magic_hair_dye",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.MAGIC_HAIR_DYE, new Item.Properties()));
    public static final DeferredItem<Item> FROG_EGG = ITEMS.register("frog_egg",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.FROG_EGG, new Item.Properties()));
    public static final DeferredItem<Item> MAGIC_QUIVER = ITEMS.register("magic_quiver",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.MAGIC_QUIVER, new Item.Properties()));
    public static final DeferredItem<Item> FAIRY_BOX = ITEMS.register("fairy_box",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.FAIRY_BOX, new Item.Properties()));
    public static final DeferredItem<Item> PARROT_EGG = ITEMS.register("parrot_egg",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.PARROT_EGG, new Item.Properties()));
    public static final DeferredItem<Item> ICE_ROD = ITEMS.register("ice_rod",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.ICE_ROD, new Item.Properties()));
    public static final DeferredItem<Item> IRIDIUM_SPUR = ITEMS.register("iridium_spur",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.IRIDIUM_SPUR, new Item.Properties()));
    public static final DeferredItem<Item> BASILISK_PAW = ITEMS.register("basilisk_paw",
            () -> new com.stardew.craft.item.trinket.StardewTrinketItem(com.stardew.craft.item.trinket.TrinketType.BASILISK_PAW, new Item.Properties()));

    public static final DeferredItem<Item> SMALL_GLOW_RING = ITEMS.register("small_glow_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.SMALL_GLOW_RING, 100, new Item.Properties()));
    public static final DeferredItem<Item> GLOW_RING = ITEMS.register("glow_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.GLOW_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_MAGNET_RING = ITEMS.register("small_magnet_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.SMALL_MAGNET_RING, 100, new Item.Properties()));
    public static final DeferredItem<Item> MAGNET_RING = ITEMS.register("magnet_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.MAGNET_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> SLIME_CHARMER_RING = ITEMS.register("slime_charmer_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.SLIME_CHARMER_RING, 700, new Item.Properties()));
    public static final DeferredItem<Item> WARRIOR_RING = ITEMS.register("warrior_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.WARRIOR_RING, 1500, new Item.Properties()));
    public static final DeferredItem<Item> VAMPIRE_RING = ITEMS.register("vampire_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.VAMPIRE_RING, 1500, new Item.Properties()));
    public static final DeferredItem<Item> SAVAGE_RING = ITEMS.register("savage_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.SAVAGE_RING, 1500, new Item.Properties()));
    public static final DeferredItem<Item> RING_OF_YOBA = ITEMS.register("ring_of_yoba",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.RING_OF_YOBA, 1500, new Item.Properties()));
    public static final DeferredItem<Item> STURDY_RING = ITEMS.register("sturdy_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.STURDY_RING, 1500, new Item.Properties()));
    public static final DeferredItem<Item> BURGLARS_RING = ITEMS.register("burglars_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.BURGLARS_RING, 1500, new Item.Properties()));
    public static final DeferredItem<Item> IRIDIUM_BAND = ITEMS.register("iridium_band",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.IRIDIUM_BAND, 2000, new Item.Properties()));
    public static final DeferredItem<Item> AMETHYST_RING = ITEMS.register("amethyst_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.AMETHYST_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> TOPAZ_RING = ITEMS.register("topaz_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.TOPAZ_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> AQUAMARINE_RING = ITEMS.register("aquamarine_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.AQUAMARINE_RING, 400, new Item.Properties()));
    public static final DeferredItem<Item> JADE_RING = ITEMS.register("jade_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.JADE_RING, 400, new Item.Properties()));
    public static final DeferredItem<Item> EMERALD_RING = ITEMS.register("emerald_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.EMERALD_RING, 600, new Item.Properties()));
    public static final DeferredItem<Item> RUBY_RING = ITEMS.register("ruby_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.RUBY_RING, 600, new Item.Properties()));
    public static final DeferredItem<Item> CRABSHELL_RING = ITEMS.register("crabshell_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.CRABSHELL_RING, 2000, new Item.Properties()));
    public static final DeferredItem<Item> NAPALM_RING = ITEMS.register("napalm_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.NAPALM_RING, 2000, new Item.Properties()));
    public static final DeferredItem<Item> THORNS_RING = ITEMS.register("thorns_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.THORNS_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> LUCKY_RING = ITEMS.register("lucky_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.LUCKY_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> HOT_JAVA_RING = ITEMS.register("hot_java_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.HOT_JAVA_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> PROTECTION_RING = ITEMS.register("protection_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.PROTECTION_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> SOUL_SAPPER_RING = ITEMS.register("soul_sapper_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.SOUL_SAPPER_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> PHOENIX_RING = ITEMS.register("phoenix_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.PHOENIX_RING, 200, new Item.Properties()));
    public static final DeferredItem<Item> IMMUNITY_BAND = ITEMS.register("immunity_band",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.IMMUNITY_BAND, 500, new Item.Properties()));
    public static final DeferredItem<Item> GLOWSTONE_RING = ITEMS.register("glowstone_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.GLOWSTONE_RING, 200, new Item.Properties()));
    // 结婚戒指 — 纯装饰，暂无结婚系统
    public static final DeferredItem<Item> WEDDING_RING = ITEMS.register("wedding_ring",
            () -> new com.stardew.craft.item.equipment.StardewRingItem(com.stardew.craft.item.equipment.RingType.WEDDING_RING, 2000, new Item.Properties()));

    public static final DeferredItem<Item> COMBINED_RING = ITEMS.register("combined_ring",
            () -> new com.stardew.craft.item.equipment.CombinedRingItem(new Item.Properties()));

    // ============ 装饰物品：帽子 (Cosmetic Hats) ============
    public static final DeferredItem<Item> SQUIRES_HELMET = registerHat("squires_helmet", "51");
    public static final DeferredItem<Item> BLUE_BONNET = registerHat("blue_bonnet", "6");
    public static final DeferredItem<Item> STRAW_HAT = registerHat("straw_hat", "4");
    public static final DeferredItem<Item> SAILORS_CAP = registerHat("sailors_cap", "17");
    public static final DeferredItem<Item> EARMUFFS = registerHat("earmuffs", "11");
    public static final DeferredItem<Item> BOWLER_HAT = registerHat("bowler_hat", "1");
    public static final DeferredItem<Item> SOMBRERO = registerHat("sombrero", "3");
    public static final DeferredItem<Item> TOP_HAT = registerHat("top_hat", "2");
    public static final DeferredItem<Item> BLUE_RIBBON = registerHat("blue_ribbon", "BlueRibbon");
    public static final DeferredItem<Item> BUTTERFLY_BOW = registerHat("butterfly_bow", "14");
    public static final DeferredItem<Item> DAISY = registerHat("daisy", "29");
    public static final DeferredItem<Item> DELICATE_BOW = registerHat("delicate_bow", "12");
    public static final DeferredItem<Item> GNOMES_CAP = registerHat("gnomes_cap", "23");
    public static final DeferredItem<Item> SANTA_HAT = registerHat("santa_hat", "25");
    public static final DeferredItem<Item> EYE_PATCH = registerHat("eye_patch", "24");
    public static final DeferredItem<Item> FROG_HAT = registerHat("frog_hat", "78");
    public static final DeferredItem<Item> SQUID_HAT = registerHat("squid_hat", "SquidHat");
    public static final DeferredItem<Item> TOTEM_MASK = registerHat("totem_mask", "44");
    public static final DeferredItem<Item> HAIR_BONE = registerHat("hair_bone", "49");
    public static final DeferredItem<Item> PARTY_HAT = registerHat("party_hat", "57");
    public static final DeferredItem<Item> BLUE_PARTY_HAT = registerHat("party_hat_58", "58");
    public static final DeferredItem<Item> GREEN_PARTY_HAT = registerHat("party_hat_59", "59");
    public static final DeferredItem<Item> HUNTERS_CAP = registerHat("hunters_cap", "15");
    public static final DeferredItem<Item> TRUCKER_HAT = registerHat("trucker_hat", "16");
    public static final DeferredItem<Item> FEDORA = registerHat("fedora", "19");
    public static final DeferredItem<Item> COOL_CAP = registerHat("cool_cap", "20");
    public static final DeferredItem<Item> GOOD_OL_CAP = registerHat("good_ol_cap", "18");
    public static final DeferredItem<Item> SOU_WESTER = registerHat("sou_wester", "28");
    public static final DeferredItem<Item> LOGO_CAP = registerHat("logo_cap", "45");
    public static final DeferredItem<Item> OFFICIAL_CAP = registerHat("official_cap", "5");
    public static final DeferredItem<Item> GOGGLES = registerHat("goggles", "89");
    public static final DeferredItem<Item> SPOTTED_HEADSCARF = registerHat("spotted_headscarf", "52");
    public static final DeferredItem<Item> LAUREL_WREATH_CROWN = registerHat("laurel_wreath_crown", "LaurelWreathCrown");
    public static final DeferredItem<Item> PROPELLER_HAT = registerHat("propeller_hat", "68");
    public static final DeferredItem<Item> EMILYS_MAGIC_HAT = registerHat("emilys_magic_hat", "41");
    public static final DeferredItem<Item> JOJA_CAP = registerHat("joja_cap", "JojaCap");
    public static final DeferredItem<Item> SPORTS_CAP = registerHat("sports_cap", "SportsCap");
    public static final DeferredItem<Item> SUNGLASSES = registerHat("sunglasses", "88");
    public static final DeferredItem<Item> TIARA = registerHat("tiara", "26");
    public static final DeferredItem<Item> GARBAGE_HAT = registerHat("garbage_hat", "66");
    public static final DeferredItem<Item> TROPICLIP = registerHat("tropiclip", "13");
    public static final DeferredItem<Item> WATERMELON_BAND = registerHat("watermelon_band", "30");
    public static final DeferredItem<Item> LUCKY_BOW = registerHat("lucky_bow", "21");
    public static final DeferredItem<Item> POLKA_BOW = registerHat("polka_bow", "22");
    public static final DeferredItem<Item> PINK_BOW = registerHat("pink_bow", "77");
    public static final DeferredItem<Item> MUMMY_MASK = registerHat("mummy_mask", "MummyMask");
    public static final DeferredItem<Item> GILS_HAT = registerHat("gils_hat", "GilsHat");
    public static final DeferredItem<Item> TRICORN_HAT = registerHat("tricorn_hat", "TricornHat");
    public static final DeferredItem<Item> DARK_VELVET_BOW = registerHat("dark_velvet_bow", "DarkVelvetBow");
    public static final DeferredItem<Item> BLUE_BOW = registerHat("blue_bow", "BlueBow");
    public static final DeferredItem<Item> ABIGAILS_BOW = registerHat("abigails_bow", "AbigailsBow");
    public static final DeferredItem<Item> MOUSE_EARS = registerHat("mouse_ears", "31");
    public static final DeferredItem<Item> CAT_EARS = registerHat("cat_ears", "32");
    public static final DeferredItem<Item> COWBOY_HAT = registerHat("cowboy_hat", "0");
    public static final DeferredItem<Item> COWGAL_HAT = registerHat("cowgal_hat", "33");
    public static final DeferredItem<Item> COWPOKE_HAT = registerHat("cowpoke_hat", "34");
    public static final DeferredItem<Item> BLUE_COWBOY_HAT = registerHat("blue_cowboy_hat", "37");
    public static final DeferredItem<Item> RED_COWBOY_HAT = registerHat("red_cowboy_hat", "38");
    public static final DeferredItem<Item> DARK_COWBOY_HAT = registerHat("dark_cowboy_hat", "83");
    public static final DeferredItem<Item> MR_QIS_HAT = registerHat("mr_qis_hat", "82");
    public static final DeferredItem<Item> MAGIC_COWBOY_HAT = registerHat("magic_cowboy_hat", "73");

    public static final DeferredItem<Item> PIRATE_HAT = registerHat("pirate_hat", "62");
    public static final DeferredItem<Item> DELUXE_PIRATE_HAT = registerHat("deluxe_pirate_hat", "76");
    public static final DeferredItem<Item> CALDERA_MASK = registerHat("unknown", "92");
    public static final DeferredItem<Item> GOBLIN_MASK = registerHat("goblin_mask", "9");
    public static final DeferredItem<Item> CHICKEN_MASK = registerHat("chicken_mask", "10");
    public static final DeferredItem<Item> ARCHERS_CAP = registerHat("archers_cap", "35");
    public static final DeferredItem<Item> PANDA_HAT = registerHat("panda_hat", "36");
    public static final DeferredItem<Item> CONE_HAT = registerHat("cone_hat", "39");
    public static final DeferredItem<Item> LIVING_HAT = registerHat("living_hat", "40");
    public static final DeferredItem<Item> MUSHROOM_CAP = registerHat("mushroom_cap", "42");
    public static final DeferredItem<Item> DINOSAUR_HAT = registerHat("dinosaur_hat", "43");
    public static final DeferredItem<Item> WEARABLE_DWARF_HELM = registerHat("wearable_dwarf_helm", "46");
    public static final DeferredItem<Item> FASHION_HAT = registerHat("fashion_hat", "47");
    public static final DeferredItem<Item> PUMPKIN_MASK = registerHat("pumpkin_mask", "48");
    public static final DeferredItem<Item> BEANIE = registerHat("beanie", "53");
    public static final DeferredItem<Item> FLOPPY_BEANIE = registerHat("floppy_beanie", "54");
    public static final DeferredItem<Item> FISHING_HAT = registerHat("fishing_hat", "55");
    public static final DeferredItem<Item> BLOBFISH_MASK = registerHat("blobfish_mask", "56");
    public static final DeferredItem<Item> PLUM_CHAPEAU = registerHat("plum_chapeau", "7");
    public static final DeferredItem<Item> SKELETON_MASK = registerHat("skeleton_mask", "8");
    public static final DeferredItem<Item> HARD_HAT = registerHat("hard_hat", "27");
    public static final DeferredItem<Item> ARCANE_HAT = registerHat("arcane_hat", "60");
    public static final DeferredItem<Item> CHEF_HAT = registerHat("chef_hat", "61");
    public static final DeferredItem<Item> FLAT_TOPPED_HAT = registerHat("flat_topped_hat", "63");
    public static final DeferredItem<Item> ELEGANT_TURBAN = registerHat("elegant_turban", "64");
    public static final DeferredItem<Item> WHITE_TURBAN = registerHat("white_turban", "65");
    public static final DeferredItem<Item> GOLDEN_MASK_HAT = registerHat("golden_mask_hat", "67");
    public static final DeferredItem<Item> BRIDAL_VEIL = registerHat("bridal_veil", "69");
    public static final DeferredItem<Item> WITCH_HAT = registerHat("witch_hat", "70");
    public static final DeferredItem<Item> COPPER_PAN_HAT = registerHat("copper_pan_hat", "71");
    public static final DeferredItem<Item> GREEN_TURBAN = registerHat("green_turban", "72");
    public static final DeferredItem<Item> MAGIC_TURBAN = registerHat("magic_turban", "74");
    public static final DeferredItem<Item> GOLDEN_HELMET = registerHat("golden_helmet", "75");
    public static final DeferredItem<Item> SMALL_CAP = registerHat("small_cap", "79");
    public static final DeferredItem<Item> BLUEBIRD_MASK = registerHat("bluebird_mask", "80");
    public static final DeferredItem<Item> DELUXE_COWBOY_HAT = registerHat("deluxe_cowboy_hat", "81");
    public static final DeferredItem<Item> RADIOACTIVE_GOGGLES = registerHat("radioactive_goggles", "84");
    public static final DeferredItem<Item> SWASHBUCKLER_HAT = registerHat("swashbuckler_hat", "85");
    public static final DeferredItem<Item> QI_MASK = registerHat("qi_mask", "86");
    public static final DeferredItem<Item> STAR_HELMET = registerHat("star_helmet", "87");
    public static final DeferredItem<Item> FORAGERS_HAT = registerHat("foragers_hat", "90");
    public static final DeferredItem<Item> TIGER_HAT = registerHat("tiger_hat", "91");
    public static final DeferredItem<Item> WARRIOR_HELMET = registerHat("warrior_helmet", "93");
    public static final DeferredItem<Item> BUCKET_HAT = registerHat("bucket_hat", "BucketHat");
    public static final DeferredItem<Item> RED_FEZ = registerHat("red_fez", "RedFez");
    public static final DeferredItem<Item> RACCOON_HAT = registerHat("raccoon_hat", "RaccoonHat");
    public static final DeferredItem<Item> STEEL_PAN_HAT = registerHat("steel_pan_hat", "SteelPanHat");
    public static final DeferredItem<Item> GOLD_PAN_HAT = registerHat("gold_pan_hat", "GoldPanHat");
    public static final DeferredItem<Item> IRIDIUM_PAN_HAT = registerHat("iridium_pan_hat", "IridiumPanHat");
    public static final DeferredItem<Item> MYSTERY_HAT = registerHat("mystery_hat", "MysteryHat");
    public static final DeferredItem<Item> DARK_BALLCAP = registerHat("dark_ballcap", "DarkBallcap");
    public static final DeferredItem<Item> LEPRECHAUN_HAT = registerHat("leprechaun_hat", "LeprechuanHat");
    public static final DeferredItem<Item> JUNIMO_HAT = registerHat("junimo_hat", "JunimoHat");
    public static final DeferredItem<Item> PAPER_HAT = registerHat("paper_hat", "PaperHat");
    public static final DeferredItem<Item> PAGEBOY_CAP = registerHat("pageboy_cap", "PageboyCap");
    public static final DeferredItem<Item> JESTER_HAT = registerHat("jester_hat", "JesterHat");
    public static final DeferredItem<Item> GOVERNORS_HAT = registerHat("governors_hat", "GovernorsHat");
    public static final DeferredItem<Item> WHITE_BOW = registerHat("white_bow", "WhiteBow");
    public static final DeferredItem<Item> SPACE_HELMET = registerHat("space_helmet", "SpaceHelmet");
    public static final DeferredItem<Item> INFINITY_CROWN = registerHat("infinity_crown", "InfinityCrown");
    public static final DeferredItem<Item> KNIGHTS_HELMET = registerHat("knights_helmet", "50");

    // ============ 靴子 (Boots) ============
    public static final DeferredItem<Item> SNEAKERS = ITEMS.register("sneakers",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.SNEAKERS, new Item.Properties()));
    public static final DeferredItem<Item> RUBBER_BOOTS = ITEMS.register("rubber_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.RUBBER_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> LEATHER_BOOTS = ITEMS.register("leather_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.LEATHER_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> WORK_BOOTS = ITEMS.register("work_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.WORK_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> COMBAT_BOOTS = ITEMS.register("combat_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.COMBAT_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> TUNDRA_BOOTS = ITEMS.register("tundra_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.TUNDRA_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> THERMAL_BOOTS = ITEMS.register("thermal_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.THERMAL_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> DARK_BOOTS = ITEMS.register("dark_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.DARK_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> FIREWALKER_BOOTS = ITEMS.register("firewalker_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.FIREWALKER_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> GENIE_SHOES = ITEMS.register("genie_shoes",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.GENIE_SHOES, new Item.Properties()));
    public static final DeferredItem<Item> SPACE_BOOTS = ITEMS.register("space_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.SPACE_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> COWBOY_BOOTS = ITEMS.register("cowboy_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.COWBOY_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> EMILYS_MAGIC_BOOTS = ITEMS.register("emilys_magic_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.EMILYS_MAGIC_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> LEPRECHAUN_SHOES = ITEMS.register("leprechaun_shoes",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.LEPRECHAUN_SHOES, new Item.Properties()));
    public static final DeferredItem<Item> CINDERCLOWN_SHOES = ITEMS.register("cinderclown_shoes",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.CINDERCLOWN_SHOES, new Item.Properties()));
    public static final DeferredItem<Item> MERMAID_BOOTS = ITEMS.register("mermaid_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.MERMAID_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> DRAGONSCALE_BOOTS = ITEMS.register("dragonscale_boots",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.DRAGONSCALE_BOOTS, new Item.Properties()));
    public static final DeferredItem<Item> CRYSTAL_SHOES = ITEMS.register("crystal_shoes",
            () -> new com.stardew.craft.item.equipment.StardewBootsItem(com.stardew.craft.item.equipment.BootsType.CRYSTAL_SHOES, new Item.Properties()));

    // 室内装饰家具
    public static final DeferredItem<Item> SAFE_BOX = ITEMS.register("safe_box",
            () -> new com.stardew.craft.communitycenter.block.VaultSafeItem(false,new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> BROKEN_SAFE_BOX = ITEMS.register("broken_safe_box",
            () -> new com.stardew.craft.communitycenter.block.VaultSafeItem(true,new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> LOOM_MACHINE = ITEMS.register("loom_machine",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LOOM_MACHINE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BOILER_DECOR = ITEMS.register("boiler_decor",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BOILER_DECOR.get(), "stardewcraft.type.furniture", -1, "block.stardewcraft.boiler_decor.desc", new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BROKEN_BOILER = ITEMS.register("broken_boiler",
            () -> new com.stardew.craft.communitycenter.block.LegacyBrokenBoilerItem(new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> YARN_CABINET = ITEMS.register("yarn_cabinet",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.YARN_CABINET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> COAL_BASKET = ITEMS.register("coal_basket",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.COAL_BASKET.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> PLASTIC_LAWN_CHAIR = ITEMS.register("plastic_lawn_chair",
            () -> new StardewBlockItem(ModBlocks.PLASTIC_LAWN_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SIX_PACK_RINGS = ITEMS.register("six_pack_rings",
            () -> new StardewBlockItem(ModBlocks.SIX_PACK_RINGS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DISCARDED_BOTTLE = ITEMS.register("discarded_bottle",
            () -> new StardewBlockItem(ModBlocks.DISCARDED_BOTTLE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)) {
                @Override public String getDescriptionId(net.minecraft.world.item.ItemStack stack) {
                    return com.stardew.craft.block.decor.DiscardedBottleBlock.itemName(stack);
                }
            });
    public static final DeferredItem<Item> DECORATIVE_TRASH_CAN = ITEMS.register("decorative_trash_can",
            () -> new StardewBlockItem(ModBlocks.DECORATIVE_TRASH_CAN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> ALUMINUM_CAN = ITEMS.register("aluminum_can",
            () -> new StardewBlockItem(ModBlocks.ALUMINUM_CAN.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> SPILLED_BEVERAGE = ITEMS.register("spilled_beverage",
            () -> new StardewBlockItem(ModBlocks.SPILLED_BEVERAGE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> DISCARDED_WRAPPER = ITEMS.register("discarded_wrapper",
            () -> new StardewBlockItem(ModBlocks.DISCARDED_WRAPPER.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MESSY_SHIRT = ITEMS.register("messy_shirt",
            () -> new StardewBlockItem(ModBlocks.MESSY_SHIRT.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> MESSY_SHORTS = ITEMS.register("messy_shorts",
            () -> new StardewBlockItem(ModBlocks.MESSY_SHORTS.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> PLASTIC_BAG = ITEMS.register("plastic_bag",
            () -> new StardewBlockItem(ModBlocks.PLASTIC_BAG.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> TIRE = ITEMS.register("tire",
            () -> new StardewBlockItem(ModBlocks.TIRE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BURIED_TIRE = ITEMS.register("buried_tire",
            () -> new StardewBlockItem(ModBlocks.BURIED_TIRE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> BROKEN_TELEVISION = ITEMS.register("broken_television",
            () -> new StardewBlockItem(ModBlocks.BROKEN_TELEVISION.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> TRASH_CATALOGUE = ITEMS.register("trash_catalogue",
            () -> new StardewBlockItem(ModBlocks.TRASH_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> RETRO_CHAIR = ITEMS.register("retro_chair",
            () -> new StardewBlockItem(ModBlocks.RETRO_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RETRO_STOOL = ITEMS.register("retro_stool",
            () -> new StardewBlockItem(ModBlocks.RETRO_STOOL.get(), "stardewcraft.type.furniture", -1, new com.stardew.craft.port.PortItemProperties().stacksTo(999)
                    .component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE, com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                            .with(com.stardew.craft.block.utility.DyeableChairBlock.COLOR, UpholsteredSeatItem.BURNT_ORANGE))));
    public static final DeferredItem<Item> MOLDY_COUCH = ITEMS.register("moldy_couch",
            () -> new StardewBlockItem(ModBlocks.MOLDY_COUCH.get(), "stardewcraft.type.furniture", -1, new com.stardew.craft.port.PortItemProperties().stacksTo(999)
                    .component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE, com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                            .with(com.stardew.craft.block.utility.SofaBlock.COLOR, com.stardew.craft.block.utility.WoodenChestColorPalette.SOFA_BROWN))));

    public static final DeferredItem<Item> RETRO_COUCH = ITEMS.register("retro_couch",
            () -> new StardewBlockItem(ModBlocks.RETRO_COUCH.get(), "stardewcraft.type.furniture", -1, new com.stardew.craft.port.PortItemProperties().stacksTo(999)
                    .component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE, com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                            .with(com.stardew.craft.block.utility.SofaBlock.COLOR, UpholsteredSeatItem.BURNT_ORANGE))));
    public static final DeferredItem<Item> RETRO_CATALOGUE = ITEMS.register("retro_catalogue",
            () -> new StardewBlockItem(ModBlocks.RETRO_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> JUNIMO_CHAIR = ITEMS.register("junimo_chair",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> JUNIMO_STOOL = ITEMS.register("junimo_stool",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_STOOL.get(), "stardewcraft.type.furniture", -1, new com.stardew.craft.port.PortItemProperties().stacksTo(999)
                    .component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE, com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                            .with(com.stardew.craft.block.utility.DyeableChairBlock.COLOR, UpholsteredSeatItem.GREEN))));
    public static final DeferredItem<Item> JUNIMO_COUCH = ITEMS.register("junimo_couch",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_COUCH.get(), "stardewcraft.type.furniture", -1, new com.stardew.craft.port.PortItemProperties().stacksTo(999)
                    .component(com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE, com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                            .with(com.stardew.craft.block.utility.SofaBlock.COLOR, UpholsteredSeatItem.GREEN))));
    public static final DeferredItem<Item> JUNIMO_CATALOGUE = ITEMS.register("junimo_catalogue",
            () -> new StardewBlockItem(ModBlocks.JUNIMO_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> WIZARD_CHAIR = ITEMS.register("wizard_chair",
            () -> new StardewBlockItem(ModBlocks.WIZARD_CHAIR.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_STOOL = ITEMS.register("wizard_stool",
            () -> new StardewBlockItem(ModBlocks.WIZARD_STOOL.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WIZARD_CATALOGUE = ITEMS.register("wizard_catalogue",
            () -> new StardewBlockItem(ModBlocks.WIZARD_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> JOJA_CATALOGUE = ITEMS.register("joja_catalogue",
            () -> new StardewBlockItem(ModBlocks.JOJA_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    // 家具目录 (SDV Furniture Catalogue, ID 1226)
    public static final DeferredItem<Item> FURNITURE_CATALOGUE = ITEMS.register("furniture_catalogue",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.FURNITURE_CATALOGUE.get(), "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    public static final DeferredItem<Item> WALL_CALENDAR = ITEMS.register("wall_calendar",
            () -> new StardewBlockItem(ModBlocks.WALL_CALENDAR.get(), "stardewcraft.type.furniture", -1,
                    "item.stardewcraft.wall_calendar.desc", new Item.Properties().stacksTo(999)));

    // 公告栏 (SDV Bulletin Board)
    public static final DeferredItem<Item> BULLETIN_BOARD = ITEMS.register("bulletin_board",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.BULLETIN_BOARD.get(), "stardewcraft.type.utility", -1, new Item.Properties().stacksTo(1)));

    // 社区中心献祭卷轴 (SDV Junimo Note)
    public static final DeferredItem<Item> JUNIMO_NOTE = ITEMS.register("junimo_note",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.JUNIMO_NOTE.get(), "stardewcraft.type.special", -1, new Item.Properties().stacksTo(1)));

    // ---- Junimo 专用持有物 (不进创造物品栏) ----
    /** SDV: Junimo holdingBundle 时头上的彩色 bundle 包裹 (Characters/Junimo.png 0,96 16×13) */
    public static final DeferredItem<Item> JUNIMO_BUNDLE = ITEMS.register("junimo_bundle",
            () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(1)));
    /** SDV: Junimo holdingStar 时头上的金色星星 (Characters/Junimo.png 0,109 16×19) */
    public static final DeferredItem<Item> JUNIMO_STAR = ITEMS.register("junimo_star",
            () -> new SimpleStardewItem("stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(1)));

    // ── 加工台 (Workbenches) ──────────────────────────────────────────────
    public static final DeferredItem<Item> TEMPLATE_WORKBENCH = ITEMS.register("template_workbench",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.TEMPLATE_WORKBENCH.get(),
                    "stardewcraft.type.utility", 500, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> WOOD_WORKBENCH = ITEMS.register("wood_workbench",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.WOOD_WORKBENCH.get(),
                    "stardewcraft.type.utility", 500, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> STONE_WORKBENCH = ITEMS.register("stone_workbench",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.STONE_WORKBENCH.get(),
                    "stardewcraft.type.utility", 500, new Item.Properties().stacksTo(999)));

    // ── 祝尼魔温室符文 (Junimo Greenhouse Rune) ──────────────────────────
    public static final DeferredItem<Item> JUNIMO_GREENHOUSE_RUNE = ITEMS.register("junimo_greenhouse_rune",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.JUNIMO_GREENHOUSE_RUNE.get(),
                    "stardewcraft.type.magic", -1, new Item.Properties().stacksTo(1)));

    // ── 传送魔杖 (Warp Wand) ──────────────────────────
    public static final DeferredItem<Item> WARP_WAND = ITEMS.register("warp_wand",
            () -> new com.stardew.craft.item.tool.WarpWandItem(new Item.Properties().stacksTo(1)));

    // ── 法师魔法建筑 ──
    public static final DeferredItem<Item> JUNIMO_HUT = ITEMS.register("junimo_hut",
            () -> new WizardBuildingItem(ModBlocks.JUNIMO_HUT.get(), WizardBuildingItem.Kind.JUNIMO_HUT,
                    new Item.Properties().stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> EARTH_OBELISK = ITEMS.register("earth_obelisk",
            () -> new WizardBuildingItem(ModBlocks.EARTH_OBELISK.get(), WizardBuildingItem.Kind.EARTH_OBELISK,
                    new Item.Properties().stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> WATER_OBELISK = ITEMS.register("water_obelisk",
            () -> new WizardBuildingItem(ModBlocks.WATER_OBELISK.get(), WizardBuildingItem.Kind.WATER_OBELISK,
                    new Item.Properties().stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> DESERT_OBELISK = ITEMS.register("desert_obelisk",
            () -> new WizardBuildingItem(ModBlocks.DESERT_OBELISK.get(), WizardBuildingItem.Kind.DESERT_OBELISK,
                    new Item.Properties().stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> ISLAND_OBELISK = ITEMS.register("island_obelisk",
            () -> new WizardBuildingItem(ModBlocks.ISLAND_OBELISK.get(), WizardBuildingItem.Kind.ISLAND_OBELISK,
                    new Item.Properties().stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> GOLD_CLOCK = ITEMS.register("gold_clock",
            () -> new WizardBuildingItem(ModBlocks.GOLD_CLOCK.get(), WizardBuildingItem.Kind.GOLD_CLOCK,
                    new Item.Properties().stacksTo(1).fireResistant()));

    private static DeferredItem<Item> registerCasinoFirework(String id, int color) {
        return ITEMS.register(id, () -> new CasinoFireworkItem(
                new Item.Properties().stacksTo(64),
                        new com.stardew.craft.port.net.minecraft.world.item.component.Fireworks(
                                1,
                                java.util.List.of(new com.stardew.craft.port.net.minecraft.world.item.component.FireworkExplosion(
                                        com.stardew.craft.port.net.minecraft.world.item.component.FireworkExplosion.Shape.SMALL_BALL,
                                        new it.unimi.dsi.fastutil.ints.IntArrayList(new int[]{color}),
                                        new it.unimi.dsi.fastutil.ints.IntArrayList(),
                                        false,
                                        false)))));
    }

    // ── 装饰：农场常用 (Farm Common Decor) ──────────────────────────
    public static final DeferredItem<Item> STANDING_HOE = ITEMS.register("standing_hoe",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.STANDING_HOE.get(),
                    "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> EMPTY_TERRACOTTA_POT = ITEMS.register("empty_terracotta_pot",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.EMPTY_TERRACOTTA_POT.get(),
                    "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> RESERVOIR = ITEMS.register("reservoir",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.RESERVOIR.get(),
                    "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));
    public static final DeferredItem<Item> LONG_POTTED_PLANT = ITEMS.register("long_potted_plant",
            () -> new StardewBlockItem(com.stardew.craft.block.ModBlocks.LONG_POTTED_PLANT.get(),
                    "stardewcraft.type.furniture", -1, new Item.Properties().stacksTo(999)));

    private static java.util.Map<String, DeferredItem<Item>> registerLegacyFlavoredDrinks() {
        java.util.LinkedHashMap<String, DeferredItem<Item>> items = new java.util.LinkedHashMap<>();
        for (String source : java.util.List.of(
                "ancient_fruit", "blueberry", "cranberry", "crystal_fruit", "grape",
                "hot_pepper", "melon", "powder_melon", "rhubarb", "starfruit", "strawberry"
        )) {
            registerLegacyFlavoredDrink(items, source, PreserveType.WINE);
        }
        for (String source : java.util.List.of(
                "amaranth", "artichoke", "beet", "bok_choy", "broccoli", "carrot",
                "cauliflower", "corn", "eggplant", "garlic", "green_bean", "kale",
                "parsnip", "potato", "pumpkin", "radish", "red_cabbage",
                "summer_squash", "tomato", "yam"
        )) {
            registerLegacyFlavoredDrink(items, source, PreserveType.JUICE);
        }
        return java.util.Collections.unmodifiableMap(items);
    }

    private static void registerLegacyFlavoredDrink(
            java.util.Map<String, DeferredItem<Item>> items,
            String source,
            PreserveType type
    ) {
        String suffix = type == PreserveType.WINE ? "_wine" : "_juice";
        String legacyId = source + suffix;
        items.put(legacyId, ITEMS.register(legacyId,
                () -> new FlavoredArtisanDrinkItem(
                        type,
                        new net.minecraft.resources.ResourceLocation(StardewCraft.MODID, source),
                        new Item.Properties().stacksTo(999))));
    }

    private static DeferredItem<Item> registerHat(String itemId, String vanillaId) {
        return ITEMS.register(itemId,
                () -> new com.stardew.craft.item.cosmetic.StardewHatItem(vanillaId, -1,
                        new net.minecraft.resources.ResourceLocation(
                                StardewCraft.MODID, "native_models/entity/hat/" + itemId + ".json"),
                        new Item.Properties().stacksTo(1)));
    }
}
