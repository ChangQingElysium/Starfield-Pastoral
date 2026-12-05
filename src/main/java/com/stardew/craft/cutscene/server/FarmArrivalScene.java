package com.stardew.craft.cutscene.server;

import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.cutscene.StardewCutsceneTriggers;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.farm.GrandpaEvaluation;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Farm visits use the active household's outdoor entrances and porch. */
public final class FarmArrivalScene {
    private static final ResourceLocation TYPE = new ResourceLocation(StardewCraft.MODID, "farm_arrival");

    private static final ResourceLocation OWNER_TYPE = new ResourceLocation(StardewCraft.MODID, "farm_owner_arrival");

    private static final ResourceLocation SPOUSE_TYPE = new ResourceLocation(StardewCraft.MODID, "spouse_farm_arrival");

    private static final ResourceLocation HOME_TYPE = new ResourceLocation(StardewCraft.MODID, "spouse_home_entry");
    private static final ResourceLocation FROG_HOME = new ResourceLocation(StardewCraft.MODID, "sebastian_frog_home_entry");
    private static final ResourceLocation REUNION = new ResourceLocation(StardewCraft.MODID, "spouse_bed_reunion");
    private static final java.util.Map<ServerPlayer, BlockPos> enteredDoors = new java.util.WeakHashMap<>();

    private record Visit(FarmInstance farm, Vec3 position, Vec3 previous, BlockPos enteredDoor, boolean outdoors, boolean arrived, int day, boolean firstMorningSample, boolean sleeping) {}
    private static final java.util.Map<ServerPlayer, Visit> visits = new java.util.WeakHashMap<>();

    private FarmArrivalScene() {}

    public static void bootstrap() {
        StardewCutsceneTriggers.register(REUNION, Codec.STRING.fieldOf("npc").codec(), (player, npc) -> {
            var visit = visits.get(player);
            if (visit == null || player.isSpectator() || player.isSleeping()) return false;
            var home = marriedHome(player, npc);
            return home != null && home.farm() == visit.farm && home.contains(player.blockPosition())
                    && (visit.firstMorningSample || home.position(9, 1, 9).equals(visit.enteredDoor)
                        || visit.previous != null && !home.contains(BlockPos.containing(visit.previous)))
                    && com.stardew.craft.farm.FarmhouseInterior.bedAt(player.serverLevel(), home) != null;
        });
        StardewCutsceneTriggers.register(HOME_TYPE, Codec.STRING.fieldOf("npc").codec(), (player, npc) -> {
            var visit = visits.get(player);
            if (visit == null || player.isSleeping() || player.isSpectator()) return false;
            var home = marriedHome(player, npc);
            if (home == null || home.farm() != visit.farm || !home.contains(player.blockPosition())) return false;
            if (!enteredHome(visit, home)) return false;
            var actor = com.stardew.craft.npc.runtime.NpcSpawnManager.getTrackedNpc(player.serverLevel(), npc);
            return actor != null && home.contains(actor.blockPosition());
        });
        StardewCutsceneTriggers.register(FROG_HOME, Codec.unit(Unit.INSTANCE), (player, ignored) -> {
            var visit = visits.get(player);
            if (visit == null || player.isSleeping() || player.isSpectator()) return false;
            var home = marriedHome(player, "sebastian");
            return home != null && home.farm() == visit.farm && home.contains(player.blockPosition())
                    && enteredHome(visit, home);
        });
        StardewCutsceneTriggers.register(SPOUSE_TYPE, Codec.STRING.fieldOf("npc").codec(), (player, npc) -> {
            var visit = visits.get(player);
            if (!eligible(player, visit)) return false;
            var home = marriedHome(player, npc);
            return home != null && home.farm() == visit.farm;
        });
        StardewCutsceneTriggers.register(OWNER_TYPE, Codec.unit(Unit.INSTANCE), (player, ignored) -> {
            var visit = visits.get(player);
            return eligible(player, visit) && visit.farm.getOwnerUUID().equals(player.getUUID());
        });
        StardewCutsceneTriggers.register(TYPE, Codec.unit(Unit.INSTANCE), (player, ignored) -> eligible(player, visits.get(player)));
    }

    private static boolean enteredHome(Visit visit, SpouseResidence home) {
        return home.position(9, 1, 9).equals(visit.enteredDoor)
                || visit.previous != null && !home.contains(BlockPos.containing(visit.previous));
    }

    private static boolean eligible(ServerPlayer player, Visit visit) {
        return visit != null && visit.arrived && !player.isSleeping() && !player.isSpectator();
    }

    /** Sample every trigger scan, including when friendship or the clock rejects the event. */
    public static void sample(ServerPlayer player) {
        var door = enteredDoors.remove(player);
        boolean warp = teleportedArrivals.remove(player);
        var farm = farmOf(player);
        if (farm == null) {
            visits.remove(player);
            return;
        }
        var feet = player.blockPosition();
        boolean entrance = atEntrance(feet, farm);
        boolean outdoors = entrance || farm.contains(feet);
        var last = visits.get(player);
        boolean entered = (warp && outdoors) || (entrance && (last == null || last.farm != farm || !last.outdoors));
        if (!entered && last != null && last.farm == farm) {
            entered = leftFarmhouse(player, farm, last.position);
        }
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        boolean firstAwake = last == null || last.day != day || last.sleeping;
        var visit = new Visit(farm, player.position(), last == null ? null : last.position, door, outdoors,
                entered, day, firstAwake, player.isSleeping());
        visits.put(player, visit);
        if (!visit.sleeping && !player.isSpectator() && (firstAwake || door != null || last.outdoors && !outdoors))
            com.stardew.craft.npc.runtime.PennyBedroom.onHomeVisit(player,farm);
        if (door != null || last == null || last.outdoors && !outdoors) refreshRescuedFrogs(player, visit);
    }

