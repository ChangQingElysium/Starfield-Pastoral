package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.ScytheSwingAnimationState;
import com.stardew.craft.client.combat.CombatCollapseClientState;
import com.stardew.craft.client.renderer.UtilityToolHandPose;
import com.stardew.craft.item.tool.FarmToolRelease;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.PanItem;
import com.stardew.craft.item.tool.ScytheItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Physical tool arm, shoulder turn and counterbalance on the world's player model. */
public final class FarmToolThirdPerson {
    private static final Map<AbstractClientPlayer, Swing> SWINGS = new WeakHashMap<>();

    private record Swing(Item item, InteractionHand hand, int slot, int start, MiningStroke.Playback stroke) {
        boolean matches(AbstractClientPlayer player, InteractionHand currentHand) {
            return hand == currentHand && player.getItemInHand(hand).is(item)
                    && slot == FarmToolThirdPerson.slot(player, hand);
        }
    }

    private FarmToolThirdPerson() {}

    private static int slot(AbstractClientPlayer player, InteractionHand hand) {
        return player.isLocalPlayer() && hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
    }

    /** Vanilla calls this branch for an accepted swing on either the local or remote player. */
    public static void beginSwing(AbstractClientPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Item item = stack.getItem();
        var motion = FarmToolMotion.from(item);
        if ((motion == FarmToolMotion.SCYTHE && hand == InteractionHand.MAIN_HAND)
                || (motion == null && !UtilityToolHandPose.owns(stack))) {
            SWINGS.remove(player);
            return;
        }
        MiningStroke.Playback stroke = null;
        if (motion != null) {
            var previous = SWINGS.get(player);
            var initial = MiningStroke.REST;
            if (previous != null && previous.stroke != null && previous.matches(player, hand)) {
                int elapsed = player.tickCount - previous.start;
                // Held mining can request a vanilla swing every three ticks, even mid-strike.
                if (elapsed >= 0 && elapsed < motion.stroke.nextStroke) return;
                if (elapsed >= 0 && elapsed < motion.stroke.duration) initial = previous.stroke.sample(elapsed);
            }
            var hit = player.isLocalPlayer() ? Minecraft.getInstance().hitResult
                    : player.pick(player.getBlockReach(), 1, false);
            stroke = new MiningStroke.Playback(motion.stroke, hit != null && hit.getType() != HitResult.Type.MISS, initial);
        }
        SWINGS.put(player, new Swing(item, hand, slot(player, hand), player.tickCount, stroke));
    }

