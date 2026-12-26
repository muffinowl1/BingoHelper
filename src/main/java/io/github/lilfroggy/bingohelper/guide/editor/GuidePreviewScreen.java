package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.UIComponent;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.guide.GuideData;
import io.github.lilfroggy.bingohelper.guide.GuideParser;
import io.github.lilfroggy.bingohelper.guide.step.Step;
import io.github.lilfroggy.bingohelper.util.ChatLib;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;

/** A read-only preview that deserializes steps through the runtime guide parser. */
final class GuidePreviewScreen extends WindowScreen {
    private final Screen parent;
    private final GuideDraft draft;
    private final int startIndex;
    private final Step[] runtimeSteps;
    private final List<String> validationErrors;
    private final GuideEditorUi ui;
    private int testIndex;
    private boolean fullGuide;

    GuidePreviewScreen(Screen parent, GuideDraft draft, int startIndex) {
        super(ElementaVersion.V10, true, false);
        this.parent = parent;
        this.draft = draft;
        this.startIndex = startIndex >= 0 && startIndex < draft.steps().size() ? startIndex : 0;
        this.testIndex = this.startIndex;
        this.ui = new GuideEditorUi(getWindow());
        String guide = parent instanceof GuideEditorScreen editor ? editor.exportJson() : draft.toJson();
        this.validationErrors = GuideDraftStore.validationErrors(guide);
        Step[] parsed = null;
        if (validationErrors.isEmpty()) {
            GuideData data = GuideParser.toGuideData(guide);
            if (data != null) parsed = data.steps();
        }
        this.runtimeSteps = parsed;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        UIComponent header = ui.panel(null, 0, 0, width, 54, GuideEditorUi.SURFACE);
        ui.text(header, 14, 8, width - 28, "PLAYER PREVIEW", GuideEditorUi.TEXT);
        ui.text(header, 14, 30, width - 28,
            "Read-only test using BingoHelper's runtime deserializer and formatting.",
            GuideEditorUi.MUTED);
        int footerHeight = width < 520 ? 68 : 42;
        ScrollComponent scroll = ui.scroll(null, 12, 64, width - 24, Math.max(70, height - footerHeight - 76));
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(Math.max(1, width - 42)));
        scroll.addChild(content);
        if (!validationErrors.isEmpty()) {
            int y = 10;
            ui.text(content, 10, y, width - 64, "This guide is not valid for export yet:", GuideEditorUi.DANGER);
            y += 24;
            for (String error : validationErrors) {
                ui.text(content, 10, y, width - 64, error, GuideEditorUi.DANGER);
                y += 22;
            }
            content.setHeight(new PixelConstraint(y + 8));
        } else if (runtimeSteps == null) {
            ui.text(content, 10, 10, width - 64, "The runtime parser could not load this guide.",
                GuideEditorUi.DANGER);
            content.setHeight(new PixelConstraint(40));
        } else if (fullGuide) {
            ui.text(content, 10, 8, width - 64,
                "COMPLETE GUIDE  ·  " + runtimeSteps.length + " STEPS", GuideEditorUi.WARNING);
            int rowY = 36;
            for (int i = 0; i < runtimeSteps.length; i++) {
                Step step = runtimeSteps[i];
                ui.text(content, 10, rowY, width - 64, (i + 1) + ". " + step.type, GuideEditorUi.MUTED);
                String[] lines = stepInstruction(step).split("\\n", -1);
                for (int j = 0; j < Math.min(2, lines.length); j++) {
                    ui.text(content, 22, rowY + 18 + j * 18, width - 80,
                        ChatLib.replaceAmpersands(shorten(lines[j], Math.max(12, (width - 100) / 7))),
                        GuideEditorUi.TEXT);
                }
                rowY += 60;
            }
            content.setHeight(new PixelConstraint(Math.max(48, rowY)));
        } else if (runtimeSteps.length == 0) {
            ui.text(content, 10, 10, width - 64, "This guide has no steps.", GuideEditorUi.MUTED);
            content.setHeight(new PixelConstraint(40));
        } else {
            testIndex = Math.min(testIndex, runtimeSteps.length - 1);
            Step step = runtimeSteps[testIndex];
            JsonObject source = draft.step(testIndex);
            ui.text(content, 10, 8, width - 64,
                "TEST PREVIEW  ·  STEP " + (testIndex + 1) + " / " + runtimeSteps.length,
                GuideEditorUi.WARNING);
            String[] lines = stepInstruction(step).split("\\n", -1);
            int y = 38;
            for (int i = 0; i < Math.min(8, lines.length); i++) {
                ui.text(content, 10, y, width - 64,
                    ChatLib.replaceAmpersands(shorten(lines[i], Math.max(12, (width - 80) / 7))),
                    GuideEditorUi.TEXT);
                y += 20;
            }
            if (step.command() != null && !step.command().isBlank()) {
                ui.text(content, 10, y, width - 64, "Command: " + step.command(), GuideEditorUi.ACCENT);
                y += 22;
            }
            String navigation = step.navTo != null ? step.navTo.navTo :
                source.has("navTo") ? source.get("navTo").getAsString() : "";
            if (!navigation.isBlank()) {
                ui.text(content, 10, y, width - 64, "Navigation: " + navigation, GuideEditorUi.ACCENT);
                y += 22;
            }
            for (String property : List.of("waypoint", "outlineEntities", "highlightSlots")) {
                if (!source.has(property)) continue;
                ui.text(content, 10, y, width - 64,
                    shorten(property + ": " + source.get(property), Math.max(16, (width - 80) / 7)),
                    GuideEditorUi.MUTED);
                y += 22;
            }
            content.setHeight(new PixelConstraint(y + 12));
        }

