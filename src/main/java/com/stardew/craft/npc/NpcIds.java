package com.stardew.craft.npc;

import java.util.Locale;

/**
 * The one home for NPC id normalisation. The variants differ on purpose and are not interchangeable:
 * {@link String#trim()} only strips characters up to U+0020, while {@link String#isBlank()} also treats
 * other Unicode whitespace as blank. Pick the variant whose contract the caller already relied on.
 * Pure functions, safe on any thread; callers that need memoisation keep their own cache.
 */
public final class NpcIds {
    // Literal rather than StardewCraft.MODID so the standalone native NPC checks can compile this class alone.
    private static final String MOD_NAMESPACE = "stardewcraft:";

    private NpcIds() {
    }

    /** {@code null} becomes {@code ""}; otherwise trimmed and lower-cased with {@link Locale#ROOT}. */
    public static String canonical(String npcId) {
        return npcId == null ? "" : npcId.trim().toLowerCase(Locale.ROOT);
    }

    /** As {@link #canonical}, but any blank input (including non-ASCII whitespace) becomes {@code ""}. */
    public static String canonicalOrEmptyIfBlank(String npcId) {
        return npcId == null || npcId.isBlank() ? "" : npcId.trim().toLowerCase(Locale.ROOT);
    }

    /** As {@link #canonical}, but {@code null} or any blank input becomes {@code null}. */
    public static String canonicalOrNullIfBlank(String npcId) {
        return npcId == null || npcId.isBlank() ? null : npcId.trim().toLowerCase(Locale.ROOT);
    }

    /** {@link #canonical}, then drops a leading {@code stardewcraft:}; other namespaces are kept. */
    public static String withoutModNamespace(String npcId) {
        String value = canonical(npcId);
        return value.startsWith(MOD_NAMESPACE) ? value.substring(MOD_NAMESPACE.length()) : value;
    }
}
