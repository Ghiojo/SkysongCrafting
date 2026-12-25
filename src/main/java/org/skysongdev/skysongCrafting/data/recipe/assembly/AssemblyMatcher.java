package org.skysongdev.skysongCrafting.data.recipe.assembly;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Matches a grid against an assembly recipe's roles, by rule instead of by exact key. Pure: it sees the
 * crafting ids in the grid's slots and asks {@link WhereCheck} about each input's {@code where} checks.
 * <ol>
 *     <li>Every occupied slot goes to the first role, in file order, that accepts its id and whose checks pass.
 *     A slot no role takes means no match.</li>
 *     <li>Every role's count of slots must be inside its range, and a {@code distinct} role may not hold
 *     the same id twice.</li>
 * </ol>
 * Positions never matter: the grid is read left to right, top to bottom, only to number the inputs.
 */
public final class AssemblyMatcher {
    private AssemblyMatcher() {}

    /** Whether the input in a grid slot passes a role's {@code where} checks. */
    @FunctionalInterface
    public interface WhereCheck {
        boolean passes(int slotIndex, InputRole role);
    }

    /** Which role took each slot of the grid. */
    public static final class Assignment {
        private final int[] roleBySlot;
        private final int roleCount;

        Assignment(int[] roleBySlot, int roleCount) {
            this.roleBySlot = roleBySlot;
            this.roleCount = roleCount;
        }

        /** The role index that took this slot, or -1 for an empty slot. */
        public int roleOf(int slotIndex) {
            return roleBySlot[slotIndex];
        }

        /** The grid slots (positions in the slot list) every role took, in grid order. */
        public List<Integer> slotsOf(int roleIndex) {
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < roleBySlot.length; i++) if (roleBySlot[i] == roleIndex) slots.add(i);
            return slots;
        }

        /** Every occupied slot, in grid order. */
        public List<Integer> occupiedSlots() {
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < roleBySlot.length; i++) if (roleBySlot[i] >= 0) slots.add(i);
            return slots;
        }

        public int roleCount() {
            return roleCount;
        }
    }

    /**
     * @param slotIds the crafting id in each grid slot, in grid order; {@code null} or blank for an empty slot
     *                (an item without a crafting id counts as an input no role accepts)
     * @param unknownSlots slots holding an item without a crafting id; any such slot means no match
     * @return the assignment, or {@code null} when the grid doesn't fit the roles
     */
    public static Assignment match(List<String> slotIds, Set<Integer> unknownSlots, List<InputRole> roles, WhereCheck where) {
        if (!unknownSlots.isEmpty() || roles.isEmpty()) return null;
        int[] roleBySlot = new int[slotIds.size()];
        Arrays.fill(roleBySlot, -1);
        int[] counts = new int[roles.size()];
        List<Set<String>> seen = new ArrayList<>();
        for (int r = 0; r < roles.size(); r++) seen.add(new HashSet<>());
        boolean any = false;

        for (int slot = 0; slot < slotIds.size(); slot++) {
            String id = slotIds.get(slot);
            if (id == null || id.isBlank()) continue;
            any = true;
            int taken = -1;
            for (int r = 0; r < roles.size(); r++) {
                InputRole role = roles.get(r);
                if (role.accepts(id) && where.passes(slot, role)) {
                    taken = r;
                    break;
                }
            }
            if (taken < 0) return null;
            InputRole role = roles.get(taken);
            if (role.distinct() && !seen.get(taken).add(id.toLowerCase(Locale.ROOT))) return null;
            roleBySlot[slot] = taken;
            counts[taken]++;
        }
        if (!any) return null;
        for (int r = 0; r < roles.size(); r++) {
            if (counts[r] < roles.get(r).min() || counts[r] > roles.get(r).max()) return null;
        }
        return new Assignment(roleBySlot, roles.size());
    }
}
