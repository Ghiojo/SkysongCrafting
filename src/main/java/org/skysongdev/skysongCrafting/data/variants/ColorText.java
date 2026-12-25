package org.skysongdev.skysongCrafting.data.variants;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Hex codes as players type them (pure, so it can be tested). */
public final class ColorText {
    private ColorText() {}

    /** @return the RGB value of {@code #RRGGBB} or {@code RRGGBB} (any case, spaces trimmed); {@code -1} when it isn't one */
    public static int parse(String typed) {
        if (typed == null) return -1;
        String text = typed.trim();
        if (text.startsWith("#")) text = text.substring(1);
        if (!text.matches("[0-9a-fA-F]{6}")) return -1;
        return Integer.parseInt(text, 16);
    }

    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    /** Whether a colour may be picked: any, or one of the palette. */
    public static boolean allowed(int rgb, List<Integer> palette) {
        return palette.isEmpty() || palette.contains(rgb);
    }

    /** The step variables for a picked colour. */
    public static Map<String, String> variables(int rgb) {
        return Map.of("color", String.valueOf(rgb & 0xFFFFFF), "color_hex", hex(rgb));
    }
}
