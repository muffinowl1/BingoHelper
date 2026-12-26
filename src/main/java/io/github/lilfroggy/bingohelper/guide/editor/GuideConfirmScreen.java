package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideConfirmScreen extends WindowScreen {
    private final Screen parent;
    private final Runnable onConfirm;
    private final GuideEditorUi ui;
    private final String title;
    private final String warning;
    private final String detail;
    private final String confirmLabel;

    GuideConfirmScreen(Screen parent, Runnable onConfirm) {
        this(parent, "APPLY THIS GUIDE?",
            "This replaces the active guide and resets its progress and navigation.",
            "Saving a draft does not affect the active guide.", "Apply and replace active guide", onConfirm);
    }

    GuideConfirmScreen(Screen parent, String title, String warning, String detail,
                       String confirmLabel, Runnable onConfirm) {
        super(ElementaVersion.V10, true, false);
        this.parent = parent;
        this.onConfirm = onConfirm;
        this.ui = new GuideEditorUi(getWindow());
        this.title = title;
        this.warning = warning;
        this.detail = detail;
        this.confirmLabel = confirmLabel;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int cardWidth = Math.min(460, width - 32);
        int x = (width - cardWidth) / 2;
        int y = Math.max(50, height / 2 - 100);
        ui.panel(null, x, y, cardWidth, 190, GuideEditorUi.SURFACE);
        ui.text(null, x + 20, y + 20, cardWidth - 40, title, GuideEditorUi.TEXT);
        ui.text(null, x + 20, y + 58, cardWidth - 40, warning, GuideEditorUi.WARNING);
        ui.text(null, x + 20, y + 90, cardWidth - 40, detail, GuideEditorUi.MUTED);
        int buttonWidth = Math.min(250, cardWidth - 32);
        ui.button(null, x + (cardWidth - buttonWidth) / 2, y + 126, buttonWidth, 28,
            confirmLabel, onConfirm);
        ui.button(null, x + (cardWidth - Math.min(110, cardWidth - 32)) / 2, y + 160,
            Math.min(110, cardWidth - 32), 26, "Cancel", this::cancel);
    }

    private void cancel() {
        Client.MINECRAFT.setScreenAndShow(parent);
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
        if ((typedChar == '\n' || typedChar == '\r') && ui.activateFocused()) return;
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
