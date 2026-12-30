# BingoHelper guide editor handoff

## Current goal

Continue the guide editor redesign and bug-fix work in this checkout. Keep the existing
draft/project/catalog stores, guide export format, and runtime playback behavior. The user wants
the editor GUI to follow the mockup/build document rather than retaining the old screen layout.
See `docs/Guide-Editor.md` for current behavior and usage details.

## Important behavior boundaries

- **Editor Groups** are organizational folders only. They can collapse and nest; membership does
  not change step completion, order, or playback.
- **Do Together** is a separate timing feature. Only the selected consecutive steps belong to its
  set. Its linked row accents and “DUE HERE” marker must not hide rows or reorder steps.
- Keep guide step order as playback order. Group and folder rows are positioned at the first
  selected/member step; moving or creating them must not silently reorder guide JSON.
- Imported hand-written instructions remain unchanged until the user edits their title or note.
- Preserve prerequisites, message criteria, asynchronous requirements, stable step IDs, sidecar
  metadata, and the existing export schema. Do not change runtime guide playback.
- Preserve existing user work; inspect `git status` and relevant diffs before editing. Do not reset,
  revert unrelated changes, commit, or push unless explicitly requested.

## Sub-agent and swarm workflow

- For substantial or independent work, proactively swarm/sub-agent the investigation and
  implementation: run parallel specialized agents for code mapping, implementation, review, and
  verification where their contexts can remain separate.
- Assign each agent a bounded objective; do not duplicate the same trace or ask agents to re-check
  completed direct work. Integrate findings yourself and preserve unrelated dirty files.
- Use the main agent for cross-file coordination and final verification. Agent work must not bypass
  repository instructions, dirty-worktree boundaries, or build/testing requirements.

## Recent implementation and verification

The latest requested fixes were implemented in:

- `GuideEditorScreen`: New folder requires a selection, rejects non-neighboring step selections,
  moves selected steps into a folder, and anchors it at the first selected step. Do Together updates
  the tree in place instead of rebuilding the scroll container.
- `GuideProjectStore`: added selected-step folder creation and folder lookup helpers.
- `ItemCatalogStore` and `GuideItemRequirementScreen`: recursively import NEU item records off the
  render thread; include vanilla items; filter NPC/monster records; normalize cached `-number`
  variant IDs to `:number`; fetch and cache NEU item data from GitHub if the local NEU repository
  is absent.
- `GuideDraftModelTest`: tests folder placement and displayed row order, Do Together row visibility
  and order, empty/non-neighbor selections, and search results for `STICK`, `WHEAT`, `LOG:2`, and
  `ROGUE_SWORD`.
- `GuideInWorldStepEditorScreen` / `GuideInWorldStepEditorModel`: the small editor preselects the
  chosen runtime step type, saves edited titles, allows objective/result rows to be edited or
  removed, requires new objectives in a step to share one type, and keeps multiple BUY items and
  quantities together in the runtime item map rather than turning them into prerequisites. Captured
  targets can be edited by entity type and position; `STORE` and `RETRIEVE` use their runtime item
  arrays. The editor also exposes `command` and `navTo` fields.
- `GuideCapturePreviewScreen`: the F9 preview uses a responsive 1/2/3-column grid.
- `GuideDraftListScreen`: saved drafts use compact responsive boxes with wrapped names.
- Step replacement uses element-by-element Gson mutation instead of immutable `entrySet().addAll()`.

The focused `guideDraftModelTest`, full Gradle `build`, and `git diff --check` passed for that
implementation. The JAR was produced at
`build/libs/BingoHelper-0.11.0-mc26.3.jar`.

## Next action: in-game regression check

The code-level tests cannot prove the live Elementa row rendering and interaction behavior. Before
starting unrelated editor features, verify in Minecraft:

1. Select two or more neighboring steps, choose **New folder**, name it, and confirm those steps
   appear inside the folder at the first selected step's position without changing playback order.
2. With no steps selected, choose **New folder** and confirm the UI says “Select steps first” and
   does not create an empty folder.
3. Create a Do Together set in the middle of a long step list. Confirm every row stays visible and
   in order, the linked steps show the colored bar, and the final linked step says “DUE HERE”.
4. Repeat with steps inside a collapsed/nested editor Group if practical; Groups remain distinct
   from Do Together.
5. Open item requirements with the local NEU repository absent and verify background download/cache
   completes without freezing the client. Search `STICK`, `WHEAT`, `LOG:2`, and `ROGUE_SWORD`;
   confirm NPC/monster entries are not returned.

The prior attempt could not perform this interactive check because Computer Use was unavailable
while unattended. Ask the user to enable it with `/computer on` when an in-game check is needed.

## Build and Prism testing

This checkout targets Minecraft 26.3 and Java 25. On this computer, Java 25 is installed at
`C:\Program Files\Microsoft\jdk-25.0.5.103-hotspot`; the existing `JAVA_HOME` may point to a
nonexistent Java directory, so set it explicitly in the PowerShell session before running Gradle:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-25.0.5.103-hotspot'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat build
```

`build` runs `guideDraftModelTest` and produces the distributable mod JAR under
`build\libs\BingoHelper-<version>-mc26.3.jar` (do not install the `-sources.jar`). The Prism
instance for testing is `C:\Users\Mini\AppData\Roaming\PrismLauncher\instances\26.3`; copy the
built mod JAR into its `minecraft\mods` directory while Minecraft is closed. Relaunch the instance
with:

```powershell
& 'C:\Users\Mini\AppData\Local\Programs\PrismLauncher\prismlauncher.exe' --launch '26.3'
```

When a code change needs Minecraft verification, complete this install/relaunch cycle proactively;
do not stop after building the JAR or wait for the user to ask for a restart. If Minecraft is
running, close it gracefully before replacing the installed JAR, and preserve the previous JAR in
`BackupMods`. Then launch the Prism instance with the command above and confirm the instance's
`minecraft\logs\latest.log` lists BingoHelper. Do not force-terminate Minecraft or claim the UI was
interactively tested just because the mod loads; use Computer Use for in-game checks when enabled.

Add these cases to the in-game regression check when continuing the small editor work:

6. Open an objective/result row, edit it, and remove it; confirm the saved step reflects the edits.
7. Add two different BUY item IDs with different quantities. Confirm both stay in the top-level
   `items` map and no prerequisite is added; confirm a different objective type is rejected until
   the other objectives are removed.
8. Edit a captured target's entity type or position and confirm it persists after saving.
