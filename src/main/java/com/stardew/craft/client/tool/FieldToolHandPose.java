package com.stardew.craft.client.tool;

import static com.stardew.craft.client.tool.FarmToolMotion.smooth;
import static com.stardew.craft.client.tool.MiningStroke.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.ScytheSwingAnimationState;
import com.stardew.craft.item.tool.FarmToolRelease;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.ScytheItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** First-person poses for tools whose working motion follows a use or harvest clock. */
final class FieldToolHandPose {
    record Action(Frame frame, float tip, float encumbrance) {
        static final Action REST = new Action(MiningStroke.REST, 0, 0);

        Frame withCarry(Frame carry) {
            float loose = 1 - .83f * encumbrance;
            return new Frame(add(frame.shoulder(), carry.shoulder(), loose),
                    add(frame.forearm(), carry.forearm(), loose), add(frame.wrist(), carry.wrist(), loose),
                    frame.arm(), frame.body(), frame.swingPitch() + carry.swingPitch() * loose,
                    frame.sweepYaw() + carry.sweepYaw() * loose);
        }

        private static Vec add(Vec a, Vec b, float t) {
            return a.offset(b.x(), b.y(), b.z(), t);
        }
    }

    private static final Frame HOE_LOAD = pose(.059f, -.04f, .078f, -5, 6, 2, 4, -1, -3);
    private static final Frame HOE_WIND = pose(.031f, .182f, -.085f, 23, 6, 7, 8, -2, 0);
    private static final Frame HOE_BRACE = pose(.02f, .154f, -.099f, 29, 5, 7, 9, -2, 1);
    private static final Frame HOE_FULL = pose(.035f, .14f, -.061f, 36, 7, 8, 15, -3, 2);
    private static final Frame HOE_LIFT = pose(.005f, .128f, -.096f, 19, 4, 5, 5, -3, 0);
    private static final Frame HOE_BITE = pose(-.093f, .005f, -.270f, -48, 5, 6, -11, 3, 0);
    private static final Frame HOE_PULL = pose(-.081f, -.026f, -.118f, -41, 2, 5, -6, 3, 1);
    private static final Frame HOE_CLEAR = pose(-.046f, .076f, -.086f, -12, 0, 5, 5, 2, 1);

    private static final Track HARVEST_REACH = new Track(key(0,0,0,0), key(1.05f,.062f,.045f,.034f),
            key(2.8f,.085f,.058f,-.016f), key(4.25f,-.043f,.015f,-.171f),
            key(5.55f,-.214f,-.037f,-.185f), key(6.45f,-.224f,-.025f,-.146f),
            key(7.6f,-.125f,.044f,-.085f), key(10,0,0,0));
    private static final Track HARVEST_ARM = new Track(key(0,0,0,0), key(1.45f,-4,9,-12),
            key(2.8f,-2,13,-15), key(4.15f,-6,13,3), key(5.55f,-8,3,18),
            key(6.45f,-7,-3,21), key(7.6f,-1,-4,11), key(10,0,0,0));
    private static final Track HARVEST_WRIST = new Track(key(0,0,0,0), key(1.5f,-2,-4,-1),
            key(2.8f,-10,-9,3), key(4.15f,-11,-6,5), key(5.55f,-8,7,9),
            key(6.65f,8,9,6), key(8.1f,10,4,-1), key(10,0,0,0));
    private static final Track HARVEST_PLANE = new Track(key(0,0,0,0), key(1.4f,-9,-14,0),
            key(2.8f,-22,-28,0), key(4.2f,-26,-7,0), key(5.55f,-25,18,0),
            key(6.65f,-15,26,0), key(8,-3,13,0), key(10,0,0,0));

    private FieldToolHandPose() {}

    static void place(FarmToolKind kind, PoseStack pose, int side) {
        float x, y, z, scale;
        switch (kind) {
            case HOE -> { x = .497f; y = -.52f; z = -1.14f; scale = .92f; }
            case SCYTHE -> { x = .568f; y = -.535f; z = -1.18f; scale = .91f; }
            case WATERING_CAN -> { x = .613f; y = -.525f; z = -1.19f; scale = .91f; }
            case PAN -> { x = .516f; y = -.532f; z = -1.16f; scale = .91f; }
            default -> throw new IllegalArgumentException("Not a field tool: " + kind);
        }
        pose.translate(side * x, y, z);
        pose.scale(scale, scale, scale);
    }

