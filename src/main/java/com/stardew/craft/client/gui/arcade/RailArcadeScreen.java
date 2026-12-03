package com.stardew.craft.client.gui.arcade;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.client.sound.LoopingVariablePitchSoundInstance;
import com.stardew.craft.minigame.rail.RailArcade;
import com.stardew.craft.minigame.rail.RailCourse;
import com.stardew.craft.minigame.rail.RailRun;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Minecart arcade drawn with the original Junimo Kart art (Minigames/MineCart.png, copied unmodified to
 * textures/gui/rail_arcade/mine_cart.png) at one unit per source pixel on a black field, like the original
 * full-screen minigame: theme back / mid layers with their tints and parallax, lake strip, Track straight piece
 * and support pillars, the cart-riding Junimo (259, 492), spinning coins (row 273), fruit (160 + 16n, 0),
 * hearts (160, 32 / 48), the JUNIMO KART logo on the menu and dialogueFont-style white HUD text with a black
 * shadow. Our run simulation, server verification, modes and sounds are unchanged; the two mode buttons are
 * Stardew OptionsButton boxes under the view.
 */
public final class RailArcadeScreen extends Screen implements com.stardew.craft.port.PortScreen, StardewGuiContentSize {
    private static final String KEY = "stardewcraft.rail_arcade.";
    private static final int VIEW_WIDTH = 320, VIEW_HEIGHT = 176, CART_X = 76;
    private static final int BUTTON_Y = VIEW_HEIGHT + 6, BUTTON_H = 14, BUTTON_W = 120;
    private static final int ENDLESS_X = VIEW_WIDTH / 2 - BUTTON_W - 4, ROUTE_X = VIEW_WIDTH / 2 + 4;
    private static final int FRAME_WIDTH = VIEW_WIDTH, FRAME_HEIGHT = BUTTON_Y + BUTTON_H;
    private static final int CLOSE_X = VIEW_WIDTH - 14, CLOSE_Y = 2, CLOSE_SIZE = 12;
    private static final ResourceLocation ART = new ResourceLocation("stardewcraft:textures/gui/rail_arcade/mine_cart.png");
    private static final int ART_WIDTH = 512, ART_HEIGHT = 900;
    /** MineCart.SetupTheme: 0 (default), 1 (ice) and 4 (lava) sources and tints, in our cavern order. */
    private static final List<Theme> THEMES = List.of(
            new Theme(64, 162, 111, 32, 0xBDB76B, 64, 0, 162, 0, 0xF4A460, 0, 80, 0x66CDAA, 0xF5F5DC),
            new Theme(64, 162, 111, 32, 0x5DF2FF, 320, 135, 149, -13, 0xFFFFFF, 304, 0, 0x93D9FF, 0xBAF0FF),
            new Theme(64, 162, 111, 32, 0xFF8952, 64, 0, 162, 0, 0xFF5228, 304, 97, 0xFF0000, 0xFFA0A0));
    private static final int WHITE = 0xFFFFFFFF;
    private static final int[] EMPTY_EDGES = {};
    private static final double NANOS_PER_FRAME = 1_000_000_000.0 / RailRun.FRAMES_PER_SECOND;

    private record Theme(int backU, int backV, int backH, int backY, int backTint,
                         int midU, int midV, int midH, int midYOffset, int midTint,
                         int lakeU, int lakeV, int lakeTint, int trackTint) { }

    private enum View { MENU, STARTING, PLAY, VERIFY, RESULT, RETRY }

    private final long seat;
    private final List<Integer> edges = new ArrayList<>();
    private RailRun simulation = new RailRun(0, RailRun.Mode.ENDLESS);
    private RailRun.Mode selected = RailRun.Mode.ENDLESS;
    private View view = View.MENU;
    private long runId, lastNanos;
    private double remainder;
    private int best, score, left, top;
    private boolean space, mouse, lastDown;
    private LoopingVariablePitchSoundInstance wheels;

    private RailArcadeScreen(RailArcade.State state) {
        super(text("title"));
        seat = state.seat();
        best = state.best();
    }

