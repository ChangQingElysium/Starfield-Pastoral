package com.stardew.craft.warp;

import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.utility.WizardBuildingKind;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.GingerIslandArrivalService;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.network.payload.MagicWarpFlashPayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Server-authoritative implementation of {@code Building.PerformObeliskWarp}. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ObeliskWarpService {
    private static final String PENDING_START = "stardewcraft_obelisk_warp_start";
    private static final String PENDING_KIND = "stardewcraft_obelisk_warp_kind";
    private static final String PENDING_ISLAND = "stardewcraft_obelisk_island_destination";
    private static final String RETURN_FARM = "stardewcraft_obelisk_return_farm";
    private static final String TOTEM_FARE = "stardewcraft_return_totem_fare";
    private static final String TOTEM_ORIGIN = "stardewcraft_return_totem_origin";
    private static final String TOTEM_CHANT = "stardewcraft_return_totem_chant";
    private static final String PREVIOUS_INVISIBLE = "stardewcraft_obelisk_previous_invisible";
    private static final String PREVIOUS_INVULNERABLE = "stardewcraft_obelisk_previous_invulnerable";
    private static final int START_FADE_AT = 20;
    private static final int FADE_TICKS = 10;
    private static final int WARP_AT = START_FADE_AT + FADE_TICKS;
    private static final net.minecraft.server.level.TicketType<java.util.UUID> ISLAND_ARRIVAL =
            net.minecraft.server.level.TicketType.create("stardewcraft:island_obelisk_arrival", java.util.UUID::compareTo, WARP_AT + 20);

    private ObeliskWarpService() {
    }

    public static boolean begin(ServerPlayer player, WizardBuildingKind kind) {
        if (!player.isAlive() || player.getPersistentData().contains(PENDING_START)) {
            return false;
        }
        if (kind == WizardBuildingKind.ISLAND_OBELISK) {
            return GingerIslandArrivalService.prepare(player, destination -> {
                if (!beginSequence(player, kind.ordinal(), destination)) return;
                // The landing and its marker must stay loaded through the fade and final safety check.
                var chunks = destination.level(player.server).getChunkSource();
                var arrival = new net.minecraft.world.level.ChunkPos(destination.feet());
                var marker = new net.minecraft.world.level.ChunkPos(destination.feet().north());
                chunks.addRegionTicket(ISLAND_ARRIVAL, arrival, 0, player.getUUID());
                if (!marker.equals(arrival)) chunks.addRegionTicket(ISLAND_ARRIVAL, marker, 0, player.getUUID());
            });
        }
        if (destination(kind) == null) {
            return false;
        }
        // Building.cs returns after dismounting; a second interaction starts the warp.
        if (kind == WizardBuildingKind.DESERT_OBELISK && player.isPassenger()) {
            player.stopRiding();
            return true;
        }

        return beginSequence(player, kind.ordinal(), null);
    }

    public static boolean beginFarmReturn(ServerPlayer player) {
        return beginFarmReturn(player, 0);
    }

    /** The night market invokes the farm totem with a two-second chant before the shared warp. */
    public static boolean beginFarmReturn(ServerPlayer player, int fare) {
        var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) {
            HudHintPayload.send(player, "stardewcraft.warp.farm.unavailable");
            return false;
        }
        if (!beginSequence(player, -1, null, fare)) return false;
        player.getPersistentData().putUUID(RETURN_FARM, farm.getInstanceId());
        return true;
    }

    private static boolean beginSequence(ServerPlayer player, int kind,
                                         GingerIslandArrivalService.Destination islandDestination) {
        return beginSequence(player, kind, islandDestination, 0);
    }

    private static boolean beginSequence(ServerPlayer player, int kind,
                                         GingerIslandArrivalService.Destination islandDestination, int fare) {
        if (!player.isAlive() || player.getPersistentData().contains(PENDING_START)) return false;
        if (islandDestination != null) {
            var tag = new CompoundTag();
            tag.putString("dimension", islandDestination.dimension().toString());
            tag.putLong("feet", islandDestination.feet().asLong());
            tag.putUUID("farm", islandDestination.farmId());
            tag.putString("location", islandDestination.locationId().toString());
            player.getPersistentData().put(PENDING_ISLAND, tag);
        }

        player.closeContainer();
        player.stopUsingItem();
        player.setDeltaMovement(Vec3.ZERO);
        player.getPersistentData().putLong(PENDING_START, player.serverLevel().getGameTime());
        player.getPersistentData().putInt(PENDING_KIND, kind);
        player.getPersistentData().putBoolean(PREVIOUS_INVISIBLE, player.isInvisible());
        player.getPersistentData().putBoolean(PREVIOUS_INVULNERABLE, player.isInvulnerable());
        player.setInvulnerable(true);
        if (fare > 0) {
            var tag = player.getPersistentData();
            tag.putInt(TOTEM_FARE, fare);
            tag.putBoolean(TOTEM_CHANT, true);
            tag.putLong(PENDING_START, player.serverLevel().getGameTime() + 40);
            var origin = new CompoundTag();
            origin.putDouble("x", player.getX());
            origin.putDouble("y", player.getY());
            origin.putDouble("z", player.getZ());
            tag.put(TOTEM_ORIGIN, origin);
            player.serverLevel().playSound(null, player.blockPosition(), ModSounds.WARRIOR.get(), SoundSource.PLAYERS, 1, 1);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new com.stardew.craft.network.payload.FarmTotemChantPayload(player.getId(), player.serverLevel().getGameTime()));
        } else {
            startDeparture(player);
        }
        return true;
    }

    private static void startDeparture(ServerPlayer player) {
        player.setInvisible(true);

        spawnBurst(player.serverLevel(), player.position());
        player.serverLevel().playSound(null, player.blockPosition(),
                ModSounds.WAND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        PacketDistributor.sendToPlayer(player, new MagicWarpFlashPayload((byte) 0));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.getPersistentData().contains(PENDING_START)) {
            return;
        }
        long elapsed = player.serverLevel().getGameTime()
                - player.getPersistentData().getLong(PENDING_START);
        var state = player.getPersistentData();
        if (state.contains(TOTEM_ORIGIN)) {
            if (!ModDimensions.STARDEW_VALLEY.equals(player.level().dimension())) {
                clear(player);
                return;
            }
            var origin = state.getCompound(TOTEM_ORIGIN);
            double x = origin.getDouble("x"), y = origin.getDouble("y"), z = origin.getDouble("z");
            if (player.distanceToSqr(x, y, z) > .01) {
                player.connection.teleport(x, y, z, player.getYRot(), player.getXRot());
            }
            if (elapsed >= -40 && elapsed < 0) {
                player.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }
        if (elapsed < 0 || elapsed > 200) {
            clear(player);
            return;
        }

        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;
        if (state.getBoolean(TOTEM_CHANT)) {
            state.remove(TOTEM_CHANT);
            startDeparture(player);
        }
        if (elapsed >= 0 && elapsed <= 8) {
            spawnSweepStep(player.serverLevel(), player.position(), (int) elapsed);
        }
        if (elapsed == START_FADE_AT) {
            PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 0, FADE_TICKS));
        } else if (elapsed >= WARP_AT) {
            performWarp(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }

    private static void performWarp(ServerPlayer player) {
        int ordinal = player.getPersistentData().getInt(PENDING_KIND);
        WizardBuildingKind[] kinds = WizardBuildingKind.values();
        if (ordinal == -1 && player.getPersistentData().hasUUID(RETURN_FARM)) {
            var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
            ServerLevel target = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
            if (target != null && farm != null && farm.getInstanceId().equals(player.getPersistentData().getUUID(RETURN_FARM))) {
                var feet = com.stardew.craft.item.totem.TeleportTotemItem.findNearbyStandablePosition(
                        target, farm.getFarmTotemPos(), true);
                int fare = player.getPersistentData().getInt(TOTEM_FARE);
                if (feet == null) {
                    HudHintPayload.send(player, "stardewcraft.mini_obelisk.needs_space");
                } else if (fare > 0 && !com.stardew.craft.player.PlayerStardewDataAPI.removeMoney(player, fare)) {
                    com.stardew.craft.network.ObjectDialogueService.show(player, "stardewcraft.night_market.warper.no_money");
                } else {
                    ModTeleport.to(player, target, feet, player.getYRot(), player.getXRot());
                }
            }
        } else if (ordinal < 0 || ordinal >= kinds.length) {
            clear(player);
            return;
        } else if (kinds[ordinal] == WizardBuildingKind.ISLAND_OBELISK) {
            var tag = player.getPersistentData().getCompound(PENDING_ISLAND);
            try {
                var dimension = ResourceLocation.tryParse(tag.getString("dimension"));
                var location = ResourceLocation.tryParse(tag.getString("location"));
                if (dimension == null || location == null || !tag.hasUUID("farm")) throw new IllegalArgumentException("Invalid island destination");
                var island = new GingerIslandArrivalService.Destination(
                        dimension, BlockPos.of(tag.getLong("feet")), tag.getUUID("farm"), location);
                if (GingerIslandArrivalService.isUsable(player, island)) {
                    ModTeleport.to(player, island.level(player.server), island.feet(), player.getYRot(), player.getXRot());
                    GingerIslandArrivalService.recordVisit(player, island);
                } else GingerIslandArrivalService.unavailable(player);
            } catch (IllegalArgumentException invalid) {
                GingerIslandArrivalService.unavailable(player);
            }
        } else {
            Vec3 destination = destination(kinds[ordinal]);
            ServerLevel target = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
            if (destination != null && target != null) {
                ModTeleport.to(player, target, destination.x, destination.y, destination.z,
                        player.getYRot(), player.getXRot());
            }
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        restorePlayerState(player);
        PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 1, FADE_TICKS));
        clearKeys(player);
    }

    private static void spawnBurst(ServerLevel level, Vec3 center) {
        for (int i = 0; i < 12; i++) {
            level.sendParticles(ModParticles.MAGIC_WARP_BURST.get(),
                    center.x + level.random.nextDouble() * 7.0D - 4.0D,
                    center.y + 0.25D + level.random.nextDouble() * 2.5D,
                    center.z + level.random.nextDouble() * 7.0D - 4.0D,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnSweepStep(ServerLevel level, Vec3 center, int step) {
        int firstIndex = step * 2;
        for (int offset = 0; offset < 2; offset++) {
            int index = firstIndex + offset;
            if (index > 16) {
                return;
            }
            level.sendParticles(ModParticles.MAGIC_WARP_SWEEP.get(),
                    center.x + 8.0D - index, center.y + 0.5D, center.z,
                    1, 0.0D, 0.0D, 0.0D, -0.00390625D);
        }
    }

    private static void clear(ServerPlayer player) {
        restorePlayerState(player);
        clearKeys(player);
    }

    private static void restorePlayerState(ServerPlayer player) {
        if (player.getPersistentData().contains(PREVIOUS_INVISIBLE)) {
            player.setInvisible(player.getPersistentData().getBoolean(PREVIOUS_INVISIBLE));
        }
        if (player.getPersistentData().contains(PREVIOUS_INVULNERABLE)) {
            player.setInvulnerable(player.getPersistentData().getBoolean(PREVIOUS_INVULNERABLE));
        }
    }

    private static void clearKeys(ServerPlayer player) {
        player.getPersistentData().remove(PENDING_START);
        player.getPersistentData().remove(PENDING_KIND);
        player.getPersistentData().remove(PENDING_ISLAND);
        player.getPersistentData().remove(RETURN_FARM);
        player.getPersistentData().remove(TOTEM_FARE);
        player.getPersistentData().remove(TOTEM_CHANT);
        player.getPersistentData().remove(TOTEM_ORIGIN);
        player.getPersistentData().remove(PREVIOUS_INVISIBLE);
        player.getPersistentData().remove(PREVIOUS_INVULNERABLE);
    }

    private static Vec3 destination(WizardBuildingKind kind) {
        return switch (kind) {
            // Keep the exact landing centers used by the original warp-wand destinations.
            case EARTH_OBELISK -> new Vec3(75.5D, 81.0D, -104.5D);
            case WATER_OBELISK -> new Vec3(44.5D, 60.0D, 94.5D);
            case DESERT_OBELISK -> new Vec3(-202.5D, 64.0D, -156.5D);
            case JUNIMO_HUT, ISLAND_OBELISK, GOLD_CLOCK -> null;
        };
    }
}
