package com.stardew.craft.item;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.network.payload.LavaOfferingVisual;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class AncientDollOffering extends SimpleStardewItem {
    private static final String OWED = "stardewcraft_lava_doll_stone_pending";
    private static final Map<ServerPlayer, Integer> ready = new WeakHashMap<>();
    public AncientDollOffering(Properties properties) { super("stardewcraft.type.artifact", 60, properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || level.dimension() != ModMiningDimensions.STARDEW_MINING
                || MineFloorAddress.at(player.blockPosition()).number() != 100 || player.isSpectator())
            return InteractionResultHolder.pass(stack);
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        if (!(player instanceof ServerPlayer farmer)) return InteractionResultHolder.sidedSuccess(stack, true);
        var floor = MineFloorAddress.at(farmer.blockPosition());
        BlockPos first = OrdinaryMineLayout.load(farmer.serverLevel(),floor).position(floor,27,12);
        var pos = hit.getBlockPos();
        if (pos.getX()!=first.getX() || pos.getZ()<first.getZ() || pos.getZ()>first.getZ()+3 || Math.abs(pos.getY()-first.getY())>1)
            return InteractionResultHolder.pass(stack);
        var data = PlayerDataManager.getPlayerData(farmer);
        if (data.hasMailFlag(OWED)) return InteractionResultHolder.fail(stack);
        stack.shrink(1);
        data.addMailFlag(OWED);
        PlayerDataManager.get().setDirty();
        ready.put(farmer, farmer.tickCount+80);
        level.playSound(null,pos,ModSounds.THROW_DOWN_ITEM.get(),SoundSource.PLAYERS,1,1);
        PacketDistributor.sendToPlayer(farmer,new LavaOfferingVisual(pos));
        return InteractionResultHolder.success(stack);
    }

    @SubscribeEvent public static void complete(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Integer end = ready.get(player);
        if (end!=null && player.tickCount<end) {
            var movement=player.getDeltaMovement();player.setDeltaMovement(0,movement.y,0);
            return;
        }
        if (end==null && player.tickCount%20!=0) return;
        ready.remove(player);
        var data=PlayerDataManager.getPlayerData(player);
        if (!data.hasMailFlag(OWED)) return;
        data.removeMailFlag(OWED);
        var stone=ModItems.FAR_AWAY_STONE.get().getDefaultInstance();
        if (!player.getInventory().add(stone)) player.drop(stone,false);
        PlayerDataManager.get().setDirty();
        player.playNotifySound(ModSounds.COIN.get(),SoundSource.PLAYERS,1,1);
    }
}
