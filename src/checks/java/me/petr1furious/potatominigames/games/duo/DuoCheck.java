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
        require(groups.size() == 5, "Five Arcade games");
        var ordered = DuoSession.balanced(List.of(1, 2, 3, 4), n -> n >= 3, n -> 0);
        require(
                ordered.equals(List.of(3, 1, 4, 2)),
                "Both explicit picks reserved even when auto players join first");
        for (int mask = 0; mask < 16; mask++) {
            int bits = mask;
            var seats = DuoSession.balanced(List.of(0, 1, 2, 3), n -> false, n -> (bits >> n) & 1);
            require(new HashSet<>(seats).size() == 4, "No overlapping participants");
            if (Integer.bitCount(bits) == 2)
                for (int i = 0; i < 4; i++)
                    require(((bits >> seats.get(i)) & 1) == i % 2, "Valid team selections honored");
        }
        require(
                game.modes().equals(groups.stream().flatMap(g -> g.modes().stream()).toList()),
                "Every queue has a menu entry");
        var icons = new HashSet<Material>();
        for (String mode : game.modes()) {
            int size = mode.endsWith("_4") ? 4 : 2;
            require(
                    game.minPlayers(mode) == size
                            && game.maxPlayers(mode) == size
                            && game.teamColors(mode).size() == size - 2,
                    "Fixed match size " + mode);
            require(game.icon(mode) == game.icon(DuoGame.base(mode)), "Matching icons");
            if (size == 2)
                require(
                        icons.add(game.icon(mode)) && game.icon(mode) != game.icon(),
                        "Distinct icon " + mode);
            var round = (DuoSession) game.createSession(null, mode);
            require(
                    round.title.equals(
                            I18n.tr("duo.menu.title." + DuoGame.base(mode))
                                    .color(net.kyori.adventure.text.format.NamedTextColor.AQUA)),
                    "Mode routing " + mode);
            require(
                    round.arePlayersFriendly(null, null)
                            == List.of("mechanic", "kitchen").contains(DuoGame.base(mode)),
                    "Co-op only " + mode);
            for (var locale : List.of(Locale.ENGLISH, Locale.forLanguageTag("ru"))) {
                for (var label :
                        List.of(
                                game.modeTitle(mode),
                                game.groupedModeTitle(mode),
                                game.description(mode))) {
                    String text = I18n.plain(label, locale);
                    require(
                            !text.isBlank() && !text.contains("potatominigames."),
                            "Missing translation " + mode);
                }
            }
        }
    }
}
