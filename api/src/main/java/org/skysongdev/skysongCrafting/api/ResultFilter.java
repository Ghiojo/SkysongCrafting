package org.skysongdev.skysongCrafting.api;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;

/**
 * Which results of a craft a {@link YieldModifier} applies to.
 *
 * @since 1.2.0
 */
public sealed interface ResultFilter {
    /** @return a filter matching every result */
    static ResultFilter all() {
        return All.INSTANCE;
    }

    /**
     * @param tags output tags (expanded, so groups work)
     * @return a filter matching the results whose output entry has at least one of these tags. Composite
     *         results have no output tags, so they never match.
     * @throws IllegalArgumentException when no tag is given
     */
    static ResultFilter withOutputTag(String... tags) {
        return new WithOutputTag(Set.of(tags));
    }

    /**
     * @param tags output tags (expanded, so groups work)
     * @return a filter matching the results whose output entry has at least one of these tags
     * @throws IllegalArgumentException when no tag is given
     */
    static ResultFilter withOutputTag(Collection<String> tags) {
        return new WithOutputTag(Set.copyOf(tags));
    }

    /**
     * @param index an entry's position in the output file's {@code output_items}, counted from 0
     * @return a filter matching the results made from that entry
     * @throws IllegalArgumentException when the index is negative
     */
    static ResultFilter entry(int index) {
        return new Entry(index);
    }

    /**
     * @param result a result of the craft
     * @return whether this filter selects it
     */
    default boolean matches(YieldResult result) {
        return matches(result.outputTags(), result.entryIndex());
    }

    /**
     * @param outputTags a result's output tags, expanded
     * @param entryIndex a result's entry index, or {@code -1} for a composite result
     * @return whether this filter selects a result with these
     */
    boolean matches(Set<String> outputTags, int entryIndex);

    /** Every result. */
    enum All implements ResultFilter {
        /** The only instance. */
        INSTANCE;

        @Override
        public boolean matches(Set<String> outputTags, int entryIndex) {
            return true;
        }
    }

    /**
     * Results having at least one of these output tags.
     *
     * @param tags the output tags; not empty
     */
    record WithOutputTag(Set<String> tags) implements ResultFilter {
        public WithOutputTag {
            tags = Set.copyOf(Objects.requireNonNull(tags, "tags"));
            if (tags.isEmpty()) throw new IllegalArgumentException("withOutputTag needs at least one tag");
        }

        @Override
        public boolean matches(Set<String> outputTags, int entryIndex) {
            for (String tag : tags) if (outputTags.contains(tag)) return true;
            return false;
        }
    }

    /**
     * Results made from one output entry.
     *
     * @param index the entry's position in {@code output_items}, from 0
     */
    record Entry(int index) implements ResultFilter {
        public Entry {
            if (index < 0) throw new IllegalArgumentException("entry index must be 0 or more, got " + index);
        }

        @Override
        public boolean matches(Set<String> outputTags, int entryIndex) {
            return entryIndex == index;
        }
    }
}
