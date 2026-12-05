package com.stardew.craft.client.gui;

import com.stardew.craft.client.building.BuildingRoutesScreen;
import com.stardew.craft.network.payload.*;
import com.stardew.craft.shop.CarpenterBlueprint;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * CarpenterMenu: building viewer, name scroll, description box with price and materials,
 * back / forward arrows through the blueprints (upgrades carry the upgrade icon), the build
 * (366,373) and cancel buttons. Robin's self-build / order route, the busy check, pending
 * request ids and the catalog revision are kept from the previous screen.
 */
public class CarpenterMenuScreen extends SdvCarpenterScreen {
    private final String builder;
    private final List<CarpenterBlueprint> blueprints;
    private final List<CarpenterBlueprint> catalogOffers;
    private final java.util.Map<String,List<CarpenterBlueprint>> styleGroups = new java.util.LinkedHashMap<>();
    private int cabinStyle;
    private final long catalogRevision;
    private int playerMoney, selected, materialsPage;
    private boolean pending, awaitingRoutes;
    private String requestedBlueprint = "";
    private final java.util.Set<String> deliveredPermits = new java.util.HashSet<>();
    private Button purchase;
    private java.util.UUID pendingRequest;
    private final boolean robinBusy;
    private final boolean phonePrices;

    public void awaitingPurchase(java.util.UUID request) {
        pending = true;
        pendingRequest = request;
    }

    public CarpenterMenuScreen(OpenCarpenterMenuPayload payload) {
        super(ui("catalog"), null);
        phonePrices = payload.phonePrices();
        builder = payload.builder();
        catalogOffers = payload.blueprints();
        var pages = new java.util.ArrayList<CarpenterBlueprint>();
        for (var offer : catalogOffers) {
            String group = styleGroup(offer);
            if (group.isEmpty()) pages.add(offer);
            else {
                var styles = styleGroups.computeIfAbsent(group,key -> new java.util.ArrayList<>());
                if (styles.isEmpty()) pages.add(offer);
                styles.add(offer);
            }
        }
        blueprints = List.copyOf(pages);
        playerMoney = payload.playerMoney();
        catalogRevision = payload.catalogRevision();
        robinBusy = payload.robinBusy();
    }

    public void resumeChoices() {
        pending = false;
        awaitingRoutes = false;
    }

    public void updateMoney(int money) {
        playerMoney = money;
    }

    public void onPurchaseResult(CarpenterPurchaseResultPayload result) {
        if (!pending || !result.requestId().equals(pendingRequest)) return;
        resumeChoices();
        var bp = current();
        var delivered = ResourceLocation.tryParse(result.resultItemId());
        if (result.success() && bp != null && bp.resultItemId().equals(result.resultItemId()) && delivered != null
                && BuiltInRegistries.ITEM.get(delivered) instanceof com.stardew.craft.building.runtime.BuildingUpgradePermitItem)
            deliveredPermits.add(bp.id());
        playerMoney = result.newMoney();
        relayout();
    }

    /** A delayed choice response must not reopen an abandoned catalog or target another selection. */
    public void openChoices(OpenBuildingRoutesPayload offer) {
        if (!awaitingRoutes || !offer.requestId().equals(pendingRequest) || offer.revision() != catalogRevision
                || !offer.family().toString().equals(requestedBlueprint)) return;
        var blueprint = catalogOffers.stream().filter(b -> b.id().equals(requestedBlueprint)).findFirst().orElse(null);
        if (blueprint == null) return;
        awaitingRoutes = false;
        minecraft.setScreen(new BuildingRoutesScreen(offer, this, blueprint));
    }

    @Override
    public void onClose() {
        awaitingRoutes = false;
        if (phonePrices) com.stardew.craft.telephone.GuildPhoneMenu.hangUp();
        super.onClose();
    }

