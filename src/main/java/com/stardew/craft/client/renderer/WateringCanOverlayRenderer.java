package com.stardew.craft.client.renderer;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.tool.WateringCanItem;
import com.stardew.craft.block.utility.GardenPotBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public class WateringCanOverlayRenderer {

    private static final ResourceLocation RANGE_TEXTURE = new ResourceLocation(StardewCraft.MODID, "textures/gui/range_overlay.png");
    
    // 自定义渲染类型
    @SuppressWarnings("null")
    private static final RenderType OVERLAY_RENDER_TYPE = RenderType.create(
            "stardew_tool_overlay",
            DefaultVertexFormat.POSITION_TEX_COLOR, 
            VertexFormat.Mode.QUADS, 
            256,
            false,
            true, // sortOnUpload
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderType.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                    .setTextureState(new RenderType.TextureStateShard(RANGE_TEXTURE, false, false))
                    .setTransparencyState(new RenderType.TransparencyStateShard("translucent_transparency", () -> {
                        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
                    }, () -> {
                        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
                    }))
                    .setWriteMaskState(new RenderType.WriteMaskStateShard(true, false)) // 只写颜色，不写深度
                    .setCullState(new RenderType.CullStateShard(false))
                    .createCompositeState(false)
    );

    @SuppressWarnings("null")
    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;

        // 检查玩家是否正在使用喷壶
        if (!player.isUsingItem()) return;
        
        ItemStack stack = player.getUseItem();
        if (!(stack.getItem() instanceof WateringCanItem wateringCan)) return;

        // 汲水蓄力时不显示“洒水范围”预览
        if (WateringCanItem.isRefilling(stack)) return;

        // getUseDuration返回最大值 (72000)。
        // player.getUseItemRemainingTicks() 返回剩余倒计时。
        // ticksUsed = total - remaining
        int activeTicks = stack.getUseDuration() - player.getUseItemRemainingTicks();
        int chargeLevel = wateringCan.getChargeLevel(stack, activeTicks);

        // 不蓄力(0级/单格)时不显示预览；只有蓄力到1级及以上才显示
        if (chargeLevel == 0) return;

        // 获取作用范围
        BlockHitResult blockHit = WateringCanItem.wateringHit(mc.level, player);
        if (blockHit.getType() != HitResult.Type.BLOCK) return;
        List<BlockPos> positions = wateringCan.getAffectedBlocks(mc.level, blockHit.getBlockPos(), player, chargeLevel);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        
        Vec3 cameraPos = event.getCamera().getPosition();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        @SuppressWarnings("null")
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(OVERLAY_RENDER_TYPE);

        // 以“实际将要浇到的耕地”所在平面为准（对准作物时会修正到下方耕地）
        int baseY = positions.isEmpty() ? blockHit.getBlockPos().getY() : com.stardew.craft.port.PortJava.getFirst(positions).getY();

        for (BlockPos pos : positions) {
            if (pos.getY() == baseY) {
                renderTexturedOverlay(poseStack, consumer, mc.level, pos);
            }
        }
        
        poseStack.popPose();
        
        // 必须强制刷新 buffer，因为 bufferSource 可能延迟绘制，而我们的 PoseStack pop 了
        mc.renderBuffers().bufferSource().endBatch(OVERLAY_RENDER_TYPE);
    }

    @SuppressWarnings("null")
    private static void renderTexturedOverlay(
            PoseStack poseStack, VertexConsumer consumer, net.minecraft.world.level.Level level, BlockPos pos) {
        boolean gardenPot = level.getBlockState(pos).getBlock() instanceof GardenPotBlock;
        float inset = gardenPot ? 1.5F / 16.0F : 0.0F;
        float size = gardenPot ? 13.0F / 16.0F : 1.0F;
        float x = pos.getX() + inset;
        var fluid = level.getFluidState(pos);
        float surface = fluid.is(net.minecraft.tags.FluidTags.LAVA) ? fluid.getHeight(level, pos)
                : gardenPot ? 11.0F / 16.0F : 1.0F;
        float y = pos.getY() + surface + 0.01F;
        float z = pos.getZ() + inset;
        
        // 简单的平铺贴图
        // 假设贴图是完整的 1x1 覆盖
        float minU = 0.0f;
        float maxU = 1.0f;
        float minV = 0.0f;
        float maxV = 1.0f;
        
        // 颜色设置为白色，不透明度在这控制 (或者贴图自带alpha)
        int r = 255;
        int g = 255;
        int b = 255;
        int a = 180; // 稍微透明一点，防止太亮

        // 绘制一个面 (两个三角形)
        PoseStack.Pose last = poseStack.last();
        
        PortVertex.of(consumer).addVertex(last, x, y, z).setUv(minU, minV).setColor(r, g, b, a).endVertex();
        PortVertex.of(consumer).addVertex(last, x, y, z + size).setUv(minU, maxV).setColor(r, g, b, a).endVertex();
        PortVertex.of(consumer).addVertex(last, x + size, y, z + size).setUv(maxU, maxV).setColor(r, g, b, a).endVertex();
        PortVertex.of(consumer).addVertex(last, x + size, y, z).setUv(maxU, minV).setColor(r, g, b, a).endVertex();
    }
}
