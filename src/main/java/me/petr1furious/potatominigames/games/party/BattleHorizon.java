package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.Landmarks.*;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** One panorama per map, independent of the protected and rotationally fair combat geometry. */
final class BattleHorizon {
    static void draw(Scenery b, PvpArena.Layout layout) {
        switch (layout) {
            case COURTYARD -> keep(b);
            case DESERT_RUINS -> oasis(b);
            case TIDE_DOCKS -> harbour(b);
            case SUN_COURT -> shrine(b);
            case ORBIT -> spaceport(b);
        }
    }

    // A varying cliff profile follows the horizon, not the edges of the square arena.
    static void ridge(Scenery b, int start, int end, int radius, Material stone, Material top) {
        int lastX = 0, lastZ = 0;
        for (int i = start; i <= end; i++) {
            double a = Math.toRadians(i);
            double r = radius + 2 * Math.cos(7 * a) + Math.sin(11 * a);
            int x = (int) Math.round(r * Math.cos(a)), z = (int) Math.round(r * Math.sin(a));
            if (x == lastX && z == lastZ) continue;
            lastX = x;
            lastZ = z;
            int height =
                    (int)
                            Math.round(
                                    4
                                            + 4 * Math.cos(3 * a)
                                            + 3 * Math.sin(8 * a)
                                            + 1.5 * Math.cos(19 * a));
            b.box(x, -6, z, x, height - 1, z, stone);
            b.put(x, height, z, top);
            if (height > 3) b.put(x, height - 3, z, top);
        }
    }

    // Smaller, separate headlands keep the PvP horizon within its block budget.
    // The terrain faces inwards, so only the lip and top need filling.
    private static void headland(Scenery b, int rx, int rz, Material stone, Material turf) {
        for (int x = -rx; x <= rx; x++) {
            double taper = Math.sqrt(1 - x * x / (double) (rx * rx));
            int width = (int) Math.round(rz * taper);
            int edge = Math.min(0, -width + (int) Math.round(.6 * Math.sin(.9 * x)));
            int bottom = -1 - (int) Math.round(taper * (3 + Math.cos(.63 * x)));
            b.box(x, 0, edge, x, 0, width, turf);
            b.box(x, bottom, edge, x, -1, edge, stone);
        }
    }

