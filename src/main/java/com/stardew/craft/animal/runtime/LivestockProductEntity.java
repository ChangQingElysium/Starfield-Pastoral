package com.stardew.craft.animal.runtime;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.building.runtime.BuildingService;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.inventory.FarmBackpack;
import com.stardew.craft.player.ForagingProfessionRules;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.ProfessionType;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Ledger-owned floor product. No merging, hopper extraction or five-minute despawn. */
public final class LivestockProductEntity extends Entity {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(LivestockProductEntity.class, EntityDataSerializers.ITEM_STACK);
    // Adjacent pickups can touch the same player every tick. Notify once per encounter.
    private static final java.util.Map<ServerPlayer, Integer> LAST_BLOCKED_TOUCH = new java.util.WeakHashMap<>();
    public LivestockProductEntity(EntityType<? extends LivestockProductEntity> type, Level level) {
        super(type, level); setNoGravity(true); noPhysics = true;
    }
    @Override protected void defineSynchedData() { this.entityData.define(ITEM, ItemStack.EMPTY); }
    public ItemStack getItem() { return entityData.get(ITEM); }
    public void setItem(ItemStack stack) { entityData.set(ITEM, stack.copy()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    public static ItemStack stack(LivestockWorldData.Product egg, ServerLevel level) {
        if(!egg.stackData().isEmpty())return PortItemStacks.parseOptional(level.registryAccess(),egg.stackData());
        return LivestockProducts.stack(egg.item(), egg.count(), egg.quality());
    }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public void tick() {
        super.tick(); setDeltaMovement(0, 0, 0);
        if (!(level() instanceof ServerLevel level)) return;
        var egg = LivestockWorldData.get(level.getServer()).egg(getUUID());
        var buildings = BuildingWorldData.get(level.getServer());
        var home = egg == null ? null : buildings.find(egg.home());
        // A move changes the home anchor even for outdoor finds that stay put. The receipt
        // already records the exact cell where this pickup belongs after transfer.
        if (egg == null || LivestockHomes.suspended(buildings, home) || !blockPosition().equals(egg.position())) discard();
    }
    private LivestockWorldData.Product eligible(ServerPlayer player, LivestockWorldData data, BuildingWorldData buildings) {
        if (isRemoved() || level() != player.level()) return null;
        var egg = data.egg(getUUID());
        if (egg == null || !blockPosition().equals(egg.position())) return null;
        var home = buildings.find(egg.home());
        return LivestockHomes.suspended(buildings, home) || !BuildingService.canManage(player, home) ? null : egg;
    }

    @Override public void playerTouch(Player player) {
        if (!(player instanceof ServerPlayer farmer) || isRemoved()) return;
        var data = LivestockWorldData.get(farmer.server);
        if (data.pickups.waitingForRetry(farmer.server)) return;
        var buildings = BuildingWorldData.get(farmer.server);
        var egg = eligible(farmer, data, buildings);
        if (egg == null) return;
        var first = stack(egg, farmer.serverLevel());
        if (first.isEmpty()) return;
        if (!data.pickups.deliver(farmer)) {
            blocked(farmer);
            return;
        }
        var claims = new ArrayList<LivestockPickups.Claim>();
        if (egg.truffle()) {
            // Each truffle can level up foraging before the next quality roll.
            var reward = truffle(farmer, egg);
            if (!LivestockProducts.fits(farmer, reward)) {
                blocked(farmer);
                return;
            }
            int bonus = reward.getCount() - 1;
            claims.add(new LivestockPickups.Claim(this, egg, reward, egg.count() + bonus));
        } else {
            var slots = new ArrayList<>(FarmBackpack.availableItems(farmer.getInventory()));
            int limit = farmer.getInventory().getMaxStackSize();
            if (!LivestockProducts.reserve(slots, limit, first)) {
                blocked(farmer);
                return;
            }
            claims.add(new LivestockPickups.Claim(this, egg, first, egg.count()));
            appendContacts(farmer, data, buildings, slots, limit, claims);
        }
        if (!data.pickups.claim(farmer, data, claims)) return;
        for (var claim : claims) {
            var entity = claim.entity();
            level().playSound(null, entity.blockPosition(), net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
                    net.minecraft.sounds.SoundSource.PLAYERS, .2f, 1.1f);
            entity.discard();
        }
    }

    // Match Player.aiStep's walking and mounted contact boxes and iteration order.
    // Stop at other interactions: an intervening touch can change the backpack.
    // Direct single-entity calls outside that box must never pull in nearby drops.
    private void appendContacts(ServerPlayer player, LivestockWorldData data, BuildingWorldData buildings,
                                List<ItemStack> slots, int limit, List<LivestockPickups.Claim> claims) {
        var mount = player.getVehicle();
        var bounds = mount != null && !mount.isRemoved()
                ? player.getBoundingBox().minmax(mount.getBoundingBox()).inflate(1, 0, 1)
                : player.getBoundingBox().inflate(1, .5, 1);
        var contacts = level().getEntities(player, bounds);
        int first = contacts.indexOf(this);
        if (first < 0) return;
        for (int i = first + 1; i < contacts.size(); i++) {
            var next = contacts.get(i);
            if (next.isRemoved() || next.getType() == EntityType.EXPERIENCE_ORB) continue;
            if (!(next instanceof LivestockProductEntity product)) break;
            var egg = product.eligible(player, data, buildings);
            if (egg == null) continue;
            if (egg.truffle()) break;
            var stack = stack(egg, player.serverLevel());
            if (LivestockProducts.reserve(slots, limit, stack))
                claims.add(new LivestockPickups.Claim(product, egg, stack, egg.count()));
        }
    }

    private static ItemStack truffle(ServerPlayer player, LivestockWorldData.Product egg) {
        var random = StardewDeterministicRandom.create(egg.id().getLeastSignificantBits(),
                StardewTimeManager.get().getAbsoluteDay(), 0);
        int foraging = PlayerStardewDataAPI.getSkillLevel(player, SkillType.FORAGING);
        int quality = PlayerStardewDataAPI.hasProfession(player, ProfessionType.BOTANIST) ? 4
                : random.nextDouble() < foraging / 30f ? 2 : random.nextDouble() < foraging / 15f ? 1 : 0;
        var stack = LivestockProducts.stack("truffle", 1, quality);
        if (ForagingProfessionRules.hasGathererBonus(player, random.nextDouble())
                && LivestockProducts.fits(player, stack.copyWithCount(2))) stack.grow(1);
        return stack;
    }

    private static void blocked(ServerPlayer player) {
        int now = player.server.getTickCount();
        var previous = LAST_BLOCKED_TOUCH.put(player, now);
        if (previous == null || now - previous > 40) LivestockService.message(player, "inventory_full");
    }
}
