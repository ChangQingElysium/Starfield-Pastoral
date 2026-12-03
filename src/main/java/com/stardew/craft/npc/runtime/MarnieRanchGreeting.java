package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The two ranch schedule stops on source row 14 lie on different MC rows. */
public final class MarnieRanchGreeting {
    private MarnieRanchGreeting() {}

    public static void onEnter(ServerPlayer player) {
        var level = player.serverLevel();
        var npc = NpcSpawnManager.getTrackedNpc(level, "marnie");
        if (npc == null || !npc.isAlive()) return;
        var counter = NpcRoutePlanner.pointFromConfig(level, "marnie_animalshop_counter", null);
        var greenRain = NpcRoutePlanner.pointFromConfig(level, "marnie_ranch_green_rain", null);
        if (counter == null || greenRain == null || !onGreetingRow(npc.position(), counter, greenRain)) return;
        int points = NpcFriendshipDataManager.get(level).getPointsForNpc(player.getUUID(), "marnie");
        String line = roll(level.random, points, WeatherManager.isRaining(level, player.blockPosition()));
        if (line == null) return;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var text = Component.translatable("stardewcraft.npc.marnie.ranch_greeting." + line,
                player.getGameProfile().getName(), farm == null ? "" : farm.getFarmName());
        PacketDistributor.sendToPlayer(player, new NpcSpeechBubblePayload(npc.getId(), text, 60));
    }

    static boolean onGreetingRow(Vec3 position, Vec3 counter, Vec3 greenRain) {
        var row = greenRain.subtract(counter);
        double fraction = row.lengthSqr() == 0 ? 0 : position.subtract(counter).dot(row) / row.lengthSqr();
        var closest = counter.add(row.scale(com.stardew.craft.port.PortJava.clamp(fraction, 0, 1)));
        return closest.distanceToSqr(position) < .75 * .75;
    }

    static String roll(RandomSource random, int points, boolean raining) {
        if (!random.nextBoolean()) return null;
        String line = switch (random.nextInt(5)) {
            case 0 -> "hello";
            case 1 -> "howdy";
            case 2 -> points >= 1250 ? "friend" : "supplies";
            case 3 -> raining ? "rain" : "weather";
            default -> "farm";
        };
        return random.nextDouble() < .001 ? "lewis" : line;
    }
}
