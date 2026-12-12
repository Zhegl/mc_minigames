package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

import java.util.Random;

/** A panorama outside the lane shell, built using the same per-tick budget as the course. */
final class ParkourSky {
    private static final Material[] SILKS = {
        ORANGE_WOOL, CYAN_WOOL, RED_WOOL, MAGENTA_WOOL, BLUE_WOOL
    };

    static void draw(Scenery blocks, ParkourCourse course, int lanes, long seed) {
        Random r = new Random(seed);
        int width = lanes * ParkourCourse.PITCH;
        // Center each section behind its start, including mirrored courses.
        var start = course.island(0);
        var rear = blocks.at((int) start.centerX(), start.y(), start.z() - 8);
        for (int lane = 0; lane < lanes; lane++)
            grandstand(rear.at(lane * ParkourCourse.PITCH, 0, 0), r);
        // Follow local elevation even through long ice runs and vertical drops.
        for (int side : new int[] {-1, 1}) {
            for (int stage = 0; stage < course.stages(); stage++) {
                var a = course.island(stage);
                var b = course.island(stage + 1);
                int count = Math.max(1, (b.z() - a.z()) / 18);
                for (int i = 0; i < count; i++) {
                    double t = (i + .5) / count;
                    int z = a.z() + (int) ((b.z() - a.z()) * t);
                    int y = a.y() + (int) ((b.y() - a.y()) * t);
                    int x = (side < 0 ? -1 : width) + side * r.nextInt(10, 24);
                    landmark(blocks, x, y, z, r);
                }
            }
        }
        // Racers in the middle of a large field also see scenery straight ahead.
        for (int lane = 0; lane < lanes; lane++) {
            int x = lane * ParkourCourse.PITCH + ParkourCourse.WIDTH / 2;
            landmark(
                    blocks,
                    x,
                    course.island(course.stages()).y(),
                    course.end() + r.nextInt(12, 23),
                    r);
        }
    }

    private static void grandstand(Scenery b, Random r) {
        // Adjacent sections meet at the aisle. Keep the first row well behind the barrier.
        int half = ParkourCourse.PITCH / 2;
        for (int x = -half; x < half; x++) {
            boolean aisle = x == -half || Math.abs(x) == 5;
            b.box(x, -3, -1, x, -1, -1, DEEPSLATE_TILES);
            b.put(x, 0, -1, aisle ? OCHRE_FROGLIGHT : RED_CONCRETE);
            for (int row = 0; row < 3; row++) {
                int y = row * 2, z = -2 - row * 2;
                b.put(x, y - 1, z, DEEPSLATE_TILES);
                b.put(x, y, z, aisle ? ANDESITE : row == 1 ? CYAN_WOOL : BLUE_WOOL);
                b.put(x, y, z - 1, SPRUCE_PLANKS);
                if (!aisle && (x + row) % 2 == 0 && r.nextInt(5) != 0) {
                    b.put(x, y + 1, z - 1, SILKS[r.nextInt(SILKS.length)]);
                    b.put(x, y + 2, z - 1, r.nextBoolean() ? SMOOTH_SANDSTONE : TERRACOTTA);
                }
            }
            // Scalloped fabric awning with illuminated supports.
            int h = 9 - Math.abs(x) / 6;
            b.box(x, h, -8, x, h, -4, Math.floorMod(x, 4) < 2 ? RED_WOOL : WHITE_WOOL);
            b.put(x, h - 1, -4, aisle ? SEA_LANTERN : DARK_OAK_PLANKS);
            if (aisle) {
                b.box(x, 0, -8, x, h - 1, -8, DARK_OAK_LOG);
                b.line(x, h - 4, -8, x, h - 1, -5, SPRUCE_PLANKS);
            }
        }
    }

    private static void landmark(Scenery b, int x, int y, int z, Random r) {
        int height = Math.clamp(y + r.nextInt(-13, 10), 12, ParkourCourse.TOP - 18);
        var at = b.at(x, height, z).turn(r.nextInt(4));
        if (r.nextInt(3) == 0) balloon(at, SILKS[r.nextInt(SILKS.length)]);
        else island(at, r);
    }

    static void balloon(Scenery b, Material fabric) {
        b.box(-1, -5, -1, 1, -4, 1, SPRUCE_PLANKS);
        for (int sx : new int[] {-1, 1})
            for (int sz : new int[] {-1, 1}) b.box(sx, -3, sz, sx, -1, sz, DARK_OAK_FENCE);
        b.put(0, -2, 0, SHROOMLIGHT);
        int[] profile = {1, 2, 2, 3, 4, 4, 4, 4, 3, 2, 1};
        for (int y = 0; y < profile.length; y++) {
            int radius = profile[y];
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++) {
                    double d = Math.hypot(x, z);
                    if (d > radius + .35 || d < radius - .95 && y != 10) continue;
                    b.put(x, y, z, y == 3 || y == 8 || x == 0 || z == 0 ? WHITE_WOOL : fabric);
                }
        }
    }

    private static void island(Scenery b, Random r) {
        int radius = r.nextInt(3, 6);
        boolean cherry = r.nextBoolean();
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                double d = Math.hypot(x, z);
                if (d > radius + r.nextDouble(-.5, .5)) continue;
                int depth = 1 + (int) ((radius - d) * 1.4) + r.nextInt(2);
                b.put(x, 0, z, cherry ? MOSS_BLOCK : SNOW_BLOCK);
                b.put(x, -1, z, cherry ? ROOTED_DIRT : STONE);
                if (depth > 1) b.box(x, -depth, z, x, -2, z, depth > 4 ? TUFF : ANDESITE);
            }
        int h = r.nextInt(4, 8);
        b.box(0, 1, 0, 0, h, 0, cherry ? CHERRY_LOG : SPRUCE_LOG);
        if (cherry) {
            b.box(-2, h - 1, 0, 2, h - 1, 0, CHERRY_LOG);
            for (int x = -3; x <= 3; x++)
                for (int z = -3; z <= 3; z++) {
                    int d = x * x + z * z;
                    if (d > 11) continue;
                    b.box(
                            x,
                            h + (d < 5 ? 1 : 0),
                            z,
                            x,
                            h + (d < 5 ? 2 : 1),
                            z,
                            r.nextInt(4) == 0 ? WHITE_WOOL : PINK_WOOL);
                    if (d >= 8 && r.nextBoolean()) b.put(x, h - 1, z, PINK_WOOL);
                }
        } else {
            for (int y = 2; y <= h + 1; y++) {
                int width = y == h + 1 ? 0 : y % 2 == 0 && y < h ? 2 : 1;
                for (int x = -width; x <= width; x++)
                    for (int z = -width; z <= width; z++)
                        if (Math.abs(x) + Math.abs(z) <= width + 1)
                            b.put(x, y, z, width == 0 ? SNOW_BLOCK : GREEN_TERRACOTTA);
            }
        }
        b.put(1, 1, 1, OCHRE_FROGLIGHT);
    }
}
