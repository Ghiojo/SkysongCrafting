package org.skysongdev.skysongCrafting.data.tags;

import org.skysongdev.skysongCrafting.api.RecipeInfo;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * One load's recipes as the public API sees them (one entry per recipe file, not one per ingredient
 * combination like the matching maps) and the tag vocabulary that goes with them. Immutable; a load
 * builds a new one with {@link Builder} and swaps it in with {@link #publish(RecipeCatalog)}.
 */
public final class RecipeCatalog {
    private static volatile RecipeCatalog current = new Builder(RecipeTagIndex.EMPTY).build();

    private final Map<String, RecipeInfo> recipes;
    private final List<RecipeInfo> sorted;
    private final RecipeTagIndex tagIndex;
    private final Set<String> knownTags;

    private RecipeCatalog(Map<String, RecipeInfo> recipes, RecipeTagIndex tagIndex, Set<String> knownTags) {
        this.recipes = Collections.unmodifiableMap(recipes);
        this.sorted = List.copyOf(recipes.values());
        this.tagIndex = tagIndex;
        this.knownTags = Collections.unmodifiableSortedSet(new TreeSet<>(knownTags));
    }

    /** @return the catalog of the last finished load */
    public static RecipeCatalog current() {
        return current;
    }

    /** Makes a finished load visible to the API. */
    public static void publish(RecipeCatalog catalog) {
        current = catalog;
    }

    /** @return recipe id -> info, sorted by id */
    public Map<String, RecipeInfo> recipes() {
        return recipes;
    }

    /** @return every recipe, sorted by id */
    public List<RecipeInfo> sorted() {
        return sorted;
    }

    public RecipeTagIndex tagIndex() {
        return tagIndex;
    }

    /** @return every tag used on a recipe, on an output entry or in recipe_tags.yml; sorted */
    public Set<String> knownTags() {
        return knownTags;
    }

    /** Collects one load. Not thread-safe; loads run on the main thread. */
    public static final class Builder {
        private final RecipeTagIndex tagIndex;
        private final TreeMap<String, RecipeInfo> recipes = new TreeMap<>();
        private final Set<String> knownTags = new TreeSet<>();

        public Builder(RecipeTagIndex tagIndex) {
            this.tagIndex = tagIndex;
            knownTags.addAll(tagIndex.mentionedTags());
        }

        public RecipeTagIndex tagIndex() {
            return tagIndex;
        }

        /**
         * The tags a recipe ends up with: its own, those by_recipe gives its id, and every group above them.
         */
        public Set<String> recipeTags(String recipeId, Collection<String> ownTags) {
            Set<String> base = new TreeSet<>(ownTags);
            base.addAll(tagIndex.byRecipe(recipeId));
            return tagIndex.expand(base);
        }

        /** Notes tags seen on output entries, so {@code known()} lists them. */
        public void noteTags(Collection<String> tags) {
            knownTags.addAll(tags);
        }

        /**
         * Adds a loaded recipe. A second file with the same id (iron.yml next to iron.yaml) is warned about
         * and left out of the API; it still crafts.
         */
        public void add(RecipeInfo info, Consumer<String> warn) {
            if (recipes.containsKey(info.id())) {
                warn.accept("Two recipe files have the id '" + info.id() + "' (same name with .yml and .yaml?). The API lists only the first.");
                return;
            }
            recipes.put(info.id(), info);
            knownTags.addAll(info.tags());
        }

        public RecipeCatalog build() {
            return new RecipeCatalog(new TreeMap<>(recipes), tagIndex, knownTags);
        }
    }
}
