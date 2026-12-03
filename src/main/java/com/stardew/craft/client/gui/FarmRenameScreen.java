package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvNamingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Free-form rename (buildings, animals, pets): TitleTextInputMenu — wide box, OK and paste, no dice. */
public final class FarmRenameScreen extends SdvNamingScreen {
    private final Consumer<String> submit;
    private final int maximumLength;

    public FarmRenameScreen(Screen parent, Component title, String value, Consumer<String> submit) {
        this(parent, title, value, 32, FarmFolioScreen.ui("name_hint"), submit);
    }

    public FarmRenameScreen(Screen parent, Component title, String value, int maximumLength, Component hint,
                            Consumer<String> submit) {
        super(parent, title, value == null ? "" : value, null, true, maximumLength, hint);
        this.submit = submit;
        this.maximumLength = maximumLength;
    }

    public static boolean valid(String text) {
        return !text.isBlank()
                && text.length() <= 32
                && text.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 0xA7);
    }

    @Override
    protected boolean accepts(String text) {
        return valid(text) && text.length() <= maximumLength;
    }

    @Override
    protected void done(String name) {
        minecraft.setScreen(parent());
        submit.accept(name);
    }
}
