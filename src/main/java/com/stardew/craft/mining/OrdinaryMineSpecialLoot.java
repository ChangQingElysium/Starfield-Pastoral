package com.stardew.craft.mining;

import com.stardew.craft.forge.ForgeRuleService;
import com.stardew.craft.item.weapon.IStardewWeapon;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** MineShaft.getSpecialItemForThisMineLevel; repeated entries preserve the original slot weights. */
public final class OrdinaryMineSpecialLoot {
    public static final String TAG="stardewcraft_mine_special_item";
    private static final String[][] POOLS={
        {"carving_knife","wood_club","sneakers","rubber_boots","small_glow_ring","small_magnet_ring"},
        {"wind_spire","wood_club","sneakers","rubber_boots","small_glow_ring","small_magnet_ring","forest_sword"},
        {"iron_edge","lead_rod","forest_sword","thermal_boots","glow_ring","magnet_ring","wood_mallet"},
        {"lead_rod","wood_mallet","combat_boots","thermal_boots","glow_ring","magnet_ring","shadow_dagger"},
        {"yeti_tooth","yeti_tooth","dark_boots","genie_shoes","burglars_shank","the_slammer","tempered_broadsword","holy_blade"},
        {"shadow_dagger","steel_falchion","dark_boots","genie_shoes","burglars_shank","kudgel","immunity_band","holy_blade"},
        {"wicked_kris","steel_falchion","dark_boots","genie_shoes","burglars_shank","the_slammer","tempered_broadsword","battery_pack","crystal_shoes","curiosity_lure","lucky_ring","immunity_band"}
    };
    public static ItemStack roll(ServerLevel level,int floor,BlockPos pos) {
        return roll(level, floor, pos, null);
    }

    public static ItemStack roll(ServerLevel level, int floor, BlockPos pos, ServerPlayer player) {
        var address=MineFloorAddress.at(pos).onFloor(floor);
        var layout=OrdinaryMineLayout.load(level,address);var origin=layout.origin(address);
        int x=pos.getX()-origin.getX()-layout.tileX,z=pos.getZ()-origin.getZ()-layout.tileZ;
        var random=StardewDeterministicRandom.createFromDoubles(floor,com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay(),x,z*9999.0,0);
        var generation = MineFloorDataManager.get(level).getFloorData(address);
        if (generation != null && generation.difficulty() > 0) return dangerous(level, player, random);
        return ordinary(level, floor, random);
    }

    static ItemStack ordinary(ServerLevel level, int floor, StardewDeterministicRandom random) {
        String[] pool = POOLS[com.stardew.craft.port.PortJava.clamp(floor / 20, 0, POOLS.length - 1)];
        String name = pool[random.nextInt(pool.length)];
        var item = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft", name));
        var stack = new ItemStack(item);
        // MineShaft creates the early forest sword directly. Its later slot rolls a talent.
        if (item instanceof IStardewWeapon && !(floor < 40 && name.equals("forest_sword"))) {
            stack = ForgeRuleService.rollFreshWeapon(stack, random.asMinecraftSource());
        }
        if (name.equals("holy_blade")) {
            var crusader = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(com.stardew.craft.enchantment.StardewEnchantments.CRUSADER);
            stack.enchant(crusader.value(), 1);
        }
        return stack;
    }

    static ItemStack dangerous(ServerLevel level, ServerPlayer player, StardewDeterministicRandom random) {
        if (random.nextDouble() < 0.02) return new ItemStack(ModItems.AUTO_PETTER.get());
        return switch (random.nextInt(7)) {
            case 0 -> ForgeRuleService.rollFreshWeapon(new ItemStack(ModItems.IRIDIUM_NEEDLE.get()), random.asMinecraftSource());
            case 1 -> new ItemStack(ModItems.RADIOACTIVE_BAR.get());
            case 2 -> new ItemStack(ModItems.ENRICHER.get());
            case 3 -> new ItemStack(ModItems.PRESSURE_NOZZLE.get());
            case 4 -> new ItemStack(ModItems.IRIDIUM_BAND.get());
            case 5 -> new ItemStack(ModItems.QI_GEM.get());
            default -> SkullCavernTreasurePool.roll(level.random, player).copyWithCount(1);
        };
    }

}
