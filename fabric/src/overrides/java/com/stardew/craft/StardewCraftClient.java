// Upstream-SHA256: adc6d0366ee6a786dff2ea68c68c25c368c6942c081822cd2f6a4240ee74a41d
package com.stardew.craft;

import com.stardew.craft.block.mine.MineObjectTint;
import com.stardew.craft.client.model.terrain.TerrainSeasonTextures;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.SpecificBaitItem;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.client.ModItemProperties;
import com.stardew.craft.client.ModRenderLayers;
import com.stardew.craft.client.render.TVScreenOverlayRenderer;
import com.stardew.craft.client.renderer.SprinklerOverlayRenderer;
import com.stardew.craft.client.DebugKeybindsTick;
import com.stardew.craft.client.renderer.entity.SofaSeatEntityRenderer;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.utility.CushionBlock;
import com.stardew.craft.block.utility.OfficeChair2Block;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.OfficeChair2TopRenderBlock;
import com.stardew.craft.block.utility.OfficeStoolBlock;
import com.stardew.craft.block.utility.OfficeStoolTopRenderBlock;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.block.mine.MineObjectTint;
import com.stardew.craft.block.utility.WoodenChestColorPalette;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Item;
import net.fabricmc.api.EnvType;
import com.stardew.craft.platform.fabric.event.IEventBus;
import com.stardew.craft.platform.fabric.event.SubscribeEvent;
import com.stardew.craft.platform.fabric.event.EventBusSubscriber;
import com.stardew.craft.platform.fabric.lifecycle.FMLClientSetupEvent;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import com.stardew.craft.platform.fabric.client.event.EntityRenderersEvent;
import com.stardew.craft.platform.fabric.client.event.RegisterColorHandlersEvent;

