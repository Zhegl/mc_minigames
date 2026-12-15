package me.petr1furious.potatominigames.games.duo;

import java.util.List;
import java.util.Random;

/** Evaluate both runners together so a race to the portals never depends on roster order. */
final class BridgesRound {
    static final int TARGET = 5;
    static final int FLOOR = 80;
    static final int EDGE = 16;
    static final int STRAIGHT_HEIGHT = 10;
    static final int PORTAL = 24;

    enum Layout {
        STRAIT,
        FORK,
        WEAVE,
        CALDERA,
        VIADUCT,
        MOSAIC,
        DOCKS,
        STRAIGHT;

        private static final List<Layout> ROTATION =
                List.of(STRAIT, FORK, WEAVE, CALDERA, VIADUCT, MOSAIC, DOCKS);

        static Layout initial(String variant, Random random) {
            if ("straight".equals(variant)) return STRAIGHT;
            return ROTATION.get(random.nextInt(ROTATION.size()));
        }

        Layout next(Random random) {
            if (this == STRAIGHT) return this;
            int size = ROTATION.size();
            return ROTATION.get((ROTATION.indexOf(this) + 1 + random.nextInt(size - 1)) % size);
        }

        boolean deck(int x, int z) {
            int d = Math.abs(x), lane = Math.abs(z);
            if (d > EDGE || lane > 7) return false;
            return switch (this) {
                case STRAIGHT -> lane == 0;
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
                case CALDERA ->
                        (d >= 8 && lane <= 1)
                                || (d <= 8
                                        && d + lane <= 11
                                        && (d >= 6 || lane >= 5 || d + lane >= 8));
                case VIADUCT -> lane <= 1 || lane == 5 || (lane <= 5 && (d <= 1 || d >= 13));
                case MOSAIC -> {
                    // Nine islands between two broad landings. A direct sprint needs wool.
                    int offset = Math.min(d % 8, 8 - d % 8);
                    int crossing = Integer.signum(x) * (d < 8 ? -5 : 5);
                    yield (offset <= 2 && (lane <= 1 || Math.abs(lane - 5) <= 1))
                            || (offset == 0 && lane <= 5)
                            || z == crossing;
                }
                case DOCKS -> lane <= 3 || (d <= 12 && lane == 6) || (d % 6 == 0 && lane <= 6);
            };
        }

        int minBuildY() {
            return this == STRAIGHT ? FLOOR + 1 - STRAIGHT_HEIGHT : FLOOR - 1;
        }

        int fallLimit() {
            return minBuildY() - 4;
        }

        boolean buildable(int x, int y, int z) {
            return Math.abs(x) <= EDGE && Math.abs(z) <= 9 && y >= minBuildY() && y <= FLOOR + 4;
        }

        // Heights are relative to the base floor. The viaduct has a walkable underpass.
        boolean solid(int x, int y, int z) {
            if (this == STRAIGHT) return y > -STRAIGHT_HEIGHT && y <= 0 && deck(x, z);
            if (y < 0 || y > 3 || !deck(x, z)) return false;
            int d = Math.abs(x), lane = Math.abs(z);
            if (this == VIADUCT && lane <= 1) {
                int height = Math.clamp(12 - d, 0, 3);
                return y == height || (y == 0 && d <= 1);
            }
            if (this == DOCKS && y > 0) {
                int side = z * Integer.signum(x);
                return y <= 2
                        && ((d >= 3 && d <= 4 && side >= 0 && side <= 2)
                                || (d >= 9 && d <= 10 && side <= 0 && side >= -2));
            }
            return y == 0;
        }
    }

    private final int[] goals = new int[2];

    static boolean inGoal(int side, int x, double y, int z) {
        int target = side == 0 ? PORTAL : -PORTAL;
        return Math.abs(x - target) <= 1 && Math.abs(z) <= 1 && y >= FLOOR && y < FLOOR + .8;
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
