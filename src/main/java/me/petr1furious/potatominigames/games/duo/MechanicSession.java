package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

final class MechanicSession extends DuoSession {
    private record Station(
            List<UUID> pair, MechanicArena arena, MechanicRound round, long[] nextPress) {
        int seat(Player player) {
            return pair.indexOf(player.getUniqueId());
        }
    }

    private final List<Station> stations = new ArrayList<>();

    MechanicSession(SessionServices s, DuoConfig c) {
        super(s, c, "mechanic", true);
    }

    @Override
    void buildArena() {
        long seed = random.nextLong();
        for (int i = 0; i < (four() ? 2 : 1); i++) {
            var pair = four() ? team(i) : List.copyOf(names.keySet());
            int offset = i * 48;
            keepDisplaysLoaded(offset, 8, 4);
            var arena = new MechanicArena(world, offset);
            var round = new MechanicRound(new Random(seed));
            stations.add(new Station(pair, arena, round, new long[2]));
            arena.build();
            arena.update(round, 0);
        }
    }

    private Station station(Player player) {
        return stations.get(four() ? side(player.getUniqueId()) : 0);
    }

    @Override
    Location spawn(int index, int count) {
        return stations.get(index % stations.size()).arena.spawn(index / stations.size());
    }

    @Override
    Location viewpoint() {
        var first = stations.getFirst();
        return first.arena.spawn(first.round.mechanic()).add(0, 1, 1);
    }

    @Override
    double outHeight() {
        return 76;
    }

    @Override
    int durationSeconds() {
        return MechanicRound.SECONDS;
    }

    private static Component tr(String key, Object... args) {
        return I18n.tr("duo.mechanic." + key, args);
    }

    @Override
    Component instructions() {
        return tr("instructions", MechanicRound.PANELS, MechanicRound.SECONDS / 60);
    }

    @Override
    Component status() {
        var round = stations.getFirst().round;
        if (four())
            return tr(
                    "race.status",
                    round.solved(),
                    stations.getLast().round.solved(),
                    (remainingRoundTicks() + 19) / 20);
        return tr(
                "status", round.solved(), MechanicRound.PANELS, (remainingRoundTicks() + 19) / 20);
    }

    @Override
    Component scoreLine() {
        var round = stations.getFirst().round;
        if (four()) {
            var rival = stations.getLast().round;
            return tr(
                    "race.score",
                    round.solved(),
                    round.misses(),
                    rival.solved(),
                    rival.misses(),
                    (elapsed() + 19) / 20);
        }
        return tr(
                "result",
                round.solved(),
                MechanicRound.PANELS,
                round.misses(),
                (elapsed() + 19) / 20);
    }

    @Override
    List<UUID> winners() {
        Station first = stations.getFirst();
        if (!four()) return first.round.won() ? first.pair : List.of();
        int leader = first.round.raceLeader(stations.getLast().round);
        return leader < 0 ? List.of() : stations.get(leader).pair;
    }

    @Override
    void beginPlay() {
        if (four()) say(tr("race.instructions"));
        for (Station station : stations) brief(station);
    }

    @Override
    void playTick(long elapsed) {
        if (elapsed % 20 != 0) return;
        for (Station station : stations)
            if (station.round.panel().kind == MechanicPanel.Kind.CLOCK)
                station.arena.clock(station.round, elapsed);
    }

    private static Component role(boolean mechanic) {
        return mechanic
                ? tr("mechanic").color(NamedTextColor.AQUA)
                : tr("dispatcher").color(NamedTextColor.YELLOW);
    }

    private List<Player> partners(Station station) {
        return alivePlayers().stream().filter(p -> station.seat(p) >= 0).toList();
    }

    private void brief(Station station) {
        var round = station.round;
        String id = round.panel().kind.name().toLowerCase(java.util.Locale.ROOT);
        for (Player p : partners(station)) {
            boolean mechanic = station.seat(p) == round.mechanic();
            p.sendActionBar(role(mechanic));
            p.sendMessage(role(mechanic).append(Component.space()).append(tr("title." + id)));
            p.sendMessage(tr((mechanic ? "control." : "manual.") + id));
        }
    }

    static List<Component> view(MechanicRound game, int side, Component line) {
        if (side < 0 || game.won()) return List.of(line);
        var panel = game.panel();
        boolean mechanic = side == game.mechanic();
        var lines = new ArrayList<Component>();
        lines.add(role(mechanic));
        lines.add(tr("title." + panel.kind.name().toLowerCase(java.util.Locale.ROOT)));
        lines.add(line);
        for (String row : mechanic ? panel.instruments : panel.manual)
            lines.add(Component.text(row, NamedTextColor.WHITE));
        if (mechanic) {
            String entered = panel.display();
            lines.add(tr("input", entered.isEmpty() ? "—" : entered));
            lines.add(tr("controls"));
        }
        lines.add(tr("mistakes", game.misses()));
        return List.copyOf(lines);
    }

    @Override
    List<Component> sidebarLines(Player p, Component line) {
        if (!names.containsKey(p.getUniqueId())) return List.of(line);
        var station = station(p);
        if (four() && playing())
            line =
                    tr(
                            "status",
                            station.round.solved(),
                            MechanicRound.PANELS,
                            (remainingRoundTicks() + 19) / 20);
        return view(station.round, station.seat(p), line);
    }

    @Override
    public void onPlayerInteract(PlayerInteractEvent event) {
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!playing()
                || !alive(player)
                || event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) return;
        var station = station(player);
        var round = station.round;
        var arena = station.arena;
        int side = station.seat(player);
        if (side != round.mechanic() || elapsed() < station.nextPress[side]) return;
        int key = arena.key(side, event.getClickedBlock());
        if (key < 0) return;
        if (round.locked(elapsed())) {
            player.sendActionBar(tr("locked"));
            return;
        }
        var action = round.press(side, key, elapsed());
        station.nextPress[side] = elapsed() + 5;
        switch (action) {
            case IGNORED -> {
                return;
            }
            case EDIT ->
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .55f, 1);
            case RESET -> cue(station, tr("reset"), Sound.BLOCK_NOTE_BLOCK_BASS);
            case SWAP -> {
                Component swap = tr("swap", round.solved(), MechanicRound.PANELS);
                if (!four()) say(swap);
                for (Player p : partners(station)) {
                    if (four()) p.sendMessage(swap.color(NamedTextColor.GOLD));
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.5f);
                }
                brief(station);
            }
            case WIN -> {
                cue(station, tr("win"), Sound.ENTITY_PLAYER_LEVELUP);
                finish(winners());
                return;
            }
        }
        arena.update(round, elapsed());
        for (Player p : partners(station))
            services.sidebar().update(p, title, sidebarLines(p, status()));
    }

    private void cue(Station station, Component message, Sound sound) {
        for (Player p : partners(station)) {
            p.sendActionBar(message);
            p.playSound(p.getLocation(), sound, .8f, 1);
        }
    }

    @Override
    void cleanup() {
        for (Station station : stations) station.arena.close();
    }
}
