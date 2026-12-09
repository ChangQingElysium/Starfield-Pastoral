package com.stardew.craft.gametest;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.MagmaSpriteEntity;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.monster.MonsterDamageSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit namespace only: -PgameTestNamespaces=stardewcraft_magma_contact. */
@GameTestHolder("stardewcraft_magma_contact")
@PrefixGameTestTemplate(false)
@SuppressWarnings("null")
public final class MagmaSpriteContactGameTests {
    private MagmaSpriteContactGameTests() {}

    /** Bat.cs / Fly.cs: flyers strike, pass through the farmer and loop back rather than hovering. */
    @GameTest(templateNamespace = "stardewcraft_bat", template = "ring_utilities", timeoutTicks = 320)
    public static void magmaSpritePassesThroughInsteadOfHovering(GameTestHelper h) throws Exception { passesThrough(h, "magma_sprite"); }
    @GameTest(templateNamespace = "stardewcraft_bat", template = "ring_utilities", timeoutTicks = 320)
    public static void batPassesThroughInsteadOfHovering(GameTestHelper h) throws Exception { passesThrough(h, "bat"); }
    @GameTest(templateNamespace = "stardewcraft_bat", template = "ring_utilities", timeoutTicks = 320)
    public static void hauntedSkullPassesThroughInsteadOfHovering(GameTestHelper h) throws Exception { passesThrough(h, "haunted_skull"); }
    @GameTest(templateNamespace = "stardewcraft_bat", template = "ring_utilities", timeoutTicks = 320)
    public static void flyPassesThroughInsteadOfHovering(GameTestHelper h) throws Exception { passesThrough(h, "fly"); }

    private static void passesThrough(GameTestHelper h, String id) throws Exception {
        var level = h.getLevel();
        var origin = arena(level, h.absolutePos(new BlockPos(8, 2, 8)));
        var monster = MineMonsterSpawnHandler.spawnConfiguredMonster(level, id,
                Vec3.atBottomCenterOf(origin.offset(-4, 1, 0)), 0, 30);
        if (monster instanceof net.minecraft.world.entity.Mob mob) mob.addTag("sd_focused_on_farmers");
        var player = player(level, origin, "PassThrough");
        int[] overlap = {0}, departures = {0};
        boolean[] touching = {false};
        for (int t = 60; t < 300; t++) {
            h.runAtTickTime(t, () -> {
                player.setPos(Vec3.atBottomCenterOf(origin));
                player.invulnerableTime = 30; // isolate flight from contact timing
                boolean now = monster.getBoundingBox().intersects(player.getBoundingBox());
                if (now) overlap[0]++;
                if (touching[0] && !now) departures[0]++;
                touching[0] = now;
            });
        }
        h.runAtTickTime(305, () -> {
            String stats = id + " overlap=" + overlap[0] + "/240 departures=" + departures[0];
            h.assertTrue(departures[0] >= 2, "Flyer never left the farmer after contact: " + stats);
            h.assertTrue(overlap[0] < 120, "Flyer hovers on the farmer: " + stats);
            monster.discard(); player.discard(); h.succeed();
        });
    }

    /** Bat.onDealContactDamage: an accepted Magma Sparker contact inflicts Burnt half the time. */
    @GameTest(templateNamespace = "stardewcraft_bat", template = "ring_utilities", timeoutTicks = 60)
    public static void magmaSparkerContactInflictsBurnt(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var origin = arena(level, h.absolutePos(new BlockPos(8, 2, 8)));
        var sparker = (MagmaSpriteEntity) MineMonsterSpawnHandler.spawnConfiguredMonster(level, "magma_sparker",
                Vec3.atBottomCenterOf(origin.offset(-4, 1, 0)), 0, 30);
        var player = player(level, origin, "MagmaSparkerBurnt");
        h.runAtTickTime(5, () -> {
            int accepted = 0;
            for (int i = 0; i < 30 && !player.hasEffect(ModMobEffects.BURNT); i++) {
                player.invulnerableTime = 0;
                player.setHealth(player.getMaxHealth());
                var contact = MonsterDamageSource.contact(sparker);
                if (player.hurt(contact, contact.baseDamage())) accepted++;
            }
            h.assertTrue(player.hasEffect(ModMobEffects.BURNT),
                    "30 Magma Sparker contacts gave no Burnt; accepted hits=" + accepted);
            sparker.discard(); player.discard(); h.succeed();
        });
    }

    private static BlockPos arena(ServerLevel level, BlockPos origin) {
        for (int x = -6; x <= 7; x++) for (int z = -6; z <= 6; z++) {
            level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
            for (int y = 0; y < 5; y++) level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(origin.offset(x, 5, z), Blocks.STONE.defaultBlockState(), 3);
        }
        return origin;
    }

    private static FakePlayer player(ServerLevel level, BlockPos origin, String name) throws Exception {
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var day = com.stardew.craft.time.StardewTimeManager.get();
        com.stardew.craft.player.PlayerDataManager.getPlayerData(player).setDailyLuckForDate(0,
                ((day.getCurrentYear() * 4) + day.getCurrentSeason()) * 28 + day.getCurrentDay() - 1);
        var spawnImmunity = net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
        spawnImmunity.setAccessible(true);
        spawnImmunity.setInt(player, 0);
        player.setPos(Vec3.atBottomCenterOf(origin));
        level.addNewPlayer(player);
        return player;
    }
}
