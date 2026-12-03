package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import com.stardew.craft.communitycenter.data.BundleDefinition;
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
import com.stardew.craft.money.SharedMoneyService;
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
            CCStoryFlags.addFarmFlagForTomorrow(player, CCStoryFlags.JOJA_FISH_TANK);
            CCStoryFlags.addFarmFlagForTomorrow(player, CCStoryFlags.CC_FISH_TANK);
            for (int button = 0; button < 4; button++) JojaCDService.handlePurchase(player, button);
            PlayerStardewData memberData = PlayerDataManager.get().getOrCreateData(member);
            for (int button = 0; button < 5; button++) {
                helper.assertTrue(memberData.hasMailFlagForTomorrow(CCStoryFlags.jojaButtonToCcFlag(button))
                                && memberData.hasMailFlagForTomorrow(CCStoryFlags.jojaAreaFlag(button)),
                        "Farm-mate did not receive Joja project " + button);
            }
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
