package com.stardew.craft.client;

import com.stardew.craft.player.WizardSkinSelection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.resources.PlayerSkin;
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

    public static PlayerSkin resolve(String choice, PlayerSkin account) {
        if (choice.isEmpty()) return account;
        var model = switch (choice) {
            case "alex", "ari", "kai", "noor" -> PlayerSkin.Model.SLIM;
            default -> PlayerSkin.Model.WIDE;
        };
        var texture = textures.computeIfAbsent(choice, name -> ResourceLocation.withDefaultNamespace(
                "textures/entity/player/" + (model == PlayerSkin.Model.SLIM ? "slim/" : "wide/") + name + ".png"));
        return new PlayerSkin(texture, null, account.capeTexture(), account.elytraTexture(), model, account.secure());
    }
}
