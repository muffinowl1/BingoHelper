package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Caches NEU item names for editor search without using names as runtime identifiers. */
public final class ItemCatalogStore {
    public static final Path CACHE_FILE = Path.of("config", "bingohelper", "guides", "items.json");
    public static final Path LOCAL_NEU_ITEMS = Path.of("config", "notenoughupdates", "repo", "items");
    private static final Path DOWNLOADED_NEU_ITEMS = Path.of("config", "bingohelper", "guides",
        "neu-repo", "items");
    private static final URI NEU_REPOSITORY_ARCHIVE =
        URI.create("https://api.github.com/repos/NotEnoughUpdates/NotEnoughUpdates-REPO/zipball");
    private static final long MAX_ARCHIVE_BYTES = 512L * 1024 * 1024;
    private static final int MAX_ITEM_BYTES = 8 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern FORMATTING = Pattern.compile("§[0-9A-FK-ORX]", Pattern.CASE_INSENSITIVE);
    private static final Pattern OLD_VARIANT_SUFFIX = Pattern.compile("-(\\d+)$");
    private static final Pattern EXCLUDED_ID_SUFFIX = Pattern.compile("_(NPC|MONSTER|MOB|ENTITY)$");
    private static final Pattern EXCLUDED_NAME_SUFFIX = Pattern.compile("\\s*\\((NPC|MONSTER|MOB|ENTITY)\\)$",
        Pattern.CASE_INSENSITIVE);
    private static final Map<String, String> LEGACY_VARIANT_NAMES = Map.ofEntries(
        Map.entry("INK_SACK:3", "Cocoa Beans"),
        Map.entry("INK_SACK:4", "Lapis Lazuli"),
        Map.entry("INK_SACK:15", "Bone Meal"),
        Map.entry("LOG:0", "Oak Wood"),
        Map.entry("LOG:1", "Spruce Wood"),
        Map.entry("LOG:2", "Birch Wood"),
        Map.entry("LOG:3", "Jungle Wood"),
        Map.entry("LOG_2:0", "Acacia Wood"),
        Map.entry("LOG_2:1", "Dark Oak Wood"),
        Map.entry("SAPLING:0", "Oak Sapling"),
        Map.entry("SAPLING:1", "Spruce Sapling"),
        Map.entry("SAPLING:2", "Birch Sapling"),
        Map.entry("SAPLING:3", "Jungle Sapling"),
        Map.entry("SAPLING:4", "Acacia Sapling"),
        Map.entry("SAPLING:5", "Dark Oak Sapling"),
        Map.entry("WOOL:0", "White Wool"),
        Map.entry("WOOL:1", "Orange Wool"),
        Map.entry("WOOL:2", "Magenta Wool"),
        Map.entry("WOOL:3", "Light Blue Wool"),
        Map.entry("WOOL:4", "Yellow Wool"),
        Map.entry("WOOL:5", "Lime Wool"),
        Map.entry("WOOL:6", "Pink Wool"),
        Map.entry("WOOL:7", "Gray Wool"),
        Map.entry("WOOL:8", "Light Gray Wool"),
        Map.entry("WOOL:9", "Cyan Wool"),
        Map.entry("WOOL:10", "Purple Wool"),
        Map.entry("WOOL:11", "Blue Wool"),
        Map.entry("WOOL:12", "Brown Wool"),
        Map.entry("WOOL:13", "Green Wool"),
        Map.entry("WOOL:14", "Red Wool"),
        Map.entry("WOOL:15", "Black Wool")
    );

    private ItemCatalogStore() {}

    public static List<Item> search(String query) throws IOException {
        return searchItems(load(), query);
    }

    static List<Item> searchItems(JsonArray items, String query) {
        List<Item> catalog = new ArrayList<>();
        for (var element : items) {
            JsonObject item = element.getAsJsonObject();
            catalog.add(new Item(item.get("id").getAsString(),
                cleanName(item.get("name").getAsString()), lore(item),
                item.has("vanillaItemId") && item.get("vanillaItemId").isJsonPrimitive()
                    ? item.get("vanillaItemId").getAsString() : ""));
        }
        return searchItems(catalog, query);
    }

