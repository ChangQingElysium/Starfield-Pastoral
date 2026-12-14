package com.stardew.craft.client.tool;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** The visible tool and its pose advance together, once per client tick. */
public final class FarmToolCarry {
    public interface DisplayedHands {
        ItemStack stardewcraft$displayedStack(InteractionHand hand);
        float stardewcraft$mainHandHeight(float partial);
    }

    enum Motion { MINE, ATTACK, MISS, TOUCH }

    private enum Phase { HOLD, DRAW, PUT_AWAY, STRIKE, RECOVER }

    public record Hands(ItemStack main, ItemStack off) {}

    private static final FarmToolCarry MAIN = new FarmToolCarry();
    private static final FarmToolCarry OFF = new FarmToolCarry();
    private static final ToolHandTravel TRAVEL = new ToolHandTravel();
    private static WeakReference<LocalPlayer> owner = new WeakReference<>(null);
    private static int clock;

    private ItemStack visible = ItemStack.EMPTY;
    private Phase phase = Phase.HOLD;
    private Motion gesture = Motion.MINE;
    private Motion queued;
    private MiningStroke.Frame origin = MiningStroke.REST;
    private FieldToolHandPose.Action action = FieldToolHandPose.Action.REST;
    private float originTip;
    private int since;
    private boolean followingCut;
    private boolean reversing;

    static FarmToolCarry hand(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? MAIN : OFF;
    }

    public static boolean manages(ItemStack stack) {
        return FarmToolKind.from(stack) != null;
    }

    static boolean isDisplayed(Minecraft client, InteractionHand hand) {
        var shown = displayed(client, hand);
        return shown != null && manages(shown);
    }

    public static ItemStack displayed(Minecraft client, InteractionHand hand) {
        var hands = rendererHands(client);
        return hands == null ? null : hands.stardewcraft$displayedStack(hand);
    }

    public static float mainHandHeight(Minecraft client, float partial) {
        var hands = rendererHands(client);
        return hands == null ? 1 : hands.stardewcraft$mainHandHeight(partial);
    }

    private static DisplayedHands rendererHands(Minecraft client) {
        return client.gameRenderer != null && client.gameRenderer.itemInHandRenderer instanceof DisplayedHands hands
                ? hands : null;
    }

    public static FarmToolMotion.Pose rodCarry(int side, float partial) {
        return TRAVEL.carry(FarmToolKind.PICKAXE, side, partial).gripPose();
    }

    public static void swing(LocalPlayer player, InteractionHand hand) {
        var kind = FarmToolKind.from(player.getItemInHand(hand));
        if (owner.get() != player || kind == null || !kind.mines()) return;
        var mc = Minecraft.getInstance();
        var hit = mc.hitResult;
        FarmToolCarry carry = hand(hand);
        if (kind == FarmToolKind.AXE && mc.options.keyUse.isDown() && !mc.options.keyAttack.isDown() && hit != null
                && hit.getType() == HitResult.Type.BLOCK) {
            carry.queued = Motion.TOUCH;
        } else if (hit instanceof BlockHitResult block && workingTarget(kind, player, block)) {
            carry.queued = Motion.MINE;
        } else {
            carry.queued = hit != null && hit.getType() == HitResult.Type.ENTITY
                    ? Motion.ATTACK : Motion.MISS;
        }
    }

    private static boolean workingTarget(FarmToolKind kind, LocalPlayer player, BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        var state = player.level().getBlockState(hit.getBlockPos());
        return kind.matches(state);
    }

    private static void tick(LocalPlayer player) {
        if (owner.get() != player) {
            owner = new WeakReference<>(player);
            MAIN.reset();
            OFF.reset();
            TRAVEL.reset(player);
            clock = 0;
        }
        if (player != null) TRAVEL.tick(player);
        clock++;
    }

