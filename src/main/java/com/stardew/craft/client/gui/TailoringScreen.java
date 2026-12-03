package com.stardew.craft.client.gui;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.network.payload.EquipmentActionPayload;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.Util;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.item.cosmetic.StardewHatItem;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import com.stardew.craft.menu.TailoringMenu;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class TailoringScreen extends SdvItemGrabScreen<TailoringMenu> {
    private static final ResourceLocation SHEET = new ResourceLocation(StardewCraft.MODID, "textures/gui/tailoring.png");
    private static final ResourceLocation FRAME = new ResourceLocation(StardewCraft.MODID, "textures/gui/tailoring_frame.png");
    private static final int BUTTON_X = 122, BUTTON_Y = 58;
    private static final int RESULT_X = 175, RESULT_Y = 84;
    private static final ResourceLocation SLOT_TEXTURE = new ResourceLocation(StardewCraft.MODID,
            "textures/gui/tailoring_slot.png");
    private float animationPartial;
    private int feedX, feedY, spoolY;
    private SoundInstance sewing;

    public TailoringScreen(TailoringMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TailoringMenu.LAYOUT);
    }

    @Override protected int containerSlots() { return 2; }
    @Override protected int topOverflow() { return 16; }
    @Override protected int sideLeft() { return -24; }
    @Override protected SdvItemGrabArt.Source receiveSource() { return null; }

    private void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(SHEET, leftPos + x, topPos + y, u, v, w, h, 142, 224);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.remainingTicks() > 0 && sewing == null && minecraft != null) {
            sewing = new SimpleSoundInstance(ModSounds.SEWING_LOOP.get().getLocation(), SoundSource.PLAYERS,
                    1, 1, SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE,
                    0, 0, 0, true);
            minecraft.getSoundManager().play(sewing);
        } else if (menu.remainingTicks() == 0) stopSewing();
    }

    private void stopSewing() {
        if (minecraft != null && sewing != null) minecraft.getSoundManager().stop(sewing);
        sewing = null;
    }

    @Override
    public void removed() {
        stopSewing();
        super.removed();
    }

    @Override
    public void onClose() {
        if (menu.remainingTicks() == 0 && menu.getCarried().isEmpty()) super.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partialTick) {
        g.fill(0, 0, width, height, 0x99000000);
        animationPartial = partialTick;
        renderBg(g, partialTick, mx, my);
    }

    @Override
    protected void drawMenuSurface(GuiGraphics g) {
        int width = layout.width() + 24;
        int height = layout.height() + 16;
        g.blit(FRAME, leftPos - 24, topPos - 16, 0, 0, width, height, width, height);
        SdvItemGrabArt.drawInventoryTiles(g, leftPos, topPos, layout, SLOT_TEXTURE);
    }

    @Override
    protected void renderExtras(GuiGraphics g, int mx, int my) {
        sprite(g, 8, 24, 0, 0, 142, 80);
        boolean valid = menu.validRecipe();
        boolean fits = valid && menu.fitsInventory();
        int ticks = menu.remainingTicks();
        long now = Util.getMillis();
        float remainingMs = Math.max(0, (ticks - animationPartial) * 50f);
        boolean busy = ticks > 0;
        int frame = (int) (now % 1000) / 200;
        feedX = busy ? (int) (64 * (1 - remainingMs / (50 * TailoringMenu.SEW_TICKS))) : 0;
        feedY = busy ? (int) Math.round(Math.sin(now * .084)) : 0;
        spoolY = busy ? (int) (Math.sin(now * Math.PI / 90) * 2) : 0;
        boolean hovered = fits && over(mx, my, BUTTON_X, BUTTON_Y, 24, 24);
        if (hovered || busy) {
            g.blit(SHEET, leftPos + BUTTON_X - 1, topPos + BUTTON_Y - 1, 26, 26,
                    24, fits ? 104 : 80, 24, 24, 142, 224);
        } else {
            sprite(g, BUTTON_X, BUTTON_Y, 24, fits ? 104 : 80, 24, 24);
        }
        sprite(g, 39, 58 - (busy ? (int) Math.ceil(remainingMs % 50 / 50) : 0), 48, 80, 16, 32);
        sprite(g, 39, 58 - (busy ? (int) Math.ceil(2 * (remainingMs % 25) / 25) : 0), 64, 80, 16, 32);
        if (!busy) {
            for (int i = 0; i < 2; i++) {
                boolean filled = menu.getSlot(i).hasItem();
                boolean eligible = menu.getCarried().isEmpty() || menu.acceptsIngredient(i, menu.getCarried());
                if (!eligible) g.setColor(1, 1, 1, .5f);
                sprite(g, i == 0 ? 10 : 110, i == 0 ? 74 : 26, filled ? 0 : frame * 24,
                        filled ? 128 : (i == 0 ? 156 : 180), 24, 24);
                if (!eligible) g.setColor(1, 1, 1, 1);
            }
        }
        if (minecraft != null && minecraft.player != null) {
            PlayerFaceRenderer.draw(g, com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(minecraft.player).texture(), leftPos - 14, topPos + 32, 16);
        }
        for (int slot = 0; slot < 3; slot++) {
            ItemStack stack = equipped(slot);
            int y = 48 + 16 * slot;
            sprite(g, -14, y, stack.isEmpty() ? 48 - 16 * slot : 0, 208, 16, 16);
            if (!stack.isEmpty()) g.renderItem(stack, leftPos - 14, topPos + y);
        }
        var small = StardewFonts.small();
        Component description = valid && !fits && !busy ? Component.translatable("stardewcraft.forge.no_room")
                : label(busy ? "Tailor_Busy" : valid ? "Tailor_Valid"
                : !menu.getSlot(0).hasItem() || !menu.getSlot(1).hasItem() ? "Tailor_MissingIngredients"
                : menu.fixedColorInFeed() ? "Tailor_NotDyeable" : "Tailor_InvalidRecipe");
        var lines = small.split(description, 56);
        int lineHeight = StardewFonts.lineHeight(small);
        int limit = (fits && !busy ? 70 - 26 : 100 - 26) / lineHeight;
        for (int i = 0; i < Math.min(lines.size(), limit); i++) {
            int y = topPos + 26 + i * lineHeight;
            if (i == limit - 1 && lines.size() > limit) g.drawString(small, "…", leftPos + 155, y, 0xff39455c, false);
            else g.drawString(small, lines.get(i), leftPos + 155, y, 0xff39455c, false);
        }
        if (fits && !busy) {
            Component caption = label("Tailor_MakeResult");
            var captionLines = small.split(caption, 63);
            int y = topPos + RESULT_Y - captionLines.size() * lineHeight;
            for (var line : captionLines) {
                g.drawString(small, line, leftPos + RESULT_X + 8 - small.width(line) / 2, y, 0xff39455c, false);
                y += lineHeight;
            }
            sprite(g, RESULT_X, RESULT_Y, 0, 208, 16, 16);
            ItemStack preview = menu.preview();
            if (menu.knownResult()) g.renderItem(preview, leftPos + RESULT_X, topPos + RESULT_Y);
            else {
                boolean multi = menu.multipleResults();
                if (!multi) {
                    int u = preview.getItem() instanceof StardewHatItem ? 96 : preview.getItem() instanceof StardewShirtItem ? 80 : 64;
                    sprite(g, RESULT_X, RESULT_Y, u, 208, 16, 16);
                }
                int bob = (int) Math.round(-Math.cos(now * .005));
                sprite(g, RESULT_X + (multi ? 2 : 6), RESULT_Y + (multi ? -2 - bob : 3 + bob), 112, 208, 16, 16);
            }
        }
    }

    private static Component label(String key) {
        return Component.translatable("gui.stardewcraft.tailoring." + key);
    }

    private static ItemStack equipped(int i) {
        return switch (i) {
            case 0 -> ClientPlayerDataCache.getEquippedHatStack();
            case 1 -> ClientPlayerDataCache.getEquippedShirtStack();
            default -> ClientPlayerDataCache.getEquippedPantsStack();
        };
    }

    private boolean over(double mx, double my, int x, int y, int w, int h) {
        return SdvItemGrabArt.inside(mx, my, leftPos + x, topPos + y, w, h);
    }

    @Override
    protected boolean isHovering(int x, int y, int w, int h, double mx, double my) {
        if (w == 16 && h == 16 && ((x == 14 && y == 78) || (x == 114 && y == 30))) {
            return menu.remainingTicks() == 0 && over(mx, my, x - 4, y - 4, 24, 24);
        }
        if (w == 16 && h == 16 && y >= 110) return over(mx, my, x, y, w, h);
        return super.isHovering(x, y, w, h, mx, my);
    }

    @Override
    public void port$renderSlot(GuiGraphics g, Slot slot) {
        g.pose().pushPose();
        if (slot.index == 0) g.pose().translate(feedX, feedY, 0);
        if (slot.index == 1) g.pose().translate(0, spoolY, 0);
        super.port$renderSlot(g, slot);
        g.pose().popPose();
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}

    @Override
    protected void renderExtraTooltips(GuiGraphics g, int x, int y) {
        if (menu.remainingTicks() != 0) return;
        for (int i = 0; i < 3; i++) {
            if (over(x, y, -14, 48 + 16 * i, 16, 16) && !equipped(i).isEmpty()) {
                g.renderTooltip(font, equipped(i), x, y);
                return;
            }
        }
        for (int i = 0; i < 2; i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.hasItem() && over(x, y, slot.x - 4, slot.y - 4, 24, 24)) {
                g.renderTooltip(font, label(i == 0 ? "Tailor_Feed" : "Tailor_Spool"), x, y);
                return;
            }
        }
        if (menu.validRecipe() && menu.fitsInventory() && over(x, y, RESULT_X, RESULT_Y, 16, 16)) {
            if (menu.knownResult()) g.renderTooltip(font, menu.preview(), x, y);
            else g.renderTooltip(font, label("Tailor_MakeResultUnknown"), x, y);
        } else if (over(x, y, 154, 26, 58, 44) && !menu.getSlot(0).hasItem() && !menu.getSlot(1).hasItem()) {
            g.renderTooltip(font, label("Tailor_MissingIngredients"), x, y);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (menu.remainingTicks() != 0) return true;
        if (button == 0) {
            if (over(x, y, BUTTON_X, BUTTON_Y, 24, 24)) {
                if (minecraft != null && minecraft.gameMode != null && menu.validRecipe() && menu.fitsInventory())
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                return true;
            }
            for (int i = 0; i < 3; i++) {
                if (over(x, y, -14, 48 + 16 * i, 16, 16)) {
                    PacketDistributor.sendToServer(new EquipmentActionPayload(EquipmentActionPayload.SLOT_HAT + i));
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }
}
