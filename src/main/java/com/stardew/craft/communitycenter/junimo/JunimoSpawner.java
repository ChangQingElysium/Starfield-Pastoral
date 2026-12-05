package com.stardew.craft.communitycenter.junimo;

import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.communitycenter.state.CommunityCenterProgress;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import net.minecraft.sounds.SoundEvent;

/** One resident per room, reused for the note, deliveries and the star. */
@SuppressWarnings("null")
public final class JunimoSpawner {

    private JunimoSpawner() {}

    /** 每个区域对应的 Junimo 颜色 (SDV Junimo.cs) */
    private static final int[] AREA_COLORS = {
        0x32CD32, // 0 Pantry      – LimeGreen
        0xFFA500, // 1 Crafts Room – Orange
        0x40E0D0, // 2 Fish Tank   – Turquoise
        0xD2B48C, // 3 Boiler Room – Tan
        0xFFD700, // 4 Vault       – Gold
        0xFFEBCD, // 5 Bulletin    – BlanchedAlmond
        0xA014DC, // 6 Joja        – Purple
    };

    // Junimo.cs temporary helpers draw independently of the resident's room colour.
    private static final int[] COMMON = {0x32CD32, 0xFFA500, 0x90EE90, 0xD2B48C,
            0xADFF2F, 0x7CFC00, 0x98FB98, 0x40E0D0};
    private static final int[] RARE = {0xFF0000, 0xDAA520, 0xFFFF00, 0x00FF00,
            0x00FFB4, 0x0064FF, 0x9370DB, 0xFA8072};

    public static int helperColor(net.minecraft.util.RandomSource random) {
        boolean rare = random.nextDouble() < .01;
        int color = (rare ? RARE : COMMON)[random.nextInt(8)];
        return rare && random.nextDouble() < .01 ? 0xFFFFFF : color;
    }

