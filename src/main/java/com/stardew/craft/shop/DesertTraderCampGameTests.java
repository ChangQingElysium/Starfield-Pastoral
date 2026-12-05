package com.stardew.craft.shop;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.festival.FestivalMapOverlayPhase;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.entity.npc.CamelMerchantEntity;
import com.stardew.craft.entity.npc.DesertTraderCamel;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.*;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;

@GameTestHolder("stardewcraft_desert_trader")
@PrefixGameTestTemplate(false)
public final class DesertTraderCampGameTests {
    @GameTest(templateNamespace="stardewcraft_desert_trader", template="ring_utilities", timeoutTicks=200)
    public static void campMigrationAndSharedCounter(GameTestHelper h) {
        // This fixed map-site test belongs to the standalone GameTest server.
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY), "The camp requires the valley map");
        if (!(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer))
            throw new IllegalStateException("Requires the isolated GameTest server");
        var anchor = CamelMerchantEvents.POS;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setChunkForced((anchor.getX() >> 4) + x, (anchor.getZ() >> 4) + z, true);
        h.startSequence().thenWaitUntil(() -> {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                var pos = anchor.offset(x * 16, 0, z * 16);
                h.assertTrue(level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong()),
                        "Waiting for the complete camp site and its saved actors");
            }
        }).thenExecute(() -> {
            try {
                verify(h);
            } finally {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                    level.setChunkForced((anchor.getX() >> 4) + x, (anchor.getZ() >> 4) + z, false);
            }
        });
    }

    private static void verify(GameTestHelper h) {
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY), "The camp requires the valley map");
        var anchor = CamelMerchantEvents.POS;
        // The standalone runner reuses its test world across Gradle invocations.
        level.getDataStorage().set(CamelMerchantManager.DATA_NAME, new CamelMerchantManager());
        var protectedTable = anchor.offset(-1, 0, -2);
        var baseline = DesertTraderCampBlock.resource("legacy", com.google.gson.JsonArray.class);
        for (var entry : baseline) {
            var old = entry.getAsJsonObject();
            var offset = old.getAsJsonArray("offset");
            var pos = anchor.offset(offset.get(0).getAsInt(), offset.get(1).getAsInt(), offset.get(2).getAsInt());
            try {
                var state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),
                        old.get("state").getAsString(), false).blockState();
                level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                if (old.has("nbt")) level.getBlockEntity(pos).load(
                        TagParser.parseTag(old.get("nbt").getAsString()));
            } catch (CommandSyntaxException e) {
                throw new AssertionError(e);
            }
        }
        ((TableDisplayBlockEntity) level.getBlockEntity(protectedTable)).setDisplayItem(Items.DIAMOND.getDefaultInstance());
        var untouched = anchor.offset(-11,0,-8);
        level.setBlock(untouched, Blocks.DIAMOND_BLOCK.defaultBlockState(), 18);
        var oldWall = new BlockPos(-193,65,-191);
        var overlay = com.stardew.craft.festival.FestivalWorldData.get(level).getOrCreateOverlayState("DesertFestival");
        var previous = overlay.phase();
        try {
            for (var phase : List.of(FestivalMapOverlayPhase.APPLYING, FestivalMapOverlayPhase.APPLIED,
                    FestivalMapOverlayPhase.RESTORING)) {
                overlay.setPhase(phase);
                CamelMerchantEvents.forceCheckNow(level);
                h.assertTrue(!CamelMerchantManager.get(level).campInstalled() && level.getBlockState(oldWall).is(Blocks.YELLOW_WOOL),
                        "Daily migration interfered with the active festival map");
            }
        } finally {
            overlay.setPhase(previous);
        }
        CamelMerchantEvents.forceCheckNow(level);
        h.assertTrue(CamelMerchantManager.get(level).campInstalled(), "Migration was deferred");
        h.assertTrue(level.getBlockState(untouched).is(Blocks.DIAMOND_BLOCK), "Removed a customized fence cell");
        h.assertTrue(!level.getBlockState(oldWall).is(Blocks.YELLOW_WOOL), "Left a stock wool wall");
        for (var entry : baseline) {
            var offset = entry.getAsJsonObject().getAsJsonArray("offset");
            var pos = anchor.offset(offset.get(0).getAsInt(), offset.get(1).getAsInt(), offset.get(2).getAsInt());
            if (pos.equals(protectedTable) || pos.equals(untouched)) continue;
            var state = level.getBlockState(pos);
            h.assertTrue(state.isAir() || state.is(ModBlocks.SAND.get()) || state.is(ModBlocks.DESERT_TRADER_CAMP.get()),
                    "Stock map block survived at " + pos + " " + state);
        }
        CamelMerchantEvents.forceCheckNow(level);
        var box = new AABB(anchor).inflate(12);
        var merchants = level.getEntitiesOfClass(CamelMerchantEntity.class, box);
        var camels = level.getEntitiesOfClass(DesertTraderCamel.class, box);
        h.assertTrue(merchants.size()==1 && camels.size()==1, "After retry: merchants=" + merchants.size() + ", camels=" + camels.size() + ", merchantHere=" + CamelMerchantEvents.isMerchantHere());
        var frames = new ArrayList<OpenShopScreenPayload>();
        var otherFrames = new ArrayList<OpenShopScreenPayload>();
        var visitor = visitor(level,frames);
        var other = visitor(level,otherFrames);
        int shopCells = 0;
        for (int i=0;i<DesertTraderCampBlock.CELLS.length;i++) {
            var cell = DesertTraderCampBlock.CELLS[i];
            var state = level.getBlockState(cell.pos());
            if (cell.pos().equals(untouched) || cell.pos().equals(protectedTable)) continue;
            h.assertTrue(state.is(ModBlocks.DESERT_TRADER_CAMP.get()) && state.getValue(DesertTraderCampBlock.PART)==i, "Wrong camp part at "+cell.pos());
            if (cell.counter()) {
                PortBlockInteraction.stateUseWithoutItem(state, level,visitor,new BlockHitResult(Vec3.atCenterOf(cell.pos()),Direction.SOUTH,cell.pos(),false));
                shopCells++;
            }
        }
        com.stardew.craft.port.PortJava.getFirst(merchants).mobInteract(other,InteractionHand.MAIN_HAND);
        h.assertTrue(shopCells>0 && frames.size()==shopCells && otherFrames.size()==1
                && frames.stream().allMatch(p -> p.shopId().equals("DesertTrade") && !p.items().isEmpty()),
                "Counter and entity should each open the visitor's personal shop");
        var camel=com.stardew.craft.port.PortJava.getFirst(camels);
        camel.mobInteract(visitor,InteractionHand.MAIN_HAND);
        h.assertTrue(camel.modelAnimation(false,0).clip().equals("interact"), "No camel response");
        var table = level.getBlockEntity(protectedTable);
        h.assertTrue(table instanceof TableDisplayBlockEntity display
                && display.getDisplayItem().is(Items.DIAMOND), "Player display item was lost");
        h.assertTrue(!(level.getBlockEntity(anchor.offset(-1, 0, -3)) instanceof TableDisplayBlockEntity), "Unmodified old table survived");
        var data = CamelMerchantManager.get(level);
        var copy = CamelMerchantManager.load(data.save(new CompoundTag()), level.registryAccess());
        h.assertTrue(copy.campInstalled() && copy.getVillagerUuid().equals(com.stardew.craft.port.PortJava.getFirst(merchants).getUUID()), "Saved camp lost its merchant");
        var time = StardewTimeManager.get();
        int season = time.getCurrentSeason(), day = time.getCurrentDay(), minute = time.getCurrentTime();
        try {
            time.setCurrentSeason(3);
            time.setCurrentDay(15);
            time.setCurrentTime(16 * 60);
            CamelMerchantEvents.forceCheckNow(level);
            h.assertTrue(level.getEntitiesOfClass(CamelMerchantEntity.class, box).isEmpty(), "Night Market merchant stayed");
            h.assertTrue(level.getEntitiesOfClass(DesertTraderCamel.class, box).size() == 1, "Night Market removed the camel");
            for (var cell : DesertTraderCampBlock.CELLS) if (cell.lamp())
                h.assertTrue(level.getBlockState(cell.pos()).getLightEmission() == 12, "Winter dusk lamp remained dark");
            time.setCurrentDay(18);
            time.setCurrentTime(7 * 60);
            CamelMerchantEvents.forceCheckNow(level);
            h.assertTrue(level.getEntitiesOfClass(CamelMerchantEntity.class, box).size() == 1, "Merchant failed to return");
            for (var cell : DesertTraderCampBlock.CELLS) if (cell.lamp())
                h.assertTrue(level.getBlockState(cell.pos()).getLightEmission() == 0, "Morning lamp remained lit");
        } finally {
            time.setCurrentSeason(season);
            time.setCurrentDay(day);
            time.setCurrentTime(minute);
        }
        checkSpotHarvest(h, level);
        h.succeed();
    }

    private static void checkSpotHarvest(GameTestHelper h, ServerLevel level) {
        var farmer = visitor(level, new ArrayList<>());
        var second = visitor(level, new ArrayList<>());
        var hand = InteractionHand.MAIN_HAND;
        for (var player : List.of(farmer, second)) {
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.setItemInHand(hand, new ItemStack(ModItems.HOE.get()));
        }
        var ground = CamelMerchantEvents.POS.offset(-8, 24, 0);
        var spot = ground.above();
        var area = new AABB(spot).inflate(1);
        var oldGround = level.getBlockState(ground);
        var oldSpot = level.getBlockState(spot);
        h.assertTrue(CamelMerchantEvents.isMerchantZone(spot) && oldSpot.isAir() && oldGround.isAir(),
                "Expected empty fixture cells in the desert merchant's no-placement zone");
        var data = PlayerDataManager.getPlayerData(farmer);
        try {
            level.setBlockAndUpdate(ground, ModBlocks.SAND.get().defaultBlockState());
            for (var marker : List.of(ModBlocks.ARTIFACT_SPOT.get(), ModBlocks.SEED_SPOT.get())) {
                level.setBlockAndUpdate(spot, marker.defaultBlockState());
                var target = marker == ModBlocks.SEED_SPOT.get() ? ground : spot;
                var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
                var tool = farmer.getItemInHand(hand);
                farmer.getCooldowns().removeCooldown(tool.getItem());
                int dug = data.getStat("ArtifactSpotsDug");
                int xp = data.getSkillExperience(SkillType.FORAGING);
                // Direct ItemStack.useOn runs inside the loader's rollback-capable placement capture.
                tool.useOn(new UseOnContext(farmer, hand, hit));
                h.assertTrue(level.getBlockState(spot).is(marker) && data.getStat("ArtifactSpotsDug") == dug
                        && data.getSkillExperience(SkillType.FORAGING) == xp && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                        "Uncommitted dig changed rewards or consumed the marker");
                h.assertTrue(farmer.gameMode.useItemOn(farmer, level, tool, hand, hit).consumesAction()
                        && level.isEmptyBlock(spot) && level.getBlockState(ground).is(ModBlocks.SAND.get())
                        && data.getStat("ArtifactSpotsDug") == dug + 1 && data.getSkillExperience(SkillType.FORAGING) > xp,
                        "Survival hoe failed to settle exactly once in the merchant zone");
                var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                if (marker == ModBlocks.SEED_SPOT.get()) h.assertTrue(!drops.isEmpty(), "The seed reward was lost");
                var otherData = PlayerDataManager.getPlayerData(second);
                int otherDug = otherData.getStat("ArtifactSpotsDug");
                int otherTilled = otherData.getStat("dirtHoed");
                second.gameMode.useItemOn(second, level, second.getItemInHand(hand), hand, hit);
                h.assertTrue(otherData.getStat("ArtifactSpotsDug") == otherDug && otherData.getStat("dirtHoed") == otherTilled
                        && level.getBlockState(ground).is(ModBlocks.SAND.get()) && level.getEntitiesOfClass(ItemEntity.class, area).equals(drops),
                        "A second farmer claimed the same marker or tilled the protected sand underneath");
                for (var drop : drops) drop.discard();
            }
            farmer.setPos(Vec3.atBottomCenterOf(spot.above()));
            farmer.setXRot(90);
            var hit = new BlockHitResult(Vec3.atCenterOf(spot), Direction.UP, spot, false);
            for (var item : List.of(ModItems.COPPER_HOE.get(), Items.IRON_HOE)) {
                level.setBlockAndUpdate(spot, ModBlocks.SEED_SPOT.get().defaultBlockState());
                var tool = new ItemStack(item);
                farmer.setItemInHand(hand, tool);
                int dug = data.getStat("ArtifactSpotsDug");
                farmer.gameMode.useItemOn(farmer, level, tool, hand, hit);
                if (item == ModItems.COPPER_HOE.get()) {
                    h.assertTrue(farmer.isUsingItem() && level.getBlockState(spot).is(ModBlocks.SEED_SPOT.get()),
                            "Upgraded hoe must wait for release");
                    farmer.releaseUsingItem();
                }
                var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                h.assertTrue(level.isEmptyBlock(spot) && data.getStat("ArtifactSpotsDug") == dug + 1 && !drops.isEmpty(),
                        "Missing or repeated harvest for " + item);
                for (var drop : drops) drop.discard();
            }
        } finally {
            level.setBlockAndUpdate(spot, oldSpot);
            level.setBlockAndUpdate(ground, oldGround);
        }
    }

    private static ServerPlayer visitor(ServerLevel level,List<OpenShopScreenPayload> frames) {
        var player=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Trader"));
        player.setPos(Vec3.atCenterOf(CamelMerchantEvents.POS.south(2)));
        player.connection=new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),player) {
            @Override public void send(Packet<?> packet) {
                if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof OpenShopScreenPayload shop) frames.add(shop);
            }
        };
        return player;
    }
}
