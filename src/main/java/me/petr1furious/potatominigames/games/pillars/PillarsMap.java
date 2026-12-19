package me.petr1furious.potatominigames.games.pillars;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * The terrain laid at every spawn of a match, over whichever arena template is used. Geometry is
 * world-independent so live construction and regression checks share it; offsets are relative to
 * the spawn's top block, where the player stands one block above.
 */
enum PillarsMap {
    /** A bedrock column, as always. */
    CLASSIC("classic", 1.0, Material.BEDROCK),
    /** Classic pillars with a portal ring just above the kill zone that sends you back up. */
    PORTALS("portals", 1.0, Material.ENDER_PEARL),
    /** Small floating islands of breakable blocks instead of pillars. */
    ISLANDS("islands", 2.125, Material.GRASS_BLOCK),
    /** Giant trees: a log trunk under a walkable crown of leaves. */
    FOREST("forest", 1.875, Material.OAK_SAPLING),
    /** Classic pillars around a shared floating platform in the middle. */
    CENTER("center", 2.0, Material.CHISELED_STONE_BRICKS),
    /** Far-apart floating islands with a personal bed that lets you respawn while intact. */
    BEDWARS("bedwars", 2.75, Material.RED_BED);

    static final List<String> IDS = Arrays.stream(values()).map(map -> map.id).toList();

    /** Default pool; lucky modes keep the pillar column the lucky block replaces. */
    static final String ALL = String.join(",", IDS);

    static final String PILLAR_ONLY = CLASSIC.id + "," + PORTALS.id + "," + CENTER.id;

    /** Chebyshev radius of the portal ring around a pillar. */
    static final int PORTAL_RADIUS = 2;

    final String id;

    /** Multiplies the pillar distance, so bigger spawns keep a gap to bridge. */
    final double spacing;

    final Material icon;

    PillarsMap(String id, double spacing, Material icon) {
        this.id = id;
        this.spacing = spacing;
        this.icon = icon;
    }

    /** True where the spawn is a pillar column of the mode's material. */
    boolean hasPillar() {
        return this == CLASSIC || this == PORTALS || this == CENTER;
    }

    static PillarsMap byId(String id) {
        if (id == null) return null;
        String wanted = id.trim().toLowerCase(Locale.ROOT);
        for (PillarsMap map : values()) {
            if (map.id.equals(wanted)) return map;
        }
        return null;
    }

    /** Comma-separated IDs, unknown ones skipped; classic when none is left. */
    static List<PillarsMap> parse(String list) {
        List<PillarsMap> maps = new ArrayList<>();
        for (String part : list == null ? new String[0] : list.split(",")) {
            PillarsMap map = byId(part);
            if (map != null && !maps.contains(map)) maps.add(map);
        }
        return maps.isEmpty() ? List.of(CLASSIC) : List.copyOf(maps);
    }

    static boolean validList(String list) {
        if (list == null || list.isBlank()) return false;
        for (String part : list.split(",")) {
            if (byId(part) == null) return false;
        }
        return true;
    }

    // Portals.

    /** Whether a column offset from the pillar lies in its portal ring. */
    static boolean inPortalRing(int dx, int dz) {
        return (dx != 0 || dz != 0)
                && Math.abs(dx) <= PORTAL_RADIUS
                && Math.abs(dz) <= PORTAL_RADIUS;
    }

    /** One layer of portal blocks around the pillar, which keeps its own column. */
    static Map<PerkTerrain.Pos, Material> portalRing() {
        Map<PerkTerrain.Pos, Material> plan = new LinkedHashMap<>();
        for (int dx = -PORTAL_RADIUS; dx <= PORTAL_RADIUS; dx++) {
            for (int dz = -PORTAL_RADIUS; dz <= PORTAL_RADIUS; dz++) {
                if (inPortalRing(dx, dz))
                    plan.put(new PerkTerrain.Pos(dx, 0, dz), Material.END_PORTAL);
            }
        }
        return plan;
    }

    /** Block Y of the portal layer: the lowest one a falling player still passes alive. */
    static int portalY(double deathHeight) {
        return (int) Math.ceil(deathHeight) + 1;
    }

    /**
     * Whether feet moving from {@code fromY} to {@code toY} touch the portal layer at {@code
     * portalY}, so a fast fall cannot skip it between two moves.
     */
    static boolean crossesPortal(double fromY, double toY, int portalY) {
        return Math.min(fromY, toY) < portalY + 1 && Math.max(fromY, toY) >= portalY;
    }

