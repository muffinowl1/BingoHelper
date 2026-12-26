package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import io.github.lilfroggy.bingohelper.guide.GuideValidator;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class GuideDraftStore {
    public static final Path DRAFT_DIRECTORY = Path.of("config", "bingohelper", "guides", "drafts");
    private static final Pattern SAFE_NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,79}");

    private GuideDraftStore() {}

    public static List<Path> list() throws IOException {
        return list(DRAFT_DIRECTORY);
    }

    public static List<Path> list(Path directory) throws IOException {
        Files.createDirectories(directory);
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().endsWith(".json"))
                .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                .toList();
        }
    }

    public static List<Path> matchingGuideName(Path directory, String guideName) throws IOException {
        List<Path> matches = new ArrayList<>();
        for (Path file : latestFirst(directory)) {
            GuideDraft draft = load(directory, file);
            if (draft.name().equalsIgnoreCase(guideName)) matches.add(file);
        }
        return List.copyOf(matches);
    }

    public static Optional<ActiveGuideMatch> findActiveGuideMatch(Path draftDirectory, Path projectDirectory,
                                                                   GuideDraft activeDraft) throws IOException {
        String activeHash = GuideProjectStore.activeGuideHash(activeDraft);
        ActiveGuideMatch latestByName = null;
        for (Path candidate : latestFirst(draftDirectory)) {
            GuideDraft candidateDraft = load(draftDirectory, candidate);
            JsonObject candidateProject = GuideProjectStore.load(projectDirectory,
                candidate.getFileName().toString(), candidateDraft);
            String savedHash = GuideProjectStore.activeGuideHash(candidateProject);
            ActiveGuideMatch match = new ActiveGuideMatch(candidate, candidateDraft, candidateProject,
                savedHash != null && !savedHash.equals(activeHash));
            if (activeHash.equals(savedHash)) return Optional.of(match);
            if (latestByName == null && candidateDraft.name().equalsIgnoreCase(activeDraft.name())) {
                latestByName = match;
            }
        }
        if (latestByName != null) return Optional.of(latestByName);
        return Optional.empty();
    }

    private static List<Path> latestFirst(Path directory) throws IOException {
        List<ModifiedDraft> files = new ArrayList<>();
        for (Path file : list(directory)) {
            files.add(new ModifiedDraft(file, Files.getLastModifiedTime(file).toMillis()));
        }
        return files.stream()
            .sorted(Comparator.comparingLong(ModifiedDraft::modified).reversed()
                .thenComparing(match -> match.path().getFileName().toString()))
            .map(ModifiedDraft::path)
            .toList();
    }

    public static GuideDraft load(Path file) throws IOException {
        return load(DRAFT_DIRECTORY, file);
    }

    public static GuideDraft load(Path directory, Path file) throws IOException {
        Path safe = resolve(directory, file.getFileName().toString());
        return GuideDraft.parse(Files.readString(safe));
    }

    /** Returns a draft filename that does not exist yet, so a new draft never replaces an old one. */
    public static String uniqueFileName(Path directory, String baseName) {
        String candidate = baseName + ".json";
        int suffix = 1;
        while (Files.exists(resolve(directory, candidate))) {
            candidate = baseName + "-" + suffix++ + ".json";
        }
        return candidate;
    }

    public static Path save(String fileName, GuideDraft draft) throws IOException {
        return save(DRAFT_DIRECTORY, fileName, draft);
    }

    public static Path saveNewUnique(Path directory, String baseName, GuideDraft draft) throws IOException {
        while (true) {
            String candidate = uniqueFileName(directory, baseName);
            try {
                return saveNew(directory, candidate, draft);
            } catch (FileAlreadyExistsException ignored) {
                // Another writer claimed this candidate; choose the next available suffix.
            }
        }
    }

    public static Path saveNew(Path directory, String fileName, GuideDraft draft) throws IOException {
        Path target = resolve(directory, fileName);
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".draft-", ".tmp");
        try {
            Files.writeString(temporary, draft.toJson());
            return Files.move(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static Path save(Path directory, String fileName, GuideDraft draft) throws IOException {
        Path target = resolve(directory, fileName);
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".draft-", ".tmp");
        try {
            Files.writeString(temporary, draft.toJson());
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        return target;
    }

    public static void delete(String fileName) throws IOException {
        Files.deleteIfExists(resolve(fileName));
    }

    public static Path resolve(String fileName) {
        return resolve(DRAFT_DIRECTORY, fileName);
    }

    public static Path resolve(Path draftDirectory, String fileName) {
        String base = fileName.endsWith(".json") ? fileName.substring(0, fileName.length() - 5) : fileName;
        String safe = base.toLowerCase(Locale.ROOT);
        if (!SAFE_NAME.matcher(safe).matches()) {
            throw new IllegalArgumentException("Use a filename with letters, numbers, dots, dashes, or underscores.");
        }
        Path directory = draftDirectory.toAbsolutePath().normalize();
        Path result = directory.resolve(safe + ".json").normalize();
        if (!result.getParent().equals(directory)) {
            throw new IllegalArgumentException("Draft filename is outside the drafts folder.");
        }
        return result;
    }

    public static List<String> validate(String guide) {
        return GuideValidator.validateGuide(guide);
    }

    public static List<String> validationErrors(String guide) {
        if (guide == null || guide.isBlank()) return List.of("Guide content is empty.");
        return GuideValidator.validateGuide(guide);
    }

    private record ModifiedDraft(Path path, long modified) {}

    public record ActiveGuideMatch(Path path, GuideDraft draft, JsonObject project, boolean changed) {}
}
