package com.stardew.craft.communitycenter.cutscene;

import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock;
import com.stardew.craft.communitycenter.block.JunimoNoteBlock;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** CommunityCenter.setViewportToNextJunimoNoteTarget. Each visitor finishes their own menu first. */
final class JunimoNoteReveal {
    private static final int FADE = 7, HOLD = 40;
    private static final ArrayDeque<CutscenePayload> pending = new ArrayDeque<>();
    private static int frame = -1;
    private static boolean returning;
    private static boolean ownsCamera;
    private static BlockPos origin;

    private JunimoNoteReveal() {}

    static void queue(CutscenePayload note) {
        BlockPos room = note.centerPos().subtract(CCAreaRegistry.getArea(note.areaId()).noteOffset());
        if (!room.equals(origin)) reset();
        origin = room;
        if (!pending.contains(note)) pending.addLast(note);
    }

    static boolean playing() { return frame >= 0; }
    static boolean detached() { return ownsCamera; }

    static void reset() {
        interrupt();
        pending.clear();
        origin = null;
    }

    static void interrupt() {
        if (ownsCamera) EventCameraController.release();
        ownsCamera = false;
        returning = false;
        frame = -1;
    }

    static void tick(boolean busy) {
        if (origin == null) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.level.dimension().equals(ModDimensions.STARDEW_VALLEY)
                || !mc.player.isAlive()) {
            reset();
            return;
        }
        BlockPos local = mc.player.blockPosition().subtract(origin);
        if (local.getX() < 0 || local.getX() >= 70 || local.getZ() < 0 || local.getZ() >= 30
                || Math.abs(local.getY()) > 12) {
            reset();
            return;
        }
        if (busy || mc.screen != null || mc.isPaused()) return;
        if (!playing() && (pending.isEmpty() || EventCameraController.isActive())) return;
        ++frame;
        // Cut through black between rooms. A straight pan would travel through solid walls.
        if (frame == FADE) {
            while (!pending.isEmpty()) {
                var next = pending.removeFirst();
                if (show(mc, next)) return;
            }
            if (ownsCamera) EventCameraController.release();
            ownsCamera = false;
            returning = true;
        }
        if (returning && frame >= FADE * 2) {
            returning = false;
            frame = -1;
            if (pending.isEmpty()) origin = null;
        } else if (frame >= FADE + HOLD) frame = 0;
    }

    private static boolean show(Minecraft mc, CutscenePayload note) {
        var level = mc.level;
        var pos = note.centerPos();
        var state = level.getBlockState(pos);
        boolean board = state.getBlock() instanceof CommunityBulletinBoardBlock;
        if (board) {
            if (state.getValue(CommunityBulletinBoardBlock.PHASE) != CommunityBulletinBoardBlock.Phase.TASK) return false;
            pos = CommunityBulletinBoardBlock.rootOf(pos, state);
        } else if (!(state.getBlock() instanceof JunimoNoteBlock)) return false;
        Direction front = board ? state.getValue(CommunityBulletinBoardBlock.FACING) : Direction.SOUTH;
        Vec3 target = Vec3.atBottomCenterOf(pos).add(0, board ? 1.4 : .18, 0);
        // The pantry's south wall starts three blocks from the scroll. The vault's
        // starts only two blocks away, with a hanging lantern just east of the scroll.
        Vec3 offset = board ? new Vec3(front.getStepX() * 3.7, .42, front.getStepZ() * 3.7)
                : switch (note.areaId()) {
                    case 0 -> new Vec3(1.35, 2.05, 2.0);
                    case 4 -> new Vec3(-2.55, 2.05, 1.0);
                    default -> new Vec3(0, 2.05, 2.9);
                };
        float yaw = (float)Math.toDegrees(Math.atan2(offset.x, -offset.z));
        float pitch = (float)Math.toDegrees(Math.atan2(offset.y, offset.horizontalDistance()));
        Vec3 start = target.add(offset);
        Vec3 finish = target.add(offset.scale(.82));
        EventCameraController.setPosition(start.x, start.y, start.z, yaw, pitch);
        EventCameraController.moveTo(finish.x, finish.y, finish.z, yaw, pitch, HOLD);
        ownsCamera = true;
        level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                ModSounds.REWARD.get(), SoundSource.NEUTRAL, 1, 1, false);
        for (int i = 0; i < 4; i++) {
            double across = i % 2 == 0 ? -.32 : .32;
            double along = i < 2 ? -.27 : .27;
            // Board paper is vertical. Keep all four sparks in front of its face.
            double x = board ? across * front.getStepZ() : across;
            double y = board ? along - .32 : .12;
            double z = board ? across * front.getStepX() : along;
            level.addParticle(ParticleTypes.END_ROD, true, target.x + x, target.y + y, target.z + z,
                    x * .035, .025, z * .035);
        }
        return true;
    }

    static void render(GuiGraphics graphics) {
        int opacity = 255 * Math.max(0, FADE - Math.abs(frame - FADE)) / FADE;
        if (opacity != 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), opacity << 24);
    }
}
