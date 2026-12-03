package com.stardew.craft.cutscene.command;

import com.stardew.craft.blockentity.BushBlockEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public record ShakeBushCommand(BlockPos root) implements EventCommand {
    @Override public void start(EventPlayer player) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(root) instanceof BushBlockEntity bush)
            bush.startPresentationShake(level.getGameTime());
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
