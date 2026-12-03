package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.BushBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** IslandEast.addOneTimeGiftBox. The parcel and its receipt belong to each visiting farmer. */
@EventBusSubscriber(modid = "stardewcraft")
public final class EastTentParcel extends Block implements EntityBlock, PortBlockInteraction {
    public static final String RECEIPT = "IslandEast_giftbox_30_40";
    static final BlockPos SITE = new BlockPos(234, 63, 1862);
    private static final VoxelShape BOX = Block.box(1, 0, 1, 15, 13, 15);

    public static final String BOOK_RECEIPT = "AdventureGuild_giftbox_10_4";
    private static final VoxelShape BOOK_BOX = Block.box(1, 0, 1, 15, 14, 15);
    private final boolean guildBook;

    public EastTentParcel(Properties properties) { this(properties, false); }
    public EastTentParcel(Properties properties, boolean guildBook) {
        super(properties.dynamicShape());
        this.guildBook = guildBook;
    }

    @Override public String getDescriptionId() {
        return guildBook ? "block.stardewcraft.winter_star_blue_gift_box" : super.getDescriptionId();
    }

    private String receipt() { return guildBook ? BOOK_RECEIPT : RECEIPT; }

    @SubscribeEvent
    public static void onChunkSent(ChunkWatchEvent.Watch event) {
        ServerLevel level = event.getLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY && level.dimension() != IslandInstanceSlots.DIMENSION)
            return;
        BlockPos pos = SITE.offset(IslandInstanceSlots.translation(level, event.getPos().getWorldPosition()));
        if (!event.getPos().equals(new ChunkPos(pos))) return;
        BlockState support = level.getBlockState(pos.below());
        if (!support.is(ModBlocks.GRASS_BLOCK.get()) && !support.is(ModBlocks.DARK_GRASS_BLOCK.get())) return;
        BlockState existing = level.getBlockState(pos);
        // Builder variants have a small bush here. Older playable copies can have a naturally spawned weed.
        boolean authoredBush = existing.is(ModBlocks.SMALL_BUSH.get())
                && level.getBlockEntity(pos) instanceof BushBlockEntity bush
                && bush.getLastHarvestAbsoluteDay() == Integer.MIN_VALUE;
        if (existing.isAir() || authoredBush || EastJungleWeeds.wild(level, pos))
            level.setBlock(pos, ModBlocks.EAST_TENT_PARCEL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Parcel(pos, state); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Player player) {
            boolean opened = player instanceof ServerPlayer server ? PlayerDataManager.getPlayerData(server).hasMailFlag(receipt())
                    : player.isLocalPlayer() && com.stardew.craft.client.ClientPlayerDataCache.hasMailFlag(receipt());
            if (opened) return Shapes.empty();
        }
        return guildBook ? BOOK_BOX : BOX;
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player visitor, BlockHitResult hit) {
        if (visitor.isSpectator() || !visitor.isAlive()) return InteractionResult.PASS;
        if (!(visitor instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var data = PlayerDataManager.getPlayerData(player);
        if (guildBook && !com.stardew.craft.shop.GuildBackRoom.canClaimBook(player, pos)) return InteractionResult.PASS;
        if (data.hasMailFlag(receipt())) return InteractionResult.PASS;
        var backpack = new net.minecraftforge.items.wrapper.PlayerMainInvWrapper(player.getInventory());
        ItemStack reward = guildBook ? ModItems.BOOK_MARLON.toStack() : new ItemStack(ModItems.TENT_KIT.get(), 3);
        int count = reward.getCount();
        var gift = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(backpack, reward, false);
        data.addMailFlag(receipt());
        player.inventoryMenu.broadcastChanges();
        PlayerDataEventHandler.syncPlayerData(player, data);
        player.playNotifySound(ModSounds.SHIP.get(), SoundSource.BLOCKS, 1, 1);
        if (gift.isEmpty()) {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockEventPacket(pos, this, 1, count));
        } else {
            var menu = new SimpleMenuProvider((id, inv, viewer) -> new ParcelOverflowMenu(id, inv, gift), getName());
            if (player.openMenu(menu).isEmpty()) player.drop(gift, false);
        }
        return InteractionResult.CONSUME;
    }

    @Override public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int count) {
        if (id != 1 || count != (guildBook ? 1 : 3)) return super.triggerEvent(state, level, pos, id, count);
        if (level.isClientSide) {
            if (guildBook) com.stardew.craft.client.gingerisland.ParcelReceipt.begin(ModItems.BOOK_MARLON.toStack(),
                    net.minecraft.network.chat.Component.translatable("stardewcraft.book.found_copy", ModItems.BOOK_MARLON.get().getDescription()));
            else com.stardew.craft.client.gingerisland.ParcelReceipt.begin(count);
        }
        return true;
    }

    public static final class Parcel extends BlockEntity {
        public Parcel(BlockPos pos, BlockState state) { super(ModBlockEntities.EAST_TENT_PARCEL.get(), pos, state); }
    }
}
