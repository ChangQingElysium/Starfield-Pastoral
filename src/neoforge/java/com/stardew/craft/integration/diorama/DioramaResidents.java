package com.stardew.craft.integration.diorama;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.runtime.ResidentMapService;
import com.stardew.craft.npc.runtime.ResidentMapService.Pin;
import dev.diorama.api.DimensionId;
import dev.diorama.api.DioramaAddon;
import dev.diorama.api.DioramaApi;
import dev.diorama.api.DioramaEntrypoint;
import dev.diorama.api.LayerContent;
import dev.diorama.api.MapLayer;
import dev.diorama.api.Marker;
import dev.diorama.api.ResourceId;
import dev.diorama.api.World;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Discovered by Diorama 0.12+ on the client. Residents show only as these named markers; DioramaRadarMixin keeps them off the radar. */
@DioramaEntrypoint
public final class DioramaResidents implements DioramaAddon {
    private DioramaApi api;
    private MapLayer layer;
    private ClientLevel level;
    private World lastWorld;
    private List<Pin> lastPins = List.of();
    private String lastLanguage = "";
    private int nextRequest;

    @Override
    public void onReady(DioramaApi api) {
        this.api = api;
        this.layer = api.openLayer("residents");
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        if (!layer.isOpen()) return;
        var client = Minecraft.getInstance();
        if (level != client.level) {
            level = client.level;
            nextRequest = 0;
            if (ResidentMapNetwork.ClientPositions.level != level) ResidentMapNetwork.ClientPositions.clear();
        }
        var connection = client.getConnection();
        if (level != null && connection != null && activeDimension(level)
                && nextRequest-- <= 0 && NetworkRegistry.hasChannel(connection, ResidentMapNetwork.Request.TYPE.id())) {
            PacketDistributor.sendToServer(new ResidentMapNetwork.Request());
            nextRequest = ResidentMapService.UPDATE_TICKS - 1;
        }

        var world = api.world().orElse(null);
        var pins = level != null && ResidentMapNetwork.ClientPositions.level == level
                ? live(ResidentMapNetwork.ClientPositions.pins, level) : List.<Pin>of();
        var language = client.getLanguageManager().getSelected();
        if (world == lastWorld && lastPins.equals(pins) && lastLanguage.equals(language)) return;
        lastWorld = world;
        lastPins = pins;
        lastLanguage = language;
        if (world != null) layer.replace(content(pins, client.getResourceManager()));
    }

    /** The server sends pins once a second; residents loaded here follow their entity every tick. */
    private static List<Pin> live(List<Pin> pins, ClientLevel level) {
        Map<String, StardewNpcEntity> loaded = new HashMap<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof StardewNpcEntity npc && npc.isAlive()) loaded.put(npc.getNpcId(), npc);
        }
        if (loaded.isEmpty()) return pins;
        var dimension = level.dimension().location();
        List<Pin> result = new ArrayList<>(pins.size());
        for (Pin pin : pins) {
            StardewNpcEntity npc = pin.atEntrance() || !pin.dimension().equals(dimension) ? null : loaded.get(pin.npcId());
            result.add(npc == null ? pin : new Pin(pin.npcId(), pin.dimension(), npc.position(), false));
        }
        return result;
    }

    private static boolean activeDimension(ClientLevel level) {
        return level.dimension().equals(ModDimensions.STARDEW_VALLEY)
                || level.dimension().equals(ModMiningDimensions.STARDEW_MINING);
    }

    static LayerContent content(List<Pin> pins, ResourceManager resources) {
        Map<Entrance, Integer> totals = new HashMap<>();
        Map<Entrance, Integer> indexes = new HashMap<>();
        for (Pin pin : pins) {
            if (pin.atEntrance()) totals.merge(new Entrance(pin.dimension(), pin.position()), 1, Integer::sum);
        }
        var content = LayerContent.builder();
        for (Pin pin : pins) {
            Vec3 point = pin.position();
            if (pin.atEntrance()) {
                var entrance = new Entrance(pin.dimension(), point);
                int size = totals.get(entrance);
                if (size > 1) point = spread(point, indexes.merge(entrance, 1, Integer::sum) - 1, size);
            }
            String name = Component.translatable("entity.stardewcraft.npc." + pin.npcId()).getString();
            if (name.length() > Marker.MAX_LABEL_LENGTH) {
                int end = Marker.MAX_LABEL_LENGTH;
                if (Character.isHighSurrogate(name.charAt(end - 1))) end--;
                name = name.substring(0, end);
            }
            content.add(Marker.builder(DimensionId.of(pin.dimension().toString()), point.x, point.y, point.z)
                    .icon(icon(pin.npcId(), resources))
                    .label(name)
                    .build());
        }
        return content.build();
    }

    private static Vec3 spread(Vec3 point, int index, int count) {
        double angle = index * (2 * Math.PI / count);
        double radius = Math.min(8.0, 2.0 + count * .7);
        double limit = Marker.MAX_COORDINATE;
        return new Vec3(Math.clamp(point.x + radius * Math.cos(angle), -limit, limit), point.y,
                Math.clamp(point.z + radius * Math.sin(angle), -limit, limit));
    }

    private static ResourceId icon(String npcId, ResourceManager resources) {
        String path = "residents/stardew_" + npcId;
        var texture = ResourceLocation.tryBuild(StardewCraft.MODID, "textures/waypoint_icons/" + path + ".png");
        return texture != null && resources.getResource(texture).isPresent()
                ? ResourceId.of(StardewCraft.MODID, path) : ResourceId.of("diorama:villagers");
    }

    private record Entrance(ResourceLocation dimension, Vec3 point) {}
}
