package io.github.lilfroggy.bingohelper.guide.editor;

import com.mojang.blaze3d.platform.InputConstants;

final class GuideEditorShortcuts {
    private GuideEditorShortcuts() {}

    static Action actionFor(int keyCode, int modifierFlags) {
        boolean control = (modifierFlags & InputConstants.MOD_CONTROL) != 0;
        boolean shift = (modifierFlags & InputConstants.MOD_SHIFT) != 0;
        boolean alt = (modifierFlags & InputConstants.MOD_ALT) != 0;
        if (control && shift && keyCode == InputConstants.KEY_F) return Action.OPEN_FOLDERS;
        if (control && shift && keyCode == InputConstants.KEY_I) return Action.OPEN_QUICK_ACTIONS;
        if (control && keyCode == InputConstants.KEY_K) return Action.ADD_STEP;
        if (control && keyCode == InputConstants.KEY_F) return Action.FOCUS_SEARCH;
        if (control && keyCode == InputConstants.KEY_Z) return shift ? Action.REDO : Action.UNDO;
        if (control && keyCode == InputConstants.KEY_Y) return Action.REDO;
        if (control && keyCode == InputConstants.KEY_S) return Action.SAVE;
        if (control && keyCode == InputConstants.KEY_D) return Action.DUPLICATE;
        if (control && keyCode == InputConstants.KEY_C) return Action.COPY;
        if (control && keyCode == InputConstants.KEY_V) return Action.PASTE;
        if (control && keyCode == InputConstants.KEY_A) return Action.SELECT_ALL;
        if (control && keyCode == InputConstants.KEY_G) return Action.DO_TOGETHER;
        if (alt && keyCode == InputConstants.KEY_UP) return Action.MOVE_UP;
        if (alt && keyCode == InputConstants.KEY_DOWN) return Action.MOVE_DOWN;
        if (keyCode == InputConstants.KEY_DELETE) return Action.DELETE;
        return null;
    }

    enum Action {
        OPEN_FOLDERS, OPEN_QUICK_ACTIONS, ADD_STEP, FOCUS_SEARCH, UNDO, REDO, SAVE,
        DUPLICATE, COPY, PASTE, SELECT_ALL, DO_TOGETHER, MOVE_UP, MOVE_DOWN, DELETE
    }
}
