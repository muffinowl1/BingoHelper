package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.io.IOException;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class QuickActionEditorScreen extends WindowScreen {
    private final Screen parent;
    private final JsonObject action;
    private final String fileName;
    private final Runnable onSaved;
    private final GuideEditorUi ui;
    private UITextInput nameField;
    private UITextInput descriptionField;
    private UITextInput categoryField;
    private UITextInput tagsField;
    private int selected = -1;
    private int offset;
    private String status = "";

    QuickActionEditorScreen(Screen parent, JsonObject action, String fileName, Runnable onSaved) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.action = action;
        this.fileName = fileName;
        this.onSaved = onSaved;
        if (action.getAsJsonArray("steps").size() > 0) selected = 0;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 12, 10, width - 24, "EDIT QUICK ACTION", GuideEditorUi.TEXT);
        ui.text(null, 12, 32, width - 24,
            "Reusable sequence; inserted steps become independent editable copies.", GuideEditorUi.MUTED);
        int fieldWidth = Math.max(120, Math.min(420, width - 32));
        int fieldX = (width - fieldWidth) / 2;
        nameField = ui.textInput(null, fieldX, 62, fieldWidth, 28, "Action name", action.get("name").getAsString());
        descriptionField = ui.textInput(null, fieldX, 96, fieldWidth, 28, "Description",
            action.has("description") ? action.get("description").getAsString() : "");
        categoryField = ui.textInput(null, fieldX, 130, fieldWidth, 28, "Category",
            action.has("category") ? action.get("category").getAsString() : "General");
        tagsField = ui.textInput(null, fieldX, 164, fieldWidth, 28, "Tags, comma-separated", tagsString());
        int listY = 204;
        int listHeight = Math.max(60, height - 346);
        ScrollComponent scroll = ui.scroll(null, 12, listY, width - 24, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(width - 40));
        content.setHeight(new PixelConstraint(Math.max(1, action.getAsJsonArray("steps").size() * 48)));
        scroll.addChild(content);
        for (int i = 0; i < action.getAsJsonArray("steps").size(); i++) {
            final int index = i;
            JsonObject step = action.getAsJsonArray("steps").get(i).getAsJsonObject();
            String type = step.has("type") ? step.get("type").getAsString() : "unknown";
            String instruction = step.has("instruction") ? step.get("instruction").getAsString() : "";
            boolean isSelected = i == selected;
            ui.option(content, 2, i * 48, width - 50, 42,
                (isSelected ? "[SELECTED] " : "") + (i + 1) + ". " + type,
                isSelected ? "Selected step. " + shorten(instruction, Math.max(20, width / 10))
                    : shorten(instruction, Math.max(20, width / 10)),
                isSelected ? GuideEditorUi.SELECTION_PRIMARY : GuideEditorUi.BUTTON, () -> {
                    if (!commitMetadata()) return;
                    selected = index;
                    buildUi();
                });
        }
        int columns = 3;
        int buttonWidth = Math.max(60, (width - 32 - 12) / columns);
        int buttonX = (width - (buttonWidth * columns + 12)) / 2;
        int buttonY = height - 106;
        ui.button(null, buttonX, buttonY, buttonWidth, 28, "Add Step", () -> {
            if (!commitMetadata()) return;
            Client.MINECRAFT.setScreenAndShow(new GuideStepTypeScreen(this, type -> {
                JsonObject step = type.createStep();
                action.getAsJsonArray("steps").add(step);
                selected = action.getAsJsonArray("steps").size() - 1;
                Client.MINECRAFT.setScreenAndShow(new GuideStepEditorScreen(this, step, this::rebuild));
            }));
        });
        ui.button(null, buttonX + buttonWidth + 6, buttonY, buttonWidth, 28, "Edit", this::edit);
        ui.button(null, buttonX + (buttonWidth + 6) * 2, buttonY, buttonWidth, 28, "Duplicate", this::duplicate);
        ui.button(null, buttonX, buttonY + 34, buttonWidth, 28, "Delete", this::delete);
        ui.button(null, buttonX + buttonWidth + 6, buttonY + 34, buttonWidth, 28, "Move Up", () -> move(-1));
        ui.button(null, buttonX + (buttonWidth + 6) * 2, buttonY + 34, buttonWidth, 28, "Move Down", () -> move(1));
        if (!status.isBlank()) ui.text(null, 12, height - 134, width - 24, status,
            status.equals("Step duplicated.") ? GuideEditorUi.GOOD : GuideEditorUi.DANGER);
        ui.button(null, 12, height - 32, buttonWidth, 26, "Save Action", this::save);
        ui.button(null, width - buttonWidth - 12, height - 32, buttonWidth, 26, "Cancel",
            () -> Client.MINECRAFT.setScreenAndShow(parent));
    }

    private void edit() {
        if (!commitMetadata()) return;
        if (!hasSelection()) return;
        JsonObject step = action.getAsJsonArray("steps").get(selected).getAsJsonObject();
        Client.MINECRAFT.setScreenAndShow(new GuideStepEditorScreen(this, step, this::rebuild));
    }

    private void duplicate() {
        if (!commitMetadata()) return;
        try {
            JsonArray duplicatedSteps = QuickActionStore.duplicateStep(action.getAsJsonArray("steps"), selected);
            action.add("steps", duplicatedSteps);
            selected++;
            status = "Step duplicated.";
            rebuild();
        } catch (IllegalArgumentException exception) {
            status = exception.getMessage();
            rebuild();
        }
    }

    private void delete() {
        if (!commitMetadata()) return;
        if (!hasSelection()) return;
        action.getAsJsonArray("steps").remove(selected);
        selected = Math.min(selected, action.getAsJsonArray("steps").size() - 1);
        rebuild();
    }

    private void move(int direction) {
        if (!commitMetadata()) return;
        int target = selected + direction;
        JsonArray steps = action.getAsJsonArray("steps");
        if (!hasSelection() || target < 0 || target >= steps.size()) return;
        JsonObject moving = steps.get(selected).getAsJsonObject();
        JsonObject other = steps.get(target).getAsJsonObject();
        steps.set(selected, other);
        steps.set(target, moving);
        selected = target;
        rebuild();
    }

    private void save() {
        if (!commitMetadata()) return;
        String name = nameField.getText().trim();
        if (name.isBlank()) { status = "Enter an action name."; return; }
        if (action.getAsJsonArray("steps").isEmpty()) { status = "Add at least one step."; return; }
        try {
            QuickActionStore.save(fileName, action);
            onSaved.run();
            Client.MINECRAFT.setScreenAndShow(parent);
        } catch (IOException | IllegalArgumentException exception) {
            status = exception.getMessage() == null ? "Could not save the action." : exception.getMessage();
        }
    }

    private boolean commitMetadata() {
        if (nameField == null || descriptionField == null || categoryField == null || tagsField == null) return true;
        String name = nameField.getText().trim();
        if (name.isBlank()) {
            status = "Enter an action name.";
            buildUi();
            return false;
        }
        action.addProperty("name", name);
        action.addProperty("description", descriptionField.getText().trim());
        String category = categoryField.getText().trim();
        action.addProperty("category", category.isBlank() ? "General" : category);
        JsonArray tags = new JsonArray();
        for (String tag : tagsField.getText().split(",")) if (!tag.isBlank()) tags.add(tag.trim());
        action.add("tags", tags);
        status = "";
        return true;
    }

    private boolean hasSelection() {
        return selected >= 0 && selected < action.getAsJsonArray("steps").size();
    }

    private String tagsString() {
        if (!action.has("tags") || !action.get("tags").isJsonArray()) return "";
        java.util.List<String> tags = new java.util.ArrayList<>();
        for (var tag : action.getAsJsonArray("tags")) tags.add(tag.getAsString());
        return String.join(", ", tags);
    }

    private void rebuild() {
        buildUi();
    }

    private static String shorten(String value, int limit) {
        String line = value.replace('\n', ' ');
        return line.length() <= limit ? line : line.substring(0, limit - 1) + "…";
    }

    @Override
    public void onClose() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            Client.MINECRAFT.setScreenAndShow(parent);
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(modifiers.isShift());
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) save();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
