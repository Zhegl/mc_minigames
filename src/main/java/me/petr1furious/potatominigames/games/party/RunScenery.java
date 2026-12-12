package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.Landmarks.*;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** All solid scenery is separated from the largest running layer by a wide void. */
final class RunScenery {
    static void draw(Scenery b, TntRunArena.Layout layout) {
        switch (layout) {
            case DISCS -> {
                crag(b.at(-8, -10, 40), 9, 14, DARK_PRISMARINE, PRISMARINE);
                crag(b.turn(2).at(-16, -5, 39), 8, 11, STONE, SMOOTH_SANDSTONE);
                sailingShip(b.at(-8, -6, 38));
                var island = b.turn(1).at(5, -5, 40);
                crag(island, 8, 12, SANDSTONE, SMOOTH_SANDSTONE);
                palm(island.at(2, 1, 0), 12);
                palm(island.at(-5, 1, -2), 8);
                var beacon = b.turn(2).at(-16, 0, 37);
                turret(beacon, 10, WHITE_CONCRETE, RED_CONCRETE);
                pennant(beacon.at(0, 20, 0), CYAN_WOOL);
                var sky = b.turn(3);
                for (int i = 0; i < 4; i++) {
                    int x = -18 + 11 * i;
                    var rock = sky.at(x, -2 + (i * 7) % 15, 39 + i % 2 * 3);
                    crag(rock, 4, 10, TUFF, MOSS_BLOCK);
                    if (i == 2) tree(rock, 7, OAK_LOG, MOSS_BLOCK);
                    else rock.box(0, -16, -4, 1, 0, -4, LIGHT_BLUE_STAINED_GLASS);
                }
            }
            case TURBINE -> {
                coast(b.at(0, -14, 0), 31, 46, DEEPSLATE, WAXED_CUT_COPPER, POLISHED_BLACKSTONE);
                for (int x : new int[] {-9, 11}) {
                    int axle = x < 0 ? 6 : -2;
                    b.box(x - 1, -14, 37, x + 1, axle, 38, DEEPSLATE_BRICKS);
                    b.box(x, axle, 35, x, axle, 37, IRON_BLOCK);
                }
                b.turn(2).box(3, -14, 41, 5, 4, 42, IRON_BLOCK);
                b.turn(2).box(3, 4, 39, 5, 4, 41, WAXED_CUT_COPPER);
                gear(b.at(-9, 6, 35), 11, WAXED_CUT_COPPER);
                gear(b.at(11, -2, 35), 7, IRON_BLOCK);
                var mill = b.turn(1);
                for (int i = 0; i < 4; i++) {
                    int h = 10 + (i * 9) % 13;
                    var stack = mill.at(-16 + i * 9, 0, 35 + 2 * (i % 2));
                    for (int y = -15; y < h; y++) {
                        Material tile =
                                y >= h - 2
                                        ? POLISHED_BLACKSTONE
                                        : y % 5 == 0 ? WAXED_CUT_COPPER : BRICKS;
                        stack.box(-2, y, 0, 2, y, 0, tile);
                        stack.box(-1, y, -1, 1, y, -1, tile);
                    }
                    stack.at(0, h + 2, 0).shell(2, 2, 2, LIGHT_GRAY_STAINED_GLASS);
                }
                var jet = b.turn(2).at(4, 4, 39);
                for (int r = 11; r <= 13; r++)
                    ring(jet, r, r, 0, r == 12 ? OCHRE_FROGLIGHT : POLISHED_DEEPSLATE);
                for (int i = 0; i < 7; i++) {
                    double a = i * 2 * Math.PI / 7;
                    for (int n = 1; n <= 10; n++) {
                        int x = (int) Math.round(n * Math.cos(a + n * .055)),
                                y = (int) Math.round(n * Math.sin(a + n * .055));
                        jet.box(
                                x - 1,
                                y - 1,
                                0,
                                x + 1,
                                y,
                                0,
                                n >= 9 ? YELLOW_CONCRETE : IRON_BLOCK);
                    }
                }
                airship(b.turn(3).at(-6, 14, 39), GRAY_WOOL, YELLOW_WOOL);
            }
            case HONEYCOMB -> {
                coast(b.at(0, -10, 0), 31, 49, TUFF, ROOTED_DIRT, MOSS_BLOCK);
                crag(b.at(-9, -7, 43), 9, 10, ROOTED_DIRT, MOSS_BLOCK);
                var nest = b.at(-9, 5, 43);
                nest.shell(10, 12, 10, HONEYCOMB_BLOCK);
                for (int y = -9; y <= 9; y += 4)
                    for (int x = -8; x <= 8; x++) {
                        int d = 100 - x * x - y * y * 100 / 144;
                        if (d >= 0) nest.put(x, y, -(int) Math.sqrt(d), YELLOW_TERRACOTTA);
                    }
                nest.at(0, -2, -10).shell(3, 3, 1, BROWN_CONCRETE);
                var grove = b.turn(1);
                for (int i = 0; i < 3; i++)
                    tree(grove.at(-21 + 17 * i, -9, 39), 16 + i * 4, OAK_LOG, MOSS_BLOCK);
                var bees = b.turn(2);
                bee(bees.at(-12, 10, 38));
                bee(bees.at(6, 1, 42));
                bee(bees.at(19, 16, 38));
                var meadow = b.turn(3);
                for (int i = 0; i < 5; i++) {
                    int height = 3 + i * 7 % 13;
                    var flower = meadow.at(-24 + 12 * i, height, 36 + (i % 2) * 5);
                    flower.line(-3, -10 - height, 1, 0, 0, 0, GREEN_CONCRETE);
                    for (int j = 0; j < 8; j++) {
                        double a = j * Math.PI / 4;
                        flower.at(
                                        (int) Math.round(4 * Math.cos(a)),
                                        (int) Math.round(4 * Math.sin(a)),
                                        0)
                                .shell(2, 2, 1, i % 2 == 0 ? WHITE_WOOL : PINK_WOOL);
                    }
                    flower.shell(3, 3, 1, YELLOW_CONCRETE);
                }
            }
        }
    }

    private static void bee(Scenery b) {
        b.shell(5, 3, 3, YELLOW_WOOL);
        for (int x : new int[] {-2, 1}) {
            b.box(x, -2, -3, x, 2, -3, BROWN_WOOL);
            b.box(x, 3, -2, x, 3, 2, BROWN_WOOL);
        }
        b.box(3, 0, -2, 4, 1, -2, BLACK_CONCRETE);
        b.at(-2, 5, -1).shell(3, 2, 1, WHITE_STAINED_GLASS);
        b.at(2, 5, 1).shell(2, 2, 1, WHITE_STAINED_GLASS);
    }
}
