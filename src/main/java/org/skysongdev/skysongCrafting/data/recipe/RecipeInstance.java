package org.skysongdev.skysongCrafting.data.recipe;

import org.skysongdev.skysongCrafting.data.menus.MenuItems;
import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.OutputInstance;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.utils.GUIUtils;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongitems.api.ItemCharges;
import org.skysongdev.skysongstats.api.CharacterId;
import org.skysongdev.skysongstats.api.SkysongStatsApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

public abstract class RecipeInstance {
    protected OutputInstance results;
    protected ItemStack displayItem;
    protected List<SkillRequirement> skillRequirements;
    protected List<String> craftingTableTypes;
    protected String craftingSound;
    protected List<RecipeCondition> conditions = new ArrayList<>();
    protected String name;
    /** The recipe file's path under recipes/, without extension; see {@link #toInfo()}. */
    protected String id = "";
    /** What the public API says about this recipe (tags, skill ids); set by the loader. */
    protected RecipeInfo info;
    /** {@code yield: locked}: yield modifiers can't change this recipe's amounts. */
    protected boolean yieldLocked;

    public String getCraftingSound() {
        return craftingSound;
    }

    public RecipeInstance(OutputInstance output, ItemSpec displayItem, String recipeName, List<String> craftingTableTypes, String craftingSound, List<SkillRequirement> skillRequirements) {
        this.results = output;
        this.name = recipeName;
        ItemStack buffer = MenuItems.build(displayItem, java.util.Map.of());
        ItemMeta metaBuffer = buffer.getItemMeta();
        PersistentDataContainer metaDataContainer = metaBuffer.getPersistentDataContainer();
        metaBuffer.itemName(SkysongCrafting.GetMM().deserialize(recipeName));
        ArrayList<Component> loreOutput = new ArrayList<>(List.of(SkysongCrafting.GetMM().deserialize("<gray>Recipe Ouputs:")));
        for(String s : output.getOutputStrings()){
            loreOutput.add(SkysongCrafting.GetMM().deserialize(s));
        }
        metaBuffer.lore(loreOutput.stream().toList());
        metaDataContainer.set(GUIUtils.ClickableKey, PersistentDataType.STRING, "craft");
        buffer.setItemMeta(metaBuffer);
        this.displayItem = buffer;
        this.skillRequirements = skillRequirements;
        this.craftingTableTypes = List.copyOf(craftingTableTypes);
        this.craftingSound = craftingSound == null ? "" : craftingSound.toLowerCase(java.util.Locale.ROOT);
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public void setYieldLocked(boolean yieldLocked) {
        this.yieldLocked = yieldLocked;
    }

    /** @return true when yield modifiers can't change this recipe's amounts ({@code yield: locked}) */
    public boolean isYieldLocked() {
        return yieldLocked;
    }

    /** Sets what the public API reports for this recipe; every ingredient combination of one file shares it. */
    public void setInfo(RecipeInfo info) {
        this.info = info;
    }

    /** @return this recipe for the public API */
    public RecipeInfo toInfo() {
        return info != null ? info : new RecipeInfo(id, name, TableTypes.first(craftingTableTypes), java.util.Set.of(), java.util.Set.of(), List.of(),
                RecipeInfo.UNKNOWN_TYPE, craftingTableTypes);
    }

    public ItemStack getDisplayItem() {
        return displayItem;
    }

    /** The workstation types this recipe can be crafted on ({@code table_type}), in file order; {@code [ANY]} for all. */
    public List<String> getCraftingTableTypes(){
        return craftingTableTypes;
    }

    /** Whether this recipe can be crafted on a workstation of this type (its workstations.yml key, any case). */
    public boolean isForTable(String workstationType){
        return TableTypes.allows(craftingTableTypes, workstationType);
    }

    public OutputInstance getResults(){
        return results;
    }

    /**
     * Checks every skill requirement against the character the player is playing now,
     * comparing skill levels (not raw XP). Empty when the recipe has no requirements.
     */
    public List<SkillRequirement.Check> checkSkills(Player player){
        List<SkillRequirement.Check> checks = new ArrayList<>();
        if(skillRequirements.isEmpty()) return checks;
        SkysongStatsApi stats = SkysongApis.stats();
        Optional<CharacterId> character = stats.profiles().active(player.getUniqueId());
        for(SkillRequirement requirement : skillRequirements){
            checks.add(requirement.check(stats.skills(), character));
        }
        return checks;
    }

    public boolean doesPlayerHaveSkillToCraft(Player player){
        for(SkillRequirement.Check check : checkSkills(player)){
            if(!check.met()) return false;
        }
        return true;
    }

    public List<SkillRequirement> getSkillRequirements() {
        return skillRequirements;
    }

    public void setConditions(List<RecipeCondition> conditions) {
        this.conditions = conditions == null ? new ArrayList<>() : conditions;
    }

    public List<RecipeCondition> getConditions() {
        return conditions;
    }

    /**
     * Evaluates the recipe's conditions against the current grid.
     * @return {@code null} when every condition holds (or there are none); otherwise the reason the
     *         recipe cannot be crafted right now, in the same wording as the condition in the file.
     */
    public String checkConditions(ArrayList<Integer> inputSlots, Inventory inventory) {
        if (conditions.isEmpty()) return null;
        StepData data = new StepData(collectMarkedItems(inputSlots, inventory), null, new ArrayList<>());
        for (RecipeCondition condition : conditions) {
            try {
                String failure = condition.test(data);
                if (failure != null) return failure;
            } catch (OutputException e) {
                return e.getMessage();
            }
        }
        return null;
    }

    /**
     * Returns copies of the marked inputs, numbered 0..n-1 in grid order, for the output to read.
     * Called before anything is consumed; must not modify the inventory. Non-marking recipes return an empty list.
     */
    public ArrayList<MarkedItem> collectMarkedItems(ArrayList<Integer> inputSlots, Inventory inventory) {
        return new ArrayList<>();
    }

    /** Removes the consumed materials from the grid. Only called once the output has been produced successfully. */
    public abstract void ConsumeMaterials(ArrayList<Integer> inputSlots, Inventory inventory);

    /** Applies one ingredient's {@link ConsumptionRule} to the item in {@code slot}. */
    protected void consumeSlot(Inventory inventory, int slot, ConsumptionRule rule) {
        ItemStack item = inventory.getItem(slot);
        if (item == null || item.getType() == Material.AIR) return;

        switch (rule.getKind()) {
            case KEEP:
                return;
            case CHARGES: {
                ItemCharges charges = SkysongApis.items().charges();
                OptionalInt current = charges.get(item);
                if (current.isEmpty()) {
                    // The recipe asked for charges on an item that has none: consume it like a normal ingredient
                    // rather than silently keeping it (keeping would make the ingredient free).
                    SkysongCrafting.Instance().getLogger().warning("Recipe wanted to take " + rule.getCharges()
                            + " charge(s) from an item without a charges tag (" + item.getType() + "); consuming one instead.");
                    consumeSlot(inventory, slot, ConsumptionRule.CONSUME_ONE);
                    return;
                }
                // Takes the charges like /si charges add with a negative amount: never below 0,
                // and the item's lore is redrawn by SkysongItems.
                try {
                    charges.add(item, -rule.getCharges());
                } catch (IllegalArgumentException e) {
                    SkysongCrafting.Instance().getLogger().warning("SkysongItems refused to take " + rule.getCharges()
                            + " charge(s) from " + item.getType() + " (" + e.getMessage() + "); consuming one instead.");
                    consumeSlot(inventory, slot, ConsumptionRule.CONSUME_ONE);
                    return;
                }
                inventory.setItem(slot, item);
                return;
            }
            case CONSUME:
            default:
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                    inventory.setItem(slot, item);
                } else {
                    inventory.setItem(slot, null);
                }
        }
    }
}
