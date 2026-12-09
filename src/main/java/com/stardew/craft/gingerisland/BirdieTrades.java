package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.ServerRealTickTaskScheduler;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.sound.ModSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredItem;

/** NPC.tryToReceiveActiveObject, (O)864 through (O)870. The gift changes hands after dialogue. */
public final class BirdieTrades {
    private record Step(DeferredItem<Item> item, String recipient, Set<String> refusals) {}
    private static final List<Step> STEPS = List.of(
            new Step(ModItems.WAR_MEMENTO, "kent", Set.of("jodi")),
            new Step(ModItems.GOURMET_TOMATO_SALT, "gus", Set.of("kent","robin","demetrius")),
            new Step(ModItems.STARDEW_VALLEY_ROSE, "sandy", Set.of("evelyn","robin","emily")),
            new Step(ModItems.ADVANCED_TV_REMOTE, "george", Set.of("evelyn","pam")),
            new Step(ModItems.ARCTIC_SHARD, "wizard", Set.of("krobus","clint")),
            new Step(ModItems.WRIGGLING_WORM, "willy", Set.of("linus","demetrius","vincent","jas")),
            new Step(ModItems.PIRATES_LOCKET, "birdie", Set.of()));
    private record Offer(UUID actor, InteractionHand hand, int index) {}
    private static final Map<UUID, Offer> offers = ServerScopedState.track("BirdieTrades.offers", new HashMap<>());

    public static boolean offer(ServerPlayer player, StardewNpcEntity npc, InteractionHand hand, int points) {
        var stack = player.getItemInHand(hand);
        for (int i = 0; i < STEPS.size(); i++) {
            var step = STEPS.get(i);
            if (!stack.is(step.item.get())) continue;
            if (!QuestManager.of(player).hasQuest("130")) return false;
            var who = npc.getNpcId();
            boolean accepts = i + 1 < STEPS.size() && who.equals(step.recipient);
            if (!accepts && !step.refusals.contains(who)) return false;
            String key = "stardewcraft.birdie.trade." + who + (accepts ? ".accept_" : ".reject_") + (864 + i);
            NpcInteractionService.sendDialogue(player, new OpenNpcDialogueScreenPayload(who,key,points));
            npc.facePlayerTemporarily(player, 60, () -> {});
            if (accepts) offers.put(player.getUUID(), new Offer(npc.getUUID(),hand,i));
            return true;
        }
        return false;
    }

    public static boolean isQuestItem(ItemStack stack) {
        return !stack.isEmpty() && STEPS.stream().anyMatch(step -> stack.is(step.item.get()));
    }

    public static void closed(ServerPlayer player, String npcId) {
        var pending = offers.get(player.getUUID());
        if (pending == null) return;
        var step = STEPS.get(pending.index);
        if (!step.recipient.equals(npcId)) return;
        offers.remove(player.getUUID());
        var npc = player.serverLevel().getEntity(pending.actor);
        var stack = player.getItemInHand(pending.hand);
        if (!(npc instanceof StardewNpcEntity actor) || !npc.isAlive() || !player.isAlive()
                || player.isSpectator() || !PortEntities.canInteractWithEntity(player, npc, 1) || !npcId.equals(actor.getNpcId())
                || !stack.is(step.item.get()) || !QuestManager.of(player).hasQuest("130")) return;
        var next = new ItemStack(STEPS.get(pending.index + 1).item.get());
        stack.shrink(1);
        if (stack.isEmpty()) player.setItemInHand(pending.hand, next);
        else player.getInventory().placeItemBackInInventory(next);
        // Reserve the exchanged item in the hand immediately, including with a full inventory.
        // NPC.cs plays the coin at 200 ms and opens the receipt after 550 ms.
        ServerRealTickTaskScheduler.schedule(player.server,4,() -> {
            if (!player.hasDisconnected()) player.playNotifySound(ModSounds.COIN.get(),SoundSource.PLAYERS,.8F,1F);
        });
        boolean vowel = next.is(ModItems.ADVANCED_TV_REMOTE.get()) || next.is(ModItems.ARCTIC_SHARD.get());
        ServerRealTickTaskScheduler.schedule(player.server,11,() -> {
            if (!player.hasDisconnected()) ObjectDialogueService.show(player, vowel ? "stardewcraft.birdie.received_vowel"
                    : "stardewcraft.birdie.received",next.getHoverName());
        });
    }

    public static void cancel(UUID player) { offers.remove(player); }
    private BirdieTrades() {}
}
