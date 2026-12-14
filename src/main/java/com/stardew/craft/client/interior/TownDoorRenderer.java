package com.stardew.craft.client.interior;

import com.stardew.craft.gingerisland.VolcanoPassages;
import net.minecraft.core.BlockPos;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.interior.door.TownDoorNetwork;
import com.stardew.craft.mixin.TownDoorGameRendererAccessor;
import com.stardew.craft.mixin.TownDoorLevelRendererAccessor;
import com.stardew.craft.mixin.TownDoorMinecraftAccessor;
import com.stardew.craft.mixin.TownDoorSectionRenderDispatcherAccessor;
import com.stardew.craft.mixin.StardewCraftMixinPlugin;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Camera;
import com.stardew.craft.port.net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One-layer renderer for the nearest visible open authored town doorway.
 *
 * <p>The mask -> portal depth clear -> nested world -> portal depth restore sequence is adapted from
 * Immersive Portals' {@code RendererUsingStencil} and {@code ViewAreaRenderer} (Apache-2.0). It uses
 * no portal entity, registry entry or hard renderer-mod dependency. Iris views use a separate
 * resolved-color target so shader-pack gbuffer attachments never receive vanilla RGB.</p>
 */
final class TownDoorRenderer implements AutoCloseable {
    private static final boolean PROFILE = Boolean.getBoolean("stardewcraft.profileTownDoor");
    private static final double VIEW_RANGE = 20.0;
    private static final double PREPARE_RANGE = 32.0;
    private static final double NEAR_PLANE_FRUSTUM_BYPASS = 0.1;
    private RenderBuffers portalBuffers;
    // PORT(1.20.1): LevelRenderer keeps LevelRenderer.RenderChunkInfo entries (package-private) instead of sections.
    private final Map<Integer, ObjectArrayList<Object>> portalVisibleSections = new HashMap<>();
    private final Map<DoorSide, TownDoorFogState> portalFog = new HashMap<>();
    private final ViewCamera virtualCamera = new ViewCamera();
    private final SodiumContext sodiumContext = new SodiumContext();
    private final IrisContext irisContext = new IrisContext();
    private final TownDoorShaderView shaderViews = new TownDoorShaderView();
    private boolean frameUsesShaders;
    private boolean framePrepared;
    private final List<TownDoorNetwork.DoorState> frameDoors = new ArrayList<>();
    private boolean failed;
    private final VolcanoApertureVisibility volcanoVisibility = new VolcanoApertureVisibility();
    private long frames;
    private long cpuNanos;

