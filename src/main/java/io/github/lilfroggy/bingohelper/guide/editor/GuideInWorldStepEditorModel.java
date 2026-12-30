package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.Set;

/** Builds small in-world step objectives using the guide runtime's existing step shapes. */
final class GuideInWorldStepEditorModel {
    static final List<String> OBJECTIVE_TYPES = List.of(
        "HAS", "BUY", "SUPERCRAFT", "ENCHANT", "REFORGE", "COLLECTION", "SKILL",
        "AREA", "SUB-AREA", "WARP", "MESSAGE", "GUI ITEM", "SELL", "STORE", "RETRIEVE", "TARGET"
    );

    private GuideInWorldStepEditorModel() {}

    static void replaceContents(JsonObject target, JsonObject source) {
        if (target == null || source == null) throw new IllegalArgumentException("Cannot replace a missing step.");
        target.entrySet().clear();
        for (var entry : source.entrySet()) {
            target.add(entry.getKey(), entry.getValue().deepCopy());
        }
    }

    static void applyStepFields(JsonObject step, String command, String navTo) {
        if (step == null) throw new IllegalArgumentException("Cannot update a missing step.");
        String normalizedCommand = command == null ? "" : command.trim();
        String normalizedNavTo = navTo == null ? "" : navTo.trim();
        if (normalizedCommand.isBlank()) step.remove("command");
        else step.addProperty("command", normalizedCommand);
        if (normalizedNavTo.isBlank()) step.remove("navTo");
        else step.addProperty("navTo", normalizedNavTo);
    }

    static void applyTargetCapture(JsonObject step, String targetName, String targetType, String targetPosition) {
        if (step == null) throw new IllegalArgumentException("Cannot update a missing step.");
        JsonObject predicate = new JsonObject();
        predicate.addProperty("line", "NEAREST");
        if (targetType != null && !targetType.isBlank()) predicate.addProperty("type", targetType);
        JsonArray position = parsePosition(targetPosition);
        if (position != null) predicate.add("position", position);
        JsonArray outlines = new JsonArray();
        outlines.add(predicate);
        step.add("outlineEntities", outlines);

        if (targetName != null && !targetName.isBlank()) step.addProperty("navTo", targetName);
    }

    static void applyLocationCapture(JsonObject step, String position) {
        if (step == null) throw new IllegalArgumentException("Cannot update a missing step.");
        JsonArray parsed = parsePosition(position);
        if (parsed == null) return;
        JsonObject waypoint = new JsonObject();
        waypoint.addProperty("type", "list");
        waypoint.addProperty("beam", true);
        JsonArray list = new JsonArray();
        JsonObject entry = new JsonObject();
        entry.addProperty("text", "Captured location");
        entry.add("position", parsed);
        entry.addProperty("radius", 4);
        list.add(entry);
        waypoint.add("list", list);
        waypoint.addProperty("index", 0);
        step.add("waypoint", waypoint);
    }

    static void applyGuiCapture(JsonObject step, String menuTitle, Integer slotIndex,
                                String itemId, String itemName, List<String> lore,
                                boolean playerInventory, boolean clickedSlot) {
        if (step == null) throw new IllegalArgumentException("Cannot update a missing step.");
        step.addProperty("type", clickedSlot ? "clickSlot" : "guiItem");
        if (menuTitle != null && !menuTitle.isBlank()) step.addProperty("guiName", menuTitle);
        if (slotIndex != null) step.addProperty("slotIndex", slotIndex);
        if (itemId != null && !itemId.isBlank()) step.addProperty("skyblockId", itemId);
        if ((itemName != null && !itemName.isBlank()) || (lore != null && !lore.isEmpty())) {
            JsonArray has = new JsonArray();
            if (itemName != null && !itemName.isBlank()) has.add(itemName);
            if (lore != null) {
                for (String line : lore) if (line != null && !line.isBlank()) has.add(line);
            }
            if (!has.isEmpty()) step.add("has", has);
        }
        step.addProperty("playerInv", playerInventory);
    }

