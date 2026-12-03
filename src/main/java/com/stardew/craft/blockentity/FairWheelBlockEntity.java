package com.stardew.craft.blockentity;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** WheelSpinGame advances the arrow at 60 Hz. All viewers interpolate the same server-generated run. */
public final class FairWheelBlockEntity extends BlockEntity {
    private static final double DECEL = Math.PI / 5000;
    private static final double TURN = 2 * Math.PI;
    private static final int UNITS = 100_000;
    private long starts;
    private int[] angles = {};
    private int luckFrame = -1;

    public FairWheelBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.FAIR_WHEEL.get(), pos, state); }

    public boolean busy() { return level != null && angles.length > 0 && level.getGameTime() < ends(); }
    public long ends() { return starts + (angles.length + 2) / 3; }

    public boolean spin(ServerPlayer player, boolean green) {
        var rng = player.getRandom();
        double velocity = Math.PI / 16 + rng.nextInt(15) * Math.PI / 256;
        if (rng.nextBoolean()) velocity += Math.PI / 64;
        int luck = com.stardew.craft.player.PlayerStardewDataAPI.getLuckLevel(player);
        var frames = new IntArrayList();
        luckFrame = -1;
        double rotation = 0;
        frames.add(0);
        while (velocity > 0) {
            double before = velocity;
            velocity -= DECEL;
            double angle = rotation % TURN;
            if (velocity <= Math.PI / 80 && before > Math.PI / 80) {
                if (angle > Math.PI / 2 && angle <= 4.319689898685965 && rng.nextDouble() < luck / 15.0) {
                    if (green) velocity = Math.PI / 48;
                } else if (!green && (angle + Math.PI) % TURN <= 4.319689898685965 && rng.nextDouble() < luck / 20.0) {
                    velocity = Math.PI / 48;
                }
            }
            if (velocity > before) luckFrame = frames.size();
            rotation += Math.max(0, velocity);
            frames.add((int)Math.round(rotation * UNITS));
        }
        angles = frames.toIntArray();
        starts = player.serverLevel().getGameTime() + 20;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        double end = rotation % TURN;
        return green == !(end > Math.PI / 2 && end <= 1.5 * Math.PI);
    }

    public float angle(double tick) {
        if (angles.length == 0) return 0;
        double frame = com.stardew.craft.port.PortJava.clamp((tick - starts) * 3, 0, angles.length - 1);
        int i = (int)frame;
        int next = Math.min(i + 1, angles.length - 1);
        return (float)((angles[i] + (angles[next] - angles[i]) * (frame - i)) / UNITS);
    }

    public void tickSound(net.minecraft.server.level.ServerLevel world) {
        long tick = world.getGameTime();
        if (angles.length == 0 || tick < starts || tick > ends()) return;
        var at = getBlockPos();
        if (tick == starts) {
            world.playSound(null, at, com.stardew.craft.sound.ModSounds.COWBOY_MONSTERHIT.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
            return;
        }
        int frame = (int)((tick - starts) * 3);
        if (luckFrame > frame - 3 && luckFrame <= frame) {
            world.playSound(null, at, com.stardew.craft.sound.ModSounds.DWOP.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
        }
        if ((int)(angle(tick - 1) / (Math.PI / 2)) != (int)(angle(tick) / (Math.PI / 2))) {
            world.playSound(null, at, com.stardew.craft.sound.ModSounds.COWBOY_GUNSHOT.get(), net.minecraft.sounds.SoundSource.BLOCKS, .65f, 1);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        tag.putLong("Starts", starts);
        tag.putInt("LuckFrame", luckFrame);
        tag.putIntArray("Angles", angles);
    }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        starts = tag.getLong("Starts");
        luckFrame = tag.contains("LuckFrame") ? tag.getInt("LuckFrame") : -1;
        angles = tag.getIntArray("Angles");
    }
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup(); return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
