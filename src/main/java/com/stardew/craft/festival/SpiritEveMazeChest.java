package com.stardew.craft.festival;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.WoodenChestBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.SpiritEveRewardMenu;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

/** Event.setUpPlayerControlSequence("halloween") creates a private interactive chest on each temporary map. */
public final class SpiritEveMazeChest {
    private static final BlockPos ODD_CHEST = new BlockPos(67, 66, -58);
    private static final BlockPos EVEN_CHEST = new BlockPos(35, 66, -56);

    private static BlockPos chest() {
        return SpiritEveFestivalService.currentYear() % 2 == 0 ? EVEN_CHEST : ODD_CHEST;
    }

    private static final String OVERLAY = "Town-Halloween";
    private static final String PLAYER_PERSISTED = "PlayerPersisted";
    private static final String OPENED = "stardewcraft_spirit_eve_reward_claim_year";
    private static final String PENDING = "stardewcraft_spirit_eve_uncollected_years";

    private SpiritEveMazeChest() {}

    static boolean venueChest(ServerPlayer player, BlockPos pos) {
        return player != null && chest().equals(pos) && player.level().dimension() == ModDimensions.STARDEW_VALLEY
            && !FestivalMapOverlayManager.isRestored(player.serverLevel(), OVERLAY)
            && player.level().getBlockState(pos).is(ModBlocks.WOODEN_CHEST.get());
    }

    static boolean canOpen(ServerPlayer player, BlockPos pos) {
        return venueChest(player, pos) && player.isAlive() && !player.isSpectator()
            && PortEntities.canInteractWithBlock(player, pos, 1) && currentVenueFor(player);
    }

    private static boolean currentVenueFor(ServerPlayer player) {
        return SpiritEveFestivalService.isParticipant(player)
            && FestivalWorldData.get(player.serverLevel()).getOverlayState(OVERLAY)
                .filter(state -> state.phase() == FestivalMapOverlayPhase.APPLIED
                    && state.year() == SpiritEveFestivalService.currentYear()).isPresent();
    }

    static boolean open(ServerPlayer player, BlockPos pos) {
        if (!canOpen(player, pos)) return false;
        int year = SpiritEveFestivalService.currentYear();
        CompoundTag data = playerRecord(player);
        if (data.getInt(OPENED) < year) {
            ListTag queue = data.getList(PENDING, Tag.TAG_INT);
            queue.add(IntTag.valueOf(year));
            data.put(PENDING, queue);
            data.putInt(OPENED, year);
            player.playNotifySound(ModSounds.OPEN_CHEST.get(), SoundSource.BLOCKS, 1, 1);
        }
        showOpenedLid(player);
        int next = pendingYear(player);
        if (next > 0 && !collect(player, next)) {
            player.openMenu(new SimpleMenuProvider((id, inv, viewer) -> new SpiritEveRewardMenu(id, inv, next),
                Component.translatable("container.stardew_craft.wooden_chest")));
        }
        return true;
    }

    static void replayLid(ServerPlayer player, ChunkPos sent) {
        if (sent.x == (chest().getX() >> 4) && sent.z == (chest().getZ() >> 4)
                && venueChest(player, chest()) && currentVenueFor(player)
                && playerRecord(player).getInt(OPENED) == SpiritEveFestivalService.currentYear()) {
            showOpenedLid(player);
        }
    }

    private static void showOpenedLid(ServerPlayer player) {
        var state = player.level().getBlockState(chest());
        player.connection.send(new ClientboundBlockUpdatePacket(chest(), state.setValue(WoodenChestBlock.OPEN, true)));
    }

    // MinecraftForge copies PlayerPersisted during respawn. Import the previous root-level yearly receipt once.
    static void migrateOldReceipt(ServerPlayer player) {
        if (player.getPersistentData().contains(OPENED, Tag.TAG_INT)) playerRecord(player);
    }

    private static CompoundTag playerRecord(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(PLAYER_PERSISTED, Tag.TAG_COMPOUND)) {
            root.put(PLAYER_PERSISTED, new CompoundTag());
        }
        var data = root.getCompound(PLAYER_PERSISTED);
        if (root.contains(OPENED, Tag.TAG_INT)) {
            data.putInt(OPENED, Math.max(data.getInt(OPENED), root.getInt(OPENED)));
            root.remove(OPENED);
        }
        return data;
    }

    public static int pendingYear(ServerPlayer player) {
        ListTag queue = player.getPersistentData().getCompound(PLAYER_PERSISTED).getList(PENDING, Tag.TAG_INT);
        return queue.isEmpty() ? 0 : queue.getInt(0);
    }

    public static ItemStack reward(int year) {
        return new ItemStack(year % 2 == 0 ? ModItems.PRIZE_TICKET.get() : ModItems.GOLDEN_PUMPKIN.get());
    }

    public static boolean collect(ServerPlayer player, int year) {
        if (year <= 0 || pendingYear(player) != year) return false;
        ItemStack award = reward(year);
        if (!ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), award.copy(), false).isEmpty()) {
            return false;
        }
        var data = playerRecord(player);
        var queue = data.getList(PENDING, Tag.TAG_INT);
        queue.remove(0);
        if (queue.isEmpty()) data.remove(PENDING);
        if (player.containerMenu instanceof SpiritEveRewardMenu) player.closeContainer();
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(ModSounds.REWARD.get(), SoundSource.PLAYERS, 1, 1);
        ItemPickupHudPacket.sendTo(player, award, 1, award.is(ModItems.GOLDEN_PUMPKIN.get()));
        HoldUpItemPayload.sendTo(player, award);
        ObjectDialogueService.show(player, "stardewcraft.festival.spirit_eve.reward_received", award.getHoverName(), 1);
        return true;
    }
}
