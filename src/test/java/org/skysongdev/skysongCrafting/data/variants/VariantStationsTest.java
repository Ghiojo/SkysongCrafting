package org.skysongdev.skysongCrafting.data.variants;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** Which sets a variant station offers: table_type in the set file, variant_sets on the station. No server. */
class VariantStationsTest {
    private static final Function<String, SkillRequirement> NO_SKILLS = entry -> {
        throw new IllegalArgumentException("invalid skill requirement '" + entry + "'");
    };
    private final List<String> warnings = new ArrayList<>();

    private VariantSet parse(String id, String head) {
        String yaml = head + """

                accepts: ["iron_sword"]
                categories:
                  style:
                    icon: PAPER
                    options:
                      plain: { cmd: { string: { 0: "plain" } } }
                """;
        return VariantSetParser.parse(id, YamlConfiguration.loadConfiguration(new StringReader(yaml)), Map.of(), NO_SKILLS,
                Set.of("PAPER")::contains, warnings::add);
    }

    private Map<String, VariantSet> loaded(VariantSet... sets) {
        Map<String, VariantSet> map = new LinkedHashMap<>();
        for (VariantSet set : sets) map.put(set.id(), set);
        return map;
    }

    private static List<String> ids(List<VariantSet> sets) {
        return sets.stream().map(VariantSet::id).toList();
    }

    @Test
    void tableTypeReadsLikeRecipes() {
        assertEquals(List.of("shieldsmith"), parse("a", "table_type: shieldsmith").tableTypes());
        assertEquals(List.of("shieldsmith", "Finishing_Bench"), parse("b", "table_type: [shieldsmith, Finishing_Bench]").tableTypes());
        assertEquals(List.of("ANY"), parse("c", "table_type: [shieldsmith, any]").tableTypes());
        assertEquals(List.of(), parse("d", "").tableTypes());
        assertEquals(0, parse("d", "").order());
        assertEquals(-3, parse("e", "order: -3").order());
        assertTrue(warnings.isEmpty(), warnings::toString);
        assertTrue(parse("f", "table_type: Finishing_Bench").choosesStation("finishing_bench"));
        assertTrue(parse("g", "table_type: ANY").choosesStation("anything"));
        assertFalse(parse("h", "").choosesStation("finishing_bench"));
    }

    @Test
    void badOrderSkipsTheSet() {
        assertNull(parse("x", "order: first"));
        assertTrue(warnings.get(0).contains("'order' must be a whole number"), warnings::toString);
    }

    @Test
    void setsChooseTheirStationAndVariantSetsOnlyAdds() {
        Map<String, VariantSet> sets = loaded(
                parse("a_woods", "table_type: finishing_bench"),
                parse("b_any", "table_type: ANY"),
                parse("c_other", "table_type: tailor"),
                parse("d_plain", ""));
        assertEquals(List.of("a_woods", "b_any"), ids(VariantStations.setsFor("finishing_bench", List.of(), sets, warnings::add)));
        // variant_sets adds sets the files didn't choose, and can't drop or reorder those that chose the station.
        assertEquals(List.of("a_woods", "b_any", "d_plain", "c_other"),
                ids(VariantStations.setsFor("finishing_bench", List.of("d_plain", "c_other", "a_woods"), sets, warnings::add)));
        assertTrue(warnings.isEmpty(), warnings::toString);
        VariantStations.setsFor("finishing_bench", List.of("missing"), sets, warnings::add);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("'missing'"));
    }

    @Test
    void oldStationsKeepTheirListedOrder() {
        Map<String, VariantSet> sets = loaded(parse("a", ""), parse("b", ""), parse("c", ""));
        assertEquals(List.of("c", "a"), ids(VariantStations.setsFor("bench", List.of("c", "a"), sets, warnings::add)));
    }

    @Test
    void orderWinsOverEverything() {
        Map<String, VariantSet> sets = loaded(
                parse("a", "table_type: bench\norder: 5"),
                parse("b", "table_type: bench"),
                parse("c", "order: -1"));
        assertEquals(List.of("c", "b", "a"), ids(VariantStations.setsFor("bench", List.of("c"), sets, warnings::add)));
    }

    @Test
    void setsNoStationShowsAreReported() {
        List<VariantSet> sets = List.of(
                parse("shown", "table_type: bench"),
                parse("typo", "table_type: bnech"),
                parse("crafting", "table_type: farmer"),
                parse("forgotten", ""));
        VariantStations.checkSets(sets, List.of("bench"), List.of("farmer"), Set.of("shown"), warnings::add);
        String all = String.join("\n", warnings);
        assertFalse(all.contains("variants/shown"), all);
        assertTrue(all.contains("variants/typo: table_type 'bnech' isn't a loaded workstation"), all);
        assertTrue(all.contains("variants/crafting: table_type 'farmer' isn't a VARIANT station"), all);
        assertTrue(all.contains("variants/forgotten: no VARIANT station offers it"), all);
    }
}
