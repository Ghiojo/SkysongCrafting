package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.data.recipe.RecipeInstance;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;
import org.skysongdev.skysongCrafting.utils.SkysongApis;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A recipe matched by rules instead of an exact pattern ({@code recipe_type: ASSEMBLY}): any grid whose
 * occupied slots all fit its {@link InputRole}s, in any position. Every input is marked, numbered in grid
 * order, so composite outputs and {@code conditions} read them as {@code marked:0}, {@code marked:1}...
 * <p>
 * Nothing about the grid is stored: the roles are worked out again from the grid each time they are needed.
 */
public class AssemblyRecipeInstance extends RecipeInstance {
    private final List<InputRole> roles;
    private final int priority;

    public AssemblyRecipeInstance(OutputInstance output, Material displayItem, String recipeName, String craftingTableType,
                                  String craftingSound, List<SkillRequirement> skillRequirements, List<InputRole> roles, int priority) {
        super(output, displayItem, recipeName, craftingTableType, craftingSound, skillRequirements);
        this.roles = List.copyOf(roles);
        this.priority = priority;
    }

    public List<InputRole> getRoles() {
        return roles;
    }

    /** Higher comes first among assembly recipes matching the same grid. */
    public int getPriority() {
        return priority;
    }

    /** Whether this recipe can be made on a station of this type. */
    public boolean isForTable(String tableType) {
        return "ANY".equalsIgnoreCase(craftingTableType) || craftingTableType.equals(tableType);
    }

    /** Which role took each input slot, or {@code null} when the grid doesn't fit this recipe. */
    public AssemblyMatcher.Assignment match(List<Integer> inputSlots, Inventory inventory) {
        List<String> ids = new ArrayList<>();
        Set<Integer> unknown = new HashSet<>();
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < inputSlots.size(); i++) {
            ItemStack item = inventory.getItem(inputSlots.get(i));
            boolean empty = item == null || item.getType() == Material.AIR;
            String id = empty ? null : SkysongApis.craftingId(item);
            if (!empty && (id == null || id.isBlank())) unknown.add(i);
            ids.add(id);
            items.add(empty ? null : item);
        }
        return AssemblyMatcher.match(ids, unknown, roles, (slot, role) -> passes(role.where(), items.get(slot)));
    }

    /** A role's {@code where} checks on one input, read as {@code marked:0}; a check that can't be read fails. */
    private static boolean passes(List<RecipeCondition> where, ItemStack item) {
        if (where.isEmpty()) return true;
        ArrayList<MarkedItem> marked = new ArrayList<>(List.of(new MarkedItem(0, item.clone())));
        StepData data = new StepData(marked, null, new ArrayList<>());
        for (RecipeCondition check : where) {
            try {
                if (check.test(data) != null) return false;
            } catch (OutputException e) {
                return false;
            }
        }
        return true;
    }

    /** Also refuses a craft when the grid has changed so it no longer fits, before anything runs. */
    @Override
    public String checkConditions(ArrayList<Integer> inputSlots, Inventory inventory) {
        if (match(inputSlots, inventory) == null) return "the items in the grid no longer fit this recipe";
        return super.checkConditions(inputSlots, inventory);
    }

    @Override
    public ArrayList<MarkedItem> collectMarkedItems(ArrayList<Integer> inputSlots, Inventory inventory) {
        ArrayList<MarkedItem> marked = new ArrayList<>();
        AssemblyMatcher.Assignment assignment = match(inputSlots, inventory);
        if (assignment == null) return marked;
        int index = 0;
        for (int slot : assignment.occupiedSlots()) {
            marked.add(new MarkedItem(index++, inventory.getItem(inputSlots.get(slot)).clone()));
        }
        return marked;
    }

    @Override
    public void ConsumeMaterials(ArrayList<Integer> inputSlots, Inventory inventory) {
        AssemblyMatcher.Assignment assignment = match(inputSlots, inventory);
        if (assignment == null) return; // checkConditions refused the craft already
        for (int slot : assignment.occupiedSlots()) {
            int inventorySlot = inputSlots.get(slot);
            String id = SkysongApis.craftingId(inventory.getItem(inventorySlot));
            consumeSlot(inventory, inventorySlot, roles.get(assignment.roleOf(slot)).ruleFor(id));
        }
    }
}