    static JsonObject sanitizePrerequisite(JsonObject prerequisite) {
        if (prerequisite == null) return null;
        JsonObject cleaned = prerequisite.deepCopy();
        for (String key : List.of("navTo", "waypoint", "async", "prerequisites",
            "highlightSlots", "bingoRanks")) cleaned.remove(key);
        if (!cleaned.has("type") || !cleaned.get("type").isJsonPrimitive()) return null;
        String type = cleaned.get("type").getAsString();
        if (!cleaned.has("instruction") || !cleaned.get("instruction").isJsonPrimitive()) {
            cleaned.addProperty("instruction", "");
        }
        if ("message".equals(type) &&
            (!cleaned.has("criteria") || !cleaned.get("criteria").isJsonPrimitive())) return null;
        if (Set.of("sell", "store", "retrieve", "mobTypes").contains(type)) {
            if (!cleaned.has(type.equals("mobTypes") ? "mobTypes" : "items")) return null;
        }
        if (Set.of("has", "buy", "supercraft", "enchant", "reforge").contains(type) &&
            (!cleaned.has("items") || !cleaned.get("items").isJsonObject())) return null;
        if ("area".equals(type) && !cleaned.has("area")) return null;
        if ("subArea".equals(type) && !cleaned.has("subArea")) return null;
        if ("skill".equals(type) && (!cleaned.has("skill") || !cleaned.has("level"))) return null;
        if ("collection".equals(type) && (!cleaned.has("collection") || !cleaned.has("level"))) return null;
        if ("experience".equals(type) && !cleaned.has("level")) return null;
        if ("upgradeMinion".equals(type) &&
            (!cleaned.has("minionId") || !cleaned.has("fromLevel") || !cleaned.has("toLevel"))) return null;
        return cleaned;
    }

    static String cleanTitle(JsonObject step, String metadataTitle) {
        String title = metadataTitle == null ? "" : GuideInstructionFormatter.plainText(metadataTitle);
        if (title.isBlank() && step != null) {
            String instruction = step.has("instruction") && step.get("instruction").isJsonPrimitive()
                ? step.get("instruction").getAsString() : "";
            title = instruction.lines()
                .map(GuideInstructionFormatter::plainText)
                .filter(line -> !line.isBlank())
                .findFirst().orElse("");
        }
        title = GuideInstructionFormatter.plainText(title);
        title = title.replaceAll("(?i)%n%", "0");
        title = title.replaceAll("(?i)\\s*\\(0/\\d+\\)(?:\\s+of\\s+\\d+)?\\s*$", "");
        title = title.replaceAll("(?i)\\s*\\(0/\\d+\\)\\s*$", "");
        title = title.replaceAll("(?i)\\s*\\(0\\)\\s*$", "");
        title = title.replaceAll("(?i)\\s+of\\s+\\d+\\s*$", "");
        title = title.replaceAll("(?i)\\s*\\(%n%\\)\\s*$", "");
        title = title.replaceAll("\\s+", " ").trim();
        if (title.isBlank()) return "Untitled step";
        return title;
    }

    record Objective(String type, String itemId, int quantity, String value,
                     String collection, String area, String menuTitle, Integer slotIndex,
                     String text, String navTo, String hasText, String targetType,
                     String targetPosition) {
        static Objective item(String type, String itemId, int quantity, String value) {
            return new Objective(type, itemId, quantity, value, "", "", "", null, "", "", "", "", "");
        }
        static Objective text(String type, String text) {
            return new Objective(type, "", 1, "", "", "", "", null, text, "", "", "", "");
        }
        static Objective collection(String type, String collection, int level) {
            return new Objective(type, "", level, "", collection, "", "", null, "", "", "", "", "");
        }
        static Objective area(String area, String navTo) {
            return new Objective("AREA", "", 1, "", "", area, "", null, "", navTo, "", "", "");
        }
        static Objective subArea(String subArea) {
            return new Objective("SUB-AREA", "", 1, "", "", subArea, "", null, "", "", "", "", "");
        }
        static Objective warp(String command, String criteria) {
            return new Objective("WARP", "", 1, "", "", "", "", null, criteria, command, "", "", "");
        }
        static Objective gui(String menuTitle, String itemId, Integer slotIndex, String hasText) {
            return new Objective("GUI ITEM", itemId, 1, "", "", "", menuTitle, slotIndex, "", "", hasText, "", "");
        }
        static Objective target(String targetType, String targetPosition) {
            return new Objective("TARGET", "", 1, "", "", "", "", null, "", "", "", targetType, targetPosition);
        }
        static Objective location(String targetPosition) {
            return new Objective("LOCATION", "", 1, "", "", "", "", null, "", "", "", "", targetPosition);
        }
    }

