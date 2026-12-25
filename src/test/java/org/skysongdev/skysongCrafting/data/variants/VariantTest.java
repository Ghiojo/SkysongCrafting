package org.skysongdev.skysongCrafting.data.variants;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** Variant sets, merging and costs. No ItemStacks or server. */
class VariantTest {
    private static final Map<String, List<String>> TAGS = Map.of("dyes", List.of("red_dye", "Blue_Dye"), "example_tag", List.of("item1", "item2"));
    private static final Function<String, SkillRequirement> NO_SKILLS = entry -> {
        throw new IllegalArgumentException("invalid skill requirement '" + entry + "'");
    };
    private final List<String> warnings = new ArrayList<>();

    private VariantSet parse(String id, String yaml) {
        return VariantSetParser.parse(id, YamlConfiguration.loadConfiguration(new StringReader(yaml)), TAGS, NO_SKILLS,
                Set.of("PAPER", "STICK", "IRON_SWORD")::contains, warnings::add);
    }

    private static final String SWORD = """
            accepts: ["iron_sword", "#example_tag"]
            categories:
              blade:
                name: "<gray>Blade"
                icon: IRON_SWORD
                options:
                  straight: { name: "Straight", cmd: { string: { 1: "straight" } }, current_when: "pivot;cmd:string:1 == straight" }
                  curved:
                    name: "Curved"
                    model: "skysong:curved_blade"
                    cmd: { string: { 1: "curved" }, float: { 0: 2 } }
                    cost: { items: ["steel_ingot*2", "#dyes^1", "hammer!keep"], lore: ["<gray>Costs"] }
                  broken: { name: "Broken" }
                  bad_skill: { name: "Bad", cmd: { string: { 1: "x" } }, skill_requirements: ["nope:never"] }
              handle:
                icon: STICK
                options:
                  oak: { cmd: { string: { 2: "oak" } } }
            """;

