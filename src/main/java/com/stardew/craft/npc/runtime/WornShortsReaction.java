package com.stardew.craft.npc.runtime;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The two silent reactions in NPC.checkAction when the farmer is wearing pants 15. */
public final class WornShortsReaction {
    private WornShortsReaction() {}

    static boolean applies(ServerPlayer player, StardewNpcEntity npc) {
        return ("marnie".equals(npc.getNpcId()) || "lewis".equals(npc.getNpcId()))
                && ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.getId().toString()
                        .equals(PlayerDataManager.getPlayerData(player).getEquippedPants());
    }

    public static boolean isPlaying(StardewNpcEntity npc) {
        return npc.getStagedAnimation().getString("clip").endsWith(".shorts_reaction");
    }

    static void interact(StardewNpcEntity npc, ServerPlayer player) {
        if (!npc.onGround() || !npc.getStagedAnimation().isEmpty() || npc.isPlayingNativeActivity()) return;
        boolean mayor = "lewis".equals(npc.getNpcId());
        npc.facePlayerTemporarily(player, mayor ? 20 : 29, () -> {
            if (!npc.getStagedAnimation().isEmpty()) return;
            String id = npc.getNpcId();
            npc.setStagedAnimation(npc.wearsBeachAttire() ? id + "_beach" : id,
                    "animation." + id + ".shorts_reaction", npc.level().getGameTime());
            if (mayor) npc.getJumpControl().jump();
            npc.playSound(mayor ? ModSounds.BAT_SCREECH.get() : ModSounds.DUST_MEEP.get(), 1, 1);
        });
    }

    public static void tick(StardewNpcEntity npc) {
        if (!isPlaying(npc)) return;
        long age = npc.level().getGameTime() - npc.getStagedAnimation().getLong("start");
        if ("lewis".equals(npc.getNpcId())) {
            if (age >= 20) {
                PacketDistributor.sendToPlayersTrackingEntity(npc, new EmoteBroadcastPayload(npc.getId(), 12));
                cancel(npc);
            }
        } else if (age >= 29) {
            cancel(npc);
        } else if (age == 7 || age == 14 || age == 21) {
            npc.playSound(ModSounds.DUST_MEEP.get(), 1, 1);
        }
    }

    public static void cancel(StardewNpcEntity npc) {
        if (isPlaying(npc)) npc.clearStagedAnimation(npc.getStagedAnimation().getString("clip"));
    }
}
