package com.stardew.craft.client.gingerisland;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.gingerisland.LeoIslandHeartEvents;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** IslandWest 6497423, springobjects (336,544): one lionfish and two water impacts. */
public final class LeoShoreFish extends TextureSheetParticle {
    private final double startX;
    private final double waterY;

    private LeoShoreFish(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        startX = x;
        waterY = y;
        quadSize = .47F;
        hasPhysics = false;
        lifetime = 29;
        setSprite(Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(ResourceLocation.fromNamespaceAndPath("stardewcraft", "item/fish/special/lionfish")));
    }

    public static void start(double x, double y, double z) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var fish = new LeoShoreFish(mc.level, x, y, z);
        fish.splash();
        mc.particleEngine.add(fish);
    }

    private void splash() {
        for (int i = 0; i < 14; i++) {
            double angle = 2 * Math.PI * i / 14;
            level.addParticle(ParticleTypes.SPLASH, x + .23 * Math.cos(angle), waterY, z + .23 * Math.sin(angle),
                    .09 * Math.cos(angle), .16, .09 * Math.sin(angle));
        }
    }

    @Override public void tick() {
        var scene = EventPlayer.get().currentEvent();
        if (scene == null || !LeoIslandHeartEvents.SHORE.equals(scene.id())) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        double frame = ++age * 3.0;
        double rise = (8 * frame - .1 * frame * (frame - 1)) / 64;
        setPos(startX - frame / 32, waterY + Math.max(0, rise), z);
        roll = (float)(.02 * frame);
        if (rise <= 0 || age >= lifetime) {
            splash();
            level.playLocalSound(x, waterY, z, ModSounds.WATER_SLOSH.get(), SoundSource.NEUTRAL, .8F, 1, false);
            remove();
        }
    }

    // The source sprite faces left on this arc.
    @Override protected float getU0() { return super.getU1(); }
    @Override protected float getU1() { return super.getU0(); }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.TERRAIN_SHEET;
    }
}
