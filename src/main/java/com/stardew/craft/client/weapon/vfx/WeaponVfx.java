package com.stardew.craft.client.weapon.vfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Shared weapon effect library. Every effect is one atlas component in one element ramp, drawn
 * as a dark backing pass and then an additive glow pass. Shapes step through their frames at
 * {@link WeaponVfxTier#SHAPE_FPS}; position, rotation and growth stay smooth.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WeaponVfx {
    static final int MAX_EFFECTS = 384;
    private static final double MAX_DISTANCE_SQR = 64.0 * 64.0;
    private static final float DEFAULT_FRAME_SECONDS = 1.0F / WeaponVfxTier.SHAPE_FPS;

    private static final ArrayDeque<Effect> EFFECTS = new ArrayDeque<>();
    private static ClientLevel activeLevel;

    private WeaponVfx() {}

    /**
     * Crescent swing ribbon in the plane of {@code axisA} (angle 0) and {@code axisB}. The
     * ribbon is revealed from {@code angle0} towards {@code angle1}; its outer edge sits on
     * {@code radius} and it extends {@code width} blocks inward.
     */
    public static void arc(WeaponVfxElement element, Vec3 centre, Vec3 axisA, Vec3 axisB,
                           float angle0, float angle1, float radius, float width) {
        Vector3f a = vec(axisA).normalize();
        Vector3f b = vec(axisB).normalize();
        add(new Effect(WeaponVfxComponent.ARC, element, centre, DEFAULT_FRAME_SECONDS) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                WeaponVfxMesh.polarStrip(out, pose, uv, shade, ctx.relative(origin), a, b, angle0, angle1, radius - width, radius);
            }
        });
    }

    /** Tapered thrust beam from hilt to tip. */
    public static void thrust(WeaponVfxElement element, Vec3 from, Vec3 to, float width) {
        add(new Effect(WeaponVfxComponent.THRUST, element, from, DEFAULT_FRAME_SECONDS) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                WeaponVfxMesh.beam(out, pose, uv, shade, ctx.relative(origin), ctx.relative(to), width);
            }
        });
    }

    /** Ground shock fan centred on {@code forward}, spanning {@code halfAngle} radians each side. */
    public static void fan(WeaponVfxElement element, Vec3 centre, Vec3 forward, float halfAngle, float radius) {
        float facing = (float) Math.atan2(forward.z, forward.x);
        Vector3f x = new Vector3f(1, 0, 0);
        Vector3f z = new Vector3f(0, 0, 1);
        add(new Effect(WeaponVfxComponent.FAN, element, centre.add(0, 0.03, 0), DEFAULT_FRAME_SECONDS) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                WeaponVfxMesh.polarStrip(out, pose, uv, shade, ctx.relative(origin), x, z,
                        facing - halfAngle, facing + halfAngle, Math.min(0.35F, radius * 0.2F), radius);
            }
        });
    }

    /** Ring that grows from {@code radius0} to {@code radius1} over its life. */
    public static void ring(WeaponVfxElement element, Vec3 centre, Vec3 normal, float radius0, float radius1, float width) {
        Vector3f n = vec(normal).normalize();
        Vector3f a = Math.abs(n.y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        a.cross(n).normalize();
        Vector3f b = n.cross(a, new Vector3f()).normalize();
        add(new Effect(WeaponVfxComponent.RING, element, centre, DEFAULT_FRAME_SECONDS) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                float t = 1.0F - (1.0F - ctx.progress) * (1.0F - ctx.progress);
                float r = radius0 + (radius1 - radius0) * t;
                WeaponVfxMesh.polarStrip(out, pose, uv, shade, ctx.relative(origin), a, b,
                        0.0F, (float) (Math.PI * 2.0), Math.max(0.0F, r - width), r);
            }
        });
    }

    /** Four-point contact flash facing the camera. */
    public static void star(WeaponVfxElement element, Vec3 position, float size) {
        add(new Effect(WeaponVfxComponent.STAR, element, position, DEFAULT_FRAME_SECONDS) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                WeaponVfxMesh.billboard(out, pose, uv, shade, ctx.relative(origin), size, 0.0F, ctx.right, ctx.up);
            }
        });
    }

    /** Velocity-stretched spark under gravity (blocks per second, blocks per second squared). */
    public static void spark(WeaponVfxElement element, Vec3 position, Vec3 velocity, float gravity) {
        add(new Effect(WeaponVfxComponent.SPARK, element, position, DEFAULT_FRAME_SECONDS) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                Vec3 head = ballistic(origin, velocity, gravity, ctx.age);
                Vec3 speed = velocity.add(0, -gravity * ctx.age, 0);
                double length = Math.min(0.6, Math.max(0.12, speed.length() * 0.05));
                Vec3 tail = head.subtract(speed.normalize().scale(length));
                WeaponVfxMesh.beam(out, pose, uv, shade, ctx.relative(tail), ctx.relative(head), 2.0F / WeaponVfxComponent.EFFECT_PIXELS_PER_BLOCK);
            }
        });
    }

    /** Ground crack decal; cracks hold each frame longer than flashes. */
    public static void crack(WeaponVfxElement element, Vec3 position, float size, float yaw) {
        add(new Effect(WeaponVfxComponent.CRACK, element, position, 0.3F) {
            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                WeaponVfxMesh.groundQuad(out, pose, uv, shade, ctx.relative(origin), size, yaw);
            }
        });
    }

    /** Ember, chip, dust or glint sprite, one effect pixel wide per atlas pixel. */
    public static void mote(WeaponVfxElement element, WeaponVfxComponent.Mote kind, Vec3 position, Vec3 velocity,
                            float gravity, float frameSeconds) {
        add(new Effect(WeaponVfxComponent.MOTE, element, position, frameSeconds) {
            @Override
            int frame(int step) { return kind.frame(step); }

            @Override
            int frameCount() { return 3; }

            @Override
            void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx) {
                Vec3 at = ballistic(origin, velocity, gravity, ctx.age);
                WeaponVfxMesh.billboard(out, pose, uv, shade, ctx.relative(at),
                        4.0F / WeaponVfxComponent.EFFECT_PIXELS_PER_BLOCK, 0.0F, ctx.right, ctx.up);
            }
        });
    }

    public static int activeCount() {
        return EFFECTS.size();
    }

    public static void clear() {
        EFFECTS.clear();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        activeLevel = null;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != activeLevel) {
            activeLevel = mc.level;
            clear();
        }
        if (mc.level == null || EFFECTS.isEmpty()) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get() || WeaponVfxTier.shadowPass()) {
            clear();
            return;
        }
        double now = (mc.level.getGameTime() + event.getPartialTick()) / 20.0;
        WeaponVfxTier.setShaderTime(now);
        boolean enhanced = WeaponVfxTier.enhanced();
        var camera = event.getCamera();
        Context ctx = new Context(camera.getPosition(), new Vector3f(camera.getLeftVector()).negate(), new Vector3f(camera.getUpVector()));

        Iterator<Effect> expired = EFFECTS.iterator();
        while (expired.hasNext()) {
            if (expired.next().step(now) >= 0) continue;
            expired.remove();
        }
        var stack = event.getPoseStack();
        stack.pushPose();
        Matrix4f pose = stack.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (int pass = 0; pass < 2; pass++) {
            boolean backing = pass == 0;
            Set<RenderType> used = new LinkedHashSet<>();
            for (Effect effect : EFFECTS) {
                if (effect.origin.distanceToSqr(ctx.camera) > MAX_DISTANCE_SQR) continue;
                int step = effect.step(now);
                if (step < 0) continue;
                ctx.age = (float) (now - effect.start);
                ctx.progress = Math.min(1.0F, ctx.age / (effect.frameSeconds * effect.frameCount()));
                var texture = effect.element.texture(effect.component);
                RenderType type = backing ? WeaponVfxRenderTypes.backing(texture) : WeaponVfxRenderTypes.glow(texture, enhanced);
                used.add(type);
                effect.emit(buffers.getBuffer(type), pose, effect.component.uv(effect.frame(step), backing), 255, ctx);
            }
            for (RenderType type : used) buffers.endBatch(type);
        }
        stack.popPose();
    }

    private static void add(Effect effect) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        effect.start = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) / 20.0;
        while (EFFECTS.size() >= MAX_EFFECTS) EFFECTS.pollFirst();
        EFFECTS.addLast(effect);
    }

    static Vec3 ballistic(Vec3 origin, Vec3 velocity, float gravity, float age) {
        return origin.add(velocity.scale(age)).add(0, -0.5 * gravity * age * age, 0);
    }

    private static Vector3f vec(Vec3 v) {
        return new Vector3f((float) v.x, (float) v.y, (float) v.z);
    }

    static final class Context {
        final Vec3 camera;
        final Vector3f right;
        final Vector3f up;
        float age;
        float progress;

        Context(Vec3 camera, Vector3f right, Vector3f up) {
            this.camera = camera;
            this.right = right;
            this.up = up;
        }

        Vector3f relative(Vec3 world) {
            return new Vector3f((float) (world.x - camera.x), (float) (world.y - camera.y), (float) (world.z - camera.z));
        }
    }

    abstract static class Effect {
        final WeaponVfxComponent component;
        final WeaponVfxElement element;
        final Vec3 origin;
        final float frameSeconds;
        double start;

        Effect(WeaponVfxComponent component, WeaponVfxElement element, Vec3 origin, float frameSeconds) {
            this.component = component;
            this.element = element;
            this.origin = origin;
            this.frameSeconds = frameSeconds;
        }

        /** Shape step at {@code now}, or -1 once the last frame has played. */
        int step(double now) {
            int step = (int) Math.floor(Math.max(0.0, now - start) / frameSeconds);
            return step < frameCount() ? step : -1;
        }

        int frameCount() { return component.frames(); }

        int frame(int step) { return step; }

        abstract void emit(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade, Context ctx);
    }
}
