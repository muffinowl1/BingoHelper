package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.UIText;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideLibraryMetadataScreen extends WindowScreen {
    private final Screen parent;
    private final JsonObject item;
    private final String existingFileName;
    private final Consumer<String> saved;
    private final GuideEditorUi ui;
    private UITextInput name;
    private UITextInput description;
    private UITextInput category;
    private UITextInput tags;
    private UIText statusText;
    private String status = "";

    GuideLibraryMetadataScreen(Screen parent, JsonObject item, String existingFileName, Consumer<String> saved) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.item = item;
        this.existingFileName = existingFileName;
        this.saved = saved;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int fieldWidth = Math.max(140, Math.min(460, width - 32));
        int x = (width - fieldWidth) / 2;
        ui.text(null, x, 18, fieldWidth, "LIBRARY TEMPLATE DETAILS", GuideEditorUi.TEXT);
        ui.text(null, x, 42, fieldWidth, "Metadata remains in the reusable library, not the guide JSON.", GuideEditorUi.MUTED);
        int scrollHeight = Math.max(70, height - 150);
        ScrollComponent fieldScroll = ui.scroll(null, x, 70, fieldWidth, scrollHeight);
        UIContainer fields = new UIContainer();
        fields.setX(new PixelConstraint(0));
        fields.setY(new PixelConstraint(0));
        fields.setWidth(new PixelConstraint(fieldWidth - 16));
        fields.setHeight(new PixelConstraint(264));
        fieldScroll.addChild(fields);
        ui.text(fields, 4, 0, fieldWidth - 24, "Name", GuideEditorUi.MUTED);
        name = ui.textInput(fields, 4, 20, fieldWidth - 24, 30, "Name", text("name", ""));
        ui.text(fields, 4, 64, fieldWidth - 24, "Description", GuideEditorUi.MUTED);
        description = ui.textInput(fields, 4, 84, fieldWidth - 24, 30,
            "Description", text("description", ""));
        ui.text(fields, 4, 128, fieldWidth - 24, "Category", GuideEditorUi.MUTED);
        category = ui.textInput(fields, 4, 148, fieldWidth - 24, 30,
            "Category", text("category", "General"));
        ui.text(fields, 4, 192, fieldWidth - 24, "Tags, comma-separated", GuideEditorUi.MUTED);
        tags = ui.textInput(fields, 4, 212, fieldWidth - 24, 30, "Tags", tagsString());
        ui.focusComponent(name);
        int y = height - 34;
        ui.button(null, width / 2 - 104, y, 96, 26, "Save", this::save);
        ui.button(null, width / 2 + 8, y, 96, 26, "Cancel", this::close);
        statusText = ui.text(null, x, height - 62, fieldWidth, status,
            status.startsWith("Could not") ? GuideEditorUi.DANGER : GuideEditorUi.WARNING);
    }

    private String text(String key, String fallback) {
        return item.has(key) && item.get(key).isJsonPrimitive() ? item.get(key).getAsString() : fallback;
    }

    private String tagsString() {
        if (!item.has("tags") || !item.get("tags").isJsonArray()) return "";
        List<String> values = new ArrayList<>();
        for (var tag : item.getAsJsonArray("tags")) values.add(tag.getAsString());
        return String.join(", ", values);
    }

    private void save() {
        String itemName = name.getText().trim();
        if (itemName.isBlank()) {
            setStatus("Enter a library item name.");
            return;
        }
        try {
            String fileName = existingFileName == null ? GuideLibraryStore.fileName(itemName) : existingFileName;
            Path target = GuideLibraryStore.DIRECTORY.resolve(fileName);
            if (existingFileName == null && Files.exists(target)) {
                setStatus("An item with that name already exists; edit its name to create a copy.");
                return;
            }
            item.addProperty("name", itemName);
            item.addProperty("description", description.getText().trim());
            String categoryValue = category.getText().trim();
            item.addProperty("category", categoryValue.isBlank() ? "General" : categoryValue);
            JsonArray tagArray = new JsonArray();
            for (String tag : tags.getText().split(",")) {
                String clean = tag.trim();
                if (!clean.isEmpty() && !contains(tagArray, clean)) tagArray.add(clean);
            }
            item.add("tags", tagArray);
            GuideLibraryStore.save(fileName, item);
            saved.accept(fileName);
            Client.MINECRAFT.setScreenAndShow(parent);
        } catch (IOException | IllegalArgumentException exception) {
            setStatus(exception.getMessage() == null ? "Could not save the library item." : exception.getMessage());
        }
    }

    private void setStatus(String message) {
        status = message;
        if (statusText != null) {
            statusText.setText(message);
            statusText.setColor(message.startsWith("Could not") ? GuideEditorUi.DANGER : GuideEditorUi.WARNING);
        }
    }

    private static boolean contains(JsonArray values, String value) {
        for (var element : values) if (element.getAsString().equalsIgnoreCase(value)) return true;
        return false;
    }

    private void close() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    @Override
    public void onClose() {
        close();
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            close();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) save();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