import java.util.List;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@net.fabricmc.api.Environment(EnvType.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = StardewCraft.MODID, value = EnvType.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class StardewCraftClient {
    private static final int STARDEW_GRASS_SPRING = 0xB7E36A;
    private static final int STARDEW_GRASS_SUMMER = 0x6CCF43;
    private static final int STARDEW_GRASS_FALL = 0xD8A53A;
    private static final int STARDEW_GRASS_WINTER = 0xC7DBEC;
    private static final int STARDEW_LEAF_WINTER = 0xEDF7FF;

    public StardewCraftClient(IEventBus modEventBus) {
        fuzs.forgeconfigapiport.fabric.api.neoforge.v4.client.ConfigScreenFactoryRegistry.INSTANCE.register(
                StardewCraft.MODID, (modId, parent) -> new com.stardew.craft.client.gui.StardewSettingsScreen(parent));
        FabricEvents.GAME.register(com.stardew.craft.client.ModClientEvents.class);
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("appleskin")) {
            com.stardew.craft.platform.fabric.client.compat.FabricAppleSkinEvents.install(
                com.stardew.craft.compat.AppleSkinCompat::onAppleSkinSaturationOverlay,
                com.stardew.craft.compat.AppleSkinCompat::onAppleSkinExhaustionOverlay,
                com.stardew.craft.compat.AppleSkinCompat::onAppleSkinHungerRestoredOverlay,
                com.stardew.craft.compat.AppleSkinCompat::onAppleSkinHealthRestoredOverlay);
        }
        // Weapon shader registration — client only (moved from StardewCraft main class)
    FabricEvents.GAME.register(TVScreenOverlayRenderer.class);
    FabricEvents.GAME.register(SprinklerOverlayRenderer.class);
    if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
        FabricEvents.GAME.register(DebugKeybindsTick.class);
    }
    }

    private static int retroChairTint(int finish) {
        return upholsteryTint(finish == 0 ? com.stardew.craft.item.UpholsteredSeatItem.BURNT_ORANGE + 1 : finish);
    }

    private static int junimoChairTint(int finish) {
        return upholsteryTint(finish == 0 ? com.stardew.craft.item.UpholsteredSeatItem.GREEN + 1 : finish);
    }

    private static int wizardChairTint(int finish) {
        return finish == 0 ? 0xFF97643F : upholsteryTint(finish);
    }

    // Four lacquer colors per scheme, rotated so the first puzzle piece carries the selected swatch.
    private static final int[][] PUZZLE_SCHEMES = {
            {10, 7, 1, 5}, {3, 8, 15, 4}, {12, 6, 14, 2},
            {11, 19, 9, 16}, {0, 13, 18, 20, 17}
    };

    private static int puzzleTableTint(int finish, int layer) {
        if (finish == 0 || layer < 1 || layer > 4) return -1;
        for (int[] scheme : PUZZLE_SCHEMES) {
            for (int i = 0; i < scheme.length; i++) {
                if (scheme[i] == finish - 1) {
                    return upholsteryTint(1 + scheme[(i + layer - 1) % scheme.length]);
                }
            }
        }
        return -1;
    }

    private static int paintedLensTint(int finish, int layer) {
        return layer == 1 && finish > 0 ? upholsteryTint(finish) : -1;
    }

    private static int kilnBrickTint(int finish, int layer, int natural) {
        if (layer != 1) return -1;
        return finish == 0 ? natural : upholsteryTint(finish);
    }

    private static int upholsteryTint(int finish) {
        return finish == 0 ? -1 : 0xFF000000 | com.stardew.craft.block.utility.WoodenChestColorPalette.tintRgbAt(
                finish - 1, com.stardew.craft.block.utility.WoodenChestColorPalette.TintMaterial.DINING_CHAIR);
    }

    @SubscribeEvent
    @SuppressWarnings({ "deprecation", "null" })
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        StardewCraft.LOGGER.info("HELLO FROM CLIENT SETUP");
        StardewCraft.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());

        event.enqueueWork(() -> {
            ModRenderLayers.registerCutout(List.of(
                ModBlocks.MANHOLE.get(),
                ModBlocks.BEE_HOUSE.get(),
                ModBlocks.PRESERVES_JAR.get(),
                ModBlocks.WILD_WEEDS.get(),
                ModBlocks.PASTURE_GRASS.get(),
                ModBlocks.BLUE_PASTURE_GRASS.get(),
                ModBlocks.MAILBOX.get(),
                ModBlocks.CHERRY_SAPLING.get(),
                ModBlocks.APRICOT_SAPLING.get(),
                ModBlocks.ORANGE_SAPLING.get(),
                ModBlocks.PEACH_SAPLING.get(),
                ModBlocks.POMEGRANATE_SAPLING.get(),
                ModBlocks.APPLE_SAPLING.get(),
                ModBlocks.BANANA_SAPLING.get(),
                ModBlocks.MANGO_SAPLING.get(),
                ModBlocks.TEA_BUSH.get(),
                ModBlocks.EGG_FESTIVAL_EGG.get(),
                ModBlocks.EGG_FESTIVAL_STALL.get(),
                ModBlocks.LUAU_FESTIVAL_STALL.get(),
                ModBlocks.WATER_LANTERN.get(),
                ModBlocks.NIGHT_MARKET_FLOATING_LAMP.get(),
                // Forage blocks (cross model, cutout render)
                ModBlocks.FORAGE_WILD_HORSERADISH.get(),
                ModBlocks.FORAGE_DAFFODIL.get(),
                ModBlocks.FORAGE_LEEK.get(),
                ModBlocks.FORAGE_DANDELION.get(),
                ModBlocks.FORAGE_SPRING_ONION.get(),
                ModBlocks.FORAGE_SPICE_BERRY.get(),
                ModBlocks.FORAGE_SWEET_PEA.get(),
                ModBlocks.FORAGE_GRAPE.get(),
                ModBlocks.FORAGE_FIDDLEHEAD_FERN.get(),
                ModBlocks.FORAGE_WILD_PLUM.get(),
                ModBlocks.FORAGE_HAZELNUT.get(),
                ModBlocks.FORAGE_BLACKBERRY.get(),
                ModBlocks.FORAGE_WINTER_ROOT.get(),
                ModBlocks.FORAGE_CRYSTAL_FRUIT.get(),
                ModBlocks.FORAGE_SNOW_YAM.get(),
                ModBlocks.FORAGE_CROCUS.get(),
                ModBlocks.FORAGE_HOLLY.get(),
                ModBlocks.FORAGE_CAVE_CARROT.get(),
                ModBlocks.FORAGE_NAUTILUS_SHELL.get(),
                ModBlocks.FORAGE_CORAL.get(),
                ModBlocks.FORAGE_RAINBOW_SHELL.get(),
                ModBlocks.FORAGE_SEA_URCHIN.get(),
                ModBlocks.FORAGE_MUSSEL.get(),
                ModBlocks.FORAGE_COCKLE.get(),
                ModBlocks.FORAGE_OYSTER.get(),
                ModBlocks.FORAGE_SEAWEED.get(),
                ModBlocks.FORAGE_COCONUT.get(),
                ModBlocks.FORAGE_CACTUS_FRUIT.get(),
                ModBlocks.FORAGE_COMMON_MUSHROOM.get(),
                ModBlocks.FORAGE_RED_MUSHROOM.get(),
                ModBlocks.FORAGE_PURPLE_MUSHROOM.get(),
                ModBlocks.FORAGE_MOREL.get(),
                ModBlocks.FORAGE_CHANTERELLE.get(),
                ModBlocks.FORAGE_MAGMA_CAP.get(),
                // Farm Cave fruit forage (Fruit Bats)
                ModBlocks.FORAGE_SALMONBERRY.get(),
                ModBlocks.FORAGE_APPLE.get(),
                ModBlocks.FORAGE_APRICOT.get(),
                ModBlocks.FORAGE_ORANGE.get(),
                ModBlocks.FORAGE_PEACH.get(),
                ModBlocks.FORAGE_POMEGRANATE.get(),
                ModBlocks.FORAGE_MANGO.get(),
                ModBlocks.OAK_ROOT.get(),
                ModBlocks.OAK_BRANCH.get(),
                ModBlocks.MAPLE_ROOT.get(),
                ModBlocks.MAPLE_BRANCH.get(),
                ModBlocks.PINE_ROOT.get(),
                ModBlocks.PINE_BRANCH.get(),
                ModBlocks.MAHOGANY_ROOT.get(),
                ModBlocks.MAHOGANY_BRANCH.get(),
                ModBlocks.MYSTIC_TREE_ROOT.get(),
                ModBlocks.MYSTIC_TREE_BRANCH.get(),
                ModBlocks.QUARTZ.get(),
                ModBlocks.EARTH_CRYSTAL.get(),
                ModBlocks.FROZEN_TEAR.get(),
                ModBlocks.FIRE_QUARTZ.get(),
                ModBlocks.WILD_OAK_SAPLING0.get(),
                ModBlocks.WILD_OAK_SAPLING1.get(),
                ModBlocks.WILD_MAPLE_SAPLING0.get(),
                ModBlocks.WILD_MAPLE_SAPLING1.get(),
                ModBlocks.WILD_PINE_SAPLING0.get(),
                ModBlocks.WILD_PINE_SAPLING1.get(),
                ModBlocks.WILD_MAHOGANY_SAPLING0.get(),
                ModBlocks.WILD_MAHOGANY_SAPLING1.get(),
                ModBlocks.WILD_MYSTIC_TREE_SAPLING0.get(),
                ModBlocks.WILD_MYSTIC_TREE_SAPLING1.get(),
                ModBlocks.AMARANTH_CROP.get(),
                ModBlocks.ANCIENT_FRUIT_CROP.get(),
                ModBlocks.ARTICHOKE_CROP.get(),
                ModBlocks.BEET_CROP.get(),
                ModBlocks.BLUE_JAZZ_CROP.get(),
                ModBlocks.BLUEBERRY_CROP.get(),
                ModBlocks.BOK_CHOY_CROP.get(),
                ModBlocks.BROCCOLI_CROP.get(),
                ModBlocks.CARROT_CROP.get(),
                ModBlocks.CAULIFLOWER_CROP.get(),
                ModBlocks.COFFEE_BEAN_CROP.get(),
                ModBlocks.CORN_CROP.get(),
                ModBlocks.CRANBERRY_CROP.get(),
                ModBlocks.EGGPLANT_CROP.get(),
                ModBlocks.FAIRY_ROSE_CROP.get(),
                ModBlocks.GARLIC_CROP.get(),
                ModBlocks.GRAPE_CROP.get(),
                ModBlocks.GREEN_BEAN_CROP.get(),
                ModBlocks.HOPS_CROP.get(),
                ModBlocks.HOT_PEPPER_CROP.get(),
                ModBlocks.KALE_CROP.get(),
                ModBlocks.MELON_CROP.get(),
                ModBlocks.PARSNIP_CROP.get(),
                ModBlocks.POPPY_CROP.get(),
                ModBlocks.POTATO_CROP.get(),
                ModBlocks.POWDER_MELON_CROP.get(),
                ModBlocks.PUMPKIN_CROP.get(),
                ModBlocks.RADISH_CROP.get(),
                ModBlocks.RED_CABBAGE_CROP.get(),
                ModBlocks.RHUBARB_CROP.get(),
                ModBlocks.RICE_CROP.get(),
                ModBlocks.STARFRUIT_CROP.get(),
                ModBlocks.STRAWBERRY_CROP.get(),
                ModBlocks.SUMMER_SPANGLE_CROP.get(),
                ModBlocks.SUMMER_SQUASH_CROP.get(),
                ModBlocks.SUNFLOWER_CROP.get(),
                ModBlocks.TOMATO_CROP.get(),
                ModBlocks.TULIP_CROP.get(),
                ModBlocks.WHEAT_CROP.get(),
                ModBlocks.YAM_CROP.get(),
                ModBlocks.SPRING_WILD_SEED_CROP.get(),
                ModBlocks.SUMMER_WILD_SEED_CROP.get(),
                ModBlocks.FALL_WILD_SEED_CROP.get(),
                ModBlocks.WINTER_WILD_SEED_CROP.get(),
                ModBlocks.FIBER_CROP.get(),
                ModBlocks.DEAD_CROP.get(),
                ModBlocks.WALL_HANGING_SMALL_A.get(),
                ModBlocks.WALL_NOTICE_BOARD_SMALL.get(),
                ModBlocks.WALL_HANGING_SMALL_B.get(),
                ModBlocks.WALL_BULLETIN_NOTES.get(),
                ModBlocks.WALL_HANGING_STRIP.get(),
                ModBlocks.WALL_SWITCH_PANEL.get(),
                ModBlocks.WALL_HANGING_TRIPTYCH.get(),
                ModBlocks.WALL_HANGING_ORNAMENT.get(),
                ModBlocks.WALL_NOTICE_BOARD_MEDIUM.get(),
                ModBlocks.WALL_FRAME_WIDE.get(),
                ModBlocks.WALL_FRAME_DOUBLE.get(),
                ModBlocks.WALL_STICKY_NOTES.get(),
                ModBlocks.WALL_POSTER_GAMEPAD.get(),
                ModBlocks.WALL_POSTER_DOLPHIN.get(),
                ModBlocks.WALL_POSTER_GAME_CHARACTER.get(),
                ModBlocks.WALL_OUTLET.get(),
                ModBlocks.WALL_PHOTO_WHITE_HALL.get(),
                ModBlocks.MOUNTED_TROUT.get(),
                ModBlocks.SQUID_KID_PAINTING.get(),
                ModBlocks.QUEEN_OF_THE_GEM_SEA.get(),
                ModBlocks.BLUE_CITY.get(),
                ModBlocks.RED_EAGLE.get(),
                ModBlocks.PORTRAIT_OF_A_MERMAID.get(),
                ModBlocks.SOLAR_KINGDOM.get(),
                ModBlocks.CLOUDS.get(),
                ModBlocks.THOUSAND_YEARS_FROM_NOW.get(),
                ModBlocks.THREE_TREES.get(),
                ModBlocks.THE_SERPENT.get(),
                ModBlocks.TROPICAL_FISH_173.get(),
                ModBlocks.LAND_OF_CLAY.get(),
                ModBlocks.SHOP_WINDOW_1.get(),
                ModBlocks.SHOP_WINDOW_2.get(),
                ModBlocks.BONSAI_1.get(),
                ModBlocks.BONSAI_2.get(),
                ModBlocks.BONSAI_3.get(),
                ModBlocks.BONSAI_4.get(),
                ModBlocks.BONSAI_5_WALL.get(),
                ModBlocks.BONSAI_BUSH.get(),
                ModBlocks.COMPUTER.get(),
                ModBlocks.SAILBOAT.get(),
                ModBlocks.DRESSER_1.get(),
                ModBlocks.DRESSER_2.get(),
                ModBlocks.DRESSER_3.get(),
                ModBlocks.REDWOOD_WARDROBE.get(),
                ModBlocks.WALNUT_WARDROBE.get(),
                ModBlocks.OAK_WARDROBE.get(),
                ModBlocks.OAK_BEDSIDE_CABINET.get(),
                ModBlocks.OAK_DRESSER.get(),
                ModBlocks.REDWOOD_BEDSIDE_CABINET.get(),
                ModBlocks.REDWOOD_DRESSER.get(),
                ModBlocks.WALNUT_BEDSIDE_CABINET.get(),
                ModBlocks.WALNUT_DRESSER.get(),
                ModBlocks.POTTED_PLANT_1.get(),
                ModBlocks.POTTED_PLANT_2.get(),
                ModBlocks.POTTED_PLANT_3.get(),
                ModBlocks.POTTED_PLANT_4.get(),
                ModBlocks.POTTED_PLANT_5.get(),
                ModBlocks.POTTED_PLANT_6.get(),
                ModBlocks.RADIO.get(),
                ModBlocks.BOOK_STACK_1.get(),
                ModBlocks.BOOK_STACK_2.get(),
                ModBlocks.BOOK_STACK_3.get(),
                ModBlocks.BOOKSHELF_WALL.get(),
                ModBlocks.SOFA.get(),
                ModBlocks.STOOL.get(),
                ModBlocks.IRON_STOOL.get(),
                ModBlocks.DINING_CHAIR_WOOD.get(),
                ModBlocks.DINING_CHAIR_IRON.get(),
                ModBlocks.CHAIR_1.get(),
                ModBlocks.CHAIR_2.get(),
                ModBlocks.CHAIR_3.get(),
                ModBlocks.WALNUT_CHAIR.get(),
                ModBlocks.MAHOGANY_CHAIR.get(),
                ModBlocks.COUNTRY_CHAIR.get(), ModBlocks.KING_CHAIR.get(), ModBlocks.METAL_CHAIR.get(), ModBlocks.CUTE_CHAIR.get(), ModBlocks.GROOVY_CHAIR.get(), ModBlocks.WINTER_CHAIR.get(),
                ModBlocks.BREAKFAST_CHAIR.get(),
                ModBlocks.CARVED_DINING_CHAIR.get(), ModBlocks.PLUSH_SEAT.get(),
                ModBlocks.DARK_THRONE.get(),
                ModBlocks.CUSHION.get(),
                ModBlocks.OFFICE_STOOL.get(),
                ModBlocks.OFFICE_CHAIR_2.get(),
                ModBlocks.LIGHT_1.get(),
                ModBlocks.LIGHT_2.get(),
                ModBlocks.LIGHT_3.get(),
                ModBlocks.LIGHT_4.get(),
                ModBlocks.LIGHT_5.get(),
                ModBlocks.LIGHT_6.get(),
                ModBlocks.LIGHT_7.get(),
                ModBlocks.LIGHT_8.get(),
                ModBlocks.LIGHT_9.get(),
                ModBlocks.OAK_TABLE.get(),
                ModBlocks.SPRUCE_TABLE.get(),
                ModBlocks.BIRCH_TABLE.get(),
                ModBlocks.OAK_ROUND_TABLE.get(),
                ModBlocks.ARCADE_MACHINE.get(),
                ModBlocks.WALL_PHOTO_FRAME.get(),
                ModBlocks.WALL_BONE_DECOR.get(),
                ModBlocks.KITCHEN_COUNTER.get(),
                ModBlocks.TABLEWARE_PINK.get(),
                ModBlocks.TABLEWARE_BLUE.get(),
                ModBlocks.WALL_KITCHEN_CABINET.get(),
                ModBlocks.JOJA_VENDING_MACHINE.get(),
                ModBlocks.WHITE_TEACUP.get(),
                ModBlocks.POOL_TABLE.get(),
                ModBlocks.GLOBE.get(),
                ModBlocks.TELESCOPE.get(),
                ModBlocks.BEAR_FIGURINE.get(),
                ModBlocks.FISH_SHOP_COUNTER.get(),
                ModBlocks.SUPERMARKET_SHELF_1.get(),
                ModBlocks.SUPERMARKET_SHELF_2.get(),
                ModBlocks.SUPERMARKET_CART.get(),
                ModBlocks.SHOPPING_BASKET.get(),
                ModBlocks.SUPERMARKET_FREEZER.get(),
                ModBlocks.HOSPITAL_COUNTER.get(),
                ModBlocks.STRAWBERRY_DECAL.get(),
                ModBlocks.NIGHT_SKY_DECAL_1.get(), ModBlocks.NIGHT_SKY_DECAL_2.get(), ModBlocks.NIGHT_SKY_DECAL_3.get(),
                ModBlocks.PIRATE_FLAG.get(),
                ModBlocks.HOSPITAL_POSTER_1.get(),
                ModBlocks.HOSPITAL_POSTER_2.get(),
                ModBlocks.HOSPITAL_POSTER_3.get(),
                ModBlocks.HOSPITAL_POSTER_4.get(),
                ModBlocks.HOSPITAL_POSTER_5.get(),
                ModBlocks.ELECTRIC_PIANO.get(),
                ModBlocks.WIZARD_CAULDRON.get(),
                ModBlocks.GUITAR.get(),
                ModBlocks.MICROWAVE.get(),
                ModBlocks.DRUM_SET.get(),
                ModBlocks.WINE_CABINET_1.get(),
                ModBlocks.WINE_CABINET_2.get(),
                ModBlocks.WINE_CABINET_3.get(),
                ModBlocks.ALEX_POSTER_1.get(),
                ModBlocks.ALEX_POSTER_2.get(),
                ModBlocks.ALEX_POSTER_3.get(),
                ModBlocks.LEAH_POSTER_1.get(),
                ModBlocks.LEAH_POSTER_2.get(),
                ModBlocks.LEAH_POSTER_3.get(),
                ModBlocks.PERIODIC_TABLE.get(),
                ModBlocks.MICROSCOPE.get(),
                ModBlocks.TRAIN_PHOTO.get(),
                ModBlocks.WALL_PHOTO_1.get(),
                ModBlocks.PAPER_CHECKLIST.get(),
                ModBlocks.SINE_WAVE_POSTER.get(),
                ModBlocks.SCATTERED_PAPERS.get(),
                ModBlocks.SEBASTIAN_POSTER_1.get(),
                ModBlocks.SEBASTIAN_POSTER_2.get(),
                ModBlocks.SEBASTIAN_POSTER_3.get(),
                ModBlocks.BOARD_GAME.get(),
                ModBlocks.WALL_ADVENTURER_MAP.get(),
                ModBlocks.WALL_BUOY.get(),
                ModBlocks.WALL_FISH_SIGN.get(),
                ModBlocks.WALL_ISLAND_MAP.get(),
                ModBlocks.BEAR_SKIN_RUG.get(),
                ModBlocks.LEANING_SWORD.get(),
                ModBlocks.LEAH_SCULPTURE.get(),
                ModBlocks.EASEL.get(),
                ModBlocks.PASTEL_BANNER.get(),
                ModBlocks.FLOWER_BASKET.get(),
                ModBlocks.FLOWER_CLUSTER.get(),
                ModBlocks.SEASONAL_DECOR.get(),
                ModBlocks.SQUID_FEST_PROMO_POSTER.get(),
                ModBlocks.SQUID_FEST_REQUIREMENT_POSTER.get(),
                ModBlocks.PLUSH_BUNNY.get(),
                ModBlocks.LAWN_FLAMINGO.get(),
                ModBlocks.HOLIDAY_RIBBON_POST.get(),
                ModBlocks.BLUE_BEAR_PLUSHIE.get(),
                ModBlocks.SAFE_BOX.get(),
                ModBlocks.BROKEN_SAFE_BOX.get(),
                ModBlocks.LOOM_MACHINE.get(),
                ModBlocks.BOILER_DECOR.get(),
                ModBlocks.BROKEN_BOILER.get(),
                ModBlocks.YARN_CABINET.get(),
                ModBlocks.BROKEN_CHAIR.get(),
                ModBlocks.COAL_BASKET.get(),
                ModBlocks.FURNITURE_CATALOGUE.get(),
                ModBlocks.STANDING_HOE.get(),
                ModBlocks.EMPTY_TERRACOTTA_POT.get(),
                ModBlocks.RESERVOIR.get(),
                ModBlocks.LONG_POTTED_PLANT.get(),
                ModBlocks.FAIR_WHEEL.get(),
                ModBlocks.FAIR_GRAVE_STONE.get(),
                ModBlocks.FAIR_GRILL.get(),
                ModBlocks.STATUE_OF_BLESSINGS.get(),
                ModBlocks.STATUE_OF_DWARF_KING.get()
            ));

            ModRenderLayers.registerCutoutMipped(List.of(
                ModBlocks.BLOSSOM_LEAVES.get(),
                ModBlocks.SEASONAL_BLOSSOM_LEAVES.get(),
                ModBlocks.FINE_LEAVES.get(),
                ModBlocks.POINTED_LEAVES.get(),
                ModBlocks.FOREST_LEAVES.get(),
                ModBlocks.BROADLEAF_LEAVES.get(),
                ModBlocks.OAK_LEAVES.get(),
                ModBlocks.OAK_LEAVES_QUESTION.get(),
                ModBlocks.MAPLE_LEAVES.get(),
                ModBlocks.PINE_LEAVES.get(),
                ModBlocks.MAHOGANY_LEAVES.get(),
                ModBlocks.MYSTIC_TREE_LEAVES.get()
            ));

            registerNegativeVolumeModels();
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
                ModBlocks.FISH_POND_WATER.get(),
                net.minecraft.client.renderer.RenderType.translucent()
            );
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putFluid(
                com.stardew.craft.fluid.ModFluids.FISH_POND_WATER.get(),
                net.minecraft.client.renderer.RenderType.translucent()
            );
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putFluid(
                com.stardew.craft.fluid.ModFluids.FLOWING_FISH_POND_WATER.get(),
                net.minecraft.client.renderer.RenderType.translucent()
            );

            ModItemProperties.register();
        });
    }

    private static void registerNegativeVolumeModels() {
        List<net.minecraft.world.level.block.Block> blocks = new java.util.ArrayList<>(List.of(
            ModBlocks.OIL_MAKER.get(),
            ModBlocks.MUSEUM_EXHIBIT_STAND.get(),
            ModBlocks.TABLE_LANTERN.get(),
            ModBlocks.JUKEBOX.get(),
            ModBlocks.BEAKER.get(),
            ModBlocks.FISH_SHOP_COUNTER.get(),
            ModBlocks.DRESSER_1.get(),
            ModBlocks.DRESSER_2.get(),
            ModBlocks.DRESSER_3.get(),
            ModBlocks.REDWOOD_WARDROBE.get(),
            ModBlocks.WALNUT_WARDROBE.get(),
            ModBlocks.OAK_WARDROBE.get(),
            ModBlocks.OAK_BEDSIDE_CABINET.get(),
            ModBlocks.OAK_DRESSER.get(),
            ModBlocks.REDWOOD_BEDSIDE_CABINET.get(),
            ModBlocks.REDWOOD_DRESSER.get(),
            ModBlocks.WALNUT_BEDSIDE_CABINET.get(),
            ModBlocks.WALNUT_DRESSER.get(),
            ModBlocks.LIGHTNING_ROD.get(),
            ModBlocks.WINTER_STAR_LARGE_RED_CANDY_CANE.get(),
            ModBlocks.WINTER_STAR_LARGE_GREEN_CANDY_CANE.get(),
            ModBlocks.WINTER_STAR_MIXED_CANDY_CANES.get(),
            ModBlocks.WINTER_STAR_RED_CANDY_CANES.get(),
            ModBlocks.WINTER_STAR_GREEN_CANDY_CANES.get(),
            ModBlocks.WINTER_STAR_PURPLE_GIFT_BOX.get(),
            ModBlocks.WINTER_STAR_RED_GIFT_BOX.get(),
            ModBlocks.WINTER_STAR_GREEN_GIFT_BOX.get(),
            ModBlocks.WINTER_STAR_BLUE_GIFT_BOX.get()
        ));
        ModBlocks.PLACED_COOKING_FOODS.values().forEach(block -> blocks.add(block.get()));
        blocks.forEach(block -> net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
            block,
            net.minecraft.client.renderer.RenderType.translucent()
        ));
    }

    @SuppressWarnings("null")
    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.stardew.craft.blockentity.ModBlockEntities.BIRD_HOUSE.get(),
                context -> new com.stardew.craft.client.BirdHouseRenderer());
        event.registerBlockEntityRenderer(com.stardew.craft.blockentity.ModBlockEntities.BUTTERFLY_HUTCH.get(),
                context -> new com.stardew.craft.client.ButterflyHutchRenderer());
        event.registerEntityRenderer(ModEntities.FALLEN_PREFAB_TREE.get(),
                com.stardew.craft.client.render.FallenPrefabTreeRenderer::new);
        event.registerEntityRenderer(ModEntities.BIRD_SPRING_RIDER_SEAT.get(), com.stardew.craft.client.renderer.entity.BirdSpringRiderSeatEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.DOUBLE_SWING_SEAT.get(), com.stardew.craft.client.renderer.entity.DoubleSwingSeatEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.SOFA_SEAT.get(), SofaSeatEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.COAL_MINECART.get(), com.stardew.craft.client.render.CoalMinecartRenderer::new);
        event.registerEntityRenderer(ModEntities.MINECART_STATION.get(),
                com.stardew.craft.client.render.MinecartStationRenderer::new);
    }

    @SuppressWarnings("null")
    @SubscribeEvent
    static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> upholsteryTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)), ModBlocks.CARPET_4.get(), ModBlocks.CARPET_5.get(), ModBlocks.CARPET_7.get(), ModBlocks.CARPET_14.get(), ModBlocks.CARPET_15.get(), ModBlocks.CARPET_16.get(), ModBlocks.CARPET_17.get(), ModBlocks.CARPET_18.get(), ModBlocks.CARPET_19.get(), ModBlocks.CARPET_20.get(), ModBlocks.WIZARD_STONE_FLOORING.get(), ModBlocks.WOODCUT_RUG.get());
        event.register((state, level, pos, layer) -> cottageRugTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)), ModBlocks.CARPET_2.get());
        ModBlocks.NIGHT_MARKET_PAINTINGS.forEach(painting -> event.register((state, level, pos, layer) ->
                paintedLensTint(state.getValue(com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer), painting.get()));
        event.register((state, level, pos, layer) -> paintedLensTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer), ModBlocks.J_LIGHT.get(), ModBlocks.LIGHT_6.get(), ModBlocks.WALL_CALENDAR.get(), ModBlocks.PORTHOLE.get(), ModBlocks.ORNATE_WINDOW.get(), ModBlocks.TRIANGLE_WINDOW.get(), ModBlocks.CARVED_WINDOW.get(), ModBlocks.METAL_WINDOW.get(), ModBlocks.LARGE_LIGHT_STRING.get(), ModBlocks.DECORATIVE_AXE.get(), ModBlocks.PERIODIC_TABLE.get(), ModBlocks.FIRST_PAINTING.get(), ModBlocks.SMALL_WINDOW.get(), ModBlocks.BOARDED_WINDOW.get(), ModBlocks.CC_SHIP_ANCHOR.get(), ModBlocks.WORLD_MAP.get(), ModBlocks.NEEDLEPOINT_FLOWER.get(), ModBlocks.LITTLE_PHOTOS.get(), ModBlocks.EXOTIC_PALACE.get(), ModBlocks.DESERT_FLAGS.get(), ModBlocks.SUN_DUNES.get(), ModBlocks.MOUNTED_TROUT.get(), ModBlocks.SQUID_KID_PAINTING.get(), ModBlocks.A_NIGHT_ON_ECO_HILL.get(), ModBlocks.JADE_HILLS.get(), ModBlocks.BURNT_OFFERING.get(), ModBlocks.PRIMAL_MOTION.get(), ModBlocks.HIGHWAY_89.get(), ModBlocks.SPIRES.get(), ModBlocks.SUN_44.get(), ModBlocks.SUN_45.get(), ModBlocks.LITTLE_TREE.get(), ModBlocks.THE_MUZZAMAROO.get(), ModBlocks.PATHWAYS.get(), ModBlocks.VANILLA_VILLA.get(), ModBlocks.KITEMASTER_95.get(), ModBlocks.DANCING_GRASS.get(), ModBlocks.VGA_PARADISE.get(), ModBlocks.WALLFLOWER_PAL.get(), ModBlocks.CALICO_FALLS.get(), ModBlocks.SKULL_POSTER.get(), ModBlocks.JOJA_COLA_LIGHT.get(), ModBlocks.BOAT_PAINTING.get(), ModBlocks.VISTA_PAINTING.get(), ModBlocks.WALL_BASKET.get(), ModBlocks.JUNGLE_DECAL_A.get(), ModBlocks.JUNGLE_DECAL_B.get(), ModBlocks.JUNGLE_DECAL_C.get(), ModBlocks.JUNGLE_DECAL_D.get(), ModBlocks.CLOUDS_BANNER.get(), ModBlocks.PASTEL_BANNER.get(), ModBlocks.WINTER_BANNER.get(), ModBlocks.MOONLIGHT_JELLIES_BANNER.get(), ModBlocks.ICY_BANNER.get(), ModBlocks.WALL_FLOWER.get(), ModBlocks.SMALL_WALL_FLOWER.get(), ModBlocks.CEILING_LEAVES_C.get(), ModBlocks.CEILING_LEAVES_D.get(), ModBlocks.CEILING_LEAVES_E.get(), ModBlocks.CEILING_LEAVES_A.get(), ModBlocks.CEILING_LEAVES_B.get(), ModBlocks.PYRAMID_DECAL.get(), ModBlocks.JADE_HILLS_EXTENDED.get(), ModBlocks.PIG_PAINTING.get(), ModBlocks.WITCH_BROOM.get(), ModBlocks.HANGING_FISH.get(), ModBlocks.BLUEBERRIES_PAINTING.get(), ModBlocks.ART_PHOTO.get(), ModBlocks.ART_PHOTO_2.get(), ModBlocks.PIERRE_SIGN.get(), ModBlocks.SAMS_SKATEBOARD.get(), ModBlocks.JOJA_COLA_PAINTING.get(), ModBlocks.MORRIS_PORTRAIT.get(), ModBlocks.JOJA_HQ_PAINTING.get(), ModBlocks.SMALL_ELIXIR_SHELF.get(), ModBlocks.ELIXIR_SHELF.get(), ModBlocks.SMALL_STACKED_ELIXIR_SHELF.get(), ModBlocks.STACKED_ELIXIR_SHELF.get(), ModBlocks.RUNES_PAINTING.get(), ModBlocks.WIZARD_TOWER_PAINTING.get(), ModBlocks.VOID_SWIRLS.get(), ModBlocks.WIZARD_WALL_BOOKSHELF.get(), ModBlocks.WIZARD_GLYPH.get(), ModBlocks.JUNIMO_HUT_PAINTING.get(), ModBlocks.JUNIMO_STARDROP_PAINTING.get(), ModBlocks.JUNIMO_LITTLE_BUDDIES.get(), ModBlocks.JUNIMO_COMMUNITY_CENTER.get(), ModBlocks.JUNIMO_WALL_PLAQUE.get(), ModBlocks.ABIGAIL_PORTRAIT.get(), ModBlocks.EMILY_PORTRAIT.get(), ModBlocks.HALEY_PORTRAIT.get(), ModBlocks.LEAH_PORTRAIT.get(), ModBlocks.MARU_PORTRAIT.get(), ModBlocks.PENNY_PORTRAIT.get(), ModBlocks.ALEX_PORTRAIT.get(), ModBlocks.ELLIOTT_PORTRAIT.get(), ModBlocks.HARVEY_PORTRAIT.get(), ModBlocks.SAM_PORTRAIT.get(), ModBlocks.SEBASTIAN_PORTRAIT.get(), ModBlocks.SHANE_PORTRAIT.get(), ModBlocks.KROBUS_PORTRAIT.get(), ModBlocks.JUNIMO_WALL_STAR.get(), ModBlocks.JUNIMO_BULLETIN_BOARD.get(), ModBlocks.LEAFY_WALL_PANEL.get(), ModBlocks.LIGHT_LEAFY_WALL_PANEL.get(), ModBlocks.DARK_LEAFY_WALL_PANEL.get(), ModBlocks.RETRO_BANNER.get(), ModBlocks.GROOVY_PAINTING.get(), ModBlocks.ABSTRACT_PAINTING.get(), ModBlocks.STARSHIP_PAINTING.get(), ModBlocks.BINARY_PAINTING.get(), ModBlocks.CHECKERS_PAINTING.get(), ModBlocks.UFO_PAINTING.get(), ModBlocks.JOJA_J_PAINTING.get(), ModBlocks.JOJA_COLA_ORNAMENT.get(), ModBlocks.DECORATIVE_WIZARD_DOOR.get(), ModBlocks.DECORATIVE_JUNIMO_DOOR.get(), ModBlocks.DECORATIVE_RETRO_DOOR.get(), ModBlocks.DECORATIVE_DOOR_1.get(), ModBlocks.DECORATIVE_DOOR_2.get(), ModBlocks.DECORATIVE_DOOR_3.get(), ModBlocks.DECORATIVE_DOOR_4.get(), ModBlocks.DECORATIVE_DOOR_5.get(), ModBlocks.DECORATIVE_DOOR_6.get(), ModBlocks.WALL_CLOCK.get(), ModBlocks.DECORATIVE_SHOVEL.get(), ModBlocks.DECORATIVE_JOJA_DOOR.get(), ModBlocks.JOJA_WALL_J.get(), ModBlocks.CEILING_FLAGS.get(), ModBlocks.MONSTER_DANGLERS.get(), ModBlocks.HANGING_SHIELD.get(), ModBlocks.MINERS_CREST.get(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_basic_window"), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_volcano_photo"), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_foliage_print"), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_physics_101"), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_lifesaver"));
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, 0xFFC0ABC0), ModBlocks.JOJA_FIREPLACE.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, 0xFFcfafa4), ModBlocks.WIZARD_FIREPLACE.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, 0xFFE7A48A), ModBlocks.RETRO_FIREPLACE.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, state.getValue(com.stardew.craft.block.decor.DaylightFurnitureBlock.DAYLIGHT) ? 0xFF6AAFFF : 0xFFCCEEFF), ModBlocks.JOJA_LAMP.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, state.getValue(com.stardew.craft.block.decor.DaylightFurnitureBlock.DAYLIGHT) ? 0xFFFF7F4D : 0xFFFFD79C), ModBlocks.JUNIMO_LAMP.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, state.getValue(com.stardew.craft.block.decor.DaylightFurnitureBlock.DAYLIGHT) ? 0xFFD3A46D : 0xFFFFF4C6), ModBlocks.WIZARD_LAMP.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, state.getValue(com.stardew.craft.block.decor.DaylightFurnitureBlock.DAYLIGHT) ? 0xFFFA9B7B : 0xFFFFF6D3), ModBlocks.RETRO_LAMP.get());
        event.register((state, level, pos, layer) -> kilnBrickTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer, 0xFFD4B98F), ModBlocks.JUNIMO_FIREPLACE.get());
        event.register((state, level, pos, layer) -> puzzleTableTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY), layer), ModBlocks.PUZZLE_TABLE.get());
        event.register((state, view, pos, tint) -> tint == 1 ? upholsteryTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)) : -1,
                ModBlocks.LIGHT_5.get(), ModBlocks.FLOOR_LAMP.get(), ModBlocks.BOX_LAMP.get(), ModBlocks.CLASSIC_LAMP.get(), ModBlocks.MODERN_LAMP.get(), ModBlocks.ORNATE_LAMP.get(), ModBlocks.COUNTRY_LAMP.get(), ModBlocks.BOOKSHELF_TALL_1.get(), ModBlocks.INDUSTRIAL_PIPE.get(), ModBlocks.TOPIARY_TREE.get(), ModBlocks.OBSIDIAN_VASE.get(), ModBlocks.SINGING_STONE.get(), ModBlocks.SLOTH_SKELETON_LEFT.get(), ModBlocks.SLOTH_SKELETON_MIDDLE.get(), ModBlocks.SLOTH_SKELETON_RIGHT.get(), ModBlocks.SKELETON_DISPLAY.get(), ModBlocks.JOJA_CRATE.get(), ModBlocks.STACKED_JOJA_CRATES.get(), ModBlocks.JOJA_VAULT.get(), ModBlocks.JOJA_COLA_TEA_TABLE.get(), ModBlocks.LARGE_JOJA_CRATE.get(), ModBlocks.JOJA_SHOPPING_CART.get(), ModBlocks.CASH_REGISTER.get(), ModBlocks.JOJA_COLA_CANS.get(), ModBlocks.JOJA_VENDING_MACHINE.get(), ModBlocks.SCARECROW_5.get(), ModBlocks.SCARECROW_6.get(), ModBlocks.SCARECROW_8.get(), ModBlocks.SCARECROW_9.get(), ModBlocks.SODA_MACHINE.get(), ModBlocks.FRIDGE.get(), ModBlocks.JOJA_COLA_FRIDGE.get(), ModBlocks.CATALOGUE_CAULDRON.get(), ModBlocks.WIZARD_STUDY.get(), ModBlocks.WIZARD_TEA_TABLE.get(), ModBlocks.SMALL_BOOK_STACK.get(), ModBlocks.BOOK_STACK.get(), ModBlocks.LARGE_BOOK_STACK.get(), ModBlocks.SMALL_BOOK_PILE.get(), ModBlocks.BOOK_PILE.get(), ModBlocks.LARGE_BOOK_PILE.get(), ModBlocks.COUPLE_ELIXIRS.get(), ModBlocks.ELIXIR_BUNDLE.get(), ModBlocks.ELIXIR_TABLE.get(), ModBlocks.LONG_ELIXIR_TABLE.get(), ModBlocks.JUNIMO_POT.get(), ModBlocks.SMALL_JUNIMO_POT.get(), ModBlocks.JUNIMO_BAG.get(), ModBlocks.JUNIMO_BUNDLE_DECOR.get(), ModBlocks.JUNIMO_TEA_TABLE.get(), ModBlocks.JUNIMO_PLAQUE.get(), ModBlocks.RETRO_TEA_TABLE.get(), ModBlocks.BIRD_HOUSE.get(), ModBlocks.UPRIGHT_PIANO.get(), ModBlocks.DARK_PIANO.get(), ModBlocks.FOOD_PET_BOWL.get(), ModBlocks.WATER_PET_BOWL.get(), ModBlocks.CAT_TREE.get(), ModBlocks.DOG_HOUSE.get(), ModBlocks.DECORATIVE_HATCH.get(), ModBlocks.IRIDIUM_KROBUS.get(), ModBlocks.WUMBUS_STATUE.get(), ModBlocks.BOBO_STATUE.get(), ModBlocks.BEAR_STATUE.get(), ModBlocks.CHICKEN_DISPLAY.get(), ModBlocks.SMALL_PLANT.get(), ModBlocks.DECORATIVE_BOWL.get(), ModBlocks.BUDGET_TV.get(), ModBlocks.AMBER_LEAF_PLANT.get(), ModBlocks.ORANGE_BUD_PLANT.get(), ModBlocks.WALL_CATALOGUE.get(), ModBlocks.CLOTHESLINE.get(), ModBlocks.DECORATIVE_SWORD.get(), ModBlocks.WINE_TABLE.get(), ModBlocks.SPIRITS_TABLE.get(), ModBlocks.PLASTIC_LAWN_END_TABLE.get(), ModBlocks.WALL_CACTUS.get(), ModBlocks.TREE_COLUMN.get(), ModBlocks.ELEGANT_VASE.get(), ModBlocks.COAT_STAND.get(), ModBlocks.STANDING_GEODE.get(), ModBlocks.CERAMIC_PILLAR.get(), ModBlocks.PILLAR.get(), ModBlocks.BUTTERFLY_HUTCH.get(), ModBlocks.BROCHURE_CABINET.get(), ModBlocks.RADIO.get(), ModBlocks.RETRO_CABINET.get(), ModBlocks.CHINA_CABINET.get(), ModBlocks.ARTIST_BOOKCASE.get(), ModBlocks.MODERN_BOOKCASE.get(), ModBlocks.DARK_BOOKCASE.get(), ModBlocks.SHORT_BOOKCASE.get(), ModBlocks.COFFEE_TABLE.get(), ModBlocks.STONE_SLAB_TABLE.get(), ModBlocks.DARK_TABLE.get(), ModBlocks.LUAU_TABLE.get(), ModBlocks.CANDY_TABLE.get(), ModBlocks.NEOLITHIC_TABLE.get(), ModBlocks.WINTER_TABLE.get(), ModBlocks.WINTER_END_TABLE.get(), ModBlocks.GRANDMOTHER_END_TABLE.get(), ModBlocks.JOJA_TABLE.get(), ModBlocks.JOJA_DRESSER.get(), ModBlocks.LARGE_JUNIMO_HUT.get(), ModBlocks.SMALL_JUNIMO_HUT.get(), ModBlocks.LARGE_WIZARD_BOOKCASE.get(), ModBlocks.WIZARD_BOOKCASE.get(), ModBlocks.SHORT_WIZARD_BOOKCASE.get(), ModBlocks.SMALL_WIZARD_BOOKCASE.get(), ModBlocks.WIZARD_DRESSER.get(), ModBlocks.JUNIMO_BOOKCASE.get(), ModBlocks.JUNIMO_DRESSER.get(), ModBlocks.RETRO_DRESSER.get(), ModBlocks.RETRO_BOOKCASE.get(), ModBlocks.JOJA_BOOKCASE.get(), ModBlocks.JOJA_COFFEE_TABLE.get(), ModBlocks.JOJA_END_TABLE.get(), ModBlocks.WIZARD_TABLE.get(), ModBlocks.WIZARD_END_TABLE.get(), ModBlocks.WIZARD_CATALOGUE.get(), ModBlocks.JUNIMO_TABLE.get(), ModBlocks.JUNIMO_END_TABLE.get(), ModBlocks.RETRO_TABLE.get(), ModBlocks.RETRO_END_TABLE.get(), ModBlocks.DESERT_END_TABLE.get(), ModBlocks.DESERT_TABLE.get(), ModBlocks.LUXURY_TABLE.get(), ModBlocks.PUB_TABLE.get(), ModBlocks.MODERN_END_TABLE.get(), ModBlocks.MODERN_TEA_TABLE.get(), ModBlocks.MODERN_TABLE.get(), ModBlocks.MOON_TABLE.get(), ModBlocks.SUN_TABLE.get(), ModBlocks.BOUNTIFUL_DINING_TABLE.get(), ModBlocks.MODERN_DINING_TABLE.get(), ModBlocks.MAHOGANY_DINING_TABLE.get(), ModBlocks.WINTER_DINING_TABLE.get(), ModBlocks.FESTIVE_DINING_TABLE.get(), ModBlocks.PLASTIC_LAWN_CHAIR.get(), ModBlocks.COUNTRY_CHAIR.get(), ModBlocks.KING_CHAIR.get(), ModBlocks.MAHOGANY_BENCH.get(), ModBlocks.MODERN_BENCH.get(), ModBlocks.WIZARD_COUCH.get(), ModBlocks.DESERT_CHAIR.get(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_tropical_chair"), ModBlocks.CRYSTAL_CHAIR.get(), ModBlocks.METAL_CHAIR.get(), ModBlocks.CUTE_CHAIR.get(), ModBlocks.GROOVY_CHAIR.get(), ModBlocks.WINTER_CHAIR.get(), ModBlocks.BREAKFAST_CHAIR.get(), ModBlocks.DARK_THRONE.get(), ModBlocks.CARVED_DINING_CHAIR.get(), ModBlocks.PLUSH_SEAT.get());
        event.register((state, level, pos, tint) -> tint == 1 ? retroChairTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)) : -1, ModBlocks.RETRO_CHAIR.get());
        event.register((state, level, pos, tint) -> tint == 1 ? junimoChairTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)) : -1, ModBlocks.JUNIMO_CHAIR.get());
        event.register((state, level, pos, tint) -> tint == 1 ? wizardChairTint(state.getValue(
                com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)) : -1, ModBlocks.WIZARD_CHAIR.get());
        event.register((state, level, pos, tint) -> level == null || pos == null ? 0xff3f76e4
                : 0xff000000 | BiomeColors.getAverageWaterColor(level, pos), ModBlocks.TROUT_DERBY_PAVILION.get());
        event.register((state, level, pos, tint) -> com.stardew.craft.block.decor.HarveyPlaneShelfBlock.paint(state),
                ModBlocks.HARVEY_PLANE_SHELF.get());
        var mineObjects = ModBlocks.BLOCKS.getEntries().stream().map(holder -> holder.get())
                .filter(MineObjectTint.class::isInstance).toArray(net.minecraft.world.level.block.Block[]::new);
        event.register((state, level, pos, index) -> pos == null ? 0xffffffff
                : ((MineObjectTint) state.getBlock()).mineColor(state, pos), mineObjects);
        event.register((state, level, pos, tint) -> state.getValue(com.stardew.craft.block.decor.DaylightWindow.NIGHT)
                ? 0xFF536583 : 0xFFFFFFFF, ModBlocks.SHOP_WINDOW_1.get(), ModBlocks.SHOP_WINDOW_2.get());
        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex != 1) return 0xFFFFFFFF;
            if (level != null && pos != null
                    && level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.CookingPlacedFoodBlockEntity food) {
                var stack = food.getStoredFood();
                if (stack.getItem() instanceof com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem drink) {
                    return 0xFF000000 | (drink.getColor(stack) & 0xFFFFFF);
                }
            }
            return state.is(ModBlocks.getPlacedCookingFoodBlock("juice").get()) ? 0xFF0A8F00 : 0xFF7329B5;
        }, ModBlocks.getPlacedCookingFoodBlock("wine").get(), ModBlocks.getPlacedCookingFoodBlock("juice").get());
        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex != 0) {
                return 0xFFFFFFFF;
            }
            return resolveSeasonalGrassColor(level, pos);
        }, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.TALL_GRASS, Blocks.LARGE_FERN,
                ModBlocks.PASTURE_GRASS.get(), ModBlocks.BLUE_PASTURE_GRASS.get());

        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex != 0) {
                return 0xFFFFFFFF;
            }
            return resolveSeasonalLeafColor(state, level, pos);
        },
                Blocks.OAK_LEAVES,
                Blocks.SPRUCE_LEAVES,
                Blocks.BIRCH_LEAVES,
                Blocks.JUNGLE_LEAVES,
                Blocks.ACACIA_LEAVES,
                Blocks.DARK_OAK_LEAVES,
                Blocks.MANGROVE_LEAVES,
                Blocks.AZALEA_LEAVES,
                Blocks.FLOWERING_AZALEA_LEAVES);

        event.register((state, level, pos, tintIndex) -> 0xFFFFFFFF,
                ModBlocks.SMALL_BUSH.get(),
                ModBlocks.BERRY_BUSH.get(),
                ModBlocks.OAK_LEAVES.get(),
                ModBlocks.OAK_LEAVES_QUESTION.get(),
                ModBlocks.MAPLE_LEAVES.get(),
                ModBlocks.PINE_LEAVES.get(),
                ModBlocks.MAHOGANY_LEAVES.get(),
                ModBlocks.MYSTIC_TREE_LEAVES.get());

        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex != 0 || state == null || !state.getValue(BedDecorBlock.DYED)) return 0xFFFFFFFF;
            int index = state.getValue(BedDecorBlock.COLOR);
            return 0xFF000000 | (WoodenChestColorPalette.tintRgbAt(index, WoodenChestColorPalette.TintMaterial.BEDDING) & 0xFFFFFF);
        }, ModBlocks.TROPICAL_SINGLE_BED.get(), ModBlocks.GINGER_ISLAND.get("ginger_tropical_bed").get(),
                ModBlocks.EXOTIC_DOUBLE_BED.get(), ModBlocks.MIDNIGHT_BEACH_BED.get(), ModBlocks.MIDNIGHT_BEACH_DOUBLE_BED.get(), ModBlocks.BLUE_PINSTRIPE_BED.get(), ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get(), ModBlocks.DELUXE_RED_DOUBLE_BED.get(), ModBlocks.BIRCH_DOUBLE_BED.get(), ModBlocks.FISHER_DOUBLE_BED.get(), ModBlocks.WIZARD_BED.get(), ModBlocks.RETRO_BED.get(), ModBlocks.JUNIMO_BED.get(), ModBlocks.JOJA_BED.get(), ModBlocks.WILD_DOUBLE_BED.get(), ModBlocks.MODERN_DOUBLE_BED.get());

        event.register((state, level, pos, layer) -> layer == 1 && state != null
                ? upholsteryTint(state.getValue(com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY)) : -1,
                ModBlocks.DISCARDED_BOTTLE.get(), ModBlocks.MESSY_SHIRT.get(), ModBlocks.MESSY_SHORTS.get(), ModBlocks.PLASTIC_BAG.get(), ModBlocks.TIRE.get(), ModBlocks.BURIED_TIRE.get(), ModBlocks.BROKEN_TELEVISION.get(), ModBlocks.DECORATIVE_TRASH_CAN.get(), ModBlocks.DISCARDED_WRAPPER.get());
        event.register((state, level, pos, tintIndex) -> {
            if (state != null && state.getBlock() instanceof SofaBlock)
                return WoodenChestColorPalette.sofaTint(state.getValue(SofaBlock.COLOR), tintIndex);
            if (tintIndex != 0 || state == null) return 0xFFFFFFFF;
            Integer indexValue = null;
            WoodenChestColorPalette.TintMaterial tintMaterial = WoodenChestColorPalette.TintMaterial.DIRECT;
            if (state.getBlock() instanceof CushionBlock) {
                return state.getValue(CushionBlock.STYLE).tint(state.getValue(CushionBlock.COLOR));
            } else if (state.getBlock() instanceof OfficeStoolBlock) {
                indexValue = state.getValue(OfficeStoolBlock.COLOR);
                tintMaterial = WoodenChestColorPalette.TintMaterial.OFFICE_SEATING;
            } else if (state.getBlock() instanceof OfficeStoolTopRenderBlock) {
                indexValue = state.getValue(OfficeStoolTopRenderBlock.COLOR);
                tintMaterial = WoodenChestColorPalette.TintMaterial.OFFICE_SEATING;
            } else if (state.getBlock() instanceof OfficeChair2Block) {
                indexValue = state.getValue(OfficeChair2Block.COLOR);
                tintMaterial = WoodenChestColorPalette.TintMaterial.OFFICE_SEATING;
            } else if (state.getBlock() instanceof OfficeChair2TopRenderBlock) {
                indexValue = state.getValue(OfficeChair2TopRenderBlock.COLOR);
                tintMaterial = WoodenChestColorPalette.TintMaterial.OFFICE_SEATING;
            } else if (state.getBlock() instanceof DyeableChairBlock) {
                indexValue = state.getValue(DyeableChairBlock.COLOR);
                tintMaterial = dyeableChairTintMaterial(state);
            } else if (state.hasProperty(BedDecorBlock.DYED)
                && state.hasProperty(BedDecorBlock.COLOR)
                && state.getValue(BedDecorBlock.DYED)) {
                indexValue = state.getValue(BedDecorBlock.COLOR);
                tintMaterial = WoodenChestColorPalette.TintMaterial.BEDDING;
            } else if (state.hasProperty(OakTableBlock.CLOTH_STYLE)
                && OakTableBlock.isDyeableClothStyle(state.getValue(OakTableBlock.CLOTH_STYLE))
                && level != null
                && pos != null
                && level.getBlockEntity(pos) instanceof TableDisplayBlockEntity tableBe) {
                if (tableBe.getFestivalSetting() != null) return tableBe.getFestivalSetting().cloth();
                indexValue = tableBe.getClothColor();
                tintMaterial = WoodenChestColorPalette.TintMaterial.TABLECLOTH;
            }
            if (indexValue == null) {
                return 0xFFFFFFFF;
            }
            return 0xFF000000 | WoodenChestColorPalette.tintRgbAt(indexValue, tintMaterial);
        }, ModBlocks.SOFA.get(), ModBlocks.CUSHION.get(), ModBlocks.OFFICE_STOOL.get(), ModBlocks.OFFICE_STOOL_TOP_RENDER.get(), ModBlocks.OFFICE_CHAIR_2.get(), ModBlocks.OFFICE_CHAIR_2_TOP_RENDER.get(), ModBlocks.STOOL.get(), ModBlocks.RETRO_STOOL.get(), ModBlocks.RETRO_COUCH.get(), ModBlocks.MOLDY_COUCH.get(), ModBlocks.JUNIMO_STOOL.get(), ModBlocks.JUNIMO_COUCH.get(), ModBlocks.WIZARD_STOOL.get(), ModBlocks.IRON_STOOL.get(), ModBlocks.DINING_CHAIR_WOOD.get(), ModBlocks.DINING_CHAIR_IRON.get(), ModBlocks.OAK_TABLE.get(), ModBlocks.SPRUCE_TABLE.get(), ModBlocks.BIRCH_TABLE.get(), ModBlocks.BED_1.get(), ModBlocks.CHILD_BED.get(), ModBlocks.BED_2.get(), ModBlocks.STARRY_DOUBLE_BED.get(), ModBlocks.STRAWBERRY_DOUBLE_BED.get(), ModBlocks.PIRATE_DOUBLE_BED.get());

    }

    private static WoodenChestColorPalette.TintMaterial dyeableChairTintMaterial(BlockState state) {
        if (state.is(ModBlocks.STOOL.get()) || state.is(ModBlocks.IRON_STOOL.get())) {
            return WoodenChestColorPalette.TintMaterial.STOOL;
        }
        if (state.is(ModBlocks.DINING_CHAIR_IRON.get())) {
            return WoodenChestColorPalette.TintMaterial.DINER_VINYL;
        }
        if (state.is(ModBlocks.DINING_CHAIR_WOOD.get())) {
            return WoodenChestColorPalette.TintMaterial.DINING_CHAIR;
        }
        return WoodenChestColorPalette.TintMaterial.DIRECT;
    }

    private static int resolveSeasonalGrassColor(BlockAndTintGetter level, BlockPos pos) {
        if (!isRenderingStardewValley() || !StardewTimeHud.isTimeSynced()) {
            return getVanillaGrassColor(level, pos);
        }

        return switch (TerrainSeasonTextures.at(level, pos)) {
            case 0 -> STARDEW_GRASS_SPRING;
            case 1 -> STARDEW_GRASS_SUMMER;
            case 2 -> STARDEW_GRASS_FALL;
            case 3 -> getWinterGrassColor();
            default -> getVanillaGrassColor(level, pos);
        };
    }

    public static int resolveSeasonalLeafColor(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (!isRenderingStardewValley() || !StardewTimeHud.isTimeSynced()) {
            return getVanillaLeafColor(state, level, pos);
        }

        return switch (TerrainSeasonTextures.at(level, pos)) {
            case 0 -> STARDEW_GRASS_SPRING;
            case 1 -> STARDEW_GRASS_SUMMER;
            case 2 -> STARDEW_GRASS_FALL;
            case 3 -> getWinterLeafColor();
            default -> getVanillaLeafColor(state, level, pos);
        };
    }

    private static boolean isRenderingStardewValley() {
        var clientLevel = Minecraft.getInstance().level;
        return clientLevel != null && clientLevel.dimension().equals(ModDimensions.STARDEW_VALLEY);
    }

    private static int getVanillaGrassColor(BlockAndTintGetter level, BlockPos pos) {
        if (level == null || pos == null) {
            return GrassColor.getDefaultColor();
        }
        return BiomeColors.getAverageGrassColor(level, pos);
    }

    private static int getVanillaLeafColor(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (state != null) {
            if (state.is(Blocks.SPRUCE_LEAVES)
                    || state.is(ModBlocks.PINE_LEAVES.get())) {
                return FoliageColor.getEvergreenColor();
            }
            if (state.is(Blocks.BIRCH_LEAVES)) {
                return FoliageColor.getBirchColor();
            }
        }
        if (level == null || pos == null) {
            return FoliageColor.getDefaultColor();
        }
        return BiomeColors.getAverageFoliageColor(level, pos);
    }

    private static int getWinterGrassColor() {
        return STARDEW_GRASS_WINTER;
    }

    private static int getWinterLeafColor() {
        return STARDEW_LEAF_WINTER;
    }

    private static int cottageRugTint(int finish) {
        // Original red and the mint swatch use the two authored Stardew palettes.
        if (finish == 0 || finish == 5) return -1;
        return 0xFF000000 | com.stardew.craft.block.utility.WoodenChestColorPalette.tintRgbAt(finish - 1,
                com.stardew.craft.block.utility.WoodenChestColorPalette.TintMaterial.TABLECLOTH);
    }

    @SubscribeEvent
    static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? upholsteryTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)) : -1, ModItems.CARPET_4.get(), ModItems.CARPET_5.get(), ModItems.CARPET_7.get(), ModItems.CARPET_14.get(), ModItems.CARPET_15.get(), ModItems.CARPET_16.get(), ModItems.CARPET_17.get(), ModItems.CARPET_18.get(), ModItems.CARPET_19.get(), ModItems.CARPET_20.get(), ModItems.WIZARD_STONE_FLOORING.get(), ModItems.WOODCUT_RUG.get());
        event.register((stack, layer) -> cottageRugTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)), ModItems.CARPET_2.get());
        for (var type : com.stardew.craft.floor.SurfaceFloorType.values()) {
            if (type.paintableRug()) event.register((stack, layer) -> layer != 0 ? -1 : 0xFF000000 |
                    com.stardew.craft.block.utility.WoodenChestColorPalette.rgbAt(
                            com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) - 1), type.item());
        }
        ModBlocks.NIGHT_MARKET_PAINTINGS.forEach(painting -> event.register((stack, layer) ->
                paintedLensTint(com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer), painting.get().asItem()));
        event.register((stack, layer) -> {
            int color = BedDecorBlock.itemColorIndex(stack);
            return layer == 0 && color >= 0 ? 0xFF000000 | WoodenChestColorPalette.tintRgbAt(
                    color, WoodenChestColorPalette.TintMaterial.BEDDING) : -1;
        }, ModItems.BED_1.get(), ModItems.BED_2.get(), ModItems.CHILD_BED.get(),
                ModItems.STARRY_DOUBLE_BED.get(), ModItems.STRAWBERRY_DOUBLE_BED.get(), ModItems.PIRATE_DOUBLE_BED.get(),
                ModItems.MIDNIGHT_BEACH_BED.get(), ModItems.MIDNIGHT_BEACH_DOUBLE_BED.get(), ModItems.BLUE_PINSTRIPE_BED.get(), ModItems.BLUE_PINSTRIPE_DOUBLE_BED.get(),
                ModItems.DELUXE_RED_DOUBLE_BED.get(), ModItems.BIRCH_DOUBLE_BED.get(), ModItems.FISHER_DOUBLE_BED.get(), ModItems.WIZARD_BED.get(), ModItems.RETRO_BED.get(), ModItems.JUNIMO_BED.get(), ModItems.JOJA_BED.get(), ModItems.WILD_DOUBLE_BED.get(), ModItems.MODERN_DOUBLE_BED.get(), ModItems.TROPICAL_SINGLE_BED.get(), ModItems.GINGER_ISLAND.get("ginger_tropical_bed").get());
        event.register((stack, layer) -> paintedLensTint(com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer), ModItems.J_LIGHT.get(), ModItems.LIGHT_6.get(), ModItems.WALL_CALENDAR.get(), ModItems.PORTHOLE.get(), ModItems.ORNATE_WINDOW.get(), ModItems.TRIANGLE_WINDOW.get(), ModItems.CARVED_WINDOW.get(), ModItems.METAL_WINDOW.get(), ModItems.LARGE_LIGHT_STRING.get(), ModItems.DECORATIVE_AXE.get(), ModItems.PERIODIC_TABLE.get(), ModItems.FIRST_PAINTING.get(), ModItems.SMALL_WINDOW.get(), ModItems.BOARDED_WINDOW.get(), ModItems.CC_SHIP_ANCHOR.get(), ModItems.WORLD_MAP.get(), ModItems.NEEDLEPOINT_FLOWER.get(), ModItems.LITTLE_PHOTOS.get(), ModItems.EXOTIC_PALACE.get(), ModItems.DESERT_FLAGS.get(), ModItems.SUN_DUNES.get(), ModItems.MOUNTED_TROUT.get(), ModItems.SQUID_KID_PAINTING.get(), ModItems.A_NIGHT_ON_ECO_HILL.get(), ModItems.JADE_HILLS.get(), ModItems.BURNT_OFFERING.get(), ModItems.PRIMAL_MOTION.get(), ModItems.HIGHWAY_89.get(), ModItems.SPIRES.get(), ModItems.SUN_44.get(), ModItems.SUN_45.get(), ModItems.LITTLE_TREE.get(), ModItems.THE_MUZZAMAROO.get(), ModItems.PATHWAYS.get(), ModItems.VANILLA_VILLA.get(), ModItems.KITEMASTER_95.get(), ModItems.DANCING_GRASS.get(), ModItems.VGA_PARADISE.get(), ModItems.WALLFLOWER_PAL.get(), ModItems.CALICO_FALLS.get(), ModItems.SKULL_POSTER.get(), ModItems.JOJA_COLA_LIGHT.get(), ModItems.BOAT_PAINTING.get(), ModItems.VISTA_PAINTING.get(), ModItems.WALL_BASKET.get(), ModItems.JUNGLE_DECAL_A.get(), ModItems.JUNGLE_DECAL_B.get(), ModItems.JUNGLE_DECAL_C.get(), ModItems.JUNGLE_DECAL_D.get(), ModItems.CLOUDS_BANNER.get(), ModItems.PASTEL_BANNER.get(), ModItems.WINTER_BANNER.get(), ModItems.MOONLIGHT_JELLIES_BANNER.get(), ModItems.ICY_BANNER.get(), ModItems.WALL_FLOWER.get(), ModItems.SMALL_WALL_FLOWER.get(), ModItems.CEILING_LEAVES_C.get(), ModItems.CEILING_LEAVES_D.get(), ModItems.CEILING_LEAVES_E.get(), ModItems.CEILING_LEAVES_A.get(), ModItems.CEILING_LEAVES_B.get(), ModItems.PYRAMID_DECAL.get(), ModItems.JADE_HILLS_EXTENDED.get(), ModItems.PIG_PAINTING.get(), ModItems.WITCH_BROOM.get(), ModItems.HANGING_FISH.get(), ModItems.BLUEBERRIES_PAINTING.get(), ModItems.ART_PHOTO.get(), ModItems.ART_PHOTO_2.get(), ModItems.PIERRE_SIGN.get(), ModItems.SAMS_SKATEBOARD.get(), ModItems.JOJA_COLA_PAINTING.get(), ModItems.MORRIS_PORTRAIT.get(), ModItems.JOJA_HQ_PAINTING.get(), ModItems.SMALL_ELIXIR_SHELF.get(), ModItems.ELIXIR_SHELF.get(), ModItems.SMALL_STACKED_ELIXIR_SHELF.get(), ModItems.STACKED_ELIXIR_SHELF.get(), ModItems.RUNES_PAINTING.get(), ModItems.WIZARD_TOWER_PAINTING.get(), ModItems.VOID_SWIRLS.get(), ModItems.WIZARD_WALL_BOOKSHELF.get(), ModItems.WIZARD_GLYPH.get(), ModItems.JUNIMO_HUT_PAINTING.get(), ModItems.JUNIMO_STARDROP_PAINTING.get(), ModItems.JUNIMO_LITTLE_BUDDIES.get(), ModItems.JUNIMO_COMMUNITY_CENTER.get(), ModItems.JUNIMO_WALL_PLAQUE.get(), ModItems.ABIGAIL_PORTRAIT.get(), ModItems.EMILY_PORTRAIT.get(), ModItems.HALEY_PORTRAIT.get(), ModItems.LEAH_PORTRAIT.get(), ModItems.MARU_PORTRAIT.get(), ModItems.PENNY_PORTRAIT.get(), ModItems.ALEX_PORTRAIT.get(), ModItems.ELLIOTT_PORTRAIT.get(), ModItems.HARVEY_PORTRAIT.get(), ModItems.SAM_PORTRAIT.get(), ModItems.SEBASTIAN_PORTRAIT.get(), ModItems.SHANE_PORTRAIT.get(), ModItems.KROBUS_PORTRAIT.get(), ModItems.JUNIMO_WALL_STAR.get(), ModItems.JUNIMO_BULLETIN_BOARD.get(), ModItems.LEAFY_WALL_PANEL.get(), ModItems.LIGHT_LEAFY_WALL_PANEL.get(), ModItems.DARK_LEAFY_WALL_PANEL.get(), ModItems.RETRO_BANNER.get(), ModItems.GROOVY_PAINTING.get(), ModItems.ABSTRACT_PAINTING.get(), ModItems.STARSHIP_PAINTING.get(), ModItems.BINARY_PAINTING.get(), ModItems.CHECKERS_PAINTING.get(), ModItems.UFO_PAINTING.get(), ModItems.JOJA_J_PAINTING.get(), ModItems.JOJA_COLA_ORNAMENT.get(), ModItems.DECORATIVE_WIZARD_DOOR.get(), ModItems.DECORATIVE_JUNIMO_DOOR.get(), ModItems.DECORATIVE_RETRO_DOOR.get(), ModItems.DECORATIVE_DOOR_1.get(), ModItems.DECORATIVE_DOOR_2.get(), ModItems.DECORATIVE_DOOR_3.get(), ModItems.DECORATIVE_DOOR_4.get(), ModItems.DECORATIVE_DOOR_5.get(), ModItems.DECORATIVE_DOOR_6.get(), ModItems.WALL_CLOCK.get(), ModItems.DECORATIVE_SHOVEL.get(), ModItems.DECORATIVE_JOJA_DOOR.get(), ModItems.JOJA_WALL_J.get(), ModItems.CEILING_FLAGS.get(), ModItems.MONSTER_DANGLERS.get(), ModItems.HANGING_SHIELD.get(), ModItems.MINERS_CREST.get(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_basic_window").asItem(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_volcano_photo").asItem(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_foliage_print").asItem(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_physics_101").asItem(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_lifesaver").asItem());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFC0ABC0), ModItems.JOJA_FIREPLACE.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFcfafa4), ModItems.WIZARD_FIREPLACE.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFE7A48A), ModItems.RETRO_FIREPLACE.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFF6AAFFF), ModItems.JOJA_LAMP.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFFF7F4D), ModItems.JUNIMO_LAMP.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFD3A46D), ModItems.WIZARD_LAMP.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFFA9B7B), ModItems.RETRO_LAMP.get());
        event.register((stack, layer) -> kilnBrickTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer, 0xFFD4B98F), ModItems.JUNIMO_FIREPLACE.get());
        event.register((stack, layer) -> puzzleTableTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack), layer), ModItems.PUZZLE_TABLE.get());
        event.register((stack, tint) -> tint == 1 ? upholsteryTint(com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)) : -1,
                ModItems.LIGHT_5.get(), ModItems.FLOOR_LAMP.get(), ModItems.BOX_LAMP.get(), ModItems.CLASSIC_LAMP.get(), ModItems.MODERN_LAMP.get(), ModItems.ORNATE_LAMP.get(), ModItems.COUNTRY_LAMP.get(), ModItems.BOOKSHELF_TALL_1.get(), ModItems.INDUSTRIAL_PIPE.get(), ModItems.TOPIARY_TREE.get(), ModItems.OBSIDIAN_VASE.get(), ModItems.SINGING_STONE.get(), ModItems.SLOTH_SKELETON_LEFT.get(), ModItems.SLOTH_SKELETON_MIDDLE.get(), ModItems.SLOTH_SKELETON_RIGHT.get(), ModItems.SKELETON_DISPLAY.get(), ModItems.JOJA_CRATE.get(), ModItems.STACKED_JOJA_CRATES.get(), ModItems.JOJA_VAULT.get(), ModItems.JOJA_COLA_TEA_TABLE.get(), ModItems.LARGE_JOJA_CRATE.get(), ModItems.JOJA_SHOPPING_CART.get(), ModItems.CASH_REGISTER.get(), ModItems.JOJA_COLA_CANS.get(), ModItems.JOJA_VENDING_MACHINE.get(), ModItems.SCARECROW_5.get(), ModItems.SCARECROW_6.get(), ModItems.SCARECROW_8.get(), ModItems.SCARECROW_9.get(), ModItems.SODA_MACHINE.get(), ModItems.FRIDGE.get(), ModItems.JOJA_COLA_FRIDGE.get(), ModItems.CATALOGUE_CAULDRON.get(), ModItems.WIZARD_STUDY.get(), ModItems.WIZARD_TEA_TABLE.get(), ModItems.SMALL_BOOK_STACK.get(), ModItems.BOOK_STACK.get(), ModItems.LARGE_BOOK_STACK.get(), ModItems.SMALL_BOOK_PILE.get(), ModItems.BOOK_PILE.get(), ModItems.LARGE_BOOK_PILE.get(), ModItems.COUPLE_ELIXIRS.get(), ModItems.ELIXIR_BUNDLE.get(), ModItems.ELIXIR_TABLE.get(), ModItems.LONG_ELIXIR_TABLE.get(), ModItems.JUNIMO_POT.get(), ModItems.SMALL_JUNIMO_POT.get(), ModItems.JUNIMO_BAG.get(), ModItems.JUNIMO_BUNDLE_DECOR.get(), ModItems.JUNIMO_TEA_TABLE.get(), ModItems.JUNIMO_PLAQUE.get(), ModItems.RETRO_TEA_TABLE.get(), ModItems.BIRD_HOUSE.get(), ModItems.UPRIGHT_PIANO.get(), ModItems.DARK_PIANO.get(), ModItems.FOOD_PET_BOWL.get(), ModItems.WATER_PET_BOWL.get(), ModItems.CAT_TREE.get(), ModItems.DOG_HOUSE.get(), ModItems.DECORATIVE_HATCH.get(), ModItems.IRIDIUM_KROBUS.get(), ModItems.WUMBUS_STATUE.get(), ModItems.BOBO_STATUE.get(), ModItems.BEAR_STATUE.get(), ModItems.CHICKEN_DISPLAY.get(), ModItems.SMALL_PLANT.get(), ModItems.DECORATIVE_BOWL.get(), ModItems.BUDGET_TV.get(), ModItems.AMBER_LEAF_PLANT.get(), ModItems.ORANGE_BUD_PLANT.get(), ModItems.WALL_CATALOGUE.get(), ModItems.CLOTHESLINE.get(), ModItems.DECORATIVE_SWORD.get(), ModItems.WINE_TABLE.get(), ModItems.SPIRITS_TABLE.get(), ModItems.PLASTIC_LAWN_END_TABLE.get(), ModItems.WALL_CACTUS.get(), ModItems.TREE_COLUMN.get(), ModItems.ELEGANT_VASE.get(), ModItems.COAT_STAND.get(), ModItems.STANDING_GEODE.get(), ModItems.CERAMIC_PILLAR.get(), ModItems.PILLAR.get(), ModItems.BUTTERFLY_HUTCH.get(), ModItems.BROCHURE_CABINET.get(), ModItems.RADIO.get(), ModItems.RETRO_CABINET.get(), ModItems.CHINA_CABINET.get(), ModItems.ARTIST_BOOKCASE.get(), ModItems.MODERN_BOOKCASE.get(), ModItems.DARK_BOOKCASE.get(), ModItems.SHORT_BOOKCASE.get(), ModItems.COFFEE_TABLE.get(), ModItems.STONE_SLAB_TABLE.get(), ModItems.DARK_TABLE.get(), ModItems.LUAU_TABLE.get(), ModItems.CANDY_TABLE.get(), ModItems.NEOLITHIC_TABLE.get(), ModItems.WINTER_TABLE.get(), ModItems.WINTER_END_TABLE.get(), ModItems.GRANDMOTHER_END_TABLE.get(), ModItems.JOJA_TABLE.get(), ModItems.JOJA_DRESSER.get(), ModItems.LARGE_JUNIMO_HUT.get(), ModItems.SMALL_JUNIMO_HUT.get(), ModItems.LARGE_WIZARD_BOOKCASE.get(), ModItems.WIZARD_BOOKCASE.get(), ModItems.SHORT_WIZARD_BOOKCASE.get(), ModItems.SMALL_WIZARD_BOOKCASE.get(), ModItems.WIZARD_DRESSER.get(), ModItems.JUNIMO_BOOKCASE.get(), ModItems.JUNIMO_DRESSER.get(), ModItems.RETRO_DRESSER.get(), ModItems.RETRO_BOOKCASE.get(), ModItems.JOJA_BOOKCASE.get(), ModItems.JOJA_COFFEE_TABLE.get(), ModItems.JOJA_END_TABLE.get(), ModItems.WIZARD_TABLE.get(), ModItems.WIZARD_END_TABLE.get(), ModItems.WIZARD_CATALOGUE.get(), ModItems.JUNIMO_TABLE.get(), ModItems.JUNIMO_END_TABLE.get(), ModItems.RETRO_TABLE.get(), ModItems.RETRO_END_TABLE.get(), ModItems.DESERT_END_TABLE.get(), ModItems.DESERT_TABLE.get(), ModItems.LUXURY_TABLE.get(), ModItems.PUB_TABLE.get(), ModItems.MODERN_END_TABLE.get(), ModItems.MODERN_TEA_TABLE.get(), ModItems.MODERN_TABLE.get(), ModItems.MOON_TABLE.get(), ModItems.SUN_TABLE.get(), ModItems.BOUNTIFUL_DINING_TABLE.get(), ModItems.MODERN_DINING_TABLE.get(), ModItems.MAHOGANY_DINING_TABLE.get(), ModItems.WINTER_DINING_TABLE.get(), ModItems.FESTIVE_DINING_TABLE.get(), ModItems.PLASTIC_LAWN_CHAIR.get(), ModItems.COUNTRY_CHAIR.get(), ModItems.KING_CHAIR.get(), ModItems.MAHOGANY_BENCH.get(), ModItems.MODERN_BENCH.get(), ModItems.WIZARD_COUCH.get(), ModItems.DESERT_CHAIR.get(), ModItems.JOJA_CHAIR.get(), com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_tropical_chair").asItem(), ModItems.CRYSTAL_CHAIR.get(), ModItems.METAL_CHAIR.get(), ModItems.CUTE_CHAIR.get(), ModItems.GROOVY_CHAIR.get(), ModItems.WINTER_CHAIR.get(), ModItems.BREAKFAST_CHAIR.get(), ModItems.DARK_THRONE.get(), ModItems.CARVED_DINING_CHAIR.get(), ModItems.PLUSH_SEAT.get());
        event.register((stack, tint) -> tint == 1 ? retroChairTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)) : -1, ModItems.RETRO_CHAIR.get());
        event.register((stack, tint) -> tint == 1 ? junimoChairTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)) : -1, ModItems.JUNIMO_CHAIR.get());
        event.register((stack, tint) -> tint == 1 ? wizardChairTint(
                com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)) : -1, ModItems.WIZARD_CHAIR.get());
        for (var holder : ModItems.ITEMS.getEntries()) {
            if (holder.get() instanceof com.stardew.craft.item.cosmetic.StardewShirtItem garment
                    && (garment.isPrismatic() || garment.components().has(net.minecraft.core.component.DataComponents.DYED_COLOR))) {
                event.register((stack, layer) -> com.stardew.craft.client.render.PrismaticClothingColor.shirtLayer(garment, stack, layer), garment);
            }
        }
        event.register((stack, tintIndex) -> 0xFF000000 | net.minecraft.world.item.component.DyedItemColor
                .getOrDefault(stack, 0xFFEBCB), ModItems.FARMER_PANTS.get(), ModItems.SHORTS.get(), ModItems.DRESS.get(),
                ModItems.SKIRT.get(), ModItems.PLEATED_SKIRT.get(), ModItems.GENIE_PANTS.get(),
                ModItems.TIGHT_PANTS.get(), ModItems.BAGGY_PANTS.get(), ModItems.SIMPLE_DRESS.get(), ModItems.RELAXED_FIT_PANTS.get(),
                ModItems.RELAXED_FIT_SHORTS.get());
        event.register((stack, tintIndex) -> com.stardew.craft.client.render.PrismaticClothingColor.current(),
                ModItems.PRISMATIC_PANTS.get(), ModItems.PRISMATIC_GENIE_PANTS.get(),
                ModItems.MAGIC_COWBOY_HAT.get(), ModItems.MAGIC_TURBAN.get());
        event.register((stack, tintIndex) -> tintIndex == 0 ? 0xFF798548 : 0xFFBBAD62,
                ModItems.GOURMAND_PLACER.get());
        event.register((stack, layer) -> layer == 1
                ? upholsteryTint(com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack)) : -1,
                ModItems.DISCARDED_BOTTLE.get(), ModItems.MESSY_SHIRT.get(), ModItems.MESSY_SHORTS.get(), ModItems.PLASTIC_BAG.get(), ModItems.TIRE.get(), ModItems.BURIED_TIRE.get(), ModItems.BROKEN_TELEVISION.get(), ModItems.DECORATIVE_TRASH_CAN.get(), ModItems.DISCARDED_WRAPPER.get());
        for (var style : com.stardew.craft.block.utility.CushionStyle.values())
            event.register((stack, tintIndex) -> tintIndex == 0
                    ? style.tint(com.stardew.craft.item.CushionItem.color(stack)) : 0xFFFFFFFF, style.item());
        event.register((stack, tintIndex) -> {
            WoodenChestColorPalette.TintMaterial tintMaterial = furnitureItemTintMaterial(stack.getItem());
            if (tintMaterial == WoodenChestColorPalette.TintMaterial.SOFA)
                return WoodenChestColorPalette.sofaTint(com.stardew.craft.item.UpholsteredSeatItem.color(stack), tintIndex);
            if (tintIndex != 0) return 0xFFFFFFFF;
            int color = com.stardew.craft.item.UpholsteredSeatItem.color(stack);
            int rgb = WoodenChestColorPalette.tintRgbAt(color, tintMaterial);
            return 0xFF000000 | (rgb & 0xFFFFFF);
        }, ModItems.GREEN_STOOL.get(), ModItems.BLUE_STOOL.get(), ModItems.PINK_OFFICE_CHAIR.get(), ModItems.PURPLE_OFFICE_CHAIR.get(), ModItems.GREEN_OFFICE_STOOL.get(), ModItems.ORANGE_OFFICE_STOOL.get(), ModItems.RED_COUCH.get(), ModItems.BLUE_COUCH.get(), ModItems.LONG_SOFA.get(), ModItems.JOJA_COUCH.get(), ModItems.JOJA_STOOL.get(), ModItems.RED_DINER_CHAIR.get(), ModItems.BLUE_DINER_CHAIR.get(), ModItems.SOFA.get(), ModItems.OFFICE_STOOL.get(), ModItems.OFFICE_CHAIR_2.get(), ModItems.STOOL.get(), ModItems.RETRO_STOOL.get(), ModItems.RETRO_COUCH.get(), ModItems.MOLDY_COUCH.get(), ModItems.JUNIMO_STOOL.get(), ModItems.JUNIMO_COUCH.get(), ModItems.WIZARD_STOOL.get(), ModItems.IRON_STOOL.get(), ModItems.DINING_CHAIR_WOOD.get(), ModItems.DINING_CHAIR_IRON.get());

        event.register((stack, tintIndex) -> {
            if (tintIndex != 0) {
                return 0xFFFFFFFF;
            }
            int defaultColor = WoodenChestColorPalette.size() - 1;
            return 0xFF000000 | (WoodenChestColorPalette.rgbAt(defaultColor) & 0xFFFFFF);
        }, ModItems.FLORAL_TABLECLOTH.get(), ModItems.BLANK_TABLECLOTH.get());

        event.register((stack, tintIndex) -> {
            if (!(stack.getItem() instanceof PreservesItem preservesItem)) {
                return 0xFFFFFFFF;
            }
            if (tintIndex != 1) {
                return 0xFFFFFFFF;
            }
            int color = preservesItem.getColor(stack);
            int rgb = color >= 0 ? color : 0xFFFFFF;
            return 0xFF000000 | (rgb & 0xFFFFFF);
        },
            ModItems.JELLY.get(),
            ModItems.PICKLES.get(),
            ModItems.ROE.get(),
            ModItems.AGED_ROE.get(),
            ModItems.DRIED_FRUIT.get(),
            ModItems.DRIED_MUSHROOMS.get()
        );
        java.util.ArrayList<Item> flavoredDrinkItems = new java.util.ArrayList<>();
        flavoredDrinkItems.add(ModItems.WINE.get());
        flavoredDrinkItems.add(ModItems.JUICE.get());
        ModItems.LEGACY_FLAVORED_DRINKS.values().forEach(holder -> flavoredDrinkItems.add(holder.get()));
        event.register((stack, tintIndex) -> {
            if (!(stack.getItem() instanceof com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem drink)
                    || tintIndex != 1) {
                return 0xFFFFFFFF;
            }
            int color = drink.getColor(stack);
            int rgb = color >= 0 ? color : 0xFFFFFF;
            return 0xFF000000 | (rgb & 0xFFFFFF);
        }, flavoredDrinkItems.toArray(Item[]::new));
            event.register((stack, tintIndex) -> {
                if (!(stack.getItem() instanceof SpecificBaitItem specificBaitItem)) {
                    return 0xFFFFFFFF;
                }
                if (tintIndex != 1) {
                    return 0xFFFFFFFF;
                }
                int color = specificBaitItem.getColor(stack);
                int rgb = color >= 0 ? color : 0xFFFFFF;
                return 0xFF000000 | (rgb & 0xFFFFFF);
            }, ModItems.TARGETED_BAIT.get());

        // SDV parity: Junimo bundle held item — tinted by JunimoBundleLayer.currentRenderBundleColor
        event.register((stack, tintIndex) -> {
            if (tintIndex != 0) return 0xFFFFFFFF;
            int rgb = com.stardew.craft.client.renderer.entity.JunimoBundleLayer.currentRenderBundleColor;
            return 0xFF000000 | (rgb & 0xFFFFFF);
        }, ModItems.JUNIMO_BUNDLE.get());
    }

    private static WoodenChestColorPalette.TintMaterial furnitureItemTintMaterial(Item item) {
        if (item instanceof net.minecraft.world.item.BlockItem blockItem
                && blockItem.getBlock() instanceof com.stardew.craft.block.utility.SofaBlock) {
            return WoodenChestColorPalette.TintMaterial.SOFA;
        }
        if (item instanceof net.minecraft.world.item.BlockItem seatItem
                && seatItem.getBlock() instanceof com.stardew.craft.block.utility.OfficeSeatBlock) {
            return WoodenChestColorPalette.TintMaterial.OFFICE_SEATING;
        }
        if (item == ModItems.STOOL.get() || item == ModItems.IRON_STOOL.get()
                || item == ModItems.GREEN_STOOL.get() || item == ModItems.BLUE_STOOL.get() || item == ModItems.JOJA_STOOL.get()) {
            return WoodenChestColorPalette.TintMaterial.STOOL;
        }
        if (item == ModItems.DINING_CHAIR_IRON.get() || item instanceof com.stardew.craft.item.UpholsteredSeatItem seat && seat.getBlock() == ModBlocks.DINING_CHAIR_IRON.get()) {
            return WoodenChestColorPalette.TintMaterial.DINER_VINYL;
        }
        if (item == ModItems.DINING_CHAIR_WOOD.get()) {
            return WoodenChestColorPalette.TintMaterial.DINING_CHAIR;
        }
        return WoodenChestColorPalette.TintMaterial.DIRECT;
    }

    @SubscribeEvent
    static void onTextureStitch(TextureAtlasStitchedEvent event) {
        if (!event.getAtlas().location().equals(InventoryMenu.BLOCK_ATLAS)) {
            return;
        }

        StardewCraft.LOGGER.info("Block atlas stitched - fertilizer textures should be available");
    }

}
