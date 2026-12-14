package me.petr1furious.potatominigames.games.duo;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;

/** One base per team. Land is shared, open trails and respawns are personal. */
final class CutBoard {
    static final int BONUS = 15;
    final int size;
    final int area;
    private final int[] sides;
    private final int[] spawn;
    private final BitSet[] land;
    private final BitSet[] trail;
    private final BitSet protectedCells = new BitSet();
    private final BitSet gold = new BitSet();
    private final int[] head;
    private final BitSet dirty = new BitSet();
    private final int[] queue;

    CutBoard(Random random, int[] teams) {
        sides = teams.clone();
        int count = Arrays.stream(sides).max().orElseThrow() + 1;
        int[] members = new int[count];
        for (int side : sides) members[side]++;
        int largest = Arrays.stream(members).max().orElseThrow();
        // Equal bases even for uneven rosters. Give each runner their own protected tile.
        int core = Math.max(1, (int) Math.ceil(Math.sqrt(largest)) / 2);
        int edge = core + 1;
        int radius = Math.max(13, (int) Math.ceil(6.5 * Math.sqrt(sides.length)));
        // Adjacent centres must be separated along at least one grid axis.
        if (count > 1)
            radius =
                    Math.max(
                            radius,
                            (int) Math.ceil((edge + 2) * Math.sqrt(2) / Math.sin(Math.PI / count)));
        size = 2 * (radius + edge + 2) + 1;
        area = size * size;
        queue = new int[area];
        land = new BitSet[count];
        spawn = new int[sides.length];
        trail = new BitSet[sides.length];
        for (int side = 0; side < count; side++) {
            int center = polar(radius, Math.PI + 2 * Math.PI * side / count);
            land[side] = new BitSet();
            for (int x = -edge; x <= edge; x++)
                for (int z = -edge; z <= edge; z++) {
                    int tile = center + x + size * z;
                    land[side].set(tile);
                    if (Math.abs(x) <= core && Math.abs(z) <= core) protectedCells.set(tile);
                }
            int index = 0;
            for (int runner = 0; runner < sides.length; runner++) {
                if (sides[runner] != side) continue;
                int offset =
                        switch (members[side]) {
                            case 1 -> 0;
                            case 2 -> index == 0 ? -size : size;
                            default ->
                                    index % (2 * core + 1)
                                            - core
                                            + (index / (2 * core + 1) - core) * size;
                        };
                spawn[runner] = center + (side % 2 == 0 ? offset : -offset);
                trail[runner] = new BitSet();
                index++;
            }
        }
        head = spawn.clone();
        gold.set(area / 2);
        if (count == 2 && size == 35) {
            for (int band = 0; band < 3; band++) {
                int tile = cell(4 + random.nextInt(12), 2 + band * 4 + random.nextInt(4));
                gold.set(tile);
                gold.set(area - 1 - tile);
            }
        } else {
            // Rotate each ring independently, giving every team three equivalent objectives.
            double outer = radius - Math.ceil(edge * Math.sqrt(2)) - 1;
            for (int ring = 1; ring <= 3; ring++) {
                double angle = random.nextDouble() * 2 * Math.PI / count;
                for (int side = 0; side < count; side++)
                    gold.set(polar(outer * ring / 3, angle + 2 * Math.PI * side / count));
            }
        }
        dirty.set(0, area);
    }

    private int polar(double radius, double angle) {
        return cell(
                size / 2 + (int) Math.round(radius * Math.cos(angle)),
                size / 2 + (int) Math.round(radius * Math.sin(angle)));
    }

    int spawn(int runner) {
        return spawn[runner];
    }

    int cell(int x, int z) {
        return z * size + x;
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

    int[] scores() {
        int[] scores = new int[land.length];
        for (int i = 0; i < scores.length; i++) scores[i] = score(i);
        return scores;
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
                for (int j = 0; j < head.length; j++) {
                    if (sides[i] == sides[j]) continue;
                    if (trail(j, tiles[i])) {
                        turn.cuts.set(j);
                        turn.cutters.set(i);
                    } else if (tiles[i] == tiles[j]
                            && !trail(i, tiles[i])
                            && !owns(sides[i], tiles[i])) {
                        turn.cuts.set(i);
                    }
                }
            }
            BitSet[] paths = new BitSet[land.length];
            for (int i = 0; i < head.length; i++) {
                int side = sides[i];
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
            BitSet claimed = new BitSet(), contested = new BitSet();
            for (int side = 0; side < paths.length; side++) {
                if (paths[side] == null) continue;
                paths[side] = enclose(side, paths[side]);
                BitSet overlap = (BitSet) paths[side].clone();
                overlap.and(claimed);
                contested.or(overlap);
                claimed.or(paths[side]);
            }
            for (int side = 0; side < paths.length; side++) {
                if (paths[side] == null) continue;
                paths[side].andNot(contested);
                claim(side, paths[side]);
            }
        }
        return turn;
    }

    // Include the skipped corner on a diagonal step, even when sprint-jumping.
    private int next(int from, int to) {
        int dx = to % size - from % size, dz = to / size - from / size;
        return from
                + (Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) : size * Integer.signum(dz));
    }

    private BitSet enclose(int side, BitSet path) {
        // Only newly enclosed pockets change hands. Already surrounded territory
        // must still be defensible from inside.
        BitSet claim = outside(land[side]);
        BitSet wall = (BitSet) land[side].clone();
        wall.or(path);
        claim.andNot(outside(wall));
        claim.or(path);
        claim.andNot(protectedCells);
        return claim;
    }

    private void claim(int side, BitSet cells) {
        land[side].or(cells);
        for (int other = 0; other < land.length; other++)
            if (other != side) land[other].andNot(cells);
        // Once a teammate banks a section, it is safe for everyone on this side.
        for (int i = 0; i < head.length; i++) if (sides[i] == side) trail[i].andNot(cells);
        dirty.or(cells);
    }

    private BitSet outside(BitSet walls) {
        BitSet seen = new BitSet(area);
        int count = 0;
        for (int i = 0; i < size; i++) {
            count = visit(i, count, seen, walls);
            count = visit(area - 1 - i, count, seen, walls);
            count = visit(i * size, count, seen, walls);
            count = visit(i * size + size - 1, count, seen, walls);
        }
        for (int i = 0; i < count; i++) {
            int tile = queue[i];
            if (tile % size > 0) count = visit(tile - 1, count, seen, walls);
            if (tile % size < size - 1) count = visit(tile + 1, count, seen, walls);
            if (tile >= size) count = visit(tile - size, count, seen, walls);
            if (tile < area - size) count = visit(tile + size, count, seen, walls);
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
