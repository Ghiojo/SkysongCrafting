package org.skysongdev.skysongCrafting.utils;

import org.skysongdev.skysongCrafting.data.variants.VariantSet;
import org.skysongdev.skysongCrafting.data.menus.MenuLayout;
import org.skysongdev.skysongCrafting.data.tiers.TierLadder;
import org.skysongdev.skysongCrafting.data.MaterialCount;
import org.bukkit.inventory.Inventory;
import org.skysongdev.skysongCrafting.data.recipe.RecipeInstance;
import org.skysongdev.skysongCrafting.data.recipe.assembly.AssemblyRecipeInstance;
import org.skysongdev.skysongCrafting.data.workstations.Workstation;
import org.skysongdev.skysongCrafting.data.workstations.WorkstationReference;

import java.util.*;

public class Utils {
    private static Utils instance;

    // Workbench Recipes
    private static Map<ArrayList<String>, ArrayList<RecipeInstance>> shapedRecipeMap;
    //TODO: When creating the ArrayLists for MaterialCounts, it should make sure the order of the materials is in alphabetical order by ID.
    private static Map<ArrayList<MaterialCount>, ArrayList<RecipeInstance>> shapelessRecipeMap;

    // Assembly recipes, matched by rule; highest priority first, then by id.
    private static final List<AssemblyRecipeInstance> assemblyRecipes = new ArrayList<>();
    private final Map<String, TierLadder> tierLadders = new java.util.LinkedHashMap<>();
    private final Map<String, MenuLayout> menuLayouts = new java.util.LinkedHashMap<>();
    private final Map<String, VariantSet> variantSets = new java.util.LinkedHashMap<>();

    //Workstation Types
    private static Map<String, Workstation> workstationTypes;

    //Workstation References
    private static Map<ArrayList<Integer>, ArrayList<WorkstationReference>> workstationReferences;

    //Tag Map
    public static Map<String, ArrayList<String>> tagMap;

    // SkysongItems string tags SkysongCrafting registers: crafting_key and every random_id output's tag.
    private static final Set<String> requiredStringTags = new LinkedHashSet<>();

    /** The SkysongItems string tags SkysongCrafting needs, lowercase. Filled while recipes load. */
    public Set<String> getRequiredStringTags() {
        return requiredStringTags;
    }

    public Map<ArrayList<String>, ArrayList<RecipeInstance>> getShapedRecipeMap() {
        return shapedRecipeMap;
    }

    public Map<ArrayList<MaterialCount>, ArrayList<RecipeInstance>> getShapelessRecipeMap() {
        return shapelessRecipeMap;
    }

    /** Every loaded assembly recipe, highest priority first, then by id. */
    public List<AssemblyRecipeInstance> getAssemblyRecipes() {
        return assemblyRecipes;
    }

    /** Adds an assembly recipe, keeping the list ordered by priority (highest first), then by id. */
    public void addAssemblyRecipe(AssemblyRecipeInstance recipe) {
        assemblyRecipes.add(recipe);
        assemblyRecipes.sort(Comparator.comparingInt(AssemblyRecipeInstance::getPriority).reversed()
                .thenComparing(AssemblyRecipeInstance::getId));
    }

    /** The assembly recipes for this station type whose roles the grid fits, in list order. */
    public List<RecipeInstance> findAssemblyRecipes(String tableType, List<Integer> inputSlots, Inventory inventory) {
        List<RecipeInstance> found = new ArrayList<>();
        for (AssemblyRecipeInstance recipe : assemblyRecipes) {
            if (recipe.isForTable(tableType) && recipe.match(inputSlots, inventory) != null) found.add(recipe);
        }
        return found;
    }

    /** Tier ladders by file name without extension (tiers/cooking_ingredients.yml is cooking_ingredients). */
    public Map<String, TierLadder> getTierLadders() {
        return tierLadders;
    }

    /** Variant station menus by file name without extension (menus/variant_default.yml is variant_default). */
    public Map<String, MenuLayout> getMenuLayouts() {
        return menuLayouts;
    }

    /** Variant sets by file name without extension (variants/dish_plating.yml is dish_plating). */
    public Map<String, VariantSet> getVariantSets() {
        return variantSets;
    }

    public Map<String, ArrayList<String>> getTagMap() {
        return tagMap;
    }

    public Map<String, Workstation> getWorkstationTypes() {
        return workstationTypes;
    }

    /**
     * The workstation type with this workstations.yml id, ignoring case, or {@code null}.
     * An exact match wins, so ids that differ only in case still each work when typed exactly.
     */
    public Workstation findWorkstationType(String id) {
        return findIgnoringCase(workstationTypes, id);
    }

