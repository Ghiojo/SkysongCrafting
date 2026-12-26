package org.skysongdev.skysongCrafting.GUI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.api.CraftFinishedEvent;
import org.skysongdev.skysongCrafting.api.CraftRollEvent;
import org.skysongdev.skysongCrafting.api.CraftYieldEvent;
import org.skysongdev.skysongCrafting.api.RollEntry;
import org.skysongdev.skysongCrafting.api.RollModifier;
import org.skysongdev.skysongCrafting.api.RollRange;
import org.skysongdev.skysongCrafting.api.YieldModifier;
import org.skysongdev.skysongCrafting.api.WorkstationInfo;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.api.YieldOutcome;
import org.skysongdev.skysongCrafting.api.YieldResult;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.item.ResultItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;
import org.skysongdev.skysongCrafting.data.output.OutputType;
import org.skysongdev.skysongCrafting.data.output.RandomOutput;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;
import org.skysongdev.skysongCrafting.data.yield.PreviewText;
import org.skysongdev.skysongCrafting.data.recipe.RecipeInstance;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;
import org.skysongdev.skysongCrafting.data.recipe.assembly.AssemblyRecipeInstance;
import org.skysongdev.skysongCrafting.api.AssemblyBudget;
import org.skysongdev.skysongCrafting.data.workstations.WorkstationReference;
import org.skysongdev.skysongCrafting.data.yield.RollCalculator;
import org.skysongdev.skysongCrafting.data.yield.YieldCalculator;
import org.skysongdev.skysongCrafting.data.yield.YieldSettings;
import org.skysongdev.skysongCrafting.events.CraftingEvent;
import org.skysongdev.skysongCrafting.utils.GUIUtils;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

import static org.skysongdev.skysongCrafting.utils.Constants.PLUGIN_TAG;

public abstract class AbstractWorkbench implements InventoryHolder {
    protected WorkbenchGUIType guiType;
    protected Inventory inventory;
    protected String type;
    protected ArrayList<RecipeInstance> foundRecipes;
    protected ArrayList<String> inputSlot;
    protected int recipeIndex;
    protected ArrayList<Integer> outputSlotReferences;
    protected ArrayList<Integer> inputSlotReferences;
    protected int craftingButtonLocation;
    protected ItemStack icon;
    protected String name;
    /** The placed workstation this GUI belongs to; null for the type templates loaded from workstations.yml. */
    protected WorkstationReference reference;

    public WorkbenchGUIType getGuiType() {
        return guiType;
    }

    public AbstractWorkbench(String type, ItemStack icon, String name, WorkbenchGUIType guiType){
        this.guiType = guiType;
        this.name = name;
        this.icon = icon;
        this.foundRecipes = new ArrayList<RecipeInstance>();
        this.inputSlot = new ArrayList<String>();
        this.recipeIndex = 0;
        this.type = type;
    }
    /** Ties this GUI to the placed workstation that owns it, so crafts can say where they were made. */
    public void setReference(WorkstationReference reference){
        this.reference = reference;
    }

    public void NextRecipe(Player player){
        if(foundRecipes.isEmpty())
            return;
        recipeIndex++;
        if(recipeIndex >= foundRecipes.size())
            recipeIndex = 0;
        UpdateRecipeDisplay(player);
    }

    public void PreviousRecipe(Player player){
        if(foundRecipes.isEmpty())
            return;
        recipeIndex--;
        if(recipeIndex < 0)
            recipeIndex = foundRecipes.size() - 1;
        UpdateRecipeDisplay(player);
    }

