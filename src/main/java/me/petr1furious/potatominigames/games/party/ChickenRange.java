package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.ChickenGallery.Motion.*;

import static org.bukkit.Material.*;

import me.petr1furious.potatominigames.games.party.ChickenGallery.Motion;

import org.bukkit.Material;

/** Repeat the selected scene on every lane, including the order of the flights. */
enum ChickenRange {
    FARM(SPRUCE_PLANKS, DARK_OAK_LOG, PECK, HOP, GLIDE, RUSH, ZIGZAG, FLUTTER, CROSS, EIGHT, DIVE),
    CANYON(
            ACACIA_PLANKS,
            DARK_OAK_PLANKS,
            HOP,
            PECK,
            RUSH,
            GLIDE,
            DIVE,
            BOUNCE,
            EIGHT,
            ORBIT,
            ZIGZAG),
    AURORA(
            DARK_PRISMARINE,
            PRISMARINE_BRICKS,
            GLIDE,
            ORBIT,
            HOP,
            EIGHT,
            PECK,
            SPIRAL,
            DIVE,
            RUSH,
            CROSS),
    HARBOR(
            WARPED_PLANKS,
            STRIPPED_SPRUCE_LOG,
            ORBIT,
            GLIDE,
            PECK,
            HOP,
            CROSS,
            SWELL,
            ZIGZAG,
            DIVE,
            RUSH);
    private final Material deck, beam;
    private final Motion[] flights;

    ChickenRange(Material deck, Material beam, Motion... flights) {
        this.deck = deck;
        this.beam = beam;
        this.flights = flights;
    }

    Motion motion(int wave, int bird) {
        // The last wave mixes the three closing moves.
        return flights[wave - 1 - (wave == flights.length ? bird : 0)];
    }

    void build(Scenery b) {
        // Solid backstop and side walls. Relief and silhouettes grow outwards only.
        for (int z = -4; z <= 22; z++) {
            for (int x = -8; x <= 8; x++) {
                b.put(x, 0, z, z == 2 ? STRIPPED_BIRCH_WOOD : z < 2 ? deck : field(x, z));
                if (z == -4) b.box(x, 1, z, x, 2, z, beam);
                if (z == 22) b.box(x, 1, z, x, 7, z, wall(x + 10, 4));
            }
            for (int x : new int[] {-8, 8}) {
                int u = x < 0 ? z : z + 3;
                int high =
                        7
                                + switch (this) {
                                    case FARM -> u % 6 == 0 ? 2 : 0;
                                    case CANYON -> (int) (2 + 2 * Math.cos(u * .67));
                                    case AURORA -> Math.floorMod(u * 7, 5);
                                    case HARBOR -> u % 8 == 0 ? 4 : 0;
                                };
                for (int y = 1; y <= high; y++) b.put(x, y, z, wall(u, y));
                if (Math.floorMod(u, 6) == 0) b.put(x, 3, z, OCHRE_FROGLIGHT);
            }
        }
        b.put(0, 0, 0, SEA_LANTERN);
        switch (this) {
            case FARM -> farm(b);
            case CANYON -> canyon(b);
            case AURORA -> aurora(b);
            case HARBOR -> harbor(b);
        }
    }

    private Material field(int x, int z) {
        int bend = (int) Math.round(3 * Math.sin(.4 * z));
        int d = Math.abs(x - bend);
        return switch (this) {
            case FARM ->
                    d <= 1 ? DIRT : Math.floorMod(x * 3 + z, 8) < 2 ? GREEN_TERRACOTTA : MOSS_BLOCK;
            case CANYON ->
                    Math.abs(x + 2) == 1
                            ? POLISHED_ANDESITE
                            : z % 3 == 0 && Math.abs(x + 2) < 3
                                    ? SPRUCE_PLANKS
                                    : d <= 2 ? ORANGE_TERRACOTTA : RED_SANDSTONE;
            case AURORA -> d == 0 ? SEA_LANTERN : d < 3 ? CYAN_CONCRETE : BLUE_ICE;
            case HARBOR ->
                    Math.abs(x - 3) < 2
                            ? SPRUCE_PLANKS
                            : d == 2 ? LIGHT_BLUE_TERRACOTTA : CYAN_TERRACOTTA;
        };
    }

