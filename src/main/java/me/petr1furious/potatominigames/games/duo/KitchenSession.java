package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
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
    private record Chef(int pair, int pantry) {}

    private final Map<UUID, Chef> chefs = new HashMap<>();
    private final Map<UUID, Long> nextClick = new HashMap<>();
    private final List<KitchenArena> arenas = new ArrayList<>();
    private KitchenRound[] rounds;

    KitchenSession(SessionServices s, DuoConfig c) {
        super(s, c, "kitchen", true);
    }

    @Override
    void buildArena() {
        rounds = KitchenRound.forPairs(random.nextLong(), teamCount());
        for (int pair = 0; pair < rounds.length; pair++) {
            keepDisplaysLoaded(pair * KitchenArena.SPACING, 9, 11);
            var arena = new KitchenArena(world, pair);
            arenas.add(arena);
            arena.build();
            for (int lane = 0; lane < 2; lane++) arena.refresh(lane, rounds[pair].phase(lane));
        }
        for (UUID id : names.keySet()) {
            int pair = side(id);
            chefs.put(id, new Chef(pair, team(pair).indexOf(id)));
        }
    }

    @Override
    void preparePlayer(Player player) {
        var chef = chefs.get(player.getUniqueId());
        arenas.get(chef.pair()).localizeBoard(chef.pantry(), player);
    }

    @Override
    Location spawn(int index, int count) {
        var chef = chefs.get(List.copyOf(names.keySet()).get(index));
        return arenas.get(chef.pair()).spawn(chef.pantry());
    }

    @Override
    Location viewpoint() {
        return arenas.getFirst().viewpoint();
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
        return tr("instructions", tr(teamCount() > 1 ? "race" : "quota", KitchenRound.TARGET));
    }

    @Override
    void beginPlay() {
        say(tr("rules", KitchenRound.COOK / 20, KitchenRound.BURN / 20));
    }

    @Override
    void playTick(long elapsed) {
        if (rounds.length > 1 && mostServed() >= KitchenRound.TARGET) {
            finish(winners());
            return;
        }
        for (int pair = 0; pair < rounds.length; pair++) advance(pair, elapsed);
    }

    private void advance(int pair, long elapsed) {
        var round = rounds[pair];
        var arena = arenas.get(pair);
        var a = round.phase(0);
        var b = round.phase(1);
        int missed = round.missed;
        round.advance(elapsed);
        if (missed == round.missed && a == round.phase(0) && b == round.phase(1)) return;
        for (int lane = 0; lane < 2; lane++) {
            var phase = round.phase(lane);
            if (phase != (lane == 0 ? a : b)) {
                arena.refresh(lane, phase);
                if (phase == KitchenRound.Phase.READY) sound(pair, Sound.BLOCK_NOTE_BLOCK_BELL);
            }
        }
        if (missed != round.missed) sound(pair, Sound.BLOCK_NOTE_BLOCK_BASS);
        for (var p : alivePlayers()) {
            if (chefs.get(p.getUniqueId()).pair() != pair) continue;
            if (missed != round.missed) showHand(p);
            services.sidebar().update(p, title, sidebarLines(p, status()));
        }
    }

    private void sound(int pair, Sound sound) {
        for (var player : alivePlayers())
            if (chefs.get(player.getUniqueId()).pair() == pair)
                player.playSound(player.getLocation(), sound, .65f, 1.1f);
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
        UUID id = p.getUniqueId();
        var chef = chefs.get(id);
        var round = rounds[chef.pair()];
        var arena = arenas.get(chef.pair());
        var station = arena.station(event.getClickedBlock());
        int side = chef.pantry();
        if (station == null || station.side() != side || elapsed() < nextClick.getOrDefault(id, 0L))
            return;
        int index = station.index();
        var result =
                switch (station.kind()) {
                    case SUPPLY -> round.take(side, index);
                    case BOARD -> round.chop(side);
                    case STOVE -> round.stove(side, index, p.isSneaking(), elapsed());
                    case COUNTER -> round.serve(side, index, elapsed());
                };
        if (result == KitchenRound.Action.IGNORED) return;
        nextClick.put(id, elapsed() + 5);
        showHand(p);
        switch (result) {
            case SERVED, STARTED, PICKED_UP -> {
                if (result == KitchenRound.Action.SERVED) {
                    sound(chef.pair(), Sound.ENTITY_PLAYER_LEVELUP);
                    if (index == 0) arena.refresh(1, round.phase(1));
                }
                arena.refresh(index, round.phase(index));
                var line = status();
                for (var viewer : alivePlayers())
                    if (result == KitchenRound.Action.SERVED
                            || side(viewer.getUniqueId()) == chef.pair())
                        services.sidebar().update(viewer, title, sidebarLines(viewer, line));
            }
            default -> {
                p.playSound(
                        p.getLocation(),
                        result == KitchenRound.Action.CHOPPED
                                ? Sound.BLOCK_WOOD_BREAK
                                : Sound.BLOCK_NOTE_BLOCK_HAT,
                        .6f,
                        1.3f);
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
        var chef = chefs.get(player.getUniqueId());
        var round = rounds[chef.pair()];
        int side = chef.pantry();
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
        var chef = chefs.get(player.getUniqueId());
        if (chef == null) return List.of(line);
        var round = rounds[chef.pair()];
        int side = chef.pantry();
        var lines = new ArrayList<Component>();
        lines.add(line);
        if (rounds.length > 1)
            lines.add(
                    tr("your_pair", chef.pair() + 1, round.served, KitchenRound.TARGET)
                            .color(colorOf(chef.pair()).textColor()));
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

    private int mostServed() {
        int best = 0;
        for (var round : rounds) best = Math.max(best, round.served);
        return best;
    }

    @Override
    Component status() {
        long seconds = (remainingRoundTicks() + 19) / 20;
        return tr(
                rounds.length > 1 ? "race_status" : "status",
                mostServed(),
                KitchenRound.TARGET,
                seconds);
    }

    @Override
    Component scoreLine() {
        if (rounds.length == 1) {
            var round = rounds[0];
            return tr("result", round.served, KitchenRound.TARGET, round.best, round.missed);
        }
        var scores = new ArrayList<Component>();
        for (int i = 0; i < rounds.length; i++) {
            var round = rounds[i];
            scores.add(
                    tr("race_result", i + 1, round.served, round.missed)
                            .color(colorOf(i).textColor()));
        }
        return Component.join(JoinConfiguration.separator(Component.space()), scores);
    }

    @Override
    List<UUID> winners() {
        int winner = KitchenRound.winner(rounds);
        return winner < 0 ? List.of() : team(winner);
    }

    @Override
    void cleanup() {
        arenas.forEach(KitchenArena::close);
    }
}
