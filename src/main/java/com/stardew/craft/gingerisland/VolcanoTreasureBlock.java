package com.stardew.craft.gingerisland;

import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.forge.ForgeRuleService;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class VolcanoTreasureBlock extends Block implements EntityBlock, PortBlockInteraction {
    public static final BooleanProperty RARE = BooleanProperty.create("rare");
    public static final BooleanProperty OPENED = BooleanProperty.create("opened");
    public static final BooleanProperty SUMMIT = BooleanProperty.create("summit");
    public static final String PERSONAL_REWARD = "CalderaTreasure";
    private static final VoxelShape RARE_SHAPE = Block.box(1, 0, 2, 15, 15, 14);
    private static final VoxelShape NORMAL_SHAPE = Block.box(1, 0, 2, 15, 13, 14);

    public VolcanoTreasureBlock(Properties props) {
        super(props.dynamicShape());
        registerDefaultState(defaultBlockState().setValue(RARE,false).setValue(OPENED,false).setValue(SUMMIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(RARE,OPENED,SUMMIT); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SUMMIT) && context instanceof EntityCollisionContext entity
                && entity.getEntity() instanceof Player player) {
            boolean collected = player instanceof ServerPlayer server
                    ? PlayerDataManager.getPlayerData(server).hasMailFlag(PERSONAL_REWARD)
                    : player.isLocalPlayer() && com.stardew.craft.client.ClientPlayerDataCache.hasMailFlag(PERSONAL_REWARD);
            if (collected) return Shapes.empty();
        }
        return state.getValue(RARE) ? RARE_SHAPE : NORMAL_SHAPE;
    }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Treasure(pos,state); }
    private static ItemStack item(String id, int count) {
        var key = new ResourceLocation("stardewcraft", id);
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(key).orElseThrow(() -> new IllegalStateException("Missing volcano prize " + key)), count);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player visitor, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(visitor instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()
                || !(level.getBlockEntity(pos) instanceof Treasure treasure)) return InteractionResult.PASS;
        if (state.getValue(SUMMIT)) {
            var data = PlayerDataManager.getPlayerData(player);
            if (data.hasMailFlag(PERSONAL_REWARD)) return InteractionResult.PASS;
            if (!player.getInventory().add(item("prismatic_shard", 1))) {
                HudHintPayload.send(player, "stardewcraft.animal.produce.inventory_full");
                return InteractionResult.CONSUME;
            }
            data.addMailFlag(PERSONAL_REWARD);
            player.inventoryMenu.broadcastChanges();
            PlayerDataEventHandler.syncPlayerData(player,data);
        } else {
            if (state.getValue(OPENED) || !IslandContext.canModifyAt(player,pos)) return InteractionResult.PASS;
            treasure.prepare(player, VolcanoPassages.floorAt(player.serverLevel(),pos), StardewTimeManager.get().getAbsoluteDay());
            var preparedState = treasure.getBlockState();
            level.setBlock(pos, preparedState.setValue(OPENED, true), Block.UPDATE_CLIENTS);
            var farm = IslandContext.farmInstance(level, pos);
            if (farm.isPresent() && treasure.items.stream().anyMatch(stack -> !stack.isEmpty())) {
                String key = preparedState.getValue(RARE) ? "VolcanoRareChest" : "VolcanoNormalChest";
                WalnutDebris.limitedReward(player.serverLevel(), pos.above(), farm, key, 1);
            }
            for (var stack : treasure.items) if (!stack.isEmpty()) Block.popResource(level,pos.above(),stack);
            treasure.items.clear();
            treasure.setChanged();
        }
        level.playSound(null,pos,ModSounds.OPENBOX.get(), SoundSource.BLOCKS,1,1);
        return InteractionResult.CONSUME;
    }

    public static final class Treasure extends BlockEntity {
        private final NonNullList<ItemStack> items = NonNullList.withSize(2,ItemStack.EMPTY);
        private boolean prepared;
        private Integer chestSeed;
        public Treasure(BlockPos pos, BlockState state) { super(ModBlockEntities.VOLCANO_TREASURE.get(),pos,state); }
        void newDay(ServerPlayer farmer, int floor, int day, Integer nextSeed) {
            if (!(getLevel() instanceof ServerLevel level) || getBlockState().getValue(SUMMIT)) return;
            chestSeed=nextSeed;
            items.clear();
            prepared=false;
            level.setBlock(worldPosition,getBlockState().setValue(OPENED,false),Block.UPDATE_CLIENTS);
            prepare(farmer, floor, day);
        }
        private void prepare(ServerPlayer farmer, int floor, int day) {
            if (!(getLevel() instanceof ServerLevel level) || prepared || getBlockState().getValue(SUMMIT)) return;
            // Daily set pieces store the original chest seed; older baked rooms keep their coordinate-based stream.
            var offset = IslandInstanceSlots.translation(level,worldPosition);
            var random = (chestSeed != null ? StardewDeterministicRandom.createFromDoubles(chestSeed,0,0,0,0)
                    : StardewDeterministicRandom.create((long) day * (floor + 1), floor * 5152L,
                    IslandInstanceSlots.generationSeed(level, worldPosition) / 2,
                    worldPosition.getX() - offset.getX(), worldPosition.getZ() - offset.getZ())).asMinecraftSource();
            var farmers = VolcanoPassages.onlineFarmers(level, worldPosition);
            float luck = (float)farmers.stream().mapToInt(PlayerStardewDataAPI::getLuckLevel).average().orElse(0) * .035f
                    + (float)farmers.stream().mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0) / 2f;
            boolean rare = random.nextDouble() < (floor == 9 ? .5f : .1f) + luck;
            var farm = VolcanoPassages.owner(level, worldPosition);
            boolean coconut = GoldenWalnutData.firstCoconutOpened(farmer.server, farm);
            int index;
            do { index = random.nextInt(rare ? 9 : 7); } while (!coconut && index == (rare ? 3 : 1));
            if (rare || level.random.nextBoolean()) {
                var dayAccepted = farm.map(id -> com.stardew.craft.specialorder.QiChallengeBeans.islandDropOrder(level,id))
                        .orElseGet(java.util.OptionalInt::empty);
                if (dayAccepted.isPresent()) {
                    var beans = item("qi_bean", rare ? random.nextInt(4,6) : random.nextInt(2,6));
                    com.stardew.craft.specialorder.QiChallengeBeans.stamp(beans,farm.orElseThrow(),dayAccepted.getAsInt());
                    items.set(1,beans);
                } else if ((farm.isEmpty() || farmers.contains(farmer))
                        && PlayerStardewDataAPI.isSpecialOrderRuleActive(farmer,"DROP_QI_BEANS")) {
                    items.set(1,com.stardew.craft.specialorder.QiChallengeBeans.beanStack(farmer,
                            rare ? random.nextInt(4,6) : random.nextInt(2,6)));
                }
            }
            items.set(0, rare ? switch (index) {
                case 0 -> item("cinder_shard",10);
                case 1 -> item("mermaid_boots",1);
                case 2 -> item("dragonscale_boots",1);
                case 3 -> item("golden_coconut",3);
                case 4 -> item("phoenix_ring",1);
                case 5 -> item("hot_java_ring",1);
                case 6 -> prizeWeapon(random,true);
                case 7 -> new ItemStack(com.stardew.craft.item.ModItems.DELUXE_PIRATE_HAT.get());
                default -> item("ostrich_egg",1);
            } : switch (index) {
                case 0 -> item("cinder_shard",3);
                case 1 -> item("golden_coconut",1);
                case 2 -> item("taro_tuber",8);
                case 3 -> item("pineapple_seeds",5);
                case 4 -> item("protection_ring",1);
                case 5 -> item("soul_sapper_ring",1);
                default -> prizeWeapon(random,false);
            });
            prepared = true;
            level.setBlock(worldPosition,getBlockState().setValue(RARE,rare),Block.UPDATE_CLIENTS);
            setChanged();
        }
        private static ItemStack prizeWeapon(net.minecraft.util.RandomSource random, boolean rare) {
            String[] names = rare ? new String[]{"dragontooth_cutlass","dragontooth_club","dragontooth_shiv"}
                    : new String[]{"dwarf_sword","dwarf_hammer","dwarf_dagger"};
            return ForgeRuleService.rollFreshWeapon(item(names[random.nextInt(names.length)],1),random);
        }
        @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
            super.saveAdditional(tag);
            if (chestSeed!=null) tag.putInt("VolcanoChestSeed",chestSeed);
            tag.putBoolean("Prepared",prepared);
            ContainerHelper.saveAllItems(tag,items);
        }
        @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
            super.load(tag);
            chestSeed = tag.contains("VolcanoChestSeed") ? tag.getInt("VolcanoChestSeed") : null;
            prepared=tag.getBoolean("Prepared");
            items.clear();
            ContainerHelper.loadAllItems(tag,items);
        }
    }
}
