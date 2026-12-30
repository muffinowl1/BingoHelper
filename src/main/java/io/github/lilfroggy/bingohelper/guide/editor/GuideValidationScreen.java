package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.UIText;
import gg.essential.elementa.constraints.PixelConstraint;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.util.ClipboardUtils;
import java.io.IOException;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import com.mojang.blaze3d.platform.InputConstants;
import gg.essential.universal.UKeyboard;
import net.minecraft.client.gui.screens.Screen;

/** Presents export-blocking schema errors separately from advisory checks. */
final class GuideValidationScreen extends WindowScreen {
    private final Screen parent;
    private final GuideDraft draft;
    private final String guideJson;
    private final List<String> errors;
    private final List<String> warnings;
    private final List<String> information;
    private final List<ItemIssue> unknownItemIds;
    private String status = "";
    private final GuideEditorUi ui;
    private UIText statusLabel;
    private UIContainer listContent;
    private ScrollComponent listScroll;

    GuideValidationScreen(Screen parent, GuideDraft draft) {
        super(ElementaVersion.V10, true, false);
        this.ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.draft = draft;
        this.guideJson = parent instanceof GuideEditorScreen editor ? editor.exportJson() : draft.toJson();
        this.unknownItemIds = unknownItemIssues(parent, draft);
        this.errors = blockingErrors(guideJson, unknownItemIds);
        JsonArray exportedSteps = JsonParser.parseString(guideJson).getAsJsonObject()
            .getAsJsonObject("data").getAsJsonArray("steps");
        this.warnings = warnings(parent, draft, exportedSteps);
        this.information = information(parent);
    }

    private static List<String> blockingErrors(String guideJson, List<ItemIssue> unknownItems) {
        List<String> errors = new ArrayList<>(GuideDraftStore.validationErrors(guideJson));
        for (ItemIssue issue : unknownItems) {
            errors.add("Step " + (issue.index() + 1) + ": item ID '" + issue.itemId() +
                "' is not in the local item catalog; update the catalog or confirm this ID.");
        }
        return errors;
    }

    static List<String> blockingErrors(Screen parent, GuideDraft draft, String guideJson) {
        return blockingErrors(guideJson, unknownItemIssues(parent, draft));
    }

