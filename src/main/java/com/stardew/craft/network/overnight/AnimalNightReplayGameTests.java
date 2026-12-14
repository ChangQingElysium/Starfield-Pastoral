package com.stardew.craft.network.overnight;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_livestock")
@PrefixGameTestTemplate(false)
public final class AnimalNightReplayGameTests {
    @GameTest(template = "empty", batch = "animal_night_replay")
    public static void windstormSurvivesLogoutAndNetwork(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var context = OvernightSettlementPayload.OvernightContext.unknown().withWindstorm();
        var packet = new OvernightSettlementPayload(List.of(), List.of(), -1, 0, List.of(), context);
        var saved = OvernightSettlementTracker.saveSettlement(packet, registries);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            OvernightSettlementPayload.STREAM_CODEC.encode(buffer, OvernightSettlementTracker.loadSettlement(saved, registries));
            h.assertTrue(OvernightSettlementPayload.STREAM_CODEC.decode(buffer).context().equals(context)
                    && !buffer.isReadable(), "Missed forest windstorm on replay");
        } finally {
            buffer.release();
        }
        saved.getCompound("Context").remove("RaccoonWindstorm");
        h.assertTrue(!OvernightSettlementTracker.loadSettlement(saved, registries).context().windstorm(),
                "Old settlement invented a windstorm");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "animal_night_replay")
    public static void animalLossSurvivesLogoutAndNetwork(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var context = OvernightSettlementPayload.OvernightContext.unknown().withAnimalLoss("小花");
        var packet = new OvernightSettlementPayload(List.of(), List.of(), -1, 0, List.of(), context);
        var saved = OvernightSettlementTracker.saveSettlement(packet, registries);
        var restored = OvernightSettlementTracker.loadSettlement(saved, registries);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            OvernightSettlementPayload.STREAM_CODEC.encode(buffer, restored);
            var decoded = OvernightSettlementPayload.STREAM_CODEC.decode(buffer);
            h.assertTrue(context.equals(decoded.context()) && !buffer.isReadable(), "Lost overnight presentation");
        } finally {
            buffer.release();
        }
        saved.getCompound("Context").remove("LostAnimal");
        h.assertTrue(OvernightSettlementTracker.loadSettlement(saved, registries).context().lostAnimal().isEmpty(),
                "Legacy settlement invented an attack");
        h.succeed();
    }
}
