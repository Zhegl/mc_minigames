package me.petr1furious.potatominigames.games.duo;

import java.util.BitSet;
import java.util.Random;

/** Resolve both runners together so simultaneous cuts do not depend on join order. */
final class CutBoard {
    static final int SIZE = 35;
    static final int AREA = SIZE * SIZE;
    static final int BONUS = 15;
    private final BitSet[] land = {new BitSet(), new BitSet()};
    private final BitSet[] trail = {new BitSet(), new BitSet()};
    private final BitSet[] home = {new BitSet(), new BitSet()};
    private final BitSet gold = new BitSet();
    private final int[] head = {start(0), start(1)};
    private final BitSet dirty = new BitSet();
    private final int[] queue = new int[AREA];

    CutBoard(Random random) {
        for (int side = 0; side < 2; side++) {
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) {
                    int tile = start(side) + x + SIZE * z;
                    land[side].set(tile);
                    if (Math.abs(x) <= 1 && Math.abs(z) <= 1) home[side].set(tile);
                }
        }
        gold.set(AREA / 2);
        // Mirror each site through the centre. Change the best opening routes every game.
        for (int band = 0; band < 3; band++) {
            int tile = cell(4 + random.nextInt(12), 2 + band * 4 + random.nextInt(4));
            gold.set(tile);
            gold.set(AREA - 1 - tile);
        }
        dirty.set(0, AREA);
    }

    static int start(int side) {
        return cell(side == 0 ? 4 : SIZE - 5, SIZE / 2);
    }

    static int cell(int x, int z) {
        return z * SIZE + x;
    }

    boolean gold(int tile) {
        return gold.get(tile);
    }

    boolean owns(int side, int tile) {
        return land[side].get(tile);
    }

    boolean trail(int side, int tile) {
        return trail[side].get(tile);
    }

    int length(int side) {
        return trail[side].cardinality();
    }

    int head(int side) {
        return head[side];
    }

    int score(int side) {
        int total = land[side].cardinality();
        for (int tile = gold.nextSetBit(0); tile >= 0; tile = gold.nextSetBit(tile + 1))
            if (owns(side, tile)) total += BONUS;
        return total;
    }

    void paint(java.util.function.IntConsumer update) {
        dirty.stream().forEach(update);
        dirty.clear();
    }

    record Turn(boolean blueCut, boolean redCut, boolean blueClosed, boolean redClosed) {
        boolean cut(int side) {
            return side == 0 ? blueCut : redCut;
        }

        boolean closed(int side) {
            return side == 0 ? blueClosed : redClosed;
        }
    }

    Turn move(int blue, int red) {
        boolean[] cut = new boolean[2];
        boolean[] closed = new boolean[2];
        while (head[0] != blue || head[1] != red) {
            int a = next(head[0], blue);
            int b = next(head[1], red);
            boolean hitBlue = trail(0, b);
            boolean hitRed = trail(1, a);
            // When both arrive on fresh ground neither gets first dibs.
            if (a == b && !hitBlue && !hitRed) {
                hitBlue = !owns(0, a);
                hitRed = !owns(1, a);
            }
            if (hitBlue) {
                cut[0] = true;
                blue = start(0);
            }
            if (hitRed) {
                cut[1] = true;
                red = start(1);
            }
            BitSet left = step(0, a, hitBlue);
            BitSet right = step(1, b, hitRed);
            if (left != null && right != null) {
                // Contested cells keep their previous owner.
                BitSet contested = (BitSet) left.clone();
                contested.and(right);
                left.andNot(contested);
                right.andNot(contested);
            }
            if (left != null) {
                closed[0] = true;
                claim(0, left);
            }
            if (right != null) {
                closed[1] = true;
                claim(1, right);
            }
        }
        return new Turn(cut[0], cut[1], closed[0], closed[1]);
    }

    // Include the skipped corner on a diagonal step, even when sprint-jumping.
    private int next(int from, int to) {
        int dx = to % SIZE - from % SIZE, dz = to / SIZE - from / SIZE;
        return from
                + (Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) : SIZE * Integer.signum(dz));
    }

    private BitSet step(int side, int tile, boolean cut) {
        if (cut) {
            dirty.or(trail[side]);
            trail[side].clear();
            head[side] = start(side);
            return null;
        }
        head[side] = tile;
        if (!owns(side, tile)) {
            trail[side].set(tile);
            dirty.set(tile);
            return null;
        }
        if (trail[side].isEmpty()) return null;
        // Only newly enclosed pockets change hands. Already surrounded territory
        // must still be defensible from inside.
        BitSet claim = outside(land[side]);
        BitSet wall = (BitSet) land[side].clone();
        wall.or(trail[side]);
        claim.andNot(outside(wall));
        claim.or(trail[side]);
        dirty.or(trail[side]);
        trail[side].clear();
        claim.andNot(home[1 - side]);
        return claim;
    }

    private void claim(int side, BitSet cells) {
        land[side].or(cells);
        land[1 - side].andNot(cells);
        dirty.or(cells);
    }

    private BitSet outside(BitSet walls) {
        BitSet seen = new BitSet(AREA);
        int count = 0;
        for (int i = 0; i < SIZE; i++) {
            count = visit(i, count, seen, walls);
            count = visit(AREA - 1 - i, count, seen, walls);
            count = visit(i * SIZE, count, seen, walls);
            count = visit(i * SIZE + SIZE - 1, count, seen, walls);
        }
        for (int i = 0; i < count; i++) {
            int tile = queue[i];
            if (tile % SIZE > 0) count = visit(tile - 1, count, seen, walls);
            if (tile % SIZE < SIZE - 1) count = visit(tile + 1, count, seen, walls);
            if (tile >= SIZE) count = visit(tile - SIZE, count, seen, walls);
            if (tile < AREA - SIZE) count = visit(tile + SIZE, count, seen, walls);
        }
        return seen;
    }

    private int visit(int tile, int count, BitSet seen, BitSet walls) {
        if (!seen.get(tile) && !walls.get(tile)) {
            seen.set(tile);
            queue[count++] = tile;
        }
        return count;
    }
}
