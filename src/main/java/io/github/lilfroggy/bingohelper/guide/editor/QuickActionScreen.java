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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class QuickActionScreen extends WindowScreen {
    private final GuideEditorScreen editor;
    private List<Path> actions = List.of();
    private List<Integer> visibleActions = List.of();
    private final GuideEditorUi ui;
    private UITextInput searchField;
    private String search = "";
    private int selected = -1;
    private int offset;
    private String status = "";

    QuickActionScreen(GuideEditorScreen editor) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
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
        ui.text(null, 14, 12, width - 28, "QUICK ACTIONS", GuideEditorUi.TEXT);
        boolean compact = width < 500;
        if (!compact) ui.text(null, 14, 36, width - 28,
            "Reusable, ordered sequences of ordinary guide steps.", GuideEditorUi.MUTED);
        int navWidth = width < 500 ? 58 : 78;
        int right = width - 12;
        int navY = compact ? 38 : 10;
        ui.button(null, right - navWidth, navY, navWidth, 26, "Places",
            () -> Client.MINECRAFT.setScreenAndShow(new PlaceScreen(this, editor)));
        right -= navWidth + 6;
        if (editor != null && editor.project() != null) {
            ui.button(null, right - navWidth, navY, navWidth, 26, "Folders",
                () -> Client.MINECRAFT.setScreenAndShow(new GuideFolderScreen(this, editor, editor.project())));
            right -= navWidth + 6;
        }
        ui.button(null, right - navWidth, navY, navWidth, 26, "Library",
            () -> Client.MINECRAFT.setScreenAndShow(new GuideLibraryScreen(this, editor)));
        int searchWidth = Math.max(100, Math.min(380, width - 24));
        int searchY = compact ? 70 : 66;
        searchField = ui.textInput(null, 12, searchY, searchWidth, 28,
            "Search actions by name, tags or content", search);
        ui.focusComponent(searchField);
        visibleActions = filterActions();
        int listY = searchY + 36;
        int listHeight = Math.max(60, height - (listY + 148));
        ScrollComponent scroll = ui.scroll(null, 12, listY, width - 24, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(width - 40));
        content.setHeight(new PixelConstraint(Math.max(1, visibleActions.size() * 54)));
        scroll.addChild(content);
        for (int row = 0; row < visibleActions.size(); row++) {
            final int index = visibleActions.get(row);
            try {
                JsonObject action = QuickActionStore.load(actions.get(index));
                String name = action.get("name").getAsString();
                String description = action.has("description") ? action.get("description").getAsString() : "";
                String category = action.has("category") ? action.get("category").getAsString() : "General";
                int stepCount = action.getAsJsonArray("steps").size();
                boolean isSelected = index == selected;
                ui.option(content, 2, row * 54, width - 50, 48,
                    (isSelected ? "[SELECTED] " : "") + "[" + category + "] " + name + "  ·  " + stepCount + " steps",
                    isSelected ? "Selected action. " +
                        (description.isBlank() ? "Choose Add to Guide to insert editable copies." :
                            shorten(description, Math.max(24, width / 10)))
                        : description.isBlank() ? "Select to manage this sequence."
                            : shorten(description, Math.max(24, width / 10)),
                    isSelected ? GuideEditorUi.SELECTION_PRIMARY : GuideEditorUi.BUTTON,
                    () -> {
                        selected = index;
                        buildUi();
                    });
            } catch (IOException | RuntimeException exception) {
                ui.button(content, 2, row * 54, width - 50, 48,
                    actions.get(index).getFileName() + " (invalid)", () -> {
                        selected = index;
                        status = "This action file is invalid and cannot be used.";
                        buildUi();
                    });
            }
        }
        if (visibleActions.isEmpty()) ui.text(null, 16, listY + 8, width - 32,
            "No matching saved actions.", GuideEditorUi.MUTED);
        if (!status.isBlank()) ui.text(null, 12, height - 136, width - 24, status,
            status.startsWith("Could not") ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        int columns = 3;
        int buttonWidth = Math.max(64, (width - 32 - 12) / columns);
        int x = (width - (buttonWidth * columns + 12)) / 2;
        int y = height - 108;
        String[] labels = {"Add to Guide", "Edit", "Duplicate", "Delete", "Export", "Import",
            "Save Selected as Action", "New", "Done"};
        Runnable[] actions = {this::insert, this::edit, this::duplicate, this::delete, this::export,
            this::importAction, this::createFromSelection, this::create,
            () -> Client.MINECRAFT.setScreenAndShow(editor)};
        for (int i = 0; i < labels.length; i++) {
            if ((i == 0 || i == 6) && editor == null) continue;
            ui.button(null, x + (i % columns) * (buttonWidth + 6), y + (i / columns) * 32,
                buttonWidth, 28, labels[i], actions[i]);
        }
    }

    private void create() {
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            JsonObject action = QuickActionStore.create(name);
            action.getAsJsonArray("steps").add(GuideStepType.MESSAGE.createStep());
            openNewAction(name, action);
        }, "Create Quick Action"));
    }

    private void createFromSelection() {
        if (editor == null || editor.copySelectedSteps().isEmpty()) {
            status = "Select one or more guide steps first.";
            rebuild();
            return;
        }
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            JsonObject action = QuickActionStore.create(name);
            action.add("steps", editor.copySelectedSteps());
            openNewAction(name, action);
        }, "Save Selected as Action"));
    }

    private void openNewAction(String name, JsonObject action) {
        String fileName;
        try {
            fileName = uniqueFileName(name);
            QuickActionStore.save(fileName, action);
            refresh();
            selected = find(fileName);
            Client.MINECRAFT.setScreenAndShow(new QuickActionEditorScreen(this, action, fileName, this::refresh));
        } catch (IOException | IllegalArgumentException exception) {
            status = exception.getMessage() == null ? "Could not create the action." : exception.getMessage();
            Client.MINECRAFT.setScreenAndShow(this);
        }
    }

    private void edit() {
        JsonObject action = selectedAction();
        if (action == null) return;
        String fileName = actions.get(selected).getFileName().toString();
        Client.MINECRAFT.setScreenAndShow(new QuickActionEditorScreen(this, action, fileName, this::refresh));
    }

    private void duplicate() {
        JsonObject action = selectedAction();
        if (action == null) return;
        try {
            String name = action.get("name").getAsString() + " copy";
            action.addProperty("name", name);
            action.addProperty("createdAt", System.currentTimeMillis());
            String fileName = uniqueFileName(name);
            QuickActionStore.saveNew(QuickActionStore.DIRECTORY, fileName, action);
            refresh();
            selected = find(fileName);
            search = "";
            status = "Action duplicated.";
            rebuild();
        } catch (IOException | IllegalArgumentException exception) {
            status = exception.getMessage() == null ? "Could not duplicate this action." : exception.getMessage();
            rebuild();
        }
    }

    private void delete() {
        if (selected < 0 || selected >= actions.size()) return;
        try {
            QuickActionStore.delete(actions.get(selected).getFileName().toString());
            refresh();
            selected = Math.min(selected, actions.size() - 1);
            status = "Action deleted.";
            rebuild();
        } catch (IOException | IllegalArgumentException exception) {
            status = exception.getMessage() == null ? "Could not delete this action." : exception.getMessage();
        }
    }

    private void export() {
        JsonObject action = selectedAction();
        if (action == null) return;
        ClipboardUtils.setClipboard(action.toString());
        status = "Reusable action copied to clipboard.";
    }

    private void importAction() {
        try {
            JsonObject action = QuickActionStore.parse(ClipboardUtils.getClipboard());
            String fileName = uniqueFileName(action.get("name").getAsString());
            QuickActionStore.save(fileName, action);
            refresh();
            selected = find(fileName);
            status = "Action imported.";
            rebuild();
        } catch (IOException | RuntimeException exception) {
            status = exception.getMessage() == null ? "Clipboard does not contain a valid Quick Action." : exception.getMessage();
        }
    }

    private void insert() {
        JsonObject action = selectedAction();
        if (action == null || editor == null) return;
        Client.MINECRAFT.setScreenAndShow(new QuickActionInsertScreen(this, action, editor::insertSteps));
    }

    private JsonObject selectedAction() {
        if (selected < 0 || selected >= actions.size()) {
            status = "Select an action first.";
            rebuild();
            return null;
        }
        try {
            return QuickActionStore.load(actions.get(selected));
        } catch (IOException | RuntimeException exception) {
            status = exception.getMessage() == null ? "Could not read this action." : exception.getMessage();
            rebuild();
            return null;
        }
    }

    private String uniqueFileName(String name) throws IOException {
        String base = QuickActionStore.fileName(name);
        Path candidate = QuickActionStore.DIRECTORY.resolve(base);
        if (!Files.exists(candidate)) return base;
        String stem = base.substring(0, base.length() - 5);
        for (int suffix = 2; suffix < Integer.MAX_VALUE; suffix++) {
            String suffixText = "-" + suffix;
            String next = stem.substring(0, Math.min(stem.length(), 80 - suffixText.length()))
                + suffixText + ".json";
            if (!Files.exists(QuickActionStore.DIRECTORY.resolve(next))) return next;
        }
        throw new IOException("Could not create a unique action filename.");
    }

    private int find(String fileName) {
        for (int i = 0; i < actions.size(); i++) if (actions.get(i).getFileName().toString().equals(fileName)) return i;
        return -1;
    }

    private void refresh() {
        try {
            actions = QuickActionStore.list();
        } catch (IOException exception) {
            status = exception.getMessage() == null ? "Could not list Quick Actions." : exception.getMessage();
            actions = List.of();
        }
    }

    private List<Integer> filterActions() {
        String query = search.trim().toLowerCase(Locale.ROOT);
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < actions.size(); i++) {
            if (query.isEmpty()) {
                matches.add(i);
                continue;
            }
            try {
                JsonObject action = QuickActionStore.load(actions.get(i));
                if (action.toString().toLowerCase(Locale.ROOT).contains(query)) matches.add(i);
            } catch (IOException | RuntimeException exception) {
                if (actions.get(i).getFileName().toString().toLowerCase(Locale.ROOT).contains(query)) matches.add(i);
            }
        }
        return matches;
    }

    private void rebuild() {
        buildUi();
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        boolean control = modifiers.isCtrl();
        boolean shift = modifiers.isShift();
        if (control && keyCode == InputConstants.KEY_RETURN) {
            insert();
            return;
        }
        if (control && keyCode == InputConstants.KEY_F) {
            ui.focusComponent(searchField);
            return;
        }
        if (keyCode == InputConstants.KEY_ESCAPE) {
            Client.MINECRAFT.setScreenAndShow(editor);
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(shift);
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

    @Override
    public void onClose() {
        Client.MINECRAFT.setScreenAndShow(editor);
    }

    private static String shorten(String text, int limit) {
        return text.length() <= limit ? text : text.substring(0, limit - 1) + "…";
    }
}
