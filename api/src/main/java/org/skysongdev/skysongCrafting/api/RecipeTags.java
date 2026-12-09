package org.skysongdev.skysongCrafting.api;

import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The recipe and output tag vocabulary: which tags exist and how groups combine them. Get it with
 * {@link SkysongCraftingApi#recipeTags()} or {@code Bukkit.getServicesManager().load(RecipeTags.class)},
 * and use it on the main thread.
 *
 * <p>Recipe tags (on recipes) and output tags (on output entries) share one vocabulary and the same
 * groups. SkysongCrafting gives no tag a meaning: it loads them, exposes them and fires events, and
 * other plugins decide what they do. A tag is lowercase {@code a-z 0-9 _ - .}, optionally with a
 * {@code namespace:} prefix, such as {@code nails} or {@code economy:bulk} (see {@link #isValid(String)}).
 *
 * <p>Groups come from {@code recipe_tags.yml}. Something that has any member of a group also has the
 * group tag, and groups can contain groups. A group loop is cut at load with a warning.
 *
 * <p>Everything returned is a snapshot of the last load; {@code /sc reload} replaces it.
 *
 * @since 1.2.0
 */
public interface RecipeTags {
    /** The tag syntax: lowercase {@code a-z 0-9 _ - .}, with an optional {@code namespace:} prefix. */
    Pattern SYNTAX = Pattern.compile("([a-z0-9_.\\-]+:)?[a-z0-9_.\\-]+");

    /**
     * @param tag any text
     * @return whether it is a valid recipe or output tag
     */
    static boolean isValid(String tag) {
        return tag != null && SYNTAX.matcher(tag).matches();
    }

    /**
     * @return every tag that appears anywhere: on a recipe, on an output entry, in {@code by_recipe} or in a
     *         group (as a group or as a member); sorted and unmodifiable
     */
    Set<String> known();

    /**
     * @return every group with its direct members as {@code recipe_tags.yml} lists them, minus any member
     *         that closed a loop; sorted and unmodifiable
     */
    Map<String, Set<String>> groups();

    /**
     * @param tag a tag
     * @return the tag itself plus every group above it, followed through groups of groups; sorted and
     *         unmodifiable. A tag in no group gives just itself.
     */
    Set<String> expand(String tag);

    /**
     * @param group a group tag
     * @return every tag below the group, followed through groups of groups (so a member group and its own
     *         members are both listed), without the group itself; sorted and unmodifiable; empty when it is
     *         not a group
     */
    Set<String> members(String group);
}