    /**
     * Promotes the already-rendered destination visibility state on the crossing frame. The old
     * main state becomes the reverse doorway cache, so neither view starts from the wrong side.
     */
    void onClientTeleport(int doorId) {
        if (failed || TownDoorRenderContext.isRendering()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        boolean promoted = false;
        try {
            var levelRenderer = (TownDoorLevelRendererAccessor) mc.levelRenderer;
            ObjectArrayList<Object> cached = portalVisibleSections.get(doorId);
            if (cached != null && !cached.isEmpty() && !CabinChunkRenderHooks.isolated(((com.stardew.craft.mixin.TownDoorRenderChunkInfoAccessor)cached.get(0)).stardewcraft$getChunk())) {
                var mainVisibleSections = levelRenderer.stardewcraft$getVisibleSections();
                levelRenderer.stardewcraft$setVisibleSections(cached);
                portalVisibleSections.put(doorId, mainVisibleSections);
                promoted = true;
            }
            promoted |= sodiumContext.promotePortalView(mc.levelRenderer, doorId);
        } catch (Throwable error) {
            StardewCraft.LOGGER.warn("[TOWN-DOOR] Could not promote cached destination visibility", error);
        }
        // A promoted cache is already the correct destination visibility graph. Invalidating it here
        // forces the crossing frame to rebuild from nothing and produces the visible one-frame flash.
        if (!promoted) mc.levelRenderer.needsUpdate();
    }

    /** Drops the destination visibility graph after a server-side door transition. */
    void invalidateDoor(int doorId) {
        portalVisibleSections.remove(doorId);
        portalFog.keySet().removeIf(side -> side.doorId == doorId);
        sodiumContext.invalidate(doorId);
        frameDoors.removeIf(door -> door.id() == doorId);
        if (frameDoors.isEmpty()) framePrepared = false;
    }

    private static boolean volcanoStair(int id) {
        return id > VolcanoPassages.HIDDEN_PORTAL_ID && id <= VolcanoPassages.LAST_STAIR_PORTAL_ID;
    }

    private static double viewRangeSquared(int id) {
        double range = volcanoStair(id) ? VolcanoPassages.STAIR_VIEW_RANGE : VIEW_RANGE;
        return range * range;
    }

    /** Runs after Camera.setup, before LevelRenderer starts drawing the outer world. */
    void prepareFrame(List<TownDoorNetwork.DoorState> doors) {
        TownDoorForegroundUniforms.prepare(false);
        framePrepared = false;
        frameDoors.clear();
        frameUsesShaders = false;
        if (TownDoorRenderContext.isRendering() || failed || doors.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        double nearest = Double.POSITIVE_INFINITY;
        for (TownDoorNetwork.DoorState door : doors) {
            var link = door.connection();
            double distance = Math.min(camera.distanceToSqr(link.outside()), camera.distanceToSqr(link.inside()));
            double rangeSquared = viewRangeSquared(door.id());
            if (door.id() == VolcanoPassages.SOUTH_PORTAL_ID || volcanoStair(door.id())) {
                if (distance > rangeSquared) continue;
                boolean entering = volcanoStair(door.id()) ? VolcanoPassages.onLowerStairSide(net.minecraft.client.Minecraft.getInstance().level, BlockPos.containing(camera), link)
                        : camera.distanceToSqr(link.outside()) < camera.distanceToSqr(link.inside());
                var to = link.origin(entering).subtract(camera);
                var look = mc.gameRenderer.getMainCamera().getLookVector();
                double nearestFacingCorner = to.x * look.x + to.y * look.y + to.z * look.z
                        + Math.abs(look.x) * link.width() * .5 + Math.abs(look.y) * link.halfHeight();
                if (nearestFacingCorner < 0 || link.distance(camera, entering) <= .00001
                        || volcanoVisibility.hidden(mc.level, camera, link, entering)) continue;
            }
            nearest = Math.min(nearest, distance);
            boolean onVisibleSide = (camera.distanceToSqr(link.outside()) <= rangeSquared
                    && link.distance(camera, true) > .00001)
                    || (camera.distanceToSqr(link.inside()) <= rangeSquared
                    && link.distance(camera, false) > .00001);
            if (door.open() && onVisibleSide && distance <= rangeSquared) frameDoors.add(door);
        }
        if (frameDoors.isEmpty() && nearest > PREPARE_RANGE * PREPARE_RANGE) return;
        frameDoors.sort(Comparator.comparingDouble(door -> distanceTo(camera, door)));

        try {
            // On the first frame after a reload Iris has not prepared its pipeline yet.
            // The selected pack still requires deferred rendering on that frame.
            frameUsesShaders = shaderViews.hasShaderPack();
            if (frameUsesShaders) {
                // Iris owns the main depth attachment. No stencil reallocation, no mid-gbuffer
                // nested render, and no vanilla fallback for the image inside the aperture.
                framePrepared = !frameDoors.isEmpty();
                TownDoorForegroundUniforms.prepare(framePrepared);
                return;
            }
            var target = mc.getMainRenderTarget();
            // Allocate the stencil attachment while approaching a closed door, outside the first opened frame.
            if (!target.isStencilEnabled()) target.enableStencil();
            if (frameDoors.isEmpty()) return;
            target.bindWrite(false);
            GL11.glClearStencil(0);
            GL11.glStencilMask(0xFF);
            GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            framePrepared = true;
        } catch (Throwable error) {
            fail(error);
        }
    }

    /** Called at the same pre-translucent point used by Immersive Portals. */
    void render(DeltaTracker delta, long finishNanoTime, Camera camera, PoseStack.Pose viewPose, Matrix4f projection) {
        if (frameUsesShaders) return;
        renderFrame(delta, finishNanoTime, camera, new Matrix4f(viewPose.pose()), new Matrix3f(viewPose.normal()), projection);
    }

    void renderAfterWorld(DeltaTracker delta, long finishNanoTime, Camera camera, PoseStack.Pose viewPose, Matrix4f projection) {
        if (!frameUsesShaders) return;
        renderFrame(delta, finishNanoTime, camera, new Matrix4f(viewPose.pose()), new Matrix3f(viewPose.normal()), projection);
    }

    private void renderFrame(DeltaTracker delta, long finishNanoTime, Camera camera, Matrix4f view, Matrix3f viewNormal, Matrix4f projection) {
        if (TownDoorRenderContext.isRendering() || failed || !framePrepared || frameDoors.isEmpty()) return;
        framePrepared = false;

        try {
            Vec3 realCamera = camera.getPosition();
            // A closer doorway behind the camera must not suppress a farther visible one.
            for (TownDoorNetwork.DoorState state : frameDoors) {
                var link = state.connection();
                for (int side = 0; side < 2; side++) {
                    boolean entering = side == 0;
                    if (com.stardew.craft.interior.door.TownDoorDefinitions.usesRemoteView(state.id())) {
                        var destination = new net.minecraft.world.level.ChunkPos(BlockPos.containing(link.destination(entering)));
                        var chunks = Minecraft.getInstance().level.getChunkSource();
                        if (!(entering ? state.enter() : state.exit()) || chunks.getChunk(destination.x,destination.z,false)==null) continue;
                    }
                    if (state.id() == com.stardew.craft.interior.door.TownDoorDefinitions.NIGHT_MARKET_SUBMARINE
                            && !(entering ? state.enter() : state.exit())) continue;
                    if (volcanoStair(state.id()) && entering != VolcanoPassages.onLowerStairSide(net.minecraft.client.Minecraft.getInstance().level, BlockPos.containing(realCamera), link)) continue;
                    Vec3 origin = link.origin(entering);
                    double planeDistance = link.distance(realCamera, entering);
                    if (planeDistance <= .00001
                            || realCamera.distanceToSqr(origin) > viewRangeSquared(state.id())) continue;
                    Vec3 span = link.halfSpan(entering);
                    AABB aperture = new AABB(origin.subtract(span).add(0, -link.halfHeight(), 0),
                            origin.add(span).add(0, link.halfHeight(), 0)).inflate(.01);
                    var frustum = ((TownDoorLevelRendererAccessor) Minecraft.getInstance().levelRenderer)
                            .stardewcraft$getCullingFrustum();
                    // Vanilla's frustum becomes unreliable while the camera intersects the portal
                    // plane. Immersive Portals deliberately skips this early test at close range too.
                    if (planeDistance > NEAR_PLANE_FRUSTUM_BYPASS
                            && frustum != null && !frustum.isVisible(aperture)) continue;
                    long start = PROFILE ? System.nanoTime() : 0;
                    if (frameUsesShaders) {
                        if (!drawShaderView(delta, finishNanoTime, camera, state, entering, view, viewNormal, projection)) continue;
                    } else {
                        draw(delta, finishNanoTime, camera, state, entering, view, viewNormal, projection);
                    }
                    if (PROFILE) {
                        cpuNanos += System.nanoTime() - start;
                        frames++;
                        if (frames % 600 == 0) {
                            StardewCraft.LOGGER.info("[TOWN-DOOR-PERF] frames={} meanCpuMs={}",
                                    frames, cpuNanos / (frames * 1_000_000.0));
                        }
                    }
                    return;
                }
            }
        } catch (Throwable error) {
            fail(error);
        } finally {
            frameDoors.clear();
            TownDoorClipping.disable();
            GL11.glStencilMask(0xFF);
            GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
    }

    private static double distanceTo(Vec3 camera, TownDoorNetwork.DoorState door) {
        return Math.min(camera.distanceToSqr(door.connection().outside()), camera.distanceToSqr(door.connection().inside()));
    }

    private boolean drawShaderView(DeltaTracker delta, long finishNanoTime, Camera camera, TownDoorNetwork.DoorState state,
                                   boolean entering, Matrix4f view, Matrix3f viewNormal, Matrix4f projection) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        var main = mc.getMainRenderTarget();
        var minecraft = (TownDoorMinecraftAccessor) mc;
        // Re-read after outer preparation: a dimension change can have replaced the pipeline.
        Object parent = shaderViews.activePipeline();
        if (parent == null) return false;
        Vec3 center = state.connection().origin(entering).subtract(camera.getPosition());
        TownDoorViewArea area = TownDoorViewArea.project(center, state.connection().halfSpan(entering), state.connection().halfHeight(), view, projection,
                main.viewWidth, main.viewHeight);
        if (area == null) return false;
        TownDoorShaderView.View child = shaderViews.acquire(state.id(), entering, parent, main, area);
        area = child.area();
        try {
            shaderViews.bindStorage(child.pipeline());
            minecraft.stardewcraft$setMainRenderTarget(child.target());
            TownDoorShaderView.clearTarget(child.target());
            renderContent(delta, finishNanoTime, camera, state, entering, view, viewNormal, area.projection(projection), child.pipeline());
        } finally {
            minecraft.stardewcraft$setMainRenderTarget(main);
            main.bindWrite(true);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            shaderViews.bindStorage(parent);
        }
        try {
            TownDoorComposite.draw(child.target(), shaderViews.opaqueDepth(parent), center,
                    state.connection().halfSpan(entering), state.connection().halfHeight(), view, projection, area);
        } finally {
            restoreWorldRenderState(view);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
        return true;
    }

    private void draw(DeltaTracker delta, long finishNanoTime, Camera camera, TownDoorNetwork.DoorState state, boolean entering,
                      Matrix4f view, Matrix3f viewNormal, Matrix4f projection) throws Exception {
        // Iris can be drawing into an MRT gbuffer here, at a pack-defined viewport size. Binding
        // Minecraft's main target on exit sends the outer water/translucent pass to the wrong FBO.
        int drawTarget = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int readTarget = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        try {
            renderDoorArea(state, entering, camera.getPosition(), view, projection, true);

            GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            clearPortalDepth();

            GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            renderContent(delta, finishNanoTime, camera, state, entering, view, viewNormal, projection, null);

            GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            RenderSystem.depthFunc(GL11.GL_ALWAYS);
            try {
                renderDoorArea(state, entering, camera.getPosition(), view, projection, false);
            } finally {
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
            }
        } finally {
            try {
                restoreWorldRenderState(view);
            } finally {
                com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawTarget);
                com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readTarget);
                RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            }
        }
    }

    /** Writes the aperture into stencil first, then restores its physical depth after the nested render. */
    private static void renderDoorArea(TownDoorNetwork.DoorState state, boolean entering, Vec3 camera,
                                       Matrix4f view, Matrix4f projection, boolean writeStencil) {
        TownDoorClipping.disable();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.disableCull();
        if (writeStencil) {
            GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_INCR);
            GL11.glStencilMask(0xFF);
        } else {
            GL11.glStencilMask(0);
        }

        GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        try {
            ShaderInstance shader = GameRenderer.getPositionColorShader();
            if (shader == null) throw new IllegalStateException("Minecraft position-color shader is unavailable");
            shader.MODEL_VIEW_MATRIX.set(view);
            shader.PROJECTION_MATRIX.set(projection);
            shader.apply();
            try {
                Vec3 point = state.connection().origin(entering).subtract(camera);
                Vec3 left = point.subtract(state.connection().halfSpan(entering));
                Vec3 right = point.add(state.connection().halfSpan(entering));
                BufferBuilder builder = Tesselator.getInstance().getBuilder();
                builder.begin(VertexFormat.Mode.TRIANGLES,
                        DefaultVertexFormat.POSITION_COLOR);
                add(builder, left.x, point.y + state.connection().halfHeight(), left.z);
                add(builder, left.x, point.y - state.connection().halfHeight(), left.z);
                add(builder, right.x, point.y - state.connection().halfHeight(), right.z);
                add(builder, right.x, point.y - state.connection().halfHeight(), right.z);
                add(builder, right.x, point.y + state.connection().halfHeight(), right.z);
                add(builder, left.x, point.y + state.connection().halfHeight(), left.z);
                BufferUploader.draw(builder.end());
            } finally {
                shader.clear();
            }
        } finally {
            GL11.glDisable(GL32.GL_DEPTH_CLAMP);
            GL11.glStencilMask(0xFF);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
        }
    }

