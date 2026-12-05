package com.stardew.craft.compat.render;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

/** Inspect optional mods before class definition. Never initialize a renderer from a Mixin plugin. */
public final class TownDoorRendererCompatibility {
    private static final String SODIUM = "net/caffeinemc/mods/sodium/client/";
    private static final String IRIS = "net/irisshaders/iris/";
    /** Present on the actual transformed class only after the matching hook family applies. */
    public interface ShaderPipeline {}
    public interface TerrainViewport {}

    private Boolean irisCore;
    private Boolean irisShaders;
    private Viewport sodium;

    private enum Viewport { BOX, SECTION, UNAVAILABLE }

    public boolean applies(String mod, String mixin, Function<String, Path> resource) {
        if (mod.equals("iris")) {
            if (irisCore == null) {
                try {
                    inspectIrisCore(resource);
                    irisCore = true;
                } catch (IOException e) {
                    report(mod, e);
                    irisCore = false;
                }
            }
            if (!irisCore || mixin.endsWith("IrisPipelineManagerMixin") || mixin.endsWith("IrisVanillaPipelineMixin")) {
                return irisCore;
            }
            if (irisShaders == null) {
                try {
                    inspectIrisShaders(resource);
                    irisShaders = true;
                } catch (IOException e) {
                    report("Iris shader pack", e);
                    irisShaders = false;
                }
            }
            return irisShaders;
        }
        if (sodium == null) {
            try {
                sodium = inspectSodium(resource);
            } catch (IOException e) {
                report(mod, e);
                sodium = Viewport.UNAVAILABLE;
            }
        }
        if (mixin.endsWith("SodiumSectionViewportMixin")) return sodium == Viewport.SECTION;
        if (mixin.endsWith("SodiumViewportMixin")) return sodium == Viewport.BOX;
        return sodium != Viewport.UNAVAILABLE;
    }

    private static void report(String mod, IOException e) {
        LoggerFactory.getLogger("StardewCraft").warn("[TOWN-DOOR] Unsupported {} doorway renderer interface: {}", mod, e.getMessage());
    }

