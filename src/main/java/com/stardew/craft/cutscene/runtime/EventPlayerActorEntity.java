package com.stardew.craft.cutscene.runtime;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Client-only actor entity that renders as the local player (vanilla PlayerModel).
 * Used when a cutscene event spawns an actor with npc_id "player".
 */
public class EventPlayerActorEntity extends Mob implements StoryHop.Actor {
    private com.stardew.craft.cutscene.network.FarmVisitPayload.Outfit outfit =
            com.stardew.craft.cutscene.network.FarmVisitPayload.Outfit.EMPTY;

    public com.stardew.craft.cutscene.network.FarmVisitPayload.Outfit outfit() { return outfit; }
    public void setOutfit(com.stardew.craft.cutscene.network.FarmVisitPayload.Outfit outfit) { this.outfit = outfit; }
    private final StoryHop storyHop = new StoryHop();

    @Override
    public void startStoryHop(float height) {
        storyHop.start(tickCount, height);
    }

    public float storyHopOffset(float partialTick) {
        return storyHop.offset(tickCount, partialTick);
    }


    public static final EntityDataAccessor<Boolean> DATA_IS_WALKING =
            SynchedEntityData.defineId(EventPlayerActorEntity.class, EntityDataSerializers.BOOLEAN);

    /** When true, arms are raised straight above the head (item-above-head pose). */
    public boolean supportingLeah;
    public float liftHeight, previousLiftHeight, gripWeight, previousGripWeight;

    private boolean holdingItemAboveHead = false;
    private int closedEyesUntil;

    public void closeEyes(int ticks) { closedEyesUntil = tickCount + ticks; }
    public boolean hasClosedEyes() { return tickCount < closedEyesUntil; }
    /** Client-authored unconscious pose used by combat rescue scenes. */
    private boolean collapsed = false;
    private int recoveryStartTick = -1;
    private boolean hospitalBed;
    private int hospitalRecoveryStartTick = -1;
    /** Client-authored vanilla-style item-use pose used by farmerEat scenes. */
    private boolean eatingItem = false;
    private int eatingStartedAt;
    private UUID skinSourcePlayerId;
    private boolean slimSkinModel;
    private FlowerDanceSide flowerDanceSide;
    private int flowerDanceStart = -1;

    public enum FlowerDanceSide {
        SOUTH("player_flower_south_"), NORTH("player_flower_north_");

        private final String modelPrefix;

        FlowerDanceSide(String modelPrefix) {
            this.modelPrefix = modelPrefix;
        }

        public String modelId(boolean slim) {
            return modelPrefix + (slim ? "slim" : "wide");
        }
    }

    private double walkTrackX, walkTrackZ;
    private boolean walkTrackInit = false;

