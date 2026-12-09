package org.skysongdev.skysongCrafting.apiimpl;

import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.api.Recipes;
import org.skysongdev.skysongCrafting.data.tags.RecipeCatalog;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The {@link Recipes} service, reading the catalog of the last load. */
public final class RecipesImpl implements Recipes {
    private final Supplier<RecipeCatalog> catalog;

    /** Reads {@link RecipeCatalog#current()}. */
    public RecipesImpl() {
        this(RecipeCatalog::current);
    }

    RecipesImpl(Supplier<RecipeCatalog> catalog) {
        this.catalog = catalog;
    }

    @Override
    public Optional<RecipeInfo> byId(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(catalog.get().recipes().get(id));
    }

    @Override
    public List<RecipeInfo> all() {
        return catalog.get().sorted();
    }

    @Override
    public List<RecipeInfo> withTag(String tag) {
        Objects.requireNonNull(tag, "tag");
        return filter(recipe -> recipe.tags().contains(tag));
    }

    @Override
    public List<RecipeInfo> withAnyTag(Collection<String> tags) {
        Set<String> wanted = Set.copyOf(Objects.requireNonNull(tags, "tags"));
        return filter(recipe -> recipe.tags().stream().anyMatch(wanted::contains));
    }

    @Override
    public List<RecipeInfo> withAllTags(Collection<String> tags) {
        Set<String> wanted = Set.copyOf(Objects.requireNonNull(tags, "tags"));
        return filter(recipe -> recipe.tags().containsAll(wanted));
    }

    private List<RecipeInfo> filter(Predicate<RecipeInfo> test) {
        return catalog.get().sorted().stream().filter(test).toList();
    }
}