    public static Hands updateDisplayed(LocalPlayer player, ItemStack vanillaMain, ItemStack vanillaOff) {
        tick(player);
        var mc = Minecraft.getInstance();
        if (player == null || player.isHandsBusy() || player.isSpectator()
                || mc.getCameraEntity() != player || !mc.options.getCameraType().isFirstPerson()) {
            MAIN.reset();
            OFF.reset();
            return new Hands(vanillaMain, vanillaOff);
        }
        var wantedMain = player.getMainHandItem();
        var wantedOff = player.getOffhandItem();
        var kind = FarmToolKind.from(wantedMain);
        boolean digging = kind != null && kind.mines() && mc.screen == null && mc.options.keyAttack.isDown()
                && mc.gameMode != null && mc.gameMode.isDestroying()
                && mc.hitResult instanceof BlockHitResult hit && workingTarget(kind, player, hit);
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        var shown = exchange(MAIN, OFF, vanillaMain, vanillaOff, wantedMain, wantedOff, digging, side, clock, TRAVEL);
        MAIN.sampleAction(player, InteractionHand.MAIN_HAND, wantedMain);
        OFF.sampleAction(player, InteractionHand.OFF_HAND, wantedOff);
        return shown;
    }

    static Hands exchange(FarmToolCarry main, FarmToolCarry off, ItemStack vanillaMain, ItemStack vanillaOff,
            ItemStack wantedMain, ItemStack wantedOff, boolean digging, int side, int tick, ToolHandTravel travel) {
        boolean crossed = !ItemStack.isSameItem(wantedMain, wantedOff)
                && ItemStack.isSameItem(main.visible, wantedOff) && ItemStack.isSameItem(off.visible, wantedMain);
        // Stack ownership changes on the same tick for both hands. The ordinary item
        // follows its native lowering path. Two animated tools can both lower independently.
        boolean incomingMain = crossed && manages(wantedMain) && !manages(main.visible);
        boolean incomingOff = crossed && manages(wantedOff) && !manages(off.visible);
        boolean bothAnimated = crossed && manages(main.visible) && manages(off.visible);
        boolean mainReady = main.readyToExchange(tick);
        boolean offReady = off.readyToExchange(tick);
        boolean waitMain = !offReady && (incomingMain || bothAnimated && mainReady);
        boolean waitOff = !mainReady && (incomingOff || bothAnimated && offReady);
        var mainVisual = waitMain ? main.visible
                : main.advance(incomingMain ? wantedMain : vanillaMain, wantedMain, digging, side, tick, travel);
        var offVisual = waitOff ? off.visible
                : off.advance(incomingOff ? wantedOff : vanillaOff, wantedOff, false, -side, tick, travel);
        return new Hands(mainVisual, offVisual);
    }

    private boolean readyToExchange(int tick) {
        return phase == Phase.PUT_AWAY && tick - since >= FarmToolKind.PUT_AWAY_TICKS;
    }

    ItemStack advance(ItemStack vanilla, ItemStack requested, boolean digging, int side, int tick, ToolHandTravel motion) {
        var kind = FarmToolKind.from(visible);
        boolean sameTool = ItemStack.isSameItem(visible, requested);
        if (kind != null && !sameTool) {
            if (phase != Phase.PUT_AWAY) {
                var leaving = view(tick, side, motion, action);
                begin(Phase.PUT_AWAY, leaving.frame(), tick);
                originTip = leaving.tip();
            }
            queued = null;
            // Keep the retiring stack attached through the authored low pose. The next item
            // is the last actual selection, even when the wheel crosses several slots.
            if (tick - since < FarmToolKind.PUT_AWAY_TICKS) return visible;
            visible = requested;
            action = FieldToolHandPose.Action.REST;
            originTip = 0;
            var next = FarmToolKind.from(visible);
            begin(next == null ? Phase.HOLD : Phase.DRAW, next == null ? MiningStroke.REST : next.stowed(), tick);
            reversing = false;
            return visible;
        }
        if (kind == null) {
            visible = vanilla;
            kind = FarmToolKind.from(vanilla);
            if (kind != null) {
                action = FieldToolHandPose.Action.REST;
                originTip = 0;
                begin(Phase.DRAW, kind.stowed(), tick);
                reversing = false;
            } else {
                if (!manages(requested)) queued = null;
                return vanilla;
            }
        } else {
            visible = requested; // Update glint and components in place.
            if (phase == Phase.PUT_AWAY) {
                var leaving = view(tick, side, motion, action);
                begin(Phase.DRAW, leaving.frame(), tick);
                originTip = leaving.tip();
                reversing = true;
            }
        }

        int elapsed = tick - since;
        switch (phase) {
            case STRIKE -> {
                // A repeated lift can be interrupted before the blade is committed.
                if (followingCut && !digging && elapsed < 3 && (queued == null || queued == Motion.MINE)) {
                    begin(Phase.RECOVER, pose(tick, side, motion), tick);
                    queued = null;
                } else if (elapsed >= kind.strikeTicks) {
                    var atEnd = pose(tick, side, motion);
                    if (digging && gesture == Motion.MINE && queued != Motion.TOUCH) {
                        begin(Phase.STRIKE, atEnd, tick);
                        followingCut = true;
                    } else if (queued == Motion.ATTACK || queued == Motion.TOUCH) {
                        startStrike(queued, atEnd, tick);
                    } else {
                        begin(Phase.RECOVER, atEnd, tick);
                    }
                    queued = null;
                }
            }
            case DRAW, HOLD, RECOVER -> {
                if (queued != null || digging && ItemStack.isSameItem(visible, requested)) {
                    startStrike(queued != null ? queued : Motion.MINE, pose(tick, side, motion), tick);
                    queued = null;
                } else if ((phase == Phase.DRAW && elapsed >= kind.drawTicks)
                        || (phase == Phase.RECOVER && elapsed >= kind.recoverTicks)) {
                    begin(Phase.HOLD, MiningStroke.REST, tick);
                }
            }
            case PUT_AWAY -> { }
        }
        return visible;
    }

