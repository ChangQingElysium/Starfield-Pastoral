package com.stardew.craft.client.building;

import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.building.runtime.UtilityBuildings;
import com.stardew.craft.client.gui.*;
import com.stardew.craft.network.payload.*;
import com.stardew.craft.shop.CarpenterBlueprint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.UUID;

/**
 * Self-build versus Robin's prefab, on the CarpenterMenu frame ({@link SdvCarpenterFrame}): the building
 * (or the route requirements) in the viewer, both routes with their price and Robin's materials in the
 * description box, and the purchase choices as text buttons in the side column. Pending / nonce handling
 * and the catalog lock are unchanged.
 */
public final class BuildingRoutesScreen extends SdvCarpenterScreen {
    private final OpenBuildingRoutesPayload offer;
    private final List<CarpenterBlueprint.MaterialEntry> materials;
    private boolean pending, detail;
    private int money, materialPage;
    private UUID pendingRequest;
    private Button selfButton, prefabButton;

    public BuildingRoutesScreen(OpenBuildingRoutesPayload offer, CarpenterMenuScreen catalog, CarpenterBlueprint blueprint) {
        super(Component.translatable("building.stardewcraft.routes"), catalog);
        this.offer = offer;
        this.materials = FarmMaterialCosts.combined(blueprint.materials());
        money = offer.money();
    }

    @Override
    protected boolean column() {
        return true;
    }

    private int robinY() {
        return oy() + SdvCarpenterFrame.DESC_Y + 6 + routeRowHeight(ui("self_build"), offer.managerPrice())
                + selfSummaryLines() * lineHeight() + 8;
    }

    // ---- route header rows: icon, name, price right-aligned in the description box ----------------------
    // The name gets everything left of the measured price and wraps to a second line (row grows) instead of
    // being ellipsized; long names (en/ru/pt/es) would otherwise lose the meaning of the route.

    private static int priceWidth(int price) {
        return 17 + SdvFarmArt.font().width(String.format(java.util.Locale.ROOT, "%,dg", price));
    }

    private int priceX(int price) {
        return SdvCarpenterFrame.descRight(ox()) - 8 - priceWidth(price);
    }

    private int routeNameWidth(int price) {
        return priceX(price) - 4 - (SdvCarpenterFrame.descTextX(ox()) + 18);
    }

    private List<net.minecraft.util.FormattedCharSequence> routeName(Component name, int price) {
        List<net.minecraft.util.FormattedCharSequence> lines = SdvFarmArt.font().split(name, Math.max(16, routeNameWidth(price)));
        return lines.size() > 2 ? lines.subList(0, 2) : lines;
    }

    private int routeRowHeight(Component name, int price) {
        int n = routeName(name, price).size();
        return n <= 1 ? 17 : Math.max(17, n * lineHeight() + 1);
    }

    private void routeHeader(GuiGraphics g, ItemStack icon, Component name, int price, int y) {
        int tx = SdvCarpenterFrame.descTextX(ox());
        int rowH = routeRowHeight(name, price);
        if (!icon.isEmpty()) item(g, icon, tx - 2, y + (rowH - 17) / 2);
        var lines = routeName(name, price);
        int lh = lineHeight();
        int ly = lines.size() <= 1 ? y + 4 : y + (rowH - lines.size() * lh) / 2 + 1;
        for (var line : lines) {
            // SdvFarmArt.text's shadow, per wrapped line.
            var f = SdvFarmArt.font();
            g.drawString(f, line, tx + 17, ly + 1, SdvFarmArt.SHADOW, false);
            g.drawString(f, line, tx + 17, ly, SdvFarmArt.SHADOW, false);
            g.drawString(f, line, tx + 18, ly + 1, SdvFarmArt.SHADOW, false);
            g.drawString(f, line, tx + 18, ly, TEXT, false);
            ly += lh;
        }
        SdvFarmArt.money(g, price, priceX(price), y + (rowH - 17) / 2 + 1, money >= price ? TEXT : RED);
    }

    private Component selfSummary() {
        return offer.family().equals(UtilityBuildings.SILO) ? Component.translatable("building.stardewcraft.silo_summary")
                : ui("self_summary", offer.width(), offer.width(), offer.height());
    }

    private int selfSummaryLines() {
        return Math.min(3, Math.max(1, wrappedHeight(selfSummary(), SdvCarpenterFrame.descTextWidth()) / lineHeight()));
    }

    private int materialsTop() {
        return robinY() + routeRowHeight(ui("robin_build"), offer.prefabPrice()) + 1;
    }

    private int perPage() {
        int bottom = oy() + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4;
        return Math.max(1, (bottom - materialsTop()) / 17);
    }

    @Override
    protected void layout() {
        int ox = ox(), oy = oy();
        selfButton = columnButton(ui(pending ? "requesting" : "buy_manager"), 0, () -> purchase(true));
        prefabButton = columnButton(ui(pending ? "requesting" : "buy_blueprint"), 1, () -> purchase(false));
        columnButton(ui("requirements"), 2, () -> {
            detail = !detail;
            relayout();
        });
        rowButton(Component.translatable("gui.back"), 0, SdvFarmArt.CANCEL, this::onClose);
        int pages = Math.max(1, (materials.size() + perPage() - 1) / perPage());
        materialPage = com.stardew.craft.port.PortJava.clamp(materialPage, 0, pages - 1);
        if (pages > 1) {
            int ax = SdvCarpenterFrame.descRight(ox) - 15;
            scrollArrow(false, ax, materialsTop() - 2, materialPage > 0, () -> {
                materialPage--;
                relayout();
            });
            scrollArrow(true, ax, oy + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 16, materialPage + 1 < pages, () -> {
                materialPage++;
                relayout();
            });
        }
        updateButtons();
    }

