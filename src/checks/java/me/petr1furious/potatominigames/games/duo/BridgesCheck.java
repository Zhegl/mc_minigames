package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class BridgesCheck {
    private record Tile(int x, int y, int z) {}

    public static void main(String[] args) {
        Random random = new Random(73);
        Set<Set<Tile>> maps = new HashSet<>();
        for (Layout layout : Layout.values()) {
            for (int i = 0; i < 100; i++)
                require(layout.next(random) != layout, "After a goal the span must change.");
            require(maps.add(checkRoute(layout)), layout + " duplicates another map");
        }
        require(maps.size() >= 7, "Seven distinct layouts");
        require(!Layout.CALDERA.deck(0, 0), "Open crater");
        require(
                Layout.VIADUCT.solid(0, 0, 0)
                        && Layout.VIADUCT.solid(0, 3, 0)
                        && !Layout.VIADUCT.solid(0, 1, 0)
                        && !Layout.VIADUCT.solid(0, 2, 0),
                "Viaduct has headroom below the crossing");
        require(!Layout.MOSAIC.deck(4, 0) && Layout.MOSAIC.deck(4, -5), "Side crossing");
        require(Layout.DOCKS.solid(3, 2, 1) && Layout.DOCKS.solid(3, 0, 6), "Crates and piers");
        require(buildable(EDGE, FLOOR + 4, -9), "Last legal ledge");
        require(buildable(-EDGE, FLOOR - 1, 9), "Recovery under the deck");
        require(
                !buildable(EDGE + 1, FLOOR, 0) && !buildable(-EDGE - 1, FLOOR, 0),
                "Bases protected");
        require(
                !buildable(0, FLOOR + 5, 0)
                        && !buildable(0, FLOOR - 2, 0)
                        && !buildable(0, FLOOR, 10),
                "No towers, tunnels or outside paths");
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? PORTAL : -PORTAL;
            require(
                    inGoal(side, x, FLOOR, 0) && inGoal(side, x + 1, FLOOR + .5, -1),
                    "Enemy pit counts");
            require(!inGoal(side, x, FLOOR + 1, 0), "No flyovers");
            require(!inGoal(side, -x, FLOOR, 0), "Own pit safe");
            require(
                    !inGoal(side, x, FLOOR - 3, 0) && !inGoal(side, x, FLOOR, 2),
                    "No underside or rim goals");
        }
        var match = new BridgesRound();
        require(match.leader() == -1, "Tied at start");
        match.score(false, true);
        require(match.leader() == 1 && match.goals(1) == 1, "Blue leads");
        match.score(true, false);
        require(match.leader() == -1, "Equal at timeout is a draw");
        for (int i = 1; i < TARGET - 1; i++) {
            match.score(true, false);
            match.score(false, true);
        }
        match.score(true, true);
        require(
                !match.won() && match.goals(0) == 4 && match.goals(1) == 4,
                "Same tick replays even at match point");
        match.score(true, false);
        match.score(false, true);
        require(
                match.won() && match.leader() == 0 && match.goals(1) == 4,
                "Final score locked at five");
    }

    private static Set<Tile> checkRoute(Layout layout) {
        var pending = new ArrayDeque<Tile>();
        Set<Tile> blocks = new HashSet<>();
        Set<Tile> walkable = new HashSet<>();
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = 0; y <= 3; y++) {
                    boolean solid = layout.solid(x, y, z);
                    require(solid == layout.solid(-x, y, -z), layout + " rotational fairness");
                    if (!solid) continue;
                    Tile tile = new Tile(x, y, z);
                    blocks.add(tile);
                    if (layout.solid(x, y + 1, z) || layout.solid(x, y + 2, z)) continue;
                    walkable.add(tile);
                    if (x == -EDGE && y == 0 && Math.abs(z) <= 6) pending.add(tile);
                }
            }
        }
        while (!pending.isEmpty()) {
            Tile tile = pending.remove();
            if (!walkable.remove(tile)) continue;
            int x = tile.x, z = tile.z;
            if (x == EDGE && tile.y == 0 && Math.abs(z) <= 6) return blocks;
            for (int y = tile.y - 1; y <= tile.y + 1; y++) {
                pending.add(new Tile(x + 1, y, z));
                pending.add(new Tile(x - 1, y, z));
                pending.add(new Tile(x, y, z + 1));
                pending.add(new Tile(x, y, z - 1));
            }
        }
        throw new AssertionError(layout + " has no walkable path without wool");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
