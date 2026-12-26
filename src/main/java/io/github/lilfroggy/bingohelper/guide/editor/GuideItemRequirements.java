package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

final class GuideItemRequirements {
    private GuideItemRequirements() {}

    static void add(JsonObject items, String itemId, String value) {
        if (itemId == null || itemId.isBlank()) throw new IllegalArgumentException("Select an item first.");
        if (items.has(itemId)) throw new IllegalArgumentException("That item is already in this step.");
        JsonArray values = new JsonArray();
        addValue(values, value);
        items.add(itemId, values);
    }

    static void addValue(JsonObject items, String itemId, String value) {
        if (itemId == null || itemId.isBlank()) throw new IllegalArgumentException("Select an item first.");
        if (!items.has(itemId)) {
            add(items, itemId, value);
            return;
        }
        if (!items.get(itemId).isJsonArray()) {
            throw new IllegalArgumentException("This item's saved requirement is not a value list.");
        }
        addValue(items.getAsJsonArray(itemId), value);
    }

    private static void addValue(JsonArray values, String value) {
        String clean = value == null ? "" : value.trim();
        if (clean.isBlank()) throw new IllegalArgumentException("Enter the exact requirement text.");
        for (var existing : values) {
            if (existing.isJsonPrimitive() && existing.getAsString().equalsIgnoreCase(clean)) {
                throw new IllegalArgumentException("That requirement is already listed.");
            }
        }
        values.add(clean);
    }
}
