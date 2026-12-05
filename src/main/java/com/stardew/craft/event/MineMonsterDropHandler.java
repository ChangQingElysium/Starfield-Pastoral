package com.stardew.craft.event;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.monster.*;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.mining.OrdinaryMineRuntime;
import com.stardew.craft.mining.OrdinaryMineSpecialLoot;
import com.stardew.craft.mining.IslandStoneRewards;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.item.trinket.TrinketDropService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.shop.MonsterSlayerGoalRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import java.util.Collection;
import java.util.Set;

/** Source spawn tables and death-time extras follow GameLocation.monsterDrop ordering. */
@EventBusSubscriber(modid = StardewCraft.MODID)
@SuppressWarnings("null")
public class MineMonsterDropHandler {

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void splitOversizedSlime(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof com.stardew.craft.entity.monster.GreenSlimeEntity slime
                && slime.level() instanceof ServerLevel server && slime.splitInsteadOfDeath(server, event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel serverLevel)) return;

        if (!(entity instanceof StardewMonsterEntity nativeMonster) || !nativeMonster.initialized()) {
            addExternalBurglarReroll(event, serverLevel);
            return;
        }
        Set<String> tags = entity.getTags();
        Collection<ItemEntity> drops = event.getDrops();
        drops.clear();
        nativeMonster.acceptFinalDeath();
        if (!nativeMonster.claimSettlement(MonsterState.Settlement.DROPS_AND_PROGRESS)) return;

        RandomSource random = serverLevel.getRandom();

        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer player ? player : null;
        // Source GameLocation records the species before MetalHead.getExtraDropItems.
        if (killer != null && tags.contains("sd_mob_metal_head"))
            PlayerDataManager.getPlayerData(killer).addMonsterKills("source:Metal Head", 1);
        boolean burglar = killer != null && com.stardew.craft.combat.equipment.RingEffectHandler.hasBurglar(killer);
        int mineFloor = serverLevel.dimension() == ModMiningDimensions.STARDEW_MINING
                ? OrdinaryMineRuntime.floorAt(entity.blockPosition()) : 0;
        boolean specialMineDrop = mineFloor > 0 && tags.contains(OrdinaryMineSpecialLoot.TAG);
        if (specialMineDrop) {
            // MineShaft's special item replaces GameLocation.monsterDrop entirely.
            addDrop(drops, entity, OrdinaryMineSpecialLoot.roll(serverLevel, mineFloor, entity.blockPosition(), killer));
        } else if (mineFloor > 121 && killer != null && com.stardew.craft.npc.runtime.NpcMarriage.canInviteRoommate(killer)
                && random.nextDouble() < .001) {
            addDrop(drops, entity, new ItemStack(ModItems.VOID_GHOST_PENDANT.get()));
        } else {
            var born = new java.util.ArrayList<String>(nativeMonster.monsterState().bornDrops().stream().map(Object::toString).toList());
            if (entity instanceof com.stardew.craft.entity.monster.GreenSlimeEntity slime) slime.appendBirthEgg(killer, born);
            var extra = MonsterExtraLoot.roll(entity, killer, random);
            if (burglar) {
                born.addAll(nativeMonster.monsterState().rerollDrops(random).stream().map(Object::toString).toList());
            }
            for (var stack : MonsterSourceLoot.materialize(born, random)) addDrop(drops, entity, stack);
            for (var stack : extra) addDrop(drops, entity, stack);
            // Trinkets are separate world debris in SDV, outside Book_Void's duplicate list.
            var trinkets = new java.util.ArrayList<ItemEntity>();
            if (killer != null) TrinketDropService.tryAddMonsterDrop(trinkets, entity, killer, random);
            if (burglar) for (var stack : MonsterExtraLoot.roll(entity, killer, random)) addDrop(drops, entity, stack);
            if (killer != null) {
                BookPowerEffects.applyVoidMonsterDropDuplicate(PlayerDataManager.getPlayerData(killer), drops, entity, random);
                addDrop(drops, entity, com.stardew.craft.secretnote.SecretNoteService.tryCreateFromSource(killer, random, 0.033F, entity.blockPosition()));
                for (var stack : MonsterExtraLoot.common(killer, entity, random)) addDrop(drops, entity, stack);
            }
            drops.addAll(trinkets);
        }
        if (killer != null) {
            com.stardew.craft.book.BookAcquisitionService.recordMonsterKilledAndMaybeAddVoidBook(killer, drops, entity, random, !specialMineDrop);
            if (!specialMineDrop && tags.contains("sd_secret_woods_slime") && random.nextDouble() < .1)
                addDrop(drops, entity, MonsterSourceLoot.item("292", 1));
        }

        if (entity instanceof com.stardew.craft.entity.monster.LavaLurkEntity && killer != null) {
            for (var drop : drops) {
                drop.getPersistentData().putUUID("LavaLurkRecipient", killer.getUUID());
                drop.setPos(drop.getX(), entity.getY()+.55, drop.getZ());
                drop.setNoGravity(true);
                drop.setDeltaMovement(0,.04,0);
            }
        }
        // IslandWest.monsterDrop adds one location roll after the ordinary loot and its duplicates.
        if (serverLevel.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
                && IslandStoneRewards.isWest(serverLevel, entity.blockPosition()) && random.nextDouble() < .01) {
            addDrop(drops, entity, new ItemStack(ModItems.SNAKE_VERTEBRAE.get()));
        }
        // VolcanoDungeon.monsterDrop uses the place of death, including monsters born elsewhere.
        com.stardew.craft.gingerisland.VolcanoPassages.monsterWalnut(serverLevel, entity.blockPosition());

