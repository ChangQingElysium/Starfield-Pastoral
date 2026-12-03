package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.gingerisland.QiRoomFixtures;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class QiRoomFixtureRenderer implements BlockEntityRenderer<QiRoomFixtures.Display> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<QiRoomFixtures.Display> {
    private static final ModelResourceLocation LEAF = model("qi_walnut_door_leaf");
    private static final ModelResourceLocation GEM = model("qi_gem_shop_gem");
    private final WeakHashMap<QiRoomFixtures.Display, Swing> swings = new WeakHashMap<>();
    private record Swing(boolean open, double start, float from) {
        float angle(double now) { return Mth.lerp(Mth.clamp((float)(now - start) / 12, 0, 1), from, open ? 95 : 0); }
    }

    public QiRoomFixtureRenderer(BlockEntityRendererProvider.Context context) {}
    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft", "block/ginger_island/" + name), "standalone");
    }

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(LEAF); event.register(GEM); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.QI_ROOM_FIXTURE.get(), QiRoomFixtureRenderer::new);
    }
    @Override public AABB getRenderBoundingBox(QiRoomFixtures.Display display) {
        return new AABB(display.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 3, 0);
    }

    @Override public void render(QiRoomFixtures.Display display, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = display.getLevel();
        if (level == null) return;
        var state = display.getBlockState();
        boolean door = state.is(ModBlocks.QI_WALNUT_DOOR.get());
        double time = level.getGameTime() + (double)partial;
        pose.pushPose();
        var facing = state.getValue(door ? DoorBlock.FACING : MapDecorStaticBlock.FACING);
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees((door ? 0 : 180) - facing.toYRot()));
        pose.translate(-.5, 0, -.5);
        if (door) {
            boolean open = state.getValue(DoorBlock.OPEN);
            var swing = swings.computeIfAbsent(display, k -> new Swing(open, time, open ? 95 : 0));
            if (swing.open != open) {
                swing = new Swing(open, time, swing.angle(time));
                swings.put(display, swing);
            }
            if (state.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT) {
                pose.translate(1, 0, 0);
                pose.scale(-1, 1, 1);
            }
            pose.translate(1, 0, 2 / 16.0);
            pose.mulPose(Axis.YP.rotationDegrees(swing.angle(time)));
            pose.scale(1, 1, -1);
            pose.translate(-1, 0, -6 / 16.0);
        } else {
            var phase = (float)(time % 80) / 80;
            pose.translate(1, 3 + .6 / 16 * Math.sin(phase * 2 * Math.PI), 9 / 16.0);
            pose.mulPose(Axis.YP.rotationDegrees(360 * phase));
            pose.translate(-1, -3, -9 / 16.0);
        }
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), null,
                mc.getModelManager().getModel(door ? LEAF : GEM), 1, 1, 1, light, overlay);
        pose.popPose();
    }
}
