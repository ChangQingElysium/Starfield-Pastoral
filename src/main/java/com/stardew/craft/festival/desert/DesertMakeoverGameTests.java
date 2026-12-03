package com.stardew.craft.festival.desert;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.gametest.PetRefinementGameTests.FarmLevel;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import com.stardew.craft.lostandfound.LostAndFoundData;
import com.stardew.craft.lostandfound.LostAndFoundService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class DesertMakeoverGameTests {
    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void completeOutfitsKeepTheirFestivalColors(GameTestHelper h) throws ReflectiveOperationException {
        try (var valley = new FarmLevel(h)) {
            verifyCompleteOutfits(h);
        }
        h.succeed();
    }

    private static void verifyCompleteOutfits(GameTestHelper h) {
        verifyOutfit(h, "PageboyCap_MayoralSuspenders_FarmerPants", ModItems.PAGEBOY_CAP.get(), ModItems.MAYORAL_SUSPENDERS.get(), 0xffffff, ModItems.FARMER_PANTS.get(), 0x702616);
        verifyOutfit(h, "DarkBallCap_SkeletonShirt_TightPants", ModItems.DARK_BALLCAP.get(), ModItems.SKELETON_SHIRT.get(), null, ModItems.TIGHT_PANTS.get(), 0xdfd5b7);
        verifyOutfit(h, "None_SailorShirt_Shorts", null, ModItems.SAILOR_SHIRT.get(), 0xffffff, ModItems.SHORTS.get(), 0x465aa3);
        verifyOutfit(h, "None_StoreOwnersJacket_FarmerPants", null, ModItems.STORE_OWNERS_JACKET.get(), null, ModItems.FARMER_PANTS.get(), 0x25562a);
        verifyOutfit(h, "None_Shirt32_Skirt", null, ModItems.SHIRT_1031.get(), 0xffffff, ModItems.SKIRT.get(), 0xa5836a);
        verifyOutfit(h, "GnomesCap_GreenTunic_Skirt", ModItems.GNOMES_CAP.get(), ModItems.GREEN_TUNIC.get(), null, ModItems.SKIRT.get(), 0x297216);
        verifyOutfit(h, "SantaHat_FancyRedBlouse_Shorts", ModItems.SANTA_HAT.get(), ModItems.FANCY_RED_BLOUSE.get(), null, ModItems.SHORTS.get(), 0x8bff63);
        verifyOutfit(h, "None_RetroRainbowShirt_FarmerPants", null, ModItems.RETRO_RAINBOW_SHIRT.get(), 0xffffff, ModItems.FARMER_PANTS.get(), 0xad2b69);
        verifyOutfit(h, "None_Shirt51_PleatedSkirt", null, ModItems.SHIRT_1050.get(), 0xffffff, ModItems.PLEATED_SKIRT.get(), 0xfc9298, "Female");
        verifyOutfit(h, "None_Shirt52_RelaxedFitShorts", null, ModItems.SHIRT_1051.get(), 0xffffff, ModItems.RELAXED_FIT_SHORTS.get(), 0xdd4457, "Female");
        verifyOutfit(h, "MouseEars_Shirt67_Shorts", ModItems.MOUSE_EARS.get(), ModItems.SHIRT_1066.get(), 0xffffff, ModItems.SHORTS.get(), 0xb7a3a3);
        verifyOutfit(h, "None_Shirt72_SimpleDress", null, ModItems.SHIRT_1072.get(), null, ModItems.SIMPLE_DRESS.get(), 0x698ec6, "Female");
        verifyOutfit(h, "None_Shirt75_RelaxedFitPants", null, ModItems.SHIRT_1074.get(), 0xffffff, ModItems.RELAXED_FIT_PANTS.get(), 0xba0505);
        verifyOutfit(h, "None_Shirt87_LongDress", null, ModItems.SHIRT_1086.get(), 0xffffff, ModItems.DRESS.get(), 0x964361, "Female");
        verifyOutfit(h, "None_Shirt89_Shorts", null, ModItems.SHIRT_1088.get(), 0xffffff, ModItems.SHORTS.get(), 0x63dd8d);
        verifyOutfit(h, "None_Shirt89_FarmerPants", null, ModItems.SHIRT_1089.get(), null, ModItems.FARMER_PANTS.get(), 0x9658d3);
        verifyOutfit(h, "DelicateBow_Shirt93_Skirt", ModItems.DELICATE_BOW.get(), ModItems.SHIRT_1092.get(), 0xffffff, ModItems.SKIRT.get(), 0xf25769);
        verifyOutfit(h, "None_Shirt99_FarmerPants", null, ModItems.SHIRT_1099.get(), null, ModItems.FARMER_PANTS.get(), 0x353535);
        verifyOutfit(h, "None_Shirt104_Skirt", null, ModItems.SHIRT_1103.get(), 0xffffff, ModItems.SKIRT.get(), 0x35373a, "Female");
        verifyOutfit(h, "JojaCap_Shirt105_FarmerPants", ModItems.JOJA_CAP.get(), ModItems.SHIRT_1105.get(), null, ModItems.FARMER_PANTS.get(), 0x2e55b7);
        verifyOutfit(h, "WatermelonBand_Shirt_Skirt", ModItems.WATERMELON_BAND.get(), ModItems.SHIRT_1106.get(), 0xffffff, ModItems.SKIRT.get(), 0x53d1ab, "Female");
        verifyOutfit(h, "None_Shirt1116_FarmerPants", null, ModItems.SHIRT_1116.get(), 0xffffff, ModItems.FARMER_PANTS.get(), 0xffb547);
        verifyOutfit(h, "Daisy_Shirt118_Skirt", ModItems.DAISY.get(), ModItems.SHIRT_1118.get(), null, ModItems.SKIRT.get(), 0x5da4f7, "Female");
        verifyOutfit(h, "None_Shirt1126_BaggyPants", null, ModItems.SHIRT_1126.get(), 0xffffff, ModItems.BAGGY_PANTS.get(), 0x6a36d8);
        verifyOutfit(h, "None_CropTankTop_FarmerPants", null, ModItems.CROP_TANK_TOP_M.get(), 0xffebcb, ModItems.FARMER_PANTS.get(), 0x683535);
        verifyOutfit(h, "None_CropTankTop_FarmerPants", null, ModItems.CROP_TANK_TOP_F.get(), 0xffebcb, ModItems.FARMER_PANTS.get(), 0x683535, "Female");
        verifyOutfit(h, "None_BlackLeatherJacket_BaggyPants", null, ModItems.BLACK_LEATHER_JACKET.get(), null, ModItems.BAGGY_PANTS.get(), 0x303030);
        verifyOutfit(h, "None_SlimeShirt_SimpleDress", null, ModItems.SLIME_SHIRT.get(), 0xff0000, ModItems.SIMPLE_DRESS.get(), 0x39cc2c, "Female");
        verifyOutfit(h, "CowboyHat_ExcavatorShirt_FarmerPants", ModItems.COWBOY_HAT.get(), ModItems.EXCAVATOR_SHIRT.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0xa86f01);
        verifyOutfit(h, "OfficialCap_Officer'sUniform_FarmerPants", ModItems.OFFICIAL_CAP.get(), ModItems.OFFICER_UNIFORM.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0x35345b);
        verifyOutfit(h, "Goggles_CircuitboardShirt_BaggyPants", ModItems.GOGGLES.get(), ModItems.CIRCUITBOARD_SHIRT.get(), 0xff0000, ModItems.BAGGY_PANTS.get(), 0x3c633e);
        verifyOutfit(h, "Beanie_ClassyTop_Dress", ModItems.SPOTTED_HEADSCARF.get(), ModItems.CLASSY_TOP_F.get(), null, ModItems.DRESS.get(), 0x8e0101, "Female");
        verifyOutfit(h, "LaurelWreathCrown_TogaShirt_Skirt", ModItems.LAUREL_WREATH_CROWN.get(), ModItems.TOGA_SHIRT.get(), 0xff0000, ModItems.SKIRT.get(), 0xf7f5cd);
        verifyOutfit(h, "Toga", ModItems.LAUREL_WREATH_CROWN.get(), ModItems.TOGA_SHIRT.get(), null, ModItems.SKIRT.get(), 0xf7f5cd);
        verifyOutfit(h, "None_DarkStripedShirt_BaggyPants", null, ModItems.DARK_STRIPED_SHIRT.get(), 0xffffff, ModItems.BAGGY_PANTS.get(), 0x333333);
        verifyOutfit(h, "PropellerHat_JesterShirt_FarmerPants", ModItems.PROPELLER_HAT.get(), ModItems.JESTER_SHIRT.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0x02b8e0);
        verifyOutfit(h, "PartyHatRed_HappyShirt_FarmerPants", ModItems.PARTY_HAT.get(), ModItems.HAPPY_SHIRT.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0xe21b1b);
        verifyOutfit(h, "None_GraySuit_FarmerPants", null, ModItems.GRAY_SUIT.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0x989b92);
        verifyOutfit(h, "None_TurtleneckSweater_FarmerPants", null, ModItems.TURTLENECK_SWEATER.get(), 0x38c3ff, ModItems.FARMER_PANTS.get(), 0x632f18);
        verifyOutfit(h, "None_BasicPullover_RelaxedFitShorts", null, ModItems.BASIC_PULLOVER_F.get(), 0xffc600, ModItems.RELAXED_FIT_SHORTS.get(), 0x5997d1, "Female");
        verifyOutfit(h, "None_BasicPullover_RelaxedFitShorts", null, ModItems.BASIC_PULLOVER_M.get(), 0xffc600, ModItems.RELAXED_FIT_SHORTS.get(), 0x5997d1);
        verifyOutfit(h, "None_High-WaistedShirtBottom_PleatedSkirt", null, ModItems.HIGH_WAISTED_SHIRT_BOTTOM.get(), 0x1da362, ModItems.PLEATED_SKIRT.get(), 0x1da362, "Female");
        verifyOutfit(h, "None_WhiteGi_SimpleDress", null, ModItems.WHITE_GI.get(), 0xffffff, ModItems.SIMPLE_DRESS.get(), 0xfcd7ab);
        verifyOutfit(h, "HairBone_CavemanShirt_GrassSkirt", ModItems.HAIR_BONE.get(), ModItems.CAVEMAN_SHIRT.get(), null, ModItems.GRASS_SKIRT.get(), null);
        verifyOutfit(h, "TotemMask_FakeMusclesShirt_Shorts", ModItems.TOTEM_MASK.get(), ModItems.FAKE_MUSCLES_SHIRT.get(), 0xf9ae89, ModItems.SHORTS.get(), 0x128c17);
        verifyOutfit(h, "None_TubeTop_TightPants", null, ModItems.TUBE_TOP.get(), 0x97ff72, ModItems.TIGHT_PANTS.get(), 0x97ff72, "Female");
        verifyOutfit(h, "None_TunnelersJersey_RelaxedFitShorts", null, ModItems.TUNNELERS_JERSEY.get(), 0xff0000, ModItems.RELAXED_FIT_SHORTS.get(), 0x514b41);
        verifyOutfit(h, "None_TrashCanShirt_Shorts", null, ModItems.TRASH_CAN_SHIRT.get(), 0xff0000, ModItems.SHORTS.get(), 0x757575);
        verifyOutfit(h, "None_CrabCakeShirt_FarmerPants", null, ModItems.CRAB_CAKE_SHIRT.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0xbf2116);
        verifyOutfit(h, "None_CamoShirt_RelaxedFitPants", null, ModItems.CAMO_SHIRT.get(), 0xff0000, ModItems.RELAXED_FIT_PANTS.get(), 0x6b3f17);
        verifyOutfit(h, "None_SailorShirt_PleatedSkirt", null, ModItems.DYEABLE_SAILOR_SHIRT.get(), 0xd13e3e, ModItems.PLEATED_SKIRT.get(), 0xd13e3e, "Female");
        verifyOutfit(h, "Sou'Wester_RainCoat_RelaxedFitPants", ModItems.SOU_WESTER.get(), ModItems.RAIN_COAT.get(), 0xff0000, ModItems.RELAXED_FIT_PANTS.get(), 0xffa902);
        verifyOutfit(h, "GoodOlCap_BrownOveralls_FarmerPants", ModItems.GOOD_OL_CAP.get(), ModItems.BROWN_OVERALLS.get(), 0xff0000, ModItems.FARMER_PANTS.get(), 0x824e01);
        verifyOutfit(h, "HardHat_OilStainedShirt_RelaxedFitPants", ModItems.HARD_HAT.get(), ModItems.OIL_STAINED_SHIRT.get(), 0xff0000, ModItems.RELAXED_FIT_PANTS.get(), 0x638460);
        verifyOutfit(h, "LogoCap_SugarShirt_Skirt", ModItems.LOGO_CAP.get(), ModItems.SUGAR_SHIRT.get(), 0xff0000, ModItems.SKIRT.get(), 0xf9acba, "Female");
        verifyOutfit(h, "None_CollaredShirt_FarmerPants", null, ModItems.COLLARED_SHIRT.get(), 0x63ccb9, ModItems.FARMER_PANTS.get(), 0xe2ac5a);
        verifyOutfit(h, "StrawHat_GreenButtonedVest_Skirt", ModItems.STRAW_HAT.get(), ModItems.GREEN_BUTTONED_VEST.get(), 0xff0000, ModItems.SKIRT.get(), 0x1e9647, "Female");
        verifyOutfit(h, "CatEars_ShortJacket_GeniePants", ModItems.CAT_EARS.get(), ModItems.SHORT_JACKET.get(), 0xff0000, ModItems.GENIE_PANTS.get(), 0xe8d888);
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void makeoverDyeReachesOnlyDyeableShirtFabric(GameTestHelper h) {
        var ordinary = ModItems.TUBE_TOP.toStack();
        var green = new DesertMakeoverOutfits.Part("(S)1142", "151 255 114", "Female").create();
        var fixed = new DesertMakeoverOutfits.Part("(S)1276", "255 0 0", null).create();
        var top = (StardewShirtItem) ordinary.getItem();
        h.assertTrue(top.fabricColor(ordinary) == 0xFFFFEBCB, "Tube top lost its default cream dye");
        h.assertTrue(green.is(ordinary.getItem()) && top.fabricColor(green) == 0xFF97FF72,
                "Festival dye did not reach the tube top");
        h.assertTrue(fixed.is(ModItems.CRAB_CAKE_SHIRT.get())
                && ((StardewShirtItem) fixed.getItem()).fabricColor(fixed) == 0xFFFFFFFF,
                "Festival dye tinted the fixed-color crab cake print");
        var stripes = ModItems.DARK_STRIPED_SHIRT.toStack();
        var knit = (StardewShirtItem) stripes.getItem();
        h.assertTrue(knit.dyeMask() != null && knit.itemLayerColor(stripes, 0) == 0xFFFFFFFF
                && knit.itemLayerColor(stripes, 1) == 0xFFFF0000, "Default red stripes tinted the base knit");
        PortItemData.set(stripes, DataComponents.DYED_COLOR, new DyedItemColor(0x3284BB, true));
        h.assertTrue(knit.itemLayerColor(stripes, 0) == 0xFFFFFFFF
                && knit.fabricColor(stripes) == 0xFF3284BB, "New dye did not stay on the stripes");
        h.succeed();
    }

    private static void verifyOutfit(GameTestHelper h, String outfitId, Item headwear, Item top, Integer shirtColor, Item bottom, Integer pantsColor) {
        verifyOutfit(h, outfitId, headwear, top, shirtColor, bottom, pantsColor, "Male");
    }

    private static void verifyOutfit(GameTestHelper h, String outfitId, Item headwear, Item top,
                                    Integer shirtColor, Item bottom, Integer pantsColor, String gender) {
        var level = h.getLevel();
        var time = StardewTimeManager.get();
        int day = time.getCurrentDay(), year = time.getCurrentYear(), season = time.getCurrentSeason();
        try {
            time.setCurrentSeason(0);
            boolean specialToga = outfitId.equals("Toga");
            int festivalDay = specialToga ? 2 : 1;
            time.setCurrentDay(14 + festivalDay);
            long seed = level.getServer().overworld().getSeed();
            for (int festivalYear = 1; festivalYear <= (specialToga ? 512 : 18); festivalYear++) {
                time.setCurrentYear(festivalYear);
                for (int id = 1; id <= (specialToga ? 1 : 120); id++) {
                    var outfit = DesertMakeoverOutfits.select(seed, time.getAbsoluteDay(), festivalYear, id, festivalDay, gender, "", "");
                    if (!outfit.Id().equals(outfitId)) continue;
                    long nonce = UUID.randomUUID().getMostSignificantBits();
                    var player = new FakePlayer(level, new GameProfile(new UUID(nonce, nonce ^ id), "FestivalOutfit"));
                    var data = PlayerDataManager.getPlayerData(player);
                    data.setProfile("FestivalOutfit", "Cloth", gender.equals("Female") ? 1 : 0);
                    var access = com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT;
                    data.addMailFlag(access);
                    try {
                        h.assertTrue(com.stardew.craft.festival.FestivalService.getDayOfPassiveFestival(
                                DesertFestivalService.FESTIVAL_ID) == festivalDay, "Fixture date was outside the unlocked festival");
                        DesertFestivalMakeoverService.finish(player, DesertFestivalMakeoverService.EMILY_EVENT);
                    } finally {
                        data.removeMailFlag(access);
                    }
                    var shirt = data.getEquippedShirtStack();
                    var pants = data.getEquippedPantsStack();
                    var hat = data.getEquippedHatStack();
                    h.assertTrue(headwear == null ? hat.isEmpty() : hat.is(headwear), "Incorrect hat for " + outfitId);
                    var tint = PortItemData.get(shirt, DataComponents.DYED_COLOR);
                    var pantsTint = PortItemData.get(pants, DataComponents.DYED_COLOR);
                    h.assertTrue(shirt.is(top) && pants.is(bottom)
                            && (pantsColor == null ? pantsTint == null : pantsTint != null && pantsTint.rgb() == pantsColor)
                            && (shirtColor == null ? tint == null : tint != null && tint.rgb() == shirtColor),
                            "Incorrect outfit or colors for " + outfitId);
                    var sewing = new com.stardew.craft.menu.TailoringMenu(1, player.getInventory());
                    sewing.getSlot(0).set(shirt.copy());
                    sewing.getSlot(1).set(new ItemStack(ModItems.BLUEBERRY.get()));
                    h.assertTrue(sewing.validRecipe() == PortItemData.has(top.getDefaultInstance(), DataComponents.DYED_COLOR),
                            "Festival shirt has incorrect sewing dye behavior for " + outfitId);
                    var pos = new net.minecraft.core.BlockPos(2, 2, 2);
                    h.setBlock(pos, com.stardew.craft.block.ModBlocks.OAK_WARDROBE.get());
                    var cabinet = (com.stardew.craft.blockentity.WardrobeBlockEntity) level.getBlockEntity(h.absolutePos(pos));
                    h.assertTrue(cabinet.addFromInventory(shirt.copy()), "Wardrobe rejected " + outfitId);
                    if (!hat.isEmpty()) {
                        h.assertTrue(cabinet.addFromInventory(hat.copy()), "Wardrobe rejected hat for " + outfitId);
                        data.setEquippedHatStack(ItemStack.EMPTY);
                    }
                    h.assertTrue(cabinet.addFromInventory(pants.copy()), "Wardrobe rejected pants for " + outfitId);
                    data.setEquippedPantsStack(ItemStack.EMPTY);
                    data.setEquippedShirtStack(ItemStack.EMPTY);
                    var saved = new com.stardew.craft.blockentity.WardrobeBlockEntity(cabinet.getBlockPos(), cabinet.getBlockState());
                    saved.load(cabinet.saveWithFullMetadata());
                    h.assertTrue(saved.itemsView().stream().anyMatch(stack -> ItemStack.isSameItemSameTags(stack, shirt)),
                            "Wardrobe lost festival shirt color: " + outfitId);
                    h.assertTrue(saved.itemsView().stream().anyMatch(stack -> ItemStack.isSameItemSameTags(stack, pants)),
                            "Wardrobe lost festival pants for " + outfitId);
                    if (!hat.isEmpty()) h.assertTrue(saved.itemsView().stream().anyMatch(stack -> ItemStack.isSameItemSameTags(stack, hat)),
                            "Wardrobe lost festival hat for " + outfitId);
                    return;
                }
            }
            h.fail("Could not select festival outfit " + outfitId);
        } finally {
            time.setCurrentDay(day);
            time.setCurrentSeason(season);
            time.setCurrentYear(year);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void makeoverReturnsClothesAndDressesOnlyOnce(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var time = StardewTimeManager.get();
        int originalDay = time.getCurrentDay(), originalYear = time.getCurrentYear(), originalSeason = time.getCurrentSeason();
        long seed = level.getServer().overworld().getSeed();
        var previous = new ItemStack(ModItems.GENIE_PANTS.get());
        PortItemData.set(previous, DataComponents.DYED_COLOR, new DyedItemColor(0x683AF1, true));
        try (var valley = new FarmLevel(h)) {
            time.setCurrentSeason(0);
            time.setCurrentDay(15);
            // Find an actual first-day, hatless TightPants outfit for the fixture world's seed.
            for (int year = 1; year <= 15; year++) {
                time.setCurrentYear(year);
                for (int id = 1; id <= 64; id++) {
                    var outfit = DesertMakeoverOutfits.select(seed, time.getAbsoluteDay(), year, id, 1, "Male", "", "");
                    var part = outfit.forSlot(StardewCosmeticSlot.PANTS, "Male");
                    if (!part.ItemId().equals("(P)9") || outfit.forSlot(StardewCosmeticSlot.HAT, "Male") != null) continue;
                    long nonce = UUID.randomUUID().getMostSignificantBits();
                    UUID uuid = new UUID(nonce, nonce ^ id);
                    var player = new FakePlayer(level, new GameProfile(uuid, "FestivalTailor"));
                    var data = PlayerDataManager.getPlayerData(player);
                    data.setEquippedPantsStack(previous.copy());
                    for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
                    DesertFestivalMakeoverService.finish(player, DesertFestivalMakeoverService.EMILY_EVENT);
                    var dressed = data.getEquippedPantsStack();
                    h.assertTrue(dressed.is(ModItems.TIGHT_PANTS.get()) && ItemStack.isSameItemSameTags(dressed, part.create()),
                            "Festival did not equip the selected pants and color");
                    DesertFestivalMakeoverService.finish(player, "desert_makeover_sandy");
                    var team = LostAndFoundData.get(level).save(new CompoundTag())
                            .getCompound("Farms").getCompound(uuid.toString());
                    h.assertTrue(team.getList("Items", 10).size() == 1, "Repeat finish duplicated or lost returned pants");
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                    LostAndFoundService.claim(player, LostAndFoundService.SHOP_ID_PREFIX + uuid + ":" + team.getLong("Revision"),
                            0, "stardewcraft:genie_pants");
                    h.assertTrue(ItemStack.isSameItemSameTags(previous, player.getInventory().getItem(0)),
                            "Lost-and-found changed the old garment's dye");
                    // The project represents original (O)71 and worn (P)15 with one trimmed item.
                    long otherNonce = UUID.randomUUID().getMostSignificantBits();
                    var other = new FakePlayer(level, new GameProfile(new UUID(otherNonce, otherNonce ^ id), "GoldTrim"));
                    var trimmed = new ItemStack(ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.get());
                    PlayerDataManager.getPlayerData(other).setEquippedPantsStack(trimmed);
                    DesertFestivalMakeoverService.finish(other, "desert_makeover_sandy");
                    h.assertTrue(other.getInventory().countItem(trimmed.getItem()) == 1
                            && other.getInventory().countItem(ModItems.LUCKY_PURPLE_SHORTS.get()) == 0,
                            "Makeover turned trimmed (O)71 into untrimmed (O)789");
                    h.succeed();
                    return;
                }
            }
            h.fail("No eligible TightPants fixture");
        } finally {
            time.setCurrentDay(originalDay);
            time.setCurrentYear(originalYear);
            time.setCurrentSeason(originalSeason);
        }
    }
}
