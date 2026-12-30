package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

final class GuideCapturePreviewScreen extends WindowScreen {
    private final List<GuideCaptureService.ComponentSuggestion> suggestions;
    private final List<Boolean> selected;
    private final GuideEditorUi ui;
    private final GuideGuiCapture liveCapture;
    private final Screen parentScreen;
    private UITextInput titleInput;

    GuideCapturePreviewScreen(List<GuideCaptureService.ComponentSuggestion> suggestions,
                              GuideGuiCapture liveCapture, Screen parentScreen) {
        super(ElementaVersion.V10, true, false);
        this.suggestions = suggestions;
        this.liveCapture = liveCapture;
        this.parentScreen = parentScreen;
        this.selected = new ArrayList<>();
        for (GuideCaptureService.ComponentSuggestion suggestion : suggestions) selected.add(suggestion.selected());
        this.ui = new GuideEditorUi(getWindow());
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int columns = width >= 760 ? 3 : (width >= 500 ? 2 : 1);
        int cardWidth = Math.min(columns == 3 ? 820 : (columns == 2 ? 560 : 460), width - 32);
        int cardX = (width - cardWidth) / 2;
        int rowCount = suggestions.isEmpty() ? 1 : (suggestions.size() + columns - 1) / columns;
        int cardHeight = Math.min(height - 24, Math.max(290, 126 + rowCount * 66));
        int cardY = Math.max(12, height / 2 - cardHeight / 2);
        ui.panel(null, cardX, cardY, cardWidth, cardHeight, GuideEditorUi.SURFACE);
        ui.text(null, cardX + 16, cardY + 12, cardWidth - 32, "CAPTURE STEP", GuideEditorUi.TEXT);
        titleInput = ui.textInput(null, cardX + 16, cardY + 38, cardWidth - 32, 30,
            "Short step title", "");
        ui.focusComponent(titleInput);

        int listY = cardY + 78;
        if (suggestions.isEmpty()) {
            ui.text(null, cardX + 16, listY + 8, cardWidth - 32,
                "No suggestions captured yet. Interact with the world or open a menu before capturing.",
                GuideEditorUi.MUTED);
        } else {
            int listHeight = Math.max(40, cardY + cardHeight - 48 - listY);
            ScrollComponent scroll = ui.scroll(null, cardX + 16, listY, cardWidth - 32, listHeight);
            UIContainer content = new UIContainer();
            content.setX(new PixelConstraint(0));
            content.setY(new PixelConstraint(0));
            content.setWidth(new PixelConstraint(cardWidth - 32));
            scroll.addChild(content);
            int columnWidth = Math.max(120, (cardWidth - 32 - (columns - 1) * 8) / columns);
            for (int i = 0; i < suggestions.size(); i++) {
                int index = i;
                GuideCaptureService.ComponentSuggestion suggestion = suggestions.get(i);
                String detail = suggestion.details().isEmpty()
                    ? suggestion.eventDetail()
                    : String.join(" | ", suggestion.details());
                String label = selected.get(index) ? "✓ " + suggestion.label() : suggestion.label();
                String description = wrapCaptureText(detail.replace("\n", " ").trim(), columnWidth - 18);
                int column = i % columns;
                int row = i / columns;
                int optionHeight = 58;
                ui.option(content, column * (columnWidth + 8), row * 66, columnWidth, optionHeight,
                    label, description, selected.get(index) ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
                    () -> {
                        if (suggestion.type() == GuideCaptureService.Type.CHAT) {
                            GuideCaptureService.toggleChatSelection(selected, suggestions, index);
                        } else {
                            selected.set(index, !selected.get(index));
                        }
                        buildUi();
                    });
            }
            content.setHeight(new PixelConstraint(Math.max(1, rowCount * 66)));
        }

        ui.button(null, cardX + 16, cardY + cardHeight - 38, 130, 28,
            "Cancel", this::cancel);
        ui.button(null, cardX + 154, cardY + cardHeight - 38, 150, 28,
            "Save and Continue", () -> save(true));
        ui.button(null, cardX + cardWidth - 146, cardY + cardHeight - 38, 130, 28,
            "Save", () -> save(false));
    }