    private void updateButtons() {
        selfButton.active = !pending && money >= offer.managerPrice();
        prefabButton.active = !pending && !offer.robinBusy() && PrefabDefinitions.supported(offer.family())
                && money >= offer.prefabPrice() && FarmMaterialCosts.available(materials);
        disabledReason(selfButton, pending ? ui("requesting") : Component.translatable("livestock.stardewcraft.money"));
        disabledReason(prefabButton, pending ? ui("requesting") : offer.robinBusy()
                ? Component.translatable("building.stardewcraft.robin_busy")
                : Component.translatable(!PrefabDefinitions.supported(offer.family())
                ? "gui.stardewcraft.farm_ui.prefab_unavailable" : money < offer.prefabPrice()
                ? "livestock.stardewcraft.money" : "stardewcraft.workbench.need_materials"));
    }

    @Override
    public void tick() {
        updateButtons();
    }

    private void purchase(boolean self) {
        if (pending) return;
        pending = true;
        pendingRequest = UUID.randomUUID();
        ((CarpenterMenuScreen) parent).awaitingPurchase(pendingRequest);
        relayout();
        PacketDistributor.sendToServer(new BuildingPurchasePayload(offer.revision(), self, pendingRequest, offer.family()));
    }

    public void result(CarpenterPurchaseResultPayload result) {
        if (!pending || !result.requestId().equals(pendingRequest)) return;
        pending = false;
        money = result.newMoney();
        ((CarpenterMenuScreen) parent).updateMoney(money);
        if (result.success()) onClose();
        else relayout();
    }

    @Override
    public void onClose() {
        // Back is always available; an in-flight purchase still locks the catalog until its reply.
        if (!pending) ((CarpenterMenuScreen) parent).resumeChoices();
        super.onClose();
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        int right = SdvCarpenterFrame.descRight(ox);
        SdvFarmArt.moneyBox(g, width - 73, 8, money);
        if (detail) {
            SdvCarpenterFrame.paintViewer(g, ox, oy, null);
            int vx = ox + SdvCarpenterFrame.VIEW_X + 8, vw = SdvCarpenterFrame.VIEW_W - 16;
            int vy = oy + SdvCarpenterFrame.VIEW_Y + 8, bottom = oy + SdvCarpenterFrame.VIEW_Y + SdvCarpenterFrame.VIEW_H - 8;
            label(g, ui("self_build"), vx, vy, vw, TEXT);
            int ny = paragraph(g, Component.translatable(offer.family().equals(UtilityBuildings.SILO)
                    ? "building.stardewcraft.self_route.silo" : "building.stardewcraft.self_route.generic",
                    offer.width(), offer.width(), offer.height()), vx, vy + lineHeight() + 2, vw, vy + 78, MUTED);
            com.stardew.craft.client.gui.common.sdv.SdvMenuParts.partition(g, vx - 4, ny + 2 - 7, vw + 8);
            paragraph(g, ui("prefab_summary"), vx, ny + 8, vw, bottom, MUTED);
        } else SdvCarpenterFrame.paintViewer(g, ox, oy, offer.family().toString());
        SdvCarpenterFrame.paintDescription(g, ox, oy, title);
        // Route 1: build it yourself with the manager item.
        int sy = oy + SdvCarpenterFrame.DESC_Y + 6;
        routeHeader(g, new ItemStack(PrefabDefinitions.managerItem(offer.family())), ui("self_build"), offer.managerPrice(), sy);
        int summaryY = sy + routeRowHeight(ui("self_build"), offer.managerPrice());
        paragraph(g, selfSummary(), tx, summaryY, tw, summaryY + selfSummaryLines() * lineHeight(), MUTED);
        com.stardew.craft.client.gui.common.sdv.SdvMenuParts.partition(g, tx - 4, robinY() - 4 - 7, tw + 8);
        // Route 2: Robin's prefab and its materials.
        int ry = robinY();
        routeHeader(g, PrefabDefinitions.supported(offer.family())
                ? new ItemStack(PrefabDefinitions.blueprintItem(offer.family())) : ItemStack.EMPTY,
                ui("robin_build"), offer.prefabPrice(), ry);
        int per = perPage(), my = materialsTop();
        for (int i = materialPage * per; i < Math.min(materials.size(), (materialPage + 1) * per); i++) {
            var material = materials.get(i);
            var stack = FarmMaterialCosts.stack(material);
            int owned = FarmMaterialCosts.owned(material), rowY = my + (i - materialPage * per) * 17;
            boolean enough = owned >= material.count();
            item(g, stack, tx - 2, rowY);
            Component count = Component.literal(owned + "/" + material.count());
            int cw = font.width(count);
            label(g, stack.isEmpty() ? Component.literal(material.itemId()) : stack.getHoverName(), tx + 18, rowY + 4,
                    tw - 18 - cw - 20, enough ? TEXT : RED);
            SdvFarmArt.text(g, count, right - 20 - cw, rowY + 4, enough ? TEXT : RED);
        }
    }
}
