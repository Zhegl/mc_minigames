package me.petr1furious.potatominigames.games.party;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.HashMap;
import java.util.Map;

final class TntRunArena {
    static final int RADIUS = 21;
    static final int[] FLOORS = {86, 80, 74};

    record Tile(int x, int y, int z) {}

    enum Layout {
        DISCS,
        TURBINE,
        HONEYCOMB;

        // The solid part of every layer is made exclusively of collapsible tiles.
        Material tile(int x, int z, int layer) {
            double r = Math.hypot(x, z);
            if (r > RADIUS) return null;
            if (layer == 0 && r >= 8.5 && r <= 11.5) return Material.TNT;
            Material tile =
                    switch (this) {
                        case DISCS -> archipelago(x, z, r, layer);
                        case TURBINE -> turbine(x, z, r, layer);
                        case HONEYCOMB -> hive(x, z, layer);
                    };
            // Flush lights on the shaded floors collapse like every other tile.
            if (tile != null && layer > 0 && x % 5 == 0 && z % 5 == 0)
                return this == DISCS ? Material.SEA_LANTERN : Material.OCHRE_FROGLIGHT;
            return tile;
        }

        private Material archipelago(int x, int z, double r, int layer) {
            // Circular islands, a central atoll and radial footbridges. Middle islands sit
            // beneath the previous gaps, and the last level joins them with a boardwalk.
            int count = layer == 0 ? 7 : layer == 1 ? 6 : 8;
            double sector = 2 * Math.PI / count;
            double angle = Math.IEEEremainder(Math.atan2(z, x) - layer * .46, sector);
            double u = r * Math.cos(angle), v = Math.abs(r * Math.sin(angle));
            double island = Math.hypot(u - 15, v);
            if (island <= 5.5)
                return island > 4.6
                        ? Material.SMOOTH_SANDSTONE
                        : island < 2 ? Material.PRISMARINE_BRICKS : Material.TNT;
            if (layer == 2 && r >= 13 && r <= 16) return Material.OAK_PLANKS;
            if (v <= 1.45 && u < 15) return r <= 4 ? Material.TNT : Material.SPRUCE_PLANKS;
            if (r <= (layer == 1 ? 8 : 5)) return r > 4 ? Material.DARK_PRISMARINE : Material.TNT;
            return null;
        }

        private Material turbine(int x, int z, double r, int layer) {
            // Curved blades reverse direction below the launch ring. The last rotor has
            // a continuous outer rim but no inner ring.
            double angle = Math.atan2(z, x) + (layer == 1 ? -.061 : .056) * r + layer * .38;
            int blades = layer == 0 ? 6 : layer == 1 ? 5 : 7;
            double bend = Math.IEEEremainder(angle, 2 * Math.PI / blades) * blades / Math.PI;
            if (r <= 5) return r >= 4 ? Material.WAXED_CUT_COPPER : Material.TNT;
            if (layer == 1 && r >= 13 && r <= 15 || layer == 2 && r >= 18)
                return Material.POLISHED_DEEPSLATE;
            if (Math.abs(bend) > .57 || r > 20 - Math.max(0, bend) * 5) return null;
            if (bend < -.32) return Material.YELLOW_CONCRETE;
            if (bend > .35) return Material.GRAY_CONCRETE;
            return Material.TNT;
        }

        private Material hive(int x, int z, int layer) {
            // Close-packed hexagonal pads separated by open seams. Their centres shift
            // from one floor to the next, as do the directions of the connecting necks.
            double a = layer * Math.PI / 6;
            double u = x * Math.cos(a) - z * Math.sin(a), v = x * Math.sin(a) + z * Math.cos(a);
            int row = (int) Math.round(v / 8.66);
            double cx = Math.round((u - row * 5) / 10) * 10 + row * 5, cz = row * 8.66;
            double dx = Math.abs(u - cx), dz = Math.abs(v - cz);
            double distance = Math.hypot(cx, cz);
            // Keep whole cells and their connecting necks at the rim.
            if (distance > 18 || layer == 1 && distance > 11 && Math.abs(cx) > 10) return null;
            double edge = Math.max(dx, dz * .866 + dx * .5);
            if (edge < 1.45) return Material.HONEYCOMB_BLOCK;
            if (edge <= (distance > 11 ? 3.45 : 3.95))
                return edge >= 3.15 ? Material.YELLOW_TERRACOTTA : Material.TNT;
            if (dz <= 1.55 || Math.abs(dx - dz * .57) < 1.5) return Material.ORANGE_CONCRETE;
            return null;
        }
    }

    private final Layout layout;
    private final World world;
    private final Map<Tile, Long> collapsing = new HashMap<>();

    TntRunArena(World world) {
        this(world, Layout.DISCS);
    }

    TntRunArena(World world, Layout layout) {
        this.layout = layout;
        this.world = world;
    }

    static boolean inside(int x, int z, int radius) {
        return radius >= 0 && x * x + z * z <= radius * radius;
    }

    void build() {
        for (int layer = 0; layer < FLOORS.length; layer++)
            for (int x = -RADIUS; x <= RADIUS; x++)
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    Material tile = layout.tile(x, z, layer);
                    if (tile != null) world.getBlockAt(x, FLOORS[layer], z).setType(tile, false);
                }
        RunScenery.draw(Scenery.in(world).at(0, FLOORS[1], 0), layout);
        world.setSpawnLocation(0, FLOORS[0] + 1, 0);
    }

    Location spawn(int index, int count) {
        double angle = Math.PI * 2 * index / Math.max(1, count);
        return new Location(
                world,
                Math.round(Math.cos(angle) * 10) + .5,
                FLOORS[0] + 1,
                Math.round(Math.sin(angle) * 10) + .5,
                (float) Math.toDegrees(angle) + 90,
                0);
    }

    void step(Location feet, long tick, int delay) {
        int y = (int) Math.floor(feet.getY() - .15);
        int layer = 0;
        while (layer < FLOORS.length && FLOORS[layer] != y) layer++;
        if (layer == FLOORS.length) return;
        for (int x = (int) Math.floor(feet.getX() - .28);
                x <= (int) Math.floor(feet.getX() + .28);
                x++) {
            for (int z = (int) Math.floor(feet.getZ() - .28);
                    z <= (int) Math.floor(feet.getZ() + .28);
                    z++) {
                Tile tile = new Tile(x, y, z);
                if (collapsing.containsKey(tile)) continue;
                Material original = layout.tile(x, z, layer);
                if (original == null || world.getBlockAt(x, y, z).getType() != original) continue;
                collapsing.put(tile, tick + Math.max(2, delay));
                world.getBlockAt(x, y, z).setType(Material.RED_CONCRETE, false);
            }
        }
    }

    void tick(long tick) {
        var iterator = collapsing.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (tick < entry.getValue()) continue;
            Tile tile = entry.getKey();
            world.getBlockAt(tile.x(), tile.y(), tile.z()).setType(Material.AIR, false);
            iterator.remove();
        }
    }

    static int delay(int initial, long elapsed) {
        return (int) Math.max(3, initial - elapsed / (30 * 20));
    }
}
