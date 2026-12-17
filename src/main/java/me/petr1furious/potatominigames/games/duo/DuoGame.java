package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.config.ConfigRegistry;
import me.petr1furious.potatominigames.core.game.*;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.core.team.TeamLineup;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;

import java.util.List;

public final class DuoGame implements Minigame {
    private static final List<String> BRIDGE_VARIANTS =
            List.of("classic", "persistent", "straight");
    private static final List<Ballot> BRIDGE_BALLOTS =
            List.of(
                    new Ballot(
                            "variant",
                            "Variant",
                            () -> BRIDGE_VARIANTS,
                            () -> "classic",
                            List.of(Material.SMOOTH_QUARTZ, Material.BRICKS, Material.RED_WOOL)));

    private static final List<String> DUELS = List.of("cut", "bridges", "hotline");
    private static final List<String> COOP = List.of("kitchen", "mechanic");
    private static final List<String> GAMES =
            java.util.stream.Stream.concat(DUELS.stream(), COOP.stream()).toList();
    private static final List<TeamColor> SIDES = List.of(TeamColor.RED, TeamColor.BLUE);
    private static final List<TeamColor> COLORS =
            java.util.stream.Stream.concat(
                            SIDES.stream(), java.util.Arrays.stream(TeamColor.values()))
                    .distinct()
                    .toList();

    @Override
    public String canonicalMode(String mode) {
        if (mode != null
                && mode.endsWith("_4")
                && GAMES.contains(mode.substring(0, mode.length() - 2)))
            return mode.substring(0, mode.length() - 2);
        return mode;
    }

    private final DuoConfig config = new DuoConfig();
    private final BridgesPlatform.Rotation platforms = new BridgesPlatform.Rotation();

    DuoGame() {}

    public DuoGame(ConfigRegistry configs) {
        config.register(configs);
        // Existing installations shipped with maxPlayers=2 on every base queue.
        var settings = configs.file("config.yml");
        if (!settings.getBoolean("queues.duo.teamQueues")) {
            for (String mode : GAMES) {
                String key = "queues.duo." + mode + ".maxPlayers";
                if (settings.getInt(key) == 2) settings.set(key, 0);
            }
            settings.set("queues.duo.teamQueues", true);
            configs.saveFile("config.yml");
        }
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
        return GAMES;
    }

    @Override
    public boolean standaloneMode(String mode) {
        return "bridges".equals(mode);
    }

    @Override
    public String sessionKey(String mode) {
        return standaloneMode(mode) ? id() + ":" + mode : id();
    }

    @Override
    public List<Ballot> ballots(String mode) {
        return mode.equals("bridges") ? BRIDGE_BALLOTS : List.of();
    }

    @Override
    public StartOption startOption() {
        return new StartOption("variant", () -> BRIDGE_VARIANTS);
    }

    public boolean usesTeams() {
        return true;
    }

    public List<TeamColor> teamColors(String mode) {
        return mode.equals("bridges") ? SIDES : COLORS;
    }

    public int maxTeamSize(String mode) {
        return COOP.contains(mode) ? 2 : 0;
    }

    @Override
    public TeamLineup newLineup(String mode) {
        var rule =
                COOP.contains(mode)
                        ? TeamLineup.Rule.PAIRS
                        : mode.equals("bridges")
                                ? TeamLineup.Rule.TWO_SIDES
                                : TeamLineup.Rule.SPREAD;
        return new TeamLineup(rule, teamColors(mode));
    }

    public Material icon(String mode) {
        return switch (mode) {
            case "cut" -> Material.SHEARS;
            case "bridges" -> Material.RED_WOOL;
            case "hotline" -> Material.BLAZE_POWDER;
            case "kitchen" -> Material.RABBIT_STEW;
            case "mechanic" -> Material.COMPARATOR;
            default -> icon();
        };
    }

    public Component modeTitle(String mode) {
        return I18n.tr("duo.menu.title." + mode)
                .color(COOP.contains(mode) ? NamedTextColor.GREEN : NamedTextColor.GOLD);
    }

    @Override
    public boolean experimental(String mode) {
        return switch (mode) {
            case "hotline", "kitchen", "mechanic" -> true;
            default -> false;
        };
    }

    public Component description(String mode) {
        return I18n.tr("duo.menu.hint." + mode);
    }

    public GameSession createSession(SessionServices s, String mode) {
        return switch (mode) {
            case "cut" -> new CutSession(s, config);
            case "bridges" -> new BridgesSession(s, config, platforms);
            case "hotline" -> new HotlineSession(s, config);
            case "kitchen" -> new KitchenSession(s, config);
            case "mechanic" -> new MechanicSession(s, config);
            default -> throw new IllegalArgumentException(mode);
        };
    }
}
