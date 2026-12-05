package com.stardew.craft.gametest;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Set gameTestNamespaces to stardewcraft_selected_tests and STARDEWCRAFT_GAMETEST_CASES
 * to comma-separated fully qualified Class#method names. Registration through Minecraft
 * preserves each method's template, native batch, assertion behavior and timeout.
 */
@GameTestHolder("stardewcraft_selected_tests")
public final class SelectedGameTests {
    private SelectedGameTests() {}

    @GameTestGenerator
    @SuppressWarnings("deprecation")
    public static Collection<TestFunction> selected() throws ReflectiveOperationException {
        String cases = System.getenv("STARDEWCRAFT_GAMETEST_CASES");
        if (cases == null || cases.isBlank()) return List.of();
        for (String selector : cases.split(",")) {
            String[] parts = selector.split("#", -1);
            if (parts.length != 2 || !parts[0].startsWith("com.stardew.craft."))
                throw new IllegalArgumentException("Invalid GameTest selector " + selector);
            Class<?> holder = Class.forName(parts[0], false, SelectedGameTests.class.getClassLoader());
            Method test = holder.getDeclaredMethod(parts[1], GameTestHelper.class);
            if (!test.isAnnotationPresent(GameTest.class))
                throw new IllegalArgumentException("Missing @GameTest on " + selector);
            GameTestRegistry.register(test);
        }
        return List.of();
    }
}
