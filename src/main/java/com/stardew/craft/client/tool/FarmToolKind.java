package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.tool.MiningStroke.Frame;
import com.stardew.craft.client.tool.FarmToolCarry.Motion;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.PanItem;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.item.tool.StardewAxeItem;
import com.stardew.craft.item.tool.StardewPickaxeItem;
import com.stardew.craft.item.tool.WateringCanItem;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

enum FarmToolKind {
    AXE(AxeHandPose.DRAW_TICKS, AxeHandPose.CUT_TICKS, AxeHandPose.RECOVER_TICKS),
    PICKAXE(PickHandPose.DRAW_TICKS, PickHandPose.STRIKE_TICKS, PickHandPose.RECOVER_TICKS),
    HOE(7, 0, 0),
    SCYTHE(6, 0, 0),
    WATERING_CAN(8, 0, 0),
    PAN(7, 0, 0);

    // Tools exchange stacks only after they clear the bottom edge.
    static final int PUT_AWAY_TICKS = 3;
    final int drawTicks, strikeTicks, recoverTicks;

    FarmToolKind(int drawTicks, int strikeTicks, int recoverTicks) {
        this.drawTicks = drawTicks;
        this.strikeTicks = strikeTicks;
        this.recoverTicks = recoverTicks;
    }

    static FarmToolKind from(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof StardewAxeItem) return AXE;
        if (item instanceof StardewPickaxeItem) return PICKAXE;
        if (item instanceof HoeItem) return HOE;
        if (item instanceof ScytheItem) return SCYTHE;
        if (item instanceof WateringCanItem) return WATERING_CAN;
        if (item instanceof PanItem) return PAN;
        return null;
    }

    boolean mines() {
        return this == AXE || this == PICKAXE;
    }

    boolean matches(BlockState state) {
        return this == AXE ? state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE)
                : state.is(BlockTags.MINEABLE_WITH_PICKAXE);
    }

    void place(PoseStack pose, int side) {
        switch (this) {
            case AXE -> AxeHandPose.place(pose, side);
            case PICKAXE -> PickHandPose.place(pose, side);
            default -> FieldToolHandPose.place(this, pose, side);
        }
    }

    Frame stowed() {
        return switch (this) {
            case AXE -> AxeHandPose.STOWED;
            case PICKAXE -> PickHandPose.STOWED;
            default -> FieldToolHandPose.stowed(this);
        };
    }

    Frame draw(float t, Frame from, Frame held, boolean reverse) {
        return switch (this) {
            case AXE -> AxeHandPose.draw(t, from, held, reverse);
            case PICKAXE -> PickHandPose.draw(t, from, held, reverse);
            default -> FieldToolHandPose.draw(this, t, from, held, reverse);
        };
    }

    Frame stow(float t, Frame from) {
        return switch (this) {
            case AXE -> AxeHandPose.stow(t, from);
            case PICKAXE -> PickHandPose.stow(t, from);
            default -> FieldToolHandPose.stow(this, t, from);
        };
    }

    Frame strike(float t, Frame from, Motion motion, boolean repeat, Frame held) {
        return this == AXE ? AxeHandPose.cut(t, from, motion, repeat, held)
                : PickHandPose.strike(t, from, motion, repeat, held);
    }

    Frame recover(float t, Frame from, Frame held) {
        return this == AXE ? AxeHandPose.recover(t, from, held) : PickHandPose.recover(t, from, held);
    }
}