    // Islands.

    record IslandTheme(Material top, Material soil, Material core, List<Material> decor) {}

    static final List<IslandTheme> ISLAND_THEMES =
            List.of(
                    new IslandTheme(
                            Material.GRASS_BLOCK,
                            Material.DIRT,
                            Material.STONE,
                            List.of(
                                    Material.SHORT_GRASS,
                                    Material.SHORT_GRASS,
                                    Material.DANDELION,
                                    Material.POPPY,
                                    Material.CORNFLOWER)),
                    new IslandTheme(
                            Material.TERRACOTTA,
                            Material.ORANGE_TERRACOTTA,
                            Material.RED_SANDSTONE,
                            List.of(Material.DEAD_BUSH)),
                    new IslandTheme(
                            Material.SNOW_BLOCK,
                            Material.SNOW_BLOCK,
                            Material.PACKED_ICE,
                            List.of()),
                    new IslandTheme(
                            Material.CRIMSON_NYLIUM,
                            Material.NETHERRACK,
                            Material.BLACKSTONE,
                            List.of(Material.CRIMSON_ROOTS, Material.CRIMSON_FUNGUS)),
                    new IslandTheme(
                            Material.MOSS_BLOCK,
                            Material.ROOTED_DIRT,
                            Material.DEEPSLATE,
                            List.of(Material.MOSS_CARPET, Material.SHORT_GRASS)),
                    new IslandTheme(
                            Material.END_STONE, Material.END_STONE, Material.OBSIDIAN, List.of()));

    static final int ISLAND_RADIUS = 3;
    static final int ISLAND_DEPTH = 6;

    /** Bed placement on a BedWars island, relative to the spawn's top block. */
    static final PerkTerrain.Pos BED_FOOT = new PerkTerrain.Pos(2, 1, 0);

    static final PerkTerrain.Pos BED_HEAD = new PerkTerrain.Pos(2, 1, 1);
    static final BlockFace BED_FACING = BlockFace.SOUTH;

    static final List<Material> BED_COLORS =
            List.of(
                    Material.RED_BED,
                    Material.BLUE_BED,
                    Material.LIME_BED,
                    Material.YELLOW_BED,
                    Material.LIGHT_BLUE_BED,
                    Material.MAGENTA_BED,
                    Material.ORANGE_BED,
                    Material.WHITE_BED,
                    Material.PINK_BED,
                    Material.CYAN_BED,
                    Material.PURPLE_BED,
                    Material.GREEN_BED,
                    Material.LIGHT_GRAY_BED,
                    Material.GRAY_BED,
                    Material.BROWN_BED,
                    Material.BLACK_BED);

    static Material bedMaterial(int index) {
        return BED_COLORS.get(Math.floorMod(index, BED_COLORS.size()));
    }

    /** Floating island with the two bed cells kept clear of plants. */
    static Map<PerkTerrain.Pos, Material> bedIsland(IslandTheme theme, RandomGenerator random) {
        Map<PerkTerrain.Pos, Material> plan = island(theme, random);
        plan.remove(BED_FOOT);
        plan.remove(BED_HEAD);
        return plan;
    }

    /**
     * A rounded top of {@link #ISLAND_RADIUS} tapering to a point {@link #ISLAND_DEPTH} below, with
     * scattered plants on top. The centre column is always solid, so the spawn stands on it.
     */
    static Map<PerkTerrain.Pos, Material> island(IslandTheme theme, RandomGenerator random) {
        Map<PerkTerrain.Pos, Material> plan = new LinkedHashMap<>();
        for (int layer = 0; layer <= ISLAND_DEPTH; layer++) {
            double fraction = 1.0 - (double) layer / (ISLAND_DEPTH + 1);
            double reach = (ISLAND_RADIUS + 0.45) * Math.sqrt(fraction);
            Material material = layer == 0 ? theme.top() : layer <= 2 ? theme.soil() : theme.core();
            for (int dx = -ISLAND_RADIUS; dx <= ISLAND_RADIUS; dx++) {
                for (int dz = -ISLAND_RADIUS; dz <= ISLAND_RADIUS; dz++) {
                    double distance = Math.hypot(dx, dz);
                    // Ragged edges below the top, never at the core.
                    double jitter = layer == 0 ? 0 : random.nextDouble() * 0.9;
                    // Each layer hangs under the one above, so nothing floats loose.
                    boolean covered =
                            layer == 0 || plan.containsKey(new PerkTerrain.Pos(dx, 1 - layer, dz));
                    if (distance == 0 || (covered && distance + jitter <= reach)) {
                        plan.put(new PerkTerrain.Pos(dx, -layer, dz), material);
                    }
                }
            }
        }
        if (!theme.decor().isEmpty()) {
            for (var cell : List.copyOf(plan.keySet())) {
                if (cell.y() != 0 || (cell.x() == 0 && cell.z() == 0)) continue;
                if (random.nextDouble() < 0.22) {
                    plan.put(
                            new PerkTerrain.Pos(cell.x(), 1, cell.z()),
                            theme.decor().get(random.nextInt(theme.decor().size())));
                }
            }
        }
        return plan;
    }

