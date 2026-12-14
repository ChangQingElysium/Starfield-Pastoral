package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.entity.passive.RabbitSighted;
import com.stardew.craft.entity.passive.BushRunner;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

final class BushRunnerVisibility {
    private static final Map<BushRunner,Integer> CHECKED = new WeakHashMap<>();

    static void report(BushRunner animal) {
        if (animal.running() || animal.tickCount - CHECKED.getOrDefault(animal,-4) < 4) return;
        CHECKED.put(animal,animal.tickCount);
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        var camera = mc.gameRenderer.getMainCamera();
        var fromCamera = animal.getBoundingBox().getCenter().subtract(camera.getPosition()).toVector3f();
        new Quaternionf(camera.rotation()).conjugate().transform(fromCamera);
        if (fromCamera.z >= 0) return;
        var projection = RenderSystem.getProjectionMatrix();
        var window = mc.getWindow();
        // Half a source tile inset from each edge, converted to the current viewport.
        double insetX = Math.min(.25,64.0/window.getWidth());
        double insetY = Math.min(.25,64.0/window.getHeight());
        if (Math.abs(fromCamera.x * projection.m00()) < -fromCamera.z*(1-insetX)
                && Math.abs(fromCamera.y * projection.m11()) < -fromCamera.z*(1-insetY)
                && mc.player.hasLineOfSight(animal))
            PacketDistributor.sendToServer(new RabbitSighted(animal.getId()));
    }
}
