package com.stardew.craft.statue;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenUncertaintyStatuePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class UncertaintyStatueService {
    public static final int RESPEC_COST = 10_000;
    private static final SkillType[] SDV_SKILL_ORDER = {
        SkillType.FARMING,
        SkillType.MINING,
        SkillType.FORAGING,
        SkillType.FISHING,
        SkillType.COMBAT
    };

    public static final int ACTION_CANCEL = 0;
    public static final int ACTION_CONFIRM = 1;
    public static final int ACTION_SELECT_SKILL = 2;

    private record Offer(net.minecraft.core.GlobalPos main, BlockPos clicked, boolean choosing) {}
    private static final java.util.Map<ServerPlayer, Offer> offers = new java.util.WeakHashMap<>();

    private UncertaintyStatueService() {
    }

    public static void open(ServerPlayer player, Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return;
        }
        BlockPos mainPos = normalizeMainPos(serverLevel, pos, state);
        if (mainPos == null) {
            return;
        }

        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data == null) {
            return;
        }

        offers.remove(player);
        if (player.isSpectator() || !player.isAlive()) return;
        if (eligibleSkills(data).isEmpty()) {
            PacketDistributor.sendToPlayer(player, new OpenUncertaintyStatuePayload(mainPos, OpenUncertaintyStatuePayload.MODE_EXAMINE, List.of()));
            return;
        }
        offers.put(player, new Offer(net.minecraft.core.GlobalPos.of(level.dimension(), mainPos), pos.immutable(), false));
        PacketDistributor.sendToPlayer(player, OpenUncertaintyStatuePayload.confirm(mainPos));
    }

    public static void handleResponse(ServerPlayer player, BlockPos pos, int action, int skillId) {
        Offer offer = offers.remove(player);
        if (action == ACTION_CANCEL || offer == null) return;
        var level = player.serverLevel();
        if (!player.isAlive() || player.isSpectator() || level.dimension() != offer.main().dimension()
                || !offer.main().pos().equals(pos) || !PortEntities.canInteractWithBlock(player, offer.clicked(), 0)
                || !pos.equals(normalizeMainPos(level, offer.clicked(), level.getBlockState(offer.clicked())))) return;

        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data == null) {
            return;
        }

        if (action == ACTION_CONFIRM && !offer.choosing()) {
            if (PlayerStardewDataAPI.getMoney(player) < RESPEC_COST) {
                showDialogue(player, "stardewcraft.uncertainty_statue.not_enough_money");
                return;
            }
            offers.put(player, new Offer(offer.main(), offer.clicked(), true));
            PacketDistributor.sendToPlayer(player, OpenUncertaintyStatuePayload.skillSelect(pos, eligibleSkills(data)));
            return;
        }

        if (action == ACTION_SELECT_SKILL && offer.choosing()) {
            SkillType skill = skillById(skillId);
            if (skill == null) {
                return;
            }
            if (!data.canRespecProfessions(skill)) {
                showDialogue(player, "stardewcraft.uncertainty_statue.already");
                return;
            }
            if (!PlayerStardewDataAPI.removeMoney(player, RESPEC_COST)) {
                showDialogue(player, "stardewcraft.uncertainty_statue.not_enough_money");
                return;
            }
            if (PlayerStardewDataAPI.respecProfessionsForSkill(player, skill)) {
                showDialogue(player, "stardewcraft.uncertainty_statue.finished");
                playDogBarks(player, pos);
            }
        }
    }

    private static BlockPos normalizeMainPos(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ModBlocks.UNCERTAINTY_STATUE.get())) {
            return null;
        }
        if (state.getBlock() instanceof MapDecorStaticBlock decor) {
            return decor.findMainPos(level, pos, state);
        }
        return pos;
    }

    private static List<SkillType> eligibleSkills(PlayerStardewData data) {
        List<SkillType> skills = new ArrayList<>();
        for (SkillType skill : SDV_SKILL_ORDER) {
            if (data.canRespecProfessions(skill)) {
                skills.add(skill);
            }
        }
        return skills;
    }

    private static SkillType skillById(int skillId) {
        for (SkillType skill : SkillType.values()) {
            if (skill.getId() == skillId) {
                return skill;
            }
        }
        return null;
    }

    private static void showDialogue(ServerPlayer player, String translationKey) {
        ObjectDialogueService.show(player, translationKey);
    }

    private static void playDogBarks(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        Runnable bark = () -> level.playSound(null, pos, ModSounds.DOG_BARK.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        com.stardew.craft.time.StardewSimulationTaskScheduler.schedule(level, 6, bark);
        com.stardew.craft.time.StardewSimulationTaskScheduler.schedule(level, 18, bark);
    }
}
