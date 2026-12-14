package com.stardew.craft.client.npcnative;

import com.stardew.craft.client.cutscene.AlexDinnerScene;
import com.stardew.craft.client.cutscene.AlexDustyScene;
import com.stardew.craft.client.cutscene.HarveyAerobicsClass;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.fishing.DerbyAnglerLine;
import com.stardew.craft.festival.trout.DerbyAnglers;
import com.stardew.craft.client.fishing.WillyDockFishing;
import com.stardew.craft.client.NpcSeasonalAppearance;
import com.stardew.craft.npc.animation.SamActivity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.npc.attention.NpcAttentionMotion;
import com.stardew.craft.npc.attention.SamAttentionController;
import com.stardew.craft.npc.runtime.NpcMotionProfile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

import java.util.Map;
import java.util.WeakHashMap;

/** Native character renderer: idle, walking, blinking and synchronized attention reactions. */
public final class NativeSamRenderer<T extends Mob> extends EntityRenderer<T> {
    private static boolean wheelchairGrounded(net.minecraft.world.entity.LivingEntity entity) {
        if (entity.onGround()) return true;
        if (!(entity instanceof EventActorEntity actor)) return false;
        if (actor.isWalking()) return true;
        // A scripted turn changes yaw without a physics step. Check support under the chair.
        var box = actor.getBoundingBox();
        var feet = new net.minecraft.world.phys.AABB(box.minX, box.minY - .025, box.minZ,
                box.maxX, box.minY, box.maxZ);
        return actor.level().getBlockCollisions(actor, feet).iterator().hasNext();
    }

    private final String npcId;
    private final DerbyAnglerLine derbyLine;
    private NativeNpcModel currentModel;
    private NativeNpcPose pose;
    private NativeNpcModel activityModel;
    private NativeNpcPose activityPose;
    private NativeNpcPose activityReferencePose;
    private final Map<T, NativeNpcModel> clockModels = new WeakHashMap<>();
    private final Map<T, IdleBlinkClock> clocks = new WeakHashMap<>();
    private final Map<T, NativeWalkClock> walkClocks = new WeakHashMap<>();
    private final Map<T, NativeWheelchairClock> wheelchairClocks = new WeakHashMap<>();
    private final java.util.Set<String> missingActorClips = new java.util.HashSet<>();
    private final WillyDockFishing dockFishing;
    private com.stardew.craft.client.fishing.IceFishingPerformance iceFishing;
    private final WillyPipe pipe;
    private final CinemaSnackProp cinemaSnack = new CinemaSnackProp();
    private final NativeNpcPoseRenderer poseRenderer = new NativeNpcPoseRenderer();

    public NativeSamRenderer(EntityRendererProvider.Context context) {
        this(context,"sam");
    }

    public NativeSamRenderer(EntityRendererProvider.Context context, String npcId) {
        super(context);
        this.npcId=npcId;
        var station = DerbyAnglers.forModel(npcId);
        derbyLine = station == null || station.floatColor() < 0 ? null : new DerbyAnglerLine(station);
        pipe = "willy".equals(npcId) ? new WillyPipe() : null;
        dockFishing = "willy".equals(npcId) ? new WillyDockFishing() : null;
        shadowRadius = 0.35F;
    }

    private NativeNpcModel outfit(T entity) {
        if (entity instanceof EventActorEntity actor && !actor.outfit().isEmpty()) {
            var costume = seasonalModel(entity, npcId + "_" + actor.outfit());
            if (costume != null) return costume;
        }
        if (entity instanceof StardewNpcEntity npc && npc.wearsBeachAttire()) {
            var beach = NativeNpcAssets.model(npcId + "_beach");
            if (beach != null) return beach;
        }
        return seasonalModel(entity, npcId);
    }

    private NativeNpcModel activityModel(T entity, SamActivity action) {
        return action == null ? null : seasonalModel(entity, action.asset());
    }

