package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Material;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public final class DuoCheck {
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var game = new DuoGame();
        var groups = game.modeGroups();
        require(game.id().equals("duo") && game.showModes(), "Main menu category");
        require(
                groups.size() == 2
                        && groups.getFirst().modes().equals(List.of("cut", "bridges", "hotline"))
                        && groups.getLast().modes().equals(List.of("kitchen", "mechanic")),
                "Duels and co-op");
        require(
                game.modes().equals(groups.stream().flatMap(g -> g.modes().stream()).toList()),
                "Every queue has a menu entry");
        var icons = new HashSet<Material>();
        for (String mode : game.modes()) {
            require(game.minPlayers(mode) == 2 && game.maxPlayers(mode) == 2, "Pair queue " + mode);
            require(
                    icons.add(game.icon(mode)) && game.icon(mode) != game.icon(),
                    "Distinct icon " + mode);
            var round = (DuoSession) game.createSession(null, mode);
            require(
                    round.title.equals(
                            game.modeTitle(mode)
                                    .color(net.kyori.adventure.text.format.NamedTextColor.AQUA)),
                    "Mode routing " + mode);
            require(
                    round.arePlayersFriendly(null, null) == groups.getLast().modes().contains(mode),
                    "Co-op only " + mode);
            for (var locale : List.of(Locale.ENGLISH, Locale.forLanguageTag("ru"))) {
                for (var label : List.of(game.modeTitle(mode), game.description(mode))) {
                    String text = I18n.plain(label, locale);
                    require(
                            !text.isBlank() && !text.contains("potatominigames."),
                            "Missing translation " + mode);
                }
            }
        }
    }
}
