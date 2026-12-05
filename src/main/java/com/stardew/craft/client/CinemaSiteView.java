package com.stardew.craft.client;

import com.stardew.craft.communitycenter.TownExterior;
import net.minecraft.core.BlockPos;

public interface CinemaSiteView {
    void stardewcraft$wallPrint(BlockPos root, int film);
    boolean stardewcraft$ownsExterior(BlockPos pos);
    void stardewcraft$cinemaSite(TownExterior.View view, long chunk);
}
