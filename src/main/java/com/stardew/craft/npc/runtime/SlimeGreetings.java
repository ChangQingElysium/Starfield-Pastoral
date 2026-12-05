package com.stardew.craft.npc.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmSlimeRange;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.npc.data.NpcCapabilityProfile.Greeting;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** NPC.performTenMinuteUpdate and sayHiTo, for roaming slimes encountered on a resident's route. */
public final class SlimeGreetings {
    private SlimeGreetings() {}

    public static void tenMinutes(MinecraftServer server, int minutes) {
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null || level.players().isEmpty()) return;
        for (var characters : FarmSlimeRange.outdoorCharacters(level)) {
            if (minutes < 18 * 60 && characters.stream().anyMatch(GreenSlimeEntity.class::isInstance))
                greetNearby(level, characters, minutes);
        }
    }

    private static void greetNearby(ServerLevel level, List<Entity> characters, int minutes) {
        for (var actor : characters) {
            if (!(actor instanceof StardewNpcEntity npc) || npc.isInvisible() || !npc.isWalking()) continue;
            var profile = NpcDataRegistry.capabilities().get(npc.getNpcId());
            if (profile == null || profile.greeting() == Greeting.NONE) continue;
            var greeting = profile.greeting();
            var slime = firstSlime(characters, npc);
            if (slime == null || NpcFriendshipDataManager.get(level).spouseOwner(profile.npcId()) != null) continue;
            var random = npc.getRandom();
            if (random.nextDouble() >= greeting.chance) continue;
            speak(level, npc, line(greeting, slime.getName(), minutes, random));
            if (random.nextDouble() < .66) {
                // A slime inherits NPC's adult, outgoing defaults. Freeze the reply at greeting time.
                var reply = line(Greeting.OUTGOING, npc.getName(), minutes, random);
                StardewSimulationTaskScheduler.schedule(level, 20 + random.nextInt(10),
                        () -> speak(level, slime, reply));
            }
        }
    }

    private static GreenSlimeEntity firstSlime(List<Entity> characters, StardewNpcEntity npc) {
        // Utility includes the speaker. An earlier character blocks the greeting.
        var origin = npc.blockPosition();
        var first = characters.stream().filter(actor -> {
            if (Math.abs(actor.getY() - npc.getY()) > 3) return false;
            int x = actor.getBlockX() - origin.getX();
            int z = actor.getBlockZ() - origin.getZ();
            return x * x + z * z <= 16;
        }).findFirst().orElse(null);
        if (!(first instanceof GreenSlimeEntity slime)) return null;
        var facing = npc.getDirection();
        int forward = (slime.getBlockX() - origin.getX()) * facing.getStepX()
                + (slime.getBlockZ() - origin.getZ()) * facing.getStepZ();
        return forward > 0 ? slime : null;
    }

    private static void speak(ServerLevel level, Entity speaker, Component text) {
        if (!speaker.isAlive() || speaker.level() != level) return;
        var bubble = new NpcSpeechBubblePayload(speaker.getId(), text, 60);
        for (var viewer : level.players()) {
            if (viewer.distanceToSqr(speaker) <= 64 * 64 && !ServerCutsceneTracker.isActive(viewer.getUUID())
                    && !ActiveFestivalHandlers.isParticipant(viewer)) PacketDistributor.sendToPlayer(viewer, bubble);
        }
    }

    private static Component line(Greeting style, Component name, int minutes, RandomSource random) {
        return switch (style) {
            case SHY_CHILD -> text(4058);
            case CHILD -> text(4059);
            case SHY -> text(random.nextBoolean() ? 4060 : 4061);
            case NEUTRAL -> {
                if (random.nextDouble() < .33) yield text(4060);
                yield random.nextBoolean() ? text(4071, name) : text(4072);
            }
            case OUTGOING -> {
                if (random.nextDouble() < .33) yield text(4062);
                if (!random.nextBoolean()) yield text(4068, name);
                int time = minutes < 720 ? 4063 : minutes < 1020 ? 4064 : 4065;
                yield text(time).append(", ").append(text(4066, name));
            }
            case NONE -> throw new IllegalArgumentException("Silent character");
        };
    }

    private static MutableComponent text(int sourceId, Object... args) {
        return Component.translatable("stardewcraft.npc.greeting." + sourceId, args);
    }
}
