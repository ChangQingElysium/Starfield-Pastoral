package com.stardew.craft.cutscene.server;

import net.minecraft.server.level.ServerPlayer;

public final class JodiDinner {
    public static final String PENDING = QuestItemDelivery.FISH.receipt;

    private JodiDinner() {}

    public static boolean isDinner(String id) {
        return "jodi_fish_casserole_dinner".equals(id)
                || "jodi_fish_casserole_dinner_year_two".equals(id);
    }

    /** SamHouse 94/95 remove one bass and quest 22 before their first spoken line. */
    static boolean acceptFish(ServerPlayer player) {
        return QuestItemDelivery.FISH.accept(player);
    }

    public static void clearDelivery(ServerPlayer player) {
        QuestItemDelivery.FISH.clear(player);
    }
}
