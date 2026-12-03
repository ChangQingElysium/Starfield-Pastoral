package com.stardew.craft.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Six original 8px frames. The drifting ember and the two-loop death burst have separate clocks. */
public final class MagmaEmberParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final boolean burst;
    private final int swayPeriod;
    private final double swayX, swayZ;
    public MagmaEmberParticle(ClientLevel level, double x, double y, double z,
                              double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        burst = dy > .2;
        // Cruising embers rise at most 3/64 block per tick. Charging embers
        // rise at least 9/64, with their own lateral launch velocity.
        swayPeriod = dy <= 3.0 / 64 ? random.nextInt(500, 800) : 0;
        double angle = swayPeriod == 0 ? 0 : random.nextDouble() * Math.PI * 2;
        swayX = Math.cos(angle) / 16;
        swayZ = Math.sin(angle) / 16;
        lifetime = burst ? 15 : 6;
        quadSize = .25F;
        xd = dx;
        yd = dy;
        zd = dz;
        hasPhysics = false;
        setSprite(sprites.get(0, 5));
    }
    @Override public void tick() {
        xo = x; yo = y; zo = z;
        if (++age >= lifetime) { remove(); return; }
        double sway = 0;
        if (swayPeriod != 0) {
            double step = Math.PI * 2 * 50 / swayPeriod;
            sway = Math.sin(age * step) - Math.sin((age - 1) * step);
        }
        move(xd + sway * swayX, yd, zd + sway * swayZ);
        if (burst) yd -= .035;
        else quadSize = .25F * (1 - age * .0375F);
    }
    @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
        double ms = (age + partial) * 50;
        if (ms >= (burst ? 720 : 300)) return;
        setSprite(sprites.get((int)(ms / (burst ? 60 : 50)) % 6, 5));
        super.render(buffer, camera, partial);
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partial) { return 15728880; }
}
