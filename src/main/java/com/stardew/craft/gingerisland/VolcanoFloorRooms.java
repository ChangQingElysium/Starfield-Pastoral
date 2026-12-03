package com.stardew.craft.gingerisland;

import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.interior.door.DoorConnection;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;

/** Coordinates are local to each authored 64x64 plan, including its two stair profiles. */
final class VolcanoFloorRooms {
    record Room(int number, String template, BlockPos origin, BlockPos start, BlockPos end) {
        BlockPos northWarp() { return origin.offset(end).offset(0, 6, -2); }
        BlockPos southWarp() { return origin.offset(start).offset(0, 4, 2); }
    }
    static final Room FIRST = new Room(1, "one_layout_6", VolcanoPassages.ZERO.above(32),
            new BlockPos(10,0,38), new BlockPos(56,0,20));
    private static final Room SECOND = new Room(2, "two_layout_7", FIRST.origin.west(64),
            new BlockPos(9,0,58), new BlockPos(38,0,12));
    private static final Room THIRD = new Room(3, "three_layout_19", SECOND.origin.below(32),
            new BlockPos(26,0,53), new BlockPos(31,0,9));
    private static final Room FOURTH = new Room(4, "four_layout_3", THIRD.origin.north(64),
            new BlockPos(16,0,52), new BlockPos(32,0,17));
    static final Room SUPPLY = new Room(5, "five_supply", FOURTH.origin.above(32),
            new BlockPos(32,0,36), new BlockPos(32,0,27));
    private static final Room SIXTH = new Room(6, "six_layout_26", SUPPLY.origin.east(64),
            new BlockPos(57,0,61), new BlockPos(23,0,3));
    private static final Room SEVENTH = new Room(7, "seven_layout_5", SIXTH.origin.below(32),
            new BlockPos(30,0,59), new BlockPos(12,0,24));
    private static final Room EIGHTH = new Room(8, "eight_layout_9", SEVENTH.origin.east(64),
            new BlockPos(27,0,55), new BlockPos(34,0,10));
    static final Room NINTH = new Room(9, "nine_machinery", EIGHTH.origin.above(32),
            new BlockPos(32,0,54), new BlockPos(32,0,11));
    private static final Room[] ROOMS = {FIRST, SECOND, THIRD, FOURTH, SUPPLY, SIXTH, SEVENTH, EIGHTH, NINTH};
    private final Slot[] slots = java.util.Arrays.stream(ROOMS).map(room -> new Slot()).toArray(Slot[]::new);

    private final Room[] rooms;
    private final BlockPos zeroOrigin;

    VolcanoFloorRooms(BlockPos offset) {
        zeroOrigin = VolcanoPassages.ZERO.offset(offset);
        rooms = offset.equals(BlockPos.ZERO) ? ROOMS : java.util.Arrays.stream(ROOMS)
                .map(r -> new Room(r.number, r.template, r.origin.offset(offset), r.start, r.end))
                .toArray(Room[]::new);
    }

    Room room(int floor) { return rooms[floor - 1]; }

    static Room at(BlockPos pos) {
        for (var room : ROOMS) if (VolcanoPassages.inside(pos, room.origin)) return room;
        return null;
    }
    private static final class Slot {
        boolean ready, resuming, passageLit;
        int day = Integer.MIN_VALUE, pendingDay = Integer.MIN_VALUE, retainedDay = Integer.MIN_VALUE;
        String plan = "", pending = "";
        // Null keeps the baked switch positions in rooms created before daily gate selection.
        List<BlockPos> switches, pendingSwitches;
        VolcanoMinerals.Roll minerals, pendingMinerals;
        final java.util.Map<BlockPos,Long> branchStarts = new java.util.HashMap<>();
        final VolcanoEncounters encounters = new VolcanoEncounters();
        VolcanoEntranceInstallation installation;
        long lastAdvance = Long.MIN_VALUE, retryAt, gateStart = -1;
    }
    Room current(Room room) {
        var name=slot(room).plan;
        if (name.isEmpty() || name.equals(room.template)) return room;
        var plan=VolcanoDailyPieces.plan(name);
        if (plan==null) throw new IllegalStateException("Unknown saved volcano layout "+name);
        return new Room(room.number,plan.name(),room.origin,plan.start(),plan.end());
    }
    /** A saved room from yesterday still supplies the blocks to replace, but only
     * a current, retained or occupied layout participates in today's draw. */
    private VolcanoLayouts.Plan activeLayout(ServerLevel level, Room room, int day) {
        var state = slot(room);
        if (state.pendingDay == day && !state.pending.isEmpty()) return VolcanoDailyPieces.plan(state.pending);
        if (!state.ready) return null;
        if (state.day != day && state.retainedDay != day
                && level.players().stream().noneMatch(player -> VolcanoPassages.inside(player.blockPosition(), room.origin))) {
            return null;
        }
        return VolcanoDailyPieces.plan(state.plan.isEmpty() ? room.template : state.plan);
    }

