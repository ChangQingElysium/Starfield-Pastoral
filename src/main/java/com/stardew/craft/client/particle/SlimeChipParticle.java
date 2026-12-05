package com.stardew.craft.client.particle;

import com.stardew.craft.port.PortSprites;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import com.stardew.craft.port.net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.RandomSource;

/** One 8×8 quadrant from GreenSlime.shedChunks. Observers share the server seed. */
public final class SlimeChipParticle extends TextureSheetParticle {
    private final RandomSource rolls;
    private final int column, row;
    private final double floor;
    private float spin;
    private int bounces;

    public SlimeChipParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites,
                             ColorParticleOption tint, int seed, double direction, boolean tiger) {
        super(level, x, y, z);
        rolls = RandomSource.create(seed);
        column = (tiger ? 2 : 0) + rolls.nextInt(2);
        row = rolls.nextInt(2);
        floor = y;
        lifetime = 36;
        quadSize = .1875f;
        setSprite(sprites.get(0, 1));
        setColor(tint.getRed(), tint.getGreen(), tint.getBlue());
        // Convert the lateral source launch from screen pixels to blocks per 60 Hz step.
        double speed = rolls.nextInt(12, 66) * 1.2 / (40 * 64);
        xd = Math.cos(direction) * speed;
        zd = Math.sin(direction) * speed;
        yd = rolls.nextInt(150, 180) * 1.2 / (40 * 64);
        spin = (float) Math.PI / (rolls.nextBoolean() ? rolls.nextInt(-32, -16) : rolls.nextInt(16, 32));
    }

    @Override protected float getU0() { return PortSprites.getU(sprite, column / 4f); }
    @Override protected float getU1() { return PortSprites.getU(sprite, (column + 1) / 4f); }
    @Override protected float getV0() { return PortSprites.getV(sprite, row / 2f); }
    @Override protected float getV1() { return PortSprites.getV(sprite, (row + 1) / 2f); }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (++age >= lifetime) { remove(); return; }
        if (alpha > .1f) setAlpha(Math.min(1, (lifetime - age) / 20f));
        for (int step = 0; step < 3 && bounces < 3; step++) {
            move(xd, Math.max(floor - y, yd), zd);
            roll += spin;
            yd -= .25 / 64;
            if (y <= floor && yd < 0) {
                bounces++;
                yd = -yd * 2 / 3;
                xd /= 2;
                zd /= 2;
                spin *= rolls.nextBoolean() ? .5f : -2f / 3;
            }
        }
    }
}
