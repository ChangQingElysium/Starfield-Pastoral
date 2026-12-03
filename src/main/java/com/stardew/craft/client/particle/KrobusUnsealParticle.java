package com.stardew.craft.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** The first cell of TileSheets/Projectiles travels from Krobus to the seal in three seconds. */
public final class KrobusUnsealParticle extends TextureSheetParticle {
    public KrobusUnsealParticle(ClientLevel level, double x, double y, double z,
                                double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        xd = dx;
        yd = dy;
        zd = dz;
        friction = 1;
        hasPhysics = false;
        lifetime = 60;
        quadSize = .5F;
        pickSprite(sprites);
    }

    @Override public void tick() {
        super.tick();
        oRoll = roll;
        roll += (float) (3 * Math.PI / 64);
        alpha = 1 - .009F * age;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }
}
