package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Mirrored bases. Heights are relative to the top block of the bridge. */
enum BridgesPlatform {
    PLAZA,
    BASTION,
    RING,
    ATOLL,
    VAULT,
    LIGHTHOUSE,
    GLACIER;

    static final int GAP = Integer.MIN_VALUE;
    static final int WIDTH = 9;

    /** One rotation per game registration, advanced only by Classic matches. */
    static final class Rotation {
        private final List<BridgesPlatform> remaining = new ArrayList<>();
        private BridgesPlatform last;

        BridgesPlatform choose(Layout layout, Random random) {
            if (layout != Layout.STRAIGHT) return PLAZA;
            if (remaining.isEmpty()) {
                Collections.addAll(remaining, values());
                Collections.shuffle(remaining, random);
                if (remaining.size() > 1 && remaining.getLast() == last) {
                    int end = remaining.size() - 1;
                    Collections.swap(remaining, random.nextInt(end), end);
                }
            }
            last = remaining.removeLast();
            return last;
        }
    }

    int goalX() {
        return this == RING ? 29 : PORTAL;
    }

    int lastX() {
        return goalX() + 5;
    }

    int goalLevel() {
        return this == VAULT ? -3 : 0;
    }

    int goalZ(int sign) {
        return this == LIGHTHOUSE ? 4 * sign : 0;
    }

    int rim(int x, int z) {
        return Math.max(Math.abs(Math.abs(x) - goalX()), Math.abs(z - goalZ(Integer.signum(x))));
    }

    boolean inGoal(int side, int x, double y, int z) {
        int enemy = side == 0 ? 1 : -1;
        int floor = FLOOR + goalLevel();
        return Integer.signum(x) == enemy && rim(x, z) <= 1 && y >= floor && y < floor + .8;
    }

    boolean tunnel(int d, int z) {
        return this == VAULT && d > EDGE && d < PORTAL - 1 && Math.abs(z) <= 4;
    }

    boolean lintel(int d, int z) {
        return this == BASTION && d == 22 && Math.abs(z) >= 2 && Math.abs(z) <= 4;
    }

    int surface(int x, int z) {
        int d = Math.abs(x);
        int lane = Math.abs(z);
        if (d <= EDGE || d > lastX() || lane > WIDTH) return GAP;
        if (rim(x, z) <= 1) return goalLevel() - 1;
        return switch (this) {
            case PLAZA -> lane <= 6 ? 0 : GAP;
            case BASTION -> {
                if (lane > 6 || (d < 19 && lane > 2)) yield GAP;
                if (d == 22 && lane <= 1) yield 3;
                if (d >= 21 && d <= 23 && lane >= 5) yield 4;
                yield 0;
            }
            case RING -> {
                // The two arcs mirror one another about the gap between rows 23 and 24.
                if (d <= 20) yield lane <= Math.min(5, 2 * (d - EDGE)) ? 0 : GAP;
                if (d <= 26) {
                    int step = Math.min(d - 21, 26 - d);
                    int inner =
                            switch (step) {
                                case 0 -> 2;
                                case 1 -> 4;
                                default -> 5;
                            };
                    yield lane >= inner && lane <= 5 + step ? 0 : GAP;
                }
                yield lane <= Math.min(5, lastX() - d + 2) ? 0 : GAP;
            }
            case ATOLL -> {
                if (lane >= 7) yield (d <= 19 || (d >= 23 && d <= 25)) ? -1 : GAP;
                if (lane == 6 || (d < 19 && lane > 1)) yield GAP;
                if (d == 21 || d == 22) yield lane < 3 ? GAP : 0;
                yield 0;
            }
            case LIGHTHOUSE -> {
                int flank = z * Integer.signum(x);
                if (d < 19 && lane > 2) yield GAP;
                if (flank < -5 || flank > (d < 21 ? 5 : 7)) yield GAP;
                if (d >= 23 && d <= 25 && lane <= 1) yield 7;
                yield 0;
            }
            case GLACIER -> {
                if (lane > 7 || (d >= 26 && lane > 4)) yield GAP;
                if (lane >= 6) yield -2;
                if (lane >= 3 && (d < 19 || (d >= 21 && d <= 25))) yield 3 - lane;
                if (d <= 18 && lane == 2) yield GAP;
                yield 0;
            }
            case VAULT -> {
                if (lane > 7 || (d < 19 && lane > 4)) yield GAP;
                // Open lower courtyard with steps on both sides back to the spawn deck.
                yield d < 23 ? 0 : Math.max(-3, lane - 7);
            }
        };
    }
}
