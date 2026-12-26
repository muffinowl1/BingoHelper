package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideRequirementSetScreen extends WindowScreen {
    private final Screen parent;
    private final String type;
    private final Consumer<JsonObject> apply;
    private final GuideEditorUi ui;
    private List<Path> sets = List.of();
    private int selected = -1;
    private String status = "";

    GuideRequirementSetScreen(Screen parent, String type, Consumer<JsonObject> apply) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.type = type;
        this.apply = apply;
        refresh();
    }

    private void refresh() {
        try {
            sets = GuideRequirementSetStore.list(type);
        } catch (IOException | RuntimeException exception) {
            sets = List.of();
            status = exception.getMessage() == null ? "Could not read saved item sets." : exception.getMessage();
        }
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 14, width - 28, type.equals("enchant") ? "ENCHANTMENT SETS" : "REFORGE SETS",
            GuideEditorUi.TEXT);
        ui.text(null, 14, 38, width - 28, type.equals("enchant")
            ? "Reusable exact item-ID to lore-phrase requirements."
            : "Reusable exact item-ID to reforge-name requirements.", GuideEditorUi.MUTED);
        int contentWidth = Math.max(100, Math.min(560, width - 32));
        int x = (width - contentWidth) / 2;
        int listHeight = Math.max(60, height - 160);
        ScrollComponent scroll = ui.scroll(null, x, 66, contentWidth, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(contentWidth - 16));
        content.setHeight(new PixelConstraint(Math.max(1, sets.size() * 48)));
        scroll.addChild(content);
        for (int i = 0; i < sets.size(); i++) {
            int index = i;
            try {
                JsonObject set = GuideRequirementSetStore.load(sets.get(index));
                String name = set.get("name").getAsString();
                int count = set.getAsJsonObject("items").size();
                ui.option(content, 2, i * 48, contentWidth - 34, 42,
                    name + " · " + count + " items", "Select to apply or remove this set.", () -> {
                        selected = index;
                        buildUi();
                    });
            } catch (IOException | RuntimeException exception) {
                ui.button(content, 2, i * 48, contentWidth - 34, 42,
                    sets.get(index).getFileName() + " (invalid)", () -> {
                        selected = index;
                        status = "This saved item set is invalid.";
                        buildUi();
                    });
            }
        }
        if (sets.isEmpty()) ui.text(null, x, 74, contentWidth, "No saved sets of this type yet.", GuideEditorUi.MUTED);
        if (!status.isBlank()) ui.text(null, x, height - 64, contentWidth, status,
            status.startsWith("Could not") ? GuideEditorUi.DANGER : GuideEditorUi.WARNING);
        int buttonWidth = Math.min(120, (contentWidth - 16) / 3);
        int buttonX = (width - (buttonWidth * 3 + 16)) / 2;
        ui.button(null, buttonX, height - 34, buttonWidth, 26, "Apply", this::insert);
        ui.button(null, buttonX + buttonWidth + 8, height - 34, buttonWidth, 26, "Delete", this::delete);
        ui.button(null, buttonX + (buttonWidth + 8) * 2, height - 34, buttonWidth, 26, "Done", this::close);
    }

    private void insert() {
        if (selected < 0 || selected >= sets.size()) {
            status = "Select a saved set first.";
            buildUi();
            return;
        }
        try {
            JsonObject set = GuideRequirementSetStore.load(sets.get(selected));
            apply.accept(set.getAsJsonObject("items").deepCopy());
            Client.MINECRAFT.setScreenAndShow(parent);
        } catch (IOException | RuntimeException exception) {
            status = exception.getMessage() == null ? "Could not apply this item set." : exception.getMessage();
            buildUi();
        }
    }

    private void delete() {
        if (selected < 0 || selected >= sets.size()) {
            status = "Select a saved set first.";
            buildUi();
            return;
        }
        try {
            GuideRequirementSetStore.delete(sets.get(selected).getFileName().toString());
            refresh();
            selected = Math.min(selected, sets.size() - 1);
            status = "Saved item set deleted.";
        } catch (IOException | RuntimeException exception) {
            status = exception.getMessage() == null ? "Could not delete this item set." : exception.getMessage();
        }
        buildUi();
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
            if (!ui.activateFocused()) insert();
            return;
        }
        if (keyCode == InputConstants.KEY_DELETE) {
            delete();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
