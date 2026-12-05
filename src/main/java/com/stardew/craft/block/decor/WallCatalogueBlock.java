package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.deco.DecorationStyleRegistry;
import com.stardew.craft.deco.DecorationType;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopItemEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Pierre's wallpaper and flooring catalogue, (F)1308. */
public final class WallCatalogueBlock extends PaintedBookcaseBlock {
    public static final String SHOP_ID = "Catalogue";
    private static final Map<ServerPlayer, GlobalPos> OPENED = new WeakHashMap<>();
    private static final Set<String> EXCLUDED_FLOORS = Set.of("1", "8", "49", "51", "MoreFloors:5");

    public WallCatalogueBlock(Properties properties) {
        super(properties, "catalogues/wall_catalogue/original", Shapes.or(
                box(1, 0, 3, 15, 14, 14), box(0, 14, 1, 16, 16, 15),
                box(3, 16, 3, 12, 17, 4), box(0, 16, 5, 16, 20, 11),
                box(6, 16, 11, 10, 22, 14), box(0, 20, 8, 16, 24, 15)));
    }

    @Override
    protected IntegerProperty cellProperty() {
        return TwoHigh.SECTION;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (player.getMainHandItem().is(ModItems.PAINTBRUSH.get())) return InteractionResult.PASS;
        BlockPos root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            OPENED.put(sp, GlobalPos.of(level.dimension(), root.immutable()));
            PacketDistributor.sendToPlayer(sp, new OpenShopScreenPayload(SHOP_ID,
                    PlayerStardewDataAPI.getMoney(sp), openedItems(sp), "", "", List.of()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static List<ShopItemEntry> openedItems(ServerPlayer player) {
        GlobalPos at = OPENED.get(player);
        if (at == null || !player.isAlive() || player.isSpectator()
                || !player.level().dimension().equals(at.dimension())
                || !PortEntities.canInteractWithBlock(player, at.pos(), 2)
                || !(player.level().getBlockState(at.pos()).getBlock() instanceof WallCatalogueBlock)) {
            return List.of();
        }
        var data = PlayerDataManager.getPlayerData(player);
        List<ShopItemEntry> items = new ArrayList<>();
        for (DecorationType type : DecorationType.values()) {
            boolean wall = type == DecorationType.WALLPAPER;
            for (var style : DecorationStyleRegistry.getStyles(type)) {
                String id = style.id();
                // Data/Shops Catalogue combines random-sale wallpaper with one explicit extra.
                boolean listed = wall
                        ? "MoreWalls:20".equals(id) || (!id.startsWith("MoreWalls:") && !"12".equals(id) && !"21".equals(id))
                        : !EXCLUDED_FLOORS.contains(id);
                if (!listed || data.isDecorationUnlocked(type, id)) continue;
                items.add(new ShopItemEntry((wall ? "wallpaper:" : "flooring:") + id, "", "", 0, 1,
                        null, 0, Set.of(), 1, 0, null, -1, 0, 1));
            }
        }
        return items;
    }
}
