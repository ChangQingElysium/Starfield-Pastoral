package com.stardew.craft.festival.fair;

import com.stardew.craft.blockentity.FairWheelBlockEntity;
import com.stardew.craft.festival.FairBoothVendor;
import com.stardew.craft.festival.FairFestivalService;
import com.stardew.craft.network.payload.OpenFairWheelGamePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="stardewcraft")
public final class FairWheelGameService {
    private static final BlockPos WHEEL = new BlockPos(7, 64, 11);
    private static final String CLAIM = "stardewcraft:fair_wheel_claim";
    private static final Map<ServerPlayer, FairWheelBlockEntity> OFFERS = new WeakHashMap<>();
    private FairWheelGameService() {}

    private static FairWheelBlockEntity machine(ServerPlayer player) {
        if (player == null || player.isSpectator() || !FairFestivalService.canUseFairInteraction(player)
                || !FairBoothVendor.WHEEL.atCounter(player)) return null;
        return player.serverLevel().getBlockEntity(WHEEL) instanceof FairWheelBlockEntity wheel ? wheel : null;
    }

    public static void open(ServerPlayer player) {
        var wheel = machine(player);
        if (wheel == null || occupied(player, wheel) || player.getPersistentData().contains(CLAIM)) return;
        OFFERS.put(player, wheel);
        FairBoothVendor.WHEEL.gesture(player.serverLevel());
        PacketDistributor.sendToPlayer(player, new OpenFairWheelGamePayload(
                PlayerStardewDataAPI.getFairStarTokens(player)));
    }

    private static boolean occupied(ServerPlayer player, FairWheelBlockEntity wheel) {
        if (!wheel.busy()) return false;
        player.displayClientMessage(Component.translatable("stardewcraft.fair.station_in_use"), true);
        return true;
    }

    public static void wager(ServerPlayer player, int amount, boolean green) {
        var wheel = OFFERS.remove(player);
        if (wheel == null || machine(player) != wheel || occupied(player, wheel) || amount < 1 || player.getPersistentData().contains(CLAIM)
                || !PlayerStardewDataAPI.consumeFairStarTokens(player, amount)) return;
        boolean won = wheel.spin(player, green);
        var ticket = new CompoundTag();
        ticket.putLong("Due", player.server.overworld().getGameTime() + wheel.ends() - player.serverLevel().getGameTime());
        ticket.putInt("Stake", amount);
        ticket.putBoolean("Won", won);
        player.getPersistentData().put(CLAIM, ticket);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) settle(player);
    }

    public static void settle(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(CLAIM)) return;
        var ticket = data.getCompound(CLAIM);
        if (player.server.overworld().getGameTime() < ticket.getLong("Due")) return;
        data.remove(CLAIM);
        boolean won = ticket.getBoolean("Won");
        if (won) {
            long total = PlayerStardewDataAPI.getFairStarTokens(player) + ticket.getInt("Stake") * 2L;
            PlayerStardewDataAPI.setFairStarTokens(player, (int)Math.min(Integer.MAX_VALUE, total));
        }
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(2, 28, 10));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                Component.translatable(won ? "stardewcraft.fair.wheel.winner" : "stardewcraft.fair.wheel.lose")
                        .withStyle(won ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED)));
        player.playNotifySound(won ? ModSounds.REWARD.get() : ModSounds.FISH_ESCAPE.get(), SoundSource.PLAYERS, 1, 1);
    }
}
