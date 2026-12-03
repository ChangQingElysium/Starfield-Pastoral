package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.gingerisland.EastTentParcel;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@EventBusSubscriber(modid="stardewcraft", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class EastParcelRenderer implements BlockEntityRenderer<EastTentParcel.Parcel> {
    private static final ModelResourceLocation BODY = model("ginger_island/east_tent_parcel_body"), LID = model("ginger_island/east_tent_parcel_lid");
    private static final ModelResourceLocation BOOK_BODY = model("guild/guild_book_parcel_body"), BOOK_LID = model("guild/guild_book_parcel_lid");
    // Giftbox row 2 lifts the lid clear, then collapses the open box into the floor.
    private static final float[] BOOK_HEIGHT = {1, .94F, 1, 1, 1, 1, 1, .86F, .63F, .35F, 0};
    private static final float[] LID_LIFT = {0, 0, 0, 2, 4, 5, 6, 6, 6, 6, 6};
    // Original Giftbox row 4, sampled at 80 ms per frame. Last frame is empty.
    private static final float[] HEIGHT = {1, .91F, 1, 1.04F, 1, 1, 1, .95F, .76F, .50F, 0};
    private static final float[] ANGLE = {0, 0, 0, 28, 72, 90, 105, 110, 110, 110, 110};
    private final WeakHashMap<EastTentParcel.Parcel, Long> seen = new WeakHashMap<>();
    public EastParcelRenderer(BlockEntityRendererProvider.Context context) {}
    private static ModelResourceLocation model(String part) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft","block/"+part), "standalone");
    }
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) { e.register(BODY); e.register(LID); e.register(BOOK_BODY); e.register(BOOK_LID); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ModBlockEntities.EAST_TENT_PARCEL.get(), EastParcelRenderer::new);
    }
    @Override public void render(EastTentParcel.Parcel box, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (box.getLevel() == null) return;
        float frame = 0;
        boolean book = box.getBlockState().is(com.stardew.craft.block.ModBlocks.GUILD_BOOK_PARCEL.get());
        if (ClientPlayerDataCache.hasMailFlag(book ? EastTentParcel.BOOK_RECEIPT : EastTentParcel.RECEIPT)) {
            Long start = seen.get(box);
            if (start == null) return;
            long now = box.getLevel().getGameTime();
            if (start < 0) { start = now; seen.put(box, start); }
            frame = (now - start + partial) / 1.6F;
            if (frame >= 10 || frame < 0) return;
        } else seen.put(box, -1L);
        int i = (int) frame;
        float[] heights = book ? BOOK_HEIGHT : HEIGHT;
        float h = Mth.lerp(frame-i, heights[i], heights[i+1]);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.scale(1, h, 1);
        pose.translate(-.5, 0, -.5);
        draw(book ? BOOK_BODY : BODY, pose, buffers, light, overlay);
        if (book) {
            if (frame < 6) {
                pose.translate(0, Mth.lerp(frame-i, LID_LIFT[i], LID_LIFT[i+1]) / 16.0, 0);
                float tip = Mth.clamp((frame - 3) / 3, 0F, 1F);
                pose.translate(.5, 10 / 16.0, 15 / 16.0);
                pose.mulPose(Axis.XP.rotationDegrees(tip * 90F));
                pose.translate(-.5, -10 / 16.0, -15 / 16.0);
                draw(BOOK_LID, pose, buffers, light, overlay);
            }
            pose.popPose();
            return;
        }
        pose.translate(.5, 11/16.0, 15/16.0);
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(frame-i, ANGLE[i], ANGLE[i+1])));
        pose.translate(-.5, -11/16.0, -15/16.0);
        draw(LID, pose, buffers, light, overlay);
        pose.popPose();
    }
    private static void draw(ModelResourceLocation key, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)),
                null, mc.getModelManager().getModel(key), 1, 1, 1, light, overlay);
    }
}
