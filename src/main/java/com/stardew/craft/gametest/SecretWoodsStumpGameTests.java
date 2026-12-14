package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.ResourceClumpBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.manager.CoalForestClumpSpawnService;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("stardewcraft_ground_stone")
@PrefixGameTestTemplate(false)
public final class SecretWoodsStumpGameTests {
    private static final List<BlockPos> FOREST_STUMPS = List.of(
            new BlockPos(-205, 68, 5), new BlockPos(-235, 68, 9), new BlockPos(-231, 68, 7),
            new BlockPos(-237, 68, 5), new BlockPos(-212, 68, 35), new BlockPos(-223, 68, 35));

    private SecretWoodsStumpGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_ground_stone", template = "ring_utilities", timeoutTicks = 120)
    public static void forestStumpsRemoveWholeFootprintAndUpdateChoppers(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level != null, "Missing Stardew Valley dimension");
        var stump = (ResourceClumpBlock) ModBlocks.LARGE_STUMP.get();
        for (BlockPos main : FOREST_STUMPS) {
            for (BlockPos floor : BlockPos.betweenClosed(main.offset(-1, -1, -1), main.offset(1, -1, 1))) {
                level.setBlockAndUpdate(floor, ModBlocks.DARK_GRASS_BLOCK.get().defaultBlockState());
            }
        }
        BlockPos orphan = com.stardew.craft.port.PortJava.getFirst(FOREST_STUMPS).above();
        level.removeBlock(orphan.below(), false);
        level.setBlockAndUpdate(orphan, stump.defaultBlockState()
                .setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION));
        CoalForestClumpSpawnService.onNewDay(level);

        var hardwood = new HashMap<BlockPos, Integer>();
        var seenDrops = new HashSet<UUID>();
        Consumer<EntityJoinLevelEvent> observeDrop = event -> {
            if (event.getLevel() == level && !event.loadedFromDisk()
                    && event.getEntity() instanceof ItemEntity item
                    && item.getItem().is(ModItems.WOOD_HARD.get()) && seenDrops.add(item.getUUID())) {
                hardwood.merge(item.blockPosition(), item.getItem().getCount(), Integer::sum);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, EntityJoinLevelEvent.class, observeDrop);
        h.runAfterDelay(4, () -> {
            MinecraftForge.EVENT_BUS.unregister(observeDrop);
            for (BlockPos main : FOREST_STUMPS) {
                int count = hardwood.getOrDefault(main, 0);
                h.assertTrue(count == 2, "Simultaneous choppers dropped " + count + " hardwood at " + main);
            }
            h.succeed();
        });

        for (BlockPos main : FOREST_STUMPS) {
            BlockPos side = main.east();
            BlockPos top = main.above();
            var sideUpdates = new ArrayList<BlockState>();
            var topUpdates = new ArrayList<BlockState>();
            var first = createChopper(level, side, sideUpdates);
            var second = createChopper(level, top, topUpdates);
            var sideState = level.getBlockState(side);
            var topState = level.getBlockState(top);
            h.assertTrue(sideState.is(stump) && topState.is(stump)
                            && main.equals(stump.findMainPos(level, side, sideState))
                            && main.equals(stump.findMainPos(level, top, topState)),
                    "Daily spawn did not create both stump extensions at " + main);
            first.gameMode.destroyBlock(side);
            second.gameMode.destroyBlock(top);
            h.assertTrue(level.getBlockState(main).is(stump), "Harvest ran before the client correction");
            h.runAfterDelay(3, () -> {
                for (BlockPos cell : BlockPos.betweenClosed(main.offset(-1, 0, -1), main.offset(1, 1, 1))) {
                    h.assertTrue(level.isEmptyBlock(cell), "Stump cell remained at " + cell);
                }
                h.assertTrue(com.stardew.craft.port.PortJava.getLast(sideUpdates).isAir() && com.stardew.craft.port.PortJava.getLast(topUpdates).isAir(),
                        "A chopper's last block packet restored a stump at " + main);
                int totalExperience = PlayerStardewDataAPI.getSkillExperience(first, SkillType.FORAGING)
                        + PlayerStardewDataAPI.getSkillExperience(second, SkillType.FORAGING);
                h.assertTrue(totalExperience == 25, "Stump harvest awarded " + totalExperience + " XP at " + main);
            });
        }
    }

    @GameTest(templateNamespace = "stardewcraft_ground_stone", template = "ring_utilities")
    public static void sameStumpPositionCanDropSeedOrNoSeed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos main = h.absolutePos(new BlockPos(4, 2, 4));
        var stump = (ResourceClumpBlock) ModBlocks.LARGE_STUMP.get();
        var player = createChopper(level, main, new ArrayList<>());
        level.getRandom().setSeed(1739L);
        int seedDrops = 0;
        for (int attempt = 0; attempt < 64; attempt++) {
            var state = stump.defaultBlockState();
            level.setBlockAndUpdate(main, state);
            stump.breakClump(level, main, state, player);
            seedDrops += countDrop(level, main, ModItems.MAHOGANY_SEED.get());
            level.getEntitiesOfClass(ItemEntity.class, new AABB(main).inflate(1)).forEach(Entity::discard);
        }
        h.assertTrue(seedDrops > 0 && seedDrops < 64, "Same-position harvests never rerolled the seed");
        var orphan = stump.defaultBlockState().setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        level.setBlockAndUpdate(main, orphan);
        stump.breakClump(level, main, orphan, player);
        h.assertTrue(level.getBlockState(main).is(Blocks.AIR) && countDrop(level, main, ModItems.WOOD_HARD.get()) == 0,
                "An orphan extension should disappear without yielding hardwood");
        h.succeed();
    }

    private static FakePlayer createChopper(ServerLevel level, BlockPos watched, List<BlockState> updates) {
        var profile = new GameProfile(UUID.randomUUID(), "StumpChopper");
        var player = new FakePlayer(level, profile);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                player) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundBlockUpdatePacket update && watched.equals(update.getPos())) {
                    updates.add(update.getBlockState());
                }
            }
        };
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.COPPER_AXE.get()));
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(watched.south(2)));
        return player;
    }

    private static int countDrop(ServerLevel level, BlockPos pos, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                entity -> entity.getItem().is(item)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }
}