    public static void sync(RailArcade.State state) {
        var game = Minecraft.getInstance();
        if (state.phase() == RailArcade.Phase.OPEN) {
            game.setScreen(new RailArcadeScreen(state));
            return;
        }
        if (!(game.screen instanceof RailArcadeScreen screen) || screen.seat != state.seat()) return;
        switch (state.phase()) {
            case RUN -> {
                if (screen.view != View.STARTING) return;
                screen.runId = state.run();
                screen.simulation = new RailRun(state.seed(), state.mode());
                screen.lastNanos = System.nanoTime();
                screen.remainder = 0;
                screen.edges.clear();
                screen.lastDown = false;
                screen.view = View.PLAY;
            }
            case RESULT, RETRY -> {
                if (state.run() != screen.runId) return;
                screen.best = state.best();
                screen.score = state.score();
                screen.view = state.phase() == RailArcade.Phase.RESULT ? View.RESULT : View.RETRY;
            }
            case CLOSED -> game.setScreen(null);
            default -> {}
        }
    }

    @Override protected void init() {
        left = (width - FRAME_WIDTH) / 2;
        top = (height - FRAME_HEIGHT) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public int minimumCanvasWidth() { return FRAME_WIDTH + 16; }
    @Override public int minimumCanvasHeight() { return FRAME_HEIGHT + 16; }

    private static Component text(String name, Object... values) { return Component.translatable(KEY + name, values); }

    private void start(RailRun.Mode mode) {
        if (view == View.STARTING || view == View.PLAY || view == View.VERIFY) return;
        selected = mode;
        view = View.STARTING;
        var action = mode == RailRun.Mode.ENDLESS ? RailArcade.Action.START_ENDLESS : RailArcade.Action.START_ROUTE;
        PacketDistributor.sendToServer(new RailArcade.Input(seat, 0, action, 0, EMPTY_EDGES));
        cue(ModSounds.BIG_SELECT.get(), 1);
    }

    private void advance() {
        long now = System.nanoTime();
        remainder += Math.min(250_000_000L, Math.max(0, now - lastNanos));
        lastNanos = now;
        if (!minecraft.isWindowActive()) {
            space = mouse = false;
        }
        while (remainder >= NANOS_PER_FRAME && view == View.PLAY) {
            remainder -= NANOS_PER_FRAME;
            boolean down = space || mouse;
            if (down != lastDown) {
                edges.add(simulation.frame());
                lastDown = down;
            }
            boolean wasGrounded = simulation.grounded() && !simulation.respawning();
            boolean wasRespawning = simulation.respawning();
            int before = simulation.score();
            int section = simulation.section();
            double feet = simulation.feetY();
            simulation.step(down);
            if (!wasRespawning) playRunFeedback(wasGrounded, feet, before, section);
            if (simulation.finished()) {
                stopWheels();
                view = View.VERIFY;
                int[] replay = edges.stream().mapToInt(Integer::intValue).toArray();
                if (replay.length > RailRun.MAX_EDGES) replay = EMPTY_EDGES;
                PacketDistributor.sendToServer(new RailArcade.Input(seat, runId, RailArcade.Action.FINISH, simulation.frame(), replay));
            }
        }
    }

    private void playRunFeedback(boolean wasGrounded, double previousFeet, int previousScore, int previousSection) {
        if (simulation.respawning() || simulation.finished() && !simulation.cleared()) {
            cue(SoundEvents.ANVIL_LAND, .92F);
            return;
        }
        if (wasGrounded && !simulation.grounded() && simulation.feetY() < previousFeet) {
            cue(SoundEvents.IRON_TRAPDOOR_OPEN, 1.42F);
        } else if (!wasGrounded && simulation.grounded()) {
            cue(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.22F);
        }
        boolean reachedNextSection = simulation.section() > previousSection;
        if (reachedNextSection) cue(SoundEvents.NOTE_BLOCK_BELL.value(), 1.12F);
        int gained = simulation.score() - previousScore - (reachedNextSection ? RailRun.SECTION_BONUS : 0);
        if (gained >= RailRun.CRYSTAL_POINTS) {
            cue(SoundEvents.AMETHYST_BLOCK_CHIME, 1.35F);
        } else if (gained >= RailRun.COIN_POINTS) {
            cue(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.55F);
        }
    }

    @Override public void tick() {
        if (view != View.PLAY) {
            stopWheels();
            return;
        }
        boolean onRail = minecraft.isWindowActive() && simulation.grounded() && !simulation.respawning();
        float pitch = .83F + Math.min(simulation.section(), 6) * .045F;
        if (onRail && wheels == null) {
            wheels = new LoopingVariablePitchSoundInstance(SoundEvents.MINECART_RIDING, SoundSource.MASTER, .20F, pitch);
            minecraft.getSoundManager().play(wheels);
        } else if (wheels != null) {
            wheels.setVolume(onRail ? .20F : 0);
            wheels.setPitch(pitch);
        }
    }

    private void stopWheels() {
        if (wheels == null) return;
        wheels.stopNow();
        minecraft.getSoundManager().stop(wheels);
        wheels = null;
    }

    private void cue(net.minecraft.sounds.SoundEvent sound, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, .48F));
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF000000);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (view == View.PLAY) advance();
        renderBackground(graphics, mouseX, mouseY, partialTick);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(left, top, 0);
        try {
            drawScene(graphics);
            CommonGuiTextures.drawCloseButton(graphics, CLOSE_X, CLOSE_Y, 1F);
            drawControls(graphics, mouseX - left, mouseY - top);
        } finally {
            pose.popPose();
        }
    }

    private static void art(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(ART, x, y, u, v, w, h, ART_WIDTH, ART_HEIGHT);
    }

    private static void tint(GuiGraphics g, int rgb) {
        g.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, 1F);
    }

    /** Sprite with the HUD's one-unit black drop shadow. */
    private static void shadowed(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.setColor(0F, 0F, 0F, 1F);
        art(g, x + 1, y + 1, u, v, w, h);
        g.setColor(1F, 1F, 1F, 1F);
        art(g, x, y, u, v, w, h);
    }

    /** MineCart.draw: every HUD / title string is Game1.dialogueFont with a one-pixel black shadow. */
    private static net.minecraft.client.gui.Font arcadeFont() {
        return StardewFonts.dialogue();
    }

    private void text(GuiGraphics g, Component value, int x, int y) {
        var font = arcadeFont();
        g.drawString(font, value, x + 1, y + 1, 0xFF000000, false);
        g.drawString(font, value, x, y, WHITE, false);
    }

    private void drawScene(GuiGraphics g) {
        g.enableScissor(0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            var run = simulation;
            int offset = (int) Math.floor(run.x()) - CART_X;
            int section = run.section();
            var theme = THEMES.get(section % THEMES.size());
            drawBackdrop(g, theme, offset);
            int first = Math.floorDiv(offset, RailCourse.TILE);
            int last = Math.floorDiv(offset + VIEW_WIDTH, RailCourse.TILE);
            for (int i = first; i <= last; i++) drawTile(g, run, theme, i, i * RailCourse.TILE - offset, section);
            if (!run.respawning() || run.frame() % 8 < 4) {
                int bump = run.grounded() && run.frame() % 12 >= 6 ? 1 : 0;
                art(g, CART_X - 7, (int) run.feetY() - 20 - bump, 259, 492, 14, 20);
            }
            if (view == View.PLAY || view == View.VERIFY) {
                drawHud(g, run, section);
            } else {
                g.fill(0, 0, VIEW_WIDTH, VIEW_HEIGHT, 0xA0000000);
                if (view == View.MENU) {
                    // GameStates.Title: the logo with the cart-riding Junimo at (137, 46) on it.
                    int lx = (VIEW_WIDTH - 256) / 2, ly = 24;
                    art(g, lx, ly, 256, 409, 256, 71);
                    art(g, lx + 137 - 7, ly + 46 - 20, 259, 492, 14, 20);
                    drawHint(g, text("jump"), ly + 71 + 14);
                } else {
                    var heading = switch (view) {
                        case STARTING -> text("ready");
                        case RESULT -> text(simulation.cleared() ? "clear" : "result", score);
                        case RETRY -> text("retry");
                        default -> Component.empty();
                    };
                    int y = 64;
                    var font = arcadeFont();
                    for (var line : font.split(heading, VIEW_WIDTH - 32)) {
                        g.drawString(font, line, (VIEW_WIDTH - font.width(line)) / 2 + 1, y + 1, 0xFF000000, false);
                        g.drawString(font, line, (VIEW_WIDTH - font.width(line)) / 2, y, WHITE, false);
                        y += StardewFonts.lineHeight(font) + 2;
                    }
                    if (view == View.RESULT || view == View.RETRY) drawHint(g, text("choose_again"), y + 8);
                }
            }
        } finally {
            g.setColor(1F, 1F, 1F, 1F);
            g.disableScissor();
        }
    }

    /** Lake strip from tile row 9, back layer at backBGYOffset, mid layer bottom-aligned at y 162 (+ offset). */
    private void drawBackdrop(GuiGraphics g, Theme theme, int offset) {
        tint(g, theme.lakeTint());
        int lakeShift = Math.floorMod(offset, 16);
        for (int x = -lakeShift; x < VIEW_WIDTH; x += 16) {
            for (int y = 144; y < VIEW_HEIGHT; y += 16) art(g, x, y, theme.lakeU(), theme.lakeV(), 16, Math.min(16, VIEW_HEIGHT - y));
        }
        tint(g, theme.backTint());
        int backShift = Math.floorMod(Math.floorDiv(offset, 7), 96);
        for (int x = -backShift; x < VIEW_WIDTH; x += 96) art(g, x, theme.backY(), theme.backU(), theme.backV(), 96, theme.backH());
        tint(g, theme.midTint());
        int midShift = Math.floorMod(Math.floorDiv(offset, 3), 96);
        int midY = 162 - theme.midH() + theme.midYOffset();
        for (int x = -midShift; x < VIEW_WIDTH; x += 96) art(g, x, midY, theme.midU(), theme.midV(), 96, theme.midH());
        g.setColor(1F, 1F, 1F, 1F);
    }

    private void drawHud(GuiGraphics g, RailRun run, int section) {
        var font = arcadeFont();
        int line = StardewFonts.lineHeight(font) + 1;
        if (run.mode() == RailRun.Mode.ENDLESS) {
            text(g, text("score", run.score()), 4, 4);
            text(g, text("best", best), 4, 4 + line);
            Component stage = text("section", section + 1);
            text(g, stage, VIEW_WIDTH - 18 - font.width(stage), 4);
        } else {
            int x = 4;
            for (int i = 0; i < run.lives(); i++, x += 18) shadowed(g, x, 4, 160, 32, 16, 16);
            text(g, text("score", run.score()), 4, 24);
        }
    }

    private void drawHint(GuiGraphics g, Component hint, int y) {
        var font = arcadeFont();
        int h = StardewFonts.lineHeight(font);
        for (var line : font.split(hint, VIEW_WIDTH - 40)) {
            g.drawString(font, line, (VIEW_WIDTH - font.width(line)) / 2 + 1, y + 1, 0xFF000000, false);
            g.drawString(font, line, (VIEW_WIDTH - font.width(line)) / 2, y, WHITE, false);
            y += h;
        }
    }

    /** Track.Draw: straight piece (160, 144, 16, 32) in trackTint with its top rail 23 px down; ramps are
     *  drawn as 4-unit slices of it; support pillars (320, 784, 16, 64) under the course. */
    private void drawTile(GuiGraphics g, RailRun run, Theme theme, int index, int x, int section) {
        var tile = run.course().tile(index);
        if (!tile.gap()) {
            var left = run.course().tile(index - 1);
            if (left.gap() || Math.floorMod(index, 3) == 1 && !run.course().tile(index - 2).gap()) {
                int postY = Math.max(tile.fromY(), tile.toY()) + 2;
                for (int y = postY; y < VIEW_HEIGHT; y += 64) art(g, x, y, 320, 784, 16, Math.min(64, VIEW_HEIGHT - y));
            }
            tint(g, theme.trackTint());
            for (int sub = 0; sub < 16; sub += 4) {
                int y = tile.fromY() + (tile.toY() - tile.fromY()) * sub / 16;
                art(g, x + sub, y - 23, 160 + sub, 144, 4, 32);
            }
            g.setColor(1F, 1F, 1F, 1F);
        }
        if (index >= 0 && tile.collectible() != RailCourse.Collectible.NONE && !run.collected(index)) {
            if (tile.collectible() == RailCourse.Collectible.CRYSTAL) {
                art(g, x, tile.collectibleY() - 8, 160 + 16 * (section % 3), 0, 16, 16); // fruit
            } else {
                int frame = (int) (System.currentTimeMillis() % 1200L / 100L); // coin: 12 frames of 9 x 9
                art(g, x + 3, tile.collectibleY() - 4, 9 * frame, 273, 9, 9);
            }
        }
    }

    private void drawControls(GuiGraphics g, int mouseX, int mouseY) {
        if (choosing()) {
            drawButton(g, ENDLESS_X, text("endless"), selected == RailRun.Mode.ENDLESS || hovered(mouseX, mouseY, ENDLESS_X));
            drawButton(g, ROUTE_X, text("route"), selected == RailRun.Mode.ROUTE || hovered(mouseX, mouseY, ROUTE_X));
        } else {
            var instruction = text(view == View.VERIFY ? "verifying" : "jump");
            // Below the play field, inside the 14-unit control row: smallFont so it stays in the frame.
            var font = StardewFonts.small();
            var lines = font.split(instruction, VIEW_WIDTH);
            int lineHeight = StardewFonts.lineHeight(font);
            int y = BUTTON_Y + 3;
            for (var line : lines) {
                g.drawString(font, line, (FRAME_WIDTH - font.width(line)) / 2, y, 0xFFC0C0C0, false);
                y += lineHeight;
            }
        }
    }

    /** OptionsButton: drawTextureBox(Cursors (432, 439, 9, 9)); the chosen mode at full opacity. */
    private void drawButton(GuiGraphics g, int x, Component label, boolean highlight) {
        SdvUi.textureBox(g, 432, 439, 9, x, BUTTON_Y, BUTTON_W, BUTTON_H, false, highlight ? 1F : .6F);
        // OptionsButton label: Game1.dialogueFont (smallFont if a translation is too wide).
        var font = SdvUi.fitting(label, BUTTON_W - 8, StardewFonts.dialogue(), StardewFonts.small());
        Component shown = com.stardew.craft.client.gui.common.GuiText.ellipsize(font, label, BUTTON_W - 8);
        g.drawString(font, shown, x + (BUTTON_W - font.width(shown)) / 2, BUTTON_Y + (BUTTON_H - StardewFonts.lineHeight(font)) / 2,
                SdvUi.TEXT, false);
    }

    private boolean choosing() { return view == View.MENU || view == View.RESULT || view == View.RETRY; }

    private static boolean hovered(double x, double y, int left) {
        return x >= left && x < left + BUTTON_W && y >= BUTTON_Y && y < BUTTON_Y + BUTTON_H;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        double localX = x - left, localY = y - top;
        if (localX >= CLOSE_X && localX < CLOSE_X + CLOSE_SIZE && localY >= CLOSE_Y && localY < CLOSE_Y + CLOSE_SIZE) {
            onClose();
            return true;
        }
        if (view == View.PLAY && localX >= 0 && localX < VIEW_WIDTH && localY >= 0 && localY < VIEW_HEIGHT) {
            mouse = true;
            return true;
        }
        if (!choosing()) return false;
        if (hovered(localX, localY, ENDLESS_X)) { start(RailRun.Mode.ENDLESS); return true; }
        if (hovered(localX, localY, ROUTE_X)) { start(RailRun.Mode.ROUTE); return true; }
        return false;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && mouse) {
            mouse = false;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_SPACE && view == View.PLAY) {
            space = true;
            return true;
        }
        if (choosing()) {
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_TAB) {
                selected = selected == RailRun.Mode.ENDLESS ? RailRun.Mode.ROUTE : RailRun.Mode.ENDLESS;
                return true;
            }
            if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER) {
                start(selected);
                return true;
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean keyReleased(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            space = false;
            return true;
        }
        return super.keyReleased(key, scan, modifiers);
    }

    @Override public void removed() {
        stopWheels();
        if (minecraft.getConnection() != null)
            PacketDistributor.sendToServer(new RailArcade.Input(seat, runId, RailArcade.Action.LEAVE, 0, EMPTY_EDGES));
        super.removed();
    }
}
