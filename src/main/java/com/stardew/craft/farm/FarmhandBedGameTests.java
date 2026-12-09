package com.stardew.craft.farm;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.gametest.PetRefinementGameTests.FarmLevel;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhand_bed")
@PrefixGameTestTemplate(false)
public final class FarmhandBedGameTests {
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void eachFarmhandReceivesOneBed(GameTestHelper helper) throws ReflectiveOperationException {
        try (var valley = new FarmLevel(helper)) {
            var level = helper.getLevel();
            var farms = FarmInstanceRegistry.get(level.getServer());
            var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedHost"));
            var first = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedHandA"));
            var second = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedHandB"));
            var farm = farms.createFarm(owner.getUUID(), "Host", "Beds", FarmType.STANDARD);
            try {
                var kit = com.stardew.craft.interior.CrossDimensionTeleporter.class
                        .getDeclaredMethod("createStarterTools", boolean.class);
                kit.setAccessible(true);
                helper.assertTrue(bedsIn((net.minecraft.world.item.ItemStack[]) kit.invoke(null, true)) == 1
                        && bedsIn((net.minecraft.world.item.ItemStack[]) kit.invoke(null, false)) == 0,
                        "Only a farmhand's gift box carries the single bed");
                helper.assertTrue(farms.addMember(owner.getUUID(), first.getUUID())
                        && farms.addMember(owner.getUUID(), second.getUUID()), "Farmhands joined");
                helper.assertTrue(FarmhandBed.isFarmhand(first) && !FarmhandBed.isFarmhand(owner), "Farmhand detection");
                // A farmhand whose box was opened before it carried a bed gets one bed, once.
                for (var player : java.util.List.of(owner, first)) {
                    PlayerDataManager.getPlayerData(player).setStarterToolsGiven(true);
                    FarmhandBed.giveMissed(player);
                    FarmhandBed.giveMissed(player);
                }
                helper.assertTrue(beds(owner) == 0 && beds(first) == 1, "Old farmhand gets exactly one bed, host none");
                // A farmhand whose box is still unopened waits for the box.
                FarmhandBed.giveMissed(second);
                helper.assertTrue(beds(second) == 0, "Unopened gift box still holds the bed");
                FarmhandBed.markReceived(PlayerDataManager.getPlayerData(second));
                PlayerDataManager.getPlayerData(second).setStarterToolsGiven(true);
                FarmhandBed.giveMissed(second);
                helper.assertTrue(beds(second) == 0, "A bed from the box is not given twice");
            } finally {
                farms.deleteFarm(farm.getOwnerUUID());
                for (var player : java.util.List.of(owner, first, second)) {
                    player.getInventory().clearContent();
                    PlayerDataManager.get().removePlayerData(player.getUUID());
                }
            }
        }
        helper.succeed();
    }

    private static int bedsIn(net.minecraft.world.item.ItemStack[] kit) {
        return (int) java.util.Arrays.stream(kit).filter(stack -> stack.is(ModItems.BED_1.get())).count();
    }

    private static int beds(net.minecraft.world.entity.player.Player player) {
        return player.getInventory().countItem(ModItems.BED_1.get());
    }
}
