package org.skysongdev.skysongCrafting.data.output;

/**
 * An item read by a placeholder doesn't have the (single-value) tag asked for. A gathering placeholder
 * ({@code marked:*;tag:X}) skips such items; anywhere else it refuses the craft like any {@link OutputException}.
 */
public class MissingTagException extends OutputException {
    public MissingTagException(String message) {
        super(message);
    }
}
