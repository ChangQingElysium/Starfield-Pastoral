package com.stardew.craft.shop;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Per-world merchant identity and packaged camp migration. */
public final class CamelMerchantManager extends SavedData {
    static final String DATA_NAME = "stardew_camel_merchant";

    private UUID villagerUuid;
    private boolean campInstalled;
    Boolean lastDark;

    boolean campInstalled() { return campInstalled; }

    void markCampInstalled() {
        campInstalled = true;
        setDirty();
    }

    public static CamelMerchantManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(CamelMerchantManager::new, CamelMerchantManager::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(CamelMerchantManager::new, CamelMerchantManager::load)),
            DATA_NAME
        );
    }

    public UUID getVillagerUuid() {
        return villagerUuid;
    }

    public void setVillagerUuid(UUID uuid) {
        this.villagerUuid = uuid;
        setDirty();
    }

    public void clear() {
        if (villagerUuid != null) {
            this.villagerUuid = null;
            setDirty();
        }
    }

    public static CamelMerchantManager load(CompoundTag tag, HolderLookup.Provider provider) {
        CamelMerchantManager m = new CamelMerchantManager();
        m.campInstalled = tag.getBoolean("CampInstalled");
        if (tag.hasUUID("VillagerUUID")) {
            m.villagerUuid = tag.getUUID("VillagerUUID");
        }
        return m;
    }

    @Override
    @SuppressWarnings("null")
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("CampInstalled", campInstalled);
        if (villagerUuid != null) {
            tag.putUUID("VillagerUUID", villagerUuid);
        }
        return tag;
    }
}
