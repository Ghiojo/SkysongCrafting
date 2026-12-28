# Recipe files

Recipes decide **whether the grid matches**. Outputs (see `COMPOSITE_FORMAT.md`) decide **what
comes out**. Recipe files live in `plugins/SkysongCrafting/recipes/<shaped|shapeless|smelting|assembly>/`
with a `.yml` or `.yaml` extension; the folder is only for organisation, the `recipe_type` key
decides how the file is read.

## Common keys

| Key | Meaning |
|---|---|
| `recipe_type` | `SHAPED`, `SHAPELESS`, `SHAPED_MARKING`, `SHAPELESS_MARKING`, `ASSEMBLY` (see [Assembly recipes](#assembly-recipes)) |
| `icon` | Item shown on the craft button: a material (`BOWL`), or a map with `material` and optionally `item_model` and `custom_model_data`, as menu buttons take. See [Icons](#icons) |
| `name` | Recipe name on the craft button (MiniMessage) |
| `table_type` | Key of the workstation (from `workstations.yml`) this recipe can be crafted on, a list of keys, or `ANY`. See [Workstations](#workstations) |
| `sound` | Optional Minecraft sound key played on craft, with dots, e.g. `block.anvil.use`. Left out: `entity.villager.work_toolsmith`. `none` or `""`: silent. A key that isn't a sound is warned about once while loading and the recipe crafts silently |
| `output` | `type:file`, e.g. `basic:iron_ingot` or `composite:add_layer` |
| `skill_requirements` | List of `skill:level`, e.g. `["metalworking:novice"]`; may be empty. See [Skill requirements](#skill-requirements) |
| `recipe_tags` | Optional list of recipe tags, e.g. `[bulk_goods, nails]`. See [Recipe tags](#recipe-tags) |
| `yield` | Optional `open` or `locked`: whether other plugins may change how much the recipe makes. See [Yield](#yield) |

## Workstations

`table_type` names where the recipe can be crafted: one `workstations.yml` key, a list of keys, or `ANY`.
Keys match ignoring case.

```yaml
table_type: farmer
table_type: [farmer, forester]
table_type: ANY
```

A key that isn't loaded from `workstations.yml` is warned about on load. When several recipes match the same
grid, the ones this workstation can craft come first; the red button of one it can't lists the workstations
that can.

## Icons

`icon` is a material name, or a map so the craft button can match the resource pack:

```yaml
icon: BOWL

icon:
  material: PAPER
  item_model: "skysong:beef_stew"             # namespace:path, lowercase
  custom_model_data:                          # each list is optional
    floats: [3]
    strings: ["stew"]
    flags: [true]
    colors: ["#8B4513"]                       # #RRGGBB, R,G,B or an RGB number
```

The keys are the same as menu buttons' (see `VARIANT_FORMAT.md`). The button's name and lore always come
from the recipe (`name` and the output strings), so `name` or `lore` inside `icon` is not used. A missing
`icon` is `RED_WOOL`. An unknown material or a malformed `item_model` or `custom_model_data` is logged and
the recipe is not loaded.

## Skill requirements

Each entry is `skill:level`, read through the SkysongStats API:

- `skill` is a skill **id or alias from SkysongStats' `skills.yml`**, ignoring case: `metalworking`,
  `metal`, `mistgathering`, `mist`, `tande`, `t&e`… Nothing else is accepted. The old SkysongStats 1.2
  names (`MIST_GATHERING`, `TRANSPORTATION_AND_EXPLORATION`, …) are **not** skills any more: write
  `mistgathering`, `tande` and so on. An unknown skill is logged as an *invalid skill* and the recipe
  is not loaded.
- `level` is a level id or name from the `levels:` list of `skills.yml` (`unskilled`, `novice`,
  `competent`, `journeyman`, `expert` by default), or an amount of XP, which stands for the level that
  XP reaches (`16` is `novice` with the default thresholds).

A player can craft when their **skill level** in the character they are playing is the required
level or higher. Levels, not raw XP, are compared: `metalworking:20` means Novice, so a player with
16 XP (Novice) meets it. The craft button lists every requirement with the skill's short name and
level names exactly as `skills.yml` defines them. A player with no active character never meets a
requirement.

| Old 1.2 name | skills.yml id |
|---|---|
| `ANIMAL_HANDLING` | `animalhandling` |
| `MIST_GATHERING` | `mistgathering` |
| `WOOD_PROCESSING` | `woodprocessing` |
| `TRANSPORTATION_AND_EXPLORATION` | `tande` |
| any other (`METALWORKING`, `FARMING`, …) | the same word in lowercase |

## Ingredients

Ingredients are written as the **crafting id** of the item: the value of its SkysongItems string tag
named by `crafting_key` in `config.yml` (default `material_id`). A different `crafting_key` is
registered with SkysongItems by SkysongCrafting.

- `SHAPED`: `pattern` is a rectangle of ids, `""` for an empty slot: every row has the same number of cells,
  at most 5 rows of 5. A full 5×5 pattern matches only where it is written. A smaller one matches
  anywhere it fits in the 5×5 grid: its size is exactly the rows and cells written (blank cells included),
  its blank cells must stay empty, and so must every slot around it. A nail, 2 wide and 3 tall:
  ```yaml
  pattern:
    - [ "copper_nugget", "copper_nugget" ]
    - [ "",              "copper_nugget" ]
    - [ "",              "copper_nugget" ]
  ```
  Uneven rows, more than 5 rows or cells, or no ingredient at all: warned about and not loaded.
- `SHAPELESS`: `inputs` is a list of ids in any order; `dye*2` means two slots holding dye.
- `#tag_id` in either accepts any item listed in `tags/<file>.yml` (or `.yaml`).
  A tag file may list other tags as `#other_tag`: it then holds every item of that tag too, followed through
  tags of tags, so `cooking_ingredients` can be `["#unskilled_ingredients", "#novice_ingredients", "salt"]`.
  A loop (a tag that ends up inside itself) is logged, naming the loop, and cut; a `#tag` that doesn't exist is
  logged and skipped.

### Consumption suffixes

By default one item is taken from every non-empty slot when the recipe is crafted. A suffix on
the ingredient changes that:

| Written as | Effect |
|---|---|
| `wand^2` | reduce the item's `charges` tag by 2 instead of consuming it (an item without charges is consumed normally, with a console warning) |
| `anvil!keep` or `anvil^0` | leave the item untouched |
| `dye*2^1` / `dye^1*2` | shapeless: both dye slots lose one charge |

In a shapeless recipe the rule belongs to the ingredient id, so **every** slot holding that id is
consumed the same way. Listing the same id twice with different suffixes refuses the recipe.

## Marking (for composite outputs)

`SHAPED_MARKING` and `SHAPELESS_MARKING` additionally say which ingredients the output may read:

```yaml
marking_pattern:            # shaped: same rows and cells as pattern (or one flat list); moves with it
  - [ false,false,false,false,false ]
  - [ false,false,true, false,false ]
  ...
marking_pattern: [ true, false ]   # shapeless: parallel to inputs
```

Marked items are numbered `0, 1, 2…` in grid order, counting only marked slots. A composite
template refers to them as `marked:0`, `marked:1`, …

## Assembly recipes

`recipe_type: ASSEMBLY` matches by rules instead of one exact pattern: any grid whose items all fit the
recipe's **input roles**, in any slot and any order. One file covers every combination, such as a dish of any
1 to 5 cooking ingredients. Put them in `recipes/assembly/` (created on startup if missing).

```yaml
recipe_type: ASSEMBLY
name: "<gold>Cook a dish"
icon: BOWL
table_type: cooking_table
output: "composite:cooked_dish"
priority: 0                      # optional; higher is listed first among assembly recipes
inputs:
  vessel:
    accepts: ["wooden_bowl"]
    count: 1
  ingredients:
    accepts: ["#cooking_ingredients"]
    count: 1-5
    distinct: true
    where:
      - check: "tag:freshness"
        operator: ">"
        value: 0
```

| Role key | Meaning |
|---|---|
| `accepts` | Crafting ids or `#tags`. Consumption suffixes work as above (`pot!keep`, `knife^1`); counts (`*2`) don't, use `count` |
| `count` | How many occupied slots the role takes: `1`, `"1-5"`. Default 1 to 25. `0-1` makes the role optional |
| `distinct` | Optional, default `false`: `true` refuses the same crafting id twice in this role |
| `where` | Optional checks every input of the role must pass, written like `conditions` without `item` |

How a grid is matched:

1. Shaped and shapeless recipes are looked up first, exactly as before, and are listed first on the arrows.
2. Then, for each assembly recipe whose `table_type` is this station or `ANY`, every occupied slot goes to the
   **first role in file order** that accepts its id and whose `where` checks pass. A slot no role takes, or an item
   without a crafting id, means no match.
3. It matches when every role's count is inside its range. Matches are listed by `priority` (highest first), then id.

A role counts occupied slots, not items: a stack of five carrots in one slot is one input and gives up one
carrot, the same as consumption everywhere else. Two roles that accept the same id get a load warning, since file
order then decides which role takes it.

Every input is marked, numbered in grid order (left to right, top to bottom), so `conditions` and composite
outputs read them as `marked:0`, `marked:1`, … without a `marking_pattern`. Each also remembers the role that
took it, so composite outputs can read `role:ingredients:0`, gather `role:ingredients:*;tag:effects` from every
ingredient, or read `budget:meal_space;used` (see [Placeholders](COMPOSITE_FORMAT.md#placeholders)). The grid is checked again when the
craft button is clicked; if it no longer fits, the craft is refused and nothing is consumed.

### Budgets

A budget adds up a cost from each input of some roles and compares it with a capacity, such as a dish's
meal space. A recipe may have several, and the craft button checks them after skills, conditions and the table:

```yaml
budgets:
  meal_space:
    name: "Meal space"               # shown on the button; default: the key
    roles: [ingredients]             # default: every role
    cost: "tag:meal_space"           # placeholder data read per input; default: every input costs default_cost
    default_cost: 1                  # for an input without that tag; default 1
    capacity:                        # a number, or a value per skill level
      skill: cooking
      by_level: { unskilled: 1, novice: 2, competent: 3, journeyman: 4, expert: 5 }
    minimum: 1                       # optional
```

- `cost` is anything a placeholder reads after the `;` (`tag:meal_space`, `amount`, `cmd:float:0`…). A `tag:`
  cost must be a tag SkysongItems knows (checked at load). A negative cost refuses the craft.
- `capacity.by_level` keys are skills.yml level ids or names, and `skill` a skills.yml id or alias, checked at load.
  A level missing from the map takes the value of the nearest lower level listed; a player below every listed level,
  or with no active character, gets the lowest listed value.
- Over the capacity or under the minimum turns the button yellow with a line such as `Meal space 6 / 5`. A fitting
  craft shows `Meal space: 3 / 5` on the green button. Clicking checks again; nothing is consumed on a refusal.
- Other plugins can change a capacity or refuse the craft through `AssemblyCheckEvent` (see the README); their labels
  are shown on the button.

### Tier ladders

A tier ladder says which skill level each ingredient needs. It is a file in `tiers/`, named by its file
name, and any number of assembly recipes can use it:

```yaml
# tiers/cooking_ingredients.yml
skill: cooking                 # SkysongStats skill id or alias
unlisted: allow                # allow (default): items no tier lists need nothing; deny: they can't be used
tiers:                         # skills.yml level ids or names, any order (sorted by skills.yml)
  novice: ["#novice_ingredients"]
  expert: ["#expert_ingredients", "saffron"]
```

```yaml
# in an assembly recipe
tiers: ["cooking_ingredients"]
```

- Each input needs the level of the lowest tier that lists it (an item in two tiers is logged).
- Instead of `tiers`, `source: "tag:ingredient_tier"` reads each item's level id from a SkysongItems string
  tag; an item without the tag counts as unlisted.
- When a player's level is too low, the craft button turns yellow and names each item, such as
  `Saffron needs Expert Cooking`; clicking re-checks. A player with no active character has no level.
- A broken ladder file is logged and not loaded, and every recipe naming it is not loaded either, so no
  ingredient is ever left ungated by mistake.

## Conditions

Any recipe may add requirements on its marked ingredients, checked when the craft button is drawn
and again when it is clicked:

```yaml
conditions:
  - item: "marked:0"          # marked:N
    check: "tag:layer_count"  # tag:TAG_ID | material | amount | cmd:float:I | cmd:colors | ...
    operator: "<"             # == != < > <= >=
    value: 8
```

`check` accepts anything a composite placeholder accepts after the `;`. When a condition fails the
craft button turns yellow and its lore shows the condition and the actual value, e.g.
`marked:0 tag:layer_count < 8 (is 8)`. A malformed condition refuses the recipe at load with a
warning naming the file and the entry number.

## Recipe tags

Recipe tags are labels for **other plugins**. SkysongCrafting gives them no meaning: it loads them,
shows them through its API and fires events, and plugins such as SkysongEconomy decide what a tag does
(for example, more nails from a smithy that owns the bench). They are not the `#tag` ingredient tags
above, nor SkysongItems' item tags, so they are always called *recipe tags* (and *output tags* below).

```yaml
recipe_tags: [bulk_goods, nails]
```

- A tag is lowercase `a-z 0-9 _ - .`, optionally with a `namespace:` prefix: `nails`, `bulk_goods`,
  `economy:bulk`. An invalid tag (`Nails`, `two words`) is logged with the file name and skipped; the
  recipe still loads.
- No tags by default. A recipe without tags never gets anything from tag-driven plugins.
- A recipe's **own tags** are what its file says. Its **tags** are its own tags, plus those
  `recipe_tags.yml` gives its id, plus every group containing any of them (followed through groups of
  groups). Plugins see both (`RecipeInfo.ownTags()` / `tags()`).

### `recipe_tags.yml`

Optional, in the plugin folder next to `config.yml`. Copied on first run and reloaded by `/sc reload`.

```yaml
groups:            # a recipe with any member tag also has the group tag; groups can contain groups
  bulk_goods: [nails, rope, linen, planks]
  trade_goods: [bulk_goods, dyes]
by_recipe:         # tags by recipe id; * matches within one path part
  "shapeless/linen_*": [linen]
```

- `groups`: a recipe tagged `nails` also has `bulk_goods` and, through it, `trade_goods`. A loop (a
  group that ends up inside itself) is logged, naming the loop, and the member that closes it is dropped.
- `by_recipe`: keys are recipe ids (the file's path under `recipes/` without extension). `*` matches any
  text inside one path part: `shapeless/linen_*` matches `shapeless/linen_shirt`, not
  `shapeless/linen/shirt`. Quote keys that contain `*`.
- With TheBrewingProject installed, its recipes have ids too, `brewing/<recipe name>`, which `by_recipe` can tag
  (`"brewing/*": [brews]`). Those tags reach other plugins through `BrewCraftedEvent`.
- Groups apply to output tags too: recipe and output tags are one vocabulary.

## Output tags

`basic`, `random` and `random_id` output files may tag their entries. `output_tags` runs parallel to
`output_items`, one list of tags per entry (`[]` for none), like `chances`:

```yaml
output_items: ["flax*3", "flax_waste"]
chances: [0.7, 0.3]
output_tags:
  - [textiles]
  - [undesirable]
```

- Same syntax and groups as recipe tags. A list whose length differs from `output_items` refuses the
  output (and so the recipe) with a warning; a single invalid tag is logged and skipped.
- `undesirable` is only a convention (e.g. a by-product other plugins may make rarer); SkysongCrafting
  treats it like any other tag.
- Composite outputs have no entries, so they have no output tags; the key is ignored with a warning.
- Entries are numbered by their position in `output_items` as written, from 0. A skipped entry (a
  missing saved item) keeps its number, and the entries after it keep their `chances` and `output_tags`.

## Yield

Other plugins can change how much a craft makes (`CraftYieldEvent`) and how a random output rolls
(`CraftRollEvent`); see the README. SkysongCrafting applies their requests with its own limits from
`config.yml`:

```yaml
yield:
  rounding: chance   # chance | down | up | nearest; chance: 2.5 → 2 or 3, 50/50
  min_amount: 1
  max_multiplier: 4
```

- A modified result is `base × multipliers × (1 + percentages / 100) + flat amounts`, rounded, then kept
  between `min_amount` and `base × max_multiplier`. A result nothing changes gives exactly what the
  output says. Missing keys use the defaults above.
- `yield: open | locked` in a recipe decides whether amounts may change. Default `open` for `basic` and
  `random` outputs, `locked` for `random_id` (a stack of copies would share one id) and `composite` (it
  edits an ingredient, so more of it would copy that ingredient). A locked recipe can still be refused by
  a plugin, and its random rolls can still be changed.
- A result larger than the item's stack size is split into several stacks. Whatever fits neither in the
  output slots nor in the player's inventory drops at the player's feet.
- The craft button's lore previews the changes (amounts, chances, and which shop or effect caused them).

