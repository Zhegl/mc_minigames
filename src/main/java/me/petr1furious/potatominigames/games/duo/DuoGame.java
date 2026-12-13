package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.config.ConfigRegistry;
import me.petr1furious.potatominigames.core.game.*;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;

import java.util.List;

public final class DuoGame implements Minigame {
    private static final List<String> DUELS = List.of("cut", "bridges", "hotline");
    private static final List<String> COOP = List.of("kitchen", "mechanic");
    private static final List<String> MODES =
            java.util.stream.Stream.concat(DUELS.stream(), COOP.stream()).toList();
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

    public int maxPlayers(String mode) {
        return 2;
    }

    public List<ModeGroup> modeGroups() {
        return List.of(
                new ModeGroup(
                        I18n.tr("duo.menu.duels").color(NamedTextColor.GOLD),
                        Material.GOLDEN_SWORD,
                        DUELS),
                new ModeGroup(
                        I18n.tr("duo.menu.coop").color(NamedTextColor.GREEN),
                        Material.TOTEM_OF_UNDYING,
                        COOP));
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
        return I18n.tr("duo.menu.title." + mode);
    }

    public Component description(String mode) {
        return I18n.tr("duo.menu.hint." + mode);
    }

    public GameSession createSession(SessionServices s, String mode) {
        return switch (mode) {
            case "cut" -> new CutSession(s, config);
            case "bridges" -> new BridgesSession(s, config);
            case "hotline" -> new HotlineSession(s, config);
            case "kitchen" -> new KitchenSession(s, config);
            case "mechanic" -> new MechanicSession(s, config);
            default -> throw new IllegalArgumentException(mode);
        };
    }
}
