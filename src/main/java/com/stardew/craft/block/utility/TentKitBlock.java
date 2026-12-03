package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.event.SleepInteractionHandler;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.network.payload.OpenSleepConfirmScreenPayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** A walk-through, single-night canvas shelter. MAIN is the centre cell at the door. */
public final class TentKitBlock extends MapDecorStaticBlock implements EntityBlock {
    public TentKitBlock(Properties properties) {
        super(properties, "stardewcraft:block/utility/tent_kit", -15, 0, 0.2, 31, 31, 31.9);
    }

    @Override public String getDescriptionId() { return "item.stardewcraft.tent_kit"; }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(); }
    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos main) { return ItemStack.EMPTY; }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos main, Direction facing, BlockPlaceContext context) {
        if (!(level instanceof ServerLevel server)) return super.canPlaceAtFacing(level, main, facing, context);
        var player = context.getPlayer();
        String problem = null;
        if (player instanceof ServerPlayer actor && !mayManageSite(actor,main)) return false;
        if (server.dimension() != ModDimensions.STARDEW_VALLEY || indoors(server,main)) {
            problem = "outside";
        } else if (FestivalService.preventsCamping(server, main)) {
            problem = "festival";
        } else {
            for (var pos : placementPositions(main, facing)) {
                if (pos.getY() == main.getY() && !pos.equals(main) && indoors(server,pos)) {
                    problem = "outside";
                    break;
                }
                if (!level.isEmptyBlock(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || pos.getY() == main.getY() && !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                    problem = "blocked";
                    break;
                }
            }
        }
        if (problem == null) return true;
        if (player != null) player.displayClientMessage(Component.translatable("stardewcraft.tent." + problem)
                .withStyle(net.minecraft.ChatFormatting.RED), true);
        return false;
    }

    private static boolean indoors(ServerLevel level, BlockPos pos) {
        return IslandClimate.indoorRoom(level, pos)
                || com.stardew.craft.gingerisland.HutFirstParrot.ROOM.contains(pos.getCenter())
                || StardewLocations.find(level,pos).map(loc -> loc.indoor()).orElse(false);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new Camp(pos,state) : null;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof Camp camp)) return;
        camp.placedDay = StardewTimeManager.get().getAbsoluteDay();
        camp.setChanged();
        server.scheduleTick(pos, this, 20);
        server.playSound(null, pos, ModSounds.MOSS_CUT.get(), SoundSource.BLOCKS, 1f, 1f);
        server.playSound(null, pos, ModSounds.WOODY_HIT.get(), SoundSource.BLOCKS, 1f, 1f);
        puffs(server, pos);
    }

    private static void puffs(ServerLevel level, BlockPos pos) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos.below())),
                pos.getX()+.5, pos.getY()+.1, pos.getZ()+.5, 9, .7, .04, .65, .06);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof Camp camp)) return;
        if (!camp.today() || !supported(level,pos,state)) {
            collapse(level,pos);
            return;
        }
        level.scheduleTick(pos, this, 20);
    }

    private void collapse(ServerLevel level, BlockPos main) {
        level.playSound(null, main, ModSounds.CUT.get(), SoundSource.BLOCKS, 1f, 1f);
        puffs(level,main);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,level.getBlockState(main)),
                main.getX()+.5,main.getY()+.8,main.getZ()+.5,16,.7,.25,.6,.1);
        level.removeBlock(main,false);
    }

    @Override public void entityInside(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.Entity entity) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof com.stardew.craft.entity.npc.StardewNpcEntity npc)
                || !npc.horizontalCollision || npc.getNavigation().isDone()) return;
        if (!level.getEntitiesOfClass(Player.class,npc.getBoundingBox()).isEmpty()) return;
        var main = findMainPos(level,pos,state);
        if (main != null) collapse(server, main);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (level instanceof ServerLevel server && state.getValue(PART) == Part.MAIN && !replacement.is(this)) {
            for (var sleeper : server.players()) {
                if (sleeper.getSleepingPos().filter(pos::equals).isPresent()) {
                    SleepInteractionHandler.leaveBed(sleeper,true,true);
                }
            }
        }
        super.onRemove(state,level,pos,replacement,moving);
    }

    public static void enter(ServerPlayer player, BlockPos pos) {
        player.startSleeping(pos);
        var level = player.serverLevel();
        level.updateSleepingPlayerList();
        level.playSound(null,pos,ModSounds.SANDY_STEP.get(),SoundSource.PLAYERS,1f,1f);
        com.stardew.craft.time.ServerRealTickTaskScheduler.schedule(player.server,10,() ->
                level.playSound(null,pos,ModSounds.SANDY_STEP.get(),SoundSource.PLAYERS,1f,1f));
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                                net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos from) {
        if (side == Direction.DOWN && !neighbor.isFaceSturdy(level,from,Direction.UP)) {
            var main = findMainPos(level,pos,state);
            if (main != null && main.getY() == pos.getY()) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state,side,neighbor,level,pos,from);
    }

    private boolean supported(Level level, BlockPos main, BlockState state) {
        for (var offset : occupiedOffsets(state.getValue(FACING))) {
            if (offset.dy() != 0) continue;
            var floor = main.offset(offset.dx(), -1, offset.dz());
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        }
        return true;
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var main = findMainPos(level,pos,state);
        if (player instanceof ServerPlayer sp && main != null && canEnter(sp, main)) {
            SleepInteractionHandler.storePendingBedPos(sp, main);
            PacketDistributor.sendToPlayer(sp, new OpenSleepConfirmScreenPayload(StardewTimeManager.get().getCurrentTime(),true));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean mayManageSite(ServerPlayer player, BlockPos pos) {
        if (FarmAreaProtectionEvents.isOnProtectedFarm(player, pos)) return false;
        if (!IslandClimate.contains(player.level().dimension(), pos)) return true;
        return com.stardew.craft.gingerisland.IslandWeather.host(player.serverLevel(),pos)
                .map(id -> com.stardew.craft.gingerisland.IslandContext.canModify(player,id)).orElse(false);
    }

    public static boolean canEnter(ServerPlayer player, BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof Camp camp) || !camp.today()
                || !PortEntities.canInteractWithBlock(player, pos,0) || player.isSleeping() || !player.isAlive() || player.isSpectator()
                || com.stardew.craft.player.PassOutService.hasPendingPassOutResult(player.getUUID())
                || !mayManageSite(player,pos)) return false;
        var facing = camp.getBlockState().getValue(FACING);
        var delta = player.position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
        return Math.abs(delta.x * facing.getStepZ() - delta.z * facing.getStepX()) <= .95
                && delta.x * facing.getStepX() + delta.z * facing.getStepZ() >= -.5
                && Math.abs(delta.y) < 1.5;
    }

    @Override public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 0f;
    }

    @Override public void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server) || player.isCreative() || !(player instanceof ServerPlayer sp)
                || !mayManageSite(sp,pos)) return;
        var tool = player.getMainHandItem().getItem();
        if (!(tool instanceof net.minecraft.world.item.TieredItem
                || tool instanceof com.stardew.craft.item.tool.ScytheItem
                || tool instanceof com.stardew.craft.item.tool.HoeItem)) return;
        var main = findMainPos(level,pos,state);
        if (main == null || !(level.getBlockEntity(main) instanceof Camp camp)) return;
        long now = level.getGameTime();
        if (now < camp.nextHit) return;
        camp.nextHit = now + 8;
        camp.health--;
        camp.setChanged();
        level.playSound(null, pos, ModSounds.WEED_CUT.get(), SoundSource.BLOCKS, 1f, 1f);
        if (camp.health <= 0) {
            collapse(server,main);
        }
    }

    public static final class Camp extends BlockEntity {
        private int placedDay = -1;
        private int health = 5;
        private long nextHit;
        public Camp(BlockPos pos, BlockState state) { super(ModBlockEntities.TENT_KIT.get(), pos, state); }
        private boolean today() { return placedDay == StardewTimeManager.get().getAbsoluteDay(); }
        @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
            super.saveAdditional(tag);
            tag.putInt("PlacedDay",placedDay);
            tag.putInt("Health",health);
        }
        @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
            super.load(tag);
            placedDay = tag.getInt("PlacedDay");
            health = tag.contains("Health") ? tag.getInt("Health") : 5;
        }
    }
}
