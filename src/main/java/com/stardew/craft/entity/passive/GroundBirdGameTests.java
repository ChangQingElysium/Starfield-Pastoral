package com.stardew.craft.entity.passive;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.passive.GroundBirdEntity.Variant;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class GroundBirdGameTests {
    @GameTest(template = "empty")
    public static void seasonalPlumage(GameTestHelper test) {
        for (int season : new int[]{0, 2, 3}) {
            for (boolean eternal : new boolean[]{false, true}) {
                var expected = RandomSource.create(524);
                var actual = RandomSource.create(524);
                var seen = EnumSet.noneOf(Variant.class);
                for (int flock = 0; flock < 300; flock++) {
                    int frame = season == 2 ? 45 : 25;
                    if (expected.nextBoolean() && eternal) frame = season == 2 ? 135 : 125;
                    if (frame == 25 && expected.nextDouble() < .05) frame = 165;
                    var plumage = Variant.choose(season, eternal, actual);
                    seen.add(plumage);
                    test.assertTrue(plumage.birdHouseFrame() == frame, "Flock and bird house eligibility diverged");
                }
                var allowed = season == 2 ? EnumSet.of(Variant.BLUE) : EnumSet.of(Variant.BROWN, Variant.ORANGE);
                if (eternal) allowed.add(season == 2 ? Variant.RED : Variant.PURPLE);
                test.assertTrue(seen.equals(allowed), "Missing or unexpected seasonal variant: " + seen);
            }
        }
        var bird = ModEntities.GROUND_BIRD.get().create(test.getLevel());
        for (var plumage : Variant.values()) {
            bird.setVariant(plumage);
            var observer = ModEntities.GROUND_BIRD.get().create(test.getLevel());
            var data = bird.getEntityData().getNonDefaultValues();
            if (data != null) deliver(bird, observer, data);
            test.assertTrue(observer.variant() == plumage, "Late observer lost " + plumage);
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void adjacentViewersShareFlock(GameTestHelper test) {
        var world = test.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clearing = new BlockPos(-98, 64, 56);
        var first = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "WestObserver"));
        var second = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "EastObserver"));
        first.setPos(clearing.west(4).getBottomCenter());
        second.setPos(clearing.east(4).getBottomCenter());
        var locations = GroundBirdFlocks.occupiedHabitats(world, List.of(first, second));
        test.assertTrue(locations.size() == 1, "Two visitors received separate passes in one forest");
        var place = locations.keySet().iterator().next();
        test.assertTrue(locations.get(place).size() == 2 && place.id().getPath().equals("forest"), "Lost forest visitors");
        var visited = new HashMap<StardewLocation, Long>();
        test.assertTrue(GroundBirdFlocks.visit(visited, place, 51) == GroundBirdFlocks.Opportunity.ENTRY, "No entry");
        test.assertTrue(GroundBirdFlocks.visit(visited, place, 51) == GroundBirdFlocks.Opportunity.NONE, "Duplicate pass");
        test.assertTrue(GroundBirdFlocks.visit(visited, place, 52) == GroundBirdFlocks.Opportunity.TEN_MINUTES, "No clock pass");
        visited.keySet().retainAll(GroundBirdFlocks.occupiedHabitats(world, List.of()).keySet());
        test.assertTrue(GroundBirdFlocks.visit(visited, place, 52) == GroundBirdFlocks.Opportunity.ENTRY, "No reentry");
        first.setYRot(0);
        first.setXRot(0);
        test.assertTrue(GroundBirdFlocks.inView(first, first.blockPosition().south(14)), "Front clearing allowed");
        test.assertTrue(!GroundBirdFlocks.inView(first, first.blockPosition().north(14)), "Hidden clearing blocked");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void mapSizeControlsBirdChance(GameTestHelper test) {
        test.assertTrue(GroundBirdFlocks.chance("mountain") == .369, "Mountain map area is wrong");
        for (var name : List.of("forest", "town")) test.assertTrue(GroundBirdFlocks.chance(name) == .5, "Upper bound " + name);
        for (var name : List.of("bus_stop", "backwoods", "secret_woods")) {
            test.assertTrue(GroundBirdFlocks.chance(name) == .15, "Lower bound " + name);
        }
        test.assertTrue(GroundBirdFlocks.chance("farm") == 0, "Farm allowed");
        var one = new StardewRegion.Box(BlockPos.ZERO, BlockPos.ZERO);
        var three = new StardewRegion.Box(new BlockPos(10, 0, 4), new BlockPos(10, 0, 6));
        var boxes = List.of(one, three);
        var random = RandomSource.create(733);
        var expected = RandomSource.create(733);
        for (int i = 0; i < 64; i++) {
            int column = (int) (expected.nextDouble() * 4);
            var actual = GroundBirdFlocks.randomColumn(boxes, random);
            test.assertTrue(actual.equals(column == 0 ? BlockPos.ZERO : new BlockPos(10, 0, 3 + column)),
                    "Unequal disconnected regions lost their proportional area");
        }
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void lateObserverAndNpcStartle(GameTestHelper test) {
        var level = test.getLevel();
        // Advance the source here so the level tracker cannot drain dirty entries before capture.
        var bird = ModEntities.GROUND_BIRD.get().create(level);
        var autumn = GroundBirdEntity.Variant.BLUE;
        bird.setVariant(autumn);
        var origin = test.absolutePos(new BlockPos(1, 2, 1));
        bird.setPos(origin.getCenter());
        test.onEachTick(() -> {
            if (!bird.isRemoved()) bird.tick();
        });
        var early = ModEntities.GROUND_BIRD.get().create(level);
        test.runAtTickTime(2, () -> {
            deliver(bird, early, bird.getEntityData().packDirty());
            test.assertTrue(early.modelAnimation(false, .5F).equals(bird.modelAnimation(false, .5F)),
                    "First observer has a different peck or phase");
            test.assertTrue(early.variant() == autumn, "First observer lost autumn plumage");
            test.assertTrue(!bird.save(new CompoundTag()), "Ambient bird would persist on chunk unload");
        });
        test.runAtTickTime(10, () -> {
            var late = ModEntities.GROUND_BIRD.get().create(level);
            deliver(bird, late, bird.getEntityData().getNonDefaultValues());
            test.assertTrue(late.variant() == autumn, "Late observer lost flock plumage");
            var current = bird.modelAnimation(false, .5F);
            test.assertTrue(current.clip().startsWith("peck_") && current.time() > .2
                    && current.equals(late.modelAnimation(false, .5F)), "Late observer restarted the clip");
            var npc = test.spawn(ModEntities.STARDEW_NPC.get(), new BlockPos(1, 2, 3));
            npc.setNoAi(true);
            npc.setPos(bird.position().add(0, 0, 2));
        });
        test.runAtTickTime(18, () -> {
            deliver(bird, early, bird.getEntityData().packDirty());
            var current = bird.modelAnimation(false, 0);
            test.assertTrue(current.clip().equals("fly") && current.equals(early.modelAnimation(false, 0)),
                    "NPC did not flush the bird on both sides");
        });
        test.runAtTickTime(112, () -> {
            test.assertTrue(bird.isRemoved(), "Departed bird still exists");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 55)
    public static void flyOutFromUnderLowRoof(GameTestHelper test) {
        var level = test.getLevel();
        var start = test.absolutePos(new BlockPos(5, 2, 6));
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -4; dz <= 3; dz++) {
                level.setBlockAndUpdate(start.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                if (dz <= 0) level.setBlockAndUpdate(start.offset(dx, 1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
        }
        var bird = ModEntities.GROUND_BIRD.get().create(level);
        bird.setPos(start.getX() + .5, start.getY(), start.getZ() + .5);
        test.onEachTick(bird::tick);
        test.runAtTickTime(4, () -> {
            var npc = test.spawn(ModEntities.STARDEW_NPC.get(), new BlockPos(5, 2, 8));
            npc.setNoAi(true);
            npc.setPos(bird.position().add(0, 0, 2));
        });
        test.runAtTickTime(10, () -> test.assertTrue(bird.modelAnimation(false, 0).clip().equals("fly"),
                "Bird did not see the NPC at the entrance: " + bird.modelAnimation(false, 0)));
        test.runAtTickTime(40, () -> {
            test.assertTrue(!bird.isRemoved() && bird.getZ() < start.getZ() - 5 && bird.getY() > start.getY() + 1,
                    "Bird failed to leave the low roof and resume climbing: " + bird.position());
            test.succeed();
        });
    }

    private static void deliver(GroundBirdEntity bird, GroundBirdEntity observer, List<SynchedEntityData.DataValue<?>> values) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), bird.registryAccess());
        try {
            ClientboundSetEntityDataPacket.STREAM_CODEC.encode(buffer, new ClientboundSetEntityDataPacket(bird.getId(), values));
            observer.getEntityData().assignValues(ClientboundSetEntityDataPacket.STREAM_CODEC.decode(buffer).packedItems());
        } finally {
            buffer.release();
        }
    }
}
