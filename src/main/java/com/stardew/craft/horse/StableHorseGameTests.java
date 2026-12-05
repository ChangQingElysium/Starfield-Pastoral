package com.stardew.craft.horse;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_livestock")
@PrefixGameTestTemplate(false)
public final class StableHorseGameTests {
    @GameTest(template = "empty", batch = "stable_move", timeoutTicks = 300)
    public static void parkedHorseMovesButAnOutingContinues(GameTestHelper h) {
        var f = new Fixture(h);
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var horse = f.horse();
                h.assertTrue(!horse.isNoAi() && horse.goalSelector.getAvailableGoals().stream().noneMatch(g ->
                        g.getGoal() instanceof net.minecraft.world.entity.ai.goal.RandomStrollGoal
                        || g.getGoal() instanceof net.minecraft.world.entity.ai.goal.TemptGoal), "Parked mount can wander away");
                var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "StableOwner"));
                owner.moveTo(horse.position().add(0, 0, 2));
                StableHorses.name(owner, horse.getId(), "Maple");
                h.assertTrue(f.home.id().equals(f.horses.ownedBy(f.owner)), "Naming lost ownership");
                var original = f.home.anchor();
                f.move(h, original.east(12), Direction.WEST);
                h.assertTrue(f.horse() == horse && horse.position().equals(StableHorses.home(f.home))
                        && horse.getName().getString().equals("Maple") && horse.isSaddled(), "Parked horse lost on rotated replay");
                var away = Vec3.atBottomCenterOf(original.north(5).above());
                StableHorses.warp(horse, f.level, away);
                f.move(h, original, Direction.SOUTH);
                h.assertTrue(horse.position().equals(away), "Moving the stable recalled an outing");
                var rider = EntityType.PIG.create(f.level);
                h.assertTrue(rider != null && rider.startRiding(horse, true), "Could not mount");
                f.clock.setCurrentDay(f.day + 1);
                StableHorses.ensurePresent(f.level, f.home);
                h.assertTrue(horse.position().equals(away) && horse.isVehicle(), "Morning moved a rider");
                rider.stopRiding();
                var stall = BlockPos.containing(StableHorses.home(f.home));
                f.level.setBlock(stall, Blocks.STONE.defaultBlockState(), 3);
                StableHorses.ensurePresent(f.level, f.home);
                h.assertTrue(horse.position().equals(away), "Returned inside an obstruction");
                f.level.removeBlock(stall, false);
                StableHorses.ensurePresent(f.level, f.home);
                h.assertTrue(f.horse() == horse && horse.position().equals(StableHorses.home(f.home)), "No retry after stall cleared");
                StableHorses.warp(horse, f.level, away);
                StableHorses.ensurePresent(f.level, f.home);
                h.assertTrue(horse.position().equals(away), "Repeated morning check undid a summon");
            }
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "stable_flute", timeoutTicks = 300)
    public static void fluteRechecksTheLandingAfterPlaying(GameTestHelper h) {
        var f = new Fixture(h);
        var owner = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "FluteOwner"));
        var visitor = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "FluteVisitor"));
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var flute = com.stardew.craft.item.ModItems.HORSE_FLUTE.get();
        var caller = f.home.anchor().north(4).above();
        var tick = new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(owner);
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            var horse = f.horse();
            owner.moveTo(horse.position().add(0, 0, 2));
            visitor.moveTo(owner.position());
            StableHorses.name(visitor, horse.getId(), "Taken");
            h.assertTrue(!horse.hasCustomName(), "Visitor claimed the farm horse");
            StableHorses.name(owner, horse.getId(), "Fern");
            owner.moveTo(Vec3.atBottomCenterOf(caller));
            owner.setItemInHand(hand, flute.getDefaultInstance());
            h.assertTrue(flute.use(f.level, owner, hand).getResult().consumesAction(), "Clear flute call refused");
            f.level.setBlock(caller.east(), Blocks.STONE.defaultBlockState(), 3);
        }).thenIdle(32).thenExecute(() -> {
            HorseFluteItem.tick(tick);
            h.assertTrue(f.horse().position().distanceToSqr(StableHorses.home(f.home)) < 1, "Summoned into a newly blocked cell");
            f.level.removeBlock(caller.east(), false);
            owner.stopUsingItem();
            h.assertTrue(flute.use(f.level, owner, hand).getResult().consumesAction(), "Could not retry the call");
        }).thenIdle(32).thenExecute(() -> {
            try (f) {
                HorseFluteItem.tick(tick);
                h.assertTrue(f.horse().position().distanceToSqr(owner.position()) < 2
                        && f.horse().getUUID().equals(f.home.id()), "Flute did not summon the original horse");
            }
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "stable_remote", timeoutTicks = 900)
    public static void morningRetrievesTheActualUnloadedHorse(GameTestHelper h) {
        var f = new Fixture(h);
        var remote = f.home.anchor().east(256).above();
        var chunk = new ChunkPos(remote);
        f.level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> {
            f.ready(h);
            h.assertTrue(f.level.areEntitiesLoaded(chunk.toLong()), "Waiting for remote pasture");
        }).thenExecute(() -> {
            f.level.setBlock(remote.below(), Blocks.STONE.defaultBlockState(), 3);
            var horse = f.horse();
            horse.setCustomName(net.minecraft.network.chat.Component.literal("Fern"));
            horse.setNoAi(true);
            StableHorses.warp(horse, f.level, Vec3.atBottomCenterOf(remote));
            f.level.setChunkForced(chunk.x, chunk.z, false);
        }).thenWaitUntil(() -> h.assertTrue(!f.level.areEntitiesLoaded(chunk.toLong())
                && f.horse() == null, "Waiting for real entity unload"))
          .thenExecute(() -> {
              f.clock.setCurrentDay(f.day + 1);
              StableHorses.ensurePresent(f.level, f.home);
          })
          .thenWaitUntil(() -> {
              var horse = f.horse();
              h.assertTrue(horse != null && horse.position().distanceToSqr(StableHorses.home(f.home)) < 1
                      && horse.getName().getString().equals("Fern") && horse.isNoAi(), "Saved horse did not return: " + f.state(chunk));
          }).thenExecute(f::close).thenSucceed();
    }

    @GameTest(template = "empty", batch = "stable_members", timeoutTicks = 500)
    public static void departingFarmerReleasesUnloadedMountOnly(GameTestHelper h) {
        var f = new Fixture(h);
        var other = new Fixture(h);
        var farms = FarmInstanceRegistry.get(f.level.getServer());
        var member = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "StableMember"));
        var next = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "StableHost"));
        var neighbor = FakePlayerFactory.get(f.level, new GameProfile(other.owner, "StableNeighbor"));
        var remote = f.home.anchor().south(256).above();
        var chunk = new ChunkPos(remote);
        f.level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> {
            f.ready(h);
            other.ready(h);
            h.assertTrue(f.level.areEntitiesLoaded(chunk.toLong()), "Waiting for pasture");
        }).thenExecute(() -> {
            h.assertTrue(farms.addMember(f.owner, member.getUUID()), "Could not join farm");
            var horse = f.horse();
            member.moveTo(horse.position().add(0, 0, 2));
            next.moveTo(member.position());
            StableHorses.name(member, horse.getId(), "Fern");
            StableHorses.name(next, horse.getId(), "Stale");
            h.assertTrue(f.home.id().equals(f.horses.ownedBy(member.getUUID())), "Stale naming replaced the owner");
            neighbor.moveTo(other.horse().position().add(0, 0, 2));
            StableHorses.name(neighbor, other.horse().getId(), "Ash");
            f.level.setBlock(remote.below(), Blocks.STONE.defaultBlockState(), 3);
            StableHorses.warp(horse, f.level, Vec3.atBottomCenterOf(remote));
            f.level.setChunkForced(chunk.x, chunk.z, false);
        }).thenWaitUntil(() -> h.assertTrue(!f.level.areEntitiesLoaded(chunk.toLong()) && f.horse() == null,
                "Waiting for remote horse unload"))
          .thenExecute(() -> {
              h.assertTrue(farms.removeMember(f.owner, member.getUUID()), "Member removal failed");
              h.assertTrue(f.horses.ownedBy(member.getUUID()) == null, "Unloaded horse still reserved");
              f.horses.requestSource(f.level.getServer(), f.home.id());
          }).thenWaitUntil(() -> h.assertTrue(f.horse() != null && f.horse().getOwnerUUID() == null,
                  "Released horse did not load unowned: " + f.state(chunk)))
          .thenExecute(() -> {
              var horse = f.horse();
              h.assertTrue(horse.getName().getString().equals("Fern"), "Release erased the horse name");
              member.moveTo(horse.position().add(0, 0, 2));
              next.moveTo(member.position());
              StableHorses.name(member, horse.getId(), "Taken");
              StableHorses.name(next, horse.getId(), "Maple");
              h.assertTrue(f.home.id().equals(f.horses.ownedBy(f.owner)) && horse.getName().getString().equals("Maple"),
                      "Remaining farmer could not claim the released horse");
          }).thenWaitUntil(() -> h.assertTrue(f.horse() == null && !f.level.areEntitiesLoaded(chunk.toLong()),
                  "Waiting for second unload"))
          .thenExecute(() -> {
              farms.deleteFarm(f.owner);
              h.assertTrue(f.horses.ownedBy(f.owner) == null, "Deleted farm still reserves a horse");
              h.assertTrue(other.home.id().equals(f.horses.ownedBy(other.owner)) && other.horse().isAlive(),
                      "Deleted a neighboring farm's horse");
              f.level.setChunkForced(chunk.x, chunk.z, true);
          }).thenWaitUntil(() -> h.assertTrue(f.level.areEntitiesLoaded(chunk.toLong())
                  && f.level.getEntity(f.home.id()) == null, "Deleted horse survived reload"))
          .thenExecute(() -> {
              f.level.setChunkForced(chunk.x, chunk.z, false);
              f.force(false);
              other.close();
          }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "stable_carrot", timeoutTicks = 300)
    public static void carrotBelongsToHorseAndBookToRider(GameTestHelper h) {
        var f = new Fixture(h);
        var profile = new GameProfile(f.owner, "CarrotRider");
        var player = new net.minecraft.server.level.ServerPlayer(f.level.getServer(), f.level, profile,
                net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = FakePlayerFactory.get(f.level, profile).connection;
        var powers = new com.stardew.craft.player.PlayerStardewData(f.owner);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var carrots = new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.CARROT.get(), 3);
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            var horse = f.horse();
            player.moveTo(horse.position().add(0, 0, 2));
            StableHorses.name(player, horse.getId(), "Maple");
            player.setItemInHand(hand, carrots);
            var ordinary = EntityType.HORSE.create(f.level);
            h.assertTrue(((StableHorseVisual)ordinary).stardewcraft$horsePose() == -1
                    && ((StableHorseVisual)horse).stardewcraft$horsePose() == 0, "Stable skin leaked or missing");
            h.assertTrue(StableHorseCare.interact(player, horse, hand) && horse.isEating(), "No chewing");
            h.assertTrue(((StableHorseVisual)horse).stardewcraft$horsePose() == 30, "Carrot pose not synchronized");
            h.assertTrue(StableHorseCare.interact(player, horse, hand) && carrots.getCount() == 2, "Double feed during chewing");
            // Empty Stardew dimensions pause entity simulation. Advance the actual
            // vanilla tick entry point, including NeoForge events, for exactly 30 ticks.
            for (int i = 0; i < 29; i++) f.level.tickNonPassenger(horse);
            h.assertTrue(horse.isEating(), "Chewing ended early");
            f.level.tickNonPassenger(horse);
        }).thenExecute(() -> {
            try (f) {
                var horse = f.horse();
                h.assertTrue(((StableHorseVisual)horse).stardewcraft$horsePose() == 0, "Carrot remained visible");
                h.assertTrue(!horse.isEating() && !StableHorseCare.interact(player, horse, hand)
                        && carrots.getCount() == 2, "Second carrot did not fall through to riding: count=" + carrots.getCount() + " data=" + horse.getPersistentData());
                var speed = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                double base = speed.getValue();
                h.assertTrue(player.startRiding(horse, true), "Mount refused");
                com.stardew.craft.book.BookPowerEffects.tickMovement(player, powers);
                h.assertTrue(Math.abs(speed.getValue() / base - 10.0 / 9.6) < 1e-6, "Wrong carrot speed");
                powers.setStat("Book_Horse", 1);
                com.stardew.craft.book.BookPowerEffects.tickMovement(player, powers);
                h.assertTrue(Math.abs(speed.getValue() / base - 10.5 / 9.6) < 1e-6, "Book and carrot must add");
                f.clock.setCurrentDay(f.day + 1);
                com.stardew.craft.book.BookPowerEffects.tickMovement(player, powers);
                h.assertTrue(Math.abs(speed.getValue() / base - 10.1 / 9.6) < 1e-6, "Carrot survived midnight or book expired");
                player.stopRiding();
                com.stardew.craft.book.BookPowerEffects.tickMovement(player, powers);
                h.assertTrue(Math.abs(speed.getValue() - base) < 1e-6, "Dismount kept rider bonus");
                player.moveTo(horse.position().add(0, 0, 2));
                h.assertTrue(StableHorseCare.interact(player, horse, hand) && carrots.getCount() == 1, "Next day feeding blocked");
            }
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "stable_transfer", timeoutTicks = 300)
    public static void twoStablesKeepTheirRidersWhenTheFarmChangesHands(GameTestHelper h) {
        var f = new Fixture(h);
        var server = f.level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var host = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "FirstHost"));
        var member = FakePlayerFactory.get(f.level, new GameProfile(UUID.randomUUID(), "NextHost"));
        h.assertTrue(farms.addMember(f.owner, member.getUUID()), "Could not join shared farm");
        var second = f.build(h, farms.getFarm(f.owner), f.home.anchor().east(10));
        h.startSequence().thenWaitUntil(() -> {
            f.ready(h);
            StableHorses.ensurePresent(f.level, second);
            h.assertTrue(f.horses.find(server, second.id()) != null, "Waiting for second horse");
        }).thenExecute(() -> {
            var ash = f.horse();
            var fern = f.horses.find(server, second.id());
            host.moveTo(ash.position().add(0, 0, 2));
            StableHorses.name(host, ash.getId(), "Ash");
            host.moveTo(fern.position().add(0, 0, 2));
            StableHorses.name(host, fern.getId(), "Duplicate");
            h.assertTrue(!fern.hasCustomName(), "A single player claimed both stables");
            member.moveTo(host.position());
            StableHorses.name(member, fern.getId(), "Fern");
            h.assertTrue(farms.transferFarm(f.owner, member.getUUID(), "NextHost"), "Farm transfer refused");
            h.assertTrue(f.home.id().equals(f.horses.ownedBy(f.owner))
                    && second.id().equals(f.horses.ownedBy(member.getUUID())), "Transfer reassigned a remaining farmer's mount");
            StableHorses.remove(f.level, second);
            f.buildings.demolish(second.id());
            h.assertTrue(fern.isRemoved() && f.horses.ownedBy(member.getUUID()) == null
                    && ash.isAlive() && f.home.id().equals(f.horses.ownedBy(f.owner)), "Removing one stable affected both riders");
            farms.deleteFarm(member.getUUID());
            f.force(false);
        }).thenSucceed();
    }

    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final UUID owner = UUID.randomUUID();
        final StardewTimeManager clock = StardewTimeManager.get();
        final int day = clock.getCurrentDay();
        final BuildingWorldData buildings;
        final StableHorses horses;
        final ChunkPos center;
        BuildingRecord home;

        Fixture(GameTestHelper h) {
            level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY));
            buildings = BuildingWorldData.get(level.getServer());
            horses = StableHorses.get(level.getServer());
            var farm = FarmInstanceRegistry.get(level.getServer()).createFarm(owner, "Stable", "Stable", FarmType.STANDARD);
            farm.markInitialized();
            var anchor = farm.getFarmBoundsMin().offset(96, 160, 96);
            center = new ChunkPos(anchor);
            force(true);
            home = build(h, farm, anchor);
        }

        BuildingRecord build(GameTestHelper h, com.stardew.craft.farm.FarmInstance farm, BlockPos anchor) {
            var family = PrefabDefinitions.get(UtilityBuildings.STABLE);
            var tier = family.tier(1);
            var rotation = PrefabDefinitions.rotation(Direction.SOUTH);
            var home = new BuildingRecord(UUID.randomUUID(), farm.getInstanceId(), farm.getSlotIndex(), UtilityBuildings.STABLE,
                    BuildingRecord.Mode.PREFAB, level.dimension().location(), anchor,
                    PrefabDefinitions.world(tier.manager(), tier.anchor(), anchor, rotation), Direction.SOUTH,
                    PrefabDefinitions.transform(family.reservation(), anchor, rotation), BuildingRecord.Phase.READY,
                    1, BuildingRecord.Residence.VALID, 1, "");
            h.assertTrue(buildings.importCompletedPrefab("stable:" + home.id(), home) == BuildingWorldData.Result.SUCCESS, "Stable registration failed");
            for (var pos : BlockPos.betweenClosed(anchor.offset(-3, 0, -6), anchor.offset(16, 0, 7)))
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
            BuildingPlacementService.projectCompletedPrefab(level, home);
            return home;
        }

        void force(boolean value) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                level.setChunkForced(center.x + x, center.z + z, value);
        }

        Horse horse() { return horses.find(level.getServer(), home.id()); }

        String state(ChunkPos source) {
            var horse = horse();
            return "loaded=" + level.areEntitiesLoaded(source.toLong()) + ", horse=" + (horse == null ? "absent"
                    : horse.position() + " ticks=" + horse.tickCount + " owner=" + horse.getOwnerUUID());
        }

        void ready(GameTestHelper h) {
            StableHorses.ensurePresent(level, home);
            h.assertTrue(horse() != null, "Waiting for stable horse at " + StableHorses.home(home));
        }

        void move(GameTestHelper h, BlockPos anchor, Direction facing) {
            var transfer = BuildingTransfer.load(BuildingTransfer.move(level, home, anchor, facing).save(), level.registryAccess());
            h.assertTrue(buildings.beginTransfer(transfer) == BuildingWorldData.Result.SUCCESS, "Move rejected");
            transfer.project(level);
            transfer.project(level);
            buildings.finishTransfer(home.id());
            home = buildings.find(home.id());
        }

        @Override public void close() {
            StableHorses.remove(level, home);
            FarmInstanceRegistry.get(level.getServer()).deleteFarm(owner);
            clock.setCurrentDay(day);
            force(false);
        }
    }
}
