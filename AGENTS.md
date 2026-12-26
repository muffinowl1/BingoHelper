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
