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
    private static final String SODIUM = "me/jellysquid/mods/sodium/client/";
    private static final String IRIS = "net/irisshaders/iris/";
    /** Present on the actual transformed class only after the matching hook family applies. */
    public interface ShaderPipeline {}
    public interface TerrainViewport {}

    private Boolean irisCore;
    private Boolean irisShaders;
    private Boolean sodium;

    public synchronized boolean applies(String mod, String mixin, Function<String, Path> resource) {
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
                inspectSodium(resource);
                sodium = true;
            } catch (IOException e) {
                report(mod, e);
                sodium = false;
            }
        }
        return sodium;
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

    private static void inspectSodium(Function<String, Path> resource) throws IOException {
        String viewport = SODIUM + "render/viewport/Viewport";
        var culler = read(resource, SODIUM + "render/chunk/occlusion/OcclusionCuller");
        method(culler, "findVisible", null);
        calls(culler, "init", viewport, "getChunkCoord");
        calls(culler, "initWithinWorld", viewport, "getChunkCoord");
        var loader = read(resource, SODIUM + "gl/shader/ShaderLoader");
        calls(loader, "loadShader", loader.name, "getShaderSource");
        method(read(resource, SODIUM + "render/chunk/shader/ChunkShaderInterface"), "setupState", "()V");
        var type = read(resource, viewport);
        method(type, "isBoxVisible", "(IIIFFF)Z");
        calls(type, "isBoxVisible", SODIUM + "render/viewport/frustum/Frustum", "testAab");
        String map = SODIUM + "render/chunk/map/";
        method(read(resource, map + "ChunkTrackerHolder"), "get",
                "(Lnet/minecraft/client/multiplayer/ClientLevel;)L" + map + "ChunkTracker;");
        var tracker = read(resource, map + "ChunkTracker");
        method(tracker, "onChunkStatusAdded", "(III)V");
        method(tracker, "onChunkStatusRemoved", "(III)V");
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
        String shaders = IRIS + "compat/sodium/impl/shader_overrides/";
        method(read(resource, shaders + "IrisChunkShaderInterface"), "setupState", "()V");
        var overrides = read(resource, shaders + "IrisChunkProgramOverrides");
        method(overrides, "getProgramOverride", "(L" + SODIUM + "render/chunk/terrain/TerrainRenderPass;L"
                + SODIUM + "render/chunk/vertex/format/ChunkVertexType;)L" + SODIUM + "gl/shader/GlProgram;");
        method(overrides, "deleteShaders", "()V");
        method(read(resource, IRIS + "pipeline/fallback/ShaderSynthesizer"), "fsh", null);
        method(read(resource, IRIS + "pipeline/transform/TransformPatcher"), "transformInternal",
                "(Ljava/lang/String;Ljava/util/Map;L" + IRIS + "pipeline/transform/parameter/Parameters;)Ljava/util/Map;");
        calls(read(resource, IRIS + "pipeline/IrisRenderingPipeline"), "renderShadows", IRIS + "shadows/ShadowRenderer", "renderShadows");
        var uniforms = read(resource, IRIS + "uniforms/CommonUniforms");
        method(uniforms, "getEyeBrightness", "()Lorg/joml/Vector2i;");
        method(uniforms, "getSkyColor", "()Lorg/joml/Vector3d;");
        method(uniforms, "addNonDynamicUniforms", "(L" + IRIS + "gl/uniform/UniformHolder;L" + IRIS
                + "shaderpack/IdMap;L" + IRIS + "shaderpack/properties/PackDirectives;L" + IRIS + "uniforms/FrameUpdateNotifier;)V");
        for (String name : new String[]{"ExtendedShader", "FallbackShader"}) {
            var shader = read(resource, IRIS + "pipeline/programs/" + name);
            boolean hasApply = shader.methods.stream().anyMatch(m -> m.desc.equals("()V")
                    && (m.name.equals("apply") || m.name.equals("m_173363_")));
            if (!hasApply) throw new IOException("Missing " + shader.name + ".apply");
        }
        var biome = read(resource, IRIS + "uniforms/BiomeUniforms");
        for (var m : biome.methods) {
            for (var instruction : m.instructions) {
                if (instruction instanceof MethodInsnNode call &&
                        (call.owner.equals("net/minecraft/client/player/LocalPlayer") &&
                        (call.name.equals("blockPosition") || call.name.equals("m_20183_")))) return;
            }
        }
        throw new IOException("Missing Iris biome uniform player position lookup");
    }
}
