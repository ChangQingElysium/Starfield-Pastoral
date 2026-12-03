package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WitchShrineBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.RequestNpcFriendshipOverviewPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.ServerRealTickTaskScheduler;
import com.stardew.craft.world.WitchArea;
import com.stardew.craft.world.WitchAreaService;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import com.stardew.craft.network.payload.NightShrineConfirmation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

public final class MarriageMemoryShrine {
    private record Offering(UUID token, BlockPos pos) {}
    private static final Map<ServerPlayer, Offering> offers = new WeakHashMap<>();

    private MarriageMemoryShrine() {}

    private static boolean inReach(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        return level.dimension() == ModDimensions.STARDEW_VALLEY && player.isAlive() && !player.isSpectator()
                && WitchArea.isInHut(player.blockPosition()) && PortEntities.canInteractWithBlock(player, pos, 1)
                && state.is(ModBlocks.WITCH_MEMORY_SHRINE.get())
                && WitchAreaService.MEMORY_SHRINE.equals(((WitchShrineBlock) state.getBlock()).findMainPos(level, pos, state));
    }

    public static void ask(ServerPlayer player, BlockPos pos) {
        if (!inReach(player, pos)) return;
        var offer = new Offering(UUID.randomUUID(), pos.immutable());
        offers.put(player, offer);
        FarmerProposalWindow.open(player, offer.token, Component.translatable("stardewcraft.family.memory.offering"), false);
    }

    static boolean answer(ServerPlayer player, UUID token, boolean yes) {
        var offer = offers.get(player);
        if (offer == null || !offer.token.equals(token)) return false;
        offers.remove(player);
        FarmerProposalWindow.close(player, token);
        var level = player.serverLevel();
        var friendships = NpcFriendshipDataManager.get(level);
        if (!yes || !inReach(player, offer.pos) || !friendships.hasDivorced(player.getUUID())) return true;
        if (!PlayerStardewDataAPI.removeMoney(player, 30_000)) {
            ObjectDialogueService.show(player, "stardewcraft.witch_hut.night_terrors.no_offering");
            return true;
        }
        int count = friendships.forgetFormerSpouses(player.getUUID());
        PlayerStardewDataAPI.incrementStat(player, "exMemoriesWiped", count);
        RequestNpcFriendshipOverviewPayload.sendOverviewTo(player);
        var shrine = WitchAreaService.MEMORY_SHRINE;
        level.playSound(null, shrine, ModSounds.FIREBALL.get(), SoundSource.BLOCKS, 1, 1);
        ServerRealTickTaskScheduler.schedule(level.getServer(), 10, () ->
                level.playSound(null, shrine, ModSounds.DEBUFF_HIT.get(), SoundSource.BLOCKS, 1, 1));
        NightShrineConfirmation.showRitual(player, NightShrineConfirmation.Effect.MEMORY);
        player.server.getPlayerList().broadcastSystemMessage(Component.translatable("stardewcraft.family.memory.chat", player.getDisplayName()), false);
        return true;
    }
}
