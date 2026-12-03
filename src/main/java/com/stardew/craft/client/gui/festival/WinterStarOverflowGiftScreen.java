package com.stardew.craft.client.gui.festival;

import com.stardew.craft.client.gui.common.CutsceneGiftOverflowScreen;
import com.stardew.craft.network.payload.WinterStarRecipientThanksClosedPayload;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class WinterStarOverflowGiftScreen extends CutsceneGiftOverflowScreen {
    public WinterStarOverflowGiftScreen(String itemId, int count) {
        super(Component.translatable("stardewcraft.festival.winter_star.inventory_full"),
                List.of(new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(itemId)), count)),
                cell -> PacketDistributor.sendToServer(new WinterStarRecipientThanksClosedPayload()));
    }
}
