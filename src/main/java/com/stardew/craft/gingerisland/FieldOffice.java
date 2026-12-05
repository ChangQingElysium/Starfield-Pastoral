package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.interior.door.DoorConnection;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import com.stardew.craft.player.PlayerDataManager;
import java.util.Optional;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class FieldOffice extends Entity {
    public static final int PORTAL_ID = 114;
    public static final String INTRO = "ginger_field_office_intro";
    private static final java.util.Set<ServerPlayer> inside = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static final String INTRO_MAIL = "safariGuyIntro";
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> SURVEY_AVAILABLE =
            SynchedEntityData.defineId(FieldOffice.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private java.util.UUID greetedVisitor;
    private long faceUntil;
    public boolean surveyAvailable() { return entityData.get(SURVEY_AVAILABLE); }

    private static final BlockPos TENT = new BlockPos(180, 62, 1821);
    private static final BlockPos INNER = new BlockPos(180, 45, 1821);
    private static final Vec3 DESK = new Vec3(184.5, 45, 1817.86);
    // Recess the seam into the 18/16-wide canvas opening. The back wall starts
    // at z=1821.25. Leave a player radius on both sides of the crossing.
    private static final DoorConnection DOOR = new DoorConnection(new Vec3(180.5, 63, 1821.72),
            new Vec3(180.5, 46, 1821.04), 18.0 / 16, -1, 1, 2);

    public FieldOffice(EntityType<? extends FieldOffice> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
    }

    static boolean indoors(BlockPos pos) {
        return pos.getX() >= 176 && pos.getX() <= 185 && pos.getZ() >= 1812 && pos.getZ() <= 1821
                && pos.getY() >= 45 && pos.getY() <= 49;
    }

    static Optional<FarmInstance> host(ServerLevel level) {
        return IslandParrotWorks.DIG_SITE.farm(level).filter(farm -> NorthTurtlePassage.open(
                GoldenWalnutData.get(level.getServer(), farm.getInstanceId()), level.getGameTime()));
    }

    public static DoorConnection portal(ServerPlayer player) {
        var level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !VolcanoPassages.trackedPassage(player, TENT, INNER)
                || !level.getBlockState(TENT).is(GingerIslandBlocks.get("ginger_professor_field_tent_assembly"))
                || !level.getBlockState(INNER.south()).is(Blocks.BLACK_CONCRETE) || host(level).isEmpty()) return null;
        return DOOR;
    }

    @SubscribeEvent public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 10 != 0) return;
        inside.removeIf(player -> player.hasDisconnected() || player.serverLevel() != level || !indoors(player.blockPosition()));
        if (!level.isPositionEntityTicking(INNER)
                || !level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(DESK)))) return;
        var farm = host(level);
        if (farm.isPresent() && level.getGameTime() % 40 == 0
                && level.players().stream().anyMatch(p -> TENT.closerThan(p.blockPosition(), 20) || indoors(p.blockPosition())))
            FieldOfficeFurniture.fit(level);
        var residents = level.getEntitiesOfClass(FieldOffice.class, new AABB(175,45,1811,187,50,1822));
        if (farm.filter(ProfessorCave::open).isEmpty()) {
            residents.forEach(Entity::discard);
            return;
        }
        FieldOffice professor;
        if (residents.isEmpty()) {
            professor = ModEntities.FIELD_PROFESSOR.get().create(level);
            if (professor == null) return;
            professor.moveTo(DESK.x, DESK.y, DESK.z, 0, 0);
            if (!level.noCollision(professor) || level.isEmptyBlock(professor.blockPosition().below())) return;
            if (!level.addFreshEntity(professor)) return;
        } else {
            professor = com.stardew.craft.port.PortJava.getFirst(residents);
            if (professor.position().distanceToSqr(DESK) > .01) professor.moveTo(DESK.x,DESK.y,DESK.z,0,0);
            residents.stream().skip(1).forEach(Entity::discard);
        }
        professor.entityData.set(SURVEY_AVAILABLE,level.getServer().getCommandStorage()
                .get(OfficeSurvey.ledger(farm.orElseThrow().getInstanceId())).getInt("surveys")<2);
        if (professor.greetedVisitor!=null) {
            var visitor=level.getPlayerByUUID(professor.greetedVisitor);
            if (level.getGameTime()>=professor.faceUntil || visitor==null || !indoors(visitor.blockPosition())) {
                professor.greetedVisitor=null;
                professor.setYRot(0);
            } else {
                professor.setYRot((float)Math.toDegrees(Math.atan2(professor.getX()-visitor.getX(),visitor.getZ()-professor.getZ())));
            }
        }
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !indoors(player.blockPosition())) continue;
            boolean entering = inside.add(player);
            var personal = PlayerDataManager.getPlayerData(player);
            if (!personal.hasMailFlag(INTRO_MAIL) && !personal.hasMailFlagForTomorrow(INTRO_MAIL)
                    && !EventSeenData.get(level).hasSeen(player.getUUID(), INTRO)) {
                if (ServerCutsceneTracker.canStartEvent(player, INTRO)) ServerCutsceneTracker.startEvent(player, INTRO);
            } else if (entering) {
                OfficeSurvey.finale(player);
                if (ServerCutsceneTracker.isActive(player.getUUID()) || !level.random.nextBoolean()) continue;
                professor.greetedVisitor=player.getUUID();
                professor.faceUntil=level.getGameTime()+1200;
                professor.setYRot((float) Math.toDegrees(Math.atan2(professor.getX() - player.getX(), player.getZ() - professor.getZ())));
                PacketDistributor.sendToPlayer(player, new OfficeDonations.Greeting(professor.getId(), level.random.nextInt(4)));
            }
        }
    }

    public static void afterDialogue(ServerPlayer player,String npc) {
        if ("safariguy".equals(npc)) OfficeSurvey.finale(player);
    }

    public static void finish(ServerPlayer player, String eventId) {
        if (INTRO.equals(eventId)) PlayerDataManager.getPlayerData(player).addMailFlag(INTRO_MAIL);
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && indoors(visitor.blockPosition()) && PortEntities.canInteractWithEntity(visitor, this, 0)
                && host(visitor.serverLevel()).filter(ProfessorCave::open).isPresent()) {
            OfficeDonations.open(visitor);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean isPickable() { return isAlive(); }
    @Override protected void defineSynchedData() { this.entityData.define(SURVEY_AVAILABLE,false); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
