package com.stardew.craft.network.payload;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.tv.TVBlock;
import com.stardew.craft.block.tv.TVChannelData;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** TV.proceedToNextScene(666). The mail flag makes the doll and the subsequent call personal. */
public record TVFinishCursedProgram(BlockPos tv) implements CustomPacketPayload {
    public static final Type<TVFinishCursedProgram> TYPE = new Type<>(new ResourceLocation("stardewcraft:finish_cursed_tv"));
    public static final StreamCodec<FriendlyByteBuf, TVFinishCursedProgram> CODEC =
            StreamCodec.composite(com.stardew.craft.port.PortCodecs.BLOCK_POS, TVFinishCursedProgram::tv, TVFinishCursedProgram::new);
    @Override public Type<?> type() { return TYPE; }

    public static void handle(TVFinishCursedProgram msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) finish(player, msg.tv);
        });
    }

    public static boolean finish(ServerPlayer player, BlockPos pos) {
        if (!player.isAlive() || player.isSpectator() || !PortEntities.canInteractWithBlock(player, pos, 1)
                || !(player.level().getBlockState(pos).getBlock() instanceof TVBlock)
                || WeatherManager.isGreenRainAt(player.serverLevel(), pos)) return false;
        var data = PlayerDataManager.getPlayerData(player);
        var clock = StardewTimeManager.get();
        if (!TVChannelData.canWatchCursed(data, clock.getCurrentSeason(), clock.getCurrentDay())) return false;
        data.addMailFlag("cursed_doll");
        player.drop(ModItems.ANCIENT_DOLL.get().getDefaultInstance(), false);
        player.playNotifySound(ModSounds.BAT_SCREECH.get(), SoundSource.BLOCKS, 1, 1);
        PacketDistributor.sendToPlayer(player, new MagicWarpFlashPayload((byte) 0));
        PlayerDataEventHandler.syncPlayerData(player, data);
        return true;
    }
}