    static List<Item> searchItems(List<Item> items, String query) {
        String needle = normalizeItemId(query).toLowerCase(Locale.ROOT).trim();
        if (needle.isEmpty()) return new ArrayList<>(items);
        List<String> words = List.of(needle.split("\\s+"));
        List<Item> results = new ArrayList<>();
        for (Item item : items) {
            String id = normalizeItemId(item.id()).toLowerCase(Locale.ROOT);
            String name = cleanName(item.name()).toLowerCase(Locale.ROOT);
            String searchable = name + " " + id;
            if (words.stream().allMatch(searchable::contains)) results.add(item);
        }
        results.sort(Comparator
            .comparingInt((Item item) -> searchRank(item, needle))
            .thenComparingInt(item -> normalizeItemId(item.id()).length())
            .thenComparing(item -> normalizeItemId(item.id()).toLowerCase(Locale.ROOT)));
        return results;
    }

    private static int searchRank(Item item, String needle) {
        String id = normalizeItemId(item.id()).toLowerCase(Locale.ROOT);
        String name = cleanName(item.name()).toLowerCase(Locale.ROOT);
        if (id.equals(needle)) return 0;
        if (name.equals(needle)) return 1;
        if (id.startsWith(needle)) return 2;
        if (name.startsWith(needle)) return 3;
        return 4;
    }

    public static boolean hasCachedCatalog() {
        return Files.isRegularFile(CACHE_FILE);
    }

    public static List<String> loreFor(String id) throws IOException {
        String normalized = normalizeItemId(id);
        for (Item item : search(id)) {
            if (normalizeItemId(item.id()).equals(normalized)) return item.lore();
        }
        return List.of();
    }

    public static ImportResult importLocalNeuRepository() throws IOException {
        Path source = LOCAL_NEU_ITEMS;
        if (!Files.isDirectory(source)) {
            if (!Files.isRegularFile(downloadedRepositoryMarker())) downloadAndExtractNeuItems();
            source = DOWNLOADED_NEU_ITEMS;
        }
        return importNeuItemsFromLocalRepository(source);
    }

    private static ImportResult importNeuItemsFromLocalRepository(Path source) throws IOException {
        Map<String, Item> imported = new LinkedHashMap<>();
        int skipped = 0;
        try (var files = Files.walk(source)) {
            for (Path file : files.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().endsWith(".json"))
                .sorted(Comparator.comparing(path -> path.toString())).toList()) {
                try {
                    if (excludedNeuFile(file.getFileName().toString())) {
                        skipped++;
                        continue;
                    }
                    Item item = parseNeuItem(Files.readString(file));
                    imported.put(item.id(), item);
                } catch (RuntimeException exception) {
                    skipped++;
                }
            }
        }
        if (imported.isEmpty()) throw new IOException("No valid NEU item records were found.");

