package me.petr1furious.potatominigames.games.party;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;

import java.util.*;

final class ColorFloorRound {
    static final Material[] COLORS = {
        Material.RED_CONCRETE,
        Material.BLUE_CONCRETE,
        Material.YELLOW_CONCRETE,
        Material.LIME_CONCRETE,
        Material.ORANGE_CONCRETE,
        Material.PURPLE_CONCRETE,
        Material.WHITE_CONCRETE,
        Material.BLACK_CONCRETE,
        Material.CYAN_CONCRETE,
        Material.PINK_CONCRETE,
        Material.GRAY_CONCRETE,
        Material.BROWN_CONCRETE,
        Material.GREEN_CONCRETE,
        Material.LIGHT_BLUE_CONCRETE,
        Material.LIGHT_GRAY_CONCRETE,
        Material.MAGENTA_CONCRETE,
        Material.RED_GLAZED_TERRACOTTA,
        Material.BLUE_GLAZED_TERRACOTTA,
        Material.YELLOW_GLAZED_TERRACOTTA,
        Material.LIME_GLAZED_TERRACOTTA,
        Material.ORANGE_GLAZED_TERRACOTTA,
        Material.PURPLE_GLAZED_TERRACOTTA,
        Material.WHITE_GLAZED_TERRACOTTA,
        Material.BLACK_GLAZED_TERRACOTTA,
        Material.CYAN_GLAZED_TERRACOTTA,
        Material.PINK_GLAZED_TERRACOTTA,
        Material.GRAY_GLAZED_TERRACOTTA,
        Material.BROWN_GLAZED_TERRACOTTA,
        Material.GREEN_GLAZED_TERRACOTTA,
        Material.LIGHT_BLUE_GLAZED_TERRACOTTA,
        Material.LIGHT_GRAY_GLAZED_TERRACOTTA,
        Material.MAGENTA_GLAZED_TERRACOTTA
    };
    static final String[] TITLES = {
        "red", "blue", "yellow", "lime", "orange", "purple",
        "white", "black", "cyan", "pink", "gray", "brown",
        "green", "light_blue", "light_gray", "magenta"
    };
    static final int RADIUS = 10;
    static final int WIDTH = 2 * RADIUS + 1;

    private final Material[][] cells = new Material[WIDTH][WIDTH];
    private final int target;
    private final List<Patch> safePatches;
    private final List<Patch> previousPatches;

    private record Patch(int x, int z) {
        boolean near(Patch other, int distance) {
            return Math.abs(x - other.x) < distance && Math.abs(z - other.z) < distance;
        }

        int distanceSquared(int px, int pz) {
            int dx = px - Math.clamp(px, x, x + 1), dz = pz - Math.clamp(pz, z, z + 1);
            return dx * dx + dz * dz;
        }
    }

    static boolean inside(int x, int z) {
        int dx = x - RADIUS, dz = z - RADIUS;
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    private ColorFloorRound(int target, ColorFloorRound previous, Random random) {
        this.target = target;
        previousPatches = previous == null ? List.of() : previous.safePatches;
        var older = previous == null ? List.<Patch>of() : previous.previousPatches;
        var choices = new ArrayList<Patch>();
        // A full block of separation from the last round prevents standing on
        // a seam to survive both drops. Also exclude the round before that.
        for (int x = 0; x < WIDTH - 1; x++)
            for (int z = 0; z < WIDTH - 1; z++) {
                if (!inside(x, z)
                        || !inside(x + 1, z)
                        || !inside(x, z + 1)
                        || !inside(x + 1, z + 1)) continue;
                var p = new Patch(x, z);
                if (previousPatches.stream().noneMatch(old -> p.near(old, 3))
                        && older.stream().noneMatch(old -> p.near(old, 2))) choices.add(p);
            }
        Collections.shuffle(choices, random);
        var selected = new ArrayList<Patch>();
        // Randomly spaced islands, independent of the target material's rarity.
        for (var p : choices) {
            if (selected.stream().noneMatch(other -> p.near(other, 6))) selected.add(p);
        }
        // Fill uncovered arcs from the same shuffled candidates, never anchor
        // a repair to the first or farthest perimeter tile.
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < WIDTH; z++) {
                if (!inside(x, z) || covered(selected, x, z)) continue;
                for (var p : choices)
                    if (p.distanceSquared(x, z) <= 64) {
                        selected.add(p);
                        break;
                    }
            }
        safePatches = List.copyOf(selected);
    }

