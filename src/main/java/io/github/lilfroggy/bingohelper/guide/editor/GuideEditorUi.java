package io.github.lilfroggy.bingohelper.guide.editor;

import gg.essential.elementa.components.ScrollComponent;
import gg.essential.elementa.components.UIBlock;
import gg.essential.elementa.components.Window;
import gg.essential.elementa.components.UIContainer;
import gg.essential.elementa.components.UIText;
import gg.essential.elementa.components.input.UITextInput;
import gg.essential.elementa.components.input.UIMultilineTextInput;
import gg.essential.elementa.constraints.CenterConstraint;
import gg.essential.elementa.constraints.PixelConstraint;
import gg.essential.elementa.UIComponent;
import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class GuideEditorUi {
    static final Color BACKGROUND = new Color(0x14, 0x19, 0x22);
    static final Color SURFACE = new Color(0x1B, 0x22, 0x2E);
    static final Color INPUT = new Color(0x0F, 0x13, 0x1A);
    static final Color BUTTON = new Color(0x23, 0x2A, 0x36);
    static final Color SELECTED = new Color(0x2F, 0x44, 0x70);
    static final Color ACCENT = new Color(0x5B, 0x8C, 0xFF);
    static final Color TEXT = new Color(0xE7, 0xEC, 0xF5);
    static final Color MUTED = new Color(0x9A, 0xA6, 0xBA);
    static final Color GOOD = new Color(0x7D, 0xDC, 0x91);
    static final Color WARNING = new Color(0xF1, 0xC2, 0x67);
    static final Color DANGER = new Color(0xEF, 0x7B, 0x7B);

    /** Every selected tree row, and the extra-bright primary row whose details are shown. */
    static final Color SELECTION = new Color(0x2E, 0x56, 0xA6);
    static final Color SELECTION_PRIMARY = new Color(0x3F, 0x6B, 0xC9);
    static final Color SELECTION_EDGE = new Color(0xA8, 0xC8, 0xFF);

    static final int TEXT_HEIGHT = 9;

    /** Vertical positions of a stack of equally sized buttons and the bottom of the whole stack. */
    record StackedLayout(int[] ys, int bottom) {}

    /**
     * Lays out {@code count} items of {@code itemHeight} from {@code top}. The returned bottom (plus
     * trailing gap) is what a parent container must be sized to: Elementa only delivers clicks to a
     * child that lies inside its parent's bounds, so a parent shorter than its buttons makes them dead.
     */
    static StackedLayout stackedLayout(int top, int itemHeight, int gap, int count) {
        int[] ys = new int[count];
        int y = top;
        for (int i = 0; i < count; i++) {
            ys[i] = y;
            y += itemHeight + gap;
        }
        return new StackedLayout(ys, count == 0 ? top : y);
    }

    private final Window window;
    private final List<UIComponent> roots = new ArrayList<>();
    private final List<UIComponent> keyboardTargets = new ArrayList<>();
    private final Map<UIComponent, Runnable> keyboardActions = new IdentityHashMap<>();
    private final Map<UIBlock, Color> buttonColors = new IdentityHashMap<>();
    private UIComponent keyboardFocus;

    GuideEditorUi(Window window) {
        this.window = window;
    }

    void clear() {
        window.unfocus();
        for (UIComponent root : new ArrayList<>(roots)) window.removeChild(root);
        roots.clear();
        keyboardTargets.clear();
        keyboardActions.clear();
        buttonColors.clear();
        keyboardFocus = null;
    }

    UIBlock panel(UIComponent parent, int x, int y, int width, int height, Color color) {
        UIBlock block = new UIBlock(color);
        place(parent, block, x, y, width, height);
        return block;
    }

    UIBlock button(UIComponent parent, int x, int y, int width, int height, String label, Runnable action) {
        int buttonWidth = buttonWidth(label, width);
        int buttonHeight = buttonHeight(height);
        UIBlock block = panel(parent, x, y, buttonWidth, buttonHeight, BUTTON);
        UIText labelText = text(block, 0, 0, buttonWidth, label, TEXT);
        labelText.setX(new CenterConstraint());
        labelText.setY(new CenterConstraint());
        registerButton(block, action);
        return block;
    }

    UIBlock box(UIComponent parent, int x, int y, int width, int height, String label,
                Color color, Runnable action) {
        UIBlock block = panel(parent, x, y, width, height, color);
        UIText labelText = text(block, 8, 0, width - 16, label, TEXT);
        labelText.setX(new CenterConstraint());
        labelText.setY(new CenterConstraint());
        registerButton(block, color, action);
        return block;
    }

    int buttonWidth(String label, int minimumWidth) {
        return Math.max(minimumWidth, textWidth(label) + 16);
    }

    int buttonHeight(int requestedHeight) {
        return Math.max(20, requestedHeight);
    }

    int textWidth(String value) {
        UIText measured = new UIText(value);
        measured.setTextScale(new PixelConstraint(1));
        return (int) Math.ceil(measured.getTextWidth());
    }

    String fitText(String value, int maximumWidth) {
        if (textWidth(value) <= maximumWidth) return value;
        if (textWidth("...") > maximumWidth) return "...";
        int low = 0;
        int high = value.codePointCount(0, value.length());
        while (low < high) {
            int middle = (low + high + 1) / 2;
            int end = value.offsetByCodePoints(0, middle);
            if (textWidth(value.substring(0, end) + "...") <= maximumWidth) low = middle;
            else high = middle - 1;
        }
        return value.substring(0, value.offsetByCodePoints(0, low)) + "...";
    }

    UIBlock option(UIComponent parent, int x, int y, int width, int height,
                   String label, String description, Runnable action) {
        return option(parent, x, y, width, height, label, description, BUTTON, action);
    }

    UIBlock option(UIComponent parent, int x, int y, int width, int height,
                   String label, String description, Color color, Runnable action) {
        UIBlock block = panel(parent, x, y, width, height, color);
        text(block, 9, 5, width - 18, label, TEXT);
        text(block, 9, 24, width - 18, description, MUTED);
        registerButton(block, color, action);
        return block;
    }

    private void registerButton(UIBlock block, Runnable action) {
        registerButton(block, BUTTON, action);
    }

    private void registerButton(UIBlock block, Color color, Runnable action) {
        buttonColors.put(block, color);
        keyboardTargets.add(block);
        keyboardActions.put(block, action);
        block.onMouseClickConsumer(event -> {
            focus(block);
            action.run();
        });
    }

    UIText text(UIComponent parent, int x, int y, int width, String value, Color color) {
        UIText text = new UIText(value);
        text.setColor(color);
        text.setTextScale(new PixelConstraint(1));
        text.setX(new PixelConstraint(x));
        text.setY(new PixelConstraint(y));
        if (parent == null) addRoot(text);
        else parent.addChild(text);
        return text;
    }

    UITextInput textInput(UIComponent parent, int x, int y, int width, int height,
                          String placeholder, String value) {
        UIBlock background = panel(parent, x, y, width, Math.max(20, height), INPUT);
        UITextInput input = new UITextInput(placeholder, true, TEXT, ACCENT, false, MUTED,
            Color.WHITE, ACCENT);
        input.setText(value);
        input.setTextScale(new PixelConstraint(1));
        input.setTextScale(new PixelConstraint(1));
        input.setX(new PixelConstraint(6));
        // Elementa draws single-line input text at the top of the component box, so the box is
        // exactly one text line tall and centered in the background to center the text itself.
        input.setY(new CenterConstraint());
        input.setWidth(new PixelConstraint(Math.max(20, width - 12)));
        input.setHeight(new PixelConstraint(TEXT_HEIGHT));
        background.addChild(input);
        keyboardTargets.add(input);
        input.onMouseClickConsumer(event -> focus(input));
        background.onMouseClickConsumer(event -> focus(input));
        return input;
    }

    UIMultilineTextInput multilineTextInput(UIComponent parent, int x, int y, int width, int height,
                                            String placeholder, String value) {
        UIBlock background = panel(parent, x, y, width, height, INPUT);
        UIMultilineTextInput input = new UIMultilineTextInput(placeholder, true, TEXT, ACCENT, false, MUTED,
            Color.WHITE, ACCENT);
        input.setText(value);
        input.setTextScale(new PixelConstraint(1));
        input.setTextScale(new PixelConstraint(1));
        input.setX(new PixelConstraint(6));
        input.setY(new PixelConstraint(4));
        input.setWidth(new PixelConstraint(Math.max(20, width - 12)));
        input.setHeight(new PixelConstraint(Math.max(20, height - 8)));
        background.addChild(input);
        keyboardTargets.add(input);
        input.onMouseClickConsumer(event -> focus(input));
        return input;
    }

    void focusNext(boolean backwards) {
        if (keyboardTargets.isEmpty()) return;
        int current = keyboardTargets.indexOf(window.getFocusedComponent());
        int step = backwards ? -1 : 1;
        int next = Math.floorMod(current + step, keyboardTargets.size());
        focus(keyboardTargets.get(next));
    }

    boolean activateFocused() {
        Runnable action = keyboardActions.get(window.getFocusedComponent());
        if (action == null) return false;
        action.run();
        return true;
    }

    void focusComponent(UIComponent component) {
        if (keyboardTargets.contains(component)) focus(component);
    }

    private void focus(UIComponent component) {
        if (keyboardFocus instanceof UIBlock previous && buttonColors.containsKey(previous)) {
            previous.setColor(buttonColors.get(previous));
        }
        keyboardFocus = component;
        window.focus(component);
        if (component instanceof UIBlock button && buttonColors.containsKey(button)) {
            button.setColor(SELECTED);
        }
    }

    UIContainer container(UIComponent parent, int x, int y, int width, int height) {
        UIContainer container = new UIContainer();
        place(parent, container, x, y, width, height);
        return container;
    }

    ScrollComponent scroll(UIComponent parent, int x, int y, int width, int height) {
        ScrollComponent scroll = new ScrollComponent("", 6f, MUTED, false, true);
        place(parent, scroll, x, y, width, height);
        return scroll;
    }

    void addRoot(UIComponent component) {
        window.addChild(component);
        roots.add(component);
    }

    private void place(UIComponent parent, UIComponent component, int x, int y, int width, int height) {
        component.setX(new PixelConstraint(x));
        component.setY(new PixelConstraint(y));
        component.setWidth(new PixelConstraint(width));
        component.setHeight(new PixelConstraint(height));
        if (parent == null) addRoot(component);
        else parent.addChild(component);
    }
}
