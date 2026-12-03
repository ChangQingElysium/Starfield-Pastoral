package com.stardew.craft.entity.projectile;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineBlueSquidEntity;
import com.stardew.craft.monster.MonsterSpawnContext;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_ordinary_mine")
@PrefixGameTestTemplate(false)
public final class BlueSquidGameTests {
    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void blueSquidBubbleAppliesWeaknessWithoutHealthDamage(GameTestHelper helper) {
        var level=helper.getLevel();
        var bubble=ModEntities.BLUE_SQUID_BUBBLE.get().create(level);
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"BubbleTarget"));
        player.setGameMode(GameType.SURVIVAL);
        try {
            bubble.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8,4,8))));
            player.addEffect(new MobEffectInstance(ModMobEffects.SQUID_INK_RAVIOLI.get(),300));
            helper.assertTrue(!bubble.hitPlayer(player)&&!bubble.isRemoved(),"Ravioli did not protect against the bubble");
            player.removeEffect(ModMobEffects.SQUID_INK_RAVIOLI.get());
            float health=player.getHealth();
            player.invulnerableTime=80;
            helper.assertTrue(bubble.hitPlayer(player)&&bubble.isRemoved()&&player.getHealth()==health,
                    "The bubble caused HP damage or wrongly honored hit immunity");
            var weakness=player.getEffect(ModMobEffects.SQUID_WEAKNESS.get());
            helper.assertTrue(weakness!=null&&weakness.getDuration()==200,"Weakness must last ten seconds");
            helper.succeed();
        } finally {
            player.removeAllEffects();
            player.discard();
            bubble.discard();
        }
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void blueSquidRestoresItsChargeAndBubbleDoesNotCrossAWall(GameTestHelper helper) {
        var level=helper.getLevel();
        var point=helper.absolutePos(new BlockPos(8,4,8));
        var squid=ModEntities.BLUE_SQUID.get().create(level);
        var bubble=ModEntities.BLUE_SQUID_BUBBLE.get().create(level);
        try {
            squid.setPos(Vec3.atBottomCenterOf(point));
            squid.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,18,false,null,1,1));
            helper.assertTrue(squid.getHealth()==310&&squid.monsterState().stats().isDangerous(),"Blue squid missed the room's normal difficulty boost");
            var save=squid.saveWithoutId(new CompoundTag());
            save.putInt("SquidState",MineBlueSquidEntity.CHARGE);save.putInt("SquidRemaining",571);
            save.putInt("MonsterAction",MineBlueSquidEntity.CHARGE);
            squid.load(save);
            helper.assertTrue(squid.phase()==MineBlueSquidEntity.CHARGE
                    && squid.saveWithoutId(new CompoundTag()).getInt("SquidRemaining")==571,"Reload dropped a pending shot");

            for(var pos:BlockPos.betweenClosed(point.offset(1,-1,-2),point.offset(1,2,2)))
                level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            bubble.setPos(point.getX()+.60,point.getY()+.5,point.getZ()+.5);
            bubble.setDeltaMovement(1,0,0);
            bubble.tick();bubble.tick();
            helper.assertTrue(bubble.getX()<point.getX()+1
                    && bubble.saveWithoutId(new CompoundTag()).getInt("SquidBubbleBounces")==3,"Launch grace phased through a wall or spent a bounce");
            bubble.tick();
            helper.assertTrue(bubble.getX()<point.getX()+1
                    && bubble.saveWithoutId(new CompoundTag()).getInt("SquidBubbleBounces")==2
                    && bubble.getDeltaMovement().x<0,"The first active wall collision did not reflect the bubble");
            helper.succeed();
        } finally {
            squid.discard();
            bubble.discard();
        }
    }
}
