package com.stardew.craft.monster;

import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoyalSerpentTrailTest {
    @Test
    void linksFollowTheTravelDistanceAroundAnElevatedCorner() {
        var trail = new RoyalSerpentTrail();
        Vec3 head = new Vec3(2, 1, 1.5);
        trail.advance(Vec3.ZERO);
        trail.advance(new Vec3(2, 0, 0));
        trail.advance(new Vec3(2, 1, 0));
        trail.advance(head);

        assertEquals(List.of(new Vec3(2, 1, .5), new Vec3(2, .5, 0),
                new Vec3(1.5, 0, 0), new Vec3(.5, 0, 0)), trail.segments(head, 8));
        assertEquals(2, trail.segments(head, 2).size());
    }

    @Test
    void coiledLinksExtendWithMovementAndResetOnTeleport() {
        var trail = new RoyalSerpentTrail();
        trail.advance(Vec3.ZERO);
        assertTrue(trail.segments(Vec3.ZERO, 18).isEmpty());
        for (int i = 1; i <= 600; i++) trail.advance(new Vec3(i * .05, 0, 0));
        var segments = trail.segments(new Vec3(30, 0, 0), 99);
        assertEquals(18, segments.size());
        assertEquals(12, segments.getLast().x, 1e-9);

        for (int i = 0; i < 600; i++) trail.advance(new Vec3(30, 0, 0));
        assertEquals(segments, trail.segments(new Vec3(30, 0, 0), 18));
        Vec3 nextRoom = new Vec3(30, 0, 20);
        trail.advance(nextRoom);
        assertTrue(trail.segments(nextRoom, 18).isEmpty());
    }

    @Test
    void savedPathRetainsItsOrderAndPrecisionAtLargeWorldCoordinates() {
        Vec3 start = new Vec3(-29_999_000.123, 63.003, 29_999_000.367);
        Vec3 head = start.add(0, 0, 2);
        var trail = new RoyalSerpentTrail();
        trail.advance(start);
        trail.advance(start.add(0, 0, 1));
        trail.advance(head);

        var restored = new RoyalSerpentTrail();
        var save = trail.save();
        restored.load(save);
        assertEquals(save, restored.save());
        Vec3 expected = trail.segments(head, 1).getFirst();
        assertTrue(expected.distanceTo(restored.segments(head, 1).getFirst()) < .008);
    }

    @Test
    void networkBodyUsesSignedLocalOffsetsAndAnAbsoluteWorldAnchor() {
        Vec3 origin = new Vec3(29_999_000.25, 52.125, -29_999_000.5);
        var centers = List.of(origin, origin.add(-.5, 1, .25), origin.add(.5, -1, -.5));
        long[] packet = RoyalSerpentTrail.packRelative(centers);
        assertEquals(5, packet.length);
        assertEquals(centers, RoyalSerpentTrail.unpackRelative(packet));
        assertEquals(List.of(), RoyalSerpentTrail.unpackRelative(RoyalSerpentTrail.packRelative(List.of())));
    }

    @Test
    void normalAndBothRareSpawnRollsProduceExactlyTheSupportedLengths() {
        var random = RandomSource.create(2511);
        var counts = new java.util.TreeSet<Integer>();
        for (int i = 0; i < 20_000; i++) counts.add(RoyalSerpentTrail.rollSegments(random));
        assertEquals(new java.util.TreeSet<>(List.of(3, 4, 5, 6, 7, 8, 9, 12, 15, 18)), counts);
    }
}
