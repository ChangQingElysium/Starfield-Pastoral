package com.stardew.craft.client.weapon.vfx;

import com.stardew.craft.StardewCraft;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;

/** Element ramps baked into the atlases by scripts/generate_weapon_vfx_atlases.py. */
public enum WeaponVfxElement {
    LAVA("lava", 0xFFF6D8, 0xFFD34A, 0xFF7A1A, 0xB3260F),
    STEEL("steel", 0xFFFFFF, 0xD6E6EE, 0x8FA6B4, 0x4E6070),
    BONE("bone", 0xFFFDF0, 0xEDE2C0, 0xC2AA78, 0x7D6748);

    public static final ResourceLocation NOISE = texture("noise");

    private final String id;
    private final int[] ramp;
    private final Map<WeaponVfxComponent, ResourceLocation> textures = new EnumMap<>(WeaponVfxComponent.class);

    WeaponVfxElement(String id, int... ramp) {
        this.id = id;
        this.ramp = ramp;
        for (WeaponVfxComponent component : WeaponVfxComponent.values()) {
            textures.put(component, texture(component.id() + "_" + id));
        }
    }

    public String id() { return id; }

    public ResourceLocation texture(WeaponVfxComponent component) {
        return textures.get(component);
    }

    /** RGB of ramp step 0 (core) to 3 (outer glow), for code-drawn accents. */
    public int ramp(int step) {
        return ramp[Math.max(0, Math.min(ramp.length - 1, step))];
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/effect/weapon_vfx/" + name + ".png");
    }
}
