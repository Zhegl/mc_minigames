package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.Landmarks.*;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** One continuous skyline outside the entire grid. Heights follow this round's actual drop. */
final class DropTowerSky {
    static void draw(Scenery b, DropTowerCourse course, int racers) {
        int east = 0, south = 0;
        for (int i = 0; i < racers; i++) {
            var lane = DropTowerCourse.Lane.at(i);
            east = Math.max(east, lane.x());
            south = Math.max(south, lane.z());
        }
        int top = course.pads().getFirst().floor();
        int bottom = course.pads().getLast().floor();
        int height = top - bottom;
        airship(b.at(east / 2 + 6, top - 4, south + 30), RED_WOOL, YELLOW_WOOL);
        ParkourSky.balloon(b.at(-30, top - 13, 3), CYAN_WOOL);
        ParkourSky.balloon(b.at(east + 26, top - 26, south - 8), ORANGE_WOOL);
        cloud(b.at(2, top - 14, -31));
        cloud(b.at(east + 10, top - 32, south + 29));

        // A hanging garden, with glass waterfalls that never flow onto the course.
        garden(b.at(east + 31, top - height / 3, 6), 7, 28);
        garden(b.at(-32, top - height / 2, south + 7), 6, 19);
        garden(b.at(east / 2 - 9, top - height * 3 / 5, -27), 5, 14);
        var keep = b.at(east / 2 + 3, top - height * 2 / 3, south + 31);
        crag(keep, 8, 12, STONE, MOSS_BLOCK);
        turret(keep, 16, STONE_BRICKS, OXIDIZED_COPPER);
        bridge(keep.at(4, 1, 0), 16, 3, SPRUCE_PLANKS);
        crag(keep.at(21, 0, 0), 4, 8, ANDESITE, MOSS_BLOCK);

        // Crystal spires rise from below the finish. Thin satellite formations break up long views.
        planet(b.at(east - 6, bottom + 9, -36), 8, BLUE_TERRACOTTA, SEA_LANTERN);
        for (int i = 0; i < 10; i++) {
            int y = bottom - 5 + (i * 13) % 23;
            var s =
                    i % 2 == 0
                            ? b.at(-28 - i % 4, y, -13 + i * (south + 28) / 10)
                            : b.at(-14 + i * (east + 26) / 10, y, south + 29 + i % 3);
            crystal(s, 10 + i % 4 * 4, i % 3 == 1 ? CYAN_STAINED_GLASS : PURPLE_STAINED_GLASS);
        }
        // Keep an object in view between landmarks even on courses with long vertical drops.
        for (int i = 0, y = top - 21; y > bottom; i++, y -= 21) {
            int z = (i * 29) % (south + 36) - 18;
            var drift = b.at(i % 2 == 0 ? east + 34 : -32, y, z);
            if (y < bottom + height / 4) {
                crystal(drift, 11, LIGHT_BLUE_STAINED_GLASS);
            } else {
                cloud(drift);
            }
        }
    }

    private static void cloud(Scenery b) {
        b.shell(9, 1, 4, WHITE_STAINED_GLASS);
        b.at(-2, 1, 0).shell(4, 2, 3, WHITE_WOOL);
        b.at(3, 1, 0).shell(3, 1, 2, WHITE_WOOL);
    }

    private static void garden(Scenery b, int r, int length) {
        crag(b, r, 12, STONE, MOSS_BLOCK);
        tree(b.at(-2, 1, 1), 9, DARK_OAK_LOG, PINK_WOOL);
        tree(b.at(2, 1, -2), 5, OAK_LOG, LIME_TERRACOTTA);
        for (int x = -1; x <= 1; x++) {
            int end = -length + x * 4;
            b.line(x, 0, 0, x, 0, r + 1, LIGHT_BLUE_STAINED_GLASS);
            b.line(
                    x,
                    0,
                    r + 1,
                    x,
                    end,
                    r + 1,
                    x == 0 ? CYAN_STAINED_GLASS : LIGHT_BLUE_STAINED_GLASS);
            b.put(x, end - 2, r + 1, SEA_LANTERN);
        }
    }

    private static void crystal(Scenery b, int h, Material glass) {
        for (int y = -6; y <= h; y++) {
            int r = (int) (3 * Math.min(1., Math.min((y + 6) / 6., (h - y) / 6.)));
            int x = y / 4;
            for (int i = -r; i <= r; i++)
                for (int j = -r; j <= r; j++)
                    if (Math.abs(i) + Math.abs(j) == r) b.put(x + i, y, j, glass);
            if (r > 0) b.put(x, y, 0, y % 5 == 0 ? SEA_LANTERN : AMETHYST_BLOCK);
        }
    }
}
