package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.client.monsternative.NativeBatRenderer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineBatEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import java.util.ArrayList;
import java.util.List;

/** Mine/901756. Both streams emerge from the real down-ladder at source tile (23,9). */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public record AbigailMineBats(boolean swarm) implements EventCommand {
    private record Flight(float delay, float dx, float speed, float period, float amplitude, boolean calls) {}
    private static final List<Flight> flights = new ArrayList<>();
    private static int start;
    private static float heardUntil;
    private static MineBatEntity renderSubject;

    public static void clear() {
        flights.clear();
        renderSubject = null;
    }

    @Override public void start(EventPlayer player) {
        clear();
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        renderSubject = ModEntities.BAT.get().create(mc.level);
        start = player.presentationTick();
        heardUntil = -1;
        if (!swarm) {
            flights.add(new Flight(0, 0, 8, 40, 2, false));
            return;
        }
        var random = RandomSource.create();
        for (int i = 0; i < 100; i++) {
            flights.add(new Flight(i * .6F, random.nextInt(5) - 2, 5 + random.nextInt(4),
                    30 + random.nextFloat() * 20, 1 + random.nextFloat() * 2,
                    i % 10 == 0 || random.nextFloat() < .1F));
            flights.add(new Flight(.2F + i * .6F, random.nextInt(9) - 4, 5 + random.nextInt(4), 40, 0, false));
        }
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (renderSubject == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level != renderSubject.level() || !EventPlayer.get().isRunning()) { clear(); return; }
        float time = EventPlayer.get().presentationTick() - start + event.getPartialTick();
        if (time > com.stardew.craft.port.PortJava.getLast(flights).delay + 42) { clear(); return; }
        if (!(mc.getEntityRenderDispatcher().getRenderer(renderSubject) instanceof NativeBatRenderer renderer)) return;
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(mc.level, new BlockPos(5, 67, -3));
        for (var flight : flights) {
            float age = time - flight.delay;
            if (age < 0 || age > 42) continue;
            if (flight.calls && heardUntil < flight.delay) {
                mc.level.playLocalSound(5.5, 66.6, -2.5, ModSounds.BAT_SCREECH.get(), SoundSource.AMBIENT, .46F, 1, false);
            }
            // Source motion is pixels per 60 Hz frame, with a 64-pixel tile. The
            // vertical screen travel becomes a climb out of the shaft and a flight up the passage.
            float phase = age * Mth.TWO_PI / flight.period;
            double x = 5.5 + age * flight.dx * 3 / 64 + flight.amplitude * Mth.sin(phase);
            double travel = age * flight.speed * 3 / 64;
            double y = 66.05 + Math.min(2.9, .67 * travel);
            double z = -2.5 - .83 * travel;
            pose.pushPose();
            pose.translate(x - camera.x, y - camera.y, z - camera.z);
            double sideSpeed = flight.dx * 3 / 64 + flight.amplitude * Mth.TWO_PI / flight.period * Mth.cos(phase);
            pose.mulPose(Axis.YP.rotationDegrees((float)-Math.toDegrees(Math.atan2(sideSpeed, .83 * flight.speed * 3 / 64))));
            pose.scale(.0375F, .0375F, .0375F);
            renderer.drawFlying(age / 20.0, pose, buffers, light);
            pose.popPose();
        }
        heardUntil = time;
    }
}
