package com.stardew.craft.client.devtools.guiproof;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Tick-driven shooting sequence: locale -> window size -> GUI scale -> every screen. Each screen is opened, driven by
 * its steps, captured from the main render target after it settled, and closed with setScreen(null). Failures are
 * logged and skipped. Original language, GUI scale, window size/fullscreen and hideGui are restored at the end.
 */
@OnlyIn(Dist.CLIENT)
public final class GuiProofRunner {
    public static final List<String> LOCALES = List.of("en_us", "zh_cn");
    public static final int[] SCALES = {2, 3, 4};
    public static final int[][] SIZES = {{1920, 1080}, {1280, 720}};

    private interface Task { boolean tick(Minecraft mc); }

    private static final Deque<Task> TASKS = new ArrayDeque<>();
    private static Task pendingOpen;
    private static final List<String> FAILURES = new ArrayList<>();
    private static int shots;

    // Combo context shared by the tasks of the current locale/size/scale.
    private static String locale = "", sizeName = "";
    private static boolean skipCombo;

    // Original state.
    private static String origLang;
    private static int origScale;
    private static int origW, origH;
    private static boolean origFullscreen, origHideGui;

    private GuiProofRunner() { }

    public static boolean running() { return !TASKS.isEmpty(); }

    public static void stop() {
        if (TASKS.isEmpty()) return;
        Task restore = TASKS.peekLast();
        TASKS.clear();
        Minecraft.getInstance().setScreen(null);
        if (restore != null) TASKS.add(restore);
    }

    /** Opens one screen on the next tick (the chat screen that ran the command closes first). */
    public static void open(GuiProofEntry entry) {
        pendingOpen = new Task() {
            int t = -1;
            Screen screen;

            @Override public boolean tick(Minecraft mc) {
                t++;
                if (t == 0) {
                    entry.beforeHooks().forEach(Runnable::run);
                    screen = entry.factory().get();
                    mc.setScreen(screen);
                }
                for (GuiProofEntry.Step step : entry.steps()) if (step.tick() == t && mc.screen == screen) step.action().accept(screen);
                return t >= entry.captureTick();
            }
        };
    }

    /** Full matrix (locales x sizes x scales) for the given entries; {@code matrix=false} shoots current settings only. */
    public static void shoot(List<GuiProofEntry> entries, boolean matrix) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        origLang = mc.getLanguageManager().getSelected();
        origScale = mc.options.guiScale().get();
        origFullscreen = window.isFullscreen();
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(window.getWindow(), w, h);
        origW = w[0];
        origH = h[0];
        origHideGui = mc.options.hideGui;
        FAILURES.clear();
        shots = 0;

