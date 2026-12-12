package me.petr1furious.potatominigames.games.clash;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * Royal Arena geometry, terrain construction, castle tower builder/collapse, commander camera
 * bounds, floor raycast, and bridge-aware waypoint routing.
 */
final class ClashArena {
    static final int FLOOR_Y = 80;
    static final int HALF_X = 18;
    static final int HALF_Z = 32;
    static final int RIVER_HALF_Z = 2;

    static final double LEFT_BRIDGE_X = -9.5;
    static final double RIGHT_BRIDGE_X = 9.5;
    static final double BRIDGE_HALF_WIDTH = 2.0;

    static final double BLUE_LEFT_X = -9.5;
    static final double BLUE_LEFT_Z = -19.5;
    static final double BLUE_RIGHT_X = 9.5;
    static final double BLUE_RIGHT_Z = -19.5;
    static final double BLUE_KING_X = 0.0;
    static final double BLUE_KING_Z = -27.5;

    static final double RED_LEFT_X = -9.5;
    static final double RED_LEFT_Z = 19.5;
    static final double RED_RIGHT_X = 9.5;
    static final double RED_RIGHT_Z = 19.5;
    static final double RED_KING_X = 0.0;
    static final double RED_KING_Z = 27.5;

    static final double PRINCESS_RADIUS = 2.5;
    static final double KING_RADIUS = 3.5;

    static final double COMMANDER_MIN_Y = FLOOR_Y + 9.0;
    static final double COMMANDER_MAX_Y = FLOOR_Y + 19.0;
    static final double COMMANDER_MARGIN_X = 4.0;
    static final double COMMANDER_MARGIN_Z = 4.0;
    static final double COMMANDER_RIVER_OVERHANG = 4.0;

    private static final double BRIDGE_CORRIDOR_HALF = BRIDGE_HALF_WIDTH - 0.5;
    private static final double BRIDGE_APPROACH_Z = RIVER_HALF_Z + 0.6;

    record Waypoint(double x, double z) {}

    private ClashArena() {}

    /**
     * Builds the complete Royal Arena: lawn, river, bridges, walls, stands, and 6 castle towers.
     */
    static void build(World world) {
        buildLawnAndRiver(world);
        buildBridges(world);
        buildBorderWalls(world);
        buildSpectatorStands(world);
        buildTowers(world);
        world.setSpawnLocation(0, FLOOR_Y + 1, 0);
    }

    /** Turns a destroyed castle tower into ruined rubble with explosion particles and sound. */
    static void collapseTower(World world, ClashMatchState.TowerSlot slot) {
        collapseTower(world, slot.x(), slot.z(), slot.isKing());
    }

    /** Turns a destroyed castle tower into ruined rubble with explosion particles and sound. */
    static void collapseTower(World world, double centerX, double centerZ, boolean king) {
        int minX = king ? -3 : (int) Math.floor(centerX) - 2;
        int maxX = king ? 2 : (int) Math.floor(centerX) + 2;
        int minZ = king ? (centerZ < 0 ? -31 : 24) : (int) Math.floor(centerZ) - 2;
        int maxZ = king ? (centerZ < 0 ? -25 : 30) : (int) Math.floor(centerZ) + 2;
        int maxY = FLOOR_Y + (king ? 9 : 7);

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = FLOOR_Y + 1; y <= maxY; y++) {
                    set(world, x, y, z, Material.AIR);
                }
                boolean edge = x == minX || x == maxX || z == minZ || z == maxZ;
                int hash = Math.floorMod(x * 31 + z * 17, 7);
                Material floorMat =
                        hash == 0
                                ? Material.DEEPSLATE_TILES
                                : hash <= 2 ? Material.CRACKED_STONE_BRICKS : Material.COBBLESTONE;
                set(world, x, FLOOR_Y, z, floorMat);

