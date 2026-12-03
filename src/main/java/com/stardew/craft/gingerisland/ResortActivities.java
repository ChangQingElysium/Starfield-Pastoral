package com.stardew.craft.gingerisland;

import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;

/** IslandSouth.IslandActivityAssigments. Each time slot shares its pools across all visitors. */
final class ResortActivities {
    private static final Set<String> BEACH_ANIMATIONS = Set.of("penny_beach_towel", "haley_beach_towel",
            "abigail_beach_umbrella", "alex_beach_towel", "elliott_beach_drink", "maru_beach_towel",
            "emily_beach_dance", "sam_beach_towel", "sebastian_beach_towel", "sebastian_beach_umbrella",
            "shane_beach_drink", "leah_beach_drink");
    private static final Set<String> TEENS = Set.of("abigail","maru","penny","sam","sebastian");
    record Tile(int x, int y) {}
    private final List<Tile> shore = pool(9,33,13,33,17,33,24,33,28,32,32,31);
    private final List<Tile> chairs = pool(20,24,30,29);
    private final List<Tile> umbrellas = pool(26,26,28,29,10,27);
    private final List<Tile> towels = pool(14,27,17,28,20,27,23,28);
    private final List<Tile> bar = pool(12,23,15,23);
    private final List<Tile> walks = pool(7,16,31,24,18,13);
    private final Map<String,String> animations = new HashMap<>();
    private final CompoundTag assignments = new CompoundTag();
    private final StardewDeterministicRandom random;
    private final Map<String,String> previous;

    private ResortActivities(StardewDeterministicRandom random, Map<String,String> previous) {
        this.random = random;
        this.previous = previous;
    }

    private static List<Tile> pool(int... xy) {
        var tiles = new ArrayList<Tile>();
        for (int i=0; i<xy.length; i+=2) tiles.add(new Tile(xy[i],xy[i+1]));
        return tiles;
    }

    static CompoundTag plan(StardewDeterministicRandom random, List<String> roster) {
        var day = new CompoundTag();
        Map<String,String> last = Map.of();
        for (int time : List.of(1200,1400,1600)) {
            var slot = new ResortActivities(random,last);
            var order = new ArrayList<>(roster);
            for (int n=order.size(); n>1; n--) Collections.swap(order,n-1,random.nextInt(n));
            slot.assign(order);
            day.put(Integer.toString(time),slot.assignments);
            last = slot.animations;
        }
        return day;
    }

    private void assign(List<String> visitors) {
        for (String who : visitors) {
            if (assignments.contains(who)) continue;
            if (who.equals("gus")) {
                assignments.put(who,new CompoundTag());
                for (String guest : visitors) {
                    if (!assignments.contains(guest) && !ResortVisitors.CHILDREN.contains(guest))
                        trySpot(guest,bar,"Bar",guest+"_beach_drink",false,.5);
                }
            } else if (who.equals("sam") && trySpot(who,towels,"Towel","sam_beach_towel",true,.5)
                    && visitors.contains("emily") && !assignments.contains("emily")) {
                var sam = assignments.getCompound(who);
                trySpot("emily",pool(sam.getInt("x")+1,sam.getInt("y")+1),"Dance","emily_beach_dance",true,1);
            }
        }
        for (String who : visitors) {
            if (assignments.contains(who) || trySpot(who,towels,"Towel",who+"_beach_towel",true,.5)
                    || trySpot(who,walks,"Wander","square_3_3",false,.4)
                    || trySpot(who,umbrellas,"Umbrella",who+"_beach_umbrella",true,who.equals("abigail")?.5:.1)) continue;
            if (!TEENS.contains(who) && !ResortVisitors.CHILDREN.contains(who)
                    && trySpot(who,chairs,"Chair","_beach_chair",false,.4)) continue;
            trySpot(who,shore,"Shore","",false,1);
        }
    }

    private boolean trySpot(String who, List<Tile> pool, String type, String animation, boolean required, double chance) {
        boolean walk = animation.equals("square_3_3");
        // The umbrella call in the source does not receive last_activity_assignments.
        if (!walk && !animation.isEmpty() && !type.equals("Umbrella") && animation.equals(previous.get(who))) return false;
        if (pool.isEmpty() || random.nextDouble() >= chance) return false;
        int index = random.nextInt(pool.size());
        if (!walk && !BEACH_ANIMATIONS.contains(animation)) {
            if (required) return false;
            animation = "";
        }
        var tile = pool.remove(index);
        var spot = new CompoundTag();
        spot.putInt("x",tile.x());
        spot.putInt("y",tile.y());
        spot.putString("type",type);
        spot.putString("animation",animation);
        var sheet = NpcDataRegistry.dialogues().get(who);
        if (sheet != null && sheet.has("entries")) {
            var entries = sheet.getAsJsonObject("entries");
            String key = entries.has("Resort_"+type) ? "Resort_"+type : "Resort";
            if (entries.has(key)) {
                int count = 1;
                while (entries.has(key+"_"+(count+1))) count++;
                int choice = 1 + random.nextInt(count);
                spot.putString("dialogue",entries.get(choice==1 ? key : key+"_"+choice).getAsString());
            }
        }
        assignments.put(who,spot);
        animations.put(who,animation);
        return true;
    }
}