    private static boolean covered(List<Patch> patches, int x, int z) {
        for (var p : patches) if (p.distanceSquared(x, z) <= 64) return true;
        return false;
    }

    static ColorFloorRound generate(int stage, Random random) {
        return generate(stage, random, null);
    }

    static ColorFloorRound generate(int stage, Random random, ColorFloorRound previous) {
        int count = colorCount(stage);
        var r = new ColorFloorRound(random.nextInt(count), previous, random);
        var palette = new ArrayList<>(List.of(COLORS).subList(0, count));
        palette.remove(r.target());
        Collections.shuffle(palette, random);
        for (int z = 0; z < WIDTH; ) {
            int height = random.nextInt(3, 7);
            for (int x = 0; x < WIDTH; ) {
                int width = random.nextInt(3, 8);
                int draw = random.nextInt(11);
                r.paint(
                        x,
                        z,
                        width,
                        height,
                        palette.get(draw < 5 ? 0 : draw < 8 ? 1 : draw < 10 ? 2 : 3));
                x += width;
            }
            z += height;
        }
        for (var p : r.safePatches) r.paint(p.x, p.z, 2, 2, r.target());

        // Allocate a distinct seed for every remaining material, then grow small
        // islands without overwriting a target or the last tile of another color.
        var counts = new EnumMap<Material, Integer>(Material.class);
        var spots = new ArrayList<Patch>();
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < WIDTH; z++) {
                var m = r.cells[x][z];
                if (m == null || m == r.target()) continue;
                counts.merge(m, 1, Integer::sum);
                spots.add(new Patch(x, z));
            }
        Collections.shuffle(spots, random);
        var it = spots.iterator();
        for (Material m : palette) {
            if (counts.containsKey(m)) continue;
            Patch seed;
            do {
                seed = it.next();
            } while (counts.get(r.cells[seed.x][seed.z]) <= 1);
            int width = random.nextInt(1, 3), height = random.nextInt(1, 3);
            for (int x = seed.x; x < Math.min(WIDTH, seed.x + width); x++)
                for (int z = seed.z; z < Math.min(WIDTH, seed.z + height); z++) {
                    Material old = r.cells[x][z];
                    if (old == null || old == r.target() || counts.get(old) <= 1) continue;
                    counts.merge(old, -1, Integer::sum);
                    counts.merge(m, 1, Integer::sum);
                    r.cells[x][z] = m;
                }
        }
        return r;
    }

    private void paint(int x, int z, int width, int height, Material material) {
        for (int dx = x; dx < Math.min(WIDTH, x + width); dx++)
            for (int dz = z; dz < Math.min(WIDTH, z + height); dz++)
                if (inside(dx, dz)) cells[dx][dz] = material;
    }

    static int choiceTicks(int stage) {
        return (int) Math.max(40, 120 - 16L * (Math.max(1, stage) - 1));
    }

    static int colorCount(int stage) {
        int round = Math.clamp(stage, 1, 9);
        return round <= 5 ? 8 + 2 * (round - 1) : 16 + 4 * (round - 5);
    }

    Material target() {
        return COLORS[target];
    }

    Component title() {
        Component color = I18n.tr("party.rounds.color_floor.color." + TITLES[target % 16]);
        return target < 16 ? color : I18n.tr("party.rounds.color_floor.color.glazed", color);
    }

    Material material(int x, int z) {
        return inside(x, z) ? cells[x][z] : Material.AIR;
    }

    boolean safe(double x, double y, double z) {
        return x >= 0
                && x < WIDTH
                && z >= 0
                && z < WIDTH
                && y >= 81
                && y <= 83
                && cells[(int) x][(int) z] == target();
    }
}
