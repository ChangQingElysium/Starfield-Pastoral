package com.stardew.craft.gingerisland;

import com.stardew.craft.combat.*;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.mining.*;
import com.stardew.craft.monster.MonsterSourceLoot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.Vec3;

/** The two appearances of source barrel 174 share four hit points and one reward roll. */
public final class VolcanoCanisterBlock extends GingerIslandStateDecorBlock {
    private static final IntegerProperty DAMAGE=IntegerProperty.create("damage",0,3);
    private static final BooleanProperty NATURAL=BooleanProperty.create("natural");
    VolcanoCanisterBlock(Properties props,GingerIslandAssets.BlockAsset asset) {
        super(props,asset);
        registerDefaultState(defaultBlockState().setValue(VARIANT,0).setValue(DAMAGE,0).setValue(NATURAL,true));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VARIANT,DAMAGE,NATURAL);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state=super.getStateForPlacement(context);
        return state==null ? null : state.setValue(NATURAL,false);
    }
    @Override public void setPlacedBy(net.minecraft.world.level.Level level,BlockPos pos,BlockState state,
                                      net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack item) {
        var placed=state.setValue(NATURAL,false).setValue(DAMAGE,0);
        if (placed!=state) level.setBlock(pos,placed,Block.UPDATE_CLIENTS);
        super.setPlacedBy(level,pos,placed,placer,item);
    }
    public static boolean managed(ServerLevel level,BlockPos pos,BlockState state) {
        return state.getBlock() instanceof VolcanoCanisterBlock && state.getValue(NATURAL)
                && VolcanoPassages.floorAt(level,pos)>=0;
    }
    @Override protected float getDestroyProgress(BlockState state,Player player,BlockGetter level,BlockPos pos) {
        if (state.getValue(NATURAL) && level instanceof ServerLevel server && VolcanoPassages.room(server,pos)) return 0;
        return super.getDestroyProgress(state,player,level,pos);
    }
    public static void strike(ServerLevel level, BlockPos main,ServerPlayer player,boolean bomb) {
        var state=level.getBlockState(main);
        if (!managed(level,main,state) || state.getValue(PART)!=Part.MAIN || player==null
                || !IslandContext.canModifyAt(player,main)) return;
        boolean club=player.getMainHandItem().getItem() instanceof com.stardew.craft.item.weapon.IStardewWeapon
                && WeaponStats.fromItemStack(player.getMainHandItem()).getWeaponType()==WeaponType.CLUB;
        int damage=state.getValue(DAMAGE)+(bomb || player.isCreative() ? 4 : club ? 2 : 1);
        if (damage<4) {
            level.setBlock(main,state.setValue(DAMAGE,damage),Block.UPDATE_CLIENTS);
            level.playSound(null,main,ModSounds.CLANK.get(),SoundSource.BLOCKS,.85F,1);
            return;
        }
        int floor=VolcanoPassages.floorAt(level,main);
        runWithDropsSuppressed(()->level.removeBlock(main,false));
        level.playSound(null,main,ModSounds.BOULDER_CRACK.get(),SoundSource.BLOCKS,1,.9F);
        if (!player.isCreative() || bomb) release(level,main,player,floor);
    }

    static void restore(ServerLevel level,BlockPos pos) {
        var block=(VolcanoCanisterBlock)GingerIslandBlocks.get("ginger_volcano_canister_174");
        var state=level.getBlockState(pos);
        if (!state.isAir() && (!state.is(block) || !state.getValue(NATURAL) || state.getValue(PART)!=Part.MAIN)) return;
        var cap=level.getBlockState(pos.above());
        if (!cap.isAir() && !(cap.is(block) && cap.getValue(PART)==Part.EXTENSION && cap.getValue(NATURAL))) return;
        if (!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)) return;
        var next=block.defaultBlockState().setValue(FACING,net.minecraft.core.Direction.NORTH).setValue(VARIANT,level.random.nextInt(2));
        level.setBlock(pos,next,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(pos.above(),next.setValue(PART,Part.EXTENSION),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private record Prize(int id,int min,int max) {
        Prize(int id){this(id,1,1);}
    }
    private static final Prize[] COMMON={new Prize(382,1,2),new Prize(384,1,3),new Prize(0),
            new Prize(380,2,5),new Prize(378,2,5),new Prize(66),new Prize(709,2,5)};
    private static final Prize[] UNCOMMON={new Prize(78,1,2),new Prize(749,1,2),new Prize(60),new Prize(64),new Prize(68)};
    private static final Prize[] RARE={new Prize(72),new Prize(831,1,3),new Prize(833,1,2),new Prize(749),
            new Prize(386),new Prize(848),new Prize(856),new Prize(886),new Prize(688)};

    private static void release(ServerLevel level,BlockPos pos,ServerPlayer player,int floor) {
        var room=VolcanoFloorRooms.at(pos);
        var local=pos.subtract(room==null?VolcanoPassages.ZERO:room.origin());
        var random=MineContainerRewards.random(level,local,0);
        var extras=MineContainerRewards.roll(player,random);
        for(var extra:extras.items()) Block.popResource(level,pos,extra);
        if (!extras.continueToContents()) return;
        if (random.nextDouble()<.1) {
            var farm = VolcanoPassages.owner(level, pos);
            if (farm.isPresent()) WalnutDebris.limitedReward(level, pos, farm, "VolcanoBarrel", 5);
        }
        if (floor==5 && local.getX()==34) {
            var cap=MonsterSourceLoot.item("851",1);
            QualityHelper.setQuality(cap,QualityHelper.GOLD);
            Block.popResource(level,pos,cap);
            return;
        }
        Prize prize=null;
        if (random.nextDouble()<.75) {
            var table=random.nextDouble()<.8?COMMON:UNCOMMON;
            prize=table[random.nextInt(table.length)];
        } else if (random.nextDouble()<.4) prize=RARE[random.nextInt(RARE.length)];
        if (prize==null || prize.id==0) {
            MineMonsterSpawnHandler.spawnConfiguredMonster(level,"dwarvish_sentry",Vec3.atBottomCenterOf(pos).add(0,.67,0),0,floor,mob->{
                mob.getPersistentData().putInt(VolcanoEncounters.BORN_DAY,VolcanoPassages.encounterDay(level,pos,floor));
                mob.getPersistentData().putInt("VolcanoFloor",floor);
                mob.setPersistenceRequired();
            });
        } else {
            int count=prize.min==prize.max ? prize.min : random.nextInt(prize.min,prize.max+1);
            Block.popResource(level,pos,MonsterSourceLoot.item(Integer.toString(prize.id),count));
        }
    }
}
