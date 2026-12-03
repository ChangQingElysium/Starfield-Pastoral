package com.stardew.craft.npc.data;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A single interaction in one localized Stardew dialogue. $b pages stay in the same interaction. */
public record NpcDialoguePart(String translationKey, int index, int count) {
    public static final NpcDialoguePart SANDY_SATURDAY_MILK = new NpcDialoguePart("stardewcraft.npc.sandy.sat", 3, 5);
    private static final String PREFIX = "conversation:";
    private static final Pattern REFERENCE = Pattern.compile("conversation:(\\d+)/(\\d+):(.+)");
    private static final Pattern END_INTERACTION = Pattern.compile(Pattern.quote("#$e#"));
    private static final Pattern FIRST_VISIT = Pattern.compile("^#?\\$1 [^#]+#");

    public String reference() {
        return PREFIX + index + "/" + count + ":" + translationKey;
    }

    public NpcDialoguePart next() {
        return index + 1 < count ? new NpcDialoguePart(translationKey, index + 1, count) : null;
    }

    public String localizedText(String original) {
        String[] parts = END_INTERACTION.split(original, -1);
        // A leading $e has no preceding line to end (Demetrius, summer_Mon).
        int position = parts[0].isEmpty() ? index + 1 : index;
        if (position >= parts.length) return "";
        String page = parts[position];
        if (equals(SANDY_SATURDAY_MILK)) return page.replace("[184]", "").stripTrailing();
        return index == 0 ? FIRST_VISIT.matcher(page).replaceFirst("") : page;
    }

    public static NpcDialoguePart parse(String value) {
        if (value == null || !value.startsWith(PREFIX)) return null;
        Matcher match = REFERENCE.matcher(value);
        if (!match.matches()) return null;
        try {
            int index = Integer.parseInt(match.group(1));
            int count = Integer.parseInt(match.group(2));
            return index < count ? new NpcDialoguePart(match.group(3), index, count) : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
