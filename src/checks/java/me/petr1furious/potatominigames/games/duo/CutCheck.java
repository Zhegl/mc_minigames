package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.CutBoard.*;

import java.util.Random;

public final class CutCheck {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        int red = start(1), blue = start(0);
        var board = new CutBoard(new Random(12));
        board.move(cell(9, 17), red);
        board.move(cell(9, 20), red);
        board.move(cell(5, 20), red);
        check(board.score(0) == 25, "An open trail does not score");
        check(
                board.move(cell(5, 19), red).blueClosed(),
                "Returning to your own tile banks the trail");
        check(
                board.score(0) == 39 && board.owns(0, cell(8, 18)) && board.length(0) == 0,
                "Capture the inner pocket and path only");

        board = new CutBoard(new Random(42));
        board.move(cell(17, 17), red);
        check(
                board.move(blue, red).blueClosed() && board.score(0) == 25 + 11 + BONUS,
                "Backtracking is safe and banked gold scores");
        board.move(blue, cell(17, 17));
        board.move(blue, red);
        check(
                board.score(0) == 35 && board.score(1) == 25 + 11 + BONUS,
                "Stealing gold transfers the bonus");

        board = new CutBoard(new Random(51));
        board.move(cell(8, 17), cell(26, 17));
        board.move(cell(8, 15), cell(26, 19));
        board.move(cell(26, 15), cell(8, 19));
        var cuts = board.move(cell(26, 17), cell(8, 17));
        check(
                cuts.blueCut()
                        && cuts.redCut()
                        && board.head(0) == blue
                        && board.head(1) == red
                        && board.length(0) + board.length(1) == 0,
                "Same-tick cuts reset both runners");

        board.move(cell(14, 17), red);
        var hit = board.move(cell(14, 17), cell(14, 17));
        check(
                hit.blueCut() && !hit.redCut() && board.score(0) == 25 && board.length(1) > 0,
                "Crossing the exposed head resets only its owner");
        board.move(blue, red);

        for (int seed = 0; seed < 24; seed++) {
            var random = new Random(seed);
            board = new CutBoard(random);
            int sites = 0;
            for (int tile = 0; tile < AREA; tile++) {
                if (board.gold(tile)) sites++;
                check(board.gold(tile) == board.gold(AREA - 1 - tile), "Fair mirrored objectives");
            }
            check(sites == 7, "Seven gold sites");
            for (int i = 0; i < 100; i++) {
                board.move(random.nextInt(AREA), random.nextInt(AREA));
                check(board.owns(0, blue) && board.owns(1, red), "Protected respawns");
                check(
                        board.score(0) + board.score(1) <= AREA + sites * BONUS,
                        "No double-counting");
                for (int tile = 0; tile < AREA; tile++) {
                    check(!board.owns(0, tile) || !board.owns(1, tile), "Unique land owner");
                    check(!board.trail(0, tile) || !board.trail(1, tile), "No overlapping trails");
                }
            }
        }
    }
}