    static Frame stowed(FarmToolKind kind) {
        if (kind == FarmToolKind.WATERING_CAN) return pose(.022f,-1.44f,.039f, -8,4,-7, 7,-4,0);
        if (kind == FarmToolKind.PAN) return pose(.097f,-1.33f,.051f, -11,2,-9, 3,13,11);
        return pose(.087f,-1.34f,.059f, -11,8,-6, -5,5,-3);
    }

    static Frame draw(FarmToolKind kind, float t, Frame from, Frame held, boolean reverse) {
        if (reverse) return from.toward(held, smooth(t / 4));
        float progress = t / kind.drawTicks;
        var catchPose = switch (kind) {
            case WATERING_CAN -> pose(-.038f,-.024f,-.037f, -9,3,5, 6,4,6);
            case PAN -> pose(-.041f,.034f,-.047f, 1,-6,4, -8,2,-5);
            case SCYTHE -> pose(-.037f,.063f,-.021f, 11,-8,7, -3,9,-9);
            default -> pose(-.022f,.042f,-.032f, 8,4,6, 4,-2,-1);
        };
        if (progress < .57f) {
            float u = Mth.clamp(progress / .57f, 0, 1);
            return from.toward(catchPose, 1 - (1 - u) * (1 - u) * (1 - u));
        }
        return catchPose.toward(held, smooth((progress - .57f) / .43f));
    }

    static Frame stow(FarmToolKind kind, float t, Frame from) {
        var loosen = pose(.055f,-.083f,.055f, -4,2,-4, 5,5,4);
        if (t < .8f) return from.toward(loosen, smooth(t / .8f));
        return loosen.toward(stowed(kind), smooth((t - .8f) / (FarmToolKind.PUT_AWAY_TICKS - .8f)));
    }

    static Frame carry(FarmToolKind kind, float run, float sway, float rise, float lag, float lean, float nod) {
        float weight = switch (kind) {
            case WATERING_CAN -> .58f;
            case PAN -> .66f;
            case SCYTHE -> 1.12f;
            default -> .84f;
        };
        return new Frame(new Vec(weight * (.023f * sway + .018f * lean + .0032f * lag) + .027f * run,
                .022f * rise + .0031f * nod - .055f * run, weight * .022f * sway + .038f * run),
                new Vec(2.9f * rise + .53f * nod + 6 * run, -.86f * sway + .65f * lag,
                        weight * (2.4f * sway + 3.6f * lean - 3.5f * run)),
                new Vec(-1.6f * rise - .41f * nod - 3.4f * run, .51f * sway - .31f * lag,
                        -weight * (1.6f * sway + 1.4f * lean)), ZERO, ZERO, -2.1f * run);
    }

    static Action sample(LocalPlayer player, InteractionHand hand, ItemStack stack, float partial) {
        var kind = FarmToolKind.from(stack);
        if (kind == null || kind.mines()) return Action.REST;
        return switch (kind) {
            case HOE -> hoe(player, hand, stack, (HoeItem) stack.getItem(), partial);
            case SCYTHE -> {
                if (hand != InteractionHand.MAIN_HAND) {
                    yield new Action(FarmToolThirdPerson.strokeFrame(player, hand, partial), 0, .85f);
                }
                float tick = ScytheSwingAnimationState.isActive()
                        ? ScytheSwingAnimationState.getProgress(partial) * ScytheItem.SWING_TICKS
                        : 0;
                yield harvest(tick);
            }
            case WATERING_CAN -> {
                var motion = WateringCanMotion.sample(player, hand, stack, partial);
                yield motion == WateringCanMotion.REST ? Action.REST : new Action(motion.arm(), motion.tip(), effort(motion.arm(), motion.tip()));
            }
            case PAN -> {
                var frame = PanningMotion.sample(player, hand, partial);
                yield frame == MiningStroke.REST ? Action.REST : new Action(frame, 0, effort(frame, 0));
            }
            default -> Action.REST;
        };
    }

