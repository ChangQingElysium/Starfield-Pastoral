package com.stardew.craft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.FlowerDanceDecorBlockEntity;
import com.stardew.craft.blockentity.LuauFestivalDecorBlockEntity;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.communitycenter.CraneMotion;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.CinemaCranePayload;
import com.stardew.craft.communitycenter.CinemaCrane;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class CinemaCraneRenderer {
    private enum Part {
        BRIDGE,DRUM,SPOOL,SPLICE,CABLE,HEAD,WEST,EAST,GATE,STICK,BUTTON,BEAR,BUNNY,PLUSH,
        FLOWER_POT("block/festival/dried_sunflowers/0"), FLOWER_HEADS("block/festival/dried_sunflowers/1"),
        RED_CANE("decor/festival/winter_star_large_red_candy_cane"),
        GREEN_CANE("decor/festival/winter_star_large_green_candy_cane"),
        GREEN_CANES("decor/festival/winter_star_green_candy_canes"),
        RED_CANES("decor/festival/winter_star_red_candy_canes"),
        MIXED_CANES("decor/festival/winter_star_mixed_candy_canes"),
        FLAMINGO("decor/festival/lawn_flamingo"),
        PLANT_A("decor/festival/seasonal_plant_a/spring"),
        PLANT_B("decor/festival/seasonal_plant_b/spring"),
        PLANT_C("decor/festival/seasonal_plant_c/spring"),
        PLANT_D("decor/festival/seasonal_plant_d/spring"),
        CARTON("decor/festival/winter_star_red_gift_box");
        final ModelResourceLocation id;
        Part() {
            id = new ModelResourceLocation(new ResourceLocation("stardewcraft",
                    "block/cinema/crane/moving/" + name().toLowerCase(java.util.Locale.ROOT)), "standalone");
        }
        Part(String model) {
            id = new ModelResourceLocation(new ResourceLocation("stardewcraft", model), "standalone");
        }
    }
    private static final Part[] TOYS={Part.BEAR,Part.BUNNY,Part.PLUSH};
    private record Miniature(float scale, float bottom, float centerZ) {}
    private static final Miniature MOVIE_STATUE = new Miniature(CraneMotion.MOVIE_STATUE_SCALE, 0, 8);
    private static final Miniature PALM = new Miniature(CraneMotion.PALM_SCALE, 0, 8);
    private static final Miniature LONG_PALM = new Miniature(CraneMotion.LONG_PALM_SCALE, 0, 8);
    private static final Miniature CACTUS = new Miniature(CraneMotion.CACTUS_SCALE, 0, 8);
    private static final Miniature BASKET = new Miniature(CraneMotion.BASKET_SCALE, 5, 8);
    private static final Miniature WINTER_TREE = new Miniature(.21f, 1, 15);
    private static final Miniature SMALL_PLUSH = new Miniature(.45f, 0, 7.894f);
    private static final Miniature FUTAN_BEAR = new Miniature(.56f, 0, 8.8f);
    private static final Miniature LOP = new Miniature(.39f, 0, 9.190f);
    private static final Miniature POSTER = new Miniature(.22f, 4, 14.5f);
    private static final Miniature HOUSE_PLANT = new Miniature(CraneMotion.HOUSE_PLANT_SCALE, 0, 8);
    private static final Miniature SERPENT = new Miniature(CraneMotion.SERPENT_SCALE, 0, 8);
    private static final Miniature HARVEST_PUMPKIN = new Miniature(CraneMotion.HARVEST_PUMPKIN_SCALE, 5, 12);
    private static final Miniature GRAVE_STONE = new Miniature(CraneMotion.GRAVE_STONE_SCALE, 0, 8);
    private static final Miniature PUMPKIN = new Miniature(.255f, 6, 12.5f);
    private static final ItemStack[] furniture = new ItemStack[CraneMotion.PRIZES];
    private static FlowerDanceDecorBlockEntity seasonalDecor;
    private static final RenderType SEASONAL_DECOR_CUTOUT = RenderType.entityCutoutNoCull(
            new ResourceLocation("stardewcraft", "textures/block/festival/seasonal_decor.png"));
    private static LuauFestivalDecorBlockEntity festiveTree;
    private static final RenderType TREE_CUTOUT = RenderType.entityCutout(
            new ResourceLocation("stardewcraft", "textures/block/festival/winter_star_tree.png"));
    private static CinemaCranePayload current;
    private static java.lang.ref.WeakReference<ClientLevel> room=new java.lang.ref.WeakReference<>(null);
    public static void receive(CinemaCranePayload packet) {
        current=packet;
        room=new java.lang.ref.WeakReference<>(Minecraft.getInstance().level);
    }
    @EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional e) {
            for (var part:Part.values()) e.register(part.id);
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var camera=e.getCamera().getPosition();
        for (var venue:CinemaAdmission.values()) {
            var root=venue.craneOrigin(mc.level);
            if (camera.distanceToSqr(root.getCenter())>22*22 || !mc.level.getBlockState(root).is(ModBlocks.CINEMA_CRANE.get())) continue;
            if (!e.getFrustum().isVisible(new AABB(root).inflate(3))) continue;
            boolean watching=current!=null && room.get()==mc.level && current.portal()==venue.portal;
            var motion=watching ? current.motion() : CraneMotion.REST;
            float age=(mc.level.getGameTime()-motion.start())+e.getPartialTick();
            var pose=e.getPoseStack();
            pose.pushPose();
            pose.translate(root.getX()-camera.x,root.getY()-camera.y,root.getZ()-camera.z);
            var facing = mc.level.getBlockState(root).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            if (facing == net.minecraft.core.Direction.SOUTH) {
                pose.translate(1, 0, 1);
                pose.mulPose(Axis.YP.rotationDegrees(180));
            }
            render(pose,motion,age,watching ? current.hatch() : -1,LevelRenderer.getLightColor(mc.level,root.relative(facing).above()));
            pose.popPose();
            mc.renderBuffers().bufferSource().endBatch(Sheets.cutoutBlockSheet());
        }
    }
    private static void pixels(PoseStack stack,float x,float y,float z) { stack.translate(x/16,y/16,z/16); }
    private static void turn(PoseStack stack,Axis axis,float angle,float x,float y,float z) {
        pixels(stack,x,y,z); stack.mulPose(axis.rotationDegrees(angle)); pixels(stack,-x,-y,-z);
    }
    private static void draw(PoseStack stack,Part part,int light) {
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),mc.renderBuffers().bufferSource().getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(part.id),1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
    // The authored cable has a full payout painted above the four texels visible at rest.
    private static void drawCable(PoseStack stack,float payout,int light) {
        var mc=Minecraft.getInstance();
        var model=mc.getModelManager().getModel(Part.CABLE.id);
        var out=mc.renderBuffers().bufferSource().getBuffer(Sheets.cutoutBlockSheet());
        for (var quad:model.getQuads(null,null,mc.level.random)) {
            var face=quad.getDirection();
            var sprite=quad.getSprite();
            float dv=(sprite.getV1()-sprite.getV0())*payout/sprite.contents().height();
            int[] data=quad.getVertices();
            for (int i=0;i<data.length;i+=data.length/4) {
                float x=Float.intBitsToFloat(data[i]),y=Float.intBitsToFloat(data[i+1]),z=Float.intBitsToFloat(data[i+2]);
                float u=Float.intBitsToFloat(data[i+4]),v=Float.intBitsToFloat(data[i+5]);
                if (y<.375f) y-=payout/16;
                else if (face.getAxis().isHorizontal()) v-=dv;
                PortVertex.of(out).addVertex(stack.last().pose(),x,y,z).setColor(-1).setUv(u,v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(stack.last(),face.getStepX(),face.getStepY(),face.getStepZ()).endVertex();
            }
        }
    }
    private static void drawWinterPrize(PoseStack stack, int index, int light) {
        pixels(stack, 8, -1, 12);
        if (index == CraneMotion.FESTIVE_TREE) {
            if (festiveTree == null) {
                festiveTree = new LuauFestivalDecorBlockEntity(
                        BlockPos.ZERO, ModBlocks.WINTER_STAR_TREE.get().defaultBlockState());
            }
            float scale = CraneMotion.FESTIVE_TREE_SCALE;
            stack.scale(scale, scale, scale);
            pixels(stack, -8, 0, -8);
            var client = Minecraft.getInstance();
            var buffers = client.renderBuffers().bufferSource();
            client.getBlockEntityRenderDispatcher().renderItem(festiveTree, stack, buffers, light, OverlayTexture.NO_OVERLAY);
            buffers.endBatch(TREE_CUTOUT);
            return;
        }
        if (index == CraneMotion.RED_CANE || index == CraneMotion.GREEN_CANE) {
            boolean green = index == CraneMotion.GREEN_CANE;
            stack.scale(.2f, .2f, .2f);
            pixels(stack, -8, -.2f, green ? -7.5f : -8.5f);
            draw(stack, green ? Part.GREEN_CANE : Part.RED_CANE, light);
            return;
        }

        // The separate canes sit in the lid; the jaw pads close on the carton walls.
        stack.pushPose();
        stack.scale(.27f, .115f, .27f);
        pixels(stack, -8, -.04f, -8);
        draw(stack, Part.CARTON, light);
        stack.popPose();
        pixels(stack, 0, 1.18f, 0);
        stack.scale(.22f, .22f, .22f);
        switch (index) {
            case CraneMotion.GREEN_CANES -> {
                pixels(stack, -9, -.2f, -7.5f);
                draw(stack, Part.GREEN_CANES, light);
            }
            case CraneMotion.RED_CANES -> {
                pixels(stack, -7.5f, -.2f, -6.5f);
                draw(stack, Part.RED_CANES, light);
            }
            case CraneMotion.MIXED_CANES -> {
                pixels(stack, -8.5f, -.2f, -6.5f);
                draw(stack, Part.MIXED_CANES, light);
            }
            default -> throw new IllegalArgumentException("Unknown candy set " + index);
        }
    }

    private static void drawBonusParcel(PoseStack stack, int index, int light) {
        pixels(stack, 8, -1, 12);
        stack.pushPose();
        stack.scale(CraneMotion.PARCEL_WIDTH_SCALE, .22f, CraneMotion.PARCEL_WIDTH_SCALE);
        pixels(stack, -8, -.04f, -8);
        draw(stack, Part.CARTON, light);
        stack.popPose();

        // The content label sits on the front of the physical carton and travels with it.
        pixels(stack, 0, 1.43f, -2.06f);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.scale(.17f, .17f, .008f);
        var mc = Minecraft.getInstance();
        if (furniture[index] == null) furniture[index] = CinemaCrane.prize(index);
        mc.getItemRenderer().renderStatic(furniture[index], ItemDisplayContext.GUI, light, OverlayTexture.NO_OVERLAY,
                stack, mc.renderBuffers().bufferSource(), mc.level, 0);
    }

    private static void drawPrize(PoseStack stack,int index,int light) {
        if (CraneMotion.isBonus(index)) {
            drawBonusParcel(stack, index, light);
            return;
        }
        if (index<TOYS.length) {
            draw(stack,TOYS[index],light);
            return;
        }
        var garden = CraneMotion.gardenModel(index);
        if (garden != null) {
            pixels(stack, 8, -1, 12);
            stack.scale(garden.scale(), garden.scale(), garden.scale());
            pixels(stack, -garden.centerX(), 0, -garden.centerZ());
            if (index == CraneMotion.SEASONAL_DECOR) {
                if (seasonalDecor == null) seasonalDecor = new FlowerDanceDecorBlockEntity(
                        BlockPos.ZERO, ModBlocks.SEASONAL_DECOR.get().defaultBlockState());
                var client = Minecraft.getInstance();
                var buffers = client.renderBuffers().bufferSource();
                client.getBlockEntityRenderDispatcher().renderItem(seasonalDecor, stack, buffers, light, OverlayTexture.NO_OVERLAY);
                buffers.endBatch(SEASONAL_DECOR_CUTOUT);
            } else {
                var part = switch (index) {
                    case CraneMotion.FLAMINGO -> Part.FLAMINGO;
                    case CraneMotion.PLANT_A -> Part.PLANT_A;
                    case CraneMotion.PLANT_B -> Part.PLANT_B;
                    case CraneMotion.PLANT_C -> Part.PLANT_C;
                    case CraneMotion.PLANT_D -> Part.PLANT_D;
                    default -> throw new IllegalArgumentException("Unknown garden model " + index);
                };
                draw(stack, part, light);
            }
            return;
        }
        if (CraneMotion.isWinterDisplayPrize(index)) {
            drawWinterPrize(stack, index, light);
            return;
        }
        if (index == CraneMotion.DRIED_FLOWERS) {
            pixels(stack,8,-1,12);
            stack.scale(.155f,.155f,.155f);
            pixels(stack,-8,0,-8);
            draw(stack,Part.FLOWER_POT,light);
            pixels(stack,0,16,0);
            draw(stack,Part.FLOWER_HEADS,light);
            return;
        }
        // ItemDisplayContext.NONE retains the complete furniture model in authored coordinates.
        Miniature model;
        if (CraneMotion.isSmallPlush(index)) model = SMALL_PLUSH;
        else if (CraneMotion.isPoster(index)) model = POSTER;
        else model = switch (index) {
            case CraneMotion.FUTAN_BEAR -> FUTAN_BEAR;
            case CraneMotion.FUTAN_RABBIT -> LOP;
            case CraneMotion.PALM -> PALM;
            case CraneMotion.LONG_PALM -> LONG_PALM;
            case CraneMotion.LONG_CACTUS -> CACTUS;
            case CraneMotion.SPRING_BASKET -> BASKET;
            case CraneMotion.WINTER_TREE -> WINTER_TREE;
            case CraneMotion.WALL_PUMPKIN -> PUMPKIN;
            case CraneMotion.JADE_PLANT, CraneMotion.OPAL_CACTUS, CraneMotion.HOUSE_PLANT -> HOUSE_PLANT;
            case CraneMotion.GREEN_SERPENT, CraneMotion.PURPLE_SERPENT -> SERPENT;
            case CraneMotion.HARVEST_PUMPKIN -> HARVEST_PUMPKIN;
            case CraneMotion.WUMBUS_STATUE, CraneMotion.BOBO_STATUE -> MOVIE_STATUE;
            case CraneMotion.GRAVE_STONE -> GRAVE_STONE;
            default -> throw new IllegalArgumentException("Unknown cabinet model " + index);
        };
        if (furniture[index] == null) furniture[index] = CinemaCrane.prize(index);
        var mc=Minecraft.getInstance();
        stack.pushPose();
        float scale=model.scale();
        var grip=CraneMotion.grip(index);
        pixels(stack,8+grip.bedX(),-1+(8-model.bottom())*scale,8+grip.bedZ()+(8-model.centerZ())*scale);
        stack.scale(scale,scale,scale);
        mc.getItemRenderer().renderStatic(furniture[index],ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,
                stack,mc.renderBuffers().bufferSource(),mc.level,0);
        stack.popPose();
    }
    private static void placedPrize(PoseStack stack,int prize,float x,float y,float z,float scale,int light) {
        var base = CraneMotion.grip(prize);
        pixels(stack,x,17+y,z);
        stack.scale(scale,scale,scale);
        pixels(stack,-8-base.bedX(),1,-8-base.bedZ());
        drawPrize(stack,prize,light);
    }
    // Draw in the very same cabinet space as the yoke and prize bed. The four ticks
    // bound the server's catch radius, even while the belt moves under the claw.
    private static void aimGuide(PoseStack stack, CraneMotion motion, CraneMotion.Pose pose, float age) {
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var layer = RenderType.debugQuads();
        var out = buffers.getBuffer(layer);
        int slot = motion.catchAt(pose.x(), pose.z(), age);
        float floor = 17.25f;
        if (slot >= 0) {
            var grip = motion.slotGrip(slot, age);
            double angle = Math.toRadians(grip.angle());
            floor += (float)(22 - grip.depth() - 5 * Math.cos(angle) - 1.5 * Math.sin(angle));
        }
        stack.pushPose();
        pixels(stack, pose.x(), floor, pose.z());
        stack.scale(1f / 16, 1f / 16, 1f / 16);
        for (float top = 34 - floor; top > 1.6f; top -= 3f)
            guideMark(stack, out, -.29f, top - 1.55f, -.29f, .29f, top, .29f);
        float radius = CraneMotion.CATCH_RADIUS;
        for (int turn = 0; turn < 4; turn++) {
            guideMark(stack, out, -.36f, 0, radius - .55f, .36f, .48f, radius + .55f);
            stack.mulPose(Axis.YP.rotationDegrees(90));
        }
        stack.popPose();
        buffers.endBatch(layer);
    }

    private static void guideMark(PoseStack stack, VertexConsumer out, float x0, float y0, float z0,
                                  float x1, float y1, float z1) {
        for (var face : GUIDE_FACES) {
            int color = switch (face) {
                case UP -> 0xfff3b4;
                case SOUTH, EAST -> 0xffc34e;
                case NORTH, WEST -> 0xfa993d;
                case DOWN -> 0xca6134;
            };
            var vertices = FaceInfo.fromFacing(face);
            for (int corner = 0; corner < 4; corner++) {
                var vertex = vertices.getVertexInfo(corner);
                float x = vertex.xFace == FaceInfo.Constants.MIN_X ? x0 : x1;
                float y = vertex.yFace == FaceInfo.Constants.MIN_Y ? y0 : y1;
                float z = vertex.zFace == FaceInfo.Constants.MIN_Z ? z0 : z1;
                out.vertex(stack.last().pose(), x, y, z).color(color | 0xff000000).endVertex();
            }
        }
    }
    private static final Direction[] GUIDE_FACES = Direction.values();

    private static void render(PoseStack stack,CraneMotion motion,float age,int hatch,int light) {
        var p=motion.pose(age);
        pixels(stack,10,0,10);
        stack.scale(.75f,.75f,.75f);
        if (motion.stage() == CraneMotion.ACROSS || motion.stage() == CraneMotion.DEPTH)
            aimGuide(stack, motion, p, age);
        stack.pushPose();
        pixels(stack,0,36,p.z()-CraneMotion.HOME_Z);
        draw(stack,Part.BRIDGE,light);
        pixels(stack,p.x()-CraneMotion.HOME_X,0,0);
        draw(stack,Part.DRUM,light);
        stack.pushPose();
        turn(stack,Axis.ZP,(float)Math.toDegrees(p.down()/1.15),6.5f,10.55f,8);
        draw(stack,Part.SPOOL,light);
        stack.popPose();
        drawCable(stack,p.down(),light);
        pixels(stack,0,-p.down(),0);
        draw(stack,Part.HEAD,light);
        stack.pushPose();
        turn(stack,Axis.ZP,p.curl(),4.46f,3,8);
        draw(stack,Part.WEST,light);
        stack.popPose();
        turn(stack,Axis.ZP,-p.curl(),11.54f,3,8);
        draw(stack,Part.EAST,light);
        stack.popPose();
        for (int splice=0;splice<4;splice++) {
            var point=motion.beltPoint(age,splice*.25);
            stack.pushPose();
            pixels(stack,point.x(),18.012f,point.z());
            draw(stack,Part.SPLICE,light);
            stack.popPose();
        }
        var bed = motion.bed();
        for (int slot=0;slot<bed.slots().size();slot++) {
            int prize = bed.prize(slot);
            if (prize < 0) continue;
            stack.pushPose();
            if (slot == motion.target()) pixels(stack,p.toyX(),p.toyY(),p.toyZ());
            var grip=motion.slotGrip(slot,age);
            placedPrize(stack,prize,grip.bedX(),bed.onBelt(slot) ? 1 : 0,grip.bedZ(),bed.scale(),light);
            stack.popPose();
        }
        if (hatch >= 0) {
            stack.pushPose();
            placedPrize(stack,hatch,CraneMotion.CHUTE_X,-12,CraneMotion.CHUTE_Z,bed.scale(),light);
            stack.popPose();
        }
        stack.pushPose();
        turn(stack,Axis.XP,hatch>=0 ? 75f : p.gate(),-1,13,-1);
        draw(stack,Part.GATE,light);
        stack.popPose();
        stack.pushPose();
        if (motion.stage()==CraneMotion.ACROSS) turn(stack,Axis.ZP,-12,18.5f,18,-4.5f);
        if (motion.stage()==CraneMotion.DEPTH) turn(stack,Axis.XP,12,18.5f,18,-4.5f);
        draw(stack,Part.STICK,light);
        stack.popPose();
        stack.pushPose();
        if (motion.stage()==CraneMotion.LOWER && age<8) pixels(stack,0,-.75f,0);
        draw(stack,Part.BUTTON,light);
        stack.popPose();
    }
    private CinemaCraneRenderer() {}
}
