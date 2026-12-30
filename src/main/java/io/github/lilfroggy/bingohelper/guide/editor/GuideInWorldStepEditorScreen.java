package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.UIComponent;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.MobCategory;

/** Compact in-world editor for one top-level step with multiple runtime-compatible objectives. */
final class GuideInWorldStepEditorScreen extends WindowScreen {
    private static final List<MobTypeSuggestion> MOB_TYPE_SUGGESTIONS =
        BuiltInRegistries.ENTITY_TYPE.stream()
            .filter(entityType -> entityType.getCategory() != MobCategory.MISC)
            .map(entityType -> new MobTypeSuggestion(
                entityType.getDescription().getString(),
                BuiltInRegistries.ENTITY_TYPE.getKey(entityType).toString()))
            .filter(suggestion -> !suggestion.name().isBlank())
            .distinct()
            .sorted(Comparator.comparing(MobTypeSuggestion::name, String.CASE_INSENSITIVE_ORDER))
            .toList();

    private record MobTypeSuggestion(String name, String id) {}

    private final GuideEditorScreen parentEditor;
    private final Screen parentScreen;
    private final GuideDraft draft;
    private final Runnable afterSave;
    private final boolean standalone;
    private final String stepId;
    private int stepIndex;
    private final JsonObject originalStep;
    private final List<GuideInWorldStepEditorModel.Objective> objectives = new ArrayList<>();
    private final List<GuideCaptureService.ComponentSuggestion> captures =
        new ArrayList<>(GuideCaptureService.suggestions());
    private final Set<Integer> selectedCaptures = new LinkedHashSet<>();
    private final Set<Integer> selectedPrerequisites = new LinkedHashSet<>();
    private String prerequisiteMode = "inline";
    private final GuideEditorUi ui;
    private String status = "";
    private String itemQuery = "";
    private String selectedType = "HAS";
    private String selectedItemId = "";
    private String titleValue;
    private String commandValue;
    private String navToValue;
    private String mobHighlightType = "";
    private boolean prerequisiteSheetOpen;
    private List<ItemCatalogStore.Item> itemCatalog = List.of();
    private boolean catalogLoading;
    private boolean screenActive;
    private UITextInput titleInput;
    private UITextInput commandInput;
    private UITextInput navToInput;
    private UITextInput mobHighlightInput;
    private UITextInput itemSearch;
    private UITextInput quantityInput;
    private UITextInput fieldInput;
    private UITextInput secondaryInput;
    private UIContainer itemResultList;
    private int itemResultListWidth;
    private UIContainer mobSuggestionList;
    private int mobSuggestionListWidth;
    private int mobSuggestionListX;
    private int mobSuggestionListY;
    private Integer liveChatObjectiveIndex;
    private String liveChatCriteria = "";
    private Integer editingObjectiveIndex;
    private String editingFieldValue = "";
    private String editingSecondaryValue = "";
    private String editingQuantityValue = "1";

    GuideInWorldStepEditorScreen(GuideEditorScreen parentEditor, GuideDraft draft, int stepIndex) {
        super(ElementaVersion.V10, true, false);
        this.parentEditor = parentEditor;
        this.parentScreen = parentEditor;
        this.draft = draft;
        this.afterSave = parentEditor::rebuild;
        this.standalone = false;
        if (stepIndex < 0 || stepIndex >= draft.steps().size()) {
            throw new IllegalArgumentException("Step index is out of range.");
        }
        this.stepIndex = stepIndex;
        this.stepId = stepIndex >= 0 && stepIndex < draft.steps().size()
            ? draft.stepId(stepIndex) : "";
        this.originalStep = draft.step(stepIndex);
        JsonObject project = parentEditor.project();
        String metadataTitle = project == null ? ""
            : GuideProjectStore.stepMetadata(project, this.stepId).get("title").getAsString();
        this.titleValue = GuideInWorldStepEditorModel.cleanTitle(originalStep, metadataTitle);
        this.commandValue = stringField(originalStep, "command");
        this.navToValue = stringField(originalStep, "navTo");
        this.mobHighlightType = GuideInWorldStepEditorModel.mobHighlightType(originalStep);
        this.selectedType = selectedTypeForStep(originalStep);
        this.objectives.addAll(GuideInWorldStepEditorModel.fromStep(originalStep));
        if (project != null) {
            prerequisiteMode = GuideProjectStore.prerequisiteMode(project, stepId);
            for (String prerequisiteId : GuideProjectStore.existingPrerequisiteStepIds(project, stepId)) {
                int prerequisiteIndex = draft.stepIds().indexOf(prerequisiteId);
                if (prerequisiteIndex >= 0 && prerequisiteIndex != stepIndex) {
                    selectedPrerequisites.add(prerequisiteIndex);
                }
            }
        }
        if (!"existingStepIds".equals(prerequisiteMode) &&
            originalStep.has("prerequisites") && originalStep.get("prerequisites").isJsonArray()) {
            for (int i = 0; i < draft.steps().size(); i++) {
                if (i == stepIndex) continue;
                if (originalStep.getAsJsonArray("prerequisites").toString()
                    .contains(draft.step(i).toString())) selectedPrerequisites.add(i);
            }
        }
        this.ui = new GuideEditorUi(getWindow());
    }

    GuideInWorldStepEditorScreen(Screen parentScreen, JsonObject step, Runnable afterSave) {
        super(ElementaVersion.V10, true, false);
        this.parentEditor = null;
        this.parentScreen = parentScreen;
        this.draft = null;
        this.afterSave = afterSave == null ? () -> {} : afterSave;
        this.standalone = true;
        this.stepIndex = -1;
        this.stepId = "";
        this.originalStep = step;
        this.titleValue = GuideInWorldStepEditorModel.cleanTitle(step, "");
        this.commandValue = stringField(step, "command");
        this.navToValue = stringField(step, "navTo");
        this.mobHighlightType = GuideInWorldStepEditorModel.mobHighlightType(step);
        this.selectedType = selectedTypeForStep(step);
        this.objectives.addAll(GuideInWorldStepEditorModel.fromStep(step));
        this.ui = new GuideEditorUi(getWindow());
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        screenActive = true;
        buildUi();
        refreshCatalog();
    }

