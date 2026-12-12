package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

enum ShaftScenery {
    GEODE,
    REACTOR;

    Material landing(int x, int z) {
        int a = Math.abs(x % 8), b = Math.abs(z % 8);
        if (a == 0 && b == 0 || a == 4 && b == 4) return SMOOTH_QUARTZ;
        if (a == 4 || b == 4) return this == GEODE ? AMETHYST_BLOCK : WAXED_CUT_COPPER;
        return this == GEODE ? CALCITE : POLISHED_DEEPSLATE;
    }

    void build(Scenery b, int lastX, int lastZ) {
        var hub = b.at(lastX / 2, 0, lastZ / 2);
        int east = lastX / 2 + 11, south = lastZ / 2 + 11;
        if (this == GEODE) {
            for (int x = -east + 3; x <= east - 3; x += 5) {
                int height = 13 + Math.floorMod(x * 7, 22);
                crystal(hub.at(x, 22, south - 3), height, 1);
                crystal(hub.at(x + 2, 85, south), 45 - height / 2, -1);
            }
            for (int i = 0; i < 7; i++) {
                var ore = hub.at(-east, 30 + i * 8, (int) (Math.sin(i * 1.8) * 7));
                ore.shell(4, 6, 5, AMETHYST_BLOCK);
                ore.at(3, 0, 0).shell(2, 3, 2, PEARLESCENT_FROGLIGHT);
            }
            for (int x = -east + 4; x <= east - 4; x++) {
                int top = 80 - x * x / 12, bottom = 30 + x * x / 18;
                hub.box(x, 21, -south, x, bottom, -south, CALCITE);
                hub.box(x, top, -south, x, 87, -south, TUFF);
                hub.put(x, bottom + 1, -south, AMETHYST_BLOCK);
                hub.put(x, top - 1, -south, PURPUR_BLOCK);
            }
            for (int n = 0; n < 5; n++) {
                var shard = hub.turn(3).at(-6 + n * 3, 22, east);
                crystal(shard, 23 + (n * 13) % 37, 1);
                shard.line(0, 10, 0, n * 4 - 8, 25, 2, AMETHYST_BLOCK);
            }
        } else {
            for (int x = -east + 4; x <= east - 4; x += 8) {
                hub.box(x, 23, south, x, 85, south, POLISHED_BLACKSTONE);
                for (int y = 30; y <= 80; y += 10) {
                    hub.box(x - 3, y, south, x + 3, y, south, WAXED_CUT_COPPER);
                    hub.box(x - 1, y, south - 1, x + 1, y, south - 1, OCHRE_FROGLIGHT);
                    hub.line(x, y, south, x + 7, y + 9, south, IRON_BLOCK);
                }
            }
            for (int n = 0; n < 4; n++)
                Landmarks.gear(
                        hub.turn(1).at(n % 2 == 0 ? -4 : 5, 32 + n * 15, east),
                        n % 2 == 0 ? 8 : 6,
                        n % 2 == 0 ? IRON_BLOCK : WAXED_CUT_COPPER);
            for (int y = 22; y <= 86; y++) {
                int offset = (int) Math.round(7 * Math.sin(y * .19));
                hub.box(offset - 1, y, -south, offset + 1, y, -south, CYAN_CONCRETE);
                hub.box(-offset - 1, y, -south - 1, -offset + 1, y, -south - 1, SEA_LANTERN);
                if (y % 5 == 0)
                    hub.box(-Math.abs(offset), y, -south, Math.abs(offset), y, -south, IRON_BLOCK);
            }
            for (int n = 0; n < 4; n++) {
                var pipe = hub.turn(3).at(n * 5 - 7, 0, east);
                int turn = 46 + n * 10;
                pipe.box(-1, 22, 0, 1, turn, 1, WAXED_OXIDIZED_CUT_COPPER);
                pipe.box(-1, turn, 0, 1, turn + 2, 6, WAXED_CUT_COPPER);
                for (int y = 26; y < turn; y += 8) pipe.box(-1, y, -1, 1, y, -1, OCHRE_FROGLIGHT);
            }
        }
    }

    private static void crystal(Scenery b, int height, int sign) {
        for (int y = 0; y < height; y++) {
            int radius = y < height / 3 ? 2 : y < height - 3 ? 1 : 0;
            for (int x = -radius; x <= radius; x++) {
                Material facet =
                        x < 0 ? PURPUR_BLOCK : x > 0 ? PURPLE_STAINED_GLASS : AMETHYST_BLOCK;
                b.put(x, y * sign, 0, y == height - 1 ? PEARLESCENT_FROGLIGHT : facet);
            }
        }
    }
}
