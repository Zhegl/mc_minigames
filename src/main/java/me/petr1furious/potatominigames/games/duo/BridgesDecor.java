package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.BridgesRound.EDGE;

import static org.bukkit.Material.*;

import me.petr1furious.potatominigames.games.party.Landmarks;
import me.petr1furious.potatominigames.games.party.Scenery;

import org.bukkit.Material;

/** Classic islands in deck coordinates. Rotate the whole design, including asymmetric landmarks. */
final class BridgesDecor {
    private static final int[] SIDES = {-1, 1};
    private final BridgesPlatform base;
    private final Material team;
    private final Material trim;

    private BridgesDecor(BridgesPlatform base, Material team) {
        this.base = base;
        this.team = team;
        trim = team == RED_CONCRETE ? RED_TERRACOTTA : BLUE_TERRACOTTA;
    }

    static void draw(Scenery blocks, BridgesPlatform platform) {
        new BridgesDecor(platform, BLUE_CONCRETE).island(blocks);
        new BridgesDecor(platform, RED_CONCRETE).island(blocks.turn(2));
    }

    private void island(Scenery b) {
        foundation(b);
        // Local X runs along the crossbar. Negative Z faces the approaching player.
        var gate = b.at(base.goalX() + 3, 0, base.goalZ(1)).turn(3);
        crown(gate);
        switch (base) {
            case PLAZA -> shrine(gate);
            case BASTION -> keep(gate);
            case RING -> sun(gate);
            case ATOLL -> galleon(gate);
            case VAULT -> citadel(gate);
            case LIGHTHOUSE -> harbour(b, gate);
            case GLACIER -> summit(gate);
        }
    }

    /** Frame the existing opening. The supports keep their footprint below the capitals. */
    private void crown(Scenery gate) {
        Material frame =
                switch (base) {
                    case PLAZA -> MANGROVE_WOOD;
                    case BASTION -> CHISELED_STONE_BRICKS;
                    case RING -> CHISELED_SANDSTONE;
                    case ATOLL -> STRIPPED_JUNGLE_WOOD;
                    case VAULT -> POLISHED_BLACKSTONE_BRICKS;
                    case LIGHTHOUSE -> DARK_PRISMARINE;
                    case GLACIER -> PACKED_ICE;
                };
        Material lamp =
                switch (base) {
                    case VAULT -> PEARLESCENT_FROGLIGHT;
                    case ATOLL, GLACIER, LIGHTHOUSE -> SEA_LANTERN;
                    default -> OCHRE_FROGLIGHT;
                };
        gate.line(-3, 6, -1, 3, 6, -1, team);
        for (int s : SIDES) {
            int x = 3 * s;
            gate.put(x, base.goalLevel() + 1, 0, frame);
            gate.put(x, 4, 0, trim);
            gate.line(2 * s, 5, 0, 4 * s, 5, 0, frame);
            gate.put(x, 5, -1, lamp);
            gate.put(4 * s, 6, 0, trim);
            gate.put(2 * s, 6, -1, GOLD_BLOCK);
            gate.put(x, 6, 1, frame);
        }
        gate.put(0, 6, -1, lamp);
    }

