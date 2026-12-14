package me.petr1furious.potatominigames.games.clash;

import me.petr1furious.potatominigames.core.config.ConfigRegistry;
import me.petr1furious.potatominigames.core.game.GameSession;
import me.petr1furious.potatominigames.core.game.Minigame;
import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;

import java.util.List;

/** Real-time card-strategy tower-defense duels (1v1 and 2v2) in a built Royal Arena. */
public final class ClashGame implements Minigame {
    static final String MODE_1V1 = "1v1";
    static final String MODE_2V2 = "2v2";

    private final ClashConfig config;

    public ClashGame(ConfigRegistry configs) {
        this.config = new ClashConfig(configs);
    }

    @Override
    public String id() {
        return "clash";
    }

    @Override
    public Component displayName() {
        return I18n.tr("clash.name").color(NamedTextColor.GOLD);
    }

    @Override
    public List<String> modes() {
        return List.of(MODE_1V1, MODE_2V2);
    }

    @Override
    public boolean showModes() {
        return true;
    }

    @Override
    public Component modeTitle(String mode) {
        return I18n.tr("clash.mode." + (MODE_2V2.equals(mode) ? MODE_2V2 : MODE_1V1));
    }

    @Override
    public boolean experimental(String mode) {
        return true;
    }

    @Override
    public Component description(String mode) {
        return I18n.tr("clash.description." + (MODE_2V2.equals(mode) ? MODE_2V2 : MODE_1V1));
    }

    @Override
    public Material icon() {
        return Material.GOLDEN_HELMET;
    }

    @Override
    public Material icon(String mode) {
        return MODE_2V2.equals(mode) ? Material.GOLDEN_SWORD : Material.IRON_SWORD;
    }

    @Override
    public int minPlayers(String mode) {
        return MODE_2V2.equals(mode) ? 4 : 2;
    }

    @Override
    public int maxPlayers(String mode) {
        return MODE_2V2.equals(mode) ? 4 : 2;
    }

    @Override
    public boolean usesTeams() {
        return true;
    }

    @Override
    public List<TeamColor> teamColors(String mode) {
        return List.of(TeamColor.BLUE, TeamColor.RED);
    }

    @Override
    public GameSession createSession(SessionServices services, String mode) {
        return new ClashSession(services, config, MODE_2V2.equals(mode) ? MODE_2V2 : MODE_1V1);
    }
}
