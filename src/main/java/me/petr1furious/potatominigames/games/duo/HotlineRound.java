package me.petr1furious.potatominigames.games.duo;

import java.util.Random;

/** Each step resolves all proposed destinations before any trail changes. */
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

        static Direction fromYaw(float yaw) {
            // Minecraft measures yaw clockwise from south, including negative and unwrapped turns.
            return switch (Math.floorMod(Math.round((yaw % 360) / 90f), 4)) {
                case 0 -> DOWN;
                case 1 -> LEFT;
                case 2 -> UP;
                default -> RIGHT;
            };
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
    private final Cell[] heads;
    private final Direction[] direction, queued;
    private final int[] fuel;
    private final boolean[] dash, lookingDown, out;
    private Result result = Result.RUNNING;

    HotlineRound(Random random) {
        this(random, false);
    }

    HotlineRound(Random random, boolean four) {
        heads =
                four
                        ? new Cell[] {
                            new Cell(-2, 9), new Cell(2, -9), new Cell(2, 9), new Cell(-2, -9)
                        }
                        : new Cell[] {new Cell(0, 9), new Cell(0, -9)};
        int count = heads.length;
        direction = new Direction[count];
        fuel = new int[count];
        dash = new boolean[count];
        lookingDown = new boolean[count];
        out = new boolean[count];
        for (int i = 0; i < count; i++) {
            direction[i] = i % 2 == 0 ? Direction.UP : Direction.DOWN;
            fuel[i] = DASHES;
            mark(heads[i]);
        }
        queued = direction.clone();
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

    Cell head(int rider) {
        return heads[rider];
    }

    boolean out(int rider) {
        return out[rider];
    }

    int fuel(int rider) {
        return fuel[rider];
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

    /** A nod queues at most one dash, even if several camera updates arrive between steps. */
    boolean aim(int rider, float yaw, float pitch) {
        if (result != Result.RUNNING || out[rider]) return false;
        if (pitch <= 40) lookingDown[rider] = false;
        boolean nod = pitch >= 65 && !lookingDown[rider];
        if (nod) lookingDown[rider] = true;
        boolean accepted = nod && !dash[rider] && fuel[rider] > 0;
        input(rider, Direction.fromYaw(yaw), accepted);
        return accepted;
    }

    void input(int rider, Direction heading, boolean boost) {
        if (result != Result.RUNNING || out[rider]) return;
        if (heading != null) {
            // A glance behind cancels a pending turn without reversing the moving line.
            queued[rider] = heading == direction[rider].opposite() ? direction[rider] : heading;
        }
        if (boost && fuel[rider] > 0) dash[rider] = true;
    }

    Result step() {
        if (result != Result.RUNNING) return result;
        System.arraycopy(queued, 0, direction, 0, heads.length);
        move(false);
        if (result == Result.RUNNING) move(true);
        return result;
    }

    private void move(boolean boost) {
        Cell[] next = new Cell[heads.length];
        for (int i = 0; i < heads.length; i++) {
            if (out[i] || (boost && !dash[i])) continue;
            if (boost) {
                fuel[i]--;
                dash[i] = false;
            }
            next[i] = heads[i].advance(direction[i]);
        }
        // Even a three-way collision eliminates everyone involved, regardless of iteration order.
        for (int i = 0; i < next.length; i++) {
            if (next[i] == null) continue;
            if (blocked(next[i])) out[i] = true;
            for (int j = i + 1; j < next.length; j++)
                if (next[i].equals(next[j])) out[i] = out[j] = true;
        }
        boolean cyan = false, orange = false;
        for (int i = 0; i < next.length; i++) {
            if (out[i]) continue;
            if (next[i] != null) mark(heads[i] = next[i]);
            if (i % 2 == 0) cyan = true;
            else orange = true;
        }
        if (!cyan || !orange) result = cyan ? Result.CYAN : orange ? Result.ORANGE : Result.DRAW;
    }
}
