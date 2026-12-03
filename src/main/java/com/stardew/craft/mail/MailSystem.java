package com.stardew.craft.mail;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.MarnieService;
import net.minecraftforge.event.server.ServerStartedEvent;
import java.util.List;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.AddReloadListenerEvent;

/**
 * 邮件系统事件钩子：注册数据包重载监听器。
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class MailSystem {
    private MailSystem() {}

    /** Game1.fixProblems visits every saved farmer, including offline members. */
    @SubscribeEvent
    public static void recoverSkillMail(ServerStartedEvent event) {
        for (var id : List.copyOf(PlayerDataManager.get().getAllPlayerData().keySet())) {
            MarnieService.scheduleAutoGrabberNotice(event.getServer(), id);
        }
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new MailRegistry.ReloadListener());
    }
}
