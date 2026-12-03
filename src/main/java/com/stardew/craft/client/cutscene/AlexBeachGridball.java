package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.command.JumpCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** Beach/20. The same leather ball follows Alex's palm, strikes the receiver, and bounces onto sand. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class AlexBeachGridball {
    private static final ModelResourceLocation BALL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "event/alex/gridball"));
    private static final double HIT = 42.0 / 3.0;
    private static final double BOUNCE = 87.0 / 3.0;
    private static EventActorEntity owner;
    private static Vec3 hand, release, contact, sand;
    private static int started;
    private static float tilt, heading;

    private AlexBeachGridball() {}

    public static void sample(EventActorEntity alex, NativeNpcPose pose, float yaw, float ground, double seconds, float partial) {
        if (alex != owner || release != null) return;
        var grip = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.3F, 11.3F, -1.45F));
        hand = alex.getPosition(partial).add(new Vec3(grip.x / 16, (grip.y + ground) / 16, grip.z / 16)
                .yRot((float) Math.toRadians(180 - yaw)));
        tilt = -23;
        heading = 180 - yaw;
        if (alex.getCustomAnimationName().equals("gridball_practice")) {
            double flight = Mth.clamp((seconds % 2.375 - .18) / .55, 0, 1);
            hand = hand.add(0, 2.5 * flight * (1 - flight), 0);
            tilt += (float)(360 * flight);
        }
    }

    public static final class Cue implements EventCommand {
        private final boolean launch;
        private boolean hit, done;
        private JumpCommand jump;
        public Cue(boolean launch) { this.launch = launch; }

        @Override public void start(EventPlayer story) {
            if (!(story.getActor("alex") instanceof EventActorEntity alex) || story.getActor("fake_player") == null) {
                owner = null; done = true; return;
            }
            if (!launch) {
                owner = alex; release = null; hand = null; done = true; return;
            }
            owner = alex;
            release = hand != null ? hand : alex.position().add(alex.getLookAngle().scale(.43)).add(0, 1.4, 0);
            var player = story.getActor("fake_player");
            var direction = player.position().subtract(alex.position()).multiply(1, 0, 1).normalize();
            contact = player.position().add(0, 1.32, 0).subtract(direction.scale(.22));
            sand = player.position().add(direction.scale(2.66)).add(0, .266, 0);
            started = story.presentationTick();
            sound(release, ModSounds.GRIDBALL_THROW.get());
        }

        @Override public void tick(EventPlayer story) {
            if (done) return;
            double age = story.presentationTick() - started;
            if (!hit && age >= HIT) {
                hit = true; sound(contact, ModSounds.FISH_SLAP.get());
                jump = new JumpCommand("fake_player", .42, false);
                jump.start(story);
            }
            if (jump != null && !jump.isComplete()) jump.tick(story);
            if (age >= HIT + BOUNCE) { sound(sand, ModSounds.SANDY_STEP.get()); done = true; }
        }
        @Override public boolean isComplete() { return done; }
    }

    private static boolean active(EventPlayer story) {
        return owner != null && story.isRunning() && story.getActor("alex") == owner;
    }
    private static void sound(Vec3 at, SoundEvent sound) {
        var level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1, 1, false);
    }
    public static float reachWeight(EventPlayerActorEntity player, float partial) {
        var story = EventPlayer.get();
        if (!active(story) || release == null || story.getActor("fake_player") != player) return 0;
        double age = story.presentationTick() - started + partial;
        float up = (float) Mth.clamp(age / 5, 0, 1);
        float hold = (float) Mth.clamp(1 - (age - HIT - 3) / 11, 0, 1);
        return up * hold;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story = EventPlayer.get();
        if (!active(story)) { owner = null; return; }
        double age = story.presentationTick() - started + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 at = hand; float spin = tilt, direction = heading, roll = 0;
        if (release != null) {
            boolean first = age < HIT;
            double t = Mth.clamp(first ? age / HIT : (age - HIT) / BOUNCE, 0, 1);
            at = (first ? release : contact).lerp(first ? contact : sand, t)
                    .add(0, (first ? 2.75625 : 11.82656) * t * (1 - t), 0);
            spin = first ? (float)(-45 + 37.8 * t) : (float)(-7.2 + 652.5 * t);
            direction = Mth.rotLerp((float)Mth.clamp(age / 3, 0, 1), heading, 0);
            // The original six 40 ms sprite frames roll the laces around the long axis.
            roll = (float)(Math.min(age, HIT + BOUNCE) * 75 % 360);
        }
        if (at == null) return;
        var mc = Minecraft.getInstance();
        var pos = at.subtract(event.getCamera().getPosition());
        var stack = event.getPoseStack();
        stack.pushPose(); stack.translate(pos.x, pos.y, pos.z);
        stack.mulPose(Axis.YP.rotationDegrees(direction)); stack.mulPose(Axis.ZP.rotationDegrees(spin));
        stack.mulPose(Axis.XP.rotationDegrees(roll));
        stack.scale(.61F,.61F,.61F); stack.translate(-.5,-.5,-.5);
        var buffers = mc.renderBuffers().bufferSource();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                Blocks.AIR.defaultBlockState(), mc.getModelManager().getModel(BALL), 1,1,1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY, RenderType.cutout());
        stack.popPose(); buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    @EventBusSubscriber(modid=StardewCraft.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) { event.register(BALL); }
    }
}
