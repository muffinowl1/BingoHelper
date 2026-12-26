package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record GuideStartPlan(String guideJson, int startIndex, List<String> errors) {
    private static final Pattern STEP_ERROR = Pattern.compile("(?:data\\.)?steps\\[(\\d+)]");

    static GuideStartPlan create(JsonObject project, GuideDraft draft, int selectedIndex) {
        if (selectedIndex < 0 || selectedIndex >= draft.steps().size()) {
            return new GuideStartPlan("", -1, List.of("Select a valid step to start from."));
        }
        String guideJson = project == null ? draft.toJson() : GuideProjectStore.exportJson(project, draft);
        int startIndex = GuideProjectStore.doTogetherStartIndex(project, draft, selectedIndex);
        return new GuideStartPlan(guideJson, startIndex, GuideDraftStore.validationErrors(guideJson));
    }

    boolean canStart() {
        return errors.isEmpty();
    }

    static int invalidStepIndex(String error, int stepCount) {
        if (error == null) return -1;
        Matcher matcher = STEP_ERROR.matcher(error);
        if (!matcher.find()) return -1;
        try {
            int index = Integer.parseInt(matcher.group(1));
            return index >= 0 && index < stepCount ? index : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
