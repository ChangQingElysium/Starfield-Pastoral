package com.stardew.craft.mixin;

import com.stardew.craft.client.CinemaSiteView;
import com.stardew.craft.communitycenter.CinemaBoxOfficeSite;
import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientLevel.class)
abstract class ClientCinemaSiteMixin implements CinemaSiteView {
    @Unique private Site stardewcraft$openSite = Site.NONE;

    @Unique private boolean stardewcraft$openDoor;
    @Override public void stardewcraft$cinemaSite(Site site, boolean opened) {
        stardewcraft$openSite = site;
        stardewcraft$openDoor = opened;
    }

    // Keep ordinary chunk deltas and the server's post-click block correction in the same personal view.
    @ModifyVariable(method = "setServerVerifiedBlockState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private BlockState stardewcraft$visibleCinemaCell(BlockState actual, BlockPos pos, BlockState incoming, int flags) {
        if (stardewcraft$openSite == Site.NONE) return actual;
        var porch = CinemaBoxOfficeSite.at(pos);
        return porch == null ? actual : porch.visible(stardewcraft$openSite, pos, actual, stardewcraft$openDoor);
    }
}
