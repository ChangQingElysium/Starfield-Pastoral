package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.renderer.block.model.multipart.Condition;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(Selector.class)
abstract class MultipartSelectorPredicateMixin {
    @Unique private StateDefinition<Block, BlockState> stardewcraft$definition;
    @Unique private Predicate<BlockState> stardewcraft$predicate;

    // Baking each variant asks the same selector to compile the same property tests again.
    // Keep this on the selector so a resource reload drops it along with the parsed model.
    @WrapOperation(method = "getPredicate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/model/multipart/Condition;getPredicate(Lnet/minecraft/world/level/block/state/StateDefinition;)Ljava/util/function/Predicate;"))
    private synchronized Predicate<BlockState> stardewcraft$reusePredicate(Condition condition,
            StateDefinition<Block, BlockState> definition, Operation<Predicate<BlockState>> original) {
        if (definition == stardewcraft$definition) return stardewcraft$predicate;
        var predicate = original.call(condition, definition);
        if (definition.getOwner().builtInRegistryHolder().key().location().getNamespace().equals(StardewCraft.MODID)) {
            stardewcraft$definition = definition;
            stardewcraft$predicate = predicate;
        }
        return predicate;
    }
}
