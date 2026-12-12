package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.ColorFloorRound.*;
import static me.petr1furious.potatominigames.games.party.PartyScoringCheck.check;

import java.util.*;

public final class ColorFloorCheck {
    public static void main(String[] args) {
        check(
                ColorFloorRound.COLORS.length == 32
                        && new HashSet<>(List.of(ColorFloorRound.COLORS)).size() == 32,
                "Thirty-two distinct floor materials");
        for (int i = 0; i < 32; i++)
            check(
                    ColorFloorRound.COLORS[i]
                            .name()
                            .endsWith(i < 16 ? "_CONCRETE" : "_GLAZED_TERRACOTTA"),
                    "First sixteen concrete colors, then sixteen glazed terracotta colors");
        check(
                ColorFloorRound.choiceTicks(1) == 88
                        && ColorFloorRound.choiceTicks(3) == 76
                        && ColorFloorRound.choiceTicks(6) == 58
                        && ColorFloorRound.choiceTicks(100) == 34,
                "Bounded timings");
        check(RADIUS == 16, "Thirty-three blocks across");
        var world = new PartyArenaCheck.WorldMap();
        var arena = new ColorFloorArena(world.world);
        var finalRound = ColorFloorRound.generate(12, new Random(91));
        arena.show(finalRound, false);
        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++)
                check(
                        (world.block(x, 80, z).getType() != org.bukkit.Material.AIR)
                                == (x * x + z * z <= RADIUS * RADIUS),
                        "A filled disk before the first collapse");
        for (int count = 2; count <= 16; count++)
            for (int i = 0; i < count; i++) {
                var spawn = arena.spawn(i, count);
                check(
                        world.block(spawn.getBlockX(), 80, spawn.getBlockZ()).getType()
                                != org.bukkit.Material.AIR,
                        "Every player starts over a solid tile");
            }
        arena.show(finalRound, true);
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < WIDTH; z++)
                check(
                        world.block(x - RADIUS, 80, z - RADIUS).getType()
                                == (finalRound.material(x, z) == finalRound.target()
                                        ? finalRound.target()
                                        : org.bukkit.Material.AIR),
                        "Only the target-colored tiles remain after the floor collapses");
        Set<org.bukkit.Material> targets = new HashSet<>();
        Map<Locale, Set<String>> titles =
                Map.of(
                        Locale.ENGLISH,
                        new HashSet<>(),
                        Locale.forLanguageTag("ru"),
                        new HashSet<>());
        for (int seed = 0; seed < 200; seed++) {
            var r = ColorFloorRound.generate(12, new Random(seed * 7919L));
            targets.add(r.target());
            titles.forEach(
                    (locale, names) ->
                            names.add(
                                    me.petr1furious.potatominigames.i18n.I18n.plain(
                                            r.title(), locale)));
        }
        check(targets.size() == 32, "Every concrete and glazed variant can be the target");
        for (var names : titles.values())
            check(
                    names.size() == 32 && names.stream().noneMatch(n -> n.contains("party.rounds")),
                    "All thirty-two target names are distinct and localized");
        for (int stage : new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 12})
            for (int seed = 0; seed < 20; seed++) {
                var r = ColorFloorRound.generate(stage, new Random(seed));
                var counts = new HashMap<org.bukkit.Material, Integer>();
                boolean[][] seen = new boolean[WIDTH][WIDTH];
                List<Integer> areas = new ArrayList<>();
                for (int x = 0; x < WIDTH; x++)
                    for (int z = 0; z < WIDTH; z++) {
                        if (!ColorFloorRound.inside(x, z)) {
                            check(
                                    r.material(x, z) == org.bukkit.Material.AIR
                                            && !r.safe(x + .5, 81, z + .5),
                                    "Void outside the circle");
                            continue;
                        }
                        counts.merge(r.material(x, z), 1, Integer::sum);
                        double nearest = Double.POSITIVE_INFINITY;
                        for (int tx = 0; tx < WIDTH; tx++)
                            for (int tz = 0; tz < WIDTH; tz++)
                                if (r.material(tx, tz) == r.target())
                                    nearest = Math.min(nearest, Math.hypot(tx - x, tz - z));
                        check(nearest <= 8, "Target remains reachable on the shortest countdown");
                        if (r.material(x, z) == r.target())
                            check(r.safe(x + .5, 82, z + .5), "Jump above target safe");
                        if (seen[x][z]) continue;
                        var queue = new ArrayDeque<int[]>();
                        queue.add(new int[] {x, z});
                        seen[x][z] = true;
                        int area = 0;
                        while (!queue.isEmpty()) {
                            var c = queue.remove();
                            area++;
                            for (var d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                                int nx = c[0] + d[0], nz = c[1] + d[1];
                                if (nx >= 0
                                        && nx < WIDTH
                                        && nz >= 0
                                        && nz < WIDTH
                                        && !seen[nx][nz]
                                        && r.material(nx, nz) == r.material(x, z)) {
                                    seen[nx][nz] = true;
                                    queue.add(new int[] {nx, nz});
                                }
                            }
                        }
                        areas.add(area);
                    }
                check(
                        counts.size()
                                == Map.of(
                                                1, 8, 2, 10, 3, 12, 4, 14, 5, 16, 6, 20, 7, 24, 8,
                                                28, 9, 32, 12, 32)
                                        .get(stage),
                        "More actual colors appear as the game progresses");
                check(
                        Collections.max(counts.values()) >= 3 * Collections.min(counts.values()),
                        "Some colors are meaningfully rarer");
                check(
                        Collections.max(areas) >= 20 && Collections.min(areas) <= 6,
                        "Large and small coherent patches");
                check(!r.safe(-1, 81, 0) && !r.safe(0, 90, 0), "Outside arena/height unsafe");
            }
        for (int seed = 0; seed < 100; seed++) {
            var random = new Random(seed);
            ColorFloorRound last = null, older = null;
            for (int stage = 1; stage <= 12; stage++) {
                var r = ColorFloorRound.generate(stage, random, last);
                var safe = new ArrayList<int[]>();
                for (int x = 0; x < WIDTH; x++)
                    for (int z = 0; z < WIDTH; z++)
                        if (r.material(x, z) == r.target()) {
                            safe.add(new int[] {x, z});
                            for (int dx = -1; dx <= 1; dx++)
                                for (int dz = -1; dz <= 1; dz++)
                                    check(
                                            last == null
                                                    || !last.safe(x + dx + .5, 81, z + dz + .5),
                                            "A step is required after each drop");
                            check(
                                    older == null || !older.safe(x + .5, 81, z + .5),
                                    "No repeats after one intervening stage");
                        }
                for (int x = 0; x < WIDTH; x++)
                    for (int z = 0; z < WIDTH; z++)
                        if (ColorFloorRound.inside(x, z)) {
                            int nearest = Integer.MAX_VALUE;
                            for (var p : safe) {
                                int dx = x - p[0], dz = z - p[1];
                                nearest = Math.min(nearest, dx * dx + dz * dz);
                            }
                            check(nearest <= 64, "Every disc tile can reach a safe patch");
                        }
                check(
                        safe.size() <= (stage > 6 ? 24 : 80),
                        "A small fraction of the disc remains safe");
                older = last;
                last = r;
            }
        }
        System.out.println("Color floor passed");
    }
}
