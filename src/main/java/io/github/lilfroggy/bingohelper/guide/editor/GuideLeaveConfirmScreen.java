package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import com.mojang.blaze3d.platform.InputConstants;

final class GuideLeaveConfirmScreen extends WindowScreen {
    private final GuideEditorScreen parent;
    private final GuideEditorUi ui;

    GuideLeaveConfirmScreen(GuideEditorScreen parent) {
        super(ElementaVersion.V10, true, false);
        this.parent = parent;
        this.ui = new GuideEditorUi(getWindow());
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int cardWidth = Math.min(460, width - 32);
        int x = (width - cardWidth) / 2;
        int y = Math.max(50, height / 2 - 86);
        ui.panel(null, x, y, cardWidth, 172, GuideEditorUi.SURFACE);
        ui.text(null, x + 20, y + 20, cardWidth - 40, "LEAVE THE EDITOR?", GuideEditorUi.TEXT);
        ui.text(null, x + 20, y + 58, cardWidth - 40,
            "The draft is autosaved. Your active guide is not affected.", GuideEditorUi.WARNING);
        ui.button(null, x + 20, y + 108, Math.min(170, cardWidth - 40), 28,
            "Keep editing", () -> Client.MINECRAFT.setScreenAndShow(parent));
        ui.button(null, x + cardWidth - Math.min(170, cardWidth - 40) - 20, y + 108,
            Math.min(170, cardWidth - 40), 28, "Return to menu",
            () -> Client.MINECRAFT.setScreenAndShow(new GuideEditorScreen()));
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            Client.MINECRAFT.setScreenAndShow(parent);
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
