package com.stardew.craft.event;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.stardew.craft.StardewCraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.List;

@GameTestHolder(StardewCraft.MODID)
@PrefixGameTestTemplate(false)
public final class CommandRegistrationGameTests {
    private CommandRegistrationGameTests() {}

    @GameTest(templateNamespace = StardewCraft.MODID, template = "ring_utilities")
    public static void releaseOmitsDevelopmentToolsButKeepsRepairs(GameTestHelper h) {
        for (boolean development : new boolean[]{false, true}) {
            var commands = new CommandDispatcher<CommandSourceStack>();
            CommandEventHandler.registerCommands(commands, development);
            for (String path : List.of("sccam", "stardew actor", "stardew debug tools",
                    "stardew debug spawn_wizard_tower", "stardew debug spawn_gourmand_cave",
                    "stardew weather test", "stardew quest debug", "stardew event debug",
                    "stardew festival flowerdance force")) {
                h.assertTrue((commands.findNode(List.of(path.split(" "))) != null) == development,
                        "Wrong command visibility for " + path);
            }
            for (String path : List.of("stardew admin", "stardew op", "stardew debug farm",
                    "stardew debug resort_restore", "stardew state repair", "stardew weather fixvanilla",
                    "stardew quest reset")) {
                h.assertTrue(commands.findNode(List.of(path.split(" "))) != null, "Missing command " + path);
            }
            var source = h.getLevel().getServer().createCommandSourceStack();
            var root = commands.getRoot().getChild("stardew");
            h.assertTrue(root.canUse(source.withPermission(0)) && root.getChild("announcement").canUse(source.withPermission(0)),
                    "Player commands became inaccessible");
            for (String branch : List.of("debug", "npc", "shop", "friendship_door", "monster", "splash",
                    "deco", "festival", "event")) {
                var node = root.getChild(branch);
                h.assertTrue(!node.canUse(source.withPermission(0)) && node.canUse(source.withPermission(2)),
                        "Wrong permissions for " + branch);
            }
            var nodes = new ArrayDeque<CommandNode<CommandSourceStack>>(commands.getRoot().getChildren());
            while (!nodes.isEmpty()) {
                var node = nodes.remove();
                nodes.addAll(node.getChildren());
                if (node.getChildren().isEmpty() && node.getCommand() == null && node.getRedirect() == null) {
                    h.fail("Unusable command " + commands.getPath(node));
                }
            }
        }
        h.succeed();
    }
}
