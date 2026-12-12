package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** Studio coordinates are relative to the middle of the build grid, not its changing origin. */
enum MemoryStudio {
    ARCHIVE,
    OBSERVATORY;

    Material floor(int x, int z) {
        int r = Math.max(Math.abs(x), Math.abs(z));
        if (x == 0 || z == 0) return SMOOTH_QUARTZ;
        if (r == 6) return this == ARCHIVE ? DARK_OAK_PLANKS : POLISHED_BLACKSTONE;
        if (r == 5 && Math.abs(x) == Math.abs(z))
            return this == ARCHIVE ? OCHRE_FROGLIGHT : SEA_LANTERN;
        if (r == 5) return this == ARCHIVE ? STRIPPED_SPRUCE_WOOD : DARK_PRISMARINE;
        return SMOOTH_QUARTZ;
    }

    Material screen(int x, int y, int z) {
        int u = Math.min(Math.abs(x), Math.abs(z));
        if (y >= 2 && y <= 7 && u <= 4) {
            if (this == ARCHIVE) {
                if (z == -6) return (x + 5) % 3 == 0 ? STRIPPED_DARK_OAK_WOOD : BOOKSHELF;
                if (x == 6) return y == 6 ? GOLD_BLOCK : y < 4 ? BOOKSHELF : RED_TERRACOTTA;
                if (x == -6) {
                    int d = z * z + (y - 5) * (y - 5);
                    return d <= 4 ? OCHRE_FROGLIGHT : d <= 9 ? DARK_OAK_PLANKS : BROWN_TERRACOTTA;
                }
            } else {
                if (x == 6) return y == 4 + z / 2 ? PEARLESCENT_FROGLIGHT : PURPLE_TERRACOTTA;
                if (x == -6)
                    return z * z + (y - 4) * (y - 4) <= 6 ? AMETHYST_BLOCK : BLUE_TERRACOTTA;
                if (z == -6) return (x * x + 3 * y) % 7 == 0 ? SEA_LANTERN : BLACK_CONCRETE;
            }
        }
        if (this == ARCHIVE) {
            if (u == 5 || y == 1 || y == 7) return DARK_OAK_PLANKS;
            if (u == 4 && y == 5) return OCHRE_FROGLIGHT;
            if (u >= 3 && y <= 6) return BOOKSHELF;
            return u == 0 && y == 6 ? GOLD_BLOCK : GREEN_TERRACOTTA;
        }
        if (u == 5 || y == 1 || y == 8) return POLISHED_BLACKSTONE;
        if (u == 0 && y == 6 || u == 3 && y == 4 || u == 4 && y == 7) return SEA_LANTERN;
        if (u + y == 7 && u < 4) return PURPLE_CONCRETE;
        return BLUE_TERRACOTTA;
    }

    void booth(Scenery b) {
        for (int i = 0; i < 4; i++) {
            var side = b.turn(i);
            side.box(-6, -1, 6, 5, -1, 6, this == ARCHIVE ? DARK_OAK_PLANKS : CYAN_CONCRETE);
            side.box(-6, 9, 6, 5, 9, 6, this == ARCHIVE ? SPRUCE_PLANKS : DARK_PRISMARINE);
            side.box(
                    6,
                    -3,
                    6,
                    6,
                    0,
                    6,
                    this == ARCHIVE ? STRIPPED_SPRUCE_WOOD : POLISHED_BLACKSTONE);
            if (i == 1) {
                side.box(-5, 10, 6, -4, 14, 6, this == ARCHIVE ? BRICKS : PURPUR_BLOCK);
                side.put(-5, 15, 6, OCHRE_FROGLIGHT);
                continue;
            }
            if (i == 2) continue;
            if (i == 3) {
                for (int x = -5; x <= 5; x++)
                    side.put(
                            x,
                            10 + (x + 5) / 3,
                            6,
                            this == ARCHIVE ? SPRUCE_PLANKS : AMETHYST_BLOCK);
                continue;
            }
            if (this == ARCHIVE) {
                side.box(-4, 10, 6, 4, 10, 6, DARK_OAK_PLANKS);
                side.box(-2, 11, 6, 2, 11, 6, BRICKS);
                side.put(0, 12, 6, GOLD_BLOCK);
            } else {
                for (int x = -5; x <= 5; x++)
                    side.put(x, 10 + (5 - Math.abs(x)) / 2, 6, x == 0 ? SEA_LANTERN : PURPUR_BLOCK);
                side.box(6, -5, 6, 6, -4, 6, AMETHYST_BLOCK);
            }
        }
    }

    void horizon(Scenery b, int distance) {
        if (this == ARCHIVE) {
            Landmarks.turret(b.at(-10, -4, distance), 22, BRICKS, DARK_OAK_PLANKS);
            Landmarks.airship(b.turn(1).at(4, 16, distance), GREEN_WOOL, YELLOW_WOOL);
            var walk = b.turn(2).at(-15, 12, distance);
            Landmarks.bridge(walk, 32, 6, SPRUCE_PLANKS);
            for (int x : new int[] {0, 32}) walk.box(x - 2, -20, 0, x + 2, 0, 2, BOOKSHELF);
            Landmarks.tree(b.turn(3).at(8, 0, distance), 16, OAK_LOG, MOSS_BLOCK);
        } else {
            Landmarks.planet(b.at(-6, 15, distance + 4), 8, PURPUR_BLOCK, PINK_WOOL);
            BattleHorizon.satellite(b.turn(2).at(4, 13, distance));
            Landmarks.ring(b.turn(1).at(-12, 11, distance), 12, 8, 4, SEA_LANTERN);
            for (int n = 0; n < 6; n++)
                b.turn(3)
                        .at(n * 7 - 20, n * 5 % 17, distance + n)
                        .shell(3, 3, 2, n % 2 == 0 ? AMETHYST_BLOCK : END_STONE);
        }
    }

    void dais(Scenery b) {
        for (int i = 0; i < 4; i++) {
            var side = b.turn(i);
            if (i == 1) {
                side.box(-5, 10, 6, -4, 14, 6, this == ARCHIVE ? BRICKS : PURPUR_BLOCK);
                side.put(-5, 15, 6, OCHRE_FROGLIGHT);
                continue;
            }
            if (i == 2) continue;
            if (i == 3) {
                for (int x = -5; x <= 5; x++)
                    side.put(
                            x,
                            10 + (x + 5) / 3,
                            6,
                            this == ARCHIVE ? SPRUCE_PLANKS : AMETHYST_BLOCK);
                continue;
            }
            if (this == ARCHIVE) {
                side.box(-4, -3, 4, 4, -3, 4, DARK_OAK_PLANKS);
                side.box(-3, -2, 3, 3, -1, 3, BOOKSHELF);
                side.box(-3, 0, 3, 3, 0, 3, SPRUCE_PLANKS);
                side.put(3, 1, 3, OCHRE_FROGLIGHT);
            } else {
                for (int x = -6; x <= 6; x++)
                    for (int y = -6; y <= 6; y++) {
                        int d = x * x + y * y;
                        if (d >= 29 && d <= 38 && y >= Math.abs(x))
                            side.put(x, 10 + y / 2, y, x == 0 ? SEA_LANTERN : AMETHYST_BLOCK);
                    }
                for (int j = 0; j <= 4; j++)
                    side.box(-1, -j, 1 + j, 1, -j, 1 + j, j == 4 ? SEA_LANTERN : DARK_PRISMARINE);
            }
        }
    }
}
