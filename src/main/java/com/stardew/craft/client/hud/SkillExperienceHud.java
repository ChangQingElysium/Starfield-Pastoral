package com.stardew.craft.client.hud;

import com.stardew.craft.client.font.StardewFonts;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.network.payload.SkillExperienceGainPayload;
import com.stardew.craft.player.SkillType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import com.stardew.craft.client.gui.common.sdv.SdvHudMessage;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayDeque;
import java.util.Deque;

@SuppressWarnings("null")
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SkillExperienceHud {
    private static final float SHOW_MS = 5250f;
    private static final float FADE_STEP = 0.04f;
    private static final float BASE_FRAME_MS = 16.6667f;
            

    // UI Info Suite constants
    private static final int BAR_RENDER_MS = 8000; // 480 ticks in SV
    
    private static final Deque<LevelUpEvent> QUEUE = new ArrayDeque<>();
    private static LevelUpEvent active;
    
    private static SkillType currentXpSkill = null;
    private static float xpShowRemaining = 0;
    private static float lastXpBarFillPct = 0;
    private static int currentXpLevel = 1;
    
    private static long lastUpdateNanos = System.nanoTime();

    private SkillExperienceHud() {}

    private static final int[] EXP_TO_LEVEL = {
        0, 100, 380, 770, 1300, 2150, 3300, 4800, 6900, 10000, 15000
    };

    public static void onExperienceGained(SkillExperienceGainPayload payload) {
        if (payload.amount() <= 0) return;

        Minecraft mc = Minecraft.getInstance();

        if (payload.levelAfter() > payload.levelBefore()) {
            LevelUpEvent incoming = new LevelUpEvent(
                    SkillType.fromId(payload.skillId()),
                    payload.levelAfter(),
                    SHOW_MS,
                    1.0f
            );
            QUEUE.addLast(incoming);

            try {
                // Play vanilla challenge complete toast sound to ensure the user hears it clearly
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F));
            } catch (Exception e) {
                // ignore
            }
        }
        
        currentXpSkill = SkillType.fromId(payload.skillId());
        xpShowRemaining = BAR_RENDER_MS;
        currentXpLevel = payload.levelAfter();
        
        // Calculate the real fill percentage based on the StardewCraft experience system
        if (currentXpLevel >= 10) {
            lastXpBarFillPct = 1.0f;
        } else {
            int currentLevelBaseExp = EXP_TO_LEVEL[currentXpLevel];
            int nextLevelExp = EXP_TO_LEVEL[currentXpLevel + 1];
            int currentExp = payload.expAfter();
            lastXpBarFillPct = (float) (currentExp - currentLevelBaseExp) / (nextLevelExp - currentLevelBaseExp);
            if (lastXpBarFillPct < 0f) lastXpBarFillPct = 0f;
            if (lastXpBarFillPct > 1.0f) lastXpBarFillPct = 1.0f;
        }
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.HOTBAR)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()
                || mc.screen instanceof StardewHudLayoutEditorScreen) return;

        long nowNanos = System.nanoTime();
        float deltaMs = (nowNanos - lastUpdateNanos) / 1_000_000f;
        lastUpdateNanos = nowNanos;
        if (deltaMs <= 0f) deltaMs = BASE_FRAME_MS;
        float frameFactor = deltaMs / BASE_FRAME_MS;

        GuiGraphics g = event.getGuiGraphics();
        
        renderUiInfoSuite(g, mc, deltaMs);

        if (active == null && !QUEUE.isEmpty()) {
            active = QUEUE.pollFirst();
        }

        if (active != null) {
            active = active.update(deltaMs, frameFactor);
            if (active != null) {
                renderNotification(g, mc, active);
            }
        }
    }
    
    private static void renderUiInfoSuite(GuiGraphics g, Minecraft mc, float deltaMs) {
        if (currentXpSkill != null && xpShowRemaining > 0) {
            xpShowRemaining -= deltaMs;
            if (xpShowRemaining <= 0) {
                currentXpSkill = null;
            } else {
                StardewHudLayout.Placement placement = StardewHudLayout.current(
                        Config.HudElement.SKILL_XP, g.guiWidth(), g.guiHeight());
                g.pose().pushPose();
                g.pose().translate(placement.x(), placement.y(), 0.0F);
                g.pose().scale(placement.scale(), placement.scale(), 1.0F);
                renderXpPanel(g, StardewFonts.small(), currentXpSkill, currentXpLevel, lastXpBarFillPct);
                g.pose().popPose();
            }
        }
    }

    public static void renderPreview(GuiGraphics g, int x, int y, float scale) {
        Minecraft mc = Minecraft.getInstance();
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        renderXpPanel(g, StardewFonts.small(), SkillType.FARMING, 6, 0.62F);
        g.pose().popPose();
    }

    /**
     * XP panel (no original exists): the drawHoverText box holding the SkillsPage skill icon and its ten level
     * pips (Cursors 129/137, 338, 8x9, black 35% shadow, unfilled at 65%). Filled pips are the current level;
     * the next pip fills from the left with this level's experience progress.
     */
    private static void renderXpPanel(GuiGraphics g, Font font, SkillType skill, int level, float fillPct) {
        int boxW = PIP_X + 9 * PIP_STRIDE + 8 + 5;
        int boxH = 21;
        int y0 = Config.HudElement.SKILL_XP.baseHeight() - boxH;
        SdvHoverText.box(g, 0, y0, boxW, boxH, true, 1.0F);
        int row = skillRow(skill);
        CommonGuiTextures.drawSkillIconTint(g, 4, y0 + 6, row, 1.0F, 0, 0, 0, 0.35F);
        CommonGuiTextures.drawSkillIconTint(g, 5, y0 + 5, row, 1.0F, 1, 1, 1, 1);
        int filled = Mth.clamp(level, 0, 10);
        int partial = level >= 10 ? 0 : Mth.clamp((int) Math.floor(Mth.clamp(fillPct, 0, 1) * 8), 0, 8);
        for (int i = 0; i < 10; i++) {
            int x = PIP_X + i * PIP_STRIDE;
            int y = y0 + 6;
            SdvUi.cursorsTint(g, x - 1, y + 1, 129, 338, 8, 9, 0x59000000);
            if (i < filled) {
                SdvUi.cursors(g, x, y, 137, 338, 8, 9);
            } else {
                SdvUi.cursors(g, x, y, 129, 338, 8, 9, 0.65F);
                if (i == filled && partial > 0) SdvUi.cursors(g, x, y, 137, 338, partial, 9);
            }
        }
    }

    private static final int PIP_X = 18, PIP_STRIDE = 9;

    /** CommonGuiTextures skill icon rows: farming, mining, foraging, fishing, combat. */
    private static int skillRow(SkillType type) {
        return switch (type) {
            case FARMING -> 0;
            case MINING -> 1;
            case FORAGING -> 2;
            case FISHING -> 3;
            case COMBAT -> 4;
        };
    }

    /** Level-up toast: HUDMessage art with the skill icon in the item slot and one line of text. */
    private static void renderNotification(GuiGraphics g, Minecraft mc, LevelUpEvent activeLocal) {
        String skillKey = activeLocal.skillId().name().toLowerCase(java.util.Locale.ROOT);
        Font font = StardewFonts.small();
        Component message = Component.translatable("ui.stardewcraft.skillhud.levelup",
                        Component.translatable("stardewcraft.skill." + skillKey))
                .append("  ")
                .append(Component.translatable("ui.stardewcraft.skillhud.level", activeLocal.level()));
        float alpha = activeLocal.alpha();
        if (alpha <= 0.02F) return;

        int textW = font.width(message);
        int boxX = (Config.HudElement.SKILL_LEVEL_UP.baseWidth() - SdvHudMessage.width(textW)) / 2;
        int boxY = 0;
        StardewHudLayout.Placement placement = StardewHudLayout.current(
                Config.HudElement.SKILL_LEVEL_UP, g.guiWidth(), g.guiHeight());
        g.pose().pushPose();
        g.pose().translate(placement.x(), placement.y(), 0.0F);
        g.pose().scale(placement.scale(), placement.scale(), 1.0F);
        SdvHudMessage.box(g, boxX, boxY, textW, false, alpha);
        int row = skillRow(activeLocal.skillId());
        int iconX = boxX + SdvHudMessage.ICON_X + 3, iconY = boxY + SdvHudMessage.ICON_Y + 3;
        CommonGuiTextures.drawSkillIconTint(g, iconX - 1, iconY + 1, row, 1.0F, 0, 0, 0, 0.35F * alpha);
        CommonGuiTextures.drawSkillIconTint(g, iconX, iconY, row, 1.0F, 1, 1, 1, alpha);
        SdvHudMessage.text(g, font, message.getVisualOrderText(), boxX, boxY, alpha);
        g.pose().popPose();
    }

    private record LevelUpEvent(SkillType skillId, int level, float showMs, float alpha) {
        public LevelUpEvent update(float deltaMs, float frameFactor) {
            float ms = showMs - deltaMs;
            if (ms <= 0f) return null;

            float a = alpha;
            if (ms <= 500f) {
                a -= FADE_STEP * frameFactor;
            } else if (ms >= SHOW_MS - 500f) {
                a += FADE_STEP * frameFactor;
            } else {
                a = 1.0f;
            }

            if (a < 0f) a = 0f;
            if (a > 1.0f) a = 1.0f;

            return new LevelUpEvent(skillId, level, ms, a);
        }
    }

}
