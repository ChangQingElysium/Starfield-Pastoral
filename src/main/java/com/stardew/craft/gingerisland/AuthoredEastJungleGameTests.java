package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_ginger_east")
@PrefixGameTestTemplate(false)
public final class AuthoredEastJungleGameTests {
    @GameTest(templateNamespace="stardewcraft_ginger_east", template="empty")
    public static void firstParrotPaymentAndResume(GameTestHelper helper) {
        var data=new GoldenWalnutData();
        helper.assertTrue(!data.beginFirstParrot(20) && data.balance()==0,"Paid without a nut");
        data.discover(2);
        helper.assertTrue(data.beginFirstParrot(45) && !data.beginFirstParrot(45) && data.balance()==1 && data.found()==2,
                "Two crew members consumed multiple walnuts");
        var resumed=GoldenWalnutData.load(data.save(new net.minecraft.nbt.CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        helper.assertTrue(!resumed.finishFirstParrot(104) && resumed.finishFirstParrot(105)
                && !resumed.finishFirstParrot(106) && !resumed.beginFirstParrot(107) && resumed.balance()==1,"Timing or reload allowed double payment");
        var finished=GoldenWalnutData.load(resumed.save(new net.minecraft.nbt.CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        helper.assertTrue(finished.firstParrotFed() && finished.firstParrotStart()==-1 && finished.found()==2,"Completion did not survive reload");
        var original=com.stardew.craft.cutscene.data.EventRegistry.getById(HutFirstParrot.INTRO);
        helper.assertTrue(original!=null && original.skippable() && com.stardew.craft.cutscene.data.EventRegistry.getById("ginger_hut_toss")!=null,
                "Treehouse events missing from loaded data");
        helper.succeed();
    }
    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void birdCanBeTargetedAbovePerch(GameTestHelper helper) {
        var level = helper.getLevel();
        var station = helper.absolutePos(new BlockPos(3,2,3));
        var eye = net.minecraft.world.phys.Vec3.atBottomCenterOf(station).add(0,2.2,3);
        var toward = new net.minecraft.world.phys.Vec3(0,0,-1);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        helper.assertTrue(HutFirstParrot.visibleBird(player,station,eye,toward,4)
                && !HutFirstParrot.visibleBird(player,station,eye,toward,1)
                && !HutFirstParrot.visibleBird(player,station,eye,toward.reverse(),4), "Bird aim or reach is incorrect");
        level.setBlock(station.south().above(2),net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(),2);
        helper.assertTrue(!HutFirstParrot.visibleBird(player,station,eye,toward,4),"Can feed through a wall");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void parrotHintCountsIssuedMiningNuts(GameTestHelper helper) {
        var data = new GoldenWalnutData();
        data.discover(7);
        for (int remaining = 5; remaining > 0; remaining--) {
            helper.assertTrue(data.remainingVolcanoMiningNuts() == remaining && data.reserveVolcanoDrop(), "Wrong hint count");
        }
        var saved = data.save(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess());
        var reloaded = GoldenWalnutData.load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(reloaded.remainingVolcanoMiningNuts() == 0 && !reloaded.reserveVolcanoDrop() && reloaded.balance() == 7,
                "Hint changed the balance or reset on reload");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void doorRequiresBothHalvesAndHeadroom(GameTestHelper helper) {
        var level = helper.getLevel();
        var door = helper.absolutePos(new BlockPos(4, 2, 4));
        var feet = door.north();
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var solid = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        level.setBlock(door.below(), solid, 2);
        level.setBlock(feet.below(), solid, 2);
        var state = com.stardew.craft.block.ModBlocks.RED_BROWN_DOOR.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH);
        level.setBlock(door, state, 2);
        helper.assertTrue(!LeoTreehouseDoor.intact(level, door), "Half a door accepted");
        level.setBlock(door.above(), state.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        helper.assertTrue(LeoTreehouseDoor.intact(level, door) && LeoTreehouseDoor.landing(level, feet, player).isPresent(), "Intact clear entrance rejected");
        level.setBlock(feet.above(), solid, 2);
        helper.assertTrue(LeoTreehouseDoor.landing(level, feet, player).isEmpty(), "Obstructed arrival accepted");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void sharedHarvest(GameTestHelper helper) {
        var level = helper.getLevel();
        var bush = helper.absolutePos(new BlockPos(2, 2, 2));
        var ripe = GingerIslandBlocks.get("ginger_golden_walnut_bush_rework").defaultBlockState();
        level.setBlock(bush, ripe, 2);
        var farm = UUID.randomUUID();
        var other = UUID.randomUUID();
        helper.assertTrue(!AuthoredEastJungle.shake(level, bush, ripe, farm),
                "An unregistered display bush must never pay out");
        helper.assertTrue(AuthoredEastJungle.shakeSource(level, bush, ripe, farm, AuthoredEastJungle.SOURCE),
                "First harvest did not issue a reward");
        helper.assertTrue(!AuthoredEastJungle.shakeSource(level, bush, ripe, farm, AuthoredEastJungle.SOURCE),
                "Second harvest emitted another reward");
        level.setBlock(bush, ripe, 2);
        helper.assertTrue(!AuthoredEastJungle.shakeSource(level, bush, ripe, farm, AuthoredEastJungle.SOURCE)
                && level.getBlockState(bush).getValue(GingerIslandStateDecorBlock.VARIANT) == 1, "Replant paid out again");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(bush).inflate(3),
                drop -> WalnutDebris.owner(drop.getItem()).filter(farm::equals).isPresent());
        var data = GoldenWalnutData.get(level.getServer(), farm);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1 && data.balance() == 0
                && data.isCollected(AuthoredEastJungle.SOURCE)
                && !GoldenWalnutData.get(level.getServer(), other).isCollected(AuthoredEastJungle.SOURCE), "Incorrect ownership or early credit");
        var drop = drops.getFirst();
        helper.assertTrue(drop.getAge() == Short.MIN_VALUE && drop.isInvulnerable(), "Farm debris still expires or can burn");
        var saved = drop.saveWithoutId(new CompoundTag());
        var oldDrop = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy());
        saved.putShort("Age", (short)5999);
        saved.putBoolean("Invulnerable",false);
        saved.putUUID("UUID", UUID.randomUUID());
        oldDrop.load(saved);
        level.addFreshEntity(oldDrop);
        helper.assertTrue(oldDrop.getAge() == Short.MIN_VALUE && oldDrop.isInvulnerable(), "Legacy saved debris was not protected");
        drop.discard();
        oldDrop.kill();
        helper.assertTrue(drop.isAlive() && oldDrop.isAlive(), "Direct cleanup destroyed an unclaimed walnut");
        drop.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        oldDrop.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        helper.assertTrue(drop.isRemoved() && oldDrop.isRemoved(), "Walnut prevented a chunk unload");
        helper.succeed();
    }
    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void walnutSurvivesAndCreditsOneFarm(GameTestHelper helper) {
        var level = helper.getLevel();
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WalnutOwner"));
        var mate = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WalnutMate"));
        var visitor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WalnutVisitor"));
        var farm = registry.createFarm(owner.getUUID(), "Owner", "Orchard", FarmType.STANDARD);
        var other = registry.createFarm(visitor.getUUID(), "Visitor", "Grove", FarmType.STANDARD);
        try {
            helper.assertTrue(registry.addMember(owner.getUUID(), mate.getUUID()), "Second farmer could not join");
            var pos = helper.absolutePos(new BlockPos(2, 2, 2));
            WalnutDebris.reward(level, pos, 2, java.util.Optional.of(farm.getInstanceId()));
            var drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    e -> WalnutDebris.owner(e.getItem()).filter(farm.getInstanceId()::equals).isPresent()).getFirst();
            var wallet = GoldenWalnutData.get(level.getServer(), farm.getInstanceId());
            drop.hurt(level.damageSources().lava(), 100);
            drop.kill();
            drop.discard();
            helper.assertTrue(drop.isAlive() && drop.getItem().getCount() == 2 && wallet.balance() == 0,
                    "Lava or cleanup lost or prematurely credited the reward");
            drop.setPos(drop.getX(), level.getMinBuildHeight() - 70, drop.getZ());
            WalnutDebris.attractReward(new net.neoforged.neoforge.event.tick.EntityTickEvent.Pre(drop));
            helper.assertTrue(drop.blockPosition().equals(pos) && drop.isNoGravity(), "Void did not return the walnut");
            drop.setNoPickUpDelay();
            drop.playerTouch(visitor);
            helper.assertTrue(drop.isAlive() && wallet.balance() == 0, "Visitor took the reward");
            drop.playerTouch(mate);
            drop.playerTouch(owner);
            helper.assertTrue(drop.isRemoved() && wallet.found() == 2 && wallet.balance() == 2, "Pickup was lost or counted twice");
            var ownerWallet = GoldenWalnutData.get(level.getServer(), registry.getFarmForPlayer(owner.getUUID()).getInstanceId());
            helper.assertTrue(ownerWallet.spend(1) && wallet.balance() == 1 && wallet.found() == 2, "Spending was not shared");

            var loose = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.GOLDEN_WALNUT.get()));
            level.addFreshEntity(loose);
            loose.discard();
            helper.assertTrue(loose.isAlive() && loose.isInvulnerable() && loose.getAge() == Short.MIN_VALUE, "Unbound legacy drop was lost");
            loose.setNoPickUpDelay();
            loose.playerTouch(mate);
            helper.assertTrue(loose.isRemoved() && wallet.balance() == 2 && wallet.found() == 3
                    && GoldenWalnutData.get(level.getServer(), other.getInstanceId()).found() == 0, "Legacy pickup used the wrong wallet");
        } finally {
            registry.deleteFarm(owner.getUUID());
            registry.deleteFarm(visitor.getUUID());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void northMarsupialJumpAndReturn(GameTestHelper helper) {
        var start = NorthMarsupial.offset(-1);
        var apex = NorthMarsupial.offset(11);
        var end = NorthMarsupial.offset(NorthMarsupial.FLIGHT_TICKS);
        helper.assertTrue(start.lengthSqr() == 0 && apex.y > 2.6 && apex.y < 2.8
                && end.y == 0 && end.x < -3 && end.x > -3.3, "Leap missed the western canopy");
        int sightings = 0;
        for (int day = 1; day <= 112; day++) {
            boolean appears = NorthMarsupial.returnsAfterDig(1234, day, false);
            helper.assertTrue(appears == NorthMarsupial.returnsAfterDig(1234, day, false)
                    && !NorthMarsupial.returnsAfterDig(1234, day, true), "Rain or repeated visits rerolled the clue");
            if (appears) sightings++;
        }
        helper.assertTrue(sightings > 0 && sightings < 30, "Animal never or always returned");
        helper.succeed();
    }

}