    static void validateObjectiveType(List<Objective> objectives, Integer editingIndex, String type) {
        if (objectives == null || type == null || type.isBlank()) {
            throw new IllegalArgumentException("Choose an objective type.");
        }
        for (int i = 0; i < objectives.size(); i++) {
            if (editingIndex != null && editingIndex == i) continue;
            if (!type.equals(objectives.get(i).type())) {
                throw new IllegalArgumentException(
                    "All objectives in this step must use the same type. Remove the other objectives first.");
            }
        }
    }

    static void addOrReplaceObjective(List<Objective> objectives, Integer editingIndex, Objective objective) {
        if (objectives == null || objective == null) {
            throw new IllegalArgumentException("Cannot save a missing objective.");
        }
        if (editingIndex != null && (editingIndex < 0 || editingIndex >= objectives.size())) {
            throw new IllegalArgumentException("The selected objective is no longer available.");
        }
        validateObjectiveType(objectives, editingIndex, objective.type());
        if (editingIndex == null) objectives.add(objective);
        else objectives.set(editingIndex, objective);
    }

    static List<Objective> fromStep(JsonObject step) {
        List<Objective> result = new ArrayList<>();
        result.add(objectiveFromJson(step));
        if (step.has("items") && step.get("items").isJsonObject()) {
            String type = step.has("type") ? step.get("type").getAsString().toUpperCase(Locale.ROOT) : "";
            if (Set.of("HAS", "BUY", "SUPERCRAFT").contains(type)) {
                result.clear();
                for (var entry : step.getAsJsonObject("items").entrySet()) {
                    int quantity = entry.getValue().isJsonPrimitive() ? entry.getValue().getAsInt() : 1;
                    result.add(Objective.item(type, entry.getKey(), quantity, ""));
                }
            }
        }
        if (step.has("prerequisites") && step.get("prerequisites").isJsonArray()) {
            for (var element : step.getAsJsonArray("prerequisites")) {
                if (element.isJsonObject()) result.add(objectiveFromJson(element.getAsJsonObject()));
            }
        }
        return result;
    }

