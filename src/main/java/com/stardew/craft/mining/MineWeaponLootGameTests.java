package com.stardew.craft.mining;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.combat.WeaponForgeData;
import com.stardew.craft.combat.WeaponStats;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_ordinary_mine")
@PrefixGameTestTemplate(false)
public final class MineWeaponLootGameTests {
    // Source fixtures use DaysPlayed 24 and source tile Y=7.
    private static StardewDeterministicRandom sourceRoll(int floor, int tileX) {
        return StardewDeterministicRandom.createFromDoubles(floor, 24, tileX, 7 * 9999, 0);
    }

    private static String talents(ItemStack stack) {
        return WeaponForgeData.read(stack).dragonToothEnchantment();
    }

    @GameTest(templateNamespace = "stardewcraft_ordinary_mine", template = "ring_utilities")
    public static void dangerousNeedleCarriesSourceTalents(GameTestHelper test) {
        var level = test.getLevel();
        var plain = OrdinaryMineSpecialLoot.dangerous(level, null, sourceRoll(18, 5));
        var critical = OrdinaryMineSpecialLoot.dangerous(level, null, sourceRoll(18, 34));
        var swift = OrdinaryMineSpecialLoot.dangerous(level, null, sourceRoll(18, 88));
        test.assertTrue(plain.is(ModItems.IRIDIUM_NEEDLE.get()) && talents(plain).isEmpty(), "Unenchanted needle");
        test.assertTrue(critical.is(ModItems.IRIDIUM_NEEDLE.get()) && talents(critical).equals("crit_power:1")
                && WeaponStats.fromItemStack(critical).getCritPowerMultiplierBonus() == 0.5F, "Critical power");
        var restored = PortItemStacks.parseOptional(level.registryAccess(), (net.minecraft.nbt.CompoundTag) com.stardew.craft.port.PortItemStacks.save(swift, level.registryAccess()));
        test.assertTrue(restored.is(ModItems.IRIDIUM_NEEDLE.get()) && talents(restored).equals("lightweight:2;speed:4")
                && WeaponStats.fromItemStack(restored).getWeaponSpeedMultiplier() == 0.4F, "Speed and weight after load");
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ordinary_mine", template = "ring_utilities")
    public static void ordinaryWeaponSlotsKeepTheirExceptions(GameTestHelper test) {
        var level = test.getLevel();
        var early = OrdinaryMineSpecialLoot.ordinary(level, 23, sourceRoll(23, 51));
        var late = OrdinaryMineSpecialLoot.ordinary(level, 43, sourceRoll(43, 23));
        test.assertTrue(early.is(ModItems.FOREST_SWORD.get()) && talents(early).isEmpty(), "Early forest sword rolled talents");
        test.assertTrue(late.is(ModItems.FOREST_SWORD.get()) && talents(late).equals("lightweight:4;crit:1"), "Later forest sword");
        var holy = OrdinaryMineSpecialLoot.ordinary(level, 83, sourceRoll(83, 41));
        test.assertTrue(holy.is(ModItems.HOLY_BLADE.get()) && StardewEnchantments.has(holy, StardewEnchantments.CRUSADER)
                && talents(holy).equals("lightweight:5;attack:1"), "Crusader and innate talents must coexist");
        var hammer = OrdinaryMineSpecialLoot.ordinary(level, 84, sourceRoll(84, 19));
        test.assertTrue(hammer.is(ModItems.THE_SLAMMER.get()) && talents(hammer).equals("speed:5"), "Source club roll level");
        test.succeed();
    }
}
