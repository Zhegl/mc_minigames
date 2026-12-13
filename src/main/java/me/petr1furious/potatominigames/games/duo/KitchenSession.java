package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

final class KitchenSession extends DuoSession {
    private final Map<UUID, Integer> sides = new HashMap<>();
    private KitchenArena arena;
    private KitchenRound round;

    KitchenSession(SessionServices s, DuoConfig c) {
        super(s, c, "kitchen", true);
    }

    @Override
    void buildArena() {
        round = new KitchenRound(random);
        arena = new KitchenArena(world);
        arena.build();
        arena.refresh(round);
    }

    @Override
    void preparePlayer(Player player) {
        sides.put(player.getUniqueId(), sides.size());
    }

    @Override
    Location spawn(int index, int count) {
        return arena.spawn(index);
    }

    @Override
    Location viewpoint() {
        return arena.viewpoint();
    }

    @Override
    double outHeight() {
        return 76;
    }

    @Override
    int durationSeconds() {
        return KitchenRound.SECONDS;
    }

    @Override
    long arenaTime() {
        return 6000;
    }

    private static Component tr(String key, Object... args) {
        return I18n.tr("duo.kitchen." + key, args);
    }

    private static Component color(int lane) {
        return tr(lane == 0 ? "blue" : "orange")
                .color(lane == 0 ? NamedTextColor.AQUA : NamedTextColor.GOLD);
    }

    @Override
    Component instructions() {
        return tr("instructions", KitchenRound.TARGET);
    }

    @Override
    void beginPlay() {
        say(tr("serve_hint"));
        for (var p : alivePlayers()) p.sendActionBar(tr("start"));
    }

    @Override
    void playTick(long elapsed) {
        var a = round.tickets[0].phase;
        var b = round.tickets[1].phase;
        int missed = round.missed;
        round.advance(elapsed);
        if (missed != round.missed || a != round.tickets[0].phase || b != round.tickets[1].phase) {
            refresh();
            for (int lane = 0; lane < 2; lane++) {
                var next = round.tickets[lane].phase;
                var old = lane == 0 ? a : b;
                if (next == KitchenRound.Phase.READY && next != old) {
                    notifyTeam(tr("ready", color(lane)), Sound.BLOCK_NOTE_BLOCK_BELL);
                } else if (next == KitchenRound.Phase.PREP && old == KitchenRound.Phase.CLOSED) {
                    notifyTeam(tr("second"), Sound.BLOCK_NOTE_BLOCK_CHIME);
                }
            }
            if (missed != round.missed) notifyTeam(tr("missed"), Sound.BLOCK_NOTE_BLOCK_BASS);
        }
    }

    private void notifyTeam(Component line, Sound sound) {
        for (var player : alivePlayers()) {
            player.sendActionBar(line);
            player.playSound(player.getLocation(), sound, .65f, 1.1f);
        }
    }

    @Override
    public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onPlayerInteract(PlayerInteractEvent event) {
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (!playing()
                || !alive(p)
                || event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) return;
        var station = arena.station(event.getClickedBlock());
        int side = sides.get(p.getUniqueId());
        if (station == null || station.side() != side) return;
        int index = station.index();
        KitchenRound.Action result =
                switch (station.kind()) {
                    case SUPPLY -> round.take(side, index);
                    case STOVE -> round.stove(side, index, elapsed());
                    case COUNTER -> round.serve(side, index, elapsed());
                };
        if (result == KitchenRound.Action.SERVED) {
            if (round.served == KitchenRound.TARGET) say(tr("target"));
            if (round.served == 1) say(tr("second"));
            notifyTeam(tr("served", round.served, round.streak), Sound.ENTITY_PLAYER_LEVELUP);
        } else {
            p.sendActionBar(tr("action." + result.name().toLowerCase(Locale.ROOT)));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .6f, 1.3f);
        }
        refresh();
    }

    private void refresh() {
        arena.refresh(round);
        for (var player : alivePlayers()) {
            int side = sides.get(player.getUniqueId());
            int plate = round.plate(side);
            int hand = round.hand[side];
            ItemStack item = null;
            if (plate >= 0) {
                item = new ItemStack(Material.RABBIT_STEW);
                var meta = item.getItemMeta();
                meta.displayName(tr("carry", color(plate)));
                item.setItemMeta(meta);
                item = I18n.item(item, player);
            } else if (hand >= 0) item = new ItemStack(KitchenArena.ingredient(side, hand));
            player.getInventory().setItem(0, item);
            if (item != null) player.getInventory().setHeldItemSlot(0);
            services.sidebar().update(player, title, sidebarLines(player, status()));
        }
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        int side = sides.getOrDefault(player.getUniqueId(), 0);
        var lines = new ArrayList<Component>();
        lines.add(line);
        for (int lane = 0; lane < 2; lane++) {
            var t = round.tickets[lane];
            if (t.phase == KitchenRound.Phase.CLOSED) continue;
            long seconds = Math.max(0, (t.expires() - elapsed() + 19) / 20);
            lines.add(
                    tr("ticket", color(lane), seconds)
                            .color(seconds <= 6 ? NamedTextColor.RED : NamedTextColor.WHITE));
            switch (t.phase) {
                case PREP -> {
                    for (int ingredient : t.needs[side])
                        if (ingredient >= 0) {
                            var food =
                                    Component.translatable(
                                            KitchenArena.ingredient(side, ingredient)
                                                    .translationKey());
                            lines.add(tr(round.hand[side] == ingredient ? "add" : "fetch", food));
                        }
                    if (t.next(side) < 0) lines.add(tr("partner"));
                }
                case COOKING -> lines.add(tr("cooking", (t.readyAt - elapsed() + 19) / 20));
                case READY -> lines.add(tr("take_meal").color(NamedTextColor.GREEN));
                case CARRIED -> lines.add(tr(t.carrier == side ? "deliver" : "on_way"));
                default -> {}
            }
        }
        lines.add(tr("streak", round.streak, round.best));
        lines.add(tr("controls"));
        return lines;
    }

    @Override
    Component status() {
        return tr("status", round.served, KitchenRound.TARGET, (remainingRoundTicks() + 19) / 20);
    }

    @Override
    Component scoreLine() {
        return tr("result", round.served, KitchenRound.TARGET, round.best, round.missed);
    }

    @Override
    List<UUID> winners() {
        return round.served >= KitchenRound.TARGET ? List.copyOf(names.keySet()) : List.of();
    }

    @Override
    void cleanup() {
        if (arena != null) arena.close();
    }
}
