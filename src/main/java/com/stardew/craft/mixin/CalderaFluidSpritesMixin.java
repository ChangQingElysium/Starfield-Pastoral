package com.stardew.craft.mixin;

import com.stardew.craft.client.gingerisland.CalderaMelt;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ForgeHooksClient.class, remap=false)
public abstract class CalderaFluidSpritesMixin {
    @Inject(method="getFluidSprites", at=@At("RETURN"), cancellable=true)
    private static void stardewcraft$caldera(BlockAndTintGetter level, BlockPos pos, FluidState state,
                                              CallbackInfoReturnable<TextureAtlasSprite[]> result) {
        int tile = CalderaMelt.tile(level,pos,state);
        if (tile < 0) return;
        var sprites = result.getReturnValue().clone();
        sprites[0] = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).apply(CalderaMelt.TILES[tile]);
        sprites[1] = sprites[0];
        result.setReturnValue(sprites);
    }
}
