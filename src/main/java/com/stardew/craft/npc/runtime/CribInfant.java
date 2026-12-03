package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The family save owns the child. A loaded nursery recreates its visible occupant, including for visitors. */
@EventBusSubscriber(modid = "stardewcraft")
public final class CribInfant extends Entity {
    private static final EntityDataAccessor<Boolean> DARK = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AWAKE = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STRENGTH = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CRAWL = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.INT);
    private static final java.util.Map<ServerLevel,java.util.Map<UUID,UUID>> visitors = new java.util.WeakHashMap<>();
    ChildCrawling crawling;
    ChildToddling toddling;
    FestivalChildren.Visit festivalVisit;
    private static final EntityDataAccessor<Boolean> FESTIVAL = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.BOOLEAN);
    public boolean isFestivalChild() { return entityData.get(FESTIVAL); }
    private static final EntityDataAccessor<net.minecraft.world.item.ItemStack> HAT =
            SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.ITEM_STACK);
    public net.minecraft.world.item.ItemStack hat() { return entityData.get(HAT); }

    private static final EntityDataAccessor<Integer> TODDLER = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GIRL = SynchedEntityData.defineId(CribInfant.class,EntityDataSerializers.BOOLEAN);
    private Vec3 lerpTarget;
    private int lerpTicks;
    private BlockPos crib;
    private Vec3 mattress;
    private BlockPos floorSeat;
    private UUID playingWith;
    private Vec3 playerStart;
    private int playDay;

    public CribInfant(EntityType<? extends CribInfant> type, Level level) {
        super(type,level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    private static SpouseResidence houseAt(ServerLevel level, BlockPos pos) {
        var farm = FarmhouseInterior.farmAt(level,pos);
        return farm == null ? null : SpouseResidence.interiorAt(level,farm,pos);
    }

    static void arrive(ServerLevel level, UUID household, int day) {
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer());
        var farm = farms.getFarmByInstanceId(household);
        if (farm != null) {
            visit(level,SpouseResidence.main(farm),day,false);
            return;
        }
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        var cabin = buildings.find(household);
        var room = buildings.cabinRoom(household);
        if (cabin == null || room == null) return;
        farm = farms.getFarmByInstanceId(cabin.farmId());
        if (farm != null) visit(level,new SpouseResidence(farm,cabin,room),day,false);
    }

    static void visit(ServerLevel level, SpouseResidence house, int day) {
        visit(level,house,day,true);
    }

    private static void visit(ServerLevel level,SpouseResidence house,int day,boolean entered) {
        var pos = house.cribPosition();
        if (!level.isPositionEntityTicking(pos)) return;
        for (var child : HouseholdChildren.get(level.getServer()).children(house.id()))
            if (child.age(day) == 2) ChildCrawling.visit(level,house,child,day,entered);
            else if (child.age(day) == 3) ChildToddling.visit(level,house,child,day);
        if (level.getBlockState(pos).is(ModBlocks.FARMHOUSE_CRIB.get())) {
            populate(level,pos,house.id(),day);
            return;
        }
        var upgrades = FarmhouseUpgrades.get(level.getServer());
        int tier = house.cabin() == null ? upgrades.tier(house.id()) : house.cabin().tier();
        int flags = house.cabin() == null ? upgrades.renovations(house.id()) : house.cabin().flags();
        if (tier >= 2 && !FarmhouseRenovation.CRIB.installed(flags)) return;
        // Child.resetForPlayerEntry anchors the baby in the nursery even when this home removed its crib.
        var anchor = tier >= 2 ? pos : house.position(11,1,6);
        var infants = cribChildren(level,house.id(),day);
        if (infants.isEmpty()) return;
        var seats = new java.util.ArrayList<BlockPos>();
        for (var candidate : BlockPos.withinManhattan(anchor,2,0,2)) {
            if (house.contains(candidate) && level.isPositionEntityTicking(candidate) && clearFloor(level,candidate))
                seats.add(candidate.immutable());
            if (seats.size() == infants.size()) break;
        }
        placeInfants(level,pos,infants,day,Direction.NORTH,seats);
    }

    private static boolean clearFloor(ServerLevel level,BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level,pos).isEmpty() && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }

    static void populate(ServerLevel level, BlockPos pos, UUID household, int day) {
        var state = level.getBlockState(pos);
        if (!state.is(ModBlocks.FARMHOUSE_CRIB.get()) || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return;
        placeInfants(level,pos,cribChildren(level,household,day),day,state.getValue(MapDecorStaticBlock.FACING),null);
    }

    private static java.util.List<HouseholdChildren.Child> cribChildren(ServerLevel level,UUID household,int day) {
        return HouseholdChildren.get(level.getServer()).children(household).stream().filter(child -> child.age(day) <= 1).toList();
    }

    private static void placeInfants(ServerLevel level,BlockPos pos,java.util.List<HouseholdChildren.Child> infants,int day,
                                     Direction facing,java.util.List<BlockPos> seats) {
        for (int i=0; i<infants.size(); i++) {
            if (seats != null && i >= seats.size()) break;
            var child = infants.get(i);
            var floor = seats == null ? null : seats.get(i);
            // The normal centre is (8,16,16) in crib pixels. Two crib-age siblings share the long axis.
            double offset = infants.size() == 1 ? .5 : i;
            Vec3 centre = floor == null ? Vec3.atBottomCenterOf(pos).add(-offset*facing.getStepX(),1,-offset*facing.getStepZ())
                    : Vec3.atBottomCenterOf(floor);
            var existing = level.getEntity(child.id());
            if (existing instanceof CribInfant baby && baby.playingWith == null) {
                baby.floorSeat = floor;
                baby.mattress = centre;
                if (!baby.position().equals(centre)) baby.setPos(centre);
                baby.setYRot(facing.toYRot());
            }
            if (existing != null) continue;
            var baby = ModEntities.CRIB_INFANT.get().create(level);
            if (baby == null) return;
            baby.floorSeat = floor;
            baby.setUUID(child.id());
            baby.crib = pos;
            baby.mattress = centre;
            baby.entityData.set(AWAKE,awake(child,day));
            baby.setPos(centre);
            baby.setYRot(facing.toYRot());
            baby.setCustomName(Component.literal(child.name()));
            baby.entityData.set(DARK,child.dark());
            level.addFreshEntity(baby);
        }
    }

    @SubscribeEvent public static void occupiedHomes(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0) return;
        var previous = visitors.getOrDefault(level,java.util.Map.of());
        var current = new java.util.HashMap<UUID,UUID>();
        var homes = new java.util.HashMap<UUID,SpouseResidence>();
        var entries = new HashSet<UUID>();
        for (var viewer : level.players()) {
            var house = houseAt(level,viewer.blockPosition());
            if (house == null) continue;
            current.put(viewer.getUUID(),house.id());
            homes.put(house.id(),house);
            if (!house.id().equals(previous.get(viewer.getUUID()))) entries.add(house.id());
        }
        visitors.put(level,current);
        for (var home : homes.values()) visit(level,home,StardewTimeManager.get().getAbsoluteDay(),entries.contains(home.id()));
    }

    net.minecraft.util.RandomSource crawlRandom() { return random; }
    void beginCrawling(ChildCrawling routine,Vec3 pos) {
        if (playingWith != null) endPlay();
        crawling = routine;
        entityData.set(AWAKE,false);
        setPos(pos);
    }
    void beginToddling(ChildToddling routine,HouseholdChildren.Child child,Vec3 feet) {
        if (playingWith != null) endPlay();
        crawling = null;
        entityData.set(FESTIVAL,festivalVisit != null);
        toddling = routine;
        entityData.set(CRAWL,-1);
        entityData.set(AWAKE,false);
        entityData.set(GIRL,!child.boy());
        setDark(child.dark());
        if (level() instanceof ServerLevel level)
            entityData.set(HAT,HouseholdChildren.get(level.getServer()).hat(child.id()).copy());
        setToddlerState(ChildToddling.IDLE);
        setPos(feet);
    }
    void setToddlerState(int state) {
        if (toddlerState()==state) return;
        if (state==ChildToddling.SQUAT || state==ChildToddling.SIT) entityData.set(START,level().getGameTime());
        entityData.set(TODDLER,state);
    }

    public String toddlerClip() {
        return switch (toddlerState()) {
            case ChildToddling.WALK -> "walk";
            case ChildToddling.SLEEP -> "sleep";
            case ChildToddling.SQUAT -> "squat";
            case ChildToddling.SIT -> "sit_down";
            default -> "idle";
        };
    }

    public double toddlerPoseSeconds(float partial) {
        if (toddlerState()==ChildToddling.SQUAT || toddlerState()==ChildToddling.SIT)
            return Math.max(0,level().getGameTime()-entityData.get(START)+partial)/20.0;
        return (tickCount+partial)/20.0;
    }

    public boolean toddlerEyesClosed(float partial) {
        if (toddlerState()==ChildToddling.SLEEP) return true;
        if (toddlerState()!=ChildToddling.SIT) return false;
        double seconds = toddlerPoseSeconds(partial);
        return seconds>=.26 && seconds<.33;
    }
    public int toddlerState() { return entityData.get(TODDLER); }
    public boolean girl() { return entityData.get(GIRL); }
    public boolean reservesChildBed(BlockPos pillow) { return isAlive() && toddling != null && toddling.reserves(pillow); }

    void setCrawlState(int state) { entityData.set(CRAWL,state); }
    public int crawlState() { return entityData.get(CRAWL); }

    @Override public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        if (toddlerState() >= 0) return net.minecraft.world.entity.EntityDimensions.fixed(.62F,toddlerState()==ChildToddling.SLEEP ? .42F : 1.25F);
        int state = crawlState();
        if (state >= 0 && state < 6)
            return net.minecraft.world.entity.EntityDimensions.fixed(.62F,state < 4 ? .60F : .76F);
        return super.getDimensions(pose);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(CRAWL) || key.equals(TODDLER)) refreshDimensions();
    }
    void setDark(boolean value) { entityData.set(DARK,value); }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (!level().isClientSide || crawlState()<0 && toddlerState()<0 || position().distanceToSqr(x,y,z)>4) {
            lerpTarget = null;
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
            return;
        }
        setYRot(yaw);
        lerpTarget = new Vec3(x,y,z);
        lerpTicks = com.stardew.craft.port.PortJava.clamp(steps,1,3);
    }

    @Override public void tick() {
        super.tick();
        if (lerpTarget != null) {
            setPos(position().lerp(lerpTarget,1.0/lerpTicks));
            if (--lerpTicks==0) lerpTarget = null;
        }
        if (level() instanceof ServerLevel level && festivalVisit != null) { festivalVisit.tick(level,this); return; }
        if (level() instanceof ServerLevel level && toddling != null) { toddling.tick(level,this); return; }
        if (level() instanceof ServerLevel level && crawling != null) {
            crawling.tick(level,this);
            return;
        }
        if (level() instanceof ServerLevel level && (playingWith != null || tickCount % 10 == 0)) {
            var child = HouseholdChildren.get(level.getServer()).child(getUUID());
            int day = StardewTimeManager.get().getAbsoluteDay();
            if (child == null || child.age(day) > 1 || crib == null
                    || (floorSeat == null ? !level.getBlockState(crib).is(ModBlocks.FARMHOUSE_CRIB.get()) : !clearFloor(level,floorSeat))) {
                discard();
                return;
            }
            entityData.set(AWAKE,awake(child,day) || playingWith != null);
            if (playingWith != null) {
                var actor = level.getPlayerByUUID(playingWith);
                if (!(actor instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                        || player.position().distanceToSqr(playerStart) > 2.25 || playDay != day) {
                    endPlay();
                } else if (level.getGameTime() - entityData.get(START) >= duration()) {
                    HouseholdChildren.get(level.getServer()).finishPlay(getUUID(),player.getUUID(),day);
                    ChildSocialOverview.send(player);
                    showHeart();
                    sound(com.stardew.craft.sound.ModSounds.TINY_WHIP.get());
                    endPlay();
                }
            }
        }
    }

    private static boolean awake(HouseholdChildren.Child child,int day) {
        return child.age(day) == 1 && StardewTimeManager.get().getCurrentTime() < 18 * 60;
    }

    public boolean awake() { return entityData.get(AWAKE); }
    public int holder() { return entityData.get(HOLDER); }
    public int duration() { return entityData.get(DURATION); }
    public float progress(float partial) {
        return com.stardew.craft.port.PortJava.clamp((level().getGameTime() - entityData.get(START) + partial) / duration(),0F,1F);
    }
    public double throwHeight() {
        int v = entityData.get(STRENGTH);
        return v * v / 256.0;
    }
    private void sound(net.minecraft.sounds.SoundEvent cue) {
        level().playSound(null,blockPosition(),cue,net.minecraft.sounds.SoundSource.PLAYERS,1,1);
    }

    private void endPlay() {
        playingWith = null;
        entityData.set(HOLDER,-1);
    }

    boolean play(ServerPlayer player,HouseholdChildren.Child child,int day) {
        if (child.age(day) == 0) {
            ObjectDialogueService.show(player,"stardewcraft.family.child.newborn_sleeping",child.name());
            return true;
        }
        if (!awake(child,day) || playingWith != null || player.distanceToSqr(mattress) > 25) return false;
        var level = player.serverLevel();
        if (!level.getEntitiesOfClass(CribInfant.class,player.getBoundingBox().inflate(6),
                baby -> player.getUUID().equals(baby.playingWith)).isEmpty()) return false;
        int count = com.stardew.craft.player.PlayerStardewDataAPI.incrementStat(player,"timesTossedBaby");
        boolean high = player.getRandom().nextDouble() < .01 && count > 3;
        playingWith = player.getUUID(); playerStart = player.position(); playDay = day;
        entityData.set(DURATION,high ? 50 : 30);
        entityData.set(STRENGTH,high ? 30 : 12 + player.getRandom().nextInt(7));
        entityData.set(START,level.getGameTime()); entityData.set(HOLDER,player.getId());
        sound(high ? com.stardew.craft.sound.ModSounds.CRIT.get() : com.stardew.craft.sound.ModSounds.DWOP.get());
        return true;
    }

    public static InteractionResult useRail(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        var level = player.serverLevel();
        var house = houseAt(level,pos);
        var crib = ModBlocks.FARMHOUSE_CRIB.get();
        if (house == null || !house.cribPosition().equals(crib.findMainPos(level,pos,level.getBlockState(pos)))
                || !com.stardew.craft.farm.FarmPermissionManager.get().canVisit(house.farm().getOwnerUUID(),player.getUUID()))
            return InteractionResult.PASS;
        int day = StardewTimeManager.get().getAbsoluteDay();
        for (var child : HouseholdChildren.get(level.getServer()).children(house.id())) {
            int age = child.age(day);
            if (age == 2) {
                if (level.isPositionEntityTicking(house.cribPosition()))
                    ChildCrawling.visit(level,house,child,day,false);
                if (level.getEntity(child.id()) instanceof CribInfant baby && baby.crawling != null
                        && baby.crawling.isInCrib(level,baby,house.cribPosition())) return baby.interact(player,hand);
            } else if (age < 2) {
                populate(level,house.cribPosition(),house.id(),day);
                if (level.getEntity(child.id()) instanceof CribInfant baby) baby.play(player,child,day);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer viewer) {
            var family = HouseholdChildren.get(viewer.server);
            var child = family.child(festivalVisit == null ? getUUID() : festivalVisit.child);
            if (child == null) return InteractionResult.PASS;
            int day = StardewTimeManager.get().getAbsoluteDay();
            if (child.age(day)>=2) {
                var bond = family.childFriendship(child.id(),viewer.getUUID());
                if (bond != null && bond.lastTalkDay() >= day)
                    return child.age(day)==3 && festivalVisit==null ? interactWithHat(viewer,family) : InteractionResult.PASS;
                if (toddling != null) toddling.greet(viewer);
                if (festivalVisit != null) festivalVisit.greet(viewer);
                family.finishPlay(child.id(),viewer.getUUID(),day);
                ChildSocialOverview.send(viewer);
                showHeart();
                return InteractionResult.SUCCESS;
            }
            if (family.meetChild(getUUID(),viewer.getUUID())) ChildSocialOverview.send(viewer);
            play(viewer,child,StardewTimeManager.get().getAbsoluteDay());
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void showHeart() {
        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(this,
                new com.stardew.craft.network.payload.EmoteBroadcastPayload(getId(),20));
    }

    private InteractionResult interactWithHat(ServerPlayer viewer, HouseholdChildren family) {
        var held = viewer.getMainHandItem();
        if (!(held.getItem() instanceof com.stardew.craft.item.cosmetic.StardewHatItem)
                || com.stardew.craft.cutscene.server.ServerCutsceneTracker.isActive(viewer.getUUID())) return InteractionResult.PASS;
        var equipped = family.hat(getUUID());
        if (equipped.isEmpty()) {
            family.setHat(getUUID(),held.split(1));
            sound(com.stardew.craft.sound.ModSounds.DIRTY_HIT.get());
        } else {
            var drop = new net.minecraft.world.entity.item.ItemEntity(level(),getX(),getY()+.3,getZ(),equipped.copy());
            var toward = getDirection();
            drop.setDeltaMovement(toward.getStepX()*.13,.16,toward.getStepZ()*.13);
            drop.setDefaultPickUpDelay();
            if (!level().addFreshEntity(drop)) return InteractionResult.FAIL;
            family.setHat(getUUID(),net.minecraft.world.item.ItemStack.EMPTY);
        }
        entityData.set(HAT,family.hat(getUUID()).copy());
        viewer.inventoryMenu.broadcastChanges();
        return InteractionResult.SUCCESS;
    }

    public boolean dark() { return entityData.get(DARK); }
    @Override public boolean isPickable() { return true; }
    @Override public boolean isAttackable() { return false; }
    @Override protected void defineSynchedData() { this.entityData.define(DARK,false); this.entityData.define(FESTIVAL,false);
        this.entityData.define(HAT,net.minecraft.world.item.ItemStack.EMPTY); this.entityData.define(TODDLER,-1); this.entityData.define(GIRL,false); this.entityData.define(CRAWL,-1); this.entityData.define(AWAKE,false); this.entityData.define(HOLDER,-1); this.entityData.define(START,0L);
        this.entityData.define(DURATION,30); this.entityData.define(STRENGTH,12); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
