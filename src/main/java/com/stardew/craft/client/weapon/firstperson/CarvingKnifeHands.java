package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.glow.CarveMarks;
import com.stardew.craft.client.weapon.glow.KnifeHitBurst;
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

/**
 * First-person carving knife: our own forearm and the knife held near the pommel. Clicks play
 * stab, stab, back-cut; a stab shoots a needle of light that punctures where it lands, the
 * back-cut leaves a crescent of light on steel. The thrust skill plays three quick stabs, and a
 * fourth cross cut when the server grants the bonus strike. Like the lava katana it draws the hand
 * itself, with or without Punchy or First-person Model, and only changes what is shown.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CarvingKnifeHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/carving_knife.json");
    private static final float EQUIP_MS = 220;
    /** Skill ids as the server sends them: the cast, each base strike and the bonus strike. */
    public static final String READY = "carving_thrust", STRIKE = "carving_thrust_strike",
            BONUS = "carving_thrust_bonus";
    private static final String THRUST_CLIP = "carving_thrust", CRIT_CLIP = "carving_thrust_crit";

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

    private CarvingKnifeHands() {}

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
            event.registerReloadListener((ResourceManagerReloadListener) CarvingKnifeHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the carving knife keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isKnife(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "carving_knife".equals(weapon.getWeaponId());
    }

    /** True while this handler draws the first-person hand, so the player's own hits go there too. */
    public static boolean drawsHand() {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        return player != null && motion != null && mc.options.getCameraType().isFirstPerson()
                && mc.getCameraEntity() == player && !player.isScoping() && !mc.options.hideGui
                && !player.isSleeping() && !player.isSpectator()
                && isKnife(player.getMainHandItem());
    }

    /** What the newest swing is doing when a hit of the local player is confirmed. */
    public record Contact(float delay, boolean stab, Vector2f screen) {}

    /**
     * A hit by the local player was confirmed: holds the blow that landed it and says how long
     * until the blade gets there and how the blow crossed the screen. {@code mark} picks the blow
     * of a skill: "slash" for a base strike, "bar" for the bonus, "" for a basic attack.
     */
    @Nullable
    public static Contact contact(String mark, boolean critical) {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return null;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        float t = swing.time(now);
        BladeMotion.Clip clip = swing.clip;
        if (clip.strikes().isEmpty()) {
            if (!mark.isEmpty()) return null;
            boolean stab = clip.slash() != null && clip.slash().needle();
            Vector2f screen = swing.trail == null ? new Vector2f(-0.8f, -0.6f) : swing.trail.screenDirection();
            // The confirmation usually trails the blade; one that beats it waits for the contact frame.
            if (!swing.stopped(0) && clip.hitStop() > 0 && t <= clip.cutEnd() + 160) {
                swing.stop(0);
                swing.freeze(now + Math.max(0, clip.contact() - t), critical ? clip.critHitStop() : clip.hitStop());
            }
            return new Contact(Math.max(0, clip.contact() - t), stab, screen);
        }
        if (mark.isEmpty()) return null;
        // The strike of that kind whose contact is nearest, preferring one not yet held; a
        // second target of the same strike shares its timing without holding the hand again.
        int best = -1;
        float gap = Float.POSITIVE_INFINITY;
        for (int i = 0; i < clip.strikes().size(); i++) {
            BladeMotion.Strike strike = clip.strikes().get(i);
            if (!mark.equals(strike.mark()) || t > strike.cutEnd() + 160) continue;
            float d = Math.abs(strike.contact() - t) + (swing.stopped(i) ? 120 : 0);
            if (d < gap) {
                gap = d;
                best = i;
            }
        }
        if (best < 0) return null;
        BladeMotion.Strike strike = clip.strikes().get(best);
        if (!swing.stopped(best) && strike.hitStop() > 0) {
            swing.freeze(now + Math.max(0, strike.contact() - t), strike.hitStop());
        }
        swing.stop(best);
        Vector2f screen = swing.trail instanceof MultiTrail multi ? multi.screenDirection(best) : new Vector2f(-0.8f, -0.6f);
        return new Contact(Math.max(0, strike.contact() - t), strike.slash() != null && strike.slash().needle(), screen);
    }

    /**
     * A skill animation of the local player arrived. The cast or the first strike starts the
     * thrust clip, which already holds all three stabs; the bonus strike turns it into the crit
     * clip from where it is, so the cross cut follows without a seam.
     */
    public static void skill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (m == null || mc.level == null || player == null || !isKnife(player.getMainHandItem())) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        boolean running = last != null && (THRUST_CLIP.equals(last.clip.name()) || CRIT_CLIP.equals(last.clip.name()))
                && last.time(now) < 450;
        if (READY.equals(skillId) || STRIKE.equals(skillId)) {
            if (running) return;
            BladeMotion.Clip clip = m.skill(THRUST_CLIP);
            if (clip == null) return;
            add(mc, player, new Swing(clip, now, pose(now), 0), 0);
        } else if (BONUS.equals(skillId)) {
            BladeMotion.Clip crit = m.skill(CRIT_CLIP);
            if (crit == null) return;
            float t = running ? last.time(now) : 0;
            if (running && CRIT_CLIP.equals(last.clip.name())) return;
            // The crit clip is the thrust clip until the bonus; carry on at the same clip time
            // and leave the stabs already shown to the swing that drew them.
            Swing swing = new Swing(crit, now - t, pose(now), t);
            if (running) swing.stopAll(last);
            add(mc, player, swing, running ? baseStrikes(crit) : 0);
        }
        combo = -1;
        lastStart = Double.NEGATIVE_INFINITY;
    }

    private static int baseStrikes(BladeMotion.Clip clip) {
        int n = 0;
        while (n < clip.strikes().size() && !"bar".equals(clip.strikes().get(n).mark())) n++;
        return n;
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
        if (!isKnife(player.getMainHandItem()) || WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        // A skill's stabs keep the hand until the last of them has landed.
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        if (last != null && !last.clip.strikes().isEmpty()
                && last.time(now) < last.clip.strikes().get(last.clip.strikes().size() - 1).cutEnd() + 60) return;
        // swing() resets swingTime to -1; the player tick that follows brings it to 0.
        if (player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND) {
            BladeMotion m = motion;
            combo = now - lastStart < m.comboResetMs ? (combo + 1) % m.clips.size() : 0;
            lastStart = now;
            add(mc, player, new Swing(m.clips.get(combo), now, pose(now), 0), 0);
        }
    }

    private static void add(Minecraft mc, LocalPlayer player, Swing swing, int firstStrike) {
        BladeMotion m = motion;
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
            var model = mc.getItemRenderer().getModel(player.getMainHandItem(), player.level(), player, 0);
            BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon(), m.grip);
            boolean mirror = player.getMainArm() == HumanoidArm.LEFT;
            swing.trail = swing.clip.strikes().isEmpty()
                    ? MultiTrail.single(swing.clip, tc -> BladeRig.item(m, swing.pose(m, tc), anchors), anchors, mirror)
                    : new MultiTrail(swing.clip, firstStrike, tc -> BladeRig.item(m, swing.pose(m, tc), anchors),
                            anchors, mirror);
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
        if (!isKnife(stack)) {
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
        // Back to front: the trails, the hits and carve marks they landed, then arm and knife.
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
            var camera = mc.gameRenderer.getMainCamera();
            CarveMarks.renderHand(stackPose, buffers, camera, now, fovScale);
            KnifeHitBurst.renderHand(stackPose, buffers, camera, now, fovScale);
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
        /** Bit i: strike i (or the clip's one cut) has been held for its hit. */
        private int stopped;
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

        boolean stopped(int i) {
            return (stopped >> i & 1) != 0;
        }

        void stop(int i) {
            stopped |= 1 << i;
        }

        void stopAll(Swing other) {
            stopped |= other.stopped;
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
            float t = time(now);
            return trail == null ? t > clip.length() : t > Math.max(clip.length(), trail.endTime());
        }

        void close() {
            if (trail != null) trail.close();
            trail = null;
        }
    }
}
