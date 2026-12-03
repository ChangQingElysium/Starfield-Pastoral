package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Server → Client: show Marnie's question dialog. Pet adoption is only listed
 * after the source-game unlock condition has been met.
 */
@SuppressWarnings("null")
public record OpenMarnieMenuPayload(boolean canAdoptPets, Access access) implements CustomPacketPayload {

    public enum Access { STAFFED, CATALOGUE, MONEY_BOX }

    public static final Type<OpenMarnieMenuPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "open_marnie_menu"));

    public static final StreamCodec<FriendlyByteBuf, OpenMarnieMenuPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeBoolean(payload.canAdoptPets());
            buf.writeEnum(payload.access());
        },
        buf -> new OpenMarnieMenuPayload(buf.readBoolean(), buf.readEnum(Access.class))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenMarnieMenuPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(OpenMarnieMenuPayload payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;

        if (payload.access() != Access.STAFFED) {
            String key = payload.access() == Access.MONEY_BOX ? "money_box" : "catalogue";
            var note = new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(
                    List.of(Component.translatable("stardewcraft.npc.marnie.counter." + key)));
            mc.setScreen(note.withAfterClose(() -> {
                if (payload.access() == Access.MONEY_BOX) PacketDistributor.sendToServer(new MarnieMenuChoicePayload(0));
                else showChoices(mc, payload.canAdoptPets());
            }));
            return;
        }
        showChoices(mc, payload.canAdoptPets());
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void showChoices(net.minecraft.client.Minecraft mc, boolean canAdoptPets) {
        java.util.ArrayList<Component> choices = new java.util.ArrayList<>();
        choices.add(Component.translatable("stardewcraft.npc.marnie.menu.supplies"));
        choices.add(Component.translatable("stardewcraft.npc.marnie.menu.purchase"));
        if (canAdoptPets) choices.add(Component.translatable("pet.stardewcraft.adopt"));
        choices.add(Component.translatable("stardewcraft.npc.marnie.menu.leave"));
        int adoptionChoice = canAdoptPets ? 2 : -1;

        mc.setScreen(com.stardew.craft.client.gui.common.StardewConfirmDialogScreen.createQuestionDialog(
            com.stardew.craft.client.gui.common.StardewQuestionDialogSpec.of(
                Component.empty(),
                List.copyOf(choices),
                index -> {
                    if (index == 0 || index == 1) PacketDistributor.sendToServer(new MarnieMenuChoicePayload(index));
                    else if (index == adoptionChoice) PacketDistributor.sendToServer(new MarnieMenuChoicePayload(3));
                },
                -1
            )
        ));
    }
}
