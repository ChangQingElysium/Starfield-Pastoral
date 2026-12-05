package com.stardew.craft.client.animal;

import com.stardew.craft.animal.runtime.LivestockManagePayload;
import com.stardew.craft.client.gui.FarmAnimalNames;
import com.stardew.craft.client.gui.FarmRenameScreen;
import com.stardew.craft.client.gui.common.sdv.SdvNamingScreen;
import com.stardew.craft.network.payload.IncubatorClaimSubmitPayload;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Keep the draft until this particular submission succeeds. Escape still defers naming. */
public final class LivestockNamingScreen extends SdvNamingScreen {
    private final BlockPos incubator;
    private final ResourceLocation dimension;
    private final UUID animal;
    private UUID pending;
    private Component error;
    private Component residence;

    public LivestockNamingScreen(CompoundTag data) {
        this(data, null);
    }

    LivestockNamingScreen(CompoundTag data, net.minecraft.client.gui.screens.Screen parent) {
        super(parent, Component.translatable("livestock.stardewcraft.name_required"), null, FarmAnimalNames::next,
                false, 32, null);
        residence = destination(data);
        incubator = data.contains("Position") ? BlockPos.of(data.getLong("Position")) : null;
        dimension = incubator == null ? null : new ResourceLocation(data.getString("Dimension"));
        animal = data.getUUID(incubator == null ? "Id" : "Receipt");
    }

    public static Component birthNotice(CompoundTag data) {
        String parentName = data.getString("BirthParent");
        return parentName.isBlank() ? Component.translatable("livestock.stardewcraft.name_required")
                : Component.translatable("stardewcraft.animal.pregnancy.birth_notification", parentName);
    }

    @Override public void onClose() {
        super.onClose();
        if (parent() instanceof LivestockManagementScreen list) list.refreshAfterNaming();
        if (parent() instanceof com.stardew.craft.client.gui.BuildingLedgerScreen ledger) ledger.returnFromAnimals();
    }

    private static Component destination(CompoundTag data) {
        var label = Component.empty();
        if (!data.getString("NameKey").isBlank()) label.append(Component.translatable(data.getString("NameKey")));
        if (!data.getString("BuildingName").isBlank()) {
            if (!label.getString().isEmpty()) label.append(" · ");
            label.append(data.getString("BuildingName"));
        }
        if (data.contains("Capacity")) {
            label.append("\n").append(Component.translatable("livestock.stardewcraft.occupancy",
                    data.getInt("Used"), data.getInt("Capacity")));
        }
        if (!data.getString("BirthParent").isBlank())
            return Component.empty().append(birthNotice(data)).append("\n").append(label);
        return label;
    }

    @Override protected boolean accepts(String text) { return FarmRenameScreen.valid(text); }
    @Override protected boolean submitting() { return pending != null; }
    @Override protected void draftChanged() { error = null; }
    @Override protected Component hint() {
        if (error == null) return residence;
        return residence.getString().isEmpty() ? error : Component.empty().append(error).append("\n").append(residence);
    }

    @Override protected void done(String name) {
        pending = UUID.randomUUID();
        editing(false);
        if (incubator != null) {
            PacketDistributor.sendToServer(new IncubatorClaimSubmitPayload(dimension, incubator, animal, pending, name));
        } else {
            PacketDistributor.sendToServer(new LivestockManagePayload(pending, animal, new UUID(0, 0), "birth", name));
        }
    }

    public void result(UUID request, String failure, CompoundTag details) {
        if (!request.equals(pending)) return;
        pending = null;
        if (failure.isEmpty() || failure.equals("livestock.stardewcraft.management_changed")) {
            onClose();
            return;
        }
        if (incubator != null) residence = destination(details);
        error = Component.translatable(failure).withStyle(net.minecraft.ChatFormatting.RED);
        editing(true);
    }
}
