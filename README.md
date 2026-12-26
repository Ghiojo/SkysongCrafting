# SkysongCrafting

Custom crafting stations for the Skysong roleplay server, built on
[Skysong-Special-Items](https://github.com/Ghiojo/Skysong-Special-Items) and SkysongStats.

Players register workstation blocks (with an owner, members and a public/private toggle), open a
5×5 workbench or a smelter GUI on them, and craft from recipes defined in YAML. Outputs can be a
fixed item, a random roll, or a **composite template**: an ordered list of instructions that edits
one of the ingredients or builds a new item using data read from the others.

## Documentation

| Document | What it covers |
|---|---|
| [`docs/RECIPE_FORMAT.md`](docs/RECIPE_FORMAT.md) | Recipe files: shaped / shapeless patterns, tags, consumption suffixes (`^N`, `!keep`), marking, conditions, recipe and output tags (`recipe_tags.yml`), `yield` |
| [`docs/COMPOSITE_FORMAT.md`](docs/COMPOSITE_FORMAT.md) | Composite output templates: steps, placeholders, failure behaviour |
| [`docs/DEVELOPMENT_STATUS.md`](docs/DEVELOPMENT_STATUS.md) | Continuation record: decisions, what is done, what is next |

Example files for every recipe and output type are in `src/main/resources/` and are copied to the
plugin's data folder on first run.

## Requirements

- Paper 1.21.11, Java 21
- SkysongItems 1.5.3 (API 1.26.0) or newer (array tags in composite outputs need 1.5.4, API 1.31.0) and SkysongStats (API 1.0.0 or newer), both hard dependencies
- Output items are SkysongItems saved items (`/si saveitem`); SkysongCrafting has no `items/` folder
- MySQL for workstation storage (`config.yml`)
- Optional: TheBrewingProject 3.5.3 or newer. With it, brews taken out of its cauldrons fire `BrewCraftedEvent`

## Building

```
./gradlew build        # compiles and runs the unit tests
./gradlew build -x test
```

SkysongCrafting compiles against the public APIs of SkysongItems and SkysongStats, which JitPack
publishes from their repositories (`com.github.Ghiojo:Skysong-Special-Items:1.5.5`,
`com.github.Ghiojo:SkysongStats:1.0.0`). The output jar is in `build/libs/`.

## Public API

Other plugins can read workstations, recipes and recipe tags, react to crafts and workstations, and
change how much a craft makes and how random outputs roll. Only
`org.skysongdev.skysongCrafting.api` is public API; it lives in the `api/` module, which JitPack
publishes on its own (like SkysongItems' api module). Its classes also ship inside the plugin jar.

```groovy
repositories { maven { url 'https://jitpack.io' } }
dependencies { compileOnly 'com.github.Ghiojo.SkysongCrafting:api:<tag>' }
```

Add `SkysongCrafting` to `depend` or `softdepend` in your `plugin.yml`, then:

```java
SkysongCraftingApi crafting = SkysongCraftingApi.get();   // apiVersion(), workstations(), recipes(), recipeTags(), variants(), tierLadders()

@EventHandler
public void onCraft(CraftFinishedEvent event) {
    Player player = event.getPlayer();
    String recipeId = event.getRecipe().id();             // e.g. "shaped/iron_sword"
    WorkstationInfo bench = event.getWorkstation();       // block, type, owner, members
    List<ItemStack> made = event.getResults();
}
```

| Type | What it does |
|---|---|
| `SkysongCraftingApi` | Entry point: `SkysongCraftingApi.get()`, `apiVersion()` (`1.5.0`), `workstations()`, `recipes()`, `recipeTags()`; 1.3.0: `variants()`, `tierLadders()` |
| `CraftFinishedEvent` | A craft finished: after the ingredients were consumed and the results placed. Player, `WorkstationInfo`, `RecipeInfo`, results (placed stacks), ingredients (copies as they were before the craft), `getYield()` (per result: base amount, final amount, output tags, modifiers applied) and `getRollChanges()` (1.2.0). Not fired for refused crafts |
| `BrewCraftedEvent` | A brew was taken out of a TheBrewingProject cauldron (glass bottle or SkysongItems scoop), so plugins can count brews as crafts: player, cauldron block, `RecipeInfo` (`brewing/<recipe>`, type `BREW`, tags from `recipe_tags.yml`), result, score, quality, `isCompleted()` (false when it still needs distilling or ageing), brewers, scoop. Not fired for failed brews, cancelled extractions, or distilleries and barrels (1.4.0, only with TheBrewingProject) |
| `CraftYieldEvent` | Before anything is consumed: listeners add `percent` / `flat` / `multiply` modifiers or cancel with a message (1.2.0, see below) |
| `AssemblyCheckEvent` | When an assembly recipe's budgets are checked (button drawn and click): read each `AssemblyBudget` (used, capacity, minimum), `addCapacity(source, budgetId, amount)`, or cancel with a message (1.3.0) |
| `VariantApplyEvent` | When a player clicks an option on a variant station, before anything changes: read the item, set, category, option and costs, `addCost(VariantCost)`, or cancel with a message (1.3.0) |
| `VariantAppliedEvent` | After a variant was applied: the item before and after, as copies (1.3.0) |
| `CraftRollEvent` | Before a random output rolls: listeners change entry weights (`weight` by output tag, `weightOf` by index) and `rolls` (1.2.0, see below) |
| `RecipeInfo` | A recipe: `id` (its file's path under `recipes/` without extension, e.g. `shaped/iron_sword`), `name` (MiniMessage), `tableType`; 1.2.0: `ownTags()`, `tags()` (with groups), `skillRequirements()` (SkysongStats skill and level ids); 1.3.0: `type()` (`SHAPED`, `SHAPELESS`, `SHAPED_MARKING`, `SHAPELESS_MARKING`, `ASSEMBLY`) and `isAssembly()`; 1.4.0: type `BREW` and `isBrew()` for TheBrewingProject recipes; 1.5.0: `tableTypes()` (every workstation a recipe can be crafted on; `tableType` is the first) and `allowsTable(type)` |
| `Recipes` | Read loaded recipes: `byId`, `all`, `withTag`, `withAnyTag`, `withAllTags` (expanded tags). Also a service of its own (1.2.0) |
| `RecipeTags` | The recipe/output tag vocabulary: `known()`, `groups()`, `expand(tag)`, `members(group)`, `isValid(tag)`. Also a service of its own (1.2.0) |
| `Variants` | The looks variant stations offer: `sets()`, `optionsFor(item, player)` (each `VariantOptionInfo`: set, category, option, name, current, skills met, affordable, colour, costs) (1.3.0) |
| `TierLadders` | The ingredient tiers in `tiers/`: `ids()`, `skillOf(ladder)`, `tierOf(ladder, item)` (the level id the item needs) (1.3.0) |
| `RecipesReloadEvent` | `/sc reload` finished; read recipes and tags again (1.2.0) |
| `Workstations` | Read placed workstations: `at(block)` / `at(world, x, y, z)` and `all()`. Read-only, main thread, returns copies. Also registered on its own with the services manager (API 1.0.0) |
| `WorkstationInfo` | A workstation at the moment it was read: block (world, x, y, z), type id and name, owner, members, public flag, `canUse(uuid)` |
| `WorkstationCreateEvent` | After `/sc workbench create` saved a workstation |
| `WorkstationRemoveEvent` | After a workstation was removed; `getCause()` is `DELETED` (`/sc workbench delete`), `BROKEN` or `REPLACED` (a new one was created on its block; the create event follows) |
| `WorkstationAccessEvent` | A player who isn't owner, member or bypassing tried to open a private workstation; `setAllowed(true)` lets them in |

A workstation is identified by its block. Events fire on the main thread; only `CraftYieldEvent` can be
cancelled. `events.CraftingEvent` is internal (it fires before the ingredients are used, so results can be
edited) and can change without notice; use `CraftFinishedEvent`.

### Changing yields and rolls (API 1.2.0)

Staff put recipe tags on recipes and output tags on output entries ([`docs/RECIPE_FORMAT.md`](docs/RECIPE_FORMAT.md));
SkysongCrafting gives them no meaning. Your plugin decides what a tag does and asks for changes through
the events; SkysongCrafting applies them with its own limits (`yield:` in `config.yml`). Check the version
before registering:

```java
if (compare(SkysongCraftingApi.get().apiVersion(), "1.2.0") >= 0) {
    getServer().getPluginManager().registerEvents(new CraftingHooks(), this);
}
```

```java
public final class CraftingHooks implements Listener {
    private static final YieldSource SMITHY = new YieldSource("MyPlugin", "<gold>Ironhand Smithy");

    @EventHandler
    public void onYield(CraftYieldEvent event) {
        if (!event.getRecipe().hasTag("bulk_goods")) return;          // untagged recipes get nothing
        if (event.getWorkstation().isEmpty()) return;
        event.percent(SMITHY, ResultFilter.all(), 50);                 // +50%
        event.flat(SMITHY, ResultFilter.withOutputTag("nails"), 1);    // +1 on the nails entry
        // event.setCancelled(true); event.setCancelMessage(Component.text("The forge is cold"));
    }

    @EventHandler
    public void onRoll(CraftRollEvent event) {
        event.weight(SMITHY, Set.of("undesirable"), 0.6);              // by-products 40% less likely
        event.rolls(SMITHY, 0, 1);                                     // up to one extra roll
    }

    @EventHandler
    public void onFinished(CraftFinishedEvent event) {
        for (YieldOutcome outcome : event.getYield()) {
            record(event.getRecipe().id(), outcome.baseAmount(), outcome.finalAmount(), outcome.applied());
        }
    }
}
```

- `CraftRollEvent` fires first (random outputs only, before the roll), then `CraftYieldEvent` (every craft,
  after the results are made, before anything is consumed), then `CraftFinishedEvent`.
- Modifiers only add requests; later listeners see earlier ones with `getModifiers()`. Per result:
  `base × Π multiply × (1 + Σ percent / 100) + Σ flat`, rounded (`chance` / `down` / `up` / `nearest`) and
  clamped to `[min_amount, base × max_multiplier]`. A result no modifier matches is never touched.
- `ResultFilter.all()`, `withOutputTag(...)` (expanded tags), `entry(index)` (position in `output_items`).
- Weights: each entry's base chance times every matching factor, re-normalised; all zero falls back to
  the base chances. Rolls are clamped to 0+ and min ≤ max.
- `yield: locked` recipes (default for `random_id` and `composite`) ignore amount modifiers but still fire
  the event (read, cancel) and still allow roll changes.
- **Previews:** both events are also fired with `isPreview() == true` whenever the craft button is drawn,
  and the button shows the outcome (`+50% Ironhand Smithy`, `1.5 → 1 or 2`, adjusted chances). The button
  is redrawn often, so **listeners must have no side effects in a preview**: no charging, counting or
  messaging; just add the same modifiers or cancel. Do those things on the real craft or in
  `CraftFinishedEvent`.
- `YieldSource.label()` is MiniMessage shown to players; an empty label shows no line.

## Commands

`/sc` (aliases `/skysongcrafting`, `/scraft`, `/skyc`)

| Subcommand | Permission |
|---|---|
| `workbench create <type> [player]` | `skysongcrafting.workbench.create` |
| `workbench delete` | `skysongcrafting.workbench.delete` |
| `workbench addmember <player>` / `removemember <player>` | `skysongcrafting.workbench.addmember` / `.removemember` |
| `workbench setowner <player>` | `skysongcrafting.workbench.setowner` |
| `workbench togglepublic <player>` | `skysongcrafting.workbench.togglepublic` |
| `reload` | `skysongcrafting.management.reload` |
| `forceclose` | `skysongcrafting.management.forcecloseinventories` |

Workbench commands act on the workstation block the player is looking at. Full permission list in
`src/main/resources/plugin.yml`.
