package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.Landmarks.*;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** Static scenery outside the play areas, built just once per session. */
final class PartyLandscapes {
    private static final Material[] SPECTRUM = {
        PINK_WOOL, ORANGE_WOOL, YELLOW_WOOL, LIME_WOOL, CYAN_WOOL, BLUE_WOOL, PURPLE_WOOL
    };

    static void festival(Scenery b) {
        // An open-air music stage. Use wool and light, not materials in the playable palette.
        var stage = b.at(0, 0, 29);
        // Scalloped sound stage, with two stepped risers for the speakers.
        for (int x = -22; x <= 22; x++) {
            int edge = 23 + x * x / 160;
            int bottom = -12 + Math.abs(x) / 5;
            b.box(x, -5, edge, x, -5, 32, POLISHED_BLACKSTONE);
            b.box(x, bottom, edge, x, -6, edge, DEEPSLATE_TILES);
            b.put(x, -6, edge, x % 5 == 0 ? SEA_LANTERN : SPECTRUM[(x + 22) / 7]);
            if (x % 4 == 0) b.box(x, bottom, edge - 1, x, -6, edge - 1, POLISHED_BLACKSTONE);
        }
        for (int side : new int[] {-1, 1}) {
            var stand = b.at(side * 16, -4, 25);
            stand.box(-5, 0, -1, 5, 0, 5, POLISHED_BLACKSTONE);
            stand.box(-5, -1, -1, 5, -1, 3, CYAN_WOOL);
            stand.box(-5, -2, -1, 5, -2, 3, DEEPSLATE_TILES);
            stand.box(-5, 0, -2, 5, 0, -2, SEA_LANTERN);
        }
        for (int x = -18; x <= 18; x++) {
            int height = 6 + (int) Math.round(5 * Math.sin(.53 * x) + 3 * Math.cos(.8 * x));
            stage.box(x, -8, 0, x, 0, 1, POLISHED_BLACKSTONE);
            for (int y = 1; y <= height; y++)
                stage.put(x, y, 0, y % 4 == 0 ? SEA_LANTERN : SPECTRUM[(x + 18) / 6]);
        }
        for (int x : new int[] {-16, 16}) {
            var speaker = stage.at(x, 0, -4);
            speaker.box(-4, -3, 0, 4, 16, 1, BLACK_WOOL);
            for (int y : new int[] {2, 11}) {
                for (int u = -3; u <= 3; u++)
                    for (int v = -3; v <= 3; v++) {
                        int d = u * u + v * v;
                        if (d <= 12)
                            speaker.put(
                                    u,
                                    y + v,
                                    -1,
                                    d <= 2
                                            ? PEARLESCENT_FROGLIGHT
                                            : d >= 8 ? CYAN_WOOL : GRAY_WOOL);
                    }
            }
        }
        stage.box(-5, 13, -1, -4, 22, -1, YELLOW_WOOL);
        stage.box(4, 15, -1, 5, 24, -1, YELLOW_WOOL);
        stage.line(-5, 22, -1, 5, 24, -1, YELLOW_WOOL);
        stage.line(-5, 21, -1, 5, 23, -1, YELLOW_WOOL);
        stage.at(-6, 13, -1).shell(3, 2, 1, OCHRE_FROGLIGHT);
        stage.at(3, 15, -1).shell(3, 2, 1, OCHRE_FROGLIGHT);
        var arch = b.turn(1).at(-4, -4, 30);
        for (int j = 0; j < 7; j++)
            for (int t = 0; t <= 110; t++) {
                double a = t * Math.PI / 110;
                int x = (int) Math.round((14 + j) * Math.cos(a)),
                        y = (int) Math.round((14 + j) * Math.sin(a));
                arch.put(x, y, 0, SPECTRUM[j]);
            }
        for (int x : new int[] {-19, 16}) arch.at(x, 1, 0).shell(7, 3, 4, WHITE_WOOL);
        var sky = b.turn(2);
        for (int i = 0; i < 5; i++)
            ParkourSky.balloon(sky.at(i * 11 - 21, 4 + i * 7 % 16, 29 + i % 2 * 5), SPECTRUM[i]);
        var dance = b.turn(3);
        for (int x = -22; x <= 22; x++) {
            int z = 26 + x * x / 60;
            int h = 9 + x * x / 45;
            dance.put(x, h, z, DARK_OAK_WOOD);
            if (x % 3 == 0) dance.box(x, h - 3, z, x, h - 1, z, SPECTRUM[(x + 22) % 7]);
            if (x % 6 == 0) dance.put(x, h - 4, z, OCHRE_FROGLIGHT);
            if (Math.abs(x) == 22) dance.box(x, -6, z, x, h, z, POLISHED_BLACKSTONE);
        }
        for (int x : new int[] {-22, 22}) {
            var plinth = dance.at(x, -7, 34);
            crag(plinth, x < 0 ? 8 : 6, 12, POLISHED_BLACKSTONE, CYAN_WOOL);
            plinth.box(-2, 1, -2, 2, 1, 2, DEEPSLATE_TILES);
            for (int dx : new int[] {-2, 2})
                plinth.box(dx, 2, -2, dx, 4, -2, PEARLESCENT_FROGLIGHT);
        }
        for (int x : new int[] {-22, 22}) {
            dance.box(x, 17, 34, x, 29, 34, POLISHED_BLACKSTONE);
            dance.line(x, 29, 34, -5, 26, 34, IRON_BLOCK);
        }
        dance.box(-5, 24, 34, -5, 26, 34, POLISHED_BLACKSTONE);
        dance.at(-5, 18, 34).shell(6, 6, 6, IRON_BLOCK);
        for (int i = 0; i < 14; i++) dance.put(-10 + i % 11, 16 + i * 7 % 6, 28, SEA_LANTERN);
    }

