package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure text wrapping and tooltip formatting helpers for ROUNDS items and menus. */
final class RoundsText {
    static final int DEFAULT_LORE_WIDTH = 36;

    private RoundsText() {}

    /**
     * Renders {@code component} for {@code viewer} and wraps it into clean non-italic lore lines.
     */
    static List<Component> wrapLore(
            Component component, Player viewer, int maxChars, NamedTextColor color) {
        if (component == null) return List.of();
        String plain = I18n.plain(component, viewer != null ? viewer.locale() : Locale.ENGLISH);
        List<String> lines = wrapPlain(plain, maxChars);
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(Component.text(line, color).decoration(TextDecoration.ITALIC, false));
        }
        return out;
    }

    /** Wraps {@code text} cleanly on word boundaries without overflowing {@code maxChars}. */
    static List<String> wrapPlain(String text, int maxChars) {
        if (text == null || text.isBlank()) return List.of();
        int width = Math.max(12, maxChars);
        List<String> result = new ArrayList<>();
        String[] paragraphs = text.split("\n");
        for (String paragraph : paragraphs) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) continue;
            String[] words = trimmed.split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (current.isEmpty()) {
                    current.append(word);
                } else if (current.length() + 1 + word.length() <= width) {
                    current.append(' ').append(word);
                } else {
                    result.add(current.toString());
                    current.setLength(0);
                    current.append(word);
                }
            }
            if (!current.isEmpty()) {
                result.add(current.toString());
            }
        }
        return result;
    }
}
