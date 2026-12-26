package org.skysongdev.skysongCrafting.api;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * A SkysongCrafting recipe as other plugins see it.
 *
 * <p>Recipe tags are labels staff put on recipes ({@code recipe_tags:} in the recipe file, and
 * {@code recipe_tags.yml}). SkysongCrafting gives them no meaning of its own: other plugins decide what
 * a tag means, for example by changing how much a craft makes. They are not the
 * {@code #tag} ingredient tags of recipe patterns, nor SkysongItems' item tags. See {@link RecipeTags}
 * for the syntax and for groups.
 *
 * @param id                the recipe file's path under {@code recipes/}, '/'-joined and without its
 *                          extension, such as {@code shaped/iron_sword}. It is the stable way to tell
 *                          recipes apart: it only changes when the file is renamed or moved.
 * @param name              the recipe's {@code name} as written in its file, in MiniMessage format, such as
 *                          {@code <gold>Iron Sword}. For display only; two recipes can share a name.
 * @param tableType         the first workstation type the recipe can be crafted on ({@code table_type}, a key
 *                          in {@code workstations.yml}), or {@code ANY}. A recipe can list several since 1.5.0:
 *                          see {@link #tableTypes()} and {@link #allowsTable(String)}.
 * @param ownTags           the recipe tags written in the recipe file's {@code recipe_tags:} list, without the
 *                          ones {@code recipe_tags.yml} adds. Sorted and unmodifiable. Since 1.2.0.
 * @param tags              every recipe tag the recipe has: its own tags, the tags {@code recipe_tags.yml}'s
 *                          {@code by_recipe} gives its id, and every group that contains any of those,
 *                          followed through groups of groups. Sorted and unmodifiable; always contains
 *                          {@code ownTags}. Since 1.2.0.
 * @param skillRequirements the recipe's {@code skill_requirements}, in file order. Unmodifiable. Since 1.2.0.
 * @param type              the recipe's {@code recipe_type}, upper case: {@code SHAPED}, {@code SHAPELESS},
 *                          {@code SHAPED_MARKING}, {@code SHAPELESS_MARKING} or {@code ASSEMBLY}, or
 *                          {@value #BREW_TYPE} for a TheBrewingProject recipe in a {@link BrewCraftedEvent} (1.4.0);
 *                          {@code UNKNOWN} when built without one. Since 1.3.0.
 * @param tableTypes        every workstation type the recipe can be crafted on, in file order, starting with
 *                          {@code tableType}; {@code [ANY]} for any workstation. Unmodifiable. Since 1.5.0.
 * @since 1.1.0
 */
public record RecipeInfo(String id, String name, String tableType, Set<String> ownTags, Set<String> tags,
                         List<SkillRequirementInfo> skillRequirements, String type,
                         List<String> tableTypes) {
    /** {@link #type()} when a recipe was built without one. @since 1.3.0 */
    public static final String UNKNOWN_TYPE = "UNKNOWN";
    /** {@link #type()} of a TheBrewingProject recipe, as {@link BrewCraftedEvent} gives it. @since 1.4.0 */
    public static final String BREW_TYPE = "BREW";
    /** {@link #tableType()} of a TheBrewingProject recipe: brews are made in its cauldrons. @since 1.4.0 */
    public static final String BREWING_CAULDRON = "brewing_cauldron";
    /** What a TheBrewingProject recipe's {@link #id()} starts with, before the recipe name. @since 1.4.0 */
    public static final String BREW_ID_PREFIX = "brewing/";

    public RecipeInfo {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(tableType, "tableType");
        ownTags = sortedCopy(ownTags, "ownTags");
        TreeSet<String> allTags = new TreeSet<>(Objects.requireNonNull(tags, "tags"));
        allTags.addAll(ownTags);
        tags = sortedCopy(allTags, "tags");
        skillRequirements = List.copyOf(Objects.requireNonNull(skillRequirements, "skillRequirements"));
        Objects.requireNonNull(tableTypes, "tableTypes");
        tableTypes = tableTypes.isEmpty() ? List.of(tableType) : List.copyOf(tableTypes);
        if (!tableTypes.get(0).equals(tableType)) {
            throw new IllegalArgumentException("tableTypes must start with tableType '" + tableType + "', got " + tableTypes);
        }
    }

    /**
     * A recipe crafted on one workstation type. Kept so code built against API 1.3.0 and 1.4.0 still compiles and runs.
     */
    public RecipeInfo(String id, String name, String tableType, Set<String> ownTags, Set<String> tags,
                      List<SkillRequirementInfo> skillRequirements, String type) {
        this(id, name, tableType, ownTags, tags, skillRequirements, type, List.of(tableType));
    }

    /**
     * A recipe with no recipe tags and no skill requirements. Kept so code built against API 1.1.0
     * still compiles and runs.
     *
     * @param id        see {@link #id()}
     * @param name      see {@link #name()}
     * @param tableType see {@link #tableType()}
     */
    public RecipeInfo(String id, String name, String tableType) {
        this(id, name, tableType, Set.of(), Set.of(), List.of(), UNKNOWN_TYPE, List.of(tableType));
    }

    /**
     * A recipe without a {@link #type()}. Kept so code built against API 1.2.0 still compiles and runs.
     */
    public RecipeInfo(String id, String name, String tableType, Set<String> ownTags, Set<String> tags,
                      List<SkillRequirementInfo> skillRequirements) {
        this(id, name, tableType, ownTags, tags, skillRequirements, UNKNOWN_TYPE, List.of(tableType));
    }

    /**
     * Whether the recipe can be crafted on a workstation of this type: one of {@link #tableTypes()} is {@code ANY}
     * or equals it ignoring case.
     *
     * @param workstationType a workstation type, its key in {@code workstations.yml}
     * @return true when the recipe can be crafted there
     * @since 1.5.0
     */
    public boolean allowsTable(String workstationType) {
        for (String table : tableTypes) {
            if ("ANY".equalsIgnoreCase(table) || table.equalsIgnoreCase(workstationType)) return true;
        }
        return false;
    }

    /** Whether this is an assembly recipe ({@code recipe_type: ASSEMBLY}). @since 1.3.0 */
    public boolean isAssembly() {
        return "ASSEMBLY".equals(type);
    }

    /** Whether this is a TheBrewingProject recipe, from a {@link BrewCraftedEvent}. @since 1.4.0 */
    public boolean isBrew() {
        return BREW_TYPE.equals(type);
    }

    /**
     * Whether the recipe has this tag among {@link #tags()} (so groups count).
     *
     * @param tag a recipe tag, such as {@code nails} or {@code economy:bulk}
     * @return true when the recipe has it
     * @since 1.2.0
     */
    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    private static Set<String> sortedCopy(Collection<String> values, String what) {
        Objects.requireNonNull(values, what);
        TreeSet<String> sorted = new TreeSet<>();
        for (String value : values) sorted.add(Objects.requireNonNull(value, what + " holds null"));
        return Collections.unmodifiableSortedSet(sorted);
    }
}
