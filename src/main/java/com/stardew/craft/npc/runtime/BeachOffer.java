package com.stardew.craft.npc.runtime;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.*;

public final class BeachOffer {
    private record Pending(UUID token, boolean pendant, long expires) {}
    private static final Map<UUID, Pending> offers = ServerScopedState.track("BeachOffer.offers", new HashMap<>());
    private BeachOffer() {}

    record Question(UUID token, boolean pendant, boolean male) implements CustomPacketPayload {
        static final Type<Question> ID = new Type<>(new ResourceLocation("stardewcraft:beach_question"));
        public Type<Question> type() { return ID; }
    }
    public record Answer(UUID token) implements CustomPacketPayload {
        static final Type<Answer> ID = new Type<>(new ResourceLocation("stardewcraft:beach_answer"));
        public Type<Answer> type() { return ID; }
    }
    public static void register(PayloadRegistrar r) {
        r.playToClient(Question.ID, StreamCodec.of((b,v)->{ b.writeUUID(v.token); b.writeBoolean(v.pendant); b.writeBoolean(v.male); },
                b->new Question(b.readUUID(),b.readBoolean(),b.readBoolean())), (v,ctx)->ctx.enqueueWork(()->show(v)));
        r.playToServer(Answer.ID, StreamCodec.of((b,v)->b.writeUUID(v.token), b->new Answer(b.readUUID())), (v,ctx)->ctx.enqueueWork(()->{
            if (ctx.player() instanceof ServerPlayer p) accept(p,v.token);
        }));
    }

    static void ask(ServerPlayer p, boolean pendant) {
        UUID token = UUID.randomUUID();
        offers.put(p.getUUID(),new Pending(token,pendant,p.serverLevel().getGameTime()+1200));
        PacketDistributor.sendToPlayer(p,new Question(token,pendant,com.stardew.craft.player.PlayerDataManager.getPlayerData(p).isMale()));
    }

    static void clear(UUID player) { offers.remove(player); }

    static void accept(ServerPlayer p, UUID token) {
        var offer = offers.get(p.getUUID());
        if (offer == null || !offer.token.equals(token)) return;
        clear(p.getUUID());
        if (!p.isAlive() || p.isSpectator() || p.level().dimension()!=ModDimensions.STARDEW_VALLEY
                || p.serverLevel().getGameTime()>offer.expires) return;
        if (offer.pendant) OldMariner.purchase(p);
        else EastBeachBridge.repair(p);
    }

    @OnlyIn(Dist.CLIENT) private static void show(Question q) {
        var text = q.pendant ? OldMariner.line("PlayerBuyItem_Question",q.male) : Component.translatable("beach.bridge.question");
        var choices = q.pendant ? List.of(Component.translatable("beach.mariner.PlayerBuyItem_AnswerYes"),Component.translatable("beach.mariner.PlayerBuyItem_AnswerNo"))
                : List.of(Component.translatable("gui.yes"),Component.translatable("gui.no"));
        net.minecraft.client.Minecraft.getInstance().setScreen(StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                text, List.copyOf(choices), choice->{if(choice==0)PacketDistributor.sendToServer(new Answer(q.token));},-1)));
    }
}
