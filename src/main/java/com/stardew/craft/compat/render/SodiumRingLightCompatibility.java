package com.stardew.craft.compat.render;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

/**
 * Checks Sodium's light pipeline shape from class bytes before the ring-light hook applies.
 * Unknown shapes keep Sodium's normal lighting instead of failing at startup.
 */
public final class SodiumRingLightCompatibility {
    private static final String LIGHT = "net/caffeinemc/mods/sodium/client/model/light/";
    private static final String QUAD_VIEW = "Lnet/caffeinemc/mods/sodium/client/model/quad/ModelQuadView;";
    private static final String LIGHT_DATA = "L" + LIGHT + "data/QuadLightData;";

    private Boolean supported;

    public boolean applies(Function<String, Path> resource) {
        if (supported == null) {
            try {
                inspect(resource);
                supported = true;
            } catch (IOException e) {
                LoggerFactory.getLogger("StardewCraft").warn("[RING-LIGHT] Sodium light pipeline not recognised, ring light on terrain disabled: {}", e.getMessage());
                supported = false;
            }
        }
        return supported;
    }

    private static void inspect(Function<String, Path> resource) throws IOException {
        ClassNode data = read(resource, LIGHT + "data/QuadLightData");
        if (data.fields.stream().noneMatch(f -> f.name.equals("lm") && f.desc.equals("[I"))) {
            throw new IOException("Missing " + data.name + ".lm");
        }
        for (String pipeline : new String[]{"smooth/SmoothLightPipeline", "flat/FlatLightPipeline"}) {
            ClassNode type = read(resource, LIGHT + pipeline);
            boolean found = type.methods.stream().anyMatch(m -> {
                if (!m.name.equals("calculate") || Type.getReturnType(m.desc) != Type.VOID_TYPE) return false;
                Type[] args = Type.getArgumentTypes(m.desc);
                return args.length == 7 && args[0].getDescriptor().equals(QUAD_VIEW)
                        && args[2].getDescriptor().equals(LIGHT_DATA)
                        && args[5] == Type.BOOLEAN_TYPE && args[6] == Type.BOOLEAN_TYPE;
            });
            if (!found) throw new IOException("Missing " + type.name + ".calculate");
        }
    }

    private static ClassNode read(Function<String, Path> resource, String name) throws IOException {
        Path path = resource.apply(name + ".class");
        if (path == null || !Files.isRegularFile(path)) throw new IOException("Missing " + name);
        ClassNode type = new ClassNode();
        try (var stream = Files.newInputStream(path)) {
            new ClassReader(stream).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
        }
        return type;
    }
}
