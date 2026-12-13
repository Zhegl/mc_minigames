package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.HotlineRound.*;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.text.TimeFormat;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

final class HotlineSession extends DuoSession {
    private static final int FLOOR = 80;
    private final int[] scores = new int[2], keys = new int[2];
    private List<UUID> riders;
    private HotlineRound heat;
    private long start, nextStep, redrawAt = -1;

    HotlineSession(SessionServices s, DuoConfig c) {
        super(s, c, "hotline", false);
    }

    @Override
    void buildArena() {
        riders = List.copyOf(names.keySet());
        for (int x = -EDGE - 1; x <= EDGE + 1; x++)
            for (int z = -EDGE - 1; z <= EDGE + 1; z++) {
                boolean edge = Math.abs(x) > EDGE || Math.abs(z) > EDGE;
                world.getBlockAt(x, FLOOR, z)
                        .setType(
                                edge
                                        ? Material.POLISHED_BLACKSTONE
                                        : ((x + z) & 1) == 0
                                                ? Material.BLACK_CONCRETE
                                                : Material.GRAY_CONCRETE,
                                false);
                if (edge)
                    world.getBlockAt(x, FLOOR + 1, z)
                            .setType(
                                    (x + z) % 4 == 0
                                            ? Material.SEA_LANTERN
                                            : Material.LIGHT_GRAY_CONCRETE,
                                    false);
            }
        // Invisible booths keep both keyboards active, with identical views rotated by 180°.
        for (int x = -1; x <= 1; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = 102; y <= 105; y++) {
                    if (x == 0 && Math.abs(z) == 1 && (y == 103 || y == 104)) continue;
                    world.getBlockAt(x, y, z).setType(Material.BARRIER, false);
                }
        reset(0);
    }

    private void reset(long firstTick) {
        heat = new HotlineRound(random);
        start = firstTick;
        nextStep = start + stepTicks(0);
        for (int x = -EDGE; x <= EDGE; x++)
            for (int z = -EDGE; z <= EDGE; z++) {
                Cell c = new Cell(x, z);
                paint(c, heat.blocked(c) ? Material.LIGHT_GRAY_CONCRETE : Material.AIR);
            }
        for (int i = 0; i < 2; i++) paintHead(i);
    }

    private void paint(Cell c, Material material) {
        world.getBlockAt(c.x(), FLOOR + 1, c.z()).setType(material, false);
    }

    private void paintHead(int side) {
        paint(heat.head(side), side == 0 ? Material.DIAMOND_BLOCK : Material.SHROOMLIGHT);
    }

    private void trail(int side, Cell from) {
        Cell to = heat.head(side);
        if (from.equals(to)) return;
        Material wall = side == 0 ? Material.CYAN_CONCRETE : Material.ORANGE_CONCRETE;
        paint(from, wall);
        if (Math.abs(from.x() - to.x()) + Math.abs(from.z() - to.z()) == 2)
            paint(new Cell((from.x() + to.x()) / 2, (from.z() + to.z()) / 2), wall);
        paintHead(side);
    }

    @Override
    Location spawn(int index, int count) {
        return new Location(world, .5, 103, index == 0 ? 1.5 : -.5, index == 0 ? 180 : 0, 90);
    }

    @Override
    Location viewpoint() {
        return new Location(world, .5, 108, .5, 180, 90);
    }

    @Override
    double outHeight() {
        return 99;
    }

    @Override
    int durationSeconds() {
        return 150;
    }

    @Override
    Component instructions() {
        return I18n.tr("duo.hotline.instructions", TARGET, DASHES);
    }

