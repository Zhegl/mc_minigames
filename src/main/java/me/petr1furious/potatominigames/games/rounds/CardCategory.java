package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Broad thematic family for a ROUNDS card. */
enum CardCategory {
    WEAPON("weapon", NamedTextColor.GOLD),
    AIRBORNE("airborne", NamedTextColor.AQUA),
    ELEMENTAL("elemental", NamedTextColor.YELLOW),
    POSITION("position", NamedTextColor.GREEN),
    BLOOD("blood", NamedTextColor.RED),
    PHYSICS("physics", NamedTextColor.BLUE),
    META("meta", NamedTextColor.LIGHT_PURPLE);

    final String id;
    final NamedTextColor color;

    CardCategory(String id, NamedTextColor color) {
        this.id = id;
        this.color = color;
    }

    Component label() {
        return I18n.tr("rounds.category." + id).color(color);
    }
}
