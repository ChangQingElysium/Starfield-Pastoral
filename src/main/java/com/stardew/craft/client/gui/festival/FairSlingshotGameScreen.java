package com.stardew.craft.client.gui.festival;

import com.stardew.craft.client.gui.common.StardewGuiViewport;

import com.stardew.craft.network.payload.OpenFairSlingshotGamePayload;
import com.stardew.craft.festival.fair.FairTargetCourse;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import com.stardew.craft.client.font.StardewFonts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.ThreadLocalRandom;

public class FairSlingshotGameScreen extends Screen implements com.stardew.craft.client.gui.StardewRealtimeScreen, com.stardew.craft.port.PortScreen {
    private static final ResourceLocation STAR_TOKEN = new ResourceLocation("stardewcraft","textures/gui/fair/target_game/star_token.png");
    private final int score, accuracy, successShots, shotsFired, starTokensWon, starTokens;
    private final float modifierBonus;
    private final float guiScale = (float)StardewGuiViewport.REFERENCE_SCALE;
    private int resultTimerMs=16100;

    public FairSlingshotGameScreen(OpenFairSlingshotGamePayload data) {
        super(Component.translatable("stardewcraft.fair.slingshot.title"));
        score=data.score(); successShots=data.hits(); shotsFired=data.shots(); starTokensWon=data.reward();
        starTokens=data.balance(); accuracy=FairTargetCourse.accuracy(successShots,shotsFired);
        modifierBonus=(float)FairTargetCourse.multiplier(accuracy);
    }
    private int visibleTokens() {return resultTimerMs<=9000 ? starTokens : starTokens-starTokensWon;}
    @Override public void tick() {
        int before=resultTimerMs;
        resultTimerMs=Math.max(0,resultTimerMs-50);
        if (before>16000 && resultTimerMs<=16000 || before>14000 && resultTimerMs<=14000) play(ModSounds.SMALL_SELECT.get(),1,1);
        if (before>11000 && resultTimerMs<=11000) play(modifierBonus>1 ? ModSounds.NEW_ARTIFACT.get() : ModSounds.SMALL_SELECT.get(),1,1);
        if (before>9000 && resultTimerMs<=9000) play(starTokensWon>0 ? ModSounds.REWARD.get() : ModSounds.FISH_ESCAPE.get(),1,1);
        if(resultTimerMs==0) onClose();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0) return super.mouseClicked(x,y,button);
        advanceResults();return true;
    }
    @Override public void render(@NotNull GuiGraphics g,int x,int y,float partial) {drawResults(g);}
    private void drawResults(GuiGraphics graphics) {
        graphics.fill(0, 0, width, height, 0xFF000000);
        int x = width / 2 - ui(128);
        int y = height / 2 - ui(64);
        if (resultTimerMs <= 16000) {
            drawBordered(graphics, I18n.get("stardewcraft.fair.slingshot.score", resultTimerMs <= 11000 ? (int)(score * modifierBonus) : score), x, y,
                resultTimerMs <= 11000 && modifierBonus > 1.0F ? 0xFF00FF00 : 0xFFFFFFFF);
        }
        if (resultTimerMs <= 14000) {
            y += resultStep(48);
            drawBordered(graphics, I18n.get("stardewcraft.fair.slingshot.accuracy", accuracy, successShots, shotsFired), x, y, 0xFFFFFFFF);
        }
        if (resultTimerMs <= 11000) {
            y += resultStep(48);
            String key = modifierBonus > 1.0F
                ? "stardewcraft.fair.slingshot.multiplier"
                : "stardewcraft.fair.slingshot.no_bonus";
            String text = modifierBonus > 1.0F ? I18n.get(key, multiplierText()) : I18n.get(key);
            drawBordered(graphics, text, x, y, modifierBonus > 1.0F ? 0xFFFFFF00 : 0xFFFF0000);
        }
        if (resultTimerMs <= 9000) {
            y += resultStep(64);
            if (starTokensWon > 0) {
                String reward = I18n.get("stardewcraft.fair.slingshot.reward", starTokensWon);
                float fade = Math.min(1.0F, (resultTimerMs - 2000) / 4000.0F);
                for (int i = 0; i < 3; i++) {
                    int jitterX = ThreadLocalRandom.current().nextInt(-1, 2) * ui(8);
                    int jitterY = ThreadLocalRandom.current().nextInt(-1, 2) * ui(8);
                    drawBordered(graphics, reward, x + jitterX, y + jitterY,
                        argb(Math.round(255.0F * 0.3F * fade), 135, 206, 235),
                        argb(Math.round(255.0F * 0.2F * fade), 75, 65, 55));
                }
                drawBordered(graphics, reward, x, y, 0xFF87CEEB, 0xFF4B4137);
            } else {
                drawBordered(graphics, I18n.get("stardewcraft.fair.slingshot.no_reward"), x, y, 0xFFFF0000);
            }
        }
        if (resultTimerMs <= 1000) {
            int alpha = Math.max(0, Math.min(255, Math.round(255.0F * (1.0F - resultTimerMs / 1000.0F))));
            graphics.fill(0, 0, width, height, alpha << 24);
        }
        drawTokenBox(graphics, ui(16), ui(16));
    }

    private void drawTokenBox(GuiGraphics graphics, int x, int y) {
        int w = Math.max(ui(128 + (starTokens > 999 ? 16 : 0)),
            ui(56) + borderFont().width(String.valueOf(visibleTokens())) + 4);
        int h = ui(64);
        graphics.fill(x, y, x + w, y + h, 0xBF000000);
        drawScaledTexture(graphics, STAR_TOKEN, x + ui(16), y + ui(16), ui(32), ui(32), 8, 8);
        drawBordered(graphics, String.valueOf(visibleTokens()), x + ui(56),
            y + (h - StardewFonts.lineHeight(borderFont())) / 2, 0xFFFFFFFF);
    }

    private void drawBordered(GuiGraphics graphics, String text, int x, int y, int color) {
        drawBordered(graphics, text, x, y, 0xFF000000, color);
    }

    private void drawBordered(GuiGraphics graphics, String text, int x, int y, int borderColor, int color) {
        // Game1.drawWithBorder draws with Game1.dialogueFont (native size here).
        net.minecraft.client.gui.Font font = borderFont();
        graphics.drawString(font, text, x + 1, y, borderColor, false);
        graphics.drawString(font, text, x - 1, y, borderColor, false);
        graphics.drawString(font, text, x, y + 1, borderColor, false);
        graphics.drawString(font, text, x, y - 1, borderColor, false);
        graphics.drawString(font, text, x, y, color, false);
    }

    private static net.minecraft.client.gui.Font borderFont() {
        return StardewFonts.dialogue();
    }

    private int resultStep(int sdvPixels) {
        return Math.max(ui(sdvPixels), StardewFonts.lineHeight(borderFont()) + 2);
    }

    private void drawScaledTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h, int texW, int texH) {
        graphics.blit(texture, x, y, w, h, 0, 0, texW, texH, texW, texH);
    }

    private String multiplierText() {
        if (Math.abs(modifierBonus - Math.round(modifierBonus)) < 0.001F) {
            return String.valueOf(Math.round(modifierBonus));
        }
        return String.valueOf(modifierBonus);
    }

    private int ui(int sdvPx) {
        return Math.round(sdvPx / guiScale);
    }

    private static int argb(int alpha, int red, int green, int blue) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(sound, volume, pitch);
        }
    }

    private void advanceResults() {
        if (resultTimerMs > 16000) {
            resultTimerMs = 16001;
        } else if (resultTimerMs > 14000) {
            resultTimerMs = 14001;
        } else if (resultTimerMs > 11000) {
            resultTimerMs = 11001;
        } else if (resultTimerMs > 9000) {
            resultTimerMs = 9001;
        } else if (resultTimerMs < 9000 && resultTimerMs > 1000) {
            resultTimerMs = 1500;
            play(ModSounds.SMALL_SELECT.get(), 1.0F, 1.0F);
        }
    }

}
