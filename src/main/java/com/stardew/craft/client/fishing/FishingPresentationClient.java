package com.stardew.craft.client.fishing;

import com.stardew.craft.client.tool.FarmToolCarry;
import com.stardew.craft.client.tool.FarmToolMotion;
import net.minecraft.world.InteractionHand;

import com.stardew.craft.fishing.FishingSurface;
import com.stardew.craft.fishing.FishingCastPose;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.fishing.FishingPresentationPhase;
import com.stardew.craft.fishing.network.FishingPresentationPayload;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid=StardewCraft.MODID,value=Dist.CLIENT)
public final class FishingPresentationClient {
    private static final Map<UUID,State> STATES=new HashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel level;
    public static final class State {
        UUID session;public FishingPresentationPhase phase=FishingPresentationPhase.STOP;
        public final FishingRigPose pose,previous,scratch;
        public final FishingBaitModels.SelectionCache bait=new FishingBaitModels.SelectionCache();
        public final FishingTackleModels.SelectionCache tackles=new FishingTackleModels.SelectionCache();
        Matrix4f playerModelTransform;
        boolean bodyRendered;
        public long started=Util.getMillis(),received=started,clipChanged=started,lastFrame=started;
        public Vec3 launchHookOffset=new Vec3(.75/16,-6.875/16,0);
        public int hook=-1;public Vec3 bobber=Vec3.ZERO,oldBobber=Vec3.ZERO,origin=Vec3.ZERO;
        public ItemStack stack=ItemStack.EMPTY;public boolean fish,held,controlled;
        public float fishPosition=.927f,progress=.3f,velocity;
        public String clip="equip_raise",profile="";
        float crankOffset,lookPitch,supportWeight,entrySupport;
        double castHeldFor;
        FishingHandView.Frame castFrom, fightEntry, catchEntry, exitEntry;
        Vec3 exitOrigin = Vec3.ZERO;
        double exitEntrySag = 1;
        boolean exitAfloat;
        Vector3f catchReelGrip;
        final FishingFightMotion.Load fightLoad = new FishingFightMotion.Load();
        float reelStartAngle;
        int reelClick;
        long localFeedbackAt;
        final Vector3f supportPalm = new Vector3f();public double clipTime,reelTime;
        final FishingHandView handView = new FishingHandView(FishingRigAssets.rig);
        Matrix4f viewMount;
        Vector3f viewElbow;
        FarmToolMotion.Pose carry = FarmToolMotion.Pose.REST;
        float equipHeight = 1;
        public boolean splashed,pulled,caught,stored;long lastDrop;
        State(){pose=new FishingRigPose(FishingRigAssets.rig);previous=new FishingRigPose(FishingRigAssets.rig);scratch=new FishingRigPose(FishingRigAssets.rig);pose.sample("equip_raise",0);previous.copy(pose);clipChanged=started-160;}
        public double elapsed(){return Math.max(0,(Util.getMillis()-started)/1000.0);}
        public double length(){return FishingRigAssets.clips.get(clip).length();}
        public boolean finishing(){return phase==FishingPresentationPhase.CATCH||phase==FishingPresentationPhase.FAIL||phase==FishingPresentationPhase.RETRIEVE;}
        public double catchTime(){return profile.equals("_near")?1.15:profile.equals("_far")?1.758333333:1.533333333;}
        public double hideTime(){return catchTime()+(fish?2.3:1.565);}
        public boolean catchVisible(){return phase==FishingPresentationPhase.CATCH && elapsed()>=.3&&elapsed()<hideTime()&&!stack.isEmpty();}
        String catchAnchor(){return fish?"caught_fish":stack.getItem() instanceof BlockItem?"caught_block":"caught_item";}
        public boolean idleClip(){return clip.equals("ready_idle")||clip.equals("ready_one_hand");}
        public boolean busy(){return phase!=FishingPresentationPhase.STOP && !(finishing()&&idleClip());}
        private void captureCastDraw() {
            castHeldFor = phase == FishingPresentationPhase.CHARGE ? elapsed() : 0;
            castFrom = phase == FishingPresentationPhase.CHARGE ? handView.castFrame(this, castHeldFor) : null;
        }
        void enterFightPhase(FishingPresentationPhase next) {
            if (!FishingFightMotion.owns(next)) return;
            fightEntry = handView.actionFrame(this, elapsed());
            if (next == FishingPresentationPhase.MINIGAME) {
                fightLoad.reset();
                reelStartAngle = pose.channels[pose.index("rod_crank")][3];
                reelTime = 0;
                reelClick = 0;
                localFeedbackAt = 0;
            }
        }

