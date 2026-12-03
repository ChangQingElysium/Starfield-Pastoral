package com.stardew.craft.client.gui;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.menu.IBuildingManagerMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Coop / barn checklist on the CarpenterMenu frame: the coop or barn art of the current tier,
 * stage and occupancy, and the requirement checklist (item, have / need, OptionsCheckbox).
 * Build-or-upgrade (366,373), move (257,284) and demolish (348,372) keep their menu actions;
 * move and demolish ask through the ConfirmationDialog.
 */
public class BuildingManagerScreen extends SdvCarpenterScreen implements MenuAccess<AbstractContainerMenu> {
    private static final int ROW = 17;
    private final AbstractContainerMenu menu;
    private final IBuildingManagerMenu manager;
    private int page, state;

    public BuildingManagerScreen(AbstractContainerMenu menu, Inventory inventory, Component title) {
        super(title, null);
        this.menu = menu;
        manager = (IBuildingManagerMenu) menu;
    }

    @Override
    public AbstractContainerMenu getMenu() {
        return menu;
    }

    private Component tr(String key, Object... args) {
        return Component.translatable("gui.stardew_craft." + manager.buildingFamily() + "_manager." + key, args);
    }

    private record Requirement(ItemStack item, Component name, int have, int need) {}

    private List<Requirement> requirements() {
        var rows = new ArrayList<Requirement>();
        if (manager.isEnclosedRequired())
            rows.add(new Requirement(new ItemStack(Items.BRICKS), Component.translatable("gui.stardew_craft.animal_manager.enclosure"),
                    manager.isEnclosed() ? 1 : 0, 1));
        if (manager.getReqInteriorBlocks() > 0)
            rows.add(new Requirement(new ItemStack(Items.SCAFFOLDING), Component.translatable("gui.stardew_craft.animal_manager.space"),
                    manager.getCurInteriorBlocks(), manager.getReqInteriorBlocks()));
        if (manager.isDoorRequired())
            rows.add(new Requirement(new ItemStack(Items.OAK_DOOR), Component.translatable("gui.stardew_craft.animal_manager.door"),
                    manager.getCurDoorCount(), manager.getReqDoorCount()));
        int[] have = {manager.getCurFeedTrough(), manager.getCurAutoFeedTrough(), manager.getCurHayHopper(), manager.getCurIncubator()};
        int[] need = {manager.getReqFeedTrough(), manager.getReqAutoFeedTrough(), manager.getReqHayHopper(), manager.getReqIncubator()};
        net.minecraft.world.level.block.Block[] blocks = {ModBlocks.FEED_TROUGH.get(), ModBlocks.AUTOFEED_TROUGH.get(),
                ModBlocks.HAY_HOPPER.get(), ModBlocks.INCUBATOR.get()};
        for (int i = 0; i < need.length; i++)
            if (need[i] > 0) {
                var item = new ItemStack(blocks[i]);
                rows.add(new Requirement(item, item.getHoverName(), have[i], need[i]));
            }
        return rows;
    }

    private void send(int action) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    private int listTop() {
        return oy() + SdvCarpenterFrame.DESC_Y + 6 + (lineHeight() + 2) * 3 + 2;
    }

    private int perPage() {
        return Math.max(1, (oy() + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4 - listTop()) / ROW);
    }

    private void confirm(boolean demolish) {
        String stem = "dialog." + (demolish ? "demolish" : "relocate") + ".";
        boolean blocked = demolish && manager.getBoundAnimalCount() > 0;
        minecraft.setScreen(new SdvConfirmScreen(this, tr(demolish ? "demolish" : "relocate"),
                blocked ? List.of(tr(stem + "line1"), tr(stem + "line2"))
                        : List.of(tr(stem + "line1"), tr(stem + "line2"), tr(stem + "line3")),
                blocked ? tr(stem + "blocked_animals", manager.getBoundAnimalCount()) : null,
                !blocked, () -> send(demolish ? IBuildingManagerMenu.ACTION_DEMOLISH : IBuildingManagerMenu.ACTION_RELOCATE))
                .withBuilding(artId()));
    }