    private void buildUi() {
        rememberHeaderFields();
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int margin = 10;
        int cardWidth = Math.min(width - 20, 820);
        int cardX = (width - cardWidth) / 2;
        int cardY = 6;
        int footerHeight = 34;
        int cardHeight = Math.max(180, height - 12);
        ui.panel(null, cardX, cardY, cardWidth, cardHeight, GuideEditorUi.SURFACE);
        ui.text(null, cardX + margin, cardY + 5, cardWidth - 20, "SMALL IN-WORLD STEP EDITOR",
            GuideEditorUi.TEXT);

        int titleY = cardY + 20;
        titleInput = ui.textInput(null, cardX + margin, titleY, cardWidth - 138, 24,
            "Step title", titleValue);
        if (!standalone) {
            ui.button(null, cardX + cardWidth - 118, titleY, 108, 22, "PREREQUISITES",
                () -> { prerequisiteSheetOpen = !prerequisiteSheetOpen; buildUi(); });
        }

        int fieldsY = titleY + 30;
        int fieldGap = 8;
        int fieldWidth = (cardWidth - margin * 2 - fieldGap * 2) / 3;
        int commandX = cardX + margin;
        int highlightX = commandX + fieldWidth + fieldGap;
        commandInput = ui.textInput(null, commandX, fieldsY, fieldWidth, 24,
            "Command to show", commandValue);
        mobHighlightInput = ui.textInput(null, highlightX, fieldsY, fieldWidth, 24,
            "Highlight mob type", mobHighlightType);
        navToInput = ui.textInput(null, highlightX + fieldWidth + fieldGap, fieldsY, fieldWidth, 24,
            "Navigate to", navToValue);
        mobSuggestionListX = highlightX;
        mobSuggestionListY = fieldsY + 26;
        mobSuggestionListWidth = fieldWidth;

        int contentY = fieldsY + 30;
        int contentBottom = cardY + cardHeight - footerHeight;
        int contentHeight = Math.max(60, contentBottom - contentY);
        int gap = 10;
        int leftWidth = Math.max(180, (cardWidth - margin * 2 - gap) * 38 / 100);
        int rightWidth = cardWidth - margin * 2 - leftWidth - gap;

        buildLeftColumn(cardX + margin, contentY, leftWidth, contentHeight);
        buildRightColumn(cardX + margin + leftWidth + gap, contentY, rightWidth, contentHeight);
        buildMobSuggestionList();

        ui.button(null, cardX + 10, cardY + cardHeight - 28, 88, 24, "Cancel", this::cancel);
        ui.button(null, cardX + cardWidth - 98, cardY + cardHeight - 28, 88, 24, "Save", this::save);
        if (!status.isBlank()) {
            ui.text(null, cardX + 106, cardY + cardHeight - 24,
                cardWidth - 212, status,
                status.startsWith("Saved") ? GuideEditorUi.GOOD : GuideEditorUi.DANGER);
        }
        if (prerequisiteSheetOpen) buildPrerequisiteSheet(cardX, cardY, cardWidth, cardHeight);
    }

    private void rememberHeaderFields() {
        if (titleInput != null) titleValue = titleInput.getText();
        if (commandInput != null) commandValue = commandInput.getText();
        if (navToInput != null) navToValue = navToInput.getText();
        if (mobHighlightInput != null) mobHighlightType = mobHighlightInput.getText().trim();
    }

    private static String stringField(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive()
            ? object.get(key).getAsString() : "";
    }

    private void buildLeftColumn(int x, int y, int width, int height) {
        ui.text(null, x, y, width, "CAPTURED INFORMATION", GuideEditorUi.MUTED);
        int captureHeight = Math.max(72, Math.min(150, height * 42 / 100));
        ScrollComponent scroll = ui.scroll(null, x, y + 18, width, captureHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(Math.max(1, width - 16)));
        content.setHeight(new PixelConstraint(Math.max(captureHeight, captures.size() * 50)));
        scroll.addChild(content);
        if (captures.isEmpty()) {
            ui.text(content, 4, 4, width - 24,
                "No captured information. World capture suggestions will appear here.", GuideEditorUi.MUTED);
        }
        for (int i = 0; i < captures.size(); i++) {
            int index = i;
            GuideCaptureService.ComponentSuggestion capture = captures.get(i);
            boolean selected = selectedCaptures.contains(index);
            ui.option(content, 2, i * 50, width - 20, 46,
                wrapText((selected ? "✓ " : "") + capture.label(), width - 38, 24),
                wrapText(String.join(" · ", capture.details()), width - 38, 36),
                selected ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
                () -> {
                    toggleCaptured(index);
                    buildUi();
                });
        }

        int objectiveY = y + 18 + captureHeight + 8;
        ui.text(null, x, objectiveY, width, "OBJECTIVES / RESULTS", GuideEditorUi.MUTED);
        int objectiveHeight = Math.max(40, y + height - objectiveY - 18);
        ScrollComponent objectiveScroll = ui.scroll(null, x, objectiveY + 18, width, objectiveHeight);
        UIContainer objectiveContent = new UIContainer();
        objectiveContent.setX(new PixelConstraint(0));
        objectiveContent.setY(new PixelConstraint(0));
        objectiveContent.setWidth(new PixelConstraint(Math.max(1, width - 16)));
        objectiveContent.setHeight(new PixelConstraint(Math.max(objectiveHeight, objectives.size() * 42)));
        objectiveScroll.addChild(objectiveContent);
        if (objectives.isEmpty()) {
            ui.text(objectiveContent, 4, 4, width - 24,
                "No objectives yet.", GuideEditorUi.MUTED);
        }
        for (int i = 0; i < objectives.size(); i++) {
            int index = i;
            GuideInWorldStepEditorModel.Objective objective = objectives.get(i);
            ui.option(objectiveContent, 2, i * 42, width - 20, 38,
                wrapText(objective.type() + (objective.itemId().isBlank() ? "" : " · " + objective.itemId()),
                    width - 38, 24),
                wrapText(objectiveSummary(objective), width - 38, 36),
                (liveChatObjectiveIndex != null && liveChatObjectiveIndex == index) ||
                    (editingObjectiveIndex != null && editingObjectiveIndex == index)
                    ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
                () -> beginEditingObjective(index));
        }
    }

    private void buildRightColumn(int x, int y, int width, int height) {
        int gridHeight = buildTypeGrid(x, y, width);
        int fieldsY = y + gridHeight + 8;
        buildFieldsColumn(x, fieldsY, width, Math.max(60, y + height - fieldsY));
    }

    private void buildMobSuggestionList() {
        mobSuggestionList = ui.container(null, mobSuggestionListX, mobSuggestionListY,
            mobSuggestionListWidth, 102);
        updateMobSuggestions();
    }

