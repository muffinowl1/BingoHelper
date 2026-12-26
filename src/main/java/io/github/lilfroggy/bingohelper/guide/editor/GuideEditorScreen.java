package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.UIComponent;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIBlock;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.UIText;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.components.input.UIMultilineTextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.guide.Guide;
import io.github.lilfroggy.bingohelper.guide.GuideData;
import io.github.lilfroggy.bingohelper.guide.GuideImporter;
import io.github.lilfroggy.bingohelper.guide.GuideParser;
import io.github.lilfroggy.bingohelper.guide.GuideSaver;
import io.github.lilfroggy.bingohelper.util.ClipboardUtils;
import io.github.lilfroggy.bingohelper.util.FileLib;
import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.lilfroggy.bingohelper.util.Scheduler;

public final class GuideEditorScreen extends WindowScreen {
    private static final Pattern FORMATTING_CODE = Pattern.compile("(?i)[&§]([0-9a-fk-or])");
    private GuideDraft draft;
    private String fileName;
    private JsonObject project;
    private String projectError = "";
    private int selectedStep = -1;
    private int selectionAnchor = -1;
    private final Set<Integer> selectedSteps = new LinkedHashSet<>();
    private final Set<String> selectedGroupIds = new LinkedHashSet<>();
    private final GuideEditorUi ui;
    private ScrollComponent treeScroll;
    private ScrollComponent detailScroll;
    private UIContainer treeContent;
    private UIContainer detailContent;
    private UITextInput searchInput;
    private UITextInput titleInput;
    private UIMultilineTextInput noteInput;
    private UITextInput criteriaInput;
    private UITextInput navToInput;
    private UITextInput popupCountInput;
    private UIContainer previewContent;
    private UIText statusLabel;
    private UIText saveStateLabel;
    private UIText treeActionStatus;
    private String treeActionMessage = "";
    private boolean treeActionError;
    private int treePanelWidth;
    private int detailPanelWidth;
    private String searchQuery = "";
    private String placeIslandFilter = "";
    private List<Integer> visibleStepIndices = List.of();
    private String status = "";
    private String startStatus = "";
    private String saveState = "Unsaved";
    private boolean errorStatus;
    private boolean editorInitialized;
    private String popupMode = "";
    private String popupError = "";
    private String popupInputValue;
    private String popupCountValue;
    private UITextInput popupInput;
    private String popupSavedNoteId;
    private String popupSelectedItemId = "";
    private int popupSelectedResultIndex;
    private List<ItemCatalogStore.Item> itemCatalog = List.of();
    private boolean itemCatalogLoading;
    private boolean itemCatalogLoaded;
    private String itemCatalogError = "";
    private UIText popupErrorLabel;
    private String popupGroupId = "";
    private UIBlock doTogetherButton;
    private String hoveredProblemStepId = "";
    private String hoverStatusBackup = "";
    private boolean hoverErrorBackup;
    private String popupFolderParentId = "root";
    private String popupFolderId = "";
    private String dragSourceId = "";
    private String dragSourceType = "";
    private String dragTargetId = "";
    private String dragTargetType = "";
    private boolean treeDragActive;
    private boolean popupFolderMovesSelection;
    private final Map<String, UITextInput> themeInputs = new HashMap<>();
    private final SavedNoteStore savedNoteStore = new SavedNoteStore();
    private final Map<String, String> themeInputValues = new HashMap<>();
    private String metadataEditStepId = "";
    private float preservedTreeScroll;
    private boolean rebuildScheduled;

    public GuideEditorScreen() {
        this((GuideDraft) null, null);
    }

