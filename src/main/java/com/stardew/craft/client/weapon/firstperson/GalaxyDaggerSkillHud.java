package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.glow.GalaxyDaggerSkillPixels;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The star leap's landing as the leaper sees it: pixel star lines rush in from the four edges of
 * the screen and stop short of the middle, so the view itself is never tinted. Drawn in the hand
 * pass, in view space, on a grid of screen cells as big as the departure silhouette's.
 *
 * <p>Mirrors {@code edgeStreaks} in {@code build/work/weapon-vfx-craft/preview/galaxy_dagger_leap.js}.
 */
public final class GalaxyDaggerSkillHud {
    private static double leapAt = Double.NEGATIVE_INFINITY;

    private GalaxyDaggerSkillHud() {}

    /** The local player has just landed a star leap. */
    public static void leap(double nowMs) {
        leapAt = nowMs;
    }

    static void render(PoseStack pose, MultiBufferSource buffers, double now, double handFov) {
        float t = (float) (now - leapAt);
        if (t < 0 || t > GalaxyDaggerSkillPixels.EDGE_MS) return;
        var window = Minecraft.getInstance().getWindow();
        int cell = GalaxyDaggerSkillPixels.cell(window.getHeight());
        int w = Math.max(1, window.getWidth() / cell), h = Math.max(1, window.getHeight() / cell);
        float ty = (float) Math.tan(Math.toRadians(handFov) / 2), tx = ty * window.getWidth() / window.getHeight();
        float z = 0.5f, size = 2 * ty * z / h;
        Matrix4f m = pose.last().pose();
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, 1, 0);
        GalaxyDaggerSkillPixels.edgeStreaks((x, y, ch) -> {
            float nx = (x + 0.5f) / w * 2 - 1, ny = 1 - (y + 0.5f) / h * 2;
            PixelCanvas.square(buffers, m, new Vector3f(nx * tx * z, ny * ty * z, -z), right, up, size * 1.02f,
                    GalaxyDaggerSkillPixels.rgb(ch));
        }, t, w, h);
    }
}
