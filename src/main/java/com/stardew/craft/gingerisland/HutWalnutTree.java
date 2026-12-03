package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class HutWalnutTree {
    public static final BlockPos ROOT = new BlockPos(232, 48, 1822);
    private static final ResourceLocation FIT = new ResourceLocation("stardewcraft:hut_walnut_tree");
    private static net.minecraft.world.level.block.state.BlockState palm(PiratePartyPalm.Section section) {
        return ModBlocks.PIRATE_PARTY_PALM.get().defaultBlockState().setValue(PiratePartyPalm.SECTION, section);
    }
    private HutWalnutTree() {}

    /** Both building variants use the same seedling at the heart of a ring of rosettes.
     * Keep that undergrowth and use the project's complete tropical leaf model above the trunk. */
    static void fit(ServerLevel level) { fit(level,BlockPos.ZERO); }
    static void fit(ServerLevel level, BlockPos offset) {
        var root = ROOT.offset(offset);
        if (!VolcanoPassages.portalWorld(level) || !HutFirstParrot.scene(level,offset)) return;
        var storage = level.getServer().getCommandStorage();
        var key = FIT;
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var host = HutFirstParrot.owner(level,offset);
            if (host.isEmpty()) return;
            key = FIT.withSuffix("/" + host.get());
        }
        var receipt = storage.get(key);
        if (receipt.getInt("Version") >= 3) return;
        var original = GingerIslandBlocks.get("ginger_island_blue_spiky_seedling").defaultBlockState()
                .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var top = root.above(2);
        if (!level.getBlockState(root.below()).is(ModBlocks.PALM_PLANKS.get())) return;
        for (int y = 0; y < 3; y++) if (level.getBlockEntity(root.above(y)) != null) return;
        // Upgrade the prior fitted trunk only when all three owned cells still match.
        if (receipt.getInt("Version") == 2) {
            if (!level.getBlockState(root).equals(palm(PiratePartyPalm.Section.TRUNK))
                    || !level.getBlockState(root.above()).equals(palm(PiratePartyPalm.Section.TRUNK))
                    || !level.getBlockState(top).equals(palm(PiratePartyPalm.Section.CROWN))) return;
        } else if (receipt.getBoolean("Installed")) {
            var previousCrown = GingerIslandBlocks.get("ginger_island_broadleaf_rosette").defaultBlockState()
                    .setValue(MapDecorStaticBlock.FACING, Direction.WEST);
            if (!level.getBlockState(root).equals(ModBlocks.PALM_WOOD.get().defaultBlockState())
                    || !level.getBlockState(root.above()).equals(ModBlocks.PALM_WOOD.get().defaultBlockState())
                    || !level.getBlockState(top).equals(previousCrown)) return;
        } else if (!level.getBlockState(root).equals(original) || !level.isEmptyBlock(root.above()) || !level.isEmptyBlock(top)) return;
        level.setBlock(root, palm(PiratePartyPalm.Section.HUT_TRUNK), Block.UPDATE_CLIENTS);
        level.setBlock(root.above(), palm(PiratePartyPalm.Section.HUT_TRUNK), Block.UPDATE_CLIENTS);
        level.setBlock(top, palm(PiratePartyPalm.Section.HUT_CROWN), Block.UPDATE_CLIENTS);
        receipt = receipt.copy();
        receipt.putInt("Version", 3);
        storage.set(key, receipt);
    }

    public static boolean present(Level level) { return present(level,BlockPos.ZERO); }
    public static boolean present(Level level, BlockPos offset) {
        var root = ROOT.offset(offset);
        return VolcanoPassages.portalWorld(level) && level.hasChunkAt(root)
                && level.getBlockState(root).equals(palm(PiratePartyPalm.Section.HUT_TRUNK))
                && level.getBlockState(root.above()).equals(palm(PiratePartyPalm.Section.HUT_TRUNK));
    }

    private static boolean trunk(Level level, BlockPos pos) {
        var offset = IslandInstanceSlots.translation(level,pos);
        var root = ROOT.offset(offset);
        return (root.equals(pos) || root.above().equals(pos)) && present(level,offset);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void strike(PlayerInteractEvent.LeftClickBlock event) {
        if (!trunk(event.getLevel(), event.getPos())) return;
        event.setCanceled(true);
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !HutFirstParrot.inside(player) || !PortEntities.canInteractWithBlock(player, event.getPos(), 0)
                || player.isSpectator() || !player.isAlive() || ServerCutsceneTracker.isActive(player.getUUID())) return;
        var tool = player.getMainHandItem();
        if (!tool.canPerformAction(ToolActions.AXE_DIG) && !tool.canPerformAction(ToolActions.PICKAXE_DIG)) return;
        var level = player.serverLevel();
        var offset = HutFirstParrot.offset(player);
        var root = ROOT.offset(offset);
        var farm = HutFirstParrot.owner(level,offset).filter(id -> IslandContext.canModify(player, id));
        if (farm.isEmpty()) return;
        var data = GoldenWalnutData.get(player.server, farm.get());
        if (!data.strikeHutTree(level.getGameTime())) return;
        level.playSound(null, root, ModSounds.PARROT_WORK_COMPLETE.get(), SoundSource.BLOCKS, .8F, 1);
        for (var viewer : level.players()) if (HutFirstParrot.ROOM.move(offset).contains(viewer.position())) HutFirstParrot.sync(viewer, farm.get());
    }

    @SubscribeEvent public static void strip(PlayerInteractEvent.RightClickBlock event) {
        if (trunk(event.getLevel(), event.getPos()) && event.getItemStack().canPerformAction(ToolActions.AXE_STRIP))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !VolcanoPassages.portalWorld(level)) return;
        if (level.dimension() != IslandInstanceSlots.DIMENSION) release(level,BlockPos.ZERO);
        else {
            var sites = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = HutFirstParrot.offset(player);
                if (sites.add(offset)) release(level,offset);
            }
        }
    }

    private static void release(ServerLevel level, BlockPos offset) {
        var root = ROOT.offset(offset);
        if (!level.isPositionEntityTicking(root) || !present(level,offset)) return;
        Optional<UUID> farm = HutFirstParrot.owner(level,offset);
        if (farm.isEmpty()) return;
        var data = GoldenWalnutData.get(level.getServer(), farm.get());
        if (data.treeHitTick() < 0) return;
        long age = level.getGameTime() - data.treeHitTick();
        if (age == 6) level.playSound(null, root, ModSounds.CROAK.get(), SoundSource.BLOCKS, .8F, 1);
        if (age < 25) return;
        var landing = root.south().above();
        if (!data.releaseTreeNut(() -> WalnutDebris.tryReward(level, landing, 1, farm))) return;
        level.playSound(null, root, ModSounds.MONSTER_SLIME_HIT.get(), SoundSource.BLOCKS, .65F, 1);
        level.playSound(null, root, ModSounds.COIN.get(), SoundSource.BLOCKS, .8F, 1);
        level.sendParticles(ParticleTypes.POOF,232.5+offset.getX(),49.8,1823.05+offset.getZ(),3,.15,.12,.04,.02);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,level.getBlockState(root)),
                232.5+offset.getX(),49.6,1823.05+offset.getZ(),5,.16,.1,.04,.08);
    }
}
