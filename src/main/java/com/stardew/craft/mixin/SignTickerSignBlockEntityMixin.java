package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.stardew.craft.block.IdleSignTickers;
import java.util.UUID;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers a sign's ticker when it gains an editor and drops it when the editor is cleared. */
@Mixin(SignBlockEntity.class)
public abstract class SignTickerSignBlockEntityMixin {
    @Inject(method = "setAllowedPlayerEditor", at = @At("HEAD"))
    private void stardewcraft$noteEditorChange(UUID editor, CallbackInfo ci, @Share("changed") LocalBooleanRef changed) {
        changed.set((((SignBlockEntity) (Object) this).getPlayerWhoMayEdit() == null) != (editor == null));
    }

    @Inject(method = "setAllowedPlayerEditor", at = @At("TAIL"))
    private void stardewcraft$refreshTicker(UUID editor, CallbackInfo ci, @Share("changed") LocalBooleanRef changed) {
        if (changed.get()) IdleSignTickers.refresh((SignBlockEntity) (Object) this);
    }
}
