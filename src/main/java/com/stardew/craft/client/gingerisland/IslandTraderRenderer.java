package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.gingerisland.IslandTraderBlock.Merchant;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="stardewcraft", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class IslandTraderRenderer implements BlockEntityRenderer<Merchant> {
    private HutActors.Actor actor;
    private NativeNpcPose pose;

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.ISLAND_TRADER.get(),ctx -> new IslandTraderRenderer());
    }
    @Override public void render(Merchant merchant,float partial,PoseStack stack,MultiBufferSource buffers,int light,int overlay) {
        if (HutActors.trader==null || merchant.getLevel()==null) return;
        if (actor!=HutActors.trader) { actor=HutActors.trader; pose=new NativeNpcPose(actor.model()); }
        pose.reset();
        pose.apply("source_idle",(merchant.getLevel().getGameTime()+partial)/20.0);
        stack.pushPose();
        stack.translate(.5,.5,.75);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.scale(1f/16,1f/16,1f/16);
        HutActors.geometry.renderGeometry(stack,buffers,light,actor.model(),pose);
        stack.popPose();
    }
}
