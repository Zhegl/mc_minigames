package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** Quarter turns keep opposite approaches identical. Landmarks sit outside the barrier. */
record BattleMaps(Scenery blocks) {
    static Material tile(PvpArena.Layout layout, int x, int z) {
        int d = x * x + z * z;
        return switch (layout) {
            case TIDE_DOCKS -> {
                if (x == 16 || z == 16)
                    yield (x + z) % 6 == 0 ? SEA_LANTERN : STRIPPED_DARK_OAK_WOOD;
                if (x == 8 || z == 8) yield WAXED_OXIDIZED_CUT_COPPER;
                if (x + z <= 5) yield x == 0 || z == 0 ? WHITE_CONCRETE : LIGHT_BLUE_CONCRETE;
                yield (x / 8 + z / 8) % 2 == 0 ? SPRUCE_PLANKS : OAK_PLANKS;
            }
            case SUN_COURT -> {
                if (x + z == 12 || Math.max(x, z) == 21)
                    yield (x * z) % 5 == 0 ? OCHRE_FROGLIGHT : YELLOW_TERRACOTTA;
                if (x == z || x + z <= 3) yield RED_TERRACOTTA;
                if (Math.min(x, z) <= 2) yield SMOOTH_SANDSTONE;
                yield (x + z) % 4 == 0 ? MUD_BRICKS : PACKED_MUD;
            }
            case ORBIT -> {
                if (d >= 24 && d < 36 || d >= 210 && d < 240 || d >= 462 && d < 500)
                    yield Math.min(x, z) <= 1 ? SEA_LANTERN : CYAN_CONCRETE;
                if (x == z || Math.min(x, z) == 0) yield POLISHED_BLACKSTONE;
                yield d < 225 ? DEEPSLATE_TILES : POLISHED_DEEPSLATE;
            }
            default -> throw new IllegalArgumentException(layout.name());
        };
    }

    void build(PvpArena.Layout layout) {
        for (int i = 0; i < 4; i++) {
            var b = blocks.at(0, PvpArena.FLOOR, 0).turn(i);
            switch (layout) {
                case TIDE_DOCKS -> docks(b);
                case SUN_COURT -> temple(b);
                case ORBIT -> orbit(b);
                default -> throw new IllegalArgumentException(layout.name());
            }
        }
    }

    private void docks(Scenery b) {
        // Staggered cargo stacks, with a walkable crate at the short end.
        for (int x = 3; x <= 10; x++) {
            boolean end = x == 3 || x == 10;
            b.box(x, 1, 5, x, 2, 6, end ? WAXED_OXIDIZED_CUT_COPPER : CYAN_CONCRETE);
            if (x == 4 || x == 5) b.put(x, 2, 5, WHITE_CONCRETE);
        }
        b.box(10, 1, 9, 11, 2, 13, RED_CONCRETE);
        b.box(10, 2, 9, 11, 2, 9, IRON_BLOCK);
        b.box(10, 1, 14, 11, 1, 14, STRIPPED_SPRUCE_WOOD);
        b.box(14, 1, -2, 15, 1, 2, STRIPPED_DARK_OAK_WOOD);
    }

    private void temple(Scenery b) {
        // Broken diagonal terraces and pairs of carved pillars.
        for (int i = 0; i < 6; i++) {
            int x = 3 + i, z = 9 - i;
            b.box(x, 1, z, x, 1, z + 1, RED_SANDSTONE);
            if (i != 2 && i != 3)
                b.put(x, 2, z, i == 0 || i == 5 ? CHISELED_RED_SANDSTONE : CUT_RED_SANDSTONE);
        }
        for (int x : new int[] {-4, 4}) {
            b.box(x, 1, 3, x, 2, 3, RED_NETHER_BRICKS);
            b.box(x, 1, 14, x + 1, 2, 15, CHISELED_SANDSTONE);
        }
    }

    private void orbit(Scenery b) {
        // Split concentric arcs with alternating radial and tangential exits.
        for (int x = -3; x <= 3; x++) {
            int z = Math.abs(x) == 3 ? 7 : 8;
            b.put(x, 1, z, SMOOTH_QUARTZ);
            b.put(x, 2, z, Math.abs(x) == 3 ? SEA_LANTERN : LIGHT_BLUE_CONCRETE);
        }
        for (int x = 5; x <= 13; x++) {
            int z = (int) Math.round(Math.sqrt(225 - x * x));
            b.box(x, 1, z - 1, x, 1, z, SMOOTH_QUARTZ);
            if (x < 8 || x > 10) b.put(x, 2, z, CYAN_CONCRETE);
        }
        b.box(3, 1, 3, 4, 2, 4, WHITE_CONCRETE);
        b.put(3, 2, 3, SEA_LANTERN);
    }
}
