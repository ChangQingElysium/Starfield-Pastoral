package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.DyePotsMenu;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class DyePotsGameTests {
    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void potSwapAndCancelKeepVisitorsItemsSeparate(GameTestHelper h) {
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Dyer"));
        var guest = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "DyeVisitor"));
        var menu = new DyePotsMenu(1, farmer.getInventory());
        var other = new DyePotsMenu(1, guest.getInventory());
        var berry = ModItems.STRAWBERRY.toStack(3);
        PortItemData.set(berry, DataComponents.CUSTOM_NAME, Component.literal("First harvest"));
        menu.setCarried(berry);
        menu.clicked(4, 0, ClickType.PICKUP, farmer);
        h.assertTrue(!menu.getSlot(4).hasItem() && menu.getCarried().getCount() == 3, "Red dye entered a blue pot");
        menu.clicked(0, 0, ClickType.PICKUP, farmer);
        h.assertTrue(menu.getSlot(0).getItem().getCount() == 1 && menu.getCarried().getCount() == 2,
                "Filling a pot consumed the wrong number");
        menu.clicked(0, 0, ClickType.PICKUP, farmer);
        h.assertTrue(!menu.getSlot(0).hasItem() && menu.getCarried().getCount() == 3, "Matching dye did not stack back");
        menu.clicked(0, 0, ClickType.PICKUP, farmer);
        farmer.getInventory().placeItemBackInInventory(menu.getCarried());
        menu.setCarried(ModItems.RUBY.toStack(4));
        menu.clicked(0, 0, ClickType.PICKUP, farmer);
        h.assertTrue(menu.getCarried().is(ModItems.STRAWBERRY.get())
                        && menu.getCarried().getHoverName().getString().equals("First harvest")
                        && menu.getSlot(0).getItem().is(ModItems.RUBY.get())
                        && farmer.getInventory().countItem(ModItems.RUBY.get()) == 3, "Dye swap lost the surplus or item data");
        menu.clicked(0, 0, ClickType.QUICK_MOVE, guest);
        h.assertTrue(!other.getSlot(0).hasItem() && menu.getSlot(0).hasItem()
                        && guest.getInventory().countItem(ModItems.RUBY.get()) == 0, "Dye escaped into a second player's menu");
        menu.removed(farmer);
        h.assertTrue(farmer.getInventory().countItem(ModItems.RUBY.get()) == 4
                        && farmer.getInventory().countItem(ModItems.STRAWBERRY.get()) == 3, "Cancellation lost a dye item");
        h.succeed();
    }
}
