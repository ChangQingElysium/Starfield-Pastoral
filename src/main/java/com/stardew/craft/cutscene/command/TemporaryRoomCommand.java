package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;

import java.io.IOException;
import java.util.ArrayList;

/** Places a private event set in the current client's loaded chunks. Cleanup restores only its own blocks. */
public record TemporaryRoomCommand(BlockPos origin, String room) implements EventCommand {
    @EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            for (String model : java.util.List.of("stadium_seat_blue", "stadium_seat_green", "tunnelers")) {
                event.register(new ModelResourceLocation(new ResourceLocation(
                        "stardewcraft", "event/shane_stadium/" + model), "standalone"));
            }
        }
    }

    @Override public void start(EventPlayer scene) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        try (var input = mc.getResourceManager().open(new ResourceLocation("stardewcraft", "cutscene_scenes/" + room + ".nbt"))) {
            var root = com.stardew.craft.port.PortNbtIo.readCompressed(input, new NbtAccounter(8 * 1024 * 1024));
            var palette = new ArrayList<BlockState>();
            var lookup = level.registryAccess().lookupOrThrow(Registries.BLOCK);
            for (var entry : root.getList("palette", Tag.TAG_COMPOUND)) {
                palette.add(NbtUtils.readBlockState(lookup, (net.minecraft.nbt.CompoundTag) entry));
            }
            for (var entry : root.getList("blocks", Tag.TAG_COMPOUND)) {
                var block = (net.minecraft.nbt.CompoundTag) entry;
                var pos = block.getList("pos", Tag.TAG_INT);
                var target = origin.offset(pos.getInt(0), pos.getInt(1), pos.getInt(2));
                if (TemporaryBlockCommand.placeInAir(level, target, palette.get(block.getInt("state")))
                        && block.contains("sign_line") && level.getBlockEntity(target) instanceof SignBlockEntity sign)
                    sign.setText(sign.getFrontText().setMessage(1, Component.literal(block.getString("sign_line"))), true);
            }
            for (var entry : root.getList("patrons", Tag.TAG_COMPOUND)) {
                var patron = (net.minecraft.nbt.CompoundTag) entry;
                var pos = patron.getList("pos", Tag.TAG_DOUBLE);
                com.stardew.craft.client.cutscene.StadiumSpectators.add(patron.getString("model"),
                        Vec3.atLowerCornerOf(origin).add(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)),
                        patron.getBoolean("synchronized_animation"));
            }
            for (var entry : root.getList("models", Tag.TAG_COMPOUND)) {
                var prop = (net.minecraft.nbt.CompoundTag) entry;
                var pos = prop.getList("pos", Tag.TAG_DOUBLE);
                var feet = Vec3.atLowerCornerOf(origin).add(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2));
                new SceneModelPropCommand(new ModelResourceLocation(new ResourceLocation(prop.getString("model")), "standalone"),
                        feet, 0, prop.getFloat("scale")).start(scene);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot load event scenery " + room, ex);
        }
    }
    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }
}
