package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import com.mojang.blaze3d.platform.InputConstants;

final class GuideGuiCaptureResultScreen extends WindowScreen {
    private final GuideEditorScreen editor;
    private final GuideGuiCapture capture;
    private final GuideEditorUi ui;

    GuideGuiCaptureResultScreen(GuideEditorScreen editor, GuideGuiCapture capture) {
        super(ElementaVersion.V10, true, false);
        this.editor = editor;
        this.capture = capture;
        this.ui = new GuideEditorUi(getWindow());
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int cardWidth = Math.min(540, width - 32);
        int x = (width - cardWidth) / 2;
        int y = Math.max(24, height / 2 - 170);
        ui.panel(null, x, y, cardWidth, Math.min(height - 48, 390), GuideEditorUi.SURFACE);
        ui.text(null, x + 16, y + 14, cardWidth - 32, "CAPTURED MENU DATA", GuideEditorUi.TEXT);
        ui.text(null, x + 16, y + 42, cardWidth - 32,
            "Menu title: " + (capture.title().isBlank() ? "(not captured)" : capture.title()),
            GuideEditorUi.MUTED);
        int row = y + 68;
        if (capture.slotIndex() == null) {
            ui.text(null, x + 16, row, cardWidth - 32,
                capture.title().isBlank()
                    ? "No menu was detected. Reopen a container and arm recording again."
                    : "No slot was under the cursor. The title can create a GUI Open step.",
                GuideEditorUi.WARNING);
            row += 32;
        } else {
            ui.text(null, x + 16, row, cardWidth - 32, "Container slot: " + capture.slotIndex() +
                (capture.playerInventory() ? " (player inventory)" : " (menu inventory)"), GuideEditorUi.MUTED);
            row += 22;
            ui.text(null, x + 16, row, cardWidth - 32,
                "SkyBlock ID: " + (capture.skyblockId().isBlank() ? "(not present)" : capture.skyblockId()),
                GuideEditorUi.MUTED);
            row += 22;
            ui.text(null, x + 16, row, cardWidth - 32,
                "Item: " + (capture.itemName().isBlank() ? "(empty)" : capture.itemName()),
                GuideEditorUi.MUTED);
            row += 22;
            ui.text(null, x + 16, row, cardWidth - 32,
                "Matching text conditions: " +
                    (capture.lore().size() + (capture.itemName().isBlank() ? 0 : 1)),
                GuideEditorUi.MUTED);
            row += 30;
        }
        int buttonWidth = Math.max(80, (cardWidth - 42) / 2);
        if (!capture.title().isBlank()) {
            ui.button(null, x + 16, row, cardWidth - 32, 28,
                "Create GUI Open step", () -> create("guiOpen"));
            row += 34;
        }
        if (capture.slotIndex() != null) {
            ui.button(null, x + 16, row, buttonWidth, 28, "Create GUI Item step", () -> create("guiItem"));
            ui.button(null, x + 26 + buttonWidth, row, buttonWidth, 28,
                "Create GUI Click step", () -> create("clickSlot"));
            row += 34;
        }
        ui.button(null, x + 16, row, buttonWidth, 28, "Capture another slot", editor::continueGuiRecording);
        ui.button(null, x + 26 + buttonWidth, row, buttonWidth, 28, "Back to Editor",
            () -> Client.MINECRAFT.setScreenAndShow(editor));
    }

    private void create(String type) {
        editor.addCapturedGuiStep(type, capture);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            Client.MINECRAFT.setScreenAndShow(editor);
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