    static void foundry(Scenery b) {
        // The rain volume stays completely open. Iron ribs surround a glowing furnace mouth.
        coast(b.at(0, -8, 0), 26, 44, DEEPSLATE, WAXED_CUT_COPPER, POLISHED_BLACKSTONE);
        var furnace = b.at(-4, 0, 35);
        for (int x = -16; x <= 16; x++) {
            int width = Math.abs(x), top = 19 - width / 2;
            furnace.box(x, -9, 0, x, top, 0, DEEPSLATE_BRICKS);
            if (width <= 8) {
                int arch = 11 - width * width / 8;
                furnace.box(x, -4, -1, x, arch, -1, width % 3 == 0 ? SHROOMLIGHT : ORANGE_CONCRETE);
                furnace.box(x, arch + 1, -1, x, arch + 2, -1, POLISHED_BLACKSTONE);
                if (x % 3 == 0) furnace.box(x, -4, -2, x, arch, -2, IRON_BLOCK);
            }
            if (width == 11 || width == 15)
                furnace.box(x, -9, -1, x, top + 3, -1, WAXED_CUT_COPPER);
            furnace.put(x, top, 0, IRON_BLOCK);
        }
        var press = b.turn(1).at(2, 0, 34);
        press.box(-15, 22, 0, 15, 24, 2, POLISHED_DEEPSLATE);
        for (int x : new int[] {-14, 14}) press.box(x - 1, -10, 0, x + 1, 22, 2, IRON_BLOCK);
        press.box(-2, 16, 0, 2, 22, 2, WAXED_CUT_COPPER);
        press.box(-8, 11, -1, 8, 15, 3, POLISHED_BLACKSTONE);
        press.box(-6, 10, -1, 6, 10, 3, IRON_BLOCK);
        press.box(-9, 1, -2, 9, 3, 3, POLISHED_DEEPSLATE);
        press.box(-4, -8, -1, 4, 0, 2, DEEPSLATE_TILES);
        press.box(-5, 4, -1, 5, 5, 1, SHROOMLIGHT);
        var gears = b.turn(2);
        for (int x : new int[] {-12, 6, 18}) {
            int axle = x == -12 ? 3 : x == 6 ? 13 : 1;
            gears.box(x - 1, -8, 37, x + 1, axle, 38, DEEPSLATE_BRICKS);
            gears.box(x, axle, 34, x, axle, 37, IRON_BLOCK);
        }
        gear(gears.at(-12, 3, 34), 10, WAXED_CUT_COPPER);
        gear(gears.at(6, 13, 35), 8, IRON_BLOCK);
        gear(gears.at(18, 1, 33), 6, WAXED_OXIDIZED_CUT_COPPER);
        var pipes = b.turn(3);
        for (int i = 0; i < 6; i++) {
            int x = i * 8 - 20, h = 9 + i * 11 % 19;
            for (int y = -9; y < h; y++) {
                Material m = y % 6 == 0 ? WAXED_CUT_COPPER : BRICKS;
                pipes.box(x - 2, y, 34, x + 2, y, 34, m);
                pipes.box(x - 1, y, 33, x + 1, y, 33, m);
            }
            pipes.at(x, h + 3, 34).shell(3, 3, 3, GRAY_STAINED_GLASS);
            pipes.at(x + 3, h + 9, 35).shell(4, 3, 3, LIGHT_GRAY_STAINED_GLASS);
        }
    }

