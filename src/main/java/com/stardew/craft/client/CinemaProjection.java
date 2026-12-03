package com.stardew.craft.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.communitycenter.CinemaAuditorium;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.communitycenter.block.CinemaProjectorBlock;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.stardew.craft.communitycenter.CinemaReel.Shot;
import com.stardew.craft.network.payload.CinemaProjectionPayload;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class CinemaProjection {
    private static RenderType material;
    private static final String FILMS = "textures/cinema/films/";
    private static final RenderType MASK = RenderType.entitySolid(
            new net.minecraft.resources.ResourceLocation("textures/block/black_concrete.png"));
    // Octagonal cross section, clipped at the corners of the film gate.
    private static final float[][] APERTURE = {
            {-.8f,-1}, {.8f,-1}, {1,-.8f}, {1,.8f},
            {.8f,1}, {-.8f,1}, {-1,.8f}, {-1,-.8f}
    };
    private static boolean original;
    private static Shot shot;
    private static ClientLevel room;
    private static CinemaAdmission venue;
    private static long started;
    private static int frozenOffset = -1;
    private static int shotStartInFilm;
    private static final WeakHashMap<CinemaProjectorBlock.Reel, Float> stoppedReels = new WeakHashMap<>();

    private CinemaProjection() {}

    public static void show(CinemaProjectionPayload packet) {
        var nextVenue = CinemaAdmission.forPortal(packet.portal());
        if (room != null && room == Minecraft.getInstance().level && venue != nextVenue && venue != null
                && room.getBlockEntity(CinemaAuditorium.projector(venue)) instanceof CinemaProjectorBlock.Reel reel)
            stoppedReels.put(reel, reelAngle(reel, com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)));
        venue = nextVenue;
        room = venue == null ? null : Minecraft.getInstance().level;
        shot=packet.shot();
        if (room!=null) {
            started=room.getGameTime()-packet.elapsed();
            shotStartInFilm = packet.filmTick() - packet.elapsed();
            frozenOffset=packet.paused() ? packet.elapsed() : -1;
            var texture = shot.texture();
            original = texture.getNamespace().equals("stardewcraft") && texture.getPath().startsWith(FILMS);
            var client = Minecraft.getInstance();
            if (original && client.options.languageCode.equals("ru_ru")) {
                var localized = texture.withPath(FILMS + "ru_ru/" + texture.getPath().substring(FILMS.length()));
                if (client.getResourceManager().getResource(localized).isPresent()) texture = localized;
            }
            material=RenderType.entityCutoutNoCull(texture);
        }
    }

    static float reelAngle(CinemaProjectorBlock.Reel reel, float partial) {
        if (venue == null || room == null || room != reel.getLevel()
                || !reel.getBlockPos().equals(CinemaAuditorium.projector(venue)))
            return stoppedReels.getOrDefault(reel, 0f);
        long elapsed = frozenOffset >= 0 ? frozenOffset : room.getGameTime() - started;
        long tick = Math.floorMod(shotStartInFilm + elapsed, 48);
        return (tick + (frozenOffset >= 0 ? 0f : partial)) * 7.5f;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || venue==null) return;
        var mc=Minecraft.getInstance();
        if (room==null || mc.level!=room || room.dimension()!=ModDimensions.STARDEW_VALLEY) {
            room=null;
            venue=null;
            return;
        }
        var screen=CinemaAuditorium.origin(venue).offset(3,3,2);
        var camera=event.getCamera().getPosition();
        if (camera.z < screen.getZ() || camera.distanceToSqr(screen.getCenter())>38*38) return;
        long elapsed = frozenOffset >= 0 ? frozenOffset : room.getGameTime() - started;
        int frame=(int)com.stardew.craft.port.PortJava.clamp(elapsed*shot.frames()/shot.ticks(),0,shot.frames()-1);
        float width=1f/shot.columns(),height=1f/shot.rows();
        float u=(frame%shot.columns())*width, v=(frame/shot.columns())*height;
        float du=width*.001f,dv=height*.001f;
        var pose=event.getPoseStack();
        pose.pushPose();
        pose.translate(screen.getX()-camera.x, screen.getY()-camera.y,screen.getZ()+.007-camera.z);
        var buffers=mc.renderBuffers().bufferSource();
        var matrix=pose.last().pose();
        // The original frames are 90 by 61 pixels. Mask the surplus width of
        // older 12-by-4 screens while retaining the framing of custom reels.
        float inset = original ? (12f - 4f * 90 / 61) / 2 : 0;
        if (original) {
            var mask = buffers.getBuffer(MASK);
            quad(mask, matrix, 0, inset, 0, 0, 1, 1, 0xff000000);
            quad(mask, matrix, 12-inset, 12, 0, 0, 1, 1, 0xff000000);
            buffers.endBatch(MASK);
        }
        var out=buffers.getBuffer(material);
        quad(out,matrix,inset,12-inset,u+du,v+dv,u+width-du,v+height-dv,-1);
        buffers.endBatch(material);
        var projector = CinemaAuditorium.projector(venue);
        if (room.getBlockState(projector).is(com.stardew.craft.block.ModBlocks.CINEMA_PROJECTOR.get())) {
            var light = RenderType.lightning();
            float lensX = projector.getX() - screen.getX() + 7.5f / 16;
            float lensY = projector.getY() - screen.getY() + 5.5f / 16;
            float lensZ = projector.getZ() - screen.getZ() - .007f;
            drawBeam(buffers.getBuffer(light), matrix, lensX, lensY, lensZ, 6 - inset);
            buffers.endBatch(light);
        }
        pose.popPose();
    }

    private static void drawBeam(VertexConsumer out, Matrix4f pose, float x, float y, float z, float halfWidth) {
        // Light on the recessed objective. The steel hood remains opaque around it.
        float glassZ = z + 1f / 16 - .003f;
        for (int i = 0; i < 4; i++) {
            float dx = i == 1 || i == 2 ? .122f : -.122f;
            float dy = i < 2 ? .09f : -.09f;
            PortVertex.of(out).addVertex(pose, x + dx, y + dy, glassZ).setColor(255, 220, 160, 180).endVertex();
        }
        // A brighter core and two faint outer shells give the shaft depth from either aisle.
        // The footprint follows the active image aperture and ends just before the screen.
        for (int shell = 1; shell <= 3; shell++) {
            float radius = shell / 3f;
            int nearAlpha = 33 - 7 * shell;
            int farAlpha = 10 - 2 * shell;
            for (int i = 0; i < APERTURE.length; i++) {
                var a = APERTURE[i];
                var b = APERTURE[(i + 1) % APERTURE.length];
                PortVertex.of(out).addVertex(pose, x + a[0]*.12f*radius, y + a[1]*.085f*radius, z)
                        .setColor(255, 224, 172, nearAlpha).endVertex();
                PortVertex.of(out).addVertex(pose, 6 + a[0]*halfWidth*radius, 2 + a[1]*2*radius, .02f)
                        .setColor(232, 208, 176, farAlpha).endVertex();
                PortVertex.of(out).addVertex(pose, 6 + b[0]*halfWidth*radius, 2 + b[1]*2*radius, .02f)
                        .setColor(232, 208, 176, farAlpha).endVertex();
                PortVertex.of(out).addVertex(pose, x + b[0]*.12f*radius, y + b[1]*.085f*radius, z)
                        .setColor(255, 224, 172, nearAlpha).endVertex();
            }
        }
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, float left, float right,
                             float u0, float v0, float u1, float v1, int color) {
        corner(out,matrix,left,0,u0,v1,color);
        corner(out,matrix,right,0,u1,v1,color);
        corner(out,matrix,right,4,u1,v0,color);
        corner(out,matrix,left,4,u0,v0,color);
    }

    private static void corner(VertexConsumer out, Matrix4f matrix, float x,float y,float u,float v,int color) {
        PortVertex.of(out).addVertex(matrix,x,y,0).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1).endVertex();
    }
}
