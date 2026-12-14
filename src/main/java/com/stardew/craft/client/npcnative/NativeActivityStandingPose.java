package com.stardew.craft.client.npcnative;

/** Keep a supported activity's approach transform while blending its standing body pose. */
public final class NativeActivityStandingPose {
    private NativeActivityStandingPose() {}

    /** Supported held poses blend throughout their transition; other clips ease at the standing end. */
    public static double standingWeight(double elapsed, double duration, boolean exiting, boolean heldFurniturePose) {
        double window = heldFurniturePose ? duration : Math.min(duration, .2);
        double progress = com.stardew.craft.port.PortJava.clamp(exiting ? (elapsed - duration + window) / window : elapsed / window, 0, 1);
        double eased = progress * progress * progress * (10 + progress * (-15 + 6 * progress));
        return exiting ? eased : 1 - eased;
    }

    /** SamHouse's south-facing sink_4 has a 9 x 9 opening half a pixel off centre.
     * Keep the water fixed to the basin while the actor blends on and off the step. */
    public static void alignDishwater(NativeNpcPose pose, double weight, double x, double y, double z) {
        if (!pose.hasBone("rinse_surface")) return;
        // Authored water spans x [-5.9, 5.9], z [-20.7, -11] around a pivot at (0,20,-14).
        double depth = 9 * weight / 9.7;
        pose.setScale("rinse_surface", 9 * weight / 11.8, weight, depth);
        pose.addPosition("rinse_surface", x + .5, y - 20 + .44 * weight, z + .5 + 14 + 1.85 * depth);

        // The old nine-pixel stool placed the plate and both splash tracks above the new tap.
        pose.setScale("wash_step", weight, weight * 4 / 9, weight);
        pose.addPosition("body_support", 0, -5 * weight, 0);
        pose.addPosition("rinse_left", 0, -5, 0);
        pose.addPosition("rinse_right", 0, -5, 0);
    }

    /** Carry the authored approach arc from the actual bedside to its original resting pose. */
    static void alignBedside(NativeNpcPose pose, NativeNpcModel model, NativeNpcModel.Clip clip,
                             double time, boolean exiting, double x, double y, double z, float yaw) {
        NativeNpcModel.Track position = null, rotation = null;
        for (var track : clip.tracks()) {
            if (!model.bones().get(track.bone()).name().equals("root")) continue;
            if (track.channel().equals("position")) position = track;
            if (track.channel().equals("rotation")) rotation = track;
        }
        if (position == null) return;
        var first = com.stardew.craft.port.PortJava.getFirst(position.keys()).after();
        var last = com.stardew.craft.port.PortJava.getLast(position.keys()).after();
        var standing = exiting ? last : first;
        var resting = exiting ? first : last;
        double span = standing[0] - resting[0];
        if (Math.abs(span) < .001) return;
        float[] current = new float[3];
        NativeNpcPose.sample(position, time, current);
        double weight = com.stardew.craft.port.PortJava.clamp((current[0] - resting[0]) / span, 0, 1);
        pose.addPosition("root", (x-standing[0])*weight, (y-standing[1])*weight, (z-standing[2])*weight);
        if (rotation != null) {
            var angle = exiting ? com.stardew.craft.port.PortJava.getLast(rotation.keys()).after() : com.stardew.craft.port.PortJava.getFirst(rotation.keys()).after();
            pose.addRotation("root", 0, net.minecraft.util.Mth.wrapDegrees(yaw-angle[1])*weight, 0);
        }
    }

    public static void blend(NativeNpcPose pose,NativeNpcPose reference,NativeNpcModel model,
                             String idle,double idleTime,String entry,boolean supported,double weight) {
        if(weight<=0)return;
        if(!supported){pose.blend(idle,idleTime,weight);return;}
        reference.reset();reference.apply(idle,idleTime);
        if(supported) {
            var clip=model.clips().get(entry);
            if(clip!=null)for(var track:clip.tracks()) {
                if(!model.bones().get(track.bone()).name().equals("root"))continue;
                float[] value=new float[3];NativeNpcPose.sample(track,0,value);
                if(track.channel().equals("position"))reference.addPosition("root",value[0],value[1],value[2]);
                else if(track.channel().equals("rotation"))reference.addRotation("root",value[0],value[1],value[2]);
            }
        }
        pose.blendFrom(reference,weight);
    }
}
