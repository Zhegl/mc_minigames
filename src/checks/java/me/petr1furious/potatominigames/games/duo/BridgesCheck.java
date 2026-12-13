package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class BridgesCheck {
    private record Tile(int x, int z) {}

    public static void main(String[] args) {
        Random random = new Random(73);
        for (Layout layout : Layout.values()) {
            for (int i = 0; i < 100; i++)
                require(layout.next(random) != layout, "After a goal the span must change.");
            checkRoute(layout);
        }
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

    private static void checkRoute(Layout layout) {
        var pending = new ArrayDeque<Tile>();
        Set<Tile> visited = new HashSet<>();
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -9; z <= 9; z++) {
                require(layout.deck(x, z) == layout.deck(-x, -z), "Rotational fairness");
                if (x == -EDGE && layout.deck(x, z)) pending.add(new Tile(x, z));
            }
        }
        while (!pending.isEmpty()) {
            Tile tile = pending.remove();
            int x = tile.x, z = tile.z;
            if (!layout.deck(x, z) || !visited.add(tile)) continue;
            if (x == EDGE) return;
            pending.add(new Tile(x + 1, z));
            pending.add(new Tile(x - 1, z));
            pending.add(new Tile(x, z + 1));
            pending.add(new Tile(x, z - 1));
        }
        throw new AssertionError(layout + " has no walkable path without wool");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
