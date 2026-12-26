package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIBlock;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.util.Scheduler;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;

/** Organizes stable guide-step identities into an editor-only nested folder tree. */
final class GuideFolderScreen extends WindowScreen {
    private final Screen returnScreen;
    private final GuideEditorScreen editor;
    private final JsonObject project;
    private List<GuideProjectStore.Row> rows = List.of();
    private String selectedFolder = "root";
    private String selectedNode = "root";
    private String selectedNodeType = "folder";
    private String status = "";
    private GuideProjectStore.Row dragSource;
    private GuideProjectStore.Row dragTarget;
    private boolean dragging;
    private final GuideEditorUi ui;

    GuideFolderScreen(Screen returnScreen, GuideEditorScreen editor, JsonObject project) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.returnScreen = returnScreen;
        this.editor = editor;
        this.project = project;
        GuideProjectStore.reconcile(project, editor.draft());
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        rows = GuideProjectStore.rows(project);
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 12, width - 28, "FOLDER TREE", GuideEditorUi.TEXT);
        ui.text(null, 14, 36, width - 28, "Destination: " + folderName(selectedFolder) +
            "  ·  Drag rows to organize; Alt+Up/Down reorders.", GuideEditorUi.MUTED);

        int listWidth = Math.max(120, Math.min(520, width - 24));
        boolean compact = width < 500;
        int listHeight = Math.max(60, height - (compact ? 280 : 220));
        ScrollComponent treeScroll = ui.scroll(null, 12, 62, listWidth, listHeight);
        UIContainer treeContent = new UIContainer();
        treeContent.setX(new PixelConstraint(0));
        treeContent.setY(new PixelConstraint(0));
        treeContent.setWidth(new PixelConstraint(listWidth - 16));
        treeContent.setHeight(new PixelConstraint(Math.max(1, rows.size() * 38)));
        treeScroll.addChild(treeContent);
        treeScroll.onMouseDragConsumer((mouseX, mouseY, button) -> {
            if (dragSource != null && button == 0) dragging = true;
        });
        treeScroll.onMouseLeaveRunnable(() -> {
            if (dragging) dragTarget = null;
        });
        treeScroll.onMouseReleaseRunnable(this::finishTreeDrag);
        for (int row = 0; row < rows.size(); row++) {
            GuideProjectStore.Row item = rows.get(row);
            int y = row * 38;
            String label;
            if (item.type().equals("folder")) {
                label = (item.expanded() ? "[-] " : "[+] ") + item.name();
            } else {
                int stepIndex = editor.indexOfStepId(item.id());
                JsonObject step = editor.stepById(item.id());
                String type = step != null && step.has("type") ? step.get("type").getAsString() : "unknown";
                String instruction = step != null && step.has("instruction") ? step.get("instruction").getAsString() : "";
                label = (stepIndex + 1) + ". " + type + " — " + instruction.replace('\n', ' ');
            }
            int depthX = Math.min(item.depth() * 14, Math.max(0, listWidth - 160));
            int rowWidth = Math.max(80, listWidth - depthX - 30);
            UIBlock rowBlock = ui.button(treeContent, depthX, y, rowWidth, 34,
                shorten(label, Math.max(12, rowWidth / 7)), () -> {
                    dragSource = item;
                    dragTarget = item;
                    dragging = false;
                });
            rowBlock.onMouseEnterRunnable(() -> {
                if (dragging) dragTarget = item;
            });
            if (item.type().equals("folder")) {
                ui.button(treeContent, depthX + rowWidth + 4, y, 24, 34, ">", () -> chooseTarget(item.id()));
            }
        }

        int buttonY = height - (compact ? 176 : 104);
        int buttonGap = 6;
        int columns = compact ? 3 : 6;
        int buttonWidth = Math.max(52, Math.min(140, (width - 24 - buttonGap * (columns - 1)) / columns));
        String[] labels = {"New Folder", "Rename", "Delete", "Duplicate", "Up", "Down"};
        Runnable[] actions = {this::newFolder, this::renameFolder, this::deleteFolder,
            this::duplicateFolder, () -> reorder(-1), () -> reorder(1)};
        for (int i = 0; i < labels.length; i++) {
            int row = compact ? i / columns : 0;
            int column = compact ? i % columns : i;
            ui.button(null, 12 + column * (buttonWidth + buttonGap),
                buttonY + row * 34, buttonWidth, 28,
                labels[i], actions[i]);
        }
        int moveY = height - 68;
        int actionWidth = Math.max(80, (width - 36) / 3);
        ui.button(null, 12, moveY, actionWidth, 28, "Move Steps Here", this::moveStepsHere);
        ui.button(null, 18 + actionWidth, moveY, actionWidth, 28, "Move Folder Here", this::moveFolderHere);
        ui.button(null, 24 + actionWidth * 2, moveY, actionWidth, 28, "Save to Library", this::saveToLibrary);
        if (!status.isBlank()) ui.text(null, 12, height - (compact ? 210 : 132), width - 24, status,
            status.toLowerCase(java.util.Locale.ROOT).contains("could not") ? GuideEditorUi.DANGER : GuideEditorUi.WARNING);
        ui.button(null, width - 92, height - 34, 80, 26, "Done", this::close);
    }

    private void selectNode(GuideProjectStore.Row row) {
        selectedNode = row.id();
        selectedNodeType = row.type();
        if (row.type().equals("folder")) {
            checkpoint();
            GuideProjectStore.toggleFolder(project, row.id());
        } else {
            editor.selectStepId(row.id());
        }
        rebuild();
    }

    private void chooseTarget(String folderId) {
        selectedFolder = folderId;
        rebuild();
    }

    private void newFolder() {
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            try {
                checkpoint();
                GuideProjectStore.createFolder(project, selectedFolder, name.trim());
                changed("Folder created.");
            } catch (RuntimeException exception) {
                discardCheckpoint();
                status = exception.getMessage();
                rebuild();
                Client.MINECRAFT.setScreenAndShow(this);
            }
        }, "Create Folder"));
    }

    private void renameFolder() {
        if (!selectedNodeType.equals("folder") || selectedNode.equals("root")) {
            status = "Select a nested folder to rename.";
            rebuild();
            return;
        }
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            try {
                checkpoint();
                GuideProjectStore.renameFolder(project, selectedNode, name.trim());
                changed("Folder renamed.");
            } catch (RuntimeException exception) {
                discardCheckpoint();
                status = exception.getMessage();
                rebuild();
                Client.MINECRAFT.setScreenAndShow(this);
            }
        }, "Rename Folder"));
    }

    private void deleteFolder() {
        if (!selectedNodeType.equals("folder") || selectedNode.equals("root")) {
            status = "Select a nested folder to remove.";
            rebuild();
            return;
        }
        try {
            checkpoint();
            GuideProjectStore.deleteFolder(project, selectedNode);
            selectedNode = selectedFolder = "root";
            selectedNodeType = "folder";
            changed("Folder removed; its contents were moved to its parent.");
        } catch (RuntimeException exception) {
            discardCheckpoint();
            status = exception.getMessage();
            rebuild();
        }
    }

    private void duplicateFolder() {
        if (!selectedNodeType.equals("folder") || selectedNode.equals("root")) {
            status = "Select a nested folder to duplicate.";
            rebuild();
            return;
        }
        try {
            checkpoint();
            GuideProjectStore.duplicateFolder(project, selectedNode, editor.draft());
            changed("Folder duplicated with independent copies of its steps.");
        } catch (RuntimeException exception) {
            discardCheckpoint();
            status = exception.getMessage();
            rebuild();
        }
    }

    private void moveStepsHere() {
        try {
            checkpoint();
            GuideProjectStore.moveSteps(project, editor.selectedStepIds(), selectedFolder);
            changed("Selected steps moved into " + folderName(selectedFolder) + ".");
        } catch (RuntimeException exception) {
            discardCheckpoint();
            status = exception.getMessage();
            rebuild();
        }
    }

    private void moveFolderHere() {
        if (!selectedNodeType.equals("folder") || selectedNode.equals("root")) {
            status = "Select a nested folder to move.";
            rebuild();
            return;
        }
        try {
            checkpoint();
            GuideProjectStore.moveFolder(project, selectedNode, selectedFolder);
            changed("Folder moved into " + folderName(selectedFolder) + ".");
        } catch (RuntimeException exception) {
            discardCheckpoint();
            status = exception.getMessage();
            rebuild();
        }
    }

    private void saveToLibrary() {
        String folderId = selectedNodeType.equals("folder") ? selectedNode : selectedFolder;
        try {
            JsonObject template = GuideProjectStore.templateForFolder(project, folderId, editor.draft());
            GuideLibraryScreen library = new GuideLibraryScreen(this, editor);
            Client.MINECRAFT.setScreenAndShow(library);
            library.saveFolder(template);
        } catch (RuntimeException exception) {
            status = exception.getMessage();
            rebuild();
        }
    }

    private void reorder(int direction) {
        if (selectedNode.equals("root")) return;
        if (selectedNodeType.equals("step")) {
            int index = editor.indexOfStepId(selectedNode);
            if (index < 0 || index + direction < 0 || index + direction >= editor.draft().steps().size()) return;
        }
        checkpoint();
        if (selectedNodeType.equals("step")) {
            int index = editor.indexOfStepId(selectedNode);
            editor.draft().moveStep(index, index + direction);
        }
        GuideProjectStore.reorderNode(project, selectedNode, direction);
        changed("Folder order updated.");
    }

    private void checkpoint() {
        editor.draft().checkpoint();
    }

    private void discardCheckpoint() {
        editor.draft().discardLastCheckpointIfUnchanged();
    }

    private void undo() {
        if (!editor.draft().undo()) {
            status = "Nothing to undo in the folder editor.";
            rebuild();
            return;
        }
        selectedNode = selectedFolder = "root";
        selectedNodeType = "folder";
        changed("Undid the last folder or step organization change.");
    }

    private void redo() {
        if (!editor.draft().redo()) {
            status = "Nothing to redo in the folder editor.";
            rebuild();
            return;
        }
        selectedNode = selectedFolder = "root";
        selectedNodeType = "folder";
        changed("Redid the folder or step organization change.");
    }

    private void setSelectedFolderExpanded(boolean expanded) {
        if (!selectedNodeType.equals("folder")) return;
        for (GuideProjectStore.Row row : rows) {
            if (row.id().equals(selectedNode) && row.expanded() != expanded) {
                checkpoint();
                GuideProjectStore.toggleFolder(project, selectedNode);
                changed(expanded ? "Folder expanded." : "Folder collapsed.");
                return;
            }
        }
    }

    private void dropOn(GuideProjectStore.Row target, double y) {
        if (dragSource == null || target == null || dragSource.id().equals("root") ||
            dragSource.id().equals(target.id())) return;
        try {
            if (dragSource.type().equals("step") && target.type().equals("folder")) {
                checkpoint();
                GuideProjectStore.moveSteps(project, List.of(dragSource.id()), target.id());
                selectedNode = dragSource.id();
                selectedNodeType = "step";
                editor.selectStepId(dragSource.id());
                changed("Step moved into " + target.name() + ".");
                return;
            }
            int targetRowY = 62 + rows.indexOf(target) * 38;
            double relativeY = y - targetRowY;
            if (dragSource.type().equals("folder") && target.type().equals("folder") &&
                relativeY >= 9 && relativeY <= 29) {
                checkpoint();
                GuideProjectStore.moveFolder(project, dragSource.id(), target.id());
                selectedNode = dragSource.id();
                selectedNodeType = "folder";
                changed("Folder moved into " + target.name() + ".");
                return;
            }

            boolean before = relativeY < 19;
            checkpoint();
            if (dragSource.type().equals("step") && target.type().equals("step")) {
                int sourceIndex = editor.indexOfStepId(dragSource.id());
                int targetIndex = editor.indexOfStepId(target.id());
                if (sourceIndex >= 0 && targetIndex >= 0 && sourceIndex != targetIndex) {
                    int destination = before
                        ? targetIndex - (sourceIndex < targetIndex ? 1 : 0)
                        : targetIndex + (sourceIndex < targetIndex ? 0 : 1);
                    editor.draft().moveStep(sourceIndex, destination);
                }
            }
            GuideProjectStore.moveNodeRelative(project, dragSource.id(), target.id(), before);
            selectedNode = dragSource.id();
            selectedNodeType = dragSource.type();
            if (dragSource.type().equals("step")) editor.selectStepId(dragSource.id());
            changed("Guide structure reordered.");
        } catch (RuntimeException exception) {
            discardCheckpoint();
            status = exception.getMessage() == null ? "Could not move the selected item." : exception.getMessage();
            rebuild();
        }
    }

    private String folderName(String id) {
        for (GuideProjectStore.Row row : rows) {
            if (row.type().equals("folder") && row.id().equals(id)) return row.name();
        }
        return "the selected folder";
    }

    private void changed(String message) {
        editor.projectChanged();
        status = message;
        rebuild();
        Client.MINECRAFT.setScreenAndShow(this);
    }

    private void close() {
        editor.projectChanged();
        editor.refreshAfterFolderEdit();
        Client.MINECRAFT.setScreenAndShow(returnScreen);
    }

    private void rebuild() {
        buildUi();
    }

    private static String shorten(String text, int limit) {
        return text.length() <= limit ? text : text.substring(0, Math.max(0, limit - 1)) + "…";
    }

    private void finishTreeDrag() {
        GuideProjectStore.Row source = dragSource;
        GuideProjectStore.Row target = dragTarget;
        boolean wasDragging = dragging;
        dragSource = null;
        dragTarget = null;
        dragging = false;
        Scheduler.schedule(() -> {
            if (wasDragging && source != null && target != null) {
                double centerY = 62 + rows.indexOf(target) * 38 + 19;
                dropOn(target, centerY);
            } else if (source != null) {
                selectNode(source);
            }
        }, 1, TimeUnit.MILLISECONDS);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        boolean control = modifiers.isCtrl();
        boolean shift = modifiers.isShift();
        boolean alt = modifiers.isAlt();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            close();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(shift);
            return;
        }
        if (control && keyCode == InputConstants.KEY_Z) {
            if (shift) redo();
            else undo();
            return;
        }
        if (control && keyCode == InputConstants.KEY_Y) {
            redo();
            return;
        }
        if (control && shift && keyCode == InputConstants.KEY_N) {
            newFolder();
            return;
        }
        if (control && keyCode == InputConstants.KEY_D) {
            duplicateFolder();
            return;
        }
        if (keyCode == InputConstants.KEY_DELETE) {
            deleteFolder();
            return;
        }
        if (keyCode == InputConstants.KEY_LEFT) {
            setSelectedFolderExpanded(false);
            return;
        }
        if (keyCode == InputConstants.KEY_RIGHT) {
            setSelectedFolderExpanded(true);
            return;
        }
        if (alt && keyCode == InputConstants.KEY_UP) {
            reorder(-1);
            return;
        }
        if (alt && keyCode == InputConstants.KEY_DOWN) {
            reorder(1);
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) close();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    @Override
    public void onClose() {
        close();
    }

}
