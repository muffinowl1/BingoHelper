package io.github.lilfroggy.bingohelper.guide.editor;

import java.util.LinkedHashSet;
import java.util.Set;

/** Pure click-selection rules for the step tree: click, Shift+click range, Ctrl+click toggle. */
final class StepSelection {
    enum Mode { SINGLE, RANGE, TOGGLE }

    /** {@code primary} is the step whose details are shown; {@code anchor} is where ranges start. */
    record State(Set<Integer> selected, int primary, int anchor) {}

    private StepSelection() {}

    static State click(Set<Integer> selected, int primary, int anchor, int index, Mode mode, int stepCount) {
        if (index < 0 || index >= stepCount) return new State(new LinkedHashSet<>(selected), primary, anchor);
        Set<Integer> next = new LinkedHashSet<>();
        if (mode == Mode.RANGE && anchor >= 0 && anchor < stepCount) {
            for (int i = Math.min(anchor, index); i <= Math.max(anchor, index); i++) next.add(i);
            return new State(next, index, anchor);
        }
        if (mode == Mode.TOGGLE) {
            next.addAll(selected);
            if (next.remove(index)) {
                int remainingPrimary = next.stream().mapToInt(Integer::intValue).max().orElse(-1);
                int remainingAnchor = next.contains(anchor) ? anchor : remainingPrimary;
                return new State(next, remainingPrimary, remainingAnchor);
            }
            next.add(index);
            return new State(next, index, index);
        }
        next.add(index);
        return new State(next, index, index);
    }
}
