package com.stardew.craft.aquarium;

/** Model units, +X is the fish's nose. Bounds include the rotated body, never just its centre. */
public final class AquariumMotion {
    public record Pose(double x, double y, double z, float yaw, float roll) {}
    private AquariumMotion() {}

    public static Pose sample(String movement, int slot, long seed, double seconds, double width, double height, double depth) {
        return sample(movement, slot, seed, seconds, width, height, depth, 3);
    }

    public static Pose sample(String movement, int slot, long seed, double seconds, double width, double height, double depth, int capacity) {
        return sample(movement, slot, seed, seconds, width, height, depth, capacity, capacity);
    }

    public static Pose sample(String movement, int slot, long seed, double seconds, double width, double height, double depth,
                              int capacity, int groundCapacity) {
        boolean jungle = groundCapacity > capacity;
        boolean compact = capacity == 1;
        double lane = compact ? .5 : (double) slot / (capacity - 1);
        boolean sanctuary = capacity == 6;
        double halfWidth = compact ? 13.4 : capacity == 4 ? 37.8 : sanctuary ? 51.8 : 28.8;
        double halfDepth = compact ? 5.5 : capacity == 4 ? 11.8 : 12.8;
        double sandY = compact ? 7 : capacity == 4 ? 9.2 : sanctuary ? 10.2 : 7.2;
        double surfaceY = compact ? 24 : capacity == 4 ? 31.8 : sanctuary ? 32.8 : 30.8;
        double phase = Math.floorMod(seed + slot * (jungle ? 2094L : 719L), 6283) / 1000.0;
        double radius = Math.hypot(width, depth) * .5;
        double x, y, z, yaw = 0, roll = 0;
        double floor = sandY + .15 + height / 2, ceiling = surfaceY - .3 - height / 2;
        if (slot >= capacity || movement.equals("frog")) {
            int ground = Math.floorMod(slot - capacity, groundCapacity);
            double center = compact ? -3 : (2.0 * ground / (groundCapacity - 1) - 1) * (halfWidth - 10.8);
            double t = seconds * .12 + phase;
            double wander = switch (movement) { case "static" -> 0; case "front_crawl" -> 1.1; case "crawl" -> 2.1; default -> 3.4; };
            x = center + Math.sin(t) * wander;
            z = (compact ? -1 : jungle ? 0 : -6.5) + Math.cos(t * .7) * (movement.equals("static") ? 0 : .7);
            y = floor;
            yaw = Math.cos(t) >= 0 ? 0 : 180;
            // Ease the turn while almost stationary, instead of snapping through 180 degrees.
            if (wander > 0) yaw = 90 - 90 * Math.tanh(Math.cos(t) * 4);
            if (movement.equals("frog")) {
                double hop = (seconds + phase) % 8;
                if (hop < .8) y += 2.3 * Math.sin(hop / .8 * Math.PI);
            }
        } else if (movement.equals("float")) {
            x = (2 * lane - 1) * (halfWidth - 14.8) + Math.sin(seconds * .22 + phase) * 2;
            z = (jungle ? 3 : -1) + Math.cos(seconds * .18 + phase) * 2;
            y = floor + (ceiling - floor) * .72 + Math.sin(seconds * .7 + phase) * .5;
            yaw = Math.sin(seconds * .14 + phase) * 28;
            roll = Math.sin(seconds * .8 + phase) * 3;
        } else {
            double speed = movement.equals("cephalopod") ? .16 : movement.equals("eel") ? .19 : .21;
            double angle = seconds * speed + phase + .18 * Math.sin(seconds * .43 + phase);
            double rx = Math.max(2, halfWidth - .3 - radius), rz = Math.max(1, (jungle ? 7.5 : halfDepth - .3) - radius);
            x = Math.cos(angle) * rx; z = (jungle ? 3.4 : 0) + Math.sin(angle) * rz;
            yaw = Math.toDegrees(Math.atan2(Math.cos(angle) * rz, -Math.sin(angle) * rx));
            y = floor + (ceiling - floor) * (.4 + lane * .36) + Math.sin(seconds * .5 + phase) * .5;
            roll = Math.sin(seconds * 1.2 + phase) * (movement.equals("eel") ? 3 : 1.5);
        }
        double a = Math.toRadians(yaw), r = Math.toRadians(roll);
        double rotatedWidth = Math.abs(Math.cos(r)) * width + Math.abs(Math.sin(r)) * height;
        double halfX = (Math.abs(Math.cos(a)) * rotatedWidth + Math.abs(Math.sin(a)) * depth) / 2;
        double halfZ = (Math.abs(Math.sin(a)) * rotatedWidth + Math.abs(Math.cos(a)) * depth) / 2;
        double halfY = (Math.abs(Math.sin(r)) * width + Math.abs(Math.cos(r)) * height) / 2;
        // Reserve the rear planting bed and the two front corners for the permanent foliage.
        if (jungle) {
            x = com.stardew.craft.port.PortJava.clamp(x, -28 + halfX, 28 - halfX);
            z = com.stardew.craft.port.PortJava.clamp(z, -4.6 + halfZ, (Math.abs(x) + halfX > 18 ? 11.3 : 12.6) - halfZ);
        }
        return new Pose(com.stardew.craft.port.PortJava.clamp(x, -halfWidth + halfX, halfWidth - halfX),
                com.stardew.craft.port.PortJava.clamp(y, sandY + halfY, surfaceY - halfY), com.stardew.craft.port.PortJava.clamp(z, -halfDepth + halfZ, halfDepth - halfZ),
                (float) yaw, (float) roll);
    }
}
