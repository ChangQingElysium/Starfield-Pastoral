package com.stardew.craft.mining;

import com.stardew.craft.communitycenter.quarry.QuarryBridge;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.MagicWarpFlashPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** GameLocation.GoldenScythe. Access follows the farm, ownership follows the farmer. */
public final class QuarryReaper {
    public static final BlockPos ROOT = new BlockPos(154,71,-248);
    public static final BlockPos RETURN = new BlockPos(153,76,-139);
    public static final String CLAIM = "gotGoldenScythe";

    private QuarryReaper() {}

    public static void interact(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY) || !QuarryBridge.open(player)) return;
        var data = PlayerDataManager.getPlayerData(player);
        if (data == null) return;
        switch (claim(player,data)) {
            case RETURN -> { returnToLobby(player,level); return; }
            case FULL -> { ObjectDialogueService.show(player,"stardewcraft.snail.inventory_full"); return; }
            case RECEIVED -> { }
        }
        PlayerDataManager.get().savePlayerData(player.getUUID(),data);
        PlayerDataEventHandler.syncPlayerData(player,data);
        player.playNotifySound(ModSounds.PARRY.get(),SoundSource.PLAYERS,1,1);
        HoldUpItemPayload.sendTo(player,new ItemStack(ModItems.GOLDEN_SCYTHE.get()));
    }

    enum Result { FULL, RECEIVED, RETURN }

    static Result claim(ServerPlayer player, PlayerStardewData data) {
        if (data.hasMailFlag(CLAIM)) return Result.RETURN;
        var inventory = player.getInventory();
        int slot = inventory.getFreeSlot();
        if (slot < 0 || !inventory.add(slot,new ItemStack(ModItems.GOLDEN_SCYTHE.get()))) return Result.FULL;
        inventory.setChanged();
        data.addMailFlag(CLAIM);
        return Result.RECEIVED;
    }

    private static void returnToLobby(ServerPlayer player, ServerLevel level) {
        level.getChunkAt(RETURN);
        var floor = level.getBlockState(RETURN).getCollisionShape(level,RETURN);
        double rise = floor.isEmpty() ? 0 : floor.max(net.minecraft.core.Direction.Axis.Y);
        if (rise >= 1 || level.getBlockState(RETURN.below()).getCollisionShape(level,RETURN.below()).isEmpty()) return;
        Vec3 target = Vec3.atBottomCenterOf(RETURN).add(0,rise,0);
        if (!level.noCollision(player,player.getBoundingBox().move(target.subtract(player.position())))) return;
        player.connection.send(new ClientboundStopSoundPacket(null,SoundSource.MUSIC));
        player.stopUsingItem();
        level.sendParticles(ModParticles.MAGIC_WARP_BURST.get(),player.getX(),player.getY()+1,player.getZ(),12,1.2,.55,1.2,0);
        level.playSound(null,player.blockPosition(),ModSounds.WAND.get(),SoundSource.PLAYERS,1,1);
        PacketDistributor.sendToPlayer(player,new MagicWarpFlashPayload((byte)0));
        StardewSimulationTaskScheduler.schedule(level,8,()->{
            if (!player.isAlive() || player.isRemoved() || player.serverLevel()!=level
                    || !ROOT.closerToCenterThan(player.position(),10)
                    || !level.noCollision(player,player.getBoundingBox().move(target.subtract(player.position())))) return;
            player.teleportTo(level,target.x,target.y,target.z,0,0);
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance=0;
            player.hurtMarked=true;
            level.sendParticles(ModParticles.MAGIC_WARP_BURST.get(),target.x,target.y+1,target.z,8,.6,.45,.6,0);
        });
    }
}
