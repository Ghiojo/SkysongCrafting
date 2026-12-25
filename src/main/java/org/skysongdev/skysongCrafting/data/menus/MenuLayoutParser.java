package org.skysongdev.skysongCrafting.data.menus;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Reads one {@code menus/} file into a {@link MenuLayout}. A malformed file is skipped ({@code null}, after a
 * warning naming the file and key); stations that use it are then not loaded.
 */
public final class MenuLayoutParser {
    private MenuLayoutParser() {}

    /** Buttons every menu has, with the slots and items used when a file leaves one out. */
    static final Map<String, MenuLayout.Button> DEFAULT_BUTTONS = Map.of(
            "back", new MenuLayout.Button(45, ItemSpec.of("BARRIER", "<red>Back to categories")),
            "previous", new MenuLayout.Button(49, ItemSpec.of("ARROW", "<green>Previous page")),
            "page", new MenuLayout.Button(50, ItemSpec.of("PAPER", "<gray>Page {page} / {pages}")),
            "next", new MenuLayout.Button(51, ItemSpec.of("ARROW", "<green>Next page")),
            "nothing", new MenuLayout.Button(-1, ItemSpec.of("RED_STAINED_GLASS_PANE", "<red>Nothing to change on this item")));

    static final Map<String, String> DEFAULT_LORE = Map.of(
            "locked_skill", "<red>Needs {skill}: {level}",
            "missing_cost", "<red>Missing materials",
            "current", "<green>Current look",
            "click", "<yellow>Click to apply",
            "one_item", "<red>Put in one item at a time");

    static final Map<String, String> DEFAULT_DIALOG = Map.ofEntries(
            Map.entry("title", "Pick a colour"),
            Map.entry("choose", "How do you want to pick the colour?"),
            Map.entry("hex_button", "Type a hex code"),
            Map.entry("dye_button", "Use a dye"),
            Map.entry("field", "Hex code, such as #6B4A2B"),
            Map.entry("preview_button", "Preview"),
            Map.entry("accept_button", "<green>Accept"),
            Map.entry("change_button", "Change colour"),
            Map.entry("cancel_button", "<red>Cancel"),
            Map.entry("preview_text", "{color_hex}"),
            Map.entry("invalid", "<red>'{typed}' isn't a hex code: write six digits, such as #6B4A2B"),
            Map.entry("not_in_palette", "<red>{color_hex} isn't one of the colours this look offers"));

    static final MenuLayout.DyeMenu DEFAULT_DYE_MENU = new MenuLayout.DyeMenu("<dark_gray>Put in a dye", 3, 11, 13,
            Map.of("accept", new MenuLayout.Button(15, ItemSpec.of("LIME_STAINED_GLASS_PANE", "<green>Accept")),
                    "back", new MenuLayout.Button(18, ItemSpec.of("BARRIER", "<red>Back"))),
            ItemSpec.of("GRAY_STAINED_GLASS_PANE", " "));

