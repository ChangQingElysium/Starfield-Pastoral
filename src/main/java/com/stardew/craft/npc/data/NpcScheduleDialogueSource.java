package com.stardew.craft.npc.data;

import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Reads schedule dialogue from a locally supplied Content directory. */
public final class NpcScheduleDialogueSource {
    public static final String PREFIX = "source:";
    private static final Pattern STRING_KEY =
            Pattern.compile("source:(Strings/(?:schedules/[A-Za-z0-9_]+|1_6_Strings|animationDescriptions)):([A-Za-z0-9_.]+)");
    private static final Set<String> TRANSLATED = Set.of(
            "de_de", "es_es", "fr_fr", "hu_hu", "it_it", "ja_jp",
            "ko_kr", "pt_br", "ru_ru", "tr_tr", "zh_cn");
    private static final String CONTENT_PROPERTY = "stardewcraft.dialogueContent";

    private NpcScheduleDialogueSource() {}

    public static String resolve(String reference, String language) {
        var key = STRING_KEY.matcher(reference);
        if (!key.matches()) return "";
        String locale = language.toLowerCase(Locale.ROOT);
        String suffix = TRANSLATED.contains(locale)
                ? "." + locale.substring(0, 2) + "-" + locale.substring(3).toUpperCase(Locale.ROOT)
                : "";
        try {
            Path root = Path.of(System.getProperty(CONTENT_PROPERTY, "config/stardewcraft/dialogue-content"));
            Path file = root.resolve(key.group(1) + suffix + ".json");
            if (!Files.isRegularFile(file)) return "";
            try (var reader = Files.newBufferedReader(file)) {
                var entries = JsonParser.parseReader(reader);
                if (!entries.isJsonObject()) return "";
                var entry = entries.getAsJsonObject().get(key.group(2));
                return entry != null && entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()
                        ? entry.getAsString() : "";
            }
        } catch (IOException | InvalidPathException | com.google.gson.JsonParseException error) {
            StardewCraft.LOGGER.warn("Could not read NPC schedule dialogue source {}", key.group(1), error);
            return "";
        }
    }
}