    /** The original cues reach the whole room. Preserve direction even beyond normal MC earshot. */
    public static void roomSound(ServerLevel level, BlockPos origin, BlockPos source, SoundEvent sound, float volume) {
        var room = hall(origin);
        long seed = level.random.nextLong();
        for (var player : level.players()) {
            if (!room.contains(player.position())) continue;
            var ear = player.getEyePosition();
            var delta = source.getCenter().subtract(ear);
            var at = ear.add(delta.scale(Math.min(1, 8 / Math.max(1, delta.length()))));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                    SoundSource.NEUTRAL, at.x, at.y, at.z, volume, 1, seed));
        }
    }

    /**
     * 根据 areaId 获取对应颜色。
     */
    public static int getColorForArea(int areaId) {
        if (areaId < 0 || areaId >= AREA_COLORS.length) return 0x32CD32;
        return AREA_COLORS[areaId];
    }

    /** The room resident reappears beside the donor, delivers the bundle and stays in the hall. */
    @Nullable
    public static JunimoEntity spawnBundleCarrier(ServerLevel level, BlockPos donorPos, int areaId, int bundleColorIndex) {
        return spawnBundleCarrier(level, donorPos, areaId, bundleColorIndex, null);
    }

    @Nullable
    public static JunimoEntity spawnBundleCarrier(ServerLevel level, BlockPos donorPos, int areaId, int bundleColorIndex, BlockPos ccOrigin) {
        BlockPos baseOrigin = ccOrigin != null ? ccOrigin : InteriorSubspaceManager.CC_ORIGIN;
        var resident = resident(level, baseOrigin, areaId);
        // bringBundleBackToHut ignores another delivery while the same actor is already carrying.
        if (resident != null && resident.getTags().contains("cc_carrier")) return resident;
        JunimoEntity junimo = beginDelivery(level, resident, areaId, donorPos, bundleColorIndex, null);
        if (junimo == null) return null;

        if (level.random.nextFloat() < .25f) speakLater(level, junimo, "thanks");

        // SDV: pathfind to Point(25, 10) = Junimo Hut entrance
        BlockPos hutPos = baseOrigin.offset(CCAreaRegistry.JUNIMO_HUT_ENTRANCE_OFFSET);
        junimo.setTarget(hutPos, WALK, () -> {
            // SDV: junimoReachedHutToReturnBundle → playSound("Ship"), holdingBundle = false
            roomSound(level, baseOrigin, junimo.blockPosition(), ModSounds.SHIP.get(), .8f);
            junimo.setHoldingType(JunimoEntity.HOLDING_NONE);
            junimo.removeTag("cc_carrier");
            idle(junimo, areaId);
            junimo.goalSelector.addGoal(1, new FleeFromPlayerGoal(junimo, 5, 1));
        });

        return junimo;
    }

    static void speakLater(ServerLevel level, JunimoEntity actor, String group) {
        var text = net.minecraft.network.chat.Component.translatable("stardewcraft.cc.carrier." + group
                + (level.random.nextBoolean() ? "1" : "2"));
        com.stardew.craft.time.StardewSimulationTaskScheduler.schedule(level, 60 + level.random.nextInt(60), () -> {
            if (!actor.isAlive() || !actor.getTags().contains("cc_carrier")
                    || group.equals("star") != actor.getTags().stream().anyMatch(t -> t.startsWith("cc_star_"))) return;
            PacketDistributor.sendToPlayersTrackingEntity(actor,
                    new com.stardew.craft.network.payload.NpcSpeechBubblePayload(actor.getId(), text, 42));
        });
    }

    private static boolean open(ServerLevel level, BlockPos cell) {
        if (level.getBlockState(cell.below()).getCollisionShape(level, cell.below()).isEmpty()) return false;
        var box = new AABB(cell.getX()+.2, cell.getY(), cell.getZ()+.2,
                cell.getX()+.8, cell.getY()+.8, cell.getZ()+.8);
        return level.noCollision(box) && level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                box, e -> !e.isInvisible()).isEmpty();
    }

    @Nullable
    private static BlockPos findOpenAdjacentPos(ServerLevel level, BlockPos center, int area, @Nullable BlockPos starOrigin) {
        var adjacent = new java.util.ArrayList<BlockPos>();
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var cell = center.relative(direction);
            if (open(level, cell)) adjacent.add(cell);
        }
        if (!adjacent.isEmpty()) return adjacent.get(level.random.nextInt(adjacent.size()));
        if (starOrigin != null) {
            // The bulletin note hangs over the corridor. Its return strip is smaller than the repair area.
            var bounds = CCAreaRegistry.getArea(area);
            var min = area == 5 ? starOrigin.offset(44, 1, 13) : bounds.boundsMinWorld(starOrigin);
            var max = area == 5 ? starOrigin.offset(49, 1, 14) : bounds.boundsMaxWorld(starOrigin);
            for (int i = 0; i < 20; i++) {
                var cell = new BlockPos(level.random.nextIntBetweenInclusive(min.getX(), max.getX()), center.getY(),
                        level.random.nextIntBetweenInclusive(min.getZ(), max.getZ()));
                if (open(level, cell)) return cell;
            }
        }
        // Wider MC furniture can occupy all four neighbours. Never materialize inside it.
        for (int radius = 2; radius <= 4; radius++) {
            for (var cell : BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius)))
                if (cell.distManhattan(center) == radius && open(level, cell)) return cell.immutable();
        }
        return null;
    }

    // ═══════════════════════════════════════════════════════════════════
    //  IDLE JUNIMOS — SDV CommunityCenter.resetSharedState() parity
    // ═══════════════════════════════════════════════════════════════════

    public static AABB hall(BlockPos origin) {
        return new AABB(origin).expandTowards(InteriorSubspaceManager.CC_WIDTH - 1,
                InteriorSubspaceManager.CC_HEIGHT - 1, InteriorSubspaceManager.CC_LENGTH - 1);
    }

    private static void idle(JunimoEntity junimo, int area) {
        junimo.finishDelivery();
        junimo.setNoTimeout(true);
        junimo.addTag("cc_temporary");
        junimo.addTag("cc_room_" + area);
        junimo.addTag("cc_idle_junimo");
        junimo.addTag("cc_idle_" + area);
    }

    static void befriend(JunimoEntity junimo, int area) {
        junimo.removeTag("cc_carrier");
        junimo.removeTag("cc_star_" + area);
        idle(junimo, area);
        junimo.goalSelector.addGoal(1, new FollowPlayerGoal(junimo, 5, 1));
    }

    // SDV walks one pixel per 60 Hz update with a bundle or star and three on the fetch leg.
    // On ordinary floor Mob.setSpeed supplies both forward input and acceleration.
    // Steady displacement = .98 * speed² / (1 - .91 * floor friction).
    static final double WALK = Math.sqrt((60.0 / (64 * 20)) * (1 - .91 * .6) / .98) / .28;
    static final double FETCH = Math.sqrt(3) * WALK;

    @Nullable
    static JunimoEntity resident(ServerLevel level, BlockPos origin, int area) {
        return level.getEntitiesOfClass(JunimoEntity.class, hall(origin),
                j -> j.isAlive() && j.getTags().contains("cc_room_" + area)).stream().findFirst().orElse(null);
    }

    @Nullable
    static JunimoEntity beginDelivery(ServerLevel level, @Nullable JunimoEntity resident, int area,
                                      BlockPos near, int bundleColor, @Nullable BlockPos starOrigin) {
        // An unfinished delivery continues from its current position when the room is repaired.
        if (resident != null && resident.isHolding()) return resident;
        BlockPos pos = findOpenAdjacentPos(level, near, area, starOrigin);
        if (pos == null) return null;
        var actor = resident != null ? resident : new JunimoEntity(ModEntities.JUNIMO.get(), level);
        actor.goalSelector.removeAllGoals(goal -> goal instanceof FleeFromPlayerGoal || goal instanceof FollowPlayerGoal);
        actor.getNavigation().stop();
        actor.removeTag("cc_idle_junimo");
        actor.removeTag("cc_idle_" + area);
        actor.addTag("cc_room_" + area);
        actor.addTag("cc_temporary");
        actor.addTag("cc_carrier");
        actor.setNoTimeout(true);
        actor.setJunimoColor(getColorForArea(area));
        actor.setHoldingType(JunimoEntity.HOLDING_BUNDLE);
        actor.setBundleColor(JunimoEntity.getColorFromBundleColorIndex(bundleColor));
        actor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (resident == null) actor.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        else actor.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        actor.appearForDelivery();
        if (resident == null && !level.addFreshEntity(actor)) return null;
        return actor;
    }

    /** Only unfinished rooms with an unlocked note have a resident on a fresh visit. */
    public static void spawnIdleJunimos(ServerLevel level, java.util.UUID owner, BlockPos origin) {
        removeIdleJunimos(level, origin);
        if (CommunityCenterSavedData.get().areAllAreasComplete(owner)) return;
        for (var entry : CCAreaRegistry.ALL_AREAS.entrySet()) {
            int area = entry.getKey();
            if (area >= 6 || !CommunityCenterProgress.shouldNoteAppearInArea(area, owner)) continue;
            if (resident(level, origin, area) != null) continue;
            BlockPos pos = findOpenAdjacentPos(level, entry.getValue().noteWorldPos(origin).south(2), area, null);
            if (pos == null) continue;
            var junimo = new JunimoEntity(ModEntities.JUNIMO.get(), level);
            junimo.setJunimoColor(getColorForArea(area));
            junimo.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            idle(junimo, area);
            junimo.goalSelector.addGoal(1, new FleeFromPlayerGoal(junimo, 5, 1));
            level.addFreshEntity(junimo);
        }
    }

    public static void removeIdleJunimos(ServerLevel level, BlockPos origin) {
        for (var actor : level.getEntitiesOfClass(JunimoEntity.class, hall(origin),
                j -> j.getTags().contains("cc_idle_junimo"))) actor.discard();
    }
}
