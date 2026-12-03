package com.stardew.craft.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Two waves run up and down the doorway when the player touches the original MagicalSeal. */
public final class KrobusWardParticle extends TextureSheetParticle {
    private final SpriteSet frames;
    private final int delayMs;

    private KrobusWardParticle(ClientLevel level, double x, double y, double z, SpriteSet frames,
                               int index, boolean returning) {
        super(level, x + (index % 4 - 1.5) * .25,
                y + (returning ? 1.95 - index / 4 * .22 : index / 4 * .22), z + .08);
        this.frames = frames;
        delayMs = (returning ? 320 : 0) + 10 * index;
        lifetime = (delayMs + 600 + 49) / 50;
        hasPhysics = false;
        quadSize = .25F;
        setColor((returning ? 232 - 4 * index : 100 + 4 * index) / 255F,
                Math.max(0, returning ? 192 - 6 * index : 5 * index) / 255F,
                Math.min(255, returning ? 255 - 4 * index : 120 + 4 * index) / 255F);
        setSprite(frames.get(0, 3));
    }

    public static KrobusWardParticle spawn(ClientLevel level, double x, double y, double z, SpriteSet frames) {
        for (int i = 0; i < 40; i++) {
            if (i > 0) Minecraft.getInstance().particleEngine.add(new KrobusWardParticle(level, x, y, z, frames, i, false));
            Minecraft.getInstance().particleEngine.add(new KrobusWardParticle(level, x, y, z, frames, i, true));
        }
        return new KrobusWardParticle(level, x, y, z, frames, 0, false);
    }

    @Override public void tick() {
        if (++age >= lifetime) remove();
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        float elapsed = (age + partialTick) * 50 - delayMs;
        if (elapsed < 0 || elapsed >= 600) return;
        int frame = (int) (elapsed / 25) % 6;
        setSprite(frames.get(frame > 3 ? 6 - frame : frame, 3));
        alpha = 1 - elapsed * .0006F;
        super.render(buffer, camera, partialTick);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }
}
