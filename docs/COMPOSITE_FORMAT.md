# Composite outputs

A composite output is a **template of instructions**. Instead of handing out a fixed item, the
recipe runs the steps in the template top to bottom and produces whatever they build. The same
engine covers "edit one of the ingredients", "make a new item using data from the ingredients",
and anything in between, so new crafting behaviours are written in YAML, not Java.

Files live in `plugins/SkysongCrafting/output/composite/`, with `.yml` or `.yaml` extension.
A recipe points at one with `output: "composite:<file name without extension>"`. Recipe files
themselves (patterns, marking, conditions, consumption) are described in `RECIPE_FORMAT.md`.

## Vocabulary

| Term | Meaning |
|---|---|
| **Marked item** | A recipe input the recipe marked as relevant (`marking_pattern` in `SHAPED_MARKING` / `SHAPELESS_MARKING` recipes). Marked items are numbered `0, 1, 2…` in grid order, counting only the marked ones. Steps always see a *copy*. |
| **Pivot** | The item the steps are currently editing. Set by a `fetch` step; every other step works on it. |
| **Placeholder** | A value read from an item at craft time instead of written in the file. |

## File layout

```yaml
output_strings:                    # shown in the recipe icon's lore (MiniMessage)
  - "<gray>Adds a layer to the shield"

steps:                             # executed in this order
  - type: fetch
    fetch_type: marked
    fetch_id: "0"
  - type: cmd
    cmd_type: color
    operation: set
    index: "marked:0;tag:layer_count"
    values: ["marked:1;tag:dye_color"]
  - type: tag
    operation: add
    tag_id: layer_count
    values: ["1"]
  - type: save
    amount: 1
```

`output_items` (SkysongItems saved item ids) is still accepted but is optional for composites.

## Steps

### `fetch` — choose the pivot
| Key | Values |
|---|---|
| `fetch_type` | `marked` (edit a copy of a marked input) or `generated` (start from a fresh SkysongItems saved item) |
| `fetch_id` | marked index (`"0"`), or the saved item's id as `/si loaditem` takes it (`pavise_shield`, `shields/pavise_shield`) |

