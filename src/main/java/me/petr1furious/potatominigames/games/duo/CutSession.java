package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class CutSession extends DuoSession {
    private CutBoard board;
    private final List<BlockDisplay> markers = new ArrayList<>();
    private long[] cueUntil;
    private int[] teams;
    private Material[] floors;
    private int half;
    private List<UUID> runners;

    CutSession(SessionServices s, DuoConfig c) {
        super(s, c, "cut", false);
    }

    void buildArena() {
        runners = List.copyOf(names.keySet());
        teams = sides();
        cueUntil = new long[runners.size()];
        board = new CutBoard(random, teams);
        floors = new Material[teamCount()];
        for (int side = 0; side < teamCount(); side++)
            floors[side] = Material.valueOf(colorOf(side).name() + "_CONCRETE");
        half = board.size / 2;
        keepDisplaysLoaded(0, half + 1, half + 1);
        board.paint(this::paint);
        for (int i = -half - 1; i <= half + 1; i++) {
            rim(i, -half - 1);
            rim(i, half + 1);
            rim(-half - 1, i);
            rim(half + 1, i);
        }
        for (int tile = 0; tile < board.area; tile++)
            if (board.gold(tile)) {
                Location loc =
                        new Location(
                                world,
                                tile % board.size - half + .27,
                                81.25,
                                tile / board.size - half + .27);
                markers.add(
                        world.spawn(
                                loc,
                                BlockDisplay.class,
                                d -> {
                                    d.setPersistent(false);
                                    d.setBlock(Material.GOLD_BLOCK.createBlockData());
                                    d.setBrightness(new Display.Brightness(15, 15));
                                    d.setGlowing(true);
                                    d.setGlowColorOverride(org.bukkit.Color.YELLOW);
                                    var t = d.getTransformation();
                                    t.getScale().set(.46f);
                                    d.setTransformation(t);
                                }));
            }
    }

    private void rim(int x, int z) {
        boolean lamp = (x + z + 2) % 6 == 0;
        world.getBlockAt(x, 80, z)
                .setType(lamp ? Material.SEA_LANTERN : Material.POLISHED_DEEPSLATE, false);
        for (int y = 81; y <= 83; y++)
            world.getBlockAt(x, y, z)
                    .setType(y == 83 ? Material.POLISHED_DEEPSLATE : Material.GLASS, false);
    }

    private void paint(int tile) {
        world.getBlockAt(tile % board.size - half, 80, tile / board.size - half)
                .setType(surface(tile), false);
    }

    private Material surface(int tile) {
        for (int i = 0; i < teams.length; i++)
            if (board.trail(i, tile)) return colorOf(teams[i]).woolMaterial();
        for (int side = 0; side < floors.length; side++)
            if (board.owns(side, tile)) return floors[side];
        return Material.SMOOTH_STONE;
    }

    Location spawn(int i, int count) {
        int tile = board.spawn(i);
        int x = tile % board.size - half, z = tile / board.size - half;
        float yaw = (float) Math.toDegrees(Math.atan2(x, -z));
        return new Location(world, x + .5, 81, z + .5, yaw, 18);
    }

    Location viewpoint() {
        return new Location(world, .5, 81 + half * 1.6, .5, 0, 90);
    }

    double outHeight() {
        return 76;
    }

    int durationSeconds() {
        return 120;
    }

    long arenaTime() {
        return 6000;
    }

    Component instructions() {
        return I18n.tr("duo.cut.instructions");
    }

    private int position(Player p) {
        Location at = p.getLocation();
        return board.cell(
                Math.clamp(at.getBlockX(), -half, half) + half,
                Math.clamp(at.getBlockZ(), -half, half) + half);
    }

    void playTick(long elapsed) {
        Player[] players = new Player[runners.size()];
        int[] positions = new int[players.length];
        boolean moved = false;
        for (int i = 0; i < players.length; i++) {
            players[i] = Bukkit.getPlayer(runners.get(i));
            if (players[i] == null || !alive(players[i])) return;
            positions[i] = position(players[i]);
            moved |= positions[i] != board.head(i);
        }
        if (moved) {
            int[] before = board.scores();
            var turn = board.move(positions);
            board.paint(this::paint);
            for (int i = 0; i < players.length; i++)
                feedback(players[i], i, turn, before[teams[i]]);
        }
        if (elapsed % 10 == 0) {
            for (int i = 0; i < players.length; i++) hint(players[i], i);
        }
        if (remainingRoundTicks() > 0
                && remainingRoundTicks() <= 100
                && remainingRoundTicks() % 20 == 0)
            for (Player player : players)
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .5f, 1.5f);
    }

    private void feedback(Player p, int runner, CutBoard.Turn turn, int before) {
        if (turn.cuts().get(runner)) {
            teleport(p, spawn(runner, runners.size()));
            p.sendActionBar(I18n.tr("duo.cut.reset"));
            p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, .8f, .8f);
        } else if (turn.cutters().get(runner)) {
            p.sendActionBar(I18n.tr("duo.cut.caught"));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .65f, 1.6f);
        } else if (turn.closures().get(runner)) {
            int gain = board.score(teams[runner]) - before;
            if (gain <= 0) return;
            p.sendActionBar(I18n.tr("duo.cut.gain", gain));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, .6f, 1.2f);
        } else return;
        cueUntil[runner] = elapsed() + 24;
    }

    private Component colorName(int side) {
        TeamColor color = colorOf(side);
        Component name = color.displayNameComponent();
        // Keep dark names legible against the translucent black sidebar.
        return switch (color) {
            case BLACK, GRAY -> name.color(NamedTextColor.GRAY);
            case BLUE -> name.color(NamedTextColor.BLUE);
            default -> name;
        };
    }

    private void hint(Player p, int runner) {
        if (elapsed() < cueUntil[runner]) return;
        p.sendActionBar(
                board.length(runner) == 0
                        ? I18n.tr("duo.cut.safe", colorName(teams[runner]))
                        : I18n.tr("duo.cut.exposed", board.length(runner)));
    }

    List<Component> sidebarLines(Player p, Component line) {
        int[] scores = board.scores();
        int own = names.containsKey(p.getUniqueId()) ? side(p.getUniqueId()) : -1;
        List<Integer> ranked = new ArrayList<>();
        for (int i = 0; i < scores.length; i++) ranked.add(i);
        ranked.sort(Comparator.<Integer>comparingInt(i -> scores[i]).reversed());
        List<Component> lines = new ArrayList<>();
        for (int i : ranked) {
            if (lines.size() >= 8 && i != own) continue;
            lines.add(
                    I18n.tr(
                            i == own ? "duo.cut.own_score" : "duo.cut.team_score",
                            colorName(i),
                            scores[i]));
        }
        lines.add(I18n.tr("duo.cut.gold", CutBoard.BONUS));
        lines.add(line);
        return lines;
    }

    Component status() {
        return I18n.tr("duo.cut.clock", (remainingRoundTicks() + 19) / 20);
    }

    Component scoreLine() {
        return standings(board.scores());
    }

    List<UUID> winners() {
        return leaders(board.scores());
    }

    void cleanup() {
        markers.forEach(BlockDisplay::remove);
        markers.clear();
    }
}
