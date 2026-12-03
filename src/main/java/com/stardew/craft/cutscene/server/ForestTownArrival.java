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

/** Town (0,90) is a continuous walk from the forest in the MC map. */
public final class ForestTownArrival {
    private static final double TOWN_EDGE = -40;
    private static final Set<ServerPlayer> approaching = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerPlayer> arrived = Collections.newSetFromMap(new WeakHashMap<>());

    private ForestTownArrival() {}

    public static void bootstrap() {
        StardewCutsceneTriggers.register(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "forest_to_town"),
                Codec.unit(Unit.INSTANCE), (player, unused) -> arrived.contains(player));
    }

    public static void reset(ServerPlayer player) {
        approaching.remove(player);
        arrived.remove(player);
    }

    public static void sample(ServerPlayer player) {
        boolean fromForest = approaching.remove(player);
        arrived.remove(player);
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || player.isSpectator()
                || player.getY() < 63 || player.getY() > 66.5 || player.getZ() < 40 || player.getZ() >= 45) return;
        double x = player.getX();
        if (x >= TOWN_EDGE - 12 && x < TOWN_EDGE) approaching.add(player);
        else if (fromForest && x >= TOWN_EDGE && x < TOWN_EDGE + 12) arrived.add(player);
    }
}
