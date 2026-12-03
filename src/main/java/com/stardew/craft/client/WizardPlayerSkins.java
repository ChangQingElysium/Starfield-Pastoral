package com.stardew.craft.client;

import com.stardew.craft.player.WizardSkinSelection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

public final class WizardPlayerSkins {
    private static final Map<UUID, String> selected = new HashMap<>();
    private static final Map<String, ResourceLocation> textures = new HashMap<>();
    private WizardPlayerSkins() {}

    public static void set(UUID id, String choice) {
        if (choice.isEmpty() || !WizardSkinSelection.OPTIONS.contains(choice)) selected.remove(id);
        else selected.put(id, choice);
    }
    public static void clear() { selected.clear(); }
    public static String selected(UUID id) { return selected.getOrDefault(id, ""); }

    public static PlayerSkin.Model model(String choice) {
        return switch (choice) {
            case "alex", "ari", "kai", "noor" -> PlayerSkin.Model.SLIM;
            default -> PlayerSkin.Model.WIDE;
        };
    }

    public static ResourceLocation texture(String choice) {
        return textures.computeIfAbsent(choice, name -> new ResourceLocation(
                "textures/entity/player/" + (model(name) == PlayerSkin.Model.SLIM ? "slim/" : "wide/") + name + ".png"));
    }

    public static PlayerSkin resolve(String choice, PlayerSkin account) {
        if (choice.isEmpty()) return account;
        return new PlayerSkin(texture(choice), null, account.capeTexture(), account.elytraTexture(), model(choice), account.secure());
    }
}
