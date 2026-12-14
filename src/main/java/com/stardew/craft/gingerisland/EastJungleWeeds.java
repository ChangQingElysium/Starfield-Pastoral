package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.HashSet;

/** Daily ground cover on the jungle floor. Only naturally spawned source weeds 882..884 yield frog fossils. */
@EventBusSubscriber(modid="stardewcraft")
public final class EastJungleWeeds {
    private static final String ORIGIN = "IslandEastWeed";
    private static final String FROG = "gotMummifiedFrog";
    // Island_E rows 24..47: Back grass, no stone neighbor, Buildings, AlwaysFront, NoSpawn or platform.
    private static final long[] ROWS = {0x10000L,0x10d4000L,0x7f001000L,0x470ec000L,0x1c10c7800L,
            0x4000f800L,0x8001dc00L,0x4003fc00L,0x7e07fc00L,0x7f0fb800L,0x7f071c00L,0x7d0fe000L,
            0x7b0df000L,0x7f07f000L,0xf70ef000L,0x1db05e000L,0x5e03f000L,0x6180e000L,0x1c03800L,
            0x1b81000L,0x77c0480L,0x7c30000L,0x1c0c000L,0x1c0e000L};

    private EastJungleWeeds() {}

    @SubscribeEvent public static void day(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime()%20!=0) return;
        if (level.dimension()==ModDimensions.STARDEW_VALLEY) day(level,BlockPos.ZERO);
        else if (level.dimension()==IslandInstanceSlots.DIMENSION) {
            var seen=new HashSet<BlockPos>();
            for (var player:level.players()) {
                var offset=IslandInstanceSlots.translation(level,player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isPresent() && seen.add(offset)) day(level,offset);
            }
        }
    }

    private static void day(ServerLevel level, BlockPos offset) {
        var bush=AuthoredEastJungle.BUSH.offset(offset);
        if (level.players().stream().noneMatch(p -> bush.closerToCenterThan(p.position(),64))
                || !level.hasChunksAt(211+offset.getX(),63+offset.getY(),1846+offset.getZ(),
                        237+offset.getX(),63+offset.getY(),1869+offset.getZ())) return;
        var farm=IslandWeather.host(level,bush).orElse(null);
        if (farm==null) return;
        var storage=level.getServer().getCommandStorage();
        var key=new ResourceLocation("stardewcraft","east_weeds/"+farm);
        var previous=storage.get(key);
        int today=StardewTimeManager.get().getAbsoluteDay();
        if (previous.contains("day") && previous.getInt("day")>=today) return;
        for (int i=0;i<8;i++) {
            int x=level.random.nextInt(43), z=level.random.nextInt(60);
            if (z<24) z+=24;
            if (z-24>=ROWS.length || (ROWS[z-24] & (1L<<x))==0) continue;
            var local=new BlockPos(204+x,63,1822+z);
            if (local.equals(EastTentParcel.SITE)) continue;
            var pos=local.offset(offset);
            var ground=level.getBlockState(pos.below());
            if (!ground.is(ModBlocks.GRASS_BLOCK.get()) && !ground.is(ModBlocks.DARK_GRASS_BLOCK.get())
                    || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new net.minecraft.world.phys.AABB(pos)).isEmpty()) continue;
            if (level.random.nextDouble()<.04) level.setBlockAndUpdate(pos,ModBlocks.FORAGE_FIDDLEHEAD_FERN.get().defaultBlockState());
            else {
                NorthExcavation.weed(level,pos,level.random.nextInt(3));
                var weed=level.getBlockEntity(pos);
                if (weed!=null) {
                    weed.getPersistentData().putBoolean(ORIGIN,true);
                    weed.setChanged();
                }
            }
        }
        var next=previous.copy();
        next.putInt("day",previous.contains("day") ? previous.getInt("day")+1 : today);
        storage.set(key,next);
    }

    public static boolean wild(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(ModBlocks.WILD_WEEDS.get())) return false;
        var weed=level.getBlockEntity(pos);
        return weed!=null && weed.getPersistentData().getBoolean(ORIGIN);
    }

    public static boolean mayCut(ServerPlayer p,BlockPos pos) {
        return IslandWeather.host(p.serverLevel(),pos).filter(id -> IslandContext.canModify(p,id)).isPresent();
    }

    public static boolean specialDrop(ServerLevel level,BlockPos pos) {
        if (!wild(level,pos)) return false;
        var farm=IslandWeather.host(level,pos).map(id ->
                com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id)).orElse(null);
        if (farm==null) return false;
        ItemStack item = rollTropicalDrop(level.random, farm);
        if (item.isEmpty()) return false;
        Block.popResource(level, pos, item);
        return true;
    }

    /** Object.cutWeed for IDs 882–884; this replaces the primary weed reward. */
    public static ItemStack rollTropicalDrop(RandomSource random, FarmInstance farm) {
        var owner = farm == null ? null : PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        if (owner != null && ProfessorCave.open(farm) && random.nextDouble()<.1 && !owner.hasMailFlag(FROG)
                && !owner.hasMailFlagForTomorrow(FROG)) {
            var members=new HashSet<>(farm.getMembers());
            members.add(farm.getOwnerUUID());
            for (var member:members) PlayerDataManager.getPlayerData(member)
                    .addMailFlagForTomorrow(FROG,StardewTimeManager.get().getAbsoluteDay());
            return ModItems.MUMMIFIED_FROG.get().getDefaultInstance();
        }
        if (random.nextDouble() < .01) return ModItems.MUMMIFIED_FROG.get().getDefaultInstance();
        if (random.nextDouble() < .08) return FishPondQualifiedItemService.createItemStack("(O)831", 1);
        return ItemStack.EMPTY;
    }
}
