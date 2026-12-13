package me.petr1furious.potatominigames.games.duo;

import java.util.Random;

/** A mechanic sees a sequence of row letters. Only the dispatcher gets the lookup table. */
final class MechanicRound {
    static final int PANELS = 6, SECONDS = 240, KEYS = 6;

    enum Action {
        IGNORED,
        RADIO,
        SIGNAL,
        CORRECT,
        RESET,
        SWAP,
        WIN
    }

    private final Random random;
    private final int first;
    private int solved, misses, step, signal;
    private long lockedUntil;
    private boolean shared;
    private int[][] rows;
    private int[] code;

    MechanicRound(Random random) {
        this.random = random;
        first = random.nextInt(2);
        generate();
    }

    int solved() {
        return solved;
    }

    int misses() {
        return misses;
    }

    int step() {
        return step;
    }

    int mechanic() {
        return (first + solved) % 2;
    }

    int length() {
        return code.length;
    }

    int column() {
        return reversed() ? length() - 1 - step : step;
    }

    boolean reversed() {
        return solved >= 4;
    }

    int digit(int row, int column) {
        return rows[row][column];
    }

    int letter(int index) {
        return code[index];
    }

    boolean shared() {
        return shared;
    }

    int signal() {
        return signal;
    }

    boolean locked(long tick) {
        return tick < lockedUntil;
    }

    boolean won() {
        return solved == PANELS;
    }

    private void generate() {
        int size = 3 + solved / 2;
        code = new int[size];
        rows = new int[3][size];
        shared = false;
        int previous = 0;
        for (int i = 0; i < size; i++) {
            int col = reversed() ? size - 1 - i : i;
            code[i] =
                    i == 0
                            ? random.nextInt(3)
                            : solved < 2 ? code[0] : (code[i - 1] + 1 + random.nextInt(2)) % 3;
            // Unique digits per column, with no double taps in the solution.
            int[] pool = {1, 2, 3, 4, 5, 6};
            for (int r = 0; r < 3; r++) {
                int j = r + random.nextInt(KEYS - r);
                int key = pool[j];
                pool[j] = pool[r];
                rows[r][col] = key;
            }
            if (rows[code[i]][col] == previous) rows[code[i]][col] = pool[3];
            previous = rows[code[i]][col];
        }
    }

    /** Zero is the radio. A dispatcher's signal is advice, never automatic progress. */
    Action press(int side, int key, long tick) {
        if (won() || locked(tick) || side < 0 || side > 1 || key < 0 || key > KEYS)
            return Action.IGNORED;
        if (side != mechanic()) {
            if (key == 0) return Action.IGNORED;
            signal = key;
            return Action.SIGNAL;
        }
        if (key == 0) {
            shared = true;
            return Action.RADIO;
        }
        signal = 0;
        if (key != rows[code[step]][column()]) {
            step = 0;
            misses++;
            lockedUntil = tick + 40;
            return Action.RESET;
        }
        if (++step < length()) return Action.CORRECT;
        step = 0;
        if (++solved == PANELS) return Action.WIN;
        generate();
        lockedUntil = tick + 20;
        return Action.SWAP;
    }
}