    private Material wall(int u, int y) {
        return switch (this) {
            case FARM ->
                    u % 6 == 0 || y == 1 || y == 6
                            ? beam
                            : y >= 7 ? MOSS_BLOCK : y <= 3 ? OAK_PLANKS : GREEN_TERRACOTTA;
            case CANYON ->
                    switch (y + (int) Math.round(Math.sin(u * .48))) {
                        case 1, 5, 9 -> YELLOW_TERRACOTTA;
                        case 2, 3, 7 -> RED_TERRACOTTA;
                        default -> ORANGE_TERRACOTTA;
                    };
            case AURORA ->
                    y <= 2
                            ? beam
                            : y > 6 ? PACKED_ICE : (u + y) % 5 == 0 ? BLUE_ICE : BLUE_TERRACOTTA;
            case HARBOR ->
                    u % 8 == 0 || y == 1
                            ? beam
                            : y == 4 ? STRIPPED_BIRCH_WOOD : y <= 3 ? deck : LIGHT_BLUE_TERRACOTTA;
        };
    }

    private static void farm(Scenery b) {
        var barn = b.at(-2, 0, 22);
        for (int x = -6; x <= 6; x++) {
            int roof = 13 - Math.abs(x);
            barn.line(x, 1, 0, x, roof - 1, 0, Math.abs(x) == 5 ? BIRCH_PLANKS : RED_TERRACOTTA);
            barn.box(x, roof, 0, x, roof + 1, 5, DARK_OAK_PLANKS);
            barn.put(x, roof, 0, WHITE_WOOL);
        }
        barn.box(-3, 1, 0, 3, 6, 0, STRIPPED_DARK_OAK_WOOD);
        barn.line(-3, 1, 0, 3, 6, 0, BIRCH_PLANKS);
        barn.line(3, 1, 0, -3, 6, 0, BIRCH_PLANKS);
        barn.box(-1, 9, 0, 1, 10, 0, HONEYCOMB_BLOCK);
        barn.put(0, 9, 0, SHROOMLIGHT);
        // Windmill with four cloth sails, offset behind the roof.
        var mill = b.at(5, 13, 24);
        mill.box(-1, -6, 1, 1, 1, 2, SMOOTH_SANDSTONE);
        for (int i : new int[] {-1, 1}) {
            mill.line(0, 0, 0, 4 * i, 2 * i, 0, SPRUCE_PLANKS);
            mill.line(2 * i, 0, 0, 4 * i, i, 0, WHITE_WOOL);
            mill.line(0, 0, 0, -2 * i, 4 * i, 0, SPRUCE_PLANKS);
            mill.line(0, 2 * i, 0, -i, 4 * i, 0, WHITE_WOOL);
        }
        mill.put(0, 0, 0, COPPER_BLOCK);
        for (int z : new int[] {6, 13, 19}) {
            b.box(8, 1, z, 8, 8, z, OAK_LOG);
            for (int i = -2; i <= 2; i++) {
                int spread = 3 - Math.abs(i);
                b.box(8, 9 + i, z - spread, 9, 9 + i, z + spread, GREEN_WOOL);
            }
            b.put(8, 8, z - 1, RED_CONCRETE);
            b.put(8, 9, z + 1, RED_CONCRETE);
            b.box(-8, 5, z, -8, 7, z + 2, HAY_BLOCK);
        }
    }

