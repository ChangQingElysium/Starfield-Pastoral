package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import com.stardew.craft.communitycenter.CinemaBoxOfficeView;
import com.stardew.craft.communitycenter.TownExterior;
import com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene;
import com.stardew.craft.communitycenter.state.FarmTownHistory;
import com.stardew.craft.communitycenter.state.RoomRestoration;
import com.stardew.craft.communitycenter.data.BundleDefinition;
import com.stardew.craft.communitycenter.reward.AreaCompletionService;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterMigration;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.joja.JojaCDService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.mining.MountainBoulder;
import com.stardew.craft.money.SharedMoneyService;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 第 0 批：社区中心／Joja 进度按农场共享、旧档合并与 Joja 路线不写 ccIsComplete。 */
@GameTestHolder("stardewcraft_joja_membership")
@PrefixGameTestTemplate(false)
public final class CommunityCenterFarmShareGameTests {

    private static UUID[] farmWithMember(GameTestHelper helper) {
        var registry = FarmInstanceRegistry.get(helper.getLevel().getServer());
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        registry.createFarm(owner, "CcOwner", "CC share", FarmType.STANDARD);
        helper.assertTrue(registry.addMember(owner, member), "Member could not join the test farm");
        return new UUID[]{owner, member};
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void sharedMartClosesPerFarm(GameTestHelper h) {
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
        var registry = FarmInstanceRegistry.get(level.getServer());
        UUID[] home = farmWithMember(h);
        UUID[] other = farmWithMember(h);
        var player = FakePlayerFactory.get(level, new GameProfile(home[1], "MartVisitor"));
        var neighbor = FakePlayerFactory.get(level, new GameProfile(other[0], "MartNeighbor"));
        var pos = new net.minecraft.core.BlockPos(108, 45, -19);
        var rule = level.getGameRules().getRule(com.stardew.craft.core.ModGameRules.RULE_STARDEW_ALLOW_PUBLIC_BUILDING);
        boolean original = rule.get();
        try {
            rule.set(false, level.getServer());
            h.assertTrue(!com.stardew.craft.event.FarmAreaProtectionEvents.canBuildAt(player, pos), "Unprotected store");
            rule.set(true, level.getServer());
            h.assertTrue(com.stardew.craft.event.FarmAreaProtectionEvents.canBuildAt(player, pos)
                    && com.stardew.craft.event.FarmAreaProtectionEvents.canBuildAt(neighbor, pos), "Not a shared public room");
            FarmTownHistory.record(CommunityCenterSavedData.get(level), home[0], FarmTownHistory.REOPENED,
                    StardewTimeManager.get().getAbsoluteDay());
            h.assertTrue(CommunityCenterOwnership.hasReopened(player) && !CommunityCenterOwnership.hasReopened(neighbor),
                    "One farm closed another farm's store");
            // Pierre uses the town milestone even for a member who never attended personally.
            h.assertTrue(!com.stardew.craft.cutscene.server.EventSeenData.get(level).hasSeen(home[1], "191393"),
                    "Test requires a non-attending member");
            var emily = com.stardew.craft.npc.data.NpcDataRegistry.dialogues().get("emily")
                    .getAsJsonObject("interactions").getAsJsonObject("fall_15");
            String bus = emily.get("farm_mail").getAsString();
            CCStoryFlags.addFarmFlagForTomorrow(player, bus);
            h.assertTrue(!CCStoryFlags.farmHasFlag(player, bus), "Emily announced tomorrow's repair early");
            CCStoryFlags.addFarmFlag(player, bus);
            h.assertTrue(CCStoryFlags.farmHasFlag(player, bus) && !CCStoryFlags.farmHasFlag(neighbor, bus),
                    "Emily used another town's bus");
            var reason = com.stardew.craft.shop.ShopHoursService.closedPortalReason(player, "joja_mart_enter");
            h.assertTrue(net.minecraft.network.chat.Component.translatable("stardewcraft.shop.jojamart.out_of_business")
                    .equals(reason), "Former store still admits this farm");
        } finally {
            rule.set(original, level.getServer());
            registry.deleteFarm(home[0]);
            registry.deleteFarm(other[0]);
        }
        h.succeed();
    }

    /** A farmhand still holding the finished note keeps the scene waiting when the owner walks in. */
    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void ownerEntryWaitsForDonorPresent(GameTestHelper h) {
        var level = h.getLevel();
        var registry = FarmInstanceRegistry.get(level.getServer());
        UUID owner = UUID.randomUUID();
        registry.createFarm(owner, "CcOwner", "CC share", FarmType.STANDARD);
        UUID member = UUID.randomUUID();
        h.assertTrue(registry.addMember(owner, member), "Donor could not join the test farm");
        var donor = FakePlayerFactory.get(level, new GameProfile(member, "BundleDonor"));
        level.players().add(donor);
        try {
            donor.containerMenu = new com.stardew.craft.communitycenter.menu.BundleMenu(1, donor.getInventory(), 0);
            AreaRestoreCutscene.start(level, 0, donor.getUUID());
            AreaRestoreCutscene.start(level, 0, owner);
            AreaRestoreCutscene.tick();
            h.assertTrue(!AreaRestoreCutscene.isRunning() && AreaRestoreCutscene.hasQueuedRestore(level, owner),
                    "Owner entry started the room under the donor's open note");
            donor.containerMenu = donor.inventoryMenu;
            AreaRestoreCutscene.tick();
            h.assertTrue(AreaRestoreCutscene.restoring(level, owner), "Closing the note did not start the room");
        } finally {
            AreaRestoreCutscene.reset();
            level.players().remove(donor);
            donor.containerMenu = donor.inventoryMenu;
            registry.deleteFarm(CommunityCenterOwnership.key(owner));
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void queuedRepairStaysWithTown(GameTestHelper h) {
        var level = h.getLevel();
        var registry = FarmInstanceRegistry.get(level.getServer());
        UUID[] home = farmWithMember(h);
        UUID[] other = farmWithMember(h);
        UUID successor = UUID.randomUUID();
        try {
            RoomRestoration.queue(home[0], 1, 4);
            AreaRestoreCutscene.start(level, 0, other[0]);
            AreaRestoreCutscene.start(level, 1, home[1]);
            h.assertTrue(AreaRestoreCutscene.hasQueuedRestore(level, home[0]), "Repair did not queue");
            h.assertTrue(registry.removeMember(home[0], home[1]) && registry.addMember(other[0], home[1]), "Move donor");
            h.assertTrue(AreaRestoreCutscene.hasQueuedRestore(level, home[0])
                    && !AreaRestoreCutscene.hasQueuedRestore(level, other[0]), "Repair followed donor");
            h.assertTrue(registry.transferFarm(other[0], other[1], "Neighbor"), "Transfer active hall");
            AreaRestoreCutscene.tick();
            h.assertTrue(AreaRestoreCutscene.restoring(level, home[0])
                    && !AreaRestoreCutscene.hasQueuedRestore(level, home[0])
                    && !AreaRestoreCutscene.restoring(level, other[1]), "Wrong hall started");
            h.assertTrue(registry.transferFarm(home[0], successor, "Successor"), "Transfer town");
            AreaRestoreCutscene.tick();
            h.assertTrue(!AreaRestoreCutscene.isRunning(), "Continued at former owner's hall");
            var provider = level.registryAccess();
            var saved = CommunityCenterSavedData.load(CommunityCenterSavedData.get(level)
                    .save(new CompoundTag(), provider), provider);
            var repair = saved.getAddonData(successor, RoomRestoration.KEY);
            h.assertTrue(repair != null && repair.getCompound("1").getInt("Color") == 4
                    && !repair.getCompound("1").getBoolean("Repaired")
                    && saved.getAddonData(other[1], RoomRestoration.KEY) == null, "Wrong saved repair after transfer");
            var origin = com.stardew.craft.interior.PlayerInteriorAllocator.get(level).getCCOrigin(successor);
            RoomRestoration.resume(level, successor, origin);
            h.assertTrue(AreaRestoreCutscene.restoring(level, successor), "Successor cannot resume repair");
            AreaRestoreCutscene.reset();
            h.assertTrue(RoomRestoration.needsRepair(successor, 1) && RoomRestoration.color(successor, 1) == 4
                    && !RoomRestoration.pending(other[1]), "Interrupted repair moved or disappeared");
        } finally {
            AreaRestoreCutscene.reset();
            registry.deleteFarm(CommunityCenterOwnership.key(home[0]));
            registry.deleteFarm(CommunityCenterOwnership.key(other[0]));
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void warehouseStockSurvivesSuccession(GameTestHelper h) {
        var level = h.getLevel();
        var registry = FarmInstanceRegistry.get(level.getServer());
        UUID[] home = farmWithMember(h);
        UUID[] other = farmWithMember(h);
        UUID successor = UUID.randomUUID();
        var seen = com.stardew.craft.cutscene.server.EventSeenData.get(level);
        try {
            seen.markSeen(home[1], "502261");
            h.assertTrue(!FarmTownHistory.warehouseStockUnlocked(level, home[0]), "Member substituted for host");
            seen.markSeen(home[0], "502261");
            h.assertTrue(FarmTownHistory.warehouseStockUnlocked(level, home[1]), "Host did not unlock stock");
            h.assertTrue(registry.transferFarm(home[0], successor, "Successor"), "Transfer town");
            h.assertTrue(!seen.hasSeen(successor, "502261") && FarmTownHistory.warehouseStockUnlocked(level, successor),
                    "Transfer copied attendance or lost stock");
            h.assertTrue(registry.removeMember(successor, home[0]) && registry.addMember(other[0], home[0]), "Move founder");
            h.assertTrue(!FarmTownHistory.warehouseStockUnlocked(level, home[0])
                    && FarmTownHistory.warehouseStockUnlocked(level, home[1]), "Stock followed founder");
        } finally {
            registry.deleteFarm(registry.getFarm(successor) != null ? successor : home[0]);
            registry.deleteFarm(other[0]);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void fishTankMailAndBoulderOpenTogetherNextMorning(GameTestHelper h) {
        UUID[] farm = farmWithMember(h);
        var owner = FakePlayerFactory.get(h.getLevel(), new GameProfile(farm[0], "TankOwner"));
        var member = FakePlayerFactory.get(h.getLevel(), new GameProfile(farm[1], "TankMember"));
        var time = StardewTimeManager.get();
        int day = time.getCurrentDay();
        AreaCompletionService.completeByBundles(member, 2);
        h.assertTrue(CCStoryFlags.farmHasOrWillHave(owner, CCStoryFlags.CC_FISH_TANK)
                && !CCStoryFlags.farmHasFlag(member, CCStoryFlags.CC_FISH_TANK)
                && !MountainBoulder.cleared(owner), "Fish tank reward must wait for overnight repair");
        try {
            time.setCurrentDay(day + 1);
            h.assertTrue(CCStoryFlags.farmHasFlag(owner, CCStoryFlags.CC_FISH_TANK)
                    && MountainBoulder.cleared(member)
                    && MountainBoulder.JUNIMO.equals(MountainBoulder.nightScene(owner, time.getAbsoluteDay())),
                    "Farm mail and Junimo boulder repair must agree the next morning");
        } finally {
            time.setCurrentDay(day);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void cartCataloguesFollowEffectiveFarmRoute(GameTestHelper h) {
        UUID[] farm = farmWithMember(h);
        var host = FakePlayerFactory.get(h.getLevel(), new GameProfile(farm[0], "CartHost"));
        UUID member = farm[1];
        CCStoryFlags.addFarmFlag(host, CCStoryFlags.CC_IS_COMPLETE);
        for (int i = 0; i < 5; i++) CCStoryFlags.addFarmFlag(host, CCStoryFlags.jojaButtonToCcFlag(i));
        CCStoryFlags.addFarmFlagForTomorrow(host, CCStoryFlags.CC_BULLETIN);
        h.assertTrue(!CCStoryFlags.farmCompletedCommunityRoute(member)
                && !CCStoryFlags.farmCompletedJojaRoute(member), "Premature catalogue eligibility");
        CCStoryFlags.addFarmFlag(host, CCStoryFlags.CC_BULLETIN);
        h.assertTrue(CCStoryFlags.farmCompletedCommunityRoute(member), "Six rooms should count for a farmhand");
        var registry = FarmInstanceRegistry.get(h.getLevel().getServer());
        registry.removeMember(farm[0], member);
        UUID[] other = farmWithMember(h);
        h.assertTrue(registry.addMember(other[0], member), "Could not switch farms");
        var buyer = FakePlayerFactory.get(h.getLevel(), new GameProfile(other[0], "CartBuyer"));
        for (int i = 0; i < 4; i++) CCStoryFlags.addFarmFlag(buyer, CCStoryFlags.jojaButtonToCcFlag(i));
        CCStoryFlags.addFarmFlagForTomorrow(buyer, CCStoryFlags.JOJA_FISH_TANK);
        h.assertTrue(!CCStoryFlags.farmCompletedCommunityRoute(member)
                && !CCStoryFlags.farmCompletedJojaRoute(member), "Old farm or queued repair counted");
        CCStoryFlags.addFarmFlag(buyer, CCStoryFlags.JOJA_FISH_TANK);
        h.assertTrue(CCStoryFlags.farmCompletedJojaRoute(member), "Mixed repairs should qualify");
        CCStoryFlags.addFarmFlag(buyer, CCStoryFlags.CC_FISH_TANK);
        CCStoryFlags.addFarmFlag(buyer, CCStoryFlags.CC_BULLETIN);
        CCStoryFlags.addFarmFlag(buyer, CCStoryFlags.JOJA_MEMBER);
        h.assertTrue(!CCStoryFlags.farmCompletedCommunityRoute(member), "Membership excludes the community route");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void changingFarmDoesNotMoveOrdersOrMembership(GameTestHelper h) {
        UUID[] farm = farmWithMember(h);
        var registry = FarmInstanceRegistry.get(h.getLevel().getServer());
        var host = FakePlayerFactory.get(h.getLevel(), new GameProfile(farm[0], "OrderHost"));
        var mate = FakePlayerFactory.get(h.getLevel(), new GameProfile(farm[1], "OrderMate"));
        UUID other = UUID.randomUUID();
        registry.createFarm(other, "Neighbor", "Other", FarmType.STANDARD);
        try {
            CCStoryFlags.addFlag(mate, CCStoryFlags.CAN_READ_JUNIMO);
            CCStoryFlags.addFarmFlag(host, CCStoryFlags.JOJA_MEMBER);
            SharedMoneyService.setMoney(host, 100000);
            JojaCDService.openMenu(host);
            JojaCDService.openMenu(mate);
            JojaCDService.handlePurchase(host, 1);
            JojaCDService.handlePurchase(mate, 2);
            h.assertTrue(!CCStoryFlags.farmHasOrWillHave(host, CCStoryFlags.CC_CRAFTS_ROOM),
                    "Two open forms bought different projects on one day");
            var mail = PlayerDataManager.get().getOrCreateData(farm[1]);
            Integer due = mail.queuedMailFlagDay(CCStoryFlags.JOJA_BOILER_ROOM);
            h.assertTrue(due != null, "No queued order");
            var seen = com.stardew.craft.cutscene.server.EventSeenData.get(h.getLevel());
            seen.markSeen(farm[1], "502261");
            h.assertTrue(registry.removeMember(farm[0], farm[1]) && registry.addMember(other, farm[1]), "Change farm");
            CommunityCenterMigration.onLogin(mate);
            h.assertTrue(!CCStoryFlags.isJojaMember(mate) && !mail.hasMailFlagForTomorrow(CCStoryFlags.CC_BOILER_ROOM)
                    && !CCStoryFlags.farmHasOrWillHave(mate, CCStoryFlags.JOJA_BOILER_ROOM), "Order or membership crossed farms");
            h.assertTrue(!seen.hasSeen(farm[1], "502261"), "Warehouse ceremony crossed farms");
            h.assertTrue(CCStoryFlags.canReadJunimoText(mate), "Lost personal forest magic");
            h.assertTrue(registry.removeMember(other, farm[1]) && registry.addMember(farm[0], farm[1]), "Return home");
            h.assertTrue(seen.hasSeen(farm[1], "502261") && !seen.hasSeen(farm[0], "502261"),
                    "Returning spectator lost attendance or shared it with the owner");
            h.assertTrue(CCStoryFlags.isJojaMember(mate) && due.equals(mail.queuedMailFlagDay(CCStoryFlags.JOJA_BOILER_ROOM)),
                    "Returning member lost original order date");
        } finally {
            JojaCDService.handleClose(host, false);
            JojaCDService.handleClose(mate, false);
            registry.deleteFarm(other);
            registry.deleteFarm(farm[0]);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void exteriorChangesWithFarmAtTheSameStreetAddress(GameTestHelper h) {
        var world = h.getLevel().getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        h.assertTrue(world != null, "Stardew Valley dimension missing");
        var registry = FarmInstanceRegistry.get(world.getServer());
        UUID[] users = farmWithMember(h);
        var owner = FakePlayerFactory.get(world, new GameProfile(users[0], "ExteriorOwner"));
        var member = FakePlayerFactory.get(world, new GameProfile(users[1], "ExteriorHand"));
        UUID otherId = UUID.randomUUID();
        registry.createFarm(otherId, "Neighbor", "Neighbor farm", FarmType.STANDARD);
        var neighbor = FakePlayerFactory.get(world, new GameProfile(otherId, "Neighbor"));
        var door = new net.minecraft.core.BlockPos(53, 66, -52);
        var data = CommunityCenterSavedData.get(world);
        checkBuildings(h, owner, TownExterior.CENTER_OLD, TownExterior.STORE);
        CCStoryFlags.addFarmFlag(owner, CCStoryFlags.JOJA_MEMBER);
        checkBuildings(h, member, TownExterior.WAREHOUSE, TownExterior.STORE);
        CCStoryFlags.addFarmFlag(neighbor, CCStoryFlags.CC_IS_COMPLETE);
        checkBuildings(h, neighbor, TownExterior.CENTER_RESTORED, TownExterior.STORE);
        com.stardew.craft.cutscene.server.EventSeenData.get(world).markSeen(otherId,
                com.stardew.craft.npc.runtime.TownCeremonyAwards.COMMUNITY);
        checkBuildings(h, neighbor, TownExterior.CENTER_RESTORED, TownExterior.STORE_RUINS);
        var sealed = new net.minecraft.core.BlockPos(108, 65, -17);
        h.assertTrue(!CinemaBoxOfficeView.resolve(neighbor).state(sealed).isAir(), "Ruined store opened before lightning");
        CCStoryFlags.addFarmFlag(neighbor, CCStoryFlags.ABANDONED_OPEN);
        h.assertTrue(CinemaBoxOfficeView.resolve(neighbor).state(sealed).isAir(), "Lightning left the boarded door in place");
        var order = new CompoundTag();
        order.putInt("BuildDay", com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
        order.putBoolean("Joja", true);
        data.putAddonData(users[0], CCStoryFlags.CINEMA_RECORD, order.copy());
        checkBuildings(h, owner, TownExterior.CENTER_CINEMA, TownExterior.STORE);
        checkBuildings(h, member, TownExterior.CENTER_CINEMA, TownExterior.STORE);
        h.assertTrue(CinemaBoxOfficeView.resolve(owner).state(door) != CinemaBoxOfficeView.resolve(neighbor).state(door),
                "Different farms have identical geometry at the cinema door");
        order.putBoolean("Joja", false);
        data.putAddonData(otherId, CCStoryFlags.CINEMA_RECORD, order);
        checkBuildings(h, neighbor, TownExterior.CENTER_RESTORED, TownExterior.STORE_CINEMA);
        h.assertTrue(registry.removeMember(users[0], users[1]) && registry.addMember(otherId, users[1]), "Farm switch failed");
        checkBuildings(h, member, TownExterior.CENTER_RESTORED, TownExterior.STORE_CINEMA);
        checkBuildings(h, owner, TownExterior.CENTER_CINEMA, TownExterior.STORE);
        h.succeed();
    }

    private static void checkBuildings(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player,
                                       TownExterior center, TownExterior store) {
        var view = CinemaBoxOfficeView.resolve(player);
        helper.assertTrue(view.center() == center && view.store() == store, "Wrong exteriors: " + view);
        helper.assertTrue(center.template().appearances().size() > 0 && store.template().appearances().size() > 0,
                "Missing authored block entities");
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void farmMembersShareOneCommunityCenter(GameTestHelper helper) {
        UUID[] farm = farmWithMember(helper);
        UUID owner = farm[0], member = farm[1];
        helper.assertTrue(owner.equals(CommunityCenterOwnership.key(member)), "Member does not resolve to the farm key");
        var data = CommunityCenterSavedData.get(helper.getLevel());
        BundleDefinition bundle = StardewCommunityCenterVariantRegistry.area(owner, 1).get(0);
        data.markSlotComplete(member, bundle.bundleId(), 0);
        helper.assertTrue(data.isSlotComplete(owner, bundle.bundleId(), 0), "Owner cannot see the member's donation");
        data.markAreaComplete(member, 3);
        helper.assertTrue(data.isAreaComplete(owner, 3), "Area completion is not shared");
        UUID outsider = UUID.randomUUID();
        helper.assertTrue(!data.isSlotComplete(outsider, bundle.bundleId(), 0), "Progress leaked to a player of another farm");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void legacyPerPlayerProgressMergesIntoFarm(GameTestHelper helper) {
        UUID[] farm = farmWithMember(helper);
        UUID owner = farm[0], member = farm[1];
        List<BundleDefinition> crafts = StardewCommunityCenterVariantRegistry.area(owner, 1);
        BundleDefinition first = crafts.get(0);

        // v2：两人各自捐了同一个包的不同条目，成员那份还留有未领奖励。
        CompoundTag ownerTag = playerTag(owner, List.of(bundle(first.bundleId(), first.totalSlots(), 0, false)));
        CompoundTag memberTag = playerTag(member, List.of(bundle(first.bundleId(), first.totalSlots(), 1, true)));
        CompoundTag root = new CompoundTag();
        root.putInt("Version", 2);
        ListTag players = new ListTag();
        players.add(ownerTag);
        players.add(memberTag);
        root.put("Players", players);

        var data = CommunityCenterSavedData.load(root, helper.getLevel().registryAccess());
        data.mergeFarmMembers(FarmInstanceRegistry.get(helper.getLevel().getServer()));
        helper.assertTrue(data.isSlotComplete(owner, first.bundleId(), 0) && data.isSlotComplete(member, first.bundleId(), 1),
                "Merged farm progress lost a member's donated slot");
        helper.assertTrue(data.isRewardAvailable(owner, first.bundleId()), "Merged farm progress lost an unclaimed reward");
        helper.assertTrue(data.takePendingAreaCompletions(owner).isEmpty(), "Incomplete area was queued for completion");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void jojaRouteSharesFlagsWithoutCompletingCommunityCenter(GameTestHelper helper) {
        UUID[] farm = farmWithMember(helper);
        UUID owner = farm[0], member = farm[1];
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(owner, "CcOwner"));
        try {
            SharedMoneyService.setMoney(player, 115000);
            CCStoryFlags.addFarmFlag(player, CCStoryFlags.JOJA_MEMBER);
            JojaCDService.openMenu(player);
            JojaCDService.handlePurchase(player, 1);
            JojaCDService.handlePurchase(player, 2);
            PlayerStardewData memberData = PlayerDataManager.get().getOrCreateData(member);
            helper.assertTrue(memberData.hasMailFlagForTomorrow(CCStoryFlags.CC_BOILER_ROOM)
                            && memberData.hasMailFlagForTomorrow(CCStoryFlags.JOJA_BOILER_ROOM)
                            && !memberData.hasMailFlagForTomorrow(CCStoryFlags.JOJA_CRAFTS_ROOM),
                    "A form must schedule exactly one project for the whole farm");
            for (UUID farmer : List.of(owner, member)) {
                var d = PlayerDataManager.get().getOrCreateData(farmer);
                helper.assertTrue(!d.hasMailFlag(CCStoryFlags.CC_IS_COMPLETE) && !d.hasMailFlagForTomorrow(CCStoryFlags.CC_IS_COMPLETE),
                        "Joja route queued ccIsComplete");
            }

            // 旧实现写下的 ccIsComplete 在登录迁移时撤销。
            var ownerData = PlayerDataManager.get().getOrCreateData(owner);
            ownerData.addMailFlag(CCStoryFlags.JOJA_MEMBER);
            ownerData.addMailFlag(CCStoryFlags.CC_IS_COMPLETE);
            memberData.addMailFlag(CCStoryFlags.CC_IS_COMPLETE);
            CommunityCenterMigration.onLogin(player);
            helper.assertTrue(!ownerData.hasMailFlag(CCStoryFlags.CC_IS_COMPLETE) && !memberData.hasMailFlag(CCStoryFlags.CC_IS_COMPLETE),
                    "Legacy Joja ccIsComplete was not revoked");
        } finally {
            JojaCDService.handleClose(player, false);
            PlayerDataManager.get().removePlayerData(owner);
            PlayerDataManager.get().removePlayerData(member);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void ownerKeyedCinemaAndRewardsFollowFarmAfterTransfer(GameTestHelper h) {
        var registry = FarmInstanceRegistry.get(h.getLevel().getServer());
        var users = farmWithMember(h);
        UUID founder = users[0], successor = users[1];
        var provider = h.getLevel().registryAccess();
        var def = StardewCommunityCenterVariantRegistry.area(founder, 1).getFirst();
        CompoundTag oldOwner = playerTag(founder, List.of(bundle(def.bundleId(), def.totalSlots(), 0, true)));
        CompoundTag cinema = new CompoundTag();
        cinema.putInt("BuildDay", 108);
        cinema.putUUID("Donor", founder);
        CompoundTag addons = new CompoundTag();
        addons.put(CCStoryFlags.CINEMA_RECORD, cinema);
        oldOwner.put("AddonData", addons);
        ListTag players = new ListTag();
        players.add(oldOwner);
        CompoundTag oldSave = new CompoundTag();
        oldSave.putInt("Version", 3);
        oldSave.put("Players", players);
        ListTag pending = new ListTag();
        pending.add(net.minecraft.nbt.StringTag.valueOf(founder + "/2"));
        oldSave.put("PendingAreaCompletions", pending);

        var data = CommunityCenterSavedData.load(oldSave, provider);
        data.migrateFarmKeys(registry);
        UUID instance = registry.getFarm(founder).getInstanceId();
        h.assertTrue(data.save(new CompoundTag(), provider).getList("Players", 10).getCompound(0).getUUID("UUID").equals(instance),
                "Version 3 owner row was not moved to the stable instance ID");
        h.assertTrue(registry.transferFarm(founder, successor, "Successor"), "Farm transfer failed");
        var restored = CommunityCenterSavedData.load(data.save(new CompoundTag(), provider), provider);
        h.assertTrue(restored.isSlotComplete(successor, def.bundleId(), 0)
                && restored.isRewardAvailable(successor, def.bundleId()), "New owner lost the bundle or reward");
        h.assertTrue(cinema.equals(restored.getAddonData(successor, CCStoryFlags.CINEMA_RECORD))
                && cinema.equals(restored.getAddonData(founder, CCStoryFlags.CINEMA_RECORD)),
                "Transfer changed the cinema date, donor, or the remaining member's access");
        h.assertTrue(restored.takePendingAreaCompletions(successor).equals(List.of(2))
                && restored.takePendingAreaCompletions(founder).isEmpty(), "Pending repair was lost or scheduled twice");
        h.assertTrue(registry.removeMember(successor, founder), "Former owner could not leave");
        registry.createFarm(founder, "Founder", "New farm", FarmType.STANDARD);
        h.assertTrue(restored.getAddonData(founder, CCStoryFlags.CINEMA_RECORD) == null
                && !restored.isRewardAvailable(founder, def.bundleId()), "New farm inherited the transferred farm's cinema");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void cinemaSiteAndMailFollowCurrentFarm(GameTestHelper h) {
        UUID[] users = farmWithMember(h);
        var registry = FarmInstanceRegistry.get(h.getLevel().getServer());
        var member = FakePlayerFactory.get(h.getLevel(), new GameProfile(users[1], "CinemaFarmhand"));
        var data = CommunityCenterSavedData.get(h.getLevel());
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        CCStoryFlags.scheduleMovieTheater(member, true);
        h.assertTrue(FarmCinema.site(data, users[0], today, false) == FarmCinema.Site.NONE
                && FarmCinema.site(data, users[0], today + 1, false) == FarmCinema.Site.FORMER_COMMUNITY_CENTER,
                "Joja order selected the wrong day or site");
        registry.removeMember(users[0], users[1]);
        UUID other = UUID.randomUUID();
        registry.createFarm(other, "Other", "Other farm", FarmType.STANDARD);
        registry.addMember(other, users[1]);
        h.assertTrue(!CCStoryFlags.farmHasOrWillHave(member, CCStoryFlags.CC_MOVIE_THEATER),
                "Old personal notification opened a cinema at the new farm");
        FarmCinema.syncMail(users[1]);
        h.assertTrue(!PlayerDataManager.get().getOrCreateData(users[1]).hasMailFlagForTomorrow(CCStoryFlags.CC_MOVIE_THEATER_JOJA),
                "Cinema mail from the previous farm survived the switch");
        CCStoryFlags.scheduleMovieTheater(member, false);
        CCStoryFlags.scheduleMovieTheater(member, true);
        h.assertTrue(FarmCinema.site(data, other, today + 1, false) == FarmCinema.Site.FORMER_STORE
                && FarmCinema.site(data, users[0], today + 1, false) == FarmCinema.Site.FORMER_COMMUNITY_CENTER,
                "Two farms overwrote one another's order or a repeated order changed sites");
        h.assertTrue(FarmCinema.JUNIMO_NIGHT.equals(FarmCinema.buildScene(data, other, today + 1))
                && FarmCinema.JOJA_NIGHT.equals(FarmCinema.buildScene(data, users[0], today + 1))
                && FarmCinema.JUNIMO_NIGHT.equals(FarmCinema.buildScene(data, users[1], today + 1))
                && FarmCinema.buildScene(data, other, today).isEmpty()
                && FarmCinema.buildScene(data, users[0], today + 2).isEmpty(),
                "Construction must follow the current farm and play only on its opening night");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void legacyCinemaMailImportsTheQueuedDayOnlyOnce(GameTestHelper h) {
        UUID[] users = farmWithMember(h);
        var manager = PlayerDataManager.get();
        var mail = manager.getOrCreateData(users[1]);
        mail.addMailFlagForTomorrow(CCStoryFlags.CC_MOVIE_THEATER, 65);
        mail.addMailFlagForTomorrow(CCStoryFlags.CC_MOVIE_THEATER_JOJA, 65);
        var progress = new CommunityCenterSavedData();
        progress.importCinemaMail();
        h.assertTrue(FarmCinema.site(progress, users[0], 65, false) == FarmCinema.Site.NONE
                && FarmCinema.site(progress, users[0], 66, false) == FarmCinema.Site.FORMER_COMMUNITY_CENTER,
                "Legacy mail changed site or opened the cinema before the scheduled day");
        var provider = h.getLevel().registryAccess();
        var saved = CommunityCenterSavedData.load(progress.save(new CompoundTag(), provider), provider);
        FarmInstanceRegistry.get(h.getLevel().getServer()).removeMember(users[0], users[1]);
        saved.importCinemaMail();
        h.assertTrue(FarmCinema.site(saved, users[1], 100, true) == FarmCinema.Site.NONE
                && FarmCinema.site(saved, users[0], 100, false) == FarmCinema.Site.FORMER_COMMUNITY_CENTER,
                "Reload imported a former member's stale notification a second time");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void oldStoreDoorUsesTheCurrentFarm(GameTestHelper h) {
        var registry = FarmInstanceRegistry.get(h.getLevel().getServer());
        var users = farmWithMember(h);
        var member = FakePlayerFactory.get(h.getLevel(), new GameProfile(users[1], "DoorFarmhand"));
        CCStoryFlags.addFarmFlagForTomorrow(member, CCStoryFlags.ABANDONED_OPEN);
        h.assertTrue(!CCStoryFlags.farmHasFlag(users[0], CCStoryFlags.ABANDONED_OPEN)
                && CCStoryFlags.farmHasOrWillHave(member, CCStoryFlags.ABANDONED_OPEN), "Queued door opened early");
        CCStoryFlags.addFarmFlag(member, CCStoryFlags.ABANDONED_OPEN);
        h.assertTrue(CCStoryFlags.farmHasFlag(users[0], CCStoryFlags.ABANDONED_OPEN), "Owner cannot enter after member opened the door");
        registry.removeMember(users[0], users[1]);
        h.assertTrue(!CCStoryFlags.farmHasFlag(member, CCStoryFlags.ABANDONED_OPEN)
                && CCStoryFlags.farmHasFlag(users[0], CCStoryFlags.ABANDONED_OPEN),
                "A farmhand carried an open town door to a different farm");

        CCStoryFlags.scheduleMovieTheater(member, false);
        var state = CommunityCenterSavedData.get(h.getLevel());
        var record = state.getAddonData(users[1], CCStoryFlags.CINEMA_RECORD);
        record.putInt("BuildDay", com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
        state.putAddonData(users[1], CCStoryFlags.CINEMA_RECORD, record);
        h.assertTrue(CommunityCenterOwnership.hasReopened(member),
                "The ordinary shop re-opened at an operating cinema site without a ceremony witness");
        h.succeed();
    }

    private static CompoundTag bundle(int id, int size, int filledSlot, boolean rewardAvailable) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Id", id);
        byte[] slots = new byte[size];
        slots[filledSlot] = 1;
        tag.putByteArray("Slots", slots);
        tag.putBoolean("RewardAvailable", rewardAvailable);
        return tag;
    }

    private static CompoundTag playerTag(UUID player, List<CompoundTag> bundles) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("UUID", player);
        ListTag list = new ListTag();
        list.addAll(bundles);
        tag.put("Bundles", list);
        return tag;
    }
}
