package com.stardew.craft.client.devtools.guiproof;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Screen factories, one id per image of {@code assets-src/gui/preview-gallery} (file name without the numeric
 * prefix). Ids that cannot be built client-side are listed as manual captures with the reason.
 */
@OnlyIn(Dist.CLIENT)
public final class GuiProofRegistry {
    public record Manual(String id, String screenClass, String reason) { }

    private static GuiProofRegistry instance;

    private final Map<String, GuiProofEntry> entries = new LinkedHashMap<>();
    private final Map<String, Manual> manual = new LinkedHashMap<>();

    public static synchronized GuiProofRegistry get() {
        if (instance == null) {
            GuiProofRegistry registry = new GuiProofRegistry();
            GuiProofItemGrabScreens.register(registry);
            GuiProofAnimalScreens.register(registry);
            GuiProofAdoptScreens.register(registry);
            GuiProofRedoScreens.register(registry);
            instance = registry;
        }
        return instance;
    }

    public GuiProofEntry add(String id, String screenClass, Supplier<Screen> factory) {
        if (entries.containsKey(id) || manual.containsKey(id)) throw new IllegalStateException("duplicate gui proof id " + id);
        GuiProofEntry entry = new GuiProofEntry(id, screenClass, factory);
        entries.put(id, entry);
        return entry;
    }

    public void manual(String id, String screenClass, String reason) {
        if (entries.containsKey(id) || manual.containsKey(id)) throw new IllegalStateException("duplicate gui proof id " + id);
        manual.put(id, new Manual(id, screenClass, reason));
    }

    public GuiProofEntry entry(String id) { return entries.get(id); }
    public List<GuiProofEntry> entries() { return Collections.unmodifiableList(new ArrayList<>(entries.values())); }
    public List<Manual> manualEntries() { return Collections.unmodifiableList(new ArrayList<>(manual.values())); }
}
