package com.stardew.craft.mixin;

import com.stardew.craft.client.texture.CompactBlockAtlas;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(SpriteLoader.class)
abstract class CompactBlockAtlasMixin {
    @Shadow @Final private ResourceLocation location;
    @Shadow @Final private int maxSupportedTextureSize;

    @ModifyVariable(method = "stitch", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private List<SpriteContents> stardewcraft$fitBlockAtlas(List<SpriteContents> sprites) {
        if (maxSupportedTextureSize >= 16384 || !InventoryMenu.BLOCK_ATLAS.equals(location)) return sprites;
        return CompactBlockAtlas.fit(sprites, maxSupportedTextureSize);
    }
}