    private static void add(BufferBuilder builder, double x, double y, double z) {
        builder.vertex((float) x, (float) y, (float) z).color(255, 255, 255, 255).endVertex();
    }

    private static void clearPortalDepth() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        GL11.glDepthRange(1, 1);
        try {
            renderScreenQuad();
        } finally {
            GL11.glDepthRange(0, 1);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.colorMask(true, true, true, true);
        }
    }

    /** Full-screen depth writer copied in structure from Immersive Portals' MyRenderHelper. */
    private static void renderScreenQuad() {
        ShaderInstance shader = GameRenderer.getPositionColorShader();
        if (shader == null) throw new IllegalStateException("Minecraft position-color shader is unavailable");
        Matrix4f identity = new Matrix4f();
        shader.MODEL_VIEW_MATRIX.set(identity);
        shader.PROJECTION_MATRIX.set(identity);
        shader.apply();
        try {
            BufferBuilder builder = RenderSystem.renderThreadTesselator().getBuilder();
            builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            add(builder, 1, -1, 0); add(builder, 1, 1, 0); add(builder, -1, 1, 0);
            add(builder, -1, 1, 0); add(builder, -1, -1, 0); add(builder, 1, -1, 0);
            BufferUploader.draw(builder.end());
        } finally {
            shader.clear();
        }
    }

    private void renderContent(DeltaTracker delta, long finishNanoTime, Camera camera, TownDoorNetwork.DoorState state, boolean entering,
                               Matrix4f view, Matrix3f viewNormal, Matrix4f projection, Object isolatedPipeline) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        float yaw = state.connection().yawChange(entering);
        Vec3 remoteCamera = state.connection().mapPoint(camera.getPosition(), entering);
        Matrix4f remoteView = yaw == 0 ? view : new Matrix4f(view).rotateY((float) Math.toRadians(yaw));
        Vec3 destination = state.connection().destination(entering);
        Vec3 normal = state.connection().rotate(state.connection().direction(entering), entering);
        if (portalBuffers == null) portalBuffers = new RenderBuffers();
        virtualCamera.copy(camera, remoteCamera, yaw, delta.getGameTimeDeltaPartialTick(false));

        var minecraft = (TownDoorMinecraftAccessor) mc;
        var gameRenderer = (TownDoorGameRendererAccessor) mc.gameRenderer;
        var levelRenderer = (TownDoorLevelRendererAccessor) mc.levelRenderer;
        var dispatcher = (TownDoorSectionRenderDispatcherAccessor) mc.levelRenderer.getChunkRenderDispatcher();
        RenderBuffers oldClientBuffers = mc.renderBuffers();
        RenderBuffers oldLevelBuffers = levelRenderer.stardewcraft$getRenderBuffers();
        var oldFixedBuffers = dispatcher.stardewcraft$getFixedBuffers();
        var oldVisibleSections = levelRenderer.stardewcraft$getVisibleSections();
        var oldFrustum = levelRenderer.stardewcraft$getCullingFrustum();
        var oldTransparency = levelRenderer.stardewcraft$getTransparencyChain();
        Camera oldCamera = mc.gameRenderer.getMainCamera();
        boolean oldRenderHand = gameRenderer.stardewcraft$rendersHand();
        boolean oldSmartCull = mc.smartCull;
        HitResult oldHit = mc.hitResult;
        var oldCrosshairEntity = mc.crosshairPickEntity;
        TownDoorFogState oldFog = TownDoorFogState.capture();
        var oldShaderFog = TownDoorFogState.Shader.capture();
        DoorSide fogView = new DoorSide(state.id(), entering);
        Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        SodiumContext.Token sodium = SodiumContext.Token.NONE;
        IrisContext.Token iris = IrisContext.Token.NONE;
        boolean contextStarted = false;
        Object previousPipeline = TownDoorIrisPipeline.exchangeNested(isolatedPipeline);
        try {
            portalFog.getOrDefault(fogView, TownDoorFogState.INITIAL).restore();
            mc.smartCull = false;
            minecraft.stardewcraft$setRenderBuffers(portalBuffers);
            levelRenderer.stardewcraft$setRenderBuffers(portalBuffers);
            dispatcher.stardewcraft$setFixedBuffers(portalBuffers.fixedBufferPack());
            levelRenderer.stardewcraft$setVisibleSections(portalVisibleSections.computeIfAbsent(
                    state.id(), ignored -> new ObjectArrayList<>(256)));
            levelRenderer.stardewcraft$setTransparencyChain(null);
            gameRenderer.stardewcraft$setMainCamera(virtualCamera);
            mc.gameRenderer.setRenderHand(false);
            mc.hitResult = null;
            TownDoorRenderContext.begin(remoteCamera, destination, normal, state.connection().width(), state.connection().halfHeight());
            contextStarted = true;
            TownDoorRenderContext.isolatedTarget(isolatedPipeline != null);
            // Sodium schedules its portal render-list rebuild while swapping views. The target-space
            // culling context must already be active when that work is requested.
            sodium = sodiumContext.swapIn(mc.levelRenderer, state.id());
            TownDoorRenderContext.rendererManagesTerrain(sodium != SodiumContext.Token.NONE);
            iris = irisContext.swapOut(mc.levelRenderer);
            TownDoorClipping.enable(destination, normal, remoteCamera, remoteView, projection);
            mc.getMainRenderTarget().bindWrite(true);
            if (isolatedPipeline == null) {
                GL11.glEnable(GL32.GL_DEPTH_CLAMP);
                GL11.glEnable(GL11.GL_STENCIL_TEST);
                GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
                GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
                GL11.glStencilMask(0);
            } else {
                GL11.glDisable(GL32.GL_DEPTH_CLAMP);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
            }
            gameRenderer.stardewcraft$resetProjectionMatrix(projection);
            PoseStack viewStack = new PoseStack();
            viewStack.last().pose().set(remoteView);
            viewStack.last().normal().set(new org.joml.Matrix3f(remoteView));
            mc.levelRenderer.prepareCullFrustum(viewStack, remoteCamera, projection);
            var modelViewStack = RenderSystem.getModelViewStack();
            modelViewStack.pushPose();
            modelViewStack.setIdentity();
            RenderSystem.applyModelViewMatrix();
            mc.getProfiler().push("town_door_content");
            try {
                if (isolatedPipeline != null) {
                    var foregroundSodium = sodium;
                    TownDoorRenderContext.foregroundTerrain(layer -> {
                        var childSections = levelRenderer.stardewcraft$getVisibleSections();
                        try {
                            // Keep the child's shader pipeline and camera-relative geometry, but
                            // preserve the physical camera's material coordinates and eye lighting.
                            // Its real material writes the pack's own gbuffer, including water.
                            TownDoorClipping.enable(state.connection().origin(entering), state.connection().direction(entering).scale(-1),
                                    camera.getPosition(), view, projection);
                            levelRenderer.stardewcraft$setVisibleSections(oldVisibleSections);
                            sodiumContext.withOuterLists(foregroundSodium, () -> TownDoorForegroundUniforms.draw(() -> {
                                Vec3 pos = camera.getPosition();
                                levelRenderer.stardewcraft$renderSectionLayer(layer,
                                        viewStack, pos.x, pos.y, pos.z, projection);
                            }));
                        } catch (ReflectiveOperationException error) {
                            throw new IllegalStateException("Could not render doorway foreground terrain", error);
                        } finally {
                            levelRenderer.stardewcraft$setVisibleSections(childSections);
                            TownDoorClipping.enable(destination, normal, remoteCamera, remoteView, projection);
                        }
                    });
                }
                mc.levelRenderer.renderLevel(viewStack, delta.getGameTimeDeltaPartialTick(false), finishNanoTime,
                        false, virtualCamera, mc.gameRenderer, mc.gameRenderer.lightTexture(), projection);
            } finally {
                mc.getProfiler().pop();
                modelViewStack.popPose();
                RenderSystem.applyModelViewMatrix();
            }
            portalVisibleSections.put(state.id(), levelRenderer.stardewcraft$getVisibleSections());
        } finally {
            TownDoorRenderContext.foregroundTerrain(null);
            portalFog.put(fogView, TownDoorFogState.capture());
            oldFog.restore();
            TownDoorClipping.disable();
            if (contextStarted) TownDoorRenderContext.end();
            TownDoorIrisPipeline.exchangeNested(previousPipeline);
            Exception rendererRestoreFailure = null;
            try {
                irisContext.restore(iris);
            } catch (Exception error) {
                rendererRestoreFailure = error;
            }
            try {
                sodiumContext.restore(sodium);
            } catch (Exception error) {
                if (rendererRestoreFailure == null) rendererRestoreFailure = error;
                else rendererRestoreFailure.addSuppressed(error);
            }
            levelRenderer.stardewcraft$setTransparencyChain(oldTransparency);
            levelRenderer.stardewcraft$setCullingFrustum(oldFrustum);
            levelRenderer.stardewcraft$setVisibleSections(oldVisibleSections);
            dispatcher.stardewcraft$setFixedBuffers(oldFixedBuffers);
            levelRenderer.stardewcraft$setRenderBuffers(oldLevelBuffers);
            minecraft.stardewcraft$setRenderBuffers(oldClientBuffers);
            gameRenderer.stardewcraft$setMainCamera(oldCamera);
            mc.gameRenderer.setRenderHand(oldRenderHand);
            mc.smartCull = oldSmartCull;
            mc.hitResult = oldHit;
            mc.levelRenderer.getChunkRenderDispatcher().setCamera(oldCamera.getPosition());
            mc.getEntityRenderDispatcher().prepare(mc.level, oldCamera, oldCrosshairEntity);
            mc.getBlockEntityRenderDispatcher().prepare(mc.level, oldCamera, oldHit);
            gameRenderer.stardewcraft$resetProjectionMatrix(oldProjection);
            restoreWorldRenderState(view);
            // The native hook resumes an unfinished world (including its translucent pass).
            // The deferred hook resumes after LevelRenderer's setupNoFog, just before the HUD.
            if (isolatedPipeline == null) restoreOuterFog(delta, oldCamera);
            else oldShaderFog.restore();
            if (rendererRestoreFailure != null) throw rendererRestoreFailure;
        }
    }

    /**
     * Nested level rendering has a known exit state at this hook. Restoring it explicitly avoids the
     * synchronous OpenGL state reads which previously stalled the render thread every portal frame.
     */
    private static void restoreWorldRenderState(Matrix4f view) {
        Minecraft mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        target.bindWrite(true);
        RenderSystem.viewport(0, 0, target.viewWidth, target.viewHeight);
        RenderSystem.disableScissor();
        TownDoorClipping.disable();
        // Sodium/Iris may leave their terrain shader bound after the nested view.  Reset the
        // actual uniform as well as the Java-side flag so the outer terrain cannot remain clipped.
        TownDoorClipping.resetActiveShaderUniform();
        GL11.glDisable(GL32.GL_DEPTH_CLAMP);
        GL11.glDepthRange(0, 1);
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        GL11.glStencilMask(0);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        // LevelRenderer changes both fixed-function diffuse lights and texture unit 2 while it
        // renders a world.  Immersive Portals restores these explicitly before resuming the
        // caller's view; otherwise the outer side can become black after looking through a door.
        // PORT(1.20.1): 1.20.1 transforms the diffuse light directions by the view rotation, as LevelRenderer does.
        if (mc.level != null && mc.level.effects().constantAmbientLight()) {
            Lighting.setupNetherLevel(view);
        } else {
            Lighting.setupLevel(view);
        }
        mc.gameRenderer.lightTexture().turnOffLightLayer();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
    }

    private static void restoreOuterFog(DeltaTracker delta, Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        FogRenderer.setupColor(camera, partial, mc.level, mc.options.getEffectiveRenderDistance(),
                mc.gameRenderer.getDarkenWorldAmount(partial));
        Vec3 pos = camera.getPosition();
        boolean foggy = mc.level.effects().isFoggyAt(Mth.floor(pos.x), Mth.floor(pos.y))
                || mc.gui.getBossOverlay().shouldCreateWorldFog();
        FogRenderer.setupFog(camera, FogRenderer.FogMode.FOG_TERRAIN,
                Math.max(mc.gameRenderer.getRenderDistance(), 32.0F), foggy, partial);
        FogRenderer.levelFogColor();
    }

    private void fail(Throwable error) {
        failed = true;
        framePrepared = false;
        TownDoorClipping.disable();
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        StardewCraft.LOGGER.error("[TOWN-DOOR] Immersive view failed; disabled until shader or world reload", error);
    }

    @Override
    public void close() {
        framePrepared = false;
        frameDoors.clear();
        failed = false;
        portalVisibleSections.clear();
        CabinChunkRenderHooks.release();
        portalFog.clear();
        sodiumContext.clear();
        frameUsesShaders = false;
        try {
            shaderViews.close();
        } catch (ReflectiveOperationException error) {
            StardewCraft.LOGGER.error("[TOWN-DOOR] Could not release doorway shader views", error);
        }
    }

    private record DoorSide(int doorId, boolean entering) {}

    private static final class ViewCamera extends Camera {
        void copy(Camera source, Vec3 position, float yaw, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            setup(mc.level, mc.getCameraEntity(), source.isDetached(),
                    mc.options.getCameraType().isMirrored(), partialTick);
            setPosition(position);
            // setRotation updates both the quaternion and Camera's scalar yaw/pitch fields.
            // Copying only the quaternion makes frustum setup and world rendering disagree.
            setRotation(source.getYRot() + yaw, source.getXRot());
        }
    }

    /** Swaps Sodium's per-view render list while reusing already compiled chunk meshes. */
    private static final class SodiumContext {
        private boolean initialized;
        private boolean present;
        private Method getWorldRenderer;
        private Method scheduleUpdate;
        private Object emptyLists;
        private Object outerSnapshot;
        private Field sectionManager;
        private Field renderLists;
        private final TownDoorSodiumLists snapshots = new TownDoorSodiumLists();
        private final Map<Integer, Object> portalLists = new HashMap<>();

        void clear() {
            outerSnapshot = null;
            portalLists.clear();
        }

        void invalidate(int doorId) {
            portalLists.remove(doorId);
        }

        Token swapIn(net.minecraft.client.renderer.LevelRenderer renderer, int doorId) throws Exception {
            initialize(renderer);
            if (!present) return Token.NONE;
            Object sodiumRenderer = getWorldRenderer.invoke(renderer);
            Object manager = sectionManager.get(sodiumRenderer);
            // SortedRenderLists references each RenderRegion's mutable ChunkRenderList.
            // A nested visibility/shadow update can rewrite those arrays even after we swap
            // the manager field, so retain independent visibility and ordering data.
            outerSnapshot = snapshots.copy(renderLists.get(manager), outerSnapshot);
            Object cachedLists = portalLists.getOrDefault(doorId, emptyLists);
            boolean swapped = false;
            try {
                scheduleUpdate.invoke(sodiumRenderer);
                renderLists.set(manager, cachedLists);
                swapped = true;
                scheduleUpdate.invoke(sodiumRenderer);
                return new Token(doorId, sodiumRenderer, manager, outerSnapshot);
            } catch (Exception error) {
                if (swapped) renderLists.set(manager, outerSnapshot);
                throw error;
            }
        }

        void restore(Token token) throws Exception {
            if (token == Token.NONE) return;
            try {
                Object child = renderLists.get(token.manager);
                portalLists.put(token.doorId, snapshots.copy(child, portalLists.get(token.doorId)));
            } finally {
                renderLists.set(token.manager, token.outerLists);
                scheduleUpdate.invoke(token.renderer);
            }
        }

        void withOuterLists(Token token, Runnable draw) throws ReflectiveOperationException {
            if (token == Token.NONE) {
                draw.run();
                return;
            }
            Object childLists = renderLists.get(token.manager);
            try {
                renderLists.set(token.manager, token.outerLists);
                draw.run();
            } finally {
                renderLists.set(token.manager, childLists);
            }
        }

        boolean promotePortalView(net.minecraft.client.renderer.LevelRenderer renderer, int doorId) throws Exception {
            initialize(renderer);
            Object cachedLists = portalLists.get(doorId);
            if (!present || cachedLists == null) return false;
            Object sodiumRenderer = getWorldRenderer.invoke(renderer);
            Object manager = sectionManager.get(sodiumRenderer);
            // Ownership changes on traversal. The reverse view needs an independent snapshot.
            Object mainLists = snapshots.copy(renderLists.get(manager), null);
            scheduleUpdate.invoke(sodiumRenderer);
            renderLists.set(manager, cachedLists);
            portalLists.put(doorId, mainLists);
            scheduleUpdate.invoke(sodiumRenderer);
            return true;
        }

        private void initialize(net.minecraft.client.renderer.LevelRenderer renderer) throws Exception {
            if (initialized) return;
            ClassLoader loader = renderer.getClass().getClassLoader();
            String prefix;
            Class<?> extension;
            try {
                prefix = "net.caffeinemc.mods.sodium.client.";
                extension = Class.forName(prefix + "world.LevelRendererExtension", false, loader);
            } catch (ClassNotFoundException modernAbsent) {
                prefix = "me.jellysquid.mods.sodium.client.";
                try {
                    extension = Class.forName(prefix + "world.WorldRendererExtended", false, loader);
                } catch (ClassNotFoundException absent) {
                    initialized = true;
                    return;
                }
            }
            Class<?> viewport = Class.forName(prefix + "render.viewport.Viewport", false, loader);
            if (!com.stardew.craft.compat.render.TownDoorRendererCompatibility.TerrainViewport.class.isAssignableFrom(viewport)) {
                throw new IllegalStateException("Sodium doorway visibility hooks unavailable for " + viewport.getName());
            }
            Class<?> sodiumRenderer = Class.forName(prefix + "render.SodiumWorldRenderer", false, loader);
            Class<?> manager = Class.forName(prefix + "render.chunk.RenderSectionManager", false, loader);
            Class<?> lists = Class.forName(prefix + "render.chunk.lists.SortedRenderLists", false, loader);
            getWorldRenderer = extension.getMethod("sodium$getWorldRenderer");
            scheduleUpdate = sodiumRenderer.getMethod("scheduleTerrainUpdate");
            emptyLists = lists.getMethod("empty").invoke(null);
            sectionManager = sodiumRenderer.getDeclaredField("renderSectionManager");
            renderLists = manager.getDeclaredField("renderLists");
            sectionManager.setAccessible(true);
            renderLists.setAccessible(true);
            present = true;
            initialized = true;
        }

        private record Token(int doorId, Object renderer, Object manager, Object outerLists) {
            private static final Token NONE = new Token(-1, null, null, null);
        }
    }

    /** Isolates Iris state shared by all views, including LevelRenderer's local pipeline reference. */
    private static final class IrisContext {
        private boolean initialized;
        private Field pipeline;
        private Method getPipelineManager;
        private Field managerPipeline;
        private Object capturedState;
        private Field[] capturedFields;
        private Field[] systemFields;
        private Field[] rendererFields;
        private Field[] immediateFields;

        Token swapOut(net.minecraft.client.renderer.LevelRenderer renderer) throws ReflectiveOperationException {
            initialize(renderer);
            if (pipeline == null) return Token.NONE;
            if (TownDoorIrisPipeline.nested() == null) {
                throw new IllegalStateException("Iris nested-pipeline hooks are unavailable; refusing recursive shader-pack rendering");
            }
            Object old = pipeline.get(renderer);
            var captured = TownDoorRenderSnapshot.capture(capturedState, capturedFields);
            var system = TownDoorRenderSnapshot.capture(null, systemFields);
            var level = TownDoorRenderSnapshot.capture(renderer, rendererFields);
            var immediate = TownDoorRenderSnapshot.capture(null, immediateFields);
            Object manager = getPipelineManager.invoke(null);
            Object previous = managerPipeline.get(manager);
            managerPipeline.set(manager, TownDoorIrisPipeline.nested());
            pipeline.set(renderer, null);
            return new Token(renderer, old, captured, system, level, immediate, manager, previous);
        }

        void restore(Token token) throws IllegalAccessException {
            if (token == Token.NONE) return;
            try {
                token.captured.restore();
            } finally {
                try {
                    token.system.restore();
                } finally {
                    try {
                        token.level.restore();
                    } finally {
                        try {
                            token.immediate.restore();
                        } finally {
                            try { pipeline.set(token.renderer, token.pipeline); }
                            finally { managerPipeline.set(token.manager, token.managerPipeline); }
                        }
                    }
                }
            }
        }

        private void initialize(net.minecraft.client.renderer.LevelRenderer renderer) throws ReflectiveOperationException {
            if (initialized) return;
            ClassLoader loader = renderer.getClass().getClassLoader();
            Class<?> captured;
            try {
                captured = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState", false, loader);
            } catch (ClassNotFoundException absent) {
                initialized = true;
                return;
            }
            Field nextPipeline = renderer.getClass().getDeclaredField("pipeline");
            nextPipeline.setAccessible(true);
            capturedState = captured.getField("INSTANCE").get(null);
            capturedFields = TownDoorRenderSnapshot.fields(captured, "gbufferModelView", "gbufferProjection",
                    "fogColor", "fogDensity", "darknessLightFactor", "tickDelta", "realTickDelta",
                    "currentRenderedBlockEntity", "currentRenderedEntity", "currentRenderedItem",
                    "currentAlphaTest", "cloudTime");
            systemFields = TownDoorRenderSnapshot.withOptional(new Field[0], Class.forName("net.irisshaders.iris.gl.IrisRenderSystem", false, loader),
                    "cullingState");
            rendererFields = TownDoorRenderSnapshot.withOptional(new Field[0], renderer.getClass(), "overrideFrustum");
            getPipelineManager = Class.forName("net.irisshaders.iris.Iris", false, loader).getMethod("getPipelineManager");
            managerPipeline = Class.forName("net.irisshaders.iris.pipeline.PipelineManager", false, loader).getDeclaredField("pipeline");
            managerPipeline.setAccessible(true);
            immediateFields = TownDoorRenderSnapshot.irisImmediateFields(
                    Class.forName("net.irisshaders.iris.vertices.ImmediateState", false, loader));
            pipeline = nextPipeline;
            initialized = true;
        }

        private record Token(Object renderer, Object pipeline, TownDoorRenderSnapshot captured,
                             TownDoorRenderSnapshot system, TownDoorRenderSnapshot level, TownDoorRenderSnapshot immediate,
                             Object manager, Object managerPipeline) {
            private static final Token NONE = new Token(null, null, null, null, null, null, null, null);
        }
    }

}
