package com.stardew.craft.cooking.service;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.utility.CookingPotBlock;
import com.stardew.craft.block.utility.CookoutKitBlock;
import com.stardew.craft.menu.CookingPotMenu;
import com.stardew.craft.network.payload.CookingPotIngredientAvailabilityPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;

import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.Predicate;

public final class CookingPotService {
    public static final String LAST_COOKING_POT_POS_TAG = "stardewcraft_last_cooking_pot_pos";

    private CookingPotService() {
    }

    @SuppressWarnings("null")
    public static void openForPlayer(ServerPlayer player) {
        openForPlayer(player, player.blockPosition());
    }

    @SuppressWarnings("null")
    public static void openForPlayer(ServerPlayer player, BlockPos cookingPotPos) {
        player.getPersistentData().putLong(LAST_COOKING_POT_POS_TAG, cookingPotPos.asLong());
        var level = player.serverLevel();
        Predicate<Player> canCook;
        if (level.getBlockEntity(cookingPotPos) instanceof CookoutKitBlock.Hearth hearth) {
            canCook = hearth::canCook;
        } else if (level.getBlockState(cookingPotPos).getBlock() instanceof CookingPotBlock stove) {
            canCook = visitor -> {
                if (visitor.level() != level || !PortEntities.canInteractWithBlock(visitor, cookingPotPos, 1)) return false;
                var state = level.getBlockState(cookingPotPos);
                return state.is(stove) && state.getValue(CookingPotBlock.PART) == CookingPotBlock.Part.MAIN;
            };
        } else {
            canCook = visitor -> true;
        }
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, actor) -> new CookingPotMenu(containerId, inventory, canCook),
                Component.translatable("stardewcraft.cooking.title")
        ));
        PacketDistributor.sendToPlayer(player, CookingPotIngredientAvailabilityPayload.fromPlayer(player));
    }
}
