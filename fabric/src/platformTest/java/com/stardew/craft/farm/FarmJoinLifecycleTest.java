package com.stardew.craft.farm;

import static org.junit.jupiter.api.Assertions.*;

import com.stardew.craft.item.cosmetic.StartingClothing;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedPlayerList;
import net.minecraft.server.players.PlayerList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FarmJoinLifecycleTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }
    @AfterEach void clear() { FarmJoinManager.onServerStopped(null); }

    @Test void stoppingAnIntegratedServerDoesNotCarryRequestsIntoAnotherLanWorld() throws Exception {
        UUID applicant = UUID.randomUUID();
        pending().put(applicant, new FarmJoinManager.JoinRequest(applicant, "Old", UUID.randomUUID(), 120000,
                StartingClothing.DEFAULT_SHIRT, StartingClothing.DEFAULT_PANTS));
        assertTrue(FarmJoinManager.hasPending(applicant));
        FarmJoinManager.onServerStopped(null);
        assertFalse(FarmJoinManager.hasPending(applicant)); assertNull(FarmJoinManager.getPending(applicant));
    }

    @Test void expiryRunsWithoutAnotherRequestAndDoesNotTouchOtherApplicants() throws Exception {
        var server = allocate(DedicatedServer.class); var players = allocate(DedicatedPlayerList.class);
        field(PlayerList.class, "playersByUUID").set(players, new HashMap<>());
        server.setPlayerList(players); field(MinecraftServer.class, "tickCount").setInt(server, 6020);
        UUID expired = UUID.randomUUID(), current = UUID.randomUUID();
        pending().put(expired, new FarmJoinManager.JoinRequest(expired, "Expired", UUID.randomUUID(), 0,
                StartingClothing.DEFAULT_SHIRT, StartingClothing.DEFAULT_PANTS));
        pending().put(current, new FarmJoinManager.JoinRequest(current, "Current", UUID.randomUUID(), 20,
                StartingClothing.DEFAULT_SHIRT, StartingClothing.DEFAULT_PANTS));
        FarmJoinManager.tick(new com.stardew.craft.platform.fabric.event.ServerTickEvent.Post(() -> true, server));
        assertFalse(FarmJoinManager.hasPending(expired)); assertTrue(FarmJoinManager.hasPending(current));
    }

    @SuppressWarnings("unchecked") private static Map<UUID, FarmJoinManager.JoinRequest> pending() throws Exception {
        return (Map<UUID, FarmJoinManager.JoinRequest>) field(FarmJoinManager.class, "pendingRequests").get(null);
    }
    private static java.lang.reflect.Field field(Class<?> owner, String name) throws Exception {
        var field = owner.getDeclaredField(name); field.setAccessible(true); return field;
    }
    private static <T> T allocate(Class<T> type) throws Exception {
        var allocator = Class.forName("sun.misc.Unsafe"); var field = allocator.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return type.cast(allocator.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
    }
}
