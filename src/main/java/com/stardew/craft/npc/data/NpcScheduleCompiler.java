package com.stardew.craft.npc.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Compiles both legacy schedule strings and structured data into immutable ordered tasks. */
public final class NpcScheduleCompiler {
    public record Node(int time,String location,String point,int tileX,int tileY,int facing,String behavior,int index,
                       int spouseArrivalWalkTicks) {
        public Node(int time,String location,String point,int tileX,int tileY,int facing,String behavior,int index) {
            this(time,location,point,tileX,tileY,facing,behavior,index,0);
        }
    }
    private NpcScheduleCompiler() {}

    public static Map<String,List<Node>> compile(JsonObject root) {
        com.stardew.craft.npc.runtime.NpcScheduleRules.validate(root);
        validateGoto(root);
        Map<String,List<Node>> result=new LinkedHashMap<>();
        for (var day:root.entrySet()) {
            if (day.getKey().startsWith("_") || !day.getValue().isJsonObject()) continue;
            result.put(day.getKey(), compileDay(day.getKey(), day.getValue().getAsJsonObject()));
        }
        return Map.copyOf(result);
    }

    /** Compile the selected day's timed entries after the full schedule has resolved its branches. */
    public static List<Node> compileDay(String name, JsonObject day) {
        List<Map.Entry<String,JsonElement>> entries=day.entrySet().stream()
                .filter(e->!e.getKey().startsWith("_"))
                .sorted(Comparator.comparingInt(e->time(e.getKey()))).toList();
        var arrivalWalks = day.getAsJsonObject("_spouse_arrival_walk_ticks");
        if (arrivalWalks != null) for (var entry : arrivalWalks.entrySet()) {
            if (time(entry.getKey()) < 0 || !day.has(entry.getKey()) || !entry.getValue().isJsonPrimitive()
                    || !entry.getValue().getAsJsonPrimitive().isNumber() || entry.getValue().getAsBigDecimal().intValueExact() <= 0)
                throw new IllegalArgumentException("Invalid spouse arrival walk " + name + "/" + entry.getKey());
        }
        List<Node> nodes=new ArrayList<>();
        String previous="";
        for (var entry:entries) {
            int checkpoint=time(entry.getKey());
            if (checkpoint<0) throw new IllegalArgumentException("Invalid schedule time " + name+"/"+entry.getKey());
            Node node=parse(checkpoint,entry.getValue(),previous,nodes.size());
            if (arrivalWalks != null && arrivalWalks.has(entry.getKey())) {
                node = new Node(node.time(),node.location(),node.point(),node.tileX(),node.tileY(),node.facing(),
                        node.behavior(),node.index(),arrivalWalks.get(entry.getKey()).getAsInt());
            }
            nodes.add(node); previous=node.location();
        }
        return List.copyOf(nodes);
    }

    private static void validateGoto(JsonObject root) {
        for (String season : List.of("spring", "summer", "fall", "winter")) {
            var checked = new java.util.HashSet<String>();
            for (var entry : root.entrySet()) {
                if (!entry.getKey().startsWith("_") && entry.getValue().isJsonObject()) {
                    validateRoute(root, entry.getKey(), season, checked, new java.util.HashSet<>());
                }
            }
        }
    }

    private static void validateRoute(JsonObject root, String key, String season,
                                      java.util.Set<String> checked, java.util.Set<String> visiting) {
        if (checked.contains(key)) return;
        if (!visiting.add(key)) throw new IllegalArgumentException("Schedule GOTO cycle: " + key);
        var day = root.getAsJsonObject(key);
        for (String field : List.of("_goto", "_fallback")) {
            if (!day.has(field)) continue;
            String target = routeTarget(root, day.get(field).getAsString(), season);
            if (target == null) throw new IllegalArgumentException("Missing GOTO: " + day.get(field));
            validateRoute(root, target, season, checked, visiting);
        }
        visiting.remove(key);
        checked.add(key);
    }

    /** Source GOTO season falls back to spring when that season has no explicit entry. */
    public static String routeTarget(JsonObject root, String rawTarget, String season) {
        String target = rawTarget.trim();
        if ("season".equalsIgnoreCase(target)) {
            target = root.keySet().stream().anyMatch(season::equalsIgnoreCase) ? season : "spring";
        }
        for (var entry : root.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(target) && entry.getValue().isJsonObject()) return entry.getKey();
        }
        return null;
    }

    public static int time(String key) {
        try {
            int value=Integer.parseInt(key);
            return value>=0 && value<=2959 && value%100<60 ? value : -1;
        } catch (NumberFormatException ignored) { return -1; }
    }

    private static Node parse(int time,JsonElement value,String previous,int index) {
        if (value.isJsonObject()) {
            JsonObject o=value.getAsJsonObject();
            String location=o.has("location")?o.get("location").getAsString():previous;
            String point=o.has("point")?o.get("point").getAsString():"";
            int x=o.has("tile_x")?o.get("tile_x").getAsBigDecimal().intValueExact():0;
            int y=o.has("tile_y")?o.get("tile_y").getAsBigDecimal().intValueExact():0;
            return node(time,location,point,x,y,o.has("facing")?o.get("facing").getAsBigDecimal().intValueExact():2,
                    o.has("behavior")?o.get("behavior").getAsString():"",index);
        }
        String[] parts=value.getAsString().trim().split("\\s+");
        int i=0;
        String location=integer(parts[0])?previous:parts[i++];
        if (i>=parts.length) throw new IllegalArgumentException("Schedule target missing: " + value);
        String point="";
        int x=0,y=0,facing=2;
        if (parts[i].startsWith("@")) {
            point=parts[i++].substring(1);
            if (point.isBlank()) throw new IllegalArgumentException("Empty schedule point");
            if (i<parts.length && integer(parts[i])) facing=Integer.parseInt(parts[i++]);
        } else if (parts.length-i==1 && integer(parts[i])) {
            facing=Integer.parseInt(parts[i++]);
        } else {
            if (parts.length-i<3) throw new IllegalArgumentException("Invalid schedule target: " + value);
            x=Integer.parseInt(parts[i++]); y=Integer.parseInt(parts[i++]); facing=Integer.parseInt(parts[i++]);
        }
        String behavior = "";
        var dialogue = new java.util.StringJoiner(" ");
        for (; i<parts.length; i++) {
            String token = parts[i];
            if (token.startsWith("dialogue:")) dialogue.add(token);
            else if (behavior.isEmpty()) behavior = token;
        }
        // Runtime activity and square-walk lookups both read the leading behavior token.
        if (dialogue.length() > 0) behavior = behavior.isEmpty() ? dialogue.toString() : behavior + " " + dialogue;
        return node(time,location,point,x,y,facing,behavior,index);
    }

    private static Node node(int time,String location,String point,int x,int y,int facing,String behavior,int index) {
        if (location.isBlank() || facing<0 || facing>3) throw new IllegalArgumentException("Invalid schedule location/facing");
        return new Node(time,location,point,x,y,facing,behavior,index);
    }
    private static boolean integer(String s) {
        try { Integer.parseInt(s); return true; } catch (NumberFormatException ignored) { return false; }
    }
}
