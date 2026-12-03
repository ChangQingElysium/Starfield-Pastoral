package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import java.util.UUID;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Ownership is part of the stack, so vanilla item merging cannot mix two islands' rewards. */
@EventBusSubscriber(modid = "stardewcraft")
public final class WalnutDebris {
    public static final String FARM_ID = "stardewcraft_ginger_farm_instance";
    private static final String RETURN_POSITION = "stardewcraft_walnut_return_position";
    private static final String RETURN_DIMENSION = "stardewcraft_walnut_return_dimension";
    private WalnutDebris() {}

    public static Optional<UUID> owner(ItemStack stack) {
        var data = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.hasUUID(FARM_ID) ? Optional.of(data.getUUID(FARM_ID)) : Optional.empty();
    }

    @SubscribeEvent
    public static void retainFarmReward(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || !(event.getEntity() instanceof ItemEntity item)
                || !item.getItem().is(ModItems.GOLDEN_WALNUT.get())) return;
        // A finite source is committed when its debris is issued. Preserve it through unload,
        // reload and ordinary damage until an authorized farmer can pick it up.
        item.setUnlimitedLifetime();
        item.setInvulnerable(true);
        var data = item.getPersistentData();
        String dimension = item.level().dimension().location().toString();
        if (!dimension.equals(data.getString(RETURN_DIMENSION)) || !data.contains(RETURN_POSITION)) {
            var pos = item.blockPosition();
            int y = com.stardew.craft.port.PortJava.clamp(pos.getY(), item.level().getMinBuildHeight() + 1, item.level().getMaxBuildHeight() - 1);
            data.putLong(RETURN_POSITION, new BlockPos(pos.getX(), y, pos.getZ()).asLong());
            data.putString(RETURN_DIMENSION, dimension);
        }
    }

    /** Debris.isEssentialItem / findBestPlayer: give the drop its initial toss, then seek a farmer. */
    @SubscribeEvent
    public static void attractReward(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level)
                || !item.getItem().is(ModItems.GOLDEN_WALNUT.get())) return;
        if (item.getY() < level.getMinBuildHeight()) {
            var origin = BlockPos.of(item.getPersistentData().getLong(RETURN_POSITION));
            item.teleportTo(origin.getX() + .5, origin.getY() + .5, origin.getZ() + .5);
            item.setDeltaMovement(Vec3.ZERO);
            item.setNoGravity(true);
            item.hasImpulse = true;
        }
        if (item.hasPickUpDelay() || item.tickCount < 12) return;
        var farm = owner(item.getItem());
        if (farm.isEmpty()) return;
        var from = item.getBoundingBox().getCenter();
        var pos = item.blockPosition();
        int floor = VolcanoPassages.floorAt(level, pos);
        boolean indoors = IslandClimate.indoorRoom(level, pos);
        Vec3 destination = null;
        double best = Double.POSITIVE_INFINITY;
        for (var player : level.getChunkSource().chunkMap.getPlayers(item.chunkPosition(), false)) {
            double distance = item.distanceToSqr(player);
            if (distance >= best || !player.isAlive() || player.isSpectator()
                    || com.stardew.craft.port.PortEntities.getTarget(item) != null && !com.stardew.craft.port.PortEntities.getTarget(item).equals(player.getUUID())
                    || !IslandContext.canModify(player, farm.get())) continue;
            var feet = player.blockPosition();
            if (floor != VolcanoPassages.floorAt(level, feet) || indoors != IslandClimate.indoorRoom(level, feet)
                    || IslandWeather.host(level, feet).filter(farm.get()::equals).isEmpty()) continue;
            var target = player.position().add(0, .65, 0);
            var path = level.clip(new ClipContext(from, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, item));
            if (path.getType() != HitResult.Type.MISS) {
                // A walnut can bounce behind its own stem. Rise above the bush only if both legs are clear.
                if (!level.getBlockState(path.getBlockPos()).is(GingerIslandBlocks.get("ginger_golden_walnut_bush_rework"))
                        || from.distanceToSqr(path.getLocation()) > 4) continue;
                var above = new Vec3(from.x, Math.max(from.y + .5, path.getBlockPos().getY() + 2.1), from.z);
                if (level.clip(new ClipContext(from, above, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, item)).getType() != HitResult.Type.MISS
                        || level.clip(new ClipContext(above, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, item)).getType() != HitResult.Type.MISS) continue;
                target = above;
            }
            destination = target;
            best = distance;
        }
        if (destination == null) return;
        var delta = destination.subtract(from);
        double distance = delta.length();
        if (distance < .05) return;
        var desired = delta.scale(Math.min(.42, distance) / distance);
        var motion = item.getDeltaMovement().lerp(desired, .32);
        if (!item.isNoGravity() && item.getMaxHeightFluidType().isAir()) motion = motion.add(0, 0.04D, 0);
        item.setDeltaMovement(motion);
        item.hasImpulse = true;
    }

    public static void limitedStoneDrop(ServerLevel level, BlockPos pos, String key) {
        if (level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            limitedReward(level, pos, IslandWeather.host(level, pos), key, 5);
        }
    }

    static void limitedReward(ServerLevel level, BlockPos pos, Optional<UUID> farm, String key, int limit) {
        var ledger = farm.map(id -> GoldenWalnutData.get(level.getServer(), id))
                .orElseGet(() -> GoldenWalnutData.get(level.getServer()));
        if (ledger.limitedDrops(key) < limit && tryReward(level, pos, 1, farm)) {
            ledger.reserveLimitedDrop(key, limit);
        }
    }

    /** Scene rewards are not block loot; preserve the paying island even when the visitor moves. */
    public static void reward(ServerLevel level, BlockPos pos, int count, Optional<UUID> farm) {
        tryReward(level, pos, count, farm);
    }

    public static boolean tryReward(ServerLevel level, BlockPos pos, int count, Optional<UUID> farm) {
        return spawn(level, pos, count, farm, null);
    }

    static boolean presentToFarmer(ServerLevel level, BlockPos from, BlockPos farmer, int count, UUID farm) {
        return spawn(level, from, count, Optional.of(farm), farmer);
    }

    static boolean tossToShore(ServerLevel level, BlockPos from, BlockPos landing, UUID farm) {
        return spawn(level, from, 1, Optional.of(farm), landing);
    }

    private static boolean spawn(ServerLevel level, BlockPos pos, int count, Optional<UUID> farm, BlockPos landing) {
        if (count < 1) return false;
        ItemStack stack = new ItemStack(ModItems.GOLDEN_WALNUT.get(), count);
        farm.ifPresent(id -> CustomData.update(DataComponents.CUSTOM_DATA, stack,
                data -> data.putUUID(FARM_ID, id)));
        ItemEntity entity = new ItemEntity(level, pos.getX() + level.random.nextFloat() * .5 + .25,
                pos.getY() + level.random.nextFloat() * .5 + .25,
                pos.getZ() + level.random.nextFloat() * .5 + .25, stack);
        if (landing != null) {
            // A short upward arc clears the reef. Horizontal item motion decays by .98 per tick.
            double flight = 22;
            double horizontal = (1 - Math.pow(.98, flight)) / .02;
            entity.setDeltaMovement((landing.getX() + .5 - entity.getX()) / horizontal,
                    .36, (landing.getZ() + .5 - entity.getZ()) / horizontal);
        }
        entity.setDefaultPickUpDelay();
        return level.addFreshEntity(entity);
    }
}
