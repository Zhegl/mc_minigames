package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.CutBoard.*;

import java.util.Random;

public final class CutCheck {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        int red = start(1), blue = start(0);
        var board = new CutBoard(new Random(12), false);
        board.move(cell(9, 17), red);
        board.move(cell(9, 20), red);
        board.move(cell(5, 20), red);
        check(board.score(0) == 25, "An open trail does not score");
        check(
                board.move(cell(5, 19), red).closures().get(0),
                "Returning to your own tile banks the trail");
        check(
                board.score(0) == 39 && board.owns(0, cell(8, 18)) && board.length(0) == 0,
                "Capture the inner pocket and path only");

        board = new CutBoard(new Random(42), false);
        board.move(cell(17, 17), red);
        check(
                board.move(blue, red).closures().get(0) && board.score(0) == 25 + 11 + BONUS,
                "Backtracking is safe and banked gold scores");
        board.move(blue, cell(17, 17));
        board.move(blue, red);
        check(
                board.score(0) == 35 && board.score(1) == 25 + 11 + BONUS,
                "Stealing gold transfers the bonus");

        board = new CutBoard(new Random(51), false);
        board.move(cell(8, 17), cell(26, 17));
        board.move(cell(8, 15), cell(26, 19));
        board.move(cell(26, 15), cell(8, 19));
        var cuts = board.move(cell(26, 17), cell(8, 17));
        check(
                cuts.cuts().get(0)
                        && cuts.cuts().get(1)
                        && board.head(0) == blue
                        && board.head(1) == red
                        && board.length(0) + board.length(1) == 0,
                "Same-tick cuts reset both runners");

        board.move(cell(14, 17), red);
        var hit = board.move(cell(14, 17), cell(14, 17));
        check(
                hit.cuts().get(0)
                        && !hit.cuts().get(1)
                        && board.score(0) == 25
                        && board.length(1) > 0,
                "Crossing the exposed head resets only its owner");
        board.move(blue, red);

        teams();
        for (int seed = 0; seed < 24; seed++) {
            var random = new Random(seed);
            boolean four = seed % 2 == 1;
            board = new CutBoard(random, four);
            int sites = 0;
            for (int tile = 0; tile < AREA; tile++) {
                if (board.gold(tile)) sites++;
                check(board.gold(tile) == board.gold(AREA - 1 - tile), "Fair mirrored objectives");
            }
            check(sites == 7, "Seven gold sites");
            for (int i = 0; i < 100; i++) {
                int[] positions = random.ints(four ? 4 : 2, 0, AREA).toArray();
                board.move(positions);
                for (int runner = 0; runner < positions.length; runner++) {
                    check(board.owns(runner % 2, board.spawn(runner)), "Protected personal spawn");
                    check(
                            board.head(runner) == positions[runner]
                                    || board.head(runner) == board.spawn(runner),
                            "Only a cut may change destination");
                }
                check(board.owns(0, blue) && board.owns(1, red), "Protected respawns");
                check(
                        board.score(0) + board.score(1) <= AREA + sites * BONUS,
                        "No double-counting");
                for (int tile = 0; tile < AREA; tile++) {
                    check(!board.owns(0, tile) || !board.owns(1, tile), "Unique land owner");
                    boolean blueTrail = board.trail(0, tile) || four && board.trail(2, tile);
                    boolean redTrail = board.trail(1, tile) || four && board.trail(3, tile);
                    check(!blueTrail || !redTrail, "No overlapping enemy trails");
                }
            }
        }
    }

    private static void teams() {
        var board = new CutBoard(new Random(42), true);
        int a = board.spawn(0), b = board.spawn(1), c = board.spawn(2), d = board.spawn(3);
        check(
                a != c && b != d && a + b == AREA - 1 && c + d == AREA - 1,
                "Distinct mirrored teammate starts");
        board.move(cell(12, 16), b, cell(12, 18), d);
        var hit = board.move(cell(12, 16), b, cell(12, 18), cell(12, 16));
        check(
                hit.cuts().cardinality() == 1 && hit.cuts().get(0) && hit.cutters().get(3),
                "Second red player cuts only the first blue runner");
        check(
                board.head(0) == a && board.length(0) == 0 && board.length(2) == 6,
                "Ally retains open trail after a cut");
        board.move(a, b, c, d);
        check(
                board.score(0) == 31 && board.owns(0, cell(12, 18)),
                "Teammate banks land for the shared score");
        board.move(cell(9, 16), b, c, d);
        var closed = board.move(cell(9, 18), b, c, d);
        check(
                closed.closures().get(0) && board.owns(0, cell(8, 17)),
                "Can close on territory secured by a teammate");

        board = new CutBoard(new Random(77), true);
        board.move(cell(11, 16), b, cell(11, 18), d);
        var overlap = board.move(cell(11, 17), b, cell(11, 17), d);
        check(
                overlap.cuts().isEmpty()
                        && board.trail(0, cell(11, 17))
                        && board.trail(2, cell(11, 17)),
                "Crossing ally trails is safe");
        var joint = board.move(cell(6, 17), b, cell(6, 17), d);
        check(
                joint.closures().cardinality() == 2 && board.score(0) == 40,
                "Shared tiles counted once on simultaneous closures");
        board = new CutBoard(new Random(77), true);
        board.move(cell(11, 16), start(1), cell(11, 18), d);
        int crossing = cell(11, 17);
        board.move(crossing, start(1), crossing, d);
        var doubleCut = board.move(crossing, crossing, crossing, d);
        check(
                doubleCut.cuts().cardinality() == 2
                        && doubleCut.cutters().get(1)
                        && board.head(0) == a
                        && board.head(2) == c,
                "An enemy crossing two overlapping allied trails cuts both at once");
    }
}
