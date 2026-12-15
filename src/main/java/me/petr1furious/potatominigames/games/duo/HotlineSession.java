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
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class HotlineSession extends DuoSession {
    private static final int FLOOR = 80;
    private int edge;
    private int[] scores;
    private int[] shownCharges;
    private int[] teams;
    private Interaction[] seats = new Interaction[0];
    private final List<BlockDisplay> displays = new ArrayList<>();
    private Trail[] trails;
    private List<UUID> riders;
    private HotlineRound heat;
    private long start, redrawAt = -1;
    private boolean releasing;

    HotlineSession(SessionServices s, DuoConfig c) {
        super(s, c, "hotline", false);
    }

    @Override
    void buildArena() {
        riders = List.copyOf(names.keySet());
        teams = sides();
        edge = halfSize(riders.size());
        keepDisplaysLoaded(0, edge, edge);
        scores = new int[teamCount()];
        seats = new Interaction[riders.size()];
        shownCharges = new int[riders.size()];
        trails = new Trail[riders.size()];
        for (int x = -edge - 1; x <= edge; x++)
            for (int z = -edge - 1; z <= edge; z++) {
                boolean border = x == -edge - 1 || x == edge || z == -edge - 1 || z == edge;
                world.getBlockAt(x, FLOOR, z)
                        .setType(
                                border ? Material.POLISHED_BLACKSTONE : Material.BLACK_CONCRETE,
                                false);
                if (border)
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
        clearDisplays();
        if (heat != null) paintObstacles(false);
        heat = new HotlineRound(random, teams);
        start = firstTick;
        paintObstacles(true);
        for (int i = 0; i < riders.size(); i++) trails[i] = new Trail(i);
    }

    private void paintObstacles(boolean visible) {
        for (var block : heat.obstacles()) {
            world.getBlockAt(block.x(), FLOOR + 1, block.z())
                    .setType(visible ? Material.LIGHT_GRAY_CONCRETE : Material.AIR, false);
            world.getBlockAt(block.x(), FLOOR + 2, block.z())
                    .setType(visible ? Material.SEA_LANTERN : Material.AIR, false);
        }
    }

    private void clearDisplays() {
        displays.forEach(BlockDisplay::remove);
        displays.clear();
    }

    private Location at(Point point, double height) {
        return new Location(world, point.x(), FLOOR + height, point.z());
    }

    private BlockDisplay display(Point point, Material type) {
        var data = type.createBlockData();
        if (data instanceof MultipleFacing pane) {
            pane.setFace(BlockFace.WEST, true);
            pane.setFace(BlockFace.EAST, true);
        }
        var display =
                world.spawn(
                        at(point, 1),
                        BlockDisplay.class,
                        entity -> {
                            entity.setBlock(data);
                            entity.setBrightness(new Display.Brightness(15, 15));
                            entity.setPersistent(false);
                        });
        displays.add(display);
        return display;
    }

    // A pane's local X axis runs along the line. Centre its thickness on the collision segment.
    static Matrix4f paneTransform(Point a, Point b) {
        return new Matrix4f()
                .rotateY((float) Math.atan2(a.z() - b.z(), b.x() - a.x()))
                .scale((float) a.distance(b), 1, 1)
                .translate(0, 0, -.5f);
    }

    private final class Trail {
        private final int rider;
        private final BlockDisplay marker;
        private final Material paneType;
        private final List<Point> span = new ArrayList<>();
        private BlockDisplay pane;

        Trail(int rider) {
            this.rider = rider;
            var head = heat.head(rider);
            String dye = colorOf(teams[rider]).name();
            marker = display(head, Material.valueOf(dye + "_CONCRETE"));
            paneType = Material.valueOf(dye + "_STAINED_GLASS_PANE");
            marker.setTransformationMatrix(
                    new Matrix4f().translate(-.25f, .01f, -.25f).scale(.5f, .04f, .5f));
            span.add(head);
        }

        void ride(Point previous) {
            var head = heat.head(rider);
            seats[rider].teleport(at(head, 1.6), TeleportFlag.EntityState.RETAIN_PASSENGERS);
            marker.teleport(at(head, 1));
            // Keep the newest tick under the rider clear of glass in first person.
            extend(previous);
        }

        void stop() {
            extend(heat.head(rider));
            marker.remove();
        }

        void extend(Point point) {
            if (span.getLast().equals(point)) return;
            // Merge straight runs and tiny camera jitter, never cutting a visible corner.
            if (span.getFirst().distance(point) > 2
                    || span.stream()
                            .anyMatch(p -> p.distanceSqTo(span.getFirst(), point) > .02 * .02)) {
                Point end = span.getLast();
                span.clear();
                span.add(end);
                pane = null;
            }
            Point anchor = span.getFirst();
            if (pane == null) pane = display(anchor, paneType);
            pane.setTransformationMatrix(paneTransform(anchor, point));
            span.add(point);
        }
    }

    @Override
    Location spawn(int index, int count) {
        Location spawn = at(heat.head(index), 1);
        spawn.setYaw(heat.yaw(index));
        spawn.setPitch(6);
        return spawn;
    }

    private Location ledge(int rider) {
        double angle = 2 * Math.PI * rider / riders.size();
        double radius = edge * Math.sqrt(2) + 2;
        return new Location(
                world,
                Math.round(Math.sin(angle) * radius) + .5,
                FLOOR + Math.ceil(edge * .65),
                Math.round(Math.cos(angle) * radius) + .5,
                (float) (180 - Math.toDegrees(angle)),
                25);
    }

    @Override
    Location viewpoint() {
        return new Location(world, 0, FLOOR + edge, edge + 3, 180, 35);
    }

    @Override
    double outHeight() {
        return FLOOR - 4;
    }

    @Override
    void preparePlayer(Player player) {
        showCharges(player, riders.indexOf(player.getUniqueId()));
        player.getInventory().setHeldItemSlot(0);
    }

    private void showCharges(Player player, int rider) {
        int charges = heat.fuel(rider);
        shownCharges[rider] = charges;
        ItemStack item =
                charges == 0
                        ? new ItemStack(Material.GRAY_DYE)
                        : new ItemStack(Material.FEATHER, charges);
        item.editMeta(
                meta ->
                        meta.displayName(
                                I18n.tr(
                                        charges == 0
                                                ? "duo.hotline.empty"
                                                : "duo.hotline.feather")));
        player.getInventory().setItem(0, I18n.item(item, player));
    }

    @Override
    public void onPlayerInteract(PlayerInteractEvent event) {
        event.setCancelled(true);
        if (event.getAction().isRightClick()) tryDash(event.getPlayer(), event.getHand());
    }

    @Override
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        event.setCancelled(true);
        tryDash(event.getPlayer(), event.getHand());
    }

    private void tryDash(Player player, EquipmentSlot hand) {
        if (hand != EquipmentSlot.HAND
                || !playing()
                || elapsed() < start
                || !alive(player)
                || player.getInventory().getHeldItemSlot() != 0
                || player.getInventory().getItemInMainHand().getType() != Material.FEATHER) return;
        int rider = riders.indexOf(player.getUniqueId());
        if (!heat.dash(rider)) return;
        showCharges(player, rider);
        player.sendActionBar(dashStatus(rider));
        player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, .45f, 1.7f);
    }

    private Component dashStatus(int rider) {
        var status = I18n.tr("duo.hotline.help", label(rider), heat.fuel(rider), DASHES);
        int seconds = heat.rechargeSeconds(rider);
        return seconds == 0 ? status : status.append(I18n.tr("duo.hotline.recharge", seconds));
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
            if (restart) {
                preparePlayer(player);
                teleport(player, at);
            }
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
        clearDisplays();
        world.removePluginChunkTickets(services.plugin());
    }

    @Override
    int durationSeconds() {
        return 150;
    }

    @Override
    Component instructions() {
        return I18n.tr("duo.hotline.instructions", TARGET, DASHES, RECHARGE_SECONDS);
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
            if (elapsed >= start && !heat.out(rider)) heat.aim(rider, p.getLocation().getYaw());
            if (elapsed % 10 == 0) {
                p.sendActionBar(
                        elapsed < start
                                ? I18n.tr("duo.hotline.restart", (start - elapsed + 19) / 20)
                                : heat.out(rider) ? I18n.tr("duo.hotline.out") : dashStatus(rider));
            }
            if (elapsed == start || elapsed == start + 200 || elapsed == start + 400)
                p.playSound(
                        p.getLocation(),
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        .7f,
                        elapsed == start ? 1 : 1.7f);
        }
        if (elapsed < start) return;
        Point[] previous = new Point[riders.size()];
        for (int i = 0; i < riders.size(); i++) if (!heat.out(i)) previous[i] = heat.head(i);
        Result result = heat.step();
        for (Player p : players) {
            int i = riders.indexOf(p.getUniqueId());
            if (previous[i] == null) continue;
            if (!heat.out(i)) {
                if (shownCharges[i] != heat.fuel(i)) {
                    showCharges(p, i);
                    p.sendActionBar(dashStatus(i));
                }
                trails[i].ride(previous[i]);
                continue;
            }
            unmount(i);
            teleport(p, ledge(i));
            freezeMovement(p);
            trails[i].stop();
            if (result == Result.RUNNING)
                say(I18n.tr("duo.hotline.crash", names.get(riders.get(i)), label(i)));
        }
        if (result == Result.RUNNING) return;
        int winner = heat.winner();
        if (winner >= 0) scores[winner]++;
        Component outcome =
                winner < 0
                        ? I18n.tr("duo.hotline.draw")
                        : I18n.tr("duo.hotline.point", teamLabel(winner));
        say(outcome);
        for (Player p : alivePlayers())
            p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, .7f, .9f);
        if ((winner >= 0 && scores[winner] >= TARGET) || remainingRoundTicks() == 0) {
            finish(winners());
            return;
        }
        announceTitle(
                outcome,
                winner < 0
                        ? Component.empty()
                        : I18n.tr("duo.hotline.progress", scores[winner], TARGET),
                1);
        // Leave the crash visible before drawing the next board.
        start = elapsed + 50;
        redrawAt = elapsed + 20;
    }

    private Component label(int rider) {
        return teamLabel(teams[rider]);
    }

    private Component teamLabel(int index) {
        return I18n.tr("duo.hotline.label", index + 1, colorOf(index).displayNameComponent());
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        int rider = riders.indexOf(player.getUniqueId());
        var lines = new ArrayList<Component>();
        lines.add(line);
        lines.add(I18n.tr("duo.hotline.target", TARGET));
        lines.add(I18n.tr("duo.hotline.pace", pace(elapsed() - start)));
        if (rider >= 0) {
            lines.add(I18n.tr("duo.hotline.mine", label(rider), scores[teams[rider]]));
            lines.add(I18n.tr("duo.hotline.steer"));
            lines.add(I18n.tr("duo.hotline.boost"));
        }
        int[] alive = new int[scores.length];
        for (int i = 0; i < teams.length; i++) if (!heat.out(i)) alive[teams[i]]++;
        // Keep the leading teams visible within the vanilla sidebar's 15 lines.
        java.util.stream.IntStream.range(0, scores.length)
                .boxed()
                .sorted(java.util.Comparator.comparingInt((Integer i) -> scores[i]).reversed())
                .limit(15 - lines.size())
                .forEach(
                        i ->
                                lines.add(
                                        I18n.tr(
                                                "duo.hotline.team",
                                                teamLabel(i),
                                                scores[i],
                                                alive[i])));
        return lines;
    }

    @Override
    Component status() {
        int active = 0;
        for (int i = 0; i < teams.length; i++) if (!heat.out(i)) active++;
        return I18n.tr(
                "duo.hotline.status",
                active,
                teams.length,
                TimeFormat.clock((remainingRoundTicks() + 19) / 20));
    }

    @Override
    List<UUID> winners() {
        return leaders(scores);
    }

    @Override
    Component scoreLine() {
        return standings(scores);
    }
}
