package com.stardew.craft.port;

import net.minecraft.client.renderer.RenderStateShard;

/** PORT(1.20.1): NeoForge 1.21 widens these RenderStateShard constants; Forge 1.20.1 keeps them protected. */
public final class PortRenderShards extends RenderStateShard {
    public static final TransparencyStateShard TRANSLUCENT_TRANSPARENCY = RenderStateShard.TRANSLUCENT_TRANSPARENCY;
    public static final CullStateShard NO_CULL = RenderStateShard.NO_CULL;
    public static final WriteMaskStateShard COLOR_WRITE = RenderStateShard.COLOR_WRITE;
    public static final DepthTestStateShard LEQUAL_DEPTH_TEST = RenderStateShard.LEQUAL_DEPTH_TEST;
    public static final DepthTestStateShard NO_DEPTH_TEST = RenderStateShard.NO_DEPTH_TEST;

    private PortRenderShards() {
        super("stardewcraft_port_render_shards", () -> {}, () -> {});
    }
}
