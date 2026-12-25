package org.skysongdev.skysongCrafting.data.recipe.assembly;

import java.util.List;
import java.util.Set;

/**
 * One budget of an assembly recipe, such as meal space: a cost read from each input of some roles, summed
 * and compared with a {@link Capacity}.
 * <pre>
 *   budgets:
 *     meal_space:
 *       name: "Meal space"
 *       roles: [ingredients]     # default: every role
 *       cost: "tag:meal_space"   # placeholder data read per input; default: each input costs default_cost
 *       default_cost: 1          # for an input the cost can't be read from (no such tag); default 1
 *       capacity: { skill: cooking, by_level: { unskilled: 1, expert: 5 } }
 *       minimum: 2               # optional
 * </pre>
 *
 * @param roles    the role names counted; empty means every role
 * @param costData placeholder data such as {@code tag:meal_space}; {@code null} when every input costs {@code defaultCost}
 */
public record Budget(String id, String name, Set<String> roles, String costData, double defaultCost, Capacity capacity, double minimum) {
    public Budget {
        roles = Set.copyOf(roles);
    }

    public boolean counts(String roleName) {
        return roles.isEmpty() || roles.contains(roleName);
    }

    /**
     * The line the craft button shows when the budget is out of bounds, or {@code null} when it's fine.
     * For example {@code Meal space 6 / 5}, or {@code Meal space 1 (at least 2)}.
     */
    public static String failure(String name, double used, double capacity, double minimum) {
        if (used > capacity + 1e-9) return name + " " + number(used) + " / " + number(capacity);
        if (used < minimum - 1e-9) return name + " " + number(used) + " (at least " + number(minimum) + ")";
        return null;
    }

    /** 3 for 3.0, 2.5 for 2.5. */
    public static String number(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-9) return String.valueOf((long) Math.rint(value));
        return String.valueOf(Math.round(value * 100) / 100.0);
    }

    /** The capacity after listeners' changes: their amounts added, never below 0. */
    public static double adjusted(double capacity, List<Double> changes) {
        double total = capacity;
        for (double change : changes) total += change;
        return Math.max(0, total);
    }
}
