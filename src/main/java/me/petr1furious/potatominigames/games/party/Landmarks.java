package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** Local origins are at the foot of the subject. A viewer at negative Z sees the front. */
public final class Landmarks {
    private Landmarks() {}

    /** A hollow, terraced cliff around the void. Only the top and exposed faces need blocks. */
    static void coast(
            Scenery b, int clear, int outer, Material rock, Material band, Material surface) {
        int extent = outer + 3;
        int[][] heights = new int[2 * extent + 3][2 * extent + 3];
        for (int x = -extent; x <= extent; x++)
            for (int z = -extent; z <= extent; z++) {
                int square = Math.max(Math.abs(x), Math.abs(z));
                if (square < clear) continue;
                double a = Math.atan2(z, x), r = Math.hypot(x, z);
                double bay = 1.25 + 1.3 * Math.sin(3 * a) + Math.cos(7 * a) + .8 * Math.sin(13 * a);
                double inset =
                        Math.min(
                                square - clear - Math.clamp(bay, 0., clear == 22 ? 4. : 2.),
                                r - clear - 2 - 1.7 * Math.sin(5 * a) - 1.2 * Math.cos(9 * a));
                if (inset < 0 || r > outer + 1.6 * Math.sin(3 * a) + Math.cos(11 * a)) continue;
                // Low outcrops interrupt the grassy rim, leaving the building sites level.
                int rise = 0;
                if (surface == MOSS_BLOCK
                        && Math.min(Math.abs(x), Math.abs(z)) >= 8
                        && (r > outer - 6 || inset < 2))
                    rise =
                            (int)
                                    Math.max(
                                            0,
                                            1
                                                    + 1.8 * Math.sin(.44 * x + .2 * z)
                                                    + 1.35 * Math.cos(.6 * z - .13 * x));
                heights[x + extent + 1][z + extent + 1] = 9 + (int) Math.min(3, inset) + rise;
            }
        for (int x = -extent; x <= extent; x++)
            for (int z = -extent; z <= extent; z++) {
                int u = x + extent + 1, v = z + extent + 1, h = heights[u][v];
                if (h == 0) continue;
                int low =
                        Math.min(
                                Math.min(heights[u - 1][v], heights[u + 1][v]),
                                Math.min(heights[u][v - 1], heights[u][v + 1]));
                int seam = (int) Math.round(1.5 * Math.sin(x * .39 + z * .26));
                int base = low == 0 ? -Math.floorMod(7 * x + 11 * z, 4) + seam : low + 1;
                for (int y = base; y < h; y++)
                    b.put(x, y - 12, z, y >= h - 2 || y == 4 + seam ? band : rock);
                b.put(x, h - 12, z, surface);
                if (surface == MOSS_BLOCK && h >= 13 && Math.floorMod(7 * x + 3 * z, 9) == 0) {
                    b.put(x, h - 11, z, GREEN_TERRACOTTA);
                    b.put(x, h - 10, z, (x + z) % 2 == 0 ? WHITE_WOOL : YELLOW_WOOL);
                }
            }
    }

