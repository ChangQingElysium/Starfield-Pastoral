package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stardew.craft.api.v1.agriculture.StardewCropRuntime;
import com.stardew.craft.block.utility.GardenPotBlock;
import com.stardew.craft.manager.SprinklerManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayerGameMode.class)
abstract class EnricherPlantingMixin {
    // Run after the placement transaction, including permission checks and any mod veto.
    @WrapMethod(method = "useItemOn")
    private InteractionResult stardewcraft$fertilizePlantedSeed(ServerPlayer player, Level level, ItemStack held,
            InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> action) {
        var soil = hit.getBlockPos();
        var root = soil.above();
        var block = level.getBlockState(soil).getBlock();
        boolean bare = !held.isEmpty() && block instanceof FarmBlock && !(block instanceof GardenPotBlock) && level.isEmptyBlock(root);
        var result = action.call(player, level, held, hand, hit);
        if (bare && result.consumesAction() && level instanceof ServerLevel server && !level.isEmptyBlock(root)
                && (level.getBlockState(root).getBlock() instanceof CropBlock || StardewCropRuntime.inspect(level, root) != null)) {
            SprinklerManager.get(server).fertilizeNewSeed(server, player, soil);
        }
        return result;
    }
}