    // Follow the exact outline of each walkable column, even around the arcs and detached pads.
    private void foundation(Scenery b) {
        Material rock =
                switch (base) {
                    case PLAZA -> STONE_BRICKS;
                    case BASTION -> TUFF_BRICKS;
                    case RING -> CUT_SANDSTONE;
                    case ATOLL -> PRISMARINE;
                    case VAULT -> POLISHED_BLACKSTONE_BRICKS;
                    case LIGHTHOUSE -> ANDESITE;
                    case GLACIER -> PACKED_ICE;
                };
        Material seam =
                switch (base) {
                    case PLAZA -> DARK_OAK_PLANKS;
                    case BASTION -> DEEPSLATE_TILES;
                    case RING -> WAXED_OXIDIZED_CUT_COPPER;
                    case ATOLL, LIGHTHOUSE -> DARK_PRISMARINE;
                    case VAULT -> PURPUR_PILLAR;
                    case GLACIER -> BLUE_ICE;
                };
        for (int d = EDGE + 1; d <= base.lastX(); d++) {
            for (int z = -BridgesPlatform.WIDTH; z <= BridgesPlatform.WIDTH; z++) {
                int y = base.surface(d, z);
                if (y == BridgesPlatform.GAP) continue;
                int rim = base.rim(d, z);
                int floor = base.tunnel(d, z) ? base.goalLevel() : Math.min(y, 0);
                if (rim <= 1) floor--;
                int lane = Math.abs(z);
                int hash = Math.floorMod(37 * d + 17 * lane + 13 * d * lane, 23);
                int taper =
                        Math.min(Math.min(d - EDGE, base.lastX() + 1 - d), Math.max(1, 7 - lane));
                int depth = 2 + taper + hash % 3;
                if (base == BridgesPlatform.GLACIER) depth += hash % 5;
                if (base == BridgesPlatform.RING && d >= 21 && d <= 26) depth = 2 + hash % 2;
                for (int n = 1; n <= depth; n++) {
                    Material block =
                            switch (n) {
                                case 1 -> hash % 6 == 0 ? SEA_LANTERN : seam;
                                case 2 -> hash % 5 == 0 ? trim : rock;
                                default -> n >= depth - 1 || (hash + n) % 7 == 0 ? seam : rock;
                            };
                    b.put(d, floor - n, z, block);
                }
                if (hash % 9 == 0) {
                    Material tip =
                            switch (base) {
                                case GLACIER -> LIGHT_BLUE_STAINED_GLASS;
                                case VAULT -> AMETHYST_BLOCK;
                                case ATOLL -> lane % 2 == 0 ? CYAN_TERRACOTTA : PINK_TERRACOTTA;
                                case RING -> GOLD_BLOCK;
                                default -> MOSSY_STONE_BRICKS;
                            };
                    b.line(d, floor - depth, z, d, floor - depth - 1, z, tip);
                }
                if (rim == 2
                        && y == base.goalLevel()
                        && Math.abs(d - base.goalX()) == 2
                        && Math.abs(z - base.goalZ(1)) == 2) b.put(d, y, z, OCHRE_FROGLIGHT);
                if (y == 0 && d == EDGE + 1 && lane == 1) b.put(d, 0, z, SEA_LANTERN);
                if (rim > 2 && y == 0) paving(b, d, z, lane);
                if (lane > 2
                        && lane % 3 == 0
                        && (d == EDGE + 1 || d == base.lastX() || lane >= 6 && d % 4 == 0)) {
                    b.put(d, floor - 1, z, trim);
                    b.put(d, floor - 2, z, SEA_LANTERN);
                    b.put(d, floor - 3, z, rock);
                    b.line(d, floor - 4, z, d, floor - 5, z, seam);
                }
            }
        }
    }

    private void paving(Scenery b, int d, int z, int lane) {
        if (d == EDGE + 1 || d == base.lastX()) return;
        switch (base) {
            case PLAZA -> {
                if (lane > 2 && lane < 6)
                    b.put(d, 0, z, (d + lane) % 4 == 0 ? CHISELED_STONE_BRICKS : POLISHED_ANDESITE);
                if (lane == 2 && d % 4 == 0) b.put(d, 0, z, GOLD_BLOCK);
            }
            case BASTION -> {
                if (lane == 3 && d % 3 == 0) b.put(d, 0, z, CHISELED_STONE_BRICKS);
                if (lane == 6) b.put(d, 0, z, trim);
            }
            case RING -> {
                if ((d == 20 || d == 27) && lane == 4) b.put(d, 0, z, GOLD_BLOCK);
                if (d >= 21 && d <= 26 && lane < 5) b.put(d, 0, z, WAXED_OXIDIZED_CUT_COPPER);
            }
            case ATOLL -> {
                if (lane == 3) b.put(d, 0, z, d % 3 == 0 ? SEA_LANTERN : STRIPPED_JUNGLE_WOOD);
                if (lane == 4) b.put(d, 0, z, DARK_PRISMARINE);
            }
            case VAULT -> {
                if (lane == 4 || d == 22 && lane < 4) b.put(d, 0, z, POLISHED_BLACKSTONE_BRICKS);
                if (lane == 4 && d % 3 == 1) b.put(d, 0, z, PEARLESCENT_FROGLIGHT);
            }
            case LIGHTHOUSE -> {
                if (lane == 3) b.put(d, 0, z, SPRUCE_PLANKS);
                if (z == -5) b.put(d, 0, z, d % 3 == 0 ? SEA_LANTERN : team);
            }
            case GLACIER -> {
                if (lane == 2 && d <= 21) b.put(d, 0, z, d % 2 == 0 ? SEA_LANTERN : team);
            }
        }
    }