        if (width < 520) {
            int y = height - 68;
            ui.button(null, 12, y, 72, 26, "Previous", () -> move(-1));
            ui.button(null, 90, y, 64, 26, "Next", () -> move(1));
            ui.button(null, 160, y, 128, 26, "Test selected", this::resetSelected);
            ui.button(null, 12, height - 34, 92, 26,
                fullGuide ? "Selected" : "Full Guide", this::toggleFullGuide);
            ui.button(null, width - 86, height - 34, 74, 26, "Done", this::returnToParent);
        } else {
            int y = height - 34;
            ui.button(null, 12, y, 82, 26, "Previous", () -> move(-1));
            ui.button(null, 100, y, 64, 26, "Next", () -> move(1));
            ui.button(null, 170, y, 142, 26, "Test from selected", this::resetSelected);
            ui.button(null, 318, y, 100, 26, fullGuide ? "Selected" : "Full Guide", this::toggleFullGuide);
            ui.button(null, width - 84, y, 72, 26, "Done", this::returnToParent);
        }
    }

    private void resetSelected() {
        fullGuide = false;
        testIndex = startIndex;
        buildUi();
    }

    private void toggleFullGuide() {
        fullGuide = !fullGuide;
        buildUi();
    }

    private void move(int direction) {
        if (runtimeSteps == null || runtimeSteps.length == 0) return;
        fullGuide = false;
        testIndex = Math.max(0, Math.min(runtimeSteps.length - 1, testIndex + direction));
        buildUi();
    }

    private void returnToParent() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            returnToParent();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if (keyCode == InputConstants.KEY_LEFT) {
            move(-1);
            return;
        }
        if (keyCode == InputConstants.KEY_RIGHT) {
            move(1);
            return;
        }
        if ((typedChar == '\n' || typedChar == '\r') && ui.activateFocused()) return;
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    private String stepInstruction(Step step) {
        try {
            return step.instruction();
        } catch (RuntimeException exception) {
            return step.globallyFormatted();
        }
    }

    private static String shorten(String text, int limit) {
        return text.length() <= limit ? text : text.substring(0, Math.max(0, limit - 1)) + "…";
    }
}
