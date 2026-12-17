package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.WaitForItRound.Task.*;

import me.petr1furious.potatominigames.games.party.WaitForItRound.Scoring;
import me.petr1furious.potatominigames.games.party.WaitForItRound.Task;
import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Material;

import java.util.*;

public final class WaitForItCheck {
    private static final UUID ALICE = new UUID(0, 1),
            BOB = new UUID(0, 2),
            CAROL = new UUID(0, 3),
            DAVE = new UUID(0, 4),
            OBSERVER = new UUID(0, 99);
    private static final List<UUID> PLAYERS = List.of(ALICE, BOB, CAROL, DAVE);

    public static void main(String[] args) {
        synchronizedCommands();
        topThreeOnly();
        quantityAndTies();
        sampleDecks();
        sharedArenaAndPlots();
        craftingDragStaysInTheGrid();
        I18n.register();
        try {
            prompts();
        } finally {
            I18n.unregister();
        }
        System.out.println(
                "Wait For It passed: 55 commands, synchronized clock, participation, speed,"
                        + " quantity, open arena and plot isolation");
    }

    private static void synchronizedCommands() {
        var game = new WaitForItRound(PLAYERS, List.of(JUMPS, SKY));
        check(!game.record(ALICE, 0) && game.advance(5), "No countdown progress");
        long deadline = 5 + JUMPS.seconds * 20L;
        check(!game.record(OBSERVER, 5) && !game.record(BOB, 4), "Roster and start tick");
        for (var player : PLAYERS) {
            check(game.record(player, 5), "First jump");
            if (player != DAVE) check(game.record(player, 6), "Second jump");
        }
        check(
                !game.record(ALICE, 7) && !game.advance(8) && !game.settle(8, PLAYERS),
                "Nobody can start early");
        check(!game.record(DAVE, deadline) && game.settle(deadline, PLAYERS), "Exclusive deadline");
        check(
                game.score(ALICE) == 1
                        && game.score(BOB) == 1
                        && game.score(CAROL) == 1
                        && game.score(DAVE) == 0,
                "One per success");
        check(
                !game.settle(deadline, PLAYERS)
                        && !game.advance(deadline + 19)
                        && !game.record(DAVE, deadline + 10),
                "One reveal, no late credit");
        check(
                game.advance(deadline + 20) && game.count(DAVE) == 0 && game.task() == SKY,
                "Same fresh command after a miss");
        for (var player : PLAYERS) game.record(player, deadline + 21);
        check(
                game.settle(deadline + 22, PLAYERS)
                        && game.award(DAVE) == 1
                        && game.score(ALICE) == 2,
                "All four players can earn a point");
        check(
                !game.advance(deadline + 42) && game.result(Set.copyOf(PLAYERS)).place(DAVE) == 4,
                "End of deck");
    }

    private static void topThreeOnly() {
        var early = new WaitForItRound(PLAYERS, List.of(BELL));
        early.advance(0);
        early.record(ALICE, 1);
        early.record(BOB, 2);
        check(!early.settle(2, PLAYERS), "Third place is still open");
        early.record(CAROL, 3);
        check(
                early.settle(3, PLAYERS) && !early.record(DAVE, 4),
                "Skip idle time once the podium is full");
        var game = new WaitForItRound(PLAYERS, List.of(LOGS));
        game.advance(0);
        for (int i = 0; i < 3; i++) for (var player : PLAYERS) game.record(player, i);
        for (var player : List.of(DAVE, BOB, ALICE, CAROL)) game.record(player, 4);
        check(
                game.settle(5, PLAYERS)
                        && game.score(DAVE) == 3
                        && game.score(BOB) == 2
                        && game.score(ALICE) == 1
                        && game.score(CAROL) == 0,
                "First three completions even on one tick");
        check(
                game.result(Set.of(ALICE, BOB, OBSERVER))
                        .places()
                        .equals(List.of(List.of(BOB), List.of(ALICE))),
                "Only eligible competitors place");
        var timeout = new WaitForItRound(PLAYERS, List.of(LOGS));
        timeout.advance(0);
        timeout.record(ALICE, 1);
        timeout.settle(LOGS.seconds * 20L, PLAYERS);
        check(timeout.score(ALICE) == 0, "No partial speed points");
    }

    private static void quantityAndTies() {
        var game = new WaitForItRound(PLAYERS, List.of(PAINT));
        game.advance(0);
        for (var id : List.of(BOB, ALICE, CAROL, BOB, ALICE, CAROL, DAVE, DAVE, DAVE))
            game.record(id, 1);
        long end = PAINT.seconds * 20L;
        check(
                !game.settle(end - 1, PLAYERS) && !game.record(ALICE, end),
                "Use the full counting window");
        check(
                game.settle(end, PLAYERS)
                        && game.award(DAVE) == 3
                        && game.award(BOB) == 2
                        && game.award(ALICE) == 1
                        && game.award(CAROL) == 0,
                "Most, then earliest at the same count");
        var empty = new WaitForItRound(PLAYERS, List.of(SHUTTLE));
        empty.advance(0);
        empty.record(DAVE, 1);
        empty.settle(500, List.of(ALICE, BOB, CAROL));
        check(
                PLAYERS.stream().allMatch(id -> empty.score(id) == 0)
                        && empty.result(Set.copyOf(PLAYERS)).places().size() == 1,
                "No points for zero, withdrawals or idle players. Final ties share a place");
    }