    private void steer(Player p, int side, long elapsed) {
        Location eye = p.getLocation();
        Location anchor = spawn(side, 2);
        if (!world.equals(eye.getWorld())
                || Math.abs(Location.normalizeYaw(eye.getYaw() - anchor.getYaw())) > 2
                || eye.getPitch() < 88) teleport(p, anchor);
        Input in = p.getCurrentInput();
        int held =
                (in.isForward() ? 1 : 0)
                        | (in.isRight() ? 2 : 0)
                        | (in.isBackward() ? 4 : 0)
                        | (in.isLeft() ? 8 : 0)
                        | (in.isSneak() ? 16 : 0);
        int pressed = held & ~keys[side];
        keys[side] = held;
        if (elapsed < start) return;
        // Trigger once per press. An old held direction must not undo a new turn.
        for (Direction d : Direction.values())
            if ((pressed & (1 << d.ordinal())) != 0) heat.input(side, d, false);
        if ((pressed & 16) != 0 && heat.fuel(side) > 0) {
            heat.input(side, null, true);
            p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, .45f, 1.7f);
        }
    }

    @Override
    void playTick(long elapsed) {
        if (elapsed == redrawAt) reset(start);
        for (Player p : alivePlayers()) {
            int side = riders.indexOf(p.getUniqueId());
            steer(p, side, elapsed);
            if (elapsed % 10 == 0) {
                p.sendActionBar(
                        elapsed < start
                                ? I18n.tr("duo.hotline.restart", (start - elapsed + 19) / 20)
                                : I18n.tr("duo.hotline.help", color(side), heat.fuel(side)));
            }
            if (elapsed == start || elapsed == start + 200 || elapsed == start + 400)
                p.playSound(
                        p.getLocation(),
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        .7f,
                        elapsed == start ? 1 : 1.7f);
        }
        if (elapsed < nextStep) return;
        Cell a = heat.head(0), b = heat.head(1);
        Result result = heat.step();
        trail(0, a);
        trail(1, b);
        if (result == Result.RUNNING) {
            nextStep = elapsed + stepTicks(elapsed - start);
            return;
        }
        int winner = result == Result.DRAW ? -1 : result == Result.CYAN ? 0 : 1;
        if (winner >= 0) scores[winner]++;
        Component outcome =
                winner < 0
                        ? I18n.tr("duo.hotline.draw")
                        : I18n.tr(
                                "duo.hotline.point", color(winner), names.get(riders.get(winner)));
        say(outcome);
        for (Player p : alivePlayers())
            p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, .7f, .9f);
        if (scores[0] >= TARGET || scores[1] >= TARGET || remainingRoundTicks() == 0) {
            finish(winners());
            return;
        }
        announceTitle(outcome, scoreLine(), 1);
        // Leave the crash visible before drawing the next board.
        start = elapsed + 50;
        redrawAt = elapsed + 20;
        nextStep = start + stepTicks(0);
    }

    private static Component color(int side) {
        return I18n.tr(side == 0 ? "duo.hotline.cyan" : "duo.hotline.orange");
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        int side = riders.indexOf(player.getUniqueId());
        return List.of(
                line,
                I18n.tr("duo.hotline.rider", color(0), names.get(riders.get(0)), scores[0]),
                I18n.tr("duo.hotline.rider", color(1), names.get(riders.get(1)), scores[1]),
                I18n.tr("duo.hotline.target", TARGET),
                I18n.tr("duo.hotline.pace", 5 - stepTicks(elapsed() - start) / 2),
                side < 0 ? scoreLine() : I18n.tr("duo.hotline.mine", color(side)),
                I18n.tr("duo.hotline.steer"),
                I18n.tr("duo.hotline.boost"));
    }

    @Override
    Component status() {
        return I18n.tr(
                "duo.hotline.status",
                scores[0],
                scores[1],
                TimeFormat.clock((remainingRoundTicks() + 19) / 20));
    }

    @Override
    List<UUID> winners() {
        return scores[0] == scores[1]
                ? List.of()
                : List.of(riders.get(scores[0] > scores[1] ? 0 : 1));
    }

    @Override
    Component scoreLine() {
        return I18n.tr("duo.hotline.score", scores[0], scores[1]);
    }
}
