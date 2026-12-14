package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.HotlineRound.*;

import io.papermc.paper.entity.TeleportFlag;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.text.TimeFormat;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDismountEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class HotlineSession extends DuoSession {
    private static final int FLOOR = 80;
    private static final Material[] HEADS = {
        Material.DIAMOND_BLOCK, Material.SHROOMLIGHT, Material.BLUE_ICE, Material.REDSTONE_BLOCK
    };
    private static final Material[] TRACKS = {
        Material.CYAN_CONCRETE,
        Material.ORANGE_CONCRETE,
        Material.BLUE_CONCRETE,
        Material.RED_CONCRETE
    };
    private static final Material[] PANES = {
        Material.CYAN_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE,
        Material.BLUE_STAINED_GLASS_PANE, Material.RED_STAINED_GLASS_PANE
    };
    private final int[] scores = new int[2];
    private final Interaction[] seats = new Interaction[4];
    private final Cell[] from = new Cell[4];
    private final BlockFace[] back = new BlockFace[4];
    private List<UUID> riders;
    private HotlineRound heat;
    private long start, nextStep, stepStart, redrawAt = -1;
    private boolean releasing;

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
        for (int i = 0; i < riders.size(); i++) {
            Location ledge = ledge(i);
            world.getBlockAt(ledge.getBlockX(), ledge.getBlockY() - 1, ledge.getBlockZ())
                    .setType(Material.SEA_LANTERN, false);
        }
        reset(0);
    }

    private void reset(long firstTick) {
        heat = new HotlineRound(random, four());
        start = nextStep = firstTick;
        for (int x = -EDGE; x <= EDGE; x++)
            for (int z = -EDGE; z <= EDGE; z++) {
                Cell cell = new Cell(x, z);
                world.getBlockAt(x, FLOOR, z)
                        .setType(
                                ((x + z) & 1) == 0
                                        ? Material.BLACK_CONCRETE
                                        : Material.GRAY_CONCRETE,
                                false);
                boolean obstacle = heat.blocked(cell);
                for (int i = 0; i < riders.size(); i++)
                    if (cell.equals(heat.head(i))) obstacle = false;
                world.getBlockAt(x, FLOOR + 1, z)
                        .setType(obstacle ? Material.LIGHT_GRAY_CONCRETE : Material.AIR, false);
                world.getBlockAt(x, FLOOR + 2, z)
                        .setType(obstacle ? Material.SEA_LANTERN : Material.AIR, false);
            }
        for (int rider = 0; rider < riders.size(); rider++) {
            from[rider] = null;
            back[rider] = null;
            Cell c = heat.head(rider);
            world.getBlockAt(c.x(), FLOOR, c.z()).setType(HEADS[rider], false);
        }
    }

    // Connect only consecutive segments. Parallel trails and nearby obstacles stay separate.
    private void pane(int rider, Cell cell, BlockFace forward) {
        var data = (MultipleFacing) PANES[rider].createBlockData();
        if (back[rider] != null) data.setFace(back[rider], true);
        if (forward != null) data.setFace(forward, true);
        world.getBlockAt(cell.x(), FLOOR, cell.z()).setType(TRACKS[rider], false);
        for (int y = 1; y <= 2; y++)
            world.getBlockAt(cell.x(), FLOOR + y, cell.z()).setBlockData(data, false);
        if (forward != null) back[rider] = forward.getOppositeFace();
    }

    // A rider occupies the head itself. Lay the panes only once the camera clears each cell.
    private void ride(int rider, long elapsed) {
        Cell a = from[rider], b = heat.head(rider);
        if (a == null) return;
        double progress = (double) (elapsed - stepStart) / (nextStep - stepStart);
        int dx = b.x() - a.x(), dz = b.z() - a.z();
        var at =
                new Location(
                        world, a.x() + .5 + dx * progress, FLOOR + 1.6, a.z() + .5 + dz * progress);
        seats[rider].teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        if (elapsed != nextStep) return;
        BlockFace face =
                dx > 0
                        ? BlockFace.EAST
                        : dx < 0 ? BlockFace.WEST : dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
        pane(rider, a, face);
        if (Math.abs(dx) + Math.abs(dz) == 2)
            pane(rider, new Cell((a.x() + b.x()) / 2, (a.z() + b.z()) / 2), face);
        world.getBlockAt(b.x(), FLOOR, b.z()).setType(HEADS[rider], false);
        from[rider] = null;
    }

    @Override
    Location spawn(int index, int count) {
        Cell c = heat.head(index);
        return new Location(world, c.x() + .5, FLOOR + 1, c.z() + .5, index % 2 == 0 ? 180 : 0, 6);
    }

    private Location ledge(int rider) {
        return new Location(
                world,
                (rider < 2 ? -4 : 4) + .5,
                FLOOR + 7,
                rider % 2 == 0 ? 14.5 : -13.5,
                rider % 2 == 0 ? 180 : 0,
                30);
    }

    @Override
    Location viewpoint() {
        return new Location(world, .5, FLOOR + 10, 15.5, 180, 35);
    }

    @Override
    double outHeight() {
        return FLOOR - 4;
    }

    @Override
    void beginPlay() {
        mountAll(false);
    }

    private void mountAll(boolean restart) {
        releaseMovement();
        for (Player player : alivePlayers()) {
            int i = riders.indexOf(player.getUniqueId());
            unmount(i);
            Location at = spawn(i, riders.size());
            if (restart) teleport(player, at);
            seats[i] =
                    world.spawn(
                            at.add(0, .6, 0),
                            Interaction.class,
                            seat -> {
                                seat.setInteractionWidth(0);
                                seat.setInteractionHeight(0);
                                seat.setResponsive(false);
                                seat.setInvulnerable(true);
                                seat.setGravity(false);
                                seat.setPersistent(false);
                            });
            if (!seats[i].addPassenger(player))
                throw new IllegalStateException("Cannot attach rider");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void dismount(EntityDismountEvent event) {
        if (releasing || !(event.getEntity() instanceof Player p)) return;
        int rider = riders.indexOf(p.getUniqueId());
        if (rider >= 0 && event.getDismounted().equals(seats[rider])) event.setCancelled(true);
    }

    private void unmount(int rider) {
        var seat = seats[rider];
        if (seat == null) return;
        releasing = true;
        try {
            seat.eject();
            seat.remove();
            seats[rider] = null;
        } finally {
            releasing = false;
        }
    }

    @Override
    void cleanup() {
        for (int i = 0; i < seats.length; i++) unmount(i);
    }

    @Override
    int durationSeconds() {
        return 150;
    }

    @Override
    Component instructions() {
        return I18n.tr(four() ? "duo.hotline.teams" : "duo.hotline.instructions", TARGET, DASHES);
    }

    @Override
    void playTick(long elapsed) {
        if (elapsed == redrawAt) {
            reset(start);
            mountAll(true);
        }
        var players = alivePlayers();
        for (Player p : players) {
            int rider = riders.indexOf(p.getUniqueId());
            if (elapsed >= start && !heat.out(rider)) {
                ride(rider, elapsed);
                var eye = p.getLocation();
                if (heat.aim(rider, eye.getYaw(), eye.getPitch()))
                    p.playSound(eye, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, .45f, 1.7f);
            }
            if (elapsed % 10 == 0) {
                p.sendActionBar(
                        elapsed < start
                                ? I18n.tr("duo.hotline.restart", (start - elapsed + 19) / 20)
                                : heat.out(rider)
                                        ? I18n.tr("duo.hotline.out")
                                        : I18n.tr(
                                                "duo.hotline.help",
                                                label(rider),
                                                heat.fuel(rider)));
            }
            if (elapsed == start || elapsed == start + 200 || elapsed == start + 400)
                p.playSound(
                        p.getLocation(),
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        .7f,
                        elapsed == start ? 1 : 1.7f);
        }
        if (elapsed < nextStep) return;
        for (int i = 0; i < riders.size(); i++) from[i] = heat.out(i) ? null : heat.head(i);
        Result result = heat.step();
        for (Player p : players) {
            int i = riders.indexOf(p.getUniqueId());
            if (from[i] == null || !heat.out(i)) continue;
            unmount(i);
            teleport(p, ledge(i));
            freezeMovement(p);
            Cell last = heat.head(i);
            if (!last.equals(from[i])) {
                int dx = last.x() - from[i].x(), dz = last.z() - from[i].z();
                pane(
                        i,
                        from[i],
                        dx > 0
                                ? BlockFace.EAST
                                : dx < 0
                                        ? BlockFace.WEST
                                        : dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH);
            }
            pane(i, last, null);
            if (result == Result.RUNNING)
                say(I18n.tr("duo.hotline.crash", names.get(riders.get(i)), label(i)));
        }
        if (result == Result.RUNNING) {
            stepStart = elapsed;
            nextStep = elapsed + stepTicks(elapsed - start);
            return;
        }
        int winner = result == Result.DRAW ? -1 : result == Result.CYAN ? 0 : 1;
        if (winner >= 0) scores[winner]++;
        Component outcome =
                winner < 0
                        ? I18n.tr("duo.hotline.draw")
                        : four()
                                ? I18n.tr("duo.hotline.team_point", color(winner))
                                : I18n.tr(
                                        "duo.hotline.point",
                                        color(winner),
                                        names.get(riders.get(winner)));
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
        nextStep = start;
    }

    private static Component color(int side) {
        return I18n.tr(side == 0 ? "duo.hotline.cyan" : "duo.hotline.orange");
    }

    private Component label(int rider) {
        if (rider < 2) return color(rider);
        return I18n.tr(rider == 2 ? "duo.hotline.blue" : "duo.hotline.red");
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        int rider = riders.indexOf(player.getUniqueId());
        var lines = new ArrayList<Component>();
        lines.add(line);
        if (four()) {
            for (int i : new int[] {0, 2, 1, 3})
                lines.add(
                        I18n.tr(
                                heat.out(i) ? "duo.hotline.inactive" : "duo.hotline.active",
                                label(i),
                                names.get(riders.get(i))));
        } else {
            for (int i = 0; i < 2; i++)
                lines.add(
                        I18n.tr(
                                "duo.hotline.rider",
                                color(i),
                                names.get(riders.get(i)),
                                scores[i]));
        }
        lines.add(I18n.tr("duo.hotline.target", TARGET));
        lines.add(I18n.tr("duo.hotline.pace", 5 - stepTicks(elapsed() - start) / 2));
        if (rider >= 0) {
            lines.add(I18n.tr("duo.hotline.mine", label(rider)));
            lines.add(I18n.tr("duo.hotline.steer"));
            lines.add(I18n.tr("duo.hotline.boost"));
        }
        return lines;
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
        return scores[0] == scores[1] ? List.of() : team(scores[0] > scores[1] ? 0 : 1);
    }

    @Override
    Component scoreLine() {
        return I18n.tr("duo.hotline.score", scores[0], scores[1]);
    }
}
