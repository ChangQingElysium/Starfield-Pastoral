package com.stardew.craft.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.tv.TVChannelData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import javax.annotation.Nullable;

/**
 * Renders animated channel sprites on the TV screen in the 3D world.
 * Mirrors original TV.cs TemporaryAnimatedSprite rendering:
 * - Each channel has an opening sprite and (for weather/fortune) a content sprite
 * - Weather and fortune channels have animated overlays on top
 * - Sprites are pre-sliced from Stardew UI atlases into standalone TV textures
 */
@SuppressWarnings("null")
public class TVScreenOverlayRenderer {

    // ==================== Active TV State ====================

    private static BlockPos activePos;
    private static int activeChannel;
    private static boolean activeContentPhase; // false=opening, true=content
    private static boolean isBigTV;
    private static long channelStartTime;

    // Weather/fortune overlay data (from payload)
    private static String weatherId;
    private static double dailyLuck;

    // ==================== Public API (called by TVScreen) ====================

    public static void setActiveTV(BlockPos pos, boolean bigTV) {
        activePos = pos;
        isBigTV = bigTV;
        activeChannel = 0;
        activeContentPhase = false;
    }

    public static void setChannel(int channel, String weather, double luck) {
        activeChannel = channel;
        activeContentPhase = false;
        weatherId = weather;
        dailyLuck = luck;
        channelStartTime = System.currentTimeMillis();
    }

    public static void setContentPhase() {
        activeContentPhase = true;
        channelStartTime = System.currentTimeMillis();
    }

    public static void clearActiveTV() {
        activePos = null;
        activeChannel = 0;
        activeContentPhase = false;
    }

    // ==================== Screen Area Definitions ====================

    // tv_1 (floor TV): screen from (1,3,1.5) to (15,13,1.5) in model coords
    private static final float TV1_X0 = 1f / 16f, TV1_X1 = 15f / 16f;
    private static final float TV1_Y0 = 3f / 16f, TV1_Y1 = 13f / 16f;
    private static final float TV1_Z = 1.5f / 16f - 0.001f;

    // tv_2 (plasma TV): screen from (-15,5,9.25) to (15,25,9.25) in model coords
    private static final float TV2_X0 = -15f / 16f, TV2_X1 = 15f / 16f;
    private static final float TV2_Y0 = 5f / 16f, TV2_Y1 = 25f / 16f;
    private static final float TV2_Z = 9.25f / 16f - 0.001f;

    // Extra offset for overlay on top of screen sprite
    private static final float OVERLAY_Z_OFFSET = -0.0005f;

    private static final SpriteData CONSOLE = new SpriteData(
            ResourceLocation.parse("stardewcraft:textures/gui/cursors.png"), 704, 2256, 167, 1714, 19, 14, 3, 100);
    private static final SpriteData GRIDBALL = new SpriteData(
            ResourceLocation.parse("stardewcraft:textures/gui/night_market/mermaid/temporary_sprites_1.png"),
            512, 640, 368, 336, 19, 14, 7, 5000);
    private static final SpriteData PUFF = new SpriteData(
            ResourceLocation.parse("stardewcraft:textures/gui/overnight/animations.png"), 640, 3328, 0, 27 * 64, 64, 64, 8, 50);
    private static java.util.UUID puffActor;
    private static final int[] puffStart = {-100, -100};

    public static void consolePuff(com.stardew.craft.cutscene.runtime.EventPlayer scene, boolean right) {
        var actor = scene.getActor("abigail");
        if (actor == null) return;
        if (!actor.getUUID().equals(puffActor)) {
            java.util.Arrays.fill(puffStart, -100);
            puffActor = actor.getUUID();
        }
        puffStart[right ? 1 : 0] = scene.presentationTick();
    }