    private static List<ItemIssue> unknownItemIssues(Screen parent, GuideDraft draft) {
        if (!(parent instanceof GuideEditorScreen editor) || editor.project() == null ||
            !ItemCatalogStore.hasCachedCatalog()) return List.of();
        try {
            Set<String> known = new HashSet<>();
            for (ItemCatalogStore.Item item : ItemCatalogStore.search("")) known.add(item.id());
            List<ItemIssue> unknown = new ArrayList<>();
            for (int i = 0; i < draft.steps().size(); i++) {
                JsonObject step = draft.step(i);
                Set<String> stepIds = new HashSet<>();
                if (step.has("items")) {
                    if (step.get("items").isJsonObject()) {
                        step.getAsJsonObject("items").keySet().forEach(stepIds::add);
                    } else if (step.get("items").isJsonArray()) {
                        for (JsonElement item : step.getAsJsonArray("items")) {
                            if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
                                stepIds.add(item.getAsString());
                            }
                        }
                    }
                }
                if (step.has("skyblockId") && step.get("skyblockId").isJsonPrimitive()) {
                    stepIds.add(step.get("skyblockId").getAsString());
                }
                for (String id : stepIds) {
                    if (id.startsWith("${") || known.contains(id) ||
                        GuideProjectStore.isUnknownItemConfirmed(editor.project(), draft.stepId(i), id)) continue;
                    unknown.add(new ItemIssue(i, draft.stepId(i), id));
                }
            }
            return unknown;
        } catch (IOException | RuntimeException exception) {
            return List.of();
        }
    }

    private static List<String> information(Screen parent) {
        List<String> information = new ArrayList<>();
        if (!(parent instanceof GuideEditorScreen editor) || editor.project() == null) return information;
        try {
            Set<String> referenced = new HashSet<>();
            JsonObject references = editor.project().has("placeRefs") &&
                editor.project().get("placeRefs").isJsonObject()
                ? editor.project().getAsJsonObject("placeRefs") : new JsonObject();
            for (var referenceEntry : references.entrySet()) {
                JsonElement stepReferences = referenceEntry.getValue();
                if (!stepReferences.isJsonArray()) continue;
                for (JsonElement element : stepReferences.getAsJsonArray()) {
                    if (element.isJsonObject() && element.getAsJsonObject().has("placeId")) {
                        referenced.add(element.getAsJsonObject().get("placeId").getAsString());
                    }
                }
            }
            int unusedManualPlaces = 0;
            long newestImport = 0;
            for (JsonElement element : PlaceCatalogStore.load()) {
                if (!element.isJsonObject()) continue;
                JsonObject place = element.getAsJsonObject();
                if (place.has("source") && place.get("source").getAsString().equals("manual")) {
                    if (place.has("id") && !referenced.contains(place.get("id").getAsString())) unusedManualPlaces++;
                } else if (place.has("updatedAt") && place.get("updatedAt").isJsonPrimitive() &&
                    place.getAsJsonPrimitive("updatedAt").isNumber()) {
                    newestImport = Math.max(newestImport, place.get("updatedAt").getAsLong());
                }
            }
            if (unusedManualPlaces > 0) {
                information.add(unusedManualPlaces + " saved custom place(s) are not referenced by this guide.");
            }
            if (newestImport > 0) {
                long ageDays = Math.max(0, (System.currentTimeMillis() - newestImport) / 86_400_000L);
                information.add("Cached external place data was last updated " + ageDays + " day(s) ago.");
            }
        } catch (IOException | RuntimeException exception) {
            information.add("Saved place usage and import freshness could not be checked.");
        }
        return information;
    }

    private static List<String> warnings(Screen parent, GuideDraft draft, JsonArray exportedSteps) {
        List<String> warnings = new ArrayList<>();
        JsonArray steps = draft.steps();
        Set<String> seenSteps = new HashSet<>();
        Set<String> cachedTargets = new HashSet<>();
        boolean placeCacheAvailable = true;
        boolean itemCacheAvailable = false;
        boolean hasNavigation = false;
        boolean hasItems = false;
        for (JsonElement element : steps) {
            if (element.isJsonObject() && element.getAsJsonObject().has("navTo")) {
                hasNavigation = true;
            }
            if (element.isJsonObject() && (element.getAsJsonObject().has("items") ||
                element.getAsJsonObject().has("skyblockId"))) hasItems = true;
        }
        if (hasNavigation) {
            try {
                JsonArray places = PlaceCatalogStore.load();
                for (JsonElement place : places) {
                    if (!place.isJsonObject()) continue;
                    JsonObject record = place.getAsJsonObject();
                    if (record.has("name")) cachedTargets.add(record.get("name").getAsString().toLowerCase(Locale.ROOT));
                    if (record.has("navTarget")) cachedTargets.add(record.get("navTarget").getAsString().toLowerCase(Locale.ROOT));
                }
            } catch (IOException | RuntimeException exception) {
                placeCacheAvailable = false;
            }
        }
        if (hasItems && ItemCatalogStore.hasCachedCatalog()) {
            try {
                ItemCatalogStore.search("");
                itemCacheAvailable = true;
            } catch (IOException | RuntimeException exception) {
                itemCacheAvailable = false;
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            JsonObject step = steps.get(i).getAsJsonObject();
            JsonObject exported = exportedSteps.get(i).getAsJsonObject();
            String number = "Step " + (i + 1) + ": ";
            String snapshot = step.toString();
            if (!seenSteps.add(snapshot)) warnings.add(number + "duplicates an earlier step.");
            String instruction = exported.has("instruction") ? exported.get("instruction").getAsString() : "";
            if (instruction.toLowerCase(Locale.ROOT).contains("todo")) {
                warnings.add(number + "player-facing text still contains TODO.");
            }
            int itemCount = itemCount(step.get("items"));
            if (itemCount > 0) {
                boolean instructionOverride = false;
                if (parent instanceof GuideEditorScreen editor && editor.project() != null) {
                    instructionOverride = GuideProjectStore.stepMetadata(editor.project(), draft.stepId(i))
                        .get("instructionOverride").getAsBoolean();
                }
                if (!instructionOverride) {
                    int placeholders = GuideInstructionFormatter.countItemPlaceholders(instruction);
                    if (placeholders != itemCount) {
                        warnings.add(number + "item count and %n% placeholders differ (" + itemCount +
                            " items, " + placeholders + " placeholders).");
                    }
                }
            }
            if (step.has("navTo") && step.get("navTo").isJsonPrimitive()) {
                String target = step.get("navTo").getAsString().trim();
                if (target.isEmpty()) warnings.add(number + "navigation target is blank.");
                else if (placeCacheAvailable && !cachedTargets.contains(target.toLowerCase(Locale.ROOT))) {
                    warnings.add(number + "navigation target is not in the cached place catalog; verify the SkyHanni target.");
                }
            }
            if (step.has("skyblockId") && step.get("skyblockId").isJsonPrimitive()) {
                String id = step.get("skyblockId").getAsString();
                if (!looksLikeItemId(id)) warnings.add(number + "SkyBlock item ID format is unusual; verify it against a real item.");
                else if (!itemCacheAvailable) {
                    warnings.add(number + "SkyBlock item ID is not verified against a local item catalog.");
                }
            }
            if (step.has("items") && step.get("items").isJsonObject()) {
                for (var entry : step.getAsJsonObject("items").entrySet()) {
                    if (!looksLikeItemId(entry.getKey())) {
                        warnings.add(number + "item ID '" + entry.getKey() + "' has an unusual format; verify it against a real item.");
                    }
                }
                if (!itemCacheAvailable && !step.getAsJsonObject("items").isEmpty()) {
                    warnings.add(number + "item IDs are not verified against a local item catalog.");
                }
            }
            if (step.has("type") && step.get("type").isJsonPrimitive()) {
                String type = step.get("type").getAsString();
                if (type.equals("enchant")) warnings.add(number + "enchant requirements are lore-matching text, not verified enchantment names.");
                else if (type.equals("reforge")) warnings.add(number + "reforge names are matched against the item's exact modifier; values are not catalog-verified.");
            }
            warnCoordinates(step, number, warnings);
        }
        warnings.addAll(placeReferenceWarnings(parent, draft));
        if (hasNavigation && !placeCacheAvailable) {
            warnings.add("Saved place catalog could not be read; navigation targets were not checked.");
        }
        return warnings;
    }

    private static int itemCount(JsonElement items) {
        if (items == null) return 0;
        if (items.isJsonObject()) return items.getAsJsonObject().size();
        if (items.isJsonArray()) return items.getAsJsonArray().size();
        return 0;
    }

    private static List<String> placeReferenceWarnings(Screen parent, GuideDraft draft) {
        if (!(parent instanceof GuideEditorScreen editor) || editor.project() == null) return List.of();
        try {
            JsonArray places = PlaceCatalogStore.load();
            JsonObject references = editor.project().has("placeRefs") &&
                editor.project().get("placeRefs").isJsonObject()
                ? editor.project().getAsJsonObject("placeRefs") : new JsonObject();
            List<String> warnings = new ArrayList<>();
            for (var entry : references.entrySet()) {
                int stepIndex = draft.stepIds().indexOf(entry.getKey());
                if (stepIndex < 0 || !entry.getValue().isJsonArray()) continue;
                JsonObject step = draft.step(stepIndex);
                for (JsonElement referenceElement : entry.getValue().getAsJsonArray()) {
                    if (!referenceElement.isJsonObject()) continue;
                    JsonObject reference = referenceElement.getAsJsonObject();
                    String placeId = reference.get("placeId").getAsString();
                    JsonObject place = findPlace(places, placeId);
                    if (place == null || text(place, "source", "manual").equals("manual")) continue;
                    boolean matches = placeReferenceMatches(step, place, reference);
                    if (!matches) {
                        warnings.add("Step " + (stepIndex + 1) + ": saved location differs from imported place '" +
                            text(place, "name", placeId) + "'.");
                    }
                }
            }
            return warnings;
        } catch (IOException | RuntimeException exception) {
            return List.of("Imported place references could not be compared with the current catalog.");
        }
    }

    private static JsonObject findPlace(JsonArray places, String id) {
        for (JsonElement element : places) {
            if (element.isJsonObject() && element.getAsJsonObject().has("id") &&
                element.getAsJsonObject().get("id").getAsString().equals(id)) return element.getAsJsonObject();
        }
        return null;
    }

    private static boolean coordinatesMatch(JsonObject step, JsonObject place, int waypointIndex) {
        if (!PlaceCatalogStore.hasCoordinates(place) || !step.has("waypoint") ||
            !step.get("waypoint").isJsonObject()) return false;
        JsonObject waypoint = step.getAsJsonObject("waypoint");
        if (!waypoint.has("list") || !waypoint.get("list").isJsonArray() ||
            waypointIndex >= waypoint.getAsJsonArray("list").size()) return false;
        JsonObject target = waypoint.getAsJsonArray("list").get(waypointIndex).getAsJsonObject();
        if (!target.has("position") || !target.get("position").isJsonArray()) return false;
        JsonArray position = target.getAsJsonArray("position");
        if (position.size() != 3) return false;
        return Math.abs(position.get(0).getAsDouble() - place.get("x").getAsDouble()) < 0.01 &&
            Math.abs(position.get(1).getAsDouble() - place.get("y").getAsDouble()) < 0.01 &&
            Math.abs(position.get(2).getAsDouble() - place.get("z").getAsDouble()) < 0.01;
    }

    private static boolean placeReferenceMatches(JsonObject step, JsonObject place, JsonObject reference) {
        if (reference.has("navigation") && reference.get("navigation").getAsBoolean()) {
            String expected = text(place, "navTarget", text(place, "name", ""));
            if (!step.has("navTo") || !step.get("navTo").getAsString().equals(expected)) return false;
        }
        int waypointIndex = reference.has("waypointIndex") ? reference.get("waypointIndex").getAsInt() : -1;
        if (waypointIndex >= 0 && !coordinatesMatch(step, place, waypointIndex)) return false;
        int entityIndex = reference.has("entityIndex") ? reference.get("entityIndex").getAsInt() : -1;
        if (entityIndex >= 0) {
            if (!PlaceCatalogStore.hasCoordinates(place) || !step.has("outlineEntities") ||
                !step.get("outlineEntities").isJsonArray() ||
                entityIndex >= step.getAsJsonArray("outlineEntities").size()) return false;
            JsonObject entity = step.getAsJsonArray("outlineEntities").get(entityIndex).getAsJsonObject();
            if (!entity.has("position") || !entity.get("position").isJsonArray()) return false;
            JsonArray position = entity.getAsJsonArray("position");
            if (position.size() != 3 ||
                Math.abs(position.get(0).getAsDouble() - place.get("x").getAsDouble()) >= 0.01 ||
                Math.abs(position.get(1).getAsDouble() - place.get("y").getAsDouble()) >= 0.01 ||
                Math.abs(position.get(2).getAsDouble() - place.get("z").getAsDouble()) >= 0.01) return false;
        }
        return true;
    }

    private static String text(JsonObject object, String key, String fallback) {
        return object.has(key) && object.get(key).isJsonPrimitive()
            ? object.get(key).getAsString() : fallback;
    }

    private static boolean looksLikeItemId(String value) {
        return value.matches("[A-Z0-9_]+") || value.matches("\\$\\{[a-zA-Z0-9_.-]+}");
    }

    private static void warnCoordinates(JsonObject step, String prefix, List<String> warnings) {
        if (step.has("waypoint") && step.get("waypoint").isJsonObject()) {
            JsonObject waypoint = step.getAsJsonObject("waypoint");
            if (waypoint.has("list") && waypoint.get("list").isJsonArray()) {
                for (JsonElement element : waypoint.getAsJsonArray("list")) {
                    if (!element.isJsonObject()) continue;
                    JsonObject entry = element.getAsJsonObject();
                    if (entry.has("position") && entry.get("position").isJsonArray() &&
                        suspicious(entry.getAsJsonArray("position"))) {
                        warnings.add(prefix + "waypoint coordinates are outside common SkyBlock bounds.");
                        return;
                    }
                }
            }
        }
        for (String property : List.of("outlineEntities")) {
            if (!step.has(property) || !step.get(property).isJsonArray()) continue;
            for (JsonElement element : step.getAsJsonArray(property)) {
                if (element.isJsonObject() && element.getAsJsonObject().has("position") &&
                    element.getAsJsonObject().get("position").isJsonArray() &&
                    suspicious(element.getAsJsonObject().getAsJsonArray("position"))) {
                    warnings.add(prefix + "entity position is outside common SkyBlock bounds.");
                    return;
                }
            }
        }
    }

    private static boolean suspicious(JsonArray position) {
        if (position.size() != 3) return true;
        try {
            double x = position.get(0).getAsDouble();
            double y = position.get(1).getAsDouble();
            double z = position.get(2).getAsDouble();
            return !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) ||
                Math.abs(x) > 30000 || Math.abs(z) > 30000 || y < -64 || y > 512;
        } catch (RuntimeException exception) {
            return true;
        }
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 12, width - 28, "VALIDATE & EXPORT", GuideEditorUi.TEXT);
        ui.text(null, 14, 32, width - 28,
            "Blocking errors must be resolved; warnings are advisory.", GuideEditorUi.MUTED);
        ui.text(null, 14, 48, width - 28,
            "Click an ERROR row to copy it.", GuideEditorUi.MUTED);
        if (width >= 320) {
            ui.button(null, width - 132, 8, 120, 24, "Diagnostics", this::copyDiagnostics);
        }
        boolean compact = width < 400;
        int bottom = height - (compact ? 74 : 42);
        listScroll = ui.scroll(null, 12, 58, width - 24,
            Math.max(50, bottom - (compact ? 92 : 68)));
        listContent = new UIContainer();
        listContent.setX(new PixelConstraint(0));
        listContent.setY(new PixelConstraint(0));
        listContent.setWidth(new PixelConstraint(Math.max(1, width - 42)));
        List<String> rows = new ArrayList<>();
        List<Color> colors = new ArrayList<>();
        errors.forEach(message -> { rows.add("ERROR  ·  " + message); colors.add(GuideEditorUi.DANGER); });
        warnings.forEach(message -> { rows.add("WARNING  ·  " + message); colors.add(GuideEditorUi.WARNING); });
        information.forEach(message -> { rows.add("INFO  ·  " + message); colors.add(GuideEditorUi.ACCENT); });
        if (rows.isEmpty()) {
            rows.add("No blocking errors, advisory warnings, or additional information.");
            colors.add(GuideEditorUi.GOOD);
        }
        int rowY = 8;
        for (int i = 0; i < rows.size(); i++) {
            String rowText = rows.get(i);
            for (String line : wrap(rows.get(i), Math.max(16, (width - 72) / 7))) {
                UIText lineText = ui.text(listContent, 8, rowY, width - 58, line, colors.get(i));
                if (rowText.startsWith("ERROR  ·  ")) {
                    lineText.onMouseClickConsumer(event ->
                        copyValidationText(rowText, "Error copied to clipboard."));
                }
                rowY += 20;
            }
            rowY += 4;
        }
        listContent.setHeight(new PixelConstraint(rowY));
        listScroll.addChild(listContent);
        if (compact) {
            ui.button(null, 12, bottom - 32, Math.min(132, width - 24), 26,
                "Export valid guide", this::export);
            if (width < 320) {
                int diagnosticsWidth = Math.min(132, width - 24);
                ui.button(null, width - diagnosticsWidth - 12, bottom - 32,
                    diagnosticsWidth, 26, "Diagnostics", this::copyDiagnostics);
            }
            if (!unknownItemIds.isEmpty()) {
                ui.button(null, 12, bottom, Math.min(144, width - 108), 26,
                    "Confirm unknown IDs", this::confirmUnknownItems);
            }
            ui.button(null, width - 84, bottom, 72, 26, "Done",
                () -> Client.MINECRAFT.setScreenAndShow(parent));
        } else {
            ui.button(null, 12, bottom, 132, 28, "Export valid guide", this::export);
            if (!unknownItemIds.isEmpty()) {
                ui.button(null, 152, bottom, 144, 28, "Confirm unknown IDs", this::confirmUnknownItems);
            }
            ui.button(null, width - 84, bottom, 72, 28, "Done",
                () -> Client.MINECRAFT.setScreenAndShow(parent));
        }
        statusLabel = ui.text(null, 12, height - 20, width - 24, status,
            status.isBlank() ? GuideEditorUi.GOOD : GuideEditorUi.WARNING);
    }

    private void confirmUnknownItems() {
        if (!(parent instanceof GuideEditorScreen editor) || editor.project() == null) return;
        Map<String, List<String>> byStep = new java.util.LinkedHashMap<>();
        for (ItemIssue issue : unknownItemIds) {
            byStep.computeIfAbsent(issue.stepId(), ignored -> new ArrayList<>()).add(issue.itemId());
        }
        for (var entry : byStep.entrySet()) {
            GuideProjectStore.confirmUnknownItemIds(editor.project(), draft, entry.getKey(), entry.getValue());
        }
        editor.projectChanged();
        Client.MINECRAFT.setScreenAndShow(new GuideValidationScreen(parent, draft));
    }

    private void copyValidationText(String rowText, String successMessage) {
        String text = rowText.startsWith("ERROR  ·  ")
            ? rowText.substring("ERROR  ·  ".length())
            : rowText;
        ClipboardUtils.setClipboard(text);
        status = successMessage;
        updateStatus();
    }

    private void copyDiagnostics() {
        io.github.lilfroggy.bingohelper.util.DiagnosticExporter.Result result =
            io.github.lilfroggy.bingohelper.util.DiagnosticExporter.export();
        if (result.file() == null) {
            status = "Could not export BingoHelper diagnostics.";
        } else {
            status = "Diagnostics copied and saved: " + result.file();
        }
        updateStatus();
    }

    private void export() {
        if (!errors.isEmpty()) {
            status = "Fix blocking errors before export.";
            updateStatus();
            return;
        }
        ClipboardUtils.setClipboard(guideJson);
        status = "Valid guide copied to clipboard. Advisory warnings do not block export.";
        updateStatus();
    }

    private void updateStatus() {
        if (statusLabel != null) {
            statusLabel.setText(status);
            statusLabel.setColor(status.startsWith("Fix") ? GuideEditorUi.DANGER : GuideEditorUi.GOOD);
        }
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            Client.MINECRAFT.setScreenAndShow(parent);
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if ((typedChar == '\n' || typedChar == '\r') && ui.activateFocused()) return;
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    private List<String> wrap(String value, int width) {
        List<String> lines = new ArrayList<>();
        String remaining = value;
        while (remaining.length() > width) {
            int split = remaining.lastIndexOf(' ', width);
            if (split <= 0) split = width;
            lines.add(remaining.substring(0, split));
            remaining = remaining.substring(Math.min(remaining.length(), split + 1));
        }
        lines.add(remaining);
        return lines;
    }

    private record ItemIssue(int index, String stepId, String itemId) {}
}
