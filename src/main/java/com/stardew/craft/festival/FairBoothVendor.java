package com.stardew.craft.festival;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.fair.FairSlingshotGameService;
import com.stardew.craft.festival.fair.FairFishingGameService;
import com.stardew.craft.festival.fair.FairWheelGameService;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.shop.ShopCounterFront;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;

public enum FairBoothVendor {
    PRIZES("fair_prize_keeper", FairFestivalService.STAR_TOKEN_SHOP_POS, new BlockPos(0, 65, -13), "offer", 43, "stardewcraft.fair.prize_keeper.greeting", FairFestivalService::openStarTokenShop),
    TOKENS("fair_token_seller", FairFestivalService.STAR_TOKEN_PURCHASE_POS, new BlockPos(-4, 65, 7), "count_out", 49, "stardewcraft.fair.star_tokens.buy.question", FairFestivalService::openStarTokenPurchase),
    SLINGSHOT("fair_slingshot_attendant", FairFestivalService.SLINGSHOT_GAME_POS, new BlockPos(-4, 65, 16), "invite", 53, "stardewcraft.fair.slingshot.prompt", FairSlingshotGameService::open),
    FISHING("fair_fishing_attendant", FairFestivalService.FISHING_GAME_POS, new BlockPos(12, 65, 9), "admit", 46, "stardewcraft.fair.fishing.question", FairFishingGameService::open),
    FORTUNE("welwick", FairFestivalService.FORTUNE_COUNTER_POS, "read", 55, "stardewcraft.fair.fortune.question", FairFestivalService::openFortuneTeller),
    WHEEL("fair_wheel_operator", new BlockPos(8, 65, 11), "indicate", 52, "stardewcraft.fair.wheel.question", FairWheelGameService::open),
    STRENGTH("fair_strength_showman", new BlockPos(3, 64, -7), null, 0, "stardewcraft.fair.strength.showman",
            com.stardew.craft.festival.fair.FairStrengthGameService::addressShowman);

    private final String model;
    private final BlockPos counter;
    private final UUID id;
    private final BlockPos evenCounter;
    private final ShopCounterFront customers, evenCustomers;
    private final String gesture;
    private final int gestureTicks;
    private final String greeting;
    private final Consumer<ServerPlayer> serve;

    FairBoothVendor(String model, BlockPos counter, String gesture, int gestureTicks, String greeting, Consumer<ServerPlayer> serve) {
        this(model, counter, counter, gesture, gestureTicks, greeting, serve);
    }

    FairBoothVendor(String model, BlockPos counter, BlockPos evenCounter, String gesture, int gestureTicks,
                    String greeting, Consumer<ServerPlayer> serve) {
        this.evenCounter = evenCounter;
        this.model = model;
        this.counter = counter;
        this.id = UUID.nameUUIDFromBytes(("stardewcraft:fall16/" + model).getBytes(StandardCharsets.UTF_8));
        this.customers = ShopCounterFront.southOf(counter, 1, 3);
        this.evenCustomers = evenCounter.equals(counter) ? customers : ShopCounterFront.southOf(evenCounter, 1, 3);
        this.gesture = gesture;
        this.gestureTicks = gestureTicks;
        this.greeting = greeting;
        this.serve = serve;
    }

    public boolean atCounter(ServerPlayer player) {
        return (isEvenYear() ? evenCustomers : customers).contains(player);
    }

    private static boolean isEvenYear() {
        return com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() % 2 == 0;
    }

    BlockPos counter() {
        return isEvenYear() ? evenCounter : counter;
    }

    void removeMarkers(ServerLevel level, String target) {
        FestivalInteractionBlocks.remove(level, counter, target);
        if (!evenCounter.equals(counter)) FestivalInteractionBlocks.remove(level, evenCounter, target);
    }

    static void refreshAll(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        for (var vendor : values()) vendor.refresh(level);
    }

    private void refresh(ServerLevel level) {
        BlockPos counter = counter();
        if (!level.isPositionEntityTicking(counter)) return;
        Vec3 feet = staffPosition(counter);
        if (level.getEntity(id) instanceof EventActorEntity actor) {
            if (actor.position().distanceToSqr(feet) > .0001) actor.moveTo(feet.x, feet.y, feet.z, 0, 0);
            if (gesture != null && gesture.equals(actor.getCustomAnimationName()) && level.getGameTime() - actor.getCustomAnimationStartTick() >= gestureTicks) {
                actor.clearCustomAnimation();
            }
            return;
        }
        var actor = ModEntities.EVENT_ACTOR.get().create(level);
        if (actor == null) return;
        actor.setUUID(id);
        actor.setNpcId(model);
        actor.moveTo(feet.x, feet.y, feet.z, 0, 0);
        actor.setYBodyRot(0);
        actor.setYHeadRot(0);
        level.addFreshEntity(actor);
    }

    private Vec3 staffPosition(BlockPos counter) {
        Vec3 centre = Vec3.atBottomCenterOf(counter.below());
        return switch (this) {
            // The wheel occupies the tile west of its service area; the glove passes in front of its rim.
            // From the fixed fair machine to the showman at the original (28,55).
            case STRENGTH -> Vec3.atBottomCenterOf(counter).add(-35.0 / 16, 0, -18.0 / 16);
            case WHEEL -> centre.add(.5, 0, 5.0 / 16.0);
            // Native counter is at z=-33 and hands rest on its back edge at the authored seat.
            case SLINGSHOT, FISHING -> centre.add(-.5, 0, -12.25 / 16);
            default -> centre.add(0, 0, -12.25 / 16);
        };
    }

    static void clearAll(ServerLevel level) {
        for (var vendor : values()) {
            if (level.getEntity(vendor.id) instanceof EventActorEntity actor) actor.discard();
        }
    }

    public void gesture(ServerLevel level) {
        if (gesture != null && level.getEntity(id) instanceof EventActorEntity actor && !actor.hasCustomAnimation()) {
            actor.setCustomAnimation(gesture, false);
        }
    }

    static boolean owns(EventActorEntity actor) {
        for (var vendor : values()) {
            if (vendor.id.equals(actor.getUUID()) && vendor.model.equals(actor.getNpcId())) return true;
        }
        return false;
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        for (var vendor : values()) {
            if (!vendor.model.equals(actor.getNpcId())) continue;
            if (!vendor.id.equals(actor.getUUID()) || (vendor != STRENGTH && !vendor.atCounter(player))) {
                ObjectDialogueService.show(player, vendor.greeting);
            } else {
                vendor.serve.accept(player);
            }
            return true;
        }
        return false;
    }
}
