package com.stardew.craft.event;

import com.mojang.brigadier.CommandDispatcher;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.command.CommunityCenterCommand;
import com.stardew.craft.command.CombatExplainCommand;
import com.stardew.craft.command.FarmAdminCommand;
import com.stardew.craft.command.FarmDebugCommand;
import com.stardew.craft.command.FestivalDebugCommand;
import com.stardew.craft.command.FriendshipDoorCommand;
import com.stardew.craft.command.GroundVariantDebugCommand;
import com.stardew.craft.command.JoinAnnouncementCommand;
import com.stardew.craft.command.MailDebugCommand;
import com.stardew.craft.command.MonsterSummonCommand;
import com.stardew.craft.command.ActorCommand;
import com.stardew.craft.command.DecorationDebugCommand;
import com.stardew.craft.command.ExtensionDebugCommand;
import com.stardew.craft.command.StateMaintenanceCommand;
import com.stardew.craft.command.PlayerDataCommand;
import com.stardew.craft.command.QuestDebugCommand;
import com.stardew.craft.command.SecretNoteDebugCommand;
import com.stardew.craft.command.StardewPayCommand;
import com.stardew.craft.command.StardewTeleportCommand;
import com.stardew.craft.command.StardewTimeCommand;
import com.stardew.craft.command.PerformanceCommand;
import com.stardew.craft.command.NpcDebugCommand;
import com.stardew.craft.command.PointPlanDebugCommand;
import com.stardew.craft.command.RouteEditorDebugCommand;
import com.stardew.craft.command.ShopDebugCommand;
import com.stardew.craft.command.StructureDebugCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLLoader;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.RegisterCommandsEvent;

/**
 * 命令注册事件 — 所有命令统一挂在 /stardew 主指令下
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public class CommandEventHandler {
    
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        registerCommands(event.getDispatcher(), !FMLLoader.isProduction());
        StardewCraft.LOGGER.info("Registered Stardew commands");
    }

    static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, boolean development) {
        StardewTeleportCommand.register(dispatcher);
        StardewTimeCommand.register(dispatcher);
        StardewPayCommand.register(dispatcher);
        PlayerDataCommand.register(dispatcher);
        QuestDebugCommand.register(dispatcher);
        SecretNoteDebugCommand.register(dispatcher);
        DecorationDebugCommand.register(dispatcher);
        ExtensionDebugCommand.register(dispatcher);
        StateMaintenanceCommand.register(dispatcher);
        com.stardew.craft.command.ProgressCommand.register(dispatcher);
        NpcDebugCommand.register(dispatcher);
        ShopDebugCommand.register(dispatcher);
        MonsterSummonCommand.register(dispatcher);
        MailDebugCommand.register(dispatcher);
        CommunityCenterCommand.register(dispatcher);
        CombatExplainCommand.register(dispatcher);
        FarmAdminCommand.register(dispatcher);
        com.stardew.craft.npc.runtime.MarriageHomeCommand.register(dispatcher);
        FarmDebugCommand.register(dispatcher);
        FestivalDebugCommand.register(dispatcher);
        FriendshipDoorCommand.register(dispatcher);
        com.stardew.craft.command.FarmCaveCommand.register(dispatcher);
        StructureDebugCommand.register(dispatcher);
        GroundVariantDebugCommand.register(dispatcher);
        PerformanceCommand.register(dispatcher);
        JoinAnnouncementCommand.register(dispatcher);
        com.stardew.craft.command.CutsceneDebugCommand.register(dispatcher);
        com.stardew.craft.command.FishSplashDebugCommand.register(dispatcher);
        com.stardew.craft.command.PrismaticButterflyDebugCommand.register(dispatcher);
        com.stardew.craft.command.PrefabTreeDebugCommand.register(dispatcher);

        if (development) {
            ActorCommand.register(dispatcher);
            RouteEditorDebugCommand.register(dispatcher);
            PointPlanDebugCommand.register(dispatcher);
            com.stardew.craft.command.CameraDebugCommand.register(dispatcher);
            StructureDebugCommand.registerDevelopment(dispatcher);
            StardewTeleportCommand.registerDevelopment(dispatcher);
            QuestDebugCommand.registerDevelopment(dispatcher);
            com.stardew.craft.command.CutsceneDebugCommand.registerDevelopment(dispatcher);
            FestivalDebugCommand.registerDevelopment(dispatcher);
        }
    }
}
