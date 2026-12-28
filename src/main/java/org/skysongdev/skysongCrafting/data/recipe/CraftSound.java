package org.skysongdev.skysongCrafting.data.recipe;

import java.util.Locale;

/**
 * A recipe's {@code sound}: the Minecraft sound key played when it is crafted, such as
 * {@code block.anvil.use}. Pure, so it is tested without a server.
 */
public final class CraftSound {
    /** Played by recipes that leave {@code sound} out. */
    public static final String DEFAULT = "entity.villager.work_toolsmith";

    private CraftSound() { }

    /**
     * @param raw the {@code sound} value as written; {@code null} when the recipe has none
     * @return the sound key to look up, lowercase and without a {@code minecraft:} prefix; {@link #DEFAULT}
     *         when there is none; "" (crafts silently) for {@code ""} or {@code none}
     */
    public static String key(String raw) {
        if (raw == null) return DEFAULT;
        String key = raw.trim().toLowerCase(Locale.ROOT);
        if (key.startsWith("minecraft:")) key = key.substring("minecraft:".length());
        if (key.equals("none")) return "";
        return key;
    }

    /** The warning for a sound key that isn't a Minecraft sound, with a hint for the old enum-style names. */
    public static String unknownWarning(String where, String key) {
        String hint = key.contains(".") ? "" : " Write sound keys with dots, such as block.anvil.use, not enum names like BLOCK_ANVIL_USE.";
        return where + ": sound '" + key + "' isn't a Minecraft sound, so the recipe crafts silently." + hint;
    }
}
