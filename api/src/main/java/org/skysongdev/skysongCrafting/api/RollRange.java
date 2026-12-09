package org.skysongdev.skysongCrafting.api;

/**
 * How many times a {@code random} output is rolled in one craft: a whole number from {@code min} to
 * {@code max}, both included, each equally likely.
 *
 * @param min the fewest rolls
 * @param max the most rolls
 * @since 1.2.0
 */
public record RollRange(int min, int max) {
}
