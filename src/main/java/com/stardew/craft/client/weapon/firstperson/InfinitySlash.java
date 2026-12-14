package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.SingularityClientState;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The infinity blade's swing: the galaxy sword's rift of night in the void palette (pink-white edge,
 * gold lining, violet to void-black inside). When the cut is done a gold-white glint runs down the
 * edge from the tip, only where the edge still shows. From 12 singularity stacks (evolved) the edge
 * behind the head turns gold, an accretion rim round the cut.
 *
 * <p>Mirrors {@code InfinitySlash} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
final class InfinitySlash extends PixelSlash {
    private final boolean evolved;

    InfinitySlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        evolved = SingularityClientState.getStacks(null) >= InfinityPixels.EVOLVED;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 420 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xF08AE0, 0xA848E0, 0x3C1680);
    }

    @Override
    float haloStrength() {
        return 0.38f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xFF8ADC;
    }

    @Override
    int starColor() {
        return 0xFFF4E0;
    }

    @Override
    int[] palette() {
        return InfinityPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        float b = GalaxyPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
        if (Float.isNaN(b) || dpx >= 1.2f) return b;
        float g = (t - cut - 15) * 0.55f, d = Math.abs(a - g);
        if (t > cut + 15 && d < 2.5f) return d < 1 ? 0 : 4;
        // The accretion rim: the edge's pink and magenta turn gold.
        return evolved && (b == 2 || b == 3) ? 4 : b;
    }
}
