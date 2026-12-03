package com.stardew.craft.client.farm;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.network.payload.FarmJoinResponsePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = com.stardew.craft.StardewCraft.MODID, value = Dist.CLIENT)
public final class FarmJoinInviteClient {
    private static final Queue<Invite> INVITES = new ArrayDeque<>();

    private FarmJoinInviteClient() {}

    public static void enqueue(UUID requesterUUID, String requesterName, String farmName) {
        if (INVITES.stream().noneMatch(invite -> invite.requesterUUID().equals(requesterUUID))) {
            INVITES.add(new Invite(requesterUUID, requesterName, farmName));
        }
        openNext();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        openNext();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        INVITES.clear();
        FarmJoinClientState.clear();
    }

    private static void openNext() {
        Minecraft mc = Minecraft.getInstance();
        // Keep the request until it is answered. Other menus and server-driven
        // screens may interrupt the popup, so a remembered boolean is not enough.
        if (mc.player == null || mc.screen != null || INVITES.isEmpty()) {
            return;
        }

        Invite invite = INVITES.peek();
        Component question = Component.translatable(
                "stardewcraft.farm.join.dialog.question",
                invite.requesterName(),
                invite.farmName());
        var dialog = StardewConfirmDialogScreen.createQuestionDialog(
                StardewQuestionDialogSpec.of(
                        question,
                        List.of(
                                Component.translatable("stardewcraft.farm.join.dialog.accept"),
                                Component.translatable("stardewcraft.farm.join.dialog.reject")
                        ),
                        index -> {
                            if (INVITES.peek() != invite) return;
                            PacketDistributor.sendToServer(new FarmJoinResponsePayload(invite.requesterUUID(), index == 0));
                            INVITES.remove();
                            Minecraft.getInstance().tell(() -> {
                                openNext();
                            });
                        },
                        -1
                )
        );
        mc.setScreen(dialog);
    }

    private record Invite(UUID requesterUUID, String requesterName, String farmName) {}
}