    private String wrapCaptureText(String value, int maximumWidth) {
        if (value.isBlank()) return "";
        List<String> wrapped = new ArrayList<>();
        String remaining = value.trim();
        while (!remaining.isEmpty()) {
            if (ui.textWidth(remaining) <= maximumWidth) {
                wrapped.add(remaining);
                break;
            }
            int split = -1;
            for (int i = 1; i < remaining.length(); i++) {
                if (ui.textWidth(remaining.substring(0, i)) > maximumWidth) break;
                if (Character.isWhitespace(remaining.charAt(i - 1))) split = i;
            }
            if (split <= 0) {
                int end = 1;
                while (end < remaining.length() &&
                    ui.textWidth(remaining.substring(0, end + 1)) <= maximumWidth) end++;
                split = end;
            }
            wrapped.add(remaining.substring(0, split).trim());
            remaining = remaining.substring(split).trim();
        }
        return String.join("\n", wrapped);
    }

    private void cancel() {
        GuideCaptureService.clear();
        Client.MINECRAFT.setScreenAndShow(parentScreen);
    }

    private void save(boolean continueRecording) {
        String title = titleInput == null ? "" : titleInput.getText().trim();
        if (title.isBlank()) {
            titleInput = ui.textInput(null, 16, 38, width - 32, 30, "Enter a short step title", "");
            ui.focusComponent(titleInput);
            return;
        }
        JsonObject step = null;
        GuideCaptureService.ComponentSuggestion selectedSuggestion = null;
        for (GuideCaptureService.Type priority : List.of(
            GuideCaptureService.Type.GUI,
            GuideCaptureService.Type.SLOT_CLICK,
            GuideCaptureService.Type.CHAT,
            GuideCaptureService.Type.TARGET,
            GuideCaptureService.Type.LOCATION)) {
            if (selectedSuggestion != null) break;
            for (int i = 0; i < suggestions.size(); i++) {
                if (selected.get(i) && suggestions.get(i).type() == priority) {
                    selectedSuggestion = suggestions.get(i);
                    break;
                }
            }
        }
        if (selectedSuggestion != null) step = stepForSuggestion(selectedSuggestion, title);
        if (step == null) step = new JsonObject();
        step.addProperty("instruction", title);
        if (!step.has("type")) step.addProperty("type", "message");
        if ("message".equals(step.get("type").getAsString()) && !step.has("criteria")) {
            step.addProperty("criteria", title);
        }

        GuideEditorScreen editor = new GuideEditorScreen();
        int capturedIndex = editor.openCapturedWorldStep(step, title);
        if (continueRecording) {
            GuideCaptureService.clear();
            Client.MINECRAFT.setScreenAndShow(parentScreen);
        } else {
            GuideCaptureService.clear();
            if (capturedIndex >= 0) {
                Client.MINECRAFT.setScreenAndShow(
                    new GuideInWorldStepEditorScreen(editor, editor.draftForEditor(), capturedIndex));
            } else {
                Client.MINECRAFT.setScreenAndShow(editor);
            }
        }
    }

