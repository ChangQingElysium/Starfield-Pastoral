package com.stardew.craft.port;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Draggable account or wizard skin preview for the farm profile screen. */
public final class PortPlayerSkinWidget extends AbstractWidget {
    private final PlayerModel<?> wide;
    private final PlayerModel<?> slim;
    private final Supplier<PlayerSkin> appearance;
    private float pitch = -5;
    private float yaw = 30;

    public PortPlayerSkinWidget(int width, int height, EntityModelSet models, Supplier<PlayerSkin> appearance) {
        super(0, 0, width, height, Component.empty());
        this.appearance = appearance;
        wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        wide.young = slim.young = false;
    }

    @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var skin = appearance.get();
        var model = skin.model() == PlayerSkin.Model.SLIM ? slim : wide;
        var pose = graphics.pose();
        float scale = getHeight() / 2.125F;
        graphics.flush();
        pose.pushPose();
        try {
            pose.translate(getX() + getWidth() * .5F, getY() + getHeight(), 100);
            pose.scale(scale, scale, scale);
            pose.translate(0, -.0625F, 0);
            pose.rotateAround(Axis.XP.rotationDegrees(pitch), 0, -1.0625F, 0);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.scale(1, 1, -1);
            pose.translate(0, -1.5F, 0);
            Lighting.setupForEntityInInventory();
            model.renderToBuffer(pose, graphics.bufferSource().getBuffer(model.renderType(skin.texture())),
                    15728880, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            graphics.flush();
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
        }
    }

    @Override protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        pitch = Mth.clamp(pitch - (float) dragY * 2.5F, -50, 50);
        yaw += (float) dragX * 2.5F;
    }

    @Override public void playDownSound(SoundManager sound) {}
    @Override protected void updateWidgetNarration(NarrationElementOutput narration) {}
}
