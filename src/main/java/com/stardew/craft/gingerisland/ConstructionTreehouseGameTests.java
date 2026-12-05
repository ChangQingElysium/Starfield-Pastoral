package com.stardew.craft.gingerisland;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtAccounter;
import com.stardew.craft.port.PortNbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_pierre_checkout")
@PrefixGameTestTemplate(false)
public final class ConstructionTreehouseGameTests {
    @GameTest(templateNamespace="stardewcraft_pierre_checkout",template="empty")
    public static void preserveEditedCopyAndRemoveIntactCopy(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var offset = h.absolutePos(new BlockPos(0,5,0)).subtract(new BlockPos(292,105,1829));
        try (var in = Objects.requireNonNull(ConstructionTreehouseGameTests.class.getResourceAsStream("/pregen/stardew_valley/removed_treehouse.nbt"))) {
            var template = PortNbtIo.readCompressed(in,new NbtAccounter(1 << 20));
            var rows = template.getList("blocks",Tag.TAG_COMPOUND);
            var palette = template.getList("palette",Tag.TAG_COMPOUND);
            h.assertTrue(rows.size()==1202,"Unexpected copy");
            DecoratedPotBlockEntity pot = null;
            for (var raw : rows) {
                var row = (CompoundTag)raw;
                var p = row.getIntArray("pos");
                var pos = offset.offset(p[0],p[1],p[2]);
                level.setBlock(pos,NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),palette.getCompound(row.getInt("state"))),18);
                if (row.contains("item")) {
                    pot = (DecoratedPotBlockEntity)level.getBlockEntity(pos);
                }
            }
            var original = Objects.requireNonNull(pot).saveWithoutMetadata();
            var edited = original.copy();
            new DecoratedPotBlockEntity.Decorations(Items.ANGLER_POTTERY_SHERD, Items.BRICK, Items.BRICK, Items.BRICK).save(edited);
            pot.load(edited);
            h.assertTrue(!ConstructionTreehouseCleanup.removeIfIntact(level,offset),"Modified pot should preserve the structure");
            pot.load(original);
            pot.getPersistentData().putBoolean("player_edit", true);
            h.assertTrue(!ConstructionTreehouseCleanup.removeIfIntact(level,offset),"Preserve Forge pot data");
            pot.getPersistentData().remove("player_edit");
            h.assertTrue(ConstructionTreehouseCleanup.removeIfIntact(level,offset),"Original copy was not removed");
            for (var raw : rows) {
                var xyz = ((CompoundTag)raw).getIntArray("pos");
                h.assertTrue(level.isEmptyBlock(offset.offset(xyz[0],xyz[1],xyz[2])),"Construction cell left behind");
            }
            h.succeed();
        }
    }
}
