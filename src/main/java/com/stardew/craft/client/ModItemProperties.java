package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.LegacyMapFixtureItem;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.item.tool.WizardTowerCompassItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public final class ModItemProperties {
	private static final ResourceLocation CAST = ResourceLocation.fromNamespaceAndPath("minecraft", "cast");

	private ModItemProperties() {
	}

    private static void registerLegacyFixture(Block block) {
        ItemProperties.register(ModItems.LEGACY_MAP_FIXTURE.get(), BuiltInRegistries.BLOCK.getKey(block),
                (stack, level, entity, seed) -> LegacyMapFixtureItem.storedBlock(stack) == block ? 1.0F : 0.0F);
    }

	@SuppressWarnings("unused")
	private static int debugTick = 0;

	@SuppressWarnings("null")
	public static void register() {
        ItemProperties.register(ModItems.FRIENDSHIP_DOOR.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "clinic"),
                (stack, level, entity, seed) -> com.stardew.craft.blockentity.FriendshipDoorBlockEntity.isClinicBinding(
                        com.stardew.craft.item.FriendshipDoorItem.getNpcIds(stack)) ? 1 : 0);
        registerLegacyFixture(ModBlocks.SEBASTIAN_COMPUTER.get());
        registerLegacyFixture(ModBlocks.MAYOR_PICKUP.get());
        registerLegacyFixture(ModBlocks.BOOKSELLER_STALL.get());
        registerLegacyFixture(ModBlocks.BOOKSELLER_BALLOON.get());
        registerLegacyFixture(GingerIslandBlocks.get(GingerIslandBlocks.DWARF_SHOP_LANTERN));
        registerLegacyFixture(GingerIslandBlocks.get("ginger_volcano_dragon_skull"));
        registerLegacyFixture(GingerIslandBlocks.get("ginger_volcano_femur_in_rock"));
        // Keep all 22 crystal finishes distinct inside the clamped item property range.
        ItemProperties.register(ModItems.CRYSTAL_BALL.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) / 32.0F);
        ItemProperties.register(ModItems.WIZARD_BOOK.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) / 32.0F);
        ItemProperties.register(ModItems.FALLEN_WIZARD_BOOK.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) / 32.0F);
        ItemProperties.register(ModItems.SLEEPING_JUNIMO.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) / 32.0F);
        ItemProperties.register(ModItems.DISCARDED_BOTTLE.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "bottle_finish"),
                (stack, level, entity, seed) -> com.stardew.craft.block.decor.DiscardedBottleBlock.itemModel(stack));
        for (var style : com.stardew.craft.block.utility.CushionStyle.values())
            ItemProperties.register(style.item(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "cushion_finish"),
                (stack, level, entity, seed) -> Math.max(0, com.stardew.craft.item.CushionItem.color(stack)
                        - com.stardew.craft.block.utility.CushionBlock.ORIGINAL + 1) / 8.0F);
        for (var painting : com.stardew.craft.block.ModBlocks.NIGHT_MARKET_PAINTINGS) {
            ItemProperties.register(painting.get().asItem(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) > 0 ? 1 : 0);
        }
        for (var bed : java.util.List.of(ModItems.BED_1, ModItems.BED_2, ModItems.CHILD_BED,
                ModItems.STARRY_DOUBLE_BED, ModItems.STRAWBERRY_DOUBLE_BED, ModItems.PIRATE_DOUBLE_BED,
                ModItems.MIDNIGHT_BEACH_BED, ModItems.MIDNIGHT_BEACH_DOUBLE_BED, ModItems.BLUE_PINSTRIPE_BED, ModItems.BLUE_PINSTRIPE_DOUBLE_BED,
                ModItems.DELUXE_RED_DOUBLE_BED, ModItems.BIRCH_DOUBLE_BED, ModItems.FISHER_DOUBLE_BED, ModItems.WIZARD_BED, ModItems.RETRO_BED, ModItems.JUNIMO_BED, ModItems.JOJA_BED, ModItems.WILD_DOUBLE_BED, ModItems.MODERN_DOUBLE_BED, ModItems.TROPICAL_SINGLE_BED, ModItems.GINGER_ISLAND.get("ginger_tropical_bed"))) {
            ItemProperties.register(bed.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "dyed_bedding"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.decor.BedDecorBlock.itemColorIndex(stack) >= 0 ? 1 : 0);
        }
        ItemProperties.register(ModItems.CINEMA_HOUSE_PLANT.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "house_plant_style"),
                (stack, level, entity, seed) -> com.stardew.craft.block.decor.CinemaHousePlantBlock.style(stack) / 16f);
        ItemProperties.register(ModItems.SERPENT_STATUE.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "violet_serpent"),
                (stack, level, entity, seed) -> com.stardew.craft.block.decor.SerpentStatueBlock.violet(stack) ? 1 : 0);
        ItemProperties.register(ModItems.SMALL_JUNIMO_PLUSH.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "plush_style"),
                (stack, level, entity, seed) -> com.stardew.craft.block.decor.SmallJunimoPlushBlock.style(stack) / 4f);
        ItemProperties.register(ModItems.FRAMED_MOVIE_POSTER.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "poster_film"),
                (stack, level, entity, seed) -> com.stardew.craft.block.decor.FramedMoviePosterBlock.film(stack)
                        / (float) com.stardew.craft.block.decor.FramedMoviePosterBlock.FILMS);
        ItemProperties.register(ModItems.SOFA.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "armchair_icon"),
                (stack, level, entity, seed) -> switch (com.stardew.craft.item.UpholsteredSeatItem.color(stack)) {
                    case com.stardew.craft.item.UpholsteredSeatItem.BLUE -> 1;
                    case com.stardew.craft.item.UpholsteredSeatItem.RED -> 2;
                    case com.stardew.craft.item.UpholsteredSeatItem.GREEN -> 3;
                    case 7 -> 4;
                    case com.stardew.craft.block.utility.WoodenChestColorPalette.SOFA_BROWN -> 5;
                    default -> 0;
                });
        for (var table : java.util.List.of(ModItems.WINTER_DINING_TABLE, ModItems.FESTIVE_DINING_TABLE)) {
            ItemProperties.register(table.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "table_finish"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack));
        }
        for (var rug : java.util.List.of(ModItems.CARPET_4, ModItems.CARPET_5, ModItems.CARPET_7, ModItems.CARPET_14, ModItems.CARPET_15, ModItems.CARPET_16, ModItems.CARPET_17, ModItems.CARPET_18, ModItems.CARPET_19, ModItems.CARPET_20, ModItems.WIZARD_STONE_FLOORING, ModItems.WOODCUT_RUG)) {
            ItemProperties.register(rug.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) > 0 ? 1 : 0);
        }
        ItemProperties.register(ModItems.CAT_TREE.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "perch_finish"),
                (stack, level, entity, seed) -> {
                    int finish = com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack);
                    return finish == 0 ? 0 : finish == 18 ? 1 : 0.5F;
                });
        ItemProperties.register(ModItems.CARPET_2.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "rug_finish"),
                (stack, level, entity, seed) -> {
                    int finish = com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack);
                    return finish == 0 ? 0 : finish == 5 ? 1 : 0.5F;
                });
        for (var type : com.stardew.craft.floor.SurfaceFloorType.values()) {
            if (type.paintableRug()) ItemProperties.register(type.item(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) > 0 ? 1 : 0);
        }
        ItemProperties.register(ModItems.MOLDY_COUCH.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                (stack, level, entity, seed) -> com.stardew.craft.item.UpholsteredSeatItem.color(stack)
                        == com.stardew.craft.block.utility.WoodenChestColorPalette.SOFA_BROWN ? 0 : 1);
        for (var item : java.util.List.of(ModItems.MODERN_FISH_TANK, ModItems.JUNGLE_FISH_TANK, ModItems.SMALL_FISH_TANK, ModItems.MESSY_SHIRT, ModItems.MESSY_SHORTS, ModItems.PLASTIC_BAG, ModItems.TIRE, ModItems.BURIED_TIRE, ModItems.BROKEN_TELEVISION, ModItems.DECORATIVE_TRASH_CAN, ModItems.DISCARDED_WRAPPER, ModItems.CLASSIC_LAMP, ModItems.ORNATE_LAMP, ModItems.COUNTRY_LAMP, ModItems.WINTER_CHAIR, ModItems.GROOVY_CHAIR, ModItems.CUTE_CHAIR, ModItems.METAL_CHAIR, ModItems.KING_CHAIR, ModItems.MAHOGANY_BENCH, ModItems.MODERN_BENCH, ModItems.WIZARD_COUCH, ModItems.DESERT_CHAIR, ModItems.BOOKSHELF_TALL_1, ModItems.INDUSTRIAL_PIPE, ModItems.TOPIARY_TREE, ModItems.OBSIDIAN_VASE, ModItems.SINGING_STONE, ModItems.SLOTH_SKELETON_LEFT, ModItems.SLOTH_SKELETON_MIDDLE, ModItems.SLOTH_SKELETON_RIGHT, ModItems.SKELETON_DISPLAY, ModItems.JOJA_CRATE, ModItems.STACKED_JOJA_CRATES, ModItems.JOJA_VAULT, ModItems.JOJA_COLA_TEA_TABLE, ModItems.LARGE_JOJA_CRATE, ModItems.JOJA_SHOPPING_CART, ModItems.CASH_REGISTER, ModItems.JOJA_COLA_CANS, ModItems.JOJA_VENDING_MACHINE, ModItems.SCARECROW_5, ModItems.SCARECROW_6, ModItems.SCARECROW_8, ModItems.SCARECROW_9, ModItems.SODA_MACHINE, ModItems.FRIDGE, ModItems.JOJA_COLA_FRIDGE, ModItems.CATALOGUE_CAULDRON, ModItems.WIZARD_STUDY, ModItems.WIZARD_TEA_TABLE, ModItems.SMALL_BOOK_STACK, ModItems.BOOK_STACK, ModItems.LARGE_BOOK_STACK, ModItems.SMALL_BOOK_PILE, ModItems.BOOK_PILE, ModItems.LARGE_BOOK_PILE, ModItems.COUPLE_ELIXIRS, ModItems.ELIXIR_BUNDLE, ModItems.ELIXIR_TABLE, ModItems.LONG_ELIXIR_TABLE, ModItems.JUNIMO_POT, ModItems.SMALL_JUNIMO_POT, ModItems.JUNIMO_BAG, ModItems.JUNIMO_BUNDLE_DECOR, ModItems.JUNIMO_TEA_TABLE, ModItems.JUNIMO_PLAQUE, ModItems.RETRO_TEA_TABLE, ModItems.DECORATIVE_HATCH, ModItems.IRIDIUM_KROBUS, ModItems.WUMBUS_STATUE, ModItems.BOBO_STATUE, ModItems.BEAR_STATUE, ModItems.CHICKEN_DISPLAY, ModItems.SMALL_PLANT, ModItems.BIRD_HOUSE, ModItems.UPRIGHT_PIANO, ModItems.DARK_PIANO, ModItems.FOOD_PET_BOWL, ModItems.WATER_PET_BOWL, ModItems.DECORATIVE_BOWL, ModItems.BUDGET_TV, ModItems.AMBER_LEAF_PLANT, ModItems.ORANGE_BUD_PLANT, ModItems.WALL_CATALOGUE, ModItems.CLOTHESLINE, ModItems.DECORATIVE_SWORD, ModItems.WINE_TABLE, ModItems.SPIRITS_TABLE, ModItems.PLASTIC_LAWN_END_TABLE, ModItems.WALL_CACTUS, ModItems.TREE_COLUMN, ModItems.ELEGANT_VASE, ModItems.COAT_STAND, ModItems.STANDING_GEODE, ModItems.CERAMIC_PILLAR, ModItems.PILLAR, ModItems.BUTTERFLY_HUTCH, ModItems.BROCHURE_CABINET, ModItems.RADIO, ModItems.RETRO_CABINET, ModItems.CHINA_CABINET, ModItems.ARTIST_BOOKCASE, ModItems.MODERN_BOOKCASE, ModItems.DARK_BOOKCASE, ModItems.SHORT_BOOKCASE, ModItems.COFFEE_TABLE, ModItems.STONE_SLAB_TABLE, ModItems.DARK_TABLE, ModItems.LUAU_TABLE, ModItems.CANDY_TABLE, ModItems.PUZZLE_TABLE, ModItems.NEOLITHIC_TABLE, ModItems.WINTER_END_TABLE, ModItems.GRANDMOTHER_END_TABLE, ModItems.JOJA_TABLE, ModItems.JOJA_DRESSER, ModItems.LARGE_JUNIMO_HUT, ModItems.SMALL_JUNIMO_HUT, ModItems.LARGE_WIZARD_BOOKCASE, ModItems.WIZARD_BOOKCASE, ModItems.SHORT_WIZARD_BOOKCASE, ModItems.SMALL_WIZARD_BOOKCASE, ModItems.WIZARD_DRESSER, ModItems.JUNIMO_BOOKCASE, ModItems.JUNIMO_DRESSER, ModItems.RETRO_DRESSER, ModItems.RETRO_BOOKCASE, ModItems.JOJA_BOOKCASE, ModItems.JOJA_COFFEE_TABLE, ModItems.JOJA_END_TABLE, ModItems.WIZARD_TABLE, ModItems.WIZARD_END_TABLE, ModItems.WIZARD_CATALOGUE, ModItems.JUNIMO_TABLE, ModItems.JUNIMO_END_TABLE, ModItems.RETRO_TABLE, ModItems.RETRO_END_TABLE, ModItems.DESERT_END_TABLE, ModItems.DESERT_TABLE, ModItems.LUXURY_TABLE, ModItems.PUB_TABLE, ModItems.MODERN_END_TABLE, ModItems.MODERN_TEA_TABLE, ModItems.MODERN_TABLE, ModItems.MOON_TABLE, ModItems.SUN_TABLE, ModItems.BOUNTIFUL_DINING_TABLE, ModItems.MODERN_DINING_TABLE, ModItems.MAHOGANY_DINING_TABLE, ModItems.COUNTRY_CHAIR, ModItems.BREAKFAST_CHAIR, ModItems.ORNATE_WINDOW, ModItems.TRIANGLE_WINDOW, ModItems.CARVED_WINDOW, ModItems.METAL_WINDOW, ModItems.NEEDLEPOINT_FLOWER, ModItems.LITTLE_PHOTOS, ModItems.EXOTIC_PALACE, ModItems.DESERT_FLAGS, ModItems.SUN_DUNES, ModItems.MOUNTED_TROUT, ModItems.SQUID_KID_PAINTING, ModItems.A_NIGHT_ON_ECO_HILL, ModItems.JADE_HILLS, ModItems.BURNT_OFFERING, ModItems.PRIMAL_MOTION, ModItems.HIGHWAY_89, ModItems.SPIRES, ModItems.SUN_44, ModItems.SUN_45, ModItems.LITTLE_TREE, ModItems.THE_MUZZAMAROO, ModItems.PATHWAYS, ModItems.VANILLA_VILLA, ModItems.KITEMASTER_95, ModItems.DANCING_GRASS, ModItems.VGA_PARADISE, ModItems.WALLFLOWER_PAL, ModItems.CALICO_FALLS, ModItems.SKULL_POSTER, ModItems.JOJA_COLA_LIGHT, ModItems.BOAT_PAINTING, ModItems.VISTA_PAINTING, ModItems.WALL_BASKET, ModItems.JUNGLE_DECAL_A, ModItems.JUNGLE_DECAL_B, ModItems.JUNGLE_DECAL_C, ModItems.JUNGLE_DECAL_D, ModItems.CLOUDS_BANNER, ModItems.WINTER_BANNER, ModItems.MOONLIGHT_JELLIES_BANNER, ModItems.ICY_BANNER, ModItems.PASTEL_BANNER, ModItems.WALL_FLOWER, ModItems.SMALL_WALL_FLOWER, ModItems.CEILING_LEAVES_C, ModItems.CEILING_LEAVES_D, ModItems.CEILING_LEAVES_E, ModItems.CEILING_LEAVES_A, ModItems.CEILING_LEAVES_B, ModItems.PYRAMID_DECAL, ModItems.JADE_HILLS_EXTENDED, ModItems.PIG_PAINTING, ModItems.WITCH_BROOM, ModItems.HANGING_FISH, ModItems.BLUEBERRIES_PAINTING, ModItems.ART_PHOTO, ModItems.ART_PHOTO_2, ModItems.PIERRE_SIGN, ModItems.SAMS_SKATEBOARD, ModItems.JOJA_COLA_PAINTING, ModItems.MORRIS_PORTRAIT, ModItems.JOJA_HQ_PAINTING, ModItems.SMALL_ELIXIR_SHELF, ModItems.ELIXIR_SHELF, ModItems.SMALL_STACKED_ELIXIR_SHELF, ModItems.STACKED_ELIXIR_SHELF, ModItems.RUNES_PAINTING, ModItems.WIZARD_TOWER_PAINTING, ModItems.VOID_SWIRLS, ModItems.WIZARD_WALL_BOOKSHELF, ModItems.WIZARD_GLYPH, ModItems.JUNIMO_HUT_PAINTING, ModItems.JUNIMO_STARDROP_PAINTING, ModItems.JUNIMO_LITTLE_BUDDIES, ModItems.JUNIMO_COMMUNITY_CENTER, ModItems.JUNIMO_WALL_PLAQUE, ModItems.ABIGAIL_PORTRAIT, ModItems.EMILY_PORTRAIT, ModItems.HALEY_PORTRAIT, ModItems.LEAH_PORTRAIT, ModItems.MARU_PORTRAIT, ModItems.PENNY_PORTRAIT, ModItems.ALEX_PORTRAIT, ModItems.ELLIOTT_PORTRAIT, ModItems.HARVEY_PORTRAIT, ModItems.SAM_PORTRAIT, ModItems.SEBASTIAN_PORTRAIT, ModItems.SHANE_PORTRAIT, ModItems.KROBUS_PORTRAIT, ModItems.JUNIMO_WALL_STAR, ModItems.JUNIMO_BULLETIN_BOARD, ModItems.LEAFY_WALL_PANEL, ModItems.LIGHT_LEAFY_WALL_PANEL, ModItems.DARK_LEAFY_WALL_PANEL, ModItems.RETRO_BANNER, ModItems.GROOVY_PAINTING, ModItems.ABSTRACT_PAINTING, ModItems.STARSHIP_PAINTING, ModItems.BINARY_PAINTING, ModItems.CHECKERS_PAINTING, ModItems.UFO_PAINTING, ModItems.JOJA_J_PAINTING, ModItems.JOJA_COLA_ORNAMENT, ModItems.DECORATIVE_WIZARD_DOOR, ModItems.DECORATIVE_JUNIMO_DOOR, ModItems.DECORATIVE_RETRO_DOOR, ModItems.DECORATIVE_DOOR_1, ModItems.DECORATIVE_DOOR_2, ModItems.DECORATIVE_DOOR_3, ModItems.DECORATIVE_DOOR_4, ModItems.DECORATIVE_DOOR_5, ModItems.DECORATIVE_DOOR_6, ModItems.WALL_CLOCK, ModItems.DECORATIVE_SHOVEL, ModItems.DECORATIVE_JOJA_DOOR, ModItems.JOJA_WALL_J, ModItems.CEILING_FLAGS, ModItems.MONSTER_DANGLERS, ModItems.HANGING_SHIELD, ModItems.MINERS_CREST, ModItems.LARGE_LIGHT_STRING, ModItems.DECORATIVE_AXE, ModItems.FIRST_PAINTING, ModItems.DARK_THRONE, ModItems.CARVED_DINING_CHAIR, ModItems.PLUSH_SEAT)) {
            ItemProperties.register(item.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) > 0 ? 1 : 0);
        }
        for (var asset : com.stardew.craft.gingerisland.GingerIslandAssets.blocks()) {
            var item = com.stardew.craft.gingerisland.GingerIslandBlocks.get(asset.id()).asItem();
            if (asset.id().equals("ginger_tropical_chair") || asset.id().equals("ginger_volcano_photo")
                    || asset.id().equals("ginger_foliage_print") || asset.id().equals("ginger_physics_101")
                    || asset.id().equals("ginger_lifesaver")) {
                ItemProperties.register(item, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "upholstery"),
                        (stack, level, entity, seed) -> com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) > 0 ? 1 : 0);
            }
            if (!com.stardew.craft.gingerisland.GingerIslandVariantStacks.supports(item)) continue;
            ItemProperties.register(item, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                    com.stardew.craft.gingerisland.GingerIslandVariantStacks.MODEL_PROPERTY),
                    (stack, level, entity, seed) -> com.stardew.craft.gingerisland.GingerIslandVariantStacks.modelValue(stack));
        }
        for (var item : java.util.List.of(ModItems.CALICO_JACK_TABLE.get(), ModItems.ARCADE_MACHINE.get(), ModItems.KITCHEN_COUNTER.get(), ModItems.WALL_KITCHEN_CABINET.get(), ModItems.CARVED_DINING_CHAIR.get(), ModItems.PLUSH_SEAT.get(), ModItems.DECORATIVE_LADDER.get(), ModItems.WALNUT_BENCH.get(), ModItems.OAK_END_TABLE.get(), ModItems.WALNUT_END_TABLE.get(), ModItems.BIRCH_END_TABLE.get(), ModItems.OAK_TEA_TABLE.get(), ModItems.WALNUT_TABLE.get(), ModItems.OAK_DRESSER.get(), ModItems.WALNUT_DRESSER.get(), ModItems.DRESSER_2.get(), ModItems.REDWOOD_DRESSER.get())) {
            ItemProperties.register(item, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "furniture_style"),
                    (stack, level, entity, seed) -> com.stardew.craft.block.decor.FurnitureStyle.of(stack));
        }
        ItemProperties.register(ModItems.CALICO_JACK_TABLE.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "high_stakes"),
                (stack, level, entity, seed) -> Boolean.TRUE.equals(stack.getOrDefault(
                        net.minecraft.core.component.DataComponents.BLOCK_STATE, net.minecraft.world.item.component.BlockItemStateProperties.EMPTY)
                        .get(com.stardew.craft.block.casino.CalicoJackTableBlock.HIGH_STAKES)) ? 1 : 0);
        ItemProperties.register(ModItems.JOJA_ENTRY.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"joja_entry_season"),
                (stack, level, entity, seed) -> com.stardew.craft.client.model.terrain.TerrainSeasonTextures.currentTextureSet());
        ItemProperties.register(ModItems.JOJA_WALL_SIGN.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "joja_sign_style"),
                (stack, level, entity, seed) -> com.stardew.craft.block.decor.JojaWallSignBlock.itemStyle(stack).ordinal());
        ItemProperties.register(ModItems.MINE_CHEST.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_chest_special"),
                (stack, level, entity, seed) -> Boolean.TRUE.equals(stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                        net.minecraft.world.item.component.BlockItemStateProperties.EMPTY).get(com.stardew.craft.block.mine.MineChestBlock.SPECIAL)) ? 1 : 0);
        ItemProperties.register(ModItems.MINE_COAL_BACKPACK.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_backpack_variant"),
                (stack, level, entity, seed) -> {
                    var saved = stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                            net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
                    int theme = Boolean.TRUE.equals(saved.get(com.stardew.craft.block.mine.MineCoalBackpackBlock.DESERT)) ? 2
                            : Boolean.TRUE.equals(saved.get(com.stardew.craft.block.mine.MineCoalBackpackBlock.DARK)) ? 1 : 0;
                    return theme * 2 + (Boolean.TRUE.equals(saved.get(com.stardew.craft.block.mine.MineCoalBackpackBlock.OPEN)) ? 1 : 0);
                });
        ItemProperties.register(ModItems.MINE_STEP_STONE.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_step_stone_theme"),
                (stack, level, entity, seed) -> com.stardew.craft.item.MineStepStoneItem.theme(stack).ordinal() / 7.0F);
        ItemProperties.register(ModItems.MINE_CANOPY.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "prehistoric_canopy"),
                (stack, level, entity, seed) -> {
                    var saved = stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                            net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
                    if (!Boolean.TRUE.equals(saved.get(com.stardew.craft.block.mine.MineCanopyBlock.PREHISTORIC))) return 0;
                    return Integer.valueOf(1).equals(saved.get(com.stardew.craft.block.mine.MineCanopyBlock.VARIANT)) ? 1 : 0.5F;
                });
        ItemProperties.register(ModItems.MINE_MASONRY.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_masonry_slate"),
                (stack, level, entity, seed) -> {
                    var properties = stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                            net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
                    if (!Boolean.TRUE.equals(properties.get(com.stardew.craft.block.mine.MineMasonryBlock.SLATE))) return 0;
                    Integer wear = properties.get(com.stardew.craft.block.mine.MineMasonryBlock.VARIANT);
                    return wear != null && wear == 1 ? 1 : 0.5F;
                });
        ItemProperties.register(ModItems.MINE_LADDER.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_entrance_theme"),
                (stack, level, entity, seed) -> com.stardew.craft.item.MineEntranceItem.modelIndex(stack) / 9.0F);
        ItemProperties.register(ModItems.MINE_EXIT.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_exit_theme"),
                (stack, level, entity, seed) -> com.stardew.craft.item.MineExitItem.theme(stack).ordinal() / 7.0F);
        for (var item : java.util.List.of(ModItems.MINE_EXIT.get(), ModItems.MINE_STEP_STONE.get(), ModItems.ELEVATOR.get())) {
            ItemProperties.register(item, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_shale_approach"),
                    (stack, level, entity, seed) -> Boolean.TRUE.equals(stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                            net.minecraft.world.item.component.BlockItemStateProperties.EMPTY).get(com.stardew.craft.block.mine.MineExitBlock.SHALE)) ? 1 : 0);
        }
        ItemProperties.register(ModItems.MEDICAL_PRIVACY_SCREEN.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "medical_screen_desert"),
                (stack, level, entity, seed) -> com.stardew.craft.item.MedicalPrivacyScreenItem.desert(stack) ? 1 : 0);
        ItemProperties.register(ModItems.MINE_LAMP.get(), ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "mine_lamp_theme"),
                (stack, level, entity, seed) -> com.stardew.craft.item.MineLampItem.theme(stack).ordinal() / 7.0F);

		StardewCraft.LOGGER.info("Registering item properties");

		var castProperty = (net.minecraft.client.renderer.item.ClampedItemPropertyFunction) (stack, level, entity, seed) -> {
			if (!(entity instanceof Player player)) {
				return 0.0f;
			}

			// Prefer our own cast flag (drives first-person animation and can flip immediately client-side).
			if (stack.getItem() instanceof FishingRodItem) {
				boolean castActive = FishingRodItem.isCastActive(stack);
				if (castActive) {
					return 1.0f;
				}
			}

			// Fallback: derive from bobber state.
			return FishingRodItem.isBobberOut(player) ? 1.0f : 0.0f;
		};

		ItemProperties.register(ModItems.FISHING_ROD.get(), CAST, castProperty);
		ItemProperties.register(ModItems.TRAINING_ROD.get(), CAST, castProperty);
		ItemProperties.register(ModItems.FIBERGLASS_ROD.get(), CAST, castProperty);
		ItemProperties.register(ModItems.IRIDIUM_ROD.get(), CAST, castProperty);
		ItemProperties.register(ModItems.ADVANCED_IRIDIUM_ROD.get(), CAST, castProperty);

		// ── 法师塔指南针角度 ──
		var compassAngle = ResourceLocation.fromNamespaceAndPath("minecraft", "angle");
		final float[] lastAngle = {0f};

		var compassProperty = (net.minecraft.client.renderer.item.ClampedItemPropertyFunction)
				(stack, level, entity, seed) -> {
			if (entity == null || level == null) return 0f;

			// 只在主世界且有目标时指向；否则随机旋转
			boolean hasTarget = level.dimension() == net.minecraft.world.level.Level.OVERWORLD
					&& WizardTowerCompassItem.hasClientTarget();
			if (!hasTarget) {
				return hash(seed + (int)(level.getGameTime() / 20)) / 2147483647.0f * 0.5f + 0.5f;
			}

			double dx = WizardTowerCompassItem.getClientTargetX() + 0.5 - entity.getX();
			double dz = WizardTowerCompassItem.getClientTargetZ() + 0.5 - entity.getZ();
			// MC 坐标系：+X=东, +Z=南。atan2(-dx, dz) 使 0=南，顺时针增长，匹配 YRot。
			double targetAngle = Math.atan2(-dx, dz);
			// 玩家朝向（弧度，0=南，顺时针）
			double playerAngle = Math.toRadians(entity.getYRot());
			// 相对角度（目标相对于玩家视角的偏转）
			double relative = targetAngle - playerAngle;
			// 归一化到 [0, 1)：0=指前方（南），0.5=指背后（北）
			float angle = (float) Mth.positiveModulo(relative / (2.0 * Math.PI), 1.0);
			// 平滑
			float current = lastAngle[0];
			float diff = angle - current;
			if (diff > 0.5f) diff -= 1.0f;
			if (diff < -0.5f) diff += 1.0f;
			current += diff * 0.1f;
			current = (float) Mth.positiveModulo(current, 1.0);
			lastAngle[0] = current;
			return current;
		};

		ItemProperties.register(ModItems.WIZARD_TOWER_COMPASS.get(), compassAngle, compassProperty);
	}

	/** 简单的整数哈希（用于非星露谷维度时的随机旋转） */
	private static int hash(int x) {
		x = ((x >> 16) ^ x) * 0x45d9f3b;
		x = ((x >> 16) ^ x) * 0x45d9f3b;
		x = (x >> 16) ^ x;
		return x & 0x7FFFFFFF;
	}
}
