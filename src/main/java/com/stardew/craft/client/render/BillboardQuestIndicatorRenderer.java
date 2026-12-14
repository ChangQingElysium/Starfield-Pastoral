package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.stardew.craft.client.font.StardewFonts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.quest.network.ClientQuestData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/** Town.draw checks the first visit and the available daily request independently. */
public final class BillboardQuestIndicatorRenderer {

    /** 最远渲染距离（世界格）。 */
    private static final double RENDER_RANGE = 16.0;
    private static final double RENDER_RANGE_SQ = RENDER_RANGE * RENDER_RANGE;

    /** "!" 的黄色 — 接近 SDV mouseCursors 上的那一抹橙黄。 */
    private static final int EXCLAM_R = 0xFF;
    private static final int EXCLAM_G = 0xE6;
    private static final int EXCLAM_B = 0x55;

    /** "?" 的灰白（首次提示）。 */
    private static final int QUESTION_R = 0xE0;
    private static final int QUESTION_G = 0xE0;
    private static final int QUESTION_B = 0xE0;

    private BillboardQuestIndicatorRenderer() {}

    // ======================== 主入口 ========================

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;

        // 判断是否需要画 "!"（有未接每日任务）和 "?"（首次未查看）
        boolean showExclam = ClientQuestData.hasUnclaimedDailyQuest();
        boolean showQuestion = !ClientPlayerDataCache.hasMailFlag("checkedBulletinOnce");

        if (!showExclam && !showQuestion) return;

        List<Marker> markers = findNearbyMarkers(player, showQuestion, showExclam);
        if (markers.isEmpty()) return;

        PoseStack ps = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();

        long nowMs = System.currentTimeMillis();
        // 正弦漂浮：4 像素 * sin(ms/250) / 16 = ~0.25 格，周期 ~1.57s（SDV 同节奏）
        float yOffset = 0.25F * (float) Math.sin(nowMs / 250.0);
        // 顶点时多大一点（SDV: scale = 4 + max(0, 0.25 - yOffset/16)）
        float scalePulse = 1.0F + Math.max(0.0F, (0.25F - yOffset) * 0.25F);

        for (Marker marker : markers) {
            double bx = marker.pos.getX() + 0.5;
            double by = marker.pos.getY() + 1.3 + yOffset;
            double bz = marker.pos.getZ() + 0.5;

            ps.pushPose();
            ps.translate(bx - cam.x, by - cam.y, bz - cam.z);
            // Billboard：始终朝摄像机
            ps.mulPose(PortCamera.rotation(event.getCamera()));
            // 缩放到世界大小（和 DamageNumberClient 同手法：scale 负 Y 翻转字形）
            float baseScale = 0.025F * scalePulse;
            ps.scale(baseScale, -baseScale, baseScale);

            if (!marker.calendar) {
                drawGlyph(StardewFonts.spriteTextColored(), ps, buf, "!", EXCLAM_R, EXCLAM_G, EXCLAM_B);
            } else {
                drawGlyph(StardewFonts.spriteTextColored(), ps, buf, "?", QUESTION_R, QUESTION_G, QUESTION_B);
            }

            ps.popPose();
        }

        buf.endBatch();
    }

    // ======================== Helpers ========================

    private record Marker(BlockPos pos, boolean calendar) {}

    private static List<Marker> findNearbyMarkers(Player player, boolean showQuestion, boolean showExclam) {
        Level level = player.level();
        BlockPos pcenter = player.blockPosition();
        int r = (int) RENDER_RANGE;
        List<Marker> markers = new ArrayList<>();
        // Most nearby sections contain no board at all. Check their palettes first;
        // only inspect cells in sections which can actually contain this block.
        int minX=pcenter.getX()-r, maxX=pcenter.getX()+r;
        int minY=Math.max(level.getMinBuildHeight(),pcenter.getY()-4);
        int maxY=Math.min(level.getMaxBuildHeight()-1,pcenter.getY()+4);
        int minZ=pcenter.getZ()-r, maxZ=pcenter.getZ()+r;
        for (int cx=minX>>4;cx<=maxX>>4;cx++) {
            for (int cz=minZ>>4;cz<=maxZ>>4;cz++) {
                var chunk=level.getChunkSource().getChunk(cx,cz,
                        net.minecraft.world.level.chunk.ChunkStatus.FULL,false);
                if (chunk==null) continue;
                for (int sy=minY>>4;sy<=maxY>>4;sy++) {
                    var section=chunk.getSection(level.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(ModBlocks.BULLETIN_BOARD.get()))) continue;
                    for (int y=Math.max(minY,sy<<4);y<=Math.min(maxY,(sy<<4)+15);y++) {
                        for (int x=Math.max(minX,cx<<4);x<=Math.min(maxX,(cx<<4)+15);x++) {
                            for (int z=Math.max(minZ,cz<<4);z<=Math.min(maxZ,(cz<<4)+15);z++) {
                                var state = section.getBlockState(x & 15, y & 15, z & 15);
                                if (!state.is(ModBlocks.BULLETIN_BOARD.get())) continue;
                                boolean calendar = state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN;
                                if (calendar ? !showQuestion : !showExclam) continue;
                                if (player.distanceToSqr(x + 0.5, y + 1.0, z + 0.5) <= RENDER_RANGE_SQ)
                                    markers.add(new Marker(new BlockPos(x, y, z), calendar));
                            }
                        }
                    }
                }
            }
        }
        return markers;
    }

    /**
     * 以 font 双通道（黑描边 + 彩色填充）画一个字符，画布中心为原点。
     */
    @SuppressWarnings("null")
    private static void drawGlyph(Font font, PoseStack ps, MultiBufferSource buf,
                                   String glyph, int r, int g, int b) {
        Component c = Component.literal(glyph);
        int width = font.width(c);
        // 居中
        float x = -width / 2.0F;
        float y = -font.lineHeight / 2.0F;

        int textColor = (0xFF << 24) | (r << 16) | (g << 8) | b;
        // drawInBatch with drop-shadow=true 会自动画描边
        font.drawInBatch(c, x, y, textColor, false,
                ps.last().pose(),
                buf,
                Font.DisplayMode.NORMAL,
                0, 0xF000F0);
    }
}
