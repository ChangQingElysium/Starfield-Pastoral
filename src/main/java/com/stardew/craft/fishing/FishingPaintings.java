package com.stardew.craft.fishing;

import com.stardew.craft.api.v1.internal.farm.StardewFarmLayoutRegistry;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.secretnote.SecretNote25Service;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Data/Locations fishing furniture. A bite can be abandoned, so only the accepted reel sets mail. */
public final class FishingPaintings {
    private static final String BOAT = "gotBoatPainting";
    private static final String VISTA = "gotSpaFishing";

    private static final String KROBUS = "caughtIridiumKrobus";
    private static final ResourceLocation FOREST = ResourceLocation.parse("stardewcraft:forest");

    private FishingPaintings() {}

    public static ItemStack roll(ServerPlayer player, ServerLevel level, BlockPos hook, RandomSource random) {
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension())) return ItemStack.EMPTY;
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = farms.getOwnerAt(hook);
        if (owner != null) {
            var farm = farms.getFarm(owner);
            if (farm != null && farm.contains(hook)
                    && StardewFarmLayoutRegistry.builtinId(FarmType.BEACH).equals(farm.getFarmLayoutId())) {
                // Farm_Beach (23,98) is the angler's tile. beach.schem widens the tunnel lip to three stairs.
                BlockPos feet = player.blockPosition().subtract(farm.getOrigin());
                if (feet.getZ() == 188 && feet.getX() >= 90 && feet.getX() <= 92
                        && (feet.getY() == 24 || feet.getY() == 25)
                        && !PlayerDataManager.getPlayerData(player).hasMailFlag(BOAT)) {
                    return new ItemStack(ModItems.BOAT_PAINTING.get());
                }
            }
            return ItemStack.EMPTY;
        }
        if (isSouthernForestWater(level, hook) && !PlayerDataManager.getPlayerData(player).hasMailFlag(KROBUS)) {
            return ModItems.IRIDIUM_KROBUS.toStack();
        }
        boolean railroad = SecretNote25Service.isSpaPoolHookPosition(hook)
                || StardewLocations.hierarchy(level.dimension().location(), hook).stream()
                .anyMatch(loc -> "railroad".equalsIgnoreCase(loc.ledgerId())
                        || loc.aliases().stream().anyMatch("railroad"::equalsIgnoreCase));
        if (railroad && (!PlayerDataManager.getPlayerData(player).hasMailFlag(VISTA) || random.nextDouble() < 0.08)) {
            return new ItemStack(ModItems.VISTA_PAINTING.get());
        }
        return ItemStack.EMPTY;
    }

    // Forest.tmx rows 109..119 are beyond the sewer bank. The built bank ends at
    // z=133 and its water continues past the logical Forest boundary (z=138).
    // Match the float, including a bobber riding just above the water, not the angler's level.
    private static boolean isSouthernForestWater(ServerLevel level, BlockPos hook) {
        if (hook.getZ() < 141 || hook.getZ() > 151) return false;
        var forest = StardewLocations.get(FOREST).orElse(null);
        if (forest == null || hook.getX() < forest.min().getX() || hook.getX() > forest.max().getX()) return false;
        if (hook.getY() != 59 && hook.getY() != 60) return false;
        return level.getFluidState(hook.atY(59)).is(FluidTags.WATER);
    }

    public static void received(ServerPlayer player, ItemStack stack) {
        String flag;
        if (stack.is(ModItems.BOAT_PAINTING.get())) flag = BOAT;
        else if (stack.is(ModItems.VISTA_PAINTING.get())) flag = VISTA;
        else if (stack.is(ModItems.IRIDIUM_KROBUS.get())) flag = KROBUS;
        else return;
        var data = PlayerDataManager.getPlayerData(player);
        if (!data.hasMailFlag(flag)) {
            data.addMailFlag(flag);
            PlayerDataEventHandler.syncPlayerData(player, data);
        }
    }
}
