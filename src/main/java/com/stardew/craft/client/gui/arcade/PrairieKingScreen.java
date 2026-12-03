package com.stardew.craft.client.gui.arcade;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.minigame.prairie.PrairieKingWave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Abigail's two-player console. A client tick advances three original 60 Hz steps. */
public final class PrairieKingScreen extends Screen {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("stardewcraft:textures/gui/cursors.png");
    private static final ResourceLocation PORTRAIT =
        ResourceLocation.parse("stardewcraft:textures/portraits/abigail.png");
    private final Set<Integer> pressed = new HashSet<>();
    private final PrairieKingWave wave = new PrairieKingWave(System.nanoTime(), PrairieKingScreen::playSound);
    private final Consumer<Boolean> result;
    private boolean use;
    private com.stardew.craft.client.sound.LoopingVariablePitchSoundInstance music;
    private boolean undeadMusic;

    @Override
    public void removed() {
        if (music != null)
            music.stopNow();
        music = null;
        pressed.clear();
    }

    private void updateMusic() {
        if (music != null && (!wave.playingMusic() || wave.undead() != undeadMusic)) {
            music.stopNow();
            music = null;
        }
        if (music == null && wave.playingMusic()) {
            undeadMusic = wave.undead();
            var cue = undeadMusic ? com.stardew.craft.sound.ModSounds.COWBOY_UNDEAD
                                  : com.stardew.craft.sound.ModSounds.COWBOY_OVERWORLD;
            music = new com.stardew.craft.client.sound.LoopingVariablePitchSoundInstance(
                cue.get(), net.minecraft.sounds.SoundSource.MUSIC, 1, 1);
            minecraft.getSoundManager().play(music);
        }
    }

    public PrairieKingScreen(Consumer<Boolean> result) {
        super(Component.translatable("event.abigail_arcade.title"));
        this.result = result;
    }

    private static void playSound(String cue) {
        var sound = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("stardewcraft", cue));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            EventPlayer.get().trySkip();
            return true;
        }
        if (pressed.add(key) && (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER))
            use = true;
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        pressed.remove(key);
        return true;
    }

    private int axis(int negative, int positive) {
        return (pressed.contains(positive) ? 1 : 0) - (pressed.contains(negative) ? 1 : 0);
    }

    @Override
    public void tick() {
        if (!minecraft.isWindowActive())
            pressed.clear();
        int x = axis(GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_D), y = axis(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_S);
        int aimX = axis(GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT), aimY = axis(GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN);
        for (int i = 0; i < 3 && !wave.finished; i++) {
            wave.step(x, y, aimX, aimY, use);
            use = false;
        }
        updateMusic();
        if (wave.finished) {
            minecraft.setScreen(null);
            result.accept(wave.won);
        }
    }

    private static void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(ATLAS, x, y, u, v, w, h, 704, 2256);
    }

    private void cowboy(GuiGraphics g, PrairieKingWave.Cowboy actor, boolean partner) {
        if (actor.dead > 0 || actor.invincible / 6 % 2 == 1)
            return;
        int x = actor.x / 3, y = actor.y / 3 - 4;
        if (!partner && wave.undead()) {
            sprite(g, x, y, 352 + wave.frame / 3 % 2 * 16, 1760, 16, 16);
            return;
        }
        if (!(actor.walking || actor.aiming)) {
            sprite(g, x, y, partner ? 256 : 496, partner ? 1728 : 1760, 16, 16);
            return;
        }
        sprite(g, x + 4, y + 13, partner ? 243 : 483, (partner ? 1728 : 1760) + actor.walkFrame / 6 % 4 * 3, 10, 3);
        sprite(
            g, x + (partner ? 0 : 1), y, (partner ? 224 : 464) + actor.facing * 16, partner ? 1712 : 1744, 16, 16);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xff000000);
        float scale = Math.min(width / 402f, height / 272f);
        var pose = g.pose();
        pose.pushPose();
        pose.translate((width - 256 * scale) / 2f, (height - 272 * scale) / 2f + 14 * scale, 0);
        pose.scale(scale, scale, 1);
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                int tile = wave.tiles[x][y];
                if (tile == 5 && wave.frame % 96 > 48)
                    tile++;
                sprite(g, x * 16, y * 16, 464 + tile * 16, 1680, 16, 16);
            }
        }
        for (var d : wave.drops) {
            if (d.remaining > 120 || d.remaining / 6 % 2 == 0)
                sprite(g, d.x / 3, d.y / 3, 272 + d.kind * 16, 1808, 16, 16);
        }
        for (var b : wave.bursts) {
            if (b.orc)
                sprite(g, b.x / 3, b.y / 3, 512 + Math.min(5, (629 - b.remaining) / 5) * 16, 1696, 16, 16);
            else
                sprite(g, b.x / 3, b.y / 3, 464 + Math.min(4, (36 - b.remaining) / 7) * 16, 1808, 16, 16);
        }
        if (wave.gopher != null) {
            int x = wave.gopher.x / 3, y = wave.gopher.y / 3;
            if (wave.emerging > 58)
                sprite(g, x, y - 16, 256 + (82 - wave.emerging) / 5 * 16, 1664, 16, 32);
            else if (wave.emerging > 0)
                sprite(g, x, y, 384 + (58 - wave.emerging) / 7 % 4 * 16, 1792, 16, 16);
            else
                sprite(g, x, y, 320 + wave.frame / 6 % 4 * 16, 1792, 16, 16);
        }
        cowboy(g, wave.player, false);
        cowboy(g, wave.abigail, true);
        for (var m : wave.orcs) sprite(g, m.x / 3, m.y / 3, 352 + wave.frame / 12 % 2 * 16, 1712, 16, 16);
        for (var b : wave.bullets) sprite(g, b.x / 3, b.y / 3, 518, 1760, 4, 4);
        sprite(g, -25, 0, 294, 1782, 22, 22);
        if (wave.held >= 0)
            sprite(g, -22, 3, 272 + 16 * wave.held, 1808, 16, 16);
        sprite(g, -32, 22, 400, 1776, 16, 16);
        sprite(g, -32, 38, 272, 1808, 16, 16);
        g.drawString(font, "x" + Math.max(0, wave.lives), -16, 26, 0xffffffff);
        g.drawString(font, "x" + wave.coins, -16, 42, 0xffffffff);
        sprite(g, 0, -12, 595, 1748, 9, 11);
        g.fill(10, -7, 10 + 246 * wave.remaining / 4800, -3, wave.remaining < 480 ? 0xffbc334a : 0xff93b126);
        if (wave.showControls())
            sprite(g, 88, 207, 352, 1648, 80, 48);
        if (wave.speechTicks > 0) {
            int y = 192 + Math.max(0, Math.max(wave.speechTicks - 330, 30 - wave.speechTicks)) * 2;
            g.blit(PORTRAIT, 257, y, wave.expression % 2 * 64, wave.expression / 2 * 64, 64, 64, 128, 320);
            if (wave.speechTicks < 330 && wave.speechTicks > 30) {
                var lines = font.split(Component.translatable("event.abigail_arcade." + wave.speech), 70);
                for (int i = 0; i < lines.size(); i++)
                    g.drawString(font, lines.get(i), 258, y - (lines.size() - i) * font.lineHeight, 0xffe5b6ff);
            }
        }
        if (wave.won)
            g.fill(-100, -20, 360, 280, ((120 - wave.fadeTicks()) * 255 / 120) << 24);
        pose.popPose();
    }
}
