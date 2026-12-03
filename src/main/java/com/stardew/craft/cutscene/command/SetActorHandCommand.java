package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.util.function.Supplier;

/** Changes the prop in a local actor's hand without touching the participant's inventory. */
public record SetActorHandCommand(String actorTag, Supplier<ItemStack> prop) implements EventCommand {
    public SetActorHandCommand(String actorTag, ResourceLocation item) {
        this(actorTag, () -> BuiltInRegistries.ITEM.get(item).getDefaultInstance());
    }

    @Override
    public void start(EventPlayer player) {
        var actor = player.getActor(actorTag);
        if (actor != null) {
            actor.setItemSlot(EquipmentSlot.MAINHAND, prop.get().copyWithCount(1));
        }
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
