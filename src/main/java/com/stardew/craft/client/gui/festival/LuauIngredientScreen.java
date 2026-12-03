package com.stardew.craft.client.gui.festival;

import com.stardew.craft.festival.LuauFestivalService;
import com.stardew.craft.network.payload.FestivalConfirmPayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload.Action;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;

public final class LuauIngredientScreen extends FestivalInventorySelectionScreen {
    private final UUID prompt;

    public LuauIngredientScreen(UUID prompt) {
        super(Component.translatable("message.stardewcraft.festival.luau.select_ingredient"));
        this.prompt = prompt;
    }

    @Override protected boolean selectable(ItemStack stack) { return LuauFestivalService.canAddToSoup(stack); }
    @Override protected boolean acceptsButton(int button) { return button == 0 || button == 1; }
    @Override protected void choose(int slot) {
        PacketDistributor.sendToServer(new FestivalConfirmPayload(Action.LUAU_ADD_SOUP, prompt, true, slot));
    }
    @Override public void onClose() {
        PacketDistributor.sendToServer(new FestivalConfirmPayload(Action.LUAU_ADD_SOUP, prompt, false));
        super.onClose();
    }
}
