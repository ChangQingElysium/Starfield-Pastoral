package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.model.nativebb.BlockbenchAssets;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.mining.MountainBoulder;
import com.stardew.craft.mining.MountainLandslide;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class MountainWorksite {
    private static final Vec3 STREAM = new Vec3(75.7, 80.81, -146.0);
    private static final Vec3 UPPER_SEAM = new Vec3(76.5, 82.9, -145.66);
    private static final Vec3 LOWER_SEAM = new Vec3(74.1, 81.65, -145.57);
    private static final Vec3 ENTRANCE = new Vec3(84, 81, -145.72);
    private static final Crew STRIKER = new Crew("mountain_striker");
    private static final Crew DRILLER = new Crew("mountain_driller");
    private static final ModelResourceLocation HAT = prop("hardhat");
    private static final ModelResourceLocation PLANS = prop("plans");
    private static final ModelResourceLocation COMPRESSOR = prop("compressor");
    private static final ResourceLocation MORRIS_SKIN = id("textures/entity/npc/morris.png");
    private static final ResourceLocation MORRIS_GEO = id("geo/entity/npc/morris.geo.json");
    private static final ResourceLocation MORRIS_ANIMATION = id("animations/entity/npc/morris.animation.json");
    private static final BlockPos WORK_LIGHT = new BlockPos(75,84,-143);
    private static net.minecraft.client.multiplayer.ClientLevel litLevel;
    private static final BlockState LIGHT = Blocks.LIGHT.defaultBlockState()
            .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15);
    private static NativeNpcModel morris;
    private static NativeNpcPose morrisPose;

    private static ResourceLocation id(String path) { return new ResourceLocation("stardewcraft", path); }
    private static ModelResourceLocation prop(String name) {
        return new ModelResourceLocation(id("event/mountain/" + name), "standalone");
    }

    @EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            event.register(HAT);
            event.register(PLANS);
            event.register(COMPRESSOR);

        }
    }

    private static final class Crew {
        final String id;
        final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
        NativeNpcModel model, nightUniform;
        NativeNpcPose pose;

        Crew(String id) { this.id = id; }

        void draw(PoseStack stack, MultiBufferSource buffers, double x, double y, double z,
                  float yaw, double seconds, boolean night) {
            draw(stack, buffers, x, y, z, yaw, seconds, night, false, false, 0, 0, 0);
        }

        void draw(PoseStack stack, MultiBufferSource buffers, double x, double y, double z,
                  float yaw, double seconds, boolean night, boolean carrying, boolean plank, double grip, double step, double crouch) {
            var asset = NativeNpcAssets.model(id);
            if (asset == null) return;
            if (asset != model) {
                model = asset;
                pose = new NativeNpcPose(asset);
                nightUniform = "mountain_striker".equals(id) ? new NativeNpcModel(asset.version(),
                        "stardewcraft:textures/event/mountain/night_worker.png", asset.bones(), asset.quads(), asset.clips(), asset.profile()) : asset;
            }
            pose.reset();
            if (carrying) {
                double stride = Math.sin(seconds * 9) * step;
                if (pose.hasBone("hammer_tool")) {
                    pose.setOpacity("hammer_tool", 0);
                    pose.addRotation("hammer_grip", 110, 0, 0);
                } else if (pose.hasBone("hammer_grip")) {
                    pose.setOpacity("hammer_grip", 0);
                }
                double reach = plank ? grip : -grip;
                pose.addRotation("arm_left", 48 * reach, 0, -8 * grip);
                pose.addRotation("arm_right", 48 * reach, 0, 8 * grip);
                pose.addRotation("forearm_left", 28 * reach, 0, 0);
                pose.addRotation("forearm_right", 28 * reach, 0, 0);
                pose.addRotation("leg_left", 23 * stride, 0, 0);
                pose.addRotation("leg_right", -23 * stride, 0, 0);
                pose.addPosition("root", 0, Math.abs(stride) * .55, 0);
            } else {
                pose.apply("animation." + id + (night && "mountain_striker".equals(id) ? ".night_work" : ".work"), seconds);
            }
            if (crouch > 0) {
                // Bring the mine worker's hammer down to the top of the low station connector.
                pose.addRotation("body", -45 * crouch, 0, 0);
                pose.addPosition("root", 0, -2.9 * crouch, 0);
                for (String side : new String[]{"left", "right"}) {
                    pose.blendRotation("leg_" + side, 50, 0, 0, crouch);
                    pose.blendRotation("shin_" + side, -98, 0, 0, crouch);
                    pose.blendRotation("foot_" + side, 48, 0, 0, crouch);
                }
            }
            stack.pushPose();
            stack.translate(x, y, z);
            stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
            var level = Minecraft.getInstance().level;
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(x, y + 1, z));
            if (night) light = net.minecraft.client.renderer.LightTexture.pack(
                    Math.max(9, net.minecraft.client.renderer.LightTexture.block(light)),
                    net.minecraft.client.renderer.LightTexture.sky(light));
            renderer.renderGeometry(stack, buffers, light, night ? nightUniform : model, pose);
            if (plank) {
                stack.pushPose();
                var palm = pose.boneMatrix("forearm_left").transformPosition(5.39F, 12.4F, -.15F,
                        new org.joml.Vector3f());
                stack.translate(-18.5, palm.y + 1.4, palm.z - 2.5);
                stack.scale(37, 3, 5);
                drawBlock(stack, buffers, Blocks.OAK_PLANKS.defaultBlockState(), light);
                stack.popPose();
            }
            stack.popPose();
        }
    }

    private MountainWorksite() {}

    private static String scene() {
        var e = EventPlayer.get().currentEvent();
        return e == null ? "" : e.id();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY || !ClientPlayerDataCache.isSynced()) return;
        var cam = e.getCamera().getPosition();
        if (cam.distanceToSqr(ENTRANCE) > 96 * 96) return;
        var pose = e.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        float partial = e.getPartialTick();
        double seconds = (mc.level.getGameTime() + partial) / 20.0;
        String eventId = scene();
        boolean repairing = MountainBoulder.isScene(eventId);
        if (repairing) shore(pose, buffers);
        if (!MountainLandslide.isCleared(StardewTimeHud.getClientTimeCache().getAbsoluteDay())) {
            placed(pose, buffers, COMPRESSOR,86.3,81,-144.85,170,1,1,1);
            STRIKER.draw(pose, buffers, 85.0, 81, -144.76, 132, seconds, false);
            drawStone(pose, buffers, ModBlocks.LARGE_BOULDER.get().defaultBlockState(), 83.4,80.92,-145.78,15,.95f,1.29f,.8f);
            drawStone(pose, buffers, ModBlocks.LARGE_BOULDER.get().defaultBlockState(), 84.56,80.93,-145.86,-24,.9f,1.03f,.85f);
            drawStone(pose, buffers, ModBlocks.MINE_STONE_42.get().defaultBlockState(), 84.02,82.23,-145.41,29,1.65f,1.74f,1.2f);
            drawStone(pose, buffers, ModBlocks.MINE_STONE_32.get().defaultBlockState(), 83.39,81.23,-144.95,-17,1.24f,1.24f,1.21f);
            drawStone(pose, buffers, ModBlocks.MINE_STONE_42.get().defaultBlockState(), 84.52,81.14,-144.87,67,1.1f,1.1f,.9f);
        }
        if (repairing) {
            float tick = EventPlayer.get().presentationTick() + partial;
            boolean joja = MountainBoulder.JOJA.equals(eventId);
            clearStreamRock(pose, buffers, tick, joja);
            if (joja) streamCrew(pose, buffers, tick);
        }
        pose.popPose();
    }

    private static void streamCrew(PoseStack pose, MultiBufferSource buffers, float tick) {
        double time = tick / 20;
        placed(pose, buffers, COMPRESSOR,71.82,81,-142.9,181,1.26f,1.22f,1.2f);
        float step = streamEase(tick, 109, 137);
        double wedgeTime = Math.max(0, Math.min(3.3, (tick - 36) / 20));
        STRIKER.draw(pose, buffers, 72.87 - .72 * step, 81, -144.55 + .48 * step,
                -82, step > 0 ? time : wedgeTime, true, step > 0, false, 0,
                Math.sin(step * Math.PI), step > 0 ? 0 : .45);
        float retreat = streamEase(tick, 87, 120);
        DRILLER.draw(pose, buffers, 76.45 + 2.1 * retreat, 83 - 2 * retreat,
                -145.82 + 1.19 * retreat, retreat > 0 ? 65 : 0,
                retreat > 0 ? time : Math.max(0, time - .9), true,
                retreat > 0, false, 0, Math.sin(retreat * Math.PI), 0);
        drawMorris(pose, buffers, time, 78.48, 81, -142.44, 142);
    }

    private static float streamEase(float tick, int start, int end) {
        float t = net.minecraft.util.Mth.clamp((tick - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void clearStreamRock(PoseStack pose, MultiBufferSource buffers, float tick, boolean joja) {
        moveRubble(pose, buffers, ModBlocks.MINE_STONE_42.get().defaultBlockState(), UPPER_SEAM,
                new Vec3(78.86,81,-144.39), tick, joja ? 77 : 72, 118, 1.0F, joja);
        moveRubble(pose, buffers, ModBlocks.MINE_STONE_32.get().defaultBlockState(), LOWER_SEAM,
                new Vec3(72.23,81,-143.98), tick, joja ? 99 : 83, 138, .85F, joja);
        moveRubble(pose, buffers, ModBlocks.LARGE_BOULDER.get().defaultBlockState(),
                new Vec3(75.89,81,-145.69), new Vec3(79.20,81,-144.98),
                tick, MountainBoulder.OPEN_CHANNEL_TICK, 151, 1.18F, joja);
    }

    private static void moveRubble(PoseStack pose, MultiBufferSource buffers, BlockState stone,
                                   Vec3 seam, Vec3 bank, float tick, int from, int until, float scale, boolean joja) {
        if (tick < from) return;
        float amount = streamEase(tick, from, until);
        Vec3 pos = seam.lerp(bank, amount);
        double arc = Math.sin(amount * Math.PI) * (joja ? .12 : 1.1);
        drawStone(pose, buffers, stone, pos.x, pos.y + arc, pos.z, 13 + 74 * amount,
                scale, .75F * scale, scale);
    }

    static void drawMinecartCrew(PoseStack stack, MultiBufferSource buffers, double porterX,
                                 double strideTime, double workTime, double grip, double step, float porterYaw, double crouch) {
        STRIKER.draw(stack, buffers, porterX, 64, 26.52, porterYaw, strideTime, true, true, false, grip, step, 0);
        STRIKER.draw(stack, buffers, 125.34, 64, 26.74, 180, workTime, true, false, false, 0, 0, crouch);
        drawMorris(stack, buffers, workTime, 125.75, 64, 23.6, 25);
    }

    static void drawGreenhouseWorker(PoseStack stack, MultiBufferSource buffers, Vec3 position,
                                      double time, double lift, double steps) {
        if (lift > 0) {
            STRIKER.draw(stack, buffers, position.x, position.y, position.z, 180, time, true,
                    true, false, -lift, steps, 0);
        } else {
            STRIKER.draw(stack, buffers, position.x, position.y, position.z, 180, time, true);
        }
    }

    static void drawCinemaCrew(PoseStack stack, MultiBufferSource buffers, Vec3 left, Vec3 right, double time) {
        STRIKER.draw(stack, buffers, left.x, left.y, left.z, 180, time, true);
        STRIKER.draw(stack, buffers, right.x, right.y, right.z, 180, time + .565, true);
        drawMorris(stack, buffers, time, 54.35, 66, -45.65, 160);
    }

    static void drawBusCrew(PoseStack stack, MultiBufferSource buffers, Vec3 frontHub, Vec3 rearHub, double time) {
        // At impact the right-hand hammer reaches 0.48 blocks left and 1.04 forward.
        STRIKER.draw(stack, buffers, frontHub.x + .48, frontHub.y - 11.0 / 16, frontHub.z + 1.24,
                180, time, true, false, false, 0, 0, 1);
        STRIKER.draw(stack, buffers, rearHub.x + .48, rearHub.y - 11.0 / 16, rearHub.z + 1.24,
                180, time + .35, true, false, false, 0, 0, 1);
        drawMorris(stack, buffers, time, -63.45, 64, -61.85, -94);
    }

    static void drawBridgeCrew(PoseStack stack, MultiBufferSource buffers, double time) {
        STRIKER.draw(stack, buffers, 133.4, 81, -117.55, -90, time, true);
        STRIKER.draw(stack, buffers, 142.65, 81, -117.35, 90, time + .3, true);
        double x = 129.6 + Math.min(2.6, time * .67);
        double step = 1 - streamEase((float) time * 20, 64, 78);
        STRIKER.draw(stack, buffers, x, 81, -115.8, -90, time, true, true, true, 1, step, 0);
        drawMorris(stack, buffers, time, 131.75, 81, -118.6, -140);
        drawStone(stack, buffers, Blocks.BARREL.defaultBlockState(), 144.75, 81, -118.55, 12, .72f, .76f, .72f);
        drawStone(stack, buffers, Blocks.OAK_PLANKS.defaultBlockState(), 144.85, 81, -116.1, -9, 1.8f, .18f, .58f);
        drawStone(stack, buffers, Blocks.OAK_PLANKS.defaultBlockState(), 144.7, 81.18, -116.13, 4, 1.52f, .14f, .43f);
        drawStone(stack, buffers, Blocks.LANTERN.defaultBlockState(), 144.75, 81.76, -118.55, 0, 1, 1, 1);
        drawStone(stack, buffers, Blocks.LANTERN.defaultBlockState(), 132.6, 81, -118.35, 0, 1, 1, 1);
    }

    private static void drawMorris(PoseStack stack, MultiBufferSource buffers, double time, double x, double y, double z, float yaw) {
        // Share the live Joja NPC's geometry, UVs, glasses and idle animation, including pack replacements.
        var asset = BlockbenchAssets.get(MORRIS_GEO, MORRIS_ANIMATION);
        if (morris != asset) {
            morris = asset;
            morrisPose = new NativeNpcPose(asset);
        }
        morrisPose.reset();
        morrisPose.apply("idle", time);
        morrisPose.addRotation("head", 5 + 2 * Math.sin(time * 2), 12, 0);
        morrisPose.addRotation("arm_left", 13, 0, -3);
        morrisPose.addRotation("elbow_left", 33, 0, 0);
        stack.pushPose();
        stack.translate(x, y, z);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
        int light = siteLight(x,y+1,z,12);
        var frame = new BlockbenchFrame(asset,morrisPose);
        frame.render(stack,buffers,new BlockbenchFrame.Material() {
            public RenderType type(int bone) { return RenderType.entityCutoutNoCull(MORRIS_SKIN); }
            public int light(int bone) { return light; }
        },OverlayTexture.NO_OVERLAY,0xffffffff);
        attachment(stack,buffers,"head",HAT,0,28.50,-.18,1.10f,light);
        attachment(stack,buffers,"elbow_left",PLANS,-6.0,10.4,-.95,1,light);
        stack.popPose();
    }

    private static void attachment(PoseStack stack, MultiBufferSource buffers, String bone,
                                   ModelResourceLocation model, double x, double y, double z, float scale, int light) {
        stack.pushPose();
        com.stardew.craft.port.PortVertex.mulPose(stack, morrisPose.boneMatrix(bone));
        stack.translate(x,y,z);
        stack.scale(16*scale,16*scale,16*scale*(model == HAT ? 1.12f : 1f));
        stack.translate(-.5,0,-.5);
        renderProp(stack,buffers,model,light);
        stack.popPose();
    }

    private static void placed(PoseStack stack, MultiBufferSource buffers, ModelResourceLocation model,
                               double x, double y, double z, float yaw, float w, float h, float d) {
        stack.pushPose();
        stack.translate(x,y,z);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.scale(w,h,d);
        stack.translate(-.5,0,-.5);
        renderProp(stack,buffers,model,siteLight(x,y+1,z+1,11));
        stack.popPose();
    }

    static int siteLight(double x,double y,double z,int minimum) {
        int ambient = LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(x,y,z));
        return LightTexture.pack(Math.max(minimum,LightTexture.block(ambient)),LightTexture.sky(ambient));
    }

    private static void renderProp(PoseStack stack, MultiBufferSource buffers, ModelResourceLocation model, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(model),1,1,1,light,OverlayTexture.NO_OVERLAY);
    }

    private static void shore(PoseStack stack, MultiBufferSource buffers) {
        // The stream and east-west timber deck already exist in the town template. Follow its real edges.
        var log = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        var rail = Blocks.SPRUCE_PLANKS.defaultBlockState();
        for (double x : new double[]{73.14,74.68,76.22,77.78})
            drawStone(stack,buffers,log,x,80.95,-142.09,0,.15f,.76f,.16f);
        for (double y : new double[]{81.20,81.54})
            drawStone(stack,buffers,rail,75.46,y,-142.06,0,4.66f,.12f,.12f);
        // The source mine has a small lantern on the outside of its right timber jamb.
        drawStone(stack,buffers,Blocks.LANTERN.defaultBlockState(),86.42,83.28,-144.68,0,.72f,.78f,.72f);

    }

    static void drawStone(PoseStack pose, MultiBufferSource buffers, BlockState state, double x, double y,
                                  double z, float yaw, float width, float height, float depth) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(width,height,depth);
        pose.translate(-.5,0,-.5);
        drawBlock(pose, buffers, state, siteLight(x, y + 1, z + 1, 9));
        pose.popPose();
    }

    private static void drawBlock(PoseStack pose, MultiBufferSource buffers, BlockState state, int light) {
        var renderer = Minecraft.getInstance().getBlockRenderer();
        renderer.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                state, renderer.getBlockModel(state), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }

    // WorldChangeEvent lights the work face and the adjacent banks. This light exists only
    // in the watching client. Never replace a server block or retain it after the scene.
    private static void updateWorkLight(net.minecraft.client.multiplayer.ClientLevel level, boolean active) {
        if (litLevel != null && (level != litLevel || !active)) {
            if (litLevel.hasChunkAt(WORK_LIGHT) && litLevel.getBlockState(WORK_LIGHT) == LIGHT)
                litLevel.setBlock(WORK_LIGHT, Blocks.AIR.defaultBlockState(), 3);
            litLevel = null;
        }
        if (active && litLevel == null && level.hasChunkAt(WORK_LIGHT)
                && level.getBlockState(WORK_LIGHT).is(Blocks.AIR)) {
            level.setBlock(WORK_LIGHT, LIGHT, 3);
            litLevel = level;
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        updateWorkLight(mc.level, mc.level != null && mc.level.dimension() == ModDimensions.STARDEW_VALLEY
                && MountainBoulder.isScene(scene()));
        if (mc.level == null || mc.player == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || mc.player.position().distanceToSqr(ENTRANCE) > 40 * 40) return;
        long tick = mc.level.getGameTime();
        // The four stone contacts in mountain_striker.work, on its 5.9-second loop.
        int workTick = (int) (tick % 118);
        if (ClientPlayerDataCache.isSynced() && !MountainLandslide.isCleared(StardewTimeHud.getClientTimeCache().getAbsoluteDay())
                && (workTick == 39 || workTick == 60 || workTick == 82 || workTick == 104))
            sound(ModSounds.HAMMER.get(), ENTRANCE, .64f);
        var scene = EventPlayer.get();
        if (MountainBoulder.JUNIMO.equals(scene())) {
            int t = scene.presentationTick();
            MinecartRepairArt.moveHelper("west_stream_helper", 0x54b94a, new Vec3(71.85,81,-141.67),
                    new Vec3(72.37,81,-144.68), t, 0, LOWER_SEAM);
            MinecartRepairArt.moveHelper("east_stream_helper", 0xffdb36, new Vec3(79.25,81,-142.25),
                    new Vec3(78.53,81,-144.49), t, 4, UPPER_SEAM);
            if (t >= 38 && t <= 146 && t % 3 == 0) {
                Vec3 seam = t % 2 == 0 ? LOWER_SEAM : UPPER_SEAM;
                mc.level.addParticle(ParticleTypes.END_ROD, seam.x + mc.level.random.nextGaussian() * .37,
                        seam.y + mc.level.random.nextDouble() * .8, seam.z + .35, 0, .035, 0);
            }
            if (t == 43 || t == 74 || t == 119) sound(ModSounds.JUNIMO_MEEP1.get(), STREAM, .64F);
        } else if (MountainBoulder.JOJA.equals(scene())) {
            int t = scene.presentationTick();
            if (t >= 22 && t <= 78 && t % 5 == 0) dust(mc.level, UPPER_SEAM);
            if (t == 54 || t == 74 || t == 94) {
                dust(mc.level, LOWER_SEAM);
                sound(ModSounds.HAMMER.get(), LOWER_SEAM, .75F);
            }
        }
        if (MountainBoulder.isScene(scene())) {
            int t = scene.presentationTick();
            if (t == MountainBoulder.OPEN_CHANNEL_TICK) sound(ModSounds.WATER_SLOSH.get(), STREAM, .85F);
            if (t >= MountainBoulder.OPEN_CHANNEL_TICK && t < 157 && t % 3 == 0) {
                mc.level.addParticle(ParticleTypes.SPLASH, 75.8 + mc.level.random.nextGaussian() * .44,
                        80.97, -145.05 + (t - MountainBoulder.OPEN_CHANNEL_TICK) * .035, 0, .09, .15);
            }
        }
    }

    private static void dust(net.minecraft.client.multiplayer.ClientLevel level, Vec3 seam) {
        var stone = new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.CLIFF.get().defaultBlockState());
        for (int i = 0; i < 6; i++) {
            level.addParticle(stone, seam.x, seam.y, seam.z,
                    level.random.nextGaussian() * .12, level.random.nextDouble() * .1, .13);
        }
    }

    static void workJunimo(EventPlayer scene,String id,int color,double x,double z,int tick,int cycle,Vec3 workFace) {
        var mc = Minecraft.getInstance();
        var actor = scene.getActor(id);
        if (actor == null) {
            var helper = new JunimoEntity(ModEntities.JUNIMO.get(),mc.level);
            helper.setId(-(("mountain_works_" + id).hashCode() & Integer.MAX_VALUE) - 1);
            helper.addTag("mountain_boulder_helper");
            helper.setJunimoColor(color);
            helper.setNoAi(true);
            helper.setNoGravity(true);
            helper.setPos(x,81,z);
            mc.level.putNonPlayerEntity(helper.getId(), helper);
            scene.registerActor(id,helper);
            actor = helper;
        }
        double phase = Math.PI * 2 * tick / cycle;
        actor.setPos(x + Math.sin(phase)*.25,81.04+Math.abs(Math.sin(phase*2))*.16,z);
        float yaw = (float)Math.toDegrees(Math.atan2(actor.getX()-workFace.x,workFace.z-z));
        actor.setYRot(yaw);
        actor.setYBodyRot(yaw);
        actor.setYHeadRot(yaw);
    }

    static void sound(net.minecraft.sounds.SoundEvent sound,Vec3 origin,float volume) {
        Minecraft.getInstance().level.playLocalSound(origin.x,origin.y,origin.z,sound,SoundSource.BLOCKS,volume,1,false);
    }
}
