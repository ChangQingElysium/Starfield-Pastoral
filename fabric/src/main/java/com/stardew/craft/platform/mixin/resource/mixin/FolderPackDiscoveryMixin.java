package com.stardew.craft.platform.mixin.resource.mixin;

import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.resource.AddPackFindersEvent;
import java.util.function.Consumer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FolderRepositorySource.class)
abstract class FolderPackDiscoveryMixin {
    @Shadow @Final private PackType packType;

    @Inject(method = "loadPacks", at = @At("RETURN"))
    private void stardewcraft$discoverLocalPacks(Consumer<Pack> output, CallbackInfo ci) {
        FabricEvents.MOD.post(new AddPackFindersEvent(packType, output));
    }
}
