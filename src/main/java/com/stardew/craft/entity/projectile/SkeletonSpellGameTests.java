package com.stardew.craft.entity.projectile;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.combat.skill.YetiFreezeTracker;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.monster.MonsterSpawnContext;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_monster_space")
@PrefixGameTestTemplate(false)
public final class SkeletonSpellGameTests {
    @GameTest(template = "flight_room")
    public static void sourceMageIdentityColdStateAndSpells(GameTestHelper helper) {
        var level = helper.getLevel();
        var mage = ModEntities.SKELETON_MAGE.get().create(level);
        var reloaded = ModEntities.SKELETON_MAGE.get().create(level);
        var bones = ModEntities.SKELETON.get().create(level);
        var frost = ModEntities.SKELETON_SPELL.get().create(level);
        var flame = ModEntities.SKELETON_SPELL.get().create(level);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ColdBoneQA"));
        try {
            var source = new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE, 75, false, null, 1, 1);
            var pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5)));
            mage.setPos(pos);
            mage.initialize(source);
            bones.initialize(source);
            helper.assertTrue(mage.mage() && mage.coldBones() && mage.getHealth() == 355 && bones.getHealth() == 655
                    && mage.monsterState().stats().getDamage() == 16 && mage.getTags().contains("sd_mob_skeleton"),
                    "The mage read the unused data row or received the regular skeleton's +300 bonus");
            mage.throwClock().begin();
            mage.throwClock().step();
            reloaded.load(mage.saveWithoutId(new CompoundTag()));
            helper.assertTrue(reloaded.coldBones() && reloaded.getHealth() == 355
                    && reloaded.throwClock().save().equals(mage.throwClock().save()), "Reload changed the cold form or cast");
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(pos.add(0, 0, 3));
            flame.launch(mage, player, false);
            helper.assertTrue(!flame.frost() && flame.bouncesLeft() == 0
                    && flame.saveWithoutId(new CompoundTag()).getFloat("Damage") == 32,
                    "Flame must deal twice the actual contact damage");
            frost.launch(mage, player, true);
            helper.assertTrue(frost.frost() && frost.bouncesLeft() == 4, "Frost lost its four wall deflections");
            player.addEffect(new MobEffectInstance(ModMobEffects.SQUID_INK_RAVIOLI, 60));
            helper.assertTrue(!frost.hitPlayer(player) && !frost.isRemoved(), "Ink protection consumed the frost");
            player.removeAllEffects();
            helper.assertTrue(frost.hitPlayer(player) && frost.isRemoved()
                    && YetiFreezeTracker.isMovementLocked(player, level.getGameTime())
                    && player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() == 40,
                    "Unprotected frost failed to freeze for the source two seconds");
            helper.succeed();
        } finally {
            player.removeAllEffects();
            player.discard();
            mage.discard();
            reloaded.discard();
            bones.discard();
            frost.discard();
            flame.discard();
        }
    }

    @GameTest(template = "flight_room", timeoutTicks = 32)
    public static void spellsRespectSolidWallsAndKeepBounceAfterReload(GameTestHelper helper) {
        var level = helper.getLevel();
        var mage = ModEntities.SKELETON_MAGE.get().create(level);
        var frost = ModEntities.SKELETON_SPELL.get().create(level);
        var reloaded = ModEntities.SKELETON_SPELL.get().create(level);
        var flame = ModEntities.SKELETON_SPELL.get().create(level);
        var target = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SpellWallQA"));
        var cell = new BlockPos(6, 2, 6);
        var pos = Vec3.atBottomCenterOf(helper.absolutePos(cell));
        mage.setPos(pos);
        mage.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.COMMAND, 75, false, null));
        target.setPos(pos.add(4, 0, 0));
        for (int x = -2; x <= 2; x++) for (int y = 0; y <= 3; y++) for (int z = -4; z <= 4; z++) {
            helper.setBlock(cell.offset(x, y, z), x == 1 ? Blocks.STONE : Blocks.AIR);
        }
        frost.launch(mage, target, true);
        flame.launch(mage, target, false);
        frost.setDeltaMovement(new Vec3(.375, 0, 0));
        flame.setDeltaMovement(new Vec3(.375, 0, 0));
        level.addFreshEntity(frost);
        level.addFreshEntity(flame);
        // Let the wave use advancing world time, just as it does in a live encounter.
        double wall = helper.absolutePos(cell.east()).getX();
        helper.succeedWhen(() -> {
            helper.assertTrue(frost.bouncesLeft() == 3 && frost.getDeltaMovement().x < 0 && frost.getX() < wall,
                    "Frost did not turn at the solid wall");
            helper.assertTrue(flame.isRemoved() && flame.getX() < wall,
                    "Flame advanced through the wall during its initial grace period");
            reloaded.load(frost.saveWithoutId(new CompoundTag()));
            helper.assertTrue(reloaded.frost() && reloaded.bouncesLeft() == frost.bouncesLeft()
                    && reloaded.getDeltaMovement().equals(frost.getDeltaMovement())
                    && reloaded.collisionReady() == frost.collisionReady(), "Reload reset frost travel state");
            mage.discard();
            target.discard();
            frost.discard();
            flame.discard();
            reloaded.discard();
        });
    }
}
