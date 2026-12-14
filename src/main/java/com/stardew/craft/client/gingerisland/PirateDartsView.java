package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.gingerisland.PirateDarts;
import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import com.stardew.craft.client.sound.LoopingVariablePitchSoundInstance;
import com.stardew.craft.gingerisland.PirateDarts.Phase;
import net.minecraft.sounds.SoundEvent;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class PirateDartsView {
    private static final ModelResourceLocation DART=new ModelResourceLocation(
            new ResourceLocation("stardewcraft","block/ginger_island/pirate_dart"), "standalone");
    private static final ResourceLocation RING=new ResourceLocation("stardewcraft","textures/gui/pirate_darts_ring.png");
    /** Translation of the island copy the local player is playing on (zero outside the instance dimension). */
    private static Vec3 shift() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return Vec3.ZERO;
        return Vec3.atLowerCornerOf(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(mc.level, mc.player.blockPosition()));
    }
    /** The board centre of the local player's island copy. */
    public static Vec3 center() { return PirateDarts.CENTER.add(shift()); }
    /** The shared sighting eye of the local player's island copy. */
    public static Vec3 throwEye() { return PirateDarts.THROW_EYE.add(shift()); }
    private static AABB boardView() {
        var center = center();
        return new AABB(center.add(-1, -1, 0), center.add(1, 1, 0)).minmax(AABB.ofSize(throwEye(), .2, .2, .2));
    }
    private static PirateDarts.State state;
    private static ClientLevel world;
    private static boolean pressed;
    private static double releaseTime;
    private static Vec3 launchHand, launchDirection;
    private static long startedTick;
    private static LoopingVariablePitchSoundInstance chargeSound;
    private static boolean castPlayed;
    private PirateDartsView() {}
    public static void showPrize(UUID ticket, List<Component> lines) {
        Minecraft.getInstance().setScreen(new StardewObjectDialogueScreen(lines)
                .withAfterClose(() -> PacketDistributor.sendToServer(new PirateDarts.PrizeRead(ticket))));
    }
    @EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(DART); }
    }
    public static void sync(PirateDarts.State next) {
        var previous = state;
        world = Minecraft.getInstance().level;
        state = next.phase() == Phase.CLOSED ? null : next;
        if (next.charge() < 0) stopChargeSound();
        if (state == null || world == null) {
            if (world != null && next.phase() == Phase.CLOSED) cue(ModSounds.BIG_DESELECT.get());
            pressed = false;
            world = null;
            return;
        }
        if (previous == null || !previous.nonce().equals(next.nonce())) startedTick = world.getGameTime();
        if (next.resultThrows() > 0 && (previous == null || previous.resultThrows() == 0)) {
            var cue = next.points() == 0 ? ModSounds.YOBA : ModSounds.SLIMEDEAD;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(cue.get(), 1));
        }
        if (next.phase() == Phase.FLIGHT) {
            var mc = Minecraft.getInstance();
            float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
            releaseTime = (double) world.getGameTime() + partial;
            var forward = mc.player.getViewVector(partial);
            var right = forward.cross(new Vec3(0, 1, 0)).normalize();
            var up = right.cross(forward);
            launchHand = handPosition(throwEye(), forward, right, up);
            launchDirection = heldDirection(forward, right, up);
            castPlayed = false;
            cue(ModSounds.FISH_HIT.get());
        } else if (next.phase() == Phase.SHOW_HIT) {
            playCast();
            cue(ModSounds.COWBOY_GUNSHOT.get());
            var offset = next.mark().subtract(center()).scale(PirateDarts.PIXELS_PER_BLOCK);
            double radius = Math.hypot(offset.x, offset.y);
            if (next.hitRemaining() == 0) cue(ModSounds.FISH_ESCAPE.get());
            else if (radius < 12 || radius >= 79 || radius >= 46 && radius < 55) cue(ModSounds.PARROT_SQUAWK.get());
        } else if (previous != null && previous.phase() == Phase.COUNT && next.points() < previous.points()) {
            cue(ModSounds.MONEY_DIAL.get());
            if (next.phase() == Phase.BUST) cue(ModSounds.FISH_ESCAPE.get());
        }
    }
    private static void cue(SoundEvent sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1));
    }
    private static void playCast() {
        if (!castPlayed) {
            cue(ModSounds.CAST.get());
            castPlayed = true;
        }
    }
    private static void stopChargeSound() {
        if (chargeSound == null) return;
        chargeSound.stopNow();
        Minecraft.getInstance().getSoundManager().stop(chargeSound);
        chargeSound = null;
    }
    private static void updateChargeSound() {
        if (state.charge() < 0) return;
        double charge = PirateDarts.chargeTime(world.getGameTime() - state.charge());
        float pitch = (float) Math.pow(2, 1 - 2 * charge);
        if (chargeSound == null) {
            chargeSound = new LoopingVariablePitchSoundInstance(ModSounds.SIN_WAVE.get(), .6F, pitch);
            Minecraft.getInstance().getSoundManager().play(chargeSound);
        } else {
            chargeSound.setPitch(pitch);
        }
    }
    private static boolean playing() {
        return state!=null && world!=null && world==Minecraft.getInstance().level;
    }
    public static boolean usesBoardCamera(Entity observer) {
        return playing() && observer == Minecraft.getInstance().player;
    }
    static boolean obscuresBoard(Entity entity) {
        return playing() && boardView().intersects(entity.getBoundingBox());
    }
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void clearSightline(RenderPlayerEvent.Pre event) {
        if (obscuresBoard(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void consume(InputEvent.InteractionKeyMappingTriggered e) {
        if(playing() && (e.isAttack() || e.isUseItem())) { e.setCanceled(true); e.setSwingHand(false); }
    }
    @SubscribeEvent public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(!playing()) { stopChargeSound(); state=null; world=null; pressed=false; return; }
        if(mc.screen!=null || mc.player==null || mc.options.keyShift.isDown()) {
            PacketDistributor.sendToServer(new PirateDarts.Input(state.nonce(),2));
            stopChargeSound(); state=null; pressed=false; return;
        }
        updateChargeSound();
        if (state.phase() == Phase.FLIGHT && world.getGameTime() - releaseTime >= 5) playCast();
        boolean down=mc.options.keyUse.isDown() || mc.options.keyAttack.isDown();
        if (state.resultThrows() > 0) {
            if (down && !pressed) PacketDistributor.sendToServer(new PirateDarts.Input(state.nonce(), 3));
            pressed = down;
            return;
        }
        if(down!=pressed) PacketDistributor.sendToServer(new PirateDarts.Input(state.nonce(),down?0:1));
        pressed=down;
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) {
        if (playing()) event.setCanceled(true);
    }

    @SubscribeEvent public static void outline(RenderHighlightEvent.Block event) {
        if (playing()) event.setCanceled(true);
    }

    @SubscribeEvent public static void fieldOfView(ViewportEvent.ComputeFov event) {
        if (!playing() || !event.usedConfiguredFov()) return;
        var window = Minecraft.getInstance().getWindow();
        double aspect = (double) window.getWidth() / Math.max(1, window.getHeight());
        double target = Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(23)) / Math.min(1, aspect)));
        double blend = com.stardew.craft.port.PortJava.clamp((world.getGameTime() - startedTick + event.getPartialTick()) / 8.0, 0, 1);
        event.setFOV(event.getFOV() + (target - event.getFOV()) * blend);
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Pre e) {
        if(!playing()) return;
        e.setCanceled(true);
        var mc=Minecraft.getInstance(); var g=e.getGuiGraphics();
        if (state.resultThrows() > 0) {
            drawResult(g);
            return;
        }
        boolean bust = state.phase() == Phase.BUST;
        var score = bust ? StardewFonts.title(Component.translatable("ginger.cove.darts_bust"))
                : StardewFonts.bannerTitle(Component.translatable(state.points() == 1
                ? "ginger.cove.darts_pointtogo" : "ginger.cove.darts_pointstogo", state.points()));
        Component controls = Component.translatable("ginger.cove.darts_controls", state.remaining(),
                mc.options.keyUse.getTranslatedKeyMessage(), mc.options.keyShift.getTranslatedKeyMessage());
        float scale = Math.min(3F / StardewGuiViewport.renderScale(),
                (g.guiWidth() - 12F) / Math.max(1, Math.max(mc.font.width(controls), mc.font.width(score) + 24)));
        int center = Math.round(g.guiWidth() / (2 * scale));
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        int scoreWidth = mc.font.width(score);
        int scoreX = center - scoreWidth / 2;
        int scoreY = 5;
        if (bust || state.phase() == Phase.COUNT && state.hitRemaining() < hitPoints()) {
            // A single screen-pixel tremble keyed to the tick, stable across renders.
            scoreX += (int)(world.getGameTime() % 3) - 1;
            scoreY += (int)(world.getGameTime() / 2 % 3) - 1;
        }
        CommonGuiTextures.drawScrollBanner(g, scoreX, scoreY, scoreWidth, 1);
        g.drawString(mc.font, score, scoreX, scoreY + 3, bust ? 0xFFD92719 : 0xFFFFFFFF, false);
        if (state.phase() == Phase.SHOW_HIT || state.phase() == Phase.COUNT) {
            var label = state.phase() == Phase.COUNT ? Component.literal(Integer.toString(state.hitRemaining())) : hitLabel();
            drawBlueScroll(g, StardewFonts.title(label), center, scoreY + 22);
        }
        g.drawCenteredString(mc.font, controls, center, Math.round(g.guiHeight() / scale) - 15, 0xfff2d9);
        g.pose().popPose();
    }
    private static int hitPoints() {
        var offset = state.mark().subtract(center()).scale(PirateDarts.PIXELS_PER_BLOCK);
        return PirateDarts.score(offset.x, offset.y);
    }
    private static Component hitLabel() {
        var offset = state.mark().subtract(center()).scale(PirateDarts.PIXELS_PER_BLOCK);
        double radius = Math.hypot(offset.x, offset.y);
        int hit = state.hitRemaining();
        if (radius < 5) return Component.translatable("ginger.cove.darts_bullseye");
        if (radius < 12) return Component.translatable("ginger.cove.darts_bull");
        if (hit == 0) return Component.translatable("ginger.cove.darts_miss");
        if (radius >= 79) return Component.literal(hit / 2 + " × 2");
        if (radius >= 46 && radius < 55) return Component.literal(hit / 3 + " × 3");
        return Component.literal(Integer.toString(hit));
    }
    private static void drawResult(GuiGraphics g) {
        var font = Minecraft.getInstance().font;
        boolean won = state.points() == 0;
        var title = StardewFonts.bannerTitle(Component.translatable(
                won ? "stardewcraft.casino.calico_jack.win" : "stardewcraft.casino.calico_jack.lose"));
        var detail = StardewFonts.title(Component.translatable(state.resultThrows() <= 6
                ? "ginger.cove.darts_perfect" : "ginger.cove.darts_throws", state.resultThrows()));
        int titleWidth = font.width(title);
        int detailWidth = font.width(detail);
        int widest = Math.max(titleWidth + 24, won ? detailWidth + 7 : 0);
        float scale = Math.min(4F / StardewGuiViewport.renderScale(),
                Math.min(g.guiHeight() / 60F, (g.guiWidth() - 4F) / widest));
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xBF000000);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() * .5F, g.guiHeight() * .5F, 0);
        g.pose().scale(scale, scale, 1);
        // Source text anchors are 16 board pixels above and below center on the 320-pixel board.
        int offset = Math.max(11, Math.round(Math.min(g.guiWidth(), g.guiHeight()) / (20 * scale)));
        int titleY = (won ? -offset : 0) - 9;
        CommonGuiTextures.drawScrollBanner(g, -titleWidth / 2, titleY, titleWidth, 1);
        g.drawString(font, title, -titleWidth / 2, titleY + 3, 0xFFFFFFFF, false);
        if (won) drawBlueScroll(g, detail, 0, offset - 8);
        g.pose().popPose();
    }

    private static void drawBlueScroll(GuiGraphics g, Component text, int center, int y) {
        var font = Minecraft.getInstance().font;
        int width = font.width(text);
        int x = center - width / 2;
        // SpriteText scroll type 2 uses a narrow end cap and a stretched center.
        g.blit(StardewGuiUtil.CURSORS, x - 3, y, 327, 281, 3, 17, StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT);
        g.blit(StardewGuiUtil.CURSORS, x, y, width + 1, 17, 330, 281, 1, 17,
                StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT);
        g.blit(StardewGuiUtil.CURSORS, x + width + 1, y, 333, 281, 3, 17, StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT);
        g.drawString(font, text, x, y + 3, 0xFF87CEEB, false);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !playing() || state.resultThrows() > 0) return;
        var mc=Minecraft.getInstance();
        var camera=e.getCamera().getPosition(); var stack=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        float partial = e.getPartialTick();
        double now = (double) world.getGameTime() + partial;
        double age = now - releaseTime;
        boolean throwing=state.phase() != Phase.AIM;
        Vec3 target=state.charge()>=0 || throwing ? state.mark() : PirateDarts.aim(camera,
                mc.player.getViewVector(partial),now,center().z);
        if(target==null) return;
        Vec3 forward = mc.player.getViewVector(partial);
        Vec3 right = forward.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(forward);
        Vec3 hand = throwing && launchHand != null ? launchHand : handPosition(camera, forward, right, up);
        if(!throwing) {
            double radius=state.charge()<0?32./112:PirateDarts.spread(Math.max(0,now-state.charge()));
            ring(stack,buffers,target.subtract(camera),Math.max(.012,radius));
        }
        double t=throwing?com.stardew.craft.port.PortJava.clamp((age-5)/15,0,1):0;
        Vec3 tip=hand.lerp(target,t).add(0,.38*4*t*(1-t),throwing?.012:0);
        Vec3 travel=target.subtract(hand).add(0,.38*4*(1-2*t),0).normalize();
        Vec3 held = throwing && launchDirection != null ? launchDirection : heldDirection(forward, right, up);
        travel = held.lerp(travel, Math.min(1, t * 3)).normalize();
        stack.pushPose();
        stack.translate(tip.x-camera.x,tip.y-camera.y,tip.z-camera.z);
        stack.mulPose(Axis.YP.rotation((float)Math.atan2(-travel.x,-travel.z)));
        stack.mulPose(Axis.XP.rotation((float)Math.asin(travel.y)));
        stack.scale(.35f,.35f,.35f);
        stack.translate(-.5,-7.75/16,0);
        mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(DART),ItemStack.EMPTY,
                LevelRenderer.getLightColor(world,BlockPos.containing(tip)),OverlayTexture.NO_OVERLAY,stack,
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
        stack.popPose();
        buffers.endBatch(RenderType.entityTranslucent(RING));
    }
    private static Vec3 handPosition(Vec3 eye, Vec3 forward, Vec3 right, Vec3 up) {
        return eye.add(forward).add(right.scale(.13)).subtract(up.scale(.12));
    }

    private static Vec3 heldDirection(Vec3 forward, Vec3 right, Vec3 up) {
        return forward.scale(.6).subtract(right.scale(.7)).add(up.scale(.32)).normalize();
    }

    private static void ring(PoseStack stack,MultiBufferSource buffers,Vec3 pos,double radius) {
        stack.pushPose();
        stack.translate(pos.x,pos.y,pos.z+.016);
        var vertices=buffers.getBuffer(RenderType.entityTranslucent(RING));
        var matrix=stack.last().pose();
        float r=(float)radius;
        for(int i=0;i<4;i++) {
            boolean right=i==1 || i==2, top=i>=2;
            PortVertex.of(vertices).addVertex(matrix,right?r:-r,top?r:-r,0).setColor(255,255,255,114).setUv(right?1:0,top?0:1)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1).endVertex();
        }
        stack.popPose();
    }
}
