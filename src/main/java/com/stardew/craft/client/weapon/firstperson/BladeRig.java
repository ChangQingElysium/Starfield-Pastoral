package com.stardew.craft.client.weapon.firstperson;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Turns a {@link BladeMotion.Pose} into the forearm and item transforms, in hand-camera space
 * for a right-handed player. A left-handed player gets the mirror image of the same transforms.
 */
public final class BladeRig {
    /** Grip and tip on the item sprite, in centred model units (x right, y up, ±0.5). */
    public record Anchors(Vector3f grip, Vector3f tip) {}

    /** Pommel and tip of each sprite; the grip between them depends on the weapon's rig. */
    private static final Map<TextureAtlasSprite, Anchors> ENDS = new WeakHashMap<>();
    private static final Matrix4f MIRROR = new Matrix4f().scaling(-1, 1, 1);

    private BladeRig() {}

    /** The hand closes a little above the pommel, along the diagonal the weapon sprites are drawn on. */
    public static Anchors anchors(TextureAtlasSprite sprite) {
        return anchors(sprite, 0.22f);
    }

    /** {@code grip}: where the fist closes, as a fraction from pommel to tip. */
    public static Anchors anchors(TextureAtlasSprite sprite, float grip) {
        Anchors ends = ENDS.computeIfAbsent(sprite, BladeRig::findEnds);
        return new Anchors(new Vector3f(ends.grip()).lerp(ends.tip(), grip), ends.tip());
    }

    /** Pommel (in the grip slot) and tip. */
    private static Anchors findEnds(TextureAtlasSprite sprite) {
        var contents = sprite.contents();
        Vector3f pommel = new Vector3f(-0.47f, -0.47f, 0), tip = new Vector3f(0.47f, 0.47f, 0);
        float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        for (int y = 0; y < contents.height(); y++) {
            for (int x = 0; x < contents.width(); x++) {
                if (contents.isTransparent(0, x, y)) continue;
                float px = (x + 0.5f) / contents.width() - 0.5f;
                float py = 0.5f - (y + 0.5f) / contents.height();
                if (px + py < min) { min = px + py; pommel.set(px, py, 0); }
                if (px + py > max) { max = px + py; tip.set(px, py, 0); }
            }
        }
        return new Anchors(pommel, tip);
    }

    /** Forearm frame at the palm: +y runs from the shoulder through the fist, the thumb side (-z) turns toward the blade. */
    public static Matrix4f arm(BladeMotion motion, BladeMotion.Pose pose) {
        Vector3f forearm = new Vector3f(pose.palm()).sub(motion.shoulder);
        Vector3f thumb = aim(pose).negate();
        return place(pose.palm(), keepY(forearm, thumb));
    }

    /** Blade frame at the palm: -z along the blade, +y toward the edge. */
    public static Matrix4f blade(BladeMotion.Pose pose) {
        return place(pose.palm(), keepZ(aim(pose).negate(), pose.edge()));
    }

    /** Full item transform: the sprite's grip sits in the palm and its tip runs along the blade frame. */
    public static Matrix4f item(BladeMotion motion, BladeMotion.Pose pose, Anchors anchors) {
        float s = motion.itemScale;
        return blade(pose).mul(gripRotation(anchors)).scale(s)
                .translate(-anchors.grip().x, -anchors.grip().y, -anchors.grip().z);
    }

    public static Vector3f point(Matrix4f item, Vector3f model) {
        return item.transformPosition(model, new Vector3f());
    }

    /** Conjugates a right-hand transform by the x mirror; the result is still a proper rotation. */
    public static Matrix4f mirrored(Matrix4f right) {
        return new Matrix4f(MIRROR).mul(right).mul(MIRROR);
    }

    public static Vector3f aim(BladeMotion.Pose pose) {
        Vector3f dir = new Vector3f(pose.aim()).sub(pose.palm());
        return dir.lengthSquared() < 1.0E-8f ? new Vector3f(0, 1, 0) : dir.normalize();
    }

    /** Maps the sprite's grip-to-tip axis to -z and the edge side to +y; the sprite face ends up on x. */
    static Matrix4f gripRotation(Anchors anchors) {
        Vector3f b = new Vector3f(anchors.tip()).sub(anchors.grip());
        b.z = 0;
        if (b.lengthSquared() < 1.0E-8f) b.set(1, 1, 0);
        b.normalize();
        Vector3f e = new Vector3f(b.y, -b.x, 0);
        Matrix3f source = new Matrix3f(b, e, new Vector3f(0, 0, 1));
        Matrix3f target = new Matrix3f(new Vector3f(0, 0, -1), new Vector3f(0, 1, 0), new Vector3f(-1, 0, 0));
        return new Matrix4f(target.mul(source.transpose()));
    }

    static Matrix4f place(Vector3f origin, Matrix3f basis) {
        return new Matrix4f().translation(origin).mul(new Matrix4f(basis));
    }

    /** Orthonormal basis with y along {@code y} and z as close to {@code zHint} as allows. */
    static Matrix3f keepY(Vector3f y, Vector3f zHint) {
        Vector3f ny = new Vector3f(y).normalize();
        Vector3f nz = new Vector3f(zHint).sub(new Vector3f(ny).mul(zHint.dot(ny)));
        if (nz.lengthSquared() < 1.0E-8f) nz = new Vector3f(0, 0, 1).cross(ny);
        nz.normalize();
        return new Matrix3f(new Vector3f(ny).cross(nz), ny, nz);
    }

    /** Orthonormal basis with z along {@code z} and y as close to {@code yHint} as allows. */
    static Matrix3f keepZ(Vector3f z, Vector3f yHint) {
        Vector3f nz = new Vector3f(z).normalize();
        Vector3f ny = new Vector3f(yHint).sub(new Vector3f(nz).mul(yHint.dot(nz)));
        if (ny.lengthSquared() < 1.0E-8f) ny = new Vector3f(nz).cross(new Vector3f(1, 0, 0));
        ny.normalize();
        return new Matrix3f(new Vector3f(ny).cross(nz), ny, nz);
    }
}
