package com.stardew.craft.specialorder;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.combat.network.DamageNumberPayload;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.OrdinaryMineRuntime;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.common.util.TriState;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The no-food rule follows the member's team while they are inside the playable cavern. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class QiSkullEndurance {
    public static final String RULE = "SC_NO_FOOD";
    private static final String FARM = "QiEnduranceFarm";
    private static final String ORDER_DAY = "QiEnduranceDay";

    private QiSkullEndurance() {}

    private static boolean inCavern(ServerPlayer player) {
        return player.serverLevel().dimension() == ModMiningDimensions.STARDEW_MINING
                && OrdinaryMineRuntime.floorAt(player.blockPosition()) > 120;
    }

    private static boolean denyConsumption(ServerPlayer player, ItemStack item) {
        UseAnim use = item.getUseAnimation();
        return (use == UseAnim.EAT || use == UseAnim.DRINK) && inCavern(player)
                && QiChallengeOrders.isRuleActive(player, RULE);
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player && denyConsumption(player, event.getItem())) {
            event.setCanceled(true);
            showRestriction(player);
        }
    }

    @SubscribeEvent
    public static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof ServerPlayer player && denyConsumption(player, event.getItem())) {
            event.setCanceled(true);
            player.stopUsingItem();
            showRestriction(player);
        }
    }

    private static void showRestriction(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("ginger.qi.endurance.no_food"), true);
    }

    public static ItemStack recoveryLoot(ServerPlayer killer) {
        if (!inCavern(killer)) return ItemStack.EMPTY;
        var order = QiChallengeOrders.ruleOrder(killer, RULE).orElse(null);
        if (order == null) return ItemStack.EMPTY;
        var farm = FarmInstanceRegistry.get(killer.server).getFarmForPlayer(killer.getUUID());
        if (farm == null) return ItemStack.EMPTY;
        var item = new ItemStack(ModItems.SKULL_RECOVERY_HEART.get());
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> {
            tag.putUUID(FARM, farm.getInstanceId());
            tag.putInt(ORDER_DAY, order.acceptedDay());
        });
        return item;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHeartPickup(ItemEntityPickupEvent.Pre event) {
        var entity = event.getItemEntity();
        if (!(event.getPlayer() instanceof ServerPlayer player) || !entity.isAlive()
                || !entity.getItem().is(ModItems.SKULL_RECOVERY_HEART.get())
                || event.canPickup() == TriState.FALSE || player.isSpectator() || entity.hasPickUpDelay()
                || (com.stardew.craft.port.PortEntities.getTarget(entity) != null && !com.stardew.craft.port.PortEntities.getTarget(entity).equals(player.getUUID()))) return;
        event.setCanPickup(TriState.FALSE);
        var marker = PortItemData.getOrDefault(entity.getItem(), DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!marker.hasUUID(FARM) || !QiChallengeOrders.hasRuleForOrder(player.serverLevel(), marker.getUUID(FARM),
                marker.getInt(ORDER_DAY), RULE)) {
            entity.discard();
            return;
        }
        var claimant = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (claimant == null || !claimant.getInstanceId().equals(marker.getUUID(FARM)) || !inCavern(player)) return;

        int count = entity.getItem().getCount();
        int before = PlayerStardewDataAPI.getHealth(player);
        int restored = Math.min(10 * count, PlayerStardewDataAPI.getMaxHealth(player) - before);
        if (restored > 0) {
            PlayerStardewDataAPI.setHealth(player, before + restored);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new DamageNumberPayload((float) player.getX(), (float) (player.getY() + 1.1),
                            (float) player.getZ(), restored, false, "monster_heal"));
        }
        player.serverLevel().playSound(null, player.blockPosition(), ModSounds.HEAL_SOUND.get(), SoundSource.PLAYERS, 1, 1);
        player.take(entity, count);
        entity.discard();
    }
}
