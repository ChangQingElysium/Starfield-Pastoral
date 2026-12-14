package com.stardew.craft.client.weapon.firstperson;

import org.joml.Vector3f;

/**
 * The view's right and up in the space a blade effect is drawn in. The hand pass draws in
 * camera space, where they are x and y; third-person effects are drawn in the holder's body
 * space and set them for the duration of that draw.
 */
public final class ViewBasis {
    private static final Vector3f RIGHT = new Vector3f(1, 0, 0), UP = new Vector3f(0, 1, 0);

    private ViewBasis() {}

    static Vector3f right() {
        return new Vector3f(RIGHT);
    }

    static Vector3f up() {
        return new Vector3f(UP);
    }

    static void set(Vector3f right, Vector3f up) {
        RIGHT.set(right);
        UP.set(up);
    }

    static void reset() {
        RIGHT.set(1, 0, 0);
        UP.set(0, 1, 0);
    }
}
