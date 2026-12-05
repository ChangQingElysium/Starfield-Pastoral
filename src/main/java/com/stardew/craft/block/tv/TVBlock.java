package com.stardew.craft.block.tv;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.network.payload.OpenTVScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nonnull;

/**
 * TV block — extends MapDecorStaticBlock for standard multi-cell decor placement,
 * but adds right-click interaction to open the Stardew Valley TV interface.
 */
public class TVBlock extends MapDecorStaticBlock {

    public static final BooleanProperty SPORTS_BROADCAST = BooleanProperty.create("sports_broadcast");

    private final VoxelShape receiverShape;

    public TVBlock(Properties properties, String modelId) {
        this(properties, modelId, null);
    }

    private TVBlock(Properties properties, String modelId, VoxelShape shape) {
        super(properties, modelId);
        receiverShape = shape;
        registerDefaultState(defaultBlockState().setValue(SPORTS_BROADCAST, false));
    }

    // Include the recessed glass even where the rendered panel is only a plane.
    public static TVBlock floor(Properties properties) {
        return new TVBlock(properties, "stardewcraft:block/televisions/tv_1", Shapes.or(
                box(1, 0, 2, 15, 1, 10), box(0, 1, 1, 16, 14, 5),
                box(1, 1, 5, 15, 13, 10), box(2, 5, 10, 14, 10, 12.7)));
    }

    public static TVBlock plasma(Properties properties) {
        return new TVBlock(properties, "stardewcraft:block/televisions/tv_2", Shapes.or(
                box(-16, 3, 9, 16, 26, 11), box(-13, 6, 11, 13, 23, 12),
                box(-7, 3, 11, 7, 13, 14), box(-5, 2, 10, 5, 3, 13),
                box(-9, 1, 9, 9, 2, 14), box(-12, 0, 9, 12, 1, 14),
                box(-10, 0, 8, 10, 1, 15), box(-8, 0, 7, 8, 1, 16)));
    }

    @Override
    protected VoxelShape canonicalShape() {
        return receiverShape == null ? super.canonicalShape() : receiverShape;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SPORTS_BROADCAST);
    }

    @SuppressWarnings("null")
    @Override
    @Nonnull
    public InteractionResult useWithoutItem(@Nonnull BlockState state, @Nonnull Level level,
                                                @Nonnull BlockPos pos, @Nonnull Player player,
                                                @Nonnull BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        ServerLevel serverLevel = (ServerLevel) level;
        if (state.getValue(SPORTS_BROADCAST)) return InteractionResult.CONSUME;
        StardewTimeManager timeManager = StardewTimeManager.get();
        int currentDay = timeManager.getCurrentDay();
        int currentSeason = timeManager.getCurrentSeason();
        int currentYear = timeManager.getCurrentYear();
        int daysPlayed = (currentYear - 1) * 112 + currentSeason * 28 + currentDay;
        int dayOfWeek = (currentDay - 1) % 7; // 0=Mon ... 6=Sun

        String tomorrowWeather = WeatherManager.getTomorrowWeather(serverLevel);
        // Game1.getWeatherModificationsForDate: an active festival tomorrow overrides the forecast.
        if (currentDay < 28) {
            for (var festival : com.stardew.craft.festival.FestivalRegistry.activeFestivals()) {
                if (festival.isDate(currentSeason, currentDay + 1)) {
                    tomorrowWeather = "Festival:" + festival.id() + ":" + festival.locationKey()
                            + ":" + festival.startTime() + ":" + festival.endTime();
                    break;
                }
            }
        }

        double dailyLuck = PlayerStardewDataAPI.getDailyLuck(serverPlayer);

        // Resolve main block position (player may have clicked an extension part)
        BlockPos mainPos = findMainPos(level, pos, state);
        if (mainPos == null) mainPos = pos;

        // Build the payload with all channel data computed server-side
        OpenTVScreenPayload payload = TVChannelData.buildPayload(
                serverPlayer, daysPlayed, dayOfWeek, currentDay, currentSeason,
                tomorrowWeather, dailyLuck,
                mainPos.getX(), mainPos.getY(), mainPos.getZ());

        PacketDistributor.sendToPlayer(serverPlayer, payload);
        return InteractionResult.SUCCESS;
    }
}
