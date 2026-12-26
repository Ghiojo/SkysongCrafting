# Development status

Continuation record for SkysongCrafting. Updated at the end of each milestone. Read this first
when resuming work; `docs/COMPOSITE_FORMAT.md` describes the composite template format.

## Goals and constraints (confirmed with the owner)

- Crafting plugin for the Skysong roleplay server, built on the owner's own SkysongItems (1.8.0)
  and SkysongStats (1.2) plugins. Paper 1.21.5 / Java 21 for now; Paper 1.21.11 after milestone 1.
- **Recipes validate** the grid (shaped, shapeless, marking, conditional). **Outputs produce**
  the result (basic, random, random_id, composite).
- **Composite is a general template engine**, not a feature for one item. New crafting behaviours
  are expressed as YAML instructions; Java changes only add step types or placeholders.
- Marked items are numbered by position among the marked items, not by grid slot.
- Rebuilding a saved item from SkysongItems data is acceptable (the server does not use
  durability or enchantments).
- Keep changes in SkysongCrafting; touch SkysongItems only for critical bugs.
- Workflow: feature branch per milestone, never push to `master`, PR only after owner approval,
  `type: message` commits (`feat:`, `fix:`, `docs:`, `refactor:`). Owner builds and tests in-game.
  Ask before adding dependencies or changing a YAML format. English for code and comments.

## Milestone 1 — composite engine (core verified in-game 2026-10-23; awaiting PR approval)

Branch: `feature/composite-engine` (based on `master` @ 2a3e93f).

### Done in this batch (not yet built or tested by the owner)
- `OutputException` + `OutputStep.execute` contract; the sticky `doesGoToNextStep` flag is gone.
- `CompositeOutput` runs the step list, wraps failures as `Step N (type): message`, refuses an
  empty result.
- `AbstractWorkbench.CraftItem`: collect marked copies → run output → generate all result stacks
  → consume → place. Failure before consumption leaves the grid untouched and messages the player.
- `RecipeInstance.collectMarkedItems` split from `ConsumeMaterials` (all 5 recipe classes).
  Shapeless marking now compares crafting ids (previously compared against a `MaterialCount`
  object and never marked anything).
- `CompositeOutputParser`: list-based format (`steps:`, `fetch_id`, `values`, `cmd_type`), per-step
  validation, whole output refused on any error.
- Steps rewritten: fetch (`.yml`/`.yaml`), tag (int/float/bool/string), property (idempotent),
  cmd (colours, placeholder `index`, placeholders for every type, insert-at-index), blend
  (`tag_id` + `sources`), save (guards for non-SkysongItems, heads/potions, missing CMD component).
- `PlaceholderParser`: single failure path, bounds checks, typed helpers, `cmd:*s` counts.
- Loader: recipe output files found with `.yml` or `.yaml`; unknown output type or missing/failed
  output file skips the recipe with a warning instead of crashing.
- Removed dead code: `AmountType`, `TypeCastingUtils`, `ReferenceType`, `OutputType.ID`,
  `TYPE_MAP`, `AMOUNT_TYPE_MAP`, `COMPOSITE_REFERENCE_PATTERN`.
- Duplicate sound playback in `CraftItem` removed (the first call could NPE on an unknown sound).

### Checks performed
- `javac` syntax pass over all sources in the assistant's environment (Paper API unavailable there).
- Owner built the branch and tested on the server (2026-10-23): a SHAPED_MARKING recipe with a
  composite template (fetch marked → cmd color add at placeholder index → cmd string add →
  tag add → save) produced the edited item with the expected data; a template with an unknown
  tag refused the craft with the step message and consumed nothing.
- Note while testing: items generated before the SkysongItems tag rename still carried the old
  `crafting_material` tag and were not recognised by any recipe — not a code issue.

### Known risks to verify in-game
- `SaveStep` sets an empty custom model data component so `SkysongItem(ItemStack)` does not store
  `null`; confirm Paper keeps an empty component (`hasCustomModelDataComponent()` true). If not,
  the one-line fix belongs in SkysongItems: `SkysongItem(ItemStack)` should create an empty
  `CustomModelData` instead of `null`.
- `ItemMeta.getItemName()` is used in one log line in `CraftItem`.

