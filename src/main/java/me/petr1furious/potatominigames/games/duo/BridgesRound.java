package me.petr1furious.potatominigames.games.duo;

import java.util.Random;

/** Evaluate both runners together so a race to the portals never depends on roster order. */
final class BridgesRound {
    static final int TARGET = 5;
    static final int FLOOR = 80;
    static final int EDGE = 16;
    static final int PORTAL = 24;

    enum Layout {
        STRAIT,
        FORK,
        WEAVE;

        Layout next(Random random) {
            return values()[
                    (ordinal() + 1 + random.nextInt(values().length - 1)) % values().length];
        }

        boolean deck(int x, int z) {
            int d = Math.abs(x), lane = Math.abs(z);
            if (d > EDGE || lane > 7) return false;
            return switch (this) {
                case STRAIT ->
                        lane == 0
                                || (d <= 2 && lane <= 2)
                                || (Math.abs(d - 9) <= 1 && lane <= 1)
                                || (lane >= 4 && lane <= 6 && d % 6 <= 2);
                case FORK ->
                        lane == 3
                                || (d <= 1 && lane <= 4)
                                || (d >= 14 && lane <= 3)
                                || (d == 8 && lane <= 3);
                case WEAVE ->
                        Math.abs(z - Math.clamp((d - 4), 0, 4) * Integer.signum(x)) <= 1
                                || (d <= 1 && lane <= 4)
                                || (d == 12 && lane <= 5);
            };
        }
    }

    private final int[] goals = new int[2];

    static boolean inGoal(int side, int x, double y, int z) {
        int target = side == 0 ? PORTAL : -PORTAL;
        return Math.abs(x - target) <= 1 && Math.abs(z) <= 1 && y >= FLOOR && y < FLOOR + .8;
    }

    static boolean buildable(int x, int y, int z) {
        return Math.abs(x) <= EDGE && Math.abs(z) <= 9 && y >= FLOOR - 1 && y <= FLOOR + 4;
    }

    void score(boolean red, boolean blue) {
        if (won() || red == blue) return;
        goals[red ? 0 : 1]++;
    }

    int goals(int side) {
        return goals[side];
    }

    int leader() {
        return goals[0] == goals[1] ? -1 : goals[0] > goals[1] ? 0 : 1;
    }

    boolean won() {
        return Math.max(goals[0], goals[1]) >= TARGET;
    }
}
