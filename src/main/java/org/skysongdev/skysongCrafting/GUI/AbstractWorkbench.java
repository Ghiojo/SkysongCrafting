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
import org.skysongdev.skysongCrafting.api.RollModifier;
import org.skysongdev.skysongCrafting.api.WorkstationInfo;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.api.YieldOutcome;
import org.skysongdev.skysongCrafting.api.YieldResult;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.item.ResultItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.RandomOutput;
import org.skysongdev.skysongCrafting.data.recipe.RecipeInstance;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;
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
import java.util.Objects;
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
        // "ANY" means the recipe can be crafted on any workbench type. (The old condition had this inverted.)
        String requiredTable = foundRecipes.get(recipeIndex).getCraftingTableType();
        if(!Objects.equals(requiredTable, type) && !"ANY".equalsIgnoreCase(requiredTable)){
            inventory.setItem(craftingButtonLocation, GUIUtils.Instance().GUI_CRAFT_WRONG_WORKBENCH_BUTTON);
            return;
        }
        inventory.setItem(craftingButtonLocation, foundRecipes.get(recipeIndex).getDisplayItem());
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

        ArrayList<MarkedItem> markedItems = recipe.collectMarkedItems(inputSlotReferences, inventory);
        RecipeInfo recipeInfo = recipe.toInfo();
        WorkstationInfo workstationInfo = reference == null ? null : reference.toInfo();

        List<ResultItem> produced;
        List<RollModifier> rollChanges = List.of();
        try {
            if(recipe.getResults() instanceof RandomOutput random){
                // Other plugins may change the chances and the number of rolls before anything is rolled.
                RollCalculator.Plan plan = rollPlan(player, workstationInfo, recipe, random, false);
                rollChanges = plan.applied();
                produced = random.roll(plan);
            } else {
                produced = recipe.getResults().getOutput(markedItems);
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
            YieldCalculator.Outcome outcome = YieldCalculator.compute(yieldResult, yieldEvent.getModifiers(), yieldEvent.isLocked(),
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
