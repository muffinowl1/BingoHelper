package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideAdvancedScreen extends WindowScreen {
    private static final List<Input> INPUTS = List.of(
        new Input("bingoRanks", "Bingo ranks (comma-separated)", false),
        new Input("effectiveIn", "Async: effectiveIn (relative steps)", true),
        new Input("effectiveAt", "Async: effectiveAt (absolute step index)", true),
        new Input("entityType", "Async entity: entity type", true),
        new Input("entityLine", "Async entity: line (NONE, NEAREST, ALL)", true),
        new Input("entityPosition", "Async entity: position X,Y,Z (optional)", true),
        new Input("entitySkin", "Async entity: player skin texture value (optional)", true),
        new Input("dwarvenEvent", "Async requirement: Dwarven event", true),
        new Input("skyblockLevel", "Async requirement: SkyBlock level", true),
        new Input("waitSeconds", "Async requirement: wait seconds", true)
    );

    private final Screen parent;
    private final JsonObject step;
    private final GuideEditorUi ui;
    private final Map<String, UITextInput> widgets = new LinkedHashMap<>();
    private String status = "";

    GuideAdvancedScreen(Screen parent, JsonObject step) {
        super(ElementaVersion.V10, true, false);
        this.ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.step = step;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        widgets.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        int inputWidth = Math.min(540, Math.max(120, width - 32));
        int inputX = Math.max(16, (width - inputWidth) / 2);
        int footerHeight = width < 520 ? 94 : 64;
        int viewportHeight = Math.max(60, height - footerHeight - 108);
        ScrollComponent fieldScroll = ui.scroll(null, inputX, 76, inputWidth, viewportHeight);
        UIContainer fieldContent = new UIContainer();
        fieldContent.setX(new PixelConstraint(0));
        fieldContent.setY(new PixelConstraint(0));
        fieldContent.setWidth(new PixelConstraint(inputWidth - 16));
        fieldContent.setHeight(new PixelConstraint(INPUTS.size() * 58));
        fieldScroll.addChild(fieldContent);
        for (int i = 0; i < INPUTS.size(); i++) {
            Input info = INPUTS.get(i);
            int rowY = i * 58;
            ui.text(fieldContent, 8, rowY, inputWidth - 32, info.label, GuideEditorUi.MUTED);
            UITextInput box = ui.textInput(fieldContent, 8, rowY + 22, inputWidth - 32, 28,
                info.label, read(info.key));
            widgets.put(info.key, box);
        }

        ui.text(null, 12, 12, width - 24, "ADVANCED STEP SETTINGS", GuideEditorUi.TEXT);
        ui.text(null, 12, 36, width - 24,
            "effectiveIn is relative; effectiveAt is absolute. If both are set, runtime uses effectiveIn.",
            GuideEditorUi.WARNING);
        boolean compact = width < 520;
        ui.text(null, 12, height - (compact ? 80 : 72), width - 24,
            "Requirements combine together: entity, Dwarven event, SkyBlock level and wait time.",
            GuideEditorUi.MUTED);
        if (!status.isBlank()) ui.text(null, 12, height - (compact ? 60 : 52),
            width - 24, status, GuideEditorUi.DANGER);
        int buttonY = height - 34;
        int buttonWidth = compact ? (width < 360 ? 48 : 68) : 116;
        int gap = compact ? (width < 360 ? 3 : 6) : 6;
        int startX = compact ? (width < 360 ? 4 : 8) : 12;
        String outlinesLabel = compact ? (width < 360 ? "NPC" : "Outlines") : "Entity outlines…";
        String slotsLabel = compact ? "Slots" : "Highlighted slots…";
        String prerequisitesLabel = compact ? (width < 360 ? "Steps" : "Prereq.") : "Prerequisites…";
        ui.button(null, startX, buttonY, buttonWidth, 26, outlinesLabel, () -> {
            if (commit()) Client.MINECRAFT.setScreenAndShow(new GuidePredicateListScreen(this, step, "outlineEntities"));
        });
        ui.button(null, startX + buttonWidth + gap, buttonY, buttonWidth, 26,
            slotsLabel, () -> {
                if (commit()) Client.MINECRAFT.setScreenAndShow(new GuidePredicateListScreen(this, step, "highlightSlots"));
            });
        ui.button(null, startX + (buttonWidth + gap) * 2, buttonY, buttonWidth, 26,
            prerequisitesLabel, () -> {
                if (commit()) Client.MINECRAFT.setScreenAndShow(new GuidePrerequisitesScreen(this, step));
            });
        ui.button(null, width - (compact ? 76 : 104), buttonY,
            compact ? 68 : 96, 26, "Done", this::finish);
    }

    private String read(String key) {
        return switch (key) {
            case "bingoRanks" -> arrayString(step.get("bingoRanks"));
            case "effectiveIn" -> asyncValue("effectiveIn");
            case "effectiveAt" -> asyncValue("effectiveAt");
            case "entityType" -> requirementEntityValue("type");
            case "entityLine" -> requirementEntityValue("line");
            case "entityPosition" -> arrayString(requirementEntityValueElement("position"));
            case "entitySkin" -> requirementEntityValue("skin");
            default -> requirementValue(key);
        };
    }

    private String asyncValue(String key) {
        JsonObject async = object(step.get("async"));
        return string(async == null ? null : async.get(key));
    }

    private String requirementValue(String key) {
        JsonObject requirements = requirements();
        return string(requirements == null ? null : requirements.get(key));
    }

    private String requirementEntityValue(String key) {
        JsonObject entity = entityRequirement();
        return string(entity == null ? null : entity.get(key));
    }

    private com.google.gson.JsonElement requirementEntityValueElement(String key) {
        JsonObject entity = entityRequirement();
        return entity == null ? null : entity.get(key);
    }

    private JsonObject entityRequirement() {
        JsonObject requirements = requirements();
        return requirements == null ? null : object(requirements.get("entity"));
    }

    private JsonObject requirements() {
        JsonObject async = object(step.get("async"));
        return async == null ? null : object(async.get("requirements"));
    }

    private boolean commit() {
        try {
            for (Input input : INPUTS) {
                UITextInput widget = widgets.get(input.key);
                if (widget != null) write(input.key, widget.getText().trim());
            }
            cleanupAsync();
            status = "";
            return true;
        } catch (IllegalArgumentException exception) {
            status = exception.getMessage();
            buildUi();
            return false;
        }
    }

    private void write(String key, String value) {
        if (key.equals("bingoRanks")) {
            if (value.isBlank()) {
                step.remove(key);
                return;
            }
            JsonArray ranks = new JsonArray();
            for (String part : value.split(",")) {
                if (!part.isBlank()) ranks.add(Integer.parseInt(part.trim()));
            }
            step.add(key, ranks);
            return;
        }

        JsonObject async = object(step.get("async"));
        if (async == null) {
            if (value.isBlank()) return;
            async = new JsonObject();
            step.add("async", async);
        }

        if (key.equals("effectiveIn") || key.equals("effectiveAt")) {
            if (value.isBlank()) async.remove(key);
            else async.addProperty(key, Integer.parseInt(value));
            return;
        }

        JsonObject requirements = object(async.get("requirements"));
        boolean entityField = key.startsWith("entity");
        if (entityField) {
            if (requirements == null) {
                if (value.isBlank()) return;
                requirements = new JsonObject();
                async.add("requirements", requirements);
            }
            JsonObject entity = object(requirements.get("entity"));
            if (entity == null) {
                if (value.isBlank()) return;
                entity = new JsonObject();
                requirements.add("entity", entity);
            }
            String property = switch (key) {
                case "entityType" -> "type";
                case "entityLine" -> "line";
                case "entityPosition" -> "position";
                default -> "skin";
            };
            if (value.isBlank()) {
                entity.remove(property);
            } else if (property.equals("position")) {
                String[] coordinates = value.split(",");
                if (coordinates.length != 3) throw new IllegalArgumentException("Entity position requires X,Y,Z.");
                JsonArray position = new JsonArray();
                for (String coordinate : coordinates) position.add(Double.parseDouble(coordinate.trim()));
                entity.add(property, position);
            } else {
                entity.addProperty(property, value);
            }
            if (entity.size() == 0) requirements.remove("entity");
            return;
        }

        if (requirements == null) {
            if (value.isBlank()) return;
            requirements = new JsonObject();
            async.add("requirements", requirements);
        }
        if (value.isBlank()) requirements.remove(key);
        else requirements.addProperty(key, Integer.parseInt(value));
    }

    private void cleanupAsync() {
        JsonObject async = object(step.get("async"));
        if (async == null) return;
        JsonObject requirements = object(async.get("requirements"));
        if (requirements != null && requirements.size() == 0) async.remove("requirements");
        if (async.size() == 0) step.remove("async");
    }

    private void finish() {
        if (!commit()) return;
        Client.MINECRAFT.setScreenAndShow(parent);
        if (parent instanceof GuideEditorScreen editor) editor.rebuild();
        if (parent instanceof GuideStepEditorScreen editor) editor.rebuild();
    }

    @Override
    public void onClose() {
        finish();
    }

    void rebuild() {
        buildUi();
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

    private static JsonObject object(com.google.gson.JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static String string(com.google.gson.JsonElement element) {
        if (element == null || element.isJsonNull()) return "";
        if (element.isJsonArray()) return arrayString(element);
        return element.getAsString();
    }

    private static String arrayString(com.google.gson.JsonElement element) {
        if (element == null || !element.isJsonArray()) return "";
        List<String> values = new ArrayList<>();
        for (var value : element.getAsJsonArray()) values.add(value.getAsString());
        return String.join(", ", values);
    }

    private record Input(String key, String label, boolean optional) {}
}
