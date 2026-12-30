package io.github.lilfroggy.bingohelper.util;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class DiagnosticExporter {
    private static final DateTimeFormatter FILE_TIME =
        DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");
    private static final int MAX_LOG_BYTES = 100 * 1024;
    private static final int MAX_MODS = 250;

    private DiagnosticExporter() {}

    public record Result(String report, Path file) {}

    public static Result export() {
        try {
            FabricLoader loader = FabricLoader.getInstance();
            Path gameDir = loader.getGameDir().toAbsolutePath().normalize();
            Path outputDir = gameDir.resolve("config/bingohelper/diagnostics");
            Files.createDirectories(outputDir);

            String report = buildReport(loader, gameDir);
            String timestamp = LocalDateTime.now().format(FILE_TIME);
            Path outputFile = outputDir.resolve("diagnostics-" + timestamp + ".txt");
            Files.writeString(outputFile, report, StandardCharsets.UTF_8);
            ClipboardUtils.setClipboard(report);
            return new Result(report, outputFile);
        } catch (Exception exception) {
            Logger.error("Could not export diagnostics", exception);
            return new Result("", null);
        }
    }

    private static String buildReport(FabricLoader loader, Path gameDir) {
        StringBuilder report = new StringBuilder();
        report.append("BingoHelper diagnostics\n");
        report.append("Generated: ").append(LocalDateTime.now()).append('\n');
        report.append("BingoHelper: ").append(modVersion(loader, "bingohelper")).append('\n');
        report.append("Fabric Loader: ").append(modVersion(loader, "fabricloader")).append('\n');
        report.append("Environment: ").append(loader.getEnvironmentType()).append('\n');
        report.append("Java: ").append(System.getProperty("java.version")).append('\n');
        report.append("Java vendor: ").append(System.getProperty("java.vendor")).append('\n');
        report.append("OS: ").append(System.getProperty("os.name")).append(' ')
            .append(System.getProperty("os.version")).append(" / ")
            .append(System.getProperty("os.arch")).append('\n');
        report.append("Game directory: ").append(gameDir).append('\n');

        report.append("\n[Mods]\n");
        List<ModContainer> mods = new ArrayList<>(loader.getAllMods());
        mods.sort(Comparator.comparing(mod -> mod.getMetadata().getId()));
        int modCount = 0;
        for (ModContainer mod : mods) {
            if (modCount++ >= MAX_MODS) break;
            report.append(mod.getMetadata().getId())
                .append(" = ")
                .append(mod.getMetadata().getName())
                .append(" ")
                .append(mod.getMetadata().getVersion())
                .append('\n');
        }

        Path latestLog = gameDir.resolve("logs/latest.log");
        report.append("\n[Relevant latest.log lines]\n");
        String log = readTail(latestLog, MAX_LOG_BYTES);
        if (log.isBlank()) {
            report.append("(latest.log unavailable)\n");
        } else {
            appendRelevantLogLines(report, log);
        }

        appendCrashReports(report, gameDir);
        return report.toString();
    }

    private static String modVersion(FabricLoader loader, String id) {
        return loader.getModContainer(id)
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    }

    private static void appendRelevantLogLines(StringBuilder report, String log) {
        String[] lines = log.split("\\R");
        int added = 0;
        for (String line : lines) {
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("bingohelper")
                || lower.contains(" error")
                || lower.contains("exception")
                || lower.contains("caused by:")
                || lower.contains("[fatal")
                || lower.contains("failed")) {
                report.append(line).append('\n');
                if (++added >= 500) break;
            }
        }
        if (added == 0) {
            report.append("(No BingoHelper or error lines found in the latest log tail)\n");
        }
    }

    private static void appendCrashReports(StringBuilder report, Path gameDir) {
        report.append("\n[Recent crash reports]\n");
        Path crashDir = gameDir.resolve("crash-reports");
        if (!Files.isDirectory(crashDir)) {
            report.append("(none)\n");
            return;
        }

        try (Stream<Path> paths = Files.list(crashDir)) {
            List<Path> reports = paths
                .filter(Files::isRegularFile)
                .sorted(Comparator.comparing(path -> path.getFileName().toString(),
                    Comparator.reverseOrder()))
                .limit(3)
                .toList();
            if (reports.isEmpty()) {
                report.append("(none)\n");
                return;
            }
            for (Path crashReport : reports) {
                report.append('\n').append(crashReport.getFileName()).append('\n');
                String text = readTail(crashReport, MAX_LOG_BYTES);
                if (text.isBlank()) {
                    report.append("(empty)\n");
                } else {
                    report.append(text);
                    if (!text.endsWith("\n")) report.append('\n');
                }
            }
        } catch (Exception exception) {
            report.append("(Could not read crash reports: ")
                .append(exception.getMessage())
                .append(")\n");
        }
    }

    private static String readTail(Path path, int maxBytes) {
        if (!Files.isRegularFile(path)) return "";
        try {
            byte[] all = Files.readAllBytes(path);
            int start = Math.max(0, all.length - maxBytes);
            return new String(all, start, all.length - start, StandardCharsets.UTF_8);
        } catch (Exception exception) {
            return "";
        }
    }
}
