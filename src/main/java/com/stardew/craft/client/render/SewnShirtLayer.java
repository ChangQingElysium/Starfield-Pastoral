package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import com.stardew.craft.item.cosmetic.StardewShirtItem.ShirtCut;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class SewnShirtLayer<T extends LivingEntity> extends RenderLayer<T, PlayerModel<T>> {
    private final Function<T, ItemStack> outfit;
    private static final net.minecraft.resources.ResourceLocation COLLAR_LINING =
            new net.minecraft.resources.ResourceLocation("stardewcraft", "textures/entity/player/collared_shirt_trim.png");
    private static final net.minecraft.resources.ResourceLocation SAILOR_TIES =
            new net.minecraft.resources.ResourceLocation("stardewcraft", "textures/entity/player/white_collar_sailor_shirt_trim.png");
    private final ModelPart body, leftSleeve, rightSleeve, leftJacketSleeve, rightJacketSleeve;
    private final ModelPart shirtfront = new ModelPart(List.of(new ModelPart.Cube(56, 0, -2.5F, 2.45F, -2.30F,
            5, 9, 0, 0, 0, 0, false, 64, 32, EnumSet.of(Direction.NORTH))), Map.of());

    private final ModelPart binRims = new ModelPart(List.of(
            new ModelPart.Cube(0, 18, -4, 2.2F, -2, 8, 1, 4, .56F, .13F, .56F,
                    false, 64, 32, EnumSet.allOf(Direction.class)),
            new ModelPart.Cube(24, 18, -4, 10.9F, -2, 8, 1, 4, .56F, .13F, .56F,
                    false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());

    private final ModelPart fieldSatchel = new ModelPart(List.of(
            new ModelPart.Cube(0, 19, -3, 2, 2.3F, 6, 9, 2, 0, 0, 0,
                    false, 64, 32, EnumSet.complementOf(EnumSet.of(Direction.NORTH))),
            new ModelPart.Cube(20, 22, -3, 2.1F, 4.25F, 6, 3, 1, .1F, 0, 0,
                    false, 64, 32, EnumSet.complementOf(EnumSet.of(Direction.NORTH)))), Map.of());

    private final ModelPart pendant = pendantSetting(4), longPendant = pendantSetting(6);

    private static ModelPart pendantSetting(int height) {
        return new ModelPart(List.of(new ModelPart.Cube(0, 19, -2, 7 - height / 2F, -3,
                4, height, 1, 0, 0, -.30F, false, 64, 32, EnumSet.complementOf(EnumSet.of(Direction.SOUTH)))), Map.of());
    }

    private final ModelPart waistcoat = waistcoat(10), longWaistcoat = waistcoat(12);

    private static ModelPart waistcoat(int height) {
        return new ModelPart(List.of(new ModelPart.Cube(0, 16, -4, 0, -2,
                8, height, 4, .49F, .4F, .49F, false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());
    }

    private final ModelPart loweredHood = new ModelPart(List.of(new ModelPart.Cube(0, 16, -3, -.2F, 2.43F,
            6, 4, 1, 0, 0, .15F, false, 64, 32, EnumSet.complementOf(EnumSet.of(Direction.NORTH)))), Map.of());

    private final ModelPart foldedCollar = new ModelPart(List.of(new ModelPart.Cube(32, 20, -3, -.5F, -2.5F,
            6, 2, 5, 0, 0, .125F, false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());

    private final ModelPart breastplate = new ModelPart(List.of(new ModelPart.Cube(0, 17, -4, 0, -2,
            8, 7, 4, .56F, .56F, .56F, false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());

    private final ModelPart ponchoWrap = new ModelPart(List.of(new ModelPart.Cube(0, 16, -4, 0, -2,
            8, 11, 4, .5F, .5F, .5F, false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());

    private final ModelPart sailorCollar = new ModelPart(List.of(new ModelPart.Cube(32, 20, -4, -.3F, 2.06F,
            8, 6, 1, 0, 0, -.25F, false, 64, 32, EnumSet.complementOf(EnumSet.of(Direction.NORTH)))), Map.of());

    public SewnShirtLayer(RenderLayerParent<T, PlayerModel<T>> parent, boolean slim, Function<T, ItemStack> outfit) {
        super(parent);
        this.outfit = outfit;
        var root = new MeshDefinition().getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(.34F)), PartPose.ZERO);
        sleeve(root, "right", slim, false, false);
        sleeve(root, "left", slim, true, false);
        sleeve(root, "jacket_right", slim, false, true);
        sleeve(root, "jacket_left", slim, true, true);
        var model = root.bake(64, 32);
        body = model.getChild("body");
        leftSleeve = model.getChild("left");
        rightSleeve = model.getChild("right");
        leftJacketSleeve = model.getChild("jacket_left");
        rightJacketSleeve = model.getChild("jacket_right");
    }

    private static void sleeve(PartDefinition root, String name, boolean slim, boolean left, boolean longSleeves) {
        int width = slim ? 3 : 4;
        int x = left ? -1 : 1 - width;
        var upper = root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(left ? 40 : 24, slim ? 10 : 0)
                .addBox(x, -2, -2, width, longSleeves ? 6 : 5, 4, new CubeDeformation(.35F)), PartPose.ZERO);
        if (longSleeves) {
            int cuffU = (slim ? 32 : 0) + (left ? 16 : 0);
            upper.addOrReplaceChild("bend", CubeListBuilder.create().texOffs(cuffU, 21)
                    .addBox(x, 0, -2, width, 4, 4, new CubeDeformation(.32F)), PartPose.offset(0, 4, 0));
        }
    }

    private static void followSleeve(ModelPart sleeve, ModelPart arm) {
        sleeve.copyFrom(arm);
        if (!sleeve.hasChild("bend")) return;
        var forearm = sleeve.getChild("bend");
        if (arm.hasChild("bend")) forearm.copyFrom(arm.getChild("bend"));
        else forearm.resetPose();
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, T player,
                       float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (player.isInvisible()) return;
        var shirt = outfit.apply(player);
        if (!(shirt.getItem() instanceof StardewShirtItem garment)) return;
        var texture = garment.wornTexture();
        if (texture == null) return;
        var dyeMask = garment.dyeMask();
        renderCloth(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light,
                garment.cut(), PrismaticClothingColor.shirtLayer(garment, shirt, 0));
        if (dyeMask != null) {
            renderCloth(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(dyeMask)), light, garment.cut(),
                    PrismaticClothingColor.shirtLayer(garment, shirt, 1));
        }
        if (shirt.is(com.stardew.craft.item.ModItems.COLLARED_SHIRT.get())) {
            // The original lining takes roughly 38–50% of the dye. Buttons stay warm ivory.
            renderTrim(poses, buffers, light, garment.fabricColor(shirt), COLLAR_LINING, .44F);
        } else if (shirt.is(com.stardew.craft.item.ModItems.WHITE_COLLAR_SAILOR_SHIRT.get())) {
            renderTrim(poses, buffers, light, garment.fabricColor(shirt), SAILOR_TIES, 62F / 255F);
        }
    }

    private void renderTrim(PoseStack poses, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
                            int dye, net.minecraft.resources.ResourceLocation texture, float strength) {
        int color = net.minecraft.util.FastColor.ARGB32.lerp(strength, 0xffffffff, dye);
        com.stardew.craft.port.PortVertex.render(body, poses, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, color);
    }

    private void renderCloth(PoseStack poses, VertexConsumer vertices, int light, ShirtCut cut, int color) {
        body.copyFrom(getParentModel().body);
        boolean jacket = cut == ShirtCut.OPEN_JACKET;
        boolean longSleeves = jacket || cut == ShirtCut.LONG_SLEEVES || cut == ShirtCut.HOODIE;
        var left = longSleeves ? leftJacketSleeve : leftSleeve;
        var right = longSleeves ? rightJacketSleeve : rightSleeve;
        if (jacket) {
            shirtfront.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(shirtfront, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        }
        com.stardew.craft.port.PortVertex.render(body, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        if (cut == ShirtCut.BIN_SHELL) {
            binRims.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(binRims, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
            return;
        }
        if (cut == ShirtCut.WAISTCOAT || cut == ShirtCut.LONG_WAISTCOAT) {
            var outer = cut == ShirtCut.WAISTCOAT ? waistcoat : longWaistcoat;
            outer.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(outer, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
            return;
        }
        if (cut == ShirtCut.SLEEVELESS) return;
        if (cut == ShirtCut.PENDANT || cut == ShirtCut.LONG_PENDANT) {
            var setting = cut == ShirtCut.PENDANT ? pendant : longPendant;
            setting.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(setting, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        } else if (cut == ShirtCut.BREASTPLATE) {
            breastplate.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(breastplate, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        } else if (cut == ShirtCut.PONCHO) {
            ponchoWrap.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(ponchoWrap, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        } else if (cut == ShirtCut.HOODIE) {
            loweredHood.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(loweredHood, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        } else if (cut == ShirtCut.SAILOR) {
            sailorCollar.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(sailorCollar, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        } else if (cut == ShirtCut.FIELD_SATCHEL) {
            fieldSatchel.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(fieldSatchel, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        } else if (cut == ShirtCut.TURTLENECK) {
            foldedCollar.copyFrom(body);
            com.stardew.craft.port.PortVertex.render(foldedCollar, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        }
        followSleeve(left, getParentModel().leftArm);
        followSleeve(right, getParentModel().rightArm);
        com.stardew.craft.port.PortVertex.render(left, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
        com.stardew.craft.port.PortVertex.render(right, poses, vertices, light, OverlayTexture.NO_OVERLAY, color);
    }
}
