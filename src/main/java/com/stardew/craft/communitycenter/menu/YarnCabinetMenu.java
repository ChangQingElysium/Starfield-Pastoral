package com.stardew.craft.communitycenter.menu;

import com.stardew.craft.communitycenter.block.YarnCabinetBlockEntity;
import com.stardew.craft.menu.ModMenuTypes;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Vanilla two-row layout with the same material restriction on client and server. */
public final class YarnCabinetMenu extends ChestMenu {
    public YarnCabinetMenu(int id,Inventory inv) { this(id,inv,new SimpleContainer(18)); }
    public YarnCabinetMenu(int id,Inventory inv,Container container) {
        super(ModMenuTypes.YARN_CABINET.get(),id,inv,container,2);
        for(int i=0;i<18;i++) {
            var restricted=new Slot(container,i,8+(i%9)*18,18+(i/9)*18) {
                @Override public boolean mayPlace(ItemStack stack) { return YarnCabinetBlockEntity.accepts(stack); }
            };
            restricted.index=i;slots.set(i,restricted);
        }
    }
}
