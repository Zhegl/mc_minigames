package me.petr1furious.potatominigames.games.duo;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;

/** Even runners are blue, odd runners red. Land is shared, open trails are personal. */
final class CutBoard {
    static final int SIZE = 35;
    static final int AREA = SIZE * SIZE;
    static final int BONUS = 15;
    private final BitSet[] land = {new BitSet(), new BitSet()};
    private final BitSet[] trail;
    private final BitSet[] home = {new BitSet(), new BitSet()};
    private final BitSet gold = new BitSet();
    private final int[] head;
    private final BitSet dirty = new BitSet();
    private final int[] queue = new int[AREA];

    CutBoard(Random random, boolean four) {
        head = new int[four ? 4 : 2];
        trail = new BitSet[head.length];
        for (int i = 0; i < head.length; i++) {
            head[i] = spawn(i);
            trail[i] = new BitSet();
        }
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

    int spawn(int runner) {
        int side = runner % 2;
        int offset = head.length == 2 ? 0 : (runner < 2 ? -1 : 1) * (side == 0 ? 1 : -1);
        return start(side) + offset * SIZE;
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

    boolean trail(int runner, int tile) {
        return trail[runner].get(tile);
    }

    int length(int runner) {
        return trail[runner].cardinality();
    }

    int head(int runner) {
        return head[runner];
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

    record Turn(BitSet cuts, BitSet closures, BitSet cutters) {}

    Turn move(int... positions) {
        if (positions.length != head.length)
            throw new IllegalArgumentException("Wrong runner count");
        int[] targets = positions.clone();
        int[] tiles = new int[head.length];
        var turn = new Turn(new BitSet(), new BitSet(), new BitSet());
        while (!Arrays.equals(head, targets)) {
            for (int i = 0; i < head.length; i++) tiles[i] = next(head[i], targets[i]);
            // Read every trail before clearing any of them. A player may cut both
            // opponents on an overlapping trail, even when also cut this tick.
            for (int i = 0; i < head.length; i++) {
                for (int j = 1 - i % 2; j < head.length; j += 2) {
                    if (trail(j, tiles[i])) {
                        turn.cuts.set(j);
                        turn.cutters.set(i);
                    } else if (tiles[i] == tiles[j]
                            && !trail(i, tiles[i])
                            && !owns(i % 2, tiles[i])) {
                        turn.cuts.set(i);
                    }
                }
            }
            BitSet[] paths = new BitSet[2];
            for (int i = 0; i < head.length; i++) {
                int side = i % 2;
                head[i] = tiles[i];
                if (turn.cuts.get(i)) {
                    head[i] = targets[i] = spawn(i);
                } else if (!owns(side, tiles[i])) {
                    trail[i].set(tiles[i]);
                    dirty.set(tiles[i]);
                    continue;
                } else if (!trail[i].isEmpty()) {
                    if (paths[side] == null) paths[side] = new BitSet();
                    paths[side].or(trail[i]);
                    turn.closures.set(i);
                }
                dirty.or(trail[i]);
                trail[i].clear();
            }
            // Two allies can complete a pocket together. Opposing simultaneous
            // claims on the same tile leave its previous owner in control.
            for (int side = 0; side < 2; side++)
                if (paths[side] != null) paths[side] = enclose(side, paths[side]);
            if (paths[0] != null && paths[1] != null) {
                BitSet contested = (BitSet) paths[0].clone();
                contested.and(paths[1]);
                paths[0].andNot(contested);
                paths[1].andNot(contested);
            }
            for (int side = 0; side < 2; side++) if (paths[side] != null) claim(side, paths[side]);
        }
        return turn;
    }

    // Include the skipped corner on a diagonal step, even when sprint-jumping.
    private int next(int from, int to) {
        int dx = to % SIZE - from % SIZE, dz = to / SIZE - from / SIZE;
        return from
                + (Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) : SIZE * Integer.signum(dz));
    }

    private BitSet enclose(int side, BitSet path) {
        // Only newly enclosed pockets change hands. Already surrounded territory
        // must still be defensible from inside.
        BitSet claim = outside(land[side]);
        BitSet wall = (BitSet) land[side].clone();
        wall.or(path);
        claim.andNot(outside(wall));
        claim.or(path);
        claim.andNot(home[1 - side]);
        return claim;
    }

    private void claim(int side, BitSet cells) {
        land[side].or(cells);
        land[1 - side].andNot(cells);
        // Once a teammate banks a section, it is safe for everyone on this side.
        for (int i = side; i < head.length; i += 2) trail[i].andNot(cells);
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