    private CarpenterBlueprint current() {
        if (blueprints.isEmpty()) return null;
        var page = blueprints.get(selected);
        var styles = styleGroups.get(styleGroup(page));
        return styles == null ? page : styles.get(cabinStyle);
    }

    private static String styleGroup(CarpenterBlueprint bp) {
        String home = bp.presentation().getString("AppearanceHouse");
        if (!home.isEmpty()) return home;
        return com.stardew.craft.building.runtime.UtilityBuildings.authoredCabin(ResourceLocation.tryParse(bp.id())) ? "construction" : "";
    }

    private boolean hasPermit(CarpenterBlueprint bp) {
        return !phonePrices && (bp.presentation().getBoolean("PermitCarried") || deliveredPermits.contains(bp.id()));
    }

    private static boolean route(CarpenterBlueprint bp) {
        return bp.presentation().getBoolean("ChooseRoute");
    }

    /** Y where the price row starts: below the description, never above the original +72. */
    private int priceY(CarpenterBlueprint bp) {
        int tw = SdvCarpenterFrame.descTextWidth();
        int y = oy() + SdvCarpenterFrame.DESC_Y + 6 + wrappedHeight(bp.description(), tw) + 4;
        if (bp.presentation().getInt("Capacity") > 0) y += lineHeight() + 2;
        int latest = oy() + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4 - (route(bp) ? 29 : 17) - 17;
        return Math.min(latest, Math.max(oy() + 72, y));
    }

    private int materialsTop(CarpenterBlueprint bp) {
        return priceY(bp) + (route(bp) ? 29 : 17);
    }

    private int materialsPerPage(CarpenterBlueprint bp) {
        return Math.max(1, (oy() + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4 - materialsTop(bp)) / 17);
    }

    private void changeCabinStyle(int delta) {
        cabinStyle = Math.floorMod(cabinStyle + delta,styleGroups.get(styleGroup(current())).size());
        relayout();
    }

    private void step(int delta) {
        if (pending || blueprints.size() < 2) return;
        selected = Math.floorMod(selected + delta, blueprints.size());
        cabinStyle = 0;
        materialsPage = 0;
        relayout();
    }

