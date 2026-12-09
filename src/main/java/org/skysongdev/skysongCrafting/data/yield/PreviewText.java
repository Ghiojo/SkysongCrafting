package org.skysongdev.skysongCrafting.data.yield;

import org.skysongdev.skysongCrafting.api.RollModifier;
import org.skysongdev.skysongCrafting.api.YieldModifier;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.TreeSet;

/**
 * The texts of the craft button's preview lines (amounts, chances, modifier values). MiniMessage-free plain
 * text, so it is unit-tested; the workbench adds colours and item names.
 */
public final class PreviewText {
    private PreviewText() {
    }

    private static String number(double value) {
        DecimalFormat format = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
        return format.format(value);
    }

    /**
     * What a modified amount comes to, after rounding and clamping, such as {@code 6}, {@code 1.5 → 1 or 2}
     * (chance rounding) or {@code 2.4 → 2} (down).
     *
     * @param base  the base amount (for the upper limit)
     * @param exact the amount before rounding
     */
    public static String amount(int base, double exact, YieldSettings settings) {
        if (settings.rounding() == YieldRounding.CHANCE) {
            int low = YieldCalculator.clamp((long) Math.floor(exact), base, settings);
            int high = YieldCalculator.clamp((long) Math.ceil(exact), base, settings);
            if (low == high) return Integer.toString(low);
            return number(exact) + " → " + low + " or " + high;
        }
        int rounded = YieldCalculator.clamp(settings.rounding().round(exact, () -> 0), base, settings);
        return exact == rounded ? Integer.toString(rounded) : number(exact) + " → " + rounded;
    }

    /** @return a chance as a percentage, such as {@code 62.5%} */
    public static String percent(double chance) {
        return number(chance * 100) + "%";
    }

    /** @return a yield modifier's value, such as {@code +50%}, {@code -1} or {@code ×1.5} */
    public static String value(YieldModifier modifier) {
        return switch (modifier.kind()) {
            case PERCENT -> signed(modifier.value()) + "%";
            case FLAT -> signed(modifier.value());
            case MULTIPLY -> "×" + number(modifier.value());
        };
    }

    /** @return a roll modifier's value, such as {@code ×0.6 undesirable}, {@code ×2 entry 3} or {@code +0/+1 rolls} */
    public static String value(RollModifier modifier) {
        return switch (modifier) {
            case RollModifier.Weight weight -> "×" + number(weight.factor()) + " " + String.join("/", new TreeSet<>(weight.outputTags()));
            case RollModifier.WeightOf weightOf -> "×" + number(weightOf.factor()) + " entry " + (weightOf.index() + 1);
            case RollModifier.Rolls rolls -> signed(rolls.extraMin()) + "/" + signed(rolls.extraMax()) + " rolls";
        };
    }

    private static String signed(double value) {
        return (value >= 0 ? "+" : "") + number(value);
    }
}
