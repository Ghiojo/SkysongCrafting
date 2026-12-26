package org.skysongdev.skysongCrafting.data.recipe;

import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ShapedRecipeInstance extends RecipeInstance {
    /** Crafting ids per grid slot ("" for empty), already stripped of consumption suffixes. */
    protected ArrayList<String> materialConsumption;
    /** One rule per grid slot, parallel to {@link #materialConsumption}; defaults to consume-one. */
    protected List<ConsumptionRule> slotRules = new ArrayList<>();

    public ShapedRecipeInstance(OutputInstance output, ItemSpec displayItem, String recipeName, List<String> craftingTableTypes, String craftingSound, ArrayList<String> materialConsumption, List<SkillRequirement> skillRequirements) {
        super(output, displayItem, recipeName, craftingTableTypes, craftingSound, skillRequirements);
        this.materialConsumption = materialConsumption;
    }

    public void setSlotRules(List<ConsumptionRule> slotRules) {
        this.slotRules = slotRules == null ? new ArrayList<>() : slotRules;
    }

    /** The consumption rule of the recipe's slot {@code i} (consume one when it has no suffix). */
    protected ConsumptionRule ruleForSlot(int i) {
        return i < slotRules.size() ? slotRules.get(i) : ConsumptionRule.CONSUME_ONE;
    }

    @Override
    public void ConsumeMaterials(ArrayList<Integer> inputSlots, Inventory inventory) {
        for (int i = 0; i < materialConsumption.size() && i < inputSlots.size(); i++) {
            if (materialConsumption.get(i) == null || materialConsumption.get(i).isEmpty()) continue;
            ConsumptionRule rule = i < slotRules.size() ? slotRules.get(i) : ConsumptionRule.CONSUME_ONE;
            consumeSlot(inventory, inputSlots.get(i), rule);
        }
    }
}
