package com.stardew.craft.event;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.crop.RiceCropBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.greenhouse.GreenhouseManager;
import com.stardew.craft.gingerisland.IslandFarmhouse;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * 处理下雨时耕地自动湿润。
 * 每 100 tick（5秒）扫一次玩家附近耕地，雨天强制 moisture=7。
 * 保证离开再回来时耕地也能即时变湿。
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public class FarmlandMoistureHandler {
    
    private static final int RADIUS = 32; // 玩家周围32格
    private static final int SCAN_INTERVAL = 100; // 每100tick扫一次（5秒）
    private static int tickCounter = 0;
    
    /**
     * 定期检查并湿润玩家附近的耕地
     */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        
        // 只在星露谷维度处理
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)) {
            return;
        }
        if (com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(level)) {
            return;
        }
        
        // 低频执行：每 100 tick（5秒）扫一次
        tickCounter++;
        if (tickCounter < SCAN_INTERVAL) {
            return;
        }
        tickCounter = 0;

        maintainRicePaddies(level);
        
        // 获取当前天气
        String weather = WeatherManager.getCurrentWeather(level);
        boolean isRaining = "Rain".equals(weather) || "Storm".equals(weather);
        
        // 如果不是雨天，不处理
        if (!isRaining) {
            return;
        }
        
        // 遍历所有玩家，湿润其周围的耕地
        for (ServerPlayer player : level.players()) {
            moistenFarmlandAroundPlayer(level, player);
        }
    }

    /** Keep loaded rice paddies visibly and mechanically watered between day transitions. */
    private static void maintainRicePaddies(ServerLevel level) {
        for (net.minecraft.core.GlobalPos tracked : CropGrowthManager.get(level).getAllCropPositions()) {
            if (tracked.dimension() != level.dimension() || !level.isLoaded(tracked.pos())) {
                continue;
            }
            BlockPos cropPos = tracked.pos();
            BlockState crop = level.getBlockState(cropPos);
            if (crop.getBlock() instanceof RiceCropBlock
                    && (!crop.hasProperty(RiceCropBlock.HALF)
                    || crop.getValue(RiceCropBlock.HALF)
                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)) {
                RiceCropBlock.keepPaddySoilWatered(level, cropPos);
            }
        }
    }
    
    /**
     * 湿润玩家周围的耕地
     */
    @SuppressWarnings("null")
    private static void moistenFarmlandAroundPlayer(ServerLevel level, ServerPlayer player) {
        BlockPos playerPos = player.blockPosition();
        BlockPos.MutableBlockPos checkPos = new BlockPos.MutableBlockPos();
        // Farmland is always at surface level — only check Y-2 to Y+2 (5 layers instead of 9)
        // and step by 1 (need full coverage for farmland)
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = -2; y <= 2; y++) {
                    checkPos.set(playerPos.getX() + x, playerPos.getY() + y, playerPos.getZ() + z);
                    BlockState state = level.getBlockState(checkPos);
                    
                    if (state.getBlock() instanceof FarmBlock) waterFromRain(level, checkPos, state);
                }
            }
        }
    }

    public static void waterFromRain(ServerLevel level, BlockPos pos, BlockState farmland) {
        if (farmland.getValue(BlockStateProperties.MOISTURE) < 7
                && !GreenhouseManager.sheltersFromRain(level, pos)
                // Island-instance copies compare in authored coordinates; the translation is zero elsewhere.
                && !IslandFarmhouse.roomBounds(pos.subtract(
                        com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, pos)))
                && WeatherManager.isRaining(level, pos)) {
            level.setBlock(pos, farmland.setValue(BlockStateProperties.MOISTURE, 7), 2);
        }
    }
}
