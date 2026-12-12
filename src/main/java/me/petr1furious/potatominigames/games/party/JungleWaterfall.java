package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;

/** North-east corner of Snake. Local negative Z faces the players. */
final class JungleWaterfall {
    private static final int X = 21, Z = -35;
    private static final int SOURCE = 16, SHELF = 5, POOL = -3;

    private JungleWaterfall() {}

    static void draw(Scenery scene) {
        var b = scene.at(X, 0, Z).turn(2);
        // Only build the exposed faces of the overlapping rock formations.
        for (int x = -13; x <= 12; x++)
            for (int z = -10; z <= 10; z++) {
                int top = terrain(x, z);
                if (top < -5) continue;
                int low =
                        Math.min(
                                Math.min(terrain(x - 1, z), terrain(x + 1, z)),
                                Math.min(terrain(x, z - 1), terrain(x, z + 1)));
                int bottom = Math.max(-7, Math.min(top - 2, low));
                for (int y = bottom; y <= top; y++) {
                    int layer = Math.floorMod(y + x / 3 + z / 4, 8);
                    Material stone = layer < 2 ? MOSSY_COBBLESTONE : layer < 5 ? TUFF : ANDESITE;
                    b.put(x, y, z, y == top ? MOSS_BLOCK : y == top - 1 ? ROOTED_DIRT : stone);
                }
            }

        // The stream rounds the crest, fans out across the shelf and splits at a rock.
        for (int x = -4; x <= 0; x++) {
            int lip = upperLip(x);
            for (int z = lip + 1; z <= 6; z++) stream(b, x, SOURCE, z);
            chute(b, x, lip, SOURCE, SHELF);
        }
        for (int x = -6; x <= 5; x++) {
            int end = x >= -4 && x <= 0 ? upperLip(x) - 1 : -1;
            for (int z = -3; z <= end; z++) stream(b, x, SHELF, z);
            if (x >= -1 && x <= 1 || x == 5) continue;
            int lip = lowerLip(x);
            for (int z = lip + 1; z < -3; z++) stream(b, x, SHELF, z);
            chute(b, x, lip, SHELF, POOL);
        }
        for (int x = -9; x <= 8; x++)
            for (int z = -9; z <= -5; z++)
                if (lagoon(x, z) && z < lowerLip(x)) stream(b, x, POOL, z);

        // Broken crests of foam at the three plunge pools.
        for (int x : new int[] {-4, -2, -1, 0}) foam(b.at(x, SHELF, -1));
        for (int x : new int[] {-6, -5, -3, 2, 4}) foam(b.at(x, POOL, lowerLip(x) - 1));
        b.at(0, SHELF, -4).shell(1, 2, 1, MOSSY_COBBLESTONE);
        b.put(0, SHELF + 2, -4, MOSS_BLOCK);
        b.put(-3, SHELF + 2, -1, LIGHT_BLUE_STAINED_GLASS);
        b.put(3, POOL + 2, -7, WHITE_STAINED_GLASS);
        b.put(-5, POOL + 2, -6, LIGHT_BLUE_STAINED_GLASS);
        b.put(-1, POOL, -6, TUFF);
        b.at(-1, POOL, -6).shell(2, 2, 1, TUFF);
        b.put(-1, POOL + 2, -6, MOSS_BLOCK);
        b.put(5, POOL, -8, MOSSY_COBBLESTONE);
        b.at(5, POOL, -8).shell(2, 1, 1, MOSSY_COBBLESTONE);
        palm(b.at(-7, terrain(-7, 4) + 1, 4), 7, -1);
        palm(b.at(8, terrain(8, 2) + 1, 2), 6, 1);
        for (int[] root :
                new int[][] {
                    {-10, 0, 6},
                    {-7, -1, 10},
                    {-6, 0, 4},
                    {3, 0, 6},
                    {6, -2, 7},
                    {8, -3, 6},
                    {-9, -5, 4},
                    {6, -6, 3}
                }) {
            int x = root[0], z = root[1], y = terrain(x, z);
            var bush = b.at(x, y, z);
            bush.shell(2, 1, 2, MOSS_BLOCK);
            bush.at(1, 1, 0).shell(1, 1, 1, GREEN_TERRACOTTA);
            for (int dx = -1; dx <= 1; dx += 2) {
                int length = root[2] + dx * 2;
                bush.box(dx, -length, -1, dx, 0, -1, dx < 0 ? MOSS_BLOCK : LIME_TERRACOTTA);
                if (length > 5) bush.put(dx, -length + 2, -1, SHROOMLIGHT);
                if (dx > 0 && x % 2 == 0) {
                    bush.put(0, 1, -1, x < 0 ? RED_WOOL : MAGENTA_WOOL);
                    bush.put(1, 1, -1, ORANGE_WOOL);
                }
            }
        }
    }

