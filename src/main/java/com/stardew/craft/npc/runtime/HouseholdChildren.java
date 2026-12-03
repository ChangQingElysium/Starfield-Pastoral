package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemStacks;
import net.minecraft.world.item.ItemStack;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Births are owned by a marriage until delivery. Children belong to their residence thereafter. */
public final class HouseholdChildren extends SavedData {
    private final MinecraftServer server;

    HouseholdChildren(MinecraftServer server) { this.server = server; }

    enum Stage { ASK, ASK_PARTNER, EXPECTING, NAMING, CHOOSING_NAME }
    record Birth(UUID id, UUID farmer, UUID otherFarmer, String npc, UUID home, UUID namingParent,
                 int day, Stage stage, boolean adoption, boolean boy, boolean dark) {
        Birth(UUID id, UUID farmer, UUID otherFarmer, String npc, UUID home, UUID namingParent,
              int day, Stage stage, boolean adoption, boolean boy) {
            this(id,farmer,otherFarmer,npc,home,namingParent,day,stage,adoption,boy,false);
        }
        Child newborn(String name, int birthday) {
            return new Child(id,home,farmer,otherFarmer,npc,name,boy,birthday,adoption,dark);
        }
        boolean parent(UUID id) { return farmer.equals(id) || id.equals(otherFarmer); }
        Birth inHome(UUID house) {
            return new Birth(id,farmer,otherFarmer,npc,house,namingParent,day,stage,adoption,boy,dark);
        }
        Birth advance(Stage next, int date) {
            return new Birth(id, farmer, otherFarmer, npc, home, namingParent, date, next, adoption, boy, dark);
        }
        Birth delivery(UUID house, UUID namer, int date, boolean male, boolean adopted) {
            return new Birth(id, farmer, otherFarmer, npc, house, namer, date, Stage.NAMING, adopted, male, false);
        }
    }
    record ArrivalNotice(UUID id, UUID viewer, UUID namer, boolean adoption, boolean boy) {
        static ArrivalNotice forOtherParent(Birth b) {
            UUID viewer = b.namingParent.equals(b.farmer) ? b.otherFarmer : b.farmer;
            return new ArrivalNotice(b.id,viewer,b.namingParent,b.adoption,b.boy);
        }
    }
    private final Map<UUID,ArrivalNotice> arrivalNotices = new HashMap<>();

    List<ArrivalNotice> noticesFor(UUID viewer) {
        return arrivalNotices.values().stream().filter(notice -> notice.viewer.equals(viewer))
                .sorted(Comparator.comparing(ArrivalNotice::id)).toList();
    }

    boolean readNotice(UUID id, UUID viewer) {
        var notice = arrivalNotices.get(id);
        if (notice == null || !notice.viewer.equals(viewer)) return false;
        arrivalNotices.remove(id);
        setDirty();
        return true;
    }

    public record Child(UUID id, UUID home, UUID farmer, UUID otherFarmer, String npc, String internalName, boolean boy, int birthday, boolean adopted, boolean dark) {
        public String name() { return internalName.stripTrailing(); }

        /** The original NPC birth announces to the other farmers in the same save. */
        boolean announcesTo(MinecraftServer server, UUID viewer) {
            if (otherFarmer != null) return false;
            if (farmer.equals(viewer)) return true;
            var cabin = com.stardew.craft.building.runtime.BuildingWorldData.get(server).find(home);
            var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(server).getFarmByInstanceId(cabin == null ? home : cabin.farmId());
            return farm != null && farm.isFarmer(viewer);
        }

        int daysWithParents(UUID parent,String spouse,int day) {
            return farmer.equals(parent) && npc.equals(spouse) && otherFarmer == null ? day-birthday : -1;
        }

        public int age(int day) {
            int days = day - birthday;
            return days < 13 ? 0 : days < 27 ? 1 : days < 55 ? 2 : 3;
        }
    }

