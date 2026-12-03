package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.festival.fair.FairStrengthGameService;
import com.stardew.craft.model.AnimatedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class FairStrengthTesterBlockEntity extends BlockEntity implements AnimatedModel {
    // StrengthGame animates eight frames at 80 ms before afterSwingAnimation stops the meter.
    public static final int SWING_TICKS = 13;
    private UUID operator;
    private long started;
    private int speed;
    private long swing = -1;
    private boolean hit;
    private boolean awarded;

    public FairStrengthTesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FAIR_STRENGTH_TESTER.get(), pos, state);
    }

    /** Authoring coordinates have +X towards the tread. The block renderer turns them for each facing. */
    public Vec3 worldPoint(double x, double y, double z) {
        Vec3 local = new Vec3(x / 16, y / 16, z / 16);
        Direction facing = getBlockState().getValue(MapDecorStaticBlock.FACING);
        return Vec3.atBottomCenterOf(worldPosition).add(local.yRot((float)Math.toRadians(-facing.toYRot())));
    }

    public boolean onTread(ServerPlayer player) {
        Vec3 centre = worldPoint(15.5, 3, -.5);
        Direction facing = getBlockState().getValue(MapDecorStaticBlock.FACING);
        Vec3 delta = player.position().subtract(centre).yRot((float)Math.toRadians(facing.toYRot()));
        return player.level() == level && Math.abs(delta.x) <= 8.5 / 16 && Math.abs(delta.z) <= 6.5 / 16
            && Math.abs(delta.y) < .09;
    }

    public UUID operator() { return operator; }
    public long started() { return started; }
    public long swingTick() { return swing; }
    public boolean aiming() { return operator != null && swing < 0; }

    public void start(ServerPlayer player) {
        if (operator != null) return;
        operator = player.getUUID();
        started = player.serverLevel().getGameTime();
        speed = 3 + player.getRandom().nextInt(2);
        swing = -1;
        hit = false;
        awarded = false;
        sync();
    }

    public boolean swing(ServerPlayer player, long attempt) {
        if (!aiming() || !player.getUUID().equals(operator) || attempt != started || !onTread(player)) return false;
        swing = player.serverLevel().getGameTime();
        sync();
        return true;
    }

    // The original reverses on overflow, so speed 4 holds at 100 for one extra frame.
    private int sample(long frame) {
        int half = 100 / speed + 1;
        int f = (int)Math.floorMod(frame, 2 * half);
        return f < half ? Math.min(100, f * speed) : Math.max(0, 100 - (f - half) * speed);
    }

    public double timingPower(double tick) {
        if (operator == null || speed < 3) return 0;
        double frame = Math.max(0, (tick - started) * 3);
        long whole = (long)frame;
        return sample(whole) + (sample(whole + 1) - sample(whole)) * (frame - whole);
    }

    public int score() { return swing < 0 ? 0 : (int)timingPower(swing + SWING_TICKS); }
    private int resultDelay() { return score() >= 99 ? 40 : 20; }
    public boolean showTiming(double tick) { return operator != null && (swing < 0 || tick < swing + SWING_TICKS); }

    public double sliderHeight(double tick) {
        if (operator == null || swing < 0) return 0;
        double age = tick - swing - SWING_TICKS;
        if (age <= 0) return 0;
        double peak = .32 * score();
        if (age < 8) return peak * (1 - Math.pow(1 - age / 8, 2));
        double drop = com.stardew.craft.port.PortJava.clamp((age - resultDelay()) / 10, 0, 1);
        return peak * (1 - drop * drop);
    }

    public static void tick(ServerLevel level, FairStrengthTesterBlockEntity machine) {
        if (machine.operator == null) return;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(machine.operator);
        if (player == null || !machine.onTread(player) || !FairStrengthGameService.canPlay(player)) {
            machine.clear();
            return;
        }
        if (machine.swing < 0) return;
        long age = level.getGameTime() - machine.swing - SWING_TICKS;
        if (age >= 0 && !machine.hit) {
            machine.hit = true;
            FairStrengthGameService.impact(level, machine);
        }
        if (age == 10 && machine.score() >= 99) {
            Vec3 bell = machine.worldPoint(-15, 39, 0);
            level.playSound(null, bell.x, bell.y, bell.z, com.stardew.craft.sound.ModSounds.GET_NEW_SPECIAL_ITEM.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.FIREWORK,
                    bell.x, bell.y, bell.z, 10, .12, .08, .12, .025);
        }
        if (age >= machine.resultDelay() && !machine.awarded) {
            machine.awarded = true;
            FairStrengthGameService.award(player, machine.score());
        }
        if (age >= machine.resultDelay() + 10) machine.clear();
    }

    private void clear() {
        operator = null;
        swing = -1;
        sync();
    }

    private void sync() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    // Sessions are transient. Chunk watchers receive the whole pose clock, disk saves do not revive abandoned games.
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Playing", operator != null);
        if (operator != null) {
            tag.putUUID("Operator", operator);
            tag.putLong("Started", started);
            tag.putLong("Swing", swing);
            tag.putInt("Speed", speed);
        }
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        operator = tag.getBoolean("Playing") ? tag.getUUID("Operator") : null;
        started = tag.getLong("Started");
        swing = operator == null ? -1 : tag.getLong("Swing");
        speed = tag.getInt("Speed");
    }

    @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        handleUpdateTag(packet.getTag());
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(4); }
}
