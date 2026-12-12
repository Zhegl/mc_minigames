package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.PartyScoringCheck.check;

import org.bukkit.Material;

import java.util.*;

final class PartyMapsCheck {
    private static void foundations(java.util.function.Consumer<Scenery> draw, int[][] feet) {
        var map = new PartyArenaCheck.WorldMap();
        draw.accept(Scenery.in(map.world));
        for (var foot : feet) {
            int x = foot[0], y = foot[1], z = foot[2];
            check(map.block(x, y, z).getType() != Material.AIR, "Scenery anchor is present");
            boolean grounded = false;
            for (int depth = 1; depth <= 7; depth++) {
                if (map.block(x, y - depth, z).getType() == Material.AIR) break;
                for (int side : new int[] {-2, 2})
                    if (map.block(x + side, y - depth, z).getType() != Material.AIR
                            && map.block(x, y - depth, z + side).getType() != Material.AIR)
                        grounded = true;
            }
            check(grounded, "Scenery connects to terrain or a plinth at " + Arrays.toString(foot));
        }
    }

    // Compare silhouettes after rotating each quadrant into the same local frame.
    private static void panorama(String name, java.util.function.Consumer<Scenery> draw, int near) {
        var sides = new ArrayList<Set<String>>();
        for (int i = 0; i < 4; i++) sides.add(new HashSet<>());
        draw.accept(
                (x, y, z, m) -> {
                    int distance = Math.max(Math.abs(x), Math.abs(z));
                    check(distance >= near, "Scenery intrusion on " + name);
                    int quadrant = Math.abs(x) > Math.abs(z) ? (x < 0 ? 1 : 3) : (z > 0 ? 0 : 2);
                    int u =
                            switch (quadrant) {
                                case 0 -> x;
                                case 1 -> z;
                                case 2 -> -x;
                                default -> -z;
                            };
                    if (Math.abs(u) < distance) sides.get(quadrant).add(u + ":" + y);
                });
        check(
                new HashSet<>(sides).size() == 4
                        && sides.stream().allMatch(side -> side.size() > 40),
                "Four distinct silhouettes on " + name);
    }

