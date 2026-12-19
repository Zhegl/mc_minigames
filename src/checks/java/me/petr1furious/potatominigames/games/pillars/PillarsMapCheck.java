package me.petr1furious.potatominigames.games.pillars;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.List;
import java.util.Map;
import java.util.Random;

/** Pure map geometry: no Bukkit server, worlds or timing. */
public final class PillarsMapCheck {
    public static void main(String[] args) {
        check(
                PillarsMap.parse("islands, nope,islands,forest")
                        .equals(List.of(PillarsMap.ISLANDS, PillarsMap.FOREST)),
                "Map lists skip unknown and repeated IDs and keep their order");
        check(
                PillarsMap.parse("").equals(List.of(PillarsMap.CLASSIC)),
                "An empty map list falls back to classic");
        check(
                PillarsMap.validList(PillarsMap.ALL) && !PillarsMap.validList("classic,moon"),
                "Configured lists are validated against known maps");
        check(
                PillarsMap.parse(PillarsMap.PILLAR_ONLY).stream().allMatch(PillarsMap::hasPillar),
                "The lucky-block default only keeps maps with a pillar column");
        check(
                !PillarsMap.BEDWARS.hasPillar() && PillarsMap.IDS.contains("bedwars"),
                "BedWars is a non-pillar island map included in the map pool");
        check(
                PillarsMap.ISLANDS.spacing == 2.125
                        && PillarsMap.FOREST.spacing == 1.875
                        && PillarsMap.CENTER.spacing == 2.0
                        && PillarsMap.BEDWARS.spacing == 2.75,
                "Map spacings double edge-to-edge gaps for islands/forest/center and triple for"
                        + " bedwars");

        Map<PerkTerrain.Pos, Material> ring = PillarsMap.portalRing();
        check(ring.size() == 24, "The portal ring fills a 5×5 square around the pillar");
        check(!ring.containsKey(new PerkTerrain.Pos(0, 0, 0)), "The pillar keeps its own column");
        check(
                ring.values().stream().allMatch(material -> material == Material.END_PORTAL),
                "The ring is made of portal blocks");
        check(
                !PillarsMap.inPortalRing(3, 0) && PillarsMap.inPortalRing(-2, 2),
                "Ring membership matches its Chebyshev radius");

        double deathHeight = 160.0;
        int portalY = PillarsMap.portalY(deathHeight);
        check(portalY > deathHeight, "The portal layer sits above the kill zone");
        check(
                PillarsMap.crossesPortal(portalY + 3.2, deathHeight - 0.5, portalY),
                "A fall faster than one block per move still hits the layer");
        check(
                PillarsMap.crossesPortal(portalY + 0.4, portalY + 0.2, portalY),
                "Feet inside the portal block count");
        check(
                !PillarsMap.crossesPortal(portalY + 5, portalY + 1.5, portalY),
                "Falling above the layer does not trigger it");
        check(PillarsMap.portalY(160.3) == 162, "A fractional kill height rounds up");

        for (long seed = 0; seed < 200; seed++) {
            for (PillarsMap.IslandTheme theme : PillarsMap.ISLAND_THEMES) {
                Map<PerkTerrain.Pos, Material> island = PillarsMap.island(theme, new Random(seed));
                check(
                        island.get(new PerkTerrain.Pos(0, 0, 0)) == theme.top(),
                        "Every island has solid ground under the spawn");
                check(
                        !island.containsKey(new PerkTerrain.Pos(0, 1, 0)),
                        "Nothing grows where the player spawns");
                for (int layer = 0; layer <= PillarsMap.ISLAND_DEPTH; layer++) {
                    check(
                            island.containsKey(new PerkTerrain.Pos(0, -layer, 0)),
                            "The centre column reaches the island's bottom");
                }
                for (var cell : island.keySet()) {
                    check(
                            Math.hypot(cell.x(), cell.z()) <= PillarsMap.ISLAND_RADIUS + 0.45
                                    && cell.y() >= -PillarsMap.ISLAND_DEPTH
                                    && cell.y() <= 1,
                            "Islands stay within their nominal bounds");
                    if (cell.y() == 1) {
                        check(
                                island.containsKey(new PerkTerrain.Pos(cell.x(), 0, cell.z())),
                                "Plants stand on the top layer");
                    } else if (cell.y() < 0) {
                        check(
                                island.containsKey(
                                        new PerkTerrain.Pos(cell.x(), cell.y() + 1, cell.z())),
                                "Every island layer is covered by the one above");
                    }
                }
                double gap = 8.0 * PillarsMap.ISLANDS.spacing - (2 * PillarsMap.ISLAND_RADIUS + 1);
                check(gap == 10.0, "Neighbouring islands keep a 10-block edge-to-edge gap (2x)");
                double bedwarsGap =
                        8.0 * PillarsMap.BEDWARS.spacing - (2 * PillarsMap.ISLAND_RADIUS + 1);
                check(bedwarsGap == 15.0, "BedWars islands keep a 15-block edge-to-edge gap (3x)");

                Map<PerkTerrain.Pos, Material> bedIsland =
                        PillarsMap.bedIsland(theme, new Random(seed));
                check(
                        !bedIsland.containsKey(PillarsMap.BED_FOOT)
                                && !bedIsland.containsKey(PillarsMap.BED_HEAD),
                        "Bed cells on a BedWars island are kept clear of plants");
                check(
                        bedIsland.containsKey(
                                        new PerkTerrain.Pos(
                                                PillarsMap.BED_FOOT.x(),
                                                0,
                                                PillarsMap.BED_FOOT.z()))
                                && bedIsland.containsKey(
                                        new PerkTerrain.Pos(
                                                PillarsMap.BED_HEAD.x(),
                                                0,
                                                PillarsMap.BED_HEAD.z())),
                        "Both halves of the bed rest on solid island top blocks");
                check(
                        !(PillarsMap.BED_FOOT.x() == 0 && PillarsMap.BED_FOOT.z() == 0)
                                && !(PillarsMap.BED_HEAD.x() == 0 && PillarsMap.BED_HEAD.z() == 0),
                        "The bed does not occupy the player's spawn block");
            }
            for (PillarsMap.TreeTheme theme : PillarsMap.TREE_THEMES) {
                Map<PerkTerrain.Pos, Material> crown = PillarsMap.crown(theme, new Random(seed));
                check(
                        crown.keySet().stream().noneMatch(cell -> cell.x() == 0 && cell.z() == 0),
                        "The crown leaves the trunk column to the log");
                check(
                        crown.keySet().stream().noneMatch(cell -> cell.y() > 0),
                        "Nothing in the crown is above the player's feet");
                check(
                        crown.keySet().stream().filter(cell -> cell.y() == 0).count() == 20,
                        "The walkable layer is a 5×5 square without corners and trunk");
                check(
                        crown.values().stream().allMatch(material -> material == theme.leaves()),
                        "The crown is made of the theme's leaves");
            }
        }
        Map<PerkTerrain.Pos, Material> center = PillarsMap.centerPlatform();
        check(
                center.get(new PerkTerrain.Pos(0, 0, 0)) == Material.SEA_LANTERN,
                "The center platform has a beacon-like lantern in the middle");
        check(
                center.keySet().stream().noneMatch(cell -> cell.y() > 0),
                "Nothing on the center platform rises above pillar-top height");
        for (var cell : center.keySet()) {
            if (cell.y() < 0) {
                check(
                        center.containsKey(new PerkTerrain.Pos(cell.x(), cell.y() + 1, cell.z())),
                        "Every underside block of the center platform sits under the layer above");
            }
        }
        double twoPlayerRadius = 8.0 * PillarsMap.CENTER.spacing / 2.0;
        check(
                twoPlayerRadius - PillarsMap.CENTER_RADIUS - 1.0 == 4.0,
                "Even with two players, pillars keep a 4-block edge-to-edge gap to the central"
                        + " platform (2x)");
        check(
                PillarsMap.BED_COLORS.size() >= 16
                        && PillarsMap.bedMaterial(0) == PillarsMap.bedMaterial(16),
                "Bed colors cycle cleanly across up to 16 players");
        check(
                PerkProtractor.transpose(BlockFace.SOUTH) == BlockFace.EAST
                        && PerkProtractor.transpose(BlockFace.EAST) == BlockFace.SOUTH
                        && PerkProtractor.transpose(BlockFace.NORTH) == BlockFace.WEST
                        && PerkProtractor.transpose(BlockFace.WEST) == BlockFace.NORTH,
                "Protractor reflects horizontal bed facings across X=Z");
        PerkTerrain.Pos origin = new PerkTerrain.Pos(0, 200, 0);
        PerkTerrain.Pos footT = PerkProtractor.transpose(PillarsMap.BED_FOOT, origin);
        PerkTerrain.Pos headT = PerkProtractor.transpose(PillarsMap.BED_HEAD, origin);
        BlockFace facingT = PerkProtractor.transpose(PillarsMap.BED_FACING);
        check(
                headT.x() - footT.x() == facingT.getModX()
                        && headT.y() == footT.y()
                        && headT.z() - footT.z() == facingT.getModZ(),
                "Transposed BedWars bed halves stay adjacent in the reflected facing direction");
        System.out.println("PillarsMapCheck: OK");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
