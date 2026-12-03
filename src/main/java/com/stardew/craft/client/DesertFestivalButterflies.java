package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.hud.FestivalCurrencyHudState;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.entity.mastery.PrismaticButterflyEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/** The original scene creates eight local summer critters on entry. */
@EventBusSubscriber(modid=StardewCraft.MODID, value=Dist.CLIENT)
public final class DesertFestivalButterflies {
    private static final List<PrismaticButterflyEntity> butterflies=new ArrayList<>(8);
    private static ClientLevel scene;

    private DesertFestivalButterflies() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        var level=mc.level;
        boolean inVenue=level!=null && mc.player!=null && level.dimension()==ModDimensions.STARDEW_VALLEY
                && DesertConstants.isInDesertRegion(mc.player.blockPosition())
                && FestivalCurrencyHudState.currencyType()==FestivalCurrencyHudState.CALICO_EGG;
        if (!inVenue || scene!=level) {
            butterflies.forEach(PrismaticButterflyEntity::discard);
            butterflies.clear();
            scene=null;
        }
        if (!inVenue) return;
        scene=level;
        butterflies.removeIf(PrismaticButterflyEntity::isRemoved);
        for (int i=0;i<8 && butterflies.size()<8;i++) {
            int x=level.random.nextIntBetweenInclusive(DesertConstants.DESERT_BBOX_MIN_X,DesertConstants.DESERT_BBOX_MAX_X);
            int z=level.random.nextIntBetweenInclusive(DesertConstants.DESERT_BBOX_MIN_Z,DesertConstants.DESERT_BBOX_MAX_Z);
            if (!level.hasChunk(x>>4,z>>4)) continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            var butterfly=PrismaticButterflyEntity.createFestivalVisual(level,x+.5,y+1,z+.5);
            butterfly.setId(-butterfly.getId());
            level.putNonPlayerEntity(butterfly.getId(), butterfly);
            butterflies.add(butterfly);
        }
    }
}
