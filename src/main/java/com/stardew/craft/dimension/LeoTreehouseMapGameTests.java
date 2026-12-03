package com.stardew.craft.dimension;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.LeoTreehouseTrail;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.InflaterInputStream;

@GameTestHolder("stardewcraft_ginger_east")
@PrefixGameTestTemplate(false)
public final class LeoTreehouseMapGameTests {
    private record Region(byte[] bytes, Map<Integer, CompoundTag> chunks) {
        BlockState block(GameTestHelper helper, BlockPos pos) throws IOException {
            int slot = ((pos.getX() >> 4) & 31) + 32 * ((pos.getZ() >> 4) & 31);
            var chunk = chunks.get(slot);
            if (chunk == null) {
                var header = ByteBuffer.wrap(bytes);
                int offset = (header.getInt(slot * 4) >>> 8) * 4096;
                try (var stream = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(bytes, offset+5, header.getInt(offset)-1)))) {
                    chunk = NbtIo.read(stream, NbtAccounter.unlimitedHeap());
                }
                chunks.put(slot, chunk);
            }
            for (var entry : chunk.getList("sections", 10)) {
                var section = (CompoundTag) entry;
                if (section.getByte("Y") != pos.getY() >> 4) continue;
                var states = section.getCompound("block_states");
                var palette = states.getList("palette", 10);
                int bits = Math.max(4, 32-Integer.numberOfLeadingZeros(palette.size()-1)), per = 64/bits;
                int index = (pos.getY() & 15)*256 + (pos.getZ() & 15)*16 + (pos.getX() & 15);
                var data = states.getLongArray("data");
                int selected = data.length == 0 ? 0 : (int)((data[index/per] >>> (index%per*bits)) & ((1L<<bits)-1));
                return NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK), palette.getCompound(selected));
            }
            throw new IOException("Missing treehouse section: " + pos);
        }
    }

    private static Region packagedRegion() throws Exception {
        try (var resource = LeoTreehouseMapGameTests.class.getResourceAsStream("/pregen/stardew_valley/region/r.0.3.mca")) {
            var bytes = java.util.Objects.requireNonNull(resource).readAllBytes();
            return new Region(StardewValleyPrebuiltRegionInstaller.initialIsland(bytes), new HashMap<>());
        }
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void flameGuidesClearTheTreesAndFinishAtTheVolcano(GameTestHelper helper) throws Exception {
        var map = packagedRegion();
        var fixture = helper.absolutePos(new BlockPos(3, 2, 3));
        for (var site : com.stardew.craft.gingerisland.IslandFlameGuide.Site.values()) {
            for (int i = 0; i < 160; i++) {
                var at = site.feet.lerp(site.end, i / 160.0);
                // Includes the sideways hover at takeoff and the width of the travel pose.
                var body = new net.minecraft.world.phys.AABB(at.x-.70, at.y+.94, at.z-.55,
                        at.x+.70, at.y+2.05, at.z+.55);
                for (var cell : BlockPos.betweenClosed(BlockPos.containing(body.minX,body.minY,body.minZ),
                        BlockPos.containing(body.maxX,body.maxY,body.maxZ))) {
                    for (var box : map.block(helper,cell).getCollisionShape(helper.getLevel(),fixture).toAabbs())
                        helper.assertTrue(!body.intersects(box.move(cell)), site+" flame intersects terrain at "+cell);
                }
            }
        }
        helper.assertTrue(map.block(helper,new BlockPos(174,63,1797)).is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE),
                "Missing authored volcano entrance behind the final guide");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void packagedSouthBeachWalksIntoNorthClearing(GameTestHelper helper) throws Exception {
        var map = packagedRegion();
        var path = new java.util.ArrayList<BlockPos>();
        // Walk up both half-steps, then east around the wooded rise into the north clearing.
        for (int z=1878; z>=1855; z--) path.add(new BlockPos(175,z>=1871?59:z>=1867?60:61,z));
        for (int x=176; x<=187; x++) path.add(new BlockPos(x,61,1855));
        for (int z=1854; z>=1833; z--) path.add(new BlockPos(187,61,z));
        var level = helper.getLevel();
        var fixture = helper.absolutePos(new BlockPos(3,2,3));
        var body = com.stardew.craft.gingerisland.GiantTurtleBounds.at(175.5,60,1873.5,0);
        for (var cell : BlockPos.betweenClosed(BlockPos.containing(body.minX,body.minY,body.minZ),
                BlockPos.containing(body.maxX,body.maxY,body.maxZ))) {
            for (var box : map.block(helper,cell).getCollisionShape(level,fixture).toAabbs()) {
                helper.assertTrue(!body.intersects(box.move(cell)), "Turtle intersects authored terrain at "+cell);
            }
        }
        double previousFeet = 60;
        for (var floor : path) {
            var shape = map.block(helper,floor).getCollisionShape(level,fixture);
            helper.assertTrue(!shape.isEmpty(),"Missing path surface at "+floor);
            double height = floor.getY()+shape.max(Direction.Axis.Y);
            helper.assertTrue(Math.abs(height-previousFeet)<=.6,"Too high to walk at "+floor);
            for (int dy=1;dy<=2;dy++)
                helper.assertTrue(map.block(helper,floor.above(dy)).getCollisionShape(level,fixture).isEmpty(),"Obstructed path at "+floor.above(dy));
            previousFeet = height;
        }
        helper.assertTrue(previousFeet==62,"Route did not reach the north clearing");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void shoreBoyCanRunAllTheWayToHut(GameTestHelper helper) throws Exception {
        var map=packagedRegion();
        var fixture = helper.absolutePos(new BlockPos(3,2,3));
        var shapes = new HashMap<BlockPos,net.minecraft.world.phys.shapes.VoxelShape>();
        for (int step=0; step<=Math.ceil(LeoTreehouseTrail.LENGTH*16); step++) {
            var feet=LeoTreehouseTrail.at(step/16.0);
            var body=new net.minecraft.world.phys.AABB(feet.x-.25,feet.y+.001,feet.z-.25,
                    feet.x+.25,feet.y+1.55,feet.z+.25);
            var ground=body.move(0,-.55,0);
            boolean supported=false;
            for (var cell : BlockPos.betweenClosed(BlockPos.containing(ground.minX,ground.minY,ground.minZ),
                    BlockPos.containing(body.maxX,body.maxY,body.maxZ))) {
                var shape=shapes.get(cell);
                if (shape==null) {
                    var state=map.block(helper,cell);
                    if (state.is(ModBlocks.RED_BROWN_DOOR.get())) state=state.setValue(DoorBlock.OPEN,true);
                    shape=state.getCollisionShape(helper.getLevel(),fixture).move(cell.getX(),cell.getY(),cell.getZ());
                    shapes.put(cell.immutable(),shape);
                }
                for (var box:shape.toAabbs()) {
                    helper.assertTrue(!body.intersects(box),"Leo intersects "+cell+" at "+feet);
                    supported |= ground.intersects(box);
                }
            }
            helper.assertTrue(supported,"No ground beneath Leo at "+feet);
        }
        var end=LeoTreehouseTrail.at(LeoTreehouseTrail.distance(LeoTreehouseTrail.END_TICK/20.0));
        helper.assertTrue(BlockPos.containing(end).equals(new BlockPos(226,75,1825)), "Run must enter the actual portal");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void packagedTreehouseApproachAndLandings(GameTestHelper helper) throws Exception {
        Region map = packagedRegion();
        var level = helper.getLevel();
        var fixture = helper.absolutePos(new BlockPos(4,2,4));
        for (int z = 1851; z >= 1826; z--) {
            int floor = z >= 1843 ? 62 + 1851-z : z >= 1838 ? 70 : z >= 1834 ? 71+1837-z : 74;
            var pos = new BlockPos(225, floor, z);
            var support = map.block(helper, pos);
            helper.assertTrue(!support.getCollisionShape(level,fixture).isEmpty(), "Missing support: " + pos);
            if (support.getBlock() instanceof StairBlock)
                helper.assertTrue(support.getValue(StairBlock.FACING) == Direction.NORTH, "Backwards stair: " + pos);
            helper.assertTrue(map.block(helper,pos.above(2)).isAir(), "No headroom: " + pos);
            var above = map.block(helper,pos.above());
            helper.assertTrue(above.isAir() || above.is(GingerIslandBlocks.get("ginger_gourmand_woven_mat")), "Obstructed approach: "+pos);
        }
        for (var door : java.util.List.of(new BlockPos(226,75,1825),new BlockPos(229,48,1828))) {
            boolean outside = door.getY()==75;
            var feet = outside ? door.south() : door.north();
            for (var half : DoubleBlockHalf.values()) {
                var state = map.block(helper, half==DoubleBlockHalf.LOWER ? door : door.above());
                helper.assertTrue(state.is(ModBlocks.RED_BROWN_DOOR.get()) && state.getValue(DoorBlock.HALF)==half
                        && state.getValue(DoorBlock.FACING)==Direction.SOUTH, "Broken authored door: "+door);
            }
            for (int dy=-1; dy<=1; dy++) level.setBlock(fixture.above(dy), map.block(helper, feet.above(dy)), 2);
            var mat = level.getBlockState(fixture);
            var shape = mat.getCollisionShape(level,fixture);
            helper.assertTrue(mat.is(GingerIslandBlocks.get(outside ? "ginger_gourmand_woven_mat" : "ginger_bamboo_mat"))
                    && level.getBlockState(fixture.below()).isFaceSturdy(level,fixture.below(),Direction.UP)
                    && (shape.isEmpty() || shape.max(Direction.Axis.Y)<=.5) && level.getBlockState(fixture.above()).isAir(), "Unsafe authored landing: "+feet);
        }
        var perch = com.stardew.craft.gingerisland.HutFirstParrot.PERCH;
        helper.assertTrue(map.block(helper,perch).isAir() && map.block(helper,perch.above()).isAir()
                && map.block(helper,perch.west()).is(GingerIslandBlocks.get("ginger_bamboo_mat"))
                && map.block(helper,perch.below()).isFaceSturdy(level,fixture,Direction.UP), "Perch cannot fit by the mat");
        var beam = new BlockPos(230,50,1821);
        var support = map.block(helper,beam).getShape(level,fixture);
        helper.assertTrue(support.toAabbs().stream().anyMatch(box -> box.minX <= .5 && box.maxX >= .5
                && box.minZ <= .16 && box.maxZ >= .16 && Math.abs(box.maxY-.625)<.001)
                && map.block(helper,beam.above()).isAir(), "Leo's feet do not meet the timber");
        helper.succeed();
    }
}
