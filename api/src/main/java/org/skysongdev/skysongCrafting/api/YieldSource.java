package org.skysongdev.skysongCrafting.api;

import java.util.Objects;

/**
 * Who asked for a yield or roll change, and how the player sees it.
 *
 * @param plugin the plugin that added the change, such as {@code SkysongEconomy}; for logs and records
 * @param label  what the player sees on the craft button next to the change, in MiniMessage, such as
 *               {@code <gold>Ironhand Smithy}. May be empty to show nothing.
 * @since 1.2.0
 */
public record YieldSource(String plugin, String label) {
    public YieldSource {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(label, "label");
        if (plugin.isBlank()) throw new IllegalArgumentException("plugin must not be blank");
    }
}