    // Forest.

    record TreeTheme(Material log, Material leaves) {}

    static final List<TreeTheme> TREE_THEMES =
            List.of(
                    new TreeTheme(Material.OAK_LOG, Material.OAK_LEAVES),
                    new TreeTheme(Material.BIRCH_LOG, Material.BIRCH_LEAVES),
                    new TreeTheme(Material.SPRUCE_LOG, Material.SPRUCE_LEAVES),
                    new TreeTheme(Material.JUNGLE_LOG, Material.JUNGLE_LEAVES),
                    new TreeTheme(Material.ACACIA_LOG, Material.ACACIA_LEAVES),
                    new TreeTheme(Material.DARK_OAK_LOG, Material.DARK_OAK_LEAVES),
                    new TreeTheme(Material.CHERRY_LOG, Material.CHERRY_LEAVES),
                    new TreeTheme(Material.OAK_LOG, Material.FLOWERING_AZALEA_LEAVES));

    static final int CROWN_RADIUS = 2;

    /**
     * Leaves around the trunk top: a walkable layer level with it (no corners), a full layer below
     * with ragged corners, and a small one under that. The trunk column itself is not included.
     */
    static Map<PerkTerrain.Pos, Material> crown(TreeTheme theme, RandomGenerator random) {
        Map<PerkTerrain.Pos, Material> plan = new LinkedHashMap<>();
        for (int dx = -CROWN_RADIUS; dx <= CROWN_RADIUS; dx++) {
            for (int dz = -CROWN_RADIUS; dz <= CROWN_RADIUS; dz++) {
                if (dx == 0 && dz == 0) continue;
                boolean corner = Math.abs(dx) == CROWN_RADIUS && Math.abs(dz) == CROWN_RADIUS;
                if (!corner) plan.put(new PerkTerrain.Pos(dx, 0, dz), theme.leaves());
                if (!corner || random.nextBoolean()) {
                    plan.put(new PerkTerrain.Pos(dx, -1, dz), theme.leaves());
                }
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    plan.put(new PerkTerrain.Pos(dx, -2, dz), theme.leaves());
                }
            }
        }
        return plan;
    }

    // Center.

    static final int CENTER_RADIUS = 3;

    /**
     * A floating stone-brick platform placed at the arena centre, level with pillar tops, tapering
     * two blocks underneath.
     */
    static Map<PerkTerrain.Pos, Material> centerPlatform() {
        Map<PerkTerrain.Pos, Material> plan = new LinkedHashMap<>();
        for (int dx = -CENTER_RADIUS; dx <= CENTER_RADIUS; dx++) {
            for (int dz = -CENTER_RADIUS; dz <= CENTER_RADIUS; dz++) {
                double distance = Math.hypot(dx, dz);
                if (distance <= CENTER_RADIUS + 0.45) {
                    Material top =
                            dx == 0 && dz == 0
                                    ? Material.SEA_LANTERN
                                    : Math.abs(dx) <= 1 && Math.abs(dz) <= 1
                                            ? Material.CHISELED_STONE_BRICKS
                                            : distance > CENTER_RADIUS - 0.5
                                                    ? Material.POLISHED_ANDESITE
                                                    : Material.STONE_BRICKS;
                    plan.put(new PerkTerrain.Pos(dx, 0, dz), top);
                }
                if (distance <= CENTER_RADIUS - 0.55) {
                    plan.put(new PerkTerrain.Pos(dx, -1, dz), Material.COBBLESTONE);
                }
                if (distance <= 1.5) {
                    plan.put(new PerkTerrain.Pos(dx, -2, dz), Material.DEEPSLATE);
                }
            }
        }
        return plan;
    }
}