    private void canyon(Scenery b) {
        for (int x = -8; x <= 8; x++) {
            int h = x <= -5 ? 15 + (x & 1) : x <= 0 ? 10 : x <= 4 ? 8 : x < 7 ? 12 : 17;
            for (int y = 1; y <= h; y++) b.box(x, y, 22, x, y, 24, wall(x, y));
        }
        b.box(-5, 1, 22, 1, 5, 22, BLACK_TERRACOTTA);
        b.box(-4, 6, 22, 0, 6, 22, BLACK_TERRACOTTA);
        for (int x : new int[] {-6, 2}) {
            b.box(x, 1, 22, x, 7, 22, beam);
            b.put(x, 5, 22, SHROOMLIGHT);
        }
        b.box(-7, 7, 22, 3, 7, 22, beam);
        b.line(-6, 4, 22, -3, 7, 22, SPRUCE_LOG);
        b.line(2, 4, 22, -1, 7, 22, SPRUCE_LOG);
        b.at(2, 15, 27).shell(3, 3, 1, ORANGE_WOOL);
        b.at(2, 15, 26).shell(2, 2, 1, YELLOW_WOOL);
        for (int x : new int[] {-8, 8}) {
            var cactus = b.at(x, 9, x < 0 ? 8 : 17);
            cactus.box(0, -2, 0, 0, 5, 0, GREEN_CONCRETE);
            cactus.line(0, 1, 0, 0, 1, 2, GREEN_CONCRETE);
            cactus.line(0, 1, 2, 0, 3, 2, GREEN_CONCRETE);
            cactus.put(0, 6, 0, PINK_WOOL);
        }
    }

    private static void aurora(Scenery b) {
        for (int x = -8; x <= 8; x++) {
            int h = 8 + Math.floorMod(x * 7, 5);
            b.box(x, 1, 22, x, h, 22, BLUE_TERRACOTTA);
            b.line(x, h - 2, 22, x, h, 22, PACKED_ICE);
            int y = 16 + (int) Math.round(2.5 * Math.sin(x * .42));
            b.box(x, y - 2, 26, x, y, 26, LIME_STAINED_GLASS);
            b.line(x, y, 25, x, y + 1, 25, CYAN_STAINED_GLASS);
            b.line(x, y + 2, 24, x, y + 3, 24, PURPLE_STAINED_GLASS);
        }
        for (int x : new int[] {-6, -2, 3, 6}) {
            int h = x == 3 ? 15 : x < 0 ? 10 : 8;
            for (int y = 1; y <= h; y++) {
                int r = Math.min(2, (h - y) / 3);
                b.line(x - r, y, 22, x + r, y, 22, BLUE_ICE);
                b.put(x, y, 22, y % 4 == 0 ? SEA_LANTERN : PRISMARINE_BRICKS);
            }
        }
        b.line(-4, 4, 22, 0, 8, 22, DARK_PRISMARINE);
        b.line(0, 8, 22, 4, 4, 22, DARK_PRISMARINE);
        b.box(-2, 1, 22, 2, 4, 22, DARK_PRISMARINE);
    }

    private static void harbor(Scenery b) {
        for (int x = -8; x <= 8; x++) {
            int h = 6 + Math.abs(x) / 3;
            b.line(x, 2, 22, x, h, 22, SPRUCE_PLANKS);
            b.put(x, h, 22, DARK_OAK_LOG);
            if (x % 3 == 0) b.put(x, 4, 22, OCHRE_FROGLIGHT);
        }
        b.at(5, 11, 25).shell(4, 2, 2, WHITE_WOOL);
        var mast = b.at(-2, 7, 23);
        mast.line(0, 0, 0, 0, 12, 0, DARK_OAK_LOG);
        mast.line(-6, 10, 0, 6, 10, 0, SPRUCE_LOG);
        mast.line(1, 12, 0, 4, 11, 0, YELLOW_WOOL);
        for (int y = 1; y < 10; y++) {
            int r = 3 + y / 3;
            int z = (y - 5) * (y - 5) / 10 - 1;
            mast.line(-r, y, z, r, y, z, y % 4 < 2 ? RED_WOOL : WHITE_WOOL);
        }
        for (int z = 0; z <= 16; z += 8) {
            for (int i = 0; i <= 8 && i + z <= 22; i++) {
                int h = 8 + Math.abs(i - 4) / 2;
                b.put(8, h, z + i, i % 2 == 0 ? ORANGE_WOOL : WHITE_WOOL);
                b.put(8, h + 1, z + i, SPRUCE_FENCE);
            }
        }
    }
}
