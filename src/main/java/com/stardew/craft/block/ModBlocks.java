package com.stardew.craft.block;

import com.stardew.craft.port.PortBlockProperties;
import com.stardew.craft.block.decor.WitchShrineBlock;

import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.NpcRoomSurfaceBlock;

import com.stardew.craft.block.tree.TreeMoss;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.cooking.CookingPlacedFoodBlock;
import com.stardew.craft.block.mine.CalicoStatueBlock;
import com.stardew.craft.block.utility.LegacyWallpaperBlock;
import com.stardew.craft.block.utility.WallpaperBlock;
import com.stardew.craft.deco.WallpaperStyles;
import com.stardew.craft.fluid.ModFluids;
import com.stardew.craft.tree.fruit.FruitTreeType;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 方块注册管理器
 */
public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StardewCraft.MODID);

    public static final DeferredBlock<com.stardew.craft.shop.PierreCheckout> PIERRE_CHECKOUT =
            BLOCKS.register("pierre_checkout", com.stardew.craft.shop.PierreCheckout::new);

    public static final DeferredBlock<com.stardew.craft.block.decor.PierRopeBlock> BEACH_PIER_ROPE =
            BLOCKS.register("beach_pier_rope", () -> new com.stardew.craft.block.decor.PierRopeBlock(
                    Block.Properties.of().strength(0.35F).sound(SoundType.WOOL).noCollission().noOcclusion()
                            .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    public static final DeferredBlock<com.stardew.craft.festival.NightMarketSmokeJarBlock> NIGHT_MARKET_SMOKE_JAR =
            BLOCKS.register("night_market_smoke_jar", com.stardew.craft.festival.NightMarketSmokeJarBlock::new);

    public static final DeferredBlock<com.stardew.craft.festival.PierBoatHullBlock> NIGHT_MARKET_PIER_BOAT =
            BLOCKS.register("night_market_pier_boat", com.stardew.craft.festival.PierBoatHullBlock::new);

    public static final DeferredBlock<com.stardew.craft.festival.CargoBoatHullBlock> NIGHT_MARKET_CARGO_BOAT =
            BLOCKS.register("night_market_cargo_boat", com.stardew.craft.festival.CargoBoatHullBlock::new);

    public static final DeferredBlock<com.stardew.craft.festival.MermaidBoatHullBlock> MERMAID_BOAT_HULL =
            BLOCKS.register("mermaid_boat_hull", com.stardew.craft.festival.MermaidBoatHullBlock::new);

    public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> MERMAID_BOAT_DOOR =
            BLOCKS.register("mermaid_boat_door", () -> new com.stardew.craft.block.decor.PaintedDoorBlock(
                    PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.WARPED_DOOR)
                            .lightLevel(state -> state.getValue(net.minecraft.world.level.block.DoorBlock.HALF)
                                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? 5 : 0)));

    public static final DeferredBlock<com.stardew.craft.festival.MagicBoatBlock> MAGIC_BOAT =
            BLOCKS.register("magic_boat_hull", com.stardew.craft.festival.MagicBoatBlock::new);
    public static final DeferredBlock<com.stardew.craft.festival.TravelingMerchantBoatBlock> TRAVELING_MERCHANT_BOAT =
            BLOCKS.register("traveling_merchant_boat_hull", com.stardew.craft.festival.TravelingMerchantBoatBlock::new);

    public static final DeferredBlock<com.stardew.craft.festival.DecorationBoatHullBlock> DECORATION_BOAT_HULL =
            BLOCKS.register("decoration_boat_hull", com.stardew.craft.festival.DecorationBoatHullBlock::new);

    public static final java.util.Map<String, DeferredBlock<Block>> SUBMARINE_HULL =
            com.stardew.craft.festival.nightmarket.SubmarineHull.register(BLOCKS);

    public static final DeferredBlock<com.stardew.craft.block.decor.SpousePatioPotBlock> SPOUSE_PATIO_POT =
            BLOCKS.register("spouse_patio_pot", com.stardew.craft.block.decor.SpousePatioPotBlock::new);

    public static final DeferredBlock<com.stardew.craft.block.decor.PatioMotorcycleBlock> PATIO_MOTORCYCLE =
            BLOCKS.register("patio_motorcycle", com.stardew.craft.block.decor.PatioMotorcycleBlock::new);

    public static final java.util.Map<String, com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock<Block>> GINGER_ISLAND =
            com.stardew.craft.gingerisland.GingerIslandBlocks.registerBlocks(BLOCKS);
    public static final DeferredBlock<com.stardew.craft.gingerisland.SoutheastBeachPassage> SOUTHEAST_DRIFTWOOD =
            BLOCKS.register("southeast_driftwood", com.stardew.craft.gingerisland.SoutheastBeachPassage::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateCoveDartboard> PIRATE_COVE_DARTBOARD =
            BLOCKS.register("pirate_cove_dartboard", com.stardew.craft.gingerisland.PirateCoveDartboard::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateWallGlow> PIRATE_WALL_GLOW =
            BLOCKS.register("pirate_wall_glow", com.stardew.craft.gingerisland.PirateWallGlow::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateFootboards> PIRATE_FOOTBOARDS =
            BLOCKS.register("pirate_footboards", com.stardew.craft.gingerisland.PirateFootboards::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateStandLamp> PIRATE_STAND_LAMP =
            BLOCKS.register("pirate_stand_lamp", com.stardew.craft.gingerisland.PirateStandLamp::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateRoastingSpit> PIRATE_ROASTING_SPIT =
            BLOCKS.register("pirate_roasting_spit", com.stardew.craft.gingerisland.PirateRoastingSpit::new);
    // Old saves and CaptainRoom's comparison template still contain these two block identities.
    static {
        BLOCKS.register("ginger_captain_cabin_shell", com.stardew.craft.gingerisland.LegacyCaptainRoomBlock::new);
        BLOCKS.register("ginger_island_shipwreck", com.stardew.craft.gingerisland.LegacyCaptainRoomBlock::new);
    }
    public static final DeferredBlock<com.stardew.craft.manager.SpringForestGoldPot> SPRING_FOREST_GOLD_POT =
            BLOCKS.register("spring_forest_gold_pot", com.stardew.craft.manager.SpringForestGoldPot::new);
    public static final DeferredBlock<com.stardew.craft.festival.desert.DesertCactusBlock> DESERT_CACTUS =
            BLOCKS.register("desert_cactus", com.stardew.craft.festival.desert.DesertCactusBlock::new);
    public static final DeferredBlock<com.stardew.craft.festival.desert.DesertFestivalSceneryBlock> DESERT_FESTIVAL_SCENERY =
            BLOCKS.register("desert_festival_scenery", com.stardew.craft.festival.desert.DesertFestivalSceneryBlock::new);
    public static final DeferredBlock<com.stardew.craft.festival.SpiritEveEffectBlock> SPIRIT_EVE_EFFECT =
            BLOCKS.register("spirit_eve_effect", com.stardew.craft.festival.SpiritEveEffectBlock::new);
    public static final DeferredBlock<com.stardew.craft.festival.WinterStarSceneryBlock> WINTER_STAR_SCENERY =
            BLOCKS.register("winter_star_scenery", com.stardew.craft.festival.WinterStarSceneryBlock::new);
    public static final DeferredBlock<com.stardew.craft.festival.IceFestivalSceneryBlock> ICE_FESTIVAL_SCENERY =
            BLOCKS.register("ice_festival_scenery", com.stardew.craft.festival.IceFestivalSceneryBlock::new);
    public static final DeferredBlock<com.stardew.craft.festival.SpiritEveSceneryBlock> SPIRIT_EVE_SCENERY =
            BLOCKS.register("spirit_eve_scenery", com.stardew.craft.festival.SpiritEveSceneryBlock::new);
    public static final DeferredBlock<com.stardew.craft.shop.DesertTraderCampBlock> DESERT_TRADER_CAMP =
            BLOCKS.register("desert_trader_camp", com.stardew.craft.shop.DesertTraderCampBlock::new);

    public static final DeferredBlock<com.stardew.craft.gingerisland.GingerIslandShipwreckBlock> COVE_WRECK =
            BLOCKS.register("cove_wreck", () -> new com.stardew.craft.gingerisland.GingerIslandShipwreckBlock(
                    Block.Properties.of().noOcclusion().strength(-1, 3600000).sound(SoundType.WOOD)
                            .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                    "stardewcraft:block/ginger_island/cove_wreck"));
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_PARTY_RUG =
            BLOCKS.register("pirate_party_rug", com.stardew.craft.gingerisland.PiratePartyFurnishing::rug);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_PARTY_SKIFF =
            BLOCKS.register("pirate_party_skiff", com.stardew.craft.gingerisland.PiratePartyFurnishing::skiff);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_WIDE_CASK =
            BLOCKS.register("pirate_wide_cask", com.stardew.craft.gingerisland.PiratePartyFurnishing::wideCask);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_PARTY_BARREL =
            BLOCKS.register("pirate_party_barrel", com.stardew.craft.gingerisland.PiratePartyFurnishing::narrowBarrel);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateLowCrate> PIRATE_LOW_CRATE =
            BLOCKS.register("pirate_low_crate", com.stardew.craft.gingerisland.PirateLowCrate::new);
    public static final DeferredBlock<com.stardew.craft.block.utility.ChairBlock> PIRATE_BANK_STOOL =
            BLOCKS.register("pirate_bank_stool", com.stardew.craft.gingerisland.PirateLowCrate::sceneStool);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateRoundshot> PIRATE_ROUNDSHOT =
            BLOCKS.register("pirate_roundshot", com.stardew.craft.gingerisland.PirateRoundshot::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyPalm> PIRATE_PARTY_PALM =
            BLOCKS.register("pirate_party_palm", com.stardew.craft.gingerisland.PiratePartyPalm::new);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_PARTY_CANNON =
            BLOCKS.register("pirate_party_cannon", com.stardew.craft.gingerisland.PiratePartyFurnishing::cannon);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_PARTY_FLAG =
            BLOCKS.register("pirate_party_flag", com.stardew.craft.gingerisland.PiratePartyFurnishing::flag);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PiratePartyFurnishing> PIRATE_PARTY_BAR =
            BLOCKS.register("pirate_party_bar", com.stardew.craft.gingerisland.PiratePartyFurnishing::bar);
    public static final DeferredBlock<com.stardew.craft.gingerisland.PirateTableLantern> PIRATE_TABLE_LANTERN =
            BLOCKS.register("pirate_table_lantern", com.stardew.craft.gingerisland.PirateTableLantern::new);
    public static final DeferredBlock<Block> LIT_COVE_BACKING = BLOCKS.register("lit_cove_backing",
            () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE)
                    .lootFrom(() -> net.minecraft.world.level.block.Blocks.BLACK_CONCRETE).lightLevel(state -> 12)) {
                @Override public net.minecraft.world.item.Item asItem() { return net.minecraft.world.item.Items.BLACK_CONCRETE; }
                @Override public String getDescriptionId() { return net.minecraft.world.level.block.Blocks.BLACK_CONCRETE.getDescriptionId(); }
            });
    public static final DeferredBlock<com.stardew.craft.gingerisland.ResortDoorBlock> RESORT_DOOR =
            BLOCKS.register("resort_door", com.stardew.craft.gingerisland.ResortDoorBlock::new);
    public static final DeferredBlock<com.stardew.craft.pet.PetBowlBlock> PET_BOWL_WOOD = BLOCKS.register("pet_bowl_wood", () -> new com.stardew.craft.pet.PetBowlBlock(Block.Properties.of().strength(1).sound(SoundType.WOOD).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "wood"));
    public static final DeferredBlock<com.stardew.craft.pet.PetBowlBlock> PET_BOWL_STONE = BLOCKS.register("pet_bowl_stone", () -> new com.stardew.craft.pet.PetBowlBlock(Block.Properties.of().strength(1).sound(SoundType.STONE).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stone"));
    public static final DeferredBlock<com.stardew.craft.pet.PetBowlBlock> PET_BOWL_HAY = BLOCKS.register("pet_bowl_hay", () -> new com.stardew.craft.pet.PetBowlBlock(Block.Properties.of().strength(1).sound(SoundType.GRASS).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "hay"));
    public static final Map<String, DeferredBlock<com.stardew.craft.block.decor.NaturalPlantBlock>> NATURAL_DECOR =
            com.stardew.craft.block.decor.NaturalDecorRegistry.blocks(BLOCKS);


        public static final DeferredBlock<com.stardew.craft.block.terrain.PlaygroundSandBlock> PLAYGROUND_SAND =
                        BLOCKS.register("playground_sand", () -> new com.stardew.craft.block.terrain.PlaygroundSandBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.SAND)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PlaygroundBlock> BIRD_SPRING_RIDER =
                        BLOCKS.register("bird_spring_rider", () -> new com.stardew.craft.block.decor.BirdSpringRiderBlock(
                                        Block.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.AsphaltRoadBlock> ASPHALT_ROAD =
                        BLOCKS.register("asphalt_road", () -> new com.stardew.craft.block.terrain.AsphaltRoadBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.RoadMarkingBlock> ROAD_DASH =
                        BLOCKS.register("road_dash", () -> new com.stardew.craft.block.terrain.RoadMarkingBlock(
                                        Block.Properties.of().noCollission().noOcclusion().instabreak().sound(SoundType.STONE)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.RoadMarkingBlock> ROAD_DOUBLE_LINE =
                        BLOCKS.register("road_double_line", () -> new com.stardew.craft.block.terrain.RoadMarkingBlock(
                                        Block.Properties.of().noCollission().noOcclusion().instabreak().sound(SoundType.STONE)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainGrassBlock> GRASS_BLOCK =
                        BLOCKS.register("grass_block", () -> new com.stardew.craft.block.terrain.VariedTerrainGrassBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainDirtBlock> DIRT =
                        BLOCKS.register("dirt", () -> new com.stardew.craft.block.terrain.TerrainDirtBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.HardSoilBlock> HARD_SOIL =
                        BLOCKS.register("hard_soil", () -> new com.stardew.craft.block.terrain.HardSoilBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).strength(1.0F)));
        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainFarmlandBlock.Infertile> INFERTILE_FARMLAND =
                        BLOCKS.register("infertile_farmland", () -> new com.stardew.craft.block.terrain.TerrainFarmlandBlock.Infertile(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.FARMLAND)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainSandBlock> SAND =
                        BLOCKS.register("sand", () -> new com.stardew.craft.block.terrain.TerrainSandBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.SAND)));
        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainFarmlandBlock.Sandy> SANDY_FARMLAND =
                        BLOCKS.register("sandy_farmland", () -> new com.stardew.craft.block.terrain.TerrainFarmlandBlock.Sandy(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.FARMLAND).mapColor(MapColor.SAND).sound(SoundType.SAND)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainFarmlandBlock> FARMLAND =
                        BLOCKS.register("farmland", () -> new com.stardew.craft.block.terrain.TerrainFarmlandBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.FARMLAND)));

        public static final DeferredBlock<com.stardew.craft.block.decor.BlacksmithToolDecorBlock> LEANING_SHOVEL =
                        BLOCKS.register("leaning_shovel", () -> new com.stardew.craft.block.decor.BlacksmithToolDecorBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));
        public static final DeferredBlock<com.stardew.craft.block.decor.BlacksmithToolDecorBlock> OLD_PLANK =
                        BLOCKS.register("old_plank", () -> new com.stardew.craft.block.decor.BlacksmithToolDecorBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), false));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> ROAD_SIGN =
                        BLOCKS.register("road_sign", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/road_sign"));

        public static final DeferredBlock<com.stardew.craft.block.decor.RuralFenceBlock> RURAL_FENCE =
                        BLOCKS.register("rural_fence", () -> new com.stardew.craft.block.decor.RuralFenceBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.RuralFenceBlock> WOOD_FENCE =
                        BLOCKS.register("wood_fence", () -> new com.stardew.craft.block.decor.RuralFenceBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/wood_fence", com.stardew.craft.block.decor.RuralFenceBlock.Material.WOOD));

        public static final DeferredBlock<com.stardew.craft.block.decor.RuralFenceBlock> HARDWOOD_FENCE =
                        BLOCKS.register("hardwood_fence", () -> new com.stardew.craft.block.decor.RuralFenceBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/hardwood_fence", com.stardew.craft.block.decor.RuralFenceBlock.Material.HARDWOOD));

        public static final DeferredBlock<com.stardew.craft.block.decor.RuralFenceBlock> STONE_FENCE =
                        BLOCKS.register("stone_fence", () -> new com.stardew.craft.block.decor.RuralFenceBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.COBBLESTONE).noOcclusion().dynamicShape()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/stone_fence_post", com.stardew.craft.block.decor.RuralFenceBlock.Material.STONE));

        public static final DeferredBlock<com.stardew.craft.block.decor.RuralFenceBlock> IRON_FENCE =
                        BLOCKS.register("iron_fence", () -> new com.stardew.craft.block.decor.RuralFenceBlock(
                                PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BARS).requiresCorrectToolForDrops().noOcclusion().dynamicShape()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/iron_fence_post", com.stardew.craft.block.decor.RuralFenceBlock.Material.IRON));
        public static final DeferredBlock<com.stardew.craft.block.decor.FarmFenceGateBlock> FARM_GATE =
                        BLOCKS.register("farm_gate", () -> new com.stardew.craft.block.decor.FarmFenceGateBlock(
                                PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_FENCE_GATE).requiresCorrectToolForDrops().noOcclusion().dynamicShape()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.GardenPlanterBlock> GARDEN_PLANTER =
                        BLOCKS.register("garden_planter", () -> new com.stardew.craft.block.decor.GardenPlanterBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> BLUE_FLOWERPOT =
                        BLOCKS.register("blue_flowerpot", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                        Block.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.8F, 1.0F)
                                                .sound(SoundType.STONE).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/house/blue_flowerpot"));

        public static final DeferredBlock<com.stardew.craft.block.decor.BirdHouseBlock> BIRD_HOUSE = BLOCKS.register("bird_house",
                        () -> new com.stardew.craft.block.decor.BirdHouseBlock(Block.Properties.of().mapColor(MapColor.WOOD)
                                .sound(SoundType.WOOD).strength(0.8F, 1.6F).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        private static DeferredBlock<com.stardew.craft.block.decor.PaintedCounterPropBlock> registerPetDish(String id, String contents) {
                return BLOCKS.register(id, () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(0.5F).noOcclusion(),
                                "stardewcraft:block/pet/pet_bowl_wood_spring_" + contents,
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(4, 0, 4, 12, 1, 12),
                                        Block.box(4, 1, 3, 12, 4, 4), Block.box(4, 1, 12, 12, 4, 13),
                                        Block.box(3, 1, 4, 4, 4, 12), Block.box(12, 1, 4, 13, 4, 12),
                                        Block.box(3, 3, 2, 13, 4, 3), Block.box(3, 3, 13, 13, 4, 14),
                                        Block.box(2, 3, 3, 4, 4, 13), Block.box(12, 3, 3, 14, 4, 13))));
        }

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedCounterPropBlock> FOOD_PET_BOWL = registerPetDish("food_pet_bowl", "empty");
        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedCounterPropBlock> WATER_PET_BOWL = registerPetDish("water_pet_bowl", "full");
        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedBookcaseBlock.FourCells> CAT_TREE =
                        BLOCKS.register("cat_tree", () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.FourCells(
                                        Block.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).noOcclusion()
                                                .strength(0.8F, 1.6F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "cat_tree/original", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(4, 0, 2, 31, 3, 14), Block.box(9, 3, 7, 13, 18, 11),
                                                Block.box(7, 18, 5, 25, 20, 13), Block.box(9, 20, 7, 13, 27, 11),
                                                Block.box(5, 27, 4, 17, 29, 14), Block.box(5, 29, 12, 17, 31, 14),
                                                Block.box(5, 29, 7, 7, 30, 12), Block.box(16, 3, 4, 18, 15, 13),
                                                Block.box(28, 3, 4, 30, 15, 13), Block.box(18, 3, 11, 28, 15, 13),
                                                Block.box(15, 15, 3, 31, 17, 14), Block.box(20, 17, 8, 23, 18, 11),
                                                Block.box(6, 22, 6, 7, 27, 7), Block.box(5, 20, 5, 8, 22, 8))));

        public static final DeferredBlock<com.stardew.craft.block.decor.DogHouseBlock> DOG_HOUSE =
                        BLOCKS.register("dog_house", () -> new com.stardew.craft.block.decor.DogHouseBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.OldTireBlock> OLD_TIRE =
                        BLOCKS.register("old_tire", () -> new com.stardew.craft.block.decor.OldTireBlock(
                                        Block.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.8F).sound(SoundType.WOOL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.ManholeBlock> MANHOLE =
                        BLOCKS.register("manhole", () -> new com.stardew.craft.block.decor.ManholeBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).noOcclusion()
                                                .strength(3.0F, 6.0F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.WoodlandMemorialBlock> WOODLAND_MEMORIAL =
                        BLOCKS.register("woodland_memorial", com.stardew.craft.block.decor.WoodlandMemorialBlock::new);

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> TALL_GRAVESTONE =
                        BLOCKS.register("tall_gravestone", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/gravestones/spring/tall_gravestone"));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> SHORT_GRAVESTONE =
                        BLOCKS.register("short_gravestone", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/gravestones/spring/short_gravestone"));

        public static final DeferredBlock<com.stardew.craft.block.utility.OutdoorTableBlock> OUTDOOR_TABLE =
                        BLOCKS.register("outdoor_table", () -> new com.stardew.craft.block.utility.OutdoorTableBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.ParkBenchBlock> PARK_BENCH =
                        BLOCKS.register("park_bench", () -> new com.stardew.craft.block.decor.ParkBenchBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PlaygroundBlock> PLAYGROUND_SLIDE =
                        BLOCKS.register("playground_slide", () -> new com.stardew.craft.block.decor.PlaygroundBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));

        public static final DeferredBlock<com.stardew.craft.block.decor.PlaygroundBlock> CLIMBING_FRAME =
                        BLOCKS.register("climbing_frame", () -> new com.stardew.craft.block.decor.PlaygroundBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), false));

        public static final DeferredBlock<com.stardew.craft.block.decor.BooksellerDecorBlock> BOOKSELLER_STALL =
                        BLOCKS.register("bookseller_stall", () -> new com.stardew.craft.block.decor.BooksellerDecorBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), false));
        public static final DeferredBlock<com.stardew.craft.block.decor.BooksellerDecorBlock> BOOKSELLER_BALLOON =
                        BLOCKS.register("bookseller_balloon", () -> new com.stardew.craft.block.decor.BooksellerDecorBlock(
                                        Block.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0F).sound(SoundType.WOOL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));

        public static final DeferredBlock<com.stardew.craft.block.decor.BlacksmithVentilatorBlock> BLACKSMITH_VENTILATOR =
                        BLOCKS.register("blacksmith_ventilator", () -> new com.stardew.craft.block.decor.BlacksmithVentilatorBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.JojaBillboardBlock> JOJA_BILLBOARD =
                        BLOCKS.register("joja_billboard", () -> new com.stardew.craft.block.decor.JojaBillboardBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.FacadePlaqueBlock> CINEMA_TICKET_PLAQUE =
                        BLOCKS.register("cinema_ticket_plaque", () -> new com.stardew.craft.block.decor.FacadePlaqueBlock(
                                Block.Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/facade/cinema_ticket_plaque/body", -8, 0, 9, 24, 16));

        public static final DeferredBlock<com.stardew.craft.block.decor.FacadePlaqueBlock> JOJA_CLOSED_NOTICE =
                        BLOCKS.register("joja_closed_notice", () -> new com.stardew.craft.block.decor.FacadePlaqueBlock(
                                Block.Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/facade/joja_closed_notice/body", 0, 1, 13, 32, 15));

        public static final DeferredBlock<com.stardew.craft.block.decor.CinemaTrafficConeBlock> CINEMA_TRAFFIC_CONE =
                        BLOCKS.register("cinema_traffic_cone", () -> new com.stardew.craft.block.decor.CinemaTrafficConeBlock());

        public static final DeferredBlock<com.stardew.craft.block.decor.JojaFacadeVentBlock> JOJA_FACADE_VENT =
                        BLOCKS.register("joja_facade_vent", () -> new com.stardew.craft.block.decor.JojaFacadeVentBlock());

        public static final DeferredBlock<com.stardew.craft.block.decor.HangingFacadeSignBlock> JOJA_WAREHOUSE_PLAQUE =
                        BLOCKS.register("joja_warehouse_plaque", () -> new com.stardew.craft.block.decor.HangingFacadeSignBlock(Block.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.5F).sound(SoundType.METAL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/facade/joja_warehouse_plaque/body"));

        public static final DeferredBlock<com.stardew.craft.block.decor.HangingFacadeSignBlock> COMMUNITY_TOWN_PLAQUE =
                        BLOCKS.register("community_town_plaque", () -> new com.stardew.craft.block.decor.HangingFacadeSignBlock(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/facade/community_town_plaque/body"));

        public static final DeferredBlock<com.stardew.craft.block.decor.FacadePlaqueBlock> JOJA_WAREHOUSE_LOUVER =
                        BLOCKS.register("joja_warehouse_louver", () -> new com.stardew.craft.block.decor.FacadePlaqueBlock(
                                Block.Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/facade/joja_warehouse_louver/body", -16, 0, 11, 32, 16));

        public static final DeferredBlock<com.stardew.craft.block.decor.CinemaBillboardBlock> CINEMA_BILLBOARD =
                        BLOCKS.register("cinema_billboard", com.stardew.craft.block.decor.CinemaBillboardBlock::new);

        public static final DeferredBlock<com.stardew.craft.block.decor.IceCreamStandBlock> ICE_CREAM_STAND =
                        BLOCKS.register("ice_cream_stand", () -> new com.stardew.craft.block.decor.IceCreamStandBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .strength(2.0F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PlazaDisplayBlock> PLAZA_DISPLAY =
                        BLOCKS.register("plaza_display", () -> new com.stardew.craft.block.decor.PlazaDisplayBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion()
                                                .strength(2.0F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.ParkedVehicleBlock> BUS =
                        BLOCKS.register("bus", () -> new com.stardew.craft.block.decor.ParkedVehicleBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));

        public static final DeferredBlock<com.stardew.craft.block.decor.ParkedVehicleBlock> MAYOR_PICKUP =
                        BLOCKS.register("mayor_pickup", () -> new com.stardew.craft.block.decor.ParkedVehicleBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), false));

        public static final DeferredBlock<com.stardew.craft.block.decor.ParkedVehicleBlock> JOJA_TRUCK =
                        BLOCKS.register("joja_truck", () -> new com.stardew.craft.block.decor.ParkedVehicleBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "joja_truck"));
        public static final DeferredBlock<com.stardew.craft.block.decor.ParkedVehicleBlock> CINEMA_SEDAN =
                        BLOCKS.register("cinema_sedan", () -> new com.stardew.craft.block.decor.ParkedVehicleBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "cinema_sedan"));

        public static final DeferredBlock<com.stardew.craft.block.decor.DoubleSwingBlock> DOUBLE_SWING =
                        BLOCKS.register("double_swing", () -> new com.stardew.craft.block.decor.DoubleSwingBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.ParkFountainBlock> PARK_FOUNTAIN =
                        BLOCKS.register("park_fountain", () -> new com.stardew.craft.block.decor.ParkFountainBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CommunityFishTankBlock> COMMUNITY_FISH_TANK =
            BLOCKS.register("community_fish_tank", () -> new com.stardew.craft.communitycenter.block.CommunityFishTankBlock(
                Block.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(1.5F, 6F).sound(SoundType.STONE).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedFishTankBlock> MODERN_FISH_TANK =
                        BLOCKS.register("modern_fish_tank", () -> new com.stardew.craft.block.decor.PaintedFishTankBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        com.stardew.craft.block.decor.LargeFishTankBlock.Design.MODERN));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedFishTankBlock> JUNGLE_FISH_TANK =
                        BLOCKS.register("jungle_fish_tank", () -> new com.stardew.craft.block.decor.PaintedFishTankBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        com.stardew.craft.block.decor.LargeFishTankBlock.Design.JUNGLE));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedFishTankBlock> SMALL_FISH_TANK =
                        BLOCKS.register("small_fish_tank", () -> new com.stardew.craft.block.decor.PaintedFishTankBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        com.stardew.craft.block.decor.LargeFishTankBlock.Design.SMALL));

        public static final DeferredBlock<com.stardew.craft.block.decor.LargeFishTankBlock> LARGE_FISH_TANK =
                        BLOCKS.register("large_fish_tank", () -> new com.stardew.craft.block.decor.LargeFishTankBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.gingerisland.TropicalBedBlock> TROPICAL_SINGLE_BED =
                        BLOCKS.register("tropical_single_bed", () -> new com.stardew.craft.gingerisland.TropicalBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                false));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> MIDNIGHT_BEACH_BED =
                        BLOCKS.register("midnight_beach_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/midnight_beach_bed", false, 0, 10.25 / 16.0));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> MIDNIGHT_BEACH_DOUBLE_BED =
                        BLOCKS.register("midnight_beach_double_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/midnight_beach_double_bed", true, 1, 10.25 / 16.0));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> BLUE_PINSTRIPE_BED =
                        BLOCKS.register("blue_pinstripe_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/blue_pinstripe_bed", false));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> BLUE_PINSTRIPE_DOUBLE_BED =
                        BLOCKS.register("blue_pinstripe_double_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/blue_pinstripe_double_bed", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> DELUXE_RED_DOUBLE_BED =
                        BLOCKS.register("deluxe_red_double_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/deluxe_red_double_bed", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.BedDecorBlock> BIRCH_DOUBLE_BED =
                        BLOCKS.register("birch_double_bed", () -> new com.stardew.craft.block.decor.BedDecorBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/birch_double_bed", true, true));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> FISHER_DOUBLE_BED =
                        BLOCKS.register("fisher_double_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/fisher_double_bed", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> WIZARD_BED =
                        BLOCKS.register("wizard_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/wizard_bed", true, 1, 10.15 / 16.0));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> RETRO_BED =
                        BLOCKS.register("retro_bed", () -> new com.stardew.craft.block.decor.RetroBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> JUNIMO_BED =
                        BLOCKS.register("junimo_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/junimo_bed", true, 2, 10.15 / 16.0));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> JOJA_BED =
                        BLOCKS.register("joja_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/joja_bed", true, 1, 10.4 / 16.0));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> WILD_DOUBLE_BED =
                        BLOCKS.register("wild_double_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/wild_double_bed", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.ThreeRowBedBlock> MODERN_DOUBLE_BED =
                        BLOCKS.register("modern_double_bed", () -> new com.stardew.craft.block.decor.ThreeRowBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/decor/modern_double_bed", true));

        public static final DeferredBlock<com.stardew.craft.gingerisland.ExoticDoubleBedBlock> EXOTIC_DOUBLE_BED =
                        BLOCKS.register("exotic_double_bed", () -> new com.stardew.craft.gingerisland.ExoticDoubleBedBlock(
                                Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.LargeFishTankBlock> AQUATIC_SANCTUARY =
                        BLOCKS.register("aquatic_sanctuary", () -> new com.stardew.craft.block.decor.LargeFishTankBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), com.stardew.craft.block.decor.LargeFishTankBlock.Design.SANCTUARY));
        public static final DeferredBlock<com.stardew.craft.block.decor.LargeFishTankBlock> DELUXE_FISH_TANK =
                        BLOCKS.register("deluxe_fish_tank", () -> new com.stardew.craft.block.decor.LargeFishTankBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), com.stardew.craft.block.decor.LargeFishTankBlock.Design.DELUXE));

        public static final DeferredBlock<com.stardew.craft.block.decor.FishMarketCrateBlock> FISH_MARKET_CRATE =
                        BLOCKS.register("fish_market_crate", () -> new com.stardew.craft.block.decor.FishMarketCrateBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PlacedFishBlock> PLACED_FISH =
                        BLOCKS.register("placed_fish", () -> new com.stardew.craft.block.decor.PlacedFishBlock(
                                        Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(.1F).noCollission().noOcclusion()
                                                .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<NpcRoomSurfaceBlock> FISH_SHOP_WALL = BLOCKS.register("fish_shop_wall",
                        () -> new NpcRoomSurfaceBlock(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noLootTable()));
        public static final DeferredBlock<NpcRoomSurfaceBlock> FISH_SHOP_FLOOR = BLOCKS.register("fish_shop_floor",
                        () -> new NpcRoomSurfaceBlock(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noLootTable()));

        public static final DeferredBlock<MapDecorStaticBlock> FARMHOUSE_CRIB = BLOCKS.register("farmhouse_crib",
                        () -> new MapDecorStaticBlock(Block.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD)
                                        .strength(2.0F, 6.0F).noOcclusion().noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/farmhouse/crib"));

        public static final DeferredBlock<MapDecorStaticBlock> WEIGHT_BENCH = BLOCKS.register("weight_bench",
                        () -> new MapDecorStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.METAL).noOcclusion(),
                                        "stardewcraft:block/farmhouse/weight_bench", -7, 0, 2, 23, 19, 27));

        public static final DeferredBlock<MapDecorStaticBlock> HAND_WEIGHTS = BLOCKS.register("hand_weights",
                        () -> new MapDecorStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.METAL).noOcclusion(),
                                        "stardewcraft:block/farmhouse/hand_weights", 1, 0, 2, 15, 6, 15));

        public static final DeferredBlock<MapDecorStaticBlock> TRAINING_BALL = BLOCKS.register("training_ball",
                        () -> new MapDecorStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOL).noOcclusion(),
                                        "stardewcraft:block/farmhouse/training_ball", 2, 0, 2, 14, 12, 14));

        public static final DeferredBlock<MapDecorStaticBlock> ALEX_ROOM_GRIDBALL = BLOCKS.register("alex_room_gridball",
                        () -> new MapDecorStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOL).noOcclusion(),
                                        "stardewcraft:block/farmhouse/resting_gridball", 3, 0, 4, 13, 9, 12));

        // Permanent map furnishings, inspected through FishShop's tile actions.
        public static final DeferredBlock<com.stardew.craft.block.decor.FishShopBaitTrayBlock> FISH_SHOP_BAIT_TRAY =
                        BLOCKS.register("fish_shop_bait_tray", () -> new com.stardew.craft.block.decor.FishShopBaitTrayBlock(
                                        Block.Properties.of().strength(1.0F).sound(SoundType.METAL).noOcclusion().noLootTable()));
        public static final DeferredBlock<MapDecorStaticBlock> FISH_SHOP_TILL = BLOCKS.register("fish_shop_till",
                        () -> new MapDecorStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.METAL).noOcclusion().noLootTable(),
                                        "stardewcraft:block/fish_shop/till", 2, 0, 2, 14, 7, 12));
        public static final DeferredBlock<MapDecorStaticBlock> FISH_SHOP_TACKLE_BOX = BLOCKS.register("fish_shop_tackle_box",
                        () -> new MapDecorStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.METAL).noOcclusion().noLootTable(),
                                        "stardewcraft:block/fish_shop/tackle_box", 2, 0, 3, 14, 9, 12));

        public static final DeferredBlock<com.stardew.craft.block.decor.BobberStyleMachineBlock> BOBBER_STYLE_MACHINE =
                        BLOCKS.register("bobber_style_machine", () -> new com.stardew.craft.block.decor.BobberStyleMachineBlock(
                                        Block.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.TicketMachineBlock> TICKET_MACHINE =
                        BLOCKS.register("ticket_machine", () -> new com.stardew.craft.block.decor.TicketMachineBlock(
                                        Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(SoundType.METAL).noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/ticket_machine"));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainCliffBlock> CLIFF =
                        BLOCKS.register("cliff", () -> new com.stardew.craft.block.terrain.TerrainCliffBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TownPavingBlock> TOWN_PAVING =
                        BLOCKS.register("town_paving", () -> new com.stardew.craft.block.terrain.TownPavingBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.PalePavingBlock> PALE_PAVING =
                        BLOCKS.register("pale_paving", () -> new com.stardew.craft.block.terrain.PalePavingBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.SMOOTH_STONE)));

        public static final DeferredBlock<StairBlock> TOWN_PAVING_STAIRS = stairsFromAnyBlock("town_paving_stairs",
                        TOWN_PAVING, PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICK_STAIRS));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TownPavingBlock> PLAZA_RED_BRICKS =
                        BLOCKS.register("plaza_red_bricks", () -> new com.stardew.craft.block.terrain.TownPavingBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.OchreBricksBlock> OCHRE_BRICKS =
                        BLOCKS.register("ochre_bricks", () -> new com.stardew.craft.block.terrain.OchreBricksBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS)
                                                .mapColor(MapColor.TERRACOTTA_ORANGE)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainGrassBlock> DARK_GRASS_BLOCK =
                        BLOCKS.register("dark_grass_block", () -> new com.stardew.craft.block.terrain.TerrainGrassBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)));

                @SuppressWarnings("null")
                private static Block.Properties stoneProps(MapColor color, SoundType sound, float hardness) {
                return Block.Properties.of()
                                .mapColor(color)
                                .sound(sound)
                                .strength(hardness, 6.0F);
        }

                @SuppressWarnings("null")
                private static DeferredBlock<SlabBlock> slab(String name, Block.Properties props) {
                return BLOCKS.register(name, () -> new SlabBlock(props));
        }

                @SuppressWarnings("null")
                private static DeferredBlock<StairBlock> stairs(String name, DeferredBlock<Block> base, Block.Properties props) {
                return BLOCKS.register(name, () -> new com.stardew.craft.port.PortStairBlock(base.get().defaultBlockState(), props)); // PORT(1.20.1): 1.21.1 stairs do not forward ticks/use to the base block
        }

                @SuppressWarnings("null")
                private static DeferredBlock<StairBlock> stairsFromAnyBlock(String name, DeferredBlock<? extends Block> base, Block.Properties props) {
                return BLOCKS.register(name, () -> new com.stardew.craft.port.PortStairBlock(base.get().defaultBlockState(), props)); // PORT(1.20.1): 1.21.1 stairs do not forward ticks/use to the base block
        }

                @SuppressWarnings("null")
                private static DeferredBlock<WallBlock> wall(String name, Block.Properties props) {
                return BLOCKS.register(name, () -> new WallBlock(props));
        }

                @SuppressWarnings("null")
                private static DeferredBlock<FenceBlock> fence(String name, Block.Properties props) {
                return BLOCKS.register(name, () -> new FenceBlock(props));
        }

                @SuppressWarnings("null")
                private static DeferredBlock<FenceGateBlock> fenceGate(String name, Block.Properties props) {
                return BLOCKS.register(name, () -> new FenceGateBlock(props, WoodType.OAK));
        }

        private static Map<String, DeferredBlock<WallpaperBlock>> registerWallpaperStyles() {
                Map<String, DeferredBlock<WallpaperBlock>> blocks = new LinkedHashMap<>();
                for (String styleId : WallpaperStyles.allStyleIds()) {
                        blocks.put(styleId, BLOCKS.register(WallpaperStyles.registryPath(styleId),
                                        () -> new WallpaperBlock(Block.Properties.of()
                                                        .mapColor(MapColor.WOOL)
                                                        .sound(SoundType.WOOL)
                                                        .strength(0.8F, 1.0F), styleId)));
                }
                return Collections.unmodifiableMap(blocks);
        }

        public static DeferredBlock<WallpaperBlock> getWallpaperStyleBlock(String styleId) {
                return WALLPAPER_STYLES.getOrDefault(styleId, WALLPAPER_STYLES.get("0"));
        }

        private static final String[] PLACEABLE_COOKING_FOOD_IDS = {
                "cheese_cauliflower",
                "ice_cream",
                "pumpkin_soup",
                "tortilla",
                "rice_pudding",
                "eggplant_parmesan",
                "maki_roll",
                "sashimi",
                "autumn_s_bounty",
                "red_plate",
                "blueberry_tart",
                "popsicle",
                "baked_fish",
                "carp_surprise",
                "crispy_bass",
                "fish_taco",
                "salmon_dinner",
                "dish_o_the_sea",
                "seafoam_pudding",
                "omelet",
                "fried_egg",
                "fried_mushroom",
                "hashbrowns",
                "pancakes",
                "strange_bun",
                "complete_breakfast",
                "farmer_s_lunch",
                "lucky_lunch",
                "salad",
                "fried_calamari",
                "fried_chicken_fries",
                "pink_cake",
                "pizza",
                "survival_burger",
                "algae_soup",
                "bean_hotpot",
                "glazed_yams",
                "cranberry_sauce",
                "triple_shot_espresso",
                "vegetable_medley",
                "stuffing",
                "super_meal",
                "miner_s_treat",
                "roots_platter",
                "parsnip_soup",
                "rhubarb_pie",
                "chocolate_cake",
                "spaghetti",
                "tom_kha_soup",
                "fried_eel",
                "pepper_poppers",
                "bread",
                "cookie",
                "spicy_eel",
                "trout_soup"
        };

        private static Map<String, DeferredBlock<CookingPlacedFoodBlock>> registerPlacedCookingFoods() {
                LinkedHashMap<String, DeferredBlock<CookingPlacedFoodBlock>> foods = new LinkedHashMap<>();
                for (String itemId : PLACEABLE_COOKING_FOOD_IDS) {
                        foods.put(itemId, BLOCKS.register("placed_food_" + itemId,
                                        () -> new CookingPlacedFoodBlock(itemId, Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BROWN)
                                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak())));
                }
                foods.put("wine", BLOCKS.register("placed_food_wine",
                                () -> new com.stardew.craft.block.cooking.PlacedArtisanDrinkBlock("wine",
                                                Block.box(6.2, 0, 6.2, 9.8, 13.4, 9.8), Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                                .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                                .noCollission().noOcclusion().instabreak())));
                foods.put("juice", BLOCKS.register("placed_food_juice",
                                () -> new com.stardew.craft.block.cooking.PlacedArtisanDrinkBlock("juice",
                                                Block.box(4.8, 0, 4.8, 11.2, 9.6, 11.2), Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                                .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                                .noCollission().noOcclusion().instabreak())));
                foods.put("mead", BLOCKS.register("placed_food_mead",
                                () -> new com.stardew.craft.block.cooking.PlacedArtisanDrinkBlock("mead",
                                                net.minecraft.world.phys.shapes.Shapes.or(
                                                        Block.box(5.8, 0, 5.6, 10.2, 9.4, 10),
                                                        Block.box(6.8, 9.4, 6.7, 9.2, 13.4, 9.1),
                                                        Block.box(9.4, 3, 7.2, 11.8, 8.4, 8.6)), Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_YELLOW)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                                .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                                .noCollission().noOcclusion().instabreak())));
                return Collections.unmodifiableMap(foods);
        }

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainSlabBlock> GRASS_SLAB = BLOCKS.register("grass_slab",
                        () -> new com.stardew.craft.block.terrain.TerrainSlabBlock.Grass(Block.Properties.of().mapColor(MapColor.GRASS).sound(SoundType.GRASS).strength(0.6F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainStairBlock> GRASS_STAIRS = BLOCKS.register("grass_stairs",
                        () -> new com.stardew.craft.block.terrain.TerrainStairBlock.Grass(Block.Properties.of().mapColor(MapColor.GRASS).sound(SoundType.GRASS).strength(0.6F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainSlabBlock> DARK_GRASS_SLAB = BLOCKS.register("dark_grass_slab",
                        () -> new com.stardew.craft.block.terrain.TerrainSlabBlock.DarkGrass(Block.Properties.of().mapColor(MapColor.GRASS).sound(SoundType.GRASS).strength(0.6F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainStairBlock> DARK_GRASS_STAIRS = BLOCKS.register("dark_grass_stairs",
                        () -> new com.stardew.craft.block.terrain.TerrainStairBlock.DarkGrass(Block.Properties.of().mapColor(MapColor.GRASS).sound(SoundType.GRASS).strength(0.6F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainSlabBlock> DIRT_SLAB = BLOCKS.register("dirt_slab",
                        () -> new com.stardew.craft.block.terrain.TerrainSlabBlock.Dirt(Block.Properties.of().mapColor(MapColor.DIRT).sound(SoundType.GRAVEL).strength(0.5F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainStairBlock> DIRT_STAIRS = BLOCKS.register("dirt_stairs",
                        () -> new com.stardew.craft.block.terrain.TerrainStairBlock.Dirt(Block.Properties.of().mapColor(MapColor.DIRT).sound(SoundType.GRAVEL).strength(0.5F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainSlabBlock> SAND_SLAB = BLOCKS.register("sand_slab",
                        () -> new com.stardew.craft.block.terrain.TerrainSlabBlock.Sand(Block.Properties.of().mapColor(MapColor.SAND).sound(SoundType.SAND).strength(0.5F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainStairBlock> SAND_STAIRS = BLOCKS.register("sand_stairs",
                        () -> new com.stardew.craft.block.terrain.TerrainStairBlock.Sand(Block.Properties.of().mapColor(MapColor.SAND).sound(SoundType.SAND).strength(0.5F)));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainSlabBlock> CLIFF_SLAB = BLOCKS.register("cliff_slab",
                        () -> new com.stardew.craft.block.terrain.TerrainSlabBlock.Cliff(Block.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5F, 6.0F).requiresCorrectToolForDrops()));

        public static final DeferredBlock<com.stardew.craft.block.terrain.TerrainStairBlock> CLIFF_STAIRS = BLOCKS.register("cliff_stairs",
                        () -> new com.stardew.craft.block.terrain.TerrainStairBlock.Cliff(Block.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5F, 6.0F).requiresCorrectToolForDrops()));

        public static final Map<String, DeferredBlock<CookingPlacedFoodBlock>> PLACED_COOKING_FOODS = registerPlacedCookingFoods();

        public static DeferredBlock<CookingPlacedFoodBlock> getPlacedCookingFoodBlock(String itemId) {
                return PLACED_COOKING_FOODS.get(itemId);
        }

        public static final DeferredBlock<com.stardew.craft.block.decor.SupplyCrateBlock> SUPPLY_CRATE = BLOCKS.register("supply_crate",
                () -> new com.stardew.craft.block.decor.SupplyCrateBlock(Block.Properties.of().mapColor(MapColor.WOOD)
                        .strength(0.5F).sound(SoundType.WOOD).noOcclusion().noLootTable()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        // 自然/杂草
        @SuppressWarnings("null")
        public static final DeferredBlock<com.stardew.craft.block.decor.FarmTwigBlock> FARM_TWIG = BLOCKS.register("farm_twig",
                () -> new com.stardew.craft.block.decor.FarmTwigBlock(Block.Properties.of().mapColor(MapColor.WOOD)
                        .strength(0.5F).sound(SoundType.WOOD).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.weather.ecology.GreenRainWeedsBlock> GREEN_RAIN_WEEDS =
                        BLOCKS.register("green_rain_weeds", () -> new com.stardew.craft.weather.ecology.GreenRainWeedsBlock(
                                Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).noLootTable()));
        public static final DeferredBlock<com.stardew.craft.weather.ecology.GreenRainClumpBlock> GREEN_RAIN_CLUMP =
                        BLOCKS.register("green_rain_clump", () -> new com.stardew.craft.weather.ecology.GreenRainClumpBlock(
                                Block.Properties.of().mapColor(MapColor.PLANT).sound(SoundType.GRASS).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noLootTable()));
        public static final DeferredBlock<Block> WILD_WEEDS = BLOCKS.register("wild_weeds",
                        () -> new com.stardew.craft.block.nature.WildWeedsBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noCollission()
                                        .noOcclusion()
                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PASTURE_GRASS = BLOCKS.register("pasture_grass",
                        () -> new com.stardew.craft.block.nature.PastureGrassBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noCollission()
                                        .noOcclusion()
                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BLUE_PASTURE_GRASS = BLOCKS.register("blue_pasture_grass",
                        () -> new com.stardew.craft.block.nature.PastureGrassBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noCollission()
                                        .noOcclusion()
                                        .instabreak()));

        public static final DeferredBlock<Block> SMALL_BUSH = BLOCKS.register("small_bush",
                        () -> new com.stardew.craft.block.nature.SmallBushBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.2F)));

        public static final DeferredBlock<Block> BERRY_BUSH = BLOCKS.register("berry_bush",
                        () -> new com.stardew.craft.block.nature.BerryBushBlock(Block.Properties.of().dynamicShape()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.3F)));

        public static final DeferredBlock<Block> SHADOW_FOOTPRINT = BLOCKS.register("shadow_footprint",
                        () -> new com.stardew.craft.block.nature.ShadowFootprintBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noCollission()
                                        .noOcclusion()
                                        .instabreak()));

        public static final DeferredBlock<Block> MAGIC_WARP_CIRCLE = BLOCKS.register("magic_warp_circle",
                        () -> new com.stardew.craft.block.decor.MagicWarpCircleBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noCollission()
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()));

        public static final DeferredBlock<Block> DARK_TALISMAN_SEAL = BLOCKS.register("dark_talisman_seal",
                        () -> new com.stardew.craft.block.decor.DarkTalismanSealBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noCollission()
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()));

        /** Story-installed catalog; deliberately has no BlockItem or creative-tab entry. */
        public static final DeferredBlock<Block> WIZARD_BUILDING_CATALOG = BLOCKS.register("wizard_building_catalog",
                        () -> new com.stardew.craft.block.decor.WizardBuildingCatalogBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()));

        // ---- 采集物方块 (Forage blocks with cross model, drop corresponding items) ----
        private static final int SPRING = 0;
        private static final int SUMMER = 1;
        private static final int FALL = 2;
        private static final int WINTER = 3;

        @SuppressWarnings("null")
        private static Block.Properties forageProps(boolean expiresOutOfSeason) {
                Block.Properties properties = Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                        .noCollission()
                        .noOcclusion()
                        .instabreak();
                return expiresOutOfSeason ? properties.randomTicks() : properties;
        }
        @SuppressWarnings("null")
        private static DeferredBlock<Block> forage(String name) {
                return forage(name, new int[0]);
        }
        @SuppressWarnings("null")
        private static DeferredBlock<Block> forage(String name, int... seasons) {
                return BLOCKS.register("forage_" + name,
                        () -> (name.equals("coral") || name.equals("sea_urchin")
                                ? new com.stardew.craft.block.nature.TidalForageBlock(forageProps(false))
                                : new com.stardew.craft.block.nature.ForageBlock(forageProps(seasons.length > 0)))
                                .setDrop(() -> new net.minecraft.world.item.ItemStack(
                                        net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                                                new net.minecraft.resources.ResourceLocation("stardewcraft", name))))
                                .setAllowedSeasons(seasons));
        }

        // Spring forage
        public static final DeferredBlock<Block> FORAGE_WILD_HORSERADISH = forage("wild_horseradish", SPRING);
        public static final DeferredBlock<Block> FORAGE_DAFFODIL          = forage("daffodil", SPRING);
        public static final DeferredBlock<Block> FORAGE_LEEK              = forage("leek", SPRING);
        public static final DeferredBlock<Block> FORAGE_DANDELION         = forage("dandelion", SPRING);
        public static final DeferredBlock<Block> FORAGE_SPRING_ONION      = forage("spring_onion", SPRING);
        // Summer forage
        public static final DeferredBlock<Block> FORAGE_SPICE_BERRY       = forage("spice_berry", SUMMER);
        public static final DeferredBlock<Block> FORAGE_SWEET_PEA         = forage("sweet_pea", SUMMER);
        public static final DeferredBlock<Block> FORAGE_GRAPE             = forage("grape", SUMMER);
        public static final DeferredBlock<Block> FORAGE_FIDDLEHEAD_FERN   = forage("fiddlehead_fern", SUMMER);
        // Fall forage
        public static final DeferredBlock<Block> FORAGE_WILD_PLUM         = forage("wild_plum", FALL);
        public static final DeferredBlock<Block> FORAGE_HAZELNUT          = forage("hazelnut", FALL);
        public static final DeferredBlock<Block> FORAGE_BLACKBERRY        = forage("blackberry", FALL);
        // Winter forage
        public static final DeferredBlock<Block> FORAGE_WINTER_ROOT       = forage("winter_root", WINTER);
        public static final DeferredBlock<Block> FORAGE_CRYSTAL_FRUIT     = forage("crystal_fruit", WINTER);
        public static final DeferredBlock<Block> FORAGE_SNOW_YAM          = forage("snow_yam", WINTER);
        public static final DeferredBlock<Block> FORAGE_CROCUS            = forage("crocus", WINTER);
        public static final DeferredBlock<Block> FORAGE_HOLLY             = forage("holly", WINTER);
        // Cave / universal
        public static final DeferredBlock<Block> FORAGE_CAVE_CARROT       = forage("cave_carrot");
        // Beach
        public static final DeferredBlock<Block> FORAGE_NAUTILUS_SHELL    = forage("nautilus_shell", WINTER);
        public static final DeferredBlock<Block> FORAGE_CORAL             = forage("coral");
        public static final DeferredBlock<Block> FORAGE_RAINBOW_SHELL     = forage("rainbow_shell", SUMMER);
        public static final DeferredBlock<Block> FORAGE_SEA_URCHIN        = forage("sea_urchin");
        public static final DeferredBlock<Block> FORAGE_MUSSEL            = forage("mussel");
        public static final DeferredBlock<Block> FORAGE_COCKLE            = forage("cockle");
        public static final DeferredBlock<Block> FORAGE_OYSTER            = forage("oyster");
        public static final DeferredBlock<Block> FORAGE_SEAWEED           = forage("seaweed");
        // Desert / tropical
        public static final DeferredBlock<Block> FORAGE_COCONUT           = forage("coconut");
        public static final DeferredBlock<Block> FORAGE_CACTUS_FRUIT      = forage("cactus_fruit", SUMMER, FALL);
        // Mushrooms (cave)
        public static final DeferredBlock<Block> FORAGE_COMMON_MUSHROOM   = forage("common_mushroom", SPRING, SUMMER, FALL);
        public static final DeferredBlock<Block> FORAGE_RED_MUSHROOM      = forage("red_mushroom", SUMMER, FALL);
        public static final DeferredBlock<Block> FORAGE_PURPLE_MUSHROOM   = forage("purple_mushroom");
        public static final DeferredBlock<Block> FORAGE_MOREL             = forage("morel", SPRING);
        public static final DeferredBlock<Block> FORAGE_CHANTERELLE       = forage("chanterelle", FALL);
        public static final DeferredBlock<Block> LOOSE_DRAGON_TOOTH = BLOCKS.register("loose_dragon_tooth",
                () -> new com.stardew.craft.gingerisland.LooseDragonToothBlock(
                        Block.Properties.of().noCollission().noOcclusion().instabreak()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                .sound(net.minecraft.world.level.block.SoundType.BONE_BLOCK)));
        public static final DeferredBlock<Block> FORAGE_MAGMA_CAP         = forage("magma_cap");
        // Fruit Cave (SDV FarmCave fruit bats spawns)
        public static final DeferredBlock<Block> FORAGE_SALMONBERRY       = forage("salmonberry");
        public static final DeferredBlock<Block> FORAGE_APPLE             = forage("apple");
        public static final DeferredBlock<Block> FORAGE_APRICOT           = forage("apricot");
        public static final DeferredBlock<Block> FORAGE_ORANGE            = forage("orange");
        public static final DeferredBlock<Block> FORAGE_PEACH             = forage("peach");
        public static final DeferredBlock<Block> FORAGE_POMEGRANATE       = forage("pomegranate");
        public static final DeferredBlock<Block> FORAGE_MANGO             = forage("mango");

        // ---- 农场洞穴：蘑菇培养盆 ----
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MUSHROOM_BOX = BLOCKS.register("mushroom_box",
                        () -> new com.stardew.craft.block.farm.MushroomBoxBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()
                                        .noOcclusion()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ANIMAL_PRODUCE_SPOT = BLOCKS.register("animal_produce_spot",
                        () -> new com.stardew.craft.block.animal.AnimalProduceSpotBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noCollission()
                                        .noOcclusion()
                                        .instabreak()));

        public static final DeferredBlock<Block> FESTIVAL_BARREL_SMALL =
                        festivalProp("festival_barrel_small", SoundType.WOOD, 2, 0, 2, 14, 16, 14);
        public static final DeferredBlock<Block> FESTIVAL_BARREL_WIDE =
                        festivalProp("festival_barrel_wide", SoundType.WOOD, 4, 0, 0, 28, 16, 16);
        public static final DeferredBlock<Block> FESTIVAL_EGG_BASKET =
                        festivalProp("festival_egg_basket", SoundType.WOOD, 1, 0, 3, 15, 15, 13);
        public static final DeferredBlock<Block> FESTIVAL_BUNNY_PHOTO_BOARD =
                        festivalProp("festival_bunny_photo_board", SoundType.WOOD, 2, 0, 3, 14, 32, 12);
        public static final DeferredBlock<Block> FESTIVAL_FLOWER_BOWL =
                        festivalProp("festival_flower_bowl", SoundType.DECORATED_POT, 2, 0, 2, 14, 14, 14);
        /** Flower Dance (fest 167/199, also Luau): a staved tub, part 0 the tub, part 1 the crown above. */
        public static final DeferredBlock<Block> FESTIVAL_FLOWER_TUB = festivalParts("festival_flower_tub", new double[][][] {
                        {{1, 0, 1, 15, 16, 15}, {1, 0, 1, 15, 11, 15}},
                        {{2, 0, 2, 14, 10, 14}, null}});
        /** Flower Dance (fest 702-767): a round 2 x 2 tub; part = x + 2z + 4y in the front-north frame. */
        public static final DeferredBlock<Block> FESTIVAL_BIG_FLOWER_TUB = festivalParts("festival_big_flower_tub", new double[][][] {
                        {{1, 0, 1, 16, 16, 16}, {1, 0, 1, 16, 12, 16}}, {{0, 0, 1, 15, 16, 16}, {0, 0, 1, 15, 12, 16}},
                        {{1, 0, 0, 16, 16, 15}, {1, 0, 0, 16, 12, 15}}, {{0, 0, 0, 15, 16, 15}, {0, 0, 0, 15, 12, 15}},
                        {{2, 0, 2, 16, 15, 16}, null}, {{0, 0, 2, 14, 15, 16}, null},
                        {{2, 0, 0, 16, 15, 14}, null}, {{0, 0, 0, 14, 15, 14}, null}});

        private static DeferredBlock<Block> festivalParts(String name, double[][][] parts) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.festival.FestivalPartsPropBlock(
                                Block.Properties.of().sound(SoundType.WOOD).strength(-1, 3600000).noLootTable()
                                                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                parts));
        }

        private static DeferredBlock<Block> festivalProp(String name, SoundType sound, int x0, int y0, int z0, int x1, int y1, int z1) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                Block.Properties.of().sound(sound)
                                                .strength(-1, 3600000).noLootTable().noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/festival/" + name, x0, y0, z0, x1, y1, z1));
        }

        public static final DeferredBlock<Block> SQUID_FEST_PAVILION = BLOCKS.register("squid_fest_pavilion",
                        com.stardew.craft.festival.SquidFestPavilionBlock::new);

        public static final DeferredBlock<Block> TROUT_DERBY_PAVILION = BLOCKS.register("trout_derby_pavilion",
                        com.stardew.craft.festival.trout.TroutDerbyPavilionBlock::new);
        public static final DeferredBlock<Block> TROUT_DERBY_NOTICE = BLOCKS.register("trout_derby_notice",
                        () -> new com.stardew.craft.festival.trout.TroutDerbyNotice(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> DESERT_FISHING_BOARD = BLOCKS.register("desert_fishing_board",
                        () -> new com.stardew.craft.block.festival.DesertFishingBoardBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> EGG_FESTIVAL_STALL = BLOCKS.register("egg_festival_stall",
                        () -> new com.stardew.craft.block.festival.EggFestivalStallBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        /** Pierre's Luau stall: the Egg Festival stall's frame and counter under the Luau tiled roof (same parts). */
        public static final DeferredBlock<Block> LUAU_FESTIVAL_STALL = BLOCKS.register("luau_festival_stall",
                        () -> new com.stardew.craft.block.festival.EggFestivalStallBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> EGG_FESTIVAL_EGG = BLOCKS.register("egg_festival_egg",
                        () -> new com.stardew.craft.block.festival.EggFestivalEggBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noCollission()
                                        .noOcclusion()
                                        .instabreak()
                                        .noLootTable()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LARGE_STUMP = BLOCKS.register("large_stump",
                        () -> new com.stardew.craft.block.decor.ResourceClumpBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(5.0F, 6.0F)
                                        .noLootTable(),
                                        "stardewcraft:decor/common/large_stump",
                                        com.stardew.craft.block.decor.ResourceClumpBlock.RequiredTool.AXE,
                                        1,
                                        10.0F,
                                        () -> com.stardew.craft.item.ModItems.WOOD_HARD.get(),
                                        2,
                                        () -> com.stardew.craft.item.ModItems.MAHOGANY_SEED.get(),
                                        1,
                                        0.1D,
                                        com.stardew.craft.player.SkillType.FORAGING,
                                        25,
                                        -8.0D,
                                        -5.0D,
                                        27.0D,
                                        23.0D,
                                        23.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOLLOW_LOG = BLOCKS.register("hollow_log",
                        () -> new com.stardew.craft.block.decor.SecretWoodsEntranceLogBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(5.0F, 6.0F)
                                        .noLootTable(),
                                        "stardewcraft:decor/common/hollow_log",
                                        com.stardew.craft.block.decor.ResourceClumpBlock.RequiredTool.AXE,
                                        2,
                                        20.0F,
                                        () -> com.stardew.craft.item.ModItems.WOOD_HARD.get(),
                                        8,
                                        () -> com.stardew.craft.item.ModItems.MAHOGANY_SEED.get(),
                                        1,
                                        0.1D,
                                        com.stardew.craft.player.SkillType.FORAGING,
                                        25,
                                        -9.0D,
                                        -10.0D,
                                        20.0D,
                                        15.0D,
                                        30.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LARGE_BOULDER = BLOCKS.register("large_boulder",
                        () -> new com.stardew.craft.block.decor.ResourceClumpBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(6.0F, 6.0F)
                                        .noLootTable(),
                                        "stardewcraft:decor/common/large_boulder",
                                        com.stardew.craft.block.decor.ResourceClumpBlock.RequiredTool.PICKAXE,
                                        2,
                                        10.0F,
                                        () -> com.stardew.craft.item.ModItems.STONE.get(),
                                        15,
                                        null,
                                        0,
                                        -11.0D,
                                        -11.0D,
                                        29.0D,
                                        25.0D,
                                        32.0D));

        public static final DeferredBlock<com.stardew.craft.gingerisland.EastTentParcel> GUILD_BOOK_PARCEL =
                BLOCKS.register("guild_book_parcel", () -> new com.stardew.craft.gingerisland.EastTentParcel(
                        Block.Properties.of().sound(SoundType.WOOL).strength(-1F, 3600000F).noOcclusion().noLootTable(), true));

        public static final DeferredBlock<com.stardew.craft.gingerisland.EastTentParcel> EAST_TENT_PARCEL =
                BLOCKS.register("east_tent_parcel", () -> new com.stardew.craft.gingerisland.EastTentParcel(
                        Block.Properties.of().sound(SoundType.WOOL).strength(-1F, 3600000F).noOcclusion().noLootTable()));

        // 矿井
        // 说明：生存/冒险不可破坏（硬度 -1），创造模式可正常破坏。
        @SuppressWarnings("null")
        public static final DeferredBlock<com.stardew.craft.gingerisland.VolcanoTreasureBlock> VOLCANO_TREASURE =
                BLOCKS.register("volcano_treasure", () -> new com.stardew.craft.gingerisland.VolcanoTreasureBlock(
                        Block.Properties.of().sound(SoundType.METAL).strength(-1F, 3600000F).noOcclusion().noLootTable()));
        public static final DeferredBlock<com.stardew.craft.gingerisland.IslandWorkstationBlock> CALDERA_SUMMIT_FORGE =
                BLOCKS.register("caldera_summit_forge", () -> new com.stardew.craft.gingerisland.IslandWorkstationBlock(
                        Block.Properties.of().sound(SoundType.METAL).strength(-1F, 3600000F).noOcclusion().noLootTable(),
                        "stardewcraft:block/ginger_island/caldera_summit_forge",
                        com.stardew.craft.gingerisland.IslandWorkstationBlock.Kind.FORGE));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> CALDERA_CLIFF_CARVING =
                BLOCKS.register("caldera_cliff_carving", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                        Block.Properties.of().sound(SoundType.STONE).strength(-1F, 3600000F).noOcclusion().noLootTable(),
                        "stardewcraft:block/ginger_island/caldera_cliff_carving"));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> CALDERA_RIM_VINE =
                BLOCKS.register("caldera_rim_vine", () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(
                        Block.Properties.of().sound(SoundType.VINE).strength(-1F, 3600000F).noCollission().noOcclusion().noLootTable(),
                        "stardewcraft:block/ginger_island/caldera_rim_vine"));
        public static final DeferredBlock<com.stardew.craft.gingerisland.CaveCosmeticPlantBlock> VOLCANO_CAVE_FUNGUS =
                BLOCKS.register("volcano_cave_fungus", () -> new com.stardew.craft.gingerisland.CaveCosmeticPlantBlock(
                        Block.Properties.of().sound(SoundType.FUNGUS).strength(-1F).noCollission().noOcclusion().noLootTable()));
        public static final DeferredBlock<com.stardew.craft.gingerisland.CaveCosmeticPlantBlock> PREHISTORIC_PLANT =
                BLOCKS.register("prehistoric_plant", () -> new com.stardew.craft.gingerisland.CaveCosmeticPlantBlock(
                        Block.Properties.of().sound(SoundType.GRASS).strength(-1F).noCollission().noOcclusion().noLootTable()));
        public static final DeferredBlock<SlabBlock> CALDERA_CRUST_SLAB = slab("caldera_crust_slab",
                Block.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).sound(SoundType.STONE).strength(-1F, 3600000F).noLootTable());
        public static final DeferredBlock<Block> VOLCANO_SHOP_RUNNER = BLOCKS.register("volcano_shop_runner",
                () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                        Block.Properties.of().sound(SoundType.WOOL).strength(-1F, 3600000F).noLootTable().noOcclusion(),
                        "stardewcraft:block/ginger_island/volcano_shop_runner"));
        public static final DeferredBlock<Block> VOLCANO_SUPPLY_DRAIN = BLOCKS.register("volcano_supply_drain",
                () -> new Block(Block.Properties.of().sound(SoundType.STONE).strength(-1F, 3600000F).noLootTable()));
        public static final DeferredBlock<com.stardew.craft.gingerisland.WildGingerBlock> WILD_GINGER =
                BLOCKS.register("ginger_island_wild_ginger", () -> new com.stardew.craft.gingerisland.WildGingerBlock(
                        Block.Properties.of().sound(SoundType.CROP).strength(-1F, 0F).noCollission().noOcclusion()
                                .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<com.stardew.craft.gingerisland.IslandTraderBlock> ISLAND_TRADER =
                BLOCKS.register("island_trader_stall", () -> new com.stardew.craft.gingerisland.IslandTraderBlock(
                        Block.Properties.of().sound(SoundType.WOOD).strength(-1F,3600000F).noOcclusion().noLootTable()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<com.stardew.craft.gingerisland.VolcanoMerchantBlock> VOLCANO_MERCHANT =
                BLOCKS.register("volcano_merchant", () -> new com.stardew.craft.gingerisland.VolcanoMerchantBlock(
                        Block.Properties.of().sound(SoundType.WOOL).strength(-1F, 3600000F).noOcclusion().noLootTable()));
        public static final DeferredBlock<com.stardew.craft.gingerisland.VolcanoGatePartBlock> VOLCANO_RETURN_GATE =
                BLOCKS.register("volcano_return_gate", () -> new com.stardew.craft.gingerisland.VolcanoGatePartBlock(
                        Block.Properties.of().sound(SoundType.METAL).strength(-1F, 3600000F).noOcclusion().noLootTable()));

        public static final DeferredBlock<Block> MINE_BARRIER = BLOCKS.register("mine_barrier",
                        () -> new Block(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .strength(-1.0F, 3600000.0F)));

        // 矿井建筑外壳，与可采掘石头节点分开。
        public static final DeferredBlock<com.stardew.craft.block.mine.MineBlockedEntryBlock> MINE_BLOCKED_ENTRY = BLOCKS.register("mine_blocked_entry",
                        () -> new com.stardew.craft.block.mine.MineBlockedEntryBlock(Block.Properties.of()
                                        .mapColor(MapColor.WOOD).strength(-1.0F, 3600000.0F).sound(SoundType.WOOD)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.mine.SkullLobbyAssemblyBlock> SKULL_SHRINE_WALL = BLOCKS.register("skull_shrine_wall",
                        () -> new com.stardew.craft.block.mine.SkullLobbyAssemblyBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape().sound(SoundType.STONE)
                                        .lightLevel(state -> com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.emission(
                                                com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_SHRINE_WALL, state)),
                                        com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_SHRINE_WALL));

        public static final DeferredBlock<com.stardew.craft.block.mine.SkullLobbyAssemblyBlock> SKULL_SHRINE_ALTAR = BLOCKS.register("skull_shrine_altar",
                        () -> new com.stardew.craft.block.mine.SkullLobbyAssemblyBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape().sound(SoundType.STONE)
                                        .lightLevel(state -> com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.emission(
                                                com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_SHRINE_ALTAR, state)),
                                        com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_SHRINE_ALTAR));

        public static final DeferredBlock<com.stardew.craft.block.mine.SkullLobbyAssemblyBlock> SKULL_CAVERN_DOOR = BLOCKS.register("skull_cavern_door",
                        () -> new com.stardew.craft.block.mine.SkullLobbyAssemblyBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape().sound(SoundType.STONE)
                                        .lightLevel(state -> com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.emission(
                                                com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_CAVERN_DOOR, state)),
                                        com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_CAVERN_DOOR));

        public static final DeferredBlock<com.stardew.craft.block.mine.SkullLobbyAssemblyBlock> MINE_CHALLENGE_SHRINE = BLOCKS.register("mine_challenge_shrine",
                        () -> new com.stardew.craft.block.mine.SkullLobbyAssemblyBlock(Block.Properties.of().mapColor(MapColor.COLOR_BLUE)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape().sound(SoundType.STONE)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .lightLevel(state -> com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.emission(
                                                com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.MINE_CHALLENGE_SHRINE, state)),
                                        com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.MINE_CHALLENGE_SHRINE));

        public static final DeferredBlock<com.stardew.craft.block.mine.SkullLobbyAssemblyBlock> SKULL_WALL_BRAZIER = BLOCKS.register("skull_wall_brazier",
                        () -> new com.stardew.craft.block.mine.SkullLobbyAssemblyBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape().sound(SoundType.STONE)
                                        .lightLevel(state -> com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.emission(
                                                com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_WALL_BRAZIER, state)),
                                        com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_WALL_BRAZIER));

        public static final DeferredBlock<com.stardew.craft.block.mine.SkullLobbyAssemblyBlock> SKULL_STALAGMITE = BLOCKS.register("skull_stalagmite",
                        () -> new com.stardew.craft.block.mine.SkullLobbyAssemblyBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape().sound(SoundType.STONE)
                                        .lightLevel(state -> com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.emission(
                                                com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_STALAGMITE, state)),
                                        com.stardew.craft.block.mine.SkullLobbyAssemblyBlock.Kind.SKULL_STALAGMITE));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSerpentPillarBlock> MINE_SERPENT_PILLAR = BLOCKS.register("mine_serpent_pillar",
                        () -> new com.stardew.craft.block.mine.MineSerpentPillarBlock(Block.Properties.of()
                                        .mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSpiralColumnBlock> MINE_SPIRAL_COLUMN = BLOCKS.register("mine_spiral_column",
                        () -> new com.stardew.craft.block.mine.MineSpiralColumnBlock(Block.Properties.of()
                                        .mapColor(MapColor.SAND).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineDesertWallReliefBlock> MINE_DESERT_WALL_RELIEF = BLOCKS.register("mine_desert_wall_relief",
                        () -> new com.stardew.craft.block.mine.MineDesertWallReliefBlock(Block.Properties.of()
                                        .mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.METAL)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineIronWindowBlock> MINE_IRON_WINDOW = BLOCKS.register("mine_iron_window",
                        () -> new com.stardew.craft.block.mine.MineIronWindowBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0F).sound(SoundType.METAL)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineTimberSupportBlock> MINE_TIMBER_SUPPORT = BLOCKS.register("mine_timber_support",
                        () -> new com.stardew.craft.block.mine.MineTimberSupportBlock(Block.Properties.of()
                                        .mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> GREEN_PANEL_DOOR = BLOCKS.register("green_panel_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> RED_GLASS_DOOR = BLOCKS.register("red_glass_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.ShopGlassDoorBlock> SHOP_GLASS_DOOR = BLOCKS.register("shop_glass_door",
                        () -> new com.stardew.craft.block.decor.ShopGlassDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.CeilingPendantBlock> OWL_PENDANT = BLOCKS.register("owl_pendant",
                        () -> new com.stardew.craft.block.decor.CeilingPendantBlock(Block.Properties.of().strength(0.5F).noOcclusion().sound(SoundType.WOOD),
                                        "stardewcraft:block/decor/house/owl_pendant", 3, -4, 6, 13, 16, 10));
        public static final DeferredBlock<com.stardew.craft.block.decor.CeilingPendantBlock> HANGING_BASKET = BLOCKS.register("hanging_basket",
                        () -> new com.stardew.craft.block.decor.CeilingPendantBlock(Block.Properties.of().strength(0.5F).noOcclusion().sound(SoundType.WOOD),
                                        "stardewcraft:block/decor/house/hanging_basket", 2, -3, 4, 14, 16, 12));
        public static final DeferredBlock<net.minecraft.world.level.block.GlassBlock> PALE_BLUE_WINDOW_GLASS = BLOCKS.register("pale_blue_window_glass",
                        () -> new net.minecraft.world.level.block.GlassBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.GLASS)));

        public static final DeferredBlock<Block> PALE_CYAN_PLASTER = BLOCKS.register("pale_cyan_plaster",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.TERRACOTTA).mapColor(MapColor.COLOR_LIGHT_BLUE)));

        public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> TEAL_PAINTED_TIMBER = BLOCKS.register("teal_painted_timber",
                        () -> new net.minecraft.world.level.block.RotatedPillarBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).mapColor(MapColor.COLOR_CYAN)));

        public static final DeferredBlock<com.stardew.craft.gingerisland.QiRoomFixtures.WalnutDoor> QI_WALNUT_DOOR =
                BLOCKS.register("ginger_qi_walnut_door", () -> new com.stardew.craft.gingerisland.QiRoomFixtures.WalnutDoor(
                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_DOOR).strength(-1, 3600000).noLootTable()));
        public static final DeferredBlock<com.stardew.craft.gingerisland.QiRoomFixtures.GemShop> QI_GEM_SHOP =
                BLOCKS.register("ginger_qi_gem_shop", () -> new com.stardew.craft.gingerisland.QiRoomFixtures.GemShop(
                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).noOcclusion().strength(-1, 3600000)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noLootTable()));
        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> BLUE_GLASS_DOOR = BLOCKS.register("blue_glass_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<Block> GRAY_METAL_SIDING = BLOCKS.register("gray_metal_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).mapColor(MapColor.METAL)));
        public static final DeferredBlock<Block> JOJA_WAREHOUSE_SIDING = BLOCKS.register("joja_warehouse_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).mapColor(MapColor.COLOR_BLUE)));
        public static final DeferredBlock<Block> JOJA_MART_WALL = BLOCKS.register("joja_mart_wall",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.TERRACOTTA).mapColor(MapColor.COLOR_BLUE)));

        public static final DeferredBlock<Block> VIOLET_ASHLAR = BLOCKS.register("violet_ashlar",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<Block> VIOLET_COPING = BLOCKS.register("violet_coping",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<SlabBlock> VIOLET_COPING_SLAB = slab("violet_coping_slab",
                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE));
        public static final DeferredBlock<Block> VIOLET_COURSE = BLOCKS.register("violet_course",
                        () -> new com.stardew.craft.block.building.StoneCourseBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<Block> VIOLET_PAVING = BLOCKS.register("violet_paving",
                        () -> new com.stardew.craft.block.building.RoofPavingBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<Block> VIOLET_PEDIMENT = BLOCKS.register("violet_pediment",
                        () -> new com.stardew.craft.block.building.PedimentBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_GRILLE_LARGE = BLOCKS.register("hutch_grille_large",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock.NineCells(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/hutch_grille_large_"));
        public static final DeferredBlock<Block> HUTCH_TANK = BLOCKS.register("hutch_tank",
                        () -> new com.stardew.craft.block.building.HutchTankBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_TANK_PIPE = BLOCKS.register("hutch_tank_pipe",
                        () -> new com.stardew.craft.block.building.HutchPipeBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_HOOD = BLOCKS.register("hutch_hood",
                        () -> new com.stardew.craft.block.building.HutchHoodBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_ENTRY_WOOD = BLOCKS.register("hutch_entry_wood",
                        () -> new com.stardew.craft.block.building.HutchEntryBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_PLAQUE_LARGE = BLOCKS.register("hutch_plaque_large",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock.SixCells(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/hutch_plaque_large_"));
        public static final DeferredBlock<Block> HUTCH_FLUE = BLOCKS.register("hutch_flue",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock.TwelveCells(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/hutch_flue_"));
        public static final DeferredBlock<Block> HUTCH_ROOF_GRATE = BLOCKS.register("hutch_roof_grate",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock.NineCells(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/hutch_roof_grate_"));
        public static final DeferredBlock<Block> HUTCH_LID_NORTH = BLOCKS.register("hutch_lid_north",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock.SixCells(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/hutch_lid_north_"));
        public static final DeferredBlock<Block> HUTCH_LID_SOUTH = BLOCKS.register("hutch_lid_south",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock.SixCells(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/hutch_lid_south_"));
        public static final DeferredBlock<Block> HUTCH_DOOR_LARGE = BLOCKS.register("hutch_door_large",
                        () -> new com.stardew.craft.block.building.HutchDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR).noLootTable()));
        public static final DeferredBlock<Block> HUTCH_BASIN = BLOCKS.register("hutch_basin",
                        () -> new com.stardew.craft.block.building.HutchBasinBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_ELBOW = BLOCKS.register("hutch_elbow",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:hutch_elbow"));
        public static final DeferredBlock<Block> HUTCH_INNER_WINDOW = BLOCKS.register("hutch_inner_window",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:hutch_inner_window"));
        public static final DeferredBlock<Block> HUTCH_SCONCE = BLOCKS.register("hutch_sconce",
                        () -> new com.stardew.craft.block.building.BuildingDetailBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).lightLevel(state -> 14), "stardewcraft:hutch_sconce"));
        public static final DeferredBlock<Block> HUTCH_PLINTH = BLOCKS.register("hutch_plinth",
                        () -> new com.stardew.craft.block.building.HutchWallBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/hutch_plinth"));
        public static final DeferredBlock<Block> HUTCH_RIM = BLOCKS.register("hutch_rim",
                        () -> new com.stardew.craft.block.building.HutchWallBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/hutch_rim"));
        public static final DeferredBlock<Block> HUTCH_CAPITAL = BLOCKS.register("hutch_capital",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> HUTCH_THRESHOLD = BLOCKS.register("hutch_threshold",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> GRAY_BROWN_BRICKS = BLOCKS.register("gray_brown_bricks",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).mapColor(MapColor.TERRACOTTA_BROWN)));

        public static final DeferredBlock<Block> CHESTNUT_ROOF_TILES = BLOCKS.register("chestnut_roof_tiles",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS).mapColor(MapColor.TERRACOTTA_BROWN)));

        public static final DeferredBlock<Block> FOREST_GREEN_SIDING = BLOCKS.register("forest_green_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).mapColor(MapColor.COLOR_GREEN)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> BLACKSMITH_DOOR = BLOCKS.register("blacksmith_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> PURPLE_PANEL_DOOR = BLOCKS.register("purple_panel_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> LIBRARY_BOOK_SIGN = BLOCKS.register("library_book_sign",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/library_book_sign"));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> WALL_MAGNIFYING_GLASS = BLOCKS.register("wall_magnifying_glass",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.METAL).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/wall_magnifying_glass"));

        public static final DeferredBlock<com.stardew.craft.block.decor.TimberAwningBlock> TIMBER_AWNING = BLOCKS.register("timber_awning",
                        () -> new com.stardew.craft.block.decor.TimberAwningBlock(Block.Properties.of().strength(2.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> CREAM_SIDING = BLOCKS.register("cream_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).mapColor(MapColor.SAND)));

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CommunityCenterClockBlock> COMMUNITY_CENTER_CLOCK =
                        BLOCKS.register("community_center_clock", com.stardew.craft.communitycenter.block.CommunityCenterClockBlock::new);

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CommunityCenterEntranceBlock> CC_RESTORED_ENTRANCE =
                        BLOCKS.register("cc_restored_entrance", () -> new com.stardew.craft.communitycenter.block.CommunityCenterEntranceBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS)
                                                        .noOcclusion().noLootTable().strength(-1, 3600000).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> OLD_COMMUNITY_CENTER_SIDING = BLOCKS.register("old_community_center_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).mapColor(MapColor.TERRACOTTA_BROWN)));

        public static final DeferredBlock<Block> LAVENDER_SIDING = BLOCKS.register("lavender_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).mapColor(MapColor.COLOR_PURPLE)));

        public static final DeferredBlock<Block> TERRACOTTA_ROOF_TILES = BLOCKS.register("terracotta_roof_tiles",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS).mapColor(MapColor.TERRACOTTA_ORANGE)));

        public static final DeferredBlock<Block> DARK_BROWN_ROOF_TILES = BLOCKS.register("dark_brown_roof_tiles",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS).mapColor(MapColor.TERRACOTTA_BROWN)));

        public static final DeferredBlock<Block> IVORY_SIDING = BLOCKS.register("ivory_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS).mapColor(MapColor.SAND)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> BROWN_GLASS_DOOR = BLOCKS.register("brown_glass_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.PaintedDoorBlock> RED_BROWN_DOOR = BLOCKS.register("red_brown_door",
                        () -> new com.stardew.craft.block.decor.PaintedDoorBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_DOOR)));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> PIERRE_SIGN = BLOCKS.register("pierre_sign",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/pierre_sign", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> SALOON_SIGN = BLOCKS.register("saloon_sign",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/saloon_sign", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> CLINIC_SIGN = BLOCKS.register("clinic_sign",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/clinic_sign", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> FOOD_SPIRITS_SIGN = BLOCKS.register("food_spirits_sign",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/food_spirits_sign", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> SHIP_WHEEL_ORNAMENT = BLOCKS.register("ship_wheel_ornament",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/ship_wheel_ornament", true));

        public static final DeferredBlock<com.stardew.craft.block.decor.IridiumWallAnchorBlock> IRIDIUM_WALL_ANCHOR = BLOCKS.register("iridium_wall_anchor",
                        () -> new com.stardew.craft.block.decor.IridiumWallAnchorBlock(Block.Properties.of()
                                        .strength(3F, 6F).sound(SoundType.CHAIN).requiresCorrectToolForDrops().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorWallStaticBlock> SUN_WALL_ORNAMENT = BLOCKS.register("sun_wall_ornament",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/decor/house/sun_wall_ornament", true));

        public static final DeferredBlock<Block> GRAY_GREEN_MASONRY = BLOCKS.register("gray_green_masonry",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                                        .mapColor(MapColor.TERRACOTTA_LIGHT_GREEN)));

        public static final DeferredBlock<Block> GRAY_VIOLET_ROOF_TILES = BLOCKS.register("gray_violet_roof_tiles",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS)
                                        .mapColor(MapColor.TERRACOTTA_PURPLE)));

        public static final DeferredBlock<Block> BRICK_RED_ROOF_TILES = BLOCKS.register("brick_red_roof_tiles",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS)
                                        .mapColor(MapColor.TERRACOTTA_RED)));

        public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> BLUE_GRAY_TIMBER = BLOCKS.register("blue_gray_timber",
                        () -> new net.minecraft.world.level.block.RotatedPillarBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS)
                                                        .mapColor(MapColor.COLOR_CYAN)));

        public static final DeferredBlock<Block> PALE_BLUE_SIDING = BLOCKS.register("pale_blue_siding",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS)
                                        .mapColor(MapColor.COLOR_LIGHT_BLUE)));

        public static final DeferredBlock<Block> BLUE_PAINTED_PLANKS = BLOCKS.register("blue_painted_planks",
                        () -> new Block(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS)
                                        .mapColor(MapColor.COLOR_BLUE)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MinePlanksBlock> MINE_PLANKS = BLOCKS.register("mine_planks",
                        () -> new com.stardew.craft.block.mine.MinePlanksBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_PLANKS)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineMasonryBlock> MINE_MASONRY = BLOCKS.register("mine_masonry",
                        () -> new com.stardew.craft.block.mine.MineMasonryBlock(Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStepStoneBlock> MINE_STEP_STONE = BLOCKS.register("mine_step_stone",
                        () -> new com.stardew.craft.block.mine.MineStepStoneBlock(Block.Properties.of()
                                        .mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.STONE)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> GOLDEN_SMALL_CHEST = BLOCKS.register("golden_small_chest",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(MapColor.GOLD).strength(1.5F).sound(SoundType.METAL).noOcclusion(),
                                        "stardewcraft:block/decor/golden_small_chest", true));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineRailBlock> MINE_RAIL = BLOCKS.register("mine_rail",
                        () -> new com.stardew.craft.block.mine.MineRailBlock(Block.Properties.of()
                                        .mapColor(MapColor.METAL).strength(0.7F).sound(SoundType.METAL).noOcclusion().noCollission()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineRailCurveBlock> MINE_RAIL_CURVE = BLOCKS.register("mine_rail_curve",
                        () -> new com.stardew.craft.block.mine.MineRailCurveBlock(Block.Properties.of()
                                        .mapColor(MapColor.METAL).strength(0.7F).sound(SoundType.METAL).noOcclusion().noCollission()));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> MINECART_POWER_UNIT = BLOCKS.register("minecart_power_unit",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion(),
                                        "block/minecart_power_unit", 0, 0, 2, 32, 13, 14));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_32 = BLOCKS.register("mine_stone_32",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(32, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_38 = BLOCKS.register("mine_stone_38",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(38, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_40 = BLOCKS.register("mine_stone_40",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(40, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_42 = BLOCKS.register("mine_stone_42",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(42, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_668 = BLOCKS.register("mine_stone_668",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(668, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_670 = BLOCKS.register("mine_stone_670",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(670, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_751 = BLOCKS.register("mine_stone_751",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(751, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_8 = BLOCKS.register("mine_stone_8",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(8, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_10 = BLOCKS.register("mine_stone_10",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(10, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_44 = BLOCKS.register("mine_stone_44",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(44, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_34 = BLOCKS.register("mine_stone_34",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(34, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_36 = BLOCKS.register("mine_stone_36",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(36, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_48 = BLOCKS.register("mine_stone_48",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(48, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_50 = BLOCKS.register("mine_stone_50",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(50, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_52 = BLOCKS.register("mine_stone_52",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(52, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_54 = BLOCKS.register("mine_stone_54",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(54, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_290 = BLOCKS.register("mine_stone_290",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(290, Block.Properties.of()
                                        .mapColor(MapColor.METAL).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_6 = BLOCKS.register("mine_stone_6",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(6, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_GREEN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_14 = BLOCKS.register("mine_stone_14",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(14, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_2 = BLOCKS.register("mine_stone_2",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(2, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_56 = BLOCKS.register("mine_stone_56",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(56, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_RED).strength(1.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_58 = BLOCKS.register("mine_stone_58",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(58, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_RED).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_760 = BLOCKS.register("mine_stone_760",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(760, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_GRAY).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_762 = BLOCKS.register("mine_stone_762",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(762, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_GRAY).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_764 = BLOCKS.register("mine_stone_764",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(764, Block.Properties.of()
                                        .mapColor(MapColor.GOLD).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_4 = BLOCKS.register("mine_stone_4",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(4, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_RED).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_12 = BLOCKS.register("mine_stone_12",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock(12, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_GREEN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_46 = BLOCKS.register("mine_stone_46",
                        () -> new com.stardew.craft.block.mine.TintedMineStoneBlock(46, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_BLUE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_765 = BLOCKS.register("mine_stone_765",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("765", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_CALICO_EGG_STONE_0 = BLOCKS.register("mine_stone_calico_egg_stone_0",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("CalicoEggStone_0", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_CALICO_EGG_STONE_1 = BLOCKS.register("mine_stone_calico_egg_stone_1",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("CalicoEggStone_1", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_CALICO_EGG_STONE_2 = BLOCKS.register("mine_stone_calico_egg_stone_2",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("CalicoEggStone_2", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_75 = BLOCKS.register("mine_stone_75",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("75", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_76 = BLOCKS.register("mine_stone_76",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("76", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_77 = BLOCKS.register("mine_stone_77",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("77", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_RED).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_95 = BLOCKS.register("mine_stone_95",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("95", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_GREEN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_343 = BLOCKS.register("mine_stone_343",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("343", Block.Properties.of()
                                        .mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_450 = BLOCKS.register("mine_stone_450",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("450", Block.Properties.of()
                                        .mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_25 = BLOCKS.register("mine_stone_25",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("25", Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_816 = BLOCKS.register("mine_stone_816",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("816", Block.Properties.of()
                                        .mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_817 = BLOCKS.register("mine_stone_817",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("817", Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_818 = BLOCKS.register("mine_stone_818",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("818", Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_819 = BLOCKS.register("mine_stone_819",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("819", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_843 = BLOCKS.register("mine_stone_843",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("843", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_844 = BLOCKS.register("mine_stone_844",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("844", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_845 = BLOCKS.register("mine_stone_845",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("845", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_846 = BLOCKS.register("mine_stone_846",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("846", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_847 = BLOCKS.register("mine_stone_847",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("847", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_849 = BLOCKS.register("mine_stone_849",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("849", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_850 = BLOCKS.register("mine_stone_850",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("850", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_VOLCANO_GOLD_NODE = BLOCKS.register("mine_stone_volcano_gold_node",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("VolcanoGoldNode", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_VOLCANO_COAL_NODE0 = BLOCKS.register("mine_stone_volcano_coal_node0",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("VolcanoCoalNode0", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_VOLCANO_COAL_NODE1 = BLOCKS.register("mine_stone_volcano_coal_node1",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("VolcanoCoalNode1", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_BASIC_COAL_NODE0 = BLOCKS.register("mine_stone_basic_coal_node0",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("BasicCoalNode0", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineStoneBlock> MINE_STONE_BASIC_COAL_NODE1 = BLOCKS.register("mine_stone_basic_coal_node1",
                        () -> new com.stardew.craft.block.mine.MineStoneBlock("BasicCoalNode1", Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_752 = BLOCKS.register("mine_rock_clump_752",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(752, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_754 = BLOCKS.register("mine_rock_clump_754",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(754, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_756 = BLOCKS.register("mine_rock_clump_756",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(756, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_758 = BLOCKS.register("mine_rock_clump_758",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(758, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_CYAN).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_672 = BLOCKS.register("mine_rock_clump_672",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(672, Block.Properties.of()
                                        .mapColor(MapColor.STONE).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_622 = BLOCKS.register("mine_rock_clump_622",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(622, Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.mine.MineRockClumpBlock> MINE_ROCK_CLUMP_148 = BLOCKS.register("mine_rock_clump_148",
                        () -> new com.stardew.craft.block.mine.MineRockClumpBlock(148, Block.Properties.of()
                                        .mapColor(MapColor.TERRACOTTA_BROWN).strength(1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<Block> MINE_EARTH_LOOSE_SOIL = BLOCKS.register("mine_earth_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)));

        public static final DeferredBlock<Block> MINE_EARTH_WALL = BLOCKS.register("mine_earth_wall",
                        () -> new Block(stoneProps(MapColor.TERRACOTTA_BROWN, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_EARTH_SOIL = BLOCKS.register("mine_earth_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(
                                        PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_EARTH_DARK_SOIL = BLOCKS.register("mine_earth_dark_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_EARTH_DARK_LOOSE_SOIL = BLOCKS.register("mine_earth_dark_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_EARTH_DARK_WALL = BLOCKS.register("mine_earth_dark_wall",
                        () -> new Block(stoneProps(MapColor.DEEPSLATE, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_DANGER_COAST_SOIL = BLOCKS.register("mine_danger_coast_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)
                                        .mapColor(MapColor.COLOR_GRAY).noLootTable()));
        public static final DeferredBlock<Block> MINE_DANGER_COAST_LOOSE_SOIL = BLOCKS.register("mine_danger_coast_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)
                                        .mapColor(MapColor.COLOR_BLUE).noLootTable()));
        public static final DeferredBlock<Block> MINE_DANGER_COAST_WALL = BLOCKS.register("mine_danger_coast_wall",
                        () -> new Block(stoneProps(MapColor.COLOR_CYAN, SoundType.STONE, 5.0F).noLootTable()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_DANGER_SHALE_SOIL = BLOCKS.register("mine_danger_shale_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)
                                        .mapColor(MapColor.DEEPSLATE).noLootTable()));
        public static final DeferredBlock<Block> MINE_DANGER_SHALE_LOOSE_SOIL = BLOCKS.register("mine_danger_shale_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)
                                        .mapColor(MapColor.TERRACOTTA_GRAY).noLootTable()));
        public static final DeferredBlock<Block> MINE_DANGER_SHALE_WALL = BLOCKS.register("mine_danger_shale_wall",
                        () -> new Block(stoneProps(MapColor.DEEPSLATE, SoundType.STONE, 5.0F).noLootTable()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_PREHISTORIC_SOIL = BLOCKS.register("mine_prehistoric_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)
                                        .mapColor(MapColor.PLANT).noLootTable()));
        public static final DeferredBlock<Block> MINE_PREHISTORIC_LOOSE_SOIL = BLOCKS.register("mine_prehistoric_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT)
                                        .mapColor(MapColor.TERRACOTTA_BROWN).noLootTable()));
        public static final DeferredBlock<Block> MINE_PREHISTORIC_WALL = BLOCKS.register("mine_prehistoric_wall",
                        () -> new Block(stoneProps(MapColor.DEEPSLATE, SoundType.STONE, 5.0F).noLootTable()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_FROST_DARK_SOIL = BLOCKS.register("mine_frost_dark_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_FROST_DARK_LOOSE_SOIL = BLOCKS.register("mine_frost_dark_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_FROST_DARK_WALL = BLOCKS.register("mine_frost_dark_wall",
                        () -> new Block(stoneProps(MapColor.DEEPSLATE, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_LAVA_DARK_SOIL = BLOCKS.register("mine_lava_dark_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_LAVA_DARK_LOOSE_SOIL = BLOCKS.register("mine_lava_dark_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_LAVA_DARK_WALL = BLOCKS.register("mine_lava_dark_wall",
                        () -> new Block(stoneProps(MapColor.DEEPSLATE, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_DESERT_DARK_SOIL = BLOCKS.register("mine_desert_dark_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_DESERT_DARK_LOOSE_SOIL = BLOCKS.register("mine_desert_dark_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.DEEPSLATE)));
        public static final DeferredBlock<Block> MINE_DESERT_DARK_WALL = BLOCKS.register("mine_desert_dark_wall",
                        () -> new Block(stoneProps(MapColor.DEEPSLATE, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_FROST_SOIL = BLOCKS.register("mine_frost_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.ICE)));
        public static final DeferredBlock<Block> MINE_FROST_LOOSE_SOIL = BLOCKS.register("mine_frost_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.ICE)));
        public static final DeferredBlock<Block> MINE_FROST_WALL = BLOCKS.register("mine_frost_wall",
                        () -> new Block(stoneProps(MapColor.ICE, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_LAVA_SOIL = BLOCKS.register("mine_lava_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<Block> MINE_LAVA_LOOSE_SOIL = BLOCKS.register("mine_lava_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<Block> MINE_LAVA_WALL = BLOCKS.register("mine_lava_wall",
                        () -> new Block(stoneProps(MapColor.COLOR_PURPLE, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineSoilBlock> MINE_DESERT_SOIL = BLOCKS.register("mine_desert_soil",
                        () -> new com.stardew.craft.block.mine.MineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.SAND)));
        public static final DeferredBlock<Block> MINE_DESERT_LOOSE_SOIL = BLOCKS.register("mine_desert_loose_soil",
                        () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.DIRT).mapColor(MapColor.SAND)));
        public static final DeferredBlock<Block> MINE_DESERT_WALL = BLOCKS.register("mine_desert_wall",
                        () -> new Block(stoneProps(MapColor.SAND, SoundType.STONE, 5.0F)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineLampBlock> MINE_LAMP = BLOCKS.register("mine_lamp",
                        () -> new com.stardew.craft.block.mine.MineLampBlock(Block.Properties.of()
                                        .mapColor(MapColor.METAL).strength(1.0F).sound(SoundType.LANTERN).noCollission().noOcclusion()
                                        .lightLevel(state -> state.getValue(com.stardew.craft.block.mine.MineLampBlock.LIT) ? 15 : 0)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineCanopyBlock> MINE_CANOPY = BLOCKS.register("mine_canopy",
                        () -> new com.stardew.craft.block.mine.MineCanopyBlock(Block.Properties.of()
                                        .mapColor(MapColor.PLANT).strength(0.3F).sound(SoundType.GRASS).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineWallDecorationBlock> MINE_VINES = BLOCKS.register("mine_vines",
                        () -> new com.stardew.craft.block.mine.MineWallDecorationBlock(Block.Properties.of()
                                        .mapColor(MapColor.PLANT).strength(0.3F).sound(SoundType.GRASS).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineWallDecorationBlock> PREHISTORIC_VINE = BLOCKS.register("prehistoric_vine",
                        () -> new com.stardew.craft.block.mine.MineWallDecorationBlock(Block.Properties.of()
                                        .mapColor(MapColor.PLANT).strength(0.3F).sound(SoundType.GRASS).noLootTable().noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineWallDecorationBlock> FROST_WALL_ICE = BLOCKS.register("frost_wall_ice",
                        () -> new com.stardew.craft.block.mine.MineWallDecorationBlock(Block.Properties.of()
                                        .mapColor(MapColor.ICE).strength(0.3F).sound(SoundType.GLASS).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineWallDecorationBlock> LAVA_MINE_VINES = BLOCKS.register("lava_mine_vines",
                        () -> new com.stardew.craft.block.mine.MineWallDecorationBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).strength(0.3F).sound(SoundType.GRASS).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineWallDecorationBlock> DESERT_WALL_CRUST = BLOCKS.register("desert_wall_crust",
                        () -> new com.stardew.craft.block.mine.MineWallDecorationBlock(Block.Properties.of()
                                        .mapColor(MapColor.SAND).strength(0.3F).sound(SoundType.SAND).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineWallFlakesBlock> MINE_DESERT_WALL_FLAKES = BLOCKS.register("mine_desert_wall_flakes",
                        () -> new com.stardew.craft.block.mine.MineWallFlakesBlock(Block.Properties.of()
                                        .mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.STONE).noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
        // 矿井：电梯（模型由资源包提供，有朝向）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ELEVATOR = BLOCKS.register("elevator",
                        () -> new com.stardew.craft.block.mine.ElevatorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .requiresCorrectToolForDrops()
                                        .strength(-1.0F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .noOcclusion()));

        // 矿井：下楼梯子（挖石头出现的传送点）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MINE_LADDER = BLOCKS.register("mine_ladder",
                        () -> new com.stardew.craft.block.mine.MineLadderBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.LADDER)
                                        .strength(-1.0F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.MineCoalBackpackBlock> MINE_COAL_BACKPACK = BLOCKS.register("mine_coal_backpack",
                        () -> new com.stardew.craft.block.mine.MineCoalBackpackBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_BROWN).sound(SoundType.WOOL)
                                        .strength(-1.0F, 3600000.0F).noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noOcclusion()));

        // 矿井：木桶（仿 SDV BreakableContainer，可挖掘/武器打碎，掉落战利品）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MINE_EARTH_WEEDS = BLOCKS.register("mine_earth_weeds",
                        () -> new com.stardew.craft.block.mine.MineGroundWeedsBlock(Block.Properties.of()
                                        .mapColor(MapColor.PLANT).sound(SoundType.GRASS).strength(0.1F).noOcclusion().noLootTable()));

        public static final DeferredBlock<Block> MINE_LAVA_WEEDS = BLOCKS.register("mine_lava_weeds",
                        () -> new com.stardew.craft.block.mine.MineGroundWeedsBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.GRASS).strength(0.1F).noOcclusion().noLootTable()));

        public static final DeferredBlock<Block> MINE_ICE_DEBRIS = BLOCKS.register("mine_ice_debris",
                        () -> new com.stardew.craft.block.mine.MineIceDebrisBlock(Block.Properties.of()
                                        .mapColor(MapColor.ICE).sound(SoundType.GLASS).strength(0.2F).noOcclusion().noLootTable()));

        public static final DeferredBlock<Block> MINE_BARREL = BLOCKS.register("mine_barrel",
                        () -> new com.stardew.craft.block.mine.MineBarrelBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(0.6F, 2.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noOcclusion()));

        public static final DeferredBlock<Block> MINE_CRATE = BLOCKS.register("mine_crate",
                        () -> new com.stardew.craft.block.mine.MineBarrelBlock(Block.Properties.of()
                                        .mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(0.6F, 2.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noOcclusion(), true));

        // 矿井：宝箱（per-player 独立库存，不可破坏）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MINE_CHEST = BLOCKS.register("mine_chest",
                        () -> new com.stardew.craft.block.mine.MineChestBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(-1.0F, 3600000.0F) // 不可破坏
                                        .noOcclusion()));

        public static final DeferredBlock<com.stardew.craft.block.mine.DiggableMineSoilBlock> MINE_QUARRY_LOOSE_SOIL =
                        BLOCKS.register("mine_quarry_loose_soil", () -> new com.stardew.craft.block.mine.DiggableMineSoilBlock(
                                        Block.Properties.of().mapColor(MapColor.DIRT).sound(SoundType.GRAVEL)
                                                        .strength(-1.0F, 3600000.0F).noLootTable()
                                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> MINE_QUARRY_FLOOR = BLOCKS.register("mine_quarry_floor",
                        () -> new com.stardew.craft.block.mine.QuarryFloorBlock(Block.Properties.of()
                                        .mapColor(MapColor.STONE).sound(SoundType.STONE)
                                        .strength(-1.0F, 3600000.0F).noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> MINE_QUARRY_WALL = BLOCKS.register("mine_quarry_wall",
                        () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.STONE)
                                        .strength(-1.0F, 3600000.0F).noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> MINE_QUARRY_RELIEF = BLOCKS.register("mine_quarry_relief",
                        () -> new com.stardew.craft.block.mine.QuarryReliefBlock(Block.Properties.of()
                                        .mapColor(MapColor.DEEPSLATE).sound(SoundType.STONE)
                                        .strength(-1.0F, 3600000.0F).noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> QUARRY_WARNING = BLOCKS.register("quarry_warning",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/mine/quarry_warning"));

        public static final DeferredBlock<com.stardew.craft.block.mine.QuarryReaperBlock> QUARRY_REAPER =
                        BLOCKS.register("quarry_reaper", () -> new com.stardew.craft.block.mine.QuarryReaperBlock(
                                        Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                                        .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        // 矿井：四格高出口木梯，保留离矿确认交互
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MINE_EXIT = BLOCKS.register("mine_exit",
                        () -> new com.stardew.craft.block.mine.MineExitBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.LADDER)
                                        .strength(-1.0F, 3600000.0F) // 不可破坏
                                        .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noOcclusion()));
        // 矿井：直接采集矿物方块（洞窟表面）
        @SuppressWarnings("null")
        private static Block.Properties mineralNodeProps(float hardness) {
                return Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                .sound(net.minecraft.world.level.block.SoundType.STONE)
                                .requiresCorrectToolForDrops()
                                .noOcclusion()
                                .strength(hardness, 6.0F);
        }

        public static final DeferredBlock<Block> QUARTZ = BLOCKS.register("quartz",
                        () -> new com.stardew.craft.block.mine.MineralNodeBlock(mineralNodeProps(3.0F), Block.box(0, 0, 2, 16, 10.5, 14)));   // Earth段，tier 0
        public static final DeferredBlock<Block> EARTH_CRYSTAL = BLOCKS.register("earth_crystal",
                        () -> new com.stardew.craft.block.mine.MineralNodeBlock(mineralNodeProps(3.0F), Block.box(1, 0, 2.5, 15, 9, 14)));   // Earth段，tier 0
        public static final DeferredBlock<Block> FROZEN_TEAR = BLOCKS.register("frozen_tear",
                        () -> new com.stardew.craft.block.mine.MineralNodeBlock(mineralNodeProps(4.0F), Block.box(4, 0, 4, 12, 12, 12)));   // Frost段，tier 1
        public static final DeferredBlock<Block> FIRE_QUARTZ = BLOCKS.register("fire_quartz",
                        () -> new com.stardew.craft.block.mine.MineralNodeBlock(mineralNodeProps(5.0F), Block.box(0, 0, 2, 16, 12, 14)));   // Lava段，tier 2
        public static final DeferredBlock<com.stardew.craft.gingerisland.GourmandStatueBlock> GOURMAND_STATUE =
                BLOCKS.register("gourmand_statue", com.stardew.craft.gingerisland.GourmandStatueBlock::new);

        // 沙漠节日三花雕像
        public static final DeferredBlock<Block> CALICO_STATUE = BLOCKS.register("calico_statue",
                        () -> new CalicoStatueBlock(stoneProps(MapColor.COLOR_PURPLE, SoundType.STONE, 5.0F)));

    // 作物方块
    public static final DeferredBlock<Block> AMARANTH_CROP = BLOCKS.register("amaranth_crop",
            () -> new com.stardew.craft.block.crop.AmaranthCropBlock());

    public static final DeferredBlock<Block> ANCIENT_FRUIT_CROP = BLOCKS.register("ancient_fruit_crop",
            () -> new com.stardew.craft.block.crop.AncientFruitCropBlock());

    public static final DeferredBlock<Block> ARTICHOKE_CROP = BLOCKS.register("artichoke_crop",
            () -> new com.stardew.craft.block.crop.ArtichokeCropBlock());

    public static final DeferredBlock<Block> BEET_CROP = BLOCKS.register("beet_crop",
            () -> new com.stardew.craft.block.crop.BeetCropBlock());

    public static final DeferredBlock<Block> BLUE_JAZZ_CROP = BLOCKS.register("blue_jazz_crop",
            () -> new com.stardew.craft.block.crop.BlueJazzCropBlock());

    public static final DeferredBlock<Block> BLUEBERRY_CROP = BLOCKS.register("blueberry_crop",
            () -> new com.stardew.craft.block.crop.BlueberryCropBlock());

    public static final DeferredBlock<Block> BOK_CHOY_CROP = BLOCKS.register("bok_choy_crop",
            () -> new com.stardew.craft.block.crop.BokChoyCropBlock());

    public static final DeferredBlock<Block> BROCCOLI_CROP = BLOCKS.register("broccoli_crop",
            () -> new com.stardew.craft.block.crop.BroccoliCropBlock());

    public static final DeferredBlock<Block> CARROT_CROP = BLOCKS.register("carrot_crop",
            () -> new com.stardew.craft.block.crop.CarrotCropBlock());

    public static final DeferredBlock<Block> CAULIFLOWER_CROP = BLOCKS.register("cauliflower_crop",
            () -> new com.stardew.craft.block.crop.CauliflowerCropBlock());

    public static final DeferredBlock<Block> COFFEE_BEAN_CROP = BLOCKS.register("coffee_bean_crop",
            () -> new com.stardew.craft.block.crop.CoffeeBeanCropBlock());

    public static final DeferredBlock<Block> CORN_CROP = BLOCKS.register("corn_crop",
            () -> new com.stardew.craft.block.crop.CornCropBlock());

    public static final DeferredBlock<Block> CRANBERRY_CROP = BLOCKS.register("cranberry_crop",
            () -> new com.stardew.craft.block.crop.CranberryCropBlock());

    public static final DeferredBlock<Block> EGGPLANT_CROP = BLOCKS.register("eggplant_crop",
            () -> new com.stardew.craft.block.crop.EggplantCropBlock());

    public static final DeferredBlock<Block> FAIRY_ROSE_CROP = BLOCKS.register("fairy_rose_crop",
            () -> new com.stardew.craft.block.crop.FairyRoseCropBlock());

    public static final DeferredBlock<Block> GARLIC_CROP = BLOCKS.register("garlic_crop",
            () -> new com.stardew.craft.block.crop.GarlicCropBlock());

    public static final DeferredBlock<Block> GRAPE_CROP = BLOCKS.register("grape_crop",
            () -> new com.stardew.craft.block.crop.GrapeCropBlock());

    public static final DeferredBlock<Block> GREEN_BEAN_CROP = BLOCKS.register("green_bean_crop",
            () -> new com.stardew.craft.block.crop.GreenBeanCropBlock());

    public static final DeferredBlock<Block> HOPS_CROP = BLOCKS.register("hops_crop",
            () -> new com.stardew.craft.block.crop.HopsCropBlock());

    public static final DeferredBlock<Block> HOT_PEPPER_CROP = BLOCKS.register("hot_pepper_crop",
            () -> new com.stardew.craft.block.crop.HotPepperCropBlock());

    public static final DeferredBlock<Block> KALE_CROP = BLOCKS.register("kale_crop",
            () -> new com.stardew.craft.block.crop.KaleCropBlock());

    public static final DeferredBlock<Block> MELON_CROP = BLOCKS.register("melon_crop",
            () -> new com.stardew.craft.block.crop.MelonCropBlock());

    public static final DeferredBlock<Block> PARSNIP_CROP = BLOCKS.register("parsnip_crop",
            () -> new com.stardew.craft.block.crop.ParsnipCropBlock());

    public static final DeferredBlock<Block> POPPY_CROP = BLOCKS.register("poppy_crop",
            () -> new com.stardew.craft.block.crop.PoppyCropBlock());

    public static final DeferredBlock<Block> POTATO_CROP = BLOCKS.register("potato_crop",
            () -> new com.stardew.craft.block.crop.PotatoCropBlock());

    public static final DeferredBlock<Block> POWDER_MELON_CROP = BLOCKS.register("powder_melon_crop",
            () -> new com.stardew.craft.block.crop.PowderMelonCropBlock());

    public static final DeferredBlock<Block> PUMPKIN_CROP = BLOCKS.register("pumpkin_crop",
            () -> new com.stardew.craft.block.crop.PumpkinCropBlock());

    public static final DeferredBlock<Block> RADISH_CROP = BLOCKS.register("radish_crop",
            () -> new com.stardew.craft.block.crop.RadishCropBlock());

    public static final DeferredBlock<Block> RED_CABBAGE_CROP = BLOCKS.register("red_cabbage_crop",
            () -> new com.stardew.craft.block.crop.RedCabbageCropBlock());

    public static final DeferredBlock<Block> RHUBARB_CROP = BLOCKS.register("rhubarb_crop",
            () -> new com.stardew.craft.block.crop.RhubarbCropBlock());

    public static final DeferredBlock<Block> RICE_CROP = BLOCKS.register("rice_crop",
            () -> new com.stardew.craft.block.crop.RiceCropBlock());

    public static final DeferredBlock<Block> TARO_ROOT_CROP = BLOCKS.register("taro_root_crop",
            () -> new com.stardew.craft.block.crop.TaroRootCropBlock());

    public static final DeferredBlock<Block> PINEAPPLE_CROP = BLOCKS.register("pineapple_crop",
            () -> new com.stardew.craft.block.crop.PineappleCropBlock());

    public static final DeferredBlock<Block> CACTUS_FRUIT_CROP = BLOCKS.register("cactus_fruit_crop",
            () -> new com.stardew.craft.block.crop.CactusFruitCropBlock());

    public static final DeferredBlock<Block> QI_FRUIT_CROP = BLOCKS.register("qi_fruit_crop",
            () -> new com.stardew.craft.block.crop.QiFruitCropBlock());

    public static final DeferredBlock<Block> STARFRUIT_CROP = BLOCKS.register("starfruit_crop",
            () -> new com.stardew.craft.block.crop.StarfruitCropBlock());

    public static final DeferredBlock<Block> STRAWBERRY_CROP = BLOCKS.register("strawberry_crop",
            () -> new com.stardew.craft.block.crop.StrawberryCropBlock());

    public static final DeferredBlock<Block> SUMMER_SPANGLE_CROP = BLOCKS.register("summer_spangle_crop",
            () -> new com.stardew.craft.block.crop.SummerSpangleCropBlock());

    public static final DeferredBlock<Block> SUMMER_SQUASH_CROP = BLOCKS.register("summer_squash_crop",
            () -> new com.stardew.craft.block.crop.SummerSquashCropBlock());

    public static final DeferredBlock<Block> SUNFLOWER_CROP = BLOCKS.register("sunflower_crop",
            () -> new com.stardew.craft.block.crop.SunflowerCropBlock());

    public static final DeferredBlock<Block> TOMATO_CROP = BLOCKS.register("tomato_crop",
            () -> new com.stardew.craft.block.crop.TomatoCropBlock());

    public static final DeferredBlock<Block> TULIP_CROP = BLOCKS.register("tulip_crop",
            () -> new com.stardew.craft.block.crop.TulipCropBlock());

    public static final DeferredBlock<Block> WHEAT_CROP = BLOCKS.register("wheat_crop",
            () -> new com.stardew.craft.block.crop.WheatCropBlock());

    public static final DeferredBlock<Block> YAM_CROP = BLOCKS.register("yam_crop",
            () -> new com.stardew.craft.block.crop.YamCropBlock());

    public static final DeferredBlock<Block> FIBER_CROP = BLOCKS.register("fiber_crop",
            () -> new com.stardew.craft.block.crop.FiberCropBlock());
    public static final DeferredBlock<Block> SWEET_GEM_BERRY_CROP = BLOCKS.register("sweet_gem_berry_crop",
            () -> new com.stardew.craft.block.crop.SweetGemBerryCropBlock());

    // Wild Seed Crops (grow 7 days then transform into forage blocks)
    public static final DeferredBlock<Block> SPRING_WILD_SEED_CROP = BLOCKS.register("spring_wild_seed_crop",
            () -> new com.stardew.craft.block.crop.WildSeedCropBlock(0, com.stardew.craft.item.ModItems.SPRING_SEEDS));
    public static final DeferredBlock<Block> SUMMER_WILD_SEED_CROP = BLOCKS.register("summer_wild_seed_crop",
            () -> new com.stardew.craft.block.crop.WildSeedCropBlock(1, com.stardew.craft.item.ModItems.SUMMER_SEEDS));
    public static final DeferredBlock<Block> FALL_WILD_SEED_CROP = BLOCKS.register("fall_wild_seed_crop",
            () -> new com.stardew.craft.block.crop.WildSeedCropBlock(2, com.stardew.craft.item.ModItems.FALL_SEEDS));
    public static final DeferredBlock<Block> WINTER_WILD_SEED_CROP = BLOCKS.register("winter_wild_seed_crop",
            () -> new com.stardew.craft.block.crop.WildSeedCropBlock(3, com.stardew.craft.item.ModItems.WINTER_SEEDS));

        @SuppressWarnings("null")
public static final DeferredBlock<Block> DEAD_CROP = BLOCKS.register("dead_crop",
            () -> new com.stardew.craft.block.crop.DeadCropBlock(Block.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                    .sound(net.minecraft.world.level.block.SoundType.GRASS)
                    .noCollission()
                    .instabreak()));

        @SuppressWarnings("null")
        private static Block.Properties newTreeWoodProps() {
                return Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                .strength(2.0F, 3.0F);
        }

        @SuppressWarnings("null")
        private static DeferredBlock<Block> newTreeRoot(String name) {
                return BLOCKS.register(name + "_root",
                                () -> TreeMoss.supports(name) ? new TreeMoss.Root(newTreeWoodProps().noOcclusion())
                                                : new com.stardew.craft.block.tree.NewTreePartBlock(newTreeWoodProps().noOcclusion(), true));
        }

        @SuppressWarnings("null")
        private static DeferredBlock<Block> newTreeLog(String name) {
                return BLOCKS.register(name + "_log", () -> TreeMoss.supports(name)
                                ? new TreeMoss.Log(newTreeWoodProps()) : new com.stardew.craft.block.tree.NewTreeLogBlock(newTreeWoodProps()));
        }

        @SuppressWarnings("null")
        private static DeferredBlock<Block> newTreeLeaves(String name) {
                return BLOCKS.register(name + "_leaves", () -> {
                        var props = Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS).strength(0.2F)
                                        .randomTicks().dynamicShape().noOcclusion();
                        if ("oak".equals(name)) return new com.stardew.craft.block.tree.FestivalOakLeavesBlock(props, false);
                        return new com.stardew.craft.block.tree.StardewLeavesBlock(props);
                });
        }

        @SuppressWarnings("null")
        private static DeferredBlock<Block> newTreeBranch(String name) {
                return BLOCKS.register(name + "_branch",
                                () -> new com.stardew.craft.block.tree.NewTreePartBlock(newTreeWoodProps().noOcclusion(), true));
        }

        // 预制树组件与木制建筑方块
        private static DeferredBlock<Block> decorativeLeaves(String name) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.tree.StardewLeavesBlock(
                                PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_LEAVES).dynamicShape()));
        }

        public static final DeferredBlock<Block> BLOSSOM_LEAVES = decorativeLeaves("blossom_leaves");
        public static final DeferredBlock<Block> FINE_LEAVES = decorativeLeaves("fine_leaves");
        public static final DeferredBlock<Block> POINTED_LEAVES = decorativeLeaves("pointed_leaves");

        private static DeferredBlock<Block> forestCanopyLeaves(String name) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.tree.StardewLeavesBlock(
                                PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.OAK_LEAVES).dynamicShape(), true));
        }

        public static final DeferredBlock<Block> FOREST_LEAVES = forestCanopyLeaves("forest_leaves");
        public static final DeferredBlock<Block> BROADLEAF_LEAVES = forestCanopyLeaves("broadleaf_leaves");
        public static final DeferredBlock<Block> SEASONAL_BLOSSOM_LEAVES = forestCanopyLeaves("seasonal_blossom_leaves");

        // User-supplied palm building kit; ordinary blocks, not a whole-tree multiblock.
        public static final DeferredBlock<Block> PALM_LOG = BLOCKS.register("palm_log",
                () -> new com.stardew.craft.block.tree.StrippablePalmBlock(newTreeWoodProps(), () -> ModBlocks.STRIPPED_PALM_LOG.get()));
        public static final DeferredBlock<Block> PALM_WOOD = BLOCKS.register("palm_wood",
                () -> new com.stardew.craft.block.tree.StrippablePalmBlock(newTreeWoodProps().ignitedByLava(), () -> ModBlocks.STRIPPED_PALM_WOOD.get()));
        public static final DeferredBlock<Block> STRIPPED_PALM_LOG = BLOCKS.register("stripped_palm_log",
                () -> new net.minecraft.world.level.block.RotatedPillarBlock(newTreeWoodProps().ignitedByLava()));
        public static final DeferredBlock<Block> STRIPPED_PALM_WOOD = BLOCKS.register("stripped_palm_wood",
                () -> new net.minecraft.world.level.block.RotatedPillarBlock(newTreeWoodProps().ignitedByLava()));
        public static final DeferredBlock<Block> PALM_LEAVES = forestCanopyLeaves("palm_leaves");
        public static final DeferredBlock<Block> PALM_PLANKS = BLOCKS.register("palm_planks",
                () -> new Block(newTreeWoodProps()));
        public static final DeferredBlock<? extends Block> PALM_PLANKS_STAIRS =
                stairsFromAnyBlock("palm_planks_stairs", PALM_PLANKS, newTreeWoodProps());
        public static final DeferredBlock<? extends Block> PALM_PLANKS_SLAB =
                slab("palm_planks_slab", newTreeWoodProps());
        public static final DeferredBlock<FenceBlock> PALM_PLANKS_FENCE =
                fence("palm_planks_fence", newTreeWoodProps().forceSolidOn().ignitedByLava());
        public static final DeferredBlock<FenceGateBlock> PALM_PLANKS_FENCE_GATE =
                fenceGate("palm_planks_fence_gate", newTreeWoodProps().forceSolidOn().ignitedByLava());
        public static final DeferredBlock<Block> PALM_TRAPDOOR = BLOCKS.register("palm_trapdoor",
                () -> new net.minecraft.world.level.block.TrapDoorBlock(
                        newTreeWoodProps().noOcclusion(), net.minecraft.world.level.block.state.properties.BlockSetType.OAK));
        public static final DeferredBlock<Block> PALM_COCONUT_BLOCK = BLOCKS.register("palm_coconut_block",
                () -> new com.stardew.craft.gingerisland.PalmCoconutBlock(newTreeWoodProps().strength(1F)));

        public static void registerPalmBuildingFlammability() {
                var fire = (com.stardew.craft.mixin.PortFireBlockInvoker) (Object) net.minecraft.world.level.block.Blocks.FIRE;
                fire.stardewcraft$setFlammable(SEASONAL_BLOSSOM_LEAVES.get(), 30, 60);
                fire.stardewcraft$setFlammable(PALM_WOOD.get(), 5, 5);
                fire.stardewcraft$setFlammable(STRIPPED_PALM_LOG.get(), 5, 5);
                fire.stardewcraft$setFlammable(STRIPPED_PALM_WOOD.get(), 5, 5);
                fire.stardewcraft$setFlammable(PALM_PLANKS_FENCE.get(), 5, 20);
                fire.stardewcraft$setFlammable(PALM_PLANKS_FENCE_GATE.get(), 5, 20);
        }

        public static final DeferredBlock<Block> GREEN_RAIN_TREE_10_ROOT = BLOCKS.register("green_rain_tree_10_root",
                () -> new com.stardew.craft.weather.ecology.GreenRainTreeBlocks.DeciduousRoot(newTreeWoodProps().noOcclusion()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_10_LOG = BLOCKS.register("green_rain_tree_10_log",
                () -> new com.stardew.craft.weather.ecology.GreenRainTreeBlocks.DeciduousLog(newTreeWoodProps()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_10_BARE_BRANCH = BLOCKS.register("green_rain_tree_10_bare_branch",
                () -> com.stardew.craft.weather.ecology.GreenRainTreeBlocks.crown(newTreeWoodProps().noOcclusion(), 29));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_10_CROWN = greenRainCrown("green_rain_tree_10_crown", 24, .2F);
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_10_SAPLING0 = BLOCKS.register("green_rain_tree_10_sapling0",
                () -> new com.stardew.craft.weather.ecology.GreenRainTreeBlocks.Seedling(com.stardew.craft.tree.WildTrees.GREEN_10,
                        Block.Properties.of().sound(SoundType.GRASS).noCollission().noOcclusion().instabreak()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_10_SAPLING1 = BLOCKS.register("green_rain_tree_10_sapling1",
                () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(com.stardew.craft.tree.WildTrees.GREEN_10, 1,
                        Block.Properties.of().sound(SoundType.GRASS).noCollission().noOcclusion().instabreak()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_11_ROOT = newTreeRoot("green_rain_tree_11");
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_11_LOG = newTreeLog("green_rain_tree_11");
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_11_CROWN = greenRainCrown("green_rain_tree_11_crown", 40, .2F);
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_11_SAPLING0 = BLOCKS.register("green_rain_tree_11_sapling0",
                () -> new com.stardew.craft.weather.ecology.GreenRainTreeBlocks.Seedling(com.stardew.craft.tree.WildTrees.GREEN_11,
                        Block.Properties.of().sound(SoundType.GRASS).noCollission().noOcclusion().instabreak()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_11_SAPLING1 = BLOCKS.register("green_rain_tree_11_sapling1",
                () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(com.stardew.craft.tree.WildTrees.GREEN_11, 1,
                        Block.Properties.of().sound(SoundType.GRASS).noCollission().noOcclusion().instabreak()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_12_ROOT = BLOCKS.register("green_rain_tree_12_root",
                () -> new com.stardew.craft.weather.ecology.GreenRainTreeBlocks.FernRoot(newTreeWoodProps().noOcclusion()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_12_CROWN = greenRainCrown("green_rain_tree_12_crown", 70, 2.0F);
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_12_SAPLING0 = BLOCKS.register("green_rain_tree_12_sapling0",
                () -> new com.stardew.craft.weather.ecology.GreenRainTreeBlocks.Seedling(com.stardew.craft.tree.WildTrees.GREEN_12,
                        Block.Properties.of().sound(SoundType.GRASS).noCollission().noOcclusion().instabreak()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_12_SAPLING1 = BLOCKS.register("green_rain_tree_12_sapling1",
                () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(com.stardew.craft.tree.WildTrees.GREEN_12, 1,
                        Block.Properties.of().sound(SoundType.GRASS).noCollission().noOcclusion().instabreak()));
        public static final DeferredBlock<Block> GREEN_RAIN_TREE_12_STUMP_CROWN = greenRainCrown("green_rain_tree_12_stump_crown", 11, 2.0F);

        private static DeferredBlock<Block> greenRainCrown(String name, int sections, float hardness) {
                return BLOCKS.register(name, () -> com.stardew.craft.weather.ecology.GreenRainTreeBlocks.crown(
                        Block.Properties.of().mapColor(MapColor.PLANT).sound(SoundType.GRASS).strength(hardness, .2F).noOcclusion(), sections));
        }

        public static final DeferredBlock<Block> OAK_ROOT = newTreeRoot("oak");
        public static final DeferredBlock<Block> OAK_LOG = newTreeLog("oak");
        public static final DeferredBlock<Block> OAK_LEAVES = newTreeLeaves("oak");
        public static final DeferredBlock<Block> OAK_LEAVES_QUESTION = BLOCKS.register("oak_leaves_question",
                        () -> new com.stardew.craft.block.tree.FestivalOakLeavesBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .strength(0.2F)
                                        .noCollission()
                                        .noOcclusion().dynamicShape(), true));
        public static final DeferredBlock<Block> OAK_BRANCH = newTreeBranch("oak");

        public static final DeferredBlock<Block> MAPLE_ROOT = newTreeRoot("maple");
        public static final DeferredBlock<Block> MAPLE_LOG = newTreeLog("maple");
        public static final DeferredBlock<Block> MAPLE_LEAVES = newTreeLeaves("maple");
        public static final DeferredBlock<Block> MAPLE_BRANCH = newTreeBranch("maple");

        public static final DeferredBlock<Block> PINE_ROOT = newTreeRoot("pine");
        public static final DeferredBlock<Block> PINE_LOG = newTreeLog("pine");
        public static final DeferredBlock<Block> PINE_LEAVES = newTreeLeaves("pine");
        public static final DeferredBlock<Block> PINE_BRANCH = newTreeBranch("pine");

        public static final DeferredBlock<Block> MAHOGANY_ROOT = newTreeRoot("mahogany");
        public static final DeferredBlock<Block> MAHOGANY_LOG = newTreeLog("mahogany");
        public static final DeferredBlock<Block> MAHOGANY_LEAVES = newTreeLeaves("mahogany");
        public static final DeferredBlock<Block> MAHOGANY_BRANCH = newTreeBranch("mahogany");

        public static final DeferredBlock<Block> MYSTIC_TREE_ROOT = newTreeRoot("mystic_tree");
        public static final DeferredBlock<Block> MYSTIC_TREE_LOG = newTreeLog("mystic_tree");
        public static final DeferredBlock<Block> MYSTIC_TREE_LEAVES = newTreeLeaves("mystic_tree");
        public static final DeferredBlock<Block> MYSTIC_TREE_BRANCH = newTreeBranch("mystic_tree");

        private static final String[] NEW_TREE_WOOD_SPECIES = {
                "oak",
                "maple",
                "pine",
                "mahogany",
                "mystic_tree"
        };

        private static final String[] NEW_TREE_PLANK_PATTERNS = {
                "",
                "checkerboard_",
                "fishscale_"
        };

        private static DeferredBlock<? extends Block> newTreeLogBlock(String species) {
                return switch (species) {
                        case "oak" -> OAK_LOG;
                        case "maple" -> MAPLE_LOG;
                        case "pine" -> PINE_LOG;
                        case "mahogany" -> MAHOGANY_LOG;
                        case "mystic_tree" -> MYSTIC_TREE_LOG;
                        default -> throw new IllegalArgumentException("Unknown new tree species: " + species);
                };
        }

        private static Map<String, DeferredBlock<? extends Block>> registerNewTreeBuildingBlocks() {
                LinkedHashMap<String, DeferredBlock<? extends Block>> blocks = new LinkedHashMap<>();

                for (String species : NEW_TREE_WOOD_SPECIES) {
                        for (String pattern : NEW_TREE_PLANK_PATTERNS) {
                                String baseName = species + "_" + pattern + "planks";
                                DeferredBlock<Block> planks = BLOCKS.register(baseName, () -> new Block(newTreeWoodProps()));
                                blocks.put(baseName, planks);
                                blocks.put(baseName + "_stairs", stairsFromAnyBlock(baseName + "_stairs", planks, newTreeWoodProps()));
                                blocks.put(baseName + "_slab", slab(baseName + "_slab", newTreeWoodProps()));
                                blocks.put(baseName + "_fence", fence(baseName + "_fence", newTreeWoodProps()));
                                blocks.put(baseName + "_fence_gate", fenceGate(baseName + "_fence_gate", newTreeWoodProps()));
                        }

                        String logBaseName = species + "_log";
                        DeferredBlock<? extends Block> log = newTreeLogBlock(species);
                        blocks.put(logBaseName + "_stairs", stairsFromAnyBlock(logBaseName + "_stairs", log, newTreeWoodProps()));
                        blocks.put(logBaseName + "_slab", slab(logBaseName + "_slab", newTreeWoodProps()));
                }

                return Collections.unmodifiableMap(blocks);
        }

        public static final Map<String, DeferredBlock<? extends Block>> NEW_TREE_BUILDING_BLOCKS = registerNewTreeBuildingBlocks();

        // 野生树（原型：橡树）
        @SuppressWarnings("null")
        private static Block.Properties fruitSaplingProps() {
                return Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                .noCollission()
                                .noOcclusion()
                                .instabreak();
        }

        @SuppressWarnings("null")
        private static Block.Properties fruitTreeProps() {
                return Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                .noOcclusion()
                                .strength(2.0F, 3.0F);
        }

        private static Map<FruitTreeType, DeferredBlock<Block>> registerFruitTreeSaplings() {
                LinkedHashMap<FruitTreeType, DeferredBlock<Block>> blocks = new LinkedHashMap<>();
                for (FruitTreeType type : FruitTreeType.values()) {
                        blocks.put(type, BLOCKS.register(type.saplingBlockId(),
                                        () -> new com.stardew.craft.block.tree.fruit.FruitTreeSaplingBlock(type, fruitSaplingProps())));
                }
                return Collections.unmodifiableMap(blocks);
        }

        private static Map<FruitTreeType, DeferredBlock<Block>> registerFruitTrees() {
                LinkedHashMap<FruitTreeType, DeferredBlock<Block>> blocks = new LinkedHashMap<>();
                for (FruitTreeType type : FruitTreeType.values()) {
                        blocks.put(type, BLOCKS.register(type.matureBlockId(),
                                        () -> new com.stardew.craft.block.tree.fruit.FruitTreeBlock(type, fruitTreeProps())));
                }
                return Collections.unmodifiableMap(blocks);
        }

        private static Map<FruitTreeType, DeferredBlock<Block>> registerFruitTreeExtensions() {
                LinkedHashMap<FruitTreeType, DeferredBlock<Block>> blocks = new LinkedHashMap<>();
                for (FruitTreeType type : FruitTreeType.values()) {
                        blocks.put(type, BLOCKS.register(type.extensionBlockId(),
                                        () -> new com.stardew.craft.block.tree.fruit.FruitTreeExtensionBlock(type, fruitTreeProps())));
                }
                return Collections.unmodifiableMap(blocks);
        }

        public static final Map<FruitTreeType, DeferredBlock<Block>> FRUIT_TREE_SAPLINGS = registerFruitTreeSaplings();
        public static final Map<FruitTreeType, DeferredBlock<Block>> FRUIT_TREES = registerFruitTrees();
        public static final Map<FruitTreeType, DeferredBlock<Block>> FRUIT_TREE_EXTENSIONS = registerFruitTreeExtensions();

        public static final DeferredBlock<Block> TEA_BUSH = BLOCKS.register("tea_bush",
                        () -> new com.stardew.craft.block.nature.TeaBushBlock(
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noOcclusion()
                                                        .strength(2.0F, 3.0F)
                                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> CHERRY_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.CHERRY);
        public static final DeferredBlock<Block> APRICOT_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.APRICOT);
        public static final DeferredBlock<Block> ORANGE_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.ORANGE);
        public static final DeferredBlock<Block> PEACH_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.PEACH);
        public static final DeferredBlock<Block> POMEGRANATE_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.POMEGRANATE);
        public static final DeferredBlock<Block> APPLE_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.APPLE);
        public static final DeferredBlock<Block> BANANA_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.BANANA);
        public static final DeferredBlock<Block> MANGO_SAPLING = FRUIT_TREE_SAPLINGS.get(FruitTreeType.MANGO);

        public static final DeferredBlock<Block> CHERRY_TREE = FRUIT_TREES.get(FruitTreeType.CHERRY);
        public static final DeferredBlock<Block> APRICOT_TREE = FRUIT_TREES.get(FruitTreeType.APRICOT);
        public static final DeferredBlock<Block> ORANGE_TREE = FRUIT_TREES.get(FruitTreeType.ORANGE);
        public static final DeferredBlock<Block> PEACH_TREE = FRUIT_TREES.get(FruitTreeType.PEACH);
        public static final DeferredBlock<Block> POMEGRANATE_TREE = FRUIT_TREES.get(FruitTreeType.POMEGRANATE);
        public static final DeferredBlock<Block> APPLE_TREE = FRUIT_TREES.get(FruitTreeType.APPLE);
        public static final DeferredBlock<Block> BANANA_TREE = FRUIT_TREES.get(FruitTreeType.BANANA);
        public static final DeferredBlock<Block> MANGO_TREE = FRUIT_TREES.get(FruitTreeType.MANGO);

        public static final DeferredBlock<Block> CHERRY_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.CHERRY);
        public static final DeferredBlock<Block> APRICOT_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.APRICOT);
        public static final DeferredBlock<Block> ORANGE_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.ORANGE);
        public static final DeferredBlock<Block> PEACH_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.PEACH);
        public static final DeferredBlock<Block> POMEGRANATE_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.POMEGRANATE);
        public static final DeferredBlock<Block> APPLE_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.APPLE);
        public static final DeferredBlock<Block> BANANA_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.BANANA);
        public static final DeferredBlock<Block> MANGO_TREE_EXTENSION = FRUIT_TREE_EXTENSIONS.get(FruitTreeType.MANGO);

        // 野生树苗（2阶段，28天成熟）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_OAK_SAPLING0 = BLOCKS.register("wild_oak_sapling0",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.OAK,
                                        0,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_OAK_SAPLING1 = BLOCKS.register("wild_oak_sapling1",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.OAK,
                                        1,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        // 野生树：枫树
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_MAPLE_SAPLING0 = BLOCKS.register("wild_maple_sapling0",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.MAPLE,
                                        0,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_MAPLE_SAPLING1 = BLOCKS.register("wild_maple_sapling1",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.MAPLE,
                                        1,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        // 野生树：松树
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_PINE_SAPLING0 = BLOCKS.register("wild_pine_sapling0",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.PINE,
                                        0,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_PINE_SAPLING1 = BLOCKS.register("wild_pine_sapling1",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.PINE,
                                        1,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        // 野生树：桃花心木
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_MAHOGANY_SAPLING0 = BLOCKS.register("wild_mahogany_sapling0",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.MAHOGANY,
                                        0,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_MAHOGANY_SAPLING1 = BLOCKS.register("wild_mahogany_sapling1",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.MAHOGANY,
                                        1,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        // 野生树：神秘树
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MUSHROOM_TREE_ROOT = BLOCKS.register("mushroom_tree_root",
                        () -> new com.stardew.craft.block.tree.MushroomTreeStipeBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.MUSHROOM_STEM).noOcclusion()));
        public static final DeferredBlock<Block> MUSHROOM_TREE_STEM = BLOCKS.register("mushroom_tree_stem",
                        () -> new com.stardew.craft.block.tree.MushroomTreeStipeBlock.Stem(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.MUSHROOM_STEM).noOcclusion()));
        public static final DeferredBlock<Block> MUSHROOM_TREE_CROWN = BLOCKS.register("mushroom_tree_crown",
                        () -> new com.stardew.craft.block.tree.MushroomTreeCrownBlock(PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.RED_MUSHROOM_BLOCK).noOcclusion()));
        public static final DeferredBlock<Block> MUSHROOM_TREE_SAPLING = BLOCKS.register("mushroom_tree_sapling",
                        () -> new com.stardew.craft.block.tree.MushroomTreeSaplingBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .noOcclusion().strength(0.8F)));

        public static final DeferredBlock<Block> WILD_MYSTIC_TREE_SAPLING0 = BLOCKS.register("wild_mystic_tree_sapling0",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.MYSTIC_TREE,
                                        0,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WILD_MYSTIC_TREE_SAPLING1 = BLOCKS.register("wild_mystic_tree_sapling1",
                        () -> new com.stardew.craft.block.tree.WildTreeSaplingBlock(
                                        com.stardew.craft.tree.WildTrees.MYSTIC_TREE,
                                        1,
                                        Block.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                                        .noCollission()
                                                        .noOcclusion()
                                                        .instabreak()));

        // 实用设施
        public static final DeferredBlock<com.stardew.craft.block.utility.DrumBlock> DRUM_BLOCK = BLOCKS.register("drum_block",
                        () -> new com.stardew.craft.block.utility.DrumBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .strength(1.5F).sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion()));

        public static final DeferredBlock<Block> WOOD_SIGN = BLOCKS.register("wood_sign",
                        () -> new com.stardew.craft.block.utility.WoodSignBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().strength(1.0F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), false));

        public static final DeferredBlock<Block> WOOD_WALL_SIGN = BLOCKS.register("wood_wall_sign",
                        () -> new com.stardew.craft.block.utility.WoodSignBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().strength(1.0F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TAPPER = BLOCKS.register("tapper",
                        () -> new com.stardew.craft.block.utility.TapperBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LUCKY_PURPLE_SHORTS = BLOCKS.register("lucky_purple_shorts",
                        () -> new com.stardew.craft.block.utility.LuckyPurpleShortsBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.2F, 0.2F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> KEG = BLOCKS.register("keg",
                        () -> new com.stardew.craft.block.utility.KegBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PRESERVES_JAR = BLOCKS.register("preserves_jar",
                        () -> new com.stardew.craft.block.utility.PreservesJarBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DEHYDRATOR = BLOCKS.register("dehydrator",
                        () -> new com.stardew.craft.block.utility.DehydratorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BAIT_MAKER = BLOCKS.register("bait_maker",
                        () -> new com.stardew.craft.block.utility.BaitMakerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FISH_SMOKER = BLOCKS.register("fish_smoker",
                        () -> new com.stardew.craft.block.utility.FishSmokerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .lightLevel(state -> state.getValue(com.stardew.craft.block.utility.FishSmokerBlock.WORKING) ? 13 : 0)
                                        .strength(1.5F, 3.0F)));

        public static final DeferredBlock<Block> DECONSTRUCTOR = BLOCKS.register("deconstructor",
                () -> new com.stardew.craft.block.utility.ReclamationMachineBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                        .sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                        .strength(1.5F, 3.0F), "deconstructor"));

        public static final DeferredBlock<Block> WOOD_CHIPPER = BLOCKS.register("wood_chipper",
                () -> new com.stardew.craft.block.utility.ReclamationMachineBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                        .sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                        .strength(1.5F, 3.0F), "wood_chipper"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> RECYCLING_MACHINE = BLOCKS.register("recycling_machine",
                        () -> new com.stardew.craft.block.utility.RecyclingMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        public static final DeferredBlock<Block> TENT_KIT = BLOCKS.register("tent_kit",
                        () -> new com.stardew.craft.block.utility.TentKitBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_YELLOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .strength(.5F).noOcclusion().noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<Block> COOKOUT_KIT = BLOCKS.register("cookout_kit",
                        () -> new com.stardew.craft.block.utility.CookoutKitBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .strength(0.6F).noOcclusion().noLootTable().lightLevel(state -> 12)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> COOKING_POT = BLOCKS.register("cooking_pot",
                        () -> new com.stardew.craft.block.utility.CookingPotBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CRYSTALARIUM = BLOCKS.register("crystalarium",
                        () -> new com.stardew.craft.block.utility.CrystalariumBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SEED_MAKER = BLOCKS.register("seed_maker",
                        () -> new com.stardew.craft.block.utility.SeedMakerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> FURNACE = BLOCKS.register("furnace",
                                        () -> new com.stardew.craft.block.utility.FurnaceBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                .noOcclusion()
                                                                .lightLevel(state -> state.getValue(com.stardew.craft.block.utility.FurnaceBlock.WORKING) ? 15 : 0)
                                                                .strength(1.5F, 3.0F)));

                // ─── Mastery reward blocks ───
                @SuppressWarnings("null")
                public static final DeferredBlock<Block> HEAVY_FURNACE = BLOCKS.register("heavy_furnace",
                                        () -> new com.stardew.craft.block.mastery.HeavyFurnaceBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                .noOcclusion()
                                                                .lightLevel(state -> state.getValue(com.stardew.craft.block.utility.FurnaceBlock.WORKING) ? 15 : 0)
                                                                .strength(2.5F, 6.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> STATUE_OF_BLESSINGS = BLOCKS.register("statue_of_blessings",
                                        () -> new com.stardew.craft.block.mastery.StatueOfBlessingsBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                                                .sound(net.minecraft.world.level.block.SoundType.STONE)
                                                                .noOcclusion()
                                                                .strength(2.0F, 6.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> STATUE_OF_DWARF_KING = BLOCKS.register("statue_of_dwarf_king",
                                        () -> new com.stardew.craft.block.mastery.StatueOfDwarfKingBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                                                .sound(net.minecraft.world.level.block.SoundType.STONE)
                                                                .noOcclusion()
                                                                .strength(2.0F, 6.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> UNCERTAINTY_STATUE = BLOCKS.register("uncertainty_statue",
                                        () -> new com.stardew.craft.block.decor.UncertaintyStatueBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                                                .sound(net.minecraft.world.level.block.SoundType.STONE)
                                                                .noOcclusion()
                                                                .strength(-1.0F, 3600000.0F)
                                                                .noLootTable()));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> ANVIL_MASTERY = BLOCKS.register("anvil_mastery",
                                        () -> new com.stardew.craft.block.mastery.AnvilBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.ANVIL)
                                                                .noOcclusion()
                                                                .strength(3.0F, 6.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> MINI_FORGE = BLOCKS.register("mini_forge",
                                        () -> new com.stardew.craft.block.mastery.MiniForgeBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                .noOcclusion()
                                                                .lightLevel(s -> 7)
                                                                .strength(2.5F, 6.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> CHARCOAL_KILN = BLOCKS.register("charcoal_kiln",
                                                () -> new com.stardew.craft.block.utility.CharcoalKilnBlock(Block.Properties.of()
                                                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                                        .noOcclusion()
                                                                        .lightLevel(state -> state.getValue(com.stardew.craft.block.utility.CharcoalKilnBlock.WORKING) ? 15 : 0)
                                                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> LIGHTNING_ROD = BLOCKS.register("lightning_rod",
                                () -> new com.stardew.craft.block.utility.LightningRodBlock(Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> SPRINKLER = BLOCKS.register("sprinkler",
                                () -> new com.stardew.craft.block.utility.SprinklerBlock(
                                                com.stardew.craft.block.utility.SprinklerTier.BASIC,
                                                Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                .noOcclusion()
                                                                .strength(1.0F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> QUALITY_SPRINKLER = BLOCKS.register("quality_sprinkler",
                                () -> new com.stardew.craft.block.utility.SprinklerBlock(
                                                com.stardew.craft.block.utility.SprinklerTier.QUALITY,
                                                Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                .noOcclusion()
                                                                .strength(1.0F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> IRIDIUM_SPRINKLER = BLOCKS.register("iridium_sprinkler",
                                () -> new com.stardew.craft.block.utility.SprinklerBlock(
                                                com.stardew.craft.block.utility.SprinklerTier.IRIDIUM,
                                                Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                .noOcclusion()
                                                                .strength(1.0F, 3.0F)));

                public static final DeferredBlock<Block> GARDEN_POT = BLOCKS.register("garden_pot",
                                () -> new com.stardew.craft.block.utility.GardenPotBlock(
                                                Block.Properties.of()
                                                                .mapColor(MapColor.TERRACOTTA_ORANGE)
                                                                .sound(SoundType.DECORATED_POT)
                                                                .randomTicks()
                                                                .noOcclusion()
                                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                                                .requiresCorrectToolForDrops()
                                                                .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> SOLAR_PANEL = BLOCKS.register("solar_panel",
                                                () -> new com.stardew.craft.block.utility.SolarPanelBlock(Block.Properties.of()
                                                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                                                        .noOcclusion()
                                                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                private static DeferredBlock<Block> specialOrderUtilityBlock(String name, MapColor color, SoundType sound) {
                                return BLOCKS.register(name, () -> new Block(Block.Properties.of()
                                                .mapColor(color)
                                                .sound(sound)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));
                }

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> SPECIAL_ORDERS_BOARD = BLOCKS.register("special_orders_board",
                                                () -> new com.stardew.craft.block.decor.SpecialOrdersBoardBlock(Block.Properties.of()
                                                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                                                .strength(-1.0F, 3600000.0F)
                                                                .noLootTable()
                                                                .noOcclusion(),
                                                                "stardewcraft:block/decor/special_orders/special_orders_board/spring"));

                public static final DeferredBlock<Block> PRIZE_TICKET_BOX = BLOCKS.register("prize_ticket_box",
                                () -> new com.stardew.craft.block.decor.PrizeTicketBoxBlock(Block.Properties.of()
                                                .mapColor(MapColor.WOOD).sound(SoundType.WOOD)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                                .strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> GEODE_CRUSHER = BLOCKS.register("geode_crusher",
                                () -> new com.stardew.craft.block.utility.GeodeCrusherBlock(Block.Properties.of()
                                                .mapColor(MapColor.METAL)
                                                .sound(SoundType.METAL)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));
                public static final DeferredBlock<Block> MINI_OBELISK = BLOCKS.register("mini_obelisk",
                                () -> new com.stardew.craft.block.utility.MiniObeliskBlock(Block.Properties.of()
                                                .mapColor(MapColor.COLOR_PURPLE)
                                                .sound(SoundType.STONE)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));
                public static final DeferredBlock<Block> FARM_COMPUTER = BLOCKS.register("farm_computer",
                                () -> new com.stardew.craft.block.utility.FarmComputerBlock(Block.Properties.of()
                                                .mapColor(MapColor.METAL)
                                                .sound(SoundType.METAL)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));
                public static final DeferredBlock<Block> BONE_MILL = BLOCKS.register("bone_mill",
                                () -> new com.stardew.craft.block.utility.BoneMillBlock(Block.Properties.of()
                                                .mapColor(MapColor.TERRACOTTA_WHITE)
                                                .sound(SoundType.WOOD)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));
                @SuppressWarnings("null")
                public static final DeferredBlock<Block> COFFEE_MAKER = BLOCKS.register("coffee_maker",
                                () -> new com.stardew.craft.block.utility.CoffeeMakerBlock(Block.Properties.of()
                                                .mapColor(MapColor.METAL)
                                                .sound(SoundType.METAL)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));
                public static final DeferredBlock<Block> SIGN_OF_THE_VESSEL =
                                BLOCKS.register("sign_of_the_vessel",
                                                () -> new com.stardew.craft.block.decor.VesselSignBlock(Block.Properties.of()
                                                                .mapColor(MapColor.COLOR_BROWN)
                                                                .sound(SoundType.WOOD)
                                                                .strength(1.0F, 6.0F)
                                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                                                .noOcclusion()));
                public static final DeferredBlock<Block> STATUE_OF_ENDLESS_FORTUNE =
                                BLOCKS.register("statue_of_endless_fortune",
                                                () -> new com.stardew.craft.block.utility.DailyStatueBlock(
                                                                com.stardew.craft.blockentity.DailyStatueBlockEntity.Kind.ENDLESS_FORTUNE,
                                                                "stardewcraft:block/utility/statue_of_endless_fortune",
                                                                Block.Properties.of()
                                                                                .mapColor(MapColor.GOLD)
                                                                                .sound(SoundType.METAL)
                                                                                .noOcclusion()
                                                                                .requiresCorrectToolForDrops()
                                                                                .strength(3.0F, 6.0F)));
                public static final DeferredBlock<Block> STATUE_OF_PERFECTION =
                                BLOCKS.register("statue_of_perfection",
                                                () -> new com.stardew.craft.block.utility.DailyStatueBlock(
                                                                com.stardew.craft.blockentity.DailyStatueBlockEntity.Kind.PERFECTION,
                                                                "stardewcraft:block/utility/statue_of_perfection",
                                                                Block.Properties.of()
                                                                                .mapColor(MapColor.COLOR_PURPLE)
                                                                                .sound(SoundType.METAL)
                                                                                .noOcclusion()
                                                                                .requiresCorrectToolForDrops()
                                                                                .strength(5.0F, 10.0F)));


                @SuppressWarnings("null")
                public static final DeferredBlock<Block> CASK = BLOCKS.register("cask",
                                                () -> new com.stardew.craft.block.utility.CaskBlock(Block.Properties.of()
                                                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                                        .noOcclusion()
                                                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> CHEESE_PRESS = BLOCKS.register("cheese_press",
                                                () -> new com.stardew.craft.block.utility.CheesePressBlock(Block.Properties.of()
                                                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                                        .noOcclusion()
                                                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> MAYONNAISE_MACHINE = BLOCKS.register("mayonnaise_machine",
                                                () -> new com.stardew.craft.block.utility.MayonnaiseMachineBlock(Block.Properties.of()
                                                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                                        .noOcclusion()
                                                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
        public static final DeferredBlock<Block> HUTCH_SLIME_BALL = BLOCKS.register("hutch_slime_ball",
                () -> new com.stardew.craft.block.building.HutchSlimeBallBlock(Block.Properties.of()
                        .strength(-1F, 3600000F).sound(net.minecraft.world.level.block.SoundType.SLIME_BLOCK)
                        .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<com.stardew.craft.block.decor.WickedStatueBlock> WICKED_STATUE =
                BLOCKS.register("wicked_statue", com.stardew.craft.block.decor.WickedStatueBlock::new);
        public static final DeferredBlock<Block> SLIME_EGG_PRESS = BLOCKS.register("slime_egg_press",
                () -> new com.stardew.craft.block.utility.SlimeEggPressBlock(Block.Properties.of()
                        .strength(2.5F, 6F).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> SLIME_INCUBATOR = BLOCKS.register("slime_incubator",
                () -> new com.stardew.craft.block.utility.SlimeIncubatorBlock(Block.Properties.of()
                        .strength(2.5F, 6F).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

                public static final DeferredBlock<Block> INCUBATOR = BLOCKS.register("incubator",
                                                () -> new com.stardew.craft.block.utility.IncubatorBlock(Block.Properties.of()
                                                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                                        .noOcclusion()
                                                                        .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> OIL_MAKER = BLOCKS.register("oil_maker",
                                () -> new com.stardew.craft.block.utility.OilMakerBlock(Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> LOOM = BLOCKS.register("loom",
                                () -> new com.stardew.craft.block.utility.LoomBlock(Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                .noOcclusion()
                                                .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WORM_BIN = BLOCKS.register("worm_bin",
                        () -> new com.stardew.craft.block.utility.WormBinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FEED_TROUGH = BLOCKS.register("feed_trough",
                        () -> new com.stardew.craft.block.utility.FeedTroughBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> AUTOFEED_TROUGH = BLOCKS.register("autofeed_trough",
                        () -> new com.stardew.craft.block.utility.AutoFeedTroughBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> AUTO_GRABBER = BLOCKS.register("auto_grabber",
                        () -> new com.stardew.craft.block.utility.AutoGrabberBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> AUTO_PETTER = BLOCKS.register("auto_petter",
                        () -> new com.stardew.craft.block.utility.AutoPetterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WOODEN_CHEST = BLOCKS.register("wooden_chest",
                        () -> new com.stardew.craft.block.utility.WoodenChestBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STONE_CHEST = BLOCKS.register("stone_chest",
                        () -> new com.stardew.craft.block.utility.StoneChestBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        public static final DeferredBlock<Block> BIG_CHEST = BLOCKS.register("big_chest",
                () -> new com.stardew.craft.block.utility.StorageChestBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(1.5F, 3.0F),
                        com.stardew.craft.block.utility.ChestVariant.BIG_WOOD));

        public static final DeferredBlock<Block> BIG_STONE_CHEST = BLOCKS.register("big_stone_chest",
                () -> new com.stardew.craft.block.utility.StorageChestBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                        .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion().strength(1.5F, 3.0F),
                        com.stardew.craft.block.utility.ChestVariant.BIG_STONE));

        public static final DeferredBlock<Block> JUNIMO_CHEST = BLOCKS.register("junimo_chest",
                () -> new com.stardew.craft.block.utility.StorageChestBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(1.5F, 3.0F),
                        com.stardew.craft.block.utility.ChestVariant.JUNIMO));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FRIDGE = BLOCKS.register("fridge",
                        () -> new com.stardew.craft.block.utility.FridgeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F), "stardewcraft:block/utility/fridge"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TOWN_MAILBOX = BLOCKS.register("town_mailbox",
                        () -> new com.stardew.craft.block.utility.TownMailboxBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()
                                .strength(-1F, 3600000F).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MAILBOX = BLOCKS.register("mailbox",
                        () -> new com.stardew.craft.block.utility.MailboxBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MINI_SHIPPING_BIN = BLOCKS.register("mini_shipping_bin",
                        () -> new com.stardew.craft.block.utility.MiniShippingBinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHIPPING_BIN = BLOCKS.register("shipping_bin",
                        () -> new com.stardew.craft.block.utility.ShippingBinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HEATER = BLOCKS.register("heater",
                        () -> new com.stardew.craft.block.utility.HeaterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HAY_HOPPER = BLOCKS.register("hay_hopper",
                        () -> new com.stardew.craft.block.utility.HayHopperBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FRIENDSHIP_DOOR = BLOCKS.register("friendship_door",
                        () -> new com.stardew.craft.block.utility.FriendshipDoorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(3.0F)
                                        .noOcclusion()
                                        .ignitedByLava()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        @SuppressWarnings("null")
        // 硬度=1.5F（木质），未绑定建筑时可正常挖掉；绑定后由 onDestroyedByPlayer 拦截
        public static final DeferredBlock<Block> UPGRADE_NOTICE = BLOCKS.register("upgrade_notice",
                        () -> new com.stardew.craft.building.runtime.UpgradeNoticeBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()));
        public static final DeferredBlock<Block> CONSTRUCTION_FENCE = BLOCKS.register("construction_fence",
                () -> new com.stardew.craft.building.runtime.ConstructionFenceBlock(
                        net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().sound(SoundType.WOOD)));

        public static final DeferredBlock<Block> COOP_MANAGER = BLOCKS.register("coop_manager",
                        () -> new com.stardew.craft.block.utility.CoopManagerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(1.5F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BARN_MANAGER = BLOCKS.register("barn_manager",
                        () -> new com.stardew.craft.block.utility.BarnManagerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(1.5F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SILO_MANAGER = BLOCKS.register("silo_manager",
                        () -> new com.stardew.craft.block.utility.RuntimeSiloManagerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(1.5F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STABLE_MANAGER = BLOCKS.register("stable_manager",
                        () -> new com.stardew.craft.block.utility.ResidenceManagerBlock(
                                Block.Properties.of().sound(net.minecraft.world.level.block.SoundType.WOOD).strength(1.5F, 3600000F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/stable_manager"));
        public static final DeferredBlock<Block> SLIME_HUTCH_MANAGER = BLOCKS.register("slime_hutch_manager",
                        () -> new com.stardew.craft.block.utility.ResidenceManagerBlock(
                                PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                                        .mapColor(MapColor.COLOR_PURPLE)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/slime_hutch_manager"));
        public static final DeferredBlock<Block> CABIN_MANAGER = BLOCKS.register("cabin_manager",
                        () -> new com.stardew.craft.block.utility.ResidenceManagerBlock(
                                PortBlockProperties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/gray_brown_bricks"));
        public static final DeferredBlock<Block> FISH_POND_MANAGER = BLOCKS.register("fish_pond_manager",
                        () -> new com.stardew.craft.block.utility.FishPondManagerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(1.5F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> GREENHOUSE_JOINERY = BLOCKS.register("greenhouse_joinery",
                        () -> new com.stardew.craft.greenhouse.GreenhouseJoineryBlock(Block.Properties.of()
                                        .mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2.0F)
                                        .noOcclusion().isViewBlocking((s, l, p) -> false)
                                        .isSuffocating((s, l, p) -> false)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GREENHOUSE_MANAGER = BLOCKS.register("greenhouse_manager",
                        () -> new com.stardew.craft.block.utility.GreenhouseManagerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(1.5F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TRASH_BIN = BLOCKS.register("trash_bin",
                        () -> new com.stardew.craft.block.utility.TrashBinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DELUXE_WORM_BIN = BLOCKS.register("deluxe_worm_bin",
                        () -> new com.stardew.craft.block.utility.DeluxeWormBinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BEE_HOUSE = BLOCKS.register("bee_house",
                        () -> new com.stardew.craft.block.utility.BeeHouseBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CRAB_POT = BLOCKS.register("crab_pot",
                        () -> new com.stardew.craft.block.utility.CrabPotBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        // 需求：徒手也能很快拆（类似羊毛/更快）
                                        .strength(0.2F, 1.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WATER_LANTERN = BLOCKS.register("water_lantern",
                        () -> new com.stardew.craft.block.festival.WaterLanternBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_CYAN)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .lightLevel(state -> 15)
                                        .noCollission()
                                        .noOcclusion()
                                        .strength(0.2F, 1.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

        public static final DeferredBlock<Block> NIGHT_MARKET_FLOATING_LAMP = BLOCKS.register("night_market_floating_lamp",
                        () -> new com.stardew.craft.block.festival.NightMarketFloatBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .lightLevel(state -> 13).noCollission().noOcclusion().noLootTable()
                                        .strength(-1.0F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> POND_STONE = BLOCKS.register("pond_stone",
                        () -> new com.stardew.craft.block.utility.PondStoneBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion().strength(1.5F, 6.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FISH_NET = BLOCKS.register("fish_net",
                        () -> new com.stardew.craft.block.decor.FishNetDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 2.0F), "stardewcraft:utility/fish_net"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FISH_POND_BUCKET = BLOCKS.register("fish_pond_bucket",
                        () -> new com.stardew.craft.block.utility.FishPondBucketBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FISH_POND_WATER = BLOCKS.register("fish_pond_water",
                        () -> new com.stardew.craft.block.utility.FishPondWaterBlock(ModFluids.FISH_POND_WATER.get(), Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WATER)
                                        .noCollission()
                                        .noLootTable()
                                        .noOcclusion()
                                        .replaceable()
                                        .strength(100.0F, 3600000.0F)
                                        .sound(net.minecraft.world.level.block.SoundType.EMPTY)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MUSEUM_EXHIBIT_STAND = BLOCKS.register("museum_exhibit_stand",
                        () -> new com.stardew.craft.block.utility.MuseumExhibitStandBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));

        public static final DeferredBlock<com.stardew.craft.block.decor.UprightPianoBlock> UPRIGHT_PIANO = registerPiano("upright_piano");
        public static final DeferredBlock<com.stardew.craft.block.decor.UprightPianoBlock> DARK_PIANO = registerPiano("dark_piano");

        private static DeferredBlock<com.stardew.craft.block.decor.UprightPianoBlock> registerPiano(String id) {
                return BLOCKS.register(id, () -> new com.stardew.craft.block.decor.UprightPianoBlock(Block.Properties.of()
                                .mapColor(MapColor.WOOD).sound(SoundType.WOOD).noOcclusion().strength(2.0F, 3.0F)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:decor/common/" + id));
        }

        public static final DeferredBlock<Block> JUNIMO_PLUSH = BLOCKS.register("junimo_plush",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/junimo_plush"));

        public static final DeferredBlock<Block> STONE_JUNIMO = BLOCKS.register("stone_junimo",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .requiresCorrectToolForDrops()
                                        .noOcclusion()
                                        .strength(1.5F, 6.0F), "stardewcraft:decor/common/stone_junimo"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BED_1 = BLOCKS.register("bed_1",
                        () -> new com.stardew.craft.block.decor.BedDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/bed_1", false));

        public static final DeferredBlock<Block> CHILD_BED = BLOCKS.register("child_bed",
                        () -> new com.stardew.craft.block.decor.ChildBedBlock(PortBlockProperties.ofFullCopy(BED_1.get())));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BED_2 = BLOCKS.register("bed_2",
                        () -> new com.stardew.craft.block.decor.BedDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/bed_2", true));

        @SuppressWarnings("null")
        private static DeferredBlock<Block> registerQuiltBed(String name) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.decor.BedDecorBlock(
                        PortBlockProperties.ofFullCopy(BED_2.get()), "stardewcraft:decor/common/bed_2", true));
        }

        public static final DeferredBlock<Block> STARRY_DOUBLE_BED = registerQuiltBed("starry_double_bed");
        public static final DeferredBlock<Block> STRAWBERRY_DOUBLE_BED = registerQuiltBed("strawberry_double_bed");
        public static final DeferredBlock<Block> PIRATE_DOUBLE_BED = registerQuiltBed("pirate_double_bed");

        public static final DeferredBlock<Block> MOLDY_COUCH = BLOCKS.register("moldy_couch",
                        () -> new com.stardew.craft.block.utility.SofaBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), com.stardew.craft.block.utility.WoodenChestColorPalette.SOFA_BROWN));

        public static final DeferredBlock<Block> RETRO_COUCH = BLOCKS.register("retro_couch",
                        () -> new com.stardew.craft.block.utility.SofaBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), com.stardew.craft.item.UpholsteredSeatItem.BURNT_ORANGE));

        public static final DeferredBlock<Block> JUNIMO_COUCH = BLOCKS.register("junimo_couch",
                        () -> new com.stardew.craft.block.utility.SofaBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F)));

        public static final DeferredBlock<Block> SOFA = BLOCKS.register("sofa",
                        () -> new com.stardew.craft.block.utility.SofaBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CHAIR_1 = BLOCKS.register("chair_1",
                        () -> com.stardew.craft.block.utility.ChairBlock.woodenDiningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/chair_1"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CHAIR_2 = BLOCKS.register("chair_2",
                        () -> com.stardew.craft.block.utility.ChairBlock.woodenDiningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/chair_2"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CHAIR_3 = BLOCKS.register("chair_3",
                        () -> com.stardew.craft.block.utility.ChairBlock.woodenDiningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/chair_3"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> COUNTRY_LAMP = BLOCKS.register("country_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.CountryLamp::new);
        public static final DeferredBlock<Block> BOX_LAMP = BLOCKS.register("box_lamp",
                        com.stardew.craft.block.decor.BoxLampBlock::new);
        public static final DeferredBlock<Block> JOJA_LAMP = BLOCKS.register("joja_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.JojaLamp::new);
        public static final DeferredBlock<Block> JUNIMO_LAMP = BLOCKS.register("junimo_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.JunimoLamp::new);
        public static final DeferredBlock<Block> WIZARD_LAMP = BLOCKS.register("wizard_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.WizardLamp::new);
        public static final DeferredBlock<Block> RETRO_LAMP = BLOCKS.register("retro_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.RetroLamp::new);
        public static final DeferredBlock<Block> MODERN_LAMP = BLOCKS.register("modern_lamp",
                        com.stardew.craft.block.decor.ModernLampBlock::new);

        public static final DeferredBlock<Block> ORNATE_LAMP = BLOCKS.register("ornate_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.OrnateLamp::new);

        public static final DeferredBlock<Block> CANDLE_LAMP = BLOCKS.register("candle_lamp",
                        com.stardew.craft.block.decor.DaylightFurnitureBlock.CandleLamp::new);

        public static final DeferredBlock<Block> BRICK_FIREPLACE = BLOCKS.register("brick_fireplace",
                        () -> new com.stardew.craft.block.decor.BrickFireplaceBlock("stardewcraft:block/decor/brick_fireplace/body_0"));
        public static final DeferredBlock<Block> RETRO_FIREPLACE = BLOCKS.register("retro_fireplace",
                        com.stardew.craft.block.decor.RetroFireplaceBlock::new);
        public static final DeferredBlock<Block> JUNIMO_FIREPLACE = BLOCKS.register("junimo_fireplace",
                        com.stardew.craft.block.decor.JunimoFireplaceBlock::new);
        public static final DeferredBlock<Block> WIZARD_FIREPLACE = BLOCKS.register("wizard_fireplace",
                        com.stardew.craft.block.decor.WizardFireplaceBlock::new);
        public static final DeferredBlock<Block> JOJA_FIREPLACE = BLOCKS.register("joja_fireplace",
                        com.stardew.craft.block.decor.JojaFireplaceBlock::new);
        public static final DeferredBlock<Block> MONSTER_FIREPLACE = BLOCKS.register("monster_fireplace",
                        com.stardew.craft.block.decor.MonsterFireplaceBlock::new);
        public static final DeferredBlock<Block> STONE_FIREPLACE = BLOCKS.register("stone_fireplace",
                        () -> new com.stardew.craft.block.decor.BrickFireplaceBlock("stardewcraft:block/decor/stone_fireplace/body_0"));

        public static final DeferredBlock<Block> ELEGANT_FIREPLACE = BLOCKS.register("elegant_fireplace",
                com.stardew.craft.block.decor.ElegantFireplaceBlock::new);
        public static final DeferredBlock<Block> WOODSY_COUCH = BLOCKS.register("woodsy_couch", com.stardew.craft.block.decor.WoodsyCouchBlock::new);
        public static final DeferredBlock<Block> WIZARD_COUCH = BLOCKS.register("wizard_couch",
                        () -> new com.stardew.craft.block.decor.PaintedBenchBlock(Block.Properties.of().noOcclusion()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                .strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOL), "stardewcraft:block/decor/wizard_couch/0", 10,
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(.5,0,1,31.5,10.5,15.5),
                                        Block.box(1.5,10.5,12.5,30.5,21,15.5), Block.box(.5,10.5,1,3.5,13.5,12.5),
                                        Block.box(28.5,10.5,1,31.5,13.5,12.5))));
        public static final DeferredBlock<Block> MODERN_BENCH = BLOCKS.register("modern_bench",
                        () -> new com.stardew.craft.block.decor.PaintedBenchBlock(Block.Properties.of().noOcclusion()
                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                .strength(.7F).sound(net.minecraft.world.level.block.SoundType.METAL), "stardewcraft:block/decor/modern_bench/0", 10,
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(1,0,1,31,10,15), Block.box(1,10,12,31,24,15),
                                        Block.box(1,10,2,3,14,13), Block.box(29,10,2,31,14,13),
                                        Block.box(1,14,6,3,19,13), Block.box(29,14,6,31,19,13))));
        public static final DeferredBlock<Block> MAHOGANY_BENCH = BLOCKS.register("mahogany_bench",
                        () -> new com.stardew.craft.block.decor.PaintedBenchBlock(Block.Properties.of().noOcclusion()
                                .strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), "stardewcraft:block/decor/mahogany_bench/0", 10,
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(1,0,1,31,10,15), Block.box(1,10,12,31,26,15),
                                        Block.box(1,10,2,4,16,12), Block.box(28,10,2,31,16,12))));
        public static final DeferredBlock<Block> WALNUT_BENCH = BLOCKS.register("walnut_bench", com.stardew.craft.block.decor.WalnutBenchBlock::new);

        public static final DeferredBlock<Block> WALNUT_CHAIR = BLOCKS.register("walnut_chair",
                        () -> com.stardew.craft.block.utility.ChairBlock.woodenDiningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/chair_1"));

        public static final DeferredBlock<Block> MAHOGANY_CHAIR = BLOCKS.register("mahogany_chair",
                        () -> com.stardew.craft.block.utility.ChairBlock.woodenDiningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/chair_1"));

        public static final DeferredBlock<Block> COUNTRY_CHAIR = BLOCKS.register("country_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/country_chair", 11.0 / 16.0));

        public static final DeferredBlock<Block> KING_CHAIR = BLOCKS.register("king_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/king_chair", 12.0 / 16.0));

        public static final DeferredBlock<Block> METAL_CHAIR = BLOCKS.register("metal_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.7F), "stardewcraft:block/decor/metal_chair", 10.0 / 16.0));

        public static final DeferredBlock<Block> STUMP_SEAT = BLOCKS.register("stump_seat",
                        () -> com.stardew.craft.block.utility.ChairBlock.woodenDiningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/stump_seat", 11.0 / 16.0));

        public static final DeferredBlock<Block> CUTE_CHAIR = BLOCKS.register("cute_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/cute_chair", 10.5 / 16.0));

        public static final DeferredBlock<Block> GROOVY_CHAIR = BLOCKS.register("groovy_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/groovy_chair", 10.0 / 16.0));

        public static final DeferredBlock<Block> WINTER_CHAIR = BLOCKS.register("winter_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/winter_chair", 10.0 / 16.0));

        public static final DeferredBlock<Block> BREAKFAST_CHAIR = BLOCKS.register("breakfast_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/breakfast_chair", 11.5 / 16.0));

        public static final DeferredBlock<Block> CARVED_DINING_CHAIR = BLOCKS.register("carved_dining_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock.WithPresets(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/carved_dining_chair", 10.5 / 16.0));

        public static final DeferredBlock<Block> PLUSH_SEAT = BLOCKS.register("plush_seat",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock.WithPresets(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/plush_seat", 10.0 / 16.0,
                                "stardewcraft:block/decor/plush_seat_pink"));

        public static final DeferredBlock<Block> DARK_THRONE = BLOCKS.register("dark_throne",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:block/decor/dark_throne", 12.0 / 16.0));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_1 = BLOCKS.register("light_1",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_1"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_2 = BLOCKS.register("light_2",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_2"));

        public static final DeferredBlock<Block> J_LIGHT = BLOCKS.register("j_light",
                        () -> new com.stardew.craft.block.decor.PaintedWallLightBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.METAL).sound(SoundType.LANTERN)
                                .noOcclusion().strength(0.4F), "stardewcraft:block/decor/j_light/off"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_3 = BLOCKS.register("light_3",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_3"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_4 = BLOCKS.register("light_4",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_4"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_5 = BLOCKS.register("light_5",
                        () -> new com.stardew.craft.block.decor.PaintedWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_5"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_6 = BLOCKS.register("light_6",
                        () -> new com.stardew.craft.block.decor.PaintedWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_6"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_7 = BLOCKS.register("light_7",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_7"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_8 = BLOCKS.register("light_8",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_8"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LIGHT_9 = BLOCKS.register("light_9",
                        () -> new com.stardew.craft.block.decor.ToggleableWallLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/light_9"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CUSHION = BLOCKS.register("cushion",
                        () -> new com.stardew.craft.block.utility.CushionBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/cushion"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OFFICE_STOOL = BLOCKS.register("office_stool",
                        () -> new com.stardew.craft.block.utility.OfficeStoolBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/office_stool_collision"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OFFICE_CHAIR_2 = BLOCKS.register("office_chair_2",
                        () -> new com.stardew.craft.block.utility.OfficeChair2Block(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/office_chair_2_collision"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OFFICE_STOOL_TOP_RENDER = BLOCKS.register("office_stool_top_render",
                        () -> new com.stardew.craft.block.utility.OfficeStoolTopRenderBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OFFICE_CHAIR_2_TOP_RENDER = BLOCKS.register("office_chair_2_top_render",
                        () -> new com.stardew.craft.block.utility.OfficeChair2TopRenderBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SINK_4 = BLOCKS.register("sink_4",
                        () -> new com.stardew.craft.block.utility.MapUtilityStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.3F), "stardewcraft:decor/common/sink_4"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FLOOR_LAMP = BLOCKS.register("floor_lamp",
                        () -> new com.stardew.craft.block.decor.PaintedFloorLampBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/floor_lamp_5"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STREET_LAMP = BLOCKS.register("street_lamp",
                        () -> new com.stardew.craft.block.decor.StreetLampBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.5F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TABLE_LAMP = BLOCKS.register("table_lamp",
                        () -> new com.stardew.craft.block.utility.ToggleableDecorLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/table_lamp"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STOOL = BLOCKS.register("stool",
                        () -> new com.stardew.craft.block.utility.DyeableChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/stool", 9.0D / 16.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> IRON_STOOL = BLOCKS.register("iron_stool",
                        () -> new com.stardew.craft.block.utility.DyeableChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/iron_stool", 9.0D / 16.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DINING_CHAIR_WOOD = BLOCKS.register("dining_chair_wood",
                        () -> com.stardew.craft.block.utility.DyeableChairBlock.diningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/dining_chair_wood", 9.0D / 16.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ARCADE_MACHINE = BLOCKS.register("arcade_machine",
                        () -> new com.stardew.craft.block.decor.ArcadeMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DINING_CHAIR_IRON = BLOCKS.register("dining_chair_iron",
                        () -> com.stardew.craft.block.utility.DyeableChairBlock.diningChair(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/dining_chair_iron", 9.0D / 16.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PHOTO_FRAME = BLOCKS.register("photo_frame",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/photo_frame"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OAK_TABLE = BLOCKS.register("oak_table",
                        () -> new com.stardew.craft.block.utility.OakTableBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SPRUCE_TABLE = BLOCKS.register("spruce_table",
                        () -> new com.stardew.craft.block.utility.OakTableBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "spruce_table"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BIRCH_TABLE = BLOCKS.register("birch_table",
                        () -> new com.stardew.craft.block.utility.OakTableBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.2F), "birch_table"));

        public static final DeferredBlock<Block> COLORFUL_SET = BLOCKS.register("colorful_set",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/colorful_set", 0, 1, 14, 16, 27, 16));

        public static final DeferredBlock<Block> PLAIN_TORCH = BLOCKS.register("plain_torch",
                        () -> new com.stardew.craft.block.decor.FurnitureTorchBlock(Block.Properties.of()
                                .sound(SoundType.WOOD).noOcclusion().strength(0.6F, 1.0F),
                                "stardewcraft:block/plain_torch/holder", false));

        public static final DeferredBlock<Block> STUMP_TORCH = BLOCKS.register("stump_torch",
                        () -> new com.stardew.craft.block.decor.FurnitureTorchBlock(Block.Properties.of()
                                .sound(SoundType.WOOD).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/stump_torch", true));

        public static final DeferredBlock<Block> CLOUDS_BANNER = BLOCKS.register("clouds_banner",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(SoundType.WOOL).noOcclusion().strength(0.8F)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/clouds_banner"));

        public static final DeferredBlock<Block> SEASONAL_PLANT_E = BLOCKS.register("seasonal_plant_e",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(SoundType.DECORATED_POT).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/seasonal_plant_e/spring", 1, 0, 1, 15, 27, 15));

        public static final DeferredBlock<Block> SEASONAL_PLANT_F = BLOCKS.register("seasonal_plant_f",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(SoundType.DECORATED_POT).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/seasonal_plant_f/spring", 0, 0, 0, 16, 30, 16));

        public static final DeferredBlock<Block> SEASONAL_PLANT_A = BLOCKS.register("seasonal_plant_a",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.DECORATED_POT).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/seasonal_plant_a/spring", 2, 0, 2, 14, 12, 14));

        public static final DeferredBlock<Block> SEASONAL_PLANT_B = BLOCKS.register("seasonal_plant_b",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.DECORATED_POT).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/seasonal_plant_b/spring", 2, 0, 2, 14, 13, 14));

        // Flower Dance shop: two more seasonal planters (contents swap by season) and three wall-hung decorations.
        public static final DeferredBlock<Block> SEASONAL_PLANT_C = BLOCKS.register("seasonal_plant_c",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.DECORATED_POT).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/seasonal_plant_c/spring", 1, 0, 1, 15, 28, 15));

        public static final DeferredBlock<Block> SEASONAL_PLANT_D = BLOCKS.register("seasonal_plant_d",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/seasonal_plant_d/spring", 0, 0, 0, 16, 30, 16));

        public static final DeferredBlock<Block> WALL_FLOWER = BLOCKS.register("wall_flower",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/wall_flower"));

        public static final DeferredBlock<Block> SMALL_WALL_FLOWER = BLOCKS.register("small_wall_flower",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/small_wall_flower"));

        public static final DeferredBlock<Block> CEILING_LEAVES_A = BLOCKS.register("ceiling_leaves_a",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/ceiling_leaves_a"));

        public static final DeferredBlock<Block> CEILING_LEAVES_B = BLOCKS.register("ceiling_leaves_b",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/ceiling_leaves_b"));

        // Luau shop wall pieces: (F)2654 Wall Palm, (F)2627-2630 Jungle Decal, (F)1817-1819 Ceiling Leaves
        public static final DeferredBlock<Block> WALL_PALM = BLOCKS.register("wall_palm",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F),
                                "stardewcraft:decor/festival/wall_palm", 0, -10, 6, 16, 24, 16));

        public static final DeferredBlock<Block> JUNGLE_DECAL_A = BLOCKS.register("jungle_decal_a",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F),
                                "stardewcraft:decor/festival/jungle_decal_a"));

        public static final DeferredBlock<Block> JUNGLE_DECAL_B = BLOCKS.register("jungle_decal_b",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F),
                                "stardewcraft:decor/festival/jungle_decal_b"));

        public static final DeferredBlock<Block> JUNGLE_DECAL_C = BLOCKS.register("jungle_decal_c",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F),
                                "stardewcraft:decor/festival/jungle_decal_c"));

        public static final DeferredBlock<Block> JUNGLE_DECAL_D = BLOCKS.register("jungle_decal_d",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F),
                                "stardewcraft:decor/festival/jungle_decal_d"));

        public static final DeferredBlock<Block> CEILING_LEAVES_C = BLOCKS.register("ceiling_leaves_c",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/ceiling_leaves_c"));

        public static final DeferredBlock<Block> CEILING_LEAVES_D = BLOCKS.register("ceiling_leaves_d",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/ceiling_leaves_d"));

        public static final DeferredBlock<Block> CEILING_LEAVES_E = BLOCKS.register("ceiling_leaves_e",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion().noCollission().strength(0.4F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/ceiling_leaves_e"));


        public static final DeferredBlock<Block> DECORATIVE_PITCHFORK = BLOCKS.register("decorative_pitchfork",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F),
                                "stardewcraft:decor/festival/decorative_pitchfork", 3, 0, 1, 13, 32, 16));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PASTEL_BANNER = BLOCKS.register("pastel_banner",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.8F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/festival/pastel_banner"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FLOWER_BASKET = BLOCKS.register("flower_basket",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:decor/festival/flower_basket"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FLOWER_CLUSTER = BLOCKS.register("flower_cluster",
                        () -> new com.stardew.craft.block.decor.FlowerDanceDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SEASONAL_DECOR = BLOCKS.register("seasonal_decor",
                        () -> new com.stardew.craft.block.decor.SeasonalDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LUAU_SOUP_POT = BLOCKS.register("luau_soup_pot",
                        () -> new com.stardew.craft.block.decor.LuauGeoFestivalDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable(), "stardewcraft:decor/festival/luau_soup_pot_proxy"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LUAU_TORCH = BLOCKS.register("luau_torch",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .lightLevel(state -> 15)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/festival/luau_torch"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CONCERT_AMPLIFIER = BLOCKS.register("concert_amplifier",
                        () -> new com.stardew.craft.block.decor.ConcertPropBlock(Block.Properties.of()
                                        .strength(1.0F).sound(SoundType.METAL).noOcclusion(), "stardewcraft:event/sam_show/concert_amplifier"));
        public static final DeferredBlock<Block> CONCERT_KEYBOARD = BLOCKS.register("concert_keyboard",
                        () -> new com.stardew.craft.block.decor.ConcertPropBlock(Block.Properties.of()
                                        .strength(1.0F).sound(SoundType.METAL).noOcclusion(), "stardewcraft:event/sam_show/concert_keyboard"));
        public static final DeferredBlock<Block> CONCERT_FLYERS = BLOCKS.register("concert_flyers",
                        () -> new com.stardew.craft.block.decor.ConcertPropBlock(Block.Properties.of()
                                        .strength(1.0F).sound(SoundType.WOOD).noOcclusion(), "stardewcraft:event/sam_show/concert_flyers"));
        public static final DeferredBlock<Block> CONCERT_SIGN = BLOCKS.register("concert_sign",
                        () -> new com.stardew.craft.block.decor.ConcertPropBlock(Block.Properties.of()
                                        .strength(1.0F).sound(SoundType.WOOD).noOcclusion(), "stardewcraft:event/sam_show/concert_sign"));
        public static final DeferredBlock<Block> LUAU_SPEAKER = BLOCKS.register("luau_speaker",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/festival/luau_speaker"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LUAU_TOTEM = BLOCKS.register("luau_totem",
                        () -> new com.stardew.craft.block.decor.LuauGeoFestivalDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), "stardewcraft:decor/festival/luau_totem_proxy"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_TREE = BLOCKS.register("winter_star_tree",
                        () -> new com.stardew.craft.block.decor.WinterStarTreeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), "stardewcraft:decor/festival/winter_star_tree_proxy"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_LARGE_RED_CANDY_CANE = BLOCKS.register("winter_star_large_red_candy_cane",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/festival/winter_star_large_red_candy_cane"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_LARGE_GREEN_CANDY_CANE = BLOCKS.register("winter_star_large_green_candy_cane",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/festival/winter_star_large_green_candy_cane"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_MIXED_CANDY_CANES = BLOCKS.register("winter_star_mixed_candy_canes",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/festival/winter_star_mixed_candy_canes"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_RED_CANDY_CANES = BLOCKS.register("winter_star_red_candy_canes",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/festival/winter_star_red_candy_canes"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_GREEN_CANDY_CANES = BLOCKS.register("winter_star_green_candy_canes",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/festival/winter_star_green_candy_canes"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_PURPLE_GIFT_BOX = BLOCKS.register("winter_star_purple_gift_box",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.3F, 0.6F), "stardewcraft:decor/festival/winter_star_purple_gift_box"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_RED_GIFT_BOX = BLOCKS.register("winter_star_red_gift_box",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.3F, 0.6F), "stardewcraft:decor/festival/winter_star_red_gift_box"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_GREEN_GIFT_BOX = BLOCKS.register("winter_star_green_gift_box",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.3F, 0.6F), "stardewcraft:decor/festival/winter_star_green_gift_box"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINTER_STAR_BLUE_GIFT_BOX = BLOCKS.register("winter_star_blue_gift_box",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.3F, 0.6F), "stardewcraft:decor/festival/winter_star_blue_gift_box"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SQUID_FEST_PROMO_POSTER = BLOCKS.register("squid_fest_promo_poster",
                        () -> new com.stardew.craft.block.decor.GeoFestivalDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:geo/block/festival/squid_fest_promo_poster.geo.json"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SQUID_FEST_REQUIREMENT_POSTER = BLOCKS.register("squid_fest_requirement_poster",
                        () -> new com.stardew.craft.block.decor.GeoFestivalDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:geo/block/festival/squid_fest_requirement_poster.geo.json",
                                        "stardewcraft.squid_fest.sign"));

        public static final DeferredBlock<Block> FAIR_BARBECUE = BLOCKS.register("fair_barbecue",
                com.stardew.craft.festival.fair.FairBarbecueBlock::new);
        public static final DeferredBlock<Block> FAIR_ANIMAL_PEN = BLOCKS.register("fair_animal_pen",
                com.stardew.craft.festival.fair.FairAnimalPenBlock::new);
        public static final DeferredBlock<Block> FAIR_DINING_PIECE = festivalParts("fair_dining_piece", new double[][][] {
                        {{5, 0, 3.5, 16, 9, 12.5}, {5, 0, 3.5, 16, 9, 12.5}},
                        {{0, 7, 3.5, 16, 9, 12.5}, {0, 7, 3.5, 16, 9, 12.5}},
                        {{0, 0, 3.5, 11, 9, 12.5}, {0, 0, 3.5, 11, 9, 12.5}},
                        {{6, 0, 6, 10, 6, 10}, null},
                        {{2.5, 0, 4.5, 13.5, 3, 11.5}, null}});
        public static final DeferredBlock<Block> FAIR_CRAFT_EXHIBIT = BLOCKS.register("fair_craft_exhibit",
                com.stardew.craft.festival.fair.FairSceneryBlock.CraftExhibit::new);
        public static final DeferredBlock<Block> FAIR_PAVILION = BLOCKS.register("fair_pavilion",
                com.stardew.craft.festival.fair.FairSceneryBlock.Pavilion::new);
        public static final DeferredBlock<Block> FAIR_ENTRANCE_BANNER = BLOCKS.register("fair_entrance_banner",
                com.stardew.craft.festival.fair.FairSceneryBlock.EntranceBanner::new);
        public static final DeferredBlock<Block> FAIR_GALLERY_SCENERY = BLOCKS.register("fair_gallery_scenery",
                        com.stardew.craft.festival.fair.FairGallerySceneryBlock::new);

        public static final DeferredBlock<Block> FAIR_GRANGE_STAND = BLOCKS.register("fair_grange_stand",
                        () -> new com.stardew.craft.block.decor.FairGrangeStandBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().strength(-1.0F, 3600000.0F).noLootTable()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FAIR_STRENGTH_TESTER = BLOCKS.register("fair_strength_tester",
                        () -> new com.stardew.craft.block.decor.FairStrengthTesterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable(), "stardewcraft:decor/festival/fair_strength_tester_proxy"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FAIR_WHEEL = BLOCKS.register("fair_wheel",
                        () -> new com.stardew.craft.block.decor.FairWheelBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable(), "stardewcraft:decor/festival/fair_wheel"));

        public static final DeferredBlock<Block> SUIT_OF_ARMOR = BLOCKS.register("suit_of_armor",
                        () -> new com.stardew.craft.block.decor.DesertPrizeFurniture(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().strength(2.0F, 6.0F),
                                        "stardewcraft:decor/night_market/suit_of_armor", 1, 2, 1,
                                        com.stardew.craft.block.decor.DesertPrizeFurniture.Mount.FLOOR, 3, 0, 4, 14, 31, 14));

        public static final DeferredBlock<Block> STONE_PARROT = BLOCKS.register("stone_parrot",
                        () -> new com.stardew.craft.block.decor.DesertPrizeFurniture(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion().strength(1.5F, 6.0F),
                                        "stardewcraft:decor/night_market/stone_parrot", 1, 2, 1,
                                        com.stardew.craft.block.decor.DesertPrizeFurniture.Mount.FLOOR, 1, 0, 2, 15, 23.5, 16));

        public static final DeferredBlock<Block> LOG_SECTION = BLOCKS.register("log_section",
                        () -> new com.stardew.craft.block.decor.DesertPrizeFurniture(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(1.5F, 3.0F),
                                        "stardewcraft:decor/night_market/log_section", 1, 1, 1,
                                        com.stardew.craft.block.decor.DesertPrizeFurniture.Mount.FLOOR, 1, 0, 1, 15, 5, 15));

        public static final DeferredBlock<Block> STONE_OWL_DECORATIVE = BLOCKS.register("stone_owl_decorative",
                        () -> new com.stardew.craft.block.decor.DesertPrizeFurniture(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion().strength(1.5F, 6.0F),
                                        "stardewcraft:decor/night_market/stone_owl_decorative", 1, 2, 1,
                                        com.stardew.craft.block.decor.DesertPrizeFurniture.Mount.FLOOR, 1, 0, 3, 15, 22.25, 15));

        public static final DeferredBlock<Block> STONE_FROG = BLOCKS.register("stone_frog",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion().strength(1.5F, 6.0F), "stardewcraft:decor/festival/stone_frog", true));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FAIR_GRAVE_STONE = BLOCKS.register("fair_grave_stone",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/festival/fair_grave_stone", true));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SPIRIT_EVE_TV = BLOCKS.register("spirit_eve_tv",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().lightLevel(state -> 4).strength(-1F, 3600000F).noLootTable(),
                                        "stardewcraft:decor/common/tv_1"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SPIRIT_EVE_SPIDER_STATUE = BLOCKS.register("spirit_eve_spider_statue",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/festival/spirit_eve_spider_statue",
                                        0.0D, 0.0D, 0.0D, 16.0D, 6.5D, 16.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SPIRIT_EVE_JACK_O_LANTERN = BLOCKS.register("spirit_eve_jack_o_lantern",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_ORANGE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .lightLevel(state -> 15)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/festival/spirit_eve_jack_o_lantern"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FAIR_GRILL = BLOCKS.register("fair_grill",
                        () -> new com.stardew.craft.block.decor.FairGrillBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/festival/fair_grill"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PLUSH_BUNNY = BLOCKS.register("plush_bunny",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.8F), "stardewcraft:decor/festival/plush_bunny"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LAWN_FLAMINGO = BLOCKS.register("lawn_flamingo",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.8F), "stardewcraft:decor/festival/lawn_flamingo"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DESERT_FESTOON_POST = BLOCKS.register("desert_festoon_post",
                        () -> new com.stardew.craft.block.decor.FestoonPostBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(SoundType.WOOD).strength(1.5F).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> MEDICAL_PRIVACY_SCREEN = BLOCKS.register("medical_privacy_screen",
                        () -> new com.stardew.craft.block.decor.MedicalPrivacyScreenBlock(Block.Properties.of()
                                        .sound(SoundType.METAL).strength(1F).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOLIDAY_RIBBON_POST = BLOCKS.register("holiday_ribbon_post",
                        () -> new com.stardew.craft.block.decor.HolidayRibbonPostBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.8F)));

        public static final DeferredBlock<Block> SEWING_MACHINE = BLOCKS.register("sewing_machine",
                        () -> new com.stardew.craft.block.utility.HomeSewingMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(SoundType.WOOD).noOcclusion().strength(2F, 3F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> EMILY_SEWING_MACHINE = BLOCKS.register("emily_sewing_machine",
                        () -> new com.stardew.craft.shop.EmilySewingMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(SoundType.WOOD).noOcclusion().noLootTable()
                                        .strength(-1F, 3600000F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> EMILY_DYE_POTS = BLOCKS.register("emily_dye_pots",
                        () -> new com.stardew.craft.shop.EmilyDyePotsBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(SoundType.WOOD).noOcclusion().noLootTable()
                                        .strength(-1F, 3600000F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> KROBUS_CASH_BOX = BLOCKS.register("krobus_cash_box",
                        () -> new com.stardew.craft.shop.KrobusCashBoxBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(SoundType.COPPER).noOcclusion().noLootTable()
                                        .strength(-1F, 3600000F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> MARNIE_MONEY_BOX = BLOCKS.register("marnie_money_box",
                        () -> new com.stardew.craft.shop.ShopMoneyBoxBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(SoundType.WOOD).noOcclusion().noLootTable()
                                        .strength(-1F, 3600000F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SPRUCE_COUNTER = BLOCKS.register("spruce_counter",
                        () -> new com.stardew.craft.block.utility.SpruceCounterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OAK_ROUND_TABLE = BLOCKS.register("oak_round_table",
                        () -> new com.stardew.craft.block.utility.OakRoundTableBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TABLE_LANTERN = BLOCKS.register("table_lantern",
                        () -> new com.stardew.craft.block.utility.ToggleableDecorLightBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.LANTERN)
                                        .noOcclusion()
                                        .strength(0.2F), "stardewcraft:decor/common/table_lantern"));

        public static final DeferredBlock<Block> SAMS_BOOMBOX = BLOCKS.register("sams_boombox",
                        () -> new com.stardew.craft.block.utility.SamsBoomboxBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY)
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JUKEBOX = BLOCKS.register("jukebox",
                        () -> new com.stardew.craft.block.utility.MiniJukeboxBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F)));

        // 地图装饰：皮埃尔商店（第一批）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_BASKET = BLOCKS.register("shop_basket",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/2"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_1 = BLOCKS.register("shop_crate_fruit_1",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_1"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_2 = BLOCKS.register("shop_crate_fruit_2",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_2"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_3 = BLOCKS.register("shop_crate_fruit_3",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_3"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_4 = BLOCKS.register("shop_crate_fruit_4",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_4"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_5 = BLOCKS.register("shop_crate_fruit_5",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_5"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_6 = BLOCKS.register("shop_crate_fruit_6",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_6"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_7 = BLOCKS.register("shop_crate_fruit_7",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_7"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_8 = BLOCKS.register("shop_crate_fruit_8",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_8"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_9 = BLOCKS.register("shop_crate_fruit_9",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_9"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_CRATE_FRUIT_10 = BLOCKS.register("shop_crate_fruit_10",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/3_10"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_PACK_BOX = BLOCKS.register("shop_pack_box",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/4_1"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_COUNTER_1 = BLOCKS.register("shop_counter_1",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(1.0F, 1.0F), "stardewcraft:decor/pierre_shop/5_1", true));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_COUNTER_2 = BLOCKS.register("shop_counter_2",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(1.0F, 1.0F), "stardewcraft:decor/pierre_shop/5_2", true));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_COUNTER_3 = BLOCKS.register("shop_counter_3",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(1.0F, 1.0F), "stardewcraft:decor/pierre_shop/5_3", true));

        public static final DeferredBlock<Block> CINEMA_CARPET = BLOCKS.register("cinema_carpet",
                        com.stardew.craft.communitycenter.block.CinemaCarpetBlock::new);

        public static final DeferredBlock<Block> CINEMA_SEAT = BLOCKS.register("cinema_seat",
                        com.stardew.craft.block.utility.CinemaSeatBlock::new);

        public static final DeferredBlock<Block> CINEMA_FLOOR_REEL = BLOCKS.register("cinema_floor_reel",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                .noCollission().noLootTable().strength(-1, 3600000).sound(net.minecraft.world.level.block.SoundType.METAL)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/cinema/floor_reel", .25, 0, 1, 15, 4, 16));

        public static final DeferredBlock<Block> CINEMA_PROJECTOR = BLOCKS.register("cinema_projector",
                        com.stardew.craft.communitycenter.block.CinemaProjectorBlock::new);

        public static final DeferredBlock<Block> CINEMA_CRANE = BLOCKS.register("cinema_crane",
                        com.stardew.craft.communitycenter.block.CinemaCraneBlock::new);

        // Legacy foyer registry IDs for saved chunks. New layouts use FLOORING_BLOCK.
        public static final DeferredBlock<Block> CINEMA_FOYER_TERRAZZO = BLOCKS.register("cinema_foyer_terrazzo",
                        () -> new Block(PortBlockProperties.ofFullCopy(Blocks.POLISHED_ANDESITE).noLootTable().strength(-1, 3600000)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> CINEMA_FOYER_GLAZED_TILE = BLOCKS.register("cinema_foyer_glazed_tile",
                        () -> new Block(PortBlockProperties.ofFullCopy(Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA).noLootTable().strength(-1, 3600000)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> CINEMA_CONCESSION = BLOCKS.register("cinema_concession",
                        com.stardew.craft.communitycenter.block.CinemaConcessionBlock::new);

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock> CINEMA_SODA_FOUNTAIN =
                        BLOCKS.register("cinema_soda_fountain", () -> new com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock("soda_fountain", 0));
        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock> CINEMA_POPCORN_MACHINE =
                        BLOCKS.register("cinema_popcorn_machine", () -> new com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock("popcorn_machine", 6));

        public static final DeferredBlock<Block> CINEMA_CONCESSION_CABINET = BLOCKS.register("cinema_concession_cabinet",
                        com.stardew.craft.communitycenter.block.CinemaConcessionCabinetBlock::new);

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaFoyerSignBlock> CINEMA_FOYER_SIGN =
                        BLOCKS.register("cinema_foyer_sign", com.stardew.craft.communitycenter.block.CinemaFoyerSignBlock::new);

        public static final DeferredBlock<Block> CINEMA_CHECKOUT_REGISTER = BLOCKS.register("cinema_checkout_register",
                        () -> new com.stardew.craft.communitycenter.block.CinemaCheckoutBlock("register", SoundType.METAL));
        public static final DeferredBlock<Block> CINEMA_CHECKOUT_SUPPLIES = BLOCKS.register("cinema_checkout_supplies",
                        () -> new com.stardew.craft.communitycenter.block.CinemaCheckoutBlock("supplies", SoundType.WOOL));
        public static final DeferredBlock<Block> CINEMA_LOUNGE_TABLE = BLOCKS.register("cinema_lounge_table",
                        com.stardew.craft.communitycenter.block.CinemaLoungeTableBlock::new);
        public static final DeferredBlock<Block> CINEMA_PLANTED_COUNTER = BLOCKS.register("cinema_planted_counter",
                        () -> new com.stardew.craft.communitycenter.block.CinemaCheckoutBlock("planted_counter", SoundType.STONE));

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock> CINEMA_SNACK_RACK =
                        BLOCKS.register("cinema_snack_rack", () -> new com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock("snack_rack", 0));

        public static final DeferredBlock<MapDecorStaticBlock> CINEMA_DISPLAY_COOLER =
                        BLOCKS.register("cinema_display_cooler", () -> new MapDecorStaticBlock(
                                        Block.Properties.of().strength(-1, 3600000).sound(SoundType.METAL).noOcclusion()
                                                        .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/cinema/display_cooler_main"));

        public static final DeferredBlock<MapDecorStaticBlock> CINEMA_MENU_BOARD =
                        BLOCKS.register("cinema_menu_board", () -> new MapDecorStaticBlock(
                                        Block.Properties.of().strength(-1, 3600000).sound(SoundType.METAL)
                                                        .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/cinema/menu_board", 0, 0, 13, 32, 16, 16));

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaWainscotBlock> CINEMA_FOYER_WAINSCOT =
                        BLOCKS.register("cinema_foyer_wainscot", com.stardew.craft.communitycenter.block.CinemaWainscotBlock::new);

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaFoyerDoorBlock> CINEMA_FOYER_DOOR =
                        BLOCKS.register("cinema_foyer_door", com.stardew.craft.communitycenter.block.CinemaFoyerDoorBlock::new);

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaScreenBlock> CINEMA_SCREEN =
                        BLOCKS.register("cinema_screen", com.stardew.craft.communitycenter.block.CinemaScreenBlock::new);
        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaLintelBlock> CINEMA_LINTEL =
                        BLOCKS.register("cinema_lintel", com.stardew.craft.communitycenter.block.CinemaLintelBlock::new);

        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaCurtainBlock> CINEMA_CURTAIN =
                        BLOCKS.register("cinema_curtain", com.stardew.craft.communitycenter.block.CinemaCurtainBlock::new);

        public static final DeferredBlock<Block> CINEMA_MARQUEE = BLOCKS.register("cinema_marquee",
                        com.stardew.craft.communitycenter.block.CinemaMarqueeBlock::new);

        public static final DeferredBlock<Block> CINEMA_POSTER_CASE = BLOCKS.register("cinema_poster_case",
                        com.stardew.craft.communitycenter.block.CinemaPosterBlock::new);

        public static final DeferredBlock<Block> CINEMA_TICKET_WINDOW = BLOCKS.register("cinema_ticket_window",
                        com.stardew.craft.communitycenter.block.CinemaTicketWindowBlock::new);

        public static final DeferredBlock<Block> ABANDONED_JOJA_FIXTURE = BLOCKS.register("abandoned_joja_fixture",
                        com.stardew.craft.communitycenter.block.AbandonedJojaFixtureBlock::new);

        public static final DeferredBlock<Block> JOJA_WAREHOUSE_SCENERY = BLOCKS.register("joja_warehouse_scenery",
                        com.stardew.craft.communitycenter.block.JojaWarehouseSceneryBlock::new);

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SUPERMARKET_SHELF_1 = BLOCKS.register("supermarket_shelf_1",
                        () -> new com.stardew.craft.block.decor.JojaShelfBlock(Block.Properties.of()
                                        .mapColor(MapColor.METAL).sound(SoundType.METAL)
                                        .noOcclusion().strength(2.0F, 6.0F), 1));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SUPERMARKET_SHELF_2 = BLOCKS.register("supermarket_shelf_2",
                        () -> new com.stardew.craft.block.decor.JojaShelfBlock(Block.Properties.of()
                                        .mapColor(MapColor.METAL).sound(SoundType.METAL)
                                        .noOcclusion().strength(2.0F, 6.0F), 2));

        // Joja 超市相关：快递盒、购物篮、购物车和冰柜各自独立。
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JOJA_SUPERMARKET_CRATE = BLOCKS.register("joja_supermarket_crate",
                        () -> new com.stardew.craft.block.decor.JojaParcelBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(0.8F, 1.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SUPERMARKET_CART = BLOCKS.register("supermarket_cart",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/supermarket_cart",
                                        0, 0, 0, 16, 16, 32));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOPPING_BASKET = BLOCKS.register("shopping_basket",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/shopping_basket",
                                        2, 0, 0, 14, 9, 16));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SUPERMARKET_FREEZER = BLOCKS.register("supermarket_freezer",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.0F, 1.0F), "stardewcraft:decor/common/supermarket_freezer"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_SHIPPING_BIN = BLOCKS.register("shop_shipping_bin",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/pierre_shop/7_1"));

        // 地图装饰：地毯（地面）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_PANEL = BLOCKS.register("wall_panel",
                        () -> new com.stardew.craft.block.decor.WallPanelBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.4F, 0.8F)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> FLOOR_DIVIDER = BLOCKS.register("floor_divider",
                        () -> new com.stardew.craft.block.decor.FloorDividerBlock(Block.Properties.of()
                                .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().noCollission().instabreak()));

        public static final DeferredBlock<Block> CARPET_1 = BLOCKS.register("carpet_1",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_1"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_2 = BLOCKS.register("carpet_2",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_2"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_3 = BLOCKS.register("carpet_3",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_3"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_4 = BLOCKS.register("carpet_4",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_4"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_5 = BLOCKS.register("carpet_5",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_5"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_6 = BLOCKS.register("carpet_6",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_6"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_7 = BLOCKS.register("carpet_7",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_7"));
        public static final DeferredBlock<Block> WIZARD_STONE_FLOORING = BLOCKS.register("wizard_stone_flooring",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN).sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion().instabreak(), "stardewcraft:decor/carpet/wizard_stone_flooring"));
        public static final DeferredBlock<Block> WOODCUT_RUG = BLOCKS.register("woodcut_rug",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/woodcut_rug"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_8 = BLOCKS.register("carpet_8",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_8"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_9 = BLOCKS.register("carpet_9",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_9"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_10 = BLOCKS.register("carpet_10",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_10"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_11 = BLOCKS.register("carpet_11",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_11"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_12 = BLOCKS.register("carpet_12",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_12"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_13 = BLOCKS.register("carpet_13",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_13"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_14 = BLOCKS.register("carpet_14",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_14"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_15 = BLOCKS.register("carpet_15",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_15"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_16 = BLOCKS.register("carpet_16",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_16"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_17 = BLOCKS.register("carpet_17",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_17"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_18 = BLOCKS.register("carpet_18",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_18"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_19 = BLOCKS.register("carpet_19",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_19"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_20 = BLOCKS.register("carpet_20",
                        () -> new com.stardew.craft.block.decor.PaintedCarpetBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_20"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> CARPET_21 = BLOCKS.register("carpet_21",
                        () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().instabreak(), "stardewcraft:decor/carpet/carpet_21"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_HANGING_SMALL_A = BLOCKS.register("wall_hanging_small_a",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_hanging_small_a"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_NOTICE_BOARD_SMALL = BLOCKS.register("wall_notice_board_small",
                        () -> new com.stardew.craft.block.decor.WallBulletinNotesBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_notice_board_small", false));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_HANGING_SMALL_B = BLOCKS.register("wall_hanging_small_b",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_hanging_small_b"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_BULLETIN_NOTES = BLOCKS.register("wall_bulletin_notes",
                        () -> new com.stardew.craft.block.decor.WallBulletinNotesBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_bulletin_notes", true));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_HANGING_STRIP = BLOCKS.register("wall_hanging_strip",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_SWITCH_PANEL = BLOCKS.register("wall_switch_panel",
                        () -> new com.stardew.craft.block.decor.MapDecorWallSwitchBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_HANGING_TRIPTYCH = BLOCKS.register("wall_hanging_triptych",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_hanging_triptych"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_HANGING_ORNAMENT = BLOCKS.register("wall_hanging_ornament",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_NOTICE_BOARD_MEDIUM = BLOCKS.register("wall_notice_board_medium",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_FRAME_WIDE = BLOCKS.register("wall_frame_wide",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_frame_wide"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_FRAME_DOUBLE = BLOCKS.register("wall_frame_double",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_frame_double"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_STICKY_NOTES = BLOCKS.register("wall_sticky_notes",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_POSTER_GAMEPAD = BLOCKS.register("wall_poster_gamepad",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_POSTER_DOLPHIN = BLOCKS.register("wall_poster_dolphin",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_POSTER_GAME_CHARACTER = BLOCKS.register("wall_poster_game_character",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_OUTLET = BLOCKS.register("wall_outlet",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_PHOTO_WHITE_HALL = BLOCKS.register("wall_photo_white_hall",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_photo_white_hall"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_BLACKSMITH_SIGN = BLOCKS.register("wall_blacksmith_sign",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_blacksmith_sign"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_BLACKSMITH_HAMMERS = BLOCKS.register("wall_blacksmith_hammers",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/wall_blacksmith_hammers"));
        // Permanent public-room fittings unlocked by the team, with no inventory form.
        private static DeferredBlock<Block> saloonWallFitting(String id, String model, MapColor color, SoundType sound,
                        double minY, double minZ, double maxY) {
                return BLOCKS.register(id, () -> new com.stardew.craft.block.decor.WallDecalBlock(Block.Properties.of()
                                .mapColor(color).sound(sound).noCollission().forceSolidOn().noOcclusion()
                                .strength(-1, 3600000).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/saloon/" + model, 0, minY, minZ, 16, maxY));
        }

        public static final DeferredBlock<NpcRoomSurfaceBlock> SALOON_SPORTS_PANELLING = BLOCKS.register("saloon_sports_panelling",
                        () -> new NpcRoomSurfaceBlock(Block.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD)
                                        .strength(-1, 3600000).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> SALOON_TEAM_FRAMES = saloonWallFitting("saloon_team_frames", "team_frames",
                        MapColor.WOOD, SoundType.WOOD, 7, 14.5, 27);
        public static final DeferredBlock<Block> SALOON_WALL_GRIDBALL = saloonWallFitting("saloon_wall_gridball", "mounted_gridball",
                        MapColor.COLOR_BROWN, SoundType.WOOL, 2, 8.5, 14);
        public static final DeferredBlock<Block> SALOON_TEAM_HELMET = saloonWallFitting("saloon_team_helmet", "team_helmet",
                        MapColor.COLOR_GREEN, SoundType.METAL, 0.5, 4, 15);
        public static final DeferredBlock<Block> SALOON_TEAM_PENNANT = saloonWallFitting("saloon_team_pennant", "team_pennant",
                        MapColor.COLOR_BLUE, SoundType.WOOL, 2, 10.5, 14);
        public static final DeferredBlock<com.stardew.craft.block.decor.MarniePortraitBlock> MARNIE_PORTRAIT =
                        BLOCKS.register("marnie_portrait", com.stardew.craft.block.decor.MarniePortraitBlock::new);
        public static final DeferredBlock<Block> FIRST_PAINTING = BLOCKS.register("first_painting",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(0.6F, 1.0F)
                                        .noCollission().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:event/leah/painting/first_painting", -12, 4, 13, 13, 26));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SQUID_KID_PAINTING = BLOCKS.register("squid_kid_painting",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(0.6F, 1.0F), "stardewcraft:block/decor/squid_kid_painting"));

        public static final DeferredBlock<Block> MOUNTED_TROUT = BLOCKS.register("mounted_trout",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .noOcclusion().strength(0.6F, 1.0F),
                                        "stardewcraft:block/decor/mounted_trout"));

        public static final DeferredBlock<com.stardew.craft.festival.nightmarket.NightMarketEaselBlock> NIGHT_MARKET_PAINTING_EASEL =
                        BLOCKS.register("night_market_painting_easel", () -> new com.stardew.craft.festival.nightmarket.NightMarketEaselBlock(
                                        Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()
                                                        .strength(0.6F, 1.0F).noLootTable()));
        public static final DeferredBlock<Block> CEILING_FLAGS = BLOCKS.register("ceiling_flags",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of().noOcclusion()
                        .noCollission().strength(.2F).sound(SoundType.WOOL), "stardewcraft:block/decor/penny/ceiling_flags",0,9,14,16,16));
        public static final DeferredBlock<Block> QUEEN_OF_THE_GEM_SEA = bedroomPainting("queen_of_the_gem_sea", -15.5, 3, 31.5, 29);
        public static final DeferredBlock<Block> DECORATIVE_LANTERN = BLOCKS.register("decorative_lantern",
                        () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.4F).sound(SoundType.COPPER),
                                "stardewcraft:block/decor/penny/decorative_lantern", 1, 1, 1, DesertPrizeFurniture.Mount.FLOOR,
                                3, 0, 3, 13, 15, 13));
        public static final DeferredBlock<Block> SMALL_CRYSTAL = BLOCKS.register("small_crystal",
                        () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.4F).sound(SoundType.AMETHYST),
                                "stardewcraft:block/decor/penny/small_crystal", 1, 1, 1, DesertPrizeFurniture.Mount.FLOOR,
                                3.5, 0, 3.5, 12.5, 12, 12.5));
        public static final DeferredBlock<Block> MINERS_CREST = BLOCKS.register("miners_crest",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.METAL).noOcclusion().strength(.8F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/miners_crest", 0, 4, 9.5, 32, 23));
        public static final DeferredBlock<Block> HANGING_SHIELD = BLOCKS.register("hanging_shield",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.6F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/hanging_shield", 2, 2, 11, 14, 15));
        public static final DeferredBlock<Block> NEEDLEPOINT_FLOWER = BLOCKS.register("needlepoint_flower",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/needlepoint_flower", 0, 2, 12, 16, 30));
        public static final DeferredBlock<Block> LITTLE_PHOTOS = BLOCKS.register("little_photos",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOL).noOcclusion().strength(.2F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/little_photos", 0, 11, 14, 13, 28));
        public static final DeferredBlock<Block> A_NIGHT_ON_ECO_HILL = BLOCKS.register("a_night_on_eco_hill",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/a_night_on_eco_hill", 1, 3, 12, 31, 29));
        public static final DeferredBlock<Block> PIG_PAINTING = BLOCKS.register("pig_painting",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/pig_painting", false));
        public static final DeferredBlock<Block> WITCH_BROOM = BLOCKS.register("witch_broom",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/witch_broom", false));
        public static final DeferredBlock<Block> HANGING_FISH = BLOCKS.register("hanging_fish",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/hanging_fish", false));
        public static final DeferredBlock<Block> JADE_HILLS = BLOCKS.register("jade_hills",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/jade_hills", -16, 4, 12, 31, 30));
        public static final DeferredBlock<Block> BURNT_OFFERING = BLOCKS.register("burnt_offering",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/burnt_offering", 5, 3, 12, 29, 29));
        public static final DeferredBlock<Block> PRIMAL_MOTION = BLOCKS.register("primal_motion",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/primal_motion", 0, 3, 12, 32, 30));
        public static final DeferredBlock<Block> HIGHWAY_89 = BLOCKS.register("highway_89",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/highway_89", 1, 5, 12, 31, 31));
        public static final DeferredBlock<Block> SPIRES = BLOCKS.register("spires",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/spires", 1, 5, 12, 31, 31));
        public static final DeferredBlock<Block> SUN_44 = BLOCKS.register("sun_44",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/sun_44", 0, 3, 12, 31, 31));
        public static final DeferredBlock<Block> SUN_45 = BLOCKS.register("sun_45",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/sun_45", 2, 1, 12, 14, 15));
        public static final DeferredBlock<Block> LITTLE_TREE = BLOCKS.register("little_tree",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/little_tree", 1, 1, 12, 14, 15));
        public static final DeferredBlock<Block> THE_MUZZAMAROO = BLOCKS.register("the_muzzamaroo",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/the_muzzamaroo", 0, 3, 12, 32, 29));
        public static final DeferredBlock<Block> PATHWAYS = BLOCKS.register("pathways",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/pathways", 0, 2, 12, 32, 29));
        public static final DeferredBlock<Block> VANILLA_VILLA = BLOCKS.register("vanilla_villa",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/vanilla_villa", 0, 2, 12, 31, 30));
        public static final DeferredBlock<Block> KITEMASTER_95 = BLOCKS.register("kitemaster_95",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/kitemaster_95", 0, 2, 12, 32, 29));
        public static final DeferredBlock<Block> DANCING_GRASS = BLOCKS.register("dancing_grass",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/dancing_grass", 0, 3, 12, 16, 29));
        public static final DeferredBlock<Block> VGA_PARADISE = BLOCKS.register("vga_paradise",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/vga_paradise", 0, 4, 13, 32, 31));
        public static final DeferredBlock<Block> WALLFLOWER_PAL = BLOCKS.register("wallflower_pal",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/wallflower_pal", 1, 5, 13, 29, 28));
        public static final DeferredBlock<Block> CALICO_FALLS = BLOCKS.register("calico_falls",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/calico_falls", 0, 4, 14, 32, 29));
        public static final DeferredBlock<Block> SKULL_POSTER = BLOCKS.register("skull_poster",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/skull_poster", 1, 8, 14, 14, 26));
        public static final DeferredBlock<Block> JOJA_COLA_LIGHT = BLOCKS.register("joja_cola_light",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/joja_cola_light", -16, 8, 11, 32, 29));
        public static final DeferredBlock<Block> BOAT_PAINTING = BLOCKS.register("boat_painting",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/boat_painting", 0, 2, 12, 32, 29));
        public static final DeferredBlock<Block> VISTA_PAINTING = BLOCKS.register("vista_painting",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/vista_painting", 2, 5, 12, 30, 26));
        public static final DeferredBlock<Block> WALL_BASKET = BLOCKS.register("wall_basket",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/wall_basket", 2, 6, 3, 30, 30));
        public static final DeferredBlock<Block> PYRAMID_DECAL = BLOCKS.register("pyramid_decal",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/pyramid_decal", 1, 2, 15.75, 30, 32));
        public static final DeferredBlock<Block> BLUEBERRIES_PAINTING = BLOCKS.register("blueberries_painting",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/blueberries_painting", 1, 6, 13, 14, 20));
        public static final DeferredBlock<Block> MONSTER_DANGLERS = BLOCKS.register("monster_danglers",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/monster_danglers", 0, 2, 11, 32, 16));
        public static final DeferredBlock<Block> WORLD_MAP = BLOCKS.register("world_map",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().strength(0.2F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:block/decor/world_map", 0, 0, 14.25, 30, 20));
        public static final DeferredBlock<Block> BLUE_CITY = bedroomPainting("blue_city", 1.5, 1, 14.5, 15);

        private static DeferredBlock<Block> bedroomPainting(String name, double x1, double y1, double x2, double y2) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.decor.WallDecalBlock(
                                Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.6F, 1.0F),
                                "stardewcraft:decor/wall_decor/penny/" + name, x1, y1, 14.5, x2, y2));
        }

        public static final DeferredBlock<Block> RED_EAGLE = nightMarketPainting("red_eagle");
        public static final DeferredBlock<Block> PORTRAIT_OF_A_MERMAID = nightMarketPainting("portrait_of_a_mermaid");
        public static final DeferredBlock<Block> SOLAR_KINGDOM = nightMarketPainting("solar_kingdom");
        public static final DeferredBlock<Block> CLOUDS = nightMarketPainting("clouds");
        public static final DeferredBlock<Block> THOUSAND_YEARS_FROM_NOW = nightMarketPainting("1000_years_from_now");
        public static final DeferredBlock<Block> THREE_TREES = nightMarketPainting("three_trees");
        public static final DeferredBlock<Block> THE_SERPENT = nightMarketPainting("the_serpent");
        public static final DeferredBlock<Block> TROPICAL_FISH_173 = nightMarketPainting("tropical_fish_173");
        public static final DeferredBlock<Block> LAND_OF_CLAY = nightMarketPainting("land_of_clay");

        // Source IDs 1838 through 1854 in Lupini's three-year rotation.
        public static final java.util.List<DeferredBlock<Block>> NIGHT_MARKET_PAINTINGS = java.util.List.of(
                RED_EAGLE, PORTRAIT_OF_A_MERMAID, SOLAR_KINGDOM, CLOUDS, THOUSAND_YEARS_FROM_NOW,
                THREE_TREES, THE_SERPENT, TROPICAL_FISH_173, LAND_OF_CLAY);

        private static DeferredBlock<Block> nightMarketPainting(String name) {
                return BLOCKS.register(name,
                                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                                .noOcclusion()
                                                .strength(0.6F, 1.0F),
                                                "stardewcraft:decor/wall_decor/night_market/" + name));
        }

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_WINDOW_1 = BLOCKS.register("shop_window_1",
                        () -> new com.stardew.craft.block.decor.ShopWindowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/pierre_shop/window_1"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHOP_WINDOW_2 = BLOCKS.register("shop_window_2",
                        () -> new com.stardew.craft.block.decor.ShopWindowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/pierre_shop/window_2"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FIREPLACE_LARGE = BLOCKS.register("fireplace_large",
                        () -> new com.stardew.craft.block.decor.LargeFireplaceDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(1.5F, 6.0F), "stardewcraft:decor/common/fireplace_1"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BONSAI_1 = BLOCKS.register("bonsai_1",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/bamboo_planter",
                                        0.0D, 0.0D, 0.0D, 16.0D, 32.0D, 16.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BONSAI_2 = BLOCKS.register("bonsai_2",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/hibiscus_planter",
                                        0.0D, 0.0D, 0.0D, 16.0D, 32.0D, 16.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BONSAI_3 = BLOCKS.register("bonsai_3",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/monstera_planter",
                                        0.0D, 0.0D, 0.0D, 16.0D, 32.0D, 16.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BONSAI_4 = BLOCKS.register("bonsai_4",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/snake_plant_planter",
                                        0.0D, 0.0D, 0.0D, 16.0D, 32.0D, 16.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BONSAI_5_WALL = BLOCKS.register("bonsai_5_wall",
                        () -> new com.stardew.craft.block.decor.DualMountHangingPlantBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BONSAI_BUSH = BLOCKS.register("bonsai_bush",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/canna_planter",
                                        0.0D, 0.0D, 0.0D, 16.0D, 32.0D, 16.0D));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SEBASTIAN_COMPUTER = BLOCKS.register("sebastian_computer",
                        () -> new com.stardew.craft.block.decor.SebastianComputerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion().strength(0.8F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> COMPUTER = BLOCKS.register("computer",
                        () -> new com.stardew.craft.block.decor.DesktopComputerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(0.8F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SAILBOAT = BLOCKS.register("sailboat",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/common/sailboat_2"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DRESSER_1 = BLOCKS.register("dresser_1",
                        () -> new com.stardew.craft.block.utility.FurnitureStorageBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), 1, 3));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DRESSER_2 = BLOCKS.register("dresser_2",
                        () -> new com.stardew.craft.block.utility.WoodDresserBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DRESSER_3 = BLOCKS.register("dresser_3",
                        () -> new com.stardew.craft.block.utility.WardrobeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> REDWOOD_WARDROBE = BLOCKS.register("redwood_wardrobe",
                        () -> new com.stardew.craft.block.utility.WardrobeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALNUT_WARDROBE = BLOCKS.register("walnut_wardrobe",
                        () -> new com.stardew.craft.block.utility.WardrobeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OAK_WARDROBE = BLOCKS.register("oak_wardrobe",
                        () -> new com.stardew.craft.block.utility.WardrobeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OAK_BEDSIDE_CABINET = BLOCKS.register("oak_bedside_cabinet",
                        () -> new com.stardew.craft.block.utility.FurnitureStorageBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), 1, 3));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> OAK_DRESSER = BLOCKS.register("oak_dresser",
                        () -> new com.stardew.craft.block.utility.WoodDresserBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> REDWOOD_BEDSIDE_CABINET = BLOCKS.register("redwood_bedside_cabinet",
                        () -> new com.stardew.craft.block.utility.FurnitureStorageBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), 1, 3));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> REDWOOD_DRESSER = BLOCKS.register("redwood_dresser",
                        () -> new com.stardew.craft.block.utility.WoodDresserBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALNUT_BEDSIDE_CABINET = BLOCKS.register("walnut_bedside_cabinet",
                        () -> new com.stardew.craft.block.utility.FurnitureStorageBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), 1, 3));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALNUT_DRESSER = BLOCKS.register("walnut_dresser",
                        () -> new com.stardew.craft.block.utility.WoodDresserBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WOOD_BUNDLE = BLOCKS.register("wood_bundle",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/common/wood_bundle_4"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BARREL = BLOCKS.register("barrel",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.6F), "stardewcraft:decor/common/barrel_5", true));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POTTED_PLANT_1 = BLOCKS.register("potted_plant_1",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/succulent_pot",
                                        4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POTTED_PLANT_2 = BLOCKS.register("potted_plant_2",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/shrub_pot",
                                        4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POTTED_PLANT_3 = BLOCKS.register("potted_plant_3",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/mini_cattail_pot",
                                        4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POTTED_PLANT_4 = BLOCKS.register("potted_plant_4",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/clover_pot",
                                        4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POTTED_PLANT_5 = BLOCKS.register("potted_plant_5",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/cactus_pot",
                                        4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POTTED_PLANT_6 = BLOCKS.register("potted_plant_6",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:decor/plants/sunflower_pot",
                                        4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> WIZARD_BASEMENT_BARREL =
                        BLOCKS.register("wizard_basement_barrel", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noLootTable()
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/wizard_tower/sealed_barrel", 0.5, 0, 0.5, 15.5, 25, 15.5));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> WIZARD_BASEMENT_BOARDS =
                        BLOCKS.register("wizard_basement_boards", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noLootTable()
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/wizard_tower/loose_boards", 1, 0, 0.5, 31, 6, 15.5));
        public static final DeferredBlock<com.stardew.craft.block.decor.IllusionShrineBlock> WIZARD_ILLUSION_SHRINE =
                        BLOCKS.register("wizard_illusion_shrine", () -> new com.stardew.craft.block.decor.IllusionShrineBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.METAL).noLootTable()
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> WIZARD_SHRINE_ORBS =
                        BLOCKS.register("wizard_shrine_orbs", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.AMETHYST).noLootTable()
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/wizard_tower/shrine_orbs", 0.5, 0, 0.5, 14.5, 5, 14.5));
        public static final DeferredBlock<com.stardew.craft.block.decor.MapDecorStaticBlock> WIZARD_FOREST_PYLON =
                        BLOCKS.register("wizard_forest_pylon", () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noLootTable()
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/wizard_tower/forest_pylon", 0, 0, 2, 31, 21, 15));
        public static final DeferredBlock<Block> WITCH_POTION_STOOL = BLOCKS.register("witch_potion_stool",
                        () -> new com.stardew.craft.block.utility.ChairBlock(Block.Properties.of()
                                .strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noLootTable().noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/witch_hut/potion_table/stool", 9.0 / 16.0));
        public static final DeferredBlock<com.stardew.craft.block.decor.WitchPotionTableBlock> WITCH_POTION_TABLE =
                        BLOCKS.register("witch_potion_table", () -> new com.stardew.craft.block.decor.WitchPotionTableBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.WOOD)
                                        .noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<com.stardew.craft.block.decor.WitchSpellbookBlock> WITCH_SPELLBOOK =
                        BLOCKS.register("witch_spellbook", () -> new com.stardew.craft.block.decor.WitchSpellbookBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.CHISELED_BOOKSHELF)
                                        .noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<com.stardew.craft.block.decor.WitchWallBroomBlock> WITCH_WALL_BROOM =
                        BLOCKS.register("witch_wall_broom", () -> new com.stardew.craft.block.decor.WitchWallBroomBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.WOOD)
                                        .noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> WITCH_INKWELL = BLOCKS.register("witch_inkwell",
                        () -> new com.stardew.craft.block.decor.WitchInkwellBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noLootTable().noCollission()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<com.stardew.craft.block.decor.WitchCauldronBlock> WITCH_CAULDRON =
                        BLOCKS.register("witch_cauldron", () -> new com.stardew.craft.block.decor.WitchCauldronBlock(
                                Block.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.METAL)
                                        .noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> WITCH_HANGING_HERBS = BLOCKS.register("witch_hanging_herbs",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.GRASS).noOcclusion()
                                        .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> WIZARD_TWIN_SCONCE = BLOCKS.register("wizard_twin_sconce",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.LANTERN).noOcclusion()
                                        .noLootTable().lightLevel(state -> 14)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> WITCH_GREEN_SCONCE = BLOCKS.register("witch_green_sconce",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.LANTERN).noOcclusion()
                                        .noLootTable().lightLevel(state -> 14)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> WITCH_MEMORY_SHRINE = BLOCKS.register("witch_memory_shrine",
                        () -> new WitchShrineBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), WitchShrineBlock.Shrine.MEMORY));
        public static final DeferredBlock<Block> WITCH_SELFISHNESS_SHRINE = BLOCKS.register("witch_selfishness_shrine",
                        () -> new WitchShrineBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), WitchShrineBlock.Shrine.SELFISHNESS));
        public static final DeferredBlock<Block> WITCH_NIGHT_TERRORS_SHRINE = BLOCKS.register("witch_night_terrors_shrine",
                        () -> new WitchShrineBlock(Block.Properties.of()
                                        .strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), WitchShrineBlock.Shrine.NIGHT_TERRORS));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHRINE = BLOCKS.register("shrine",
                        () -> new com.stardew.craft.block.decor.ShrineDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(1.5F, 6.0F), "stardewcraft:block/decor/grandpa_shrine/spring/grandpa_shrine"));

        // ── 稻草人系列（0=基础 9 格半径，1-8=Rarecrow 9 格半径） ──
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_0 = BLOCKS.register("scarecrow_0",
                        () -> new com.stardew.craft.block.decor.ScarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:block/scarecrow/0", 0, 9));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_1 = BLOCKS.register("scarecrow_1",
                        () -> new com.stardew.craft.block.decor.ScarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:block/scarecrow/1", 1, 9));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_2 = BLOCKS.register("scarecrow_2",
                        () -> new com.stardew.craft.block.decor.ScarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:block/scarecrow/2", 2, 9));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_3 = BLOCKS.register("scarecrow_3",
                        () -> new com.stardew.craft.block.decor.ScarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:block/scarecrow/3", 3, 9));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_4 = BLOCKS.register("scarecrow_4",
                        () -> new com.stardew.craft.block.decor.ScarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:block/scarecrow/4", 4, 9));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_5 = BLOCKS.register("scarecrow_5",
                        () -> new com.stardew.craft.block.decor.PaintedRarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), 5));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_6 = BLOCKS.register("scarecrow_6",
                        () -> new com.stardew.craft.block.decor.PaintedRarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), 6));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_7 = BLOCKS.register("scarecrow_7",
                        () -> new com.stardew.craft.block.decor.ScarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), "stardewcraft:block/scarecrow/7", 7, 9));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_8 = BLOCKS.register("scarecrow_8",
                        () -> new com.stardew.craft.block.decor.PaintedRarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), 8));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCARECROW_9 = BLOCKS.register("scarecrow_9",
                        () -> new com.stardew.craft.block.decor.PaintedRarecrowBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F), 9, 17));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JUNIMO_HUT_DECOR = BLOCKS.register("junimo_hut_decor",
                        () -> new com.stardew.craft.block.decor.JunimoHutDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 6.0F), "stardewcraft:geo/block/utility/junimo_hut.geo.json"));

        // ── Wizard buildings: footprint and collision are derived from each GeckoLib model. ──
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JUNIMO_HUT = BLOCKS.register("junimo_hut",
                        () -> new com.stardew.craft.block.utility.WizardBuildingBlock(Block.Properties.of()
                                        .mapColor(MapColor.PLANT).sound(SoundType.WOOD).noOcclusion()
                                        .strength(2.0F, 6.0F),
                                        com.stardew.craft.block.utility.WizardBuildingKind.JUNIMO_HUT));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> EARTH_OBELISK = BLOCKS.register("earth_obelisk",
                        () -> wizardObelisk(com.stardew.craft.block.utility.WizardBuildingKind.EARTH_OBELISK));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WATER_OBELISK = BLOCKS.register("water_obelisk",
                        () -> wizardObelisk(com.stardew.craft.block.utility.WizardBuildingKind.WATER_OBELISK));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DESERT_OBELISK = BLOCKS.register("desert_obelisk",
                        () -> wizardObelisk(com.stardew.craft.block.utility.WizardBuildingKind.DESERT_OBELISK));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ISLAND_OBELISK = BLOCKS.register("island_obelisk",
                        () -> new com.stardew.craft.block.utility.IslandObeliskBlock(Block.Properties.of()
                                .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.STONE).noOcclusion().strength(6.0F, 12.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GOLD_CLOCK = BLOCKS.register("gold_clock",
                        () -> new com.stardew.craft.block.utility.WizardBuildingBlock(Block.Properties.of()
                                        .mapColor(MapColor.GOLD).sound(SoundType.METAL).noOcclusion()
                                        .strength(6.0F, 12.0F),
                                        com.stardew.craft.block.utility.WizardBuildingKind.GOLD_CLOCK,
                                        -12.0D, 0.0D, -12.0D, 28.0D, 48.0D, 12.0D));

        private static Block wizardObelisk(com.stardew.craft.block.utility.WizardBuildingKind kind) {
                return new com.stardew.craft.block.utility.WizardBuildingBlock(Block.Properties.of()
                                .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.STONE).noOcclusion()
                                .strength(6.0F, 12.0F), kind);
        }

        // ── Giant Crops (3×3×2 static model cells, spawned via GiantCropSpawner only) ──
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GIANT_CAULIFLOWER = BLOCKS.register("giant_cauliflower",
                        () -> new com.stardew.craft.block.crop.giant.GiantCauliflowerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F)
                                        .noLootTable()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GIANT_MELON = BLOCKS.register("giant_melon",
                        () -> new com.stardew.craft.block.crop.giant.GiantMelonBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F)
                                        .noLootTable()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GIANT_PUMPKIN = BLOCKS.register("giant_pumpkin",
                        () -> new com.stardew.craft.block.crop.giant.GiantPumpkinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F)
                                        .noLootTable()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GIANT_POWDERMELON = BLOCKS.register("giant_powdermelon",
                        () -> new com.stardew.craft.block.crop.giant.GiantPowdermelonBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F)
                                        .noLootTable()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GIANT_QI_FRUIT = BLOCKS.register("giant_qi_fruit",
                        () -> new com.stardew.craft.block.crop.giant.GiantQiFruitBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.0F, 3.0F)
                                        .noLootTable()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> INDUSTRIAL_PIPE = BLOCKS.register("industrial_pipe",
                        () -> new com.stardew.craft.block.decor.IndustrialPipeBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 6.0F)));
        public static final DeferredBlock<Block> OBSIDIAN_VASE = BLOCKS.register("obsidian_vase",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                                .sound(SoundType.STONE).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 6.0F),
                                "museum/obsidian_vase/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(6, 0, 6, 10, 1, 10), Block.box(5, 1, 5, 11, 6, 11),
                                        Block.box(4, 6, 4, 12, 16, 12), Block.box(5, 16, 5, 11, 18, 11),
                                        Block.box(4, 18, 4, 12, 20, 12), Block.box(3, 20, 3, 13, 22, 13),
                                        Block.box(0.125, 12, 7, 2, 15, 9), Block.box(1, 15, 7, 4, 16, 9),
                                        Block.box(1, 10, 7, 3, 12, 9), Block.box(2, 9, 7, 4, 11, 9),
                                        Block.box(14, 12, 7, 15.875, 15, 9), Block.box(12, 15, 7, 15, 16, 9),
                                        Block.box(13, 10, 7, 15, 12, 9), Block.box(12, 9, 7, 14, 11, 9))));
        public static final DeferredBlock<Block> SINGING_STONE = BLOCKS.register("singing_stone",
                        () -> new com.stardew.craft.block.decor.SingingStoneBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.EMERALD)
                                .sound(SoundType.AMETHYST).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 6.0F)));
        public static final DeferredBlock<Block> SLOTH_SKELETON_LEFT = BLOCKS.register("sloth_skeleton_left",
                        () -> new com.stardew.craft.block.decor.SlothSkeletonBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 3.0F),
                                com.stardew.craft.block.decor.SlothSkeletonBlock.Section.LEFT));
        public static final DeferredBlock<Block> SLOTH_SKELETON_MIDDLE = BLOCKS.register("sloth_skeleton_middle",
                        () -> new com.stardew.craft.block.decor.SlothSkeletonBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 3.0F),
                                com.stardew.craft.block.decor.SlothSkeletonBlock.Section.MIDDLE));
        public static final DeferredBlock<Block> SLOTH_SKELETON_RIGHT = BLOCKS.register("sloth_skeleton_right",
                        () -> new com.stardew.craft.block.decor.SlothSkeletonBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 3.0F),
                                com.stardew.craft.block.decor.SlothSkeletonBlock.Section.RIGHT));
        public static final DeferredBlock<Block> SKELETON_DISPLAY = BLOCKS.register("skeleton_display",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 3.0F),
                                "museum/skeleton_display/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(.5, 0, 4.5, 15.5, 3, 11.5), Block.box(3.5, 0, 1.5, 12.5, 3, 14.5),
                                        Block.box(4.5, 3, 5.5, 7.5, 12, 9.5), Block.box(8.5, 3, 5.5, 11.5, 12, 9.5),
                                        Block.box(4.5, 12, 5.5, 11.5, 20, 9.5),
                                        Block.box(1.5, 11, 5.5, 3.5, 18, 8.5), Block.box(12.5, 11, 5.5, 14.5, 18, 8.5),
                                        Block.box(1.5, 18, 6.5, 14.5, 21, 9.5),
                                        Block.box(4.5, 21, 4.5, 11.5, 24, 9.5), Block.box(3.5, 24, 4.5, 12.5, 31, 11.5))));
        public static final DeferredBlock<Block> JOJA_CRATE = BLOCKS.register("joja_crate",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.8F),
                                "stardewcraft:block/joja_crates/joja_crate/original_0_0", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(.5, 0, .5, 15.5, 10, 15.5),
                                        Block.box(0, 10, 0, 16, 12, 16)), true));
        public static final DeferredBlock<Block> STACKED_JOJA_CRATES = BLOCKS.register("stacked_joja_crates",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.8F),
                                "joja_crates/stacked_joja_crates/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(.5, 0, .5, 15.5, 8, 15.5),
                                        Block.box(0, 8, 0, 16, 10, 16),
                                        Block.box(.5, 10, .5, 15.5, 18, 15.5),
                                        Block.box(0, 18, 0, 16, 20, 16))));
        public static final DeferredBlock<Block> LARGE_JOJA_CRATE = BLOCKS.register("large_joja_crate",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.8F),
                                "joja_crates/large_joja_crate/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, .5, 31, 9, 15.5),
                                        Block.box(0, 9, 0, 32, 11, 16))));
        public static final DeferredBlock<Block> JOJA_VAULT = BLOCKS.register("joja_vault",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.FourCells(Block.Properties.of()
                                .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(2.5F, 6.0F),
                                "joja_vault/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(4, 0, 3, 28, 16, 16), Block.box(4, 16, 2, 28, 18, 16),
                                        Block.box(6, 18, 3, 26, 19, 15), Block.box(6, 2, 2, 26, 15, 3),
                                        Block.box(8, 5, 0, 14, 11, 2))));
        public static final DeferredBlock<Block> JOJA_COLA_TEA_TABLE = BLOCKS.register("joja_cola_tea_table",
                        () -> new com.stardew.craft.block.decor.CatalogueTeaTableBlock(Block.Properties.of()
                                .mapColor(MapColor.COLOR_BLUE).sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.2F, 2.0F),
                                "joja_cola_tea_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 3, 1, 31, 5, 31),
                                        Block.box(3, 0, 3, 6, 3, 6), Block.box(26, 0, 3, 29, 3, 6),
                                        Block.box(3, 0, 26, 6, 3, 29), Block.box(26, 0, 26, 29, 3, 29),
                                        Block.box(22, 5, 21, 28, 15, 27), Block.box(22, 5, 4, 28, 15, 10),
                                        Block.box(3, 5, 6, 9, 15, 12), Block.box(11, 5, 12, 20, 10, 22),
                                        Block.box(9, 10, 11, 22, 15, 23))));
        public static final DeferredBlock<Block> JOJA_SHOPPING_CART = BLOCKS.register("joja_shopping_cart",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F),
                                "joja_shopping_cart/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 5, 1, 29, 13, 15),
                                        Block.box(29, 11, 1, 31, 13, 15),
                                        Block.box(3, 4, 1, 28, 5, 3),
                                        Block.box(3, 4, 13, 28, 5, 15),
                                        Block.box(4, 0, 2, 7, 4, 4),
                                        Block.box(4, 0, 13, 7, 4, 15),
                                        Block.box(24, 0, 2, 27, 4, 4),
                                        Block.box(24, 0, 13, 27, 4, 15))));
        public static final DeferredBlock<Block> JOJA_COLA_CANS = BLOCKS.register("joja_cola_cans",
                        () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.4F),
                                "stardewcraft:block/joja_cola_cans/original_0_0", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(11.5, 0, 0.5, 14.5, 5, 3.5),
                                        Block.box(8.0, 0, 0.5, 11.0, 5, 3.5),
                                        Block.box(4.5, 0, 0.5, 7.5, 5, 3.5),
                                        Block.box(11.5, 0, 4.0, 14.5, 5, 7.0),
                                        Block.box(8.0, 0, 4.0, 11.0, 5, 7.0),
                                        Block.box(4.5, 0, 4.0, 7.5, 5, 7.0),
                                        Block.box(0.5, 0, 8.5, 3.5, 5, 11.5),
                                        Block.box(0.5, 0, 12.5, 3.5, 5, 15.5),
                                        Block.box(4.0, 0, 12.5, 7.0, 5, 15.5))));
        public static final DeferredBlock<Block> JOJA_COLA_FRIDGE = BLOCKS.register("joja_cola_fridge",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.FourCells(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F),
                                "joja_cola_fridge/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(5, 0, 2, 27, 31, 16),
                                        Block.box(8, 10, 0, 10, 17, 2),
                                        Block.box(6, 16, 1, 8, 17, 2),
                                        Block.box(6, 10, 1, 8, 11, 2),
                                        Block.box(25, 4, 1, 26, 7, 2),
                                        Block.box(25, 16, 1, 26, 19, 2))));
        public static final DeferredBlock<Block> CASH_REGISTER = BLOCKS.register("cash_register",
                        () -> new com.stardew.craft.block.decor.CashRegisterBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F)));
        public static final DeferredBlock<Block> CATALOGUE_CAULDRON = BLOCKS.register("catalogue_cauldron",
                        () -> new com.stardew.craft.block.decor.CatalogueCauldronBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 2.0F)));
        public static final DeferredBlock<Block> SMALL_BOOK_STACK = BLOCKS.register("small_book_stack",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/small_book_stack/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 0, 4, 12, 3, 14),
                                        Block.box(4, 3, 2, 14, 7, 12))));
        public static final DeferredBlock<Block> BOOK_STACK = BLOCKS.register("book_stack",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/book_stack/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 0, 3, 12, 3, 13),
                                        Block.box(4, 3, 4, 14, 6, 14),
                                        Block.box(2, 6, 2, 12, 10, 12))));
        public static final DeferredBlock<Block> LARGE_BOOK_STACK = BLOCKS.register("large_book_stack",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/large_book_stack/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(4, 0, 3, 14, 3, 13),
                                        Block.box(3, 3, 4, 13, 6, 14),
                                        Block.box(4, 6, 2, 14, 9, 12),
                                        Block.box(2, 9, 3, 12, 13, 13),
                                        Block.box(1, 13, 3, 13, 16, 13))));
        public static final DeferredBlock<Block> SMALL_BOOK_PILE = BLOCKS.register("small_book_pile",
                () -> new com.stardew.craft.block.decor.BookPileBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "small_book_pile/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(17, 0, 4, 27, 4, 14),
                                        Block.box(5, 0, 2, 15, 4, 12),
                                        Block.box(11, 4, 5, 21, 7, 15))));
        public static final DeferredBlock<Block> BOOK_PILE = BLOCKS.register("book_pile",
                () -> new com.stardew.craft.block.decor.BookPileBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "book_pile/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(22, 0, 2, 32, 3, 12),
                                        Block.box(11, 0, 4, 21, 3, 14),
                                        Block.box(0, 0, 1, 10, 3, 11),
                                        Block.box(15, 3, 3, 18, 6, 13),
                                        Block.box(18, 5, 3, 20, 8, 13),
                                        Block.box(20, 7, 3, 23, 10.78, 13),
                                        Block.box(23, 5, 3, 25, 8, 13),
                                        Block.box(25, 3, 3, 28, 6, 13))));
        public static final DeferredBlock<Block> LARGE_BOOK_PILE = BLOCKS.register("large_book_pile",
                () -> new com.stardew.craft.block.decor.BookPileBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "large_book_pile/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(22, 0, 3, 32, 4, 13),
                                        Block.box(11, 0, 2, 21, 4, 12),
                                        Block.box(0, 0, 3, 10, 4, 13),
                                        Block.box(16, 4, 5, 26, 7, 15),
                                        Block.box(5, 4, 3, 15, 7, 13))));
        public static final DeferredBlock<Block> COUPLE_ELIXIRS = BLOCKS.register("couple_elixirs",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE).sound(SoundType.GLASS)
                        .noOcclusion().strength(.3F, .3F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/couple_elixirs/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(10, 0, 8, 14, 1, 11),
                                        Block.box(9, 1, 7, 15, 5, 12),
                                        Block.box(10, 5, 8, 14, 6, 11),
                                        Block.box(11.0, 6, 8.5, 13.0, 7, 10.5),
                                        Block.box(10.5, 7, 8.0, 13.5, 8, 11.0),
                                        Block.box(11.0, 8, 8.5, 13.0, 9, 10.5),
                                        Block.box(2, 0, 5, 7, 1, 8),
                                        Block.box(1, 1, 4, 8, 6, 9),
                                        Block.box(2, 6, 5, 7, 7, 8),
                                        Block.box(3.5, 7, 5.5, 5.5, 8, 7.5),
                                        Block.box(3.0, 8, 5.0, 6.0, 9, 8.0),
                                        Block.box(3.5, 9, 5.5, 5.5, 10, 7.5))));
        public static final DeferredBlock<Block> ELIXIR_BUNDLE = BLOCKS.register("elixir_bundle",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE).sound(SoundType.GLASS)
                        .noOcclusion().strength(.3F, .3F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/elixir_bundle/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(6, 0, 10.5, 9, 1, 14.5),
                                        Block.box(5, 1, 10.5, 10, 6, 14.5),
                                        Block.box(6, 6, 11.5, 9, 7, 13.5),
                                        Block.box(6.5, 7, 11.5, 8.5, 8, 13.5),
                                        Block.box(6.0, 8, 11.0, 9.0, 9, 14.0),
                                        Block.box(6.5, 9, 11.5, 8.5, 10, 13.5),
                                        Block.box(2, 0, 5.5, 5, 1, 9.5),
                                        Block.box(1, 1, 5.5, 6, 4, 9.5),
                                        Block.box(2, 4, 6.5, 5, 5, 8.5),
                                        Block.box(2.5, 5, 6.5, 4.5, 6, 8.5),
                                        Block.box(2.0, 6, 6.0, 5.0, 7, 9.0),
                                        Block.box(2.5, 7, 6.5, 4.5, 8, 8.5),
                                        Block.box(7, 0, 1, 10, 1, 5),
                                        Block.box(6, 1, 1, 11, 3, 5),
                                        Block.box(7, 3, 2, 10, 4, 4),
                                        Block.box(7.5, 4, 2.0, 9.5, 5, 4.0),
                                        Block.box(7.0, 5, 1.5, 10.0, 6, 4.5),
                                        Block.box(7.5, 6, 2.0, 9.5, 7, 4.0),
                                        Block.box(10, 0, 6.25, 14, 1, 9.25),
                                        Block.box(9, 1, 5.25, 15, 4, 10.25),
                                        Block.box(10, 4, 6.25, 14, 5, 9.25),
                                        Block.box(11.0, 5, 6.75, 13.0, 6, 8.75),
                                        Block.box(10.5, 6, 6.25, 13.5, 7, 9.25),
                                        Block.box(11.0, 7, 6.75, 13.0, 8, 8.75))));
        public static final DeferredBlock<Block> ELIXIR_TABLE = BLOCKS.register("elixir_table",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.6F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "elixir_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 0, 2, 6, 4, 6),
                                        Block.box(26, 0, 2, 30, 4, 6),
                                        Block.box(26, 0, 10, 30, 4, 14),
                                        Block.box(2, 0, 10, 6, 4, 14),
                                        Block.box(26, 8, 10, 29, 11, 13),
                                        Block.box(26.5, 11, 10.5, 28.5, 14, 12.5),
                                        Block.box(27, 8, 3, 30, 11, 6),
                                        Block.box(27.5, 11, 3.5, 29.5, 14, 5.5),
                                        Block.box(19, 8, 2, 25, 13, 7),
                                        Block.box(20.5, 13, 3.0, 23.5, 16, 6.0),
                                        Block.box(13, 8, 6, 18, 12, 11),
                                        Block.box(14.0, 12, 7.0, 17.0, 15, 10.0),
                                        Block.box(8, 8, 10, 13, 13, 14),
                                        Block.box(9.0, 13, 10.5, 12.0, 16, 13.5),
                                        Block.box(7, 8, 3, 12, 12, 7),
                                        Block.box(8.0, 12, 3.5, 11.0, 15, 6.5),
                                        Block.box(2, 8, 8, 7, 13, 12),
                                        Block.box(3.0, 13, 8.5, 6.0, 16, 11.5),
                                        Block.box(1, 4, 1, 31, 8, 15))));
        public static final DeferredBlock<Block> LONG_ELIXIR_TABLE = BLOCKS.register("long_elixir_table",
                () -> new com.stardew.craft.block.decor.CatalogueTeaTableBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.6F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "long_elixir_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 0, 2, 6, 4, 6),
                                        Block.box(26, 0, 2, 30, 4, 6),
                                        Block.box(26, 0, 26, 30, 4, 30),
                                        Block.box(2, 0, 26, 6, 4, 30),
                                        Block.box(19, 8, 20, 25, 13, 25),
                                        Block.box(20.5, 13, 21.0, 23.5, 16, 24.0),
                                        Block.box(8, 8, 24, 13, 13, 28),
                                        Block.box(9.0, 13, 24.5, 12.0, 16, 27.5),
                                        Block.box(23, 8, 12, 29, 13, 17),
                                        Block.box(24.5, 13, 13.0, 27.5, 16, 16.0),
                                        Block.box(12, 8, 14, 17, 12, 18),
                                        Block.box(13.0, 12, 14.5, 16.0, 15, 17.5),
                                        Block.box(4, 8, 12, 9, 12, 17),
                                        Block.box(5.0, 12, 13.0, 8.0, 15, 16.0),
                                        Block.box(18, 8, 6, 22, 13, 10),
                                        Block.box(18.5, 13, 6.5, 21.5, 16, 9.5),
                                        Block.box(8, 8, 4, 13, 13, 8),
                                        Block.box(9.0, 13, 4.5, 12.0, 16, 7.5),
                                        Block.box(1, 4, 1, 31, 8, 31))));
        public static final DeferredBlock<Block> CRYSTAL_BALL = BLOCKS.register("crystal_ball",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE).sound(SoundType.GLASS)
                        .noOcclusion().strength(.3F, .3F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/crystal_ball/crystalball", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 0, 4, 5, 2, 6),
                                        Block.box(2, 0, 10, 5, 2, 12),
                                        Block.box(2, 2, 4, 5, 3, 12),
                                        Block.box(11, 0, 4, 14, 2, 6),
                                        Block.box(11, 0, 10, 14, 2, 12),
                                        Block.box(11, 2, 4, 14, 3, 12),
                                        Block.box(5, 1, 6, 11, 2, 10),
                                        Block.box(4, 1, 6, 5, 2, 10),
                                        Block.box(11, 1, 6, 12, 2, 10),
                                        Block.box(6, 2, 5, 10, 3, 6),
                                        Block.box(5, 2, 6, 11, 3, 10),
                                        Block.box(6, 2, 10, 10, 3, 11),
                                        Block.box(6, 3, 3, 10, 4, 4),
                                        Block.box(4, 3, 4, 12, 4, 6),
                                        Block.box(3, 3, 6, 13, 4, 10),
                                        Block.box(4, 3, 10, 12, 4, 12),
                                        Block.box(6, 3, 12, 10, 4, 13),
                                        Block.box(5, 4, 2, 11, 6, 3),
                                        Block.box(4, 4, 3, 12, 6, 4),
                                        Block.box(3, 4, 4, 13, 6, 5),
                                        Block.box(2, 4, 5, 14, 6, 11),
                                        Block.box(3, 4, 11, 13, 6, 12),
                                        Block.box(4, 4, 12, 12, 6, 13),
                                        Block.box(5, 4, 13, 11, 6, 14),
                                        Block.box(5, 6, 1, 11, 12, 2),
                                        Block.box(3, 6, 2, 13, 12, 3),
                                        Block.box(2, 6, 3, 14, 12, 5),
                                        Block.box(1, 6, 5, 15, 12, 11),
                                        Block.box(2, 6, 11, 14, 12, 13),
                                        Block.box(3, 6, 13, 13, 12, 14),
                                        Block.box(5, 6, 14, 11, 12, 15),
                                        Block.box(5, 12, 2, 11, 14, 3),
                                        Block.box(4, 12, 3, 12, 14, 4),
                                        Block.box(3, 12, 4, 13, 14, 5),
                                        Block.box(2, 12, 5, 14, 14, 11),
                                        Block.box(3, 12, 11, 13, 14, 12),
                                        Block.box(4, 12, 12, 12, 14, 13),
                                        Block.box(5, 12, 13, 11, 14, 14),
                                        Block.box(6, 14, 3, 10, 15, 4),
                                        Block.box(4, 14, 4, 12, 15, 6),
                                        Block.box(3, 14, 6, 13, 15, 10),
                                        Block.box(4, 14, 10, 12, 15, 12),
                                        Block.box(6, 14, 12, 10, 15, 13),
                                        Block.box(6, 15, 5, 10, 16, 6),
                                        Block.box(5, 15, 6, 11, 16, 10),
                                        Block.box(6, 15, 10, 10, 16, 11))));
        public static final DeferredBlock<Block> WIZARD_BOOK = BLOCKS.register("wizard_book",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/wizard_book/0", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(3, 0, 3, 13, 1, 13),
                                        Block.box(3, 3, 3, 13, 4, 13),
                                        Block.box(12, 1, 3, 13, 3, 13),
                                        Block.box(4, 1, 4, 12, 3, 12))));
        public static final DeferredBlock<Block> FALLEN_WIZARD_BOOK = BLOCKS.register("fallen_wizard_book",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/fallen_wizard_book/0", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1.5, 0, 3, 3.5, 3, 13),
                                        Block.box(3.5, 1.5, 3, 5.5, 5, 13),
                                        Block.box(5.5, 3.5, 3, 7, 7, 13),
                                        Block.box(12.5, 0, 3, 14.5, 3, 13),
                                        Block.box(10.5, 1.5, 3, 12.5, 5, 13),
                                        Block.box(9, 3.5, 3, 10.5, 7, 13),
                                        Block.box(7, 5, 3, 9, 7.8, 13))));
        public static final DeferredBlock<Block> SLEEPING_JUNIMO = BLOCKS.register("sleeping_junimo",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOL)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/sleeping_junimo/0", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(3, 1, 3, 13, 9, 13),
                                        Block.box(4, 0, 4, 12, 1, 12),
                                        Block.box(4, 9, 4, 12, 10, 12),
                                        Block.box(7, 10, 7, 8, 12, 8),
                                        Block.box(6, 12, 7, 8, 13, 8),
                                        Block.box(2, 2, 4, 3, 7, 12),
                                        Block.box(13, 2, 4, 14, 7, 12))));
        public static final DeferredBlock<Block> LARGE_JUNIMO_HUT = BLOCKS.register("large_junimo_hut",
                () -> new com.stardew.craft.block.decor.LargeJunimoHutBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT).sound(SoundType.STONE)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> SMALL_JUNIMO_HUT = BLOCKS.register("small_junimo_hut",
                () -> new com.stardew.craft.block.decor.SmallJunimoHutBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT).sound(SoundType.STONE)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> JUNIMO_POT = BLOCKS.register("junimo_pot",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN).sound(SoundType.DECORATED_POT)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/junimo_pot/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(5, 0, 4, 11, 1, 5),
                                        Block.box(5, 0, 11, 11, 1, 12),
                                        Block.box(4, 0, 5, 12, 1, 11),
                                        Block.box(4, 1, 2, 12, 3, 3),
                                        Block.box(4, 1, 13, 12, 3, 14),
                                        Block.box(3, 1, 3, 13, 3, 4),
                                        Block.box(3, 1, 12, 13, 3, 13),
                                        Block.box(2, 1, 4, 14, 3, 12),
                                        Block.box(4, 3, 1, 12, 9, 2),
                                        Block.box(4, 3, 14, 12, 9, 15),
                                        Block.box(3, 3, 2, 13, 9, 3),
                                        Block.box(3, 3, 13, 13, 9, 14),
                                        Block.box(2, 3, 3, 14, 9, 4),
                                        Block.box(2, 3, 12, 14, 9, 13),
                                        Block.box(1, 3, 4, 15, 9, 12),
                                        Block.box(4, 9, 2, 12, 10, 3),
                                        Block.box(4, 9, 13, 12, 10, 14),
                                        Block.box(3, 9, 3, 13, 10, 4),
                                        Block.box(3, 9, 12, 13, 10, 13),
                                        Block.box(2, 9, 4, 14, 10, 5),
                                        Block.box(2, 9, 11, 14, 10, 12),
                                        Block.box(2, 9, 5, 5, 10, 11),
                                        Block.box(11, 9, 5, 14, 10, 11),
                                        Block.box(5, 10, 4, 11, 12, 5),
                                        Block.box(5, 10, 11, 11, 12, 12),
                                        Block.box(4, 10, 5, 5, 12, 11),
                                        Block.box(11, 10, 5, 12, 12, 11),
                                        Block.box(5, 12, 3, 11, 14, 4),
                                        Block.box(5, 12, 12, 11, 14, 13),
                                        Block.box(4, 12, 4, 12, 14, 5),
                                        Block.box(4, 12, 11, 12, 14, 12),
                                        Block.box(3, 12, 5, 5, 14, 11),
                                        Block.box(11, 12, 5, 13, 14, 11))));
        public static final DeferredBlock<Block> SMALL_JUNIMO_POT = BLOCKS.register("small_junimo_pot",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN).sound(SoundType.DECORATED_POT)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/small_junimo_pot/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(6, 0, 5, 10, 1, 6),
                                        Block.box(6, 0, 10, 10, 1, 11),
                                        Block.box(5, 0, 6, 11, 1, 10),
                                        Block.box(5, 1, 3, 11, 2, 4),
                                        Block.box(5, 1, 12, 11, 2, 13),
                                        Block.box(4, 1, 4, 12, 2, 5),
                                        Block.box(4, 1, 11, 12, 2, 12),
                                        Block.box(3, 1, 5, 13, 2, 11),
                                        Block.box(5, 2, 2, 11, 7, 3),
                                        Block.box(5, 2, 13, 11, 7, 14),
                                        Block.box(4, 2, 3, 12, 7, 4),
                                        Block.box(4, 2, 12, 12, 7, 13),
                                        Block.box(3, 2, 4, 13, 7, 5),
                                        Block.box(3, 2, 11, 13, 7, 12),
                                        Block.box(2, 2, 5, 14, 7, 11),
                                        Block.box(5, 7, 3, 11, 8, 4),
                                        Block.box(5, 7, 12, 11, 8, 13),
                                        Block.box(4, 7, 4, 12, 8, 5),
                                        Block.box(4, 7, 11, 12, 8, 12),
                                        Block.box(3, 7, 5, 13, 8, 6),
                                        Block.box(3, 7, 10, 13, 8, 11),
                                        Block.box(3, 7, 6, 6, 8, 10),
                                        Block.box(10, 7, 6, 13, 8, 10),
                                        Block.box(6, 8, 5, 10, 9, 6),
                                        Block.box(6, 8, 10, 10, 9, 11),
                                        Block.box(5, 8, 6, 6, 9, 10),
                                        Block.box(10, 8, 6, 11, 9, 10),
                                        Block.box(6, 9, 4, 10, 11, 5),
                                        Block.box(6, 9, 11, 10, 11, 12),
                                        Block.box(5, 9, 5, 11, 11, 6),
                                        Block.box(5, 9, 10, 11, 11, 11),
                                        Block.box(4, 9, 6, 6, 11, 10),
                                        Block.box(10, 9, 6, 12, 11, 10))));
        public static final DeferredBlock<Block> JUNIMO_BAG = BLOCKS.register("junimo_bag",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN).sound(SoundType.WOOL)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/junimo_bag/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(4, 0, 5, 12, 1, 11),
                                        Block.box(4, 1, 4, 12, 8, 12),
                                        Block.box(5, 8, 5, 11, 9, 11),
                                        Block.box(5, 9, 5, 11, 10, 11),
                                        Block.box(9, 8, 3, 11, 10, 5),
                                        Block.box(5, 10, 6, 11, 12, 7),
                                        Block.box(5, 10, 9, 11, 12, 10),
                                        Block.box(9, 10, 7, 11, 12, 9),
                                        Block.box(5, 10, 7, 6, 12, 9),
                                        Block.box(2, 1, 5, 14, 4, 11),
                                        Block.box(3, 4, 5, 13, 7, 11),
                                        Block.box(8, 3, 3, 10, 8, 4),
                                        Block.box(11, 5, 3, 14, 8, 5))));
        public static final DeferredBlock<Block> JUNIMO_BUNDLE_DECOR = BLOCKS.register("junimo_bundle_decor",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN).sound(SoundType.WOOL)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/junimo_bundle_decor/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(5, 0, 3, 11, 1, 11),
                                        Block.box(4, 1, 2, 12, 8, 7),
                                        Block.box(4, 1, 7, 12, 8, 13),
                                        Block.box(5, 8, 3, 11, 9, 7),
                                        Block.box(5, 8, 7, 11, 9, 12),
                                        Block.box(6, 11, 6, 10, 12, 10),
                                        Block.box(1, 2, 4, 15, 6, 12),
                                        Block.box(2, 6, 4, 14, 8, 12),
                                        Block.box(3, 8, 4, 13, 9, 12),
                                        Block.box(5, 9, 6, 7, 11, 10),
                                        Block.box(9, 9, 6, 11, 11, 10))));
        public static final DeferredBlock<Block> JUNIMO_PLAQUE = BLOCKS.register("junimo_plaque",
                () -> new com.stardew.craft.block.decor.PaintedCounterPropBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE).sound(SoundType.WOOD)
                        .noOcclusion().strength(.5F, 1F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/junimo_plaque/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1.5, 0, 5.5, 14.5, 1, 10.5),
                                        Block.box(1.5, 1, 5.5, 14.5, 2, 9.5),
                                        Block.box(1.5, 2, 6.5, 14.5, 14, 8.5),
                                        Block.box(14.5, 1, 6.5, 15.5, 13, 8.5),
                                        Block.box(0.5, 1, 6.5, 1.5, 13, 8.5),
                                        Block.box(1.5, 12, 5.5, 14.5, 13, 6.5),
                                        Block.box(1.5, 2, 5.5, 14.5, 3, 6.5),
                                        Block.box(13.5, 3, 5.5, 14.5, 12, 6.5),
                                        Block.box(1.5, 3, 5.5, 2.5, 12, 6.5),
                                        Block.box(2.5, 3, 5.5, 13.5, 12, 6.5))));
        public static final DeferredBlock<Block> DECORATIVE_HATCH = BLOCKS.register("decorative_hatch",
                () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WARPED_STEM).sound(SoundType.METAL)
                        .noOcclusion().strength(.8F, 1.6F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decorative_hatch/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, 3, 15, 3, 14), Block.box(2, 3, 13, 5, 4, 14),
                                        Block.box(11, 3, 13, 14, 4, 14)), true));
        public static final DeferredBlock<Block> IRIDIUM_KROBUS = BLOCKS.register("iridium_krobus",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                .sound(SoundType.METAL).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(2.0F, 3.0F),
                                "museum/iridium_krobus/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(0, 0, 1, 16, 3, 15),
                                        Block.box(9, 3, 4, 13, 4, 9), Block.box(3, 3, 6, 7, 4, 11),
                                        Block.box(9, 4, 6, 11, 9, 9), Block.box(5, 4, 7, 7, 9, 10),
                                        Block.box(4, 9, 5, 12, 13, 11), Block.box(3, 13, 4, 13, 16, 12),
                                        Block.box(2, 16, 4, 14, 23, 12), Block.box(3, 23, 5, 13, 24, 11),
                                        Block.box(5, 24, 6, 11, 25, 10), Block.box(7, 25, 7, 8, 31, 9),
                                        Block.box(8, 30, 7, 14, 32, 9), Block.box(13, 27, 7, 14, 30, 9),
                                        Block.box(10, 26, 7, 13, 28, 9), Block.box(10, 28, 7, 11, 29, 9))));
        public static final DeferredBlock<Block> WUMBUS_STATUE = BLOCKS.register("wumbus_statue",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                .sound(SoundType.STONE).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(2.0F, 3.0F),
                                "museum/wumbus_statue/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, 0.5, 31, 3, 15.5),
                                        Block.box(9, 3, 1, 15, 17, 11),
                                        Block.box(18, 5, 5, 25, 17, 15),
                                        Block.box(9, 16, 3, 23, 29, 14),
                                        Block.box(6, 18, 1, 26, 28, 11),
                                        Block.box(12.5, 29, 3, 22.5, 39, 12))));
        public static final DeferredBlock<Block> BOBO_STATUE = BLOCKS.register("bobo_statue",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                .sound(SoundType.STONE).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(2.0F, 3.0F),
                                "museum/bobo_statue/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, 0.5, 31, 3, 15.5),
                                        Block.box(7, 3, 1, 15, 12, 11),
                                        Block.box(17, 3, 3, 25, 12, 13),
                                        Block.box(7, 11, 4, 25, 18, 13),
                                        Block.box(8, 17, 4, 24, 29, 14),
                                        Block.box(5, 19, 1, 27, 29, 13),
                                        Block.box(12, 29, 3, 20, 40, 13))));
        public static final DeferredBlock<Block> BEAR_STATUE = BLOCKS.register("bear_statue",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(2.0F, 3.0F),
                                "museum/bear_statue/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(6, 0, 1, 26, 6, 16),
                                        Block.box(26, 0, 3, 28, 6, 14),
                                        Block.box(4, 0, 3, 6, 6, 14),
                                        Block.box(18, 6, 5, 25, 17, 15),
                                        Block.box(18, 6, 2, 25, 10, 5),
                                        Block.box(7, 6, 5, 14, 17, 15),
                                        Block.box(7, 6, 2, 14, 10, 5),
                                        Block.box(7, 15, 4, 25, 22, 16),
                                        Block.box(8, 16, 2, 24, 25, 4),
                                        Block.box(9, 22, 4, 23, 32, 15),
                                        Block.box(10, 32, 6, 22, 34, 14),
                                        Block.box(9, 33, 4, 23, 43, 15),
                                        Block.box(8, 34, 4, 24, 39, 14),
                                        Block.box(12, 35, 1, 20, 40, 4),
                                        Block.box(14, 38, 0, 18, 40, 1),
                                        Block.box(20, 41, 7, 24, 46, 11),
                                        Block.box(8, 41, 7, 12, 46, 11),
                                        Block.box(20, 26, 5, 25, 32, 13),
                                        Block.box(20, 24, 2, 26, 29, 10),
                                        Block.box(20, 23, 0, 26, 28, 3),
                                        Block.box(6, 22, 5, 10, 32, 12),
                                        Block.box(5, 19, 3, 9, 25, 10))));
        public static final DeferredBlock<Block> CHICKEN_DISPLAY = BLOCKS.register("chicken_display",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_ORANGE)
                                .sound(SoundType.COPPER).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 3.0F),
                                "museum/chicken_display/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, 3, 15, 7, 13), Block.box(2, 0, 2, 14, 7, 14),
                                        Block.box(6, 7, 5, 10, 10, 11), Block.box(3, 9, 4, 13, 15, 12),
                                        Block.box(4, 11, 3, 11, 15, 13), Block.box(8, 14, 5, 14, 20, 11),
                                        Block.box(13, 15, 7, 15.5, 18, 9), Block.box(9, 19, 7, 13, 21.5, 9),
                                        Block.box(.35, 13, 6, 5, 18, 10))));
        public static final DeferredBlock<Block> SMALL_PLANT = BLOCKS.register("small_plant",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                .sound(SoundType.DECORATED_POT).noOcclusion().strength(.5F),
                                "stardewcraft:block/tabletop/small_plant/original",
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(3, 0, 3, 13, 5, 13), Block.box(1, 5, 2, 15, 14, 14)), true));
        public static final DeferredBlock<Block> DECORATIVE_BOWL = BLOCKS.register("decorative_bowl",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_WHITE)
                                .sound(SoundType.DECORATED_POT).noOcclusion().strength(.5F),
                                "stardewcraft:block/tabletop/decorative_bowl/original",
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(3.5, 0, 2, 15.5, 5, 14), Block.box(.65, 0, 1, 2.81, .72, 14)), true));
        public static final DeferredBlock<Block> AMBER_LEAF_PLANT = BLOCKS.register("amber_leaf_plant",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                .sound(SoundType.DECORATED_POT).noOcclusion().strength(.5F),
                                "house_plants/amber_leaf_plant/original",
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(1, 0, 1, 15, 9, 15), Block.box(3, 9, 4, 13, 21, 12), Block.box(2, 19, 6, 14, 26, 10), Block.box(9, 26, 7, 15, 30, 9))));
        public static final DeferredBlock<Block> ORANGE_BUD_PLANT = BLOCKS.register("orange_bud_plant",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                .sound(SoundType.DECORATED_POT).noOcclusion().strength(.5F),
                                "house_plants/orange_bud_plant/original",
                                net.minecraft.world.phys.shapes.Shapes.or(Block.box(2, 0, 2, 14, 9, 14), Block.box(5, 9, 5, 11, 14, 10), Block.box(2, 14, 4, 15, 17, 11), Block.box(3, 17, 6, 13, 20, 11), Block.box(4, 20, 8, 12, 24, 11))));
        public static final DeferredBlock<Block> WALL_CATALOGUE = BLOCKS.register("wall_catalogue",
                        () -> new com.stardew.craft.block.decor.WallCatalogueBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 3.0F)));
        public static final DeferredBlock<Block> CLOTHESLINE = BLOCKS.register("clothesline",
                        () -> new com.stardew.craft.block.decor.ClotheslineBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.8F, 1.5F)));
        public static final DeferredBlock<Block> WINE_TABLE = BLOCKS.register("wine_table",
                        () -> com.stardew.craft.block.decor.BottleDisplayTableBlock.wine(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                .strength(1.0F, 1.5F)));
        public static final DeferredBlock<Block> SPIRITS_TABLE = BLOCKS.register("spirits_table",
                        () -> com.stardew.craft.block.decor.BottleDisplayTableBlock.spirits(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                .strength(1.0F, 1.5F)));
        public static final DeferredBlock<Block> DECORATIVE_SWORD = BLOCKS.register("decorative_sword",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                .strength(1.0F, 1.5F), "decorative_sword/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(4, 0, 2, 44, 3, 14), Block.box(5, 3, 3, 43, 11, 13),
                                        Block.box(7, 4, 2, 41, 10, 3), Block.box(8, 5, 1, 40, 9, 2),
                                        Block.box(4, 11, 2, 44, 12, 14), Block.box(3, 12, 1, 45, 14, 15),
                                        Block.box(4, 14, 2, 44, 28, 14))));
        public static final DeferredBlock<Block> PLASTIC_LAWN_END_TABLE = BLOCKS.register("plastic_lawn_end_table",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_ORANGE).sound(SoundType.BAMBOO_WOOD)
                                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                .strength(0.5F, 1.0F), "plastic_lawn_end_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 9, 1, 15, 11, 15), Block.box(2, 8, 2, 14, 9, 14),
                                        Block.box(2, 0, 2, 4, 8, 4), Block.box(12, 0, 2, 14, 8, 4),
                                        Block.box(2, 0, 12, 4, 8, 14), Block.box(12, 0, 12, 14, 8, 14),
                                        Block.box(2, 0, 4, 4, 1, 12), Block.box(12, 0, 4, 14, 1, 12),
                                        Block.box(6, 11, 6, 10, 12, 10), Block.box(5, 12, 5, 11, 18, 11),
                                        Block.box(6, 18, 6, 10, 20, 10), Block.box(7, 20, 7, 9, 25, 9),
                                        Block.box(6.5, 23, 6.5, 9.5, 24, 9.5))));
        public static final DeferredBlock<Block> WALL_CACTUS = BLOCKS.register("wall_cactus",
                        () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(
                                Block.Properties.of().noOcclusion().strength(.5F).sound(SoundType.WOOD)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/wall_cactus/original_0_0", 1, 3, 0, 6, 12, 16, 40, 16));
        public static final DeferredBlock<Block> TREE_COLUMN = BLOCKS.register("tree_column",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Tall(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                .strength(1.0F, 1.5F), "tree_column/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(5, 0, 1, 12, 38, 15), Block.box(3, 0, 2, 14, 38, 14),
                                        Block.box(2, 0, 4, 15, 38, 12), Block.box(2, 0, 6, 16, 38, 10),
                                        Block.box(1, 0, 6, 2, 7, 10), Block.box(3, 38, 4, 13, 43, 12))));
        public static final DeferredBlock<Block> ELEGANT_VASE = BLOCKS.register("elegant_vase",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_ORANGE)
                                .sound(SoundType.DECORATED_POT).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.6F, 1.2F),
                                "elegant_vase/original", net.minecraft.world.phys.shapes.Shapes.join(
                                        net.minecraft.world.phys.shapes.Shapes.or(Block.box(4, 0, 4, 12, 2, 12),
                                                Block.box(3, 2, 3, 13, 4, 13), Block.box(2, 4, 4, 14, 16, 12),
                                                Block.box(3, 4, 2, 13, 16, 14), Block.box(3, 16, 3, 13, 18, 13),
                                                Block.box(4, 18, 4, 12, 21, 12), Block.box(3, 21, 3, 13, 23, 13)),
                                        Block.box(5, 18, 5, 11, 23, 11), net.minecraft.world.phys.shapes.BooleanOp.ONLY_FIRST)));
        public static final DeferredBlock<Block> COAT_STAND = BLOCKS.register("coat_stand",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Tall(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                .sound(SoundType.WOOD).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.8F, 1.5F),
                                "coat_stand/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, 7, 15, 2, 9), Block.box(7, 0, 1, 9, 2, 15),
                                        Block.box(6, 1, 6, 10, 6, 10), Block.box(7, 6, 7, 9, 37, 9),
                                        Block.box(10, 12, 6, 14, 28, 10), Block.box(9, 25, 7, 15, 29, 9),
                                        Block.box(7, 29, 9, 9, 33, 13), Block.box(3, 30, 7, 7, 35, 9),
                                        Block.box(1, 33, 4, 10, 39, 11))));
        public static final DeferredBlock<Block> STANDING_GEODE = BLOCKS.register("standing_geode",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.TwoHigh(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                .sound(SoundType.STONE).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 6.0F),
                                "museum/standing_geode/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(1, 0, 2, 15, 4, 14), Block.box(4, 4, 5, 12, 10, 11),
                                        Block.box(11, 7, 3, 15, 10, 10), Block.box(1, 8, 3, 5, 10, 10),
                                        Block.box(0, 10, 3, 16, 20, 14), Block.box(1, 20, 3, 14, 24, 13),
                                        Block.box(1, 24, 3, 12, 30, 13), Block.box(2, 30, 3, 10, 32, 10))));
        public static final DeferredBlock<Block> TOPIARY_TREE = BLOCKS.register("topiary_tree",
                        () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Tall(Block.Properties.of()
                                .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                .sound(SoundType.DECORATED_POT).noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(0.6F, 1.2F),
                                "topiary/topiary_tree/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(3, 0, 3, 13, 2, 13), Block.box(2, 2, 2, 14, 8, 14),
                                        Block.box(1, 8, 1, 15, 11, 15), Block.box(7, 10, 7, 10, 33, 10),
                                        Block.box(2, 32, 2, 14, 46, 14))));
        public static final DeferredBlock<Block> CERAMIC_PILLAR = BLOCKS.register("ceramic_pillar",
                        () -> new com.stardew.craft.block.decor.FurniturePillarBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(1.5F, 6.0F)));
        public static final DeferredBlock<Block> PILLAR = BLOCKS.register("pillar",
                        () -> new com.stardew.craft.block.decor.FurniturePillarBlock.Gold(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(1.5F, 6.0F)));

                @SuppressWarnings("null")
                public static final DeferredBlock<Block> GALAXY_PILLAR = BLOCKS.register("galaxy_pillar",
                                () -> new com.stardew.craft.block.decor.GalaxyPillarBlock(Block.Properties.of()
                                                .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                                .sound(net.minecraft.world.level.block.SoundType.STONE)
                                                .noOcclusion()
                                                .strength(-1.0F, 3600000.0F)
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noLootTable()));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> RADIO = BLOCKS.register("radio",
                        () -> new com.stardew.craft.block.decor.PaintedMapPropBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.8F, 1.6F), "stardewcraft:decor/common/radio_1"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOOK_STACK_1 = BLOCKS.register("book_stack_1",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/book_stack_2_1"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOOK_STACK_2 = BLOCKS.register("book_stack_2",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/book_stack_2_2"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOOK_STACK_3 = BLOCKS.register("book_stack_3",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/book_stack_2_3"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOOKSHELF_WALL = BLOCKS.register("bookshelf_wall",
                        () -> new com.stardew.craft.block.decor.BookshelfWallDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.6F), "stardewcraft:decor/wall_decor/common/bookshelf_wall_3_1",
                                        0, 2.5, 8.5, 16, 13.5, 16));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOOKSHELF_TALL_1 = BLOCKS.register("bookshelf_tall_1",
                        () -> new com.stardew.craft.block.decor.BookshelfStaticDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), "stardewcraft:decor/common/bookshelf_3_2_display",
                                        -16, 0, 4, 16, 32, 16));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOOKSHELF_TALL_2 = BLOCKS.register("bookshelf_tall_2",
                        () -> new com.stardew.craft.block.decor.BookshelfGeoDecorBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), "stardewcraft:decor/common/bookshelf_3_3_display",
                                        -16, 0, 5, 16, 48, 16));

        @SuppressWarnings("null")
        public static final DeferredBlock<LegacyWallpaperBlock> WALLPAPER_BLOCK = BLOCKS.register("wallpaper_block",
                        () -> new LegacyWallpaperBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .strength(0.8F, 1.0F)));

        public static final DeferredBlock<Block> FARMHOUSE_TRAINING_TURF = BLOCKS.register("farmhouse_training_turf",
                        () -> new Block(Block.Properties.of().mapColor(MapColor.GRASS).sound(SoundType.WOOL)
                                        .strength(0.8F, 1.0F).noLootTable()) {
                                @Override public String getDescriptionId() { return "block.stardewcraft.flooring_block"; }
                        });

        public static final DeferredBlock<com.stardew.craft.block.utility.FarmhouseGridballWall> FARMHOUSE_GRIDBALL_WALL =
                        BLOCKS.register("farmhouse_gridball_wall", () -> new com.stardew.craft.block.utility.FarmhouseGridballWall(
                                        Block.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD)
                                                        .strength(0.8F, 1.0F).noLootTable()));

        public static final Map<String, DeferredBlock<WallpaperBlock>> WALLPAPER_STYLES = registerWallpaperStyles();

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FLOORING_BLOCK = BLOCKS.register("flooring_block",
                        () -> new com.stardew.craft.block.utility.FlooringBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .strength(1.0F, 1.0F)));

        public static final DeferredBlock<Block> BUDGET_TV = BLOCKS.register("budget_tv",
                        () -> new com.stardew.craft.block.tv.BudgetTVBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().strength(0.8F, 1.6F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TV_1 = BLOCKS.register("tv_1",
                        () -> com.stardew.craft.block.tv.TVBlock.floor(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.6F)));

        public static final DeferredBlock<Block> ART_PHOTO = registerArtPhoto("art_photo", 15);
        public static final DeferredBlock<Block> ART_PHOTO_2 = registerArtPhoto("art_photo_2", 8);

        private static DeferredBlock<Block> registerArtPhoto(String id, int bottom) {
                return BLOCKS.register(id, () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(
                                Block.Properties.of().mapColor(MapColor.SNOW).sound(SoundType.WOOL)
                                                .strength(0.15F, 0.1F).noCollission().noOcclusion()
                                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:block/festival/" + id + "_0", 4, bottom, 15, 14, bottom + 11));
        }

        public static final DeferredBlock<Block> DUSTY_SKULL = BLOCKS.register("dusty_skull",
                        () -> new com.stardew.craft.block.decor.DustySkullBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SAND)
                                        .sound(net.minecraft.world.level.block.SoundType.BONE_BLOCK).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(0.8F, 1.6F)));

        public static final DeferredBlock<Block> RETRO_TV = BLOCKS.register("retro_tv",
                        () -> new com.stardew.craft.block.tv.RetroTVBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .strength(0.8F, 1.6F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TV_2 = BLOCKS.register("tv_2",
                        () -> com.stardew.craft.block.tv.TVBlock.plasma(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.8F, 1.6F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_PHOTO_FRAME = BLOCKS.register("wall_photo_frame",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_BONE_DECOR = BLOCKS.register("wall_bone_decor",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DESK_STATIONERY = BLOCKS.register("desk_stationery",
                        () -> new com.stardew.craft.block.decor.StationeryBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noCollission()
                                        .strength(0.2F, 0.2F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JOJA_ENTRY = BLOCKS.register("joja_entry",
                () -> new com.stardew.craft.block.decor.JojaEntryBlock(Block.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(2F,6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> JOJA_WALL_SIGN = BLOCKS.register("joja_wall_sign",
                () -> new com.stardew.craft.block.decor.JojaWallSignBlock(Block.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(1F,3F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> JOJA_JOIN_SIGN = BLOCKS.register("joja_join_sign",
                () -> new com.stardew.craft.block.decor.JojaJoinSignBlock(Block.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(1.5F,2F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> JOJA_COUNTER = BLOCKS.register("joja_counter",
                        () -> new com.stardew.craft.block.utility.JojaCounterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> KITCHEN_COUNTER = BLOCKS.register("kitchen_counter",
                        () -> new com.stardew.craft.block.utility.KitchenCounterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TABLEWARE_PINK = BLOCKS.register("tableware_pink",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PINK)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/common/tableware_pink"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TABLEWARE_BLUE = BLOCKS.register("tableware_blue",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_LIGHT_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/common/tableware_blue"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_KITCHEN_CABINET = BLOCKS.register("wall_kitchen_cabinet",
                        () -> new com.stardew.craft.block.decor.KitchenWallCabinetBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F)));

        // ──── Batch 3: 10 new furniture items ────
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JOJA_VENDING_MACHINE = BLOCKS.register("joja_vending_machine",
                        () -> new com.stardew.craft.block.decor.JojaVendingMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PRIZE_TICKET_MACHINE = BLOCKS.register("prize_ticket_machine",
                        () -> new com.stardew.craft.block.decor.PrizeTicketMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WHITE_TEACUP = BLOCKS.register("white_teacup",
                        () -> new com.stardew.craft.block.decor.WhiteTeacupBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.DECORATED_POT)
                                        .noCollission().noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> POOL_TABLE = BLOCKS.register("pool_table",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F), "stardewcraft:decor/common/pool_table"));
        public static final DeferredBlock<Block> CLUB_COMPUTER = BLOCKS.register("club_computer",
                        () -> new com.stardew.craft.block.casino.ClubComputerBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .requiresCorrectToolForDrops()
                                        .noOcclusion()
                                        .strength(3.0F, 6.0F)));
        public static final DeferredBlock<Block> CALICO_JACK_TABLE = BLOCKS.register("calico_jack_table",
                        () -> new com.stardew.craft.block.casino.CalicoJackTableBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F)));
        public static final DeferredBlock<Block> SLOT_MACHINE = BLOCKS.register("slot_machine",
                        () -> new com.stardew.craft.block.casino.SlotMachineBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .requiresCorrectToolForDrops()
                                        .noOcclusion()
                                        .strength(3.0F, 6.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GLOBE = BLOCKS.register("globe",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 0.5F), "stardewcraft:decor/common/globe"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TELESCOPE = BLOCKS.register("telescope",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.5F, 0.5F), "stardewcraft:decor/common/telescope"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BEAR_FIGURINE = BLOCKS.register("bear_figurine",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/common/bear_figurine"));
        @SuppressWarnings("null")
        public static final DeferredBlock<com.stardew.craft.block.decor.SmallJunimoPlushBlock> SMALL_JUNIMO_PLUSH =
                        BLOCKS.register("small_junimo_plush", com.stardew.craft.block.decor.SmallJunimoPlushBlock::new);
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FUTAN_RABBIT = BLOCKS.register("futan_rabbit",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/common/futan_rabbit"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FISH_SHOP_COUNTER = BLOCKS.register("fish_shop_counter",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 1.0F), "stardewcraft:decor/common/fish_shop_counter"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOSPITAL_COUNTER = BLOCKS.register("hospital_counter",
                        () -> new com.stardew.craft.block.utility.HospitalCounterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STRAWBERRY_DECAL = BLOCKS.register("strawberry_decal",
                        () -> new com.stardew.craft.block.decor.WallDecalBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_RED)
                                        .sound(SoundType.WOOL)
                                        .strength(0.15F, 0.1F)
                                        .noCollission()
                                        .noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:decor/wall_decor/common/strawberry_decal"));
        public static final DeferredBlock<Block> MOONLIGHT_JELLIES_BANNER = BLOCKS.register("moonlight_jellies_banner",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                .sound(SoundType.WOOL).strength(0.15F, 0.1F).noCollission().noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/jellies/moonlight_jellies_banner", 0, -10, 12, 16, 31));
        public static final DeferredBlock<Block> CLOUD_DECAL_1687 = registerJelliesHanging(
                        "cloud_decal_1687", 0, 4, 15.5, 32, 28);
        public static final DeferredBlock<Block> CLOUD_DECAL_1692 = registerJelliesHanging(
                        "cloud_decal_1692", 0, 4, 15.5, 32, 28);
        public static final DeferredBlock<Block> STARPORT_DECAL = registerJelliesHanging(
                        "starport_decal", 1, -12, 15.5, 15, 24);

        private static DeferredBlock<Block> registerJelliesHanging(String id, int left, int bottom,
                        double depth, int right, int top) {
                return BLOCKS.register(id, () -> new com.stardew.craft.block.decor.WallDecalBlock(Block.Properties.of()
                                .sound(SoundType.WOOL).strength(0.15F, 0.1F).noCollission().noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/jellies/" + id, left, bottom, depth, right, top));
        }

        public static final DeferredBlock<Block> NIGHT_SKY_DECAL_1 = registerNightSkyDecal("night_sky_decal_1");
        public static final DeferredBlock<Block> NIGHT_SKY_DECAL_2 = registerNightSkyDecal("night_sky_decal_2");
        public static final DeferredBlock<Block> NIGHT_SKY_DECAL_3 = registerNightSkyDecal("night_sky_decal_3");
        public static final DeferredBlock<Block> PIRATE_FLAG = BLOCKS.register("pirate_flag",
                        () -> new com.stardew.craft.block.decor.WallDecalBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_PURPLE)
                                        .sound(SoundType.WOOL)
                                        .strength(0.3F, 0.3F)
                                        .noCollission()
                                        .noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                        "stardewcraft:decor/wall_decor/common/pirate_flag", 0, 5, 13.25, 32, 28));

        private static DeferredBlock<Block> registerNightSkyDecal(String id) {
                return BLOCKS.register(id, () -> new com.stardew.craft.block.decor.WallDecalBlock(Block.Properties.of()
                                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                                .sound(SoundType.WOOL)
                                .strength(0.15F, 0.1F)
                                .noCollission()
                                .noOcclusion()
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                                "stardewcraft:decor/wall_decor/common/" + id, 0, 0, 16, 32));
        }

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOSPITAL_POSTER_1 = BLOCKS.register("hospital_poster_1",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOSPITAL_POSTER_2 = BLOCKS.register("hospital_poster_2",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOSPITAL_POSTER_3 = BLOCKS.register("hospital_poster_3",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOSPITAL_POSTER_4 = BLOCKS.register("hospital_poster_4",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> HOSPITAL_POSTER_5 = BLOCKS.register("hospital_poster_5",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ELECTRIC_PIANO = BLOCKS.register("electric_piano",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/electric_piano"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WIZARD_CAULDRON = BLOCKS.register("wizard_cauldron",
                        () -> new com.stardew.craft.block.decor.WizardCauldronBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GUITAR = BLOCKS.register("guitar",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 0.8F), "stardewcraft:decor/common/guitar"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MICROWAVE = BLOCKS.register("microwave",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/microwave"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GRANDFATHER_CLOCK = BLOCKS.register("grandfather_clock",
                        () -> new com.stardew.craft.block.decor.GrandfatherClockBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/grandfather_clock_display"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DRUM_SET = BLOCKS.register("drum_set",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/drum_set",
                                        -10, 0, -12, 30, 24, 16));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINE_CABINET_1 = BLOCKS.register("wine_cabinet_1",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/wine_cabinet_1"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINE_CABINET_2 = BLOCKS.register("wine_cabinet_2",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/wine_cabinet_2"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WINE_CABINET_3 = BLOCKS.register("wine_cabinet_3",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.0F), "stardewcraft:decor/common/wine_cabinet_3"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ALEX_POSTER_1 = BLOCKS.register("alex_poster_1",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ALEX_POSTER_2 = BLOCKS.register("alex_poster_2",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> ALEX_POSTER_3 = BLOCKS.register("alex_poster_3",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LEAH_POSTER_1 = BLOCKS.register("leah_poster_1",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LEAH_POSTER_2 = BLOCKS.register("leah_poster_2",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LEAH_POSTER_3 = BLOCKS.register("leah_poster_3",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DRIED_SUNFLOWERS = BLOCKS.register("dried_sunflowers",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.DECORATED_POT)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "dried_sunflowers/0", 1, 2, 1, DesertPrizeFurniture.Mount.FLOOR, 3, 0, 4, 13, 32, 12));
        public static final DeferredBlock<Block> JOJA_TABLE = BLOCKS.register("joja_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/joja_tables/joja_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(SoundType.METAL), 16));
        public static final DeferredBlock<Block> JOJA_DRESSER = BLOCKS.register("joja_dresser",
                () -> new com.stardew.craft.block.utility.PaintedDresserBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE).sound(SoundType.METAL)
                        .strength(1.5F, 3.0F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> WIZARD_STUDY = BLOCKS.register("wizard_study",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Large(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "wizard_study/original", net.minecraft.world.phys.shapes.Shapes.or(
                                Block.box(7, 11, 1, 41, 14, 16),
                                Block.box(9, 0, 2, 12, 11, 5), Block.box(36, 0, 2, 39, 11, 5),
                                Block.box(9, 0, 12, 12, 11, 15), Block.box(36, 0, 12, 39, 11, 15),
                                Block.box(9, 8, 5, 12, 11, 12), Block.box(36, 8, 5, 39, 11, 12),
                                Block.box(12, 9, 2, 36, 11, 4), Block.box(12, 9, 13, 36, 11, 15),
                                Block.box(9, 14, 10, 12, 24, 15), Block.box(36, 14, 10, 39, 24, 15),
                                Block.box(18, 14, 2, 30, 17, 5), Block.box(18, 16, 4, 30, 20, 8),
                                Block.box(18, 19, 7, 30, 22, 10), Block.box(19, 14, 8, 29, 19, 9),
                                Block.box(32, 14, 6, 36, 20, 11), Block.box(13, 14, 5, 16, 17, 8),
                                Block.box(7, 24, 7, 41, 41, 16), Block.box(7, 41, 6, 41, 45, 16),
                                Block.box(10, 45, 7, 38, 46, 16), Block.box(17, 46, 7, 31, 47, 16))));
        public static final DeferredBlock<Block> LARGE_WIZARD_BOOKCASE = BLOCKS.register("large_wizard_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Large(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/large_wizard_bookcase/original", Block.box(0, 0, 6, 48, 42, 16)));
        public static final DeferredBlock<Block> WIZARD_BOOKCASE = BLOCKS.register("wizard_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/wizard_bookcase/original", Block.box(0, 0, 6, 32, 42, 16)));
        public static final DeferredBlock<Block> SHORT_WIZARD_BOOKCASE = BLOCKS.register("short_wizard_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/short_wizard_bookcase/original", Block.box(0, 0, 6, 32, 24, 16)));
        public static final DeferredBlock<Block> SMALL_WIZARD_BOOKCASE = BLOCKS.register("small_wizard_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/small_wizard_bookcase/original", Block.box(0, 0, 6, 16, 24, 16)));
        public static final DeferredBlock<Block> WIZARD_DRESSER = BLOCKS.register("wizard_dresser",
                () -> new com.stardew.craft.block.decor.PaintedTallDresserBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "dressers/wizard_dresser/original", net.minecraft.world.phys.shapes.Shapes.or(
                                Block.box(0, 0, 1, 8, 30, 15), Block.box(8, 0, 1, 16, 24, 15),
                                Block.box(16, 0, 1, 24, 18, 15), Block.box(24, 0, 1, 32, 12, 15))));
        public static final DeferredBlock<Block> JUNIMO_BOOKCASE = BLOCKS.register("junimo_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/junimo_bookcase/original", Block.box(0, 0, 1, 32, 29, 16)));
        public static final DeferredBlock<Block> JUNIMO_DRESSER = BLOCKS.register("junimo_dresser",
                () -> new com.stardew.craft.block.decor.PaintedTallDresserBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "dressers/junimo_dresser/original", Block.box(0, 0, 1, 32, 21, 15)));
        public static final DeferredBlock<Block> RETRO_DRESSER = BLOCKS.register("retro_dresser",
                () -> new com.stardew.craft.block.decor.PaintedTallDresserBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "dressers/retro_dresser/original", Block.box(1, 0, 1, 31, 16, 16)));
        public static final DeferredBlock<Block> RETRO_BOOKCASE = BLOCKS.register("retro_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.0F, 1.5F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/retro_bookcase/original", Block.box(1, 0, 1, 31, 32, 16)));
        public static final DeferredBlock<Block> JOJA_BOOKCASE = BLOCKS.register("joja_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE).sound(SoundType.METAL)
                        .strength(1.5F, 3.0F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/joja_bookcase/original", Block.box(1, 0, 2, 31, 27, 16)));
        public static final DeferredBlock<Block> JOJA_COFFEE_TABLE = BLOCKS.register("joja_coffee_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/joja_tables/joja_coffee_table/0", 2, 1,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(SoundType.METAL), 10));
        public static final DeferredBlock<Block> JOJA_END_TABLE = BLOCKS.register("joja_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/joja_tables/joja_end_table/0", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(SoundType.METAL), 15));
        public static final DeferredBlock<Block> WIZARD_TEA_TABLE = BLOCKS.register("wizard_tea_table",
                () -> new com.stardew.craft.block.decor.CatalogueTeaTableBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(.6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "wizard_tea_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                Block.box(1, 6, 1, 31, 8, 31),
                                Block.box(2, 0, 2, 6, 6, 6), Block.box(26, 0, 2, 30, 6, 6),
                                Block.box(2, 0, 26, 6, 6, 30), Block.box(26, 0, 26, 30, 6, 30),
                                Block.box(6, 4, 3, 26, 6, 5), Block.box(6, 4, 27, 26, 6, 29),
                                Block.box(3, 4, 6, 5, 6, 26), Block.box(27, 4, 6, 29, 6, 26),
                                Block.box(5, 8, 10, 9, 13, 14), Block.box(23, 8, 15, 27, 13, 19))));
        public static final DeferredBlock<Block> JUNIMO_TEA_TABLE = BLOCKS.register("junimo_tea_table",
                () -> new com.stardew.craft.block.decor.CatalogueTeaTableBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(.6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "junimo_tea_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                Block.box(3, 6, 1, 29, 8, 31), Block.box(2, 6, 2, 30, 8, 30), Block.box(1, 6, 3, 31, 8, 29),
                                Block.box(2, 0, 2, 6, 6, 6), Block.box(26, 0, 2, 30, 6, 6),
                                Block.box(2, 0, 26, 6, 6, 30), Block.box(26, 0, 26, 30, 6, 30),
                                Block.box(6, 4, 3, 26, 6, 5), Block.box(6, 4, 27, 26, 6, 29),
                                Block.box(3, 4, 6, 5, 6, 26), Block.box(27, 4, 6, 29, 6, 26),
                                Block.box(6, 8, 10, 10, 13, 14), Block.box(21, 8, 20, 25, 13, 24))));
        public static final DeferredBlock<Block> RETRO_TEA_TABLE = BLOCKS.register("retro_tea_table",
                () -> new com.stardew.craft.block.decor.CatalogueTeaTableBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(.6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "retro_tea_table/original", net.minecraft.world.phys.shapes.Shapes.or(
                                Block.box(1, 8, 1, 31, 10, 31), Block.box(2, 3, 2, 30, 8, 30),
                                Block.box(3, 0, 3, 6, 3, 6), Block.box(26, 0, 3, 29, 3, 6),
                                Block.box(3, 0, 26, 6, 3, 29), Block.box(26, 0, 26, 29, 3, 29),
                                Block.box(5, 5, 1, 8, 6, 2), Block.box(14, 5, 1, 18, 6, 2),
                                Block.box(24, 5, 1, 27, 6, 2), Block.box(7, 10, 8, 12, 16, 13),
                                Block.box(21, 10, 19, 26, 16, 24))));
        public static final DeferredBlock<Block> WIZARD_TABLE = BLOCKS.register("wizard_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/wizard_tables/wizard_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16));
        public static final DeferredBlock<Block> WIZARD_END_TABLE = BLOCKS.register("wizard_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/wizard_tables/wizard_end_table/0", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16));
        public static final DeferredBlock<Block> JUNIMO_TABLE = BLOCKS.register("junimo_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/junimo_tables/junimo_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16));
        public static final DeferredBlock<Block> JUNIMO_END_TABLE = BLOCKS.register("junimo_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/junimo_tables/junimo_end_table/0", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 13));
        public static final DeferredBlock<Block> RETRO_TABLE = BLOCKS.register("retro_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/retro_tables/retro_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16));
        public static final DeferredBlock<Block> RETRO_END_TABLE = BLOCKS.register("retro_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/retro_tables/retro_end_table/0", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 15));
        public static final DeferredBlock<Block> DESERT_END_TABLE = BLOCKS.register("desert_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock(
                        "stardewcraft:block/festival/desert_end_table/desert_end_table_0_0_0", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 15));
        public static final DeferredBlock<Block> DESERT_TABLE = BLOCKS.register("desert_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock(
                        "stardewcraft:block/festival/desert_table/desert_table_0_0_0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16));
        public static final DeferredBlock<Block> DESERT_CHAIR = BLOCKS.register("desert_chair",
                com.stardew.craft.block.decor.PaintedBenchBlock::desertChair);
        public static final DeferredBlock<Block> CAT_STATUE = BLOCKS.register("cat_statue",
                () -> new DesertPrizeFurniture("calico_statue_0", 1, 3, 1, DesertPrizeFurniture.Mount.FLOOR, SoundType.STONE, 1, 0, 1, 15, 41, 15));
        public static final DeferredBlock<Block> DECORATIVE_BARREL = BLOCKS.register("decorative_barrel",
                () -> new DesertPrizeFurniture("mounted_goods/decorative_barrel_0_0", 1, 2, 1, DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 2, 0, 2, 14, 21, 14));
        public static final DeferredBlock<Block> WINTER_BANNER = BLOCKS.register("winter_banner",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOL)
                                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/winter_star/winter_banner/0", 1, 3, 0, 0, 12, 16, 40, 16));
        public static final DeferredBlock<Block> LARGE_LIGHT_STRING = BLOCKS.register("large_light_string",
                com.stardew.craft.block.decor.PaintedLightStringBlock::new);
        public static final DeferredBlock<Block> SMALL_PINE = BLOCKS.register("small_pine",
                () -> new DesertPrizeFurniture("stardewcraft:block/winter_star/small_pine/0", 1, 2, 1, DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 2, 0, 2, 14, 31, 14));
        public static final DeferredBlock<Block> PORTHOLE = BLOCKS.register("porthole",
                () -> new com.stardew.craft.block.decor.PaintedDaylightWindowBlock("stardewcraft:block/decor/penny/porthole/0", 1, 0, 0, 12.75, 16, 16));
        public static final DeferredBlock<Block> BOARDED_WINDOW = BLOCKS.register("boarded_window",
                        () -> new com.stardew.craft.block.decor.BoardedWindowBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.6F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> SMALL_WINDOW = BLOCKS.register("small_window", com.stardew.craft.block.decor.SmallWindowBlock::new);

        public static final DeferredBlock<Block> TRIANGLE_WINDOW = BLOCKS.register("triangle_window",
                () -> new com.stardew.craft.block.decor.PaintedDaylightWindowBlock("stardewcraft:block/decor/triangle_window/0",2, 0, 0, 10, 16, 26));
        public static final DeferredBlock<Block> CARVED_WINDOW = BLOCKS.register("carved_window",
                () -> new com.stardew.craft.block.decor.PaintedDaylightWindowBlock("stardewcraft:block/decor/penny/carved_window/0",2,0,0,11,16,29));
        public static final DeferredBlock<Block> METAL_WINDOW = BLOCKS.register("metal_window",
                () -> new com.stardew.craft.block.decor.PaintedDaylightWindowBlock("stardewcraft:block/decor/metal_window/0",2, 1, 0, 12, 15, 26, SoundType.METAL));
        public static final DeferredBlock<Block> ORNATE_WINDOW = BLOCKS.register("ornate_window",
                () -> new com.stardew.craft.block.decor.PaintedDaylightWindowBlock("stardewcraft:block/winter_star/ornate_window/0",2,0,0,10.7,16,26));
        public static final DeferredBlock<Block> WINTER_HOLLY_PLANTER = BLOCKS.register("winter_holly_planter",
                () -> new DesertPrizeFurniture("stardewcraft:block/winter_star/winter_holly_planter/0", 1, 2, 1, DesertPrizeFurniture.Mount.FLOOR, SoundType.DECORATED_POT, 2, 0, 3, 14, 30, 13));
        public static final DeferredBlock<Block> FESTIVE_DINING_TABLE = BLOCKS.register("festive_dining_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/winter_star/festive_dining_table/0", 5, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> DECORATIVE_AXE = BLOCKS.register("decorative_axe",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock("stardewcraft:block/winter_star/decorative_axe/0", 1, 2, 5, 0, 11, 16, 29, 16));
        public static final DeferredBlock<Block> MANICURED_PINE = BLOCKS.register("manicured_pine",
                () -> new DesertPrizeFurniture("stardewcraft:block/winter_star/manicured_pine/0", 1, 3, 1, DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 2, 0, 2, 14, 43, 14));
        public static final DeferredBlock<Block> WINTER_DINING_TABLE = BLOCKS.register("winter_dining_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("winter_dining_table/0", 5, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> GRANDMOTHER_END_TABLE = BLOCKS.register("grandmother_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/decor/penny/grandmother_end_table", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16));
        public static final DeferredBlock<Block> OAK_END_TABLE = woodEndTable("oak_end_table");
        public static final DeferredBlock<Block> BIRCH_END_TABLE = woodEndTable("birch_end_table");
        public static final DeferredBlock<Block> DIVINER_TABLE = BLOCKS.register("diviner_table",
                () -> new com.stardew.craft.block.decor.WinterDiningTableBlock("stardewcraft:block/decor/penny/diviner_table/0", 2, 2));
        public static final DeferredBlock<Block> MAHOGANY_DINING_TABLE = BLOCKS.register("mahogany_dining_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/dining_tables/mahogany/0", 5, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> MODERN_DINING_TABLE = BLOCKS.register("modern_dining_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/dining_tables/modern/0", 5, 2,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(net.minecraft.world.level.block.SoundType.METAL), 16));
        public static final DeferredBlock<Block> BOUNTIFUL_DINING_TABLE = BLOCKS.register("bountiful_dining_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/dining_tables/bountiful/0", 5, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 12));
        public static final DeferredBlock<Block> SUN_TABLE = BLOCKS.register("sun_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/inlaid_tables/sun_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> MOON_TABLE = BLOCKS.register("moon_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/inlaid_tables/moon_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> MODERN_TABLE = BLOCKS.register("modern_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/modern_tables/modern_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(net.minecraft.world.level.block.SoundType.METAL), 16));
        public static final DeferredBlock<Block> MODERN_TEA_TABLE = BLOCKS.register("modern_tea_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/modern_tables/modern_tea_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(net.minecraft.world.level.block.SoundType.METAL), 8));
        public static final DeferredBlock<Block> MODERN_END_TABLE = BLOCKS.register("modern_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/modern_tables/modern_end_table/0", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.8F).sound(net.minecraft.world.level.block.SoundType.METAL), 14));
        public static final DeferredBlock<Block> PUB_TABLE = BLOCKS.register("pub_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/round_tables/pub_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> LUXURY_TABLE = BLOCKS.register("luxury_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/round_tables/pub_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> NEOLITHIC_TABLE = BLOCKS.register("neolithic_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/stone_tables/neolithic_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(1.5F).sound(net.minecraft.world.level.block.SoundType.STONE), 16));
        public static final DeferredBlock<Block> PUZZLE_TABLE = BLOCKS.register("puzzle_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/puzzle_tables/puzzle_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> WINTER_TABLE = BLOCKS.register("winter_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/winter_tables/winter_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> CANDY_TABLE = BLOCKS.register("candy_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/candy_tables/candy_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> LUAU_TABLE = BLOCKS.register("luau_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/luau_tables/luau_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> DARK_TABLE = BLOCKS.register("dark_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/stone_tables/dark_table/0", 2, 2,
                        Block.Properties.of().noOcclusion().strength(1.5F).sound(net.minecraft.world.level.block.SoundType.STONE), 16));
        public static final DeferredBlock<Block> COFFEE_TABLE = BLOCKS.register("coffee_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/coffee_table/0",
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 10));
        public static final DeferredBlock<Block> STONE_SLAB_TABLE = BLOCKS.register("stone_slab_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/stone_slab_table/0",
                        Block.Properties.of().noOcclusion().strength(1.5F).sound(net.minecraft.world.level.block.SoundType.STONE), 11));
        public static final DeferredBlock<Block> OAK_TEA_TABLE = BLOCKS.register("oak_tea_table",
                () -> new com.stardew.craft.block.decor.WoodSquareTableBlock("stardewcraft:block/wood_tea_table/oak/0", 8));
        public static final DeferredBlock<Block> WALNUT_TABLE = BLOCKS.register("walnut_table",
                com.stardew.craft.block.decor.WoodSquareTableBlock::new);
        public static final DeferredBlock<Block> WALNUT_END_TABLE = woodEndTable("walnut_end_table");
        public static final DeferredBlock<Block> BLUE_GLAZE_CACTUS = BLOCKS.register("blue_glaze_cactus",
                        () -> new DesertPrizeFurniture("stardewcraft:block/decor/penny/blue_glaze_cactus/0", 1, 2, 1,
                                DesertPrizeFurniture.Mount.FLOOR, SoundType.DECORATED_POT, 1, 0, 2, 15, 28, 14));
        public static final DeferredBlock<Block> CINEMA_LOUNGE_TREE = BLOCKS.register("cinema_lounge_tree",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(-1, 3600000).noLootTable()
                        .sound(SoundType.DECORATED_POT), "stardewcraft:block/cinema/lounge_tree/0", 1, 3, 1,
                        DesertPrizeFurniture.Mount.FLOOR, 2, 0, 2, 14, 40, 14));
        public static final DeferredBlock<Block> OCHRE_POTTED_TREE = BLOCKS.register("ochre_potted_tree",
                        () -> new DesertPrizeFurniture("stardewcraft:block/decor/penny/ochre_potted_tree/0", 1, 2, 1,
                                DesertPrizeFurniture.Mount.FLOOR, SoundType.DECORATED_POT, 2, 0, 2, 15, 31, 15));
        public static final DeferredBlock<Block> ARCHING_LEAF_PLANTER = BLOCKS.register("arching_leaf_planter",
                        () -> new DesertPrizeFurniture("stardewcraft:block/decor/penny/arching_leaf_planter/0", 1, 2, 1,
                                DesertPrizeFurniture.Mount.FLOOR, SoundType.DECORATED_POT, .5, 0, .5, 15.5, 31, 15.8));
        public static final DeferredBlock<Block> VARIEGATED_HOUSE_PLANT = BLOCKS.register("variegated_house_plant",
                        () -> new DesertPrizeFurniture("stardewcraft:block/decor/penny/variegated_house_plant/0", 1, 2, 1,
                                DesertPrizeFurniture.Mount.FLOOR, SoundType.DECORATED_POT, 1, 0, .4, 15, 30, 15.2));
        public static final DeferredBlock<Block> RED_BOWL_HOUSE_PLANT = BLOCKS.register("red_bowl_house_plant",
                        () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.4F).sound(SoundType.DECORATED_POT),
                                "stardewcraft:block/decor/penny/red_bowl_house_plant", 1, 1, 1, DesertPrizeFurniture.Mount.FLOOR,
                                3, 0, 4, 13, 16, 12));
        public static final DeferredBlock<Block> TABLE_PLANT = BLOCKS.register("table_plant",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.4F).sound(SoundType.DECORATED_POT),
                                "stardewcraft:block/decor/penny/table_plant", 1, 1, 1, DesertPrizeFurniture.Mount.FLOOR,
                                3.8, 0, 3.8, 12.2, 12.5, 12.2));

        private static DeferredBlock<Block> woodEndTable(String name) {
                return BLOCKS.register(name, () -> new com.stardew.craft.block.decor.WoodSquareTableBlock(
                                "stardewcraft:block/wood_end_table/oak", 1, 16));
        }

        public static final DeferredBlock<Block> WINTER_END_TABLE = BLOCKS.register("winter_end_table",
                () -> new com.stardew.craft.block.decor.PaintedTableBlock("stardewcraft:block/ice_festival/winter_end_table", 1, 1,
                        Block.Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), 16));
        public static final DeferredBlock<Block> ICY_BANNER = BLOCKS.register("icy_banner",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of().noOcclusion().noCollission()
                        .strength(.15F, .1F).sound(SoundType.WOOL)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/ice_festival/icy_banner/0", 1, 3, 0, 0, 12, 16, 40, 16));
        public static final DeferredBlock<Block> FROZEN_DREAMS = BLOCKS.register("frozen_dreams",
                () -> new DesertPrizeFurniture("stardewcraft:block/ice_festival/frozen_dreams/0", 2, 2, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 1, 4, 13, 31, 27, 16));
        public static final DeferredBlock<Block> SUN_DUNES = BLOCKS.register("sun_dunes",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock("stardewcraft:block/decor/sun_dunes/0", 2, 2, 0, 0, 13, 32, 29, 16));
        public static final DeferredBlock<Block> DESERT_FLAGS = BLOCKS.register("desert_flags",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(
                                Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOL),
                                "desert_flags_0", 4, 1, 0, 1, 12, 64, 16, 16));
        public static final DeferredBlock<Block> SAMS_SKATEBOARD = BLOCKS.register("sams_skateboard",
                com.stardew.craft.block.decor.WallSkateboardBlock::new);
        public static final DeferredBlock<Block> JOJA_COLA_PAINTING = BLOCKS.register("joja_cola_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/joja_cola_painting", 3, 2, 13, 29, 30));
        public static final DeferredBlock<Block> MORRIS_PORTRAIT = BLOCKS.register("morris_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/morris_portrait", 7, 6, 13, 26, 25));
        public static final DeferredBlock<Block> JOJA_HQ_PAINTING = BLOCKS.register("joja_hq_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/joja_hq_painting", 2, 2, 13, 31, 30));
        public static final DeferredBlock<Block> SMALL_ELIXIR_SHELF = BLOCKS.register("small_elixir_shelf",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/small_elixir_shelf", 4, 2, 8, 28, 14));
        public static final DeferredBlock<Block> ELIXIR_SHELF = BLOCKS.register("elixir_shelf",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/elixir_shelf", 1, 1, 8, 31, 14));
        public static final DeferredBlock<Block> SMALL_STACKED_ELIXIR_SHELF = BLOCKS.register("small_stacked_elixir_shelf",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/small_stacked_elixir_shelf", 4, 2, 8, 28, 30));
        public static final DeferredBlock<Block> STACKED_ELIXIR_SHELF = BLOCKS.register("stacked_elixir_shelf",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/stacked_elixir_shelf", 1, 1, 8, 31, 30));
        public static final DeferredBlock<Block> RUNES_PAINTING = BLOCKS.register("runes_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/runes_painting", 1, 1, 13, 15, 32));
        public static final DeferredBlock<Block> WIZARD_TOWER_PAINTING = BLOCKS.register("wizard_tower_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/wizard_tower_painting", 2, 2, 13, 30, 30));
        public static final DeferredBlock<Block> VOID_SWIRLS = BLOCKS.register("void_swirls",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/void_swirls", 2, 6, 13, 30, 28));
        public static final DeferredBlock<Block> WIZARD_WALL_BOOKSHELF = BLOCKS.register("wizard_wall_bookshelf",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/wizard_wall_bookshelf", .5, 9, 7, 31.5, 23));
        public static final DeferredBlock<Block> WIZARD_GLYPH = BLOCKS.register("wizard_glyph",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/wizard_glyph", 1, 1, 13, 15, 15));
        public static final DeferredBlock<Block> JUNIMO_HUT_PAINTING = BLOCKS.register("junimo_hut_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/junimo_hut_painting", 0, 2, 13, 16, 27));
        public static final DeferredBlock<Block> JUNIMO_STARDROP_PAINTING = BLOCKS.register("junimo_stardrop_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/junimo_stardrop_painting", 1, 1, 13, 31, 31));
        public static final DeferredBlock<Block> JUNIMO_LITTLE_BUDDIES = BLOCKS.register("junimo_little_buddies",
                () -> new com.stardew.craft.block.decor.WideFramedPrintBlock("junimo_little_buddies", 3));
        public static final DeferredBlock<Block> JADE_HILLS_EXTENDED = BLOCKS.register("jade_hills_extended",
                () -> new com.stardew.craft.block.decor.WideFramedPrintBlock("jade_hills_extended", 4));
        public static final DeferredBlock<Block> JUNIMO_COMMUNITY_CENTER = BLOCKS.register("junimo_community_center",
                () -> new com.stardew.craft.block.decor.WideFramedPrintBlock("junimo_community_center", 4));
        public static final DeferredBlock<Block> JUNIMO_WALL_PLAQUE = BLOCKS.register("junimo_wall_plaque",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/junimo_wall_plaque", false));
        public static final DeferredBlock<Block> ABIGAIL_PORTRAIT = BLOCKS.register("abigail_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> EMILY_PORTRAIT = BLOCKS.register("emily_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> HALEY_PORTRAIT = BLOCKS.register("haley_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> LEAH_PORTRAIT = BLOCKS.register("leah_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> MARU_PORTRAIT = BLOCKS.register("maru_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> PENNY_PORTRAIT = BLOCKS.register("penny_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> ALEX_PORTRAIT = BLOCKS.register("alex_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> ELLIOTT_PORTRAIT = BLOCKS.register("elliott_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> HARVEY_PORTRAIT = BLOCKS.register("harvey_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> SAM_PORTRAIT = BLOCKS.register("sam_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> SEBASTIAN_PORTRAIT = BLOCKS.register("sebastian_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> SHANE_PORTRAIT = BLOCKS.register("shane_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> KROBUS_PORTRAIT = BLOCKS.register("krobus_portrait",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/spouse_portraits/frame", 4, 4, 13, 28, 28));
        public static final DeferredBlock<Block> JUNIMO_WALL_STAR = BLOCKS.register("junimo_wall_star",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/junimo_wall_star", false));
        public static final DeferredBlock<Block> JUNIMO_BULLETIN_BOARD = BLOCKS.register("junimo_bulletin_board",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/junimo_bulletin_board", -14, 0, 12, 30, 30));
        public static final DeferredBlock<Block> LEAFY_WALL_PANEL = BLOCKS.register("leafy_wall_panel",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.AZALEA_LEAVES).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/leafy_wall_panel", 0, -14, 12.25, 16, 32));
        public static final DeferredBlock<Block> LIGHT_LEAFY_WALL_PANEL = BLOCKS.register("light_leafy_wall_panel",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.AZALEA_LEAVES).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/light_leafy_wall_panel", 0, 8, 12.25, 16, 32));
        public static final DeferredBlock<Block> DARK_LEAFY_WALL_PANEL = BLOCKS.register("dark_leafy_wall_panel",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.AZALEA_LEAVES).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/dark_leafy_wall_panel", 0, -4, 12.25, 16, 32));
        public static final DeferredBlock<Block> RETRO_BANNER = BLOCKS.register("retro_banner",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/retro_banner", 0, -7, 12, 16, 32));
        public static final DeferredBlock<Block> GROOVY_PAINTING = BLOCKS.register("groovy_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/groovy_painting", -15, 1, 12, 31, 31));
        public static final DeferredBlock<Block> ABSTRACT_PAINTING = BLOCKS.register("abstract_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/abstract_painting", 1, 2, 12, 31, 27));
        public static final DeferredBlock<Block> STARSHIP_PAINTING = BLOCKS.register("starship_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/starship_painting", -15, 1, 12, 31, 31));
        public static final DeferredBlock<Block> BINARY_PAINTING = BLOCKS.register("binary_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/binary_painting", 0, 1, 12, 16, 30));
        public static final DeferredBlock<Block> CHECKERS_PAINTING = BLOCKS.register("checkers_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/checkers_painting", 1, 6, 12, 15, 26));
        public static final DeferredBlock<Block> UFO_PAINTING = BLOCKS.register("ufo_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/ufo_painting", 1, 2, 12, 31, 29));
        public static final DeferredBlock<Block> JOJA_J_PAINTING = BLOCKS.register("joja_j_painting",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/joja_j_painting", 2, 8, 13, 15, 22));
        public static final DeferredBlock<Block> JOJA_COLA_ORNAMENT = BLOCKS.register("joja_cola_ornament",
                () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/joja_cola_ornament", 1, 2, 8, 15, 31));
        public static final DeferredBlock<Block> DECORATIVE_WIZARD_DOOR = BLOCKS.register("decorative_wizard_door",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_wizard_door", 2, 3, 1, 0, 10, 31, 41, 16));
        public static final DeferredBlock<Block> DECORATIVE_JUNIMO_DOOR = BLOCKS.register("decorative_junimo_door",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_junimo_door", 2, 3, 1, 0, 10, 29, 37, 16));
        public static final DeferredBlock<Block> DECORATIVE_RETRO_DOOR = BLOCKS.register("decorative_retro_door",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_retro_door", 2, 3, 2, 0, 10, 28, 36, 16));
        public static final DeferredBlock<Block> DECORATIVE_DOOR_1 = BLOCKS.register("decorative_door_1",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_door_1", 2, 2, 7, 0, 10, 25, 31, 16));
        public static final DeferredBlock<Block> DECORATIVE_DOOR_2 = BLOCKS.register("decorative_door_2",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_door_2", 2, 2, 7, 0, 10, 25, 31, 16));
        public static final DeferredBlock<Block> DECORATIVE_DOOR_3 = BLOCKS.register("decorative_door_3",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_door_3", 2, 2, 7, 0, 10, 25, 31, 16));
        public static final DeferredBlock<Block> DECORATIVE_DOOR_4 = BLOCKS.register("decorative_door_4",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_door_4", 2, 2, 7, 0, 10, 25, 31, 16));
        public static final DeferredBlock<Block> DECORATIVE_DOOR_5 = BLOCKS.register("decorative_door_5",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_door_5", 2, 2, 7, 0, 10, 25, 31, 16));
        public static final DeferredBlock<Block> DECORATIVE_DOOR_6 = BLOCKS.register("decorative_door_6",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_door_6", 1, 2, 0, 0, 10, 16, 31, 16));
        public static final DeferredBlock<Block> DECORATIVE_LADDER = BLOCKS.register("decorative_ladder", com.stardew.craft.block.decor.DecorativeLadderBlock::new);
        public static final DeferredBlock<Block> WALL_CLOCK = BLOCKS.register("wall_clock",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/wall_clock", 1, 1, .5, .5, 13, 15.5, 15.5, 16));
        public static final DeferredBlock<Block> DECORATIVE_SHOVEL = BLOCKS.register("decorative_shovel",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.WOOD).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_shovel", 1, 2, 3.5, 0, 13, 12.5, 29, 16));
        public static final DeferredBlock<Block> DECORATIVE_JOJA_DOOR = BLOCKS.register("decorative_joja_door",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(Block.Properties.of()
                        .sound(SoundType.METAL).noOcclusion().strength(.5F)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/decor/decorative_joja_door", 2, 3, 2, 0, 11, 29, 37, 16));
        public static final DeferredBlock<Block> JOJA_WALL_J = BLOCKS.register("joja_wall_j",
                () -> new com.stardew.craft.block.decor.PaintedWallPrizeBlock(
                        Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.METAL),
                        "stardewcraft:block/furniture/joja_wall_j/0_0", 2, 2, 12, 6, 14, 24, 28, 16));
        public static final DeferredBlock<Block> COW_DECAL = BLOCKS.register("cow_decal",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().noCollission().strength(.6F).sound(SoundType.WOOL),
                        "stardewcraft:block/furniture/cow_decal/0_0", 3, 2, 1, DesertPrizeFurniture.Mount.WALL, 3, 2, 15.75, 47, 31, 16));
        public static final DeferredBlock<Block> CHICKEN_DECAL = BLOCKS.register("chicken_decal",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().noCollission().strength(.6F).sound(SoundType.WOOL), "chicken_decal_0_0", 3, 2, 1, DesertPrizeFurniture.Mount.WALL, 2, 10, 15.75, 43, 28, 16));
        public static final DeferredBlock<Block> EXOTIC_PALACE = BLOCKS.register("exotic_palace",
                com.stardew.craft.block.decor.ExoticPalaceBlock::new);
        public static final DeferredBlock<Block> CLASSIC_LAMP = BLOCKS.register("classic_lamp",
                com.stardew.craft.block.decor.ClassicLampBlock::new);
        public static final DeferredBlock<Block> CRYSTAL_CHAIR = BLOCKS.register("crystal_chair",
                com.stardew.craft.block.utility.CrystalChairBlock::new);
        public static final DeferredBlock<Block> IRIDIUM_FIREPLACE = BLOCKS.register("iridium_fireplace",
                com.stardew.craft.block.decor.IridiumFireplaceBlock::new);
        public static final DeferredBlock<Block> DESERT_FIREPLACE = BLOCKS.register("desert_fireplace",
                com.stardew.craft.block.decor.DesertFireplaceBlock::new);

        public static final DeferredBlock<Block> SAM_GAME_COMPUTER = BLOCKS.register("sam_game_computer",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD),
                        "stardewcraft:block/farmhouse/sam_game_computer", 0, 0, 0, 32, 27, 16));
        public static final DeferredBlock<Block> SAM_STAGE_POSTER = BLOCKS.register("sam_stage_poster",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sam_stage_poster", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 1, 15, 15, 16, 16));
        public static final DeferredBlock<Block> SAM_BLUE_POSTER = BLOCKS.register("sam_blue_poster",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sam_blue_poster", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 1, 15, 15, 16, 16));
        public static final DeferredBlock<Block> SAM_PINNED_SHEETS = BLOCKS.register("sam_pinned_sheets",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sam_pinned_sheets", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 1, 15, 15, 16, 16));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_SAM_WALL = BLOCKS.register("farmhouse_sam_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                        .sound(SoundType.WOOD).strength(.8F), "sam_wall"));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_EMILY_WALL = BLOCKS.register("farmhouse_emily_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.COLOR_PINK)
                        .sound(SoundType.WOOD).strength(.8F), "emily_wall"));
        public static final DeferredBlock<Block> EMILY_TAILORING_TOOLS = BLOCKS.register("emily_tailoring_tools",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOL),
                        "stardewcraft:block/farmhouse/emily_tailoring_tools", 1, 0, 2, 29, 5, 16));
        public static final DeferredBlock<Block> EMILY_PARROT_PERCH = BLOCKS.register("emily_parrot_perch",
                () -> new com.stardew.craft.block.decor.EmilyPerchBlock());
        public static final DeferredBlock<Block> EMILY_DESERT_NIGHT = BLOCKS.register("emily_desert_night",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/emily_desert_night0", 2, 2, 1, DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 0, 0, 15, 32, 32, 16));
        public static final DeferredBlock<Block> FARMHOUSE_ROOM_FLOOR = BLOCKS.register("farmhouse_room_floor",
                () -> new com.stardew.craft.block.decor.SpouseRoomFloorBlock(Block.Properties.of()
                        .mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(.8F)));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_SHANE_WALL = BLOCKS.register("farmhouse_shane_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.COLOR_BLUE)
                        .sound(SoundType.WOOD).strength(.8F), "shane_wall"));
        public static final DeferredBlock<Block> SHANE_METAL_CABINET = BLOCKS.register("shane_metal_cabinet",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.METAL),
                        "stardewcraft:block/farmhouse/shane_metal_cabinet", 2, 0, 2, 14, 24, 15));
        public static final DeferredBlock<Block> SHANE_EMPTY_CANS = BLOCKS.register("shane_empty_cans",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.METAL),
                        "stardewcraft:block/farmhouse/shane_empty_cans", 2, 0, 4, 14, 5, 14));
        public static final DeferredBlock<Block> SHANE_SPILLED_CAN = BLOCKS.register("shane_spilled_can",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.METAL),
                        "stardewcraft:block/farmhouse/shane_spilled_can", 1, 0, 1, 15, 4, 15));
        public static final DeferredBlock<Block> SHANE_STRAP_BAG = BLOCKS.register("shane_strap_bag",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOL),
                        "stardewcraft:block/farmhouse/shane_strap_bag", 3, 0, 4, 13, 13, 11));
        public static final DeferredBlock<Block> SHANE_GREEN_MAT = BLOCKS.register("shane_green_mat",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/shane_green_mat0", 3, 1, 2, DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOL, 0, 0, 0, 48, .25, 32));
        public static final DeferredBlock<Block> SHANE_ORANGE_PRINT = BLOCKS.register("shane_orange_print",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/shane_orange_print", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 1, 15, 15, 16, 16));
        public static final DeferredBlock<Block> SHANE_GREEN_PRINT = BLOCKS.register("shane_green_print",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/shane_green_print", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 1, 15, 15, 16, 16));
        public static final DeferredBlock<Block> SHANE_CHICKEN_PICTURE = BLOCKS.register("shane_chicken_picture",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/shane_chicken_picture", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 1, 15, 15, 16, 16));
        public static final DeferredBlock<Block> HARVEY_MODEL_WORKBENCH = BLOCKS.register("harvey_model_workbench",
                DesertPrizeFurniture.ModelWorkbench::new);
        public static final DeferredBlock<Block> HARVEY_MODEL_KIT = BLOCKS.register("harvey_model_kit",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/harvey_model_kit/0", 2, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 1, 0, 1, 31, 7, 16));
        public static final DeferredBlock<Block> HARVEY_AIRCRAFT_STUDY = BLOCKS.register("harvey_aircraft_study",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/harvey_aircraft_study/0", 2, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOL, 1, 0, 15, 30, 16, 16));
        public static final DeferredBlock<Block> HARVEY_BRASS_RUG = BLOCKS.register("harvey_brass_rug",
                () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of()
                        .mapColor(MapColor.COLOR_YELLOW).sound(SoundType.WOOL).noOcclusion().instabreak(),
                        "stardewcraft:block/farmhouse/harvey_brass_rug"));
        public static final DeferredBlock<Block> HARVEY_WALL_GRILLE = BLOCKS.register("harvey_wall_grille",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/harvey_wall_grille", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.METAL, 1, 5, 14, 15, 12, 16));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_HARVEY_WALL = BLOCKS.register("farmhouse_harvey_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
                        .sound(SoundType.WOOD).strength(.8F), "harvey_trees"));

        public static final DeferredBlock<Block> SEBASTIAN_FROG_TERRARIUM = BLOCKS.register("sebastian_frog_terrarium",
                com.stardew.craft.block.decor.FrogTerrariumBlock::new);
        public static final DeferredBlock<Block> SEBASTIAN_MOON_PRINT = BLOCKS.register("sebastian_moon_print",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sebastian_moon_print/0", 2, 2, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 0, 0, 15, 32, 32, 16));
        public static final DeferredBlock<Block> SEBASTIAN_NIGHT_PRINT = BLOCKS.register("sebastian_night_print",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sebastian_night_print", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 1, 0, 15, 15, 16, 16));
        public static final DeferredBlock<Block> SEBASTIAN_FACE_PRINT = BLOCKS.register("sebastian_face_print",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sebastian_face_print", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 1, 0, 15, 15, 16, 16));
        public static final DeferredBlock<Block> SEBASTIAN_BLUE_ORNAMENT = BLOCKS.register("sebastian_blue_ornament",
                () -> new MapDecorStaticBlock(Block.Properties.of().noOcclusion().strength(.3F).sound(SoundType.GLASS),
                        "stardewcraft:block/farmhouse/sebastian_blue_ornament", 4, 0, 4, 12, 14, 12));
        public static final DeferredBlock<Block> SEBASTIAN_WASTEBASKET = BLOCKS.register("sebastian_wastebasket",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/sebastian_wastebasket", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 2, 0, 3, 14, 11, 13));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_SEBASTIAN_WALL = BLOCKS.register("farmhouse_sebastian_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                        .sound(SoundType.WOOD).strength(.8F), "sebastian_brick"));

        public static final DeferredBlock<Block> MARU_EQUIPMENT_PAIR = BLOCKS.register("maru_equipment_pair",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_equipment_pair", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 0, 0, 0, 15, 14, 14));
        public static final DeferredBlock<Block> MARU_SAMPLE_READER = BLOCKS.register("maru_sample_reader",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_sample_reader", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 1, 0, 3, 16, 14, 13));
        public static final DeferredBlock<Block> MARU_ROBOT_MODEL = BLOCKS.register("maru_robot_model",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_robot_model", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 1, 0, 6, 15, 16, 11));
        public static final DeferredBlock<Block> MARU_REPAIR_UNIT = BLOCKS.register("maru_repair_unit",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_repair_unit", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 1, 0, 4, 14, 13, 12));
        public static final DeferredBlock<Block> MARU_REPAIR_MANUAL = BLOCKS.register("maru_repair_manual",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_repair_manual", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 1, 0, 4, 15, 4, 14));
        public static final DeferredBlock<Block> MARU_HAND_HAMMER = BLOCKS.register("maru_hand_hammer",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_hand_hammer", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 2, 0, 2, 14, 3, 14));
        public static final DeferredBlock<Block> MARU_EARTH_PRINT = BLOCKS.register("maru_earth_print",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/maru_earth_print", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 1, 0, 15, 15, 16, 16));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_MARU_WALL = BLOCKS.register("farmhouse_maru_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.COLOR_PURPLE)
                        .sound(SoundType.WOOL).strength(.8F), "maru_stars"));

        public static final DeferredBlock<Block> HALEY_BOARD = BLOCKS.register("haley_board",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/haley_board/0", 2, 2, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 1, 0, 5, 31, 31, 14));
        public static final DeferredBlock<Block> HALEY_COMPUTER_DESK = BLOCKS.register("haley_computer_desk",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/haley_computer_desk/0", 2, 2, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 3, 0, 1, 28, 32, 15));
        public static final DeferredBlock<Block> HALEY_BOX_CAMERA = BLOCKS.register("haley_box_camera",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/haley_box_camera", 1, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.METAL, 3, 0, 2, 13, 8, 12));
        public static final DeferredBlock<Block> HALEY_HEART = BLOCKS.register("haley_heart",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/haley_heart", 1, 1, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 1, 2, 15, 15, 14, 16));
        public static final DeferredBlock<Block> HALEY_HEART_RUG = BLOCKS.register("haley_heart_rug",
                () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of()
                        .mapColor(MapColor.COLOR_PINK).sound(SoundType.WOOL).noOcclusion().instabreak(),
                        "stardewcraft:block/farmhouse/haley_heart_rug"));
        public static final DeferredBlock<Block> HALEY_ROUND_STOOL = BLOCKS.register("haley_round_stool",
                () -> new com.stardew.craft.block.utility.ChairBlock(Block.Properties.of()
                        .noOcclusion().sound(SoundType.WOOD).strength(.4F), "stardewcraft:block/farmhouse/haley_round_stool", 9.0 / 16.0));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_HALEY_COAST = BLOCKS.register("farmhouse_haley_coast",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
                        .sound(SoundType.WOOL).strength(.8F), "haley_coast"));
        public static final DeferredBlock<Block> LEAH_STACKED_CANVASES = BLOCKS.register("leah_stacked_canvases",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/leah_stacked_canvases/0", 1, 2, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 0, 0, 5.8, 16, 21, 16));
        public static final DeferredBlock<Block> SPRING_WALL_BASKET = BLOCKS.register("spring_wall_basket",
                () -> new DesertPrizeFurniture("stardewcraft:block/cinema/spring_wall_basket/unused", 1, 2, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 1, 2, 2, 15, 27, 16));
        public static final DeferredBlock<com.stardew.craft.communitycenter.block.CinemaWallPosterBlock> CINEMA_WALL_POSTER =
                BLOCKS.register("cinema_wall_poster", com.stardew.craft.communitycenter.block.CinemaWallPosterBlock::new);
        public static final DeferredBlock<com.stardew.craft.block.decor.FramedMoviePosterBlock> FRAMED_MOVIE_POSTER =
                        BLOCKS.register("framed_movie_poster", com.stardew.craft.block.decor.FramedMoviePosterBlock::new);
        public static final DeferredBlock<Block> WINTER_TREE_DECAL = BLOCKS.register("winter_tree_decal",
                () -> new DesertPrizeFurniture("stardewcraft:block/cinema/winter_tree_decal/unused", 1, 2, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 0, 1, 12.3125, 16, 31, 16));
        public static final DeferredBlock<com.stardew.craft.block.decor.CinemaHousePlantBlock> CINEMA_HOUSE_PLANT =
                BLOCKS.register("cinema_house_plant", () -> new com.stardew.craft.block.decor.CinemaHousePlantBlock(
                        Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.PLANT).sound(net.minecraft.world.level.block.SoundType.DECORATED_POT).strength(.5f).noOcclusion()));
        public static final DeferredBlock<com.stardew.craft.block.decor.SerpentStatueBlock> SERPENT_STATUE =
                BLOCKS.register("serpent_statue", com.stardew.craft.block.decor.SerpentStatueBlock::new);
        public static final DeferredBlock<Block> HARVEST_MOON_PUMPKIN = BLOCKS.register("harvest_moon_pumpkin",
                () -> new DesertPrizeFurniture("stardewcraft:block/cinema/harvest_moon_pumpkin/unused", 1, 2, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 0, 5, 8, 16, 27, 16));
        public static final DeferredBlock<Block> AUTUMN_WALL_PUMPKIN = BLOCKS.register("autumn_wall_pumpkin",
                () -> new DesertPrizeFurniture("stardewcraft:block/cinema/autumn_wall_pumpkin/unused", 1, 2, 1,
                        DesertPrizeFurniture.Mount.WALL, SoundType.WOOD, 0, 6, 9, 16, 25, 16));
        public static final DeferredBlock<Block> LONG_PALM = BLOCKS.register("long_palm", DesertPrizeFurniture.LongPalm::new);
        public static final DeferredBlock<Block> LONG_CACTUS = BLOCKS.register("long_cactus",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.DECORATED_POT)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/cinema/long_cactus/0", 1, 3, 1, DesertPrizeFurniture.Mount.FLOOR,
                        0, 0, 2, 16, 46.5, 14));
        public static final DeferredBlock<Block> STUDIO_POTTED_PALM = BLOCKS.register("studio_potted_palm",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/leah_palm_unused", 1, 3, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.WOOD, 1.5, 0, 1.5, 14.5, 47, 14.5));
        public static final DeferredBlock<Block> STUDIO_PAINT_PANS = BLOCKS.register("studio_paint_pans",
                () -> new DesertPrizeFurniture("stardewcraft:block/farmhouse/leah_paints_0", 2, 1, 1,
                        DesertPrizeFurniture.Mount.FLOOR, SoundType.DECORATED_POT, 2, 0, 5, 31, 3, 11));
        public static final DeferredBlock<Block> LEAH_STUDIO_RUG = BLOCKS.register("leah_studio_rug",
                () -> new com.stardew.craft.block.decor.CarpetDecorBlock(Block.Properties.of()
                        .mapColor(MapColor.COLOR_RED).sound(SoundType.WOOL).noOcclusion().instabreak(),
                        "stardewcraft:block/farmhouse/leah_studio_rug"));
        public static final DeferredBlock<Block> ABIGAIL_SPIRIT_TABLE = BLOCKS.register("abigail_spirit_table",
                () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                        .noOcclusion().strength(.6F).sound(SoundType.WOOD)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/farmhouse/abigail_spirit_table", 0, 0, 2, 16, 19, 15));
        public static final DeferredBlock<WallpaperBlock> FARMHOUSE_PENNY_WALL = BLOCKS.register("farmhouse_penny_wall",
                () -> new WallpaperBlock(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOL)
                        .sound(SoundType.WOOL).strength(.8F), "penny_check"));
        public static final DeferredBlock<Block> ABIGAIL_GUINEA_PIG_HUTCH = BLOCKS.register("abigail_guinea_pig_hutch",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.8F).sound(SoundType.WOOD)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/farmhouse/abigail_guinea_pig_hutch/0", 2, 2, 1, DesertPrizeFurniture.Mount.FLOOR,
                        0, 0, 1, 32, 30, 16));
        public static final DeferredBlock<Block> ABIGAIL_WALL_SWORD =
                BLOCKS.register("abigail_wall_sword", ModBlocks::createWallSword);
        public static final DeferredBlock<Block> GUILD_WALL_SWORD =
                BLOCKS.register("guild_wall_sword", ModBlocks::createWallSword);

        private static Block createWallSword() {
            return new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.METAL)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                    "stardewcraft:block/farmhouse/abigail_wall_sword/0", 1, 2, 1, DesertPrizeFurniture.Mount.WALL,
                    2, 1, 11, 14, 30, 16);
        }

        public static final DeferredBlock<Block> ELLIOTT_BOOKCASE = BLOCKS.register("elliott_bookcase",
                () -> new DesertPrizeFurniture(Block.Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "stardewcraft:block/farmhouse/elliott_bookcase/0_0", 5, 2, 1, DesertPrizeFurniture.Mount.FLOOR,
                        0, 0, 1, 80, 32, 15));
        public static final DeferredBlock<Block> FARMHOUSE_ELLIOTT_WALL = BLOCKS.register("farmhouse_elliott_wall",
                () -> new Block(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                        .sound(SoundType.WOOD).strength(1.0F)));
        public static final DeferredBlock<Block> BUTTERFLY_HUTCH = BLOCKS.register("butterfly_hutch",
                () -> new com.stardew.craft.block.decor.ButterflyHutchBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F)));
        public static final DeferredBlock<Block> BROCHURE_CABINET = BLOCKS.register("brochure_cabinet",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Large(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(1.0F, 1.5F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/brochure_cabinet/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(4, 0, 1, 44, 34, 15), Block.box(19, 34, 2, 29, 37, 7),
                                        Block.box(18, 37, 3, 29, 42, 6))));
        public static final DeferredBlock<Block> RETRO_CABINET = BLOCKS.register("retro_cabinet",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD)
                        .noOcclusion().strength(1.0F, 1.5F).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                        "bookcases/retro_cabinet/original", net.minecraft.world.phys.shapes.Shapes.or(
                                        Block.box(2, 3, 3, 30, 21, 15), Block.box(1, 21, 1, 31, 23, 16),
                                        Block.box(3, 0, 3, 6, 3, 6), Block.box(26, 0, 3, 29, 3, 6),
                                        Block.box(3, 0, 12, 6, 3, 15), Block.box(26, 0, 12, 29, 3, 15))));
        public static final DeferredBlock<Block> CHINA_CABINET = BLOCKS.register("china_cabinet",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock.Large(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F),
                        "bookcases/china_cabinet/original", net.minecraft.world.phys.shapes.Shapes.or(
                                Block.box(1, 0, 1, 47, 16, 16), Block.box(0, 16, 0, 48, 18, 16),
                                Block.box(1, 18, 5, 47, 41, 15), Block.box(0, 41, 4, 48, 45, 16))));
        public static final DeferredBlock<Block> ARTIST_BOOKCASE = BLOCKS.register("artist_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F),
                        "bookcases/artist_bookcase/original", Block.box(0, 0, 2, 32, 32, 15)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MODERN_BOOKCASE = BLOCKS.register("modern_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F),
                        "bookcases/modern_bookcase/original", net.minecraft.world.phys.shapes.Shapes.or(Block.box(2, 0, 3, 30, 20, 15), Block.box(3, 18, 2, 29, 23, 14), Block.box(6, 23, 2, 26, 26, 14), Block.box(9, 26, 2, 23, 29, 14), Block.box(12, 29, 1, 20, 32, 15))));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> DARK_BOOKCASE = BLOCKS.register("dark_bookcase",
                () -> new com.stardew.craft.block.decor.PaintedBookcaseBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(SoundType.WOOD).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F),
                        "bookcases/dark_bookcase/original", net.minecraft.world.phys.shapes.Shapes.or(Block.box(0, 0, 6, 32, 32, 16), Block.box(0, 0, 3, 4, 4, 6), Block.box(28, 0, 3, 32, 4, 6), Block.box(0, 31, 5, 32, 32, 6))));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SHORT_BOOKCASE = BLOCKS.register("short_bookcase",
                        () -> com.stardew.craft.block.decor.FestivalDisplayFurnitureBlock.shortBookcase(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> RADIO_DESK = BLOCKS.register("radio_desk",
                        () -> com.stardew.craft.block.decor.FestivalDisplayFurnitureBlock.radioDesk(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MODEL_PLANES = BLOCKS.register("model_planes",
                        () -> com.stardew.craft.block.decor.FestivalDisplayFurnitureBlock.modelPlanes(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.0F, 1.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PERIODIC_TABLE = BLOCKS.register("periodic_table",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/wall_decor/common/periodic_table"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> MICROSCOPE = BLOCKS.register("microscope",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.5F, 0.8F), "stardewcraft:decor/common/microscope"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BEAKER = BLOCKS.register("beaker",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                        .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                        .noOcclusion()
                                        .strength(0.3F, 0.3F), "stardewcraft:decor/common/beaker"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TRAIN_PHOTO = BLOCKS.register("train_photo",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/wall_decor/common/train_photo"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_PHOTO_1 = BLOCKS.register("wall_photo_1",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> GUILD_MONSTER_BOARD = BLOCKS.register("guild_monster_board",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:decor/wall_decor/common/guild_monster_board"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PAPER_CHECKLIST = BLOCKS.register("paper_checklist",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SINE_WAVE_POSTER = BLOCKS.register("sine_wave_poster",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SCATTERED_PAPERS = BLOCKS.register("scattered_papers",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.2F, 0.2F), "stardewcraft:decor/common/scattered_papers"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SEBASTIAN_POSTER_1 = BLOCKS.register("sebastian_poster_1",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SEBASTIAN_POSTER_2 = BLOCKS.register("sebastian_poster_2",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SEBASTIAN_POSTER_3 = BLOCKS.register("sebastian_poster_3",
                        () -> new com.stardew.craft.block.decor.MapDecorWallThinBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOARD_GAME = BLOCKS.register("board_game",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/common/board_game"));
        // 墙饰
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_ADVENTURER_MAP = BLOCKS.register("wall_adventurer_map",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/wall_decor/common/wall_adventurer_map"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_BUOY = BLOCKS.register("wall_buoy",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/wall_decor/common/wall_buoy"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_FISH_SIGN = BLOCKS.register("wall_fish_sign",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/wall_decor/common/wall_fish_sign"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WALL_ISLAND_MAP = BLOCKS.register("wall_island_map",
                        () -> new com.stardew.craft.block.decor.MapDecorWallStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.3F, 0.5F), "stardewcraft:decor/wall_decor/common/wall_island_map"));

        // 地面摆件
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BEAR_SKIN_RUG = BLOCKS.register("bear_skin_rug",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.DIRT)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOL)
                                        .noOcclusion()
                                        .strength(0.4F, 0.6F), "stardewcraft:decor/common/bear_skin_rug"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LEANING_SWORD = BLOCKS.register("leaning_sword",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 2.0F), "stardewcraft:decor/common/leaning_sword"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LEAH_SCULPTURE = BLOCKS.register("leah_sculpture",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(1.0F, 3.0F), "stardewcraft:decor/common/leah_sculpture"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> EASEL = BLOCKS.register("easel",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/easel", 2.7, 0, 4, 13.3, 20, 14));
        public static final DeferredBlock<Block> TELEPHONE = BLOCKS.register("telephone",
                () -> new com.stardew.craft.block.utility.TelephoneBlock(Block.Properties.of()
                        .sound(net.minecraft.world.level.block.SoundType.WOOD).strength(1.0F).noOcclusion()));
        public static final DeferredBlock<Block> LEAH_COTTAGE = BLOCKS.register("leah_cottage",
                com.stardew.craft.block.decor.LeahCottageBlock::new);
        public static final DeferredBlock<Block> HALEY_HOUSE = BLOCKS.register("haley_house",
                com.stardew.craft.block.decor.HaleyHouseBlock::new);
        public static final DeferredBlock<Block> TOWN_RED_BED = BLOCKS.register("town_red_bed",
                () -> new com.stardew.craft.block.decor.BedDecorBlock(Block.Properties.of()
                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(-1, 3600000)
                        .noLootTable(), "stardewcraft:decor/common/bed_1", false));
        public static final DeferredBlock<Block> TOWN_BRICK_HEARTH = BLOCKS.register("town_brick_hearth",
                () -> new com.stardew.craft.block.decor.BrickFireplaceBlock("stardewcraft:block/leah/cottage/body_0"));

        public static final DeferredBlock<Block> LEAH_TELEPHONE = BLOCKS.register("leah_telephone",
                () -> new com.stardew.craft.block.decor.LeahTelephoneBlock(Block.Properties.of()
                        .sound(net.minecraft.world.level.block.SoundType.STONE).strength(.5F).noOcclusion()));
        // Maru's fixed inspectable device on the ScienceHouse Buildings layer.
        public static final DeferredBlock<Block> MARU_DEVICE = BLOCKS.register("maru_device",
                () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                        .sound(net.minecraft.world.level.block.SoundType.METAL).strength(-1.0F, 3600000.0F)
                        .noLootTable().noOcclusion(), "stardewcraft:block/maru/device", 1, 0, 4, 14, 13, 12));

        // Fixed furnishings on HarveyRoom's Buildings layer.
        public static final DeferredBlock<Block> HARVEY_RECEIVER = BLOCKS.register("harvey_receiver",
                () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                        .sound(net.minecraft.world.level.block.SoundType.METAL).strength(1.5F).noOcclusion(),
                        "stardewcraft:block/harvey/receiver", 3, 0, .5, 30, 24.2, 12.5));
        public static final DeferredBlock<Block> HARVEY_PLANE_SHELF = BLOCKS.register("harvey_plane_shelf",
                () -> new com.stardew.craft.block.decor.HarveyPlaneShelfBlock(Block.Properties.of()
                        .sound(net.minecraft.world.level.block.SoundType.WOOD).strength(.6F).noOcclusion()));
        public static final DeferredBlock<Block> JAS_DOLLHOUSE = BLOCKS.register("jas_dollhouse",
                () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.8F, 1.0F),
                        "stardewcraft:decor/common/jas_dollhouse", 0, 0, 0, 32, 31, 16));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BLUE_BEAR_PLUSHIE = BLOCKS.register("blue_bear_plushie",
                        com.stardew.craft.block.decor.LargeBearBlock::new);

        // ── 图腾柱 ────────────────────────────────────────────────────────────
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TOTEM_POLE_FARM = BLOCKS.register("totem_pole_farm",
                        () -> new com.stardew.craft.block.utility.totem.TotemPoleBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(2.0F, 6.0F),
                                        com.stardew.craft.block.utility.totem.TotemType.FARM,
                                        "stardewcraft:block/utility/totem_pole_farm"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TOTEM_POLE_MOUNTAIN = BLOCKS.register("totem_pole_mountain",
                        () -> new com.stardew.craft.block.utility.totem.TotemPoleBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(2.0F, 6.0F),
                                        com.stardew.craft.block.utility.totem.TotemType.MOUNTAIN,
                                        "stardewcraft:block/utility/totem_pole_mountain"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TOTEM_POLE_BEACH = BLOCKS.register("totem_pole_beach",
                        () -> new com.stardew.craft.block.utility.totem.TotemPoleBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(2.0F, 6.0F),
                                        com.stardew.craft.block.utility.totem.TotemType.BEACH,
                                        "stardewcraft:block/utility/totem_pole_beach"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> TOTEM_POLE_DESERT = BLOCKS.register("totem_pole_desert",
                        () -> new com.stardew.craft.block.utility.totem.TotemPoleBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(2.0F, 6.0F),
                                        com.stardew.craft.block.utility.totem.TotemType.DESERT,
                                        "stardewcraft:block/utility/totem_pole_desert_warp"));

        // 黄土
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> YELLOW_DIRT = BLOCKS.register("yellow_dirt",
                        () -> new com.stardew.craft.block.nature.YellowDirtBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SAND)
                                        .sound(net.minecraft.world.level.block.SoundType.GRAVEL)
                                        .strength(0.5F)));

        public static final DeferredBlock<Block> ARTIFACT_SPOT = BLOCKS.register("artifact_spot",
                        () -> new com.stardew.craft.block.nature.SurfaceArtifactSpotBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.GRAVEL), false));
        public static final DeferredBlock<Block> SEED_SPOT = BLOCKS.register("seed_spot",
                        () -> new com.stardew.craft.block.nature.SurfaceArtifactSpotBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.GRASS), true));

        // 传送触发方块（隐形，无碰撞，不可破坏）— 替代 Interaction 实体
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> PORTAL_TRIGGER = BLOCKS.register("portal_trigger",
                        () -> new com.stardew.craft.block.portal.PortalTriggerBlock(Block.Properties.of().dynamicShape()
                                        .noCollission()
                                        .noOcclusion()
                                        .noLootTable()
                                        .strength(-1.0f, 3600000.0f)
                                        .sound(net.minecraft.world.level.block.SoundType.EMPTY)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        // 齐先生任务：隧道墙上的保险箱（地图固定方块，不注册对应物品）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> QI_TUNNEL_SAFE = BLOCKS.register("qi_tunnel_safe",
                        () -> new com.stardew.craft.block.utility.MrQiTunnelSafeBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .noLootTable()
                                        .strength(-1.0F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        // 室内装饰（自动 extension + 自动碰撞）
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> SAFE_BOX = BLOCKS.register("safe_box",
                () -> new com.stardew.craft.communitycenter.block.VaultSafeBlock(Block.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> BROKEN_SAFE_BOX = BLOCKS.register("broken_safe_box",
                () -> new com.stardew.craft.communitycenter.block.VaultSafeBlock(Block.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LOOM_MACHINE = BLOCKS.register("loom_machine",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.8F, 1.2F), "stardewcraft:block/decor/common/loom_machine"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BOILER_DECOR = BLOCKS.register("boiler_decor",
                () -> new com.stardew.craft.communitycenter.block.CommunityBoilerBlock(Block.Properties.of().mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL).strength(2.5F,6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> BROKEN_BOILER = BLOCKS.register("broken_boiler",
                () -> new com.stardew.craft.communitycenter.block.CommunityBoilerBlock(Block.Properties.of().mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL).strength(2.5F,6F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> YARN_CABINET = BLOCKS.register("yarn_cabinet",
                () -> new com.stardew.craft.communitycenter.block.YarnCabinetBlock(Block.Properties.of().strength(1.5F,3.0F).sound(SoundType.WOOD).noOcclusion()));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BROKEN_CHAIR = BLOCKS.register("broken_chair",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.4F, 0.8F), "stardewcraft:block/decor/common/broken_chair"));
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> COAL_BASKET = BLOCKS.register("coal_basket",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.0F), "stardewcraft:block/decor/common/coal_basket"));

        public static final DeferredBlock<Block> PLASTIC_LAWN_CHAIR = BLOCKS.register("plastic_lawn_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(net.minecraft.world.level.block.SoundType.BAMBOO_WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/lawn_seating/plastic_lawn_chair", 11.0 / 16.0));

        public static final DeferredBlock<Block> SIX_PACK_RINGS = BLOCKS.register("six_pack_rings",
                        () -> new com.stardew.craft.block.decor.FloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.SNOW)
                                        .sound(SoundType.BAMBOO_WOOD).noOcclusion().strength(0.1F),
                                        "stardewcraft:block/trash/six_pack_rings", 0.5, 1, 15.5, 15, 1));

        public static final DeferredBlock<Block> DISCARDED_BOTTLE = BLOCKS.register("discarded_bottle",
                        () -> new com.stardew.craft.block.decor.DiscardedBottleBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
                                        .sound(SoundType.GLASS).noOcclusion().strength(0.2F)));

        public static final DeferredBlock<Block> DECORATIVE_TRASH_CAN = BLOCKS.register("decorative_trash_can",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(SoundType.METAL).noOcclusion().strength(1.0F),
                                        "stardewcraft:block/trash/decorative_trash_can", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(2.88, 0, 2.88, 13.12, 12.8, 13.12),
                                                Block.box(2.24, 12.8, 2.24, 13.76, 14.08, 13.76),
                                                Block.box(4.8, 14.08, 7.68, 11.2, 16, 8.32)), true));

        public static final DeferredBlock<Block> ALUMINUM_CAN = BLOCKS.register("aluminum_can",
                        () -> new com.stardew.craft.block.decor.FloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(SoundType.METAL).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/trash/aluminum_can", 4.25, 4.25, 11.75, 11.75, 4));

        public static final DeferredBlock<Block> SPILLED_BEVERAGE = BLOCKS.register("spilled_beverage",
                        () -> new com.stardew.craft.block.decor.FloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(SoundType.METAL).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/trash/spilled_beverage", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(1, 0, 7, 11, 0.5, 15),
                                                Block.box(7, 0, 4, 12, 4, 9),
                                                Block.box(9, 0, 1.5, 14.5, 4, 7))));

        public static final DeferredBlock<Block> DISCARDED_WRAPPER = BLOCKS.register("discarded_wrapper",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(SoundType.WOOL).noOcclusion().strength(0.1F),
                                        "stardewcraft:block/trash/discarded_wrapper", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(4, 0, 8, 9, 0.5, 12.5),
                                                Block.box(5, 0, 5, 11, 1, 11),
                                                Block.box(8, 0, 3, 13, 1, 8))));

        public static final DeferredBlock<Block> MESSY_SHIRT = BLOCKS.register("messy_shirt",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(SoundType.WOOL).noOcclusion().strength(0.1F),
                                        "stardewcraft:block/trash/messy_shirt", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(7, 0, 0, 14, 1.05, 4),
                                                Block.box(4, 0, 2, 11, 1.05, 7),
                                                Block.box(1, 0, 6, 13, 1.05, 12),
                                                Block.box(9, 0, 9, 14, 1.05, 11),
                                                Block.box(4, 0, 12, 11, 1.05, 14))));

        public static final DeferredBlock<Block> MESSY_SHORTS = BLOCKS.register("messy_shorts",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_ORANGE)
                                        .sound(SoundType.WOOL).noOcclusion().strength(0.1F),
                                        "stardewcraft:block/trash/messy_shorts", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(3, 0, 0, 11, 1.12, 4),
                                                Block.box(1, 0, 3, 14, 1.12, 6),
                                                Block.box(0.5, 0, 5, 15.5, 1.12, 10),
                                                Block.box(3, 0, 9, 14, 1.12, 12),
                                                Block.box(5, 0, 11, 13, 1.12, 15))));

        public static final DeferredBlock<Block> PLASTIC_BAG = BLOCKS.register("plastic_bag",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_CYAN)
                                        .sound(SoundType.WOOL).noOcclusion().strength(0.1F),
                                        "stardewcraft:block/trash/plastic_bag", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(1.5, 0, 5, 13.5, 5, 11),
                                                Block.box(2.5, 5, 5.75, 13.5, 7, 10.25),
                                                Block.box(13.5, 7, 6.5, 15.5, 11, 8),
                                                Block.box(11.5, 11, 6.5, 14.5, 12, 8),
                                                Block.box(10.5, 10, 6.5, 13.5, 11, 8),
                                                Block.box(8.5, 7, 6.5, 11.5, 10, 8),
                                                Block.box(5.5, 7, 7.25, 9.5, 10, 8.75),
                                                Block.box(4.5, 10, 7.25, 7.5, 12, 8.75),
                                                Block.box(1.5, 12, 7.25, 4.5, 13, 8.75),
                                                Block.box(0.5, 11, 7.25, 5.5, 12, 8.75),
                                                Block.box(0.5, 7, 7.25, 2.5, 11, 8.75))));

        public static final DeferredBlock<Block> TIRE = BLOCKS.register("tire",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                                        .sound(SoundType.WOOL).noOcclusion().strength(0.8F),
                                        "stardewcraft:block/trash/tire", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(5, 0, 1, 11, 4, 5),
                                                Block.box(5, 0, 11, 11, 4, 15),
                                                Block.box(1, 0, 5, 5, 4, 11),
                                                Block.box(11, 0, 5, 15, 4, 11),
                                                Block.box(3, 0, 2, 5, 4, 5),
                                                Block.box(2, 0, 3, 3, 4, 5),
                                                Block.box(11, 0, 2, 13, 4, 5),
                                                Block.box(13, 0, 3, 14, 4, 5),
                                                Block.box(3, 0, 11, 5, 4, 14),
                                                Block.box(2, 0, 11, 3, 4, 13),
                                                Block.box(11, 0, 11, 13, 4, 14),
                                                Block.box(13, 0, 11, 14, 4, 13),
                                                Block.box(5, 0, 5, 6, 4, 6),
                                                Block.box(10, 0, 5, 11, 4, 6),
                                                Block.box(5, 0, 10, 6, 4, 11),
                                                Block.box(10, 0, 10, 11, 4, 11)), true));

        public static final DeferredBlock<Block> BURIED_TIRE = BLOCKS.register("buried_tire",
                        () -> new com.stardew.craft.block.decor.PaintedFloorClutterBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                                        .sound(SoundType.WOOL).noOcclusion().strength(0.8F),
                                        "stardewcraft:block/trash/buried_tire", net.minecraft.world.phys.shapes.Shapes.or(
                                                Block.box(1, 0, 6, 5, 3, 10),
                                                Block.box(11, 0, 6, 15, 3, 10),
                                                Block.box(5, 2, 6, 6, 3, 10),
                                                Block.box(10, 2, 6, 11, 3, 10),
                                                Block.box(2, 3, 6, 14, 5, 10),
                                                Block.box(3, 5, 6, 13, 6, 10),
                                                Block.box(5, 6, 6, 11, 7, 10)), true));

        public static final DeferredBlock<Block> BROKEN_TELEVISION = BLOCKS.register("broken_television",
                        () -> new com.stardew.craft.block.decor.BrokenTelevisionBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY)
                                        .sound(SoundType.METAL).noOcclusion().strength(0.8F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> TRASH_CATALOGUE = BLOCKS.register("trash_catalogue",
                        () -> new com.stardew.craft.block.decor.FurnitureCatalogueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().strength(0.4F),
                                        "stardewcraft:block/lawn_seating/catalogue", com.stardew.craft.core.ModTags.Items.TRASH_CATALOGUE));

        public static final DeferredBlock<Block> RETRO_CHAIR = BLOCKS.register("retro_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/decor/breakfast_chair", 11.5 / 16.0));

        public static final DeferredBlock<Block> RETRO_STOOL = BLOCKS.register("retro_stool",
                        () -> new com.stardew.craft.block.utility.DyeableChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:decor/common/stool", 9.0 / 16.0, com.stardew.craft.item.UpholsteredSeatItem.BURNT_ORANGE));

        public static final DeferredBlock<Block> RETRO_CATALOGUE = BLOCKS.register("retro_catalogue",
                        () -> new com.stardew.craft.block.decor.FurnitureCatalogueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.4F),
                                        "stardewcraft:block/retro_seating/catalogue", com.stardew.craft.core.ModTags.Items.RETRO_CATALOGUE));

        public static final DeferredBlock<Block> JUNIMO_CHAIR = BLOCKS.register("junimo_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/decor/country_chair", 11.0 / 16.0));

        public static final DeferredBlock<Block> JUNIMO_STOOL = BLOCKS.register("junimo_stool",
                        () -> new com.stardew.craft.block.utility.DyeableChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:decor/common/stool", 9.0 / 16.0));

        public static final DeferredBlock<Block> JUNIMO_CATALOGUE = BLOCKS.register("junimo_catalogue",
                        () -> new com.stardew.craft.block.decor.FurnitureCatalogueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.4F),
                                        "stardewcraft:block/junimo_seating/catalogue", com.stardew.craft.core.ModTags.Items.JUNIMO_CATALOGUE));

        public static final DeferredBlock<Block> WIZARD_CHAIR = BLOCKS.register("wizard_chair",
                        () -> new com.stardew.craft.block.utility.UpholsteredChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/decor/carved_dining_chair", 10.5 / 16.0));

        public static final DeferredBlock<Block> WIZARD_STOOL = BLOCKS.register("wizard_stool",
                        () -> new com.stardew.craft.block.utility.DyeableChairBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.2F),
                                        "stardewcraft:block/witch_hut/potion_table/stool", 9.0 / 16.0));

        public static final DeferredBlock<Block> WIZARD_CATALOGUE = BLOCKS.register("wizard_catalogue",
                        () -> new com.stardew.craft.block.decor.WizardCatalogueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(0.4F)));

        public static final DeferredBlock<Block> JOJA_CATALOGUE = BLOCKS.register("joja_catalogue",
                        () -> new com.stardew.craft.block.decor.FurnitureCatalogueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLUE)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().strength(.4F),
                                        "stardewcraft:block/joja_catalogue", com.stardew.craft.core.ModTags.Items.JOJA_CATALOGUE));

        // 家具目录 (SDV Furniture Catalogue)
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> FURNITURE_CATALOGUE = BLOCKS.register("furniture_catalogue",
                        () -> new com.stardew.craft.block.decor.FurnitureCatalogueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(1.0F, 2.0F)));

        public static final DeferredBlock<Block> WALL_CALENDAR = BLOCKS.register("wall_calendar",
                        () -> new com.stardew.craft.block.decor.WallCalendarBlock(Block.Properties.of()
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion().strength(0.4F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        // 公告栏 (SDV Bulletin Board)
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> BULLETIN_BOARD = BLOCKS.register("bulletin_board",
                        () -> new com.stardew.craft.block.decor.BulletinBoardBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable(),
                                        "stardewcraft:block/decor/bulletin_board"));

        // 社区中心献祭卷轴 (SDV Junimo Note)
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JUNIMO_NOTE = BLOCKS.register("junimo_note",
                        () -> new com.stardew.craft.communitycenter.block.JunimoNoteBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.GOLD)
                                        .sound(net.minecraft.world.level.block.SoundType.GLASS)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()));

        public static final DeferredBlock<Block> COMMUNITY_REWARDS_CHEST = BLOCKS.register("community_rewards_chest",
                () -> new com.stardew.craft.communitycenter.block.CommunityRewardsChestBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(0.6F, 2.0F).sound(SoundType.WOOL).noOcclusion()));
        public static final DeferredBlock<Block> COMMUNITY_BULLETIN_BOARD = BLOCKS.register("community_bulletin_board",
                () -> new com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD).sound(net.minecraft.world.level.block.SoundType.WOOD)
                        .noOcclusion().strength(0.8F, 3.0F)));

        /** 社区中心重置：废弃态陈设（cc_floor_book） */
        public static final DeferredBlock<Block> CC_FLOOR_BOOK = BLOCKS.register("cc_floor_book",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_floor_book"));
        /** 社区中心重置：废弃态陈设（cc_floor_pad） */
        public static final DeferredBlock<Block> CC_FLOOR_PAD = BLOCKS.register("cc_floor_pad",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_floor_pad"));
        /** 社区中心重置：废弃态陈设（cc_floor_sheet） */
        public static final DeferredBlock<Block> CC_FLOOR_SHEET = BLOCKS.register("cc_floor_sheet",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_floor_sheet"));
        /** 社区中心重置：废弃态陈设（cc_empty_bookshelf） */
        public static final DeferredBlock<Block> CC_EMPTY_BOOKSHELF = BLOCKS.register("cc_empty_bookshelf",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_empty_bookshelf"));
        /** 社区中心重置：废弃态陈设（cc_boarded_window） */
        public static final DeferredBlock<Block> CC_BOARDED_WINDOW = BLOCKS.register("cc_boarded_window",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_boarded_window"));
        /** 社区中心重置：废弃态陈设（cc_broken_table） */
        public static final DeferredBlock<Block> CC_BROKEN_TABLE = BLOCKS.register("cc_broken_table",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_broken_table"));
        /** 社区中心重置：废弃态陈设（cc_floor_planks） */
        public static final DeferredBlock<Block> CC_FLOOR_PLANKS = BLOCKS.register("cc_floor_planks",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_floor_planks"));
        /** 社区中心重置：废弃态陈设（cc_wall_photo） */
        public static final DeferredBlock<Block> CC_WALL_PHOTO = BLOCKS.register("cc_wall_photo",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_wall_photo"));
        /** 社区中心重置：废弃态陈设（cc_round_vent） */
        public static final DeferredBlock<Block> CC_ROUND_VENT = BLOCKS.register("cc_round_vent",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_round_vent"));
        public static final DeferredBlock<Block> CC_FILING_CABINET = BLOCKS.register("cc_filing_cabinet",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_filing_cabinet"));
        public static final DeferredBlock<Block> CC_FILING_CABINET_NOTES = BLOCKS.register("cc_filing_cabinet_notes",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_filing_cabinet_notes"));
        public static final DeferredBlock<Block> CC_OFFICE_DESK = BLOCKS.register("cc_office_desk",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_office_desk"));
        public static final DeferredBlock<Block> CC_OFFICE_CHAIR = BLOCKS.register("cc_office_chair",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_office_chair"));
        public static final DeferredBlock<Block> CC_SHIP_PAINTING = BLOCKS.register("cc_ship_painting",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_ship_painting"));
        public static final DeferredBlock<Block> CC_COAL_BIN = BLOCKS.register("cc_coal_bin",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_coal_bin"));
        public static final DeferredBlock<Block> CC_SHIP_ANCHOR = BLOCKS.register("cc_ship_anchor",
                        () -> new com.stardew.craft.block.decor.PaintedWallHangingBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_ship_anchor", 0, 3, 11, 16, 28));
        public static final DeferredBlock<Block> SODA_MACHINE = BLOCKS.register("soda_machine",
                        () -> new com.stardew.craft.block.utility.SodaMachineBlock(Block.Properties.of()
                                        .mapColor(MapColor.COLOR_BLUE).sound(SoundType.METAL)
                                        .noOcclusion().strength(1.5F, 3.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        public static final DeferredBlock<Block> STARDEW_HERO_TROPHY = BLOCKS.register("stardew_hero_trophy",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.GOLD)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion().strength(0.6F, 1.2F),
                                        "stardewcraft:decor/community_center/stardew_hero_trophy"));
        public static final DeferredBlock<Block> CC_TYPEWRITER = BLOCKS.register("cc_typewriter",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_typewriter"));
        public static final DeferredBlock<Block> CC_JAR_CABINET = BLOCKS.register("cc_jar_cabinet",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_jar_cabinet"));
        public static final DeferredBlock<Block> CC_SPOOL_SHELF = BLOCKS.register("cc_spool_shelf",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_spool_shelf"));
        public static final DeferredBlock<Block> CC_SPINNING_WHEEL = BLOCKS.register("cc_spinning_wheel",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_spinning_wheel"));
        public static final DeferredBlock<Block> CC_OPEN_SHELF = BLOCKS.register("cc_open_shelf",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_open_shelf"));
        public static final DeferredBlock<Block> CC_SMALL_PAINTING = BLOCKS.register("cc_small_painting",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_small_painting"));
        public static final DeferredBlock<Block> CC_STOVE = BLOCKS.register("cc_stove",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_stove"));
        public static final DeferredBlock<Block> CC_HUTCH = BLOCKS.register("cc_hutch",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_hutch"));
        public static final DeferredBlock<Block> CC_INDOOR_TRASH_BIN = BLOCKS.register("cc_indoor_trash_bin",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_indoor_trash_bin"));
        public static final DeferredBlock<Block> CC_PIPE_THICK_STRAIGHT = BLOCKS.register("cc_pipe_thick_straight",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thick_straight"));
        public static final DeferredBlock<Block> CC_PIPE_THICK_CAP = BLOCKS.register("cc_pipe_thick_cap",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thick_cap"));
        public static final DeferredBlock<Block> CC_PIPE_THICK_FLANGE = BLOCKS.register("cc_pipe_thick_flange",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thick_flange"));
        public static final DeferredBlock<Block> CC_PIPE_THICK_GAUGE = BLOCKS.register("cc_pipe_thick_gauge",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thick_gauge"));
        public static final DeferredBlock<Block> CC_PIPE_THICK_BRANCH = BLOCKS.register("cc_pipe_thick_branch",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thick_branch"));
        public static final DeferredBlock<Block> CC_PIPE_THIN_STRAIGHT = BLOCKS.register("cc_pipe_thin_straight",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thin_straight"));
        public static final DeferredBlock<Block> CC_PIPE_THIN_ELBOW = BLOCKS.register("cc_pipe_thin_elbow",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thin_elbow"));
        public static final DeferredBlock<Block> CC_PIPE_THIN_RISER = BLOCKS.register("cc_pipe_thin_riser",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thin_riser"));
        public static final DeferredBlock<Block> CC_PIPE_THIN_TEE = BLOCKS.register("cc_pipe_thin_tee",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thin_tee"));
        public static final DeferredBlock<Block> CC_PIPE_THIN_VALVE = BLOCKS.register("cc_pipe_thin_valve",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thin_valve"));
        public static final DeferredBlock<Block> CC_PIPE_THIN_VERTICAL = BLOCKS.register("cc_pipe_thin_vertical",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                                        .noOcclusion()
                                        .strength(0.6F, 1.2F), "stardewcraft:decor/community_center/cc_pipe_thin_vertical"));
        public static final DeferredBlock<Block> COMMUNITY_FIREPLACE = BLOCKS.register("community_fireplace",
                () -> new com.stardew.craft.communitycenter.block.CommunityFireplaceBlock(Block.Properties.of()
                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_RED)
                        .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(1.5F, 6.0F)));

        // 社区中心星盘 (Star Plaque)
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STAR_PLAQUE = BLOCKS.register("star_plaque",
                        () -> new com.stardew.craft.communitycenter.block.StarPlaqueBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(-1.0F, 3600000.0F)
                                        .noLootTable()));

        // ── 加工台 (Workbenches) ──────────────────────────────────────────
        public static final DeferredBlock<Block> TEMPLATE_WORKBENCH = BLOCKS.register("template_workbench",
                        () -> new com.stardew.craft.block.utility.TemplateWorkbenchBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> WOOD_WORKBENCH = BLOCKS.register("wood_workbench",
                        () -> new com.stardew.craft.block.utility.WoodWorkbenchBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(2.5F, 3.0F)));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STONE_WORKBENCH = BLOCKS.register("stone_workbench",
                        () -> new com.stardew.craft.block.utility.StoneWorkbenchBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(3.5F, 3.0F)));

        // ── 祝尼魔温室符文 (Junimo Greenhouse Rune) ──────────────────────────
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> JUNIMO_GREENHOUSE_RUNE = BLOCKS.register("junimo_greenhouse_rune",
                        () -> new com.stardew.craft.block.utility.JunimoGreenhouseRuneBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.EMERALD)
                                        .sound(net.minecraft.world.level.block.SoundType.AMETHYST)
                                        .noOcclusion().noLootTable()
                                        .strength(-1.0F, 3600000.0F)
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                                        .lightLevel(state -> 7)));

        // ── 装饰：农场常用 (Farm Common Decor) ──────────────────────────
        @SuppressWarnings("null")
        public static final DeferredBlock<Block> STANDING_HOE = BLOCKS.register("standing_hoe",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                                        .sound(net.minecraft.world.level.block.SoundType.WOOD)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/standing_hoe"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> EMPTY_TERRACOTTA_POT = BLOCKS.register("empty_terracotta_pot",
                        () -> new com.stardew.craft.gingerisland.FieldSpecimenPot(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN)
                                        .sound(net.minecraft.world.level.block.SoundType.DECORATED_POT)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/empty_terracotta_pot"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> RESERVOIR = BLOCKS.register("reservoir",
                        () -> new com.stardew.craft.block.decor.ReservoirBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.STONE)
                                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                                        .noOcclusion()
                                        .strength(1.5F, 3.0F), "stardewcraft:decor/common/reservoir"));

        @SuppressWarnings("null")
        public static final DeferredBlock<Block> LONG_POTTED_PLANT = BLOCKS.register("long_potted_plant",
                        () -> new com.stardew.craft.block.decor.MapDecorStaticBlock(Block.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .sound(net.minecraft.world.level.block.SoundType.AZALEA)
                                        .noOcclusion()
                                        .strength(0.5F, 1.0F), "stardewcraft:decor/common/long_potted_plant"));

        }
