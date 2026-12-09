package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.glow.FemurHitBurst;
import com.stardew.craft.item.weapon.IStardewWeapon;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * First-person femur: our own forearm and the bone resting on the shoulder. Clicks alternate a
 * smash from the upper right and a backswing from the lower left, each a thick fan of bone light.
 * Holding use charges the slam: the bone is pulled back to the right and lights up in three tiers;
 * the server fires the moment the charge is full, so the clip runs straight into the 120 degree
 * sweep, presses low at the left front and returns. Letting go early drops the bone back to the
 * shoulder. Like the other sample weapons it only changes what is shown.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class FemurHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/femur.json");
    private static final float EQUIP_MS = 220, CANCEL_MS = 250;
    public static final String SLAM = "femur_slam";

    @Nullable private static BladeMotion motion;

    @Nullable
    static BladeMotion motion() {
        return motion;
    }
    private static ModelPart wideArms, slimArms;
    private static final List<Swing> SWINGS = new ArrayList<>();
    private static int combo = -1;
    private static double lastStart = Double.NEGATIVE_INFINITY;
    private static double heldSince = -1;
    private static double worldFov = 70, handFov = 70;

    private FemurHands() {}

    @EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    @SuppressWarnings("removal")
    public static final class Setup {
        private Setup() {}

        @SubscribeEvent
        public static void bake(EntityRenderersEvent.AddLayers event) {
            wideArms = event.getEntityModels().bakeLayer(ModelLayers.PLAYER);
            slimArms = event.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM);
        }

        @SubscribeEvent
        public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) FemurHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the femur keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isFemur(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "femur".equals(weapon.getWeaponId());
    }

    /** True while this handler draws the first-person hand, so the player's own hits go there too. */
    public static boolean drawsHand() {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        return player != null && motion != null && mc.options.getCameraType().isFirstPerson()
                && mc.getCameraEntity() == player && !player.isScoping() && !mc.options.hideGui
                && !player.isSleeping() && !player.isSpectator()
                && isFemur(player.getMainHandItem());
    }

    /** What the newest swing is doing when a hit of the local player is confirmed. */
    public record Contact(float delay, Vector2f screen) {}

    /**
     * A hit by the local player was confirmed: holds the blow that landed it and says how long
     * until the bone gets there and how the blow crossed the screen.
     */
    @Nullable
    public static Contact contact(boolean slam, boolean critical) {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return null;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        if (swing.cancelAt >= 0 || slam != SLAM.equals(swing.clip.name())) return null;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        float t = swing.time(now);
        BladeMotion.Clip clip = swing.clip;
        Vector2f screen = swing.trail == null ? new Vector2f(-0.8f, -0.6f) : swing.trail.screenDirection();
        if (t > clip.cutEnd() + 200) return null;
        // The confirmation usually trails the bone; one that beats it waits for the contact frame.
        if (!swing.stopped && clip.hitStop() > 0) {
            swing.stopped = true;
            swing.freeze(now + Math.max(0, clip.contact() - t), critical ? clip.critHitStop() : clip.hitStop());
        }
        return new Contact(Math.max(0, clip.contact() - t), screen);
    }

    /**
     * When the local player's slam began its sweep, in ms on the level clock, for the ground it
     * leaves; {@code now} when no slam of ours is under way.
     */
    public static double sweepStart(double now) {
        if (motion == null || SWINGS.isEmpty()) return now;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        if (swing.cancelAt >= 0 || !SLAM.equals(swing.clip.name())) return now;
        double at = now - (swing.time(now) - swing.clip.cutStart());
        return at < now - 200 || at > now + 150 ? now : at;
    }

    /**
     * The slam animation of the local player arrived. A slam we have been charging carries on;
     * otherwise, the charge went unseen, so the clip starts at full charge.
     */
    public static void skill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (!SLAM.equals(skillId) || m == null || mc.level == null || player == null
                || !isFemur(player.getMainHandItem())) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        if (last != null && last.cancelAt < 0 && SLAM.equals(last.clip.name()) && last.time(now) < last.clip.length()) return;
        BladeMotion.Clip clip = m.skill(SLAM);
        if (clip == null) return;
        add(mc, player, new Swing(clip, now - FemurCharge.CHARGE, pose(now), FemurCharge.CHARGE));
        combo = -1;
        lastStart = Double.NEGATIVE_INFINITY;
    }

    /** The local player's slam clip time while it charges or sweeps, or -1. */
    public static float slamTime(double now) {
        if (motion == null || SWINGS.isEmpty()) return -1;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        return swing.cancelAt >= 0 || !SLAM.equals(swing.clip.name()) ? -1 : swing.time(now);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) worldFov = event.getFOV();
        else handFov = event.getFOV();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || motion == null) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        double now = mc.level.getGameTime() * 50.0;
        Iterator<Swing> it = SWINGS.iterator();
        while (it.hasNext()) {
            Swing swing = it.next();
            if (swing.finished(now) && (swing != SWINGS.get(SWINGS.size() - 1) || swing.time(now) > swing.clip.length() + 1000)) {
                swing.close();
                it.remove();
            }
        }
        if (!isFemur(player.getMainHandItem())) return;
        BladeMotion m = motion;
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        boolean slamming = last != null && last.cancelAt < 0 && SLAM.equals(last.clip.name());
        boolean charging = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        if (charging) {
            // The charge clock is the item use; a new hold starts the clip from its first frame.
            double start = (mc.level.getGameTime() - player.getTicksUsingItem()) * 50.0;
            BladeMotion.Clip clip = m.skill(SLAM);
            if (clip != null && (!slamming || Math.abs(last.start - start) > 120)) {
                add(mc, player, new Swing(clip, start, pose(now), 0));
            }
            return;
        }
        // Let go before the charge filled: no slam, the bone drops back to the shoulder.
        if (slamming && last.time(now) < FemurCharge.CHARGE - 50) {
            last.cancel(now);
            return;
        }
        if (WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        if (slamming && last.time(now) < last.clip.length() - 250) return;
        // swing() resets swingTime to -1; the player tick that follows brings it to 0.
        if (player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND) {
            combo = now - lastStart < m.comboResetMs ? (combo + 1) % m.clips.size() : 0;
            lastStart = now;
            add(mc, player, new Swing(m.clips.get(combo), now, pose(now), 0));
        }
    }

    private static void add(Minecraft mc, LocalPlayer player, Swing swing) {
        BladeMotion m = motion;
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
            var model = mc.getItemRenderer().getModel(player.getMainHandItem(), player.level(), player, 0);
            BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon(), m.grip);
            boolean mirror = player.getMainArm() == HumanoidArm.LEFT;
            swing.trail = MultiTrail.single(swing.clip, tc -> BladeRig.item(m, swing.pose(m, tc), anchors), anchors, mirror);
        }
        SWINGS.add(swing);
        while (SWINGS.size() > 5) SWINGS.remove(0).close();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void draw(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        BladeMotion m = motion;
        if (player == null || mc.level == null || m == null || mc.getCameraEntity() != player || player.isScoping()) return;
        ItemStack stack = event.getItemStack();
        if (!isFemur(stack)) {
            heldSince = -1;
            return;
        }
        event.setCanceled(true);

        double now = now(event.getPartialTick());
        if (heldSince < 0) heldSince = now;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        var model = mc.getItemRenderer().getModel(stack, player.level(), player, player.getId());
        BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon(), m.grip);
        BladeMotion.Pose pose = pose(now);
        Matrix4f arm = BladeRig.arm(m, pose);
        Matrix4f item = BladeRig.item(m, pose, anchors);
        if (left) {
            arm = BladeRig.mirrored(arm);
            item = BladeRig.mirrored(item);
        }

        PoseStack stackPose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float lift = -0.6f * (1 - equip((float) (now - heldSince)));
        boolean effects = Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        // Back to front: the trails, the hits, then arm and bone with the charge over it.
        stackPose.pushPose();
        stackPose.translate(0, lift, 0);
        for (Swing swing : SWINGS) {
            if (swing.trail != null) swing.trail.render(stackPose, buffers, swing.time(now));
        }
        stackPose.popPose();
        if (effects) {
            float fovScale = (float) (Math.tan(Math.toRadians(handFov) / 2) / Math.tan(Math.toRadians(worldFov) / 2));
            FemurHitBurst.renderHand(stackPose, buffers, mc.gameRenderer.getMainCamera(), now, fovScale);
        }
        stackPose.pushPose();
        stackPose.translate(0, lift, 0);
        if (!player.isInvisible()) {
            stackPose.pushPose();
            stackPose.mulPoseMatrix(arm);
            drawArm(stackPose, buffers, light, player, left);
            stackPose.popPose();
        }
        stackPose.pushPose();
        stackPose.mulPoseMatrix(item);
        mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, left, stackPose, buffers, light,
                OverlayTexture.NO_OVERLAY, model);
        stackPose.popPose();
        float t = slamTime(now);
        if (effects && t >= 0) {
            Swing swing = SWINGS.get(SWINGS.size() - 1);
            Matrix4f full = BladeRig.item(m, swing.clip.sample(FemurCharge.CHARGE), anchors);
            if (left) full = BladeRig.mirrored(full);
            FemurCharge.render(stackPose, buffers, item, anchors, model.getParticleIcon(), t,
                    BladeRig.point(full, anchors.tip()));
        }
        stackPose.popPose();
    }

    /** Pose shown at {@code now}: the newest swing, or rest once it has played out. */
    private static BladeMotion.Pose pose(double now) {
        BladeMotion m = motion;
        if (SWINGS.isEmpty()) return m.rest;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        if (swing.cancelAt >= 0) {
            float f = (float) Math.min(1, (now - swing.cancelWall) / CANCEL_MS);
            return swing.pose(m, swing.cancelAt).lerp(m.rest, f * f * (3 - 2 * f));
        }
        float t = swing.time(now);
        return t >= swing.clip.length() ? m.rest : swing.pose(m, t);
    }

    /** Rises from below the frame with a slight overshoot. */
    private static float equip(float ms) {
        if (ms >= EQUIP_MS) return 1;
        float t = Math.max(0, ms / EQUIP_MS);
        float c = 1.7f;
        return 1 + (c + 1) * (float) Math.pow(t - 1, 3) + c * (float) Math.pow(t - 1, 2);
    }

    public static double now(float partialTick) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : (level.getGameTime() + partialTick) * 50.0;
    }

    private static void drawArm(PoseStack pose, MultiBufferSource buffers, int light, LocalPlayer player, boolean left) {
        boolean slim = com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).model() == PlayerSkin.Model.SLIM;
        ModelPart root = slim ? slimArms : wideArms;
        if (root == null) return;
        ModelPart arm = root.getChild(left ? "left_arm" : "right_arm");
        ModelPart sleeve = root.getChild(left ? "left_sleeve" : "right_sleeve");
        int side = left ? -1 : 1;
        // Native arm geometry runs from the shoulder to y=10; the palm is at y=8, centred across the arm.
        float centerX = side * (slim ? -0.5f : -1f);
        pose.pushPose();
        pose.translate(-(arm.x + centerX) / 16, -(arm.y + 8) / 16, 0);
        ResourceLocation texture = com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).texture();
        arm.render(pose, buffers.getBuffer(RenderType.entitySolid(texture)), light, OverlayTexture.NO_OVERLAY);
        if (player.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
            sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    private static void clear() {
        SWINGS.forEach(Swing::close);
        SWINGS.clear();
        combo = -1;
        lastStart = Double.NEGATIVE_INFINITY;
        heldSince = -1;
    }

    private static final class Swing {
        final BladeMotion.Clip clip;
        final double start;
        final BladeMotion.Pose from;
        /** Clip time at which this swing took over, where its blend from {@link #from} begins. */
        final float blendAt;
        @Nullable BladeTrail trail;
        boolean stopped;
        /** Clip time at which a charge was let go early, or -1; and the wall time it happened. */
        float cancelAt = -1;
        double cancelWall;
        private double freezeStart = -1, freezeLength, frozen;

        Swing(BladeMotion.Clip clip, double start, BladeMotion.Pose from, float blendAt) {
            this.clip = clip;
            this.start = start;
            this.from = from;
            this.blendAt = blendAt;
        }

        /** Clip time: wall time since the start, less any hit-stop. */
        float time(double now) {
            double held = frozen;
            if (freezeStart >= 0) held += Math.min(Math.max(now - freezeStart, 0), freezeLength);
            return (float) (now - start - held);
        }

        void freeze(double now, float ms) {
            if (freezeStart >= 0) frozen += Math.min(Math.max(now - freezeStart, 0), freezeLength);
            freezeStart = now;
            freezeLength = ms;
        }

        void cancel(double now) {
            cancelAt = time(now);
            cancelWall = now;
            close();
        }

        BladeMotion.Pose pose(BladeMotion m, float t) {
            BladeMotion.Pose pose = clip.sample(t);
            float since = t - blendAt;
            if (since < m.blendMs) {
                float f = Math.max(0, since / m.blendMs);
                pose = from.lerp(pose, f * f * (3 - 2 * f));
            }
            return pose;
        }

        boolean finished(double now) {
            if (cancelAt >= 0) return now - cancelWall > CANCEL_MS;
            float t = time(now);
            return trail == null ? t > clip.length() : t > Math.max(clip.length(), trail.endTime());
        }

        void close() {
            if (trail != null) trail.close();
            trail = null;
        }
    }
}
