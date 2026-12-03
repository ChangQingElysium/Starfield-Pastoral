package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModGameRules;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_guild_regressions")
@PrefixGameTestTemplate(false)
public final class GuildRegressionGameTests {
    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty")
    public static void bedsideBookIsPersonalAndSurvivesAFullBackpack(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var dimension = net.minecraft.world.level.Level.class.getDeclaredField("dimension");
        dimension.setAccessible(true);
        var old = dimension.get(level);
        var site = GuildBackRoom.BOOK_SITE;
        var previous = level.getBlockState(site);
        var floor = level.getBlockState(site.below());
        var first = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Reader"));
        var second = new net.minecraftforge.common.util.FakePlayer(level, new GameProfile(UUID.randomUUID(), "FullPack")) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(2, getInventory(), this);
                return java.util.OptionalInt.of(2);
            }
        };
        var book = com.stardew.craft.item.ModItems.BOOK_MARLON.get();
        var parcel = com.stardew.craft.block.ModBlocks.GUILD_BOOK_PARCEL.get();
        var flag = com.stardew.craft.gingerisland.EastTentParcel.BOOK_RECEIPT;
        var hit = new net.minecraft.world.phys.BlockHitResult(site.getCenter(), net.minecraft.core.Direction.UP, site, false);
        try {
            dimension.set(level, ModDimensions.STARDEW_VALLEY);
            level.setBlock(site.below(), com.stardew.craft.block.ModBlocks.FLOORING_BLOCK.get().defaultBlockState(), 2);
            level.setBlock(site, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState(), 2);
            GuildBackRoom.placeBook(level);
            h.assertTrue(level.getBlockState(site).is(net.minecraft.world.level.block.Blocks.BARREL), "Replaced existing furniture");
            level.removeBlock(site, false);
            GuildBackRoom.placeBook(level);
            var state = level.getBlockState(site);
            h.assertTrue(state.is(parcel) && level.getBlockEntity(site) != null, "Missing parcel at bedside");
            var data = PlayerDataManager.getPlayerData(first);
            data.setStat("MonstersKilled", 999);
            PortBlockInteraction.stateUseWithoutItem(state, level, first, hit);
            h.assertTrue(!data.hasMailFlag(flag) && first.getInventory().countItem(book) == 0, "Claim below threshold");
            data.setStat("MonstersKilled", 1000);
            PortBlockInteraction.stateUseWithoutItem(state, level, first, hit);
            PortBlockInteraction.stateUseWithoutItem(state, level, first, hit);
            h.assertTrue(data.hasMailFlag(flag) && first.getInventory().countItem(book) == 1 && data.getStat("Book_Marlon") == 0,
                    "Claim granted twice or counted as reading");
            var reloaded = com.stardew.craft.player.PlayerStardewData.fromNBT(data.toNBT(level.registryAccess()), first.getUUID(), level.registryAccess());
            h.assertTrue(reloaded.hasMailFlag(flag), "Rejoining lost the receipt");
            var secondData = PlayerDataManager.getPlayerData(second);
            secondData.setStat("MonstersKilled", 1000);
            for (int i = 0; i < 36; i++) second.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            PortBlockInteraction.stateUseWithoutItem(state, level, second, hit);
            h.assertTrue(secondData.hasMailFlag(flag) && second.containerMenu instanceof com.stardew.craft.gingerisland.ParcelOverflowMenu,
                    "Second farmer cannot claim with full pack");
            var overflow = (com.stardew.craft.gingerisland.ParcelOverflowMenu) second.containerMenu;
            h.assertTrue(overflow.getSlot(0).getItem().is(book) && overflow.getSlot(0).getItem().getCount() == 1, "Wrong overflow item");
            second.getInventory().setItem(0, ItemStack.EMPTY);
            overflow.quickMoveStack(second, 0);
            second.closeContainer();
            PortBlockInteraction.stateUseWithoutItem(state, level, second, hit);
            h.assertTrue(second.getInventory().countItem(book) == 1 && second.containerMenu == second.inventoryMenu, "Overflow book duplicated");
        } finally {
            level.setBlock(site, previous, 2);
            level.setBlock(site.below(), floor, 2);
            for (var player : java.util.List.of(first, second)) {
                player.closeContainer();
                player.getInventory().clearContent();
                PlayerDataManager.get().removePlayerData(player.getUUID());
            }
            dimension.set(level, old);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty")
    public static void sharedOpenDoorStillChecksEachFarmersTotal(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var dimension = net.minecraft.world.level.Level.class.getDeclaredField("dimension");
        dimension.setAccessible(true);
        var oldDimension = dimension.get(level);
        var gate = GuildBackRoom.DOOR;
        var previous = level.getBlockState(gate);
        var first = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Guild999"));
        var second = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Guild1000"));
        try {
            dimension.set(level, ModDimensions.STARDEW_VALLEY);
            var open = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
            level.setBlock(gate, open, 2);
            PlayerDataManager.getPlayerData(first).setStat("MonstersKilled", 999);
            PlayerDataManager.getPlayerData(second).setStat("MonstersKilled", 1000);
            var threshold = open.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, false)
                    .getShape(level, gate).bounds().move(gate).deflate(.02);
            var probe = new net.minecraft.world.phys.AABB(gate.getX()+.45, threshold.minY+.1, threshold.minZ,
                    gate.getX()+.55, threshold.maxY-.1, threshold.maxZ);
            h.assertTrue(level.getBlockCollisions(first, probe).iterator().hasNext(), "999-kill farmer followed the other player through");
            h.assertTrue(!level.getBlockCollisions(second, probe).iterator().hasNext(), "1000-kill farmer was blocked");
            PlayerDataManager.getPlayerData(first).incrementStat("MonstersKilled", 1);
            h.assertTrue(!level.getBlockCollisions(first, probe).iterator().hasNext(), "Newly qualified farmer still blocked");
            h.assertTrue(level.getBlockState(gate).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "Personal gate closed the shared door");
        } finally {
            level.setBlock(gate, previous, 2);
            PlayerDataManager.get().removePlayerData(first.getUUID());
            PlayerDataManager.get().removePlayerData(second.getUUID());
            dimension.set(level, oldDimension);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty", timeoutTicks = 100)
    public static void slimeTrialGrantsGuildEntryQuest(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "GuildTrial"));
        try {
            var quests = com.stardew.craft.quest.QuestManager.of(player);
            quests.acceptQuest("15", player);
            for (int i = 0; i < 9; i++) quests.onMonsterSlain(player, "sd_mob_slime");
            h.assertTrue(quests.hasQuest("15") && !quests.hasQuest("16"), "Entry offered before the tenth slime");
            quests.onMonsterSlain(player, "sd_mob_slime");
            h.assertTrue(quests.isQuestCompleted("15") && quests.hasQuest("16"), "Rewardless trial lost its follow-up");
            quests.onWarped(player, "AdventureGuild");
            quests.cleanupDestroyed(player);
            h.assertTrue(quests.isQuestCompleted("16") && !quests.hasQuest("16"), "Entering the guild did not finish initiation");
        } finally {
            PlayerDataManager.get().removePlayerData(player.getUUID());
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty", timeoutTicks = 100)
    public static void guildBoardReplacesOnlyLegacyNoticesAndReadsBothHalves(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var dimension = net.minecraft.world.level.Level.class.getDeclaredField("dimension");
        dimension.setAccessible(true); var oldDimension = dimension.get(level);
        var base = GuildBoardPlacement.BOARD;
        var paper = com.stardew.craft.block.ModBlocks.PAPER_CHECKLIST.get().defaultBlockState()
                .setValue(com.stardew.craft.block.decor.MapDecorWallThinBlock.FACING, net.minecraft.core.Direction.SOUTH);
        var positions = java.util.List.of(base, base.above(), base.west(), base.north(), base.above().north());
        var original = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var pos : positions) original.put(pos, level.getBlockState(pos));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "GuildBoard"));
        try {
            dimension.set(level, ModDimensions.STARDEW_VALLEY);
            var wall = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("stardewcraft:wallpaper_87")).defaultBlockState();
            level.setBlock(base.north(), wall, 2); level.setBlock(base.above().north(), wall, 2);
            level.setBlock(base, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 2);
            level.setBlock(base.above(), paper, 2); level.setBlock(base.west(), paper, 2);
            h.assertTrue(!GuildBoardPlacement.replaceLegacyNotices(level) && level.getBlockState(base).is(net.minecraft.world.level.block.Blocks.CHEST), "Board overwrote player furniture");
            level.setBlock(base, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(GuildBoardPlacement.replaceLegacyNotices(level), "Shipped guild notices were not replaced");
            h.assertTrue(level.getBlockState(base.west()).isAir() && !GuildBoardPlacement.replaceLegacyNotices(level), "Legacy notice cleanup is not idempotent");
            player.setPos(109.5, 60, -148.5);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            for (var pos : java.util.List.of(base, base.above())) {
                var state = level.getBlockState(pos);
                h.assertTrue(state.is(com.stardew.craft.block.ModBlocks.GUILD_MONSTER_BOARD.get()) && !state.getShape(level, pos).isEmpty() && state.canSurvive(level, pos), "Board half is missing or untargetable");
                var data = PlayerDataManager.getPlayerData(player); data.removeMailFlag("checkedMonsterBoard");
                h.assertTrue(com.stardew.craft.world.interaction.MapInteractionService.acceptsHeldItems(player, pos), "Armed player cannot read board");
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.SOUTH, pos, false);
                com.stardew.craft.world.interaction.MapInteractionService.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                h.assertTrue(data.hasMailFlag("checkedMonsterBoard"), "Board half does not open progress");
            }
        } finally {
            com.stardew.craft.block.decor.MapDecorStaticBlock.runWithDropsSuppressed(() -> original.forEach((pos, state) -> level.setBlock(pos, state, 2)));
            player.getInventory().clearContent(); PlayerDataManager.get().removePlayerData(player.getUUID()); dimension.set(level, oldDimension);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty", timeoutTicks = 100)
    public static void rewardsOnlyClaimWhenTakenAndPublicRuleControlsInteraction(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var dimension = net.minecraft.world.level.Level.class.getDeclaredField("dimension");
        dimension.setAccessible(true);
        var old = dimension.get(level);
        var rule = level.getGameRules().getRule(ModGameRules.RULE_STARDEW_ALLOW_PUBLIC_BUILDING);
        boolean was = rule.get();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "GuildRewards"));
        dimension.set(level, ModDimensions.STARDEW_VALLEY);
        try {
            player.setPos(110, 60, -146);
            var publicPos = new BlockPos(85, 60, -140);
            rule.set(false, level.getServer());
            h.assertTrue(!FarmAreaProtectionEvents.canModifyAt(player, publicPos), "Rule off still grants interaction");
            rule.set(true, level.getServer());
            h.assertTrue(FarmAreaProtectionEvents.canBuildAt(player, publicPos) && FarmAreaProtectionEvents.canModifyAt(player, publicPos), "Rule allows placement but blocks interaction");
            h.assertTrue(!FarmAreaProtectionEvents.isOnProtectedFarm(player, publicPos), "Public rule turns town into another player's farm");
            h.assertTrue(com.stardew.craft.npc.data.NpcDataRegistry.capabilities().containsKey("gil"), "Gil actor definition rejected");
            var data = PlayerDataManager.getPlayerData(player);
            h.assertTrue(MonsterSlayerGoalRegistry.getAllGoals().size() == 12, "Original guild goal missing");
            for (var goal : MonsterSlayerGoalRegistry.getAllGoals()) if (!goal.rewards().isEmpty()) {
                h.assertTrue(!GilService.rewardItem(goal).isEmpty(), "Unresolvable reward " + goal.goalKey());
                data.addMonsterKills(goal.goalKey(), goal.requiredKills());
            }
            var menu = new GilRewardMenu(1, player.getInventory());
            long rewards = menu.slots.subList(0, GilRewardMenu.REWARD_SLOTS).stream().filter(s -> s.hasItem()).count();
            h.assertTrue(rewards == 11, "Reward tray missing items");
            menu.removed(player);
            h.assertTrue(data.getClaimedSlayerRewards().isEmpty(), "Closing menu claimed an untaken reward");
            menu = new GilRewardMenu(2, player.getInventory());
            for (int i = 0; i < player.getInventory().items.size(); i++) player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            h.assertTrue(menu.quickMoveStack(player, 0).isEmpty() && !data.hasClaimedSlayerReward("Slimes"), "Full inventory consumes reward");
            player.getInventory().clearContent();
            h.assertTrue(!menu.quickMoveStack(player, 0).isEmpty() && data.hasClaimedSlayerReward("Slimes") && data.hasMailFlag("Gil_Slimes"), "Taking reward did not persist claim/shop unlock");
            h.assertTrue(menu.quickMoveStack(player, 0).isEmpty(), "Repeated click duplicates reward");
            var reopened = new GilRewardMenu(3, player.getInventory());
            h.assertTrue(reopened.slots.subList(0, GilRewardMenu.REWARD_SLOTS).stream().filter(s -> s.hasItem()).count() == 10, "Claimed reward returns on reopening");
            player.setPos(0, 60, 0);
            h.assertTrue(!reopened.stillValid(player) && reopened.quickMoveStack(player, 0).isEmpty(), "Remote reward claim accepted");
        } finally {
            player.getInventory().clearContent();
            PlayerDataManager.get().removePlayerData(player.getUUID());
            rule.set(was, level.getServer());
            dimension.set(level, old);
        }
        h.succeed();
    }
    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty", timeoutTicks = 100)
    public static void recoveryWaitsForMailAndPreservesFullStack(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var dimension = net.minecraft.world.level.Level.class.getDeclaredField("dimension");
        dimension.setAccessible(true); var old = dimension.get(level);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "GuildRecovery"));
        int originalMoney = com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player);
        dimension.set(level, ModDimensions.STARDEW_VALLEY);
        try {
            player.setPos(105, 60, -146);
            var data = PlayerDataManager.getPlayerData(player);
            var lost = new ItemStack(com.stardew.craft.item.ModItems.PARSNIP.get(), 7);
            com.stardew.craft.item.quality.QualityHelper.setQuality(lost, 4);
            PortItemData.set(lost, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Recovery components"));
            data.setItemsLostLastDeath(java.util.List.of(lost)); com.stardew.craft.player.PlayerStardewDataAPI.setMoney(player, 10000);
            int expectedPrice = com.stardew.craft.api.v1.item.StardewItemDataApi.getSellPrice(lost) * lost.getCount();
            var phoneSite = h.absolutePos(new BlockPos(1, 1, 1));
            level.setBlockAndUpdate(phoneSite, com.stardew.craft.block.ModBlocks.TELEPHONE.get().defaultBlockState());
            player.setPos(phoneSite.getX() + .5, phoneSite.getY(), phoneSite.getZ() + 1.5);
            data.addMailFlag("Gil_Telephone");
            MarlonService.handleRecoveryPurchaseFromShop(player, 0);
            h.assertTrue(data.getItemsLostLastDeath().size() == 1 && data.getMarlonRecoveredItem().isEmpty()
                    && com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player) == 10000,
                    "Standing near a phone with the number allowed a purchase before speaking to Marlon");
            player.setPos(105, 60, -146);
            MarlonService.handleRecoveryPurchaseFromShop(player, 0);
            h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player) == 10000 - expectedPrice, "Recovery price is not full stack sale value");
            h.assertTrue(data.getItemsLostLastDeath().isEmpty() && data.getMailForTomorrow().contains("MarlonRecovery"), "Recovery not queued for tomorrow");
            h.assertTrue(player.getInventory().isEmpty(), "Recovery delivered immediately");
            var loaded = com.stardew.craft.player.PlayerStardewData.fromNBT(data.toNBT(level.registryAccess()), player.getUUID(), level.registryAccess());
            h.assertTrue(ItemStack.matches(lost, loaded.getMarlonRecoveredItem()), "Recovery components/count lost on save/load");
            MarlonService.handleRecoveryPurchaseFromShop(player, 0);
            h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player) == 10000 - expectedPrice, "Repeated purchase charged again");
            int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
            data.deliverTomorrowMail(today);
            h.assertTrue(!data.getMailbox().contains("MarlonRecovery"), "Same-day reconnect delivered recovery early");
            data.deliverTomorrowMail(today + 1);
            com.stardew.craft.mail.MailService.openNextMail(player);
            h.assertTrue(data.getMarlonRecoveredItem().isEmpty(), "Pending recovered item not consumed by mail");
            h.assertTrue(player.getInventory().items.stream().anyMatch(stack -> ItemStack.matches(stack, lost)), "Mail did not return original component-bearing stack");
        } finally {
            com.stardew.craft.player.PlayerStardewDataAPI.setMoney(player, originalMoney);
            player.getInventory().clearContent(); PlayerDataManager.get().removePlayerData(player.getUUID()); dimension.set(level, old);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty", timeoutTicks = 100)
    public static void crystalariumFrontFacesPlacingPlayer(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "CrystalFacing"));
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var block = com.stardew.craft.block.ModBlocks.CRYSTALARIUM.get();
        for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            player.setYRot(facing.toYRot());
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(block), hit);
            var state = block.getStateForPlacement(context);
            h.assertTrue(state != null && state.getValue(com.stardew.craft.block.utility.CrystalariumBlock.FACING) == facing.getOpposite(), "Crystalarium front reversed for " + facing);
        }
        h.succeed();
    }
}
