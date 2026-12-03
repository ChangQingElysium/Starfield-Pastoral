package com.stardew.craft.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.FrogTerrariumBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.sound.ModSounds;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TerrariumFrogsRenderer implements BlockEntityRenderer<FrogTerrariumBlock.Residents> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<FrogTerrariumBlock.Residents> {
    private static final ModelResourceLocation FROG = new ModelResourceLocation(new ResourceLocation(
            "stardewcraft", "block/farmhouse/sebastian_frog_terrarium/resident"), "standalone");
    private final WeakHashMap<FrogTerrariumBlock.Residents, Motion[]> residents = new WeakHashMap<>();

    public TerrariumFrogsRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(FROG); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.TERRARIUM_RESIDENTS.get(), TerrariumFrogsRenderer::new);
    }

    @Override public AABB getRenderBoundingBox(FrogTerrariumBlock.Residents tank) {
        return new AABB(tank.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }

    @Override public void render(FrogTerrariumBlock.Residents tank, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = tank.getLevel();
        if (level == null) return;
        var state = tank.getBlockState();
        int mask = state.getValue(FrogTerrariumBlock.DISPLAY) - FrogTerrariumBlock.EMPTY;
        if (mask <= 0) return;
        var motions = residents.computeIfAbsent(tank, key -> new Motion[]{new Motion(), new Motion()});
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(FrogTerrariumBlock.FACING).toYRot()));
        pose.translate(-.5, 0, -.5);
        for (int i = 0; i < motions.length; i++) {
            if ((mask & 1 << i) == 0) continue;
            var motion = motions[i];
            long tick = level.getGameTime();
            if (motion.advance(tick, level.random))
                level.playLocalSound(tank.getBlockPos(), ModSounds.CROAK.get(), SoundSource.AMBIENT, .38f, 1, false);
            float phase = Mth.clamp((tick - motion.start + partial) / motion.duration, 0, 1);
            double arc = 4 * phase * (1 - phase);
            double across = motion.hop ? (motion.right ? phase : 1-phase) : (motion.right ? 1 : 0);
            pose.pushPose();
            // The green frog sits on the moss. The olive one rests on the flat crown of the cork log.
            pose.translate(((i == 0 ? 0 : -11) + across * 2) / 16.0,
                    ((i == 0 ? 0 : 9) + (motion.hop ? arc * 3 : 0)) / 16.0, 0);
            pose.translate(5.5 / 16, 7.0 / 16, 6.0 / 16);
            if (motion.right) pose.mulPose(Axis.YP.rotationDegrees(180));
            if (!motion.hop) pose.scale(1, (float)(1 + .09 * arc), 1);
            pose.translate(-5.5 / 16, -7.0 / 16, -6.0 / 16);
            draw(pose, buffers, light, overlay, i == 1);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean olive) {
        var client = Minecraft.getInstance();
        client.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), null,
                client.getModelManager().getModel(FROG), 1, olive ? .83f : 1, olive ? .47f : 1, light, overlay);
    }

    public static boolean carrying(String animation) {
        return "frog_lift".equals(animation) || "frog_cradle".equals(animation);
    }

    public static void carried(PoseStack stack, MultiBufferSource buffers, int light,
                               com.stardew.craft.client.npcnative.NativeNpcPose pose, float yaw, float ground) {
        var left = pose.boneMatrix("forearm_left").transformPosition(new org.joml.Vector3f(4.5f, 12.2f, -.55f));
        var right = pose.boneMatrix("forearm_right").transformPosition(new org.joml.Vector3f(-4.5f, 12.2f, -.55f));
        var palms = left.lerp(right, .5f);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palms.x / 16, (palms.y + ground + 1.15) / 16, palms.z / 16);
        sceneFrog(stack, buffers, light, false);
        stack.popPose();
    }

    private static void sceneFrog(PoseStack stack, MultiBufferSource buffers, int light, boolean jumping) {
        stack.scale(.82f, jumping ? .88f : .82f, jumping ? .87f : .82f);
        stack.translate(-5.5 / 16, -7.0 / 16, -6.0 / 16);
        draw(stack, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, false);
    }

    @EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
    public static final class Scene {
        @SubscribeEvent public static void render(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
            if (!(event.getEntity() instanceof net.minecraft.world.entity.animal.frog.Frog frog)) return;
            var scene = com.stardew.craft.cutscene.runtime.EventPlayer.get();
            if (scene.getActor("rescued_frog") != frog) return;
            event.setCanceled(true);
            if (scene.getActor("sebastian") instanceof com.stardew.craft.cutscene.runtime.EventActorEntity keeper
                    && carrying(keeper.getCustomAnimationName())) return;
            var stack = event.getPoseStack();
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(180 - frog.getYRot()));
            sceneFrog(stack, event.getMultiBufferSource(), event.getPackedLight(),
                    frog.getPose() == net.minecraft.world.entity.Pose.LONG_JUMPING);
            stack.popPose();
        }
    }

    private static final class Motion {
        private long start, next;
        private int duration = 1;
        private boolean hop, right;

        boolean advance(long tick, RandomSource random) {
            if (tick < next) return false;
            boolean croak = false;
            if (next != 0) {
                start = tick;
                hop = random.nextFloat() >= .4f;
                if (hop) right = !right;
                duration = hop ? 10 : 18;
                croak = hop && random.nextFloat() < .03f;
            }
            // The original rolls a 0.003 chance per 60 Hz frame while the frog is resting.
            next = tick + duration + 1 + (long)(Math.log1p(-random.nextDouble()) / (3 * Math.log1p(-.003)));
            return croak;
        }
    }
}
