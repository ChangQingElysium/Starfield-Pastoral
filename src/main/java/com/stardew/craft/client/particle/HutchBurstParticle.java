package com.stardew.craft.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

public final class HutchBurstParticle extends TextureSheetParticle {
    private final SpriteSet frames;
    private final int delay;
    private float opacity = 1;

    public static HutchBurstParticle death(ClientLevel level, double x, double y, double z, SpriteSet frames,
                                           com.stardew.craft.port.net.minecraft.core.particles.ColorParticleOption color,
                                           int delay, double side, double forward) {
        // Fix the four offsets in the observer's ground plane at the moment of death.
        var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
        double yaw = Math.toRadians(camera.getYRot());
        var burst = new HutchBurstParticle(level, x - side * Math.cos(yaw) + forward * Math.sin(yaw),
                y - forward / 4, z - side * Math.sin(yaw) - forward * Math.cos(yaw), frames, delay);
        burst.setColor(color.getRed(), color.getGreen(), color.getBlue());
        burst.opacity = .66f;
        return burst;
    }

    public HutchBurstParticle(ClientLevel level, double x, double y, double z, SpriteSet frames, int delay) {
        super(level, x, y, z);
        this.frames = frames;
        this.delay = delay;
        lifetime = 34 + delay / 50;
        quadSize = .5F;
        setColor(0, 1, 0);
        setSprite(frames.get(0, 9));
    }

    @Override public void tick() { if (++age >= lifetime) remove(); }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
        float ms = (age + partial) * 50 - delay;
        if (ms < 0) return;
        setSprite(frames.get(Math.min(9, (int) (ms / 70)), 9));
        setAlpha(opacity * Math.max(0, 1 - ms * .0006F));
        super.render(buffer, camera, partial);
    }
}
