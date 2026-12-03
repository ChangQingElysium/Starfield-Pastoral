package com.stardew.craft.client.devtools.guiproof;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLLoader;
import org.slf4j.Logger;

/**
 * Dev-only GUI screenshot tool ({@code /sdvgui}). It exists only in a development environment: never in a production
 * (installed) game, whatever system properties are set. {@code -Dstardewcraft.guiproof=false} also turns it off in dev.
 */
public final class GuiProof {
    public static final Logger LOG = LogUtils.getLogger();

    private GuiProof() { }

    public static boolean enabled() {
        if (FMLLoader.isProduction()) return false;
        return !"false".equalsIgnoreCase(System.getProperty("stardewcraft.guiproof"));
    }
}
