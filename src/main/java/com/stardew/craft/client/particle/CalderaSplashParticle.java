package com.stardew.craft.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.NoRenderParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Shared Cursors smoke from VolcanoDungeon.CoolLava, with extra fire at the summit. */
public final class CalderaSplashParticle extends TextureSheetParticle {
    private enum Kind { FLAME, SMOKE, SPOUT_STEAM }

    private final SpriteSet sprites;
    private final boolean smoke;
    private final double delayFrames;
    private final double startX, startY, startZ;
    private final double driftX, driftZ;
    private final float spin;

    public static Particle burst(ClientLevel level, double x, double y, double z, SpriteSet sprites, boolean summit) {
        // One vanilla particle packet per watered tile. Children animate on each observing client.
        return new NoRenderParticle(level, x, y, z) {
            @Override public void tick() {
                var engine = Minecraft.getInstance().particleEngine;
                for (int i = 0; summit && i < 10; i++) {
                    engine.add(new CalderaSplashParticle(level, x, y, z, sprites, Kind.FLAME, i * 50));
                }
                for (int i = 0; i < 5; i++) {
                    engine.add(new CalderaSplashParticle(level, x, y, z, sprites, Kind.SMOKE, i * 35));
                }
                remove();
            }
        };
    }

    public static Particle spoutSteam(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        return new CalderaSplashParticle(level, x, y, z, sprites, Kind.SPOUT_STEAM, 0);
    }

    private CalderaSplashParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites,
                                  Kind kind, int delayMillis) {
        super(level, x, y, z);
        this.sprites = sprites;
        smoke = kind != Kind.FLAME;
        delayFrames = delayMillis * .06;
        int spread = smoke ? 32 : 16;
        // The source map tile occupies 64 display pixels. Project lateral motion onto the lake plane.
        startX = x + (random.nextInt(spread * 2) - spread) / 64.0;
        startZ = z + (random.nextInt(spread * 2) - spread) / 64.0;
        startY = y + (smoke ? .3125 : .1875);
        double angle = kind == Kind.SPOUT_STEAM ? 0 : random.nextDouble() * Math.PI * 2;
        double speed = smoke ? .002 : (random.nextInt(21) - 10) / 8.0;
        driftX = Math.cos(angle) * speed / 64;
        driftZ = Math.sin(angle) * speed / 64;
        spin = kind == Kind.SMOKE ? (random.nextInt(11) - 5) * (float)Math.PI / 256 : 0;
        lifetime = (int)Math.ceil((delayFrames + (smoke ? .75 / .007 : 1 / .02)) / 3) + 1;
        hasPhysics = false;
        setPos(startX, startY, startZ);
        xo = startX;
        yo = startY;
        zo = startZ;
        setSprite(sprites.get(smoke ? 7 : 0, 7));
    }

    @Override public void tick() {
        if (++age >= lifetime) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        double frames = Math.max(0, age * 3 - delayFrames);
        double steps = frames * (frames - 1) * .5;
        double advance = smoke ? steps : frames;
        double rise = smoke ? frames : 3 * frames - .08 * steps;
        setPos(startX + driftX * advance, startY + rise / 64, startZ + driftZ * advance);
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        double frames = (age - 1 + partialTick) * 3 - delayFrames;
        if (frames < 0) return;
        float opacity = (float)(smoke ? .75 - frames * .007 : 1 - frames * .02);
        if (opacity <= 0) return;
        setAlpha(opacity);
        quadSize = smoke ? (float)((4 + .02 * frames) * 10 / 128) : .1875f;
        roll = oRoll = (float)frames * spin;
        if (!smoke) setSprite(sprites.get((int)(frames / 5.4) % 7, 7));
        super.render(buffer, camera, partialTick);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) {
        return smoke ? super.getLightColor(partialTick) : 15728880;
    }
}
