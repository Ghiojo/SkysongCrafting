# Variant stations

Variant stations (`gui_layout: VARIANT`) change how an item looks without changing what it is. The player
puts one item in, picks a category (skipped when there is only one), then one option from a paged list. Each
option's icon is the item with that look applied. Plating a dish, a shield's wood and a sword's blade and
handle are all the same station type with different files.

## Stations (`workstations.yml`)

```yaml
finishing_bench:
  name: "Finishing Bench"
  icon: "SMITHING_TABLE"
  gui_layout: "VARIANT"
  menu: variant_default                 # a file in menus/ (default variant_default)
  # variant_sets: [old_set]             # optional: adds sets that don't name this station in their table_type
```

Each variant set picks the stations that offer it with its own `table_type`, the same way a recipe does (see
below), so a new set needs no edit here. `variant_sets` is optional and can only add sets: it never removes a
set that chose the station, and never changes the order sets give themselves. Stations written before
`table_type` existed keep working unchanged.

A station whose menu didn't load is not loaded. A set listed in `variant_sets` that didn't load is logged and
left out; the station offers the others. A station that no set offers is loaded, with a warning, and shows
the `nothing` button. Like the workbenches, a placed station's menu is shared by everyone looking at it.

## Variant sets (`variants/`)

A file in `variants/`, named by its file name, says which items it applies to and lists categories of options.

| Key | Values |
|---|---|
| `accepts` | crafting ids or `#ingredient_tags` the set applies to (required) |
| `table_type` | the VARIANT stations that offer it, as in recipes: one workstations.yml key, a list (`[finishing_bench, shieldsmith]`), or `ANY` for every VARIANT station. Keys ignore case. Left out, only stations listing the set in `variant_sets` offer it |
| `order` | optional whole number, default `0`: when several sets apply to an item, lower comes first |
| `where` | optional checks the item must pass, written like recipe `conditions` without `item` |
| `skill_requirements` | optional, added to every option's own (`skill:level`, as in recipes) |
| `show_locked` | default `true`: options a player can't use are listed with the reason; `false` hides them. A category can set its own |
| `categories` | id to `name`, `icon` (a material), optional `show_locked`, and `options` |

Categories of the station's sets that apply to the item are merged by id, in set order: by `order`, lowest
first. Sets with the same `order` go in file-name order for those that chose the station by `table_type`,
then in `variant_sets` order for those the station only adds.

When loading, a set is logged if no VARIANT station offers it, and so is a `table_type` entry that isn't a
loaded workstation or names a station of another layout. One category opens its options straight away (no back button); several show the category page
first; none shows the `nothing` button.

### Options

