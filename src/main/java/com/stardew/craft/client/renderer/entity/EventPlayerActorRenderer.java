package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.client.model.PlayerSkinLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.combat.CombatCollapseModelPose;
import com.stardew.craft.client.combat.CollapsePlayerModel;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.client.render.SewnPantsLayer;
import com.stardew.craft.client.render.SewnShirtLayer;
import com.stardew.craft.client.render.StardewHatLayer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Renders {@link EventPlayerActorEntity} using its assigned player skin
 * and the vanilla {@link PlayerModel}.
 */
public class EventPlayerActorRenderer extends MobRenderer<EventPlayerActorEntity, PlayerModel<EventPlayerActorEntity>> {
    @Override
    public net.minecraft.world.phys.Vec3 getRenderOffset(EventPlayerActorEntity actor, float partialTick) {
        return super.getRenderOffset(actor, partialTick).add(0, actor.storyHopOffset(partialTick), 0);
    }


    private static final ResourceLocation STEVE_SKIN =
            new ResourceLocation("textures/entity/player/wide/steve.png");
    private final PlayerModel<EventPlayerActorEntity> wideModel;
    private final PlayerModel<EventPlayerActorEntity> slimModel;
    private final PlayerModel<EventPlayerActorEntity> collapsedWide = new CollapsePlayerModel<>(false);
    private final PlayerModel<EventPlayerActorEntity> collapsedSlim = new CollapsePlayerModel<>(true);
    private final DinnerPlayerModel seatedWide = new DinnerPlayerModel(false);
    private final DinnerPlayerModel seatedSlim = new DinnerPlayerModel(true);

    private final HarpPlayerModel harpWide = new HarpPlayerModel(false);
    private final HarpPlayerModel harpSlim = new HarpPlayerModel(true);

