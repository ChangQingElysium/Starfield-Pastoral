package com.stardew.craft.gametest;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.RockCrabEntity;
import com.stardew.craft.api.v1.economy.StardewCurrencies;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.monster.MonsterSpawnContext;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("stardewcraft_crab")
@PrefixGameTestTemplate(false)
@SuppressWarnings("null")
public final class NativeRockCrabGameTests {
    @GameTest(templateNamespace="stardewcraft_crab",template="ring_utilities",batch="farm_crab")
    public static void truffleRevealsAtOneTileAndKeepsItsRoll(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(8, 2, 8));
        for (var floor : BlockPos.betweenClosed(origin.offset(-6,-1,-2), origin.offset(4,-1,2))) {
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(floor.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(floor.above(2), Blocks.AIR.defaultBlockState());
        }
        var crab = (RockCrabEntity) MineMonsterSpawnHandler.spawnConfiguredMonster(level, "truffle_crab",
                Vec3.atBottomCenterOf(origin), 0, 1);
        h.assertTrue(crab != null && !crab.waiter() && !crab.getTags().contains("sd_mob_crab"),
                "Farm crab must not count toward mine crab eradication");
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TruffleTest"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(origin.east(2)));
        level.addNewPlayer(player);
        h.runAtTickTime(5, () -> {
            h.assertTrue(crab.disguised() && crab.blockPosition().equals(origin), "Revealed at two tiles");
            player.setPos(Vec3.atBottomCenterOf(origin.east()));
        });
        h.runAtTickTime(12, () -> {
            h.assertTrue(crab.shellGone() && crab.getX() < origin.getX() + .5, "Did not flee away from player");
            var tag = new CompoundTag();
            crab.addAdditionalSaveData(tag);
            var copy = com.stardew.craft.entity.ModEntities.TRUFFLE_CRAB.get().create(level);
            copy.readAdditionalSaveData(tag);
            h.assertTrue(copy.shellGone() && copy.monsterState().bornDrops().equals(crab.monsterState().bornDrops()),
                    "Reload hid the crab or rerolled its drops");
            copy.discard();
            var bounds = crab.getBoundingBox().inflate(3);
            var rolled = crab.monsterState().bornDrops();
            crab.hurt(level.damageSources().genericKill(), 10000);
            crab.hurt(level.damageSources().genericKill(), 10000);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds);
            for (String item : java.util.List.of("stardewcraft:truffle", "stardewcraft:crab", "stardewcraft:truffle_oil")) {
                long expected = rolled.stream().filter(item::equals).count();
                int actual = drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                        .filter(stack -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item))
                        .mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
                h.assertTrue(actual == expected, "Wrong final drop count for " + item);
            }
            crab.discard();
            player.discard();
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_crab",template="ring_utilities")
    public static void stickBugDisguisePursuitAndCurrencyLoot(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(8, 2, 8));
        for (var floor : BlockPos.betweenClosed(origin.offset(-1,-1,-2), origin.offset(8,-1,2))) {
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(floor.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(floor.above(2), Blocks.AIR.defaultBlockState());
        }
        var context = new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 57, true, null, 3, 1);
        var bug = (RockCrabEntity) MineMonsterSpawnHandler.spawnConfiguredMonster(level, "stick_bug",
                Vec3.atBottomCenterOf(origin), 0, context, entity -> entity.setPersistenceRequired());
        h.assertTrue(bug != null && bug.stickBug() && !bug.waiter() && bug.getHealth() == 1050
                && bug.monsterState().stats().getDamage() == 25 && bug.monsterState().stats().getExperience() == 4
                && !bug.getTags().contains("sd_mob_crab"), "Incorrect Stick Bug construction or danger buff");

        var player = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "StickBugTest"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var day = com.stardew.craft.time.StardewTimeManager.get();
        com.stardew.craft.player.PlayerDataManager.getPlayerData(player).setDailyLuckForDate(0,
                ((day.getCurrentYear() * 4) + day.getCurrentSeason()) * 28 + day.getCurrentDay() - 1);
        player.setPos(Vec3.atBottomCenterOf(origin.offset(6,0,0)));
        level.addNewPlayer(player);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
        h.runAtTickTime(4, () -> {
            h.assertTrue(bug.disguised() && !bug.pickShell(player)
                    && !bug.hurt(level.damageSources().explosion(null, player), 100)
                    && bug.shellHealth() == 5 && !bug.shellGone(), "Camouflage was damaged or forced open");
            var restored = ModEntities.STICK_BUG.get().create(level);
            restored.load(bug.saveWithoutId(new CompoundTag()));
            h.assertTrue(restored.disguised() && restored.monsterState().bornDrops().equals(bug.monsterState().bornDrops())
                    && restored.monsterState().rerollDrops(level.random).isEmpty(), "Reload or Burglar altered the constructor drops");
            restored.discard();
            player.setPos(Vec3.atBottomCenterOf(origin.offset(3,0,0)));
        });
        h.runAtTickTime(10, () -> {
            h.assertTrue(bug.moving() && !bug.disguised() && bug.getX() > origin.getX() + .5, "Nearby player did not reveal the insect");
            bug.hurt(level.damageSources().explosion(null, player), 20);
            h.assertTrue(bug.getHealth() < 1050 && !bug.shellGone(), "Exposed insect did not take damage or lost its camouflage");
        });
        h.runAtTickTime(22, () -> {
            var bounds = bug.getBoundingBox().inflate(3);
            var born = bug.monsterState().bornDrops();
            long gems = born.stream().filter("stardewcraft:qi_gem"::equals).count();
            h.assertTrue(gems >= 1 && born.contains("stardewcraft:ginger"), "Source loot was not rolled at birth");
            bug.hurt(level.damageSources().genericKill(), 10000);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds);
            h.assertTrue(drops.stream().filter(e -> e.getItem().is(ModItems.QI_GEM.get())).count() == gems
                    && drops.stream().anyMatch(e -> e.getItem().is(com.stardew.craft.monster.MonsterSourceLoot.item("829",1).getItem())),
                    "Actual death did not spawn its Qi Gems and Ginger");
            var collector = new net.neoforged.neoforge.common.util.FakePlayer(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "GemCollector"));
            collector.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            for (int i = 0; i < collector.getInventory().items.size(); i++) {
                collector.getInventory().setItem(i, new net.minecraft.world.item.ItemStack(Blocks.STONE, 64));
            }
            long before = StardewCurrencies.balance(StardewCurrencies.QI_GEMS, collector).orElseThrow();
            long bystanderBalance = StardewCurrencies.balance(StardewCurrencies.QI_GEMS, player).orElseThrow();
            for (var drop : drops) {
                if (!drop.getItem().is(ModItems.QI_GEM.get())) continue;
                drop.playerTouch(player);
                h.assertTrue(drop.isAlive(), "Gem was collected during its pickup delay");
                drop.setNoPickUpDelay();
                drop.playerTouch(collector);
                drop.playerTouch(player);
                h.assertTrue(!drop.isAlive(), "Full inventory prevented currency pickup");
            }
            h.assertTrue(StardewCurrencies.balance(StardewCurrencies.QI_GEMS, collector).orElseThrow() == before + gems
                    && StardewCurrencies.balance(StardewCurrencies.QI_GEMS, player).orElseThrow() == bystanderBalance
                    && !collector.getInventory().contains(new net.minecraft.world.item.ItemStack(ModItems.QI_GEM.get())),
                    "The same gem credited a second wallet or consumed bag space");
            collector.discard();
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            bug.discard();
            player.discard();
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_crab",template="ring_utilities",timeoutTicks=160)
    public static void shellToolsExplosionReloadAndFlee(GameTestHelper h) {
        var level=h.getLevel();var origin=h.absolutePos(new BlockPos(8,2,8));
        for(int x=-7;x<=12;x++)for(int z=-7;z<=7;z++) {
            level.setBlock(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState(),3);
            for(int y=0;y<4;y++)level.setBlock(origin.offset(x,y,z),Blocks.AIR.defaultBlockState(),3);
        }
        var crab=(RockCrabEntity)MineMonsterSpawnHandler.spawnConfiguredMonster(level,"rock_crab",Vec3.atBottomCenterOf(origin),0,20);
        var save=new CompoundTag();crab.saveWithoutId(save);save.putBoolean("CrabWaiter",true);crab.load(save);
        h.assertTrue(crab.getHealth()==30&&crab.monsterState().stats().getResilience()==1,"Legacy stats overwrote source definition");
        var player=new net.neoforged.neoforge.common.util.FakePlayer(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"CrabTest"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var day=com.stardew.craft.time.StardewTimeManager.get();
        com.stardew.craft.player.PlayerDataManager.getPlayerData(player).setDailyLuckForDate(0,((day.getCurrentYear()*4)+day.getCurrentSeason())*28+day.getCurrentDay()-1);
        player.setPos(Vec3.atBottomCenterOf(origin.offset(2,0,0)));level.addNewPlayer(player);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
        h.runAtTickTime(8,()->{
            h.assertTrue(crab.disguised()&&crab.position().distanceToSqr(Vec3.atBottomCenterOf(origin))<.001,"Waiter revealed itself without a pick");
            h.assertTrue(!crab.hurt(level.damageSources().generic(),100)&&crab.getHealth()==30,"Camouflaged crab took weapon damage");
        });
        for(int i=0;i<5;i++) {
            int n=i;
            h.runAtTickTime(10+i*10,()->{
                crab.hurt(level.damageSources().playerAttack(player),100);
                h.assertTrue(crab.shellHealth()==4-n&&crab.getHealth()==30,"Pick did not remove exactly one shell health without body damage");
                if(n<4)crab.hurt(level.damageSources().playerAttack(player),100);
                if(n<4)h.assertTrue(crab.shellHealth()==4-n,"Duplicate swing removed two shell points");
                if(n==2) {
                    var tag=new CompoundTag();crab.saveWithoutId(tag);var restored=ModEntities.ROCK_CRAB.get().create(level);restored.load(tag);
                    h.assertTrue(restored.shellHealth()==2&&!restored.waiter()&&restored.monsterState().save().equals(crab.monsterState().save()),"Reload rerolled shell or loot");
                }
            });
        }
        final double[] fleeDistance={0};
        h.runAtTickTime(52,()->{
            h.assertTrue(crab.shellGone()&&!crab.waiter(),"Fifth hit did not break shell");
            crab.setPos(Vec3.atBottomCenterOf(origin));player.setPos(Vec3.atBottomCenterOf(origin.offset(2,0,0)));fleeDistance[0]=crab.distanceToSqr(player);
        });
        h.runAtTickTime(90,()->{
            h.assertTrue(crab.distanceToSqr(player)>fleeDistance[0]+1,"Bare crab approached player or froze");
            var bombCrab=(RockCrabEntity)MineMonsterSpawnHandler.spawnConfiguredMonster(level,"rock_crab",Vec3.atBottomCenterOf(origin.offset(5,0,3)),0,20);
            bombCrab.hurt(level.damageSources().explosion(null,player),5);
            h.assertTrue(bombCrab.shellGone()&&bombCrab.getHealth()<30,"Explosion was blocked or did not break shell");
            var bounds=bombCrab.getBoundingBox().inflate(2);
            int before=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().mapToInt(e->e.getItem().getCount()).sum();
            int expected=bombCrab.monsterState().bornDrops().size();
            bombCrab.hurt(level.damageSources().genericKill(),10000);
            int after=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().mapToInt(e->e.getItem().getCount()).sum();
            h.assertTrue(after-before==expected,"Source born drops not materialized once");
            bombCrab.die(level.damageSources().genericKill());
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().mapToInt(e->e.getItem().getCount()).sum()==after,"Duplicate death rerolled loot");
            crab.discard();player.discard();h.succeed();
        });
    }
}