    private static void keep(Scenery b) {
        headland(b.at(1, -5, 34), 18, 5, TUFF, MOSS_BLOCK);
        headland(b.turn(1).at(1, -4, 35), 24, 5, TUFF, MOSS_BLOCK);
        headland(b.turn(2).at(7, -5, 33), 7, 5, ANDESITE, MOSS_BLOCK);
        for (int x : new int[] {-16, 13})
            headland(b.turn(3).at(x, -4, 32), 4, 4, STONE, MOSS_BLOCK);
        ridge(b, -70, 255, 41, TUFF, MOSS_BLOCK);
        var fort = b.at(-8, 0, 34);
        turret(fort, 17, STONE_BRICKS, WAXED_OXIDIZED_CUT_COPPER);
        turret(fort.at(19, 0, -2), 10, MOSSY_STONE_BRICKS, DARK_PRISMARINE);
        pennant(fort.at(0, 27, 0), BLUE_WOOL);
        for (int x = 3; x <= 16; x++) {
            int a = Math.abs(x - 9), z = -x / 9;
            fort.box(x, a < 4 ? 8 - a : -5, z, x, 10, z, STONE_BRICKS);
            if (x % 2 == 0) fort.box(x, 11, z, x, 12, z, CHISELED_STONE_BRICKS);
            if (a == 4) fort.box(x, 3, z - 1, x, 5, z - 1, OCHRE_FROGLIGHT);
        }
        var slope = b.turn(1);
        for (int i = 0; i < 5; i++) {
            int h = 10 + (7 * i) % 9;
            var pine = slope.at(-17 + i * 9, -3, 32 + i % 3 * 3);
            pine.box(0, 0, 0, 0, h, 0, SPRUCE_LOG);
            for (int n = 0; n < 3; n++)
                pine.at(0, h - 6 + n * 3, 0)
                        .shell(4 - n, 3, 4 - n, n == 2 ? MOSS_BLOCK : GREEN_TERRACOTTA);
        }
        var mill = b.turn(2).at(7, 0, 33);
        turret(mill, 11, CALCITE, BRICKS);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + .34;
            for (int n = 1; n <= 10; n++) {
                int x = (int) Math.round(n * Math.cos(a)),
                        y = 10 + (int) Math.round(n * Math.sin(a));
                mill.put(x, y, -5, DARK_OAK_PLANKS);
                if (n > 2)
                    mill.line(
                            x,
                            y,
                            -5,
                            x - (int) Math.round(2 * Math.sin(a)),
                            y + (int) Math.round(2 * Math.cos(a)),
                            -5,
                            WHITE_WOOL);
            }
        }
        mill.put(0, 10, -6, GOLD_BLOCK);
        bridge(b.turn(3).at(-16, 11, 31), 29, 6, SPRUCE_PLANKS);
        for (int x : new int[] {-16, 13}) b.turn(3).box(x - 1, -4, 31, x + 1, 11, 33, SPRUCE_LOG);
        tree(b.turn(3).at(13, 1, 32), 10, OAK_LOG, MOSS_BLOCK);
        airship(b.turn(3).at(-8, 24, 42), RED_WOOL, WHITE_WOOL);
    }

    private static void oasis(Scenery b) {
        headland(b.at(-7, -4, 38), 24, 9, RED_SANDSTONE, SMOOTH_SANDSTONE);
        headland(b.turn(1).at(0, -4, 35), 24, 6, RED_SANDSTONE, SANDSTONE);
        headland(b.turn(3).at(-2, -4, 32), 22, 5, ORANGE_TERRACOTTA, CUT_SANDSTONE);
        ridge(b, 85, 339, 43, ORANGE_TERRACOTTA, SMOOTH_SANDSTONE);
        // Oblique stepped pyramid with a recessed processional stair.
        var p = b.at(-7, -3, 41);
        for (int y = 0; y < 20; y++) {
            int r = 20 - y;
            for (int x = -r; x <= r; x++) {
                int z = -r / 2 + Math.abs(x) / 3 + x / 5;
                p.put(
                        x,
                        y,
                        z,
                        Math.abs(x) <= 1
                                ? CUT_RED_SANDSTONE
                                : y > 16
                                        ? GOLD_BLOCK
                                        : y % 4 == 0 ? CHISELED_SANDSTONE : SMOOTH_SANDSTONE);
                p.put(x, y, z + 1, SANDSTONE);
            }
        }
        var bazaar = b.turn(1);
        for (int i = 0; i < 4; i++) {
            int h = 5 + (i * 5) % 8;
            var house = bazaar.at(i * 10 - 15, 0, 33 + i % 2 * 4);
            house.box(-4, -4, 0, 4, h, 0, CUT_SANDSTONE);
            house.at(0, h, 1).shell(4, 4, 4, i % 2 == 0 ? CYAN_TERRACOTTA : RED_TERRACOTTA);
            house.box(0, h + 4, 1, 0, h + 6, 1, GOLD_BLOCK);
            for (int x = -3; x <= 3; x += 3) house.box(x, h - 4, -1, x, h - 2, -1, DARK_OAK_PLANKS);
        }
        var palms = b.turn(2);
        for (int x : new int[] {-16, -8, 11}) {
            int z = x == 11 ? 35 : 32;
            crag(palms.at(x, -2, z), 5, 7, RED_SANDSTONE, SANDSTONE);
            palm(palms.at(x, -1, z), x == -8 ? 13 : 9);
        }
        for (int x = -21; x <= 21; x++) {
            int depth = 32 + (int) Math.round(2 * Math.sin(x * .2));
            palms.box(
                    x,
                    -3,
                    depth,
                    x,
                    -3,
                    depth + 6,
                    x % 5 == 0 ? LIGHT_BLUE_CONCRETE : CYAN_CONCRETE);
        }
        var ruins = b.turn(3);
        for (int x : new int[] {-17, -10, 6, 14}) {
            int h = x < 0 ? 14 : x == 6 ? 9 : 4;
            ruins.box(x - 1, -4, 31, x + 1, h, 33, SMOOTH_SANDSTONE);
            ruins.box(x - 2, h, 30, x + 2, h + 1, 34, CHISELED_SANDSTONE);
        }
        ruins.box(-20, 16, 31, -7, 17, 33, CUT_RED_SANDSTONE);
        ruins.line(5, 11, 31, 12, 6, 32, RED_SANDSTONE);
    }

    private static void harbour(Scenery b) {
        headland(b.at(-4, -5, 36), 28, 8, DARK_PRISMARINE, PRISMARINE);
        headland(b.turn(2).at(1, -6, 33), 27, 5, STONE, ANDESITE);
        headland(b.turn(3).at(0, -6, 32), 28, 5, STONE, ANDESITE);
        // A low, uneven waterline joins the ship to its quay and breakwater.
        for (int x = -29; x <= 30; x++) {
            int z = 31 + (int) Math.round(2 * Math.cos(x * .29));
            b.box(x, -4, z, x, -4, z + 10, CYAN_TERRACOTTA);
            if (x % 3 == 0) b.box(x, -4, z - 2, x, -4, z - 1, PRISMARINE);
        }
        // Breakwater under the cranes, timber piers and receding water on the open side.
        for (int x = -24; x <= 24; x++) {
            var port = b.turn(3);
            port.box(x, -5, 29, x, -4, 34, POLISHED_ANDESITE);
            if (x % 4 == 0) port.box(x, -9, 29, x, -3, 29, DARK_OAK_WOOD);
            var pier = b.turn(2);
            pier.box(x, -5, 30, x, -4, 34, DARK_OAK_PLANKS);
            if (x % 5 == 0) pier.box(x, -10, 30, x, -3, 30, STRIPPED_SPRUCE_WOOD);
            for (int j = 0; j < 4; j++) {
                int z = 36 + j * 3 + (int) Math.round(2 * Math.sin(x * .2 + j));
                b.turn(1).box(x, -5, z, x, -5, z + 2, j == 3 ? DARK_PRISMARINE : PRISMARINE);
            }
        }
        sailingShip(b.at(-6, 0, 34));
        var beacon = b.turn(1).at(-4, 0, 33);
        crag(beacon, 6, 8, ANDESITE, STONE);
        for (int y = 1; y < 19; y++) {
            int r = y < 7 ? 3 : 2;
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    if (Math.abs(Math.hypot(x, z) - r) < .6)
                        beacon.put(x, y, z, y / 4 % 2 == 0 ? WHITE_CONCRETE : RED_CONCRETE);
        }
        beacon.at(0, 20, 0).shell(3, 2, 3, OCHRE_FROGLIGHT);
        beacon.box(-3, 23, -3, 3, 23, 3, POLISHED_BLACKSTONE);
        beacon.box(-1, 24, -1, 1, 25, 1, RED_CONCRETE);
        var crane = b.turn(2).at(6, 0, 32);
        for (int dx : new int[] {-4, 4}) {
            crane.line(dx, -4, 0, 0, 11, 0, YELLOW_CONCRETE);
            crane.line(dx + 1, -4, 0, 1, 11, 0, YELLOW_CONCRETE);
        }
        crane.box(0, 10, 0, 1, 22, 1, YELLOW_CONCRETE);
        crane.box(-20, 16, 0, 9, 17, 1, YELLOW_CONCRETE);
        crane.box(6, 13, 0, 10, 15, 2, GRAY_CONCRETE);
        crane.line(0, 22, 0, -18, 17, 0, BLACK_CONCRETE);
        crane.line(0, 22, 0, 8, 17, 0, BLACK_CONCRETE);
        for (int x : new int[] {-17, -10}) crane.box(x, 10, 0, x, 15, 0, BLACK_CONCRETE);
        crane.box(-18, 6, -1, -9, 9, 1, RED_CONCRETE);
        var yard = b.turn(3);
        Material[] colors = {BLUE_CONCRETE, RED_CONCRETE, YELLOW_CONCRETE, CYAN_CONCRETE};
        for (int i = 0; i < 5; i++)
            for (int j = 0; j < 1 + (i * 3) % 4; j++) {
                var container = yard.at(-22 + 9 * i, 4 * j - 3, 31 + i % 3);
                container.box(0, 0, 0, 8, 3, 0, colors[(i + j) % 4]);
                for (int x = 0; x <= 8; x += 4) container.box(x, 0, -1, x, 3, -1, IRON_BLOCK);
            }
    }

    static void pagoda(Scenery b, int floors) {
        for (int i = 0; i < 4; i++)
            b.box(
                    -10 + i,
                    -4 + i,
                    -5 + i,
                    10 - i,
                    -4 + i,
                    4 - i,
                    i % 2 == 0 ? STONE_BRICKS : ANDESITE);
        for (int n = 0; n < floors; n++) {
            int r = 8 - n, y = 6 * n;
            for (int x = -r; x <= r; x++) {
                int lift = Math.abs(x) >= r - 1 ? 1 : 0;
                if (Math.abs(x) <= r - 2)
                    b.box(x, y, 0, x, y + 3, 0, x % 3 == 0 ? RED_NETHER_BRICKS : OCHRE_FROGLIGHT);
                b.box(x, y + 4 + lift, -2, x, y + 4 + lift, 2, POLISHED_BLACKSTONE);
                if (lift == 0) b.box(x, y + 5, -1, x, y + 5, 1, DARK_PRISMARINE);
                if (Math.abs(x) == r) b.put(x, y + 6, -2, GOLD_BLOCK);
            }
        }
        b.box(0, floors * 6, 0, 0, floors * 6 + 3, 0, GOLD_BLOCK);
    }

    private static void shrine(Scenery b) {
        headland(b.at(-8, -5, 33), 14, 6, TUFF, MOSS_BLOCK);
        headland(b.turn(1).at(0, -4, 32), 12, 5, TUFF, MOSS_BLOCK);
        headland(b.turn(2).at(-1, -4, 35), 23, 5, TUFF, MOSS_BLOCK);
        ridge(b, 28, 246, 43, STONE, MOSS_BLOCK);
        pagoda(b.at(-8, 0, 33), 4);
        var gate = b.turn(1);
        for (int x : new int[] {-5, 5}) {
            gate.box(x - 1, -4, 31, x + 1, 13, 32, RED_CONCRETE);
            gate.box(x - 1, -3, 30, x + 1, 1, 30, POLISHED_BLACKSTONE);
        }
        gate.box(-9, 10, 31, 9, 11, 32, RED_CONCRETE);
        gate.box(-11, 14, 30, 11, 15, 33, POLISHED_BLACKSTONE);
        gate.at(0, 10, 41).shell(7, 7, 2, OCHRE_FROGLIGHT);
        for (int i = 0; i < 4; i++)
            tree(
                    b.turn(2).at(-19 + i * 12, -3, 33 + i % 2 * 4),
                    8 + i * 2,
                    CHERRY_LOG,
                    i % 2 == 0 ? PINK_WOOL : WHITE_WOOL);
        var cliffs = b.turn(3);
        for (int x : new int[] {-18, -9, 11}) {
            int h = x == 11 ? 18 : x == -18 ? 12 : 7;
            cliffs.at(x, 0, 36).shell(5, h, 6, TUFF);
            tree(cliffs.at(x, h - 1, 36), 6, SPRUCE_LOG, MOSS_BLOCK);
        }
        bridge(cliffs.at(-9, 11, 32), 20, 5, RED_NETHER_BRICKS);
    }

    static void satellite(Scenery s) {
        s.box(-2, -2, -2, 2, 2, 2, IRON_BLOCK);
        s.put(0, 0, -3, SEA_LANTERN);
        for (int sign : new int[] {-1, 1})
            for (int x = 3; x <= 13; x++) {
                int y = sign * x / 3;
                for (int j = -2; j <= 2; j++)
                    s.put(
                            x * sign,
                            y + j,
                            0,
                            x % 5 == 3 || Math.abs(j) == 2 ? LIGHT_BLUE_CONCRETE : BLUE_TERRACOTTA);
            }
    }

    private static void spaceport(Scenery b) {
        planet(b.at(-6, 12, 43), 10, BLUE_TERRACOTTA, LIGHT_BLUE_CONCRETE);
        satellite(b.turn(1).at(4, 12, 35));
        var portal = b.turn(2).at(0, 7, 33);
        for (int r = 10; r <= 12; r++) ring(portal, r, r, 0, r == 11 ? SEA_LANTERN : CYAN_CONCRETE);
        ring(portal.at(0, 0, 5), 8, 8, 0, PURPLE_CONCRETE);
        var field = b.turn(3);
        for (int i = 0; i < 10; i++) {
            int r = 1 + i % 4;
            var rock = field.at(-24 + i * 5, -2 + (i * 11) % 23, 32 + (i * 7) % 9);
            rock.shell(r, r + 1, r, i % 2 == 0 ? TUFF : DEEPSLATE);
            rock.put(0, 1, -r, AMETHYST_BLOCK);
        }
    }
}
