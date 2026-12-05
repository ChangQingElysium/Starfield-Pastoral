package com.stardew.craft.client.building;

import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.client.gui.SdvFarmMenuScreen;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Server-observed obstructions, grouped by block with a concrete location: a dialogue box with the
 * blocked building as a SpriteText scroll title, one LoadGameMenu slot per obstacle, CarpenterMenu
 * page arrows and OptionsButton actions.
 */
public final class BuildingObstaclesScreen extends SdvFarmMenuScreen {
    private static final int WIDTH = 360;
    private final CompoundTag data;
    private int page;

    public BuildingObstaclesScreen(CompoundTag data) {
        super(ui("upgrade_blocked"), null);
        this.data = data;
    }

    private int rows() {
        return lineHeight() > 12 ? 3 : 4;
    }

    private int rowH() {
        return lineHeight() * 2 + 8;
    }

    private Component help() {
        return ui("remove_obstacles");
    }

    private int helpH() {
        return Math.min(3 * lineHeight(), wrappedHeight(help(), WIDTH - 32));
    }

    private int listY() {
        return y + 14 + lineHeight() + 4 + helpH() + 6;
    }

    @Override
    protected int preferredWidth() {
        return WIDTH;
    }

    @Override
    protected int preferredHeight() {
        return 14 + lineHeight() + 4 + helpH() + 6 + rows() * rowH() + 6 + 16 + 14;
    }

    @Override
    protected int marginY() {
        return 24;
    }

    @Override
    protected void layout() {
        int total = data.getList("Obstacles", 10).size(), pages = Math.max(1, (total + rows() - 1) / rows());
        page = com.stardew.craft.port.PortJava.clamp(page, 0, pages - 1);
        int by = y + h - 30;
        if (pages > 1) {
            arrow(false, x + 16, by + 2, page > 0, () -> {
                page--;
                relayout();
            });
            arrow(true, x + 76, by + 2, page + 1 < pages, () -> {
                page++;
                relayout();
            });
        }
        var entries = data.getList("Obstacles", 10);
        for (int i = page * rows(); i < Math.min(entries.size(), (page + 1) * rows()); i++) {
            var row = entries.getCompound(i);
            int ry = listY() + (i - page * rows()) * rowH();
            tile(Component.translatable("building.stardewcraft.locate"), x + 14, ry, w - 28, rowH() - 2,
                    () -> BuildingPlacementPreview.locate(data.getCompound("Building"), row),
                    (g, button) -> {
                        if (button.isHoveredOrFocused()) setHover(button.getMessage());
                    });
        }
        Component preview = Component.translatable("building.stardewcraft.preview_upgrade");
        int pw = Math.min(150, buttonWidth(preview)), back = 80;
        textButton(Component.translatable("gui.back"), x + w - 14 - pw - 6 - back, by, back, 16, this::onClose);
        textButton(preview, x + w - 14 - pw, by, pw, 16,
                () -> BuildingPlacementPreview.inspectUpgrade(data.getCompound("Building")));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (dy == 0 || data.getList("Obstacles", 10).size() <= rows()) return super.mouseScrolled(mx, my, dy);
        page += dy < 0 ? 1 : -1;
        relayout();
        return true;
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        SdvFarmArt.scrollTitleCentered(g, title, x + w / 2, y - 20, w);
        var building = BuildingRecord.load(data.getCompound("Building"));
        label(g, building.title(), x + 16, y + 14, w - 32, TEXT);
        paragraph(g, help(), x + 16, y + 14 + lineHeight() + 4, w - 32, listY() - 6, MUTED);
        var rows = data.getList("Obstacles", 10);
        int rx = x + 14, rw = w - 28;
        for (int i = page * rows(); i < Math.min(rows.size(), (page + 1) * rows()); i++) {
            var row = rows.getCompound(i);
            int ry = listY() + (i - page * rows()) * rowH(), rh = rowH() - 2;
            SdvMenuParts.slot(g, rx, ry, rw, rh, inside(rx, ry, rw, rh));
            var block = BuiltInRegistries.BLOCK.get(new ResourceLocation(row.getString("Block")));
            item(g, new ItemStack(block), rx + 6, ry + (rh - 16) / 2);
            int ty = ry + (rh - lineHeight() * 2) / 2 + 1;
            Component count = Component.literal("× " + row.getInt("Count"));
            int cw = font.width(count);
            label(g, block.getName(), rx + 28, ty, rw - 44 - cw, TEXT);
            Component locate = Component.translatable("building.stardewcraft.locate");
            int lw = Math.min(120, font.width(locate));
            label(g, locate, rx + rw - 12 - cw - lw, ty + lineHeight(), lw, MUTED);
            label(g, Component.literal(row.getInt("X") + ", " + row.getInt("Y") + ", " + row.getInt("Z")),
                    rx + 28, ty + lineHeight(), rw - 48 - cw - lw, MUTED);
            SdvFarmArt.text(g, count, rx + rw - 8 - cw, ry + (rh - lineHeight()) / 2 + 1, TEXT);
        }
        int pages = Math.max(1, (rows.size() + rows() - 1) / rows());
        if (pages > 1) centered(g, Component.literal((page + 1) + " / " + pages), x + 16 + 36, y + h - 27, 44, TEXT);
    }
}
