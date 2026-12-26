package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideStepEditorScreen extends WindowScreen {
    private final GuideEditorScreen parent;
    private final Screen parentScreen;
    private final GuideDraft draft;
    private final int stepIndex;
    private final JsonObject step;
    private final List<Field> fields;
    private final Runnable afterSave;
    private final GuideEditorUi ui;
    private final Map<String, UITextInput> inputs = new LinkedHashMap<>();
    private final Set<String> unreadableFields = new HashSet<>();
    private String status = "";

    GuideStepEditorScreen(GuideEditorScreen parent, GuideDraft draft, int stepIndex) {
        super(ElementaVersion.V10, true, false);
        this.ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.parentScreen = parent;
        this.draft = draft;
        this.stepIndex = stepIndex;
        this.step = draft.step(stepIndex);
        this.fields = createFields();
        this.afterSave = parent::rebuild;
    }

    GuideStepEditorScreen(Screen parent, JsonObject step, Runnable afterSave) {
        super(ElementaVersion.V10, true, false);
        this.ui = new GuideEditorUi(getWindow());
        this.parent = null;
        this.parentScreen = parent;
        this.draft = null;
        this.stepIndex = -1;
        this.step = step;
        this.fields = createFields();
        this.afterSave = afterSave;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        inputs.clear();
        unreadableFields.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int fieldWidth = Math.max(100, Math.min(520, width - 32));
        int inputX = Math.max(16, (width - fieldWidth) / 2);
        int footerY = height - 34;
        int viewportHeight = Math.max(60, footerY - 112);
        ScrollComponent fieldScroll = ui.scroll(null, inputX, 76, fieldWidth, viewportHeight);
        UIContainer fieldContent = new UIContainer();
        fieldContent.setX(new PixelConstraint(0));
        fieldContent.setY(new PixelConstraint(0));
        fieldContent.setWidth(new PixelConstraint(fieldWidth - 16));
        fieldContent.setHeight(new PixelConstraint(Math.max(1, fields.size() * 58)));
        fieldScroll.addChild(fieldContent);
        for (int i = 0; i < fields.size(); i++) {
            Field field = fields.get(i);
            int rowY = i * 58;
            ui.text(fieldContent, 8, rowY, fieldWidth - 32, field.label, GuideEditorUi.MUTED);
            if (field.kind == Kind.BOOLEAN) {
                boolean value = step.has(field.key) && step.get(field.key).getAsBoolean();
                ui.button(fieldContent, 8, rowY + 22, Math.min(180, fieldWidth - 32), 28,
                    value ? "On" : "Off", () -> {
                        if (!commit()) return;
                        step.addProperty(field.key, !step.has(field.key) || !step.get(field.key).getAsBoolean());
                        buildUi();
                    });
            } else {
                UITextInput input = ui.textInput(fieldContent, 8, rowY + 22,
                    fieldWidth - 32, 28, field.label, display(field));
                inputs.put(field.key, input);
            }
        }
        if (!unreadableFields.isEmpty()) {
            status = "Unexpected saved field format; unchanged values will be preserved.";
        }

        boolean compact = width < 480;
        int buttonHeight = 26;
        int buttonY = footerY;
        ui.text(null, 12, 12, width - 24, "EDIT STEP  ·  " + (stepIndex < 0 ? "Prerequisite" : stepIndex + 1),
            GuideEditorUi.TEXT);
        ui.text(null, 12, 36, width - 24,
            "Use commas for lists; use ID=value pairs separated by semicolons for maps.",
            GuideEditorUi.MUTED);
        if (!status.isBlank()) ui.text(null, 12, height - 58, width - 24, status, GuideEditorUi.DANGER);
        int waypointWidth = compact ? 64 : 92;
        int advancedWidth = compact ? 64 : 96;
        ui.button(null, 8, buttonY, waypointWidth, buttonHeight, "Waypoint",
            () -> {
                if (commit()) Client.MINECRAFT.setScreenAndShow(new GuideWaypointScreen(this, step, stepIndex));
            });
        ui.button(null, compact ? 76 : 106, buttonY, advancedWidth, buttonHeight,
            compact ? "Advanced" : "Advanced…", () -> {
                if (commit()) Client.MINECRAFT.setScreenAndShow(new GuideAdvancedScreen(this, step));
            });
        if (step.has("type") && (step.get("type").getAsString().equals("enchant") ||
            step.get("type").getAsString().equals("reforge"))) {
            ui.button(null, compact ? 144 : 206, buttonY, compact ? 64 : 124, buttonHeight,
                compact ? "Items" : "Item requirements…", () -> {
                    if (commit()) Client.MINECRAFT.setScreenAndShow(new GuideItemRequirementScreen(this, step));
                });
        }
        ui.button(null, width - (compact ? 80 : 104), buttonY, compact ? 72 : 96, buttonHeight,
            "Done", this::finish);
    }

    private List<Field> createFields() {
        List<Field> result = new ArrayList<>();
        result.add(new Field("instruction", "Instruction", Kind.STRING, false));
        result.add(new Field("command", "Command to show (optional)", Kind.STRING, true));
        result.add(new Field("navTo", "Navigate to (optional)", Kind.STRING, true));
        GuideStepType type = GuideStepType.fromId(step.has("type") ? step.get("type").getAsString() : "");
        if (type != null) {
            for (String property : type.properties) {
                if (result.stream().anyMatch(field -> field.key.equals(property))) continue;
                result.add(new Field(property, friendly(property, type), kindFor(property, type), false));
            }
        }
        return result;
    }

    private static Kind kindFor(String property, GuideStepType type) {
        if (property.equals("playerInv")) return Kind.BOOLEAN;
        if (property.equals("level") && type.id.equals("skill")) return Kind.NUMBER;
        if (property.equals("slotIndex") || property.equals("fromLevel") || property.equals("toLevel") || property.equals("level")) return Kind.INTEGER;
        if (property.equals("items") && (type.id.equals("buy") || type.id.equals("has") || type.id.equals("supercraft"))) return Kind.INTEGER_MAP;
        if (property.equals("items") && (type.id.equals("enchant") || type.id.equals("reforge"))) return Kind.LIST_MAP;
        if (property.equals("items") || property.equals("mobTypes") || property.equals("has") || property.equals("doesntHave")) return Kind.STRING_LIST;
        return Kind.STRING;
    }

    private String display(Field field) {
        JsonElement element = step.get(field.key);
        if (element == null || element.isJsonNull()) return "";
        try {
            return switch (field.kind) {
                case STRING_LIST -> {
                    List<String> values = new ArrayList<>();
                    for (JsonElement value : element.getAsJsonArray()) values.add(value.getAsString());
                    yield String.join(", ", values);
                }
                case INTEGER_MAP -> {
                    List<String> pairs = new ArrayList<>();
                    for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                        pairs.add(entry.getKey() + "=" + entry.getValue().getAsString());
                    }
                    yield String.join("; ", pairs);
                }
                case LIST_MAP -> {
                    List<String> pairs = new ArrayList<>();
                    for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                        List<String> values = new ArrayList<>();
                        for (JsonElement value : entry.getValue().getAsJsonArray()) values.add(value.getAsString());
                        pairs.add(entry.getKey() + "=" + String.join(",", values));
                    }
                    yield String.join("; ", pairs);
                }
                default -> element.getAsString();
            };
        } catch (RuntimeException exception) {
            unreadableFields.add(field.key);
            return element.toString();
        }
    }

    private boolean commit() {
        try {
            for (Field field : fields) {
                UITextInput input = inputs.get(field.key);
                if (input == null) continue;
                String value = input.getText().trim();
                JsonElement original = step.get(field.key);
                if (unreadableFields.contains(field.key) && original != null && value.equals(original.toString())) continue;
                if (value.isEmpty() && field.optional) {
                    step.remove(field.key);
                    continue;
                }
                step.add(field.key, convert(field, value));
            }
            status = "";
            return true;
        } catch (IllegalArgumentException exception) {
            status = exception.getMessage();
            buildUi();
            return false;
        }
    }

    private static JsonElement convert(Field field, String value) {
        try {
            return switch (field.kind) {
                case STRING -> new JsonPrimitive(value);
                case INTEGER -> new JsonPrimitive(Integer.parseInt(value));
                case NUMBER -> {
                    double number = Double.parseDouble(value);
                    if (!Double.isFinite(number)) throw new IllegalArgumentException(field.label + " must be a finite number.");
                    yield new JsonPrimitive(number);
                }
                case BOOLEAN -> new JsonPrimitive(Boolean.parseBoolean(value));
                case STRING_LIST -> stringArray(value);
                case INTEGER_MAP -> integerMap(value, field.label);
                case LIST_MAP -> listMap(value, field.label);
            };
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(field.label + " must contain a valid number.");
        }
    }

    private static JsonArray stringArray(String value) {
        JsonArray array = new JsonArray();
        for (String part : value.split(",")) {
            String item = part.trim();
            if (!item.isEmpty()) array.add(item);
        }
        return array;
    }

    private static JsonObject integerMap(String value, String label) {
        JsonObject object = new JsonObject();
        for (String pair : value.split(";")) {
            if (pair.isBlank()) continue;
            String[] parts = pair.split("=", 2);
            if (parts.length != 2 || parts[0].isBlank()) {
                throw new IllegalArgumentException(label + " uses ID=quantity pairs separated by semicolons.");
            }
            object.addProperty(parts[0].trim(), Integer.parseInt(parts[1].trim()));
        }
        return object;
    }

    private static JsonObject listMap(String value, String label) {
        JsonObject object = new JsonObject();
        for (String pair : value.split(";")) {
            if (pair.isBlank()) continue;
            String[] parts = pair.split("=", 2);
            if (parts.length != 2 || parts[0].isBlank()) {
                throw new IllegalArgumentException(label + " uses ID=value1,value2 pairs separated by semicolons.");
            }
            object.add(parts[0].trim(), stringArray(parts[1]));
        }
        return object;
    }

    private void finish() {
        if (!commit()) return;
        if (draft != null) draft.discardLastCheckpointIfUnchanged();
        afterSave.run();
        Client.MINECRAFT.setScreenAndShow(parentScreen);
    }

    @Override
    public void onClose() {
        finish();
    }

    void rebuild() {
        buildUi();
    }

    void waypointRemoved(int index) {
        if (parent != null && draft != null && stepIndex >= 0) {
            parent.waypointRemoved(draft.stepId(stepIndex), index);
        }
    }

    private static String friendly(String key, GuideStepType type) {
        return switch (key) {
            case "guiName" -> "Menu title (prefix)";
            case "slotIndex" -> "Container slot index";
            case "skyblockId" -> "SkyBlock item ID (optional)";
            case "has" -> "Text that must appear in item name or lore (comma-separated)";
            case "doesntHave" -> "Text that must not appear in item lore (comma-separated)";
            case "playerInv" -> "Match player inventory only (true/false)";
            case "items" -> {
                if (type.id.equals("sell") || type.id.equals("store") || type.id.equals("retrieve")) {
                    yield "Item IDs (comma-separated)";
                }
                if (type.id.equals("enchant") || type.id.equals("reforge")) {
                    yield "Item ID=enchantment names; separate entries with semicolons";
                }
                yield "Item ID=quantity; separate entries with semicolons";
            }
            case "mobTypes" -> "Mob type IDs (comma-separated)";
            case "fromLevel" -> "Current minion level";
            case "toLevel" -> "Required minion level";
            case "level" -> type.id.equals("skill") ? "Required skill level (can be decimal)" : "Required level";
            default -> Character.toUpperCase(key.charAt(0)) + key.substring(1);
        };
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            finish();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) finish();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    private enum Kind { STRING, INTEGER, NUMBER, BOOLEAN, STRING_LIST, INTEGER_MAP, LIST_MAP }
    private record Field(String key, String label, Kind kind, boolean optional) {}
}
