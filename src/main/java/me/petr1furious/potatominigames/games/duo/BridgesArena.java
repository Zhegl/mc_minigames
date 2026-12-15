package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Two protected, colour-coded bases and a replaceable span. Both placed wool and the straight wool
 * bridge are destructible.
 */
final class BridgesArena {
    private final World world;
    private final Set<Block> wool = new HashSet<>();
    private final List<Block> span = new ArrayList<>();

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
        for (Block block : span) block.setType(Material.AIR, false);
        span.clear();
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = layout.minBuildY() - FLOOR; y <= 3; y++) {
                    if (!layout.solid(x, y, z)) continue;
                    Block block = world.getBlockAt(x, FLOOR + y, z);
                    block.setType(material(layout, x, y, z), false);
                    if (layout == Layout.STRAIGHT) wool.add(block);
                    else span.add(block);
                }
            }
        }
    }

    private static Material material(Layout layout, int x, int y, int z) {
        int d = Math.abs(x), lane = Math.abs(z);
        if (layout == Layout.STRAIGHT) {
            if (x == 0) return Material.WHITE_WOOL;
            return x < 0 ? Material.RED_WOOL : Material.BLUE_WOOL;
        }
        if (x == 0)
            return layout == Layout.CALDERA ? Material.OCHRE_FROGLIGHT : Material.SEA_LANTERN;
        return switch (layout) {
            case CALDERA ->
                    d + lane == 8 || d == 6 && lane <= 2 || lane == 5 && d <= 3
                            ? Material.SHROOMLIGHT
                            : (d + lane) % 3 == 0
                                    ? Material.CHISELED_POLISHED_BLACKSTONE
                                    : Material.POLISHED_BLACKSTONE_BRICKS;
            case VIADUCT ->
                    y > 0
                            ? Material.CUT_COPPER
                            : lane == 5 ? Material.DARK_PRISMARINE : Material.PRISMARINE_BRICKS;
            case MOSAIC ->
                    d % 8 == 0 || lane == 5 && d % 8 >= 3 && d % 8 <= 5
                            ? Material.SMOOTH_SANDSTONE
                            : ((d + 4) / 8 + (lane + 2) / 5) % 2 == 0
                                    ? Material.CYAN_TERRACOTTA
                                    : Material.YELLOW_TERRACOTTA;
            case DOCKS ->
                    y > 0
                            ? (y == 2 ? Material.STRIPPED_SPRUCE_WOOD : Material.DARK_OAK_PLANKS)
                            : lane == 6 || d % 6 == 0
                                    ? Material.STRIPPED_OAK_WOOD
                                    : Material.SPRUCE_PLANKS;
            default -> d % 4 == 0 ? Material.POLISHED_ANDESITE : Material.SMOOTH_QUARTZ;
        };
    }

    boolean place(Block block, Layout layout) {
        return block.getWorld().equals(world)
                && layout.buildable(block.getX(), block.getY(), block.getZ())
                && wool.add(block);
    }

    boolean breakWool(Block block) {
        return wool.remove(block);
    }
}
