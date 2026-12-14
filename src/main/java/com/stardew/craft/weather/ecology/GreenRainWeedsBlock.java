package com.stardew.craft.weather.ecology;

import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.specialorder.QiChallengeBeans;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.secretnote.SecretNoteService;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Eight green-rain weeds share tool behaviour, with two hits on variants 2, 3 and 7. */
public final class GreenRainWeedsBlock extends Block {
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 7);
    public static final BooleanProperty DAMAGED = BooleanProperty.create("damaged");
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 11, 16);

    public GreenRainWeedsBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(VARIANT, 0).setValue(DAMAGED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT, DAMAGED);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) { return 0; }

    @Override protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer farmer) || farmer.isCreative()) return;
        var tool = farmer.getMainHandItem();
        if (tool.is(ItemTags.AXES) || tool.is(ItemTags.PICKAXES) || tool.is(ItemTags.HOES)
                || tool.getItem() instanceof com.stardew.craft.item.tool.HoeItem) cut(server, pos, farmer, null);
    }

    public static boolean cut(ServerLevel level, BlockPos pos, ServerPlayer player, ScytheItem scythe) {
        return harvest(level, pos, player, scythe, false);
    }

    public static boolean explode(ServerLevel level, BlockPos pos, ServerPlayer player) {
        return harvest(level, pos, player, null, true);
    }

    private static boolean harvest(ServerLevel level, BlockPos pos, ServerPlayer player, ScytheItem scythe, boolean blast) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GreenRainWeedsBlock weeds) || player.isSpectator()
                || FarmAreaResolver.isInAnyFarm(level, pos) && !FarmAreaProtectionEvents.canModifyAt(player, pos)) return false;
        int variant = state.getValue(VARIANT);
        if (!blast && !player.isCreative() && (variant == 2 || variant == 3 || variant == 7) && !state.getValue(DAMAGED)
                && (scythe == null || scythe.getTier() == ScytheItem.Tier.NORMAL)) {
            level.setBlock(pos, state.setValue(DAMAGED, true), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, weeds, 4);
            level.playSound(null, pos, ModSounds.WEED_CUT.get(), SoundSource.BLOCKS, 1, 1);
            return true;
        }
        if (!blast && !player.isCreative() && level.getBlockTicks().hasScheduledTick(pos, weeds)) return false;
        if (!level.removeBlock(pos, false)) return false;
        if (!player.isCreative()) {
            var random = level.random;
            com.stardew.craft.entity.passive.FrogHabitat.afterCut(level,pos,player,random);
            double chance = BookPowerEffects.getWildSeedsChance(PlayerDataManager.getPlayerData(player));
            ItemStack drop = ItemStack.EMPTY;
            if (random.nextBoolean()) drop = new ItemStack(ModItems.FIBER.get());
            else if (random.nextDouble() < chance) drop = new ItemStack(ModItems.MIXED_SEEDS.get());
            else if (random.nextDouble() < chance) drop = new ItemStack(ModItems.MIXED_FLOWER_SEEDS.get());
            if (random.nextDouble() < .1) drop = new ItemStack(ModItems.MOSS.get());
            if (!drop.isEmpty()) popResource(level, pos, drop);
            if (random.nextDouble() < .00001)
                popResource(level, pos, FishPondQualifiedItemService.createItemStack("stardewcraft:living_hat", 1));
            if (PlayerStardewDataAPI.isSpecialOrderRuleActive(player, "DROP_QI_BEANS") && random.nextDouble() < .01)
                popResource(level, pos, QiChallengeBeans.beanStack(player, 1));
            var note = SecretNoteService.tryCreateFromSource(player, random, .009f, pos);
            if (!note.isEmpty()) popResource(level, pos, note);
            if (!blast && com.stardew.craft.enchantment.StardewEnchantments.has(player.getMainHandItem(),
                    com.stardew.craft.enchantment.StardewEnchantments.HAYMAKER)) {
                if (random.nextBoolean()) popResource(level, pos, new ItemStack(ModItems.FIBER.get()));
                if (random.nextDouble() < .33) popResource(level, pos, new ItemStack(ModItems.HAY.get()));
            }
        }
        level.playSound(null, pos, (variant == 0 || variant == 1 || variant == 4 ? ModSounds.WEED_CUT : ModSounds.CUT).get(),
                SoundSource.BLOCKS, 1, 1);
        level.levelEvent(2001, pos, Block.getId(state));
        return true;
    }
}
