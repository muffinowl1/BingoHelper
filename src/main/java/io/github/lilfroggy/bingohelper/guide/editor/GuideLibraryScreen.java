package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.util.ClipboardUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideLibraryScreen extends WindowScreen {
    private final Screen parent;
    private final GuideEditorScreen editor;
    private List<Path> items = List.of();
    private List<Integer> visibleItems = List.of();
    private final GuideEditorUi ui;
    private UITextInput searchField;
    private String search = "";
    private int selected = -1;
    private int offset;
    private String status = "";

    GuideLibraryScreen(Screen parent, GuideEditorScreen editor) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.editor = editor;
        refresh();
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 12, width - 28, "GUIDE LIBRARY", GuideEditorUi.TEXT);
        boolean compact = width < 500;
        if (!compact) ui.text(null, 14, 36, width - 28,
            "Reusable copies of steps, sequences and nested folders.", GuideEditorUi.MUTED);
        int searchY = compact ? 40 : 64;
        searchField = ui.textInput(null, 12, searchY, Math.max(100, Math.min(420, width - 24)), 28,
            "Search by name, tags or guide content", search);
        ui.focusComponent(searchField);
        visibleItems = filterItems();
        int listY = searchY + 36;
        int listHeight = Math.max(60, height - listY - 170);
        ScrollComponent scroll = ui.scroll(null, 12, listY, width - 24, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(width - 40));
        content.setHeight(new PixelConstraint(Math.max(1, visibleItems.size() * 52)));
        scroll.addChild(content);
        for (int row = 0; row < visibleItems.size(); row++) {
            int index = visibleItems.get(row);
            try {
                JsonObject item = GuideLibraryStore.load(items.get(index));
                String label = "[" + item.get("category").getAsString() + "] " +
                    item.get("name").getAsString() + " · " + countSteps(item.getAsJsonObject("root")) + " steps";
                String description = item.has("description") ? item.get("description").getAsString() : "";
                ui.option(content, 2, row * 52, width - 50, 46,
                    shorten(label, Math.max(24, width / 7)),
                    description.isBlank() ? "Select to manage or insert this template." : shorten(description, Math.max(30, width / 9)),
                    () -> { selected = index; buildUi(); });
            } catch (IOException | RuntimeException exception) {
                int failed = index;
                ui.button(content, 2, row * 52, width - 50, 46,
                    items.get(index).getFileName() + " (invalid)", () -> {
                        selected = failed;
                        status = "This library item is invalid.";
                        buildUi();
                    });
            }
        }
        if (visibleItems.isEmpty()) ui.text(null, 16, listY + 8, width - 32,
            "No matching library templates.", GuideEditorUi.MUTED);
        if (!status.isBlank()) ui.text(null, 12, height - 136, width - 24, status,
            status.startsWith("Could not") ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        int columns = 4;
        int buttonWidth = Math.max(60, (width - 36 - 18) / columns);
        int buttonX = (width - (buttonWidth * columns + 18)) / 2;
        int buttonY = height - 106;
        String[] labels = {"Save Selected", "Edit", "Duplicate", "Delete",
            "Insert", "Export", "Import", "Done"};
        Runnable[] actions = {this::saveSelection, this::edit, this::duplicate, this::delete,
            this::insert, this::export, this::importItem, this::close};
        for (int i = 0; i < labels.length; i++) {
            if (i == 0 && editor == null || i == 4 && editor == null) continue;
            ui.button(null, buttonX + (i % columns) * (buttonWidth + 6),
                buttonY + (i / columns) * 34, buttonWidth, 28, labels[i], actions[i]);
        }
    }

    private void saveSelection() {
        if (editor == null || editor.selectedStepIds().isEmpty()) {
            status = "Select one or more steps in the guide first.";
            rebuild();
            return;
        }
        JsonObject root = GuideProjectStore.templateForSteps(editor.selectedStepIds(), editor.draft(),
            "Saved Sequence", editor.project());
        JsonObject item = GuideLibraryStore.create("Library Item", "", "General", List.of(), root);
        Client.MINECRAFT.setScreenAndShow(new GuideLibraryMetadataScreen(this, item, null, fileName -> {
            refresh();
            selected = find(fileName);
            status = "Guide steps saved as an independent library template.";
            rebuild();
            Client.MINECRAFT.setScreenAndShow(this);
        }));
    }

    private void edit() {
        JsonObject item = selectedItem();
        if (item == null) return;
        String fileName = items.get(selected).getFileName().toString();
        Client.MINECRAFT.setScreenAndShow(new GuideLibraryMetadataScreen(this, item, fileName, savedName -> {
            refresh();
            selected = find(savedName);
            status = "Library metadata saved.";
            rebuild();
            Client.MINECRAFT.setScreenAndShow(this);
        }));
    }

    private void duplicate() {
        JsonObject item = selectedItem();
        if (item == null) return;
        item.addProperty("name", item.get("name").getAsString() + " copy");
        item.addProperty("createdAt", System.currentTimeMillis());
        Client.MINECRAFT.setScreenAndShow(new GuideLibraryMetadataScreen(this, item, null, fileName -> {
            refresh();
            selected = find(fileName);
            status = "Library item duplicated.";
            rebuild();
            Client.MINECRAFT.setScreenAndShow(this);
        }));
    }

    private void delete() {
        if (!hasSelection()) {
            status = "Select a library item first.";
            rebuild();
            return;
        }
        try {
            GuideLibraryStore.delete(items.get(selected).getFileName().toString());
            refresh();
            selected = Math.min(selected, items.size() - 1);
            status = "Library item deleted.";
            rebuild();
        } catch (IOException | RuntimeException exception) {
            status = message(exception, "Could not delete the library item.");
            rebuild();
        }
    }

    private void insert() {
        JsonObject item = selectedItem();
        if (item == null) return;
        if (editor == null || editor.project() == null) {
            status = "The open guide's project metadata is unavailable; insertion cannot preserve its folders.";
            rebuild();
            return;
        }
        editor.insertLibraryItem(item);
    }

    private void export() {
        JsonObject item = selectedItem();
        if (item == null) return;
        ClipboardUtils.setClipboard(item.toString());
        status = "Library item copied to clipboard.";
    }

    private void importItem() {
        try {
            JsonObject item = GuideLibraryStore.parse(ClipboardUtils.getClipboard());
            item.addProperty("name", item.get("name").getAsString() + " copy");
            item.addProperty("createdAt", System.currentTimeMillis());
            Client.MINECRAFT.setScreenAndShow(new GuideLibraryMetadataScreen(this, item, null, fileName -> {
                refresh();
                selected = find(fileName);
                status = "Library item imported.";
                rebuild();
                Client.MINECRAFT.setScreenAndShow(this);
            }));
        } catch (RuntimeException exception) {
            status = message(exception, "Clipboard does not contain a valid library item.");
            rebuild();
        }
    }

    void saveFolder(JsonObject template) {
        JsonObject item = GuideLibraryStore.create("Library Folder", "", "General", List.of(), template);
        Client.MINECRAFT.setScreenAndShow(new GuideLibraryMetadataScreen(this, item, null, fileName -> {
            refresh();
            selected = find(fileName);
            status = "Folder saved to the library.";
            rebuild();
            Client.MINECRAFT.setScreenAndShow(this);
        }));
    }

    private JsonObject selectedItem() {
        if (!hasSelection()) {
            status = "Select a library item first.";
            rebuild();
            return null;
        }
        try {
            return GuideLibraryStore.load(items.get(selected));
        } catch (IOException | RuntimeException exception) {
            status = message(exception, "Could not read the selected library item.");
            rebuild();
            return null;
        }
    }

    private boolean hasSelection() {
        return selected >= 0 && selected < items.size();
    }

    private void refresh() {
        try {
            items = GuideLibraryStore.list();
        } catch (IOException exception) {
            items = List.of();
            status = message(exception, "Could not list the guide library.");
        }
    }

    private List<Integer> filterItems() {
        String query = search.trim().toLowerCase(Locale.ROOT);
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            try {
                if (query.isEmpty() || GuideLibraryStore.load(items.get(i)).toString().toLowerCase(Locale.ROOT).contains(query)) {
                    matches.add(i);
                }
            } catch (IOException | RuntimeException exception) {
                if (items.get(i).getFileName().toString().toLowerCase(Locale.ROOT).contains(query)) matches.add(i);
            }
        }
        return matches;
    }

    private int find(String fileName) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getFileName().toString().equals(fileName)) return i;
        }
        return -1;
    }

    private static int countSteps(JsonObject folder) {
        int count = 0;
        for (var element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            count += child.get("type").getAsString().equals("folder")
                ? countSteps(child) : 1;
        }
        return count;
    }

    private void rebuild() {
        buildUi();
    }

    private void close() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    private static String message(Exception exception, String fallback) {
        return exception.getMessage() == null ? fallback : exception.getMessage();
    }

    private static String shorten(String value, int limit) {
        return value.length() <= limit ? value : value.substring(0, Math.max(0, limit - 1)) + "…";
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
        if (Client.MINECRAFT.hasControlDown() && keyCode == InputConstants.KEY_F) {
            ui.focusComponent(searchField);
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) insert();
            return;
        }
        String oldSearch = searchField == null ? "" : searchField.getText();
        super.onKeyPressed(keyCode, typedChar, modifiers);
        String nextSearch = searchField == null ? "" : searchField.getText();
        if (!oldSearch.equals(nextSearch)) {
            search = nextSearch;
            offset = 0;
            buildUi();
            ui.focusComponent(searchField);
        }
    }
}
