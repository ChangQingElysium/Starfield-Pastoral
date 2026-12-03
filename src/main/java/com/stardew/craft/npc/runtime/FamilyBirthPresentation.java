package com.stardew.craft.npc.runtime;

import java.util.UUID;

/** Each viewer advances their own birth event. Only replies for this birth may resume its naming screen. */
final class FamilyBirthPresentation {
    enum Phase { INTRO, DIALOGUE, PARTNER_NOTICE, WAIT_FOR_NAME, NAME, WAIT_FOR_SAVE, RETURN }
    final UUID id;
    private final FamilyNightWindow.Kind kind;
    private final long startedAt;
    private long returningAt;
    private Phase phase;

    FamilyBirthPresentation(UUID id, FamilyNightWindow.Kind kind, long now) {
        this.id = id;
        this.kind = kind;
        startedAt = now;
        phase = kind == FamilyNightWindow.Kind.NAME_ENTRY ? Phase.NAME : Phase.INTRO;
    }

    Phase phase() { return phase; }

    boolean revealDialogue(long now) {
        if (phase != Phase.INTRO || now - startedAt <= 1500) return false;
        phase = Phase.DIALOGUE;
        return true;
    }

    void readDialogue(long now) {
        if (phase == Phase.PARTNER_NOTICE) {
            startReturn(now);
            return;
        }
        if (phase != Phase.DIALOGUE) return;
        switch (kind) {
            case NAME -> phase = Phase.NAME;
            case COUPLE_ARRIVAL -> phase = Phase.WAIT_FOR_NAME;
            case NOTICE -> phase = Phase.PARTNER_NOTICE;
            default -> throw new IllegalStateException("Unexpected birth dialogue " + kind);
        }
    }

    void submitted() {
        if (phase == Phase.NAME) phase = Phase.WAIT_FOR_SAVE;
    }

    boolean reply(UUID token, FamilyNightWindow.Kind response, long now) {
        if (!id.equals(token)) return false;
        if (phase == Phase.WAIT_FOR_NAME && response == FamilyNightWindow.Kind.NAME_ENTRY) {
            phase = Phase.NAME;
            return true;
        }
        if ((phase == Phase.WAIT_FOR_NAME || phase == Phase.WAIT_FOR_SAVE) && response == FamilyNightWindow.Kind.CLOSED) {
            startReturn(now);
            return true;
        }
        return false;
    }

    private void startReturn(long now) {
        returningAt = now;
        phase = Phase.RETURN;
    }

    int opacity(long now) {
        if (phase != Phase.RETURN) return 255;
        // ScreenFade.GlobalFadeToClear subtracts 0.02 per update at the original fixed 60 Hz.
        long elapsed = com.stardew.craft.port.PortJava.clamp(now-returningAt,0L,1000L);
        int remainingUpdates = Math.max(0,50 - (int)(elapsed * 60 / 1000));
        return 255 * remainingUpdates / 50;
    }
}
