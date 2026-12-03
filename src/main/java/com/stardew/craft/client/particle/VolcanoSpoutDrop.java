package com.stardew.craft.client.particle;

import com.stardew.craft.gingerisland.VolcanoSpout;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** The source's eight-display-pixel blue square, accelerating from the pipe lip. */
public final class VolcanoSpoutDrop extends TextureSheetParticle {
    private final double lip;

    public VolcanoSpoutDrop(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        lip = y;
        hasPhysics = false;
        lifetime = VolcanoSpout.FLIGHT_TICKS;
        quadSize = 1 / 16f;
        setColor(100 / 255f, 150 / 255f, 1);
        setAlpha(.75f);
        pickSprite(sprites);
    }

    @Override public void tick() {
        if (++age > lifetime) {
            remove();
            return;
        }
        yo = y;
        // Three source frames per tick, with initial speed 1 and acceleration 0.1.
        double frames = 3 * age;
        double travel = frames + .05 * frames * (frames - 1);
        double last = 3 * lifetime;
        double total = last + .05 * last * (last - 1);
        setPos(x, lip - VolcanoSpout.FALL_DISTANCE * travel / total, z);
    }

    // Keep the source's blue visible against the cavern wall.
    @Override protected int getLightColor(float partialTick) { return net.minecraft.client.renderer.LightTexture.FULL_BRIGHT; }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
}
