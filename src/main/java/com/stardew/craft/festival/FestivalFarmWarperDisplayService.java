package com.stardew.craft.festival;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FestivalFarmWarperDisplayService {
    private static final double DISPLAY_SCAN_RADIUS = 2.0D;

    private FestivalFarmWarperDisplayService() {
    }

    public static void spawn(ServerLevel level, String markerTag, Vec3 position) {
        if (level == null || markerTag == null || markerTag.isBlank() || position == null) {
            return;
        }
        var existing = level.getEntitiesOfClass(Display.ItemDisplay.class, displayBounds(position),
            entity -> entity.getTags().contains(markerTag));
        if (!existing.isEmpty()) {
            for (Display.ItemDisplay display : existing) {
                if (display.getSlot(0).get().isEmpty()) {
                    display.getSlot(0).set(new ItemStack(ModItems.WARP_TOTEM_FARM.get()));
                }
            }
            return;
        }
        String snbt = "{id:\"minecraft:item_display\",NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:[\""
            + markerTag + "\"],Pos:[" + position.x + "d," + position.y + "d," + position.z + "d],"
            + "transformation:{left_rotation:[0.0f,0.0f,0.0f,1.0f],right_rotation:[0.0f,0.0f,0.0f,1.0f],"
            + "scale:[1.6f,1.6f,1.6f],translation:[0.0f,0.0f,0.0f]}}";
        try {
            Entity entity = EntityType.loadEntityRecursive(TagParser.parseTag(snbt), level, value -> value);
            if (entity instanceof Display.ItemDisplay display) {
                display.getSlot(0).set(new ItemStack(ModItems.WARP_TOTEM_FARM.get()));
                level.addFreshEntity(display);
            }
        } catch (Exception exception) {
            StardewCraft.LOGGER.error("[FESTIVAL_WARPER] Failed to spawn farm warper item display", exception);
        }
    }

    public static void remove(ServerLevel level, String markerTag, Vec3 position) {
        if (level == null || markerTag == null || markerTag.isBlank() || position == null) {
            return;
        }
        for (Display.ItemDisplay display : level.getEntitiesOfClass(
            Display.ItemDisplay.class,
            displayBounds(position),
            entity -> entity.getTags().contains(markerTag)
        )) {
            display.discard();
        }
    }

    private static AABB displayBounds(Vec3 position) {
        return new AABB(
            position.x - DISPLAY_SCAN_RADIUS,
            position.y - DISPLAY_SCAN_RADIUS,
            position.z - DISPLAY_SCAN_RADIUS,
            position.x + DISPLAY_SCAN_RADIUS,
            position.y + DISPLAY_SCAN_RADIUS,
            position.z + DISPLAY_SCAN_RADIUS
        );
    }
}
