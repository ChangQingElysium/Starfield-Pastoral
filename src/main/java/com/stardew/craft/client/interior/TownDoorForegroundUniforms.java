package com.stardew.craft.client.interior;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Keeps foreground material coordinates and eye lighting in the physical camera's world. */
public final class TownDoorForegroundUniforms {
    private static final String[] NAMES = {
            "cameraPosition", "previousCameraPosition", "eyeBrightness", "eyeBrightnessSmooth"
    };
    private static boolean enabled;
    private static boolean collecting;
    private static boolean drawing;
    private static final Program[] sources = new Program[NAMES.length];
    private static final Value[] outer = new Value[NAMES.length];
    private static final List<Saved> changed = new ArrayList<>();

    private TownDoorForegroundUniforms() {}

    static void prepare(boolean active) {
        enabled = active;
        Arrays.fill(sources, null);
        Arrays.fill(outer, null);
    }

    public static void collect(Runnable render) {
        if (!enabled) { render.run(); return; }
        collecting = true;
        try { render.run(); }
        finally { collecting = false; }
    }

    static void draw(Runnable render) {
        drawing = true;
        try { render.run(); }
        finally {
            drawing = false;
            if (!changed.isEmpty()) restore();
        }
    }

    private static void restore() {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int bound = program;
        try {
            for (Saved saved : changed) {
                if (bound != saved.program) GL20.glUseProgram(bound = saved.program);
                saved.value.upload(saved.location);
            }
        } finally {
            changed.clear();
            if (bound != program) GL20.glUseProgram(program);
        }
    }

    /** One instance per Iris program, so reloads cannot reuse a deleted program's locations. */
    public static final class Program {
        private int program;
        private int[] locations;

        public void applied() {
            if (!collecting && !drawing) return;
            if (locations == null) {
                program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
                if (program == 0) return;
                locations = Arrays.stream(NAMES).mapToInt(name -> GL20.glGetUniformLocation(program, name)).toArray();
            }
            if (collecting) {
                // A pack may omit the water program or optimize out uniforms in one layer.
                // The outer pipeline remains alive and untouched throughout the isolated draw.
                for (int i = 0; i < locations.length; i++) {
                    if (locations[i] >= 0) sources[i] = this;
                }
            } else {
                for (int i = 0; i < locations.length; i++) {
                    int location = locations[i];
                    Program source = sources[i];
                    if (location < 0 || source == null) continue;
                    if (outer[i] == null) outer[i] = Value.read(source.program, source.locations[i], i >= 2);
                    boolean saved = false;
                    for (Saved previous : changed) {
                        if (previous.program == program && previous.location == location) { saved = true; break; }
                    }
                    if (!saved) changed.add(new Saved(program, location, Value.read(program, location, i >= 2)));
                    outer[i].upload(location);
                }
            }
        }
    }

    private record Saved(int program, int location, Value value) {}

    private record Value(float[] floats, int[] integers) {
        static Value read(int program, int location, boolean integer) {
            if (integer) {
                int[] value = new int[2];
                GL20.glGetUniformiv(program, location, value);
                return new Value(null, value);
            }
            float[] value = new float[3];
            GL20.glGetUniformfv(program, location, value);
            return new Value(value, null);
        }

        void upload(int location) {
            if (integers != null) GL20.glUniform2iv(location, integers);
            else GL20.glUniform3fv(location, floats);
        }
    }
}
