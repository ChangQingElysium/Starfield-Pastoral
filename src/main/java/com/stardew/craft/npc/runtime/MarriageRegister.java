package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The marriage register on the west study dresser in Lewis's manor (ManorHouse 3,5). */
@EventBusSubscriber(modid = "stardewcraft")
public final class MarriageRegister {
    private static final BlockPos BOOK = new BlockPos(50, 52, 21);
    private static final int FEE = 50_000;
    private record Question(UUID token, String partner, boolean cancel, int day) {}
    private static final Map<UUID, Question> questions = new HashMap<>();
    private MarriageRegister() {}

    @SubscribeEvent public static void nearRegister(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || player.level().dimension() != ModDimensions.STARDEW_VALLEY
                || !BOOK.closerToCenterThan(player.position(), 15)) return;
        var level = player.serverLevel();
        if (level.isEmptyBlock(BOOK) && level.getBlockState(BOOK.below()).is(ModBlocks.DRESSER_2.get()))
            level.setBlock(BOOK, ModBlocks.BOOK_STACK_1.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || e.getLevel().dimension() != ModDimensions.STARDEW_VALLEY
                || !BOOK.equals(e.getPos()) || !e.getLevel().getBlockState(BOOK).is(ModBlocks.BOOK_STACK_1.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var id = player.getUUID();
        String partner = data.marriedPartnerKey(id);
        if (partner == null) {
            say(player, "nospouse");
            return;
        }
        var q = new Question(UUID.randomUUID(), partner, data.filedForDivorce(id), StardewTimeManager.get().getAbsoluteDay());
        questions.put(id, q);
        FarmerProposalWindow.open(player, q.token, component(q.cancel ? "cancelquestion" : "question", partner), false);
    }

    static void answer(ServerPlayer player, UUID token, boolean yes) {
        var id = player.getUUID();
        var q = questions.get(id);
        if (q == null || !q.token.equals(token)) return;
        questions.remove(id);
        FarmerProposalWindow.close(player, token);
        if (!yes || player.level().dimension() != ModDimensions.STARDEW_VALLEY || !BOOK.closerToCenterThan(player.position(), 6)
                || !player.level().getBlockState(BOOK).is(ModBlocks.BOOK_STACK_1.get())
                || q.day != StardewTimeManager.get().getAbsoluteDay()) return;
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        if (!q.partner.equals(data.marriedPartnerKey(id)) || q.cancel != data.filedForDivorce(id)) return;
        if (q.cancel) {
            if (!data.cancelDivorce(id)) return;
            if (!"krobus".equals(q.partner)) PlayerStardewDataAPI.addMoney(player, FEE);
        } else {
            var pair = data.farmers().commitment(id);
            if (pair != null && data.filedForDivorce(pair.other(id))) return;
            if (!"krobus".equals(q.partner) && !PlayerStardewDataAPI.removeMoney(player, FEE)) {
                PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(Component.translatable("stardewcraft.uncertainty_statue.not_enough_money")));
                return;
            }
            data.fileDivorce(id, q.partner);
        }
        PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(component(q.cancel ? "cancelled" : "filed", q.partner)));
    }

    private static Component component(String key, String partner) {
        return "krobus".equals(partner)
                ? Component.translatable("stardewcraft.family.register." + key + "_krobus", Component.translatable("entity.stardewcraft.npc.krobus"))
                : Component.translatable("stardewcraft.family.register." + key);
    }

    private static void say(ServerPlayer player, String key) {
        PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(component(key, "")));
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { questions.remove(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { questions.clear(); }
}
