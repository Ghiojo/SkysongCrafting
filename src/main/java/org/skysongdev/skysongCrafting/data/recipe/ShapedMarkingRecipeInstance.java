package org.skysongdev.skysongCrafting.data.recipe;

import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ShapedMarkingRecipeInstance extends ShapedRecipeInstance{
    private ArrayList<Boolean> materialMarks;

    public ShapedMarkingRecipeInstance(OutputInstance output, ItemSpec displayItem, String recipeName, List<String> craftingTableTypes, String craftingSound, ArrayList<String> materialConsumption, List<SkillRequirement> skillRequirements, ArrayList<Boolean> materialMarks) {
        super(output, displayItem, recipeName, craftingTableTypes, craftingSound, materialConsumption, skillRequirements);
        this.materialMarks = materialMarks;
    }

    @Override
    public ArrayList<MarkedItem> collectMarkedItems(ArrayList<Integer> inputSlots, Inventory inventory){
        ArrayList<MarkedItem> markedItems = new ArrayList<>();
        int j = 0;
        for(int i = 0; i < materialConsumption.size() && i < materialMarks.size(); i++) {
            if (materialMarks.get(i)) {
                ItemStack item = inventory.getItem(inputSlots.get(i));
                if (item == null || item.getType() == Material.AIR) continue;
                markedItems.add(new MarkedItem(j, item.clone()).withRule(ruleForSlot(i)));
                j++;
            }
        }
        return markedItems;
    }
}