    private void flag(Scenery b) {
        b.line(0, 0, 0, 0, 6, 0, DARK_OAK_FENCE);
        b.put(0, 7, 0, GOLD_BLOCK);
        for (int x = 1; x <= 7; x++) {
            int z = x >= 3 && x <= 5 ? -1 : 0;
            int top = x >= 4 ? 5 : 6;
            b.put(x, top, z, team);
            b.put(x, top - 2, z, trim);
            if (x < 6) b.put(x, top - 1, z, x == 2 ? WHITE_CONCRETE : team);
        }
    }

    private void shrine(Scenery gate) {
        gate.box(-6, 7, 0, 6, 7, 0, MANGROVE_WOOD);
        for (int s : SIDES) {
            gate.line(s * 5, 7, 0, s * 5, 6, 0, IRON_CHAIN);
            gate.put(s * 5, 5, 0, SHROOMLIGHT);

            // A leaning cherry tree on a separate garden island.
            var tree = gate.at(12 * s, 4, 7);
            Landmarks.crag(tree, 4, 10, STONE, MOSS_BLOCK);
            int h = s == 1 ? 9 : 7;
            tree.line(0, 0, 0, -s, 4, 0, CHERRY_WOOD);
            tree.line(-s, 4, 0, s, h, 0, CHERRY_WOOD);
            for (int branch : SIDES) {
                tree.line(0, 4, 0, branch * 4, h - 2, branch, CHERRY_WOOD);
                tree.at(branch * 4, h - 1, branch).shell(3, 2, 3, CHERRY_LEAVES);
                tree.at(branch * 2, h, -2).shell(3, 2, 2, CHERRY_LEAVES);
                tree.line(branch * 4, h - 2, branch, branch * 4, h - 4, branch, CHERRY_LEAVES);
            }
            tree.at(s, h + 2, 0).shell(4, 2, 3, CHERRY_LEAVES);
            tree.line(0, 1, -1, 0, 1, -2, MOSSY_STONE_BRICKS);
            tree.put(0, 2, -2, SHROOMLIGHT);
            tree.put(0, 3, -2, DARK_PRISMARINE);
            for (int k : SIDES) {
                tree.at(2 * k, 1, 1).shell(1, 1, 2, CHERRY_LEAVES);
                tree.line(2 * k, 0, -2, 2 * k, -2, -2, MOSS_BLOCK);
            }
            gate.line(s * 7, 8, 0, s * 7, 6, 0, IRON_CHAIN);
            gate.put(s * 7, 5, 0, OCHRE_FROGLIGHT);
        }
        pagodaRoof(gate.at(0, 8, 1), 7);
        gate.box(-3, 11, 0, 3, 13, 2, SMOOTH_QUARTZ);
        for (int x = -3; x <= 3; x++)
            gate.line(x, 11, -1, x, 13, -1, x % 2 == 0 ? OCHRE_FROGLIGHT : MANGROVE_WOOD);
        pagodaRoof(gate.at(0, 14, 1), 5);
        gate.line(0, 17, 1, 0, 20, 1, DARK_PRISMARINE);
        gate.put(0, 19, 1, GOLD_BLOCK);
    }