    /** @param materialExists whether a Bukkit material name exists (a function, so tests need no server) */
    public static MenuLayout parse(String id, ConfigurationSection yaml, Predicate<String> materialExists, Consumer<String> warnings) {
        String prefix = "Menu menus/" + id + ": ";
        try {
            int rows = yaml.getInt("rows", 6);
            if (rows < 1 || rows > 6) throw new IllegalArgumentException("'rows' must be 1 to 6, got " + rows);
            int size = rows * 9;
            String title = yaml.getString("title", "<dark_gray>{station}");
            if (!yaml.isInt("input_slot")) throw new IllegalArgumentException("needs 'input_slot' (a slot number)");
            int input = yaml.getInt("input_slot");
            SlotList.checkSlot(input, size, "input_slot");
            List<Integer> content;
            try {
                content = SlotList.parse(yaml.getString("content_slots"), size);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("'content_slots' " + e.getMessage());
            }

            Map<Integer, String> used = new HashMap<>();
            used.put(input, "input_slot");
            for (int slot : content) claim(used, slot, "content_slots");

            ItemSpec filler = yaml.isConfigurationSection("filler")
                    ? itemSpec(yaml.getConfigurationSection("filler"), "filler", materialExists) : null;

            ConfigurationSection buttonSection = yaml.getConfigurationSection("buttons");
            Map<String, MenuLayout.Button> buttons = new LinkedHashMap<>();
            if (buttonSection != null) {
                for (String name : buttonSection.getKeys(false)) {
                    if (!DEFAULT_BUTTONS.containsKey(name)) {
                        warnings.accept(prefix + "unknown button '" + name + "' (expected " + String.join(", ", DEFAULT_BUTTONS.keySet()) + "); ignored.");
                    }
                }
            }
            for (Map.Entry<String, MenuLayout.Button> def : DEFAULT_BUTTONS.entrySet()) {
                String name = def.getKey();
                ConfigurationSection section = buttonSection == null ? null : buttonSection.getConfigurationSection(name);
                if (section == null) {
                    if (def.getValue().slot() >= 0) SlotList.checkSlot(def.getValue().slot(), size, "default slot of button '" + name + "'; give it a slot");
                    buttons.put(name, def.getValue());
                    continue;
                }
                int slot = -1;
                if (!name.equals("nothing")) {
                    slot = section.isInt("slot") ? section.getInt("slot") : def.getValue().slot();
                    SlotList.checkSlot(slot, size, "button '" + name + "'");
                }
                buttons.put(name, new MenuLayout.Button(slot, itemSpec(section, "button '" + name + "'", materialExists)));
            }
            for (Map.Entry<String, MenuLayout.Button> button : buttons.entrySet()) {
                if (button.getValue().slot() >= 0) claim(used, button.getValue().slot(), "button '" + button.getKey() + "'");
            }

            ConfigurationSection states = yaml.getConfigurationSection("option_states");
            boolean glint = states == null || states.getBoolean("current_glint", true);
            String lockedColor = states == null ? "<red>" : states.getString("locked_name_color", "<red>");
            ItemSpec lockedIcon = null;
            if (states != null && states.isConfigurationSection("locked_icon")) {
                lockedIcon = itemSpec(states.getConfigurationSection("locked_icon"), "option_states.locked_icon", materialExists);
            } else if (states != null && states.isString("locked_icon") && !states.getString("locked_icon").equalsIgnoreCase("none")) {
                throw new IllegalArgumentException("'option_states.locked_icon' must be none or an item (material, name...)");
            }

            Map<String, String> lore = new HashMap<>(DEFAULT_LORE);
            ConfigurationSection loreSection = yaml.getConfigurationSection("option_lore");
            if (loreSection != null) {
                for (String key : loreSection.getKeys(false)) {
                    if (!DEFAULT_LORE.containsKey(key)) {
                        warnings.accept(prefix + "unknown option_lore line '" + key + "' (expected " + String.join(", ", DEFAULT_LORE.keySet()) + "); ignored.");
                        continue;
                    }
                    lore.put(key, loreSection.getString(key, ""));
                }
            }
            Map<String, String> dialog = new HashMap<>(DEFAULT_DIALOG);
            ConfigurationSection dialogSection = yaml.getConfigurationSection("color_dialog");
            if (dialogSection != null) {
                for (String key : dialogSection.getKeys(false)) {
                    if (!DEFAULT_DIALOG.containsKey(key)) {
                        warnings.accept(prefix + "unknown color_dialog text '" + key + "' (expected " + String.join(", ", new java.util.TreeSet<>(DEFAULT_DIALOG.keySet())) + "); ignored.");
                        continue;
                    }
                    dialog.put(key, dialogSection.getString(key, ""));
                }
            }
            MenuLayout.DyeMenu dyeMenu = yaml.isConfigurationSection("dye_menu")
                    ? dyeMenu(yaml.getConfigurationSection("dye_menu"), materialExists) : DEFAULT_DYE_MENU;
            return new MenuLayout(id, title, rows, input, content, filler, buttons,
                    new MenuLayout.OptionStates(glint, lockedColor, lockedIcon), lore, dialog, dyeMenu);
        } catch (IllegalArgumentException e) {
            warnings.accept(prefix + e.getMessage() + ". Menu not loaded; stations using it are not loaded.");
            return null;
        }
    }

