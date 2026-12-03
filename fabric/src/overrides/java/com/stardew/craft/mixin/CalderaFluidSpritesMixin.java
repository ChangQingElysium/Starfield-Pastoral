// Upstream-SHA256: d327c8bbc9335a9b25959c0047b3a23eaa9a3e881c1ad5f7d1ca3b539133f2e8
package com.stardew.craft.mixin;

import com.stardew.craft.client.gingerisland.CalderaMelt;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.fabricmc.fabric.impl.client.rendering.fluid.FluidRenderHandlerRegistryImpl$LavaRenderHandler", remap=false)
public abstract class CalderaFluidSpritesMixin {
    @Inject(method="getFluidSprites", at=@At("RETURN"), cancellable=true)
    private void stardewcraft$caldera(BlockAndTintGetter level, BlockPos pos, FluidState state,
                                              CallbackInfoReturnable<TextureAtlasSprite[]> result) {
        int tile = CalderaMelt.tile(level,pos,state);
        if (tile < 0) return;
        var sprites = result.getReturnValue().clone();
        sprites[0] = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(CalderaMelt.TILES[tile]);
        sprites[1] = sprites[0];
        result.setReturnValue(sprites);
    }
}
