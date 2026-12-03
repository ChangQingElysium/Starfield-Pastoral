package com.stardew.craft.client.interior;

import com.stardew.craft.mixin.StardewCraftMixinPlugin;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TownDoorRendererVersionTest {
    @Test void acceptsTheOriginalRenderersAndTheSheppherdValleyForkPair() {
        assertTrue(StardewCraftMixinPlugin.isAuditedTownDoorVersion("embeddium", "0.3.31+mc1.20.1"));
        assertTrue(StardewCraftMixinPlugin.isAuditedTownDoorVersion("oculus", "1.8.0"));
        assertTrue(StardewCraftMixinPlugin.isAuditedTownDoorVersion("embeddium", "0.3.32-beta.118-dirty+mc1.20.1"));
        assertTrue(StardewCraftMixinPlugin.isAuditedTownDoorVersion("oculus", "1.8.9"));
    }

    @Test void doesNotEnableHooksForUnreviewedVersionsOrAliases() {
        assertFalse(StardewCraftMixinPlugin.isAuditedTownDoorVersion("embeddium", "0.3.32-beta.119-dirty+mc1.20.1"));
        assertFalse(StardewCraftMixinPlugin.isAuditedTownDoorVersion("embeddium", "0.3.31+mc1.20.1-fork"));
        assertFalse(StardewCraftMixinPlugin.isAuditedTownDoorVersion("oculus", "1.8.90"));
        assertFalse(StardewCraftMixinPlugin.isAuditedTownDoorVersion("oculus", "1.8.8"));
        assertFalse(StardewCraftMixinPlugin.isAuditedTownDoorVersion("iris", "1.8.9"));
        assertFalse(StardewCraftMixinPlugin.isAuditedTownDoorVersion("rubidium", "0.7.1"));
    }
}
