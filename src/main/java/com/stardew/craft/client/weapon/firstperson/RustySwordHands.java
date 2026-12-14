package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.glow.RustHitBurst;
import com.stardew.craft.client.weapon.glow.RustFlakeFx;
import com.stardew.craft.client.weapon.glow.RustSkillFx;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * First-person rusty sword: our own forearm and the sword. Clicks play a hack, a dragging
 * backhand and an overhead chop; the tetanus strike is a short hard stab, stuck, sawn and torn out. Like the other sample weapons it draws the hand itself and only
 * changes what is shown.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class RustySwordHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/rusty_sword.json");
    private static final float EQUIP_MS = 220;
    /** Skill ids as the server sends them; each plays the clip of the same name. */
    public static final String STRIKE = "tetanus_strike";

    static boolean isSkill(String clip) {
        return STRIKE.equals(clip);
    }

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
    private static double chargeAt = Double.NEGATIVE_INFINITY;

    private RustySwordHands() {}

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
            event.registerReloadListener((ResourceManagerReloadListener) RustySwordHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the rusty sword keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isSword(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "rusty_sword".equals(weapon.getWeaponId());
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
    public record Contact(float delay, Vector2f screen, String clip) {}

    /**
     * A hit by the local player was confirmed: holds the cut that landed it and says how long until
     * the blade gets there and how it crossed the screen. {@code clipName} is the skill clip the hit
     * belongs to, or empty for a basic attack.
     */
    @Nullable
    public static Contact contact(String clipName, boolean critical) {
        var mc = Minecraft.getInstance();
        if (motion == null || mc.level == null || SWINGS.isEmpty()) return null;
        Swing swing = com.stardew.craft.port.PortJava.getLast(SWINGS);
        BladeMotion.Clip clip = swing.clip;
        boolean skill = isSkill(clip.name());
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
        return new Contact(Math.max(0, clip.contact() - t), screen, clip.name());
    }

    /** A skill of the local player arrived: play its clip. */
    public static void skill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (m == null || mc.level == null || player == null || !isSword(player.getMainHandItem())) return;
        if (!isSkill(skillId)) return;
        BladeMotion.Clip clip = m.skill(skillId);
        if (clip == null) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        add(mc, player, new Swing(clip, now, pose(now)));
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) RustFlakeFx.swing(3, now + clip.cutEnd());
        chargeAt = now;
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
            if (swing.finished(now) && (swing != com.stardew.craft.port.PortJava.getLast(SWINGS) || swing.time(now) > swing.clip.length() + 1000)) {
                swing.close();
                it.remove();
            }
        }
        if (!isSword(player.getMainHandItem()) || WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        // A skill keeps the hand until its cut is done.
        Swing last = SWINGS.isEmpty() ? null : com.stardew.craft.port.PortJava.getLast(SWINGS);
        if (last != null && isSkill(last.clip.name())
                && last.time(now) < (last.clip.cutEnd() > 0 ? last.clip.cutEnd() + 60 : last.clip.length())) return;
        // swing() resets swingTime to -1; the player tick that follows brings it to 0.
        if (player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND) {
            BladeMotion m = motion;
            combo = now - lastStart < m.comboResetMs ? (combo + 1) % m.clips.size() : 0;
            lastStart = now;
            add(mc, player, new Swing(m.clips.get(combo), now, pose(now)));
            swingSound(player, combo);
            if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) RustFlakeFx.swing(combo % 3, now + m.clips.get(combo).cutEnd());
        }
    }

    /** The old blade rattles as it goes; the rising cut adds a rasp of rust. */
    private static void swingSound(LocalPlayer player, int move) {
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float[] pitch = {0.72f, 0.8f, 0.66f};
        player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(), SoundEvents.CHAIN_STEP,
                SoundSource.PLAYERS, 0.35f, pitch[move % 3] + player.getRandom().nextFloat() * 0.06f, false);
        if (move % 3 == 2) player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(),
                SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.16f, 0.9f, false);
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
        while (SWINGS.size() > 5) com.stardew.craft.port.PortJava.removeFirst(SWINGS).close();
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
            RustHitBurst.renderHand(stackPose, buffers, mc.gameRenderer.getMainCamera(), now, fovScale);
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
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get() && now - chargeAt <= 600) {
            // The sword first, so the specks land on its face
            if (buffers instanceof MultiBufferSource.BufferSource src) src.endBatch();
            RustSkillFx.charge(buffers, stackPose.last().pose(), item, now - chargeAt);
        }
        stackPose.popPose();
    }

    private static BladeMotion.Pose pose(double now) {
        BladeMotion m = motion;
        if (SWINGS.isEmpty()) return m.rest;
        Swing swing = com.stardew.craft.port.PortJava.getLast(SWINGS);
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
