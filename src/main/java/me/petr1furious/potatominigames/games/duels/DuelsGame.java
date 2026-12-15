package me.petr1furious.potatominigames.games.duels;

import me.petr1furious.potatominigames.core.game.*;
import me.petr1furious.potatominigames.core.score.DuelRatings;
import me.petr1furious.potatominigames.core.session.SessionManager;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.core.team.TeamLineup;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;

import java.util.List;

/** Reuse the actual games, including their configured rules and event handlers. */
public final class DuelsGame implements RankedGame {
    private final SessionManager sessions;
    private final DuelRatings ratings;

    public DuelsGame(SessionManager sessions, DuelRatings ratings) {
        this.sessions = sessions;
        this.ratings = ratings;
    }

    public String id() {
        return "duels";
    }

    public DuelRatings ratings() {
        return ratings;
    }

    public Component displayName() {
        return I18n.tr("core.duels.name").color(NamedTextColor.GOLD);
    }

    public List<String> modes() {
        return List.of("pillars", "sumo", "pvp", "bridges", "rounds");
    }

    public Material icon() {
        return Material.DIAMOND_SWORD;
    }

    public Material icon(String mode) {
        return switch (mode) {
            case "pillars" -> Material.BEDROCK;
            case "sumo" -> Material.PISTON;
            case "pvp" -> Material.IRON_SWORD;
            case "bridges" -> Material.RED_WOOL;
            case "rounds" -> Material.AMETHYST_CLUSTER;
            default -> throw new IllegalArgumentException(mode);
        };
    }

    public Component modeTitle(String mode) {
        return I18n.tr("core.duels.mode." + mode).color(NamedTextColor.AQUA);
    }

    public boolean experimental(String mode) {
        return mode.equals("rounds");
    }

    public Component description(String mode) {
        return switch (mode) {
            case "pillars" -> I18n.tr("pillars.play.description.chaos");
            case "bridges" -> I18n.tr("duo.menu.hint.bridges");
            case "rounds" -> I18n.tr("rounds.mode.duel.description");
            default -> I18n.tr("core.duels.rules." + mode);
        };
    }

    public List<TeamColor> teamColors(String mode) {
        return mode.equals("bridges") ? sessions.game("duo").teamColors(mode) : List.of();
    }

    public TeamLineup newLineup(String mode) {
        return mode.equals("bridges") ? sessions.game("duo").newLineup(mode) : null;
    }

    public GameSession createSession(SessionServices services, String mode) {
        return switch (mode) {
            case "pillars" -> sessions.game("pillars").createSession(services, "chaos");
            case "sumo", "pvp" -> sessions.game("party").createSession(services, mode);
            case "bridges" -> sessions.game("duo").createSession(services, mode);
            case "rounds" -> sessions.game("rounds").createSession(services, "duel");
            default -> throw new IllegalArgumentException(mode);
        };
    }
}
