package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Visible functional roles for ROUNDS cards (1 primary + up to 2 secondary). */
enum CardCategory {
    MELEE("melee", NamedTextColor.GOLD),
    RANGED("ranged", NamedTextColor.AQUA),
    MOBILITY("mobility", NamedTextColor.GREEN),
    HELPER("helper", NamedTextColor.BLUE),
    BUFF("buff", NamedTextColor.LIGHT_PURPLE),
    DEFENSE("defense", NamedTextColor.YELLOW),
    EFFECT("effect", NamedTextColor.RED);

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
