package me.petr1furious.potatominigames.games.duo;

import java.util.Random;

/** Each step resolves both proposed destinations before either trail changes. */
final class HotlineRound {
    static final int EDGE = 12;
    static final int TARGET = 3;
    static final int DASHES = 2;

    enum Direction {
        UP(0, -1),
        RIGHT(1, 0),
        DOWN(0, 1),
        LEFT(-1, 0);
        final int dx, dz;

        Direction(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        Direction opposite() {
            return values()[(ordinal() + 2) % 4];
        }
    }

    record Cell(int x, int z) {
        Cell advance(Direction d) {
            return new Cell(x + d.dx, z + d.dz);
        }

        Cell mirror() {
            return new Cell(-x, -z);
        }
    }

    enum Result {
        RUNNING,
        CYAN,
        ORANGE,
        DRAW
    }

    private final boolean[][] occupied = new boolean[EDGE * 2 + 1][EDGE * 2 + 1];
    private final Cell[] heads = {new Cell(0, 9), new Cell(0, -9)};
    private final Direction[] direction = {Direction.UP, Direction.DOWN};
    private final Direction[] queued = direction.clone();
    private final int[] fuel = {DASHES, DASHES};
    private final boolean[] dash = new boolean[2];
    private Result result = Result.RUNNING;

    HotlineRound(Random random) {
        for (Cell start : heads) mark(start);
        // Each quadrant has a separate gate, with clear lanes along the centre axes.
        for (int z : new int[] {-7, 0, 7}) {
            Cell gate = new Cell(random.nextInt(4, 10), z + random.nextInt(-1, 2));
            Direction axis = random.nextBoolean() ? Direction.RIGHT : Direction.DOWN;
            for (int i = 0; i < 3; i++) {
                mark(gate);
                mark(gate.mirror());
                gate = gate.advance(axis);
            }
        }
    }

    Cell head(int side) {
        return heads[side];
    }

    int fuel(int side) {
        return fuel[side];
    }

    boolean blocked(Cell cell) {
        return Math.abs(cell.x) > EDGE
                || Math.abs(cell.z) > EDGE
                || occupied[cell.x + EDGE][cell.z + EDGE];
    }

    private void mark(Cell cell) {
        occupied[cell.x + EDGE][cell.z + EDGE] = true;
    }

    static int stepTicks(long ticks) {
        return ticks < 200 ? 8 : ticks < 400 ? 6 : 4;
    }

    void input(int side, Direction key, boolean boost) {
        if (result != Result.RUNNING) return;
        if (key != null) {
            Direction next = side == 0 ? key : key.opposite();
            if (next != direction[side].opposite()) queued[side] = next;
        }
        if (boost && fuel[side] > 0) dash[side] = true;
    }

    Result step() {
        if (result != Result.RUNNING) return result;
        System.arraycopy(queued, 0, direction, 0, 2);
        move(true, true);
        if (result == Result.RUNNING && (dash[0] || dash[1])) {
            move(dash[0], dash[1]);
            for (int side = 0; side < 2; side++)
                if (dash[side]) {
                    fuel[side]--;
                    dash[side] = false;
                }
        }
        return result;
    }

    private void move(boolean a, boolean b) {
        Cell nextA = heads[0].advance(direction[0]);
        Cell nextB = heads[1].advance(direction[1]);
        boolean same = a && b && nextA.equals(nextB);
        boolean crashA = a && (same || blocked(nextA));
        boolean crashB = b && (same || blocked(nextB));
        if (a && !crashA) mark(heads[0] = nextA);
        if (b && !crashB) mark(heads[1] = nextB);
        if (crashA || crashB) result = crashA ? crashB ? Result.DRAW : Result.ORANGE : Result.CYAN;
    }
}