    GuideEditorScreen(GuideDraft draft, String fileName) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.draft = draft;
        this.fileName = fileName;
        saveState = fileName == null ? "Unsaved" : "Saved";
        if (draft != null) {
            try {
                project = GuideProjectStore.load(fileName, draft);
            } catch (IOException | RuntimeException exception) {
                projectError = exception.getMessage() == null
                    ? "Could not load project metadata." : exception.getMessage();
                status = "Folder project unavailable: " + projectError;
                errorStatus = true;
            }
            if (project != null) {
                draft.attachProject(project);
                try {
                    refreshPlaceReferences(PlaceCatalogStore.load());
                } catch (IOException | RuntimeException exception) {
                    setStatus("Saved place references could not be refreshed: " +
                        (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
                }
            }
            if (draft.steps().size() > 0) selectOnly(0);
        }
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        if (treeScroll != null) preservedTreeScroll = treeScroll.getVerticalOffset();
        ui.clear();
        if (draft == null) {
            buildMenu();
            editorInitialized = true;
            return;
        }

        updateVisibleSteps();
        buildEditorUi();
        if (treeScroll != null) {
            treeScroll.scrollTo(treeScroll.getHorizontalOffset(), preservedTreeScroll, false);
        }
        if (!popupMode.isEmpty()) buildPopup();
        editorInitialized = true;
    }

    private void buildMenu() {
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int menuWidth = Math.min(420, Math.max(220, width - 32));
        int x = (width - menuWidth) / 2;
        int y = Math.max(80, height / 2 - 100);
        ui.text(null, x, y - 46, menuWidth, "BingoHelper Guide Editor", GuideEditorUi.TEXT);
        ui.text(null, x, y - 22, menuWidth, "Create and manage local guide drafts", GuideEditorUi.MUTED);
        ui.button(null, x, y, menuWidth, 30, "New bingo", this::createGuide);
        ui.button(null, x, y + 38, menuWidth, 30, "Open saved guide",
            () -> Client.MINECRAFT.setScreenAndShow(new GuideDraftListScreen(this)));
        ui.button(null, x, y + 76, menuWidth, 30, "Edit current guide", this::loadCurrentGuide);
        ui.button(null, x, y + 114, menuWidth, 30, "Import guide from clipboard", this::importClipboard);
        ui.button(null, x, y + 152, menuWidth, 30, "Places",
            () -> Client.MINECRAFT.setScreenAndShow(new PlaceScreen(this, null)));
        ui.button(null, x, y + 190, menuWidth, 30, "Restore previous guide", this::restorePreviousGuide);
        ui.button(null, x, y + 228, menuWidth, 30, "Close",
            () -> Client.MINECRAFT.setScreenAndShow(null));
        statusLabel = ui.text(null, x, height - 34, menuWidth, status,
            errorStatus ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
    }

    private void buildEditorUi() {
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int topHeight = designPx(56);
        UIBlock top = ui.panel(null, 0, 0, width, topHeight, GuideEditorUi.SURFACE);
        int margin = designPx(14);
        int gap = designPx(8);
        int buttonHeight = designPx(32);
        int buttonY = Math.max(0, (topHeight - buttonHeight) / 2);
        int exportWidth = designPx(78);
        int captureWidth = designPx(92);
        int menuWidth = designPx(66);
        int saveWidth = designPx(72);
        int right = width - margin;
        int exportX = right - exportWidth;
        ui.button(top, exportX, buttonY, exportWidth, buttonHeight, "Export", this::exportGuide);
        right = exportX - gap;
        int captureX = right - captureWidth;
        ui.button(top, captureX, buttonY, captureWidth, buttonHeight, "Capture", () -> showPopup("capture"));
        right = captureX - gap;
        int menuX = right - menuWidth;
        ui.button(top, menuX, buttonY, menuWidth, buttonHeight, "Menu", () -> showPopup("guide-menu"));
        right = menuX - gap;
        int saveX = right - saveWidth;
        saveStateLabel = ui.text(top, saveX, buttonY, saveWidth, saveState, GuideEditorUi.GOOD);

        int titleX = margin;
        int titleWidth = Math.min(designPx(160), Math.max(designPx(72), width / 6));
        ui.text(top, titleX, buttonY, titleWidth,
            shorten(draft.name(), Math.max(10, titleWidth / 7)), GuideEditorUi.TEXT);
        int newX = titleX + titleWidth + gap;
        int newWidth = designPx(112);
        ui.button(top, newX, buttonY, newWidth, buttonHeight, "New bingo", () -> showPopup("new-bingo"));
        int searchX = newX + newWidth + gap;
        int searchWidth = Math.max(designPx(54), saveX - gap - searchX);
        searchInput = ui.textInput(top, searchX, buttonY, searchWidth, designPx(44),
            "Add step, quick action or folder… (Ctrl+K)", searchQuery);

        int paneY = topHeight + designPx(10);
        int paneHeight = Math.max(designPx(180), height - paneY - designPx(50));
        int paneGap = designPx(10);
        int leftWidth = Math.max(designPx(300), (width - 3 * paneGap) * 35 / 100);
        leftWidth = Math.min(leftWidth, Math.max(designPx(200), width - 3 * paneGap - designPx(260)));
        int rightWidth = Math.max(designPx(220), width - leftWidth - 3 * paneGap);
        UIBlock left = ui.panel(null, paneGap, paneY, leftWidth, paneHeight, GuideEditorUi.SURFACE);
        UIBlock rightPane = ui.panel(null, paneGap + leftWidth + paneGap, paneY, rightWidth, paneHeight,
            GuideEditorUi.SURFACE);
        buildTreePanel(left, leftWidth, paneHeight);
        buildDetailPanel(rightPane, rightWidth, paneHeight);
        statusLabel = ui.text(null, margin, height - designPx(36), Math.max(1, width - 2 * margin),
            status.isBlank() ? (fileName == null ? "Unsaved draft" : "Draft saved") : status,
            errorStatus ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        ui.text(null, margin, height - designPx(18), width - 2 * margin,
            "Ctrl+K add · Ctrl+G Do Together · Ctrl+D duplicate · Ctrl+Z/Y undo/redo · Tab/Enter · Esc",
            GuideEditorUi.MUTED);
    }

    private int designPx(int pixels) {
        double scale = Client.MINECRAFT.getWindow().getGuiScale();
        return Math.max(1, (int) Math.round(pixels / Math.max(1.0, scale)));
    }

    private void buildTreePanel(UIBlock panel, int panelWidth, int panelHeight) {
        treePanelWidth = panelWidth;
        int height = designPx(32);
        int gap = designPx(5);
        int x = designPx(8);
        int y = designPx(8);
        int folderWidth = designPx(92);
        ui.button(panel, x, y, folderWidth, height, "New folder", () -> {
            if (project == null) {
                setTreeActionFeedback("Project folder metadata is unavailable.", true);
                setStatus("Project folder metadata is unavailable.", true);
                return;
            }
            if (selectedSteps.isEmpty()) {
                setTreeActionFeedback("Select steps first.", true);
                setStatus("Select steps first.", true);
                return;
            }
            if (!areSelectedStepsConsecutive()) {
                setTreeActionFeedback("Select neighboring steps to put them in one folder.", true);
                setStatus("Select neighboring steps to put them in one folder.", true);
                return;
            }
            int firstSelected = selectedSteps.stream().mapToInt(Integer::intValue).min().orElseThrow();
            popupFolderParentId = GuideProjectStore.folderForStep(project, draft.stepId(firstSelected));
            popupFolderMovesSelection = true;
            showPopup("new-folder");
        });
        x += folderWidth + gap;
        int togetherWidth = designPx(104);
        doTogetherButton = ui.button(panel, x, y, togetherWidth, height,
            doTogetherActionLabel(), this::toggleDoTogether);
        x += togetherWidth + gap;
        int arrowWidth = designPx(36);
        ui.button(panel, x, y, arrowWidth, height, "↑", () -> moveStep(-1));
        x += arrowWidth + gap;
        ui.button(panel, x, y, arrowWidth, height, "↓", () -> moveStep(1));
        x += arrowWidth + gap;
        int duplicateWidth = designPx(78);
        ui.button(panel, x, y, duplicateWidth, height, "Duplicate", this::duplicateStep);
        x += duplicateWidth + gap;
        int deleteWidth = designPx(62);
        ui.button(panel, x, y, deleteWidth, height, "Delete", this::removeStep);
        treeActionStatus = ui.text(panel, designPx(10), y + height + designPx(3),
            panelWidth - designPx(20), treeActionMessage.isBlank()
                ? draft.steps().size() + " steps" : shorten(treeActionMessage, Math.max(10, panelWidth / 6)),
            treeActionMessage.isBlank() ? GuideEditorUi.MUTED :
                treeActionError ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        int scrollY = y + height + designPx(24);
        treeScroll = ui.scroll(panel, designPx(8), scrollY, panelWidth - designPx(16),
            Math.max(designPx(90), panelHeight - scrollY - designPx(8)));
        treeContent = new UIContainer();
        treeContent.setX(new PixelConstraint(0));
        treeContent.setY(new PixelConstraint(0));
        treeContent.setWidth(new PixelConstraint(panelWidth - designPx(28)));
        treeContent.setHeight(new PixelConstraint(1));
        treeScroll.addChild(treeContent);
        treeScroll.onMouseDragConsumer((mouseX, mouseY, button) -> {
            if (!dragSourceId.isBlank() && button == 0) treeDragActive = true;
        });
        treeScroll.onMouseLeaveRunnable(() -> {
            if (treeDragActive) dragTargetId = "";
        });
        treeScroll.onMouseReleaseRunnable(this::finishTreeDrag);
        refreshTree();
    }

    private void buildDetailPanel(UIBlock panel, int panelWidth, int panelHeight) {
        detailPanelWidth = panelWidth;
        ui.text(panel, 14, 12, panelWidth - 28, "STEP DETAILS", GuideEditorUi.MUTED);
        detailScroll = ui.scroll(panel, 8, 42, panelWidth - 16, panelHeight - 52);
        detailContent = new UIContainer();
        detailContent.setX(new PixelConstraint(0));
        detailContent.setY(new PixelConstraint(0));
        detailContent.setWidth(new PixelConstraint(panelWidth - 28));
        detailContent.setHeight(new PixelConstraint(1));
        detailScroll.addChild(detailContent);
        refreshDetails();
    }

    private void refreshTree() {
        if (treeScroll == null || treeContent == null) return;
        updateDoTogetherButtonLabel();
        float scrollY = treeScroll.getVerticalOffset();
        for (UIComponent child : new ArrayList<>(treeContent.getChildren())) treeContent.removeChild(child);
        List<GuideProjectStore.Row> rows = treeRows();
        int rowHeight = designPx(36);
        treeContent.setHeight(new PixelConstraint(Math.max(1, rows.size() * rowHeight)));
        for (int i = 0; i < rows.size(); i++) {
            GuideProjectStore.Row row = rows.get(i);
            int y = i * rowHeight;
            int indent = Math.min(designPx(20) * row.depth(), Math.max(0, treePanelWidth / 5));
            int rowWidth = Math.max(60, widthForTree() - indent);
            if (row.type().equals("group")) {
                boolean selected = selectedGroupIds.contains(row.id());
                Color color = selected ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON;
                UIBlock disclosure = ui.panel(treeContent, indent, y + 1,
                    designPx(28), rowHeight - 2,
                    GuideEditorUi.SURFACE);
                ui.text(disclosure, designPx(8), 0, designPx(14),
                    row.expanded() ? "▾" : "▸", GuideEditorUi.TEXT);
                disclosure.onMouseClickConsumer(event -> {
                    if (event.getMouseButton() == 0) toggleGroupCollapsed(row.id());
                });
                UIBlock groupRow = ui.panel(treeContent, indent + designPx(30), y + 1,
                    Math.max(34, rowWidth - designPx(30)), rowHeight - 2, color);
                ui.text(groupRow, designPx(8), 0, Math.max(1, rowWidth - designPx(48)),
                    row.name(),
                    GuideEditorUi.ACCENT);
                groupRow.onMouseClickConsumer(event -> {
                    if (event.getMouseButton() == 1) {
                        selectTreeGroup(row.id(), false);
                        showPopup("group-context");
                    } else if (event.getMouseButton() == 0) {
                        selectTreeGroup(row.id(), Client.MINECRAFT.hasControlDown());
                    }
                });
                continue;
            }
            if (row.type().equals("folder")) {
                UIBlock folderRow = ui.panel(treeContent, indent, y + 1, rowWidth, rowHeight - 2,
                    GuideEditorUi.BUTTON);
                ui.text(folderRow, designPx(8), 0, rowWidth - designPx(16),
                    (row.expanded() ? "▾  " : "▸  ") + row.name(), GuideEditorUi.TEXT);
                folderRow.onMouseClickConsumer(event -> {
                    if (event.getMouseButton() == 1) {
                        popupFolderId = row.id();
                        showPopup("folder-context");
                    } else if (event.getMouseButton() == 0) {
                        beginTreeDrag(row.id(), row.type());
                        toggleFolder(row.id());
                    }
                });
                folderRow.onMouseEnterRunnable(() -> setDragTarget(row.id(), row.type()));
                continue;
            }
            int stepIndex = indexOfStepId(row.id());
            if (stepIndex < 0) continue;
            JsonObject step = draft.step(stepIndex);
            boolean primary = stepIndex == selectedStep;
            boolean selected = selectedSteps.contains(stepIndex);
            Color rowColor = primary ? GuideEditorUi.SELECTED :
                selected ? new Color(0x28, 0x37, 0x50) : GuideEditorUi.BUTTON;
            UIBlock stepRow = ui.panel(treeContent, indent, y + 1, rowWidth, rowHeight - 2, rowColor);
            JsonObject group = project == null ? null : GuideProjectStore.stepGroupForStep(project, row.id());
            if (group != null) ui.panel(stepRow, 0, 0, designPx(3), rowHeight - 2, GuideEditorUi.ACCENT);
            String doTogetherId = doTogetherSetForStep(row.id());
            if (doTogetherId != null) {
                ui.panel(stepRow, group == null ? 0 : designPx(4), 0, designPx(3),
                    rowHeight - 2, GuideEditorUi.ACCENT);
                if (i + 1 < rows.size() && rows.get(i + 1).type().equals("step") &&
                    doTogetherId.equals(doTogetherSetForStep(rows.get(i + 1).id()))) {
                    ui.panel(treeContent, indent + (group == null ? 0 : designPx(4)), y + rowHeight - 1,
                        designPx(3), 2, GuideEditorUi.ACCENT);
                }
            }
            String stepTypeId = step.has("type") ? step.get("type").getAsString() : "unknown";
            String title = stepTitle(stepIndex);
            int tagWidth = Math.min(designPx(64), Math.max(designPx(40), rowWidth / 4));
            int textWidth = Math.max(1, rowWidth - tagWidth - designPx(26));
            String dueLabel = isDueHere(stepIndex) ? "  ·  DUE HERE" : "";
            ui.text(stepRow, designPx(8), 0, textWidth,
                shorten((stepIndex + 1) + ". " + title + dueLabel, Math.max(8, textWidth / 6)),
                isDueHere(stepIndex) ? GuideEditorUi.WARNING : GuideEditorUi.TEXT);
            UIBlock typeTag = ui.panel(stepRow, rowWidth - tagWidth - designPx(4), 0,
                tagWidth, rowHeight - 2, GuideEditorUi.SURFACE);
            ui.text(typeTag, designPx(4), 0, tagWidth - designPx(6), shortTypeTag(stepTypeId),
                GuideEditorUi.MUTED);
            Color issueColor = stepIssueColor(stepIndex);
            String issueReason = stepIssueReason(stepIndex);
            if (issueColor != null) ui.text(stepRow, rowWidth - tagWidth - designPx(20), 0,
                designPx(16), "!", issueColor);
            stepRow.onMouseClickConsumer(event -> {
                if (event.getMouseButton() == 1) {
                    if (!selectedSteps.contains(stepIndex)) selectOnly(stepIndex);
                    showPopup("step-context");
                } else {
                    if (event.getMouseButton() == 0) beginTreeDrag(row.id(), row.type());
                    selectTreeStep(stepIndex);
                }
            });
            stepRow.onMouseEnterRunnable(() -> {
                setDragTarget(row.id(), row.type());
                if (issueReason != null) {
                    if (!hoveredProblemStepId.equals(row.id())) {
                        hoverStatusBackup = status;
                        hoverErrorBackup = errorStatus;
                        hoveredProblemStepId = row.id();
                    }
                    setStatus(issueReason, true);
                }
            });
            stepRow.onMouseLeaveRunnable(() -> {
                if (issueReason != null && hoveredProblemStepId.equals(row.id())) {
                    hoveredProblemStepId = "";
                    setStatus(hoverStatusBackup, hoverErrorBackup);
                }
            });
        }
        treeScroll.scrollTo(treeScroll.getHorizontalOffset(), scrollY, false);
    }

    private void beginTreeDrag(String nodeId, String nodeType) {
        dragSourceId = nodeId;
        dragSourceType = nodeType;
        dragTargetId = nodeId;
        dragTargetType = nodeType;
        treeDragActive = false;
    }

    private void setDragTarget(String nodeId, String nodeType) {
        if (treeDragActive) {
            dragTargetId = nodeId;
            dragTargetType = nodeType;
        }
    }

    private void finishTreeDrag() {
        if (!treeDragActive || dragSourceId.isBlank() || dragTargetId.isBlank() ||
            dragSourceId.equals(dragTargetId) || project == null) {
            clearTreeDrag();
            return;
        }
        try {
            String targetType = dragTargetType;
            if (dragSourceType.equals("step") && targetType.equals("folder")) {
                draft.checkpoint();
                GuideProjectStore.moveSteps(project, List.of(dragSourceId), dragTargetId);
            } else if (dragSourceType.equals("folder")) {
                draft.checkpoint();
                GuideProjectStore.moveNodeRelative(project, dragSourceId, dragTargetId, true);
            } else {
                int sourceIndex = indexOfStepId(dragSourceId);
                int targetIndex = indexOfStepId(dragTargetId);
                if (sourceIndex < 0 || targetIndex < 0) {
                    throw new IllegalArgumentException("The selected tree item can no longer be moved.");
                }
                draft.moveStep(sourceIndex, targetIndex - (sourceIndex < targetIndex ? 1 : 0));
                GuideProjectStore.moveNodeRelative(project, dragSourceId, dragTargetId, true);
                selectedStep = indexOfStepId(dragSourceId);
                selectedSteps.clear();
                selectedSteps.add(selectedStep);
                setStatus("Step moved before the selected tree item.", false);
            }
            autosaveDraft();
            rebuild();
        } catch (IllegalArgumentException exception) {
            setStatus(exception.getMessage() == null ? "Could not move the selected tree item." :
                exception.getMessage(), true);
            rebuild();
        } finally {
            clearTreeDrag();
        }
    }

    private void clearTreeDrag() {
        dragSourceId = "";
        dragSourceType = "";
        dragTargetId = "";
        dragTargetType = "";
        treeDragActive = false;
    }

    private void refreshDetails() {
        if (detailContent == null) return;
        for (UIComponent child : new ArrayList<>(detailContent.getChildren())) detailContent.removeChild(child);
        titleInput = null;
        noteInput = null;
        navToInput = null;
        previewContent = null;
        int contentWidth = Math.max(80, widthForDetails());
        detailContent.setHeight(new PixelConstraint(designPx(180)));
        criteriaInput = null;
        if (hasSelectedGroups()) {
            buildGroupDetails(contentWidth);
            return;
        }
        if (!hasSelection()) {
            ui.text(detailContent, 12, 12, contentWidth - 24,
                "Select a step to edit and preview it.", GuideEditorUi.MUTED);
            ui.button(detailContent, 12, 44, Math.min(180, contentWidth - 24), 30, "Add your first step",
                () -> showPopup("step-types"));
            ui.button(detailContent, 12, 82, Math.min(180, contentWidth - 24), 28, "Save draft", this::save);
            ui.button(detailContent, 12, 116, Math.min(180, contentWidth - 24), 28,
                "Validate / export", this::validateGuide);
            ui.button(detailContent, 12, 150, Math.min(180, contentWidth - 24), 28,
                "Apply to active guide", this::confirmApply);
            return;
        }
        JsonObject step = draft.step(selectedStep);
        String typeId = step.has("type") ? step.get("type").getAsString() : "unknown";
        String stepId = draft.stepId(selectedStep);
        JsonObject metadata = project == null ? null : GuideProjectStore.stepMetadata(project, stepId);
        int margin = designPx(14);
        int gap = designPx(8);
        int fieldWidth = Math.max(designPx(160), contentWidth - 2 * margin);
        int buttonHeight = designPx(32);
        int inputHeight = designPx(44);
        ui.text(detailContent, margin, designPx(8), fieldWidth - designPx(210),
            labelForType(typeId) + "  ·  " + (selectedStep + 1) + " / " + draft.steps().size(),
            GuideEditorUi.MUTED);
        int startWidth = designPx(150);
        ui.button(detailContent, contentWidth - margin - startWidth, designPx(5),
            startWidth, buttonHeight, "▶ Start from here", this::startFromSelectedStep);
        int prerequisiteWidth = designPx(132);
        ui.button(detailContent, contentWidth - 2 * margin - startWidth - prerequisiteWidth,
            designPx(5), prerequisiteWidth, buttonHeight, prerequisitesButtonLabel(step),
            this::editPrerequisites);

        if (!startStatus.isBlank()) {
            ui.text(detailContent, margin, designPx(40), fieldWidth,
                shorten(startStatus, Math.max(12, fieldWidth / 6)),
                startStatus.startsWith("Can't start:") ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        }
        int cursorY = designPx(startStatus.isBlank() ? 48 : 68);
        ui.text(detailContent, margin, cursorY, fieldWidth, "TITLE", GuideEditorUi.MUTED);
        cursorY += designPx(20);
        if (metadata != null) {
            titleInput = ui.textInput(detailContent, margin, cursorY, fieldWidth, inputHeight,
                "Short title", metadata.get("title").getAsString());
        } else {
            ui.text(detailContent, margin, cursorY, fieldWidth, "Project metadata unavailable.", GuideEditorUi.DANGER);
        }
        cursorY += inputHeight + gap;
        String issueReason = stepIssueReason(selectedStep);
        if (issueReason != null) {
            ui.text(detailContent, margin, cursorY, fieldWidth, "⚠ " + issueReason, GuideEditorUi.WARNING);
            cursorY += designPx(24);
        }
        if (typeId.equals("message")) {
            ui.text(detailContent, margin, cursorY, fieldWidth, "MESSAGE MATCH", GuideEditorUi.MUTED);
            cursorY += designPx(20);
            criteriaInput = ui.textInput(detailContent, margin, cursorY, fieldWidth, inputHeight,
                "Text that starts the unformatted chat message",
                step.has("criteria") ? step.get("criteria").getAsString() : "");
            cursorY += inputHeight + gap;
        }
        if (step.has("items")) {
            cursorY = buildItemsEditor(step, typeId, margin, cursorY, fieldWidth, buttonHeight);
        }

        // After items editor, show warning for unrecognized enchant/reforge values
        if (isEnchantOrReforgeType(typeId) && step.has("items") && step.get("items").isJsonObject()) {
            JsonObject items = step.getAsJsonObject("items");
            boolean hasUnrecognized = false;
            for (Map.Entry<String, com.google.gson.JsonElement> entry : items.entrySet()) {
                if (!entry.getValue().isJsonArray()) continue;
                for (com.google.gson.JsonElement value : entry.getValue().getAsJsonArray()) {
                    if (value.isJsonPrimitive() && !value.getAsString().isBlank()) {
                        String val = value.getAsString();
                        boolean recognized = typeId.equals("enchant")
                            ? isValidEnchantText(val)
                            : isValidReforgeName(val);
                        if (!recognized) hasUnrecognized = true;
                    }
                }
            }
            if (hasUnrecognized) {
                ui.text(detailContent, margin, cursorY, fieldWidth,
                    "⚠ Some enchant/reforge values were not recognized and will be kept with a warning.",
                    GuideEditorUi.WARNING);
                cursorY += designPx(24);
            }
        }

        if (isEnchantOrReforgeType(typeId) && step.has("items") && step.get("items").isJsonObject()
            && !step.getAsJsonObject("items").isEmpty()) {
            int setWidth = designPx(112);
            ui.button(detailContent, margin, cursorY, setWidth, buttonHeight, "Save Set",
                this::saveCurrentRequirementSet);
            ui.button(detailContent, margin + setWidth + gap, cursorY, setWidth, buttonHeight,
                "Apply Set", this::openSavedRequirementSets);
            cursorY += buttonHeight + gap;
        }

        ui.text(detailContent, margin, cursorY, fieldWidth - designPx(78), "NOTE (OPTIONAL)",
            GuideEditorUi.MUTED);
        if (metadata != null) {
            ui.button(detailContent, margin + fieldWidth - designPx(72), cursorY - designPx(5),
                designPx(72), designPx(26), "Saved", this::openSavedNotes);
            cursorY += designPx(22);
            int noteHeight = designPx(84);
            noteInput = ui.multilineTextInput(detailContent, margin, cursorY, fieldWidth, noteHeight,
                "Optional player-facing note", metadata.get("note").getAsString());
            cursorY += noteHeight + gap;
            ui.button(detailContent, margin, cursorY, designPx(132), buttonHeight,
                "Save this note", this::beginSaveCurrentNote);
        } else {
            cursorY += designPx(20);
            ui.text(detailContent, margin, cursorY, fieldWidth, "Project metadata unavailable.",
                GuideEditorUi.DANGER);
        }
        cursorY += buttonHeight + gap;
        ui.text(detailContent, margin, cursorY, fieldWidth, "WALK TO (OPTIONAL)", GuideEditorUi.MUTED);
        cursorY += designPx(20);
        int placeWidth = designPx(92);
        navToInput = ui.textInput(detailContent, margin, cursorY, fieldWidth - placeWidth - gap,
            inputHeight, "Navigation target", step.has("navTo") ? step.get("navTo").getAsString() : "");
        ui.button(detailContent, margin + fieldWidth - placeWidth, cursorY, placeWidth,
            inputHeight, "Places", () -> showPopup("places"));
        cursorY += inputHeight + gap;
        ui.text(detailContent, margin, cursorY, fieldWidth, "IN-GAME PREVIEW", GuideEditorUi.MUTED);
        cursorY += designPx(20);
        int previewHeight = designPx(142);
        UIBlock preview = ui.panel(detailContent, margin, cursorY, fieldWidth, previewHeight, GuideEditorUi.INPUT);
        previewContent = ui.container(preview, designPx(8), designPx(8),
            Math.max(1, fieldWidth - designPx(16)), previewHeight - designPx(16));
        refreshInstructionPreview();
        cursorY += previewHeight + gap;
        if (isDueHere(selectedStep)) {
            ui.text(detailContent, margin, cursorY, fieldWidth,
                "DUE HERE  ·  next step waits for this Do Together set", GuideEditorUi.WARNING);
            cursorY += designPx(28);
        }
        int editWidth = designPx(150);
        if (!isEnchantOrReforgeType(typeId)) {
            ui.button(detailContent, margin, cursorY, editWidth, buttonHeight,
                "More step fields", this::editSelected);
        }
        ui.button(detailContent, margin + editWidth + gap, cursorY, editWidth, buttonHeight,
            "Waypoints", this::editWaypoints);
        detailContent.setHeight(new PixelConstraint(Math.max(cursorY + buttonHeight + gap, designPx(180))));
    }

    private int buildItemsEditor(JsonObject step, String typeId, int x, int cursorY,
                                 int fieldWidth, int buttonHeight) {
        if (!itemCatalogLoaded && !itemCatalogLoading && itemCatalogError.isBlank()) loadItemCatalog();
        ui.text(detailContent, x, cursorY, fieldWidth, "ITEMS", GuideEditorUi.MUTED);
        cursorY += designPx(22);
        com.google.gson.JsonElement items = step.get("items");
        int rowHeight = designPx(42);
        if (items.isJsonObject() && isEnchantOrReforgeType(typeId)) {
            return renderEnchantOrReforgeTags(x, cursorY, fieldWidth, buttonHeight, step);
        }
        if (items.isJsonObject() && isCountItemsType(typeId)) {
            JsonObject counts = items.getAsJsonObject();
            for (Map.Entry<String, com.google.gson.JsonElement> entry : counts.entrySet()) {
                if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isNumber()) {
                    ui.text(detailContent, x, cursorY, fieldWidth,
                        "Edit item requirements in More step fields.", GuideEditorUi.MUTED);
                    cursorY += designPx(22);
                    break;
                }
                int count = entry.getValue().getAsInt();
                int control = designPx(32);
                int countWidth = designPx(38);
                int controlX = x + fieldWidth - (2 * control + countWidth + 2 * designPx(3));
                ui.text(detailContent, x, cursorY, Math.max(1, controlX - x - designPx(8)),
                    itemDisplayName(entry.getKey()), GuideEditorUi.TEXT);
                ui.button(detailContent, controlX, cursorY, control, buttonHeight, "−",
                    () -> changeItemCount(entry.getKey(), -1));
                ui.text(detailContent, controlX + control + designPx(3), cursorY, countWidth,
                    Integer.toString(count), GuideEditorUi.TEXT);
                ui.button(detailContent, controlX + control + countWidth + 2 * designPx(3),
                    cursorY, control, buttonHeight, "+", () -> changeItemCount(entry.getKey(), 1));
                cursorY += rowHeight;
            }
            ui.button(detailContent, x, cursorY, designPx(112), buttonHeight, "+ Add item",
                () -> openAddItemPopup(true));
            cursorY += buttonHeight + designPx(8);
            return cursorY;
        }
        if (items.isJsonArray() && isStringItemListType(typeId)) {
            JsonArray itemIds = items.getAsJsonArray();
            for (com.google.gson.JsonElement element : itemIds) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) continue;
                String itemId = element.getAsString();
                int removeWidth = designPx(70);
                ui.text(detailContent, x, cursorY, fieldWidth - removeWidth - designPx(8),
                    itemDisplayName(itemId), GuideEditorUi.TEXT);
                ui.button(detailContent, x + fieldWidth - removeWidth, cursorY, removeWidth,
                    buttonHeight, "Remove", () -> removeItem(itemId));
                cursorY += rowHeight;
            }
            ui.button(detailContent, x, cursorY, designPx(112), buttonHeight, "+ Add item",
                () -> openAddItemPopup(false));
            cursorY += buttonHeight + designPx(8);
            return cursorY;
        }
        ui.text(detailContent, x, cursorY, fieldWidth,
            shorten(itemSummary(items), Math.max(12, fieldWidth / 6)), GuideEditorUi.TEXT);
        cursorY += designPx(24);
        ui.button(detailContent, x, cursorY, designPx(166), buttonHeight,
            "Edit requirements", this::editSelected);
        return cursorY + buttonHeight + designPx(8);
    }

    private int renderEnchantOrReforgeTags(int x, int cursorY, int fieldWidth, int buttonHeight,
                                            JsonObject step) {
        JsonObject items = step.getAsJsonObject("items");
        int rowHeight = designPx(42);
        int tagHeight = designPx(26);
        for (Map.Entry<String, com.google.gson.JsonElement> entry : items.entrySet()) {
            if (!entry.getValue().isJsonArray()) continue;
            String itemId = entry.getKey();
            JsonArray values = entry.getValue().getAsJsonArray();
            ui.text(detailContent, x, cursorY, fieldWidth - designPx(70) - designPx(8),
                itemDisplayName(itemId), GuideEditorUi.TEXT);
            ui.button(detailContent, x + fieldWidth - designPx(70), cursorY, designPx(70),
                buttonHeight, "Remove", () -> removeItem(itemId));
            cursorY += rowHeight;
            for (int i = 0; i < values.size(); i++) {
                final String val = values.get(i).getAsString();
                ui.text(detailContent, x + designPx(10), cursorY, fieldWidth - designPx(80), val,
                    GuideEditorUi.TEXT);
                ui.button(detailContent, x + fieldWidth - designPx(60), cursorY, designPx(50),
                    buttonHeight, "−", () -> removeValue(itemId, val));
                cursorY += tagHeight;
            }
        }
        ui.button(detailContent, x, cursorY, designPx(112), buttonHeight, "+ Add item",
            () -> openAddItemPopup(false));
        return cursorY + buttonHeight + designPx(8);
    }

    private void removeValue(String itemId, String value) {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        if (!step.has("items") || !step.get("items").isJsonObject()) return;
        JsonArray values = step.getAsJsonObject("items").getAsJsonArray(itemId);
        if (values == null) return;
        draft.checkpoint();
        for (int i = values.size() - 1; i >= 0; i--) {
            if (values.get(i).isJsonPrimitive() && values.get(i).getAsString().equals(value)) {
                values.remove(i);
            }
        }
        if (values.isEmpty()) step.getAsJsonObject("items").remove(itemId);
        autosaveDraft();
        refreshTree();
        refreshDetails();
    }

    private void saveCurrentRequirementSet() {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        if (!step.has("items") || !step.get("items").isJsonObject()) return;
        String typeId = step.get("type").getAsString();
        JsonObject items = step.getAsJsonObject("items");
        if (items.isEmpty()) {
            setStatus("Add at least one item requirement before saving a set.", true);
            return;
        }
        for (Map.Entry<String, com.google.gson.JsonElement> entry : items.entrySet()) {
            if (!entry.getValue().isJsonArray() || entry.getValue().getAsJsonArray().isEmpty()) {
                setStatus("Finish the requirement values for every item before saving the set.", true);
                return;
            }
        }
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            try {
                String fileName = GuideRequirementSetStore.fileName(name);
                Path path = GuideRequirementSetStore.DIRECTORY.resolve(fileName);
                if (Files.exists(path)) {
                    setStatus("A set with that name already exists.", true);
                    return;
                }
                GuideRequirementSetStore.save(fileName,
                    GuideRequirementSetStore.create(name.trim(), typeId, items));
                setStatus("Reusable set saved.", false);
            } catch (IOException | RuntimeException exception) {
                setStatus(exception.getMessage() == null
                    ? "Could not save the item set." : exception.getMessage(), true);
            }
        }, "Save Item Set"));
    }

    private void openSavedRequirementSets() {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        String typeId = step.get("type").getAsString();
        Client.MINECRAFT.setScreenAndShow(
            new GuideRequirementSetScreen(this, typeId, this::applyRequirementSet));
    }

    private void applyRequirementSet(JsonObject setItems) {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        if (!step.has("items") || !step.get("items").isJsonObject()) return;
        JsonObject items = step.getAsJsonObject("items");
        draft.checkpoint();
        for (Map.Entry<String, com.google.gson.JsonElement> entry : setItems.entrySet()) {
            items.remove(entry.getKey());
            items.add(entry.getKey(), entry.getValue().deepCopy());
        }
        autosaveDraft();
        refreshTree();
        refreshDetails();
        setStatus("Applied set; matching item IDs were replaced and other requirements were kept.", false);
    }

    private static boolean isCountItemsType(String typeId) {
        return Set.of("buy", "has", "supercraft").contains(typeId);
    }

    private static boolean isStringItemListType(String typeId) {
        return Set.of("sell", "store", "retrieve").contains(typeId);
    }

    private static boolean isEnchantOrReforgeType(String typeId) {
        return typeId.equals("enchant") || typeId.equals("reforge");
    }

    private boolean isValidEnchantText(String text) {
        if (itemCatalog == null || itemCatalog.isEmpty()) return false;
        for (ItemCatalogStore.Item item : itemCatalog) {
            if (item.lore().contains(text)) return true;
        }
        return false;
    }

    private boolean isValidReforgeName(String text) {
        if (itemCatalog == null || itemCatalog.isEmpty()) return false;
        for (ItemCatalogStore.Item item : itemCatalog) {
            if (item.lore().contains(text)) return true;
        }
        return false;
    }

    private String itemDisplayName(String itemId) {
        String normalizedId = ItemCatalogStore.normalizeItemId(itemId);
        for (ItemCatalogStore.Item item : itemCatalog) {
            if (item.id().equalsIgnoreCase(normalizedId)) return item.name();
        }
        return GuideInstructionFormatter.plainText(itemId.replace('_', ' '));
    }

    private void changeItemCount(String itemId, int delta) {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        if (!step.has("items") || !step.get("items").isJsonObject()) return;
        JsonObject items = step.getAsJsonObject("items");
        int current = items.has(itemId) ? items.get(itemId).getAsInt() : 0;
        draft.checkpoint();
        if (current + delta <= 0) items.remove(itemId);
        else items.addProperty(itemId, current + delta);
        autosaveDraft();
        refreshTree();
        refreshDetails();
    }

    private void removeItem(String itemId) {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        if (!step.has("items")) return;
        draft.checkpoint();
        com.google.gson.JsonElement items = step.get("items");
        if (items.isJsonArray()) {
            JsonArray values = items.getAsJsonArray();
            for (int i = values.size() - 1; i >= 0; i--) {
                if (values.get(i).isJsonPrimitive() &&
                    values.get(i).getAsString().equals(itemId)) values.remove(i);
            }
        } else if (items.isJsonObject()) {
            items.getAsJsonObject().remove(itemId);
        }
        autosaveDraft();
        refreshTree();
        refreshDetails();
    }

    private void openAddItemPopup(boolean count) {
        popupCountInput = null;
        popupSelectedItemId = "";
        popupSelectedResultIndex = 0;
        showPopup(count ? "add-count-item" : "add-list-item");
        if (popupInput != null) ui.focusComponent(popupInput);
        loadItemCatalog();
    }

    private void addItemFromPopup() {
        if (!hasSelection()) return;
        String itemId = popupSelectedItemId;
        if (itemId.isBlank()) {
            popupError = "Select an item from the results.";
            showPopup(popupMode);
            if (popupInput != null) ui.focusComponent(popupInput);
            return;
        }
        JsonObject step = draft.step(selectedStep);
        com.google.gson.JsonElement items = step.get("items");
        try {
            draft.checkpoint();
            if (items.isJsonObject() && isCountItemsType(step.get("type").getAsString())) {
                int count = Integer.parseInt(popupCountInput == null ? "1" : popupCountInput.getText().trim());
                if (count < 1) {
                    throw new IllegalArgumentException("Enter a positive count for this item.");
                }
                items.getAsJsonObject().addProperty(itemId, count);
            } else if (items.isJsonObject() && isEnchantOrReforgeType(step.get("type").getAsString())) {
                if (items.getAsJsonObject().has(itemId)) {
                    throw new IllegalArgumentException("That item is already in this step.");
                }
                items.getAsJsonObject().add(itemId, new JsonArray());
            } else if (items.isJsonArray() && isStringItemListType(step.get("type").getAsString())) {
                for (com.google.gson.JsonElement element : items.getAsJsonArray()) {
                    if (element.getAsString().equals(itemId)) {
                        throw new IllegalArgumentException("That item is already in this step.");
                    }
                }
                items.getAsJsonArray().add(itemId);
            } else {
                throw new IllegalArgumentException("Use More step fields to edit this item list.");
            }
            autosaveDraft();
            popupError = "";
            showPopup("");
            refreshTree();
            refreshDetails();
        } catch (NumberFormatException exception) {
            popupError = "Enter a whole-number item count.";
            showPopup(popupMode);
        } catch (IllegalArgumentException exception) {
            popupError = exception.getMessage() == null ? "Could not add that item." : exception.getMessage();
            showPopup(popupMode);
        }
    }

    private void loadItemCatalog() {
        if (itemCatalogLoading || itemCatalogLoaded) return;
        itemCatalogLoading = true;
        CompletableFuture.supplyAsync(() -> {
            try {
                ItemCatalogStore.importLocalNeuRepository();
                return ItemCatalogStore.search("");
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }).whenComplete((items, error) -> Client.MINECRAFT.schedule(() -> {
            itemCatalogLoading = false;
            if (error != null) {
                Throwable cause = error;
                while (cause.getCause() != null) cause = cause.getCause();
                itemCatalogError = cause.getMessage() == null
                    ? "Could not load the item catalog." : cause.getMessage();
            } else {
                itemCatalog = items;
                itemCatalogLoaded = true;
                itemCatalogError = "";
            }
            if (editorInitialized) {
                boolean itemPopupOpen = popupMode.equals("add-count-item") || popupMode.equals("add-list-item");
                if (itemPopupOpen) rebuildItemPopup(!popupSelectedItemId.isBlank());
                else buildUi();
            }
        }));
    }

    private List<ItemCatalogStore.Item> matchingPopupItems() {
        if (!itemCatalogLoaded || popupInputValue == null || popupInputValue.isBlank()) return List.of();
        return ItemCatalogStore.searchItems(itemCatalog, popupInputValue);
    }

    private void onItemSearchChanged() {
        popupInputValue = popupInput == null ? "" : popupInput.getText();
        popupSelectedItemId = "";
        popupSelectedResultIndex = 0;
        popupError = "";
        rebuildItemPopup(false);
    }

    private void moveItemSearchSelection(int delta) {
        List<ItemCatalogStore.Item> matches = matchingPopupItems();
        if (matches.isEmpty()) return;
        popupSelectedResultIndex = Math.floorMod(popupSelectedResultIndex + delta, matches.size());
        popupSelectedItemId = "";
        rebuildItemPopup(false);
    }

    private void choosePopupItem(ItemCatalogStore.Item item) {
        popupSelectedItemId = item.id();
        List<ItemCatalogStore.Item> matches = matchingPopupItems();
        popupSelectedResultIndex = matches.indexOf(item);
        popupError = "";
        if (popupMode.equals("add-list-item")) {
            addItemFromPopup();
            return;
        }
        rebuildItemPopup(true);
    }

    private void chooseCurrentPopupItem() {
        List<ItemCatalogStore.Item> matches = matchingPopupItems();
        if (matches.isEmpty()) return;
        int selected = Math.max(0, Math.min(popupSelectedResultIndex, matches.size() - 1));
        choosePopupItem(matches.get(selected));
    }

    private void rebuildItemPopup(boolean focusCount) {
        if (popupInput != null) popupInputValue = popupInput.getText();
        if (popupCountInput != null) popupCountValue = popupCountInput.getText();
        buildUi();
        if (focusCount && popupCountInput != null) ui.focusComponent(popupCountInput);
        else if (popupInput != null) ui.focusComponent(popupInput);
    }

    private void confirmAddItemFromPopup() {
        if (popupSelectedItemId.isBlank()) {
            chooseCurrentPopupItem();
            return;
        }
        addItemFromPopup();
    }

    private void refreshInstructionPreview() {
        if (previewContent == null || !hasSelection() || project == null) return;
        for (UIComponent child : new ArrayList<>(previewContent.getChildren())) previewContent.removeChild(child);
        JsonObject step = draft.step(selectedStep);
        String instruction = GuideInstructionFormatter.instruction(step,
            GuideProjectStore.stepMetadata(project, draft.stepId(selectedStep)),
            GuideProjectStore.globalTheme(project));
        String[] lines = instruction.split("\\n", -1);
        int lineHeight = designPx(20);
        for (int i = 0; i < Math.min(5, lines.length); i++) {
            drawColoredPreviewLine(previewContent, i * lineHeight, lines[i],
                Math.max(1, widthForDetails() - designPx(52)));
        }
    }

    private void drawColoredPreviewLine(UIContainer parent, int y, String line, int maxWidth) {
        Matcher matcher = FORMATTING_CODE.matcher(line);
        int x = 0;
        int start = 0;
        Color color = GuideEditorUi.TEXT;
        while (matcher.find()) {
            if (matcher.start() > start) {
                UIText segment = ui.text(parent, x, y, maxWidth - x,
                    line.substring(start, matcher.start()), color);
                x += (int) Math.ceil(segment.getTextWidth());
            }
            color = colorForCode(matcher.group(1).charAt(0), color);
            start = matcher.end();
            if (x >= maxWidth) return;
        }
        if (start < line.length() && x < maxWidth) {
            ui.text(parent, x, y, maxWidth - x, line.substring(start), color);
        }
    }

    private static Color colorForCode(char code, Color current) {
        return switch (Character.toLowerCase(code)) {
            case '0' -> new Color(0x000000);
            case '1' -> new Color(0x0000AA);
            case '2' -> new Color(0x00AA00);
            case '3' -> new Color(0x00AAAA);
            case '4' -> new Color(0xAA0000);
            case '5' -> new Color(0xAA00AA);
            case '6' -> new Color(0xFFAA00);
            case '7' -> new Color(0xAAAAAA);
            case '8' -> new Color(0x555555);
            case '9' -> new Color(0x5555FF);
            case 'a' -> new Color(0x55FF55);
            case 'b' -> new Color(0x55FFFF);
            case 'c' -> new Color(0xFF5555);
            case 'd' -> new Color(0xFF55FF);
            case 'e' -> new Color(0xFFFF55);
            case 'f', 'r' -> GuideEditorUi.TEXT;
            default -> current;
        };
    }

    private void buildGroupDetails(int contentWidth) {
        int fieldWidth = Math.max(24, contentWidth - 24);
        if (selectedGroupIds.size() != 1) {
            ui.text(detailContent, 12, 12, fieldWidth, selectedGroupIds.size() + " Groups selected",
                GuideEditorUi.TEXT);
            ui.text(detailContent, 12, 40, fieldWidth,
                "Use Nest to make a parent Group. Ctrl-click Group rows to select multiple.",
                GuideEditorUi.MUTED);
            ui.button(detailContent, 12, 76, Math.min(196, fieldWidth), 28,
                "Nest selected Groups", this::toggleStructuralGroup);
            return;
        }
        String groupId = selectedGroupIds.iterator().next();
        JsonObject group;
        try {
            group = GuideProjectStore.stepGroupById(project, groupId);
        } catch (IllegalArgumentException exception) {
            selectedGroupIds.clear();
            return;
        }
        int count = GuideProjectStore.stepGroupStepCount(project, groupId);
        ui.text(detailContent, 12, 12, fieldWidth, "EDITOR GROUP", GuideEditorUi.MUTED);
        ui.text(detailContent, 12, 36, fieldWidth, group.get("name").getAsString(), GuideEditorUi.TEXT);
        ui.text(detailContent, 12, 62, fieldWidth,
            count + (count == 1 ? " step in this Group" : " steps in this Group"),
            GuideEditorUi.MUTED);
        ui.text(detailContent, 12, 88, fieldWidth,
            "Groups are editor-only; they do not change Do Together or guide playback.",
            GuideEditorUi.MUTED);
        ui.button(detailContent, 12, 126, Math.min(196, fieldWidth), 28, "Rename Group", () -> {
            popupGroupId = groupId;
            showPopup("group-name");
            if (popupInput != null) ui.focusComponent(popupInput);
        });
        ui.button(detailContent, 12, 160, Math.min(196, fieldWidth), 28,
            group.has("collapsed") && group.get("collapsed").getAsBoolean()
                ? "Expand Group" : "Collapse Group",
            () -> toggleGroupCollapsed(groupId));
        ui.button(detailContent, 12, 194, Math.min(196, fieldWidth), 28,
            "Remove Group", () -> removeStructuralGroup(groupId));
    }

    private static String prerequisitesButtonLabel(JsonObject step) {
        int count = step.has("prerequisites") && step.get("prerequisites").isJsonArray()
            ? step.getAsJsonArray("prerequisites").size() : 0;
        return count == 0 ? "Add prerequisites…" : "Prerequisites (" + count + ")…";
    }

    private void editPrerequisites() {
        if (!hasSelection()) return;
        persistMetadataInput();
        draft.checkpoint();
        autosaveDraft();
        Client.MINECRAFT.setScreenAndShow(new GuidePrerequisitesScreen(this, draft.step(selectedStep)));
    }

    private void toggleInstructionOverride() {
        if (!hasSelection() || project == null) return;
        JsonObject metadata = GuideProjectStore.stepMetadata(project, draft.stepId(selectedStep));
        GuideProjectStore.setInstructionOverride(project, draft, draft.stepId(selectedStep),
            !metadata.get("instructionOverride").getAsBoolean());
        setStatus("Step instruction text mode changed.", false);
        rebuild();
    }

    private String itemSummary(com.google.gson.JsonElement items) {
        List<String> summary = new ArrayList<>();
        if (items.isJsonObject()) {
            for (Map.Entry<String, com.google.gson.JsonElement> entry : items.getAsJsonObject().entrySet()) {
                String count = entry.getValue().isJsonPrimitive()
                    ? entry.getValue().getAsString() : entry.getValue().toString();
                summary.add(entry.getKey() + " × " + count);
            }
        } else if (items.isJsonArray()) {
            for (com.google.gson.JsonElement element : items.getAsJsonArray()) {
                if (!element.isJsonObject()) {
                    summary.add(element.toString());
                    continue;
                }
                JsonObject item = element.getAsJsonObject();
                String name = item.has("skyblockId") ? item.get("skyblockId").getAsString() :
                    item.has("item") ? item.get("item").getAsString() : item.toString();
                summary.add(name + (item.has("count") ? " × " + item.get("count").getAsString() : ""));
            }
        } else {
            return items.toString();
        }
        return summary.isEmpty() ? "No items configured." : String.join(", ", summary);
    }

    private String stepTitle(int index) {
        JsonObject step = draft.step(index);
        if (project != null) {
            String title = GuideProjectStore.stepMetadata(project, draft.stepId(index)).get("title").getAsString();
            if (!GuideInstructionFormatter.plainText(title).isBlank()) {
                return GuideInstructionFormatter.plainText(title);
            }
        }
        String instruction = project == null
            ? step.has("instruction") ? step.get("instruction").getAsString() : ""
            : GuideInstructionFormatter.instruction(step,
                GuideProjectStore.stepMetadata(project, draft.stepId(index)), GuideProjectStore.globalTheme(project));
        String title = GuideInstructionFormatter.titleFromInstruction(instruction);
        return title.isBlank() ? "Untitled step" : title;
    }

    private String stepIssueReason(int index) {
        JsonObject step = draft.step(index);
        if (!step.has("type") || GuideStepType.fromId(step.get("type").getAsString()) == null) {
            return "This step has an unknown type.";
        }
        if (step.get("type").getAsString().equals("message") &&
            (!step.has("criteria") || step.get("criteria").getAsString().isBlank())) {
            return "Message steps need a non-empty match criterion.";
        }
        String instruction = project == null
            ? step.has("instruction") ? step.get("instruction").getAsString() : ""
            : GuideInstructionFormatter.instruction(step,
                GuideProjectStore.stepMetadata(project, draft.stepId(index)), GuideProjectStore.globalTheme(project));
        if (instruction.isBlank()) return "This step needs an instruction or short title.";
        if (instruction.toLowerCase(java.util.Locale.ROOT).contains("todo")) {
            return "The instruction still contains TODO text.";
        }
        int itemCount = itemSummaryCount(step.get("items"));
        if (itemCount > 0) {
            long lines = instruction.lines().filter(line -> line.contains("%n%")).count();
            if (lines != itemCount) return "The instruction has " + lines +
                " item-count lines for " + itemCount + " configured items.";
        }
        return null;
    }

    private Color stepIssueColor(int index) {
        String reason = stepIssueReason(index);
        if (reason == null) return null;
        return reason.contains("TODO") || reason.startsWith("The instruction has")
            ? GuideEditorUi.WARNING : GuideEditorUi.DANGER;
    }

    private static String shortTypeTag(String typeId) {
        return switch (typeId) {
            case "message" -> "MSG";
            case "subArea" -> "AREA";
            case "guiItem" -> "GUI";
            case "clickSlot" -> "CLICK";
            case "upgradeMinion" -> "MINION";
            case "experience" -> "XP";
            default -> typeId.toUpperCase(java.util.Locale.ROOT).substring(
                0, Math.min(6, typeId.length()));
        };
    }

    private String doTogetherSetForStep(String stepId) {
        if (project == null || !project.has("doTogetherSets") || !project.get("doTogetherSets").isJsonArray()) {
            return null;
        }
        for (var element : project.getAsJsonArray("doTogetherSets")) {
            JsonObject group = element.getAsJsonObject();
            if (group.getAsJsonArray("stepIds").asList().stream()
                .anyMatch(member -> member.getAsString().equals(stepId))) {
                return group.get("dueHereStepId").getAsString();
            }
        }
        return null;
    }

    private String doTogetherActionLabel() {
        if (project != null && selectedSteps.stream()
            .anyMatch(index -> GuideProjectStore.isDoTogetherMember(project, draft.stepId(index)))) {
            return "Ungroup";
        }
        return "Do together";
    }

    private String groupSelectionActionLabel() {
        if (project != null && selectedSteps.stream()
            .anyMatch(index -> GuideProjectStore.stepGroupForStep(project, draft.stepId(index)) != null)) {
            return "Ungroup";
        }
        return "Group selected steps";
    }

    private void updateDoTogetherButtonLabel() {
        if (doTogetherButton == null) return;
        for (UIComponent child : doTogetherButton.getChildren()) {
            if (child instanceof UIText label) {
                label.setText(doTogetherActionLabel());
                return;
            }
        }
    }

    private static int itemSummaryCount(com.google.gson.JsonElement items) {
        if (items == null) return 0;
        if (items.isJsonObject()) return items.getAsJsonObject().size();
        if (items.isJsonArray()) return items.getAsJsonArray().size();
        return 0;
    }

    private void buildPopup() {
        int popupWidth = Math.min(360, width - 28);
        boolean addItemPopup = popupMode.equals("add-count-item") || popupMode.equals("add-list-item");
        int popupHeight = Math.min(addItemPopup || popupMode.equals("saved-notes") ? 500 :
            popupMode.equals("guide-menu") ? 470 : 390,
            height - (addItemPopup ? 60 : 100));
        int x = (width - popupWidth) / 2;
        int y = (height - popupHeight) / 2;
        UIBlock overlay = ui.panel(null, 0, 0, width, height, new Color(0, 0, 0, 120));
        UIBlock card = ui.panel(null, x, y, popupWidth, popupHeight, GuideEditorUi.SURFACE);
        String title = popupMode.equals("step-types") ? "ADD A STEP" :
            popupMode.equals("capture") ? "CAPTURE" : popupMode.equals("group-name") ? "NAME GROUP" :
               popupMode.equals("group-context") ? "GROUP ACTIONS" :
                popupMode.equals("step-theme") ? "GLOBAL THEME" :
                popupMode.equals("new-folder") ? "NEW FOLDER" :
                popupMode.equals("folder-rename") ? "RENAME FOLDER" :
                popupMode.equals("folder-context") ? "FOLDER ACTIONS" :
                popupMode.equals("add-count-item") || popupMode.equals("add-list-item") ? "ADD ITEM" :
                popupMode.equals("step-context") ? "STEP ACTIONS" :
                popupMode.equals("places") ? "PLACES" : popupMode.contains("library") ? "LIBRARY" :
                    popupMode.equals("saved-notes") ? "SAVED NOTES" :
                    popupMode.equals("save-saved-note") ? "SAVE NOTE" :
                    popupMode.equals("rename-saved-note") ? "RENAME NOTE" :
                    popupMode.equals("quick-actions") ? "QUICK ACTIONS" : popupMode.equals("guide-menu")
                        ? "GUIDE MENU" : popupMode.equals("new-bingo") ? "NEW BINGO" : "SEARCH";
        ui.text(card, 14, 12, popupWidth - 56, title, GuideEditorUi.TEXT);
        ui.button(card, popupWidth - 40, 8, 28, 26, "×", () -> showPopup(""));
        if (popupMode.equals("step-types")) {
            ScrollComponent typeScroll = ui.scroll(card, 10, 46, popupWidth - 20, popupHeight - 58);
            UIContainer typeContent = new UIContainer();
            typeContent.setX(new PixelConstraint(0));
            typeContent.setY(new PixelConstraint(0));
            typeContent.setWidth(new PixelConstraint(popupWidth - 34));
            typeContent.setHeight(new PixelConstraint(GuideStepType.values().length * 34));
            typeScroll.addChild(typeContent);
            int row = 0;
            for (GuideStepType type : GuideStepType.values()) {
                int current = row++;
                ui.button(typeContent, 2, current * 34, popupWidth - 42, 30, type.label,
                    () -> addStep(type));
            }
        } else if (popupMode.equals("capture")) {
            ui.button(card, 14, 54, popupWidth - 28, 34, "World capture / waypoints", this::editWaypoints);
            ui.button(card, 14, 96, popupWidth - 28, 34, "Record a menu interaction", this::beginGuiRecording);
            ui.button(card, 14, 138, popupWidth - 28, 34, "Choose a saved place", () -> showPopup("places"));
        } else if (popupMode.equals("group-name")) {
            popupInput = ui.textInput(card, 14, 56, popupWidth - 28, 32,
                "Group name", popupInputValue == null ? groupName(popupGroupId) : popupInputValue);
            ui.button(card, 14, 100, popupWidth - 28, 30, "Save Group Name", this::saveGroupName);
        } else if (popupMode.equals("group-context")) {
            buildGroupContextPopup(card, popupWidth);
        } else if (popupMode.equals("step-theme")) {
            buildStepThemePopup(card, popupWidth);
        } else if (popupMode.equals("step-context")) {
            ui.button(card, 14, 54, popupWidth - 28, 30, "Duplicate selection", this::contextDuplicate);
            ui.button(card, 14, 90, popupWidth - 28, 30, "Delete selection", this::contextDelete);
            ui.button(card, 14, 126, popupWidth - 28, 30, groupSelectionActionLabel(), this::contextGroup);
            ui.button(card, 14, 162, popupWidth - 28, 30, doTogetherActionLabel(),
                this::contextDoTogether);
            ui.button(card, 14, 198, popupWidth - 28, 30, "Quick actions", () -> showPopup("quick-actions"));
        } else if (popupMode.equals("guide-menu")) {
            ui.button(card, 14, 48, popupWidth - 28, 28, "Save draft", this::save);
            ui.button(card, 14, 82, popupWidth - 28, 28, "Save as", this::saveAs);
            ui.button(card, 14, 116, popupWidth - 28, 28, "Apply to active guide", this::confirmApply);
            ui.button(card, 14, 150, popupWidth - 28, 28, "Duplicate guide", this::duplicateGuide);
            ui.button(card, 14, 184, popupWidth - 28, 28, "Rename guide", this::rename);
            ui.button(card, 14, 218, popupWidth - 28, 28, "Preview from selected step", this::openPreview);
            ui.button(card, 14, 252, popupWidth - 28, 28, "Validate guide", this::validateGuide);
            ui.button(card, 14, 286, popupWidth - 28, 28, "Manage folders", this::openFolders);
            ui.button(card, 14, 320, popupWidth - 28, 28, "Global theme colors",
                () -> showPopup("step-theme"));
            ui.button(card, 14, 354, popupWidth - 28, 28, "Quick actions",
                () -> showPopup("quick-actions"));
            if (GuideSaver.hasPreviousGuide()) {
                ui.button(card, 14, 388, popupWidth - 28, 28, "Restore previous guide", this::restorePreviousGuide);
            }
            ui.button(card, 14, 422, popupWidth - 28, 28, "Library folders", () -> showPopup("library"));
        } else if (popupMode.equals("saved-notes")) {
            popupInput = ui.textInput(card, 14, 48, popupWidth - 28, 32, "Search saved notes",
                popupInputValue == null ? "" : popupInputValue);
            buildSavedNotesPopup(card, popupWidth, popupHeight);
        } else if (popupMode.equals("save-saved-note") || popupMode.equals("rename-saved-note")) {
            popupInput = ui.textInput(card, 14, 56, popupWidth - 28, 32, "Short note name",
                popupInputValue == null ? "" : popupInputValue);
            ui.button(card, 14, 102, popupWidth - 28, 30,
                popupMode.equals("save-saved-note") ? "Save note" : "Rename note",
                popupMode.equals("save-saved-note") ? this::saveCurrentNoteToStore : this::renameSavedNote);
            if (!popupError.isBlank()) ui.text(card, 14, 142, popupWidth - 28, popupError, GuideEditorUi.DANGER);
        } else if (popupMode.equals("new-folder") || popupMode.equals("folder-rename")) {
            String existing = popupMode.equals("folder-rename") ? folderName(popupFolderId) : "";
            popupInput = ui.textInput(card, 14, 56, popupWidth - 28, 32,
                "Folder name", popupInputValue == null ? existing : popupInputValue);
            ui.button(card, 14, 102, popupWidth - 28, 30,
                popupMode.equals("folder-rename") ? "Save folder name" : "Create folder",
                popupMode.equals("folder-rename") ? this::renameFolderFromPopup : this::createFolderFromPopup);
            if (!popupError.isBlank()) ui.text(card, 14, 142, popupWidth - 28, popupError, GuideEditorUi.DANGER);
        } else if (popupMode.equals("folder-context")) {
            buildFolderContextPopup(card, popupWidth);
        } else if (popupMode.equals("add-count-item") || popupMode.equals("add-list-item")) {
            popupInput = ui.textInput(card, 14, 56, popupWidth - 28, 32,
                "Search items by name or ID", popupInputValue == null ? "" : popupInputValue);
            int listY = 96;
            if (popupMode.equals("add-count-item")) {
                popupCountInput = ui.textInput(card, 14, 96, popupWidth - 28, 30, "Count",
                    popupCountValue == null ? "1" : popupCountValue);
                listY = 134;
            }
            int buttonY = popupHeight - 52;
            int listHeight = Math.max(40, buttonY - listY - 8);
            if (itemCatalogLoading || !itemCatalogLoaded && itemCatalogError.isBlank()) {
                ui.text(card, 18, listY + 8, popupWidth - 36, "Loading items...", GuideEditorUi.MUTED);
            } else if (!itemCatalogError.isBlank()) {
                ui.text(card, 18, listY + 8, popupWidth - 36,
                    "Could not load items: " + itemCatalogError, GuideEditorUi.DANGER);
            } else if (popupInputValue == null || popupInputValue.isBlank()) {
                ui.text(card, 18, listY + 8, popupWidth - 36,
                    "Type to search item names and IDs.", GuideEditorUi.MUTED);
            } else {
                List<ItemCatalogStore.Item> matches = matchingPopupItems();
                if (matches.isEmpty()) {
                    ui.text(card, 18, listY + 8, popupWidth - 36, "No matching items.", GuideEditorUi.MUTED);
                } else {
                    ScrollComponent resultScroll = ui.scroll(card, 14, listY, popupWidth - 28, listHeight);
                    UIContainer resultContent = new UIContainer();
                    resultContent.setX(new PixelConstraint(0));
                    resultContent.setY(new PixelConstraint(0));
                    resultContent.setWidth(new PixelConstraint(popupWidth - 42));
                    resultContent.setHeight(new PixelConstraint(matches.size() * 36));
                    resultScroll.addChild(resultContent);
                    resultScroll.scrollTo(0,
                        Math.max(0, (popupSelectedResultIndex + 1) * 36 - listHeight), false);
                    for (int i = 0; i < matches.size(); i++) {
                        ItemCatalogStore.Item item = matches.get(i);
                        int rowY = i * 36;
                        UIBlock row = ui.panel(resultContent, 0, rowY, popupWidth - 46, 34,
                            i == popupSelectedResultIndex ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON);
                        ui.text(row, 8, 2, popupWidth - 62, item.name(), GuideEditorUi.TEXT);
                        UIText idLabel = ui.text(row, 8, 18, popupWidth - 62, item.id(), GuideEditorUi.MUTED);
                        idLabel.setTextScale(new PixelConstraint(0.75f));
                        row.onMouseClickConsumer(event -> choosePopupItem(item));
                    }
                }
            }
            ui.button(card, 14, buttonY, popupWidth - 28, 30, "Add item", this::confirmAddItemFromPopup);
            if (!popupError.isBlank()) ui.text(card, 14, popupHeight - 18, popupWidth - 28,
                popupError, GuideEditorUi.DANGER);
        } else if (popupMode.equals("new-bingo")) {
            ui.button(card, 14, 54, popupWidth - 28, 32, "Start a blank guide", this::createGuide);
            ui.button(card, 14, 94, popupWidth - 28, 32, "Duplicate this guide", this::duplicateGuide);
            ui.button(card, 14, 134, popupWidth - 28, 32, "Open saved guides",
                () -> Client.MINECRAFT.setScreenAndShow(new GuideDraftListScreen(this)));
            ui.button(card, 14, 174, popupWidth - 28, 32, "Browse the guide library",
                () -> showPopup("new-bingo-library"));
        } else if (popupMode.equals("search")) {
            ui.button(card, 14, 50, popupWidth - 28, 30, "Add a step", () -> showPopup("step-types"));
            ui.button(card, 14, 86, popupWidth - 28, 30, "Quick actions",
                () -> showPopup("quick-actions"));
            ui.button(card, 14, 122, popupWidth - 28, 30, "Library folders",
                () -> showPopup("library"));
            ui.button(card, 14, 158, popupWidth - 28, 30, "Places", () -> showPopup("places"));
            if (!searchQuery.isBlank()) {
                ui.text(card, 14, 198, popupWidth - 28, "Matching step types", GuideEditorUi.MUTED);
                int resultY = 222;
                for (GuideStepType type : GuideStepType.values()) {
                    if (!type.label.toLowerCase(java.util.Locale.ROOT).contains(
                        searchQuery.toLowerCase(java.util.Locale.ROOT))) continue;
                    ui.button(card, 14, resultY, popupWidth - 28, 28, type.label, () -> addStep(type));
                    resultY += 34;
                    if (resultY > popupHeight - 36) break;
                }
            }
        } else if (popupMode.equals("places")) {
            buildPlacePopup(card, popupWidth, popupHeight);
        } else if (popupMode.equals("library") || popupMode.equals("new-bingo-library")) {
            buildLibraryPopup(card, popupWidth, popupHeight, popupMode.equals("new-bingo-library"));
        } else if (popupMode.equals("quick-actions")) {
            buildQuickActionPopup(card, popupWidth, popupHeight);
        } else {
            ui.text(card, 14, 54, popupWidth - 28, "Search step types, quick actions, library folders, and places.",
                GuideEditorUi.MUTED);
        }
        overlay.onMouseClickConsumer(event -> showPopup(""));
        overlay.setColor(new Color(0, 0, 0, 115));
    }

    private void buildPlacePopup(UIBlock card, int popupWidth, int popupHeight) {
        JsonArray places;
        try {
            places = PlaceCatalogStore.load();
        } catch (IOException | RuntimeException exception) {
            ui.text(card, 14, 54, popupWidth - 28,
                "Could not load places: " + exception.getMessage(), GuideEditorUi.DANGER);
            return;
        }
        List<String> islands = places.asList().stream().filter(com.google.gson.JsonElement::isJsonObject)
            .map(element -> element.getAsJsonObject())
            .filter(place -> place.has("island") && place.get("island").isJsonPrimitive())
            .map(place -> place.get("island").getAsString())
            .filter(island -> !island.isBlank()).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        if (!placeIslandFilter.isBlank() && !islands.contains(placeIslandFilter)) placeIslandFilter = "";
        ui.button(card, 14, 46, popupWidth - 28, 28,
            "Island: " + (placeIslandFilter.isBlank() ? "All" : placeIslandFilter),
            () -> cyclePlaceIsland(islands));
        List<JsonObject> matches = new ArrayList<>();
        String query = searchQuery.toLowerCase(java.util.Locale.ROOT);
        for (com.google.gson.JsonElement element : places) {
            JsonObject place = element.getAsJsonObject();
            if (!placeIslandFilter.isBlank() && (!place.has("island") ||
                !place.get("island").getAsString().equalsIgnoreCase(placeIslandFilter))) continue;
            String searchable = place.toString().toLowerCase(java.util.Locale.ROOT);
            if (query.isBlank() || searchable.contains(query)) matches.add(place);
        }
        int listHeight = Math.max(50, popupHeight - 134);
        ScrollComponent scroll = ui.scroll(card, 10, 80, popupWidth - 20, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(popupWidth - 34));
        content.setHeight(new PixelConstraint(Math.max(1, matches.size() * 38)));
        scroll.addChild(content);
        for (int i = 0; i < matches.size(); i++) {
            JsonObject place = matches.get(i);
            String label = place.get("name").getAsString();
            if (place.has("island") && !place.get("island").getAsString().isBlank()) {
                label += "  ·  " + place.get("island").getAsString();
            }
            if (PlaceCatalogStore.hasCoordinates(place)) {
                label += "  ·  " + place.get("x").getAsString() + ", " +
                    place.get("y").getAsString() + ", " + place.get("z").getAsString();
            }
            ui.button(content, 2, i * 38, popupWidth - 42, 34,
                shorten(label, Math.max(18, popupWidth / 6)), () -> applyPlaceFromPopup(place));
        }
        if (matches.isEmpty()) {
            ui.text(card, 14, 58, popupWidth - 28, "No matching saved places.", GuideEditorUi.MUTED);
        }
        ui.button(card, 14, popupHeight - 42, popupWidth - 28, 30, "Manage place catalog",
            () -> Client.MINECRAFT.setScreenAndShow(new PlaceScreen(this, this)));
    }

    private void cyclePlaceIsland(List<String> islands) {
        int current = placeIslandFilter.isBlank() ? -1 : islands.indexOf(placeIslandFilter);
        placeIslandFilter = current + 1 >= islands.size() ? "" : islands.get(current + 1);
        showPopup("places");
    }

    private void buildSavedNotesPopup(UIBlock card, int popupWidth, int popupHeight) {
        final List<SavedNoteStore.SavedNote> notes;
        try {
            notes = savedNoteStore.list();
        } catch (IOException | RuntimeException exception) {
            ui.text(card, 14, 92, popupWidth - 28,
                "Could not load saved notes: " + exception.getMessage(), GuideEditorUi.DANGER);
            return;
        }
        String query = popupInputValue == null ? "" : popupInputValue.trim().toLowerCase(java.util.Locale.ROOT);
        List<SavedNoteStore.SavedNote> matches = notes.stream()
            .filter(note -> query.isEmpty() ||
                (note.name() + "\n" + note.text()).toLowerCase(java.util.Locale.ROOT).contains(query))
            .toList();
        if (!popupError.isBlank()) {
            ui.text(card, 14, 82, popupWidth - 28, popupError, GuideEditorUi.DANGER);
        }
        int listY = popupError.isBlank() ? 88 : 108;
        if (matches.isEmpty()) {
            ui.text(card, 14, listY, popupWidth - 28,
                notes.isEmpty() ? "No saved notes yet. Use Save this note to add one."
                    : "No matching saved notes.", GuideEditorUi.MUTED);
            return;
        }
        int listHeight = Math.max(50, popupHeight - listY - 12);
        ScrollComponent scroll = ui.scroll(card, 10, listY, popupWidth - 20, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(popupWidth - 34));
        int rowHeight = 42;
        content.setHeight(new PixelConstraint(matches.size() * rowHeight));
        scroll.addChild(content);
        int rowWidth = popupWidth - 46;
        int deleteWidth = 54;
        int renameWidth = 64;
        int gap = 4;
        int chooseWidth = Math.max(60, rowWidth - deleteWidth - renameWidth - 2 * gap);
        for (int i = 0; i < matches.size(); i++) {
            SavedNoteStore.SavedNote note = matches.get(i);
            String firstLine = note.text().lines().findFirst().orElse("");
            String label = firstLine.isBlank() ? note.name() : note.name() + " · " + firstLine;
            int rowY = i * rowHeight;
            ui.button(content, 2, rowY, chooseWidth, 36,
                shorten(label, Math.max(12, chooseWidth / 6)), () -> insertSavedNote(note));
            int renameX = 2 + chooseWidth + gap;
            ui.button(content, renameX, rowY, renameWidth, 36, "Rename",
                () -> beginRenameSavedNote(note));
            ui.button(content, renameX + renameWidth + gap, rowY, deleteWidth, 36, "Delete",
                () -> deleteSavedNote(note));
        }
    }

    private void openSavedNotes() {
        popupInputValue = "";
        showPopup("saved-notes");
        if (popupInput != null) ui.focusComponent(popupInput);
    }

    private void beginSaveCurrentNote() {
        if (noteInput == null || noteInput.getText().isBlank()) {
            setStatus("Enter note text before saving it.", true);
            return;
        }
        popupSavedNoteId = null;
        popupInputValue = "";
        showPopup("save-saved-note");
        if (popupInput != null) ui.focusComponent(popupInput);
    }

    private void saveCurrentNoteToStore() {
        try {
            if (noteInput == null) throw new IllegalStateException("Select a step with a Note field first.");
            savedNoteStore.save(popupInput == null ? "" : popupInput.getText(), noteInput.getText());
            popupSavedNoteId = null;
            popupInputValue = "";
            setStatus("Saved note added.", false);
            showPopup("saved-notes");
            if (popupInput != null) ui.focusComponent(popupInput);
        } catch (IOException | IllegalArgumentException | IllegalStateException exception) {
            popupError = exception.getMessage() == null ? "Could not save this note." : exception.getMessage();
            showPopup("save-saved-note");
        }
    }

    private void beginRenameSavedNote(SavedNoteStore.SavedNote note) {
        popupSavedNoteId = note.id();
        popupInputValue = note.name();
        showPopup("rename-saved-note");
        if (popupInput != null) ui.focusComponent(popupInput);
    }

    private void renameSavedNote() {
        try {
            if (popupSavedNoteId == null) throw new IllegalStateException("Select a saved note to rename.");
            savedNoteStore.rename(popupSavedNoteId, popupInput == null ? "" : popupInput.getText());
            popupSavedNoteId = null;
            popupError = "";
            setStatus("Saved note renamed.", false);
            showPopup("saved-notes");
            if (popupInput != null) ui.focusComponent(popupInput);
        } catch (IOException | IllegalArgumentException | IllegalStateException exception) {
            popupError = exception.getMessage() == null ? "Could not rename this note." : exception.getMessage();
            showPopup("rename-saved-note");
        }
    }

    private void deleteSavedNote(SavedNoteStore.SavedNote note) {
        try {
            savedNoteStore.delete(note.id());
            popupError = "";
            setStatus("Saved note deleted; steps using its text were not changed.", false);
            showPopup("saved-notes");
            if (popupInput != null) ui.focusComponent(popupInput);
        } catch (IOException | RuntimeException exception) {
            popupError = exception.getMessage() == null ? "Could not delete this note." : exception.getMessage();
            showPopup("saved-notes");
        }
    }

    private void insertSavedNote(SavedNoteStore.SavedNote note) {
        if (noteInput == null || !hasSelection()) {
            setStatus("Select a step before inserting a saved note.", true);
            return;
        }
        noteInput.setText(note.text());
        persistMetadataInput();
        setStatus("Inserted saved note: " + note.name(), false);
        showPopup("");
    }

    private void buildStepThemePopup(UIBlock card, int popupWidth) {
        if (project == null) {
            ui.text(card, 14, 54, popupWidth - 28, "Project theme is unavailable.", GuideEditorUi.DANGER);
            return;
        }
        JsonObject current = GuideProjectStore.globalTheme(project);
        String[][] fields = {
            {"title", "Title color"},
            {"item", "Item color"},
            {"count", "Count color"},
            {"skillLevel", "Skill level color"}
        };
        themeInputs.clear();
        int y = 52;
        for (String[] field : fields) {
            ui.text(card, 14, y, popupWidth - 28, field[1], GuideEditorUi.MUTED);
            UITextInput input = ui.textInput(card, 14, y + 18, popupWidth - 28, 28,
                "&5", themeInputValues.containsKey(field[0])
                    ? themeInputValues.get(field[0]) : current.get(field[0]).getAsString());
            themeInputs.put(field[0], input);
            y += 58;
        }
        ui.button(card, 14, y + 4, popupWidth - 28, 28, "Save global theme", this::saveStepTheme);
        ui.button(card, 14, y + 38, popupWidth - 28, 28, "Restore default colors", this::resetStepTheme);
        popupErrorLabel = ui.text(card, 14, y + 70, popupWidth - 28, popupError, GuideEditorUi.DANGER);
        UITextInput first = themeInputs.get("title");
        if (first != null) first.grabWindowFocus();
    }

    private void buildGroupContextPopup(UIBlock card, int popupWidth) {
        if (selectedGroupIds.isEmpty() || project == null) {
            ui.text(card, 14, 54, popupWidth - 28, "The selected Group is unavailable.", GuideEditorUi.DANGER);
            return;
        }
        String groupId = selectedGroupIds.iterator().next();
        JsonObject group = GuideProjectStore.stepGroupById(project, groupId);
        ui.text(card, 14, 48, popupWidth - 28, group.get("name").getAsString(), GuideEditorUi.MUTED);
        ui.button(card, 14, 78, popupWidth - 28, 30, "Rename Group", () -> {
            popupGroupId = groupId;
            showPopup("group-name");
            if (popupInput != null) ui.focusComponent(popupInput);
        });
        ui.button(card, 14, 114, popupWidth - 28, 30,
            group.has("collapsed") && group.get("collapsed").getAsBoolean()
                ? "Expand Group" : "Collapse Group",
            () -> {
                showPopup("");
                toggleGroupCollapsed(groupId);
            });
        ui.button(card, 14, 150, popupWidth - 28, 30, "Remove Group", () -> {
            showPopup("");
            removeStructuralGroup(groupId);
        });
    }

    private void buildFolderContextPopup(UIBlock card, int popupWidth) {
        if (project == null) return;
        String name = folderName(popupFolderId);
        ui.text(card, 14, 48, popupWidth - 28, name, GuideEditorUi.MUTED);
        ui.button(card, 14, 78, popupWidth - 28, 30, "New subfolder", () -> {
            popupFolderParentId = popupFolderId;
            popupFolderMovesSelection = false;
            showPopup("new-folder");
        });
        if (!popupFolderId.equals("root")) {
            ui.button(card, 14, 114, popupWidth - 28, 30, "Rename folder", () -> showPopup("folder-rename"));
            ui.button(card, 14, 150, popupWidth - 28, 30, "Remove folder", this::removeFolderFromPopup);
        }
    }

    private String folderName(String folderId) {
        if (project == null) return "";
        return GuideProjectStore.rows(project).stream()
            .filter(row -> row.type().equals("folder") && row.id().equals(folderId))
            .map(GuideProjectStore.Row::name).findFirst().orElse("");
    }

    private void createFolderFromPopup() {
        if (project == null) return;
        String name = popupInput == null ? "" : popupInput.getText().trim();
        if (name.isBlank()) {
            popupError = "Enter a folder name.";
            showPopup("new-folder");
            return;
        }
        try {
            if (popupFolderMovesSelection) {
                GuideProjectStore.createFolderWithSteps(project, draft, popupFolderParentId, name,
                    new ArrayList<>(selectedSteps));
            } else {
                draft.checkpoint();
                GuideProjectStore.createFolder(project, popupFolderParentId, name);
            }
            autosaveDraft();
            popupError = "";
            setTreeActionFeedback(popupFolderMovesSelection
                ? "Folder created with selected steps; playback order unchanged." : "Folder created.", false);
            setStatus(popupFolderMovesSelection ? "Folder created with selected steps." : "Folder created.", false);
            popupFolderMovesSelection = false;
            showPopup("");
        } catch (IllegalArgumentException exception) {
            popupError = exception.getMessage() == null ? "Could not create the folder." : exception.getMessage();
            showPopup("new-folder");
        }
    }

    private void renameFolderFromPopup() {
        if (project == null) return;
        String name = popupInput == null ? "" : popupInput.getText().trim();
        if (name.isBlank()) {
            popupError = "Enter a folder name.";
            showPopup("folder-rename");
            return;
        }
        try {
            draft.checkpoint();
            GuideProjectStore.renameFolder(project, popupFolderId, name);
            autosaveDraft();
            popupError = "";
            setStatus("Folder renamed.", false);
            showPopup("");
        } catch (IllegalArgumentException exception) {
            popupError = exception.getMessage() == null ? "Could not rename the folder." : exception.getMessage();
            showPopup("folder-rename");
        }
    }

    private void removeFolderFromPopup() {
        if (project == null) return;
        try {
            draft.checkpoint();
            GuideProjectStore.deleteFolder(project, popupFolderId);
            autosaveDraft();
            setStatus("Folder removed; its contents were kept.", false);
            showPopup("");
        } catch (IllegalArgumentException exception) {
            setStatus(exception.getMessage() == null ? "Could not remove the folder." : exception.getMessage(), true);
        }
    }

    private void saveStepTheme() {
        if (project == null) return;
        JsonObject theme = new JsonObject();
        for (String key : List.of("title", "item", "count", "skillLevel")) {
            UITextInput input = themeInputs.get(key);
            theme.addProperty(key, input == null ? "" : input.getText().trim());
        }
        try {
            GuideProjectStore.setGlobalTheme(project, draft, theme);
            autosaveDraft();
            setStatus("Global guide theme saved.", false);
            showPopup("");
        } catch (IllegalArgumentException exception) {
            popupError = exception.getMessage() == null
                ? "Use valid Minecraft color formatting codes." : exception.getMessage();
            showPopup("step-theme");
        }
    }

    private void resetStepTheme() {
        if (project == null) return;
        GuideProjectStore.setGlobalTheme(project, draft, GuideProjectStore.defaultStepTheme());
        autosaveDraft();
        setStatus("Default guide theme restored.", false);
        showPopup("");
    }

    private void applyPlaceFromPopup(JsonObject place) {
        if (!hasSelection()) {
            setStatus("Select a step before applying a saved place.", true);
            return;
        }
        if (applyPlace(place)) showPopup("");
    }

    private void buildLibraryPopup(UIBlock card, int popupWidth, int popupHeight, boolean newBingo) {
        List<Path> items;
        try {
            items = GuideLibraryStore.list();
        } catch (IOException exception) {
            ui.text(card, 14, 54, popupWidth - 28, "Could not load library: " + exception.getMessage(),
                GuideEditorUi.DANGER);
            return;
        }
        int listHeight = Math.max(50, popupHeight - 100);
        ScrollComponent scroll = ui.scroll(card, 10, 46, popupWidth - 20, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(popupWidth - 34));
        content.setHeight(new PixelConstraint(Math.max(1, items.size() * 42)));
        scroll.addChild(content);
        int row = 0;
        for (Path path : items) {
            try {
                JsonObject item = GuideLibraryStore.load(path);
                String name = item.get("name").getAsString();
                if (!searchQuery.isBlank() && !item.toString().toLowerCase(java.util.Locale.ROOT)
                    .contains(searchQuery.toLowerCase(java.util.Locale.ROOT))) continue;
                int y = row++ * 42;
                ui.button(content, 2, y, popupWidth - 42, 38, shorten(name, Math.max(18, popupWidth / 6)),
                    () -> selectLibraryItem(path, newBingo));
            } catch (IOException | RuntimeException exception) {
                setStatus("Could not read library item " + path.getFileName() + ": " +
                    (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
            }
        }
        if (row == 0) ui.text(card, 14, 58, popupWidth - 28, "No matching library folders.", GuideEditorUi.MUTED);
        ui.button(card, 14, popupHeight - 42, popupWidth - 28, 30, "Manage library",
            () -> Client.MINECRAFT.setScreenAndShow(new GuideLibraryScreen(this, this)));
    }

    private void selectLibraryItem(Path path, boolean newBingo) {
        try {
            JsonObject item = GuideLibraryStore.load(path);
            if (newBingo) createBingoFromLibrary(item);
            else insertLibraryItem(item);
        } catch (IOException | RuntimeException exception) {
            setStatus("Could not open library item: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
        }
    }

    private void createBingoFromLibrary(JsonObject item) {
        showPopup("");
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            try {
                GuideDraft created = GuideDraft.create(name);
                JsonObject createdProject = GuideProjectStore.create(created);
                created.attachProject(createdProject);
                GuideProjectStore.insertTemplate(createdProject, item.getAsJsonObject("root"), created, "root", 0);
                draft = created;
                project = createdProject;
                fileName = null;
                projectError = "";
                selectedSteps.clear();
                selectOnly(created.steps().isEmpty() ? -1 : 0);
                setSaveState("Unsaved");
                setStatus("New bingo created from a library folder copy.", false);
                rebuild();
                Client.MINECRAFT.setScreenAndShow(this);
            } catch (RuntimeException exception) {
                setStatus("Could not create a guide from this library folder: " +
                    (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
                Client.MINECRAFT.setScreenAndShow(this);
            }
        }, "New bingo"));
    }

    private void buildQuickActionPopup(UIBlock card, int popupWidth, int popupHeight) {
        List<Path> actions;
        try {
            actions = QuickActionStore.list();
        } catch (IOException exception) {
            ui.text(card, 14, 54, popupWidth - 28, "Could not load quick actions: " + exception.getMessage(),
                GuideEditorUi.DANGER);
            return;
        }
        int listHeight = Math.max(50, popupHeight - 100);
        ScrollComponent scroll = ui.scroll(card, 10, 46, popupWidth - 20, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(popupWidth - 34));
        content.setHeight(new PixelConstraint(Math.max(1, actions.size() * 38)));
        scroll.addChild(content);
        int row = 0;
        for (Path path : actions) {
            try {
                JsonObject action = QuickActionStore.load(path);
                if (!searchQuery.isBlank() && !action.toString().toLowerCase(java.util.Locale.ROOT)
                    .contains(searchQuery.toLowerCase(java.util.Locale.ROOT))) continue;
                int y = row++ * 38;
                ui.button(content, 2, y, popupWidth - 42, 34, action.get("name").getAsString(),
                    () -> insertQuickAction(path));
            } catch (IOException | RuntimeException exception) {
                setStatus("Could not read quick action " + path.getFileName() + ": " +
                    (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
            }
        }
        if (row == 0) ui.text(card, 14, 58, popupWidth - 28, "No matching quick actions.", GuideEditorUi.MUTED);
        ui.button(card, 14, popupHeight - 42, popupWidth - 28, 30, "Manage quick actions",
            () -> Client.MINECRAFT.setScreenAndShow(new QuickActionScreen(this)));
    }

    private void insertQuickAction(Path path) {
        try {
            JsonObject action = QuickActionStore.load(path);
            JsonArray steps = action.getAsJsonArray("steps");
            if (!QuickActionStore.placeholders(steps).isEmpty()) {
                showPopup("");
                setStatus("This action needs placeholder values. Open Quick Actions to review and insert it.", false);
                Client.MINECRAFT.setScreenAndShow(new QuickActionScreen(this));
                return;
            }
            insertSteps(steps);
        } catch (IOException | RuntimeException exception) {
            setStatus("Could not insert quick action: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
        }
    }

    private int widthForTree() {
        return Math.max(80, treePanelWidth - 28);
    }

    private int widthForDetails() {
        return Math.max(90, detailPanelWidth - 28);
    }

    private List<GuideProjectStore.Row> treeRows() {
        if (!searchQuery.isBlank()) {
            List<GuideProjectStore.Row> matches = new ArrayList<>();
            for (int index : visibleStepIndices) {
                matches.add(new GuideProjectStore.Row(draft.stepId(index), "step",
                    Integer.toString(index + 1), 0, "root", true, false));
            }
            return matches;
        }
        return project == null ? List.of() : GuideProjectStore.rows(project);
    }

    private void selectTreeStep(int index) {
        setTreeActionFeedback("", false);
        selectedGroupIds.clear();
        if (Client.MINECRAFT.hasShiftDown() && selectionAnchor >= 0) {
            int anchor = selectionAnchor;
            selectRange(Math.min(anchor, index), Math.max(anchor, index));
            selectionAnchor = anchor;
        } else if (Client.MINECRAFT.hasControlDown()) {
            if (!selectedSteps.add(index)) selectedSteps.remove(index);
            selectedStep = selectedSteps.contains(index) ? index :
                selectedSteps.stream().mapToInt(Integer::intValue).max().orElse(-1);
        } else {
            selectOnly(index);
        }
        refreshTree();
        refreshDetails();
    }

    private void selectTreeGroup(String groupId, boolean multiSelect) {
        selectedSteps.clear();
        selectedStep = -1;
        if (multiSelect) {
            if (!selectedGroupIds.add(groupId)) selectedGroupIds.remove(groupId);
        } else {
            selectedGroupIds.clear();
            selectedGroupIds.add(groupId);
        }
        refreshTree();
        refreshDetails();
    }

    private void toggleGroupCollapsed(String groupId) {
        if (project == null) return;
        try {
            GuideProjectStore.toggleStepGroupCollapsed(project, draft, groupId);
            autosaveDraft();
            refreshTree();
            refreshDetails();
        } catch (IllegalArgumentException exception) {
            setStatus(exception.getMessage() == null ? "Could not collapse the Group." : exception.getMessage(), true);
        }
    }

    private void toggleFolder(String folderId) {
        if (project == null) return;
        draft.checkpoint();
        GuideProjectStore.toggleFolder(project, folderId);
        autosaveDraft();
        refreshTree();
    }

    private void toggleStructuralGroup() {
        if (project == null) {
            setStatus("Groups need saved editor project metadata.", true);
            return;
        }
        if (!selectedGroupIds.isEmpty()) {
            if (selectedGroupIds.size() < 2) {
                setStatus("Ctrl-click at least two Group rows to nest them.", true);
                setTreeActionFeedback("Select at least two Groups to nest.", true);
                return;
            }
            try {
                String parentId = GuideProjectStore.createParentStepGroup(project, draft,
                    new ArrayList<>(selectedGroupIds), null);
                selectedGroupIds.clear();
                selectedGroupIds.add(parentId);
                popupGroupId = parentId;
                autosaveDraft();
                showPopup("group-name");
                setStatus("Groups nested. Their steps remain independent of Do Together.", false);
                setTreeActionFeedback("Groups nested; playback order is unchanged.", false);
            } catch (RuntimeException exception) {
                setStatus(exception.getMessage() == null ? "Could not nest the selected Groups." :
                    exception.getMessage(), true);
                setTreeActionFeedback(exception.getMessage() == null ? "Could not nest Groups." :
                    exception.getMessage(), true);
            }
            refreshTree();
            refreshDetails();
            return;
        }
        if (selectedSteps.isEmpty()) {
            setStatus("Select two or more steps to create a Group.", true);
            setTreeActionFeedback("Select neighboring steps to make a Group.", true);
            return;
        }
        try {
            Set<String> selectedGroups = new java.util.LinkedHashSet<>();
            for (int index : selectedSteps) {
                JsonObject group = GuideProjectStore.stepGroupForStep(project, draft.stepId(index));
                if (group != null) selectedGroups.add(group.get("groupId").getAsString());
            }
            if (!selectedGroups.isEmpty()) {
                for (String groupId : selectedGroups) {
                    GuideProjectStore.removeStepGroup(project, draft, groupId);
                }
                autosaveDraft();
                setStatus("Editor Group removed; Do Together timing is unchanged.", false);
                setTreeActionFeedback("Group removed; playback order is unchanged.", false);
            } else {
                String groupId = GuideProjectStore.createStepGroup(project, draft,
                    selectedSteps.stream().sorted().toList(), null);
                selectedSteps.clear();
                selectedStep = -1;
                selectedGroupIds.clear();
                selectedGroupIds.add(groupId);
                popupGroupId = groupId;
                autosaveDraft();
                showPopup("group-name");
                setStatus("Editor Group created. Its membership does not affect completion or playback.", false);
                setTreeActionFeedback("Group created; playback order is unchanged.", false);
            }
        } catch (RuntimeException exception) {
            setStatus(exception.getMessage() == null ? "Could not update the editor Group." : exception.getMessage(), true);
            setTreeActionFeedback(exception.getMessage() == null ? "Could not update Group." :
                exception.getMessage(), true);
        }
        refreshTree();
        refreshDetails();
    }

    private void contextDuplicate() {
        showPopup("");
        duplicateStep();
    }

    private void contextDelete() {
        showPopup("");
        removeStep();
    }

    private void contextGroup() {
        showPopup("");
        toggleStructuralGroup();
    }

    private void contextDoTogether() {
        showPopup("");
        toggleDoTogether();
    }

    private void removeStructuralGroup(String groupId) {
        try {
            GuideProjectStore.removeStepGroup(project, draft, groupId);
            selectedGroupIds.clear();
            autosaveDraft();
            setStatus("Editor Group removed; Do Together timing is unchanged.", false);
            refreshTree();
            refreshDetails();
        } catch (RuntimeException exception) {
            setStatus(exception.getMessage() == null ? "Could not remove the editor Group." : exception.getMessage(), true);
        }
    }

    private void saveGroupName() {
        try {
            String name = popupInput == null ? "" : popupInput.getText();
            GuideProjectStore.renameStepGroup(project, draft, popupGroupId, name);
            popupGroupId = "";
            autosaveDraft();
            showPopup("");
            setStatus("Editor Group renamed.", false);
            refreshTree();
            refreshDetails();
        } catch (RuntimeException exception) {
            setStatus(exception.getMessage() == null ? "Could not rename the editor Group." : exception.getMessage(), true);
        }
    }

    private String groupName(String groupId) {
        if (project == null || groupId.isBlank()) return "";
        for (com.google.gson.JsonElement element : project.getAsJsonArray("stepGroups")) {
            JsonObject group = element.getAsJsonObject();
            if (group.get("groupId").getAsString().equals(groupId)) return group.get("name").getAsString();
        }
        return "";
    }

    private void showPopup(String mode) {
        boolean samePopup = popupMode.equals(mode);
        if (samePopup) {
            if (popupInput != null) popupInputValue = popupInput.getText();
            if (popupCountInput != null) popupCountValue = popupCountInput.getText();
            for (Map.Entry<String, UITextInput> entry : themeInputs.entrySet()) {
                themeInputValues.put(entry.getKey(), entry.getValue().getText());
            }
        } else {
            popupError = "";
            popupInputValue = null;
            popupCountValue = null;
            themeInputValues.clear();
        }
        popupMode = mode;
        popupInput = null;
        popupCountInput = null;
        popupErrorLabel = null;
        themeInputs.clear();
        if (editorInitialized) {
            buildUi();
            if ((popupMode.equals("group-name") || popupMode.equals("saved-notes") ||
                popupMode.equals("save-saved-note") || popupMode.equals("rename-saved-note")) &&
                popupInput != null) ui.focusComponent(popupInput);
        }
    }

    private void onSearchChanged() {
        if (searchInput == null) return;
        String value = searchInput.getText();
        if (!value.equals(searchQuery)) {
            searchQuery = value;
            updateVisibleSteps();
            refreshTree();
        }
    }

    private void openQuickActions() {
        showPopup("quick-actions");
    }

    private void openFolders() {
        if (project == null) {
            setStatus("Folder metadata cannot be edited: " + projectError, true);
            return;
        }
        Client.MINECRAFT.setScreenAndShow(new GuideFolderScreen(this, this, project));
    }

    JsonObject project() {
        return project;
    }

    String exportJson() {
        return project == null ? draft.toJson() : GuideProjectStore.exportJson(project, draft);
    }

    GuideDraft draft() {
        return draft;
    }

    List<String> selectedStepIds() {
        return selectedSteps.stream().sorted().map(draft::stepId).toList();
    }

    int indexOfStepId(String id) {
        return draft.stepIds().indexOf(id);
    }

    JsonObject stepById(String id) {
        int index = indexOfStepId(id);
        return index < 0 ? null : draft.step(index);
    }

    void selectStepId(String id) {
        int index = indexOfStepId(id);
        if (index >= 0) selectOnly(index);
    }

    void projectChanged() {
        if (project == null) return;
        GuideProjectStore.reconcile(project, draft);
        autosaveDraft();
        setStatus(fileName == null
            ? "Folder changes are in this unsaved project; save the guide to persist them."
            : "Folder changes are staged; save the guide to persist project metadata.", false);
    }

    void refreshAfterFolderEdit() {
        selectOnly(draft.steps().isEmpty() ? -1 : Math.min(selectedStep, draft.steps().size() - 1));
        rebuild();
    }

    void waypointRemoved(String stepId, int index) {
        if (project == null) return;
        GuideProjectStore.removeWaypointReferences(project, stepId, index);
        projectChanged();
    }

    private void openPreview() {
        if (project == null && !projectError.isBlank()) {
            setStatus("Preview is blocked because editor project metadata could not be loaded: " + projectError, true);
            return;
        }
        Client.MINECRAFT.setScreenAndShow(new GuidePreviewScreen(this, draft, selectedStep));
    }

    private void validateGuide() {
        if (project == null && !projectError.isBlank()) {
            setStatus("Export is blocked because editor project metadata could not be loaded: " + projectError, true);
            return;
        }
        Client.MINECRAFT.setScreenAndShow(new GuideValidationScreen(this, draft));
    }

    void insertSteps(com.google.gson.JsonArray steps) {
        int insertionIndex = selectedStep < 0 ? draft.steps().size() : selectedStep + 1;
        draft.addSteps(steps, insertionIndex);
        if (!steps.isEmpty()) selectRange(insertionIndex, insertionIndex + steps.size() - 1);
        setStatus("Inserted " + steps.size() + " independent step(s). Existing guide steps were preserved.", false);
        rebuild();
        Client.MINECRAFT.setScreenAndShow(this);
    }

    void insertLibraryItem(JsonObject item) {
        if (project == null) {
            setStatus("Cannot insert library folders because project metadata is unavailable: " + projectError, true);
            return;
        }
        int insertionIndex = selectedStep < 0 ? draft.steps().size() : selectedStep + 1;
        int previousSize = draft.steps().size();
        try {
            GuideProjectStore.insertTemplate(project, item.getAsJsonObject("root"), draft, "root", insertionIndex);
            int inserted = draft.steps().size() - previousSize;
            if (inserted > 0) selectRange(insertionIndex, insertionIndex + inserted - 1);
            projectChanged();
            setStatus("Inserted library item as independent editable steps.", false);
            rebuild();
            Client.MINECRAFT.setScreenAndShow(this);
        } catch (RuntimeException exception) {
            setStatus(exception.getMessage() == null ? "Could not insert this library item." : exception.getMessage(), true);
        }
    }

    private void createGuide() {
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            draft = GuideDraft.create(name);
            fileName = null;
            project = GuideProjectStore.create(draft);
            draft.attachProject(project);
            projectError = "";
            selectOnly(-1);
            status = "New guide created. Add your first step.";
            errorStatus = false;
            Client.MINECRAFT.setScreenAndShow(this);
        }));
    }

    private void loadCurrentGuide() {
        String content = FileLib.read(GuideSaver.ACTIVE_SAVE_PATH, null);
        if (content == null) {
            setStatus("There is no saved active guide to edit.", true);
            return;
        }
        try {
            draft = GuideDraft.parse(content);
            draft.root().getAsJsonObject("data").addProperty("stepIndex", 0);
            fileName = null;
            project = GuideProjectStore.create(draft);
            draft.attachProject(project);
            projectError = "";
            selectOnly(draft.steps().size() > 0 ? 0 : -1);
            setStatus("Opened a separate draft. The active guide is unchanged.", false);
            rebuild();
        } catch (RuntimeException exception) {
            setStatus("The active guide could not be opened as an editor draft.", true);
        }
    }

    private void importClipboard() {
        try {
            draft = GuideDraft.parse(ClipboardUtils.getClipboard());
            draft.root().getAsJsonObject("data").addProperty("stepIndex", 0);
            fileName = null;
            project = GuideProjectStore.create(draft);
            draft.attachProject(project);
            projectError = "";
            selectOnly(draft.steps().size() > 0 ? 0 : -1);
            setStatus("Imported into a separate draft. The active guide is unchanged.", false);
            rebuild();
        } catch (RuntimeException exception) {
            setStatus("Clipboard does not contain a readable BingoHelper guide.", true);
        }
    }

    void addStep(GuideStepType type) {
        int newIndex = selectedStep < 0 ? draft.steps().size() : selectedStep + 1;
        draft.addStep(type.createStep(), newIndex);
        selectOnly(newIndex);
        setStatus(type.label + " step added.", false);
        rebuild();
        Client.MINECRAFT.setScreenAndShow(this);
    }

    private void beginGuiRecording() {
        io.github.lilfroggy.bingohelper.guide.editor.GuideGuiRecorder.arm(this);
        status = "GUI recording armed. Open a menu, hover a slot and press the Guide Editor Capture key.";
        errorStatus = false;
        io.github.lilfroggy.bingohelper.util.ChatLib.chat("§eGUI recording armed. Open the menu, hover a slot and press the configured Guide Editor Capture key. No click is intercepted.");
        Client.MINECRAFT.setScreenAndShow(null);
    }

    void receiveGuiCapture(GuideGuiCapture capture) {
        if (capture.title().isBlank()) {
            setStatus("No menu title was detected. Reopen a container and try recording again.", true);
        }
        Client.MINECRAFT.setScreenAndShow(new GuideGuiCaptureResultScreen(this, capture));
    }

    void addCapturedGuiStep(String type, GuideGuiCapture capture) {
        JsonObject step = new JsonObject();
        String runtimeType = type.equals("guiOpen") ? "guiItem" : type;
        step.addProperty("type", runtimeType);
        String title = capture.title().isBlank() ? "menu" : capture.title();
        String item = capture.itemName().isBlank() ? "item" : capture.itemName();
        step.addProperty("instruction", switch (type) {
            case "clickSlot" -> "Click " + item;
            case "guiOpen" -> "Open " + title;
            default -> "Find " + item + " in " + title;
        });
        step.addProperty("guiName", capture.title());
        if (!type.equals("guiOpen") && capture.slotIndex() != null) {
            step.addProperty("slotIndex", capture.slotIndex());
            if (!capture.skyblockId().isBlank()) step.addProperty("skyblockId", capture.skyblockId());
            if (!capture.itemName().isBlank() || !capture.lore().isEmpty()) {
                var has = new com.google.gson.JsonArray();
                if (!capture.itemName().isBlank()) has.add(capture.itemName());
                capture.lore().stream().filter(line -> !line.isBlank()).forEach(has::add);
                step.add("has", has);
            }
            step.addProperty("playerInv", capture.playerInventory());
        }
        int newIndex = selectedStep < 0 ? draft.steps().size() : selectedStep + 1;
        draft.addStep(step, newIndex);
        selectOnly(newIndex);
        status = "Recorded " + capture.title() + (capture.slotIndex() == null ? "" : " slot " + capture.slotIndex()) + ". Edit the generated step to refine it.";
        errorStatus = false;
        rebuild();
        Client.MINECRAFT.setScreenAndShow(this);
    }

    void continueGuiRecording() {
        beginGuiRecording();
    }

    private void editSelected() {
        if (!hasSelection()) return;
        JsonObject step = draft.step(selectedStep);
        boolean hasInstruction = step.has("instruction") && step.get("instruction").isJsonPrimitive() &&
            !step.get("instruction").getAsString().isBlank();
        if (project != null && hasInstruction &&
            !GuideProjectStore.stepMetadata(project, draft.stepId(selectedStep))
                .get("instructionOverride").getAsBoolean()) {
            GuideProjectStore.setInstructionOverride(project, draft, draft.stepId(selectedStep), true);
        } else {
            draft.checkpoint();
        }
        autosaveDraft();
        Client.MINECRAFT.setScreenAndShow(new GuideStepEditorScreen(this, draft, selectedStep));
    }

    private void editWaypoints() {
        if (!hasSelection()) {
            setStatus("Select a step before adding waypoints.", true);
            return;
        }
        draft.checkpoint();
        Client.MINECRAFT.setScreenAndShow(new GuideWaypointScreen(this, draft, selectedStep));
    }

    private void undo() {
        if (!draft.undo()) {
            setStatus("Nothing to undo.", false);
            return;
        }
        if (project != null) GuideProjectStore.reconcile(project, draft);
        selectOnly(Math.min(selectedStep, draft.steps().size() - 1));
        setStatus("Undid the last guide edit.", false);
        rebuild();
    }

    private void redo() {
        if (!draft.redo()) {
            setStatus("Nothing to redo.", false);
            return;
        }
        if (project != null) GuideProjectStore.reconcile(project, draft);
        selectOnly(Math.min(selectedStep, draft.steps().size() - 1));
        setStatus("Redid the guide edit.", false);
        rebuild();
    }

    private void duplicateStep() {
        if (!hasSelection()) return;
        List<String> sourceIds = selectedSteps.stream().sorted().map(draft::stepId).toList();
        JsonArray copies = copySelectedSteps();
        int newIndex = selectedStep + 1;
        draft.addSteps(copies, newIndex);
        if (project != null) {
            List<String> targetIds = draft.stepIds().subList(newIndex, newIndex + copies.size());
            GuideProjectStore.copyStepMetadata(project, sourceIds, targetIds);
        }
        selectRange(newIndex, newIndex + copies.size() - 1);
        setStatus(copies.size() == 1 ? "Step duplicated." : copies.size() + " selected steps duplicated.", false);
        rebuild();
    }

    private void removeStep() {
        if (!hasSelection()) return;
        int first = selectedSteps.stream().mapToInt(Integer::intValue).min().orElse(selectedStep);
        int count = selectedSteps.size();
        draft.removeSteps(new ArrayList<>(selectedSteps));
        selectOnly(draft.steps().isEmpty() ? -1 : Math.min(first, draft.steps().size() - 1));
        setStatus(count == 1 ? "Step removed." : count + " selected steps removed.", false);
        rebuild();
    }

    private void moveStep(int delta) {
        if (!hasSelection()) return;
        List<Integer> moved = draft.moveSteps(new ArrayList<>(selectedSteps), delta);
        selectRange(moved);
        rebuild();
    }

    private void toggleDoTogether() {
        boolean containsGroupedStep = project != null && selectedSteps.stream()
            .anyMatch(index -> GuideProjectStore.isDoTogetherMember(project, draft.stepId(index)));
        if (containsGroupedStep) {
            try {
                GuideProjectStore.clearDoTogetherContaining(project, draft, new ArrayList<>(selectedSteps));
                setStatus("Do Together cleared; other async requirements were preserved.", false);
                setTreeActionFeedback("Do Together removed; other async requirements kept.", false);
            } catch (IllegalArgumentException exception) {
                setStatus(exception.getMessage(), true);
                setTreeActionFeedback(exception.getMessage(), true);
            }
            refreshTree();
            refreshDetails();
            autosaveDraft();
            return;
        }

        if (selectedSteps.size() < 2) {
            setStatus("Select at least two consecutive steps for Do Together.", true);
            setTreeActionFeedback("Select 2+ neighboring steps for Do Together.", true);
            return;
        }
        try {
            int dueAt = draft.setDoTogether(new ArrayList<>(selectedSteps));
            setStatus("Created a Do Together set for " + selectedSteps.size() + " consecutive steps; due at step " +
                (dueAt + 1) + ".", false);
            setTreeActionFeedback("Do Together due at step " + (dueAt + 1) + ".", false);
        } catch (IllegalArgumentException exception) {
            setStatus(exception.getMessage(), true);
            setTreeActionFeedback(exception.getMessage(), true);
        }
        refreshTree();
        refreshDetails();
        autosaveDraft();
    }

    private boolean areSelectedStepsConsecutive() {
        List<Integer> indices = selectedSteps.stream().sorted().toList();
        for (int i = 1; i < indices.size(); i++) {
            if (indices.get(i) != indices.get(i - 1) + 1) return false;
        }
        return true;
    }

    private static JsonObject jsonObject(com.google.gson.JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static Integer integerProperty(JsonObject object, String key) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive() ||
            !object.getAsJsonPrimitive(key).isNumber()) return null;
        try {
            return object.get(key).getAsInt();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    JsonArray copySelectedSteps() {
        JsonArray copies = new JsonArray();
        selectedSteps.stream().sorted().forEach(index -> copies.add(draft.step(index).deepCopy()));
        return copies;
    }

    boolean applyPlace(JsonObject place) {
        if (!hasSelection()) return false;
        String navTarget = place.has("navTarget") && place.get("navTarget").isJsonPrimitive()
            ? place.get("navTarget").getAsString().trim() : "";
        String entityType = place.has("entityType") && place.get("entityType").isJsonPrimitive()
            ? place.get("entityType").getAsString().trim() : "";
        String skinId = place.has("skinId") && place.get("skinId").isJsonPrimitive()
            ? place.get("skinId").getAsString().trim() : "";
        boolean hasCoordinates = PlaceCatalogStore.hasCoordinates(place);
        if (navTarget.isBlank() && !hasCoordinates && entityType.isBlank() && skinId.isBlank()) return false;

        JsonObject step = draft.step(selectedStep);
        JsonObject waypoint = jsonObject(step.get("waypoint"));
        boolean listWaypoint = waypoint != null && waypoint.has("type") && waypoint.get("type").isJsonPrimitive()
            && waypoint.get("type").getAsString().equals("list");
        if (step.has("waypoint") && (waypoint == null ||
            !waypoint.has("list") || !waypoint.get("list").isJsonArray() ||
            (waypoint.has("type") && !listWaypoint))) return false;
        if (step.has("outlineEntities") && !step.get("outlineEntities").isJsonArray()) return false;

        draft.checkpoint();
        int waypointIndex = -1;
        int entityIndex = -1;
        if (!navTarget.isBlank()) step.addProperty("navTo", navTarget);
        if (hasCoordinates) {
            JsonArray list = waypoint == null ? new JsonArray() : waypoint.getAsJsonArray("list").deepCopy();
            JsonObject entry = new JsonObject();
            entry.addProperty("text", place.has("name") ? place.get("name").getAsString() : "Saved place");
            JsonArray position = new JsonArray();
            position.add(place.get("x").getAsDouble());
            position.add(place.get("y").getAsDouble());
            position.add(place.get("z").getAsDouble());
            entry.add("position", position);
            entry.addProperty("radius", 4);
            list.add(entry);
            waypointIndex = list.size() - 1;

            if (waypoint == null) waypoint = new JsonObject();
            waypoint.addProperty("type", "list");
            if (!waypoint.has("beam")) waypoint.addProperty("beam", true);
            waypoint.add("list", list);
            waypoint.addProperty("index", list.size() - 1);
            step.add("waypoint", waypoint);
        }
        if (!entityType.isBlank() || !skinId.isBlank()) {
            JsonArray outlines = step.has("outlineEntities")
                ? step.getAsJsonArray("outlineEntities") : new JsonArray();
            JsonObject predicate = new JsonObject();
            predicate.addProperty("line", "NEAREST");
            if (!entityType.isBlank()) predicate.addProperty("type", entityType);
            if (!skinId.isBlank()) predicate.addProperty("skin", skinId);
            if (hasCoordinates) {
                JsonArray position = new JsonArray();
                position.add(place.get("x").getAsDouble());
                position.add(place.get("y").getAsDouble());
                position.add(place.get("z").getAsDouble());
                predicate.add("position", position);
            }
            outlines.add(predicate);
            entityIndex = outlines.size() - 1;
            step.add("outlineEntities", outlines);
        }
        if (project != null && place.has("id") && place.get("id").isJsonPrimitive()) {
            GuideProjectStore.addPlaceReference(project, draft.stepId(selectedStep), place.get("id").getAsString(),
                !navTarget.isBlank(), waypointIndex, entityIndex);
            projectChanged();
        }
        setStatus(project == null
            ? "Resolved the place, but project metadata is unavailable so its reusable reference was not saved."
            : "Applied saved place to step " + (selectedStep + 1) + ".", project == null);
        rebuild();
        return true;
    }

    void refreshPlaceReferences(JsonArray places) {
        if (project == null || !project.has("placeRefs") || !project.get("placeRefs").isJsonObject()) return;
        Map<String, JsonObject> catalog = new HashMap<>();
        for (com.google.gson.JsonElement element : places) {
            if (element.isJsonObject() && element.getAsJsonObject().has("id")) {
                catalog.put(element.getAsJsonObject().get("id").getAsString(), element.getAsJsonObject());
            }
        }
        JsonObject references = project.getAsJsonObject("placeRefs");
        boolean hasChanges = false;
        for (var entry : references.entrySet()) {
            int index = indexOfStepId(entry.getKey());
            if (index < 0) continue;
            JsonObject step = draft.step(index);
            for (com.google.gson.JsonElement referenceElement : entry.getValue().getAsJsonArray()) {
                JsonObject reference = referenceElement.getAsJsonObject();
                JsonObject place = catalog.get(reference.get("placeId").getAsString());
                if (place != null && referenceNeedsUpdate(step, reference, place)) hasChanges = true;
            }
        }
        if (!hasChanges) return;
        draft.checkpoint();
        for (var entry : references.entrySet()) {
            int index = indexOfStepId(entry.getKey());
            if (index < 0) continue;
            JsonObject step = draft.step(index);
            for (com.google.gson.JsonElement referenceElement : entry.getValue().getAsJsonArray()) {
                JsonObject reference = referenceElement.getAsJsonObject();
                JsonObject place = catalog.get(reference.get("placeId").getAsString());
                if (place != null) applyPlaceReference(step, reference, place);
            }
        }
        projectChanged();
        if (editorInitialized) rebuild();
    }

    private static boolean referenceNeedsUpdate(JsonObject step, JsonObject reference, JsonObject place) {
        if (reference.get("navigation").getAsBoolean()) {
            boolean hasTarget = place.has("navTarget") && !place.get("navTarget").getAsString().isBlank();
            if (hasTarget != step.has("navTo")) return true;
            if (hasTarget && !step.get("navTo").equals(place.get("navTarget"))) return true;
        }
        int waypointIndex = reference.get("waypointIndex").getAsInt();
        if (PlaceCatalogStore.hasCoordinates(place)) {
            if (waypointIndex >= 0) {
                JsonObject waypoint = step.has("waypoint") && step.get("waypoint").isJsonObject()
                    ? step.getAsJsonObject("waypoint") : null;
                if (waypoint != null && waypoint.has("list") && waypoint.get("list").isJsonArray() &&
                    waypointIndex < waypoint.getAsJsonArray("list").size()) {
                    JsonObject point = waypoint.getAsJsonArray("list").get(waypointIndex).getAsJsonObject();
                    JsonArray position = position(place);
                    String name = place.has("name") ? place.get("name").getAsString() : "Saved place";
                    if (!point.has("position") || !point.get("position").equals(position) ||
                        !point.has("text") || !point.get("text").getAsString().equals(name)) return true;
                }
            }
            int entityIndex = reference.has("entityIndex") ? reference.get("entityIndex").getAsInt() : -1;
            if (entityIndex >= 0 && step.has("outlineEntities") && step.get("outlineEntities").isJsonArray() &&
                entityIndex < step.getAsJsonArray("outlineEntities").size()) {
                JsonObject predicate = step.getAsJsonArray("outlineEntities").get(entityIndex).getAsJsonObject();
                if (!predicate.has("position") || !predicate.get("position").equals(position(place))) return true;
                if (place.has("entityType") && !place.get("entityType").getAsString().isBlank()) {
                    if (!predicate.has("type") || !predicate.get("type").equals(place.get("entityType"))) return true;
                } else if (predicate.has("type")) return true;
                if (place.has("skinId") && !place.get("skinId").getAsString().isBlank()) {
                    if (!predicate.has("skin") || !predicate.get("skin").equals(place.get("skinId"))) return true;
                } else if (predicate.has("skin")) return true;
            }
        }
        return false;
    }

    private static void applyPlaceReference(JsonObject step, JsonObject reference, JsonObject place) {
        if (reference.get("navigation").getAsBoolean()) {
            if (place.has("navTarget") && !place.get("navTarget").getAsString().isBlank()) {
                step.addProperty("navTo", place.get("navTarget").getAsString());
            } else {
                step.remove("navTo");
            }
        }
        int waypointIndex = reference.get("waypointIndex").getAsInt();
        if (!PlaceCatalogStore.hasCoordinates(place)) return;
        if (waypointIndex >= 0) {
            JsonObject waypoint = step.getAsJsonObject("waypoint");
            JsonObject point = waypoint.getAsJsonArray("list").get(waypointIndex).getAsJsonObject();
            point.addProperty("text", place.has("name") ? place.get("name").getAsString() : "Saved place");
            point.add("position", position(place));
        }
        int entityIndex = reference.has("entityIndex") ? reference.get("entityIndex").getAsInt() : -1;
        if (entityIndex >= 0 && step.has("outlineEntities") && step.get("outlineEntities").isJsonArray() &&
            entityIndex < step.getAsJsonArray("outlineEntities").size()) {
            JsonObject predicate = step.getAsJsonArray("outlineEntities").get(entityIndex).getAsJsonObject();
            predicate.add("position", position(place));
            setOptionalString(predicate, "type", place, "entityType");
            setOptionalString(predicate, "skin", place, "skinId");
        }
    }

    private static JsonArray position(JsonObject place) {
        JsonArray position = new JsonArray();
        position.add(place.get("x").getAsDouble());
        position.add(place.get("y").getAsDouble());
        position.add(place.get("z").getAsDouble());
        return position;
    }

    private static void setOptionalString(JsonObject target, String property, JsonObject source, String sourceProperty) {
        if (source.has(sourceProperty) && !source.get(sourceProperty).getAsString().isBlank()) {
            target.add(property, source.get(sourceProperty).deepCopy());
        } else {
            target.remove(property);
        }
    }

    private void save() {
        try {
            if (fileName == null) {
                Path target = GuideDraftStore.resolve(safeBaseName(draft.name()));
                if (Files.exists(target)) {
                    setStatus("A draft with that filename already exists. Use Save As to choose another name.", true);
                    return;
                }
                fileName = target.getFileName().toString();
            }
            GuideDraftStore.save(fileName, draft);
            if (project != null) {
                try {
                    GuideProjectStore.save(fileName, project, draft);
                } catch (IOException | RuntimeException exception) {
                    setSaveState("Metadata error");
                    setStatus("Draft saved, but folder metadata could not be saved: " +
                        (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
                    return;
                }
            }
            setSaveState("Saved");
            List<String> errors = GuideDraftStore.validationErrors(exportJson());
            if (errors.isEmpty()) {
                setStatus(project == null
                    ? "Draft saved; folder metadata is unavailable: " + projectError
                    : "Project saved to config/bingohelper/guides/projects/" + fileName, project == null);
            } else {
                setStatus("Draft saved but not ready to export/apply: " + humanize(errors.get(0)), true);
            }
        } catch (IOException | IllegalArgumentException exception) {
            setSaveState("Save failed");
            setStatus(exception.getMessage() == null ? "Could not save this draft." : exception.getMessage(), true);
        }
    }

    private boolean autosaveDraft() {
        if (draft == null || !editorInitialized) return true;
        try {
            if (fileName == null) {
                String base = safeBaseName(draft.name()) + "-draft";
                String candidate = base + ".json";
                int suffix = 1;
                while (Files.exists(GuideDraftStore.resolve(candidate))) {
                    candidate = base + "-" + suffix++ + ".json";
                }
                fileName = candidate;
            }
            GuideDraftStore.save(fileName, draft);
            if (project != null) GuideProjectStore.save(fileName, project, draft);
            setSaveState("Saved");
            return true;
        } catch (IOException | RuntimeException exception) {
            setSaveState("Save failed");
            setStatus("Autosave failed: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
            return false;
        }
    }

    private boolean saveBeforeClosing() {
        persistMetadataInput();
        return autosaveDraft();
    }

    private void closeEditor() {
        if (draft != null && !saveBeforeClosing()) return;
        Client.MINECRAFT.setScreenAndShow(null);
    }

    private void setSaveState(String value) {
        saveState = value;
        if (saveStateLabel != null) {
            saveStateLabel.setText(value);
            saveStateLabel.setColor(value.equals("Saved") ? GuideEditorUi.GOOD : GuideEditorUi.WARNING);
        }
    }

    @Override
    public void onClose() {
        if (draft != null && !saveBeforeClosing()) {
            Client.MINECRAFT.setScreenAndShow(this);
        }
    }

    private void saveAs() {
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            String newName = stripJson(name);
            String newFile = safeBaseName(newName) + ".json";
            try {
                if (!newFile.equals(fileName) && Files.exists(GuideDraftStore.resolve(newFile))) {
                    setStatus("A draft with that filename already exists. Choose a different name.", true);
                    Client.MINECRAFT.setScreenAndShow(this);
                    return;
                }
            } catch (IllegalArgumentException exception) {
                setStatus(exception.getMessage(), true);
                Client.MINECRAFT.setScreenAndShow(this);
                return;
            }
            fileName = newFile;
            draft.setName(newName);
            save();
            rebuild();
            Client.MINECRAFT.setScreenAndShow(this);
        }, "Save As"));
    }

    private void duplicateGuide() {
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            try {
                GuideDraft duplicate = GuideDraft.parse(draft.toJson());
                duplicate.setName(name);
                String newFile = safeBaseName(name) + ".json";
                if (Files.exists(GuideDraftStore.resolve(newFile))) {
                    setStatus("A draft with that filename already exists. Choose a different name.", true);
                    Client.MINECRAFT.setScreenAndShow(this);
                    return;
                }
                JsonObject copiedProject = project == null
                    ? GuideProjectStore.create(duplicate)
                    : GuideProjectStore.copyForDraft(project, draft, duplicate);
                GuideDraftStore.save(newFile, duplicate);
                GuideProjectStore.save(newFile, copiedProject, duplicate);
                draft = duplicate;
                project = copiedProject;
                draft.attachProject(project);
                projectError = "";
                fileName = newFile;
                selectOnly(draft.steps().size() > 0 ? Math.min(selectedStep, draft.steps().size() - 1) : -1);
                setStatus("Guide duplicated to " + newFile + ".", false);
                rebuild();
                Client.MINECRAFT.setScreenAndShow(this);
            } catch (IOException | RuntimeException exception) {
                setStatus(exception.getMessage() == null ? "Could not duplicate this guide." : exception.getMessage(), true);
                Client.MINECRAFT.setScreenAndShow(this);
            }
        }, "Duplicate Guide"));
    }

    private void rename() {
        Client.MINECRAFT.setScreenAndShow(new GuideNameScreen(this, name -> {
            String previousFile = fileName;
            String newName = stripJson(name);
            String newFile = safeBaseName(newName) + ".json";
            try {
                Path target = GuideDraftStore.resolve(newFile);
                if (previousFile != null && !previousFile.equals(newFile) && Files.exists(target)) {
                    setStatus("A draft with that filename already exists. Use Save As to create a copy.", true);
                    Client.MINECRAFT.setScreenAndShow(this);
                    return;
                }
                draft.setName(newName);
                GuideDraftStore.save(newFile, draft);
                if (project != null) GuideProjectStore.save(newFile, project, draft);
                if (previousFile != null && !previousFile.equals(newFile)) {
                    fileName = newFile;
                    try {
                        GuideDraftStore.delete(previousFile);
                        if (project != null) GuideProjectStore.delete(previousFile);
                    } catch (IOException exception) {
                        setStatus("Draft renamed, but old files could not be removed: " + exception.getMessage(), true);
                        Client.MINECRAFT.setScreenAndShow(this);
                        return;
                    }
                }
                fileName = newFile;
                setStatus(project == null
                    ? "Draft renamed; folder metadata could not be moved: " + projectError
                    : "Draft renamed.", project == null);
                Client.MINECRAFT.setScreenAndShow(this);
            } catch (IOException | IllegalArgumentException exception) {
                setStatus(exception.getMessage() == null ? "Could not rename this draft." : exception.getMessage(), true);
                Client.MINECRAFT.setScreenAndShow(this);
            }
        }, "Rename Guide"));
    }

    private void exportGuide() {
        validateGuide();
    }

    private void confirmApply() {
        if (project == null && !projectError.isBlank()) {
            setStatus("Apply is blocked because editor project metadata could not be loaded: " + projectError, true);
            return;
        }
        String guide = exportJson();
        List<String> errors = GuideValidationScreen.blockingErrors(this, draft, guide);
        if (!errors.isEmpty()) {
            setStatus("Cannot apply: " + humanize(errors.get(0)), true);
            return;
        }
        confirmActiveGuideReplacement(guide, 0,
            "APPLY THIS GUIDE?",
            "This replaces the active guide and resets its progress and navigation.",
            "Your previous guide and step can be restored from Menu.",
            "Apply and replace active guide");
    }

    private void startFromSelectedStep() {
        if (!hasSelection()) {
            showStartFailure("Select a step first.");
            return;
        }
        if (project == null && !projectError.isBlank()) {
            showStartFailure("Editor project metadata could not be loaded: " + projectError);
            return;
        }
        try {
            GuideStartPlan plan = GuideStartPlan.create(project, draft, selectedStep);
            if (!plan.canStart()) {
                showStartFailure(plan.errors().get(0));
                return;
            }
            List<String> errors = GuideValidationScreen.blockingErrors(this, draft, plan.guideJson());
            if (!errors.isEmpty()) {
                showStartFailure(errors.get(0));
                return;
            }
            startStatus = "";
            int startIndex = plan.startIndex();
            confirmActiveGuideReplacement(plan.guideJson(), startIndex,
                "START GUIDE FROM HERE?",
                "This replaces the active guide and starts at step " + (startIndex + 1) + ".",
                "Your previous guide and step can be restored from Menu.",
                "Start guide here");
        } catch (RuntimeException exception) {
            showStartFailure(exception.getMessage() == null ? "The guide could not be prepared." :
                exception.getMessage());
        }
    }

    private void confirmActiveGuideReplacement(String guide, int startIndex, String title,
                                               String warning, String detail, String confirmLabel) {
        Client.MINECRAFT.setScreenAndShow(new GuideConfirmScreen(this, title, warning, detail, confirmLabel, () -> {
            try {
                GuideSaver.savePreviousGuide(Guide.raw, Guide.index());
                if (!GuideImporter.importGuideAtStep(guide, startIndex)) {
                    setStatus("The guide could not be loaded after validation.", true);
                    Client.MINECRAFT.setScreenAndShow(this);
                    return;
                }
                Client.MINECRAFT.setScreenAndShow(null);
            } catch (IOException | RuntimeException exception) {
                setStatus("Could not save the previous guide or start this guide: " +
                    (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
                Client.MINECRAFT.setScreenAndShow(this);
            }
        }));
    }

    private void showStartFailure(String reason) {
        startStatus = "Can't start: " + humanize(reason);
        setStatus(startStatus, true);
        rebuild();
    }

    private void restorePreviousGuide() {
        final String previousGuide;
        final GuideData previousData;
        try {
            previousGuide = GuideSaver.loadPreviousGuide();
            if (previousGuide == null) {
                setStatus("There is no previous guide to restore yet.", true);
                return;
            }
            List<String> errors = GuideDraftStore.validationErrors(previousGuide);
            if (!errors.isEmpty()) {
                setStatus("Cannot restore previous guide: " + humanize(errors.get(0)), true);
                return;
            }
            previousData = GuideParser.toGuideData(previousGuide);
            if (previousData == null) {
                setStatus("Cannot restore previous guide: it could not be parsed.", true);
                return;
            }
        } catch (IOException | RuntimeException exception) {
            setStatus("Could not read the previous guide: " +
                (exception.getMessage() == null ? "unknown error" : exception.getMessage()), true);
            return;
        }
        confirmActiveGuideReplacement(previousGuide, previousData.stepIndex(),
            "RESTORE PREVIOUS GUIDE?",
            "This replaces the active guide and restores its saved step.",
            "The current guide and step will become the previous guide.",
            "Restore previous guide");
    }

    private static String safeBaseName(String name) {
        String normalized = name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]+", "-");
        normalized = normalized.replaceAll("^[^a-z0-9]+|[^a-z0-9]+$", "");
        return normalized.isBlank() ? "untitled-guide" : normalized;
    }

    private static String stripJson(String name) {
        return name.endsWith(".json") ? name.substring(0, name.length() - 5) : name;
    }

    private static String humanize(String error) {
        String message = error.replace("$.", "").replace("instance.", "").replace("property", "field");
        return message.length() > 120 ? message.substring(0, 117) + "..." : message;
    }

    private boolean hasSelection() {
        return draft != null && selectedStep >= 0 && selectedStep < draft.steps().size();
    }

    private boolean hasSelectedGroups() {
        return project != null && !selectedGroupIds.isEmpty();
    }

    private void updateVisibleSteps() {
        if (draft == null) {
            visibleStepIndices = List.of();
            return;
        }
        String query = searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < draft.steps().size(); i++) {
            String searchable = draft.step(i).toString();
            if (project != null) {
                JsonObject metadata = GuideProjectStore.stepMetadata(project, draft.stepId(i));
                searchable += metadata.get("title").getAsString() + metadata.get("note").getAsString();
            }
            if (query.isEmpty() || searchable.toLowerCase(java.util.Locale.ROOT).contains(query)) {
                matches.add(i);
            }
        }
        visibleStepIndices = matches;
    }

    private void selectOnly(int index) {
        int next = index >= 0 && index < draft.steps().size() ? index : -1;
        if (next != selectedStep) metadataEditStepId = "";
        selectedGroupIds.clear();
        selectedSteps.clear();
        selectedStep = next;
        selectionAnchor = selectedStep;
        if (selectedStep >= 0) selectedSteps.add(selectedStep);
    }

    private void selectRange(int first, int last) {
        int previous = selectedStep;
        selectedGroupIds.clear();
        selectedSteps.clear();
        if (first > last) {
            selectedStep = -1;
            if (previous != selectedStep) metadataEditStepId = "";
            return;
        }
        for (int index = Math.max(0, first); index <= Math.min(last, draft.steps().size() - 1); index++) {
            selectedSteps.add(index);
        }
        selectedStep = selectedSteps.stream().mapToInt(Integer::intValue).max().orElse(-1);
        if (previous != selectedStep) metadataEditStepId = "";
        selectionAnchor = selectedStep;
    }

    private void selectRange(List<Integer> indices) {
        int previous = selectedStep;
        selectedGroupIds.clear();
        selectedSteps.clear();
        selectedSteps.addAll(indices);
        selectedStep = indices.isEmpty() ? -1 : indices.get(indices.size() - 1);
        if (previous != selectedStep) metadataEditStepId = "";
        selectionAnchor = selectedStep;
    }

    private void copyToClipboard() {
        if (!hasSelection()) return;
        ClipboardUtils.setClipboard(copySelectedSteps().toString());
        setStatus("Copied " + selectedSteps.size() + " step(s).", false);
    }

    private void pasteFromClipboard() {
        try {
            JsonArray pasted = JsonParser.parseString(ClipboardUtils.getClipboard()).getAsJsonArray();
            for (var step : pasted) if (!step.isJsonObject()) throw new IllegalArgumentException();
            int index = selectedStep < 0 ? draft.steps().size() : selectedStep + 1;
            draft.addSteps(pasted, index);
            if (!pasted.isEmpty()) selectRange(index, index + pasted.size() - 1);
            setStatus("Pasted " + pasted.size() + " independent step(s).", false);
            rebuild();
        } catch (RuntimeException exception) {
            setStatus("Clipboard does not contain copied BingoHelper steps.", true);
        }
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        boolean control = Client.MINECRAFT.hasControlDown();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            if (!popupMode.isEmpty()) showPopup("");
            else closeEditor();
            return;
        }
        if ((typedChar == '\n' || typedChar == '\r') && popupMode.equals("group-name")) {
            saveGroupName();
            return;
        }
        if ((typedChar == '\n' || typedChar == '\r') && popupMode.equals("step-theme")) {
            saveStepTheme();
            return;
        }
        if ((typedChar == '\n' || typedChar == '\r') && getWindow().getFocusedComponent() == popupInput) {
            if (popupMode.equals("save-saved-note")) {
                saveCurrentNoteToStore();
                return;
            }
            if (popupMode.equals("rename-saved-note")) {
                renameSavedNote();
                return;
            }
        }
        boolean addItemPopup = popupMode.equals("add-count-item") || popupMode.equals("add-list-item");
        if (addItemPopup && getWindow().getFocusedComponent() == popupInput) {
            if (keyCode == InputConstants.KEY_UP || keyCode == InputConstants.KEY_DOWN) {
                moveItemSearchSelection(keyCode == InputConstants.KEY_UP ? -1 : 1);
                return;
            }
            if (keyCode == InputConstants.KEY_RETURN || typedChar == '\n' || typedChar == '\r') {
                chooseCurrentPopupItem();
                return;
            }
        }
        if (popupMode.equals("add-count-item") &&
            getWindow().getFocusedComponent() == popupCountInput &&
            (keyCode == InputConstants.KEY_RETURN || typedChar == '\n' || typedChar == '\r')) {
            addItemFromPopup();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if (popupMode.equals("saved-notes") && getWindow().getFocusedComponent() == popupInput) {
            String oldQuery = popupInput == null ? null : popupInput.getText();
            super.onKeyPressed(keyCode, typedChar, modifiers);
            if (popupInput != null && !java.util.Objects.equals(oldQuery, popupInput.getText())) {
                popupInputValue = popupInput.getText();
                showPopup("saved-notes");
            }
            return;
        }
        if (addItemPopup && (getWindow().getFocusedComponent() == popupInput ||
            getWindow().getFocusedComponent() == popupCountInput)) {
            String oldPopupQuery = popupInput == null ? null : popupInput.getText();
            super.onKeyPressed(keyCode, typedChar, modifiers);
            if (popupInput != null && !java.util.Objects.equals(oldPopupQuery, popupInput.getText())) {
                onItemSearchChanged();
            }
            return;
        }
        if ((typedChar == '\n' || typedChar == '\r') && ui.activateFocused()) return;
        boolean metadataInputFocused = getWindow().getFocusedComponent() == titleInput ||
            getWindow().getFocusedComponent() == noteInput ||
            getWindow().getFocusedComponent() == criteriaInput ||
            getWindow().getFocusedComponent() == navToInput;
        if (metadataInputFocused && control && keyCode == InputConstants.KEY_S) {
            save();
            return;
        }
        boolean globalEditorShortcut = control && (keyCode == InputConstants.KEY_K ||
            keyCode == InputConstants.KEY_Z || keyCode == InputConstants.KEY_Y ||
            keyCode == InputConstants.KEY_D || keyCode == InputConstants.KEY_G);
        if (metadataInputFocused && !globalEditorShortcut) {
            String oldTitle = titleInput == null ? null : titleInput.getText();
            String oldNote = noteInput == null ? null : noteInput.getText();
            String oldCriteria = criteriaInput == null ? null : criteriaInput.getText();
            String oldNavTo = navToInput == null ? null : navToInput.getText();
            super.onKeyPressed(keyCode, typedChar, modifiers);
            if ((titleInput != null && !java.util.Objects.equals(oldTitle, titleInput.getText())) ||
                (noteInput != null && !java.util.Objects.equals(oldNote, noteInput.getText())) ||
                (criteriaInput != null && !java.util.Objects.equals(oldCriteria, criteriaInput.getText())) ||
                (navToInput != null && !java.util.Objects.equals(oldNavTo, navToInput.getText()))) {
                persistMetadataInput();
            }
            return;
        }
        if (control && Client.MINECRAFT.hasShiftDown() && keyCode == InputConstants.KEY_F) {
            openFolders();
            return;
        }
        if (control && Client.MINECRAFT.hasShiftDown() && keyCode == InputConstants.KEY_I) {
            openQuickActions();
            return;
        }
        if (control && (keyCode == InputConstants.KEY_F || keyCode == InputConstants.KEY_K)) {
            showPopup("search");
            if (searchInput != null) searchInput.grabWindowFocus();
            return;
        }
        if (control && keyCode == InputConstants.KEY_Z) {
            if (Client.MINECRAFT.hasShiftDown()) redo();
            else undo();
            return;
        }
        if (control && keyCode == InputConstants.KEY_Y) {
            redo();
            return;
        }
        if (control && keyCode == InputConstants.KEY_S) {
            save();
            return;
        }
        if (control && keyCode == InputConstants.KEY_D) {
            duplicateStep();
            return;
        }
        if (control && keyCode == InputConstants.KEY_C) {
            copyToClipboard();
            return;
        }
        if (control && keyCode == InputConstants.KEY_V) {
            pasteFromClipboard();
            return;
        }
        if (control && keyCode == InputConstants.KEY_A) {
            selectRange(0, draft.steps().size() - 1);
            rebuild();
            return;
        }
        if (control && keyCode == InputConstants.KEY_G) {
            toggleDoTogether();
            return;
        }
        if (Client.MINECRAFT.hasAltDown() && keyCode == InputConstants.KEY_UP) {
            moveStep(-1);
            return;
        }
        if (Client.MINECRAFT.hasAltDown() && keyCode == InputConstants.KEY_DOWN) {
            moveStep(1);
            return;
        }
        if (keyCode == InputConstants.KEY_DELETE) {
            removeStep();
            return;
        }
        String oldQuery = searchInput == null ? null : searchInput.getText();
        super.onKeyPressed(keyCode, typedChar, modifiers);
        if (searchInput != null && !java.util.Objects.equals(oldQuery, searchInput.getText())) onSearchChanged();
    }

    private void persistMetadataInput() {
        if (!hasSelection()) return;
        String stepId = draft.stepId(selectedStep);
        if (!stepId.equals(metadataEditStepId)) {
            draft.checkpoint();
            metadataEditStepId = stepId;
        }
        if (project != null && titleInput != null && noteInput != null) {
            GuideProjectStore.updateStepMetadata(project, stepId, titleInput.getText(), noteInput.getText());
        }
        if (criteriaInput != null) {
            draft.step(selectedStep).addProperty("criteria", criteriaInput.getText());
        }
        if (navToInput != null) {
            String navTo = navToInput.getText().trim();
            if (navTo.isEmpty()) draft.step(selectedStep).remove("navTo");
            else draft.step(selectedStep).addProperty("navTo", navTo);
        }
        updateVisibleSteps();
        refreshTree();
        refreshInstructionPreview();
        autosaveDraft();
    }

    private void setStatus(String text, boolean isError) {
        status = text;
        errorStatus = isError;
        if (statusLabel != null) {
            statusLabel.setText(text);
            statusLabel.setColor(isError ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        }
    }

    private void setTreeActionFeedback(String text, boolean isError) {
        treeActionMessage = text == null ? "" : text;
        treeActionError = isError;
        if (treeActionStatus != null) {
            treeActionStatus.setText(treeActionMessage.isBlank()
                ? draft.steps().size() + " steps"
                : shorten(treeActionMessage, Math.max(10, treePanelWidth / 6)));
            treeActionStatus.setColor(treeActionMessage.isBlank() ? GuideEditorUi.MUTED :
                treeActionError ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        }
    }

    void rebuild() {
        autosaveDraft();
        if (rebuildScheduled) return;
        rebuildScheduled = true;
        Scheduler.schedule(() -> {
            rebuildScheduled = false;
            buildUi();
        }, 10, TimeUnit.MILLISECONDS);
    }

    private static String shorten(String text, int limit) {
        String line = text.replace('\n', ' ');
        return line.length() <= limit ? line : line.substring(0, Math.max(0, limit - 1)) + "…";
    }

    private boolean isDueHere(int index) {
        if (project != null && GuideProjectStore.isDueHere(project, draft.stepId(index))) return true;
        for (int stepIndex = 0; stepIndex < draft.steps().size(); stepIndex++) {
            JsonObject async = jsonObject(draft.step(stepIndex).get("async"));
            if (async == null) continue;
            Integer effectiveAt;
            if (async.has("effectiveIn")) {
                Integer effectiveIn = integerProperty(async, "effectiveIn");
                if (effectiveIn == null) continue;
                effectiveAt = stepIndex + effectiveIn;
            } else if (async.has("effectiveAt")) effectiveAt = integerProperty(async, "effectiveAt");
            else continue;
            if (effectiveAt != null && effectiveAt == index) return true;
        }
        return false;
    }

    private static String labelForType(String type) {
        GuideStepType definition = GuideStepType.fromId(type);
        return definition == null ? type : definition.label;
    }
}
