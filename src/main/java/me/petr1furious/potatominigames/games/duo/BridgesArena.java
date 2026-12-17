package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import me.petr1furious.potatominigames.games.party.Scenery;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Two protected, colour-coded bases and a replaceable span. Both placed wool and the straight wool
 * bridge are destructible.
 */
final class BridgesArena {
    private final World world;
    private final BridgesPlatform platform;
    private final Set<Block> wool = new HashSet<>();
    private final List<Block> span = new ArrayList<>();

    BridgesArena(World world, BridgesPlatform platform, Layout layout) {
        this.world = world;
        this.platform = platform;
        island(-1, Material.RED_CONCRETE, Material.RED_STAINED_GLASS);
        island(1, Material.BLUE_CONCRETE, Material.BLUE_STAINED_GLASS);
        if (layout == Layout.STRAIGHT) decorate();
        reset(layout);
        world.setSpawnLocation(-20, FLOOR + 1, 0);
    }

    private void decorate() {
        var leaves = new EnumMap<Material, Leaves>(Material.class);
        for (Material type :
                List.of(Material.CHERRY_LEAVES, Material.SPRUCE_LEAVES, Material.JUNGLE_LEAVES)) {
            var foliage = (Leaves) type.createBlockData();
            foliage.setPersistent(true);
            leaves.put(type, foliage);
        }
        Scenery scenery =
                (x, y, z, type) -> {
                    var foliage = leaves.get(type);
                    if (foliage == null) set(x, y, z, type);
                    else world.getBlockAt(x, y, z).setBlockData(foliage, false);
                };
        BridgesDecor.draw(scenery.at(0, FLOOR, 0), platform);
    }

    Location spawn(int side) {
        int sign = side == 0 ? -1 : 1;
        return new Location(world, sign * 20 + .5, FLOOR + 1, .5, sign * 90, 5);
    }

    private void set(int x, int y, int z, Material type) {
        world.getBlockAt(x, y, z).setType(type, false);
    }

    private void island(int sign, Material color, Material glass) {
        for (int d = EDGE + 1; d <= platform.lastX(); d++) {
            int x = sign * d;
            for (int z = -BridgesPlatform.WIDTH; z <= BridgesPlatform.WIDTH; z++) {
                int top = platform.surface(x, z);
                if (top == BridgesPlatform.GAP) continue;
                int rim = platform.rim(x, z);
                if (rim <= 1) {
                    set(x, FLOOR + top - 1, z, Material.SEA_LANTERN);
                    set(x, FLOOR + top, z, glass);
                    continue;
                }
                if (platform.tunnel(d, z)) {
                    set(
                            x,
                            FLOOR + platform.goalLevel(),
                            z,
                            d % 3 == 0 && z == 0 ? Material.SEA_LANTERN : Material.DARK_PRISMARINE);
                } else if (platform == BridgesPlatform.LIGHTHOUSE && top > 0) {
                    for (int h = -1; h < top; h++) {
                        Material band =
                                switch (h) {
                                    case 1, 4 -> color;
                                    case 6 -> Material.SEA_LANTERN;
                                    default -> Material.SMOOTH_QUARTZ;
                                };
                        set(x, FLOOR + h, z, band);
                    }
                } else {
                    for (int h = Math.min(-1, top - 1); h < top; h++)
                        set(x, FLOOR + h, z, Material.POLISHED_DEEPSLATE);
                }
                set(x, FLOOR + top, z, platformMaterial(d, z, top, rim, color));
                if (platform.lintel(d, z)) set(x, FLOOR + 3, z, color);
            }
        }
        // The arch stands behind the recessed goal, leaving the front and sides open to runners.
        int archX = sign * (platform.goalX() + 3);
        for (int offset = -3; offset <= 3; offset++) {
            int z = platform.goalZ(sign) + offset;
            int ground = platform.surface(archX, z);
            if (ground == BridgesPlatform.GAP) continue;
            for (int h = ground + 1; h <= 6; h++) {
                if (Math.abs(offset) == 3 || h == 6)
                    set(
                            archX,
                            FLOOR + h,
                            z,
                            (h + Math.abs(offset)) % 4 == 0 ? Material.SEA_LANTERN : color);
            }
        }
    }

    private Material platformMaterial(int d, int z, int top, int rim, Material color) {
        int lane = Math.abs(z);
        if (rim == 2 && top == platform.goalLevel()) return color;
        if (d == EDGE + 1 || d == platform.lastX()) return color;
        return switch (platform) {
            case PLAZA ->
                    lane == 6
                            ? color
                            : lane == 2 ? Material.SMOOTH_QUARTZ : Material.LIGHT_GRAY_CONCRETE;
            case BASTION ->
                    top > 0 ? color : lane == 3 ? Material.SMOOTH_QUARTZ : Material.TUFF_BRICKS;
            case RING -> {
                if (d >= 21 && d <= 26) {
                    if (lane == 5 + Math.min(d - 21, 26 - d)) yield color;
                    yield lane == 5 ? Material.SEA_LANTERN : Material.CUT_COPPER;
                }
                yield lane == 2 ? Material.CHISELED_SANDSTONE : Material.SMOOTH_SANDSTONE;
            }
            case ATOLL ->
                    lane == 5 ? color : top < 0 ? Material.SEA_LANTERN : Material.PRISMARINE_BRICKS;
            case LIGHTHOUSE ->
                    top > 0 ? color : lane == 2 ? Material.SMOOTH_QUARTZ : Material.DARK_PRISMARINE;
            case GLACIER ->
                    lane <= 1 && d <= 21
                            ? Material.BLUE_ICE
                            : top < 0 ? Material.LIGHT_BLUE_CONCRETE : Material.SNOW_BLOCK;
            case VAULT ->
                    lane == 7 ? color : top < 0 ? Material.DARK_PRISMARINE : Material.PURPUR_BLOCK;
        };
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
        if (layout == Layout.CROSSROADS) {
            if (x == 0 && z == 0) return Material.SEA_LANTERN;
            if (d + lane <= 3) return Material.POLISHED_BLACKSTONE;
            if (lane == 0) return Material.SMOOTH_QUARTZ;
            return x * z > 0 ? Material.PRISMARINE_BRICKS : Material.CUT_COPPER;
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