    private static final class HarpPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        HarpPlayerModel(boolean slim) { super(slim); }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float pluck = actor.harpPluck(age - actor.tickCount);
            leftArm.setRotation(-.35f, .07f, -.22f);
            leftArm.getChild("bend").setRotation(-1.10f, .20f, .20f);
            rightArm.setRotation(-.53f, -.19f, .02f);
            rightArm.getChild("bend").setRotation(-1.28f + .10f * pluck, -.52f - .15f * pluck, -.08f);
            PlayerSkinLayers.follow(this);
        }
    }

    private final RecipePlayerModel recipeWide = new RecipePlayerModel(false);
    private final RecipePlayerModel recipeSlim = new RecipePlayerModel(true);

    private static final class RecipePlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        RecipePlayerModel(boolean slim) { super(slim); }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            // Farmer frame 84 holds one hand by the temple, with the other arm down.
            float weight = actor.recipePoseWeight(age);
            rightArm.setRotation(-1.51F * weight, 0, .32F * weight);
            rightArm.getChild("bend").setRotation(-1.12F * weight, -.16F * weight, 0);
            PlayerSkinLayers.follow(this);
        }
    }

    private static final net.minecraft.client.resources.model.ModelResourceLocation PIER_CAN =
            new net.minecraft.client.resources.model.ModelResourceLocation(
                    new ResourceLocation("stardewcraft", "event/shane/pier_can"), "standalone");
    private static final net.minecraft.client.resources.model.ModelResourceLocation WATERING_CAN =
            new net.minecraft.client.resources.model.ModelResourceLocation(
                    new ResourceLocation("stardewcraft", "event/shane/watering_can"), "standalone");
    private final WateringPlayerModel wateringWide = new WateringPlayerModel(false);
    private final WateringPlayerModel wateringSlim = new WateringPlayerModel(true);

    private static final class WateringPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        WateringPlayerModel(boolean slim) {
            super(slim);
        }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float pour = actor.pouringWeight(age);
            rightArm.setRotation(-.37f - .38f * pour, -.09f, .08f);
            rightArm.getChild("bend").setRotation(-.34f + .18f * pour, 0, 0);
            head.xRot = .28f + .14f * pour;
            leftArm.xRot -= .09f * pour;
            PlayerSkinLayers.follow(this);
        }
    }

    private static void positionCan(PoseStack stack, org.joml.Vector3f palm, float pour) {
        stack.translate(palm.x, palm.y, palm.z);
        stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
        stack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(8 + 50 * pour));
        stack.scale(.82f, .82f, .82f);
        stack.translate(-15.5 / 16, -6.0 / 16, -.5);
    }

    private final DrinkPlayerModel drinkWide = new DrinkPlayerModel(false);
    private final DrinkPlayerModel drinkSlim = new DrinkPlayerModel(true);

    private static final class DrinkPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        private final boolean slim;
        DrinkPlayerModel(boolean slim) {
            super(slim);
            this.slim = slim;
        }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float lift = actor.drinkLift(age);
            boolean wine = actor.getMainHandItem().is(com.stardew.craft.item.ModItems.IRIDIUM_MILK.get())
                    || (!actor.isForestPierScene() && !com.stardew.craft.client.ClientPlayerDataCache.isPlayerMale());
            // Endpoints use this skin's shoulder height and the served cup's actual rim.
            float shoulder = (slim ? -1.354f : -1.252f) - (wine ? .015f : 0);
            float inward = (slim ? -.245f : -.232f) - (wine ? .063f : 0);
            float elbow = (slim ? -.929f : -1.013f) - (wine ? .056f : 0);
            rightArm.setRotation(net.minecraft.util.Mth.lerp(lift, -.24f, shoulder),
                    net.minecraft.util.Mth.lerp(lift, .08f, inward),
                    net.minecraft.util.Mth.lerp(lift, .08f, slim ? -.054f : -.032f));
            rightArm.getChild("bend").setRotation(net.minecraft.util.Mth.lerp(lift, -.48f, elbow), 0, 0);
            float reach = actor.pierReach(age);
            if (reach > 0) {
                rightArm.xRot = net.minecraft.util.Mth.lerp(reach, rightArm.xRot, -1.15f);
                rightArm.yRot = net.minecraft.util.Mth.lerp(reach, rightArm.yRot, -.42f);
                rightArm.zRot *= 1 - reach;
                var elbowJoint = rightArm.getChild("bend");
                elbowJoint.xRot = net.minecraft.util.Mth.lerp(reach, elbowJoint.xRot, -.41f);
            }
            head.xRot = net.minecraft.util.Mth.lerp(lift, head.xRot, -.070f) - .055f * actor.grinLift(age);
            head.yRot *= 1 - lift;
            leftArm.zRot -= .045f * actor.grinLift(age);
            PlayerSkinLayers.follow(this);
        }
    }

    private final PaintingPlayerModel paintingWide = new PaintingPlayerModel(false);
    private final PaintingPlayerModel paintingSlim = new PaintingPlayerModel(true);

    private static final class PaintingPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        PaintingPlayerModel(boolean slim) { super(slim); }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float stroke = (float)Math.sin(age * .155);
            head.xRot = .13f - .05f * stroke;
            rightArm.setRotation(-.78f - .09f * stroke, -.13f + .08f * stroke, .04f);
            rightArm.getChild("bend").setRotation(-.65f, .03f, -.04f);
            leftArm.xRot = -.15f;
            leftArm.getChild("bend").xRot = -.19f;
            PlayerSkinLayers.follow(this);
        }
    }

    private final BoardPlayerModel boardWide = new BoardPlayerModel(false);
    private final BoardPlayerModel boardSlim = new BoardPlayerModel(true);

    private static final class BoardPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        BoardPlayerModel(boolean slim) { super(slim); }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float reach = actor.spiritBoardWeight(age);
            head.xRot += .23F * reach;
            leftArm.setRotation(-.70F * reach, -.22F * reach, -.09F * reach);
            rightArm.setRotation(-.88F * reach, .22F * reach, .09F * reach);
            leftArm.getChild("bend").setRotation(-.73F * reach, -.13F * reach, 0);
            rightArm.getChild("bend").setRotation(-.78F * reach, .14F * reach, 0);
            PlayerSkinLayers.follow(this);
        }
    }

    private static final class DinnerPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        DinnerPlayerModel(boolean slim) { super(slim); }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            leftLeg.xRot = rightLeg.xRot = -1.43F;
            leftLeg.yRot = -.07F;
            rightLeg.yRot = .07F;
            leftArm.xRot = -.21F;
            rightArm.xRot = -.25F;
            bend(leftLeg, 81);
            bend(rightLeg, 81);
            bend(leftArm, -56);
            bend(rightArm, -58);
            PlayerSkinLayers.follow(this);
        }
    }

    private final TastingPlayerModel tastingWide = new TastingPlayerModel(false);
    private final TastingPlayerModel tastingSlim = new TastingPlayerModel(true);

    private static final class TastingPlayerModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        TastingPlayerModel(boolean slim) { super(slim); }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            if (actor.tastingDish()) {
                float lift = actor.tasteLift(age);
                leftArm.setRotation(-.62f - .46f * lift, .20f, -.06f);
                rightArm.setRotation(-.62f - .46f * lift, -.20f, .06f);
                leftArm.getChild("bend").xRot = rightArm.getChild("bend").xRot = -.83f - .83f * lift;
                head.xRot = .29f * lift;
                PlayerSkinLayers.follow(this);
                return;
            }
            // Frames 104 and 105: hands meet in front, then shoulders and chin sink together.
            float ticks = actor.tastingReactionAge(age - actor.tickCount);
            float beat = .5f - .5f * net.minecraft.util.Mth.cos(ticks * net.minecraft.util.Mth.PI / 7);
            head.xRot = .05f + .16f * beat;
            head.y = head.getInitialPose().y + .5f * beat;
            leftArm.setRotation(-.54f + .12f * beat, .30f, -.12f);
            rightArm.setRotation(-.54f + .12f * beat, -.30f, .12f);
            leftArm.getChild("bend").xRot = rightArm.getChild("bend").xRot = -.93f + .09f * beat;
            PlayerSkinLayers.follow(this);
        }
    }

    private final FloorPickupModel pickupWide = new FloorPickupModel(false);
    private final FloorPickupModel pickupSlim = new FloorPickupModel(true);

    private static final class FloorPickupModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        FloorPickupModel(boolean slim) { super(slim); }

        @Override public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            for (var part : java.util.List.of(head, body, leftArm, rightArm, leftLeg, rightLeg)) part.resetPose();
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float weight = actor.floorPickupWeight(age);
            float knee = .98f * weight, back = .80f * weight;
            float hips = 12 * (1 - net.minecraft.util.Mth.cos(knee));
            leftLeg.y += hips;
            rightLeg.y += hips;
            leftLeg.xRot = rightLeg.xRot = -knee;
            leftLeg.getChild("bend").xRot = rightLeg.getChild("bend").xRot = 2 * knee;
            // Move the shoulders along the arc about the hips and leave the feet planted.
            body.y += hips + 12 * (1 - net.minecraft.util.Mth.cos(back));
            body.z -= 12 * net.minecraft.util.Mth.sin(back);
            body.xRot = back;
            head.y += body.y;
            head.z += body.z;
            head.xRot = .45f * weight;
            for (var arm : java.util.List.of(leftArm, rightArm)) {
                arm.y += hips + 10 * (1 - net.minecraft.util.Mth.cos(back));
                arm.z -= 10 * net.minecraft.util.Mth.sin(back);
            }
            rightArm.setRotation(-.24f * weight, -.07f * weight, .08f * weight);
            rightArm.getChild("bend").xRot = -.18f * weight;
            leftArm.setRotation(-.35f * weight, .08f * weight, -.17f * weight);
            leftArm.getChild("bend").xRot = -.64f * weight;
            PlayerSkinLayers.follow(this);
        }
    }

    private final FruitLiftModel liftWide = new FruitLiftModel(false);
    private final FruitLiftModel liftSlim = new FruitLiftModel(true);

    private static final class FruitLiftModel extends CollapsePlayerModel<EventPlayerActorEntity> {
        FruitLiftModel(boolean slim) { super(slim); }

        @Override public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            float partial = net.minecraft.util.Mth.clamp(age - actor.tickCount, 0, 1);
            float rise = net.minecraft.util.Mth.lerp(partial, actor.previousLiftHeight, actor.liftHeight);
            float grip = net.minecraft.util.Mth.lerp(partial, actor.previousGripWeight, actor.gripWeight);
            float crouch = grip * (1 - rise);
            float knee = .83f * crouch;
            // Lower the hip and torso by the vertical shortening of the two bent leg segments.
            float drop = 12 * (1 - net.minecraft.util.Mth.cos(knee));
            for (var part : java.util.List.of(leftLeg, rightLeg, body, head, leftArm, rightArm)) part.y += drop;
            leftLeg.xRot = rightLeg.xRot = -knee;
            leftLeg.getChild("bend").xRot = rightLeg.getChild("bend").xRot = 2 * knee;
            body.xRot = .15f * crouch;
            head.xRot = -.24f * rise + .14f * crouch;
            leftArm.setRotation(-grip * (.79f + 1.02f * rise), .08f * grip, -.08f * grip);
            rightArm.setRotation(-grip * (.86f + .98f * rise), -.08f * grip, .08f * grip);
            leftArm.getChild("bend").xRot = -grip * (.72f + .14f * rise);
            rightArm.getChild("bend").xRot = -grip * (.78f + .12f * rise);
            PlayerSkinLayers.follow(this);
        }
    }

    private final NativeNpcPoseRenderer formalRenderer = new NativeNpcPoseRenderer();
    private final Map<String, FormalPose> formalPoses = new HashMap<>();

    private record FormalPose(NativeNpcModel model, NativeNpcPose pose) {}

    private static final class ScenePlayerModel extends PlayerModel<EventPlayerActorEntity> {
        ScenePlayerModel(net.minecraft.client.model.geom.ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(EventPlayerActorEntity actor, float swing, float stride, float age, float yaw, float pitch) {
            super.setupAnim(actor, swing, stride, age, yaw, pitch);
            applyScenePose(actor, age);
            if (actor.isHoldingItemAboveHead()) {
                leftArm.setRotation(-(float) Math.PI, 0, (float) Math.toRadians(10));
                rightArm.setRotation(-(float) Math.PI, 0, (float) Math.toRadians(-10));
            }
            PlayerSkinLayers.follow(this);
        }

        private void applyScenePose(EventPlayerActorEntity actor, float age) {
            com.stardew.craft.client.cutscene.HaleyPhotography.poseForPrint(this);
            com.stardew.craft.client.cutscene.HaleyDarkroom.knockPose(actor,this,age);
            com.stardew.craft.client.cutscene.HaleyJarScene.poseFarmer(actor,this,age);
            float seated = actor.shoreSeatWeight(age);
            if (seated > 0) {
                leftLeg.xRot = rightLeg.xRot = -1.44F * seated;
                leftLeg.yRot = -.10F * seated;
                rightLeg.yRot = .10F * seated;
                leftArm.xRot = -.64F * seated;
                rightArm.xRot = -.67F * seated;
                head.xRot += .08F * seated;
            }
            float scratch = actor.headScratchWeight(age);
            rightArm.xRot -= 2.69F * scratch;
            rightArm.zRot += .24F * scratch;
            head.xRot += .10F * scratch;
            float surprise = actor.startleWeight(age);
            float lean = actor.leanWeight(age);
            head.zRot = -.065F * lean;
            float grin = actor.grinLift(age);
            float reach = actor.shelfReachWeight(age);
            float place = actor.placeItemWeight(age);
            float duck = actor.doorwayDuck(age);
            head.z = -1.7F * duck;
            float catchBall = com.stardew.craft.client.cutscene.AlexBeachGridball.reachWeight(actor,age - actor.tickCount);
            if (lean <= 0 && surprise <= 0 && grin == 0 && place <= 0 && duck <= 0 && reach <= 0 && catchBall <= 0) return;
            body.xRot += .38F * duck;
            head.y += 2.6F * duck;
            head.xRot += .20F * duck;
            rightArm.xRot -= .38F * duck;
            leftArm.xRot -= .24F * duck;
            body.xRot += .07F * reach;
            head.xRot -= .20F * reach;
            rightArm.xRot -= 1.83F * reach;
            leftArm.xRot -= .14F * reach;
            head.xRot += .16F * place;
            rightArm.xRot -= .96F * place;
            rightArm.yRot -= .16F * place;
            leftArm.xRot -= .38F * place;
            head.xRot -= .055F * grin;
            leftArm.zRot -= .045F * grin;
            rightArm.zRot += .045F * grin;
            head.xRot -= .13F * lean;
            rightArm.xRot -= .32F * lean;
            leftArm.xRot -= .16F * lean;
            com.stardew.craft.client.model.FarmerStartle.apply(this, surprise);
            rightArm.xRot -= 1.35F * catchBall;
            leftArm.xRot -= 1.17F * catchBall;
            rightArm.yRot -= .15F * catchBall;
            leftArm.yRot += .18F * catchBall;
            head.xRot -= .16F * catchBall;
        }
    }

    public EventPlayerActorRenderer(EntityRendererProvider.Context context) {
        super(context, new ScenePlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.getModel();
        this.slimModel = new ScenePlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<>(this) {
            @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, EventPlayerActorEntity actor,
                                         float swing, float stride, float partial, float age, float yaw, float pitch) {
                if (actor.hasRainHarp())
                    com.stardew.craft.client.npcnative.RainInstruments.harp(stack, buffers, light);
            }
        });
        // Armor layer
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        this.addLayer(new StardewHatLayer<>(this, actor -> actor.outfit().hat()));
        this.addLayer(new SewnPantsLayer<>(this, actor -> actor.outfit().pants()));
        var wideShirt = new SewnShirtLayer<>(this, false, actor -> actor.outfit().shirt());
        var slimShirt = new SewnShirtLayer<>(this, true, actor -> actor.outfit().shirt());
        this.addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<>(this) {
            @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, EventPlayerActorEntity actor,
                                         float swing, float stride, float partial, float age, float yaw, float pitch) {
                (actor.isSlimSkinModel() ? slimShirt : wideShirt)
                        .render(stack, buffers, light, actor, swing, stride, partial, age, yaw, pitch);
            }
        });
        // Held items layer
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()) {
            @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, EventPlayerActorEntity actor,
                                         float swing, float stride, float partial, float age, float yaw, float pitch) {
                if (actor.paintingAtEasel) {
                    com.stardew.craft.client.npcnative.LeahLessonBrush.student(palm(getParentModel().rightArm),
                            actor, actor.yBodyRot, age, stack, buffers, light);
                    return;
                }
                if (actor.holdsWateringCan(age)) {
                    var grip = palm(getParentModel().rightArm);
                    float pour = actor.pouringWeight(age);
                    var local = new PoseStack();
                    positionCan(local, grip, pour);
                    // Centre of the perforated rose after its baked 45-degree rotation.
                    actor.dripFromSpout(local.last().pose().transformPosition(new org.joml.Vector3f(.060f, .515f, .5f)));
                    stack.pushPose();
                    positionCan(stack, grip, pour);
                    var mc = Minecraft.getInstance();
                    mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),
                            buffers.getBuffer(net.minecraft.client.renderer.Sheets.cutoutBlockSheet()), null,
                            mc.getModelManager().getModel(WATERING_CAN), 1, 1, 1, light,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                    stack.popPose();
                    return;
                }
                if (actor.tastingDish()) {
                    var hands = getParentModel();
                    var centre = palm(hands.leftArm).lerp(palm(hands.rightArm), .5f);
                    stack.pushPose();
                    stack.translate(centre.x, centre.y, centre.z);
                    stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180 - 14 * actor.tasteLift(age)));
                    com.stardew.craft.client.cutscene.PennyCookingScene.drawDish(stack, buffers, light);
                    stack.popPose();
                    return;
                }
                if (!actor.hasSceneDrink()) {
                    super.render(stack, buffers, light, actor, swing, stride, partial, age, yaw, pitch);
                    return;
                }
                var hand = new PoseStack();
                var arm = getParentModel().rightArm;
                arm.translateAndRotate(hand);
                arm.getChild("bend").translateAndRotate(hand);
                var palm = hand.last().pose().transformPosition(new org.joml.Vector3f(.5f / 16, 5.25f / 16, -1.3f / 16));
                stack.pushPose();
                stack.translate(palm.x, palm.y, palm.z);
                // Rotate the upright cup into player-model coordinates without reflecting its faces.
                stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
                if (actor.isForestPierScene()) {
                    stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-38 * actor.drinkLift(age)));
                    stack.translate(-.5, -.5, -.38);
                    var mc = Minecraft.getInstance();
                    mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),
                            buffers.getBuffer(net.minecraft.client.renderer.Sheets.cutoutBlockSheet()), null,
                            mc.getModelManager().getModel(PIER_CAN), 1, 1, 1, light,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                } else if (actor.getMainHandItem().is(com.stardew.craft.item.ModItems.IRIDIUM_MILK.get())) {
                    com.stardew.craft.client.npcnative.SaloonTankard.renderAtHandle(stack, buffers, light,
                            -38 * actor.drinkLift(age), true, 0xd758ff);
                } else {
                    com.stardew.craft.client.npcnative.SaloonTankard.renderAtHandle(stack, buffers, light,
                            -38 * actor.drinkLift(age), !com.stardew.craft.client.ClientPlayerDataCache.isPlayerMale());
                }
                stack.popPose();
            }
        });
    }

    private static org.joml.Vector3f palm(net.minecraft.client.model.geom.ModelPart arm) {
        var transform = new PoseStack();
        arm.translateAndRotate(transform);
        arm.getChild("bend").translateAndRotate(transform);
        return transform.last().pose().transformPosition(new org.joml.Vector3f(0, 5.25f / 16, -.9f / 16));
    }

    @Override
    public ResourceLocation getTextureLocation(@javax.annotation.Nonnull EventPlayerActorEntity entity) {
        var skin = sourceTexture(entity);
        if (entity.isBathing()) {
            skin = com.stardew.craft.client.cutscene.SceneBathingSkin.dress(skin,
                    !com.stardew.craft.client.ClientPlayerDataCache.isPlayerMale(), entity.isSlimSkinModel());
        }
        return entity.hasClosedEyes() ? com.stardew.craft.client.cutscene.ScenePlayerEyelids.closed(skin) : skin;
    }

    private ResourceLocation sourceTexture(EventPlayerActorEntity entity) {
        if (entity.getBroadcastProfile() != null) {
            return Minecraft.getInstance().getSkinManager().getInsecureSkinLocation(entity.getBroadcastProfile());
        }
        AbstractClientPlayer skinSource = findSkinSource(entity);
        if (skinSource != null) {
            return com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(skinSource).texture();
        }
        Minecraft mc = Minecraft.getInstance();
        var connection = mc.getConnection();
        if (connection != null && entity.getSkinSourcePlayerId() != null) {
            var info = connection.getPlayerInfo(entity.getSkinSourcePlayerId());
            if (info != null) {
                return com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(info).texture();
            }
        }
        if (((Object) mc.player) instanceof AbstractClientPlayer clientPlayer) {
            return com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(clientPlayer).texture();
        }
        return STEVE_SKIN;
    }

    @Override
    public void render(@javax.annotation.Nonnull EventPlayerActorEntity entity, float entityYaw, float partialTicks,
                       @javax.annotation.Nonnull PoseStack poseStack, @javax.annotation.Nonnull MultiBufferSource buffer, int packedLight) {
        AbstractClientPlayer source = findSkinSource(entity);
        boolean slim = source != null ? com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(source).model() == PlayerSkin.Model.SLIM : entity.isSlimSkinModel();
        entity.setSlimSkinModel(slim);
        float quilt = entity.quiltWeight(partialTicks);
        if (quilt > 0) {
            this.shadowRadius = .5F * (1 - quilt);
            var skinModel = slim ? slimModel : wideModel;
            PlayerSkinLayers.visibility(skinModel, source);
            com.stardew.craft.client.cutscene.SamBedPose.render(entity, skinModel, source,
                    getTextureLocation(entity), partialTicks, quilt, poseStack, buffer, packedLight);
            return;
        }
        if (entity.flowerDanceSide() != null && renderFlowerDance(entity, entityYaw, partialTicks, poseStack, buffer, packedLight)) {
            return;
        }
        // The hidden actor anchor is beside the bed. Do not cast a detached floor
        // shadow there while the visible body is still lying on the mattress.
        float bedsideShadow = entity.isInHospitalBedScene()
                ? com.stardew.craft.port.PortJava.clamp((entity.hospitalBedTime(partialTicks) - 80) / 24, 0, 1) : 1;
        this.shadowRadius = .5F * bedsideShadow * bedsideShadow * (3 - 2 * bedsideShadow);
        this.model = CombatCollapseModelPose.frame(entity, partialTicks) != null
                ? (slim ? collapsedSlim : collapsedWide)
                : (slim ? slimModel : wideModel);
        if (entity.isInDiningChair()) this.model = slim ? seatedSlim : seatedWide;
        if (entity.spiritBoardWeight(entity.tickCount + partialTicks) > 0) this.model = slim ? boardSlim : boardWide;
        if (entity.holdsWateringCan(entity.tickCount + partialTicks)) this.model = slim ? wateringSlim : wateringWide;
        if (entity.hasSceneDrink() || entity.pierReach(entity.tickCount + partialTicks) > 0) this.model = slim ? drinkSlim : drinkWide;
        if (entity.floorPickupWeight(entity.tickCount + partialTicks) > 0) this.model = slim ? pickupSlim : pickupWide;
        if (entity.tastingDish() || entity.tastingReactionAge(partialTicks) >= 0) this.model = slim ? tastingSlim : tastingWide;
        if (entity.supportingLeah) this.model = slim ? liftSlim : liftWide;
        if (entity.recipePoseWeight(entity.tickCount + partialTicks) > 0) this.model = slim ? recipeSlim : recipeWide;
        if (entity.paintingAtEasel) this.model = slim ? paintingSlim : paintingWide;
        if (entity.hasRainHarp()) this.model = slim ? harpSlim : harpWide;
        PlayerSkinLayers.visibility(model, source);
        this.model.rightArmPose = entity.isEatingItem()
                ? HumanoidModel.ArmPose.ITEM
                : HumanoidModel.ArmPose.EMPTY;
        poseStack.pushPose();
        poseStack.translate(0, .042 * entity.leanWeight(entity.tickCount + partialTicks), 0);
        if (entity.devicePose() == EventPlayerActorEntity.DevicePose.SHOCK) {
            float age = entity.devicePoseAge(partialTicks);
            poseStack.translate(.028 * Math.sin(age * 2.6), 0, 0);
        }
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        com.stardew.craft.client.cutscene.PennyCookingScene.renderReaction(entity, partialTicks, poseStack, buffer);
        com.stardew.craft.client.cutscene.MaruPrototypeEffects.render(entity, partialTicks, poseStack, buffer);
        com.stardew.craft.client.cutscene.HaleyJarScene.sampleFarmer(entity, getModel(), partialTicks);
        poseStack.popPose();
    }

    private boolean renderFlowerDance(EventPlayerActorEntity entity, float yaw, float partialTick, PoseStack stack,
                                      MultiBufferSource buffers, int light) {
        AbstractClientPlayer source = findSkinSource(entity);
        PlayerSkin skin = source == null
                ? connectionSkin(entity.getSkinSourcePlayerId()) : com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(source);
        boolean slim = skin == null ? entity.isSlimSkinModel() : skin.model() == PlayerSkin.Model.SLIM;
        String id = entity.flowerDanceSide().modelId(slim);
        NativeNpcModel model = NativeNpcAssets.model(id);
        String clip = "animation." + id + ".flower_dance";
        if (model == null || !model.clips().containsKey(clip)) return false;
        if (entity.isInvisible()) return true;

        FormalPose cached = formalPoses.get(id);
        if (cached == null || cached.model() != model) {
            cached = new FormalPose(model, new NativeNpcPose(model));
            formalPoses.put(id, cached);
        }
        NativeNpcPose pose = cached.pose();
        pose.reset();
        if (entity.flowerDanceStart() >= 0) {
            double seconds = Math.max(0, EventPlayer.get().presentationTick() - entity.flowerDanceStart() + partialTick) / 20.0;
            pose.apply(clip, seconds);
        }
        var layers = new NativeNpcPoseRenderer.AvatarSkin(skin == null ? getTextureLocation(entity) : skin.texture(),
                source == null || source.isModelPartShown(PlayerModelPart.HAT),
                source == null || source.isModelPartShown(PlayerModelPart.LEFT_SLEEVE),
                source == null || source.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
        shadowRadius = .5F;
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        float units = .9375F / 16;
        stack.scale(units, units, units);
        formalRenderer.renderAvatar(stack, buffers, light, model, pose, layers);
        stack.popPose();
        return true;
    }

    @Override
    // PORT(1.20.1): 1.20.1 setupRotations has no entity-scale argument (no SCALE attribute; 1.21 passes 1 here).
    protected void setupRotations(EventPlayerActorEntity entity, PoseStack stack, float bob,
                                  float yaw, float partialTick) {
        if (entity.isInHospitalBedScene()) {
            com.stardew.craft.client.combat.HospitalBedPose.root(stack,model,
                    com.stardew.craft.client.combat.HospitalBedPose.sample(entity.hospitalBedTime(partialTick),
                            com.stardew.craft.client.combat.HospitalBedPose.hasArmor(entity)));
            return;
        }
        if (com.stardew.craft.cutscene.command.ElliottRowboatCommand.trembling(entity))
            stack.translate(.016 * Math.sin((entity.tickCount + partialTick) * 1.9), 0, 0);
        super.setupRotations(entity, stack, bob, yaw, partialTick);
        // Rest the lower thigh on the nine-pixel seat with the knees over its front edge.
        if (entity.isInDiningChair()) stack.translate(0, -.0625, 0);
        float seat = entity.shoreSeatWeight(entity.tickCount + partialTick);
        if (seat > 0) {
            // Keep the rotating lower front edge of the twelve-pixel leg on the sand.
            double angle = 1.44 * seat;
            double drop = 12 - 12 * Math.cos(angle) - 2 * Math.sin(angle);
            stack.translate(0, -drop * .9375 / 16, 0);
        }
        var frame = CombatCollapseModelPose.frame(entity, partialTick);
        if (frame != null) CombatCollapseModelPose.root(stack, model, frame, .9375F, entity);
    }

    @Override
    protected void scale(EventPlayerActorEntity entity, PoseStack stack, float partialTick) {
        // Match PlayerRenderer so the skin actor does not grow during the scene handoff.
        stack.scale(.9375F, .9375F, .9375F);
    }

    private static AbstractClientPlayer findSkinSource(EventPlayerActorEntity entity) {
        return findSkinSource(entity.getSkinSourcePlayerId());
    }

    public static boolean isSlimSkin(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        AbstractClientPlayer player = findSkinSource(playerId);
        if (player != null) {
            return com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).model() == PlayerSkin.Model.SLIM;
        }
        PlayerSkin skin = connectionSkin(playerId);
        return skin != null && skin.model() == PlayerSkin.Model.SLIM;
    }

    private static PlayerSkin connectionSkin(UUID playerId) {
        var connection = Minecraft.getInstance().getConnection();
        var info = playerId == null || connection == null ? null : connection.getPlayerInfo(playerId);
        return info == null ? null : com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(info);
    }

    private static AbstractClientPlayer findSkinSource(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return null;
        }
        for (AbstractClientPlayer player : level.players()) {
            if (player.getUUID().equals(playerId)) {
                return player;
            }
        }
        return null;
    }
}