    MiningStroke.Frame pose(float now, int side, ToolHandTravel travel) {
        return view(now, side, travel, action).frame();
    }

    private FieldToolHandPose.Action view(float now, int side, ToolHandTravel travel, FieldToolHandPose.Action sampled) {
        float t = Math.max(0, now - since);
        var kind = FarmToolKind.from(visible);
        if (kind == null) return FieldToolHandPose.Action.REST;
        var held = travel.carry(kind, side, Mth.frac(now));
        if (!kind.mines()) held = sampled.withCarry(held);
        var frame = switch (phase) {
            case HOLD -> held;
            case DRAW -> kind.draw(t, origin, held, reversing);
            case PUT_AWAY -> kind.stow(t, origin);
            case STRIKE -> kind.strike(t, origin, gesture, followingCut, held);
            case RECOVER -> kind.recover(t, origin, held);
        };
        float tip = switch (phase) {
            case HOLD, STRIKE, RECOVER -> sampled.tip();
            case DRAW -> Mth.lerp(FarmToolMotion.smooth(t / (reversing ? 4f : kind.drawTicks)), originTip, sampled.tip());
            case PUT_AWAY -> originTip * (1 - FarmToolMotion.smooth(t / FarmToolKind.PUT_AWAY_TICKS));
        };
        return new FieldToolHandPose.Action(frame, tip, sampled.encumbrance());
    }

    private void sampleAction(LocalPlayer player, InteractionHand hand, ItemStack requested) {
        if (phase != Phase.PUT_AWAY && ItemStack.isSameItem(visible, requested)) {
            action = FieldToolHandPose.sample(player, hand, visible, 0);
        }
    }

    FieldToolHandPose.Action render(LocalPlayer player, InteractionHand hand, ItemStack stack, float partial, int side) {
        var sampled = phase != Phase.PUT_AWAY && ItemStack.isSameItem(stack, player.getItemInHand(hand))
                ? FieldToolHandPose.sample(player, hand, stack, partial) : action;
        return view(clock + partial, side, TRAVEL, sampled);
    }

    private void startStrike(Motion kind, MiningStroke.Frame start, int tick) {
        gesture = kind;
        followingCut = false;
        begin(Phase.STRIKE, start, tick);
    }

    private void begin(Phase next, MiningStroke.Frame start, int tick) {
        phase = next;
        since = tick;
        origin = start;
    }

    private void reset() {
        visible = ItemStack.EMPTY;
        phase = Phase.HOLD;
        queued = null;
        action = FieldToolHandPose.Action.REST;
        originTip = 0;
        origin = MiningStroke.REST;
        followingCut = reversing = false;
        since = 0;
    }
}
