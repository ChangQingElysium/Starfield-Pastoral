package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.google.gson.Gson;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** The five counter tiles and the merchant on its perch share one shop. */
public final class IslandTraderBlock extends Block implements EntityBlock, PortBlockInteraction {
    public static final BlockPos BASE = new BlockPos(168,62,1847);
    static final BlockPos LEGACY_BASE = new BlockPos(167,62,1850);
    public static final String SHOP = "IslandTrade";
    public static final String KILLS = "hardModeMonstersKilled";
    static final int SITE_REVISION = 2;
    private record Cell(int[] offset, double[][] boxes, int light, double[] merchantTarget) {
        BlockPos pos(BlockPos base) { return base.offset(offset[0],offset[1],offset[2]); }
        boolean opensShop() {
            return merchantTarget != null || Math.abs(offset[0]) <= 2 && offset[1] == 0 && offset[2] == 1;
        }
        VoxelShape shape() {
            var combined = Shapes.empty();
            for (var b : boxes) combined = Shapes.or(combined, Block.box(b[0],b[1],b[2],b[3],b[4],b[5]));
            return combined.optimize();
        }
    }
    private static final Cell[] CELLS;
    private static final VoxelShape[] SHAPES;
    private static final VoxelShape[] OUTLINES;
    private static final int CENTER;
    static {
        try (var input = IslandTraderBlock.class.getResourceAsStream("/data/stardewcraft/island_sites/trader_cells.json");
             var reader = new InputStreamReader(java.util.Objects.requireNonNull(input), StandardCharsets.UTF_8)) {
            CELLS = new Gson().fromJson(reader, Cell[].class);
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
        SHAPES = new VoxelShape[CELLS.length];
        OUTLINES = new VoxelShape[CELLS.length];
        int center = -1;
        for (int i=0; i<CELLS.length; i++) {
            SHAPES[i]=CELLS[i].shape();
            var box = CELLS[i].merchantTarget();
            OUTLINES[i] = box == null ? SHAPES[i] : Shapes.or(SHAPES[i],
                    Block.box(box[0],box[1],box[2],box[3],box[4],box[5])).optimize();
            if (BASE.equals(CELLS[i].pos(BASE))) center=i;
        }
        if (center<0) throw new IllegalStateException("Island trader has no central perch");
        CENTER=center;
    }
    public static final IntegerProperty PART = IntegerProperty.create("part",0,CELLS.length-1);
    public IslandTraderBlock(Properties props) { super(props.lightLevel(state -> CELLS[state.getValue(PART)].light)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) { states.add(PART); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(PART)];
    }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART)==CENTER ? new Merchant(pos,state) : null;
    }
    public static final class Merchant extends BlockEntity {
        public Merchant(BlockPos pos, BlockState state) { super(ModBlockEntities.ISLAND_TRADER.get(),pos,state); }
    }

    private static boolean island(Level level) {
        return level.dimension()==ModDimensions.STARDEW_VALLEY || level.dimension()==IslandInstanceSlots.DIMENSION;
    }

    static boolean structure(ServerLevel level, boolean write) {
        return structure(level, BlockPos.ZERO, write);
    }

    /** {@code offset} is the island instance site translation (zero for the authored copy). */
    static boolean structure(ServerLevel level, BlockPos offset, boolean write) {
        var BASE = IslandTraderBlock.BASE.offset(offset);
        var LEGACY_BASE = IslandTraderBlock.LEGACY_BASE.offset(offset);
        if (!island(level) || !level.hasChunkAt(BASE)
                || !level.getBlockState(BASE.below()).is(ModBlocks.SAND.get())) return false;
        var block = ModBlocks.ISLAND_TRADER.get();
        for (int i=0; i<CELLS.length; i++) {
            var pos=CELLS[i].pos(BASE);
            if (!level.hasChunkAt(pos)) return false;
            var current=level.getBlockState(pos);
            if (current.is(block) && current.getValue(PART)==i) continue;
            if (current.is(block)) continue; // a stall cell from an earlier layout: re-indexed below
            if (!current.isAir() || !level.getEntities((net.minecraft.world.entity.Entity)null, new AABB(pos),
                    entity -> entity.isAlive() && !entity.isSpectator() && entity.blocksBuilding).isEmpty()) return false;
        }
        if (write) for (int i=0; i<CELLS.length; i++) {
            var pos=CELLS[i].pos(BASE);
            var current=level.getBlockState(pos);
            if (level.isEmptyBlock(pos) || current.is(block) && current.getValue(PART)!=i)
                level.setBlock(pos,block.defaultBlockState().setValue(PART,i),Block.UPDATE_CLIENTS);
        }
        if (write) {
            // Stall cells left by an earlier layout outside the current cell set (2026-11-25 stall rebuild: 79 -> 61 cells).
            var current=new java.util.HashSet<BlockPos>();
            for (var cell : CELLS) current.add(cell.pos(BASE));
            for (var pos : BlockPos.betweenClosed(BASE.offset(-5,0,-4),BASE.offset(5,6,4))) {
                if (!current.contains(pos) && level.getBlockState(pos).is(block)) level.removeBlock(pos.immutable(),false);
            }
        }
        if (write) {
            for (int i=0; i<CELLS.length; i++) {
                var oldPos = CELLS[i].pos(LEGACY_BASE);
                var old = level.getBlockState(oldPos);
                if (old.is(block) && old.getValue(PART)==i) level.removeBlock(oldPos,false);
            }
        }
        return true;
    }

    private static boolean isShopTarget(Level level, BlockState state, BlockPos pos) {
        if (!state.is(ModBlocks.ISLAND_TRADER.get()) || !island(level)) return false;
        Cell cell = CELLS[state.getValue(PART)];
        pos = pos.subtract(IslandInstanceSlots.translation(level, pos));
        return cell.opensShop()
                && (cell.pos(BASE).equals(pos) || cell.pos(LEGACY_BASE).equals(pos));
    }

    public static boolean isShop(String id) { return SHOP.equals(id) || "stardewcraft:island_trade".equals(id); }
    public static boolean canTrade(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || !island(p.level())
                || !IslandParrotWorks.TRADER.completedAt(p.serverLevel(), p.blockPosition())) return false;
        var offset = IslandInstanceSlots.translation(p.level(), p.blockPosition());
        for (var center : List.of(BASE.offset(offset), LEGACY_BASE.offset(offset))) {
            for (Cell cell : CELLS) {
                if (!cell.opensShop()) continue;
                var target = cell.pos(center);
                if (PortEntities.canInteractWithBlock(p, target,0) && isShopTarget(p.level(),p.level().getBlockState(target),target)) return true;
            }
        }
        return false;
    }

    private static boolean daily(ServerPlayer p,String key) {
        var clock=StardewTimeManager.get();
        return StardewDeterministicRandom.createFromDoubles(StardewDeterministicRandom.hashString(key),
                p.serverLevel().getSeed(), clock.getAbsoluteDay(),0,0).nextDouble()<.2;
    }
    private static String greeting(ServerPlayer p) {
        var data=PlayerDataManager.getPlayerData(p);
        if (data.getStat(KILLS)>=51 && StardewTimeManager.get().getCurrentDay()!=28 && daily(p,"island_trader_dialogue_secret"))
            return "ginger.north.trader.secret";
        if (daily(p,"island_trader_dialogue")) return p.getRandom().nextBoolean() ? "ginger.north.trader.three"
                : data.isMale() ? "ginger.north.trader.male" : "ginger.north.trader.female";
        return p.getRandom().nextBoolean() ? "ginger.north.trader.one" : "ginger.north.trader.two";
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isShopTarget(level,state,pos))
            return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer visitor) || !canTrade(visitor)) return InteractionResult.PASS;
        var shop=ShopRegistry.get(SHOP);
        if (shop==null) return InteractionResult.FAIL;
        PacketDistributor.sendToPlayer(visitor,new OpenShopScreenPayload(SHOP, PlayerStardewDataAPI.getMoney(visitor),
                ShopRegistry.getFilteredItemsForPlayer(SHOP,shop,visitor),shop.ownerNpcId(),greeting(visitor), List.copyOf(shop.acceptedSellTypes())));
        return InteractionResult.CONSUME;
    }
}