    private NativeNpcModel seasonalModel(T entity, String assetId) {
        if (npcId.equals(assetId) && NpcSeasonalAppearance.wearsClinicUniform(npcId, entity.level(), entity.blockPosition())) {
            var uniform = NativeNpcAssets.model("maru_hospital");
            if (uniform != null) return uniform;
        }
        if ((npcId.equals(assetId) || assetId.startsWith(npcId + "_"))
                && !(entity instanceof StardewNpcEntity npc && npc.wearsBeachAttire())) {
            return NativeNpcAssets.seasonalModel(entity, assetId);
        }
        return NativeNpcAssets.model(assetId);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity instanceof StardewNpcEntity staged && !staged.getStagedAnimation().isEmpty()) {
            var event = staged.getStagedAnimation();
            var asset = seasonalModel(entity, event.getString("asset"));
            if (asset != null && asset.clips().containsKey(event.getString("clip"))) return new ResourceLocation(asset.texture());
        }
        var performance = entity instanceof StardewNpcEntity npc && !npc.getScheduleActivityEvent().isEmpty()
                ? seasonalModel(entity, npc.getScheduleActivityEvent().getString("action"))
                : activityModel(entity, activity(entity));
        var model = performance != null ? performance : outfit(entity);
        return model == null ? new ResourceLocation("textures/misc/white.png")
                : new ResourceLocation(model.texture());
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var model = outfit(entity);
        if (model == null) return;
        if (entity instanceof StardewNpcEntity staged && !staged.getStagedAnimation().isEmpty()) {
            var event = staged.getStagedAnimation();
            var asset = seasonalModel(entity, event.getString("asset"));
            String clip = event.getString("clip");
            if ("ice_fishing".equals(event.getString("asset"))) {
                var angler = com.stardew.craft.festival.IceFishingAngler.fromNpc(npcId);
                if (angler != null) {
                    if (iceFishing == null) iceFishing = new com.stardew.craft.client.fishing.IceFishingPerformance();
                    iceFishing.render(entity, model, poseRenderer, angler,
                            entity.level().getGameTime() - event.getLong("start") + partialTick,
                            Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot), stack, buffers, light);
                    super.render(entity, yaw, partialTick, stack, buffers, light);
                    return;
                }
            }
            if (asset != null && asset.clips().containsKey(clip)) {
                useActivityModel(asset);
                activityPose.reset();
                activityPose.apply(clip, Math.max(0, (entity.level().getGameTime() - event.getLong("start") + partialTick) / 20.0));
                float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
                var attention = staged.getAttentionEvent();
                if (com.stardew.craft.npc.runtime.WornShortsReaction.isPlaying(staged) && attention.getBoolean("dialogue")) {
                    bodyYaw = attention.getFloat("baseYaw") - attention.getFloat("yaw");
                }
                poseRenderer.render(entity, stack, buffers, light, asset, activityPose, bodyYaw);
                if ("animation.haley.daily_photo_play".equals(clip) && !entity.isInvisible()) {
                    com.stardew.craft.client.cutscene.HaleyPhotography.renderScheduleCamera(stack, buffers, light, activityPose,
                            bodyYaw, asset.profile().groundOffset());
                }
                super.render(entity, yaw, partialTick, stack, buffers, light);
                return;
            }
        }
        if (entity instanceof StardewNpcEntity npc && !npc.getScheduleActivityEvent().isEmpty()
                && activity(entity) == null && renderScheduleActivity(entity,npc.getScheduleActivityEvent(),yaw,partialTick,stack,buffers,light)) return;
        var action = activity(entity);
        var performance = activityModel(entity, action);
        if (performance!=null) {
            useActivityModel(performance);
            long start=entity instanceof StardewNpcEntity npc ? npc.getNativeActivityStartTick()
                    : ((EventActorEntity)entity).getNativeActivityStartTick();
            double time=Math.max(0,(entity.level().getGameTime()+(double)partialTick-start)/20.0);
            String clip = entity instanceof EventActorEntity actor ? actor.getNativeActivityClip() : action.playClip();
            float activityYaw = Mth.rotLerp(partialTick,entity.yBodyRotO,entity.yBodyRot);
            stack.pushPose();
            if (entity instanceof StardewNpcEntity npc && !npc.getScheduleActivityEvent().isEmpty()) {
                var activityEvent = npc.getScheduleActivityEvent();
                NativeSamSchedulePose.apply(activityPose,activityReferencePose,performance,action,activityEvent,
                        entity.level().getGameTime()+(double)partialTick,
                        (entity.tickCount+(double)partialTick)/20 + clocks.computeIfAbsent(entity,
                                e -> new IdleBlinkClock(e.getUUID(),model.profile())).idleOffset());
                if (action == SamActivity.SIT || action == SamActivity.POOL) {
                    var blinkClock = clocks.get(entity);
                    double blinkTime = blinkClock.sample((entity.tickCount+(double)partialTick)/20);
                    if (blinkTime >= 0) activityPose.apply("animation.sam.blink",blinkTime);
                }
                activityYaw = activityEvent.getFloat("yaw");
                stack.translate(activityEvent.getDouble("x")-Mth.lerp(partialTick,entity.xo,entity.getX()),
                        activityEvent.getDouble("y")-Mth.lerp(partialTick,entity.yo,entity.getY()),
                        activityEvent.getDouble("z")-Mth.lerp(partialTick,entity.zo,entity.getZ()));
            } else {
                activityPose.reset();
                if (entity instanceof EventActorEntity actor) {
                    time = presentationSeconds(actor, performance, clip, time, partialTick);
                    NativeActorAnimation.apply(activityPose,performance,clip,time,actor.isNativeActivityLooping());
                    if ("animation.sam.skateboard_loose".equals(clip)) activityPose.setOpacity("root", 0F);
                }
                else activityPose.apply(clip,time);
            }
            poseRenderer.render(entity,stack,buffers,light,performance,activityPose,activityYaw);
            stack.popPose();
            super.render(entity,yaw,partialTick,stack,buffers,light);
            return;
        }
        if (model != currentModel) {
            currentModel = model;
            pose = new NativeNpcPose(model);
            missingActorClips.clear();
        }
        if (clockModels.put(entity, model) != model) {
            clocks.remove(entity);
            walkClocks.remove(entity);
            wheelchairClocks.remove(entity);
        }
        var clock = clocks.computeIfAbsent(entity, e -> new IdleBlinkClock(e.getUUID(), model.profile()));
        double time = (entity.tickCount + (double) partialTick) / 20;
        pose.reset();
        String idleClip = "animation."+npcId+".idle";
        if (model.clips().containsKey(idleClip)) {
            pose.apply(idleClip, (derbyLine==null ? time : (entity.level().getGameTime()+partialTick)/20.0) + clock.idleOffset());
        }
        var walkClock = walkClocks.computeIfAbsent(entity, e -> new NativeWalkClock(model.profile()));
        boolean walking=entity instanceof EventActorEntity actor ? actor.isWalking()
                : entity instanceof StardewNpcEntity npc && npc.isWalking();
        double frameTime = net.minecraft.Util.getNanos() * 1.0E-9;
        var walk=walkClock.sample(time,frameTime,Mth.lerp(partialTick,entity.xo,entity.getX()),
                Mth.lerp(partialTick,entity.zo,entity.getZ()),
                walking && (entity.onGround() || entity instanceof EventActorEntity) && !entity.isInWaterOrBubble() && !entity.isPassenger() && entity.isAlive());
        boolean wheelchair="george".equals(npcId);
        if (!wheelchair && walk.weight()>0) {
            String walkClip=NativeActorAnimation.resolve(model,npcId,"walk");
            if(walkClip!=null)pose.blend(walkClip,walk.phase(),walk.weight());
            else if(missingActorClips.add("walk")) {
                com.stardew.craft.StardewCraft.LOGGER.warn(
                        "Missing native NPC walk animation for {}; keeping its current model and idle",
                        npcId);
            }
        }
        double chairTurn=0,chairAttentionWeight=0;
        boolean chairPreparing=false;
        NpcAttentionMotion.Sample chairAttention=null;
        double blink = clock.sample(time);
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        var event=entity instanceof StardewNpcEntity npc ? npc.getAttentionEvent() : null;
        if (event!=null && !event.isEmpty()) {
            double now=entity.level().getGameTime()+(double)partialTick;
            double weight=event.contains("cancel")
                    ? 1-NpcAttentionMotion.smooth((now-event.getLong("cancel"))/5) : 1;
            weight*=1-walk.weight();
            if (SamAttentionController.isActive(event,now) && weight>0) {
                double motionTime=SamAttentionController.motionTime(event,now);
                var glance=SamAttentionController.sample(event,now,model.profile().attentionRig());
                if (wheelchair) {
                    chairAttention=glance;chairAttentionWeight=weight;
                    chairTurn=glance.bodyYaw()*weight;
                    chairPreparing=!event.contains("cancel") && NativeGeorgePose.preparesTurn(motionTime,event.getFloat("yaw"));
                } else NativeSamAttentionPose.apply(pose,glance,weight,model.profile().attentionRig());
                bodyYaw=Mth.rotLerp((float)weight,bodyYaw,event.getFloat("baseYaw"));
                // Let the planned reorientation blink own the eyes, keeping random blinks away from it.
                boolean holdingDialogue=event.getBoolean("dialogue") && !event.contains("release")
                        && (now-event.getLong("start"))/20>=SamAttentionController.dialogueReadyTime(event);
                if (!holdingDialogue && (motionTime<.55 || motionTime>NpcAttentionMotion.holdEnd(event.getFloat("yaw"))-.20))
                    blink=glance.blink();
            }
        }
        if (wheelchair) {
            // Attention pivots about the rear axle, whose local centre remains (0, 7, 2).
            double base=Math.toRadians(bodyYaw);
            double axleX=Mth.lerp(partialTick,entity.xo,entity.getX())+2*Math.sin(base)/16;
            double axleZ=Mth.lerp(partialTick,entity.zo,entity.getZ())-2*Math.cos(base)/16;
            double travelScale = entity instanceof StardewNpcEntity ? NpcMotionProfile.TRAVEL_SPEED_MULTIPLIER : 1;
            var wheels=wheelchairClocks.computeIfAbsent(entity,e->new NativeWheelchairClock(travelScale))
                    .sample(time,frameTime,axleX,axleZ,bodyYaw-chairTurn,
                            wheelchairGrounded(entity) && entity.isAlive()
                            && !entity.isInWaterOrBubble() && !entity.isPassenger(),chairPreparing);
            NativeGeorgePose.locomotion(pose,wheels);
            if (chairAttention!=null) NativeGeorgePose.attention(pose,chairAttention,chairAttentionWeight);
        }
        String blinkClip = "animation."+npcId+".blink";
        if (blink >= 0 && model.profile().visibleBlink() && model.clips().containsKey(blinkClip)) {
            pose.apply(blinkClip, blink);
        }
        double scriptedSeconds = 0;
        if (entity instanceof EventActorEntity actor && !actor.getCustomAnimationName().isEmpty()) {
            String requested = actor.getCustomAnimationName();
            String clip = NativeActorAnimation.resolve(model,npcId,requested);
            if ("spouse_kiss".equals(requested)) {
                double duration = Math.max(1, actor.presentationCycleSeconds * 20);
                double elapsed = entity.level().getGameTime() - actor.getCustomAnimationStartTick() + partialTick;
                spouseKiss(pose, npcId, elapsed / duration);
            } else if ("harvey".equals(npcId) && "dinner_reach".equals(requested)) {
                double elapsed = entity.level().getGameTime() - actor.getCustomAnimationStartTick() + partialTick;
                NativeActorAnimation.dinnerReach(pose, elapsed);
            } else if (HarveyAerobicsClass.PIVOT.equals(requested)) {
                HarveyAerobicsClass.pose(actor, pose, model, partialTick);
            } else if ("leo".equals(npcId) && "hut_ladder_descent".equals(requested)) {
                com.stardew.craft.client.gingerisland.LeoLadderDescent.pose(pose,
                        entity.level().getGameTime() + partialTick - actor.getCustomAnimationStartTick());
            } else if (wheelchair && requested.startsWith("leek_")) {
                NativeGeorgePose.gift(pose, requested, entity.level().getGameTime() + partialTick - actor.getCustomAnimationStartTick());
            } else if ("alex".equals(npcId) && AlexDustyScene.isGesture(requested)) {
                AlexDustyScene.gesture(pose, requested, entity.level().getGameTime() + partialTick - actor.getCustomAnimationStartTick());
            } else if (clip != null) {
                if ("gil".equals(npcId) && "cinema_doze".equals(requested)) {
                    pose.reset();
                    pose.setOpacity("chair", 0);
                }
                double age = (entity.level().getGameTime() - actor.getCustomAnimationStartTick() + partialTick) / 20;
                scriptedSeconds = presentationSeconds(actor, model, clip, age, partialTick);
                if (!actor.isCustomAnimationLooping() && actor.animationBlendSeconds > 0) {
                    double remaining = model.clips().get(clip).length() - scriptedSeconds;
                    double weight = smooth(Math.min(scriptedSeconds, remaining) / actor.animationBlendSeconds);
                    pose.blend(clip, scriptedSeconds, weight);
                } else {
                    NativeActorAnimation.apply(pose,model,clip,scriptedSeconds,actor.isCustomAnimationLooping());
                }
            } else if (missingActorClips.add(requested)) {
                com.stardew.craft.StardewCraft.LOGGER.warn(
                        "Missing native cutscene animation {} for NPC {}; keeping its current model and locomotion",
                        requested,npcId);
            }
        }
        if (!wheelchair && (walk.weight()>0 || (event!=null && event.getBoolean("dialogue")
                && SamAttentionController.isActive(event,entity.level().getGameTime()+(double)partialTick))))
            pose.groundFeet(model.profile().groundOffset());
        // Navigation owns the legs. Keep Gus's two hands on the neck and bow as he exits.
        if ("gus".equals(npcId) && entity instanceof EventActorEntity musician
                && "violin".equals(musician.outfit()) && musician.getCustomAnimationName().isEmpty())
            pose.apply("animation.gus.violin_rest", 0);
        boolean servesDinner = "emily".equals(npcId) && entity instanceof EventActorEntity server && AlexDinnerScene.carrying(server);
        if (servesDinner) AlexDinnerScene.hold(pose);
        boolean carriesTomatoes = entity instanceof EventActorEntity actor && "demetrius".equals(npcId)
                && TomatoShoppingBag.isCarriedBy(actor);
        if (carriesTomatoes) TomatoShoppingBag.hold(pose);
        if (derbyLine != null && entity instanceof EventActorEntity angler && angler.derbySaying()>=0) {
            double jump = com.stardew.craft.port.PortJava.clamp((scriptedSeconds-.22)/.5,0,1);
            pose.addPosition("root",0,9*jump*(1-jump),0);
        }
        boolean filming = "shane".equals(npcId) && entity instanceof EventActorEntity
                && com.stardew.craft.cutscene.runtime.EventPlayer.get().isRunning()
                && "shane_town_commercial".equals(com.stardew.craft.cutscene.runtime.EventPlayer.get().currentEvent().id());
        if (filming && ((EventActorEntity) entity).getCustomAnimationName().isEmpty())
            pose.apply("animation.shane.commercial_carry", 1);
        if (entity instanceof StardewNpcEntity spouse) {
            float age = com.stardew.craft.client.combat.FarmerKissPose.spouseAge(spouse,partialTick);
            if (age >= 0) {
                bodyYaw = com.stardew.craft.client.combat.FarmerKissPose.spouseYaw(spouse);
                double weight = com.stardew.craft.port.PortJava.clamp(Math.min(age/4,(20-age)/4),0,1);
                if ("krobus".equals(npcId)) {
                    pose.addRotation("body",-3*weight,0,0);
                    pose.addRotation("arm_left",-34*weight,-12*weight,-12*weight);
                    pose.addRotation("arm_right",-34*weight,12*weight,12*weight);
                } else {
                    spouseKiss(pose, npcId, age / 20);
                }
            }
        }
        var texture = "clint".equals(npcId) && entity instanceof EventActorEntity actor
                && "commercial_blue".equals(actor.getCustomAnimationName())
                ? "stardewcraft:textures/entity/event/clint_joja_blue.png" : model.texture();
        org.joml.Vector3f stirAim = null;
        if ("harvey".equals(npcId) && entity instanceof EventActorEntity cook
                && ("dinner_stir".equals(cook.getCustomAnimationName()) || "dinner_taste".equals(cook.getCustomAnimationName()))) {
            var target = com.stardew.craft.cutscene.command.HarveyDinnerSetting.stirTarget(scriptedSeconds);
            var feet = cook.getPosition(partialTick);
            if (target != null) {
                bodyYaw = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.yawTo("cook_pan",feet.x,feet.z,bodyYaw);
                if ("dinner_stir".equals(cook.getCustomAnimationName()))
                    stirAim = HarveyDinnerSpoon.aimStirringArm(pose,feet,bodyYaw,model.profile().groundOffset(),target);
            }
        }
        float seat = 0;
        if (entity instanceof EventActorEntity patron && !wheelchair) {
            float t = patron.cinemaSeatProgress(partialTick);
            seat = t*t*(3-2*t);
        }
        if (seat > 0) {
            // Feet stay at the forward edge. The hips travel back to the cushion as the knees fold.
            stack.pushPose();
            double toCushion = .5 - com.stardew.craft.communitycenter.CinemaAuditorium.GUEST_STANDING_Z;
            int busSeat = entity instanceof EventActorEntity guest ? guest.busCushionHeight() : 0;
            if (busSeat > 0) toCushion = (busSeat == 11 ? 8 : 10) / 16.0;
            // Seat heights are measured from the footwell. Small patrons climb up onto the cushion.
            float hips = pose.hasBone("leg_left")
                    ? pose.pointOnBone("leg_left", 0, 0, 0).y + model.profile().groundOffset() : 12;
            double rise = ((busSeat > 0 ? busSeat : 9) - hips) / 16.0;
            double height = rise > 0 ? rise * seat * (2 - seat) : rise * seat;
            double slide = rise > 0 ? seat * seat * (2 - seat) : seat;
            // The cinema faces north and the parked coach faces west. This stack is still world-aligned.
            if (busSeat > 0) stack.translate(toCushion * slide, height, 0);
            else stack.translate(0, height, toCushion * slide);
            double transfer = 4*seat*(1-seat);
            if (pose.hasBone("body")) pose.addRotation("body", -12*transfer, 0, 0);
            for (String side : new String[]{"left","right"}) {
                if (pose.hasBone("leg_"+side)) pose.addRotation("leg_"+side, 83*seat, 0, 0);
                if (pose.hasBone("shin_"+side)) pose.addRotation("shin_"+side, -85*seat, 0, 0);
            }
        }
        boolean carriesSnack = entity instanceof EventActorEntity patron && !patron.cinemaSnack().isEmpty();
        var snackHold = carriesSnack ? cinemaSnack.pose((EventActorEntity) entity, model, pose, partialTick) : null;
        poseRenderer.render(entity,stack,buffers,light,model,pose,bodyYaw,texture);
        if (snackHold != null) {
            stack.pushPose();
            NativeNpcPoseRenderer.applyModelTransform(stack, model, bodyYaw);
            CinemaSnackProp.render((EventActorEntity)entity, snackHold, stack, buffers, light);
            stack.popPose();
        }
        if (seat > 0) stack.popPose();
        if ("sam".equals(npcId) && entity instanceof EventActorEntity composer) {
            String clip = composer.getCustomAnimationName();
            if ("composer_read".equals(clip) || "composer_lower".equals(clip))
                SamComposerLetter.render(pose,"composer_lower".equals(clip),bodyYaw,model.profile().groundOffset(),stack,buffers,light);
            else if ("composer_strum".equals(clip) || "composer_hold".equals(clip))
                SamAcousticGuitar.render(pose, bodyYaw, model, stack, buffers, light);
        }
        if ("harvey".equals(npcId) && entity instanceof EventActorEntity cook &&
                java.util.Set.of("dinner_stir","dinner_taste","dinner_seated","dinner_eat").contains(cook.getCustomAnimationName()))
            HarveyDinnerSpoon.render(cook.getCustomAnimationName(),stirAim,pose,bodyYaw,model.profile().groundOffset(),stack,buffers,light);
        if ("leah".equals(npcId) && entity instanceof EventActorEntity artist && "lesson_paint".equals(artist.getCustomAnimationName()))
            LeahLessonBrush.npc(pose, artist, bodyYaw, model.profile().groundOffset(), scriptedSeconds, stack, buffers, light);
        if ("shane".equals(npcId) && entity instanceof EventActorEntity caretaker)
            com.stardew.craft.client.cutscene.ShaneHenCare.render(caretaker, caretaker.getCustomAnimationName(), pose, bodyYaw, model.profile().groundOffset(),
                    scriptedSeconds, partialTick, stack, buffers, light);
        if (filming)
            com.stardew.craft.client.cutscene.ShaneCamcorder.render(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if (entity instanceof EventActorEntity participant && participant.getCustomAnimationName().startsWith("board_")
                && ("sebastian".equals(npcId) || "sam".equals(npcId)))
            SolarionCards.render(pose, bodyYaw, model.profile().groundOffset(), "sam".equals(npcId), stack, buffers, light);
        if ("sebastian".equals(npcId) && entity instanceof EventActorEntity guest
                && ("rain_open".equals(guest.getCustomAnimationName()) || "rain_shelter".equals(guest.getCustomAnimationName())))
            SebastianRainUmbrella.render(guest, pose, bodyYaw, model.profile().groundOffset(), scriptedSeconds, stack, buffers, light);
        if ("sebastian".equals(npcId) && entity instanceof EventActorEntity keeper
                && com.stardew.craft.client.renderer.TerrariumFrogsRenderer.carrying(keeper.getCustomAnimationName())
                && com.stardew.craft.cutscene.runtime.EventPlayer.get().getActor("rescued_frog") != null)
            com.stardew.craft.client.renderer.TerrariumFrogsRenderer.carried(stack, buffers, light, pose, bodyYaw, model.profile().groundOffset());
        if (derbyLine != null && entity instanceof EventActorEntity angler)
            derbyLine.render(angler,model,pose,bodyYaw,scriptedSeconds,partialTick,stack,buffers,light);
        if ("maru".equals(npcId) && entity instanceof EventActorEntity nurse)
            com.stardew.craft.client.cutscene.MaruClinicSample.track(nurse, pose, bodyYaw, model.profile().groundOffset(), partialTick);
        if ("maru".equals(npcId) && entity instanceof EventActorEntity inventor
                && "tinker_play".equals(inventor.getCustomAnimationName()))
            MaruWrench.render(pose, bodyYaw, model.profile().groundOffset(), 1, stack, buffers, light);
        if ("pam".equals(npcId) && entity instanceof EventActorEntity pam)
            PamTasting.render(pam, pose, bodyYaw, model.profile().groundOffset(), scriptedSeconds, stack, buffers, light);
        if (carriesTomatoes) TomatoShoppingBag.render(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if ("abigail".equals(npcId) && entity instanceof EventActorEntity rescuer
                && "woodland_strike".equals(rescuer.getCustomAnimationName()))
            AbigailSword.render(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if (entity instanceof EventActorEntity musician && "abigail".equals(npcId)
                && ("flute_play".equals(musician.getCustomAnimationName()) || "flute_hold".equals(musician.getCustomAnimationName())))
            RainInstruments.flute(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if (entity instanceof EventActorEntity gamer && "abigail".equals(npcId)
                && "console_play".equals(gamer.getCustomAnimationName()))
            ConsoleController.render(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if ("leah".equals(npcId) && entity instanceof EventActorEntity picker
                && picker.getCustomAnimationName().startsWith("fruit_") && !picker.getMainHandItem().isEmpty())
            LeahPickedFruit.render(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if ("gunther".equals(npcId) && entity instanceof EventActorEntity curator && !curator.getMainHandItem().isEmpty())
            MuseumSpecimen.render(curator, pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if ("caroline".equals(npcId) && entity instanceof EventActorEntity hostess
                && hostess.getMainHandItem().is(com.stardew.craft.block.ModBlocks.WHITE_TEACUP.get().asItem())) {
            CarolineTeaCup.render(hostess.getMainHandItem(), pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        }
        if ("elliott".equals(npcId) && entity instanceof EventActorEntity writer
                && pose.hasBone("saloon_mug_pitch") && writer.getMainHandItem().is(com.stardew.craft.item.ModItems.BEER.get()))
            SaloonTankard.renderElliott(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if (servesDinner) AlexDinnerScene.platesInHands(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if ("haley".equals(npcId) && entity instanceof EventActorEntity haley) {
            com.stardew.craft.client.cutscene.HaleyJarScene.sampleHaley(haley,pose,bodyYaw,model.profile().groundOffset(),partialTick);
            com.stardew.craft.client.cutscene.HaleyPhotography.sampleHands(haley,pose,bodyYaw,model.profile().groundOffset(),partialTick);
            String clip = haley.getCustomAnimationName();
            if ("bracelet_found".equals(clip) || "bracelet_embrace".equals(clip) || "bracelet_thanks".equals(clip))
                com.stardew.craft.client.cutscene.HaleyBraceletSearch.wearOnWrist(pose,bodyYaw,model.profile().groundOffset(),stack,buffers,light);
        }
        if ("alex".equals(npcId) && entity instanceof EventActorEntity alex && "dusty_offer".equals(alex.getCustomAnimationName()))
            AlexDustyScene.steak(pose,bodyYaw,model.profile().groundOffset(),stack,buffers,light);
        if ("alex".equals(npcId) && entity instanceof EventActorEntity alex)
            com.stardew.craft.client.cutscene.AlexBeachGridball.sample(alex,pose,bodyYaw,model.profile().groundOffset(),scriptedSeconds,partialTick);
        if ("gus".equals(npcId) && entity instanceof EventActorEntity gus)
            com.stardew.craft.client.cutscene.GusSauceScene.samplePalm(gus,pose,bodyYaw,model.profile().groundOffset(),scriptedSeconds,partialTick);
        if ("penny".equals(npcId) && entity instanceof EventActorEntity penny
                && ("cook_offer".equals(penny.getCustomAnimationName()) || "cook_lift".equals(penny.getCustomAnimationName())))
            com.stardew.craft.client.cutscene.PennyCookingScene.renderDish(pose,bodyYaw,model.profile().groundOffset(),stack,buffers,light);
        if (entity instanceof EventActorEntity diner && diner.getCustomAnimationName().startsWith("omelet_plate"))
            com.stardew.craft.client.cutscene.GusOmeletScene.renderPlate(npcId,pose,bodyYaw,model.profile().groundOffset(),stack,buffers,light);
        if (wheelchair && entity instanceof EventActorEntity george && "leek_hold".equals(george.getCustomAnimationName()))
            com.stardew.craft.client.cutscene.GeorgeGiftParcels.leekInLap(pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
        if ("emily".equals(npcId) && entity instanceof EventActorEntity actor && !entity.isInvisible()) {
            com.stardew.craft.client.cutscene.EmilyRescuedParrot.renderHeld(actor,pose,bodyYaw,
                    model.profile().groundOffset(),scriptedSeconds,partialTick,stack,buffers,light);
        }
        if (dockFishing != null && entity instanceof EventActorEntity actor) {
            renderPan(actor, pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
            pipe.render(actor, pose, bodyYaw, model.profile().groundOffset(), stack, buffers, light);
            dockFishing.render(actor, actor.getCustomAnimationName(), pose, bodyYaw, scriptedSeconds, stack, buffers, light);
        }
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }

    private static void renderAerobicStep(float yaw, PoseStack stack, MultiBufferSource buffers, int light) {
        var blocks = net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        stack.pushPose();
        stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - yaw));
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        stack.pushPose();
        stack.translate(-4.75, 0, -5.5);
        stack.scale(9.5F, .75F, 5.25F);
        blocks.renderSingleBlock(net.minecraft.world.level.block.Blocks.PURPLE_CONCRETE.defaultBlockState(),
                stack, buffers, light, overlay);
        stack.popPose();
        stack.translate(-5.25, .75, -5.75);
        stack.scale(10.5F, 1.25F, 5.75F);
        blocks.renderSingleBlock(net.minecraft.world.level.block.Blocks.PURPUR_BLOCK.defaultBlockState(),
                stack, buffers, light, overlay);
        stack.popPose();
    }

    private static void renderGardenSpade(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                                          MultiBufferSource buffers, int light) {
        var forearm = pose.boneMatrix("forearm_right");
        var palm = forearm.transformPosition(new org.joml.Vector3f(-5.3f, 10.8f, -1.2f));
        stack.pushPose();
        stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(forearm.getNormalizedRotation(new org.joml.Quaternionf()));
        stack.scale(.43f, .34f, .43f);
        // Grip the existing shovel shaft at 21 model pixels, after its authored 22.5-degree lean.
        stack.translate(-8.0 / 16, -19.4 / 16, -12.4 / 16);
        var shovel = com.stardew.craft.block.ModBlocks.LEANING_SHOVEL.get().defaultBlockState();
        net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                shovel, stack, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }

    private static void renderPan(EventActorEntity actor, NativeNpcPose pose, float yaw, float ground,
                                  PoseStack stack, MultiBufferSource buffers, int light) {
        String clip = actor.getCustomAnimationName();
        if (actor.isInvisible() || !("pan_lift".equals(clip) || "pan_offer".equals(clip))) return;
        var palm = pose.boneMatrix("forearm_right").transformPosition(new org.joml.Vector3f(-5.45f, 12.4f, -1.4f));
        stack.pushPose();
        stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16 - .12);
        stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-42));
        stack.scale(.52f, .52f, .52f);
        net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(
                com.stardew.craft.item.ModItems.COPPER_PAN.get().getDefaultInstance(),
                net.minecraft.world.item.ItemDisplayContext.FIXED, light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, stack, buffers, actor.level(), actor.getId());
        stack.popPose();
    }

    private static double presentationSeconds(EventActorEntity actor, NativeNpcModel model, String clip,
                                               double worldSeconds, float partialTick) {
        if (actor.holdAtSeconds >= 0) return actor.holdAtSeconds;
        var story = com.stardew.craft.cutscene.runtime.EventPlayer.get();
        double time = story.isRunning() && actor.presentationStart >= 0
                ? (story.presentationTick() - actor.presentationStart + partialTick) / 20.0 : worldSeconds;
        return Math.max(0, time) * (actor.presentationCycleSeconds > 0
                ? model.clips().get(clip).length() / actor.presentationCycleSeconds : 1.0);
    }

    private void useActivityModel(NativeNpcModel performance) {
        if (performance != activityModel) {
            activityModel = performance;
            activityPose = new NativeNpcPose(performance);
            activityReferencePose = new NativeNpcPose(performance);
        }
    }

    private boolean renderScheduleActivity(T entity, net.minecraft.nbt.CompoundTag event, float yaw,
            float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        var performance = seasonalModel(entity, event.getString("action"));
        if (performance == null || !performance.clips().containsKey(event.getString("playClip"))) return false;
        useActivityModel(performance);
        double now = entity.level().getGameTime()+(double)partialTick;
        double elapsed = Math.max(0,(now-event.getLong("start"))/20);
        double enter = Math.max(1,event.getInt("enterTicks"))/20.0;
        double exit = Math.max(1,event.getInt("exitTicks"))/20.0;
        boolean exiting = event.contains("exit");
        double exitTime = exiting ? Math.max(0,(now-event.getLong("exit"))/20) : 0;
        activityPose.reset();
        double idleTime = (entity.tickCount+(double)partialTick)/20;
        String idleClip = "animation."+npcId+".idle";
        // A dedicated prop model can author its standing base in the bind pose.
        if (performance.clips().containsKey(idleClip)) activityPose.apply(idleClip,idleTime);
        boolean heldFurniturePose = !event.getString("support").isEmpty()
                && event.getString("enterClip").equals(event.getString("playClip"))
                && event.getString("exitClip").equals(event.getString("playClip"));
        if (!event.getString("support").isEmpty() || event.getString("transition").equals("clips")) {
            if (exiting) {
                activityPose.apply(event.getString("playClip"),Math.max(0,(event.getLong("exit")-event.getLong("start"))/20.0-enter));
                activityPose.blend(event.getString("exitClip"),exitTime,smooth(exitTime/Math.min(exit,.2)));
                NativeActivityStandingPose.blend(activityPose,activityReferencePose,performance,idleClip,idleTime,
                        event.getString("enterClip"),!event.getString("support").isEmpty(),
                        NativeActivityStandingPose.standingWeight(exitTime,exit,true,heldFurniturePose));
            } else if (elapsed < enter) {
                activityPose.apply(event.getString("enterClip"),elapsed);
                NativeActivityStandingPose.blend(activityPose,activityReferencePose,performance,idleClip,idleTime,
                        event.getString("enterClip"),!event.getString("support").isEmpty(),
                        NativeActivityStandingPose.standingWeight(elapsed,enter,false,heldFurniturePose));
            }
            else {
                activityPose.apply(event.getString("enterClip"),enter);
                activityPose.blend(event.getString("playClip"),elapsed-enter,smooth((elapsed-enter)/.25));
            }
        } else {
            // Partners may finish walking on different ticks. Their steps share a beat.
            double clipTime = StardewNpcEntity.isSaloonDance(event.getString("definition")) ? now / 20 : elapsed;
            if (com.stardew.craft.building.runtime.RobinHammer.isFarmhouse(event))
                clipTime = com.stardew.craft.building.runtime.RobinHammer.phase(event,now) / 20.0;
            double weight = exiting ? 1-smooth(exitTime/exit) : smooth(elapsed/enter);
            activityPose.blend(event.getString("playClip"),clipTime,weight);
            if ("jodi:dishes".equals(event.getString("definition")) && event.contains("activityTarget")) {
                // The schedule faces north. Use the server's fixture anchor, independent of final path rounding.
                NativeActivityStandingPose.alignDishwater(activityPose, weight,
                        16 * (event.getDouble("targetX") - event.getDouble("x")),
                        16 * (event.getDouble("targetY") - event.getDouble("y")),
                        16 * (event.getDouble("targetZ") - event.getDouble("z")));
            }
        }
        if (com.stardew.craft.farm.FarmhouseInterior.BED.equals(event.getString("point"))
                && event.contains("approachX") && (exiting || elapsed < enter)) {
            var clip = performance.clips().get(event.getString(exiting ? "exitClip" : "enterClip"));
            NativeActivityStandingPose.alignBedside(activityPose, performance, clip, exiting ? exitTime : elapsed,
                    exiting, event.getDouble("approachX"), event.getDouble("approachY"), event.getDouble("approachZ"),
                    event.getFloat("yaw") - event.getFloat("endYaw"));
        }
        // An action that owns the eyelids (sleep, an intentional eye closure) wins.
        String eyeOwner = exiting ? event.getString("exitClip") : elapsed<enter
                ? event.getString("enterClip") : event.getString("playClip");
        var eyeClip = performance.clips().get(eyeOwner);
        boolean ownsEyelids = eyeClip != null && eyeClip.tracks().stream().anyMatch(track ->
                switch (performance.bones().get(track.bone()).name()) {
                    case "lid_left", "lid_right", "eyelid_left", "eyelid_right" -> true;
                    default -> false;
                });
        String blinkClip = "animation."+npcId+".blink";
        if (!ownsEyelids && performance.profile().visibleBlink() && performance.clips().containsKey(blinkClip)) {
            var clock = clocks.computeIfAbsent(entity,e -> new IdleBlinkClock(e.getUUID(),performance.profile()));
            double blink = clock.sample(idleTime);
            if (blink >= 0) activityPose.apply(blinkClip,blink);
        }
        double placement = heldFurniturePose ? (exiting ? 1 - smooth(exitTime / exit) : smooth(elapsed / enter)) : 1;
        float placementYaw = Mth.rotLerp((float) placement, event.getFloat("endYaw"), event.getFloat("yaw"));
        stack.pushPose();
        stack.translate(placement * (event.getDouble("x") - Mth.lerp(partialTick,entity.xo,entity.getX())),
                placement * (event.getDouble("y") - Mth.lerp(partialTick,entity.yo,entity.getY())),
                placement * (event.getDouble("z") - Mth.lerp(partialTick,entity.zo,entity.getZ())));
        if (!exiting && com.stardew.craft.building.runtime.RobinHammer.isFarmhouse(event)) {
            double tick = com.stardew.craft.building.runtime.RobinHammer.phase(event,now);
            double since = tick >= 37 ? tick-37 : tick-16;
            if (since >= 0 && since < 5) stack.translate(.017*(1-since/5)*Math.sin(since*Math.PI),0,0);
        }
        double quilt = 0;
        var bedQuilt = OccupiedBedQuilt.forSleeper(entity, event);
        if (bedQuilt != null) {
            double settling = exiting ? exit - exitTime : elapsed;
            quilt = smooth((settling - 2.45) / 1.8);
            // The legs slip under the cover first; the arms settle under its top edge last.
            float legs = (float)(1 - smooth((settling - 2.75) / .7));
            float arms = (float)(1 - smooth((settling - 3.5) / .7));
            activityPose.setOpacity("leg_left", legs);
            activityPose.setOpacity("leg_right", legs);
            if (bedQuilt.skirtBone != null) activityPose.setOpacity(bedQuilt.skirtBone, legs);
            // Leave the hands resting above the quilt visible.
            if (!"alex:sleep".equals(event.getString("definition"))) {
                if (!"leah:sleep".equals(event.getString("definition"))) activityPose.setOpacity("arm_left", arms);
                if (bedQuilt != OccupiedBedQuilt.CAROLINE) activityPose.setOpacity("arm_right", arms);
            }
        }
        poseRenderer.render(entity,stack,buffers,light,performance,activityPose,placementYaw);
        if ("shane:patio_charlie".equals(event.getString("definition")) && !entity.isInvisible()) {
            String clip = exiting ? "hen_lower" : elapsed < enter ? "hen_lift" : "hen_cradle";
            com.stardew.craft.client.cutscene.ShaneHenCare.render(entity, clip, activityPose, placementYaw,
                    performance.profile().groundOffset(), exiting ? exitTime : elapsed, partialTick, stack, buffers, light);
        }
        if ("robin:exercise".equals(event.getString("definition"))) {
            renderAerobicStep(placementYaw, stack, buffers, light);
        }
        if (dockFishing != null && "willy:fishing".equals(event.getString("definition"))) {
            dockFishing.render(entity, "dock_wait", activityPose, placementYaw, elapsed, stack, buffers, light);
        }
        if ("maru:tinker".equals(event.getString("definition"))) {
            float grip = (float) (exiting ? 1 - smooth(exitTime / exit) : smooth(elapsed / enter));
            MaruWrench.render(activityPose, placementYaw, performance.profile().groundOffset(), grip, stack, buffers, light);
        }
        if ("lewis:garden".equals(event.getString("definition")))
            renderGardenSpade(activityPose, placementYaw, performance.profile().groundOffset(), stack, buffers, light);
        if ("lewis:drink".equals(event.getString("definition")))
            SaloonTankard.renderLewis(activityPose, placementYaw, performance.profile().groundOffset(), stack, buffers, light);
        if ("elliott:drink".equals(event.getString("definition")))
            SaloonTankard.renderElliott(activityPose, placementYaw, performance.profile().groundOffset(), stack, buffers, light);
        if ("abigail:flute".equals(event.getString("definition")) && elapsed >= enter && !exiting)
            RainInstruments.flute(activityPose, placementYaw, performance.profile().groundOffset(), stack, buffers, light);
        if ("abigail:videogames".equals(event.getString("definition")) && elapsed >= enter && !exiting)
            ConsoleController.render(activityPose, placementYaw, performance.profile().groundOffset(), stack, buffers, light);
        if ("haley:photo".equals(event.getString("definition")) && !entity.isInvisible()) {
            com.stardew.craft.client.cutscene.HaleyPhotography.renderScheduleCamera(stack, buffers, light, activityPose,
                    placementYaw, performance.profile().groundOffset());
        }
        if (bedQuilt != null && quilt > 0) bedQuilt.render(entity, event, quilt, stack, buffers, light);
        stack.popPose();
        super.render(entity,yaw,partialTick,stack,buffers,light);
        return true;
    }

    private static void spouseKiss(NativeNpcPose pose, String npcId, double phase) {
        var wedding = NativeNpcAssets.model(npcId + "_wedding");
        var clip = wedding == null ? null : wedding.clips().get("animation." + npcId + ".wedding_kiss");
        double weight = com.stardew.craft.port.PortJava.clamp(Math.min(phase, 1 - phase) * 5, 0, 1);
        if (clip != null && weight > 0) pose.sampleCostumeClip(wedding, clip, phase, weight);
    }

    private static double smooth(double value) {
        double t = com.stardew.craft.port.PortJava.clamp(value,0,1);
        return t*t*t*(10+t*(-15+6*t));
    }

    private SamActivity activity(Mob entity) {
        if (!"sam".equals(npcId)) return null;
        return entity instanceof StardewNpcEntity npc && npc.isPlayingNativeActivity() ? npc.getNativeActivity()
                : entity instanceof EventActorEntity actor ? actor.getNativeActivity() : null;
    }

}