    private JsonObject stepForSuggestion(GuideCaptureService.ComponentSuggestion suggestion, String title) {
        JsonObject step = new JsonObject();
        switch (suggestion.type()) {
            case CHAT -> {
                step.addProperty("type", "message");
                step.addProperty("criteria", suggestion.eventDetail().replace("\n", " ").trim());
            }
            case GUI -> {
                GuideGuiCapture live = liveCapture;
                if (!live.title().isBlank() || live.slotIndex() != null) {
                    boolean clickedSlot = live.slotIndex() != null && hasRecentSlotClick();
                    step.addProperty("type", clickedSlot ? "clickSlot" : "guiItem");
                    step.addProperty("guiName", live.title());
                    if (live.slotIndex() != null) step.addProperty("slotIndex", live.slotIndex());
                    if (!live.skyblockId().isBlank()) step.addProperty("skyblockId", live.skyblockId());
                    if (!live.itemName().isBlank() || !live.lore().isEmpty()) {
                        JsonArray has = new JsonArray();
                        if (!live.itemName().isBlank()) has.add(live.itemName());
                        live.lore().stream().filter(line -> !line.isBlank()).forEach(has::add);
                        if (!has.isEmpty()) step.add("has", has);
                    }
                    step.addProperty("playerInv", live.playerInventory());
                } else {
                    step.addProperty("type", "guiItem");
                    String fallbackTitle = firstDetail(suggestion.details()).trim();
                    if (fallbackTitle.startsWith("Closed menu: ")) {
                        fallbackTitle = fallbackTitle.substring("Closed menu: ".length()).trim();
                    } else if (fallbackTitle.startsWith("Menu: ")) {
                        fallbackTitle = fallbackTitle.substring("Menu: ".length()).trim();
                    }
                    step.addProperty("guiName", fallbackTitle);
                }
            }
            case SLOT_CLICK -> {
                GuideGuiCapture live = liveCapture;
                step.addProperty("type", "clickSlot");
                step.addProperty("guiName", live.title());
                if (live.slotIndex() != null) step.addProperty("slotIndex", live.slotIndex());
                if (!live.skyblockId().isBlank()) step.addProperty("skyblockId", live.skyblockId());
                if (!live.itemName().isBlank() || !live.lore().isEmpty()) {
                    JsonArray has = new JsonArray();
                    if (!live.itemName().isBlank()) has.add(live.itemName());
                    live.lore().stream().filter(line -> !line.isBlank()).forEach(has::add);
                    if (!has.isEmpty()) step.add("has", has);
                }
                step.addProperty("playerInv", live.playerInventory());
            }
            case LOCATION -> {
                step.addProperty("type", "area");
                String detail = suggestion.eventDetail();
                if (detail.startsWith("Position ")) {
                    GuideInWorldStepEditorModel.applyLocationCapture(
                        step, detail.substring("Position ".length()));
                }
            }
            case TARGET -> {
                step.addProperty("type", "message");
                String[] parts = suggestion.eventDetail().split("\\|", 3);
                String targetName = parts.length > 0 ? parts[0].trim() : "";
                String targetType = parts.length > 1 ? parts[1].trim() : "";
                JsonObject predicate = new JsonObject();
                predicate.addProperty("line", "NEAREST");
                if (!targetType.isBlank()) predicate.addProperty("type", targetType);
                String[] coordinates = parts.length > 2 ? parts[2].trim().replace(",", " ").split("\\s+") : new String[0];
                if (coordinates.length >= 3) {
                    try {
                        JsonArray position = new JsonArray();
                        position.add(Double.parseDouble(coordinates[0]));
                        position.add(Double.parseDouble(coordinates[1]));
                        position.add(Double.parseDouble(coordinates[2]));
                        predicate.add("position", position);
                    } catch (NumberFormatException ignored) {
                    }
                }
                JsonArray outlines = new JsonArray();
                outlines.add(predicate);
                step.add("outlineEntities", outlines);
                if (!targetName.isBlank()) step.addProperty("navTo", targetName);
            }
            default -> step.addProperty("type", "message");
        }
        return step;
    }

    private static String firstDetail(List<String> details) {
        return details.isEmpty() ? "" : details.get(0);
    }

    private static boolean hasRecentSlotClick() {
        for (GuideCaptureService.EventRecord event : GuideCaptureService.history()) {
            if (event.type() == GuideCaptureService.Type.SLOT_CLICK) return true;
        }
        return false;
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
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
