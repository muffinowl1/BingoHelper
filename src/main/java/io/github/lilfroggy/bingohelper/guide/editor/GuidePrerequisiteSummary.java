package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class GuidePrerequisiteSummary {
    private GuidePrerequisiteSummary() {}

    static int count(JsonObject step) {
        return step.has("prerequisites") && step.get("prerequisites").isJsonArray()
            ? step.getAsJsonArray("prerequisites").size() : 0;
    }

    static String badgeText(JsonObject step) {
        int prerequisiteCount = count(step);
        return prerequisiteCount == 0 ? "" : "PRE " + prerequisiteCount;
    }

    static String typeLabel(JsonObject prerequisite) {
        String type = stringValue(prerequisite.get("type"));
        GuideStepType definition = GuideStepType.fromId(type);
        return definition == null ? type.isBlank() ? "Unknown step" : type : definition.label;
    }

    static String description(JsonObject prerequisite) {
        List<String> details = new ArrayList<>();
        add(details, "Instruction", prerequisite.get("instruction"));
        add(details, "Match", prerequisite.get("criteria"));
        add(details, "Destination", prerequisite.get("navTo"));
        add(details, "Area", prerequisite.get("area"));
        add(details, "Sub-area", prerequisite.get("subArea"));
        add(details, "Count", prerequisite.get("count"));
        add(details, "Level", prerequisite.get("level"));
        add(details, "SkyBlock level", prerequisite.get("skyblockLevel"));
        add(details, "Wait", prerequisite.get("waitSeconds"));
        if (prerequisite.has("items")) details.add("Items: " + itemSummary(prerequisite.get("items")));
        return details.isEmpty() ? "Open Edit to inspect the configured fields." : String.join("  ·  ", details);
    }

    private static void add(List<String> details, String label, JsonElement value) {
        String text = stringValue(value);
        if (!text.isBlank()) details.add(label + ": " + text.replace('\n', ' '));
    }

    private static String itemSummary(JsonElement items) {
        if (items.isJsonObject()) {
            List<String> values = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : items.getAsJsonObject().entrySet()) {
                values.add(entry.getKey() + " = " + stringValue(entry.getValue()));
            }
            return String.join(", ", values);
        }
        return items.toString();
    }

    private static String stringValue(JsonElement value) {
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }
}