    private static void sampleDecks() {
        var random = new Random(127);
        var seen = EnumSet.noneOf(Task.class);
        for (int run = 0; run < 256; run++) {
            var deck = WaitForItRound.selectTasks(random);
            check(
                    deck.size() == 18 && deck.stream().map(t -> t.family).distinct().count() == 18,
                    "One per family");
            check(
                    deck.getFirst().scoring == Scoring.ALL
                            && deck.stream().map(t -> t.scoring).distinct().count() == 3,
                    "Intro and varied awards");
            seen.addAll(deck);
        }
        check(
                seen.size() == 55 && seen.equals(EnumSet.allOf(Task.class)),
                "Entire catalog available");
        for (Task task : Task.values()) {
            check(
                    task.seconds >= 5
                            && task.seconds <= 14
                            && (task.needed == 0) == (task.scoring == Scoring.MOST),
                    task.key);
            var layout = WaitForItLayout.generate(task, random);
            if (!layout.route.isEmpty())
                check(layout.route.size() == task.needed, "All route steps");
            if (task.family == WaitForItRound.Family.BUILD)
                check(layout.placements.size() + 1 == task.needed, "Build before crossing");
            if (task.personal())
                for (var p : layout.tiles.keySet())
                    check(
                            Math.abs(p.x()) <= 4 && p.z() >= 0 && p.z() <= 8,
                            "Within the plot " + task);
            if (!layout.placements.isEmpty() || !layout.breakable.isEmpty())
                check(task.personal(), "No shared edits");
        }
    }

    private static void sharedArenaAndPlots() {
        var blocks = new PartyArenaCheck.WorldMap();
        var arena = new WaitForItArena(blocks.world, 12);
        var random = new Random(5);
        int floor = WaitForItArena.FLOOR;
        arena.prepare(CHECKPOINTS, random);
        for (int i = 0; i < 12; i++) {
            check(arena.contains(i, arena.spawn((i + 1) % 12)), "Shared start");
            check(
                    arena.onPad(i, 0, blocks.block(-5, floor, 9))
                            && !arena.onPad(i, 1, blocks.block(-5, floor, 9)),
                    "Same pads, ordered progress");
        }
        arena.prepare(BRIDGE, random);
        for (int i = 0; i < 12; i++) {
            var spawn = arena.spawn(i);
            var gap = blocks.block(spawn.getBlockX(), floor + 1, spawn.getBlockZ() - 2);
            check(
                    arena.canPlace(i, gap, Material.OAK_PLANKS)
                            && !arena.canPlace(i, gap, Material.STONE)
                            && !arena.canPlace((i + 1) % 12, gap, Material.OAK_PLANKS),
                    "Only own bridge");
            gap.setType(Material.OAK_PLANKS, false);
        }
        var placed = arena.spawn(0);
        arena.prepare(SKY, random);
        check(
                blocks.block(placed.getBlockX(), floor + 1, placed.getBlockZ() - 2).getType()
                        == Material.AIR,
                "Reset player blocks");
        arena.prepare(SLALOM, random);
        check(
                arena.onPad(1, 1, blocks.block(-7, floor, 6))
                        && arena.onPad(1, 3, blocks.block(-7, floor, 6)),
                "Return via yellow");
    }

    private static void prompts() {
        for (var locale : List.of(Locale.US, Locale.forLanguageTag("ru-RU")))
            for (var task : Task.values()) {
                String name = I18n.plain(WaitForItSession.taskText(task, "name"), locale);
                String hint = I18n.plain(WaitForItSession.taskText(task, "hint"), locale);
                check(
                        !name.isBlank()
                                && name.length() <= 16
                                && !hint.isBlank()
                                && hint.length() <= 30,
                        task + " " + name + " " + hint);
                check(
                        !I18n.plain(WaitForItSession.scoring(task), locale).contains("party."),
                        "Reward text");
                for (int step = 0; step <= task.needed; step++) {
                    String line = I18n.plain(WaitForItSession.objective(task, step), locale);
                    check(!line.isBlank() && !line.contains("party.wait_for_it"), line);
                }
            }
    }

    private static void craftingDragStaysInTheGrid() {
        check(
                WaitForItSession.craftingSlotsOnly(Set.of(1, 2, 3, 9), 10),
                "A normal right drag across matrix slots is allowed");
        check(
                !WaitForItSession.craftingSlotsOnly(Set.of(0, 1), 10)
                        && !WaitForItSession.craftingSlotsOnly(Set.of(9, 10), 10)
                        && !WaitForItSession.craftingSlotsOnly(Set.of(), 10),
                "Dragging across the output or player inventory is rejected");
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
