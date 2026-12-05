package com.stardew.craft.cutscene.server;

import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.cutscene.StardewCutsceneTriggers;
import com.stardew.craft.core.ModDimensions;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;

/** Both western Town entrances are continuous roads in the MC map. */
public final class ForestTownArrival {
    private static final Crossing FOREST = new Crossing(-40, 40, 45);
    // Town (0,54). The bus road meets town paving between the hillside and the fence.
    private static final Crossing BUS_STOP = new Crossing(-31, -12, -7);

    private static final class Crossing {
        private final double edge, north, south;
        private final Set<ServerPlayer> approaching = Collections.newSetFromMap(new WeakHashMap<>());
        private final Set<ServerPlayer> arrived = Collections.newSetFromMap(new WeakHashMap<>());

        private Crossing(double edge, double north, double south) {
            this.edge = edge;
            this.north = north;
            this.south = south;
        }

        private void register(String id) {
            StardewCutsceneTriggers.register(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, id),
                    Codec.unit(Unit.INSTANCE), (player, unused) -> arrived.contains(player));
        }

        private void sample(ServerPlayer player) {
            boolean fromWest = approaching.remove(player);
            arrived.remove(player);
            if (player.getZ() < north || player.getZ() >= south) return;
            double x = player.getX();
            if (x >= edge - 12 && x < edge) approaching.add(player);
            else if (fromWest && x >= edge && x < edge + 12) arrived.add(player);
        }

        private void reset(ServerPlayer player) {
            approaching.remove(player);
            arrived.remove(player);
        }
    }

    private ForestTownArrival() {}

    public static void bootstrap() {
        FOREST.register("forest_to_town");
        BUS_STOP.register("bus_stop_to_town");
    }

    public static void reset(ServerPlayer player) {
        FOREST.reset(player);
        BUS_STOP.reset(player);
    }

    public static void sample(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || player.isSpectator()
                || player.getY() < 63 || player.getY() > 66.5) {
            reset(player);
            return;
        }
        FOREST.sample(player);
        BUS_STOP.sample(player);
    }
}
