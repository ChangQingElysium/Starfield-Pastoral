package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Original pants 15. The waistband follows the torso, each short leg follows its own thigh. */
public final class TrimmedShortsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
            "textures/entity/player/trimmed_lucky_purple_shorts.png");
    private final ModelPart waist, left, right;

    public TrimmedShortsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(0, 12)
                .addBox(-4, 10, -2, 8, 2, 4, new CubeDeformation(.36F)), PartPose.ZERO);
        var hem = new CubeDeformation(.16F, .30F, .30F);
        root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-2.26F, 0, -2, 4, 4, 4, hem), PartPose.ZERO);
        root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(16, 0)
                .addBox(-1.74F, 0, -2, 4, 4, 4, hem), PartPose.ZERO);
        var model = root.bake(32, 32);
        waist = model.getChild("waist");
        left = model.getChild("left");
        right = model.getChild("right");
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (player.isInvisible() || !ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.getId().toString()
                .equals(ClientPlayerDataCache.getEquippedPants(player.getUUID()))) return;
        var parent = getParentModel();
        waist.copyFrom(parent.body);
        left.copyFrom(parent.leftLeg);
        right.copyFrom(parent.rightLeg);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        waist.render(poses, vertices, light, OverlayTexture.NO_OVERLAY);
        left.render(poses, vertices, light, OverlayTexture.NO_OVERLAY);
        right.render(poses, vertices, light, OverlayTexture.NO_OVERLAY);
    }
}
