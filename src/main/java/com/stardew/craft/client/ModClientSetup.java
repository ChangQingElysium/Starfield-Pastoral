package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.gui.ElevatorScreen;
import com.stardew.craft.client.gui.BuildingManagerScreen;
import com.stardew.craft.client.gui.AnimalQueryScreen;
import com.stardew.craft.client.gui.ShippingBinScreen;
import com.stardew.craft.client.gui.StoneChestScreen;
import com.stardew.craft.client.gui.WoodenChestScreen;
import com.stardew.craft.client.render.BeeHouseBlockEntityRenderer;
import com.stardew.craft.client.render.BoneMillBlockEntityRenderer;
import com.stardew.craft.client.render.CrabPotBlockEntityRenderer;
import com.stardew.craft.client.render.BookshelfGeoBlockEntityRenderer;
import com.stardew.craft.client.render.CharcoalKilnBlockEntityRenderer;
import com.stardew.craft.client.render.CheesePressBlockEntityRenderer;
import com.stardew.craft.client.render.CoffeeMakerBlockEntityRenderer;
import com.stardew.craft.client.render.DailyStatueBlockEntityRenderer;
import com.stardew.craft.client.render.CookingPlacedFoodBlockEntityRenderer;
import com.stardew.craft.client.render.FurnaceBlockEntityRenderer;
import com.stardew.craft.client.render.GeodeCrusherBlockEntityRenderer;
import com.stardew.craft.client.render.FishSmokerBlockEntityRenderer;
import com.stardew.craft.client.render.BaitMakerBlockEntityRenderer;
import com.stardew.craft.client.render.KegBlockEntityRenderer;
import com.stardew.craft.client.render.LightningRodBlockEntityRenderer;
import com.stardew.craft.client.render.LuckyPurpleShortsBlockEntityRenderer;
import com.stardew.craft.client.render.MayonnaiseMachineBlockEntityRenderer;
import com.stardew.craft.client.render.OilMakerBlockEntityRenderer;
import com.stardew.craft.client.render.IncubatorBlockEntityRenderer;
import com.stardew.craft.client.render.PreservesJarBlockEntityRenderer;
import com.stardew.craft.client.render.CrystalariumBlockEntityRenderer;
import com.stardew.craft.client.render.SeedMakerBlockEntityRenderer;
import com.stardew.craft.client.render.CaskBlockEntityRenderer;
import com.stardew.craft.client.render.DehydratorBlockEntityRenderer;
import com.stardew.craft.client.render.DeluxeWormBinBlockEntityRenderer;
import com.stardew.craft.client.render.AutoPetterBlockEntityRenderer;
import com.stardew.craft.client.render.HeaterBlockEntityRenderer;
import com.stardew.craft.client.render.LargeFireplaceBlockEntityRenderer;
import com.stardew.craft.client.render.LuauFestivalDecorBlockEntityRenderer;
import com.stardew.craft.client.render.BushBlockEntityRenderer;
import com.stardew.craft.client.render.RecyclingMachineBlockEntityRenderer;
import com.stardew.craft.client.render.ShippingBinBlockEntityRenderer;
import com.stardew.craft.client.render.StoneChestBlockEntityRenderer;
import com.stardew.craft.client.render.TrashBinBlockEntityRenderer;
import com.stardew.craft.client.render.WoodenChestBlockEntityRenderer;
import com.stardew.craft.client.render.SolarPanelBlockEntityRenderer;
import com.stardew.craft.client.render.TapperBlockEntityRenderer;
import com.stardew.craft.client.render.LoomBlockEntityRenderer;
import com.stardew.craft.client.render.WormBinBlockEntityRenderer;
import com.stardew.craft.client.render.WizardBuildingCatalogBlockEntityRenderer;
import com.stardew.craft.client.render.FairStrengthTesterBlockEntityRenderer;
import com.stardew.craft.client.render.FishNetBlockEntityRenderer;
import com.stardew.craft.client.render.FishPondBucketBlockEntityRenderer;
import com.stardew.craft.client.render.FruitTreeBlockEntityRenderer;
import com.stardew.craft.client.render.AnimalProduceSpotBlockEntityRenderer;
import com.stardew.craft.client.render.AnvilBlockEntityRenderer;
import com.stardew.craft.client.render.MuseumExhibitStandBlockEntityRenderer;
import com.stardew.craft.client.render.TableDisplayBlockEntityRenderer;
import com.stardew.craft.client.render.OfficeStoolBlockEntityRenderer;
import com.stardew.craft.client.render.StardewHatLayer;
import com.stardew.craft.client.render.TrimmedShortsLayer;
import com.stardew.craft.menu.ModMenuTypes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.client.renderer.entity.MeowmereProjectileRenderer;
import com.stardew.craft.client.renderer.entity.ElfBladeLeafRenderer;
import com.stardew.craft.client.renderer.entity.TideAnchorProjectileRenderer;
import com.stardew.craft.client.renderer.entity.TemperedBilletProjectileRenderer;
import com.stardew.craft.client.renderer.entity.IceSpineEffectRenderer;
import com.stardew.craft.client.renderer.entity.CoopAnimalGeoRenderer;
import com.stardew.craft.client.renderer.entity.NpcRenderer;
import com.stardew.craft.client.renderer.entity.JunimoGeoRenderer;
import com.stardew.craft.client.renderer.layer.YetiFreezeLayer;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClientSetup {
	private ModClientSetup() {
	}

	@SubscribeEvent
	public static void onClientSetup(FMLClientSetupEvent event) {
		event.enqueueWork(ModItemProperties::register);
	}

	@SuppressWarnings("null")
	@SubscribeEvent
    public static void onDishDecorations(net.minecraftforge.client.event.RegisterItemDecorationsEvent event) {
        var star = new net.minecraft.resources.ResourceLocation(StardewCraft.MODID, "textures/item/quality/gold_star.png");
        for (var dish : com.stardew.craft.item.ModItems.COOKING_DISHES.values()) {
            event.register(dish.get(), (graphics, font, stack, x, y) -> {
                if (com.stardew.craft.item.quality.QualityHelper.getQuality(stack) != com.stardew.craft.item.quality.QualityHelper.GOLD) return false;
                graphics.blit(star, x, y, 16, 16, 0F, 0F, 48, 48, 48, 48);
                return true;
            });
        }
    }

    @SuppressWarnings("null")
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FRIDGE.get(), com.stardew.craft.client.render.FridgeBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.JOJA_BILLBOARD.get(), com.stardew.craft.client.render.JojaBillboardBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.ICE_CREAM_STAND.get(), com.stardew.craft.client.render.IceCreamStandBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BOOKSELLER_DECOR.get(), com.stardew.craft.client.render.BooksellerDecorBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.EMILY_PERCH.get(), context ->
                new com.stardew.craft.client.cutscene.EmilyRescuedParrot.FarmhouseRenderer());
		event.registerBlockEntityRenderer(ModBlockEntities.SEBASTIAN_COMPUTER.get(), com.stardew.craft.client.render.SebastianComputerBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BLACKSMITH_VENTILATOR.get(), com.stardew.craft.client.render.BlacksmithVentilatorBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PLAZA_DISPLAY.get(), com.stardew.craft.client.render.PlazaDisplayBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PARKED_VEHICLE.get(), com.stardew.craft.client.render.ParkedVehicleBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WILLY_BOAT.get(), com.stardew.craft.client.render.WillyBoatBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PLAYGROUND.get(), com.stardew.craft.client.render.PlaygroundBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.DOUBLE_SWING.get(), com.stardew.craft.client.render.DoubleSwingBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PARK_FOUNTAIN.get(), com.stardew.craft.client.render.ParkFountainBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUPPLY_CRATE.get(), com.stardew.craft.client.render.SupplyCrateBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FLOATING_PLANT.get(), com.stardew.craft.client.render.FloatingPlantBlockEntityRenderer::new);
		event.registerEntityRenderer(ModEntities.MEOWMERE_PROJECTILE.get(), MeowmereProjectileRenderer::new);
		event.registerEntityRenderer(ModEntities.TIDE_ANCHOR_PROJECTILE.get(), TideAnchorProjectileRenderer::new);
		event.registerEntityRenderer(ModEntities.TEMPERED_BILLET_PROJECTILE.get(), TemperedBilletProjectileRenderer::new);
		event.registerEntityRenderer(ModEntities.ELF_BLADE_LEAF.get(), ElfBladeLeafRenderer::new);
		event.registerEntityRenderer(ModEntities.ICE_SPINE_EFFECT.get(), IceSpineEffectRenderer::new);
		event.registerEntityRenderer(ModEntities.PRISMATIC_BUTTERFLY.get(), com.stardew.craft.client.renderer.entity.PrismaticButterflyRenderer::new);
		event.registerEntityRenderer(ModEntities.MOONLIGHT_JELLY.get(), com.stardew.craft.client.renderer.entity.MoonlightJellyRenderer::new);
		event.registerEntityRenderer(ModEntities.FAIRY_COMPANION.get(), com.stardew.craft.client.renderer.entity.FairyCompanionRenderer::new);
		event.registerEntityRenderer(ModEntities.STARDEW_BOMB.get(), com.stardew.craft.client.renderer.entity.StardewBombEntityRenderer::new);
		event.registerEntityRenderer(ModEntities.CARPET.get(), com.stardew.craft.client.renderer.entity.CarpetEntityRenderer::new);
		event.registerEntityRenderer(ModEntities.CUSHION.get(), com.stardew.craft.client.renderer.entity.CushionEntityRenderer::new);
		event.registerEntityRenderer(ModEntities.CINEMA_BIRD.get(), com.stardew.craft.client.renderer.entity.CinemaBirdRenderer::new);
		event.registerEntityRenderer(ModEntities.WOODLAND_SQUIRREL.get(), com.stardew.craft.client.renderer.entity.SquirrelRenderer::new);
		event.registerEntityRenderer(ModEntities.WILD_RABBIT.get(), com.stardew.craft.client.renderer.entity.WildRabbitRenderer::new);
		event.registerEntityRenderer(ModEntities.OPOSSUM.get(), com.stardew.craft.client.renderer.entity.OpossumRenderer::new);
		event.registerEntityRenderer(ModEntities.FRUIT_BAT_ROOST.get(), com.stardew.craft.client.renderer.entity.FruitBatRoostRenderer::new);
	event.registerEntityRenderer(ModEntities.SHORE_CRAB.get(), com.stardew.craft.client.renderer.entity.ShoreCrabRenderer::new);
		event.registerEntityRenderer(ModEntities.WILD_FROG.get(), com.stardew.craft.client.renderer.entity.WildFrogRenderer::new);
		event.registerEntityRenderer(ModEntities.AMBIENT_FIREFLY.get(), com.stardew.craft.client.renderer.entity.AmbientFireflyRenderer::new);
		event.registerEntityRenderer(ModEntities.FIELD_BUTTERFLY.get(), com.stardew.craft.client.renderer.entity.FieldButterflyRenderer::new);
		event.registerEntityRenderer(ModEntities.COASTAL_GULL.get(), com.stardew.craft.client.renderer.entity.CoastalGullRenderer::new);
		event.registerEntityRenderer(ModEntities.NIGHT_OWL.get(), com.stardew.craft.client.renderer.entity.NightOwlRenderer::new);
		event.registerEntityRenderer(ModEntities.WOODPECKER.get(), com.stardew.craft.client.renderer.entity.WoodpeckerRenderer::new);
		event.registerEntityRenderer(ModEntities.GROUND_BIRD.get(), com.stardew.craft.client.renderer.entity.GroundBirdRenderer::new);
		event.registerEntityRenderer(ModEntities.CROW.get(), com.stardew.craft.client.renderer.entity.CrowEntityRenderer::new);
		event.registerEntityRenderer(ModEntities.LUCKY_PURPLE_SHORTS_MONSTER.get(),
				com.stardew.craft.client.renderer.entity.LuckyPurpleShortsMonsterRenderer::new);
		event.registerEntityRenderer(ModEntities.DUCK.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.WHITE_CHICKEN.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.GOLDEN_CHICKEN.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.VOID_CHICKEN.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.RABBIT.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.OSTRICH.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.DINOSAUR.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.COW.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.GOAT.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.SHEEP.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.PIG.get(), CoopAnimalGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.STARDEW_NPC.get(), context ->
				new NpcRenderer(context));
		event.registerEntityRenderer(ModEntities.CONCERT_ACTOR.get(),
                com.stardew.craft.client.renderer.entity.EventActorGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.OLD_MARINER.get(), com.stardew.craft.client.renderer.entity.EventActorGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.WALNUT_ROOM_QI.get(),
                com.stardew.craft.client.renderer.entity.EventActorGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.EVENT_ACTOR.get(),
				com.stardew.craft.client.renderer.entity.EventActorGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.EVENT_PLAYER_ACTOR.get(),
				com.stardew.craft.client.renderer.entity.EventPlayerActorRenderer::new);
		event.registerEntityRenderer(ModEntities.JUNIMO.get(), JunimoGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.BOOKSELLER.get(),
				com.stardew.craft.client.renderer.entity.BooksellerGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.DESERT_TRADER_CAMEL.get(), context ->
				new com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer<>(context, new com.stardew.craft.client.model.entity.DesertTraderCamelModel()));
		event.registerEntityRenderer(ModEntities.CAMEL_MERCHANT.get(),
				com.stardew.craft.client.renderer.entity.CamelMerchantGeoRenderer::new);
		event.registerEntityRenderer(ModEntities.TRAVELING_CART.get(),
				com.stardew.craft.client.renderer.entity.TravelingCartGeoRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.TAPPER.get(), TapperBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.KEG.get(), KegBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.ANVIL.get(), AnvilBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PRESERVES_JAR.get(), PreservesJarBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.DEHYDRATOR.get(), DehydratorBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BAIT_MAKER.get(), BaitMakerBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.CASK.get(), CaskBlockEntityRenderer::new);
				event.registerBlockEntityRenderer(ModBlockEntities.CHEESE_PRESS.get(), CheesePressBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.LOOM.get(), LoomBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DECONSTRUCTOR.get(), com.stardew.craft.client.render.ReclamationMachineBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WOOD_CHIPPER.get(), com.stardew.craft.client.render.ReclamationMachineBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BEE_HOUSE.get(), BeeHouseBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.CRAB_POT.get(), CrabPotBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.WATER_LANTERN.get(), com.stardew.craft.client.render.WaterLanternBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.MUSEUM_EXHIBIT_STAND.get(), MuseumExhibitStandBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WOOD_SIGN.get(), com.stardew.craft.client.render.WoodSignBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FISH_SMOKER.get(), FishSmokerBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.RECYCLING_MACHINE.get(), RecyclingMachineBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.CRYSTALARIUM.get(), CrystalariumBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.SEED_MAKER.get(), SeedMakerBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FURNACE.get(), FurnaceBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_FURNACE.get(), FurnaceBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.CHARCOAL_KILN.get(), CharcoalKilnBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.LIGHTNING_ROD.get(), LightningRodBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.SOLAR_PANEL.get(), SolarPanelBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.GEODE_CRUSHER.get(), GeodeCrusherBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.COFFEE_MAKER.get(), CoffeeMakerBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.DAILY_STATUE.get(), DailyStatueBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.GARDEN_POT.get(), com.stardew.craft.client.render.GardenPotBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BONE_MILL.get(), BoneMillBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.MAYONNAISE_MACHINE.get(), MayonnaiseMachineBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.INCUBATOR.get(), IncubatorBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.OIL_MAKER.get(), OilMakerBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.WORM_BIN.get(), WormBinBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.MUSHROOM_BOX.get(), com.stardew.craft.client.render.MushroomBoxBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.AUTO_PETTER.get(), AutoPetterBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.ISLAND_HOPPER.get(), com.stardew.craft.client.render.IslandHopperRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.WOODEN_CHEST.get(), WoodenChestBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STORAGE_CHEST.get(), com.stardew.craft.client.render.StorageChestBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.MINE_CHEST.get(), com.stardew.craft.client.render.MineChestBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.STONE_CHEST.get(), StoneChestBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.MINI_SHIPPING_BIN.get(), com.stardew.craft.client.render.MiniShippingBinRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.SHIPPING_BIN.get(), ShippingBinBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.TRASH_BIN.get(), TrashBinBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.HEATER.get(), HeaterBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.DELUXE_WORM_BIN.get(), DeluxeWormBinBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.ANIMAL_PRODUCE_SPOT.get(), AnimalProduceSpotBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.LUCKY_PURPLE_SHORTS.get(), LuckyPurpleShortsBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.LARGE_FIREPLACE.get(), LargeFireplaceBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.YARN_CABINET.get(), com.stardew.craft.client.render.YarnCabinetRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COMMUNITY_BULLETIN_BOARD.get(), com.stardew.craft.client.render.CommunityBulletinBoardRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COMMUNITY_FIREPLACE.get(), com.stardew.craft.client.render.CommunityFireplaceRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.JUNIMO_HUT_DECOR.get(), com.stardew.craft.client.render.JunimoHutDecorBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.WIZARD_BUILDING.get(), com.stardew.craft.client.render.WizardBuildingBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FLOWER_DANCE_DECOR.get(), com.stardew.craft.client.render.FlowerDanceDecorBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SPIRIT_EVE_EFFECT.get(), com.stardew.craft.client.render.SpiritEveEffectRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.LUAU_FESTIVAL_DECOR.get(), LuauFestivalDecorBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FAIR_WHEEL.get(), context -> new com.stardew.craft.client.render.FairWheelPointerRenderer());
		event.registerBlockEntityRenderer(ModBlockEntities.FAIR_STRENGTH_TESTER.get(), FairStrengthTesterBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FRUIT_TREE.get(), FruitTreeBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BOOKSHELF_GEO.get(), BookshelfGeoBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.BUSH.get(), BushBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FISH_NET.get(), FishNetBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FISH_POND_BUCKET.get(), FishPondBucketBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COMMUNITY_CENTER_CLOCK.get(), com.stardew.craft.client.render.CommunityCenterClockRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.GRANDFATHER_CLOCK.get(), com.stardew.craft.client.render.GrandfatherClockBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HUTCH_SLIME_BALL.get(), com.stardew.craft.client.render.HutchSlimeBallRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WICKED_STATUE.get(), com.stardew.craft.client.render.WickedStatueRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SLIME_EGG_PRESS.get(), com.stardew.craft.client.render.SlimeEggPressRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SLIME_INCUBATOR.get(), com.stardew.craft.client.render.SlimeIncubatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HUTCH_DOOR.get(), com.stardew.craft.client.render.HutchDoorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.JOJA_ENTRY.get(), com.stardew.craft.client.render.JojaEntryRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.JOJA_SHELF.get(), com.stardew.craft.client.render.JojaShelfRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.JOJA_SIGN.get(), com.stardew.craft.client.render.JojaSignRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.VAULT_SAFE.get(), com.stardew.craft.client.render.VaultSafeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COMMUNITY_BOILER.get(), com.stardew.craft.client.render.CommunityBoilerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SCARECROW.get(), context -> new com.stardew.craft.client.render.RarecrowHatRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.COMMUNITY_FISH_TANK.get(), com.stardew.craft.client.aquarium.CommunityFishTankRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.LARGE_FISH_TANK.get(), com.stardew.craft.client.aquarium.AquariumRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.FISH_MARKET_CRATE.get(), com.stardew.craft.client.render.FishMarketCrateBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PLACED_FISH.get(), com.stardew.craft.client.render.PlacedFishBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.TABLE_DISPLAY.get(), TableDisplayBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.PLACED_COOKING_FOOD.get(), CookingPlacedFoodBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.OFFICE_STOOL.get(), OfficeStoolBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.TOTEM_POLE.get(), com.stardew.craft.client.render.TotemPoleBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.MAILBOX.get(), com.stardew.craft.client.render.MailboxBlockEntityRenderer::new);
		event.registerBlockEntityRenderer(ModBlockEntities.WIZARD_BUILDING_CATALOG.get(), WizardBuildingCatalogBlockEntityRenderer::new);
			}

	@SuppressWarnings({"null", "unchecked", "rawtypes"})
	@SubscribeEvent
	public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
		event.register(ModMenuTypes.STARDEW_GAME_MENU.get(), com.stardew.craft.client.gui.menu.StardewGameMenuScreen::new);
		event.register(ModMenuTypes.ELEVATOR.get(), ElevatorScreen::new);
		event.register((net.minecraft.world.inventory.MenuType) ModMenuTypes.COOP_MANAGER.get(), BuildingManagerScreen::new);
		event.register((net.minecraft.world.inventory.MenuType) ModMenuTypes.BARN_MANAGER.get(), BuildingManagerScreen::new);
		event.register(ModMenuTypes.SILO_MANAGER.get(), com.stardew.craft.client.gui.SiloManagerScreen::new);
		event.register(ModMenuTypes.FISH_POND_MANAGER.get(), com.stardew.craft.client.gui.FishPondManagerScreen::new);
		event.register(ModMenuTypes.ANIMAL_QUERY.get(), AnimalQueryScreen::new);
		event.register(ModMenuTypes.TREASURE_CHEST.get(), com.stardew.craft.client.fishing.TreasureChestScreen::new);
		event.register(ModMenuTypes.COOKING_POT.get(), com.stardew.craft.client.gui.CookingPotScreen::new);
		event.register(ModMenuTypes.DYE_POTS.get(), com.stardew.craft.client.gui.DyePotsScreen::new);
		event.register(ModMenuTypes.CLOTHING_DYE.get(), com.stardew.craft.client.gui.ClothingDyeScreen::new);
		event.register(ModMenuTypes.TAILORING.get(), com.stardew.craft.client.gui.TailoringScreen::new);
		event.register(ModMenuTypes.MINI_FORGE.get(), com.stardew.craft.client.gui.MiniForgeScreen::new);
		event.register(ModMenuTypes.ENRICHER.get(), WoodenChestScreen::new);
		event.register(ModMenuTypes.WOODEN_CHEST.get(), WoodenChestScreen::new);
		event.register(ModMenuTypes.WOODEN_STORAGE.get(), WoodenChestScreen::new);
        event.register(ModMenuTypes.BIG_CHEST.get(), WoodenChestScreen::new);
        event.register(ModMenuTypes.BIG_STONE_CHEST.get(), WoodenChestScreen::new);
        event.register(ModMenuTypes.JUNIMO_CHEST.get(), WoodenChestScreen::new);
        event.register(ModMenuTypes.COMMUNITY_AQUARIUM.get(), com.stardew.craft.client.gui.AquariumScreen::new);

        event.register(ModMenuTypes.AQUATIC_SANCTUARY.get(), com.stardew.craft.client.gui.AquariumScreen::new);
        event.register(ModMenuTypes.RACCOON_REQUEST.get(), com.stardew.craft.forest.RaccoonRequestScreen::new);
        event.register(ModMenuTypes.JUNGLE_FISH_TANK.get(), com.stardew.craft.client.gui.AquariumScreen::new);
        event.register(ModMenuTypes.SMALL_FISH_TANK.get(), com.stardew.craft.client.gui.AquariumScreen::new);
        event.register(ModMenuTypes.DELUXE_FISH_TANK.get(), com.stardew.craft.client.gui.AquariumScreen::new);
		event.register(ModMenuTypes.AQUARIUM.get(), com.stardew.craft.client.gui.AquariumScreen::new);
		event.register(ModMenuTypes.STONE_CHEST.get(), StoneChestScreen::new);
		event.register(ModMenuTypes.STONE_CHEST_RECOVERY.get(), StoneChestScreen::new);
		event.register(ModMenuTypes.MINI_SHIPPING_BIN.get(), net.minecraft.client.gui.screens.inventory.ContainerScreen::new);
		event.register(ModMenuTypes.SHIPPING_BIN.get(), ShippingBinScreen::new);
		event.register(ModMenuTypes.SPECIAL_ORDER_DROPBOX.get(), com.stardew.craft.client.gui.specialorder.SpecialOrderDropBoxScreen::new);
		event.register(ModMenuTypes.FAIR_GRANGE_DISPLAY.get(), com.stardew.craft.client.gui.festival.FairGrangeDisplayScreen::new);
		event.register(ModMenuTypes.BUNDLE.get(), com.stardew.craft.communitycenter.client.BundleScreen::new);
		event.register(ModMenuTypes.YARN_CABINET.get(), net.minecraft.client.gui.screens.inventory.ContainerScreen::new);
        event.register(ModMenuTypes.VAULT_SAFE.get(), net.minecraft.client.gui.screens.inventory.ContainerScreen::new);
        event.register(ModMenuTypes.BUNDLE_REWARD.get(), com.stardew.craft.communitycenter.client.BundleRewardScreen::new);
        event.register(ModMenuTypes.MISSED_BUNDLE_REWARDS.get(), com.stardew.craft.communitycenter.client.BundleRewardScreen::new);
        event.register(ModMenuTypes.SQUID_FEST_REWARDS.get(),
            com.stardew.craft.client.gingerisland.ParcelOverflowScreen<com.stardew.craft.festival.squid.SquidFestRewards>::new);
        event.register(ModMenuTypes.SPIRIT_EVE_REWARD.get(),
            com.stardew.craft.client.gingerisland.ParcelOverflowScreen<com.stardew.craft.menu.SpiritEveRewardMenu>::new);
        event.register(ModMenuTypes.PARCEL_OVERFLOW.get(),
            com.stardew.craft.client.gingerisland.ParcelOverflowScreen<com.stardew.craft.gingerisland.ParcelOverflowMenu>::new);
        event.register(ModMenuTypes.GIL_REWARD.get(), com.stardew.craft.client.gui.GilRewardScreen::new);
	}

	@SuppressWarnings("null")
	@SubscribeEvent
	public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
		// PORT(1.20.1): Forge's AddLayers exposes no key set; every registered type is looked up (null = no renderer).
		for (net.minecraft.world.entity.EntityType<?> type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
			net.minecraft.client.renderer.entity.EntityRenderer<?> renderer = event.getEntityRenderer(type);
			addFreezeLayer(renderer);
		}

		// PORT(1.20.1): 1.20.1 player skins are keyed by model name ("default"/"slim") instead of PlayerSkin.Model.
		for (String skin : event.getSkins()) {
			net.minecraft.client.renderer.entity.EntityRenderer<? extends net.minecraft.world.entity.player.Player> renderer = event.getPlayerSkin(skin);
			addFreezeLayer(renderer);
			addCosmeticLayers(renderer, "slim".equals(skin));
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void addFreezeLayer(net.minecraft.client.renderer.entity.EntityRenderer<?> renderer) {
		if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> livingRenderer) {
			livingRenderer.addLayer(new YetiFreezeLayer((net.minecraft.client.renderer.entity.LivingEntityRenderer) livingRenderer));
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void addCosmeticLayers(net.minecraft.client.renderer.entity.EntityRenderer<?> renderer, boolean slim) {
		if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer playerRenderer) {
			playerRenderer.addLayer(new StardewHatLayer<>(playerRenderer,
					player -> ClientPlayerDataCache.getEquippedHat(player.getUUID())));
			playerRenderer.addLayer(new TrimmedShortsLayer(playerRenderer));
			playerRenderer.addLayer(new com.stardew.craft.client.render.SewnPantsLayer<>(playerRenderer,
					player -> ClientPlayerDataCache.getEquippedPantsStack(player.getUUID())));
			playerRenderer.addLayer(new com.stardew.craft.client.render.SewnShirtLayer<>(playerRenderer, slim,
					player -> ClientPlayerDataCache.getEquippedShirtStack(player.getUUID())));
		}
	}
}
