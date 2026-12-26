package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Stores reusable editor notes separately from guide drafts and exported guide JSON. */
public final class SavedNoteStore {
    public static final Path DIRECTORY = Path.of("config", "bingohelper", "guides", "editor");
    public static final Path FILE = DIRECTORY.resolve("saved-notes.json");
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_NAME_LENGTH = 48;

    private final Path file;

    public SavedNoteStore() {
        this(FILE);
    }

    SavedNoteStore(Path file) {
        this.file = file;
    }

    public List<SavedNote> list() throws IOException {
        JsonArray notes = read().getAsJsonArray("notes");
        List<SavedNote> result = new ArrayList<>();
        for (JsonElement element : notes) {
            JsonObject note = element.getAsJsonObject();
            result.add(new SavedNote(note.get("id").getAsString(), note.get("name").getAsString(),
                note.get("text").getAsString()));
        }
        return List.copyOf(result);
    }

    public SavedNote save(String name, String text) throws IOException {
        String normalizedName = validateName(name);
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Enter note text before saving it.");
        JsonObject document = read();
        JsonObject saved = new JsonObject();
        saved.addProperty("id", UUID.randomUUID().toString());
        saved.addProperty("name", normalizedName);
        saved.addProperty("text", text);
        document.getAsJsonArray("notes").add(saved);
        write(document);
        return toSavedNote(saved);
    }

    public SavedNote rename(String id, String name) throws IOException {
        String normalizedName = validateName(name);
        JsonObject document = read();
        JsonObject saved = find(document, id);
        saved.addProperty("name", normalizedName);
        write(document);
        return toSavedNote(saved);
    }

    public void delete(String id) throws IOException {
        JsonObject document = read();
        JsonArray notes = document.getAsJsonArray("notes");
        for (int i = 0; i < notes.size(); i++) {
            if (notes.get(i).getAsJsonObject().get("id").getAsString().equals(id)) {
                notes.remove(i);
                write(document);
                return;
            }
        }
        throw new IOException("The saved note no longer exists.");
    }

    private JsonObject read() throws IOException {
        if (!Files.exists(file)) {
            JsonObject empty = new JsonObject();
            empty.addProperty("formatVersion", FORMAT_VERSION);
            empty.add("notes", new JsonArray());
            return empty;
        }
        final JsonObject document;
        try {
            document = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (RuntimeException exception) {
            throw new IOException("The saved notes file is malformed.", exception);
        }
        if (!document.has("formatVersion") || !document.get("formatVersion").isJsonPrimitive() ||
            document.get("formatVersion").getAsInt() != FORMAT_VERSION ||
            !document.has("notes") || !document.get("notes").isJsonArray()) {
            throw new IOException("The saved notes file has an unsupported format.");
        }
        Set<String> ids = new HashSet<>();
        for (JsonElement element : document.getAsJsonArray("notes")) {
            if (!element.isJsonObject()) throw new IOException("A saved note entry is malformed.");
            JsonObject note = element.getAsJsonObject();
            if (!stringProperty(note, "id") || !stringProperty(note, "name") ||
                !stringProperty(note, "text") || note.get("id").getAsString().isBlank() ||
                !ids.add(note.get("id").getAsString())) {
                throw new IOException("A saved note entry is malformed.");
            }
            validateStoredName(note.get("name").getAsString());
            if (note.get("text").getAsString().isBlank()) {
                throw new IOException("A saved note cannot have empty text.");
            }
        }
        return document;
    }

    private void write(JsonObject document) throws IOException {
        Path absoluteFile = file.toAbsolutePath().normalize();
        Path parent = absoluteFile.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, ".saved-notes-", ".tmp");
        try {
            Files.writeString(temporary, document.toString());
            try {
                Files.move(temporary, absoluteFile, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, absoluteFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static JsonObject find(JsonObject document, String id) throws IOException {
        for (JsonElement element : document.getAsJsonArray("notes")) {
            JsonObject note = element.getAsJsonObject();
            if (note.get("id").getAsString().equals(id)) return note;
        }
        throw new IOException("The saved note no longer exists.");
    }

    private static SavedNote toSavedNote(JsonObject note) {
        return new SavedNote(note.get("id").getAsString(), note.get("name").getAsString(),
            note.get("text").getAsString());
    }

    private static String validateName(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty() || normalized.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Enter a short name of 1 to 48 characters.");
        }
        return normalized;
    }

    private static void validateStoredName(String name) throws IOException {
        if (name.isBlank() || name.length() > MAX_NAME_LENGTH || !name.equals(name.trim())) {
            throw new IOException("A saved note name is invalid.");
        }
    }

    private static boolean stringProperty(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() && object.getAsJsonPrimitive(key).isString();
    }

    public record SavedNote(String id, String name, String text) {}
}
