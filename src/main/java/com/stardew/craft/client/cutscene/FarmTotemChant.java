package com.stardew.craft.client.cutscene;

import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.FarmTotemChantPayload;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

public final class FarmTotemChant {
    private static final Map<Player, Long> starts = new WeakHashMap<>();

    private FarmTotemChant() {}

    public static void begin(FarmTotemChantPayload payload) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(payload.caster()) instanceof Player caster)) return;
        starts.put(caster, payload.start());
        if (caster == mc.player) {
            StardewMusicManager.duckMusic(70);
            NightMarketCoffeePause.begin(payload.start() + 70);
        }
        for (int side = -1; side <= 1; side++) mc.particleEngine.add(new Charm(mc.level, caster, side));
        var green = new DustParticleOptions(new Vector3f(.25f, .92f, .18f), .85f);
        for (int i = 0; i < 24; i++) {
            double theta = 2 * Math.PI * i / 24;
            mc.level.addParticle(green, caster.getX()+.48*Math.cos(theta), caster.getY()+.65,
                    caster.getZ()+.48*Math.sin(theta), .05*Math.cos(theta), .12, .05*Math.sin(theta));
        }
    }

    public static float pose(Player player, float partial) {
        Long start = starts.get(player);
        if (start == null) return 0;
        float age = player.level().getGameTime() - start + partial;
        if (age >= 40) {
            starts.remove(player);
            return 0;
        }
        return Mth.clamp(Math.min(age / 4, (40 - age) / 4), 0, 1);
    }

    private static final class Charm extends TextureSheetParticle {
        private final int side;
        private final double baseX, baseY;

        Charm(ClientLevel level, Player caster, int side) {
            super(level, caster.getX()+side*.75, caster.getY()+1.72, caster.getZ());
            this.side = side;
            baseX = x;
            baseY = y;
            lifetime = 40;
            hasPhysics = false;
            var mc = Minecraft.getInstance();
            setSprite(mc.getItemRenderer().getModel(ModItems.WARP_TOTEM_FARM.toStack(), level, caster, 0).getParticleIcon());
            quadSize = side == 0 ? .43f : .22f;
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.TERRAIN_SHEET; }

        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (++age >= lifetime) {
                remove();
                return;
            }
            double t = Math.max(0, age - (side == 0 ? 0 : side < 0 ? 1 : 2));
            setPos(baseX + .072*Math.sin(t*Math.PI/10), baseY + t*(side == 0 ? .035 : .018), z);
            alpha = Mth.clamp((40-age)/12f, 0, 1);
        }
    }
}
