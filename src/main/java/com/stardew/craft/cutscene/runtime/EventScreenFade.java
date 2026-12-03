package com.stardew.craft.cutscene.runtime;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.TemporaryGuiVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Simple screen fade overlay for the cutscene event system.
 * Separate from the CC {@link com.stardew.craft.communitycenter.cutscene.ScreenFade}
 * to avoid coupling.
 */
@OnlyIn(Dist.CLIENT)
public final class EventScreenFade {

    private EventScreenFade() {}

    private static long sequence;
    private static long returnSequence;
    private static int returnTicks;
    private static String returnAnchor;
    private static BlockPos landingFeet;
    private static Direction landingFacing;
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> returnLevel;
    private static int tint;
    private static float alpha = 0f;
    private static float alphaPerTick = 0f;
    private static boolean fadingOut = false;
    private static boolean active = false;

    /** 屏幕基本变黑时强制隐藏 HUD（含 hotbar 物品、状态栏、自定义任务 HUD 等）。 */
    private static final float HIDE_HUD_THRESHOLD = 0.5f;
    private static boolean hidingGui = false;

    public static void startFadeToBlack(int ticks) {
        ++sequence;
        tint = 0;
        alpha = 0f;
        alphaPerTick = 1.0f / ticks;
        fadingOut = true;
        active = true;
    }

    public static void startFadeFromBlack(int ticks) {
        ++sequence;
        tint = 0;
        alpha = 1f;
        alphaPerTick = 1.0f / ticks;
        fadingOut = false;
        active = true;
    }

    public static void flashWhite(int ticks) {
        startFadeFromBlack(ticks);
        tint = 0xffffff;
    }

    /** Keeps the frame black until a later fade-from-black command takes ownership. */
    public static void holdBlack() {
        ++sequence;
        tint = 0;
        alpha = 1f;
        alphaPerTick = 0f;
        fadingOut = true;
        active = true;
        updateHideGui();
    }

    public static void holdForReturn(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> destination) {
        holdForReturn(destination, null);
    }

    public static void holdForReturn(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> destination,
                                     String anchor) {
        holdBlack();
        returnAnchor = anchor;
        landingFeet = null;
        returnLevel = destination;
        returnSequence = sequence;
        returnTicks = 0;
    }

    /** A boat can move between two distant chunks in the same dimension. */
    public static void holdForLanding(ResourceKey<Level> destination, BlockPos feet, Direction facing) {
        holdForReturn(destination);
        landingFeet = feet;
        landingFacing = facing;
    }

    private static boolean landingViewReady(Minecraft mc) {
        if (landingFeet == null) return true;
        if (!mc.levelRenderer.isChunkCompiled(landingFeet.below())) return false;
        // An occluded section behind the fish shop wall may never be built. Stop each sightline
        // at its first obstruction. At an open quay also wait for the near shore on both sides.
        var eye = Vec3.atCenterOf(landingFeet).add(0,1,0);
        var side = landingFacing.getClockWise();
        for (int offset=-10; offset<=10; offset+=10) {
            var end = eye.relative(landingFacing,26).relative(side,offset);
            var hit = mc.level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
            var at = BlockPos.containing(hit.getLocation());
            if (!mc.level.hasChunkAt(at) || !mc.levelRenderer.isChunkCompiled(at)) return false;
        }
        return true;
    }

    public static void tick() {
        if (returnLevel != null) {
            var mc = Minecraft.getInstance();
            if (sequence != returnSequence) returnLevel = null;
            else if (++returnTicks >= (landingFeet == null ? 600 : 80) || (mc.level != null && mc.player != null
                    && mc.level.dimension() == returnLevel && !mc.player.isSpectator()
                    && atReturnAnchor(mc) && mc.level.hasChunkAt(mc.player.blockPosition())
                    && mc.levelRenderer.isChunkCompiled(mc.player.blockPosition().below()) && landingViewReady(mc))) {
                returnLevel = null;
                release(returnSequence, landingFeet == null ? 10 : 12);
                landingFeet = null;
            }
        }
        if (active) {
            if (fadingOut) {
                alpha += alphaPerTick;
                if (alpha >= 1f) {
                    alpha = 1f;
                }
            } else {
                alpha -= alphaPerTick;
                if (alpha <= 0f) {
                    alpha = 0f;
                    active = false;
                }
            }
        }
        updateHideGui();
    }

    private static boolean atReturnAnchor(Minecraft mc) {
        if (landingFeet != null) return landingFeet.closerToCenterThan(mc.player.position(),8);
        if (returnAnchor == null) return true;
        var feet = CutsceneAnchorRegistry.get(returnAnchor);
        return feet != null && mc.player.position().distanceToSqr(feet) < 4;
    }

    /**
     * 屏幕基本变黑时强制 {@code mc.options.hideGui = true}，让所有 vanilla 层
     * （hotbar 物品、生命/经验/食物条）和已正确尊重 hideGui 的自定义 HUD（如 QuestIconHud）
     * 一并隐藏。
     *
     * 通过共享所有权协调器与剧情播放器共存，最后一个临时隐藏者退出时才恢复玩家原始设置。
     */
    private static void updateHideGui() {
        boolean wantHide = active && alpha >= HIDE_HUD_THRESHOLD;
        if (wantHide) {
            hidingGui = true;
            TemporaryGuiVisibility.acquire(TemporaryGuiVisibility.Owner.SCREEN_FADE);
        } else if (hidingGui) {
            hidingGui = false;
            TemporaryGuiVisibility.release(TemporaryGuiVisibility.Owner.SCREEN_FADE);
        }
    }

    public static void render(GuiGraphics g) {
        if (!active && alpha <= 0.001f) return;

        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        int a = (int) (alpha * 255) << 24;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.fill(0, 0, w, h, a | tint);
        RenderSystem.disableBlend();
    }

    public static void clear() {
        ++sequence;
        tint = 0;
        alpha = 0f;
        active = false;
        if (hidingGui) {
            hidingGui = false;
            TemporaryGuiVisibility.release(TemporaryGuiVisibility.Owner.SCREEN_FADE);
        }
    }

    /** Identifies the current fade so a delayed transition cannot release a newer event's overlay. */
    public static long sequence() { return sequence; }

    public static void release(long expectedSequence, int ticks) {
        if (expectedSequence != sequence) return;
        ++sequence;
        fadingOut = false;
        alphaPerTick = alpha / Math.max(1, ticks);
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isHidingGui() {
        return hidingGui;
    }
}
