package io.github.lilfroggy.bingohelper.guide;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import io.github.lilfroggy.bingohelper.util.FileLib;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class GuideSaver {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final String LATEST_SAVE_PATH = "config/bingohelper/guides/latest.json";
    public static final String ACTIVE_SAVE_PATH = "config/bingohelper/guides/active.json";
    public static final String PREVIOUS_SAVE_PATH = "config/bingohelper/guides/previous.json";

    public static void saveActiveGuide(String guide) {
        saveGuide(guide, ACTIVE_SAVE_PATH);
    }

    public static void saveLatestGuide(String guide) {
        saveGuide(guide, LATEST_SAVE_PATH);
    }

    public static void savePreviousGuide(String guide, int stepIndex) throws IOException {
        JsonObject saved = JsonParser.parseString(guide).getAsJsonObject();
        saved.getAsJsonObject("data").addProperty("stepIndex", stepIndex);
        Path path = Path.of(PREVIOUS_SAVE_PATH);
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(saved));
    }

    public static String loadPreviousGuide() throws IOException {
        Path path = Path.of(PREVIOUS_SAVE_PATH);
        return Files.exists(path) ? Files.readString(path) : null;
    }

    public static boolean hasPreviousGuide() {
        return Files.exists(Path.of(PREVIOUS_SAVE_PATH));
    }

    private static void saveGuide(String guide, String path) {
        FileLib.write(path, GSON.toJson(JsonParser.parseString(guide)));
    }

    public static void saveUserProgress() {
        ActiveSteps.save();
    }
}