    private static void palm(Scenery b, int height, int lean) {
        for (int y = 0; y <= height; y++) {
            int x = lean * (y * 2 / height);
            b.put(x, y, 0, JUNGLE_LOG);
            if (y > 0 && x != lean * ((y - 1) * 2 / height)) b.put(x - lean, y, 0, JUNGLE_LOG);
        }
        var crown = b.at(lean * 2, height, 0);
        for (int i = 0; i < 7; i++) {
            double angle = 2 * Math.PI * i / 7 + .3 * lean;
            int length = 4 + i % 3;
            int lastX = 0, lastZ = 0;
            for (int n = 1; n <= length; n++) {
                int x = (int) Math.round(n * Math.cos(angle)),
                        z = (int) Math.round(n * Math.sin(angle));
                int y = n == length ? -1 : n == length - 1 ? 0 : n == 1 ? 1 : 2;
                Material leaf = i % 2 == 0 ? MOSS_BLOCK : GREEN_TERRACOTTA;
                crown.box(x, y - 1, z, x, y, z, leaf);
                if (x != lastX && z != lastZ) crown.put(lastX, y, z, leaf);
                lastX = x;
                lastZ = z;
            }
        }
        crown.put(0, 1, 0, MOSS_BLOCK);
        crown.put(0, -1, -1, BROWN_TERRACOTTA);
    }

    private static int upperLip(int x) {
        return x == -4 || x == 0 ? 1 : 0;
    }

    private static int lowerLip(int x) {
        if (x >= 3) return -6;
        return x == -6 || x == -2 ? -4 : -5;
    }

    private static boolean lagoon(int x, int z) {
        return (x + .5) * (x + .5) / 63 + (z + 7) * (z + 7) / 7.5 <= 1;
    }

    private static int terrain(int x, int z) {
        // Carve the channel before building the cliff faces, including the rock behind the water.
        if (x >= -4 && x <= 0 && z >= upperLip(x) && z <= 6)
            return z == upperLip(x) ? SHELF - 1 : SOURCE - 1;
        if (x >= -6 && x <= 5 && z >= -3 && z <= -1 || x >= -4 && x <= 0 && z == 0)
            return SHELF - 1;
        if ((x >= -6 && x <= -2 || x >= 2 && x <= 4) && z >= lowerLip(x) && z <= -4)
            return z == lowerLip(x) ? POOL - 1 : SHELF - 1;
        if (lagoon(x, z) && z < lowerLip(x)) return POOL - 1;
        double height =
                Math.max(
                        Math.max(peak(x + 7, z - 4, 6, 6, 21), peak(x - 4, z - 4, 7, 6, 17)),
                        Math.max(peak(x + 1, z - 6, 7, 4, 18), peak(x - 8, z, 5, 6, 11)));
        height = Math.max(height, Math.max(peak(x + 8, z + 2, 5, 5, 9), peak(x, z + 2, 9, 5, 6)));
        if (z <= -5 && z >= -10 && x >= -10 && x <= 9) height = Math.max(height, -3);
        return (int)
                Math.floor(
                        height
                                + .8 * Math.sin(1.3 * x + .6 * z)
                                + .65 * Math.cos(z * 1.7 - x * .4));
    }

    private static double peak(int x, int z, int rx, int rz, int height) {
        double r = x * x / (double) (rx * rx) + z * z / (double) (rz * rz);
        return height - (height + 6) * r * r;
    }

    private static void stream(Scenery b, int x, int y, int z) {
        b.put(x, y - 1, z, Math.floorMod(x + 2 * z, 5) == 0 ? SEA_LANTERN : PRISMARINE);
        b.put(x, y, z, WATER);
    }

    private static void chute(Scenery b, int x, int z, int top, int bottom) {
        for (int y = bottom; y <= top; y++) {
            if (y < top)
                b.put(
                        x,
                        y,
                        z + 1,
                        (x + y) % 7 == 0 ? SEA_LANTERN : x % 2 == 0 ? BLUE_ICE : PRISMARINE);
            b.put(x, y, z, WATER);
        }
    }

    private static void foam(Scenery b) {
        b.put(0, -1, 0, SEA_LANTERN);
        b.put(0, 1, 0, WHITE_STAINED_GLASS);
    }

    static boolean contains(int x, int y, int z) {
        return Math.abs(x - X) <= 9
                && y >= 80 + POOL
                && y <= 80 + SOURCE
                && z >= Z - 6
                && z <= Z + 9;
    }

    static void spray(World world) {
        splash(world, -4, POOL, lowerLip(-4));
        splash(world, 3, POOL, lowerLip(3));
        splash(world, -2, SHELF, 0);
    }

    private static void splash(World world, int x, int y, int z) {
        world.spawnParticle(
                Particle.SPLASH,
                X - x + .5,
                81.5 + y,
                Z - z + 1.5,
                10,
                1,
                .35,
                .5,
                .03,
                null,
                true);
    }
}