    private static float effort(Frame frame, float tip) {
        var reach = frame.shoulder();
        return smooth(5 * (Math.abs(reach.x()) + Math.abs(reach.y()) + Math.abs(reach.z())) + Math.abs(tip) / 55);
    }

    private static Action hoe(LocalPlayer player, InteractionHand hand, ItemStack stack, HoeItem item, float partial) {
        if (player.isUsingItem() && player.getUsedItemHand() == hand) {
            float ticks = player.getTicksUsingItem() + partial;
            return new Action(hoeHeld(ticks, charge(item, stack, ticks)), 0, smooth(ticks / 4));
        }
        var release = FarmToolRelease.current(player, hand, item);
        if (release == null) {
            var swing = FarmToolThirdPerson.strokeFrame(player, hand, partial);
            return swing == MiningStroke.REST ? Action.REST : new Action(swing, 0, .9f);
        }
        int held = release.heldTicks();
        return hoeRelease(release.progress(player, partial), held, charge(item, stack, held));
    }

    private static float charge(HoeItem item, ItemStack stack, float ticks) {
        return Math.min(item.getEffectiveMaxChargeLevel(stack), ticks / HoeItem.ticksPerChargeLevel(stack));
    }

    static Frame hoeHeld(float ticks, float charge) {
        if (ticks < 3) return MiningStroke.REST.toward(HOE_LOAD, smooth(ticks / 3));
        if (ticks < 9) return HOE_LOAD.toward(HOE_WIND, smooth((ticks - 3) / 6));
        var brace = HOE_WIND.toward(HOE_BRACE, smooth((ticks - 9) / 4));
        int level = (int) charge;
        float tension = level + smooth((charge - level - .56f) / .44f);
        return brace.toward(HOE_FULL, tension / (tension + 1.1f));
    }

    static Action hoeRelease(float t, float held, float charge) {
        float load = smooth(held / 9);
        var start = hoeHeld(held, charge);
        float pickup = .30f * (1 - load);
        Frame poised = start.toward(HOE_LIFT, 1 - load);
        float contact = .55f - .20f * load;
        Frame frame;
        if (t < pickup) frame = start.toward(poised, smooth(t / pickup));
        else if (t < contact) {
            float down = (t - pickup) / (contact - pickup);
            var driven = poised.toward(HOE_BITE, down * down);
            frame = new Frame(driven.shoulder(), driven.forearm(),
                    poised.wrist().toward(HOE_BITE.wrist(), down * down * down), ZERO, ZERO, driven.swingPitch());
        } else if (t < contact + .075f) frame = HOE_BITE;
        else if (t < .76f) frame = HOE_BITE.toward(HOE_PULL, smooth((t - contact - .075f) / (.685f - contact)));
        else if (t < .88f) frame = HOE_PULL.toward(HOE_CLEAR, smooth((t - .76f) / .12f));
        else frame = HOE_CLEAR.toward(MiningStroke.REST, smooth((t - .88f) / .12f));
        return new Action(frame, 0, held == 0 ? smooth(t / .14f) * (1 - smooth((t - .83f) / .17f))
                : 1 - smooth((t - .83f) / .17f));
    }

    static Action harvest(float tick) {
        if (tick <= 0 || tick >= ScytheItem.SWING_TICKS) return Action.REST;
        var plane = HARVEST_PLANE.sample(tick);
        var frame = new Frame(HARVEST_REACH.sample(tick), HARVEST_ARM.sample(tick), HARVEST_WRIST.sample(tick),
                ZERO, ZERO, plane.x(), plane.y());
        return new Action(frame, 0, smooth(tick / 2) * (1 - smooth((tick - 7.6f) / 2.4f)));
    }

    private static Frame pose(float x, float y, float z, float pitch, float yaw, float roll,
                              float wristPitch, float wristYaw, float wristRoll) {
        return new Frame(new Vec(x,y,z), new Vec(0,yaw,roll), new Vec(wristPitch,wristYaw,wristRoll),
                ZERO,ZERO,pitch);
    }
}
