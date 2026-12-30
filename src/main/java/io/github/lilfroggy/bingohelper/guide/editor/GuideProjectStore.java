package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Persists editor-only project structure separately from BingoHelper guide JSON. */
public final class GuideProjectStore {
    public static final Path DIRECTORY = Path.of("config", "bingohelper", "guides", "projects");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern SAFE_NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,79}");

    private GuideProjectStore() {}

    public static JsonObject create(GuideDraft draft) {
        JsonObject project = new JsonObject();
        project.addProperty("formatVersion", 2);
        JsonArray stepIds = new JsonArray();
        draft.stepIds().forEach(stepIds::add);
        project.add("stepIds", stepIds);
        JsonObject root = folder("root", "Guide");
        for (String id : draft.stepIds()) root.getAsJsonArray("children").add(stepNode(id));
        project.add("root", root);
        project.add("placeRefs", new JsonObject());
        project.add("doTogetherSets", new JsonArray());
        project.add("stepGroups", new JsonArray());
        project.add("globalTheme", defaultTheme());
        project.add("stepMeta", createStepMetadata(draft, draft.stepIds(), true));
        return project;
    }

    /** Sidecar-only field: fingerprint of the active guide this draft was copied from or applied as. */
    public static final String ACTIVE_GUIDE_HASH = "activeGuideHash";

    public static String activeGuideHash(JsonObject project) {
        if (project == null || !project.has(ACTIVE_GUIDE_HASH) || !project.get(ACTIVE_GUIDE_HASH).isJsonPrimitive()) {
            return null;
        }
        return project.get(ACTIVE_GUIDE_HASH).getAsString();
    }

    public static String activeGuideHash(GuideDraft draft) {
        JsonObject normalized = draft.root().deepCopy();
        normalized.getAsJsonObject("data").addProperty("stepIndex", 0);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toString().getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    public static void setActiveGuideHash(JsonObject project, String hash) {
        if (hash == null) project.remove(ACTIVE_GUIDE_HASH);
        else project.addProperty(ACTIVE_GUIDE_HASH, hash);
    }

    public static JsonObject load(String fileName, GuideDraft draft) throws IOException {
        return load(DIRECTORY, fileName, draft);
    }

    public static JsonObject load(Path directory, String fileName, GuideDraft draft) throws IOException {
        if (fileName == null) return create(draft);
        Path file = resolve(directory, fileName);
        if (!Files.exists(file)) return create(draft);
        return parseProject(Files.readString(file), draft);
    }

    static JsonObject parseProject(String content, GuideDraft draft) throws IOException {
        try {
            JsonObject project = JsonParser.parseString(content).getAsJsonObject();
            if (!project.has("formatVersion") ||
                (project.get("formatVersion").getAsInt() != 1 && project.get("formatVersion").getAsInt() != 2) ||
                !project.has("stepIds") || !project.get("stepIds").isJsonArray() ||
                !project.has("root") || !project.get("root").isJsonObject()) {
                throw new IllegalArgumentException("Unsupported guide project format.");
            }
            if (project.get("formatVersion").getAsInt() == 1) {
                if (!project.has("doTogetherSets") && project.has("asyncGroups")) {
                    project.add("doTogetherSets", project.get("asyncGroups").deepCopy());
                }
                if (!project.has("stepGroups")) project.add("stepGroups", new JsonArray());
            }
            project.remove("asyncGroups");
            if (!project.has("doTogetherSets")) project.add("doTogetherSets", new JsonArray());
            if (!project.has("stepGroups")) project.add("stepGroups", new JsonArray());
            if (!project.has("globalTheme")) project.add("globalTheme", defaultTheme());
            if (!project.get("globalTheme").isJsonObject()) {
                throw new IllegalArgumentException("Project global theme must be an object.");
            }
            validateTheme(project.getAsJsonObject("globalTheme"));
            List<String> savedIds = stringList(project.getAsJsonArray("stepIds"));
            if (!project.has("stepMeta")) project.add("stepMeta", createStepMetadata(draft, savedIds, true));
            validateTree(project.getAsJsonObject("root"), savedIds);
            validatePlaceReferences(project.get("placeRefs"), savedIds);
            validateDoTogetherSets(project.get("doTogetherSets"), savedIds);
            validateStepGroups(project.get("stepGroups"), savedIds);
            validateStepMetadata(project.get("stepMeta"), savedIds);
            if (savedIds.size() == draft.steps().size()) draft.replaceStepIds(savedIds);
            reconcile(project, draft);
            return project;
        } catch (RuntimeException exception) {
            throw new IOException("The editor project sidecar is invalid: " + exception.getMessage(), exception);
        }
    }

    private static void copyStepMetadata(JsonObject project, JsonObject mapping) {
        JsonObject source = stepMetadataMap(project);
        JsonObject copied = new JsonObject();
        for (var entry : mapping.entrySet()) {
            JsonElement metadata = source.get(entry.getKey());
            if (metadata != null) copied.add(entry.getValue().getAsString(), metadata.deepCopy());
        }
        project.add("stepMeta", copied);
    }

    private static void duplicateStepMetadata(JsonObject project, JsonObject mapping) {
        JsonObject metadata = stepMetadataMap(project);
        for (var entry : mapping.entrySet()) {
            JsonElement source = metadata.get(entry.getKey());
            if (source != null) metadata.add(entry.getValue().getAsString(), source.deepCopy());
        }
    }

    public static void save(String fileName, JsonObject project, GuideDraft draft) throws IOException {
        save(DIRECTORY, fileName, project, draft);
    }

    public static void save(Path directory, String fileName, JsonObject project, GuideDraft draft)
        throws IOException {
        if (fileName == null) return;
        reconcile(project, draft);
        Path target = resolve(directory, fileName);
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".project-", ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(project));
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static void delete(String fileName) throws IOException {
        Files.deleteIfExists(resolve(fileName));
    }

    public static JsonObject copyForDraft(JsonObject source, GuideDraft sourceDraft, GuideDraft copyDraft) {
        JsonObject copy = source.deepCopy();
        List<String> oldIds = sourceDraft.stepIds();
        List<String> newIds = copyDraft.stepIds();
        if (oldIds.size() != newIds.size()) return create(copyDraft);
        JsonObject mapping = new JsonObject();
        for (int i = 0; i < oldIds.size(); i++) mapping.addProperty(oldIds.get(i), newIds.get(i));
        replaceStepReferences(copy.getAsJsonObject("root"), mapping);
        replaceFolderIds(copy.getAsJsonObject("root"), true);
        copyPlaceReferences(copy, mapping);
        copyDoTogetherSets(copy, mapping);
        copyStepGroups(copy, mapping);
        copyStepMetadata(copy, mapping);
        copy.add("stepIds", stringArray(newIds));
        reconcile(copy, copyDraft);
        return copy;
    }

    public static void reconcile(JsonObject project, GuideDraft draft) {
        Set<String> valid = new HashSet<>(draft.stepIds());
        Set<String> seen = new HashSet<>();
        reconcileFolder(project.getAsJsonObject("root"), valid, seen);
        JsonArray children = project.getAsJsonObject("root").getAsJsonArray("children");
        for (String id : draft.stepIds()) if (seen.add(id)) children.add(stepNode(id));
        project.add("stepIds", stringArray(draft.stepIds()));
        project.addProperty("formatVersion", 2);
        reconcileDoTogetherSets(project, draft);
        reconcileStepGroups(project, draft);
        reconcileStepMetadata(project, draft);
        JsonObject references = project.has("placeRefs") && project.get("placeRefs").isJsonObject()
            ? project.getAsJsonObject("placeRefs") : new JsonObject();
        for (String id : new ArrayList<>(references.keySet())) {
            if (!valid.contains(id)) references.remove(id);
        }
        project.add("placeRefs", references);
    }

    public static int setDoTogether(JsonObject project, GuideDraft draft, List<Integer> indices) {
        List<Integer> ordered = indices.stream().distinct().sorted().toList();
        if (ordered.size() < 2) throw new IllegalArgumentException("Select at least two steps.");
        for (int i = 1; i < ordered.size(); i++) {
            if (ordered.get(i) != ordered.get(i - 1) + 1) {
                throw new IllegalArgumentException("Do Together requires consecutive steps.");
            }
        }
        if (ordered.get(0) < 0 || ordered.get(ordered.size() - 1) >= draft.steps().size()) {
            throw new IllegalArgumentException("A selected step is no longer in the guide.");
        }
        for (int index : ordered) {
            if (draft.step(index).has("async") && !draft.step(index).get("async").isJsonObject()) {
                throw new IllegalArgumentException("A selected step has invalid async settings.");
            }
        }
        Set<String> selectedIds = new HashSet<>();
        for (int index : ordered) selectedIds.add(draft.stepId(index));
        for (JsonElement element : doTogetherSets(project)) {
            JsonObject group = element.getAsJsonObject();
            for (JsonElement member : group.getAsJsonArray("stepIds")) {
                if (selectedIds.contains(member.getAsString())) {
                    throw new IllegalArgumentException("A selected step already belongs to a Do Together set.");
                }
            }
        }
        draft.checkpoint();
        JsonArray members = new JsonArray();
        for (int index : ordered) members.add(draft.stepId(index));
        doTogetherSets(project).add(doTogetherSet(members));
        reconcileDoTogetherSets(project, draft);
        return ordered.get(ordered.size() - 1);
    }

    public static void clearDoTogether(JsonObject project, GuideDraft draft, List<Integer> indices) {
        List<Integer> ordered = indices.stream().distinct().sorted().toList();
        if (ordered.isEmpty() || ordered.get(0) < 0 || ordered.get(ordered.size() - 1) >= draft.steps().size()) {
            throw new IllegalArgumentException("Select valid guide steps to ungroup.");
        }
        Set<String> selectedIds = new HashSet<>();
        for (int index : ordered) selectedIds.add(draft.stepId(index));
        JsonArray groups = doTogetherSets(project);
        for (int i = 0; i < groups.size(); i++) {
            JsonArray members = groups.get(i).getAsJsonObject().getAsJsonArray("stepIds");
            if (memberSet(members).equals(selectedIds)) {
                draft.checkpoint();
                groups.remove(i);
                reconcileDoTogetherSets(project, draft);
                return;
            }
        }
        throw new IllegalArgumentException("Select all steps in one Do Together set to remove it.");
    }

    public static void clearDoTogetherContaining(JsonObject project, GuideDraft draft, List<Integer> indices) {
        Set<String> selectedIds = new HashSet<>();
        for (int index : indices) {
            if (index < 0 || index >= draft.steps().size()) {
                throw new IllegalArgumentException("A selected step is no longer in the guide.");
            }
            selectedIds.add(draft.stepId(index));
        }
        JsonArray groups = doTogetherSets(project);
        List<Integer> removals = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            JsonArray members = groups.get(i).getAsJsonObject().getAsJsonArray("stepIds");
            if (members.asList().stream().anyMatch(member -> selectedIds.contains(member.getAsString()))) {
                removals.add(i);
            }
        }
        if (removals.isEmpty()) throw new IllegalArgumentException("No selected step belongs to a Do Together set.");
        draft.checkpoint();
        for (int i = removals.size() - 1; i >= 0; i--) groups.remove(removals.get(i));
        reconcileDoTogetherSets(project, draft);
    }

    public static boolean isDoTogetherSelection(JsonObject project, GuideDraft draft, List<Integer> indices) {
        if (project == null || indices.size() < 2) return false;
        Set<String> selectedIds = new HashSet<>();
        for (int index : indices) {
            if (index < 0 || index >= draft.steps().size()) return false;
            selectedIds.add(draft.stepId(index));
        }
        if (selectedIds.size() != indices.size()) return false;
        for (JsonElement element : doTogetherSets(project)) {
            if (memberSet(element.getAsJsonObject().getAsJsonArray("stepIds")).equals(selectedIds)) return true;
        }
        return false;
    }

    public static boolean isDueHere(JsonObject project, String stepId) {
        if (project == null) return false;
        for (JsonElement element : doTogetherSets(project)) {
            if (element.getAsJsonObject().get("dueHereStepId").getAsString().equals(stepId)) return true;
        }
        return false;
    }

    public static boolean isDoTogetherMember(JsonObject project, String stepId) {
        if (project == null) return false;
        for (JsonElement element : doTogetherSets(project)) {
            if (memberSet(element.getAsJsonObject().getAsJsonArray("stepIds")).contains(stepId)) return true;
        }
        return false;
    }

    public static int doTogetherStartIndex(JsonObject project, GuideDraft draft, int stepIndex) {
        if (stepIndex < 0 || stepIndex >= draft.steps().size()) {
            throw new IllegalArgumentException("Select a valid step to start from.");
        }
        if (project == null) return stepIndex;
        String stepId = draft.stepId(stepIndex);
        for (JsonElement element : doTogetherSets(project)) {
            JsonArray members = element.getAsJsonObject().getAsJsonArray("stepIds");
            if (!memberSet(members).contains(stepId)) continue;
            int firstIndex = stepIndex;
            for (JsonElement member : members) {
                int index = draft.stepIds().indexOf(member.getAsString());
                if (index >= 0) firstIndex = Math.min(firstIndex, index);
            }
            return firstIndex;
        }
        return stepIndex;
    }

    public static JsonObject exportGuide(JsonObject project, GuideDraft draft) {
        JsonObject guide = draft.root().deepCopy();
        if (project == null) return guide;
        reconcile(project, draft);
        JsonArray steps = guide.getAsJsonObject("data").getAsJsonArray("steps");
        for (JsonElement element : doTogetherSets(project)) {
            JsonArray members = element.getAsJsonObject().getAsJsonArray("stepIds");
            int dueAt = -1;
            for (JsonElement member : members) {
                int index = draft.stepIds().indexOf(member.getAsString());
                if (index >= 0) dueAt = Math.max(dueAt, index);
            }
            if (dueAt < 0) continue;
            for (JsonElement member : members) {
                int index = draft.stepIds().indexOf(member.getAsString());
                JsonObject step = steps.get(index).getAsJsonObject();
                JsonObject async = step.has("async") ? step.getAsJsonObject("async") : new JsonObject();
                async.remove("effectiveIn");
                async.addProperty("effectiveAt", dueAt);
                step.add("async", async);
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            JsonObject step = steps.get(i).getAsJsonObject();
            step.addProperty("instruction", GuideInstructionFormatter.instruction(
                step, stepMetadata(project, draft.stepId(i)), globalTheme(project)));
        }
        return guide;
    }

    public static String exportJson(JsonObject project, GuideDraft draft) {
        return GSON.toJson(exportGuide(project, draft));
    }

    public static void reconcileDoTogetherSets(JsonObject project, GuideDraft draft) {
        JsonArray existing = doTogetherSets(project);
        JsonArray reconciled = new JsonArray();
        Set<String> valid = new HashSet<>(draft.stepIds());
        for (JsonElement element : existing) {
            JsonArray members = element.getAsJsonObject().getAsJsonArray("stepIds");
            Set<String> groupIds = memberSet(members);
            List<String> ordered = new ArrayList<>();
            for (String id : draft.stepIds()) if (valid.contains(id) && groupIds.contains(id)) ordered.add(id);
            List<String> run = new ArrayList<>();
            int previousIndex = -2;
            for (int index = 0; index < ordered.size(); index++) {
                String id = ordered.get(index);
                int currentIndex = draft.stepIds().indexOf(id);
                if (!run.isEmpty() && currentIndex != previousIndex + 1) {
                    if (run.size() >= 2) reconciled.add(doTogetherSet(run));
                    run.clear();
                }
                run.add(id);
                previousIndex = currentIndex;
            }
            if (run.size() >= 2) reconciled.add(doTogetherSet(run));
        }
        project.add("doTogetherSets", reconciled);
    }

    private static JsonArray doTogetherSets(JsonObject project) {
        if (!project.has("doTogetherSets")) {
            project.add("doTogetherSets", new JsonArray());
        }
        if (!project.get("doTogetherSets").isJsonArray()) {
            throw new IllegalArgumentException("Project Do Together sets must be an array.");
        }
        return project.getAsJsonArray("doTogetherSets");
    }

    private static JsonObject doTogetherSet(JsonArray members) {
        JsonObject group = new JsonObject();
        group.add("stepIds", members.deepCopy());
        group.add("dueHereStepId", members.get(members.size() - 1).deepCopy());
        return group;
    }

    private static JsonObject doTogetherSet(List<String> members) {
        JsonArray ids = new JsonArray();
        members.forEach(ids::add);
        return doTogetherSet(ids);
    }

    private static Set<String> memberSet(JsonArray members) {
        Set<String> result = new HashSet<>();
        for (JsonElement member : members) result.add(member.getAsString());
        return result;
    }

    private static void validateDoTogetherSets(JsonElement element, List<String> stepIds) {
        if (element == null) return;
        if (!element.isJsonArray()) throw new IllegalArgumentException("Project Do Together sets must be an array.");
        Set<String> valid = new HashSet<>(stepIds);
        Set<String> used = new HashSet<>();
        for (JsonElement value : element.getAsJsonArray()) {
            if (!value.isJsonObject()) throw new IllegalArgumentException("A Do Together set must be an object.");
            JsonObject group = value.getAsJsonObject();
            if (group.size() != 2 || !group.has("stepIds") || !group.get("stepIds").isJsonArray() ||
                !group.has("dueHereStepId") || !group.get("dueHereStepId").isJsonPrimitive() ||
                !group.getAsJsonPrimitive("dueHereStepId").isString()) {
                throw new IllegalArgumentException("A Do Together set is malformed.");
            }
            JsonArray members = group.getAsJsonArray("stepIds");
            if (members.size() < 2) throw new IllegalArgumentException("A Do Together set needs at least two steps.");
            List<Integer> indices = new ArrayList<>();
            List<String> ids = new ArrayList<>();
            for (JsonElement member : members) {
                if (!member.isJsonPrimitive() || !member.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException("A Do Together member identity is malformed.");
                }
                String id = member.getAsString();
                int index = stepIds.indexOf(id);
                if (!valid.contains(id) || index < 0 || !used.add(id)) {
                    throw new IllegalArgumentException("A Do Together member identity is invalid or duplicated.");
                }
                ids.add(id);
                indices.add(index);
            }
            for (int i = 1; i < indices.size(); i++) {
                if (indices.get(i) != indices.get(i - 1) + 1) {
                    throw new IllegalArgumentException("Do Together set members must be consecutive and ordered.");
                }
            }
            if (!group.get("dueHereStepId").getAsString().equals(ids.get(ids.size() - 1))) {
                throw new IllegalArgumentException("A Do Together due-here marker must identify the set's last step.");
            }
        }
    }

    public static String createStepGroup(JsonObject project, GuideDraft draft, List<Integer> indices, String name) {
        List<Integer> ordered = indices.stream().distinct().sorted().toList();
        if (ordered.size() < 2) throw new IllegalArgumentException("Select at least two steps for a group.");
        if (ordered.get(0) < 0 || ordered.get(ordered.size() - 1) >= draft.steps().size()) {
            throw new IllegalArgumentException("A selected step is no longer in the guide.");
        }
        for (int i = 1; i < ordered.size(); i++) {
            if (ordered.get(i) != ordered.get(i - 1) + 1) {
                throw new IllegalArgumentException("Only neighboring steps can be grouped.");
            }
        }
        Set<String> selectedIds = new HashSet<>();
        String commonParent = null;
        boolean parentSet = false;
        for (int index : ordered) {
            String stepId = draft.stepId(index);
            selectedIds.add(stepId);
            JsonObject owner = stepGroupForStep(project, stepId);
            String parent = owner == null ? null : owner.get("groupId").getAsString();
            if (!parentSet) {
                commonParent = parent;
                parentSet = true;
            } else if (!java.util.Objects.equals(commonParent, parent)) {
                throw new IllegalArgumentException(
                    "To group steps already in Groups, select steps from the same Group.");
            }
        }
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) normalizedName = "Group " + (stepGroups(project).size() + 1);
        draft.checkpoint();
        if (commonParent != null) {
            JsonObject parent = stepGroupById(project, commonParent);
            JsonArray parentSteps = parent.getAsJsonArray("stepIds");
            for (int i = parentSteps.size() - 1; i >= 0; i--) {
                if (selectedIds.contains(parentSteps.get(i).getAsString())) parentSteps.remove(i);
            }
        }
        JsonObject group = new JsonObject();
        group.addProperty("groupId", UUID.randomUUID().toString());
        group.addProperty("name", normalizedName);
        JsonArray members = new JsonArray();
        for (int index : ordered) members.add(draft.stepId(index));
        group.add("stepIds", members);
        group.addProperty("collapsed", false);
        if (commonParent != null) group.addProperty("parentGroupId", commonParent);
        stepGroups(project).add(group);
        reconcileStepGroups(project, draft);
        return group.get("groupId").getAsString();
    }

    public static String createParentStepGroup(JsonObject project, GuideDraft draft,
                                               List<String> groupIds, String name) {
        List<String> selected = groupIds.stream().distinct().toList();
        if (selected.size() < 2) throw new IllegalArgumentException("Select at least two Groups to nest.");
        Map<String, JsonObject> groupsById = stepGroupsById(project);
        String commonParent = null;
        boolean parentSet = false;
        for (String id : selected) {
            JsonObject group = groupsById.get(id);
            if (group == null) throw new IllegalArgumentException("A selected Group no longer exists.");
            String parent = group.has("parentGroupId") ? group.get("parentGroupId").getAsString() : null;
            if (!parentSet) {
                commonParent = parent;
                parentSet = true;
            } else if (!java.util.Objects.equals(commonParent, parent)) {
                commonParent = null;
            }
            for (String otherId : selected) {
                if (!id.equals(otherId) && isGroupDescendant(project, id, otherId)) {
                    throw new IllegalArgumentException("A Group cannot be nested inside itself.");
                }
            }
        }
        Set<String> selectedStepIds = new HashSet<>();
        for (String id : selected) collectGroupStepIds(id, groupsById, selectedStepIds);
        int previousIndex = -2;
        int selectedCount = 0;
        for (int i = 0; i < draft.stepIds().size(); i++) {
            if (!selectedStepIds.contains(draft.stepId(i))) continue;
            if (selectedCount > 0 && i != previousIndex + 1) {
                throw new IllegalArgumentException("Only neighboring steps or Groups can be nested.");
            }
            previousIndex = i;
            selectedCount++;
        }
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) normalizedName = "Group " + (groupsById.size() + 1);
        draft.checkpoint();
        JsonObject parent = new JsonObject();
        String parentId = UUID.randomUUID().toString();
        parent.addProperty("groupId", parentId);
        parent.addProperty("name", normalizedName);
        parent.add("stepIds", new JsonArray());
        parent.addProperty("collapsed", false);
        if (commonParent != null) parent.addProperty("parentGroupId", commonParent);
        for (String childId : selected) {
            JsonObject child = groupsById.get(childId);
            child.addProperty("parentGroupId", parentId);
        }
        stepGroups(project).add(parent);
        reconcileStepGroups(project, draft);
        return parentId;
    }

    public static void renameStepGroup(JsonObject project, GuideDraft draft, String groupId, String name) {
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) throw new IllegalArgumentException("Enter a name for the group.");
        for (JsonElement element : stepGroups(project)) {
            JsonObject group = element.getAsJsonObject();
            if (group.get("groupId").getAsString().equals(groupId)) {
                draft.checkpoint();
                group.addProperty("name", normalizedName);
                return;
            }
        }
        throw new IllegalArgumentException("The selected editor group no longer exists.");
    }

    public static void removeStepGroup(JsonObject project, GuideDraft draft, String groupId) {
        JsonArray groups = stepGroups(project);
        for (int i = 0; i < groups.size(); i++) {
            JsonObject removed = groups.get(i).getAsJsonObject();
            if (!removed.get("groupId").getAsString().equals(groupId)) continue;
            draft.checkpoint();
            String parentId = removed.has("parentGroupId") ? removed.get("parentGroupId").getAsString() : null;
            JsonObject parent = parentId == null ? null : stepGroupById(project, parentId);
            if (parent != null) {
                JsonArray parentSteps = parent.getAsJsonArray("stepIds");
                for (JsonElement stepId : removed.getAsJsonArray("stepIds")) parentSteps.add(stepId.deepCopy());
            }
            for (JsonElement element : groups) {
                JsonObject child = element.getAsJsonObject();
                if (!child.has("parentGroupId") || !child.get("parentGroupId").getAsString().equals(groupId)) continue;
                if (parentId == null) child.remove("parentGroupId");
                else child.addProperty("parentGroupId", parentId);
            }
            groups.remove(i);
            reconcileStepGroups(project, draft);
            return;
        }
        throw new IllegalArgumentException("The selected editor group no longer exists.");
    }

    public static void toggleStepGroupCollapsed(JsonObject project, GuideDraft draft, String groupId) {
        JsonObject group = stepGroupById(project, groupId);
        draft.checkpoint();
        group.addProperty("collapsed", !group.has("collapsed") || !group.get("collapsed").getAsBoolean());
    }

    public static JsonObject stepGroupById(JsonObject project, String groupId) {
        JsonObject group = stepGroupsById(project).get(groupId);
        if (group == null) throw new IllegalArgumentException("The selected editor Group no longer exists.");
        return group;
    }

    public static int stepGroupStepCount(JsonObject project, String groupId) {
        Map<String, JsonObject> groups = stepGroupsById(project);
        return stepGroupStepCount(groupId, groups, new HashSet<>());
    }

    private static int stepGroupStepCount(String groupId, Map<String, JsonObject> groups, Set<String> seen) {
        if (!seen.add(groupId)) return 0;
        JsonObject group = groups.get(groupId);
        if (group == null) return 0;
        int count = group.getAsJsonArray("stepIds").size();
        for (JsonObject child : groups.values()) {
            if (child.has("parentGroupId") && child.get("parentGroupId").getAsString().equals(groupId)) {
                count += stepGroupStepCount(child.get("groupId").getAsString(), groups, seen);
            }
        }
        return count;
    }

    public static boolean isStepGroupSelection(JsonObject project, GuideDraft draft, List<Integer> indices) {
        if (project == null || indices.isEmpty()) return false;
        Set<String> selectedIds = new HashSet<>();
        for (int index : indices) {
            if (index < 0 || index >= draft.steps().size()) return false;
            selectedIds.add(draft.stepId(index));
        }
        if (selectedIds.size() != indices.size()) return false;
        for (JsonElement element : stepGroups(project)) {
            if (memberSet(element.getAsJsonObject().getAsJsonArray("stepIds")).equals(selectedIds)) return true;
        }
        return false;
    }

    public static JsonObject stepGroupForStep(JsonObject project, String stepId) {
        if (project == null) return null;
        for (JsonElement element : stepGroups(project)) {
            JsonObject group = element.getAsJsonObject();
            if (memberSet(group.getAsJsonArray("stepIds")).contains(stepId)) return group.deepCopy();
        }
        return null;
    }

    public static void reconcileStepGroups(JsonObject project, GuideDraft draft) {
        JsonArray existing = stepGroups(project);
        JsonArray reconciled = new JsonArray();
        Set<String> valid = new HashSet<>(draft.stepIds());
        for (JsonElement element : existing) {
            JsonObject source = element.getAsJsonObject();
            Set<String> members = memberSet(source.getAsJsonArray("stepIds"));
            JsonArray ordered = new JsonArray();
            for (String id : draft.stepIds()) if (valid.contains(id) && members.contains(id)) ordered.add(id);
            JsonObject group = new JsonObject();
            group.add("groupId", source.get("groupId").deepCopy());
            group.add("name", source.get("name").deepCopy());
            group.add("stepIds", ordered);
            group.addProperty("collapsed", source.has("collapsed") && source.get("collapsed").getAsBoolean());
            if (source.has("parentGroupId")) group.add("parentGroupId", source.get("parentGroupId").deepCopy());
            reconciled.add(group);
        }
        project.add("stepGroups", reconciled);
        boolean changed;
        do {
            changed = false;
            Map<String, JsonObject> groupsById = stepGroupsById(project);
            for (int i = reconciled.size() - 1; i >= 0; i--) {
                JsonObject group = reconciled.get(i).getAsJsonObject();
                String groupId = group.get("groupId").getAsString();
                boolean hasChildren = groupsById.values().stream().anyMatch(candidate ->
                    candidate.has("parentGroupId") && candidate.get("parentGroupId").getAsString().equals(groupId));
                if (!group.getAsJsonArray("stepIds").isEmpty() || hasChildren) continue;
                String parentId = group.has("parentGroupId") ? group.get("parentGroupId").getAsString() : null;
                for (JsonObject candidate : groupsById.values()) {
                    if (!candidate.has("parentGroupId") ||
                        !candidate.get("parentGroupId").getAsString().equals(groupId)) continue;
                    if (parentId == null) candidate.remove("parentGroupId");
                    else candidate.addProperty("parentGroupId", parentId);
                }
                reconciled.remove(i);
                changed = true;
            }
            project.add("stepGroups", reconciled);
        } while (changed);
    }

    public static JsonObject stepMetadata(JsonObject project, String stepId) {
        JsonObject metadata = stepMetadataMap(project);
        if (!metadata.has(stepId)) metadata.add(stepId, stepMetadata(false));
        JsonObject value = metadata.getAsJsonObject(stepId);
        if (!value.has("theme")) value.add("theme", defaultTheme());
        if (!value.has("confirmedUnknownItemIds")) value.add("confirmedUnknownItemIds", new JsonArray());
        if (!value.has("prerequisiteMode")) value.addProperty("prerequisiteMode", "inline");
        if (!value.has("existingPrerequisiteStepIds")) value.add("existingPrerequisiteStepIds", new JsonArray());
        return value;
    }

    public static String prerequisiteMode(JsonObject project, String stepId) {
        if (project == null) return "inline";
        JsonObject metadata = stepMetadata(project, stepId);
        if (!metadata.has("prerequisiteMode")) return "inline";
        String mode = metadata.get("prerequisiteMode").getAsString();
        return Set.of("inline", "nested", "existingStepIds").contains(mode) ? mode : "inline";
    }

    public static List<String> existingPrerequisiteStepIds(JsonObject project, String stepId) {
        if (project == null) return List.of();
        JsonObject metadata = stepMetadata(project, stepId);
        if (!metadata.has("existingPrerequisiteStepIds") ||
            !metadata.get("existingPrerequisiteStepIds").isJsonArray()) return List.of();
        List<String> ids = new ArrayList<>();
        for (JsonElement element : metadata.getAsJsonArray("existingPrerequisiteStepIds")) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                ids.add(element.getAsString());
            }
        }
        return List.copyOf(ids);
    }

    public static void setPrerequisiteMetadata(JsonObject project, String stepId, String mode,
                                               List<String> existingStepIds) {
        if (project == null || stepId == null || stepId.isBlank()) return;
        if (!Set.of("inline", "nested", "existingStepIds").contains(mode)) {
            throw new IllegalArgumentException("Unknown prerequisite mode.");
        }
        JsonObject metadata = stepMetadata(project, stepId);
        metadata.addProperty("prerequisiteMode", mode);
        JsonArray ids = new JsonArray();
        Set<String> unique = new LinkedHashSet<>();
        if (existingStepIds != null) {
            for (String id : existingStepIds) {
                if (id != null && !id.isBlank() && !id.equals(stepId) && unique.add(id)) ids.add(id);
            }
        }
        metadata.add("existingPrerequisiteStepIds", ids);
    }

    public static void updateStepMetadata(JsonObject project, String stepId, String title, String note) {
        JsonObject metadata = stepMetadata(project, stepId);
        String updatedTitle = title == null ? "" : title;
        String updatedNote = note == null ? "" : note;
        if (!metadata.get("title").getAsString().equals(updatedTitle) ||
            !metadata.get("note").getAsString().equals(updatedNote)) {
            metadata.addProperty("instructionOverride", false);
        }
        metadata.addProperty("title", updatedTitle);
        metadata.addProperty("note", updatedNote);
    }

    public static void setInstructionOverride(JsonObject project, GuideDraft draft, String stepId, boolean override) {
        JsonObject metadata = stepMetadata(project, stepId);
        if (metadata.get("instructionOverride").getAsBoolean() == override) return;
        draft.checkpoint();
        metadata.addProperty("instructionOverride", override);
    }

    public static void setStepTheme(JsonObject project, GuideDraft draft, String stepId,
                                    boolean enabled, JsonObject theme) {
        JsonObject metadata = stepMetadata(project, stepId);
        JsonObject updatedTheme = theme == null ? defaultTheme() : theme.deepCopy();
        validateTheme(updatedTheme);
        if (metadata.get("themeOverride").getAsBoolean() == enabled &&
            metadata.getAsJsonObject("theme").equals(updatedTheme)) return;
        draft.checkpoint();
        metadata.addProperty("themeOverride", enabled);
        metadata.add("theme", updatedTheme);
    }

    public static JsonObject defaultStepTheme() {
        return defaultTheme();
    }

    public static JsonObject globalTheme(JsonObject project) {
        if (!project.has("globalTheme")) project.add("globalTheme", defaultTheme());
        if (!project.get("globalTheme").isJsonObject()) {
            throw new IllegalArgumentException("Project global theme must be an object.");
        }
        return project.getAsJsonObject("globalTheme");
    }

    public static void setGlobalTheme(JsonObject project, GuideDraft draft, JsonObject theme) {
        JsonObject updatedTheme = theme == null ? defaultTheme() : theme.deepCopy();
        validateTheme(updatedTheme);
        JsonObject current = globalTheme(project);
        if (current.equals(updatedTheme)) return;
        draft.checkpoint();
        project.add("globalTheme", updatedTheme);
    }

    public static boolean isUnknownItemConfirmed(JsonObject project, String stepId, String itemId) {
        JsonArray confirmed = stepMetadata(project, stepId).getAsJsonArray("confirmedUnknownItemIds");
        for (JsonElement element : confirmed) if (element.getAsString().equals(itemId)) return true;
        return false;
    }

    public static void confirmUnknownItemId(JsonObject project, GuideDraft draft, String stepId, String itemId) {
        confirmUnknownItemIds(project, draft, stepId, List.of(itemId));
    }

    public static void confirmUnknownItemIds(JsonObject project, GuideDraft draft, String stepId,
                                             List<String> itemIds) {
        JsonObject metadata = stepMetadata(project, stepId);
        JsonArray confirmed = metadata.getAsJsonArray("confirmedUnknownItemIds");
        Set<String> existing = new HashSet<>();
        for (JsonElement element : confirmed) existing.add(element.getAsString());
        List<String> additions = itemIds.stream().filter(id -> !existing.contains(id)).distinct().toList();
        if (additions.isEmpty()) return;
        draft.checkpoint();
        additions.forEach(confirmed::add);
    }

    public static void copyStepMetadata(JsonObject project, List<String> sourceIds, List<String> targetIds) {
        if (sourceIds.size() != targetIds.size()) return;
        JsonObject metadata = stepMetadataMap(project);
        for (int i = 0; i < sourceIds.size(); i++) {
            JsonObject source = metadata.getAsJsonObject(sourceIds.get(i));
            if (source != null) metadata.add(targetIds.get(i), source.deepCopy());
        }
    }

    public static void reconcileStepMetadata(JsonObject project, GuideDraft draft) {
        JsonObject existing = stepMetadataMap(project);
        Set<String> valid = new HashSet<>(draft.stepIds());
        for (String id : new ArrayList<>(existing.keySet())) {
            if (!valid.contains(id)) existing.remove(id);
        }
        for (String id : draft.stepIds()) {
            if (!existing.has(id)) existing.add(id, stepMetadata(false));
            else {
                JsonObject value = existing.getAsJsonObject(id);
                if (!value.has("theme")) value.add("theme", defaultTheme());
                if (!value.has("confirmedUnknownItemIds")) {
                    value.add("confirmedUnknownItemIds", new JsonArray());
                }
                if (!value.has("prerequisiteMode")) value.addProperty("prerequisiteMode", "inline");
                if (!value.get("prerequisiteMode").isJsonPrimitive() ||
                    !value.getAsJsonPrimitive("prerequisiteMode").isString()) {
                    value.addProperty("prerequisiteMode", "inline");
                }
                if (!Set.of("inline", "nested", "existingStepIds")
                    .contains(value.get("prerequisiteMode").getAsString())) {
                    value.addProperty("prerequisiteMode", "inline");
                }
                if (!value.has("existingPrerequisiteStepIds") ||
                    !value.get("existingPrerequisiteStepIds").isJsonArray()) {
                    value.add("existingPrerequisiteStepIds", new JsonArray());
                }
                JsonArray references = value.getAsJsonArray("existingPrerequisiteStepIds");
                JsonArray reconciled = new JsonArray();
                Set<String> seen = new HashSet<>();
                for (JsonElement reference : references) {
                    if (reference.isJsonPrimitive() && reference.getAsJsonPrimitive().isString()) {
                        String referenceId = reference.getAsString();
                        if (!referenceId.equals(id) && valid.contains(referenceId) && seen.add(referenceId)) {
                            reconciled.add(referenceId);
                        }
                    }
                }
                value.add("existingPrerequisiteStepIds", reconciled);
            }
        }
    }

    private static JsonObject stepMetadataMap(JsonObject project) {
        if (!project.has("stepMeta")) project.add("stepMeta", new JsonObject());
        if (!project.get("stepMeta").isJsonObject()) {
            throw new IllegalArgumentException("Project step metadata must be an object.");
        }
        return project.getAsJsonObject("stepMeta");
    }

    private static JsonObject createStepMetadata(GuideDraft draft, List<String> stepIds, boolean imported) {
        JsonObject metadata = new JsonObject();
        for (int i = 0; i < stepIds.size(); i++) {
            boolean hasInstruction = i < draft.steps().size() && draft.step(i).has("instruction") &&
                draft.step(i).get("instruction").isJsonPrimitive() &&
                !draft.step(i).get("instruction").getAsString().isBlank();
            JsonObject step = stepMetadata(imported && hasInstruction);
            if (imported && hasInstruction) {
                step.addProperty("title",
                    GuideInstructionFormatter.titleFromInstruction(draft.step(i).get("instruction").getAsString()));
            }
            metadata.add(stepIds.get(i), step);
        }
        return metadata;
    }

    private static JsonObject stepMetadata(boolean instructionOverride) {
        JsonObject metadata = new JsonObject();
        metadata.addProperty("title", "");
        metadata.addProperty("note", "");
        metadata.addProperty("instructionOverride", instructionOverride);
        metadata.addProperty("themeOverride", false);
        metadata.add("theme", defaultTheme());
        metadata.add("confirmedUnknownItemIds", new JsonArray());
        metadata.addProperty("prerequisiteMode", "inline");
        metadata.add("existingPrerequisiteStepIds", new JsonArray());
        return metadata;
    }

    private static JsonObject defaultTheme() {
        JsonObject theme = new JsonObject();
        theme.addProperty("title", "&5");
        theme.addProperty("item", "&9");
        theme.addProperty("count", "&b");
        theme.addProperty("skillLevel", "&6&l");
        return theme;
    }

    private static void validateStepMetadata(JsonElement element, List<String> stepIds) {
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException("Project step metadata must be an object.");
        }
        Set<String> valid = new HashSet<>(stepIds);
        JsonObject metadata = element.getAsJsonObject();
        for (var entry : metadata.entrySet()) {
            if (!valid.contains(entry.getKey()) || !entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException("Project step metadata has an invalid step identity.");
            }
            JsonObject value = entry.getValue().getAsJsonObject();
            if (!stringProperty(value, "title") || !stringProperty(value, "note") ||
                !booleanProperty(value, "instructionOverride") || !booleanProperty(value, "themeOverride")) {
                throw new IllegalArgumentException("Project step metadata is malformed.");
            }
            if (value.has("theme")) {
                if (!value.get("theme").isJsonObject()) {
                    throw new IllegalArgumentException("Project step theme is malformed.");
                }
                validateTheme(value.getAsJsonObject("theme"));
            }
            if (value.has("confirmedUnknownItemIds")) {
                if (!value.get("confirmedUnknownItemIds").isJsonArray()) {
                    throw new IllegalArgumentException("Confirmed item identities are malformed.");
                }
                for (JsonElement itemId : value.getAsJsonArray("confirmedUnknownItemIds")) {
                    if (!itemId.isJsonPrimitive() || !itemId.getAsJsonPrimitive().isString() ||
                        itemId.getAsString().isBlank()) {
                        throw new IllegalArgumentException("A confirmed item identity is malformed.");
                    }
                }
            }
            if (value.has("prerequisiteMode")) {
                if (!stringProperty(value, "prerequisiteMode") ||
                    !Set.of("inline", "nested", "existingStepIds")
                        .contains(value.get("prerequisiteMode").getAsString())) {
                    throw new IllegalArgumentException("Prerequisite mode is malformed.");
                }
            }
            if (value.has("existingPrerequisiteStepIds")) {
                if (!value.get("existingPrerequisiteStepIds").isJsonArray()) {
                    throw new IllegalArgumentException("Existing prerequisite step identities are malformed.");
                }
                Set<String> seen = new HashSet<>();
                for (JsonElement reference : value.getAsJsonArray("existingPrerequisiteStepIds")) {
                    if (!reference.isJsonPrimitive() || !reference.getAsJsonPrimitive().isString()) {
                        throw new IllegalArgumentException("An existing prerequisite step identity is malformed.");
                    }
                    String id = reference.getAsString();
                    if (id.isBlank() || id.equals(entry.getKey()) ||
                        !valid.contains(id) || !seen.add(id)) {
                        throw new IllegalArgumentException("An existing prerequisite step identity is invalid.");
                    }
                }
            }
        }
    }

    private static void validateTheme(JsonObject theme) {
        for (String key : List.of("title", "item", "count", "skillLevel")) {
            if (!stringProperty(theme, key) ||
                !theme.get(key).getAsString().matches("(?i)(?:&[0-9a-fk-or])+")) {
                throw new IllegalArgumentException("Theme contains an invalid formatting code.");
            }
        }
    }

    private static boolean stringProperty(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() &&
            object.getAsJsonPrimitive(key).isString();
    }

    private static boolean booleanProperty(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() &&
            object.getAsJsonPrimitive(key).isBoolean();
    }

    private static JsonArray stepGroups(JsonObject project) {
        if (!project.has("stepGroups")) project.add("stepGroups", new JsonArray());
        if (!project.get("stepGroups").isJsonArray()) {
            throw new IllegalArgumentException("Project editor groups must be an array.");
        }
        return project.getAsJsonArray("stepGroups");
    }

    private static void validateStepGroups(JsonElement element, List<String> stepIds) {
        if (element == null) return;
        if (!element.isJsonArray()) throw new IllegalArgumentException("Project editor groups must be an array.");
        Set<String> valid = new HashSet<>(stepIds);
        Set<String> usedSteps = new HashSet<>();
        Set<String> usedGroupIds = new HashSet<>();
        Map<String, JsonObject> groupsById = new HashMap<>();
        for (JsonElement value : element.getAsJsonArray()) {
            if (!value.isJsonObject()) throw new IllegalArgumentException("An editor group must be an object.");
            JsonObject group = value.getAsJsonObject();
            if (group.size() < 3 || group.size() > 5 || !group.has("groupId") ||
                !group.get("groupId").isJsonPrimitive() ||
                !group.getAsJsonPrimitive("groupId").isString() || !group.has("name") ||
                !group.get("name").isJsonPrimitive() || !group.getAsJsonPrimitive("name").isString() ||
                group.get("name").getAsString().isBlank() || !group.has("stepIds") ||
                !group.get("stepIds").isJsonArray() ||
                group.keySet().stream().anyMatch(key ->
                    !Set.of("groupId", "name", "stepIds", "parentGroupId", "collapsed").contains(key))) {
                throw new IllegalArgumentException("An editor group is malformed.");
            }
            String groupId = group.get("groupId").getAsString();
            if (groupId.isBlank() || !usedGroupIds.add(groupId)) {
                throw new IllegalArgumentException("An editor group identity is invalid or duplicated.");
            }
            if (group.has("parentGroupId") && (!group.get("parentGroupId").isJsonPrimitive() ||
                !group.getAsJsonPrimitive("parentGroupId").isString() ||
                group.get("parentGroupId").getAsString().isBlank())) {
                throw new IllegalArgumentException("An editor Group parent identity is malformed.");
            }
            if (group.has("collapsed") && (!group.get("collapsed").isJsonPrimitive() ||
                !group.getAsJsonPrimitive("collapsed").isBoolean())) {
                throw new IllegalArgumentException("An editor Group collapse state is malformed.");
            }
            groupsById.put(groupId, group);
            JsonArray members = group.getAsJsonArray("stepIds");
            for (JsonElement member : members) {
                if (!member.isJsonPrimitive() || !member.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException("An editor group member identity is malformed.");
                }
                String id = member.getAsString();
                if (!valid.contains(id) || !usedSteps.add(id)) {
                    throw new IllegalArgumentException("An editor group member is invalid or belongs to multiple groups.");
                }
            }
        }
        for (JsonObject group : groupsById.values()) {
            if (group.has("parentGroupId")) {
                String parentId = group.get("parentGroupId").getAsString();
                if (!groupsById.containsKey(parentId) || parentId.equals(group.get("groupId").getAsString())) {
                    throw new IllegalArgumentException("An editor Group parent is invalid.");
                }
            }
            Set<String> ancestors = new HashSet<>();
            JsonObject current = group;
            while (current.has("parentGroupId")) {
                String parentId = current.get("parentGroupId").getAsString();
                if (!ancestors.add(parentId)) throw new IllegalArgumentException("Editor Group nesting cannot contain cycles.");
                current = groupsById.get(parentId);
                if (current == null) throw new IllegalArgumentException("An editor Group parent is invalid.");
            }
            boolean hasChildren = groupsById.values().stream().anyMatch(candidate ->
                candidate.has("parentGroupId") &&
                    candidate.get("parentGroupId").getAsString().equals(group.get("groupId").getAsString()));
            if (group.getAsJsonArray("stepIds").isEmpty() && !hasChildren) {
                throw new IllegalArgumentException("An editor Group must contain a step or another Group.");
            }
        }
    }

    private static Map<String, JsonObject> stepGroupsById(JsonObject project) {
        Map<String, JsonObject> result = new HashMap<>();
        for (JsonElement element : stepGroups(project)) {
            JsonObject group = element.getAsJsonObject();
            result.put(group.get("groupId").getAsString(), group);
        }
        return result;
    }

    private static boolean isGroupDescendant(JsonObject project, String ancestorId, String candidateId) {
        Map<String, JsonObject> groups = stepGroupsById(project);
        JsonObject candidate = groups.get(candidateId);
        Set<String> visited = new HashSet<>();
        while (candidate != null && candidate.has("parentGroupId")) {
            String parentId = candidate.get("parentGroupId").getAsString();
            if (!visited.add(parentId)) return false;
            if (parentId.equals(ancestorId)) return true;
            candidate = groups.get(parentId);
        }
        return false;
    }

    private static void collectGroupStepIds(String groupId, Map<String, JsonObject> groups, Set<String> stepIds) {
        JsonObject group = groups.get(groupId);
        if (group == null) return;
        for (JsonElement stepId : group.getAsJsonArray("stepIds")) stepIds.add(stepId.getAsString());
        for (JsonObject child : groups.values()) {
            if (child.has("parentGroupId") && child.get("parentGroupId").getAsString().equals(groupId)) {
                collectGroupStepIds(child.get("groupId").getAsString(), groups, stepIds);
            }
        }
    }

    public static String createFolder(JsonObject project, String parentId, String name) {
        JsonObject parent = findFolder(project.getAsJsonObject("root"), parentId);
        if (parent == null) throw new IllegalArgumentException("Select a folder where the new folder should be created.");
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) throw new IllegalArgumentException("Enter a folder name.");
        String id = UUID.randomUUID().toString();
        parent.getAsJsonArray("children").add(folder(id, normalizedName));
        parent.addProperty("expanded", true);
        return id;
    }

    /** Whether a folder (or "root") or an editor Group row is currently expanded. */
    public static boolean isNodeExpanded(JsonObject project, String id, String type) {
        if (type.equals("group")) {
            JsonObject group = stepGroupById(project, id);
            return !group.has("collapsed") || !group.get("collapsed").getAsBoolean();
        }
        if (type.equals("folder")) {
            JsonObject folder = findFolder(project.getAsJsonObject("root"), id);
            if (folder == null) throw new IllegalArgumentException("The selected folder no longer exists.");
            return !folder.has("expanded") || folder.get("expanded").getAsBoolean();
        }
        throw new IllegalArgumentException("Only folders and Groups can be expanded or collapsed.");
    }

    /**
     * The single expand/collapse operation used by both the tree arrow and the Step Details button.
     * Returns whether the node is expanded afterwards.
     */
    public static boolean toggleNode(JsonObject project, GuideDraft draft, String id, String type) {
        isNodeExpanded(project, id, type);
        if (type.equals("group")) {
            toggleStepGroupCollapsed(project, draft, id);
        } else {
            draft.checkpoint();
            toggleFolder(project, id);
        }
        return isNodeExpanded(project, id, type);
    }

    public static int folderStepCount(JsonObject project, String folderId) {
        JsonObject folder = findFolder(project.getAsJsonObject("root"), folderId);
        if (folder == null) return 0;
        List<String> ids = new ArrayList<>();
        collectStepIds(folder, ids);
        return ids.size();
    }

    public static String createFolderWithSteps(JsonObject project, GuideDraft draft, String parentId,
                                               String name, List<Integer> indices) {
        List<Integer> ordered = indices.stream().distinct().sorted().toList();
        if (ordered.isEmpty()) throw new IllegalArgumentException("Select steps first.");
        if (ordered.size() != indices.size() || ordered.get(0) < 0 ||
            ordered.get(ordered.size() - 1) >= draft.steps().size()) {
            throw new IllegalArgumentException("Select valid steps first.");
        }
        for (int i = 1; i < ordered.size(); i++) {
            if (ordered.get(i) != ordered.get(i - 1) + 1) {
                throw new IllegalArgumentException("Select neighboring steps to put them in one folder.");
            }
        }
        JsonObject parent = findFolder(project.getAsJsonObject("root"), parentId);
        if (parent == null) throw new IllegalArgumentException("Select a folder where the new folder should be created.");
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) throw new IllegalArgumentException("Enter a folder name.");

        draft.checkpoint();
        String folderId = UUID.randomUUID().toString();
        parent.getAsJsonArray("children").add(folder(folderId, normalizedName));
        parent.addProperty("expanded", true);
        List<String> stepIds = ordered.stream().map(draft::stepId).toList();
        moveSteps(project, stepIds, folderId);
        return folderId;
    }

    public static void renameFolder(JsonObject project, String folderId, String name) {
        JsonObject folder = findFolder(project.getAsJsonObject("root"), folderId);
        if (folder == null || folderId.equals("root")) throw new IllegalArgumentException("The root folder cannot be renamed.");
        folder.addProperty("name", name);
    }

    public static void toggleFolder(JsonObject project, String folderId) {
        JsonObject folder = findFolder(project.getAsJsonObject("root"), folderId);
        if (folder == null) return;
        folder.addProperty("expanded", !folder.has("expanded") || !folder.get("expanded").getAsBoolean());
    }

    public static void deleteFolder(JsonObject project, String folderId) {
        if (folderId.equals("root")) throw new IllegalArgumentException("The root folder cannot be deleted.");
        ParentNode parentNode = findParent(project.getAsJsonObject("root"), folderId);
        if (parentNode == null) return;
        JsonObject folder = parentNode.children.get(parentNode.index).getAsJsonObject();
        JsonArray contents = folder.getAsJsonArray("children");
        JsonArray updated = new JsonArray();
        for (int i = 0; i < parentNode.children.size(); i++) {
            if (i == parentNode.index) updated.addAll(contents);
            else updated.add(parentNode.children.get(i));
        }
        parentNode.parent.add("children", updated);
    }

    public static void moveSteps(JsonObject project, List<String> stepIds, String targetFolderId) {
        JsonObject target = findFolder(project.getAsJsonObject("root"), targetFolderId);
        if (target == null) throw new IllegalArgumentException("Select a destination folder.");
        Set<String> moving = new HashSet<>(stepIds);
        if (moving.isEmpty()) throw new IllegalArgumentException("Select one or more steps in the guide first.");
        removeSteps(project.getAsJsonObject("root"), moving);
        for (String id : stepIds) target.getAsJsonArray("children").add(stepNode(id));
        target.addProperty("expanded", true);
    }

    public static String folderForStep(JsonObject project, String stepId) {
        Map<String, String> stepFolders = new HashMap<>();
        indexStepFolders(project.getAsJsonObject("root"), "root", stepFolders);
        return stepFolders.getOrDefault(stepId, "root");
    }

    public static void moveFolder(JsonObject project, String folderId, String targetFolderId) {
        if (folderId.equals("root")) throw new IllegalArgumentException("The root folder cannot be moved.");
        JsonObject target = findFolder(project.getAsJsonObject("root"), targetFolderId);
        if (target == null) throw new IllegalArgumentException("Select a destination folder.");
        JsonObject source = findFolder(project.getAsJsonObject("root"), folderId);
        if (source == null) return;
        if (containsFolder(source, targetFolderId)) {
            throw new IllegalArgumentException("A folder cannot be moved inside itself or one of its descendants.");
        }
        ParentNode parentNode = findParent(project.getAsJsonObject("root"), folderId);
        if (parentNode == null) return;
        JsonObject moving = parentNode.children.remove(parentNode.index).getAsJsonObject();
        parentNode.parent.add("children", parentNode.children);
        target.getAsJsonArray("children").add(moving);
        target.addProperty("expanded", true);
    }

    public static void reorderNode(JsonObject project, String nodeId, int direction) {
        if (direction != -1 && direction != 1) throw new IllegalArgumentException("Direction must be -1 or 1.");
        ParentNode parent = findParent(project.getAsJsonObject("root"), nodeId);
        if (parent == null) return;
        int other = parent.index + direction;
        if (other < 0 || other >= parent.children.size()) return;
        JsonElement current = parent.children.get(parent.index);
        parent.children.set(parent.index, parent.children.get(other));
        parent.children.set(other, current);
    }

    public static void moveNodeRelative(JsonObject project, String nodeId, String targetId, boolean before) {
        if (nodeId.equals("root")) throw new IllegalArgumentException("The root folder cannot be moved.");
        if (nodeId.equals(targetId)) return;
        JsonObject root = project.getAsJsonObject("root");
        ParentNode source = findParent(root, nodeId);
        if (source == null) throw new IllegalArgumentException("The dragged item no longer exists.");
        JsonElement moving = source.children.remove(source.index);
        source.parent.add("children", source.children);
        ParentNode target = findParent(root, targetId);
        if (target == null) {
            insertChild(source.parent, Math.min(source.index, source.children.size()), moving);
            throw new IllegalArgumentException("The drop target no longer exists.");
        }
        insertChild(target.parent, target.index + (before ? 0 : 1), moving);
    }

    public static void duplicateFolder(JsonObject project, String folderId, GuideDraft draft) {
        if (folderId.equals("root")) throw new IllegalArgumentException("Select a nested folder to duplicate.");
        JsonObject source = findFolder(project.getAsJsonObject("root"), folderId);
        if (source == null) throw new IllegalArgumentException("Select a folder to duplicate.");
        List<String> oldIds = new ArrayList<>();
        collectStepIds(source, oldIds);
        List<String> copiedSourceIds = new ArrayList<>();
        if (oldIds.isEmpty()) {
            ParentNode parent = findParent(project.getAsJsonObject("root"), folderId);
            if (parent == null) return;
            JsonObject clone = cloneFolder(source, new JsonObject(), false);
            insertChild(parent.parent, parent.index + 1, clone);
            return;
        }
        List<String> currentIds = draft.stepIds();
        JsonArray copies = new JsonArray();
        for (String id : oldIds) {
            int index = currentIds.indexOf(id);
            if (index >= 0) {
                copies.add(draft.step(index).deepCopy());
                copiedSourceIds.add(id);
            }
        }
        int copyCount = copies.size();
        draft.addSteps(copies, draft.steps().size());
        List<String> insertedIds = draft.stepIds().subList(draft.stepIds().size() - copyCount, draft.stepIds().size());
        JsonObject mapping = new JsonObject();
        for (int i = 0; i < copyCount; i++) mapping.addProperty(copiedSourceIds.get(i), insertedIds.get(i));
        duplicatePlaceReferences(project, mapping);
        duplicateDoTogetherSets(project, mapping);
        duplicateStepGroups(project, mapping);
        duplicateStepMetadata(project, mapping);
        ParentNode parent = findParent(project.getAsJsonObject("root"), folderId);
        if (parent == null) return;
        JsonObject clone = cloneFolder(source, mapping, false);
        clone.addProperty("name", source.get("name").getAsString() + " copy");
        insertChild(parent.parent, parent.index + 1, clone);
    }

    public static void addPlaceReference(JsonObject project, String stepId, String placeId,
                                         boolean navigation, int waypointIndex) {
        addPlaceReference(project, stepId, placeId, navigation, waypointIndex, -1);
    }

    public static void addPlaceReference(JsonObject project, String stepId, String placeId,
                                         boolean navigation, int waypointIndex, int entityIndex) {
        if (placeId == null || placeId.isBlank()) return;
        JsonObject references = project.has("placeRefs") && project.get("placeRefs").isJsonObject()
            ? project.getAsJsonObject("placeRefs") : new JsonObject();
        JsonArray stepReferences = references.has(stepId) && references.get(stepId).isJsonArray()
            ? references.getAsJsonArray(stepId) : new JsonArray();
        JsonObject reference = new JsonObject();
        reference.addProperty("placeId", placeId);
        reference.addProperty("navigation", navigation);
        reference.addProperty("waypointIndex", waypointIndex);
        reference.addProperty("entityIndex", entityIndex);
        for (JsonElement existing : stepReferences) {
            JsonObject saved = existing.getAsJsonObject();
            if (saved.get("placeId").getAsString().equals(placeId) &&
                saved.get("navigation").getAsBoolean() == navigation &&
                saved.get("waypointIndex").getAsInt() == waypointIndex &&
                (saved.has("entityIndex") ? saved.get("entityIndex").getAsInt() : -1) == entityIndex) return;
        }
        stepReferences.add(reference);
        references.add(stepId, stepReferences);
        project.add("placeRefs", references);
    }

    public static void removeWaypointReferences(JsonObject project, String stepId, int removedIndex) {
        if (removedIndex < 0 || !project.has("placeRefs") || !project.get("placeRefs").isJsonObject()) return;
        JsonObject references = project.getAsJsonObject("placeRefs");
        if (!references.has(stepId) || !references.get(stepId).isJsonArray()) return;
        JsonArray stepReferences = references.getAsJsonArray(stepId);
        for (int i = stepReferences.size() - 1; i >= 0; i--) {
            JsonObject reference = stepReferences.get(i).getAsJsonObject();
            int index = reference.get("waypointIndex").getAsInt();
            if (index == removedIndex) {
                reference.addProperty("waypointIndex", -1);
                if (!reference.get("navigation").getAsBoolean() &&
                    (!reference.has("entityIndex") || reference.get("entityIndex").getAsInt() < 0)) {
                    stepReferences.remove(i);
                }
            } else if (index > removedIndex) {
                reference.addProperty("waypointIndex", index - 1);
            }
        }
        if (stepReferences.isEmpty()) references.remove(stepId);
    }

    public static JsonObject placeReferences(JsonObject project) {
        if (!project.has("placeRefs") || !project.get("placeRefs").isJsonObject()) {
            project.add("placeRefs", new JsonObject());
        }
        return project.getAsJsonObject("placeRefs");
    }

    public static JsonObject templateForFolder(JsonObject project, String folderId, GuideDraft draft) {
        JsonObject folder = findFolder(project.getAsJsonObject("root"), folderId);
        if (folder == null) throw new IllegalArgumentException("Select a folder to save to the library.");
        JsonObject references = placeReferences(project);
        return exportFolder(folder, draft, draft.stepIds(), references);
    }

    public static JsonObject templateForSteps(List<String> stepIds, GuideDraft draft, String name,
                                              JsonObject project) {
        JsonObject template = templateFolder(name);
        List<String> draftIds = draft.stepIds();
        for (String id : stepIds) {
            int index = draftIds.indexOf(id);
            if (index >= 0) {
                JsonObject node = templateStep(draft.step(index));
                JsonElement references = project == null ? null : placeReferences(project).get(id);
                if (references != null) node.add("placeRefs", references.deepCopy());
                template.getAsJsonArray("children").add(node);
            }
        }
        return template;
    }

    public static void insertTemplate(JsonObject project, JsonObject template, GuideDraft draft,
                                      String targetFolderId, int insertionIndex) {
        JsonObject target = findFolder(project.getAsJsonObject("root"), targetFolderId);
        if (target == null) throw new IllegalArgumentException("Select a destination folder.");
        validateTemplate(template);
        List<JsonObject> steps = new ArrayList<>();
        collectTemplateSteps(template, steps);
        JsonArray copies = new JsonArray();
        steps.forEach(step -> copies.add(step.deepCopy()));
        int start = Math.max(0, Math.min(insertionIndex, draft.steps().size()));
        draft.addSteps(copies, start);
        List<String> insertedIds = draft.stepIds().subList(start, start + copies.size());
        int[] cursor = {0};
        JsonObject references = placeReferences(project);
        target.getAsJsonArray("children").add(materializeTemplate(template, insertedIds, cursor, references));
        target.addProperty("expanded", true);
        reconcile(project, draft);
    }

    public static List<Row> rows(JsonObject project) {
        List<Row> rows = new ArrayList<>();
        JsonObject root = project.getAsJsonObject("root");
        boolean rootExpanded = !root.has("expanded") || root.get("expanded").getAsBoolean();
        rows.add(new Row("root", "folder", root.get("name").getAsString(), 0, null, rootExpanded, true));
        if (!rootExpanded) return rows;

        Map<String, JsonObject> groups = stepGroupsById(project);
        Map<String, Integer> stepOrder = new HashMap<>();
        JsonArray stepIds = project.getAsJsonArray("stepIds");
        for (int i = 0; i < stepIds.size(); i++) stepOrder.put(stepIds.get(i).getAsString(), i);
        Map<String, Integer> groupOrder = new HashMap<>();
        Set<String> groupedStepIds = new HashSet<>();
        for (JsonObject group : groups.values()) {
            for (JsonElement stepId : group.getAsJsonArray("stepIds")) groupedStepIds.add(stepId.getAsString());
            groupStartIndex(group.get("groupId").getAsString(), groups, stepOrder, groupOrder, new HashSet<>());
        }
        Map<String, String> stepFolders = new HashMap<>();
        indexStepFolders(root, "root", stepFolders);
        Map<String, List<JsonObject>> groupsByFolder = new HashMap<>();
        for (JsonObject group : groups.values()) {
            if (group.has("parentGroupId")) continue;
            int firstIndex = groupOrder.getOrDefault(group.get("groupId").getAsString(), Integer.MAX_VALUE);
            if (firstIndex == Integer.MAX_VALUE || firstIndex >= stepIds.size()) continue;
            String firstStepId = stepIds.get(firstIndex).getAsString();
            String folderId = stepFolders.getOrDefault(firstStepId, "root");
            groupsByFolder.computeIfAbsent(folderId, ignored -> new ArrayList<>()).add(group);
        }
        appendFolderChildren(root, "root", 1, groupedStepIds, groups, stepOrder, groupOrder,
            groupsByFolder, rows);
        return rows;
    }

    private static void indexStepFolders(JsonObject folder, String folderId, Map<String, String> stepFolders) {
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) {
                indexStepFolders(child, child.get("id").getAsString(), stepFolders);
            } else {
                stepFolders.put(child.get("stepId").getAsString(), folderId);
            }
        }
    }

    private static int firstStepOrder(JsonObject folder, Map<String, Integer> stepOrder) {
        int first = Integer.MAX_VALUE;
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) {
                first = Math.min(first, firstStepOrder(child, stepOrder));
            } else {
                first = Math.min(first, stepOrder.getOrDefault(child.get("stepId").getAsString(),
                    Integer.MAX_VALUE));
            }
        }
        return first;
    }

    private static void appendFolderChildren(JsonObject folder, String folderId, int depth,
                                             Set<String> groupedStepIds, Map<String, JsonObject> groups,
                                             Map<String, Integer> stepOrder, Map<String, Integer> groupOrder,
                                             Map<String, List<JsonObject>> groupsByFolder, List<Row> rows) {
        List<FolderTreeChild> children = new ArrayList<>();
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) {
                children.add(new FolderTreeChild(child.get("id").getAsString(), "folder",
                    firstStepOrder(child, stepOrder)));
            } else {
                String stepId = child.get("stepId").getAsString();
                if (!groupedStepIds.contains(stepId)) {
                    children.add(new FolderTreeChild(stepId, "step",
                        stepOrder.getOrDefault(stepId, Integer.MAX_VALUE)));
                }
            }
        }
        for (JsonObject group : groupsByFolder.getOrDefault(folderId, List.of())) {
            String groupId = group.get("groupId").getAsString();
            children.add(new FolderTreeChild(groupId, "group",
                groupOrder.getOrDefault(groupId, Integer.MAX_VALUE)));
        }
        children.sort(Comparator.comparingInt(FolderTreeChild::order)
            .thenComparingInt(child -> child.type().equals("group") ? 0 : child.type().equals("folder") ? 1 : 2)
            .thenComparing(FolderTreeChild::id));
        for (FolderTreeChild child : children) {
            if (child.type().equals("folder")) {
                flattenFolderRows(findFolder(folder, child.id()), folderId, depth, groupedStepIds, groups,
                    stepOrder, groupOrder, groupsByFolder, rows);
            } else if (child.type().equals("group")) {
                flattenGroupRows(groups.get(child.id()), groups, stepOrder, groupOrder, depth, folderId, rows);
            } else {
                rows.add(new Row(child.id(), "step", child.id(), depth, folderId, true, false));
            }
        }
    }

    private static int groupStartIndex(String groupId, Map<String, JsonObject> groups,
                                       Map<String, Integer> stepOrder, Map<String, Integer> cache,
                                       Set<String> visiting) {
        Integer cached = cache.get(groupId);
        if (cached != null) return cached;
        if (!visiting.add(groupId)) return Integer.MAX_VALUE;
        JsonObject group = groups.get(groupId);
        if (group == null) return Integer.MAX_VALUE;
        int first = Integer.MAX_VALUE;
        for (JsonElement stepId : group.getAsJsonArray("stepIds")) {
            first = Math.min(first, stepOrder.getOrDefault(stepId.getAsString(), Integer.MAX_VALUE));
        }
        for (JsonObject child : groups.values()) {
            if (child.has("parentGroupId") && child.get("parentGroupId").getAsString().equals(groupId)) {
                first = Math.min(first, groupStartIndex(child.get("groupId").getAsString(), groups,
                    stepOrder, cache, visiting));
            }
        }
        visiting.remove(groupId);
        cache.put(groupId, first);
        return first;
    }

    private static void flattenGroupRows(JsonObject group, Map<String, JsonObject> groups,
                                         Map<String, Integer> stepOrder, Map<String, Integer> groupOrder,
                                         int depth, String parentId, List<Row> rows) {
        String groupId = group.get("groupId").getAsString();
        boolean expanded = !group.has("collapsed") || !group.get("collapsed").getAsBoolean();
        rows.add(new Row(groupId, "group", group.get("name").getAsString(), depth, parentId, expanded, false));
        if (!expanded) return;
        List<GroupTreeChild> children = new ArrayList<>();
        for (JsonElement stepId : group.getAsJsonArray("stepIds")) {
            String id = stepId.getAsString();
            children.add(new GroupTreeChild(id, false, stepOrder.getOrDefault(id, Integer.MAX_VALUE)));
        }
        for (JsonObject candidate : groups.values()) {
            if (candidate.has("parentGroupId") &&
                candidate.get("parentGroupId").getAsString().equals(groupId)) {
                String id = candidate.get("groupId").getAsString();
                children.add(new GroupTreeChild(id, true, groupOrder.getOrDefault(id, Integer.MAX_VALUE)));
            }
        }
        children.sort(Comparator.comparingInt(GroupTreeChild::order)
            .thenComparing(child -> child.group() ? 0 : 1)
            .thenComparing(GroupTreeChild::id));
        for (GroupTreeChild child : children) {
            if (child.group()) {
                flattenGroupRows(groups.get(child.id()), groups, stepOrder, groupOrder,
                    depth + 1, groupId, rows);
            } else {
                rows.add(new Row(child.id(), "step", child.id(), depth + 1, groupId, true, false));
            }
        }
    }

    private static void flattenFolderRows(JsonObject folder, String parentId, int depth,
                                          Set<String> groupedStepIds, Map<String, JsonObject> groups,
                                          Map<String, Integer> stepOrder, Map<String, Integer> groupOrder,
                                          Map<String, List<JsonObject>> groupsByFolder, List<Row> rows) {
        String id = folder.get("id").getAsString();
        boolean expanded = !folder.has("expanded") || folder.get("expanded").getAsBoolean();
        rows.add(new Row(id, "folder", folder.get("name").getAsString(), depth, parentId, expanded, false));
        if (!expanded) return;
        appendFolderChildren(folder, id, depth + 1, groupedStepIds, groups, stepOrder, groupOrder,
            groupsByFolder, rows);
    }

    private static void validateTree(JsonObject root, List<String> stepIds) {
        Set<String> validSteps = new HashSet<>(stepIds);
        Set<String> seenSteps = new HashSet<>();
        Set<String> seenFolders = new HashSet<>();
        if (!root.has("type") || !root.get("type").getAsString().equals("folder") ||
            !root.has("id") || !root.get("id").getAsString().equals("root")) {
            throw new IllegalArgumentException("Project root folder is invalid.");
        }
        validateFolder(root, validSteps, seenSteps, seenFolders);
    }

    private static void validateFolder(JsonObject folder, Set<String> validSteps, Set<String> seenSteps,
                                       Set<String> seenFolders) {
        if (!folder.has("id") || !folder.get("id").isJsonPrimitive() ||
            !seenFolders.add(folder.get("id").getAsString()) ||
            !folder.has("name") || !folder.get("name").isJsonPrimitive() ||
            !folder.has("children") || !folder.get("children").isJsonArray()) {
            throw new IllegalArgumentException("A project folder is malformed or duplicated.");
        }
        for (JsonElement element : folder.getAsJsonArray("children")) {
            if (!element.isJsonObject()) throw new IllegalArgumentException("A folder child must be an object.");
            JsonObject child = element.getAsJsonObject();
            if (!child.has("type") || !child.get("type").isJsonPrimitive()) {
                throw new IllegalArgumentException("A folder child has no type.");
            }
            if (child.get("type").getAsString().equals("folder")) {
                validateFolder(child, validSteps, seenSteps, seenFolders);
            } else if (child.get("type").getAsString().equals("step")) {
                if (!child.has("stepId") || !validSteps.contains(child.get("stepId").getAsString()) ||
                    !seenSteps.add(child.get("stepId").getAsString())) {
                    throw new IllegalArgumentException("A project step reference is invalid or duplicated.");
                }
            } else {
                throw new IllegalArgumentException("Unknown project folder child type.");
            }
        }
    }

    private static void validatePlaceReferences(JsonElement element, List<String> stepIds) {
        if (element == null) return;
        if (!element.isJsonObject()) throw new IllegalArgumentException("Project place references must be an object.");
        Set<String> valid = new HashSet<>(stepIds);
        for (var entry : element.getAsJsonObject().entrySet()) {
            if (!valid.contains(entry.getKey()) || !entry.getValue().isJsonArray()) {
                throw new IllegalArgumentException("A project place reference has an invalid step identity.");
            }
            for (JsonElement ref : entry.getValue().getAsJsonArray()) {
                if (!ref.isJsonObject()) throw new IllegalArgumentException("A saved place reference is malformed.");
                JsonObject reference = ref.getAsJsonObject();
                if (!reference.has("placeId") || !reference.get("placeId").isJsonPrimitive() ||
                    !reference.getAsJsonPrimitive("placeId").isString() ||
                    !reference.has("navigation") || !reference.get("navigation").isJsonPrimitive() ||
                    !reference.getAsJsonPrimitive("navigation").isBoolean() ||
                    !reference.has("waypointIndex") || !reference.get("waypointIndex").isJsonPrimitive() ||
                    !reference.getAsJsonPrimitive("waypointIndex").isNumber() ||
                    reference.get("waypointIndex").getAsInt() < -1 ||
                    (reference.has("entityIndex") && (!reference.get("entityIndex").isJsonPrimitive() ||
                        !reference.getAsJsonPrimitive("entityIndex").isNumber() ||
                        reference.get("entityIndex").getAsInt() < -1))) {
                    throw new IllegalArgumentException("A saved place reference is malformed.");
                }
            }
        }
    }

    private static void copyPlaceReferences(JsonObject project, JsonObject mapping) {
        if (!project.has("placeRefs") || !project.get("placeRefs").isJsonObject()) return;
        JsonObject oldReferences = project.getAsJsonObject("placeRefs");
        JsonObject copiedReferences = new JsonObject();
        for (var entry : oldReferences.entrySet()) {
            if (mapping.has(entry.getKey())) {
                copiedReferences.add(mapping.get(entry.getKey()).getAsString(), entry.getValue().deepCopy());
            }
        }
        project.add("placeRefs", copiedReferences);
    }

    private static void copyDoTogetherSets(JsonObject project, JsonObject mapping) {
        if (!project.has("doTogetherSets") || !project.get("doTogetherSets").isJsonArray()) return;
        JsonArray copied = new JsonArray();
        for (JsonElement element : project.getAsJsonArray("doTogetherSets")) {
            JsonArray members = element.getAsJsonObject().getAsJsonArray("stepIds");
            List<String> mapped = new ArrayList<>();
            boolean complete = true;
            for (JsonElement member : members) {
                if (!mapping.has(member.getAsString())) {
                    complete = false;
                    break;
                }
                mapped.add(mapping.get(member.getAsString()).getAsString());
            }
            if (complete && mapped.size() >= 2) copied.add(doTogetherSet(mapped));
        }
        project.add("doTogetherSets", copied);
    }

    private static void copyStepGroups(JsonObject project, JsonObject mapping) {
        if (!project.has("stepGroups") || !project.get("stepGroups").isJsonArray()) return;
        JsonArray sourceGroups = project.getAsJsonArray("stepGroups");
        Map<String, String> groupIds = new HashMap<>();
        for (JsonElement element : sourceGroups) {
            groupIds.put(element.getAsJsonObject().get("groupId").getAsString(), UUID.randomUUID().toString());
        }
        JsonArray copied = new JsonArray();
        for (JsonElement element : sourceGroups) {
            JsonObject source = element.getAsJsonObject();
            JsonArray members = source.getAsJsonArray("stepIds");
            JsonArray mapped = new JsonArray();
            boolean complete = true;
            for (JsonElement member : members) {
                if (!mapping.has(member.getAsString())) {
                    complete = false;
                    break;
                }
                mapped.add(mapping.get(member.getAsString()).getAsString());
            }
            if (complete) {
                JsonObject group = new JsonObject();
                group.addProperty("groupId", groupIds.get(source.get("groupId").getAsString()));
                group.add("name", source.get("name").deepCopy());
                group.add("stepIds", mapped);
                group.addProperty("collapsed", source.has("collapsed") && source.get("collapsed").getAsBoolean());
                if (source.has("parentGroupId") && groupIds.containsKey(source.get("parentGroupId").getAsString())) {
                    group.addProperty("parentGroupId", groupIds.get(source.get("parentGroupId").getAsString()));
                }
                copied.add(group);
            }
        }
        project.add("stepGroups", copied);
    }

    private static void duplicatePlaceReferences(JsonObject project, JsonObject mapping) {
        JsonObject references = placeReferences(project);
        for (var entry : mapping.entrySet()) {
            JsonElement source = references.get(entry.getKey());
            if (source != null && source.isJsonArray()) {
                references.add(entry.getValue().getAsString(), source.deepCopy());
            }
        }
    }

    private static void duplicateDoTogetherSets(JsonObject project, JsonObject mapping) {
        JsonArray groups = doTogetherSets(project);
        JsonArray copies = new JsonArray();
        for (JsonElement element : groups) {
            JsonArray members = element.getAsJsonObject().getAsJsonArray("stepIds");
            List<String> mapped = new ArrayList<>();
            boolean complete = true;
            for (JsonElement member : members) {
                if (!mapping.has(member.getAsString())) {
                    complete = false;
                    break;
                }
                mapped.add(mapping.get(member.getAsString()).getAsString());
            }
            if (complete && mapped.size() >= 2) copies.add(doTogetherSet(mapped));
        }
        groups.addAll(copies);
    }

    private static void duplicateStepGroups(JsonObject project, JsonObject mapping) {
        JsonArray groups = stepGroups(project);
        Map<String, JsonObject> sourceById = stepGroupsById(project);
        Map<String, Boolean> eligible = new HashMap<>();
        for (String id : sourceById.keySet()) {
            isStepGroupDuplicable(id, sourceById, mapping, eligible, new HashSet<>());
        }
        Map<String, String> newIds = new HashMap<>();
        for (String id : sourceById.keySet()) {
            if (eligible.getOrDefault(id, false)) newIds.put(id, UUID.randomUUID().toString());
        }
        JsonArray copies = new JsonArray();
        for (JsonElement element : groups) {
            JsonObject source = element.getAsJsonObject();
            String sourceId = source.get("groupId").getAsString();
            if (!newIds.containsKey(sourceId)) continue;
            JsonArray mapped = new JsonArray();
            for (JsonElement member : source.getAsJsonArray("stepIds")) {
                mapped.add(mapping.get(member.getAsString()).getAsString());
            }
            JsonObject copy = new JsonObject();
            copy.addProperty("groupId", newIds.get(sourceId));
            copy.add("name", source.get("name").deepCopy());
            copy.add("stepIds", mapped);
            copy.addProperty("collapsed", source.has("collapsed") && source.get("collapsed").getAsBoolean());
            if (source.has("parentGroupId") && newIds.containsKey(source.get("parentGroupId").getAsString())) {
                copy.addProperty("parentGroupId", newIds.get(source.get("parentGroupId").getAsString()));
            }
            copies.add(copy);
        }
        groups.addAll(copies);
    }

    private static boolean isStepGroupDuplicable(String groupId, Map<String, JsonObject> groups,
                                                  JsonObject stepMapping, Map<String, Boolean> memo,
                                                  Set<String> visiting) {
        Boolean cached = memo.get(groupId);
        if (cached != null) return cached;
        if (!visiting.add(groupId)) return false;
        JsonObject group = groups.get(groupId);
        if (group == null) return false;
        boolean allStepsCopied = true;
        for (JsonElement stepId : group.getAsJsonArray("stepIds")) {
            if (!stepMapping.has(stepId.getAsString())) {
                allStepsCopied = false;
                break;
            }
        }
        boolean hasCopiedChild = false;
        for (JsonObject child : groups.values()) {
            if (child.has("parentGroupId") &&
                child.get("parentGroupId").getAsString().equals(groupId) &&
                isStepGroupDuplicable(child.get("groupId").getAsString(), groups, stepMapping, memo, visiting)) {
                hasCopiedChild = true;
            }
        }
        visiting.remove(groupId);
        boolean result = allStepsCopied && (group.getAsJsonArray("stepIds").size() > 0 || hasCopiedChild);
        memo.put(groupId, result);
        return result;
    }

    private static void reconcileFolder(JsonObject folder, Set<String> validSteps, Set<String> seen) {
        JsonArray children = folder.getAsJsonArray("children");
        for (int i = children.size() - 1; i >= 0; i--) {
            JsonObject child = children.get(i).getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) {
                reconcileFolder(child, validSteps, seen);
            } else {
                String id = child.get("stepId").getAsString();
                if (!validSteps.contains(id) || !seen.add(id)) children.remove(i);
            }
        }
    }

    private static JsonObject findFolder(JsonObject folder, String id) {
        if (folder.get("id").getAsString().equals(id)) return folder;
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) {
                JsonObject found = findFolder(child, id);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static ParentNode findParent(JsonObject folder, String nodeId) {
        JsonArray children = folder.getAsJsonArray("children");
        for (int i = 0; i < children.size(); i++) {
            JsonObject child = children.get(i).getAsJsonObject();
            String id = child.get("type").getAsString().equals("folder")
                ? child.get("id").getAsString() : child.get("stepId").getAsString();
            if (id.equals(nodeId)) return new ParentNode(folder, children, i);
            if (child.get("type").getAsString().equals("folder")) {
                ParentNode found = findParent(child, nodeId);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean containsFolder(JsonObject folder, String id) {
        if (folder.get("id").getAsString().equals(id)) return true;
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder") && containsFolder(child, id)) return true;
        }
        return false;
    }

    private static void removeSteps(JsonObject folder, Set<String> ids) {
        JsonArray children = folder.getAsJsonArray("children");
        for (int i = children.size() - 1; i >= 0; i--) {
            JsonObject child = children.get(i).getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) removeSteps(child, ids);
            else if (ids.contains(child.get("stepId").getAsString())) children.remove(i);
        }
    }

    private static void collectStepIds(JsonObject folder, List<String> result) {
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) collectStepIds(child, result);
            else result.add(child.get("stepId").getAsString());
        }
    }

    private static JsonObject exportFolder(JsonObject source, GuideDraft draft, List<String> draftIds,
                                           JsonObject placeRefs) {
    JsonObject result = templateFolder(source.get("name").getAsString());
    JsonArray sourceChildren = source.getAsJsonArray("children");
    for (JsonElement element : sourceChildren) {
        JsonObject child = element.getAsJsonObject();
        if (child.get("type").getAsString().equals("folder")) {
            result.getAsJsonArray("children").add(exportFolder(child, draft, draftIds, placeRefs));
        } else {
            String stepId = child.get("stepId").getAsString();
            int index = draftIds.indexOf(stepId);
            if (index >= 0) {
                JsonObject node = templateStep(draft.step(index));
                if (placeRefs.has(stepId)) node.add("placeRefs", placeRefs.get(stepId).deepCopy());
                result.getAsJsonArray("children").add(node);
                }
            }
        }
    return result;
    }

    private static JsonObject templateFolder(String name) {
    JsonObject folder = new JsonObject();
    folder.addProperty("type", "folder");
    folder.addProperty("name", name);
    folder.add("children", new JsonArray());
    return folder;
    }

    private static JsonObject templateStep(JsonObject step) {
    JsonObject node = new JsonObject();
    node.addProperty("type", "step");
    node.add("step", step.deepCopy());
    return node;
    }

    public static void validateTemplate(JsonObject folder) {
    if (!folder.has("type") || !folder.get("type").isJsonPrimitive() ||
        !folder.get("type").getAsString().equals("folder") ||
        !folder.has("name") || !folder.get("name").isJsonPrimitive() ||
        !folder.getAsJsonPrimitive("name").isString() ||
        !folder.has("children") || !folder.get("children").isJsonArray()) {
        throw new IllegalArgumentException("Library folder template is malformed.");
    }
    for (JsonElement element : folder.getAsJsonArray("children")) {
        if (!element.isJsonObject()) throw new IllegalArgumentException("Library folder entries must be objects.");
        JsonObject child = element.getAsJsonObject();
        if (child.has("type") && child.get("type").isJsonPrimitive() &&
            child.get("type").getAsString().equals("folder")) {
            validateTemplate(child);
        } else if (!child.has("type") || !child.get("type").isJsonPrimitive() ||
            !child.get("type").getAsString().equals("step") || !child.has("step") ||
            !child.get("step").isJsonObject()) {
            throw new IllegalArgumentException("Library entries must be folders or guide steps.");
        } else if (child.has("placeRefs")) {
            validateLibraryPlaceReferences(child.get("placeRefs"));
            }
        }
    }

    private static void validateLibraryPlaceReferences(JsonElement element) {
    if (!element.isJsonArray()) throw new IllegalArgumentException("Library place references must be an array.");
    for (JsonElement ref : element.getAsJsonArray()) {
        if (!ref.isJsonObject()) throw new IllegalArgumentException("A library place reference is malformed.");
        JsonObject reference = ref.getAsJsonObject();
        if (!reference.has("placeId") || !reference.get("placeId").isJsonPrimitive() ||
            !reference.getAsJsonPrimitive("placeId").isString() ||
            !reference.has("navigation") || !reference.get("navigation").isJsonPrimitive() ||
            !reference.getAsJsonPrimitive("navigation").isBoolean() ||
            !reference.has("waypointIndex") || !reference.get("waypointIndex").isJsonPrimitive() ||
            !reference.getAsJsonPrimitive("waypointIndex").isNumber() ||
            reference.get("waypointIndex").getAsInt() < -1 ||
            (reference.has("entityIndex") && (!reference.get("entityIndex").isJsonPrimitive() ||
                !reference.getAsJsonPrimitive("entityIndex").isNumber() ||
                reference.get("entityIndex").getAsInt() < -1))) {
            throw new IllegalArgumentException("A library place reference is malformed.");
            }
        }
    }

    private static void collectTemplateSteps(JsonObject folder, List<JsonObject> steps) {
    for (JsonElement element : folder.getAsJsonArray("children")) {
        JsonObject child = element.getAsJsonObject();
        if (child.get("type").getAsString().equals("folder")) collectTemplateSteps(child, steps);
        else steps.add(child.getAsJsonObject("step"));
        }
    }

    private static JsonObject materializeTemplate(JsonObject source, List<String> stepIds, int[] cursor,
                                              JsonObject placeRefs) {
    JsonObject folder = folder(UUID.randomUUID().toString(), source.get("name").getAsString());
    for (JsonElement element : source.getAsJsonArray("children")) {
        JsonObject child = element.getAsJsonObject();
        if (child.get("type").getAsString().equals("folder")) {
            folder.getAsJsonArray("children").add(materializeTemplate(child, stepIds, cursor, placeRefs));
        } else {
            String id = stepIds.get(cursor[0]++);
            folder.getAsJsonArray("children").add(stepNode(id));
            if (child.has("placeRefs")) placeRefs.add(id, child.get("placeRefs").deepCopy());
            }
        }
    return folder;
    }

    private static JsonObject cloneFolder(JsonObject source, JsonObject stepMapping, boolean root) {
        JsonObject clone = folder(root ? "root" : UUID.randomUUID().toString(), source.get("name").getAsString());
        if (source.has("expanded")) clone.add("expanded", source.get("expanded").deepCopy());
        for (JsonElement element : source.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) {
                clone.getAsJsonArray("children").add(cloneFolder(child, stepMapping, false));
            } else {
                String replacement = stepMapping.has(child.get("stepId").getAsString())
                    ? stepMapping.get(child.get("stepId").getAsString()).getAsString()
                    : child.get("stepId").getAsString();
                clone.getAsJsonArray("children").add(stepNode(replacement));
            }
        }
        return clone;
    }

    private static void replaceStepReferences(JsonObject folder, JsonObject mapping) {
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) replaceStepReferences(child, mapping);
            else if (mapping.has(child.get("stepId").getAsString())) {
                child.addProperty("stepId", mapping.get(child.get("stepId").getAsString()).getAsString());
            }
        }
    }

    private static void replaceFolderIds(JsonObject folder, boolean root) {
        if (!root) folder.addProperty("id", UUID.randomUUID().toString());
        for (JsonElement element : folder.getAsJsonArray("children")) {
            JsonObject child = element.getAsJsonObject();
            if (child.get("type").getAsString().equals("folder")) replaceFolderIds(child, false);
        }
    }

    private static JsonObject folder(String id, String name) {
        JsonObject folder = new JsonObject();
        folder.addProperty("type", "folder");
        folder.addProperty("id", id);
        folder.addProperty("name", name);
        folder.addProperty("expanded", true);
        folder.add("children", new JsonArray());
        return folder;
    }

    private static JsonObject stepNode(String id) {
        JsonObject step = new JsonObject();
        step.addProperty("type", "step");
        step.addProperty("stepId", id);
        return step;
    }

    private static void insertChild(JsonObject parent, int index, JsonElement inserted) {
        JsonArray old = parent.getAsJsonArray("children");
        int insertionIndex = Math.max(0, Math.min(index, old.size()));
        JsonArray updated = new JsonArray();
        for (int i = 0; i <= old.size(); i++) {
            if (i == insertionIndex) updated.add(inserted);
            if (i < old.size()) updated.add(old.get(i));
        }
        parent.add("children", updated);
    }

    private static List<String> stringList(JsonArray array) {
        List<String> result = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Project step identities must be strings.");
            }
            result.add(element.getAsString());
        }
        if (result.stream().anyMatch(String::isBlank) || result.stream().distinct().count() != result.size()) {
            throw new IllegalArgumentException("Project step identities must be unique non-empty strings.");
        }
        return result;
    }

    private static JsonArray stringArray(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    private static Path resolve(String fileName) {
        return resolve(DIRECTORY, fileName);
    }

    private static Path resolve(Path projectDirectory, String fileName) {
        String base = fileName.endsWith(".json") ? fileName.substring(0, fileName.length() - 5) : fileName;
        if (!SAFE_NAME.matcher(base.toLowerCase(java.util.Locale.ROOT)).matches()) {
            throw new IllegalArgumentException("Invalid guide project filename.");
        }
        Path directory = projectDirectory.toAbsolutePath().normalize();
        Path result = directory.resolve(base.toLowerCase(java.util.Locale.ROOT) + ".project.json").normalize();
        if (!result.getParent().equals(directory)) throw new IllegalArgumentException("Project path is outside the project folder.");
        return result;
    }

    public record Row(String id, String type, String name, int depth, String parentId, boolean expanded, boolean root) {}
    private record GroupTreeChild(String id, boolean group, int order) {}
    private record FolderTreeChild(String id, String type, int order) {}
    private record ParentNode(JsonObject parent, JsonArray children, int index) {}
}