    static MiningStroke.Frame strokeFrame(AbstractClientPlayer player, InteractionHand hand, float partial) {
        var stack = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND && stack.getItem() instanceof ScytheItem) {
            return harvestFrame(player, stack, partial);
        }
        if (stack.getItem() instanceof HoeItem hoe) {
            var frame = hoeUseFrame(player, hand, stack, hoe, partial);
            if (frame != null) return frame;
        }
        var swing = SWINGS.get(player);
        if (swing == null || swing.stroke == null || !swing.matches(player, hand)) return MiningStroke.REST;
        float tick = player.tickCount - swing.start + partial;
        return tick >= swing.stroke.clip().duration ? MiningStroke.REST : swing.stroke.sample(tick);
    }

    private static MiningStroke.Frame harvestFrame(AbstractClientPlayer player, ItemStack stack, float partial) {
        if (player.isLocalPlayer()) {
            return ScytheSwingAnimationState.isActive()
                    ? ScytheSweep.INSTANCE.at(ScytheSwingAnimationState.getProgress(partial) * ScytheItem.SWING_TICKS, true)
                    : MiningStroke.REST;
        }
        var release = FarmToolRelease.current(player, InteractionHand.MAIN_HAND, stack.getItem());
        return release == null ? MiningStroke.REST
                : ScytheSweep.INSTANCE.at(release.progress(player, partial) * ScytheItem.SWING_TICKS, true);
    }

    private static MiningStroke.Frame hoeUseFrame(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
            HoeItem hoe, float partial) {
        var release = FarmToolRelease.current(player, hand, hoe);
        if (player.isUsingItem()) {
            if (player.getUsedItemHand() != hand) return null;
            int held = player.getTicksUsingItem();
            // A tracked release can arrive before vanilla clears the remote active-hand flag.
            if (player.isLocalPlayer() || release == null || player.tickCount - held >= release.started()) {
                return HoeStroke.held(held + partial, charge(stack, hoe, held + partial));
            }
        }
        if (release == null) return null;
        int ticks = release.heldTicks();
        return HoeStroke.release(release.progress(player, partial), FarmToolMotion.hoeLift(ticks), charge(stack, hoe, ticks));
    }

    private static float charge(ItemStack stack, HoeItem hoe, float ticks) {
        return Math.min(hoe.getEffectiveMaxChargeLevel(stack), ticks / HoeItem.ticksPerChargeLevel(stack));
    }

    public static void turnMiningHaft(PoseStack pose, AbstractClientPlayer player, HumanoidArm arm) {
        if (player.isSpectator() || !player.isAlive() || CombatCollapseClientState.isCollapsing(player)) return;
        var hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        var stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof PanItem) {
            float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
            var frame = PanningMotion.sample(player, hand, partial);
            int side = arm == HumanoidArm.LEFT ? -1 : 1;
            pose.mulPose(Axis.XP.rotationDegrees(frame.arm().x() - frame.wrist().x()));
            pose.mulPose(Axis.ZP.rotationDegrees(-side * frame.wrist().z()));
            pose.mulPose(Axis.YP.rotationDegrees(side * frame.wrist().y()));
            return;
        }
        if (WateringCanMotion.matches(stack)) {
            float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
            var motion = WateringCanMotion.sample(player, hand, stack, partial);
            int side = arm == HumanoidArm.LEFT ? -1 : 1;
            pose.mulPose(Axis.YP.rotationDegrees(side * motion.arm().wrist().y()));
            pose.mulPose(Axis.XP.rotationDegrees(motion.arm().arm().x() - motion.tip()));
            return;
        }
        var motion = FarmToolMotion.from(stack.getItem());
        if (motion == null) return;
        if (player.isUsingItem() && (motion != FarmToolMotion.HOE || player.getUsedItemHand() != hand)) return;
        float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        motion.stroke.orientWorldGrip(pose, strokeFrame(player, hand, partial), arm == HumanoidArm.LEFT);
    }

    public static boolean apply(PlayerModel<?> model, AbstractClientPlayer player, float age) {
        if (player.isSpectator() || !player.isAlive() || CombatCollapseClientState.isCollapsing(player)) return false;
        float partial = Mth.clamp(age - player.tickCount, 0, 1);
        boolean mainRelease = applyRelease(model, player, InteractionHand.MAIN_HAND, partial);
        boolean offRelease = applyRelease(model, player, InteractionHand.OFF_HAND, partial);
        if (mainRelease || offRelease) return true;
        if (player.isUsingItem()) {
            var hand = player.getUsedItemHand();
            var stack = player.getUseItem();
            if (stack.getItem() instanceof PanItem) {
                applyStroke(model, player, hand, PanningMotion.sample(player, hand, partial));
                return true;
            }
            return false;
        }
        var swing = SWINGS.get(player);
        if (swing == null) return false;
        var stack = player.getItemInHand(swing.hand);
        int elapsed = player.tickCount - swing.start;
        if (!swing.matches(player, swing.hand)) {
            SWINGS.remove(player);
            return false;
        }
        if (swing.stroke != null) {
            if (elapsed >= swing.stroke.clip().duration) {
                // A coalesced vanilla mining swing can outlast the visual recovery.
                // Keep its last frames from adding a second shoulder flick, e.g. with fatigue.
                if (model.attackTime > 0) return true;
                SWINGS.remove(player);
                return false;
            }
            var frame = swing.stroke.sample(elapsed + partial);
            applyStroke(model, player, swing.hand, frame);
            return true;
        }
        if (model.attackTime > 0 && IClientItemExtensions.of(stack) instanceof UtilityToolHandPose utility
                && utility != UtilityToolHandPose.FLUTE) {
            utilityPose(model, player, swing.hand, utility, model.attackTime);
            return true;
        }
        if (elapsed > 1) SWINGS.remove(player);
        return false;
    }

    private static boolean applyRelease(PlayerModel<?> model, AbstractClientPlayer player, InteractionHand hand, float partial) {
        var stack = player.getItemInHand(hand);
        var item = stack.getItem();
        if (hand == InteractionHand.MAIN_HAND && item instanceof ScytheItem && !player.isUsingItem()) {
            var frame = harvestFrame(player, stack, partial);
            if (frame != MiningStroke.REST) applyStroke(model, player, hand, frame);
            return frame != MiningStroke.REST || (model.attackTime > 0 && player.swingingArm == hand);
        }
        if (WateringCanMotion.matches(stack)) {
            var motion = WateringCanMotion.sample(player, hand, stack, partial);
            if (motion == WateringCanMotion.REST) return false;
            applyStroke(model, player, hand, motion.arm());
            return true;
        }
        if (item instanceof HoeItem hoe) {
            var frame = hoeUseFrame(player, hand, stack, hoe, partial);
            if (frame == null) return false;
            applyStroke(model, player, hand, frame);
            return true;
        }
        return false;
    }

    /** Lower the shoulders for ground work after vanilla has placed the head, arms and legs for this frame. */
    public static void leanIntoTool(PlayerModel<?> model, AbstractClientPlayer player, float age) {
        if (model.crouching || !player.onGround() || player.isPassenger() || player.isSleeping()
                || player.isSpectator() || !player.isAlive() || CombatCollapseClientState.isCollapsing(player)) return;
        var hand = player.isUsingItem() ? player.getUsedItemHand() : InteractionHand.MAIN_HAND;
        float partial = Mth.clamp(age - player.tickCount, 0, 1);
        float weight = toolWeight(player, hand, partial);
        if (weight == 0 && !player.isUsingItem()) {
            weight = toolWeight(player, hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, partial);
        }
        if (weight == 0) return;
        float drop = weight * 3.2f;
        model.body.xRot += weight * .21f;
        model.body.y += drop;
        model.head.y += drop;
        model.rightArm.y += drop;
        model.leftArm.y += drop;
    }

    private static float toolWeight(AbstractClientPlayer player, InteractionHand hand, float partial) {
        var item = player.getItemInHand(hand).getItem();
        if (!(item instanceof HoeItem) && !(item instanceof ScytheItem)) return 0;
        float pitch = strokeFrame(player, hand, partial).swingPitch();
        return Mth.clamp(-pitch / (item instanceof HoeItem ? 44 : 36), 0, 1);
    }

    private static void applyStroke(PlayerModel<?> model, AbstractClientPlayer player, InteractionHand hand, MiningStroke.Frame frame) {
        var arm = frame.arm();
        var body = frame.body();
        setArms(model, player, hand, arm.x() * Mth.DEG_TO_RAD, -arm.y() * Mth.DEG_TO_RAD,
                arm.z() * Mth.DEG_TO_RAD, -body.x() * Mth.DEG_TO_RAD, body.y() * Mth.DEG_TO_RAD,
                body.z() * Mth.DEG_TO_RAD);
    }

    private static void utilityPose(PlayerModel<?> model, AbstractClientPlayer player, InteractionHand hand,
            UtilityToolHandPose tool, float progress) {
        float wind = UtilityToolHandPose.wind(progress);
        float touch = UtilityToolHandPose.contact(progress);
        float follow = UtilityToolHandPose.follow(progress);
        switch (tool) {
            case MILK -> setArms(model, player, hand, -.42f * touch - .66f * follow, -.26f * touch, -.14f * touch, -.06f * touch);
            case SHEAR -> setArms(model, player, hand, -.27f * wind - .98f * touch, .15f * wind - .25f * touch, -.16f * follow, -.08f * touch);
            case PAINT -> setArms(model, player, hand, -.52f * wind - .74f * touch, .30f * wind - .64f * follow, .21f * wind - .29f * follow, -.12f * follow);
            case CAST -> setArms(model, player, hand, .12f * wind - 1.55f * touch, .18f * wind - .30f * touch, .28f * wind - .49f * touch, -.12f * touch);
            case POINT -> setArms(model, player, hand, -.18f * wind - 1.12f * touch, -.14f * touch, .05f * follow, -.04f * touch);
            case FIT -> setArms(model, player, hand, -.25f * wind - .76f * touch, -.26f * touch, -.36f * follow, -.07f * touch);
            case COMPASS -> setArms(model, player, hand, -.43f * touch, -.16f * touch, .08f * follow, 0);
            case FLUTE -> { /* The native sustained horn pose follows the used hand and head. */ }
        }
    }

    /** Signed angles are authored for the right hand. Shoulder anchors stay attached to the turned torso. */
    private static void setArms(PlayerModel<?> model, AbstractClientPlayer player, InteractionHand hand,
            float pitch, float yaw, float roll, float turn) {
        setArms(model, player, hand, pitch, yaw, roll, turn, pitch * .16f, -roll * .23f);
    }

    private static void setArms(PlayerModel<?> model, AbstractClientPlayer player, InteractionHand hand,
            float pitch, float yaw, float roll, float turn, float supportPitch, float supportRoll) {
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        ModelPart grip = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ModelPart support = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        float twist = turn * side;
        model.body.yRot += twist;
        model.rightArm.z = Mth.sin(model.body.yRot) * 5;
        model.leftArm.z = -model.rightArm.z;
        model.leftArm.x = Mth.cos(model.body.yRot) * 5;
        model.rightArm.x = -model.leftArm.x;
        grip.xRot += pitch;
        grip.yRot += yaw * side + twist;
        grip.zRot += roll * side;
        support.yRot += twist;
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (player.getItemInHand(other).isEmpty()) {
            support.xRot += supportPitch;
            support.zRot += supportRoll * side;
        }
    }
}
