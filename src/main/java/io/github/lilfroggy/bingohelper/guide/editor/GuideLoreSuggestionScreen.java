package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.ElementaVersion;
import gg.essential.elementa.WindowScreen;
import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.universal.UKeyboard;
import io.github.lilfroggy.bingohelper.Client;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;

final class GuideLoreSuggestionScreen extends WindowScreen {
    private final Screen parent;
    private final String itemId;
    private final List<String> lore;
    private final Consumer<String> choose;
    private final GuideEditorUi ui;
    private UITextInput searchField;
    private String query = "";
    private List<String> matches = List.of();

    GuideLoreSuggestionScreen(Screen parent, String itemId, List<String> lore, Consumer<String> choose) {
        super(ElementaVersion.V10, true, false);
        ui = new GuideEditorUi(getWindow());
        this.parent = parent;
        this.itemId = itemId;
        this.lore = lore;
        this.choose = choose;
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        buildUi();
    }

    private void buildUi() {
        ui.clear();
        ui.panel(null, 0, 0, width, height, GuideEditorUi.BACKGROUND);
        ui.text(null, 14, 12, width - 28, "NEU LORE · " + itemId, GuideEditorUi.TEXT);
        ui.text(null, 14, 36, width - 28, "Choose exact runtime-matched text.", GuideEditorUi.MUTED);
        searchField = ui.textInput(null, 12, 62, width - 24, 28,
            "Search lore and enchantment phrases", query);
        ui.focusComponent(searchField);
        String needle = query.trim().toLowerCase(Locale.ROOT);
        matches = lore.stream().filter(line -> line.toLowerCase(Locale.ROOT).contains(needle)).toList();
        int listHeight = Math.max(60, height - 138);
        ScrollComponent scroll = ui.scroll(null, 12, 98, width - 24, listHeight);
        UIContainer content = new UIContainer();
        content.setX(new PixelConstraint(0));
        content.setY(new PixelConstraint(0));
        content.setWidth(new PixelConstraint(width - 40));
        content.setHeight(new PixelConstraint(Math.max(1, matches.size() * 40)));
        scroll.addChild(content);
        for (int i = 0; i < matches.size(); i++) {
            String value = matches.get(i);
            ui.button(content, 2, i * 40, width - 50, 36, value, () -> {
                choose.accept(value);
                close();
            });
        }
        if (matches.isEmpty()) ui.text(null, 16, 106, width - 32,
            lore.isEmpty() ? "No cached lore for this item." : "No matching lore lines.", GuideEditorUi.MUTED);
        ui.button(null, width - 92, height - 34, 80, 26, "Done", this::close);
    }

    private void close() {
        Client.MINECRAFT.setScreenAndShow(parent);
    }

    @Override
    public void onClose() {
        close();
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            close();
            return;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            ui.focusNext(Client.MINECRAFT.hasShiftDown());
            return;
        }
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            if (!ui.activateFocused() && !matches.isEmpty()) {
                choose.accept(matches.get(0));
                close();
            }
            return;
        }
        String oldQuery = searchField == null ? "" : searchField.getText();
        super.onKeyPressed(keyCode, typedChar, modifiers);
        String nextQuery = searchField == null ? "" : searchField.getText();
        if (!oldQuery.equals(nextQuery)) {
            query = nextQuery;
            buildUi();
            ui.focusComponent(searchField);
        }
    }
}
