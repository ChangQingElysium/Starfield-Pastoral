package com.stardew.craft.client.gui;

import com.stardew.craft.animal.runtime.LivestockUiData;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.client.building.BuildingPlacementPreview;
import com.stardew.craft.network.payload.BuildingLedgerActionPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;
import java.util.Locale;

/** Original carpenter frame with a contextual management column and a self-build checklist. */
public final class BuildingLedgerScreen extends SdvCarpenterScreen {
    private final CompoundTag data;
    private final BuildingRecord building;
    private boolean pending;
    private int page, checkTicks;
    private net.minecraft.client.gui.components.Button upgradePreview;

    private BuildingLedgerScreen(CompoundTag data, Screen parent) {
        super(BuildingRecord.load(data).title(), parent);
        this.data = data;
        building = BuildingRecord.load(data);
    }

    public static void show(CompoundTag data) {
        var mc = Minecraft.getInstance();
        if (data.hasUUID("ChangedSession")) {
            if (mc.screen instanceof BuildingLedgerScreen ledger && !ledger.pending
                    && ledger.data.getUUID("Session").equals(data.getUUID("ChangedSession"))) ledger.send("refresh");
            return;
        }
        Screen current = mc.screen;
        while (current != null && !(current instanceof BuildingLedgerScreen)) current = SdvFarmMenuScreen.parentOf(current);
        if (current == null) current = mc.screen;
        if (data.hasUUID("ReplySession") && (!(current instanceof BuildingLedgerScreen ledger)
                || !ledger.acceptsReply(data.getUUID("ReplySession")))) return;
        if (data.getBoolean("Close")) {
            if (current instanceof BuildingLedgerScreen) mc.setScreen(null);
            return;
        }
        var next = new BuildingLedgerScreen(data, current instanceof BuildingLedgerScreen old ? old.parent : null);
        if (current instanceof BuildingLedgerScreen old && old.building.id().equals(next.building.id())
                && old.data.getInt("Target") == data.getInt("Target")) next.page = old.page;
        mc.setScreen(next);
    }

    public UUID buildingId() {
        return building.id();
    }

    public boolean acceptsReply(java.util.UUID session) {
        return pending && data.getUUID("Session").equals(session);
    }

    public void returnFromAnimals() {
        pending = false;
        send("refresh");
    }

    private Component tr(String key, Object... args) {
        return Component.translatable("building.stardewcraft." + key, args);
    }

    private void send(String action) {
        send(action, "");
    }

    private void send(String action, String value) {
        if (pending) return;
        pending = true;
        relayout();
        PacketDistributor.sendToServer(new BuildingLedgerActionPayload(data.getUUID("Session"), action, value));
    }

    private boolean pond() {
        return com.stardew.craft.building.runtime.FishPondPrefabs.isPond(building.family());
    }

    private boolean cabin() {
        return com.stardew.craft.building.runtime.UtilityBuildings.isCabin(building.family());
    }

    private boolean slimeHutch() {
        return com.stardew.craft.building.runtime.UtilityBuildings.SLIME_HUTCH.equals(building.family());
    }

    private boolean stable() {
        return com.stardew.craft.building.runtime.UtilityBuildings.STABLE.equals(building.family());
    }

    private boolean silo() {
        return com.stardew.craft.building.runtime.UtilityBuildings.supported(building.family());
    }

    private boolean greenhouse() {
        return data.getBoolean("GreenhouseOnly");
    }

    private boolean hasSelfTarget() {
        return self() && data.contains("Target") && (building.phase() == BuildingRecord.Phase.WAITING
                || data.getInt("Target") > building.tier());
    }

    private Component selfAction() {
        return tr(building.phase() == BuildingRecord.Phase.WAITING ? "accept_build" : "accept_upgrade");
    }

    private boolean self() {
        return building.mode() == BuildingRecord.Mode.SELF_BUILT;
    }

    private boolean working() {
        return building.phase() == BuildingRecord.Phase.CONSTRUCTING || building.phase() == BuildingRecord.Phase.UPGRADING;
    }

    @Override
    public void tick() {
        super.tick();
        if (!pending && minecraft.screen == this && ++checkTicks >= 40) {
            checkTicks = 0;
            PacketDistributor.sendToServer(new BuildingLedgerActionPayload(data.getUUID("Session"), "check", ""));
        }
    }

    private boolean residents() {
        return !cabin() && !stable() && !slimeHutch() && !greenhouse() && !working() && !pond() && !silo() && !self();
    }

