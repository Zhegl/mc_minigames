package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import org.bukkit.Material;

/** A distant sandstone gorge. No arena state, entities or gameplay randomness. */
final class Badlands {
    static void draw(Scenery blocks) {
        var canyon = blocks.at(0, RhinoArena.FLOOR, 0);
        Landmarks.coast(
                canyon.at(0, -8, 0), 26, 45, RED_SANDSTONE, WHITE_TERRACOTTA, ORANGE_TERRACOTTA);
        BattleHorizon.ridge(canyon, -65, 201, 40, ORANGE_TERRACOTTA, YELLOW_TERRACOTTA);
        var side = canyon.at(-5, 0, 0);
        // Sun-bleached arch with a stepped underside.
        for (int x = -8; x <= 8; x++) {
            int a = Math.abs(x);
            int top = 12 - a / 3;
            side.box(x, a >= 6 ? -8 : 10 - a * a / 6, 33, x, top, 33, RED_SANDSTONE);
            side.put(x, top + 1, 33, CUT_SANDSTONE);
        }

        var grove = canyon.turn(1);
        for (int x : new int[] {-17, 1, 14}) {
            var hill = grove.at(x, -3, 33 + x % 3);
            Landmarks.crag(hill, 5, 7, RED_SANDSTONE, PACKED_MUD);
            Landmarks.tree(hill, 10 + x % 5, ACACIA_LOG, MOSS_BLOCK);
        }
        var buttes = canyon.turn(2);
        for (int i = 0; i < 5; i++) {
            int h = 7 + (i * 7) % 17;
            var spire = buttes.at(-20 + i * 9, 0, 32 + i % 3 * 3);
            for (int y = -10; y < h; y++) {
                int width = y < 1 ? 5 : y > h - 4 ? 4 : 3;
                Material rock =
                        switch (Math.floorMod(y, 9)) {
                            case 0 -> WHITE_TERRACOTTA;
                            case 1, 2 -> RED_TERRACOTTA;
                            case 4 -> YELLOW_TERRACOTTA;
                            default -> ORANGE_TERRACOTTA;
                        };
                spire.box(-width, y, 0, width, y, 0, rock);
                spire.box(-width + 2, y, -1, width - 1, y, -1, rock);
            }
        }
        var pass = canyon.turn(3);
        Landmarks.bridge(pass.at(-16, 11, 32), 31, 7, ACACIA_PLANKS);
        for (int x : new int[] {-16, 15}) {
            pass.at(x, 0, 35).shell(6, 12, 6, RED_SANDSTONE);
            Landmarks.pennant(pass.at(x, 12, 34), x < 0 ? RED_WOOL : YELLOW_WOOL);
        }
    }
}
