package com.stardew.craft.block.mine;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.mining.QuarryMineGround;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.mining.OrdinaryMineRuntime;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.item.tool.StardewPickaxeItem;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.mining.DangerousMines;
import com.stardew.craft.mining.MineFloorAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import javax.annotation.Nullable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A diggable patch in a generated mine floor. Floor regeneration restores the undug state. */
public final class DiggableMineSoilBlock extends Block {
    private static final MapCodec<DiggableMineSoilBlock> CODEC = simpleCodec(DiggableMineSoilBlock::new);
    public static final BooleanProperty DUG = BooleanProperty.create("dug");

    public static final BooleanProperty LIGHT = BooleanProperty.create("light");
    public static final BooleanProperty COLD = BooleanProperty.create("cold");

    public DiggableMineSoilBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(DUG, false).setValue(COLD, false).setValue(LIGHT, false));
    }

    @Override
    public MapCodec<DiggableMineSoilBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DUG, COLD, LIGHT);
    }

    public static boolean inMine(Level level, BlockPos pos) {
        if (level.dimension() != ModMiningDimensions.STARDEW_MINING) return QuarryMineGround.contains(level, pos);
        return OrdinaryMineRuntime.floorAt(pos) > 0;
    }

    public static boolean canSwing(Level level, BlockPos pos, BlockState state, @Nullable Player player) {
        if (level.dimension() != ModMiningDimensions.STARDEW_MINING)
            return QuarryMineGround.canSwing(level, pos, state, player);
        return inMine(level, pos)
                && (state.getBlock() instanceof DiggableMineSoilBlock || state.getBlock() instanceof MineSoilBlock)
                && level.isEmptyBlock(pos.above())
                && (!(player instanceof ServerPlayer farmer) || DangerousMines.canUseRoom(farmer, MineFloorAddress.at(pos)));
    }

    public static boolean canDig(Level level, BlockPos pos, BlockState state, @Nullable Player player) {
        if (!(state.getBlock() instanceof DiggableMineSoilBlock) || state.getValue(DUG)
                || !canSwing(level, pos, state, player)) return false;
        if (!(level instanceof ServerLevel server) || QuarryMineGround.contains(level, pos)) return true;
        var room = MineFloorAddress.at(pos);
        if (MineFloorDataManager.get(server).getFloorData(room) == null) return false;
        var layout = OrdinaryMineLayout.load(server, room);
        var origin = layout.origin(room);
        var cell = layout.cell(pos.getX() - origin.getX() - layout.tileX, pos.getZ() - origin.getZ() - layout.tileZ);
        return pos.getY() == origin.getY() + layout.tileY - 1 && cell != null && cell.diggable() && cell.solid();
    }

    /** Called after canDig has verified the room and source tile. Both tools store the same appearance. */
    public static BlockState dugState(ServerLevel level, BlockPos pos, BlockState state) {
        if (QuarryMineGround.contains(level, pos))
            return state.setValue(DUG, true).setValue(COLD, false).setValue(LIGHT, false);
        var room = MineFloorAddress.at(pos);
        var data = MineFloorDataManager.get(level).getFloorData(room);
        return state.setValue(DUG, true).setValue(COLD, data.usesColdHoeDirt(room.number()))
                .setValue(LIGHT, data.usesLightHoeDirt(room.number()));
    }

    public static void flatten(ServerPlayer farmer, BlockPos pos) {
        var level = farmer.serverLevel();
        var state = level.getBlockState(pos);
        var tool = farmer.getMainHandItem();
        if (!(state.getBlock() instanceof DiggableMineSoilBlock) || !state.getValue(DUG)
                || !(tool.getItem() instanceof StardewPickaxeItem) || !canSwing(level, pos, state, farmer)) return;
        float cost = Math.max(0, 2 - PlayerStardewDataAPI.getSkillLevel(farmer, SkillType.MINING) * 0.1f);
        if (!StardewEnchantments.has(tool, StardewEnchantments.EFFICIENT)
                && !PlayerStardewDataAPI.consumeEnergyOrNotify(farmer, cost)) return;
        level.setBlockAndUpdate(pos, state.setValue(DUG, false).setValue(COLD, false).setValue(LIGHT, false));
        level.levelEvent(2001, pos, Block.getId(state));
    }
}