    /** {@code map.get(key)}, else the value of the first key equal to it ignoring case; {@code null} if none. */
    public static <V> V findIgnoringCase(Map<String, V> map, String key) {
        if (key == null) return null;
        V exact = map.get(key);
        if (exact != null) return exact;
        for (Map.Entry<String, V> entry : map.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) return entry.getValue();
        }
        return null;
    }

    public static Utils Instance(){
        if(instance == null){
            instance = new Utils();
        }
        return instance;
    }

    public static Map<ArrayList<Integer>, ArrayList<WorkstationReference>> getWorkstationReferences(){
        return Instance().workstationReferences;
    }

    private Utils() {
        instance = this;
        shapedRecipeMap = new HashMap<>();
        shapelessRecipeMap = new HashMap<>();
        workstationTypes = new HashMap<>();
        workstationReferences = new HashMap<>();
        tagMap = new HashMap<>();
    }


    public ArrayList<MaterialCount> inputToMaterialCountList(ArrayList<String> input) {
        ArrayList<MaterialCount> result = new ArrayList<>();
        if (input == null || input.isEmpty()) return result;

        // Usar un mapa para agrupar por id (case-insensitive usando el id en la forma original)
        Map<String, MaterialCount> map = new HashMap<>();

        for (String raw : input) {
            if (raw == null) continue;
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) continue;

            String id;
            int amount = 1;

            String[] parts = trimmed.split("\\*", 2); // dividir en como máximo 2 partes
            id = parts[0].trim();
            if (parts.length == 2) {
                try {
                    amount = Integer.parseInt(parts[1].trim());
                    if (amount < 1) amount = 1;
                } catch (NumberFormatException e) {
                    // Si no es un número válido, usar 1
                    amount = 1;
                }
            }

            // Si ya existe el mismo id (ignorando mayúsculas), sumar la cantidad
            // Mantener la primera forma de id encontrada como getId()
            String key = id.toLowerCase(Locale.ROOT);
            MaterialCount existing = map.get(key);
            if (existing == null) {
                map.put(key, new MaterialCount(id, amount));
            } else {
                existing.setCount(existing.getCount() + amount);
            }
        }

        result.addAll(map.values());

        // Ordenar alfabéticamente por getId(), case-insensitive
        result.sort(Comparator.comparing(mc -> mc.getId(), String.CASE_INSENSITIVE_ORDER));

        return result;
    }

    public static List<List<String>> generateTagCombinations(ArrayList<String> inputTags) {
        ArrayList<List<String>> options = new ArrayList<>();
        for(String material : inputTags){
            if (material.startsWith("#")) {
                String tag = material.substring(1);
                List<String> tagItems = org.skysongdev.skysongCrafting.utils.Utils.Instance().tagMap.get(tag);
                if (tagItems == null || tagItems.isEmpty()) {
                    tagItems = List.of("");
                }
                options.add(tagItems);
            } else {
                options.add(List.of(material));
            }
        }

        List<List<String>> combinations = new ArrayList<>();
        combinations.add(new ArrayList<>());

        for (List<String> option : options) {
            List<List<String>> newCombinations = new ArrayList<>();
            for (List<String> combination : combinations) {
                for (String item : option) {
                    List<String> newCombination = new ArrayList<>(combination);
                    newCombination.add(item);
                    newCombinations.add(newCombination);
                }
            }
            combinations = newCombinations;
        }

        return combinations;
    }

    public ArrayList<WorkstationReference> addOrReplaceWorkstationReference(ArrayList<WorkstationReference> list, WorkstationReference newRef) {
        if (newRef == null) {
            return (list != null) ? list : new ArrayList<>();
        }

        if (list == null) {
            list = new ArrayList<>();
            list.add(newRef);
            return list;
        }

        String newWorld = newRef.getWorldName();

        for (int i = 0; i < list.size(); i++) {
            WorkstationReference existing = list.get(i);
            if (existing == null) continue;
            String existingWorld = existing.getWorldName();

            if ((newWorld == null && existingWorld == null) ||
                    (newWorld != null && newWorld.equals(existingWorld))) {
                list.set(i, newRef);
                return list; // reemplazado
            }
        }

        // no se encontró coincidencia por world, añadir al final
        list.add(newRef);
        return list;
    }

    public ArrayList<WorkstationReference> removeWorkstationReferenceByWorld(ArrayList<WorkstationReference> list, String worldName) {
        if (list == null || worldName == null) return list;

        var it = list.iterator();
        while (it.hasNext()) {
            WorkstationReference ref = it.next();
            if (ref == null) continue;
            String refWorld = ref.getWorldName();

            if ((refWorld == null && worldName == null) ||
                    (refWorld != null && refWorld.equals(worldName))) {
                it.remove();
            }
        }

        return list.isEmpty() ? null : list;
    }

    public WorkstationReference getWorkstationReferenceByWorld(ArrayList<WorkstationReference> list, String worldName) {
        if (list == null) return null;

        for (WorkstationReference ref : list) {
            if (ref == null) continue;
            String refWorld = ref.getWorldName();
            if ((refWorld == null && worldName == null) ||
                    (refWorld != null && refWorld.equals(worldName))) {
                return ref;
            }
        }

        return null;
    }
}
