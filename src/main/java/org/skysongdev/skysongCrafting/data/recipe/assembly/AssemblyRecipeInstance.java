package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.api.AssemblyBudget;
import org.skysongdev.skysongCrafting.data.tiers.TierCheck;
import org.skysongdev.skysongCrafting.data.tiers.TierLadder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.skysongdev.skysongCrafting.api.AssemblyCheckEvent;
import org.skysongdev.skysongCrafting.api.CapacityModifier;
import org.skysongdev.skysongCrafting.api.WorkstationInfo;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.data.recipe.RecipeInstance;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;
import org.skysongdev.skysongCrafting.data.output.utils.PlaceholderParser;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongstats.api.CharacterId;
import org.skysongdev.skysongstats.api.Skill;
import org.skysongdev.skysongstats.api.SkillLevel;
import org.skysongdev.skysongstats.api.Skills;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final List<Budget> budgets;
    private final List<TierLadder> tiers;

    public AssemblyRecipeInstance(OutputInstance output, ItemSpec displayItem, String recipeName, String craftingTableType,
                                  String craftingSound, List<SkillRequirement> skillRequirements, List<InputRole> roles, int priority,
                                  List<Budget> budgets, List<TierLadder> tiers) {
        super(output, displayItem, recipeName, craftingTableType, craftingSound, skillRequirements);
        this.roles = List.copyOf(roles);
        this.priority = priority;
        this.budgets = List.copyOf(budgets);
        this.tiers = List.copyOf(tiers);
    }

    public List<Budget> getBudgets() {
        return budgets;
    }

    /**
     * The outcome of the budget check for one grid and player.
     *
     * @param budgets  each budget as measured, with the capacity after listeners' changes
     * @param failures one line per budget out of bounds, such as {@code Meal space 6 / 5}
     * @param refusal  the message of a listener that refused the craft; {@code null} when none did
     * @param sources  one line per listener change, for the button, such as {@code +1 Fine stove}
     */
    public record BudgetCheck(List<AssemblyBudget> budgets, List<String> failures, Component refusal, List<String> sources) {
        public static final BudgetCheck NONE = new BudgetCheck(List.of(), List.of(), null, List.of());

        public boolean passed() {
            return failures.isEmpty() && refusal == null;
        }
    }

    /**
     * Measures every budget, lets {@link AssemblyCheckEvent} listeners change capacities or refuse, and says
     * whether the grid fits. Nothing is fired for a recipe without budgets.
     */
    public BudgetCheck checkBudgets(Player player, WorkstationInfo workstation, boolean preview, ArrayList<Integer> inputSlots, Inventory inventory) {
        if (budgets.isEmpty() && tiers.isEmpty()) return BudgetCheck.NONE;
        AssemblyMatcher.Assignment assignment = match(inputSlots, inventory);
        if (assignment == null) {
            return new BudgetCheck(List.of(), List.of("the items in the grid no longer fit this recipe"), null, List.of());
        }
        ArrayList<MarkedItem> marked = collectMarkedItems(inputSlots, inventory);
        List<String> tierFailures = tierFailures(player, marked);
        if (!tierFailures.isEmpty()) return new BudgetCheck(List.of(), tierFailures, null, List.of());
        if (budgets.isEmpty()) return BudgetCheck.NONE;
        StepData data = new StepData(marked, null, new ArrayList<>());
        List<Integer> occupied = assignment.occupiedSlots();

        List<String> failures = new ArrayList<>();
        List<AssemblyBudget> measured = new ArrayList<>();
        for (Budget budget : budgets) {
            double used = 0;
            for (int index = 0; index < occupied.size(); index++) {
                if (!budget.counts(roles.get(assignment.roleOf(occupied.get(index))).name())) continue;
                double cost = cost(budget, index, data);
                if (cost < 0) {
                    String id = SkysongApis.craftingId(marked.get(index).getItemStack());
                    failures.add(id + " has a negative " + budget.name() + " cost (" + Budget.number(cost) + ")");
                    cost = 0;
                }
                used += cost;
            }
            measured.add(new AssemblyBudget(budget.id(), budget.name(), used, baseCapacity(budget, player), budget.minimum()));
        }

        AssemblyCheckEvent event = new AssemblyCheckEvent(player, workstation, toInfo(), preview, measured);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return new BudgetCheck(measured, failures, event.getCancelMessage().orElse(Component.text("This craft is refused right now.")), List.of());
        }

        Map<String, List<Double>> changes = new LinkedHashMap<>();
        List<String> sources = new ArrayList<>();
        for (CapacityModifier modifier : event.getModifiers()) {
            if (event.getBudget(modifier.budgetId()).isEmpty()) continue;
            changes.computeIfAbsent(modifier.budgetId(), k -> new ArrayList<>()).add(modifier.amount());
            if (!modifier.source().label().isBlank()) {
                sources.add((modifier.amount() >= 0 ? "+" : "") + Budget.number(modifier.amount()) + " " + modifier.source().label());
            }
        }
        List<AssemblyBudget> adjusted = new ArrayList<>();
        for (AssemblyBudget budget : measured) {
            double capacity = Budget.adjusted(budget.capacity(), changes.getOrDefault(budget.id(), List.of()));
            adjusted.add(new AssemblyBudget(budget.id(), budget.name(), budget.used(), capacity, budget.minimum()));
            String failure = Budget.failure(budget.name(), budget.used(), capacity, budget.minimum());
            if (failure != null) failures.add(failure);
        }
        return new BudgetCheck(adjusted, failures, null, sources);
    }

    /** One input's cost: its placeholder data read as a number, or the default when it can't be read (no such tag). */
    private static double cost(Budget budget, int markedIndex, StepData data) {
        if (budget.costData() == null) return budget.defaultCost();
        try {
            return PlaceholderParser.resolveFloat("marked:" + markedIndex + ";" + budget.costData(), data, budget.name() + " cost");
        } catch (OutputException e) {
            return budget.defaultCost();
        }
    }

    /** One line per input the player's skill levels don't reach, by the recipe's tier ladders. */
    private List<String> tierFailures(Player player, List<MarkedItem> marked) {
        if (tiers.isEmpty()) return List.of();
        Skills skills = SkysongApis.stats().skills();
        List<SkillLevel> levels = skills.levels();
        Optional<CharacterId> character = SkysongApis.stats().profiles().active(player.getUniqueId());
        List<TierCheck.Input> inputs = new ArrayList<>();
        for (MarkedItem item : marked) {
            ItemStack stack = item.getItemStack();
            inputs.add(new TierCheck.Input(PlainTextComponentSerializer.plainText().serialize(stack.effectiveName()),
                    SkysongApis.craftingId(stack),
                    tag -> SkysongApis.items().tags().getString(stack, tag).orElse(null)));
        }
        return TierCheck.failures(tiers, inputs, levels.stream().map(SkillLevel::id).toList(),
                skillId -> character.flatMap(c -> skills.find(skillId).flatMap(skill -> skills.level(c, skill))).map(SkillLevel::id).orElse(null),
                levelId -> levels.stream().filter(l -> l.id().equalsIgnoreCase(levelId)).map(SkillLevel::name).findFirst().orElse(levelId),
                skillId -> skills.find(skillId).map(Skill::name).orElse(skillId));
    }

    public List<TierLadder> getTiers() {
        return tiers;
    }

    /** The recipe's capacity for this player: fixed, or the value for their level in the capacity's skill. */
    private static double baseCapacity(Budget budget, Player player) {
        Capacity capacity = budget.capacity();
        if (capacity.isFixed()) return capacity.resolve(List.of(), null);
        Skills skills = SkysongApis.stats().skills();
        List<String> levelIds = skills.levels().stream().map(SkillLevel::id).toList();
        Optional<Skill> skill = skills.find(capacity.skillId());
        Optional<CharacterId> character = SkysongApis.stats().profiles().active(player.getUniqueId());
        String levelId = null;
        if (skill.isPresent() && character.isPresent()) {
            levelId = skills.level(character.get(), skill.get()).map(SkillLevel::id).orElse(null);
        }
        return capacity.resolve(levelIds, levelId);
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
            ItemStack item = inventory.getItem(inputSlots.get(slot));
            InputRole role = roles.get(assignment.roleOf(slot));
            marked.add(new MarkedItem(index++, item.clone(), role.name()).withRule(role.ruleFor(SkysongApis.craftingId(item))));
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