    private static MenuLayout.DyeMenu dyeMenu(ConfigurationSection section, Predicate<String> materialExists) {
        MenuLayout.DyeMenu d = DEFAULT_DYE_MENU;
        int rows = section.getInt("rows", d.rows());
        if (rows < 1 || rows > 6) throw new IllegalArgumentException("'dye_menu.rows' must be 1 to 6, got " + rows);
        int size = rows * 9;
        int dye = section.getInt("dye_slot", d.dyeSlot());
        int preview = section.getInt("preview_slot", d.previewSlot());
        SlotList.checkSlot(dye, size, "dye_menu.dye_slot");
        SlotList.checkSlot(preview, size, "dye_menu.preview_slot");
        Map<Integer, String> used = new HashMap<>();
        used.put(dye, "dye_menu.dye_slot");
        claim(used, preview, "dye_menu.preview_slot");
        Map<String, MenuLayout.Button> buttons = new LinkedHashMap<>();
        for (Map.Entry<String, MenuLayout.Button> def : d.buttons().entrySet()) {
            ConfigurationSection b = section.getConfigurationSection("buttons." + def.getKey());
            MenuLayout.Button button = b == null ? def.getValue()
                    : new MenuLayout.Button(b.getInt("slot", def.getValue().slot()), itemSpec(b, "dye_menu button '" + def.getKey() + "'", materialExists));
            SlotList.checkSlot(button.slot(), size, "dye_menu button '" + def.getKey() + "'");
            claim(used, button.slot(), "dye_menu button '" + def.getKey() + "'");
            buttons.put(def.getKey(), button);
        }
        ItemSpec filler = section.isConfigurationSection("filler")
                ? itemSpec(section.getConfigurationSection("filler"), "dye_menu.filler", materialExists) : d.filler();
        return new MenuLayout.DyeMenu(section.getString("title", d.title()), rows, dye, preview, buttons, filler);
    }

    private static void claim(Map<Integer, String> used, int slot, String what) {
        String earlier = used.putIfAbsent(slot, what);
        if (earlier != null) throw new IllegalArgumentException("slot " + slot + " is used by both " + earlier + " and " + what);
    }

    /** Reads an item spec; {@code what} names it in messages. */
    public static ItemSpec itemSpec(ConfigurationSection section, String what, Predicate<String> materialExists) {
        String material = section.getString("material");
        if (material == null || material.isBlank()) throw new IllegalArgumentException(what + " needs a 'material'");
        material = material.trim().toUpperCase(Locale.ROOT);
        if (!materialExists.test(material)) throw new IllegalArgumentException(what + " has unknown material '" + material + "'");
        String itemModel = section.getString("item_model");
        if (itemModel != null && !itemModel.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException(what + " has an 'item_model' that isn't namespace:path in lowercase, got '" + itemModel + "'");
        }
        List<Float> floats = new ArrayList<>();
        List<String> strings = new ArrayList<>();
        List<Boolean> flags = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        ConfigurationSection cmd = section.getConfigurationSection("custom_model_data");
        if (cmd != null) {
            for (Object f : cmd.getList("floats", List.of())) {
                try {
                    floats.add(Float.parseFloat(String.valueOf(f)));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(what + " has a custom_model_data float that isn't a number: '" + f + "'");
                }
            }
            strings.addAll(cmd.getStringList("strings"));
            for (Object b : cmd.getList("flags", List.of())) {
                String text = String.valueOf(b).trim().toLowerCase(Locale.ROOT);
                if (!text.equals("true") && !text.equals("false")) throw new IllegalArgumentException(what + " has a custom_model_data flag that isn't true or false: '" + b + "'");
                flags.add(Boolean.parseBoolean(text));
            }
            for (Object c : cmd.getList("colors", List.of())) {
                colors.add(color(String.valueOf(c), what));
            }
        }
        return new ItemSpec(material, section.getString("name"), section.getStringList("lore"), itemModel, floats, strings, flags, colors);
    }

    /** {@code #RRGGBB}, {@code R,G,B} or an RGB integer. */
    static int color(String written, String what) {
        String text = written.trim();
        try {
            int rgb;
            if (text.startsWith("#") && text.length() == 7) {
                rgb = Integer.parseInt(text.substring(1), 16);
            } else if (text.contains(",")) {
                String[] p = text.split(",");
                if (p.length != 3) throw new NumberFormatException();
                int r = Integer.parseInt(p[0].trim()), g = Integer.parseInt(p[1].trim()), b = Integer.parseInt(p[2].trim());
                if ((r | g | b) < 0 || r > 255 || g > 255 || b > 255) throw new NumberFormatException();
                rgb = (r << 16) | (g << 8) | b;
            } else {
                rgb = Integer.parseInt(text);
            }
            if (rgb < 0 || rgb > 0xFFFFFF) throw new NumberFormatException();
            return rgb;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(what + " has a custom_model_data colour that isn't #RRGGBB, R,G,B or an RGB number: '" + written + "'");
        }
    }
}
