package com.stardew.craft.specialorder;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.manager.CropGrowthManager;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;

/** Tags temporary crops and seeds with the team and the accepted challenge. */
public final class QiChallengeBeans {
    private static final String KEY = "StardewQiBeans";
    private static final String RULE = "QI_BEANS";

    private QiChallengeBeans() {}

    public static ItemStack beanStack(ServerPlayer player, int count) {
        var stack = new ItemStack(ModItems.VANILLA_CATEGORY_ITEMS.get("qi_bean").get(), count);
        var order = QiChallengeOrders.ruleOrder(player, RULE).orElse(null);
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (order != null && farm != null) {
            stamp(stack, farm.getInstanceId(), order.acceptedDay());
        }
        return stack;
    }

    /** A dungeon chest belongs to its island even when a visiting farmer generates the room. */
    public static java.util.OptionalInt islandDropOrder(ServerLevel level, UUID farmId) {
        var board = QiChallengeData.get(level).boards().get(farmId);
        if (board == null) return java.util.OptionalInt.empty();
        return board.active().stream().filter(QiChallengeOrders::isActive)
                .filter(order -> QiChallengeOrders.hasRule(order,"DROP_QI_BEANS"))
                .mapToInt(SpecialOrderInstance::acceptedDay).findFirst();
    }

    public static void stamp(ItemStack stack, UUID farm, int orderDay) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            CompoundTag mark = new CompoundTag();
            mark.putUUID("Farm", farm);
            mark.putInt("Day", orderDay);
            data.put(KEY, mark);
        });
    }

    public static void copyStamp(ItemStack source, ItemStack output) {
        var mark = stampOf(source);
        if (mark != null) CustomData.update(DataComponents.CUSTOM_DATA, output, data -> data.put(KEY, mark));
    }

    public static CompoundTag stampOf(ItemStack stack) {
        var data = PortItemData.get(stack, DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return null;
        var mark = data.copyTag().getCompound(KEY);
        return mark.hasUUID("Farm") ? mark : null;
    }

    public static boolean expired(MinecraftServer server, CompoundTag mark) {
        return mark != null && expired(server, mark.getUUID("Farm"), mark.getInt("Day"));
    }

    public static boolean expired(MinecraftServer server, CropGrowthManager.CropGrowthState growth) {
        return growth.qiFarm != null && expired(server, growth.qiFarm, growth.qiOrderDay);
    }

    static void removeExpiredPlants(ServerLevel level) {
        var crops = CropGrowthManager.get(level);
        var server = level.getServer();
        for (var position : crops.getAllCropPositions()) {
            var world = server.getLevel(position.dimension());
            if (world == null || !world.hasChunkAt(position.pos())) continue;
            var growth = crops.getState(world, position.pos());
            if (growth != null && expired(server, growth) && world.getBlockState(position.pos()).is(ModBlocks.QI_FRUIT_CROP.get())) {
                world.removeBlock(position.pos(), false);
            }
        }
    }

    public static boolean expired(MinecraftServer server, UUID team, int orderDay) {
        var board = QiChallengeData.get(server.overworld()).boards().get(team);
        return board == null || board.active().stream().noneMatch(order -> order.accepted() && !order.complete()
                && !order.failed() && order.acceptedDay() == orderDay && QiChallengeOrders.hasRule(order, RULE));
    }
}