    private static final java.util.Set<ServerPlayer> teleportedArrivals =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Door and totem arrivals can cross between two spaces inside the same farm bounds. */
    public static void onTeleport(ServerPlayer player, ServerLevel target, BlockPos from, BlockPos to) {
        if (target.dimension() != ModDimensions.STARDEW_VALLEY || from.equals(to)) return;
        var farm = FarmInstanceRegistry.get(target.getServer()).getFarmForPlayer(player.getUUID());
        if (farm != null && atEntrance(to, farm)) teleportedArrivals.add(player);
    }

    public static void crossedFarmhouseEntry(ServerPlayer player, BlockPos door) {
        enteredDoors.put(player, door);
    }

    public static void crossedFarmhouseExit(ServerPlayer player, BlockPos exteriorDoor) {
        var farm = farmOf(player);
        if (farm == null) return;
        if (exteriorDoor.equals(farm.farmhouseFrontDoor())) {
            teleportedArrivals.add(player);
        } else {
            var home = SpouseResidence.ofResident(player.serverLevel(), farm, player.getUUID());
            if (home != null && home.cabin() != null && exteriorDoor.relative(home.porchFacing()).equals(home.porch()))
                teleportedArrivals.add(player);
        }
    }

    private static boolean leftFarmhouse(ServerPlayer player, FarmInstance farm, Vec3 from) {
        BlockPos door = farm.farmhouseFrontDoor();
        if (door == null) return false;
        Vec3 to = player.position();
        Vec3 direction = farm.westFacingHouse() ? new Vec3(-1, 0, 0) : new Vec3(0, 0, 1);
        Vec3 sill = Vec3.atBottomCenterOf(door).add(direction.scale(.5));
        double before = from.subtract(sill).dot(direction);
        double after = to.subtract(sill).dot(direction);
        if (before >= 0 || after < 0 || to.distanceToSqr(from) > 64) return false;
        Vec3 crossing = from.lerp(to, -before / (after - before));
        return crossing.subtract(sill).horizontalDistanceSqr() <= .65 * .65
                && Math.abs(crossing.y - door.getY()) < 1.0
                && player.serverLevel().getBlockState(door).is(net.minecraft.tags.BlockTags.DOORS);
    }

    private static boolean atEntrance(BlockPos feet, FarmInstance farm) {
        return near(feet, farm.getSpawnPoint()) || near(feet, farm.getSouthEntryPos())
                || near(feet, farm.getEastEntryPos()) || near(feet, farm.getWestEntryPos())
                || near(feet, farm.getFarmTotemPos());
    }

    private static boolean near(BlockPos feet, BlockPos landing) {
        return Math.abs(feet.getY() - landing.getY()) <= 1
                && Math.abs(feet.getX() - landing.getX()) <= 2
                && Math.abs(feet.getZ() - landing.getZ()) <= 2;
    }

