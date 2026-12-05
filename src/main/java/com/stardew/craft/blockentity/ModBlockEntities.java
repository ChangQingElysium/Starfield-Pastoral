package com.stardew.craft.blockentity;

import com.stardew.craft.communitycenter.block.CinemaPosterBlock;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.TownMailboxBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
	private ModBlockEntities() {
	}

	@SuppressWarnings("null")
	public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
			DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, StardewCraft.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BirdHouseVisitor>> BIRD_HOUSE =
            BLOCK_ENTITIES.register("bird_house", () -> BlockEntityType.Builder.of(BirdHouseVisitor::new, ModBlocks.BIRD_HOUSE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.block.decor.ButterflyHutchBlock.Flight>> BUTTERFLY_HUTCH =
            BLOCK_ENTITIES.register("butterfly_hutch", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.block.decor.ButterflyHutchBlock.Flight::new, ModBlocks.BUTTERFLY_HUTCH.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.CinemaProjectorBlock.Reel>> CINEMA_PROJECTOR_REEL =
            BLOCK_ENTITIES.register("cinema_projector_reel", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.communitycenter.block.CinemaProjectorBlock.Reel::new, ModBlocks.CINEMA_PROJECTOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.block.decor.FrogTerrariumBlock.Residents>> TERRARIUM_RESIDENTS =
            BLOCK_ENTITIES.register("terrarium_residents", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.block.decor.FrogTerrariumBlock.Residents::new, ModBlocks.SEBASTIAN_FROG_TERRARIUM.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.gingerisland.QiRoomFixtures.Display>> QI_ROOM_FIXTURE =
            BLOCK_ENTITIES.register("qi_room_fixture", () -> BlockEntityType.Builder.of(com.stardew.craft.gingerisland.QiRoomFixtures.Display::new,
                    ModBlocks.QI_WALNUT_DOOR.get(), ModBlocks.QI_GEM_SHOP.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalCaveBlockEntity>> CRYSTAL_CAVE =
            BLOCK_ENTITIES.register("crystal_cave", () -> BlockEntityType.Builder.of(CrystalCaveBlockEntity::new,
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_crystal_cave_statue")).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.gingerisland.EastTentParcel.Parcel>> EAST_TENT_PARCEL =
            BLOCK_ENTITIES.register("east_tent_parcel", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.gingerisland.EastTentParcel.Parcel::new, ModBlocks.EAST_TENT_PARCEL.get(), ModBlocks.GUILD_BOOK_PARCEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.gingerisland.VolcanoTreasureBlock.Treasure>> VOLCANO_TREASURE =
            BLOCK_ENTITIES.register("volcano_treasure", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.gingerisland.VolcanoTreasureBlock.Treasure::new, ModBlocks.VOLCANO_TREASURE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.gingerisland.WildGingerBlock.Plant>> WILD_GINGER =
            BLOCK_ENTITIES.register("ginger_island_wild_ginger", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.gingerisland.WildGingerBlock.Plant::new, ModBlocks.WILD_GINGER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.gingerisland.IslandTraderBlock.Merchant>> ISLAND_TRADER =
            BLOCK_ENTITIES.register("island_trader", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.gingerisland.IslandTraderBlock.Merchant::new, ModBlocks.ISLAND_TRADER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.gingerisland.VolcanoMerchantBlock.Merchant>> VOLCANO_MERCHANT =
            BLOCK_ENTITIES.register("volcano_merchant", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.gingerisland.VolcanoMerchantBlock.Merchant::new, ModBlocks.VOLCANO_MERCHANT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MusicCrystalBlockEntity>> MUSIC_CRYSTAL =
            BLOCK_ENTITIES.register("music_crystal", () -> BlockEntityType.Builder.of(MusicCrystalBlockEntity::new,
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_music_crystal")).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JojaShelfBlockEntity>> JOJA_SHELF =
        BLOCK_ENTITIES.register("joja_shelf", () -> BlockEntityType.Builder.of(JojaShelfBlockEntity::new, ModBlocks.SUPERMARKET_SHELF_1.get(), ModBlocks.SUPERMARKET_SHELF_2.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WoodSignBlockEntity>> WOOD_SIGN =
            BLOCK_ENTITIES.register("wood_sign", () -> BlockEntityType.Builder.of(WoodSignBlockEntity::new,
                    ModBlocks.WOOD_SIGN.get(), ModBlocks.WOOD_WALL_SIGN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SkullLobbyLightBlockEntity>> SKULL_LOBBY_LIGHT =
            BLOCK_ENTITIES.register("skull_lobby_light", () -> BlockEntityType.Builder.of(SkullLobbyLightBlockEntity::new,
                    ModBlocks.SKULL_SHRINE_WALL.get(), ModBlocks.SKULL_SHRINE_ALTAR.get(), ModBlocks.SKULL_WALL_BRAZIER.get(),
                    ModBlocks.MINE_CHALLENGE_SHRINE.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MineLampBlockEntity>> MINE_LAMP =
            BLOCK_ENTITIES.register("mine_lamp", () -> BlockEntityType.Builder.of(MineLampBlockEntity::new, ModBlocks.MINE_LAMP.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TapperBlockEntity>> TAPPER =
			BLOCK_ENTITIES.register("tapper", () -> BlockEntityType.Builder.of(TapperBlockEntity::new, ModBlocks.TAPPER.get(),
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_heavy_tapper")).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WildWeedsBlockEntity>> WILD_WEEDS =
			BLOCK_ENTITIES.register("wild_weeds", () -> BlockEntityType.Builder.of(WildWeedsBlockEntity::new, ModBlocks.WILD_WEEDS.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FruitTreeBlockEntity>> FRUIT_TREE =
			BLOCK_ENTITIES.register("fruit_tree", () -> BlockEntityType.Builder.of(FruitTreeBlockEntity::new,
					ModBlocks.CHERRY_TREE.get(),
					ModBlocks.APRICOT_TREE.get(),
					ModBlocks.ORANGE_TREE.get(),
					ModBlocks.PEACH_TREE.get(),
					ModBlocks.POMEGRANATE_TREE.get(),
					ModBlocks.APPLE_TREE.get(),
					ModBlocks.BANANA_TREE.get(),
					ModBlocks.MANGO_TREE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NewTreePartBlockEntity>> NEW_TREE_PART =
			BLOCK_ENTITIES.register("new_tree_part", () -> BlockEntityType.Builder.of(NewTreePartBlockEntity::new,
					ModBlocks.OAK_ROOT.get(), ModBlocks.OAK_LOG.get(), ModBlocks.OAK_BRANCH.get(),
					ModBlocks.MAPLE_ROOT.get(), ModBlocks.MAPLE_LOG.get(), ModBlocks.MAPLE_BRANCH.get(),
					ModBlocks.PINE_ROOT.get(), ModBlocks.PINE_LOG.get(), ModBlocks.PINE_BRANCH.get(),
					ModBlocks.MAHOGANY_ROOT.get(), ModBlocks.MAHOGANY_LOG.get(), ModBlocks.MAHOGANY_BRANCH.get(),
					ModBlocks.MUSHROOM_TREE_ROOT.get(), ModBlocks.MUSHROOM_TREE_STEM.get(),
                    ModBlocks.GREEN_RAIN_TREE_10_ROOT.get(), ModBlocks.GREEN_RAIN_TREE_10_LOG.get(),
                    ModBlocks.GREEN_RAIN_TREE_11_ROOT.get(), ModBlocks.GREEN_RAIN_TREE_11_LOG.get(),
                    ModBlocks.GREEN_RAIN_TREE_12_ROOT.get(),
					ModBlocks.MYSTIC_TREE_ROOT.get(), ModBlocks.MYSTIC_TREE_LOG.get(), ModBlocks.MYSTIC_TREE_BRANCH.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MushroomBoxBlockEntity>> MUSHROOM_BOX =
			BLOCK_ENTITIES.register("mushroom_box", () -> BlockEntityType.Builder.of(MushroomBoxBlockEntity::new, ModBlocks.MUSHROOM_BOX.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GardenPotBlockEntity>> GARDEN_POT =
			BLOCK_ENTITIES.register("garden_pot", () -> BlockEntityType.Builder.of(GardenPotBlockEntity::new, ModBlocks.GARDEN_POT.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KegBlockEntity>> KEG =
			BLOCK_ENTITIES.register("keg", () -> BlockEntityType.Builder.of(KegBlockEntity::new, ModBlocks.KEG.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PreservesJarBlockEntity>> PRESERVES_JAR =
			BLOCK_ENTITIES.register("preserves_jar", () -> BlockEntityType.Builder.of(PreservesJarBlockEntity::new, ModBlocks.PRESERVES_JAR.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DehydratorBlockEntity>> DEHYDRATOR =
			BLOCK_ENTITIES.register("dehydrator", () -> BlockEntityType.Builder.of(DehydratorBlockEntity::new, ModBlocks.DEHYDRATOR.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BaitMakerBlockEntity>> BAIT_MAKER =
			BLOCK_ENTITIES.register("bait_maker", () -> BlockEntityType.Builder.of(BaitMakerBlockEntity::new, ModBlocks.BAIT_MAKER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FishSmokerBlockEntity>> FISH_SMOKER =
			BLOCK_ENTITIES.register("fish_smoker", () -> BlockEntityType.Builder.of(FishSmokerBlockEntity::new, ModBlocks.FISH_SMOKER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReclamationMachineBlockEntity>> DECONSTRUCTOR =
            BLOCK_ENTITIES.register("deconstructor", () -> BlockEntityType.Builder.of(ReclamationMachineBlockEntity::new, ModBlocks.DECONSTRUCTOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReclamationMachineBlockEntity>> WOOD_CHIPPER =
            BLOCK_ENTITIES.register("wood_chipper", () -> BlockEntityType.Builder.of(ReclamationMachineBlockEntity::new, ModBlocks.WOOD_CHIPPER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RecyclingMachineBlockEntity>> RECYCLING_MACHINE =
			BLOCK_ENTITIES.register("recycling_machine", () -> BlockEntityType.Builder.of(RecyclingMachineBlockEntity::new, ModBlocks.RECYCLING_MACHINE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalariumBlockEntity>> CRYSTALARIUM =
			BLOCK_ENTITIES.register("crystalarium", () -> BlockEntityType.Builder.of(CrystalariumBlockEntity::new, ModBlocks.CRYSTALARIUM.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeedMakerBlockEntity>> SEED_MAKER =
			BLOCK_ENTITIES.register("seed_maker", () -> BlockEntityType.Builder.of(SeedMakerBlockEntity::new, ModBlocks.SEED_MAKER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FurnaceBlockEntity>> FURNACE =
			BLOCK_ENTITIES.register("furnace", () -> BlockEntityType.Builder.of(FurnaceBlockEntity::new, ModBlocks.FURNACE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeavyFurnaceBlockEntity>> HEAVY_FURNACE =
			BLOCK_ENTITIES.register("heavy_furnace", () -> BlockEntityType.Builder.of(HeavyFurnaceBlockEntity::new, ModBlocks.HEAVY_FURNACE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnvilBlockEntity>> ANVIL =
			BLOCK_ENTITIES.register("anvil_mastery", () -> BlockEntityType.Builder.of(AnvilBlockEntity::new, ModBlocks.ANVIL_MASTERY.get()).build(null));

	public static BlockEntityType<AnvilBlockEntity> anvil() {
		return ANVIL.get();
	}

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CharcoalKilnBlockEntity>> CHARCOAL_KILN =
			BLOCK_ENTITIES.register("charcoal_kiln", () -> BlockEntityType.Builder.of(CharcoalKilnBlockEntity::new, ModBlocks.CHARCOAL_KILN.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LightningRodBlockEntity>> LIGHTNING_ROD =
			BLOCK_ENTITIES.register("lightning_rod", () -> BlockEntityType.Builder.of(LightningRodBlockEntity::new, ModBlocks.LIGHTNING_ROD.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL =
			BLOCK_ENTITIES.register("solar_panel", () -> BlockEntityType.Builder.of(SolarPanelBlockEntity::new, ModBlocks.SOLAR_PANEL.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeodeCrusherBlockEntity>> GEODE_CRUSHER =
			BLOCK_ENTITIES.register("geode_crusher", () -> BlockEntityType.Builder.of(GeodeCrusherBlockEntity::new, ModBlocks.GEODE_CRUSHER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoffeeMakerBlockEntity>> COFFEE_MAKER =
			BLOCK_ENTITIES.register("coffee_maker", () -> BlockEntityType.Builder.of(CoffeeMakerBlockEntity::new, ModBlocks.COFFEE_MAKER.get(), ModBlocks.SODA_MACHINE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DailyStatueBlockEntity>> DAILY_STATUE =
			BLOCK_ENTITIES.register("daily_statue", () -> BlockEntityType.Builder.of(
					DailyStatueBlockEntity::new,
					ModBlocks.STATUE_OF_ENDLESS_FORTUNE.get(),
					ModBlocks.STATUE_OF_PERFECTION.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoneMillBlockEntity>> BONE_MILL =
			BLOCK_ENTITIES.register("bone_mill", () -> BlockEntityType.Builder.of(BoneMillBlockEntity::new, ModBlocks.BONE_MILL.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CaskBlockEntity>> CASK =
			BLOCK_ENTITIES.register("cask", () -> BlockEntityType.Builder.of(CaskBlockEntity::new, ModBlocks.CASK.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CheesePressBlockEntity>> CHEESE_PRESS =
			BLOCK_ENTITIES.register("cheese_press", () -> BlockEntityType.Builder.of(CheesePressBlockEntity::new, ModBlocks.CHEESE_PRESS.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MayonnaiseMachineBlockEntity>> MAYONNAISE_MACHINE =
			BLOCK_ENTITIES.register("mayonnaise_machine", () -> BlockEntityType.Builder.of(MayonnaiseMachineBlockEntity::new, ModBlocks.MAYONNAISE_MACHINE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IncubatorBlockEntity>> INCUBATOR =
			BLOCK_ENTITIES.register("incubator", () -> BlockEntityType.Builder.of(IncubatorBlockEntity::new, ModBlocks.INCUBATOR.get(),
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_ostrich_incubator_empty")).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OilMakerBlockEntity>> OIL_MAKER =
			BLOCK_ENTITIES.register("oil_maker", () -> BlockEntityType.Builder.of(OilMakerBlockEntity::new, ModBlocks.OIL_MAKER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoomBlockEntity>> LOOM =
			BLOCK_ENTITIES.register("loom", () -> BlockEntityType.Builder.of(LoomBlockEntity::new, ModBlocks.LOOM.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BeeHouseBlockEntity>> BEE_HOUSE =
			BLOCK_ENTITIES.register("bee_house", () -> BlockEntityType.Builder.of(BeeHouseBlockEntity::new, ModBlocks.BEE_HOUSE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrabPotBlockEntity>> CRAB_POT =
			BLOCK_ENTITIES.register("crab_pot", () -> BlockEntityType.Builder.of(CrabPotBlockEntity::new, ModBlocks.CRAB_POT.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterLanternBlockEntity>> WATER_LANTERN =
			BLOCK_ENTITIES.register("water_lantern", () -> BlockEntityType.Builder.of(WaterLanternBlockEntity::new, ModBlocks.WATER_LANTERN.get(), ModBlocks.NIGHT_MARKET_FLOATING_LAMP.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WillyBoatBlockEntity>> WILLY_BOAT =
            BLOCK_ENTITIES.register("willy_boat", () -> BlockEntityType.Builder.of(WillyBoatBlockEntity::new,
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_willy_boat")).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BananaShrineBlockEntity>> BANANA_SHRINE =
            BLOCK_ENTITIES.register("banana_shrine", () -> BlockEntityType.Builder.of(BananaShrineBlockEntity::new,
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_banana_altar_assembly")).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GingerIslandGemPedestalBlockEntity>> GINGER_GEM_PEDESTAL =
            BLOCK_ENTITIES.register("ginger_gem_pedestal", () -> BlockEntityType.Builder.of(GingerIslandGemPedestalBlockEntity::new,
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_gem_pedestal")).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlaygroundBlockEntity>> PLAYGROUND =
            BLOCK_ENTITIES.register("playground", () -> BlockEntityType.Builder.of(PlaygroundBlockEntity::new,
                    ModBlocks.PLAYGROUND_SLIDE.get(), ModBlocks.CLIMBING_FRAME.get(), ModBlocks.BIRD_SPRING_RIDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BooksellerDecorBlockEntity>> BOOKSELLER_DECOR =
            BLOCK_ENTITIES.register("bookseller_decor", () -> BlockEntityType.Builder.of(BooksellerDecorBlockEntity::new,
                    ModBlocks.BOOKSELLER_STALL.get(), ModBlocks.BOOKSELLER_BALLOON.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EmilyPerchBlockEntity>> EMILY_PERCH =
            BLOCK_ENTITIES.register("emily_perch", () -> BlockEntityType.Builder.of(EmilyPerchBlockEntity::new,
                    ModBlocks.EMILY_PARROT_PERCH.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SebastianComputerBlockEntity>> SEBASTIAN_COMPUTER =
            BLOCK_ENTITIES.register("sebastian_computer", () -> BlockEntityType.Builder.of(SebastianComputerBlockEntity::new,
                    ModBlocks.SEBASTIAN_COMPUTER.get()).build(null));

    @SuppressWarnings("null")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlacksmithVentilatorBlockEntity>> BLACKSMITH_VENTILATOR =
            BLOCK_ENTITIES.register("blacksmith_ventilator", () -> BlockEntityType.Builder.of(BlacksmithVentilatorBlockEntity::new,
                    ModBlocks.BLACKSMITH_VENTILATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.CommunityCenterClockBlock.Movement>> COMMUNITY_CENTER_CLOCK =
            BLOCK_ENTITIES.register("community_center_clock", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.communitycenter.block.CommunityCenterClockBlock.Movement::new, ModBlocks.COMMUNITY_CENTER_CLOCK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CinemaPosterBlock.Display>> CINEMA_POSTER =
            BLOCK_ENTITIES.register("cinema_poster", () -> BlockEntityType.Builder.of(CinemaPosterBlock.Display::new, ModBlocks.CINEMA_POSTER_CASE.get(), ModBlocks.CINEMA_WALL_POSTER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JojaBillboardBlockEntity>> JOJA_BILLBOARD =
            BLOCK_ENTITIES.register("joja_billboard", () -> BlockEntityType.Builder.of(JojaBillboardBlockEntity::new,
                    ModBlocks.JOJA_BILLBOARD.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IceCreamStandBlockEntity>> ICE_CREAM_STAND =
            BLOCK_ENTITIES.register("ice_cream_stand", () -> BlockEntityType.Builder.of(IceCreamStandBlockEntity::new,
                    ModBlocks.ICE_CREAM_STAND.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlazaDisplayBlockEntity>> PLAZA_DISPLAY =
            BLOCK_ENTITIES.register("plaza_display", () -> BlockEntityType.Builder.of(PlazaDisplayBlockEntity::new,
                    ModBlocks.PLAZA_DISPLAY.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParkedVehicleBlockEntity>> PARKED_VEHICLE =
            BLOCK_ENTITIES.register("parked_vehicle", () -> BlockEntityType.Builder.of(ParkedVehicleBlockEntity::new,
                    ModBlocks.BUS.get(), ModBlocks.MAYOR_PICKUP.get(), ModBlocks.JOJA_TRUCK.get(), ModBlocks.CINEMA_SEDAN.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DoubleSwingBlockEntity>> DOUBLE_SWING =
            BLOCK_ENTITIES.register("double_swing", () -> BlockEntityType.Builder.of(DoubleSwingBlockEntity::new,
                    ModBlocks.DOUBLE_SWING.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.festival.desert.DesertCactusBlock.Plant>> DESERT_CACTUS =
            BLOCK_ENTITIES.register("desert_cactus", () -> BlockEntityType.Builder.of(com.stardew.craft.festival.desert.DesertCactusBlock.Plant::new,
                    ModBlocks.DESERT_CACTUS.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.block.decor.FestoonPostBlock.Anchor>> DESERT_FESTOON_POST =
			BLOCK_ENTITIES.register("desert_festoon_post", () -> BlockEntityType.Builder.of(com.stardew.craft.block.decor.FestoonPostBlock.Anchor::new,
					ModBlocks.DESERT_FESTOON_POST.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParkFountainBlockEntity>> PARK_FOUNTAIN =
			BLOCK_ENTITIES.register("park_fountain", () -> BlockEntityType.Builder.of(ParkFountainBlockEntity::new,
					ModBlocks.PARK_FOUNTAIN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SupplyCrateBlockEntity>> SUPPLY_CRATE =
            BLOCK_ENTITIES.register("supply_crate", () -> BlockEntityType.Builder.of(SupplyCrateBlockEntity::new,
                    ModBlocks.SUPPLY_CRATE.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FloatingPlantBlockEntity>> FLOATING_PLANT =
			BLOCK_ENTITIES.register("floating_plant", () -> BlockEntityType.Builder.of(FloatingPlantBlockEntity::new,
					ModBlocks.NATURAL_DECOR.get("floating_leaf").get(), ModBlocks.NATURAL_DECOR.get("water_lily").get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MuseumExhibitStandBlockEntity>> MUSEUM_EXHIBIT_STAND =
			BLOCK_ENTITIES.register("museum_exhibit_stand", () -> BlockEntityType.Builder.of(MuseumExhibitStandBlockEntity::new, ModBlocks.MUSEUM_EXHIBIT_STAND.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WormBinBlockEntity>> WORM_BIN =
			BLOCK_ENTITIES.register("worm_bin", () -> BlockEntityType.Builder.of(WormBinBlockEntity::new, ModBlocks.WORM_BIN.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FeedTroughBlockEntity>> FEED_TROUGH =
			BLOCK_ENTITIES.register("feed_trough", () -> BlockEntityType.Builder.of(FeedTroughBlockEntity::new, ModBlocks.FEED_TROUGH.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoFeedTroughBlockEntity>> AUTOFEED_TROUGH =
			BLOCK_ENTITIES.register("autofeed_trough", () -> BlockEntityType.Builder.of(AutoFeedTroughBlockEntity::new, ModBlocks.AUTOFEED_TROUGH.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoGrabberBlockEntity>> AUTO_GRABBER =
			BLOCK_ENTITIES.register("auto_grabber", () -> BlockEntityType.Builder.of(AutoGrabberBlockEntity::new, ModBlocks.AUTO_GRABBER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoPetterBlockEntity>> AUTO_PETTER =
			BLOCK_ENTITIES.register("auto_petter", () -> BlockEntityType.Builder.of(AutoPetterBlockEntity::new, ModBlocks.AUTO_PETTER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WoodenChestBlockEntity>> WOODEN_CHEST =
			BLOCK_ENTITIES.register("wooden_chest", () -> BlockEntityType.Builder.of(WoodenChestBlockEntity::new, ModBlocks.WOODEN_CHEST.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StoneChestBlockEntity>> STONE_CHEST =
			BLOCK_ENTITIES.register("stone_chest", () -> BlockEntityType.Builder.of(StoneChestBlockEntity::new, ModBlocks.STONE_CHEST.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageChestBlockEntity>> STORAGE_CHEST =
            BLOCK_ENTITIES.register("storage_chest", () -> BlockEntityType.Builder.of(StorageChestBlockEntity::new,
                    ModBlocks.BIG_CHEST.get(), ModBlocks.BIG_STONE_CHEST.get(), ModBlocks.JUNIMO_CHEST.get()).build(null));

	@SuppressWarnings("null")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IslandHopperBlockEntity>> ISLAND_HOPPER =
            BLOCK_ENTITIES.register("ginger_hopper", () -> BlockEntityType.Builder.of(IslandHopperBlockEntity::new,
                    com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_hopper")).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnricherBlockEntity>> ENRICHER =
            BLOCK_ENTITIES.register("enricher", () -> BlockEntityType.Builder.of(EnricherBlockEntity::new,
                    ModBlocks.SPRINKLER.get(), ModBlocks.QUALITY_SPRINKLER.get(), ModBlocks.IRIDIUM_SPRINKLER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.block.utility.TentKitBlock.Camp>> TENT_KIT =
            BLOCK_ENTITIES.register("tent_kit", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.block.utility.TentKitBlock.Camp::new, ModBlocks.TENT_KIT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.block.utility.CookoutKitBlock.Hearth>> COOKOUT_KIT =
            BLOCK_ENTITIES.register("cookout_kit", () -> BlockEntityType.Builder.of(
                    com.stardew.craft.block.utility.CookoutKitBlock.Hearth::new, ModBlocks.COOKOUT_KIT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FridgeBlockEntity>> FRIDGE =
			BLOCK_ENTITIES.register("fridge", () -> BlockEntityType.Builder.of(FridgeBlockEntity::new, ModBlocks.FRIDGE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FurnitureStorageBlockEntity>> FURNITURE_STORAGE =
			BLOCK_ENTITIES.register("furniture_storage", () -> BlockEntityType.Builder.of(FurnitureStorageBlockEntity::new,
					ModBlocks.DRESSER_1.get(),
					ModBlocks.DRESSER_2.get(),
					ModBlocks.OAK_BEDSIDE_CABINET.get(),
					ModBlocks.JUNIMO_DRESSER.get(),
					ModBlocks.RETRO_DRESSER.get(),
					ModBlocks.WIZARD_DRESSER.get(),
					ModBlocks.JOJA_DRESSER.get(),
					ModBlocks.OAK_DRESSER.get(),
					ModBlocks.REDWOOD_BEDSIDE_CABINET.get(),
					ModBlocks.REDWOOD_DRESSER.get(),
					ModBlocks.WALNUT_BEDSIDE_CABINET.get(),
					ModBlocks.WALNUT_DRESSER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WardrobeBlockEntity>> WARDROBE =
			BLOCK_ENTITIES.register("wardrobe", () -> BlockEntityType.Builder.of(WardrobeBlockEntity::new,
					ModBlocks.DRESSER_3.get(),
					ModBlocks.REDWOOD_WARDROBE.get(),
					ModBlocks.WALNUT_WARDROBE.get(),
					ModBlocks.OAK_WARDROBE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MiniShippingBinBlockEntity>> MINI_SHIPPING_BIN =
			BLOCK_ENTITIES.register("mini_shipping_bin", () -> BlockEntityType.Builder.of(MiniShippingBinBlockEntity::new, ModBlocks.MINI_SHIPPING_BIN.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShippingBinBlockEntity>> SHIPPING_BIN =
			BLOCK_ENTITIES.register("shipping_bin", () -> BlockEntityType.Builder.of(ShippingBinBlockEntity::new, ModBlocks.SHIPPING_BIN.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrashBinBlockEntity>> TRASH_BIN =
			BLOCK_ENTITIES.register("trash_bin", () -> BlockEntityType.Builder.of(TrashBinBlockEntity::new, ModBlocks.TRASH_BIN.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeaterBlockEntity>> HEATER =
			BLOCK_ENTITIES.register("heater", () -> BlockEntityType.Builder.of(HeaterBlockEntity::new, ModBlocks.HEATER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HayHopperBlockEntity>> HAY_HOPPER =
			BLOCK_ENTITIES.register("hay_hopper", () -> BlockEntityType.Builder.of(HayHopperBlockEntity::new, ModBlocks.HAY_HOPPER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FriendshipDoorBlockEntity>> FRIENDSHIP_DOOR =
			BLOCK_ENTITIES.register("friendship_door", () -> BlockEntityType.Builder.of(FriendshipDoorBlockEntity::new, ModBlocks.FRIENDSHIP_DOOR.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeluxeWormBinBlockEntity>> DELUXE_WORM_BIN =
			BLOCK_ENTITIES.register("deluxe_worm_bin", () -> BlockEntityType.Builder.of(DeluxeWormBinBlockEntity::new, ModBlocks.DELUXE_WORM_BIN.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnimalProduceSpotBlockEntity>> ANIMAL_PRODUCE_SPOT =
			BLOCK_ENTITIES.register("animal_produce_spot", () -> BlockEntityType.Builder.of(AnimalProduceSpotBlockEntity::new, ModBlocks.ANIMAL_PRODUCE_SPOT.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EggFestivalEggBlockEntity>> EGG_FESTIVAL_EGG =
			BLOCK_ENTITIES.register("egg_festival_egg", () -> BlockEntityType.Builder.of(EggFestivalEggBlockEntity::new, ModBlocks.EGG_FESTIVAL_EGG.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LuckyPurpleShortsBlockEntity>> LUCKY_PURPLE_SHORTS =
			BLOCK_ENTITIES.register("lucky_purple_shorts", () -> BlockEntityType.Builder.of(LuckyPurpleShortsBlockEntity::new, ModBlocks.LUCKY_PURPLE_SHORTS.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlowerDanceDecorBlockEntity>> FLOWER_DANCE_DECOR =
			BLOCK_ENTITIES.register("flower_dance_decor", () -> BlockEntityType.Builder.of(FlowerDanceDecorBlockEntity::new,
					ModBlocks.FLOWER_CLUSTER.get(), ModBlocks.SEASONAL_DECOR.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LuauFestivalDecorBlockEntity>> LUAU_FESTIVAL_DECOR =
			BLOCK_ENTITIES.register("luau_festival_decor", () -> BlockEntityType.Builder.of(LuauFestivalDecorBlockEntity::new,
					ModBlocks.LUAU_SOUP_POT.get(), ModBlocks.WIZARD_CAULDRON.get(), ModBlocks.LUAU_TOTEM.get(), ModBlocks.WINTER_STAR_TREE.get(),
					ModBlocks.SQUID_FEST_PROMO_POSTER.get(), ModBlocks.SQUID_FEST_REQUIREMENT_POSTER.get()).build(null));

	@SuppressWarnings("null")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.festival.SpiritEveEffectBlock.Effect>> SPIRIT_EVE_EFFECT =
            BLOCK_ENTITIES.register("spirit_eve_effect", () -> BlockEntityType.Builder.of(com.stardew.craft.festival.SpiritEveEffectBlock.Effect::new,
                    ModBlocks.SPIRIT_EVE_EFFECT.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FairWheelBlockEntity>> FAIR_WHEEL =
			BLOCK_ENTITIES.register("fair_wheel", () -> BlockEntityType.Builder.of(FairWheelBlockEntity::new,
					ModBlocks.FAIR_WHEEL.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FairStrengthTesterBlockEntity>> FAIR_STRENGTH_TESTER =
			BLOCK_ENTITIES.register("fair_strength_tester", () -> BlockEntityType.Builder.of(FairStrengthTesterBlockEntity::new,
					ModBlocks.FAIR_STRENGTH_TESTER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DecorBlockEntity>> DECOR_BLOCK =
			BLOCK_ENTITIES.register("decor_block", () -> BlockEntityType.Builder.of(DecorBlockEntity::new, ModBlocks.WALLPAPER_BLOCK.get(), ModBlocks.FLOORING_BLOCK.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeFireplaceBlockEntity>> LARGE_FIREPLACE =
			BLOCK_ENTITIES.register("large_fireplace", () -> BlockEntityType.Builder.of(LargeFireplaceBlockEntity::new, ModBlocks.FIREPLACE_LARGE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScarecrowBlockEntity>> SCARECROW =
			BLOCK_ENTITIES.register("scarecrow", () -> BlockEntityType.Builder.of(ScarecrowBlockEntity::new,
					ModBlocks.SCARECROW_0.get(), ModBlocks.SCARECROW_1.get(), ModBlocks.SCARECROW_2.get(),
					ModBlocks.SCARECROW_3.get(), ModBlocks.SCARECROW_4.get(), ModBlocks.SCARECROW_5.get(),
					ModBlocks.SCARECROW_6.get(), ModBlocks.SCARECROW_7.get(), ModBlocks.SCARECROW_8.get(),
					ModBlocks.SCARECROW_9.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JunimoHutDecorBlockEntity>> JUNIMO_HUT_DECOR =
			BLOCK_ENTITIES.register("junimo_hut_decor", () -> BlockEntityType.Builder.of(JunimoHutDecorBlockEntity::new, ModBlocks.JUNIMO_HUT_DECOR.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WizardBuildingBlockEntity>> WIZARD_BUILDING =
			BLOCK_ENTITIES.register("wizard_building", () -> BlockEntityType.Builder.of(WizardBuildingBlockEntity::new,
					ModBlocks.JUNIMO_HUT.get(), ModBlocks.EARTH_OBELISK.get(), ModBlocks.WATER_OBELISK.get(),
					ModBlocks.DESERT_OBELISK.get(), ModBlocks.ISLAND_OBELISK.get(), ModBlocks.GOLD_CLOCK.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.blockentity.GiantCropBlockEntity>> GIANT_CROP =
			BLOCK_ENTITIES.register("giant_crop", () -> BlockEntityType.Builder.of(
					com.stardew.craft.blockentity.GiantCropBlockEntity::new,
					ModBlocks.GIANT_CAULIFLOWER.get(),
					ModBlocks.GIANT_MELON.get(),
					ModBlocks.GIANT_PUMPKIN.get(),
					ModBlocks.GIANT_POWDERMELON.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BookshelfGeoBlockEntity>> BOOKSHELF_GEO =
			BLOCK_ENTITIES.register("bookshelf_geo", () -> BlockEntityType.Builder.of(BookshelfGeoBlockEntity::new,
				ModBlocks.BOOKSHELF_TALL_1.get(), ModBlocks.BOOKSHELF_TALL_2.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PillarGeoBlockEntity>> PILLAR_GEO =
			BLOCK_ENTITIES.register("pillar_geo", () -> BlockEntityType.Builder.of(PillarGeoBlockEntity::new,
				ModBlocks.PILLAR.get(), ModBlocks.GALAXY_PILLAR.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BushBlockEntity>> BUSH =
			BLOCK_ENTITIES.register("bush", () -> BlockEntityType.Builder.of(BushBlockEntity::new,
				ModBlocks.SMALL_BUSH.get(), ModBlocks.BERRY_BUSH.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FishNetBlockEntity>> FISH_NET =
			BLOCK_ENTITIES.register("fish_net", () -> BlockEntityType.Builder.of(FishNetBlockEntity::new,
				ModBlocks.FISH_NET.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FishPondBucketBlockEntity>> FISH_POND_BUCKET =
			BLOCK_ENTITIES.register("fish_pond_bucket", () -> BlockEntityType.Builder.of(FishPondBucketBlockEntity::new,
				ModBlocks.FISH_POND_BUCKET.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlacedFishBlockEntity>> PLACED_FISH =
			BLOCK_ENTITIES.register("placed_fish", () -> BlockEntityType.Builder.of(PlacedFishBlockEntity::new,
				ModBlocks.PLACED_FISH.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.CommunityFishTankBlockEntity>> COMMUNITY_FISH_TANK =
        BLOCK_ENTITIES.register("community_fish_tank", () -> BlockEntityType.Builder.of(com.stardew.craft.communitycenter.block.CommunityFishTankBlockEntity::new, ModBlocks.COMMUNITY_FISH_TANK.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AquariumBlockEntity>> LARGE_FISH_TANK =
			BLOCK_ENTITIES.register("large_fish_tank", () -> BlockEntityType.Builder.of(AquariumBlockEntity::new,
				ModBlocks.MODERN_FISH_TANK.get(), ModBlocks.JUNGLE_FISH_TANK.get(), ModBlocks.SMALL_FISH_TANK.get(), ModBlocks.LARGE_FISH_TANK.get(), ModBlocks.DELUXE_FISH_TANK.get(), ModBlocks.AQUATIC_SANCTUARY.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FishMarketCrateBlockEntity>> FISH_MARKET_CRATE =
			BLOCK_ENTITIES.register("fish_market_crate", () -> BlockEntityType.Builder.of(FishMarketCrateBlockEntity::new,
				ModBlocks.FISH_MARKET_CRATE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TableDisplayBlockEntity>> TABLE_DISPLAY =
			BLOCK_ENTITIES.register("table_display", () -> BlockEntityType.Builder.of(TableDisplayBlockEntity::new,
				ModBlocks.GRANDMOTHER_END_TABLE.get(), ModBlocks.JOJA_TABLE.get(), ModBlocks.JOJA_COFFEE_TABLE.get(), ModBlocks.JOJA_END_TABLE.get(), ModBlocks.WIZARD_TABLE.get(), ModBlocks.WIZARD_END_TABLE.get(), ModBlocks.JUNIMO_TABLE.get(), ModBlocks.JUNIMO_END_TABLE.get(), ModBlocks.RETRO_TABLE.get(), ModBlocks.RETRO_END_TABLE.get(), ModBlocks.DESERT_END_TABLE.get(), ModBlocks.DESERT_TABLE.get(), ModBlocks.OAK_END_TABLE.get(), ModBlocks.BIRCH_END_TABLE.get(), ModBlocks.WALNUT_END_TABLE.get(), ModBlocks.COFFEE_TABLE.get(), ModBlocks.STONE_SLAB_TABLE.get(), ModBlocks.DARK_TABLE.get(), ModBlocks.LUAU_TABLE.get(), ModBlocks.CANDY_TABLE.get(), ModBlocks.WINTER_TABLE.get(), ModBlocks.PUZZLE_TABLE.get(), ModBlocks.NEOLITHIC_TABLE.get(), ModBlocks.LUXURY_TABLE.get(), ModBlocks.PUB_TABLE.get(), ModBlocks.MODERN_END_TABLE.get(), ModBlocks.MODERN_TEA_TABLE.get(), ModBlocks.MODERN_TABLE.get(), ModBlocks.MOON_TABLE.get(), ModBlocks.SUN_TABLE.get(), ModBlocks.BOUNTIFUL_DINING_TABLE.get(), ModBlocks.MODERN_DINING_TABLE.get(), ModBlocks.MAHOGANY_DINING_TABLE.get(), ModBlocks.OAK_TEA_TABLE.get(), ModBlocks.WALNUT_TABLE.get(), ModBlocks.DIVINER_TABLE.get(),
                ModBlocks.WINTER_END_TABLE.get(), ModBlocks.WINTER_DINING_TABLE.get(), ModBlocks.FESTIVE_DINING_TABLE.get(), ModBlocks.OUTDOOR_TABLE.get(), ModBlocks.OAK_TABLE.get(), ModBlocks.SPRUCE_TABLE.get(), ModBlocks.FAIR_GRANGE_STAND.get(), ModBlocks.BIRCH_TABLE.get(), ModBlocks.SPRUCE_COUNTER.get(), ModBlocks.OAK_ROUND_TABLE.get(), ModBlocks.KITCHEN_COUNTER.get(), ModBlocks.HOSPITAL_COUNTER.get(), ModBlocks.JOJA_COUNTER.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CookingPlacedFoodBlockEntity>> PLACED_COOKING_FOOD =
			BLOCK_ENTITIES.register("placed_cooking_food", () -> BlockEntityType.Builder.of(
					CookingPlacedFoodBlockEntity::new,
					ModBlocks.PLACED_COOKING_FOODS.values().stream()
							.map(com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock::get)
							.toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OfficeStoolBlockEntity>> OFFICE_STOOL =
			BLOCK_ENTITIES.register("office_stool", () -> BlockEntityType.Builder.of(OfficeStoolBlockEntity::new, ModBlocks.OFFICE_STOOL.get(), ModBlocks.OFFICE_CHAIR_2.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GrandfatherClockBlockEntity>> GRANDFATHER_CLOCK =
			BLOCK_ENTITIES.register("grandfather_clock", () -> BlockEntityType.Builder.of(GrandfatherClockBlockEntity::new,
				ModBlocks.GRANDFATHER_CLOCK.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TotemPoleBlockEntity>> TOTEM_POLE =
			BLOCK_ENTITIES.register("totem_pole", () -> BlockEntityType.Builder.of(TotemPoleBlockEntity::new,
				ModBlocks.TOTEM_POLE_FARM.get(), ModBlocks.TOTEM_POLE_MOUNTAIN.get(), ModBlocks.TOTEM_POLE_BEACH.get(), ModBlocks.TOTEM_POLE_DESERT.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TownMailboxBlock.Display>> TOWN_MAILBOX =
			BLOCK_ENTITIES.register("town_mailbox", () -> BlockEntityType.Builder.of(TownMailboxBlock.Display::new,
				ModBlocks.TOWN_MAILBOX.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MailboxBlockEntity>> MAILBOX =
			BLOCK_ENTITIES.register("mailbox", () -> BlockEntityType.Builder.of(MailboxBlockEntity::new,
				ModBlocks.MAILBOX.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MasteryStatueBlockEntity>> MASTERY_STATUE =
			BLOCK_ENTITIES.register("mastery_statue", () -> BlockEntityType.Builder.of(MasteryStatueBlockEntity::new,
				ModBlocks.STATUE_OF_BLESSINGS.get(), ModBlocks.STATUE_OF_DWARF_KING.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UncertaintyStatueBlockEntity>> UNCERTAINTY_STATUE =
			BLOCK_ENTITIES.register("uncertainty_statue", () -> BlockEntityType.Builder.of(UncertaintyStatueBlockEntity::new,
				ModBlocks.UNCERTAINTY_STATUE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WizardBuildingCatalogBlockEntity>> WIZARD_BUILDING_CATALOG =
			BLOCK_ENTITIES.register("wizard_building_catalog", () -> BlockEntityType.Builder.of(
				WizardBuildingCatalogBlockEntity::new, ModBlocks.WIZARD_BUILDING_CATALOG.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MineChestBlockEntity>> MINE_CHEST =
			BLOCK_ENTITIES.register("mine_chest", () -> BlockEntityType.Builder.of(MineChestBlockEntity::new, ModBlocks.MINE_CHEST.get()).build(null));

	@SuppressWarnings("null")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HutchSlimeBallEntity>> HUTCH_SLIME_BALL =
        BLOCK_ENTITIES.register("hutch_slime_ball", () -> BlockEntityType.Builder.of(
                HutchSlimeBallEntity::new, ModBlocks.HUTCH_SLIME_BALL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WickedStatueBlockEntity>> WICKED_STATUE =
        BLOCK_ENTITIES.register("wicked_statue", () -> BlockEntityType.Builder.of(
                WickedStatueBlockEntity::new, ModBlocks.WICKED_STATUE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SlimeEggPressBlockEntity>> SLIME_EGG_PRESS =
        BLOCK_ENTITIES.register("slime_egg_press", () -> BlockEntityType.Builder.of(
                SlimeEggPressBlockEntity::new, ModBlocks.SLIME_EGG_PRESS.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SlimeIncubatorBlockEntity>> SLIME_INCUBATOR =
        BLOCK_ENTITIES.register("slime_incubator", () -> BlockEntityType.Builder.of(
                SlimeIncubatorBlockEntity::new, ModBlocks.SLIME_INCUBATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HutchDoorBlockEntity>> HUTCH_DOOR =
        BLOCK_ENTITIES.register("hutch_door_large", () -> BlockEntityType.Builder.of(
                HutchDoorBlockEntity::new, ModBlocks.HUTCH_DOOR_LARGE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JojaEntryBlockEntity>> JOJA_ENTRY =
        BLOCK_ENTITIES.register("joja_entry", () -> BlockEntityType.Builder.of(JojaEntryBlockEntity::new,ModBlocks.JOJA_ENTRY.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JojaSignBlockEntity>> JOJA_SIGN =
        BLOCK_ENTITIES.register("joja_sign", () -> BlockEntityType.Builder.of(JojaSignBlockEntity::new,ModBlocks.JOJA_JOIN_SIGN.get(),ModBlocks.JOJA_WALL_SIGN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.VaultSafeBlockEntity>> VAULT_SAFE =
        BLOCK_ENTITIES.register("vault_safe", () -> BlockEntityType.Builder.of(com.stardew.craft.communitycenter.block.VaultSafeBlockEntity::new,ModBlocks.SAFE_BOX.get(),ModBlocks.BROKEN_SAFE_BOX.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.CommunityBoilerBlockEntity>> COMMUNITY_BOILER =
        BLOCK_ENTITIES.register("community_boiler", () -> BlockEntityType.Builder.of(com.stardew.craft.communitycenter.block.CommunityBoilerBlockEntity::new,ModBlocks.BOILER_DECOR.get(),ModBlocks.BROKEN_BOILER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.YarnCabinetBlockEntity>> YARN_CABINET =
        BLOCK_ENTITIES.register("yarn_cabinet", () -> BlockEntityType.Builder.of(com.stardew.craft.communitycenter.block.YarnCabinetBlockEntity::new,ModBlocks.YARN_CABINET.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlockEntity>> COMMUNITY_BULLETIN_BOARD =
            BLOCK_ENTITIES.register("community_bulletin_board", () -> BlockEntityType.Builder.of(
                com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlockEntity::new, ModBlocks.COMMUNITY_BULLETIN_BOARD.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.CommunityFireplaceBlockEntity>> COMMUNITY_FIREPLACE =
			BLOCK_ENTITIES.register("community_fireplace", () -> BlockEntityType.Builder.of(
				com.stardew.craft.communitycenter.block.CommunityFireplaceBlockEntity::new, ModBlocks.COMMUNITY_FIREPLACE.get()).build(null));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity>> STAR_PLAQUE =
			BLOCK_ENTITIES.register("star_plaque", () -> BlockEntityType.Builder.of(
				com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity::new,
				ModBlocks.STAR_PLAQUE.get()).build(null));

	@SuppressWarnings("null")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortalTriggerBlockEntity>> PORTAL_TRIGGER =
			BLOCK_ENTITIES.register("portal_trigger", () -> BlockEntityType.Builder.of(
				PortalTriggerBlockEntity::new,
				ModBlocks.PORTAL_TRIGGER.get()).build(null));

	}
