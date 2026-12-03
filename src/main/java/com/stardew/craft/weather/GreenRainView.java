package com.stardew.craft.weather;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.gingerisland.IslandClimate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GreenRainView {
    private GreenRainView() {}

    public static boolean isActive(ClientLevel level, BlockPos pos) {
        return level != null && level.dimension() == ModDimensions.STARDEW_VALLEY
                && "GreenRain".equals(ClientWeatherCache.getCurrentWeather(level.dimension()))
                && !IslandClimate.contains(level.dimension(), pos) && !DesertConstants.isInDesertRegion(pos);
    }

    @SubscribeEvent
    public static void beforeHud(RenderGuiEvent.Pre event) {
        var client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        var pos = camera.getBlockPosition();
        if (!isActive(client.level, pos)) return;

        // Let warm light remain visible indoors. Skylight also softens the transition under eaves.
        int sky = client.level.getBrightness(LightLayer.SKY, pos);
        boolean indoors = com.stardew.craft.api.v1.world.StardewLocations.find(client.level, pos)
                .map(com.stardew.craft.api.v1.world.StardewLocation::indoor).orElse(false);
        int alpha = indoors ? 35 : 16 + 2 * sky;
        int tint = indoors ? 0x00A532 : 0x247858;
        var gui = event.getGuiGraphics();
        gui.fill(RenderType.guiOverlay(), 0, 0, gui.guiWidth(), gui.guiHeight(), alpha << 24 | tint);
        gui.flush();
    }
}
