package com.stardew.craft.shop;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.player.HatShopAchievements;
import net.minecraft.core.BlockPos;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.server.level.ServerPlayer;

/** Serving window beneath the H-A-T banners in the shipped Cindersap Forest hut. */
public final class HatMouseShop {
    public static final String ID = "HatMouse";
    private static final BlockPos MIN = new BlockPos(-146, 64, 130);
    private static final BlockPos MAX = new BlockPos(-145, 66, 130);
    private static final BlockPos MOUSE_SIGN = new BlockPos(-144, 66, 131);

    private HatMouseShop() {}

    public static boolean isWindow(ServerPlayer player, BlockPos pos) {
        return player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && (pos.equals(MOUSE_SIGN) || (pos.getX() >= MIN.getX() && pos.getX() <= MAX.getX()
                && pos.getY() >= MIN.getY() && pos.getY() <= MAX.getY() && pos.getZ() == MIN.getZ()));
    }

    public static boolean canTrade(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || !player.isAlive() || player.isSpectator()
                || !HatMouseEntity.unlocked(player)) return false;
        if (PortEntities.canInteractWithBlock(player, MOUSE_SIGN, 0)) return true;
        for (var pos : BlockPos.betweenClosed(MIN, MAX)) {
            if (PortEntities.canInteractWithBlock(player, pos, 0)) return true;
        }
        return false;
    }

    public static boolean interact(ServerPlayer player, BlockPos pos) {
        if (!isWindow(player, pos) || !PortEntities.canInteractWithBlock(player, pos, 0) || player.isSpectator()) return false;
        HatShopAchievements.refresh(player);
        if (canTrade(player)) ShopService.open(player, ID);
        else ObjectDialogueService.show(player, "stardewcraft.shop.hat_mouse.abandoned");
        return true;
    }
}
