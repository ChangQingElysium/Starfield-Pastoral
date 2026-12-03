package com.stardew.craft.entity.monster;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.projectile.ShadowBoltEntity;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.monster.MonsterSpawnContext;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_ordinary_mine")
@PrefixGameTestTemplate(false)
public final class ShadowSniperGameTests {
    @GameTest(templateNamespace = "stardewcraft_ordinary_mine", template = "ring_utilities", timeoutTicks = 75)
    public static void sniperAimsAndAHitInterruptsItsShot(GameTestHelper h) {
        var level = h.getLevel();
        var origin = arena(h);
        var player = addPlayer(h, origin.offset(7, 0, 0));
        var sniper = sniper(h, origin, 1);
        var second = ModEntities.SHADOW_SNIPER.get().create(level);
        second.initialize(context(2));
        h.assertTrue(sniper.getHealth() == 300 && sniper.monsterState().stats().getDamage() == 18
                        && second.getHealth() == 475 && second.monsterState().stats().getDamage() == 22
                        && second.monsterState().stats().getResilience() == 4,
                "Danger was applied to the source level-one shooter twice");
        second.discard();
        h.assertTrue(MineShadowSniperEntity.aligned(8, 1) && !MineShadowSniperEntity.aligned(8, 2)
                        && !MineShadowSniperEntity.aligned(9, 0), "Source aiming lane changed");
        var bounds = sniper.getBoundingBox().inflate(12);
        h.runAtTickTime(22, () -> {
            h.assertTrue(sniper.phase() == MineShadowSniperEntity.AIM
                            && level.getEntitiesOfClass(ShadowBoltEntity.class, bounds).isEmpty(),
                    "The quarter-second warning did not precede the projectile");
            var saved = sniper.saveWithoutId(new CompoundTag());
            var restored = ModEntities.SHADOW_SNIPER.get().create(level);
            restored.load(saved);
            h.assertTrue(restored.phase() == MineShadowSniperEntity.AIM
                            && saved.getInt("NextShot") == restored.saveWithoutId(new CompoundTag()).getInt("NextShot"),
                    "Reload restarted or skipped the pending shot");
            restored.discard();
            sniper.hurt(level.damageSources().generic(), 8);
            h.assertTrue(sniper.phase() == MineShadowSniperEntity.FREE, "Damage did not break aim");
        });
        h.runAtTickTime(30, () -> h.assertTrue(level.getEntitiesOfClass(ShadowBoltEntity.class, bounds).isEmpty(),
                "Interrupted shot fired during recovery"));
        h.runAtTickTime(39, () -> {
            var bolts = level.getEntitiesOfClass(ShadowBoltEntity.class, bounds);
            h.assertTrue(sniper.phase() == MineShadowSniperEntity.RECOVER && bolts.size() == 1
                            && com.stardew.craft.port.PortJava.getFirst(bolts).getDeltaMovement().equals(new Vec3(.5625, 0, 0)),
                    "The next complete aim did not release one cardinal shot");
            bolts.forEach(ShadowBoltEntity::discard);
            sniper.discard();
            player.discard();
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_ordinary_mine", template = "ring_utilities", timeoutTicks = 65)
    public static void boltHitsWallBeforePlayerAndCanExpireAfterReload(GameTestHelper h) {
        var level = h.getLevel();
        var origin = arena(h);
        var player = addPlayer(h, origin.offset(5, 0, 0));
        var sniper = sniper(h, origin, 1);
        sniper.setNoAi(true);
        var wall = origin.offset(2, 0, 0);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
        float health = player.getHealth();
        var blocked = fire(h, sniper);
        h.runAtTickTime(7, () -> {
            h.assertTrue(blocked.isRemoved() && blocked.getX() < wall.getX()
                            && player.getHealth() == health && !player.hasEffect(MobEffects.DARKNESS),
                    "Shot reached the player through a solid wall");
            level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(wall.above(), Blocks.AIR.defaultBlockState());
            var open = fire(h, sniper);
            h.runAfterDelay(12, () -> {
                // FakePlayer rejects damage. The real-client run covers damage and Darkness.
                h.assertTrue(open.isRemoved() && open.getX() > wall.getX()
                                && open.getX() < player.getX(),
                        "The bolt did not reach the player collision in the open lane");
                player.discard();
                var ranged = ModEntities.SHADOW_BOLT.get().create(level);
                ranged.launch(sniper, Direction.EAST);
                for (int i = 0; i < 8; i++) ranged.tick();
                var restored = ModEntities.SHADOW_BOLT.get().create(level);
                restored.load(ranged.saveWithoutId(new CompoundTag()));
                for (int i = 0; i < 12 && !restored.isRemoved(); i++) restored.tick();
                h.assertTrue(restored.isRemoved()
                                && Math.abs(restored.getX() - (sniper.getX() + .36 + 10)) < 1e-5,
                        "Reload changed the ten-tile projectile range");
                restored.discard();
                ranged.discard();
                sniper.discard();
                h.succeed();
            });
        });
    }

    private static BlockPos arena(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(4, 3, 8));
        for (var tile : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(11, -1, 2))) {
            level.setBlockAndUpdate(tile, Blocks.STONE.defaultBlockState());
            for (int height = 1; height < 4; height++) level.setBlockAndUpdate(tile.above(height), Blocks.AIR.defaultBlockState());
        }
        return origin;
    }

    private static FakePlayer addPlayer(GameTestHelper h, BlockPos tile) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ShadowSniperTest"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(tile));
        h.getLevel().addNewPlayer(player);
        return player;
    }

    private static MonsterSpawnContext context(int difficulty) {
        return new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 98, false, null, 0, difficulty);
    }

    private static MineShadowSniperEntity sniper(GameTestHelper h, BlockPos origin, int difficulty) {
        return (MineShadowSniperEntity) MineMonsterSpawnHandler.spawnConfiguredMonster(h.getLevel(), "shadow_sniper",
                Vec3.atBottomCenterOf(origin), 0, context(difficulty), entity -> entity.setPersistenceRequired());
    }

    private static ShadowBoltEntity fire(GameTestHelper h, MineShadowSniperEntity sniper) {
        var bolt = ModEntities.SHADOW_BOLT.get().create(h.getLevel());
        bolt.launch(sniper, Direction.EAST);
        h.getLevel().addFreshEntity(bolt);
        return bolt;
    }
}
