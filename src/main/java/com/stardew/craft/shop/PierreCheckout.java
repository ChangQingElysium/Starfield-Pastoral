package com.stardew.craft.shop;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

@EventBusSubscriber(modid = "stardewcraft")
public final class PierreCheckout extends Block implements PortBlockInteraction {
    private static final int[] PRICES = {2000, 5000, 10000};
    public static final BlockPos ROOT = new BlockPos(20,36,-24);
    public static final BlockPos DISPLAY = ROOT.east(4);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
    private record Offer(int tier, long expires) {}
    private static final Map<ServerPlayer,Offer> OFFERS = new WeakHashMap<>();
    public PierreCheckout() {
        super(Properties.of().strength(-1, 3600000).sound(SoundType.WOOD).noOcclusion().noLootTable());
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(PART);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(PART)) {
            case 8 -> box(4,0,2,16,11,14);
            case 11 -> box(0,0,2,6,11,14);
            case 9 -> ctx instanceof net.minecraft.world.phys.shapes.EntityCollisionContext entity
                    && entity.getEntity() instanceof Player viewer && FarmBackpack.capacity(viewer) == 36
                    ? box(0,0,1,16,2,15) : box(0,0,1,16,16,15);
            case 10 -> box(3,0,3,14,16,14);
            case 6, 7 -> box(0,0,0,16,20,16);
            default -> box(0,0,0,16,16,16);
        };
    }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (state.getValue(PART) == 9) return box(0,0,1,16,2,15);
        return getShape(state,level,pos,ctx);
    }
    private static BlockPos position(int part) {
        if (part >= 8) {
            int column = switch (part) { case 8 -> 0; case 9 -> 4; case 10 -> 5; default -> 1; };
            return ROOT.east(column).above();
        }
        return ROOT.east(Math.min(part,5)).north(Math.max(0,part-5));
    }
    @SubscribeEvent public static void onShopChunk(ChunkWatchEvent.Watch event) {
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY
                && event.getPos().x == ROOT.getX() >> 4 && event.getPos().z == ROOT.getZ() >> 4) install(event.getLevel());
    }
    static void install(ServerLevel level) {
        var checkout = ModBlocks.PIERRE_CHECKOUT.get();
        if (level.getBlockState(ROOT).is(checkout)) return;
        var old = List.of(ModBlocks.SHOP_COUNTER_1.get(), ModBlocks.SHOP_COUNTER_2.get(), ModBlocks.SHOP_COUNTER_3.get());
        var anchors = List.of(ROOT.west(), ROOT.east(2), DISPLAY.north());
        var footprint = new java.util.LinkedHashMap<BlockPos, Block>();
        for (int x = -2; x <= 2; x++) footprint.put(ROOT.east(x), old.get(x <= 0 ? 0 : 1));
        for (int x = 4; x <= 5; x++) {
            for (int z = 0; z <= 2; z++) footprint.put(ROOT.east(x).north(z), old.get(2));
            footprint.put(ROOT.east(x).above(), old.get(2));
        }
        for (var entry : footprint.entrySet()) {
            var pos = entry.getKey();
            var state = level.getBlockState(pos);
            var expected = anchors.contains(pos) ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION;
            if (expected == MapDecorStaticBlock.Part.EXTENSION && state.isAir()) continue;
            if (!state.is(entry.getValue()) || state.getValue(MapDecorStaticBlock.FACING) != net.minecraft.core.Direction.SOUTH
                    || state.getValue(MapDecorStaticBlock.PART) != expected) return;
        }
        for (int i = 0; i <= 11; i++) {
            var pos = position(i);
            if (!footprint.containsKey(pos) && !level.isEmptyBlock(pos)) return;
        }
        for (var pos : footprint.keySet()) {
            MapDecorStaticBlock.replaceStructureCell(level,pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (int i = 0; i <= 11; i++) level.setBlockAndUpdate(position(i),checkout.defaultBlockState().setValue(PART,i));
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int part = state.getValue(PART);
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !pos.equals(position(part))) return InteractionResult.PASS;
        if (part == 4 || part == 9) {
            if (player instanceof ServerPlayer server && canBuyHere(server)) ask(server);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (part <= 2 || part == 8 || part == 11) {
            if (player instanceof ServerPlayer server && PierreService.isPlayerAtCounter(server)) {
                var staff = level.getEntitiesOfClass(StardewNpcEntity.class,
                        new AABB(ROOT.west(2).north(2)).minmax(new AABB(ROOT.east(5).above(3).south())), npc -> npc.getNpcId().equals("pierre"));
                if (!staff.isEmpty()) PierreService.handlePierreInteraction(server,staff.get(0));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
    private static boolean canBuyHere(ServerPlayer player) {
        return !player.isSpectator() && player.isAlive() && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && PortEntities.canInteractWithBlock(player, DISPLAY, 0) && player.level().getBlockState(DISPLAY).is(ModBlocks.PIERRE_CHECKOUT.get());
    }
    private static void ask(ServerPlayer player) {
        int tier = PlayerDataManager.getPlayerData(player).getBackpackTier();
        if (tier >= PRICES.length) return;
        OFFERS.put(player,new Offer(tier, player.level().getGameTime() + 1200));
        var question = Component.translatable("stardewcraft.backpack.offer", (tier + 2)*9, PRICES[tier],
                Component.translatable("stardewcraft.backpack.tier_" + (tier + 1)));
        var responses = List.of(choice(player,"yes"), choice(player,"no"));
        PacketDistributor.sendToPlayer(player,new OpenDesertFestivalQuestionPayload("pierre_backpack",tier,"",
                Component.Serializer.toJson(question),responses));
    }
    private static OpenDesertFestivalQuestionPayload.ResponseOption choice(ServerPlayer player, String id) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(id,Component.Serializer.toJson(
                Component.translatable("stardewcraft.dialog." + id)));
    }
    public static void answer(ServerPlayer player,int tier,String choice) {
        var offer = OFFERS.remove(player);
        var data = PlayerDataManager.getPlayerData(player);
        if (offer == null || offer.tier != tier || offer.expires < player.level().getGameTime() || !choice.equals("yes")
                || !canBuyHere(player) || tier != data.getBackpackTier()) return;
        if (!PlayerStardewDataAPI.removeMoney(player,PRICES[tier])) {
            ObjectDialogueService.show(player,"stardewcraft.uncertainty_statue.not_enough_money");
            return;
        }
        FarmBackpack.storeOverflow(player);
        data.upgradeBackpack();
        PlayerDataEventHandler.syncPlayerData(player,data);
        player.playNotifySound(ModSounds.PURCHASE.get(),SoundSource.PLAYERS,1,1);
        PacketDistributor.sendToPlayer(player,new HoldUpItemPayload("stardewcraft:backpack_upgrade/" + (tier+1)));
    }
}