    @Override
    protected void layout() {
        rowButton(Component.translatable("gui.back"), 0, SdvFarmArt.CANCEL, this::onClose);
        rowButton(manager.isAtMaxTier() ? tr("max") : tr(manager.hasExistingBuilding() ? "upgrade" : "build"), 1, SdvFarmArt.BUILD,
                () -> send(IBuildingManagerMenu.ACTION_BUILD_OR_UPGRADE)).active = !manager.isAtMaxTier() && manager.canBuildOrUpgrade();
        rowButton(tr("demolish"), 2, SdvFarmArt.DEMOLISH, () -> confirm(true)).active = manager.hasExistingBuilding();
        rowButton(tr("relocate"), 3, SdvFarmArt.MOVE_BUILDING, () -> confirm(false)).active = manager.hasExistingBuilding();
        int count = perPage(), total = requirements().size();
        page = com.stardew.craft.port.PortJava.clamp(page, 0, Math.max(0, (total - 1) / count));
        int ox = ox(), oy = oy();
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, page > 0, () -> {
            page--;
            relayout();
        }).visible = total > count;
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, (page + 1) * count < total, () -> {
            page++;
            relayout();
        }).visible = total > count;
    }

    @Override
    public void tick() {
        int current = java.util.Objects.hash(requirements().stream().map(r -> List.of(r.have(), r.need())).toList(),
                manager.getCurrentTier(), manager.canBuildOrUpgrade(), manager.getBoundAnimalCount(), manager.hasExistingBuilding());
        if (current != state) {
            state = current;
            relayout();
        }
    }

    private String artId() {
        int tier = Math.max(1, manager.getCurrentTier());
        return SdvFarmArt.buildingArtId(new ResourceLocation("stardewcraft", manager.buildingFamily()), tier);
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        SdvCarpenterFrame.paintViewer(g, ox, oy, artId());
        if (manager.getCurrentTier() <= 0) {
            // Unbuilt: the original shows the blueprint silhouette; dim the art the same way.
            g.fill(ox + SdvCarpenterFrame.VIEW_X + 3, oy + SdvCarpenterFrame.VIEW_Y + 3,
                    ox + SdvCarpenterFrame.VIEW_X + SdvCarpenterFrame.VIEW_W - 3, oy + SdvCarpenterFrame.VIEW_Y + SdvCarpenterFrame.VIEW_H - 3, 0x66000000);
        }
        SdvCarpenterFrame.paintDescription(g, ox, oy, title);
        int ty = oy + SdvCarpenterFrame.DESC_Y + 6;
        label(g, tr("stage", tr(manager.getCurrentTier() > 0 ? "stage.t" + manager.getCurrentTier() : "stage.unformed")), tx, ty, tw, TEXT);
        ty += lineHeight() + 2;
        label(g, Component.translatable("livestock.stardewcraft.occupancy", manager.getBoundAnimalCount(), manager.getCurrentCapacity()),
                tx, ty, tw, TEXT);
        ty += lineHeight() + 2;
        label(g, Component.translatable("gui.stardew_craft.animal_manager.requirements"), tx, ty, tw, MUTED);
        var rows = requirements();
        int count = perPage();
        for (int i = page * count; i < Math.min(rows.size(), (page + 1) * count); i++) {
            var row = rows.get(i);
            int ry = listTop() + (i - page * count) * ROW;
            boolean met = row.have() >= row.need();
            Component amount = Component.literal(row.have() + "/" + row.need());
            item(g, row.item(), tx - 2, ry - 1);
            label(g, row.name(), tx + 18, ry + 3, tw - 18 - font.width(amount) - 14, TEXT);
            SdvFarmArt.text(g, amount, tx + tw - 12 - font.width(amount), ry + 3, met ? TEXT : RED);
            (met ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, tx + tw - 9, ry + 3);
        }
        if (rows.size() > count) SdvCarpenterFrame.paintPage(g, ox, oy, page, (rows.size() + count - 1) / count);
    }

    @Override
    public void onClose() {
        if (minecraft.player != null) minecraft.player.closeContainer();
        minecraft.setScreen(null);
    }
}