    static void village(Scenery b) {
        coast(b.at(0, -5, 0), 22, 44, TUFF, ROOTED_DIRT, MOSS_BLOCK);
        // Terraced wheat rows lead up to the barn.
        for (int x = -14; x <= 9; x++) {
            int front = 24 + (int) Math.round(Math.cos(.4 * x));
            if (x >= -5 && x <= -1) {
                b.box(x, -4, front, x, -4, 28, PACKED_MUD);
            } else {
                b.box(x, -4, front, x, -4, 28, x % 4 == 0 ? PRISMARINE : HAY_BLOCK);
                if (x % 3 == 1) b.put(x, -3, 27, MELON);
            }
            b.box(x, -7, front, x, -5, 28, ROOTED_DIRT);
        }
        BattleHorizon.ridge(b, -30, 272, 39, TUFF, MOSS_BLOCK);
        var barn = b.at(-3, -2, 29);
        for (int x = -11; x <= 11; x++) {
            int h = 15 - Math.abs(x) * 2 / 3;
            barn.box(x, -4, 0, x, h, 1, x % 5 == 0 ? STRIPPED_SPRUCE_WOOD : RED_TERRACOTTA);
            barn.box(x, h, -2, x, h, 4, DARK_OAK_PLANKS);
            if (Math.abs(x) <= 4) barn.box(x, 0, -1, x, 8, -1, SPRUCE_PLANKS);
            if (Math.abs(x) >= 6 && Math.abs(x) <= 8) barn.box(x, 4, -1, x, 6, -1, OCHRE_FROGLIGHT);
        }
        barn.line(-4, 0, -2, 4, 8, -2, WHITE_WOOL);
        barn.line(4, 0, -2, -4, 8, -2, WHITE_WOOL);
        barn.box(-2, 10, -1, 2, 12, -1, OCHRE_FROGLIGHT);
        var orchard = b.turn(1);
        for (int i = 0; i < 5; i++) {
            var tree = orchard.at(i * 10 - 19, -4, 30 + i % 2 * 5);
            int h = 9 + i * 7 % 5;
            tree(tree, h, OAK_LOG, MOSS_BLOCK);
            for (int x = -3; x <= 3; x += 3) tree.put(x, h + 1, -3, RED_WOOL);
        }
        var market = b.turn(2);
        for (int i = 0; i < 4; i++) {
            var stall = market.at(i * 10 - 15, 0, 30 + i % 2 * 3);
            for (int x = -4; x <= 4; x++) {
                stall.box(x, -5, 0, x, 1, 1, SPRUCE_PLANKS);
                stall.box(x, 6, -2, x, 6, 2, x % 2 == 0 ? WHITE_WOOL : SPECTRUM[i]);
                stall.put(x, 5, -2, x % 2 == 0 ? WHITE_WOOL : SPECTRUM[i]);
                if (Math.abs(x) == 4) stall.box(x, 2, 0, x, 5, 0, DARK_OAK_FENCE);
                else stall.put(x, 2, 0, i % 2 == 0 ? MELON : HAY_BLOCK);
            }
        }
        var river = b.turn(3);
        for (int x = -22; x <= 22; x++) {
            int z = 29 + (int) Math.round(3 * Math.sin(x * .16));
            river.box(x, -4, z, x, -4, z + 6, PRISMARINE);
            river.box(x, -7, z + 7, x, -3, z + 7, MOSS_BLOCK);
        }
        bridge(river.at(-16, 5, 28), 29, 4, OAK_PLANKS);
        for (int x : new int[] {-16, 13}) river.box(x - 1, -7, 28, x + 1, 5, 30, STONE_BRICKS);
        turret(river.at(15, -3, 37), 16, STONE_BRICKS, BRICKS);
    }