    private void updateMobSuggestions() {
        if (mobSuggestionList == null || mobHighlightInput == null) return;
        for (UIComponent child : new ArrayList<>(mobSuggestionList.getChildren())) {
            mobSuggestionList.removeChild(child);
        }
        String query = mobHighlightInput.getText().trim().toLowerCase(Locale.ROOT);
        if (query.isBlank()) return;
        List<MobTypeSuggestion> matches = MOB_TYPE_SUGGESTIONS.stream()
            .filter(suggestion -> suggestion.name().toLowerCase(Locale.ROOT).contains(query)
                || suggestion.id().toLowerCase(Locale.ROOT).contains(query))
            .sorted(Comparator
                .comparing((MobTypeSuggestion suggestion) ->
                    !suggestion.name().toLowerCase(Locale.ROOT).startsWith(query))
                .thenComparing(MobTypeSuggestion::name, String.CASE_INSENSITIVE_ORDER))
            .limit(3)
            .toList();
        for (int index = 0; index < matches.size(); index++) {
            MobTypeSuggestion suggestion = matches.get(index);
            ui.option(mobSuggestionList, 0, index * 34, mobSuggestionListWidth, 34,
                suggestion.name(), suggestion.id(), GuideEditorUi.BUTTON, () -> {
                    mobHighlightType = suggestion.name();
                    mobHighlightInput.setText(suggestion.name());
                    updateMobSuggestions();
                });
        }
    }

    private int buildTypeGrid(int x, int y, int width) {
        int columns = 4;
        int gap = 6;
        int columnWidth = (width - gap * (columns - 1)) / columns;
        int height = 34;
        int rows = 0;
        for (int i = 0; i < GuideInWorldStepEditorModel.OBJECTIVE_TYPES.size(); i++) {
            String type = GuideInWorldStepEditorModel.OBJECTIVE_TYPES.get(i);
            int column = i % columns;
            int row = i / columns;
            rows = Math.max(rows, row + 1);
            ui.option(null, x + column * (columnWidth + gap), y + row * height,
                columnWidth, height,
                wrapText(type, columnWidth - 18, 10),
                "",
                type.equals(selectedType) ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
                () -> selectObjectiveType(type));
        }
        return rows * height;
    }

    private void selectObjectiveType(String type) {
        try {
            GuideInWorldStepEditorModel.validateObjectiveType(
                objectives, editingObjectiveIndex, type);
            selectedType = type;
            editingFieldValue = "";
            editingSecondaryValue = "";
            editingQuantityValue = "1";
            itemQuery = "";
            selectedItemId = "";
            status = "";
        } catch (IllegalArgumentException exception) {
            status = exception.getMessage();
        }
        buildUi();
    }

