package com.stardew.craft.block.decor;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.world.StructureLighting;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;

/** The dark pane in Furniture.timeToTurnOnLights doubles as the rainy pane. */
@EventBusSubscriber(modid = "stardewcraft")
public final class DaylightWindow {
    public static final BooleanProperty NIGHT = BooleanProperty.create("night");

    private DaylightWindow() {}

    public static boolean rainy(ServerLevel level, BlockPos pos) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY ? WeatherManager.isRaining(level, pos) : level.isRaining();
    }

    public static boolean dark(ServerLevel level, BlockPos pos) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) {
            long ticks = Math.floorMod(level.getDayTime(), 24000L);
            return rainy(level, pos) || ticks >= 13000 && ticks < 23000;
        }
        var clock = StardewTimeManager.get();
        int season = IslandClimate.seasonAt(level, pos, clock.getCurrentSeason());
        int dusk = season == 3 ? 15 : season == 2 ? 17 : 18;
        return rainy(level, pos) || clock.getCurrentTime() >= (dusk + 1) * 60;
    }

    public static void refresh(ServerLevel level, BlockPos pos, BlockState state) {
        boolean night = dark(level, pos);
        if (state.getValue(NIGHT) != night) level.setBlock(pos, state.setValue(NIGHT, night), Block.UPDATE_CLIENTS);
        level.scheduleTick(pos, state.getBlock(), 40);
    }

    @SubscribeEvent
    public static void enteredView(ChunkWatchEvent.Watch event) {
        var level = event.getLevel();
        var source = level.getChunkSource();
        var repairs = new HashSet<BlockPos>();
        // Pre-existing dwarf lamps were saved with zero block light. Reuse the chunk lighting pass.
        var dwarfLantern = GingerIslandBlocks.get(GingerIslandBlocks.DWARF_SHOP_LANTERN);
        event.getChunk().findBlocks(state -> state.is(dwarfLantern) || state.getBlock() instanceof MapDecorStaticBlock && state.hasProperty(NIGHT),
                (pos, state) -> {
                    if (state.hasProperty(NIGHT)) level.scheduleTick(pos.immutable(), state.getBlock(), 1);
                    int emission = state.getLightEmission(level, pos);
                    if (emission <= 0 || state.useShapeForLightOcclusion()) return;
                    boolean stale = level.getBrightness(LightLayer.BLOCK, pos) < emission;
                    for (var side : Direction.values()) {
                        var adjacent = pos.relative(side);
                        if (!level.isOutsideBuildHeight(adjacent) && source.getChunkNow(adjacent.getX() >> 4, adjacent.getZ() >> 4) != null
                                && level.isEmptyBlock(adjacent) && level.getBrightness(LightLayer.BLOCK, adjacent) < emission - 1) {
                            repairs.add(adjacent);
                            stale = true;
                        }
                    }
                    if (stale) repairs.add(pos.immutable());
                });
        if (!repairs.isEmpty()) {
            repairs.forEach(source.getLightEngine()::checkBlock);
            StructureLighting.afterPlacement(level, java.util.stream.Stream.of(event.getPos()));
        }
    }
}
