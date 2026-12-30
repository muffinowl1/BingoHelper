package io.github.lilfroggy.bingohelper.guide.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.lilfroggy.bingohelper.Client;
import io.github.lilfroggy.bingohelper.config.Config;
import io.github.lilfroggy.bingohelper.events.Events;
import io.github.lilfroggy.bingohelper.events.interfaces.ClickSlotEvent;
import io.github.lilfroggy.bingohelper.events.interfaces.ClientTickEndEvent;
import io.github.lilfroggy.bingohelper.events.interfaces.CloseScreenEvent;
import io.github.lilfroggy.bingohelper.events.interfaces.MessageEvent;
import io.github.lilfroggy.bingohelper.events.interfaces.WorldChangeEvent;
import io.github.lilfroggy.bingohelper.guide.Guide;
import io.github.lilfroggy.bingohelper.util.ChatLib;
import io.github.lilfroggy.bingohelper.util.KeyBindings;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class GuideCaptureService {
    public enum Type {
        CHAT,
        GUI,
        SLOT_CLICK,
        LOCATION,
        TARGET
    }

    public record EventRecord(Type type, Instant timestamp, String detail) {}

    public record ComponentSuggestion(Type type, String label, List<String> details, boolean selected,
                                      String eventDetail) {}

    public static void toggleChatSelection(List<Boolean> selected,
                                           List<ComponentSuggestion> suggestions,
                                           int index) {
        if (index < 0 || index >= suggestions.size() || index >= selected.size()) return;
        boolean wasSelected = selected.get(index);
        for (int i = 0; i < suggestions.size() && i < selected.size(); i++) {
            if (suggestions.get(i).type() == Type.CHAT) {
                selected.set(i, !wasSelected && i == index);
            }
        }
    }

    private static final int MAX_HISTORY = 120;
    private static final ArrayDeque<EventRecord> history = new ArrayDeque<>();
    private static boolean recording;
    private static long screenHandledCaptureAtMs;

    private GuideCaptureService() {}

    private static final MessageEvent MESSAGE = new MessageEvent() {
        @Override
        public void onMessage(String formattedMsg, String unformattedMsg, CallbackInfo ci) {
            if (recording && Config.guideWorldCapture) {
                add(Type.CHAT, unformattedMsg == null ? "" : unformattedMsg.trim());
            }
        }
    };

    private static final ClickSlotEvent SLOT = new ClickSlotEvent() {
        @Override
        public void onClickSlot(Slot slot, int slotId, int button, ContainerInput actionType, CallbackInfo ci) {
            if (!recording || !Config.guideWorldCapture) return;
            Screen current = Client.MINECRAFT.gui.screen();
            String title = current == null ? "" : current.getTitle().getString();
            add(Type.SLOT_CLICK, title + " | slot " + slotId + " | button " + button);
        }
    };

    private static final CloseScreenEvent CLOSE = new CloseScreenEvent() {
        @Override
        public void onScreenClose(Screen screen) {
            if (recording && Config.guideWorldCapture) add(Type.GUI, "Closed menu: " + screen.getTitle().getString());
        }
    };

    private static final WorldChangeEvent WORLD = new WorldChangeEvent() {
        @Override
        public void onWorldChange(Minecraft client, ClientLevel world) {
            clear();
        }
    };

    private static final ClientTickEndEvent TICK = new ClientTickEndEvent() {
        @Override
        public void onClientTickEnd(int tick) {
            if (!recording || !Config.guideWorldCapture) return;
            if (tick % 20 != 0) return;
            var player = Client.MINECRAFT.player;
            if (player != null) {
                add(Type.LOCATION, "Position " + (int) player.getX() + " " + (int) player.getY() + " " + (int) player.getZ());
            }
        }
    };

    public static void init() {
        Events.MESSAGE.register(MESSAGE);
        Events.CLICK_SLOT.register(SLOT);
        Events.CLOSE_SCREEN.register(CLOSE);
        Events.CHANGE_WORLD.register(WORLD);
        Events.CLIENT_TICK_END.register(TICK);
    }

    public static void onTick(int tick) {
        if (KeyBindings.WORLD_RECORD_TOGGLE != null && KeyBindings.WORLD_RECORD_TOGGLE.consumeClick()) {
            toggle();
        }
        if (KeyBindings.WORLD_CAPTURE_STEP != null &&
            System.currentTimeMillis() - screenHandledCaptureAtMs > 500 &&
            KeyBindings.WORLD_CAPTURE_STEP.consumeClick()) {
            openCapturePreview();
        }
        if (KeyBindings.LIVE_EDIT_CURRENT != null && KeyBindings.LIVE_EDIT_CURRENT.consumeClick()) {
            openLiveEditor();
        }
        if (KeyBindings.LIVE_INSERT_AFTER != null && KeyBindings.LIVE_INSERT_AFTER.consumeClick()) {
            openLiveInsert();
        }
        if (KeyBindings.OPEN_BIG_EDITOR != null && KeyBindings.OPEN_BIG_EDITOR.consumeClick()) {
            Client.MINECRAFT.setScreenAndShow(new GuideEditorScreen());
        }
    }

    public static boolean handleScreenCaptureKey() {
        if (Client.MINECRAFT.gui.screen() instanceof GuideCapturePreviewScreen) return false;
        screenHandledCaptureAtMs = System.currentTimeMillis();
        openCapturePreview();
        return true;
    }

    public static boolean isRecording() {
        return recording;
    }

    public static void toggle() {
        if (!Config.guideWorldCapture) {
            Config.guideWorldCapture = true;
            Config.save();
            ChatLib.chat("§aEnabled Guide World Capture.");
        }
        recording = !recording;
        if (recording) {
            clear();
            ChatLib.chat("§aWorld guide recording started.");
        } else {
            ChatLib.chat("§eWorld guide recording stopped.");
        }
    }

    public static void clear() {
        history.clear();
    }

    public static List<EventRecord> history() {
        return List.copyOf(history);
    }

    public static List<String> recentNpcDialogue(List<EventRecord> events, int limit) {
        java.util.LinkedHashMap<String, String> grouped = new java.util.LinkedHashMap<>();
        events.stream()
            .filter(event -> event.type() == Type.CHAT)
            .sorted(java.util.Comparator.comparing(EventRecord::timestamp).reversed())
            .forEach(event -> {
                String detail = event.detail() == null ? "" : event.detail().trim();
                if (detail.regionMatches(true, 0, "[NPC]", 0, "[NPC]".length())) {
                    grouped.putIfAbsent(detail.toLowerCase(Locale.ROOT), detail);
                }
            });
        return grouped.values().stream().limit(Math.max(0, limit)).toList();
    }

    public static List<String> recentChatDialogue(List<EventRecord> events, int limit) {
        java.util.LinkedHashMap<String, String> recent = new java.util.LinkedHashMap<>();
        events.stream()
            .filter(event -> event.type() == Type.CHAT)
            .sorted(java.util.Comparator.comparing(EventRecord::timestamp).reversed())
            .forEach(event -> {
                String detail = event.detail() == null ? "" : event.detail().trim();
                if (!detail.isBlank()) recent.putIfAbsent(detail, detail);
            });
        return recent.values().stream().limit(Math.max(0, limit)).toList();
    }

    public static void add(Type type, String detail) {
        if (!recording || !Config.guideWorldCapture) return;
        if (detail == null || detail.isBlank()) return;
        history.addLast(new EventRecord(type, Instant.now(), detail));
        while (history.size() > MAX_HISTORY) history.removeFirst();
    }

    public static List<ComponentSuggestion> suggestions() {
        return suggestions(GuideGuiRecorder.snapshot());
    }

    private static List<ComponentSuggestion> suggestions(GuideGuiCapture liveGui) {
        List<ComponentSuggestion> suggestions = new ArrayList<>();
        List<EventRecord> snapshot = history();

        List<String> npcDialogue = recentNpcDialogue(snapshot, 5);
        if (!npcDialogue.isEmpty()) {
            for (int i = 0; i < Math.min(5, npcDialogue.size()); i++) {
                String dialogue = npcDialogue.get(i);
                suggestions.add(new ComponentSuggestion(Type.CHAT, "[NPC] NPC message " + (i + 1),
                    List.of(dialogue), i == 0, dialogue));
            }
        } else {
            List<String> dialogue = recentChatDialogue(snapshot, 5);
            for (int i = 0; i < dialogue.size(); i++) {
                String message = dialogue.get(i);
                suggestions.add(new ComponentSuggestion(Type.CHAT, "Chat message " + (i + 1),
                    List.of(message), i == 0, message));
            }
        }

        List<EventRecord> gui = snapshot.stream()
            .filter(event -> event.type() == Type.GUI || event.type() == Type.SLOT_CLICK)
            .limit(8)
            .toList();
        if (!gui.isEmpty()) {
            suggestions.add(new ComponentSuggestion(Type.GUI, "GUI interaction",
                gui.stream().map(EventRecord::detail).toList(), true,
                String.join("\n", gui.stream().map(EventRecord::detail).toList())));
        }

        if (!liveGui.title().isBlank() || liveGui.slotIndex() != null) {
            List<String> details = new ArrayList<>();
            details.add("Menu: " + (liveGui.title().isBlank() ? "(not captured)" : liveGui.title()));
            if (liveGui.slotIndex() != null) details.add("Slot: " + liveGui.slotIndex());
            if (!liveGui.skyblockId().isBlank()) details.add("SkyBlock ID: " + liveGui.skyblockId());
            if (!liveGui.itemName().isBlank()) details.add("Item: " + liveGui.itemName());
            liveGui.lore().stream().filter(line -> !line.isBlank()).forEach(line -> details.add("Lore: " + line));
            suggestions.add(new ComponentSuggestion(Type.GUI, "Live menu capture",
                details, true, String.join("\n", details)));
        }

        List<String> location = snapshot.stream()
            .filter(event -> event.type() == Type.LOCATION)
            .sorted(java.util.Comparator.comparing(EventRecord::timestamp).reversed())
            .map(EventRecord::detail)
            .filter(detail -> detail != null && !detail.isBlank())
            .distinct()
            .limit(4)
            .toList();
        if (!location.isEmpty()) {
            suggestions.add(new ComponentSuggestion(Type.LOCATION, "Captured location",
                location, true, location.get(0)));
        }

        var crosshair = crosshairTarget();
        if (crosshair != null) {
            suggestions.add(new ComponentSuggestion(Type.TARGET, crosshair.label(),
                crosshair.details(), true, crosshair.detail()));
        }
        return suggestions;
    }

    private static CrosshairTarget crosshairTarget() {
        if (Client.MINECRAFT.hitResult == null) return null;
        if (Client.MINECRAFT.hitResult instanceof EntityHitResult entityHit &&
            entityHit.getEntity() != null) {
            var entity = entityHit.getEntity();
            String name = entity.getName().getString();
            String type = entity.getType().toShortString();
            if (type.startsWith("minecraft:")) type = type.substring("minecraft:".length());
            var position = entity.position();
            return new CrosshairTarget("Targeted entity",
                List.of("Name: " + name, "Type: " + type,
                    "Position: " + position.x + " " + position.y + " " + position.z),
                name + "|" + type + "|" + position.x + " " + position.y + " " + position.z);
        }
        if (Client.MINECRAFT.hitResult instanceof BlockHitResult blockHit) {
            var pos = blockHit.getBlockPos();
            String block = Client.MINECRAFT.level == null ? "" :
                Client.MINECRAFT.level.getBlockState(pos).getBlock().getName().getString();
            return new CrosshairTarget("Targeted block",
                List.of("Block: " + block,
                    "Position: " + pos.getX() + " " + pos.getY() + " " + pos.getZ()),
                block + "|" + pos.toShortString());
        }
        return null;
    }

    private record CrosshairTarget(String label, List<String> details, String detail) {}

    private static void openCapturePreview() {
        if (Client.MINECRAFT.gui.screen() instanceof GuideCapturePreviewScreen) return;
        Screen parent = Client.MINECRAFT.gui.screen();
        GuideGuiCapture liveGui = GuideGuiRecorder.snapshot();
        Client.MINECRAFT.setScreenAndShow(
            new GuideCapturePreviewScreen(suggestions(liveGui), liveGui, parent));
    }

    private static void openLiveEditor() {
        if (Guide.steps == null || !Guide.isValidIndex(Guide.index())) {
            ChatLib.chat("§eThe active guide has no current step.");
            return;
        }
        GuideEditorScreen editor = new GuideEditorScreen();
        int stepIndex = editor.openLiveStep(Guide.index());
        if (stepIndex >= 0) {
            Client.MINECRAFT.setScreenAndShow(
                new GuideInWorldStepEditorScreen(editor, editor.draftForEditor(), stepIndex));
        } else {
            Client.MINECRAFT.setScreenAndShow(editor);
        }
    }

    private static void openLiveInsert() {
        GuideEditorScreen editor = new GuideEditorScreen();
        int stepIndex = editor.insertLiveStepAfter(Guide.index());
        if (stepIndex >= 0) {
            Client.MINECRAFT.setScreenAndShow(
                new GuideInWorldStepEditorScreen(editor, editor.draftForEditor(), stepIndex));
        } else {
            Client.MINECRAFT.setScreenAndShow(editor);
        }
    }

    public static JsonObject guiStep(GuideGuiCapture capture, String title) {
        JsonObject step = new JsonObject();
        step.addProperty("type", capture.slotIndex() == null ? "guiItem" : "guiItem");
        step.addProperty("instruction", title.trim().isEmpty()
            ? "Open " + (capture.title().isBlank() ? "the menu" : capture.title())
            : title.trim());
        step.addProperty("guiName", capture.title());
        if (capture.slotIndex() != null) {
            step.addProperty("slotIndex", capture.slotIndex());
            if (!capture.skyblockId().isBlank()) step.addProperty("skyblockId", capture.skyblockId());
            if (!capture.itemName().isBlank() || !capture.lore().isEmpty()) {
                JsonArray has = new JsonArray();
                if (!capture.itemName().isBlank()) has.add(capture.itemName());
                capture.lore().stream().filter(line -> !line.isBlank()).forEach(has::add);
                step.add("has", has);
            }
            step.addProperty("playerInv", capture.playerInventory());
        }
        return step;
    }
}