    static void run() {
        for (var layout : TntRunArena.Layout.values()) {
            var w = new PartyArenaCheck.WorldMap();
            panorama(layout.name(), b -> RunScenery.draw(b, layout), 31);
            var arena = new TntRunArena(w.world, layout);
            arena.build();
            for (int n = 1; n <= 16; n++)
                for (int i = 0; i < n; i++) {
                    var spawn = arena.spawn(i, n);
                    check(
                            w.block(spawn.getBlockX(), spawn.getBlockY() - 1, spawn.getBlockZ())
                                            .getType()
                                    == Material.TNT,
                            "Supported TNT spawn on " + layout);
                }
            var masks = new HashSet<Set<String>>();
            for (int layer = 0; layer < 3; layer++) {
                int y = TntRunArena.FLOORS[layer];
                var mask = new HashSet<String>();
                int tnt = 0, lights = 0;
                for (int x = -21; x <= 21; x++)
                    for (int z = -21; z <= 21; z++) {
                        var material = w.block(x, y, z).getType();
                        if (material == Material.AIR) continue;
                        mask.add(x + ":" + z);
                        if (material == Material.TNT) tnt++;
                        if (material == Material.SEA_LANTERN
                                || material == Material.OCHRE_FROGLIGHT) lights++;
                        var feet = new org.bukkit.Location(w.world, x + .5, y + 1, z + .5);
                        arena.step(feet, 0, 6);
                        check(
                                w.block(x, y, z).getType() == Material.RED_CONCRETE,
                                "All surfaces warn: " + layout + " " + material);
                    }
                System.out.println(
                        layout
                                + " floor "
                                + layer
                                + ": "
                                + mask.size()
                                + " tiles, "
                                + tnt
                                + " TNT");
                check(
                        mask.size() > 500 && tnt > 180 && mask.size() - tnt > 60,
                        "Substantial mixed running surface");
                check(layer == 0 || lights >= 10, "Shaded running layers have distributed lights");
                check(masks.add(mask), "Every level has distinct routes");
                var queue = new ArrayDeque<int[]>();
                queue.add(new int[] {0, 0});
                var unreached = new HashSet<>(mask);
                while (!queue.isEmpty()) {
                    var tile = queue.removeFirst();
                    int x = tile[0], z = tile[1];
                    if (!unreached.remove(x + ":" + z)) continue;
                    queue.add(new int[] {x - 1, z});
                    queue.add(new int[] {x + 1, z});
                    queue.add(new int[] {x, z - 1});
                    queue.add(new int[] {x, z + 1});
                }
                check(
                        unreached.isEmpty(),
                        "Disconnected " + layout + " " + layer + " " + unreached);
                arena.tick(6);
                for (int x = -21; x <= 21; x++)
                    for (int z = -21; z <= 21; z++)
                        check(w.block(x, y, z).getType() == Material.AIR, "Every tile falls");
            }
        }
        for (var layout : PvpArena.Layout.values()) {
            var w = new PartyArenaCheck.WorldMap();
            panorama(layout.name(), b -> BattleHorizon.draw(b, layout), 26);
            new PvpArena(w.world, layout).build();
            for (int s : new int[] {-1, 1})
                for (int t : new int[] {-1, 1}) {
                    for (int[] spot :
                            new int[][] {{0, 0}, {12 * s, 0}, {0, 12 * t}, {7 * s, 7 * t}}) {
                        for (int y = 81; y <= 82; y++)
                            check(
                                    w.world.getBlockAt(spot[0], y, spot[1]).getType()
                                            == Material.AIR,
                                    "Clear bonus on " + layout);
                    }
                }
        }
        int[] total = {0};
        Set<Map<String, Material>> scenes = new HashSet<>();
        for (var layout : HoleWallLayout.values()) {
            panorama(layout.name(), b -> HoleWallBackdrop.draw(b, layout), 24);
            var scene = new HashMap<String, Material>();
            HoleWallBackdrop.draw(
                    (x, y, z, m) -> {
                        check(
                                Math.max(Math.abs(x), Math.abs(z)) >= 24,
                                "Distant backdrop on " + layout);
                        check(
                                y < 0 || y > 5 || Math.min(Math.abs(x), Math.abs(z)) >= 8,
                                "Open sightline on " + layout);
                        scene.put(x + ":" + y + ":" + z, m);
                    },
                    layout);
            check(!scene.isEmpty() && scenes.add(scene), "Unique backdrop for " + layout);
        }
        foundations(
                PartyLandscapes::village,
                new int[][] {{-3, -2, 29}, {-30, -4, -19}, {15, -2, -30}});
        foundations(PartyLandscapes::sumo, new int[][] {{8, 0, 31}, {-31, 0, -5}, {19, -3, -30}});
        foundations(
                PartyLandscapes::festival, new int[][] {{-16, -3, 25}, {16, -3, 25}, {34, -6, 22}});
        foundations(PartyLandscapes::foundry, new int[][] {{-4, -5, 35}, {-34, -6, 16}});
        panorama("Rhino", Badlands::draw, 24);
        panorama("Color Floor", PartyLandscapes::festival, 22);
        panorama("Sumo", PartyLandscapes::sumo, 22);
        panorama("Anvils", PartyLandscapes::foundry, 26);
        panorama("Mob Count", PartyLandscapes::village, 22);
        Badlands.draw(
                (x, y, z, m) -> {
                    check(x * x + z * z >= 26 * 26, "Rhino gorge stays beyond play");
                    total[0]++;
                });
        check(total[0] > 0, "Gorge rendered");
        for (int seed = 0; seed < 12; seed++) {
            var course = new ParkourCourse(new Random(seed));
            int lanes = seed + 1;
            var start = course.island(0);
            var rear = new HashMap<ParkourCourse.Pos, Material>();
            total[0] = 0;
            ParkourSky.draw(
                    (x, y, z, m) -> {
                        check(
                                x < -1
                                        || x > lanes * ParkourCourse.PITCH - 1
                                        || z < -1
                                        || z > course.end(),
                                "Background must be outside the sealed course");
                        check(y >= 0 && y <= ParkourCourse.TOP, "Background within build height");
                        if (z < -1) rear.put(new ParkourCourse.Pos(x, y, z), m);
                        total[0]++;
                    },
                    course,
                    lanes,
                    seed);
            check(total[0] > 0 && total[0] < 30000, "Bounded sky build");
            for (int lane = 0; lane < lanes; lane++) {
                int center = lane * ParkourCourse.PITCH + (int) start.centerX();
                for (int x = center - 4; x <= center + 4; x++) {
                    check(
                            rear.get(new ParkourCourse.Pos(x, start.y() + 9, start.z() - 13))
                                    != null,
                            "The grandstand canopy spans each start, including mirrored starts");
                    for (int y = 1; y <= 6; y++)
                        check(
                                !rear.containsKey(
                                        new ParkourCourse.Pos(x, start.y() + y, start.z() - 8)),
                                "Unobstructed view of the seating from the start");
                }
            }
        }
        var ids = List.of(new UUID(1, 1), new UUID(1, 2), new UUID(1, 3));
        for (var scene : ShaftScenery.values()) {
            var w = new PartyArenaCheck.WorldMap();
            var shafts = new ToolRaceArena(w.world, ids);
            var track = new ToolRaceTrack(ids, ToolRaceTrack.generate(new Random(33)));
            shafts.build(track, scene);
            for (var id : ids) {
                var at = shafts.spawn(id);
                for (int d = 0; d < 50; d++)
                    check(
                            w.block(at.getBlockX(), 80 - d, at.getBlockZ()).getType()
                                    == track.block(d),
                            "Unobstructed " + scene + " shaft");
            }
        }
        for (var studio : MemoryStudio.values()) {
            var w = new PartyArenaCheck.WorldMap();
            var arena = new BuildMemoryArena(w.world, ids, studio);
            arena.build();
            for (int size : new int[] {5, 7, 5}) {
                arena.resize(size);
                arena.screens(true);
                for (var id : ids) {
                    var at = arena.reviewCenter(id);
                    check(arena.capture(id).isEmpty(), "Decoration outside " + studio + " model");
                    for (int y = 81; y <= 88; y++) {
                        Material m = w.block(at.getBlockX() + 6, y, at.getBlockZ()).getType();
                        check(m != Material.BARRIER && m != Material.AIR, "Enclosed private model");
                    }
                }
                arena.screens(false);
            }
        }
        for (var scene : VoteStage.values()) {
            var w = new PartyArenaCheck.WorldMap();
            var b = Scenery.in(w.world).at(0, 80, 0);
            scene.build(b);
            for (int x = -13; x <= 13; x++)
                for (int z = -9; z <= 9; z++)
                    for (int y = 81; y <= 84; y++)
                        check(
                                w.world.getBlockAt(x, y, z).getType() == Material.AIR,
                                "Decor outside voting lanes");
            VoteStage.scores(b, 3, 5);
            check(
                    w.world.getBlockAt(-3, 85, 11).getType() == Material.OCHRE_FROGLIGHT
                            && w.world.getBlockAt(5, 85, -11).getType() == Material.SEA_LANTERN,
                    "Revealed tally lights");
            VoteStage.scores(b, 0, 0);
            check(
                    w.world.getBlockAt(-1, 85, 11).getType() == Material.RED_TERRACOTTA
                            && w.world.getBlockAt(1, 85, -11).getType() == Material.BLUE_TERRACOTTA,
                    "Tally clears for new ballot");
        }
    }
}
