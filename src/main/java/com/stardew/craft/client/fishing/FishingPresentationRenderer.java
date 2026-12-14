package com.stardew.craft.client.fishing;

import com.stardew.craft.fishing.FishingSurface;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.fishpond.ClientFishPondFishRenderer;
import com.stardew.craft.fishing.FishingPresentationPhase;
import com.stardew.craft.fishing.FishingCastPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.List;

import com.stardew.craft.port.PortVertex;
/** First-person fishing rig. Hand meshes use the player's live skin. */
@EventBusSubscriber(modid=StardewCraft.MODID,value=Dist.CLIENT)
public final class FishingPresentationRenderer {
    @SubscribeEvent public static void hand(RenderHandEvent event) {
        var p=Minecraft.getInstance().player;
        if(p!=null&&FishingPresentationClient.ownsHandView(p))event.setCanceled(true);
    }
    @SubscribeEvent public static void world(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();if(mc.level==null)return;float partial=event.getPartialTick();
        // Render the line even when its angler is outside the frustum and the float is in view.
        // A visible world player has already supplied the exact crouched/animated model transform.
        var pose=event.getPoseStack();
        Vec3 camera=event.getCamera().getPosition();
        for (var player : mc.level.players()) {
            boolean first=FishingPresentationClient.firstPerson(player);
            var rod=first ? FishingPresentationClient.visibleRod(player) : player.getMainHandItem();
            if (first ? rod.isEmpty() : !FishingPresentationClient.eligible(player)) continue;
            var state=first ? FishingPresentationClient.viewState(player) : FishingPresentationClient.tracked(player);
            if (state==null) continue;
            boolean hasBody=state.bodyRendered;
            state.bodyRendered=false;
            if (!first && !hasBody && !state.busy()) continue;
            if (first || !hasBody) state.sample();
            var actor=FishingPresentationClient.actorTransform(player,partial);
            pose.pushPose();
            try {
                pose.translate(-camera.x,-camera.y,-camera.z);
                int light=mc.getEntityRenderDispatcher().getPackedLightCoords(player,partial);
                render(player,state,rod,actor,pose,mc.renderBuffers().bufferSource(),light,first ? mc.options.hideGui : !hasBody);
            } finally {
                pose.popPose();
            }
        }
    }
    private static boolean descendant(FishingRigPose pose,int bone,int root){for(int i=bone;i>=0;i=pose.rig.bones().get(i).parent())if(i==root)return true;return false;}
    private static void moveTackle(FishingRigPose pose,Vector3f target) {
        int root=pose.index("rod_stowed_tackle");Vector3f delta=target.sub(pose.anchor("rod_anchor_bobber_line"));
        for(int i=0;i<pose.world.length;i++)if(descendant(pose,i,root)){pose.world[i].m30(pose.world[i].m30()+delta.x).m31(pose.world[i].m31()+delta.y).m32(pose.world[i].m32()+delta.z);pose.skin[i].set(pose.world[i]).mul(new Matrix4f().set(pose.rig.bones().get(i).inverse()));}
    }
    /** Extend only the hook subtree. During the catch, keep its old position until handoff. */
    static void attachEquipment(FishingRigPose pose,Matrix4f actor,Matrix4f bobber,List<FishingTackleModels.Mounted> mounted,float attached) {
        if(mounted.isEmpty())return;
        int root=pose.index("rod_hook");var target=bobber.transformPosition(FishingTackleModels.hookPosition(mounted));
        if(attached>0) {
            var old=actor.transformPosition(pose.anchor("rod_hook"));var correction=old.sub(target).mul(attached);
            bobber.m30(bobber.m30()+correction.x).m31(bobber.m31()+correction.y).m32(bobber.m32()+correction.z);target.add(correction);
        }
        new Matrix4f(actor).invert().transformPosition(target);var delta=target.sub(pose.anchor("rod_hook"));
        for(int i=0;i<pose.world.length;i++)if(descendant(pose,i,root)) {
            pose.world[i].m30(pose.world[i].m30()+delta.x).m31(pose.world[i].m31()+delta.y).m32(pose.world[i].m32()+delta.z);
            pose.skin[i].set(pose.world[i]).mul(new Matrix4f().set(pose.rig.bones().get(i).inverse()));
        }
    }
    private static float stowed(FishingPresentationClient.State s,double t) {
        if (FishingExitMotion.owns(s.phase)) return FishingExitMotion.stow(s, t);
        return s.phase==FishingPresentationPhase.STOP||s.phase==FishingPresentationPhase.CHARGE||s.idleClip()?1:
                s.phase==FishingPresentationPhase.CAST?1-FishingCastMotion.lineExtension(t):0;
    }
    private static boolean inWater(FishingPresentationClient.State s,net.minecraft.world.entity.Entity hook) {
        return s.phase==FishingPresentationPhase.BITE||s.phase==FishingPresentationPhase.HOOK||s.phase==FishingPresentationPhase.MINIGAME
                ||s.phase==FishingPresentationPhase.CAST&&hook!=null&&FishingSurface.isAfloat(hook);
    }
    private static float catchDetach(FishingPresentationClient.State state, double t) {
        if (FishingCatchMotion.owns(state)) {
            return FishingPresentationClient.smooth((float)((t - state.catchTime() + .085) / .37));
        }
        double travel = state.catchTime() - .3;
        return FishingPresentationClient.smooth((float)((t - .3 - .58 * travel) / (.42 * travel + .06)));
    }
    /** Capture the equipped hook's actual depth before starting the existing fish-to-hand arc. */
    static Vec3 equippedHookOffset(AbstractClientPlayer player,FishingPresentationClient.State s,Matrix4f actor) {
        var selected=s.tackles.update(player.getMainHandItem());
        boolean shorts=com.stardew.craft.item.tool.FishingRodItem.hasTackle(player.getMainHandItem(),"stardewcraft:lucky_purple_shorts");
        var bobber=FishingBobberModels.get(shorts?39:BobberStyleClient.style(player.getUUID()));var mounted=FishingTackleModels.layout(selected,bobber);
        if(mounted.isEmpty())return FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_hook_tip")).subtract(FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_bobber_line")));
        Vec3 end=tackle(player,s,actor,s.elapsed());boolean water=inWater(s,player.level().getEntity(s.hook));
        var matrix=FishingBobberModels.transform(bobber,new Matrix4f(actor).mul(s.pose.world[s.pose.index("rod_bobber")]),end,stowed(s,s.elapsed()),water?end.y-.14:null);
        var root=matrix.transformPosition(FishingTackleModels.hookPosition(mounted));
        var tip=FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_hook_tip")).subtract(FishingPresentationClient.world(actor,s.pose.anchor("rod_hook")));
        return new Vec3(root.x,root.y,root.z).add(tip).subtract(end);
    }
    static Vec3 tackle(AbstractClientPlayer player,FishingPresentationClient.State s,Matrix4f actor,double t) {
        Vec3 hanging=FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_line_exit")).add(0,-.6328,0);
        if(s.phase==FishingPresentationPhase.CATCH && !s.idleClip()) {
            var detach = catchDetach(s,t);
            if(detach>=1)return hanging;
            Vec3 fish=FishingPresentationClient.catchPosition(s,actor,t);
            Vec3 offset=FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_hook_tip")).subtract(FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_bobber_line")));
            Vec3 onHook=fish.subtract(offset);
            return onHook.lerp(hanging,detach);
        }
        if (FishingExitMotion.owns(s.phase)) {
            Vec3 rest = s.viewMount != null ? hanging : FishingPresentationClient.world(actor, s.pose.anchor("rod_anchor_bobber_line"));
            return FishingExitMotion.tackle(s, hanging, rest, t);
        }
        if (s.phase == FishingPresentationPhase.CAST) {
            float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
            if (s.hook >= 0 && t >= FishingCastPose.RELEASE_TIME) {
                var hook = player.level().getEntity(s.hook);
                var end = (hook == null ? s.bobber : hook.getPosition(partial)).add(0, FishingCastPose.FLOAT_HEIGHT, 0);
                if (s.viewMount == null || inWater(s, hook) || t >= FishingCastPose.RELEASE_TIME + .29) return end;
                // Keep the float's apparent size continuous while it takes over from the view model.
                // Move its drawing point only along the sight ray, never across its physical direction.
                var view = FishingPresentationClient.viewTransform(s, actor);
                var local = new Matrix4f(view).invert().transformPosition(new Vector3f((float)end.x, (float)end.y, (float)end.z));
                float carry = 1 - FishingPresentationClient.smooth((float)((t - FishingCastPose.RELEASE_TIME - .06) / .23));
                float minimumDepth = Math.max(12, -s.viewMount.transformPosition(s.pose.anchor("rod_anchor_line_exit")).z) * carry;
                return local.z < -.1f && -local.z < minimumDepth
                        ? FishingPresentationClient.world(view, local.mul(minimumDepth / -local.z)) : end;
            }
            float swing = FishingCastMotion.lineExtension(t);
            if (s.viewMount == null) {
                var held = FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_bobber_line"));
                var launch = FishingCastPose.release(player.getEyePosition(partial), player.getViewXRot(partial),
                        player.getViewYRot(partial), player.getMainArm() == HumanoidArm.LEFT);
                return held.lerp(launch, swing);
            }
            // The near physical spawn and the long view-model tip share the same sight ray at release.
            // The float can take over at its actual depth without a lateral or vertical screen jump.
            var tip = s.viewMount.transformPosition(s.pose.anchor("rod_anchor_line_exit"));
            float depth = Math.max(12, -tip.z);
            var release = new Vector3f((float)(depth * FishingCastPose.SIDE / FishingCastPose.FORWARD),
                    (float)(depth * FishingCastPose.HEIGHT / FishingCastPose.FORWARD), -depth);
            return hanging.lerp(FishingPresentationClient.world(FishingPresentationClient.viewTransform(s, actor), release), swing);
        }
        if(s.phase==FishingPresentationPhase.BITE||s.phase==FishingPresentationPhase.HOOK||s.phase==FishingPresentationPhase.MINIGAME) {
            var mc=Minecraft.getInstance();var hook=mc.level==null?null:mc.level.getEntity(s.hook);
            Vec3 at=s.phase!=FishingPresentationPhase.MINIGAME&&hook!=null?hook.getPosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)):FishingPresentationClient.visualBobber(s);
            if(s.phase==FishingPresentationPhase.BITE)at=at.add(0,-.10*FishingFightMotion.nibble(t),0);
            return at.add(0,FishingCastPose.FLOAT_HEIGHT,0);
        }
        return s.viewMount != null ? hanging : FishingPresentationClient.world(actor,s.pose.anchor("rod_anchor_bobber_line"));
    }
    static void render(AbstractClientPlayer player,FishingPresentationClient.State s,ItemStack rod,Matrix4f actor,PoseStack stack,MultiBufferSource buffers,int light,boolean hideHands) {
        double t=s.elapsed();
        var pose=s.pose;Vec3 end=tackle(player,s,actor,t);var inverse=new Matrix4f(actor).invert();moveTackle(pose,inverse.transformPosition(new Vector3f((float)end.x,(float)end.y,(float)end.z)));
        boolean left=player.getMainArm()==HumanoidArm.LEFT;
        boolean shorts=com.stardew.craft.item.tool.FishingRodItem.hasTackle(rod,"stardewcraft:lucky_purple_shorts");
        int bobberStyle=shorts?39:BobberStyleClient.style(player.getUUID());
        int lineColor=com.stardew.craft.fishing.BobberStyles.lineColor(bobberStyle);
        var bobber=FishingBobberModels.get(bobberStyle);
        float stowed=stowed(s,t);
        var liveHook=player.level().getEntity(s.hook);boolean water=inWater(s,liveHook);
        float surface = FishingExitMotion.owns(s.phase) ? FishingExitMotion.waterWeight(s, t) : water ? 1 : 0;
        var selectedTackles=s.tackles.update(rod);var mounted=FishingTackleModels.layout(selectedTackles,bobber);
        double tackleTime=net.minecraft.Util.getMillis()/1000.0;float tackleRotation=s.tackles.rotation(tackleTime,water);
        var tip=FishingPresentationClient.world(actor,pose.anchor("rod_anchor_line_exit"));
        var attachment = new Matrix4f(actor).mul(pose.world[pose.index("rod_bobber")]);
        if (s.phase == FishingPresentationPhase.CAST && FishingCastMotion.lineExtension(t) > 0) {
            float follow = FishingCastMotion.lineExtension(t);
            var toTip = tip.subtract(end).normalize();
            var up = new Vector3f((float)toTip.x * .25f, 1, (float)toTip.z * .25f).normalize();
            if (left) attachment.scale(-1, 1, 1);
            var orient = attachment.getUnnormalizedRotation(new Quaternionf());
            orient.slerp(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up), follow);
            attachment.rotation(orient).scale(1/16f);
        }
        var bobberMatrix=FishingBobberModels.transform(bobber,attachment,end,stowed,end.y-FishingCastPose.FLOAT_HEIGHT,surface);
        float attached=s.phase==FishingPresentationPhase.CATCH&&!s.idleClip()?1-catchDetach(s,t):0;
        attachEquipment(pose,actor,bobberMatrix,mounted,attached);
        Vec3 mainLine=FishingBobberModels.anchor(bobberMatrix,bobber.mainLine());
        Vec3 leader=FishingBobberModels.anchor(bobberMatrix,bobber.leader());
        stack.pushPose();
        stack.mulPoseMatrix(actor);
        if (!hideHands && FishingPresentationClient.firstPerson(player)) {
            FishingForearms.draw(player,s,true,stack,buffers,light);
            if (s.supportWeight > 0) FishingForearms.draw(player,s,false,stack,buffers,light);
        }
        for (var face : pose.rig.faces()) {
            if (!face.part().startsWith("rod_hook")) continue;
            var texture = FishingRigAssets.resource("textures/entity/fishing_native/"+face.texture()+".png");
            var consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
            var points = new Vector3f[4];
            for (int i=0;i<4;i++) points[i]=pose.vertex(face.vertices().get(i),new Vector3f());
            var normal=new Vector3f(points[1]).sub(points[0]).cross(new Vector3f(points[2]).sub(points[0])).normalize();
            for (int k=0;k<4;k++) {
                int i=left?3-k:k;
                var v=face.vertices().get(i);
                var p=points[i];
                PortVertex.of(consumer).addVertex(stack.last().pose(),p.x,p.y,p.z).setColor(-1).setUv(v.uv()[0],v.uv()[1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(stack.last(),normal.x,normal.y,normal.z).endVertex();
            }
        }
        stack.popPose();
        if(!hideHands)FishingRodModels.render(FishingRodModels.select(rod),pose,actor,stack,buffers,light);
        int bobberLight=net.minecraft.client.renderer.LevelRenderer.getLightColor(player.level(),net.minecraft.core.BlockPos.containing(mainLine));
        FishingBobberModels.render(bobber,bobberMatrix,stack,buffers,bobberLight);
        FishingTackleModels.render(selectedTackles,bobber,bobberMatrix,stack,buffers,bobberLight,tackleRotation,tackleTime,
                s.phase==FishingPresentationPhase.BITE||s.phase==FishingPresentationPhase.HOOK||s.phase==FishingPresentationPhase.MINIGAME);
        double distance=tip.distanceTo(mainLine);
        double sag=Math.min(.65,.045+distance*.025)*lineSag(s,t);
        renderRodLine(pose,actor,stack,buffers,light,mainLine,sag,lineColor);
        Vec3 hook=FishingPresentationClient.world(actor,pose.anchor("rod_hook"));
        if(!mounted.isEmpty()){var exit=FishingTackleModels.outlet(mounted.get(mounted.size() - 1),bobberMatrix,tackleRotation,tackleTime);leader=new Vec3(exit.x,exit.y,exit.z);}
        line(stack,buffers,light,leader,hook,.0018f,lineColor);
        FishingBaitModels.render(s.bait.update(rod),FishingBaitModels.attachment(pose,actor),stack,buffers,bobberLight);
        if(s.catchVisible()) {
            Vec3 p=FishingPresentationClient.catchPosition(s,actor);stack.pushPose();stack.translate(p.x,p.y,p.z);
            String anchor=s.catchAnchor();
            boolean shapedFish = s.fish && ClientFishPondFishRenderer.available(s.stack);
            stack.mulPose(catchOrientation(s, actor, anchor, left, shapedFish, t));
            float fade=s.viewMount == null ? Math.max(.001f,1-FishingPresentationClient.smooth((float)((t-s.hideTime()+.14)/.14))) : 1;
            if(shapedFish) {stack.scale(fade,fade,fade);ClientFishPondFishRenderer.renderCaughtFish(s.stack,stack,buffers,light,s.viewMount==null ? 1.35f : FishingCatchMotion.VIEW_SPAN);}
            else {
                boolean block=s.stack.getItem() instanceof BlockItem;float size=(block?4.5f:6f)/16;
                stack.scale(size*fade,size*fade,size*fade);stack.translate(block?-2.1/4.5:-1.65/6,block?-.5:-2.375/6,0);
                boolean walnut = s.stack.is(com.stardew.craft.item.ModItems.GOLDEN_WALNUT.get());
                if (walnut) stack.scale(.78F, .78F, .78F);
                Minecraft.getInstance().getItemRenderer().renderStatic(s.stack,walnut ? ItemDisplayContext.FIXED : ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,stack,buffers,player.level(),player.getId());
            }
            stack.popPose();
        }
    }

    static double lineSag(FishingPresentationClient.State state, double t) {
        return switch (state.phase) {
            case BITE -> 1 - .55 * FishingFightMotion.nibble(t);
            case HOOK -> 1 - .86 * FishingFightMotion.hookLoad(t);
            case MINIGAME -> state.fightLoad.lineSag();
            case FAIL, RETRIEVE -> FishingExitMotion.lineSag(state, t);
            default -> 1;
        };
    }

    static Quaternionf catchOrientation(FishingPresentationClient.State s, Matrix4f actor,
                                        String anchor, boolean left, boolean shapedFish, double t) {
        // A reflected matrix is not a rotation. Conjugate the bone by the mirror before extracting it.
        var rotation = new Matrix4f(actor).mul(s.pose.world[s.pose.index(anchor)]);
        if(left)rotation.scale(-1,1,1);
        Quaternionf orientation=rotation.getUnnormalizedRotation(new Quaternionf());
        if (s.viewMount != null || s.fish) {
            float weight = FishingPresentationClient.smooth((float)((t - s.catchTime() + .36) / .36));
            var presentation = s.viewMount == null ? new Matrix4f(actor) : FishingPresentationClient.viewTransform(s, actor);
            if (left) presentation.scale(-1,1,1);
            if (shapedFish) {
                // The catch anchor faces +X. Turn it up into the hand and clear the wrist in the view model.
                float roll = s.viewMount != null && FishingCatchMotion.owns(s) ? FishingCatchMotion.wristRoll(s,t)
                        : left == (s.viewMount != null) ? 1.52f : 1.62f;
                presentation.rotateY(left ? .11f : -.11f).rotateZ(roll);
            } else {
                presentation.rotateY(left ? .32f : -.32f).rotateZ(left ? -.13f : .13f);
            }
            orientation.slerp(presentation.getUnnormalizedRotation(new Quaternionf()), weight);
        }
        return orientation;
    }

    static void renderRodLine(FishingRigPose pose, Matrix4f actor, PoseStack stack, MultiBufferSource buffers,
                              int light, Vec3 mainLine, double sag, int lineColor) {
        Vec3 tip=FishingPresentationClient.world(actor,pose.anchor("rod_anchor_line_exit"));
        Vec3 previous=tip;for(int i=1;i<=24;i++){double q=i/24.0;Vec3 p=tip.lerp(mainLine,q).add(0,-4*sag*q*(1-q),0);line(stack,buffers,light,previous,p,.0022f,lineColor);previous=p;}
        String[] route={"rod_shaft_root","rod_shaft_middle","rod_shaft_upper","rod_shaft_tip","rod_anchor_line_exit"};
        for(int i=0;i<route.length-1;i++) {
            Vector3f a=pose.anchor(route[i]);a=pose.world[pose.index(route[i])].transformPosition(new Vector3f(0,route[i].equals("rod_shaft_root")?2:0,-2.1f));
            Vector3f b=i==route.length-2?pose.anchor(route[i+1]):pose.world[pose.index(route[i+1])].transformPosition(new Vector3f(0,0,-2.1f));
            line(stack,buffers,light,FishingPresentationClient.world(actor,a),FishingPresentationClient.world(actor,b),.0018f,lineColor);
        }
    }

    static void line(PoseStack stack,MultiBufferSource buffers,int light,Vec3 a,Vec3 b,float radius,int color) {
        Vec3 axis=b.subtract(a);if(axis.lengthSqr()<1e-10)return;Vec3 side=axis.cross(new Vec3(0,1,0));if(side.lengthSqr()<1e-8)side=axis.cross(new Vec3(1,0,0));side=side.normalize().scale(radius);Vec3 cross=axis.normalize().cross(side);
        var consumer=buffers.getBuffer(RenderType.entityCutoutNoCull(FishingRigAssets.resource("textures/entity/fishing_native/2.png")));
        for(Vec3 offset:new Vec3[]{side,cross})for(Vec3 p:new Vec3[]{a.add(offset),a.subtract(offset),b.subtract(offset),b.add(offset)})PortVertex.of(consumer).addVertex(stack.last().pose(),(float)p.x,(float)p.y,(float)p.z).setColor((color>>16)&255,(color>>8)&255,color&255,255).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(stack.last(),0,1,0).endVertex();
    }
}