### Remaining in milestone 1
- Owner: add `libs/SkysongSpecialItems-1.8.0.jar` (clean clone does not compile without it).
- Owner: build (`gradlew build`), run tests, test each step type in-game, report.
- (done) Example files fixed (`inputs` in shapeless/smelting, names, sounds); `shaped_marking_recipe.yaml` added.
- (done) `marking_pattern` accepts 5x5 rows like `pattern`, or a flat list.
- (done) JUnit 5 added; tests for `CompositeOutputParser`, `MaterialCount`/`inputToMaterialCountList`,
  `readMarkingPattern`. Run with `gradlew test`; `gradlew build -x test` skips them.
  Item/step logic needs a server (or MockBukkit) and is not unit-tested.

## Milestone 2 — recipe side + corrections (verified in-game 2026-10-24; awaiting PR approval)

Branch: `feature/recipe-conditions-and-fixes` (off `master` @ eec7013). One commit per item.

### Done in this batch
- Workstation owner checks use `equals` (were `!=` on UUIDs); break-permission check before the
  DB delete; breaking removes only that world's reference.
- `workstations.yml` copied on first run (listed a non-existent folder; single-file skip rule fixed);
  `config.yml` key renamed to `crafting_key` (what the code reads).
- `plugin.yml` nodes aligned with the code (`skysongrafting` typo, `forcecloseinventories`,
  `workstation.use.bypass`, `workstation.destroy.others` declared).
- `CraftingEvent` carries the result stacks; `RandomIdListener` sets ids on them before placement
  (every result with an empty id gets its own UUID).
- `/sc reload` console-safe, reuses `InitializeFiles()`.
- Recipe conditions (`conditions:` list, any recipe type, marked-position indexing, evaluated via
  `PlaceholderParser`, re-checked at craft time, reason shown in button lore).
  `ConditionalShapedRecipeInstance` removed. Placeholders: `material`, `amount`.
  Inverted `table_type: ANY` check fixed.
- Consumption suffixes: `item^N` (charges) now works (was part of the match key, so it never
  matched); `item!keep` / `item^0` added; both work in shapeless `inputs`, one rule per ingredient
  id (conflicting duplicates refuse the recipe). Shared `RecipeInstance.consumeSlot`.
- `docs/RECIPE_FORMAT.md` added. Tests: `RecipeConditionTest`, `RecipeConditionParserTest`,
  `ConsumptionRuleTest` (37 tests in total).

### Checks performed
- `javac` syntax pass (Paper API unavailable to the assistant).
- Owner: `gradlew test` 37 passed; in-game (2026-10-24) conditions (button lore + craft-time
  refusal), `^N` charges, `!keep`, shapeless `*2^1` and the conflicting-duplicate refusal,
  `table_type: ANY`, `/sc reload` from console, `workstations.yml` on first run, owner access to
  private workstations, break refusal, random_id ids — all behaved as specified.

## Milestone 3 — small single-purpose PRs (in progress)

Working agreement from here: one PR = one change (or one family), small enough to review in
minutes; refactors never mixed with behaviour changes.

1. Paper 1.21.11 — `chore/paper-1.21.11`: version bump only; API fixes follow the owner's
   compile output. Re-run the T1-T8 test set after the build.
2. Recipe loader de-duplication (pure refactor of `initializeRecipeInstance`).
3. Startup log noise removed; one summary line at enable; unknown recipe_type now warns.
4. `README.md` linking the format docs.
5. ~~Per-player workbench GUIs~~ — not a bug: the shared inventory per placed workstation is
   intended (players can see what someone else is doing at the bench). Do not change.
6. Tag-expansion guard (optional).

## Milestone 4 — SkysongItems and SkysongStats APIs (2026-11-04; awaiting owner build and test)

Branch: `claude/project-thread-ihf41s`. SkysongCrafting now uses only the public APIs
(`SkysongItemsApi`, `SkysongStatsApi`), both in plugin.yml `depend`, built from JitPack.

- Items: no own `items/` folder. `output_items` and `fetch_id` (generated) are SkysongItems saved item
  ids, checked against `templates().ids()` at load and created with `templates().create(id)` on each craft.
  `save` uses `templates().rebuild(item)`. Composite steps edit through `detached()` (no events, no lore
  redraw). Charges (`^N`) go through `charges().add(item, -N)` (lore redrawn, change event fires).
