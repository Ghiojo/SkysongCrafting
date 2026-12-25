# Variant stations

Variant stations (`gui_layout: VARIANT`) change how an item looks without changing what it is. This file
grows with the feature; for now it covers the menu files.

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
| `option_lore` | lines under each option's own lore: `locked_skill` (`{skill}`, `{level}`), `missing_cost`, `current`, `click`. `""` leaves a line out |

Every item (filler, buttons, `locked_icon`) takes `material`, `name`, `lore`, and optionally `item_model`
(`namespace:path`) and `custom_model_data` (`floats`, `strings`, `flags`, `colors` as `#RRGGBB`), so it can
match the resource pack.

Slots count from 0, left to right and top to bottom. A slot outside the menu, or one used twice (by the input,
content and buttons), is logged and the menu isn't loaded; stations using it are then not loaded either.
Arrows only show when there is a page in their direction, and `back` only when the item has several categories.
