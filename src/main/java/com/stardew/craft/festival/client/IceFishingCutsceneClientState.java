package com.stardew.craft.festival.client;

public final class IceFishingCutsceneClientState {
    private static boolean playerWon;
    private static boolean anyPlayerWon;
    private static String winnerText = "";

    private IceFishingCutsceneClientState() {
    }

    public static void set(boolean won, boolean anyWon, String text) {
        playerWon = won;
        anyPlayerWon = anyWon;
        winnerText = text == null ? "" : text;
    }

    public static boolean anyPlayerWon() { return anyPlayerWon; }

    public static boolean playerWon() {
        return playerWon;
    }

    public static String winnerText() {
        return winnerText;
    }
}
