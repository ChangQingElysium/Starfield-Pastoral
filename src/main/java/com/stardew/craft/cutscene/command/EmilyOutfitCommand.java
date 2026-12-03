package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.gui.common.CutsceneGiftOverflowScreen;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.network.payload.EmilyOutfitWindow;
import com.stardew.craft.item.cosmetic.EmilyClothingGift;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class EmilyOutfitCommand implements EventCommand {
    private static long awaiting = -1;
    private long session;
    @Override public void start(EventPlayer player) {
        awaiting = session = player.sessionId();
        player.sendServerAction("emily_outfit", "");
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return awaiting != session; }

    public static void update(EmilyOutfitWindow packet) {
        var player = EventPlayer.get();
        if (!player.isRunning() || player.sessionId() != packet.session() || awaiting != packet.session()) return;
        var mc = Minecraft.getInstance();
        if (packet.remaining() == 0) {
            awaiting = -1;
            if (mc.screen instanceof CutsceneGiftOverflowScreen) mc.setScreen(null);
            return;
        }
        var indices = IntStream.range(0, EmilyClothingGift.PIECES)
                .filter(i -> (packet.remaining() & (1 << i)) != 0).boxed().toList();
        mc.setScreen(new CutsceneGiftOverflowScreen(Component.translatable("stardewcraft.snail.inventory_full"),
                indices.stream().map(EmilyClothingGift::piece).toList(), cell -> PacketDistributor.sendToServer(
                new EmilyOutfitWindow.Collect(packet.session(), cell < 0 ? -1 : indices.get(cell)))));
    }
}