    private void buildFieldsColumn(int x, int y, int width, int height) {
        boolean countType = isCountType(selectedType);
        boolean itemType = isItemType(selectedType);
        if (itemType) {
            buildItemFields(x, y, width, height, countType);
            return;
        }

        boolean quantityAtFooter = selectedType.equals("COLLECTION") || selectedType.equals("SKILL");
        int footerHeight = 34;
        int scrollHeight = Math.max(40, height - footerHeight);
        ScrollComponent scroll = ui.scroll(null, x, y, width, scrollHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(Math.max(1, width - 16)));
        content.setHeight(new PixelConstraint(Math.max(scrollHeight, 500)));
        scroll.addChild(content);
        int row = 0;
        if (selectedType.equals("COLLECTION") || selectedType.equals("SKILL")) {
            ui.text(content, 4, row * 44, width - 24,
                selectedType.equals("SKILL") ? "SKILL" : "COLLECTION", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
                selectedType.equals("SKILL") ? "Skill name" : "Collection name",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
        } else if (selectedType.equals("AREA")) {
            ui.text(content, 4, row * 44, width - 24, "AREA", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "Area name",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
            ui.text(content, 4, row * 44, width - 24, "WALK TO", GuideEditorUi.MUTED);
            secondaryInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "Navigation target",
                editingObjectiveIndex == null ? "" : editingSecondaryValue);
            row++;
        } else if (selectedType.equals("SUB-AREA")) {
            ui.text(content, 4, row * 44, width - 24, "SUB-AREA", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "Sub-area name",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
        } else if (selectedType.equals("WARP")) {
            ui.text(content, 4, row * 44, width - 24, "WARP COMMAND", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "/warp hub",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
            ui.text(content, 4, row * 44, width - 24, "CHAT MATCH (OPTIONAL)", GuideEditorUi.MUTED);
            secondaryInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "Warping...",
                editingObjectiveIndex == null ? "" : editingSecondaryValue);
            row++;
        } else if (selectedType.equals("MESSAGE")) {
            ui.text(content, 4, row * 44, width - 24, "MESSAGE MATCH", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
                "Chat text", editingObjectiveIndex == null ? liveChatCriteria : editingFieldValue);
            row++;
        } else if (selectedType.equals("TARGET")) {
            ui.text(content, 4, row * 44, width - 24, "ENTITY TYPE (OPTIONAL)", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
                "e.g. minecraft:villager", editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
            ui.text(content, 4, row * 44, width - 24, "POSITION (OPTIONAL)", GuideEditorUi.MUTED);
            secondaryInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
                "x y z", editingObjectiveIndex == null ? "" : editingSecondaryValue);
            row++;
        } else if (selectedType.equals("ENCHANT") || selectedType.equals("REFORGE")) {
            ui.text(content, 4, row * 44, width - 24,
                selectedType.equals("ENCHANT") ? "ENCHANTMENT / LEVEL" : "REFORGE", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
                selectedType.equals("ENCHANT") ? "Efficient V" : "Reforge name",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
        } else if (selectedType.equals("GUI ITEM")) {
            ui.text(content, 4, row * 44, width - 24, "MENU TITLE", GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "Menu title",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
            ui.text(content, 4, row * 44, width - 24, "SLOT (OPTIONAL)", GuideEditorUi.MUTED);
            secondaryInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26, "Slot index",
                editingObjectiveIndex == null ? "" : editingSecondaryValue);
            row++;
        }
        buildBottomObjectiveActions(x, y + scrollHeight, width, quantityAtFooter,
            quantityAtFooter ? "LVL" : "");
    }

    private void buildItemFields(int x, int y, int width, int height, boolean countType) {
        int footerHeight = 34;
        int scrollHeight = Math.max(40, height - footerHeight);
        ScrollComponent scroll = ui.scroll(null, x, y, width, scrollHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(Math.max(1, width - 16)));

        int row = 0;
        ui.text(content, 4, row * 44, width - 24, "ITEM NAME / ID", GuideEditorUi.MUTED);
        itemSearch = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
            catalogLoading ? "Loading item catalog…" : "Type item name or SkyBlock ID",
            itemQuery.isBlank() ? "" : itemQuery);
        row++;

        if (selectedType.equals("ENCHANT") || selectedType.equals("REFORGE")) {
            ui.text(content, 4, row * 44, width - 24,
                selectedType.equals("ENCHANT") ? "ENCHANTMENT / LEVEL" : "REFORGE NAME",
                GuideEditorUi.MUTED);
            fieldInput = ui.textInput(content, 4, row * 44 + 18, width - 24, 26,
                selectedType.equals("ENCHANT") ? "Sharpness V" : "Ancient",
                editingObjectiveIndex == null ? "" : editingFieldValue);
            row++;
        }

        ui.text(content, 4, row * 44, width - 24, "RESULT / OPTIONS", GuideEditorUi.MUTED);
        itemResultList = new UIContainer();
        itemResultList.setX(new PixelConstraint(4));
        itemResultList.setY(new PixelConstraint(row * 44 + 18));
        itemResultListWidth = Math.max(20, width - 24);
        itemResultList.setWidth(new PixelConstraint(itemResultListWidth));
        itemResultList.setHeight(new PixelConstraint(8 * 38));
        content.addChild(itemResultList);
        updateItemResults();
        row += 9;

        content.setHeight(new PixelConstraint(Math.max(scrollHeight, row * 44 + 44)));
        scroll.addChild(content);
        buildBottomObjectiveActions(x, y + scrollHeight, width, countType, "QTY");
    }

    private void buildBottomObjectiveActions(int x, int y, int width,
                                              boolean showQuantity, String quantityLabel) {
        if (showQuantity) {
            ui.text(null, x, y + 12, 34, quantityLabel, GuideEditorUi.MUTED);
            quantityInput = ui.textInput(null, x + 34, y, 52, 34, quantityLabel,
                editingObjectiveIndex == null ? "1" : editingQuantityValue);
            int removeWidth = editingObjectiveIndex == null ? 0 : 52;
            int buttonX = x + 92;
            int actionWidth = Math.max(60, width - 92 - removeWidth - (removeWidth == 0 ? 0 : 6));
            ui.button(null, buttonX, y, actionWidth, 34,
                editingObjectiveIndex == null ? "+ Add objective" : "Update objective", this::addObjective);
            if (removeWidth > 0) {
                ui.button(null, x + width - removeWidth, y, removeWidth, 34, "Remove",
                    () -> removeEditingObjective());
            }
        } else {
            if (editingObjectiveIndex == null) {
                ui.button(null, x, y, width, 34, "+ Add objective", this::addObjective);
            } else {
                ui.button(null, x, y, width - 58, 34, "Update objective", this::addObjective);
                ui.button(null, x + width - 52, y, 52, 34, "Remove", () -> removeEditingObjective());
            }
        }
    }

    private void toggleCaptured(int index) {
        if (index < 0 || index >= captures.size()) return;
        GuideCaptureService.ComponentSuggestion capture = captures.get(index);
        if (capture.type() == GuideCaptureService.Type.CHAT) {
            boolean wasSelected = selectedCaptures.contains(index);
            for (int i = 0; i < captures.size(); i++) {
                if (captures.get(i).type() == GuideCaptureService.Type.CHAT) {
                    selectedCaptures.remove(i);
                }
            }
            if (wasSelected) {
                removeLiveChatObjective();
                return;
            }
            if (objectives.stream().anyMatch(objective -> !"MESSAGE".equals(objective.type()))) {
                status = "All objectives in this step must use the same type. Remove the other objectives first.";
                buildUi();
                return;
            }
            selectedCaptures.add(index);
            upsertLiveChatObjective(capture.eventDetail());
        } else {
            if (selectedCaptures.contains(index)) selectedCaptures.remove(index);
            else selectedCaptures.add(index);
        }
    }

    private void upsertLiveChatObjective(String criteria) {
        String text = criteria == null ? "" : criteria.replace("\n", " ").trim();
        if (text.isBlank()) return;
        liveChatCriteria = text;
        selectedType = "MESSAGE";
        GuideInWorldStepEditorModel.Objective message =
            GuideInWorldStepEditorModel.Objective.text("MESSAGE", text);
        if (liveChatObjectiveIndex != null && liveChatObjectiveIndex >= 0
            && liveChatObjectiveIndex < objectives.size()) {
            GuideInWorldStepEditorModel.addOrReplaceObjective(
                objectives, liveChatObjectiveIndex, message);
        } else {
            int existingMessage = -1;
            for (int i = 0; i < objectives.size(); i++) {
                if ("MESSAGE".equals(objectives.get(i).type())) {
                    existingMessage = i;
                    break;
                }
            }
            if (existingMessage >= 0) {
                GuideInWorldStepEditorModel.addOrReplaceObjective(
                    objectives, existingMessage, message);
                liveChatObjectiveIndex = existingMessage;
            } else {
                GuideInWorldStepEditorModel.addOrReplaceObjective(objectives, null, message);
                liveChatObjectiveIndex = objectives.size() - 1;
            }
        }
    }

    private void removeLiveChatObjective() {
        if (liveChatObjectiveIndex != null
            && liveChatObjectiveIndex >= 0
            && liveChatObjectiveIndex < objectives.size()
            && "MESSAGE".equals(objectives.get(liveChatObjectiveIndex).type())) {
            objectives.remove(liveChatObjectiveIndex.intValue());
        }
        liveChatObjectiveIndex = null;
        liveChatCriteria = "";
    }

    private void beginEditingObjective(int index) {
        if (index < 0 || index >= objectives.size()) return;
        GuideInWorldStepEditorModel.Objective objective = objectives.get(index);
        editingObjectiveIndex = index;
        selectedType = objective.type();
        editingFieldValue = "";
        editingSecondaryValue = "";
        editingQuantityValue = String.valueOf(Math.max(1, objective.quantity()));
        itemQuery = "";
        selectedItemId = "";
        if (!objective.itemId().isBlank()) {
            itemQuery = objective.itemId();
            selectedItemId = objective.itemId();
        }
        if (!objective.text().isBlank()) editingFieldValue = objective.text();
        if (!objective.collection().isBlank()) editingFieldValue = objective.collection();
        if (!objective.area().isBlank()) editingFieldValue = objective.area();
        if (!objective.navTo().isBlank()) editingSecondaryValue = objective.navTo();
        if (!objective.menuTitle().isBlank()) editingFieldValue = objective.menuTitle();
        if (!objective.value().isBlank()) editingFieldValue = objective.value();
        if (objective.slotIndex() != null) editingSecondaryValue = String.valueOf(objective.slotIndex());
        if (!objective.targetType().isBlank()) editingFieldValue = objective.targetType();
        if (!objective.targetPosition().isBlank()) editingSecondaryValue = objective.targetPosition();
        if ("WARP".equals(objective.type())) {
            editingFieldValue = objective.navTo();
            editingSecondaryValue = objective.text();
        }
        buildUi();
    }

    private void removeEditingObjective() {
        if (editingObjectiveIndex == null) return;
        int index = editingObjectiveIndex;
        editingObjectiveIndex = null;
        editingFieldValue = "";
        editingSecondaryValue = "";
        editingQuantityValue = "1";
        removeObjective(index);
    }

    private void removeObjective(int index) {
        if (index >= 0 && index < objectives.size()) objectives.remove(index);
        if (liveChatObjectiveIndex != null) {
            if (liveChatObjectiveIndex == index) {
                liveChatObjectiveIndex = null;
                liveChatCriteria = "";
                if (selectedType.equals("MESSAGE")) selectedType = "HAS";
            } else if (liveChatObjectiveIndex > index) {
                liveChatObjectiveIndex--;
            }
        }
        buildUi();
    }

    private static boolean isValidPosition(String value) {
        String[] parts = value.trim().replace(",", " ").split("\\s+");
        if (parts.length < 3) return false;
        try {
            Double.parseDouble(parts[0]);
            Double.parseDouble(parts[1]);
            Double.parseDouble(parts[2]);
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private void addObjective() {
        try {
            GuideInWorldStepEditorModel.Objective objective = switch (selectedType) {
                case "HAS", "BUY", "SUPERCRAFT" -> GuideInWorldStepEditorModel.Objective.item(
                    selectedType, requiredItemId(), parseQuantity(quantityInput), "");
                case "SELL", "STORE", "RETRIEVE" -> GuideInWorldStepEditorModel.Objective.item(
                    selectedType, requiredItemId(), 1, "");
                case "ENCHANT", "REFORGE" -> GuideInWorldStepEditorModel.Objective.item(
                    selectedType, requiredItemId(), 1, requiredText(fieldInput, "Enter an enchantment or reforge."));
                case "COLLECTION", "SKILL" -> {
                    String name = requiredText(fieldInput, "Enter a collection or skill name.");
                    yield GuideInWorldStepEditorModel.Objective.collection(selectedType, name,
                        parseQuantity(quantityInput));
                }
                case "AREA" -> GuideInWorldStepEditorModel.Objective.area(
                    requiredText(fieldInput, "Enter an area name."),
                    secondaryInput == null ? "" : secondaryInput.getText().trim());
                case "SUB-AREA" -> GuideInWorldStepEditorModel.Objective.subArea(
                    requiredText(fieldInput, "Enter a sub-area name."));
                case "WARP" -> {
                    String warpCommand = requiredText(fieldInput, "Enter a warp command.");
                    if (!warpCommand.toLowerCase(java.util.Locale.ROOT).startsWith("/warp")) {
                        throw new IllegalArgumentException("Enter a warp command starting with /warp.");
                    }
                    String criteria = secondaryInput == null ? "" : secondaryInput.getText().trim();
                    if (criteria.isBlank()) criteria = "Warping...";
                    if (commandInput != null) commandInput.setText(warpCommand);
                    yield GuideInWorldStepEditorModel.Objective.warp(warpCommand, criteria);
                }
                case "MESSAGE" -> GuideInWorldStepEditorModel.Objective.text(
                    "MESSAGE", requiredText(fieldInput, "Enter a message match."));
                case "TARGET" -> {
                    String targetType = fieldInput == null ? "" : fieldInput.getText().trim();
                    String targetPosition = secondaryInput == null ? "" : secondaryInput.getText().trim();
                    if (targetType.isBlank() && targetPosition.isBlank()) {
                        throw new IllegalArgumentException("Enter an entity type or target position.");
                    }
                    if (!targetPosition.isBlank() && !isValidPosition(targetPosition)) {
                        throw new IllegalArgumentException("Enter a target position as x y z.");
                    }
                    yield GuideInWorldStepEditorModel.Objective.target(targetType, targetPosition);
                }
                case "GUI ITEM" -> {
                    String menu = requiredText(fieldInput, "Enter a menu title.");
                    Integer slot = null;
                    if (secondaryInput != null && !secondaryInput.getText().trim().isEmpty()) {
                        slot = Integer.parseInt(secondaryInput.getText().trim());
                    }
                    yield GuideInWorldStepEditorModel.Objective.gui(menu,
                        optionalItemId(), slot,
                        itemQuery.isBlank() ? "" : itemQuery);
                }
                default -> GuideInWorldStepEditorModel.Objective.text("MESSAGE", "");
            };
            if (editingObjectiveIndex != null) {
                GuideInWorldStepEditorModel.addOrReplaceObjective(
                    objectives, editingObjectiveIndex, objective);
                if (liveChatObjectiveIndex != null && liveChatObjectiveIndex.equals(editingObjectiveIndex)
                    && "MESSAGE".equals(objective.type())) {
                    liveChatCriteria = objective.text();
                }
            } else if (selectedType.equals("MESSAGE") && liveChatObjectiveIndex != null
                && liveChatObjectiveIndex >= 0
                && liveChatObjectiveIndex < objectives.size()) {
                GuideInWorldStepEditorModel.addOrReplaceObjective(
                    objectives, liveChatObjectiveIndex, objective);
                liveChatCriteria = objective.text();
            } else {
                GuideInWorldStepEditorModel.addOrReplaceObjective(objectives, null, objective);
            }
            editingObjectiveIndex = null;
            editingFieldValue = "";
            editingSecondaryValue = "";
            editingQuantityValue = "1";
            itemQuery = "";
            selectedItemId = "";
            status = "";
            buildUi();
        } catch (IllegalArgumentException exception) {
            status = exception.getMessage();
            buildUi();
        }
    }

    private String requiredItemId() {
        String id = itemSearch == null ? "" : itemSearch.getText().trim();
        if (!selectedItemId.isBlank()) {
            if (id.isBlank() || id.equals(itemQuery) ||
                id.equals(selectedItemId) || id.equalsIgnoreCase(catalogItemName(selectedItemId))) {
                id = selectedItemId;
            }
        }
        if (id.isBlank()) throw new IllegalArgumentException("Select or enter an exact item ID.");
        ItemCatalogStore.Item exact = catalogItemForInput(id);
        if (exact != null) id = exact.id();
        else id = normalizeManualItemId(id);
        if (id.isBlank()) throw new IllegalArgumentException("Select or enter an exact item ID.");
        return id;
    }

    private String optionalItemId() {
        if (itemSearch == null || itemSearch.getText().trim().isBlank()) return "";
        try {
            return requiredItemId();
        } catch (IllegalArgumentException exception) {
            return "";
        }
    }

    private static String normalizeManualItemId(String input) {
        if (input == null) return "";
        String text = input.trim();
        if (text.isBlank()) return "";
        return ItemCatalogStore.normalizeItemId(text);
    }

    private static String requiredText(UITextInput input, String message) {
        if (input == null || input.getText().trim().isBlank()) throw new IllegalArgumentException(message);
        return input.getText().trim();
    }

    private static int parseQuantity(UITextInput input) {
        if (input == null) return 1;
        try {
            int value = Integer.parseInt(input.getText().replace(",", "").trim());
            if (value < 1) throw new IllegalArgumentException("Quantity must be at least 1.");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Quantity must be a whole number.");
        }
    }

    private void updateItemResults() {
        if (itemResultList == null) return;
        for (UIComponent child : new ArrayList<>(itemResultList.getChildren())) {
            itemResultList.removeChild(child);
        }
        if (itemQuery.isBlank()) return;
        List<ItemCatalogStore.Item> matches = ItemCatalogStore.searchItems(itemCatalog, itemQuery)
            .stream().limit(8).toList();
        if (matches.isEmpty()) return;
        for (int index = 0; index < matches.size(); index++) {
            ItemCatalogStore.Item item = matches.get(index);
            ui.option(itemResultList, 0, index * 38, itemResultListWidth, 34,
                item.name(), item.id(), () -> {
                    selectedItemId = item.id();
                    itemQuery = item.name();
                    if (itemSearch != null) itemSearch.setText(item.name());
                    updateItemResults();
                });
        }
    }

    private ItemCatalogStore.Item catalogItemForInput(String input) {
        if (input == null || input.isBlank()) return null;
        String needle = input.trim();
        String needleId = normalizeManualItemId(needle);
        for (ItemCatalogStore.Item item : itemCatalog) {
            if (item.id().equalsIgnoreCase(needleId) ||
                item.id().equalsIgnoreCase(needle) ||
                item.name().equalsIgnoreCase(needle)) return item;
        }
        for (ItemCatalogStore.Item item : ItemCatalogStore.searchItems(itemCatalog, needle).stream().limit(1).toList()) {
            if (item.name().equalsIgnoreCase(needle) || item.id().equalsIgnoreCase(needle) ||
                normalizeManualItemId(item.id()).equalsIgnoreCase(needleId)) return item;
        }
        return null;
    }

    private String catalogItemName(String id) {
        for (ItemCatalogStore.Item item : itemCatalog) {
            if (item.id().equalsIgnoreCase(id)) return item.name();
        }
        return "";
    }

    private void refreshCatalog() {
        if (catalogLoading) return;
        catalogLoading = true;
        CompletableFuture.supplyAsync(() -> {
            try {
                try {
                    return ItemCatalogStore.search("");
                } catch (java.io.IOException exception) {
                    ItemCatalogStore.importLocalNeuRepository();
                    return ItemCatalogStore.search("");
                }
            } catch (RuntimeException | java.io.IOException exception) {
                return List.<ItemCatalogStore.Item>of();
            }
        }).whenComplete((catalog, error) -> Client.MINECRAFT.schedule(() -> {
            catalogLoading = false;
            if (screenActive) {
                itemCatalog = catalog;
                updateItemResults();
            }
        }));
    }

    private static boolean isCountType(String type) {
        return type.equals("HAS") || type.equals("BUY") || type.equals("SUPERCRAFT");
    }

    private static boolean isItemType(String type) {
        return type.equals("HAS") || type.equals("BUY") || type.equals("SUPERCRAFT") ||
            type.equals("SELL") || type.equals("STORE") || type.equals("RETRIEVE") ||
            type.equals("ENCHANT") || type.equals("REFORGE");
    }

    private static String selectedTypeForStep(JsonObject step) {
        if (step == null) return "HAS";
        String type = step.has("type") && step.get("type").isJsonPrimitive()
            ? step.get("type").getAsString() : "";
        if ("message".equals(type) && step.has("command") && step.get("command").isJsonPrimitive()) {
            String command = step.get("command").getAsString().trim().toLowerCase(java.util.Locale.ROOT);
            if (command.startsWith("/warp ")) return "WARP";
        }
        return GuideInWorldStepEditorModel.editorType(type);
    }

    private static String objectiveSummary(GuideInWorldStepEditorModel.Objective objective) {
        if (isCountType(objective.type()) && !objective.itemId().isBlank()) {
            return objective.itemId() + " · " + objective.quantity();
        }
        if (!objective.text().isBlank()) return objective.text();
        if (!objective.collection().isBlank()) return objective.collection() + " · " + objective.quantity();
        if (!objective.area().isBlank()) return objective.area();
        if (!objective.text().isBlank() && objective.type().equals("WARP")) {
            return objective.text() + " · " + objective.navTo();
        }
        if (!objective.menuTitle().isBlank()) return objective.menuTitle();
        if (!objective.value().isBlank()) return objective.value();
        if (!objective.targetType().isBlank() || !objective.targetPosition().isBlank()) {
            return (objective.targetType().isBlank() ? "" : objective.targetType()) +
                (objective.targetPosition().isBlank() ? "" : " · " + objective.targetPosition());
        }
        return objective.itemId();
    }

    private static String wrapText(String value, int maximumWidth, int fallbackCharacters) {
        if (value == null || value.isBlank()) return "";
        int characters = Math.max(8, Math.min(fallbackCharacters,
            maximumWidth / 6));
        String[] words = value.trim().split("\\s+");
        StringBuilder result = new StringBuilder();
        int lineLength = 0;
        for (String word : words) {
            if (lineLength > 0 && lineLength + 1 + word.length() > characters) {
                result.append('\n');
                lineLength = 0;
            } else if (lineLength > 0) {
                result.append(' ');
                lineLength++;
            }
            if (word.length() > characters) {
                int start = 0;
                if (lineLength > 0) {
                    result.append('\n');
                    lineLength = 0;
                }
                while (word.length() - start > characters) {
                    result.append(word, start, start + characters).append('\n');
                    start += characters;
                }
                result.append(word.substring(start));
                lineLength = word.length() - start;
            } else {
                result.append(word);
                lineLength += word.length();
            }
        }
        return result.toString();
    }

    private void buildPrerequisiteSheet(int cardX, int cardY, int cardWidth, int cardHeight) {
        int sheetWidth = Math.min(cardWidth - 40, 620);
        int sheetHeight = Math.min(cardHeight - 40, 390);
        int sheetX = (width - sheetWidth) / 2;
        int sheetY = (height - sheetHeight) / 2;
        ui.panel(null, sheetX, sheetY, sheetWidth, sheetHeight, GuideEditorUi.SURFACE);
        ui.text(null, sheetX + 12, sheetY + 10, sheetWidth - 24,
            "PREREQUISITES", GuideEditorUi.TEXT);
        ui.button(null, sheetX + sheetWidth - 62, sheetY + 8, 50, 24, "Close",
            () -> { prerequisiteSheetOpen = false; buildUi(); });

        int choiceY = sheetY + 38;
        int choiceWidth = (sheetWidth - 36) / 3;
        ui.option(null, sheetX + 12, choiceY, choiceWidth, 38,
            "A  INLINE",
            "Copies nested JSON prerequisite steps.",
            "inline".equals(prerequisiteMode) ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
            () -> { prerequisiteMode = "inline"; buildUi(); });
        ui.option(null, sheetX + 18 + choiceWidth, choiceY, choiceWidth, 38,
            "B  NESTED",
            "Opens the full nested-step screen.",
            "nested".equals(prerequisiteMode) ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
            () -> {
                prerequisiteMode = "nested";
                JsonObject project = parentEditor.project();
                if (project != null) {
                    GuideProjectStore.setPrerequisiteMetadata(project, stepId, "nested", List.of());
                }
                Client.MINECRAFT.setScreenAndShow(
                    new GuidePrerequisitesScreen(this, draft.step(stepIndex)));
            });
        ui.option(null, sheetX + 24 + choiceWidth * 2, choiceY, choiceWidth, 38,
            "C  EXISTING STEP IDs",
            "Links existing step IDs; does not duplicate JSON.",
            "existingStepIds".equals(prerequisiteMode) ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
            () -> { prerequisiteMode = "existingStepIds"; buildUi(); });

        ui.text(null, sheetX + 12, choiceY + 42, sheetWidth - 24,
            "Choose one mode:", GuideEditorUi.TEXT);
        ui.text(null, sheetX + 12, choiceY + 58, sheetWidth - 24,
            "INLINE = nested runtime JSON that must finish before the parent.",
            GuideEditorUi.MUTED);
        ui.text(null, sheetX + 12, choiceY + 72, sheetWidth - 24,
            "NESTED EDITOR = open the existing full prerequisite editor.",
            GuideEditorUi.MUTED);
        ui.text(null, sheetX + 12, choiceY + 86, sheetWidth - 24,
            "EXISTING STEP IDs = sidecar links; copy IDs, never duplicate step JSON.",
            GuideEditorUi.MUTED);
        int listY = choiceY + 106;
        int rowHeight = 38;
        int visibleHeight = sheetHeight - (listY - sheetY) - 48;
        int visibleRows = Math.max(1, visibleHeight / rowHeight);
        int end = Math.min(draft.steps().size(), visibleRows);
        int first = 0;
        if (draft.steps().size() > end) end = draft.steps().size();
        end = Math.min(draft.steps().size(), first + visibleRows);
        for (int i = first; i < end; i++) {
            if (i == stepIndex) continue;
            int index = i;
            JsonObject step = draft.step(index);
            boolean selected = selectedPrerequisites.contains(index);
            String type = step.has("type") ? step.get("type").getAsString() : "unknown";
            String title = step.has("instruction") ? step.get("instruction").getAsString() : "Untitled";
            title = GuideInWorldStepEditorModel.cleanTitle(step, "");
            ui.option(null, sheetX + 12, listY + (i - first) * rowHeight,
                sheetWidth - 24, rowHeight - 4,
                (selected ? "✓ " : "") + (index + 1) + ". " + title,
                type,
                selected ? GuideEditorUi.SELECTED : GuideEditorUi.BUTTON,
                () -> {
                    if (selectedPrerequisites.contains(index)) selectedPrerequisites.remove(index);
                    else selectedPrerequisites.add(index);
                    buildUi();
                });
        }
        ui.text(null, sheetX + 12, sheetY + sheetHeight - 38, sheetWidth - 24,
            selectedPrerequisites.isEmpty()
                ? ("existingStepIds".equals(prerequisiteMode)
                    ? "No existing step IDs linked."
                    : "No inline prerequisite steps selected.")
                : ("existingStepIds".equals(prerequisiteMode)
                    ? selectedPrerequisites.size() + " existing step ID link(s) selected."
                    : selectedPrerequisites.size() + " inline prerequisite(s) selected."),
            GuideEditorUi.MUTED);
    }

    private List<JsonObject> inlinePrerequisitesFromSelection() {
        List<JsonObject> prerequisites = new ArrayList<>();
        for (int index : selectedPrerequisites) {
            if (index < 0 || index >= draft.steps().size() || index == stepIndex) continue;
            JsonObject linked = draft.step(index).deepCopy();
            linked.remove("async");
            prerequisites.add(linked);
        }
        return prerequisites;
    }

    private void save() {
        String title = titleInput == null ? "" : titleInput.getText().trim();
        if (title.isBlank()) {
            status = "Enter a short step title.";
            buildUi();
            return;
        }
        if (objectives.isEmpty()) {
            status = "Add at least one objective.";
            buildUi();
            return;
        }
        if (selectedType.equals("MESSAGE") && liveChatObjectiveIndex != null
            && fieldInput != null
            && liveChatObjectiveIndex >= 0
            && liveChatObjectiveIndex < objectives.size()) {
            String criteria = fieldInput.getText().trim();
            if (!criteria.isBlank()) {
                objectives.set(liveChatObjectiveIndex,
                    GuideInWorldStepEditorModel.Objective.text("MESSAGE", criteria));
            }
        }
        try {
            List<JsonObject> preservedInlinePrerequisites = new ArrayList<>();
            if (originalStep.has("prerequisites") && originalStep.get("prerequisites").isJsonArray()) {
                for (var element : originalStep.getAsJsonArray("prerequisites")) {
                    if (element.isJsonObject()) {
                        preservedInlinePrerequisites.add(element.getAsJsonObject().deepCopy());
                    }
                }
            }
            JsonObject updated = GuideInWorldStepEditorModel.buildStep(originalStep, title,
                List.copyOf(objectives),
                standalone
                    ? List.copyOf(preservedInlinePrerequisites)
                    : ("inline".equals(prerequisiteMode)
                        ? inlinePrerequisitesFromSelection()
                        : List.copyOf(preservedInlinePrerequisites)),
                mobHighlightInput == null ? mobHighlightType : mobHighlightInput.getText().trim());
            for (int index : selectedCaptures) {
                if (index < 0 || index >= captures.size()) continue;
                GuideCaptureService.ComponentSuggestion capture = captures.get(index);
                switch (capture.type()) {
                    case CHAT -> {
                    }
                    case TARGET -> {
                        String[] parts = capture.eventDetail().split("\\|", 3);
                        String targetName = parts.length > 0 ? parts[0].trim() : "";
                        String targetType = parts.length > 1 ? parts[1].trim() : "";
                        String targetPosition = parts.length > 2 ? parts[2].trim() : "";
                        GuideInWorldStepEditorModel.applyTargetCapture(
                            updated, targetName, targetType, targetPosition);
                    }
                    case LOCATION -> {
                        String detail = capture.eventDetail();
                        String position = detail.startsWith("Position ")
                            ? detail.substring("Position ".length()) : detail;
                        GuideInWorldStepEditorModel.applyLocationCapture(updated, position);
                    }
                    case GUI, SLOT_CLICK -> {
                        GuideGuiCapture live = GuideGuiRecorder.snapshot();
                        boolean clickedSlot = capture.type() == GuideCaptureService.Type.SLOT_CLICK
                            || live.slotIndex() != null;
                        GuideInWorldStepEditorModel.applyGuiCapture(updated, live.title(),
                            live.slotIndex(), live.skyblockId(), live.itemName(), live.lore(),
                            live.playerInventory(), clickedSlot);
                    }
                }
            }
            GuideInWorldStepEditorModel.applyStepFields(updated,
                commandInput == null ? "" : commandInput.getText(),
                navToInput == null ? "" : navToInput.getText());
            if (standalone) {
                GuideInWorldStepEditorModel.replaceContents(originalStep, updated);
                afterSave.run();
                Client.MINECRAFT.setScreenAndShow(parentScreen);
                return;
            }
            JsonObject project = parentEditor.project();
            if (project != null) {
                String existingNote = GuideProjectStore.stepMetadata(project, draft.stepId(stepIndex)).get("note").getAsString();
                GuideProjectStore.updateStepMetadata(project, draft.stepId(stepIndex), title,
                    existingNote);
            }
            int resolvedIndex = stepId.isBlank() ? stepIndex : draft.stepIds().indexOf(stepId);
            if (resolvedIndex < 0 || resolvedIndex >= draft.steps().size()) {
                status = "This step is no longer available.";
                buildUi();
                return;
            }
            stepIndex = resolvedIndex;
            draft.checkpoint();
            GuideInWorldStepEditorModel.replaceContents(draft.step(stepIndex), updated);
            draft.discardLastCheckpointIfUnchanged();
            if (project != null) {
                String existingNote = GuideProjectStore.stepMetadata(project, draft.stepId(stepIndex)).get("note").getAsString();
                GuideProjectStore.updateStepMetadata(project, draft.stepId(stepIndex), title, existingNote);
                List<String> linkedIds = new ArrayList<>();
                if ("existingStepIds".equals(prerequisiteMode)) {
                    for (int index : selectedPrerequisites) {
                        if (index >= 0 && index < draft.steps().size() && index != stepIndex) {
                            linkedIds.add(draft.stepId(index));
                        }
                    }
                }
                GuideProjectStore.setPrerequisiteMetadata(project, draft.stepId(stepIndex),
                    prerequisiteMode, linkedIds);
                GuideProjectStore.reconcile(project, draft);
            }
            parentEditor.rebuild();
            parentEditor.saveDraftForEditor();
            int activeIndex = io.github.lilfroggy.bingohelper.guide.Guide.isValidIndex(
                io.github.lilfroggy.bingohelper.guide.Guide.index())
                ? io.github.lilfroggy.bingohelper.guide.Guide.index() : 0;
            GuideLiveUpdater.applyDraft(draft, project, activeIndex, activeIndex);
            parentEditor.rebuild();
            Client.MINECRAFT.setScreenAndShow(parentScreen);
        } catch (IllegalArgumentException exception) {
            status = exception.getMessage();
            buildUi();
        }
    }

    private GuideInWorldStepEditorModel.Objective capturedObjective(
        GuideCaptureService.ComponentSuggestion capture) {
        return switch (capture.type()) {
            case CHAT -> GuideInWorldStepEditorModel.Objective.text("MESSAGE", capture.eventDetail());
            case LOCATION -> {
                String detail = capture.eventDetail();
                String navTo = detail.startsWith("Position ") ? detail.substring("Position ".length()) : "";
                yield GuideInWorldStepEditorModel.Objective.location(navTo);
            }
            case TARGET -> {
                String[] parts = capture.eventDetail().split("\\|", 3);
                String targetType = parts.length > 1 ? parts[1].trim() : "";
                yield GuideInWorldStepEditorModel.Objective.target(targetType, "");
            }
            case GUI, SLOT_CLICK -> {
                GuideGuiCapture live = GuideGuiRecorder.snapshot();
                Integer slot = live.slotIndex();
                yield GuideInWorldStepEditorModel.Objective.gui(live.title(),
                    live.skyblockId(), slot, live.itemName());
            }
        };
    }

    private void cancel() {
        Client.MINECRAFT.setScreenAndShow(parentScreen);
    }

    @Override
    public void onClose() {
        screenActive = false;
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
            if (!ui.activateFocused()) save();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
        if (itemSearch != null && getWindow().getFocusedComponent() == itemSearch) {
            itemQuery = itemSearch.getText().trim();
            selectedItemId = "";
            updateItemResults();
        }
        if (mobHighlightInput != null && getWindow().getFocusedComponent() == mobHighlightInput) {
            mobHighlightType = mobHighlightInput.getText().trim();
            updateMobSuggestions();
        }
    }
}
