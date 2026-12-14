package com.stardew.craft.block.mastery;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.blockentity.MasteryStatueBlockEntity;
import com.stardew.craft.mastery.MasteryBuffLifecycle;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.network.payload.OpenDwarfStatueChoicePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 挖矿精通奖励 — Statue of the Dwarf King。
 * 严格按 SDV Object.cs:3965-3982 + ChooseFromIconsMenu.cs:118-145 实现：
 *  - 要求 Mining Mastery ≥ 1
 *  - 已有任意 dwarf_statue_* buff 时 → shake + cancel 音
 *  - 否则按 Utility.CreateRandom(DaysPlayed*77, uniqueIDForThisGame) 选 2 个不同的 icon ∈ [0..4]
 *  - 发包到客户端打开 DwarfStatueChoiceScreen，让玩家点击其一应用 dwarf_statue_<chosen>
 */
@SuppressWarnings("null")
public class StatueOfDwarfKingBlock extends TallMasteryBlock implements EntityBlock {
    public StatueOfDwarfKingBlock(Properties properties) {
        super(properties, "stardewcraft:block/mastery/statue_of_dwarf_king", Direction.NORTH);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (state.getValue(PART) == Part.EXTENSION) return null;
        return new MasteryStatueBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.MAIN) return;
        if (placer instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof MasteryStatueBlockEntity statue) {
            statue.setOwner(sp);
        }
    }

    private record Offer(GlobalPos source, int day, int first, int second) {}
    private static final Map<ServerPlayer, Offer> offers = new WeakHashMap<>();

    public static void choose(ServerPlayer player, int icon) {
        Offer offer = offers.get(player);
        if (offer == null || (icon != offer.first() && icon != offer.second())) return;
        offers.remove(player);
        int today = StardewTimeManager.get().getAbsoluteDay();
        var level = player.serverLevel();
        var pos = offer.source().pos();
        var data = PlayerDataManager.getPlayerData(player);
        if (offer.day() != today || offer.source().dimension() != level.dimension()
                || !(level.getBlockState(pos).getBlock() instanceof StatueOfDwarfKingBlock)
                || !(PortEntities.canInteractWithBlock(player, pos, 0) || PortEntities.canInteractWithBlock(player, pos.above(), 0))
                || !player.isAlive() || player.isSpectator()
                || !data.hasClaimedMasteryReward(SkillType.MINING)
                || data.getDwarfStatueDay() == today || MasteryBuffLifecycle.hasDwarfBuff(player)) return;
        if (player.addEffect(new MobEffectInstance(MasteryBuffLifecycle.DWARF_BUFFS.get(icon).value(), -1, 0, false, false, true))) {
            data.setDwarfStatueDay(today);
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + 1.25, pos.getZ() + .5, 12, .26, .25, .26, .018);
        }
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART) == Part.EXTENSION) {
            pos = TallMasteryBlock.getMainPos(pos, state);
            state = level.getBlockState(pos);
        }

        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;

        PlayerStardewData data = PlayerDataManager.getPlayerData(sp);
        if (data == null) return InteractionResult.SUCCESS;

        // Mastery 校验
        if (!data.hasClaimedMasteryReward(SkillType.MINING)) {
            sp.displayClientMessage(Component.translatable("stardewcraft.mastery.statue.requirement"), true);
            level.playSound(null, pos, ModSounds.CANCEL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS;
        }

        int today = StardewTimeManager.get().getAbsoluteDay();
        if (data.getDwarfStatueDay() == today || MasteryBuffLifecycle.hasDwarfBuff(sp)) {
            level.playSound(null, pos, ModSounds.CANCEL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS;
        }

        var random = StardewDeterministicRandom.createFromDoubles(today * 77L, sp.server.overworld().getSeed(), 0, 0, 0);
        int icon1 = random.nextInt(5);
        int icon2;
        do { icon2 = random.nextInt(5); } while (icon2 == icon1);
        offers.put(sp, new Offer(GlobalPos.of(level.dimension(), pos.immutable()), today, icon1, icon2));
        PacketDistributor.sendToPlayer(sp, new OpenDwarfStatueChoicePayload(icon1, icon2));
        return InteractionResult.SUCCESS;
    }
}
