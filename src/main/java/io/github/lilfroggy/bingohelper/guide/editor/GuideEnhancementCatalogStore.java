package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class GuideEnhancementCatalogStore {
    public static final Path CACHE_FILE = Path.of("config", "bingohelper", "guides",
        "enhancement-options.json");
    private static final URI NEU_ENCHANTS_URI = URI.create(
        "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/enchants.json");
    private static final URI SKYHANNI_ENCHANTS_URI = URI.create(
        "https://raw.githubusercontent.com/SkyHanniStudios/SkyHanni-REPO/main/constants/Enchants.json");
    private static final URI NEU_REFORGES_URI = URI.create(
        "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/reforges.json");
    private static final Duration CACHE_LIFETIME = Duration.ofDays(30);
    private static final List<String> RECOMMENDATION_TYPE_ORDER = List.of(
        "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "CARNIVAL MASK", "SWORD", "BOW", "AXE",
        "PICKAXE", "DRILL", "GAUNTLET", "FARMING TOOL", "SHOVEL");
    private static final Map<String, List<EnchantRecommendation>> ENCHANT_RECOMMENDATIONS = Map.ofEntries(
        Map.entry("HELMET", List.of(new EnchantRecommendation("Protection", 5),
            new EnchantRecommendation("Growth", 5), new EnchantRecommendation("Aqua Affinity", 1),
            new EnchantRecommendation("Respiration", 3))),
        Map.entry("CHESTPLATE", List.of(new EnchantRecommendation("Protection", 5),
            new EnchantRecommendation("Growth", 5))),
        Map.entry("LEGGINGS", List.of(new EnchantRecommendation("Protection", 5),
            new EnchantRecommendation("Growth", 5))),
        Map.entry("BOOTS", List.of(new EnchantRecommendation("Protection", 5),
            new EnchantRecommendation("Growth", 5), new EnchantRecommendation("Depth Strider", 3),
            new EnchantRecommendation("Feather Falling", 5))),
        Map.entry("CARNIVAL MASK", List.of(new EnchantRecommendation("Protection", 5),
            new EnchantRecommendation("Growth", 5))),
        Map.entry("SWORD", List.of(new EnchantRecommendation("Sharpness", 5),
            new EnchantRecommendation("Looting", 3), new EnchantRecommendation("Scavenger", 3),
            new EnchantRecommendation("Experience", 3), new EnchantRecommendation("Critical", 5),
            new EnchantRecommendation("First Strike", 4), new EnchantRecommendation("Giant Killer", 5),
            new EnchantRecommendation("Life Steal", 3), new EnchantRecommendation("Fire Aspect", 2))),
        Map.entry("AXE", List.of(new EnchantRecommendation("Efficiency", 5),
            new EnchantRecommendation("Silk Touch", 1))),
        Map.entry("PICKAXE", List.of(new EnchantRecommendation("Efficiency", 5),
            new EnchantRecommendation("Fortune", 3), new EnchantRecommendation("Experience", 3),
            new EnchantRecommendation("Smelting Touch", 1))),
        Map.entry("DRILL", List.of(new EnchantRecommendation("Efficiency", 5),
            new EnchantRecommendation("Fortune", 3), new EnchantRecommendation("Experience", 3),
            new EnchantRecommendation("Smelting Touch", 1))),
        Map.entry("GAUNTLET", List.of(new EnchantRecommendation("Efficiency", 5),
            new EnchantRecommendation("Fortune", 3), new EnchantRecommendation("Experience", 3),
            new EnchantRecommendation("Smelting Touch", 1))),
        Map.entry("FARMING TOOL", List.of(new EnchantRecommendation("Harvesting", 5))),
        Map.entry("SHOVEL", List.of(new EnchantRecommendation("Efficiency", 5))));
    private static final Map<String, List<String>> REFORGE_RECOMMENDATIONS = Map.ofEntries(
        Map.entry("CLEAVER", List.of("Sharp")),
        Map.entry("ROGUE_SWORD", List.of("Heroic")),
        Map.entry("GOLD_AXE", List.of("Lush")),
        Map.entry("JUNGLE_AXE", List.of("Lush", "Double-Bit")),
        Map.entry("ROOKIE_FARMING_AXE", List.of("Robust")),
        Map.entry("FARM_SUIT_HELMET", List.of("Fierce")),
        Map.entry("FARM_SUIT_CHESTPLATE", List.of("Fierce")),
        Map.entry("FARM_SUIT_LEGGINGS", List.of("Fierce")),
        Map.entry("FARM_SUIT_BOOTS", List.of("Fierce")),
        Map.entry("MINER_OUTFIT_HELMET", List.of("Fierce")),
        Map.entry("MINER_OUTFIT_CHESTPLATE", List.of("Fierce")),
        Map.entry("MINER_OUTFIT_LEGGINGS", List.of("Fierce")),
        Map.entry("MINER_OUTFIT_BOOTS", List.of("Fierce")),
        Map.entry("GLACITE_HELMET", List.of("Fierce")),
        Map.entry("GLACITE_CHESTPLATE", List.of("Fierce")),
        Map.entry("GLACITE_LEGGINGS", List.of("Fierce")),
        Map.entry("GLACITE_BOOTS", List.of("Fierce")),
        Map.entry("COW_HEAD", List.of("Fierce")),
        Map.entry("CANOPY_HELMET", List.of("Light")),
        Map.entry("CANOPY_CHESTPLATE", List.of("Light")),
        Map.entry("CANOPY_LEGGINGS", List.of("Light")),
        Map.entry("CANOPY_BOOTS", List.of("Light")));
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10)).build();

    private GuideEnhancementCatalogStore() {}

    public static Catalog load() throws IOException {
        Catalog cached = readCache();
        if (cached != null && Duration.between(cached.fetchedAt(), Instant.now()).compareTo(CACHE_LIFETIME) < 0) {
            return cached;
        }

        try {
            Catalog updated = parseCatalog(fetch(NEU_ENCHANTS_URI), fetch(SKYHANNI_ENCHANTS_URI),
                fetch(NEU_REFORGES_URI));
            writeCache(updated);
            return updated;
        } catch (IOException | RuntimeException exception) {
            if (cached != null) {
                return new Catalog(cached.enchantsByType(), cached.reforges(), cached.fetchedAt(),
                    "Could not refresh enhancement data; using the saved catalog.");
            }
            if (exception instanceof IOException ioException) throw ioException;
            throw new IOException("Could not parse enchant and reforge lookup data.", exception);
        }
    }

    static Catalog parseCatalog(String neuEnchants, String skyHanniEnchants, String neuReforges) {
        Map<String, EnchantOption> enchantDetails = parseSkyHanniEnchantLevels(skyHanniEnchants);
        JsonObject enchantRoot = JsonParser.parseString(neuEnchants).getAsJsonObject();
        JsonElement categoriesElement = enchantRoot.get("enchants");
        if (categoriesElement == null || !categoriesElement.isJsonObject()) {
            throw new IllegalArgumentException("NEU enchant data has no enchant categories.");
        }
        Map<String, Map<String, EnchantOption>> optionsByType = new LinkedHashMap<>();
        for (var category : categoriesElement.getAsJsonObject().entrySet()) {
            if (!category.getValue().isJsonArray()) continue;
            Map<String, EnchantOption> options = optionsByType.computeIfAbsent(
                normalizeType(category.getKey()), ignored -> new LinkedHashMap<>());
            for (JsonElement element : category.getValue().getAsJsonArray()) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) continue;
                String id = element.getAsString().trim().toLowerCase(Locale.ROOT);
                if (id.isBlank()) continue;
                EnchantOption option = enchantDetails.get(id);
                if (option == null) {
                    String expectedName = displayEnchantName(id);
                    option = enchantDetails.values().stream()
                        .filter(candidate -> candidate.loreName().equalsIgnoreCase(expectedName))
                        .findFirst().orElse(null);
                }
                if (option == null) option = new EnchantOption(id, displayEnchantName(id), 0);
                options.putIfAbsent(id, option);
            }
        }
        Map<String, List<EnchantOption>> enchantsByType = new LinkedHashMap<>();
        optionsByType.forEach((type, options) -> enchantsByType.put(type, List.copyOf(options.values())));
        if (enchantsByType.isEmpty()) {
            throw new IllegalArgumentException("NEU enchant data contains no item categories.");
        }
        List<ReforgeOption> reforges = parseReforgeOptions(neuReforges);
        return new Catalog(enchantsByType, reforges, Instant.now(), "");
    }

    static List<String> parseEnchants(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonElement categories = root.get("enchants");
        if (categories == null || !categories.isJsonObject()) {
            throw new IllegalArgumentException("NEU enchant data has no enchant categories.");
        }
        Set<String> names = new LinkedHashSet<>();
        for (var category : categories.getAsJsonObject().entrySet()) {
            if (!category.getValue().isJsonArray()) continue;
            for (JsonElement element : category.getValue().getAsJsonArray()) {
                if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                    names.add(displayEnchantName(element.getAsString()));
                }
            }
        }
        return sorted(names);
    }

    static Map<String, EnchantOption> parseSkyHanniEnchantLevels(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, EnchantOption> enchants = new LinkedHashMap<>();
        for (var category : root.entrySet()) {
            if (!category.getValue().isJsonObject()) continue;
            for (var entry : category.getValue().getAsJsonObject().entrySet()) {
                JsonElement value = entry.getValue();
                if (!value.isJsonObject()) continue;
                JsonObject definition = value.getAsJsonObject();
                if (!isString(definition, "loreName") || !isString(definition, "nbtName") ||
                    !definition.has("maxLevel") || !definition.get("maxLevel").isJsonPrimitive()) continue;
                int maxLevel;
                try {
                    maxLevel = definition.get("maxLevel").getAsInt();
                } catch (RuntimeException exception) {
                    continue;
                }
                String id = definition.get("nbtName").getAsString().trim().toLowerCase(Locale.ROOT);
                String name = definition.get("loreName").getAsString().trim();
                if (!id.isBlank() && !name.isBlank() && maxLevel > 0) {
                    enchants.putIfAbsent(id, new EnchantOption(id, name, maxLevel));
                }
            }
        }
        if (enchants.isEmpty()) {
            throw new IllegalArgumentException("SkyHanni enchant data contains no level definitions.");
        }
        return Map.copyOf(enchants);
    }

    static List<ReforgeOption> parseReforgeOptions(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        List<ReforgeOption> reforges = new ArrayList<>();
        for (var entry : root.entrySet()) {
            JsonElement value = entry.getValue();
            if (!value.isJsonObject()) continue;
            JsonObject definition = value.getAsJsonObject();
            if (!isString(definition, "reforgeName") || !definition.has("itemTypes")) continue;
            Set<String> types = new LinkedHashSet<>();
            JsonElement itemTypes = definition.get("itemTypes");
            if (itemTypes.isJsonPrimitive() && itemTypes.getAsJsonPrimitive().isString()) {
                types.add(normalizeType(itemTypes.getAsString()));
            } else if (itemTypes.isJsonArray()) {
                for (JsonElement type : itemTypes.getAsJsonArray()) {
                    if (type.isJsonPrimitive() && type.getAsJsonPrimitive().isString()) {
                        types.add(normalizeType(type.getAsString()));
                    }
                }
            }
            Set<String> rarities = new LinkedHashSet<>();
            if (definition.has("requiredRarities") && definition.get("requiredRarities").isJsonArray()) {
                for (JsonElement rarity : definition.getAsJsonArray("requiredRarities")) {
                    if (rarity.isJsonPrimitive() && rarity.getAsJsonPrimitive().isString()) {
                        rarities.add(rarity.getAsString().trim().toUpperCase(Locale.ROOT));
                    }
                }
            }
            String name = definition.get("reforgeName").getAsString().trim();
            if (!name.isBlank() && !types.isEmpty()) reforges.add(new ReforgeOption(name, types, rarities));
        }
        reforges.sort((first, second) -> String.CASE_INSENSITIVE_ORDER.compare(first.name(), second.name()));
        if (reforges.isEmpty()) {
            throw new IllegalArgumentException("NEU reforge data contains no reforge names.");
        }
        return List.copyOf(reforges);
    }

    static List<String> parseReforges(String json) {
        return parseReforgeOptions(json).stream().map(ReforgeOption::name).toList();
    }

    static List<LookupOption> enchantOptions(Catalog catalog, ItemCatalogStore.Item item, String query) {
        if (query == null || query.isBlank()) return List.of();
        Set<String> itemTypes = itemTypes(item);
        if (itemTypes.isEmpty()) return List.of();
        Map<String, EnchantOption> eligible = new LinkedHashMap<>();
        for (String type : itemTypes) {
            for (EnchantOption option : catalog.enchantsByType().getOrDefault(type, List.of())) {
                eligible.putIfAbsent(option.id(), option);
            }
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<LookupOption> results = new ArrayList<>();
        for (EnchantOption option : eligible.values()) {
            if (!option.loreName().toLowerCase(Locale.ROOT).contains(needle)) continue;
            if (option.maxLevel() <= 0) {
                results.add(new LookupOption(option.loreName() + " (level not listed)", option.loreName()));
                continue;
            }
            for (int level = 1; level <= option.maxLevel(); level++) {
                String value = option.loreName() + " " + roman(level);
                results.add(new LookupOption(value, value));
            }
        }
        return List.copyOf(results);
    }

    static List<LookupOption> recommendedEnchantOptions(Catalog catalog, ItemCatalogStore.Item item) {
        Set<String> itemTypes = itemTypes(item);
        Map<String, EnchantOption> eligible = new LinkedHashMap<>();
        for (String type : itemTypes) {
            for (EnchantOption option : catalog.enchantsByType().getOrDefault(type, List.of())) {
                eligible.putIfAbsent(option.id(), option);
            }
        }
        Map<String, LookupOption> recommendations = new LinkedHashMap<>();
        for (String type : RECOMMENDATION_TYPE_ORDER) {
            if (!itemTypes.contains(type)) continue;
            for (EnchantRecommendation recommendation : ENCHANT_RECOMMENDATIONS.getOrDefault(type, List.of())) {
                for (EnchantOption option : eligible.values()) {
                    if (!option.loreName().equalsIgnoreCase(recommendation.name()) ||
                        option.maxLevel() < recommendation.level()) continue;
                    String value = option.loreName() + " " + roman(recommendation.level());
                    recommendations.putIfAbsent(value.toLowerCase(Locale.ROOT),
                        new LookupOption(value, value));
                    break;
                }
            }
        }
        return List.copyOf(recommendations.values());
    }

    static List<LookupOption> reforgeOptions(Catalog catalog, ItemCatalogStore.Item item, String query) {
        Set<String> itemTypes = itemTypes(item);
        if (itemTypes.isEmpty()) return List.of();
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String rarity = itemRarity(item);
        return catalog.reforges().stream()
            .filter(reforge -> reforgeApplies(reforge.itemTypes(), itemTypes))
            .filter(reforge -> reforge.requiredRarities().isEmpty() ||
                reforge.requiredRarities().contains(rarity))
            .filter(reforge -> needle.isEmpty() || reforge.name().toLowerCase(Locale.ROOT).contains(needle))
            .map(reforge -> new LookupOption(reforge.name(), reforge.name()))
            .toList();
    }

    static List<LookupOption> recommendedReforgeOptions(Catalog catalog, ItemCatalogStore.Item item) {
        List<String> requested = REFORGE_RECOMMENDATIONS.getOrDefault(
            ItemCatalogStore.normalizeItemId(item.id()).toUpperCase(Locale.ROOT), List.of());
        List<LookupOption> eligible = reforgeOptions(catalog, item, "");
        List<LookupOption> recommendations = new ArrayList<>();
        for (String name : requested) {
            eligible.stream().filter(option -> option.value().equalsIgnoreCase(name))
                .findFirst().ifPresent(recommendations::add);
        }
        return List.copyOf(recommendations);
    }

    static Set<String> itemTypes(ItemCatalogStore.Item item) {
        String id = item.id().toUpperCase(Locale.ROOT);
        String base = item.vanillaItemId().toUpperCase(Locale.ROOT);
        if (base.startsWith("MINECRAFT:")) base = base.substring("MINECRAFT:".length());
        Set<String> types = new LinkedHashSet<>();

        if (base.endsWith("_HELMET") || id.endsWith("_HELMET")) add(types, "HELMET", "ARMOR");
        if (base.endsWith("_CHESTPLATE") || id.endsWith("_CHESTPLATE")) add(types, "CHESTPLATE", "ARMOR");
        if (base.endsWith("_LEGGINGS") || id.endsWith("_LEGGINGS")) add(types, "LEGGINGS", "ARMOR");
        if (base.endsWith("_BOOTS") || id.endsWith("_BOOTS")) add(types, "BOOTS", "ARMOR");
        if (base.endsWith("_BOW")) types.add("BOW");
        if (base.endsWith("_SWORD") || id.contains("SWORD")) types.add("SWORD");
        if (id.contains("LONGSWORD")) types.add("LONGSWORD");
        if (base.endsWith("_FISHING_ROD") || id.contains("FISHING_ROD")) {
            add(types, "FISHING ROD", "FISHING WEAPON", "SWORD/ROD");
        } else if (id.contains("FISHING_WEAPON")) {
            add(types, "FISHING WEAPON", "SWORD/ROD");
        }
        if (id.contains("GAUNTLET")) add(types, "GAUNTLET", "PICKAXE");
        if (id.contains("DRILL")) add(types, "DRILL", "PICKAXE");
        else if (base.endsWith("_PICKAXE") || id.contains("PICKAXE")) types.add("PICKAXE");
        if (base.endsWith("_SHOVEL")) types.add("SHOVEL");
        if (base.endsWith("_AXE") && !base.endsWith("_PICKAXE")) types.add("AXE");
        if (base.endsWith("_HOE") || id.contains("FARMING_TOOL") || id.contains("_HOE_")) {
            add(types, "FARMING TOOL", "FARMING_TOOL");
        }
        String name = item.name().toUpperCase(Locale.ROOT);
        if (containsAny(id, "BELT", "NECKLACE", "BRACELET", "CLOAK", "GLOVE",
                "ACCESSORY", "TALISMAN", "RING", "ARTIFACT", "RELIC", "CHARM", "SCARF", "MEDAL") ||
            containsAny(name, "BELT", "NECKLACE", "BRACELET", "CLOAK", "GLOVE",
                "ACCESSORY", "TALISMAN", "RING", "ARTIFACT", "RELIC", "CHARM", "SCARF", "MEDAL")) {
            types.add("EQUIPMENT");
            if (id.contains("BELT") || name.contains("BELT")) types.add("BELT");
            if (id.contains("NECKLACE") || name.contains("NECKLACE")) types.add("NECKLACE");
            if (id.contains("BRACELET") || name.contains("BRACELET")) types.add("BRACELET");
            if (id.contains("CLOAK") || name.contains("CLOAK")) types.add("CLOAK");
            if (id.contains("GLOVE") || name.contains("GLOVE")) types.add("GLOVES");
        }
        if (id.contains("CARNIVAL_MASK") || name.contains("CARNIVAL MASK")) {
            add(types, "CARNIVAL MASK", "ARMOR");
        }
        return Set.copyOf(types);
    }

    static String itemRarity(ItemCatalogStore.Item item) {
        List<String> rarities = List.of("DIVINE", "MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON");
        for (int i = item.lore().size() - 1; i >= 0; i--) {
            String line = item.lore().get(i).toUpperCase(Locale.ROOT);
            for (String rarity : rarities) {
                if (line.matches(".*\\b" + rarity + "\\b.*")) return rarity;
            }
        }
        return "";
    }

    private static boolean reforgeApplies(Set<String> reforgeTypes, Set<String> itemTypes) {
        for (String type : reforgeTypes) {
            if (type.equals("SWORD/ROD") &&
                (itemTypes.contains("SWORD") || itemTypes.contains("LONGSWORD") ||
                    itemTypes.contains("FISHING ROD") || itemTypes.contains("FISHING WEAPON"))) return true;
            if (type.equals("ARMOR") && itemTypes.contains("ARMOR")) return true;
            if (type.equals("EQUIPMENT") && itemTypes.contains("EQUIPMENT")) return true;
            if (itemTypes.contains(type)) return true;
        }
        return false;
    }

    static List<String> search(List<String> options, String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return options;
        return options.stream()
            .filter(option -> option.toLowerCase(Locale.ROOT).contains(needle))
            .toList();
    }

    private static void add(Set<String> types, String... values) {
        types.addAll(List.of(values));
    }

    private static boolean containsAny(String value, String... fragments) {
        for (String fragment : fragments) if (value.contains(fragment)) return true;
        return false;
    }

    private static String normalizeType(String type) {
        return type.trim().toUpperCase(Locale.ROOT).replace('_', ' ');
    }

    private static String displayEnchantName(String id) {
        String[] words = id.trim().replace('_', ' ').split("\\s+");
        StringBuilder display = new StringBuilder();
        for (String word : words) {
            if (word.isBlank()) continue;
            if (display.length() > 0) display.append(' ');
            display.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) display.append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return display.toString();
    }

    private static String roman(int number) {
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] symbols = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            while (number >= values[i]) {
                result.append(symbols[i]);
                number -= values[i];
            }
        }
        return result.toString();
    }

    private static List<String> sorted(Set<String> names) {
        List<String> sorted = new ArrayList<>(names);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return List.copyOf(sorted);
    }

    private static String fetch(URI uri) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).GET().build();
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("Lookup request failed (" + response.statusCode() + ").");
            }
            return response.body();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Lookup request was interrupted.", exception);
        }
    }

    private static Catalog readCache() throws IOException {
        if (!Files.isRegularFile(CACHE_FILE)) return null;
        JsonObject json = JsonParser.parseString(Files.readString(CACHE_FILE)).getAsJsonObject();
        if (!json.has("formatVersion") || json.get("formatVersion").getAsInt() != 3) return null;
        Instant fetchedAt = Instant.parse(json.get("fetchedAt").getAsString());
        Map<String, List<EnchantOption>> enchants = new LinkedHashMap<>();
        JsonObject categories = json.getAsJsonObject("enchantsByType");
        for (var category : categories.entrySet()) {
            List<EnchantOption> options = new ArrayList<>();
            for (JsonElement element : category.getValue().getAsJsonArray()) {
                JsonObject option = element.getAsJsonObject();
                options.add(new EnchantOption(option.get("id").getAsString(),
                    option.get("name").getAsString(), option.get("maxLevel").getAsInt()));
            }
            enchants.put(category.getKey(), List.copyOf(options));
        }
        List<ReforgeOption> reforges = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("reforges")) {
            JsonObject option = element.getAsJsonObject();
            Set<String> types = new LinkedHashSet<>();
            for (JsonElement type : option.getAsJsonArray("itemTypes")) types.add(type.getAsString());
            Set<String> rarities = new LinkedHashSet<>();
            if (option.has("requiredRarities")) {
                for (JsonElement rarity : option.getAsJsonArray("requiredRarities")) {
                    rarities.add(rarity.getAsString());
                }
            }
            reforges.add(new ReforgeOption(option.get("name").getAsString(), types, rarities));
        }
        return new Catalog(enchants, reforges, fetchedAt, "");
    }

    private static void writeCache(Catalog catalog) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("formatVersion", 3);
        json.addProperty("fetchedAt", catalog.fetchedAt().toString());
        JsonObject categories = new JsonObject();
        for (var category : catalog.enchantsByType().entrySet()) {
            com.google.gson.JsonArray values = new com.google.gson.JsonArray();
            for (EnchantOption option : category.getValue()) {
                JsonObject value = new JsonObject();
                value.addProperty("id", option.id());
                value.addProperty("name", option.loreName());
                value.addProperty("maxLevel", option.maxLevel());
                values.add(value);
            }
            categories.add(category.getKey(), values);
        }
        json.add("enchantsByType", categories);
        com.google.gson.JsonArray reforges = new com.google.gson.JsonArray();
        for (ReforgeOption option : catalog.reforges()) {
            JsonObject value = new JsonObject();
            value.addProperty("name", option.name());
            com.google.gson.JsonArray types = new com.google.gson.JsonArray();
            option.itemTypes().forEach(types::add);
            value.add("itemTypes", types);
            com.google.gson.JsonArray rarities = new com.google.gson.JsonArray();
            option.requiredRarities().forEach(rarities::add);
            value.add("requiredRarities", rarities);
            reforges.add(value);
        }
        json.add("reforges", reforges);
        Files.createDirectories(CACHE_FILE.getParent());
        Path temporary = CACHE_FILE.resolveSibling(CACHE_FILE.getFileName() + ".tmp");
        Files.writeString(temporary, json.toString());
        try {
            Files.move(temporary, CACHE_FILE, StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, CACHE_FILE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean isString(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonPrimitive() &&
            json.getAsJsonPrimitive(key).isString();
    }

    public record EnchantOption(String id, String loreName, int maxLevel) {}
    private record EnchantRecommendation(String name, int level) {}
    public record ReforgeOption(String name, Set<String> itemTypes, Set<String> requiredRarities) {
        public ReforgeOption {
            itemTypes = Set.copyOf(itemTypes);
            requiredRarities = Set.copyOf(requiredRarities);
        }
    }
    public record LookupOption(String label, String value) {}
    public record Catalog(Map<String, List<EnchantOption>> enchantsByType, List<ReforgeOption> reforges,
                          Instant fetchedAt, String warning) {
        public Catalog {
            Map<String, List<EnchantOption>> copiedEnchants = new LinkedHashMap<>();
            enchantsByType.forEach((type, options) -> copiedEnchants.put(type, List.copyOf(options)));
            enchantsByType = Map.copyOf(copiedEnchants);
            reforges = List.copyOf(reforges);
        }
    }
}
