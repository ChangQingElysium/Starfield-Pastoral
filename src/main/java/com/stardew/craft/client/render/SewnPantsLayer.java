package com.stardew.craft.client.render;

import com.stardew.craft.port.PortItemData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

public final class SewnPantsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private record Pattern(ResourceLocation texture, ModelPart waist, ModelPart left, ModelPart right) {}
    private final Pattern longPants = pattern("farmer_pants", true);
    private final ModelPart dinosaurTail = bakeDinosaurTail();
    private final Pattern dinosaurPants = new Pattern(new ResourceLocation(
            StardewCraft.MODID, "textures/entity/player/dinosaur_pants.png"), longPants.waist, longPants.left, longPants.right);

    private record PanelGarment(SkirtModel shape, RenderType material, float length) {
        PanelGarment(SkirtModel shape, String texture) {
            this(shape, texture, 1F);
        }

        PanelGarment(SkirtModel shape, String texture, float length) {
            this(shape, RenderType.entityCutoutNoCull(new ResourceLocation(
                    StardewCraft.MODID, "textures/entity/player/" + texture + ".png")), length);
        }
    }

    private static final PanelGarment DRESS = new PanelGarment(new SkirtModel("dress"), "dress");
    private static final PanelGarment SKIRT = new PanelGarment(new SkirtModel("skirt"), "skirt");
    private static final PanelGarment PLEATED_SKIRT = new PanelGarment(SKIRT.shape(), "pleated_skirt");
    private static final PanelGarment GRASS_SKIRT = new PanelGarment(new SkirtModel("grass_skirt"), "grass_skirt");
    private static final PanelGarment LUAU_SKIRT = new PanelGarment(GRASS_SKIRT.shape(), "luau_skirt");
    private static final PanelGarment GENIE_PANTS = new PanelGarment(new SkirtModel("genie_pants"), "genie_pants");
    private static final PanelGarment TIGHT_PANTS = new PanelGarment(new SkirtModel("tight_pants"), "tight_pants");
    private static final PanelGarment BAGGY_PANTS = new PanelGarment(new SkirtModel("baggy_pants"), "baggy_pants");
    private static final PanelGarment SIMPLE_DRESS = new PanelGarment(DRESS.shape(), "simple_dress", 8F / 9F);
    private static final PanelGarment RELAXED_FIT_PANTS = new PanelGarment(new SkirtModel("relaxed_fit_pants"), "relaxed_fit_pants");
    private static final PanelGarment RELAXED_FIT_SHORTS = new PanelGarment(new SkirtModel("relaxed_fit_shorts"), "relaxed_fit_shorts");
    private final Pattern shorts = pattern("shorts", false);
    private final Pattern polkaDotShorts = new Pattern(new ResourceLocation(
            StardewCraft.MODID, "textures/entity/player/polka_dot_shorts.png"), shorts.waist, shorts.left, shorts.right);

    public SewnPantsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static Pattern pattern(String name, boolean fullLength) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(32, 0)
                .addBox(-4, 10, -2, 8, 2, 4, new CubeDeformation(.36F)), PartPose.ZERO);
        leg(root, "right", 16, .31F, fullLength);
        leg(root, "left", 0, .33F, fullLength);
        var model = root.bake(64, 32);
        return new Pattern(new ResourceLocation(StardewCraft.MODID, "textures/entity/player/" + name + ".png"),
                model.getChild("waist"), model.getChild("left"), model.getChild("right"));
    }

    private static ModelPart bakeDinosaurTail() {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-1.5F, 11, 2, 3, 3, 4)
                .texOffs(16, 22).addBox(-.9F, 10.3F, 5.8F, 2, 2, 3)
                .texOffs(42, 23).addBox(-.35F, 9.3F, 8.25F, 1, 2, 2)
                .texOffs(28, 22).addBox(-.35F, 10, 3.2F, 1, 1, 2)
                .texOffs(49, 22).addBox(-.35F, 9, 4.2F, 1, 1, 1)
                .texOffs(36, 22).addBox(-.38F, 9.3F, 6.6F, 1, 1, 2)
                .texOffs(54, 22).addBox(-.38F, 8.3F, 7.6F, 1, 1, 1), PartPose.ZERO);
        return mesh.getRoot().bake(64, 32).getChild("tail");
    }

    private static void leg(PartDefinition root, String name, int u, float growth, boolean fullLength) {
        var thigh = root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, 0)
                .addBox(-2, 0, -2, 4, fullLength ? 6 : 5, 4, new CubeDeformation(growth)), PartPose.ZERO);
        if (!fullLength) return;
        thigh.addOrReplaceChild("bend", CubeListBuilder.create().texOffs(u, 12)
                .addBox(-2, 0, -2, 4, 5, 4, new CubeDeformation(growth - .03F)), PartPose.offset(0, 6, 0));
    }

    private static void follow(ModelPart leg, ModelPart playerLeg) {
        leg.copyFrom(playerLeg);
        if (!leg.hasChild("bend")) return;
        var shin = leg.getChild("bend");
        if (playerLeg.hasChild("bend")) shin.copyFrom(playerLeg.getChild("bend"));
        else shin.resetPose();
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (player.isInvisible()) return;
        var pants = ClientPlayerDataCache.getEquippedPantsStack(player.getUUID());
        int color = com.stardew.craft.port.PortItemProperties.has(pants.getItem(), com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR)
                ? 0xFF000000 | DyedItemColor.getOrDefault(pants, 0xFFEBCB) : 0xFFFFFFFF;
        PanelGarment garment = null;
        if (pants.is(ModItems.DRESS.get())) garment = DRESS;
        else if (pants.is(ModItems.SKIRT.get())) garment = SKIRT;
        else if (pants.is(ModItems.PLEATED_SKIRT.get())) garment = PLEATED_SKIRT;
        else if (pants.is(ModItems.GRASS_SKIRT.get())) garment = GRASS_SKIRT;
        else if (pants.is(ModItems.LUAU_SKIRT.get())) garment = LUAU_SKIRT;
        else if (pants.is(ModItems.GENIE_PANTS.get())) garment = GENIE_PANTS;
        else if (pants.is(ModItems.PRISMATIC_GENIE_PANTS.get())) {
            garment = GENIE_PANTS;
            color = PrismaticClothingColor.current();
        }
        else if (pants.is(ModItems.TIGHT_PANTS.get())) garment = TIGHT_PANTS;
        else if (pants.is(ModItems.BAGGY_PANTS.get())) garment = BAGGY_PANTS;
        else if (pants.is(ModItems.SIMPLE_DRESS.get())) garment = SIMPLE_DRESS;
        else if (pants.is(ModItems.RELAXED_FIT_PANTS.get())) garment = RELAXED_FIT_PANTS;
        else if (pants.is(ModItems.RELAXED_FIT_SHORTS.get())) garment = RELAXED_FIT_SHORTS;
        if (garment != null) {
            garment.shape().render(getParentModel(), poses.last(), buffers.getBuffer(garment.material()), color, light, garment.length());
            return;
        }
        Pattern cut;
        if (pants.is(ModItems.PRISMATIC_PANTS.get())) {
            cut = longPants;
            color = PrismaticClothingColor.current();
        } else if (pants.is(ModItems.FARMER_PANTS.get())) cut = longPants;
        else if (pants.is(ModItems.SHORTS.get())) cut = shorts;
        else if (pants.is(ModItems.POLKA_DOT_SHORTS.get())) {
            cut = polkaDotShorts;
            color = 0xFFFFEBCB;
        } else if (pants.isEmpty() && ClientPlayerDataCache.hasCosmeticAppearance(player.getUUID())) {
            // Farmer.GetDisplayPants uses index 14 with white tint when nothing is equipped.
            cut = polkaDotShorts;
        }
        else if (pants.is(ModItems.DINOSAUR_PANTS.get())) cut = dinosaurPants;
        else return;
        var parent = getParentModel();
        cut.waist.copyFrom(parent.body);
        follow(cut.left, parent.leftLeg);
        follow(cut.right, parent.rightLeg);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(cut.texture));
        com.stardew.craft.port.PortVertex.render(cut.waist, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        if (cut == dinosaurPants) {
            dinosaurTail.copyFrom(parent.body);
            com.stardew.craft.port.PortVertex.render(dinosaurTail, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        }
        com.stardew.craft.port.PortVertex.render(cut.left, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        com.stardew.craft.port.PortVertex.render(cut.right, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
    }
}
