package com.stardew.craft.monster;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.util.FakePlayer;

@GameTestHolder("stardewcraft_monster_space")
@PrefixGameTestTemplate(false)
public final class HauntedSkullGameTests {
    @GameTest(batch = "haunted_skull", template = "flight_room", timeoutTicks = 73)
    public static void turnsFromFacingAwayInsideNarrowCorridor(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 6; x <= 8; x++) for (int y = 0; y <= 5; y++) for (int z = 2; z <= 13; z++) {
            boolean solid = x != 7 || y == 0 || y == 5 || z == 2 || z == 13;
            helper.setBlock(new BlockPos(x, y, z), solid ? Blocks.STONE : Blocks.AIR);
        }
        var mob = ModEntities.HAUNTED_SKULL.get().create(level);
        var from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 1, 5)));
        mob.setPos(from);
        mob.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.COMMAND, 75, false, null));
        level.addFreshEntity(mob);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "HauntedSkullTurn"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(from.add(0, 0, 4));
        level.addNewPlayer(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(mob.seenPlayer() && mob.distanceTo(player) < 1.4
                    && level.noCollision(mob, mob.getBoundingBox().deflate(.01)),
                    "The skull did not recover from the source turn in a one-block-clear corridor");
            player.discard();
            mob.discard();
        });
    }

    @GameTest(batch = "haunted_skull", template = "flight_room", timeoutTicks = 55)
    public static void wakesWithinSixTilesAndDoesNotPhaseThroughStone(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 1; x <= 15; x++) for (int y = 0; y <= 11; y++) for (int z = 1; z <= 15; z++) {
            boolean solid = x == 1 || x == 9 || x == 15 || y == 0 || y == 11 || z == 1 || z == 15;
            helper.setBlock(new BlockPos(x, y, z), solid ? Blocks.STONE : Blocks.AIR);
        }
        var at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 8)));
        var wall = helper.absolutePos(new BlockPos(9, 2, 8)).getX();
        var mob = ModEntities.HAUNTED_SKULL.get().create(level);
        mob.setPos(at);
        mob.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 76, false, null, 1, 1));
        mob.setPersistenceRequired();
        helper.assertTrue(mob.getHealth() == 310 && mob.dangerous()
                && mob.monsterState().stats().getDamage() == 19 && mob.monsterState().stats().getResilience() == 2,
                "Dangerous skull was buffed from doubled current HP or read the wrong constructor");
        helper.assertTrue(!mob.getTags().contains("sd_mob_bat") && mob.monsterState().bornDrops().isEmpty(),
                "Lava Bat birth drops or adventure-guild credit leaked into skull identity");
        level.addFreshEntity(mob);
        var start = mob.position();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "HauntedSkullWall"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(13, 2, 8))));
        level.addNewPlayer(player);
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(!mob.seenPlayer() && mob.position().distanceToSqr(start) < 1e-6,
                    "Idle skull pursued a player outside six source tiles");
            player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(11, 2, 8))));
        });
        helper.runAtTickTime(37, () -> {
            helper.assertTrue(mob.seenPlayer() && mob.getBoundingBox().maxX <= wall
                    && level.noCollision(mob, mob.getBoundingBox().deflate(.01)), "Skull never awoke or passed the solid boundary");
            var copy = ModEntities.HAUNTED_SKULL.get().create(level);
            copy.load(mob.saveWithoutId(new CompoundTag()));
            helper.assertTrue(copy.seenPlayer() && copy.dangerous() && copy.getHealth() == 310,
                    "Reload reset awareness, danger palette, or health");
            copy.discard();
            mob.discard();
            player.discard();
            helper.succeed();
        });
    }

    @GameTest(batch = "haunted_skull", template = "flight_room")
    public static void warmConstructorAndSourceExtraDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var warm = ModEntities.HAUNTED_SKULL.get().create(level);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "HauntedSkullLoot"));
        try {
            warm.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 8))));
            warm.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.COMMAND, 75, false, null));
            helper.assertTrue(!warm.dangerous() && warm.getHealth() == 160 && warm.monsterState().sourceMaxHealth() == 80,
                    "The warm skull lost the 77377 constructor's current/max distinction");
            var sword = HauntedSkullLoot.roll(level, player, false, draw(1, .14));
            helper.assertTrue(sword.size() == 1 && com.stardew.craft.port.PortJava.getFirst(sword).is(ModItems.DARK_SWORD.get())
                    && StardewEnchantments.has(com.stardew.craft.port.PortJava.getFirst(sword), StardewEnchantments.VAMPIRIC), "Wrong sword or missing Vampiric");
            var essence = HauntedSkullLoot.roll(level, player, false, draw(5, .14, .1, .33));
            helper.assertTrue(essence.stream().map(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()).toList()
                    .equals(List.of("solar_essence", "void_essence", "solar_essence", "void_essence")), "Paired essence repeat differed");
            var before = HauntedSkullLoot.roll(level, player, false, draw(10, .14));
            helper.assertTrue(before.size() == 1 && id(com.stardew.craft.port.PortJava.getFirst(before)).equals("omni_geode"), "Missing pre-vault geode");
            PlayerDataManager.getPlayerData(player).addMailFlag(CCStoryFlags.CC_VAULT);
            var after = HauntedSkullLoot.roll(level, player, false, draw(10, .14));
            helper.assertTrue(after.size() == 1 && com.stardew.craft.port.PortJava.getFirst(after).is(ModItems.ARTIFACT_TROVE.get()), "Vault did not switch to trove");
            var winter = HauntedSkullLoot.roll(level, player, true, draw(0, .90, .24, .12, .4, .95, .001));
            helper.assertTrue(winter.stream().map(HauntedSkullGameTests::id).toList()
                    .equals(List.of("rice_shoot", "rice_shoot", "magic_rock_candy")), "Winter shoots and rare candy are independent");
            for (int branch : new int[]{2, 3, 4, 6, 7, 8, 9}) {
                helper.assertTrue(HauntedSkullLoot.roll(level, player, false, draw(branch, .14)).size() == 1,
                        "Known drop branch " + branch + " failed to materialize");
            }
            helper.succeed();
        } finally {
            warm.discard();
            player.discard();
        }
    }

    private static String id(net.minecraft.world.item.ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private static LegacyRandomSource draw(int branch, double... values) {
        return new LegacyRandomSource(0) {
            private int index;
            @Override public double nextDouble() { return values[index++]; }
            @Override public int nextInt(int bound) { return branch; }
        };
    }
}
