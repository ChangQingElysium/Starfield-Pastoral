package com.stardew.craft.manager;

import com.stardew.craft.api.v1.economy.StardewCurrencies;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.common.util.TriState;
import com.stardew.craft.port.net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Forest.DayUpdate at (52,98); the west bank immediately before the river drops. */
@EventBusSubscriber(modid = "stardewcraft")
public final class SpringForestGoldPot extends Block implements PortBlockInteraction {
    public static final BlockPos BANK = new BlockPos(-135, 64, 133);
    private static final VoxelShape BODY = Block.box(0, 0, 1, 16, 10, 15);

    public SpringForestGoldPot() {
        super(Properties.of().sound(SoundType.METAL).noOcclusion().strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BODY;
    }

    public static boolean isPotDay(int season, int day) {
        return season == 0 && day == 17;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == ModDimensions.STARDEW_VALLEY
                && level.getGameTime() % 20 == 0 && level.hasChunkAt(BANK)) {
            var time = StardewTimeManager.get();
            reconcile(level, BANK, time.getCurrentSeason(), time.getCurrentDay(), time.getCurrentYear());
        }
    }

    static void reconcile(ServerLevel level, BlockPos pos, int season, int day, int year) {
        var state = level.getBlockState(pos);
        if (!isPotDay(season, day)) {
            if (state.is(ModBlocks.SPRING_FOREST_GOLD_POT.get())) level.removeBlock(pos, false);
            return;
        }
        var receipt = level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(Visit.FACTORY), com.stardew.craft.port.PortSavedData.constructor(Visit.FACTORY), "stardewcraft_forest_gold_pot");
        if (receipt.year == year) return;
        // A blocked bank skips this year's pot, just as Forest.objects.TryAdd does.
        if (state.isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
            level.setBlockAndUpdate(pos, ModBlocks.SPRING_FOREST_GOLD_POT.get().defaultBlockState());
        }
        receipt.year = year;
        receipt.setDirty();
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            var time = StardewTimeManager.get();
            if (server.dimension() != ModDimensions.STARDEW_VALLEY || !BANK.equals(pos)
                    || !isPotDay(time.getCurrentSeason(), time.getCurrentDay()) || player.isSpectator()) return InteractionResult.PASS;
            openPot(server, pos, time.getCurrentYear());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void openPot(ServerLevel level, BlockPos pos, int year) {
        if (!level.getBlockState(pos).is(ModBlocks.SPRING_FOREST_GOLD_POT.get()) || !level.removeBlock(pos, false)) return;
        level.playSound(null, pos, ModSounds.HAMMER.get(), SoundSource.BLOCKS, 1, 1);
        level.playSound(null, pos, ModSounds.MONEY_DIAL.get(), SoundSource.BLOCKS, 1, 1);
        // Each coin is a separate pickup in Game1.createMultipleItemDebris.
        for (int i = 0; i < Math.min(100, 7 + year); i++) drop(level, pos, ModItems.FOREST_GOLD_COIN.toStack());
        drop(level, pos, ModItems.LEPRECHAUN_HAT.toStack());
        level.sendParticles(ParticleTypes.CRIT, pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5, 12, .3, .18, .3, .03);
    }

    private static void drop(ServerLevel level, BlockPos pos, net.minecraft.world.item.ItemStack stack) {
        var entity = new ItemEntity(level, pos.getX()+.5, pos.getY()+.55, pos.getZ()+.5, stack);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCoinPickup(ItemEntityPickupEvent.Pre event) {
        var coin = event.getItemEntity();
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isSpectator() || !coin.isAlive()
                || !coin.getItem().is(ModItems.FOREST_GOLD_COIN.get()) || coin.hasPickUpDelay()
                || event.canPickup() == TriState.FALSE || (com.stardew.craft.port.PortEntities.getTarget(coin) != null && !com.stardew.craft.port.PortEntities.getTarget(coin).equals(player.getUUID()))) return;
        event.setCanPickup(TriState.FALSE);
        var time = StardewTimeManager.get();
        boolean seasonal = isPotDay(time.getCurrentSeason(), time.getCurrentDay())
                && player.getZ() >= BANK.getZ() - 7
                && StardewLocations.find(player.serverLevel(), player.blockPosition())
                        .map(location -> location.id().getPath().equals("forest")).orElse(false);
        int value = seasonal ? 25 : 250;
        if (StardewCurrencies.deposit(StardewCurrencies.MONEY, player, (long)value * coin.getItem().getCount())) {
            coin.discard();
            player.playNotifySound(ModSounds.MONEY_DIAL.get(), SoundSource.PLAYERS, 1, 1);
        }
    }

    static final class Visit extends SavedData {
        static final com.stardew.craft.port.PortSavedData.Factory<Visit> FACTORY = new com.stardew.craft.port.PortSavedData.Factory<>(Visit::new, (tag, registries) -> {
            var visit = new Visit();
            visit.year = tag.getInt("Year");
            return visit;
        });
        int year = -1;
        @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
            tag.putInt("Year", year);
            return tag;
        }
    }
}
