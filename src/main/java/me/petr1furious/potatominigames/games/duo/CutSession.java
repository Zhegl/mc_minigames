package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.CutBoard.SIZE;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class CutSession extends DuoSession {
    private final CutBoard board = new CutBoard(random);
    private final List<BlockDisplay> markers = new ArrayList<>();
    private final long[] cueUntil = new long[2];
    private List<UUID> runners;

    CutSession(SessionServices s, DuoConfig c) {
        super(s, c, "cut", false);
    }

    void buildArena() {
        runners = List.copyOf(names.keySet());
        board.paint(this::paint);
        for (int i = -1; i <= SIZE; i++) {
            rim(i, -1);
            rim(i, SIZE);
            rim(-1, i);
            rim(SIZE, i);
        }
        for (int tile = 0; tile < CutBoard.AREA; tile++)
            if (board.gold(tile)) {
                Location loc = new Location(world, tile % SIZE + .27, 81.25, tile / SIZE + .27);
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
        Material type;
        if (board.trail(0, tile)) type = Material.DIAMOND_BLOCK;
        else if (board.trail(1, tile)) type = Material.REDSTONE_BLOCK;
        else if (board.owns(0, tile)) type = Material.BLUE_CONCRETE;
        else if (board.owns(1, tile)) type = Material.RED_CONCRETE;
        else type = Material.SMOOTH_STONE;
        world.getBlockAt(tile % SIZE, 80, tile / SIZE).setType(type, false);
    }

    Location spawn(int i, int count) {
        int tile = CutBoard.start(i);
        return new Location(world, tile % SIZE + .5, 81, tile / SIZE + .5, i == 0 ? -90 : 90, 18);
    }

    Location viewpoint() {
        return new Location(world, 17.5, 108, 17.5, 0, 90);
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
        return CutBoard.cell(
                Math.clamp(at.getBlockX(), 0, SIZE - 1), Math.clamp(at.getBlockZ(), 0, SIZE - 1));
    }

    void playTick(long elapsed) {
        Player a = Bukkit.getPlayer(runners.get(0)), b = Bukkit.getPlayer(runners.get(1));
        if (a == null || b == null || !alive(a) || !alive(b)) return;
        int blue = position(a), red = position(b);
        if (blue != board.head(0) || red != board.head(1)) {
            int beforeA = board.score(0), beforeB = board.score(1);
            var turn = board.move(blue, red);
            board.paint(this::paint);
            feedback(a, 0, turn, beforeA);
            feedback(b, 1, turn, beforeB);
        }
        if (elapsed % 10 == 0) {
            hint(a, 0);
            hint(b, 1);
        }
        if (remainingRoundTicks() > 0
                && remainingRoundTicks() <= 100
                && remainingRoundTicks() % 20 == 0)
            for (Player player : List.of(a, b))
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .5f, 1.5f);
    }

    private void feedback(Player p, int side, CutBoard.Turn turn, int before) {
        if (turn.cut(side)) {
            teleport(p, spawn(side, 2));
            p.sendActionBar(I18n.tr("duo.cut.reset"));
            p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, .8f, .8f);
        } else if (turn.cut(1 - side)) {
            p.sendActionBar(I18n.tr("duo.cut.caught"));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .65f, 1.6f);
        } else if (turn.closed(side)) {
            int gain = board.score(side) - before;
            if (gain <= 0) return;
            p.sendActionBar(I18n.tr("duo.cut.gain", gain));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, .6f, 1.2f);
        } else return;
        cueUntil[side] = elapsed() + 24;
    }

    private void hint(Player p, int side) {
        if (elapsed() < cueUntil[side]) return;
        p.sendActionBar(
                board.length(side) == 0
                        ? I18n.tr(side == 0 ? "duo.cut.blue" : "duo.cut.red")
                        : I18n.tr("duo.cut.exposed", board.length(side)));
    }

    List<Component> sidebarLines(Player p, Component line) {
        return List.of(
                I18n.tr("duo.cut.blue_score", names.get(runners.get(0)), board.score(0)),
                I18n.tr("duo.cut.red_score", names.get(runners.get(1)), board.score(1)),
                I18n.tr("duo.cut.gold", CutBoard.BONUS),
                line);
    }

    Component status() {
        return I18n.tr("duo.cut.clock", (remainingRoundTicks() + 19) / 20);
    }

    Component scoreLine() {
        return I18n.tr("duo.cut.score", board.score(0), board.score(1));
    }

    List<UUID> winners() {
        int a = board.score(0), b = board.score(1);
        return a == b ? List.of() : List.of(runners.get(a > b ? 0 : 1));
    }

    void cleanup() {
        markers.forEach(BlockDisplay::remove);
        markers.clear();
    }
}
