// Upstream-SHA256: b309be4dbd8ff5f6af5773501a3b4c6bb22dbd03c51d0703b0d9af49aea8ec01
package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import com.stardew.craft.item.LegacyMapFixtureItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Raises the ItemStack CODEC "count" range from [1, 99] to [1, 999].
 *
 * Vanilla builds ItemStack.CODEC via ExtraCodecs.intRange(1, 99) for the "count" field.
 * This range is used during validation (e.g. validatedStreamCodec re-encodes with ItemStack.CODEC),
 * and will otherwise disconnect clients when counts exceed 99.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackCodecCountRangeMixin {

    @ModifyExpressionValue(method = "<clinit>", at = {
            @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;lazyInitialized(Ljava/util/function/Supplier;)Lcom/mojang/serialization/Codec;", ordinal = 0),
            @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;lazyInitialized(Ljava/util/function/Supplier;)Lcom/mojang/serialization/Codec;", ordinal = 1)
    }, require = 2)
    private static Codec<ItemStack> stardewcraft$readMapProps(Codec<ItemStack> codec) {
        return LegacyMapFixtureItem.readOldStacks(codec);
    }

    @ModifyArg(
            method = "method_57371(Lcom/mojang/serialization/codecs/RecordCodecBuilder$Instance;)Lcom/mojang/datafixers/kinds/App;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/ExtraCodecs;intRange(II)Lcom/mojang/serialization/Codec;"
        ),
        index = 1
    )
    private static int stardewcraft$raiseItemStackCodecMaxCount(int max) {
    return max == 99 ? 999 : max;
    }
}
