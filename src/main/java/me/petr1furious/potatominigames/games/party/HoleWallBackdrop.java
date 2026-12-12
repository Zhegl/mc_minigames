package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.Landmarks.*;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** Side scenery in floor-relative coordinates. Walls travel from -16 to 16 on either axis. */
final class HoleWallBackdrop {
    static void draw(Scenery blocks, HoleWallLayout layout) {
        if (layout != HoleWallLayout.BUTTERFLY) horizon(blocks, layout);
        var west = blocks.turn(1);
        var north = blocks.turn(2);
        var east = blocks.turn(3);
        switch (layout) {
            case PLUS -> {
                coast(blocks.at(0, -6, 0), 24, 48, RED_SANDSTONE, CUT_SANDSTONE, SMOOTH_SANDSTONE);
                aqueduct(blocks.at(-16, 0, 28), 0);
                aqueduct(blocks.at(-29, 0, 28), 1);
                turret(west.at(15, 0, 31), 13, SMOOTH_SANDSTONE, CUT_RED_SANDSTONE);
                pennant(west.at(15, 23, 31), BLUE_WOOL);
                bridge(north.at(-20, 15, 29), 36, 6, SPRUCE_PLANKS);
                for (int x : new int[] {-20, 16})
                    north.box(x - 1, -8, 29, x + 1, 16, 31, QUARTZ_PILLAR);
                airship(east.at(-3, 19, 36), BLUE_WOOL, WHITE_WOOL);
                tree(east.at(-17, -5, 32), 10, ACACIA_LOG, MOSS_BLOCK);
            }
            case SNAKE -> {
                coast(blocks.at(0, -5, 0), 24, 48, TUFF, MOSSY_COBBLESTONE, MOSS_BLOCK);
                jungle(blocks.at(-15, 0, 28), 1);
                jungle(blocks.at(18, -5, 33), -1);
                for (int n = 0; n < 3; n++) {
                    int x = n == 0 ? -19 : n == 1 ? 16 : 25;
                    var rock = west.at(x, 6 + n * 3, 32);
                    crag(rock, 6, 16, MOSSY_COBBLESTONE, MOSS_BLOCK);
                    palm(rock, 6 + n * 2);
                    for (int dx = -3; dx <= 3; dx += 3)
                        rock.box(dx, -9 + dx, -4, dx, 0, -4, GREEN_TERRACOTTA);
                }
                JungleWaterfall.draw(blocks);
                tree(north.at(19, -4, 31), 16, JUNGLE_LOG, MOSS_BLOCK);
                bridge(east.at(-15, 17, 31), 30, 8, JUNGLE_PLANKS);
                for (int x : new int[] {-15, 15})
                    tree(east.at(x, -4, 31), 21, JUNGLE_LOG, GREEN_TERRACOTTA);
            }
            case DONUT -> {
                planet(blocks.at(-9, 17, 41), 10, ORANGE_TERRACOTTA, YELLOW_TERRACOTTA);
                BattleHorizon.satellite(west.at(0, 15, 30));
                for (int i = 0; i < 12; i++) {
                    int r = 1 + i % 3;
                    north.at(-24 + 4 * i, 9 + i % 4 * 3, 31 + i % 5)
                            .shell(r, r, r, i % 2 == 0 ? PURPUR_BLOCK : TUFF);
                }
                var eclipse = east.at(13, 11, 33);
                eclipse.shell(6, 6, 6, OBSIDIAN);
                ring(eclipse, 7, 7, 0, PEARLESCENT_FROGLIGHT);
                ring(east.at(-15, 9, 30), 5, 4, 3, AMETHYST_BLOCK);
            }
            case BUTTERFLY -> {
                var meadow = blocks.at(-18, -4, 36);
                garden(meadow, 13, 9, 16, PINK_WOOL);
                tree(meadow.at(-7, 1, 3), 14, CHERRY_LOG, WHITE_WOOL);
                butterfly(meadow.at(2, 3, -4), PINK_WOOL, MAGENTA_WOOL);
                cascade(meadow.at(-3, 0, 0), 9, 16);

                var upper = blocks.at(19, 7, 36);
                garden(upper, 10, 7, 15, PURPLE_WOOL);
                butterfly(upper.at(1, 2, -2), LIGHT_BLUE_WOOL, CYAN_WOOL);
                cascade(upper, 7, 23);
                for (int i = 0; i < 3; i++) {
                    var isle =
                            west.at(
                                    i == 0 ? 19 : -12 - i * 7,
                                    i == 0 ? -5 : i * 7 - 6,
                                    34 + i % 2 * 8);
                    garden(isle, 10 - i, 8 - i, 15 - i * 3, i == 1 ? WHITE_WOOL : PINK_WOOL);
                    tree(isle.at(0, 1, 1), 11 - i, CHERRY_LOG, i == 1 ? WHITE_WOOL : PINK_WOOL);
                }
                for (int side : new int[] {-1, 1}) {
                    var bank = north.at(side * 24, 8, 33);
                    garden(bank, side < 0 ? 12 : 9, 7, 16, PINK_WOOL);
                    tree(
                            bank.at(side * 3, 1, 2),
                            side < 0 ? 10 : 7,
                            CHERRY_LOG,
                            side < 0 ? PINK_WOOL : WHITE_WOOL);
                }
                var vines = north.at(0, 0, 31);
                for (int x = -24; x <= 24; x++) {
                    int y = 10 + (int) Math.round(4 * Math.cos(.17 * x));
                    vines.box(x, y, 0, x, y + 1, 1, MOSS_BLOCK);
                    if (x % 4 == 0) vines.put(x, y - 1, 0, OCHRE_FROGLIGHT);
                    if (Math.abs(x) > 10 && x % 3 == 0)
                        vines.box(x, y - 6, -1, x, y, -1, GREEN_CONCRETE);
                }
                garden(east.at(-21, -8, 36), 15, 9, 13, WHITE_WOOL);
                garden(east.at(17, -8, 34), 9, 7, 15, ORANGE_WOOL);
                butterfly(east.at(-9, 9, 32), YELLOW_WOOL, ORANGE_WOOL);
                for (int x : new int[] {-27, -15, 16}) {
                    int h = x == 16 ? 13 : 8;
                    var flower = east.at(x, -3, 32);
                    flower.line(0, -5, 0, 1, h, 0, GREEN_TERRACOTTA);
                    flower.at(-2, 0, 0).shell(3, 1, 2, MOSS_BLOCK);
                    flower.at(3, 2, 0).shell(3, 1, 2, LIME_TERRACOTTA);
                    for (int i = 0; i < 6; i++) {
                        double a = i * Math.PI / 3;
                        flower.at(
                                        1 + (int) Math.round(3 * Math.cos(a)),
                                        h + (int) Math.round(3 * Math.sin(a)),
                                        0)
                                .shell(2, 2, 1, x < 0 ? PINK_WOOL : WHITE_WOOL);
                    }
                    flower.at(1, h, -1).shell(2, 2, 1, YELLOW_WOOL);
                }
            }
            case GRID -> {
                coast(
                        blocks.at(0, -6, 0),
                        24,
                        48,
                        BLACK_CONCRETE,
                        CYAN_CONCRETE,
                        POLISHED_BLACKSTONE);
                for (int x : new int[] {-21, -11, 13, 24}) {
                    int z = 28 + x * x / 95;
                    west.box(x - 1, -7, z + 1, x + 1, 11 + x / 6, z + 2, POLISHED_BLACKSTONE);
                    west.box(x, -6, z, x, 11 + x / 6, z, SEA_LANTERN);
                }
                skyline(blocks.at(-16, 0, 28), 0, 1);
                skyline(blocks.at(21, 0, 34), 1, -1);
                // Monorail sweeping up across the skyline.
                for (int x = -27; x <= 27; x++) {
                    int y = 11 + x / 6, z = 28 + x * x / 95;
                    west.box(x, y, z, x, y + 1, z + 2, POLISHED_BLACKSTONE);
                    west.put(x, y, z - 1, CYAN_CONCRETE);
                    if (x >= -11 && x <= 7)
                        west.box(
                                x,
                                y + 2,
                                z,
                                x,
                                y + 4,
                                z + 1,
                                x % 4 == 0 ? WHITE_CONCRETE : BLUE_STAINED_GLASS);
                }
                var wheel = north.at(20, 10, 32);
                for (int sign : new int[] {-1, 1})
                    wheel.line(0, 0, 0, sign * 5, -16, 0, IRON_BLOCK);
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    int u = (int) Math.round(10 * Math.cos(a)),
                            v = (int) Math.round(10 * Math.sin(a));
                    wheel.line(0, 0, 0, u, v, 0, PURPLE_CONCRETE);
                    wheel.box(
                            u - 1,
                            v - 1,
                            -1,
                            u + 1,
                            v,
                            0,
                            i % 2 == 0 ? MAGENTA_CONCRETE : SEA_LANTERN);
                }
                ring(wheel, 10, 10, 0, LIGHT_BLUE_CONCRETE);
                var needle = east.at(-15, 0, 29);
                needle.box(-1, -9, 0, 1, 25, 1, POLISHED_BLACKSTONE);
                needle.at(0, 14, 0).shell(6, 3, 5, CYAN_CONCRETE);
                needle.at(0, 15, 0).shell(5, 2, 5, SEA_LANTERN);
                needle.box(0, 26, 0, 0, 30, 0, MAGENTA_CONCRETE);
            }
        }
    }

    // A second band of terrain behind the landmarks. Keep the four wall approaches
    // low, and break the skyline up into ridges of unequal height at the corners.
    private static void horizon(Scenery b, HoleWallLayout layout) {
        if (layout == HoleWallLayout.DONUT) {
            // A sloping asteroid belt and distant constellations below and above the walls.
            for (int i = 0; i < 90; i++) {
                double a = i * 2 * Math.PI / 90;
                int r = 38 + i * 7 % 11;
                int x = (int) Math.round(r * Math.cos(a)), z = (int) Math.round(r * Math.sin(a));
                int y = -10 + (int) Math.round(4 * Math.sin(2 * a) + 2 * Math.cos(5 * a));
                var rock = b.at(x, y, z);
                if (i % 4 == 0)
                    rock.shell(i % 3 + 1, 2, 2, i % 8 == 0 ? AMETHYST_BLOCK : POLISHED_BASALT);
                else rock.put(0, 0, 0, i % 3 == 0 ? SEA_LANTERN : END_STONE);
                b.put(x, 11 + i * 13 % 19, z, PEARLESCENT_FROGLIGHT);
                if (i % 13 == 0) {
                    b.box(x - 1, 16, z, x + 1, 16, z, SEA_LANTERN);
                    b.box(x, 14, z, x, 18, z, SEA_LANTERN);
                }
            }
            return;
        }
        int lastX = 0, lastZ = 0;
        for (int degree = 0; degree < 360; degree++) {
            double a = Math.toRadians(degree);
            int r = (int) Math.round(42 + 3 * Math.sin(a * 5) + 2 * Math.sin(a * 9));
            int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
            if (x == lastX && z == lastZ) continue;
            lastX = x;
            lastZ = z;
            int edge = Math.min(Math.abs(x), Math.abs(z));
            int h =
                    (int)
                            Math.round(
                                    -6
                                            + Math.min(10, edge * .42)
                                            + 3 * Math.sin(3 * a)
                                            + 2 * Math.cos(a * 11));
            if (edge < 10) h = Math.min(h, -3);
            var ledge = b.at(x, 0, z);
            switch (layout) {
                case GRID -> {
                    int rooftop = edge < 10 ? h : h + Math.floorMod(degree / 8 * 7, 9);
                    ledge.box(0, -12, 0, 0, rooftop, 0, BLACK_CONCRETE);
                    ledge.put(0, rooftop, 0, degree / 8 % 2 == 0 ? PURPLE_CONCRETE : CYAN_CONCRETE);
                    if (degree % 3 != 0)
                        for (int y = -9; y < rooftop; y += 3)
                            ledge.put(
                                    0,
                                    y,
                                    0,
                                    degree % 5 == 0 ? OCHRE_FROGLIGHT : LIGHT_BLUE_CONCRETE);
                }
                case SNAKE -> {
                    ledge.box(0, -13, 0, 0, h, 0, MOSSY_COBBLESTONE);
                    ledge.box(0, h - 1, 0, 0, h, 0, MOSS_BLOCK);
                    if (degree % 10 == 0 && edge >= 15)
                        ledge.at(0, h, 0).shell(4, 3, 3, GREEN_TERRACOTTA);
                    if (degree % 6 == 0) ledge.put(0, h, 0, SHROOMLIGHT);
                }
                case PLUS -> {
                    ledge.box(0, -12, 0, 0, h, 0, SANDSTONE);
                    ledge.put(0, h - 3, 0, CUT_RED_SANDSTONE);
                    ledge.put(0, h, 0, SMOOTH_SANDSTONE);
                    if (degree % 9 == 0 && edge >= 12) {
                        ledge.box(0, h + 1, 0, 0, h + 5, 0, QUARTZ_PILLAR);
                        ledge.put(0, h + 6, 0, OCHRE_FROGLIGHT);
                    }
                }
                default -> throw new IllegalStateException();
            }
        }
    }

    private static void aqueduct(Scenery b, int side) {
        for (int x = -6; x <= 6; x++) {
            int a = Math.abs(x);
            b.box(x, a >= 5 ? -9 : 9 - a * a / 5, 0, x, 11, 0, SMOOTH_SANDSTONE);
            b.put(x, 12, 0, CUT_SANDSTONE);
            if (x % 3 == 0) b.put(x, 13, 0, CHISELED_SANDSTONE);
        }
        for (int x : new int[] {-5, 5}) {
            b.box(x, -9, -1, x, 6, -1, QUARTZ_PILLAR);
            b.box(x - 1, 7, -1, x + 1, 7, -1, CHISELED_SANDSTONE);
            b.put(x, 8, -1, OCHRE_FROGLIGHT);
            b.box(x, 12, -1, x, 17, -1, DARK_OAK_FENCE);
            b.box(x + 1, 15, -1, x + 3, 17, -1, side % 2 == 0 ? RED_WOOL : BLUE_WOOL);
            b.put(x + 3, 14, -1, YELLOW_WOOL);
        }
    }

    private static void jungle(Scenery b, int sign) {
        // Vine-draped stone terraces with a stepped, mossy lintel.
        for (int n = 0; n < 4; n++) {
            b.box(
                    -6 + n,
                    -8 + 2 * n,
                    0,
                    6 - n,
                    -7 + 2 * n,
                    0,
                    n == 3 ? MOSS_BLOCK : MOSSY_COBBLESTONE);
            b.box(-6 + n, 9 + n, 0, 6 - n, 9 + n, 0, n == 3 ? MOSS_BLOCK : MOSSY_STONE_BRICKS);
        }
        for (int x : new int[] {-3, 3}) {
            b.box(x - 1, 0, 0, x + 1, 8, 0, STONE_BRICKS);
            for (int y = 1; y <= 7; y += 3) b.put(x, y, -1, CHISELED_STONE_BRICKS);
        }
        for (int x = -5; x <= 5; x += 2) {
            int low = 7 - Math.floorMod(x * sign, 5);
            b.box(x, low, -2, x, 10, -2, MOSS_BLOCK);
            if (x * sign > 0) b.put(x, low - 1, -2, SHROOMLIGHT);
        }
    }

    // The ledge is irregular in plan as well as elevation. Roots and blossoms
    // follow the actual lip rather than a flat strip across the skyline.
    private static void garden(Scenery b, int rx, int rz, int depth, Material petals) {
        for (int x = -rx; x <= rx; x++) {
            int front = rz + 1;
            for (int z = -rz; z <= rz; z++) {
                double radius = Math.hypot(x / (double) rx, z / (double) rz);
                double edge = 1 + .07 * Math.sin(.77 * x + .55 * z) + .04 * Math.cos(z * .93 - x);
                if (radius > edge) continue;
                front = Math.min(front, z);
                int h =
                        2
                                + (int) (depth * Math.pow(edge - radius, 1.4))
                                + Math.floorMod(11 * x + 5 * z, 3);
                if (h >= 3) b.box(x, -h, z, x, -3, z, h > depth * .7 ? DEEPSLATE : TUFF);
                b.box(x, -2, z, x, -1, z, ROOTED_DIRT);
                b.put(x, 0, z, MOSS_BLOCK);
                if (radius > .52 && Math.floorMod(x * 7 + z * 3, 11) == 0) {
                    b.put(x, 1, z, GREEN_TERRACOTTA);
                    b.put(x, 2, z, x % 3 == 0 ? WHITE_WOOL : petals);
                }
            }
            if (front > rz || Math.floorMod(x, 3) == 1) continue;
            int end = -3 - Math.floorMod(17 * x + rx, 8);
            b.box(x, end, front - 1, x, 0, front - 1, x % 2 == 0 ? MOSS_BLOCK : GREEN_TERRACOTTA);
            if (x % 4 == 0) b.put(x, end - 1, front - 1, OCHRE_FROGLIGHT);
        }
    }

    private static void cascade(Scenery b, int radius, int fall) {
        for (int x = -1; x <= 1; x++) {
            b.box(x, 0, -radius, x, 0, 1, PRISMARINE);
            b.box(
                    x,
                    -fall + x * x * 4,
                    -radius - 1,
                    x,
                    0,
                    -radius - 1,
                    x == 0 ? LIGHT_BLUE_STAINED_GLASS : CYAN_STAINED_GLASS);
            b.put(x, -fall + x * x * 4, -radius - 2, WHITE_STAINED_GLASS);
        }
        b.at(0, -fall, -radius - 1).shell(4, 1, 2, WHITE_WOOL);
    }

    private static void butterfly(Scenery b, Material center, Material tip) {
        for (int x = -5; x <= 5; x++)
            for (int y = -5; y <= 5; y++) {
                int d = Math.abs(x);
                int wing = (d - 3) * (d - 3) + (Math.abs(y) - 3) * (Math.abs(y) - 3);
                if (wing <= 5 || d <= 2 && Math.abs(y) <= 2)
                    b.put(
                            x,
                            6 + y,
                            0,
                            wing >= 4
                                    ? DARK_PRISMARINE
                                    : wing == 0 ? WHITE_WOOL : d > 3 ? tip : center);
            }
        b.box(0, 3, -1, 0, 9, -1, OCHRE_FROGLIGHT);
        for (int x : new int[] {-1, 1}) {
            b.put(x, 10, -1, POLISHED_BLACKSTONE);
            b.put(2 * x, 11, -1, POLISHED_BLACKSTONE);
        }
    }

    private static void skyline(Scenery b, int side, int sign) {
        for (int x = -5; x <= 5; x += 5) {
            int h = 7 + Math.floorMod(side * 3 + x * sign, 10);
            int z = x == 0 ? 1 : 0;
            b.box(x - 2, -8, z, x + 1, h, z, BLACK_CONCRETE);
            for (int y = -6; y < h; y += 2)
                for (int u = -1; u <= 0; u++) {
                    if (Math.floorMod(y + x + u * 5 + side, 7) < 2) continue;
                    b.put(x + u, y, z, y % 6 == 0 ? SEA_LANTERN : CYAN_CONCRETE);
                }
            b.box(x - 2, h, z, x + 1, h, z, sign > 0 ? MAGENTA_CONCRETE : LIGHT_BLUE_CONCRETE);
            b.box(x, h + 1, z, x, h + 3, z, POLISHED_BLACKSTONE);
            b.put(x, h + 4, z, PEARLESCENT_FROGLIGHT);
        }
    }
}
