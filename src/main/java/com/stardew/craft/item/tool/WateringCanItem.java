package com.stardew.craft.item.tool;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.gingerisland.SandDuggy;
import com.stardew.craft.item.IStardewItem;
import com.stardew.craft.api.v1.agriculture.StardewCropRuntime;
import com.stardew.craft.api.v1.agriculture.StardewCropState;
import com.stardew.craft.block.crop.DeadCropBlock;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.context.UseOnContext;
import javax.annotation.Nonnull;

public class WateringCanItem extends Item implements IStardewItem {

    // 0.35s @ 20tps
    private static final int WATERING_COOLDOWN_TICKS = 7;
    private static final int REFILL_TICKS = 20;
    private static final String TAG_ACTION = "StardewAction";
    private static final String PAUSED_AT = "WateringChargePausedAt";
    private static final String PAUSED_TICKS = "WateringChargePausedTicks";
    private static final int ACTION_WATER = 1;
    private static final int ACTION_REFILL = 2;

    public enum Tier {
        STARTER(40, 0),
        COPPER(55, 1),
        STEEL(70, 2),
        GOLD(85, 3),
        IRIDIUM(100, 4);

        final int capacity;
        final int maxChargeLevel;

        Tier(int capacity, int maxChargeLevel) {
            this.capacity = capacity;
            this.maxChargeLevel = maxChargeLevel;
        }

        public int getCapacity() {
            return capacity;
        }

        public int getMaxChargeLevel() {
            return maxChargeLevel;
        }
    }

    private final Tier tier;

    public WateringCanItem(Tier tier, Properties properties) {
        // 设置最大耐久度为容量
        super(properties.durability(tier.capacity).setNoRepair());
        this.tier = tier;
    }
    
    @Override
    @SuppressWarnings("null")
    public InteractionResult useOn(@Nonnull UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null) {
            if (player.getCooldowns().isOnCooldown(this)) {
                return InteractionResult.FAIL;
            }
            @Nonnull Level level = context.getLevel();
            @Nonnull ItemStack stack = context.getItemInHand();
            @Nonnull InteractionHand hand = context.getHand();

            // 对着水/水炼药锅右键：优先进入“汲水蓄力”
            // 注意：UseOnContext 的 clickedPos 可能会“穿透流体”命中后方方块，因此这里用 POV 射线重新确认。
            BlockHitResult povHit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
            if (povHit.getType() == HitResult.Type.BLOCK) {
                @Nonnull BlockPos pos = povHit.getBlockPos();
                if (canRefillFrom(level, pos)) {
                    if (getWater(stack) < tier.capacity) {
                        setAction(stack, ACTION_REFILL);
                        player.startUsingItem(hand);
                        return InteractionResult.CONSUME;
                    }
                    return InteractionResult.FAIL;
                }
            }

            // 兼容：如果确实点到了水炼药锅方块本体（射线没命中到它），也允许汲水
            @Nonnull BlockPos clickedPos = context.getClickedPos();
            if (level.getBlockState(clickedPos).is(Blocks.WATER_CAULDRON) && canRefillFrom(level, clickedPos)) {
                if (getWater(stack) < tier.capacity) {
                    setAction(stack, ACTION_REFILL);
                    player.startUsingItem(hand);
                    return InteractionResult.CONSUME;
                }
                return InteractionResult.FAIL;
            }

            // 其他情况：开始蓄力洒水
            if (getWater(stack) <= 0 && !player.isCreative() && !isBottomless(stack)) {
                if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                    com.stardew.craft.network.payload.HudHintPayload.send(
                            serverPlayer, "stardewcraft.message.tool.empty");
                }
                return InteractionResult.FAIL;
            }

            setAction(stack, ACTION_WATER);
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    public Tier getTier() {

        return tier;
    }

    @Override
    public String getItemTypeKey() {
        return "stardewcraft.type.tool";
    }

    @Override
    public boolean isEnchantable(@Nonnull ItemStack stack) {
        return stack.getMaxStackSize() == 1;
    }

