package com.stardew.craft.client.tool;

import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.item.tool.StardewAxeItem;
import com.stardew.craft.item.tool.StardewPickaxeItem;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;

/** Right-hand grip travel (blocks) and wrist angles (degrees), relative to rest. */
public enum FarmToolMotion {
    AXE(AxeChop.INSTANCE),
    PICKAXE(PickStrike.INSTANCE),
    HOE(HoeStroke.INSTANCE),
    SCYTHE(ScytheSweep.INSTANCE);

    public record Pose(float x, float y, float z, float pitch, float yaw, float roll) {
        public static final Pose REST = new Pose(0, 0, 0, 0, 0, 0);

        public Pose toward(Pose other, float t) {
            return new Pose(Mth.lerp(t, x, other.x), Mth.lerp(t, y, other.y), Mth.lerp(t, z, other.z),
                    Mth.lerp(t, pitch, other.pitch), Mth.lerp(t, yaw, other.yaw), Mth.lerp(t, roll, other.roll));
        }
    }

    final MiningStroke stroke;
    FarmToolMotion(MiningStroke stroke) {
        this.stroke = stroke;
    }

    public static FarmToolMotion from(Item item) {
        if (item instanceof StardewAxeItem) return AXE;
        if (item instanceof StardewPickaxeItem) return PICKAXE;
        if (item instanceof HoeItem) return HOE;
        if (item instanceof ScytheItem) return SCYTHE;
        return null;
    }

    public static float hoeLift(float useTicks) {
        return Mth.clamp(useTicks / 13f, 0, 1);
    }

    public Pose raised(float lift) {
        if (this == HOE) return HoeStroke.raised(lift, 0).gripPose();
        if (this == SCYTHE) return stroke.at(lift * ScytheSweep.READY_TICK, true).gripPose();
        return Pose.REST;
    }

    public Pose sample(float progress) {
        return sampleRelease(progress, 0);
    }

    public Pose sampleRelease(float progress, float lift) {
        if (this == HOE) return HoeStroke.release(progress, lift, 0).gripPose();
        float start = this == SCYTHE ? lift * ScytheSweep.READY_TICK : 0;
        return stroke.at(Mth.lerp(progress, start, (float) stroke.duration), true).gripPose();
    }

    public static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
