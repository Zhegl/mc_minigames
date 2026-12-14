package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.CutBoard.*;

import java.util.Random;

public final class CutCheck {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var board = new CutBoard(new Random(12), new int[] {0, 1});
        int red = board.spawn(1), blue = board.spawn(0);
        board.move(board.cell(9, 17), red);
        board.move(board.cell(9, 20), red);
        board.move(board.cell(5, 20), red);
        check(board.score(0) == 25, "An open trail does not score");
        check(
                board.move(board.cell(5, 19), red).closures().get(0),
                "Returning to your own tile banks the trail");
        check(
                board.score(0) == 39 && board.owns(0, board.cell(8, 18)) && board.length(0) == 0,
                "Capture the inner pocket and path only");

        board = new CutBoard(new Random(42), new int[] {0, 1});
        board.move(board.cell(17, 17), red);
        check(
                board.move(blue, red).closures().get(0) && board.score(0) == 25 + 11 + BONUS,
                "Backtracking is safe and banked gold scores");
        board.move(blue, board.cell(17, 17));
        board.move(blue, red);
        check(
                board.score(0) == 35 && board.score(1) == 25 + 11 + BONUS,
                "Stealing gold transfers the bonus");

        board = new CutBoard(new Random(51), new int[] {0, 1});
        board.move(board.cell(8, 17), board.cell(26, 17));
        board.move(board.cell(8, 15), board.cell(26, 19));
        board.move(board.cell(26, 15), board.cell(8, 19));
        var cuts = board.move(board.cell(26, 17), board.cell(8, 17));
        check(
                cuts.cuts().get(0)
                        && cuts.cuts().get(1)
                        && board.head(0) == blue
                        && board.head(1) == red
                        && board.length(0) + board.length(1) == 0,
                "Same-tick cuts reset both runners");

        board.move(board.cell(14, 17), red);
        var hit = board.move(board.cell(14, 17), board.cell(14, 17));
        check(
                hit.cuts().get(0)
                        && !hit.cuts().get(1)
                        && board.score(0) == 25
                        && board.length(1) > 0,
                "Crossing the exposed head resets only its owner");
        board.move(blue, red);