    final Map<UUID,Birth> births = new HashMap<>();
    record Friendship(int points, int lastTalkDay) {}
    private record FloorPosition(int day,net.minecraft.world.phys.Vec3 feet) {}
    private final Map<UUID,FloorPosition> floorPositions = new HashMap<>();

    net.minecraft.world.phys.Vec3 floorPosition(UUID id,int day) {
        var position = floorPositions.get(id);
        return position != null && position.day == day ? position.feet : null;
    }

    void rememberFloor(UUID id,int day,net.minecraft.world.phys.Vec3 feet) {
        if (!feet.equals(floorPosition(id,day))) {
            floorPositions.put(id,new FloorPosition(day,feet));
            setDirty();
        }
    }

    private int lastSettledDay = Integer.MIN_VALUE;
    private final Map<UUID,Map<UUID,Friendship>> friendships = new HashMap<>();
    private final Map<UUID,Child> children = new HashMap<>();

    public static HouseholdChildren get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(() -> new HouseholdChildren(server),
                (tag, registries) -> {
                    var valley = server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
                    return load(server, tag, registries, valley == null ? server.overworld().getSeed() : valley.getSeed());
                })), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(() -> new HouseholdChildren(server),
                (tag, registries) -> {
                    var valley = server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
                    return load(server, tag, registries, valley == null ? server.overworld().getSeed() : valley.getSeed());
                })), "stardew_household_children");
    }

    boolean hasToddler(int day) { return children.values().stream().anyMatch(child -> child.age(day)==3); }

    List<Child> children(UUID house) {
        return children.values().stream().filter(child -> child.home.equals(house))
                .sorted(Comparator.comparingInt(Child::birthday).thenComparing(Child::id)).toList();
    }

    net.minecraft.core.BlockPos childBed(net.minecraft.server.level.ServerLevel level,
                                         com.stardew.craft.farm.SpouseResidence home, Child child) {
        if (!child.home.equals(home.id())) return null;
        int index = children(home.id()).indexOf(child);
        return com.stardew.craft.farm.FarmhouseBedLocations.forChildren(level).pillow(level,home,index);
    }

    List<ChildSocialOverview.Row> socialRows(MinecraftServer server, UUID viewer) {
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(server).getFarmsForPlayer(viewer).stream()
                .map(com.stardew.craft.farm.FarmInstance::getInstanceId).collect(java.util.stream.Collectors.toSet());
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(server);
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        return children.values().stream().filter(child -> {
            if (viewer.equals(child.farmer) || viewer.equals(child.otherFarmer) || farms.contains(child.home)) return true;
            var cabin = buildings.find(child.home);
            return cabin != null && farms.contains(cabin.farmId());
        }).sorted(Comparator.comparing(Child::name).thenComparing(Child::id)).map(child -> {
            var bond = childFriendship(child.id,viewer);
            return new ChildSocialOverview.Row(child.id,child.name(),child.age(day),child.boy,child.dark,
                    bond == null ? 0 : bond.points());
        }).toList();
    }

    Friendship childFriendship(UUID child, UUID player) {
        return friendships.getOrDefault(child, Map.of()).get(player);
    }

    boolean meetChild(UUID child, UUID player) {
        if (!children.containsKey(child)) return false;
        var bonds = friendships.computeIfAbsent(child, ignored -> new HashMap<>());
        if (bonds.putIfAbsent(player, new Friendship(250, Integer.MIN_VALUE)) != null) return false;
        setDirty();
        return true;
    }

    void finishPlay(UUID child, UUID player, int day) {
        if (!children.containsKey(child)) return;
        meetChild(child,player);
        var old = childFriendship(child,player);
        if (old.lastTalkDay() >= day) return;
        int gain = com.stardew.craft.book.BookPowerEffects.applyFriendshipGain(
                com.stardew.craft.player.PlayerDataManager.getPlayerData(player),20);
        friendships.get(child).put(player,new Friendship(Math.min(2749,old.points() + gain),day));
        setDirty();
    }

    void settleDay(int previousDay, Set<UUID> participatingFarmers) {
        if (friendships.isEmpty() || previousDay <= lastSettledDay) return;
        lastSettledDay = previousDay;
        for (var bonds : friendships.values()) {
            bonds.replaceAll((farmer,bond) -> {
                if (!participatingFarmers.contains(farmer)) return bond;
                int delta = NpcFriendshipDailyService.calculateDailyFriendshipDelta(
                        bond.points(),bond.lastTalkDay() >= previousDay,false,false);
                return delta == 0 ? bond : new Friendship(Math.max(0,bond.points() + delta),bond.lastTalkDay());
            });
        }
        setDirty();
    }

    Child child(UUID id) { return children.get(id); }

    private final Map<UUID,ItemStack> hats = new HashMap<>();

    ItemStack hat(UUID child) { return hats.getOrDefault(child,ItemStack.EMPTY); }

    void setHat(UUID child, ItemStack hat) {
        if (hat.isEmpty()) hats.remove(child);
        else hats.put(child,hat.copyWithCount(1));
        setDirty();
    }

    List<ItemStack> removeChildren(List<Child> atShrine) {
        var returns = new java.util.ArrayList<ItemStack>();
        for (var child : atShrine) {
            if (!children.remove(child.id,child)) continue;
            var hat = hats.remove(child.id);
            if (hat != null) returns.add(hat);
            friendships.remove(child.id);
            floorPositions.remove(child.id);
            arrivalNotices.remove(child.id);
            births.remove(child.id);
            setDirty();
        }
        return returns;
    }

    boolean space(UUID house, int day) {
        var kids = children(house);
        return kids.isEmpty() || kids.size() == 1 && com.stardew.craft.port.PortJava.getFirst(kids).age(day) == 3;
    }

    public boolean cribInUse(UUID house, int day) {
        return births.values().stream().anyMatch(b -> b.home.equals(house)
                && (b.stage == Stage.EXPECTING || b.stage == Stage.NAMING))
                || children(house).stream().anyMatch(k -> k.age(day) < 3);
    }

    void put(Birth birth) {
        var old = births.put(birth.id,birth);
        if (birth.stage == Stage.NAMING && birth.otherFarmer != null && (old == null || old.stage != Stage.NAMING))
            arrivalNotices.put(birth.id,ArrivalNotice.forOtherParent(birth));
        setDirty();
    }
    void remove(UUID id) { if (births.remove(id) != null) setDirty(); }

    boolean beginCoupleNaming(UUID id, UUID parent) {
        var birth = births.get(id);
        if (birth == null || birth.stage != Stage.NAMING || birth.otherFarmer == null
                || !birth.namingParent.equals(parent) || children.containsKey(id)) return false;
        children.put(id,birth.newborn("Baby",birth.day));
        put(birth.advance(Stage.CHOOSING_NAME,birth.day));
        return true;
    }

    Child name(UUID id, UUID parent, String name) {
        var birth = births.get(id);
        return birth == null ? null : name(id,parent,name,birth.day);
    }

    Child name(UUID id, UUID parent, String name, int namingDay) {
        var birth = births.get(id);
        if (birth == null || !birth.namingParent.equals(parent)
                || birth.stage != (birth.otherFarmer == null ? Stage.NAMING : Stage.CHOOSING_NAME)
                || name == null || name.isBlank() || name.length() > 32
                || name.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 167)) return null;
        // A player couple already has a live, aging child while the naming menu is open.
        int birthday = birth.otherFarmer == null ? Math.max(birth.day,namingDay) : birth.day;
        var child = birth.newborn(availableName(name.strip(),birth.home,birth.otherFarmer == null),birthday);
        children.put(id, child);
        remove(id);
        return child;
    }

    private String availableName(String requested, UUID home, boolean npcFamily) {
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(server);
        UUID farm = ChildNames.farm(buildings,home);
        var occupied = ChildNames.occupied(server,farm,npcFamily,requested);
        for (var child : children.values()) {
            if (farm.equals(ChildNames.farm(buildings,child.home))) occupied.add(child.internalName);
        }
        String name = requested;
        while (occupied.contains(name)) name += " ";
        return name;
    }

    private static CompoundTag family(UUID id, UUID home, UUID farmer, UUID other, String npc, int day) {
        var t = new CompoundTag();
        t.putUUID("Id", id); t.putUUID("Home", home); t.putUUID("Farmer", farmer);
        if (other != null) t.putUUID("Partner", other);
        t.putString("Npc", npc); t.putInt("Day", day);
        return t;
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("LastSettledFriendshipDay",lastSettledDay);
        var pending = new ListTag();
        for (var b : births.values()) {
            var t = family(b.id,b.home,b.farmer,b.otherFarmer,b.npc,b.day);
            t.putUUID("Namer",b.namingParent); t.putString("Stage",b.stage.name());
            t.putBoolean("Adoption",b.adoption); t.putBoolean("Boy",b.boy);
            if (b.stage == Stage.NAMING || b.stage == Stage.CHOOSING_NAME) t.putBoolean("Dark",b.dark);
            pending.add(t);
        }
        tag.put("Births",pending);
        var notices = new ListTag();
        for (var notice : arrivalNotices.values()) {
            var t = new CompoundTag();
            t.putUUID("Id",notice.id); t.putUUID("Viewer",notice.viewer); t.putUUID("Namer",notice.namer);
            t.putBoolean("Adoption",notice.adoption); t.putBoolean("Boy",notice.boy);
            notices.add(t);
        }
        tag.put("ArrivalNotices",notices);
        var kids = new ListTag();
        for (var k : children.values()) {
            var t = family(k.id,k.home,k.farmer,k.otherFarmer,k.npc,k.birthday);
            t.putBoolean("Dark",k.dark);
            t.putBoolean("Adoption",k.adopted); t.putString("Name",k.name()); t.putString("InternalName",k.internalName); t.putBoolean("Boy",k.boy); var friends = new ListTag();
            friendships.getOrDefault(k.id,Map.of()).forEach((player,bond) -> {
                var entry = new CompoundTag();
                entry.putUUID("Player",player);
                entry.putInt("Points",bond.points()); entry.putInt("TalkDay",bond.lastTalkDay()); friends.add(entry);
            });
            if (!friends.isEmpty()) t.put("Friendships",friends);
            if (!hat(k.id).isEmpty()) t.put("Hat",com.stardew.craft.port.PortItemStacks.save(hat(k.id), registries));
            var crawler = floorPositions.get(k.id);
            if (crawler != null) {
                t.putInt("CrawlDay",crawler.day);
                t.putDouble("CrawlX",crawler.feet.x); t.putDouble("CrawlY",crawler.feet.y); t.putDouble("CrawlZ",crawler.feet.z);
            }
            kids.add(t);
        }
        tag.put("Children",kids);
        return tag;
    }

    static HouseholdChildren load(MinecraftServer server, CompoundTag tag, HolderLookup.Provider registries, long seed) {
        var result = new HouseholdChildren(server);
        var oldNames = new java.util.ArrayList<UUID>();
        if (tag.contains("LastSettledFriendshipDay")) result.lastSettledDay = tag.getInt("LastSettledFriendshipDay");
        for (String table : List.of("Children","Births")) {
            for (var entry : tag.getList(table, Tag.TAG_COMPOUND)) {
                var t = (CompoundTag)entry;
                if (!t.hasUUID("Id") || !t.hasUUID("Farmer") || !t.hasUUID("Home")) continue;
                var id=t.getUUID("Id"); var farmer=t.getUUID("Farmer"); var home=t.getUUID("Home");
                var other=t.hasUUID("Partner") ? t.getUUID("Partner") : null;
                String npc=t.getString("Npc"); int day=t.getInt("Day");
                // Preserve exactly the appearance shown by saves from before children stored their skin tone.
                boolean hasTone = t.contains("Dark", Tag.TAG_BYTE);
                boolean dark = hasTone ? t.getBoolean("Dark") : "maru".equals(npc)
                        && com.stardew.craft.util.StardewDeterministicRandom.create(seed,day,0).nextDouble() < .5;
                if (!hasTone && (table.equals("Children") || Stage.NAMING.name().equals(t.getString("Stage"))))
                    result.setDirty();
                if (table.equals("Children")) {
                    boolean hasInternalName = t.contains("InternalName",Tag.TAG_STRING);
                    if (!hasInternalName) oldNames.add(id);
                    result.children.put(id,new Child(id,home,farmer,other,npc,t.getString(hasInternalName ? "InternalName" : "Name"),t.getBoolean("Boy"),day,t.getBoolean("Adoption"),dark));
                    if (t.contains("Hat",Tag.TAG_COMPOUND)) {
                        var hat = PortItemStacks.parseOptional(registries,t.getCompound("Hat"));
                        if (!hat.isEmpty()) result.hats.put(id,hat);
                    }
                    if (t.contains("CrawlDay")) result.floorPositions.put(id,new FloorPosition(t.getInt("CrawlDay"),
                            new net.minecraft.world.phys.Vec3(t.getDouble("CrawlX"),t.getDouble("CrawlY"),t.getDouble("CrawlZ"))));
                    for (var row : t.getList("Friendships",Tag.TAG_COMPOUND)) {
                        var savedBond = (CompoundTag)row;
                        if (savedBond.hasUUID("Player")) result.friendships.computeIfAbsent(id, ignored -> new HashMap<>())
                                .put(savedBond.getUUID("Player"), new Friendship(savedBond.getInt("Points"),savedBond.getInt("TalkDay")));
                    }
                } else if (t.hasUUID("Namer")) {
                    Stage stage;
                    try { stage=Stage.valueOf(t.getString("Stage")); } catch (IllegalArgumentException ignored) { continue; }
                    if (stage == Stage.CHOOSING_NAME) {
                        if (other == null || !result.children.containsKey(id)) continue;
                    } else if (result.children.containsKey(id)) continue;
                    result.births.put(id,new Birth(id,farmer,other,npc,home,t.getUUID("Namer"),day,stage,
                            t.getBoolean("Adoption"),t.getBoolean("Boy"),dark));
                }
            }
        }
        if (tag.contains("ArrivalNotices",Tag.TAG_LIST)) {
            for (var entry : tag.getList("ArrivalNotices",Tag.TAG_COMPOUND)) {
                var t = (CompoundTag)entry;
                if (!t.hasUUID("Id") || !t.hasUUID("Viewer") || !t.hasUUID("Namer")) continue;
                var id = t.getUUID("Id");
                if (result.children.containsKey(id) || result.births.containsKey(id))
                    result.arrivalNotices.put(id,new ArrivalNotice(id,t.getUUID("Viewer"),t.getUUID("Namer"),
                            t.getBoolean("Adoption"),t.getBoolean("Boy")));
            }
        } else {
            for (var birth : result.births.values()) if (birth.stage == Stage.NAMING && birth.otherFarmer != null)
                result.arrivalNotices.put(birth.id,ArrivalNotice.forOtherParent(birth));
        }
        // Keep pending player-couple babies in the world as "Baby". Reserve all completed new-format names first.
        var legacy = oldNames.stream().map(result.children::get)
                .filter(child -> !result.births.containsKey(child.id))
                .sorted(Comparator.comparingInt(Child::birthday).thenComparing(Child::id)).toList();
        for (var child : legacy) result.children.remove(child.id);
        for (var child : legacy) {
            String name = result.availableName(child.name(),child.home,child.otherFarmer == null);
            result.children.put(child.id,new Child(child.id,child.home,child.farmer,child.otherFarmer,child.npc,name,
                    child.boy,child.birthday,child.adopted,child.dark));
        }
        if (!oldNames.isEmpty()) result.setDirty();
        return result;
    }
}
