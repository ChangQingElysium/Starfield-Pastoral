package com.stardew.craft.mixin;

import com.stardew.craft.npc.runtime.NpcRestCollision;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An unloaded chunk's sections leave the world: invalidate any NPC collision cached against them. */
@Mixin(LevelChunk.class)
abstract class NpcRestChunkUnloadMixin {
    @Inject(method = "setLoaded", at = @At("HEAD"))
    private void stardewcraft$invalidateRestCollision(boolean loaded, CallbackInfo callback) {
        if (loaded) return;
        for (LevelChunkSection section : ((LevelChunk) (Object) this).getSections()) {
            if (section != null) ((NpcRestCollision.SectionWrites) (Object) section).stardewcraft$invalidate();
        }
    }
}
