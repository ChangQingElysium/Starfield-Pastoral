package com.stardew.craft.client.animal;

import com.stardew.craft.client.gui.FarmAnimalNames;
import com.stardew.craft.client.gui.FarmRenameScreen;
import com.stardew.craft.client.gui.common.sdv.SdvNamingScreen;
import com.stardew.craft.network.payload.IncubatorClaimSubmitPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Incubator hatch / newborn claim: NamingMenu with a random default name. ESC still means "name later". */
public final class LivestockNamingScreen extends SdvNamingScreen {
    private final BlockPos incubator;
    private final java.util.UUID newborn;

    public LivestockNamingScreen(BlockPos pos) {
        this(tag(pos));
    }

    public LivestockNamingScreen(java.util.UUID id) {
        this(tag(id));
    }

    private static CompoundTag tag(BlockPos pos) {
        var t = new CompoundTag();
        t.putLong("Position", pos.asLong());
        return t;
    }

    private static CompoundTag tag(java.util.UUID id) {
        var t = new CompoundTag();
        t.putUUID("Id", id);
        return t;
    }

    public LivestockNamingScreen(CompoundTag data) {
        super(null, Component.translatable("livestock.stardewcraft.name_required"), null, FarmAnimalNames::next,
                false, 32, hint(data));
        incubator = data.contains("Position") ? BlockPos.of(data.getLong("Position")) : null;
        newborn = data.hasUUID("Id") ? data.getUUID("Id") : null;
    }

    /** The destination building, when the server named one, stays visible under the box. */
    private static Component hint(CompoundTag data) {
        String building = data.getString("BuildingName");
        return building.isBlank() ? null : Component.literal(building);
    }

    @Override
    protected boolean accepts(String text) { return FarmRenameScreen.valid(text); }

    @Override
    protected void done(String name) {
        if (newborn == null) {
            PacketDistributor.sendToServer(new IncubatorClaimSubmitPayload(incubator, name));
        } else {
            PacketDistributor.sendToServer(new com.stardew.craft.animal.runtime.LivestockManagePayload(
                    newborn, newborn, new java.util.UUID(0, 0), "birth", name));
        }
        onClose();
    }
}
