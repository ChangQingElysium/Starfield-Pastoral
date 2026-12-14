package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

/** A room-local readout of the host farm. The report and introduction both use the same farm. */
public final class PerfectionTracker {
    static final String CAT = "ginger_qi_cat";
    public static final String FIZZ_LETTER = "FizzIntro";
    private static final String KEY = "ginger.perfection.";
    static final StardewFarmPersistentData.Key STATE = StardewFarmPersistentData.register(
            new ResourceLocation("stardewcraft:island_perfection"), 1);
    private static final Map<ServerPlayer, Object> READING = ServerScopedState.track("PerfectionTracker.READING", new HashMap<>());

    private PerfectionTracker() {}

    static void read(ServerPlayer player, BlockPos terminal) {
        if (!atTerminal(player, terminal)) return;
        var level = player.serverLevel();
        var farm = QiWalnutRoom.host(level, terminal).orElse(null);
        // The farm itself (buildings, friendships) is always surveyed in the valley, also from an island instance.
        var valley = level.dimension() == ModDimensions.STARDEW_VALLEY ? level : player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (farm == null || valley == null || READING.containsKey(player)) return;
        Object request = new Object();
        READING.put(player, request);
        PerfectionBuildings.survey(valley, farm).whenComplete((buildings, failure) -> {
            if (!READING.remove(player, request)) return;
            if (player.hasDisconnected() || player.serverLevel() != level || !atTerminal(player, terminal)
                    || QiWalnutRoom.host(level, terminal).filter(host -> host.getInstanceId().equals(farm.getInstanceId())).isEmpty()) return;
            if (failure != null) {
                StardewCraft.LOGGER.error("Could not read placed buildings for {}", farm.getInstanceId(), failure);
                ObjectDialogueService.showWithoutTyping(player, KEY + "read_error");
                return;
            }
            if (farm.isFarmer(player.getUUID())) scheduleIntroduction(player, farm);
            show(player, PerfectionProgress.read(valley, farm, buildings, player.getUUID()), waivers(player.server, farm));
        });
    }

    static void cancel(ServerPlayer player) { READING.remove(player); }

    private static boolean atTerminal(ServerPlayer player, BlockPos pos) {
        return player.isAlive() && !player.isSpectator() && QiWalnutRoom.island(player.serverLevel())
                && PortEntities.canInteractWithBlock(player, pos, .75)
                && isTerminal(player, pos)
                && QiWalnutRoom.inRoom(player.serverLevel(), pos)
                && QiWalnutRoom.inRoom(player.serverLevel(), player.blockPosition())
                && QiWalnutRoom.closedReason(player.serverLevel(), pos) == null;
    }

    private static boolean isTerminal(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof PerfectionTrackerBlock) return true;
        if (!(state.getBlock() instanceof QiRoomPropBlock prop)) return false;
        var main = prop.findMainPos(level, pos, state);
        return main != null && QiWalnutRoom.COMPUTER.equals(main.subtract(IslandInstanceSlots.translation(level, main)));
    }

    private static void show(ServerPlayer player, PerfectionProgress.Report report, int waivers) {
        var page = Component.translatable(KEY + "title");
        for (var row : report.rows()) {
            Component amount = switch (row.entry().format) {
                case COMPLETE -> Component.translatable(row.complete() ? "stardewcraft.ui.yes" : "stardewcraft.ui.no");
                case COUNT -> Component.literal(row.value() + "/" + row.target());
                case PERCENT -> Component.literal(row.percent() + "%");
            };
            page.append("\n").append(Component.translatable(KEY + row.entry().key(), amount));
            if (row.player() != null && !row.player().equals(player.getUUID())) {
                String name = PlayerDisplayName.get(player.server, row.player()).replaceAll("[\\r\\n#^]", " ");
                page.append(" (" + name + ")");
            }
        }
        String language = player.getLanguage().split("_", 2)[0];
        boolean includesWaivers = language.equals("zh") || language.equals("ja") || language.equals("ko");
        int shown = report.percentShown() + (includesWaivers ? waivers : 0);
        Component total = waivers == 0 ? Component.translatable(KEY + "total", shown)
                : Component.translatable(KEY + (waivers == 1 ? "total_one_waiver" : "total_waivers"), shown, waivers);
        page.append("\n\n").append(total);
        ObjectDialogueService.showWithoutTyping(player, page);
        player.playNotifySound(ModSounds.QI_SHOP_OPEN.get(), SoundSource.PLAYERS, 1, 1);
    }

    static int waivers(net.minecraft.server.MinecraftServer server, FarmInstance farm) {
        return StardewFarmPersistentData.read(server, FarmInstanceRegistry.get(server).getRegistryKey(farm), STATE)
                .map(entry -> com.stardew.craft.port.PortJava.clamp(entry.payload().getInt("Waivers"), 0, 100)).orElse(0);
    }

    static void addWaiver(ServerPlayer buyer, FarmInstance farm) {
        var registry = FarmInstanceRegistry.get(buyer.server);
        var payload = StardewFarmPersistentData.read(buyer.server, registry.getRegistryKey(farm), STATE)
                .map(entry -> entry.payload().copy()).orElseGet(CompoundTag::new);
        payload.putInt("Waivers", waivers(buyer.server, farm) + 1);
        StardewFarmPersistentData.write(buyer.server, registry.getRegistryKey(farm), STATE, payload);
    }

    private static void scheduleIntroduction(ServerPlayer player, FarmInstance farm) {
        var registry = FarmInstanceRegistry.get(player.server);
        var owner = registry.getRegistryKey(farm);
        if (owner == null) return;
        CompoundTag data = StardewFarmPersistentData.read(player.server, owner, STATE)
                .map(entry -> entry.payload().copy()).orElseGet(CompoundTag::new);
        if (!data.contains("FizzFirstMorning")) {
            data.putInt("FizzFirstMorning", StardewTimeManager.get().getAbsoluteDay() + 1);
            StardewFarmPersistentData.write(player.server, owner, STATE, data);
        }
    }

    /** Same day on reconnect stays locked; offline members receive the letter at their first later login. */
    public static void deliverIntroduction(ServerPlayer player, int today) {
        var registry = FarmInstanceRegistry.get(player.server);
        for (var farm : registry.getFarmsForPlayer(player.getUUID())) {
            var owner = registry.getRegistryKey(farm);
            if (owner == null || !farm.isFarmer(player.getUUID())) continue;
            boolean due = StardewFarmPersistentData.read(player.server, owner, STATE)
                    .map(value -> value.payload().getInt("FizzFirstMorning"))
                    .filter(day -> day > 0 && today >= day).isPresent();
            if (due && !MailService.hasOrWillReceiveMail(player, FIZZ_LETTER)) {
                MailService.addMail(player, FIZZ_LETTER);
                return;
            }
        }
    }
}
