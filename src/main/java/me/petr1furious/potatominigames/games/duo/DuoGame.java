package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.config.ConfigRegistry;
import me.petr1furious.potatominigames.core.game.*;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;

import java.util.List;

public final class DuoGame implements Minigame {
    private static final List<String> DUELS = List.of("cut", "bridges", "hotline");
    private static final List<String> COOP = List.of("kitchen", "mechanic");
    private static final List<String> GAMES =
            java.util.stream.Stream.concat(DUELS.stream(), COOP.stream()).toList();
    private static final List<String> MODES =
            GAMES.stream().flatMap(id -> java.util.stream.Stream.of(id, id + "_4")).toList();
    static final List<TeamColor> COLORS = List.of(TeamColor.RED, TeamColor.BLUE);

    static String base(String mode) {
        return mode.endsWith("_4") ? mode.substring(0, mode.length() - 2) : mode;
    }

    private final DuoConfig config = new DuoConfig();

    DuoGame() {}

    public DuoGame(ConfigRegistry configs) {
        config.register(configs);
    }

    public String id() {
        return "duo";
    }

    public Component displayName() {
        return I18n.tr("duo.menu.name").color(NamedTextColor.AQUA);
    }

    public Material icon() {
        return Material.CHERRY_BOAT;
    }

    public List<String> modes() {
        return MODES;
    }

    public int minPlayers(String mode) {
        return mode.endsWith("_4") ? 4 : 2;
    }

    public int maxPlayers(String mode) {
        return minPlayers(mode);
    }

    public boolean usesTeams() {
        return true;
    }

    public List<TeamColor> teamColors(String mode) {
        if (minPlayers(mode) != 4) return List.of();
        return switch (base(mode)) {
            case "cut", "hotline" -> COLORS.reversed();
            default -> COLORS;
        };
    }

    public int maxTeamSize(String mode) {
        return minPlayers(mode) == 4 ? 2 : 0;
    }

    public List<ModeGroup> modeGroups() {
        return GAMES.stream()
                .map(
                        id ->
                                new ModeGroup(
                                        I18n.tr("duo.menu.title." + id)
                                                .color(
                                                        COOP.contains(id)
                                                                ? NamedTextColor.GREEN
                                                                : NamedTextColor.GOLD),
                                        icon(id),
                                        List.of(id, id + "_4")))
                .toList();
    }

    public Component groupedModeTitle(String mode) {
        return I18n.tr(
                minPlayers(mode) == 4
                        ? "duo.menu.four"
                        : COOP.contains(mode) ? "duo.menu.two_coop" : "duo.menu.two_duel");
    }

    public Material icon(String mode) {
        return switch (base(mode)) {
            case "cut" -> Material.SHEARS;
            case "bridges" -> Material.RED_WOOL;
            case "hotline" -> Material.BLAZE_POWDER;
            case "kitchen" -> Material.RABBIT_STEW;
            case "mechanic" -> Material.COMPARATOR;
            default -> icon();
        };
    }

    public Component modeTitle(String mode) {
        return I18n.tr("duo.menu.mode", I18n.tr("duo.menu.title." + base(mode)), minPlayers(mode));
    }

    @Override
    public boolean experimental(String mode) {
        return switch (base(mode)) {
            case "hotline", "kitchen", "mechanic" -> true;
            default -> false;
        };
    }

    public Component description(String mode) {
        var hint = I18n.tr("duo.menu.hint." + base(mode));
        return minPlayers(mode) == 4 && COOP.contains(base(mode))
                ? I18n.tr("duo.menu.race", hint)
                : hint;
    }

    public GameSession createSession(SessionServices s, String mode) {
        return switch (base(mode)) {
            case "cut" -> new CutSession(s, config);
            case "bridges" -> new BridgesSession(s, config);
            case "hotline" -> new HotlineSession(s, config);
            case "kitchen" -> new KitchenSession(s, config);
            case "mechanic" -> new MechanicSession(s, config);
            default -> throw new IllegalArgumentException(mode);
        };
    }
}
