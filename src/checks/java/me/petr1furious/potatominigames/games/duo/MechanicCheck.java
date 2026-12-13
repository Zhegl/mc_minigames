package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.MechanicRound.Action.*;

import java.util.HashSet;
import java.util.Random;

public final class MechanicCheck {
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        var solutions = new HashSet<String>();
        for (int seed = 0; seed < 200; seed++) {
            MechanicRound game = new MechanicRound(new Random(seed));
            int first = game.mechanic();
            long tick = 0;
            StringBuilder sequence = new StringBuilder();
            for (int panel = 0; panel < 6; panel++) {
                int mechanic = game.mechanic(), dispatcher = 1 - mechanic;
                check(
                        mechanic == (first + panel) % 2 && game.solved() == panel,
                        "alternating stations");
                check(
                        game.length() == 3 + panel / 2 && !game.shared() && game.signal() == 0,
                        "fresh panel");
                check(game.press(dispatcher, 0, tick) == IGNORED, "private code");
                check(
                        game.press(mechanic, 0, tick) == RADIO && game.shared(),
                        "no-chat code transmission");
                int prev = 0;
                for (int i = 0; i < game.length(); i++) {
                    if (i > 0)
                        check(
                                (game.letter(i) == game.letter(i - 1)) == (panel < 2),
                                "letter difficulty");
                    int col = panel < 4 ? i : game.length() - i - 1;
                    check(
                            game.column() == col && i == game.step(),
                            "highlight follows column order");
                    var choices = new HashSet<Integer>();
                    for (int r = 0; r < 3; r++) {
                        int key = game.digit(r, col);
                        check(key >= 1 && key <= 6 && choices.add(key), "unambiguous keys");
                    }
                    int key = game.digit(game.letter(i), col);
                    check(key != prev, "no double taps");
                    prev = key;
                    sequence.append(key);
                    if (i == 1) {
                        check(game.press(mechanic, 1 + key % 6, tick) == RESET, "mistake");
                        check(
                                game.step() == 0
                                        && game.misses() == panel + 1
                                        && game.solved() == panel,
                                "only current panel resets");
                        int replay = game.digit(game.letter(0), panel < 4 ? 0 : game.length() - 1);
                        check(
                                game.press(mechanic, replay, tick + 39) == IGNORED,
                                "two second lock");
                        tick += 40;
                        check(
                                game.press(mechanic, replay, tick) == CORRECT,
                                "same puzzle can be retried");
                    }
                    check(
                            game.press(dispatcher, key, tick) == SIGNAL
                                    && game.signal() == key
                                    && game.step() == i,
                            "manual relay");
                    boolean last = i + 1 == game.length();
                    check(
                            game.press(mechanic, key, tick)
                                    == (!last ? CORRECT : panel == 5 ? WIN : SWAP),
                            "solve from public clues");
                    if (last) {
                        if (panel < 5)
                            check(game.press(dispatcher, 0, tick + 19) == IGNORED, "swap lock");
                        tick += 20;
                        break;
                    }
                    tick += 8;
                }
            }
            check(game.won() && game.press(first, 1, tick) == IGNORED, "terminal result");
            solutions.add(sequence.toString());
        }
        check(solutions.size() > 190, "replay variation");
    }
}
