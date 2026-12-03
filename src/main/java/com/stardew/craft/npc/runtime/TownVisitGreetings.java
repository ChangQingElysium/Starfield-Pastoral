package com.stardew.craft.npc.runtime;

import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.player.PlayerDisplayName;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** GameLocation.setUpLocationSpecificFlair, after the visitor has crossed the public doorway. */
public final class TownVisitGreetings {
    private TownVisitGreetings() {}

    public static void onEnter(ServerPlayer visitor, String room) {
        String resident = switch (room) {
            case "clinic" -> "maru";
            case "leah_cottage" -> "leah";
            case "elliott_cabin" -> "elliott";
            default -> null;
        };
        if (resident == null) return;
        var level = visitor.serverLevel();
        var npc = NpcSpawnManager.getTrackedNpc(level, resident);
        if (npc == null || !room.equals(InteriorRegionRegistry.fixedInteriorIdAt(npc.blockPosition()))) return;
        var relationship = NpcFriendshipDataManager.get(level).get(visitor.getUUID(), resident);
        if (relationship != null && relationship.isDivorced()) return;

        String prefix = "stardewcraft.npc." + resident + ".visit.";
        Component greeting;
        if (resident.equals("maru")) {
            if (!level.random.nextBoolean()) return;
            int line = 1 + level.random.nextInt(5);
            greeting = relationship != null && relationship.weddingDay() > 0
                    ? Component.translatable(prefix + "spouse").withStyle(style -> style.withColor(0xFF0000))
                    : Component.translatable(prefix + line);
        } else {
            var here = npc.blockPosition();
            var there = visitor.blockPosition();
            boolean walking = npc.isWalking();
            if ((walking || !npc.isPlayingNativeActivity()) && Math.abs(here.getX() - there.getX()) <= 15
                    && Math.abs(here.getZ() - there.getZ()) <= 15) {
                npc.facePlayerTemporarily(visitor, walking ? 30 : 60, null);
            }
            greeting = Component.translatable(prefix + (1 + level.random.nextInt(3)),
                    PlayerDisplayName.get(visitor));
        }
        PacketDistributor.sendToPlayer(visitor, new NpcSpeechBubblePayload(npc.getId(), greeting, 60));
    }
}
