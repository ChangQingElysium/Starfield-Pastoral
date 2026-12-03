package com.stardew.craft.festival.squid;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = StardewCraft.MODID)
public record SquidFestScore(int count) implements CustomPacketPayload {
    public static final Type<SquidFestScore> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "squid_fest_score"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SquidFestScore> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SquidFestScore::count, SquidFestScore::new);
    private static final Map<ServerPlayer,Integer> VISIBLE = new WeakHashMap<>();
    private static final ResourceLocation BEACH = new ResourceLocation(StardewCraft.MODID, "beach");

    @Override public Type<SquidFestScore> type() { return TYPE; }

    public static void handle(SquidFestScore message, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.hud.SquidFestHud.update(message.count()));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) return;
        if (player.tickCount == 40 && player.containerMenu == player.inventoryMenu
                && !PlayerStardewDataAPI.getData(player).getSquidFestParcel().isEmpty()) {
            SquidFestRewards.open(player);
        }
        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay();
        boolean beach = clock.getCurrentSeason() == 3 && (day == 12 || day == 13)
                && StardewLocations.find(player.level(), player.blockPosition()).filter(loc -> BEACH.equals(loc.id())).isPresent();
        if (beach) {
            int score = PlayerStardewDataAPI.getStat(player, SquidFestService.scoreStatKey(day));
            var previous = VISIBLE.put(player, score);
            if (previous == null || score != previous) PacketDistributor.sendToPlayer(player, new SquidFestScore(score));
        } else if (VISIBLE.remove(player) != null) {
            PacketDistributor.sendToPlayer(player, new SquidFestScore(-1));
        }
    }
}