        // ---- Monster Slayer kill tracking (SDV Gil goals) ----
        if (event.getSource() != null && event.getSource().getEntity() instanceof ServerPlayer player) {
            java.util.Set<String> progressedGoals = new java.util.LinkedHashSet<>();
            // Prismatic Slime has its own name and bred baby slimes are skipped by Stats.monsterKilled.
            boolean hutchSlime = com.stardew.craft.farm.SlimeHutchRoom.isHutchSlime(entity);
            boolean countsForSlayerGoals = !hutchSlime && !tags.contains("sd_mob_prismatic_slime")
                    && !(entity instanceof com.stardew.craft.entity.monster.GreenSlimeEntity slime && !slime.firstGeneration());
            if (countsForSlayerGoals) {
                for (String tag : tags) {
                    progressedGoals.addAll(MonsterSlayerGoalRegistry.getGoalKeysForTag(tag));
                }
            }
            PlayerStardewData slayerData = PlayerDataManager.getPlayerData(player);
            progressedGoals.forEach(goalKey -> slayerData.addMonsterKills(goalKey, 1));
            // One kill event per monster: SDV matches monster.Name.Contains(target) once per quest/objective.
            java.util.Set<String> mobTags = new java.util.LinkedHashSet<>();
            for (String tag : tags) {
                if (tag.startsWith("sd_mob_")) mobTags.add(tag);
            }
            if (!mobTags.isEmpty()) {
                com.stardew.craft.quest.StardewQuestEvents.fireMonsterSlain(player, mobTags);
            }
            java.util.Set<String> orderNames = new java.util.LinkedHashSet<>(mobTags);
            if (tags.contains("sd_mob_prismatic_slime")) orderNames.add("Prismatic Slime");
            // SlayMonsterQuest accepts tame kills. Team special orders never do.
            if (!hutchSlime && !orderNames.isEmpty()) {
                // SlayObjective.IgnoreFarmMonsters defaults to true.
                var pos = entity.blockPosition();
                boolean onFarm = com.stardew.craft.core.FarmAreaResolver.isInFarmArea(serverLevel, pos)
                        && !com.stardew.craft.interior.InteriorSubspaceManager.isInteriorRegion(serverLevel, pos);
                com.stardew.craft.specialorder.SpecialOrderManager.recordMonsterSlain(player, orderNames, onFarm);
                if (!onFarm) com.stardew.craft.festival.desert.DesertFestivalMarlonChallengeService.recordMonsterSlain(player, tags);
            }
            if (MonsterFactory.ownedFloor(nativeMonster) != null
                    && nativeMonster.monsterState().context().floor() == com.stardew.craft.mining.OrdinaryMineRuntime.floorAt(entity.blockPosition())) {
                com.stardew.craft.mining.OrdinaryMineRuntime.monsterKilled(serverLevel, player, entity.blockPosition());
            }
        }
    }

    /** LavaLurk.ModifyMonsterLoot makes every chunk move to the farmer, even over deep lava. */
    @SubscribeEvent
    public static void attractLurkLoot(com.stardew.craft.port.net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity drop) || !(drop.level() instanceof ServerLevel level)
                || !drop.getPersistentData().hasUUID("LavaLurkRecipient")) return;
        var recipient = level.getPlayerByUUID(drop.getPersistentData().getUUID("LavaLurkRecipient"));
        if (recipient == null || !recipient.isAlive() || recipient.isSpectator() || recipient.distanceToSqr(drop)>64*64) {
            drop.setDeltaMovement(0,0,0);
            return;
        }
        var delta = recipient.position().add(0,.5,0).subtract(drop.position());
        double distance = delta.length();
        if (distance > .01) {
            drop.setDeltaMovement(delta.scale(Math.min(.42, distance)/distance));
            drop.hasImpulse = true;
        }
        if (distance < .6 && !level.getFluidState(drop.blockPosition().below()).is(net.minecraft.tags.FluidTags.LAVA)) {
            drop.getPersistentData().remove("LavaLurkRecipient");
            drop.setNoGravity(false);
        }
    }

    private static void addExternalBurglarReroll(
            LivingDropsEvent event,
            ServerLevel level
    ) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)
                || !com.stardew.craft.combat.equipment.RingEffectHandler
                        .hasBurglar(player)) {
            return;
        }

        LivingEntity entity = event.getEntity();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, entity.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, event.getSource())
                .withOptionalParameter(
                        LootContextParams.KILLER_ENTITY,
                        event.getSource().getEntity()
                )
                .withOptionalParameter(
                        LootContextParams.DIRECT_KILLER_ENTITY,
                        event.getSource().getDirectEntity()
                )
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.ENTITY);
        LootTable lootTable = level.getServer()
                .getLootData()
                .getLootTable(entity.getLootTable());
        lootTable.getRandomItems(params)
                .forEach(stack -> addDrop(event.getDrops(), entity, stack));
    }

    private static void addDrop(Collection<ItemEntity> drops, LivingEntity entity, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemEntity itemEntity = new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(), stack);
        itemEntity.setDefaultPickUpDelay();
        drops.add(itemEntity);
    }
}
