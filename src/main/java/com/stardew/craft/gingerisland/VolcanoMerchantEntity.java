package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.emote.EmoteCatalog;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.DwarfService;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Resident of the fixed fifth-floor shop. Each loaded level owns its own shopkeeper. */
public final class VolcanoMerchantEntity extends PathfinderMob {
    private static final UUID SHOPKEEPER_ID = UUID.fromString("80c92530-7b15-4614-bb39-73488dd9d247");
    public static final String SHOP = "VolcanoShop";
    private static final int FOOD_KEY = StardewDeterministicRandom.hashString("volcano_roots_platter");
    private static final int DIALOGUE_KEY = StardewDeterministicRandom.hashString("volcano_shop_dialogue");
    static final BlockPos STAND = VolcanoFloorRooms.SUPPLY.origin().offset(36,5,30);

    public VolcanoMerchantEntity(EntityType<? extends VolcanoMerchantEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 5F, 1F));
    }

    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed(Player player) { return false; }

    private static UUID shopkeeperId(ServerLevel level, BlockPos at) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return SHOPKEEPER_ID;
        return UUID.nameUUIDFromBytes((SHOPKEEPER_ID + ":" + IslandInstanceSlots.index(at)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static void visit(ServerLevel level, BlockPos offset) {
        var stand = STAND.offset(offset);
        var id = shopkeeperId(level,stand);
        if (!level.isPositionEntityTicking(stand)) return;
        if (level.getEntity(id) == null) {
            var merchant = ModEntities.VOLCANO_MERCHANT.get().create(level);
            if (merchant == null) return;
            merchant.setUUID(id);
            merchant.moveTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5, 0, 0);
            merchant.setYHeadRot(0);
            if (!level.addFreshEntity(merchant)) return;
        }
        if (level.getBlockState(stand).is(ModBlocks.VOLCANO_MERCHANT.get()))
            level.removeBlock(stand, false);
    }

    public static boolean isShop(String id) {
        return SHOP.equals(id) || "stardewcraft:volcano_shop".equals(id);
    }
    public static boolean canTrade(ServerPlayer player) {
        return !player.isSpectator() && player.isAlive() && DwarfService.canUnderstandDwarves(player)
                && VolcanoPassages.floorAt(player.serverLevel(),player.blockPosition()) == 5
                && player.serverLevel().getEntity(shopkeeperId(player.serverLevel(), player.blockPosition())) instanceof VolcanoMerchantEntity merchant
                && merchant.isAlive() && player.distanceToSqr(merchant) <= 36;
    }
    private static boolean dailyChance(long seed, int day, int key, float chance) {
        return StardewDeterministicRandom.createFromDoubles(key, seed, day, 0, 0).nextDouble() < chance;
    }
    public static boolean offersFood(ServerPlayer player, String itemId) {
        long seed = IslandInstanceSlots.generationSeed(player.serverLevel(),player.blockPosition());
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (!dailyChance(seed, day, FOOD_KEY, .5f)) return false;
        // ShopBuilder selects the item using a separate day/save random after the condition passes.
        var stock = StardewDeterministicRandom.createFromDoubles(day, seed / 2, 0, 0, 0);
        return itemId.equals(stock.nextInt(2) == 0 ? "stardewcraft:roots_platter" : "stardewcraft:super_meal");
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
        if (visitor.isSpectator() || !shopkeeperId(visitor.serverLevel(),blockPosition()).equals(getUUID())) return InteractionResult.PASS;
        if (!canTrade(visitor)) {
            if (!DwarfService.canUnderstandDwarves(visitor)) {
                int frame = EmoteCatalog.getBubbleBaseIndex(EmoteCatalog.byId("question"));
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(visitor, new EmoteBroadcastPayload(visitor.getId(), frame));
                GlobalHudMessagePayload.sendTo(visitor, Component.literal("?"));
            }
            return InteractionResult.CONSUME;
        }
        var shop = ShopRegistry.get(SHOP);
        if (shop == null) return InteractionResult.FAIL;
        boolean rare = dailyChance(IslandInstanceSlots.generationSeed(visitor.serverLevel(),visitor.blockPosition()), StardewTimeManager.get().getAbsoluteDay(), DIALOGUE_KEY, .1f);
        int line = rare ? 4 : visitor.getRandom().nextInt(4);
        PacketDistributor.sendToPlayer(visitor,new OpenShopScreenPayload(SHOP,PlayerStardewDataAPI.getMoney(visitor),
                ShopRegistry.getFilteredItemsForPlayer(SHOP,shop,visitor),shop.ownerNpcId(),
                "stardewcraft.shop.volcano.line_" + line, List.copyOf(shop.acceptedSellTypes())));
        return InteractionResult.CONSUME;
    }
}
