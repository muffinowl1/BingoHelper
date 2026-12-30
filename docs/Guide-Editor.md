# In-game guide editor

Open the editor with `/bhedit`. Drafts are stored separately from the active guide in
`config/bingohelper/guides/drafts/`; creating, editing, or saving a draft does not change guide
progress. Use **Apply Guide** to replace the active guide. The confirmation explains that applying
resets active progress and navigation.
Press Escape or close the editor to save the open draft and its project metadata before exiting.
Use **Export diagnostics** from the guide menu, `/bhdiagnostics`, or the config menu's **Export Diagnostics**
button to copy a support report and save it under `config/bingohelper/diagnostics/`. The report includes
mod/environment details, relevant latest-log lines, and recent crash reports.
**Edit current guide** reopens the latest saved draft linked to the active guide, preserving its
folders, Groups, titles, and notes. If the active guide changed since that draft was saved, choose
whether to open the saved draft or start a fresh copy. **Start fresh copy** is a separate action and
creates a new draft without replacing an existing one; applying remains explicit and resets
progress/navigation as confirmed.

Minecraft 26.3 and Java 25 are required. Install Hypixel Mod API 1.0.3 or newer; it is a required
separate Fabric mod dependency.

Create a guide, add steps from the step-type browser, and edit common step properties directly in
the detail pane. Select neighboring step rows and choose **New folder** to put them in a folder at
their first step's tree position; with no selection, the editor asks you to select steps first.
The editor supports the runtime step types:
`message`, `cake`, `sell`, `buy`, `has`, `area`, `subArea`, `enchant`, `reforge`, `guiItem`,
`clickSlot`, `skill`, `collection`, `store`, `retrieve`, `experience`, `upgradeMinion`, `mobTypes`,
and `supercraft`. Steps can be inserted after the selected step, edited, duplicated, deleted, and
reordered. Existing unrecognized JSON properties are retained when a draft is opened and saved.
The main editor has a responsive top bar whose buttons wrap to another row when needed, plus
independently scrolling step-list and detail panes.
The step list shows playback order, one-line titles, step types, problem markers, prerequisite
count badges, nested folders, editor Groups, and Do Together boundaries. Click a **PRE N** badge to
preview the prerequisite steps and open their editor; prerequisite entries stay in the preview panel
and never become playback rows. Drag a step onto another step to reorder it, or onto a folder to
organize it; dragging a folder onto a tree item repositions that folder. The detail pane shows the
type, prerequisites, title, type-specific item controls, optional message match, note, walk-to
target, and an in-game instruction preview. Fields not shown there remain available through **More
step fields**.
Imported instructions stay unchanged until the title or note is edited. The short title is initialized
from the first line of the imported instruction; list titles omit color codes and line breaks.
Generated instructions use the global title/item/count/skill colors (`&5`, `&9`, `&b`, and `&6&l`)
and preserve the order of item requirements. Change the global palette from **Menu → Global theme
colors**. Draft autosave does not apply the guide; use **Apply to active guide** separately.
The Note field accepts multiple lines; use **Shift+Enter** to add a line. **Saved** opens the
searchable shared note list, and **Save this note** stores the current text under a short name in
`config/bingohelper/guides/editor/saved-notes.json`. Inserting a note copies its text into the step;
renaming or deleting the saved entry does not change steps that already contain a copy. Notes and
Minecraft color codes are exported once as part of the instruction, not as extra guide fields.
To replace the active guide and begin at the selected step, use **Start from here** and confirm.
Starting inside a Do Together set begins at its first step. The current guide and step are saved;
use **Restore previous guide** from Menu to return to them. **Preview from selected step** remains
a separate, non-starting preview.
Open **Folders** from Quick Actions or press `Ctrl+Shift+F` to build
unlimited nested, collapsible folders. Create, rename, remove, duplicate, and reorder folders; move
selected steps into a destination folder. Removing a folder keeps its contents by moving them to its
parent. Duplicating a folder also creates independent copies of its steps. Folder structure and
stable step identities are stored in a versioned sidecar under
`config/bingohelper/guides/projects/`; exported guide JSON remains the ordinary runtime format.
Folder metadata is staged with the draft and persisted by **Save**. Dragging steps between rows or
using Alt+Up/Down also updates the guide's runtime step order. In the folder view, use
`Ctrl+Shift+N` to create a folder, `Ctrl+D` to duplicate it, `Delete` to remove it, and Left/Right
to collapse/expand the selected folder.
Use **Add step** or `Ctrl+K` to open the step chooser. Use **Undo**/**Redo** or `Ctrl+Z`, `Ctrl+Y`
(`Ctrl+Shift+Z`), `Ctrl+S`, `Ctrl+D`, and `Delete`;
`Alt+Up/Down` moves selected steps. `Ctrl+Shift+F` opens folders, `Ctrl+K` opens the Add Step chooser, `Ctrl+Shift+I` opens Quick Actions
management, and `Ctrl+Enter` inserts the selected action.
The bounded edit history is local to the open draft and includes folder/project metadata changes.
Use `Ctrl+F` to focus the guide-step search field and search across saved data, including item IDs,
commands, and advanced fields.
Click a step to select it, `Shift+click` to select a range, and `Ctrl+click` to add or remove a
step. Selected rows are highlighted and the tree reports the selection count. Duplicate, delete,
reorder, and copy/paste operate on the selected steps.

**Quick Actions:** Use **Insert action** in the editor toolbar or press `Ctrl+Shift+I` to open the
saved-action picker. Actions that need placeholder values open Quick Actions management; select the
action and click **Add to Guide** after reviewing it. Use **Quick Actions** from the guide
menu to create, edit, duplicate, delete, import, and export reusable ordered sequences. Each action
contains ordinary BingoHelper step objects and is stored separately under
`config/bingohelper/guides/quick-actions/`; it does not add properties to guide JSON. The selected
action is labeled and highlighted. Insertion copies every action step, preserving the existing guide
and allowing the inserted copy to be edited independently. Text
fields support `${name}` placeholders; insertion prompts for each unique value. To save selected steps,
right-click a selected row or click **Save as quick action**, enter a name, and save in the editor. This
creates a separate action file and never replaces an existing action. Use the step editor to configure
action steps, including command and `navTo` fields where supported.

For item-count steps, click the displayed quantity to enter a large count directly; commas are optional.
For Enchant and Reforge steps, use **Add value** beside an item to search the NEU enchant or reforge
lookup, or enter a custom value. A blank enchant search starts with suggested levels based on the
provided Bingo guide's existing enchant examples; compatible entries only are shown, and searching
still reveals the full compatible catalog. For item IDs with an existing reforge example, that guide
pick appears first, followed by the other compatible reforges. Enchant results include each listed
level and only show enchantments supported for the selected item's NEU type. Reforge results are
filtered by the item's inferred type and rarity when NEU provides that data. The lookup is cached
under `config/bingohelper/guides/` and refreshed every 30 days; it loads in the background. When
adding a new item, the editor asks for its first value before saving it, so it cannot leave a
schema-invalid empty requirement behind. If **Start from here** finds a schema error at a specific
step, the editor selects that step so it can be repaired.

**Library:** Open **Library** from Quick Actions to save selected steps, edit item metadata, duplicate,
delete, search, export, import, and insert reusable templates. From **Folders**, use **Save Folder to
Library** to capture an entire nested folder tree, including its step data. Insertion creates new step
identities and independent editable copies; folder organization remains editor-only in the project sidecar.
Library metadata and templates are stored under `config/bingohelper/guides/library/`.

**Places:** Open **Places** from the guide menu or the editor's place picker. The catalog supports
manual places and cached imports from SkyHanni-REPO island graphs and `HoppityEggLocations.json`,
NEU-REPO `constants/abiphone.json`, and local NEU `items/*_NPC.json` records.
In the large step editor, **Waypoints** appears beside the navigation field and shows how many
waypoint entries are saved on the selected step. It opens the waypoint list editor for that step.
**Update Data** downloads current source records and reads local NPC records; later editor use can
search cached entries offline and filter them by island.
SkyHanni named nodes use their `Position`, `Name`, and `Tags` fields; NEU contacts without coordinates
remain searchable but cannot create waypoints. Imported entries are source-labelled and read-only;
editing one saves a new manual copy, so imported updates do not overwrite custom coordinates. Applying
a place resolves its navigation target and/or coordinates into existing `navTo` and `waypoint` fields
and keeps a stable place-ID reference in the editor project sidecar. Updating a referenced manual or
imported place refreshes those resolved fields without adding editor-only data to guide JSON.
Manual places can capture a targeted entity's runtime type and exact position; for player entities,
the editor also captures the runtime's skin texture property. Applying those fields creates the
existing `outlineEntities` predicate rather than a name-only NPC check.
The catalog is stored in `config/bingohelper/guides/places.json` and does not affect BingoHelper's
runtime item, NPC, or entity detection.

**Groups and Do Together are separate features.** Editor-only Groups organize a consecutive range of
neighboring steps and other Groups by stable identity in the project sidecar. A Group appears inline
at its first step's playback position; its steps and nested Groups stay ordered by playback as well.
Group rows can be collapsed; Ctrl-click multiple adjacent Group rows and choose **Nest** to create a
parent Group. Selecting neighboring steps already inside the same Group and choosing **Group**
creates a subgroup. Removing a parent promotes its children rather than deleting them. Groups do not
reorder steps, add guide JSON fields, or affect step completion or playback. Do Together is a distinct
runtime-timing operation; it is not a structural Group and does not automatically include adjacent
steps.

**Do Together:** Select a contiguous range and use **Do Together** (or `Ctrl+G`). This assigns the
runtime-supported `async.effectiveAt` to the final selected step's current guide index, so those
steps can become active together. They become due at that boundary; the runtime's blocking-step
model keeps the guide from advancing while any due group member remains incomplete. The editor marks
that boundary **DUE HERE**. Do Together membership and its due-here step are stored by stable step
identity in the editor project sidecar, so inserting, moving, or deleting steps recalculates the
exported boundary. If moving a member splits a set, remaining consecutive sets are kept and
single-step fragments are removed. Use **Ungroup** (or toggle **Do Together** again) to remove a set
while retaining other async requirements. Older sidecars using `asyncGroups` are migrated on load.

**World waypoints:** Select a step and open **Waypoints**. **Capture Current Location** adds the
player's current position. Use the capture-mode button and **Capture Target** for an integer block
position, exact block raycast hit, or targeted entity position. **Capture in world** closes the
editor temporarily; travel or aim, then press the configurable **Guide Editor Capture** key to add a
waypoint and return to the editor. Names, coordinates, radius, and beam visibility can be edited.
The existing waypoint format has no dimension field, so captures use the active client world and
display its dimension while capturing without adding a non-runtime JSON property.

**Small in-world step editor:** F9 capture and Add/Edit/Insert live routes open the compact step
editor. It has a step title, captured-information list, a 4-column objective grid, item search,
quantity/value fields, editable objective/result rows, prerequisites, command, and navigate-to fields.
Enchant and Reforge objectives show their enchantment/level or reforge-name input directly below the
item search, above the item results.
Click an objective/result row to edit it or remove it. New objectives in a step must use the same type;
for example, multiple **BUY** items are saved together in the step's existing `items` map with their
individual quantities, not as prerequisite steps. Use the prerequisite editor when prerequisite steps
are intended. Choosing a step type in the main Add Step browser preselects that objective in the small
editor. `STORE` and `RETRIEVE` use the existing runtime item arrays, and captured targets can be edited
by entity type and position. **Highlight mob type** is an optional step-level setting independent of
the objective; search and select a mob type to make matching entities glow while that step is active.
The searchable suggestions use entity names and IDs, and the runtime receives the entity's display
name for matching. Existing entity outlines are preserved when editing objectives. Save closes the
small editor and returns to the big editor.

**F9 capture preview:** The capture preview is a responsive card using one, two, or three columns
according to window width. Captured labels and details wrap without changing the big-editor layout.

**Enchant/reforge requirements:** Their step editor includes **Item requirements…**. Search the
player's current inventory or cached NEU item index by item name or exact ID; select results (which
store the exact SkyBlock ID), or enter an ID manually. The item browser scans the local
`config/notenoughupdates/repo/items/` data recursively in the background and caches names offline
under the BingoHelper guides configuration. If that local repository is missing, the editor downloads
the NEU repository archive from GitHub in the background and caches its item records. Vanilla items
are included; NPC/monster records are excluded. Legacy IDs with a trailing `-number` are normalized
to the NEU `:number` variant form, including IDs already in the saved catalog. **Choose from NEU Lore**
offers cached lore phrases, including enchantment levels, while leaving the runtime's lore-matching
rules unchanged. Enchant names and level limits combine NEU's `constants/enchants.json` with
SkyHanni's `constants/Enchants.json`; reforge types and rarity limits come from NEU's
`constants/reforges.json`. Custom values remain available. The saved shape remains the runtime's
`items: { "SKYBLOCK_ITEM_ID": ["requirement"] }`; item display names are never used as identifiers.
Use **Save Set** and **Apply Set** to reuse complete item-ID requirement maps across steps. Sets are
stored separately under `config/bingohelper/guides/item-sets/`; applying merges the set by exact ID,
replacing matching IDs while keeping unrelated requirements. Delete saved sets from the apply screen.

For buy, has, sell, store, and retrieve steps, **+ Add item** opens a live search over the same NEU
item catalog. Type any part of an item name or ID; results prioritize exact and name-prefix matches
and show display names with their IDs. The catalog loads in the background once for the editor, and
the step stores the selected ID rather than the displayed name.

**Preview:** The toolbar's **Preview** opens a read-only player-facing test view using BingoHelper's
guide parser and step formatting. Step navigation and reset only change the temporary preview index;
they never activate steps or alter the draft. **Full Guide** displays the complete parsed sequence,
and the selected-step view includes commands, navigation, waypoint, and highlighting configuration.

**Validation:** **Validate** and **Export** show blocking errors separately from advisory warnings.
The validation/export screen includes a **Diagnostics** button and clicking an **ERROR** row copies
the error text to the clipboard. Diagnostics are also copied and saved under
`config/bingohelper/diagnostics/`.
Schema failures and item IDs absent from an available local item catalog block export; use
**Confirm unknown IDs** only when the item catalog is out of date, or update the catalog. Confirmed
IDs are stored in the project sidecar by stable step identity. Warnings include unverified item IDs
when no catalog is available, enchant/reforge values that cannot be catalog-checked, item-count and
`%n%` line mismatches, remaining `TODO` text, navigation targets absent from the cached place
catalog, imported-place coordinate differences, suspicious coordinates, and exact duplicate steps.
Informational notes report unused custom places and the age of cached external place data when
available. Warnings and information do not block copying a guide that passes blocking checks.

**GUI recording:** Choose **Record GUI**, open a menu, hover a slot, and press the configurable
capture key. Recording reads the live menu title, the runtime container slot index, item ID/name/lore,
and player-inventory membership. It uses a dedicated key rather than clicks, so it never submits a
recording click to the server. You can capture more slots from the same menu. GUI Item and GUI Click
steps use the existing `guiItem` and `clickSlot` runtime types. The runtime has no distinct GUI-open
step; the editor represents a title-only GUI Open as a `guiItem` step with no slot or item filters,
which matches the existing title-and-container-slot listener behavior.

The step detail pane exposes **Add prerequisites…** (or the current prerequisite count) directly.
For Message steps, edit the required **Message match** in the detail pane; it matches the beginning
of the trimmed, unformatted chat message and remains case-sensitive. Use **Advanced** for async
effective indices and requirements, bingo ranks, entity outlines, and highlighted-slot predicates.
`effectiveIn` is relative to the step;
`effectiveAt` is an absolute guide index. If a guide contains both, the runtime gives `effectiveIn`
precedence; the editor preserves both. Async requirements are combined and include entity, Dwarven
event, SkyBlock level, and wait time.

**Save** persists a local draft, including incomplete work. Incomplete drafts are clearly reported
and cannot be exported or applied. **Export** copies a valid guide to the clipboard. **Import Guide
from Clipboard** opens clipboard content as a separate draft. Applying a guide always uses strict
schema validation, regardless of the optional runtime `validateGuides` setting.
