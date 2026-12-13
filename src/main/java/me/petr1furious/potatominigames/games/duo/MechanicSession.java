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
import java.util.UUID;

final class MechanicSession extends DuoSession {
    private final MechanicRound round = new MechanicRound(random);
    private final long[] nextPress = new long[2];
    private MechanicArena arena;
    private List<UUID> pair;

    MechanicSession(SessionServices s, DuoConfig c) {
        super(s, c, "mechanic", true);
    }

    @Override
    void buildArena() {
        pair = List.copyOf(names.keySet());
        arena = new MechanicArena(world);
        arena.build();
        arena.update(round);
    }

    @Override
    Location spawn(int index, int count) {
        return arena.spawn(index);
    }

    @Override
    Location viewpoint() {
        return arena.spawn(round.mechanic()).add(0, 1, 1);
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
        return tr("instructions", MechanicRound.PANELS);
    }

    @Override
    Component status() {
        return tr(
                "status", round.solved(), MechanicRound.PANELS, (remainingRoundTicks() + 19) / 20);
    }

    @Override
    Component scoreLine() {
        return tr(
                "result",
                round.solved(),
                MechanicRound.PANELS,
                round.misses(),
                (elapsed() + 19) / 20);
    }

    @Override
    List<UUID> winners() {
        return round.won() ? pair : List.of();
    }

    @Override
    void beginPlay() {
        brief();
    }

    @Override
    void playTick(long elapsed) {}

    private Component role(boolean mechanic) {
        return mechanic
                ? tr("mechanic").color(NamedTextColor.AQUA)
                : tr("dispatcher").color(NamedTextColor.YELLOW);
    }

    private void brief() {
        for (Player player : alivePlayers()) {
            boolean mechanic = pair.get(round.mechanic()).equals(player.getUniqueId());
            player.sendActionBar(role(mechanic));
            player.sendMessage(
                    role(mechanic)
                            .append(Component.space())
                            .append(tr(mechanic ? "mechanic_help" : "dispatcher_help")));
            if (!mechanic) player.sendMessage(tr(round.reversed() ? "backwards" : "forwards"));
        }
    }

    private Component code() {
        StringBuilder letters = new StringBuilder();
        for (int i = 0; i < round.length(); i++) letters.append((char) ('A' + round.letter(i)));
        return tr("code", letters.toString()).color(NamedTextColor.AQUA);
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        int side = pair.indexOf(player.getUniqueId());
        if (side < 0 || round.won()) return List.of(line, scoreLine());
        boolean mechanic = side == round.mechanic();
        var lines = new ArrayList<Component>();
        lines.add(role(mechanic));
        lines.add(line);
        lines.add(tr("step", round.step() + 1, round.length()));
        if (mechanic || round.shared()) lines.add(code());
        if (mechanic) {
            lines.add(tr(round.shared() ? "shared" : "share"));
            lines.add(tr("enter"));
        } else {
            lines.add(tr(round.reversed() ? "reverse" : "normal").color(NamedTextColor.YELLOW));
            for (int r = 0; r < 3; r++) {
                Component row = Component.text((char) ('A' + r) + "   ");
                for (int i = 0; i < round.length(); i++) {
                    row =
                            row.append(
                                            Component.text(
                                                    round.digit(r, i),
                                                    i == round.column()
                                                            ? NamedTextColor.GREEN
                                                            : NamedTextColor.GRAY))
                                    .append(Component.space());
                }
                lines.add(row);
            }
            lines.add(tr("relay"));
        }
        if (round.signal() != 0)
            lines.add(tr("signal", round.signal()).color(NamedTextColor.GREEN));
        lines.add(tr("mistakes", round.misses()));
        return lines;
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
        int side = pair.indexOf(player.getUniqueId());
        int key = arena.key(side, event.getClickedBlock());
        if (key < 0 || elapsed() < nextPress[side]) return;
        if (round.locked(elapsed())) {
            player.sendActionBar(tr("locked"));
            return;
        }
        var action = round.press(side, key, elapsed());
        nextPress[side] = elapsed() + 5;
        switch (action) {
            case IGNORED -> player.sendActionBar(tr("relay"));
            case RADIO -> cue(code(), Sound.BLOCK_NOTE_BLOCK_CHIME);
            case SIGNAL -> cue(tr("signal", key), Sound.BLOCK_NOTE_BLOCK_HAT);
            case CORRECT ->
                    cue(tr("correct", round.step(), round.length()), Sound.BLOCK_NOTE_BLOCK_PLING);
            case RESET -> cue(tr("reset"), Sound.BLOCK_NOTE_BLOCK_BASS);
            case SWAP -> {
                say(tr("swap", round.solved(), MechanicRound.PANELS));
                for (Player p : alivePlayers())
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.5f);
                brief();
            }
            case WIN -> {
                cue(tr("win"), Sound.ENTITY_PLAYER_LEVELUP);
                finish(winners());
                return;
            }
        }
        arena.update(round);
        for (Player p : alivePlayers())
            services.sidebar().update(p, title, sidebarLines(p, status()));
    }

    private void cue(Component message, Sound sound) {
        for (Player p : alivePlayers()) {
            p.sendActionBar(message);
            p.playSound(p.getLocation(), sound, .8f, 1);
        }
    }

    @Override
    void cleanup() {
        if (arena != null) arena.close();
    }
}
