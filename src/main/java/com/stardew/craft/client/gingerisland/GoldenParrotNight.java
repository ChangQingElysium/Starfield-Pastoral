package com.stardew.craft.client.gingerisland;

import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.gingerisland.WillyRepairNight;
import com.stardew.craft.network.overnight.ClientOvernightHandler;
import com.stardew.craft.sound.ModSounds;
import java.util.Random;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** WorldChangeEvent 15. The flock crosses a fixed view of Morris and his fee. */
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class GoldenParrotNight {
    private static final ModelResourceLocation PURSE=new ModelResourceLocation(
            new ResourceLocation("stardewcraft:block/ginger_island/joja_coin_sack"), "standalone");
    private static final ModelResourceLocation LOUNGER = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:block/ginger_island/joja_pink_lounger"), "standalone");

    @EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            event.register(PURSE);
            event.register(LOUNGER);
        }
    }
    public static final Vec3 MORRIS=new Vec3(179.7,62,1803.4);
    private static final Bird[] flock=new Bird[20];
    private static int sounded=-1;

    private record Bird(Vec3 ground, int side, int approach, double span, double depth, int start) {
        Vec3 position(double age) {
            double u = com.stardew.craft.port.PortJava.clamp(age / approach, 0, 1);
            if (age <= approach) {
                double left = 1 - u;
                // A shallow approach from the clearing's flanks, flattening just above the sand.
                return ground.add(side * span * left, 4.8 * left * left + .16 * left,
                        -depth * left * left - .65 * left);
            }
            // As in GoldenParrotBounce the horizontal motion continues through the touch.
            double t = (age - approach) / 20;
            return ground.add(-side * span / (approach / 20.) * t,
                    t * (1.2 + .29 * t), .65 / (approach / 20.) * t - .34 * t * t);
        }
    }
    static {
        var random = new Random(778);
        for (int i = 0; i < flock.length; i++) {
            int side = random.nextBoolean() ? 1 : -1;
            // Keep the work strip clear of Morris, the bags and the fixed camera.
            Vec3 land = MORRIS.add(side * (2.0 + random.nextDouble() * 2.2), 0,
                    .25 + random.nextDouble() * 1.9);
            flock[i] = new Bird(land, side, 54 + random.nextInt(21),
                    4.2 + random.nextDouble() * 2, 2.6 + random.nextDouble() * 1.4, i * 5);
        }
    }
    private GoldenParrotNight() {}
    public static boolean playing() {
        var story=EventPlayer.get();
        return story.isRunning() && WillyRepairNight.GOLD_EVENT.equals(story.currentEvent().id());
    }

    @SubscribeEvent public static void sound(ClientTickEvent.Post e) {
        if (!playing()) { sounded=-1; return; }
        var level=Minecraft.getInstance().level;
        int tick=EventPlayer.get().presentationTick();
        if (level==null || tick==sounded) return;
        int previous=sounded;
        sounded=tick;
        for (Bird b:flock) {
            int impact=b.start+b.approach;
            if (crossed(previous,tick,b.start+10) || crossed(previous,tick,b.start+110)) {
                play(ModSounds.PARROT_FLAP.get(),b.position(Math.max(0,tick-b.start)),.65F);
            }
            if (crossed(previous,tick,impact)) {
                play(ModSounds.DIRTY_HIT.get(),b.ground,.62F);
            }
        }
        if (crossed(previous,tick,180)) play(ModSounds.PARROT_SQUAWK.get(),MORRIS,1);
    }
    private static boolean crossed(int last,int now,int cue) { return last<cue && now>=cue; }
    private static void play(SoundEvent sound,Vec3 at,float volume) {
        Minecraft.getInstance().level.playLocalSound(at.x,at.y,at.z,sound,SoundSource.NEUTRAL,volume,1,false);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !playing()) return;
        var mc=Minecraft.getInstance();
        var camera=e.getCamera().getPosition();
        double t=EventPlayer.get().presentationTick()+e.getPartialTick();
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x,-camera.y,-camera.z);
        pose.pushPose();
        pose.translate(MORRIS.x,MORRIS.y,MORRIS.z);
        pose.mulPose(Axis.YP.rotationDegrees(-23));
        pose.translate(-.5,0,-.5);
        var props = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(LOUNGER), ItemStack.EMPTY,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(MORRIS.add(0, .6, 0))),
                OverlayTexture.NO_OVERLAY, pose, props);
        pose.popPose();
        int bags=ClientOvernightHandler.goldenParrotBags();
        var moneyBag=mc.getModelManager().getModel(PURSE);
        for (int i=0;i<bags;i++) {
            pose.pushPose();
            Vec3 bag = MORRIS.add(-1.1 + (i % 3) * .65 + (i / 3 % 2) * .12, 0, 1.10 + (i / 3) * .57);
            pose.translate(bag.x, bag.y, bag.z);
            pose.mulPose(Axis.YP.rotationDegrees(162+(i*37)%56));
            pose.scale(.87f,.87f,.87f);
            pose.translate(-.5,0,-.5);
            mc.getItemRenderer().renderModelLists(moneyBag,ItemStack.EMPTY,LevelRenderer.getLightColor(mc.level, BlockPos.containing(bag)),OverlayTexture.NO_OVERLAY,
                    pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
            pose.popPose();
        }
        var actor=GoldenParrotView.bird;
        if (actor!=null) for (Bird bird:flock) {
            double age=t-bird.start;
            if (age<0 || age>bird.approach+85) continue;
            double sinceImpact=age-bird.approach;
            if (sinceImpact>=0 && sinceImpact<11) {
                var ground=mc.level.getBlockState(BlockPos.containing(bird.ground).below());
                for (int chip=0;chip<4;chip++) {
                    double angle=chip*1.57+bird.side, phase=sinceImpact/11;
                    pose.pushPose();
                    pose.translate(bird.ground.x+Math.cos(angle)*phase*.48,
                            bird.ground.y+.02+.22*4*phase*(1-phase),bird.ground.z+Math.sin(angle)*phase*.48);
                    pose.mulPose(Axis.ZP.rotation((float)(angle+phase*3)));
                    float size=(float)(.06*(1-phase));
                    pose.scale(size,size*.75f,size);
                    mc.getBlockRenderer().renderSingleBlock(ground,pose,buffers,LevelRenderer.getLightColor(mc.level, BlockPos.containing(bird.ground)),OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
            }
            var at=bird.position(age);
            var flight = ParrotFlight.along(bird.position(age - 1), at, bird.position(age + 1), bird.side * 90);
            double contact = Math.max(0, 1 - Math.abs(sinceImpact) / 4);
            float alpha = (float)com.stardew.craft.port.PortJava.clamp(Math.min(age / 6, (bird.approach + 85 - age) / 10), 0, 1);
            flight.draw(actor, pose, buffers, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)),
                    age / 20 + bird.start * .013, contact, alpha);
        }
        pose.popPose();
        buffers.endBatch();
    }
}