    public EventPlayerActorEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setPersistenceRequired();
        this.setNoGravity(true);
    }

    /**
     * Override vanilla walk animation calculation.
     * Because noPhysics=true and positions are set externally via setPos(),
     * the vanilla xo/zo tracking sees 0 movement. We track deltas ourselves
     * so the vanilla PlayerModel animates limbs (including outer skin layer) correctly.
     */
    @Override
    public void calculateEntityAnimation(boolean isFlying) {
        if (!walkTrackInit) {
            walkTrackX = this.getX();
            walkTrackZ = this.getZ();
            walkTrackInit = true;
        }
        double dx = this.getX() - walkTrackX;
        double dz = this.getZ() - walkTrackZ;
        walkTrackX = this.getX();
        walkTrackZ = this.getZ();
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        this.updateWalkAnimation(dist);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_IS_WALKING, false);
    }

    public boolean isWalking() {
        return this.entityData.get(DATA_IS_WALKING);
    }

    public void setWalking(boolean walking) {
        this.entityData.set(DATA_IS_WALKING, walking);
    }

    public boolean isHoldingItemAboveHead() {
        return holdingItemAboveHead;
    }

    public boolean paintingAtEasel;

    public void setHoldingItemAboveHead(boolean holding) {
        this.holdingItemAboveHead = holding;
    }

    private int boardReach = -1;
    private int boardRelease = -1;

    public void touchSpiritBoard() {
        boardReach = tickCount;
        boardRelease = -1;
        setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
    }

    public void releaseSpiritBoard() {
        if (boardReach >= 0 && boardRelease < 0) boardRelease = tickCount;
    }

    public float spiritBoardWeight(float age) {
        if (boardReach < 0) return 0;
        float t = com.stardew.craft.port.PortJava.clamp((age - boardReach) / 7, 0, 1);
        if (boardRelease >= 0) t *= 1 - com.stardew.craft.port.PortJava.clamp((age - boardRelease) / 6, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private int tastingReactionStart = -1;

    public void setTastingReaction(boolean enabled) {
        tastingReactionStart = enabled ? tickCount : -1;
    }

    public float tastingReactionAge(float partial) {
        return tastingReactionStart < 0 ? -1 : tickCount - tastingReactionStart + partial;
    }

    private int pickupTick = -1000;

    public void pickUpFromFloor() { pickupTick = tickCount; }

    public float floorPickupWeight(float age) {
        float t = age - pickupTick;
        float weight = com.stardew.craft.port.PortJava.clamp(Math.min(t / 7, (20 - t) / 9), 0, 1);
        return weight * weight * (3 - 2 * weight);
    }

    private int shelfReachTick = -1000;

    /** Farmer frame 15, held for the three half-second beats at the shelf. */
    public void reachShelf() {
        shelfReachTick = tickCount;
    }

    public float shelfReachWeight(float age) {
        float elapsed = age - shelfReachTick;
        float weight = com.stardew.craft.port.PortJava.clamp(Math.min(elapsed / 6, (30 - elapsed) / 7), 0, 1);
        return weight * weight * (3 - 2 * weight);
    }

    private int placeItemTick = -1000;

    /** Farmer frame 35. Extend at waist height, hold through the landing, then relax. */
    public void placeItemAtFeet() {
        placeItemTick = tickCount;
    }

    public void finishPlacingItem() {
        // Begin the four-tick rise when the script returns to a standing frame.
        placeItemTick = Math.min(placeItemTick, tickCount - 16);
    }

    public float placeItemWeight(float age) {
        float elapsed = age - placeItemTick;
        return com.stardew.craft.port.PortJava.clamp(Math.min(elapsed / 3, (20 - elapsed) / 4), 0, 1);
    }

    private boolean diningChair;
    public void sitInDiningChair() { diningChair = true; }
    public boolean isInDiningChair() { return diningChair; }

    private int shoreSeatAt = -1;
    private int shoreRiseAt = -1;

    /** Farmer frame 95 holds through the entire conversation on the sand. */
    public void settleOnSand() {
        shoreSeatAt = tickCount;
        shoreRiseAt = -1;
    }

    public void riseFromSand() {
        if (shoreSeatAt >= 0 && shoreRiseAt < 0) shoreRiseAt = tickCount;
    }

    public float shoreSeatWeight(float age) {
        if (shoreSeatAt < 0) return 0;
        float w = com.stardew.craft.port.PortJava.clamp((age - shoreSeatAt) / 12f, 0, 1);
        if (shoreRiseAt >= 0) w *= 1 - com.stardew.craft.port.PortJava.clamp((age - shoreRiseAt) / 12f, 0, 1);
        return w * w * (3 - 2 * w);
    }

    private int headScratchAt = -1000;

    private int recipePoseTick = -1;

    public void setRecipePose(boolean raised) {
        recipePoseTick = raised ? tickCount : -1;
    }

    public float recipePoseWeight(float age) {
        if (recipePoseTick < 0) return 0;
        float t = com.stardew.craft.port.PortJava.clamp((age - recipePoseTick) / 7, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public void scratchHead() { headScratchAt = tickCount; }

    public float headScratchWeight(float age) {
        float elapsed = age - headScratchAt;
        float weight = com.stardew.craft.port.PortJava.clamp(Math.min(elapsed / 4f, (16f - elapsed) / 4f), 0f, 1f);
        return weight * weight * (3 - 2 * weight);
    }

    private int grinStarted = -1;

    private float grinCycleTicks = 8;

    public void startGrin(double cycleSeconds) {
        grinCycleTicks = cycleSeconds > 0 ? (float) (cycleSeconds * 20) : 8;
        grinStarted = tickCount;
    }

    public void stopGrin() {
        grinStarted = -1;
    }

    public float grinLift(float age) {
        if (grinStarted < 0) return 0;
        return (1 - net.minecraft.util.Mth.cos((age - grinStarted) * net.minecraft.util.Mth.TWO_PI / grinCycleTicks)) * .5F;
    }

    private int startledAt = -1000;
    private int startleReleasedAt = -1000;

    /** Farmer frame 94. Hold until stopAnimation, with a short blend at each end. */
    public void startle() {
        startledAt = tickCount;
        startleReleasedAt = -1000;
    }

    public void releaseStartle() {
        if (startledAt >= 0 && startleReleasedAt < 0) startleReleasedAt = tickCount;
    }

    public float startleWeight(float ageInTicks) {
        if (startledAt < 0) return 0;
        float rise = net.minecraft.util.Mth.clamp((ageInTicks - startledAt) / 3, 0, 1);
        float release = startleReleasedAt < 0 ? 1
                : net.minecraft.util.Mth.clamp(1 - (ageInTicks - startleReleasedAt) / 5, 0, 1);
        return rise * release;
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    private int duckStarted = -1;

    public void enterLowDoorway() {
        duckStarted = tickCount;
    }

    public float doorwayDuck(float age) {
        if (duckStarted < 0) return 0;
        float t = com.stardew.craft.port.PortJava.clamp((age - duckStarted) / 6, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private boolean bathing;
    private int waterKissStart = -1;

    public void startBathing(boolean kiss) {
        if (!bathing) {
            for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values())
                setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
            bathing = true;
        }
        waterKissStart = kiss ? tickCount : -1;
    }

    public boolean isBathing() { return bathing; }
    public float waterKissWeight(float partial) {
        return waterKissStart < 0 ? 0 : com.stardew.craft.port.PortJava.clamp((tickCount + partial - waterKissStart) / 8, 0, 1);
    }

    public enum DevicePose { NONE, KNOCK, CONTACT, SHOCK, BURN, HEALED, LADDER, SKYWARD, KISS }
    private DevicePose devicePose = DevicePose.NONE;
    private int devicePoseStarted;

    public void setDevicePose(DevicePose pose) {
        devicePose = pose;
        devicePoseStarted = tickCount;
    }

    public DevicePose devicePose() { return devicePose; }
    public float devicePoseAge(float partial) { return tickCount + partial - devicePoseStarted; }

    private int telescopeChanged = -1;
    private boolean lookingThroughTelescope;

    public void lookThroughTelescope(boolean looking) {
        if (lookingThroughTelescope == looking) return;
        lookingThroughTelescope = looking;
        telescopeChanged = tickCount;
    }

    public float telescopeWeight(float partialTick) {
        if (telescopeChanged < 0) return 0;
        float t = com.stardew.craft.port.PortJava.clamp((tickCount + partialTick - telescopeChanged) / 12F, 0, 1);
        float eased = t * t * (3 - 2 * t);
        return lookingThroughTelescope ? eased : 1 - eased;
    }

    private int leanChanged = -1;
    private boolean leaning;

    public void setLeaning(boolean value) {
        if (leaning == value) return;
        leaning = value;
        leanChanged = tickCount;
    }

    public float leanWeight(float age) {
        if (leanChanged < 0) return 0;
        float t = com.stardew.craft.port.PortJava.clamp((age - leanChanged) / 7, 0, 1);
        float ease = t * t * (3 - 2 * t);
        return leaning ? ease : 1 - ease;
    }

    private boolean underQuilt;
    private int quiltTransition = -1;
    private net.minecraft.core.BlockPos quiltFoot;
    private net.minecraft.core.Direction quiltFacing;

    public float quiltWeight(float partialTick) {
        if (quiltTransition < 0) return 0;
        float t = com.stardew.craft.port.PortJava.clamp((EventPlayer.get().presentationTick() + partialTick - quiltTransition) / 12F, 0, 1);
        float eased = t * t * (3 - 2 * t);
        return underQuilt ? eased : 1 - eased;
    }

    public net.minecraft.core.BlockPos quiltFoot() { return quiltFoot; }
    public net.minecraft.core.Direction quiltFacing() { return quiltFacing; }

    private boolean hasRainHarp;
    private int harpMusicStart = -1;

    public void setRainHarp(boolean playing) {
        if (!hasRainHarp) {
            // Only the cinematic double puts away its equipment to hold the two-handed harp.
            setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        }
        hasRainHarp = true;
        harpMusicStart = playing ? EventPlayer.get().presentationTick() : -1;
    }

    public boolean hasRainHarp() { return hasRainHarp; }

    public float harpPluck(float partial) {
        if (harpMusicStart < 0) return 0;
        // Original 99,98,98,99,100,100 sequence, one frame every 308 milliseconds.
        float beat = ((EventPlayer.get().presentationTick() + partial - harpMusicStart) / 6.16f) % 6;
        int index = (int) beat;
        float t = com.stardew.craft.port.PortJava.clamp((beat - index - .54f) / .46f, 0, 1);
        t *= t * (3 - 2 * t);
        return net.minecraft.util.Mth.lerp(t, HARP_NOTES[index], HARP_NOTES[(index + 1) % 6]);
    }

    private static final float[] HARP_NOTES = {0, -1, -1, 0, 1, 1};

    public void setUnderQuilt(boolean covered) {
        if (underQuilt == covered) return;
        underQuilt = covered;
        quiltTransition = EventPlayer.get().presentationTick();
        if (covered) {
            var pos = blockPosition();
            var state = level().getBlockState(pos);
            quiltFacing = net.minecraft.core.Direction.SOUTH;
            quiltFoot = null;
            if (state.getBlock() instanceof com.stardew.craft.block.decor.BedDecorBlock bed) {
                quiltFoot = bed.resolveMainPos(level(), pos, state);
                quiltFacing = state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING);
            }
        }
    }

    public boolean isInHospitalBedScene() { return hospitalBed; }

    public void lieInHospitalBed() {
        hospitalBed=true;hospitalRecoveryStartTick=-1;
        collapsed=false;recoveryStartTick=-1;setWalking(false);
    }

    public void getUpFromHospitalBed() {
        if(hospitalBed && hospitalRecoveryStartTick<0) hospitalRecoveryStartTick=tickCount;
    }

    public float hospitalBedTime(float partialTick) {
        return hospitalRecoveryStartTick<0 ? -1 : tickCount-hospitalRecoveryStartTick+partialTick;
    }

    public void setCollapsed(boolean collapsed) {
        hospitalBed=false;hospitalRecoveryStartTick=-1;
        if (this.collapsed && !collapsed) recoveryStartTick = tickCount;
        if (collapsed) recoveryStartTick = -1;
        this.collapsed = collapsed;
        if (collapsed) {
            setWalking(false);
        }
    }

    /** -1 means no recovery. Uses the actor tick clock, never render-call count. */
    public float recoveryTime(float partialTick) {
        return recoveryStartTick < 0 ? -1 : tickCount - recoveryStartTick + partialTick;
    }

    public boolean isEatingItem() {
        return eatingItem;
    }

    public void setEatingItem(boolean eatingItem) {
        if (eatingItem) eatingStartedAt = tickCount;
        this.eatingItem = eatingItem;
    }

    public boolean tastingDish() {
        return eatingItem && EventPlayer.get().currentEvent() != null
                && "penny_taste_test".equals(EventPlayer.get().currentEvent().id());
    }

    public float tasteLift(float age) {
        float t = age - eatingStartedAt;
        float amount = com.stardew.craft.port.PortJava.clamp(Math.min(t / 14, (50 - t) / 14), 0, 1);
        return amount * amount * (3 - 2 * amount);
    }

    private int wateringStartedAt = -100;
    private int lastWaterDropTick = -1;

    public void startWatering() {
        wateringStartedAt = tickCount;
    }

    public boolean holdsWateringCan(float age) {
        return age >= wateringStartedAt && age < wateringStartedAt + 25;
    }

    public float pouringWeight(float age) {
        float t = age - wateringStartedAt;
        float amount = com.stardew.craft.port.PortJava.clamp(Math.min(t / 6, (25 - t) / 6), 0, 1);
        return amount * amount * (3 - 2 * amount);
    }

    public void dripFromSpout(org.joml.Vector3f modelPoint) {
        int t = tickCount - wateringStartedAt;
        if (t < 6 || t > 19 || lastWaterDropTick == tickCount) return;
        lastWaterDropTick = tickCount;
        var point = new net.minecraft.world.phys.Vec3(-modelPoint.x, 1.501 - modelPoint.y, modelPoint.z)
                .yRot((float) Math.toRadians(180 - yBodyRot)).add(position());
        for (int i = 0; i < 4; i++) {
            level().addParticle(net.minecraft.core.particles.ParticleTypes.FALLING_WATER,
                    point.x + (random.nextDouble() - .5) * .075, point.y,
                    point.z + (random.nextDouble() - .5) * .075, 0, -.12, 0);
        }
    }

    private int pierReceiveStartedAt = -100;

    public void receivePierCan() {
        pierReceiveStartedAt = tickCount;
    }

    public float pierReach(float age) {
        float elapsed = age - pierReceiveStartedAt;
        float reach = com.stardew.craft.port.PortJava.clamp(Math.min(elapsed / 12, (39 - elapsed) / 15), 0, 1);
        return reach * reach * (3 - 2 * reach);
    }

    public boolean hasSceneDrink() {
        var event = EventPlayer.get().currentEvent();
        if (event != null && com.stardew.craft.secretnote.SecretNoteStoryTriggerService.EVENT.equals(event.id())) {
            return getMainHandItem().is(com.stardew.craft.item.ModItems.IRIDIUM_MILK.get());
        }
        return event != null && ("elliott_saloon_toast".equals(event.id()) || isForestPierScene())
                && getMainHandItem().is(com.stardew.craft.item.ModItems.BEER.get());
    }

    public boolean isForestPierScene() {
        var event = EventPlayer.get().currentEvent();
        return event != null && "shane_forest_pier".equals(event.id());
    }

    public boolean isDrinkingSaloonBeer() {
        return eatingItem && getMainHandItem().is(com.stardew.craft.item.ModItems.BEER.get());
    }

    public float drinkLift(float age) {
        if (!eatingItem) return 0;
        float elapsed = age - eatingStartedAt;
        float lift = com.stardew.craft.port.PortJava.clamp(Math.min(elapsed / 8, (40 - elapsed) / 9), 0, 1);
        return lift * lift * (3 - 2 * lift);
    }

    private com.mojang.authlib.GameProfile broadcastProfile;
    public void setBroadcastProfile(com.mojang.authlib.GameProfile profile) { broadcastProfile = profile; }
    public com.mojang.authlib.GameProfile getBroadcastProfile() { return broadcastProfile; }

    public UUID getSkinSourcePlayerId() {
        return skinSourcePlayerId;
    }

    public void setSkinSourcePlayerId(UUID playerId) {
        this.skinSourcePlayerId = playerId;
    }

    public boolean isSlimSkinModel() {
        return slimSkinModel;
    }

    public void setSlimSkinModel(boolean slimSkinModel) {
        this.slimSkinModel = slimSkinModel;
    }

    public void wearFlowerDanceOutfit(FlowerDanceSide side) {
        flowerDanceSide = side;
    }

    public FlowerDanceSide flowerDanceSide() {
        return flowerDanceSide;
    }

    public void startFlowerDance(int presentationTick) {
        flowerDanceStart = presentationTick;
    }

    public int flowerDanceStart() {
        return flowerDanceStart;
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean isInvulnerableTo(@javax.annotation.Nonnull DamageSource source) { return true; }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    public boolean canBeCollidedWith() { return false; }

    @Override
    public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }

    @Override
    public Component getName() {
        return Component.translatable("entity.stardewcraft.player");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), 1.0);
    }
}
