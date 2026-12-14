package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.DragonCutlassVisuals;
import com.stardew.craft.client.weapon.LavaKatanaReverbClientState;
import com.stardew.craft.client.weapon.MeleeWeaponVisuals;
import com.stardew.craft.client.weapon.glow.FemurGround;
import com.stardew.craft.combat.WeaponMeleeProfile;
import com.stardew.craft.item.weapon.IStardewWeapon;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The three sample weapons seen from outside: the holder's own model, the held weapon, its pixel
 * trails and charge light, for other players and for ourselves in the third-person camera.
 *
 * <p>It plays the same motion clips as the first-person hands. Those clips keep the palm near one
 * spot and swing the blade around it, which reads as a wrist flick from outside, so here the
 * blade tip leads: the whole arm points where the first-person tip is, seen from the shoulder,
 * and the weapon carries on from the fist between that line and the clip's own blade direction.
 * The upper body turns toward the side the hand swings to and bows when the hand drops low. A
 * clip blends in from the vanilla hold and back out over its recovery.
 *
 * <p>Body space: feet at the origin, y up, facing -z, the holder's right on +x. It is the player
 * model's space after the renderer's flip, so the world sees it turned by the body's yaw.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class ThirdPersonBlade {
    private static final float SCALE = 0.9375f, PX = SCALE / 16, EYE = 1.62f, MODEL_DROP = 1.501f;
    private static final Vector3f SHOULDER = new Vector3f(5 * PX, 22 * PX, 0), OFF_SHOULDER = new Vector3f(-5 * PX, 22 * PX, 0),
            HIP = new Vector3f(0, 12 * PX, 0), NECK = new Vector3f(0, 24 * PX, 0);
    private static final float REST_TILT = (float) Math.toRadians(18);
    /** The vanilla hold: the arm hangs 18 degrees forward, the weapon points forward and up. */
    private static final Vector3f REST_REACH = new Vector3f(0, -(float) Math.cos(REST_TILT), -(float) Math.sin(REST_TILT)),
            REST_AIM = new Vector3f(0, 0.6f, -0.8f), REST_EDGE = new Vector3f(0, -0.8f, -0.6f);
    /** The arm points a little below and ahead of the tip; the weapon goes 40% of the way to the clip's blade. */
    private static final float ARM_DOWN = 0.4f, ARM_FORWARD = 0.2f, WRIST = 0.4f;
    private static final float SLAM_PITCH = (float) Math.toRadians(36), MAX_PITCH = (float) Math.toRadians(25),
            MAX_YAW = (float) Math.toRadians(50);
    private static final float CANCEL_MS = 250;
    private static final double RANGE_SQR = 48 * 48;
    private static final Matrix3f FLIP = new Matrix3f().scaling(-1, -1, 1), MIRROR = new Matrix3f().scaling(-1, 1, 1);
    private static final String SLAM = "femur_slam", THRUST = "carving_thrust", CRIT = "carving_thrust_crit";
    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    @Nullable private static ClientLevel activeLevel;

    private ThirdPersonBlade() {}

    /** One moment of a holder, right-handed in body space; {@code upper} turns the torso about the hip. */
    private record Rig(Matrix4f item, Matrix3f arm, Vector3f shoulder, Matrix4f upper, float twist) {}

    private record State(Swing swing, BladeMotion.Pose pose, float weight, float t) {}

    private record Frame(Track track, BladeMotion motion, State state, Rig rig, BladeRig.Anchors anchors) {}

    // ---- input ----

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        double now = mc.level.getGameTime() * 50.0;
        Iterator<Map.Entry<Integer, Track>> it = TRACKS.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (!(mc.level.getEntity(entry.getKey()) instanceof Player p) || !entry.getValue().weapon.equals(weapon(p))) {
                entry.getValue().close();
                it.remove();
            }
        }
        for (Player player : mc.level.players()) {
            if (player.distanceToSqr(mc.player) > RANGE_SQR) continue;
            String weapon = weapon(player);
            BladeMotion m = weapon == null ? null : motion(weapon);
            if (m == null) continue;
            Track track = TRACKS.computeIfAbsent(player.getId(), id -> new Track(weapon));
            track.prune(now);
            Swing last = track.swings.peekLast();
            if ("femur".equals(weapon)) {
                boolean slamming = last != null && last.cancelAt < 0 && SLAM.equals(last.clip.name());
                if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND) {
                    // The charge clock is the item use; a new hold starts the clip from its first frame.
                    double start = (mc.level.getGameTime() - player.getTicksUsingItem()) * 50.0;
                    BladeMotion.Clip clip = m.skill(SLAM);
                    if (clip != null && (!slamming || Math.abs(last.start - start) > 120)) {
                        track.add(player, m, clip, SLAM, start, now, 0, 0);
                    }
                    continue;
                }
                if (slamming && last.time(now) < FemurCharge.CHARGE - 50) {
                    last.cancel(now);
                    continue;
                }
            }
            if (last != null && last.busy(now)) continue;
            // swing() resets swingTime to -1; the entity tick that follows brings it to 0.
            if (player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND) {
                // The iron edge swings its strike while the steel spine stance is ready
                String strike = "iron_edge".equals(weapon) ? IronEdgeHands.strike(player) : null;
                BladeMotion.Clip fury = strike == null ? null : m.skill(strike);
                if (fury != null) {
                    track.add(player, m, fury, strike, now, now, 0, 0);
                    track.combo = -1;
                    continue;
                }
                track.combo = now - track.lastStart < m.comboResetMs ? (track.combo + 1) % m.clips.size() : 0;
                track.lastStart = now;
                track.add(player, m, m.clips.get(track.combo), "", now, now, 0, 0);
            }
        }
    }

    /** A skill animation arrived for any holder of a sample weapon. */
    public static void skill(int entityId, String weapon, String skillId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entityId) instanceof Player player) || !weapon.equals(weapon(player))) return;
        BladeMotion m = motion(weapon);
        if (m == null) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Track track = TRACKS.computeIfAbsent(entityId, id -> new Track(weapon));
        Swing last = track.swings.peekLast();
        switch (weapon) {
            case "lava_katana" -> {
                BladeMotion.Clip clip = m.skill(LavaKatanaHands.BRAND.equals(skillId) ? "brand"
                        : LavaKatanaHands.REVERB.equals(skillId) ? "reverb" : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "femur" -> {
                if (!SLAM.equals(skillId)) return;
                if (last != null && last.cancelAt < 0 && SLAM.equals(last.clip.name()) && last.time(now) < last.clip.length()) return;
                BladeMotion.Clip clip = m.skill(SLAM);
                if (clip == null) return;
                // The charge went unseen: start at full charge.
                track.add(player, m, clip, SLAM, now - FemurCharge.CHARGE, now, FemurCharge.CHARGE, 0);
            }
            case "dragontooth_cutlass" -> {
                BladeMotion.Clip clip = m.skill(DragonCutlassHands.THRUST.equals(skillId) ? DragonCutlassHands.THRUST_CLIP
                        : DragonCutlassHands.JUDGEMENT.equals(skillId) ? DragonCutlassHands.JUDGEMENT_CLIP : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "dragontooth_shiv" -> {
                BladeMotion.Clip clip = m.skill(DragontoothShivHands.STAB.equals(skillId) ? DragontoothShivHands.STAB_CLIP
                        : DragontoothShivHands.BREATH.equals(skillId) ? DragontoothShivHands.BREATH_CLIP : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "galaxy_sword" -> {
                BladeMotion.Clip clip = m.skill(GalaxySwordHands.RIFT.equals(skillId) ? GalaxySwordHands.RIFT_CLIP
                        : GalaxySwordHands.JUDGEMENT.equals(skillId) ? GalaxySwordHands.JUDGEMENT_CLIP : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "crystal_dagger" -> {
                if (!CrystalDaggerHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "wicked_kris" -> {
                if (!WickedKrisHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "rusty_sword" -> {
                if (!RustySwordHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "steel_smallsword" -> {
                if (!SteelSmallswordHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "silver_saber" -> {
                if (!SilverSaberHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "iron_edge" -> {
                if (!IronEdgeHands.BRACE.equals(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "iron_dirk" -> {
                if (!IronDirkHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "dwarf_dagger" -> {
                if (!DwarfDaggerHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "shadow_dagger" -> {
                if (!ShadowDaggerHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "burglars_shank" -> {
                if (!BurglarHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "wind_spire" -> {
                if (!WindSpireHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "dwarf_sword" -> {
                if (!DwarfHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "steel_falchion" -> {
                if (!FalchionHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "insect_head" -> {
                if (!InsectHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "claymore" -> {
                if (!ClaymoreHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "bone_sword" -> {
                if (!BoneSwordHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "meowmere" -> {
                if (!MeowmereHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "cutlass" -> {
                if (!CutlassHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "pirate_sword" -> {
                if (!PirateSwordHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "wooden_blade" -> {
                if (!WoodenBladeHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "tempered_broadsword" -> {
                if (!TemperedBroadswordHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "dark_sword" -> {
                if (!DarkSwordHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "ossified_blade" -> {
                if (!OssifiedBladeHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "obsidian_edge" -> {
                if (!ObsidianEdgeHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "templars_blade" -> {
                if (!TemplarBladeHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "holy_blade" -> {
                if (!HolyBladeHands.isSkill(skillId)) return;
                BladeMotion.Clip clip = m.skill(skillId);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "elf_blade" -> {
                if (!ElfBladeHands.CAST.equals(skillId)) return;
                BladeMotion.Clip clip = m.skill(ElfBladeHands.CAST_CLIP);
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "forest_sword" -> {
                // The ready starts the clip; the release three ticks later lands on it.
                if (!ForestSwordHands.READY.equals(skillId) && !ForestSwordHands.BLESS.equals(skillId)) return;
                if (ForestSwordHands.BLESS.equals(skillId) && last != null && last.cancelAt < 0
                        && ForestSwordHands.BLESS_CLIP.equals(last.clip.name()) && last.time(now) < 400) return;
                BladeMotion.Clip clip = m.skill(ForestSwordHands.BLESS_CLIP);
                if (clip == null) return;
                track.add(player, m, clip, ForestSwordHands.BLESS, now, now, 0, 0);
            }
            case "neptunes_glaive" -> {
                BladeMotion.Clip clip = m.skill(NeptuneGlaiveHands.MARK.equals(skillId) ? NeptuneGlaiveHands.MARK_CLIP
                        : NeptuneGlaiveHands.ANCHOR.equals(skillId) ? NeptuneGlaiveHands.ANCHOR_CLIP : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "infinity_blade" -> {
                BladeMotion.Clip clip = m.skill(InfinityBladeHands.EVOLVE.equals(skillId) ? InfinityBladeHands.EVOLVE_CLIP
                        : InfinityBladeHands.COLLAPSE.equals(skillId) ? InfinityBladeHands.COLLAPSE_CLIP : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "broken_trident" -> {
                // The ready or the first stab starts the three-stab clip; later stabs land on it.
                if (BrokenTridentHands.REEL.equals(skillId)) {
                    BladeMotion.Clip clip = m.skill(BrokenTridentHands.REEL_CLIP);
                    if (clip != null) track.add(player, m, clip, skillId, now, now, 0, 0);
                    return;
                }
                boolean running = last != null && last.cancelAt < 0 && BrokenTridentHands.STAB_CLIP.equals(last.clip.name())
                        && last.time(now) < last.clip.length() - 60;
                if (running) return;
                BladeMotion.Clip clip = m.skill(BrokenTridentHands.STAB_CLIP);
                if (clip != null) track.add(player, m, clip, BrokenTridentHands.STAB, now, now, 0, 0);
            }
            case "galaxy_dagger" -> {
                // The ready or the first stab starts the three-stab clip; later stabs land on it.
                if (GalaxyDaggerHands.LEAP.equals(skillId)) {
                    BladeMotion.Clip clip = m.skill(GalaxyDaggerHands.LEAP_CLIP);
                    if (clip != null) track.add(player, m, clip, skillId, now, now, 0, 0);
                    return;
                }
                boolean running = last != null && last.cancelAt < 0 && GalaxyDaggerHands.STAB_CLIP.equals(last.clip.name())
                        && last.time(now) < last.clip.length() - 60;
                if (running) return;
                BladeMotion.Clip clip = m.skill(GalaxyDaggerHands.STAB_CLIP);
                if (clip == null) return;
                track.add(player, m, clip, GalaxyDaggerHands.STAB, now, now, 0, 0);
            }
            case "yeti_tooth" -> {
                BladeMotion.Clip clip = m.skill(YetiToothHands.MARK.equals(skillId) ? YetiToothHands.MARK_CLIP
                        : YetiToothHands.SPINE.equals(skillId) ? YetiToothHands.SPINE_CLIP : "");
                if (clip == null) return;
                track.add(player, m, clip, skillId, now, now, 0, 0);
            }
            case "carving_knife" -> {
                boolean running = last != null && (THRUST.equals(last.clip.name()) || CRIT.equals(last.clip.name()))
                        && last.time(now) < 450;
                if (MeleeWeaponVisuals.CARVING_READY.equals(skillId) || MeleeWeaponVisuals.CARVING_STRIKE.equals(skillId)) {
                    BladeMotion.Clip clip = m.skill(THRUST);
                    if (running || clip == null) return;
                    track.add(player, m, clip, skillId, now, now, 0, 0);
                } else if (MeleeWeaponVisuals.CARVING_BONUS.equals(skillId)) {
                    BladeMotion.Clip crit = m.skill(CRIT);
                    if (crit == null || running && CRIT.equals(last.clip.name())) return;
                    // The crit clip is the thrust clip until the bonus: carry on at the same clip time
                    // and leave the stabs already drawn to the swing that drew them.
                    float t = running ? last.time(now) : 0;
                    int first = 0;
                    if (running) while (first < crit.strikes().size() && !"bar".equals(crit.strikes().get(first).mark())) first++;
                    track.add(player, m, crit, skillId, now - t, now, t, first);
                } else {
                    return;
                }
            }
            default -> {
                return;
            }
        }
        track.combo = -1;
        track.lastStart = Double.NEGATIVE_INFINITY;
    }

    /** A hit by {@code casterId} was confirmed: its newest blow holds for its hit-stop. */
    public static void hit(int casterId) {
        Minecraft mc = Minecraft.getInstance();
        Track track = TRACKS.get(casterId);
        if (mc.level == null || track == null || track.swings.isEmpty()) return;
        double now = now(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Swing swing = track.swings.getLast();
        float t = swing.time(now);
        BladeMotion.Clip clip = swing.clip;
        if (clip.strikes().isEmpty()) {
            if ((swing.stopped & 1) != 0 || t < clip.cutStart() - 40 || t > clip.cutEnd() + 200) return;
            swing.stopped |= 1;
            if (clip.hitStop() > 0) swing.freeze(now + Math.max(0, clip.contact() - t), clip.hitStop());
            return;
        }
        int best = -1;
        float gap = 200;
        for (int i = 0; i < clip.strikes().size(); i++) {
            float d = Math.abs(clip.strikes().get(i).contact() - t);
            if ((swing.stopped & 1 << i) == 0 && d < gap) {
                gap = d;
                best = i;
            }
        }
        if (best < 0) return;
        swing.stopped |= 1 << best;
        BladeMotion.Strike strike = clip.strikes().get(best);
        if (strike.hitStop() > 0) swing.freeze(now + Math.max(0, strike.contact() - t), strike.hitStop());
    }

    // ---- model, held item ----

    /** Models this class posed last, to hand back cleanly once the clip ends. */
    private static final Map<HumanoidModel<?>, Boolean> POSED = new java.util.WeakHashMap<>();

    /** Poses the holder's model; false when no sample-weapon clip is playing. Runs after vanilla setupAnim. */
    public static boolean applyBody(HumanoidModel<?> model, LivingEntity entity, float partial) {
        Frame f = frame(entity, partial);
        if (f == null) {
            // Vanilla setupAnim never resets roll or the head and body x/z, and the model is shared by every holder.
            if (POSED.remove(model) != null) {
                for (ModelPart part : new ModelPart[] {model.head, model.body}) {
                    part.zRot = 0;
                    part.x = 0;
                    part.z = 0;
                }
                model.hat.copyFrom(model.head);
            }
            return false;
        }
        POSED.put(model, Boolean.TRUE);
        boolean left = entity.getMainArm() == HumanoidArm.LEFT;
        Rig r = f.rig;
        Matrix3f torso = r.upper.get3x3(new Matrix3f());
        Matrix3f arm = new Matrix3f(r.arm).mul(FLIP); // basis -> turn from the hanging arm
        Matrix3f off = new Matrix3f(torso).rotateX(-0.5f * r.twist).rotateZ(-0.06f);
        Vector3f neck = r.upper.transformPosition(new Vector3f(NECK));
        Vector3f offShoulder = r.upper.transformPosition(new Vector3f(OFF_SHOULDER));
        Vector3f shoulder = new Vector3f(r.shoulder);
        if (left) {
            for (Matrix3f m : new Matrix3f[] {torso, arm, off}) m.set(new Matrix3f(MIRROR).mul(m).mul(MIRROR));
            neck.x = -neck.x;
            offShoulder.x = -offShoulder.x;
            shoulder.x = -shoulder.x;
        }
        // Only the look that vanilla set this frame: our own roll from the last frame must not build up.
        Matrix3f head = new Matrix3f().rotationZYX(0, model.head.yRot, model.head.xRot);
        set(model.body, neck, toModel(torso));
        set(model.head, neck, toModel(torso).mul(head));
        set(left ? model.leftArm : model.rightArm, shoulder, toModel(arm));
        set(left ? model.rightArm : model.leftArm, offShoulder, toModel(off));
        model.hat.copyFrom(model.head);
        return true;
    }

    /** Draws the held sample weapon where the clip puts it; false leaves the vanilla item to the layer. */
    public static boolean renderItem(LivingEntity entity, ItemStack stack, HumanoidArm arm, PoseStack pose,
            MultiBufferSource buffers, int light) {
        if (arm != entity.getMainArm() || stack != entity.getMainHandItem()) return false;
        Minecraft mc = Minecraft.getInstance();
        Frame f = frame(entity, com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        if (f == null) return false;
        boolean left = arm == HumanoidArm.LEFT;
        pose.pushPose();
        // Undo the renderer's model transform: back into body space.
        pose.translate(0, MODEL_DROP, 0);
        pose.scale(1 / SCALE, 1 / SCALE, 1 / SCALE);
        pose.scale(-1, -1, 1);
        Matrix4f item = left ? BladeRig.mirrored(f.rig.item) : f.rig.item;
        // The shiv's breath flame, on the tip as drawn here.
        if ("dragontooth_shiv".equals(f.track.weapon) && entity instanceof Player holder) {
            com.stardew.craft.client.weapon.DragontoothShivVisuals.tipFlame(new Matrix4f(pose.last().pose()),
                    BladeRig.point(item, f.anchors.tip()), holder, buffers);
        }
        pose.mulPoseMatrix(item);
        var model = mc.getItemRenderer().getModel(stack, entity.level(), entity, entity.getId());
        mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, left, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        if ("pirate_sword".equals(f.track.weapon))
            com.stardew.craft.client.weapon.PirateSwordVisuals.blade(new Matrix4f(pose.last().pose()), entity, buffers);
        if ("wooden_blade".equals(f.track.weapon))
            com.stardew.craft.client.weapon.WoodenBladeVisuals.blade(new Matrix4f(pose.last().pose()), entity, buffers);
        if ("iron_edge".equals(f.track.weapon))
            com.stardew.craft.client.weapon.IronEdgeVisuals.blade(new Matrix4f(pose.last().pose()), entity, buffers);
        pose.popPose();
        return true;
    }

    // ---- trails and light ----

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || TRACKS.isEmpty() || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = now(partial);
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        var buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        try {
            for (var entry : TRACKS.entrySet()) {
                if (!(mc.level.getEntity(entry.getKey()) instanceof LivingEntity holder) || holder.isInvisible()) continue;
                // In our own first-person view the hands draw all of this.
                if (holder == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
                Track track = entry.getValue();
                BladeMotion m = motion(track.weapon);
                if (m == null) continue;
                Vec3 at = holder.getPosition(partial);
                float body = Mth.rotLerp(partial, holder.yBodyRotO, holder.yBodyRot);
                Quaternionf turn = Axis.YP.rotationDegrees(180 - body);
                Quaternionf back = new Quaternionf(turn).conjugate();
                ViewBasis.set(back.transform(new Vector3f(right)), back.transform(new Vector3f(up)));
                pose.pushPose();
                pose.translate(at.x - eye.x, at.y - eye.y + (holder.isCrouching() ? -0.125 : 0), at.z - eye.z);
                pose.mulPose(turn);
                for (Swing swing : track.swings) {
                    if (swing.trail == null) continue;
                    float t = swing.time(now);
                    swing.trail.renderGlow(pose, buffers, t);
                    swing.trail.render(pose, buffers, t);
                }
                Frame f = frame(holder, partial);
                if (f != null) drawCharge(pose, buffers, holder, f, now);
                pose.popPose();
                if (f != null && "dragontooth_cutlass".equals(track.weapon)) feedCutlass(holder, f, at, turn, now);
                if (f != null && "broken_trident".equals(track.weapon)) feedTrident(holder, f, at, turn, now);
                ViewBasis.set(right, up);
                if (f != null && SLAM.equals(f.state.swing.clip.name()) && f.state.t < 1420 && holder.onGround()) {
                    Vec3 look = Vec3.directionFromRotation(0, holder.getViewYRot(partial));
                    BlockPos below = BlockPos.containing(at.x, at.y - 0.05, at.z);
                    int ground = mc.level.getBlockState(below).getMapColor(mc.level, below).col;
                    FemurGround.chargeDust(buffers, pose.last().pose(),
                            new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z)),
                            new Vector3f((float) look.x, 0, (float) look.z).normalize(), right, up, f.state.t,
                            FemurCharge.CHARGE, FemurGround.shades(ground));
                }
            }
        } finally {
            ViewBasis.reset();
        }
    }

    /** The trident's fish and line live in the world: hand them the three tine points as drawn here. */
    private static void feedTrident(LivingEntity holder, Frame f, Vec3 at, Quaternionf turn, double now) {
        Matrix4f item = holder.getMainArm() == HumanoidArm.LEFT ? BladeRig.mirrored(f.rig.item) : f.rig.item;
        Vec3 base = at.add(0, holder.isCrouching() ? -0.125 : 0, 0);
        Vec3[] tines = new Vec3[3];
        for (int i = 0; i < 3; i++) {
            Vector3f p = turn.transform(BladeRig.point(item, new Vector3f(BrokenTridentHands.TINES[i])));
            tines[i] = base.add(p.x, p.y, p.z);
        }
        com.stardew.craft.client.weapon.glow.TridentSkillFx.feedTines(holder.getId(), tines, now);
    }

    /** The cutlass skills' breath and fan live in the world: hand them the blade as drawn here. */
    private static void feedCutlass(LivingEntity holder, Frame f, Vec3 at, Quaternionf turn, double now) {
        String clip = f.state.swing.clip.name();
        float t = f.state.t;
        if (DragonCutlassHands.THRUST_CLIP.equals(clip) && t < f.state.swing.clip.length()) {
            Matrix4f item = holder.getMainArm() == HumanoidArm.LEFT ? BladeRig.mirrored(f.rig.item) : f.rig.item;
            Vector3f tip = turn.transform(BladeRig.point(item, f.anchors.tip()));
            Vector3f grip = turn.transform(BladeRig.point(item, f.anchors.grip()));
            Vec3 base = at.add(0, holder.isCrouching() ? -0.125 : 0, 0);
            Vec3 tipWorld = base.add(tip.x, tip.y, tip.z);
            DragonCutlassVisuals.feedThrust(holder.getId(), t, tipWorld,
                    new Vec3(tip.x - grip.x, tip.y - grip.y, tip.z - grip.z).normalize(), now);
        } else if (DragonCutlassHands.JUDGEMENT_CLIP.equals(clip)) {
            DragonCutlassVisuals.feedFan(holder.getId(), t, now);
        }
    }

    /** The femur's charge and the katana's blade heat, over the weapon drawn in the entity pass. */
    private static void drawCharge(PoseStack pose, MultiBufferSource buffers, LivingEntity holder, Frame f, double now) {
        boolean left = holder.getMainArm() == HumanoidArm.LEFT;
        Matrix4f item = left ? BladeRig.mirrored(f.rig.item) : f.rig.item;
        Swing swing = f.state.swing;
        var icon = Minecraft.getInstance().getItemRenderer().getModel(holder.getMainHandItem(), holder.level(), holder, 0)
                .getParticleIcon();
        if (SLAM.equals(swing.clip.name()) && swing.cancelAt < 0) {
            Rig full = rig(f.motion, swing.clip.sample(FemurCharge.CHARGE), 1, swing.pitch, swing.yaw, f.anchors);
            Matrix4f fullItem = left ? BladeRig.mirrored(full.item) : full.item;
            FemurCharge.render(pose, buffers, item, f.anchors, icon, f.state.t, BladeRig.point(fullItem, f.anchors.tip()));
        } else if ("lava_katana".equals(f.track.weapon)) {
            float t = f.state.t, front = 1, hot = 0;
            if (LavaKatanaHands.BRAND.equals(swing.kind) && t < 420) {
                front = Math.min(1, t / 70);
                hot = t < 150 ? smooth(t / 40) : 1 - smooth((t - 150) / 270);
            }
            if (holder instanceof Player p && LavaKatanaReverbClientState.isActive(p)) hot = Math.max(hot, 0.8f);
            if (hot > 0.01f) BladeHeat.render(pose, buffers, item, f.anchors, icon, front, hot, now);
        }
    }

    // ---- pose ----

    @Nullable
    private static Frame frame(LivingEntity holder, float partial) {
        Track track = TRACKS.get(holder.getId());
        if (track == null || !track.weapon.equals(weapon(holder)) || holder.isSleeping() || holder.isFallFlying()
                || holder.isVisuallySwimming() || holder.isAutoSpinAttack()) return null;
        BladeMotion m = motion(track.weapon);
        if (m == null) return null;
        double now = now(partial);
        if (track.cachedAt == now) return track.cached;
        State state = track.state(m, now);
        Frame f = null;
        if (state != null) {
            BladeRig.Anchors anchors = anchors(holder, m);
            f = new Frame(track, m, state, rig(m, state.pose, state.weight, state.swing.pitch, state.swing.yaw, anchors), anchors);
        }
        track.cachedAt = now;
        track.cached = f;
        return f;
    }

    private static Rig rig(BladeMotion m, BladeMotion.Pose p, float w, float pitch, float yaw, BladeRig.Anchors anchors) {
        Matrix3f view = new Matrix3f().rotationY(yaw).rotateX(-pitch);
        Vector3f toward = view.transform(new Vector3f(p.aim())).add(0, EYE, 0).sub(SHOULDER).normalize();
        Vector3f reach = new Vector3f(toward).add(0, -ARM_DOWN, -ARM_FORWARD).normalize();
        Vector3f blade = new Vector3f(toward).mul(1 - WRIST).add(view.transform(BladeRig.aim(p)).mul(WRIST)).normalize();
        Vector3f edge = view.transform(new Vector3f(p.edge())).normalize();
        Vector3f hand = new Vector3f(REST_REACH).lerp(reach, w).normalize().mul(10 * PX).add(SHOULDER);
        Vector3f aim = new Vector3f(REST_AIM).lerp(blade, w).normalize();
        Vector3f cut = new Vector3f(REST_EDGE).lerp(edge, w).normalize();
        // The torso turns toward the side the hand swings to and bows when the hand drops low.
        Vector3f d = new Vector3f(hand).sub(SHOULDER);
        float level = (float) Math.hypot(d.x, d.z) / Math.max(1.0E-4f, d.length());
        float twist = Mth.clamp(-0.45f * (float) Math.atan2(d.x, -d.z) * level, -0.6f, 0.6f) * w;
        float lean = Mth.clamp((EYE - 0.62f - hand.y) * 1.1f, 0, 0.5f) * w;
        Matrix4f upper = new Matrix4f().translation(HIP).rotateY(twist).rotateX(-lean).translate(-HIP.x, -HIP.y, -HIP.z);
        Vector3f shoulder = upper.transformPosition(new Vector3f(SHOULDER));
        Vector3f dir = new Vector3f(hand).sub(shoulder).normalize();
        Matrix3f arm = BladeRig.keepY(dir, new Vector3f(aim).negate());
        Vector3f grip = new Vector3f(dir).mul(9.5f * PX).add(shoulder);
        float s = m.itemScale * SCALE;
        Matrix4f item = BladeRig.place(grip, BladeRig.keepZ(new Vector3f(aim).negate(), cut))
                .mul(BladeRig.gripRotation(anchors)).scale(s)
                .translate(-anchors.grip().x, -anchors.grip().y, -anchors.grip().z);
        return new Rig(item, arm, shoulder, upper, twist);
    }

    /** A turn in body space, as the model part's rotation: the flip conjugates it. */
    private static Matrix3f toModel(Matrix3f bodyTurn) {
        return new Matrix3f(FLIP).mul(bodyTurn).mul(FLIP);
    }

    private static void set(ModelPart part, Vector3f bodyPoint, Matrix3f rotation) {
        part.x = -bodyPoint.x / SCALE * 16;
        part.y = (-bodyPoint.y / SCALE + MODEL_DROP) * 16;
        part.z = bodyPoint.z / SCALE * 16;
        Vector3f e = new Matrix4f().set3x3(rotation).getEulerAnglesZYX(new Vector3f());
        part.xRot = e.x;
        part.yRot = e.y;
        part.zRot = e.z;
    }

    // ---- helpers ----

    @Nullable
    static String weapon(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof IStardewWeapon weapon
                && WeaponMeleeProfile.isSample(weapon.getWeaponId()) ? weapon.getWeaponId() : null;
    }

    @Nullable
    private static BladeMotion motion(String weapon) {
        return switch (weapon) {
            case "lava_katana" -> LavaKatanaHands.motion();
            case "carving_knife" -> CarvingKnifeHands.motion();
            case "femur" -> FemurHands.motion();
            case "dragontooth_cutlass" -> DragonCutlassHands.motion();
            case "yeti_tooth" -> YetiToothHands.motion();
            case "dragontooth_shiv" -> DragontoothShivHands.motion();
            case "galaxy_sword" -> GalaxySwordHands.motion();
            case "broken_trident" -> BrokenTridentHands.motion();
            case "galaxy_dagger" -> GalaxyDaggerHands.motion();
            case "infinity_blade" -> InfinityBladeHands.motion();
            case "neptunes_glaive" -> NeptuneGlaiveHands.motion();
            case "forest_sword" -> ForestSwordHands.motion();
            case "elf_blade" -> ElfBladeHands.motion();
            case "holy_blade" -> HolyBladeHands.motion();
            case "templars_blade" -> TemplarBladeHands.motion();
            case "obsidian_edge" -> ObsidianEdgeHands.motion();
            case "ossified_blade" -> OssifiedBladeHands.motion();
            case "dark_sword" -> DarkSwordHands.motion();
            case "tempered_broadsword" -> TemperedBroadswordHands.motion();
            case "crystal_dagger" -> CrystalDaggerHands.motion();
            case "wicked_kris" -> WickedKrisHands.motion();
            case "rusty_sword" -> RustySwordHands.motion();
            case "steel_smallsword" -> SteelSmallswordHands.motion();
            case "wooden_blade" -> WoodenBladeHands.motion();
            case "pirate_sword" -> PirateSwordHands.motion();
            case "cutlass" -> CutlassHands.motion();
            case "meowmere" -> MeowmereHands.motion();
            case "bone_sword" -> BoneSwordHands.motion();
            case "claymore" -> ClaymoreHands.motion();
            case "insect_head" -> InsectHands.motion();
            case "steel_falchion" -> FalchionHands.motion();
            case "dwarf_sword" -> DwarfHands.motion();
            case "iron_dirk" -> IronDirkHands.motion();
            case "wind_spire" -> WindSpireHands.motion();
            case "burglars_shank" -> BurglarHands.motion();
            case "shadow_dagger" -> ShadowDaggerHands.motion();
            case "dwarf_dagger" -> DwarfDaggerHands.motion();
            case "iron_edge" -> IronEdgeHands.motion();
            case "silver_saber" -> SilverSaberHands.motion();
            default -> null;
        };
    }

    private static BladeRig.Anchors anchors(LivingEntity holder, BladeMotion m) {
        var model = Minecraft.getInstance().getItemRenderer().getModel(holder.getMainHandItem(), holder.level(), holder, 0);
        return BladeRig.anchors(model.getParticleIcon(), m.grip);
    }

    private static double now(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : (level.getGameTime() + partial) * 50.0;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        for (Track track : TRACKS.values()) track.close();
        TRACKS.clear();
        activeLevel = level;
    }

    private static final class Track {
        final String weapon;
        final ArrayDeque<Swing> swings = new ArrayDeque<>();
        int combo = -1;
        double lastStart = Double.NEGATIVE_INFINITY;
        double cachedAt = Double.NaN;
        @Nullable Frame cached;

        Track(String weapon) {
            this.weapon = weapon;
        }

        @Nullable
        State state(BladeMotion m, double now) {
            Swing swing = swings.peekLast();
            if (swing == null) return null;
            if (swing.cancelAt >= 0) {
                float f = (float) ((now - swing.cancelWall) / CANCEL_MS);
                if (f >= 1) return null;
                return new State(swing, swing.pose(m, swing.cancelAt), swing.weight(m, swing.cancelAt) * (1 - smooth(f)),
                        swing.cancelAt);
            }
            float t = Math.max(0, swing.time(now));
            if (t >= swing.clip.length()) return null;
            return new State(swing, swing.pose(m, t), swing.weight(m, t), t);
        }

        void add(Player holder, BladeMotion m, BladeMotion.Clip clip, String kind, double start, double now, float blendAt,
                int firstStrike) {
            State from = state(m, now);
            float pitch = SLAM.equals(clip.name()) ? SLAM_PITCH
                    : Mth.clamp(holder.getXRot() * 0.5f * Mth.DEG_TO_RAD, -MAX_PITCH, MAX_PITCH);
            float yaw = -Mth.clamp(Mth.wrapDegrees(holder.getYHeadRot() - holder.yBodyRot) * Mth.DEG_TO_RAD, -MAX_YAW, MAX_YAW);
            Swing swing = new Swing(clip, kind, start, from == null ? m.rest : from.pose, from == null ? 0 : from.weight,
                    blendAt, pitch, yaw);
            if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
                BladeRig.Anchors anchors = anchors(holder, m);
                boolean mirror = holder.getMainArm() == HumanoidArm.LEFT;
                java.util.function.Function<Float, Matrix4f> itemAt =
                        tc -> rig(m, swing.pose(m, tc), swing.weight(m, tc), pitch, yaw, anchors).item;
                swing.trail = clip.strikes().isEmpty() ? MultiTrail.single(clip, itemAt, anchors, mirror)
                        : new MultiTrail(clip, firstStrike, itemAt, anchors, mirror);
            }
            swings.add(swing);
            while (swings.size() > 4) swings.removeFirst().close();
            cachedAt = Double.NaN;
        }

        void prune(double now) {
            Iterator<Swing> it = swings.iterator();
            while (it.hasNext()) {
                Swing swing = it.next();
                float end = Math.max(swing.clip.length(), swing.trail == null ? 0 : swing.trail.endTime());
                boolean gone = swing.cancelAt >= 0 ? now - swing.cancelWall > CANCEL_MS : swing.time(now) > end + 200;
                if (gone) {
                    swing.close();
                    it.remove();
                }
            }
        }

        void close() {
            for (Swing swing : swings) swing.close();
            swings.clear();
        }
    }

    private static final class Swing {
        final BladeMotion.Clip clip;
        final String kind;
        final double start;
        final BladeMotion.Pose from;
        final float fromWeight, blendAt, pitch, yaw;
        @Nullable BladeTrail trail;
        int stopped;
        float cancelAt = -1;
        double cancelWall;
        private double freezeStart = -1, freezeLength, frozen;

        Swing(BladeMotion.Clip clip, String kind, double start, BladeMotion.Pose from, float fromWeight, float blendAt,
                float pitch, float yaw) {
            this.clip = clip;
            this.kind = kind;
            this.start = start;
            this.from = from;
            this.fromWeight = fromWeight;
            this.blendAt = blendAt;
            this.pitch = pitch;
            this.yaw = yaw;
        }

        float time(double now) {
            double held = frozen;
            if (freezeStart >= 0) held += Math.min(Math.max(now - freezeStart, 0), freezeLength);
            return (float) (now - start - held);
        }

        void freeze(double at, float ms) {
            if (freezeStart >= 0) frozen += Math.min(Math.max(at - freezeStart, 0), freezeLength);
            freezeStart = at;
            freezeLength = ms;
        }

        void cancel(double now) {
            cancelAt = time(now);
            cancelWall = now;
        }

        /** A skill keeps the arm until its blows have landed. */
        boolean busy(double now) {
            if (cancelAt >= 0 || kind.isEmpty() && !SLAM.equals(clip.name())) return false;
            float t = time(now);
            return clip.strikes().isEmpty() ? t < clip.length() - 250 : t < clip.strikes().get(clip.strikes().size() - 1).cutEnd() + 60;
        }

        BladeMotion.Pose pose(BladeMotion m, float t) {
            BladeMotion.Pose p = clip.sample(t);
            float b = (t - blendAt) / m.blendMs;
            return b < 1 ? from.lerp(p, smooth(Math.max(0, b))) : p;
        }

        /** How far this clip has taken over from the vanilla hold. */
        float weight(BladeMotion m, float t) {
            float cutEnd = clip.strikes().isEmpty() ? clip.cutEnd() : clip.strikes().get(clip.strikes().size() - 1).cutEnd();
            float ramp = Mth.clamp(clip.cutStart() * 0.8f, 60, 150), out = cutEnd + 0.4f * (clip.length() - cutEnd);
            float w = Math.min(fromWeight + (1 - fromWeight) * smooth(t / ramp),
                    1 - smooth((t - out) / Math.max(1, clip.length() - out)));
            float b = (t - blendAt) / m.blendMs;
            return b < 1 ? fromWeight + (w - fromWeight) * smooth(Math.max(0, b)) : w;
        }

        void close() {
            if (trail != null) trail.close();
        }
    }
}
