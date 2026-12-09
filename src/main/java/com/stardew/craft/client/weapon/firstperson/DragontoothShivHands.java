package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.WeaponSkillAnimationClient;
import com.stardew.craft.client.weapon.DragontoothShivBreathClientState;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.ShivHitBurst;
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
 * First-person dragontooth shiv: our own forearm and the shiv. Clicks play a low and a high fang
 * stab, each shooting a hooked fang that bites where it lands, then a backhand rake of three claw
 * lines. The stab skill plunges, twists and rips out; the breath skill holds the blade at the mouth
 * and blows, and while the breath lasts a small purple flame burns on the tip. Like the other
 * sample weapons it draws the hand itself and only changes what is shown.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class DragontoothShivHands {
    private static final ResourceLocation MOTION = new ResourceLocation(StardewCraft.MODID,
            "weapon_motion/dragontooth_shiv.json");
    private static final float EQUIP_MS = 220;
    /** Skill ids as the server sends them, and the clips that play them. */
    public static final String STAB = "dragontooth_shiv_stab", BREATH = "dragontooth_shiv_breath";
    public static final String STAB_CLIP = "fang_stab", BREATH_CLIP = "shiv_breath";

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

    private DragontoothShivHands() {}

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
            event.registerReloadListener((ResourceManagerReloadListener) DragontoothShivHands::load);
        }
    }

    private static void load(ResourceManager manager) {
        clear();
        motion = manager.getResource(MOTION).map(resource -> {
            try (var reader = resource.openAsReader()) {
                return BladeMotion.parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception error) {
                StardewCraft.LOGGER.error("Could not read {}; the dragontooth shiv keeps Minecraft's hand", MOTION, error);
                return null;
            }
        }).orElse(null);
    }

    public static boolean isShiv(ItemStack stack) {
        return stack.getItem() instanceof IStardewWeapon weapon && "dragontooth_shiv".equals(weapon.getWeaponId());
    }

    /** True while this handler draws the first-person hand, so the player's own hits go there too. */
    public static boolean drawsHand() {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        return player != null && motion != null && mc.options.getCameraType().isFirstPerson()
                && mc.getCameraEntity() == player && !player.isScoping() && !mc.options.hideGui
                && !player.isSleeping() && !player.isSpectator()
                && isShiv(player.getMainHandItem());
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
        boolean skill = STAB_CLIP.equals(clip.name()) || BREATH_CLIP.equals(clip.name());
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

    /** A skill animation of the local player arrived: the stab or the breath clip starts now. */
    public static void skill(String skillId) {
        var mc = Minecraft.getInstance();
        BladeMotion m = motion;
        LocalPlayer player = mc.player;
        if (m == null || mc.level == null || player == null || !isShiv(player.getMainHandItem())) return;
        BladeMotion.Clip clip = m.skill(STAB.equals(skillId) ? STAB_CLIP : BREATH.equals(skillId) ? BREATH_CLIP : "");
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
        double now = mc.level.getGameTime() * 50.0;
        Iterator<Swing> it = SWINGS.iterator();
        while (it.hasNext()) {
            Swing swing = it.next();
            if (swing.finished(now) && (swing != SWINGS.get(SWINGS.size() - 1) || swing.time(now) > swing.clip.length() + 1000)) {
                swing.close();
                it.remove();
            }
        }
        if (!isShiv(player.getMainHandItem()) || WeaponSkillAnimationClient.getProgress(0) >= 0) return;
        // A skill keeps the hand until its cut is done; the breath, which cuts nothing, until it ends.
        Swing last = SWINGS.isEmpty() ? null : SWINGS.get(SWINGS.size() - 1);
        if (last != null && (STAB_CLIP.equals(last.clip.name()) || BREATH_CLIP.equals(last.clip.name()))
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
        if (!isShiv(stack)) {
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
        // Back to front: the trails, the hits they landed, then arm and tooth.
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
            ShivHitBurst.renderHand(stackPose, buffers, mc.gameRenderer.getMainCamera(), now, fovScale);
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
            float grow = flameGrow(player, now);
            if (grow > 0) {
                Vector3f tip = BladeRig.point(item, anchors.tip());
                tipFlame(stackPose.last().pose(), buffers, tip, new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), FLAME_SCALE,
                        now, grow);
            }
        }
        stackPose.popPose();
    }

    /** How wide the tip flame is drawn in the hand, as a fraction of 16 texels a block. */
    private static final float FLAME_SCALE = 0.2f;
    @Nullable private static PixelCanvas flame;

    /**
     * How tall the tip flame has grown while {@code holder}'s breath lasts: it lights as the breath
     * clip blows, burns at full height, and shrinks away over the last 300 ms.
     */
    public static float flameGrow(net.minecraft.world.entity.player.Player holder, double now) {
        if (!DragontoothShivBreathClientState.isActive(holder)) return 0;
        int total = 120, left = DragontoothShivBreathClientState.getRemainingTicks(holder);
        double since = (total - left) * 50.0 + (now % 50);
        return (float) Math.max(0, Math.min(1, Math.min((since - 200) / 130, left * 50.0 / 300)));
    }

    /**
     * The flame on the tip at {@code tip}, standing up the screen; {@code right} and {@code up} are
     * unit screen axes and {@code scale} its width over 16 texels a block.
     */
    public static void tipFlame(Matrix4f m, MultiBufferSource buffers, Vector3f tip, Vector3f right, Vector3f up,
            float scale, double now, float grow) {
        if (flame == null) flame = PixelCanvas.obtain(ShivPixels.FLAME_W, ShivPixels.FLAME_H);
        int frame = (int) Math.floor(now / 40) * 40 + Math.round(grow * 20) * 7919;
        if (frame != flame.frame) {
            flame.frame = frame;
            flame.grid.clear();
            ShivPixels.tipFlame(flame.grid, now, grow, 1);
            flame.upload(flame.grid, ShivPixels.PAL);
        }
        // The bottom row sits on the tip.
        float half = ShivPixels.FLAME_W / PixelCanvas.TEXELS_PER_BLOCK / 2 * scale;
        Vector3f c = new Vector3f(up).mul(half * ShivPixels.FLAME_H / ShivPixels.FLAME_W - 0.1f * scale).add(tip);
        flame.billboard(buffers, m, c, right, up, scale);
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
