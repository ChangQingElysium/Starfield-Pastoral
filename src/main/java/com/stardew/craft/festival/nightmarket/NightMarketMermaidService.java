package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalInteractionBlocks;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.NightMarketCabinUpgrade;
import com.stardew.craft.festival.MermaidBoatHullUpgrade;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.OpenNightMarketMermaidPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class NightMarketMermaidService {
    public static final String TARGET_ID = "night_market_mermaid_show";
    public static final BlockPos CABIN = new BlockPos(101, 49, 138);
    public static final BlockPos DOOR = new BlockPos(105, 60, 147);
    public static final BlockPos INNER_DOOR = CABIN.offset(4, 1, 10);
    static final BlockPos PIER = DOOR.south(2);
    static final BlockPos PERMANENT_PIER = new BlockPos(35, 60, 159);
    static final BlockPos ARRIVAL = CABIN.offset(4, 1, 9);
    public static final BlockPos FIRST_SHELL = CABIN.offset(2, 2, 6);
    private static final String VISIT = "StardewMermaidBoat";
    private static final String PEARL = "gotPearl";
    private static final int[] MELODY = {0,4,3,1,2};
    private static final int[] REPLAY = {18,25,33,41,49};
    private static final float[] PITCH = {.594604f,.707107f,.793701f,.890899f,1f};
    private NightMarketMermaidService() {}

    public static void install(ServerLevel level) {
        if (!valley(level)) return;
        for (int y = 0; y < 2; y++) FestivalInteractionBlocks.remove(level, DOOR.south().above(y), TARGET_ID);
        NightMarketCabinUpgrade.apply(level);
        MermaidBoatHullUpgrade.apply(level);
    }

    public static void cleanup(ServerLevel level) {
        if (!valley(level)) return;
        for (var player : level.players()) {
            if (inside(player.blockPosition()) || onGangway(player.blockPosition())) leave(player, PERMANENT_PIER);
            else player.getPersistentData().remove(VISIT);
        }
        for (int y = 0; y < 2; y++) FestivalInteractionBlocks.remove(level, DOOR.south().above(y), TARGET_ID);
    }

    public static boolean inside(BlockPos pos) {
        return pos.getX() > CABIN.getX() && pos.getX() < CABIN.getX()+8
                && pos.getY() > CABIN.getY() && pos.getY() < CABIN.getY()+7
                && pos.getZ() > CABIN.getZ() && pos.getZ() < CABIN.getZ()+11;
    }

    static boolean onGangway(BlockPos pos) {
        return pos.getX() == DOOR.getX() && pos.getY() >= DOOR.getY() && pos.getY() <= DOOR.getY()+2
                && pos.getZ() >= DOOR.getZ() && pos.getZ() <= DOOR.getZ()+4;
    }

    static boolean ready(Level level) {
        return level.getBlockState(ARRIVAL.below()).is(ModBlocks.BLUE_PAINTED_PLANKS.get())
                && level.getBlockState(FIRST_SHELL).is(GingerIslandBlocks.get("ginger_island_shell_clam"))
                && level.getBlockState(ARRIVAL.above()).isAir();
    }

    private static boolean valley(Level level) { return level.dimension().equals(ModDimensions.STARDEW_VALLEY); }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !valley(event.getLevel())) return;
        var p = event.getPos();
        int note = p.getX() - FIRST_SHELL.getX();
        boolean key = note >= 0 && note < 5 && FIRST_SHELL.east(note).equals(p)
                && event.getLevel().getBlockState(p).is(GingerIslandBlocks.get("ginger_island_shell_clam"));
        if (!key) return;
        if (event.getLevel().isClientSide && !ready(event.getLevel())) return;
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!FestivalService.isPassiveVenuePresent(player.serverLevel(), NightMarketPainterService.FESTIVAL_ID)) return;
            play(player, note);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void protect(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && inside(event.getPos())
                && FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) event.setCanceled(true);
    }

    public static boolean canCross(ServerPlayer player, boolean entering, boolean notify) {
        var level = player.serverLevel();
        if (!valley(level) || !FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)
                || !ready(level)) return false;
        int time = FestivalService.currentTimeOfDay();
        if (!entering || (FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID)
                && time >= 1700 && time < 2430)) return true;
        if (notify) ObjectDialogueService.show(player, "stardewcraft.night_market.mermaid.closed");
        return false;
    }

    /** An already installed version of the open auditorium has two air cells below its inner lintel. */
    public static boolean prepareDoor(ServerLevel level) {
        var outer = level.getBlockState(DOOR);
        if (!FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)
                || !ready(level) || !(outer.is(ModBlocks.MERMAID_BOAT_DOOR.get()) || outer.is(Blocks.WARPED_DOOR))) return false;
        if (level.getBlockState(INNER_DOOR).isAir() && level.getBlockState(INNER_DOOR.above()).isAir()) {
            var door = outer.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, false)
                    .setValue(net.minecraft.world.level.block.DoorBlock.POWERED, false);
            level.setBlock(INNER_DOOR, door, 18);
            level.setBlock(INNER_DOOR.above(), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 18);
        }
        var inner = level.getBlockState(INNER_DOOR);
        return inner.is(ModBlocks.MERMAID_BOAT_DOOR.get()) || inner.is(Blocks.WARPED_DOOR);
    }

    public static void crossed(ServerPlayer player, boolean entering) {
        if (entering) begin(player);
        else player.getPersistentData().remove(VISIT);
    }

    private static void begin(ServerPlayer player) {
        var visit = new CompoundTag();
        visit.putLong("Entered", player.serverLevel().getGameTime());
        visit.putInt("Day", StardewTimeManager.get().getAbsoluteDay());
        player.getPersistentData().put(VISIT, visit);
        PacketDistributor.sendToPlayer(player, new OpenNightMarketMermaidPayload(visit.getLong("Entered")));
    }

    static void play(ServerPlayer player, int note) {
        if (note < 0 || note >= 5 || !valley(player.level()) || !inside(player.blockPosition())
                || !PortEntities.canInteractWithBlock(player, FIRST_SHELL.east(note), 0) || !player.getPersistentData().contains(VISIT)) return;
        var visit = player.getPersistentData().getCompound(VISIT);
        long now = player.level().getGameTime();
        if (now - visit.getLong("Entered") < 1420 || visit.contains("Solved") || visit.getInt("Day") != StardewTimeManager.get().getAbsoluteDay()) return;
        tone(player, note);
        int n = visit.getInt("Notes");
        n = n < MELODY.length && note == MELODY[n] ? n+1 : note == MELODY[0] ? 1 : 0;
        visit.putInt("Notes", n);
        if (n == 5 && !PlayerStardewDataAPI.getData(player).hasMailFlag(PEARL)) visit.putLong("Solved", now);
    }

    private static void tone(ServerPlayer player, int note) {
        // Percussion and reward echo belong to the musician's local show.
        player.playNotifySound(ModSounds.CLAM_TONE.get(), SoundSource.BLOCKS, 1, PITCH[note]);
        PacketDistributor.sendToPlayer(player, new com.stardew.craft.network.payload.NightMarketClamFlashPayload(note));
    }

    public static void tick(ServerLevel level) {
        if (!valley(level)) return;
        if (level.getGameTime() % 20 == 0 && level.isPositionEntityTicking(DOOR)) MermaidBoatHullUpgrade.apply(level);
        for (var player : level.players()) update(player);
    }

    static void update(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(VISIT)) return;
        if (!inside(player.blockPosition())) { data.remove(VISIT); return; }
        var visit = data.getCompound(VISIT);
        if (!visit.contains("Solved")) return;
        long age = player.level().getGameTime() - visit.getLong("Solved");
        int step = visit.getInt("Echo");
        while (step < 5 && age >= REPLAY[step]) tone(player, MELODY[step++]);
        visit.putInt("Echo", step);
        if (age >= 70) {
            visit.remove("Solved");
            visit.remove("Echo");
            visit.remove("Notes");
            reward(player);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.getPersistentData().contains(VISIT)) return;
        if (!valley(player.level()) || !inside(player.blockPosition())) { player.getPersistentData().remove(VISIT); return; }
        var visit = player.getPersistentData().getCompound(VISIT);
        if (visit.getInt("Day") != StardewTimeManager.get().getAbsoluteDay() || !ready(player.serverLevel())
                || !FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID)) leave(player, PERMANENT_PIER);
        else if (visit.contains("Solved")) PacketDistributor.sendToPlayer(player, new OpenNightMarketMermaidPayload(visit.getLong("Entered")));
        else begin(player);
    }

    private static void leave(ServerPlayer player, BlockPos pier) {
        player.getPersistentData().remove(VISIT);
        ModTeleport.to(player, player.serverLevel(), pier, 0, 0);
        player.fallDistance = 0;
    }

    private static void reward(ServerPlayer player) {
        var data = PlayerStardewDataAPI.getData(player);
        if (data.hasMailFlag(PEARL)) return;
        data.addMailFlag(PEARL);
        PlayerDataEventHandler.syncPlayerData(player, data);
        var pearl = ModItems.PEARL.toStack();
        var rest = pearl.copy();
        player.getInventory().add(rest);
        if (rest.isEmpty()) {
            HoldUpItemPayload.sendTo(player, pearl);
            ItemPickupHudPacket.sendTo(player, pearl, 1, false);
        } else if (player.openMenu(new SimpleMenuProvider((id, inv, viewer) ->
                new ParcelOverflowMenu(id, inv, rest), pearl.getHoverName())).isEmpty()) player.drop(rest, false);
    }
}
