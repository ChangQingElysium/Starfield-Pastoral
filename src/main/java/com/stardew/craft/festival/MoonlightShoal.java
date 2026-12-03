package com.stardew.craft.festival;

import java.util.List;
import net.minecraft.world.phys.Vec3;

final class MoonlightShoal {
    // The 500 ms pose, Lewis's second pose, 400 ms and 6 s wait separate boat release and jelly arrival.
    static final int ARRIVAL_TICK = 150;
    static final int MUSIC_TICK = ARRIVAL_TICK + 200;

    enum Form {
        REGULAR(1, 16, 60), SMALL(1.5, 10, 50), GREEN(.5, 16, 80);
        final double speed, amplitude;
        final int period;
        Form(double pixelsPerFrame, double amplitudePixels, int periodTicks) {
            speed = pixelsPerFrame * 3 / 64;
            amplitude = amplitudePixels / 64;
            period = periodTicks;
        }
    }

    record Swimmer(int tileX, int stopY, int delayTicks, Form form) {
        Vec3 beachPosition(long age) {
            // Lanes west of the fishing pier and east of the fish shop stay on the seaward side
            // of those piers. The middle channel and the green jelly retain the source spacing.
            double shorelineOffset = tileX <= 9 ? -7 : tileX >= 45 ? 16 : 0;
            return position(new Vec3(49.5 + shorelineOffset, 60, 156.5), age);
        }

        Vec3 position(Vec3 boatOrigin, long age) {
            // TemporaryAnimatedSprite.update applies xPeriodic in place of motion.X, including the green jelly.
            double x = tileX - 22 + form.amplitude * Math.sin(2 * Math.PI * (age % form.period) / form.period);
            double z = Math.max(stopY, 49 - form.speed * age) - 36;
            return boatOrigin.add(x, -.55, z);
        }
    }

    // Event.addSpecificTemporarySprite("moonlightJellies"), in source order. Each original map tile is one block.
    static final List<Swimmer> SWIMMERS = List.of(
        new Swimmer(26, 40, 200, Form.REGULAR),
        new Swimmer(29, 40, 0, Form.REGULAR),
        new Swimmer(31, 41, 240, Form.REGULAR),
        new Swimmer(20, 27, 280, Form.REGULAR),
        new Swimmer(17, 29, 390, Form.REGULAR),
        new Swimmer(16, 32, 406, Form.REGULAR),
        new Swimmer(17, 39, 430, Form.REGULAR),
        new Swimmer(16, 44, 448, Form.REGULAR),
        new Swimmer(12, 42, 464, Form.REGULAR),
        new Swimmer(9, 43, 480, Form.REGULAR),
        new Swimmer(18, 30, 492, Form.REGULAR),
        new Swimmer(33, 40, 512, Form.REGULAR),
        new Swimmer(36, 39, 538, Form.REGULAR),
        new Swimmer(21, 34, 560, Form.SMALL),
        new Swimmer(20, 35, 570, Form.SMALL),
        new Swimmer(22, 36, 570, Form.SMALL),
        new Swimmer(33, 43, 580, Form.SMALL),
        new Swimmer(36, 43, 600, Form.SMALL),
        new Swimmer(28, 38, 640, Form.GREEN),
        new Swimmer(40, 40, 200, Form.REGULAR),
        new Swimmer(42, 43, 0, Form.REGULAR),
        new Swimmer(43, 41, 240, Form.REGULAR),
        new Swimmer(45, 39, 280, Form.REGULAR),
        new Swimmer(46, 29, 390, Form.REGULAR),
        new Swimmer(48, 35, 406, Form.REGULAR),
        new Swimmer(49, 40, 430, Form.REGULAR),
        new Swimmer(50, 30, 448, Form.REGULAR),
        new Swimmer(51, 33, 464, Form.REGULAR),
        new Swimmer(52, 38, 480, Form.REGULAR),
        new Swimmer(53, 35, 492, Form.REGULAR),
        new Swimmer(54, 30, 512, Form.REGULAR),
        new Swimmer(55, 40, 538, Form.REGULAR),
        new Swimmer(4, 30, 480, Form.REGULAR),
        new Swimmer(5, 40, 492, Form.REGULAR),
        new Swimmer(3, 34, 512, Form.REGULAR),
        new Swimmer(6, 37, 538, Form.REGULAR),
        new Swimmer(8, 42, 538, Form.REGULAR),
        new Swimmer(50, 42, 570, Form.SMALL),
        new Swimmer(51, 43, 570, Form.SMALL),
        new Swimmer(52, 44, 580, Form.SMALL)
    );

    private MoonlightShoal() {}
}
