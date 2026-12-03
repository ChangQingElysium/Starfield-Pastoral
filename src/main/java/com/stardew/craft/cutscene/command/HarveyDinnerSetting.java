package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Event-owned displays let a private dinner use the resident's house without replacing any furniture. */
public final class HarveyDinnerSetting implements EventCommand {
    private final String phase;
    private FaceActorCommand turn;

    public HarveyDinnerSetting(String phase) {
        this.phase = phase;
    }

    @Override public void start(EventPlayer scene) {
        var stove = CutsceneAnchorRegistry.get("cook_stove");
        var pan = CutsceneAnchorRegistry.get("cook_pan");
        if (stove == null || pan == null) return;
        if ("kitchen".equals(phase)) {
            var front = stove.subtract(pan).multiply(1,0,1).normalize();
            var side = new Vec3(-front.z,0,front.x);
            var surface = potBase(stove,pan);
            var level = net.minecraft.client.Minecraft.getInstance().level;
            var cell = net.minecraft.core.BlockPos.containing(pan.add(0,-1.12,0));
            if (level != null && level.getBlockState(cell).isAir()) {
                var facing = Direction.getNearest(-front.x,0,-front.z);
                prop(scene,"range","stardewcraft:cooking_pot[part=main,facing="+facing.getName()+"]",net.minecraft.world.phys.Vec3.atBottomCenterOf(cell),1);
            }
            var pot = new net.minecraft.client.resources.model.ModelResourceLocation(
                    new net.minecraft.resources.ResourceLocation("stardewcraft:event/gus/pot"), "standalone");
            new SceneModelPropCommand(java.util.List.of(pot),1,surface,0,.88F,"harvey_pasta_pot",0xffffff).start(scene);
            var counter = pan.add(side).add(0,-.12,0);
            ingredient(scene,"oil","truffle_oil",counter.add(side.scale(.22)).add(0,.20,0),front,.4F);
            ingredient(scene,"flour","wheat_flour",counter.subtract(side.scale(.22)).add(0,.22,0),front,.48F);
            return;
        }
        if ("flame".equals(phase)) {
            var front = stove.subtract(pan).multiply(1,0,1).normalize();
            prop(scene,"flame","minecraft:fire",pan.add(front.scale(.14)).add(0,-.09,0),.38F);
            return;
        }
        if ("face_stove".equals(phase) || "face_counter".equals(phase)) {
            var cook = scene.getActor("harvey");
            if (cook == null) return;
            var direction = "face_stove".equals(phase) ? potBase(stove,pan).subtract(cook.position()) : pan.subtract(stove);
            turn = new FaceActorCommand("harvey",(float)Math.toDegrees(Math.atan2(-direction.x,direction.z)),null,false);
            turn.start(scene);
            return;
        }
        for (String id : java.util.List.of("oil","flour","flame","range")) scene.removeActor("harvey_dinner_"+id);
        new SceneModelPropCommand.Remove("harvey_pasta_pot").start(scene);
        var table = CutsceneAnchorRegistry.get("dinner_table");
        var farmer = CutsceneAnchorRegistry.get("dinner_farmer");
        var spouse = CutsceneAnchorRegistry.get("dinner_harvey");
        if (table == null || farmer == null || spouse == null) return;
        var along = spouse.subtract(farmer).normalize();
        var across = new Vec3(-along.z,0,along.x);
        var facing = Direction.getNearest(along.x,0,along.z);
        prop(scene,"table","stardewcraft:oak_table",table,1);
        prop(scene,"cloth","minecraft:red_carpet",table.add(0,1,0),1);
        prop(scene,"chair_farmer","stardewcraft:dining_chair_wood[facing="+facing.getName()+"]",farmer,1);
        prop(scene,"chair_harvey","stardewcraft:dining_chair_wood[facing="+facing.getOpposite().getName()+"]",spouse,1);
        var top = table.add(0,1.0625,0);
        prop(scene,"pasta_farmer","stardewcraft:placed_food_spaghetti",top.subtract(along.scale(.278)),.46F);
        prop(scene,"pasta_harvey","stardewcraft:placed_food_spaghetti",top.add(along.scale(.278)),.46F);
        prop(scene,"candle","minecraft:red_candle[candles=2,lit=true]",top.add(across.scale(.28)),.8F);
    }

    private static Vec3 potBase(Vec3 stove, Vec3 pan) {
        return pan.add(stove.subtract(pan).multiply(1,0,1).normalize().scale(.14)).add(0,11.5/16-1.12,0);
    }

    /** Sauce height and free opening measured on the rendered Gus pot at its dinner scale. */
    public static Vec3 stirTarget(double seconds) {
        var stove = CutsceneAnchorRegistry.get("cook_stove");
        var pan = CutsceneAnchorRegistry.get("cook_pan");
        if (stove == null || pan == null) return null;
        double angle = seconds * (2 * Math.PI / .86);
        return potBase(stove,pan).add(.092 * Math.cos(angle), .88 * 6.06 / 16, .083 * Math.sin(angle));
    }

    private static void ingredient(EventPlayer scene, String id, String item, Vec3 center, Vec3 front, float scale) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return;
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id","minecraft:item_display");
        var stack = new net.minecraft.nbt.CompoundTag();
        stack.putString("id","stardewcraft:"+item);
        stack.putInt("count",1);
        tag.put("item",stack);
        var rotation = new org.joml.Quaternionf().rotationY((float)Math.atan2(front.x,front.z));
        var transform = new com.mojang.math.Transformation(null,rotation,new org.joml.Vector3f(scale),null);
        tag.put("transformation",com.stardew.craft.port.PortDataResults.getOrThrow(com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,transform)));
        var display = net.minecraft.world.entity.EntityType.loadEntityRecursive(tag,level,e -> e);
        if (display == null) throw new IllegalStateException("Missing dinner ingredient "+item);
        String name = "harvey_dinner_"+id;
        display.setPos(center);
        display.setId(-(name.hashCode() & Integer.MAX_VALUE)-1);
        level.putNonPlayerEntity(display.getId(), display);
        scene.registerActor(name,display);
    }

    private static void prop(EventPlayer scene, String id, String state, Vec3 feet, float scale) {
        new SceneBlockPropCommand("harvey_dinner_"+id,state,feet.add(-scale*.5,0,-scale*.5),scale).start(scene);
    }

    @Override public void tick(EventPlayer scene) {
        if (turn != null) turn.tick(scene);
    }
    @Override public boolean isComplete() { return turn == null || turn.isComplete(); }
}
