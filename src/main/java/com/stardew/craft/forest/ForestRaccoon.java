package com.stardew.craft.forest;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Each visitor sees their own farm's household at the same forest clearing. */
@EventBusSubscriber(modid = "stardewcraft")
public final class ForestRaccoon extends Entity {
    static final Vec3 FATHER = new Vec3(-127.5, 64, 15.5);
    static final Vec3 MOTHER = new Vec3(-125.5, 64, 15.5);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> MRS =
            SynchedEntityData.defineId(ForestRaccoon.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> KITS =
            SynchedEntityData.defineId(ForestRaccoon.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private UUID visitor;
    UUID farm;
    private int answerAt = -1;
    public int reactionTick = -100;

    public ForestRaccoon(EntityType<? extends ForestRaccoon> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    static boolean movedIn(CompoundTag family, int day) {
        return family.contains("RepairDay") && day > family.getInt("RepairDay");
    }

    @SubscribeEvent
    public static void approach(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0)
            showFor(player);
    }

    static void showFor(ServerPlayer player) {
        var level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        boolean atHome = player.distanceToSqr(FATHER) <= 64 * 64;
        boolean inForest = player.getX() >= -194 && player.getX() <= -47 && player.getY() >= 50
                && player.getY() <= 74 && player.getZ() >= -12 && player.getZ() <= 138;
        if (!atHome && !inForest) return;
        var key = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        if (key == null) return;
        var family = RaccoonStump.family(player.server, key);
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (!movedIn(family, day)) return;
        int kits = kitCount(family, day);
        if (kits == 8 && inForest && !player.isSpectator())
            com.stardew.craft.player.HatShopAchievements.metRaccoonFamily(player);
        if (!atHome) return;
        var father = showResident(player, key, false, FATHER);
        if (father != null) father.entityData.set(KITS, kits);
        if (wifeMovedIn(family, day)) showResident(player, key, true, MOTHER);
    }

    static boolean wifeMovedIn(CompoundTag family, int day) {
        int fed = family.getInt("TimesFed");
        return movedIn(family, day) && (fed > 1 || fed == 1 && day - family.getInt("LastDeliveryDay") >= 7);
    }

    int kits() { return entityData.get(KITS); }

    static int kitCount(CompoundTag family, int day) {
        if (!movedIn(family, day)) return 0;
        int established = family.getInt("TimesFed") - 1;
        if (day - family.getInt("LastDeliveryDay") < 7) established--;
        return com.stardew.craft.port.PortJava.clamp(established, 0, 8);
    }

    public static boolean readyForFinale(ServerPlayer player) {
        var key = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        if (key == null) return false;
        var clock = StardewTimeManager.get();
        int dusk = switch (clock.getCurrentSeason()) { case 2 -> 17; case 3 -> 15; default -> 18; };
        return kitCount(RaccoonStump.family(player.server, key), clock.getAbsoluteDay()) == 8
                && clock.getHour() < dusk
                && !com.stardew.craft.weather.WeatherManager.isRaining(player.level())
                && !com.stardew.craft.weather.WeatherManager.isSnowing(player.level());
    }

    public static int deliveries(ServerPlayer player) {
        var key = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        return key == null ? 0 : RaccoonStump.family(player.server, key).getInt("TimesFed");
    }

    public static boolean canTrade(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || player.distanceToSqr(MOTHER) > 100) return false;
        return !player.serverLevel().getEntitiesOfClass(ForestRaccoon.class, AABB.ofSize(MOTHER, 2, 3, 2),
                actor -> actor.wife() && actor.canServe(player)).isEmpty();
    }

    private static ForestRaccoon showResident(ServerPlayer player, UUID key, boolean wife, Vec3 stand) {
        var level = player.serverLevel();
        var present = level.getEntitiesOfClass(ForestRaccoon.class, AABB.ofSize(stand, 2, 3, 2), actor ->
                actor.wife() == wife && player.getUUID().equals(actor.visitor) && key.equals(actor.farm));
        if (!present.isEmpty()) return com.stardew.craft.port.PortJava.getFirst(present);
        var actor = ModEntities.FOREST_RACCOON.get().create(level);
        if (actor == null) return null;
        actor.visitor = player.getUUID();
        actor.farm = key;
        actor.entityData.set(MRS, wife);
        actor.setPos(stand);
        return level.addFreshEntity(actor) ? actor : null;
    }

    boolean wife() { return entityData.get(MRS); }

    boolean canServe(ServerPlayer player) {
        return isAlive() && player.isAlive() && !player.isSpectator() && player.level() == level()
                && PortEntities.canInteractWithEntity(player, this, 0) && player.getUUID().equals(visitor)
                && farm.equals(FarmInstanceRegistry.get(player.server).getOwnerForPlayer(visitor))
                && present(player);
    }

    private boolean present(ServerPlayer player) {
        var family = RaccoonStump.family(player.server, farm);
        int today = StardewTimeManager.get().getAbsoluteDay();
        return wife() ? wifeMovedIn(family, today) : movedIn(family, today);
    }

    @Override public boolean broadcastToPlayer(ServerPlayer player) { return player.getUUID().equals(visitor); }
    @Override public boolean isPickable() { return isAlive(); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        var nearby = level().getPlayerByUUID(visitor);
        if (!(nearby instanceof ServerPlayer player) || player.distanceToSqr(this) > 66 * 66
                || tickCount % 20 == 0 && !farm.equals(FarmInstanceRegistry.get(player.server).getOwnerForPlayer(visitor))) {
            discard();
        } else if (answerAt >= 0 && tickCount >= answerAt) {
            answerAt = -1;
            if (canServe(player) && player.containerMenu == player.inventoryMenu) {
                if (wife()) com.stardew.craft.shop.ShopService.open(player, "Raccoon");
                else RaccoonMenu.open(player, this);
            }
        }
    }

    @Override public InteractionResult interact(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!(who instanceof ServerPlayer player) || !canServe(player)) return InteractionResult.PASS;
        if (answerAt < 0) {
            player.playNotifySound(ModSounds.FOREST_RACCOON.get(), SoundSource.NEUTRAL, 1, wife() ? 1.2F : 1);
            level().broadcastEntityEvent(this, (byte) 60);
            answerAt = tickCount + 6;
        }
        return InteractionResult.CONSUME;
    }

    @Override public void handleEntityEvent(byte event) {
        if (event == 60) reactionTick = tickCount;
        else super.handleEntityEvent(event);
    }

    @Override protected void defineSynchedData() { this.entityData.define(MRS, false); this.entityData.define(KITS, 0); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
