package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.HashSet;
import java.util.Set;

/** Two protected, colour-coded bases and a replaceable span. Only placed wool is destructible. */
final class BridgesArena {
    private final World world;
    private final Set<Block> wool = new HashSet<>();

    BridgesArena(World world) {
        this.world = world;
        island(-1, Material.RED_CONCRETE, Material.RED_STAINED_GLASS);
        island(1, Material.BLUE_CONCRETE, Material.BLUE_STAINED_GLASS);
        world.setSpawnLocation(-20, FLOOR + 1, 0);
    }

    Location spawn(int side) {
        int sign = side == 0 ? -1 : 1;
        return new Location(world, sign * 20 + .5, FLOOR + 1, .5, sign * 90, 5);
    }

    private void set(int x, int y, int z, Material type) {
        world.getBlockAt(x, y, z).setType(type, false);
    }

    private void island(int sign, Material color, Material glass) {
        for (int d = EDGE + 1; d <= 29; d++) {
            for (int z = -6; z <= 6; z++) {
                int x = sign * d;
                int rim = Math.max(Math.abs(d - PORTAL), Math.abs(z));
                int edge = Math.max(Math.abs(d - 23), Math.abs(z));
                if (rim <= 1) {
                    set(x, FLOOR - 2, z, Material.SEA_LANTERN);
                    set(x, FLOOR - 1, z, glass);
                } else {
                    set(x, FLOOR - 1, z, Material.POLISHED_DEEPSLATE);
                    set(
                            x,
                            FLOOR,
                            z,
                            rim == 2 || edge == 6
                                    ? color
                                    : Math.abs(z) == 2
                                            ? Material.SMOOTH_QUARTZ
                                            : Material.LIGHT_GRAY_CONCRETE);
                }
            }
        }
        // The arch stands behind the recessed goal, leaving the front and sides open to runners.
        for (int z = -3; z <= 3; z++) {
            for (int h = 1; h <= 6; h++) {
                if (Math.abs(z) == 3 || h == 6)
                    set(
                            sign * 27,
                            FLOOR + h,
                            z,
                            (h + Math.abs(z)) % 4 == 0 ? Material.SEA_LANTERN : color);
            }
        }
    }

    void reset(Layout layout) {
        for (Block block : wool) block.setType(Material.AIR, false);
        wool.clear();
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -7; z <= 7; z++) {
                set(
                        x,
                        FLOOR,
                        z,
                        !layout.deck(x, z)
                                ? Material.AIR
                                : x == 0
                                        ? Material.SEA_LANTERN
                                        : Math.abs(x) % 4 == 0
                                                ? Material.POLISHED_ANDESITE
                                                : Material.SMOOTH_QUARTZ);
            }
        }
    }

    boolean place(Block block) {
        return block.getWorld().equals(world)
                && buildable(block.getX(), block.getY(), block.getZ())
                && wool.add(block);
    }

    boolean breakWool(Block block) {
        return wool.remove(block);
    }
}
