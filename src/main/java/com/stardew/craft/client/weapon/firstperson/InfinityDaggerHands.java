package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.glow.InfinityDaggerHitBurst;
import com.stardew.craft.client.weapon.glow.FxMesh;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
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
import org.joml.Vector3f;
import org.joml.Vector2f;

/**
 * First-person infinity dagger: our own forearm and the dagger. Clicks cut seams (down, then a rip
 * the other way) and stab a breach, each opening space along the blade ({@link SeamSlash},
 * {@link SeamNeedleTrail}). The singularity stab plays its four stabs on one clip (the server sends a
 * ready and then an animation per stab, all of which land on the clip already running), and before
 * each stab a deep-space nail condenses on the tip and goes in with it; the singularity backstab
 * cuts a seam backhand and stabs once. Like the other sample weapons it draws the hand itself and
 * only changes what is shown.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class InfinityDaggerHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/infinity_dagger.json");
    private static final float EQUIP_MS = 220;
    /** Skill ids as the server sends them, and the clips that play them. */
    public static final String READY = "infinity_dagger_ready", STAB = "infinity_dagger_singularity_stab", LEAP = "infinity_dagger_singularity_backstab";
    public static final String STAB_CLIP = "infinity_dagger_singularity_stab", LEAP_CLIP = "infinity_dagger_singularity_backstab";
    private static double readyAt = Double.NEGATIVE_INFINITY;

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
    @Nullable private static Vector3f tipView;
    private static double tipAt = -1;

    private InfinityDaggerHands() {}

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
            event.registerReloadListener((ResourceManagerReloadListener) InfinityDaggerHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the infinity dagger keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isDagger(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "infinity_dagger".equals(weapon.getWeaponId());
    }

    /** True while this handler draws the first-person hand, so the player's own hits go there too. */
    /**
     * The blade's tip as last drawn in first person, in view space (x right, y up, -z ahead), or
     * null when the hand has not been drawn just now.
     */
    @Nullable
    public static Vector3f tipView(double now) {
        return tipView != null && now - tipAt < 120 ? new Vector3f(tipView) : null;
    }

    public static boolean drawsHand() {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        return player != null && motion != null && mc.options.getCameraType().isFirstPerson()
                && mc.getCameraEntity() == player && !player.isScoping() && !mc.options.hideGui
                && !player.isSleeping() && !player.isSpectator()
                && isDagger(player.getMainHandItem());
    }

    /** What the newest swing is doing when a hit of the local player is confirmed; {@code strike}: which stab, or -1. */
    public record Contact(float delay, Vector2f screen, int strike) {}

    /**
     * A hit by the local player was confirmed: holds the blow that landed it and says how long until
     * the blade gets there and how it crossed the screen. {@code clipName} is the skill clip the hit
     * belongs to, or empty for a basic attack. A hit of the three-stab thrust takes the stab whose
     * contact is nearest, preferring one not yet held.
     */
    @Nullable
    public static Contact contact(String clipName, boolean critical) {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return null;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        BladeMotion.Clip clip = swing.clip;
        boolean skill = STAB_CLIP.equals(clip.name()) || LEAP_CLIP.equals(clip.name());
        if (clipName.isEmpty() ? skill : !clipName.equals(clip.name())) return null;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        float t = swing.time(now);
        if (clip.strikes().isEmpty()) {
            Vector2f screen = swing.trail != null ? swing.trail.screenDirection() : new Vector2f(-0.8f, -0.6f);
            // The confirmation usually trails the blade; one that beats it waits for the contact frame.
            if (!swing.stopped(0) && clip.hitStop() > 0 && t <= clip.cutEnd() + 160) {
                swing.stop(0);
                swing.freeze(now + Math.max(0, clip.contact() - t), critical ? clip.critHitStop() : clip.hitStop());
            }
            return new Contact(Math.max(0, clip.contact() - t), screen, -1);
        }
        int best = -1;
        float gap = Float.POSITIVE_INFINITY;
        for (int i = 0; i < clip.strikes().size(); i++) {
            BladeMotion.Strike strike = clip.strikes().get(i);
            if (t > strike.cutEnd() + 160) continue;
            float d = Math.abs(strike.contact() - t) + (swing.stopped(i) ? 120 : 0);
            if (d < gap) {
                gap = d;
                best = i;
            }
        }
        if (best < 0) return null;
        BladeMotion.Strike strike = clip.strikes().get(best);
        if (!swing.stopped(best) && strike.hitStop() > 0) swing.freeze(now + Math.max(0, strike.contact() - t), strike.hitStop());
        swing.stop(best);
        Vector2f screen = swing.trail instanceof MultiTrail multi ? multi.screenDirection(best) : new Vector2f(-0.8f, -0.6f);
        return new Contact(Math.max(0, strike.contact() - t), screen, best);
    }

    /**
     * A skill animation of the local player arrived. The ready or the first stab starts the thrust
     * clip, which already holds all three stabs; later stab animations land on it. The leap starts
     * its own clip.
     */
    public static void skill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (m == null || mc.level == null || player == null || !isDagger(player.getMainHandItem())) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        boolean running = last != null && STAB_CLIP.equals(last.clip.name()) && last.time(now) < last.clip.length() - 60;
        if (READY.equals(skillId)) readyAt = now;
        if (READY.equals(skillId) || STAB.equals(skillId)) {
            if (running) return;
            BladeMotion.Clip clip = m.skill(STAB_CLIP);
            if (clip == null) return;
            add(mc, player, new Swing(clip, now, pose(now)));
        } else if (LEAP.equals(skillId)) {
            BladeMotion.Clip clip = m.skill(LEAP_CLIP);
            if (clip == null) return;
            add(mc, player, new Swing(clip, now, pose(now)));
        } else {
            return;
        }
        combo = -1;
        lastStart = Double.NEGATIVE_INFINITY;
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
        if (!isDagger(player.getMainHandItem()) || WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        // A skill keeps the hand until its cut is done.
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        if (last != null && (STAB_CLIP.equals(last.clip.name()) || LEAP_CLIP.equals(last.clip.name()))
                && last.time(now) < (last.clip.strikes().isEmpty() ? last.clip.cutEnd() + 60 : last.clip.strikes().get(last.clip.strikes().size() - 1).cutEnd() + 60)) return;
        // swing() resets swingTime to -1; the player tick that follows brings it to 0.
        if (player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND) {
            BladeMotion m = motion;
            combo = now - lastStart < m.comboResetMs ? (combo + 1) % m.clips.size() : 0;
            lastStart = now;
            add(mc, player, new Swing(m.clips.get(combo), now, pose(now)));
        }
    }

    private static void add(Minecraft mc, LocalPlayer player, Swing swing) {
        BladeMotion m = motion;
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
            var model = mc.getItemRenderer().getModel(player.getMainHandItem(), player.level(), player, 0);
            BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon(), m.grip);
            boolean mirror = player.getMainArm() == HumanoidArm.LEFT;
            swing.trail = swing.clip.strikes().isEmpty()
                    ? MultiTrail.single(swing.clip, tc -> BladeRig.item(m, swing.pose(m, tc), anchors), anchors, mirror)
                    : new MultiTrail(swing.clip, 0, tc -> BladeRig.item(m, swing.pose(m, tc), anchors), anchors, mirror);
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
        if (!isDagger(stack)) {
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
        // Where the tip shows, in the world's view space: the hand's projection is wider or narrower.
        Vector3f tip = stackPose.last().pose().transformPosition(BladeRig.point(item, anchors.tip()).add(0, lift, 0));
        float scale = (float) (Math.tan(Math.toRadians(worldFov) / 2) / Math.tan(Math.toRadians(handFov) / 2));
        tipView = new Vector3f(tip.x * scale, tip.y * scale, tip.z);
        tipAt = now;
        // Back to front: the trails, the hits they landed, then arm and sword.
        stackPose.pushPose();
        stackPose.translate(0, lift, 0);
        for (Swing swing : SWINGS) {
            if (swing.trail != null) swing.trail.renderGlow(stackPose, buffers, swing.time(now));
        }
        for (Swing swing : SWINGS) {
            if (swing.trail != null) swing.trail.render(stackPose, buffers, swing.time(now));
        }
        stackPose.popPose();
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
            float fovScale = (float) (Math.tan(Math.toRadians(handFov) / 2) / Math.tan(Math.toRadians(worldFov) / 2));
            InfinityDaggerHitBurst.renderHand(stackPose, buffers, mc.gameRenderer.getMainCamera(), now, fovScale);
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
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
            Vector3f g = BladeRig.point(item, anchors.grip()), p = BladeRig.point(item, anchors.tip());
            nail(stackPose.last().pose(), buffers, g, p, now);
        }
        stackPose.popPose();
    }

    private static final FxMesh NAILS = new FxMesh("idagger_nails");
    /** How long before each stab of the singularity stab its nail condenses on the tip. */
    private static final float NAIL_IN = 70;

    /**
     * Before each stab of the singularity stab a deep-space nail (the skill's hand-built model)
     * condenses on the tip, turning about the blade, with a white glint on its point; at the stab it
     * leaves the tip, and {@code InfinityDaggerFx} shows it driven into the target.
     */
    private static void nail(Matrix4f m, MultiBufferSource buffers, Vector3f grip, Vector3f tip, double now) {
        if (SWINGS.isEmpty()) return;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        if (!STAB_CLIP.equals(swing.clip.name())) return;
        float t = swing.time(now), q = -1;
        float from = Math.max(0, (float) (readyAt - swing.start));
        for (BladeMotion.Strike strike : swing.clip.strikes()) {
            float a = strike.contact() - NAIL_IN;
            if (t >= Math.max(a, from) - 1 && t < strike.contact()) {
                q = (t - Math.max(a, from)) / Math.max(1, strike.contact() - Math.max(a, from));
                break;
            }
        }
        if (q < 0) return;
        float k = 1 - (float) Math.pow(1 - Math.max(0, Math.min(1, q * 1.6f)), 3);
        Vector3f u = new Vector3f(tip).sub(grip).normalize(), r = new Vector3f(u).cross(0, 0, 1);
        if (r.lengthSquared() < 1.0E-6f) r.set(1, 0, 0);
        r.normalize();
        Vector3f f = new Vector3f(r).cross(u).normalize();
        Matrix4f frame = FxMesh.frame(new Vector3f(tip).fma(0.02f, u), r, u, f, 1);
        var out = NAILS.begin(buffers);
        float s = 0.42f * k;
        NAILS.part(out, m, frame, "nail1", null, new org.joml.Quaternionf().rotationY(t / 120), s, s, s);
        NAILS.end(buffers);
        // The glint on its point, one pixel, blinking.
        if (Math.sin(t / 28) > 0) {
            Vector3f at = new Vector3f(tip).fma(0.02f + 0.75f * s, u);
            PixelCanvas.square(buffers, m, at, new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), 1.5f / 64, 0xFFFFFF);
        }
    }

    /** Pose shown at {@code now}: the newest swing, or rest once it has played out. */
    private static BladeMotion.Pose pose(double now) {
        BladeMotion m = motion;
        if (SWINGS.isEmpty()) return m.rest;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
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

    private static double now(float partialTick) {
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
        @Nullable BladeTrail trail;
        /** Which strikes have been held for their hit (bit i: strike i; bit 0 for a single cut). */
        int stops;
        private double freezeStart = -1, freezeLength, frozen;

        Swing(BladeMotion.Clip clip, double start, BladeMotion.Pose from) {
            this.clip = clip;
            this.start = start;
            this.from = from;
        }

        /** Clip time: wall time since the start, less any hit-stop. */
        float time(double now) {
            double held = frozen;
            if (freezeStart >= 0) held += Math.min(Math.max(now - freezeStart, 0), freezeLength);
            return (float) (now - start - held);
        }

        boolean stopped(int i) {
            return (stops & 1 << i) != 0;
        }

        void stop(int i) {
            stops |= 1 << i;
        }

        void freeze(double now, float ms) {
            if (freezeStart >= 0) frozen += Math.min(Math.max(now - freezeStart, 0), freezeLength);
            freezeStart = now;
            freezeLength = ms;
        }

        BladeMotion.Pose pose(BladeMotion m, float t) {
            BladeMotion.Pose pose = clip.sample(t);
            if (t < m.blendMs) {
                float f = Math.max(0, t / m.blendMs);
                pose = from.lerp(pose, f * f * (3 - 2 * f));
            }
            return pose;
        }

        boolean finished(double now) {
            float t = time(now);
            return trail == null ? t > clip.length() : t > Math.max(clip.length(), trail.endTime());
        }

        void close() {
            if (trail != null) trail.close();
            trail = null;
        }
    }
}
