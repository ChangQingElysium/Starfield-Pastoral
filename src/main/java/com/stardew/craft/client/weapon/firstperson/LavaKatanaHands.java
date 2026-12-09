package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.LavaKatanaReverbClientState;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.glow.LavaBrandLine;
import com.stardew.craft.client.weapon.glow.LavaHitBurst;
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
 * First-person lava katana: our own forearm, the katana in the fist and the cut it leaves.
 * It does not depend on Punchy or First-person Model. With them installed, Punchy leaves
 * Stardew weapons to Minecraft and First-person Model keeps Minecraft's hand pass for melee
 * weapons, so this handler, at high priority, is the one that draws the hand either way.
 *
 * <p>Every click plays the next of three cuts; a pause longer than the reset starts over.
 * A new cut blends out of whatever pose the previous one had reached, and a confirmed hit
 * holds the whole hand, cut included, for a few frames. The two skills play their own clips
 * through the same hand, and the blade heats while they need it to.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class LavaKatanaHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/lava_katana.json");
    private static final float EQUIP_MS = 260;
    public static final String BRAND = "lava_katana_brand", REVERB = "lava_katana_reverb";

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
    private static boolean reverbLit;
    private static double reverbOutAt = Double.NEGATIVE_INFINITY;
    private static float reverbOutHeat;

    private LavaKatanaHands() {}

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
            event.registerReloadListener((ResourceManagerReloadListener) LavaKatanaHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the katana keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isKatana(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "lava_katana".equals(weapon.getWeaponId());
    }

    /** Called when the server confirms a basic hit by this player; holds the cut that landed it. */
    public static void hitStop(boolean critical) {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        BladeMotion.Clip clip = swing.clip;
        float t = swing.time(now);
        // The confirmation usually trails the blade, so it is still accepted into the
        // follow-through; one that beats the blade to the target waits for the contact frame.
        if (swing.stopped || clip.hitStop() <= 0 || t > clip.cutEnd() + 160) return;
        swing.stopped = true;
        swing.freeze(now + Math.max(0, clip.contact() - t), critical ? clip.critHitStop() : clip.hitStop());
    }

    /** Milliseconds until the local player's newest cut reaches its target; hit effects wait this long. */
    public static float contactDelay() {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return 0;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        return Math.max(0, swing.clip.contact() - swing.time(now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false))));
    }

    /** Contact time of a skill's clip, for casts seen from outside; 0 when it has none. */
    public static float skillContact(String skillId) {
        BladeMotion.Clip clip = motion == null ? null : motion.skill(clipName(skillId));
        return clip == null ? 0 : clip.contact();
    }

    /**
     * Where the blade tip will be at the newest cut's contact, in hand-camera space, or null
     * when no cut is playing. The brand's heat line leaves from here.
     */
    @Nullable
    public static org.joml.Vector3f tipAtContact() {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        if (m == null || mc.player == null || SWINGS.isEmpty()) return null;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        var model = mc.getItemRenderer().getModel(mc.player.getMainHandItem(), mc.player.level(), mc.player, 0);
        BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon());
        org.joml.Vector3f tip = BladeRig.point(BladeRig.item(m, swing.pose(m, swing.clip.contact()), anchors),
                anchors.tip());
        if (mc.player.getMainArm() == HumanoidArm.LEFT) tip.x = -tip.x;
        return tip;
    }

    /** A skill cast by the local player has begun; its clip starts now, out of the current pose. */
    public static void startSkill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (m == null || mc.level == null || player == null || !isKatana(player.getMainHandItem())) return;
        BladeMotion.Clip clip = m.skill(clipName(skillId));
        if (clip == null) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Swing swing = new Swing(clip, skillId, now, pose(now));
        attachSlash(mc, player, swing);
        SWINGS.add(swing);
        while (SWINGS.size() > 4) SWINGS.remove(0).close();
        // The next click opens a fresh combo.
        combo = -1;
        lastStart = Double.NEGATIVE_INFINITY;
    }

    private static String clipName(String skillId) {
        return BRAND.equals(skillId) ? "brand" : REVERB.equals(skillId) ? "reverb" : "";
    }

    /** Screen direction of the newest cut (x right, y up), or null when no cut is showing. */
    @Nullable
    public static Vector2f cutOnScreen() {
        if (SWINGS.isEmpty() || SWINGS.get(SWINGS.size() - 1).slash == null) return null;
        return SWINGS.get(SWINGS.size() - 1).slash.screenDirection();
    }

    /** True while this handler draws the first-person hand, so the player's own hit bursts go there too. */
    public static boolean drawsHand() {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        return player != null && motion != null && mc.options.getCameraType().isFirstPerson()
                && mc.getCameraEntity() == player && !player.isScoping() && !mc.options.hideGui
                && !player.isSleeping() && !player.isSpectator()
                && isKatana(player.getMainHandItem());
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
            if (swing != SWINGS.get(SWINGS.size() - 1) && swing.finished(now)) {
                swing.close();
                it.remove();
            }
        }
        // A skill holds the hand until its animation lock ends; clicks in between start nothing.
        if (!isKatana(player.getMainHandItem()) || WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        // swing() resets swingTime to -1; the player tick that follows brings it to 0.
        if (player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND) {
            start(mc, player, now);
        }
    }

    private static void start(Minecraft mc, LocalPlayer player, double now) {
        BladeMotion m = motion;
        combo = now - lastStart < m.comboResetMs ? (combo + 1) % m.clips.size() : 0;
        lastStart = now;
        Swing swing = new Swing(m.clips.get(combo), "cut", now, pose(now));
        attachSlash(mc, player, swing);
        SWINGS.add(swing);
        while (SWINGS.size() > 4) SWINGS.remove(0).close();
    }

    private static void attachSlash(Minecraft mc, LocalPlayer player, Swing swing) {
        BladeMotion m = motion;
        if (swing.clip.slash() == null || !com.stardew.craft.Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var model = mc.getItemRenderer().getModel(player.getMainHandItem(), player.level(), player, 0);
        BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon());
        swing.slash = new PixelSlash(swing.clip, tc -> BladeRig.item(m, swing.pose(m, tc), anchors), anchors,
                player.getMainArm() == HumanoidArm.LEFT);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void draw(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        BladeMotion m = motion;
        if (player == null || mc.level == null || m == null || mc.getCameraEntity() != player || player.isScoping()) return;
        ItemStack stack = event.getItemStack();
        if (!isKatana(stack)) {
            heldSince = -1;
            return;
        }
        event.setCanceled(true);

        double now = now(event.getPartialTick());
        if (heldSince < 0) heldSince = now;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        var model = mc.getItemRenderer().getModel(stack, player.level(), player, player.getId());
        BladeRig.Anchors anchors = BladeRig.anchors(model.getParticleIcon());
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
        // Back to front: the cut's heat, the pixel crescent, the hit it landed, then arm and katana.
        stackPose.pushPose();
        stackPose.translate(0, -0.6f * (1 - equip((float) (now - heldSince))), 0);
        for (Swing swing : SWINGS) {
            if (swing.slash != null) swing.slash.renderGlow(stackPose, buffers, swing.time(now));
        }
        for (Swing swing : SWINGS) {
            if (swing.slash != null) swing.slash.render(stackPose, buffers, swing.time(now));
        }
        stackPose.popPose();
        boolean effects = com.stardew.craft.Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        if (effects) {
            float fovScale = (float) (Math.tan(Math.toRadians(handFov) / 2) / Math.tan(Math.toRadians(worldFov) / 2));
            var camera = mc.gameRenderer.getMainCamera();
            LavaHitBurst.renderHand(stackPose, buffers, camera, now, fovScale);
            LavaBrandLine.renderHand(stackPose, buffers, camera, now, fovScale);
        }
        stackPose.pushPose();
        stackPose.translate(0, -0.6f * (1 - equip((float) (now - heldSince))), 0);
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
        float[] heat = heat(now, player, event.getPartialTick());
        if (effects && heat[1] > 0.01f) {
            // Arm and katana sit in fixed buffers that flush last; flush them now so the heat lies on the steel.
            if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
            BladeHeat.render(stackPose, buffers, item, anchors, model.getParticleIcon(), heat[0], heat[1], now);
        }
        stackPose.popPose();
    }

    /**
     * How far the heat has run up the blade (0 grip, 1 tip) and how hot it is (0 to 1, where
     * 1 is white): the brand heats it for one cut; the reverb ignites it, keeps it hot with a
     * swell on every burn and lets it die when the window closes.
     */
    private static float[] heat(double now, LocalPlayer player, float partialTick) {
        float front = 1, hot = 0;
        for (Swing swing : SWINGS) {
            float t = swing.time(now);
            if (BRAND.equals(swing.kind) && t < 420) {
                front = Math.min(1, t / 70);
                hot = Math.max(hot, t < 150 ? smooth(t / 40) : 1 - smooth((t - 150) / 270));
            } else if (REVERB.equals(swing.kind) && t < 300) {
                // Four steps from grip to tip, 75 ms each.
                float steps = t / 75;
                front = Math.min(1, ((int) steps + smooth(steps - (int) steps)) / 4);
                hot = Math.max(hot, 0.45f + 0.55f * t / 300);
            }
        }
        boolean lit = LavaKatanaReverbClientState.isActive(player);
        if (lit) {
            float ms = LavaKatanaReverbClientState.elapsedMs(player.getId(), partialTick);
            float settle = ms < 300 ? 1 : 0.55f + 0.45f * (float) Math.exp(-(ms - 300) / 220);
            float swell = 0.3f * (float) Math.exp(-(ms % 500) / 150);
            hot = Math.max(hot, Math.min(1, settle + swell));
            reverbOutHeat = hot;
        } else if (reverbLit) {
            reverbOutAt = now;
        }
        reverbLit = lit;
        if (!lit && now - reverbOutAt < 260) hot = Math.max(hot, reverbOutHeat * (1 - (float) (now - reverbOutAt) / 260));
        return new float[]{front, hot};
    }

    private static float smooth(float x) {
        float t = Math.max(0, Math.min(1, x));
        return t * t * (3 - 2 * t);
    }

    /** Pose shown at {@code now}: the newest cut, or rest once it has played out. */
    private static BladeMotion.Pose pose(double now) {
        BladeMotion m = motion;
        if (SWINGS.isEmpty()) return m.rest;
        Swing swing = SWINGS.get(SWINGS.size() - 1);
        float t = swing.time(now);
        return t >= swing.clip.length() ? m.rest : swing.pose(m, t);
    }

    /** Rises from below the frame with a slight overshoot, like drawing a sword. */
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
        reverbLit = false;
        reverbOutAt = Double.NEGATIVE_INFINITY;
    }

    private static final class Swing {
        final BladeMotion.Clip clip;
        /** "cut" for a basic attack, otherwise the skill id. */
        final String kind;
        final double start;
        final BladeMotion.Pose from;
        @Nullable PixelSlash slash;
        boolean stopped;
        private double freezeStart = -1, freezeLength, frozen;

        Swing(BladeMotion.Clip clip, String kind, double start, BladeMotion.Pose from) {
            this.clip = clip;
            this.kind = kind;
            this.start = start;
            this.from = from;
        }

        /** Clip time: wall time since the click, less any hit-stop. */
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
            return slash == null ? t > clip.length() : t > Math.max(clip.length(), slash.endTime());
        }

        void close() {
            if (slash != null) slash.close();
            slash = null;
        }
    }
}
