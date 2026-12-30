package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class GuideDraftModelTest {
    public static void main(String[] args) throws Exception {
        smallInWorldEditorKeepsObjectivesInOneTopLevelStep();
        smallInWorldEditorPreservesSharedRuntimeFields();
        createsAnEmptyGuideAtStepZero();
        editingOperationsPreserveOrderAndUnknownData();
        messageCriteriaCannotBeBlank();
        roundTripsAdvancedGuidePropertiesWithoutFlattening();
        prerequisiteBadgesAndPreviewsSummarizeNestedSteps();
        allRuntimeTypesHaveFactories();
        rejectsUnsafeDraftFileNames();
        neuItemRecordsKeepExactIDsAndCleanDisplayNames();
        neuCatalogIncludesVanillaAndCanonicalizesVariants();
        itemSearchMatchesWordsInAnyOrderAndRanksResults();
        quickActionsExpandOrderedStepsAsIndependentCopies();
        quickActionCreationDoesNotReplaceExistingActions();
        itemCountsParseLargeWholeNumbers();
        duplicatedQuickActionStepsFollowAndSelectTheCopy();
        enchantAndReforgeItemsRequireNonEmptyValues();
        neuEnchantAndReforgeLookupsParseAndSearchOptions();
        enhancementLookupsFilterByItemTypeLevelAndRarity();
        editorKeybindingRoutingKeepsCtrlKOnAddStep();
        startValidationFindsTheInvalidStep();
        freshDraftCreationUsesUnusedNames();
        stepSelectionSupportsSingleRangeAndToggleClicks();
        activeGuideDraftMatchingPrefersLatestNameMatchAndStableHash();
        requirementSetsPreserveCompatibleItemMaps();
        guideEditsCanBeUndoneAndRedone();
        multiStepMovesPreserveSelectionOrder();
        nestedProjectFoldersKeepRuntimeGuideMetadataSeparate();
        duplicatingFoldersKeepsStaleStepReferencesAligned();
        libraryFolderTemplatesInsertAsIndependentEditableCopies();
        savedPlaceReferencesSurviveProjectReloadAndGuideDuplication();
        deletingWaypointsKeepsSavedPlaceReferencesAligned();
        projectNodesMoveRelativeToDropTargets();
        undoAndRedoRestoreEditorProjectMetadata();
        noOpEditCheckpointsCanBeDiscardedSafely();
        togetherGroupsExportAtTheirLastCurrentIndex();
        togetherGroupsKeepExistingAsyncRequirements();
        togetherGroupsPreservePrerequisiteCommands();
        togetherGroupsRecalculateAfterInsertionAndMovement();
        togetherGroupsReconcileAfterDeletion();
        togetherGroupsSurviveProjectReloadWithStableIdentities();
        invalidTogetherGroupsAreRejected();
        prerequisiteModesPreserveGuideJsonAndStoreSafeSidecarLinks();
        editorGroupsRemainIndependentFromDoTogether();
        editorGroupsFollowPlaybackOrder();
        creatingFolderKeepsSelectedNeighboringStepsInPlaybackOrder();
        createdFolderProjectSurvivesDiskReload();
        folderAndGroupNodeTogglesUpdateExpansionState();
        doTogetherKeepsEveryTreeRowInPlaybackOrder();
        doTogetherSetInMiddleKeepsEveryStepRowVisibleAndInOrder();
        startPlanKeepsNormalSelectedStep();
        startPlanRewindsToFirstDoTogetherStep();
        startPlanRejectsInvalidGuide();
        editorGroupsKeepStableMembershipAfterReloadAndDeletion();
        editorGroupsCollapseNestAndPersistHierarchy();
        legacyDoTogetherMetadataMigrates();
        itemPlaceholderCountingPreservesImportedInstructions();
        stepTitlesAndNotesGenerateOnlyEditorManagedInstructions();
        savedNotesCanBeSavedInsertedRenamedDeletedAndExported();
        generatedItemLinesKeepOrderAndRespectStepColors();
        globalThemeColorsApplyToGeneratedInstructions();
        externalPlaceFormatsMergeWithoutOverwritingManualEntries();
        enchantStepItemsKeepDirectValuesAndValidate();
        unrecognizedEnchantReforgeValuesStillValidate();
        requirementSetsSupportEnchantAndReforgeItems();
        recentNpcMessagesAreNewestFirstAndLimited();
        namedItemProgressPlaceholderIsResolved();
        chatCaptureSelectionTogglesToOneOrNone();
        itemCountLineSuffixIsRemovedPrecisely();
        smallInWorldEditorCleanTitlesAndInlinePrerequisites();
        smallInWorldEditorReducedLayout();
        smallInWorldEditorReplaceStepContents();
        smallInWorldEditorAppliesCommandAndNavigationFields();
        smallInWorldEditorBuildsEnchantAndReforgeObjectives();
        smallInWorldEditorEditsObjectivesAndKeepsBuyItemsTogether();
        smallInWorldEditorKeepsMultipleInlineObjectives();
        smallInWorldEditorSaveUsesEditedTitle();
        smallInWorldEditorPreselectsChosenStepType();
        smallInWorldEditorCapturedTargetAndLocation();
        smallInWorldEditorAddsIndependentMobHighlights();
        smallInWorldEditorAreaSubAreaAndWarpObjectives();
        guideDraftRepairsMalformedCapturedPrerequisites();
    }

    private static JsonObject messageStep() {
        JsonObject step = GuideStepType.MESSAGE.createStep();
        step.addProperty("criteria", "Complete the task.");
        return step;
    }

    private static void smallInWorldEditorKeepsObjectivesInOneTopLevelStep() {
        JsonObject original = GuideStepType.MESSAGE.createStep();
        original.addProperty("instruction", "Old title");
        var objectives = List.of(
            GuideInWorldStepEditorModel.Objective.item("HAS", "ROGUE_SWORD", 1, ""),
            GuideInWorldStepEditorModel.Objective.text("MESSAGE", "The dealer is ready")
        );
        JsonObject step = GuideInWorldStepEditorModel.buildStep(original, "Buy and wait", objectives);
        assert step.get("type").getAsString().equals("has");
        assert step.get("instruction").getAsString().equals("Buy and wait");
        assert step.getAsJsonObject("items").get("ROGUE_SWORD").getAsInt() == 1;
        assert step.getAsJsonArray("prerequisites").size() == 1;
        JsonObject nested = step.getAsJsonArray("prerequisites").get(0).getAsJsonObject();
        assert nested.get("type").getAsString().equals("message");
        assert nested.get("criteria").getAsString().equals("The dealer is ready");
    }

    private static void smallInWorldEditorPreservesSharedRuntimeFields() {
        JsonObject original = com.google.gson.JsonParser.parseString(
            "{\"type\":\"area\",\"instruction\":\"Old\",\"area\":\"Dungeon\",\"navTo\":\"/warp dungeon\","
            + "\"waypoint\":{\"position\":[1,2,3],\"radius\":4},"
            + "\"async\":{\"effectiveAt\":5},\"futureField\":{\"keep\":true}}")
            .getAsJsonObject();
        var objectives = List.of(
            GuideInWorldStepEditorModel.Objective.area("Dungeon", "/warp dungeon"),
            GuideInWorldStepEditorModel.Objective.text("MESSAGE", "Welcome")
        );
        JsonObject step = GuideInWorldStepEditorModel.buildStep(original, "Enter and wait", objectives);
        assert step.get("navTo").getAsString().equals("/warp dungeon");
        assert step.get("waypoint").equals(original.get("waypoint"));
        assert step.get("async").equals(original.get("async"));
        assert step.get("futureField").equals(original.get("futureField"));
        assert step.getAsJsonArray("prerequisites").size() == 1;
    }

    private static void createsAnEmptyGuideAtStepZero() {
        GuideDraft draft = GuideDraft.create("Draft");
        assert draft.name().equals("Draft");
        assert draft.root().get("version").getAsInt() == 1;
        assert draft.root().getAsJsonObject("data").get("stepIndex").getAsInt() == 0;
        assert draft.steps().isEmpty();
    }

    private static void editingOperationsPreserveOrderAndUnknownData() {
        GuideDraft draft = GuideDraft.create("Preserve me");
        JsonObject first = messageStep();
        first.addProperty("instruction", "First");
        first.addProperty("futureRuntimeField", "do not discard");
        JsonObject second = GuideStepType.CAKE.createStep();
        second.addProperty("instruction", "Second");
        draft.addStep(first, 0);
        draft.addStep(second, 1);
        draft.addStep(draft.step(0).deepCopy(), 1);
        draft.moveStep(2, 0);
        assert draft.steps().get(0).getAsJsonObject().get("instruction").getAsString().equals("Second");
        assert draft.steps().get(1).getAsJsonObject().get("futureRuntimeField").getAsString().equals("do not discard");
        draft.removeStep(2);

        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        assert reopened.steps().size() == 2;
        assert reopened.steps().get(1).getAsJsonObject().get("futureRuntimeField").getAsString().equals("do not discard");
        assert reopened.root().getAsJsonObject("data").get("stepIndex").getAsInt() == 0;
    }

    private static void messageCriteriaCannotBeBlank() {
        GuideDraft draft = GuideDraft.create("Message criteria");
        JsonObject step = GuideStepType.MESSAGE.createStep();
        step.addProperty("instruction", "Wait for the message.");
        step.addProperty("criteria", "   ");
        draft.addStep(step, 0);
        assert !GuideDraftStore.validationErrors(draft.toJson()).isEmpty();
        draft.step(0).addProperty("criteria", "You completed");
        assert GuideDraftStore.validationErrors(draft.toJson()).isEmpty();
    }

    private static void allRuntimeTypesHaveFactories() {
        String[] runtimeTypes = {
            "message", "cake", "sell", "buy", "has", "area", "subArea", "enchant", "reforge",
            "guiItem", "clickSlot", "skill", "collection", "store", "retrieve", "experience",
            "upgradeMinion", "mobTypes", "supercraft"
        };
        assert GuideStepType.values().length == runtimeTypes.length;
        for (String id : runtimeTypes) {
            GuideStepType type = GuideStepType.fromId(id);
            assert type != null : id;
            assert type.createStep().get("type").getAsString().equals(id);
            assert type.createStep().has("instruction");
        }
        assert GuideStepType.EXPERIENCE.createStep().has("level");
        assert GuideStepType.ENCHANT.createStep().get("items").isJsonObject();
        assert GuideStepType.SELL.createStep().get("items").isJsonArray();
    }

    private static void roundTripsAdvancedGuidePropertiesWithoutFlattening() {
        GuideDraft draft = GuideDraft.create("Advanced");
        JsonObject step = messageStep();
        step.addProperty("instruction", "Wait for all requirements");
        step.add("waypoint", com.google.gson.JsonParser.parseString(
            "{\"type\":\"list\",\"beam\":true,\"list\":[{\"text\":\"Mine\",\"position\":[12.5,70,-3],\"radius\":4}],\"index\":0,\"futureField\":\"keep\"}"));
        step.add("async", com.google.gson.JsonParser.parseString(
            "{\"effectiveIn\":2,\"requirements\":{\"entity\":{\"line\":\"NEAREST\",\"type\":\"Goblin\"},\"dwarvenEvent\":\"RAFFLE\",\"skyblockLevel\":10,\"waitSeconds\":5} }"));
        step.add("prerequisites", com.google.gson.JsonParser.parseString(
            "[{\"type\":\"message\",\"instruction\":\"Enter the cave\",\"criteria\":\"Welcome\"}]"));
        step.add("highlightSlots", com.google.gson.JsonParser.parseString(
            "[{\"skyblockId\":\"BOOSTER_COOKIE\",\"playerInv\":true,\"highlightColor\":\"#FFAA00\"}]"));
        draft.addStep(step, 0);

        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        JsonObject restored = reopened.step(0);
        assert restored.get("waypoint").equals(step.get("waypoint"));
        assert restored.get("async").equals(step.get("async"));
        assert restored.get("prerequisites").equals(step.get("prerequisites"));
        assert restored.get("highlightSlots").equals(step.get("highlightSlots"));
    }

    private static void prerequisiteBadgesAndPreviewsSummarizeNestedSteps() {
        JsonObject step = com.google.gson.JsonParser.parseString("""
            {"prerequisites":[
              {"type":"message","instruction":"Talk to the guide","criteria":"Welcome"},
              {"type":"has","instruction":"Carry the item","items":{"ROGUE_SWORD":1}}
            ]}
            """).getAsJsonObject();
        JsonObject message = step.getAsJsonArray("prerequisites").get(0).getAsJsonObject();
        JsonObject itemRequirement = step.getAsJsonArray("prerequisites").get(1).getAsJsonObject();

        assert GuidePrerequisiteSummary.count(step) == 2;
        assert GuidePrerequisiteSummary.badgeText(step).equals("PRE 2");
        assert GuidePrerequisiteSummary.typeLabel(message).equals("Message");
        assert GuidePrerequisiteSummary.description(message).contains("Match: Welcome");
        assert GuidePrerequisiteSummary.description(itemRequirement).contains("ROGUE_SWORD = 1");
        assert GuidePrerequisiteSummary.count(new JsonObject()) == 0;
        assert GuidePrerequisiteSummary.badgeText(new JsonObject()).isEmpty();
    }

    private static void rejectsUnsafeDraftFileNames() {
        boolean rejected = false;
        try {
            GuideDraftStore.resolve("../outside");
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }

        assert rejected;
        assert GuideDraftStore.resolve("safe-draft").getFileName().toString().equals("safe-draft.json");
    }

    private static void neuItemRecordsKeepExactIDsAndCleanDisplayNames() {
        ItemCatalogStore.Item item = ItemCatalogStore.parseNeuItem(
            "{\"internalname\":\"ASPECT_OF_THE_END\",\"displayname\":\"§9Aspect of the End\"," +
                "\"itemid\":\"minecraft:diamond_sword\"," +
                "\"lore\":[\"§9Sharpness V\", \"§7Damage: +100\"]}");
        assert item.id().equals("ASPECT_OF_THE_END");
        assert item.name().equals("Aspect of the End");
        assert item.lore().equals(List.of("Sharpness V", "Damage: +100"));
        assert item.vanillaItemId().equals("minecraft:diamond_sword");

        ItemCatalogStore.Item cocoa = ItemCatalogStore.parseNeuItem(
            "{\"internalname\":\"INK_SACK-3\",\"displayname\":\"§6Cocoa Beans\",\"itemid\":\"cocoa_beans\"}");
        assert cocoa.id().equals("INK_SACK:3") : cocoa.id();
        assert cocoa.name().equals("Cocoa Beans") : cocoa.name();
        assert ItemCatalogStore.displayName("INK_SACK:3").equals("Cocoa Beans");
        assert ItemCatalogStore.displayName("LOG:2").equals("Birch Wood");
        assert ItemCatalogStore.displayName("LOG-2").equals("Birch Wood");
        assert ItemCatalogStore.displayName("WOOL:14").equals("Red Wool");
    }

    private static void neuCatalogIncludesVanillaAndCanonicalizesVariants() {
        JsonArray cached = new JsonArray();
        addCachedItem(cached, "STICK", "Stick");
        addCachedItem(cached, "WHEAT", "Wheat");
        addCachedItem(cached, "LOG-2", "Birch Wood");
        addCachedItem(cached, "INK_SACK-3", "Cocoa Beans");
        addCachedItem(cached, "ROGUE_SWORD", "Rogue Sword");
        addCachedItem(cached, "TEST_NPC", "Test NPC");
        addCachedItem(cached, "TEST_MONSTER", "Test Monster");

        assert ItemCatalogStore.normalizeCachedItems(cached);
        assert !ItemCatalogStore.normalizeCachedItems(cached);
        assert ItemCatalogStore.searchItems(cached, "STICK").stream()
            .anyMatch(item -> item.id().equals("STICK"));
        assert ItemCatalogStore.searchItems(cached, "WHEAT").stream()
            .anyMatch(item -> item.id().equals("WHEAT"));
        assert ItemCatalogStore.searchItems(cached, "LOG:2").stream()
            .anyMatch(item -> item.id().equals("LOG:2"));
        assert ItemCatalogStore.searchItems(cached, "LOG-2").stream()
            .anyMatch(item -> item.id().equals("LOG:2"));
        assert ItemCatalogStore.searchItems(cached, "INK_SACK:3").stream()
            .anyMatch(item -> item.id().equals("INK_SACK:3"));
        assert ItemCatalogStore.searchItems(cached, "COCOA BEANS").stream()
            .anyMatch(item -> item.id().equals("INK_SACK:3"));
        assert ItemCatalogStore.searchItems(cached, "ROGUE_SWORD").stream()
            .anyMatch(item -> item.id().equals("ROGUE_SWORD"));
        assert ItemCatalogStore.searchItems(cached, "TEST").isEmpty();
    }

    private static void itemSearchMatchesWordsInAnyOrderAndRanksResults() {
        List<ItemCatalogStore.Item> catalog = List.of(
            new ItemCatalogStore.Item("OAK_SWORD", "Golden Oak Sword", List.of()),
            new ItemCatalogStore.Item("OAK_LOG", "Oak Log", List.of()),
            new ItemCatalogStore.Item("OAK", "Oak", List.of()),
            new ItemCatalogStore.Item("LOG:2", "Birch Wood", List.of()),
            new ItemCatalogStore.Item("BIRCH_LOG", "Birch Log", List.of()));

        List<ItemCatalogStore.Item> oakMatches = ItemCatalogStore.searchItems(catalog, "oak");
        assert oakMatches.stream().map(ItemCatalogStore.Item::id).toList()
            .equals(List.of("OAK", "OAK_LOG", "OAK_SWORD"));
        assert ItemCatalogStore.searchItems(catalog, "LOG:2").get(0).id().equals("LOG:2");
        assert ItemCatalogStore.searchItems(catalog, "Birch Log").get(0).id().equals("BIRCH_LOG");

        List<ItemCatalogStore.Item> birchLogMatches = ItemCatalogStore.searchItems(catalog, "birch log");
        assert birchLogMatches.get(0).id().equals("BIRCH_LOG");
        assert birchLogMatches.stream().anyMatch(item -> item.id().equals("LOG:2"));
        assert ItemCatalogStore.searchItems(catalog, "log birch").stream()
            .map(ItemCatalogStore.Item::id).collect(java.util.stream.Collectors.toSet())
            .equals(birchLogMatches.stream().map(ItemCatalogStore.Item::id)
                .collect(java.util.stream.Collectors.toSet()));
    }

    private static void addCachedItem(JsonArray items, String id, String name) {
        JsonObject item = new JsonObject();
        item.addProperty("id", id);
        item.addProperty("name", name);
        item.add("lore", new JsonArray());
        items.add(item);
    }

    private static void quickActionsExpandOrderedStepsAsIndependentCopies() {
        JsonObject action = QuickActionStore.create("ench");
        JsonObject warp = messageStep();
        warp.addProperty("instruction", "Warp to ${destination}");
        warp.addProperty("command", "/warp ${destination}");
        JsonObject enchant = GuideStepType.ENCHANT.createStep();
        enchant.addProperty("instruction", "Enchant ${item} with ${enchantment}");
        JsonObject enchantItems = new JsonObject();
        JsonArray required = new JsonArray();
        required.add("${enchantment}");
        enchantItems.add("${item}", required);
        enchant.add("items", enchantItems);
        action.getAsJsonArray("steps").add(warp);
        action.getAsJsonArray("steps").add(enchant);
        JsonObject importedAction = QuickActionStore.parse(action.toString());
        assert importedAction.get("name").getAsString().equals("ench");
        assert importedAction.getAsJsonArray("steps").size() == 2;

        assert QuickActionStore.placeholders(action.getAsJsonArray("steps"))
            .equals(java.util.Set.of("destination", "item", "enchantment"));
        JsonArray resolved = QuickActionStore.resolveTemplates(action.getAsJsonArray("steps"),
            Map.of("destination", "hub", "item", "ASPECT_OF_THE_END", "enchantment", "Aspect of the End Sharpness V"));
        GuideDraft guide = GuideDraft.create("Existing");
        JsonObject existing = GuideStepType.CAKE.createStep();
        existing.addProperty("instruction", "Keep me");
        guide.addStep(existing, 0);
        guide.addSteps(resolved, 1);

        assert guide.steps().size() == 3;
        assert guide.step(0).get("instruction").getAsString().equals("Keep me");
        assert guide.step(1).get("command").getAsString().equals("/warp hub");
        assert guide.step(2).get("type").getAsString().equals("enchant");
        assert guide.step(2).get("instruction").getAsString()
            .equals("Enchant ASPECT_OF_THE_END with Aspect of the End Sharpness V");
        assert guide.step(2).getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END")
            .get(0).getAsString().equals("Aspect of the End Sharpness V");

        for (int i = 0; i < 4; i++) {
            JsonObject tail = messageStep();
            tail.addProperty("instruction", "Tail " + i);
            guide.addStep(tail, guide.steps().size());
        }
        guide.addSteps(resolved, 5);
        assert guide.step(5).get("instruction").getAsString().equals("Warp to hub");
        assert guide.step(6).get("type").getAsString().equals("enchant");
        guide.step(1).addProperty("instruction", "Edited only in the guide");
        assert action.getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString()
            .equals("Warp to ${destination}");
        assert GuideDraftStore.validationErrors(guide.toJson()).isEmpty();
    }

    private static void quickActionCreationDoesNotReplaceExistingActions() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("bingohelper-quick-action-create");
        Path actionDirectory = temporaryDirectory.resolve("actions");
        try {
            JsonObject step = messageStep();
            step.addProperty("instruction", "Keep this step");
            JsonObject action = QuickActionStore.create("Selected steps", List.of(step));
            step.addProperty("instruction", "Edited after selection");
            assert action.getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString()
                .equals("Keep this step");
            String fileName = QuickActionStore.fileName("Selected steps");
            Path saved = QuickActionStore.saveNew(actionDirectory, fileName, action);
            assert QuickActionStore.parse(Files.readString(saved)).getAsJsonArray("steps").get(0)
                .getAsJsonObject().get("instruction").getAsString().equals("Keep this step");

            JsonObject replacement = QuickActionStore.create("Replacement");
            replacement.getAsJsonArray("steps").add(messageStep());
            boolean rejected = false;
            try {
                QuickActionStore.saveNew(actionDirectory, fileName, replacement);
            } catch (java.io.IOException expected) {
                rejected = true;
            }
            assert rejected;
            assert QuickActionStore.parse(Files.readString(saved)).get("name").getAsString()
                .equals("Selected steps");
        } finally {
            deleteTree(temporaryDirectory);
        }
    }

    private static void itemCountsParseLargeWholeNumbers() {
        assert GuideItemCount.parse("640") == 640;
        assert GuideItemCount.parse("2,147,483,647") == Integer.MAX_VALUE;
        assert GuideItemCount.parse("2147483647") == Integer.MAX_VALUE;
        for (String invalid : List.of("", "0", "-1", "1.5", "2,14", "2,147,483,648")) {
            boolean rejected = false;
            try {
                GuideItemCount.parse(invalid);
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }
            assert rejected : invalid;
        }
    }

    private static void duplicatedQuickActionStepsFollowAndSelectTheCopy() {
        JsonArray steps = new JsonArray();
        JsonObject first = messageStep();
        first.addProperty("instruction", "First");
        JsonObject second = messageStep();
        second.addProperty("instruction", "Second");
        steps.add(first);
        steps.add(second);

        JsonArray duplicated = QuickActionStore.duplicateStep(steps, 0);
        assert duplicated.size() == 3;
        assert duplicated.get(0).getAsJsonObject().get("instruction").getAsString().equals("First");
        assert duplicated.get(1).getAsJsonObject().get("instruction").getAsString().equals("First");
        assert duplicated.get(2).getAsJsonObject().get("instruction").getAsString().equals("Second");

        duplicated.get(1).getAsJsonObject().addProperty("instruction", "Edited copy");
        assert duplicated.get(0).getAsJsonObject().get("instruction").getAsString().equals("First");
        assert steps.size() == 2;
    }

    private static void enchantAndReforgeItemsRequireNonEmptyValues() {
        JsonObject items = new JsonObject();
        JsonObject enchant = GuideStepType.ENCHANT.createStep();
        enchant.addProperty("instruction", "Enchant an item");
        items.add("ASPECT_OF_THE_END", new JsonArray());
        enchant.add("items", items);
        GuideDraft draft = GuideDraft.create("Enchant validation");
        draft.addStep(enchant, 0);
        assert !GuideDraftStore.validationErrors(draft.toJson()).isEmpty();

        JsonObject savedItems = draft.step(0).getAsJsonObject("items");
        GuideItemRequirements.addValue(savedItems, "ASPECT_OF_THE_END", "Sharpness V");
        assert savedItems.getAsJsonArray("ASPECT_OF_THE_END").size() == 1;
        GuideItemRequirements.addValue(savedItems, "ASPECT_OF_THE_END", "Looting III");
        assert savedItems.getAsJsonArray("ASPECT_OF_THE_END").size() == 2;
        assert GuideDraftStore.validationErrors(draft.toJson()).isEmpty();
        boolean duplicateRejected = false;
        try {
            GuideItemRequirements.addValue(items, "ASPECT_OF_THE_END", "sharpness v");
        } catch (IllegalArgumentException expected) {
            duplicateRejected = true;
        }

        assert duplicateRejected;

        JsonObject reforgeItems = new JsonObject();
        GuideItemRequirements.add(reforgeItems, "ASPECT_OF_THE_END", "Sharp");
        assert reforgeItems.getAsJsonArray("ASPECT_OF_THE_END").get(0).getAsString().equals("Sharp");
        boolean blankRejected = false;
        try {
            GuideItemRequirements.add(reforgeItems, "ANOTHER_ITEM", " ");
        } catch (IllegalArgumentException expected) {
            blankRejected = true;
        }
        assert blankRejected;
    }

    private static void neuEnchantAndReforgeLookupsParseAndSearchOptions() {
        List<String> enchants = GuideEnhancementCatalogStore.parseEnchants("""
            {"enchants":{"SWORD":["sharpness","ultimate_soul_eater"],"BOW":["power"]}}
            """);
        assert enchants.contains("Sharpness");
        assert enchants.contains("Ultimate Soul Eater");
        assert enchants.contains("Power");
        assert GuideEnhancementCatalogStore.search(enchants, "soul eater")
            .equals(List.of("Ultimate Soul Eater"));

        List<String> reforges = GuideEnhancementCatalogStore.parseReforges("""
            {"ancient":{"reforgeName":"Ancient","itemTypes":"SWORD"},
             "fabled":{"reforgeName":"Fabled","itemTypes":"SWORD"}}
            """);
        assert reforges.containsAll(List.of("Ancient", "Fabled"));
        assert GuideEnhancementCatalogStore.search(reforges, "fab").equals(List.of("Fabled"));
    }

    private static void enhancementLookupsFilterByItemTypeLevelAndRarity() {
        GuideEnhancementCatalogStore.Catalog catalog = GuideEnhancementCatalogStore.parseCatalog("""
            {"enchants":{
              "SWORD":["sharpness","looting"],
              "HELMET":["growth","protection","aqua_affinity","respiration"],
              "FARMING_TOOL":["cultivating"],
              "FARMING TOOL":["harvesting"],
              "AXE":["efficiency","silk_touch"],
              "PICKAXE":["efficiency","fortune","experience","smelting_touch"],
              "CHESTPLATE":["growth","protection"],
              "LEGGINGS":["growth","protection"],
              "BOOTS":["growth","protection","depth_strider","feather_falling"]
            }}
            """, """
            {"normal":{
              "sharpness":{"loreName":"Sharpness","nbtName":"sharpness","maxLevel":7},
              "looting":{"loreName":"Looting","nbtName":"looting_new","maxLevel":7},
              "growth":{"loreName":"Growth","nbtName":"growth","maxLevel":5},
              "protection":{"loreName":"Protection","nbtName":"protection","maxLevel":5},
              "aqua_affinity":{"loreName":"Aqua Affinity","nbtName":"aqua_affinity","maxLevel":1},
              "respiration":{"loreName":"Respiration","nbtName":"respiration","maxLevel":3},
              "cultivating":{"loreName":"Cultivating","nbtName":"cultivating","maxLevel":5},
              "harvesting":{"loreName":"Harvesting","nbtName":"harvesting","maxLevel":5},
              "efficiency":{"loreName":"Efficiency","nbtName":"efficiency","maxLevel":5},
              "silk_touch":{"loreName":"Silk Touch","nbtName":"silk_touch","maxLevel":1},
              "fortune":{"loreName":"Fortune","nbtName":"fortune","maxLevel":3},
              "experience":{"loreName":"Experience","nbtName":"experience","maxLevel":3},
              "smelting_touch":{"loreName":"Smelting Touch","nbtName":"smelting_touch","maxLevel":1},
              "depth_strider":{"loreName":"Depth Strider","nbtName":"depth_strider","maxLevel":3},
              "feather_falling":{"loreName":"Feather Falling","nbtName":"feather_falling","maxLevel":5}
            }}
            """, """
            {
              "ancient":{"reforgeName":"Ancient","itemTypes":"SWORD","requiredRarities":["EPIC"]},
              "sharp":{"reforgeName":"Sharp","itemTypes":"SWORD","requiredRarities":["EPIC"]},
              "fabled":{"reforgeName":"Fabled","itemTypes":"SWORD","requiredRarities":["LEGENDARY"]},
              "pure":{"reforgeName":"Pure","itemTypes":"ARMOR","requiredRarities":["RARE"]},
              "spicy":{"reforgeName":"Spicy","itemTypes":"SWORD/ROD","requiredRarities":["LEGENDARY"]},
              "refined":{"reforgeName":"Refined","itemTypes":"PICKAXE","requiredRarities":["EPIC"]},
              "fortified":{"reforgeName":"Fortified","itemTypes":"EQUIPMENT","requiredRarities":["RARE"]}
            }
            """);
        ItemCatalogStore.Item epicSword = new ItemCatalogStore.Item("TEST_SWORD", "Test Sword",
            List.of("EPIC SWORD"), "minecraft:diamond_sword");
        ItemCatalogStore.Item rareHelmet = new ItemCatalogStore.Item("TEST_HELMET", "Test Helmet",
            List.of("RARE HELMET"), "minecraft:diamond_helmet");
        ItemCatalogStore.Item unknownRaritySword = new ItemCatalogStore.Item("TEST_SWORD", "Test Sword",
            List.of("Sword description"), "minecraft:diamond_sword");
        ItemCatalogStore.Item fishingRod = new ItemCatalogStore.Item("TEST_FISHING_ROD", "Test Fishing Rod",
            List.of("LEGENDARY FISHING ROD"), "minecraft:fishing_rod");
        ItemCatalogStore.Item drill = new ItemCatalogStore.Item("GEMSTONE_DRILL_1", "Gemstone Drill",
            List.of("EPIC PICKAXE"), "minecraft:diamond_pickaxe");
        ItemCatalogStore.Item ring = new ItemCatalogStore.Item("WOLF_RING", "Wolf Ring",
            List.of("RARE ACCESSORY"), "minecraft:skull");
        ItemCatalogStore.Item farmingTool = new ItemCatalogStore.Item("TEST_HOE", "Test Hoe",
            List.of("RARE HOE"), "minecraft:diamond_hoe");
        ItemCatalogStore.Item cleaver = new ItemCatalogStore.Item("CLEAVER", "Cleaver",
            List.of("EPIC SWORD"), "minecraft:diamond_sword");
        ItemCatalogStore.Item rareCleaver = new ItemCatalogStore.Item("CLEAVER", "Cleaver",
            List.of("RARE SWORD"), "minecraft:diamond_sword");

        List<GuideEnhancementCatalogStore.LookupOption> swordEnchants =
            GuideEnhancementCatalogStore.enchantOptions(catalog, epicSword, "sharpness");
        assert swordEnchants.size() == 7;
        assert swordEnchants.get(0).value().equals("Sharpness I");
        assert swordEnchants.get(6).value().equals("Sharpness VII");
        assert GuideEnhancementCatalogStore.recommendedEnchantOptions(catalog, epicSword).stream()
            .map(GuideEnhancementCatalogStore.LookupOption::value).toList()
            .equals(List.of("Sharpness V", "Looting III"));
        assert GuideEnhancementCatalogStore.enchantOptions(catalog, rareHelmet, "sharpness").isEmpty();
        assert GuideEnhancementCatalogStore.enchantOptions(catalog, rareHelmet, "growth").size() == 5;
        assert GuideEnhancementCatalogStore.recommendedEnchantOptions(catalog, rareHelmet).stream()
            .map(GuideEnhancementCatalogStore.LookupOption::value).toList().equals(List.of(
                "Protection V", "Growth V", "Aqua Affinity I", "Respiration III"));
        List<GuideEnhancementCatalogStore.LookupOption> farmingEnchants =
            GuideEnhancementCatalogStore.enchantOptions(catalog, farmingTool, "ing");
        assert farmingEnchants.stream().anyMatch(option -> option.value().equals("Cultivating I"));
        assert farmingEnchants.stream().anyMatch(option -> option.value().equals("Harvesting I"));
        assert GuideEnhancementCatalogStore.recommendedEnchantOptions(catalog, farmingTool).stream()
            .map(GuideEnhancementCatalogStore.LookupOption::value).toList()
            .equals(List.of("Harvesting V"));

        List<GuideEnhancementCatalogStore.LookupOption> swordReforges =
            GuideEnhancementCatalogStore.reforgeOptions(catalog, epicSword, "");
        assert swordReforges.stream().map(GuideEnhancementCatalogStore.LookupOption::value)
            .toList().equals(List.of("Ancient", "Sharp"));
        assert GuideEnhancementCatalogStore.reforgeOptions(catalog, rareHelmet, "")
            .stream().map(GuideEnhancementCatalogStore.LookupOption::value).toList().equals(List.of("Pure"));
        assert GuideEnhancementCatalogStore.reforgeOptions(catalog, unknownRaritySword, "").isEmpty();
        assert GuideEnhancementCatalogStore.reforgeOptions(catalog, fishingRod, "")
            .stream().anyMatch(option -> option.value().equals("Spicy"));
        assert GuideEnhancementCatalogStore.reforgeOptions(catalog, drill, "")
            .stream().anyMatch(option -> option.value().equals("Refined"));
        assert GuideEnhancementCatalogStore.reforgeOptions(catalog, ring, "")
            .stream().anyMatch(option -> option.value().equals("Fortified"));
        assert GuideEnhancementCatalogStore.recommendedReforgeOptions(catalog, cleaver).stream()
            .map(GuideEnhancementCatalogStore.LookupOption::value).toList().equals(List.of("Sharp"));
        assert GuideEnhancementCatalogStore.recommendedReforgeOptions(catalog, rareCleaver).isEmpty();
        assert GuideEnhancementCatalogStore.recommendedReforgeOptions(catalog, epicSword).isEmpty();
    }

    private static void editorKeybindingRoutingKeepsCtrlKOnAddStep() {
        int control = com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL;
        int shift = com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT;
        assert GuideEditorShortcuts.actionFor(
            com.mojang.blaze3d.platform.InputConstants.KEY_K, control) ==
            GuideEditorShortcuts.Action.ADD_STEP;
        assert GuideEditorShortcuts.actionFor(
            com.mojang.blaze3d.platform.InputConstants.KEY_I, control | shift) ==
            GuideEditorShortcuts.Action.OPEN_QUICK_ACTIONS;
        assert GuideEditorShortcuts.actionFor(
            com.mojang.blaze3d.platform.InputConstants.KEY_Z, control | shift) ==
            GuideEditorShortcuts.Action.REDO;
        assert GuideEditorShortcuts.actionFor(
            com.mojang.blaze3d.platform.InputConstants.KEY_K, 0) == null;
    }

    private static void startValidationFindsTheInvalidStep() {
        assert GuideStartPlan.invalidStepIndex(
            "data.steps[189]: must be valid to one and only one schema, but 0 found", 211) == 189;
        assert GuideStartPlan.invalidStepIndex("Guide is invalid.", 211) == -1;
        assert GuideStartPlan.invalidStepIndex("data.steps[211]: invalid", 211) == -1;
    }

    private static void freshDraftCreationUsesUnusedNames() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("bingohelper-fresh-draft");
        try {
            GuideDraft existing = GuideDraft.create("Original");
            Path originalPath = GuideDraftStore.saveNew(temporaryDirectory, "copy-draft.json", existing);
            GuideDraft copy = GuideDraft.create("Copy");
            Path copyPath = GuideDraftStore.saveNewUnique(temporaryDirectory, "copy-draft", copy);
            assert copyPath.getFileName().toString().equals("copy-draft-1.json");
            assert GuideDraftStore.load(temporaryDirectory, originalPath).name().equals("Original");
            assert GuideDraftStore.load(temporaryDirectory, copyPath).name().equals("Copy");
        } finally {
            deleteTree(temporaryDirectory);
        }
    }

    private static void stepSelectionSupportsSingleRangeAndToggleClicks() {
        StepSelection.State state = StepSelection.click(java.util.Set.of(), -1, -1, 1,
            StepSelection.Mode.SINGLE, 6);
        assert state.selected().equals(java.util.Set.of(1));
        assert state.primary() == 1 && state.anchor() == 1;

        state = StepSelection.click(state.selected(), state.primary(), state.anchor(), 4,
            StepSelection.Mode.RANGE, 6);
        assert state.selected().equals(java.util.Set.of(1, 2, 3, 4));
        assert state.primary() == 4 && state.anchor() == 1;

        state = StepSelection.click(state.selected(), state.primary(), state.anchor(), 2,
            StepSelection.Mode.TOGGLE, 6);
        assert state.selected().equals(java.util.Set.of(1, 3, 4));
        assert state.primary() == 4 && state.anchor() == 1;

        state = StepSelection.click(state.selected(), state.primary(), state.anchor(), 0,
            StepSelection.Mode.TOGGLE, 6);
        assert state.selected().equals(java.util.Set.of(0, 1, 3, 4));
        assert state.primary() == 0 && state.anchor() == 0;
    }

    private static void activeGuideDraftMatchingPrefersLatestNameMatchAndStableHash() throws Exception {
        GuideDraft active = GuideDraft.create("Current");
        active.root().getAsJsonObject("data").addProperty("stepIndex", 4);
        String initialHash = GuideProjectStore.activeGuideHash(active);
        active.root().getAsJsonObject("data").addProperty("stepIndex", 0);
        assert GuideProjectStore.activeGuideHash(active).equals(initialHash);

        Path temporaryDirectory = Files.createTempDirectory("bingohelper-draft-match");
        Path draftDirectory = temporaryDirectory.resolve("drafts");
        Path projectDirectory = temporaryDirectory.resolve("projects");
        try {
            GuideDraft exact = GuideDraft.parse(active.toJson());
            exact.setName("Renamed saved draft");
            JsonObject exactProject = GuideProjectStore.create(exact);
            GuideProjectStore.setActiveGuideHash(exactProject, initialHash);
            Path oldPath = GuideDraftStore.save(draftDirectory, "older.json", exact);
            GuideProjectStore.save(projectDirectory, "older.json", exactProject, exact);

            GuideDraft newer = GuideDraft.create("Current");
            JsonObject differentStep = messageStep();
            differentStep.addProperty("instruction", "Different active version");
            newer.addStep(differentStep, 0);
            JsonObject newerProject = GuideProjectStore.create(newer);
            GuideProjectStore.setActiveGuideHash(newerProject, GuideProjectStore.activeGuideHash(newer));
            Path newPath = GuideDraftStore.save(draftDirectory, "newer.json", newer);
            GuideProjectStore.save(projectDirectory, "newer.json", newerProject, newer);
            Files.setLastModifiedTime(oldPath, FileTime.fromMillis(1_000));
            Files.setLastModifiedTime(newPath, FileTime.fromMillis(2_000));
            assert GuideDraftStore.matchingGuideName(draftDirectory, "current").equals(List.of(newPath));

            GuideDraftStore.ActiveGuideMatch match = GuideDraftStore.findActiveGuideMatch(
                draftDirectory, projectDirectory, active).orElseThrow();
            assert match.path().equals(oldPath);
            assert !match.changed();

            active.addStep(messageStep(), 0);
            assert !GuideProjectStore.activeGuideHash(active).equals(initialHash);
            match = GuideDraftStore.findActiveGuideMatch(draftDirectory, projectDirectory, active).orElseThrow();
            assert match.path().equals(newPath);
            assert match.changed();
        } finally {
            deleteTree(temporaryDirectory);
        }
    }

    private static void guideEditsCanBeUndoneAndRedone() {
        GuideDraft draft = GuideDraft.create("History");
        JsonObject step = messageStep();
        step.addProperty("instruction", "Original");
        draft.addStep(step, 0);

        draft.checkpoint();
        draft.step(0).addProperty("instruction", "Edited");
        assert draft.undo();
        assert draft.step(0).get("instruction").getAsString().equals("Original");
        assert draft.redo();
        assert draft.step(0).get("instruction").getAsString().equals("Edited");

        draft.addStep(GuideStepType.CAKE.createStep(), 1);
        assert draft.undo();
        assert draft.steps().size() == 1;
        assert draft.redo();
        assert draft.steps().size() == 2;
    }

    private static void requirementSetsPreserveCompatibleItemMaps() {
        JsonObject items = new JsonObject();
        JsonArray lore = new JsonArray();
        lore.add("Sharpness V");
        items.add("ASPECT_OF_THE_END", lore);
        JsonObject set = GuideRequirementSetStore.create("Sword Enchants", "enchant", items);
        JsonObject reopened = GuideRequirementSetStore.parse(set.toString());
        assert reopened.get("name").getAsString().equals("Sword Enchants");
        assert reopened.get("type").getAsString().equals("enchant");
        assert reopened.getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END")
            .get(0).getAsString().equals("Sharpness V");
        reopened.getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END").add("Smite V");
        assert items.getAsJsonArray("ASPECT_OF_THE_END").size() == 1;
        assert GuideRequirementSetStore.fileName("Sword Enchants").equals("sword-enchants.json");

        boolean rejected = false;
        try {
            GuideRequirementSetStore.parse("{\"formatVersion\":1,\"name\":3,\"type\":\"enchant\",\"items\":{}}");
        } catch (IllegalArgumentException exception) {
            rejected = true;
        }
        assert rejected;
    }

    private static void multiStepMovesPreserveSelectionOrder() {
        GuideDraft draft = GuideDraft.create("Move group");
        for (int i = 0; i < 5; i++) {
            JsonObject step = messageStep();
            step.addProperty("instruction", "Step " + i);
            draft.addStep(step, i);
        }
        List<String> originalIds = draft.stepIds();
        assert draft.moveSteps(List.of(1, 3), 1).equals(List.of(2, 4));
        assert draft.step(0).get("instruction").getAsString().equals("Step 0");
        assert draft.step(1).get("instruction").getAsString().equals("Step 2");
        assert draft.stepId(1).equals(originalIds.get(2));
        assert draft.step(2).get("instruction").getAsString().equals("Step 1");
        assert draft.step(3).get("instruction").getAsString().equals("Step 4");
        assert draft.step(4).get("instruction").getAsString().equals("Step 3");
        assert draft.undo();
        assert draft.step(1).get("instruction").getAsString().equals("Step 1");
        assert draft.stepIds().equals(originalIds);
    }

    private static void nestedProjectFoldersKeepRuntimeGuideMetadataSeparate() throws Exception {
        GuideDraft draft = GuideDraft.create("Project");
        for (int i = 0; i < 2; i++) {
            JsonObject step = messageStep();
            step.addProperty("instruction", "Step " + i);
            draft.addStep(step, i);
        }
        JsonObject project = GuideProjectStore.create(draft);
        String firstStepId = draft.stepId(0);
        GuideProjectStore.createFolder(project, "root", "Planning");
        JsonObject planning = project.getAsJsonObject("root").getAsJsonArray("children")
            .get(2).getAsJsonObject();
        String planningId = planning.get("id").getAsString();
        GuideProjectStore.createFolder(project, planningId, "Nested");
        String nestedId = planning.getAsJsonArray("children").get(0).getAsJsonObject()
            .get("id").getAsString();
        GuideProjectStore.moveSteps(project, List.of(firstStepId), nestedId);
        assert GuideProjectStore.rows(project).stream().anyMatch(row -> row.id().equals(firstStepId) && row.depth() == 3);

        GuideProjectStore.duplicateFolder(project, planningId, draft);
        assert draft.steps().size() == 3;
        assert !draft.stepId(2).equals(firstStepId);
        assert draft.step(2).get("instruction").getAsString().equals(draft.step(0).get("instruction").getAsString());
        GuideProjectStore.reconcile(project, draft);
        assert project.getAsJsonArray("stepIds").size() == 3;
        JsonObject reopened = GuideProjectStore.parseProject(project.toString(), draft);
        assert GuideProjectStore.rows(reopened).stream().anyMatch(row -> row.id().equals(firstStepId) && row.depth() == 3);
        boolean rejectedCycle = false;
        try {
            GuideProjectStore.moveFolder(project, planningId, nestedId);
        } catch (IllegalArgumentException exception) {
            rejectedCycle = true;
        }
        assert rejectedCycle;
        GuideProjectStore.deleteFolder(project, planningId);
        assert GuideProjectStore.rows(project).stream().anyMatch(row -> row.id().equals(firstStepId));
        assert !draft.root().has("root");
        assert !draft.toJson().contains("stepIds");
        assert GuideDraftStore.validationErrors(draft.toJson()).isEmpty();
    }

    private static void duplicatingFoldersKeepsStaleStepReferencesAligned() {
        GuideDraft draft = GuideDraft.create("Stale folder reference");
        draft.addStep(messageStep(), 0);
        JsonObject project = GuideProjectStore.create(draft);
        GuideProjectStore.createFolder(project, "root", "Source");
        JsonObject source = project.getAsJsonObject("root").getAsJsonArray("children")
            .get(1).getAsJsonObject();
        String sourceId = source.get("id").getAsString();
        GuideProjectStore.moveSteps(project, List.of(draft.stepId(0)), sourceId);

        JsonObject stale = new JsonObject();
        stale.addProperty("type", "step");
        stale.addProperty("stepId", "missing-step-id");
        JsonArray children = new JsonArray();
        children.add(stale);
        children.addAll(source.getAsJsonArray("children"));
        source.add("children", children);

        GuideProjectStore.duplicateFolder(project, sourceId, draft);
        String copiedStepId = draft.stepId(1);
        GuideProjectStore.reconcile(project, draft);
        assert draft.steps().size() == 2;
        assert GuideProjectStore.rows(project).stream()
            .anyMatch(row -> row.type().equals("step") && row.id().equals(copiedStepId));
    }

    private static void libraryFolderTemplatesInsertAsIndependentEditableCopies() {
        GuideDraft source = GuideDraft.create("Source");
        for (int i = 0; i < 2; i++) {
            JsonObject step = messageStep();
            step.addProperty("instruction", "Saved " + i);
            source.addStep(step, i);
        }
        JsonObject sourceProject = GuideProjectStore.create(source);
        GuideProjectStore.createFolder(sourceProject, "root", "Sequence");
        JsonObject sequence = sourceProject.getAsJsonObject("root").getAsJsonArray("children")
            .get(2).getAsJsonObject();
        GuideProjectStore.createFolder(sourceProject, sequence.get("id").getAsString(), "Nested");
        String nestedId = sequence.getAsJsonArray("children").get(0).getAsJsonObject().get("id").getAsString();
        GuideProjectStore.moveSteps(sourceProject, source.stepIds(), nestedId);
        GuideProjectStore.addPlaceReference(sourceProject, source.stepId(0), "workshop", true, 1);
        JsonObject template = GuideProjectStore.templateForFolder(sourceProject,
            sequence.get("id").getAsString(), source);
        JsonObject libraryItem = GuideLibraryStore.create("Reusable Sequence", "Description", "Mining",
            List.of("mining", "tool"), template);
        JsonObject importedItem = GuideLibraryStore.parse(libraryItem.toString());
        assert importedItem.get("category").getAsString().equals("Mining");
        assert importedItem.getAsJsonArray("tags").size() == 2;

        GuideDraft destination = GuideDraft.create("Destination");
        JsonObject keep = GuideStepType.CAKE.createStep();
        keep.addProperty("instruction", "Do not overwrite");
        destination.addStep(keep, 0);
        JsonObject destinationProject = GuideProjectStore.create(destination);
        GuideProjectStore.insertTemplate(destinationProject, importedItem.getAsJsonObject("root"),
            destination, "root", 1);
        assert destination.steps().size() == 3;
        assert destination.step(0).get("instruction").getAsString().equals("Do not overwrite");
        assert destination.step(1).get("instruction").getAsString().equals("Saved 0");
        assert GuideProjectStore.placeReferences(destinationProject).getAsJsonArray(destination.stepId(1))
            .get(0).getAsJsonObject().get("placeId").getAsString().equals("workshop");
        assert GuideProjectStore.rows(destinationProject).stream().anyMatch(row ->
            row.type().equals("folder") && row.name().equals("Nested") && row.depth() == 2);
        destination.step(1).addProperty("instruction", "Edited copy");
        assert importedItem.getAsJsonObject("root").getAsJsonArray("children").get(0)
            .getAsJsonObject().getAsJsonArray("children").get(0).getAsJsonObject()
            .getAsJsonObject("step").get("instruction").getAsString().equals("Saved 0");
        assert GuideDraftStore.validationErrors(destination.toJson()).isEmpty();
    }

    private static void savedPlaceReferencesSurviveProjectReloadAndGuideDuplication() throws Exception {
        GuideDraft draft = GuideDraft.create("Place references");
        draft.addStep(messageStep(), 0);
        JsonObject project = GuideProjectStore.create(draft);
        GuideProjectStore.addPlaceReference(project, draft.stepId(0), "custom-place-id", true, 2, 1);
        GuideProjectStore.addPlaceReference(project, draft.stepId(0), "custom-place-id", true, 2, 1);
        assert GuideProjectStore.placeReferences(project).getAsJsonArray(draft.stepId(0)).size() == 1;

        JsonObject reopened = GuideProjectStore.parseProject(project.toString(),
            GuideDraft.parse(draft.toJson()));
        assert GuideProjectStore.placeReferences(reopened).has(draft.stepId(0));
        GuideDraft duplicate = GuideDraft.parse(draft.toJson());
        JsonObject duplicateProject = GuideProjectStore.copyForDraft(project, draft, duplicate);
        JsonObject refs = GuideProjectStore.placeReferences(duplicateProject);
        assert refs.has(duplicate.stepId(0));
        assert refs.getAsJsonArray(duplicate.stepId(0)).get(0).getAsJsonObject()
            .get("placeId").getAsString().equals("custom-place-id");
        assert refs.getAsJsonArray(duplicate.stepId(0)).get(0).getAsJsonObject()
            .get("entityIndex").getAsInt() == 1;
        assert !refs.has(draft.stepId(0));
    }

    private static void projectNodesMoveRelativeToDropTargets() {
        GuideDraft draft = GuideDraft.create("Drag ordering");
        for (int i = 0; i < 3; i++) draft.addStep(messageStep(), i);
        JsonObject project = GuideProjectStore.create(draft);
        List<String> ids = draft.stepIds();
        GuideProjectStore.moveNodeRelative(project, ids.get(2), ids.get(0), true);
        List<String> reordered = GuideProjectStore.rows(project).stream()
            .filter(row -> row.type().equals("step")).map(GuideProjectStore.Row::id).toList();
        assert reordered.equals(ids);
        GuideProjectStore.moveNodeRelative(project, ids.get(2), ids.get(1), false);
        reordered = GuideProjectStore.rows(project).stream()
            .filter(row -> row.type().equals("step")).map(GuideProjectStore.Row::id).toList();
        assert reordered.equals(ids);
    }

    private static void undoAndRedoRestoreEditorProjectMetadata() {
        GuideDraft draft = GuideDraft.create("Project history");
        draft.addStep(messageStep(), 0);
        JsonObject project = GuideProjectStore.create(draft);
        draft.attachProject(project);

        draft.checkpoint();
        GuideProjectStore.createFolder(project, "root", "Draft");
        assert GuideProjectStore.rows(project).size() == 3;
        assert draft.undo();
        assert GuideProjectStore.rows(project).size() == 2;
        assert GuideProjectStore.rows(project).get(1).type().equals("step");
        assert draft.redo();
        assert GuideProjectStore.rows(project).size() == 3;
        assert GuideProjectStore.rows(project).stream().anyMatch(row -> row.name().equals("Draft"));
        assert !draft.toJson().contains("placeRefs");
    }

    private static void noOpEditCheckpointsCanBeDiscardedSafely() {
        GuideDraft draft = GuideDraft.create("No-op edit");
        draft.addStep(messageStep(), 0);
        draft.attachProject(GuideProjectStore.create(draft));
        draft.checkpoint();
        draft.discardLastCheckpointIfUnchanged();
        assert !draft.canUndo();

        draft.checkpoint();
        draft.setName("Changed");
        draft.discardLastCheckpointIfUnchanged();
        assert draft.canUndo();
        assert draft.undo();
        assert draft.name().equals("No-op edit");
    }

    private static void deletingWaypointsKeepsSavedPlaceReferencesAligned() {
        GuideDraft draft = GuideDraft.create("Waypoint references");
        JsonObject step = messageStep();
        JsonArray points = new JsonArray();
        for (int i = 0; i < 3; i++) {
            JsonObject point = new JsonObject();
            point.addProperty("text", "Point " + i);
            points.add(point);
        }
        JsonObject waypoint = new JsonObject();
        waypoint.add("list", points);
        step.add("waypoint", waypoint);
        draft.addStep(step, 0);
        JsonObject project = GuideProjectStore.create(draft);
        String id = draft.stepId(0);
        GuideProjectStore.addPlaceReference(project, id, "removed", false, 1);
        GuideProjectStore.addPlaceReference(project, id, "shifted", false, 2);
        GuideProjectStore.addPlaceReference(project, id, "navigation", true, 1);

        GuideProjectStore.removeWaypointReferences(project, id, 1);

        JsonArray references = GuideProjectStore.placeReferences(project).getAsJsonArray(id);
        assert references.size() == 2;
        JsonObject shifted = references.get(0).getAsJsonObject();
        assert shifted.get("placeId").getAsString().equals("shifted");
        assert shifted.get("waypointIndex").getAsInt() == 1;
        JsonObject navigation = references.get(1).getAsJsonObject();
        assert navigation.get("placeId").getAsString().equals("navigation");
        assert navigation.get("waypointIndex").getAsInt() == -1;
    }

    private static void togetherGroupsExportAtTheirLastCurrentIndex() {
        GuideDraft draft = togetherDraft(4);
        JsonObject project = attachProject(draft);
        assert draft.setDoTogether(List.of(0, 1, 2)) == 2;

        JsonObject exported = GuideProjectStore.exportGuide(project, draft);
        JsonArray steps = exported.getAsJsonObject("data").getAsJsonArray("steps");
        for (int i = 0; i < 3; i++) {
            assert steps.get(i).getAsJsonObject().getAsJsonObject("async")
                .get("effectiveAt").getAsInt() == 2;
        }
        assert !steps.get(3).getAsJsonObject().has("async");
        assert GuideDraftStore.validationErrors(GuideProjectStore.exportJson(project, draft)).isEmpty();
        assert !exported.toString().contains("doTogetherSets");
        assert !exported.toString().contains("dueHereStepId");
        assert !exported.toString().contains("stepIds");

        GuideDraft endDraft = togetherDraft(4);
        JsonObject endProject = attachProject(endDraft);
        assert endDraft.setDoTogether(List.of(1, 2, 3)) == 3;
        JsonArray endSteps = GuideProjectStore.exportGuide(endProject, endDraft)
            .getAsJsonObject("data").getAsJsonArray("steps");
        for (int i = 1; i < 4; i++) {
            assert endSteps.get(i).getAsJsonObject().getAsJsonObject("async")
                .get("effectiveAt").getAsInt() == 3;
        }
    }

    private static void togetherGroupsKeepExistingAsyncRequirements() {
        GuideDraft draft = togetherDraft(3);
        JsonObject requirements = com.google.gson.JsonParser.parseString(
            "{\"entity\":{\"line\":\"NEAREST\",\"type\":\"Goblin\"},\"waitSeconds\":5}").getAsJsonObject();
        JsonObject async = new JsonObject();
        async.addProperty("effectiveIn", 2);
        async.add("requirements", requirements.deepCopy());
        draft.step(1).add("async", async);
        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(0, 1, 2));

        JsonObject exportedAsync = GuideProjectStore.exportGuide(project, draft)
            .getAsJsonObject("data").getAsJsonArray("steps").get(1).getAsJsonObject()
            .getAsJsonObject("async");
        assert exportedAsync.getAsJsonObject("requirements").equals(requirements);
        assert !exportedAsync.has("effectiveIn");
        assert exportedAsync.get("effectiveAt").getAsInt() == 2;
    }

    private static void togetherGroupsPreservePrerequisiteCommands() {
        GuideDraft draft = togetherDraft(2);
        JsonObject prerequisite = JsonParser.parseString(
            "{\"type\":\"message\",\"instruction\":\"Travel to the hub\","
                + "\"criteria\":\"Welcome\",\"command\":\"/warp hub\"}")
            .getAsJsonObject();
        JsonArray prerequisites = new JsonArray();
        prerequisites.add(prerequisite);
        draft.step(0).add("prerequisites", prerequisites);

        JsonObject reloaded = GuideDraft.parse(draft.toJson()).step(0)
            .getAsJsonArray("prerequisites").get(0).getAsJsonObject();
        assert reloaded.get("command").getAsString().equals("/warp hub");

        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(0, 1));

        JsonObject exportedPrerequisite = GuideProjectStore.exportGuide(project, draft)
            .getAsJsonObject("data").getAsJsonArray("steps").get(0).getAsJsonObject()
            .getAsJsonArray("prerequisites").get(0).getAsJsonObject();
        assert exportedPrerequisite.get("command").getAsString().equals("/warp hub");

        JsonObject edited = GuideInWorldStepEditorModel.buildStep(GuideStepType.MESSAGE.createStep(),
            "Step 0", List.of(GuideInWorldStepEditorModel.Objective.text("MESSAGE", "Dialogue")),
            List.of(prerequisite));
        assert edited.getAsJsonArray("prerequisites").get(0).getAsJsonObject()
            .get("command").getAsString().equals("/warp hub");
    }

    private static void togetherGroupsRecalculateAfterInsertionAndMovement() {
        GuideDraft inserted = togetherDraft(4);
        JsonObject insertedProject = attachProject(inserted);
        inserted.setDoTogether(List.of(1, 2));
        List<String> originalIds = inserted.stepIds();
        inserted.addStep(messageStep(), 0);
        assert inserted.stepIds().get(2).equals(originalIds.get(1));
        assert GuideProjectStore.isDueHere(insertedProject, originalIds.get(2));
        JsonObject insertedExport = GuideProjectStore.exportGuide(insertedProject, inserted);
        assert insertedExport.getAsJsonObject("data").getAsJsonArray("steps").get(2)
            .getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 3;
        assert insertedExport.getAsJsonObject("data").getAsJsonArray("steps").get(3)
            .getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 3;

        GuideDraft movedMember = togetherDraft(5);
        JsonObject memberProject = attachProject(movedMember);
        movedMember.setDoTogether(List.of(0, 1, 2));
        String oldLastMember = movedMember.stepId(2);
        movedMember.moveStep(2, 4);
        JsonArray groups = memberProject.getAsJsonArray("doTogetherSets");
        assert groups.size() == 1;
        assert groups.get(0).getAsJsonObject().getAsJsonArray("stepIds").size() == 2;
        assert GuideProjectStore.isDueHere(memberProject, movedMember.stepId(1));
        assert !GuideProjectStore.isDueHere(memberProject, oldLastMember);
        JsonArray movedExport = GuideProjectStore.exportGuide(memberProject, movedMember)
            .getAsJsonObject("data").getAsJsonArray("steps");
        assert movedExport.get(0).getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 1;
        assert movedExport.get(1).getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 1;
        assert !movedExport.get(4).getAsJsonObject().has("async");

        GuideDraft movedGroup = togetherDraft(5);
        JsonObject groupProject = attachProject(movedGroup);
        movedGroup.setDoTogether(List.of(1, 2, 3));
        List<String> groupIds = movedGroup.stepIds().subList(1, 4);
        movedGroup.moveSteps(List.of(1, 2, 3), -1);
        JsonArray groupedExport = GuideProjectStore.exportGuide(groupProject, movedGroup)
            .getAsJsonObject("data").getAsJsonArray("steps");
        for (int i = 0; i < 3; i++) {
            assert groupedExport.get(i).getAsJsonObject().getAsJsonObject("async")
                .get("effectiveAt").getAsInt() == 2;
        }
        assert GuideProjectStore.isDueHere(groupProject, groupIds.get(2));
    }

    private static void togetherGroupsReconcileAfterDeletion() {
        GuideDraft draft = togetherDraft(5);
        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(1, 2, 3));
        String secondMember = draft.stepId(2);
        String lastMember = draft.stepId(3);
        draft.removeSteps(List.of(0, 4));
        assert GuideProjectStore.isDueHere(project, lastMember);
        JsonArray afterOuterDeletes = GuideProjectStore.exportGuide(project, draft)
            .getAsJsonObject("data").getAsJsonArray("steps");
        for (JsonElement step : afterOuterDeletes) {
            assert step.getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 2;
        }

        draft.removeStep(1);
        assert !draft.stepIds().contains(secondMember);
        assert project.getAsJsonArray("doTogetherSets").size() == 1;
        assert project.getAsJsonArray("doTogetherSets").get(0).getAsJsonObject()
            .getAsJsonArray("stepIds").size() == 2 : project;
        assert GuideProjectStore.isDueHere(project, lastMember);
        draft.removeStep(0);
        assert project.getAsJsonArray("doTogetherSets").isEmpty();
    }

    private static void togetherGroupsSurviveProjectReloadWithStableIdentities() throws Exception {
        GuideDraft draft = togetherDraft(4);
        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(0, 1, 2));
        List<String> ids = draft.stepIds();
        String sidecar = project.toString();
        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        JsonObject reopenedProject = GuideProjectStore.parseProject(sidecar, reopened);
        reopened.attachProject(reopenedProject);

        assert reopened.stepIds().equals(ids);
        assert GuideProjectStore.isDueHere(reopenedProject, ids.get(2));
        JsonArray steps = GuideProjectStore.exportGuide(reopenedProject, reopened)
            .getAsJsonObject("data").getAsJsonArray("steps");
        for (int i = 0; i < 3; i++) {
            assert steps.get(i).getAsJsonObject().getAsJsonObject("async")
                .get("effectiveAt").getAsInt() == 2;
        }
    }

    private static void invalidTogetherGroupsAreRejected() throws Exception {
        GuideDraft draft = togetherDraft(4);
        JsonObject project = attachProject(draft);
        boolean rejected = false;
        try {
            draft.setDoTogether(List.of(0, 2));
        } catch (IllegalArgumentException exception) {
            rejected = true;
        }
        assert rejected;

        draft.setDoTogether(List.of(0, 1));
        JsonObject invalidProject = project.deepCopy();
        JsonObject group = invalidProject.getAsJsonArray("doTogetherSets").get(0).getAsJsonObject();
        JsonArray nonconsecutive = new JsonArray();
        nonconsecutive.add(draft.stepId(0));
        nonconsecutive.add(draft.stepId(2));
        group.add("stepIds", nonconsecutive);
        group.addProperty("dueHereStepId", draft.stepId(2));
        rejected = false;
        try {
            GuideProjectStore.parseProject(invalidProject.toString(), GuideDraft.parse(draft.toJson()));
        } catch (java.io.IOException exception) {
            rejected = true;
        }
        assert rejected;
    }

    private static void editorGroupsRemainIndependentFromDoTogether() {
        GuideDraft draft = togetherDraft(4);
        JsonObject project = attachProject(draft);
        String structuralGroupId = GuideProjectStore.createStepGroup(project, draft, List.of(0, 1), "Optional pair");
        assert GuideProjectStore.isStepGroupSelection(project, draft, List.of(0, 1));
        assert GuideProjectStore.stepGroupForStep(project, draft.stepId(0)).get("groupId").getAsString()
            .equals(structuralGroupId);
        assert project.getAsJsonArray("doTogetherSets").isEmpty();

        draft.setDoTogether(List.of(2, 3));
        assert project.getAsJsonArray("stepGroups").size() == 1;
        assert project.getAsJsonArray("doTogetherSets").size() == 1;
        JsonArray exportedSteps = GuideProjectStore.exportGuide(project, draft)
            .getAsJsonObject("data").getAsJsonArray("steps");
        assert !exportedSteps.get(0).getAsJsonObject().has("async");
        assert !exportedSteps.get(1).getAsJsonObject().has("async");
        assert exportedSteps.get(2).getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 3;
        assert exportedSteps.get(3).getAsJsonObject().getAsJsonObject("async").get("effectiveAt").getAsInt() == 3;
        assert !GuideProjectStore.exportJson(project, draft).contains("stepGroups");

        draft.moveStep(2, 0);
        assert GuideProjectStore.stepGroupForStep(project, draft.stepId(1)).get("groupId").getAsString()
            .equals(structuralGroupId);
    }

    private static void editorGroupsFollowPlaybackOrder() {
        GuideDraft draft = togetherDraft(6);
        JsonObject project = attachProject(draft);
        String originalExport = GuideProjectStore.exportJson(project, draft);
        String groupId = GuideProjectStore.createStepGroup(project, draft, List.of(2, 3, 4), "Middle");

        List<String> expected = List.of("root", draft.stepId(0), draft.stepId(1), groupId,
            draft.stepId(2), draft.stepId(3), draft.stepId(4), draft.stepId(5));
        assert GuideProjectStore.rows(project).stream().map(GuideProjectStore.Row::id).toList().equals(expected);
        assert GuideProjectStore.exportJson(project, draft).equals(originalExport);

        GuideProjectStore.toggleStepGroupCollapsed(project, draft, groupId);
        assert GuideProjectStore.rows(project).stream().map(GuideProjectStore.Row::id).toList()
            .equals(List.of("root", draft.stepId(0), draft.stepId(1), groupId, draft.stepId(5)));
        assert GuideProjectStore.exportJson(project, draft).equals(originalExport);
        GuideProjectStore.toggleStepGroupCollapsed(project, draft, groupId);
        GuideProjectStore.removeStepGroup(project, draft, groupId);
        assert GuideProjectStore.rows(project).stream().map(GuideProjectStore.Row::id).toList()
            .equals(List.of("root", draft.stepId(0), draft.stepId(1), draft.stepId(2),
                draft.stepId(3), draft.stepId(4), draft.stepId(5)));
        assert GuideProjectStore.exportJson(project, draft).equals(originalExport);

        GuideDraft folderDraft = togetherDraft(6);
        JsonObject folderProject = attachProject(folderDraft);
        GuideProjectStore.createFolder(folderProject, "root", "Middle steps");
        String folderId = folderProject.getAsJsonObject("root").getAsJsonArray("children")
            .get(6).getAsJsonObject().get("id").getAsString();
        GuideProjectStore.moveSteps(folderProject,
            List.of(folderDraft.stepId(2), folderDraft.stepId(3), folderDraft.stepId(4)), folderId);
        String folderGroupId = GuideProjectStore.createStepGroup(folderProject, folderDraft,
            List.of(2, 3, 4), "Folder group");
        List<GuideProjectStore.Row> folderRows = GuideProjectStore.rows(folderProject);
        assert folderRows.stream().filter(row -> row.type().equals("step"))
            .map(GuideProjectStore.Row::id).toList().equals(folderDraft.stepIds());
        int folderRowIndex = folderRows.stream().map(GuideProjectStore.Row::id).toList().indexOf(folderId);
        assert folderRows.get(folderRowIndex + 1).id().equals(folderGroupId);

        boolean rejected = false;
        try {
            GuideProjectStore.createStepGroup(project, draft, List.of(1, 3), "Not neighbors");
        } catch (IllegalArgumentException exception) {
            rejected = true;
        }
        assert rejected;
        assert project.getAsJsonArray("stepGroups").isEmpty();
    }

    private static void creatingFolderKeepsSelectedNeighboringStepsInPlaybackOrder() {
        GuideDraft draft = togetherDraft(5);
        JsonObject project = attachProject(draft);
        String firstSelectedId = draft.stepId(1);
        String secondSelectedId = draft.stepId(2);

        String folderId = GuideProjectStore.createFolderWithSteps(project, draft, "root", "Selected steps",
            List.of(1, 2));
        List<GuideProjectStore.Row> rows = GuideProjectStore.rows(project);
        assert rows.stream().map(GuideProjectStore.Row::id).toList().equals(List.of(
            "root", draft.stepId(0), folderId, firstSelectedId, secondSelectedId, draft.stepId(3), draft.stepId(4)))
            : rows;
        assert rows.stream().map(GuideProjectStore.Row::type).toList().equals(List.of(
            "folder", "step", "folder", "step", "step", "step", "step"));
        assert rows.stream().filter(row -> row.type().equals("step") &&
            (row.id().equals(firstSelectedId) || row.id().equals(secondSelectedId)))
            .allMatch(row -> folderId.equals(row.parentId()));
        assert GuideProjectStore.exportGuide(project, draft).getAsJsonObject("data")
            .getAsJsonArray("steps").size() == 5;

        boolean rejected = false;
        try {
            GuideProjectStore.createFolderWithSteps(project, draft, "root", "Empty", List.of());
        } catch (IllegalArgumentException expected) {
            rejected = expected.getMessage().equals("Select steps first.");
        }
        assert rejected;
        rejected = false;
        try {
            GuideProjectStore.createFolderWithSteps(project, draft, "root", "Not neighboring", List.of(0, 2));
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assert rejected;
    }

    private static void createdFolderProjectSurvivesDiskReload() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("bingohelper-folder-reopen");
        Path draftDirectory = temporaryDirectory.resolve("drafts");
        Path projectDirectory = temporaryDirectory.resolve("projects");
        try {
            GuideDraft draft = togetherDraft(5);
            JsonObject project = attachProject(draft);
            String folderId = GuideProjectStore.createFolderWithSteps(project, draft, "root", "Saved folder",
                List.of(1, 2));
            String fileName = "folder-reopen.json";
            List<String> expectedOrder = GuideProjectStore.rows(project).stream()
                .map(GuideProjectStore.Row::id).toList();
            GuideDraftStore.save(draftDirectory, fileName, draft);
            GuideProjectStore.save(projectDirectory, fileName, project, draft);

            Path savedDraftPath = draftDirectory.resolve(fileName);
            GuideDraft reopenedDraft = GuideDraftStore.load(draftDirectory, savedDraftPath);
            JsonObject reopenedProject = GuideProjectStore.load(projectDirectory, fileName, reopenedDraft);
            List<GuideProjectStore.Row> reopenedRows = GuideProjectStore.rows(reopenedProject);
            assert reopenedRows.stream().map(GuideProjectStore.Row::id).toList().equals(expectedOrder);
            assert reopenedRows.stream().anyMatch(row -> row.id().equals(folderId) &&
                row.type().equals("folder") && row.name().equals("Saved folder"));
            assert reopenedRows.stream().filter(row -> row.type().equals("step") &&
                (row.id().equals(reopenedDraft.stepId(1)) || row.id().equals(reopenedDraft.stepId(2))))
                .allMatch(row -> folderId.equals(row.parentId()));
        } finally {
            deleteTree(temporaryDirectory);
        }
    }

    private static void folderAndGroupNodeTogglesUpdateExpansionState() {
        GuideDraft draft = togetherDraft(4);
        JsonObject project = attachProject(draft);
        String folderId = GuideProjectStore.createFolderWithSteps(project, draft, "root", "Folder", List.of(0, 1));
        String groupId = GuideProjectStore.createStepGroup(project, draft, List.of(2, 3), "Group");

        assert GuideProjectStore.isNodeExpanded(project, folderId, "folder");
        assert !GuideProjectStore.toggleNode(project, draft, folderId, "folder");
        assert !GuideProjectStore.rows(project).stream().anyMatch(row ->
            row.type().equals("step") && row.parentId().equals(folderId));
        assert GuideProjectStore.toggleNode(project, draft, folderId, "folder");

        assert GuideProjectStore.isNodeExpanded(project, groupId, "group");
        assert !GuideProjectStore.toggleNode(project, draft, groupId, "group");
        assert !GuideProjectStore.rows(project).stream().anyMatch(row ->
            row.type().equals("step") && row.parentId().equals(groupId));
        assert GuideProjectStore.toggleNode(project, draft, groupId, "group");

        GuideProjectStore.renameFolder(project, folderId, "Renamed folder");
        assert GuideProjectStore.rows(project).stream().anyMatch(row ->
            row.id().equals(folderId) && row.name().equals("Renamed folder"));
        GuideProjectStore.renameStepGroup(project, draft, groupId, "Renamed group");
        assert GuideProjectStore.rows(project).stream().anyMatch(row ->
            row.id().equals(groupId) && row.name().equals("Renamed group"));
        GuideProjectStore.removeStepGroup(project, draft, groupId);
        GuideProjectStore.deleteFolder(project, folderId);
        assert GuideProjectStore.rows(project).stream().noneMatch(row ->
            row.id().equals(groupId) || row.id().equals(folderId));
    }

    private static void doTogetherKeepsEveryTreeRowInPlaybackOrder() {
        GuideDraft draft = togetherDraft(6);
        JsonObject project = attachProject(draft);
        String structuralGroup = GuideProjectStore.createStepGroup(project, draft, List.of(1, 2), "Visual folder");
        List<String> expected = List.of("root", draft.stepId(0), structuralGroup, draft.stepId(1), draft.stepId(2),
            draft.stepId(3), draft.stepId(4), draft.stepId(5));

        draft.setDoTogether(List.of(1, 2, 3));
        List<GuideProjectStore.Row> groupedRows = GuideProjectStore.rows(project);
        assert groupedRows.stream().map(GuideProjectStore.Row::id).toList().equals(expected) : groupedRows;
        assert groupedRows.stream().filter(row -> row.type().equals("step")).count() == 6;
        assert GuideProjectStore.isDueHere(project, draft.stepId(3));
        assert !GuideProjectStore.isDueHere(project, draft.stepId(4));

        GuideProjectStore.clearDoTogetherContaining(project, draft, List.of(2));
        List<GuideProjectStore.Row> ungroupedRows = GuideProjectStore.rows(project);
        assert ungroupedRows.stream().map(GuideProjectStore.Row::id).toList().equals(expected) : ungroupedRows;
        assert ungroupedRows.stream().filter(row -> row.type().equals("step")).count() == 6;
    }

    private static void doTogetherSetInMiddleKeepsEveryStepRowVisibleAndInOrder() {
        GuideDraft draft = togetherDraft(7);
        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(2, 3, 4));
        List<GuideProjectStore.Row> rows = GuideProjectStore.rows(project);
        List<String> ids = rows.stream().map(GuideProjectStore.Row::id).toList();
        List<String> expected = List.of("root", draft.stepId(0), draft.stepId(1), draft.stepId(2),
            draft.stepId(3), draft.stepId(4), draft.stepId(5), draft.stepId(6));
        assert ids.equals(expected) : ids;
        assert rows.stream().filter(row -> row.type().equals("step")).count() == 7;
        assert GuideProjectStore.isDueHere(project, draft.stepId(4));
        assert !GuideProjectStore.isDueHere(project, draft.stepId(3));
        assert !GuideProjectStore.isDueHere(project, draft.stepId(5));
        assert GuideProjectStore.isDoTogetherMember(project, draft.stepId(2));
        assert GuideProjectStore.isDoTogetherMember(project, draft.stepId(3));
        assert GuideProjectStore.isDoTogetherMember(project, draft.stepId(4));
        assert !GuideProjectStore.isDoTogetherMember(project, draft.stepId(1));
        assert !GuideProjectStore.isDoTogetherMember(project, draft.stepId(5));

        GuideProjectStore.clearDoTogetherContaining(project, draft, List.of(3));
        List<String> clearedIds = GuideProjectStore.rows(project).stream()
            .map(GuideProjectStore.Row::id).toList();
        assert clearedIds.equals(expected) : clearedIds;
        assert GuideProjectStore.rows(project).stream()
            .filter(row -> row.type().equals("step")).count() == 7;
    }

    private static void startPlanKeepsNormalSelectedStep() {
        GuideDraft draft = togetherDraft(3);
        JsonObject project = attachProject(draft);

        GuideStartPlan plan = GuideStartPlan.create(project, draft, 1);

        assert plan.canStart() : plan.errors();
        assert plan.startIndex() == 1;
        assert GuideDraftStore.validationErrors(plan.guideJson()).isEmpty();
    }

    private static void startPlanRewindsToFirstDoTogetherStep() {
        GuideDraft draft = togetherDraft(5);
        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(1, 2, 3));

        GuideStartPlan plan = GuideStartPlan.create(project, draft, 2);

        assert plan.canStart() : plan.errors();
        assert plan.startIndex() == 1;
        JsonArray exportedSteps = com.google.gson.JsonParser.parseString(plan.guideJson())
            .getAsJsonObject().getAsJsonObject("data").getAsJsonArray("steps");
        for (int i = 1; i <= 3; i++) {
            assert exportedSteps.get(i).getAsJsonObject().getAsJsonObject("async")
                .get("effectiveAt").getAsInt() == 3;
        }
    }

    private static void startPlanRejectsInvalidGuide() {
        GuideDraft draft = togetherDraft(1);
        draft.step(0).addProperty("criteria", " ");

        GuideStartPlan plan = GuideStartPlan.create(attachProject(draft), draft, 0);

        assert !plan.canStart();
        assert !plan.errors().isEmpty();
        assert plan.startIndex() == 0;
    }

    private static void editorGroupsKeepStableMembershipAfterReloadAndDeletion() throws Exception {
        GuideDraft draft = togetherDraft(5);
        JsonObject project = attachProject(draft);
        List<String> members = List.of(draft.stepId(0), draft.stepId(1), draft.stepId(2));
        String groupId = GuideProjectStore.createStepGroup(project, draft, List.of(0, 1, 2), "Neighbors");
        String saved = project.toString();
        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        JsonObject reopenedProject = GuideProjectStore.parseProject(saved, reopened);
        reopened.attachProject(reopenedProject);
        assert reopened.stepIds().equals(draft.stepIds());
        assert GuideProjectStore.isStepGroupSelection(reopenedProject, reopened, List.of(0, 1, 2));
        assert GuideProjectStore.stepGroupForStep(reopenedProject, members.get(2)).get("groupId").getAsString()
            .equals(groupId);

        reopened.removeStep(1);
        JsonArray remaining = reopenedProject.getAsJsonArray("stepGroups").get(0).getAsJsonObject()
            .getAsJsonArray("stepIds");
        assert remaining.size() == 2;
        assert remaining.get(0).getAsString().equals(members.get(0));
        assert remaining.get(1).getAsString().equals(members.get(2));
        reopened.removeStep(reopened.stepIds().indexOf(members.get(0)));
        assert reopenedProject.getAsJsonArray("stepGroups").size() == 1;
        assert reopenedProject.getAsJsonArray("stepGroups").get(0).getAsJsonObject()
            .getAsJsonArray("stepIds").get(0).getAsString().equals(members.get(2));
    }

    private static void editorGroupsCollapseNestAndPersistHierarchy() throws Exception {
        GuideDraft draft = togetherDraft(4);
        JsonObject project = attachProject(draft);
        String firstGroup = GuideProjectStore.createStepGroup(project, draft, List.of(0, 1), "First pair");
        String secondGroup = GuideProjectStore.createStepGroup(project, draft, List.of(2, 3), "Second pair");
        String parentGroup = GuideProjectStore.createParentStepGroup(project, draft,
            List.of(firstGroup, secondGroup), "Both pairs");

        assert GuideProjectStore.stepGroupById(project, firstGroup).get("parentGroupId").getAsString()
            .equals(parentGroup);
        assert GuideProjectStore.stepGroupById(project, secondGroup).get("parentGroupId").getAsString()
            .equals(parentGroup);
        assert GuideProjectStore.stepGroupStepCount(project, parentGroup) == 4;
        List<GuideProjectStore.Row> expandedRows = GuideProjectStore.rows(project);
        assert expandedRows.stream().filter(row -> row.type().equals("group")).count() == 3;
        assert expandedRows.stream().filter(row -> row.type().equals("step")).count() == 4;

        GuideProjectStore.toggleStepGroupCollapsed(project, draft, parentGroup);
        assert GuideProjectStore.rows(project).stream()
            .filter(row -> row.type().equals("step") || row.type().equals("group")).count() == 1;
        String saved = project.toString();
        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        JsonObject reopenedProject = GuideProjectStore.parseProject(saved, reopened);
        reopened.attachProject(reopenedProject);
        assert GuideProjectStore.stepGroupById(reopenedProject, parentGroup).get("collapsed").getAsBoolean();
        assert GuideProjectStore.stepGroupById(reopenedProject, firstGroup).get("parentGroupId").getAsString()
            .equals(parentGroup);

        GuideProjectStore.toggleStepGroupCollapsed(reopenedProject, reopened, parentGroup);
        assert reopened.undo();
        assert GuideProjectStore.stepGroupById(reopenedProject, parentGroup).get("collapsed").getAsBoolean();
        assert reopened.redo();
        assert !GuideProjectStore.stepGroupById(reopenedProject, parentGroup).get("collapsed").getAsBoolean();
        GuideProjectStore.toggleStepGroupCollapsed(reopenedProject, reopened, firstGroup);
        List<GuideProjectStore.Row> partiallyCollapsed = GuideProjectStore.rows(reopenedProject);
        assert partiallyCollapsed.stream().filter(row -> row.type().equals("step")).count() == 2;
        assert partiallyCollapsed.stream().anyMatch(row ->
            row.id().equals(firstGroup) && !row.expanded());

        GuideProjectStore.removeStepGroup(reopenedProject, reopened, parentGroup);
        assert !GuideProjectStore.stepGroupById(reopenedProject, firstGroup).has("parentGroupId");
        assert !GuideProjectStore.stepGroupById(reopenedProject, secondGroup).has("parentGroupId");

        GuideDraft nestedDraft = togetherDraft(6);
        JsonObject nestedProject = attachProject(nestedDraft);
        String outer = GuideProjectStore.createStepGroup(nestedProject, nestedDraft, List.of(1, 2, 3, 4), "Outer");
        String inner = GuideProjectStore.createStepGroup(nestedProject, nestedDraft, List.of(2, 3), "Inner");
        assert GuideProjectStore.stepGroupById(nestedProject, outer).getAsJsonArray("stepIds").size() == 2;
        assert GuideProjectStore.stepGroupById(nestedProject, inner).get("parentGroupId").getAsString().equals(outer);
        assert GuideProjectStore.stepGroupStepCount(nestedProject, outer) == 4;
        assert GuideProjectStore.rows(nestedProject).stream().map(GuideProjectStore.Row::id).toList()
            .equals(List.of("root", nestedDraft.stepId(0), outer, nestedDraft.stepId(1), inner,
                nestedDraft.stepId(2), nestedDraft.stepId(3), nestedDraft.stepId(4), nestedDraft.stepId(5)));

        JsonObject invalid = reopenedProject.deepCopy();
        GuideProjectStore.stepGroupById(invalid, firstGroup).addProperty("parentGroupId", secondGroup);
        GuideProjectStore.stepGroupById(invalid, secondGroup).addProperty("parentGroupId", firstGroup);
        boolean rejected = false;
        try {
            GuideProjectStore.parseProject(invalid.toString(), GuideDraft.parse(reopened.toJson()));
        } catch (java.io.IOException exception) {
            rejected = true;
        }
        assert rejected;
    }

    private static void legacyDoTogetherMetadataMigrates() throws Exception {
        GuideDraft draft = togetherDraft(3);
        JsonObject project = attachProject(draft);
        draft.setDoTogether(List.of(0, 1, 2));
        JsonArray oldDoTogetherSets = project.remove("doTogetherSets").getAsJsonArray();
        project.remove("stepGroups");
        project.add("asyncGroups", oldDoTogetherSets);
        project.addProperty("formatVersion", 1);

        JsonObject reopenedProject = GuideProjectStore.parseProject(project.toString(), GuideDraft.parse(draft.toJson()));
        assert reopenedProject.get("formatVersion").getAsInt() == 2;
        assert !reopenedProject.has("asyncGroups");
        assert reopenedProject.getAsJsonArray("doTogetherSets").size() == 1;
        assert reopenedProject.getAsJsonArray("stepGroups").isEmpty();
    }

    private static void itemPlaceholderCountingPreservesImportedInstructions() throws Exception {
        assert GuideInstructionFormatter.countItemPlaceholders(
            "Buy Rogue Sword (%n%) and Booster Cookie (%n%)") == 2;
        assert GuideInstructionFormatter.countItemPlaceholders(
            "&9Rogue Sword &b(%n%)\n&9Booster Cookie &b(%n%)") == 2;
        assert GuideInstructionFormatter.countItemPlaceholders("Buy items") == 0;

        GuideDraft draft = GuideDraft.create("Imported placeholders");
        JsonObject step = GuideStepType.BUY.createStep();
        step.addProperty("instruction", "Buy Rogue Sword (%n%) and Booster Cookie (%n%)");
        JsonObject items = new JsonObject();
        items.addProperty("ROGUE_SWORD", 1);
        items.addProperty("BOOSTER_COOKIE", 1);
        step.add("items", items);
        draft.addStep(step, 0);
        JsonObject project = GuideProjectStore.create(draft);

        assert GuideProjectStore.stepMetadata(project, draft.stepId(0)).get("instructionOverride").getAsBoolean();
    }

    private static void stepTitlesAndNotesGenerateOnlyEditorManagedInstructions() throws Exception {
        GuideDraft draft = GuideDraft.create("Generated instructions");
        JsonObject step = messageStep();
        step.addProperty("instruction", "&aHand-written instruction\nA second line");
        draft.addStep(step, 0);
        JsonObject project = GuideProjectStore.create(draft);
        String stepId = draft.stepId(0);

        JsonObject importedMetadata = GuideProjectStore.stepMetadata(project, stepId);
        assert importedMetadata.get("title").getAsString().equals("Hand-written instruction");
        assert GuideProjectStore.exportGuide(project, draft).getAsJsonObject("data")
            .getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString()
            .equals("&aHand-written instruction\nA second line");

        GuideProjectStore.updateStepMetadata(project, stepId, "Find the crypt", "Bring a pickaxe.");
        GuideProjectStore.confirmUnknownItemId(project, draft, stepId, "LOCAL_UNKNOWN_ID");
        assert GuideProjectStore.isUnknownItemConfirmed(project, stepId, "LOCAL_UNKNOWN_ID");

        JsonObject exported = GuideProjectStore.exportGuide(project, draft)
            .getAsJsonObject("data").getAsJsonArray("steps").get(0).getAsJsonObject();
        assert exported.get("instruction").getAsString().equals("&5Find the crypt\nBring a pickaxe.");
        assert !exported.has("title") && !exported.has("note");
        assert GuideDraftStore.validationErrors(GuideProjectStore.exportJson(project, draft)).isEmpty();

        JsonObject reloadedProject = GuideProjectStore.parseProject(project.toString(), draft);
        JsonObject reloadedMetadata = GuideProjectStore.stepMetadata(reloadedProject, stepId);
        assert reloadedMetadata.get("title").getAsString().equals("Find the crypt");
        assert reloadedMetadata.get("note").getAsString().equals("Bring a pickaxe.");
        assert !reloadedMetadata.get("instructionOverride").getAsBoolean();
        assert GuideProjectStore.isUnknownItemConfirmed(reloadedProject, stepId, "LOCAL_UNKNOWN_ID");

        GuideDraft duplicate = GuideDraft.parse(draft.toJson());
        JsonObject duplicateProject = GuideProjectStore.copyForDraft(project, draft, duplicate);
        JsonObject duplicateMetadata = GuideProjectStore.stepMetadata(duplicateProject, duplicate.stepId(0));
        assert duplicateMetadata.get("title").getAsString().equals("Find the crypt");
        assert duplicateMetadata.get("note").getAsString().equals("Bring a pickaxe.");
        assert GuideProjectStore.isUnknownItemConfirmed(duplicateProject, duplicate.stepId(0), "LOCAL_UNKNOWN_ID");
        assert GuideProjectStore.exportGuide(duplicateProject, duplicate).getAsJsonObject("data")
            .getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString()
            .equals("&5Find the crypt\nBring a pickaxe.");
    }

    private static void globalThemeColorsApplyToGeneratedInstructions() throws Exception {
        GuideDraft draft = GuideDraft.create("Global theme");
        JsonObject step = GuideStepType.BUY.createStep();
        step.addProperty("instruction", "");
        JsonObject items = new JsonObject();
        items.addProperty("ROGUE_SWORD", 2);
        step.add("items", items);
        draft.addStep(step, 0);
        JsonObject project = attachProject(draft);
        GuideProjectStore.updateStepMetadata(project, draft.stepId(0), "Buy a sword", "");
        JsonObject theme = new JsonObject();
        theme.addProperty("title", "&d");
        theme.addProperty("item", "&a");
        theme.addProperty("count", "&e");
        theme.addProperty("skillLevel", "&c&l");
        GuideProjectStore.setGlobalTheme(project, draft, theme);

        JsonObject exported = GuideProjectStore.exportGuide(project, draft);
        String instruction = exported.getAsJsonObject("data").getAsJsonArray("steps")
            .get(0).getAsJsonObject().get("instruction").getAsString();
        assert instruction.equals("&dBuy a sword\n&aRogue Sword &e(%n%)") : instruction;
        assert !exported.getAsJsonObject("data").getAsJsonArray("steps")
            .get(0).getAsJsonObject().has("globalTheme");
        assert GuideDraftStore.validationErrors(GuideProjectStore.exportJson(project, draft)).isEmpty();

        JsonObject reloaded = GuideProjectStore.parseProject(project.toString(), draft);
        assert GuideProjectStore.globalTheme(reloaded).equals(theme);
    }

    private static void savedNotesCanBeSavedInsertedRenamedDeletedAndExported() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("bingohelper-saved-notes-test");
        Path notesFile = temporaryDirectory.resolve("editor").resolve("saved-notes.json");
        String noteText = "&bFriend splash instructions\n&7Use the splash at the start.\n&aThanks!";
        try {
            SavedNoteStore store = new SavedNoteStore(notesFile);
            SavedNoteStore.SavedNote saved = store.save("Friend splash", noteText);
            SavedNoteStore.SavedNote reloaded = new SavedNoteStore(notesFile).list().get(0);
            assert reloaded.equals(saved);
            assert reloaded.text().equals(noteText);

            GuideDraft draft = GuideDraft.create("Saved note insertion");
            draft.addStep(messageStep(), 0);
            JsonObject project = attachProject(draft);
            GuideProjectStore.updateStepMetadata(project, draft.stepId(0), "Friend splash", reloaded.text());
            JsonObject exported = GuideProjectStore.exportGuide(project, draft)
                .getAsJsonObject("data").getAsJsonArray("steps").get(0).getAsJsonObject();
            String expectedInstruction = "&5Friend splash\n" + noteText;
            assert exported.get("instruction").getAsString().equals(expectedInstruction);
            assert !exported.has("note") && !exported.has("title");

            SavedNoteStore.SavedNote renamed = store.rename(saved.id(), "Splash reminder");
            assert renamed.text().equals(noteText);
            assert GuideProjectStore.exportGuide(project, draft).getAsJsonObject("data")
                .getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString()
                .equals(expectedInstruction);

            store.delete(saved.id());
            assert store.list().isEmpty();
            assert GuideProjectStore.exportGuide(project, draft).getAsJsonObject("data")
                .getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString()
                .equals(expectedInstruction);
        } finally {
            Files.deleteIfExists(notesFile);
            Files.deleteIfExists(notesFile.getParent());
            Files.deleteIfExists(temporaryDirectory);
        }
    }

    private static void generatedItemLinesKeepOrderAndRespectStepColors() {
        GuideDraft draft = GuideDraft.create("Generated item lines");
        JsonObject step = GuideStepType.BUY.createStep();
        step.addProperty("instruction", "");
        JsonObject items = new JsonObject();
        items.addProperty("ROGUE_SWORD", 2);
        items.addProperty("BOOSTER_COOKIE", 3);
        step.add("items", items);
        draft.addStep(step, 0);
        JsonObject project = attachProject(draft);
        String stepId = draft.stepId(0);
        GuideProjectStore.updateStepMetadata(project, stepId, "Buy these items", "");
        JsonObject theme = new JsonObject();
        theme.addProperty("title", "&d");
        theme.addProperty("item", "&a");
        theme.addProperty("count", "&e");
        theme.addProperty("skillLevel", "&c&l");
        GuideProjectStore.setStepTheme(project, draft, stepId, true, theme);

        String instruction = GuideProjectStore.exportGuide(project, draft).getAsJsonObject("data")
            .getAsJsonArray("steps").get(0).getAsJsonObject().get("instruction").getAsString();
        assert instruction.equals("&dBuy these items\n&aRogue Sword &e(%n%)\n" +
            "&aBooster Cookie &e(%n%)") : instruction;
        assert GuideDraftStore.validationErrors(GuideProjectStore.exportJson(project, draft)).isEmpty();
    }

    private static GuideDraft togetherDraft(int count) {
        GuideDraft draft = GuideDraft.create("Together");
        for (int i = 0; i < count; i++) {
            JsonObject step = messageStep();
            step.addProperty("instruction", "Step " + i);
            draft.addStep(step, i);
        }
        return draft;
    }

    private static JsonObject attachProject(GuideDraft draft) {
        JsonObject project = GuideProjectStore.create(draft);
        draft.attachProject(project);
        return project;
    }

    private static void deleteTree(Path directory) throws Exception {
        if (!Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }

    private static void externalPlaceFormatsMergeWithoutOverwritingManualEntries() throws Exception {
        JsonObject graph = com.google.gson.JsonParser.parseString("""
            {"1":{"Position":"-23.0:76.0:-11.0","Name":"Captain Baha","Tags":["npc"],"Neighbours":{"2":2.8}},
             "2":{"Position":"0:70:0"}}
            """).getAsJsonObject();
        JsonArray skyHanni = PlaceDataUpdater.parseSkyHanni(graph, "BACKWATER_BAYOU");
        assert skyHanni.size() == 1;
        JsonObject npc = skyHanni.get(0).getAsJsonObject();
        assert npc.get("name").getAsString().equals("Captain Baha");
        assert npc.get("x").getAsDouble() == -23.0;
        assert npc.get("source").getAsString().equals("SkyHanni-REPO");

        JsonObject neu = com.google.gson.JsonParser.parseString("""
            {"Contact":{"id":"CONTACT_NPC","island":"hub","x":2,"y":72,"z":-92},
             "No Coordinates":{"id":"UNKNOWN_NPC"}}
            """).getAsJsonObject();
        JsonArray neuPlaces = PlaceDataUpdater.parseNeu(neu);
        assert neuPlaces.size() == 2;
        assert PlaceCatalogStore.hasCoordinates(neuPlaces.get(0).getAsJsonObject());
        assert !PlaceCatalogStore.hasCoordinates(neuPlaces.get(1).getAsJsonObject());

        JsonObject neuNpc = com.google.gson.JsonParser.parseString("""
            {"internalname":"FARMER_NPC","displayname":"§9Farmer (NPC)","island":"hub",
             "x":-11.5,"y":72,"z":34,"nbttag":"{SkullOwner:{Properties:{textures:[0:{Name:\\\"textures\\\",Value:\\\"skin-token\\\"}]}}}"}
            """).getAsJsonObject();
        JsonObject importedNpc = PlaceDataUpdater.parseNeuNpc(neuNpc);
        assert importedNpc.get("id").getAsString().equals("neu-npc:farmer_npc");
        assert importedNpc.get("name").getAsString().equals("Farmer");
        assert importedNpc.get("island").getAsString().equals("hub");
        assert importedNpc.get("x").getAsDouble() == -11.5;
        assert importedNpc.get("skinId").getAsString().equals("skin-token");
        assert importedNpc.getAsJsonArray("tags").get(0).getAsString().equals("npc");
        Path neuItems = Files.createTempDirectory("bingohelper-neu-npcs");
        try {
            Files.writeString(neuItems.resolve("FARMER_NPC.json"), neuNpc.toString());
            Files.writeString(neuItems.resolve("STONE.json"), neuNpc.toString());
            JsonArray localNpcs = PlaceDataUpdater.loadLocalNeuNpcs(neuItems);
            assert localNpcs.size() == 1;
            assert localNpcs.get(0).getAsJsonObject().get("id").getAsString().equals("neu-npc:farmer_npc");
        } finally {
            Files.deleteIfExists(neuItems.resolve("FARMER_NPC.json"));
            Files.deleteIfExists(neuItems.resolve("STONE.json"));
            Files.deleteIfExists(neuItems);
        }

        JsonObject hoppity = com.google.gson.JsonParser.parseString("""
            {"apiEggLocations":{"HUB":{"hub_bazaar":"-40:73:-22"}},
             "residentLocations":{"HUB":["Castle"]}}
            """).getAsJsonObject();
        JsonArray hoppityPlaces = PlaceDataUpdater.parseHoppity(hoppity);
        assert hoppityPlaces.size() == 2;
        assert hoppityPlaces.get(0).getAsJsonObject().get("name").getAsString().equals("Hub Bazaar");
        assert hoppityPlaces.get(0).getAsJsonObject().get("sourceId").getAsString()
            .startsWith("HoppityEggLocations:");
        assert !PlaceCatalogStore.hasCoordinates(hoppityPlaces.get(1).getAsJsonObject());

        JsonObject imported = neuPlaces.get(0).getAsJsonObject();
        JsonObject manual = PlaceCatalogStore.createManual("My Contact", "Private Island", 1, 2, 3, "", "", "");
        manual.addProperty("id", imported.get("id").getAsString());
        JsonArray catalog = new JsonArray();
        catalog.add(manual);
        assert PlaceCatalogStore.mergeImported(catalog, neuPlaces) == 1;
        assert catalog.get(0).getAsJsonObject().get("name").getAsString().equals("My Contact");
    }

    private static void enchantStepItemsKeepDirectValuesAndValidate() {
        GuideDraft draft = GuideDraft.create("Enchant items");
        JsonObject step = GuideStepType.ENCHANT.createStep();
        step.addProperty("instruction", "Enchant a sword");
        JsonObject items = new JsonObject();
        JsonArray sharpness = new JsonArray();
        sharpness.add("Sharpness V");
        items.add("ASPECT_OF_THE_END", sharpness);
        step.add("items", items);
        draft.addStep(step, 0);

        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        JsonObject restored = reopened.step(0);
        assert restored.getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END")
            .get(0).getAsString().equals("Sharpness V");
        assert GuideDraftStore.validationErrors(draft.toJson()).isEmpty();
        assert GuideDraftStore.validationErrors(reopened.toJson()).isEmpty();
    }

    private static void unrecognizedEnchantReforgeValuesStillValidate() {
        GuideDraft draft = GuideDraft.create("Unrecognized values");

        JsonObject enchant = GuideStepType.ENCHANT.createStep();
        enchant.addProperty("instruction", "Custom enchant");
        JsonObject enchantItems = new JsonObject();
        JsonArray custom = new JsonArray();
        custom.add("NotARealEnchantment");
        enchantItems.add("STICK", custom);
        enchant.add("items", enchantItems);
        draft.addStep(enchant, 0);

        JsonObject reforge = GuideStepType.REFORGE.createStep();
        reforge.addProperty("instruction", "Custom reforge");
        JsonObject reforgeItems = new JsonObject();
        JsonArray customReforge = new JsonArray();
        customReforge.add("Not A Real Reforge Name");
        reforgeItems.add("STICK", customReforge);
        reforge.add("items", reforgeItems);
        draft.addStep(reforge, 1);

        assert draft.steps().size() == 2;
        assert draft.step(0).getAsJsonObject("items").getAsJsonArray("STICK").get(0)
            .getAsString().equals("NotARealEnchantment");
        assert draft.step(1).getAsJsonObject("items").getAsJsonArray("STICK").get(0)
            .getAsString().equals("Not A Real Reforge Name");
        assert GuideDraftStore.validationErrors(draft.toJson()).isEmpty();

        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        assert reopened.step(0).getAsJsonObject("items").getAsJsonArray("STICK")
            .get(0).getAsString().equals("NotARealEnchantment");
        assert reopened.step(1).getAsJsonObject("items").getAsJsonArray("STICK")
            .get(0).getAsString().equals("Not A Real Reforge Name");
        assert GuideDraftStore.validationErrors(reopened.toJson()).isEmpty();
    }

    private static void requirementSetsSupportEnchantAndReforgeItems() {
        JsonObject items = new JsonObject();
        JsonArray sharpness = new JsonArray();
        sharpness.add("Sharpness V");
        sharpness.add("Unbreaking III");
        items.add("ASPECT_OF_THE_END", sharpness);

        JsonObject enchantSet = GuideRequirementSetStore.create("Sword Enchants", "enchant", items);
        assert enchantSet.get("type").getAsString().equals("enchant");
        assert enchantSet.getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END").size() == 2;

        JsonObject reforgeItems = new JsonObject();
        JsonArray reforge = new JsonArray();
        reforge.add("Sharp");
        reforgeItems.add("STICK", reforge);
        JsonObject reforgeSet = GuideRequirementSetStore.create("Stick Reforge", "reforge", reforgeItems);
        assert reforgeSet.get("type").getAsString().equals("reforge");
        assert reforgeSet.getAsJsonObject("items").getAsJsonArray("STICK").get(0)
            .getAsString().equals("Sharp");

        JsonObject reopened = GuideRequirementSetStore.parse(enchantSet.toString());
        assert reopened.getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END")
            .get(1).getAsString().equals("Unbreaking III");

        assert GuideRequirementSetStore.fileName("Sword Enchants").equals("sword-enchants.json");
    }

    private static void recentNpcMessagesAreNewestFirstAndLimited() {
        java.util.List<GuideCaptureService.EventRecord> events = java.util.List.of(
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(1), "[NPC] Miner: old"),
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(2), "[NPC] Miner: middle"),
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(3), "[NPC] Miner: newest"),
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(4), "  [npc] Miner: middle"));
        java.util.List<String> recent = GuideCaptureService.recentNpcDialogue(events, 5);
        assert recent.size() == 3 : recent;
        assert recent.get(0).equals("[npc] Miner: middle");
        assert recent.get(1).equals("[NPC] Miner: newest");
        assert recent.get(2).equals("[NPC] Miner: old");

        java.util.List<GuideCaptureService.EventRecord> chatEvents = java.util.List.of(
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(1), "First"),
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(3), "Newest"),
            new GuideCaptureService.EventRecord(GuideCaptureService.Type.CHAT,
                java.time.Instant.ofEpochSecond(2), "Middle"));
        assert GuideCaptureService.recentChatDialogue(chatEvents, 5)
            .equals(java.util.List.of("Newest", "Middle", "First"));
    }

    private static void namedItemProgressPlaceholderIsResolved() {
        java.util.LinkedHashMap<String, io.github.lilfroggy.bingohelper.util.item.HasInfo> values =
            new java.util.LinkedHashMap<>();
        io.github.lilfroggy.bingohelper.util.item.HasInfo hyperion =
            new io.github.lilfroggy.bingohelper.util.item.HasInfo(1);
        hyperion.count = 0;
        values.put("HYPERION", hyperion);
        io.github.lilfroggy.bingohelper.util.item.HasList items =
            new io.github.lilfroggy.bingohelper.util.item.HasList(values);
        String resolved = io.github.lilfroggy.bingohelper.guide.step.Step
            .replaceNamedItemProgress("&bHyperion &e(%n%)", items);
        assert resolved.equals("&bHyperion &e(0/1)") : resolved;
    }

    private static void chatCaptureSelectionTogglesToOneOrNone() {
        List<GuideCaptureService.ComponentSuggestion> suggestions = List.of(
            new GuideCaptureService.ComponentSuggestion(
                GuideCaptureService.Type.CHAT, "Chat 1", List.of(), false, "First"),
            new GuideCaptureService.ComponentSuggestion(
                GuideCaptureService.Type.CHAT, "Chat 2", List.of(), false, "Second"));
        List<Boolean> selected = new java.util.ArrayList<>(List.of(false, false));

        GuideCaptureService.toggleChatSelection(selected, suggestions, 0);
        assert selected.equals(List.of(true, false));

        GuideCaptureService.toggleChatSelection(selected, suggestions, 1);
        assert selected.equals(List.of(false, true));

        GuideCaptureService.toggleChatSelection(selected, suggestions, 1);
        assert selected.equals(List.of(false, false));

        List<GuideCaptureService.ComponentSuggestion> mixed = List.of(
            new GuideCaptureService.ComponentSuggestion(
                GuideCaptureService.Type.GUI, "GUI", List.of(), true, ""),
            new GuideCaptureService.ComponentSuggestion(
                GuideCaptureService.Type.CHAT, "Chat 1", List.of(), false, "First"),
            new GuideCaptureService.ComponentSuggestion(
                GuideCaptureService.Type.LOCATION, "Location", List.of(), true, ""));
        List<Boolean> mixedSelected = new java.util.ArrayList<>(List.of(true, true, true));
        GuideCaptureService.toggleChatSelection(mixedSelected, mixed, 1);
        assert mixedSelected.equals(List.of(true, false, true));
        GuideCaptureService.toggleChatSelection(mixedSelected, mixed, 1);
        assert mixedSelected.equals(List.of(true, true, true));
    }

    private static void itemCountLineSuffixIsRemovedPrecisely() {
        assert io.github.lilfroggy.bingohelper.guide.step.Step
            .removeLiteralItemCountSuffix("Hyperion (0/1) of 1")
            .equals("Hyperion (0/1)");
        assert io.github.lilfroggy.bingohelper.guide.step.Step
            .removeLiteralItemCountSuffix("Hyperion (0/1) of 1\nCollect the key")
            .equals("Hyperion (0/1)\nCollect the key");
        assert io.github.lilfroggy.bingohelper.guide.step.Step
            .removeLiteralItemCountSuffix("Talk of 1 and keep (0/1) nearby")
            .equals("Talk of 1 and keep (0/1) nearby");
    }

    private static void prerequisiteModesPreserveGuideJsonAndStoreSafeSidecarLinks() throws Exception {
        GuideDraft draft = GuideDraft.create("Prerequisite modes");
        JsonObject parent = JsonParser.parseString(
            "{\"type\":\"has\",\"instruction\":\"Parent\",\"items\":{\"ROGUE_SWORD\":1}}").getAsJsonObject();
        JsonObject existing = JsonParser.parseString(
            "{\"type\":\"message\",\"instruction\":\"Talk to the dealer\",\"criteria\":\"Welcome\"}")
            .getAsJsonObject();
        draft.addStep(parent, 0);
        draft.addStep(existing, 1);
        JsonObject project = GuideProjectStore.create(draft);

        JsonObject before = draft.step(0).deepCopy();
        List<String> existingIds = List.of(draft.stepId(1));
        GuideProjectStore.setPrerequisiteMetadata(project, draft.stepId(0),
            "existingStepIds", existingIds);

        assert draft.step(0).equals(before);
        assert GuideProjectStore.prerequisiteMode(project, draft.stepId(0)).equals("existingStepIds");
        assert GuideProjectStore.existingPrerequisiteStepIds(project, draft.stepId(0))
            .equals(existingIds);

        GuideProjectStore.setPrerequisiteMetadata(project, draft.stepId(0), "inline", List.of());
        assert GuideProjectStore.prerequisiteMode(project, draft.stepId(0)).equals("inline");
        assert GuideProjectStore.existingPrerequisiteStepIds(project, draft.stepId(0)).isEmpty();

        GuideProjectStore.setPrerequisiteMetadata(project, draft.stepId(0), "nested", List.of());
        assert GuideProjectStore.prerequisiteMode(project, draft.stepId(0)).equals("nested");

        GuideDraft reopened = GuideDraft.parse(draft.toJson());
        JsonObject reopenedProject = GuideProjectStore.parseProject(project.toString(), reopened);
        assert GuideProjectStore.prerequisiteMode(reopenedProject, reopened.stepId(0)).equals("nested");
    }

    private static void smallInWorldEditorCleanTitlesAndInlinePrerequisites() {
        JsonObject step = com.google.gson.JsonParser.parseString(
            "{\"instruction\":\"&aRogue Sword &b(0/1) of 1\\nKeep this note\",\"type\":\"has\",\"items\":{\"ROGUE_SWORD\":1}}")
            .getAsJsonObject();
        assert GuideInWorldStepEditorModel.cleanTitle(step, "")
            .equals("Rogue Sword");
        assert GuideInWorldStepEditorModel.cleanTitle(step, "&6Clean title")
            .equals("Clean title");
        JsonObject prerequisite = com.google.gson.JsonParser.parseString(
            "{\"type\":\"message\",\"instruction\":\"Enter the cave\",\"criteria\":\"Welcome\"}")
            .getAsJsonObject();
        JsonObject updated = GuideInWorldStepEditorModel.buildStep(step, "Clean title",
            List.of(GuideInWorldStepEditorModel.Objective.item("HAS", "ROGUE_SWORD", 1, "")),
            List.of(prerequisite));
        assert updated.getAsJsonArray("prerequisites").size() == 1;
        assert updated.getAsJsonArray("prerequisites").get(0).getAsJsonObject()
            .get("criteria").getAsString().equals("Welcome");
    }

    private static void smallInWorldEditorReducedLayout() {
        assert GuideInWorldStepEditorModel.OBJECTIVE_TYPES.size() == 16;
        JsonObject step = GuideStepType.HAS.createStep();
        step.addProperty("instruction", "Get the sword");
        JsonObject updated = GuideInWorldStepEditorModel.buildStep(
            step, "Get the sword",
            List.of(GuideInWorldStepEditorModel.Objective.item(
                "HAS", "ROGUE_SWORD", 1, "")));
        assert updated.get("instruction").getAsString().equals("Get the sword");
        assert updated.getAsJsonObject("items").get("ROGUE_SWORD").getAsInt() == 1;
    }

    private static void smallInWorldEditorReplaceStepContents() {
        JsonObject target = JsonParser.parseString("{\"old\":1,\"instruction\":\"Old\"}")
            .getAsJsonObject();
        JsonObject source = JsonParser.parseString("{\"instruction\":\"New\",\"type\":\"has\",\"items\":{\"ROGUE_SWORD\":2}}")
            .getAsJsonObject();

        GuideInWorldStepEditorModel.replaceContents(target, source);

        assert !target.has("old");
        assert target.get("instruction").getAsString().equals("New");
        assert target.getAsJsonObject("items").get("ROGUE_SWORD").getAsInt() == 2;
    }

    private static void smallInWorldEditorAppliesCommandAndNavigationFields() {
        JsonObject step = JsonParser.parseString(
            "{\"instruction\":\"Travel\",\"type\":\"area\",\"area\":\"Dungeon\",\"command\":\"/warp old\",\"navTo\":\"old\"}")
            .getAsJsonObject();

        GuideInWorldStepEditorModel.applyStepFields(step, "/warp dungeon", "Dungeon");

        assert step.get("command").getAsString().equals("/warp dungeon");
        assert step.get("navTo").getAsString().equals("Dungeon");

        GuideInWorldStepEditorModel.applyStepFields(step, " ", " ");
        assert !step.has("command");
        assert !step.has("navTo");
    }

    private static void smallInWorldEditorBuildsEnchantAndReforgeObjectives() {
        for (String type : List.of("ENCHANT", "REFORGE")) {
            String value = type.equals("ENCHANT") ? "Sharpness V" : "Ancient";
            JsonObject step = GuideInWorldStepEditorModel.buildStep(
                new JsonObject(), type + " item",
                List.of(GuideInWorldStepEditorModel.Objective.item(
                    type, "ASPECT_OF_THE_END", 1, value)));

            assert step.get("type").getAsString().equals(type.toLowerCase(java.util.Locale.ROOT));
            assert step.getAsJsonObject("items").getAsJsonArray("ASPECT_OF_THE_END")
                .get(0).getAsString().equals(value);
            GuideInWorldStepEditorModel.Objective reopened =
                GuideInWorldStepEditorModel.fromStep(step).get(0);
            assert reopened.itemId().equals("ASPECT_OF_THE_END");
            assert reopened.value().equals(value);
        }
    }

    private static void smallInWorldEditorKeepsMultipleInlineObjectives() {
        JsonObject original = JsonParser.parseString(
            "{\"instruction\":\"Old\",\"type\":\"message\",\"criteria\":\"Old\"}")
            .getAsJsonObject();
        List<GuideInWorldStepEditorModel.Objective> objectives = List.of(
            GuideInWorldStepEditorModel.Objective.item("HAS", "ROGUE_SWORD", 1, ""),
            GuideInWorldStepEditorModel.Objective.item("BUY", "ENCHANTED_COPPER", 5, ""),
            GuideInWorldStepEditorModel.Objective.text("MESSAGE", "Dealer is ready")
        );

        JsonObject updated = GuideInWorldStepEditorModel.buildStep(
            original, "Prepare items", objectives, List.of());

        assert updated.getAsJsonObject("items").get("ROGUE_SWORD").getAsInt() == 1;
        assert updated.getAsJsonArray("prerequisites").size() == 2;
        JsonObject buy = updated.getAsJsonArray("prerequisites").get(0).getAsJsonObject();
        JsonObject message = updated.getAsJsonArray("prerequisites").get(1).getAsJsonObject();
        assert buy.get("type").getAsString().equals("buy");
        assert buy.getAsJsonObject("items").get("ENCHANTED_COPPER").getAsInt() == 5;
        assert message.get("type").getAsString().equals("message");
        assert message.get("criteria").getAsString().equals("Dealer is ready");
    }

    private static void smallInWorldEditorEditsObjectivesAndKeepsBuyItemsTogether() {
        List<GuideInWorldStepEditorModel.Objective> objectives = new java.util.ArrayList<>();
        GuideInWorldStepEditorModel.addOrReplaceObjective(objectives, null,
        GuideInWorldStepEditorModel.Objective.item("BUY", "ENCHANTED_COPPER", 5, ""));
        GuideInWorldStepEditorModel.addOrReplaceObjective(objectives, null,
        GuideInWorldStepEditorModel.Objective.item("BUY", "ROGUE_SWORD", 1, ""));
        GuideInWorldStepEditorModel.addOrReplaceObjective(objectives, 0,
        GuideInWorldStepEditorModel.Objective.item("BUY", "ENCHANTED_COPPER", 8, ""));

        assert objectives.size() == 2;
        assert objectives.get(0).quantity() == 8;
        boolean rejectedMixedType = false;
        try {
        GuideInWorldStepEditorModel.addOrReplaceObjective(objectives, null,
            GuideInWorldStepEditorModel.Objective.text("MESSAGE", "Bought everything"));
        } catch (IllegalArgumentException expected) {
        rejectedMixedType = true;
        }
        assert rejectedMixedType;
        assert objectives.size() == 2;

        JsonObject step = GuideInWorldStepEditorModel.buildStep(
        GuideStepType.BUY.createStep(), "Buy items", List.copyOf(objectives), List.of());
        assert step.getAsJsonObject("items").get("ENCHANTED_COPPER").getAsInt() == 8;
        assert step.getAsJsonObject("items").get("ROGUE_SWORD").getAsInt() == 1;
        assert !step.has("prerequisites");

        List<GuideInWorldStepEditorModel.Objective> loaded =
        GuideInWorldStepEditorModel.fromStep(step);
        assert loaded.size() == 2;
        assert loaded.stream().allMatch(objective -> objective.type().equals("BUY"));
    }

    private static void smallInWorldEditorSaveUsesEditedTitle() {
        JsonObject original = JsonParser.parseString(
            "{\"instruction\":\"Old title\",\"type\":\"has\",\"items\":{\"ROGUE_SWORD\":1}}")
            .getAsJsonObject();
        JsonObject updated = GuideInWorldStepEditorModel.buildStep(
            original, "Edited title",
            List.of(GuideInWorldStepEditorModel.Objective.item("HAS", "ROGUE_SWORD", 1, "")));

        assert updated.get("instruction").getAsString().equals("Edited title");
    }

    private static void smallInWorldEditorPreselectsChosenStepType() {
        assert GuideInWorldStepEditorModel.editorType("store").equals("STORE");
        assert GuideInWorldStepEditorModel.editorType("retrieve").equals("RETRIEVE");
        assert GuideInWorldStepEditorModel.editorType("guiItem").equals("GUI ITEM");
        assert GuideInWorldStepEditorModel.editorType("clickSlot").equals("GUI ITEM");
        assert GuideInWorldStepEditorModel.editorType("supercraft").equals("SUPERCRAFT");
        assert GuideInWorldStepEditorModel.editorType("area").equals("AREA");
        assert GuideInWorldStepEditorModel.editorType("subArea").equals("SUB-AREA");
    }

    private static void smallInWorldEditorAreaSubAreaAndWarpObjectives() {
        JsonObject area = GuideInWorldStepEditorModel.buildStep(
            GuideStepType.MESSAGE.createStep(), "Travel to Hub",
            List.of(GuideInWorldStepEditorModel.Objective.area("Hub", "Hub")));
        assert area.get("type").getAsString().equals("area");
        assert area.get("area").getAsString().equals("Hub");
        assert area.get("navTo").getAsString().equals("Hub");

        JsonObject subArea = GuideInWorldStepEditorModel.buildStep(
            GuideStepType.MESSAGE.createStep(), "Enter Village",
            List.of(GuideInWorldStepEditorModel.Objective.subArea("Village")));
        assert subArea.get("type").getAsString().equals("subArea");
        assert subArea.get("subArea").getAsString().equals("Village");

        JsonObject warp = GuideInWorldStepEditorModel.buildStep(
            GuideStepType.MESSAGE.createStep(), "Warp to Hub",
            List.of(GuideInWorldStepEditorModel.Objective.warp("/warp hub", "Warping...")));
        assert warp.get("type").getAsString().equals("message");
        assert warp.get("command").getAsString().equals("/warp hub");
        assert warp.get("criteria").getAsString().equals("Warping...");

        JsonObject carriedWarp = JsonParser.parseString(
            "{\"type\":\"message\",\"instruction\":\"/warp hub\",\"criteria\":\"Warping...\",\"command\":\"/warp hub\"}")
            .getAsJsonObject();
        GuideInWorldStepEditorModel.Objective reopened =
            GuideInWorldStepEditorModel.fromStep(carriedWarp).get(0);
        assert reopened.type().equals("WARP");
        assert reopened.navTo().equals("/warp hub");
        assert reopened.text().equals("Warping...");
    }

    private static void smallInWorldEditorCapturedTargetAndLocation() {
        JsonObject original = JsonParser.parseString(
            "{\"instruction\":\"Old\",\"type\":\"message\",\"criteria\":\"Old criteria\"}")
            .getAsJsonObject();

        JsonObject target = GuideInWorldStepEditorModel.buildStep(original, "Target NPC",
            List.of(GuideInWorldStepEditorModel.Objective.target(
                "Villager", "12 64 -30")));
        assert target.get("type").getAsString().equals("message");
        assert !target.has("prerequisites");
        JsonObject predicate = target.getAsJsonArray("outlineEntities").get(0).getAsJsonObject();
        assert predicate.get("type").getAsString().equals("Villager");
        assert predicate.get("line").getAsString().equals("NEAREST");
        assert predicate.getAsJsonArray("position").get(0).getAsDouble() == 12.0;
        assert predicate.getAsJsonArray("position").get(1).getAsDouble() == 64.0;
        assert predicate.getAsJsonArray("position").get(2).getAsDouble() == -30.0;
        assert !target.has("waypoint");

        JsonObject targetWithPrerequisites = GuideInWorldStepEditorModel.buildStep(original,
            "Talk to NPC",
            List.of(
                GuideInWorldStepEditorModel.Objective.text("MESSAGE", "NPC dialogue"),
                GuideInWorldStepEditorModel.Objective.target("minecraft:villager", "")));
        JsonObject targetPrerequisite =
            targetWithPrerequisites.getAsJsonArray("prerequisites").get(0).getAsJsonObject();
        assert targetPrerequisite.get("type").getAsString().equals("message");
        assert targetPrerequisite.has("outlineEntities");

        JsonObject location = GuideInWorldStepEditorModel.buildStep(original, "Captured location",
            List.of(GuideInWorldStepEditorModel.Objective.location("100 70 -200")));
        JsonObject locationWaypoint = location.getAsJsonObject("waypoint");
        assert locationWaypoint.get("type").getAsString().equals("list");
        assert locationWaypoint.get("beam").getAsBoolean();
        assert locationWaypoint.get("index").getAsInt() == 0;
        JsonObject locationEntry = locationWaypoint.getAsJsonArray("list").get(0).getAsJsonObject();
        assert locationEntry.get("text").getAsString().equals("Captured location");
        assert locationEntry.get("radius").getAsInt() == 4;
        assert locationEntry.getAsJsonArray("position").get(0).getAsDouble() == 100.0;
        assert locationEntry.getAsJsonArray("position").get(1).getAsDouble() == 70.0;
        assert locationEntry.getAsJsonArray("position").get(2).getAsDouble() == -200.0;

        JsonObject capturedMessage = JsonParser.parseString(
            "{\"type\":\"message\",\"instruction\":\"Captured location\",\"criteria\":\"NPC dialogue\"}")
            .getAsJsonObject();
        GuideInWorldStepEditorModel.applyLocationCapture(capturedMessage, "100 70 -200");
        GuideDraft guide = GuideDraft.create("Captured location");
        guide.addStep(capturedMessage, 0);
        assert io.github.lilfroggy.bingohelper.guide.GuideValidator
            .validateGuide(guide.root().toString()).isEmpty();
    }

    private static void smallInWorldEditorAddsIndependentMobHighlights() {
        JsonObject original = JsonParser.parseString(
            "{\"type\":\"has\",\"instruction\":\"Collect an item\",\"items\":{\"ROGUE_SWORD\":1},"
            + "\"outlineEntities\":["
            + "{\"line\":\"NONE\",\"type\":\"Zombie\"},"
            + "{\"line\":\"NEAREST\",\"type\":\"Villager\",\"position\":[12,64,-30]}]}")
            .getAsJsonObject();

        List<GuideInWorldStepEditorModel.Objective> reopened =
            GuideInWorldStepEditorModel.fromStep(original);
        assert reopened.get(0).type().equals("HAS");
        assert GuideInWorldStepEditorModel.mobHighlightType(original).equals("Zombie");

        JsonObject updated = GuideInWorldStepEditorModel.buildStep(original, "Collect an item",
            reopened, List.of(), "Skeleton");
        assert updated.get("type").getAsString().equals("has");
        assert updated.getAsJsonObject("items").get("ROGUE_SWORD").getAsInt() == 1;
        JsonArray outlines = updated.getAsJsonArray("outlineEntities");
        assert outlines.size() == 2;
        assert outlines.get(0).getAsJsonObject().get("type").getAsString().equals("Skeleton");
        assert outlines.get(0).getAsJsonObject().get("line").getAsString().equals("NONE");
        assert outlines.get(1).equals(original.getAsJsonArray("outlineEntities").get(1));

        JsonObject cleared = GuideInWorldStepEditorModel.buildStep(original, "Collect an item",
            reopened, List.of(), "");
        assert cleared.getAsJsonArray("outlineEntities").size() == 1;
        assert cleared.getAsJsonArray("outlineEntities").get(0)
            .equals(original.getAsJsonArray("outlineEntities").get(1));
    }

    private static void guideDraftRepairsMalformedCapturedPrerequisites() {
        GuideDraft draft = GuideDraft.parse(
            "{\"name\":\"Repair\",\"version\":1,\"data\":{\"stepIndex\":0,\"steps\":["
            + "{\"type\":\"message\",\"instruction\":\"Talk\",\"criteria\":\"Dialogue\","
            + "\"prerequisites\":["
            + "{\"instruction\":\"Target\",\"outlineEntities\":[{\"line\":\"NEAREST\",\"type\":\"player\"}]},"
            + "{\"type\":\"message\",\"instruction\":\"Valid\",\"criteria\":\"Welcome\"}"
            + "]}"
            + "]}}");

        JsonObject step = draft.step(0);
        JsonArray prerequisites = step.getAsJsonArray("prerequisites");
        assert prerequisites.size() == 1;
        assert prerequisites.get(0).getAsJsonObject().get("type").getAsString().equals("message");
    }
}