    private static ClassNode read(Function<String, Path> resource, String name) throws IOException {
        Path path = resource.apply(name + ".class");
        if (path == null || !Files.isRegularFile(path)) throw new IOException("Missing " + name);
        ClassNode type = new ClassNode();
        try (var stream = Files.newInputStream(path)) {
            new ClassReader(stream).accept(type, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        }
        return type;
    }

    private static MethodNode method(ClassNode type, String name, String descriptor) throws IOException {
        for (var method : type.methods) {
            if (method.name.equals(name) && (descriptor == null || method.desc.equals(descriptor))) return method;
        }
        throw new IOException("Missing " + type.name + "." + name + (descriptor == null ? "" : descriptor));
    }

    private static void calls(ClassNode type, String methodName, String owner, String name) throws IOException {
        for (var method : type.methods) {
            if (!method.name.equals(methodName)) continue;
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(name)) return;
            }
        }
        throw new IOException("Missing " + type.name + "." + methodName + " call to " + owner + "." + name);
    }

    private static Viewport inspectSodium(Function<String, Path> resource) throws IOException {
        boolean modern = exists(resource, SODIUM + "render/SodiumWorldRenderer");
        String prefix = modern ? SODIUM : "me/jellysquid/mods/sodium/client/";
        String viewport = prefix + "render/viewport/Viewport";
        var culler = read(resource, prefix + "render/chunk/occlusion/OcclusionCuller");
        method(culler, "findVisible", null);
        calls(culler, "init", viewport, "getChunkCoord");
        calls(culler, "initWithinWorld", viewport, "getChunkCoord");
        var loader = read(resource, prefix + "gl/shader/ShaderLoader");
        calls(loader, "loadShader", loader.name, "getShaderSource");
        method(read(resource, prefix + "render/chunk/shader/" + (modern ? "DefaultShaderInterface" : "ChunkShaderInterface")), "setupState", "()V");
        var type = read(resource, viewport);
        if (type.methods.stream().anyMatch(m -> m.name.equals("isBoxVisible") && m.desc.equals("(IIIFFF)Z"))) {
            calls(type, "isBoxVisible", prefix + "render/viewport/frustum/Frustum", "testAab");
            return Viewport.BOX;
        }
        method(type, "isBoxVisible", "(III)Z");
        method(type, "isBoxVisibleLooser", "(III)Z");
        method(type, "isBoxVisibleDirect", "(FFFF)Z");
        method(type, "getBoxIntersectionDirect", "(FFFF)I");
        return Viewport.SECTION;
    }

    private static boolean exists(Function<String, Path> resource, String name) {
        Path path = resource.apply(name + ".class");
        return path != null && Files.isRegularFile(path);
    }

    private static void inspectIrisCore(Function<String, Path> resource) throws IOException {
        var manager = read(resource, IRIS + "pipeline/PipelineManager");
        method(manager, "destroyPipeline", "()V");
        method(manager, "getPipeline", "()Ljava/util/Optional;");
        method(manager, "getPipelineNullable", "()L" + IRIS + "pipeline/WorldRenderingPipeline;");
        method(manager, "preparePipeline", "(L" + IRIS + "shaderpack/materialmap/NamespacedId;)L" + IRIS + "pipeline/WorldRenderingPipeline;");
        method(read(resource, IRIS + "pipeline/VanillaRenderingPipeline"), "<init>", "()V");
    }

    private static void inspectIrisShaders(Function<String, Path> resource) throws IOException {
        method(read(resource, IRIS + (exists(resource, IRIS + "pipeline/programs/SodiumShader")
                ? "pipeline/programs/SodiumShader" : "compat/sodium/impl/shader_overrides/IrisChunkShaderInterface")), "setupState", "()V");
        method(read(resource, IRIS + "pipeline/fallback/ShaderSynthesizer"), "fsh", null);
        method(read(resource, IRIS + "pipeline/transform/TransformPatcher"), "transformInternal",
                "(Ljava/lang/String;Ljava/util/Map;L" + IRIS + "pipeline/transform/parameter/Parameters;)Ljava/util/Map;");
        method(read(resource, IRIS + "pipeline/IrisRenderingPipeline"), "renderShadows", null);
        var uniforms = read(resource, IRIS + "uniforms/CommonUniforms");
        method(uniforms, "getEyeBrightness", "()Lorg/joml/Vector2i;");
        method(uniforms, "getSkyColor", "()Lorg/joml/Vector3d;");
        method(uniforms, "addNonDynamicUniforms", "(L" + IRIS + "gl/uniform/UniformHolder;L" + IRIS
                + "shaderpack/IdMap;L" + IRIS + "shaderpack/properties/PackDirectives;L" + IRIS + "uniforms/FrameUpdateNotifier;)V");
        for (String name : new String[]{"ExtendedShader", "FallbackShader"}) {
            var shader = read(resource, IRIS + "pipeline/programs/" + name);
            boolean hasApply = shader.methods.stream().anyMatch(m -> m.desc.equals("()V")
                    && (m.name.equals("apply") || m.name.equals("method_34586")));
            if (!hasApply) throw new IOException("Missing " + shader.name + ".apply");
        }
        var biome = read(resource, IRIS + "uniforms/BiomeUniforms");
        for (var m : biome.methods) {
            for (var instruction : m.instructions) {
                if (instruction instanceof MethodInsnNode call &&
                        ((call.owner.equals("net/minecraft/client/player/LocalPlayer") && call.name.equals("blockPosition"))
                        || (call.owner.equals("net/minecraft/class_746") && call.name.equals("method_24515")))) return;
            }
        }
        throw new IOException("Missing Iris biome uniform player position lookup");
    }
}
