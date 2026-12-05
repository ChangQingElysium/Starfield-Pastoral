package com.stardew.craft.client.sound;

import net.minecraft.world.level.block.Block;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** A placed hearth owns a positional loop only while a client can hear it. */
public final class FireplaceSound extends AbstractTickableSoundInstance {
    private static final WeakHashMap<BlockPos, WeakReference<FireplaceSound>> audible = new WeakHashMap<>();
    private final ClientLevel level;
    private final BlockPos hearth;
    private final Block sourceBlock;

    private FireplaceSound(ClientLevel level, BlockPos pos) {
        super(ModSounds.CRACKLING_FIRE.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.level = level;
        this.hearth = pos.immutable();
        this.sourceBlock = level.getBlockState(pos).getBlock();
        x = pos.getX() + .5;
        y = pos.getY() + .5;
        z = pos.getZ() + .5;
        looping = true;
        volume = .65F;
    }

    public static void hear(BlockPos pos) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !pos.closerToCenterThan(mc.player.position(), 16)) return;
        var ref = audible.get(pos);
        var loop = ref == null ? null : ref.get();
        if (loop != null && loop.level == mc.level && mc.getSoundManager().isActive(loop)) return;
        var next = new FireplaceSound(mc.level, pos);
        audible.remove(pos);
        audible.put(next.hearth, new WeakReference<>(next));
        mc.getSoundManager().play(next);
    }

    @Override public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null || !hearth.closerToCenterThan(mc.player.position(), 16)
                || !level.hasChunkAt(hearth)) {
            stop();
            return;
        }
        var state = level.getBlockState(hearth);
        if (!state.is(sourceBlock) || state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.PART)
                != com.stardew.craft.block.decor.MapDecorStaticBlock.Part.MAIN || state.getLightEmission(level, hearth) == 0)
            stop();
    }
}