- Tags: `crafting_key` and every `id_to_randomize` are registered as STRING tags in
  `SkysongItemsRegisterEvent`; built-in/config tags are left alone. A tag added by `/sc reload` needs a
  `/si reload` (SkysongItems has no API to start a registration round); `/sc reload` says so.
- Skills: `skill_requirements` resolve strictly by skills.yml id or alias. An unknown skill or level is
  logged as invalid and the recipe is not loaded. Requirements compare **levels** (player's level from
  active-profile XP vs required level), not XP. Level may be a level id/name or an XP amount (its level).
  Display uses the skill's `short-name` and the level names from skills.yml. No active character = not met.
- Example recipes migrated to `metalworking:novice`. Server recipe files using 1.2 enum names must be
  migrated (table in `docs/RECIPE_FORMAT.md`).
- `SkillRequirementTest` covers parsing and the level comparison against a fake `Skills`.

## Milestone 5 — SkysongItems 1.2.0: traits and timed traits (2026-11-17; awaiting owner build and test)

Branch: `claude/project-thread-ke9f9b`, two commits (refactor, then feature).

- Built against SkysongItems 1.2.0 (API 1.15.0). "Properties" are "traits" in SkysongItems now; the
  old names are deprecated for removal. The composite `property` step is the `trait` step
  (`trait_id`) on `ItemTraits`; `type: property` / `property_id` still load as a `trait` step.
- Timers: `tag`, `trait`, `charges`, `hp` take one optional `duration` (change now, undone later),
  `after` (change once, later) or `every` (change on a repeat), mapped to SkysongItems' `setFor`/`addFor`/
  `removeFor` and `timers().after/every(TimerChange)`. New steps: `charges`/`hp` (set, add, set_max,
  remove), `transform` (after/every only; SI can't transform an unheld item now), `timers` (clear, with
  optional action/target filter). Combinations SI can't do (tag remove for a while, charges/HP set for a
  while, transform now) are refused at load. A trait the item already has for good is never made
  temporary by a craft. Malformed times are refused at load; unknown units refuse the craft.
- Known SkysongItems behaviour: `save` (rebuild) restarts every timer on the item at its full span.
- Checks: composite engine + parser compiled against the SkysongItems 1.2.0 api sources with Bukkit
  stubs (no deprecation warnings from SkysongCrafting code); `CompositeOutputParserTest` 22/22.

## Milestone 6 — Public workstation API (2026-11-26; awaiting owner review)

Branch: `feature/workstation-api`. Asked for so SkysongEconomy can tie workstations to businesses.

- New `api` package (the only public API): `Workstations` service registered on enable, `WorkstationInfo`
  record, `WorkstationCreateEvent`, `WorkstationRemoveEvent` (`DELETED`, `BROKEN`, `REPLACED`) and
  `WorkstationAccessEvent` (asked only when SkysongCrafting would refuse a private workstation; listeners can
  only add access).
- `WorkstationReference.toInfo()` makes the copies; `WorkstationService` reads the in-memory map.
- `maven-publish` + `jitpack.yml` (JDK 21) so JitPack serves `com.github.Ghiojo:SkysongCrafting:<tag>`.
- Tests: `WorkstationInfoTest`, `WorkstationEventsTest`. Full build passes (59 tests).

## Milestone 7 — API module and craft finished event (2026-11-27; awaiting owner build and test)

Branch: `claude/project-thread-tmxaj7`. Asked for so Inspectors can react to finished crafts.

- The `api` package moved into its own Gradle module `api/`, laid out like SkysongItems' api module:
  JitPack publishes only it as `com.github.Ghiojo.SkysongCrafting:api:<tag>` (was the whole plugin as
  `com.github.Ghiojo:SkysongCrafting:<tag>`); the plugin jar still contains its classes. Package and class
  names unchanged.
- `SkysongCraftingApi.get()` entry point (`apiVersion()` = 1.1.0, `workstations()`), implemented by
  `apiimpl.SkysongCraftingApiImpl`. `Workstations` stays registered on its own too.
- `CraftFinishedEvent` (player, `WorkstationInfo`, `RecipeInfo`, results, ingredients; all copies), fired at
  the end of `CraftItem` after consume + place. `RecipeInfo.id` = recipe file path under `recipes/` without
  extension (`YamlParsingUtils.recipeId`). Each placed workstation's GUI now knows its `WorkstationReference`.