    private boolean facilities() {
        return !greenhouse() && !working() && !pond() && !silo() && self();
    }

    @Override
    protected boolean column() {
        return !greenhouse() || data.getBoolean("Moving");
    }

    private int listTop() {
        return oy() + SdvCarpenterFrame.DESC_Y + 6 + lineHeight() * 2 + 6;
    }

    /** AnimalPage portraits need 28-unit rows; facility items keep the 17-unit ingredient rows. */
    private int row() {
        return residents() ? 28 : 17;
    }

    private int perPage() {
        return Math.max(1, (oy() + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4 - listTop()) / row());
    }

    private int listSize() {
        return residents() ? data.getList("Animals", 10).size() : facilities() ? data.getList("Facilities", 10).size() : 0;
    }

    private void moveButton(int slot) {
        var button = rowButton(tr("move_building"), slot, SdvFarmArt.MOVE_BUILDING, () -> send("move"));
        button.active = !pending && data.getBoolean("CanMove") && !data.getBoolean("InventoryFull");
        if (data.getBoolean("CanMove") && data.getBoolean("InventoryFull")) disabledReason(button, tr("move_space"));
    }

    private Component moveStatus() {
        return data.getBoolean("OwnMove") ? ui("move_preserved") : tr("other_move");
    }

    private void doorButton(int slot) {
        boolean open = data.getBoolean("Outdoors");
        int outside = data.getInt("OutsideCount");
        var door = outside > 0 ? tr(open ? "close_with_outside" : "open_with_outside", outside)
                : tr(open ? "stop_grazing" : "start_grazing");
        columnButton(door, slot, () -> {
            if (open && outside > 0) confirmDoor(outside);
            else send("grazing");
        }).active = !pending;
    }

    private void rangeButton(int slot) {
        boolean visible = BuildingPlacementPreview.rangeVisible(building.claim().min(), building.claim().maxExclusive());
        columnButton(tr(visible ? "hide_range" : "show_range"), slot, this::toggleRange).active = !pending;
    }

    private void acceptButton(int slot) {
        var button = columnButton(selfAction(), slot, () -> send("accept"));
        button.active = !pending && data.getBoolean("CanAccept");
        if (!button.active) disabledReason(button, tr(data.getBoolean("Loaded") ? "finish_facilities" : "scan_pending"));
    }

    private Component occupancy() {
        return Component.translatable("livestock.stardewcraft.occupancy", data.getList("Animals", 10).size(), data.getInt("Capacity"));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (dy == 0 || listSize() <= perPage()) return super.mouseScrolled(mx, my, dy);
        page += dy < 0 ? 1 : -1;
        relayout();
        return true;
    }

    private void toggleRange() {
        BuildingPlacementPreview.toggleRange(building.claim().min(), building.claim().maxExclusive());
        onClose();
    }

