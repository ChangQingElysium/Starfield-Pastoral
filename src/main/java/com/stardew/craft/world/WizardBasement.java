package com.stardew.craft.world;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MagicWarpCircleBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The fixed room directly below the wizard's tower in the valley pregen. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class WizardBasement {
    private static final BlockPos ORIGIN = new BlockPos(-189, 26, 52);
    public static final BlockPos CIRCLE = ORIGIN.offset(2, 1, 2);
    private static final BlockPos LADDER = ORIGIN.offset(4, 1, 1);
    private static final BlockPos HATCH = new BlockPos(-182, 36, 43);
    private static final BlockPos UPSTAIRS = HATCH.south();
    private static final ResourceLocation ROOM = new ResourceLocation("stardewcraft", "wizard_tower/basement");

    private WizardBasement() {}

    public static BlockState redCircle() {
        return ModBlocks.MAGIC_WARP_CIRCLE.get().defaultBlockState().setValue(MagicWarpCircleBlock.RED, true);
    }

    public static boolean prepareLanding(ServerLevel level) {
        if (!prepareRoom(level)) return false;
        restoreCircle(level);
        return safeCircle(level, CIRCLE);
    }

    public static void restoreCircle(ServerLevel level) {
        if (level.hasChunkAt(CIRCLE) && level.getBlockState(LADDER).is(Blocks.LADDER)
                && level.isEmptyBlock(CIRCLE) && level.getBlockState(CIRCLE.below()).is(Blocks.COARSE_DIRT)) {
            level.setBlockAndUpdate(CIRCLE, redCircle());
        }
    }

    private static boolean prepareRoom(ServerLevel level) {
        if (level.getBlockState(LADDER).is(Blocks.LADDER) || level.getBlockState(CIRCLE).equals(redCircle())) return true;
        var template = level.getStructureManager().get(ROOM).orElse(null);
        if (template == null) return false;
        // Both shipped and existing layouts have an unbroken volume of building dirt under the tower.
        BlockPos end = ORIGIN.offset(template.getSize()).offset(-1, -1, -1);
        if (!BlockPos.betweenClosedStream(ORIGIN, end).allMatch(p -> level.getBlockState(p).is(ModBlocks.DIRT.get()))) return false;
        return template.placeInWorld(level, ORIGIN, ORIGIN, new StructurePlaceSettings(), level.random,
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    public static boolean safeCircle(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).equals(redCircle()) && redCircle().canSurvive(level, pos)
                && level.getBlockState(pos.above()).isAir() && level.getFluidState(pos).isEmpty();
    }

    @SubscribeEvent
    public static void useStairs(PlayerInteractEvent.RightClickBlock event) {
        if (!ModDimensions.STARDEW_VALLEY.equals(event.getLevel().dimension()) || event.getEntity().isSpectator()) return;
        var pos = event.getPos();
        boolean goingDown = pos.equals(HATCH) && event.getLevel().getBlockState(pos).is(Blocks.OAK_TRAPDOOR);
        boolean goingUp = pos.getX() == LADDER.getX() && pos.getZ() == LADDER.getZ()
                && pos.getY() >= LADDER.getY() && pos.getY() < LADDER.getY() + 4
                && event.getLevel().getBlockState(pos).is(Blocks.LADDER);
        if (!goingDown && !goingUp) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) return;
        var level = player.serverLevel();
        if (goingDown) {
            int points = NpcFriendshipDataManager.get(level).getPointsForNpc(player.getUUID(), "wizard");
            if (points < 1000) {
                PacketDistributor.sendToPlayer(player, new OpenNpcDialogueScreenPayload("wizard", "stardewcraft.npc.wizard.hatch", points));
                return;
            }
            if (!prepareRoom(level)) return;
        }

        BlockPos destination = goingDown ? LADDER : UPSTAIRS;
        var feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(destination);
        if (!Block.canSupportCenter(level, destination.below(), Direction.UP)
                || !level.getFluidState(destination).isEmpty()
                || !level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(feet))) return;
        level.playSound(null, pos, ModSounds.DOOR_CLOSE.get(), SoundSource.BLOCKS, 1, 1);
        float facing = goingDown ? player.getYRot() + 180.0F : Direction.NORTH.toYRot();
        player.teleportTo(level, feet.x, feet.y, feet.z, facing, 0);
    }
}
