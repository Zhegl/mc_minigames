package me.petr1furious.potatominigames.games.duo;

import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Continuous world coordinates. Four floor blocks meet at the origin. */
final class HotlineRound {
    private static final int DUEL_EDGE = 12;
    private static final int CELL_SIZE = 2;
    private static final double START_SPEED = 3.75;
    private static final double MAX_SPEED = 8;
    static final int TARGET = 3;
    static final int DASHES = 2;
    static final int RECHARGE_SECONDS = 12;
    private static final double RADIUS = .25;
    private static final double TRAIL_HIT = RADIUS + 1.0 / 16;
    private final double limit;

    record Point(double x, double z) {
        double distance(Point p) {
            return Math.hypot(p.x - x, p.z - z);
        }

        double distanceSqTo(Point a, Point b) {
            return Line2D.ptSegDistSq(a.x, a.z, b.x, b.z, x, z);
        }
    }

    enum Result {
        RUNNING,
        WIN,
        DRAW
    }

    private static final class Rider {
        final List<Point> path = new ArrayList<>();
        double yaw;
        int fuel = DASHES, boostTicks, rechargeTicks;
        boolean out;

        Rider(Point spawn) {
            path.add(spawn);
            yaw = Math.atan2(spawn.x, -spawn.z);
        }

        Point head() {
            return path.getLast();
        }

        void tickCharge() {
            if (rechargeTicks == 0) return;
            rechargeTicks--;
            if (rechargeTicks == 0) {
                fuel++;
                if (fuel < DASHES) rechargeTicks = RECHARGE_SECONDS * 20;
            }
        }

        Point next(double speed) {
            if (boostTicks > 0) {
                speed *= 2;
                boostTicks--;
            }
            return new Point(head().x - Math.sin(yaw) * speed, head().z + Math.cos(yaw) * speed);
        }

        boolean hitsTrail(Point from, Point to, boolean own) {
            // The pane immediately behind the seat touches it by design. Exempt only the
            // last half block of its own path, measured along the line even around a bend.
            double skip = own ? .5 : 0;
            for (int i = path.size() - 1; i > 0; i--) {
                Point a = path.get(i - 1), b = path.get(i);
                if (skip > 0) {
                    double length = a.distance(b);
                    if (length <= skip) {
                        skip -= length;
                        continue;
                    }
                    double t = skip / length;
                    b = new Point(b.x + (a.x - b.x) * t, b.z + (a.z - b.z) * t);
                    skip = 0;
                }
                if (touches(from, to, a, b)) return true;
            }
            return false;
        }
    }

    record Block(int x, int z) {}

    private final List<Block> obstacles = new ArrayList<>();
    private final List<Rectangle2D.Double> gates = new ArrayList<>();
    private final Rider[] riders;
    private final int[] sides;
    private int winner = -1;
    private Result result = Result.RUNNING;
    private long ticks;

    private static int layoutRadius(int count) {
        return Math.max(DUEL_EDGE, Math.max(count, (int) Math.ceil(6 * Math.sqrt(count))));
    }

    // The layout is symmetric around its central cell. Each cell covers 2x2 floor blocks.
    static int halfSize(int count) {
        return layoutRadius(count) * CELL_SIZE + CELL_SIZE / 2;
    }

    HotlineRound(Random random, int[] sides) {
        this.sides = sides.clone();
        int count = sides.length;
        int edge = layoutRadius(count);
        int spawnRadius = (edge - 3) * CELL_SIZE;
        limit = halfSize(count) - RADIUS;
        riders = new Rider[count];
        if (count == 2) {
            riders[0] = new Rider(new Point(0, spawnRadius));
            riders[1] = new Rider(new Point(0, -spawnRadius));
            for (int z : new int[] {-7, 0, 7}) {
                int x = random.nextInt(4, 10), gateZ = z + random.nextInt(-1, 2);
                boolean horizontal = random.nextBoolean();
                int width = horizontal ? 3 : 1, depth = horizontal ? 1 : 3;
                addGate(x, gateZ, width, depth);
                addGate(1 - x - width, 1 - gateZ - depth, width, depth);
            }
            return;
        }
        // Equally spaced starts at a common distance from the centre. Adjacent slots
        // belong to teammates, even when the session supplies an interleaved roster.
        int slot = 0;
        for (int side : java.util.Arrays.stream(sides).distinct().toArray()) {
            for (int i = 0; i < count; i++) {
                if (sides[i] != side) continue;
                double angle = 2 * Math.PI * slot++ / count;
                riders[i] =
                        new Rider(
                                new Point(
                                        spawnRadius * Math.sin(angle),
                                        spawnRadius * Math.cos(angle)));
            }
        }
        // Keep a clear corridor to the centre for each rider, on every randomized map.
        for (int attempt = 0; attempt < count * 20 && gates.size() < count * 2; attempt++) {
            int x = random.nextInt(1, edge - 2), z = random.nextInt(-edge + 2, edge - 2);
            boolean horizontal = random.nextBoolean();
            int dx = horizontal ? 2 : 0, dz = horizontal ? 0 : 2;
            int oppositeX = -x - dx, oppositeZ = -z - dz;
            if (!clear(x, z, dx, dz) || !clear(oppositeX, oppositeZ, dx, dz)) continue;
            addGate(x, z, dx + 1, dz + 1);
            addGate(oppositeX, oppositeZ, dx + 1, dz + 1);
        }
    }

