package com.stardew.craft.mixin;

import java.util.Collection;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public interface CabinRenderSectionAccessor {
    @Invoker("updateGlobalBlockEntities")
    void stardewcraft$releaseGlobalEntities(Collection<BlockEntity> entities);
}
