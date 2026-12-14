package com.stardew.craft.gingerisland;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Guests who speak through MessageSpeech at fixed stations during the gathering. */
public final class PiratePatron extends PirateGuest {
    private static final BlockPos GREEN = new BlockPos(252, 50, 1894);
    private static final BlockPos RED = GREEN.east();
    private static final BlockPos WELL_DRESSED = new BlockPos(259, 50, 1902);
    private static final BlockPos BLACKGULL = new BlockPos(256, 50, 1893);
    private static final BlockPos GRIM = new BlockPos(260, 51, 1890);
    private static final BlockPos STUPOR = new BlockPos(265, 51, 1891);
    private final String dialogue;

    public PiratePatron(EntityType<? extends PiratePatron> type, Level level, String dialogue) {
        super(type, level);
        this.dialogue = dialogue;
    }

    static void update(ServerLevel level, boolean party) {
        update(level, BlockPos.ZERO, party);
    }

    static void update(ServerLevel level, BlockPos offset, boolean party) {
        placeGuest(level, party, GREEN.offset(offset), ModEntities.PIRATE_GREEN.get());
        placeGuest(level, party, RED.offset(offset), ModEntities.PIRATE_RED.get());
        placeGuest(level, party, WELL_DRESSED.offset(offset), ModEntities.PIRATE_WELL_DRESSED.get());
        placeGuest(level, party, BLACKGULL.offset(offset), ModEntities.PIRATE_BLACKGULL.get());
        placeGuest(level, party, GRIM.offset(offset), ModEntities.PIRATE_GRIM.get());
        placeGuest(level, party, STUPOR.offset(offset), ModEntities.PIRATE_STUPOR.get());
    }

    private static void placeGuest(ServerLevel level, boolean party, BlockPos feet, EntityType<PiratePatron> type) {
        var ground = feet.below();
        populate(level, party && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP),
                type, Vec3.atBottomCenterOf(feet));
    }

    @Override protected void talk(ServerPlayer player) {
        if (PirateCoveParty.isPirateNight(player.serverLevel(), blockPosition())) ObjectDialogueService.show(player, dialogue);
    }
}
