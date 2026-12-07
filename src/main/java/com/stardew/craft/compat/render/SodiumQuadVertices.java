package com.stardew.craft.compat.render;

import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Reads Sodium quad vertex positions through its public interface at run time.
 * Interface dispatch also finds methods that newer Sodium versions inherit from a parent type,
 * which a Mixin invoker on ModelQuadView cannot see.
 */
public final class SodiumQuadVertices {
    private static final String VIEW = "net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView";
    private static final MethodType READ = MethodType.methodType(float.class, Object.class, int.class);

    private static volatile MethodHandle[] axes;
    private static volatile boolean unavailable;

    private SodiumQuadVertices() {
    }

    /** Fills {@code out} with x, y, z of vertices 0..3; returns false when Sodium's quad view cannot be read. */
    public static boolean read(Object quad, float[] out) {
        MethodHandle[] handles = axes;
        if (handles == null) {
            if (unavailable) return false;
            handles = resolve(quad);
            if (handles == null) return false;
        }
        try {
            for (int i = 0; i < 4; i++) {
                out[i * 3] = (float) handles[0].invokeExact(quad, i);
                out[i * 3 + 1] = (float) handles[1].invokeExact(quad, i);
                out[i * 3 + 2] = (float) handles[2].invokeExact(quad, i);
            }
            return true;
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private static synchronized MethodHandle[] resolve(Object quad) {
        if (axes != null || unavailable) return axes;
        try {
            Class<?> view = Class.forName(VIEW, false, quad.getClass().getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodType getter = MethodType.methodType(float.class, int.class);
            MethodHandle[] handles = new MethodHandle[3];
            String[] names = {"getX", "getY", "getZ"};
            for (int i = 0; i < 3; i++) {
                handles[i] = lookup.findVirtual(view, names[i], getter).asType(READ);
            }
            axes = handles;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            unavailable = true;
            LoggerFactory.getLogger("StardewCraft").warn("[RING-LIGHT] Cannot read Sodium quad vertices, ring light on terrain disabled: {}", e.toString());
        }
        return axes;
    }
}
