package org.skysongdev.skysongCrafting.data.menus;

/** Page maths for a menu that shows {@code perPage} entries at a time (pure). Pages count from 1. */
public record Paging(int count, int perPage, int page) {
    /** @param page the wanted page; clamped into 1..pages */
    public static Paging of(int count, int perPage, int page) {
        if (perPage < 1) throw new IllegalArgumentException("perPage must be at least 1");
        int pages = Math.max(1, (Math.max(0, count) + perPage - 1) / perPage);
        return new Paging(Math.max(0, count), perPage, Math.min(Math.max(1, page), pages));
    }

    public int pages() {
        return Math.max(1, (count + perPage - 1) / perPage);
    }

    /** Index of the first entry on this page. */
    public int first() {
        return (page - 1) * perPage;
    }

    /** One past the last entry on this page. */
    public int end() {
        return Math.min(count, first() + perPage);
    }

    public boolean hasPrevious() {
        return page > 1;
    }

    public boolean hasNext() {
        return page < pages();
    }
}
