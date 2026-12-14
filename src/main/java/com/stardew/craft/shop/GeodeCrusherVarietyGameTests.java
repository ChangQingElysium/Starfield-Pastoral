package com.stardew.craft.shop;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Object.OutputGeodeCrusher rolls from GeodesCracked, which the machine increments on every load. */
@GameTestHolder("stardewcraft_farm_debris")
@PrefixGameTestTemplate(false)
public final class GeodeCrusherVarietyGameTests {
    @GameTest(template = "ring_utilities")
    public static void crushingTheSameGeodeKindYieldsVariedTreasure(GameTestHelper h) {
        var level = h.getLevel();
        var geode = new ItemStack(ModItems.GEODE.get());
        var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Crusher"),
                net.minecraft.server.level.ClientInformation.createDefault());
        UUID farmer = player.getUUID();
        var owned = new HashSet<String>();
        var hopper = new HashSet<String>();
        int before = PlayerDataManager.get().getOrCreateData(farmer).getStat("GeodesCracked");
        for (int i = 0; i < 12; i++) {
            var out = GeodeLootService.getTreasureForGeodeCrusher(geode, level, farmer, player);
            h.assertTrue(!out.isEmpty(), "Crusher produced nothing");
            owned.add(BuiltInRegistries.ITEM.getKey(out.getItem()) + "x" + out.getCount());
            GeodeLootService.recordGeodeCrushed(farmer, geode);
            var free = GeodeLootService.getTreasureForGeodeCrusher(geode, level, null, player);
            hopper.add(BuiltInRegistries.ITEM.getKey(free.getItem()) + "x" + free.getCount());
        }
        h.assertTrue(PlayerDataManager.get().getOrCreateData(farmer).getStat("GeodesCracked") == before + 12,
                "Loading the crusher did not count cracked geodes");
        h.assertTrue(owned.size() > 2, "Farmer crusher repeats one result: " + owned);
        h.assertTrue(hopper.size() > 2, "Unowned crusher repeats one result: " + hopper);
        h.succeed();
    }
}
