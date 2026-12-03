package com.stardew.craft.client.auction;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.auction.AuctionService;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/**
 * Physical auction ledger: concise live data, with full item tooltips available in the bid screen.
 * Drawn from original MenuTiles parts only: the IClickableMenu menu texture box (0,256,60,60) as the
 * board and the small horizontal partition (tile 25) under the heading; text uses Game1.textColor.
 */
public final class AuctionTooltipBoardRenderer {
    private static final RenderType MATERIAL = RenderType.text(new ResourceLocation(
            StardewCraft.MODID, "textures/gui/animal_query/menu_tiles.png"));
    private static final float TILES_W = 256, TILES_H = 1152;
    private static final int LIGHT = 0xF000F0;
    private static final int INK = 0xFF56160C, MUTED = 0xFF7C4A2C, RED = 0xFFC8231B;
    private AuctionTooltipBoardRenderer() { }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var board = AuctionClientState.board();
        Minecraft mc = Minecraft.getInstance();
        if (!board.active() || mc.player == null || mc.level == null
                || !ModDimensions.STARDEW_VALLEY.equals(mc.level.dimension())
                || mc.player.distanceToSqr(71, 51, -8.9) > 28 * 28) return;
        PoseStack ps = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        ps.pushPose();
        ps.translate(71 - cam.x, 51.35 - cam.y, -8.94 - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(180));
        // Higher native texture resolution, same physical width as the original room board.
        float scale = 188 * 0.0175f / 256;
        ps.scale(scale, -scale, scale);
        ps.translate(-128, -100, 0);
        texture(ps, buffers);
        buffers.endBatch(MATERIAL);
        ps.translate(0, 0, 0.1);
        Font font = StardewFonts.small();
        int remaining = AuctionClientState.liveRemainingSeconds();
        text(font, ps, buffers, board.auctionName(), 16, 17, 224, INK);
        text(font, ps, buffers, board.stack().getHoverName().getString(), 16, 42, 224, INK);
        text(font, ps, buffers, tr("board.lot", board.lotIndex(), board.lotCount()), 16, 62, 224, MUTED);
        text(font, ps, buffers, tr("bid.seller", board.sellerName()), 16, 82, 224, MUTED);
        text(font, ps, buffers, board.bidderName().isBlank() ? tr("bid.no_bidder")
                : tr("bid.bidder", board.bidderName()), 16, 102, 224, INK);
        price(font, ps, buffers, "bid.current", board.currentPrice(), 128, INK);
        price(font, ps, buffers, "bid.next", board.nextBid(), 150, INK);
        boolean closing = remaining <= AuctionService.FINAL_EXTENSION_SECONDS;
        text(font, ps, buffers, tr("board.remaining", remaining), 16, 172, 224, closing ? RED : MUTED);
        ps.popPose();
    }
    private static String tr(String key, Object... args) {
        return Component.translatable("stardewcraft.auction." + key, args).getString();
    }
    private static void text(Font font, PoseStack ps, MultiBufferSource buffers, String value,
                             int x, int y, int width, int color) {
        String shown = font.width(value) <= width ? value
                : font.plainSubstrByWidth(value, Math.max(0, width - font.width("…"))) + "…";
        font.drawInBatch(shown, x, y, color, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LIGHT);
    }
    private static void price(Font font, PoseStack ps, MultiBufferSource buffers, String key, int amount, int y, int color) {
        String value = amount + "g";
        int scale = key.equals("bid.current") && StardewFonts.lineHeight(font) * 2 <= 20
                && font.width(value) * 2 <= 140 ? 2 : 1;
        int valueWidth = font.width(value) * scale;
        // Preserve every price digit; only the label can be abbreviated in a long locale.
        text(font, ps, buffers, tr(key, ""), 16, y, 224 - valueWidth - 12, MUTED);
        ps.pushPose();
        ps.translate(240 - valueWidth, y, 0);
        ps.scale(scale, scale, 1);
        text(font, ps, buffers, value, 0, 0, font.width(value), color);
        ps.popPose();
    }
    /** Menu texture box, nine-sliced from (0,256,60,60): 20-px corners shown as 10 board units. */
    private static void texture(PoseStack ps, MultiBufferSource buffers) {
        VertexConsumer vc = buffers.getBuffer(MATERIAL);
        int[] src = {0, 20, 40, 60}, dx = {0, 10, 246, 256}, dy = {0, 10, 190, 200};
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++)
            quad(vc, ps, dx[c], dy[r], dx[c + 1], dy[r + 1], src[c], 256 + src[r], src[c + 1], 256 + src[r + 1]);
        // Small partition (tile 25 = column 1, row 6); its line sits on rows 28-35 of the 64-px tile.
        quad(vc, ps, 12, 30, 244, 34, 64 + 8, 384 + 28, 64 + 56, 384 + 36);
    }
    private static void quad(VertexConsumer vc, PoseStack ps, float x0, float y0, float x1, float y1,
                             float u0, float v0, float u1, float v1) {
        vertex(vc, ps, x0, y1, u0 / TILES_W, v1 / TILES_H, -1);
        vertex(vc, ps, x1, y1, u1 / TILES_W, v1 / TILES_H, -1);
        vertex(vc, ps, x1, y0, u1 / TILES_W, v0 / TILES_H, -1);
        vertex(vc, ps, x0, y0, u0 / TILES_W, v0 / TILES_H, -1);
    }
    private static void vertex(VertexConsumer vc, PoseStack ps, float x, float y, float u, float v, int color) {
        PortVertex.of(vc).addVertex(ps.last().pose(), x, y, 0).setColor(color).setUv(u, v).setLight(LIGHT).endVertex();
    }
}
