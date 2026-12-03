package com.stardew.craft.world;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WitchShrineBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.NightShrineConfirmation;
import com.stardew.craft.sound.ModSounds;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** EvilShrineRight changes the offering farmer's team setting. */
public final class NightTerrorsShrine {
    public static final String TEXT = "stardewcraft.witch_hut.night_terrors.";
    private static final ResourceLocation BUN = new ResourceLocation(StardewCraft.MODID, "strange_bun");
    private record Offer(UUID id, UUID farm, BlockPos clicked, boolean enable) {}
    private static final Map<ServerPlayer, Offer> OFFERS = new WeakHashMap<>();

    private NightTerrorsShrine() {}

    private static boolean canInspect(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!player.isAlive() || player.isSpectator() || level.dimension() != ModDimensions.STARDEW_VALLEY
                || !WitchArea.isInHut(player.blockPosition()) || !PortEntities.canInteractWithBlock(player, pos, 1.0)) return false;
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.WITCH_NIGHT_TERRORS_SHRINE.get())
                && WitchAreaService.NIGHT_SHRINE.equals(((WitchShrineBlock) state.getBlock()).findMainPos(level, pos, state));
    }

    public static void ask(ServerPlayer player, BlockPos clicked) {
        if (!canInspect(player, clicked)) return;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) return;
        var offer = new Offer(UUID.randomUUID(), farm.getInstanceId(), clicked.immutable(), !farm.spawnsMonstersAtNight());
        OFFERS.put(player, offer);
        PacketDistributor.sendToPlayer(player, new NightShrineConfirmation.Open(offer.id(), offer.enable()));
    }

    public static void confirm(ServerPlayer player, UUID id, boolean yes) {
        var offer = OFFERS.get(player);
        if (offer == null || !offer.id().equals(id)) return;
        OFFERS.remove(player);
        if (!yes || !canInspect(player, offer.clicked())) return;
        var registry = FarmInstanceRegistry.get(player.server);
        var farm = registry.getFarmForPlayer(player.getUUID());
        if (farm == null || !offer.farm().equals(farm.getInstanceId()) || farm.spawnsMonstersAtNight() == offer.enable()) return;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty() || !BUN.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) continue;
            inventory.removeItem(slot, 1);
            inventory.setChanged();
            farm.setNightMonsters(offer.enable());
            registry.setDirty();
            var level = player.serverLevel();
            level.playSound(null, WitchAreaService.NIGHT_SHRINE, ModSounds.FIREBALL.get(), SoundSource.BLOCKS, 1, 1);
            NightShrineConfirmation.showRitual(player, offer.enable()
                    ? NightShrineConfirmation.Effect.NIGHT_ON : NightShrineConfirmation.Effect.NIGHT_OFF);
            var announcement = Component.translatable(TEXT + (offer.enable() ? "activated" : "deactivated"), player.getDisplayName());
            for (var member : player.server.getPlayerList().getPlayers()) {
                if (farm.isFarmer(member.getUUID())) member.sendSystemMessage(announcement);
            }
            return;
        }
        ObjectDialogueService.show(player, TEXT + "no_offering");
    }
}