- `events.CraftingEvent` / `RandomIdListener` unchanged; `CraftingEvent` documented as internal.
- Checks: api module compiled against Bukkit stubs; `CraftFinishedEventTest` and `RecipeIdTest` pass (5/5).
  Plugin code not compiled here (Paper API and JitPack unreachable from the assistant's environment).

## Milestone 8 — SkysongItems 1.4.0: trait value tags and lore lines (2026-12-07; awaiting owner build and test)

Branch: `feature/recipe-trait-values-and-lore`.

- Built against SkysongItems 1.4.0 (API 1.20.0). Its API only added things since 1.2.0 (trait lists,
  value tags on any trait, `OnTransform`, `ItemLore` extra lore lines), so nothing existing changed.
- `trait` step: optional `value_tags` map (tag id -> value or list, read like a `tag` step's `values`),
  set right after the trait through `TagStep`. Only with `set`, now or with `duration`; refused at load
  otherwise. Needed because the detached API adds a trait without writing its value tags. Not checked
  against the trait's `valuetags` (SkysongItems doesn't expose trait definitions).
- Trait lists (`type: traitlist`) need nothing new: the `trait` step adds them like any trait.
- New `lore` step: `set` / `remove` SkysongCrafting's own `ItemLore` lines (max 10, MiniMessage,
  `{ref;data}` placeholders inserted escaped), `position` (`after_traits`, `above_/below_` +
  `physical|functional|skill`), `joined`. Stored detached; `save`'s rebuild keeps and draws them.
- Checks: composite engine + parser compiled against the SkysongItems 1.4.0 api sources, adventure
  4.17 and Bukkit stubs; `CompositeOutputParserTest` 33/33.

## Milestone 9 — tag-driven yield and roll hooks, API 1.2.0 (2026-12-09; awaiting owner build and test)

Asked for so SkysongEconomy (and later SkysongCalendar, SkysongPolitics, SkysongMetrics) can change how much a
craft makes and how random outputs roll. Hard rule: SkysongCrafting never depends on any plugin that uses the
hooks and knows nothing of businesses, skill picks or tiers; tags have no meaning here. Six stacked PRs:

1. `feature/recipe-tags` (#15): `recipe_tags:` on recipes; `recipe_tags.yml` (`groups:` transitive, loops cut
   with a warning; `by_recipe:` with `*` inside one path part; read with a NUL path separator so dots stay in
   keys). `RecipeTagIndex` + `RecipeCatalog` (one public entry per recipe file, not per `#tag` combination).
   API: `RecipeInfo.ownTags/tags/skillRequirements` (3-arg constructor kept), `SkillRequirementInfo`,
   `Recipes`, `RecipeTags`, `RecipesReloadEvent` (after `/sc reload` only).
