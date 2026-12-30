package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.guide.ActiveSteps;
import io.github.lilfroggy.bingohelper.guide.Guide;
import io.github.lilfroggy.bingohelper.guide.GuideData;
import io.github.lilfroggy.bingohelper.guide.GuideParser;
import io.github.lilfroggy.bingohelper.guide.GuideSaver;
import io.github.lilfroggy.bingohelper.guide.step.Step;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class GuideLiveUpdater {
    private GuideLiveUpdater() {}

    public static boolean applyDraft(GuideDraft draft, JsonObject project, int previousIndex, int currentIndex) {
        if (draft == null || draft.steps().isEmpty()) return false;
        String guideJson = project == null ? draft.toJson() : GuideProjectStore.exportJson(project, draft);
        GuideData data = GuideParser.toGuideData(guideJson);
        if (data == null) return false;

        int boundedCurrent = Math.max(0, Math.min(currentIndex, data.steps().length - 1));
        JsonArray newSteps = JsonParser.parseString(guideJson).getAsJsonObject()
            .getAsJsonObject("data").getAsJsonArray("steps");
        JsonArray oldSteps = parseOldSteps();

        Map<Integer, Integer> exactMap = findExactStepMappings(oldSteps, newSteps);
        Step[] oldRuntime = Guide.steps == null ? new Step[0] : Guide.steps;
        Map<Integer, Step> preserved = new HashMap<>();

        for (Map.Entry<Integer, Integer> entry : exactMap.entrySet()) {
            int oldIndex = entry.getKey();
            int newIndex = entry.getValue();
            if (oldIndex >= oldRuntime.length) continue;
            Step oldStep = oldRuntime[oldIndex];
            oldStep.index = newIndex;
            data.steps()[newIndex] = oldStep;
            preserved.put(oldIndex, oldStep);
        }

        Client.MINECRAFT.execute(() -> {
            List<Step> active = new ArrayList<>(ActiveSteps.active());
            for (Step oldStep : active) {
                int oldIndex = oldStep.registrationIndex();
                if (!exactMap.containsKey(oldIndex) || !preserved.containsKey(oldIndex)) {
                    ActiveSteps.remove(oldStep);
                }
            }

            Guide.name = data.name();
            Guide.version = data.version();
            Guide.steps = data.steps();
            Guide.raw = data.raw();
            Guide.stepIndex = boundedCurrent;

            if (boundedCurrent >= 0 && boundedCurrent < Guide.steps.length) {
                Step current = Guide.steps[boundedCurrent];
                if (!ActiveSteps.active().contains(current)) ActiveSteps.add(current);
            }
            GuideSaver.saveActiveGuide(data.raw());
            GuideSaver.saveUserProgress();
        });
        return true;
    }

    private static JsonArray parseOldSteps() {
        try {
            if (Guide.raw == null || Guide.raw.isBlank()) return new JsonArray();
            JsonObject old = JsonParser.parseString(Guide.raw).getAsJsonObject();
            return old.getAsJsonObject("data").getAsJsonArray("steps");
        } catch (RuntimeException exception) {
            return new JsonArray();
        }
    }

    private static Map<Integer, Integer> findExactStepMappings(JsonArray oldSteps, JsonArray newSteps) {
        Map<Integer, Integer> result = new HashMap<>();
        boolean[] used = new boolean[newSteps.size()];
        for (int oldIndex = 0; oldIndex < oldSteps.size(); oldIndex++) {
            JsonElement oldElement = oldSteps.get(oldIndex);
            for (int newIndex = 0; newIndex < newSteps.size(); newIndex++) {
                if (used[newIndex]) continue;
                if (oldElement.equals(newSteps.get(newIndex))) {
                    result.put(oldIndex, newIndex);
                    used[newIndex] = true;
                    break;
                }
            }
        }
        return result;
    }
}
