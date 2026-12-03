package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.mining.WalnutFeedback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Workshop instance of the floor-zero perch. Only active in the world supplying its construction function. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class VolcanoEntranceBridge {
    private static final BlockPos PERCH = new BlockPos(27, 161, 39);
    private static final ResourceLocation STATE = new ResourceLocation("volcano_workshop:entrance");
    private static final ResourceLocation BUILD = new ResourceLocation("volcano_workshop:build_bridge");
    static final String QUESTION = "ginger.volcano.build_bridge";
    static final int COST = 5;
    private record Offer(UUID token, long expiry, ServerLevel level) {}
    private static final Map<ServerPlayer, Offer> OFFERS = new WeakHashMap<>();

    private VolcanoEntranceBridge() {}

    static boolean workshop(ServerLevel level) {
        return level.dimension().equals(Level.OVERWORLD) && level.getServer().getFunctions().get(BUILD).isPresent();
    }

    private static boolean eligible(ServerPlayer player) {
        var level = player.serverLevel();
        var progress = player.server.getCommandStorage().get(STATE);
        return !player.isSpectator() && player.isAlive() && workshop(level)
                && player.distanceToSqr(PERCH.getX()+.5, PERCH.getY()+1, PERCH.getZ()+.5) < 36
                && level.getBlockState(PERCH).is(GingerIslandBlocks.get("ginger_volcano_parrot_perch"))
                && progress.getBoolean("summit") && progress.getBoolean("west") && !progress.getBoolean("bridge") && !progress.contains("work_start")
                && IslandContext.canModifyAt(player, PERCH);
    }

    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock event) {
        var pos = event.getPos();
        if (event.getHand() != InteractionHand.MAIN_HAND || !(pos.equals(PERCH) || pos.equals(PERCH.above()))
                || !(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        offerBridge(player);
    }

    @SubscribeEvent public static void useBird(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !event.getTarget().getTags().contains("volcano_bridge_bird")
                || !(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        offerBridge(player);
    }

    private static void offerBridge(ServerPlayer player) {
        player.playNotifySound(com.stardew.craft.sound.ModSounds.PARROT_SQUAWK.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, .8F, 1F);
        int balance = GoldenWalnutData.at(player.serverLevel(), PERCH).balance();
        WalnutFeedback.showBalance(player, balance);
        if (balance < COST) {
            ObjectDialogueService.show(player, QUESTION, COST);
            return;
        }
        var offer = new Offer(UUID.randomUUID(), player.level().getGameTime()+200, player.serverLevel());
        OFFERS.put(player, offer);
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.Offer(offer.token(), QUESTION));
    }

    static boolean confirm(ServerPlayer player, UUID token) {
        var offer = OFFERS.get(player);
        if (offer == null || !offer.token().equals(token)) return false;
        OFFERS.remove(player);
        var level = player.serverLevel();
        if (offer.level() != level || level.getGameTime() > offer.expiry() || !eligible(player)) return true;
        if (!clearForBridge(level,PERCH)) return true;
        var ledger = GoldenWalnutData.at(level, PERCH);
        if (ledger.spend(COST)) {
            WalnutFeedback.spent(player, IslandWeather.host(level, PERCH), ledger.balance(), COST);
            var storage = player.server.getCommandStorage();
            var state = storage.get(STATE).copy();
            state.putLong("work_start", level.getGameTime());
            storage.set(STATE, state);
            level.playSound(null, PERCH, com.stardew.craft.sound.ModSounds.DWOP.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, .8F, 1F);
        }
        return true;
    }

    static boolean clearForBridge(ServerLevel level,BlockPos perch) {
        var stones = GingerIslandBlocks.get("ginger_volcano_cooled_lava");
        for (int x = 28; x <= 32; x++) for (int z = 34; z <= 37; z++) {
            var pos = perch.offset(x-27,0,z-39);
            var state = level.getBlockState(pos);
            if (!level.getBlockState(pos.below()).is(Blocks.LAVA) || !(state.isAir() || state.is(stones))
                    || !level.isEmptyBlock(pos.above())) return false;
        }
        for (int x = 29; x <= 31; x++) for (int z : new int[]{33, 38}) {
            if (!level.isEmptyBlock(perch.offset(x-27,0,z-39))) return false;
        }
        return true;
    }

    @SubscribeEvent public static void build(com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !workshop(level) || !level.hasChunkAt(PERCH)) return;
        var server = level.getServer();
        var progress = server.getCommandStorage().get(STATE);
        if (!progress.contains("work_start") || progress.getBoolean("bridge")) return;
        long start = progress.getLong("work_start");
        long age = level.getGameTime() - start;
        if (age <= 1 || age % 10 == 0) for (var viewer : level.players()) {
            if (viewer.blockPosition().distSqr(PERCH) < 36*36)
                PacketDistributor.sendToPlayer(viewer, new WillyDockNetwork.BridgeWork(start));
        }
        if (age >= 160 && level.hasChunkAt(PERCH.offset(5,0,-5)) && clearForBridge(level,PERCH))
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level)
                    .withSuppressedOutput(), "function " + BUILD);
    }
}
