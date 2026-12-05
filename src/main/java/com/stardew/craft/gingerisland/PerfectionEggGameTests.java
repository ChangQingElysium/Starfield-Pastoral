package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.ShopEntryAvailabilityService;
import com.stardew.craft.shop.ShopRegistry;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_animal_care_regressions")
@PrefixGameTestTemplate(false)
public final class PerfectionEggGameTests {
    @GameTest(template = "construction_site")
    public static void memberReceivesPersonalQiUnlockOnlyForTheCelebratingFarm(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var farms = FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var id = UUID.randomUUID();
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "EggMember"));
        var egg = ShopRegistry.get("QiGemShop").items().stream()
                .filter(e -> e.itemId().equals("stardewcraft:golden_egg")).findFirst().orElseThrow();
        farms.createFarm(owner, "First", "First", FarmType.STANDARD);
        try {
            h.assertTrue(farms.addMember(owner, id), "Could not share first farm");
            var pending = new CompoundTag();
            pending.putInt(id.toString(), 1);
            var state = new CompoundTag();
            state.put("EternalMorning", pending);
            StardewFarmPersistentData.write(server, owner, PerfectionTracker.STATE, state);
            PerfectionMorning.login(new PlayerEvent.PlayerLoggedInEvent(player));
            for (int step = 1; step <= 3; step++) {
                player.tickCount += 200;
                PerfectionMorning.tick(new PlayerTickEvent.Post(player));
                h.assertTrue(ShopEntryAvailabilityService.evaluate(player, "QiGemShop", egg).satisfied(),
                        "The member did not receive the personal unlock at announcement step " + step);
            }
            h.assertTrue(!PlayerDataManager.getPlayerData(player).hasMailFlag("Farm_Eternal"),
                    "Member gained a global farm owner flag");
        } finally {
            farms.deleteFarm(owner);
        }
        farms.createFarm(id, "Second", "Second", FarmType.STANDARD);
        try {
            h.assertTrue(!ShopEntryAvailabilityService.evaluate(player, "QiGemShop", egg).satisfied(),
                    "A different farm inherited the previous announcement");
        } finally {
            farms.deleteFarm(id);
        }
        h.succeed();
    }
}
