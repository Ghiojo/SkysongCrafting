package org.skysongdev.skysongCrafting.data.tags;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class IngredientTagsTest {
    private final List<String> warnings = new ArrayList<>();

    private Map<String, ArrayList<String>> resolve(Map<String, List<String>> raw) {
        return IngredientTags.resolve(raw, warnings::add);
    }

    @Test
    void plainTagsAreUnchanged() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        raw.put("dyes", List.of("red_dye", "blue_dye"));
        assertEquals(List.of("red_dye", "blue_dye"), resolve(raw).get("dyes"));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void tagsInsideTagsAreFollowedThroughSeveralLevels() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        raw.put("cooking_ingredients", List.of("#unskilled_ingredients", "#advanced", "salt"));
        raw.put("advanced", List.of("#novice_ingredients", "saffron"));
        raw.put("unskilled_ingredients", List.of("carrot", "onion"));
        raw.put("novice_ingredients", List.of("trout", "carrot"));
        Map<String, ArrayList<String>> resolved = resolve(raw);
        assertEquals(List.of("carrot", "onion", "trout", "saffron", "salt"), resolved.get("cooking_ingredients"),
                "first position kept, each item once");
        assertEquals(List.of("trout", "carrot", "saffron"), resolved.get("advanced"));
        assertTrue(warnings.isEmpty(), warnings::toString);
    }

    @Test
    void loopsAreCutAndNamed() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        raw.put("a", List.of("#b", "apple"));
        raw.put("b", List.of("#a", "banana"));
        raw.put("self", List.of("#self", "x"));
        Map<String, ArrayList<String>> resolved = resolve(raw);
        assertEquals(List.of("banana", "apple"), resolved.get("a"));
        assertEquals(List.of("apple", "banana"), resolved.get("b"));
        assertEquals(List.of("x"), resolved.get("self"));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("a -> b -> a")), warnings::toString);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("self -> self")), warnings::toString);
    }

    @Test
    void unknownTagsAreDroppedWithAWarning() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        raw.put("a", List.of("#missing", "apple", " "));
        assertEquals(List.of("apple"), resolve(raw).get("a"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("#missing"));
    }
}
