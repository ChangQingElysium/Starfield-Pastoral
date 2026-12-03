package com.stardew.craft.world;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.WizardShrineWindow;
import com.stardew.craft.player.*;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class WizardIllusions {
    static final BlockPos ALTAR = WizardBasement.CIRCLE.offset(10, 0, -1);
    private record Visit(UUID token, BlockPos clicked, boolean paid) {}
    private static final Map<ServerPlayer, Visit> visits = new WeakHashMap<>();

    private WizardIllusions() {}

    private static boolean inReach(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !player.isAlive() || player.isSpectator()
                || !PortEntities.canInteractWithBlock(player, pos, 1)) return false;
        var state = level.getBlockState(pos);
        var shrine = ModBlocks.WIZARD_ILLUSION_SHRINE.get();
        return state.is(shrine) && ALTAR.equals(shrine.findMainPos(level, pos, state));
    }

    public static void ask(ServerPlayer player, BlockPos pos) {
        if (!inReach(player, pos)) return;
        var visit = new Visit(UUID.randomUUID(), pos.immutable(), false);
        visits.put(player, visit);
        PacketDistributor.sendToPlayer(player, new WizardShrineWindow.Open(visit.token, false));
    }

    public static void answer(ServerPlayer player, UUID token, boolean yes) {
        var visit = visits.get(player);
        if (visit == null || !visit.token.equals(token) || visit.paid) return;
        visits.remove(player);
        if (!yes || !inReach(player, visit.clicked)) return;
        if (!PlayerStardewDataAPI.removeMoney(player, 500)) {
            ObjectDialogueService.show(player, "stardewcraft.wizard_shrine.funds");
            return;
        }
        visits.put(player, new Visit(token, visit.clicked, true));
        PacketDistributor.sendToPlayer(player, new WizardShrineWindow.Open(token, true));
    }

    public static void finish(ServerPlayer player, WizardShrineWindow.Apply change) {
        var visit = visits.get(player);
        if (visit == null || !visit.token.equals(change.id()) || !visit.paid) return;
        visits.remove(player);
        if (!inReach(player, visit.clicked) || !WizardSkinSelection.OPTIONS.contains(change.skin())) return;
        String name = change.name().strip(), favorite = change.favorite().strip();
        if (name.isBlank() || favorite.isBlank() || name.codePoints().anyMatch(Character::isISOControl)
                || favorite.codePoints().anyMatch(Character::isISOControl)) return;
        var data = PlayerDataManager.getPlayerData(player);
        data.setProfile(name, favorite, change.male() ? 0 : 1);
        data.setWizardSkin(change.skin());
        PlayerDataManager.get().setDirty();
        FarmInstanceRegistry.get(player.server).updateOwnerName(player.getUUID(), name);
        PlayerDataEventHandler.syncPlayerData(player, data);
        CosmeticAppearanceSync.broadcast(player, data);
        player.serverLevel().playSound(null, player.blockPosition(), ModSounds.YOBA.get(), SoundSource.PLAYERS, 1, 1);
        player.server.getPlayerList().broadcastSystemMessage(Component.translatable("stardewcraft.wizard_shrine.makeover", name), false);
        PacketDistributor.sendToPlayer(player, new WizardShrineWindow.Flash());
    }
}
