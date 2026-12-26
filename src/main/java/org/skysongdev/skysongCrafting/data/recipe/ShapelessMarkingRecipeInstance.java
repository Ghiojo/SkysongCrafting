package org.skysongdev.skysongCrafting.data.recipe;

import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.MaterialCount;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;


public class ShapelessMarkingRecipeInstance extends ShapelessRecipeInstance {
    private ArrayList<Boolean> materialMarks;

    public ShapelessMarkingRecipeInstance(ArrayList<MaterialCount> materialConsumption, OutputInstance output, ItemSpec displayItemMaterial, String recipeName, List<String> craftingTableTypes, String craftingSound, List<SkillRequirement> skillRequirements, ArrayList<Boolean> materialMarks) {
        super(materialConsumption, output, displayItemMaterial, recipeName, craftingTableTypes, craftingSound, skillRequirements);
        this.materialMarks = materialMarks;
    }


    /**
     * Marks every grid item whose crafting id matches a marked entry of the recipe, in grid order.
     * (Previously compared the id string against a MaterialCount object, so nothing was ever marked.)
     */
    @Override
    public ArrayList<MarkedItem> collectMarkedItems(ArrayList<Integer> inputSlots, Inventory inventory) {
        ArrayList<MarkedItem> markedItems = new ArrayList<>();
        int j = 0;
        for (Integer slotIndex : inputSlots) {
            if (slotIndex == null) continue;
            ItemStack item = inventory.getItem(slotIndex);
            if (item == null || item.getType() == Material.AIR || item.getItemMeta() == null) continue;
            String craftingId = SkysongApis.craftingId(item);
            if (craftingId == null) continue;

            for (int i = 0; i < materialConsumption.size() && i < materialMarks.size(); i++) {
                if (materialMarks.get(i) && craftingId.equalsIgnoreCase(materialConsumption.get(i).getId())) {
                    markedItems.add(new MarkedItem(j, item.clone()).withRule(ruleForId(craftingId)));
                    j++;
                    break;
                }
            }
        }
        return markedItems;
    }
}
