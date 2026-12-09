package com.stardew.craft.festival;

import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ActiveFestivalConfirmState {
    @FunctionalInterface
    public interface ReplyHandler {
        void accept(ServerPlayer player, OpenFestivalConfirmPayload.Action action, boolean confirmed);
    }

    private record Pending(ActiveFestivalConfirmState owner, OpenFestivalConfirmPayload.Action action, UUID id) {}

    // A player has a single foreground confirmation screen across all active festivals.
    private static final Map<UUID, Pending> pendingByPlayer = com.stardew.craft.server.ServerScopedState.track(
            "ActiveFestivalConfirmState.pendingByPlayer", new HashMap<>());
    // Festival services keep aliases to these vote sets in static fields, so a stop empties the sets in place.
    private static final java.util.List<ActiveFestivalConfirmState> INSTANCES = new java.util.concurrent.CopyOnWriteArrayList<>();
    static {
        com.stardew.craft.server.ServerScopedState.onStop("ActiveFestivalConfirmState.votes",
                () -> INSTANCES.forEach(ActiveFestivalConfirmState::clearVotes));
    }
    private final ReplyHandler replyHandler;
    private final EnumMap<OpenFestivalConfirmPayload.Action, Set<UUID>> votes = new EnumMap<>(OpenFestivalConfirmPayload.Action.class);
    private final EnumMap<OpenFestivalConfirmPayload.Action, Set<UUID>> voteParticipants = new EnumMap<>(OpenFestivalConfirmPayload.Action.class);

    public ActiveFestivalConfirmState(ReplyHandler replyHandler) {
        this.replyHandler = replyHandler;
        INSTANCES.add(this);
    }

    public Set<UUID> votes(OpenFestivalConfirmPayload.Action action) {
        return votes.computeIfAbsent(action, ignored -> new LinkedHashSet<>());
    }

    public Set<UUID> voteParticipants(OpenFestivalConfirmPayload.Action action) {
        return voteParticipants.computeIfAbsent(action, ignored -> new LinkedHashSet<>());
    }

    /**
     * Casts a vote against the participant snapshot captured by the first voter.
     * Players who join the festival after voting starts do not expand an in-flight vote.
     */
    public VoteProgress castVote(OpenFestivalConfirmPayload.Action action,
                                 UUID voter,
                                 Collection<UUID> onlineParticipants) {
        Set<UUID> participantSnapshot = voteParticipants(action);
        Set<UUID> currentParticipants = onlineParticipants == null
                ? Set.of()
                : new LinkedHashSet<>(onlineParticipants);
        if (participantSnapshot.isEmpty()) {
            participantSnapshot.addAll(currentParticipants);
        }

        Set<UUID> currentVotes = votes(action);
        currentVotes.retainAll(participantSnapshot);
        if (voter != null && participantSnapshot.contains(voter)) {
            currentVotes.add(voter);
        }

        int eligible = 0;
        int accepted = 0;
        for (UUID participant : currentParticipants) {
            if (!participantSnapshot.contains(participant)) {
                continue;
            }
            eligible++;
            if (currentVotes.contains(participant)) {
                accepted++;
            }
        }
        return new VoteProgress(accepted, eligible);
    }

    public record VoteProgress(int votes, int participants) {
        public boolean complete() {
            return participants > 0 && votes >= participants;
        }
    }

    public boolean prompt(ServerPlayer player, OpenFestivalConfirmPayload.Action action) {
        if (player == null || action == null) {
            return false;
        }
        Pending pending = pendingByPlayer.get(player.getUUID());
        if (pending != null && pending.owner() == this && pending.action() == action) {
            return false;
        }
        reprompt(player, action);
        return true;
    }

    public void reprompt(ServerPlayer player, OpenFestivalConfirmPayload.Action action) {
        if (player != null && action != null) {
            PacketDistributor.sendToPlayer(player, openPrompt(player.getUUID(), action));
        }
    }

    OpenFestivalConfirmPayload openPrompt(UUID player, OpenFestivalConfirmPayload.Action action) {
        UUID id = UUID.randomUUID();
        pendingByPlayer.put(player, new Pending(this, action, id));
        return new OpenFestivalConfirmPayload(action, id);
    }

    boolean hasPrompt(UUID player, OpenFestivalConfirmPayload.Action action) {
        Pending pending = pendingByPlayer.get(player);
        return pending != null && pending.owner() == this && pending.action() == action;
    }

    static ActiveFestivalConfirmState consumePrompt(UUID player, OpenFestivalConfirmPayload.Action action, UUID id) {
        Pending pending = pendingByPlayer.get(player);
        if (pending == null || pending.action() != action || !pending.id().equals(id)) {
            return null;
        }
        pendingByPlayer.remove(player);
        return pending.owner();
    }

    public static void answer(ServerPlayer player, OpenFestivalConfirmPayload.Action action, UUID id, boolean confirmed) {
        ActiveFestivalConfirmState owner = consumePrompt(player.getUUID(), action, id);
        if (owner != null) {
            owner.replyHandler.accept(player, action, confirmed);
        }
    }

    static void clearServerPrompts() {
        pendingByPlayer.clear();
    }

    public void clearDialog(OpenFestivalConfirmPayload.Action action) {
        pendingByPlayer.values().removeIf(pending -> pending.owner() == this && pending.action() == action);
    }

    public void clearVote(OpenFestivalConfirmPayload.Action action) {
        if (action == null) {
            return;
        }
        votes(action).clear();
        voteParticipants(action).clear();
    }

    public void clearPlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        clearPlayerDialogs(playerId);
        for (Set<UUID> set : votes.values()) {
            set.remove(playerId);
        }
        for (Set<UUID> set : voteParticipants.values()) {
            set.remove(playerId);
        }
    }

    public void clearPlayerDialogs(UUID playerId) {
        if (playerId == null) {
            return;
        }
        pendingByPlayer.computeIfPresent(playerId, (id, pending) -> pending.owner() == this ? null : pending);
    }

    public void clearDialogs() {
        pendingByPlayer.values().removeIf(pending -> pending.owner() == this);
    }

    public void clearVotes() {
        for (Set<UUID> set : votes.values()) {
            set.clear();
        }
        for (Set<UUID> set : voteParticipants.values()) {
            set.clear();
        }
    }

    public void clearAll() {
        clearDialogs();
        clearVotes();
    }
}
