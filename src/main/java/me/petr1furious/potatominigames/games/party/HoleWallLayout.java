package me.petr1furious.potatominigames.games.party;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import java.util.*;

/** Nested, fixed floor masks: shrinking only removes blocks. */
enum HoleWallLayout {
    PLUS,
    SNAKE,
    DONUT,
    BUTTERFLY,
    GRID;

    static HoleWallLayout choose(Random random) {
        return values()[random.nextInt(values().length)];
    }

    Component description() {
        return I18n.tr("party.rounds.hole_wall.layout." + name().toLowerCase(Locale.ROOT));
    }

    int patternCount() {
        return 48;
    }

    HoleWallDifficulty difficulty(int stage) {
        return this == PLUS
                ? HoleWallPattern.difficulty(stage)
                : HoleWallMapPatterns.difficulty(stage);
    }

    List<Integer> shuffledStages(Random random, HoleWallDifficulty difficulty) {
        var stages = new ArrayList<Integer>();
        for (int stage = 1; stage <= patternCount(); stage++)
            if (difficulty(stage) == difficulty) stages.add(stage);
        Collections.shuffle(stages, random);
        return stages;
    }

    boolean onFloor(int x, int z, int radius, int armRadius) {
        int ax = Math.abs(x), az = Math.abs(z);
        if (this == PLUS && ax >= 5 && ax <= 6 && az >= 5 && az <= 6) return true;
        if (ax > radius || az > radius) return false;
        return switch (this) {
            case PLUS -> ax <= armRadius || az <= armRadius;
            case BUTTERFLY -> Math.abs(ax - az) <= armRadius || ax <= 1 && az <= 1;
            case GRID -> {
                int inner = radius == 8 ? 2 : 3;
                yield ax >= inner && ax <= 4 || az >= inner && az <= 4;
            }
            case DONUT -> {
                // Circular 13/11/9-block rims around a fixed three-block opening.
                double outerRadius = radius / 2.0 + 2.25;
                int distanceSquared = x * x + z * z;
                yield distanceSquared >= 2.25 && distanceSquared <= outerRadius * outerRadius;
            }
            case SNAKE -> {
                // Shrink each band in place, including the two bends. No new floor is added.
                int outer = radius >= 8 ? 5 : 4;
                int middleMin = radius >= 8 ? -1 : 0;
                int middleMax = radius <= 4 ? 0 : 1;
                yield (z >= -outer && z <= -3 && x <= outer)
                        || (z >= middleMin && z <= middleMax && ax <= outer)
                        || (z >= 3 && z <= outer && x >= -outer)
                        || (x >= 3 && x <= outer && z >= -outer && z <= middleMax)
                        || (x >= -outer && x <= -3 && z >= middleMin && z <= outer);
            }
        };
    }

    boolean supports(double x, double z, int radius, int armRadius) {
        for (double dx : new double[] {-.299, .299})
            for (double dz : new double[] {-.299, .299})
                if (!onFloor((int) Math.floor(x + dx), (int) Math.floor(z + dz), radius, armRadius))
                    return false;
        return true;
    }

    List<Integer> shuffledStages(Random random, boolean introductory) {
        var result = new ArrayList<Integer>();
        for (int stage = 1; stage <= patternCount(); stage++) result.add(stage);
        Collections.shuffle(result, random);
        if (introductory) result.sort(Comparator.comparing(this::difficulty));
        return result;
    }

    HoleWallPattern pattern(int stage, int armRadius, Random random) {
        return switch (this) {
            case PLUS -> HoleWallPattern.generate(stage, armRadius, random);
            case BUTTERFLY, SNAKE -> HoleWallMapPatterns.generate(SNAKE, stage, random);
            case GRID, DONUT -> HoleWallMapPatterns.generate(DONUT, stage, random);
        };
    }

    boolean crossing(
            HoleWallPattern a,
            HoleWallPhysics.Direction directionA,
            HoleWallPattern b,
            HoleWallPhysics.Direction directionB) {
        if (directionA.dx * directionB.dx + directionA.dz * directionB.dz != 0)
            return HoleWallPattern.compatible(a, b);
        for (var ga : a.gates())
            for (var gb : b.gates()) {
                if (Math.max(ga.bottom(), gb.bottom()) + Math.min(ga.bodyHeight(), gb.bodyHeight())
                        > Math.min(ga.bottom() + ga.height(), gb.bottom() + gb.height()) + 1e-6)
                    continue;
                for (double u = ga.start() + .3; u <= ga.start() + ga.width() - .3 + 1e-6; u += .1)
                    for (double v = gb.start() + .3;
                            v <= gb.start() + gb.width() - .3 + 1e-6;
                            v += .1)
                        if (supports(directionA.dx == 0 ? u : v, directionA.dx == 0 ? v : u, 4, 1))
                            return true;
            }
        return false;
    }
}
