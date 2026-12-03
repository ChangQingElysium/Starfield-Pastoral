package com.stardew.craft.cutscene.command;

import com.stardew.craft.blockentity.TrashBinBlockEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Presentation of the loose lid. Staging it never opens the daily loot interaction. */
public record BinLidCommand(BlockPos pos, boolean open) implements EventCommand {
    private static TrashBinBlockEntity bin;
    private static long startTick;
    private static double from;
    private static double to;

    @Override public void start(EventPlayer player) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(pos) instanceof TrashBinBlockEntity target)) return;
        from = fraction(target, 0);
        bin = target;
        startTick = level.getGameTime();
        to = open ? 1 : 0;
    }

    public static double fraction(TrashBinBlockEntity target, float partialTick) {
        if (bin != target || target.getLevel() == null) return 0;
        double t = com.stardew.craft.port.PortJava.clamp((target.getLevel().getGameTime() - startTick + partialTick) / 8.0, 0, 1);
        return from + (to - from) * t * t * (3 - 2 * t);
    }

    public static void clear() {
        bin = null;
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
