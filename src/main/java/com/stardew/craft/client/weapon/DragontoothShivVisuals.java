package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.DragontoothShivHands;
import com.stardew.craft.client.weapon.firstperson.ShivPixels;
import com.stardew.craft.client.weapon.glow.FangPinBoard;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.PixelNoise;
import com.stardew.craft.client.weapon.glow.ShivHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and skills of the dragontooth shiv. Presentation only: the server decides every hit, the
 * stab's hold and the breath. Hits are bites ({@link ShivHitBurst}); a stab's hold shows a fang pin
 * ({@link FangPinBoard}) and a purple cast instead of ice; the breath blows seven pixel flame puffs
 * from the mouth that roll forward, grow and break up, and while it lasts a small flame burns on the
 * tip ({@link DragontoothShivHands#tipFlame}).
 *
 * <p>Mirrors {@code shivFx} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class DragontoothShivVisuals {
    /** The breath clip blows at its contact; the puffs follow 16 ms apart and last 360 ms. */
    private static final float BLOW_MS = 130, PUFF_GAP = 16, PUFF_LIFE = 360;
    private static final int PUFFS = 7;
    /** The tip flame's width in the world, over 16 texels a block. */
    private static final float FLAME_SCALE = 0.22f;
    private static final List<Breath> BREATHS = new ArrayList<>();
    @Nullable private static ClientLevel activeLevel;

    private DragontoothShivVisuals() {}

    /** A skill of the shiv began for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) DragontoothShivHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 32 * 32) return;
        boolean ignite = MeleeWeaponVisuals.SHIV_BREATH.equals(payload.skillId());
        mc.level.playLocalSound(p.x, p.y, p.z, ignite ? SoundEvents.FIRECHARGE_USE : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, ignite ? 0.45f : 0.35f, ignite ? 1.3f : 1.6f, false);
        if (ignite) mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.25f, 1.3f, false);
        if (!ignite || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        Entity caster = mc.level.getEntity(payload.casterEntityId());
        if (caster == null) return;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        if (BREATHS.size() >= 6) BREATHS.remove(0).close();
        BREATHS.add(new Breath(caster, now + BLOW_MS));
    }

    /** A confirmed hit of the shiv: a basic stab or rake, a hit in the breath, or the stab skill's. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.hit(payload.casterId());
        boolean stab = payload.kind() == MeleeImpactPayload.Kind.SHIV_STAB;
        if (stab) YetiFreezeClientState.markDragon(payload.targetId());
        boolean own = payload.casterId() == mc.player.getId();
        DragontoothShivHands.Contact contact = own
                ? DragontoothShivHands.contact(stab ? DragontoothShivHands.STAB_CLIP : "", payload.critical()) : null;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        double at = now + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The flash lies along the blow as it crossed the screen; for others a forehand diagonal.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        ShivHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), stab);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        Matrix4f m = event.getPoseStack().last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        BREATHS.removeIf(breath -> {
            boolean done = now - breath.blow > PUFF_LIFE + PUFF_GAP * PUFFS || breath.mouth.distanceToSqr(eye) > 48 * 48;
            if (done) breath.close();
            return done;
        });
        for (Breath breath : BREATHS) breath.render(buffers, m, eye, right, up, now);
        for (Breath breath : BREATHS) {
            for (PixelCanvas canvas : breath.canvases) if (canvas != null) buffers.endBatch(canvas.type());
        }
        FangPinBoard.renderWorld(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        ShivHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, DragontoothShivHands.drawsHand());
    }

    /**
     * The breath flame on the tip of a shiv held in the third person: {@code pose} maps the item's
     * space to the world around the camera, and {@code tip} is the blade's tip in it.
     */
    public static void tipFlame(Matrix4f pose, Vector3f tip, Player holder, MultiBufferSource buffers) {
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        float grow = DragontoothShivHands.flameGrow(holder, now);
        if (grow <= 0) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        DragontoothShivHands.tipFlame(new Matrix4f(), buffers, pose.transformPosition(new Vector3f(tip)), right, up,
                FLAME_SCALE, now, grow);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        BREATHS.forEach(Breath::close);
        BREATHS.clear();
        ShivHitBurst.clear();
        FangPinBoard.clear();
    }

    /** One blow of the breath: puffs launched from the caster's mouth along its view. */
    private static final class Breath {
        final Vec3 mouth;
        final Vector3f right, up, forward;
        final double blow;
        final PixelCanvas[] canvases = new PixelCanvas[PUFFS];

        Breath(Entity caster, double blow) {
            this.blow = blow;
            Vec3 look = caster.getLookAngle();
            forward = new Vector3f((float) look.x, (float) look.y, (float) look.z).normalize();
            Vector3f side = new Vector3f(forward).cross(0, 1, 0);
            if (side.lengthSquared() < 1.0E-6) side.set(1, 0, 0);
            right = side.normalize();
            up = new Vector3f(right).cross(forward).normalize();
            Vec3 eyes = caster.getEyePosition();
            // A little below and in front of the eyes.
            mouth = eyes.add(right.x * 0.04 - up.x * 0.2 + forward.x * 0.5, right.y * 0.04 - up.y * 0.2 + forward.y * 0.5,
                    right.z * 0.04 - up.z * 0.2 + forward.z * 0.5);
        }

        void render(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f camRight, Vector3f camUp, double now) {
            for (int i = 0; i < PUFFS; i++) {
                double age = now - blow - i * PUFF_GAP;
                if (age < 0 || age >= PUFF_LIFE) {
                    if (age >= PUFF_LIFE && canvases[i] != null) {
                        canvases[i].release();
                        canvases[i] = null;
                    }
                    continue;
                }
                double a = age / 1000, an = (PixelNoise.h32(i, 7, 1) - 0.5) * 0.9, lift = (PixelNoise.h32(i, 7, 2) - 0.3) * 0.5;
                double drag = (1 - Math.exp(-4 * a)) / 4;
                double vx = Math.sin(an) * 2.6 + 0.7, vy = lift * 1.4, vz = 6;
                double sx = vx * drag, sy = vy * drag + a * a * 1.5, sz = vz * drag;
                Vector3f at = new Vector3f(
                        (float) (mouth.x - eye.x + right.x * sx + up.x * sy + forward.x * sz),
                        (float) (mouth.y - eye.y + right.y * sx + up.y * sy + forward.y * sz),
                        (float) (mouth.z - eye.z + right.z * sx + up.z * sy + forward.z * sz));
                if (canvases[i] == null) canvases[i] = PixelCanvas.obtain(ShivPixels.PUFF, ShivPixels.PUFF);
                PixelCanvas canvas = canvases[i];
                int frame = (int) Math.floor(age / 20) * 20;
                if (frame != canvas.frame) {
                    canvas.frame = frame;
                    canvas.grid.clear();
                    ShivPixels.puff(canvas.grid, age, i * 5 + 3);
                    canvas.upload(canvas.grid, ShivPixels.PAL);
                }
                canvas.billboard(buffers, m, at, camRight, camUp, (float) (0.14 + 0.36 * Math.min(1, age / 220)));
            }
        }

        void close() {
            for (int i = 0; i < PUFFS; i++) {
                if (canvases[i] != null) canvases[i].release();
                canvases[i] = null;
            }
        }
    }
}
