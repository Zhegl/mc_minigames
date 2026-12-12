package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.ColorFloorRound.*;

import org.bukkit.*;

final class ColorFloorArena {
    private final World world;

    ColorFloorArena(World world) {
        this.world = world;
    }

    void show(ColorFloorRound round, boolean drop) {
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < WIDTH; z++)
                if (inside(x, z))
                    world.getBlockAt(x - RADIUS, 80, z - RADIUS)
                            .setType(
                                    drop && round.material(x, z) != round.target()
                                            ? Material.AIR
                                            : round.material(x, z),
                                    false);
    }

    Location spawn(int i, int count) {
        double a = 2 * Math.PI * i / count;
        return new Location(
                world, .5 + (RADIUS - 3) * Math.cos(a), 81, .5 + (RADIUS - 3) * Math.sin(a));
    }

    boolean safe(Location at, ColorFloorRound round) {
        return at.getWorld().equals(world)
                && round.safe(at.getX() + RADIUS, at.getY(), at.getZ() + RADIUS);
    }
}
