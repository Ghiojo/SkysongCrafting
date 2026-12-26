package org.skysongdev.skysongCrafting.data.workstations;

import org.skysongdev.skysongCrafting.GUI.WorkbenchGUIType;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Checks a workstations.yml entry's {@code icon} and {@code gui_layout} before the workstation is built.
 * A bad value falls back to a default with a warning, so one typo never stops {@code /sc reload} or startup,
 * and workstations already placed in the world keep their type.
 */
public final class WorkstationSettings {
    /** Used when a workstation's icon is missing or isn't an item material. */
    public static final String DEFAULT_ICON = "CRAFTING_TABLE";

    private WorkstationSettings() {}

    /**
     * @param key            the workstation's id in workstations.yml, for the warning
     * @param raw            the {@code icon} value, or {@code null}
     * @param materialIsItem whether an upper-case Bukkit material name exists and is an item
     * @return the upper-case material name to use
     */
    public static String icon(String key, String raw, Predicate<String> materialIsItem, Consumer<String> warn) {
        if (raw == null || raw.isBlank()) {
            warn.accept("workstations.yml '" + key + "': no 'icon'; using " + DEFAULT_ICON + ".");
            return DEFAULT_ICON;
        }
        String material = raw.trim().toUpperCase(Locale.ROOT);
        if (!materialIsItem.test(material)) {
            warn.accept("workstations.yml '" + key + "': icon '" + raw.trim() + "' isn't an item material; using "
                    + DEFAULT_ICON + ".");
            return DEFAULT_ICON;
        }
        return material;
    }

    /**
     * @param raw the {@code gui_layout} value, or {@code null} (WORKBENCH)
     * @return the layout to use; WORKBENCH, after a warning, when the value is unknown
     */
    public static WorkbenchGUIType layout(String key, String raw, Consumer<String> warn) {
        if (raw == null || raw.isBlank()) return WorkbenchGUIType.WORKBENCH;
        String value = raw.trim().toUpperCase(Locale.ROOT);
        for (WorkbenchGUIType type : WorkbenchGUIType.values()) {
            if (type.name().equals(value)) return type;
        }
        warn.accept("workstations.yml '" + key + "': unknown gui_layout '" + raw.trim()
                + "' (expected WORKBENCH, SMELTER or VARIANT); using WORKBENCH.");
        return WorkbenchGUIType.WORKBENCH;
    }
}
