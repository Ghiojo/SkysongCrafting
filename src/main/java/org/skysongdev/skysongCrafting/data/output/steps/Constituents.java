package org.skysongdev.skysongCrafting.data.output.steps;

import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Which crafting ids the {@code constituents} step lists (pure, so it can be tested). */
public final class Constituents {
    /** Which inputs count. */
    public enum From {
        /** Inputs the craft uses up: not {@code ^N} (charges) or {@code !keep} ones. */
        CONSUMED,
        /** Every marked input. */
        ALL,
        /** What a variant option's cost used up (a platter, a dye), instead of the inputs. */
        COSTS
    }

    /** What an input that has constituents of its own adds. */
    public enum Nested {
        /** Its constituents, so a dish made with a sauce lists what the sauce was made of. */
        FLATTEN,
        /** Its own crafting id. */
        KEEP
    }

    /**
     * One marked input.
     *
     * @param constituents the input's own constituents tag; empty when it has none
     */
    public record Input(String craftingId, String role, ConsumptionRule rule, List<String> constituents) {}

    private Constituents() {}

    /**
     * @param roles only inputs these assembly roles took (ignoring case); empty for every input
     * @return the ids in marked order, each once per input (so two carrots list carrot twice)
     */
    public static List<String> list(List<Input> inputs, From from, Nested nested, Set<String> roles) {
        Set<String> wanted = new java.util.HashSet<>();
        for (String role : roles) wanted.add(role.toLowerCase(Locale.ROOT));
        List<String> ids = new ArrayList<>();
        for (Input input : inputs) {
            if (!wanted.isEmpty() && (input.role() == null || !wanted.contains(input.role().toLowerCase(Locale.ROOT)))) continue;
            if (from == From.CONSUMED && input.rule() != null && input.rule().getKind() != ConsumptionRule.Kind.CONSUME) continue;
            if (nested == Nested.FLATTEN && input.constituents() != null && !input.constituents().isEmpty()) {
                ids.addAll(input.constituents());
                continue;
            }
            if (input.craftingId() == null || input.craftingId().isBlank()) continue;
            ids.add(input.craftingId().toLowerCase(Locale.ROOT));
        }
        return ids;
    }
}