2. `feature/output-tags` (#16): fix: random `chances` stay on their entry when an output item is skipped
   (entries keep their file index, `TemplateItem.entryIndex`); wrong `chances` length refuses the output.
   feat: `output_tags:` parallel to `output_items` on basic/random/random_id; composite warns and ignores.
3. `feature/craft-yield-event` (#17): `CraftYieldEvent` (cancellable, percent/flat/multiply modifiers with
   `YieldSource` + `ResultFilter`), `config.yml` `yield:` (rounding, min_amount, max_multiplier; read on
   enable and `/sc reload`, which now reloads config.yml), recipe `yield: open|locked` (random_id and
   composite locked by default), results split into max-size stacks, leftovers dropped at the player's feet
   (craft and, as a separate fix, `ReturnItems`), `CraftFinishedEvent.getYield()`. Maths in `data/yield`.
4. `feature/craft-roll-event` (#18): `CraftRollEvent` (weight by tag / index, rolls), fired before the roll;
   the roll moved into `RandomOutput.roll(plan)`; all-zero weights fall back to base chances with one warning
   per recipe; `CraftFinishedEvent.getRollChanges()`.
5. `feature/craft-button-yield-preview` (#19): both events fired with `isPreview()` when the button is drawn;
   lore shows adjusted amounts (`1.5 → 1 or 2`), chances, rolls and one line per source label; cancelled
   preview shows the refusal button with the message; nothing applied = button unchanged.
6. `feature/yield-hooks-docs-and-api-1.2.0`: `docs/RECIPE_FORMAT.md`, README API section, this record,
   `apiVersion()` 1.2.0. Example files show `recipe_tags`, `yield`, `output_tags` and `recipe_tags.yml`.

Decisions confirmed by the owner (2026-12-09): entry index = position in `output_items` as written,
composite `-1`; XP-written skill requirements report the level that XP reaches; uppercase tags are invalid;
an untouched result is never clamped, cap = `max(min_amount, floor(base × max_multiplier))`, `min_amount: 0`
lets a result disappear; preview runs only after skill/condition/table checks, random previews one result per
entry, composite outputs aren't run in a preview; `getResults()` of the finished event may hold split stacks,
`getYield()` is per result before splitting.

Checks: whole plugin compiled against hand-written Bukkit stubs and the SkysongItems/SkysongStats api sources
(Paper and JitPack unreachable from the assistant's environment); unit tests 123/123 (`RecipeTagIndexTest`,
`RecipeCatalogTest`, `RecipesServicesTest`, `RecipeInfoTest`, `OutputEntryParserTest`, `YieldCalculatorTest`,
`YieldSettingsTest`, `RollCalculatorTest`, `PreviewTextTest`, `CraftYieldEventTest`, `CraftRollEventTest`).
Known limit: the workstation GUI is shared, so the button preview is the one of whoever last updated it.

## Milestone 10 — SkysongItems 1.5.3 (API 1.26.0) compatibility (2026-12-10; awaiting owner build and test)

Branch: `feature/skysongitems-1.5.3-compat`.

- Built against SkysongItems 1.5.3 (API 1.26.0). Its API only added things since 1.4.0 (`ItemAccess.components()`
  / `ItemComponents`, `ItemComponentChangeEvent`, `ItemTemplate.components()` / `furnitureId()`,
  `ItemTemplates.save(...)`, `ItemTraits.isHidden` / `listEntry`, trait list display options), so no
  SkysongCrafting code had to change.
- `save`'s rebuild now keeps the vanilla components saved with the item and its CraftEngine furniture id
  (SkysongItems behaviour); docs updated. A composite step that edits components is not added (not asked).
- Checks: real `./gradlew clean build` (Paper API and JitPack reachable).

## Milestone 11 — array tags in the cmd step, SkysongItems 1.5.5 (2026-12-25; awaiting owner build and test)

Branch: `feature/cmd-step-array-tags`.

- Built against SkysongItems 1.5.5 (API 1.31.0 adds `int_array` / `float_array` / `bool_array` /
  `string_array` tags, `ItemTags.get*Array`, `addElement` / `removeElement*`, `isDistinct`).
- Placeholders: `tag:TAG_ID` on an array tag keeps every value; `tag:TAG_ID:I` reads one (from 0, past the
  end refuses the craft); `tag:TAG_ID:size` counts them. A missing array tag is an empty array. Single-value
  readers (lore, `tag` step, conditions) get the values joined with `, `.
- `cmd` step: when a value is a whole array tag, every value of every entry is written as consecutive entries
  (`set` from `index` on, `add` inserted at `index` or appended); floats are then not summed. Without array
  values the step behaves as before.
- Not done (not asked): the `tag` step still can't write array tags (it refuses them with a message).
- Checks: real `./gradlew clean build`, 157 unit tests pass.

## Milestone 12 — assembly recipes and variant stations, API 1.3.0 (2026-12-25; awaiting owner build and test)

Design: the cooking and reskin design doc (Claude Doc in the project). Stacked PRs, merged in order:

1. `feature/assembly-recipes` (#25): `recipe_type: ASSEMBLY`, input roles with accepts / count / distinct / where,
   shapeless matching by role, every input marked.
2. `feature/assembly-budgets` (#26): `budgets:` (cost from a tag, capacity fixed or by skill level, minimum),
   `AssemblyCheckEvent`, budget lines on the craft button.
3. `feature/nested-ingredient-tags` (#27, from master): `#tag` entries inside `tags/` files, loops cut and logged.
4. `feature/tier-ladders` (#28): `tiers/` files and `tiers:` on assembly recipes.
5. `feature/gathering-placeholders` (#29): `marked:*`, `role:NAME:N|*`, `budget:ID;used|capacity|left|minimum`;
   the `tag` step writes array tags.
6. `feature/constituents-step` (#30): `type: constituents`, the registered `constituents` string_array tag.
7. `feature/variant-menu-layouts` (#31): `menus/` files.
8. `feature/variant-stations` (#32): `gui_layout: VARIANT`, `variants/` sets, options, costs, `VariantApplyEvent`,
   `VariantAppliedEvent`, `type: model` step.
9. `feature/variant-color-options` (#33): `color:` options, the hex dialog with item preview, the dye menu.
10. `docs/assembly-and-variants`: API 1.3.0 (`RecipeInfo.type()`, `Variants`, `TierLadders`), `from: costs` on
    the constituents step, the worked examples in `docs/COOKING_AND_VARIANTS_EXAMPLE.md`.

- Not done: the anvil fallback for the hex dialog; per-line colouring of `cost.lore`; per-role tier ladders.
- Checks: real `./gradlew clean build` on every branch. Nothing was tested in-game; the GUIs and dialogs need a server.

## Milestone 13 — brews as crafts, API 1.4.0 (2026-12-25; awaiting owner build and test)

Branch `feature/brew-crafted-event`. TheBrewingProject 3.5.3 is a soft dependency (compileOnly, from
repo.breweryteam.dev).

- `BrewCraftedEvent`: fired once per brew taken out of a TheBrewingProject cauldron, with a glass bottle or a
  SkysongItems scoop. Carries the player, cauldron block, a `RecipeInfo` (`brewing/<recipe>`, table type
  `brewing_cauldron`, type `BREW`, tags from `recipe_tags.yml` `by_recipe`), the result, score, quality,
  completed, brewers and scoop name.
- How it avoids double or false events: a scoop fires TheBrewingProject's `CauldronExtractEvent` and then
  SkysongItems' cancellable `BrewScoopEvent` in the same call, and TheBrewingProject's own bottle uses the
  same event, so both look alike. Each extraction waits (`PendingBrews`); `BrewScoopEvent` fires or drops it,
  and a task one tick later fires what is left (a glass bottle).
- Not fired for failed brews (no closest recipe), for distillery or barrel extractions (a brew can be put in
  and taken out again, so they would count one brew many times), and no `CraftYieldEvent` for brews.
- Nothing moved out of SkysongItems: everything it does with TheBrewingProject is about items (Skysong items
  as ingredients and results, clean results, lore, material permissions, scoops as item tools).
- Checks: real `./gradlew clean build`. Nothing was tested in-game.

## Milestone 14 — custom model recipe icons (2026-12-26; awaiting owner build and test)
Branch `feature/custom-model-recipe-icons`. Owner chose the menu-button style (no SkysongItems lookup).

- A recipe's `icon` is a material, as before, or a map with `material`, `item_model` and `custom_model_data`,
  read by the same parser as menu buttons (`RecipeIcon`, `MenuLayoutParser.itemSpec`). The button's name and
  lore still come from the recipe.
- An unknown material or malformed icon now logs one warning and skips the recipe (before, `Material.valueOf`
  threw and the generic "Failed to load recipe file" warning showed).
- Workstation icons and variant category icons are still material-only.
- Checks: real `./gradlew clean build` (`RecipeIconTest`). Nothing was tested in-game.

## Fix — bad workstations.yml values no longer crash /sc reload (2026-12-26; awaiting owner build and test)
Branch `fix/invalid-workstation-icon-reload-crash`. Owner hit `No enum constant Material.SAPLING` on `/sc reload`,
which aborted the reload before recipes loaded.

- `WorkstationSettings` checks each workstation's `icon` and `gui_layout`. A missing icon or one that isn't an item
  material logs a warning and uses `CRAFTING_TABLE`; an unknown `gui_layout` logs a warning and uses `WORKBENCH`.
  The station still loads, so workstations already placed with that type keep working.
- A placed workstation whose type isn't loaded (removed from workstations.yml, or a VARIANT station that failed)
  is skipped with a warning when the database is read, instead of a NullPointerException.
- Checks: real `./gradlew clean build` (`WorkstationSettingsTest`). Nothing was tested in-game.

## Later / optional
- Shapeless conditional recipes already covered (conditions work on any recipe type).
- Composite steps for name editing, if wanted (lore lines: `lore` step, milestone 8).
- MockBukkit for step-level unit tests, if wanted (new test dependency).

## Open questions for the owner
- Shapeless conditional recipes wanted?
