package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.shop.RobinService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server → Client: open the service list or confirm a specific upgrade.
 * SDV parity: GameLocation.carpenter() → createQuestionDialogue
 */
@SuppressWarnings("null")
public record OpenRobinMenuPayload(int upgrade, int renovations, int paid, int screen, byte[] plan, boolean cabin, boolean cribInUse) implements CustomPacketPayload {

    public OpenRobinMenuPayload(int upgrade,int renovations,int paid,int screen,byte[] plan,boolean cabin) {
        this(upgrade,renovations,paid,screen,plan,cabin,false);
    }

    public OpenRobinMenuPayload(int upgrade,int renovations,int paid,int screen) {
        this(upgrade,renovations,paid,screen,new byte[0],false);
    }

    public OpenRobinMenuPayload(int upgrade,int renovations,int paid,int screen,byte[] plan) {
        this(upgrade,renovations,paid,screen,plan,false);
    }

    public OpenRobinMenuPayload(int upgrade) { this(upgrade, -1, 0, 0); }

    public static final Type<OpenRobinMenuPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "open_robin_menu"));

    public static final StreamCodec<FriendlyByteBuf, OpenRobinMenuPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeByte(payload.upgrade()); buf.writeShort(payload.renovations());
            buf.writeShort(payload.paid()); buf.writeByte(payload.screen() | (payload.cabin() ? 0x80 : 0) | (payload.cribInUse() ? 0x40 : 0)); buf.writeByteArray(payload.plan());
        },
        buf -> {
            int upgrade=buf.readByte(), flags=buf.readShort(), paid=buf.readShort(), page=buf.readUnsignedByte();
            return new OpenRobinMenuPayload(upgrade,flags,paid,page & 0x3f,
                    buf.readByteArray(FarmhouseRenovation.PLAN_WIDTH * FarmhouseRenovation.PLAN_HEIGHT),(page & 0x80) != 0,(page & 0x40) != 0);
        }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenRobinMenuPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(OpenRobinMenuPayload payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;

        if (payload.screen() > 0) {
            var kinds = FarmhouseRenovation.values();
            if (payload.screen() == 1) {
                var labels = new ArrayList<Component>();
                var actions = new ArrayList<Integer>();
                for (var kind : kinds) {
                    if (!kind.available(payload.renovations()) || kind==FarmhouseRenovation.CRIB && payload.cribInUse()) continue;
                    labels.add(Component.translatable(kind.textKey(payload.renovations())));
                    actions.add(RobinService.SELECT_RENOVATION + kind.ordinal());
                }
                labels.add(Component.translatable("stardewcraft.robin.menu.leave"));
                var title = Component.translatable(payload.cabin() ? "stardewcraft.robin.renovation.menu.cabin" : "stardewcraft.robin.renovation.menu");
                if (payload.cribInUse()) title.append("\n").append(Component.translatable("stardewcraft.robin.renovation.crib_in_use"));
                var spec = StardewQuestionDialogSpec.of(title,labels,
                        choice -> PacketDistributor.sendToServer(new RobinActionPayload(
                                choice < actions.size() ? actions.get(choice) : RobinService.DECLINE_RENOVATION)),
                        labels.size() - 1);
                mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(spec));
            }
            return;
        }
        if (payload.upgrade() < 0) {
            int index = -payload.upgrade() - 1;
            if (index >= FarmhouseUpgrades.Offer.values().length) return;
            var offer = FarmhouseUpgrades.Offer.values()[index];
            Component question = Component.translatable(offer.questionKey());
            if (offer == FarmhouseUpgrades.Offer.PAM_HOUSE) {
                question = Component.literal(question.getString().replace('^', '\n'));
            }
            var spec = StardewQuestionDialogSpec.of(question,
                    List.of(Component.translatable("stardewcraft.common.yes"),
                            Component.translatable("stardewcraft.common.no")),
                    choice -> PacketDistributor.sendToServer(new RobinActionPayload(
                            choice == 0 ? RobinService.CONFIRM_UPGRADE : RobinService.DECLINE_UPGRADE)), 1);
            mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(spec));
            return;
        }

        var choices = new ArrayList<Integer>(List.of(0, 1, 3));
        var responses = new ArrayList<Component>(List.of(
                Component.translatable("stardewcraft.robin.menu.build"),
                Component.translatable("stardewcraft.robin.menu.shop"),
                Component.translatable("pet.stardewcraft.buy_bowl")));
        if (payload.upgrade() > 0) {
            choices.add(RobinService.ASK_UPGRADE);
            responses.add(Component.translatable(payload.upgrade() == FarmhouseUpgrades.Offer.PAM_HOUSE.ordinal() + 1
                    ? "stardewcraft.robin.upgrade.menu.community" : payload.upgrade() > FarmhouseUpgrades.Offer.values().length
                    ? "stardewcraft.robin.upgrade.menu.cabin" : "stardewcraft.robin.upgrade.menu.house"));
        }
        if (payload.renovations() >= 0) {
            choices.add(RobinService.ASK_RENOVATE);
            responses.add(Component.translatable(payload.cabin() ? "stardewcraft.robin.renovation.menu.cabin" : "stardewcraft.robin.renovation.menu"));
        }
        choices.add(2);
        responses.add(Component.translatable("stardewcraft.robin.menu.leave"));
        var spec = StardewQuestionDialogSpec.of(Component.translatable("stardewcraft.robin.menu.question"),
                responses, choice -> PacketDistributor.sendToServer(new RobinActionPayload(choices.get(choice))),
                responses.size() - 1);
        mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(spec));
    }
}