    @Override
    protected void layout() {
        int ox = ox(), oy = oy();
        rowButton(Component.translatable("gui.back"), 0, SdvFarmArt.CANCEL, this::onClose);
        if (data.getBoolean("Moving")) {
            if (data.getBoolean("OwnMove")) {
                columnButton(tr("resume_move"), 0, () -> send("resume_move")).active = !pending;
                columnButton(tr("cancel_move"), 1, () -> send("cancel_move")).active = !pending;
            }
            columnButton(tr("recheck"), 2, () -> send("refresh")).active = !pending;
            return;
        }
        if (greenhouse()) {
            moveButton(1);
            return;
        }
        columnButton(tr("rename"), 0, () -> minecraft.setScreen(new FarmRenameScreen(this, tr("rename"), title.getString(),
                s -> send("rename", s)))).active = !pending;
        if (working()) {
            boolean upgrading = building.phase() == BuildingRecord.Phase.UPGRADING;
            if (upgrading) {
                columnButton(Component.translatable("livestock.stardewcraft.manage"), 1, () -> send("animals")).active = !pending;
                doorButton(2);
            }
            rangeButton(upgrading ? 3 : 1);
            columnButton(tr("recheck"), upgrading ? 4 : 2, () -> send("refresh")).active = !pending;
            if (data.contains("Obstruction")) {
                var pos = net.minecraft.core.BlockPos.of(data.getLong("Obstruction"));
                columnButton(tr("locate"), upgrading ? 5 : 3, () -> BuildingPlacementPreview.locate(
                        data.getCompound("UpgradePreview"), data.getString("ObstacleBlock"), java.util.List.of(pos)));
            }
            return;
        }
        rowButton(tr("demolish"), 1, SdvFarmArt.DEMOLISH, this::confirmDemolition).active = !pending && data.getBoolean("CanDemolish");
        moveButton(2);
        if (stable() || cabin() || slimeHutch()) {
            rangeButton(1);
            columnButton(Component.translatable("gui.stardew_craft.fish_pond_manager.refresh"), 2, () -> send("refresh")).active = !pending;
            return;
        }
        if (pond()) return;
        if (silo()) {
            if (self()) {
                rangeButton(1);
                if (building.phase() == BuildingRecord.Phase.WAITING)
                    acceptButton(3);
            }
            columnButton(Component.translatable("gui.stardew_craft.fish_pond_manager.refresh"), self() ? 2 : 1, () -> send("refresh")).active = !pending;
            return;
        }
        int total = listSize(), count = perPage();
        page = com.stardew.craft.port.PortJava.clamp(page, 0, Math.max(0, (total - 1) / count));
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, page > 0, () -> {
            page--;
            relayout();
        }).visible = total > count;
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, (page + 1) * count < total, () -> {
            page++;
            relayout();
        }).visible = total > count;
        boolean waiting = building.phase() == BuildingRecord.Phase.WAITING;
        if (!waiting) {
            columnButton(Component.translatable("livestock.stardewcraft.manage"), 1, () -> send("animals")).active = !pending;
            doorButton(2);
        }
        if (self()) {
            rangeButton(waiting ? 1 : 3);
            if (data.contains("EquipmentIssues"))
                columnButton(tr("equipment_check"), waiting ? 2 : 4, () -> minecraft.setScreen(new EquipmentScreen())).active = !pending;
            else columnButton(tr("recheck"), waiting ? 2 : 4, () -> send("refresh")).active = !pending;
            if (hasSelfTarget()) acceptButton(waiting ? 3 : 5);
            return;
        }
        if (data.getBoolean("CanUpgrade")) {
            boolean visible = BuildingPlacementPreview.upgradeVisible(building.id());
            upgradePreview = columnButton(tr(visible ? "hide_upgrade" : "preview_upgrade"), 5, () -> {
                if (visible) {
                    BuildingPlacementPreview.closeRanges();
                    onClose();
                } else send("preview");
            });
            upgradePreview.active = !pending;
        }
        rangeButton(3);
        columnButton(Component.translatable("gui.stardew_craft.fish_pond_manager.refresh"), 4, () -> send("refresh")).active = !pending;
        var animals = data.getList("Animals", 10);
        int tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        for (int i = page * count; i < Math.min(animals.size(), (page + 1) * count); i++) {
            var a = animals.getCompound(i);
            int ry = listTop() + (i - page * count) * row();
            tile(LivestockUiData.residentName(a), tx - 4, ry - 1, tw + 8, row(), () -> send("animals", a.getUUID("Id").toString()),
                    (g, b) -> paintResident(g, a, tx, ry, tw, b.isHoveredOrFocused())).active = !pending;
        }
    }

    private final class EquipmentScreen extends SdvFarmMenuScreen {
        private static final int WIDTH = 232;
        private final net.minecraft.nbt.ListTag issues = data.getList("EquipmentIssues", 10);
        private int index;

        EquipmentScreen() {
            super(BuildingLedgerScreen.this.tr("equipment_check"), BuildingLedgerScreen.this);
        }

        private Component reason(int i) {
            return tr("equipment_" + issues.getCompound(i).getString("Problem"));
        }

        @Override protected int preferredWidth() { return WIDTH; }

        @Override protected int preferredHeight() {
            int message = 0;
            for (int i = 0; i < issues.size(); i++)
                message = Math.max(message, wrappedHeight(reason(i), WIDTH - 28));
            return 78 + 2 * lineHeight() + message;
        }

        private void submit(String action, String target) {
            minecraft.setScreen(parent);
            send(action, target);
        }

        @Override protected void layout() {
            if (issues.size() > 1) {
                arrow(false, x + w - 86, y + 10, index > 0, () -> { index--; relayout(); });
                arrow(true, x + w - 30, y + 10, index + 1 < issues.size(), () -> { index++; relayout(); });
            }
            var issue = issues.getCompound(index);
            int by = y + h - 28;
            boolean repair = issue.getBoolean("Repairable");
            if (repair) textButton(tr("equipment_restore"), x + 14, by, 92, 16,
                    () -> submit("repair_equipment", Long.toString(issue.getLong("Base"))));
            textButton(tr("recheck"), x + (repair ? 110 : 14), by, repair ? 88 : 184, 16,
                    () -> submit("refresh", ""));
            setInitialFocus(iconButton(Component.translatable("gui.cancel"), x + w - 30, by, SdvFarmArt.CANCEL, this::onClose));
        }

        @Override protected void paint(GuiGraphics g) {
            SdvFarmArt.dialogueBox(g, x, y, w, h);
            label(g, title, x + 14, y + 13, w - 104, TEXT);
            if (issues.size() > 1)
                centered(g, Component.literal((index + 1) + "/" + issues.size()), x + w - 50, y + 13, 38, TEXT);
            var issue = issues.getCompound(index);
            var block = BuiltInRegistries.BLOCK.get(new ResourceLocation(issue.getString("Block")));
            var pos = net.minecraft.core.BlockPos.of(issue.getLong("Base"));
            item(g, new ItemStack(block), x + 14, y + 32);
            label(g, block.getName(), x + 36, y + 30, w - 50, TEXT);
            label(g, Component.literal(pos.toShortString()), x + 36, y + 32 + lineHeight(), w - 50, MUTED);
            paragraph(g, reason(index), x + 14, y + 38 + 2 * lineHeight(), w - 28, y + h - 28, RED);
        }
    }

    private void confirmDoor(int outside) {
        minecraft.setScreen(new SdvConfirmScreen(this, tr("stop_grazing"),
                java.util.List.of(tr("outside_count", outside)), tr("close_warning"), true,
                () -> send("grazing", "confirm_close"))
                .withExtra(Component.translatable("livestock.stardewcraft.manage"), () -> send("animals")));
    }

    private void confirmDemolition() {
        boolean occupied = !data.getList("Animals", 10).isEmpty();
        var details = new java.util.ArrayList<Component>();
        details.add(building.title());
        if (cabin() && data.contains("CabinResidentName")) details.add(tr("cabin_loses_home", data.getString("CabinResidentName")));
        details.add(tr(slimeHutch() ? "hutch_remove_confirm" : self() ? "demolish_self_confirm" : "demolish_prefab_confirm"));
        Component warning = occupied ? tr("demolish_animals") : self() && data.getBoolean("InventoryFull")
                ? Component.translatable("livestock.stardewcraft.inventory_full") : null;
        if (slimeHutch() && !data.getBoolean("HutchClear")) {
            warning = tr(data.contains("HutchPopulation") ? "demolish_hutch" : "scan_pending");
        }
        var screen = new SdvConfirmScreen(this, tr("demolish"), details,
                warning, warning == null, () -> send("demolish"))
                .withBuilding(SdvFarmArt.buildingArtId(building.family(), building.tier()));
        if (occupied) screen.withExtra(Component.translatable("livestock.stardewcraft.manage"), () -> send("animals"));
        minecraft.setScreen(screen);
    }

    private void paintResident(GuiGraphics g, CompoundTag a, int tx, int ry, int tw, boolean hovered) {
        if (hovered) SdvFarmArt.highlight(g, tx - 4, ry - 1, tw + 8, 28);
        SdvFarmArt.portrait(g, a, tx - 3, ry - 1, 34, 28, 1);
        label(g, LivestockUiData.residentName(a), tx + 33, ry + 9, tw - 33 - 44, TEXT);
        g.renderItem(new ItemStack(com.stardew.craft.item.ModItems.HAY.get()), tx + tw - 42, ry + 5);
        (a.getInt("Fullness") >= 200 ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, tx + tw - 26, ry + 9);
        com.stardew.craft.client.gui.common.CommonGuiTextures.drawAnimalPagePetStatus(g, tx + tw - 13, ry + 9, LivestockUiData.petStatus(a), 1, 0.8F);
        if (inside(tx + tw - 15, ry, 15, 26)) setHover(SdvAnimalPageList.petLabel(LivestockUiData.petStatus(a)));
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        int top = oy + SdvCarpenterFrame.DESC_Y + 6, bottom = oy + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4;
        if (greenhouse()) {
            SdvCarpenterFrame.paintViewer(g, ox, oy, null);
            g.pose().pushPose();
            g.pose().translate(ox + SdvCarpenterFrame.VIEW_X + 32, oy + 36, 0);
            g.pose().scale(4, 4, 1);
            g.renderItem(new ItemStack(com.stardew.craft.item.ModItems.GREENHOUSE_BLUEPRINT.get()), 0, 0);
            g.pose().popPose();
            SdvCarpenterFrame.paintDescription(g, ox, oy, building.title());
            paragraph(g, data.getBoolean("Moving") ? moveStatus() : tr("greenhouse_move_only"), tx, top, tw, bottom, TEXT);
            return;
        }
        SdvCarpenterFrame.paintViewer(g, ox, oy, SdvFarmArt.buildingArtId(building.family(), building.tier()));
        SdvCarpenterFrame.paintDescription(g, ox, oy, building.title());
        if (data.getBoolean("Moving")) {
            paragraph(g, moveStatus(), tx, top, tw, bottom, TEXT);
            return;
        }
        if (working()) {
            SdvFarmArt.CLOCK.draw(g, tx, top + 1);
            label(g, tr("phase." + building.phase().name().toLowerCase(Locale.ROOT)), tx + 12, top + 1, tw - 12, TEXT);
            if (data.contains("Obstruction")) {
                var pos = net.minecraft.core.BlockPos.of(data.getLong("Obstruction"));
                int ty = paragraph(g, tr("clear_upgrade"), tx, top + lineHeight() + 6, tw, bottom, RED) + 5;
                var id = ResourceLocation.tryParse(data.getString("ObstacleBlock"));
                if (id != null && BuiltInRegistries.BLOCK.containsKey(id) && !BuiltInRegistries.BLOCK.get(id).defaultBlockState().isAir()) {
                    label(g, BuiltInRegistries.BLOCK.get(id).getName(), tx, ty, tw, TEXT);
                    ty += lineHeight() + 2;
                }
                label(g, Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()), tx, ty, tw, TEXT);
            } else {
                int days = data.getInt("Days");
                paragraph(g, days == 0 ? tr("finishing") : tr("days_remaining", days),
                        tx, top + lineHeight() + 6, tw, bottom, TEXT);
            }
            return;
        }
        if (upgradePreview != null && upgradePreview.isHoveredOrFocused()) setHover(tr("upgrade_hint"));
        var heading = tr(self() ? "mode_self" : "mode_prefab").copy();
        if (silo() && self() && !data.getBoolean("Loaded")) {
            paragraph(g, tr("scan_pending"), tx, top, tw, bottom, RED);
            return;
        }
        if (silo() && self() && building.phase() == BuildingRecord.Phase.READY && data.getInt("Bricks") < 39)
            heading = tr("repair_first").copy();
        if (facilities() && building.phase() == BuildingRecord.Phase.READY) {
            heading = com.stardew.craft.api.v1.building.StardewBuildingFamilies.title(building.family(), building.tier())
                    .append(" · ").append(occupancy());
        } else if (self() && silo() && data.getBoolean("CanAccept")) heading.append(" · ").append(tr("ready_check"));
        label(g, heading, tx, top, tw, MUTED);
        int ty = top + lineHeight() + 4;
        if (cabin()) {
            var name = data.getString("CabinResidentName");
            int end = paragraph(g, name.isEmpty() ? tr("cabin_vacant") : tr("cabin_resident", name), tx, ty, tw, bottom, TEXT);
            if (!data.getBoolean("CanDemolish")) paragraph(g, tr("cabin_demolish_rule"), tx, end + 4, tw, bottom, MUTED);
            return;
        }
        if (slimeHutch()) {
            if (!data.contains("HutchPopulation")) {
                paragraph(g, Component.translatable("gui.stardewcraft.farm_mgmt.loading"), tx, ty, tw, bottom, MUTED);
                return;
            }
            int end = paragraph(g, Component.translatable("building.stardewcraft.hutch_population",
                    data.getInt("HutchPopulation"), data.getInt("HutchCapacity")), tx, ty, tw, bottom, TEXT);
            end = paragraph(g, Component.translatable("building.stardewcraft.hutch_water",
                    data.getInt("HutchWater")), tx, end + 4, tw, bottom, TEXT);
            paragraph(g, Component.translatable("building.stardewcraft.hutch_balls",
                    data.getInt("HutchBalls")), tx, end + 4, tw, bottom, TEXT);
            return;
        }
        if (stable()) {
            String horse = data.getString("HorseName");
            if (horse.isEmpty()) {
                paragraph(g, tr("stable_naming_hint"), tx, ty, tw, bottom, TEXT);
            } else {
                item(g, new ItemStack(net.minecraft.world.item.Items.SADDLE), tx, ty);
                label(g, Component.literal(horse), tx + 20, ty + 4, tw - 20, TEXT);
                String owner = data.getString("HorseOwner");
                if (!owner.isEmpty()) paragraph(g, Component.translatable("gui.stardewcraft.farm_browser.owner", owner),
                        tx, ty + 22, tw, bottom, MUTED);
            }
            return;
        }
        if (pond()) {
            var fish = ResourceLocation.tryParse(data.getString("PondFish"));
            if (fish != null && BuiltInRegistries.ITEM.containsKey(fish)) {
                var stack = new ItemStack(BuiltInRegistries.ITEM.get(fish));
                item(g, stack, tx, ty);
                label(g, stack.getHoverName(), tx + 20, ty + 4, tw - 20, TEXT);
                ty += 18;
                label(g, Component.translatable("gui.stardew_craft.fish_pond_manager.population", data.getInt("PondPopulation"),
                        data.getInt("PondCapacity")), tx, ty, tw, TEXT);
                ty += lineHeight() + 4;
            } else ty = paragraph(g, Component.translatable("gui.stardew_craft.fish_pond_manager.status_no_fish"), tx, ty, tw, bottom, TEXT) + 4;
            paragraph(g, Component.translatable("stardewcraft.robin.blueprint.fish_pond.desc"), tx, ty, tw, bottom, MUTED);
            return;
        }
        if (silo()) {
            int stored = data.getInt("Hay"), capacity = data.getInt("HayCapacity");
            item(g, new ItemStack(com.stardew.craft.item.ModItems.HAY.get()), tx, ty);
            label(g, Component.translatable("gui.stardew_craft.silo_manager.hay", stored, capacity), tx + 20, ty + 4, tw - 20, TEXT);
            ty = paragraph(g, Component.translatable("gui.stardew_craft.silo_manager.shared_hint"), tx, ty + 20, tw, bottom, MUTED) + 4;
            if (self()) {
                item(g, new ItemStack(net.minecraft.world.level.block.Blocks.BRICKS), tx, ty);
                SdvFarmArt.text(g, Component.literal(data.getInt("Bricks") + " / 39"), tx + 20, ty + 4, data.getInt("Bricks") == 39 ? TEXT : RED);
                paragraph(g, Component.translatable("gui.stardew_craft.silo_manager.build_hint"), tx, ty + 20, tw, bottom, MUTED);
            } else paragraph(g, tr("silo_storage_hint"), tx, ty, tw, bottom, MUTED);
            return;
        }
        int count = perPage(), total = listSize();
        if (self()) {
            if (!data.getBoolean("Loaded")) {
                paragraph(g, tr("scan_pending"), tx, ty, tw, bottom, RED);
                return;
            }
            Component goal;
            if (data.getBoolean("Repair")) goal = tr("repair_first");
            else if (!hasSelfTarget()) goal = tr("max_tier");
            else {
                var target = com.stardew.craft.api.v1.building.StardewBuildingFamilies.title(building.family(), data.getInt("Target"));
                goal = tr(data.getBoolean("CanAccept") ? "ready_check" : "check_goal").copy().append(" · ").append(target);
            }
            label(g, goal, tx, ty, tw, data.getBoolean("Repair") ? RED : TEXT);
            var list = data.getList("Facilities", 10);
            for (int i = page * count; i < Math.min(list.size(), (page + 1) * count); i++) {
                var row = list.getCompound(i);
                var id = ResourceLocation.tryParse(row.getString("Item"));
                if (id == null) continue;
                var stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
                int ry = listTop() + (i - page * count) * row();
                boolean met = row.getInt("Have") >= row.getInt("Need");
                Component amount = Component.literal(row.getInt("Have") + "/" + row.getInt("Need"));
                item(g, stack, tx - 2, ry - 1);
                label(g, stack.getHoverName(), tx + 18, ry + 3, tw - 18 - font.width(amount) - 14, TEXT);
                SdvFarmArt.text(g, amount, tx + tw - 12 - font.width(amount), ry + 3, met ? TEXT : RED);
                (met ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, tx + tw - 9, ry + 3);
            }
            int hint = listTop() + Math.min(count, total - page * count) * row() + 3;
            if (hint + lineHeight() <= bottom)
                paragraph(g, ui("facilities_in_range"), tx, hint, tw, bottom, MUTED);
        } else {
            label(g, occupancy(), tx, ty, tw, TEXT);
            if (data.getList("Animals", 10).isEmpty()) paragraph(g, tr("animals_empty"), tx, listTop(), tw, bottom, MUTED);
        }
        if (total > count) SdvCarpenterFrame.paintPage(g, ox, oy, page, (total + count - 1) / count);
    }
}
