package com.stardew.craft.platform.mixin.blockentity.mixin;

import com.stardew.craft.platform.fabric.blockentity.BlockData;
import com.stardew.craft.platform.fabric.data.PersistentEntityDataStorage;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(BlockEntity.class)
public abstract class PersistentBlockDataMixin implements BlockData {
    @Unique private final PersistentEntityDataStorage stardewcraft$persistent = new PersistentEntityDataStorage();
    @Override public CompoundTag stardewcraft$data() {
        return stardewcraft$persistent.get();
    }

    @Inject(method = {"loadCustomOnly", "loadWithComponents"}, at = @At("HEAD"))
    private void stardewcraft$load(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        stardewcraft$persistent.load(data);
    }

    // Chunk saves and custom-only snapshots call saveAdditional independently.
    @ModifyReturnValue(method = {"saveWithoutMetadata", "saveCustomOnly"}, at = @At("RETURN"))
    private CompoundTag stardewcraft$save(CompoundTag data) {
        stardewcraft$persistent.save(data);
        return data;
    }
}
