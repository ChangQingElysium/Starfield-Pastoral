package com.stardew.craft.mining;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.terrain.TerrainVariants;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.WillyRepairNight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The pregen cliff is the boulder. Project only its authored cells and the short channel behind it. */
@EventBusSubscriber(modid = "stardewcraft")
public final class MountainStreamView {
    private static final ChunkPos SITE = new ChunkPos(new BlockPos(75,81,-146));
    private static final Map<BlockPos, Character> CELLS = sourceCells();
    private static final Map<UUID, Boolean> sent = new HashMap<>();

    private MountainStreamView() {}

    // Five columns west to east. Digits are the exact cliff variants in the town layout.
    // T is terracotta within the rock. D is the verified earth backing of the water outlet.
    private static Map<BlockPos, Character> sourceCells() {
        var cells = new HashMap<BlockPos, Character>();
        row(cells, 83, -149, "01...");
        row(cells, 84, -149, ".2...");
        row(cells, 80, -148, "..D..");
        row(cells, 81, -148, "..D..");
        row(cells, 82, -148, "10...");
        row(cells, 83, -148, "..0T.");
        row(cells, 84, -148, "..00.");
        row(cells, 80, -147, ".DDD.");
        row(cells, 81, -147, ".DDD.");
        row(cells, 82, -147, "300T0");
        row(cells, 83, -147, "...11");
        row(cells, 80, -146, "..201");
        row(cells, 81, -146, "21110");
        row(cells, 82, -146, "...0.");
        row(cells, 80, -145, "10...");
        return Map.copyOf(cells);
    }
    private static void row(Map<BlockPos, Character> cells, int y, int z, String row) {
        for (int x = 0; x < row.length(); x++)
            if (row.charAt(x) != '.') cells.put(new BlockPos(73+x,y,z), row.charAt(x));
    }

    public static boolean within(BlockPos p) {
        return p.getX() >= 73 && p.getX() <= 77 && p.getY() >= 80 && p.getY() <= 84
                && p.getZ() >= -149 && p.getZ() <= -145;
    }

    private static boolean open(ServerPlayer p) {
        return MountainBoulder.cleared(p) && !WillyRepairNight.watchingMountainWork(p);
    }

    public static BlockState view(ServerPlayer p, BlockPos pos, BlockState actual) {
        if (p.level().dimension() != ModDimensions.STARDEW_VALLEY || !open(p)) return actual;
        return repaired(pos, actual);
    }

    private static BlockState repaired(BlockPos pos, BlockState actual) {
        Character source = CELLS.get(pos);
        if (source == null) return actual;
        boolean matches = switch (source) {
            case 'T' -> actual.is(Blocks.BROWN_TERRACOTTA);
            case 'D' -> actual.is(Blocks.DIRT);
            default -> actual.is(ModBlocks.CLIFF.get()) && actual.getValue(TerrainVariants.CLIFF) == source-'0';
        };
        if (!matches) return actual;
        return pos.getY() == 80 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    private static void send(ServerPlayer p, boolean open) {
        for (var pos : CELLS.keySet()) {
            var actual = p.level().getBlockState(pos);
            p.connection.send(new ClientboundBlockUpdatePacket(pos,open ? repaired(pos,actual) : actual));
        }
        sent.put(p.getUUID(),open);
    }

    public static void refresh(ServerPlayer p) {
        if (p.level().dimension() == ModDimensions.STARDEW_VALLEY && com.stardew.craft.interior.door.CabinDoorViews.contains(p, SITE))
            send(p,open(p));
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch e) {
        if (SITE.equals(e.getPos()) && e.getLevel().dimension() == ModDimensions.STARDEW_VALLEY)
            send(e.getPlayer(),open(e.getPlayer()));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0
                || p.level().dimension() != ModDimensions.STARDEW_VALLEY || !com.stardew.craft.interior.door.CabinDoorViews.contains(p, SITE)) return;
        boolean open = open(p);
        if (!Boolean.valueOf(open).equals(sent.get(p.getUUID()))) send(p,open);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { sent.remove(e.getEntity().getUUID()); }
}
