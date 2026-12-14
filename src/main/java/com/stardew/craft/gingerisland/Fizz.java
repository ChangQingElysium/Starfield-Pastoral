package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.network.GlobalHudMessagePayload;

import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = "stardewcraft")
public final class Fizz {
    public static final BlockPos STAND = new BlockPos(155, 50, 1817);
    private static final AABB BODY = new AABB(.15, 0, .25, .85, 2.03, .8).move(STAND);
    private static final int PRICE = 500_000;
    private static final String MET = "FizzFirstDialogue";
    private record Offer(UUID nonce, UUID farm, long expires) {}
    private static final Map<ServerPlayer, Offer> offers = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> checking = new WeakHashMap<>();
    private static final java.util.Set<ServerPlayer> shown = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    public enum Reaction { ABSENT, PRESENT, INTRO, OFFER, PAID, COMPLETE }
    public record Message(Reaction reaction, UUID nonce) implements CustomPacketPayload {
        static final Type<Message> ID = new Type<>(new ResourceLocation("stardewcraft:fizz"));
        public Type<Message> type() { return ID; }
    }
    public record Talk() implements CustomPacketPayload {
        static final Type<Talk> ID = new Type<>(new ResourceLocation("stardewcraft:fizz_talk"));
        public Type<Talk> type() { return ID; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Message.ID, StreamCodec.of((b, m) -> {
            b.writeEnum(m.reaction); b.writeNullable(m.nonce, (buf, id) -> buf.writeUUID(id));
        }, b -> new Message(b.readEnum(Reaction.class), b.readNullable(buf -> buf.readUUID()))),
                (msg, ctx) -> ctx.enqueueWork(() -> com.stardew.craft.client.gingerisland.FizzView.receive(msg)));
        registrar.playToServer(Talk.ID, StreamCodec.unit(new Talk()), (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && aims(player)) checkProgress(player, null);
        }));
    }

    public static boolean aims(Player player) {
        // Client and server: the translation is zero outside the island-instance dimension.
        if (!ProfessorCave.indoors(player.level(), player.blockPosition())) return false;
        var offset = IslandInstanceSlots.translation(player.level(), player.blockPosition());
        var eye = player.getEyePosition();
        var hit = BODY.move(offset).clip(eye, eye.add(player.getLookAngle().scale(player.getBlockReach())));
        return hit.isPresent() && player.level().clip(new ClipContext(eye, hit.get(), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private static FarmInstance host(ServerPlayer player) {
        if (player.hasDisconnected() || !player.isAlive() || player.isSpectator()
                || !ProfessorCave.indoors(player.level(), player.blockPosition())
                || !PlayerDataManager.getPlayerData(player).hasMailFlag(PerfectionTracker.FIZZ_LETTER)) return null;
        var bridge = IslandParrotWorks.DIG_SITE;
        var level = player.serverLevel();
        var farm = level.dimension() == IslandInstanceSlots.DIMENSION ? bridge.farmAt(level, player.blockPosition()) : bridge.farm(level);
        return farm.filter(bridge::completed).filter(ProfessorCave::open)
                .filter(candidate -> candidate.isFarmer(player.getUUID())).orElse(null);
    }

    @SubscribeEvent public static void nearby(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        if (host(player) != null) {
            if (shown.add(player)) send(player, Reaction.PRESENT);
        } else if (shown.remove(player)) {
            offers.remove(player);
            send(player, Reaction.ABSENT);
        }
    }

    private static void send(ServerPlayer player, Reaction reaction) {
        PacketDistributor.sendToPlayer(player, new Message(reaction, null));
    }

    static boolean accept(ServerPlayer player, UUID nonce) {
        var offer = offers.get(player);
        if (offer == null || !offer.nonce.equals(nonce)) return false;
        offers.remove(player);
        if (player.level().getGameTime() <= offer.expires) checkProgress(player, offer.farm);
        return true;
    }

    private static void checkProgress(ServerPlayer p, UUID purchaseFarm) {
        var farm = host(p);
        if (farm == null || !PortEntities.canInteractWithBlock(p, stand(p), .5) || checking.containsKey(p)
                || purchaseFarm != null && !purchaseFarm.equals(farm.getInstanceId())) return;
        offers.remove(p);
        var level = p.serverLevel();
        var request = UUID.randomUUID();
        checking.put(p, request);
        PerfectionBuildings.survey(level, farm).whenComplete((buildings, error) -> {
            if (!checking.remove(p, request)) return;
            var current = host(p);
            if (current == null || !current.getInstanceId().equals(farm.getInstanceId()) || !PortEntities.canInteractWithBlock(p, stand(p), .5)) return;
            if (error != null) {
                ObjectDialogueService.show(p, "ginger.perfection.read_error");
                return;
            }
            int waivers = PerfectionTracker.waivers(p.server, current);
            var report = PerfectionProgress.read(level, current, buildings, p.getUUID());
            if (report.perfectWith(waivers)) {
                send(p, Reaction.COMPLETE);
            } else if (purchaseFarm != null) {
                if (!PlayerStardewDataAPI.removeMoney(p, PRICE)) {
                    ObjectDialogueService.show(p, "ginger.fizz.not_enough");
                    return;
                }
                PerfectionTracker.addWaiver(p, current);
                for (UUID member : current.getAllFarmers()) {
                    var online = p.server.getPlayerList().getPlayer(member);
                    if (online == null) continue;
                    GlobalHudMessagePayload.sendTo(online, p.server.isSingleplayer() && !p.server.isPublished()
                            ? Component.translatable("ginger.fizz.waiver_note", waivers + 1)
                            : Component.translatable("ginger.fizz.waiver_note_multiplayer", p.getName()));
                    if (host(online) != null) send(online, Reaction.PAID);
                }
            } else if (!PlayerDataManager.getPlayerData(p).hasMailFlag(MET)) {
                PlayerDataManager.getPlayerData(p).addMailFlag(MET);
                send(p, Reaction.INTRO);
            } else {
                var nonce = UUID.randomUUID();
                offers.put(p, new Offer(nonce, current.getInstanceId(), level.getGameTime() + 1200));
                PacketDistributor.sendToPlayer(p, new Message(Reaction.OFFER, nonce));
            }
        });
    }

    private static BlockPos stand(ServerPlayer player) {
        return STAND.offset(IslandInstanceSlots.translation(player.level(), player.blockPosition()));
    }

    private Fizz() {}
}
