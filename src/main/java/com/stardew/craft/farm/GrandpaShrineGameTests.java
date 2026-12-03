package com.stardew.craft.farm;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.gametest.PetRefinementGameTests.FarmLevel;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_grandpa_shrine")
@PrefixGameTestTemplate(false)
public final class GrandpaShrineGameTests {
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void personalLetterAtSharedShrine(GameTestHelper helper) throws ReflectiveOperationException {
        try (var valley = new FarmLevel(helper)) {
            exerciseSharedShrine(helper);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void evaluationUsesTheOwnersPermanentProgress(GameTestHelper helper) throws ReflectiveOperationException {
        try (var valley = new FarmLevel(helper)) {
            var level = helper.getLevel();
            var farms = FarmInstanceRegistry.get(level.getServer());
            var clock = com.stardew.craft.time.StardewTimeManager.get();
            int previousYear = clock.getCurrentYear();
            var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DreamOwner"));
            var member = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DreamMember"));
            var farm = farms.createFarm(owner.getUUID(), "Owner", "Dream", FarmType.STANDARD);
            try {
                helper.assertTrue(farms.addMember(owner.getUUID(), member.getUUID()), "Farmhand joined");
                var bed = FarmhouseInterior.position(farm, 7, 1, 6).getCenter();
                owner.setPos(bed);
                member.setPos(bed);
                clock.setCurrentYear(2);
                helper.assertTrue(!GrandpaEvaluation.firstVisitDue(owner), "Too early in year two");
                clock.setCurrentYear(3);
                helper.assertTrue(GrandpaEvaluation.firstVisitDue(owner) && !GrandpaEvaluation.firstVisitDue(member),
                        "Only the host starts the farmhouse broadcast");
                owner.setPos(GrandpaShrine.site(farm).getCenter());
                helper.assertTrue(!GrandpaEvaluation.firstVisitDue(owner), "No farmhouse dream outdoors");
                owner.setPos(bed);
                var data = PlayerDataManager.getPlayerData(owner);
                PlayerDataManager.getPlayerData(member).addMoney(1_000_000);
                data.setMoney(2_000_000);
                data.setTempFarmingLevelBonusDirect(40, Long.MAX_VALUE);
                helper.assertTrue(GrandpaEvaluation.score(owner, farm) == 0, "Cash, teammate income and buffs are excluded");
                int points = 0;
                for (int threshold : new int[]{50000, 100000, 200000, 300000, 500000, 1000000}) {
                    data.addMoney((int)(threshold - 1 - data.getTotalMoneyEarned()));
                    helper.assertTrue(GrandpaEvaluation.score(owner, farm) == points, "Below earnings threshold " + threshold);
                    data.addMoney(1);
                    points += threshold == 1000000 ? 2 : 1;
                    helper.assertTrue(GrandpaEvaluation.score(owner, farm) == points, "At earnings threshold " + threshold);
                }
                for (var room : java.util.List.of("ccBoilerRoom", "ccCraftsRoom", "ccPantry", "ccFishTank", "ccVault", "ccBulletin"))
                    data.addMailFlag(room);
                helper.assertTrue(GrandpaEvaluation.score(owner, farm) == 8, "All rooms completed");
                var seen = com.stardew.craft.cutscene.server.EventSeenData.get(level);
                seen.markSeen(owner.getUUID(), "191393");
                helper.assertTrue(GrandpaEvaluation.score(owner, farm) == 10, "Ceremony adds two more points");
                for (var skill : com.stardew.craft.player.SkillType.values()) data.setSkillExperience(skill, 15000);
                helper.assertTrue(GrandpaEvaluation.score(owner, farm) == 12, "All five permanent skills at level ten");
                var social = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level);
                var villagers = java.util.List.of("sam", "leah", "gus", "lewis", "jas", "vincent", "george", "evelyn", "clint", "alex");
                for (var npc : villagers) social.getOrCreate(owner.getUUID(), npc).addPoints(1974, 2500);
                helper.assertTrue(GrandpaEvaluation.score(owner, farm) == 12, "1974 does not qualify");
                for (int i = 0; i < villagers.size(); i++) {
                    social.get(owner.getUUID(), villagers.get(i)).addPoints(1, 2500);
                    helper.assertTrue(GrandpaEvaluation.score(owner, farm) == 12 + (i + 1) / 5, "1975 points for " + (i+1) + " villagers");
                }
                for (int score = 0; score <= 21; score++)
                    helper.assertTrue(GrandpaEvaluation.candlesForScore(score) == Math.min(4, score / 4 + 1), "Candle tier " + score);
                farm.finishGrandpaEvaluation();
                helper.assertTrue(!GrandpaEvaluation.firstVisitDue(owner) && FarmInstance.load(farm.save()).receivedGrandpaEvaluation(),
                        "The farmhouse remembers its completed evaluation");
            } finally {
                clock.setCurrentYear(previousYear);
                farms.deleteFarm(farm.getOwnerUUID());
                for (var player : java.util.List.of(owner, member))
                    PlayerDataManager.get().removePlayerData(player.getUUID());
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void diamondQueuesOneSharedMorning(GameTestHelper helper) throws ReflectiveOperationException {
        try (var valley = new FarmLevel(helper)) {
            var level = helper.getLevel();
            var farms = FarmInstanceRegistry.get(level.getServer());
            var clock = com.stardew.craft.time.StardewTimeManager.get();
            int year = clock.getCurrentYear(), minute = clock.getCurrentTime();
            var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CandleOwner"));
            var member = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CandleMember"));
            var farm = farms.createFarm(owner.getUUID(), "Owner", "Candles", FarmType.STANDARD);
            try {
                helper.assertTrue(farms.addMember(owner.getUUID(), member.getUUID()), "Farmhand joined");
                var site = GrandpaShrine.site(farm);
                farm.finishGrandpaEvaluation();
                clock.setCurrentYear(3);
                clock.setCurrentTime(600);
                helper.assertTrue(GrandpaEvaluation.candlesDue(owner) && !GrandpaEvaluation.candlesDue(member),
                        "Only the host starts the family candle scene");
                level.getChunkAt(site);
                level.setBlock(site, com.stardew.craft.block.ModBlocks.SHRINE.get().defaultBlockState(), 3);
                farm.lightGrandpaCandles(3);
                GrandpaShrine.syncCandles(level, farm, true);
                helper.assertTrue(level.getBlockState(site).getLightEmission(level, site) == 9,
                        "Three candles provide native block light");
                helper.assertTrue(FarmInstance.load(farm.save()).grandpaCandles() == 3, "Three candles survive reload");
                var diamond = com.stardew.craft.item.ModItems.DIAMOND.get();
                member.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(diamond, 2));
                helper.assertTrue(GrandpaShrine.interact(member, site) && farm.grandpaCandles() == 3
                        && member.getMainHandItem().getCount() == 2, "First visit still reads the note");
                helper.assertTrue(GrandpaShrine.interact(member, site) && member.getMainHandItem().getCount() == 1
                        && farm.grandpaCandles() == 0 && farm.grandpaReevaluation(), "One diamond extinguishes the farm's candles");
                helper.assertTrue(FarmInstance.load(farm.save()).grandpaReevaluation(), "Pending reevaluation survives reload");
                helper.assertTrue(level.getBlockState(site).getLightEmission(level, site) == 0, "Offering extinguishes the block light");
                var reader = PlayerDataManager.getPlayerData(owner);
                reader.addMailFlag(GrandpaShrine.NOTE_READ);
                owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, diamond.getDefaultInstance());
                helper.assertTrue(!GrandpaShrine.interact(owner, site) && !owner.getMainHandItem().isEmpty(),
                        "A second farmer cannot spend another diamond on the same request");
                owner.setPos(FarmhouseInterior.position(farm, 7, 1, 6).getCenter());
                for (int time : new int[]{359,360,370,380,381}) {
                    clock.setCurrentTime(time);
                    helper.assertTrue(GrandpaEvaluation.reevaluationDue(owner) == (time >= 360 && time <= 380)
                            && !GrandpaEvaluation.candlesDue(owner), "Morning window and extinguished shrine at minute " + time);
                }
                farm.finishGrandpaReevaluation();
                helper.assertTrue(GrandpaEvaluation.candlesDue(owner), "Reevaluation allows the next outdoor lighting");
            } finally {
                com.stardew.craft.cutscene.server.ServerCutsceneTracker.clear(member);
                clock.setCurrentYear(year);
                clock.setCurrentTime(minute);
                farms.deleteFarm(farm.getOwnerUUID());
                for (var player : java.util.List.of(owner, member))
                    PlayerDataManager.get().removePlayerData(player.getUUID());
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void statueCustodyAndReplacement(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "StatueOwner"));
        var member = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "StatueHand"));
        var farm = farms.createFarm(owner.getUUID(), "Owner", "Four candles", FarmType.STANDARD);
        var site = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        var statue = com.stardew.craft.block.ModBlocks.STATUE_OF_PERFECTION.get();
        // Fake players have working mod connections but are not normally listed as online.
        var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var online = (java.util.List<net.minecraft.server.level.ServerPlayer>) field.get(level.getServer().getPlayerList());
        try {
            helper.assertTrue(farms.addMember(owner.getUUID(), member.getUUID()), "Farmhand joined");
            online.add(owner);
            WorldRewardSearch.awardIfAbsent(owner, farm);
            WorldRewardSearch.awardIfAbsent(member, farm);
            helper.assertTrue(member.getInventory().countItem(statue.asItem()) == 0,
                    "Two farmers claiming in the same tick receive one statue");
            online.remove(owner);
            var reward = owner.getInventory().removeItemNoUpdate(0);
            helper.assertTrue(reward.is(statue.asItem()) && PlayerDataManager.getPlayerData(owner).hasMailFlag("grandpaPerfect"),
                    "The first actual receipt belongs to the farmer who took it");
            var box = net.minecraft.world.item.Items.SHULKER_BOX.getDefaultInstance();
            PortItemData.set(box, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CONTAINER,
                    com.stardew.craft.port.net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(reward)));
            owner.getEnderChestInventory().setItem(0, box);
            WorldRewardSearch.logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(owner));
            WorldRewardSearch.awardIfAbsent(member, farm);
            helper.assertTrue(member.getInventory().countItem(statue.asItem()) == 0,
                    "Nested statue in an offline teammate's ender chest blocks a second award");
            owner.getEnderChestInventory().clearContent();
            WorldRewardSearch.logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(owner));
            level.setBlockAndUpdate(site, statue.defaultBlockState());
            var placed = level.getBlockEntity(site);
            ((com.stardew.craft.blockentity.DailyStatueBlockEntity)placed).setRewardOrigin(reward);
            helper.assertTrue(WorldRewardSearch.exists(member, farm), "Placed statue also counts");
            var mined = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(site), level, site, placed);
            helper.assertTrue(mined.size() == 1 && net.minecraft.world.item.ItemStack.isSameItemSameTags(com.stardew.craft.port.PortJava.getFirst(mined), reward),
                    "Mining restores the statue with its issuing farm");
            level.removeBlock(site, false);
            var drop = new net.minecraft.world.entity.item.ItemEntity(level, site.getX(), site.getY(), site.getZ(), com.stardew.craft.port.PortJava.getFirst(mined));
            level.addFreshEntity(drop);
            helper.assertTrue(WorldRewardSearch.exists(member, farm), "Loose statue counts");
            drop.discard();
            WorldRewardSearch.awardIfAbsent(member, farm);
            WorldRewardSearch.awardIfAbsent(member, farm);
            helper.assertTrue(member.getInventory().countItem(statue.asItem()) == 1, "Actual loss permits exactly one replacement");
        } finally {
            online.remove(owner);
            level.removeBlock(site, false);
            farms.deleteFarm(owner.getUUID());
            for (var player : java.util.List.of(owner, member)) PlayerDataManager.get().removePlayerData(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void coldStorageRecognizesActualStatues(GameTestHelper helper) throws java.io.IOException {
        var level = helper.getLevel();
        var target = helper.absolutePos(new net.minecraft.core.BlockPos(1, 3, 1));
        var pos = new net.minecraft.world.level.ChunkPos(target);
        var origin = UUID.randomUUID();
        var outsider = UUID.randomUUID();
        var directory = java.nio.file.Files.createTempDirectory("grandpa-shrine-test-");
        var region = java.nio.file.Files.createDirectory(directory.resolve("region"));
        var file = region.resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
        var playerDir = java.nio.file.Files.createDirectory(directory.resolve("playerdata"));
        var playerFile = playerDir.resolve(outsider + ".dat");
        try {
            var item = StoredWorldRewards.reward(origin);
            var placed = com.stardew.craft.block.ModBlocks.STATUE_OF_PERFECTION.get().defaultBlockState();
            level.setBlockAndUpdate(target, placed);
            ((com.stardew.craft.blockentity.DailyStatueBlockEntity)level.getBlockEntity(target)).setRewardOrigin(item);
            level.setBlockAndUpdate(target.east(), com.stardew.craft.block.ModBlocks.STATUE_OF_ENDLESS_FORTUNE.get().defaultBlockState());
            var chunk = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(target));
            try (var writer = new net.minecraft.world.level.chunk.storage.RegionFile(file, region, false);
                 var output = writer.getChunkDataOutputStream(pos)) {
                net.minecraft.nbt.NbtIo.write(chunk, output);
            }
            var container = new net.minecraft.nbt.ListTag();
            container.add(com.stardew.craft.port.PortItemStacks.save(item, level.registryAccess()));
            var offline = new net.minecraft.nbt.CompoundTag();
            offline.put("EnderItems", container);
            com.stardew.craft.port.PortNbtIo.writeCompressed(offline, playerFile);
            var disk = WorldRewardStorage.read(java.util.Map.of(level.dimension(), directory), playerDir);
            var found = disk.chunks.get(new WorldRewardStorage.Place(level.dimension(), pos));
            helper.assertTrue(found != null && found.matches(origin, outsider) && !found.matches(outsider, outsider),
                    "Read unloaded placed statue, discriminate endless fortune and retain farm after transfer");
            helper.assertTrue(disk.players.get(outsider).matches(origin, outsider), "Read transferred statue from offline data");
            level.setBlockAndUpdate(target, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            var cleared = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(target));
            helper.assertTrue(!StoredWorldRewards.chunk(cleared).any(), "Endless fortune alone does not block perfection");
            level.setBlockAndUpdate(target, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(target);
            chest.setItem(0, com.stardew.craft.item.ModItems.MERMAIDS_PENDANT.toStack());
            var withPendant = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(target));
            try (var writer = new net.minecraft.world.level.chunk.storage.RegionFile(file, region, false);
                 var output = writer.getChunkDataOutputStream(pos)) {
                net.minecraft.nbt.NbtIo.write(withPendant, output);
            }
            var reloaded = WorldRewardStorage.read(java.util.Map.of(level.dimension(), directory), playerDir);
            var contents = reloaded.chunks.get(new WorldRewardStorage.Place(level.dimension(), pos));
            helper.assertTrue(contents != null && contents.hasPendant() && !contents.matches(origin, origin),
                    "A cold chest containing only a pendant is indexed independently of a statue");
            chest.clearContent();
            com.stardew.craft.StardewCraft.LOGGER.info("[MARINER-STORAGE] Cold region file with only a pendant detected; placed and offline statues remained farm-specific.");
        } finally {
            level.removeBlock(target, false);
            level.removeBlock(target.east(), false);
            for (var path : java.util.List.of(file, region, playerFile, playerDir, directory))
                java.nio.file.Files.deleteIfExists(path);
        }
        helper.succeed();
    }

    private static void exerciseSharedShrine(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var level = helper.getLevel();
        var farms = FarmInstanceRegistry.get(server);
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ShrineOwner"));
        var member = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ShrineMember"));
        var visitor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ShrineVisitor"));
        var farm = farms.createFarm(owner.getUUID(), "Owner", "Shared", FarmType.STANDARD);
        var other = farms.createFarm(visitor.getUUID(), "Visitor", "Other", FarmType.FOREST);
        try {
            helper.assertTrue(farms.addMember(owner.getUUID(), member.getUUID()), "Join the shared farm");
            var shrine = GrandpaShrine.site(farm);
            helper.assertTrue(!GrandpaShrine.readNote(owner, shrine.east(4)), "Decorative copies have no letter");
            helper.assertTrue(!GrandpaShrine.readNote(visitor, shrine), "Visits preserve the visitor's unread letter");
            helper.assertTrue(GrandpaShrine.readNote(owner, shrine), "Owner can read the letter");
            var receipt = PlayerDataManager.getPlayerData(owner).toNBT(level.registryAccess());
            helper.assertTrue(PlayerStardewData.fromNBT(receipt, owner.getUUID(), level.registryAccess())
                    .hasMailFlag(GrandpaShrine.NOTE_READ), "Read receipt survives serialization");
            helper.assertTrue(!GrandpaShrine.readNote(owner, shrine), "The owner reads the note once");
            helper.assertTrue(GrandpaShrine.readNote(member, shrine), "The member still has a personal letter");
            helper.assertTrue(GrandpaShrine.readNote(visitor, GrandpaShrine.site(other)), "Other farm has its own letter");
        } finally {
            farms.deleteFarm(other.getOwnerUUID());
            farms.deleteFarm(farm.getOwnerUUID());
            for (var player : java.util.List.of(owner, member, visitor))
                PlayerDataManager.get().removePlayerData(player.getUUID());
        }
    }
}
