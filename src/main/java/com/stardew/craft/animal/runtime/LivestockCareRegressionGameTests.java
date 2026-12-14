package com.stardew.craft.animal.runtime;

import com.stardew.craft.mixin.ServerLevelEntityManagerAccessor;
import net.minecraft.world.level.entity.Visibility;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.common.NeoForge;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.animal.service.AnimalShopService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.ShopEntryAvailabilityService;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.AutoPetterBlock;
import com.stardew.craft.blockentity.AutoPetterBlockEntity;
import com.stardew.craft.blockentity.FeedTroughBlockEntity;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.*;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.SkillType;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real ledger, block, navigation and building-transfer regressions; no extra game client. */
@GameTestHolder("stardewcraft_animal_care_regressions")
@PrefixGameTestTemplate(false)
public final class LivestockCareRegressionGameTests {
    private static final String TEMPLATE = "construction_site";

    @GameTest(template = TEMPLATE)
    public static void replayAfterDeliveryDoesNotUndoCareOrResurrectSoldAnimal(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var data = new LivestockWorldData();
        var id = UUID.randomUUID();
        var paid = new LivestockRecord(id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Pip",
                data.allocateRandomId(), 5, LivestockCare.purchased());
        data.deliverPurchase(paid);
        var later = paid.withCare(6, paid.care().pet(false));
        data.put(later);
        var restored = LivestockWorldData.load(data.save(new CompoundTag(), registries), registries);
        restored.deliverPurchase(paid);
        h.assertTrue(restored.find(id).save().equals(later.save()), "A stale wallet receipt undid care");
        restored.remove(id);
        var sold = LivestockWorldData.load(restored.save(new CompoundTag(), registries), registries);
        sold.deliverPurchase(paid);
        h.assertTrue(sold.find(id) == null, "A stale wallet receipt resurrected a sold animal");
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void catalogGroupsVariantsWithoutRenamingResidents(GameTestHelper h) {
        var chicken = LivestockShop.catalogRow(LivestockSpecies.WHITE_CHICKEN);
        var cow = LivestockShop.catalogRow(LivestockSpecies.WHITE_COW);
        h.assertTrue(chicken.getString("NameKey").equals("livestock.stardewcraft.shop.chicken"), "Catalog promised a white chicken");
        h.assertTrue(cow.getString("NameKey").equals("livestock.stardewcraft.shop.cow"), "Catalog promised a single cow variant");
        var resident = new CompoundTag();
        LivestockUiData.describe(resident, LivestockSpecies.WHITE_CHICKEN);
        h.assertTrue(resident.getString("NameKey").equals("entity.stardewcraft.white_chicken"), "Resident lost its color");
        LivestockUiData.describe(resident, LivestockSpecies.DUCK);
        h.assertTrue(resident.getString("NameKey").equals(LivestockShop.catalogRow(LivestockSpecies.DUCK).getString("NameKey")),
                "Species without a shop override must keep their name");
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void shopTierUnlockStaysOnItsFarm(GameTestHelper h) {
        UUID upgraded = UUID.randomUUID(), basic = UUID.randomUUID();
        var homes = new net.minecraft.nbt.ListTag();
        var coop = new CompoundTag();
        coop.putUUID("Farm", upgraded);
        coop.putString("Family", LivestockSpecies.DUCK.family().toString());
        coop.putInt("Tier", LivestockSpecies.DUCK.minimumTier());
        homes.add(coop);
        var other = coop.copy();
        other.putUUID("Farm", basic);
        other.putInt("Tier", LivestockSpecies.WHITE_CHICKEN.minimumTier());
        homes.add(other);
        h.assertTrue(LivestockShop.unlockedFarms(homes, LivestockSpecies.DUCK).equals(java.util.Set.of(upgraded)),
                "A second farm borrowed the upgraded coop to unlock ducks");
        h.assertTrue(LivestockShop.unlockedFarms(homes, LivestockSpecies.WHITE_CHICKEN).size() == 2,
                "Both farms should still offer chickens");
        var rabbit = LivestockSpecies.RABBIT;
        h.assertTrue(rabbit.price() == 8000 && rabbit.minimumTier() == 3 && !rabbit.pregnancy()
                && LivestockShop.unlockedFarms(homes, rabbit).isEmpty(), "Big coop unlocked rabbits");
        coop.putInt("Tier", 3);
        h.assertTrue(LivestockShop.unlockedFarms(homes, rabbit).equals(java.util.Set.of(upgraded)),
                "Deluxe coop unlocked rabbits on the wrong farm");
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void rabbitLandsBeforeIdlingAndChangesRigAtGrowth(GameTestHelper h) {
        var rabbit = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        for (boolean baby : new boolean[]{true, false}) {
            rabbit.setAppearance(LivestockSpecies.RABBIT, baby);
            h.assertTrue(rabbit.asset().modelPath(baby).endsWith(baby ? "/baby_rabbit_v2.geo.json" : "/rabbit_v2.geo.json"),
                    "Wrong rabbit body");
            h.assertTrue(!rabbit.modelAnimation(false, 0).clip().equals("pet"), "Growth replayed petting");
            rabbit.setEating(true);
            h.assertTrue(rabbit.modelAnimation(false, 0).clip().equals("eat"), "Rabbit did not nibble");
            rabbit.reactToPet();
            h.assertTrue(rabbit.modelAnimation(false, 0).clip().equals("pet"), "Rabbit did not react");
            for (boolean fast : new boolean[]{false, true}) {
                var stride = new RabbitStride(baby);
                for (int tick = 0; tick < 4; tick++) stride.tick(fast ? .11 : .04);
                var moving = stride.sample(1);
                stride.tick(0);
                h.assertTrue(moving.clip().equals(fast ? "bound" : "hop") && stride.sample(1).time() > moving.time(),
                        "Rabbit snapped out of a jump");
                for (int tick = 0; tick < 18; tick++) stride.tick(0);
                h.assertTrue(stride.sample(1) == null, "Rabbit kept hopping in place");
                stride.tick(.12);
                stride.tick(8);
                h.assertTrue(stride.sample(1) == null, "Teleport triggered a jump");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void dinosaurHatchesGrownAndLaysEverySeventhFedMorning(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var species = LivestockSpecies.DINOSAUR;
            h.assertTrue(species.definition().incubationTime() == 18000, "Wrong dinosaur incubation time");
            var animal = f.animal(f.center).species(species).withCare(f.day - 1, LivestockCare.purchased());
            h.assertTrue(!animal.baby(), "Dinosaur hatched as a juvenile");
            var mob = f.projection(animal);
            h.assertTrue(mob.asset().modelPath(false).endsWith("/dinosaur_v2.geo.json"), "Wrong dinosaur body");
            mob.setEating(true);
            h.assertTrue(mob.modelAnimation(false, 0).clip().equals("eat"), "Missing dinosaur feeding");
            mob.reactToPet();
            h.assertTrue(mob.modelAnimation(false, 0).clip().equals("pet"), "Missing dinosaur pet reaction");
            h.assertTrue(LivestockMotion.DINOSAUR.adultStep(true, 1).clip().equals("quick"), "Wrong fast gait");
            for (int day = 1; day <= 14; day++) {
                var drops = new java.util.ArrayList<LivestockWorldData.Product>();
                animal = animal.withCare(f.day - 1, animal.care().graze(false, true).pet(species, false, false));
                animal = LivestockDayState.settle(f.level, f.home, animal, f.day, false, false, false, false,
                        com.stardew.craft.util.StardewDeterministicRandom.create(day, 3, 4), drops, 0);
                h.assertTrue(drops.size() == (day % 7 == 0 ? 1 : 0), "Wrong dinosaur yield on day " + day);
                if (!drops.isEmpty()) h.assertTrue(drops.getFirst().item().equals("stardewcraft:dinosaur_egg"),
                        "Dinosaur laid the wrong egg");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void rabbitMaturityIntervalLuckAndDoubleDrops(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var rabbit = f.animal(f.center).species(LivestockSpecies.RABBIT).cracker(true);
            var drops = new java.util.ArrayList<LivestockWorldData.Product>();
            for (int age = 4; age <= 9; age++) {
                rabbit = rabbit.withCare(f.day - 1, new LivestockCare(age, age, 1000, 255, 255,
                        age == 4 ? 10 : rabbit.care().daysSinceLay(), 0, true));
                drops.clear();
                rabbit = LivestockDayState.settle(f.level, f.home, rabbit, f.day, false, false, false, false,
                        com.stardew.craft.util.StardewDeterministicRandom.create(age, 3, 4), drops, 0);
                h.assertTrue(rabbit.baby() == (age < 5) && rabbit.produce().isEmpty(), "Wrong age or held product");
                h.assertTrue(drops.size() == (age == 5 || age == 9 ? 2 : 0), "Wrong rabbit drops at age " + (age + 1));
                if (!drops.isEmpty()) {
                    var a = drops.getFirst();
                    var b = drops.getLast();
                    h.assertTrue(!a.id().equals(b.id()) && a.item().equals(b.item()) && a.quality() == b.quality(),
                            "Double drops must be separate pickups of matching quality");
                }
            }
            // Hold every roll fixed between the two luck values. At least one roll
            // must cross the rabbit-specific threshold without changing delivery.
            rabbit = rabbit.cracker(false).withCare(f.day - 1, new LivestockCare(10, 10, 1000, 255, 255, 3, 0, true));
            boolean changed = false;
            for (int seed = 0; seed < 64 && !changed; seed++) {
                drops.clear();
                for (double luck : new double[]{-.1, .1})
                    LivestockDayState.settle(f.level, f.home, rabbit, f.day, false, false, false, false,
                            com.stardew.craft.util.StardewDeterministicRandom.create(seed, 3, 4), drops, luck);
                h.assertTrue(drops.size() == 2, "Expected one overnight pickup per roll");
                changed = drops.getFirst().item().equals("stardewcraft:wool")
                        && drops.getLast().item().equals("stardewcraft:rabbits_foot");
            }
            h.assertTrue(changed, "Luck did not change wool into a rabbit's foot");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void adultHenReactionsExpireAndLeaveOtherAppearancesAlone(GameTestHelper h) {
        var hen = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        hen.setAppearance(LivestockSpecies.WHITE_CHICKEN, false);
        String adult = hen.asset().modelPath(false);
        hen.setEating(true);
        h.assertTrue(hen.modelAnimation(false, 0).clip().equals("eat"), "Missing peck");
        hen.setEating(false);
        h.assertTrue(!hen.modelAnimation(false, 0).clip().equals("eat"), "Interrupted peck kept playing");
        hen.setEating(true);
        hen.reactToPet();
        h.assertTrue(hen.modelAnimation(false, 0).clip().equals("pet"), "Pet reaction should interrupt pecking");
        hen.setEating(false);
        hen.setAppearance(LivestockSpecies.WHITE_CHICKEN, true);
        h.assertTrue(!adult.equals(hen.asset().modelPath(true))
                        && java.util.Set.of("idle", "look", "chirp", "flutter").contains(hen.modelAnimation(false, 0).clip()),
                "Chick must keep its own model and clips");
        hen.setAppearance(LivestockSpecies.BROWN_CHICKEN, false);
        h.assertTrue(!adult.equals(hen.asset().modelPath(false)) && LivestockMotion.BROWN_HEN.adultStep(false, .25).clip().equals("walk"),
                "Brown hen must keep its own appearance and movement");
        hen.setAppearance(LivestockSpecies.WHITE_CHICKEN, false);
        hen.reactToPet();
        h.runAfterDelay(21, () -> {
            h.assertTrue(!hen.modelAnimation(false, 0).clip().equals("pet"), "Expired reaction replayed");
            h.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void blueChickenUnlockBelongsToTheBuyer(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "BlueOwner"));
            var member = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "BlueMember"));
            h.assertTrue(f.farms.addMember(f.owner, member.getUUID()), "Could not share the coop");
            var seen = EventSeenData.get(f.level);
            seen.markSeen(f.owner, "shane_blue_hens");
            try {
                h.assertTrue(seen.hasSeen(f.owner, "3900074"), "Shane event alias did not unlock the purchase condition");
                owner.getRandom().setSeed(917);
                member.getRandom().setSeed(917);
                var unlocked = new java.util.HashSet<String>();
                var locked = new java.util.HashSet<String>();
                for (int i = 0; i < 128; i++) {
                    unlocked.add(AnimalShopService.selectPurchasedAnimalType("white_chicken", owner));
                    locked.add(AnimalShopService.selectPurchasedAnimalType("white_chicken", member));
                }
                h.assertTrue(unlocked.equals(java.util.Set.of("white_chicken", "brown_chicken", "blue_chicken")),
                        "Wrong unlocked breeds " + unlocked);
                h.assertTrue(locked.equals(java.util.Set.of("white_chicken", "brown_chicken")),
                        "Owner event leaked to a farm member " + locked);
                h.assertTrue(LivestockSpecies.BLUE_CHICKEN.price() < 0, "Blue chicken became a separate shop entry");
            } finally {
                seen.clearSeen(f.owner, "3900074");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void blueChickPecksOnceAndSceneHensCanRepeat(GameTestHelper h) {
        var bird = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        bird.setAppearance(LivestockSpecies.BLUE_CHICKEN, true);
        bird.setEating(true);
        h.assertTrue(bird.asset().modelPath(true).endsWith("/blue_chick.geo.json")
                && bird.modelAnimation(false, 0).clip().equals("eat"), "Blue chick did not start its own peck");
        h.runAfterDelay(9, () -> {
            h.assertTrue(!bird.modelAnimation(false, 0).clip().equals("eat"), "Chick repeated a single serving");
            bird.setAppearance(LivestockSpecies.BLUE_CHICKEN, false);
            h.assertTrue(bird.asset().modelPath(false).endsWith("/blue_hen.geo.json")
                    && LivestockMotion.BLUE_HEN.idle(320, 0).clip().equals("cluck"), "Missing adult blue hen gesture");
            bird.scenePeck(true, true);
            h.runAfterDelay(32, () -> {
                var clip = bird.modelAnimation(false, 0);
                h.assertTrue(clip.clip().equals("eat") && clip.loop() && clip.time() > 1.4, "Scene stopped after one peck");
                bird.scenePeck(false, false);
                h.assertTrue(!bird.modelAnimation(false, 0).clip().equals("eat"), "Scene could not stop the loop");
                h.succeed();
            });
        });
    }

    @GameTest(template = TEMPLATE)
    public static void goldenEggFishingRollUsesFarmOwner(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var buyer = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "GoldAngler"));
            h.assertTrue(f.farms.addMember(f.owner, buyer.getUUID()), "Could not share farm");
            var owner = PlayerDataManager.getPlayerData(f.owner);
            var manager = new com.stardew.craft.fishing.data.TreasureLootManager();
            manager.loadFromBundledData();
            try {
                var angler = PlayerDataManager.getPlayerData(buyer);
                angler.addSpecialItem("stardewcraft:neptunes_glaive");
                angler.addSpecialItem("stardewcraft:broken_trident");
                // Find an equipment roll that yields the egg from the bundled normal and golden treasure
                // queries, then replay the same roll before perfection and at zero water distance.
                for (boolean golden : List.of(false, true)) {
                    owner.addMailFlag("Farm_Eternal");
                    int seed = -1;
                    for (int s = 0; s < 50_000 && seed < 0; s++) if (hasGoldenEgg(manager, buyer, golden, s, 5)) seed = s;
                    h.assertTrue(seed >= 0, "Eligible equipment rolls never yield the egg, golden=" + golden);
                    h.assertTrue(!hasGoldenEgg(manager, buyer, golden, seed, 0), "Zero water distance yielded a golden egg");
                    owner.removeMailFlag("Farm_Eternal");
                    h.assertTrue(!hasGoldenEgg(manager, buyer, golden, seed, 5), "Egg appeared before perfection");
                }
            } finally {
                owner.removeMailFlag("Farm_Eternal");
            }
        }
        h.succeed();
    }

    private static boolean hasGoldenEgg(com.stardew.craft.fishing.data.TreasureLootManager manager,
            net.minecraft.server.level.ServerPlayer buyer, boolean golden, int seed, int depth) {
        return manager.generateTreasure(10, golden, net.minecraft.util.RandomSource.create(seed), depth, 0, buyer)
                .stream().anyMatch(stack -> stack.is(com.stardew.craft.item.ModItems.GOLDEN_EGG.get()));
    }

    @GameTest(template = TEMPLATE)
    public static void goldenEggUsesFarmOwnerAtMarnieAndBuyerAtQi(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var buyer = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "GoldMember"));
            h.assertTrue(f.farms.addMember(f.owner, buyer.getUUID()), "Could not share farm");
            var owner = PlayerDataManager.getPlayerData(f.owner);
            var member = PlayerDataManager.getPlayerData(buyer);
            var marnie = ShopRegistry.get("AnimalShop");
            var qi = ShopRegistry.get("QiGemShop");
            String egg = "stardewcraft:golden_egg";
            var qiEgg = qi.items().stream().filter(e -> egg.equals(e.itemId())).findFirst().orElseThrow();
            try {
                for (int flags = 0; flags < 4; flags++) {
                    boolean shared = (flags & 2) != 0;
                    boolean personal = (flags & 1) != 0;
                    if (shared) owner.addMailFlag("Farm_Eternal"); else owner.removeMailFlag("Farm_Eternal");
                    if (personal) member.addMailFlag("Farm_Eternal"); else member.removeMailFlag("Farm_Eternal");
                    var rows = ShopRegistry.getFilteredItemsForPlayer("AnimalShop", marnie, buyer).stream()
                            .filter(e -> egg.equals(e.itemId())).toList();
                    h.assertTrue(shared ? rows.size() == 1 && rows.getFirst().price() == 100000 : rows.isEmpty(),
                            "Marnie must use the buyer's farm owner, flags=" + flags);
                    h.assertTrue(ShopEntryAvailabilityService.evaluate(buyer, "QiGemShop", qiEgg).satisfied() == personal,
                            "Qi must check the buyer, flags=" + flags);
                }
            } finally {
                owner.removeMailFlag("Farm_Eternal");
                member.removeMailFlag("Farm_Eternal");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void voidEggHatchesItsOwnBreedAndBothAgesPeckOnce(GameTestHelper h) {
        checkSpecialChicken(h, LivestockSpecies.VOID_CHICKEN, "void", com.stardew.craft.item.ModItems.VOID_EGG.get());
    }

    @GameTest(template = TEMPLATE)
    public static void goldenEggHatchesItsOwnBreedAndBothAgesPeckOnce(GameTestHelper h) {
        checkSpecialChicken(h, LivestockSpecies.GOLDEN_CHICKEN, "golden", com.stardew.craft.item.ModItems.GOLDEN_EGG.get());
    }

    private static void checkSpecialChicken(GameTestHelper h, LivestockSpecies breed, String skin, net.minecraft.world.item.Item item) {
        var egg = LivestockProducts.stack(breed.normal(), 1, 0);
        h.assertTrue(egg.is(item) && breed.price() < 0
                && breed == LivestockSpecies.parse(com.stardew.craft.blockentity.IncubatorBlockEntity.resolveAnimalTypeId(egg)),
                skin + " egg must hatch its own breed without direct livestock sales");
        var chick = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        var hen = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        chick.setAppearance(breed, true);
        hen.setAppearance(breed, false);
        h.assertTrue(chick.asset().modelPath(true).endsWith("/" + skin + "_chick.geo.json")
                && hen.asset().modelPath(false).endsWith("/" + skin + "_hen.geo.json")
                && LivestockMotion.forAnimal(breed, false).idle(320, 0).clip().equals("rest"), "Missing chicken appearance");
        for (var bird : List.of(chick, hen)) {
            bird.setEating(true);
            h.assertTrue(bird.modelAnimation(false, 0).clip().equals("eat"), "Missing peck");
        }
        h.runAfterDelay(9, () -> {
            for (var bird : List.of(chick, hen))
                h.assertTrue(!bird.modelAnimation(false, 0).clip().equals("eat"), "Single peck ran past its clip");
            h.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void brownChickenGrowthUsesOwnClipsAndEggs(GameTestHelper h) {
        var bird = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        var brown = LivestockSpecies.BROWN_CHICKEN;
        bird.setAppearance(brown, true);
        h.assertTrue(bird.asset().modelPath(true).endsWith("/brown_chick.geo.json")
                && LivestockMotion.BROWN_CHICK.idle(326, 0).clip().equals("stretch"), "Missing brown chick stretch");
        bird.reactToPet();
        bird.setAppearance(brown, false);
        bird.setEating(true);
        h.assertTrue(bird.asset().modelPath(false).endsWith("/brown_hen.geo.json")
                && bird.modelAnimation(false, 0).clip().equals("eat"), "Growth kept chick reaction or model");
        h.assertTrue(LivestockMotion.BROWN_HEN.adultStep(true, .25).clip().equals("follow"), "Wrong fast gait");
        for (var breed : List.of(brown, LivestockSpecies.BLUE_CHICKEN, LivestockSpecies.WHITE_CHICKEN)) {
            var expected = breed == brown ? brown : LivestockSpecies.WHITE_CHICKEN;
            for (var item : List.of(breed.normal(), breed.deluxe())) {
                var egg = LivestockProducts.stack(item, 1, 0);
                var hatch = com.stardew.craft.blockentity.IncubatorBlockEntity.resolveAnimalTypeId(egg);
                h.assertTrue(LivestockSpecies.parse(hatch) == expected, "Wrong hatch for " + item);
            }
        }
        h.runAfterDelay(24, () -> {
            h.assertTrue(bird.modelAnimation(false, 0).clip().equals("eat"), "Brown hen lost the second peck");
            bird.updateRest(true);
            h.runAfterDelay(21, () -> {
                h.assertTrue(bird.modelAnimation(false, 0).clip().equals("settle"), "Sleep cut the last settling frames");
                h.runAfterDelay(2, () -> {
                    h.assertTrue(bird.modelAnimation(false, 0).clip().equals("sleep"), "Hen never settled");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = TEMPLATE)
    public static void chickReactionsAndSleepSurviveTheRightTransitions(GameTestHelper h) {
        var chick = com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get().create(h.getLevel());
        chick.setAppearance(LivestockSpecies.WHITE_CHICKEN, true);
        h.assertTrue(!chick.asset().modelPath(true).equals(LivestockSpecies.DUCK.asset().modelPath(true)),
                "Yellow chick must not replace the duckling");
        chick.setEating(true);
        h.assertTrue(chick.modelAnimation(false, 0).clip().equals("eat"), "Chick did not peck");
        chick.reactToPet();
        chick.setAppearance(LivestockSpecies.WHITE_CHICKEN, true);
        h.assertTrue(chick.modelAnimation(false, 0).clip().equals("pet"), "Routine refresh cancelled petting");
        chick.updateRest(true);
        h.assertTrue(chick.modelAnimation(false, 0).clip().equals("settle"), "Bedtime did not interrupt petting");
        h.runAfterDelay(18, () -> {
            h.assertTrue(chick.modelAnimation(false, 0).clip().equals("sleep"), "Chick missed its shorter settle timing");
            chick.updateRest(false);
            h.assertTrue(chick.modelAnimation(false, 0).clip().equals("wake"), "Chick skipped waking");
            h.runAfterDelay(18, () -> {
                h.assertTrue(!chick.modelAnimation(false, 0).clip().equals("wake"), "Chick stayed in wake");
                chick.reactToPet();
                chick.setAppearance(LivestockSpecies.WHITE_CHICKEN, false);
                h.assertTrue(!chick.modelAnimation(false, 0).clip().equals("pet"), "Growth replayed a chick reaction");
                h.succeed();
            });
        });
    }

    @GameTest(template = TEMPLATE)
    public static void dairyBreedsKeepTheirCoatsAndGaitsAcrossGrowth(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            for (var species : List.of(LivestockSpecies.WHITE_COW, LivestockSpecies.BROWN_COW, LivestockSpecies.GOAT)) {
                var young = f.animal(f.center).species(species).withCare(f.day, LivestockCare.purchased());
                var entity = LivestockProjection.create(f.level, young);
                h.assertTrue(entity instanceof LivestockEntity, "Fell back to the legacy entity for " + species);
                var mob = (LivestockEntity) entity;
                LivestockProjection.refresh(mob, young);
                String calf = species == LivestockSpecies.GOAT ? "baby_goat" : species.id().replace("_cow", "_calf");
                h.assertTrue(mob.isBaby() && mob.asset().modelPath(true).endsWith("/" + calf + "_v2.geo.json"),
                        "Wrong juvenile model for " + species);
                mob.reactToHarvest();
                h.assertTrue(!mob.inHarvestAnimation(), "Juvenile accepted a milk animation");
                mob.reactToPet();
                var adult = young.withCare(f.day, new LivestockCare(species.matureDays(), 10, 0, 255, 255, 0, 0, false));
                LivestockProjection.refresh(mob, adult);
                h.assertTrue(!mob.isBaby() && mob.asset().modelPath(false).endsWith("/" + species.id() + "_v2.geo.json")
                        && !mob.modelAnimation(false, 0).clip().equals("pet"), "Growth kept the wrong body or reaction");
                for (boolean baby : List.of(true, false)) {
                    var motion = LivestockMotion.forAnimal(species, baby);
                    h.assertTrue(motion.adultStep(true, .5).clip().equals("quick"), "Missing fast gait for " + species);
                }
                mob.setEating(true);
                h.assertTrue(mob.modelAnimation(false, 0).clip().equals("graze"), "Missing pasture animation");
                mob.reactToHarvest();
                h.assertTrue(mob.modelAnimation(false, 0).clip().equals("milk"), "Missing milk animation");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void barnToolCostsCapacityAndRecovery(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "MilkFarmer"));
            var stats = PlayerDataManager.getPlayerData(player);
            var inv = player.getInventory();
            var cow = f.animal(f.center).species(LivestockSpecies.WHITE_COW).cracker(true).produce("large_milk")
                    .withCare(f.clock.getAbsoluteDay(), new LivestockCare(12, 12, 998, 255, 255, 0, 4, true));
            f.data.put(cow);
            var mob = f.projection(cow);
            stats.setEnergy(3);
            inv.setItem(0, new ItemStack(ModItems.MILK_PAIL.get()));
            LivestockProducts.interact(player, mob);
            h.assertTrue(stats.getEnergy() == 3 && f.data.find(cow.id()) == cow, "Exhaustion consumed milk or energy");
            stats.setEnergy(40);
            inv.setItem(0, new ItemStack(ModItems.SHEARS.get()));
            LivestockProducts.interact(player, mob);
            h.assertTrue(stats.getEnergy() == 40 && f.data.find(cow.id()) == cow, "Wrong tool changed the cow");
            inv.setItem(0, new ItemStack(ModItems.MILK_PAIL.get()));
            int capacity = com.stardew.craft.inventory.FarmBackpack.capacity(player);
            for (int i = 1; i < capacity; i++) inv.setItem(i, new ItemStack(Blocks.STONE));
            var milk = LivestockProducts.stack("large_milk", 1, 4);
            int limit = Math.min(inv.getMaxStackSize(), milk.getMaxStackSize());
            inv.setItem(1, milk.copyWithCount(limit - 1));
            LivestockProducts.interact(player, mob);
            h.assertTrue(!mob.inHarvestAnimation(), "Failed delivery played milking");
            h.assertTrue(stats.getEnergy() == 36 && inv.getItem(1).getCount() == limit - 1
                    && f.data.find(cow.id()) == cow, "Full bag partially took the double harvest");
            inv.setItem(2, ItemStack.EMPTY);
            var before = player.getPersistentData().copy();
            LivestockProducts.interact(player, mob);
            h.assertTrue(mob.modelAnimation(false, 0).clip().equals("milk"), "Successful harvest skipped milking");
            var after = f.data.find(cow.id());
            h.assertTrue(after.produce().isEmpty() && after.care().friendship() == 1000 && stats.getEnergy() == 32,
                    "Successful milking did not update the cow and energy together");
            h.assertTrue(inv.getItem(1).getCount() == limit && ItemStack.matches(inv.getItem(2), milk),
                    "Double iridium milk lost quantity or quality");
            LivestockProducts.interact(player, mob);
            h.assertTrue(stats.getEnergy() == 28 && stats.getSkillExperience(SkillType.FARMING) == 5
                    && stats.getAnimalProductsCollectedTotal() == 2 && stats.getStat("cowMilkProduced") == 2,
                    "Empty repeat attempt or double yield gave incorrect rewards");
            var registry = f.level.registryAccess();
            var restored = LivestockWorldData.load(f.data.save(new CompoundTag(), registry), registry);
            inv.clearContent();
            player.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            player.getPersistentData().merge(before);
            restored.pickups.deliver(player);
            restored.pickups.deliver(player);
            h.assertTrue(inv.countItem(milk.getItem()) == 2 && stats.getStat("cowMilkProduced") == 2
                    && stats.getSkillExperience(SkillType.FARMING) == 5, "Inventory replay duplicated tool rewards");
            inv.clearContent();
            stats.lastFloorPickup(null);
            stats.setStat("cowMilkProduced", 0);
            stats.setSkillExperience(SkillType.FARMING, 0);
            restored.pickups.deliver(player);
            h.assertTrue(inv.isEmpty() && stats.getSkillExperience(SkillType.FARMING) == 5
                    && stats.getStat("cowMilkProduced") == 2, "Stats replay delivered milk again or lost the stat filter");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "animal_night")
    public static void strandedLossIsFarmScopedAndCannotReplay(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var farm = f.farm.getInstanceId();
            int day = 10;
            while (com.stardew.craft.util.StardewDeterministicRandom.create(farm.getLeastSignificantBits(), day, 0).nextDouble() < .5
                    || com.stardew.craft.util.StardewDeterministicRandom.create(f.level.getSeed(), day, 0).nextDouble() < .5) day++;
            var outside = new LivestockLocation(f.outside(), f.home.anchor(), true, day * 144 + 36, true);
            var first = f.animal(f.outside()).rename("Pip").at(outside);
            first = first.withCare(day, first.care());
            var second = f.animal(f.outside()).rename("Sunny").at(outside);
            second = second.withCare(day, second.care());
            var inside = f.animal(f.center);
            f.data.put(first);
            f.data.put(second);
            f.data.put(inside);
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), first.id(), f.home.id(), false, 0,
                    "egg_white", 1, f.center.east());
            f.data.product(egg);
            f.data.birthDay(farm, day - 1);
            f.data.outdoorsAllowed(f.home.id(), false);
            h.assertTrue(LivestockNights.settle(f.level, f.farm, day, false) == null
                    && f.data.find(first.id()) != null, "A higher-priority night still took an animal");
            f.data.birthDay(farm, day - 1);
            f.data.outdoorsAllowed(f.home.id(), true);
            h.assertTrue(LivestockNights.settle(f.level, f.farm, day, true) == null,
                    "Open door allowed an attack");
            f.data.birthDay(farm, day - 1);
            f.data.outdoorsAllowed(f.home.id(), false);
            var bird = f.projection(first);
            f.level.addFreshEntity(bird);
            var lost = LivestockNights.settle(f.level, f.farm, day, true);
            h.assertTrue("Pip".equals(lost) && f.data.find(first.id()) == null && bird.isRemoved(),
                    "Did not retire the first stranded resident");
            LivestockNights.settle(f.level, f.farm, day, true);
            var saved = f.data.save(new net.minecraft.nbt.CompoundTag(), f.level.registryAccess());
            var restored = LivestockWorldData.load(saved, f.level.registryAccess());
            h.assertTrue(restored.birthDay(farm) == day && restored.find(first.id()) == null
                    && restored.find(second.id()).extra().getInt("MoodMessage") == 5
                    && restored.find(inside.id()).extra().getInt("MoodMessage") != 5 && restored.egg(egg.id()) != null,
                    "Replay changed another resident, indoor mood or existing produce");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void truffleCrabReplacesOnlyTheLooseFind(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var pos = f.outside();
            var base = f.animal(pos);
            f.clock.setCurrentTime(600);
            long seed = 1;
            while (com.stardew.craft.util.StardewDeterministicRandom.create(seed,
                    f.clock.getAbsoluteDay(), 1000).nextDouble() >= .002) seed++;
            var pig = new LivestockRecord(base.id(), f.owner, base.farm(), base.home(), base.name(), seed * 2,
                    f.day, new LivestockCare(20, 20, 0, 255, 255, 0, 0, true))
                    .species(LivestockSpecies.PIG).produce("truffle");
            f.data.put(pig);
            var stats = PlayerDataManager.getPlayerData(f.owner);
            int before = stats.getStat("trufflesFound");
            h.assertTrue(LivestockTruffles.dig(f.level, pig, f.home, pos), "Rare dig failed");
            var crabs = f.level.getEntitiesOfClass(com.stardew.craft.entity.monster.RockCrabEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(4), crab -> crab.truffle());
            h.assertTrue(crabs.size() == 1 && crabs.getFirst().disguised() && crabs.getFirst().isPersistenceRequired(),
                    "Rare dig did not leave one persistent disguised crab");
            h.assertTrue(f.data.eggs().stream().noneMatch(e -> pig.id().equals(e.animal()))
                    && stats.getStat("trufflesFound") == before, "Crab also awarded a loose truffle");
            crabs.getFirst().discard();
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_pig_dig", template = TEMPLATE, timeoutTicks = 300)
    public static void pigFinishesOnLastFrameAndCannotDigAfterMoving(GameTestHelper h) {
        var f = new Fixture(h, PrefabDefinitions.BARN);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var pos = f.outside();
                var pig = f.animal(pos).species(LivestockSpecies.PIG)
                        .withCare(f.day, new LivestockCare(20, 20, 0, 255, 255, 0, 0, true)).produce("truffle");
                var stats = PlayerDataManager.getPlayerData(pig.owner());
                int before = stats.getStat("trufflesFound");
                // Choose an ordinary truffle roll regardless of the global animal ID sequence.
                int minute = 600;
                while (com.stardew.craft.util.StardewDeterministicRandom.create(pig.randomId() / 2,
                        f.clock.getAbsoluteDay(), minute / 60 * 100 + minute % 60).nextDouble() < .002) minute++;
                f.clock.setCurrentTime(minute);
                f.data.outdoorsAllowed(f.home.id(), true);
                f.data.put(pig);
                var mob = f.projection(pig);
                var brain = new LivestockBrain(mob);
                h.assertTrue(LivestockTruffles.eligible(f.level, pig, f.home, pos), "Pig cannot dig on the test pasture");
                h.assertTrue(!LivestockTruffles.eligible(f.level, pig.withCare(f.day, LivestockCare.purchased()), f.home, pos),
                        "Piglet could dig");
                mob.tickCount = 20;
                brain.startDig();
                mob.moveTo(pos.getX() + 1.5, pos.getY(), pos.getZ() + .5);
                mob.tickCount++;
                brain.tick();
                h.assertTrue(!mob.modelAnimation(false, 0).clip().equals("dig"), "Moved pig continued digging");
                mob.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                mob.setYRot(0);
                mob.tickCount = 60;
                brain.startDig();
                h.assertTrue(mob.modelAnimation(false, 0).clip().equals("dig"), "Pig grazed instead of digging");
                for (int tick = 61; tick < 90; tick++) { mob.tickCount = tick; brain.tick(); }
                h.assertTrue(!f.data.find(pig.id()).produce().isEmpty(), "Early dig settlement");
                mob.tickCount = 90;
                brain.tick();
                h.assertTrue(f.data.find(pig.id()).produce().isEmpty()
                        && f.data.eggs().stream().filter(e -> pig.id().equals(e.animal()) && pos.south().equals(e.position())).count() == 1
                        && mob.modelAnimation(false, 0).clip().equals("snout_lift"), "Missing final-frame truffle or lift");
                h.assertTrue(!LivestockTruffles.dig(f.level, pig, f.home, pos), "Stale dig repeated the spent opportunity");
                var find = f.data.eggs().stream().filter(e -> pig.id().equals(e.animal())).findFirst().orElseThrow();
                var pickup = f.level.getEntity(find.id());
                h.assertTrue(pickup instanceof LivestockProductEntity, "Truffle was invisible until the periodic projection");
                LivestockFloor.sync(f.level, find);
                h.assertTrue(f.level.getEntity(find.id()) == pickup, "Projection replaced a live truffle");
                h.assertTrue(stats.getStat("trufflesFound") == before + 1, "Count the find once, before pickup");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void ostrichesStandToSleepAndBendToFeed(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            for (int age : new int[]{0, 7}) {
                var bird = f.projection(f.animal(f.center).species(LivestockSpecies.OSTRICH)
                        .withCare(f.day, new LivestockCare(age, age, 0, 255, 255, 0, 0, true)));
                boolean young = age == 0;
                h.assertTrue(bird.isBaby() == young && bird.asset().modelPath(young)
                        .endsWith(young ? "/baby_ostrich_v2.geo.json" : "/ostrich_v2.geo.json"), "Wrong ostrich age");
                var motion = LivestockMotion.forAnimal(LivestockSpecies.OSTRICH, young);
                bird.setEating(true);
                h.assertTrue(bird.modelAnimation(false, 0).clip().equals("lower")
                        && motion.ostrichFeed(1.1, false).clip().equals("eat")
                        && motion.ostrichFeed(2, false).clip().equals("raise")
                        && motion.ostrichFeed(motion.grazingSeconds() - .1, false).clip().equals("swallow"), "Broken feeding sequence");
                bird.updateRest(true);
                h.assertTrue(bird.modelAnimation(false, 0).clip().equals("doze"), "Ostrich crouched at bedtime");
                bird.updateRest(false);
                h.assertTrue(bird.modelAnimation(false, 0).clip().equals("alert"), "Wrong wake pose");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void goatMilkAndShearingRespectOwnershipAndMaturity(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "BarnOwner"));
            var guest = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "BarnVisitor"));
            var stats = PlayerDataManager.getPlayerData(owner);
            var visitor = PlayerDataManager.getPlayerData(guest);
            visitor.setEnergy(50);
            for (var species : List.of(LivestockSpecies.GOAT, LivestockSpecies.SHEEP)) {
                boolean sheep = species == LivestockSpecies.SHEEP;
                var tool = sheep ? ModItems.SHEARS.get() : ModItems.MILK_PAIL.get();
                owner.getInventory().setItem(0, new ItemStack(tool));
                guest.getInventory().setItem(0, new ItemStack(tool));
                stats.setEnergy(50);
                var young = f.animal(f.center).species(species).withCare(f.day, LivestockCare.purchased());
                f.data.put(young);
                var mob = f.projection(young);
                LivestockProducts.interact(owner, mob);
                h.assertTrue(stats.getEnergy() == 46 && !mob.inHarvestAnimation(), "Incorrect juvenile tool attempt");
                var adult = young.withCare(f.day, new LivestockCare(20, 20, 500, 255, 255, 0, 2, true))
                        .produce(sheep ? "wool" : "large_goat_milk");
                f.data.put(adult);
                mob.refresh(adult);
                LivestockProducts.interact(guest, mob);
                h.assertTrue(visitor.getEnergy() == 50 && f.data.find(adult.id()) == adult,
                        "Unauthorized tool use changed the harvest");
                LivestockProducts.interact(owner, mob);
                h.assertTrue(stats.getEnergy() == 42 && f.data.find(adult.id()).produce().isEmpty()
                        && f.data.find(adult.id()).care().friendship() == 505, "Tool did not collect from " + species);
                h.assertTrue(owner.getInventory().countItem(sheep ? ModItems.WOOL.get() : ModItems.LARGE_GOAT_MILK.get()) == 1,
                        "Missing barn product");
                h.assertTrue(mob.inHarvestAnimation() && mob.modelAnimation(false, 0).clip().equals(sheep ? "shear" : "milk"),
                        "Missing tool animation");
                if (sheep) {
                    long now = f.level.getGameTime();
                    h.assertTrue(mob.assetAt(now + 9).modelPath(false).endsWith("/sheep_v2.geo.json")
                            && mob.assetAt(now + 10).texturePath(false).endsWith("/sheared_sheep_v2.png"),
                            "Fleece did not switch at the bottom of the shearing pose");
                    var saved = f.data.find(adult.id());
                    var loaded = (LivestockEntity) LivestockProjection.create(f.level, saved);
                    loaded.refresh(saved);
                    h.assertTrue(!loaded.inHarvestAnimation() && loaded.asset() == mob.assetAt(now + 24),
                            "Reload replayed shearing or restored wool");
                    loaded.refresh(adult);
                    h.assertTrue(loaded.asset() == mob.assetAt(now), "Regrowth did not restore fleece");
                    loaded.refresh(saved);
                    h.assertTrue(loaded.asset() == mob.assetAt(now + 10) && !loaded.inHarvestAnimation(),
                            "Automatic collection replayed manual shearing");
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void sheepSpeedBonusUsesFriendshipBeforeMissedPetPenalty(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var animal = f.animal(f.center).species(LivestockSpecies.SHEEP)
                    .withCare(f.clock.getAbsoluteDay() - 1, new LivestockCare(10, 10, 900, 255, 255, 1, 0, false));
            var products = new java.util.ArrayList<LivestockWorldData.Product>();
            var settled = LivestockDayState.settle(f.level, f.home, animal, f.clock.getAbsoluteDay(), false, false, false, false,
                    com.stardew.craft.util.StardewDeterministicRandom.create(2, 3, 4), products, 0);
            h.assertTrue(settled.care().friendship() == 894, "Missed pet penalty changed");
            h.assertTrue(!settled.produce().isEmpty(), "Sheep lost today's speed bonus when missed pet penalty crossed 900 friendship");
            h.succeed();
        }
    }

    @GameTest(batch = "animal_care_high_coop", template = TEMPLATE, timeoutTicks = 240)
    public static void highFarmFloorsAndOverlappingSavedResidents(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try {
                var high = new BlockPos(f.center.getX(), f.farm.getFarmBoundsMax().getY() + 3, f.center.getZ());
                f.level.setBlock(high.below(), Blocks.STONE.defaultBlockState(), 3);
                h.assertTrue(!f.farm.contains(high) && LivestockOutdoors.standable(f.level, f.farm, high),
                        "Terrain schematic ceiling trapped livestock in a legal elevated coop");
                h.assertTrue(!f.farm.containsColumn(f.farm.getFarmBoundsMin().west()), "Farm boundary leaked west");
                var pos = LivestockHomes.spawn(f.level, f.home);
                var adult = f.animal(pos);
                var chick = f.animal(pos).withCare(f.clock.getAbsoluteDay(), LivestockCare.purchased());
                f.data.put(adult);
                f.data.put(chick);
                LivestockService.project(f.level.getServer());
                var first = f.level.getEntity(adult.id());
                var second = f.level.getEntity(chick.id());
                h.assertTrue(first != null && second != null && !first.getBoundingBox().intersects(second.getBoundingBox()),
                        "Two reloaded residents appeared inside each other");
                for (var entity : java.util.List.of(first, second)) {
                    h.assertTrue(f.data.find(entity.getUUID()).location().position().equals(entity.blockPosition()),
                            "Corrected resident position was not persisted");
                }
            } finally {
                f.close();
            }
        }).thenSucceed();
    }

    @GameTest(batch = "animal_care_door", template = TEMPLATE, timeoutTicks = 240)
    public static void closingChecksActualResidentsEvenWhenTheCountIsUnchanged(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var a = f.animal(f.outside());
                var b = f.animal(f.center.south(2));
                f.data.put(a);
                f.data.put(b);
                var shown = LivestockOutdoors.outsideResidents(f.level, f.home);
                h.assertTrue(shown.equals(java.util.Set.of(a.id())), "Missing offscreen resident");
                h.assertTrue(!LivestockOutdoors.changeDoor(f.level, f.home, true, shown, false),
                        "An ordinary click locked out a resident");
                var first = f.projection(a);
                var second = f.projection(b);
                h.assertTrue(f.level.addFreshEntity(first) && f.level.addFreshEntity(second), "Missing live residents");
                first.moveTo(b.location().position().getCenter());
                second.moveTo(a.location().position().getCenter());
                var current = LivestockOutdoors.outsideResidents(f.level, f.home);
                h.assertTrue(current.equals(java.util.Set.of(b.id())), "Saved positions overrode live residents");
                h.assertTrue(!LivestockOutdoors.changeDoor(f.level, f.home, true, shown, true)
                        && f.data.outdoorsAllowed(f.home.id()), "Old confirmation locked out a different resident");
                h.assertTrue(LivestockOutdoors.changeDoor(f.level, f.home, true, current, true)
                        && !f.data.outdoorsAllowed(f.home.id()), "Explicit close failed");
                h.assertTrue(!LivestockOutdoors.changeDoor(f.level, f.home, true, current, true)
                        && !f.data.outdoorsAllowed(f.home.id()), "Stale action toggled the door again");
                h.assertTrue(LivestockOutdoors.changeDoor(f.level, f.home, false, current, false), "Reopening required confirmation");
                second.moveTo(f.center.west(2).getCenter());
                h.assertTrue(LivestockOutdoors.changeDoor(f.level, f.home, true, java.util.Set.of(), false),
                        "Closing an empty yard should take one click");
            }
        }).thenSucceed();
    }

    @GameTest(batch = "animal_care_aisle", template = TEMPLATE, timeoutTicks = 260)
    public static void equipmentIsNotFloorAndClosingDoorCancelsTheRoute(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var start = f.center.south(2);
                var obstacle = start.east(2);
                var target = start.east(6);
                f.level.setBlock(obstacle, ModBlocks.AUTO_GRABBER.get().defaultBlockState(), 3);
                h.assertTrue(!LivestockHomes.safe(f.level, f.home.claim(), obstacle.above())
                        && !LivestockOutdoors.standable(f.level, f.farm, obstacle.above()),
                        "Collector lid was treated as a floor");
                var animal = f.animal(start);
                f.data.put(animal);
                var bird = f.projection(animal);
                h.assertTrue(f.level.addFreshEntity(bird), "Could not insert hen");
                h.assertTrue(LivestockOutdoors.navigate(bird, f.farm, f.home, target, true),
                        "Equipment hid a usable aisle");
                var path = bird.getNavigation().getPath();
                for (int i = 0; i < path.getNodeCount(); i++) {
                    var node = path.getNode(i).asBlockPos();
                    h.assertTrue(!node.equals(obstacle) && !node.equals(obstacle.above()), "Route climbed the collector");
                }
                LivestockOutdoors.setDoor(f.level, f.home, false);
                h.assertTrue(bird.getNavigation().isDone() && !LivestockOutdoors.mayLeave(f.level, f.home.id()),
                        "Closing the door left the outbound route running");
                f.level.setBlock(obstacle, Blocks.STONE.defaultBlockState(), 3);
                h.assertTrue(LivestockOutdoors.standable(f.level, f.farm, obstacle.above()),
                        "Ordinary terrain steps should stay walkable");
            }
        }).thenSucceed();
    }

    @GameTest(batch = "animal_care_shared_silo", template = TEMPLATE)
    public static void olderMorningGetsLastHayBeforeAnotherHousesNextRefill(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var first = f.deluxe(f.home);
            var second = f.deluxe(f.secondCoop());
            int today = f.clock.getAbsoluteDay();
            var farm = f.farm.getInstanceId();
            var a = f.animal(first.manager().south());
            var b = new LivestockRecord(UUID.randomUUID(), f.owner, farm, second.id(), "Second",
                    f.data.allocateRandomId(), today - 2, a.care());
            f.data.put(a);
            f.data.put(b);
            // The first house already finished yesterday and has one portion left.
            // The second is still owed yesterday's refill, which should feed it today.
            f.data.prepare(new LivestockWorldData.Batch(first.id(), List.of(), List.of(), List.of(),
                    List.of(), farm, 1, today - 1, Map.of()));
            f.data.finish();
            var trough = first.manager().offset(-3, 0, -3);
            ((com.stardew.craft.blockentity.AutoFeedTroughBlockEntity) f.level.getBlockEntity(trough)).setHayPresent(true);
            LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.hay(farm) == 0 && !LivestockService.hasHay(f.level, trough, false),
                    "The first house spent the last portion one day too early");
            h.assertTrue(f.data.find(a.id()).care().age() == a.care().age() + 1
                    && f.data.find(b.id()).care().age() == b.care().age() + 1,
                    "Both hens should have eaten once");
            h.assertTrue(f.data.feedDay(first.id()) == today && f.data.feedDay(second.id()) == today,
                    "Catch-up did not reach the same morning in both houses");
            var residents = f.data.all();
            var eggs = f.data.eggs();
            LivestockService.onNewDay(f.level);
            h.assertTrue(residents.equals(f.data.all()) && eggs.equals(f.data.eggs()) && f.data.hay(farm) == 0,
                    "Rechecking the morning changed residents, eggs or hay");
            // A migrated resident can lag behind an already refilled house. Settling
            // its older day must not reopen today's refill and spend newly stored hay.
            f.data.put(new LivestockRecord(UUID.randomUUID(), f.owner, farm, first.id(), "Late import",
                    f.data.allocateRandomId(), today - 2, a.care()));
            f.data.hay(farm, 2);
            LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.feedDay(first.id()) == today && f.data.hay(farm) == 2,
                    "An older resident rewound the refill date and spent new hay");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_repair", template = TEMPLATE)
    public static void missingTroughDoesNotStopAnotherFarmsMorning(GameTestHelper h) {
        try (var broken = new Fixture(h); var healthy = new Fixture(h)) {
            var server = broken.level.getServer();
            var data = broken.data;
            var farm = broken.farm.getInstanceId();
            var day = broken.clock.getAbsoluteDay();
            var pos = broken.trough();
            broken.fill();
            var facility = com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.resolve(broken.level, pos);
            var plan = facility.plan(facility.access().withHay(facility.access().snapshot(), 0));
            data.hay(farm, 7);
            data.prepare(new LivestockWorldData.Batch(broken.home.id(), List.of(), List.of(), List.of(pos),
                    List.of(), farm, 6, day, Map.of(pos, plan)));
            broken.level.removeBlock(pos, false);
            var second = broken.secondCoop();
            var waiting = broken.animal(second.manager().east(6));
            waiting = new LivestockRecord(waiting.id(), broken.owner, farm, second.id(), "Waiting", waiting.randomId(),
                    day - 1, waiting.care(), new LivestockLocation(second.manager().east(6), second.anchor(), true,
                    day * 144 + 36, false), waiting.species(), "", false, true);
            data.put(waiting);
            ((FeedTroughBlockEntity) broken.level.getBlockEntity(second.manager().offset(-3, 0, -3))).setHayPresent(true);
            var hen = healthy.animal(healthy.center.south());
            data.put(hen);
            healthy.fill();
            LivestockService.onNewDay(healthy.level, 1020);
            var saved = LivestockWorldData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(saved.earlyBedtime(day) && saved.find(waiting.id()).settledDay() == day - 1,
                    "The waiting house lost the actual bedtime before repair");
            h.assertTrue(data.pendingHome(broken.home.id()) && FarmFeed.take(server, farm, 1) == 0
                    && data.hay(farm) == 7, "A pending silo balance could be spent");
            h.assertTrue(data.find(hen.id()).settledDay() == day && data.feedDay(healthy.home.id()) == day
                    && !LivestockService.hasHay(healthy.level, healthy.trough(), false),
                    "A broken farm prevented another farm from feeding its hen");
            var settled = data.find(hen.id());
            broken.level.setBlock(pos, ModBlocks.FEED_TROUGH.get().defaultBlockState(), 3);
            LivestockService.retrySettlements(server);
            LivestockService.onNewDay(healthy.level);
            h.assertTrue(!data.pendingHome(broken.home.id()) && data.hay(farm) == 6
                    && data.feedDay(broken.home.id()) == day, "Repair did not release the silo");
            h.assertTrue(data.find(hen.id()).equals(settled), "Repair settled the other farm twice");
            var returned = data.find(waiting.id());
            h.assertTrue(returned.settledDay() == day && !returned.location().outside()
                    && returned.care().happiness() == 200 + waiting.species().drain() * 2,
                    "Periodic retry treated an early bedtime as a late recall");
            h.assertFalse(data.earlyBedtime(day), "Completed nights accumulated in the ledger");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void crossingUpdatesBothWaysBetweenBehaviorTicks(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var inside = f.center.east(4);
            var animal = f.animal(inside);
            f.data.put(animal);
            var bird = f.projection(animal);
            var brain = new LivestockBrain(bird);
            bird.tickCount = 1;
            brain.tick();
            bird.moveTo(inside.getX() + 1.1, inside.getY(), inside.getZ() + .5);
            bird.tickCount++;
            brain.tick();
            h.assertTrue(f.data.find(animal.id()).location().outside(), "Door closed on a stale indoor record");
            bird.moveTo(inside.getX() + .9, inside.getY(), inside.getZ() + .5);
            bird.tickCount++;
            brain.tick();
            var location = f.data.find(animal.id()).location();
            h.assertTrue(!location.outside() && inside.equals(location.position()), "Returning hen still counted outside");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_pasture", template = TEMPLATE, timeoutTicks = 320)
    public static void henWalksToGrassEatsAndReturnsThroughTheOpening(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        var start = f.center.south(2);
        var grass = start.east(6);
        var animal = f.animal(start);
        var bird = f.projection(animal);
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            f.level.setBlock(grass, ModBlocks.PASTURE_GRASS.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 4), 3);
            for (int z = -13; z <= 13; z++) {
                if (z == 0) continue;
                var wall = f.center.offset(4, 0, z);
                f.level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                f.level.setBlock(wall.above(), Blocks.STONE.defaultBlockState(), 3);
            }
            f.data.put(animal);
            h.assertTrue(f.level.addFreshEntity(bird), "Could not insert grazing hen");
            bird.getRandom().setSeed(0);
            bird.tickCount = 19;
        }).thenWaitUntil(() -> h.assertTrue(f.data.find(animal.id()).care().fullness() == 255,
                "Hen never reached and ate the pasture grass, position " + bird.position()
                        + ", clock " + f.clock.getCurrentTime() + ", path " + bird.getNavigation().getPath()
                        + ", grass " + f.level.getBlockState(grass) + ", location " + f.data.find(animal.id()).location())).thenExecute(() -> {
            h.assertTrue(bird.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(grass)), "Hen ate from a distance");
            h.assertTrue(f.level.getBlockState(grass).getValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS) == 2,
                    "Hen did not consume exactly one meal");
            f.clock.setCurrentTime(1020);
        }).thenWaitUntil(() -> h.assertTrue(f.home.claim().contains(bird.blockPosition())
                && !f.data.find(animal.id()).location().outside(), "Hen did not walk back home at 17:00, position " + bird.position()
                        + ", home " + f.center + ", clock " + f.clock.getCurrentTime()
                        + ", location " + f.data.find(animal.id()).location() + ", path " + bird.getNavigation().getPath()))
                .thenExecute(f::close).thenSucceed();
    }

    @GameTest(batch = "animal_care_swim", template = TEMPLATE, timeoutTicks = 360)
    public static void duckHopsFloatsReloadsAndReturnsThroughTheBank(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        var bank = f.outside();
        var water = bank.east(2).below();
        var animal = f.animal(bank).species(LivestockSpecies.DUCK)
                .withCare(f.day, new LivestockCare(10, 10, 500, 200, 0, 0, 0, true));
        var duck = f.projection(animal);
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            for (int x = 1; x <= 4; x++) for (int z = -1; z <= 1; z++) {
                f.level.setBlock(bank.offset(x, -3, z), Blocks.STONE.defaultBlockState(), 3);
                f.level.setBlock(bank.offset(x, -2, z), Blocks.WATER.defaultBlockState(), 3);
                f.level.setBlock(bank.offset(x, -1, z), Blocks.WATER.defaultBlockState(), 3);
            }
            f.data.put(animal);
            var swimming = new DuckSwimming();
            duck.setOnGround(true);
            var untouched = animal.withCare(f.day, LivestockCare.purchased());
            h.assertTrue(!swimming.enter(f.level, duck, f.farm, f.home, untouched), "Unpetted duck jumped");
            var automatic = untouched.withCare(f.day, untouched.care().pet(LivestockSpecies.DUCK, false, true));
            h.assertTrue(!swimming.enter(f.level, duck, f.farm, f.home, automatic), "Auto-petter unlocked swimming");
            var fence = bank.east();
            f.level.setBlock(fence, Blocks.OAK_FENCE.defaultBlockState(), 3);
            h.assertTrue(!swimming.enter(f.level, duck, f.farm, f.home, animal), "Duck crossed a fence");
            f.level.removeBlock(fence, false);
            h.assertTrue(swimming.enter(f.level, duck, f.farm, f.home, animal), "Clear bank rejected");
            swimming.tick(f.level, duck, false);
            h.assertTrue(duck.afloat() && duck.getX() > bank.getX() + .5, "Hop did not begin");
            f.level.setBlock(fence, Blocks.OAK_FENCE.defaultBlockState(), 3);
            swimming.tick(f.level, duck, false);
            h.assertTrue(!duck.afloat() && duck.blockPosition().equals(bank), "Interrupted hop lost the bank");
            f.level.removeBlock(fence, false);
            duck.setOnGround(true);
            h.assertTrue(swimming.enter(f.level, duck, f.farm, f.home, animal), "Reopened bank rejected");
            swimming.tick(f.level, duck, false);
            duck.setPos(f.center.getBottomCenter());
            swimming.tick(f.level, duck, false);
            h.assertTrue(!duck.afloat() && duck.blockPosition().equals(f.center), "Hop undid a recall");
            duck.setPos(bank.getBottomCenter());
            duck.setOnGround(true);
            h.assertTrue(f.level.addFreshEntity(duck), "Could not insert duck");
            duck.tickCount = 19;
        }).thenWaitUntil(() -> h.assertTrue(duck.modelAnimation(false, 0).clip().equals("enter_water"), "No bank hop at " + duck.position()))
          .thenWaitUntil(() -> h.assertTrue(duck.modelAnimation(false, 0).clip().equals("float"), "No float"))
          .thenExecute(() -> {
              h.assertTrue(duck.blockPosition().equals(water) && duck.getY() > water.getY() + .8, "Wrong waterline");
              var saved = f.data.find(animal.id());
              h.assertTrue(saved.location().position().equals(water), "Landing not recorded");
              var inside = DuckSwimming.returnFromWater(f.level, f.farm, f.home, water, saved);
              h.assertTrue(inside != null && f.home.claim().contains(inside), "No offscreen bank route");
              // Seed the first food roll below the per-tick threshold. No grass is present.
              var feeding = new DuckSwimming();
              duck.getRandom().setSeed(5133);
              feeding.tick(f.level, duck, false);
              var fed = f.data.find(animal.id()).care();
              h.assertTrue(duck.modelAnimation(false, 0).clip().equals("feed_water") && fed.fullness() == 255
                      && fed.happiness() == 255 && fed.friendship() == 508, "Water feeding did not settle once");
              duck.discard();
          }).thenWaitUntil(() -> {
              // The herd service recreates missing projections from the saved animal record.
              var restored = f.level.getEntity(animal.id());
              h.assertTrue(restored instanceof LivestockEntity replacement && replacement != duck
                      && replacement.species() == LivestockSpecies.DUCK, "Could not recreate swimming duck");
          }).thenWaitUntil(() -> {
              var restored = (LivestockEntity) f.level.getEntity(animal.id());
              h.assertTrue(restored != null && restored.afloat() && restored.getY() > water.getY() + .8, "Reload sank the duck");
              f.clock.setCurrentTime(1020);
          }).thenWaitUntil(() -> {
              var restored = (LivestockEntity) f.level.getEntity(animal.id());
              h.assertTrue(restored != null && !restored.afloat() && f.home.claim().contains(restored.blockPosition()),
                      "Duck failed to climb out and walk home");
          }).thenExecute(f::close).thenSucceed();
    }

    @GameTest(batch = "animal_care_water_follow", template = TEMPLATE)
    public static void ducklingFollowsConnectedWaterAndStopsBesideAdult(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var start = f.outside().below();
            var end = start.east(2).south(2);
            for (var pos : java.util.List.of(start, start.east(), start.east(2), end.north(), end)) {
                f.level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
                f.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
            }
            var adult = f.animal(end).species(LivestockSpecies.DUCK)
                    .withCare(f.day, new LivestockCare(10, 10, 500, 255, 255, 0, 0, true));
            var baby = f.animal(start).species(LivestockSpecies.DUCK)
                    .withCare(f.day, new LivestockCare(0, 0, 500, 255, 255, 0, 0, true));
            f.data.put(adult);
            f.data.put(baby);
            var parent = f.projection(adult);
            parent.setPos(end.getBottomCenter().add(0, .889, 0));
            parent.waterPose("float");
            h.assertTrue(f.level.addFreshEntity(parent), "Missing adult");
            var child = f.projection(baby);
            var swimming = new DuckSwimming();
            // Advance just the child so the adult stays at the far end of the bend.
            for (int tick = 0; tick < 120; tick++) swimming.tick(f.level, child, false);
            h.assertTrue(child.afloat() && child.blockPosition().equals(end.north()), "Did not stop beside adult");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_water_offscreen", template = TEMPLATE)
    public static void offscreenDuckNeedsAConnectedExitBeforeWalking(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var water = f.outside().east(2).below();
            f.level.setBlock(water.below(), Blocks.STONE.defaultBlockState(), 3);
            f.level.setBlock(water, Blocks.WATER.defaultBlockState(), 3);
            var animal = f.animal(water).species(LivestockSpecies.DUCK);
            f.data.put(animal);
            var grass = f.outside();
            f.level.setBlock(grass, ModBlocks.PASTURE_GRASS.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 4), 3);
            f.clock.setCurrentTime(610);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).care().fullness() == 0, "Afloat duck grazed across the bank");
            f.clock.setCurrentTime(1020);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().position().equals(water), "Walked out without a crossing");
            f.level.setBlock(water.west().below(), Blocks.STONE.defaultBlockState(), 3);
            f.level.setBlock(water.west(), Blocks.WATER.defaultBlockState(), 3);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(!f.data.find(animal.id()).location().outside(), "Reopened water route was ignored");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_detour", template = TEMPLATE, timeoutTicks = 400)
    public static void duckWalksAroundPondBeyondOneNavigationRequest(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        var bank = f.center.east(21);
        var animal = f.animal(bank).species(LivestockSpecies.DUCK);
        var duck = f.projection(animal);
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            f.floor(bank);
            for (int x = 1; x <= 5; x++) for (int z = -2; z <= 2; z++) {
                var water = bank.west(x).south(z).below();
                f.level.setBlock(water.below(), Blocks.STONE.defaultBlockState(), 3);
                f.level.setBlock(water, Blocks.WATER.defaultBlockState(), 3);
            }
            f.clock.setCurrentTime(1020);
            f.data.put(animal);
            h.assertTrue(f.level.addFreshEntity(duck), "Could not insert returning duck");
        }).thenWaitUntil(() -> h.assertTrue(f.home.claim().contains(duck.blockPosition()),
                "Duck stranded beyond the pond at " + duck.position())).thenExecute(f::close).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void filledPondNoLongerDivertsGroundRoutes(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var start = f.outside();
            var duck = f.animal(start).species(LivestockSpecies.DUCK).withCare(f.day, LivestockCare.purchased());
            f.data.put(duck);
            var bird = f.projection(duck);
            var cache = f.level.getPathTypeCache();
            for (int z = -2; z <= 2; z++) {
                var ground = start.east().south(z).below();
                f.level.setBlock(ground, Blocks.WATER.defaultBlockState(), 0);
                cache.invalidate(ground);
                cache.getOrCompute(f.level, ground);
                f.level.setBlock(ground, Blocks.STONE.defaultBlockState(), 0);
                h.assertTrue(cache.getOrCompute(f.level, ground) == net.minecraft.world.level.pathfinder.PathType.WATER,
                        "Fixture did not preserve the stale pond");
            }
            h.assertTrue(LivestockOutdoors.navigate(bird, f.farm, f.home, start.east(3), true),
                    "Could not cross the filled pond");
            var path = bird.getNavigation().getPath();
            h.assertTrue(path.getNodeCount() == 4, "A removed pond still diverted the duckling");
            bird.getNavigation().stop();
            f.level.setBlock(start.east().below(), Blocks.WATER.defaultBlockState(), 0);
            var detour = bird.getNavigation().createPath(start.east(3), 0);
            h.assertTrue(detour != null && detour.canReach(), "Could not walk around real water");
            for (int i = 0; i < detour.getNodeCount(); i++)
                h.assertTrue(!detour.getNode(i).asBlockPos().equals(start.east()), "Reused the dry route over real water");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_follow_walk", template = TEMPLATE, timeoutTicks = 240)
    public static void ducklingActuallyWalksTowardAnAdult(GameTestHelper h) {
        var f = new Fixture(h); f.force(); var projections = new LivestockEntity[2];
        var route = new StringBuilder();
        var sequence = h.startSequence().thenWaitUntil(() -> {
            f.ready(h, f.outside());
            f.ready(h, f.outside().east(4));
        }).thenExecute(() -> {
            var baby = f.animal(f.outside()).species(LivestockSpecies.DUCK).withCare(f.clock.getAbsoluteDay(), LivestockCare.purchased());
            var adult = f.animal(f.outside().east(4)).species(LivestockSpecies.DUCK).withCare(f.clock.getAbsoluteDay(), new LivestockCare(10, 10, 500, 255, 255, 0, 0, true));
            f.data.put(baby); f.data.put(adult);
            projections[0] = f.projection(baby); projections[0].getRandom().setSeed(7);
            projections[1] = f.projection(adult); projections[1].setNoAi(true);
            h.assertTrue(f.level.addFreshEntity(projections[0]) && f.level.addFreshEntity(projections[1]), "Duck projections insertion failed");
        });
        for (int sample = 0; sample < 8; sample++) {
            sequence.thenIdle(10).thenExecute(() -> {
                var duck = projections[0];
                var path = duck.getNavigation().getPath();
                route.append(" ").append(duck.tickCount).append("@").append(duck.blockPosition())
                        .append(" -> ").append(path == null ? "-" : path.getTarget());
                if (path != null && path.getTarget() != null) {
                    route.append(" (").append(path.getNextNodeIndex()).append("/").append(path.getNodeCount()).append(")");
                }
            });
        }
        sequence.thenExecute(() -> {
            try (f) {
                h.assertTrue(!projections[0].isRemoved() && projections[0].distanceToSqr(projections[1]) < 15, "Duckling did not physically approach the adult: "
                        + projections[0].position() + " -> " + projections[1].position()
                        + ", removed=" + projections[0].isRemoved() + ", ticks=" + projections[0].tickCount
                        + ", route=" + route + ", time=" + f.clock.getCurrentTime());
                h.assertTrue(projections[0].position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(f.outside())) > .25, "Duckling only planned a path without walking");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void nineteenIsPetBedtimeButNotSleepTime(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center.south(2)); f.data.put(animal);
            var entity = f.projection(animal);
            h.assertTrue(entity.getNavigation().moveTo(f.center.getX() + 3.5, f.center.getY(), f.center.getZ() + 2.5, 1), "Evening path fixture failed");
            f.clock.setCurrentTime(19 * 60 + 10);
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            h.assertTrue(!entity.getNavigation().isDone(), "Animal stopped walking an hour before source sleep time");
            var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "EveningFarmer"));
            entity.setDeltaMovement(.1, 0, 0); LivestockService.pet(player, entity);
            h.assertTrue(f.data.find(animal.id()).care().friendship() == 500, "Already-petted animal gained friendship twice");
            var c = animal.care();
            f.data.put(animal.withCare(animal.settledDay(), new LivestockCare(c.age(), c.ownedDays(), c.friendship(), c.happiness(), c.fullness(), c.daysSinceLay(), c.quality(), false)));
            entity.setDeltaMovement(.1, 0, 0);
            LivestockService.pet(player, entity);
            h.assertTrue(f.data.find(animal.id()).care().friendship() == 515, "Moving animal refused petting before 20:00");
            entity.getNavigation().stop(); entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            f.data.put(animal.withCare(animal.settledDay(), new LivestockCare(c.age(), c.ownedDays(), c.friendship(), c.happiness(), c.fullness(), c.daysSinceLay(), c.quality(), false)));
            LivestockService.pet(player, entity);
            h.assertTrue(f.data.find(animal.id()).care().friendship() == 500, "Stationary animal accepted petting after 19:00");
            entity.discard(); h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void twentyStopsOutdoorReturnAndEating(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            var entity = f.projection(animal); entity.setEating(true);
            h.assertTrue(entity.getNavigation().moveTo(f.outside().getX() + 3.5, f.outside().getY(), f.outside().getZ() + .5, 1), "Sleeping path fixture failed");
            f.clock.setCurrentTime(20 * 60); WeatherManager.setWeather(f.level, "Rain");
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            h.assertTrue(entity.getNavigation().isDone(), "Sleeping animal kept walking home");
            h.assertTrue(entity.modelAnimation(false, 0).clip().equals("settle"), "Bedtime must interrupt pecking and start settling");
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().position().equals(f.outside()), "Offscreen sleeping animal kept walking home");
            f.clock.setCurrentTime(6 * 60);
            entity.tickCount = 21;
            new LivestockBrain(entity).tick();
            h.assertTrue(entity.modelAnimation(false, 0).clip().equals("wake"), "Morning must start the wake transition");
            entity.discard(); h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void deferredBirthKeepsOriginAndRejectsStaleNaming(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var parent = f.animal(f.center).species(LivestockSpecies.BROWN_COW).rename("Hazel");
            var baby = LivestockBirths.newborn(parent, f.data.allocateRandomId(), f.day);
            f.data.put(parent.rename("Maple"));
            f.data.put(baby);
            f.data.newborn(baby.id(), true);
            var restored = LivestockWorldData.load(f.data.save(new net.minecraft.nbt.CompoundTag(),
                    f.level.registryAccess()), f.level.registryAccess());
            var row = new net.minecraft.nbt.CompoundTag();
            LivestockBirths.describe(row, f.level.getServer(), restored.find(baby.id()));
            h.assertTrue(restored.newborn(baby.id()) && row.getString("BirthParent").equals("Hazel")
                    && row.getInt("Used") == 2 && !LivestockUiData.residentName(row).getString().isBlank(),
                    "Deferred birth lost its parent, bed or management label");
            var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "BirthOwner"));
            var visitor = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "BirthGuest"));
            h.assertTrue(LivestockBirths.name(visitor, baby.id(), "Stolen").equals("permission")
                    && LivestockBirths.name(owner, baby.id(), "Maple").equals("name_taken")
                    && f.data.newborn(baby.id()), "Unauthorized or duplicate name released a pending birth");
            h.assertTrue(LivestockBirths.name(owner, baby.id(), "Nut").isEmpty()
                    && LivestockBirths.name(owner, baby.id(), "Again").equals("management_changed")
                    && f.data.find(baby.id()).name().equals("Nut") && !f.data.newborn(baby.id())
                    && f.data.find(baby.id()).species() == LivestockSpecies.BROWN_COW,
                    "Naming replay changed the calf or its coat");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void ostrichesCompeteAtContactAndCancelInterruptedBites(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var patch = f.outside();
            var grass = ModBlocks.PASTURE_GRASS.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 1);
            var a = f.animal(patch).species(LivestockSpecies.OSTRICH)
                    .withCare(f.day, new LivestockCare(10, 10, 0, 255, 0, 0, 0, true));
            var b = f.animal(patch).species(LivestockSpecies.OSTRICH).withCare(f.day, a.care());
            f.data.put(a); f.data.put(b);
            f.data.outdoorsAllowed(f.home.id(), true);
            f.level.setBlock(patch, grass, 3);
            var first = f.projection(a); var second = f.projection(b);
            var one = new LivestockBrain(first); var two = new LivestockBrain(second);
            for (int tick = 20; tick < 43; tick++) {
                first.tickCount = second.tickCount = tick;
                one.tick(); two.tick();
            }
            h.assertTrue(f.level.getBlockState(patch).equals(grass) && f.data.find(a.id()).care().fullness() == 0,
                    "Grass disappeared while necks were still lowering");
            first.tickCount = second.tickCount = 43;
            one.tick(); two.tick();
            h.assertTrue(f.level.isEmptyBlock(patch) && f.data.find(a.id()).care().fullness() == 255
                    && f.data.find(b.id()).care().fullness() == 0, "Last clump fed two residents or neither");
            f.level.setBlock(patch, grass, 3);
            second.tickCount = 60; two.tick();
            second.moveTo(second.getX() + 2, second.getY(), second.getZ());
            second.tickCount = 61; two.tick();
            second.moveTo(second.getX() - 2, second.getY(), second.getZ());
            second.tickCount = 83; two.tick();
            h.assertTrue(f.level.getBlockState(patch).equals(grass), "Interrupted bite resumed after leaving the patch");
            second.tickCount = 100; two.tick();
            f.data.outdoorsAllowed(f.home.id(), false);
            second.tickCount = 123; two.tick();
            h.assertTrue(f.level.getBlockState(patch).equals(grass) && f.data.find(b.id()).care().fullness() == 0,
                    "Recall consumed a pending bite");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void barnResidentOnEquipmentEdgeReturnsToFloor(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var machine = f.center.east(2);
            f.level.setBlock(machine, ModBlocks.AUTO_GRABBER.get().defaultBlockState(), 3);
            var shape = f.level.getBlockState(machine).getCollisionShape(f.level, machine).bounds();
            var animal = f.animal(machine.above()).species(LivestockSpecies.WHITE_COW);
            f.data.put(animal);
            var cow = f.projection(animal);
            cow.moveTo(machine.getX() + 1.01, machine.getY() + shape.maxY, machine.getZ() + .5);
            cow.setOnGround(true);
            h.assertTrue(!LivestockHomes.onEquipment(f.level, cow.blockPosition())
                    && LivestockHomes.standingOnEquipment(f.level, cow), "Fixture missed equipment edge");
            cow.tickCount = 20;
            new LivestockBrain(cow).tick();
            h.assertTrue(cow.blockPosition().getY() == f.center.getY()
                    && !LivestockHomes.standingOnEquipment(f.level, cow), "Cow remained on the collector");
            var step = f.center.west(2);
            f.level.setBlock(step, Blocks.STONE.defaultBlockState(), 3);
            cow.moveTo(step.getX() + .5, step.getY() + 1, step.getZ() + .5);
            cow.setOnGround(true);
            cow.tickCount = 40;
            new LivestockBrain(cow).tick();
            h.assertTrue(cow.blockPosition().equals(step.above()), "Ordinary self-built step was treated as equipment");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void grazingKeepsBrownHenPeckThroughSecondDecision(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()).species(LivestockSpecies.BROWN_CHICKEN);
            f.data.put(animal);
            f.data.outdoorsAllowed(f.home.id(), true);
            f.level.setBlock(f.outside(), ModBlocks.PASTURE_GRASS.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 4), 3);
            var bird = f.projection(animal);
            var brain = new LivestockBrain(bird);
            // Advance the AI clock separately from clip time to check the server signal itself.
            bird.tickCount = 20;
            brain.tick();
            h.assertTrue(f.data.find(animal.id()).care().fullness() == 0, "Hen ate before lowering its head");
            bird.tickCount = 28;
            brain.tick();
            h.assertTrue(f.data.find(animal.id()).care().fullness() == 255, "Hen did not graze");
            bird.tickCount = 40;
            brain.tick();
            h.assertTrue(bird.modelAnimation(false, 0).clip().equals("eat"), "AI stopped pecking after one second");
            bird.tickCount = 48;
            brain.tick();
            h.assertTrue(!bird.modelAnimation(false, 0).clip().equals("eat"), "AI kept the eating signal after the clip");
            bird.discard();
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void grazingFeedsButDoesNotEraseDistress(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            for (int mood : new int[]{1, 5, 6}) for (boolean blue : new boolean[]{false, true}) {
                var animal = f.animal(f.outside()); var extra = animal.extra(); extra.putInt("MoodMessage", mood); animal = animal.extra(extra);
                var grass = (blue ? ModBlocks.BLUE_PASTURE_GRASS.get() : ModBlocks.PASTURE_GRASS.get()).defaultBlockState().setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 4);
                f.level.setBlock(f.outside(), grass, 3);
                var fed = LivestockOutdoors.graze(f.level, animal, f.outside());
                h.assertTrue(fed.care().fullness() == 255, "Distressed animal failed to eat");
                h.assertTrue(fed.care().friendship() == 500 + (mood == 1 ? blue ? 16 : 8 : 0), "Grass incorrectly changed distressed friendship");
                h.assertTrue(fed.care().happiness() == (mood == 1 ? 255 : 200), "Grass erased distress mood " + mood);
                h.assertTrue(f.level.getBlockState(f.outside()).getValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS) == (blue ? 3 : 2), "Wrong pasture consumption");
                h.assertTrue(f.level.getBlockState(f.outside().below()).is(Blocks.STONE), "Grazing changed the ground block");
            }
            h.succeed();
        }
    }

    @GameTest(batch = "animal_care_follow_replan", template = TEMPLATE, timeoutTicks = 240)
    public static void ducklingsFollowOnlyMatchingOutdoorAdultsAndReplan(GameTestHelper h) {
        var f = new Fixture(h); f.force();
        h.startSequence().thenWaitUntil(() -> {
            f.ready(h, f.outside());
            f.ready(h, f.outside().east(4));
        }).thenExecute(() -> {
            try (f) {
                var baby = f.animal(f.outside()).species(LivestockSpecies.DUCK).withCare(f.clock.getAbsoluteDay(), LivestockCare.purchased());
                var adult = f.animal(f.outside().east(4)).species(LivestockSpecies.DUCK);
                f.data.put(baby); f.data.put(adult);
                var adultEntity = f.projection(adult); adultEntity.setNoAi(true); h.assertTrue(f.level.addFreshEntity(adultEntity), "Adult insertion failed");
                var entity = f.projection(baby); var brain = new LivestockBrain(entity);
                entity.getRandom().setSeed(7); entity.tickCount = 20; brain.tick();
                var path = entity.getNavigation().getPath();
                h.assertTrue(path != null && path.getEndNode() != null, "Duckling never followed the nearby adult");
                var end = path.getEndNode().asBlockPos();
                h.assertTrue(end.getX() < adultEntity.blockPosition().getX(), "Lagging duckling aimed beyond its adult on clear ground");
                h.assertTrue(Math.abs(end.getX() - adultEntity.blockPosition().getX()) <= 2 && Math.abs(end.getZ() - adultEntity.blockPosition().getZ()) <= 2, "Duckling followed a random distant point");
                adultEntity.teleportTo(f.outside().getX() + 4.5, f.outside().getY(), f.outside().getZ() + 5.5);
                entity.tickCount = 100; brain.tick(); path = entity.getNavigation().getPath();
                h.assertTrue(path != null && path.getEndNode() != null && path.getEndNode().asBlockPos().getZ() >= f.outside().getZ() + 3, "Duckling did not replan after adult moved");
                entity.getNavigation().stop();
                var wrong = adult.species(LivestockSpecies.WHITE_CHICKEN); f.data.put(wrong);
                LivestockProjection.refresh(adultEntity, wrong);
                entity.tickCount = 180; brain.tick();
                h.assertTrue(entity.getNavigation().isDone(), "Duckling followed a different species");
                entity.discard(); adultEntity.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void rainAndWinterRecallOffscreenAnimalsDuringTheDay(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            for (String weather : new String[]{"Rain", "Storm", "GreenRain", "Snow"}) {
                f.clock.setCurrentSeason(weather.equals("Snow") ? 3 : 0);
                WeatherManager.setWeather(f.level, weather);
                var animal = f.animal(f.outside());
                f.data.put(animal);
                LivestockOutdoors.simulateUnloaded(f.level.getServer());
                h.assertTrue(!f.data.find(animal.id()).location().outside(), "Offscreen animal stayed out in " + weather);
                f.data.remove(animal.id());
            }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aFarmerElsewhereOnTheFarmDoesNotDisableOffscreenCare(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "DistantFarmer"));
            var position = f.center.east(100); player.moveTo(position.getCenter());
            h.assertTrue(f.farm.contains(position), "Distant farmer fixture is outside the farm");
            f.level.players().add(player);
            try {
                var animal = f.animal(f.outside()); f.data.put(animal);
                WeatherManager.setWeather(f.level, "Rain"); LivestockOutdoors.simulateUnloaded(f.level.getServer());
                h.assertTrue(!f.data.find(animal.id()).location().outside(), "Farmer elsewhere on the farm disabled offscreen return");
            } finally { f.level.players().remove(player); player.discard(); }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void rainCancelsAnOutdoorPathAndNavigatesThroughTheOpenEntrance(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            var entity = f.projection(animal);
            h.assertTrue(entity.getNavigation().moveTo(f.outside().getX() + 4.5, f.outside().getY(), f.outside().getZ() + .5, 1), "Outdoor path fixture failed");
            WeatherManager.setWeather(f.level, "Rain");
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            var path = entity.getNavigation().getPath();
            h.assertTrue(path != null && path.getEndNode() != null && LivestockHomes.bounds(f.home).contains(path.getEndNode().asBlockPos()), "Rain kept the old outdoor path");
            entity.discard(); h.succeed();
        }
    }

    @GameTest(batch = "animal_care_arrival", template = TEMPLATE, timeoutTicks = 240)
    public static void anAdultCowActuallyWalksBackInsideInRain(GameTestHelper h) {
        var f = new Fixture(h, PrefabDefinitions.BARN); f.force();
        LivestockEntity[] projection = new LivestockEntity[1];
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            var animal = f.animal(f.outside()).species(LivestockSpecies.WHITE_COW); f.data.put(animal);
            var entity = f.projection(animal); projection[0] = entity;
            h.assertTrue(f.level.addFreshEntity(entity), "Cow projection insertion failed");
            WeatherManager.setWeather(f.level, "Rain");
        }).thenIdle(100).thenExecute(() -> {
            try (f) {
                h.assertTrue(!projection[0].isRemoved() && LivestockHomes.bounds(f.home).contains(projection[0].blockPosition()), "Adult cow did not physically return to the barn in rain");
                h.assertTrue(!f.data.find(projection[0].getUUID()).location().outside(), "Cow arrival was not recorded");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void blockedEntranceAndClosedAnimalDoorDoNotTeleportAnimalsThroughWalls(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            WeatherManager.setWeather(f.level, "Rain");
            f.data.outdoorsAllowed(f.home.id(), false);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().outside(), "Closed animal door recalled an outside animal");
            f.data.outdoorsAllowed(f.home.id(), true);
            var bounds = LivestockHomes.bounds(f.home);
            for (int x = bounds.min().getX() - 1; x <= bounds.maxExclusive().getX(); x++)
                for (int z = bounds.min().getZ() - 1; z <= bounds.maxExclusive().getZ(); z++)
                    if (x == bounds.min().getX() - 1 || x == bounds.maxExclusive().getX() || z == bounds.min().getZ() - 1 || z == bounds.maxExclusive().getZ())
                        for (int y = 0; y < 4; y++) f.level.setBlock(new BlockPos(x, f.center.getY() + y, z), Blocks.STONE.defaultBlockState(), 3);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().outside(), "Rain recall crossed a solid enclosure");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void overnightRecallMovesTheProjectionAndConsumesOneMeal(GameTestHelper h) {
        var f = new Fixture(h); f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var animal = f.animal(f.outside()); f.data.put(animal);
                var entity = f.projection(animal); h.assertTrue(f.level.addFreshEntity(entity), "Animal projection insertion failed");
                f.fill(); LivestockService.onNewDay(f.level, 1020);
                var settled = f.data.find(animal.id());
                h.assertTrue(!settled.location().outside() && LivestockHomes.bounds(f.home).contains(entity.blockPosition()), "Night recall changed only the ledger, leaving the animal outside");
                h.assertTrue(settled.care().age() == animal.care().age() + 1 && settled.care().friendship() == 500, "Fed animal was treated as hungry or unpetted");
                h.assertTrue(!LivestockService.hasHay(f.level, f.trough(), false), "Meal was not consumed");
                f.fill(); LivestockService.onNewDay(f.level, 1020);
                h.assertTrue(LivestockService.hasHay(f.level, f.trough(), false) && f.data.find(animal.id()).equals(settled), "Same day ate or settled twice");
                entity.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aLiveIndoorPositionOverridesAStaleOutsideSnapshot(GameTestHelper h) {
        var f = new Fixture(h); f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var animal = f.animal(f.outside()); f.data.put(animal);
                var entity = f.projection(animal); entity.moveTo(f.center.getX() + .5, f.center.getY(), f.center.getZ() + .5);
                h.assertTrue(f.level.addFreshEntity(entity), "Animal projection insertion failed");
                f.fill(); LivestockService.onNewDay(f.level, 1200);
                h.assertTrue(f.data.find(animal.id()).care().happiness() == 200 + animal.species().drain() * 2, "An animal already indoors received the outside late-return mood penalty");
                entity.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void movePreviewPausesFoodCareAndProductCollectionUntilRestored(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center); f.data.put(animal); f.fill();
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0);
            f.data.product(egg);
            var snapshot = BuildingTransfer.move(f.level, f.home, f.home.anchor());
            var owner = UUID.randomUUID(); var document = UUID.randomUUID();
            h.assertTrue(f.buildings.beginMoveLift(new BuildingMoveLift(owner, document, snapshot, new CompoundTag())) == BuildingWorldData.Result.SUCCESS, "Move-lift fixture failed");
            snapshot.lift(f.level);
            f.clock.setCurrentDay(f.day + 2);
            LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.find(animal.id()).care().equals(animal.care()), "Hidden food troughs caused starvation/care settlement");
            LivestockService.project(f.level.getServer());
            h.assertTrue(f.level.getEntity(animal.id()) == null, "Hidden building projected its livestock");
            var product = new LivestockProductEntity(com.stardew.craft.entity.ModEntities.LIVESTOCK_PRODUCT.get(), f.level);
            product.setUUID(egg.id()); product.setItem(LivestockProductEntity.stack(egg, f.level));
            product.playerTouch(FakePlayerFactory.get(f.level, new GameProfile(f.owner, "CareOwner")));
            h.assertTrue(f.data.egg(egg.id()) != null, "Move-preview product snapshot could be collected and then restored");
            snapshot.restoreLift(f.level); f.buildings.finishMoveLift(f.home.id(), owner, document);
            f.clock.setCurrentDay(f.day + 3); LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.find(animal.id()).care().age() == animal.care().age() + 1, "Restoring a preview backfilled paused starvation days");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aMissingManagerKeepsRecordsAndPausesCare(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center); f.data.put(animal);
            var entity = f.projection(animal);
            f.buildings.detachSelf(f.home.id());
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            h.assertTrue(entity.isRemoved(), "Missing manager left a live animal projection");
            f.clock.setCurrentDay(f.day + 2); LivestockService.onNewDay(f.level);
            var paused = f.data.find(animal.id());
            h.assertTrue(animal.equals(paused), "Missing home changed the paused animal record");
            var restored = LivestockWorldData.load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            h.assertTrue(restored.find(animal.id()).equals(paused), "Paused state was lost on save/reload");
            restored.resumeHome(f.home.id(), f.home.farmId(), f.clock.getAbsoluteDay() * 144 + 60);
            h.assertTrue(restored.find(animal.id()).settledDay() == f.clock.getAbsoluteDay()
                    && restored.find(animal.id()).care().equals(animal.care()), "Saved pause receipt did not prevent catch-up care loss");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void sealedBackpackSlotsCannotSwallowPartialProduce(GameTestHelper h) {
        var valley = h.getLevel().getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var player = FakePlayerFactory.get(valley, new GameProfile(UUID.randomUUID(), "EggBackpack"));
        var inventory = player.getInventory();
        int capacity = com.stardew.craft.inventory.FarmBackpack.capacity(player);
        h.assertTrue(capacity < 36, "Expected a starter backpack with sealed slots");
        var eggs = LivestockProducts.stack("egg_white", 2, 2);
        int limit = Math.min(inventory.getMaxStackSize(), eggs.getMaxStackSize());
        for (int i = 0; i < capacity; i++) inventory.setItem(i, new net.minecraft.world.item.ItemStack(Blocks.STONE));
        inventory.setItem(0, eggs.copyWithCount(limit - 1));
        h.assertTrue(!LivestockProducts.deliver(player, eggs) && inventory.getItem(0).getCount() == limit - 1
                && inventory.getItem(capacity).isEmpty(), "A failed delivery partially merged or used a sealed slot");
        inventory.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(LivestockProducts.deliver(player, eggs) && inventory.getItem(0).getCount() == limit
                && inventory.getItem(1).getCount() == 1
                && net.minecraft.world.item.ItemStack.isSameItemSameComponents(inventory.getItem(1), eggs),
                "Retry failed to distribute the complete quality stack");
        h.succeed();
    }

    private static LivestockProductEntity floorProduct(Fixture f, BlockPos pos, String item, int quality) {
        var egg = new LivestockWorldData.Product(UUID.randomUUID(), UUID.randomUUID(), f.home.id(),
                false, quality, item, 1, pos);
        f.data.product(egg);
        var entity = new LivestockProductEntity(com.stardew.craft.entity.ModEntities.LIVESTOCK_PRODUCT.get(), f.level);
        entity.setUUID(egg.id());
        entity.setPos(pos.getCenter());
        entity.setItem(LivestockProductEntity.stack(egg, f.level));
        if (!f.level.addFreshEntity(entity)) throw new IllegalStateException("Missing pickup fixture");
        return entity;
    }

    @GameTest(template = TEMPLATE)
    public static void sharedFloorProductHasOneRecipient(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var visitor = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "EggVisitor"));
            var member = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "EggMember"));
            var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "EggOwner"));
            h.assertTrue(f.farms.addMember(f.owner, member.getUUID()), "Could not share coop");
            var pos = f.center.south();
            for (var player : List.of(visitor, member, owner)) player.setPos(pos.getCenter());
            var egg = floorProduct(f, pos, "egg_white", 0);
            var item = egg.getItem().getItem();
            egg.playerTouch(visitor);
            h.assertTrue(!egg.isRemoved() && visitor.getInventory().countItem(item) == 0, "Visitor claimed farm produce");
            egg.playerTouch(member);
            egg.playerTouch(owner);
            egg.playerTouch(member);
            h.assertTrue(egg.isRemoved() && f.data.egg(egg.getUUID()) == null
                    && member.getInventory().countItem(item) == 1 && owner.getInventory().countItem(item) == 0,
                    "Repeated or competing contact changed the first member's claim");
            h.succeed();
        }
    }

    @GameTest(batch = "animal_care_product_contacts", template = TEMPLATE, timeoutTicks = 240)
    public static void consecutiveContactsReserveOnlyFittingStacksAndStopAtTruffles(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "BatchFarmer"));
                var pos = f.center.south();
                player.setPos(pos.getCenter());
                var first = floorProduct(f, pos, "egg_white", 0);
                var quality = floorProduct(f, pos, "egg_white", 2);
                var second = floorProduct(f, pos, "egg_white", 0);
                var overflow = floorProduct(f, pos, "egg_white", 0);
                var truffle = floorProduct(f, pos, "truffle", 0);
                var after = floorProduct(f, pos, "egg_white", 0);
                var far = floorProduct(f, pos.east(3), "egg_white", 0);
                var inv = player.getInventory();
                for (int i = 0; i < 36; i++) inv.setItem(i, new net.minecraft.world.item.ItemStack(Blocks.STONE));
                int limit = Math.min(inv.getMaxStackSize(), first.getItem().getMaxStackSize());
                inv.setItem(0, first.getItem().copyWithCount(limit - 2));
                first.playerTouch(player);
                h.assertTrue(first.isRemoved() && second.isRemoved() && inv.getItem(0).getCount() == limit,
                        "One contact did not merge both fitting eggs");
                h.assertTrue(!quality.isRemoved() && !overflow.isRemoved() && !truffle.isRemoved() && !after.isRemoved(),
                        "Reservation ignored quality, available space or interaction order");
                inv.clearContent();
                quality.playerTouch(player);
                h.assertTrue(quality.isRemoved() && overflow.isRemoved() && !truffle.isRemoved() && !after.isRemoved(),
                        "An ordinary pickup crossed a truffle roll");
                truffle.playerTouch(player);
                after.playerTouch(player);
                h.assertTrue(truffle.isRemoved() && after.isRemoved() && !far.isRemoved() && f.data.egg(far.getUUID()) != null,
                        "Pickup range extended beyond actual contacts");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void mountedContactsIncludeVehicleButNotWalkingVerticalPadding(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            // NeoForge FakePlayer rejects every mount. Exercise ServerPlayer's actual
            // riding path with only the outbound connection replaced by a test sink.
            var profile = new GameProfile(f.owner, "Rider");
            var player = new net.minecraft.server.level.ServerPlayer(f.level.getServer(), f.level, profile,
                    net.minecraft.server.level.ClientInformation.createDefault());
            player.connection = FakePlayerFactory.get(f.level, profile).connection;
            var pos = f.center.south();
            var mount = new net.minecraft.world.entity.vehicle.Boat(f.level, pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            h.assertTrue(player.startRiding(mount, true), "Could not mount fixture");
            try {
                player.setPos(pos.above().getCenter());
                var first = floorProduct(f, pos.above(), "egg_white", 0);
                var low = floorProduct(f, pos, "egg_white", 0);
                var above = floorProduct(f, pos.above(3), "egg_white", 0);
                first.playerTouch(player);
                h.assertTrue(first.isRemoved() && low.isRemoved() && !above.isRemoved(), "Mounted contact bounds changed");
                player.stopRiding();
                player.setPos(pos.above().getCenter());
                var walk = floorProduct(f, pos.above(3), "egg_white", 0);
                above.playerTouch(player);
                h.assertTrue(walk.isRemoved(), "Walking vertical padding was lost");
            } finally {
                player.stopRiding();
                mount.discard();
            }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void floorPickupReplaysOnlyMissingInventoryOrStats(GameTestHelper h) throws java.io.IOException {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FloorRecovery"));
        var other = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FloorNeighbor"));
        var stats = com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        var inventory = player.getInventory();
        var eggs = LivestockProducts.stack("egg_white", 1, 2);
        var truffles = LivestockProducts.stack("truffle", 2, 4);
        var rows = new net.minecraft.nbt.ListTag();
        for (var stack : List.of(eggs, truffles)) {
            var row = new CompoundTag();
            row.putUUID("Player", player.getUUID());
            row.putUUID("Product", UUID.randomUUID());
            row.put("Stack", stack.save(level.registryAccess()));
            row.putBoolean("Truffle", stack == truffles);
            row.putInt("Count", stack.getCount());
            rows.add(row);
        }
        var tag = new CompoundTag();
        tag.putInt("Format", 1);
        tag.put("PendingPickups", rows);
        var data = LivestockWorldData.load(tag, level.registryAccess());
        data = LivestockWorldData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        var replay = data.pickups;
        replay.deliver(other);
        h.assertTrue(other.getInventory().countItem(eggs.getItem()) == 0, "Another farmer received a pending pickup");
        int capacity = com.stardew.craft.inventory.FarmBackpack.capacity(player);
        for (int i = 0; i < capacity; i++) inventory.setItem(i, new net.minecraft.world.item.ItemStack(Blocks.STONE));
        inventory.setItem(0, eggs.copy());
        h.assertTrue(!replay.deliver(player) && inventory.getItem(0).getCount() == 2
                && stats.getAnimalProductsCollectedTotal() == 1, "Partial recovery lost the first pickup or used locked slots");
        var firstSave = player.saveWithoutId(new CompoundTag());
        var firstInventory = player.getPersistentData().copy();
        inventory.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(replay.deliver(player) && net.minecraft.world.item.ItemStack.matches(inventory.getItem(1), truffles),
                "Recovery rerolled truffle quality or lost the gatherer bonus");
        // Roll back only the inventory, then consume both rewards and replay again.
        player.getPersistentData().merge(firstInventory);
        inventory.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(replay.deliver(player) && inventory.getItem(0).getCount() == 2
                && net.minecraft.world.item.ItemStack.matches(inventory.getItem(1), truffles), "Inventory prefix replay failed");
        inventory.clearContent();
        replay.deliver(player);
        var forage = com.stardew.craft.player.SkillType.FORAGING;
        h.assertTrue(inventory.isEmpty() && stats.getSkillExperience(forage) == 14
                && stats.getAnimalProductsCollectedTotal() == 1, "Consumed items or statistics were duplicated");
        stats.lastFloorPickup(rows.getCompound(0).getUUID("Product"));
        stats.setSkillExperience(forage, 0);
        replay.deliver(player);
        h.assertTrue(inventory.isEmpty() && stats.getSkillExperience(forage) == 14
                && stats.getAnimalProductsCollectedTotal() == 1, "Stats-only rollback replayed inventory or earlier rewards");

        // Dedicated servers read playerdata. Only retire the prefix that actually reached that file.
        var path = player.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR)
                .resolve(player.getUUID() + ".dat");
        java.nio.file.Files.createDirectories(path.getParent());
        java.nio.file.Files.createFile(path);
        try {
            net.minecraft.nbt.NbtIo.writeCompressed(firstSave, path);
            replay.recover(player, data, true);
            var remaining = data.save(new CompoundTag(), level.registryAccess()).getList("PendingPickups", 10);
            h.assertTrue(remaining.size() == 1 && remaining.getCompound(0).equals(rows.getCompound(1)),
                    "An older player file retired the unsaved pickup or kept the saved prefix");
            net.minecraft.nbt.NbtIo.writeCompressed(player.saveWithoutId(new CompoundTag()), path);
            replay.recover(player, data, true);
            h.assertTrue(!data.save(new CompoundTag(), level.registryAccess()).contains("PendingPickups"),
                    "Fully saved pickups were retained");
        } finally {
            java.nio.file.Files.delete(path);
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void doubledEggsHaveSeparateDurableFloorCells(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var hen = f.animal(f.center.west()).cracker(true);
            f.data.put(hen);
            f.fill();
            LivestockService.onNewDay(f.level);
            var eggs = f.data.eggs().stream().filter(e -> e.animal().equals(hen.id())).toList();
            h.assertTrue(eggs.size() == 2, "Cracker must produce two independently collectible eggs");
            for (var egg : eggs) {
                h.assertTrue(egg.count() == 1 && LivestockProductEntity.stack(egg, f.level).getCount() == 1,
                        "Split receipt and item count disagree");
                h.assertTrue(egg.position() != null && !egg.position().equals(hen.location().position())
                        && f.home.claim().contains(egg.position()), "Overnight placement overlapped the hen or left its home");
            }
            var first = eggs.getFirst();
            var second = eggs.getLast();
            h.assertTrue(!first.position().equals(second.position()), "Two eggs shared one cell");
            var saved = LivestockWorldData.load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            h.assertTrue(saved.egg(first.id()).equals(first) && saved.egg(second.id()).equals(second), "Reload lost floor positions");
            LivestockService.project(f.level.getServer());
            f.level.setBlock(first.position(), Blocks.STONE.defaultBlockState(), 3);
            LivestockService.project(f.level.getServer());
            var moved = f.data.egg(first.id());
            h.assertTrue(moved.position() != null && !moved.position().equals(first.position())
                    && !moved.position().equals(second.position()) && f.data.egg(second.id()).equals(second),
                    "Blocked egg was lost, stacked, or displaced an unrelated egg");
            h.assertTrue(f.level.getEntity(first.id()).blockPosition().equals(moved.position()), "Live pickup stayed in the wall");
            LivestockService.project(f.level.getServer());
            h.assertTrue(f.data.egg(first.id()).equals(moved), "Repeated projection shuffled a valid drop");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_hidden_section", template = TEMPLATE, timeoutTicks = 240)
    public static void hiddenResidentsAndDropsWaitForActualUnload(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var hen = f.animal(LivestockHomes.spawn(f.level, f.home));
                var egg = new LivestockWorldData.Product(UUID.randomUUID(), hen.id(), f.home.id(), false, 1);
                f.data.put(hen);
                f.data.product(egg);
                LivestockService.project(f.level.getServer());
                var bird = f.level.getEntity(hen.id());
                var drop = f.level.getEntity(egg.id());
                h.assertTrue(bird != null && drop != null && bird.chunkPosition().equals(drop.chunkPosition()),
                        "Fixture needs a resident and a pickup in the same section");
                var chunk = bird.chunkPosition();
                var manager = ((ServerLevelEntityManagerAccessor) f.level).stardewcraft$entityManager();
                var bus = NeoForge.EVENT_BUS;
                var attempts = new java.util.ArrayList<UUID>();
                java.util.function.Consumer<EntityJoinLevelEvent> joining = event -> {
                    var id = event.getEntity().getUUID();
                    if (id.equals(hen.id()) || id.equals(egg.id())) attempts.add(id);
                };
                bus.addListener(joining);
                try {
                    manager.updateChunkStatus(chunk, Visibility.HIDDEN);
                    h.assertTrue(f.level.getEntity(hen.id()) == null && f.level.getEntity(egg.id()) == null,
                            "Fixture did not reproduce the unload window");
                    LivestockService.project(f.level.getServer());
                    h.assertTrue(attempts.isEmpty(), "Tried to spawn hidden identities again " + attempts);
                } finally {
                    manager.updateChunkStatus(chunk, Visibility.TICKING);
                    bus.unregister(joining);
                }
                h.assertTrue(f.level.getEntity(hen.id()) == bird && f.level.getEntity(egg.id()) == drop,
                        "Visibility change replaced a live entity");
                bird.discard();
                drop.discard();
                LivestockService.project(f.level.getServer());
                h.assertTrue(f.level.getEntity(hen.id()) != null && f.level.getEntity(egg.id()) != null,
                        "Released identities did not return from the ledger");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void crowdedFloorRetainsReceiptUntilSpaceOpens(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), UUID.randomUUID(), f.home.id(), false, 2);
            f.data.product(egg);
            var origin = LivestockHomes.preferred(f.home);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                var pos = origin.offset(x, 0, z);
                if (!pos.equals(f.home.manager())) f.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            }
            LivestockService.project(f.level.getServer());
            h.assertTrue(f.data.egg(egg.id()).equals(egg) && f.level.getEntity(egg.id()) == null,
                    "Blocked legacy drop must wait without appearing inside a wall");
            f.level.removeBlock(origin, false);
            LivestockService.project(f.level.getServer());
            h.assertTrue(origin.equals(f.data.egg(egg.id()).position()) && f.level.getEntity(egg.id()) != null,
                    "Opening a floor cell failed to restore the pending pickup");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void damagedCoopKeepsCareAndProductionButCannotAdmit(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center);
            f.data.put(animal);
            f.data.outdoorsAllowed(f.home.id(), false);
            f.fill();
            var hopper = f.center.offset(3, 0, -3);
            f.level.removeBlock(hopper, false);
            LivestockService.onNewDay(f.level);
            var damaged = f.buildings.find(f.home.id());
            var settled = f.data.find(animal.id());
            h.assertTrue(damaged.residence() == BuildingRecord.Residence.INVALID && !LivestockHomes.accepts(damaged)
                    && !LivestockHomes.suspended(f.buildings, damaged), "Damaged coop should block admission but keep residents active");
            h.assertTrue(settled.care().age() == animal.care().age() + 1 && !LivestockService.hasHay(f.level, f.trough(), false),
                    "Resident did not eat and grow with a missing hopper");
            // FarmAnimal.dayUpdate rewards both sleeping inside with the door closed and growing after eating.
            int expectedMood = Math.min(255, animal.care().happiness() + 4 * animal.species().drain());
            h.assertTrue(settled.care().happiness() == expectedMood,
                    "Expected closed-door and growth bonuses " + expectedMood + ", got " + settled.care().happiness());
            h.assertTrue(f.data.eggs().stream().filter(e -> e.animal().equals(animal.id())).count() == 1,
                    "Fed adult hen should produce once");
            com.stardew.craft.gametest.ResidenceFixtures.place(f.level, hopper, ModBlocks.HAY_HOPPER.get());
            f.clock.setCurrentDay(f.day + 1);
            f.fill();
            LivestockService.onNewDay(f.level);
            var repaired = f.buildings.find(f.home.id());
            h.assertTrue(LivestockHomes.accepts(repaired) && repaired.tier() == f.home.tier(),
                    "Next morning failed to recognize repaired facilities without opening a menu");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void projectionDoesNotSettlePausedDaysOrResumeAnotherFarm(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            // The manager occupies center. Keep the pause fixture on a valid floor cell.
            var animal = f.animal(f.center.south(2));
            var foreign = new LivestockRecord(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), f.home.id(),
                    "Other", f.data.allocateRandomId(), animal.settledDay(), LivestockCare.purchased(), animal.location(),
                    animal.species(), "", false, true);
            f.data.put(animal);
            f.data.put(foreign);
            try {
                h.assertTrue(f.data.occupancy(f.home) == 1, "Foreign record occupied a bed");
                var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "CareOwner"));
                LivestockService.pet(player, f.projection(foreign));
                h.assertTrue(f.data.find(foreign.id()).equals(foreign), "A stale projection let the wrong farm pet an animal");
                f.clock.setCurrentTime(1200);
                LivestockOutdoors.simulateUnloaded(f.level.getServer());
                h.assertTrue(f.data.find(foreign.id()).equals(foreign), "Offscreen simulation modified a foreign animal");
                f.data.put(animal);
                f.data.pauseHome(f.home.id(), f.clock.getAbsoluteDay());
                LivestockService.project(f.level.getServer());
                h.assertTrue(f.data.find(animal.id()).equals(animal), "Entity synchronization consumed a pause receipt");
                LivestockService.onNewDay(f.level);
                var resumed = f.data.find(animal.id());
                h.assertTrue(resumed.settledDay() == f.clock.getAbsoluteDay() && resumed.care().equals(animal.care()),
                        "Daily reconciliation failed to resume without backdating care");
                h.assertTrue(f.data.find(foreign.id()).equals(foreign), "A mismatched farm inherited another home's pause");
            } finally {
                f.data.remove(foreign.id());
            }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void restoringAManagerElsewhereRelocatesAnimalsAndTheirUncollectedProducts(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center); f.data.put(animal);
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0, "egg_white", 1, f.center);
            var orphan = new LivestockWorldData.Product(UUID.randomUUID(), UUID.randomUUID(), f.home.id(), true, 2, "large_egg_white", 2, f.center);
            var outside = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0, "truffle", 1, f.outside());
            var otherHome = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), UUID.randomUUID(), false, 0, "egg_white", 1, f.center);
            f.data.product(egg); f.data.product(orphan); f.data.product(outside); f.data.product(otherHome);
            f.buildings.detachSelf(f.home.id());
            var missing = f.buildings.find(f.home.id()); var target = f.center.east(20); var claim = Fixture.bounds(target);
            f.floor(target);
            var failed = BuildingService.restoreManager(f.level, missing, target, Direction.EAST, claim, () -> InteractionResult.FAIL);
            var retry = f.buildings.find(missing.id());
            h.assertTrue(failed == InteractionResult.FAIL && retry.phase() == BuildingRecord.Phase.MISSING
                    && retry.claim().equals(missing.claim()) && retry.anchor().equals(missing.anchor())
                    && retry.revision() > missing.revision(), "Failed placement lost the original management area");
            h.assertTrue(f.data.find(animal.id()).equals(animal) && f.data.egg(egg.id()).equals(egg),
                    "Failed placement changed livestock or products");
            h.assertTrue(BuildingService.restoreManager(f.level, retry, target, Direction.EAST, claim,
                    () -> InteractionResult.SUCCESS).consumesAction(), "Manager restore failed");
            LivestockService.project(f.level.getServer());
            var moved = f.data.find(animal.id());
            h.assertTrue(moved.location() != null && moved.location().homeAnchor().equals(target) && claim.contains(moved.location().position()), "Restored manager kept the old animal position/home anchor");
            var product = f.data.egg(egg.id());
            h.assertTrue(product != null && (product.position() == null || claim.contains(product.position())), "Product remained stranded at the removed manager");
            h.assertTrue(moved.id().equals(animal.id()) && moved.care().equals(animal.care()), "Rehousing changed animal identity or care");
            h.assertTrue(moved.settledDay() == animal.settledDay(), "Restoring a manager silently skipped an unsettled night");
            h.assertTrue(f.data.egg(outside.id()).equals(outside), "Outdoor truffle moved with the manager");
            h.assertTrue(f.data.egg(otherHome.id()).equals(otherHome), "An egg left in another home followed the animal");
            var relocated = f.data.egg(orphan.id());
            h.assertTrue(relocated != null && relocated.count() == 2 && relocated.quality() == 2
                    && (relocated.position() == null || claim.contains(relocated.position())), "Sold animal's indoor product was stranded or changed");
            f.data.collect(otherHome.id());
            var saved = LivestockWorldData.load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            h.assertTrue(saved.egg(orphan.id()).equals(relocated) && saved.egg(outside.id()).equals(outside)
                    && saved.find(animal.id()).settledDay() == animal.settledDay(), "Reload changed restored records");
            LivestockService.onNewDay(f.level);
            var settled = f.data.find(animal.id());
            h.assertTrue(settled.settledDay() == f.clock.getAbsoluteDay()
                    && settled.care().ownedDays() == animal.care().ownedDays() + 1, "Outstanding night was not settled once");
            LivestockService.project(f.level.getServer());
            LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.find(animal.id()).care().equals(settled.care()), "Repeated synchronization settled the night twice");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void movingAHomeKeepsOutdoorProductsAndRechecksIndoorClassification(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0, "truffle", 1, f.outside()); f.data.product(egg);
            var after = new BuildingRecord(f.home.id(), f.home.farmId(), f.home.farmSlot(), f.home.family(), f.home.mode(), f.home.dimension(),
                    f.center.east(7), f.center.east(7), Direction.SOUTH, Fixture.bounds(f.center.east(7)), BuildingRecord.Phase.READY, 1, BuildingRecord.Residence.VALID, f.home.revision() + 1, "");
            var extras = BuildingTransferExtras.capture(f.level, f.home, after);
            BuildingTransferExtras.project(f.level, f.home, after, extras);
            h.assertTrue(!f.data.find(animal.id()).location().outside(), "An animal now inside the moved building was still marked outside");
            h.assertTrue(f.data.egg(egg.id()).position().equals(egg.position()), "An outdoor truffle moved with the building");
            // The moved footprint now covers the dig site. Moving back must still leave it there.
            var back = BuildingTransferExtras.capture(f.level, after, f.home);
            h.assertTrue(back.getList("Products", 10).isEmpty(), "A second move captured the covered truffle");
            var legacy = new CompoundTag();
            legacy.putUUID("Id", egg.id());
            legacy.putLong("Position", f.center.asLong());
            back.getList("Products", 10).add(legacy);
            BuildingTransferExtras.project(f.level, after, f.home, back);
            h.assertTrue(f.data.egg(egg.id()).equals(egg), "Replaying an old transfer moved a dig site");
            LivestockService.managerRestored(f.level, after, f.home);
            h.assertTrue(f.data.egg(egg.id()).equals(egg), "Replacing a manager moved a covered dig site");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void transferReplayFindsSeparateFloorCellsAfterEquipmentChanges(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var first = f.animal(f.center.east());
            var second = f.animal(f.center.west());
            f.data.put(first);
            f.data.put(second);
            var snapshot = BuildingTransferExtras.capture(f.level, f.home, f.home);
            // A replacement shell puts a trough under one bird and removes the other floor.
            f.level.setBlockAndUpdate(first.location().position(), ModBlocks.FEED_TROUGH.get().defaultBlockState());
            f.level.removeBlock(second.location().position().below(), false);
            BuildingTransferExtras.project(f.level, f.home, f.home, snapshot.copy());
            var firstLanding = f.data.find(first.id()).location();
            var secondLanding = f.data.find(second.id()).location();
            h.assertTrue(firstLanding != null && secondLanding != null
                    && firstLanding.environmentStamp() == first.location().environmentStamp(), "Lost the last environment update");
            BuildingTransferExtras.project(f.level, f.home, f.home, snapshot.copy());
            h.assertTrue(firstLanding.equals(f.data.find(first.id()).location()) && secondLanding.equals(f.data.find(second.id()).location()),
                    "Replay reshuffled the flock");
            LivestockService.project(f.level.getServer());
            var a = f.data.find(first.id());
            var b = f.data.find(second.id());
            h.assertTrue(a.location() != null && b.location() != null && !a.location().position().equals(b.location().position())
                    && LivestockHomes.safe(f.level, f.home.claim(), a.location().position())
                    && LivestockHomes.safe(f.level, f.home.claim(), b.location().position()),
                    "Transfer left birds on equipment, in midair or stacked");
            h.assertTrue(a.care().equals(first.care()) && b.care().equals(second.care())
                    && a.settledDay() == first.settledDay() && b.settledDay() == second.settledDay(),
                    "Landing changed care or settlement");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void movingCannotSplitAnOccupiedEquipmentFootprint(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            for (var base : java.util.List.of(f.home.claim().min().below(), f.home.claim().maxInclusive())) {
                com.stardew.craft.gametest.ResidenceFixtures.place(f.level, base, ModBlocks.INCUBATOR.get());
                boolean blocked = false;
                try { BuildingTransfer.move(f.level, f.home, f.center.east(10)); }
                catch (BuildingTransfer.Collision collision) { blocked = true; }
                h.assertTrue(blocked && f.level.getBlockEntity(base) != null
                        && f.level.getBlockState(base.above()).is(ModBlocks.INCUBATOR.get()), "Move split a machine at " + base);
                f.level.removeBlock(base.above(), false);
                h.assertTrue(f.level.isEmptyBlock(base), "Normal upper removal left a base behind");
            }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void transferProtectsUnloadedFindsButCarriesIndoorReceipts(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var hen = f.animal(f.center.east());
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), hen.id(), f.home.id(), false, 2, "egg_white", 1, f.center.south());
            var find = new LivestockWorldData.Product(UUID.randomUUID(), UUID.randomUUID(), f.home.id(), false, 0, "truffle", 1, f.outside());
            f.data.product(egg);
            f.data.product(find);
            var target = f.center.east(4);
            boolean blocked = false;
            try { BuildingTransfer.move(f.level, f.home, target, Direction.WEST); }
            catch (BuildingTransfer.Collision e) { blocked = e.pos.equals(find.position()); }
            h.assertTrue(blocked && find.equals(f.data.egg(find.id())), "Placement buried or consumed an unprojected dig site");
            f.data.collect(find.id());
            var detached = f.secondCoop();
            f.buildings.detachSelf(detached.id());
            var stored = new LivestockWorldData.Product(UUID.randomUUID(), UUID.randomUUID(), detached.id(), false, 0,
                    "egg_white", 1, detached.manager());
            f.data.product(stored);
            BuildingTransfer.move(f.level, f.home, detached.manager(), Direction.WEST);
            h.assertTrue(stored.equals(f.data.egg(stored.id())), "A detached room's stored receipt was changed");
            f.data.collect(stored.id());
            var move = BuildingTransfer.move(f.level, f.home, target, Direction.WEST);
            move.project(f.level);
            h.assertTrue(egg.at(target.west()).equals(f.data.egg(egg.id())), "Overlapping move blocked or lost the indoor receipt");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void pendingCalfWaitsForNamingAcrossRotatedTransferReplay(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var parent = f.animal(f.center.east()).species(LivestockSpecies.BROWN_COW);
            var baby = LivestockBirths.newborn(parent, f.data.allocateRandomId(), f.day);
            f.data.put(baby);
            f.data.newborn(baby.id(), true);
            f.data.put(parent);
            var target = f.center.east(8);
            var move = BuildingTransfer.move(f.level, f.home, target, Direction.WEST);
            var rows = move.extras().getList("Animals", 10);
            h.assertTrue(rows.size() == 1 && rows.getCompound(0).getUUID("Id").equals(parent.id()), "Unnamed calf reserved a floor cell");
            // Replay a legacy journal that placed the calf on the parent's landing.
            var legacy = rows.getCompound(0).copy();
            legacy.putUUID("Id", baby.id());
            rows.add(0, legacy);
            f.data.put(baby.at(parent.location()));
            var replay = BuildingTransfer.load(move.save(), f.level.registryAccess());
            h.assertTrue(f.buildings.beginTransfer(replay) == BuildingWorldData.Result.SUCCESS, "Barn move failed");
            replay.project(f.level);
            replay.project(f.level);
            f.buildings.finishTransfer(f.home.id());
            h.assertTrue(f.data.newborn(baby.id()) && f.data.find(baby.id()).location() == null
                    && f.data.occupancy(f.home.id()) == 2 && f.data.find(parent.id()).location().position().equals(target.south()),
                    "Replay lost a bed or displaced the parent");
            var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "MoveOwner"));
            h.assertTrue(LivestockBirths.name(owner, baby.id(), "Nut").isEmpty(), "Could not name calf after moving");
            var named = f.data.find(baby.id());
            h.assertTrue(named.location() != null && named.location().homeAnchor().equals(target)
                    && replay.after().claim().contains(named.location().position())
                    && !named.location().position().equals(f.data.find(parent.id()).location().position())
                    && named.extra().getString("BirthParent").equals(parent.name()), "Calf did not join the relocated herd");
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void transferChecksTheWholeBodyAtTheOuterWall(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var edge = f.center.east(4);
            f.level.setBlock(edge, Blocks.STONE.defaultBlockState(), 3);
            var cow = f.animal(edge.east()).species(LivestockSpecies.BROWN_COW);
            var point = net.minecraft.world.phys.Vec3.atBottomCenterOf(edge.east()).add(-.45, 0, 0);
            var landings = LivestockHomes.transferLandings(f.level, f.home, Map.of(cow, point), java.util.Set.of());
            var safe = landings.get(cow.id());
            h.assertTrue(safe != null && !safe.equals(point) && f.level.noCollision(cow.species().dimensions(cow.baby()).makeBoundingBox(safe)),
                    "An outdoor resident was embedded in the new wall");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_rotated_transfer", template = TEMPLATE, timeoutTicks = 300)
    public static void rotatedTransferKeepsIndoorIdentityAndRetriesACompletelyBlockedFloor(GameTestHelper h) {
        var f = new Fixture(h);
        f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var animal = f.animal(f.center.east());
                f.data.put(animal);
                var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 2, "egg_white", 1, f.center.south());
                f.data.product(egg);
                LivestockService.project(f.level.getServer());
                var pickup = (LivestockProductEntity) f.level.getEntity(egg.id());
                h.assertTrue(pickup != null, "Missing original pickup");
                pickup.tick();
                var target = f.center.east(8);
                var move = BuildingTransfer.move(f.level, f.home, target, Direction.WEST);
                h.assertTrue(f.buildings.beginTransfer(move) == BuildingWorldData.Result.SUCCESS, "Could not start rotated move");
                move.project(f.level);
                move.project(f.level);
                f.buildings.finishTransfer(f.home.id());
                LivestockService.refreshTransferredProducts(f.level, move.after());
                pickup.tick();
                h.assertTrue(!pickup.isRemoved() && pickup.blockPosition().equals(target.west()), "Pickup vanished on the first tick after rotation");
                h.assertTrue(f.data.find(animal.id()).location().position().equals(target.south())
                        && f.data.egg(egg.id()).equals(egg.at(target.west())), "Rotation changed relative position or receipt");
                var after = f.buildings.find(f.home.id());
                var snapshot = BuildingTransferExtras.capture(f.level, after, after);
                var bounds = after.claim();
                for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive()))
                    if (f.level.isEmptyBlock(pos)) f.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 18);
                BuildingTransferExtras.project(f.level, after, after, snapshot);
                h.assertTrue(f.data.find(animal.id()).location() == null && f.data.find(animal.id()).care().equals(animal.care()),
                        "Blocked transfer lost the resident or assigned a solid cell");
                f.level.removeBlock(target.south(), false);
                f.level.removeBlock(target.south().above(), false);
                LivestockService.project(f.level.getServer());
                h.assertTrue(f.data.find(animal.id()).location() != null
                        && f.data.find(animal.id()).location().position().equals(target.south()), "Resident did not retry when space opened");
            }
        }).thenSucceed();
    }

    private static BuildingRecord prefab(Fixture f, net.minecraft.resources.ResourceLocation family, int number, Direction facing) {
        return prefab(f, family, number, facing, f.center.offset(64, 0, 64));
    }

    private static BuildingRecord prefab(Fixture f, net.minecraft.resources.ResourceLocation family, int number,
                                         Direction facing, BlockPos anchor) {
        var definition = PrefabDefinitions.get(family);
        var tier = definition.tier(number);
        var rotation = PrefabDefinitions.rotation(facing);
        var manager = PrefabDefinitions.world(tier.manager(), tier.anchor(), anchor, rotation);
        return new BuildingRecord(UUID.randomUUID(), f.farm.getInstanceId(), f.farm.getSlotIndex(), family,
                BuildingRecord.Mode.PREFAB, f.level.dimension().location(), anchor, manager, facing,
                PrefabDefinitions.transform(definition.reservation(), anchor, rotation),
                BuildingRecord.Phase.READY, number, BuildingRecord.Residence.VALID, 1, "");
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void prefabBarnUpgradesKeepResidentsAndRecoverFloorProduce(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            // Deleting the test farm releases its slot but leaves the previous coop's
            // blocks in the world. Keep this expansion site separate from the coop.
            var home = prefab(f, PrefabDefinitions.BARN, 1, Direction.WEST, f.center.offset(128, 0, 128));
            LivestockHomes.load(f.level, home.claim());
            f.buildings.importCompletedPrefab("upgrade:" + home.id(), home);
            BuildingPlacementService.projectCompletedPrefab(f.level, home);
            var start = LivestockHomes.spawn(f.level, home, LivestockSpecies.SHEEP, false);
            h.assertTrue(start != null, "No original sheep landing");
            var sheep = f.animal(start).species(LivestockSpecies.SHEEP).rehome(home.id())
                    .at(new LivestockLocation(start, home.anchor(), false, 17, false));
            f.data.put(sheep);
            var wool = new LivestockWorldData.Product(UUID.randomUUID(), sheep.id(), home.id(), false, 2, "wool", 1, start);
            f.data.product(wool);
            for (int tier = 2; tier <= 3; tier++) {
                var next = BuildingTransfer.nativeCells(f.level, home, tier);
                var covered = next.keySet().stream().filter(p -> f.level.isEmptyBlock(p)
                        && f.level.getBlockState(p.below()).isFaceSturdy(f.level, p.below(), Direction.UP)).findFirst().orElseThrow();
                // Old saves can have a dig site under a later reservation. Never bury it.
                var find = new LivestockWorldData.Product(UUID.randomUUID(), sheep.id(), home.id(), false, 0, "truffle", 1, covered);
                f.data.product(find);
                boolean blocked = false;
                try { BuildingTransfer.upgrade(f.level, home); }
                catch (BuildingTransfer.Collision e) { blocked = e.pos.equals(covered); }
                h.assertTrue(blocked && find.equals(f.data.egg(find.id())), "Upgrade ignored a stationary product");
                f.data.collect(find.id());
                var upgrade = BuildingTransfer.load(BuildingTransfer.upgrade(f.level, home).save(), f.level.registryAccess());
                h.assertTrue(f.buildings.beginTransfer(upgrade) == BuildingWorldData.Result.SUCCESS, "Could not start barn upgrade");
                upgrade.project(f.level);
                upgrade.project(f.level);
                f.buildings.finishTransfer(home.id());
                home = f.buildings.find(home.id());
                LivestockService.refreshTransferredProducts(f.level, home);
                var resident = f.data.find(sheep.id());
                var product = f.data.egg(wool.id());
                h.assertTrue(home.tier() == tier && resident.care().equals(sheep.care()) && resident.location() != null
                        && LivestockHomes.floorBounds(home).contains(resident.location().position()), "Upgrade lost sheep or care");
                h.assertTrue(product.position() != null && wool.at(product.position()).equals(product)
                        && LivestockHomes.floorBounds(home).contains(product.position())
                        && f.level.getBlockState(product.position()).getCollisionShape(f.level, product.position()).isEmpty(),
                        "Upgrade lost or buried floor produce");
            }
        }
        h.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void prefabRoomsExcludePorchesPensAndRoofsInEveryRotation(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            h.assertTrue(LivestockHomes.floorBounds(f.home).equals(f.home.claim()), "Self build lost its accepted volume");
            for (var family : java.util.List.of(PrefabDefinitions.COOP, PrefabDefinitions.BARN))
                for (var tier : PrefabDefinitions.get(family).tiers()) for (var facing : Direction.Plane.HORIZONTAL) {
                    var home = prefab(f, family, tier.level(), facing);
                    var room = LivestockHomes.bounds(home);
                    var floor = LivestockHomes.floorBounds(home);
                    h.assertTrue(room.contains(home.manager()) && floor.contains(LivestockHomes.preferred(home))
                            && !floor.contains(home.manager().above()) && !room.contains(home.manager().above(6)),
                            "Manager, floor or roof classification failed for " + home);
                    h.assertTrue(!tier.animalDoors().isEmpty(), "Missing entrance");
                    for (var local : tier.animalDoors()) {
                        var door = PrefabDefinitions.world(local, tier.anchor(), home.anchor(), PrefabDefinitions.rotation(facing));
                        h.assertTrue(floor.contains(door.relative(facing.getOpposite())) && !room.contains(door)
                                && !room.contains(door.relative(facing)), "Wrong side of threshold for " + home);
                    }
                    if (family.equals(PrefabDefinitions.COOP) && tier.level() < 3) {
                        var pen = tier.level() == 1 ? new BlockPos(10, 1, 6) : new BlockPos(12, 1, 7);
                        h.assertTrue(!room.contains(PrefabDefinitions.world(pen, tier.anchor(), home.anchor(),
                                PrefabDefinitions.rotation(facing))), "Side pen counted as indoors");
                    }
                }
            h.succeed();
        }
    }

    @GameTest(batch = "animal_care_machine", template = TEMPLATE, timeoutTicks = 80)
    public static void autoPetterReportsOnlyTheRoomServedAtDawn(GameTestHelper h) {
        var f = new Fixture(h);
        var home = prefab(f, PrefabDefinitions.COOP, 3, Direction.WEST);
        var outside = home.anchor().offset(-14, 1, 3);
        var inside = LivestockHomes.preferred(home);
        f.buildings.importCompletedPrefab("petter:" + home.id(), home);
        var state = ModBlocks.AUTO_PETTER.get().defaultBlockState();
        f.level.setBlock(outside, state.setValue(AutoPetterBlock.WORKING, true), 3);
        f.level.setBlock(inside, state.setValue(AutoPetterBlock.WORKING, false), 3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.getGameTime() % 20 == 0, "Waiting for machine check"))
                .thenExecute(() -> {
                    try (f) {
                        for (var pos : java.util.List.of(outside, inside)) {
                            var machine = (AutoPetterBlockEntity) f.level.getBlockEntity(pos);
                            AutoPetterBlockEntity.serverTick(f.level, pos, f.level.getBlockState(pos), machine);
                            boolean expected = pos.equals(inside);
                            h.assertTrue(machine.isWorking() == expected
                                    && f.level.getBlockState(pos).getValue(AutoPetterBlock.WORKING) == expected,
                                    "Machine tooltip or animation disagrees with overnight coverage at " + pos);
                        }
                    } finally {
                        f.level.removeBlock(outside, false);
                        f.level.removeBlock(inside, false);
                    }
                }).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void westCoopRepairsPorchEggAndReturnsThroughActualEntrance(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var home = prefab(f, PrefabDefinitions.COOP, 3, Direction.WEST);
            var porch = home.anchor().offset(-14, 1, 3);
            var door = home.anchor().offset(-12, 1, 4);
            f.floor(home.manager());
            BuildingPlacementService.projectCompletedPrefab(f.level, home);
            var bird = f.animal(porch).rehome(home.id()).at(new LivestockLocation(porch, home.anchor(), false, 1, false));
            h.assertTrue(home.claim().contains(porch) && LivestockOutdoors.outside(f.level, home, bird),
                    "Old indoor flag hid the bird on the porch");
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), bird.id(), home.id(), false, 2, "egg_white", 1, porch);
            var truffle = new LivestockWorldData.Product(UUID.randomUUID(), bird.id(), home.id(), false, 0, "truffle", 1, porch);
            var floor = new LivestockFloor(f.level, home, java.util.List.of(bird), java.util.List.of(egg, truffle));
            var fixed = floor.place(egg);
            h.assertTrue(fixed.position() != null && LivestockHomes.floorBounds(home).contains(fixed.position())
                    && fixed.equals(egg.at(fixed.position())) && floor.place(truffle).equals(truffle),
                    "Porch repair lost the egg or moved an outdoor find");
            var fresh = floor.place(new LivestockWorldData.Product(UUID.randomUUID(), bird.id(), home.id(), false, 0, "egg_white", 1, null));
            h.assertTrue(fresh.position() != null && LivestockHomes.floorBounds(home).contains(fresh.position())
                    && !fresh.position().equals(fixed.position()), "Outdoor bird laid outside or stacked two eggs");
            LivestockOutdoors.setDoor(f.level, home, true);
            var inside = LivestockOutdoors.reachableHome(f.level, f.farm, home, porch, bird.species().dimensions(false));
            h.assertTrue(inside != null && LivestockHomes.floorBounds(home).contains(inside)
                    && f.level.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),
                    "Return stopped on porch or could not cross the opened door");
            LivestockOutdoors.setDoor(f.level, home, false);
            h.assertTrue(!f.level.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),
                    "Closing grazing left the prefab entrance open");
            f.data.put(bird);
            var journal = BuildingTransferExtras.capture(f.level, home, home);
            h.assertTrue(!journal.getList("Animals", 10).getCompound(0).getBoolean("Follow"),
                    "Porch bird would be carried away with the house");
            f.level.setBlock(porch, Blocks.STONE.defaultBlockState(), 3);
            BuildingTransferExtras.project(f.level, home, home, journal);
            h.assertTrue(LivestockHomes.floorBounds(home).contains(f.data.find(bird.id()).location().position()),
                    "Replacement wall trapped the stationary porch bird");
            h.succeed();
        }
    }

    @GameTest(batch = "animal_shelf", template = TEMPLATE, timeoutTicks = 240)
    public static void westCoopRestoresShelfResidentAndRejectsRaisedRoutes(GameTestHelper h) {
        var f = new Fixture(h);
        var home = prefab(f, PrefabDefinitions.COOP, 3, Direction.WEST);
        var shelf = home.anchor().offset(-10, 3, 3);
        var chunk = new ChunkPos(shelf);
        f.level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.isPositionEntityTicking(shelf)
                && f.level.areEntitiesLoaded(chunk.toLong()), "Waiting for shelf")).thenExecute(() -> {
            try (f) {
                f.floor(home.manager());
                BuildingPlacementService.projectCompletedPrefab(f.level, home);
                h.assertTrue(f.buildings.importCompletedPrefab("shelf:" + home.id(), home) == BuildingWorldData.Result.SUCCESS,
                        "Cannot register shelf fixture");
                var room = LivestockHomes.bounds(home);
                var floor = LivestockHomes.floorBounds(home);
                h.assertTrue(LivestockHomes.aboveFloor(home, room, shelf) && f.level.getBlockState(shelf.below()).is(Blocks.OAK_LOG),
                        "Lost the west coop shelf from the player reproduction");
                var saved = f.animal(shelf).rehome(home.id()).at(new LivestockLocation(shelf, home.anchor(), false, 123, true));
                f.data.put(saved);
                LivestockService.project(f.level.getServer());
                var bird = (LivestockEntity) f.level.getEntity(saved.id());
                var restored = f.data.find(saved.id());
                h.assertTrue(bird != null && floor.contains(bird.blockPosition())
                        && restored.location().equals(saved.location().onFloor(bird.blockPosition()))
                        && restored.care().equals(saved.care()), "Reload lost the resident, care clock or floor");
                h.assertTrue(!LivestockOutdoors.navigate(bird, f.farm, home, shelf, true), "Open door allowed a shelf target");

                var brain = new LivestockBrain(bird);
                bird.setPos(shelf.getBottomCenter());
                bird.setOnGround(false);
                bird.tickCount = 20;
                brain.tick();
                h.assertTrue(bird.blockPosition().equals(shelf) && !f.data.find(saved.id()).location().outside(),
                        "An airborne resident was moved or classified outdoors");
                bird.setOnGround(true);
                bird.tickCount = 40;
                brain.tick();
                h.assertTrue(floor.contains(bird.blockPosition()) && f.data.find(saved.id()).location().position().equals(bird.blockPosition()),
                        "Grounded shelf resident did not recover in place");

                bird.discard();
                f.data.put(saved);
                f.clock.setCurrentTime(1201);
                LivestockOutdoors.simulateUnloaded(f.level.getServer());
                h.assertTrue(floor.contains(f.data.find(saved.id()).location().position()), "Sleeping offscreen resident stayed on shelf");
            } finally {
                f.level.setChunkForced(chunk.x, chunk.z, false);
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void selfBuiltRaisedLandingRemainsWalkable(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var start = f.center.south(2);
            var step = start.east();
            f.level.setBlock(step, Blocks.STONE.defaultBlockState(), 3);
            var resident = f.animal(start);
            f.data.put(resident);
            var bird = f.projection(resident);
            h.assertTrue(!LivestockHomes.aboveFloor(f.home, f.home.claim(), step.above())
                    && LivestockOutdoors.navigate(bird, f.farm, f.home, step.above(), false),
                    "Self-built step was treated as prefab furniture");
            // A silent edit, like clearing a room before its chunk starts ticking, can
            // leave the server path cache pointing at the top of a removed block.
            bird.getNavigation().stop();
            f.level.getPathTypeCache().getOrCompute(f.level, step);
            f.level.setBlock(step, Blocks.AIR.defaultBlockState(), 0);
            h.assertTrue(f.level.getPathTypeCache().getOrCompute(f.level, step)
                    == net.minecraft.world.level.pathfinder.PathType.BLOCKED, "Fixture did not retain the stale step");
            h.assertTrue(LivestockOutdoors.navigate(bird, f.farm, f.home, step.east(), false),
                    "Could not cross the cleared floor");
            var path = bird.getNavigation().getPath();
            for (int i = 0; i < path.getNodeCount(); i++)
                h.assertTrue(path.getNode(i).y == start.getY(), "Route still climbs a removed step");
        }
        h.succeed();
    }

    @GameTest(batch = "animal_care_prefab_walk", template = TEMPLATE, timeoutTicks = 460)
    public static void adultHenWalksBothWaysThroughOpenWestDoor(GameTestHelper h) {
        var f = new Fixture(h);
        var home = prefab(f, PrefabDefinitions.COOP, 3, Direction.WEST);
        // Next to the upright shutter that previously fooled both searches.
        var start = home.anchor().offset(-11, 1, 6);
        var door = home.anchor().offset(-12, 1, 4);
        var grass = door.west(3);
        var chunk = new ChunkPos(door);
        f.level.setChunkForced(chunk.x, chunk.z, true);
        var animal = f.animal(start).rehome(home.id()).at(new LivestockLocation(start, home.anchor(), false, 0, false));
        var bird = f.projection(animal);
        var flock = new java.util.ArrayList<LivestockEntity>();
        flock.add(bird);
        boolean[] crossed = new boolean[2];
        String[] route = {"none"};
        Runnable cleanup = () -> {
            f.level.setChunkForced(chunk.x, chunk.z, false);
            f.close();
        };
        h.onEachTick(() -> {
            if (h.getTick() == 450) {
                cleanup.run();
                h.fail("Incomplete doorway walk at " + bird.position() + ", crossed "
                        + java.util.Arrays.toString(crossed) + ", route " + route[0]);
            }
            var path = bird.getNavigation().getPath();
            if (path != null && !path.isDone()) {
                var nodes = new java.util.ArrayList<BlockPos>();
                for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) nodes.add(path.getNode(i).asBlockPos());
                route[0] = nodes.toString();
            }
            if (bird.blockPosition().equals(door)) crossed[f.clock.getCurrentTime() >= 1020 ? 1 : 0] = true;
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.isPositionEntityTicking(door)
                && f.level.areEntitiesLoaded(chunk.toLong()), "Waiting for the coop")).thenExecute(() -> {
            f.floor(home.manager());
            BuildingPlacementService.projectCompletedPrefab(f.level, home);
            h.assertTrue(f.buildings.importCompletedPrefab("walk:" + home.id(), home) == BuildingWorldData.Result.SUCCESS,
                    "Cannot register the test coop");
            LivestockOutdoors.setDoor(f.level, home, true);
            f.level.setBlock(grass, ModBlocks.PASTURE_GRASS.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 4), 3);
            f.data.put(animal);
            h.assertTrue(f.level.addFreshEntity(bird), "Cannot add adult hen");
            bird.getRandom().setSeed(0);
            bird.tickCount = 19;
        }).thenWaitUntil(() -> h.assertTrue(crossed[0] && f.data.find(animal.id()).care().fullness() == 255,
                "Hen did not cross the open door and eat, position " + bird.position()))
                .thenExecute(() -> f.clock.setCurrentTime(1020))
                .thenWaitUntil(() -> h.assertTrue(crossed[1] && LivestockHomes.bounds(home).contains(bird.blockPosition()),
                        "Hen did not walk back through the door, position " + bird.position()))
                .thenExecute(() -> {
                    // Reproduce three residents pushing each other into the two west doorposts.
                    bird.getNavigation().stop();
                    bird.teleportTo(door.getX() - .31, door.getY(), door.getZ() + .23);
                    for (int i = 0; i < 2; i++) {
                        var duck = f.animal(door.west()).rehome(home.id()).species(LivestockSpecies.DUCK)
                                .at(new LivestockLocation(door.west(), home.anchor(), true, 0, false));
                        if (i == 1) duck = duck.withCare(f.clock.getAbsoluteDay(), LivestockCare.purchased());
                        f.data.put(duck);
                        var mob = f.projection(duck);
                        mob.moveTo(door.getX() - (i == 0 ? .31 : .89), door.getY(), door.getZ() + (i == 0 ? .88 : .35));
                        h.assertTrue(f.level.addFreshEntity(mob), "Could not add returning duck");
                        flock.add(mob);
                    }
                }).thenWaitUntil(() -> h.assertTrue(flock.stream().allMatch(mob -> !mob.isRemoved()
                        && LivestockHomes.bounds(home).contains(mob.blockPosition())), "Flock jammed at the doorway"))
                .thenExecute(cleanup).thenSucceed();
    }

    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final StardewTimeManager clock = StardewTimeManager.get();
        final int oldDay = clock.getCurrentDay(), oldTime = clock.getCurrentTime(), oldSeason = clock.getCurrentSeason();
        final String weather;
        final UUID owner = UUID.randomUUID();
        final FarmInstanceRegistry farms;
        final FarmInstance farm;
        final BuildingWorldData buildings;
        final LivestockWorldData data;
        final BlockPos center;
        final BuildingRecord home;
        final int day = 10;

        Fixture(GameTestHelper h) { this(h, PrefabDefinitions.COOP); }
        Fixture(GameTestHelper h, net.minecraft.resources.ResourceLocation family) {
            level = h.getLevel(); weather = WeatherManager.getCurrentWeather(level);
            clock.setCurrentSeason(0); clock.setCurrentDay(day); clock.setCurrentTime(600); WeatherManager.setWeather(level, "Sun");
            farms = FarmInstanceRegistry.get(level.getServer()); farm = farms.createFarm(owner, "Care", "Care", FarmType.STANDARD); farm.markInitialized();
            center = farm.getFarmBoundsMin().offset(20, 4, 20); floor(center);
            buildings = BuildingWorldData.get(level.getServer()); data = LivestockWorldData.get(level.getServer());
            level.setBlock(center, PrefabDefinitions.managerBlock(family).defaultBlockState(), 3);
            for (int i = 0; i < 4; i++) level.setBlock(center.offset(i - 3, 0, -3), ModBlocks.FEED_TROUGH.get().defaultBlockState(), 3);
            com.stardew.craft.gametest.ResidenceFixtures.place(level, center.offset(3, 0, -3), ModBlocks.HAY_HOPPER.get());
            var record = BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(), family, BuildingRecord.Mode.SELF_BUILT,
                    level.dimension().location(), center, center, Direction.SOUTH, bounds(center));
            buildings.register(record); buildings.acceptSelf(record.id(), record.revision(), 1);
            BuildingResidence.refresh(level, buildings.find(record.id())); home = buildings.find(record.id());
        }
        BuildingRecord secondCoop() {
            var pos = center.east(40);
            floor(pos);
            level.setBlock(pos, ModBlocks.COOP_MANAGER.get().defaultBlockState(), 3);
            for (int i = 0; i < 4; i++)
                level.setBlock(pos.offset(i - 3, 0, -3), ModBlocks.FEED_TROUGH.get().defaultBlockState(), 3);
            com.stardew.craft.gametest.ResidenceFixtures.place(level, pos.offset(3, 0, -3), ModBlocks.HAY_HOPPER.get());
            var record = BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(), PrefabDefinitions.COOP,
                    BuildingRecord.Mode.SELF_BUILT, level.dimension().location(), pos, pos, Direction.SOUTH, bounds(pos));
            buildings.register(record);
            buildings.acceptSelf(record.id(), record.revision(), 1);
            BuildingResidence.refresh(level, buildings.find(record.id()));
            return buildings.find(record.id());
        }
        BuildingRecord deluxe(BuildingRecord record) {
            var pos = record.manager();
            for (int x = -3; x <= 2; x++) for (int z : new int[]{-3, 3})
                level.setBlock(pos.offset(x, 0, z), ModBlocks.AUTOFEED_TROUGH.get().defaultBlockState(), 3);
            com.stardew.craft.gametest.ResidenceFixtures.place(level, pos.offset(-2, 0, -1), ModBlocks.INCUBATOR.get());
            for (int tier = 2; tier <= 3; tier++) {
                buildings.acceptSelf(record.id(), record.revision(), BuildingResidence.scan(level, record.claim(), record.family()).eligibleTier());
                record = buildings.find(record.id());
            }
            BuildingResidence.refresh(level, record);
            record = buildings.find(record.id());
            if (record.tier() != 3 || record.residence() != BuildingRecord.Residence.VALID)
                throw new AssertionError("Deluxe coop fixture is incomplete");
            return record;
        }
        static BuildingBounds bounds(BlockPos pos) { return new BuildingBounds(pos.offset(-4, 0, -4), pos.offset(5, 4, 5)); }
        void floor(BlockPos pos) {
            for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
                var p = pos.offset(x, 0, z); level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 0; y < 4; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        BlockPos outside() { return center.east(7); }
        BlockPos trough() { return center.offset(-3, 0, -3); }
        void fill() { ((FeedTroughBlockEntity) level.getBlockEntity(trough())).setHayPresent(true); }
        LivestockRecord animal(BlockPos pos) {
            return new LivestockRecord(UUID.randomUUID(), owner, farm.getInstanceId(), home.id(), "Care", data.allocateRandomId(), clock.getAbsoluteDay() - 1,
                    new LivestockCare(5, 5, 500, 200, 0, 0, 0, true),
                    new LivestockLocation(pos, home.anchor(), !bounds(center).contains(pos), clock.getAbsoluteDay() * 144 + 60, false), LivestockSpecies.WHITE_CHICKEN, "", false, true);
        }
        LivestockEntity projection(LivestockRecord animal) {
            var entity = (LivestockEntity) LivestockProjection.create(level, animal); entity.setUUID(animal.id()); LivestockProjection.refresh(entity, animal);
            var p = animal.location().position(); entity.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5); entity.setOnGround(true); return entity;
        }
        void force() { for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { var c = new ChunkPos(center); level.setChunkForced(c.x + x, c.z + z, true); } }
        void ready(GameTestHelper h) { ready(h, center); }
        void ready(GameTestHelper h, BlockPos pos) {
            h.assertTrue(level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(new ChunkPos(pos).toLong()),
                    "Waiting for entities at " + pos);
        }
        @Override public void close() {
            for (var animal : data.all()) if (animal.farm().equals(farm.getInstanceId())) { var entity = level.getEntity(animal.id()); if (entity != null) entity.discard(); }
            for (var egg : data.eggs()) if (egg.home().equals(home.id())) { var entity = level.getEntity(egg.id()); if (entity != null) entity.discard(); }
            farms.deleteFarm(owner);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { var c = new ChunkPos(center); level.setChunkForced(c.x + x, c.z + z, false); }
            clock.setCurrentDay(oldDay); clock.setCurrentTime(oldTime); clock.setCurrentSeason(oldSeason); WeatherManager.setWeather(level, weather);
        }
    }
}
