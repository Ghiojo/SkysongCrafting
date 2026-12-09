package org.skysongdev.skysongCrafting.apiimpl;

import org.skysongdev.skysongCrafting.api.RecipeTags;
import org.skysongdev.skysongCrafting.data.tags.RecipeCatalog;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/** The {@link RecipeTags} service, reading the catalog of the last load. */
public final class RecipeTagsImpl implements RecipeTags {
    private final Supplier<RecipeCatalog> catalog;

    /** Reads {@link RecipeCatalog#current()}. */
    public RecipeTagsImpl() {
        this(RecipeCatalog::current);
    }

    RecipeTagsImpl(Supplier<RecipeCatalog> catalog) {
        this.catalog = catalog;
    }

    @Override
    public Set<String> known() {
        return catalog.get().knownTags();
    }

    @Override
    public Map<String, Set<String>> groups() {
        return catalog.get().tagIndex().groups();
    }

    @Override
    public Set<String> expand(String tag) {
        Objects.requireNonNull(tag, "tag");
        return catalog.get().tagIndex().expand(List.of(tag));
    }

    @Override
    public Set<String> members(String group) {
        Objects.requireNonNull(group, "group");
        return catalog.get().tagIndex().members(group);
    }
}
