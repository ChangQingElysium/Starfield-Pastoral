package com.stardew.craft.weather;

import java.util.Locale;

/** Canonicalizes datapack weather aliases to the internal Stardew weather names. */
public final class WeatherTypeNormalizer {
    private WeatherTypeNormalizer() {
    }

    public static boolean isRain(String type) {
        // Saved weather is already canonical and normalize returns canonical names unchanged.
        // The vanilla rain query asks this for every ticking chunk, so skip the lowercase copy.
        if (type != null) {
            switch (type) {
                case "Rain", "Storm", "GreenRain" -> { return true; }
                case "Sun", "Snow", "WindSpring", "WindFall", "Festival" -> { return false; }
                default -> { }
            }
        }
        return switch (normalize(type)) {
            case "Rain", "Storm", "GreenRain" -> true;
            default -> false;
        };
    }

    public static boolean matchesEventWeather(String expected, String current) {
        if ("raining".equals(expected)) return isRain(current);
        if ("not_raining".equals(expected)) return !isRain(current);
        return normalize(expected).equalsIgnoreCase(normalize(current));
    }

    public static String normalize(String weather) {
        if (weather == null) {
            return "";
        }
        return switch (weather.toLowerCase(Locale.ROOT)) {
            case "sunny", "sun" -> "Sun";
            case "rainy", "rain" -> "Rain";
            case "stormy", "storm", "lightning" -> "Storm";
            case "greenrain", "green_rain" -> "GreenRain";
            case "snowy", "snow" -> "Snow";
            case "windy", "wind", "windspring" -> "WindSpring";
            case "windfall" -> "WindFall";
            case "festival" -> "Festival";
            default -> weather;
        };
    }
}
