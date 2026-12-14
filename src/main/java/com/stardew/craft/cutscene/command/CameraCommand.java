package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import net.minecraft.client.Minecraft;

/**
 * camera: sets or moves the cutscene camera.
 * JSON: { "cmd": "camera", "x": 0, "y": 3, "z": -5, "yaw": 0, "pitch": 30, "relative": true }
 * Optional "ticks" for smooth lerp: { "cmd": "camera", "x": 10, "y": 3, "z": 0, "ticks": 40 }
 */
public class CameraCommand implements EventCommand {

    private final double x, y, z;
    private final float yaw, pitch;
    private final boolean relative;
    private final int ticks;
    private final String anchor;
    private final String targetAnchor;
    private final boolean background;

    private int ticksElapsed;
    private boolean done;
    /** Absolute shot whose chunks must be loaded and built before playback continues. */
    private net.minecraft.world.phys.Vec3 shot;
    private int shotWait, builtWait;
    private long heldFade = -1;
    private static final int SHOT_WAIT_LIMIT = 160;

    public CameraCommand(double x, double y, double z, float yaw, float pitch, boolean relative, int ticks) {
        this(x, y, z, yaw, pitch, relative, ticks, null);
    }

    public CameraCommand(double x, double y, double z, float yaw, float pitch,
                          boolean relative, int ticks, String anchor) {
        this(x, y, z, yaw, pitch, relative, ticks, anchor, null);
    }

    public CameraCommand(double x, double y, double z, float yaw, float pitch,
                          boolean relative, int ticks, String anchor, String targetAnchor) {
        this(x, y, z, yaw, pitch, relative, ticks, anchor, targetAnchor, false);
    }

    public CameraCommand(double x, double y, double z, float yaw, float pitch,
                         boolean relative, int ticks, String anchor, String targetAnchor, boolean background) {
        this.background = background;
        this.targetAnchor = targetAnchor;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.relative = relative;
        this.ticks = ticks;
        this.anchor = anchor;
    }

    @SuppressWarnings("null")
    @Override
    public void start(EventPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        double px, py, pz;
        float eyeHeight = mc.player != null ? mc.player.getEyeHeight() : 1.62f;

        if (relative && mc.player != null) {
            px = mc.player.getX() + x;
            py = mc.player.getY() + eyeHeight + y;
            pz = mc.player.getZ() + z;
        } else {
            px = x + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetX(anchor);
            // Add eye height to absolute Y coordinate so that using F3 coordinates
            // perfectly matches the player's perspective at that location.
            py = y + eyeHeight + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetY(anchor);
            pz = z + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetZ(anchor);
        }

        float yaw = this.yaw, pitch = this.pitch;
        var focus = CutsceneAnchorRegistry.get(targetAnchor);
        if (focus != null) {
            // A targeted camera anchor specifies the actual lens position, including clearance.
            if (anchor != null && !relative) py -= eyeHeight;
            var look = focus.subtract(px,py,pz);
            yaw = CutsceneAnchorRegistry.yawTo(targetAnchor, px, pz, yaw);
            pitch = (float)-Math.toDegrees(Math.atan2(look.y,look.horizontalDistance()));
        }
        shot = null;
        shotWait = builtWait = 0;
        heldFade = -1;
        // Island-origin shots resolve on the server from the event's island copy (zero on the authored island).
        if (!relative && (anchor == null || "ginger_island_origin".equals(anchor)) && targetAnchor == null
                && !withinView(mc, px, pz)) {
            shot = new net.minecraft.world.phys.Vec3(px, py, pz);
            // The client only keeps and builds chunks around the real (spectating) player. A shot
            // outside that range films missing terrain, so move the viewer there and wait for it.
            player.sendServerAction("scene_camera", x + "," + y + "," + z);
            if (!com.stardew.craft.cutscene.runtime.EventScreenFade.isActive()) {
                com.stardew.craft.cutscene.runtime.EventScreenFade.holdBlack();
                heldFade = com.stardew.craft.cutscene.runtime.EventScreenFade.sequence();
            }
        }
        if (ticks <= 0) {
            // Instant set
            EventCameraController.setPosition(px, py, pz, yaw, pitch);
            done = true;
        } else {
            // If camera not yet active, set starting position first
            if (!EventCameraController.isActive() && mc.player != null) {
                EventCameraController.setPosition(
                        mc.player.getX(),
                        mc.player.getY() + eyeHeight,
                        mc.player.getZ(),
                        mc.player.getYRot(),
                        mc.player.getXRot()
                );
            }
            EventCameraController.moveTo(px, py, pz, yaw, pitch, ticks);
            ticksElapsed = 0;
            done = background;
        }
    }

    @Override
    public void tick(EventPlayer player) {
        if (shot != null) {
            var mc = Minecraft.getInstance();
            ++shotWait;
            // The server refuses the move when it cannot return the viewer afterwards.
            boolean refused = shotWait >= 20 && !withinView(mc, shot.x, shot.z);
            if (shotReady(mc, shot.x, shot.y, shot.z) || refused || shotWait >= SHOT_WAIT_LIMIT) {
                if (!refused && shotWait >= SHOT_WAIT_LIMIT)
                    org.slf4j.LoggerFactory.getLogger(CameraCommand.class).warn("Cutscene camera shot at {} did not finish loading", shot);
                shot = null;
                if (heldFade >= 0) com.stardew.craft.cutscene.runtime.EventScreenFade.release(heldFade, 6);
                heldFade = -1;
            }
        }
        if (done) return;
        ticksElapsed++;
        if (ticksElapsed >= ticks) {
            done = true;
        }
    }

    @Override
    public boolean isComplete() { return done && shot == null; }

    /** Horizontal chunk distance the client is sure to keep and build around the real player. */
    private static boolean withinView(Minecraft mc, double x, double z) {
        if (mc.player == null) return true;
        int reach = Math.max(1, mc.options.getEffectiveRenderDistance() - 2);
        return Math.abs((net.minecraft.util.Mth.floor(x) >> 4) - mc.player.chunkPosition().x) <= reach
                && Math.abs((net.minecraft.util.Mth.floor(z) >> 4) - mc.player.chunkPosition().z) <= reach;
    }

    private boolean shotReady(Minecraft mc, double x, double y, double z) {
        if (mc.level == null || mc.player == null) return true;
        if (!withinView(mc, x, z)) { builtWait = 0; return false; }
        var cell = net.minecraft.core.BlockPos.containing(x, y, z);
        for (int cx = (cell.getX() - 12) >> 4; cx <= (cell.getX() + 12) >> 4; cx++)
            for (int cz = (cell.getZ() - 12) >> 4; cz <= (cell.getZ() + 12) >> 4; cz++)
                if (!mc.level.hasChunk(cx, cz)) return false;
        // An all-air section above open ground may never be meshed; give it a short build window.
        return mc.levelRenderer.isSectionCompiled(cell) || ++builtWait >= 30;
    }
}