    static void sumo(Scenery b) {
        coast(b.at(0, -4, 0), 22, 46, TUFF, ANDESITE, MOSS_BLOCK);
        // Stone approach rising to the torii and paired lanterns on its banks.
        for (int i = 0; i < 6; i++) b.box(-6, -6, 24 + i, 6, -4 + i / 2, 24 + i, STONE_BRICKS);
        for (int x : new int[] {-12, -8, 8, 12}) {
            int z = Math.abs(x) == 8 ? 26 : 30;
            b.box(x, -5, z, x, -1, z, POLISHED_ANDESITE);
            b.put(x, 0, z, OCHRE_FROGLIGHT);
            b.box(x - 1, 1, z - 1, x + 1, 1, z + 1, DEEPSLATE_TILES);
        }
        BattleHorizon.ridge(b, 10, 255, 38, TUFF, MOSS_BLOCK);
        var gate = b.at(0, 0, 31);
        for (int x : new int[] {-8, 8}) {
            gate.box(x - 1, -7, 0, x + 1, 15, 2, RED_CONCRETE);
            gate.box(x - 1, -6, -1, x + 1, 1, 3, POLISHED_BLACKSTONE);
            gate.box(x - 1, 9, -1, x + 1, 11, -1, GOLD_BLOCK);
        }
        gate.box(-12, 10, 0, 12, 11, 2, RED_NETHER_BRICKS);
        for (int x = -15; x <= 15; x++) {
            int y = 15 + x * x / 80;
            gate.box(x, y, -1, x, y + 1, 3, POLISHED_BLACKSTONE);
            gate.put(x, y - 1, 0, RED_CONCRETE);
        }
        gate.at(-2, 8, 12).shell(8, 8, 2, ORANGE_WOOL);
        BattleHorizon.pagoda(b.turn(1).at(-5, 0, 31), 4);
        var grove = b.turn(2);
        for (int i = 0; i < 4; i++)
            tree(
                    grove.at(-19 + i * 12, -3, 30 + i % 2 * 4),
                    10 + i * 7 % 8,
                    CHERRY_LOG,
                    i == 1 ? WHITE_WOOL : PINK_WOOL);
        var peaks = b.turn(3);
        for (int i = 0; i < 3; i++) {
            int h = i == 1 ? 24 : 14;
            var peak = peaks.at(-18 + i * 17, 0, i == 1 ? 41 : 33);
            for (int x = -12; x <= 12; x++) {
                int y = h - Math.abs(x) * h / 14;
                peak.box(x, -7, 0, x, y, 0, BLUE_TERRACOTTA);
                peak.box(x, y - 2 - Math.abs(x % 4), -1, x, y, -1, SNOW_BLOCK);
            }
        }
    }
}
