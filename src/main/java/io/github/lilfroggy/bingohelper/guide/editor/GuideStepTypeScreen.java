package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.util.function.Consumer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideStepTypeScreen extends WindowScreen {
    private final Screen parent;
    private final Consumer<GuideStepType> onSelect;
    private final GuideEditorUi ui;

    GuideStepTypeScreen(GuideEditorScreen editor) {
        this((Screen) editor, editor::addStep);
    }

    GuideStepTypeScreen(Screen parent, Consumer<GuideStepType> onSelect) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.onSelect = onSelect;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 14, width - 28, "CHOOSE A STEP TYPE", GuideEditorUi.TEXT);
        ui.text(null, 14, 38, width - 28, "Choose what the player needs to do.", GuideEditorUi.MUTED);

        int footer = 46;
        int contentWidth = Math.max(100, width - 40);
        int x = (width - contentWidth) / 2;
        int viewportHeight = Math.max(60, height - 108);
        ScrollComponent scroll = ui.scroll(null, x, 66, contentWidth, viewportHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(contentWidth - 16));
        int columns = contentWidth >= 540 ? 3 : contentWidth >= 360 ? 2 : 1;
        int columnWidth = Math.max(100, (contentWidth - 16 - (columns - 1) * 8) / columns);
        int rows = (GuideStepType.values().length + columns - 1) / columns;
        content.setHeight(new PixelConstraint(rows * 58));
        scroll.addChild(content);
        for (int i = 0; i < GuideStepType.values().length; i++) {
            GuideStepType type = GuideStepType.values()[i];
            int column = i % columns;
            int row = i / columns;
            ui.option(content, 2 + column * (columnWidth + 8), row * 58, columnWidth - 4, 52,
                type.label, type.description, () -> onSelect.accept(type));
        }
        ui.button(null, width - 100, height - footer + 8, 88, 28, "Cancel", this::cancel);
    }

    private void cancel() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    @Override
    public void onClose() {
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
            ui.activateFocused();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }
}
