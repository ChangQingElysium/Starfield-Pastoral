package com.stardew.craft.communitycenter.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Community Center overlays and the local restoration sequence. */
@OnlyIn(Dist.CLIENT)
public final class ScreenFade {

    private ScreenFade() {}

    public enum Mode { NONE, FADE_TO_BLACK, FADE_FROM_BLACK, FLASH_WHITE, GLOW }

    private static Mode currentMode = Mode.NONE;
    private static float alpha = 0f;
    private static float targetAlpha = 0f;
    private static float speed = 0f;   // alpha per tick
    private static boolean active = false;
    private static int ticksSincePacket = 0;
    private static final int STALE_EFFECT_TIMEOUT_TICKS = 20 * 15;

    // 当前过场状态 (供外部查询)
    private static byte currentCutsceneType = -1;
    private static byte currentPhase = -1;
    private static int currentAreaId = -1;

    /**
     * 收到服务端过场 packet 后的处理。
     */
    public static void onCutscenePacket(CutscenePayload payload) {
        JunimoNoteReveal.interrupt();
        if (payload.phase() == CutscenePayload.PHASE_END) {
            if (payload.areaId() < 0) JunimoNoteReveal.reset();
            clearEffect();
            return;
        }

        currentCutsceneType = payload.cutsceneType();
        currentPhase = payload.phase();
        currentAreaId = payload.areaId();
        ticksSincePacket = 0;

        if (payload.cutsceneType() == CutscenePayload.TYPE_AREA_RESTORE) {
            switch (payload.phase()) {
                case CutscenePayload.PHASE_FREEZE -> {
                    // Phase 0: 轻微辉光开始
                    var area = com.stardew.craft.communitycenter.restore.CCAreaRegistry.getArea(currentAreaId);
                    hall = area == null ? null : com.stardew.craft.communitycenter.junimo.JunimoSpawner.hall(
                            payload.centerPos().subtract(area.noteOffset()));
                    restoring = true;
                    alpha = 0;
                    startEffect(Mode.GLOW, 0, 0);
                }
                case CutscenePayload.PHASE_APPEAR -> {
                    // Keep the player's chosen camera. The live jump is synchronized
                    // by ordinary movement, while frame 94 is cosmetic for each viewer.
                    var farmer = Minecraft.getInstance().player;
                    if (restoring && farmer != null && farmer.onGround() && !farmer.isPassenger())
                        farmer.jumpFromGround();
                    startEffect(Mode.GLOW, 0, 0);
                }
                case CutscenePayload.PHASE_GLOW -> {
                    // Phase 2: 辉光渐强
                    alpha = 0;
                    startEffect(Mode.GLOW, 1, 1f / AreaRestoreCutscene.GLOW_RISE);
                    RoomMessage.start();
                }
                case CutscenePayload.PHASE_RESTORE -> {
                    RoomMessage.stop();
                    // Phase 3: 全屏闪白 → 淡出
                    startEffect(Mode.FLASH_WHITE, 1.0f, 0.0f);
                    // Vanilla starts junimoStarSong at the same instant the restored
                    // room is applied and the white flash begins.
                    com.stardew.craft.communitycenter.network.BundleClientData.INSTANCE
                            .markInteriorRefurbishedIfComplete();
                    com.stardew.craft.client.sound.StardewMusicManager.playOneShotForCutscene(
                            com.stardew.craft.sound.ModSounds.MUSIC_JUNIMO_STAR_SONG.get());
                }
            }
        }

        if (payload.cutsceneType() == CutscenePayload.TYPE_GOODBYE_DANCE) {
            var stage = payload.centerPos();
            switch (payload.phase()) {
                case CutscenePayload.PHASE_FREEZE -> {
                    farewell = true;
                    alpha = 0;
                    startEffect(Mode.FADE_TO_BLACK, 1, .05f);
                }
                case CutscenePayload.PHASE_APPEAR -> {
                    farewell = true;
                    // Look at the six-star fireplace first, then pull back to the hut and farmers.
                    EventCameraController.setPosition(stage.getX() + 7.5, stage.getY() + 2.3,
                            stage.getZ() + 2.8, 180, 11);
                    EventCameraController.moveTo(stage.getX() + 1.6, stage.getY() + 2.75,
                            stage.getZ() + 6.2, 175, 22, 64);
                    farewellCamera = true;
                    alpha = 1;
                    startEffect(Mode.FADE_FROM_BLACK, 0, .025f);
                }
                case CutscenePayload.PHASE_RESTORE -> {
                    clear();
                    startFlashWhite();
                }
            }
        }
    }

    private static boolean restoring;
    private static net.minecraft.world.phys.AABB hall;

