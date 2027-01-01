package com.critz.warps.gui;

import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/** Validated slot positions; a bad configuration cannot produce overlapping buttons. */
public record GuiLayout(List<Integer> content, int previous, int close, int next) {
    public static final int SIZE = 54;

    public static GuiLayout read(ConfigurationSection config) {
        int previous = slot(config.getInt("gui.previous-slot"), 48);
        int close = slot(config.getInt("gui.close-slot"), 49);
        int next = slot(config.getInt("gui.next-slot"), 50);
        if (previous == close || close == next || previous == next) {
            previous = 48;
            close = 49;
            next = 50;
        }
        int p = previous;
        int c = close;
        int n = next;
        List<Integer> content = config.getIntegerList("gui.content-slots").stream()
                .filter(s -> s >= 0 && s < SIZE && s != p && s != c && s != n)
                .distinct().toList();
        if (content.isEmpty()) {
            content = java.util.stream.IntStream.range(0, 45)
                    .filter(s -> s != p && s != c && s != n).boxed().toList();
        }
        return new GuiLayout(content, previous, close, next);
    }

    private static int slot(int value, int fallback) {
        return value >= 0 && value < SIZE ? value : fallback;
    }
}
