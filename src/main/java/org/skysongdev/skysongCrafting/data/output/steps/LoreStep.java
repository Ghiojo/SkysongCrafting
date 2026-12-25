package org.skysongdev.skysongCrafting.data.output.steps;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.output.utils.PlaceholderParser;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongitems.api.ExtraLorePosition;
import org.skysongdev.skysongitems.api.ItemLore;
import org.skysongdev.skysongitems.api.LoreSection;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Puts SkysongCrafting's own lore lines on the pivot item, or takes them off, through SkysongItems'
 * {@link ItemLore}: lines such as "Forged by Mira" that SkysongItems keeps through every lore redraw.
 * <pre>
 *   - type: lore
 *     operation: set | remove
 *     lines:                              # set only, MiniMessage, at most 10
 *       - "<gray>Forged at {pivot;tag:forge_name}"
 *     position: after_traits              # optional, see Position
 *     joined: false                       # optional: true draws the lines against the section, no blank line
 * </pre>
 * {@code {reference;data}} inside a line is replaced by that placeholder's value at craft time,
 * e.g. {@code {marked:0;tag:maker}}; the value is shown as plain text.
 * <p>
 * SkysongItems keeps one set of lines per plugin on an item, so {@code set} replaces the lines an
 * earlier SkysongCrafting craft put there, and {@code remove} takes them off. Lines don't survive a
 * transform, and saved items don't carry them (a SkysongItems rule).
 */
public class LoreStep extends OutputStep {
    public enum Operation { SET, REMOVE }

    /** Where the lines go: after the traits, or above or below one of the item's lore sections. */
    public enum Position {
        AFTER_TRAITS,
        ABOVE_PHYSICAL, BELOW_PHYSICAL,
        ABOVE_FUNCTIONAL, BELOW_FUNCTIONAL,
        ABOVE_SKILL, BELOW_SKILL;

        ExtraLorePosition toSkysongItems() {
            return switch (this) {
                case AFTER_TRAITS -> ExtraLorePosition.afterTraits();
                case ABOVE_PHYSICAL -> ExtraLorePosition.above(LoreSection.PHYSICAL);
                case BELOW_PHYSICAL -> ExtraLorePosition.below(LoreSection.PHYSICAL);
                case ABOVE_FUNCTIONAL -> ExtraLorePosition.above(LoreSection.FUNCTIONAL);
                case BELOW_FUNCTIONAL -> ExtraLorePosition.below(LoreSection.FUNCTIONAL);
                case ABOVE_SKILL -> ExtraLorePosition.above(LoreSection.SKILL);
                case BELOW_SKILL -> ExtraLorePosition.below(LoreSection.SKILL);
            };
        }
    }

    /** The most lines one plugin can put on an item, {@link ItemLore#MAX_LINES}. */
    public static final int MAX_LINES = 10;

    /** A placeholder written inside a line: {@code {reference;data}}. */
    private static final Pattern INLINE_PLACEHOLDER = Pattern.compile("\\{([^{}]*;[^{}]*)}");

    private final Operation operation;
    private final List<String> lines;
    private final Position position;
    private final boolean joined;

    public LoreStep(Operation operation, List<String> lines, Position position, boolean joined) {
        if (operation == Operation.SET && (lines.isEmpty() || lines.size() > MAX_LINES)) {
            throw new IllegalArgumentException("'set' needs between 1 and " + MAX_LINES + " lines");
        }
        this.operation = operation;
        this.lines = List.copyOf(lines);
        this.position = position;
        this.joined = joined;
    }

    public Operation getOperation() {
        return operation;
    }

    public List<String> getLines() {
        return lines;
    }

    public Position getPosition() {
        return position;
    }

    public boolean isJoined() {
        return joined;
    }

    @Override
    public String getType() {
        return "lore";
    }

    @Override
    public StepData execute(StepData stepData) throws OutputException {
        ItemStack item = requirePivot(stepData);
        try {
            // Detached: the lines are stored; the save step's rebuild draws them.
            ItemLore lore = SkysongApis.items().detached().lore();
            switch (operation) {
                case SET -> lore.setExtra(SkysongCrafting.Instance(), item, position.toSkysongItems(),
                        render(stepData), joined);
                case REMOVE -> lore.removeExtra(SkysongCrafting.Instance(), item);
            }
        } catch (IllegalArgumentException e) {
            throw new OutputException("SkysongItems refused the lore lines: " + e.getMessage());
        } catch (AbstractMethodError | NoSuchMethodError | NoClassDefFoundError e) {
            throw new OutputException("lore lines need SkysongItems 1.4.0 or newer on the server");
        }
        stepData.setPivotItem(item);
        return stepData;
    }

    private List<Component> render(StepData stepData) throws OutputException {
        MiniMessage miniMessage = MiniMessage.miniMessage();
        List<Component> rendered = new ArrayList<>(lines.size());
        for (String line : lines) {
            rendered.add(miniMessage.deserialize(fillPlaceholders(line, stepData))
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return rendered;
    }

    /**
     * Replaces every {@code {reference;data}} in the line with its value, escaped so a value
     * read from an item can't add MiniMessage formatting of its own.
     */
    private static java.util.Map<String, String> escaped(java.util.Map<String, String> variables) {
        java.util.Map<String, String> safe = new java.util.HashMap<>();
        variables.forEach((k, v) -> safe.put(k, MiniMessage.miniMessage().escapeTags(v)));
        return safe;
    }

    static String fillPlaceholders(String line, StepData stepData) throws OutputException {
        // variables such as {color} first; their values are plain text
        Matcher matcher = INLINE_PLACEHOLDER.matcher(PlaceholderParser.substitute(line, escaped(stepData.getVariables())));
        StringBuilder filled = new StringBuilder();
        while (matcher.find()) {
            String value = MiniMessage.miniMessage().escapeTags(PlaceholderParser.resolve(matcher.group(1), stepData));
            matcher.appendReplacement(filled, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(filled);
        return filled.toString();
    }
}
