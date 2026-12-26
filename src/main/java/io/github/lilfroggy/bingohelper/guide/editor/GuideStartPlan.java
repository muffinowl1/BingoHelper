package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import java.util.List;

record GuideStartPlan(String guideJson, int startIndex, List<String> errors) {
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
}
