package com.stardew.craft.client.npcnative;

import com.stardew.craft.port.PortItemData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.communitycenter.CinemaMenu;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class CinemaSnackProp {
    // Contact points on the actual item meshes, in the item's 16-unit authoring space.
    enum Grip {
        CARTON(8, 6, 11.5F, 4, 6, 8, 8, 11, 11, 26),
        TRUFFLE_POPCORN(12.5F, 5, 8, null, 12.5F, 5, 8, 0),
        HUMMUS(10, 2, 11.5F, null, 10, 2, 11.5F, 0),
        STARDROP_SORBET(11.5F, 4, 11, null, 11.5F, 4, 11, 0),
        MOUSSE_CAKE(4, 4, 14.5F, null, 4, 4, 14.5F, 0),
        PANZANELLA(12.5F, 5, 11.5F, null, 12.5F, 5, 11.5F, 0),
        BLACK_LICORICE(12, 6, 9.5F, null, 12, 6, 9.5F, 0),
        SOUR_SLIMES(13, 7, 8, null, 13, 7, 8, 0),
        FOUNTAIN_COLA(8, 6.5F, 12, null, 8, 16.5F, 11, 3),
        KALE_SMOOTHIE(8, 6.5F, 12, null, 12, 15.5F, 8.5F, 3),
        JAWBREAKER(12, 5, 12, null, 8, 10, 14, 12),
        STAR_COOKIE(5, 4, 9, null, 8, 15, 8, 8),
        ROCK_CANDY(8, 4, 9, null, 8, 18, 9, 14),
        COTTON_CANDY(8.5F, 3, 9, null, 8.5F, 11, 11, 12),
        NACHOS(8, 6, 11, 3, 6, 8, 9.5F, 14, 10, 19),
        BURGER(8, 3, 12, 3, 3, 8, 8, 7, 14, 5),
        APPLE(8, 6, 11, 2, 9.5F, 10, 9, 11, 11, 8),
        FRIES(8, 6, 11, 3.5F, 5, 8, 8, 13, 9, 15),
        SANDWICH(8, 7.5F, 11, 3, 8, 8, 8, 10.5F, 12, 8),
        PLATE(11, 1, 14.75F, 1.25F, .5F, 8, 8, 2.3F, 14, 5),
        CUP(15, 8, 8, 3, 5, 8, 7, 11, 12, 32),
        POUCH(8, 8, 10, 3, 7, 8, 8, 15, 10, 38);

        final Vector3f primary, secondary, biteOffset;
        final float tilt;

        Grip(float x, float y, float z, float rx, float ry, float rz,
             float lipX, float lipY, float lipZ, float tiltDegrees) {
            this(x, y, z, new Vector3f(rx, ry, rz), lipX, lipY, lipZ, tiltDegrees);
        }
        Grip(float x, float y, float z, Vector3f secondary,
             float lipX, float lipY, float lipZ, float tiltDegrees) {
            primary = new Vector3f(x, y, z);
            this.secondary = secondary;
            biteOffset = new Vector3f(lipX - x, lipY - y, lipZ - z);
            tilt = (float) Math.toRadians(tiltDegrees);
        }
        Portion portion() {
            return switch (this) {
                case HUMMUS -> Portion.HUMMUS;
                case STARDROP_SORBET -> Portion.SORBET;
                case MOUSSE_CAKE -> Portion.CAKE;
                case PANZANELLA -> Portion.SALAD;
                case BLACK_LICORICE -> Portion.LICORICE;
                case SOUR_SLIMES -> Portion.GUMMY;
                case TRUFFLE_POPCORN -> Portion.POPCORN;
                default -> null;
            };
        }

        static Grip of(net.minecraft.world.item.ItemStack stack) {
            if (stack.is(ModItems.CINEMA_PIZZA.get())) return PLATE;
            var variant = PortItemData.get(stack, DataComponents.CUSTOM_MODEL_DATA);
            return switch (variant == null ? 8 : variant.value()) {
                case CinemaMenu.COTTON_CANDY_MODEL -> COTTON_CANDY;
                case 1 -> CUP;
                case 2 -> FOUNTAIN_COLA;
                case 3 -> SOUR_SLIMES;
                case 5 -> NACHOS;
                case 6 -> BURGER;
                case 7 -> SANDWICH;
                case 9 -> FRIES;
                case 11 -> BLACK_LICORICE;
                case 12 -> STAR_COOKIE;
                case 13 -> JAWBREAKER;
                case 14 -> POUCH;
                case 15 -> HUMMUS;
                case 16 -> KALE_SMOOTHIE;
                case 17 -> APPLE;
                case 18 -> PANZANELLA;
                case 19 -> TRUFFLE_POPCORN;
                case 20 -> MOUSSE_CAKE;
                case 22 -> STARDROP_SORBET;
                case 23 -> ROCK_CANDY;
                default -> CARTON;
            };
        }
    }

    // Bounds are measured only on model changes, never by scanning the mesh every frame.
    private NativeNpcModel boundModel;
    private Hand left, right;
    private float servingScale;

    private record Hand(String upper, String bone, Vector3f tip) {
        boolean divided() { return !upper.equals(bone); }
        Vector3f palm(NativeNpcPose pose) {
            return pose.boneMatrix(bone).transformPosition(new Vector3f(tip));
        }
        static Hand bind(NativeNpcModel model, String side) {
            String upper = "arm_" + side;
            for (String bone : new String[]{"forearm_" + side, upper}) {
                int index = -1;
                for (int i = 0; i < model.bones().size(); i++)
                    if (model.bones().get(i).name().equals(bone)) { index = i; break; }
                if (index < 0) continue;
                Vector3f tip = null;
                for (var quad : model.quads()) {
                    // An open sleeve can reach farther than the hand. Use the centre
                    // of a drawn end face, not the bounding box of the cuff's edges.
                    if (quad.bone() != index || quad.normal()[1] > -.5F) continue;
                    var center = new Vector3f();
                    for (var v : quad.vertices()) center.add(v[0], v[1], v[2]);
                    center.mul(.25F);
                    if (tip == null || center.y < tip.y) tip = center;
                }
                if (tip != null) return new Hand(upper, bone, tip);
            }
            return null;
        }
    }

    private static float ease(float t, float start, float end) {
        float f = Mth.clamp((t - start) / (end - start), 0, 1);
        return f * f * (3 - 2 * f);
    }

    enum Portion {
        HUMMUS("hummus_tray", "hummus_stick", new Vector3f(5, 4, 9)
                .add(new Vector3f(0, 3.5F, 1).rotateZ((float)Math.toRadians(22.5))), new Vector3f(5, 4, 9)),
        SORBET("stardrop_sorbet_cup", "stardrop_sorbet_bite", "stardrop_sorbet_spoon",
                new Vector3f(4, 8.6F, 8).add(new Vector3f(-4, 0, 0).rotateZ((float) Math.toRadians(-45))),
                new Vector3f(5.95F, 9.8F, 8.6F)),
        CAKE("mousse_cake_plate", "mousse_cake_bite", "mousse_cake_fork",
                new Vector3f(2, 4.25F, 2.7F), new Vector3f(7, 6.75F, 3.7F)),
        SALAD("panzanella_bowl", "panzanella_bread", "panzanella_fork",
                new Vector3f(1, 8.25F, 8), new Vector3f(7, 10, 8.5F)),
        LICORICE("black_licorice_pair", "black_licorice_tip",
                new Vector3f(4, 13, 8), new Vector3f(6, 16, 9)),
        GUMMY("sour_slimes_bag", "sour_slimes_berry",
                new Vector3f(4.05F, 12.45F, 8.4F), new Vector3f(7.05F, 12.45F, 9.4F)),
        POPCORN("truffle_popcorn_carton", "truffle_popcorn_kernel",
                new Vector3f(3.6F, 9.3F, 9.5F), new Vector3f(6.6F, 10, 9.5F));

        final ModelResourceLocation containerModel, pieceModel, utensilModel;
        final Vector3f contact, edibleEnd;

        Portion(String container, String piece, Vector3f contact, Vector3f edibleEnd) {
            this(container, piece, null, contact, edibleEnd);
        }

        Portion(String container, String piece, String utensil, Vector3f contact, Vector3f edibleEnd) {
            this.containerModel = model(container);
            this.pieceModel = model(piece);
            this.utensilModel = utensil == null ? null : model(utensil);
            this.contact = contact;
            this.edibleEnd = edibleEnd;
        }

        private static ModelResourceLocation model(String name) {
            return new ModelResourceLocation(new ResourceLocation("stardewcraft", "item/cinema_" + name), "standalone");
        }
    }

    public record Held(Matrix4f item, Portion portion, Matrix4f piece, Matrix4f utensil) {
        Held(Matrix4f item, Portion portion, Matrix4f piece) {
            this(item, portion, piece, null);
        }
    }

    public Held pose(EventActorEntity actor, NativeNpcModel model, NativeNpcPose pose, float partialTick) {
        if (actor.cinemaSnack().isEmpty()) return null;
        var grip = Grip.of(actor.cinemaSnack());
        float age = actor.cinemaBiteAge(partialTick);
        var portion = grip.portion();
        if (portion != null) {
            var tray = attach(model, pose, grip, actor.getNpcId(), -1);
            if (tray == null) return null;
            if (age >= 0 && right != null) return pickPortion(pose, tray, age, actor.getNpcId(), portion);
            return new Held(tray, null, null);
        }
        var attachment = attach(model, pose, grip, actor.getNpcId(), actor.cinemaSeated() ? age : -1);
        return attachment == null ? null : new Held(attachment, null, null);
    }

    private Held pickPortion(NativeNpcPose pose, Matrix4f tray, float age, String npc, Portion portion) {
        if (age >= 38) return new Held(tray, portion, null);
        if ((portion == Portion.CAKE || portion == Portion.SORBET) && age > 12 && age < 30 && pose.hasBone("head")) {
            // Measure mouth clearance above the dessert in its own model space.
            // The angled spoon needs extra room to turn above the upper scoop.
            float height = new Matrix4f(tray).invert().transformPosition(mouth(pose, npc)).y;
            float clearance = portion == Portion.SORBET ? 22 : 14.5F;
            float aside = (1 - ease(height, clearance, clearance + 1.5F)) * ease(age, 12, 19) * (1 - ease(age, 25, 30));
            if (aside > 0) {
                var before = left.palm(pose);
                var offset = tray.transformDirection(portion == Portion.SORBET
                        ? new Vector3f(7, 1, -2) : new Vector3f(3, -1, 7));
                reach(pose, left, new Vector3f(before).add(offset), 1, aside);
                var shift = left.palm(pose).sub(before);
                tray.translateLocal(shift.x, shift.y, shift.z);
            }
        }
        float take = ease(age, 0, 5);
        float release = 1 - ease(age, portion.utensilModel != null ? 34 : 24, 38);
        float bite;
        var target = new Vector3f(portion.contact);
        var basis = new Matrix4f(tray).setTranslation(0, 0, 0);
        if (portion == Portion.HUMMUS) {
            // Clear the divider before lowering the stick into the dip.
            float across = ease(age, 9, 12);
            float dip = ease(age, 12, 14) * (1 - ease(age, 14, 16));
            target.add((right.divided() ? 5 : 2.75F) * across,
                    4 * ease(age, 5, 9) - (right.divided() ? 2 : 2.1F) * dip, (right.divided() ? -2 : 1.5F) * across);
            bite = ease(age, 16, 21);
            basis.rotateZ((float)Math.toRadians(110) * bite);
        } else if (portion == Portion.SORBET) {
            // Pull the spoon out of the notch before turning the handle toward
            // horizontal. Reverse the arc to nest the empty spoon on the rim.
            float pull = ease(age, 5, 9) * (1 - ease(age, 32, 34));
            float scoop = ease(age, 9, 14) * (1 - ease(age, 29, 32));
            bite = ease(age, 14, 21) * (1 - ease(age, 24, 29));
            target.add(-4 * pull, pull + 7 * scoop, 0);
            basis.rotateY((float) Math.toRadians(-24) * bite);
            basis.rotateZ((float) Math.toRadians(12 * scoop + 22 * bite));
        } else if (portion.utensilModel != null) {
            // The dessert fork starts on the plate, below the cake. Clear its
            // front edge before turning inward, then return the empty fork.
            float lift = ease(age, 5, 12) * (1 - ease(age, 30, 34));
            if (portion == Portion.CAKE) target.add(-2 * lift, 8 * lift, -3 * lift);
            else target.y += 4 * lift;
            bite = ease(age, 12, 21) * (1 - ease(age, 24, 30));
            basis.rotateY((float) Math.toRadians(-24) * bite);
            basis.rotateZ((float) Math.toRadians(14) * bite);
        } else if (portion == Portion.LICORICE) {
            // Bend away from the other stick around the outside edge, then lift the torn end clear.
            float bend = ease(age, 5, 10);
            float angle = (float) Math.toRadians(29) * bend;
            target.set(0, 2, 0).rotateZ(angle).add(4, 11, 8);
            target.add(-2 * ease(age, 9, 14), 3 * ease(age, 10, 15), 0);
            bite = ease(age, 14, 21);
            basis.rotateZ(angle - (float) Math.toRadians(58) * bite);
        } else if (portion == Portion.GUMMY) {
            // Lift the whole gummy clear of the torn edge before turning it toward the face.
            target.y += 4 * ease(age, 5, 12);
            bite = ease(age, 12, 21);
            basis.rotateZ((float) Math.toRadians(32) * bite);
        } else {
            // Pinch the kernel at the rim and lift it above the remaining crown.
            target.y += 3.5F * ease(age, 5, 11);
            bite = ease(age, 10, 21);
            basis.rotateZ((float)Math.toRadians(24) * bite);
        }
        tray.transformPosition(target);
        if (bite > 0 && pose.hasBone("head")) {
            if (right.divided()) pose.addRotation("head", 6 * bite * release, 0, 0);
            var lips = mouth(pose, npc);
            var end = basis.transformDirection(new Vector3f(portion.edibleEnd).sub(portion.contact));
            target.lerp(lips.sub(end), bite);
        }
        if (!right.divided() && age >= 5) {
            // A rigid arm has a fixed reach. The wrist can turn the stick toward the food or lips.
            var shoulder = pose.pointOnBone(right.upper, 0, 0, 0);
            var pieceVector = basis.transformDirection(new Vector3f(portion.edibleEnd).sub(portion.contact));
            var end = new Vector3f(target).add(pieceVector);
            target = jointOnArc(shoulder, shoulder.distance(right.palm(pose)), end, pieceVector.length(), target);
            var towardEnd = end.sub(target);
            if (towardEnd.lengthSquared() > .0001F)
                basis = new Matrix4f().rotation(new Quaternionf().rotationTo(pieceVector.normalize(), towardEnd.normalize())).mul(basis);
        }
        reach(pose, right, target, -1, take * release);
        if (age < 5) return new Held(tray, null, null);
        boolean holdingUtensil = portion.utensilModel != null && age < 34;
        if (age >= 24 && !holdingUtensil) return new Held(tray, portion, null);
        var hand = new Matrix4f().translation(right.palm(pose)).mul(basis)
                .translate(-portion.contact.x, -portion.contact.y, -portion.contact.z);
        return new Held(tray, portion, age < 24 ? hand : null, holdingUtensil ? hand : null);
    }

    private static Vector3f mouth(NativeNpcPose pose, String npc) {
        float chin = npc.equals("krobus") ? 5.5F : 0;
        float inset = npc.equals("krobus") || npc.equals("dwarf") ? 1.15F : 0;
        return pose.pointOnBone("head", 0, chin + .75F, inset - 4.55F);
    }

    Matrix4f attach(NativeNpcModel model, NativeNpcPose pose, Grip grip, String npc, float age) {
        if (model != boundModel) {
            left = Hand.bind(model, "left");
            right = Hand.bind(model, "right");
            if (left != null) {
                // Size the serving once. A bent elbow must not shrink the food.
                var rest = new NativeNpcPose(model);
                rest.reset();
                float span = rest.pointOnBone(left.upper, 0, 0, 0).distance(left.palm(rest));
                servingScale = Mth.clamp(span * .043F, .27F, .46F);
            }
            boundModel = model;
        }
        if (left == null) return null;
        float lift = ease(age, 0, 14) * (1 - ease(age, 28, 38));
        float bite = ease(age, 15, 21) * (1 - ease(age, 24, 32));
        // Wrist pitch controls the vessel independently of the elbow. Keep it upright
        // relative to the torso at rest, then tilt about the actual point of support.
        var body = pose.hasBone("body") ? pose.boneMatrix("body").getNormalizedRotation(new Quaternionf()) : new Quaternionf();
        var shoulder = pose.pointOnBone(left.upper, 0, 0, 0);
        float scale = switch (grip) {
            case JAWBREAKER -> .28F;
            case STARDROP_SORBET -> Math.min(servingScale, .42F);
            default -> servingScale;
        };
        var itemBasis = new Matrix4f().rotation(body).rotateX(grip.tilt * bite).scale(scale);
        // Turn the plate so its rear edge rests on the left palm and the fork faces the right hand.
        if (grip == Grip.MOUSSE_CAKE) itemBasis.rotateY((float) Math.toRadians(70));
        pose.addRotation(left.bone, 60, 0, 0);
        var support = left.palm(pose);
        if (right != null) {
            // A seated thigh projects forward from the hip. Carry food in front
            // of the chest, with shared trays closer to the other hand.
            boolean shared = grip.portion() != null;
            float span = shoulder.distance(left.palm(pose));
            support = new Vector3f(shoulder).lerp(pose.pointOnBone(right.upper, 0, 0, 0), shared ? .38F : .12F);
            float drop = left.divided() ? .32F : .12F;
            support.add(new Vector3f(0, -drop * span, -.87F * span).rotate(body));
            if (shared && !left.divided() && !right.divided()) {
                // Both palms must be able to meet the tray at pickup without stretching a rigid arm.
                var otherShoulder = pose.pointOnBone(right.upper, 0, 0, 0);
                var offset = itemBasis.transformDirection(new Vector3f(grip.portion().contact).sub(grip.primary));
                support = jointOnArc(shoulder, span, new Vector3f(otherShoulder).sub(offset),
                        otherShoulder.distance(right.palm(pose)), support);
            }
        }
        if (lift > 0 && pose.hasBone("head")) {
            pose.addRotation("head", 8 * bite, 0, 0);
            var target = new Vector3f(support).add(-1.7F, 2.4F, -.7F);
            var lips = mouth(pose, npc);
            if (!left.divided() && bite > 0) {
                // With no elbow joint, turn the food at the wrist so its edible
                // edge reaches the lips while the hand stays on its fixed arc.
                var edge = itemBasis.transformDirection(new Vector3f(grip.biteOffset));
                // Some rigs parent the shoulders to the head, which just tilted.
                var pivot = pose.pointOnBone(left.upper, 0, 0, 0);
                var wrist = jointOnArc(pivot, pivot.distance(left.palm(pose)), lips, edge.length(), support);
                var turn = new Quaternionf().rotationTo(edge.normalize(), new Vector3f(lips).sub(wrist).normalize());
                itemBasis.rotateLocal(new Quaternionf().slerp(turn, bite));
            }
            target.lerp(lips.sub(itemBasis.transformDirection(new Vector3f(grip.biteOffset))), bite);
            support.lerp(target, lift);
        }
        reach(pose, left, support, 1, 1);

        // The food has its own attachment transform. Its primary contact stays on the
        // final posed palm even when the IK target lies beyond a short character's reach.
        var attachment = new Matrix4f().translation(left.palm(pose)).mul(itemBasis)
                .translate(-grip.primary.x, -grip.primary.y, -grip.primary.z);
        if (right != null && grip.secondary != null && lift > 0)
            reach(pose, right, attachment.transformPosition(new Vector3f(grip.secondary)), -1, lift);
        return attachment;
    }

    /** The joint nearest the intended pose given the fixed lengths on either side of it. */
    private static Vector3f jointOnArc(Vector3f root, float first, Vector3f end, float second, Vector3f preferred) {
        var axis = new Vector3f(end).sub(root);
        float distance = axis.length();
        if (distance < .0001F) return preferred;
        axis.div(distance);
        float along = Mth.clamp((first * first - second * second + distance * distance) / (2 * distance), -first, first);
        var bend = new Vector3f(preferred).sub(root);
        bend.fma(-bend.dot(axis), axis);
        if (bend.lengthSquared() < .0001F) {
            bend.set(Math.abs(axis.z) > .8F ? 1 : 0, 0, Math.abs(axis.z) > .8F ? 0 : 1).cross(axis);
        }
        return new Vector3f(root).fma(along, axis)
                .fma((float)Math.sqrt(Math.max(0, first * first - along * along)), bend.normalize());
    }

    /** Point a rigid upper arm and forearm at the support point while keeping the elbow on its own side. */
    private static void reach(NativeNpcPose pose, Hand hand, Vector3f target, int side, float weight) {
        var shoulder = pose.pointOnBone(hand.upper, 0, 0, 0);
        var palm = hand.palm(pose);
        var grip = new Vector3f(palm).lerp(target, weight);
        if (palm.distanceSquared(grip) < .0001F) return;
        if (!hand.divided()) {
            align(pose, hand.upper, shoulder, palm, grip);
            return;
        }
        var elbow = pose.pointOnBone(hand.bone, 0, 0, 0);
        float upper = shoulder.distance(elbow), lower = elbow.distance(palm);
        if (upper < .01F || lower < .01F) return;
        var axis = grip.sub(shoulder, new Vector3f());
        if (axis.lengthSquared() < .0001F) return;
        float distance = Mth.clamp(axis.length(), Math.abs(upper - lower) + .001F, upper + lower - .001F);
        axis.normalize();
        grip.set(shoulder).fma(distance, axis);
        var pole = new Vector3f(side * .65F, -.85F, .45F);
        pole.fma(-pole.dot(axis), axis);
        if (pole.lengthSquared() < .0001F) pole.set(0, 0, -1).fma(axis.z, axis);
        pole.normalize();
        var restingBend = elbow.sub(shoulder, new Vector3f());
        restingBend.fma(-restingBend.dot(axis), axis);
        if (restingBend.lengthSquared() > .0001F) {
            restingBend.normalize().lerp(pole, ease(palm.distance(grip), 0, 4));
            if (restingBend.lengthSquared() > .0001F) pole.set(restingBend).normalize();
        }
        float along = (upper * upper - lower * lower + distance * distance) / (2 * distance);
        var newElbow = new Vector3f(shoulder).fma(along, axis)
                .fma((float)Math.sqrt(Math.max(0, upper * upper - along * along)), pole);
        align(pose, hand.upper, shoulder, elbow, newElbow);
        align(pose, hand.bone, pose.pointOnBone(hand.bone, 0, 0, 0), hand.palm(pose), grip);
    }

    private static void align(NativeNpcPose pose, String bone, Vector3f pivot, Vector3f end, Vector3f target) {
        var rotation = new Quaternionf().rotationTo(end.sub(pivot).normalize(), target.sub(pivot, new Vector3f()).normalize());
        pose.overrideWorldTransform(bone, new Matrix4f().translation(pivot).rotate(rotation)
                .translate(-pivot.x, -pivot.y, -pivot.z).mul(pose.boneMatrix(bone)));
    }

    /** Called in the very same model-unit frame used for character geometry. */
    public static void render(EventActorEntity actor, Held held, PoseStack stack,
                              MultiBufferSource buffers, int light) {
        if (held == null || actor.isInvisible()) return;
        if (held.portion() != null) {
            renderPart(held.item(), held.portion().containerModel, stack, buffers, light);
            if (held.portion().utensilModel != null)
                renderPart(held.utensil() == null ? held.item() : held.utensil(),
                        held.portion().utensilModel, stack, buffers, light);
            if (held.piece() != null) renderPart(held.piece(), held.portion().pieceModel, stack, buffers, light);
            return;
        }
        stack.pushPose();
        com.stardew.craft.port.PortVertex.mulPose(stack, held.item());
        // ItemRenderer centres NONE-context items on (8,8,8) and draws them in block units.
        stack.translate(8, 8, 8);
        stack.scale(16, 16, 16);
        Minecraft.getInstance().getItemRenderer().renderStatic(actor.cinemaSnack(), ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, stack, buffers, actor.level(), 0);
        stack.popPose();
    }

    private static void renderPart(Matrix4f transform, ModelResourceLocation part, PoseStack stack,
                                   MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        stack.pushPose();
        com.stardew.craft.port.PortVertex.mulPose(stack, transform);
        stack.scale(16, 16, 16);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(part), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
