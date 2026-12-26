package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class GuideInstructionFormatter {
    private static final Pattern FORMATTING = Pattern.compile(
        "(?i)[&§]x(?:[&§][0-9a-f]){6}|[&§][0-9a-fk-or]");

    private GuideInstructionFormatter() {}

    static String instruction(JsonObject step, JsonObject metadata) {
        return instruction(step, metadata, null);
    }

    static String instruction(JsonObject step, JsonObject metadata, JsonObject globalTheme) {
        String current = step.has("instruction") && step.get("instruction").isJsonPrimitive()
            ? step.get("instruction").getAsString() : "";
        if (metadata.get("instructionOverride").getAsBoolean()) return current;

        String title = metadata.get("title").getAsString().trim();
        String note = metadata.get("note").getAsString().trim();
        if (title.isEmpty() && note.isEmpty()) return current;

        JsonObject theme = metadata.get("themeOverride").getAsBoolean()
            ? metadata.getAsJsonObject("theme") : globalTheme;
        List<String> lines = new ArrayList<>();
        if (!title.isEmpty()) lines.add(color(theme, "title", "&5") + title);
        if (step.has("items")) addItemLines(lines, step.get("items"), theme);
        if ("skill".equals(step.has("type") ? step.get("type").getAsString() : "")) {
            String skill = stringValue(step, "skill");
            String level = stringValue(step, "level");
            if (!skill.isBlank() && !level.isBlank()) {
                lines.add(color(theme, "skillLevel", "&6&l") + titleCase(skill) + " " + level);
            }
        }
        if (!note.isEmpty()) lines.add(note);
        return lines.isEmpty() ? current : String.join("\n", lines);
    }

    static String titleFromInstruction(String instruction) {
        if (instruction == null) return "";
        return instruction.lines().map(GuideInstructionFormatter::plainText)
            .filter(line -> !line.isBlank()).findFirst().orElse("");
    }

    static String plainText(String value) {
        if (value == null) return "";
        return FORMATTING.matcher(value).replaceAll("")
            .replaceAll("[\\r\\n]+", " ").replaceAll("\\s+", " ").trim();
    }

    private static void addItemLines(List<String> lines, JsonElement items, JsonObject theme) {
        if (items.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : items.getAsJsonObject().entrySet()) {
                String detail = detail(entry.getValue());
                lines.add(color(theme, "item", "&9") + displayName(entry.getKey()) + " " +
                    color(theme, "count", "&b") + "(%n%)" + detail);
            }
        } else if (items.isJsonArray()) {
            for (JsonElement element : items.getAsJsonArray()) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) continue;
                lines.add(color(theme, "item", "&9") + displayName(element.getAsString()) + " " +
                    color(theme, "count", "&b") + "(%n%)");
            }
        }
    }

    private static String color(JsonObject theme, String key, String fallback) {
        return theme != null && theme.has(key) ? theme.get(key).getAsString() : fallback;
    }

    private static String detail(JsonElement value) {
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            return " &7of " + value.getAsString();
        }
        if (value.isJsonArray() && !value.getAsJsonArray().isEmpty()) {
            return " &7" + String.join(", ", value.getAsJsonArray().asList().stream()
                .filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString).toList());
        }
        return "";
    }

    private static String stringValue(JsonObject step, String key) {
        return step.has(key) && step.get(key).isJsonPrimitive() ? step.get(key).getAsString() : "";
    }

    private static String displayName(String id) {
        String normalized = id.replace('_', ' ').toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(normalized.length());
        boolean capitalize = true;
        for (char character : normalized.toCharArray()) {
            result.append(capitalize ? Character.toUpperCase(character) : character);
            capitalize = character == ' ' || character == '-';
        }
        return result.toString();
    }

    private static String titleCase(String text) {
        return displayName(text);
    }
}