    private static FarmInstance farmOf(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY) return null;
        return FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
    }

    private static SpouseResidence marriedHome(ServerPlayer player, String npc) {
        var level = player.serverLevel();
        var friends = NpcFriendshipDataManager.get(level);
        if (!player.getUUID().equals(friends.spouseOwner(npc))) return null;
        return SpouseResidence.of(level, npc);
    }

    private static SpouseResidence currentMarriedHome(ServerPlayer player) {
        String npc = NpcFriendshipDataManager.get(player.serverLevel()).committedPartner(player.getUUID());
        return npc == null ? null : marriedHome(player, npc);
    }

    public static boolean prepare(ServerPlayer player, String triggerType) {
        return prepare(player, triggerType, null);
    }

    static boolean prepare(ServerPlayer player, String triggerType, String eventId) {
        if (REUNION.toString().equals(triggerType)) {
            var home = currentMarriedHome(player);
            var bed = com.stardew.craft.farm.FarmhouseInterior.bedAt(player.serverLevel(), home);
            if (bed == null || !home.contains(player.blockPosition())) return false;
            if ("penny_bedroom_reveal".equals(eventId)) return prepareQuiltReveal(player, home, bed);
            var base = BlockPos.containing(bed.approach());
            for (var candidate : BlockPos.spiralAround(base, 3, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH)) {
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var middle = candidate.relative(dir);
                    var spouse = middle.relative(dir);
                    if (!canStand(player.serverLevel(), candidate) || !canStand(player.serverLevel(), middle) || !canStand(player.serverLevel(), spouse)) continue;
                    var focus = net.minecraft.world.phys.Vec3.atBottomCenterOf(middle).add(0, 1.1, 0);
                    for (var side : java.util.List.of(dir.getClockWise(), dir.getCounterClockWise())) {
                        var camera = focus.add(Vec3.atLowerCornerOf(side.getNormal()).scale(2.55)).add(0, .8, 0);
                        if (visibleActorPoints(player, camera, net.minecraft.world.phys.Vec3.atBottomCenterOf(candidate), net.minecraft.world.phys.Vec3.atBottomCenterOf(spouse)) < 6) continue;
                        anchor(player, "home_farmer", net.minecraft.world.phys.Vec3.atBottomCenterOf(candidate));
                        anchor(player, "home_meeting", net.minecraft.world.phys.Vec3.atBottomCenterOf(middle));
                        anchor(player, "home_spouse", net.minecraft.world.phys.Vec3.atBottomCenterOf(spouse));
                        anchor(player, "home_camera", camera);
                        anchor(player, "home_focus", focus);
                        return true;
                    }
                }
            }
            return false;
        }
        if (FROG_HOME.toString().equals(triggerType)) {
            var home = marriedHome(player, "sebastian");
            return home != null && prepareFrogHabitat(player, home);
        }
        if (HOME_TYPE.toString().equals(triggerType)) {
            var home = currentMarriedHome(player);
            if (home == null || !home.contains(player.blockPosition())) return false;
            if ("sam_composer_premiere".equals(eventId)) return prepareComposerPremiere(player, home);
            if (com.stardew.craft.npc.runtime.PennyBedroom.OFFER.equals(eventId)) return preparePennyKitchen(player, home);
            if ("harvey_anniversary_dinner".equals(eventId)) return prepareDinner(player, home);
            if ("sam_composer_search".equals(eventId) || "sam_composer_offer".equals(eventId)
                    || "sam_composer_demo".equals(eventId)) {
                return prepareComposerVisit(player, home, "sam_composer_search".equals(eventId));
            }
            // Emily and the farmer turn toward local south together at the end of her visit.
            // Search the room for a clear frontal view before accepting a reverse shot.
            if ("emily_handmade_outfit".equals(eventId)) {
                // Eight 1/16-block scoots close half a block. Leave one block between
                // the actors at rest for Emily's arms and the farmer's outer sleeves.
                return prepareIndoorVisit(player, home, true, .25) || prepareIndoorVisit(player, home, false, .25);
            }
            return prepareIndoorVisit(player, home, false, 0);
        }
        if (SPOUSE_TYPE.toString().equals(triggerType)) {
            var home = currentMarriedHome(player);
            if (home == null || home.farm() != farmOf(player)) return false;
            var direction = home.porchFacing();
            Vec3 door = standingAt(player, home.porch());
            Vec3 meeting = standingAt(player, home.porch().relative(direction));
            Vec3 far = standingAt(player, home.porch().relative(direction, 2));
            if ("leah_painting_invitation".equals(eventId))
                anchor(player, "spouse_exterior_door", net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch().relative(direction.getOpposite())));
            anchor(player, "spouse_porch", door);
            anchor(player, "spouse_meeting", meeting);
            frameVisit(player.serverLevel(), player, door, Vec3.atLowerCornerOf(direction.getNormal()), far, 2.8, "spouse_visit_");
            return true;
        }
        if (!TYPE.toString().equals(triggerType) && !OWNER_TYPE.toString().equals(triggerType)
                && !"pierre_year_one_seed_notice_wake_up".equals(eventId)) return true;
        if (GrandpaEvaluation.LIGHT_CANDLES.equals(eventId)) return true;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (farm == null || level == null) return false;
        var porch = visitPorch(level, player, farm);
        anchor(player, "farm_spawn", porch.farmer());
        anchor(player, "farm_door_farmer", porch.farmer());
        var outward = Vec3.directionFromRotation(0, porch.yaw());
        if (com.stardew.craft.farm.MarlonSlimeVisit.EVENT.equals(eventId)) {
            // Original farmer steps left and forward. Rotate the blocking with the farmhouse porch.
            var side = new Vec3(outward.z, 0, -outward.x);
            var turn = standingAt(player, BlockPos.containing(porch.farmer().subtract(side)));
            var end = standingAt(player, BlockPos.containing(turn.add(outward.scale(2))));
            var guest = standingAt(player, BlockPos.containing(porch.farmer().add(side.scale(2)).add(outward.scale(2))));
            if (!canStand(level, BlockPos.containing(turn)) || !canStand(level, BlockPos.containing(end))
                    || !canStand(level, BlockPos.containing(guest))) {
                turn = porch.farmer();
                end = porch.farmer();
                guest = porch.guest();
            }
            anchor(player, "marlon_turn", turn);
            anchor(player, "marlon_meeting", end);
            frameVisit(level, player, end, outward, guest, 2.8, "farm_visit_");
            var middle = end.lerp(guest, .5);
            anchor(player, "marlon_audience", end.add(outward));
            // See the front of Marlon's face and his free hand. Fall back toward the
            // straight-on view when a player has furnished the space beside the porch.
            for (double offset : new double[]{2.4, 1.2, 0}) {
                var camera = middle.add(outward.scale(4.3)).subtract(side.scale(offset)).add(0, 2.3, 0);
                if (!level.noCollision(new net.minecraft.world.phys.AABB(camera, camera).inflate(.15))
                        || visibleActorPoints(level, player, camera, end, guest) != 6) continue;
                anchor(player, "farm_visit_camera", camera);
                break;
            }
            return true;
        }
        String[] prefixes = HouseholdFarmVisit.KENT.equals(eventId)
                ? new String[]{"farm_visit_", "farm_door_", "kent_visit_"} : new String[]{"farm_visit_", "farm_door_"};
        frameVisit(level, player, porch.farmer(), outward, porch.guest(), 2.8, prefixes);
        return true;
    }

    private static void refreshRescuedFrogs(ServerPlayer player, Visit visit) {
        var level = player.serverLevel();
        if (!EventSeenData.get(level).hasWorldState("sebastianFrog")) return;
        var home = marriedHome(player, "sebastian");
        if (home == null || home.farm() != visit.farm || !home.contains(player.blockPosition())
                || visit.previous != null && !enteredHome(visit, home)) return;
        var pos = home.position(31, 1, 6);
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof com.stardew.craft.block.decor.FrogTerrariumBlock)
                || state.getValue(com.stardew.craft.block.decor.DesertPrizeFurniture.CELL) != 1) return;
        boolean companion = !com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server)
                .isActive(player.getUUID(), "sebastianFrog2");
        int display = com.stardew.craft.block.decor.FrogTerrariumBlock.occupants(level.random, companion);
        level.setBlockAndUpdate(pos, state.setValue(com.stardew.craft.block.decor.FrogTerrariumBlock.DISPLAY, display));
        if (display >= 3 && com.stardew.craft.time.StardewTimeManager.get().getCurrentTime() > 370
                && level.random.nextFloat() < .1f)
            level.playSound(null, pos, com.stardew.craft.sound.ModSounds.CROAK.get(),
                    net.minecraft.sounds.SoundSource.AMBIENT, .45f, 1);
    }

    private static boolean prepareFrogHabitat(ServerPlayer player, SpouseResidence home) {
        var level = player.serverLevel();
        var tank = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(31, 1, 6)).add(0, .97, 0);
        var farmer = home.position(32, 1, 4);
        var sebastian = home.position(33, 1, 5);
        if (!canStand(level, farmer) || !canStand(level, sebastian)) return false;
        var focus = net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer).lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(sebastian), .5).lerp(tank, .4).add(0, .53, 0);
        for (var place : java.util.List.of(home.position(30, 2, 2), home.position(29, 2, 3), home.position(33, 2, 2))) {
            var camera = place.getCenter().add(0, .44, 0);
            if (visibleActorPoints(player, camera, net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer), net.minecraft.world.phys.Vec3.atBottomCenterOf(sebastian)) < 6) continue;
            if (!home.installRescuedFrogHabitat(level)) return false;
            // Commit the room and its unlock together, including a disconnect before the first client action.
            var cell = BlockPos.containing(tank);
            var habitat = level.getBlockState(cell);
            if (!(habitat.getBlock() instanceof com.stardew.craft.block.decor.FrogTerrariumBlock)) return false;
            // A returning resident may have just seen a different number of frogs in this same tank.
            level.setBlockAndUpdate(cell, habitat.setValue(com.stardew.craft.block.decor.FrogTerrariumBlock.DISPLAY, 0));
            EventSeenData.get(level).addWorldState("sebastianFrog");
            anchor(player, "frog_tank", tank);
            anchor(player, "frog_farmer", net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer));
            anchor(player, "frog_spouse", net.minecraft.world.phys.Vec3.atBottomCenterOf(sebastian));
            anchor(player, "frog_camera", camera);
            anchor(player, "frog_focus", focus);
            return true;
        }
        return false;
    }

    private static boolean prepareComposerPremiere(ServerPlayer viewer, SpouseResidence home) {
        var level = viewer.serverLevel();
        for (int z : new int[]{3, 4, 2, 5, 6, 7}) {
            for (int x : new int[]{11, 10, 12, 9, 8, 7, 13}) {
                var tv = home.position(x, 1, z);
                for (var front : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var right = front.getCounterClockWise();
                    var sam = tv.relative(right.getOpposite());
                    var vincent = tv.relative(front, 3);
                    var jas = vincent.relative(right);
                    var farmer = vincent.relative(right.getOpposite());
                    var aisle = sam.relative(front, 2);
                    var turn = aisle.relative(right.getOpposite());
                    var beside = turn.relative(front);
                    var footprint = java.util.List.of(tv, sam, sam.relative(front), aisle, turn, beside, farmer, vincent, jas);
                    if (footprint.stream().anyMatch(p -> !home.contains(p) || !canStand(level, p))) continue;
                    var toward = Vec3.atLowerCornerOf(front.getNormal());
                    var across = Vec3.atLowerCornerOf(right.getNormal());
                    var screen = net.minecraft.world.phys.Vec3.atBottomCenterOf(tv).add(0, .75, 0);
                    var focus = screen.add(toward.scale(1.35)).subtract(across.scale(.4)).add(0, .18, 0);
                    var close = screen.add(toward.scale(2.6)).add(across.scale(.65)).add(0, .65, 0);
                    var children = net.minecraft.world.phys.Vec3.atBottomCenterOf(vincent).lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(jas), .5).add(0, .85, 0);
                    var childrenCam = net.minecraft.world.phys.Vec3.atBottomCenterOf(tv).add(across.scale(.72)).add(0, 1.66, 0);
                    if (visibleActorPoints(viewer, childrenCam, net.minecraft.world.phys.Vec3.atBottomCenterOf(jas), net.minecraft.world.phys.Vec3.atBottomCenterOf(vincent)) < 6) continue;
                    var giftFocus = net.minecraft.world.phys.Vec3.atBottomCenterOf(beside).lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer), .5).add(0, 1.4, 0);
                    var giftCam = giftFocus.add(toward.scale(2.8)).subtract(across.scale(.45)).add(0, .48, 0);
                    if (!hasSightLine(viewer, close, screen) || visibleActorPoints(viewer, giftCam,
                            net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer), net.minecraft.world.phys.Vec3.atBottomCenterOf(beside)) < 6) continue;
                    for (int side : new int[]{1, -1}) {
                        var wide = focus.add(across.scale(3.65 * side)).add(toward.scale(2.7)).add(0, 1.60, 0);
                        if (!hasSightLine(viewer, wide, screen) || visibleActorPoints(viewer, wide,
                                net.minecraft.world.phys.Vec3.atBottomCenterOf(jas), net.minecraft.world.phys.Vec3.atBottomCenterOf(sam)) < 6
                                || !hasSightLine(viewer, wide, farmer.getCenter().add(0, .8, 0))) continue;
                        anchor(viewer, "premiere_tv", net.minecraft.world.phys.Vec3.atBottomCenterOf(tv));
                        anchor(viewer, "premiere_sam", net.minecraft.world.phys.Vec3.atBottomCenterOf(sam));
                        anchor(viewer, "premiere_farmer", net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer));
                        anchor(viewer, "premiere_vincent", net.minecraft.world.phys.Vec3.atBottomCenterOf(vincent));
                        anchor(viewer, "premiere_jas", net.minecraft.world.phys.Vec3.atBottomCenterOf(jas));
                        anchor(viewer, "premiere_aisle", net.minecraft.world.phys.Vec3.atBottomCenterOf(aisle));
                        anchor(viewer, "premiere_turn", net.minecraft.world.phys.Vec3.atBottomCenterOf(turn));
                        anchor(viewer, "premiere_beside", net.minecraft.world.phys.Vec3.atBottomCenterOf(beside));
                        anchor(viewer, "premiere_screen", close);
                        anchor(viewer, "premiere_screen_focus", screen);
                        anchor(viewer, "premiere_wide", wide);
                        anchor(viewer, "premiere_wide_focus", focus);
                        anchor(viewer, "premiere_children", childrenCam);
                        anchor(viewer, "premiere_children_focus", children);
                        anchor(viewer, "premiere_gift", giftCam);
                        anchor(viewer, "premiere_gift_focus", giftFocus);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean prepareComposerVisit(ServerPlayer viewer, SpouseResidence home, boolean enter) {
        var level = viewer.serverLevel();
        // The farmer approaches from Sam's left. Frame both his turn toward the farmer
        // and his quarter turn away while thinking, even in a rotated main farmhouse.
        for (int steps = enter ? 2 : 0; steps >= 0; steps--) {
            for (int z : new int[]{5, 4, 6, 3, 7, 2}) {
                for (int x : new int[]{12, 11, 13, 10, 8, 7, 9}) {
                    var farmer = home.position(x, 1, z);
                    var spouse = home.position(x + 1, 1, z);
                    var arrival = home.position(x - steps, 1, z);
                    if (!canStand(level, farmer) || !canStand(level, spouse)
                            || !canStand(level, arrival) || steps == 2 && !canStand(level, home.position(x - 1, 1, z))) continue;
                    var feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer);
                    var sam = net.minecraft.world.phys.Vec3.atBottomCenterOf(spouse);
                    var towardFarmer = feet.subtract(sam);
                    var thinking = new Vec3(-towardFarmer.z, 0, towardFarmer.x);
                    var focus = feet.lerp(sam, .5).add(0, 1.12, 0);
                    var camera = focus.add(towardFarmer.scale(.85)).add(thinking.scale(2.85)).add(0, .65, 0);
                    if (visibleActorPoints(viewer, camera, feet, sam) < 6
                            || !hasSightLine(viewer, camera, arrival.getCenter().add(0, .8, 0))) continue;
                    anchor(viewer, "home_farmer_arrival", net.minecraft.world.phys.Vec3.atBottomCenterOf(arrival));
                    anchor(viewer, "home_farmer", feet);
                    anchor(viewer, "home_spouse", sam);
                    anchor(viewer, "home_focus", focus);
                    anchor(viewer, "home_camera", camera);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean prepareIndoorVisit(ServerPlayer viewer, SpouseResidence home, boolean frontOnly, double outwardOffset) {
        var level = viewer.serverLevel();
        // Start beside the entrance; use a neighbouring clear pair when furniture occupies the first.
        for (int z = 7; z >= 2; z--) {
            for (int x : new int[]{9, 10, 8, 11, 7}) {
                var farmerCell = home.position(x, 1, z);
                var spouseCell = home.position(x - 1, 1, z);
                if (!canStand(level, farmerCell) || !canStand(level, spouseCell)) continue;
                var farmer = net.minecraft.world.phys.Vec3.atBottomCenterOf(farmerCell);
                var spouse = net.minecraft.world.phys.Vec3.atBottomCenterOf(spouseCell);
                var front = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(x, 1, z + 1)).subtract(farmer);
                var outward = farmer.subtract(spouse).scale(outwardOffset);
                farmer = farmer.add(outward);
                spouse = spouse.subtract(outward);
                if (outwardOffset > 0 && (!hasArmRoom(level, farmer) || !hasArmRoom(level, spouse))) continue;
                var focus = farmer.lerp(spouse, .5).add(0, 1.13, 0);
                var camera = focus.add(front.scale(2.7)).add(0, .80, 0);
                if (!frontOnly && visibleActorPoints(viewer, camera, farmer, spouse) < 6) {
                    camera = focus.subtract(front.scale(2.7)).add(0, .8, 0);
                }
                if (visibleActorPoints(viewer, camera, farmer, spouse) < 6) continue;
                anchor(viewer, "home_farmer", farmer);
                anchor(viewer, "home_spouse", spouse);
                anchor(viewer, "home_focus", focus);
                anchor(viewer, "home_camera", camera);
                return true;
            }
        }
        return false;
    }

    private static boolean preparePennyKitchen(ServerPlayer viewer, SpouseResidence home) {
        var level = viewer.serverLevel();
        var oven = home.position(4, 1, 1);
        var entry = home.position(9, 1, 8);
        var front = home.position(4, 1, 2).subtract(oven);
        var south = net.minecraft.core.Direction.fromDelta(front.getX(), 0, front.getZ());
        if (!canStand(level, entry)) entry = viewer.blockPosition();
        var cabinet = home.position(2, 2, 1);
        var stool = home.position(2, 1, 2);
        var landing = home.position(3, 1, 2);
        // The authored upper cupboard is west of the stove. The stool supports frame 24/25.
        // If the resident furnished its aisle, stage the stool beside the available counter.
        for (var edge : java.util.List.of(south, south.getCounterClockWise(), south.getClockWise())) {
            var cook = oven.relative(edge);
            if (!canStand(level, cook)) continue;
            for (var side : java.util.List.of(edge.getCounterClockWise(), edge.getClockWise(), edge)) {
                var guest = cook.relative(side);
                if (!canStand(level, guest)) continue;
                var step = landing;
                var seat = stool;
                var shelf = cabinet.getCenter();
                if (!canStand(level, step) || !canStand(level, seat) || guest.equals(step) || guest.equals(seat)) {
                    step = cook;
                    seat = cook.relative(side.getOpposite());
                    shelf = net.minecraft.world.phys.Vec3.atBottomCenterOf(seat.relative(edge.getOpposite())).add(0, 1.8, 0);
                }
                if (!canStand(level, seat) || !level.noCollision(new net.minecraft.world.phys.AABB(
                        seat.getX()+.22,seat.getY()+.54,seat.getZ()+.22,seat.getX()+.78,seat.getY()+2.5,seat.getZ()+.78))) continue;
                var closeGuest = step.relative(side);
                if (!canStand(level,closeGuest) || closeGuest.equals(seat)) continue;
                var focus = net.minecraft.world.phys.Vec3.atBottomCenterOf(step).lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(closeGuest), .5).add(0, 1.12, 0);
                for (var angle : java.util.List.of(south, side.getClockWise(), side.getCounterClockWise())) {
                    var camera = focus.add(Vec3.atLowerCornerOf(angle.getNormal()).scale(3.4)).add(0, .85, 0);
                    if (visibleActorPoints(viewer, camera, net.minecraft.world.phys.Vec3.atBottomCenterOf(step), net.minecraft.world.phys.Vec3.atBottomCenterOf(closeGuest)) < 6
                            || !hasSightLine(viewer, camera, net.minecraft.world.phys.Vec3.atBottomCenterOf(oven).add(0, 1.05, 0))
                            || !hasSightLine(viewer, camera, net.minecraft.world.phys.Vec3.atBottomCenterOf(seat).add(0, 2.05, 0))) continue;
                    anchor(viewer, "penny_stool", net.minecraft.world.phys.Vec3.atBottomCenterOf(seat));
                    anchor(viewer, "penny_counter", shelf);
                    anchor(viewer, "penny_oven", net.minecraft.world.phys.Vec3.atBottomCenterOf(oven).add(0, 1.05, 0));
                    anchor(viewer, "penny_cook", net.minecraft.world.phys.Vec3.atBottomCenterOf(cook));
                    anchor(viewer, "penny_guest", net.minecraft.world.phys.Vec3.atBottomCenterOf(guest));
                    anchor(viewer, "home_farmer_arrival", net.minecraft.world.phys.Vec3.atBottomCenterOf(entry));
                    anchor(viewer, "home_farmer", net.minecraft.world.phys.Vec3.atBottomCenterOf(closeGuest));
                    anchor(viewer, "home_spouse", net.minecraft.world.phys.Vec3.atBottomCenterOf(step));
                    anchor(viewer, "home_camera", camera);
                    anchor(viewer, "home_focus", focus);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean prepareDinner(ServerPlayer viewer, SpouseResidence home) {
        var level = viewer.serverLevel();
        var stove = home.position(4,1,1);
        var forward = home.position(4,1,2).subtract(stove);
        var south = net.minecraft.core.Direction.fromDelta(forward.getX(),0,forward.getZ());
        var right = south.getCounterClockWise();
        var work = new java.util.LinkedHashMap<String,BlockPos>();
        for (var station : java.util.Map.of("stove",4, "sink",3, "shelf",2, "fridge",6).entrySet()) {
            BlockPos place = null;
            for (int z = 2; z <= ("stove".equals(station.getKey()) ? 2 : 5); z++) {
                var pos = home.position(station.getValue(),1,z);
                if (canStand(level,pos)) { place = pos; break; }
            }
            if (place == null) return false;
            work.put(station.getKey(),place);
        }
        // Check the original fireplace position first, then other fireplaces in this residence.
        var candidates = new java.util.LinkedHashMap<BlockPos,net.minecraft.core.Direction>();
        for (var pos : BlockPos.spiralAround(home.position(14,1,1), 22, right, south)) {
            if (!home.contains(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.getBlock().asItem() != com.stardew.craft.item.ModItems.FIREPLACE_LARGE.get()) continue;
            var facing = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            for (int step = 1; step <= 2; step++) candidates.putIfAbsent(pos.relative(facing,step),facing);
        }
        for (int z = 5; z <= 7; z++) for (int x = 10; x >= 3; x--) candidates.putIfAbsent(home.position(x,1,z),south);
        for (var setting : candidates.entrySet()) {
            var middle = setting.getKey();
            var front = setting.getValue();
            var side = front.getCounterClockWise();
            var farmer = middle.relative(side.getOpposite());
            var spouse = middle.relative(side);
            if (!canStand(level,middle) || !canStand(level,farmer) || !canStand(level,spouse)) continue;
            var focus = net.minecraft.world.phys.Vec3.atBottomCenterOf(middle).add(0,.95,0);
            var camera = focus.add(Vec3.atLowerCornerOf(front.getNormal()).scale(2.8)).add(0,1.1,0);
            if (visibleActorPoints(viewer,camera,net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer),net.minecraft.world.phys.Vec3.atBottomCenterOf(spouse)) < 6) continue;
            anchor(viewer,"dinner_table",net.minecraft.world.phys.Vec3.atBottomCenterOf(middle));
            anchor(viewer,"dinner_farmer",net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer));
            anchor(viewer,"dinner_harvey",net.minecraft.world.phys.Vec3.atBottomCenterOf(spouse));
            anchor(viewer,"dinner_focus",focus);
            anchor(viewer,"dinner_camera",camera);
            var cook = net.minecraft.world.phys.Vec3.atBottomCenterOf(work.get("stove")).add(Vec3.atLowerCornerOf(south.getOpposite().getNormal()).scale(.14));
            for (var station : work.entrySet()) anchor(viewer,"cook_"+station.getKey(),
                    "stove".equals(station.getKey()) ? cook : net.minecraft.world.phys.Vec3.atBottomCenterOf(station.getValue()));
            anchor(viewer,"cook_pan",net.minecraft.world.phys.Vec3.atBottomCenterOf(stove).add(0,1.12,0));
            anchor(viewer,"cook_focus",cook.lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(stove),.25).add(0,1.12,0));
            var kitchenCamera = cook.add(Vec3.atLowerCornerOf(south.getNormal()).scale(3.1))
                    .add(Vec3.atLowerCornerOf(right.getNormal()).scale(1.4)).add(0,2.1,0);
            anchor(viewer,"cook_camera",kitchenCamera);
            var spoonCamera = cook.add(Vec3.atLowerCornerOf(right.getNormal()).scale(2.12))
                    .add(Vec3.atLowerCornerOf(south.getNormal()).scale(.72)).add(0,1.95,0);
            boolean spoonVisible = hasSightLine(viewer,spoonCamera,cook.add(0,1.5,0))
                    && hasSightLine(viewer,spoonCamera,net.minecraft.world.phys.Vec3.atBottomCenterOf(stove).add(0,1.15,0));
            anchor(viewer,"cook_spoon_camera",spoonVisible ? spoonCamera : kitchenCamera);
            anchor(viewer,"cook_entry",net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            var guest = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(8,1,5));
            for (int distance = 2; distance <= 4; distance++) {
                var approach = work.get("stove").relative(right,distance).relative(south,2);
                if (canStand(level,approach)) { guest = net.minecraft.world.phys.Vec3.atBottomCenterOf(approach); break; }
            }
            anchor(viewer,"cook_guest",guest);
            var welcome = cook.lerp(guest,.5).add(0,1.15,0);
            anchor(viewer,"welcome_focus",welcome);
            anchor(viewer,"welcome_camera",welcome.add(Vec3.atLowerCornerOf(south.getNormal()).scale(2.9)).add(0,.95,0));
            return true;
        }
        return false;
    }

    private static boolean hasArmRoom(ServerLevel level, Vec3 feet) {
        return level.noCollision(new net.minecraft.world.phys.AABB(
                feet.x - .5, feet.y, feet.z - .5, feet.x + .5, feet.y + 2, feet.z + .5));
    }

    private static boolean canStand(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                && level.noCollision(new net.minecraft.world.phys.AABB(feet.getX() + .18, feet.getY(), feet.getZ() + .18,
                        feet.getX() + .82, feet.getY() + 1.9, feet.getZ() + .82));
    }

    private record Porch(Vec3 farmer, Vec3 guest, float yaw) {}

    private static Porch visitPorch(ServerLevel level, ServerPlayer viewer, FarmInstance farm) {
        var door = farm.farmhouseFrontDoor();
        if (door != null) {
            // The rebuilt houses face the yard. Their spawn yaw looks back at the house.
            var facing = SpouseResidence.main(farm).porchFacing();
            var farmer = standingAt(level, viewer, door.relative(facing, 2));
            var guest = standingAt(level, viewer, door.relative(facing, 4));
            return new Porch(farmer, guest, facing.toYRot());
        }
        // Layout extensions without a bound house supply their own landing and orientation.
        var farmer = net.minecraft.world.phys.Vec3.atBottomCenterOf(farm.getSpawnPoint());
        var yaw = farm.getSpawnYaw();
        var guest = farmer.add(Vec3.directionFromRotation(0, yaw).scale(2));
        return new Porch(farmer, guest, yaw);
    }

    private static Vec3 standingAt(ServerPlayer viewer, BlockPos pos) {
        return standingAt(viewer.serverLevel(), viewer, pos);
    }

    private static Vec3 standingAt(ServerLevel level, ServerPlayer viewer, BlockPos pos) {
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        var hit = level.clip(new ClipContext(feet.add(0, 0.75, 0), feet.add(0, -2, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : feet;
    }

    private static void frameVisit(ServerLevel level, ServerPlayer viewer, Vec3 farmer, Vec3 outward,
                                   Vec3 guest, double setback, String... prefixes) {
        Vec3 focus = farmer.lerp(guest, 0.5).add(0, 1.13, 0);
        Vec3 side = new Vec3(outward.z, 0, -outward.x);
        Vec3 center = farmer.add(outward.scale(setback)).add(0, 1.9, 0);
        Vec3 camera = center.add(side.scale(3.6));
        int best = -1;
        for (double depth : new double[]{0, 1.5, 3}) {
            for (double lateral : new double[]{3.6, -3.6}) {
                Vec3 lens = center.add(outward.scale(depth)).add(side.scale(lateral));
                if (!level.noCollision(new net.minecraft.world.phys.AABB(lens, lens).inflate(.15))) continue;
                int visible = visibleActorPoints(level, viewer, lens, farmer, guest);
                if (visible > best) {
                    camera = lens;
                    best = visible;
                }
            }
            if (best == 6) break;
        }
        for (String prefix : prefixes) {
            anchor(viewer, prefix + "guest", guest);
            anchor(viewer, prefix + "focus", focus);
            anchor(viewer, prefix + "camera", camera);
        }
    }

    private static boolean prepareQuiltReveal(ServerPlayer viewer, SpouseResidence home,
                                              com.stardew.craft.npc.runtime.NpcSupportTarget target) {
        var level = viewer.serverLevel();
        var root = target.block();
        var state = level.getBlockState(root);
        var bed = (com.stardew.craft.block.decor.BedDecorBlock) state.getBlock();
        var facing = state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING);
        var near = bed.pillowCell(root, facing, false);
        var far = bed.pillowCell(root, facing, true);
        Vec3 quilt = net.minecraft.world.phys.Vec3.atBottomCenterOf(near).lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(far), .5)
                .add(Vec3.atLowerCornerOf(facing.getNormal()).scale(.85)).add(0, .56, 0);
        var forward = Vec3.atLowerCornerOf(facing.getNormal());
        var cross = Vec3.atLowerCornerOf(facing.getClockWise().getNormal());
        Vec3 quiltCamera = null;
        for (double skew : new double[]{.35, -.35, 0}) {
            var lens = quilt.add(forward.scale(1.15)).add(cross.scale(skew)).add(0,1.75,0);
            if (clearQuiltLens(viewer,home,lens) && hasSightLine(viewer,lens,quilt)) {
                quiltCamera = lens;
                break;
            }
        }
        if (quiltCamera == null) return false;

        // Put both actors at the foot first. A bed pushed against furniture may only
        // have one clear side; in that case try the two long edges of the mattress.
        for (var edge : java.util.List.of(facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite())) {
            var outward = Vec3.atLowerCornerOf(edge.getNormal());
            var across = Vec3.atLowerCornerOf(edge.getClockWise().getNormal());
            var foot = net.minecraft.world.phys.Vec3.atBottomCenterOf(near).lerp(net.minecraft.world.phys.Vec3.atBottomCenterOf(far),.5).add(forward.scale(.5));
            for (double distance : new double[]{1.5,2.5}) {
                var middle = foot.add(outward.scale(distance));
                var farmer = BlockPos.containing(middle.add(across.scale(.5)));
                var penny = farmer.relative(edge.getCounterClockWise());
                if (!home.contains(farmer) || !home.contains(penny) || !canStand(level,farmer) || !canStand(level,penny)) continue;
                var playerSpot = net.minecraft.world.phys.Vec3.atBottomCenterOf(farmer);
                var pennySpot = net.minecraft.world.phys.Vec3.atBottomCenterOf(penny);
                var focus = playerSpot.lerp(pennySpot,.57).add(0,1.19,0);
                for (double angle : new double[]{.8, 0, -.8}) {
                    var camera = focus.add(outward.scale(2.05)).add(across.scale(angle)).add(0,.34,0);
                    if (!clearQuiltLens(viewer,home,camera) || visibleActorPoints(viewer,camera,playerSpot,pennySpot) < 6) continue;
                    anchor(viewer,"quilt_focus",quilt);
                    anchor(viewer,"quilt_camera",quiltCamera);
                    anchor(viewer,"home_farmer",playerSpot);
                    anchor(viewer,"home_spouse",pennySpot);
                    anchor(viewer,"home_camera",camera);
                    anchor(viewer,"home_focus",focus);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean clearQuiltLens(ServerPlayer viewer, SpouseResidence home, Vec3 lens) {
        return home.contains(BlockPos.containing(lens)) && viewer.serverLevel().noCollision(
                new net.minecraft.world.phys.AABB(lens,lens).inflate(.12));
    }

    private static int visibleActorPoints(ServerPlayer viewer, Vec3 camera, Vec3 door, Vec3 guest) {
        return visibleActorPoints(viewer.serverLevel(), viewer, camera, door, guest);
    }

    private static int visibleActorPoints(ServerLevel level, ServerPlayer viewer, Vec3 camera, Vec3 door, Vec3 guest) {
        int visible = 0;
        for (Vec3 actor : java.util.List.of(door, guest)) {
            for (double height : new double[]{0.25, 0.95, 1.55}) {
                if (hasSightLine(level,viewer,camera,actor.add(0,height,0))) visible++;
            }
        }
        return visible;
    }

    private static boolean hasSightLine(ServerPlayer viewer, Vec3 camera, Vec3 target) {
        return hasSightLine(viewer.serverLevel(), viewer, camera, target);
    }

    private static boolean hasSightLine(ServerLevel level, ServerPlayer viewer, Vec3 camera, Vec3 target) {
        var ray = new ClipContext(camera,target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,viewer);
        return level.clip(ray).getType() == HitResult.Type.MISS;
    }

    private static void anchor(ServerPlayer viewer, String name, Vec3 pos) {
        PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload(name, pos.x, pos.y, pos.z));
    }

    public static void visitSpousePorch(ServerPlayer player) {
        var home = currentMarriedHome(player);
        if (home == null || home.farm() != farmOf(player)) {
            ServerCutsceneTracker.failActiveEvent(player, "Married residence unavailable");
            return;
        }
        var feet = standingAt(player, home.porch());
        ModTeleport.to(player, player.serverLevel(), feet.x, feet.y, feet.z, player.getYRot(), player.getXRot());
    }

    public static void visitPorch(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (farm == null || level == null) {
            ServerCutsceneTracker.failActiveEvent(player, "No home farm for visit");
            return;
        }
        var porch = visitPorch(level, player, farm);
        var feet = porch.farmer();
        ModTeleport.to(player, level, feet.x, feet.y, feet.z, porch.yaw(), 0);
    }
}