    private static final ResourceLocation RIVER_ROAD = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "1_river_road");
    private static final SpriteData HOUSE_STATIC = new SpriteData(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/cursors_1_6.png"),
            512, 512, 386, 334, 36, 28, 3, 40);
    private static BlockPos houseTv;
    private static long nextHouseScan;

    private static BlockPos houseTelevision(net.minecraft.client.multiplayer.ClientLevel level, BlockPos camera) {
        if (!com.stardew.craft.weather.GreenRainView.isActive(level, camera)) return null;
        var room = com.stardew.craft.api.v1.world.StardewLocations.get(RIVER_ROAD).orElse(null);
        if (room == null || !room.contains(level.dimension().location(), camera)) return null;
        if (houseTv != null && level.getBlockState(houseTv).is(com.stardew.craft.block.ModBlocks.TV_1.get())) return houseTv;
        long now = level.getGameTime();
        if (nextHouseScan > now && nextHouseScan <= now + 20) return null;
        nextHouseScan = now + 20;
        for (var pos : BlockPos.betweenClosed(room.min(), room.max())) {
            var state = level.getBlockState(pos);
            if (state.is(com.stardew.craft.block.ModBlocks.TV_1.get()) && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) {
                houseTv = pos.immutable();
                return houseTv;
            }
        }
        houseTv = null;
        return null;
    }

    public static final class JunimoBroadcast implements com.stardew.craft.cutscene.command.EventCommand {
        @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer scene) {
            premiereSession = scene.sessionId();
            broadcastStart = scene.presentationTick();
        }
        @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer scene) {}
        @Override public boolean isComplete() { return true; }
    }

    private static long premiereSession = -1;
    private static int broadcastStart;
    private record BroadcastLayer(int y, int frames, int loops, int delay) {
        SpriteData sprite() { return new SpriteData(GRIDBALL.atlas, 512, 640, 393, y, 19, 14, frames, 90); }
    }
    private static final java.util.List<BroadcastLayer> JUNIMOS = java.util.List.of(
            new BroadcastLayer(350, 6, 86, 0), new BroadcastLayer(364, 4, 31, 11034),
            new BroadcastLayer(378, 6, 21, 22069));

    private static void drawPremiere(RenderLevelStageEvent event, com.stardew.craft.cutscene.runtime.EventPlayer scene) {
        var tv = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get("premiere_tv");
        var audience = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get("premiere_vincent");
        if (tv == null || audience == null) return;
        var facing = Direction.getNearest(audience.x - tv.x, 0, audience.z - tv.z);
        var mc = Minecraft.getInstance();
        var pos = BlockPos.containing(tv);
        int light = LevelRenderer.getLightColor(mc.level, pos.above());
        var state = com.stardew.craft.block.ModBlocks.TV_1.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
        var eye = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        stack.pushPose();
        stack.translate(tv.x - eye.x, tv.y - eye.y, tv.z - eye.z);
        stack.scale(1.55F, 1.55F, 1.55F);
        stack.translate(-.5, 0, -.5);
        mc.getBlockRenderer().renderSingleBlock(state, stack, buffers, light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        buffers.endBatch();
        if (premiereSession == scene.sessionId()) {
            double millis = (scene.presentationTick() - broadcastStart + event.getPartialTick().getGameTimeDeltaPartialTick(false)) * 50;
            var rt = RenderType.entityTranslucent(GRIDBALL.atlas);
            float depth = TV1_Z;
            for (var layer : JUNIMOS) {
                double age = millis - layer.delay;
                if (age >= 0 && age < 90L * layer.frames * layer.loops) {
                    drawScreenQuad(stack, buffers.getBuffer(rt), net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                            facing, TV1_X0, TV1_Y0, TV1_X1, TV1_Y1, depth, layer.sprite(),
                            (int)(age / 90) % layer.frames, 1);
                    buffers.endBatch(rt);
                }
                depth += OVERLAY_Z_OFFSET;
            }
        }
        stack.popPose();
    }

    // ==================== Rendering ====================

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var scene = com.stardew.craft.cutscene.runtime.EventPlayer.get();
        boolean arcade = scene.isRunning() && "abigail_bedroom_arcade".equals(scene.currentEvent().id())
                && scene.getActor("abigail") != null;
        BlockPos screenPos = arcade ? new BlockPos(21, 37, -41) : activePos;
        Minecraft mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        if (scene.isRunning() && "sam_composer_premiere".equals(scene.currentEvent().id())) {
            drawPremiere(event, scene);
            return;
        }
        var sportsTV = com.stardew.craft.shop.SaloonSportsRoom.TELEVISION;
        var clock = com.stardew.craft.client.hud.StardewTimeHud.getClientTimeCache();
        boolean reveal = scene.isRunning() && "alex_saloon_game".equals(scene.currentEvent().id());
        boolean sports = !arcade && level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && event.getCamera().getPosition().distanceToSqr(sportsTV.getCenter()) < 20 * 20
                && (reveal || clock.getCurrentDay() % 7 == 0 && clock.getCurrentTime() < 900)
                && level.getBlockState(sportsTV).getOptionalValue(com.stardew.craft.block.tv.TVBlock.SPORTS_BROADCAST).orElse(false)
                && (reveal || activePos == null || activeChannel == 0);
        if (sports) screenPos = sportsTV;
        boolean passive = !arcade && !sports && (screenPos == null || activeChannel == 0);
        if (passive) screenPos = houseTelevision(level, event.getCamera().getBlockPosition());
        if (screenPos == null) return;

        // Validate block still exists
        BlockState state = level.getBlockState(screenPos);
        if (!(state.getBlock() instanceof com.stardew.craft.block.tv.TVBlock)) {
            if (!arcade) clearActiveTV();
            return;
        }

        Direction facing = state.getValue(MapDecorStaticBlock.FACING);

        PoseStack poseStack = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);

        poseStack.pushPose();
        poseStack.translate(
                screenPos.getX() - cam.x,
                screenPos.getY() - cam.y,
                screenPos.getZ() - cam.z
        );

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int packedLight = LevelRenderer.getLightColor(level, screenPos.above());

        long now = System.currentTimeMillis();
        long elapsed = sports ? (reveal ? scene.presentationTick() : level.getGameTime()) * 50L : now - channelStartTime;

        // Select screen area based on TV type
        float x0, y0, x1, y1, z;
        if (state.is(com.stardew.craft.block.ModBlocks.RETRO_TV.get())) {
            x0 = 5f / 16f; x1 = 26f / 16f;
            y0 = 15f / 16f; y1 = 29f / 16f;
            z = 2f / 16f - 0.001f;
        } else if (state.is(com.stardew.craft.block.ModBlocks.BUDGET_TV.get())) {
            // Same receiver UV as the floor TV, centred at 7/8 scale on a seven-pixel stand.
            x0 = 1f/16 + TV1_X0 * .875f;
            x1 = 1f/16 + TV1_X1 * .875f;
            y0 = 7f/16 + TV1_Y0 * .875f;
            y1 = 7f/16 + TV1_Y1 * .875f;
            z = 2.3125f/16 - .001f;
        } else if (state.is(com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_tropical_tv"))) {
            // Two 21-pixel glass panels meet at x=8 in the island model.
            x0 = -13f / 16f; x1 = 29f / 16f;
            y0 = 10f / 16f; y1 = 38f / 16f;
            z = 4f / 16f - .001f;
        } else if (!arcade && !sports && !passive && isBigTV) {
            x0 = TV2_X0; y0 = TV2_Y0; x1 = TV2_X1; y1 = TV2_Y1; z = TV2_Z;
        } else {
            x0 = TV1_X0; y0 = TV1_Y0; x1 = TV1_X1; y1 = TV1_Y1; z = TV1_Z;
        }
        mirror = x0 + x1;

        // Draw main screen sprite
        SpriteData screenSprite = arcade
                ? CONSOLE
                : sports ? GRIDBALL : passive ? HOUSE_STATIC : getScreenSprite();
        if (screenSprite != null) {
            int frame = (int) ((elapsed / screenSprite.frameTimeMs) % screenSprite.frameCount);
            RenderType rt = RenderType.entityTranslucent(screenSprite.atlas);
            VertexConsumer vc = buffers.getBuffer(rt);
            if (!arcade && !sports && !passive && activeChannel == TVChannelData.CHANNEL_CURSED) {
                float w = x1 - x0, h = y1 - y0;
                float left = x0 + w * (isBigTV ? 56f / (4*42) : 8f / (2*42));
                float top = y1 - h * (isBigTV ? 32f / (4*28) : 8f / (2*28));
                float scale = isBigTV ? .75f : 1.5f;
                drawScreenQuad(poseStack, vc, packedLight, facing, left, top-h*16*scale/28,
                        left+w*16*scale/42, top, z, screenSprite, frame);
            } else drawScreenQuad(poseStack, vc, packedLight, facing, x0, y0, x1, y1, z, screenSprite, frame);
            buffers.endBatch(rt);
        }

        if (arcade && scene.getActor("abigail").getUUID().equals(puffActor)) {
            for (int side = 0; side < puffStart.length; side++) {
                int frame = scene.presentationTick() - puffStart[side];
                if (frame < 0 || frame >= PUFF.frameCount) continue;
                var rt = RenderType.entityTranslucent(PUFF.atlas);
                float center = side == 0 ? 1.15f : -.15f;
                float half = side == 0 ? .42f : -.42f;
                drawScreenQuad(poseStack, buffers.getBuffer(rt), packedLight, facing, center - half, .35f,
                        center + half, 1.19f, z - .12f, PUFF, frame);
                buffers.endBatch(rt);
            }
        }

        // Draw overlay sprite (weather or fortune) — only in content phase
        SpriteData overlaySprite = arcade || sports || passive ? null : getOverlaySprite();
        if (overlaySprite != null && activeContentPhase) {
            int oFrame = (int) ((elapsed / overlaySprite.frameTimeMs) % overlaySprite.frameCount);
            RenderType ort = RenderType.entityTranslucent(overlaySprite.atlas);
            VertexConsumer ovc = buffers.getBuffer(ort);

            float screenW = x1 - x0;
            float screenH = y1 - y0;

            // Overlay position within screen area (fractional, from original TV.cs)
            // Weather: screenPos + (3,3)*sizeModifier → (3/42, 3/28) of sprite space
            // Fortune: screenPos + (15,1)*sizeModifier → (15/42, 1/28) of sprite space
            float offX, offY;
            if (activeChannel == TVChannelData.CHANNEL_FORTUNE) {
                offX = 15f / 42f;
                offY = 1f / 28f;
            } else {
                offX = 3f / 42f;
                offY = 3f / 28f;
            }
            float overlayW = (13f / 42f) * screenW;
            float overlayH = (13f / 28f) * screenH;

            // Y offset is from the TOP of the screen (in Stardew, Y increases downward)
            float oy1Top = y1 - offY * screenH;
            float oy0Bot = oy1Top - overlayH;
            float ox0 = x0 + offX * screenW;

            drawScreenQuad(poseStack, ovc, packedLight, facing,
                    ox0, oy0Bot, ox0 + overlayW, oy1Top, z + OVERLAY_Z_OFFSET,
                    overlaySprite, oFrame);
            buffers.endBatch(ort);
        }

        poseStack.popPose();

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    // ==================== Sprite Selection ====================

    @Nullable
    private static SpriteData getScreenSprite() {
        return switch (activeChannel) {
            case TVChannelData.CHANNEL_CURSED -> new SpriteData(
                    ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/item/artifact/ancient_doll.png"),
                    16, 16, 0, 0, 16, 16, 1, 150);
            case TVChannelData.CHANNEL_STATIC -> new SpriteData(
                    ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/cursors_1_6.png"),
                    512, 512, 386, 334, 42, 28, 3, 40);
            case TVChannelData.CHANNEL_WEATHER -> activeContentPhase && "GreenRain".equals(weatherId)
                    ? new SpriteData(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/tv/screen/weather_greenrain.png"),
                            43, 28, 0, 0, 43, 28, 1, 9999)
                    : activeContentPhase
                    ? sprite("weather_content", 42, 28, 1, 9999)
                    : sprite("weather_intro", 42, 28, 2, 150);
            case TVChannelData.CHANNEL_FORTUNE -> {
                if (activeContentPhase) {
                    if (dailyLuck >= 0.1)
                        yield sprite("fortune_good_content", 42, 28, 1, 9999);
                    else if (dailyLuck <= -0.1)
                        yield sprite("fortune_bad_content", 42, 28, 1, 9999);
                    else
                        yield sprite("fortune_neutral_content", 42, 28, 1, 9999);
                } else {
                    yield sprite("fortune_intro", 42, 28, 2, 150);
                }
            }
            case TVChannelData.CHANNEL_TIPS ->
                    sprite("tips", 42, 28, 2, 150);
            case TVChannelData.CHANNEL_COOKING ->
                    sprite("cooking", 42, 28, 2, 150);
            case TVChannelData.CHANNEL_FISHING ->
                    sprite("fishing", 42, 28, 2, 150);
            default -> null;
        };
    }

    @Nullable
    private static SpriteData getOverlaySprite() {
        if (activeChannel == TVChannelData.CHANNEL_WEATHER) {
            return getWeatherOverlay();
        } else if (activeChannel == TVChannelData.CHANNEL_FORTUNE) {
            return getFortuneOverlay();
        }
        return null;
    }

    @Nullable
    private static SpriteData getWeatherOverlay() {
        if (weatherId == null) return null;
        return switch (weatherId) {
            case "GreenRain" -> new SpriteData(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/tv/overlay/weather/greenrain.png"),
                    78, 13, 0, 0, 13, 13, 6, 80);
            case "Snow"       -> sprite("weather_snow", 13, 13, 4, 100);
            case "Rain"       -> sprite("weather_rain", 13, 13, 4, 70);
            case "Storm"      -> sprite("weather_storm", 13, 13, 4, 120);
            case "WindSpring" -> sprite("weather_wind_spring", 13, 13, 4, 70);
            case "WindFall"   -> sprite("weather_wind_fall", 13, 13, 4, 70);
            case "Festival"   -> sprite("weather_festival", 13, 13, 4, 120);
            default           -> sprite("weather_sun", 13, 13, 4, 100);
        };
    }

    @Nullable
    private static SpriteData getFortuneOverlay() {
        if (dailyLuck < -0.07) {
            return sprite("fortune_very_bad", 13, 13, 4, 100);
        } else if (dailyLuck < -0.02) {
            return sprite("fortune_bad", 13, 13, 4, 100);
        } else if (dailyLuck > 0.07) {
            return sprite("fortune_very_good", 13, 13, 4, 100);
        } else if (dailyLuck > 0.02) {
            return sprite("fortune_good", 13, 13, 4, 100);
        } else {
            return sprite("fortune_neutral", 13, 13, 4, 100);
        }
    }

    private static SpriteData sprite(String name, int frameWidth, int frameHeight, int frameCount, int frameTimeMs) {
        return new SpriteData(tv(name), frameWidth * frameCount, frameHeight, 0, 0, frameWidth, frameHeight, frameCount, frameTimeMs);
    }

    private static ResourceLocation tv(String name) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/tv/" + name + ".png");
    }

    // ==================== Quad Drawing ====================

    /**
     * Draws a screen quad at the correct world position for the given facing direction.
     * Screen coordinates (scrX0..scrY1, scrZ) are defined in the model's default NORTH orientation.
     * The method transforms them to match the actual facing without UV mirroring.
     *
     * x is measured from the viewer's left edge of the screen; see the mirrored, rotated mapping below.
     */
    private static void drawScreenQuad(PoseStack poseStack, VertexConsumer vc, int packedLight,
                                        Direction facing,
                                        float scrX0, float scrY0, float scrX1, float scrY1, float scrZ,
                                        SpriteData sprite, int frame) {
        drawScreenQuad(poseStack, vc, packedLight, facing, scrX0, scrY0, scrX1, scrY1, scrZ, sprite, frame, mirror);
    }

    /** Sum of the active screen's left and right x (its centre doubled); set once per frame before drawing. */
    private static float mirror = 1f;

    /** Blockstate y-rotation (north 0, east 90, south 180, west 270) of a model-space point (x, z). */
    private static float[] rotate(Direction facing, float x, float z) {
        return switch (facing) {
            case EAST -> new float[]{1 - z, x};
            case SOUTH -> new float[]{1 - x, 1 - z};
            case WEST -> new float[]{z, 1 - x};
            default -> new float[]{x, z};
        };
    }

    private static void drawScreenQuad(PoseStack poseStack, VertexConsumer vc, int packedLight,
                                        Direction facing,
                                        float scrX0, float scrY0, float scrX1, float scrY1, float scrZ,
                                        SpriteData sprite, int frame, float mirrorSum) {
        float u0 = (float) (sprite.u + frame * sprite.frameWidth) / sprite.atlasWidth;
        float u1 = (float) (sprite.u + (frame + 1) * sprite.frameWidth) / sprite.atlasWidth;
        float v0 = (float) sprite.v / sprite.atlasHeight;
        float v1 = (float) (sprite.v + sprite.frameHeight) / sprite.atlasHeight;

        int lightU = packedLight & 0xFFFF;
        int lightV = (packedLight >> 16) & 0xFFFF;
        PoseStack.Pose last = poseStack.last();

        // Compute 4 vertex positions (BL, BR, TR, TL) and normal for each facing.
        // UV is always u0→u1 left-to-right from the viewer's perspective (non-mirrored).
        float bx0, by0, bz0; // BL
        float bx1, by1, bz1; // BR
        float bx2, by2, bz2; // TR
        float bx3, by3, bz3; // TL
        float nx, ny, nz;

        // Screen x runs from the viewer's left. In the default NORTH model the viewer looks toward +Z, so
        // their left is +X: mirror about the screen centre, then apply the blockstate y-rotation exactly
        // as the baked model is rotated. Background and overlays share this mapping in every facing.
        float mL = mirrorSum - scrX0, mR = mirrorSum - scrX1;
        float[] l = rotate(facing, mL, scrZ), r = rotate(facing, mR, scrZ);
        bx0 = l[0]; bz0 = l[1]; by0 = scrY0;
        bx1 = r[0]; bz1 = r[1]; by1 = scrY0;
        bx2 = r[0]; bz2 = r[1]; by2 = scrY1;
        bx3 = l[0]; bz3 = l[1]; by3 = scrY1;
        nx = facing.getStepX(); ny = 0; nz = facing.getStepZ();

        vc.addVertex(last, bx0, by0, bz0).setUv(u0, v1).setColor(255, 255, 255, 255)
                .setUv1(0, 10).setUv2(lightU, lightV).setNormal(nx, ny, nz);
        vc.addVertex(last, bx1, by1, bz1).setUv(u1, v1).setColor(255, 255, 255, 255)
                .setUv1(0, 10).setUv2(lightU, lightV).setNormal(nx, ny, nz);
        vc.addVertex(last, bx2, by2, bz2).setUv(u1, v0).setColor(255, 255, 255, 255)
                .setUv1(0, 10).setUv2(lightU, lightV).setNormal(nx, ny, nz);
        vc.addVertex(last, bx3, by3, bz3).setUv(u0, v0).setColor(255, 255, 255, 255)
                .setUv1(0, 10).setUv2(lightU, lightV).setNormal(nx, ny, nz);
    }

    // ==================== Sprite Data ====================

    private record SpriteData(
            ResourceLocation atlas, int atlasWidth, int atlasHeight,
            int u, int v, int frameWidth, int frameHeight,
            int frameCount, int frameTimeMs
    ) {}
}
