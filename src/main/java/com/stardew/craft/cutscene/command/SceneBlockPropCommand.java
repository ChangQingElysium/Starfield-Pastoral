package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/** Show the project's block model at its physical support height, independent of the block grid. */
public record SceneBlockPropCommand(String id, String block, Vec3 origin, float scale) implements EventCommand {
    @Override public void start(EventPlayer player) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var state = net.minecraft.nbt.NbtUtils.writeBlockState(EventCommandFactory.sceneBlockState(block));
        var tag = new CompoundTag();
        tag.putString("id", "minecraft:block_display");
        tag.put("block_state", state);
        if (scale != 1) {
            var scaled = new com.mojang.math.Transformation(null, null, new org.joml.Vector3f(scale), null);
            tag.put("transformation", com.stardew.craft.port.PortDataResults.getOrThrow(com.mojang.math.Transformation.EXTENDED_CODEC
                    .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, scaled)));
        }
        var display = EntityType.loadEntityRecursive(tag, level, entity -> entity);
        if (display == null) throw new IllegalStateException("Cannot create scene prop " + id);
        display.setPos(origin);
        display.setId(-(id.hashCode() & Integer.MAX_VALUE) - 1);
        level.putNonPlayerEntity(display.getId(), display);
        player.registerActor(id, display);
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