    private static Objective objectiveFromJson(JsonObject step) {
        String type = step.has("type") ? step.get("type").getAsString() : "message";
        if ("message".equals(type) && !step.has("criteria")
            && step.has("outlineEntities") && step.get("outlineEntities").isJsonArray() &&
            !step.getAsJsonArray("outlineEntities").isEmpty()) {
            for (var element : step.getAsJsonArray("outlineEntities")) {
                if (!element.isJsonObject()) continue;
                JsonObject outline = element.getAsJsonObject();
                if ("NONE".equalsIgnoreCase(outline.has("line") ? outline.get("line").getAsString() : "")) continue;
                String targetType = outline.has("type") ? outline.get("type").getAsString() : "";
                String targetPosition = "";
                if (outline.has("position") && outline.get("position").isJsonArray()) {
                    JsonArray position = outline.getAsJsonArray("position");
                    if (position.size() >= 3) {
                        targetPosition = position.get(0).getAsNumber() + " " +
                            position.get(1).getAsNumber() + " " + position.get(2).getAsNumber();
                    }
                }
                if (!targetType.isBlank() || !targetPosition.isBlank()) {
                    return Objective.target(targetType, targetPosition);
                }
            }
        }
        if ("buy".equals(type) || "has".equals(type) || "supercraft".equals(type)) {
            if (step.has("items") && step.get("items").isJsonObject()) {
                var entries = step.getAsJsonObject("items").entrySet();
                if (!entries.isEmpty()) {
                    var entry = entries.iterator().next();
                    int quantity = entry.getValue().isJsonPrimitive() ? entry.getValue().getAsInt() : 1;
                    return Objective.item(type.toUpperCase(java.util.Locale.ROOT), entry.getKey(), quantity, "");
                }
            }
        }
        if ("sell".equals(type) || "store".equals(type) || "retrieve".equals(type)) {
            if (step.has("items") && step.get("items").isJsonArray() &&
                !step.getAsJsonArray("items").isEmpty()) {
            var first = step.getAsJsonArray("items").get(0);
                if (first.isJsonPrimitive()) {
                    return Objective.item(type.toUpperCase(java.util.Locale.ROOT), first.getAsString(), 1, "");
                }
            }
        }
        if ("enchant".equals(type) || "reforge".equals(type)) {
            if (step.has("items") && step.get("items").isJsonObject()) {
                var entries = step.getAsJsonObject("items").entrySet();
                if (!entries.isEmpty()) {
                    var entry = entries.iterator().next();
                    String value = "";
                    if (entry.getValue().isJsonArray() && !entry.getValue().getAsJsonArray().isEmpty()) {
                        value = entry.getValue().getAsJsonArray().get(0).getAsString();
                    }
                    return Objective.item(type.toUpperCase(java.util.Locale.ROOT), entry.getKey(), 1, value);
                }
            }
        }
        if ("collection".equals(type)) {
            return Objective.collection("COLLECTION",
                step.has("collection") ? step.get("collection").getAsString() : "",
                step.has("level") ? step.get("level").getAsInt() : 1);
        }
        if ("skill".equals(type)) {
            return Objective.collection("SKILL",
                step.has("skill") ? step.get("skill").getAsString() : "",
                step.has("level") ? step.get("level").getAsInt() : 1);
        }
        if ("area".equals(type)) {
            return Objective.area(step.has("area") ? step.get("area").getAsString() : "",
                step.has("navTo") ? step.get("navTo").getAsString() : "");
        }
        if ("subArea".equals(type)) {
            return Objective.subArea(step.has("subArea") ? step.get("subArea").getAsString() : "");
        }
        if ("message".equals(type)) {
            String criteria = step.has("criteria") ? step.get("criteria").getAsString() : "";
            String command = step.has("command") ? step.get("command").getAsString().trim() : "";
            if (command.toLowerCase(Locale.ROOT).startsWith("/warp ")) {
                return Objective.warp(command, criteria);
            }
        }
        if ("guiItem".equals(type) || "clickSlot".equals(type)) {
            Integer slot = step.has("slotIndex") && step.get("slotIndex").isJsonPrimitive()
                ? step.get("slotIndex").getAsInt() : null;
            String has = "";
            if (step.has("has") && step.get("has").isJsonArray() &&
                !step.getAsJsonArray("has").isEmpty()) has = step.getAsJsonArray("has").get(0).getAsString();
            return Objective.gui(step.has("guiName") ? step.get("guiName").getAsString() : "",
                step.has("skyblockId") ? step.get("skyblockId").getAsString() : "", slot, has);
        }
        return Objective.text("MESSAGE",
            step.has("criteria") ? step.get("criteria").getAsString()
                : (step.has("instruction") ? step.get("instruction").getAsString() : ""));
    }

    static JsonObject buildStep(JsonObject original, String title, List<Objective> objectives) {
        return buildStep(original, title, objectives, null);
    }