    public void UpdateRecipeDisplay(Player player){
        if(foundRecipes.isEmpty()){
            inventory.setItem(craftingButtonLocation, GUIUtils.Instance().GUI_CRAFT_NONE_BUTTON);
            return;
        }
        List<SkillRequirement.Check> skillChecks = foundRecipes.get(recipeIndex).checkSkills(player);
        if(!skillChecks.stream().allMatch(SkillRequirement.Check::met)){
            ItemStack noSkillItem = new ItemStack(GUIUtils.Instance().GUI_CRAFT_NO_SKILL_BUTTON);
            ItemMeta meta = noSkillItem.getItemMeta();
            List<Component> loreList = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
            // Names come from SkysongStats' skills.yml as plain text, so they are escaped, not parsed.
            MiniMessage mm = SkysongCrafting.GetMM();
            for(SkillRequirement.Check check : skillChecks){
                String line = (check.met() ? "<green>" : "<red>") + mm.escapeTags(check.skillName())
                        + " | Your Skill: " + mm.escapeTags(check.playerLevel())
                        + " -> Required Skill Level: " + mm.escapeTags(check.requiredLevel());
                loreList.add(mm.deserialize(line).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
            meta.lore(loreList);
            noSkillItem.setItemMeta(meta);
            inventory.setItem(craftingButtonLocation, noSkillItem);
            return;
        }
        String conditionFailure = foundRecipes.get(recipeIndex).checkConditions(inputSlotReferences, inventory);
        if(conditionFailure != null){
            ItemStack button = new ItemStack(GUIUtils.Instance().GUI_CRAFT_CONDITIONS_NOT_MET_BUTTON);
            ItemMeta meta = button.getItemMeta();
            List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
            lore.add(SkysongCrafting.GetMM().deserialize("<gray>" + conditionFailure).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(lore);
            button.setItemMeta(meta);
            inventory.setItem(craftingButtonLocation, button);
            return;
        }
        if(!foundRecipes.get(recipeIndex).isForTable(type)){
            inventory.setItem(craftingButtonLocation, wrongWorkbenchButton(foundRecipes.get(recipeIndex)));
            return;
        }
        RecipeInstance current = foundRecipes.get(recipeIndex);
        List<Component> assemblyLines = List.of();
        if(current instanceof AssemblyRecipeInstance assembly){
            AssemblyRecipeInstance.BudgetCheck check = assembly.checkBudgets(player, reference == null ? null : reference.toInfo(),
                    true, inputSlotReferences, inventory);
            if(!check.passed()){
                inventory.setItem(craftingButtonLocation, assemblyRefusedButton(check));
                return;
            }
            assemblyLines = budgetLines(check);
        }
        inventory.setItem(craftingButtonLocation, withLore(previewButton(player, current), assemblyLines));
    }

    /**
     * Moves the recipes this workstation can craft ahead of the ones it can't, keeping each group's order, so two
     * recipes with the same ingredients for different workstations open on the one that works here.
     */
    protected void putThisTableFirst(){
        List<RecipeInstance> here = new ArrayList<>();
        List<RecipeInstance> elsewhere = new ArrayList<>();
        for(RecipeInstance recipe : foundRecipes) (recipe.isForTable(type) ? here : elsewhere).add(recipe);
        foundRecipes.clear();
        foundRecipes.addAll(here);
        foundRecipes.addAll(elsewhere);
    }

    /** The red button for a recipe this workstation can't craft, listing the workstations that can. */
    private static ItemStack wrongWorkbenchButton(RecipeInstance recipe){
        MiniMessage mm = SkysongCrafting.GetMM();
        List<Component> lines = new ArrayList<>();
        for(String table : recipe.getCraftingTableTypes()){
            org.skysongdev.skysongCrafting.data.workstations.Workstation workstation = workstationType(table);
            // Workstation names are MiniMessage, as the menu title uses them; unknown ids are shown as written.
            Component label = workstation != null ? mm.deserialize(workstation.getType())
                    : mm.deserialize("<gray>" + mm.escapeTags(table) + " (not loaded)");
            lines.add(mm.deserialize("<red>- ").append(label));
        }
        return withLore(GUIUtils.Instance().GUI_CRAFT_WRONG_WORKBENCH_BUTTON, lines);
    }

    /** The loaded workstation type with this workstations.yml key, ignoring case; null if none. */
    private static org.skysongdev.skysongCrafting.data.workstations.Workstation workstationType(String key){
        java.util.Map<String, org.skysongdev.skysongCrafting.data.workstations.Workstation> types =
                org.skysongdev.skysongCrafting.utils.Utils.Instance().getWorkstationTypes();
        for(java.util.Map.Entry<String, org.skysongdev.skysongCrafting.data.workstations.Workstation> entry : types.entrySet()){
            if(entry.getKey().equalsIgnoreCase(key)) return entry.getValue();
        }
        return null;
    }

    /** The yellow button for an assembly craft whose tiers or budgets don't fit, or that a listener refused. */
    private static ItemStack assemblyRefusedButton(AssemblyRecipeInstance.BudgetCheck check){
        MiniMessage mm = SkysongCrafting.GetMM();
        ItemStack button = new ItemStack(GUIUtils.Instance().GUI_CRAFT_CONDITIONS_NOT_MET_BUTTON);
        List<Component> lines = new ArrayList<>();
        if(check.refusal() != null){
            lines.add(check.refusal().colorIfAbsent(net.kyori.adventure.text.format.NamedTextColor.YELLOW));
        }
        for(String failure : check.failures()) lines.add(mm.deserialize("<yellow>" + mm.escapeTags(failure)));
        for(String source : check.sources()) lines.add(mm.deserialize("<gold>").append(mm.deserialize(source)));
        return withLore(button, lines);
    }

    /** The budgets as the green button shows them, such as {@code Meal space: 3 / 5}, then any listener changes. */
    private static List<Component> budgetLines(AssemblyRecipeInstance.BudgetCheck check){
        MiniMessage mm = SkysongCrafting.GetMM();
        List<Component> lines = new ArrayList<>();
        for(AssemblyBudget budget : check.budgets()){
            lines.add(mm.deserialize("<gray>" + mm.escapeTags(budget.name()) + ": <white>"
                    + org.skysongdev.skysongCrafting.data.recipe.assembly.Budget.number(budget.used()) + " / "
                    + org.skysongdev.skysongCrafting.data.recipe.assembly.Budget.number(budget.capacity())));
        }
        // Source labels are the listeners' own MiniMessage.
        for(String source : check.sources()) lines.add(mm.deserialize("<gold>").append(mm.deserialize(source)));
        return lines;
    }

    /** A copy of the item with these lines added under its lore, not italic; the item itself when there are none. */
    private static ItemStack withLore(ItemStack item, List<Component> lines){
        if(lines.isEmpty()) return item;
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
        for(Component line : lines) lore.add(line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        meta.lore(lore);
        copy.setItemMeta(meta);
        return copy;
    }

    /**
     * The craft button with what other plugins would change, from {@link CraftRollEvent} and {@link CraftYieldEvent}
     * fired as previews. Unchanged when nothing applies; the refusal button with the cancel message when the yield
     * event is cancelled. The GUI is shared, so the button shows the preview of the player who last updated it.
     */
    private ItemStack previewButton(Player player, RecipeInstance recipe){
        try {
            return buildPreviewButton(player, recipe);
        } catch (RuntimeException e) {
            // A broken preview must never stop the button from being drawn.
            SkysongCrafting.Instance().getLogger().warning("Craft button preview failed for recipe '" + recipe.getId() + "': " + e);
            return recipe.getDisplayItem();
        }
    }

    private ItemStack buildPreviewButton(Player player, RecipeInstance recipe){
        MiniMessage mm = SkysongCrafting.GetMM();
        WorkstationInfo workstationInfo = reference == null ? null : reference.toInfo();
        OutputInstance output = recipe.getResults();

        RollCalculator.Plan plan = null;
        List<RollEntry> rollEntries = List.of();
        if(output instanceof RandomOutput random){
            rollEntries = random.rollEntries();
            plan = rollPlan(player, workstationInfo, recipe, random, true);
        }

        // Nothing is rolled or run in a preview: one result per entry (per roll for random outputs); composite none.
        List<YieldResult> results = new ArrayList<>();
        if(output.getOutputType() != OutputType.COMPOSITE){
            for(TemplateItem entry : output.getOutputItems()){
                SkysongApis.items().templates().create(entry.templateId()).ifPresent(item ->
                        results.add(new YieldResult(item, entry.amount(), entry.outputTags(), entry.entryIndex())));
            }
        }
        CraftYieldEvent yieldEvent = new CraftYieldEvent(player, workstationInfo, recipe.toInfo(), true, recipe.isYieldLocked(), results);
        Bukkit.getPluginManager().callEvent(yieldEvent);

        if(yieldEvent.isCancelled()){
            ItemStack refused = new ItemStack(GUIUtils.Instance().GUI_CRAFT_CONDITIONS_NOT_MET_BUTTON);
            ItemMeta meta = refused.getItemMeta();
            Component reason = yieldEvent.getCancelMessage().orElse(mm.deserialize("<yellow>This craft is refused right now."));
            meta.lore(List.of(reason.colorIfAbsent(net.kyori.adventure.text.format.NamedTextColor.YELLOW)
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)));
            refused.setItemMeta(meta);
            return refused;
        }

        List<Component> lines = new ArrayList<>();
        java.util.Map<String, List<String>> bySource = new java.util.LinkedHashMap<>();
        YieldSettings settings = YieldSettings.current();
        for(YieldResult result : yieldEvent.getResults()){
            List<YieldModifier> applied = YieldCalculator.applicable(calculatorResult(result), yieldEvent.getModifiers(), yieldEvent.isLocked());
            if(applied.isEmpty()) continue;
            String amount = PreviewText.amount(result.baseAmount(), YieldCalculator.exact(result.baseAmount(), applied), settings);
            lines.add(mm.deserialize("<gray>").append(result.item().effectiveName())
                    .append(mm.deserialize("<gray>: " + result.baseAmount() + " → <green>" + amount + (plan != null ? " <gray>per roll" : ""))));
            for(YieldModifier modifier : applied){
                List<String> values = bySource.computeIfAbsent(modifier.source().label(), k -> new ArrayList<>());
                String value = PreviewText.value(modifier);
                if(!values.contains(value)) values.add(value);
            }
        }
        if(plan != null && !plan.applied().isEmpty()){
            List<Double> base = RollCalculator.base(rollEntries, ((RandomOutput) output).baseRolls()).chances();
            for(int i = 0; i < rollEntries.size(); i++){
                double before = base.get(i);
                double after = plan.chances().get(i);
                if(Math.abs(before - after) < 1e-9) continue;
                lines.add(mm.deserialize("<gray>" + mm.escapeTags(rollEntries.get(i).templateId()) + " chance: "
                        + PreviewText.percent(before) + " → <green>" + PreviewText.percent(after)));
            }
            RollRange baseRolls = ((RandomOutput) output).baseRolls();
            if(!baseRolls.equals(plan.rolls())){
                lines.add(mm.deserialize("<gray>Rolls: " + baseRolls.min() + "-" + baseRolls.max() + " → <green>"
                        + plan.rolls().min() + "-" + plan.rolls().max()));
            }
            for(RollModifier modifier : plan.applied()){
                List<String> values = bySource.computeIfAbsent(modifier.source().label(), k -> new ArrayList<>());
                String value = PreviewText.value(modifier);
                if(!values.contains(value)) values.add(value);
            }
        }
        if(lines.isEmpty() && bySource.isEmpty()) return recipe.getDisplayItem();

        ItemStack button = recipe.getDisplayItem().clone();
        ItemMeta meta = button.getItemMeta();
        List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
        lore.addAll(lines);
        for(java.util.Map.Entry<String, List<String>> source : bySource.entrySet()){
            if(source.getKey().isBlank()) continue;
            // The label is the listener's own MiniMessage.
            lore.add(mm.deserialize("<gold>" + String.join(", ", source.getValue()) + " </gold>").append(mm.deserialize(source.getKey())));
        }
        List<Component> plain = new ArrayList<>();
        for(Component line : lore) plain.add(line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        meta.lore(plain);
        button.setItemMeta(meta);
        return button;
    }

    public boolean ScanAndUpdateInputSlot(){
        ArrayList<String> previousInput = new ArrayList<>(inputSlot);
        inputSlot.clear();
        for(int slot : inputSlotReferences){
            String craftingId = SkysongApis.craftingId(inventory.getItem(slot));
            inputSlot.add(craftingId == null ? "" : craftingId);
        }
        return !previousInput.equals(inputSlot);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    /** Slots players put ingredients (or the item to restyle) in. */
    public List<Integer> getInputSlots() {
        return inputSlotReferences == null ? List.of() : List.copyOf(inputSlotReferences);
    }

    /** Slots crafted results land in; empty for menus without any. */
    public List<Integer> getOutputSlots() {
        return outputSlotReferences == null ? List.of() : List.copyOf(outputSlotReferences);
    }

    /**
     * Crafting order, chosen so a failure can never cost or duplicate items:
     * 1. copy the marked inputs; 2. run the output on the copies; 3. ask {@link CraftYieldEvent} how much to make
     * (it may refuse the craft) and build every result stack; 4. let internal listeners finish the stacks
     * ({@link CraftingEvent}: random ids); 5. only then consume the materials; 6. place the results, dropping at the
     * player's feet whatever doesn't fit; 7. announce the finished craft ({@link CraftFinishedEvent}).
     * Steps 1-4 touch nothing in the grid, so if any of them fails the craft is refused and the grid is untouched.
     */
    public void CraftItem(Player player){
        if(foundRecipes.isEmpty())
            return;
        RecipeInstance recipe = foundRecipes.get(recipeIndex);

        // Re-check conditions at craft time: the grid may have changed since the button was drawn.
        String conditionFailure = recipe.checkConditions(inputSlotReferences, inventory);
        if(conditionFailure != null){
            player.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Could not craft: <gray>" + conditionFailure));
            return;
        }

        RecipeInfo recipeInfo = recipe.toInfo();
        WorkstationInfo workstationInfo = reference == null ? null : reference.toInfo();
        List<org.skysongdev.skysongCrafting.api.AssemblyBudget> budgets = List.of();
        if(recipe instanceof AssemblyRecipeInstance assembly){
            AssemblyRecipeInstance.BudgetCheck check = assembly.checkBudgets(player, workstationInfo, false, inputSlotReferences, inventory);
            if(!check.passed()){
                Component reason = check.refusal() != null ? check.refusal()
                        : Component.text(String.join(", ", check.failures()));
                player.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Could not craft: <gray>").append(reason));
                return;
            }
            budgets = check.budgets();
        }
        ArrayList<MarkedItem> markedItems = recipe.collectMarkedItems(inputSlotReferences, inventory);

        List<ResultItem> produced;
        List<RollModifier> rollChanges = List.of();
        try {
            if(recipe.getResults() instanceof RandomOutput random){
                // Other plugins may change the chances and the number of rolls before anything is rolled.
                RollCalculator.Plan plan = rollPlan(player, workstationInfo, recipe, random, false);
                rollChanges = plan.applied();
                produced = random.roll(plan);
            } else {
                produced = recipe.getResults().getOutput(markedItems, budgets);
            }
        } catch (OutputException e) {
            player.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Could not craft: <gray>" + e.getMessage()));
            SkysongCrafting.Instance().getLogger().warning("Craft refused for " + player.getName() + " (recipe '" + recipe.getId() + "'): " + e.getMessage());
            return;
        } catch (RuntimeException e) {
            player.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Could not craft: <gray>an internal error occurred, please report it."));
            SkysongCrafting.Instance().getLogger().severe("Craft failed for " + player.getName() + " while generating results: " + e);
            e.printStackTrace();
            return;
        }

        // Other plugins may change the amounts (or refuse the craft) before anything is used.
        CraftYieldEvent yieldEvent = new CraftYieldEvent(player, workstationInfo, recipeInfo,
                false, recipe.isYieldLocked(), yieldResults(produced));
        Bukkit.getPluginManager().callEvent(yieldEvent);
        if(yieldEvent.isCancelled()){
            Component reason = yieldEvent.getCancelMessage().orElse(Component.text("this craft was refused."));
            player.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Could not craft: <gray>").append(reason));
            return;
        }

        YieldSettings settings = YieldSettings.current();
        List<YieldOutcome> outcomes = new ArrayList<>();
        ArrayList<ItemStack> results = new ArrayList<>();
        for(int i = 0; i < produced.size(); i++){
            ResultItem result = produced.get(i);
            YieldResult yieldResult = yieldEvent.getResults().get(i);
            YieldCalculator.Outcome outcome = YieldCalculator.compute(calculatorResult(yieldResult), yieldEvent.getModifiers(), yieldEvent.isLocked(),
                    settings, ThreadLocalRandom.current()::nextDouble);
            outcomes.add(new YieldOutcome(result.item(), result.amount(), outcome.finalAmount(), result.outputTags(),
                    result.entryIndex(), outcome.applied()));
            // Never more than a stack per ItemStack: a large result becomes several stacks.
            for(int amount : YieldCalculator.splitStacks(outcome.finalAmount(), result.item().getMaxStackSize())){
                ItemStack stack = result.item().clone();
                stack.setAmount(amount);
                results.add(stack);
            }
        }

        Bukkit.getPluginManager().callEvent(new CraftingEvent(recipe, results, inputSlotReferences, outputSlotReferences, player, inventory));
        // Copied before consuming: the public event reports the ingredients as they were.
        List<ItemStack> ingredients = new ArrayList<>();
        for(int slot : inputSlotReferences){
            ItemStack item = inventory.getItem(slot);
            if(item != null && !item.getType().isAir()) ingredients.add(item.clone());
        }
        // Copied before placing: a placed stack can merge into one already in an output slot.
        List<ItemStack> madeResults = new ArrayList<>();
        for(ItemStack result : results) madeResults.add(result.clone());
        recipe.ConsumeMaterials(inputSlotReferences, inventory);

        for(ItemStack newItem : results){
            boolean added = false;
            for(int slot : outputSlotReferences){
                ItemStack currentItem = inventory.getItem(slot);
                if(currentItem == null || currentItem.getType() == org.bukkit.Material.AIR){
                    added = true;
                    inventory.setItem(slot, newItem);
                    break;
                } else if(currentItem.isSimilar(newItem) && currentItem.getAmount() + newItem.getAmount() <= currentItem.getMaxStackSize()){
                    added = true;
                    currentItem.setAmount(currentItem.getAmount() + newItem.getAmount());
                    inventory.setItem(slot, currentItem);
                    break;
                }
            }
            if(!added){
                giveOrDrop(player, newItem);
            }
        }

        if(reference != null){
            Bukkit.getPluginManager().callEvent(new CraftFinishedEvent(player, reference.toInfo(), recipeInfo, madeResults, ingredients, outcomes, rollChanges));
        }

        String soundName = recipe.getCraftingSound();
        if (soundName != null && !soundName.isBlank()) {
            try {
                String key = soundName.toLowerCase(Locale.ROOT);
                org.bukkit.Sound bSound = Registry.SOUND_EVENT.get(new NamespacedKey("minecraft", key));
                if (bSound != null) {
                    player.playSound(player.getLocation(), bSound, 1.0f, 1.0f);
                } else {
                    Bukkit.getLogger().warning("Sound not found: " + soundName);
                }
            } catch (IllegalArgumentException e) {
                Bukkit.getLogger().warning("Invalid sound key: " + soundName);
            }
        }

        CheckForRecipes(player);
    }

    /** Recipes already warned about for a roll whose weights all ended up 0, so the log says it once per recipe. */
    private static final Set<String> WARNED_ZERO_WEIGHTS = new HashSet<>();

    /** Fires {@link CraftRollEvent} for a random output and combines what its listeners asked for. */
    protected static RollCalculator.Plan rollPlan(Player player, WorkstationInfo workstation, RecipeInstance recipe,
                                                  RandomOutput output, boolean preview){
        CraftRollEvent event = new CraftRollEvent(player, workstation, recipe.toInfo(), preview, output.rollEntries(), output.baseRolls());
        Bukkit.getPluginManager().callEvent(event);
        RollCalculator.Plan plan = RollCalculator.plan(event.getEntries(), event.getBaseRolls(), event.getModifiers());
        if(plan.fellBack() && WARNED_ZERO_WEIGHTS.add(recipe.getId())){
            SkysongCrafting.Instance().getLogger().warning("Recipe '" + recipe.getId() + "': roll modifiers set every entry's weight to 0;"
                    + " using the base chances instead. (Logged once per recipe.)");
        }
        return plan;
    }

    private static YieldCalculator.Result calculatorResult(YieldResult result){
        return new YieldCalculator.Result(result.baseAmount(), result.outputTags(), result.entryIndex());
    }

    /** The results as {@link CraftYieldEvent} shows them, in the same order. */
    private static List<YieldResult> yieldResults(List<ResultItem> produced){
        List<YieldResult> results = new ArrayList<>();
        for(ResultItem result : produced){
            results.add(new YieldResult(result.item(), result.amount(), result.outputTags(), result.entryIndex()));
        }
        return results;
    }

    /** Puts the item in the player's inventory; whatever doesn't fit drops at their feet instead of being lost. */
    protected static void giveOrDrop(Player player, ItemStack item){
        for(ItemStack leftover : player.getInventory().addItem(item).values()){
            player.getWorld().dropItem(player.getLocation(), leftover);
        }
    }

    public void ReturnItems(Player player){
        for(int slot : inputSlotReferences){
            ItemStack item = inventory.getItem(slot);
            if(item != null && item.getType() != org.bukkit.Material.AIR){
                giveOrDrop(player, item);
            }
            inventory.clear(slot);
        }
        for(int slot : outputSlotReferences){
            ItemStack item = inventory.getItem(slot);
            if(item != null && item.getType() != org.bukkit.Material.AIR){
                giveOrDrop(player, item);
            }
            inventory.clear(slot);
        }
        CheckForRecipes(player);
    }


    public abstract void CheckForRecipes(Player player);
    protected abstract void SetupGUI();
}
