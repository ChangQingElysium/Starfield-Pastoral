package com.stardew.craft.weather;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.tree.TreeMoss;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class GreenRainTrees {
    private GreenRainTrees() {}

    public static boolean canGrowAt(ServerLevel level, BlockPos root) {
        if (!WeatherManager.isGreenRainAt(level, root)) return false;
        var place = StardewLocations.find(level.dimension().location(), root).orElse(null);
        if (place == null) return FarmAreaResolver.isInAnyFarm(level, root);
        return !place.indoor() && !place.id().getPath().equals("town") && !place.id().getPath().equals("beach");
    }

    public static boolean harvest(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var state = level.getBlockState(pos);
        if (!state.hasProperty(TreeMoss.MOSSY) || !state.getValue(TreeMoss.MOSSY) || player.isSpectator()) return false;
        if (FarmAreaResolver.isInAnyFarm(level, pos) && !FarmAreaProtectionEvents.canModifyAt(player, pos)) return false;
        var data = PlayerDataManager.getPlayerData(player);
        var random = StardewDeterministicRandom.createFromDoubles(level.getSeed(), (long) data.getStat("mossHarvested") * 50, 0, 0, 0);
        int count = 1 + random.nextInt(2);
        if (!PrefabTreeRegistry.get(level).takeMoss(level, pos, count)) return false;
        data.incrementStat("mossHarvested", 1);
        Block.popResource(level, pos, new ItemStack(ModItems.MOSS.get(), count));
        PlayerStardewDataAPI.addExperience(player, SkillType.FORAGING, count);
        level.playSound(null, pos, ModSounds.MOSS_CUT.get(), SoundSource.BLOCKS, 1, 1);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.MOSS_BLOCK.defaultBlockState()), pos.getX() + .5, pos.getY() + .65,
                pos.getZ() + .5, 6, .3, .16, .3, .06);
        return true;
    }

    @SubscribeEvent
    public static void hit(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(event.getEntity() instanceof ServerPlayer player)) return;
        var tool = player.getMainHandItem();
        if (tool.is(ItemTags.AXES) || tool.is(ItemTags.PICKAXES) || tool.is(ItemTags.HOES)
                || tool.is(ItemTags.SHOVELS) || tool.is(ItemTags.SWORDS) || tool.getItem() instanceof ScytheItem
                || tool.getItem() instanceof com.stardew.craft.item.tool.HoeItem) {
            harvest(player.serverLevel(), event.getPos(), player);
        }
    }
}