        teams();
        var race = new CutBoard(new Random(91), new int[] {2, 0, 3, 1});
        int center = race.area / 2;
        check(
                race.move(center, center, center, center).cuts().cardinality() == 4,
                "Four teams reach the central tile simultaneously");
        for (int i = 0; i < 4; i++)
            check(
                    race.head(i) == race.spawn(i) && race.length(i) == 0,
                    "Multi-team collision resets each participant");
        for (int count = 2; count <= 16; count++) {
            for (int members : new int[] {1, 2, 4, 10, 17}) {
                var sides = new int[count * members];
                for (int i = 0; i < sides.length; i++) sides[i] = i / members;
                layout(sides);
            }
        }
        layout(new int[] {2, 0, 1, 0, 2, 0, 0, 2});
        for (int seed = 0; seed < 24; seed++) {
            var random = new Random(seed);
            boolean four = seed % 2 == 1;
            board = new CutBoard(random, four ? new int[] {0, 1, 0, 1} : new int[] {0, 1});
            int sites = 0;
            for (int tile = 0; tile < board.area; tile++) {
                if (board.gold(tile)) sites++;
                check(
                        board.gold(tile) == board.gold(board.area - 1 - tile),
                        "Fair mirrored objectives");
            }
            check(sites == 7, "Seven gold sites");
            for (int i = 0; i < 100; i++) {
                int[] positions = random.ints(four ? 4 : 2, 0, board.area).toArray();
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
                        board.score(0) + board.score(1) <= board.area + sites * BONUS,
                        "No double-counting");
                for (int tile = 0; tile < board.area; tile++) {
                    check(!board.owns(0, tile) || !board.owns(1, tile), "Unique land owner");
                    boolean blueTrail = board.trail(0, tile) || four && board.trail(2, tile);
                    boolean redTrail = board.trail(1, tile) || four && board.trail(3, tile);
                    check(!blueTrail || !redTrail, "No overlapping enemy trails");
                }
            }
        }
    }

    private static void layout(int[] sides) {
        var random = new Random(220 + sides.length);
        var board = new CutBoard(random, sides);
        int count = board.scores().length;
        boolean[] seen = new boolean[board.area];
        for (int i = 0; i < sides.length; i++) {
            int tile = board.spawn(i);
            check(
                    !seen[tile] && board.owns(sides[i], tile),
                    "Distinct spawn on personal team territory");
            seen[tile] = true;
        }
        int sites = 0;
        for (int tile = 0; tile < board.area; tile++) {
            if (board.gold(tile)) sites++;
            int owners = 0;
            for (int side = 0; side < count; side++) if (board.owns(side, tile)) owners++;
            check(
                    owners <= 1 && (!board.gold(tile) || owners == 0),
                    "Disjoint bases without free gold");
        }
        check(sites == count * 3 + 1, "Three sites per team and one central prize");
        for (int score : board.scores()) check(score == board.score(0), "Equal starting points");
        if (sides.length > 32) return;
        for (int tick = 0; tick < 6; tick++) {
            int[] targets = random.ints(sides.length, 0, board.area).toArray();
            board.move(targets);
            for (int i = 0; i < sides.length; i++)
                check(board.owns(sides[i], board.spawn(i)), "Every team's core survives");
            for (int tile = 0; tile < board.area; tile++) {
                int owner = -1, trail = -1;
                for (int side = 0; side < count; side++)
                    if (board.owns(side, tile)) {
                        check(owner == -1, "No shared ownership");
                        owner = side;
                    }
                for (int i = 0; i < sides.length; i++)
                    if (board.trail(i, tile)) {
                        check(trail == -1 || trail == sides[i], "Only friendly trails overlap");
                        trail = sides[i];
                    }
            }
        }
    }

    private static void teams() {
        var board = new CutBoard(new Random(42), new int[] {0, 1, 0, 1});
        int a = board.spawn(0), b = board.spawn(1), c = board.spawn(2), d = board.spawn(3);
        check(
                a != c && b != d && a + b == board.area - 1 && c + d == board.area - 1,
                "Distinct mirrored teammate starts");
        board.move(board.cell(12, 16), b, board.cell(12, 18), d);
        var hit = board.move(board.cell(12, 16), b, board.cell(12, 18), board.cell(12, 16));
        check(
                hit.cuts().cardinality() == 1 && hit.cuts().get(0) && hit.cutters().get(3),
                "Second red player cuts only the first blue runner");
        check(
                board.head(0) == a && board.length(0) == 0 && board.length(2) == 6,
                "Ally retains open trail after a cut");
        board.move(a, b, c, d);
        check(
                board.score(0) == 31 && board.owns(0, board.cell(12, 18)),
                "Teammate banks land for the shared score");
        board.move(board.cell(9, 16), b, c, d);
        var closed = board.move(board.cell(9, 18), b, c, d);
        check(
                closed.closures().get(0) && board.owns(0, board.cell(8, 17)),
                "Can close on territory secured by a teammate");

        board = new CutBoard(new Random(77), new int[] {0, 1, 0, 1});
        board.move(board.cell(11, 16), b, board.cell(11, 18), d);
        var overlap = board.move(board.cell(11, 17), b, board.cell(11, 17), d);
        check(
                overlap.cuts().isEmpty()
                        && board.trail(0, board.cell(11, 17))
                        && board.trail(2, board.cell(11, 17)),
                "Crossing ally trails is safe");
        var joint = board.move(board.cell(6, 17), b, board.cell(6, 17), d);
        check(
                joint.closures().cardinality() == 2 && board.score(0) == 40,
                "Shared tiles counted once on simultaneous closures");
        board = new CutBoard(new Random(77), new int[] {0, 1, 0, 1});
        board.move(board.cell(11, 16), board.cell(30, 17), board.cell(11, 18), d);
        int crossing = board.cell(11, 17);
        board.move(crossing, board.cell(30, 17), crossing, d);
        var doubleCut = board.move(crossing, crossing, crossing, d);
        check(
                doubleCut.cuts().cardinality() == 2
                        && doubleCut.cutters().get(1)
                        && board.head(0) == a
                        && board.head(2) == c,
                "An enemy crossing two overlapping allied trails cuts both at once");
    }
}
