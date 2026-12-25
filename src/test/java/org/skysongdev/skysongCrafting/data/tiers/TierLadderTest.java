package org.skysongdev.skysongCrafting.data.tiers;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.recipe.assembly.BudgetParser;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class TierLadderTest {
    private static final List<String> LEVELS = List.of("unskilled", "novice", "competent", "journeyman", "expert");
    private static final BudgetParser.SkillLookup SKILLS = new BudgetParser.SkillLookup(
            written -> Set.of("cooking", "cook").contains(written.toLowerCase()) ? Optional.of("cooking") : Optional.empty(),
            written -> LEVELS.stream().filter(l -> l.equalsIgnoreCase(written)).findFirst());
    private static final Map<String, List<String>> TAGS = Map.of(
            "novice_ingredients", List.of("Trout", "carrot"),
            "expert_ingredients", List.of("saffron"));
    private final List<String> warnings = new ArrayList<>();

    private TierLadder parse(String yaml) {
        return TierLadderParser.parse("cooking_ingredients", YamlConfiguration.loadConfiguration(new StringReader(yaml)), SKILLS,
                LEVELS, TAGS, tag -> tag.equals("ingredient_tier"), warnings::add);
    }

    private static TierCheck.Input input(String id) {
        return new TierCheck.Input(id, id, tag -> null);
    }

    private List<String> check(TierLadder ladder, String playerLevel, TierCheck.Input... inputs) {
        return TierCheck.failures(List.of(ladder), List.of(inputs), LEVELS, skill -> playerLevel,
                level -> level.substring(0, 1).toUpperCase() + level.substring(1), skill -> "Cooking");
    }

    @Test
    void tiersAreSortedBySkillLevelAndTheLowestListingCounts() {
        TierLadder ladder = parse("""
                skill: cook
                tiers:
                  Expert: ["#expert_ingredients", "carrot"]
                  novice: ["#novice_ingredients"]
                """);
        assertNotNull(ladder, warnings::toString);
        assertEquals("cooking", ladder.skillId());
        assertEquals(List.of("novice", "expert"), ladder.levels());
        assertEquals(Optional.of("novice"), ladder.listedTier("TROUT"));
        assertEquals(Optional.of("novice"), ladder.listedTier("carrot"));
        assertEquals(Optional.of("expert"), ladder.listedTier("saffron"));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("'carrot'")), warnings::toString);
    }

    @Test
    void playersBelowATierAreRefusedNamingTheItemAndLevel() {
        TierLadder ladder = parse("""
                skill: cooking
                tiers:
                  novice: ["trout"]
                  expert: ["saffron"]
                """);
        assertEquals(List.of(), check(ladder, "expert", input("trout"), input("saffron")));
        assertEquals(List.of("saffron needs Expert Cooking"), check(ladder, "journeyman", input("trout"), input("saffron")));
        assertEquals(List.of("trout needs Novice Cooking", "saffron needs Expert Cooking"),
                check(ladder, null, input("trout"), input("saffron")), "no character: every tier refused");
        assertEquals(List.of(), check(ladder, "unskilled", input("salt")), "unlisted allowed by default");
    }

    @Test
    void unlistedDenyRefusesItemsNoTierLists() {
        TierLadder ladder = parse("""
                skill: cooking
                unlisted: deny
                tiers:
                  novice: ["trout"]
                """);
        assertEquals(List.of("salt has no Cooking tier"), check(ladder, "expert", input("salt")));
    }

    @Test
    void tagSourcedLaddersReadEachItemsLevel() {
        TierLadder ladder = parse("""
                skill: cooking
                source: tag:ingredient_tier
                unlisted: deny
                """);
        assertNotNull(ladder, warnings::toString);
        Function<String, String> expert = tag -> tag.equals("ingredient_tier") ? "Expert" : null;
        Function<String, String> bogus = tag -> "grandmaster";
        assertEquals(List.of("saffron needs Expert Cooking"),
                check(ladder, "novice", new TierCheck.Input("saffron", "saffron", expert)));
        assertEquals(List.of(), check(ladder, "expert", new TierCheck.Input("saffron", "saffron", expert)));
        assertEquals(List.of("salt has no Cooking tier"), check(ladder, "expert", input("salt")));
        assertEquals(List.of("odd has an unknown Cooking tier 'grandmaster'"),
                check(ladder, "expert", new TierCheck.Input("odd", "odd", bogus)));
    }

    @Test
    void malformedLaddersAreNotLoaded() {
        assertNull(parse("tiers:\n  novice: [trout]\n"), "missing skill");
        assertNull(parse("skill: baking\ntiers:\n  novice: [trout]\n"), "unknown skill");
        assertNull(parse("skill: cooking\ntiers:\n  master: [trout]\n"), "unknown level");
        assertNull(parse("skill: cooking\ntiers:\n  novice: ['#nope']\n"), "unknown tag");
        assertNull(parse("skill: cooking\nunlisted: maybe\ntiers:\n  novice: [trout]\n"), "bad unlisted");
        assertNull(parse("skill: cooking\nsource: tag:unregistered\n"), "unregistered source tag");
        assertNull(parse("skill: cooking\n"), "nothing to decide tiers");
        assertEquals(7, warnings.size(), warnings::toString);
        assertTrue(warnings.stream().allMatch(w -> w.startsWith("Tier ladder tiers/cooking_ingredients: ")));
    }
}
