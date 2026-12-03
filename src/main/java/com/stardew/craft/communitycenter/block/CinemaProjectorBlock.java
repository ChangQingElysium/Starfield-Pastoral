package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.communitycenter.CinemaAuditorium;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaProjectorBlock extends MapDecorStaticBlock implements EntityBlock {
    public CinemaProjectorBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/cinema/projector", 3, 0, 0, 15.5, 10, 15);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Reel(pos, state);
    }

    public static final class Reel extends BlockEntity {
        public Reel(BlockPos pos, BlockState state) {
            super(ModBlockEntities.CINEMA_PROJECTOR_REEL.get(), pos, state);
        }
    }

    // Projectors placed by older auditorium templates had no block entity in their chunk.
    @SubscribeEvent
    public static void loadExistingProjectors(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (var venue : CinemaAdmission.values()) {
            var pos = CinemaAuditorium.projector(venue);
            if (chunk.getPos().toLong() == ChunkPos.asLong(pos) && chunk.getBlockState(pos).getBlock() instanceof CinemaProjectorBlock
                    && chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) == null) {
                chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE);
                chunk.setUnsaved(true);
            }
        }
    }
}
