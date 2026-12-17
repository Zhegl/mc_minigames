package me.petr1furious.potatominigames.games.party;

import org.bukkit.Material;
import org.bukkit.World;

/** Block sink shared by immediate arena builders and the sliced parkour queue. */
@FunctionalInterface
public interface Scenery {
    void put(int x, int y, int z, Material tile);

    static Scenery in(World world) {
        return (x, y, z, tile) -> world.getBlockAt(x, y, z).setType(tile, false);
    }

    default Scenery at(int x, int y, int z) {
        return (u, v, w, tile) -> put(x + u, y + v, z + w, tile);
    }

    default Scenery turn(int quarterTurns) {
        return switch (Math.floorMod(quarterTurns, 4)) {
            case 0 -> this;
            case 1 -> (x, y, z, tile) -> put(-z, y, x, tile);
            case 2 -> (x, y, z, tile) -> put(-x, y, -z, tile);
            default -> (x, y, z, tile) -> put(z, y, -x, tile);
        };
    }

    /** Voxel segment between two endpoints, including diagonals in depth. */
    default void line(int x, int y, int z, int endX, int endY, int endZ, Material m) {
        int n =
                Math.max(
                        1,
                        Math.max(
                                Math.abs(endX - x),
                                Math.max(Math.abs(endY - y), Math.abs(endZ - z))));
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            put(
                    x + (int) Math.round((endX - x) * t),
                    y + (int) Math.round((endY - y) * t),
                    z + (int) Math.round((endZ - z) * t),
                    m);
        }
    }

    /** Hollow ellipsoid. Paint the outer skin only, even on the larger planets. */
    default void shell(int rx, int ry, int rz, Material m) {
        for (int x = -rx; x <= rx; x++)
            for (int y = -ry; y <= ry; y++)
                for (int z = -rz; z <= rz; z++) {
                    double d =
                            x * x / (double) (rx * rx)
                                    + y * y / (double) (ry * ry)
                                    + z * z / (double) (rz * rz);
                    if (d <= 1
                            && d
                                            + Math.max(
                                                    (2 * Math.abs(x) + 1.) / (rx * rx),
                                                    Math.max(
                                                            (2 * Math.abs(y) + 1.) / (ry * ry),
                                                            (2 * Math.abs(z) + 1.) / (rz * rz)))
                                    > 1) put(x, y, z, m);
                }
    }

    default void box(int x1, int y1, int z1, int x2, int y2, int z2, Material tile) {
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++) for (int y = y1; y <= y2; y++) put(x, y, z, tile);
    }
}
