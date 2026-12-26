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
import java.util.LinkedHashMap;
import java.util.Map;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class QuickActionInsertScreen extends WindowScreen {
    private final Screen parent;
    private final JsonObject action;
    private final java.util.function.Consumer<JsonArray> insert;
    private final GuideEditorUi ui;
    private final Map<String, UITextInput> values = new LinkedHashMap<>();
    private UIText statusText;
    private String status = "";

    QuickActionInsertScreen(Screen parent, JsonObject action, java.util.function.Consumer<JsonArray> insert) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.action = action;
        this.insert = insert;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        values.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 14, width - 28, "INSERT " + action.get("name").getAsString().toUpperCase(java.util.Locale.ROOT),
            GuideEditorUi.TEXT);
        var placeholders = new java.util.ArrayList<>(
            QuickActionStore.placeholders(action.getAsJsonArray("steps")));
        ui.text(null, 14, 38, width - 28, placeholders.isEmpty()
            ? "This action inserts " + action.getAsJsonArray("steps").size() + " editable steps."
            : "Provide each value once; it is reused for every matching placeholder.", GuideEditorUi.MUTED);
        int contentWidth = Math.max(100, Math.min(500, width - 32));
        int x = (width - contentWidth) / 2;
        ScrollComponent scroll = ui.scroll(null, x, 68, contentWidth, Math.max(60, height - 148));
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(contentWidth - 16));
        content.setHeight(new PixelConstraint(Math.max(1, placeholders.size() * 58)));
        scroll.addChild(content);
        for (int i = 0; i < placeholders.size(); i++) {
            String key = placeholders.get(i);
            int y = i * 58;
            ui.text(content, 6, y, contentWidth - 32, "${" + key + "}", GuideEditorUi.MUTED);
            values.put(key, ui.textInput(content, 6, y + 22, contentWidth - 32, 30,
                key, ""));
        }
        statusText = ui.text(null, x, height - 64, contentWidth, status, GuideEditorUi.DANGER);
        int y = height - 34;
        ui.button(null, width / 2 - 104, y, 96, 26, "Insert", this::submit);
        ui.button(null, width / 2 + 8, y, 96, 26, "Cancel", this::close);
        if (!values.isEmpty()) ui.focusComponent(values.values().iterator().next());
    }

    private void submit() {
        for (Map.Entry<String, UITextInput> entry : values.entrySet()) {
            if (entry.getValue().getText().isBlank()) {
                status = "Enter a value for ${" + entry.getKey() + "}.";
                statusText.setText(status);
                return;
            }
        }
        Map<String, String> resolved = new LinkedHashMap<>();
        for (Map.Entry<String, UITextInput> entry : values.entrySet()) {
            resolved.put(entry.getKey(), entry.getValue().getText().trim());
        }
        JsonArray steps = QuickActionStore.resolveTemplates(action.getAsJsonArray("steps"), resolved);
        insert.accept(steps);
        Client.MINECRAFT.setScreenAndShow(parent);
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
            if (!ui.activateFocused()) submit();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