    @Override
    protected void layout() {
        selected = blueprints.isEmpty() ? 0 : com.stardew.craft.port.PortJava.clamp(selected, 0, blueprints.size() - 1);
        int ox = ox(), oy = oy();
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, !pending && blueprints.size() > 1, () -> step(-1));
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, !pending && blueprints.size() > 1, () -> step(1));
        rowButton(Component.translatable("gui.cancel"), 0, SdvFarmArt.CANCEL, this::onClose);
        purchase = null;
        var bp = current();
        if (bp == null) return;
        if (styleGroups.getOrDefault(styleGroup(bp),List.of()).size()>1) {
            int y = oy + SdvCarpenterFrame.VIEW_Y + SdvCarpenterFrame.VIEW_H - 19;
            arrow(false,ox + SdvCarpenterFrame.VIEW_X + 3,y,!pending,() -> changeCabinStyle(-1));
            arrow(true,ox + SdvCarpenterFrame.VIEW_X + SdvCarpenterFrame.VIEW_W - 19,y,!pending,() -> changeCabinStyle(1));
        }
        if (hasPermit(bp)) return;
        var materials = FarmMaterialCosts.combined(bp.materials());
        int perPage = materialsPerPage(bp), pages = Math.max(1, (materials.size() + perPage - 1) / perPage);
        materialsPage = com.stardew.craft.port.PortJava.clamp(materialsPage, 0, pages - 1);
        if (pages > 1) {
            int ax = SdvCarpenterFrame.descRight(ox) - 15;
            scrollArrow(false, ax, materialsTop(bp) - 2, materialsPage > 0, () -> {
                materialsPage--;
                relayout();
            });
            scrollArrow(true, ax, oy + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 16, materialsPage + 1 < pages, () -> {
                materialsPage++;
                relayout();
            });
        }
        if (phonePrices) return;
        if (bp.presentation().contains("StoredChest")) {
            var pos = net.minecraft.core.BlockPos.of(bp.presentation().getLong("StoredChest"));
            var item = BuiltInRegistries.ITEM.get(new ResourceLocation(bp.presentation().getString("StoredItem")));
            var stored = Component.translatable("building.stardewcraft.stored");
            textButton(stored, SdvCarpenterFrame.descTextX(ox), oy + SdvCarpenterFrame.ROW_Y,
                    SdvCarpenterFrame.descTextWidth() - 38, 16, () -> minecraft.setScreen(
                            new SdvConfirmScreen(this, stored, List.of(item.getDescription(),
                                    Component.translatable("building.stardewcraft.stored_hint"),
                                    Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ())),
                                    null, true, () -> com.stardew.craft.client.render.ClientStarterChestState.setHintPos(pos))))
                    .active = !pending;
        }
        String replacement = bp.presentation().getString("ReplacementAction");
        Component label;
        if (pending) label = ui("requesting");
        else if (!replacement.isEmpty()) label = Component.translatable("building.stardewcraft.reissue");
        else if (bp.presentation().contains("AppearanceHouse")) label = Component.translatable("gui.done");
        else label = ui(route(bp) ? "choose_route" : "purchase");
        purchase = rowButton(label, 1, SdvFarmArt.BUILD, () -> {
            if (pending) return;
            pending = true;
            awaitingRoutes = route(bp);
            requestedBlueprint = bp.id();
            pendingRequest = java.util.UUID.randomUUID();
            relayout();
            PacketDistributor.sendToServer(new CarpenterPurchasePayload(builder, catalogOffers.indexOf(bp), replacement.isEmpty() ? bp.id() : replacement, catalogRevision, pendingRequest));
        });
        updatePurchase();
    }

    private void updatePurchase() {
        var bp = current();
        if (purchase == null || bp == null) return;
        // A route-capable entry may still be self-built; every direct Robin route
        // (including upgrades and pond prefabs) must wait for the current order.
        boolean blocked = robinBusy && !bp.presentation().contains("ReplacementAction") && !bp.presentation().contains("AppearanceHouse") && (bp.isUpgrade() || !route(bp));
        purchase.active = !pending && !blocked
                && (route(bp) || playerMoney >= bp.cost() && FarmMaterialCosts.available(bp.materials()));
        disabledReason(purchase, pending ? ui("requesting") : blocked
                ? Component.translatable("building.stardewcraft.robin_busy")
                : Component.translatable(playerMoney < bp.cost() ? "livestock.stardewcraft.money"
                        : "stardewcraft.workbench.need_materials"));
    }

    @Override
    public void tick() {
        updatePurchase();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (dy != 0 && mx < ox() + SdvCarpenterFrame.DESC_X) {
            step(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    private static String artId(CarpenterBlueprint bp) {
        var presentation = bp.presentation();
        String family = presentation.getString("ArtFamily");
        int tier = presentation.getInt("Tier");
        return family.isEmpty() ? bp.id() : family + (tier > 1 ? "_upgrade_" + tier : "");
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        SdvFarmArt.moneyBox(g, width - 73, 8, playerMoney);
        var bp = current();
        if (bp == null) {
            SdvCarpenterFrame.paintViewer(g, ox, oy, null);
            SdvCarpenterFrame.paintDescription(g, ox, oy, title);
            paragraph(g, Component.translatable("building.stardewcraft.no_prefabs"), tx, oy + 26, tw, oy + 136, TEXT);
            return;
        }
        SdvCarpenterFrame.paintViewer(g, ox, oy, null);
        int vx = ox + SdvCarpenterFrame.VIEW_X + 3, vy = oy + SdvCarpenterFrame.VIEW_Y + 3;
        int vw = SdvCarpenterFrame.VIEW_W - 6, vh = SdvCarpenterFrame.VIEW_H - 6;
        if (!SdvFarmArt.building(g, artId(bp), vx, vy, vw, vh)) {
            var id = ResourceLocation.tryParse(bp.resultItemId());
            if (id != null) {
                g.pose().pushPose();
                g.pose().translate(vx + vw / 2 - 32, vy + vh / 2 - 32, 0);
                g.pose().scale(4, 4, 1);
                g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)), 0, 0);
                g.pose().popPose();
            }
        }
        if (bp.isUpgrade()) SdvFarmArt.UPGRADE.draw(g, ox + 88, oy + 2);
        SdvCarpenterFrame.paintDescription(g, ox, oy, bp.displayName());
        if (hasPermit(bp)) {
            var permit = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(bp.resultItemId())));
            int top = oy + SdvCarpenterFrame.DESC_Y + 6;
            int bottom = oy + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4;
            item(g, permit, tx, top);
            label(g, permit.getHoverName(), tx + 20, top + 4, tw - 20, TEXT);
            int next = paragraph(g, Component.translatable("building.stardewcraft.permit_carried"), tx, top + 22, tw, bottom, TEXT);
            next = paragraph(g, Component.translatable("building.stardewcraft.upgrade_hint"), tx, next + 5, tw, bottom, MUTED);
            int capacity = bp.presentation().getInt("Capacity");
            if (capacity > 0 && next + 4 + lineHeight() <= bottom)
                label(g, Component.translatable("gui.stardew_craft.animal_manager.target_capacity", capacity), tx, next + 4, tw, MUTED);
            SdvCarpenterFrame.paintPage(g, ox, oy, selected, blueprints.size());
            return;
        }
        int ty = paragraph(g, bp.description(), tx, oy + SdvCarpenterFrame.DESC_Y + 6, tw, priceY(bp) - 2, TEXT);
        var details = bp.presentation();
        if (details.getInt("Capacity") > 0)
            label(g, Component.translatable("gui.stardew_craft.animal_manager.target_capacity", details.getInt("Capacity")), tx, ty, tw, MUTED);
        int py = priceY(bp);
        if (route(bp)) {
            label(g, ui("robin_build"), tx, py + 1, tw - 70, TEXT);
            SdvFarmArt.money(g, bp.cost(), SdvCarpenterFrame.descRight(ox) - 66, py, playerMoney >= bp.cost() ? TEXT : RED);
            label(g, ui("self_build"), tx, py + 15, tw - 70, TEXT);
            SdvFarmArt.money(g, details.getInt("ManagerPrice"), SdvCarpenterFrame.descRight(ox) - 66, py + 14,
                    playerMoney >= details.getInt("ManagerPrice") ? TEXT : RED);
        } else SdvFarmArt.money(g, bp.cost(), tx - 2, py, playerMoney >= bp.cost() ? TEXT : RED);
        var materials = FarmMaterialCosts.combined(bp.materials());
        int perPage = materialsPerPage(bp), my = materialsTop(bp);
        for (int i = materialsPage * perPage; i < Math.min(materials.size(), (materialsPage + 1) * perPage); i++) {
            var material = materials.get(i);
            var stack = FarmMaterialCosts.stack(material);
            int owned = FarmMaterialCosts.owned(material), rowY = my + (i - materialsPage * perPage) * 17;
            item(g, stack, tx - 2, rowY);
            Component count = Component.literal(owned + "/" + material.count());
            int cw = font.width(count);
            label(g, stack.isEmpty() ? Component.literal(material.itemId()) : stack.getHoverName(), tx + 18, rowY + 4,
                    tw - 18 - cw - 20, owned >= material.count() ? TEXT : RED);
            SdvFarmArt.text(g, count, SdvCarpenterFrame.descRight(ox) - 20 - cw, rowY + 4, owned >= material.count() ? TEXT : RED);
        }
        SdvCarpenterFrame.paintPage(g, ox, oy, selected, blueprints.size());
    }
}
