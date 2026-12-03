package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** AdventureGuild (1,9) has the same personal condition on the door and on the floor beneath it. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class GuildBackRoom {
    public static final BlockPos DOOR = new BlockPos(102, 60, -151);
    public static final BlockPos BOOK_SITE = new BlockPos(110, 60, -156);

    public static boolean canClaimBook(ServerPlayer player, BlockPos pos) {
        return player.level().dimension() == ModDimensions.STARDEW_VALLEY && BOOK_SITE.equals(pos)
                && PlayerDataManager.getPlayerData(player).getStat("MonstersKilled") >= REQUIRED;
    }

    public static void placeBook(net.minecraft.server.level.ServerLevel level) {
        if (level.dimension() == ModDimensions.STARDEW_VALLEY && level.hasChunkAt(BOOK_SITE)
                && level.getBlockState(BOOK_SITE).isAir()
                && level.getBlockState(BOOK_SITE.below()).is(com.stardew.craft.block.ModBlocks.FLOORING_BLOCK.get())) {
            level.setBlock(BOOK_SITE, com.stardew.craft.block.ModBlocks.GUILD_BOOK_PARCEL.get().defaultBlockState(), 2);
        }
    }

    private static final int REQUIRED = 1000;
    private static final Set<UUID> TOUCHING = new HashSet<>();
    private GuildBackRoom() {}

    public static boolean doorCell(BlockPos pos) {
        return pos.getX() == DOOR.getX() && pos.getZ() == DOOR.getZ()
                && (pos.getY() == DOOR.getY() || pos.getY() == DOOR.getY() + 1);
    }

    private static boolean locked(Player player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || player.isSpectator()) return false;
        return player instanceof ServerPlayer server ? PlayerDataManager.getPlayerData(server).getStat("MonstersKilled") < REQUIRED
                : player.isLocalPlayer() && com.stardew.craft.client.ClientPlayerDataCache.getStat("MonstersKilled") < REQUIRED;
    }

    public static BlockState personalCollision(BlockState state, CollisionContext context) {
        if (state.is(Blocks.OAK_DOOR) && state.getValue(DoorBlock.OPEN)
                && context instanceof EntityCollisionContext mover && mover.getEntity() instanceof Player player && locked(player))
            return state.setValue(DoorBlock.OPEN, false);
        return state;
    }

    private static void explain(ServerPlayer player) {
        ObjectDialogueService.show(player, Component.translatable("stardewcraft.guild.back_room_locked",
                PlayerDataManager.getPlayerData(player).getStat("MonstersKilled")));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!doorCell(event.getPos()) || !event.getLevel().getBlockState(event.getPos()).is(Blocks.OAK_DOOR)
                || !locked(event.getEntity())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) explain(player);
    }

    @SubscribeEvent
    public static void touch(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var id = player.getUUID();
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || !DOOR.closerToCenterThan(player.position(), 2)) {
            TOUCHING.remove(id);
            return;
        }
        var state = player.level().getBlockState(DOOR);
        if (!state.is(Blocks.OAK_DOOR) || !locked(player)) { TOUCHING.remove(id); return; }
        var closed = state.setValue(DoorBlock.OPEN, false).getShape(player.level(), DOOR).bounds().move(DOOR).expandTowards(0, 1, 0);
        var body = player.getBoundingBox();
        if (!closed.inflate(.18).intersects(body)) TOUCHING.remove(id);
        else if (player.horizontalCollision && closed.inflate(.01).intersects(body) && TOUCHING.add(id)) explain(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { TOUCHING.remove(event.getEntity().getUUID()); }
}
