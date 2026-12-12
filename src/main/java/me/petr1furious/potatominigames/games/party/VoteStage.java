package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** The stages leave the whole walk from the neutral strip to each vote pad unobstructed. */
enum VoteStage {
    THEATRE,
    ARCADE;

    Material tile(int x, int z) {
        if (x == 0) return z % 3 == 0 ? SEA_LANTERN : SMOOTH_QUARTZ;
        if (this == THEATRE) return Math.abs(z) == 8 ? GOLD_BLOCK : SPRUCE_PLANKS;
        return Math.abs(x) == 2 || Math.abs(z) == 9 ? CYAN_TERRACOTTA : POLISHED_BLACKSTONE;
    }

    void build(Scenery b) {
        for (int sign : new int[] {-1, 1}) {
            Material color = sign < 0 ? RED_CONCRETE : BLUE_CONCRETE;
            var side = b.turn(sign > 0 ? 3 : 1);
            if (this == THEATRE) {
                // Scalloped curtains framing a backlit crown.
                for (int x = -10; x <= 10; x++) {
                    int length = 2 + (Math.abs(x) + 1) % 4;
                    side.box(x, 12 - length, 15, x, 12, 15, color);
                    side.put(x, 11 - length, 15, GOLD_BLOCK);
                    if (Math.abs(x) >= 7)
                        side.box(x, 0, 15, x, 10, 15, x % 2 == 0 ? color : BLACK_TERRACOTTA);
                }
                for (int x = -4; x <= 4; x++) {
                    int peak = sign < 0 ? 6 - Math.abs(x % 4) : 8 - Math.abs(x);
                    side.box(x, 3, 16, x, Math.max(4, peak), 16, GOLD_BLOCK);
                    if (x % 4 == 0) side.put(x, 7, 16, OCHRE_FROGLIGHT);
                }
            } else {
                for (int x = -10; x <= 10; x++) {
                    int height = 4 + Math.floorMod(31 * x * x + 11 * x, 8);
                    side.box(x, 0, 16, x, height, 16, BLACK_CONCRETE);
                    side.put(x, height + 1, 16, color);
                }
                String[] heart = {
                    " ##   ## ",
                    "#### ####",
                    "#########",
                    " ####### ",
                    "  #####  ",
                    "   ###   ",
                    "    #    "
                };
                for (int y = 0; y < heart.length; y++)
                    for (int x = -4; x <= 4; x++)
                        if (sign < 0
                                ? heart[y].charAt(x + 4) == '#'
                                : Math.abs(x) + Math.abs(y - 3) <= 3)
                            side.put(x, 10 - y, 15, x == -2 && y <= 1 ? SEA_LANTERN : color);
                for (int x : new int[] {-8, 8}) side.box(x, 2, 15, x, 8, 15, SEA_LANTERN);
            }
            for (int z : new int[] {-11, 11}) {
                b.box(
                        sign * 13,
                        0,
                        z,
                        sign * 13,
                        9,
                        z,
                        this == THEATRE ? QUARTZ_PILLAR : POLISHED_BLACKSTONE);
                b.box(sign * 13, 10, z, sign * 13, 11, z, color);
                b.box(sign * 12, 4, z, sign * 12, 8, z, color);
            }
        }
        if (this == THEATRE) {
            // Organ pipes above one scoreboard and a tiered audience opposite.
            for (int x = -11; x <= 11; x++) {
                int top = 10 + (int) (7 * Math.pow(Math.cos(x * .28), 2));
                b.box(x, 6, 14, x, top, 14, x % 2 == 0 ? GOLD_BLOCK : WAXED_CUT_COPPER);
                b.put(x, top - 1, 13, POLISHED_BLACKSTONE);
                for (int row = 0; row < 6; row++) {
                    int z = -14 - row - x * x / 30;
                    b.box(
                            x,
                            row - 1,
                            z,
                            x,
                            row + 1,
                            z,
                            row % 2 == 0 ? RED_NETHER_BRICKS : DARK_OAK_PLANKS);
                    if (x % 4 == 0) b.put(x, row + 2, z, OCHRE_FROGLIGHT);
                }
            }
            Landmarks.ring(b.at(0, 11, -18), 6, 5, 0, GOLD_BLOCK);
        } else {
            // An equalizer behind one board, and a luminous tunnel behind the other.
            for (int x = -12; x <= 12; x++) {
                int top = 9 + Math.floorMod(x * x + 3 * x, 7);
                b.box(x, 6, 14, x, top, 14, x % 2 == 0 ? CYAN_CONCRETE : PURPLE_CONCRETE);
                b.put(x, top + 1, 14, PEARLESCENT_FROGLIGHT);
            }
            for (int n = 0; n < 4; n++)
                Landmarks.ring(
                        b.at(0, 5, -16 - n * 4),
                        12 - n * 2,
                        10 - n * 2,
                        0,
                        n % 2 == 0 ? MAGENTA_CONCRETE : SEA_LANTERN);
        }
        scores(b, 0, 0);
    }

    // One lamp per vote. No updates during the hidden voting window.
    static void scores(Scenery b, int red, int blue) {
        for (int z : new int[] {-11, 11})
            for (int i = 1; i <= 12; i++) {
                b.put(-i, 5, z, i <= red ? OCHRE_FROGLIGHT : RED_TERRACOTTA);
                b.put(i, 5, z, i <= blue ? SEA_LANTERN : BLUE_TERRACOTTA);
            }
    }
}
