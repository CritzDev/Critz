package com.critz.warps.gui;

import java.util.List;

public final class Pagination {
    private Pagination() {
    }

    public static int pages(int items, int perPage) {
        return Math.max(1, (items + perPage - 1) / perPage);
    }

    public static int clamp(int page, int items, int perPage) {
        return Math.clamp(page, 0, pages(items, perPage) - 1);
    }

    public static <T> List<T> page(List<T> items, int page, int perPage) {
        int from = clamp(page, items.size(), perPage) * perPage;
        return items.subList(from, Math.min(items.size(), from + perPage));
    }
}