                if (edge && hash <= 3) {
                    Material rubble =
                            hash == 0
                                    ? Material.MOSSY_COBBLESTONE
                                    : hash == 1 ? Material.STONE_BRICK_SLAB : Material.COBBLESTONE;
                    set(world, x, FLOOR_Y + 1, z, rubble);
                } else if (!edge && hash == 2) {
                    set(world, x, FLOOR_Y + 1, z, Material.CRACKED_STONE_BRICKS);
                }
            }
        }

        Location burst = new Location(world, centerX, FLOOR_Y + (king ? 3.5 : 2.8), centerZ);
        world.spawnParticle(Particle.EXPLOSION, burst, king ? 14 : 9, 1.8, 1.4, 1.8, 0.02);
        world.spawnParticle(
                Particle.CAMPFIRE_COSY_SMOKE, burst, king ? 36 : 24, 2.0, 1.2, 2.0, 0.03);
        world.spawnParticle(Particle.FLAME, burst, king ? 28 : 18, 1.8, 1.0, 1.8, 0.08);
        world.playSound(burst, Sound.ENTITY_GENERIC_EXPLODE, 1.3f, king ? 0.75f : 0.9f);
        world.playSound(burst, Sound.BLOCK_STONE_BREAK, 1.1f, 0.7f);
    }

    /** Intersects the viewer's gaze ray with the arena floor plane (y = FLOOR_Y + 1), clamped. */
    static Location raycastArenaFloor(Location eye) {
        if (eye == null) return null;
        Vector direction = eye.getDirection();
        double dy = direction.getY();
        if (Math.abs(dy) < 1.0e-5) return null;
        double floorY = FLOOR_Y + 1.0;
        double t = (floorY - eye.getY()) / dy;
        if (t < 0.0 || !Double.isFinite(t)) return null;
        double x = Math.clamp(eye.getX() + direction.getX() * t, -HALF_X, HALF_X);
        double z = Math.clamp(eye.getZ() + direction.getZ() * t, -HALF_Z, HALF_Z);
        return new Location(eye.getWorld(), x, floorY, z);
    }

    /**
     * Computes the next movement waypoint from (x, z) toward (targetX, targetZ). Ground troops
     * funnel cleanly over the nearest bridge instead of stepping into water; flying and
     * river-jumping troops head directly for their target.
     */
    static Waypoint nextWaypoint(
            double x, double z, double targetX, double targetZ, boolean crossesRiverDirectly) {
        if (crossesRiverDirectly) return new Waypoint(targetX, targetZ);

        // Both on Blue bank or both on Red bank: walk straight to target.
        if ((z <= -RIVER_HALF_Z && targetZ <= -RIVER_HALF_Z)
                || (z >= RIVER_HALF_Z && targetZ >= RIVER_HALF_Z)) {
            return new Waypoint(targetX, targetZ);
        }

        // Currently inside the river/bridge Z band (-2, +2).
        if (Math.abs(z) < RIVER_HALF_Z) {
            double nearestBridge = nearestBridgeX(x);
            boolean unitOnBridge = Math.abs(x - nearestBridge) <= BRIDGE_HALF_WIDTH + 0.25;
            if (!unitOnBridge) {
                // Knocked into water: climb straight out onto the nearest bank.
                double exitZ =
                        (z > 0.0 || (z == 0.0 && targetZ >= 0.0))
                                ? BRIDGE_APPROACH_Z
                                : -BRIDGE_APPROACH_Z;
                return new Waypoint(x, exitZ);
            }
            // If target is on the very same bridge, engage directly.
            if (Math.abs(targetZ) < RIVER_HALF_Z
                    && Math.abs(targetX - nearestBridge) <= BRIDGE_HALF_WIDTH + 0.25) {
                return new Waypoint(targetX, targetZ);
            }
            // Otherwise continue straight off the end of this bridge toward the target's half.
            double exitZ = targetZ >= 0.0 ? BRIDGE_APPROACH_Z : -BRIDGE_APPROACH_Z;
            return new Waypoint(nearestBridge, exitZ);
        }

        // Unit is on one bank and target is in the river/bridge or on the opposite bank.
        double sideSign = z < 0.0 ? -1.0 : 1.0;
        double entryZ = sideSign * BRIDGE_APPROACH_Z;
        double exitZ = -sideSign * BRIDGE_APPROACH_Z;

        double leftCost =
                Math.hypot(x - LEFT_BRIDGE_X, z - entryZ)
                        + Math.hypot(targetX - LEFT_BRIDGE_X, targetZ - exitZ);
        double rightCost =
                Math.hypot(x - RIGHT_BRIDGE_X, z - entryZ)
                        + Math.hypot(targetX - RIGHT_BRIDGE_X, targetZ - exitZ);
        double bridgeX =
                Math.abs(leftCost - rightCost) < 1.0e-6
                        ? (x < 0.0 ? LEFT_BRIDGE_X : RIGHT_BRIDGE_X)
                        : (leftCost < rightCost ? LEFT_BRIDGE_X : RIGHT_BRIDGE_X);

        // Align with the bridge opening before crossing so troops never clip river corners.
        if (Math.abs(x - bridgeX) > BRIDGE_CORRIDOR_HALF) {
            return new Waypoint(bridgeX, entryZ);
        }
        // Aligned with the bridge mouth: cross directly across (or onto target if on this bridge).
        if (Math.abs(targetZ) < RIVER_HALF_Z
                && Math.abs(targetX - bridgeX) <= BRIDGE_HALF_WIDTH + 0.25) {
            return new Waypoint(targetX, targetZ);
        }
        return new Waypoint(bridgeX, exitZ);
    }

    static boolean isInArena(double x, double z) {
        return x >= -HALF_X && x <= HALF_X && z >= -HALF_Z && z <= HALF_Z;
    }

    static boolean isInRiverBand(double z) {
        return z > -RIVER_HALF_Z && z < RIVER_HALF_Z;
    }

    static boolean isOnBridgeX(double x) {
        return Math.abs(x - LEFT_BRIDGE_X) <= BRIDGE_HALF_WIDTH
                || Math.abs(x - RIGHT_BRIDGE_X) <= BRIDGE_HALF_WIDTH;
    }

    static boolean isWater(double x, double z) {
        return isInRiverBand(z) && !isOnBridgeX(x);
    }

    static double nearestBridgeX(double x) {
        return Math.abs(x - LEFT_BRIDGE_X) <= Math.abs(x - RIGHT_BRIDGE_X)
                ? LEFT_BRIDGE_X
                : RIGHT_BRIDGE_X;
    }

    static Location commanderSpawn(World world, ClashTeam team) {
        boolean blue = team == ClashTeam.BLUE;
        return new Location(
                world, 0.0, FLOOR_Y + 13.0, blue ? -24.0 : 24.0, blue ? 0.0f : 180.0f, 36.0f);
    }

    static Location spectatorSpawn(World world) {
        return new Location(world, -22.5, FLOOR_Y + 15.0, 0.0, -90.0f, 38.0f);
    }

    static Location towerTop(World world, ClashMatchState.TowerSlot slot) {
        return towerTop(world, slot.x(), slot.z(), slot.isKing());
    }

    static Location towerTop(World world, double centerX, double centerZ, boolean king) {
        float yaw = centerZ < 0.0 ? 0.0f : 180.0f;
        return new Location(world, centerX, FLOOR_Y + (king ? 6.08 : 5.08), centerZ, yaw, 0.0f);
    }

    static Location towerShotOrigin(World world, ClashMatchState.TowerSlot slot) {
        return towerShotOrigin(world, slot.x(), slot.z(), slot.isKing());
    }

    static Location towerShotOrigin(World world, double centerX, double centerZ, boolean king) {
        return new Location(world, centerX, FLOOR_Y + (king ? 7.2 : 6.2), centerZ);
    }

    static Location towerLabelLocation(World world, ClashMatchState.TowerSlot slot) {
        return towerLabelLocation(world, slot.x(), slot.z(), slot.isKing());
    }

    static Location towerLabelLocation(World world, double centerX, double centerZ, boolean king) {
        return new Location(world, centerX, FLOOR_Y + (king ? 9.5 : 8.0), centerZ);
    }

    static void clampCommander(Player player, ClashTeam team) {
        clampCommanderBounds(player, team == ClashTeam.BLUE);
    }

    static void clampCommanderBounds(Player player, boolean blue) {
        Location loc = player.getLocation();
        double minX = -HALF_X - COMMANDER_MARGIN_X;
        double maxX = HALF_X + COMMANDER_MARGIN_X;
        double minZ = blue ? -HALF_Z - COMMANDER_MARGIN_Z : -COMMANDER_RIVER_OVERHANG;
        double maxZ = blue ? COMMANDER_RIVER_OVERHANG : HALF_Z + COMMANDER_MARGIN_Z;
        double clampedX = Math.clamp(loc.getX(), minX, maxX);
        double clampedY = Math.clamp(loc.getY(), COMMANDER_MIN_Y, COMMANDER_MAX_Y);
        double clampedZ = Math.clamp(loc.getZ(), minZ, maxZ);
        if (clampedX != loc.getX() || clampedY != loc.getY() || clampedZ != loc.getZ()) {
            player.teleport(
                    new Location(
                            loc.getWorld(),
                            clampedX,
                            clampedY,
                            clampedZ,
                            loc.getYaw(),
                            loc.getPitch()));
        }
    }

    private static void buildLawnAndRiver(World world) {
        // Playable grass covers x = -18..17 (36 blocks = 18 tiles), z = -32..31 (64 blocks = 32
        // tiles).
        for (int x = -HALF_X; x < HALF_X; x++) {
            for (int z = -HALF_Z; z < HALF_Z; z++) {
                boolean river = z >= -RIVER_HALF_Z && z < RIVER_HALF_Z;
                if (river) {
                    set(world, x, FLOOR_Y - 2, z, Material.PRISMARINE_BRICKS);
                    set(world, x, FLOOR_Y - 1, z, Material.WATER);
                    set(world, x, FLOOR_Y, z, Material.AIR);
                } else {
                    set(world, x, FLOOR_Y - 2, z, Material.STONE);
                    set(world, x, FLOOR_Y - 1, z, Material.DIRT);
                    set(world, x, FLOOR_Y, z, floorMaterial(x, z));
                }
            }
        }
        // Extend sealed river channel through the side stadium walls so it flows cleanly off-edge.
        for (int z = -RIVER_HALF_Z; z < RIVER_HALF_Z; z++) {
            for (int x = -HALF_X - 7; x < -HALF_X; x++) {
                set(world, x, FLOOR_Y - 2, z, Material.PRISMARINE_BRICKS);
                set(world, x, FLOOR_Y - 1, z, Material.WATER);
                set(world, x, FLOOR_Y, z, Material.AIR);
            }
            for (int x = HALF_X; x <= HALF_X + 6; x++) {
                set(world, x, FLOOR_Y - 2, z, Material.PRISMARINE_BRICKS);
                set(world, x, FLOOR_Y - 1, z, Material.WATER);
                set(world, x, FLOOR_Y, z, Material.AIR);
            }
            set(world, -HALF_X - 8, FLOOR_Y - 1, z, Material.STONE_BRICKS);
            set(world, HALF_X + 7, FLOOR_Y - 1, z, Material.STONE_BRICKS);
        }
    }

    private static Material floorMaterial(int x, int z) {
        // Riverbank stone curbing along z = -3 and z = 2.
        if (z == -RIVER_HALF_Z - 1 || z == RIVER_HALF_Z) {
            return Math.floorMod(x, 4) == 0
                    ? Material.CHISELED_STONE_BRICKS
                    : Material.STONE_BRICKS;
        }
        if (isPathBlock(x, z)) {
            int hash = Math.floorMod(x * 7 + z * 13, 11);
            if (hash == 0) return Material.CRACKED_STONE_BRICKS;
            if (hash == 1) return Material.ANDESITE;
            return Material.STONE_BRICKS;
        }
        // Classic 2x2 checkerboard lawn matching Clash Royale's 18x32 tile grid.
        int tileX = Math.floorDiv(x, 2);
        int tileZ = Math.floorDiv(z, 2);
        if (((tileX + tileZ) & 1) == 0) {
            return Material.GRASS_BLOCK;
        }
        return ((tileX & 1) == 0) ? Material.MOSS_BLOCK : Material.LIME_TERRACOTTA;
    }

    private static boolean isPathBlock(int x, int z) {
        boolean leftLane = x >= -11 && x <= -9;
        boolean rightLane = x >= 8 && x <= 10;
        if ((leftLane || rightLane) && ((z >= -24 && z <= -4) || (z >= 3 && z <= 23))) {
            return true;
        }
        // Rear horizontal stone roads connecting King <-> Princess towers.
        if (x >= -11 && x <= 10 && ((z >= -24 && z <= -23) || (z >= 22 && z <= 23))) {
            return true;
        }
        // Center spur leading out of each King tower.
        return (x == -1 || x == 0) && ((z >= -25 && z <= -24) || (z >= 23 && z <= 24));
    }

    private static void buildBridges(World world) {
        buildBridge(world, -12, -8);
        buildBridge(world, 7, 11);
    }

    private static void buildBridge(World world, int minX, int maxX) {
        for (int x = minX; x <= maxX; x++) {
            boolean edge = x == minX || x == maxX;
            // Approach threshold on both banks.
            set(
                    world,
                    x,
                    FLOOR_Y,
                    -RIVER_HALF_Z - 1,
                    edge ? Material.SPRUCE_PLANKS : Material.OAK_PLANKS);
            set(
                    world,
                    x,
                    FLOOR_Y,
                    RIVER_HALF_Z,
                    edge ? Material.SPRUCE_PLANKS : Material.OAK_PLANKS);
            // Walkable deck across the river (y = FLOOR_Y, troops stand smoothly at FLOOR_Y + 1).
            for (int z = -RIVER_HALF_Z; z < RIVER_HALF_Z; z++) {
                Material plank =
                        edge || z == -RIVER_HALF_Z || z == RIVER_HALF_Z - 1
                                ? Material.SPRUCE_PLANKS
                                : Material.OAK_PLANKS;
                set(world, x, FLOOR_Y, z, plank);
            }
        }
        // Side railings placed strictly outside the walkable span (minX - 1 and maxX + 1).
        int[] railXs = {minX - 1, maxX + 1};
        for (int rx : railXs) {
            set(world, rx, FLOOR_Y - 1, -RIVER_HALF_Z, Material.SPRUCE_LOG);
            set(world, rx, FLOOR_Y - 1, RIVER_HALF_Z - 1, Material.SPRUCE_LOG);
            for (int z = -RIVER_HALF_Z; z < RIVER_HALF_Z; z++) {
                set(world, rx, FLOOR_Y, z, Material.SPRUCE_LOG);
                set(world, rx, FLOOR_Y + 1, z, Material.SPRUCE_FENCE);
            }
            set(world, rx, FLOOR_Y + 2, -RIVER_HALF_Z, Material.LANTERN);
            set(world, rx, FLOOR_Y + 2, RIVER_HALF_Z - 1, Material.LANTERN);
        }
    }

    private static void buildBorderWalls(World world) {
        int west = -HALF_X - 1;
        int east = HALF_X;
        int north = -HALF_Z - 1;
        int south = HALF_Z;

        // West & East walls.
        for (int z = north; z <= south; z++) {
            boolean river = z >= -RIVER_HALF_Z && z < RIVER_HALF_Z;
            Material accent = z < 0 ? Material.BLUE_CONCRETE : Material.RED_CONCRETE;
            for (int x : new int[] {west, east}) {
                if (river) {
                    set(world, x, FLOOR_Y + 1, z, Material.AIR);
                    set(world, x, FLOOR_Y + 2, z, Material.STONE_BRICKS);
                    set(world, x, FLOOR_Y + 3, z, Material.POLISHED_ANDESITE);
                } else {
                    set(world, x, FLOOR_Y - 1, z, Material.STONE_BRICKS);
                    set(world, x, FLOOR_Y, z, Material.STONE_BRICKS);
                    set(world, x, FLOOR_Y + 1, z, Material.STONE_BRICKS);
                    set(
                            world,
                            x,
                            FLOOR_Y + 2,
                            z,
                            Math.floorMod(z, 6) == 0 ? accent : Material.POLISHED_ANDESITE);
                }
            }
            if (Math.floorMod(z, 8) == 0 && !river) {
                buildWallPillar(world, west, z, accent);
                buildWallPillar(world, east, z, accent);
            }
        }

        // North (Blue end) & South (Red end) walls.
        for (int x = west; x <= east; x++) {
            for (int z : new int[] {north, south}) {
                Material accent = z < 0 ? Material.BLUE_CONCRETE : Material.RED_CONCRETE;
                set(world, x, FLOOR_Y - 1, z, Material.STONE_BRICKS);
                set(world, x, FLOOR_Y, z, Material.STONE_BRICKS);
                set(world, x, FLOOR_Y + 1, z, Material.STONE_BRICKS);
                set(
                        world,
                        x,
                        FLOOR_Y + 2,
                        z,
                        Math.floorMod(x, 6) == 0 ? accent : Material.POLISHED_ANDESITE);
                if (Math.floorMod(x, 9) == 0) {
                    buildWallPillar(world, x, z, accent);
                }
            }
        }

        // Corner royal pillars with gold caps and lanterns.
        for (int x : new int[] {west, east}) {
            for (int z : new int[] {north, south}) {
                Material accent = z < 0 ? Material.BLUE_CONCRETE : Material.RED_CONCRETE;
                buildCornerTower(world, x, z, accent);
            }
        }
    }

    private static void buildWallPillar(World world, int x, int z, Material accent) {
        set(world, x, FLOOR_Y + 2, z, Material.CHISELED_STONE_BRICKS);
        set(world, x, FLOOR_Y + 3, z, accent);
        set(world, x, FLOOR_Y + 4, z, Material.LANTERN);
    }

    private static void buildCornerTower(World world, int x, int z, Material accent) {
        set(world, x, FLOOR_Y + 2, z, Material.CHISELED_STONE_BRICKS);
        set(world, x, FLOOR_Y + 3, z, accent);
        set(world, x, FLOOR_Y + 4, z, Material.GOLD_BLOCK);
        set(world, x, FLOOR_Y + 5, z, Material.LANTERN);
    }

    private static void buildSpectatorStands(World world) {
        int westInner = -HALF_X - 2;
        int eastInner = HALF_X + 1;
        int northInner = -HALF_Z - 2;
        int southInner = HALF_Z + 1;

        // West & East tiered stadium bleachers.
        for (int tier = 0; tier < 5; tier++) {
            int y = FLOOR_Y + 2 + tier;
            int wx = westInner - tier;
            int ex = eastInner + tier;
            for (int z = northInner - 4; z <= southInner + 4; z++) {
                boolean riverCut = z >= -RIVER_HALF_Z && z < RIVER_HALF_Z && tier < 2;
                if (riverCut) continue;
                boolean blue = z < 0;
                Material carpet = blue ? Material.BLUE_CARPET : Material.RED_CARPET;
                Material wool = blue ? Material.BLUE_WOOL : Material.RED_WOOL;
                Material seat = tier == 4 ? Material.STONE_BRICKS : Material.POLISHED_ANDESITE;
                for (int x : new int[] {wx, ex}) {
                    for (int fy = FLOOR_Y; fy < y; fy++) {
                        set(world, x, fy, z, Material.STONE_BRICKS);
                    }
                    set(world, x, y, z, seat);
                    if (tier < 4 && Math.floorMod(z, 3) != 0) {
                        set(world, x, y + 1, z, carpet);
                    }
                    if (tier == 4) {
                        set(world, x, y + 1, z, Material.STONE_BRICKS);
                        set(
                                world,
                                x,
                                y + 2,
                                z,
                                Math.floorMod(z, 4) == 0 ? wool : Material.STONE_BRICK_SLAB);
                        if (Math.floorMod(z, 8) == 0) {
                            set(world, x, y + 3, z, Material.GOLD_BLOCK);
                            set(world, x, y + 4, z, Material.LANTERN);
                        }
                    }
                }
            }
        }

        // North (Blue Royal Pavilion) & South (Red Royal Pavilion) bleachers.
        for (int tier = 0; tier < 5; tier++) {
            int y = FLOOR_Y + 2 + tier;
            int nz = northInner - tier;
            int sz = southInner + tier;
            for (int x = -HALF_X - 1; x <= HALF_X; x++) {
                buildEndStandBlock(world, x, nz, y, tier, true);
                buildEndStandBlock(world, x, sz, y, tier, false);
            }
        }
    }

    private static void buildEndStandBlock(
            World world, int x, int z, int y, int tier, boolean blue) {
        Material carpet = blue ? Material.BLUE_CARPET : Material.RED_CARPET;
        Material wool = blue ? Material.BLUE_WOOL : Material.RED_WOOL;
        Material concrete = blue ? Material.LIGHT_BLUE_CONCRETE : Material.ORANGE_CONCRETE;
        boolean royalBox = x >= -6 && x <= 5;
        for (int fy = FLOOR_Y; fy < y; fy++) {
            set(world, x, fy, z, Material.STONE_BRICKS);
        }
        set(world, x, y, z, royalBox ? concrete : Material.POLISHED_ANDESITE);
        if (tier < 4 && Math.floorMod(x, 3) != 0) {
            set(world, x, y + 1, z, carpet);
        }
        if (tier == 4) {
            set(world, x, y + 1, z, Material.STONE_BRICKS);
            set(
                    world,
                    x,
                    y + 2,
                    z,
                    royalBox
                            ? Material.GOLD_BLOCK
                            : (Math.floorMod(x, 4) == 0 ? wool : Material.STONE_BRICK_SLAB));
            if (Math.floorMod(x, 6) == 0) {
                set(world, x, y + 3, z, wool);
                set(world, x, y + 4, z, Material.LANTERN);
            }
        }
    }

    private static void buildTowers(World world) {
        buildPrincessTower(world, BLUE_LEFT_X, BLUE_LEFT_Z, true);
        buildPrincessTower(world, BLUE_RIGHT_X, BLUE_RIGHT_Z, true);
        buildKingTower(world, BLUE_KING_Z, true);

        buildPrincessTower(world, RED_LEFT_X, RED_LEFT_Z, false);
        buildPrincessTower(world, RED_RIGHT_X, RED_RIGHT_Z, false);
        buildKingTower(world, RED_KING_Z, false);
    }

    private static void buildPrincessTower(
            World world, double centerX, double centerZ, boolean blue) {
        int cx = (int) Math.floor(centerX);
        int cz = (int) Math.floor(centerZ);
        Material teamConcrete = blue ? Material.BLUE_CONCRETE : Material.RED_CONCRETE;
        Material teamTerracotta = blue ? Material.BLUE_TERRACOTTA : Material.RED_TERRACOTTA;
        Material teamCarpet = blue ? Material.BLUE_CARPET : Material.RED_CARPET;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;

                // Foundation pad.
                set(world, x, FLOOR_Y, z, Material.STONE_BRICKS);
                // Base plinth (Y+1).
                set(
                        world,
                        x,
                        FLOOR_Y + 1,
                        z,
                        corner ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS);
                // Main castle shaft (Y+2..Y+3).
                for (int y = FLOOR_Y + 2; y <= FLOOR_Y + 3; y++) {
                    if (corner) {
                        set(world, x, y, z, Material.STONE_BRICKS);
                    } else if (edge) {
                        set(world, x, y, z, y == FLOOR_Y + 3 ? teamConcrete : teamTerracotta);
                    } else {
                        set(world, x, y, z, Material.STONE_BRICKS);
                    }
                }
                // Parapet floor (Y+4).
                set(
                        world,
                        x,
                        FLOOR_Y + 4,
                        z,
                        edge ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS);
                // Battlements (Y+5) & corner finials (Y+6).
                if (corner) {
                    set(world, x, FLOOR_Y + 5, z, Material.STONE_BRICKS);
                    set(world, x, FLOOR_Y + 6, z, Material.GOLD_BLOCK);
                } else if (edge) {
                    boolean merlon = dx == 0 || dz == 0;
                    set(
                            world,
                            x,
                            FLOOR_Y + 5,
                            z,
                            merlon ? Material.STONE_BRICK_SLAB : Material.STONE_BRICK_WALL);
                } else {
                    set(world, x, FLOOR_Y + 5, z, teamCarpet);
                }
            }
        }
    }

    private static void buildKingTower(World world, double centerZ, boolean blue) {
        int minX = -3;
        int maxX = 2;
        int minZ = blue ? -31 : 24;
        int maxZ = blue ? -25 : 30;
        int frontZ = blue ? maxZ : minZ;
        int backZ = blue ? minZ : maxZ;

        Material teamConcrete = blue ? Material.BLUE_CONCRETE : Material.RED_CONCRETE;
        Material teamTerracotta = blue ? Material.BLUE_TERRACOTTA : Material.RED_TERRACOTTA;
        Material teamCarpet = blue ? Material.BLUE_CARPET : Material.RED_CARPET;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean edgeX = x == minX || x == maxX;
                boolean edgeZ = z == minZ || z == maxZ;
                boolean edge = edgeX || edgeZ;
                boolean corner = edgeX && edgeZ;

                // Foundation pad.
                set(world, x, FLOOR_Y, z, Material.POLISHED_ANDESITE);
                // Heavy base (Y+1).
                set(
                        world,
                        x,
                        FLOOR_Y + 1,
                        z,
                        corner ? Material.CHISELED_STONE_BRICKS : Material.STONE_BRICKS);
                // Main royal keep walls (Y+2..Y+4).
                for (int y = FLOOR_Y + 2; y <= FLOOR_Y + 4; y++) {
                    if (corner) {
                        set(world, x, y, z, Material.STONE_BRICKS);
                    } else if (edge) {
                        boolean crest = z == frontZ && (x == -1 || x == 0) && y == FLOOR_Y + 3;
                        set(
                                world,
                                x,
                                y,
                                z,
                                crest
                                        ? Material.GOLD_BLOCK
                                        : (y == FLOOR_Y + 4 ? teamConcrete : teamTerracotta));
                    } else {
                        set(world, x, y, z, Material.STONE_BRICKS);
                    }
                }
                // Throne deck (Y+5).
                set(
                        world,
                        x,
                        FLOOR_Y + 5,
                        z,
                        edge ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS);
                // Battlements (Y+6).
                if (corner) {
                    set(world, x, FLOOR_Y + 6, z, Material.GOLD_BLOCK);
                    set(world, x, FLOOR_Y + 7, z, Material.GOLD_BLOCK);
                } else if (edge) {
                    boolean merlon = x == -1 || x == 0 || z == (minZ + maxZ) / 2;
                    set(
                            world,
                            x,
                            FLOOR_Y + 6,
                            z,
                            merlon ? Material.STONE_BRICKS : Material.STONE_BRICK_WALL);
                } else {
                    set(world, x, FLOOR_Y + 6, z, teamCarpet);
                }
            }
        }

        // Golden Crown roof crest along the back parapet (leaves front open for King visibility).
        for (int x = minX; x <= maxX; x++) {
            set(world, x, FLOOR_Y + 7, backZ, Material.GOLD_BLOCK);
            if (x == minX || x == -1 || x == 0 || x == maxX) {
                set(world, x, FLOOR_Y + 8, backZ, Material.RAW_GOLD_BLOCK);
            }
        }
        // Subtle front crown arch accent on corners.
        set(world, minX, FLOOR_Y + 8, frontZ, Material.GOLD_BLOCK);
        set(world, maxX, FLOOR_Y + 8, frontZ, Material.GOLD_BLOCK);
    }

    private static void set(World world, int x, int y, int z, Material material) {
        world.getBlockAt(x, y, z).setType(material, false);
    }
}
