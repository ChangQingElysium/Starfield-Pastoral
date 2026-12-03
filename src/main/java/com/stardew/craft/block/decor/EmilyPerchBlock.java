package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.EmilyPerchBlockEntity;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class EmilyPerchBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final BooleanProperty RESIDENT = BooleanProperty.create("resident");

    public EmilyPerchBlock() {
        super(Properties.of().noOcclusion().strength(.6F).sound(SoundType.METAL),
                "stardewcraft:event/emily_parrot/perch",2,0,2,14,22,14);
        registerDefaultState(defaultBlockState().setValue(RESIDENT,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RESIDENT);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART)==Part.MAIN ? new EmilyPerchBlockEntity(pos,state) : null;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART)==Part.EXTENSION || !state.getValue(RESIDENT))
            return super.useWithoutItem(state,level,pos,player,hit);
        if (level instanceof ServerLevel server) {
            if (canCall(server,pos,player.getUUID())) {
                level.blockEvent(pos,this,1,0);
                level.playSound(null,pos,ModSounds.PARROT_CALL.get(),SoundSource.NEUTRAL,.65F,1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean canCall(ServerLevel server,BlockPos pos,java.util.UUID player) {
        var friends=NpcFriendshipDataManager.get(server);
        if (server.dimension()!=com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || !player.equals(friends.spouseOwner("emily"))
                || !EventSeenData.get(server).hasSeen(player,"463391")) return false;
        var farm=friends.marriageFarm(server,player,"emily");
        return farm!=null && FarmhouseInterior.position(farm,32,1,1).equals(pos);
    }

    @Override protected boolean triggerEvent(BlockState state,Level level,BlockPos pos,int id,int param) {
        return level.getBlockEntity(pos) instanceof EmilyPerchBlockEntity perch && perch.triggerEvent(id,param);
    }
}
