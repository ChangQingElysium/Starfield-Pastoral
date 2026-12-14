package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class Birdie extends Entity {
    private static final Vec3 SEAT = new Vec3(79.16,60,1897.5);
    private static final BlockPos FIRE = new BlockPos(87,60,1897);
    public static final String INTRO = "ginger_birdie_intro";
    public static final String ENDING = "ginger_birdie_ending";

    public Birdie(EntityType<? extends Birdie> type, Level level) {
        super(type,level);
        setInvulnerable(true);
        setNoGravity(true);
    }

    /** The west-shore farm owning the island copy at {@code at}. */
    private static Optional<com.stardew.craft.farm.FarmInstance> westFarm(ServerLevel level, BlockPos at) {
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) return IslandParrotWorks.WEST.farm(level);
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return Optional.empty();
        return IslandContext.farm(level, at);
    }

    private static Optional<UUID> farm(ServerLevel level, BlockPos at) {
        return westFarm(level, at).filter(IslandParrotWorks.WEST::completed).map(f -> f.getInstanceId());
    }

    @SubscribeEvent public static void shore(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            shore(level, BlockPos.ZERO);
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isPresent() && seen.add(offset)) shore(level, offset);
            }
        }
    }

    private static void shore(ServerLevel level, BlockPos offset) {
        var spot = SEAT.add(Vec3.atLowerCornerOf(offset));
        var fireAt = FIRE.offset(offset);
        BlockPos seat = BlockPos.containing(spot);
        if (!level.hasChunkAt(seat) && !level.hasChunkAt(fireAt)) return;
        boolean nearSeat = level.isPositionEntityTicking(seat) && level.areEntitiesLoaded(ChunkPos.asLong(seat));
        boolean nearFire = level.isPositionEntityTicking(fireAt);
        if (!nearSeat && !nearFire) return;
        var host = farm(level, seat);
        if (nearFire && host.isPresent()) {
            var fire = level.getBlockState(fireAt);
            if (fire.is(Blocks.CAMPFIRE) && !fire.getValue(CampfireBlock.WATERLOGGED)) {
                boolean lit = StardewTimeManager.get().getCurrentTime() > 17 * 60;
                if (fire.getValue(CampfireBlock.LIT) != lit) level.setBlockAndUpdate(fireAt, fire.setValue(CampfireBlock.LIT, lit));
            }
        }
        if (!nearSeat) return;
        var actors = level.getEntitiesOfClass(Birdie.class, AABB.ofSize(spot,4,3,2));
        boolean present = level.getBlockState(seat).is(com.stardew.craft.block.ModBlocks.STOOL.get())
                && host.isPresent() && !IslandWeather.forecast(level,host.get()).rain();
        if (!present) {
            actors.forEach(Entity::discard);
        } else if (actors.isEmpty()) {
            var actor = ModEntities.BIRDIE.get().create(level);
            if (actor == null) return;
            actor.moveTo(spot.x,spot.y,spot.z,90,0);
            // The fishing pose folds the legs over the stool. Its standing box overlaps the seat.
            level.addFreshEntity(actor);
        } else {
            var actor = com.stardew.craft.port.PortJava.getFirst(actors);
            if (actor.position().distanceToSqr(spot) > .0001) actor.moveTo(spot.x,spot.y,spot.z,90,0);
            for (int i=1;i<actors.size();i++) actors.get(i).discard();
        }
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && canTalk(p)) {
            var personal = PlayerDataManager.getPlayerData(p);
            var quests = QuestManager.of(p);
            if (personal.hasMailFlag("birdieQuestFinished") || quests.isQuestCompleted("130")) {
                int day = StardewTimeManager.get().getCurrentDay();
                int index = switch (day) { case 12,15,17,19,22,23,28 -> day; default -> day % 7; };
                String line = "stardewcraft.birdie.daily." + (p.getMainHandItem().isEmpty() ? index : "NoGift");
                NpcInteractionService.sendDialogue(p, new OpenNpcDialogueScreenPayload("birdie",line,0));
            } else if (quests.hasQuest("130")) {
                if (p.getMainHandItem().is(ModItems.PIRATES_LOCKET.get()) && ServerCutsceneTracker.canStartEvent(p,ENDING)) {
                    farm(p.serverLevel(), blockPosition()).ifPresent(id -> {
                        boolean claimed = GoldenWalnutData.get(p.server,id).limitedDrops("Birdie") >= 5;
                        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,
                                new com.stardew.craft.cutscene.network.CutsceneAnchorPayload("birdie_nuts",claimed ? 0 : 1,0,0));
                        startScene(p,ENDING);
                    });
                }
            } else if (!personal.hasMailFlag("birdieQuestBegun")) {
                startScene(p,INTRO);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Both scenes are authored at the first island's coordinates and anchored to the visited copy. */
    private static void startScene(ServerPlayer p, String id) {
        var delta = IslandInstanceSlots.translation(p.level(), p.blockPosition());
        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                "ginger_island_origin", delta.getX(), delta.getY(), delta.getZ()));
        ServerCutsceneTracker.startEvent(p, id);
    }

    private boolean canTalk(ServerPlayer p) {
        return isAlive() && p.isAlive() && PortEntities.canInteractWithEntity(p, this,0)
                && farm(p.serverLevel(), blockPosition()).filter(id -> IslandContext.canModify(p,id)
                    && !IslandWeather.forecast(p.serverLevel(),id).rain()).isPresent();
    }

    /** Only invoked after validated completion (including skip), with the original player position restored. */
    public static void finish(ServerPlayer p, String event) {
        if (!INTRO.equals(event) && !ENDING.equals(event)) return;
        var level = p.serverLevel();
        var offset = IslandInstanceSlots.translation(level, p.blockPosition());
        var seat = SEAT.add(Vec3.atLowerCornerOf(offset));
        var host = farm(level, p.blockPosition()).filter(id -> IslandContext.canModify(p,id));
        if (host.isEmpty() || p.position().distanceToSqr(seat) > 64) return;
        var personal = PlayerDataManager.getPlayerData(p);
        var quests = QuestManager.of(p);
        if (INTRO.equals(event)) {
            if (personal.hasMailFlag("birdieQuestBegun") || personal.hasMailFlag("birdieQuestFinished")
                    || quests.hasQuest("130") || quests.isQuestCompleted("130")) return;
            quests.acceptQuest("130",p);
            if (!quests.hasQuest("130")) return;
            personal.addMailFlag("birdieQuestBegun");
            var photo = new ItemStack(ModItems.WAR_MEMENTO.get());
            if (!p.getInventory().add(photo)) {
                com.stardew.craft.lostandfound.LostAndFoundService.queueForPlayer(p.serverLevel(),p.getUUID(),
                        java.util.List.of(photo),StardewTimeManager.get().getAbsoluteDay());
            }
        } else {
            if (personal.hasMailFlag("birdieQuestFinished") || !quests.hasQuest("130")
                    || !p.getMainHandItem().is(ModItems.PIRATES_LOCKET.get())) return;
            var nuts = GoldenWalnutData.get(p.server,host.get());
            int remaining = 5 - nuts.limitedDrops("Birdie");
            if (remaining > 0 && !nuts.goldenParrotActivated()) {
                if (!WalnutDebris.presentToFarmer(level,BlockPos.containing(seat),p.blockPosition(),remaining,host.get())) return;
                for (int i = 0; i < remaining; i++) nuts.reserveLimitedDrop("Birdie",5);
            }
            if (!personal.hasMailFlag("gotBirdieReward") && !personal.hasMailFlagForTomorrow("gotBirdieReward")) {
                westFarm(level, p.blockPosition()).ifPresent(farm -> {
                    for (UUID member : farm.getAllFarmers()) PlayerDataManager.getPlayerData(member)
                            .addMailFlagForTomorrow("gotBirdieReward",StardewTimeManager.get().getAbsoluteDay());
                });
            }
            p.getMainHandItem().shrink(1);
            personal.addMailFlag("birdieQuestFinished");
            personal.unlockRecipe("fairy_dust");
            quests.completeActiveQuest("130",p);
        }
        PlayerDataEventHandler.syncPlayerData(p,personal);
    }

    @Override public boolean isPickable() { return isAlive(); }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