    static JsonObject buildStep(JsonObject original, String title, List<Objective> objectives,
                                List<JsonObject> inlinePrerequisites) {
        return buildStep(original, title, objectives, inlinePrerequisites, mobHighlightType(original));
    }

    static JsonObject buildStep(JsonObject original, String title, List<Objective> objectives,
                                List<JsonObject> inlinePrerequisites, String mobHighlightType) {
        if (objectives.isEmpty()) throw new IllegalArgumentException("Add at least one objective.");
        JsonObject step = original.deepCopy();
        Objective first = objectives.get(0);
        removePrimaryObjectiveFields(step, "TARGET".equals(first.type()) || "LOCATION".equals(first.type()));
        step.addProperty("instruction", title);
        applyObjective(step, first);
        applyMobHighlight(step, mobHighlightType);

        if (Set.of("HAS", "BUY", "SUPERCRAFT").contains(first.type())) {
            JsonObject items = step.has("items") && step.get("items").isJsonObject()
                ? step.getAsJsonObject("items") : new JsonObject();
            for (Objective objective : objectives) {
                if (objective.type().equals(first.type()) && !objective.itemId().isBlank()) {
                    items.addProperty(objective.itemId(), objective.quantity());
                }
            }
            step.add("items", items);
        }

        if (inlinePrerequisites != null) {
            JsonArray prerequisites = new JsonArray();
            for (JsonObject prerequisite : inlinePrerequisites) {
                JsonObject sanitized = sanitizePrerequisite(prerequisite);
                if (sanitized != null) prerequisites.add(sanitized);
            }
            for (int i = 1; i < objectives.size(); i++) {
                if (isMergedItemObjective(first, objectives.get(i))) continue;
                JsonObject prerequisite = new JsonObject();
                prerequisite.addProperty("instruction", title);
                applyObjective(prerequisite, objectives.get(i));
                prerequisites.add(prerequisite);
            }
            if (prerequisites.isEmpty()) step.remove("prerequisites");
            else step.add("prerequisites", prerequisites);
        } else if (objectives.size() > 1) {
            JsonArray prerequisites = new JsonArray();
            int existingPrerequisiteCount = 0;
            if (step.has("prerequisites") && step.get("prerequisites").isJsonArray()) {
                for (var element : step.getAsJsonArray("prerequisites")) {
                    prerequisites.add(element.deepCopy());
                    existingPrerequisiteCount++;
                }
            }
            for (int i = existingPrerequisiteCount + 1; i < objectives.size(); i++) {
                if (isMergedItemObjective(first, objectives.get(i))) continue;
                JsonObject prerequisite = new JsonObject();
                prerequisite.addProperty("instruction", title);
                applyObjective(prerequisite, objectives.get(i));
                prerequisites.add(prerequisite);
            }
            step.add("prerequisites", prerequisites);
        } else {
            step.remove("prerequisites");
        }
        return step;
    }

    private static void removePrimaryObjectiveFields(JsonObject step, boolean preservePrimaryStepType) {
        List<String> keys = new ArrayList<>(List.of("criteria", "area", "subArea", "collection", "skill", "level",
            "items", "guiName", "slotIndex", "skyblockId", "has", "doesntHave", "playerInv",
            "mobTypes", "fromLevel", "toLevel", "minionId"));
        if (!preservePrimaryStepType) keys.add("type");
        for (String key : keys) step.remove(key);
    }

    static String mobHighlightType(JsonObject step) {
        if (step == null || !step.has("outlineEntities") || !step.get("outlineEntities").isJsonArray()) return "";
        for (var element : step.getAsJsonArray("outlineEntities")) {
            if (!element.isJsonObject()) continue;
            JsonObject outline = element.getAsJsonObject();
            if ("NONE".equalsIgnoreCase(outline.has("line") ? outline.get("line").getAsString() : "")
                && outline.has("type") && !outline.has("position")) {
                return outline.get("type").getAsString();
            }
        }
        return "";
    }

