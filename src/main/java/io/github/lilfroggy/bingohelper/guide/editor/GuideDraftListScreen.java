package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.platform.InputConstants;

final class GuideDraftListScreen extends WindowScreen {
    private final GuideEditorScreen parent;
    private final GuideEditorUi ui;
    private List<Path> drafts = List.of();
    private String status = "";
    private Path selected;
    private boolean confirmDelete;

    GuideDraftListScreen(GuideEditorScreen parent) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        refresh();
    }

    private void refresh() {
        try {
            drafts = GuideDraftStore.list();
        } catch (IOException exception) {
            status = "Could not read the draft folder: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage());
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
        ui.text(null, 14, 14, width - 28, "SAVED DRAFTS", GuideEditorUi.TEXT);
        ui.text(null, 14, 38, width - 28, "Opening a draft does not change the active guide.", GuideEditorUi.MUTED);

        int columns = width >= 900 ? 3 : (width >= 560 ? 2 : 1);
        int contentWidth = Math.max(100, Math.min(columns == 3 ? 900 : (columns == 2 ? 660 : 620), width - 32));
        int x = (width - contentWidth) / 2;
        int listHeight = Math.max(60, height - 156);
        ScrollComponent scroll = ui.scroll(null, x, 66, contentWidth, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(contentWidth));
        scroll.addChild(content);
        int gap = 6;
        int boxWidth = Math.max(120, (contentWidth - gap * (columns - 1)) / columns);
        int rowHeight = 38;
        for (int i = 0; i < drafts.size(); i++) {
            Path file = drafts.get(i);
            String name = file.getFileName().toString();
            boolean isSelected = file.equals(selected);
            String displayName = (isSelected ? "●  " : "") + name;
            String wrappedName = wrapDraftName(displayName, boxWidth - 16);
            int column = i % columns;
            int row = i / columns;
            ui.box(content, column * (boxWidth + gap), row * (rowHeight + gap), boxWidth, rowHeight, wrappedName,
                isSelected ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON, () -> {
                    selected = file;
                    confirmDelete = false;
                    buildUi();
                });
        }
        int rowCount = drafts.isEmpty() ? 0 : (drafts.size() + columns - 1) / columns;
        content.setHeight(new PixelConstraint(Math.max(1, rowCount * (rowHeight + gap))));
        if (drafts.isEmpty()) {
            ui.text(null, x, 74, contentWidth, "No local drafts yet.", GuideEditorUi.MUTED);
        }
        if (!status.isBlank()) ui.text(null, 14, height - 64, width - 28, status,
            confirmDelete ? GuideEditorUi.WARNING : GuideEditorUi.DANGER);
        int y = height - 34;
        int buttonWidth = Math.min(110, (contentWidth - 16) / 3);
        int actionsWidth = buttonWidth * 3 + 16;
        int actionX = (width - actionsWidth) / 2;
        ui.button(null, actionX, y, buttonWidth, 26, "Open", this::open);
        ui.button(null, actionX + buttonWidth + 8, y, buttonWidth, 26,
            confirmDelete ? "Confirm Delete" : "Delete", this::delete);
        ui.button(null, actionX + (buttonWidth + 8) * 2, y, buttonWidth, 26, "Back", this::cancel);
    }

    private String wrapDraftName(String value, int maximumWidth) {
        if (value.isBlank()) return "";
        List<String> lines = new ArrayList<>();
        String remaining = value.trim();
        while (!remaining.isEmpty()) {
            if (ui.textWidth(remaining) <= maximumWidth) {
                lines.add(remaining);
                break;
            }
            int split = -1;
            for (int i = 1; i < remaining.length(); i++) {
                if (ui.textWidth(remaining.substring(0, i)) > maximumWidth) break;
                if (Character.isWhitespace(remaining.charAt(i - 1))) split = i;
            }
            if (split <= 0) {
                int end = 1;
                while (end < remaining.length()
                    && ui.textWidth(remaining.substring(0, end + 1)) <= maximumWidth) {
                    end++;
                }
                split = end;
            }
            lines.add(remaining.substring(0, split).trim());
            remaining = remaining.substring(split).trim();
        }
        return String.join("\n", lines);
    }

    private void open() {
        if (selected == null) {
            status = "Select a draft first.";
            buildUi();
            return;
        }
        try {
            GuideDraft draft = GuideDraftStore.load(selected);
            Client.MINECRAFT.setScreenAndShow(new GuideEditorScreen(draft, selected.getFileName().toString()));
        } catch (IOException | RuntimeException exception) {
            status = "This saved draft could not be opened: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage());
            refresh();
            buildUi();
        }
    }

    private void delete() {
        if (selected == null) {
            status = "Select a draft first.";
            buildUi();
            return;
        }
        if (!confirmDelete) {
            confirmDelete = true;
            status = "Press Confirm Delete to permanently remove " + selected.getFileName() + ".";
            buildUi();
            return;
        }
        try {
            GuideDraftStore.delete(selected.getFileName().toString());
            String deletedFile = selected.getFileName().toString();
            selected = null;
            confirmDelete = false;
            status = "Draft deleted.";
            try {
                GuideProjectStore.delete(deletedFile);
            } catch (IOException exception) {
                status = "Draft deleted, but its project metadata could not be removed: " +
                    (exception.getMessage() == null ? "unknown error" : exception.getMessage());
            }
            refresh();
        } catch (IOException | IllegalArgumentException exception) {
            status = "Could not delete the selected draft: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage());
        }
        buildUi();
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
            if (!ui.activateFocused()) open();
            return;
        }
        if (keyCode == InputConstants.KEY_DELETE) {
            delete();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