    private boolean clear(int x, int z, int dx, int dz) {
        var buffer =
                new Rectangle2D.Double(
                        (x - 1.5) * CELL_SIZE,
                        (z - 1.5) * CELL_SIZE,
                        (dx + 3) * CELL_SIZE,
                        (dz + 3) * CELL_SIZE);
        for (var gate : gates) if (buffer.intersects(gate)) return false;
        for (var rider : riders)
            if (buffer.intersectsLine(0, 0, rider.head().x, rider.head().z)) return false;
        return true;
    }

    private void addGate(int cellX, int cellZ, int cellsWide, int cellsDeep) {
        int x = cellX * CELL_SIZE - CELL_SIZE / 2, z = cellZ * CELL_SIZE - CELL_SIZE / 2;
        int width = cellsWide * CELL_SIZE, depth = cellsDeep * CELL_SIZE;
        for (int i = x; i < x + width; i++)
            for (int j = z; j < z + depth; j++) obstacles.add(new Block(i, j));
        // Expand once for swept collisions.
        gates.add(
                new Rectangle2D.Double(
                        x - RADIUS, z - RADIUS, width + 2 * RADIUS, depth + 2 * RADIUS));
    }

    List<Block> obstacles() {
        return List.copyOf(obstacles);
    }

    Point head(int rider) {
        return riders[rider].head();
    }

    float yaw(int rider) {
        return (float) Math.toDegrees(riders[rider].yaw);
    }

    int winner() {
        return winner;
    }

    boolean out(int rider) {
        return riders[rider].out;
    }

    int fuel(int rider) {
        return riders[rider].fuel;
    }

    static int pace(long ticks) {
        return ticks < 200 ? 1 : ticks < 400 ? 2 : 3;
    }

    static double speed(long ticks) {
        double step = (MAX_SPEED - START_SPEED) / 2;
        return (START_SPEED + (pace(ticks) - 1) * step) / 20;
    }

    void aim(int index, float yaw) {
        Rider rider = riders[index];
        if (result == Result.RUNNING && !rider.out) rider.yaw = Math.toRadians(yaw % 360);
    }

    int rechargeSeconds(int index) {
        return (riders[index].rechargeTicks + 19) / 20;
    }

    boolean dash(int index) {
        Rider rider = riders[index];
        if (result != Result.RUNNING || rider.out || rider.boostTicks > 0 || rider.fuel == 0)
            return false;
        if (rider.fuel == DASHES) rider.rechargeTicks = RECHARGE_SECONDS * 20;
        rider.boostTicks = 10 - 2 * pace(ticks);
        rider.fuel--;
        return true;
    }

    private boolean blocked(Point from, Point to) {
        if (Math.abs(to.x) >= limit || Math.abs(to.z) >= limit) return true;
        for (var gate : gates) {
            if (gate.intersectsLine(from.x, from.z, to.x, to.z)) return true;
        }
        return false;
    }

    private static boolean touches(Point a, Point b, Point c, Point d) {
        double r = TRAIL_HIT;
        if (Math.max(a.x, b.x) + r < Math.min(c.x, d.x)
                || Math.max(c.x, d.x) + r < Math.min(a.x, b.x)
                || Math.max(a.z, b.z) + r < Math.min(c.z, d.z)
                || Math.max(c.z, d.z) + r < Math.min(a.z, b.z)) return false;
        return Line2D.linesIntersect(a.x, a.z, b.x, b.z, c.x, c.z, d.x, d.z)
                || a.distanceSqTo(c, d) <= r * r
                || b.distanceSqTo(c, d) <= r * r
                || c.distanceSqTo(a, b) <= r * r
                || d.distanceSqTo(a, b) <= r * r;
    }

    // Minimise the distance between the two heads at the same instant within the tick.
    private static boolean meet(Point a, Point b, Point c, Point d) {
        return Line2D.ptSegDistSq(a.x - c.x, a.z - c.z, b.x - d.x, b.z - d.z, 0, 0)
                <= 4 * RADIUS * RADIUS;
    }

    Result step() {
        if (result != Result.RUNNING) return result;
        double speed = speed(ticks++);
        Point[] next = new Point[riders.length];
        for (int i = 0; i < riders.length; i++) if (!riders[i].out) next[i] = riders[i].next(speed);

        // Resolve every sweep against the same snapshot before extending any line.
        for (int i = 0; i < riders.length; i++) {
            if (next[i] == null) continue;
            Rider rider = riders[i];
            Point from = rider.head();
            if (blocked(from, next[i])) rider.out = true;
            for (Rider other : riders)
                if (other.hitsTrail(from, next[i], other == rider)) {
                    rider.out = true;
                    break;
                }
            for (int j = i + 1; j < riders.length; j++)
                if (next[j] != null && meet(from, next[i], riders[j].head(), next[j]))
                    rider.out = riders[j].out = true;
        }
        int survivor = -1;
        boolean contested = false;
        for (int i = 0; i < riders.length; i++) {
            if (riders[i].out) continue;
            riders[i].tickCharge();
            riders[i].path.add(next[i]);
            if (survivor >= 0 && survivor != sides[i]) contested = true;
            survivor = sides[i];
        }
        if (!contested) {
            winner = survivor;
            result = winner < 0 ? Result.DRAW : Result.WIN;
        }
        return result;
    }
}