### `tag` — edit a SkysongItems tag on the pivot
| Key | Values |
|---|---|
| `operation` | `set`, `add` (number tags only), `remove` |
| `tag_id` | a tag registered in SkysongItems' `config.yml` |
| `values` | list; number tags **sum** every entry, other tags take the first. Not needed for `remove`. |
| `duration` / `after` / `every` | optional, see [Timed changes](#timed-changes) |

**Array tags** (`string_array`, `int_array`, `float_array`, `bool_array`): `set` replaces the array with every
value of every entry (a whole array, such as `marked:*;tag:effects`, adds all of its values), `add` appends them,
and `remove` takes those values out, or removes the whole tag when there are no `values`. A `distinct` tag keeps
each value once (repeats are dropped, the first kept). An array holds at most 64 values; a craft that would go
past that is refused. Array tags can only be changed right away: `duration`, `after` and `every` are refused.

```yaml
# gather every ingredient's effects into the dish
- type: tag
  operation: set
  tag_id: effects
  values: ["role:ingredients:*;tag:effects"]
```

### `constituents` — list what went into the item
| Key | Values |
|---|---|
| `from` | `consumed` (default): inputs the craft uses up, so not `^N` or `!keep` ones · `all`: every marked input · `costs`: on a variant option, what its cost used up (a platter, a dye), once per item |
| `nested` | `flatten` (default): an input that has constituents of its own adds those instead of its id · `keep`: its own id |
| `operation` | `set` (default) replaces the pivot's list · `add` appends to it |
| `roles` | optional, assembly recipes: only inputs these roles took |

Writes the crafting ids of the marked inputs, in marked order and once per input (two carrots list `carrot`
twice), into the pivot's `constituents` tag. That is a `string_array` tag SkysongCrafting registers with
SkysongItems (its id is `constituents_key` in config.yml); it stays when the item transforms. Another plugin
can then value an item by what it was made of. Assembly recipes mark every input; shaped and shapeless
recipes only list their marked inputs. More than 64 ids refuses the craft.

```yaml
- type: constituents      # a stew made with tomato sauce lists carrot, carrot, tomato, salt
```

### `trait` — add or remove a SkysongItems trait
| Key | Values |
|---|---|
| `operation` | `set`, `remove` |
| `trait_id` | a trait registered in SkysongItems (`/si trait add` lists them) |
| `duration` / `after` / `every` | optional, see [Timed changes](#timed-changes) |
| `value_tags` | optional, `set` only (now or with `duration`): a value for each of the trait's value tags, see below |

Setting a trait the item already has, or removing one it lacks, does nothing.

Every kind of SkysongItems trait works here, including the newer ones: printable traits, rename
traits and **trait lists** (`type: traitlist`, which list the item's other traits of some
categories in its lore). Adding a trait list only adds the list; the traits it shows are the ones
the item has, so add those with their own `trait` steps.

**Value tags.** A trait can name tags whose values belong to it (`valuetags` in SkysongItems'
`config.yml`): a printable trait prints them as `$1`, `$2`…, and a trait list shows them next to
the trait's name as `$ref1`, `$ref2`… A craft writes no value for them on its own, so give them
with `value_tags`, tag id to value (or a list of values, read like a `tag` step's `values`):

```yaml
  - type: trait
    operation: set
    trait_id: masterwork
    value_tags:
      maker_name: "marked:0;tag:maker_name"   # copied from the first marked ingredient
      quality: ["1", "marked:1;tag:quality"]  # number tags sum the list
```

Each entry is set right after the trait, for good, exactly like a `tag` step with
`operation: set` (the tag must be registered in SkysongItems). It isn't checked against the
trait's own `valuetags` list, since SkysongItems doesn't share that list with other plugins:
write the same tag ids. `value_tags` is refused at load with `remove`, `after` or `every`.

SkysongItems used to call traits "properties". The old spelling, `type: property` with
`property_id`, still loads as a `trait` step so existing files keep working, but it is legacy:
use `trait` / `trait_id` in new files.

### `lore` — add SkysongCrafting's own lore lines
| Key | Values |
|---|---|
| `operation` | `set` (replaces SkysongCrafting's lines on the item), `remove` (takes them off) |
| `lines` | `set` only: 1 to 10 lines of MiniMessage. `{reference;data}` inside a line is replaced by that placeholder's value, as plain text |
| `position` | optional: `after_traits` (default), `above_physical`, `below_physical`, `above_functional`, `below_functional`, `above_skill`, `below_skill` |
| `joined` | optional, default `false`: `true` draws the lines right against their section, with no blank line, so they read as part of it |

SkysongItems redraws an item's lore from what it stores, so lines written straight into the lore
would be lost. These lines are stored on the item and drawn again by every redraw:

```yaml
  - type: lore
    operation: set
    lines:
      - "<gray>Forged by {marked:0;tag:maker_name}"
    position: below_physical
    joined: true
```

SkysongItems rules: an item holds **one** set of lines per plugin, so a later craft's `set`
replaces the earlier lines (repeat them if they should stay); the lines are lost when the item
transforms; `/si saveitem` doesn't save them. Staff can see and clear them with `/si extralore`.

### `description` — replace one section of the item's description
| Key | Values |
|---|---|
| `section` | `physical`, `functional` or `skill`: the sections staff edit with `/si physdesc`, `/si funcdesc` and `/si skilldesc` |
| `values` | the new text (the first value is used); may be a placeholder |

The other two sections stay as they were. Unlike `lore` lines, the text becomes the item's own
description: it survives redraws and transforms that keep the description, and `/si saveitem` saves
it. Pair it with the `description:SECTION` placeholder to carry a section over from an input, such as
a pavise's physical description onto the primed pavise made from it:

```yaml
  - { type: fetch, fetch_type: generated, fetch_id: shields/primed_pavise }
  - { type: description, section: physical, values: ["marked:0;description:physical"] }
  - { type: save }
```

The text can't contain `§`, which SkysongItems uses to separate the sections.

### `charges` / `hp` — edit the pivot's charges or HP
| Key | Values |
|---|---|
| `operation` | `set` (capped at the max), `add` (a negative amount takes off; stays between 0 and the max), `set_max`, `remove` (takes them off the item; only with `after` / `every`) |
| `values` | list, all entries summed (placeholders allowed). Not needed for `remove`. |
| `duration` / `after` / `every` | optional, see [Timed changes](#timed-changes) |

### `transform` — transform the item later
| Key | Values |
|---|---|
| `after` / `every` | required: the item moves to its next SkysongItems transformation once the time has passed (or each time). |

The craft can't transform the item right away: SkysongItems only transforms an item a player
holds. An item without a transformation is left as it is when the timer comes due.

### `timers` — cancel timers on the pivot
| Key | Values |
|---|---|
| `operation` | `clear` |
| `action` | optional: only timers with this action: `add_trait`, `remove_trait`, `set_tag`, `add_tag`, `remove_tag`, `set_charges`, `add_charges`, `set_max_charges`, `remove_charges`, `set_hp`, `add_hp`, `set_max_hp`, `remove_hp`, `transform` |
| `target` | optional: only timers about this tag or trait |

Without `action` and `target`, every timer on the item is cancelled. Use it for crafts such as
a repair that stops a trait from running out: `action: remove_trait`, `target: honed`.

### `cmd` — edit the pivot's custom model data
Custom model data holds four lists: floats, strings, booleans (flags) and colors.
| Key | Values |
|---|---|
| `cmd_type` | `float`, `string`, `boolean`, `color` |
| `operation` | `set` (replace entry at `index`), `add` (append, or insert at `index` if given), `remove` (delete entry at `index`) |
| `index` | number or placeholder, counting from 0 |
| `values` | list; floats sum every entry, other kinds take the first, unless an entry is a whole array tag (below). Not needed for `remove`. |

The item doesn't need custom model data already, and the list doesn't need to reach `index`.
A missing list is created, and a short one is padded up to `index` with `0` (floats), `""`
(strings), `false` (booleans) or black (colours), the same fillers as `/si cmd set`. So on an
item with no custom model data, `set` of string `index: 2` gives `["", "", "value"]`, and
`add` at `index: 3` on a two-entry float list `[1, 2]` gives `[1, 2, 0, value]`. `remove` of an
entry that isn't there leaves the list as it is. A negative index refuses the craft.

To change a number instead of replacing it, sum the current entry with the change: a missing
entry reads as `0` (see placeholders below), so this also works on an item without one.
```yaml
  - type: cmd
    cmd_type: float
    operation: set
    index: 1
    values: ["pivot;cmd:float:1", "-2"]   # entry 1 goes down by 2 (from 0 if it was missing)
```

Colours accept `"255,0,0"`, `"#FF0000"` or an RGB integer (which is what colour tags store, so
`"marked:1;tag:dye_color"` works directly).

**Array tags** (SkysongItems 1.5.4+, `type: string_array`, `int_array`, `float_array`,
`bool_array`). When a `values` entry reads a whole array tag (`tag:TAG_ID`), nothing is summed or
cut to the first: every value of every entry, each array spread out in order, becomes its own
consecutive entry. `set` overwrites from `index` on (padding first, growing the list as needed),
`add` inserts them in order at `index`, or appends them. An empty array, or an item without the
array tag, writes nothing. Every value must fit `cmd_type` (numbers for `float`, `true`/`false`
for `boolean`, a colour for `color`; any value for `string`), or the craft is refused.
```yaml
  - type: cmd
    cmd_type: string
    operation: set
    index: 1
    values: ["spruce", "marked:0;tag:effects"]   # strings 1.. = spruce, then every effect in order
```
With `effects: [regen, haste]` this gives strings `["", "spruce", "regen", "haste"]` on an item
without custom model data. To write one value of an array, use `tag:TAG_ID:I`.

### `blend` — mix colours stored in tags
| Key | Values |
|---|---|
| `tag_id` | an **integer** tag holding an RGB colour (e.g. `dye_color`) |
| `sources` | two or more item references (`marked:N`, `pivot`) |

Writes the mixed colour to the same tag on the pivot.

### `save` — add the pivot to the results
| Key | Values |
|---|---|
| `amount` | stack size, default 1 |

A template without a `save` step is refused at load time. You may `save` several times
(e.g. fetch A, save, fetch B, save) to produce more than one item.

## Timed changes

SkysongItems can store **timers** on an item: changes it makes on its own once their time has
come. The `tag`, `trait`, `charges` and `hp` steps take **one** of these optional keys:

| Key | What the craft does |
|---|---|
| *(none)* | makes the change, for good |
| `duration: 24h` | makes the change, and SkysongItems **undoes it** once the time has passed |
| `after: 1d` | doesn't change the item; SkysongItems makes the change **once**, after the time |
| `every: 1mo` | doesn't change the item; SkysongItems makes the change **each time** the time passes |

Times are a number and a unit, combinable: `s`, `m`, `h`, `d`, `w`, `mo`, `y` (`30m`, `24h`,
`1d12h`), or a unit another plugin registered with SkysongItems. They count from the craft.
Values and placeholders are read at craft time, also for a change that happens later.

What each combination does, and which SkysongItems can't do:

| Step / operation | `duration` | `after` / `every` |
|---|---|---|
| `trait` `set` | trait removed when the time is up ¹ | trait added |
| `trait` `remove` | trait added back when the time is up ² | trait removed |
| `tag` `set` | tag **removed** when the time is up (not restored to an earlier value) | tag set to the value |
| `tag` `add` | the same amount taken back off; these stack | amount added (each time, for `every`) |
| `tag` `remove` | ✗ refused | tag removed |
| `charges` / `hp` `add` | the same amount taken back off; these stack | amount added (each time, for `every`) |
| `charges` / `hp` `set`, `set_max` | ✗ refused | value set |
| `charges` / `hp` `remove` | ✗ refused | charges / HP taken off |
| `transform` | ✗ refused | item transforms |

¹ If the item already has the trait **for good**, it keeps it for good: a craft never shortens a
trait the item owns. If it has it for a while, its time starts again from the craft.
² If the item didn't have the trait, nothing happens and nothing comes back later.

Like every SkysongItems timer, these run lazily: the change happens the next time a player deals
with the item after the time has passed. Saved items that already carry timers (`/si saveitem`
keeps them) bring them along when a craft creates them, nothing to configure.

A key or time that doesn't fit is refused when the file loads, naming the step. A unit
SkysongItems doesn't know refuses the craft (nothing is consumed).

```yaml
# Honing a blade: the marked sword gets "honed" for one day, and +2 to its sharpness tag
# that wears off after the same day.
steps:
  - type: fetch
    fetch_type: marked
    fetch_id: "0"
  - type: trait
    operation: set
    trait_id: honed
    duration: 24h
  - type: tag
    operation: add
    tag_id: sharpness
    values: ["2"]
    duration: 24h
  - type: save
```

```yaml
# A lantern that refills one charge every day, and ripens into its next form after a week.
steps:
  - type: fetch
    fetch_type: generated
    fetch_id: lanterns/oil_lantern
  - type: charges
    operation: add
    values: ["1"]
    every: 1d
  - type: transform
    after: 7d
  - type: save
```

The same works on a fresh item (`fetch_type: generated`), so a plain "make an item" recipe can
hand out an item with timers by using a composite output instead of a basic one.

## Placeholders

Any `values` entry or `index` may be a placeholder. A placeholder contains a `;` and reads
`reference;data`:

| Part | Options |
|---|---|
| reference | `marked:N` — the N-th marked item · `pivot` — the item being edited · `role:NAME:N` — the N-th item an assembly input role took · `marked:*` / `role:NAME:*` — every such item, gathered (below) · `budget:ID` — an assembly budget (below) |
| data | `tag:TAG_ID` · `tag:TAG_ID:I` (I-th value of an array tag) · `tag:TAG_ID:size` (number of values in an array tag) · `description:SECTION` (`physical`, `functional` or `skill`: that section of the item's description, empty if it has none) · `material` (e.g. SHIELD) · `amount` (stack size) · `cmd:float:I` · `cmd:string:I` · `cmd:boolean:I` · `cmd:color:I` (RGB integer) · `cmd:floats` / `cmd:strings` / `cmd:booleans` / `cmd:colors` (count) · `uuid` (random id) |

Examples: `marked:1;tag:dye_color`, `pivot;cmd:colors` (the next free colour slot), `pivot;uuid`.

`cmd:TYPE:I` reads an entry the item doesn't have as the cmd step's filler (`0`, `""`, `false`,
black) instead of refusing the craft. Only a negative index is an error.

Array tags: `tag:TAG_ID` on an array tag gives all its values. The `cmd` step writes them as
separate entries (above); everywhere else that expects one value (lore lines, `tag` values,
conditions) they are joined with `, `, e.g. `regen, haste`. An array tag the item doesn't have
reads as an empty array (`size` 0), as SkysongItems treats it. `tag:TAG_ID:I` counts from 0 and
refuses the craft when the array has no entry `I`; `:I` and `:size` on a tag that isn't an array
also refuse it.

**Gathering** (`marked:*;DATA`, `role:NAME:*;DATA`): DATA is read from each of those items in marked order
and the results become one array, like an array tag: the `cmd` and `tag` steps write each value, everywhere
else they are joined with `, `. An array tag adds all its values; an item without a (single-value) tag adds
nothing instead of refusing the craft. `role:...` only works in assembly recipes, which mark every input with
the role that took it.

**Budgets** (`budget:ID;used`, `;capacity`, `;left`, `;minimum`): an assembly recipe's budget as checked when
the craft was clicked, capacity after listeners' changes. Example lore line: `"<gray>Meal space: {budget:meal_space;used}"`.

## What happens when something is wrong

- **In the file** (unknown step type, missing key, bad enum): a warning naming the file and
  step number is logged at startup / `/sc reload`, and the whole output is skipped. Recipes
  that use it are not registered.
- **During a craft** (missing tag on an ingredient, index out of range, placeholder that
  cannot be resolved): the craft is refused, the player sees `Could not craft: Step 2 (cmd): …`,
  the same text is logged, and **nothing is consumed**. Materials are only taken after every
  step has succeeded and every result item has been generated.

## Limits

- The saved item is rebuilt by SkysongItems from the data it stores. Only SkysongItems data
  survives (name, lore, model, traits, registered tags, custom model data, plugins' lore lines,
  and since SkysongItems 1.5 the vanilla components saved with the item and its CraftEngine
  furniture id).
- Steps edit the pivot through SkysongItems' detached API: no lore redraw and no change events
  while the template runs (`save` draws the lore once). `trait` only sets a trait's value tags
  given in `value_tags`.
- `save` rebuilds the item from its SkysongItems template, which keeps each timer's **full**
  time rather than the time it had left. So crafting on an item that already carries a timer
  (for example a trait it got for 24h, 20h ago) starts that timer again from the craft. This is
  how SkysongItems' rebuild works; changing it would need a SkysongItems change.
- Player heads and potions cannot be saved by composite outputs yet.
- Tags used in `tag`/`blend` steps and placeholders must exist in SkysongItems (its `config.yml`,
  built-in, or registered by a plugin). The `version` tag can't be written.
