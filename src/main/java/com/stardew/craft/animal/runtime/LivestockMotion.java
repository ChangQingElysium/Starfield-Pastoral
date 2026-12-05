package com.stardew.craft.animal.runtime;

import com.stardew.craft.model.ModelAnimation;

/** Clip names and durations in the authored rigs. All times below are seconds. */
enum LivestockMotion {
    WHITE_COW(1.8, 1.2, new Herd(1.8, 2.4, 1.4, .9, 1.5), cowActions("idle_lick")),
    BROWN_COW(1.8, 1.2, new Herd(1.8, 2.4, 1.4, .9, 1.5), cowActions("idle_ears")),
    CALF(1.3, 1.1, new Herd(1.2, 2, 1.2, .8, 0), new Action(5, "idle_ears", 1),
            new Action(12, "look", 2), new Action(21, "chew", 1.8), new Action(30, "fly", 1.3), new Action(39, "moo", 1.2)),
    GOAT(1.5, 1.2, new Herd(1.3, 2.15, 1, .8, 1.5), smallRuminantActions()),
    KID(1.5, 1.2, new Herd(1.3, 2.15, .8, .6, 0), smallRuminantActions()),
    SHEEP(1.5, 1.2, new Herd(1.3, 2.15, 1.2, .8, 1.2), smallRuminantActions()),
    LAMB(1.5, 1.2, new Herd(1.3, 2.15, .8, .6, 0), smallRuminantActions()),
    PIG(1.5, 1.2, new Herd(1.3, 2.15, 1.2, .8, 0), pigActions(1.8)),
    PIGLET(1.5, 1.2, new Herd(1.3, 2.15, 1, .6, 0), pigActions(1.6)),
    OSTRICH(.8, 1.3, new Herd(.7, 3.65, 1.2, .8, 0),
            new Action(8, "look", 2.4), new Action(23, "ruffle", 1.4), new Action(39, "call", 1.45)),
    OSTRICH_CHICK(.7, 1.2, new Herd(.6, 3.05, 1, .6, 0),
            new Action(6, "idle_bend", 1), new Action(14, "look", 1.8),
            new Action(25, "ruffle", 1.1), new Action(40, "call", .95)),
    DINOSAUR(1.2, 1.2, .4, 38, new Action(7, "sniff", 1.6),
            new Action(18, "look_left", 1.8), new Action(31, "look_right", 1.8)),
    RABBIT(1.2, 1.2, .4, 38, new Action(7, "listen", 1.8), new Action(17, "sniff", 1.2), new Action(31, "wash", 2)),
    WHITE_HEN(1, 1, 1, 37, new Action(8, "look", 2), new Action(22, "preen", 2), new Action(36, "ruffle", 1)),
    YELLOW_CHICK(.85, .95, 1, 37, new Action(8, "look", 1.5), new Action(22, "chirp", .85), new Action(36, "flutter", 1)),
    BROWN_HEN(1.1, 1.15, 1.4, 38, new Action(8, "look", 1.8), new Action(22, "chirp", 1.3), new Action(36, "flutter", 1.2)),
    BROWN_CHICK(1),
    BLUE_HEN(1.1, 1.15, 1.4, 38, new Action(8, "look", 1.8), new Action(15, "cluck", 1.4),
            new Action(22, "chirp", 1.3), new Action(36, "flutter", 1.2)),
    RESTING_HEN(1.1, 1.15, .4, 38, new Action(8, "look", 1.8), new Action(15, "rest", 1.4),
            new Action(22, "chirp", 1.3), new Action(36, "flutter", 1.2)),
    SHORT_PECK_CHICK(.4),
    DUCK(1.2, 1.2, .4, 38, new Action(8, "look", 2), new Action(18, "preen", 2), new Action(35, "flutter", 1)),
    DUCKLING(1.2, 1.2, .4, 38, new Action(8, "look", 2), new Action(18, "preen", 2),
            new Action(26, "chirp", .85), new Action(35, "flutter", 1));

    private record Action(double start, String clip, double length) {}
    record Herd(double wake, double graze, double walk, double quick, double harvest) {}
    final Herd herd;
    final double transition, pet, eat;

    private static Action[] pigActions(double sniff) {
        return new Action[]{new Action(5, "idle_bend", 1), new Action(12, "chew", 1.6), new Action(19, "sniff", sniff),
                new Action(26, "look", 1.9), new Action(33, "shake", 1.2), new Action(41, "grunt", 1.25)};
    }

    private static Action[] cowActions(String gesture) {
        return new Action[]{new Action(6, gesture, 1), new Action(13, "chew", 2.4), new Action(23, "look", 2.4),
                new Action(33, "fly", 1.8), new Action(41, "moo", 1.5)};
    }

    private static Action[] smallRuminantActions() {
        return new Action[]{new Action(6, "idle_bend", 1), new Action(13, "chew", 1.6), new Action(23, "look", 1.9),
                new Action(33, "shake", 1.2), new Action(41, "bleat", 1.25)};
    }

    // First contact in the authored clip, in server ticks. Ostriches finish lowering
    // their neck before the first peck. Larger livestock hold the first bite longer.
    int biteTicks() {
        return switch (this) {
            case OSTRICH -> 23;
            case OSTRICH_CHICK -> 19;
            case BROWN_HEN, BLUE_HEN -> 8;
            case WHITE_HEN, YELLOW_CHICK, BROWN_CHICK -> 6;
            default -> herd == null ? 4 : 11;
        };
    }

