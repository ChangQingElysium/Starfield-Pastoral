package com.stardew.craft.weather.ecology;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.item.tool.StardewAxeItem;
import com.stardew.craft.item.tool.StardewPickaxeItem;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.secretnote.SecretNoteService;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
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

/** The north-west cell owns the painted model, remaining health and drops for the entire bush. */
public final class GreenRainClumpBlock extends Block {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 3);
    public static final IntegerProperty HEALTH = IntegerProperty.create("quarters", 1, 16);
    private static final IntegerProperty SHAKE = IntegerProperty.create("shake", 0, 2);
    public static final BooleanProperty CURLED = BooleanProperty.create("curled");
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 14, 16);

    public GreenRainClumpBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(HEALTH, 16).setValue(CURLED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(CELL, HEALTH, CURLED, SHAKE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public String getDescriptionId() { return ModBlocks.GREEN_RAIN_WEEDS.get().getDescriptionId(); }

    private static BlockPos cell(BlockPos root, int index) {
        return root.offset(index % 2, 0, index / 2);
    }

    public static boolean assemble(ServerLevel level, BlockPos root, boolean curled) {
        for (int i = 0; i < 4; i++) {
            var pos = cell(root, i);
            if (com.stardew.craft.building.runtime.BuildingProtection.protects(level, pos)) return false;
            var state = level.getBlockState(pos);
            if (!state.is(ModBlocks.GREEN_RAIN_WEEDS.get()) && !state.is(ModBlocks.WILD_WEEDS.get())) return false;
        }
        var state = ModBlocks.GREEN_RAIN_CLUMP.get().defaultBlockState().setValue(CURLED, curled);
        for (int i = 0; i < 4; i++) level.setBlock(cell(root, i), state.setValue(CELL, i), Block.UPDATE_CLIENTS);
        return true;
    }

    @Override protected void onRemove(BlockState old, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide) {
            int index = old.getValue(CELL);
            var root = pos.offset(-(index % 2), 0, -(index / 2));
            for (int i = 0; i < 4; i++) {
                if (i == index) continue;
                var member = cell(root, i);
                var state = level.getBlockState(member);
                if (state.is(this) && state.getValue(CELL) == i && state.getValue(CURLED).equals(old.getValue(CURLED)))
                    level.removeBlock(member, false);
            }
        }
        super.onRemove(old, level, pos, next, moving);
    }

    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer farmer && !farmer.isCreative())
            hit(server, pos, farmer);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        int phase = state.getValue(SHAKE);
        if (phase == 0) return;
        level.setBlock(pos, state.setValue(SHAKE, phase == 1 ? 2 : 0), Block.UPDATE_CLIENTS);
        if (phase == 1) level.scheduleTick(pos, this, 1);
    }

    private static int power(ItemStack stack) {
        int tier;
        if (stack.getItem() instanceof StardewAxeItem axe) tier = axe.getTierLevel();
        else if (stack.getItem() instanceof StardewPickaxeItem pick) tier = pick.getStardewTier();
        else if (stack.getItem() instanceof HoeItem hoe) tier = hoe.getTier().getMaxChargeLevel();
        else if (stack.getItem() instanceof ScytheItem || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.HOES) || stack.is(ItemTags.SHOVELS)) tier = 0;
        else return 0;
        return Math.max(4, 3 * (tier + 1));
    }

    public static boolean hit(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GreenRainClumpBlock clump) || player.isSpectator()) return false;
        int index = state.getValue(CELL);
        var root = pos.offset(-(index % 2), 0, -(index / 2));
        var main = level.getBlockState(root);
        if (!main.is(clump) || main.getValue(CELL) != 0 || main.getValue(CURLED) != state.getValue(CURLED)) return false;
        if (FarmAreaResolver.isInAnyFarm(level, root) && !FarmAreaProtectionEvents.canModifyAt(player, root)) return false;
        int damage = power(player.getMainHandItem());
        if (damage == 0 || level.getBlockTicks().hasScheduledTick(root, clump)) return false;
        int remaining = main.getValue(HEALTH) - damage;
        if (remaining > 0 && !player.isCreative()) {
            level.setBlock(root, main.setValue(HEALTH, remaining).setValue(SHAKE, 1), Block.UPDATE_CLIENTS);
            level.scheduleTick(root, clump, 1);
        } else if (level.removeBlock(root, false) && !player.isCreative()) {
            var random = StardewDeterministicRandom.createFromDoubles(level.getSeed(),
                    StardewTimeManager.get().getAbsoluteDay(), root.getX() * 7.0, root.getZ() * 11.0, 0);
            popResource(level, root, new ItemStack(ModItems.MOSS.get(), 2 + random.nextInt(2)));
            popResource(level, root, new ItemStack(ModItems.FIBER.get(), 2 + random.nextInt(2)));
            if (random.nextDouble() < .05) popResource(level, root, new ItemStack(ModItems.MOSSY_SEED.get()));
            var note = SecretNoteService.tryCreateFromSource(player, level.random, .05f, root);
            if (!note.isEmpty()) popResource(level, root, note);
            PlayerStardewDataAPI.addExperience(player, SkillType.FORAGING, 15);
        }
        level.playSound(null, pos, (remaining > 0 ? ModSounds.WEED_CUT : ModSounds.CUT).get(), SoundSource.BLOCKS, 1, 1);
        level.levelEvent(2001, pos, Block.getId(main));
        return true;
    }
}
