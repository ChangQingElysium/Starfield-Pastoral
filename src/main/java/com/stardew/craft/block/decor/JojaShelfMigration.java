package com.stardew.craft.block.decor;

import com.stardew.craft.block.decor.MapDecorStaticBlock;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

/** Old static shelves have no saved block-entity tag, on either side. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class JojaShelfMigration {
    private JojaShelfMigration() {}

    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            var section = chunk.getSection(i);
            if (!section.maybeHas(state -> (state.is(ModBlocks.SUPERMARKET_SHELF_1.get())||state.is(ModBlocks.SUPERMARKET_SHELF_2.get())))) continue;
            int baseY = chunk.getSectionYFromSectionIndex(i) * 16;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                var state = section.getBlockState(x, y, z);
                if (!(state.is(ModBlocks.SUPERMARKET_SHELF_1.get())||state.is(ModBlocks.SUPERMARKET_SHELF_2.get()))
                        || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) continue;
                var pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                // Only populate this chunk's entity map here. Neighbor occupancy is repaired by a scheduled server tick.
                chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE);
            }
        }
    }
}
