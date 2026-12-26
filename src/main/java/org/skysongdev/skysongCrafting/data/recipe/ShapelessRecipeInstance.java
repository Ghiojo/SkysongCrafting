package org.skysongdev.skysongCrafting.data.recipe;

import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongCrafting.data.MaterialCount;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;

import java.util.*;


public class ShapelessRecipeInstance extends RecipeInstance{
    protected ArrayList<MaterialCount> materialConsumption;
    /** Consumption rule per crafting id (lower-case); ids not present consume one. */
    protected Map<String, ConsumptionRule> rulesById = new HashMap<>();

    public ShapelessRecipeInstance(ArrayList<MaterialCount> materialConsumption, OutputInstance output, ItemSpec displayItemMaterial, String recipeName, List<String> craftingTableTypes, String craftingSound, List<SkillRequirement> skillRequirements) {
        super(output, displayItemMaterial, recipeName, craftingTableTypes, craftingSound, skillRequirements);
        this.materialConsumption = new ArrayList<>(materialConsumption);
        this.materialConsumption.sort(Comparator.comparing(MaterialCount::getId, String.CASE_INSENSITIVE_ORDER));
    }

    public void setRulesById(Map<String, ConsumptionRule> rulesById) {
        this.rulesById = rulesById == null ? new HashMap<>() : rulesById;
    }

    /** The consumption rule for an ingredient id (consume one when it has no suffix). */
    protected ConsumptionRule ruleForId(String id) {
        return id == null ? ConsumptionRule.CONSUME_ONE : rulesById.getOrDefault(id.toLowerCase(Locale.ROOT), ConsumptionRule.CONSUME_ONE);
    }

    @Override
    public void ConsumeMaterials(ArrayList<Integer> inputSlots, Inventory inventory) {
        if (inputSlots == null || inventory == null) return;

        for (Integer slotIndex : inputSlots) {
            if (slotIndex == null) continue;
            ItemStack item = inventory.getItem(slotIndex);
            if (item == null || item.getType() == Material.AIR) continue;

            ConsumptionRule rule = ConsumptionRule.CONSUME_ONE;
            if (!rulesById.isEmpty() && item.getItemMeta() != null) {
                String id = SkysongApis.craftingId(item);
                if (id != null) rule = rulesById.getOrDefault(id.toLowerCase(Locale.ROOT), ConsumptionRule.CONSUME_ONE);
            }
            consumeSlot(inventory, slotIndex, rule);
        }
    }
}