        TASKS.add(m -> { m.setScreen(null); m.options.hideGui = true; return true; });
        if (!matrix) {
            TASKS.add(m -> {
                locale = origLang;
                sizeName = "current_" + m.getWindow().getWidth() + "x" + m.getWindow().getHeight() + "_gs" + (int) m.getWindow().getGuiScale();
                skipCombo = false;
                return true;
            });
            for (GuiProofEntry e : entries) TASKS.add(shot(e));
        } else {
            for (String lang : LOCALES) {
                TASKS.add(language(lang));
                for (int[] size : SIZES) {
                    TASKS.add(windowSize(size[0], size[1]));
                    for (int scale : SCALES) {
                        TASKS.add(guiScale(scale));
                        for (GuiProofEntry e : entries) TASKS.add(shot(e));
                    }
                }
            }
            TASKS.add(language(origLang));
        }
        TASKS.add(restore());
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (pendingOpen != null) {
            try {
                if (pendingOpen.tick(mc)) pendingOpen = null;
            } catch (Throwable t) {
                GuiProof.LOG.error("[guiproof] open failed", t);
                pendingOpen = null;
            }
        }
        if (TASKS.isEmpty()) return;
        if (mc.player == null) { // world left: abandon, restore what we can
            Task restore = TASKS.peekLast();
            TASKS.clear();
            if (restore != null) try { restore.tick(mc); } catch (Throwable ignored) { }
            return;
        }
        Task task = TASKS.peekFirst();
        boolean done;
        try {
            done = task.tick(mc);
        } catch (Throwable t) {
            GuiProof.LOG.error("[guiproof] task failed", t);
            done = true;
        }
        if (done) TASKS.pollFirst();
    }

    // ---- tasks ------------------------------------------------------------------------------------------------------

    private static Task language(String code) {
        return new Task() {
            CompletableFuture<Void> reload;
            int wait, waitReload;

            @Override public boolean tick(Minecraft mc) {
                if (reload == null) {
                    locale = code;
                    if (mc.getLanguageManager().getSelected().equals(code)) return true;
                    mc.getLanguageManager().setSelected(code);
                    mc.options.languageCode = code;
                    reload = mc.reloadResourcePacks();
                    GuiProof.LOG.info("[guiproof] switching language to {}", code);
                    return false;
                }
                if ((!reload.isDone() || mc.getOverlay() != null) && ++waitReload < 1200) return false; // 60 s cap
                if (waitReload >= 1200) { FAILURES.add("language " + code + ": reload timed out"); return true; }
                return ++wait >= 20; // let fonts and the Stardew glyph atlases settle
            }
        };
    }

    private static Task windowSize(int fbW, int fbH) {
        return new Task() {
            int t = -1;

            @Override public boolean tick(Minecraft mc) {
                Window window = mc.getWindow();
                t++;
                if (t == 0 && window.isFullscreen()) {
                    window.toggleFullScreen();
                    mc.options.fullscreen().set(false);
                    return false;
                }
                if (t < 10 && window.isFullscreen()) return false;
                long handle = window.getWindow();
                if (!setOnce) {
                    setOnce = true;
                    if (GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE) GLFW.glfwRestoreWindow(handle);
                    // Request the framebuffer size: divide by the content scale (Retina = 2).
                    float[] sx = new float[1], sy = new float[1];
                    GLFW.glfwGetWindowContentScale(handle, sx, sy);
                    GLFW.glfwSetWindowSize(handle, Math.round(fbW / Math.max(1f, sx[0])), Math.round(fbH / Math.max(1f, sy[0])));
                    return false;
                }
                boolean reached = window.getWidth() == fbW && window.getHeight() == fbH;
                if (!reached && t < 60) return false;
                sizeName = window.getWidth() + "x" + window.getHeight();
                if (!reached) {
                    GuiProof.LOG.warn("[guiproof] requested {}x{} framebuffer, got {} (screen too small?)", fbW, fbH, sizeName);
                    FAILURES.add("window " + fbW + "x" + fbH + " -> " + sizeName);
                }
                return t >= 70 || reached && t >= 15;
            }

            boolean setOnce;
        };
    }

    private static Task guiScale(int scale) {
        return new Task() {
            int t = -1;

            @Override public boolean tick(Minecraft mc) {
                t++;
                if (t == 0) {
                    mc.options.guiScale().set(scale);
                    mc.resizeDisplay();
                    return false;
                }
                if (t < 3) return false;
                int actual = (int) mc.getWindow().getGuiScale();
                skipCombo = actual != scale;
                if (skipCombo) GuiProof.LOG.info("[guiproof] {} {}: GUI scale {} clamped to {}, skipped", locale, sizeName, scale, actual);
                return true;
            }
        };
    }

    private static Task shot(GuiProofEntry entry) {
        return new Task() {
            int t = -1;
            Screen screen;
            String dir;

            @Override public boolean tick(Minecraft mc) {
                if (skipCombo) return true;
                t++;
                try {
                    if (t == 0) {
                        dir = locale + "/" + (sizeName.startsWith("current_") ? sizeName : sizeName + "_gs" + (int) mc.getWindow().getGuiScale());
                        entry.beforeHooks().forEach(Runnable::run);
                        screen = entry.factory().get();
                        mc.setScreen(screen);
                        GuiProofKit.hover(1, 1);
                    }
                    for (GuiProofEntry.Step step : entry.steps()) {
                        if (step.tick() == t && mc.screen == screen) step.action().accept(screen);
                    }
                    if (t < entry.captureTick()) return false;
                    if (mc.screen != screen) {
                        String now = mc.screen == null ? "nothing" : mc.screen.getClass().getSimpleName();
                        FAILURES.add(dir + "/" + entry.id() + ": screen replaced by " + now);
                        GuiProof.LOG.warn("[guiproof] {} {}: screen replaced by {}; capturing anyway", dir, entry.id(), now);
                    }
                    capture(mc, new File(mc.gameDirectory, "guiproof/" + dir + "/" + entry.id() + ".png"));
                    shots++;
                } catch (Throwable e) {
                    FAILURES.add(dir + "/" + entry.id() + ": " + e);
                    GuiProof.LOG.error("[guiproof] {} {} failed", dir, entry.id(), e);
                }
                mc.setScreen(null);
                for (Runnable hook : entry.afterHooks()) {
                    try { hook.run(); } catch (Throwable e) { GuiProof.LOG.error("[guiproof] after hook failed for {}", entry.id(), e); }
                }
                return true;
            }
        };
    }

    private static void capture(Minecraft mc, File file) {
        file.getParentFile().mkdirs();
        NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        Util.ioPool().execute(() -> {
            try (image) {
                image.writeToFile(file);
            } catch (Exception e) {
                GuiProof.LOG.error("[guiproof] cannot write {}", file, e);
            }
        });
    }

    private static Task restore() {
        return new Task() {
            int t = -1;

            @Override public boolean tick(Minecraft mc) {
                t++;
                if (t == 0) {
                    mc.setScreen(null);
                    mc.options.hideGui = origHideGui;
                    mc.options.guiScale().set(origScale);
                    if (origLang != null && !mc.getLanguageManager().getSelected().equals(origLang)) {
                        mc.getLanguageManager().setSelected(origLang);
                        mc.options.languageCode = origLang;
                        mc.reloadResourcePacks();
                    }
                    Window window = mc.getWindow();
                    if (origW > 0 && origH > 0) GLFW.glfwSetWindowSize(window.getWindow(), origW, origH);
                    if (origFullscreen && !window.isFullscreen()) {
                        window.toggleFullScreen();
                        mc.options.fullscreen().set(true);
                    }
                    mc.resizeDisplay();
                    return false;
                }
                if (t < 5) return false;
                mc.resizeDisplay();
                String msg = "[guiproof] done: " + shots + " screenshots in " + new File(mc.gameDirectory, "guiproof")
                        + ", " + FAILURES.size() + " problem(s)";
                GuiProof.LOG.info(msg);
                FAILURES.forEach(f -> GuiProof.LOG.warn("[guiproof]   {}", f));
                if (mc.player != null) {
                    mc.player.displayClientMessage(Component.literal(msg), false);
                    FAILURES.stream().limit(10).forEach(f -> mc.player.displayClientMessage(Component.literal("  " + f), false));
                }
                return true;
            }
        };
    }
}
