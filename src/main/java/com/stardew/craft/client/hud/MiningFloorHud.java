package com.stardew.craft.client.hud;

import com.stardew.craft.client.font.StardewFonts;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.Config;
import com.stardew.craft.gingerisland.VolcanoPassages;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModMiningDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;

/** Mine, Skull Cavern and volcano floor number: the original SpriteText floor scroll. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public class MiningFloorHud {
    
    private static final int SLOT_SIZE = 32;
    private static final ResourceLocation CURSORS = new ResourceLocation(
            StardewCraft.MODID, "textures/gui/cursors.png");
    
    // 客户端缓存的当前层数（由网络包同步）
    private static int currentFloor = 0;
    // Original MineShaft draws the skull only when mustKillAllMonstersToAdvance().
    private static boolean mustKillAllMonsters = false;
    
    /**
     * 更新客户端的层数显示
     */
    public static void setCurrentFloor(int floor) {
        setCurrentFloor(floor, false);
    }

    public static void setCurrentFloor(int floor, boolean mustKill) {
        currentFloor = floor;
        mustKillAllMonsters = mustKill;
    }

    public static int getCurrentFloor() {
        return currentFloor;
    }
    
    /**
     * 渲染层数 HUD
     */
    @SuppressWarnings("null")
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (mc.screen instanceof StardewHudLayoutEditorScreen) {
            return;
        }
        if (mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        
        if (mc.level.dimension() != ModMiningDimensions.STARDEW_MINING) {
            int volcano = VolcanoPassages.visibleDungeonFloor(mc.level, mc.player.blockPosition());
            if (volcano != 0) renderVolcanoNumber(event.getGuiGraphics(), volcano);
            return;
        }

        // Dynamically calculate floor based on player Z position!
        currentFloor = com.stardew.craft.mining.OrdinaryMineRuntime.floorAt(mc.player.blockPosition());
        if(currentFloor<0)return;

        
        int displayFloor = currentFloor > 120 ? currentFloor - 120 : currentFloor;
        renderFloorScroll(event.getGuiGraphics(), displayFloor, mineColor(currentFloor), mustKillAllMonsters);
    }

    /** MineShaft.drawAboveAlwaysFrontLayer: the SpriteText colour by getMineArea(), white on dark floors. */
    static int mineColor(int level) {
        int area = level > 120 ? 121 : level >= 80 ? 80 : level >= 40 ? 40 : level > 10 && level < 30 ? 10 : 0;
        boolean dark = level % 40 > 30 && area != 40;
        if (area == 0 || (dark && area != 121)) return 0xFFFFFFFF;  // SpriteText.color_White
        return switch (area) {
            case 10 -> 0xFF32CD32;   // color_Green (LimeGreen)
            case 40 -> 0xFF00FFFF;   // color_Cyan
            case 80 -> 0xFFFF0000;   // color_Red
            default -> 0xFF6E2BFF;   // color_Purple (110, 43, 255)
        };
    }

    private static void renderVolcanoNumber(GuiGraphics graphics, int floor) {
        renderFloorScroll(graphics, floor, 0xFFFF0000, false);
    }

    /**
     * SpriteText.drawString(..., drawBGScroll: 2): the dark-metal scroll (Cursors 327/330/333, 281, x17) behind
     * coloured SpriteText digits, centred in the movable HUD box. Floors that must be cleared of monsters add the Cursors
     * (192, 324, 7, 10) skull after the number.
     */
    private static void renderFloorScroll(GuiGraphics graphics, int floor, int color, boolean skull) {
        var placement = StardewHudLayout.current(Config.HudElement.MINING_FLOOR,
                graphics.guiWidth(), graphics.guiHeight());
        var font = StardewFonts.spriteTextColored();
        String number = Integer.toString(floor);
        int textWidth = font.width(number);
        int middle = textWidth + 1;
        int scrollWidth = 3 + middle + 3;
        int skullWidth = skull ? 9 : 0;
        int x = (SLOT_SIZE - scrollWidth - skullWidth) / 2;
        int y = (SLOT_SIZE - 17) / 2;
        graphics.pose().pushPose();
        graphics.pose().translate(placement.x(), placement.y(), 0);
        graphics.pose().scale(placement.scale(), placement.scale(), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(CURSORS, x, y, 3, 17, 327, 281, 3, 17, 704, 2256);
        graphics.blit(CURSORS, x + 3, y, middle, 17, 330, 281, 1, 17, 704, 2256);
        graphics.blit(CURSORS, x + 3 + middle, y, 3, 17, 333, 281, 3, 17, 704, 2256);
        graphics.drawString(font, number, x + 3, y + (17 - StardewFonts.lineHeight(font)) / 2, color, false);
        if (skull) {
            graphics.blit(CURSORS, x + scrollWidth + 2, y + 4, 7, 10, 192, 324, 7, 10, 704, 2256);
        }
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }
}
