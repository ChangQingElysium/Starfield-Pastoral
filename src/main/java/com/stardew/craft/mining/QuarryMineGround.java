package com.stardew.craft.mining;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.quarry.QuarryBridge;
import com.stardew.craft.core.ModDimensions;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Fixed 77377 Back layer. The valley cave never has an ordinary mine room address. */
public final class QuarryMineGround {
    private static final List<String> ROWS = load();
    private QuarryMineGround() {}

    private static List<String> load() {
        String path = "/data/stardewcraft/mine_layouts/quarry_77377.txt";
        try (var stream = Objects.requireNonNull(QuarryMineGround.class.getResourceAsStream(path), path)) {
            var lines = new String(stream.readAllBytes(), StandardCharsets.US_ASCII).lines().toList();
            if (lines.size() != 105 || lines.stream().anyMatch(row -> row.length() != 80))
                throw new IllegalStateException("Invalid 77377 footprint");
            return lines;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // Ground lies one block below the walking plane. # outside, d loose, w wood, p paved stone, . rock, u untyped.
    private static char tile(BlockPos pos) {
        int x = pos.getX() - 125, z = pos.getZ() + 253;
        if (pos.getY() != 70 || x < 0 || x >= 80 || z < 0 || z >= ROWS.size()) return '#';
        return ROWS.get(z).charAt(x);
    }

    // Same local tiles as the permanent cave. Index is the registered SURFACE state.
    private static final int[] BACK={138,139,140,149,150,151,152,153,154,155,166,167,168,169,170,171,172,
            182,184,185,186,198,199,200,201,202,203,217,218,219,233,234,235};

    static boolean quarrySurface(BlockState state) {
        return state.is(ModBlocks.MINE_QUARRY_FLOOR.get()) || state.is(ModBlocks.MINE_QUARRY_LOOSE_SOIL.get());
    }

    static BlockState roomState(BlockState state,com.stardew.craft.block.mine.MineBuildingTheme theme,
                                OrdinaryMineLayout layout,BlockPos origin,BlockPos pos) {
        if (state.isAir()) return state;
        if (state.is(ModBlocks.FROST_WALL_ICE.get()) || state.is(ModBlocks.LAVA_MINE_VINES.get())
                || state.is(ModBlocks.MINE_VINES.get())) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        if (state.is(ModBlocks.MINE_LAMP.get()))
            return state.setValue(com.stardew.craft.block.mine.MineLampBlock.THEME,com.stardew.craft.block.mine.MineLampBlock.Theme.EARTH);
        int rank=theme.rank(state);
        if (rank==0) return ModBlocks.MINE_QUARRY_WALL.get().defaultBlockState();
        if (rank>0) {
            var cell=layout.cell(pos.getX()-origin.getX()-layout.tileX,pos.getZ()-origin.getZ()-layout.tileZ);
            if (rank==2 || cell!=null && cell.diggable())
                return ModBlocks.MINE_QUARRY_LOOSE_SOIL.get().withPropertiesOf(state);
            int surface=cell==null ? 0 : Math.max(0,java.util.Arrays.binarySearch(BACK,cell.back()));
            return ModBlocks.MINE_QUARRY_FLOOR.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.mine.QuarryFloorBlock.SURFACE,surface);
        }
        if (state.hasProperty(com.stardew.craft.block.mine.MineExitBlock.THEME))
            return state.setValue(com.stardew.craft.block.mine.MineExitBlock.THEME,com.stardew.craft.block.mine.MineLadderBlock.Theme.EARTH);
        if (state.hasProperty(com.stardew.craft.block.mine.MineBuildingTheme.PROPERTY))
            return state.setValue(com.stardew.craft.block.mine.MineBuildingTheme.PROPERTY,
                    com.stardew.craft.block.mine.MineBuildingTheme.EARTH);
        return state;
    }

    // The flat source projects the top of a wall several cells north of its foot.
    // Only inset complete motifs into a solid south face. Never narrow the passage.
    static void relief(net.minecraft.server.level.ServerLevel level,MineFloorAddress room,OrdinaryMineLayout layout) {
        var wall=ModBlocks.MINE_QUARRY_WALL.get();
        for (var cell:layout.cells) {
            if (cell.buildings()!=8 && cell.buildings()!=130) continue;
            boolean web=cell.buildings()==130;
            int width=web?2:1, height=web?3:4;
            boolean complete=true;
            for (int x=0;x<width;x++) for (int z=0;z<height;z++) {
                var part=layout.cell(cell.x()+x,cell.z()+z);
                if (part==null || part.buildings()!=cell.buildings()+x+16*z) complete=false;
            }
            if (!complete) continue;
            for (int offset=height-1;offset<=height+1;offset++) {
                var base=layout.position(room,cell.x(),cell.z()+offset).above(web?1:0);
                boolean fits=true;
                for (int x=0;x<width;x++) for (int y=0;y<height;y++) {
                    var pos=base.offset(x,y,0);
                    if (!level.getBlockState(pos).is(wall) || !level.isEmptyBlock(pos.south())) fits=false;
                }
                if (!fits) continue;
                for (int x=0;x<width;x++) for (int y=0;y<height;y++) {
                    var state=ModBlocks.MINE_QUARRY_RELIEF.get().defaultBlockState()
                            .setValue(com.stardew.craft.block.mine.QuarryReliefBlock.FACING,net.minecraft.core.Direction.SOUTH)
                            .setValue(com.stardew.craft.block.mine.QuarryReliefBlock.SECTION,web?2*y+x:6+y);
                    level.setBlock(base.offset(x,y,0),state,2);
                }
                break;
            }
        }
    }

    static boolean stoneTile(BlockPos floor) {
        char type=tile(floor);
        return type=='.' || type=='p';
    }

    static void resetSoil(net.minecraft.server.level.ServerLevel level) {
        var soil = ModBlocks.MINE_QUARRY_LOOSE_SOIL.get();
        for (int z=0;z<ROWS.size();z++) {
            String row = ROWS.get(z);
            for (int x=row.indexOf('d');x>=0;x=row.indexOf('d',x+1)) {
                var pos = new BlockPos(125+x,70,-253+z);
                var state = level.getBlockState(pos);
                if (state.is(soil) && state!=soil.defaultBlockState()) level.setBlockAndUpdate(pos,soil.defaultBlockState());
            }
        }
    }

    public static boolean inside(Level level, BlockPos feet) {
        if (feet.getY()<71 || feet.getY()>76 || !QuarryMine.valley(level)) return false;
        var floor = new BlockPos(feet.getX(),70,feet.getZ());
        if (tile(floor)=='#') return false;
        // Do not change the soundtrack above the cave or in an unmigrated save.
        var state = level.getBlockState(floor);
        return state.is(ModBlocks.MINE_QUARRY_FLOOR.get()) || state.is(ModBlocks.MINE_QUARRY_LOOSE_SOIL.get())
                || state.is(ModBlocks.MINE_PLANKS.get());
    }

    public static boolean contains(Level level, BlockPos pos) {
        return level.dimension().equals(ModDimensions.STARDEW_VALLEY) && tile(pos) != '#';
    }

    public static boolean isLoose(Level level, BlockPos pos) {
        return level.dimension().equals(ModDimensions.STARDEW_VALLEY) && tile(pos) == 'd'
                && level.getBlockState(pos).is(ModBlocks.MINE_QUARRY_LOOSE_SOIL.get());
    }

    private static boolean matches(Level level, BlockPos pos, BlockState state) {
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)) return false;
        return switch (tile(pos)) {
            case 'd' -> state.is(ModBlocks.MINE_QUARRY_LOOSE_SOIL.get());
            case '.', 'u' -> state.is(ModBlocks.MINE_QUARRY_FLOOR.get());
            default -> false;
        };
    }

    public static boolean canSwing(Level level, BlockPos pos, BlockState state, @Nullable Player player) {
        return matches(level, pos, state) && level.isEmptyBlock(pos.above())
                && (!(player instanceof ServerPlayer farmer) || QuarryBridge.open(farmer));
    }
}
