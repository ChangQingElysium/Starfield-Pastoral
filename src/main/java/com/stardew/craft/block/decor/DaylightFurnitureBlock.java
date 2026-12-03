package com.stardew.craft.block.decor;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

/** Furniture whose appearance and emitted light follow the valley clock and local rain. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public class DaylightFurnitureBlock extends DesertPrizeFurniture {
    public static final BooleanProperty DAYLIGHT = BooleanProperty.create("daylight");

    protected DaylightFurnitureBlock(Properties properties, String model, int height, Mount mount,
                                    double x, double y, double z, double maxX, double maxY, double maxZ) {
        super(properties,model,1,height,1,mount,x,y,z,maxX,maxY,maxZ);
        registerDefaultState(defaultBlockState().setValue(DAYLIGHT,true));
    }

    private static class StandingLamp extends DaylightFurnitureBlock {
        private final net.minecraft.world.phys.shapes.VoxelShape shape;

        StandingLamp(String model, SoundType material, double height, net.minecraft.world.phys.shapes.VoxelShape shape) {
            super(Properties.of().noOcclusion().strength(.6F).sound(material)
                            .lightLevel(state -> !state.getValue(DAYLIGHT) && state.getValue(CELL)==1 ? 13 : 0),
                    "stardewcraft:block/decor/penny/"+model+"/off_0",2,Mount.FLOOR,2,0,2,14,height,14);
            this.shape=shape;
        }

        @Override protected net.minecraft.world.phys.shapes.VoxelShape canonicalShape() { return shape; }
    }

    public static final class CountryLamp extends StandingLamp {
        public CountryLamp() {
            super("country_lamp",SoundType.WOOD,31.75,net.minecraft.world.phys.shapes.Shapes.or(
                    box(2,0,2,14,3,14),box(5.5,3,5.5,10.5,20,10.5),box(2,20,2,14,31.75,14)));
        }
    }

    public static final class OrnateLamp extends StandingLamp {
        public OrnateLamp() {
            super("ornate_lamp",SoundType.COPPER,29,net.minecraft.world.phys.shapes.Shapes.or(
                    box(2,0,2,14,3,14),box(5,3,5,11,18,11),box(2,18,2,14,29,14)));
        }
    }

    public static final class CandleLamp extends StandingLamp {
        public CandleLamp() {
            super("candle_lamp",SoundType.COPPER,30.3,net.minecraft.world.phys.shapes.Shapes.or(
                    box(2,0,2,14,3,14),box(6,3,6,10,14,10),box(2,14,6.5,14,16,9.5),
                    box(2,16,6.5,4,28,9.5),box(12,16,6.5,14,28,9.5),box(4,27,6.5,12,30.3,9.5),
                    box(5,17,5,11,26,11)));
        }
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DAYLIGHT);
    }

    private static boolean admitsDaylight(ServerLevel level, BlockPos pos) {
        var clock = StardewTimeManager.get();
        int dusk = IslandClimate.contains(level.dimension(),pos) ? 19 : switch (clock.getCurrentSeason()) {
            case 2 -> 18;
            case 3 -> 16;
            default -> 19;
        };
        return clock.getCurrentTime() < dusk*60 && !WeatherManager.isRaining(level,pos);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        if (state!=null && context.getLevel() instanceof ServerLevel level)
            return state.setValue(DAYLIGHT,admitsDaylight(level,context.getClickedPos()));
        return state;
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state,level,pos,oldState,moved);
        if (level instanceof ServerLevel && state.getValue(PART)==Part.MAIN && !oldState.is(this))
            level.scheduleTick(pos,this,1);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART)!=Part.MAIN) return;
        boolean bright = admitsDaylight(level,pos);
        for (var cell : placementPositions(pos,state.getValue(FACING))) {
            var part = level.getBlockState(cell);
            if (part.is(this) && part.getValue(DAYLIGHT)!=bright && pos.equals(findMainPos(level,cell,part)))
                level.setBlock(cell,part.setValue(DAYLIGHT,bright),Block.UPDATE_CLIENTS);
        }
        level.scheduleTick(pos,this,40);
    }

    // Old red-curtain windows predate scheduled updates. Only sections with window roots need a scan.
    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        level.getServer().tell(new TickTask(level.getServer().getTickCount()+1,() -> {
            if (level.getChunkSource().getChunkNow(chunk.getPos().x,chunk.getPos().z)!=chunk) return;
            var sections = chunk.getSections();
            for (int index=0;index<sections.length;index++) {
                var section = sections[index];
                if (!section.maybeHas(state -> state.getBlock() instanceof DaylightFurnitureBlock && state.getValue(PART)==Part.MAIN)) continue;
                for (int y=0;y<16;y++) for (int z=0;z<16;z++) for (int x=0;x<16;x++) {
                    var state = section.getBlockState(x,y,z);
                    if (state.getBlock() instanceof DaylightFurnitureBlock furniture && state.getValue(PART)==Part.MAIN) {
                        var pos = new BlockPos(chunk.getPos().getMinBlockX()+x,chunk.getMinBuildHeight()+16*index+y,chunk.getPos().getMinBlockZ()+z);
                        level.scheduleTick(pos,furniture,1);
                    }
                }
            }
        }));
    }
}