        JsonArray cache = new JsonArray();
        for (Item item : imported.values()) {
            JsonObject json = new JsonObject();
            json.addProperty("id", item.id());
            json.addProperty("name", item.name());
            if (!item.vanillaItemId().isBlank()) json.addProperty("vanillaItemId", item.vanillaItemId());
            json.addProperty("source", "NEU-REPO");
            JsonArray lore = new JsonArray();
            item.lore().forEach(lore::add);
            json.add("lore", lore);
            cache.add(json);
        }
        save(cache);
        return new ImportResult(imported.size(), skipped);
    }

    static Item parseNeuItem(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();
        if (!isString(item, "internalname") || !isString(item, "displayname") ||
            item.get("internalname").getAsString().isBlank()) {
            throw new IllegalArgumentException("NEU item requires internalname and displayname strings.");
        }
        List<String> lore = new ArrayList<>();
        if (item.has("lore") && item.get("lore").isJsonArray()) {
            for (var line : item.getAsJsonArray("lore")) {
                if (line.isJsonPrimitive() && line.getAsJsonPrimitive().isString()) {
                    lore.add(cleanName(line.getAsString()));
                }
            }
        }
        String id = normalizeItemId(item.get("internalname").getAsString());
        String name = cleanName(item.get("displayname").getAsString());
        if (excludedCatalogEntry(id, name)) {
            throw new IllegalArgumentException("NPC and monster records are not catalog items.");
        }
        String vanillaItemId = isString(item, "itemid")
            ? item.get("itemid").getAsString().trim().toLowerCase(Locale.ROOT) : "";
        return new Item(id, name, List.copyOf(lore), vanillaItemId);
    }

    private static JsonArray load() throws IOException {
        if (!Files.exists(CACHE_FILE)) return new JsonArray();
        try {
            JsonObject root = JsonParser.parseString(Files.readString(CACHE_FILE)).getAsJsonObject();
            if (!root.has("formatVersion") || root.get("formatVersion").getAsInt() != 1 ||
                !root.has("items") || !root.get("items").isJsonArray()) {
                throw new IllegalArgumentException("Unsupported cached item catalog format.");
            }
            for (var element : root.getAsJsonArray("items")) {
                if (!element.isJsonObject() || !isString(element.getAsJsonObject(), "id") ||
                    !isString(element.getAsJsonObject(), "name") ||
                    (element.getAsJsonObject().has("lore") && !element.getAsJsonObject().get("lore").isJsonArray())) {
                    throw new IllegalArgumentException("A cached item entry is malformed.");
                }
                if (element.getAsJsonObject().has("lore")) {
                    for (var line : element.getAsJsonObject().getAsJsonArray("lore")) {
                        if (!line.isJsonPrimitive() || !line.getAsJsonPrimitive().isString()) {
                            throw new IllegalArgumentException("Cached item lore must contain strings.");
                        }
                    }
                }
            }
            JsonArray items = root.getAsJsonArray("items");
            if (normalizeCachedItems(items)) save(items);
            return items;
        } catch (RuntimeException exception) {
            throw new IOException("Cached NEU item data is invalid: " + exception.getMessage(), exception);
        }
    }

    static boolean normalizeCachedItems(JsonArray items) {
        JsonArray normalized = new JsonArray();
        Set<String> seen = new HashSet<>();
        boolean changed = false;
        for (var element : items) {
            JsonObject item = element.getAsJsonObject();
            String oldId = item.get("id").getAsString();
            String id = normalizeItemId(oldId);
            String name = cleanName(item.get("name").getAsString());
            if (excludedCatalogEntry(id, name) || !seen.add(id)) {
                changed = true;
                continue;
            }
            if (!oldId.equals(id) || !item.get("name").getAsString().equals(name)) {
                item.addProperty("id", id);
                item.addProperty("name", name);
                changed = true;
            }
            normalized.add(item);
        }
        if (normalized.size() != items.size()) changed = true;
        if (changed) {
            for (int i = items.size() - 1; i >= 0; i--) items.remove(i);
            items.addAll(normalized);
        }
        return changed;
    }

    static String normalizeItemId(String id) {
        return OLD_VARIANT_SUFFIX.matcher(id.trim()).replaceFirst(":$1");
    }

    public static String displayName(String id) {
        String normalized = normalizeItemId(id == null ? "" : id);
        try {
            for (Item item : search(normalized)) {
                if (normalizeItemId(item.id()).equalsIgnoreCase(normalized)) return item.name();
            }
        } catch (IOException ignored) {
        }
        String known = LEGACY_VARIANT_NAMES.get(normalized.toUpperCase(Locale.ROOT));
        if (known != null) return known;
        String title = normalized.replace('_', ' ').toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(title.length());
        boolean capitalize = true;
        for (char character : title.toCharArray()) {
            result.append(capitalize ? Character.toUpperCase(character) : character);
            capitalize = character == ' ' || character == '-';
        }
        return result.toString();
    }

    private static boolean excludedCatalogEntry(String id, String name) {
        String normalizedId = id.toUpperCase(Locale.ROOT);
        String normalizedName = name.trim();
        return EXCLUDED_ID_SUFFIX.matcher(normalizedId).find() ||
            EXCLUDED_NAME_SUFFIX.matcher(normalizedName).find();
    }

    private static boolean excludedNeuFile(String filename) {
        String normalized = filename.toUpperCase(Locale.ROOT);
        return normalized.matches(".*_(NPC|MONSTER|MOB|ENTITY)\\.JSON$");
    }

    private static void downloadAndExtractNeuItems() throws IOException {
        Path cacheParent = CACHE_FILE.toAbsolutePath().normalize().getParent();
        Files.createDirectories(cacheParent);
        Path archive = Files.createTempFile(cacheParent, ".neu-repo-", ".zip");
        try {
            HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
            HttpRequest request = HttpRequest.newBuilder(NEU_REPOSITORY_ARCHIVE)
                .timeout(Duration.ofMinutes(5))
                .header("User-Agent", "BingoHelper")
                .GET()
                .build();
            HttpResponse<InputStream> response;
            try {
                response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IOException("Downloading the NEU repository was interrupted.", exception);
            }
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) {
                    throw new IOException("GitHub returned HTTP " + response.statusCode() +
                        " while downloading the NEU repository.");
                }
                copyLimited(body, archive, MAX_ARCHIVE_BYTES);
            }
            extractNeuItems(archive, DOWNLOADED_NEU_ITEMS);
            Files.createDirectories(downloadedRepositoryMarker().getParent());
            Files.writeString(downloadedRepositoryMarker(), "complete");
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    private static Path downloadedRepositoryMarker() {
        return DOWNLOADED_NEU_ITEMS.resolve(".complete");
    }

    private static void copyLimited(InputStream input, Path output, long limit) throws IOException {
        try (var target = Files.newOutputStream(output)) {
            byte[] buffer = new byte[32 * 1024];
            long total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > limit) throw new IOException("The NEU repository archive exceeds the download limit.");
                target.write(buffer, 0, read);
            }
        }
    }

    private static void extractNeuItems(Path archive, Path destinationPath) throws IOException {
        Path destination = destinationPath.toAbsolutePath().normalize();
        Files.createDirectories(destination);
        int extracted = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                int itemsSegment = name.indexOf("/items/");
                if (entry.isDirectory() || itemsSegment < 0 || !name.endsWith(".json")) continue;
                String relativeName = name.substring(itemsSegment + "/items/".length());
                if (relativeName.isBlank() || excludedNeuFile(Path.of(relativeName).getFileName().toString())) continue;
                Path relative = Path.of(relativeName).normalize();
                if (relative.isAbsolute() || relative.startsWith("..")) continue;
                Path target = destination.resolve(relative).normalize();
                if (!target.startsWith(destination)) continue;
                Files.createDirectories(target.getParent());
                Path temporary = Files.createTempFile(target.getParent(), ".neu-item-", ".tmp");
                try {
                    copyLimited(zip, temporary, MAX_ITEM_BYTES);
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temporary);
                }
                extracted++;
                if (extracted > 100_000) {
                    throw new IOException("The NEU repository contains too many item records.");
                }
            }
        }
        if (extracted == 0) throw new IOException("The downloaded NEU repository had no item records.");
    }

    private static void save(JsonArray items) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("formatVersion", 1);
        root.addProperty("source", "NEU-REPO");
        root.addProperty("updatedAt", System.currentTimeMillis());
        root.add("items", items);
        Path file = CACHE_FILE.toAbsolutePath().normalize();
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), ".items-", ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(root));
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static boolean isString(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() &&
            object.getAsJsonPrimitive(key).isString();
    }

    private static String cleanName(String name) {
        return FORMATTING.matcher(name).replaceAll("").trim();
    }

    static String cleanDisplayName(String name) {
        return cleanName(name);
    }

    private static List<String> lore(JsonObject item) {
        List<String> result = new ArrayList<>();
        if (item.has("lore") && item.get("lore").isJsonArray()) {
            for (var line : item.getAsJsonArray("lore")) result.add(line.getAsString());
        }
        return List.copyOf(result);
    }

    public record Item(String id, String name, List<String> lore, String vanillaItemId) {
        public Item(String id, String name, List<String> lore) {
            this(id, name, lore, "");
        }
    }
    public record ImportResult(int imported, int skipped) {}
}
