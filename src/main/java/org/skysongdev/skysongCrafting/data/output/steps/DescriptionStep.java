package org.skysongdev.skysongCrafting.data.output.steps;

import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.output.utils.DescriptionSections;
import org.skysongdev.skysongCrafting.data.output.utils.PlaceholderParser;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongitems.api.ItemTags;
import org.skysongdev.skysongitems.api.LoreSection;

import java.util.List;

/**
 * Replaces one section of the pivot's SkysongItems description, keeping the other two.
 * <pre>
 *   - type: description
 *     section: physical                       # physical, functional or skill
 *     values: ["marked:0;description:physical"]   # the new text; the first value is used
 * </pre>
 * The text is stored the way {@code /si physdesc} stores it, and the item shows it once the save
 * step rebuilds it. Pair it with the {@code description:SECTION} placeholder to copy a section from
 * an input, such as a shield's physical description onto the item it becomes.
 */
public class DescriptionStep extends OutputStep {
    private final LoreSection section;
    private final List<String> values;

    public DescriptionStep(LoreSection section, List<String> values) {
        if (values.isEmpty()) throw new IllegalArgumentException("a description step needs a value");
        this.section = section;
        this.values = List.copyOf(values);
    }

    public LoreSection getSection() {
        return section;
    }

    @Override
    public String getType() {
        return "description";
    }

    @Override
    public StepData execute(StepData stepData) throws OutputException {
        ItemStack item = requirePivot(stepData);
        String text = PlaceholderParser.resolve(values.get(0), stepData);
        ItemTags tags = SkysongApis.items().detached().tags();
        String stored = tags.getString(item, DescriptionSections.LORE_TAG).orElse(null);
        try {
            tags.set(item, DescriptionSections.LORE_TAG, DescriptionSections.write(stored, section, text));
        } catch (IllegalArgumentException e) {
            throw new OutputException("SkysongItems refused the " + section.name().toLowerCase() + " description: " + e.getMessage());
        }
        stepData.setPivotItem(item);
        return stepData;
    }
}