    private String choose(ServerLevel level, Room room, int day) {
        long farmSeed = IslandInstanceSlots.generationSeed(level,room.origin);
        int generationSeed = StardewDeterministicRandom.createSeedFromDoubles((long) day * (room.number + 1),
                room.number * 5152L, farmSeed / 2, 0, 0);
        var rng = StardewDeterministicRandom.createFromDoubles(generationSeed, 0, 0, 0, 0);
        var party = VolcanoPassages.onlineFarmers(level, room.origin);
        float luck = (float) party.stream().mapToInt(PlayerStardewDataAPI::getLuckLevel).average().orElse(0);
        float dailyLuck = (float) party.stream().mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0);
        float luckMultiplier = 1f + luck * .035f + dailyLuck / 2f;
        if (room == rooms[8]) return VolcanoDailyPieces.draw(VolcanoLayouts.ALL.get(30),farmSeed,9,day);
        boolean specials=room.number>1 && rng.nextDouble()<.5*luckMultiplier
                && java.util.Arrays.stream(rooms).map(r -> activeLayout(level, r, day))
                        .noneMatch(plan -> plan != null && plan.index() >= 32);
        boolean advanced=VolcanoSummit.shortcutScheduled(level, room.origin) && rng.nextDouble()<.75;
        var previous = room.number > 1 ? activeLayout(level, rooms[room.number - 2], day) : null;
        var choices=new java.util.ArrayList<VolcanoLayouts.Plan>();
        for(var plan:VolcanoLayouts.ALL) {
            int id=plan.index();
            if((previous == null || id != previous.index()) && (id>=1 && id<30 || specials && id>=32 && id<38 || advanced && id>=38))choices.add(plan);
        }
        return VolcanoDailyPieces.draw(choices.get(rng.nextInt(choices.size())),farmSeed,room.number,day);
    }

    private Slot slot(Room room) { return slots[room.number - 1]; }
    boolean ready(Room room) { return slot(room).ready; }

    boolean previousExitUnlocked(ServerLevel level, Room room) {
        if (room.number == 1) return true;
        Room lower = rooms[room.number - 2];
        var slot = slot(lower);
        if (!slot.ready) return false;
        var plan = current(lower);
        var layout = VolcanoDailyPieces.plan(plan.template);
        if (layout.exitButtons(slot.switches == null ? layout.switches() : slot.switches).isEmpty()) return true;
        if (slot.gateStart >= 0 && level.getGameTime() - slot.gateStart >= 10) return true;
        var gate = lower.origin.offset(plan.end).above(5);
        if (!level.hasChunkAt(gate)) return false;
        var state = level.getBlockState(gate);
        return state.getBlock() instanceof VolcanoGatePartBlock && state.getValue(VolcanoGatePartBlock.PART) == 2;
    }

    boolean isGateSwitch(Room room, BlockPos pos) {
        if (!ready(room)) return false;
        if (room == rooms[8] && pos.equals(room.origin.offset(current(room).end).offset(0,5,3))) return true;
        var selected = slot(room).switches;
        if (selected == null) selected = VolcanoDailyPieces.plan(current(room).template).switches();
        return selected.contains(pos.subtract(room.origin));
    }

    int encounterDay(int floor, int today) {
        if (floor < 1 || floor > slots.length) return today;
        var slot = slots[floor - 1];
        return slot.day == Integer.MIN_VALUE ? today : slot.day;
    }

    private boolean supplyWellUpdated, supplyWaterTinted, supplyShopFurnished, supplyGroundUpdated;

    private static List<BlockPos> readSwitches(CompoundTag entry, String key) {
        return entry.contains(key) ? java.util.Arrays.stream(entry.getLongArray(key)).mapToObj(BlockPos::of).toList() : null;
    }
    private static void saveSwitches(CompoundTag entry, String key, List<BlockPos> positions) {
        if (positions != null) entry.putLongArray(key, positions.stream().mapToLong(BlockPos::asLong).toArray());
    }

    void load(CompoundTag tag) {
        supplyWaterTinted = tag.getBoolean("SupplyWaterTint");
        supplyGroundUpdated = tag.getBoolean("SupplyStoneGround");
        supplyShopFurnished = tag.getBoolean("SupplyShopFurnished");
        supplyWellUpdated = tag.getBoolean("MasonrySupplyWell");
        for (var room : rooms) {
            var slot = slot(room);
            var entry = tag.getCompound("Floor" + room.number);
            slot.passageLit = entry.getBoolean("PassageLit");
            slot.ready = entry.getBoolean("Ready") || room == rooms[0] && tag.getBoolean("One");
            slot.day = entry.contains("LayoutDay") ? entry.getInt("LayoutDay") : Integer.MIN_VALUE;
            slot.retainedDay = entry.contains("RetainedDay") ? entry.getInt("RetainedDay") : Integer.MIN_VALUE;
            slot.plan = entry.getString("Layout");
            slot.minerals = VolcanoMinerals.Roll.load(entry,"Minerals");
            slot.pendingMinerals = VolcanoMinerals.Roll.load(entry,"PendingMinerals");
            slot.switches = readSwitches(entry, "Switches");
            slot.pendingSwitches = readSwitches(entry, "PendingSwitches");
            slot.pending = entry.getString("PendingLayout");
            slot.pendingDay = entry.getInt("PendingDay");
            slot.resuming = entry.contains("LayoutWritesStarted") ? entry.getBoolean("LayoutWritesStarted") : !slot.pending.isEmpty();
            slot.gateStart = entry.contains("GateStart") ? entry.getLong("GateStart") : -1;
            var opened = entry.getCompound("BranchStarts");
            for (var key : opened.getAllKeys()) slot.branchStarts.put(BlockPos.of(Long.parseLong(key)), opened.getLong(key));
            slot.encounters.load(room == rooms[0] && entry.isEmpty() ? tag : entry);
        }
    }
    void save(CompoundTag tag) {
        tag.putBoolean("SupplyWaterTint", supplyWaterTinted);
        tag.putBoolean("SupplyStoneGround", supplyGroundUpdated);
        tag.putBoolean("SupplyShopFurnished", supplyShopFurnished);
        tag.putBoolean("MasonrySupplyWell", supplyWellUpdated);
        tag.putBoolean("One", ready(rooms[0]));
        for (var room : rooms) {
            var entry = new CompoundTag();
            var slot = slot(room);
            entry.putBoolean("PassageLit",slot.passageLit);
            entry.putBoolean("Ready", slot.ready);
            entry.putInt("LayoutDay",slot.day);
            entry.putString("Layout",slot.plan);
            if (slot.minerals != null) slot.minerals.save(entry,"Minerals");
            if (slot.pendingMinerals != null) slot.pendingMinerals.save(entry,"PendingMinerals");
            if (slot.retainedDay != Integer.MIN_VALUE) entry.putInt("RetainedDay", slot.retainedDay);
            saveSwitches(entry, "Switches", slot.switches);
            saveSwitches(entry, "PendingSwitches", slot.pendingSwitches);
            entry.putString("PendingLayout",slot.pending);
            entry.putBoolean("LayoutWritesStarted",slot.resuming || slot.installation != null && !slot.installation.untouched());
            entry.putInt("PendingDay",slot.pendingDay);
            entry.putLong("GateStart",slot.gateStart);
            var opened = new CompoundTag();
            slot.branchStarts.forEach((pos, time) -> opened.putLong(Long.toString(pos.asLong()), time));
            entry.put("BranchStarts", opened);
            slot.encounters.save(entry);
            tag.put("Floor" + room.number, entry);
        }
    }
    void expire(long now) {
        for (var slot : slots) if (slot.installation != null && now - slot.lastAdvance > 100) {
            slot.resuming |= !slot.installation.untouched();
            slot.installation = null;
        }
    }
    private record WaitingAtStair(int passage, long since, long lastTick) {}
    private final java.util.Map<ServerPlayer, WaitingAtStair> waiting = new java.util.WeakHashMap<>();

    /** The stair ends against rock. A visitor may reach its last tread while installation is still running. */
    private static boolean onUpperLanding(BlockPos feet, BlockPos threshold) {
        int north = threshold.getZ() - feet.getZ();
        int rise = feet.getY() - threshold.getY();
        return feet.getX() == threshold.getX() && north >= 0 && north <= 2 && rise >= 0 && rise <= 1;
    }

    /** Resolve stairs against today's saved start/end markers, including switch-gated floors. */
    DoorConnection stairPortal(ServerPlayer player,int upperFloor) {
        if (upperFloor<1 || upperFloor>rooms.length || !VolcanoPassages.portalWorld(player.level())) return null;
        var level=player.serverLevel();
        Room upper=rooms[upperFloor-1];
        Room lower=upperFloor==1 ? null : rooms[upperFloor-2];
        int today=com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        if (!ready(upper) || !slot(upper).pending.isEmpty() || activeLayout(level,upper,today)==null
                || lower!=null && (!ready(lower) || !slot(lower).pending.isEmpty() || activeLayout(level,lower,today)==null)) return null;
        var a=lower==null ? zeroOrigin.offset(37,6,3) : current(lower).northWarp();
        var b=current(upper).southWarp();
        var feet = player.blockPosition();
        if (!VolcanoPassages.inside(feet, upper.origin)
                && !VolcanoPassages.inside(feet, lower == null ? zeroOrigin : lower.origin)) return null;
        if (!VolcanoPassages.trackedEnds(player, a, b)) return null;
        if (lower!=null) {
            var plan=current(lower);
            var layout=VolcanoDailyPieces.plan(plan.template);
            var switches=slot(lower).switches;
            if (!layout.exitButtons(switches==null ? layout.switches() : switches).isEmpty()) {
                var gate=level.getBlockState(lower.origin.offset(plan.end).above(5));
                if (!(gate.getBlock() instanceof VolcanoGatePartBlock) || gate.getValue(VolcanoGatePartBlock.PART)!=2) return null;
            }
        }
        return stairGeometry(a, b);
    }

    private static DoorConnection stairGeometry(BlockPos a, BlockPos b) {
        return new DoorConnection(
                net.minecraft.world.phys.Vec3.atBottomCenterOf(a).add(0,1.5,1.05),
                net.minecraft.world.phys.Vec3.atBottomCenterOf(b).add(0,1.5,0),1,-1,1,3);
    }

    /** Only occupied floors prepare their immediate neighbors. Gates still govern traversal. */
    void prepareNeighbors(ServerPlayer player, int floor) {
        var level = player.serverLevel();
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        if (floor > 1) warm(level, player, rooms[floor - 2], day);
        if (floor < rooms.length) warm(level, player, rooms[floor], day);
    }

    private void warm(ServerLevel level, ServerPlayer player, Room room, int day) {
        var state = slot(room);
        if (!state.ready || !state.pending.isEmpty() || state.day != day && state.retainedDay != day) {
            if (!prepare(player, level, room)) return;
        }
        lightStairs(level, room);
    }

    private void lightStairs(ServerLevel level, Room room) {
        var state = slot(room);
        if (!state.passageLit && VolcanoPassageLighting.apply(level, room.origin, current(room).template)) {
            state.passageLit = true;
            VolcanoPassages.dirty(level, zeroOrigin);
        }
    }

    void approach(ServerPlayer player, Room destination, BlockPos threshold) {
        if (!onUpperLanding(player.blockPosition(), threshold)) return;
        if (!prepare(player, player.serverLevel(), destination)) {
            reportBlockedLanding(player, destination);
            return;
        }
        var link = stairGeometry(threshold, current(destination).southWarp());
        recoverCrossing(player, destination.number, link, true);
    }

    /** Give normal client prediction priority. Recover visitors who reached the rock before the portal was sent. */
    private void recoverCrossing(ServerPlayer player, int upperFloor, DoorConnection link, boolean entering) {
        if (link.distance(player.position(), entering) > 0) return;
        int passage = entering ? upperFloor : -upperFloor;
        long tick = player.serverLevel().getGameTime();
        var previous = waiting.get(player);
        if (previous == null || previous.passage != passage || previous.lastTick != tick - 1) {
            waiting.put(player, new WaitingAtStair(passage, tick, tick));
            return;
        }
        waiting.put(player, new WaitingAtStair(passage, previous.since, tick));
        if (tick - previous.since < 8) return;
        var level = player.serverLevel();
        var to = link.movementDestination(level, player, player.position(), entering);
        if (to == null) {
            var safe = entering ? current(rooms[upperFloor - 1]).origin.offset(current(rooms[upperFloor - 1]).start).above(5)
                    : BlockPos.containing(link.outside()).south(2).below(2);
            level.getChunkAt(safe);
            to = LeoTreehouseDoor.landing(level, safe, player).orElse(null);
        }
        if (to == null) return;
        waiting.remove(player);
        com.stardew.craft.warp.ModTeleport.to(player, level, to.x, to.y, to.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0;
    }

    boolean prepare(ServerPlayer player, ServerLevel level, Room destination) {
        return prepare(player, level, destination, com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
    }

    boolean prepare(ServerPlayer player, ServerLevel level, Room destination, int today) {
        var target = slot(destination);
        boolean dailyLayout = destination != rooms[4];
        boolean occupied = level.players().stream().anyMatch(p -> VolcanoPassages.inside(p.blockPosition(),destination.origin));
        if (target.ready && target.day == Integer.MIN_VALUE && target.pending.isEmpty()) {
            // An existing save keeps its current room and mined cells for the rest of this day.
            target.day = today;
            VolcanoPassages.dirty(level, zeroOrigin);
        }
        if (target.ready && !dailyLayout && target.day!=today && !occupied) {
            if (!renewSupply(level)) return false;
            target.day=today;
            VolcanoPassages.dirty(level, zeroOrigin);
        }
        if (!target.ready || !target.pending.isEmpty() || dailyLayout && target.day != today && target.retainedDay != today && !occupied) {
            long now = level.getGameTime();
            if (now < target.retryAt || target.lastAdvance == now) return false;
            target.lastAdvance = now;
            if (target.pending.isEmpty()) {
                target.pending = dailyLayout ? choose(level,destination,today) : destination.template;
                target.pendingDay = today;
                target.pendingMinerals = VolcanoMinerals.Roll.forRoom(level,destination.origin,player,destination.number,today,
                        VolcanoDailyPieces.plan(target.pending));
                target.pendingSwitches = dailyLayout ? VolcanoLayouts.chooseSwitches(VolcanoDailyPieces.plan(target.pending),
                        IslandInstanceSlots.generationSeed(level, destination.origin), destination.number, today) : null;
                VolcanoPassages.dirty(level, zeroOrigin);
            }
            // Save the pending layout first so a player rejoining an unfinished
            // first installation can retreat before the next block is written.
            if (occupied) return false;
            if (target.installation == null)
                target.installation = new VolcanoEntranceInstallation(level,destination.origin,target.pending, target.pendingSwitches,
                        target.ready ? current(destination).template : null, target.switches, target.pendingMinerals, target.minerals);
            var result = target.installation.advance(level);
            if (result == VolcanoEntranceInstallation.Result.PENDING) {
                if (!target.resuming && !target.installation.untouched()) {
                    target.resuming = true;
                    VolcanoPassages.dirty(level, zeroOrigin);
                }
                return false;
            }
            boolean untouched = target.installation.untouched();
            if (result == VolcanoEntranceInstallation.Result.FAILED) {
                target.installation = null;
                target.resuming |= !untouched;
                if (target.ready && untouched && !target.resuming) {
                    target.retainedDay = today;
                    target.pending = "";
                    target.pendingSwitches = null;
                    target.pendingMinerals = null;
                    VolcanoPassages.dirty(level, zeroOrigin);
                    return true;
                }
                target.retryAt = now + 100;
                return false;
            }
            target.installation.prepareTreasures(level, player, destination.number, target.pendingDay);
            target.encounters.plannedBirths = target.installation.plannedBirths;
            target.encounters.sourceMarks = target.installation.sourceMarks;
            target.installation = null;
            target.passageLit = false;
            target.gateStart = -1;
            target.branchStarts.clear();
            target.plan = target.pending;
            if (destination == rooms[8]) VolcanoPassages.resetNinthGate(level, current(destination));
            target.switches = target.pendingSwitches;
            target.minerals = target.pendingMinerals;
            target.pendingMinerals = null;
            target.pendingSwitches = null;
            target.pending = "";
            target.day = target.pendingDay;
            target.retainedDay = Integer.MIN_VALUE;
            target.resuming = false;
            target.ready = true;
            VolcanoPassages.dirty(level, zeroOrigin);
            if (target.day != today) return false;
        }
        return true;
    }
    private void reportBlockedLanding(ServerPlayer player, Room destination) {
        long now = player.serverLevel().getGameTime();
        if (slot(destination).retryAt > now && player.tickCount % 80 == 0)
            HudHintPayload.send(player, "stardewcraft.mini_obelisk.needs_space");
    }

    private static final int[][] SHOP_CANS={{34,29},{26,32},{38,33}};
    private boolean renewSupply(ServerLevel level) {
        for(var at:SHOP_CANS) if(!VolcanoEntranceInstallation.requestChunk(level, rooms[4].origin.offset(at[0],5,at[1]))) return false;
        for(var at:SHOP_CANS) VolcanoCanisterBlock.restore(level,rooms[4].origin.offset(at[0],5,at[1]));
        return true;
    }
    private boolean checkedNinthSteps;

    /** Move the original preview's half-step only if both authored cells still match. */
    private void repairNinthSteps(net.minecraft.server.level.ServerLevel level) {
        if (checkedNinthSteps) return;
        var upper = current(rooms[8]).northWarp();
        var lower = upper.south().below();
        if (!level.hasChunkAt(upper) || !level.hasChunkAt(lower)) return;
        checkedNinthSteps = true;
        var lintel = rooms[8].origin.offset(current(rooms[8]).end).above(7);
        var pier = GingerIslandBlocks.get("ginger_dwarf_brick");
        if (level.getBlockState(lintel).is(pier) && level.getBlockState(lintel.east()).is(pier)
                && level.getBlockState(lintel.west()).is(pier)
                && level.getBlockState(lintel.above()).is(GingerIslandBlocks.get("ginger_dwarf_capstone"))
                && level.getBlockEntity(lintel) == null) level.removeBlock(lintel,false);
        var soil = com.stardew.craft.block.ModBlocks.MINE_LAVA_SOIL.get().defaultBlockState();
        if (!(level.getBlockEntity(upper) instanceof com.stardew.craft.templates.TemplateBlockEntity slab)
                || slab.material() != soil || slab.fillMaterial() != null || level.getBlockState(lower) != soil
                || level.getBlockEntity(lower) != null) return;
        var state = slab.getBlockState();
        if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("material_template_slab")
                || state != state.getBlock().defaultBlockState()) return;
        level.setBlockAndUpdate(lower,state);
        if (level.getBlockEntity(lower) instanceof com.stardew.craft.templates.TemplateBlockEntity moved) {
            moved.setMaterial(soil);
            level.removeBlock(upper,false);
        }
    }

    /** Patch only unchanged authored cells. A harvested barrel or player furnishing stays in place. */
    private boolean applySupplyPatch(ServerLevel level, String name) {
        var origin = rooms[4].origin();
        var manager = level.getStructureManager();
        String prefix = "stardewcraft:ginger_island/volcano_" + name + "_";
        var old = manager.get(net.minecraft.resources.ResourceLocation.parse(prefix + "before"));
        var next = manager.get(net.minecraft.resources.ResourceLocation.parse(prefix + "after"));
        if (old.isEmpty() || next.isEmpty()) return false;
        var before = VolcanoPassages.cells(level, old.get().save(new CompoundTag()));
        var after = VolcanoPassages.cells(level, next.get().save(new CompoundTag()));
        for (var offset : after.keySet()) if (!level.hasChunkAt(origin.offset(offset))) return false;
        after.forEach((offset, state) -> {
            var pos = origin.offset(offset);
            if (level.getBlockState(pos) == before.get(offset) && level.getBlockEntity(pos) == null) {
                level.setBlock(pos, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                        | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            }
        });
        VolcanoPassages.dirty(level, zeroOrigin);
        return true;
    }

    private void updateSupplyGround(ServerLevel level) {
        if (!supplyWellUpdated && applySupplyPatch(level, "well")) supplyWellUpdated = true;
        if (!supplyGroundUpdated && applySupplyPatch(level, "supply_ground")) supplyGroundUpdated = true;
    }

    private void furnishSupplyShop(ServerLevel level) {
        var mat = rooms[4].origin.offset(36, 5, 31);
        var slab = rooms[4].origin.offset(38, 5, 30);
        if (!level.hasChunkAt(mat) || !level.hasChunkAt(slab)) return;
        // The old template contained only air here. Preserve a visitor's furnishings.
        if (level.isEmptyBlock(slab)) level.setBlockAndUpdate(slab,
                GingerIslandBlocks.get("ginger_volcano_dwarf_slab").defaultBlockState());
        if (level.isEmptyBlock(mat.west()) && level.isEmptyBlock(mat) && level.isEmptyBlock(mat.east())) {
            var main = com.stardew.craft.block.ModBlocks.VOLCANO_SHOP_RUNNER.get().defaultBlockState();
            var extension = main.setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.PART,
                    com.stardew.craft.block.decor.MapDecorStaticBlock.Part.EXTENSION);
            level.setBlockAndUpdate(mat, main);
            level.setBlockAndUpdate(mat.west(), extension);
            level.setBlockAndUpdate(mat.east(), extension);
        }
        supplyShopFurnished = true;
        VolcanoPassages.dirty(level, zeroOrigin);
    }

    private void tintSupplyWater(net.minecraft.server.level.ServerLevel level) {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft", "volcano_supply_well");
        var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var target = registry.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, id));
        if (target.isEmpty()) return;
        var origin = rooms[4].origin();
        // Quart cells touching the 4x4 surface, plus one sampling cell around the rim for biome blending.
        var min = origin.offset(24, 0, 24);
        var max = origin.offset(35, 11, 39);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                if (!VolcanoEntranceInstallation.requestChunk(level, new net.minecraft.core.BlockPos(x << 4, min.getY(), z << 4))) return;
            }
        }
        var box = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(min, max);
        GourmandCavePlacement.tintWater(level, box, target.get(), previous ->
                previous.is(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft", "stardew_default"))
                        || previous.is(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft", "volcano")));
        supplyWaterTinted = true;
        VolcanoPassages.dirty(level, zeroOrigin);
    }

    boolean retreatIfRebuilding(ServerPlayer player, Room room) {
        if (slot(room).pending.isEmpty()) return false;
        // Reconnecting inside a partly written room must not activate its
        // stairs or send the visitor into another unfinished or blocked exit.
        for (int lower = room.number - 1; lower > 0; lower--) {
            var previous = slot(rooms[lower - 1]);
            if (previous.ready && previous.pending.isEmpty() && returnToExit(player, lower)) return true;
        }
        returnToExit(player, 0);
        return true;
    }

    void visit(ServerPlayer player, Room room) {
        if (room == rooms[8]) repairNinthSteps(player.serverLevel());
        var level = player.serverLevel();
        var plan = current(room);
        lightStairs(level, room);
        if (room == rooms[4] && !supplyShopFurnished) furnishSupplyShop(level);
        if (room == rooms[4] && (!supplyWellUpdated || !supplyGroundUpdated)) updateSupplyGround(level);
        if (room == rooms[4] && !supplyWaterTinted) tintSupplyWater(level);
        var switches = slot(room).switches;
        var layout = VolcanoDailyPieces.plan(plan.template);
        if (switches == null) switches = layout.switches();
        for (var branch : layout.branches()) {
            for (var button : branch.buttons()) {
                if (!switches.contains(button)) continue;
                var at = room.origin.offset(branch.door());
                var plate = level.getBlockState(room.origin.offset(button));
                if (!(plate.getBlock() instanceof VolcanoFloorSwitchBlock) || !plate.getValue(VolcanoFloorSwitchBlock.PRESSED)) break;
                VolcanoGatePartBlock.updatePanel(level, at, 1, 1);
                var starts = slot(room).branchStarts;
                long start = VolcanoPassages.openGrille(level, at, starts.getOrDefault(branch.door(), -1L));
                if (start >= 0) starts.putIfAbsent(branch.door(), start);
                break;
            }
        }
        switches = layout.exitButtons(switches);
        if (!switches.isEmpty()) {
            var gate=room.origin.offset(plan.end).above(5);
            var state=level.getBlockState(gate);
            boolean opened=state.is(com.stardew.craft.block.ModBlocks.VOLCANO_RETURN_GATE.get())
                    && state.getValue(VolcanoGatePartBlock.PART)==2;
            if (!opened) {
                int pressed = (int) switches.stream().filter(at->{
                    var plate=level.getBlockState(room.origin.offset(at));
                    return plate.getBlock() instanceof VolcanoFloorSwitchBlock && plate.getValue(VolcanoFloorSwitchBlock.PRESSED);
                }).count();
                VolcanoGatePartBlock.updatePanel(level, gate, switches.size(), pressed);
                if (pressed == switches.size()) slot(room).gateStart=VolcanoPassages.openGrille(level,gate,slot(room).gateStart);
                if (onUpperLanding(player.blockPosition(), plan.northWarp())) return;
            } else {
                VolcanoGatePartBlock.updatePanel(level, gate, switches.size(), switches.size());
            }
        }
        if (room != rooms[4] && slot(room).encounters.update(level, room.origin, room.number,
                plan.start, plan.end, plan.template, VolcanoPassages.encounterDay(level, room.origin, room.number),
                slot(room).minerals != null && slot(room).minerals.dailyDirt())) VolcanoPassages.dirty(level, zeroOrigin);
        var south = plan.southWarp();
        var feet = player.blockPosition();
        if (feet.getX() == south.getX() && feet.getZ() >= south.getZ() && feet.getZ() <= south.getZ()+2
                && feet.getY() >= south.getY()-1 && feet.getY() <= south.getY()+1) {
            int lower = room.number - 1;
            if (lower == 0 || prepare(player, level, rooms[lower - 1])) {
                var north = lower == 0 ? zeroOrigin.offset(37, 6, 3) : current(rooms[lower - 1]).northWarp();
                recoverCrossing(player, room.number, stairGeometry(north, south), false);
            } else reportBlockedLanding(player, rooms[lower - 1]);
        } else if (room.number < rooms.length) {
            approach(player, rooms[room.number], plan.northWarp());
        }
    }

    private boolean returnToExit(ServerPlayer player, int floor) {
        var step = floor == 0 ? zeroOrigin.offset(37, 5, 5)
                : current(rooms[floor - 1]).northWarp().offset(0, -1, 2);
        return VolcanoPassages.returnToUpperStep(player, step);
    }
}