    @Override
    public int getEnchantmentValue() {
        return Math.max(1, (tier.getMaxChargeLevel() + 1) * 5);
    }

    // ================= 使用逻辑 =================

    @Override
    public int getUseDuration(@Nonnull ItemStack stack) {
        return 72000; // 让物品可以一直按着
    }

    @Override
    public UseAnim getUseAnimation(@Nonnull ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    @SuppressWarnings("null")
    public InteractionResultHolder<ItemStack> use(@Nonnull Level level, @Nonnull Player player, @Nonnull InteractionHand hand) {
        @Nonnull ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        
        // 1) 对着水源：优先进入“汲水蓄力”，不允许秒加满。
        BlockHitResult hitResult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hitResult.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hitResult.getBlockPos();
            if (canRefillFrom(level, pos)) {
                if (getWater(stack) < tier.capacity) {
                    setAction(stack, ACTION_REFILL);
                    player.startUsingItem(hand);
                    return InteractionResultHolder.consume(stack);
                }
                return InteractionResultHolder.fail(stack);
            }
        }

        // 2) 没水不能洒水

        if (getWater(stack) <= 0 && !player.isCreative() && !isBottomless(stack)) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                com.stardew.craft.network.payload.HudHintPayload.send(
                        serverPlayer, "stardewcraft.message.tool.empty");
            }
            return InteractionResultHolder.fail(stack);
        }

        // 3) 开始蓄力洒水
        setAction(stack, ACTION_WATER);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    @SuppressWarnings("null")
    public void releaseUsing(@Nonnull ItemStack stack, @Nonnull Level level, @Nonnull LivingEntity entity, int timeCharged) {
        if (!(entity instanceof Player player)) return;

        int action = getAction(stack);
        // 汲水是“按住 1 秒自动完成”，不依赖 release。
        if (action == ACTION_REFILL) {
            clearAction(stack);
            return;
        }

        int useDuration = this.getUseDuration(stack) - timeCharged;
        int heldTicks = effectiveChargeTicks(stack, useDuration);
        int chargeLevel = Math.min(getEffectiveMaxChargeLevel(stack), heldTicks / ticksPerChargeLevel(stack));

        // 获取作用范围
        BlockHitResult hitResult = wateringHit(level, player);
        if (hitResult.getType() == HitResult.Type.BLOCK) {
            @Nonnull BlockPos hitPos = hitResult.getBlockPos();
            hitPos = resolveWateringTarget(level, hitPos);

            List<BlockPos> targetPositions = getAffectedBlocks(level, hitPos, player, chargeLevel);

            // 农场保护：在别人农场上无权操作（温室内部豁免，温室是合法种植区域）。
            // 蓄力流程由 Item.use(air) → startUsingItem 启动，完全绕过 RightClickBlock 事件，
            // 因此在这里按每个目标格过滤，若全部被过滤则提示并返回。
            if (!level.isClientSide && player instanceof ServerPlayer sp
                    && !sp.isCreative()) {
                int before = targetPositions.size();
                targetPositions = new java.util.ArrayList<>(targetPositions);
                targetPositions.removeIf(pos -> {
                    // At the summit a pour produces only fire and steam. No terrain edit is authorized here.
                    if (com.stardew.craft.gingerisland.VolcanoCooling.isSummitLavaSurface(level, pos)) return false;
                    if (SandDuggy.isWateringSurface(level, pos)) return !SandDuggy.canUse(sp);
                    if (!com.stardew.craft.gingerisland.IslandContext.canModifyAt(sp, pos)) return true;
                    if (level.dimension() != ModDimensions.STARDEW_VALLEY) return false;
                    if (level instanceof net.minecraft.server.level.ServerLevel sl
                            && com.stardew.craft.greenhouse.GreenhouseManager.isInGreenhouseInterior(sl, pos)) {
                        return !com.stardew.craft.event.FarmAreaProtectionEvents.canModifyGreenhouseAt(sp, sl, pos);
                    }
                    if (level.getBlockState(pos).getBlock() instanceof com.stardew.craft.block.building.HutchBasinBlock)
                        return com.stardew.craft.event.FarmAreaProtectionEvents.isOnProtectedFarm(sp, pos);
                    var bowlPos = com.stardew.craft.pet.PetBowlBlock.wateringTarget(level, pos);
                    if (bowlPos != null) {
                        var record = com.stardew.craft.pet.PetBowlBuildings.ensure(sp.serverLevel(), bowlPos);
                        return record == null || !com.stardew.craft.building.runtime.BuildingService.canManage(sp, record);
                    }
                    if (com.stardew.craft.gingerisland.VolcanoCooling.acceptsWater(level, pos)) {
                        return com.stardew.craft.event.FarmAreaProtectionEvents.isOnProtectedFarm(sp, pos);
                    }
                    return !com.stardew.craft.event.FarmAreaProtectionEvents.canModifyAt(sp, pos);
                });
                if (targetPositions.isEmpty() && before > 0) {
                    com.stardew.craft.network.payload.HudHintPayload.send(
                            sp, "stardewcraft.farm.build_farm_only");
                    clearAction(stack);
                    return;
                }
            }

            boolean wateredAny = false;

            // 原版 WateringCan.DoFunction：有水即可浇满整片范围，每次使用扣水 = 蓄力等级 + 1（与浇到几格无关）。
            boolean bottomless = isBottomless(stack);
            int waterLeft = (player.isCreative() || bottomless) ? Integer.MAX_VALUE : getWater(stack);
            if (!level.isClientSide
                    && player instanceof ServerPlayer serverPlayer
                    && canWaterAny(level, targetPositions, waterLeft)
                    && !payStamina(serverPlayer, stack, chargeLevel, bottomless)) {
                clearAction(stack);
                return;
            }
            for (BlockPos pos : targetPositions) {
                if (waterLeft <= 0) {
                    break;
                }

                boolean beachPour = SandDuggy.isWateringSurface(level, pos);
                if (beachPour && player instanceof ServerPlayer sp && SandDuggy.canUse(sp)) {
                    SandDuggy.hit(sp, pos);
                    var serverLevel = sp.serverLevel();
                    serverLevel.sendParticles(ParticleTypes.SPLASH, pos.getX()+.5, pos.getY()+1.12, pos.getZ()+.5,
                            5, .15, .07, .15, .04);
                }
                if (beachPour || waterTile(level, pos)) {
                    wateredAny = true;

                    // 粒子效果
                    if (level.isClientSide) {
                        for (int i = 0; i < 5; ++i) {
                            @Nonnull ParticleOptions splash = ParticleTypes.SPLASH;
                            level.addParticle(splash, pos.getX() + 0.5, pos.getY() + (level.getBlockState(pos).getBlock() instanceof com.stardew.craft.pet.PetBowlBlock ? .26 : 1), pos.getZ() + 0.5, 0, 0, 0);
                        }
                    }
                }
            }

            if (wateredAny) {
                // 扣水
                if (!player.isCreative() && !bottomless) {
                    setWater(stack, Math.max(0, waterLeft - (chargeLevel + 1)));
                }
                
                // 播放浇水音效
                @Nonnull SoundEvent splashSound = com.stardew.craft.sound.ModSounds.WATERING_CAN.get();
                if (!level.isClientSide) {
                    level.playSound(null, hitPos, splashSound, SoundSource.PLAYERS, 0.7f, 1.0f);
                    com.stardew.craft.network.FarmToolReleasePayload.send(player, player.getUsedItemHand(), this,
                            WATERING_COOLDOWN_TICKS, heldTicks);
                }

                if (level.isClientSide) {
                    FarmToolRelease.start(player, player.getUsedItemHand(), this, WATERING_COOLDOWN_TICKS, heldTicks);
                }

                // 洒水后增加一个很短的冷却，期间不得再次洒水
                player.getCooldowns().addCooldown(this, WATERING_COOLDOWN_TICKS);
            }
        }

        clearAction(stack);
    }
    

    // ================= 核心逻辑 =================

    @Override
    @SuppressWarnings("null")
    public void onUseTick(@Nonnull Level level, @Nonnull LivingEntity livingEntity, @Nonnull ItemStack stack, int remainingUseDuration) {
        if (!(livingEntity instanceof Player player)) return;

        int usedTicks = getUseDuration(stack) - remainingUseDuration;

        int action = getAction(stack);
        if (action == ACTION_REFILL) {
            // 汲水：按住约 1 秒后才装满；中途松开即打断不生效
            if (!level.isClientSide && usedTicks >= REFILL_TICKS) {
                BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    @Nonnull BlockPos pos = hit.getBlockPos();
                    if (canRefillFrom(level, pos)) {
                        if (getWater(stack) < tier.capacity) {
                            setWater(stack, tier.capacity);
                            @Nonnull SoundEvent fillSound = com.stardew.craft.sound.ModSounds.GLUG.get();
                            level.playSound(null, player.getX(), player.getY(), player.getZ(), fillSound, SoundSource.PLAYERS, 1.0F, 1.0F);
                        }
                    }
                }

                clearAction(stack);
                player.stopUsingItem();
            }
            return;
        }
        
        if (player instanceof ServerPlayer serverPlayer) {
            updateChargePause(stack, usedTicks, PlayerStardewDataAPI.getEnergy(serverPlayer) < 1 && !player.isCreative());
        }
        int charge = getChargeLevel(stack, usedTicks);
        if (!level.isClientSide && charge > getChargeLevel(stack, Math.max(0, usedTicks - 1))) {
            // Farmer.toolPowerIncrease seeds one base note from the day and position, then rises a semitone per tier.
            var rng = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(
                    com.stardew.craft.time.StardewTimeManager.get().getCurrentDay(),
                    player.getX() * 64000, player.getZ() * 64, 0, 0);
            float pitch = (float) Math.pow(2, (rng.nextInt(4) + charge) / 12.0);
            level.playSound(null, player.blockPosition(), com.stardew.craft.sound.ModSounds.TOOL_CHARGE.get(),
                    SoundSource.PLAYERS, 1, pitch);
        }
    }

    /** First visible solid or waterable lava surface, shared by aiming and release. */
    public static BlockHitResult wateringHit(Level level, Player player) {
        BlockHitResult hitResult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        // Lava is non-solid: use the fluid ray only for an eligible volcano surface.
        BlockHitResult fluidHit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (fluidHit.getType() == HitResult.Type.BLOCK
                && com.stardew.craft.gingerisland.VolcanoCooling.acceptsWater(level, fluidHit.getBlockPos())
                && (hitResult.getType() != HitResult.Type.BLOCK
                    || fluidHit.getLocation().distanceToSqr(player.getEyePosition()) <= hitResult.getLocation().distanceToSqr(player.getEyePosition()))) {
            hitResult = fluidHit;
        }
        return hitResult;
    }

    public int getChargeLevel(int ticksUsed) {
        return getChargeLevel(ItemStack.EMPTY, ticksUsed);
    }

    public int getChargeLevel(ItemStack stack, int ticksUsed) {
        return Math.min(getEffectiveMaxChargeLevel(stack), effectiveChargeTicks(stack, ticksUsed) / ticksPerChargeLevel(stack));
    }

    public static int ticksPerChargeLevel(ItemStack stack) {
        return StardewEnchantments.has(stack, StardewEnchantments.SWIFT) ? 8 : 12;
    }

    public static int effectiveChargeTicks(ItemStack stack, int ticksUsed) {
        var data = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (data.contains(PAUSED_AT) || data.contains(PAUSED_TICKS)) {
            var tag = data.copyTag();
            if (tag.contains(PAUSED_AT)) ticksUsed = Math.min(ticksUsed, tag.getInt(PAUSED_AT));
            ticksUsed -= tag.getInt(PAUSED_TICKS);
        }
        return Math.max(0, ticksUsed);
    }

    public int getEffectiveMaxChargeLevel(ItemStack stack) {
        int maxChargeLevel = tier.maxChargeLevel;
        if (StardewEnchantments.has(stack, StardewEnchantments.EXPANSIVE)) {
            maxChargeLevel = Math.min(5, maxChargeLevel + 1);
        }
        return maxChargeLevel;
    }

    private static boolean canWaterAny(Level level, List<BlockPos> positions, int waterLeft) {
        if (waterLeft <= 0) {
            return false;
        }
        for (BlockPos pos : positions) {
            if (level.getBlockState(pos).getBlock() instanceof com.stardew.craft.block.building.HutchBasinBlock) return true;
            if (SandDuggy.isWateringSurface(level, pos) || level.getBlockState(pos).getBlock() instanceof FarmBlock || com.stardew.craft.pet.PetBowlBlock.wateringTarget(level, pos) != null
                    || com.stardew.craft.gingerisland.VolcanoCooling.acceptsWater(level, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean payStamina(
            ServerPlayer player,
            ItemStack stack,
            int chargeLevel,
            boolean ignored
    ) {
        if (player.isCreative()
                || (player.level().dimension() != ModDimensions.STARDEW_VALLEY && player.level().dimension() != com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION
                        && !ModDimensions.isCaldera(player.level().dimension()))
                || StardewEnchantments.has(stack, StardewEnchantments.EFFICIENT)) {
            return true;
        }
        int farmingLevel = PlayerStardewDataAPI.getSkillLevel(player, SkillType.FARMING);
        float cost = Math.max(0.0F, 2.0F * (chargeLevel + 1) - farmingLevel * 0.1F);
        return PlayerStardewDataAPI.consumeEnergyOrNotify(player, cost);
    }


    /**
     * 执行浇水逻辑
     */
    @SuppressWarnings("null")
    private boolean waterTile(@Nonnull Level level, @Nonnull BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof com.stardew.craft.block.building.HutchBasinBlock) {
            if (!level.isClientSide) level.setBlock(pos, state.setValue(com.stardew.craft.block.building.HutchBasinBlock.FILLED, true), 3);
            return true;
        }
        if (com.stardew.craft.pet.PetBowlBlock.water(level, pos)) return true;
        if (com.stardew.craft.gingerisland.VolcanoCooling.water(level, pos)) return true;
        
        // 1. 耕地
        if (state.getBlock() instanceof FarmBlock) {
            int moisture = state.getValue(FarmBlock.MOISTURE);
            if (moisture < 7) {
                if (!level.isClientSide) {
                    level.setBlock(pos, state.setValue(FarmBlock.MOISTURE, 7), 3);
                }
                return true;
            }
            // 已经是湿的也可以视为“浇到了”，为了视觉反馈一致性
            return true; 
        }
        
        // 2. 将泥土变成耕地？ 不，那是锄头的功能。
        // 水壶只能让耕地变湿。
        
        return false;
    }

    /**
     * 根据蓄力等级和朝向计算受影响的方块列表
     */
    @SuppressWarnings("null")
    public List<BlockPos> getAffectedBlocks(@Nonnull Level level, @Nonnull BlockPos startPos,
                                            @Nonnull Player player, int chargeLevel) {
        startPos = resolveWateringTarget(level, startPos);
        // Aiming along the beach selects the lane. Charge determines how far the water travels.
        if (SandDuggy.isWateringSurface(level, startPos) && !SandDuggy.withinToolReach(player, startPos)
                && Math.abs(player.getY() - (startPos.getY() + 1)) <= 1.5) {
            startPos = new BlockPos(player.getBlockX() + Integer.signum(startPos.getX() - player.getBlockX()),
                    startPos.getY(), player.getBlockZ() + Integer.signum(startPos.getZ() - player.getBlockZ()));
        }

        List<BlockPos> list = new ArrayList<>();
        Direction facing = player.getDirection();
        
        // 0级 (1x1)
        if (chargeLevel == 0) {
            list.add(startPos);
        } else if (chargeLevel == 1) { // 铜 (1x3 直线)
            for (int i = 0; i < 3; i++) {
                list.add(startPos.relative(facing, i));
            }
        } else if (chargeLevel == 2) { // 铁 (1x5 直线)
            for (int i = 0; i < 5; i++) {
                list.add(startPos.relative(facing, i));
            }
        } else if (chargeLevel == 3) { // 金 (3x3 区域)
            // 中心是 startPos 往前方偏移 1 格
            BlockPos center = startPos.relative(facing, 1);
            // 遍历 3x3
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    // 只添加同一Y平面上的方块
                    BlockPos target = center.offset(x, 0, z);
                    if (target.getY() == startPos.getY()) {
                        list.add(target);
                    }
                }
            }
        } else if (chargeLevel == 4) { // 铱 (3x6 区域)
            // 3x6 = 3宽 6长
            // 宽度方向
            Direction right = facing.getClockWise();
            Direction left = facing.getCounterClockWise();
            
            for (int forward = 0; forward < 6; forward++) {
                BlockPos base = startPos.relative(facing, forward);
                
                // 确保base在同一Y平面 (relative通常不会改变Y，除非facing是上下，但玩家通常水平操作)
                if (base.getY() != startPos.getY()) continue;
                
                list.add(base); // 中间
                
                BlockPos rPos = base.relative(right);
                if (rPos.getY() == startPos.getY()) list.add(rPos);
                
                BlockPos lPos = base.relative(left);
                if (lPos.getY() == startPos.getY()) list.add(lPos);
            }
        } else if (chargeLevel >= 5) { // Expansive (5x5，原版以目标格朝前 2 格为中心)
            BlockPos center5 = startPos.relative(facing, 2);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    list.add(center5.offset(dx, 0, dz));
                }
            }
        } else {
            // 默认 fallback
            list.add(startPos);
        }
        
        list.replaceAll(pos -> resolveWateringTarget(level, pos));
        list = new ArrayList<>(new java.util.LinkedHashSet<>(list));

        if (!SandDuggy.withinToolReach(player, startPos))
            list.removeIf(pos -> SandDuggy.isHole(level, pos));

        // 过滤被阻挡的方块
        // 规则：如果耕地上方有方块且有碰撞体积（如石头、栅栏），则不能浇水
        // 排除：作物（stardew crop）和空气没有碰撞体积，可以浇水
        list.removeIf(pos -> {
             if (level.getBlockState(pos).getBlock()
                     instanceof com.stardew.craft.block.utility.GardenPotBlock) {
                 return false;
             }
             BlockPos abovePos = pos.above();
             BlockState aboveState = level.getBlockState(abovePos);
               // 作物长在耕地上时不应当阻挡洒水/预览
               if (StardewCropRuntime.inspect(level, abovePos) != null) return false;
               if (aboveState.getBlock() instanceof com.stardew.craft.block.crop.DeadCropBlock) return false;
             return !aboveState.getCollisionShape(level, abovePos).isEmpty();
        });

        return list;
    }

    private static BlockPos resolveWateringTarget(Level level, BlockPos pos) {
        if (level.getBlockState(pos.above()).getBlock() instanceof com.stardew.craft.block.building.HutchBasinBlock) return pos.above();
        var bowl = com.stardew.craft.pet.PetBowlBlock.wateringTarget(level, pos);
        if (bowl != null) return bowl;
        if (level.getBlockState(pos).getBlock() instanceof FarmBlock || com.stardew.craft.pet.PetBowlBlock.wateringTarget(level, pos) != null) {
            return pos;
        }

        BlockPos below = pos.below();
        if (level.getBlockState(below).getBlock() instanceof FarmBlock) {
            return below;
        }

        BlockState state = level.getBlockState(pos);
        StardewCropState crop = StardewCropRuntime.inspect(level, pos);
        if (crop != null && !crop.soilPositions().isEmpty()) {
            for (BlockPos soilPos : crop.soilPositions()) {
                if (level.getBlockState(soilPos).getBlock() instanceof FarmBlock) {
                    return soilPos;
                }
            }
        }
        if (state.getBlock() instanceof DeadCropBlock) {
            BlockPos cursor = below;
            for (int i = 0; i < 3; i++) {
                BlockState cursorState = level.getBlockState(cursor);
                if (cursorState.getBlock() instanceof FarmBlock) {
                    return cursor;
                }
                if (!(cursorState.getBlock() instanceof DeadCropBlock)) {
                    break;
                }
                cursor = cursor.below();
            }
        }

        return pos;
    }

    // ================= 水量/耐久显示 =================

    public int getWater(ItemStack stack) {
        if (isBottomless(stack)) {
            return tier.capacity;
        }
        // 由于耐久度是反着来的 (Damage 0 = Full, Damage Max = Empty)
        // Water = MaxDamage - Damage
        return stack.getMaxDamage() - stack.getDamageValue();
    }

    public void setWater(ItemStack stack, int amount) {
        if (isBottomless(stack)) {
            stack.setDamageValue(0);
            return;
        }
        // Damage = MaxDamage - Water
        int damage = stack.getMaxDamage() - amount;
        stack.setDamageValue(damage);
    }

    public boolean isBottomless(ItemStack stack) {
        return StardewEnchantments.has(stack, StardewEnchantments.BOTTOMLESS);
    }

    @Override
    public boolean isBarVisible(@Nonnull ItemStack stack) {
        // 即使是满水也要显示蓄水条
        return true;
    }
    
    @Override
    public int getBarColor(@Nonnull ItemStack stack) {
        if (isBottomless(stack)) {
            return 0xC060FF;
        }
        return 0x44AAFF; 
    }

    @Override
    public int getBarWidth(@Nonnull ItemStack stack) {
        if (isBottomless(stack)) {
            return 13;
        }
        return super.getBarWidth(stack);
    }
    
    // 即使是满的也始终显示条，或者仅在不满时显示？原版逻辑是 stack.isDamaged() 才显示。
    // 这意味着满水时不显示条，用了一次显示一点点空。符合逻辑。

    @Override
    @SuppressWarnings("null")
    public void appendHoverText(@Nonnull ItemStack stack, @javax.annotation.Nullable Level level,
                                @Nonnull List<Component> tooltipComponents, @Nonnull TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, level, tooltipComponents, tooltipFlag);
    }

    @SuppressWarnings("null")
    private static boolean canRefillFrom(@Nonnull Level level, @Nonnull BlockPos pos) {
        var block = level.getBlockState(pos);
        boolean water = block.getFluidState().is(FluidTags.WATER) || block.is(Blocks.WATER_CAULDRON)
                || block.getBlock() instanceof com.stardew.craft.block.decor.ReservoirBlock;
        return water && com.stardew.craft.gingerisland.VolcanoPassages.allowsWaterRefill(level, pos);
    }

    @SuppressWarnings("null")
    public static boolean isRefilling(ItemStack stack) {
        return getAction(stack) == ACTION_REFILL;
    }

    /** Only the transitions change the stack, so a long exhausted hold sends no repeated inventory updates. */
    private static void updateChargePause(ItemStack stack, int usedTicks, boolean pause) {
        var data = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (data.contains(PAUSED_AT) == pause) return;
        var tag = data.copyTag();
        int elapsed = Math.max(0, usedTicks - 1);
        if (pause) tag.putInt(PAUSED_AT, elapsed);
        else {
            tag.putInt(PAUSED_TICKS, tag.getInt(PAUSED_TICKS) + elapsed - tag.getInt(PAUSED_AT));
            tag.remove(PAUSED_AT);
        }
        PortItemData.set(stack, DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static int getAction(@Nonnull ItemStack stack) {
        return PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getInt(TAG_ACTION);
    }

    @SuppressWarnings("null")
    private static void setAction(@Nonnull ItemStack stack, int action) {
        var current = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        current.remove(PAUSED_AT);
        current.remove(PAUSED_TICKS);
        current.putInt(TAG_ACTION, action);
        PortItemData.set(stack, DataComponents.CUSTOM_DATA, CustomData.of(current));
    }

    @SuppressWarnings("null")
    private static void clearAction(@Nonnull ItemStack stack) {
        var current = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        current.remove(TAG_ACTION);
        current.remove(PAUSED_AT);
        current.remove(PAUSED_TICKS);
        PortItemData.set(stack, DataComponents.CUSTOM_DATA, CustomData.of(current));
    }
}
