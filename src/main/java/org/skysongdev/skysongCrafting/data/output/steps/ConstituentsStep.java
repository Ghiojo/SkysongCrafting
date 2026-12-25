package org.skysongdev.skysongCrafting.data.output.steps;

import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.utils.Constants;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongitems.api.ItemTags;
import org.skysongdev.skysongitems.api.TagType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Writes the crafting ids of the craft's marked inputs into the pivot's {@code constituents} string array tag
 * (config.yml {@code constituents_key}), which SkysongCrafting registers with SkysongItems. Other plugins can
 * then value a crafted item by what went into it.
 * <pre>
 *   - type: constituents
 *     from: consumed          # consumed (default): not ^N or !keep inputs; all: every marked input;
 *                             # costs: what a variant option's cost used up (variant stations)
 *     nested: flatten         # flatten (default): an input with constituents adds those; keep: its own id
 *     operation: set          # set (default) replaces the list; add appends to it
 *     roles: [ingredients]    # optional, assembly recipes: only inputs these roles took
 * </pre>
 */
public class ConstituentsStep extends OutputStep {
    public enum Operation { SET, ADD }

    private final Constituents.From from;
    private final Constituents.Nested nested;
    private final Operation operation;
    private final Set<String> roles;

    public ConstituentsStep(Constituents.From from, Constituents.Nested nested, Operation operation, Set<String> roles) {
        this.from = from;
        this.nested = nested;
        this.operation = operation;
        this.roles = Set.copyOf(roles);
    }

    @Override
    public String getType() {
        return "constituents";
    }

    @Override
    public StepData execute(StepData stepData) throws OutputException {
        ItemStack pivot = requirePivot(stepData);
        ItemTags tags = SkysongApis.items().detached().tags();
        String key = Constants.CONSTITUENTS_KEY;
        if (tags.type(key).orElse(null) != TagType.STRING_ARRAY) {
            throw new OutputException("SkysongItems has no string_array tag '" + key + "' yet; run /si reload so SkysongCrafting can register it");
        }
        List<Constituents.Input> inputs = new ArrayList<>();
        if (from == Constituents.From.COSTS) {
            for (String id : stepData.getPaidCosts()) inputs.add(new Constituents.Input(id, null, null, List.of()));
        } else for (MarkedItem marked : stepData.getMarkedItems()) {
            ItemStack item = marked.getItemStack();
            inputs.add(new Constituents.Input(SkysongApis.craftingId(item), marked.getRole(), marked.getRule(),
                    tags.getStringArray(item, key).orElse(List.of())));
        }
        List<String> ids = from == Constituents.From.COSTS
                ? Constituents.list(inputs, Constituents.From.ALL, Constituents.Nested.KEEP, Set.of())
                : Constituents.list(inputs, from, nested, roles);
        List<String> current = operation == Operation.ADD ? tags.getStringArray(pivot, key).orElse(List.of()) : List.of();
        List<String> result = ArrayWrite.combine(current, ids, tags.isDistinct(key), key);
        try {
            tags.set(pivot, key, result);
        } catch (IllegalArgumentException e) {
            throw new OutputException("SkysongItems refused to change '" + key + "': " + e.getMessage());
        }
        stepData.setPivotItem(pivot);
        return stepData;
    }
}