    private static void applyMobHighlight(JsonObject step, String type) {
        JsonArray outlines = step.has("outlineEntities") && step.get("outlineEntities").isJsonArray()
            ? step.getAsJsonArray("outlineEntities") : new JsonArray();
        int editableIndex = -1;
        for (int i = 0; i < outlines.size(); i++) {
            if (!outlines.get(i).isJsonObject()) continue;
            JsonObject outline = outlines.get(i).getAsJsonObject();
            if ("NONE".equalsIgnoreCase(outline.has("line") ? outline.get("line").getAsString() : "")
                && outline.has("type") && !outline.has("position")) {
                editableIndex = i;
                break;
            }
        }

        String normalizedType = type == null ? "" : type.trim();
        if (normalizedType.isBlank()) {
            if (editableIndex >= 0) outlines.remove(editableIndex);
        } else {
            JsonObject highlight = new JsonObject();
            highlight.addProperty("line", "NONE");
            highlight.addProperty("type", normalizedType);
            if (editableIndex >= 0) outlines.set(editableIndex, highlight);
            else outlines.add(highlight);
        }
        if (outlines.isEmpty()) step.remove("outlineEntities");
        else step.add("outlineEntities", outlines);
    }

    private static boolean isMergedItemObjective(Objective first, Objective other) {
        return Set.of("HAS", "BUY", "SUPERCRAFT").contains(first.type())
            && first.type().equals(other.type())
            && !other.itemId().isBlank();
    }

    private static void applyObjective(JsonObject step, Objective objective) {
        switch (objective.type()) {
            case "HAS" -> {
                step.addProperty("type", "has");
                JsonObject items = new JsonObject();
                if (!objective.itemId().isBlank()) items.addProperty(objective.itemId(), objective.quantity());
                step.add("items", items);
            }
            case "BUY" -> {
                step.addProperty("type", "buy");
                JsonObject items = new JsonObject();
                if (!objective.itemId().isBlank()) items.addProperty(objective.itemId(), objective.quantity());
                step.add("items", items);
            }
            case "SUPERCRAFT" -> {
                step.addProperty("type", "supercraft");
                JsonObject items = new JsonObject();
                if (!objective.itemId().isBlank()) items.addProperty(objective.itemId(), objective.quantity());
                step.add("items", items);
            }
            case "SELL" -> {
                step.addProperty("type", "sell");
                JsonArray items = new JsonArray();
                if (!objective.itemId().isBlank()) items.add(objective.itemId());
                step.add("items", items);
            }
            case "STORE", "RETRIEVE" -> {
                step.addProperty("type", objective.type().equals("STORE") ? "store" : "retrieve");
                JsonArray items = new JsonArray();
                if (!objective.itemId().isBlank()) items.add(objective.itemId());
                step.add("items", items);
            }
            case "ENCHANT", "REFORGE" -> {
                step.addProperty("type", objective.type().equals("ENCHANT") ? "enchant" : "reforge");
                JsonObject items = new JsonObject();
                JsonArray values = new JsonArray();
                if (!objective.value().isBlank()) values.add(objective.value());
                if (!objective.itemId().isBlank()) items.add(objective.itemId(), values);
                step.add("items", items);
            }
            case "COLLECTION" -> {
                step.addProperty("type", "collection");
                step.addProperty("collection", objective.collection());
                step.addProperty("level", objective.quantity());
            }
            case "SKILL" -> {
                step.addProperty("type", "skill");
                step.addProperty("skill", objective.collection());
                step.addProperty("level", objective.quantity());
            }
            case "AREA" -> {
                step.addProperty("type", "area");
                if (!objective.area().isBlank()) step.addProperty("area", objective.area());
                if (!objective.navTo().isBlank()) step.addProperty("navTo", objective.navTo());
            }
            case "SUB-AREA" -> {
                step.addProperty("type", "subArea");
                if (!objective.area().isBlank()) step.addProperty("subArea", objective.area());
            }
            case "WARP" -> {
                step.addProperty("type", "message");
                step.addProperty("criteria", objective.text());
                if (!objective.navTo().isBlank()) step.addProperty("command", objective.navTo());
            }
            case "MESSAGE" -> {
                step.addProperty("type", "message");
                step.addProperty("criteria", objective.text());
            }
            case "GUI ITEM" -> {
                step.addProperty("type", "guiItem");
                if (!objective.menuTitle().isBlank()) step.addProperty("guiName", objective.menuTitle());
                if (objective.slotIndex() != null) step.addProperty("slotIndex", objective.slotIndex());
                if (!objective.itemId().isBlank()) step.addProperty("skyblockId", objective.itemId());
                if (!objective.hasText().isBlank()) {
                    JsonArray has = new JsonArray();
                    has.add(objective.hasText());
                    step.add("has", has);
                }
            }
            case "TARGET" -> {
                step.addProperty("type", "message");
                JsonArray outlines = step.has("outlineEntities") && step.get("outlineEntities").isJsonArray()
                    ? step.getAsJsonArray("outlineEntities") : new JsonArray();
                JsonObject predicate = new JsonObject();
                predicate.addProperty("line", "NEAREST");
                if (!objective.targetType().isBlank()) predicate.addProperty("type", objective.targetType());
                JsonArray position = parsePosition(objective.targetPosition());
                if (position != null) predicate.add("position", position);
                int targetIndex = -1;
                for (int i = 0; i < outlines.size(); i++) {
                    if (!outlines.get(i).isJsonObject()) continue;
                    JsonObject existing = outlines.get(i).getAsJsonObject();
                    if (!"NONE".equalsIgnoreCase(existing.has("line") ? existing.get("line").getAsString() : "")) {
                        targetIndex = i;
                        break;
                    }
                }
                if (targetIndex >= 0) outlines.set(targetIndex, predicate);
                else outlines.add(predicate);
                step.add("outlineEntities", outlines);
            }
            case "LOCATION" -> {
                step.addProperty("type", "message");
                applyLocationCapture(step, objective.targetPosition());
            }
            default -> step.addProperty("type", "message");
        }
    }

