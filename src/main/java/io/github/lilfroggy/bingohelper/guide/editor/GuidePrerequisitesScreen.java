package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuidePrerequisitesScreen extends WindowScreen {
    private final Screen parent;
    private final JsonObject step;
    private final GuideEditorUi ui;
    private int selected = -1;

    GuidePrerequisitesScreen(Screen parent, JsonObject step) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.step = step;
        if (prerequisites().size() > 0) selected = 0;
    }

    private JsonArray prerequisites() {
        if (!step.has("prerequisites") || !step.get("prerequisites").isJsonArray()) return new JsonArray();
        return step.getAsJsonArray("prerequisites");
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 14, width - 28, "PREREQUISITE STEPS", GuideEditorUi.TEXT);
        ui.text(null, 14, 38, width - 28,
            "Nested steps must complete before this step becomes available.", GuideEditorUi.MUTED);
        int contentWidth = Math.max(100, Math.min(620, width - 32));
        int x = (width - contentWidth) / 2;
        int listHeight = Math.max(60, height - 108);
        ScrollComponent scroll = ui.scroll(null, x, 66, contentWidth, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(contentWidth - 16));
        content.setHeight(new PixelConstraint(Math.max(1, prerequisites().size() * 52)));
        scroll.addChild(content);
        for (int i = 0; i < prerequisites().size(); i++) {
            int index = i;
            JsonObject item = prerequisites().get(i).getAsJsonObject();
            String type = item.has("type") ? item.get("type").getAsString() : "unknown";
            GuideStepType definition = GuideStepType.fromId(type);
            String label = definition == null ? type : definition.label;
            String instruction = item.has("instruction") ? item.get("instruction").getAsString() : "";
            ui.option(content, 2, i * 52, contentWidth - 34, 46,
                (i + 1) + ". " + label,
                instruction.isBlank() ? "No instruction text yet." : instruction.replace('\n', ' '),
                () -> { selected = index; buildUi(); });
        }
        if (prerequisites().isEmpty()) ui.text(null, x, 74, contentWidth,
            "No prerequisite steps have been added.", GuideEditorUi.MUTED);
        int buttonWidth = Math.max(54, (width - 32 - 24) / 5);
        int buttonX = (width - (buttonWidth * 5 + 24)) / 2;
        int y = height - 34;
        ui.button(null, buttonX, y, buttonWidth, 26, "Add", this::addStepType);
        ui.button(null, buttonX + buttonWidth + 6, y, buttonWidth, 26, "Edit", this::edit);
        ui.button(null, buttonX + (buttonWidth + 6) * 2, y, buttonWidth, 26, "Remove", this::remove);
        ui.button(null, buttonX + (buttonWidth + 6) * 3, y, buttonWidth, 26, "Up", () -> move(-1));
        ui.button(null, buttonX + (buttonWidth + 6) * 4, y, buttonWidth, 26, "Down", () -> move(1));
        ui.button(null, width - 92, 12, 80, 26, "Done", this::finish);
    }

    private void addStepType() {
        Client.MINECRAFT.setScreenAndShow(new GuideStepTypeScreen(this, this::addStep));
    }

    private void addStep(GuideStepType type) {
        JsonArray list = prerequisites();
        int index = selected < 0 ? list.size() : selected + 1;
        JsonObject nested = type.createStep();
        JsonArray result = new JsonArray();
        for (int i = 0; i <= list.size(); i++) {
            if (i == index) result.add(nested);
            if (i < list.size()) result.add(list.get(i));
        }
        step.add("prerequisites", result);
        selected = index;
        Client.MINECRAFT.setScreenAndShow(
            new GuideInWorldStepEditorScreen(this, nested, this::buildUi));
    }

    private void edit() {
        if (!validSelection()) return;
        JsonObject nested = prerequisites().get(selected).getAsJsonObject();
        Client.MINECRAFT.setScreenAndShow(
            new GuideInWorldStepEditorScreen(this, nested, this::buildUi));
    }

    private void remove() {
        if (!validSelection()) return;
        prerequisites().remove(selected);
        if (prerequisites().size() == 0) step.remove("prerequisites");
        selected = prerequisites().size() == 0 ? -1 : Math.min(selected, prerequisites().size() - 1);
        buildUi();
    }

    private void move(int delta) {
        int target = selected + delta;
        JsonArray old = prerequisites();
        if (!validSelection() || target < 0 || target >= old.size()) return;
        JsonObject moving = old.get(selected).getAsJsonObject();
        JsonArray reordered = new JsonArray();
        for (int i = 0; i < old.size(); i++) {
            if (i == selected) continue;
            if (reordered.size() == target) reordered.add(moving);
            reordered.add(old.get(i));
        }
        if (target >= reordered.size()) reordered.add(moving);
        step.add("prerequisites", reordered);
        selected = target;
        buildUi();
    }

    private void finish() {
        if (prerequisites().size() == 0) step.remove("prerequisites");
        Client.MINECRAFT.setScreenAndShow(parent);
        if (parent instanceof GuideAdvancedScreen advanced) advanced.rebuild();
        else if (parent instanceof GuideEditorScreen editor) editor.rebuild();
    }

    @Override
    public void onClose() {
        finish();
    }

    private boolean validSelection() {
        return selected >= 0 && selected < prerequisites().size();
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
        if (keyCode == InputConstants.KEY_UP) {
            move(-1);
            return;
        }
        if (keyCode == InputConstants.KEY_DOWN) {
            move(1);
            return;
        }
        if (keyCode == InputConstants.KEY_DELETE) {
            remove();
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused()) edit();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