        void captureCatch() {
            catchEntry = handView.actionFrame(this, elapsed());
            catchReelGrip = null;
            if (phase == FishingPresentationPhase.MINIGAME && viewMount != null && supportWeight > 0) {
                var grip = FishingForearms.crankHand(this,new Matrix4f(viewMount).invert(),FishingStroke.reelPalm(pose));
                catchReelGrip = viewMount.transformPosition(grip);
            }
        }

        void captureExit(Vec3 origin, boolean afloat) {
            double t = elapsed();
            exitEntry = handView.actionFrame(this, t);
            exitOrigin = origin;
            exitAfloat = afloat;
            exitEntrySag = FishingPresentationRenderer.lineSag(this, t);
            reelStartAngle = pose.channels[pose.index("rod_crank")][3];
            reelTime = 0;
            reelClick = 0;
        }

        public void sample() {
            sample(Util.getMillis());
        }

        void sample(long now) {
            double dt=Math.min(.05,Math.max(0,(now-lastFrame)/1000.0));lastFrame=now;
            double t=Math.max(0,(now-started)/1000.0),time=t;String next="ready_one_hand";
            switch(phase) {
                case CHARGE -> {next=t<.45?"charge_enter":"charge_hold";time=t<.45?t:t-.45;}
                case CAST -> {if(t<1.8)next="cast_release";else if(t<2.25){next="wait_enter";time=t-1.8;}else{next="wait_idle";time=t-2.25;}}
                case BITE -> {next=t<.5?"bite_notice":"wait_idle";time=t<.5?t:t-.5;}
                case HOOK -> {next=t<.45?"hook_set":"tension_hold";time=t<.45?t:t-.45;}
                case MINIGAME -> {
                    fightLoad.advance(dt, velocity);
                    if (t < FishingFightMotion.KNOB_CONTACT) {
                        next = "reel_grab";
                        time = t * .75 / FishingFightMotion.KNOB_CONTACT;
                    } else {
                        next = "reel_loop";
                        reelTime += Math.min(dt, t - FishingFightMotion.KNOB_CONTACT) * fightLoad.crankRate(held, controlled);
                        time = reelTime;
                    }
                }
                case CATCH -> {
                    String base=fish?"catch_lift":stack.getItem() instanceof BlockItem?"catch_block":"catch_item";
                    next=base+profile;double duration=FishingRigAssets.clips.get(next).length();
                    if(t>=duration){next=t<duration+.8?"success_to_ready":"ready_one_hand";time=t-duration;}
                }
                case FAIL, RETRIEVE -> {
                    var exitClip = FishingExitMotion.clip(this);
                    double duration = FishingRigAssets.clips.get(exitClip).length();
                    if (t < duration) next = exitClip;
                    else time = t - duration;
                }
                default -> { if(t<1.12)next="equip_raise";else time=t-1.12; }
            }
            boolean changed=!next.equals(clip);float crank=pose.channels[pose.index("rod_crank")][3];
            if(changed){previous.copy(pose);clip=next;clipChanged=now;}
            clipTime=FishingStroke.clipTime(next,time,castHeldFor);pose.sample(next,clipTime);
            FishingStroke.temperFlex(pose);
            if(changed)crankOffset=crank-pose.channels[pose.index("rod_crank")][3];
            pose.channels[pose.index("rod_crank")][3]+=crankOffset;pose.matrices();
            float blend=smooth((now-clipChanged)/160f);
            // A late catch packet can arrive after the receiving beat. Both the flight
            // endpoint and the world hand then need the current authored catch sample.
            if (FishingCatchMotion.owns(this) && next.startsWith("catch_lift")) {
                blend = Math.max(blend, smooth((float)(t/.16)));
            }
            if(blend<1)pose.mix(previous,blend);
            if (FishingFightMotion.owns(phase)) {
                if (phase == FishingPresentationPhase.MINIGAME) {
                    pose.channels[pose.index("rod_crank")][3] = (float)((reelStartAngle + 360 * reelTime) % 360);
                }
                FishingStroke.flexWithLine(pose, phase, t, fightLoad);
                pose.matrices();
            } else if (FishingExitMotion.owns(phase)) {
                reelTime = FishingExitMotion.turns(this, t);
                pose.channels[pose.index("rod_crank")][3] = (float)((reelStartAngle + 360 * reelTime) % 360);
                FishingStroke.releaseLine(pose, phase, t);
                pose.matrices();
            }
            float onCrank = switch (phase) {
                case MINIGAME -> FishingFightMotion.reachCrank(t);
                case CATCH -> entrySupport*(1-smooth((float)((t-.12)/.26)));
                case FAIL, RETRIEVE -> FishingExitMotion.support(this, t);
                default -> 0;
            };
            boolean hanging = phase==FishingPresentationPhase.STOP || phase==FishingPresentationPhase.CHARGE
                    || phase==FishingPresentationPhase.CAST && t<FishingCastPose.RELEASE_TIME || idleClip();
            pose.aim(lookPitch,hanging);
            FishingStroke.place(pose,phase,t,onCrank,hanging,idleClip(),castHeldFor,fightLoad);
            var socket=FishingStroke.socket(pose,false);
            var rest=new Vector3f(socket).add(-.8f,-8,-2);
            supportPalm.set(rest).lerp(FishingStroke.reelPalm(pose),onCrank);
            double catchReach = FishingCatchMotion.owns(this) ? .47 : .38;
            float showCatch=phase==FishingPresentationPhase.CATCH && !idleClip()
                    ? smooth((float)((t-catchTime()+catchReach)/catchReach))*(1-smooth((float)((t-hideTime())/.32))) : 0;
            if (showCatch>0) supportPalm.lerp(FishingCatchMotion.worldTarget(this,pose,catchAnchor(),t),showCatch);
            supportPalm.sub(socket).normalize(FishingStroke.PALM_REACH).add(socket);
            supportWeight=Math.max(onCrank,showCatch);
        }
    }
    public static boolean eligible(AbstractClientPlayer p){return FishingRigAssets.rig!=null&&p.isAlive()&&!p.isSpectator()&&!p.isInvisible()&&p.getMainHandItem().getItem() instanceof FishingRodItem&&p.getOffhandItem().isEmpty();}
    /** Only replace equipment inside the actual world actor pass. */
    public static boolean worldOwned(AbstractClientPlayer p){return FishingWorldRenderScope.owns(p.getUUID())&&!firstPerson(p)&&eligible(p);}
    static State tracked(AbstractClientPlayer player) { return STATES.get(player.getUUID()); }
    public static State state(AbstractClientPlayer p){if(!eligible(p))return null;var state=STATES.computeIfAbsent(p.getUUID(),k->new State());state.lookPitch=p.getViewXRot(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));return state;}
    static ItemStack visibleRod(AbstractClientPlayer player) {
        if (FishingRigAssets.rig == null || !firstPerson(player) || !player.isAlive() || player.isSpectator()
                || player.isInvisible() || player.isScoping()) return ItemStack.EMPTY;
        var mc = Minecraft.getInstance();
        var shown = FarmToolCarry.displayed(mc, InteractionHand.MAIN_HAND);
        var off = FarmToolCarry.displayed(mc, InteractionHand.OFF_HAND);
        if (shown == null || off == null) return eligible(player) ? player.getMainHandItem() : ItemStack.EMPTY;
        if (!(shown.getItem() instanceof FishingRodItem) || !off.isEmpty()) return ItemStack.EMPTY;
        return eligible(player) || !ItemStack.isSameItem(shown, player.getMainHandItem()) ? shown : ItemStack.EMPTY;
    }

    public static boolean ownsHandView(AbstractClientPlayer player) {
        return !visibleRod(player).isEmpty();
    }

    public static boolean ownsBobber(AbstractClientPlayer player) {
        return firstPerson(player) ? ownsHandView(player) : eligible(player);
    }

    static State viewState(AbstractClientPlayer player) {
        var state = STATES.computeIfAbsent(player.getUUID(), key -> new State());
        state.lookPitch = player.getViewXRot(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        return state;
    }

    public static void clear(){STATES.clear();level=Minecraft.getInstance().level;}
    public static void cancelLocal(){var p=Minecraft.getInstance().player;if(p!=null)STATES.remove(p.getUUID());FishingMinigameHud.cancel();}
    public static void receive(FishingPresentationPayload packet) {
        var mc=Minecraft.getInstance();if(mc.level==null)return;if(level!=mc.level)clear();
        if(mc.player!=null&&packet.actor().equals(mc.player.getUUID())&&!FishingInteractionState.accepts(packet.session()))return;
        var entity=mc.level.getPlayerByUUID(packet.actor());if(!(entity instanceof AbstractClientPlayer player))return;
        if(packet.phase()==FishingPresentationPhase.STOP){var old=STATES.get(packet.actor());if(old!=null&&packet.session().equals(old.session))STATES.remove(packet.actor());return;}
        var s=state(player);if(s==null)return;
        if(!packet.session().equals(s.session)||packet.phase()!=s.phase) {
            if (packet.phase()==FishingPresentationPhase.CATCH) {
                var actor=actorTransform(player,1);
                s.launchHookOffset=FishingPresentationRenderer.equippedHookOffset(player,s,actor);
                s.captureCatch();
            }
            if(packet.phase()==FishingPresentationPhase.CAST)s.captureCastDraw();
            boolean sameSession = packet.session().equals(s.session);
            if (FishingExitMotion.owns(packet.phase())) {
                var origin = sameSession && s.phase == FishingPresentationPhase.MINIGAME ? visualBobber(s) : packet.bobber();
                var hook = mc.level.getEntity(packet.hook());
                boolean afloat = packet.phase() == FishingPresentationPhase.FAIL
                        || hook != null && FishingSurface.isAfloat(hook) || FishingSurface.belowFloat(mc.level, origin);
                s.captureExit(origin, afloat);
                if (!sameSession) s.exitEntry = null;
            }
            s.enterFightPhase(packet.phase());
            s.entrySupport = sameSession || !FishingExitMotion.owns(packet.phase()) ? s.supportWeight : 0;
            s.previous.copy(s.pose);s.phase=packet.phase();s.session=packet.session();
            s.started=Util.getMillis()-Math.max(0,mc.level.getGameTime()-packet.started())*50;s.clipChanged=Util.getMillis();
            s.origin=packet.bobber();s.bobber=s.oldBobber=packet.bobber();s.stack=packet.stack().copy();s.fish=packet.fish();
            double distance=player.position().distanceTo(s.origin);s.profile=distance<4?"_near":distance>8?"_far":"";
            s.splashed=false;
            s.pulled=s.elapsed()>(FishingExitMotion.owns(s.phase)?FishingExitMotion.liftTime(s)+.20:.45);
            s.caught=s.elapsed()>s.catchTime()+.15;s.stored=s.elapsed()>=s.hideTime();
            var existingHook=mc.level.getEntity(packet.hook());if(existingHook!=null&&FishingSurface.isAfloat(existingHook)&&s.elapsed()>3)s.splashed=true;
            if(s.phase==FishingPresentationPhase.CHARGE)sound(player,ModSounds.FISHING_ROD_BEND.get(),.3f,.9f);
        }
        s.hook=packet.hook();s.oldBobber=visualBobber(s);s.bobber=packet.bobber();s.received=Util.getMillis();
        if (player != mc.player || s.phase != FishingPresentationPhase.MINIGAME
                || Util.getMillis() - s.localFeedbackAt > 180) {
            s.fishPosition=packet.fishPosition();s.progress=packet.progress();s.velocity=packet.velocity();s.held=packet.held();s.controlled=packet.controlled();
        }
    }
    public static void charge(UUID id){var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;receive(new FishingPresentationPayload(mc.player.getUUID(),id,FishingPresentationPhase.CHARGE,mc.level.getGameTime(),-1,mc.player.position(),ItemStack.EMPTY,false,.927f,.3f,0,false,false));}
    public static void castLocal(){var mc=Minecraft.getInstance();if(mc.player==null)return;var s=state(mc.player);if(s!=null&&s.session!=null){s.captureCastDraw();s.previous.copy(s.pose);s.phase=FishingPresentationPhase.CAST;s.started=s.clipChanged=Util.getMillis();s.hook=-1;}}
    public static void feedback(float position,float progress,float velocity,boolean held,boolean controlled){var mc=Minecraft.getInstance();if(mc.player==null)return;var s=state(mc.player);if(s!=null){s.fishPosition=position;s.progress=progress;s.velocity=velocity;s.held=held;s.controlled=controlled;s.localFeedbackAt=Util.getMillis();}}
    public static Vec3 visualBobber(State s){return s.oldBobber.lerp(s.bobber,Mth.clamp((Util.getMillis()-s.received)/100.0,0,1));}
    public static float smooth(float t){float q=Mth.clamp(t,0,1);return q*q*q*(10+q*(-15+6*q));}
    static boolean firstPerson(AbstractClientPlayer p){var mc=Minecraft.getInstance();return mc.getCameraEntity()==p&&mc.options.getCameraType().isFirstPerson();}
    public static Matrix4f actorTransform(AbstractClientPlayer p,float partial) {
        var mc = Minecraft.getInstance();
        var state = STATES.get(p.getUUID());
        var camera = mc.gameRenderer.getMainCamera();
        if (state != null && firstPerson(p) && camera.isInitialized()) {
            state.equipHeight = FarmToolCarry.mainHandHeight(mc, partial);
            int side = p.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
            state.carry = FarmToolCarry.rodCarry(side, partial);
            state.viewMount = state.handView.mount(state, state.elapsed());
            return FishingHandView.toWorld(camera, p.getMainArm() == HumanoidArm.LEFT).mul(state.viewMount);
        }
        var actor = baseActorTransform(p,partial);
        if (state != null) {
            state.viewMount = null;
            if (state.playerModelTransform != null) actor.mul(state.playerModelTransform);
        }
        return actor;
    }
    static Matrix4f baseActorTransform(AbstractClientPlayer p,float partial) {
        Vec3 position=p.getPosition(partial);float yaw=p.getViewYRot(partial);
        var m=new Matrix4f().translation((float)position.x,(float)position.y,(float)position.z).rotateY((float)Math.toRadians(180-yaw)).scale(1/16f);
        if(p.getMainArm()==HumanoidArm.LEFT)m.scale(-1,1,1);return m;
    }
    public static Vec3 world(Matrix4f m,Vector3f p){var v=m.transformPosition(new Vector3f(p));return new Vec3(v.x,v.y,v.z);}
    public static Vec3 catchOrigin(State s){return s.origin.add(0,.14,0).add(s.launchHookOffset);}
    /** Actual hook -> ballistic arc -> moving hand with matching final velocity. */
    public static Vec3 catchPosition(State s,Matrix4f actor) {
        return catchPosition(s,actor,s.elapsed());
    }
    static Vec3 catchPosition(State s,Matrix4f actor,double t) {
        double catchTime=s.catchTime();String anchor=s.catchAnchor();
        if(t>=catchTime)return s.viewMount == null ? world(actor,s.supportPalm)
                : world(viewTransform(s, actor), FishingHandView.inspectionPoint(s, t));
        var end = catchHand(s, actor, anchor, catchTime);
        double duration=catchTime-.3,u=Mth.clamp((t-.3)/duration,0,1);
        Vec3 start=catchOrigin(s);
        Vec3 gravity=new Vec3(0,-6.25,0),v0=end.subtract(start).subtract(gravity.scale(.5*duration*duration)).scale(1/duration);
        if(u<=.78)return start.add(v0.scale(u*duration)).add(gravity.scale(.5*u*u*duration*duration));
        double at=.78*duration,q=(u-.78)/.22,tail=duration-at;
        Vec3 a=start.add(v0.scale(at)).add(gravity.scale(.5*at*at)),va=v0.add(gravity.scale(at));
        Vec3 vb=catchHand(s, actor, anchor, catchTime+.01).subtract(end).scale(100);
        return a.scale(2*q*q*q-3*q*q+1).add(va.scale((q*q*q-2*q*q+q)*tail)).add(end.scale(-2*q*q*q+3*q*q)).add(vb.scale((q*q*q-q*q)*tail));
    }
    static Matrix4f viewTransform(State state, Matrix4f actor) {
        return new Matrix4f(actor).mul(new Matrix4f(state.viewMount).invert());
    }
    private static Vec3 catchHand(State state, Matrix4f actor, String anchor, double t) {
        if (state.viewMount != null) return world(viewTransform(state, actor), FishingHandView.inspectionPoint(state, t));
        String clip = state.fish ? "catch_lift" : state.stack.getItem() instanceof BlockItem ? "catch_block" : "catch_item";
        state.scratch.sample(clip + state.profile, t);
        state.scratch.aim(state.lookPitch);
        var socket=FishingStroke.socket(state.scratch,false);
        var target=FishingCatchMotion.worldTarget(state,state.scratch,anchor,t);
        return world(actor,target.sub(socket).normalize(FishingStroke.PALM_REACH).add(socket));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();if(mc.level!=level)clear();if(mc.level==null)return;
        STATES.entrySet().removeIf(e->!(mc.level.getPlayerByUUID(e.getKey()) instanceof AbstractClientPlayer p)|| (!eligible(p) && !ownsHandView(p)));
        for(var entry:STATES.entrySet()){
            var player=(AbstractClientPlayer)mc.level.getPlayerByUUID(entry.getKey());var s=entry.getValue();
            if (!eligible(player)) continue;
            s.sample();double t=s.elapsed();
            var hook=mc.level.getEntity(s.hook);
            if(!FishingExitMotion.owns(s.phase)&&hook!=null&&FishingSurface.isAfloat(hook)&&!s.splashed){s.splashed=true;splash(visualBobber(s),8);sound(player,ModSounds.DROP_ITEM_IN_WATER.get(),.35f,1.1f);}
            if (s.phase == FishingPresentationPhase.MINIGAME) {
                int click = (int)(s.reelTime * 2);
                if (click > s.reelClick) {
                    s.reelClick = click;
                    sound(player,s.held?ModSounds.FAST_REEL.get():ModSounds.SLOW_REEL.get(),.16f,s.controlled?1.05f:.88f);
                    if (s.fightLoad.give > .25f) splash(visualBobber(s),2);
                }
            }
            if (FishingExitMotion.owns(s.phase) && !s.idleClip()) {
                int click = (int)(s.reelTime * 3);
                if (click > s.reelClick) {
                    s.reelClick = click;
                    sound(player,ModSounds.SLOW_REEL.get(),.15f,.94f);
                }
                if (s.exitAfloat && t >= FishingExitMotion.liftTime(s) && !s.pulled) {
                    s.pulled = true;
                    splash(s.exitOrigin, 4);
                    sound(player,ModSounds.PULL_ITEM_FROM_WATER.get(),.24f,1.15f);
                }
            }
            if(s.phase==FishingPresentationPhase.CATCH){
                if(t>=.3&&!s.pulled){s.pulled=true;splash(s.origin,12);sound(player,ModSounds.PULL_ITEM_FROM_WATER.get(),.65f,1);}
                if(t>=s.catchTime()&&!s.caught){s.caught=true;sound(player,ModSounds.FISH_SLAP.get(),.28f,s.fish?1.05f:.8f);}
                if(s.catchVisible()&&Util.getMillis()-s.lastDrop>95){s.lastDrop=Util.getMillis();Vec3 at=catchPosition(s,actorTransform(player,1));mc.level.addParticle(ParticleTypes.FALLING_WATER,at.x,at.y-.15,at.z,0,-.04,0);}
                if(t>=s.hideTime()&&!s.stored){s.stored=true;sound(player,ModSounds.BACKPACK_IN.get(),.45f,1);if(player==mc.player)FishingCatchVisuals.finishHandPresentation();}
            }
        }
    }
    private static void splash(Vec3 p,int count){var level=Minecraft.getInstance().level;if(level==null)return;for(int i=0;i<count;i++){double angle=i*2.3999632297;level.addParticle(ParticleTypes.SPLASH,p.x+Math.cos(angle)*.11,p.y+.03,p.z+Math.sin(angle)*.11,Math.cos(angle)*.05,.035+(i%3)*.016,Math.sin(angle)*.05);}}
    private static void sound(AbstractClientPlayer player,SoundEvent sound,float volume,float pitch){var level=Minecraft.getInstance().level;if(level!=null)level.playLocalSound(player.getX(),player.getY()+1,player.getZ(),sound,SoundSource.PLAYERS,volume,pitch,false);}
}
