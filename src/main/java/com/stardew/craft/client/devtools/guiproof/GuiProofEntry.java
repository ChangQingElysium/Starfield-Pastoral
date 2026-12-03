package com.stardew.craft.client.devtools.guiproof;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * One gallery image: how to build the real screen client-side with sample data, plus optional steps that drive it
 * into the photographed state (scroll, type, open a sub-page) and hooks that seed / restore client caches.
 * Dev-only (see {@link GuiProof#enabled()}).
 */
@OnlyIn(Dist.CLIENT)
public final class GuiProofEntry {
    /** Ticks to wait after the last step before the frame is captured (open animations, font atlas uploads). */
    public static final int DEFAULT_SETTLE_TICKS = 12;

    public record Step(int tick, Consumer<Screen> action) { }

    private final String id;
    private final String screenClass;
    private final Supplier<Screen> factory;
    private final List<Step> steps = new ArrayList<>();
    private final List<Runnable> before = new ArrayList<>();
    private final List<Runnable> after = new ArrayList<>();
    private int settleTicks = DEFAULT_SETTLE_TICKS;

    GuiProofEntry(String id, String screenClass, Supplier<Screen> factory) {
        this.id = id;
        this.screenClass = screenClass;
        this.factory = factory;
    }

    /** Runs {@code action} on the open screen {@code tick} client ticks after it was set (tick 0 = right after init). */
    public GuiProofEntry then(int tick, Consumer<Screen> action) {
        steps.add(new Step(Math.max(0, tick), action));
        steps.sort((a, b) -> Integer.compare(a.tick(), b.tick()));
        return this;
    }

    /** Runs before the factory, e.g. to seed a client cache with sample data. */
    public GuiProofEntry before(Runnable hook) { before.add(hook); return this; }

    /** Runs after the screen was closed (also after failures), e.g. to clear seeded caches. */
    public GuiProofEntry after(Runnable hook) { after.add(hook); return this; }

    public GuiProofEntry settle(int ticks) { settleTicks = Math.max(1, ticks); return this; }

    public String id() { return id; }
    public String screenClass() { return screenClass; }
    Supplier<Screen> factory() { return factory; }
    List<Step> steps() { return steps; }
    List<Runnable> beforeHooks() { return before; }
    List<Runnable> afterHooks() { return after; }

    /** Tick at which the screenshot is taken. */
    int captureTick() {
        int last = steps.isEmpty() ? 0 : steps.get(steps.size() - 1).tick();
        return Math.max(settleTicks, last + settleTicks);
    }
}
