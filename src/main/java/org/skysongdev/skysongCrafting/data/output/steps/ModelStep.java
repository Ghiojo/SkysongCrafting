package org.skysongdev.skysongCrafting.data.output.steps;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;

/**
 * Sets the pivot's {@code item_model} component to a resource-pack model, for a full model swap.
 * <pre>
 *   - type: model
 *     item_model: "skysong:dish_banquet"   # namespace:path; "default" puts the material's own model back
 * </pre>
 */
public class ModelStep extends OutputStep {
    private final String model;

    /** @param model {@code namespace:path}, or {@code null} for the material's own model */
    public ModelStep(String model) {
        this.model = model;
    }

    /** Whether a written model is {@code namespace:path} in lowercase (or {@code default}). */
    public static boolean isValid(String written) {
        return written != null && (written.equals("default") || written.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"));
    }

    @Override
    public String getType() {
        return "model";
    }

    @Override
    public StepData execute(StepData stepData) throws OutputException {
        ItemStack item = requirePivot(stepData);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) throw new OutputException("the pivot has no item data to give a model");
        meta.setItemModel(model == null ? null : NamespacedKey.fromString(model));
        item.setItemMeta(meta);
        stepData.setPivotItem(item);
        return stepData;
    }
}
