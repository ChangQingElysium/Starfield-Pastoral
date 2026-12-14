package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.sound.ModSounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import java.util.function.Supplier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid="stardewcraft")
public final class IslandFluteBlock extends MapDecorStaticBlock {
    public static final IntegerProperty NOTE = IntegerProperty.create("note", 0, 24);
    private static final Map<ServerPlayer, BlockPos> previousTile = new WeakHashMap<>();

    public IslandFluteBlock(Properties properties, String model) {
        super(properties, model, 0, 0, 0, 16, 4, 16);
        registerDefaultState(defaultBlockState().setValue(NOTE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(NOTE);
    }

    static boolean beach(ServerLevel level, BlockPos pos) {
        return (level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION)
                && SoutheastBeachPassage.onSoutheastShore(pos.subtract(IslandInstanceSlots.translation(level, pos)));
    }

    public static boolean beachAccess(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        return beach(level, pos) && level.getBlockState(pos.below()).is(net.minecraft.tags.BlockTags.SAND)
                && (level.dimension() == IslandInstanceSlots.DIMENSION ? IslandContext.farm(level,
                        IslandParrotWorks.RESORT.perch.offset(IslandInstanceSlots.translation(level, pos))) : IslandParrotWorks.RESORT.farm(level))
                .filter(IslandParrotWorks.RESORT::completed)
                .filter(farm -> IslandContext.canModify(player, farm.getInstanceId())).isPresent();
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            var server = serverPlayer.serverLevel();
            if (beach(server,pos) ? !beachAccess(serverPlayer,pos) :
                    (server.dimension() == ModDimensions.STARDEW_VALLEY || server.dimension() == IslandInstanceSlots.DIMENSION) && !serverPlayer.isCreative()
                    && !FarmAreaProtectionEvents.canModifyAt(serverPlayer,pos)) return InteractionResult.FAIL;
            var tuned = state.cycle(NOTE);
            server.setBlock(pos, tuned, Block.UPDATE_CLIENTS);
            play(server, pos, tuned.getValue(NOTE), voiceFor(serverPlayer));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @SubscribeEvent public static void walk(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        var tile = player.blockPosition();
        boolean moved = !tile.equals(previousTile.put(player, tile));
        if (!moved && player.tickCount % 2 != 0) return;
        var level = player.serverLevel();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = tile.relative(side);
            if (!level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof com.stardew.craft.block.utility.DrumBlock drum) {
                drum.playFromAdjacentTile(player, pos, state);
                continue;
            }
            if (!(state.getBlock() instanceof IslandFluteBlock flute)) continue;
            int note = state.getValue(NOTE);
            var voice = voiceFor(player);
            int repeatDelay = Math.max(20, (int) Math.ceil(voice.lengthTicks / pitch(note)));
            if (!level.getBlockTicks().hasScheduledTick(pos, flute)) {
                play(level, pos, note, voice);
                level.scheduleTick(pos, flute, repeatDelay);
            }
            MermaidPuzzle.play(player, pos, note, repeatDelay);
        }
    }

    private enum Voice {
        FLUTE(ModSounds.ISLAND_FLUTE, 10), SHELL(ModSounds.CLAM_TONE, 25),
        PHONE(ModSounds.FLUTE_PHONE, 2), HARP(ModSounds.FLUTE_HARP, 40), PIG(ModSounds.PIG, 10),
        CRYSTAL(ModSounds.CRYSTAL, 57), DUCK(ModSounds.DUCK, 4), PIANO(ModSounds.FLUTE_PIANO, 40),
        COAL(ModSounds.DUST_MEEP, 8);

        final Supplier<SoundEvent> sound;
        final int lengthTicks;

        Voice(Supplier<SoundEvent> sound, int lengthTicks) {
            this.sound = sound;
            this.lengthTicks = lengthTicks;
        }
    }

    private static Voice voiceFor(ServerPlayer player) {
        String item = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath();
        return switch (item) {
            case "pearl", "clam" -> Voice.SHELL;
            case "telephone" -> Voice.PHONE;
            case "amethyst" -> Voice.HARP;
            case "truffle" -> Voice.PIG;
            case "fairy_stone", "star_shards", "refined_quartz", "quartz" -> Voice.CRYSTAL;
            case "duck_feather" -> Voice.DUCK;
            case "jack_o_lantern", "void_essence" -> Voice.PIANO;
            case "coal" -> Voice.COAL;
            default -> Voice.FLUTE;
        };
    }

    private static void play(ServerLevel level, BlockPos pos, int note, Voice voice) {
        level.blockEvent(pos, level.getBlockState(pos).getBlock(), voice.ordinal(), note);
    }

    private static float pitch(int note) {
        return (float) Math.pow(2, (note - 12) / 12.0);
    }

    @Override public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int note) {
        if (id < 0 || id >= Voice.values().length || note < 0 || note > 24) return false;
        if (level.isClientSide) {
            com.stardew.craft.client.gingerisland.FluteBlockAudio.play(pos, Voice.values()[id].sound.get(), pitch(note));
            level.addParticle(ParticleTypes.NOTE, pos.getX() + .5, pos.getY() + .45, pos.getZ() + .5, note / 24.0, 0, 0);
        }
        return true;
    }
}
