package org.skysongdev.skysongCrafting.data.workstations;

import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.GUI.AbstractWorkbench;
import org.skysongdev.skysongCrafting.GUI.SmeltingGUI;
import org.skysongdev.skysongCrafting.GUI.VariantGUI;
import org.skysongdev.skysongCrafting.GUI.WorkbenchGUI;
import org.skysongdev.skysongCrafting.GUI.WorkbenchGUIType;
import org.skysongdev.skysongCrafting.data.menus.MenuLayout;
import org.skysongdev.skysongCrafting.data.variants.VariantSet;

import java.util.List;

public class Workstation {
    private String id;
    private String type;
    private ItemStack icon;
    private AbstractWorkbench gui;
    /** For VARIANT stations: the menu and the variant sets offered, in order; otherwise null and empty. */
    private final MenuLayout menu;
    private final List<VariantSet> variantSets;

    public Workstation(String type, String icon, WorkbenchGUIType guiLayout, String id) {
        this(type, icon, guiLayout, id, null, List.of());
    }

    public Workstation(String type, String icon, WorkbenchGUIType guiLayout, String id, MenuLayout menu, List<VariantSet> variantSets) {
        this.id = id;
        this.type = type;
        this.icon = new ItemStack(org.bukkit.Material.valueOf(icon.toUpperCase()));
        this.menu = menu;
        this.variantSets = List.copyOf(variantSets);
        switch (guiLayout){
            case WORKBENCH -> this.gui = new WorkbenchGUI(id, this.icon, type, guiLayout);
            case SMELTER -> this.gui =  new SmeltingGUI(id, this.icon, type, guiLayout);
            case VARIANT -> this.gui = new VariantGUI(id, this.icon, type, menu, this.variantSets);
            default -> this.gui = null;
        }
    }

    /** A new workstation of the same type, with its own GUI (each placed workstation has one). */
    public Workstation copy() {
        return new Workstation(type, icon.getType().toString(), gui.getGuiType(), id, menu, variantSets);
    }

    public String getType() {
        return type;
    }
    public ItemStack getIcon() {
        return icon;
    }
    public AbstractWorkbench getGui() {
        return gui;
    }


    /** For VARIANT stations: the sets offered, in the order their categories are listed; otherwise empty. */
    public List<VariantSet> getVariantSets() {
        return variantSets;
    }

    public String getId() {
        return id;
    }
}