    // Horizontal distance from the feet to the lowered muzzle, in blocks.
    double grazingReach() {
        return switch (this) {
            case OSTRICH -> 1.55;
            case WHITE_COW, BROWN_COW, GOAT, SHEEP, PIG -> 1.1;
            case OSTRICH_CHICK, CALF, KID, LAMB, PIGLET -> .85;
            default -> 0;
        };
    }

    double grazingSeconds() { return herd == null ? eat : herd.graze(); }
    double wakeSeconds() { return herd == null ? transition : herd.wake(); }
    double harvestSeconds() { return herd == null ? 0 : herd.harvest(); }

    private final int cycleTicks;
    private final Action[] actions;

    // Brown, blue, void and golden chicks share the same gestures but peck at different speeds.
    LivestockMotion(double peckSeconds) {
        this(.85, .95, peckSeconds, 38, new Action(8, "look", 1.5), new Action(15, "stretch", 1.4),
                new Action(22, "chirp", .85), new Action(36, "flutter", 1.4));
    }

    LivestockMotion(double transition, double pet, double eat, int cycleSeconds, Action... actions) {
        this(transition, pet, eat, cycleSeconds, null, actions);
    }

    LivestockMotion(double transition, double pet, Herd herd, Action... actions) {
        this(transition, pet, .4, 48, herd, actions);
    }

    LivestockMotion(double transition, double pet, double eat, int cycleSeconds, Herd herd, Action... actions) {
        this.herd = herd;
        this.transition = transition;
        this.pet = pet;
        this.eat = eat;
        this.cycleTicks = cycleSeconds * 20;
        this.actions = actions;
    }

    static LivestockMotion forAnimal(LivestockSpecies species, boolean baby) {
        if (species == LivestockSpecies.WHITE_COW) return baby ? CALF : WHITE_COW;
        if (species == LivestockSpecies.BROWN_COW) return baby ? CALF : BROWN_COW;
        if (species == LivestockSpecies.GOAT) return baby ? KID : GOAT;
        if (species == LivestockSpecies.SHEEP) return baby ? LAMB : SHEEP;
        if (species == LivestockSpecies.PIG) return baby ? PIGLET : PIG;
        if (species == LivestockSpecies.OSTRICH) return baby ? OSTRICH_CHICK : OSTRICH;
        if (species == LivestockSpecies.DINOSAUR) return DINOSAUR;
        if (species == LivestockSpecies.RABBIT) return RABBIT;
        if (species == LivestockSpecies.DUCK) return baby ? DUCKLING : DUCK;
        if (species == LivestockSpecies.WHITE_CHICKEN) return baby ? YELLOW_CHICK : WHITE_HEN;
        if (species == LivestockSpecies.BROWN_CHICKEN) return baby ? BROWN_CHICK : BROWN_HEN;
        if (species == LivestockSpecies.BLUE_CHICKEN) return baby ? SHORT_PECK_CHICK : BLUE_HEN;
        if (species == LivestockSpecies.VOID_CHICKEN || species == LivestockSpecies.GOLDEN_CHICKEN)
            return baby ? SHORT_PECK_CHICK : RESTING_HEN;
        return null;
    }

    ModelAnimation idle(double tick, int seed) {
        double time = ((tick + Math.floorMod(seed, cycleTicks)) % cycleTicks) / 20;
        for (var action : actions) {
            double elapsed = time - action.start;
            if (elapsed >= 0 && elapsed < action.length) return ModelAnimation.at(action.clip, elapsed);
        }
        return ModelAnimation.loop("idle").withTime(time);
    }

    boolean ostrich() { return this == OSTRICH || this == OSTRICH_CHICK; }

    ModelAnimation ostrichFeed(double seconds, boolean repeat) {
        double bend = this == OSTRICH ? 1 : .8;
        if (seconds < bend) return ModelAnimation.at("lower", seconds);
        double peck = seconds - bend;
        if (repeat || peck < .8) return ModelAnimation.loop("eat").withTime(peck);
        double rise = peck - .8;
        if (rise < bend) return ModelAnimation.at("raise", rise);
        return ModelAnimation.at("swallow", rise - bend);
    }

    // Accumulate cycles so changing speed keeps the supporting foot on the same side.
    double strideBlocks(boolean fast) {
        if (this == OSTRICH) return (fast ? 15 : 11.4) / 16;
        if (this == OSTRICH_CHICK) return (fast ? 8.2 : 5.92) / 16;
        return .625;
    }

    ModelAnimation adultStep(boolean fast, double phase) {
        if (herd != null) return ModelAnimation.loop(fast ? "quick" : "walk")
                .withTime(phase * (fast ? herd.quick() : herd.walk()));
        if (this == DINOSAUR) return ModelAnimation.loop(fast ? "quick" : "walk").withTime(phase * (fast ? .8 : 1.2));
        if (this == DUCK) return ModelAnimation.loop(fast ? "follow" : "walk").withTime(phase * (fast ? .6 : 1));
        if (this == WHITE_HEN) return ModelAnimation.loop(fast ? "quick" : "walk").withTime(phase);
        return ModelAnimation.loop(fast ? "follow" : "walk").withTime(phase * (fast ? .5 : .8));
    }
}
