package com.stardew.craft.client.building;

import com.stardew.craft.building.runtime.*;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.client.gui.SdvFarmMenuScreen;
import com.stardew.craft.network.payload.BuildingDraftCancelPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * Held blueprint preview controls as a dialogue box: the blueprint in an item frame, its name and the
 * help text, then OptionsButton actions. No site permission is required to leave or unpin the player's
 * own draft.
 */
public final class BuildingPreviewControlsScreen extends SdvFarmMenuScreen {
    private static final int WIDTH = 340;
    private final InteractionHand hand;
    private final net.minecraft.world.item.ItemStack stack;

    public BuildingPreviewControlsScreen(InteractionHand hand) {
        super(Component.translatable("building.stardewcraft.preview_controls"), null);
        this.hand = hand;
        // Viewport measurement runs before Screen.init attaches minecraft to this screen.
        var player = net.minecraft.client.Minecraft.getInstance().player;
        this.stack = player == null ? net.minecraft.world.item.ItemStack.EMPTY : player.getItemInHand(hand).copy();
    }

    private Component help() {
        return ui(BuildingBlueprintItem.isMove(stack) ? "move_preserved" : "preview_help");
    }

    private int bodyH() {
        return Math.max(40, lineHeight() + 4 + Math.min(4 * lineHeight(), wrappedHeight(help(), WIDTH - 82)));
    }

    @Override
    protected int preferredWidth() {
        return WIDTH;
    }

    @Override
    protected int preferredHeight() {
        return 14 + bodyH() + 8 + 16 + 4 + 16 + 14;
    }

    @Override
    protected void layout() {
        int rx = x + 14, rw = w - 28, gap = 6, bw = (rw - gap) / 2;
        int by = y + h - 50;
        var unpin = textButton(Component.translatable("building.stardewcraft.unpin_preview"), rx, by, bw, 16, () -> cancel(false));
        unpin.active = BuildingBlueprintItem.draft(stack).contains("DraftAnchor");
        textButton(Component.translatable("menu.returnToGame"), rx + bw + gap, by, rw - bw - gap, 16, this::onClose);
        textButton(BuildingBlueprintItem.isMove(stack) ? Component.translatable("building.stardewcraft.cancel_move")
                : ui("end_preview"), rx, by + 20, bw, 16, () -> {
                    if (BuildingBlueprintItem.isMove(stack)) cancel(true);
                    else {
                        cancel(false);
                        BuildingPlacementPreview.hideHeldPreview();
                        com.stardew.craft.client.hud.StardewHudMessageManager.showGlobalMessage(ui("resume_preview_hint"));
                    }
                });
        textButton(Component.translatable("menu.game"), rx + bw + gap, by + 20, rw - bw - gap, 16,
                () -> minecraft.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
    }

    private void cancel(boolean end) {
        PacketDistributor.sendToServer(new BuildingDraftCancelPayload(
                hand, BuildingDrafts.id(stack), end));
        onClose();
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        SdvFarmArt.scrollTitleCentered(g, title, x + w / 2, y - 20, w);
        SdvFarmArt.itemBox(g, x + 14, y + 14, 40, 40, false);
        g.pose().pushPose();
        g.pose().translate(x + 18, y + 18, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
        label(g, stack.getHoverName(), x + 62, y + 14, w - 76, TEXT);
        paragraph(g, help(), x + 62, y + 18 + lineHeight(), w - 76, y + 14 + bodyH(), MUTED);
    }
}
