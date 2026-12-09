package org.skysongdev.skysongCrafting.data.tags;

import org.skysongdev.skysongCrafting.api.RecipeTags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * What {@code recipe_tags.yml} says: tag groups and tags by recipe id. Recipe tags and output tags share
 * it. Built once per load and never changed afterwards. Knows nothing about Bukkit, so it is unit-tested.
 *
 * <ul>
 *     <li>{@code groups:} maps a group tag to its members; members may be groups. Something with any member
 *     has the group too, followed upwards through groups of groups. A loop is cut where it closes.</li>
 *     <li>{@code by_recipe:} maps a recipe id pattern to tags; {@code *} matches any text within one path
 *     part (it never crosses a {@code /}).</li>
 * </ul>
 */
public final class RecipeTagIndex {
    /** An index with no groups and no by_recipe entries. */
    public static final RecipeTagIndex EMPTY = new RecipeTagIndex(new TreeMap<>(), new TreeMap<>(), List.of());

    /** group -> direct members, loops cut. */
    private final SortedMap<String, Set<String>> groups;
    /** member -> the groups listing it directly. */
    private final Map<String, Set<String>> parents;
    private final List<ByRecipe> byRecipe;

    private record ByRecipe(String pattern, Pattern regex, Set<String> tags) {
    }

    private RecipeTagIndex(SortedMap<String, Set<String>> groups, Map<String, Set<String>> parents, List<ByRecipe> byRecipe) {
        this.groups = groups;
        this.parents = parents;
        this.byRecipe = byRecipe;
    }

    /**
     * Reads the two sections of {@code recipe_tags.yml}. Nothing in them stops the load: a bad tag or
     * pattern is warned about and skipped, a group loop is warned about and cut.
     *
     * @param groupsSection    the {@code groups:} section as a map (group -> list of tags); null for none
     * @param byRecipeSection  the {@code by_recipe:} section as a map (pattern -> list of tags); null for none
     * @param warn             receives one message per problem
     */
    public static RecipeTagIndex parse(Map<String, ?> groupsSection, Map<String, ?> byRecipeSection, Consumer<String> warn) {
        Map<String, Set<String>> rawGroups = new LinkedHashMap<>();
        if (groupsSection != null) {
            for (Map.Entry<String, ?> entry : groupsSection.entrySet()) {
                String group = entry.getKey();
                String where = "recipe_tags.yml, groups." + group;
                if (!RecipeTags.isValid(group)) {
                    warn.accept(where + ": '" + group + "' is not a valid tag (lowercase a-z 0-9 _ - . with an optional namespace: prefix). Group skipped.");
                    continue;
                }
                Set<String> members = parseTagList(entry.getValue(), where, warn);
                members.remove(group); // a group listing itself is a one-step loop
                rawGroups.computeIfAbsent(group, g -> new LinkedHashSet<>()).addAll(members);
            }
        }
        SortedMap<String, Set<String>> groups = cutLoops(rawGroups, warn);

        Map<String, Set<String>> parents = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : groups.entrySet()) {
            for (String member : entry.getValue()) {
                parents.computeIfAbsent(member, m -> new TreeSet<>()).add(entry.getKey());
            }
        }

