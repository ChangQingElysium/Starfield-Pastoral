package com.stardew.craft.client.animal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.nativebb.*;
import com.stardew.craft.horse.StableHorseVisual;
import com.stardew.craft.item.ModItems;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class StableHorseRenderer extends EntityRenderer<Horse> {
    private static final ResourceLocation MODEL = asset("geo", ".geo.json");
    private static final ResourceLocation ANIM = asset("animations", ".animation.json");
    private static final ResourceLocation TEXTURE = asset("textures", ".png");
    private static final Map<Horse, State> STATES = new WeakHashMap<>();
    private static StableHorseRenderer renderer;

    private static ResourceLocation asset(String folder, String extension) {
        return new ResourceLocation("stardewcraft", folder + "/entity/animal/stable_horse" + extension);
    }

    private StableHorseRenderer(EntityRendererProvider.Context context) { super(context); }

    @EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
            renderer = new StableHorseRenderer(event.getContext());
            STATES.clear();
        }
    }

    private static boolean custom(Horse horse) {
        return ((StableHorseVisual)horse).stardewcraft$horsePose() >= 0;
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Horse horse && horse.level().isClientSide && custom(horse))
            STATES.computeIfAbsent(horse, ignored -> new State()).motion.tick(horse);
    }

    @SubscribeEvent public static void draw(RenderLivingEvent.Pre<?, ?> event) {
        if (renderer == null || !(event.getEntity() instanceof Horse horse) || !custom(horse)) return;
        event.setCanceled(true);
        renderer.render(horse, horse.getYRot(), event.getPartialTick(), event.getPoseStack(),
                event.getMultiBufferSource(), event.getPackedLight());
    }

    private static final class State {
        final StableHorseMotion motion = new StableHorseMotion();
        BlockbenchPlayback playback;
        BlockbenchFrame frame;
        double last = Double.NaN;
    }

    private static BlockbenchFrame frame(Horse horse, float partial) {
        var state = STATES.computeIfAbsent(horse, ignored -> new State());
        var model = BlockbenchAssets.get(MODEL, ANIM);
        double now = (horse.tickCount + (double)partial) / 20;
        if (state.playback == null || state.playback.model() != model) {
            state.playback = new BlockbenchPlayback(model);
            state.last = Double.NaN;
        }
        if (state.last != now) {
            state.frame = new BlockbenchFrame(model, state.playback.sample(state.motion.sample(partial), now, 3));
            state.last = now;
        }
        return state.frame;
    }

    private static float yaw(Horse horse, float partial) {
        return 180 - Mth.rotLerp(partial, horse.yBodyRotO, horse.yBodyRot);
    }

    /** Visual translation only. Collision, dismount and the player's camera remain vanilla. */
    public static Vec3 riderOffset(AbstractClientPlayer player, float partial) {
        if (!(player.getVehicle() instanceof Horse horse) || !custom(horse)) return null;
        var frame = frame(horse, partial);
        var seat = frame.model().bones().stream().filter(b -> b.name().equals("seat_anchor")).findFirst().orElseThrow();
        var p = frame.pose().boneMatrix("seat_anchor").transformPosition(new Vector3f(seat.origin()));
        p.mul(StableHorseMotion.SCALE * horse.getScale() / 16).rotateY(yaw(horse, partial) * Mth.DEG_TO_RAD);
        return horse.getPosition(partial).subtract(player.getPosition(partial))
                .add(p.x, p.y - .70 * player.getScale(), p.z);
    }

    @Override public ResourceLocation getTextureLocation(Horse horse) { return TEXTURE; }

    @Override public void render(Horse horse, float rotation, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        if (!horse.isInvisible()) {
            var frame = frame(horse, partial);
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(yaw(horse, partial)));
            float scale = StableHorseMotion.SCALE * horse.getScale() / 16;
            stack.scale(scale, scale, scale);
            var type = RenderType.entityCutoutNoCull(TEXTURE);
            frame.render(stack, buffers, new BlockbenchFrame.Material() {
                public RenderType type(int bone) { return type; }
                public int light(int bone) { return light; }
            }, OverlayTexture.NO_OVERLAY, 0xffffffff);
            if (((StableHorseVisual)horse).stardewcraft$horsePose() > 0 && frame.attach(stack, "lead")) {
                stack.translate(.06, -.055, -.11);
                stack.mulPose(Axis.YP.rotationDegrees(45));
                stack.mulPose(Axis.ZP.rotationDegrees(-35));
                stack.scale(.42f, .42f, .42f);
                Minecraft.getInstance().getItemRenderer().renderStatic(ModItems.CARROT.get().getDefaultInstance(),
                        ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, stack, buffers, horse.level(), horse.getId());
            }
            stack.popPose();
        }
        super.render(horse, rotation, partial, stack, buffers, light);
    }
}