| Key | Values |
|---|---|
| `name`, `lore` | MiniMessage; `name` defaults to the option id |
| `cmd` | custom model data entries by kind and index: `{ string: { 0: "spruce" }, float: { 1: 2 }, flag: {...}, color: {...} }` |
| `model` | the `item_model` component, `namespace:path`, for a full model swap (`default` puts the material's own back) |
| `template` | `{ id: saved_item, copy_tags: [quality] }`: swap to another SkysongItems saved item and copy those tags over |
| `steps` | any composite steps (see COMPOSITE_FORMAT.md), with the item as the pivot |
| `current_when` | `REFERENCE;DATA OPERATOR VALUE` on the item, such as `"pivot;cmd:string:0 == spruce"`: the current look gets the glint and can't be applied again |
| `skill_requirements` | optional, as in recipes |
| `cost.items` | taken from the player's inventory, in the recipe ingredient syntax: `spruce_planks*2`, `#dyes`, `chisel^1` (a charge), `hammer!keep` (carried, nothing taken) |
| `cost.lore` | the text shown for the cost, as you want it to read |
| `sound` | optional sound key played when applied |

An option needs at least one of `template`, `cmd`, `model` and `steps`; they run in that order on a copy of
the item. A broken option or category is logged and skipped; a broken set (no `accepts`, an unknown `#tag`,
no usable category) is not loaded.

### Colour options

An option with `color:` asks the player for a colour first, then runs its steps with `{color}` standing for
it (an RGB number, which `cmd` colour entries and int tags take) and `{color_hex}` (`#RRGGBB`, for text).

```yaml
leather_wrap:
  name: "<gold>Leather wrap"
  model: "skysong:sword_handle_wrapped"        # optional, as any option
  cmd:
    string: { 2: "leather_wrap" }
    color:  { 1: "{color}" }                  # where the chosen colour goes
  color:
    input: [hex, dye]                          # hex, dye, or both (the player picks which)
    default: "#6B4A2B"                         # in the field, and on the option's icon
    hex:
      palette: []                              # empty = any colour, or the only codes allowed
    dye:
      accepts: ["#dyes", "dye_pot^1"]          # ^N takes charges instead of the dye
      tag: dye_color                           # the dye's int tag holding its colour (default)
      mode: set                                # set, or blend with the item's current colour
      # current: "pivot;cmd:color:1"           # blend only: where the item's current colour is read
```

- **Hex code.** A Minecraft dialog screen (Paper's dialog API, 1.21.6+) with a field for the code and a
  Preview button. Preview shows the real item in that colour (model and custom model data included, so the
  resource pack draws the new look) with Accept, Change colour and Cancel. A code that isn't six hex digits,
  or isn't in the palette, shows the field again with the reason.
- **Dye.** A small menu, the player's own, with a dye slot, a preview slot, Accept and Back. The preview shows
  the item in the dye's colour (or mixed with the item's, for `blend`). Accept applies the option and always
  uses the dye up: one item, or its charges for a `^N` dye. Nothing is taken if the change fails. Back, or
  closing the menu, gives the dye back.
- With both, a dialog asks which way to pick first. The dialogs can't be closed with Escape; Cancel goes back
  to the station. The station keeps its item while the player picks, and gives it back if they log out.
- Skill, current look and costs are checked before the colour is asked for, and again when it is applied.
  `VariantApplyEvent.getColor()` and `getColorSource()` (`hex` or `dye`) say what was picked.

The dialog texts (`color_dialog`) and the dye menu's slots and buttons (`dye_menu`) are in the menu file.

### Applying

Clicking an option checks the skill, the current look and the cost, fires `VariantApplyEvent` (another plugin
may refuse it or add costs), runs the steps on a copy, takes the cost, then puts the result in the slot and
plays the sound. Nothing is taken if a step fails; the player sees the step's message. Afterwards
`VariantAppliedEvent` reports the item before and after. The menu stays on the same page.

Only one item at a time can be changed: a stack in the slot shows the `nothing` button with the `one_item`
line. Option icons are made by running each option's steps once per item, so a failing option shows its
reason in red.

## Menu files (`menus/`)

A station's menu is a file in `menus/`, named by its file name (`menus/variant_default.yml` is
`variant_default`). The default file is copied on first run and commented key by key.

| Key | Values |
|---|---|
| `title` | MiniMessage; `{station}` is the station's name |
| `rows` | 1 to 6 (default 6) |
| `input_slot` | where the player puts the item |
| `content_slots` | where categories and options go, filled in order: ranges and single slots, such as `"12-16,21-25,30-34,39-43"` |
| `filler` | optional item for every other slot; left out, those slots stay empty (still locked) |
| `buttons` | `back`, `previous`, `page`, `next` (each with a `slot`), and `nothing` (shown in the first content slot when no look applies). A button left out uses the default slot and item. The `page` name reads `{page} / {pages}` |
| `option_states` | `current_glint` (default true), `locked_name_color` (default `<red>`), `locked_icon` (`none`, or an item shown instead of a locked option's preview) |
| `color_dialog` | texts of the colour dialog: `title`, `choose`, `hex_button`, `dye_button`, `field`, `preview_button`, `accept_button`, `change_button`, `cancel_button`, `preview_text`, `invalid` (`{typed}`), `not_in_palette` (`{color_hex}`) |
| `dye_menu` | `title`, `rows`, `dye_slot`, `preview_slot`, `filler`, and `buttons` `accept` and `back` (with slots) |
| `option_lore` | lines under each option's own lore: `locked_skill` (`{skill}`, `{level}`), `missing_cost`, `current`, `click`, `one_item` (on the `nothing` button when the slot holds a stack). `""` leaves a line out |

Every item (filler, buttons, `locked_icon`) takes `material`, `name`, `lore`, and optionally `item_model`
(`namespace:path`) and `custom_model_data` (`floats`, `strings`, `flags`, `colors` as `#RRGGBB`), so it can
match the resource pack.

Slots count from 0, left to right and top to bottom. A slot outside the menu, or one used twice (by the input,
content and buttons), is logged and the menu isn't loaded; stations using it are then not loaded either.
Arrows only show when there is a page in their direction, and `back` only when the item has several categories.