    @Test
    void setsLoadWithShortcutsCompiledAndBrokenOptionsSkipped() {
        VariantSet set = parse("sword_parts", SWORD);
        assertNotNull(set, warnings::toString);
        assertTrue(set.accepts("IRON_SWORD"));
        assertTrue(set.accepts("item2"));
        assertFalse(set.accepts("stick"));
        assertEquals(2, set.categories().size());
        VariantCategory blade = set.categories().get(0);
        assertEquals(List.of("straight", "curved"), blade.options().stream().map(VariantOption::id).toList());
        VariantOption straight = blade.options().get(0);
        assertEquals(List.of("fetch", "cmd"), straight.steps().stream().map(s -> s.getType()).toList());
        assertNotNull(straight.currentWhen());
        assertEquals("marked:0", straight.currentWhen().getItem());
        assertEquals("cmd:string:1", straight.currentWhen().getCheck());
        assertEquals("straight", straight.currentWhen().getValue());
        VariantOption curved = blade.options().get(1);
        assertEquals(List.of("fetch", "cmd", "cmd", "model"), curved.steps().stream().map(s -> s.getType()).toList());
        assertEquals(3, curved.costs().size());
        CostEntry steel = curved.costs().get(0);
        assertEquals("steel_ingot", steel.ingredient());
        assertEquals(2, steel.amount());
        CostEntry dye = curved.costs().get(1);
        assertEquals("#dyes^1", dye.ingredient());
        assertEquals(Set.of("red_dye", "blue_dye"), dye.ids());
        assertEquals(ConsumptionRule.charges(1), dye.rule());
        assertEquals(ConsumptionRule.KEEP_ITEM, curved.costs().get(2).rule());
        assertEquals("handle", set.categories().get(1).name(), "name defaults to the id");
        assertEquals(2, warnings.size(), warnings::toString);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("'broken'") && w.contains("changes nothing")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("'bad_skill'") && w.contains("nope:never")));
    }

    @Test
    void brokenSetsAreNotLoaded() {
        assertNull(parse("a", "categories: { c: { options: { o: { cmd: { string: { 0: x } } } } } }\n"), "no accepts");
        assertNull(parse("b", "accepts: ['#missing']\ncategories: { c: { options: { o: { cmd: { string: { 0: x } } } } } }\n"), "unknown tag");
        assertNull(parse("c", "accepts: [x]\n"), "no categories");
        assertNull(parse("d", "accepts: [x]\ncategories: { c: { icon: DIAMOND, options: { o: { cmd: { string: { 0: x } } } } } }\n"), "only category has a bad icon");
        assertNull(parse("e", "accepts: [x]\ncategories: { c: { options: { o: { current_when: 'pivot;tag:x', cmd: { string: { 0: x } } } } } }\n"), "bad current_when");
        assertTrue(warnings.stream().anyMatch(w -> w.startsWith("Variant set variants/a: needs 'accepts'")), warnings::toString);
    }

    @Test
    void theExampleFileLoads() throws IOException {
        try (Reader reader = new InputStreamReader(getClass().getResourceAsStream("/variants/example_variants.yml"), StandardCharsets.UTF_8)) {
            VariantSet set = VariantSetParser.parse("example_variants", YamlConfiguration.loadConfiguration(reader), TAGS, NO_SKILLS,
                    Set.of("PAPER")::contains, warnings::add);
            assertNotNull(set, warnings::toString);
            assertTrue(warnings.isEmpty(), warnings::toString);
            assertEquals(2, set.categories().get(0).options().size());
        }
    }

    @Test
    void categoriesMergeByIdInStationOrder() {
        VariantSet swords = parse("swords", SWORD);
        VariantSet woods = parse("woods", """
                accepts: [iron_sword]
                categories:
                  handle:
                    name: "Wood"
                    options:
                      spruce: { cmd: { string: { 2: "spruce" } } }
                  gem:
                    show_locked: false
                    options:
                      ruby: { cmd: { string: { 3: "ruby" } } }
                """);
        List<VariantMenu.Category> merged = VariantMenu.categories(List.of(swords, woods));
        assertEquals(List.of("blade", "handle", "gem"), merged.stream().map(VariantMenu.Category::id).toList());
        VariantMenu.Category handle = merged.get(1);
        assertEquals("handle", handle.name(), "named after the first set's category");
        assertEquals(List.of("oak", "spruce"), handle.entries().stream().map(e -> e.option().id()).toList());
        assertEquals("woods", handle.entries().get(1).setId());
        assertFalse(merged.get(2).entries().get(0).showLocked());
        assertTrue(VariantMenu.categories(List.of()).isEmpty());
    }

    @Test
    void currentWhenIsSplit() {
        assertArrayEquals(new String[]{"cmd:string:0", "==", "rustic"}, VariantMenu.splitCondition("pivot;cmd:string:0 == rustic"));
        assertArrayEquals(new String[]{"tag:quality", ">=", "2"}, VariantMenu.splitCondition(" marked:0;tag:quality>=2 "));
        assertThrows(IllegalArgumentException.class, () -> VariantMenu.splitCondition("marked:1;tag:x == 1"));
        assertThrows(IllegalArgumentException.class, () -> VariantMenu.splitCondition("pivot;tag:x =="));
    }

    // ---- costs ----

    private static CostEntry cost(String written) {
        return VariantSetParser.parseCost(written, TAGS);
    }

    @Test
    void costsArePaidFromSeveralStacksAndNotCountedTwice() {
        List<CostPlanner.Stack> inv = List.of(
                new CostPlanner.Stack(0, "steel_ingot", 1, -1),
                new CostPlanner.Stack(5, "steel_ingot", 3, -1),
                new CostPlanner.Stack(7, "red_dye", 1, 2),
                new CostPlanner.Stack(8, "hammer", 1, -1));
        CostPlanner.Plan plan = CostPlanner.plan(List.of(cost("steel_ingot*2"), cost("#dyes^1"), cost("hammer!keep")), inv);
        assertTrue(plan.affordable(), plan.missing()::toString);
        assertEquals(List.of(new CostPlanner.Take(0, 1, 0), new CostPlanner.Take(5, 1, 0), new CostPlanner.Take(7, 0, 1)), plan.takes());

        CostPlanner.Plan twice = CostPlanner.plan(List.of(cost("steel_ingot*3"), cost("steel_ingot*2")), inv);
        assertEquals(List.of("steel_ingot*2"), twice.missing(), "the first entry used 3 of the 4");
        assertEquals(2, twice.takes().size());
    }

    @Test
    void missingItemsAndChargesAreReported() {
        List<CostPlanner.Stack> inv = List.of(new CostPlanner.Stack(0, "red_dye", 1, 0), new CostPlanner.Stack(1, "hammer", 1, -1));
        CostPlanner.Plan plan = CostPlanner.plan(List.of(cost("#dyes^1"), cost("hammer!keep"), cost("hammer!keep"), cost("gold*1")), inv);
        assertEquals(List.of("#dyes^1", "hammer!keep", "gold*1"), plan.missing());
        assertTrue(plan.takes().isEmpty(), "!keep takes nothing");
        assertTrue(CostPlanner.plan(List.of(), inv).affordable());
        assertThrows(IllegalArgumentException.class, () -> cost("gold*0"));
        assertThrows(IllegalArgumentException.class, () -> cost("#nope"));
    }

    // ---- colour options ----

    @Test
    void hexCodesAreReadAsPlayersTypeThem() {
        assertEquals(0x6B4A2B, ColorText.parse("#6B4A2B"));
        assertEquals(0x6B4A2B, ColorText.parse(" 6b4a2b "));
        assertEquals(-1, ColorText.parse("#6B4A2"));
        assertEquals(-1, ColorText.parse("#GGGGGG"));
        assertEquals(-1, ColorText.parse(null));
        assertEquals("#06B4A2", ColorText.hex(0x06B4A2));
        assertTrue(ColorText.allowed(5, List.of()));
        assertFalse(ColorText.allowed(5, List.of(6)));
        assertEquals(Map.of("color", String.valueOf(0xFF0000), "color_hex", "#FF0000"), ColorText.variables(0xFF0000));
    }

    @Test
    void colourOptionsLoad() {
        VariantSet set = parse("handles", """
                accepts: [iron_sword]
                categories:
                  handle:
                    options:
                      wrap:
                        cmd: { color: { 1: "{color}" } }
                        color:
                          input: [hex, dye]
                          default: "#6B4A2B"
                          hex: { palette: ["#FF0000", "00ff00"] }
                          dye: { accepts: ["#dyes", "dye_pot^1"], mode: blend, current: "pivot;cmd:color:1" }
                      plain:
                        cmd: { color: { 1: "{color}" } }
                        color: { input: hex }
                """);
        assertNotNull(set, warnings::toString);
        ColorSpec wrap = set.categories().get(0).options().get(0).color();
        assertEquals(Set.of(ColorSpec.Input.HEX, ColorSpec.Input.DYE), wrap.inputs());
        assertEquals(0x6B4A2B, wrap.defaultColor());
        assertEquals(List.of(0xFF0000, 0x00FF00), wrap.palette());
        assertTrue(wrap.blend());
        assertEquals("dye_color", wrap.dyeTag());
        assertNotNull(wrap.dyeFor("RED_DYE"));
        assertEquals(ConsumptionRule.charges(1), wrap.dyeFor("dye_pot").rule());
        assertNull(wrap.dyeFor("stick"));
        ColorSpec plain = set.categories().get(0).options().get(1).color();
        assertEquals(0xFFFFFF, plain.defaultColor());
        assertFalse(plain.blend());
        assertNull(set.categories().get(0).options().get(1).currentWhen());
    }

    @Test
    void brokenColourOptionsAreSkipped() {
        String base = "accepts: [x]\ncategories:\n  c:\n    options:\n      ok: { cmd: { string: { 0: x } } }\n      bad:\n        cmd: { color: { 0: \"{color}\" } }\n        color: ";
        for (String color : List.of("{ input: [paint] }", "{ input: [] }", "{ input: hex, default: red }",
                "{ input: hex, hex: { palette: [\"#12\"] } }", "{ input: dye }", "{ input: dye, dye: { accepts: [\"red_dye*2\"] } }",
                "{ input: dye, dye: { accepts: [red_dye], mode: blend } }", "{ input: dye, dye: { accepts: [red_dye], mode: paint } }")) {
            warnings.clear();
            VariantSet set = parse("colours", base + color + "\n");
            assertNotNull(set, color);
            assertEquals(1, set.categories().get(0).options().size(), color);
            assertEquals(1, warnings.size(), color + " " + warnings);
            assertTrue(warnings.get(0).contains("'bad'"), warnings::toString);
        }
    }
}
