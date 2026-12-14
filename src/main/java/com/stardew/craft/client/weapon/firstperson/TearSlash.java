package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.stardew.craft.client.weapon.SingularityClientState;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The infinity blade's skill cut: a wide arc that tears space. A white-to-gold line at the edge, a
 * body of void with now and then a star, a pink lip on the far side. It closes from the tail to the
 * head, the lips folding onto the edge, and leaves a gold seam that goes out a pixel at a time.
 * From 12 stacks (and not in the evolve skill, which is already gold) the lips are gold.
 *
 * <p>Mirrors {@code TearSlash} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
final class TearSlash extends PixelSlash {
    private final boolean evolved;

    TearSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        evolved = SingularityClientState.getStacks(null) >= InfinityPixels.EVOLVED
                && !"singularity_evolve".equals(clip.name());
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 160, 0xFFE6B0, 0xFFB84A, 0xC06A20);
    }

    @Override
    float haloStrength() {
        return 0.22f;
    }

    @Override
    int tipColor() {
        return 0xFFC86A;
    }

    @Override
    int starColor() {
        return 0xFFF6E0;
    }

    @Override
    int[] palette() {
        return InfinityPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx, w0 = width(a, len, h);
        if (w0 <= 0.4f || dpx < 0) return Float.NaN;
        float s = a / len, tau = t - pass;
        float life = (150 + 120 * (1 - s)) * style.life();
        float close = Math.max(0, Math.min(1, (tau - life * 0.35f) / (life * 0.65f))), w = w0 * (1 - close);
        int fa = (int) Math.floor(a);
        if (close >= 1) {
            if (dpx < 1 && tau < life + 70 + 60 * h32((int) Math.floor(a / 3), 1, 121))
                return h32(fa, (int) Math.floor(t / 40), 122) < 0.2f ? 0 : 4;
            return Float.NaN;
        }
        if (dpx >= w + 1) return Float.NaN;
        if (dpx < 1) return s < 0.25f && tau < 60 ? 0 : h32(fa, (int) Math.floor(t / 40), 123) < 0.15f ? 0 : evolved ? 4 : s < 0.5f ? 1 : 4;
        if (dpx < 2) return s < 0.4f ? 4 : 9;
        if (dpx >= w) return evolved ? 4 : s < 0.5f ? 2 : 3;
        if (dpx >= w - 1) return 7;
        return h32(fa, (int) Math.floor(dpx), (int) Math.floor(t / 100) + 5) < 0.03f ? 2 : 8;
    }
}
