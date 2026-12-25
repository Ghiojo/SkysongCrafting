package org.skysongdev.skysongCrafting.apiimpl;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongCrafting.GUI.VariantGUI;
import org.skysongdev.skysongCrafting.api.VariantCost;
import org.skysongdev.skysongCrafting.api.VariantOptionInfo;
import org.skysongdev.skysongCrafting.api.Variants;
import org.skysongdev.skysongCrafting.data.variants.CostEntry;
import org.skysongdev.skysongCrafting.data.variants.CostPlanner;
import org.skysongdev.skysongCrafting.data.variants.VariantCategory;
import org.skysongdev.skysongCrafting.data.variants.VariantOption;
import org.skysongdev.skysongCrafting.data.variants.VariantSet;
import org.skysongdev.skysongCrafting.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The {@link Variants} service, reading the sets of the last load. */
final class VariantsImpl implements Variants {
    @Override
    public @NotNull List<String> sets() {
        return Utils.Instance().getVariantSets().keySet().stream().sorted().toList();
    }

    @Override
    public @NotNull List<VariantOptionInfo> optionsFor(@NotNull ItemStack item, @NotNull Player player) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(player, "player");
        List<VariantSet> all = new ArrayList<>(Utils.Instance().getVariantSets().values());
        List<CostPlanner.Stack> inventory = VariantGUI.stacks(player.getInventory());
        List<VariantOptionInfo> options = new ArrayList<>();
        for (VariantSet set : VariantGUI.applicableSets(all, item)) {
            for (VariantCategory category : set.categories()) {
                for (VariantOption option : category.options()) {
                    List<VariantCost> costs = new ArrayList<>();
                    for (CostEntry cost : option.costs()) costs.add(new VariantCost(cost.ingredient(), cost.amount()));
                    boolean current = option.currentWhen() != null && VariantGUI.holds(List.of(option.currentWhen()), item);
                    options.add(new VariantOptionInfo(set.id(), category.id(), option.id(), option.name(), current,
                            VariantGUI.skillFailures(player, option).isEmpty(),
                            CostPlanner.plan(option.costs(), inventory).affordable(), option.color() != null, costs));
                }
            }
        }
        return options;
    }
}
