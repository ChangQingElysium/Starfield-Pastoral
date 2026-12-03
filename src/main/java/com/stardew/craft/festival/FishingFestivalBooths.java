package com.stardew.craft.festival;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.festival.squid.SquidFestService;
import com.stardew.craft.festival.trout.TroutDerbyService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.function.Consumer;

/** The four front table blocks in each festival schematic share the original booth action. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public enum FishingFestivalBooths {
    TROUT(TroutDerbyService.FESTIVAL_ID, new BlockPos(-143, 64, 87), TroutDerbyService::openBoothQuestion),
    SQUID(SquidFestService.FESTIVAL_ID, new BlockPos(30, 60, 100), SquidFestService::openBoothQuestion);

    private final String festival;
    private final BlockPos west;
    private final Consumer<ServerPlayer> open;

    FishingFestivalBooths(String festival, BlockPos west, Consumer<ServerPlayer> open) {
        this.festival = festival;
        this.west = west;
        this.open = open;
    }

    public BlockPos westEnd() {
        return west;
    }

    public boolean atFront(ServerPlayer player) {
        return player.getZ() >= west.getZ() + 1 && player.getX() >= west.getX()
                && player.getX() < west.getX() + 4;
    }

    public void open(ServerPlayer player) {
        open.accept(player);
    }

    public boolean canUse(ServerPlayer player) {
        int x = Mth.clamp(player.getBlockX(), west.getX(), west.getX() + 3);
        BlockPos nearest = new BlockPos(x, west.getY(), west.getZ());
        return PortEntities.canInteractWithBlock(player, nearest, 0)
                && FestivalService.isPassiveVenuePresent(player.serverLevel(), festival)
                && player.level().getBlockState(nearest).is(ModBlocks.BIRCH_TABLE.get());
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        BlockPos pos = event.getPos();
        var booth = TROUT;
        if (pos.getY() == booth.west.getY() && pos.getZ() == booth.west.getZ()
                && pos.getX() >= booth.west.getX() && pos.getX() <= booth.west.getX() + 3
                && player.level().getBlockState(pos).is(ModBlocks.BIRCH_TABLE.get()) && booth.canUse(player)) {
            booth.open.accept(player);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
