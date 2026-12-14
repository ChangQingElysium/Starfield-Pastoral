package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

@SuppressWarnings("removal") // MinecraftForge 21.1 弃用 bus 参数，但功能仍正常
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ModKeyMappings {

    public static final String CATEGORY = "key.categories.stardewcraft";

    public static final KeyMapping SKILL_MINOR = new KeyMapping(
            "key.stardewcraft.skill_minor",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            CATEGORY
    );

    public static final KeyMapping SKILL_MAJOR = new KeyMapping(
            "key.stardewcraft.skill_major",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            CATEGORY
    );

    public static final KeyMapping EMOTE_WHEEL = new KeyMapping(
            "key.stardewcraft.emote_wheel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Y,
            CATEGORY
    );

    private static final IKeyConflictContext GAME_MENU_CONTEXT = new IKeyConflictContext() {
        @Override public boolean isActive() {
            var screen = Minecraft.getInstance().screen;
            return screen == null || screen instanceof AbstractContainerScreen<?>;
        }

        @Override public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME || other == KeyConflictContext.GUI;
        }
    };

    public static final KeyMapping GAME_MENU = new KeyMapping(
            "key.stardewcraft.game_menu",
            GAME_MENU_CONTEXT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );

    public static final KeyMapping QUEST_LOG = new KeyMapping(
            "key.stardewcraft.quest_log",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_U,
            CATEGORY
    );

    public static final KeyMapping CUTSCENE_SKIP = new KeyMapping(
            "key.stardewcraft.cutscene_skip",
            KeyConflictContext.UNIVERSAL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            CATEGORY
    );

    public static final KeyMapping BUILDING_ROTATE = new KeyMapping(
            "key.stardewcraft.building_rotate", new net.minecraftforge.client.settings.IKeyConflictContext() {
                @Override public boolean isActive() {
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    return mc.screen == null && mc.player != null && (mc.player.getMainHandItem().getItem() instanceof com.stardew.craft.building.runtime.BuildingBlueprintItem
                            || mc.player.getOffhandItem().getItem() instanceof com.stardew.craft.building.runtime.BuildingBlueprintItem);
                }
                @Override public boolean conflicts(net.minecraftforge.client.settings.IKeyConflictContext other) { return other == this; }
            },
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    private ModKeyMappings() {}

    public static boolean matchesGameMenuKey(int keyCode, int scanCode) {
        return ModKeyMappings.GAME_MENU.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode));
    }

    /**
     * Reads a configurable key without forwarding GLFW's invalid -1 value
     * when the player has explicitly left the mapping unbound.
     */
    public static boolean isDown(KeyMapping mapping) {
        return mapping != null && !mapping.isUnbound() && mapping.isDown();
    }

    @SuppressWarnings("null")
    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(SKILL_MINOR);
        event.register(SKILL_MAJOR);
        event.register(EMOTE_WHEEL);
        event.register(GAME_MENU);
        event.register(QUEST_LOG);
        event.register(CUTSCENE_SKIP);
        event.register(BUILDING_ROTATE);
    }
}
