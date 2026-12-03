package com.stardew.craft.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Farmer.OnItemReceived draws sprite 858 relative to the local collector for eight 100 ms loops. */
public final class QiGemPickupParticle extends TextureSheetParticle {
    private static final ResourceLocation SPRITE = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "item/qi_gem_pickup");
    private final LocalPlayer collector;

    private QiGemPickupParticle(ClientLevel level, LocalPlayer collector) {
        super(level, collector.getX(), collector.getY() + collector.getBbHeight() + .5, collector.getZ());
        this.collector = collector;
        lifetime = 16;
        quadSize = .5F;
        hasPhysics = false;
        setSprite(Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(SPRITE));
    }

    public static void show() {
        var game = Minecraft.getInstance();
        if (game.level != null && game.player != null) {
            game.particleEngine.add(new QiGemPickupParticle(game.level, game.player));
        }
    }

    @Override
    public void tick() {
        if (++age >= lifetime || collector != Minecraft.getInstance().player || collector.isRemoved()) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        // Three source updates per game tick. Upward motion slows from 6 px/frame to zero in 30 frames.
        int frames = Math.min(age * 3, 30);
        double rise = (6 * frames - .1 * frames * (frames - 1)) / 64.0;
        setPos(collector.getX(), collector.getY() + collector.getBbHeight() + .5 + rise, collector.getZ());
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        if (!collector.isInvisible() && (camera.getEntity() != collector || camera.isDetached())) {
            super.render(buffer, camera, partialTick);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.TERRAIN_SHEET;
    }
}