    private void pagodaRoof(Scenery b, int radius) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -4; z <= 4; z++) {
                int edge = Math.max(Math.abs(x) - radius + 4, Math.abs(z));
                int rise = (Math.abs(x) == radius && Math.abs(z) >= 3) ? 1 : 0;
                int y = (4 - edge) * 2 / 3 + rise;
                b.put(x, y, z, edge == 4 ? DEEPSLATE_TILES : DARK_PRISMARINE);
                if (edge == 3) b.put(x, y - 1, z, team);
                if (edge == 0) b.put(x, y + 1, z, DEEPSLATE_TILES);
                if (rise > 0 && Math.abs(z) == 4) b.put(x, y + 1, z, GOLD_BLOCK);
            }
    }

    private void keep(Scenery gate) {
        for (int s : SIDES) {
            var tower = gate.at(10 * s, 0, 12);
            Landmarks.crag(tower.at(0, -4, 0), 4, 8, DEEPSLATE_BRICKS, TUFF_BRICKS);
            Landmarks.turret(tower, 11, STONE_BRICKS, trim);
            for (int x = -3; x <= 3; x++)
                for (int z = -3; z <= 3; z++) {
                    int r = x * x + z * z;
                    if (r < 7 || r > 12) continue;
                    tower.put(x, 9, z, team);
                    if (x == 0 || z == 0) continue;
                    tower.put(x, 10, z, CHISELED_STONE_BRICKS);
                    if (Math.abs(z) == 3) tower.line(x, 0, z, x, 7, z, ANDESITE);
                }
            tower.put(0, 8, -3, GOLD_BLOCK);
            tower.line(0, 3, -3, 0, 7, -3, team);
            flag(tower.at(0, 22, 0).turn(s == 1 ? 0 : 2));
            gate.line(3 * s, 7, 0, 8 * s, 7, 11, DEEPSLATE_BRICKS);
            gate.line(3 * s, 8, 0, 8 * s, 8, 11, TUFF_BRICKS);
            gate.line(3 * s, 9, 0, 8 * s, 9, 11, team);
        }
        gate.box(-4, 7, 0, 4, 9, 1, STONE_BRICKS);
        for (int x = -4; x <= 4; x += 2) gate.box(x, 10, 0, x, 10, 1, CHISELED_STONE_BRICKS);
        for (int x = -4; x <= 4; x += 2) {
            gate.put(x, 8, -1, DEEPSLATE_BRICKS);
            gate.put(x, 9, -1, STONE_BRICKS);
        }
        // Heraldic shield above the two entrances.
        for (int y = 8; y <= 13; y++) {
            int w = Math.min(3, y - 8);
            for (int i = -w; i <= w; i++)
                gate.put(
                        i,
                        y,
                        -1,
                        Math.abs(i) == w || y == 13
                                ? GOLD_BLOCK
                                : i == 0 || y == 11 ? SMOOTH_QUARTZ : team);
        }
        for (int s : SIDES) {
            var wall = gate.at(s * 5, 0, -6);
            wall.line(0, 0, 0, 0, 3, 0, STONE_BRICKS);
            wall.line(s, 0, 0, s, 3, 0, STONE_BRICKS);
            wall.put(0, 2, 0, team);
            wall.put(s, 3, 0, OCHRE_FROGLIGHT);
        }
    }

    private void sun(Scenery gate) {
        for (int s : SIDES) {
            gate.line(s * 4, 7, 0, s * 6, 7, 0, WAXED_OXIDIZED_CUT_COPPER);
            gate.line(s * 6, 7, 0, s * 7, 8, 0, GOLD_BLOCK);
            gate.put(s * 5, 6, 0, CHISELED_SANDSTONE);
        }
        var disk = gate.at(0, 13, 2);
        for (int x = -7; x <= 7; x++)
            for (int y = -7; y <= 7; y++) {
                double r = Math.hypot(x, y);
                if (r >= 5 && r < 7.5) {
                    disk.put(x, y, 0, r < 6 ? GOLD_BLOCK : CUT_SANDSTONE);
                    disk.put(x, y, 1, WAXED_CUT_COPPER);
                    if (r >= 6 && r < 7)
                        disk.put(
                                x,
                                y,
                                -1,
                                Math.min(Math.abs(x), Math.abs(y)) == 2
                                        ? SEA_LANTERN
                                        : WAXED_OXIDIZED_CUT_COPPER);
                }
                if (Math.abs(x) + Math.abs(y) <= 3) {
                    disk.put(
                            x,
                            y,
                            -1,
                            Math.abs(x) + Math.abs(y) == 3 ? GOLD_BLOCK : OCHRE_FROGLIGHT);
                    if (Math.abs(x) + Math.abs(y) <= 1) disk.put(x, y, -2, SHROOMLIGHT);
                }
            }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            for (int n = 7; n <= (i % 3 == 0 ? 11 : 9); n++) {
                if (i == 9 && n > 7) continue;
                disk.put(
                        (int) Math.round(n * Math.cos(a)),
                        (int) Math.round(n * Math.sin(a)),
                        0,
                        n == 7 ? team : GOLD_BLOCK);
            }
        }
        for (int s : SIDES) {
            gate.line(0, 7, 0, s * 4, 7, 0, CHISELED_SANDSTONE);
            var spire = gate.at(s * 11, 0, 10);
            Landmarks.crag(spire, 3, 10, SANDSTONE, CUT_SANDSTONE);
            for (int h = 1; h <= 13; h++) {
                int w = h < 3 ? 2 : h >= 12 ? 0 : 1;
                spire.box(
                        -w,
                        h,
                        -w,
                        w,
                        h,
                        w,
                        h == 3 || h == 10 ? GOLD_BLOCK : h == 11 ? team : SMOOTH_SANDSTONE);
                if (w == 1 && h >= 4 && h <= 9)
                    spire.put(0, h, -1, h % 3 == 0 ? SEA_LANTERN : DARK_PRISMARINE);
            }
            spire.put(0, 14, 0, GOLD_BLOCK);
            spire.put(0, 16, 0, OCHRE_FROGLIGHT);
        }
    }

    private void galleon(Scenery gate) {
        var hull = gate.at(0, 8, 8);
        for (int x = -10; x <= 10; x++) {
            int n = Math.abs(x);
            int height = Math.max(0, (n - 6) / 2);
            int width = Math.min(3, (11 - n) / 2);
            hull.box(x, height - 4, -width / 2, x, height - 4, width / 2, DARK_OAK_WOOD);
            hull.box(x, height - 3, -width, x, height, width, SPRUCE_PLANKS);
            hull.put(x, height - 2, -width, n % 3 == 1 ? OCHRE_FROGLIGHT : DARK_OAK_PLANKS);
            hull.line(x, height, -width, x, height, width, team);
            if (n < 9) hull.put(x, height + 1, -width, DARK_OAK_FENCE);
        }
        hull.line(8, 1, 0, 14, 5, 0, STRIPPED_SPRUCE_WOOD);
        hull.line(14, 5, 0, 4, 11, 0, DARK_OAK_FENCE);
        for (int s : SIDES) {
            hull.line(s * 8, 2, -1, s * 10, 4, -1, STRIPPED_SPRUCE_WOOD);
            hull.put(s * 10, 5, -1, SHROOMLIGHT);
        }
        for (int s : SIDES) {
            var mast = hull.at(4 * s, 0, 0);
            int h = s < 0 ? 14 : 11;
            mast.line(0, 1, 0, 0, h + 1, 0, DARK_OAK_WOOD);
            mast.line(-4, h, 0, 4, h, 0, STRIPPED_SPRUCE_WOOD);
            for (int y = 3; y < h; y++) {
                int z = -1 - (int) Math.round(2 * Math.sin(Math.PI * (y - 3) / (h - 3)));
                int w = y < 5 ? 2 : 3;
                for (int x = -w; x <= w; x++) {
                    boolean skull =
                            Math.abs(x) <= 2 && y >= 8 && y <= 11 && !(y == 11 && Math.abs(x) == 2)
                                    || y == 7 && Math.abs(x) <= 1;
                    boolean eye = y == 9 && Math.abs(x) == 1;
                    Material canvas =
                            s < 0
                                    ? skull && !eye ? BONE_BLOCK : GRAY_CONCRETE
                                    : y % 3 == 0 ? team : WHITE_CONCRETE;
                    mast.put(x, y, z, Math.abs(x) == w ? trim : canvas);
                }
            }
            var palm = gate.at(s * 14, 3, 6);
            Landmarks.crag(palm, 3, 8, PRISMARINE, SMOOTH_SANDSTONE);
            var trunk = palm.turn(s == 1 ? 0 : 2);
            int height = s == 1 ? 9 : 7;
            Landmarks.palm(trunk, height);
            trunk.at(3, height, 0).shell(3, 1, 3, JUNGLE_LEAVES);
            trunk.put(2, height - 1, 1, BROWN_TERRACOTTA);
            for (int x = -2; x <= 2; x++)
                palm.put(x, 1, -2, Math.abs(x) == 1 ? PINK_TERRACOTTA : PRISMARINE_BRICKS);
        }
        flag(hull.at(-4, 15, 0));
        gate.line(-4, 7, 0, 4, 7, 0, STRIPPED_JUNGLE_WOOD);
        for (int s : SIDES) gate.line(s * 4, 7, 0, s * 6, 7, 5, DARK_OAK_FENCE);
    }

    private void citadel(Scenery gate) {
        for (int s : SIDES) {
            for (int i = 0; i < 2; i++) {
                int height = i == 0 ? 19 : 12;
                var spire = gate.at(s * (8 + 5 * i), 0, 12 + i * 2);
                Landmarks.crag(spire.at(0, -3, 0), 3, 11, BLACKSTONE, DEEPSLATE_BRICKS);
                for (int h = -3; h < height; h++) {
                    int w = h < 4 ? 2 : h < height - 4 ? 1 : 0;
                    spire.box(
                            -w, h, -w, w, h, w, h % 6 == 0 ? POLISHED_BLACKSTONE_BRICKS : OBSIDIAN);
                    spire.put(0, h, -w, h % 6 == 0 ? GOLD_BLOCK : h > 3 ? PURPUR_PILLAR : team);
                    if (w > 0 && h % 6 == 0) spire.line(-w, h, -w, w, h, -w, GOLD_BLOCK);
                }
                spire.put(0, height, 0, PEARLESCENT_FROGLIGHT);
                spire.put(0, height + 1, 0, AMETHYST_BLOCK);
                spire.line(0, height - 2, 0, 0, height - 6, -3, CRYING_OBSIDIAN);
            }
            gate.line(s * 3, 7, 0, s * 8, 13, 11, OBSIDIAN);
            gate.line(s * 3, 8, 0, s * 8, 14, 11, GOLD_BLOCK);
            gate.line(s * 4, 8, 1, s * 4, 5, 1, IRON_CHAIN);
            gate.put(s * 4, 4, 1, PEARLESCENT_FROGLIGHT);
        }
        for (int s : SIDES) {
            gate.line(s * 6, 6, 0, s * 6, 11, 0, OBSIDIAN);
            gate.put(s * 6, 12, 0, AMETHYST_BLOCK);
            gate.put(s * 6, 5, 0, GOLD_BLOCK);
            gate.line(s * 3, 6, 0, s * 6, 9, 0, POLISHED_BLACKSTONE_BRICKS);
        }
        gate.box(-3, 7, 0, 3, 7, 1, POLISHED_BLACKSTONE_BRICKS);
        gate.line(-2, 8, 0, 2, 8, 0, GOLD_BLOCK);
        var jewel = gate.at(0, 15, 2);
        for (int y = -5; y <= 5; y++) {
            int width = Math.min(4, 1 + (5 - Math.abs(y)) * 3 / 4);
            for (int x = -width; x <= width; x++) {
                int depth = width - Math.abs(x);
                Material facet =
                        x == -1
                                ? PEARLESCENT_FROGLIGHT
                                : x < 0 ? AMETHYST_BLOCK : PURPLE_STAINED_GLASS;
                jewel.line(x, y, -depth, x, y, depth, facet);
                if (Math.abs(x) == width) jewel.put(x, y, 0, CRYING_OBSIDIAN);
                if (y == -x / 2) jewel.put(x, y, -depth - 1, GOLD_BLOCK);
            }
        }
        jewel.put(0, -6, 0, END_ROD);
        jewel.put(0, 6, 0, END_ROD);
    }

    private void harbour(Scenery b, Scenery gate) {
        var tower = b.at(24, 0, 0);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                int r = x * x + z * z;
                if (r > 5) continue;
                tower.put(x, 8, z, DEEPSLATE_TILES);
                if (r >= 4) tower.put(x, 9, z, DARK_OAK_FENCE);
                else
                    tower.line(
                            x,
                            9,
                            z,
                            x,
                            11,
                            z,
                            r == 2
                                    ? WAXED_OXIDIZED_CUT_COPPER
                                    : r == 0 ? OCHRE_FROGLIGHT : YELLOW_STAINED_GLASS);
                tower.put(x, 12, z, team);
                if (r <= 2) tower.put(x, 13, z, DARK_PRISMARINE);
            }
        tower.put(0, 14, 0, GOLD_BLOCK);
        flag(tower.at(0, 15, 0).turn(3));
        gate.line(-4, 7, 0, 4, 7, 0, DARK_PRISMARINE);
        for (int side : SIDES) {
            gate.line(side * 4, 8, 0, 0, 10, 0, SMOOTH_QUARTZ);
            gate.line(side * 4, 9, 0, 0, 11, 0, team);
        }
        // Airship anchored offshore, clear of the offset goal and beacon.
        var ship = gate.at(18, 14, 11);
        Landmarks.airship(ship, SMOOTH_SANDSTONE, team);
        for (int x = -4; x <= 4; x++) {
            ship.put(x, 0, -5, trim);
            ship.put(x, 1, -5, team);
        }
        ship.put(0, 1, -6, GOLD_BLOCK);
        for (int j = 0; j < 3; j++) {
            var gull = gate.at(-6 - 4 * j, 13 + (j % 2) * 3, 7 - j);
            gull.put(0, 0, 0, SMOOTH_QUARTZ);
            for (int s : SIDES) gull.line(s, 1, 0, s * 2, 1, 1, WHITE_CONCRETE);
        }
    }

    private void summit(Scenery gate) {
        for (int s : SIDES) {
            var ridge = gate.at(s * 9, 0, 13);
            Landmarks.crag(ridge, 5, 11, PACKED_ICE, SNOW_BLOCK);
            for (int i = 0; i < 3; i++) {
                int peak = i == 0 ? (s == 1 ? 18 : 15) : i == 1 ? 11 : 8;
                var ice = ridge.at(i == 0 ? 0 : i == 1 ? 4 * s : -3 * s, 0, i == 2 ? -2 : 0);
                for (int h = 0; h <= peak; h++) {
                    int radius = (peak - h) / 4;
                    int lean = s * h / 5;
                    for (int x = -radius; x <= radius; x++)
                        for (int z = -radius; z <= radius; z++) {
                            int r = Math.abs(x) + Math.abs(z);
                            if (r > radius) continue;
                            Material facet =
                                    h >= peak - 3 || h % 4 == peak % 4 && r == radius
                                            ? SNOW_BLOCK
                                            : x == 0
                                                    ? BLUE_ICE
                                                    : x * s < 0
                                                            ? PACKED_ICE
                                                            : LIGHT_BLUE_STAINED_GLASS;
                            ice.put(x + lean, h, z, facet);
                        }
                }
            }
            var fir = ridge.at(-s, 0, -3);
            fir.line(0, 0, 0, 0, 10, 0, SPRUCE_LOG);
            for (int y = 3; y <= 11; y += 2) {
                int w = 1 + (11 - y) / 3;
                for (int x = -w; x <= w; x++)
                    for (int z = -w; z <= w; z++) {
                        int r = Math.abs(x) + Math.abs(z);
                        if (r == 0 || r > w) continue;
                        fir.put(x, y, z, SPRUCE_LEAVES);
                        if (r == w) fir.put(x, y + 1, z, SNOW_BLOCK);
                    }
            }
            fir.put(0, 11, 0, SPRUCE_LEAVES);
            fir.put(0, 12, 0, SNOW_BLOCK);
        }
        for (int s : SIDES) {
            gate.line(s * 3, 7, 0, s * 6, 8, 0, BLUE_ICE);
            gate.line(s * 5, 7, 0, s * 5, 5, 0, LIGHT_BLUE_STAINED_GLASS);
            gate.put(s * 6, 9, 0, SNOW_BLOCK);
        }
        // Longhorn skull with a stepped muzzle and upward-curving horns.
        gate.box(-3, 8, 0, 3, 11, 2, BONE_BLOCK);
        gate.box(-2, 12, 0, 2, 12, 2, CALCITE);
        gate.box(-1, 7, -2, 1, 9, 0, QUARTZ_BRICKS);
        for (int s : SIDES) {
            gate.put(s, 8, -3, DEEPSLATE_TILES);
            gate.put(2 * s, 9, -1, SEA_LANTERN);
            gate.line(s, 10, -1, 3 * s, 11, -1, CALCITE);
            gate.line(s * 3, 10, 1, s * 6, 11, 1, STRIPPED_SPRUCE_WOOD);
            gate.line(s * 6, 11, 1, s * 7, 14, 0, STRIPPED_DARK_OAK_WOOD);
            gate.line(s * 3, 7, 0, s, 7, 0, team);
        }
    }
}
