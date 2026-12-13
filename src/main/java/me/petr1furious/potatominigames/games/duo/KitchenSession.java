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
import java.util.Map;
import java.util.UUID;

final class KitchenSession extends DuoSession {
    private final Map<UUID, Integer> sides = new HashMap<>();
    private final long[] nextClick = new long[2];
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
        for (int lane = 0; lane < 2; lane++) arena.refresh(lane, round.phase(lane));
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
        say(tr("rules", KitchenRound.COOK / 20, KitchenRound.BURN / 20));
    }

    @Override
    void playTick(long elapsed) {
        var a = round.phase(0);
        var b = round.phase(1);
        int missed = round.missed;
        round.advance(elapsed);
        if (missed == round.missed && a == round.phase(0) && b == round.phase(1)) return;
        for (int lane = 0; lane < 2; lane++) {
            var phase = round.phase(lane);
            if (phase != (lane == 0 ? a : b)) {
                arena.refresh(lane, phase);
                if (phase == KitchenRound.Phase.READY) sound(Sound.BLOCK_NOTE_BLOCK_BELL);
            }
        }
        if (missed != round.missed) sound(Sound.BLOCK_NOTE_BLOCK_BASS);
        for (var p : alivePlayers()) {
            if (missed != round.missed) showHand(p);
            services.sidebar().update(p, title, sidebarLines(p, status()));
        }
    }

    private void sound(Sound sound) {
        for (var player : alivePlayers()) player.playSound(player.getLocation(), sound, .65f, 1.1f);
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
        if (station == null || station.side() != side || elapsed() < nextClick[side]) return;
        int index = station.index();
        var result =
                switch (station.kind()) {
                    case SUPPLY -> round.take(side, index, p.isSneaking());
                    case STOVE -> round.stove(side, index, p.isSneaking(), elapsed());
                    case COUNTER -> round.serve(side, index, elapsed());
                };
        if (result == KitchenRound.Action.IGNORED) return;
        nextClick[side] = elapsed() + 5;
        showHand(p);
        switch (result) {
            case SERVED, STARTED, PICKED_UP -> {
                if (result == KitchenRound.Action.SERVED) {
                    sound(Sound.ENTITY_PLAYER_LEVELUP);
                    arena.refresh(1, round.phase(1));
                }
                arena.refresh(index, round.phase(index));
                for (var viewer : alivePlayers())
                    services.sidebar().update(viewer, title, sidebarLines(viewer, status()));
            }
            default -> {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .6f, 1.3f);
                services.sidebar().update(p, title, sidebarLines(p, status()));
            }
        }
    }

    private static Component ingredientName(int side, KitchenRound.Ingredient item) {
        var food =
                Component.translatable(
                        KitchenArena.ingredient(side, item.index()).translationKey());
        return tr(item.chopped() ? "chopped" : "whole", food);
    }

    private void showHand(Player player) {
        int side = sides.get(player.getUniqueId());
        int plate = round.plate(side);
        var hand = round.hand(side);
        if (plate < 0 && hand == null) {
            player.getInventory().setItem(0, null);
            return;
        }
        var item =
                new ItemStack(
                        plate >= 0
                                ? Material.RABBIT_STEW
                                : KitchenArena.ingredient(side, hand.index()));
        var meta = item.getItemMeta();
        meta.displayName(plate >= 0 ? tr("carry", color(plate)) : ingredientName(side, hand));
        item.setItemMeta(meta);
        player.getInventory().setItem(0, I18n.item(item, player));
        player.getInventory().setHeldItemSlot(0);
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        Integer side = sides.get(player.getUniqueId());
        if (side == null) return List.of(line);
        var lines = new ArrayList<Component>();
        lines.add(line);
        lines.add(tr("partner").color(NamedTextColor.YELLOW));
        for (int lane = 0; lane < 2; lane++) {
            var slip = round.slip(side, lane);
            if (slip.phase() == KitchenRound.Phase.CLOSED) continue;
            long seconds = Math.max(0, (slip.expires() - elapsed() + 19) / 20);
            lines.add(
                    tr("ticket", color(lane), slip.number(), seconds)
                            .color(seconds <= 6 ? NamedTextColor.RED : NamedTextColor.WHITE));
            switch (slip.phase()) {
                case PREP -> {
                    int order = 0;
                    for (var food : slip.forPartner())
                        lines.add(tr("ingredient", ++order, ingredientName(1 - side, food)));
                    lines.add(tr("placed", slip.placed()).color(NamedTextColor.GRAY));
                }
                case COOKING -> lines.add(tr("cooking", (slip.readyAt() - elapsed() + 19) / 20));
                case READY -> lines.add(tr("ready").color(NamedTextColor.GREEN));
                case CARRIED -> lines.add(tr("carried"));
                default -> {}
            }
        }
        lines.add(tr("streak", round.streak, round.missed));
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
