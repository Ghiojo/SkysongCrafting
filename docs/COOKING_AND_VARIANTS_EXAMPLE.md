# Worked example: cooking and a finishing bench

These files set up cooking (assembly recipes) and a smith's finishing bench (a variant station) end to end.
Everything outside `plugins/SkysongCrafting/` (the SkysongItems tags and items) is configured in SkysongItems
as usual; it is shown only so the example is complete. Nothing here is cooking-specific Java: the same keys
build any profession.

## Cooking

**SkysongItems** (its own `config.yml`): the tags ingredients and dishes carry.

```yaml
tags:
  meal_space:   { type: int }                              # on ingredients that cost more than 1
  food_effects: { type: string_array, distinct: true }     # on ingredients and dishes
```

**Ingredient lists** (`tags/`, tags may list other tags):

```yaml
# tags/cooking_ingredients.yaml - everything a cooking table accepts
tag_id: "cooking_ingredients"
items: ["#novice_ingredients", "#expert_ingredients"]
```
```yaml
# tags/novice_ingredients.yaml
tag_id: "novice_ingredients"
items: ["carrot", "wild_garlic", "river_trout"]
```
```yaml
# tags/expert_ingredients.yaml
tag_id: "expert_ingredients"
items: ["saffron"]
```
```yaml
# tags/bowls.yaml
tag_id: "bowls"
items: ["wooden_bowl"]
```

**Tiers** (`tiers/cooking_ingredients.yml`): which cooking level each ingredient needs.

```yaml
skill: cooking
tiers:
  novice: ["#novice_ingredients"]
  expert: ["#expert_ingredients"]
```

**The recipe** (`recipes/assembly/stew.yml`): a bowl and 1 to 5 different ingredients, meal space by level.

```yaml
recipe_type: "ASSEMBLY"
icon: "BOWL"
table_type: "cooking_table"
name: "<gold>Stew"
output: "composite:stew"
tiers: ["cooking_ingredients"]
inputs:
  vessel:
    accepts: ["#bowls"]
    count: 1
  ingredients:
    accepts: ["#cooking_ingredients"]
    count: 1-5
    distinct: true
budgets:
  meal_space:
    name: "Meal space"
    roles: [ingredients]
    cost: "tag:meal_space"
    default_cost: 1
    capacity:
      skill: cooking
      by_level: { unskilled: 1, novice: 2, competent: 3, journeyman: 4, expert: 5 }
```

**The dish** (`output/composite/stew.yml`): a generic stew carrying every ingredient's effects and what went in.

```yaml
steps:
  - type: fetch
    fetch_type: generated
    fetch_id: dishes/stew
  - type: tag
    operation: set
    tag_id: food_effects
    values: ["role:ingredients:*;tag:food_effects"]     # gathered from every ingredient
  - type: lore
    operation: set
    lines: ["<gray>Meal space used: {budget:meal_space;used}"]
  - type: constituents                                    # carrot, wild_garlic, river_trout...
    roles: [ingredients]
  - type: save
```

**What the player sees.** A Competent cook (capacity 3) puts in a bowl, a carrot, wild garlic and river trout,
costing 1 + 1 + 1. The button is green with `Meal space: 3 / 3`. Adding saffron turns it yellow with
`Saffron needs Expert Cooking` and `Meal space 4 / 3`.

## Finishing bench

**The station** (`workstations.yml`):

```yaml
finishing_bench:
  name: "Finishing Bench"
  icon: "SMITHING_TABLE"
  gui_layout: "VARIANT"
  menu: variant_default
```

**The looks** (`variants/sword_parts.yml`): its `table_type` puts it on the bench, and two categories make the
bench open on a category page.

```yaml
table_type: finishing_bench
accepts: ["#swords"]
categories:
  blade:
    name: "<gray>Blade"
    icon: IRON_SWORD
    options:
      straight:
        name: "Straight"
        cmd: { string: { 1: "straight" } }
        current_when: "pivot;cmd:string:1 == straight"
      curved:
        name: "Curved"
        skill_requirements: ["metalworking:competent"]
        cmd: { string: { 1: "curved" } }
        current_when: "pivot;cmd:string:1 == curved"
        cost:
          items: ["steel_ingot"]
          lore: ["<gray>Costs: <white>1 Steel Ingot"]
  handle:
    name: "<gold>Handle"
    icon: STICK
    options:
      oak:    { name: "Oak",    cmd: { string: { 2: "oak" } } }
      leather_wrap:
        name: "<gold>Leather wrap"
        cmd:
          string: { 2: "leather_wrap" }
          color:  { 1: "{color}" }
        color:
          input: [hex, dye]
          default: "#6B4A2B"
          dye: { accepts: ["#dyes"], tag: dye_color, mode: set }
        steps:
          - type: constituents          # the dye joins the sword's list
            from: costs
            operation: add
```

The menu is the shipped `menus/variant_default.yml`: the sword at slot 10, 20 looks per page, back at 45, and
the page indicator at 50 between the arrows at 49 and 51.
