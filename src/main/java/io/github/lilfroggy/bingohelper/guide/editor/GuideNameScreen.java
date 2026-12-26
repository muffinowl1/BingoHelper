package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.util.function.Consumer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideNameScreen extends WindowScreen {
    private final Screen parent;
    private final Consumer<String> onSave;
    private final String title;
    private final GuideEditorUi ui;
    private UITextInput nameField;
    private String error = "";

    GuideNameScreen(Screen parent, Consumer<String> onSave) {
        this(parent, onSave, "Create New Guide");
    }

    GuideNameScreen(Screen parent, Consumer<String> onSave, String title) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.onSave = onSave;
        this.title = title;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int fieldWidth = Math.min(420, Math.max(180, width - 32));
        int x = (width - fieldWidth) / 2;
        int y = height / 2 - 36;
        ui.text(null, x, y - 54, fieldWidth, title, GuideEditorUi.TEXT);
        ui.text(null, x, y - 28, fieldWidth,
            "Give this draft a name. It will not replace your active guide.", GuideEditorUi.MUTED);
        nameField = ui.textInput(null, x, y, fieldWidth, 32, "Guide name", "");
        ui.focusComponent(nameField);
        ui.button(null, x, y + 48, (fieldWidth - 8) / 2, 30, "Continue", this::submit);
        ui.button(null, x + (fieldWidth - 8) / 2 + 8, y + 48, (fieldWidth - 8) / 2, 30,
            "Cancel", this::cancel);
        if (!error.isBlank()) ui.text(null, x, y + 88, fieldWidth, error, GuideEditorUi.DANGER);
    }

    private void submit() {
        String value = nameField.getText().trim();
        if (value.isBlank()) {
            error = "Enter a guide name.";
            initScreen(width, height);
            return;
        }
        onSave.accept(value);
    }

    private void cancel() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    @Override
    public void onClose() {
        cancel();
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            cancel();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) submit();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
