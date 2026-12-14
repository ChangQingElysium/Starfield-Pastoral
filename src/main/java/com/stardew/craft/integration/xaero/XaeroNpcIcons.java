package com.stardew.craft.integration.xaero;

import com.stardew.craft.npc.NpcIds;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.data.NpcModelOwnership;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Xaero's Minimap variant method named by stardew_npc.json. Residents change texture with every outfit
 * and activity (winter, beach, sleeping, a violin), so the icon follows the resident, not the texture.
 */
public final class XaeroNpcIcons {
    private XaeroNpcIcons() {}

    public static Object variant(ResourceLocation texture, EntityRenderer<?> renderer, Entity entity) {
        return entity instanceof StardewNpcEntity npc ? "stardewcraft:" + NpcIds.withoutModNamespace(npc.getNpcId()) : "default";
    }
}
