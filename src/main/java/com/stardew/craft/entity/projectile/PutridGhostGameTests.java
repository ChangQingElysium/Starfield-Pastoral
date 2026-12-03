package com.stardew.craft.entity.projectile;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.monster.MonsterSpawnContext;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_monster_space")
@PrefixGameTestTemplate(false)
public final class PutridGhostGameTests {
    @GameTest(template = "flight_room")
    public static void onlyCompletedGingerClearsNausea(GameTestHelper h) {
        var level = h.getLevel();
        var ghost = ModEntities.PUTRID_GHOST.get().create(level);
        var projectile = ModEntities.PUTRID_SPIT.get().create(level);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "GingerCure"));
        player.setGameMode(GameType.SURVIVAL);
        try {
            var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 1, 5)));
            ghost.setPos(pos);
            player.setPos(pos.add(0, 0, 1));
            ghost.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 57, false, null, 1, 1));
            h.assertTrue(ghost.getHealth() == 500 && ghost.monsterState().stats().getDamage() == 25
                    && ghost.monsterState().stats().isDangerous(), "Native dangerous stats were applied twice");
            projectile.launch(ghost, new Vec3(0, 0, 1));

            // Fake players reject damage; live combat covers the health and collision path.
            // Exercise the actual server-side start, mid-use and finish events here.
            player.addEffect(new MobEffectInstance(ModMobEffects.NAUSEATED, 2400));
            var salad = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("stardewcraft:salad")));
            var potion = new ItemStack(Items.POTION);
            for (var item : new ItemStack[]{salad, potion}) {
                var start = NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Start(player, item, 32));
                h.assertTrue(start.isCanceled(), "Nauseated player could start consuming " + item);
                var tick = NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Tick(player, item, 12));
                h.assertTrue(tick.isCanceled(), "Normal consumption could complete after becoming nauseated");
            }
            for (String name : new String[]{"ginger", "ginger_ale"}) {
                var remedy = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("stardewcraft:" + name)));
                var start = NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Start(player, remedy, 32));
                h.assertTrue(!start.isCanceled() && player.hasEffect(ModMobEffects.NAUSEATED),
                        "Taking out " + name + " prematurely cured the debuff or was refused");
                NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, remedy, 32, ItemStack.EMPTY));
                h.assertTrue(!player.hasEffect(ModMobEffects.NAUSEATED), "Finishing " + name + " failed to cure");
                player.addEffect(new MobEffectInstance(ModMobEffects.NAUSEATED, 2400));
            }
            h.succeed();
        } finally {
            player.removeAllEffects();
            player.discard();
            ghost.discard();
            projectile.discard();
        }
    }

    @GameTest(template = "flight_room")
    public static void putridSpitStartsActiveStopsAtWallsAndPersistsRange(GameTestHelper h) {
        var level = h.getLevel();
        var ghost = ModEntities.PUTRID_GHOST.get().create(level);
        var projectile = ModEntities.PUTRID_SPIT.get().create(level);
        var reloaded = ModEntities.PUTRID_SPIT.get().create(level);
        try {
            var point = new BlockPos(4, 2, 6);
            var pos = Vec3.atBottomCenterOf(h.absolutePos(point));
            ghost.setPos(pos);
            ghost.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 57, false, null, 1, 2));
            h.assertTrue(ghost.getHealth() == 750 && ghost.monsterState().stats().getDamage() == 31,
                    "Native danger level was not subtracted from level two");
            for (int x = 4; x < 10; x++) for (int y = 2; y < 5; y++)
                h.setBlock(new BlockPos(x, y, 6), Blocks.AIR);
            projectile.launch(ghost, new Vec3(1, 0, 0));
            for (int tick = 0; tick < 8; tick++) projectile.tick();
            reloaded.load(projectile.saveWithoutId(new CompoundTag()));
            h.assertTrue(projectile.position().equals(reloaded.position()), "Reload moved the spit");
            for (int tick = 0; tick < 3; tick++) reloaded.tick();
            h.assertTrue(reloaded.isRemoved() && reloaded.getX() - pos.x < 3,
                    "Spit extended past the original limit after loading");
            h.setBlock(point.east(), Blocks.STONE);
            h.setBlock(point.east().above(), Blocks.STONE);
            projectile.discard();
            var blocked = ModEntities.PUTRID_SPIT.get().create(level);
            blocked.launch(ghost, new Vec3(1, 0, 0));
            for (int tick = 0; tick < 3 && !blocked.isRemoved(); tick++) blocked.tick();
            h.assertTrue(blocked.isRemoved() && blocked.getX() < h.absolutePos(point.east()).getX(),
                    "The spit passed the first solid wall");
            h.succeed();
        } finally {
            ghost.discard();
            projectile.discard();
            reloaded.discard();
        }
    }
}
