package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.*;

import org.bukkit.Material;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class BridgesCheck {
    private record Tile(int x, int y, int z) {}

    public static void main(String[] args) {
        Random random = new Random(73);
        Set<Set<Tile>> maps = new HashSet<>();
        for (Layout layout : Layout.values()) {
            for (int i = 0; i < 100; i++) {
                require(layout.afterGoal(random, true) == layout, "Persistent preserves the arena");
                Layout next = layout.afterGoal(random, false);
                if (layout == Layout.STRAIGHT)
                    require(next == layout, "Classic preserves builds and gaps after a goal");
                else require(next != layout && next != Layout.STRAIGHT, "Casual rotates maps");
            }
            require(maps.add(checkRoute(layout)), layout + " duplicates another map");
        }
        require(maps.size() >= 8, "Seven rotating layouts and Straight");
        for (int i = 0; i < 100; i++) {
            require(Layout.initial("straight", random) == Layout.STRAIGHT, "Fixed bridge");
            for (String variant : new String[] {null, "classic", "persistent"})
                require(
                        Layout.initial(variant, random) != Layout.STRAIGHT,
                        "Dedicated variant only");
        }
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int y = -10; y <= 4; y++) {
                for (int z = -9; z <= 9; z++) {
                    require(
                            Layout.STRAIGHT.solid(x, y, z) == (z == 0 && y >= -9 && y <= 0),
                            "Straight is exactly 1×10, level with both bases");
                }
            }
        }
        require(Layout.STRAIGHT.buildable(0, FLOOR - 9, 1), "Catch the bottom of the wall");
        require(!Layout.STRAIGHT.buildable(0, FLOOR - 10, 1), "No path under the wall");
        require(Layout.STRAIGHT.fallLimit() < FLOOR - 9, "Reach the lowest ledge before respawn");
        require(Layout.STRAIT.fallLimit() == FLOOR - 5, "Normal fall limit unchanged");
        require(!Layout.CALDERA.deck(0, 0), "Open crater");
        require(
                Layout.VIADUCT.solid(0, 0, 0)
                        && Layout.VIADUCT.solid(0, 3, 0)
                        && !Layout.VIADUCT.solid(0, 1, 0)
                        && !Layout.VIADUCT.solid(0, 2, 0),
                "Viaduct has headroom below the crossing");
        require(!Layout.MOSAIC.deck(4, 0) && Layout.MOSAIC.deck(4, -5), "Side crossing");
        checkCrossroads();
        for (Layout layout : Layout.values()) {
            require(layout.buildable(-EDGE, layout.minBuildY(), 9), "Lowest recovery ledge");
            require(!layout.buildable(0, layout.minBuildY() - 1, 0), "No tunnels below the bridge");
            for (int y : new int[] {FLOOR, FLOOR + 5, FLOOR + 128}) {
                require(layout.buildable(EDGE, y, -9), "Build above the bridge in " + layout);
                require(
                        !layout.buildable(EDGE + 1, y, 0) && !layout.buildable(-EDGE - 1, y, 0),
                        "Bases protected at every height");
                require(
                        !layout.buildable(0, y, 10) && !layout.buildable(0, y, -10),
                        "Side boundaries apply at every height");
            }
        }
        checkPlatforms(random);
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

    private static void checkPlatforms(Random random) {
        var rotation = new BridgesPlatform.Rotation();
        BridgesPlatform previous = null;
        for (int cycle = 0; cycle < 100; cycle++) {
            Set<BridgesPlatform> chosen = new HashSet<>();
            for (int i = 0; i < BridgesPlatform.values().length; i++) {
                require(
                        rotation.choose(Layout.CALDERA, random) == BridgesPlatform.PLAZA,
                        "Only Classic varies the bases");
                var next = rotation.choose(Layout.STRAIGHT, random);
                require(previous != next, "No repeat across cycles");
                require(chosen.add(next), "Every Classic platform appears once per cycle");
                previous = next;
            }
        }
        Set<Set<Tile>> shapes = new HashSet<>();
        for (BridgesPlatform base : BridgesPlatform.values()) {
            checkDecor(base);
            Set<Tile> shape = new HashSet<>();
            int level = base.goalLevel();
            for (int d = EDGE + 1; d <= base.lastX(); d++) {
                for (int z = -BridgesPlatform.WIDTH; z <= BridgesPlatform.WIDTH; z++) {
                    int y = base.surface(d, z);
                    require(y == base.surface(-d, -z), "Rotationally symmetric platforms");
                    if (y == BridgesPlatform.GAP) continue;
                    shape.add(new Tile(d, y, z));
                    if (base.tunnel(d, z)) {
                        require(y - level >= 3, "Two air blocks above lower entrance");
                        shape.add(new Tile(d, level, z));
                    }
                    if (base.lintel(d, z)) require(y == 0, "Headroom under gate");
                }
            }
            require(shapes.add(shape), base + " must differ in geometry");
            require(base.surface(17, 0) == 0, "Flush with bridge");
            for (int z = -5; z <= 5; z++) require(base.surface(20, z) == 0, "Safe team spawn");
            Tile entrance = new Tile(17, 0, 0);
            Tile goal = new Tile(base.goalX(), level - 1, base.goalZ(1));
            require(reachable(shape, entrance, goal), base + " attack route");
            require(reachable(shape, goal, entrance), base + " escape from own goal");
            for (int side = 0; side < 2; side++) {
                int x = side == 0 ? base.goalX() : -base.goalX();
                int y = FLOOR + level;
                int z = base.goalZ(Integer.signum(x));
                require(
                        base.inGoal(side, x, y, z) && base.inGoal(side, x + 1, y + .5, z - 1),
                        "Enemy pit counts");
                require(!base.inGoal(side, x, y + 1, z), "No flyovers");
                require(!base.inGoal(side, -x, y, -z), "Own pit safe");
                require(
                        !base.inGoal(side, x, y - 3, z) && !base.inGoal(side, x, y, z + 2),
                        "No underside or rim goals");
            }
        }
        require(
                BridgesPlatform.BASTION.surface(22, 0) == 3
                        && BridgesPlatform.BASTION.lintel(22, 3),
                "Twin gates");
        var ring = BridgesPlatform.RING;
        for (int x = 21; x <= 26; x++) {
            require(ring.surface(x, 0) == BridgesPlatform.GAP, "Six-block central gap");
            require(
                    ring.surface(x, 5) == 0 && ring.surface(x, -5) == 0,
                    "Both arcs are continuous");
        }
        require(ring.inGoal(0, 29, FLOOR, 0) && !ring.inGoal(0, PORTAL, FLOOR, 0), "Far goal only");
        require(BridgesPlatform.ATOLL.surface(21, 0) == BridgesPlatform.GAP, "Open centre");
        require(
                BridgesPlatform.LIGHTHOUSE.surface(24, 0) == 7
                        && !BridgesPlatform.LIGHTHOUSE.inGoal(0, 24, FLOOR, 0),
                "Tower does not score");
        require(BridgesPlatform.GLACIER.surface(22, 6) == -2, "Lower ice route");
        require(reachableUnderSpawn(), "Unbroken lower entrance");
    }

    private static void checkDecor(BridgesPlatform base) {
        var tiles = new HashMap<Tile, Material>();
        BridgesDecor.draw((x, y, z, type) -> tiles.put(new Tile(x, y, z), type), base);
        boolean above = false, below = false;
        for (var entry : tiles.entrySet()) {
            Tile p = entry.getKey();
            int d = Math.abs(p.x);
            require(d > EDGE, "Scenery must stay off the bridge");
            if (p.x < 0) continue;
            Material opposite =
                    switch (entry.getValue()) {
                        case BLUE_CONCRETE -> Material.RED_CONCRETE;
                        case BLUE_TERRACOTTA -> Material.RED_TERRACOTTA;
                        default -> entry.getValue();
                    };
            require(
                    tiles.get(new Tile(-p.x, p.y, -p.z)) == opposite,
                    base + " mirrored landmark " + p);
            above |= p.y >= 14;
            below |= p.y <= -6;
            int top = base.surface(d, p.z);
            if (top == BridgesPlatform.GAP) {
                if (d <= base.lastX() && Math.abs(p.z) <= BridgesPlatform.WIDTH)
                    require(p.y >= 5, base + " open gap " + p);
                continue;
            }
            if (base.tunnel(d, p.z)) require(p.y < base.goalLevel() || p.y >= top, "Clear tunnel");
            if (base.rim(d, p.z) <= 1) require(p.y < top - 1 || p.y >= 6, "Unobstructed goal");
            if (d == base.goalX() + 3 && Math.abs(p.z - base.goalZ(1)) == 3) continue;
            require(
                    p.y <= top
                            || p.y >= top + 5
                            || (base == BridgesPlatform.LIGHTHOUSE && top == 7),
                    base + " clear headroom " + p);
        }
        require(above && below, base + " has a skyline and a tapered underside");
    }

    private static boolean reachableUnderSpawn() {
        for (int d = EDGE + 1; d < PORTAL - 1; d++)
            if (!BridgesPlatform.VAULT.tunnel(d, 0)) return false;
        return BridgesPlatform.VAULT.goalLevel() == -3;
    }

    private static boolean reachable(Set<Tile> shape, Tile start, Tile end) {
        Set<Tile> unseen = new HashSet<>(shape);
        var queue = new ArrayDeque<Tile>();
        queue.add(start);
        while (!queue.isEmpty()) {
            Tile here = queue.remove();
            if (!unseen.remove(here)) continue;
            if (here.equals(end)) return true;
            for (int y = here.y - 4; y <= here.y + 1; y++) {
                queue.add(new Tile(here.x + 1, y, here.z));
                queue.add(new Tile(here.x - 1, y, here.z));
                queue.add(new Tile(here.x, y, here.z + 1));
                queue.add(new Tile(here.x, y, here.z - 1));
            }
        }
        return false;
    }

    private static void checkCrossroads() {
        Layout map = Layout.CROSSROADS;
        for (int x = -EDGE; x <= EDGE; x++) {
            require(map.solid(x, 0, 0), "Continuous centre lane");
            for (int z = -7; z <= 7; z++) {
                if (Math.abs(x) == EDGE)
                    require(
                            map.deck(x, z) == (z == 0 || Math.abs(z) == 5),
                            "Three entrances per base");
                if (Math.abs(x) > 3 && Math.abs(z) == 1)
                    require(!map.deck(x, z), "Lanes stay separate outside the junction");
            }
        }
        for (int side : new int[] {-1, 1}) {
            for (int flank : new int[] {-1, 1}) {
                int lane = 5;
                for (int d = EDGE; d >= 1; d--) {
                    require(map.solid(side * d, 0, flank * lane), "No gaps on diagonal");
                    while (lane > 0 && map.solid(side * d, 0, flank * (lane - 1))) lane--;
                }
                require(lane == 0, "Each diagonal reaches the middle");
            }
        }
    }

    private static Set<Tile> checkRoute(Layout layout) {
        var pending = new ArrayDeque<Tile>();
        Set<Tile> blocks = new HashSet<>();
        Set<Tile> walkable = new HashSet<>();
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = -9; y <= 3; y++) {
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
