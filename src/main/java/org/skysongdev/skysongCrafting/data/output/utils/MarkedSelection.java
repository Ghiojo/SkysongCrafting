package org.skysongdev.skysongCrafting.data.output.utils;

import org.skysongdev.skysongCrafting.data.output.OutputException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which marked items a placeholder reference names, by their role (pure, so it can be tested):
 * <pre>
 *   marked:*             every marked item, in marked order
 *   role:NAME:*          every marked item an assembly role NAME took
 *   role:NAME:N          the N-th of those, counting from 0
 * </pre>
 */
public final class MarkedSelection {
    private MarkedSelection() {}

    /** Whether the reference gathers several items ({@code marked:*} or {@code role:NAME:*}). */
    public static boolean isGather(String reference) {
        String ref = reference.trim().toLowerCase(Locale.ROOT);
        return ref.equals("marked:*") || (ref.startsWith("role:") && ref.endsWith(":*"));
    }

    /**
     * @param roles the role of each marked item, in marked order ({@code null} where none)
     * @return the indexes of the marked items the reference names
     */
    public static List<Integer> select(String reference, List<String> roles) throws OutputException {
        String ref = reference.trim();
        String lower = ref.toLowerCase(Locale.ROOT);
        List<Integer> all = new ArrayList<>();
        if (lower.equals("marked:*")) {
            for (int i = 0; i < roles.size(); i++) all.add(i);
            return all;
        }
        if (!lower.startsWith("role:")) throw new OutputException("unknown reference '" + reference + "'");
        String[] parts = ref.split(":");
        if (parts.length != 3 || parts[1].isBlank()) {
            throw new OutputException("'" + reference + "' must be role:NAME:N or role:NAME:*");
        }
        String role = parts[1].trim();
        for (int i = 0; i < roles.size(); i++) {
            if (role.equalsIgnoreCase(roles.get(i))) all.add(i);
        }
        String which = parts[2].trim();
        if (which.equals("*")) return all;
        int n;
        try {
            n = Integer.parseInt(which);
        } catch (NumberFormatException e) {
            throw new OutputException("'" + reference + "' must end in a whole number or *");
        }
        if (n < 0) throw new OutputException("index " + n + " is negative in '" + reference + "' (indexes start at 0)");
        if (n >= all.size()) {
            throw new OutputException("role '" + role + "' has no item " + n + " in this craft (it took " + all.size() + ")");
        }
        return List.of(all.get(n));
    }
}
