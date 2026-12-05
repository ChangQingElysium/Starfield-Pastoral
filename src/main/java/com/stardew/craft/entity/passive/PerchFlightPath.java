package com.stardew.craft.entity.passive;

import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Roof-safe arcs between perches, with optional bends around interior scenery. */
public final class PerchFlightPath {
    private PerchFlightPath() {}

    public record Leg(Vec3 start, Vec3 end, double length, double arc) {
        public Vec3 point(double t) {
            return start.lerp(end,t).add(0, Math.sin(t*Math.PI)*arc, 0);
        }
    }
    private static Leg span(Predicate<Vec3> clear, Vec3 from, Vec3 to) {
        double length = from.distanceTo(to);
        int steps = (int)Math.ceil(length*4);
        double high = length >= 7 ? 200./64 : length >= 5 ? 150./64 : 20./64;
        for (double arc : new double[]{high,high*.4,0}) {
            var leg = new Leg(from,to,length,arc);
            boolean open = true;
            for (int i=1; i<=steps; i++) {
                if (!clear.test(leg.point((double)i/steps))) { open=false; break; }
            }
            if (open) return leg;
        }
        return null;
    }

    // Breadth-first over the handful of authored bends. A direct, roof-safe arc is tried first.
    public static List<Leg> route(Vec3 start, Vec3 end, List<Vec3> corridor, Predicate<Vec3> clear) {
        var nodes = new ArrayList<Vec3>();
        nodes.add(start); nodes.add(end); nodes.addAll(corridor);
        var seen = new boolean[nodes.size()];
        var queue = new java.util.ArrayDeque<Integer>();
        var pred = new int[nodes.size()];
        var incoming = new Leg[nodes.size()];
        queue.add(0); seen[0]=true;
        while (!queue.isEmpty()) {
            int i = queue.remove();
            for (int j=1; j<nodes.size(); j++) {
                if (seen[j] || nodes.get(i).distanceToSqr(nodes.get(j))<1e-12) continue;
                var leg = span(clear,nodes.get(i),nodes.get(j));
                if (leg==null) continue;
                seen[j]=true; pred[j]=i; incoming[j]=leg;
                if (j==1) {
                    var path = new ArrayList<Leg>();
                    for (int k=j; k!=0; k=pred[k]) path.addFirst(incoming[k]);
                    return path;
                }
                queue.add(j);
            }
        }
        return List.of();
    }

}
