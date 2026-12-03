package com.stardew.craft.telephone;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.MarlonService;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.weather.WeatherManager;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class GuildTelephone {
    private static final Map<ServerPlayer, Call> CALLS = new WeakHashMap<>();
    private static final int[] BUTTON_TICKS = {24, 27, 32, 37, 41, 45, 48};
    private enum Phase { NUMBER, DIALING, GREETING, OPTIONS, QUOTE, END, SILENT_END, RECOVERY }
    private static final class Call {
        final UUID id = UUID.randomUUID();
        final GlobalPos phone;
        ShopPhoneCalls.Number number;
        Phase phase = Phase.NUMBER;
        Call(ServerPlayer player, BlockPos pos) {
            phone = GlobalPos.of(player.level().dimension(), pos.immutable());
        }
    }

    private GuildTelephone() {}

    private static boolean hasNumber(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        return data.hasMailFlag("Gil_Telephone") || data.hasMailFlag("Gil_FlameSpirits");
    }

    public static void pickUp(ServerPlayer player, BlockPos pos) {
        CALLS.remove(player);
        sound(player, ModSounds.OPENBOX.get(), 1);
        if (WeatherManager.isGreenRainAt(player.serverLevel(), pos)) {
            ObjectDialogueService.show(player, Component.literal("..................."));
            return;
        }
        var call = new Call(player, pos);
        CALLS.put(player, call);
        var numbers = java.util.Arrays.stream(ShopPhoneCalls.Number.values())
                .filter(n -> n != ShopPhoneCalls.Number.MARLON || hasNumber(player))
                .map(ShopPhoneCalls.Number::npc).toList();
        PacketDistributor.sendToPlayer(player, new GuildPhoneMenu.Open(call.id, pos, true, numbers));
    }

    private static boolean connected(ServerPlayer player, Call call) {
        return call != null && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.level().dimension().equals(call.phone.dimension())
                && PortEntities.canInteractWithBlock(player, call.phone.pos(), 0)
                && player.level().getBlockState(call.phone.pos()).is(ModBlocks.TELEPHONE.get());
    }

    static void answer(ServerPlayer player, UUID id, String choice) {
        var call = CALLS.get(player);
        if (call == null || !call.id.equals(id)) return;
        if ("hangup".equals(choice)) {
            CALLS.remove(player);
            if (connected(player, call) && call.phase != Phase.RECOVERY) sound(player, ModSounds.OPENBOX.get(), 1);
            return;
        }
        if (!connected(player, call)) { CALLS.remove(player); return; }
        if (call.phase == Phase.OPTIONS && ShopPhoneCalls.options(call.number, ShopPhoneCalls.houseTier(player)).contains(choice)) {
            boolean spokenQuote = choice.equals("checkhousecost") || choice.equals("checktoolcost") && ShopPhoneCalls.toolInProgress(player);
            call.phase = spokenQuote ? Phase.END : Phase.QUOTE;
            ShopPhoneCalls.quote(player, call.number, choice);
            return;
        }
        if (call.phase != Phase.NUMBER) return;
        for (var number : ShopPhoneCalls.Number.values()) if (number.npc().equals(choice)) call.number = number;
        if (call.number == null || call.number == ShopPhoneCalls.Number.MARLON && !hasNumber(player)) {
            call.number = null;
            return;
        }
        call.phase = Phase.DIALING;
        later(player, call, 10, () -> sound(player, ModSounds.TELEPHONE_DIAL_TONE.get(), 1));
        var digits = new Random(call.number.shop.hashCode());
        for (int tick : BUTTON_TICKS) {
            float pitch = (float) Math.pow(2, (digits.nextInt(9) - 4) / 12.0);
            later(player, call, tick, () -> sound(player, ModSounds.TELEPHONE_BUTTON.get(), pitch));
        }
        later(player, call, 63, () -> sound(player, ModSounds.TELEPHONE_RINGBACK.get(), 1));
        later(player, call, 99, () -> {
            sound(player, ModSounds.BIG_SELECT.get(), 1);
            if (call.number != ShopPhoneCalls.Number.MARLON) {
                call.phase = call.number == ShopPhoneCalls.Number.GUS ? Phase.END : Phase.GREETING;
                ShopPhoneCalls.greet(player, call.number);
                return;
            }
            if (PlayerDataManager.getPlayerData(player).getMailForTomorrow().contains("MarlonRecovery")) {
                call.phase = Phase.SILENT_END;
                speak(player, "pending");
            } else {
                call.phase = Phase.GREETING;
                speak(player, "open");
            }
        });
    }

    private static void later(ServerPlayer player, Call call, int ticks, Runnable action) {
        StardewSimulationTaskScheduler.schedule(player.serverLevel(), ticks, () -> {
            if (CALLS.get(player) == call && connected(player, call)) action.run();
        });
    }

    public static boolean afterDialogue(ServerPlayer player, String npcId) {
        var call = CALLS.get(player);
        if (call == null || call.number == null || !call.number.npc().equals(npcId)) return false;
        if (call.phase == Phase.END || call.phase == Phase.SILENT_END) {
            CALLS.remove(player);
            if (call.phase == Phase.END && connected(player, call)) sound(player, ModSounds.OPENBOX.get(), 1);
            return true;
        }
        if (call.phase != Phase.GREETING) return false;
        if (!connected(player, call)) {
            CALLS.remove(player);
        } else if (call.number != ShopPhoneCalls.Number.MARLON) {
            call.phase = Phase.OPTIONS;
            PacketDistributor.sendToPlayer(player, new GuildPhoneMenu.Open(call.id, call.phone.pos(), false,
                    ShopPhoneCalls.options(call.number, ShopPhoneCalls.houseTier(player))));
        } else if (MarlonService.hasLostItems(player)) {
            call.phase = Phase.RECOVERY;
            MarlonService.openRecoveryShop(player);
        } else {
            call.phase = Phase.SILENT_END;
            speak(player, "nothing_lost");
        }
        return true;
    }

    public static boolean browsingPrices(ServerPlayer player) {
        var call = CALLS.get(player);
        return call != null && call.phase == Phase.QUOTE && connected(player, call);
    }

    public static boolean inRecoveryShop(ServerPlayer player) {
        var call = CALLS.get(player);
        return call != null && call.phase == Phase.RECOVERY && connected(player, call) && hasNumber(player);
    }

    private static void speak(ServerPlayer player, String line) {
        PacketDistributor.sendToPlayer(player, new OpenNpcDialogueScreenPayload(
                "marlon", "stardewcraft.telephone.marlon." + line, 0));
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        player.playNotifySound(sound, SoundSource.BLOCKS, 1, pitch);
    }
}
