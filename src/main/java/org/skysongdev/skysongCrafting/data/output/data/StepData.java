package org.skysongdev.skysongCrafting.data.output.data;

import java.util.Map;
import org.skysongdev.skysongCrafting.api.AssemblyBudget;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.item.ResultItem;

import java.util.ArrayList;

/**
 * Per-craft state passed from one composite step to the next.
 * <ul>
 *   <li>{@code markedItems}: copies of the recipe inputs that were marked, numbered 0..n-1
 *       in grid order (only marked inputs count).</li>
 *   <li>{@code pivotItem}: the item the steps are currently editing; set by a fetch step.</li>
 *   <li>{@code outputItems}: what the craft will produce; filled by save steps.</li>
 * </ul>
 */
public class StepData {
    private ArrayList<MarkedItem> markedItems;
    private ItemStack pivotItem;
    private ArrayList<ResultItem> outputItems;
    private Map<String, AssemblyBudget> budgets = Map.of();
    private Map<String, String> variables = Map.of();

    public StepData(ArrayList<MarkedItem> markedItems, ItemStack pivotItem, ArrayList<ResultItem> outputItems) {
        this.markedItems = markedItems;
        this.pivotItem = pivotItem;
        this.outputItems = outputItems;
    }

    public ArrayList<MarkedItem> getMarkedItems() {
        return markedItems;
    }

    public void setMarkedItems(ArrayList<MarkedItem> markedItems) {
        this.markedItems = markedItems;
    }

    public ArrayList<ResultItem> getOutputItems() {
        return outputItems;
    }

    public void setOutputItems(ArrayList<ResultItem> outputItems) {
        this.outputItems = outputItems;
    }

    /** The craft's assembly budgets by id, for {@code budget:ID;used} placeholders; empty outside assembly crafts. */
    public Map<String, AssemblyBudget> getBudgets() {
        return budgets;
    }

    public void setBudgets(Map<String, AssemblyBudget> budgets) {
        this.budgets = budgets == null ? Map.of() : Map.copyOf(budgets);
    }

    /** Values written as {@code {name}} in step values, such as a variant option's chosen {@code {color}}. */
    public Map<String, String> getVariables() {
        return variables;
    }

    public void setVariables(Map<String, String> variables) {
        this.variables = variables == null ? Map.of() : Map.copyOf(variables);
    }

    public ItemStack getPivotItem() {
        return pivotItem;
    }

    public void setPivotItem(ItemStack pivotItem) {
        this.pivotItem = pivotItem;
    }
}
