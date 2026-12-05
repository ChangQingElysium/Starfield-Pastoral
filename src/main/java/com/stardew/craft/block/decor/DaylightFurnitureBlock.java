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

    public static final class CountryLamp extends PaintedStandingLampBlock {
        public CountryLamp() {
            super("stardewcraft:block/decor/penny/country_lamp/off_0",SoundType.WOOD,.6F,net.minecraft.world.phys.shapes.Shapes.or(
                    box(2,0,2,14,3,14),box(5.5,3,5.5,10.5,20,10.5),box(2,20,2,14,31.75,14)));
        }
    }

    public static final class JojaLamp extends PaintedStandingLampBlock {
        public JojaLamp() {
            super("stardewcraft:block/decor/joja_lamp/off_0", SoundType.METAL, .8F,
                    net.minecraft.world.phys.shapes.Shapes.or(
                            box(1, 0, 4, 15, 2, 12), box(4, 0, 1, 12, 2, 15),
                            box(2, 2, 5, 14, 4, 11), box(5, 2, 2, 11, 4, 14),
                            box(6, 4, 6, 10, 27, 10), box(5, 10, 5, 11, 12, 11),
                            box(4, 12, 5, 12, 23, 11), box(5, 12, 4, 11, 23, 12),
                            box(6.5, 14, 3, 9.5, 20, 4), box(1, 27, 4, 15, 38, 12),
                            box(4, 27, 1, 12, 38, 15), box(0, 28, 4, 16, 35, 12),
                            box(4, 28, 0, 12, 35, 16), box(3, 38, 4, 13, 39, 12),
                            box(4, 38, 3, 12, 39, 13)), 3);
        }
    }

    public static final class JunimoLamp extends PaintedStandingLampBlock {
        public JunimoLamp() {
            super("stardewcraft:block/decor/junimo_lamp/off_0", SoundType.WOOD, .8F,
                    net.minecraft.world.phys.shapes.Shapes.or(
                            box(2, 0, 2, 14, 8, 14), box(0, 3, 4, 16, 7, 12),
                            box(4, 8, 4, 12, 11, 12), box(4, 11, 5, 10, 16, 11),
                            box(2, 16, 5, 8, 23, 11), box(4, 23, 5, 10, 29, 11),
                            box(6, 29, 5, 12, 36, 11), box(3, 36, 4, 13, 38, 12),
                            box(0, 38, 4, 16, 41, 12), box(3, 38, 1, 13, 41, 15),
                            box(1, 41, 4, 15, 45, 12), box(3, 41, 2, 13, 45, 14),
                            box(4, 45, 5, 12, 48, 11), box(5, 45, 4, 11, 48, 12)), 3);
        }
    }

    public static final class WizardLamp extends PaintedStandingLampBlock {
        public WizardLamp() {
            super("stardewcraft:block/decor/wizard_lamp/off_0", SoundType.METAL, .8F,
                    net.minecraft.world.phys.shapes.Shapes.or(
                            box(1, 0, 4, 15, 3, 12), box(3, 0, 2, 13, 3, 14),
                            box(2, 3, 4, 14, 4, 12), box(4, 3, 3, 12, 4, 13),
                            box(4.5, 4, 4.5, 11.5, 7, 11.5), box(5, 7, 5, 11, 8, 11),
                            box(5.5, 8, 5.5, 10.5, 23, 10.5), box(5, 23, 5, 11, 27, 11),
                            box(3.5, 27, 4, 12.5, 29, 12), box(2.5, 29, 3, 13.5, 30, 13),
                            box(3.5, 30, 4, 12.5, 36, 12), box(2.5, 36, 3, 13.5, 37, 13),
                            box(3, 37, 3.5, 13, 40, 12.5), box(5, 40, 3.5, 11, 41, 12.5),
                            box(5.5, 41, 6, 10.5, 42, 10)), 3);
        }
    }

    public static final class RetroLamp extends PaintedStandingLampBlock {
        public RetroLamp() {
            super("stardewcraft:block/decor/retro_lamp/off_0", SoundType.COPPER, .8F,
                    net.minecraft.world.phys.shapes.Shapes.or(
                            box(3, 0, 3, 13, 2, 13), box(4, 0, 2, 12, 2, 14),
                            box(5, 2, 5, 11, 4, 11), box(6.5, 4, 6.5, 9.5, 22, 9.5),
                            box(5.5, 12, 5.5, 10.5, 14, 10.5), box(1, 22, 3, 15, 28, 13),
                            box(3, 22, 1, 13, 28, 15), box(3, 28, 5, 13, 30, 11),
                            box(5, 28, 3, 11, 30, 13)));
        }
    }

    public static final class OrnateLamp extends PaintedStandingLampBlock {
        public OrnateLamp() {
            super("stardewcraft:block/decor/penny/ornate_lamp/off_0",SoundType.COPPER,.6F,net.minecraft.world.phys.shapes.Shapes.or(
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

    protected boolean admitsDaylight(ServerLevel level, BlockPos pos) {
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