        List<ByRecipe> byRecipe = new ArrayList<>();
        if (byRecipeSection != null) {
            for (Map.Entry<String, ?> entry : byRecipeSection.entrySet()) {
                String pattern = entry.getKey();
                String where = "recipe_tags.yml, by_recipe.\"" + pattern + "\"";
                if (pattern == null || pattern.isBlank()) {
                    warn.accept(where + ": empty recipe id pattern. Entry skipped.");
                    continue;
                }
                Set<String> tags = parseTagList(entry.getValue(), where, warn);
                if (!tags.isEmpty()) byRecipe.add(new ByRecipe(pattern, globToRegex(pattern), Collections.unmodifiableSet(tags)));
            }
        }
        return new RecipeTagIndex(groups, parents, List.copyOf(byRecipe));
    }

    /**
     * Reads a YAML list of tags. Invalid entries are warned about (naming {@code where}) and skipped.
     *
     * @param raw   the value as YAML loaded it; null means no tags
     * @param where where the list is, for the warnings, such as {@code recipe shaped/nails.yml}
     * @return the valid tags in file order, without duplicates; modifiable
     */
    public static Set<String> parseTagList(Object raw, String where, Consumer<String> warn) {
        Set<String> tags = new LinkedHashSet<>();
        if (raw == null) return tags;
        if (!(raw instanceof Collection<?> list)) {
            warn.accept(where + ": expected a list of tags like [nails, rope], got '" + raw + "'. Ignored.");
            return tags;
        }
        for (Object entry : list) {
            String tag = entry == null ? null : String.valueOf(entry);
            if (!RecipeTags.isValid(tag)) {
                warn.accept(where + ": '" + tag + "' is not a valid tag (lowercase a-z 0-9 _ - . with an optional namespace: prefix). Tag skipped.");
                continue;
            }
            tags.add(tag);
        }
        return tags;
    }

    /** {@code *} matches anything but {@code /}; everything else is literal. */
    static Pattern globToRegex(String glob) {
        StringBuilder regex = new StringBuilder();
        int start = 0;
        for (int star = glob.indexOf('*'); star >= 0; star = glob.indexOf('*', start)) {
            if (star > start) regex.append(Pattern.quote(glob.substring(start, star)));
            regex.append("[^/]*");
            start = star + 1;
        }
        if (start < glob.length()) regex.append(Pattern.quote(glob.substring(start)));
        return Pattern.compile(regex.toString());
    }

    /**
     * Depth-first over the group graph in sorted order; an edge that points back at a group still being
     * walked closes a loop and is dropped with a warning naming the loop.
     */
    private static SortedMap<String, Set<String>> cutLoops(Map<String, Set<String>> rawGroups, Consumer<String> warn) {
        SortedMap<String, Set<String>> groups = new TreeMap<>();
        for (Map.Entry<String, Set<String>> entry : rawGroups.entrySet()) {
            groups.put(entry.getKey(), new TreeSet<>(entry.getValue()));
        }
        Set<String> done = new java.util.HashSet<>();
        for (String group : new ArrayList<>(groups.keySet())) {
            walk(group, groups, new ArrayList<>(), done, warn);
        }
        SortedMap<String, Set<String>> frozen = new TreeMap<>();
        for (Map.Entry<String, Set<String>> entry : groups.entrySet()) {
            frozen.put(entry.getKey(), Collections.unmodifiableSortedSet(new TreeSet<>(entry.getValue())));
        }
        return frozen;
    }

    private static void walk(String group, Map<String, Set<String>> groups, List<String> path, Set<String> done, Consumer<String> warn) {
        if (done.contains(group) || !groups.containsKey(group)) return;
        path.add(group);
        for (String member : new ArrayList<>(groups.get(group))) {
            int loopStart = path.indexOf(member);
            if (loopStart >= 0) {
                List<String> loop = new ArrayList<>(path.subList(loopStart, path.size()));
                loop.add(member);
                warn.accept("recipe_tags.yml: group loop " + String.join(" -> ", loop) + ". Cut: '" + member
                        + "' is no longer a member of '" + group + "'.");
                groups.get(group).remove(member);
                continue;
            }
            walk(member, groups, path, done, warn);
        }
        path.remove(path.size() - 1);
        done.add(group);
    }

    /** @return the tags {@code by_recipe} gives this recipe id, in file order */
    public Set<String> byRecipe(String recipeId) {
        Set<String> tags = new LinkedHashSet<>();
        for (ByRecipe entry : byRecipe) {
            if (entry.regex().matcher(recipeId).matches()) tags.addAll(entry.tags());
        }
        return tags;
    }

    /** @return the tags plus every group above any of them; sorted, unmodifiable */
    public Set<String> expand(Collection<String> tags) {
        TreeSet<String> result = new TreeSet<>();
        Deque<String> todo = new ArrayDeque<>(tags);
        while (!todo.isEmpty()) {
            String tag = todo.pop();
            if (!result.add(tag)) continue;
            todo.addAll(parents.getOrDefault(tag, Set.of()));
        }
        return Collections.unmodifiableSortedSet(result);
    }

    /** @return every tag below the group, through groups of groups, without the group; sorted, unmodifiable */
    public Set<String> members(String group) {
        TreeSet<String> result = new TreeSet<>();
        Deque<String> todo = new ArrayDeque<>(groups.getOrDefault(group, Set.of()));
        while (!todo.isEmpty()) {
            String tag = todo.pop();
            if (tag.equals(group) || !result.add(tag)) continue;
            todo.addAll(groups.getOrDefault(tag, Set.of()));
        }
        return Collections.unmodifiableSortedSet(result);
    }

    /** @return group -> direct members; sorted, unmodifiable */
    public SortedMap<String, Set<String>> groups() {
        return Collections.unmodifiableSortedMap(groups);
    }

    /** @return every tag the file mentions: groups, their members and by_recipe tags; sorted */
    public Set<String> mentionedTags() {
        TreeSet<String> tags = new TreeSet<>(groups.keySet());
        groups.values().forEach(tags::addAll);
        byRecipe.forEach(entry -> tags.addAll(entry.tags()));
        return tags;
    }
}
