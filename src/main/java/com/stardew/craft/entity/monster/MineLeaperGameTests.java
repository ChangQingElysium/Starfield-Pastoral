package com.stardew.craft.entity.monster;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.monster.MonsterDefinitions;
import com.stardew.craft.monster.MonsterSourceLoot;
import com.stardew.craft.monster.MonsterSpawnContext;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_monster_space")
@PrefixGameTestTemplate(false)
public final class MineLeaperGameTests {
    @GameTest(template = "flight_room")
    public static void leaperResumesItsFlightAndCanBeHitAfterLanding(GameTestHelper h) {
        floor(h);
        var spider = create(h, 1);
        var landing = h.absolutePos(new BlockPos(9, 1, 5));
        double groundY = spider.getY();
        h.assertTrue(spider.startLeap(landing), "Open arc was refused");
        for (int t = 1; t <= 7; t++) spider.advanceLeap();
        h.assertTrue(spider.getY() > groundY + 2.9 && spider.phase() == MineLeaperEntity.LEAP,
                "The open arc never reached the source apex");
        h.assertTrue(!spider.hurt(h.getLevel().damageSources().generic(), 12) && spider.getHealth() == 200,
                "The airborne spider was damaged");

        var state = spider.saveWithoutId(new CompoundTag());
        var copy = ModEntities.LEAPER.get().create(h.getLevel());
        copy.load(state);
        h.assertTrue(copy.position().equals(spider.position()) && copy.phase() == MineLeaperEntity.LEAP,
                "The airborne position or action was lost");
        h.assertTrue(copy.monsterState().bornDrops().equals(spider.monsterState().bornDrops()),
                "Saving rerolled the source drops");
        for (int t = 8; t <= 15; t++) {
            spider.advanceLeap();
            copy.advanceLeap();
            h.assertTrue(copy.position().equals(spider.position()), "Reloaded arc diverged at tick " + t);
        }
        h.assertTrue(copy.phase() == MineLeaperEntity.LAND && copy.position().equals(Vec3.atBottomCenterOf(landing)),
                "Arc did not finish on its chosen tile after 15 ticks");
        h.assertTrue(copy.hurt(h.getLevel().damageSources().generic(), 12) && copy.getHealth() < 200,
                "The grounded spider kept its airborne invulnerability");
        copy.discard();
        spider.discard();
        h.succeed();
    }

    @GameTest(template = "flight_room")
    public static void leaperAdaptsToCeilingsAndStopsAtNewObstacles(GameTestHelper h) {
        floor(h);
        var spider = create(h, 1);
        var landing = h.absolutePos(new BlockPos(9, 1, 5));
        for (int x = 3; x <= 10; x++) h.setBlock(new BlockPos(x, 3, 5), Blocks.STONE);
        h.setBlock(new BlockPos(9, 0, 5), Blocks.AIR);
        h.assertTrue(!spider.startLeap(landing), "The leap accepted an unsupported tile");
        h.setBlock(new BlockPos(9, 0, 5), Blocks.STONE);
        for (int y = 1; y <= 2; y++) h.setBlock(new BlockPos(6, y, 5), Blocks.STONE);
        h.assertTrue(!spider.startLeap(landing), "The leap passed through a wall");
        for (int y = 1; y <= 2; y++) h.setBlock(new BlockPos(6, y, 5), Blocks.AIR);
        h.assertTrue(spider.startLeap(landing), "The leap refused a lower arc under the ceiling");
        for (int t = 1; t <= 5; t++) spider.advanceLeap();
        h.assertTrue(spider.getY() < landing.getY() + 1.1 && spider.phase() == MineLeaperEntity.LEAP,
                "The low-ceiling arc did not stay below the rock");
        h.setBlock(new BlockPos(6, 1, 5), Blocks.STONE);
        h.setBlock(new BlockPos(6, 2, 5), Blocks.STONE);
        for (int t = 6; t <= 15 && spider.phase() == MineLeaperEntity.LEAP; t++) spider.advanceLeap();
        double wall = h.absolutePos(new BlockPos(6, 1, 5)).getX();
        h.assertTrue(spider.phase() != MineLeaperEntity.LEAP && spider.getBoundingBox().maxX <= wall,
                "A new wall did not stop the in-flight spider");
        spider.discard();
        h.succeed();
    }

    @GameTest(template = "flight_room")
    public static void leaperHasNativeDangerLevelAndSourceLoot(GameTestHelper h) {
        floor(h);
        var base = create(h, 1);
        var upgraded = create(h, 2);
        h.assertTrue(MineMonsterSpawnHandler.isImplemented("leaper")
                        && base.getTags().contains("sd_mob_leaper"),
                "Natural spawn or the source trinket modifier could not recognize the spider");
        h.assertTrue(base.getHealth() == 200 && base.monsterState().stats().isDangerous()
                        && base.monsterState().stats().getDamage() == 15
                        && upgraded.getHealth() == 400 && upgraded.monsterState().stats().getDamage() == 19,
                "The native danger level was not subtracted from the room difficulty");
        var identity = new ResourceLocation("stardewcraft:leaper");
        var expected = MonsterSourceLoot.roll("Spider", RandomSource.create(83));
        var actual = MonsterDefinitions.require(identity).rollDrops(RandomSource.create(83));
        var sourceDrops = MonsterSourceLoot.materialize(expected, RandomSource.create(90));
        var runtimeDrops = MonsterSourceLoot.materialize(actual, RandomSource.create(90));
        h.assertTrue(!sourceDrops.isEmpty() && (sourceDrops.size() == runtimeDrops.size() && java.util.stream.IntStream.range(0, sourceDrops.size()).allMatch(i -> ItemStack.matches(sourceDrops.get(i), runtimeDrops.get(i)))),
                "Born drops diverged from the Spider table");
        for (String drop : new String[]{"769","337","336","335","334","203","108","382","98","99","74"})
            h.assertTrue(!MonsterSourceLoot.item(drop, 1).isEmpty(), "Missing registered drop for source object " + drop);
        base.discard();
        upgraded.discard();
        h.succeed();
    }

    private static MineLeaperEntity create(GameTestHelper h, int difficulty) {
        var spider = ModEntities.LEAPER.get().create(h.getLevel());
        spider.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 5))));
        spider.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 57, false, null, 0, difficulty));
        return spider;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 2; x <= 10; x++) for (int z = 4; z <= 6; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 5; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
    }
}