    public static void poseFarmer(net.minecraft.world.entity.player.Player player,
                                  net.minecraft.client.model.PlayerModel<?> model, float age) {
        if (!restoring || currentCutsceneType != CutscenePayload.TYPE_AREA_RESTORE) return;
        boolean appear = currentPhase == CutscenePayload.PHASE_APPEAR;
        if (!appear && currentPhase != CutscenePayload.PHASE_GLOW) return;
        if (hall == null || !hall.contains(player.position())) return;
        float t = ticksSincePacket + net.minecraft.util.Mth.clamp(age - player.tickCount, 0, 1);
        if (appear) com.stardew.craft.client.model.FarmerStartle.apply(model, Math.min(1, t / 3));
        float tremor = net.minecraft.util.Mth.sin(t * 2.4F + player.getId()) * (appear ? .018F : .036F);
        model.head.yRot += tremor;
        model.leftArm.zRot += tremor;
        model.rightArm.zRot += tremor;
        com.stardew.craft.client.model.PlayerSkinLayers.follow(model);
    }
    private static boolean farewell;
    private static boolean farewellCamera;

    public static boolean inFarewell() {
        return farewell;
    }

    public static boolean holdsControls() {
        return restoring || farewell || JunimoNoteReveal.playing();
    }

    public static boolean showingFarmers() {
        return farewellCamera || JunimoNoteReveal.detached();
    }

    private static void startEffect(Mode mode, float target, float spd) {
        currentMode = mode;
        targetAlpha = target;
        speed = spd;
        active = true;
        if (mode == Mode.FLASH_WHITE) {
            alpha = 1.0f; // 闪白从满透明度开始
        }
    }

    /** Starts the same full-screen white flash used by restoration cutscenes. */
    public static void startFlashWhite() {
        startEffect(Mode.FLASH_WHITE, 1.0f, 0.0f);
    }

    /**
     * 每帧 tick 更新 (在 render 前调用)
     */
    public static void tick() {
        JunimoNoteReveal.tick(active || farewell || restoring);
        if (!active && !farewell && !restoring) return;

        ticksSincePacket++;
        if (ticksSincePacket > STALE_EFFECT_TIMEOUT_TICKS) {
            clear();
            return;
        }

        if (currentMode == Mode.FLASH_WHITE) {
            // 闪白：alpha 从 1.0 递减到 0
            alpha -= 0.04f; // ~25 tick = 1.25 秒
            if (alpha <= 0f) {
                alpha = 0f;
                active = false;
                currentMode = Mode.NONE;
            }
        } else if (currentMode == Mode.GLOW || currentMode == Mode.FADE_TO_BLACK) {
            // 渐变到目标
            if (alpha < targetAlpha) {
                alpha = Math.min(alpha + speed, targetAlpha);
            } else if (alpha > targetAlpha) {
                alpha = Math.max(alpha - speed, targetAlpha);
            }
        } else if (currentMode == Mode.FADE_FROM_BLACK) {
            alpha -= speed;
            if (alpha <= 0f) {
                alpha = 0f;
                active = false;
                currentMode = Mode.NONE;
            }
        }
    }

    /**
     * 在 HUD 渲染后调用，绘制全屏 overlay。
     */
    public static void render(GuiGraphics g) {
        if (JunimoNoteReveal.playing()) JunimoNoteReveal.render(g);
        if (!active || alpha <= 0.001f) return;

        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        int color;
        if (currentMode == Mode.FLASH_WHITE || currentMode == Mode.GLOW) {
            // 白色 overlay
            int a = (int) (alpha * 255) << 24;
            color = a | 0xFFFFFF;
        } else {
            // 黑色 overlay
            int a = (int) (alpha * 255) << 24;
            color = a;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.fill(0, 0, w, h, color);
        RenderSystem.disableBlend();
        if (currentCutsceneType == CutscenePayload.TYPE_AREA_RESTORE && currentPhase == CutscenePayload.PHASE_GLOW)
            RoomMessage.render(g, ticksSincePacket - AreaRestoreCutscene.GLOW_RISE);
    }

    /**
     * 清除当前效果。
     */
    public static void clear() {
        JunimoNoteReveal.reset();
        clearEffect();
    }

    private static void clearEffect() {
        RoomMessage.stop();
        restoring = false;
        hall = null;
        if (farewellCamera) EventCameraController.release();
        farewellCamera = false;
        farewell = false;
        active = false;
        currentMode = Mode.NONE;
        alpha = 0f;
        currentCutsceneType = -1;
        currentPhase = -1;
        currentAreaId = -1;
        ticksSincePacket = 0;
    }

    public static boolean isActive() {
        return active;
    }

    public static byte getCurrentPhase() {
        return currentPhase;
    }

    public static int getCurrentAreaId() {
        return currentAreaId;
    }
}
