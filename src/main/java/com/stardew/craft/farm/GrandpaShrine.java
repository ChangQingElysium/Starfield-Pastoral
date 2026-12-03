package com.stardew.craft.farm;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.OpenMailPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.cutscene.network.ShrineCandlesPayload;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.ShrineDecorBlock;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Farm.checkAction at the original shrine. The note receipt belongs to the reader. */
@EventBusSubscriber(modid = "stardewcraft")
public final class GrandpaShrine {
    public static final String NOTE_READ = "hasSeenGrandpaNote";
    private static final String NOTE_KEY = "stardewcraft.grandpa.shrine_note";

    private GrandpaShrine() {}

    @Nullable
    public static BlockPos site(@Nullable FarmInstance farm) {
        if (farm == null) return null;
        var schematic = farm.getFarmLayout().schematic();
        if (!schematic.getNamespace().equals("stardewcraft")) return null;
        // MAIN in the shipped Sponge schematics, relative to the placement origin.
        return switch (schematic.getPath()) {
            case "farm/beach.schem" -> farm.getOrigin().offset(56, 25, 77);
            case "farm/forest.schem" -> farm.getOrigin().offset(80, 25, 76);
            case "farm/four_corners.schem" -> farm.getOrigin().offset(85, 25, 73);
            case "farm/hilltop.schem" -> farm.getOrigin().offset(79, 25, 83);
            case "farm/meadowlands.schem" -> farm.getOrigin().offset(90, 25, 83);
            case "farm/riverland.schem" -> farm.getOrigin().offset(81, 25, 72);
            case "farm/standard.schem" -> farm.getOrigin().offset(86, 25, 73);
            case "farm/wilderness.schem" -> farm.getOrigin().offset(93, 25, 73);
            default -> null;
        };
    }

    public static boolean interact(ServerPlayer reader, BlockPos main) {
        if (readNote(reader, main)) return true;
        if (reader.isSpectator() || reader.level().dimension() != ModDimensions.STARDEW_VALLEY
                || com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() < 3) return false;
        var farms = FarmInstanceRegistry.get(reader.server);
        var farm = farms.getFarmForPlayer(reader.getUUID());
        if (farm == null || !main.equals(site(farm))) return false;
        if (farm.grandpaCandles() == 0) {
            if (farm.getOwnerUUID().equals(reader.getUUID()) && !farm.grandpaReevaluation()) {
                farm.requestGrandpaReevaluation();
                farms.setDirty();
            }
            return false;
        }
        if (farm.grandpaCandles() == 4) {
            WorldRewardSearch.request(reader, farm);
            return true;
        }
        var held = reader.getMainHandItem();
        if (!held.is(ModItems.DIAMOND.get())) {
            ObjectDialogueService.show(reader, "event.grandpa.shrine.slot");
            return true;
        }
        if (!ServerCutsceneTracker.startEvent(reader, "grandpa_shrine_diamond")) return false;
        held.shrink(1);
        farm.requestGrandpaReevaluation();
        farms.setDirty();
        syncCandles(reader.serverLevel(), farm, false);
        reader.serverLevel().playSound(null,main,ModSounds.STONE_STEP.get(),SoundSource.BLOCKS,1,1);
        reader.serverLevel().playSound(null,main,ModSounds.FIREBALL.get(),SoundSource.BLOCKS,1,1);
        return true;
    }

    static void giveStatue(ServerPlayer reader, FarmInstance farm) {
        var reward = StoredWorldRewards.reward(farm.getInstanceId());
        var bag = new PlayerMainInvWrapper(reader.getInventory());
        var remainder = ItemHandlerHelper.insertItemStacked(bag, reward, false);
        if (remainder.isEmpty()) {
            recordStatue(reader);
            reader.inventoryMenu.broadcastChanges();
            HoldUpItemPayload.sendTo(reader, reward);
        } else {
            reader.openMenu(new SimpleMenuProvider((id, inv, viewer) ->
                new ParcelOverflowMenu(id, inv, remainder) {
                    @Override public void clicked(int slot, int button, ClickType action,
                                                  Player player) {
                        super.clicked(slot, button, action, player);
                        if (ItemStack.isSameItemSameTags(getCarried(), reward)
                                || inv.contains(reward)) recordStatue(reader);
                    }
                }, reward.getHoverName()));
        }
    }

    private static void recordStatue(ServerPlayer reader) {
        var data = PlayerDataManager.getPlayerData(reader);
        if (!data.hasMailFlag("grandpaPerfect")) {
            data.addMailFlag("grandpaPerfect");
            PlayerDataEventHandler.syncPlayerData(reader, data);
        }
    }

    public static void syncCandles(ServerLevel level, FarmInstance farm, boolean ignition) {
        var pos = site(farm);
        if (pos == null) return;
        if (farm.grandpaCandles() == 4) WorldRewardSearch.prepare(level.getServer());
        setLight(level, pos, farm.grandpaCandles());
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos),
                new ShrineCandlesPayload(pos, farm.grandpaCandles(), ignition));
    }

    private static void setLight(ServerLevel level, BlockPos pos, int count) {
        if (!level.hasChunkAt(pos)) return;
        var state = level.getBlockState(pos);
        if (state.is(ModBlocks.SHRINE.get()) && state.getValue(ShrineDecorBlock.PART) == ShrineDecorBlock.Part.MAIN
                && state.getValue(ShrineDecorBlock.CANDLES) != count)
            level.setBlock(pos, state.setValue(ShrineDecorBlock.CANDLES, count), Block.UPDATE_CLIENTS);
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) { sendChunk(event, false); }
    @SubscribeEvent public static void unwatch(ChunkWatchEvent.UnWatch event) { sendChunk(event, true); }
    private static void sendChunk(ChunkWatchEvent event, boolean unload) {
        if (event.getLevel().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var farm = FarmhouseInterior.farmAt(event.getLevel(), event.getPos().getWorldPosition());
        if (farm == null || farm.grandpaCandles() == 0) return;
        var pos = site(farm);
        if (pos != null && event.getPos().equals(new ChunkPos(pos))) {
            if (!unload) setLight(event.getLevel(), pos, farm.grandpaCandles());
            PacketDistributor.sendToPlayer(event.getPlayer(), new ShrineCandlesPayload(pos, unload ? 0 : farm.grandpaCandles(), false));
        }
    }

    public static boolean readNote(ServerPlayer reader, BlockPos main) {
        if (reader.isSpectator() || reader.level().dimension() != ModDimensions.STARDEW_VALLEY) return false;
        var farm = FarmInstanceRegistry.get(reader.server).getFarmForPlayer(reader.getUUID());
        if (!main.equals(site(farm))) return false;
        var data = PlayerDataManager.getPlayerData(reader);
        if (data.hasMailFlag(NOTE_READ)) return false;
        data.addMailFlag(NOTE_READ);
        PlayerDataEventHandler.syncPlayerData(reader, data);
        PacketDistributor.sendToPlayer(reader, new OpenMailPayload(NOTE_READ, NOTE_KEY, "", 0, "",
                List.of(), 0, "", "", false, 0));
        return true;
    }
}
