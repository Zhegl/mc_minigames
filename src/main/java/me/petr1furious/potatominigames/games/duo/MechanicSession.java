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
        arena.update(round, 0);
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
        return tr("instructions", MechanicRound.PANELS, MechanicRound.SECONDS / 60);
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
    void playTick(long elapsed) {
        if (round.panel().kind == MechanicPanel.Kind.CLOCK && elapsed % 20 == 0)
            arena.clock(round, elapsed);
    }

    private static Component role(boolean mechanic) {
        return mechanic
                ? tr("mechanic").color(NamedTextColor.AQUA)
                : tr("dispatcher").color(NamedTextColor.YELLOW);
    }

    private void brief() {
        String id = round.panel().kind.name().toLowerCase(java.util.Locale.ROOT);
        for (Player p : alivePlayers()) {
            boolean mechanic = pair.get(round.mechanic()).equals(p.getUniqueId());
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
        return view(round, pair.indexOf(p.getUniqueId()), line);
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
        if (side != round.mechanic() || elapsed() < nextPress[side]) return;
        int key = arena.key(side, event.getClickedBlock());
        if (key < 0) return;
        if (round.locked(elapsed())) {
            player.sendActionBar(tr("locked"));
            return;
        }
        var action = round.press(side, key, elapsed());
        nextPress[side] = elapsed() + 5;
        switch (action) {
            case IGNORED -> {
                return;
            }
            case EDIT ->
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .55f, 1);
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
        arena.update(round, elapsed());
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
