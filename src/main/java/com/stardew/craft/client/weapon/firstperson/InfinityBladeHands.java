package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.glow.InfinityHitBurst;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Camera;
import com.stardew.craft.client.weapon.SingularityClientState;
import com.stardew.craft.client.weapon.glow.InfinityFx;
import org.joml.Quaternionf;
import org.joml.Matrix3f;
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
 * First-person infinity blade: our own forearm and the sword. Clicks play gather-then-straight cuts
 * with dead stops (diagonal, horizontal, then the one-line cleave), each opening a rift of void; the
 * evolve skill levels the blade and charges a singularity at its tip, then dashes and cuts; the
 * collapse cuts once to set the black hole down. Like the other sample weapons it draws the hand
 * itself and only changes what is shown.
 *
 * <p>The singularity stacks show on the blade: from 12 a few gold pixels orbit the tip and each hit
 * is echoed (a gold line retracing the cut at the wound, and a small photon ring shrinking to a
 * point); from 16 a tiny black hole sits on the tip and squashes on every hit. Mirrors
 * {@code infinity_tier.js} in {@code build/work/weapon-vfx-craft/preview/}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class InfinityBladeHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/infinity_blade.json");
    private static final float EQUIP_MS = 220;
    /** Skill ids as the server sends them, and the clips that play them. */
    public static final String EVOLVE = "singularity_evolve", COLLAPSE = "eternal_collapse";
    public static final String EVOLVE_CLIP = "singularity_evolve", COLLAPSE_CLIP = "eternal_collapse";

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
    /** The hand pass's base transform when last drawn, and the world-to-hand field of view ratio. */
    private static final Matrix4f handBase = new Matrix4f();
    private static float worldOverHand = 1;
    private static boolean handDrawn;
    /** How long after a hit its echo replays, as the server's 30% echo strike follows. */
    private static final float ECHO_DELAY = 120;

    private InfinityBladeHands() {}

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
            event.registerReloadListener((ResourceManagerReloadListener) InfinityBladeHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the infinity blade keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isSword(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "infinity_blade".equals(weapon.getWeaponId());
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
                && isSword(player.getMainHandItem());
    }

    /** What the newest swing is doing when a hit of the local player is confirmed. */
    public record Contact(float delay, Vector2f screen) {}

    /**
     * A hit by the local player was confirmed: holds the cut that landed it and says how long until
     * the blade gets there and how it crossed the screen. {@code clipName} is the skill clip the hit
     * belongs to, or empty for a basic attack.
     */
    @Nullable
    public static Contact contact(String clipName, boolean critical) {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return null;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        BladeMotion.Clip clip = swing.clip;
        boolean skill = EVOLVE_CLIP.equals(clip.name()) || COLLAPSE_CLIP.equals(clip.name());
        if (clipName.isEmpty() ? skill : !clipName.equals(clip.name())) return null;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        float t = swing.time(now);
        Vector2f screen = swing.trail != null ? swing.trail.screenDirection()
                : new Vector2f(-0.8f, -0.6f);
        // The confirmation usually trails the blade; one that beats it waits for the contact frame.
        if (!swing.stopped && clip.hitStop() > 0 && t <= clip.cutEnd() + 160) {
            swing.stopped = true;
            swing.freeze(now + Math.max(0, clip.contact() - t), critical ? clip.critHitStop() : clip.hitStop());
        }
        return new Contact(Math.max(0, clip.contact() - t), screen);
    }

    /** A hit of the local player's basic cut landed at {@code point}: the cut's echo will replay there. */
    public static void hit(Vec3 point) {
        if (SWINGS.isEmpty()) return;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        if (EVOLVE_CLIP.equals(swing.clip.name()) || COLLAPSE_CLIP.equals(swing.clip.name())) return;
        if (swing.hit == null) swing.hit = point;
    }

    /** The clip time now of the newest swing playing {@code clip}, or null when none is. */
    @Nullable
    public static Float clipTime(String clip, double now) {
        for (int i = SWINGS.size() - 1; i >= 0; i--) {
            Swing swing = SWINGS.get(i);
            if (clip.equals(swing.clip.name())) return swing.time(now);
        }
        return null;
    }

    /**
     * Where the tip of the newest swing playing {@code clip} is at clip time {@code t}, pushed
     * {@code extend} blocks further along the blade, in the world's view space (x right, y up, -z
     * ahead), or null when that swing is not being drawn.
     */
    @Nullable
    public static Vector3f viewTip(String clip, float t, float extend) {
        BladeMotion m = motion;
        if (m == null || !handDrawn) return null;
        for (int i = SWINGS.size() - 1; i >= 0; i--) {
            Swing swing = SWINGS.get(i);
            if (!clip.equals(swing.clip.name()) || swing.itemAt == null) continue;
            Matrix4f item = swing.itemAt.apply(t);
            Vector3f tip = BladeRig.point(item, swing.anchors.tip()), grip = BladeRig.point(item, swing.anchors.grip());
            Vector3f dir = new Vector3f(tip).sub(grip);
            if (dir.lengthSquared() > 1.0E-8f) tip.fma(extend, dir.normalize());
            Vector3f v = handBase.transformPosition(tip);
            return new Vector3f(v.x * worldOverHand, v.y * worldOverHand, v.z);
        }
        return null;
    }

    /** A skill animation of the local player arrived: the star-rail or the judgement clip starts now. */
    public static void skill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (m == null || mc.level == null || player == null || !isSword(player.getMainHandItem())) return;
        BladeMotion.Clip clip = m.skill(EVOLVE.equals(skillId) ? EVOLVE_CLIP : COLLAPSE.equals(skillId) ? COLLAPSE_CLIP : "");
        if (clip == null) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        add(mc, player, new Swing(clip, now, pose(now)));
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
        if (!drawsHand()) handDrawn = false;
        double now = mc.level.getGameTime() * 50.0;
        Iterator<Swing> it = SWINGS.iterator();
        while (it.hasNext()) {
            Swing swing = it.next();
            if (swing.finished(now) && (swing != SWINGS.get(SWINGS.size() - 1) || swing.time(now) > swing.clip.length() + 1000)) {
                swing.close();
                it.remove();
            }
        }
        if (!isSword(player.getMainHandItem()) || WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        // A skill keeps the hand until its cut is done.
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        if (last != null && (EVOLVE_CLIP.equals(last.clip.name()) || COLLAPSE_CLIP.equals(last.clip.name()))
                && last.time(now) < (last.clip.cutEnd() > 0 ? last.clip.cutEnd() + 60 : last.clip.length())) return;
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
            swing.trail = MultiTrail.single(swing.clip, tc -> BladeRig.item(m, swing.pose(m, tc), anchors), anchors, mirror);
            swing.anchors = anchors;
            swing.itemAt = tc -> {
                Matrix4f item = BladeRig.item(m, swing.pose(m, tc), anchors);
                return mirror ? BladeRig.mirrored(item) : item;
            };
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
        if (!isSword(stack)) {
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
        handBase.set(stackPose.last().pose()).translate(0, lift, 0);
        worldOverHand = scale;
        handDrawn = true;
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
            InfinityHitBurst.renderHand(stackPose, buffers, mc.gameRenderer.getMainCamera(), now, fovScale);
            stackPose.pushPose();
            stackPose.translate(0, lift, 0);
            tiers(stackPose, buffers, mc.gameRenderer.getMainCamera(), item, anchors, now, fovScale);
            stackPose.popPose();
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
        stackPose.popPose();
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

    // ================================================================ the stack tiers

    /**
     * The tiers on the blade and on the wounds, in the hand pass: {@code item} is the sword as drawn,
     * {@code fovScale} spreads camera space onto the hand's (as the hit boards are).
     */
    private static void tiers(PoseStack pose, MultiBufferSource buffers, Camera camera, Matrix4f item, BladeRig.Anchors anchors,
            double now, float fovScale) {
        int st = SingularityClientState.getStacks(null);
        if (st < InfinityPixels.EVOLVED) return;
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        boolean skill = last != null && (EVOLVE_CLIP.equals(last.clip.name()) || COLLAPSE_CLIP.equals(last.clip.name()))
                && last.time(now) < last.clip.length();
        Matrix4f m = pose.last().pose();
        InfinityFx.Kit kit = new InfinityFx.Kit(m, new Vector3f(1, 0, 0), new Vector3f(0, 1, 0));
        Quaternionf none = new Quaternionf();
        float T2 = (float) (Math.PI * 2), clock = (float) (now % 1.0E6);
        if (!skill) {
            float t = last == null ? 1.0E9f : last.time(now);
            float hitAge = last != null && last.hit != null ? t - last.clip.contact() : -1;
            float pulse = hitAge >= 0 && hitAge < 200 ? (hitAge < 40 ? 1 : (float) Math.exp(-(hitAge - 40) / 50)) : 0;
            Vector3f tip = BladeRig.point(item, anchors.tip()), grip = BladeRig.point(item, anchors.grip());
            Vector3f ax = new Vector3f(tip).sub(grip);
            if (ax.lengthSquared() > 1.0E-8f) {
                ax.normalize();
                Vector3f hc = new Vector3f(tip).fma(0.05f, ax);
                if (st >= InfinityPixels.CRITICAL) {
                    // A tiny black hole on the tip, its disc square to the blade, as if threaded on it.
                    Vector3f z0 = new Vector3f(0, 0, 1).fma(-ax.z, ax);
                    if (z0.lengthSquared() < 1.0E-6f) z0.set(1, 0, 0);
                    z0.normalize();
                    Vector3f x0 = new Vector3f(ax).cross(z0);
                    Quaternionf q = new Quaternionf().setFromNormalized(new Matrix3f(x0.x, x0.y, x0.z, ax.x, ax.y, ax.z, z0.x, z0.y, z0.z));
                    float g = (0.06f + 0.0075f * (st - InfinityPixels.CRITICAL)) * 0.42f;
                    InfinityFx.spinning(buffers, m, hc, q, g * (1 + 0.15f * pulse), g * (1 - 0.35f * pulse), g * (1 + 0.15f * pulse),
                            (float) clock * 3, new float[] {1, 1, 1, 1}, new float[4], 1);
                    kit.glow(hc, 0.35f, InfinityPixels.PINK, 0.25f + 0.3f * pulse);
                }
                // Gold pixels orbiting the tip: one for each stack past 11, and a white one when critical.
                int n = Math.min(4, st - 11) + (st >= InfinityPixels.CRITICAL ? 1 : 0);
                float r = (st >= InfinityPixels.CRITICAL ? 0.13f : 0.08f) * (1 + 1.6f * pulse);
                Vector3f pz = new Vector3f(0, 1, 0).cross(ax);
                if (pz.lengthSquared() < 1.0E-6f) pz.set(1, 0, 0);
                pz.normalize();
                Vector3f py = new Vector3f(ax).cross(pz);
                for (int i = 0; i < n; i++) {
                    double th = clock / 700.0 * T2 + (double) i / n * T2;
                    Vector3f p = new Vector3f(hc).fma((float) (r * Math.cos(th)), pz).fma((float) (r * Math.sin(th)), py);
                    kit.box(false, p, none, 0.022f, 0.022f, 0.022f,
                            i == 4 ? InfinityPixels.WHITE : i % 2 != 0 ? InfinityPixels.GOLD : InfinityPixels.CREAM);
                }
            }
        }
        // The echo of each hit cut: a gold line retracing it at the wound, and a photon ring shrinking there.
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector()),
                back = new Vector3f(camera.getLookVector()).negate();
        Vec3 eye = camera.getPosition();
        for (Swing swing : SWINGS) {
            if (swing.hit == null || swing.itemAt == null || swing.anchors == null) continue;
            BladeMotion.Clip cp = swing.clip;
            float t = swing.time(now);
            Vector3f rel = new Vector3f((float) (swing.hit.x - eye.x), (float) (swing.hit.y - eye.y), (float) (swing.hit.z - eye.z));
            Vector3f hitAt = new Vector3f(rel.dot(right) * fovScale, rel.dot(up) * fovScale, rel.dot(back));
            Vector3f shift = new Vector3f(hitAt).sub(BladeRig.point(swing.itemAt.apply(cp.contact()), swing.anchors.tip()));
            float tr = t - ECHO_DELAY;
            if (tr >= cp.cutStart() - 30 && tr < cp.cutEnd() + 160) {
                float play = Math.min(tr, cp.cutEnd() + 30), lfade = Math.max(0, Math.min(1, (tr - cp.cutEnd() - 60) / 100));
                Vector3f prev = null;
                for (float s = cp.cutStart(); s <= play; s += 3) {
                    Vector3f p = BladeRig.point(swing.itemAt.apply(s), swing.anchors.tip()).add(shift);
                    if (prev != null) {
                        int k = Math.max(1, (int) Math.ceil(p.distance(prev) / 0.02f));
                        for (int j = 0; j < k; j++) {
                            if (lfade > 0 && hash((int) Math.floor(s * 7) + j, 3) < lfade) continue;
                            kit.box(false, new Vector3f(prev).lerp(p, (float) j / k), none, 0.02f, 0.02f, 0.02f,
                                    hash(s + j, 5) < 0.15f ? InfinityPixels.WHITE : InfinityPixels.GOLD);
                        }
                    }
                    prev = p;
                }
            }
            float ha = t - cp.contact() - ECHO_DELAY;
            if (ha >= 0 && ha < 220) {
                InfinityFx.Basis b = new InfinityFx.Basis().at(hitAt);
                float u = ha / 160, r = 0.22f * (1 - Math.min(1, u));
                if (u < 1) {
                    int n = Math.max(4, (int) Math.ceil(r * 6.283 / 0.022));
                    for (int i = 0; i < n; i++) {
                        double th = (double) i / n * 6.283 + ha / 40;
                        kit.box(false, b.at(hitAt, (float) (r * Math.cos(th)), (float) (r * Math.sin(th)), 0), b.Q, 0.022f, 0.022f, 0.022f,
                                i % 4 != 0 ? InfinityPixels.GOLD : InfinityPixels.CREAM);
                    }
                } else kit.box(false, hitAt, b.Q, 0.04f, 0.04f, 0.04f, InfinityPixels.WHITE);
                kit.glow(hitAt, 0.5f * (1 - ha / 220) + 0.1f, InfinityPixels.GOLD, 0.45f * (1 - ha / 220));
            }
        }
        kit.flush(buffers);
    }

    private static float hash(double i, double s) {
        double x = Math.sin(i * 127.1 + s * 311.7) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    private static void clear() {
        handDrawn = false;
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
        @Nullable java.util.function.Function<Float, Matrix4f> itemAt;
        @Nullable BladeRig.Anchors anchors;
        /** Where its first confirmed hit landed, for the echo. */
        @Nullable Vec3 hit;
        /** The cut has been held for its hit. */
        boolean stopped;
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
