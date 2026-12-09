package org.skysongdev.skysongCrafting.data.yield;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.ResultFilter;
import org.skysongdev.skysongCrafting.api.RollModifier;
import org.skysongdev.skysongCrafting.api.YieldModifier;
import org.skysongdev.skysongCrafting.api.YieldSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Texts shown on the craft button preview. */
class PreviewTextTest {
    private static final YieldSource SHOP = new YieldSource("SkysongEconomy", "<gold>Ironhand Smithy");

    @Test
    void amountsShowTheRoundingOutcome() {
        YieldSettings chance = YieldSettings.DEFAULT;
        assertEquals("6", PreviewText.amount(4, 6.0, chance));
        assertEquals("1.5 → 1 or 2", PreviewText.amount(1, 1.5, chance));
        assertEquals("2.33 → 2 or 3", PreviewText.amount(2, 2.333333, chance));
        assertEquals("4", PreviewText.amount(1, 7.5, chance), "both outcomes clamp to base × 4");
        assertEquals("1", PreviewText.amount(3, -2, chance), "min_amount");
        YieldSettings down = new YieldSettings(YieldRounding.DOWN, 1, 4);
        assertEquals("2.4 → 2", PreviewText.amount(2, 2.4, down));
        assertEquals("3", PreviewText.amount(2, 3.0, down));
    }

    @Test
    void modifierValues() {
        assertEquals("+50%", PreviewText.value(new YieldModifier(SHOP, ResultFilter.all(), YieldModifier.Kind.PERCENT, 50)));
        assertEquals("-25%", PreviewText.value(new YieldModifier(SHOP, ResultFilter.all(), YieldModifier.Kind.PERCENT, -25)));
        assertEquals("+1.5", PreviewText.value(new YieldModifier(SHOP, ResultFilter.all(), YieldModifier.Kind.FLAT, 1.5)));
        assertEquals("×2", PreviewText.value(new YieldModifier(SHOP, ResultFilter.all(), YieldModifier.Kind.MULTIPLY, 2)));
        assertEquals("×0.6 undesirable", PreviewText.value(new RollModifier.Weight(SHOP, Set.of("undesirable"), 0.6)));
        assertEquals("×2 entry 4", PreviewText.value(new RollModifier.WeightOf(SHOP, 3, 2)));
        assertEquals("+0/+1 rolls", PreviewText.value(new RollModifier.Rolls(SHOP, 0, 1)));
        assertEquals("62.5%", PreviewText.percent(0.625));
    }
}