    public static void crag(Scenery b, int radius, int height, Material rock, Material turf) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                double r = Math.hypot(x, z) / radius;
                if (r > 1 + .08 * Math.sin(4 * x + z)) continue;
                int depth = (int) (height * (1 - r)) + Math.floorMod(x * 7 + z * 3, 3);
                b.put(x, 0, z, turf);
                b.put(x, -1, z, rock);
                if (depth > 1)
                    b.box(x, -depth, z, x, -2, z, depth > height * .7 ? POLISHED_BASALT : rock);
            }
    }

    static void tree(Scenery b, int height, Material wood, Material crown) {
        b.line(0, 0, 0, -1, height / 2, 0, wood);
        b.line(-1, height / 2, 0, 1, height, 0, wood);
        b.line(-1, height / 2, 0, -4, height - 1, 1, wood);
        b.line(0, height - 3, 0, 4, height - 2, -1, wood);
        b.at(-4, height, 1).shell(3, 2, 3, crown);
        b.at(4, height - 1, -1).shell(3, 2, 2, crown);
        b.at(0, height + 2, 0).shell(5, 2, 4, crown);
    }

    public static void palm(Scenery b, int h) {
        b.line(0, 0, 0, 1, h / 2, 0, STRIPPED_JUNGLE_WOOD);
        b.line(1, h / 2, 0, 3, h, 0, JUNGLE_LOG);
        for (int i = 0; i < 7; i++) {
            double a = i * 2 * Math.PI / 7;
            for (int n = 0; n <= 6; n++) {
                int x = 3 + (int) Math.round(n * Math.cos(a)),
                        z = (int) Math.round(n * Math.sin(a));
                int y = h + 2 - (n - 3) * (n - 3) / 3 + (i % 2);
                b.put(x, y, z, i % 2 == 0 ? MOSS_BLOCK : GREEN_CONCRETE);
                if (n < 5) b.put(x, y - 1, z, GREEN_TERRACOTTA);
            }
        }
        b.put(2, h - 1, -1, BROWN_TERRACOTTA);
    }

    static void pennant(Scenery b, Material color) {
        b.box(0, 0, 0, 0, 7, 0, DARK_OAK_FENCE);
        for (int x = 1; x <= 8; x++) {
            int z = (int) Math.round(Math.sin(x * .8));
            b.box(x, 3 + x / 4, z, x, 7 - x / 5, z, color);
            b.put(x, 7 - x / 5, z, YELLOW_WOOL);
        }
    }

    public static void turret(Scenery b, int h, Material brick, Material roof) {
        for (int y = -5; y < h; y++)
            for (int x = -3; x <= 3; x++)
                for (int z = -3; z <= 3; z++) {
                    int d = x * x + z * z;
                    if (d < 7 || d > 12) continue;
                    Material m = y % 6 == 0 ? POLISHED_ANDESITE : brick;
                    if ((x == 0 || z == 0) && Math.floorMod(y, 6) >= 3 && Math.floorMod(y, 6) <= 4)
                        m = OCHRE_FROGLIGHT;
                    b.put(x, y, z, m);
                }
        for (int y = 0; y <= 9; y++) {
            double radius = 4.6 - y * .48;
            for (int x = -5; x <= 5; x++)
                for (int z = -5; z <= 5; z++)
                    if (Math.abs(Math.hypot(x, z) - radius) < .62)
                        b.put(x, h + y, z, y == 0 ? POLISHED_BLACKSTONE : roof);
        }
        b.put(0, h + 10, 0, GOLD_BLOCK);
    }

    static void bridge(Scenery b, int length, int dip, Material deck) {
        for (int x = 0; x <= length; x++) {
            int y = (int) Math.round(4. * dip * x * (x - length) / (length * length));
            b.box(x, y, 0, x, y, 2, deck);
            for (int z : new int[] {0, 2}) {
                if (x % 4 == 0) b.box(x, y + 1, z, x, y + 3, z, SPRUCE_FENCE);
                b.put(x, y + 3, z, DARK_OAK_WOOD);
                if (x % 8 == 0) b.put(x, y - 1, z, OCHRE_FROGLIGHT);
            }
        }
    }

    static void ring(Scenery b, int rx, int ry, int tilt, Material m) {
        for (int i = 0; i < 240; i++) {
            double a = Math.PI * i / 120;
            int x = (int) Math.round(rx * Math.cos(a));
            int y = (int) Math.round(ry * Math.sin(a) + tilt * Math.cos(a));
            b.put(x, y, (int) Math.round(3 * Math.sin(a)), m);
        }
    }

    static void planet(Scenery b, int r, Material base, Material band) {
        b.shell(r, r, r, base);
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++) {
                int d = r * r - x * x - y * y;
                if (d >= 0 && Math.abs(y - x / 4 + 1) <= 1) b.put(x, y, -(int) Math.sqrt(d), band);
            }
        for (int i = 0; i < 280; i++) {
            double a = Math.PI * i / 140;
            int y = (int) Math.round(.55 * r * Math.cos(a) + 1.5 * Math.sin(a));
            for (int d = r + 2; d <= r + 4; d++)
                b.put(
                        (int) Math.round(d * Math.cos(a)),
                        y,
                        (int) Math.round(d * Math.sin(a)),
                        d == r + 3 ? GOLD_BLOCK : OCHRE_FROGLIGHT);
        }
    }

    public static void airship(Scenery b, Material body, Material fin) {
        b.shell(12, 5, 5, body);
        for (int x : new int[] {-7, 0, 7})
            for (int n = 0; n < 64; n++) {
                double a = n * Math.PI / 32;
                int r = x == 0 ? 5 : 4;
                b.put(x, (int) Math.round(r * Math.cos(a)), (int) Math.round(r * Math.sin(a)), fin);
            }
        for (int x = -5; x <= 5; x += 10) b.line(x, -3, -3, x / 2, -8, -1, DARK_OAK_FENCE);
        b.box(-4, -9, -1, 4, -8, 1, SPRUCE_PLANKS);
        b.box(-2, -10, 0, 2, -10, 0, DARK_OAK_PLANKS);
        for (int x = -3; x <= 3; x += 2) b.put(x, -8, -1, OCHRE_FROGLIGHT);
        for (int x = 8; x <= 13; x++) b.box(x, x - 14, 0, x, x - 6, 0, fin);
    }

    static void sailingShip(Scenery b) {
        for (int x = -13; x <= 13; x++) {
            int edge = Math.abs(x);
            int y = edge > 9 ? (edge - 8) / 2 : 0;
            int w = Math.min(3, (14 - edge) / 2);
            b.box(x, y - 4, -w / 2, x, y - 4, w / 2, DARK_OAK_WOOD);
            b.box(x, y - 3, -w, x, y, w, SPRUCE_PLANKS);
            b.put(x, y - 1, -w, edge % 3 == 0 ? OCHRE_FROGLIGHT : DARK_OAK_PLANKS);
        }
        for (int mast : new int[] {-5, 5}) {
            int h = mast < 0 ? 17 : 12;
            b.box(mast, 1, 0, mast, h, 0, DARK_OAK_WOOD);
            b.box(mast - 5, h - 1, 0, mast + 5, h - 1, 0, STRIPPED_SPRUCE_WOOD);
            for (int y = 3; y < h - 1; y++) {
                int w = y < 5 ? 3 : 4;
                int z = -1 - (int) Math.round(2 * Math.sin((y - 3) * Math.PI / (h - 4)));
                for (int dx = -w; dx <= w; dx++)
                    b.put(mast + dx, y, z, Math.abs(dx) == 4 ? RED_WOOL : WHITE_WOOL);
            }
        }
        pennant(b.at(-5, 16, 0), RED_WOOL);
    }

    static void gear(Scenery b, int radius, Material metal) {
        for (int x = -radius - 2; x <= radius + 2; x++)
            for (int y = -radius - 2; y <= radius + 2; y++) {
                double r = Math.hypot(x, y), a = Math.atan2(y, x);
                if (r <= radius + (Math.cos(12 * a) > .2 ? 2 : 0)
                        && (r >= radius - 1.7 || r < 2 || Math.abs(Math.sin(3 * a)) * r < 2))
                    b.box(x, y, 0, x, y, 1, r < 2 ? SHROOMLIGHT : metal);
            }
    }
}