    private static JsonArray parsePosition(String value) {
        if (value == null) return null;
        String[] parts = value.trim().replace(",", " ").split("\\s+");
        if (parts.length < 3) return null;
        try {
            JsonArray position = new JsonArray();
            position.add(Double.parseDouble(parts[0]));
            position.add(Double.parseDouble(parts[1]));
            position.add(Double.parseDouble(parts[2]));
            return position;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    static String runtimeType(String editorType) {
        return switch (editorType) {
            case "HAS" -> "has";
            case "BUY" -> "buy";
            case "SUPERCRAFT" -> "supercraft";
            case "ENCHANT" -> "enchant";
            case "REFORGE" -> "reforge";
            case "COLLECTION" -> "collection";
            case "SKILL" -> "skill";
            case "AREA" -> "area";
            case "SUB-AREA" -> "subArea";
            case "WARP" -> "message";
            case "MESSAGE" -> "message";
            case "GUI ITEM" -> "guiItem";
            case "SELL" -> "sell";
            case "STORE" -> "store";
            case "RETRIEVE" -> "retrieve";
            default -> "message";
        };
    }

    static String editorType(String runtimeType) {
        if (runtimeType == null) return "HAS";
        return switch (runtimeType.toLowerCase(Locale.ROOT)) {
            case "has" -> "HAS";
            case "buy" -> "BUY";
            case "supercraft" -> "SUPERCRAFT";
            case "enchant" -> "ENCHANT";
            case "reforge" -> "REFORGE";
            case "collection" -> "COLLECTION";
            case "skill" -> "SKILL";
            case "area" -> "AREA";
            case "subarea" -> "SUB-AREA";
            case "message" -> "MESSAGE";
            case "guiitem", "clickslot" -> "GUI ITEM";
            case "sell" -> "SELL";
            case "store" -> "STORE";
            case "retrieve" -> "RETRIEVE";
            default -> "HAS";
        };
    }
}
