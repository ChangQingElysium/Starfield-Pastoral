package com.stardew.craft.client.mining;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.mining.QuarryMine;
import com.stardew.craft.mining.QuarryMineGround;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import com.mojang.blaze3d.vertex.*;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class QuarryAtmosphere {
    private QuarryAtmosphere() {}

    private static boolean themed(Minecraft mc) {
        var profile=ClientMineFog.current(mc);
        return profile!=null && profile.quarry();
    }

    public static float light(Minecraft mc) {
        if (themed(mc)) return 1;
        if (mc.player==null || mc.level==null || !QuarryMine.valley(mc.level)) return 0;
        var pos=mc.player.blockPosition();
        if (QuarryMineGround.inside(mc.level,pos)) return 1;
        if (pos.getX()<148 || pos.getX()>159 || pos.getZ()<-143 || pos.getZ()>-122
                || pos.getY()<75 || pos.getY()>83 || !mc.level.getBlockState(QuarryMine.DOWN).is(ModBlocks.MINE_LADDER.get())) return 0;
        if (pos.getZ()<=-130 && pos.getY()>80) return 0;
        return Mth.clamp((float)(-mc.player.getZ()-121)/6,0,1);
    }

    private static boolean mist(Camera camera) {
        var level=Minecraft.getInstance().level;
        return level!=null && camera.getFluidInCamera()==FogType.NONE
                && (themed(Minecraft.getInstance()) || QuarryMineGround.inside(level,camera.getBlockPosition()))
                && !(camera.getEntity() instanceof LivingEntity e
                    && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS)));
    }

    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor event) {
        if (!mist(event.getCamera())) return;
        event.setRed(.59f);
        event.setGreen(.57f);
        event.setBlue(.63f);
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        if (event.getMode()!=FogRenderer.FogMode.FOG_TERRAIN || !mist(event.getCamera())) return;
        float far=Math.min(31,event.getFarPlaneDistance());
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(),far*.09f));
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    // The source scrolls mist diagonally. Give each bank a permanent world anchor
    // and stagger its drift and dissipation. Depth testing clips it against the cave.
    @SubscribeEvent public static void banks(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || !mist(event.getCamera())) return;
        var level=Minecraft.getInstance().level;
        var camera=event.getCamera();
        var eye=camera.getPosition();
        double time=level.getGameTime()+event.getPartialTick();
        var pose=event.getPoseStack();
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        boolean ordinary=themed(Minecraft.getInstance());
        int base=ordinary ? com.stardew.craft.mining.MiningCoordinates.FIXED_Y : 71;
        int cx=Mth.floor(eye.x/4),cz=Mth.floor(eye.z/4);
        for (int i=cx-7;i<=cx+7;i++) for (int j=cz-7;j<=cz+7;j++) {
            long seed=Mth.getSeed(i,31,j);
            double phase=time/(320+(seed&255))+((seed>>>8)&1023)/1024.0;
            float life=(float)(phase-Math.floor(phase));
            double x=i*4+((seed>>>18)&255)/64.0+3.6*(life-.5);
            double z=j*4+((seed>>>26)&255)/64.0+2.4*(life-.5);
            double y=base+.45+((seed>>>34)&255)/112.0+.18*Math.sin(phase*6.283);
            double distance=eye.distanceToSqr(x,y,z);
            if (distance<4 || distance>625) continue;
            float fade=Mth.sin(life*Mth.PI)*Mth.clamp((float)(distance-4)/21,0,1)
                    *Mth.clamp((625-(float)distance)/225,0,1);
            if (fade<.03f) continue;
            if (ordinary ? !level.isEmptyBlock(BlockPos.containing(x,y,z))
                    : !QuarryMineGround.contains(level,BlockPos.containing(x,70,z))) continue;
            pose.pushPose();
            pose.translate(x-eye.x,y-eye.y,z-eye.z);
            pose.mulPose(camera.rotation());
            var matrix=pose.last().pose();
            float width=1.6f+((seed>>>42)&63)/40f;
            float height=.48f+((seed>>>48)&63)/94f;
            wisp(buffer,matrix,0,0,width,height,fade*.12f);
            wisp(buffer,matrix,-width*.46f,height*.27f,width*.66f,height*.84f,fade*.075f);
            wisp(buffer,matrix,width*.53f,-height*.22f,width*.77f,height*.56f,fade*.063f);
            pose.popPose();
        }
        var mesh=buffer.endOrDiscardIfEmpty();
        if (mesh==null) return;
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    private static void wisp(BufferBuilder b, Matrix4f matrix, float x, float y, float w, float h, float alpha) {
        int opacity=Math.round(255*alpha);
        for (int i=0;i<12;i++) {
            float a=i*Mth.TWO_PI/12, next=(i+1)*Mth.TWO_PI/12;
            PortVertex.of(b).addVertex(matrix,x,y,0).setColor(203,196,212,opacity).endVertex();
            PortVertex.of(b).addVertex(matrix,x+w*Mth.cos(a),y+h*Mth.sin(a),0).setColor(203,196,212,0).endVertex();
            PortVertex.of(b).addVertex(matrix,x+w*Mth.cos(next),y+h*Mth.sin(next),0).setColor(203,196,212,0).endVertex();
        }
    }
}
