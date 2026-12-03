package com.stardew.craft.npc.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A localized marriage dialogue page with household names and optional speaker gender. */
public record HouseholdDialogueLine(String key, List<String> names, Boolean maleSpeaker) {
    public HouseholdDialogueLine(String key,List<String> names) { this(key,names,null); }

    public static final String MOOD = "stardewcraft.married.mood.";
    public static final String CHORE = "stardewcraft.married.chore.";
    public static final String EXPECTING = "stardewcraft.married.expecting.";
    private static final String PREFIX = "stardewcraft.married.children.";
    private static final Pattern CHILD = Pattern.compile("\\{kid([12])\\}");

    public String reference() {
        var args = new JsonArray();
        names.forEach(args::add);
        if (maleSpeaker != null) args.add(maleSpeaker);
        return key + ":" + args;
    }

    public static HouseholdDialogueLine parse(String reference) {
        if (!reference.startsWith(PREFIX) && !reference.startsWith(EXPECTING) && !reference.startsWith(CHORE) && !reference.startsWith(MOOD)) return null;
        int split = reference.indexOf(':');
        if (split < 0) return null;
        var args = JsonParser.parseString(reference.substring(split + 1)).getAsJsonArray();
        Boolean male = null;
        if (!args.isEmpty() && com.stardew.craft.port.PortJava.getLast(args.asList()).getAsJsonPrimitive().isBoolean())
            male = args.remove(args.size()-1).getAsBoolean();
        return new HouseholdDialogueLine(reference.substring(0, split),
                args.asList().stream().map(arg -> arg.getAsString()).toList(),male);
    }

    /** LoadStringByGender selects the speaker's variant before parsing the dialogue script. */
    public String speakerText(String translation) {
        int slash = translation.indexOf('/');
        if (maleSpeaker == null || slash < 0) return translation;
        return maleSpeaker ? translation.substring(0,slash) : translation.substring(translation.lastIndexOf('/')+1);
    }

    /** Insert player-entered names only after the Stardew script has been parsed. */
    public String display(String page) {
        if (key.startsWith(CHORE)) {
            String pet = names.isEmpty() ? "" : com.stardew.craft.port.PortJava.getFirst(names);
            if (pet.isEmpty()) pet = net.minecraft.locale.Language.getInstance().getOrDefault(CHORE+"no_pet");
            return page.replace("{pet}", pet);
        }
        boolean lower = key.equals(MOOD + "4486");
        if (lower || key.startsWith(EXPECTING)) {
            String name = names.isEmpty() ? "" : com.stardew.craft.port.PortJava.getFirst(names);
            String term = names.size() > 1 ? names.get(1) : "";
            String resolved = term.isEmpty() ? name : net.minecraft.locale.Language.getInstance().getOrDefault(term,name);
            return page.replace("{spouse}",lower ? resolved.toLowerCase(java.util.Locale.ROOT) : resolved);
        }
        return CHILD.matcher(page).replaceAll(match -> {
            int index = Integer.parseInt(match.group(1)) - 1;
            return Matcher.quoteReplacement(index < names.size() ? names.get(index) : "");
        });
    }
}
