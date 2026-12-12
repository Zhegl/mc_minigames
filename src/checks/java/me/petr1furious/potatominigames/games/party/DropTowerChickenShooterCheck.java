package me.petr1furious.potatominigames.games.party;

import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.player.ParticipantRegistry;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DropTowerChickenShooterCheck {
    public static void main(String[] args) throws ReflectiveOperationException {
        DropTowerRoutesCheck.generatedCourses();
        playerKeepsView();
        isolatedLanes();
        towerSky();
        finishTimesAndProgress();
        chickenWaves();
        chickenScoring();
        System.out.println(
                "Drop Tower landings and rankings, Chicken Shooter waves and scoring passed");
    }

    private static void playerKeepsView() throws ReflectiveOperationException {
        var map = new PartyArenaCheck.WorldMap();
        var world = map.world;
        UUID id = id(1);
        Location[] position = {new Location(world, 0, 199, 0, 123, -14)};
        boolean[] grounded = {false};
        Player player =
                (Player)
                        Proxy.newProxyInstance(
                                Player.class.getClassLoader(),
                                new Class<?>[] {Player.class},
                                (proxy, method, args) ->
                                        switch (method.getName()) {
                                            case "getUniqueId" -> id;
                                            case "getName" -> "Racer";
                                            case "getLocation" -> position[0].clone();
                                            case "getWorld" -> world;
                                            case "getGameMode" -> GameMode.SURVIVAL;
                                            case "isOnline" -> true;
                                            case "isDead" -> false;
                                            case "isOnGround" -> grounded[0];
                                            case "teleport" -> {
                                                position[0] = ((Location) args[0]).clone();
                                                yield true;
                                            }
                                            case "setFallDistance",
                                                    "setVelocity",
                                                    "playSound",
                                                    "sendActionBar",
                                                    "spawnParticle" ->
                                                    null;
                                            default -> throw new AssertionError(method);
                                        });
        Field server = Bukkit.class.getDeclaredField("server");
        server.setAccessible(true);
        Object original = server.get(null);
        try {
            server.set(
                    null,
                    Proxy.newProxyInstance(
                            Server.class.getClassLoader(),
                            new Class<?>[] {Server.class},
                            (proxy, method, args) -> {
                                if (method.getName().equals("getPlayer") && id.equals(args[0]))
                                    return player;
                                throw new AssertionError(method);
                            }));
            ParticipantRegistry participants = new ParticipantRegistry();
            participants.add(player);
            var services =
                    new SessionServices(
                            null,
                            null,
                            participants,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null);
            var round =
                    new DropTowerSession(services, null, PartyRoundContext.standalone(services));
            round.world = world;
            round.names.put(id, "Racer");
            round.names.put(id(2), "Second racer");
            round.connected.add(id);
            round.standings = new SurvivalStandings(Set.of(id));
            round.buildArena();
            identicalBuiltLanes(map, round.course);
            var spawn = round.spawn(0, 1);
            check(
                    spawn.getYaw() == 123 && spawn.getPitch() == -14,
                    "Opening spawn keeps the player's view");
            var start = round.course.pads().getFirst();
            Location takeoff =
                    new Location(
                            world,
                            start.x() + start.radius() + 1.4,
                            start.floor() + 1,
                            start.z() + .5,
                            95,
                            21);
            grounded[0] = true;
            position[0] = takeoff.clone();
            round.playTick(0);
            check(
                    position[0].equals(takeoff),
                    "Leaving the lip with the last grounded flag still set permits walking off");
            grounded[0] = false;
            var first = round.course.pads().get(1);
            var landing =
                    new Location(world, first.x() + .8, first.floor() + 1, first.z() + .9, -66, 31);
            position[0] = landing.clone();
            round.playTick(1);
            position[0] = landing.clone().add(0, -40, 0);
            round.playTick(2);
            check(
                    samePosition(position[0], spawn),
                    "An airborne fly-through cannot save a checkpoint");
            grounded[0] = true;
            position[0] = landing.clone();
            round.playTick(3);
            check(
                    position[0].equals(landing),
                    "A successful landing does not reposition or aim the player");
            position[0] = landing.clone().add(0, -40, 0);
            round.playTick(4);
            check(
                    samePosition(
                            position[0],
                            new Location(world, first.x() + .5, first.floor() + 1, first.z() + .5)),
                    "A miss returns to the latest checkpoint");
            check(
                    position[0].getYaw() == -66 && position[0].getPitch() == 31,
                    "Checkpoint retries keep the player's view");
            checkWindow(map, round.course, 0, 1);
            checkWindow(map, round.course, 1, 0);
            Location retry = position[0].clone();
            var skip = round.course.pads().get(3);
            position[0] = new Location(world, skip.x() + .5, skip.floor() + 1, skip.z() + .5);
            round.playTick(5);
            check(
                    samePosition(position[0], retry),
                    "Skipping to the dark preview restores the current checkpoint");
            for (int stage = 1; stage < round.course.jumps().size(); stage++) {
                var bars = round.course.jumps().get(stage).baffles();
                if (!bars.isEmpty()) {
                    var bar = bars.getFirst();
                    position[0] =
                            new Location(
                                    world,
                                    bar.minX() + .5,
                                    bar.floor() + 1,
                                    bar.minZ() + .5,
                                    72,
                                    34);
                    round.playTick(5 + stage);
                    var current = round.course.pads().get(stage);
                    check(
                            samePosition(
                                    position[0],
                                    new Location(
                                            world,
                                            current.x() + .5,
                                            current.floor() + 1,
                                            current.z() + .5)),
                            "A grounded baffle hit restores the current checkpoint");
                    check(
                            position[0].getYaw() == 72 && position[0].getPitch() == 34,
                            "Baffle retries preserve the view");
                }
                if (stage + 1 == DropTowerCourse.JUMPS) {
                    DropTowerTrack.show(Scenery.in(world), round.course, stage + 1);
                    checkWindow(map, round.course, 0, stage + 1);
                    break;
                }
                var next = round.course.pads().get(stage + 1);
                position[0] = new Location(world, next.x() + .5, next.floor() + 1, next.z() + .5);
                round.playTick(6 + stage);
                checkWindow(map, round.course, 0, stage + 1);
                checkWindow(map, round.course, 1, 0);
            }
        } finally {
            server.set(null, original);
        }
    }

    private static boolean samePosition(Location a, Location b) {
        return a.getWorld() == b.getWorld()
                && a.getX() == b.getX()
                && a.getY() == b.getY()
                && a.getZ() == b.getZ();
    }

    private static void identicalBuiltLanes(PartyArenaCheck.WorldMap map, DropTowerCourse course) {
        var first = DropTowerCourse.Lane.at(0);
        var second = DropTowerCourse.Lane.at(1);
        Map<String, Material> firstBlocks = new HashMap<>(), secondBlocks = new HashMap<>();
        for (var block : map.blocks.entrySet()) {
            String[] coords = block.getKey().split(":");
            int x = Integer.parseInt(coords[0]), z = Integer.parseInt(coords[2]);
            if (first.contains(x + .5, z + .5))
                firstBlocks.put(
                        (x - first.x()) + ":" + coords[1] + ":" + (z - first.z()),
                        block.getValue());
            else if (second.contains(x + .5, z + .5))
                secondBlocks.put(
                        (x - second.x()) + ":" + coords[1] + ":" + (z - second.z()),
                        block.getValue());
            else
                check(
                        x <= -16 || x >= second.x() + 16 || Math.abs(z) >= 16,
                        "Only distant scenery outside both lanes");
        }
        check(
                !firstBlocks.isEmpty() && firstBlocks.equals(secondBlocks),
                "Both racers must see the same blocks and cues after translating their lane"
                        + " origin");
        Set<String> solids = new HashSet<>();
        for (var pad : course.pads().subList(0, 3))
            for (int dx = -pad.radius(); dx <= pad.radius(); dx++)
                for (int dz = -pad.radius(); dz <= pad.radius(); dz++)
                    if (pad.tile(dx, dz))
                        solids.add((pad.x() + dx) + ":" + pad.floor() + ":" + (pad.z() + dz));
        check(
                solids.stream().noneMatch(cell -> firstBlocks.get(cell) == Material.GOLD_BLOCK),
                "Drop Tower platforms must not contain gold direction markers");
        for (var baffle : course.jumps().getFirst().baffles())
            for (int x = baffle.minX(); x <= baffle.maxX(); x++)
                for (int z = baffle.minZ(); z <= baffle.maxZ(); z++)
                    solids.add(x + ":" + baffle.floor() + ":" + z);
        check(
                firstBlocks.keySet().equals(solids),
                "The built lane must match the geometry used for route checks");
    }

    private static void checkWindow(
            PartyArenaCheck.WorldMap map, DropTowerCourse course, int index, int stage) {
        var lane = DropTowerCourse.Lane.at(index);
        for (int i = 0; i < course.pads().size(); i++) {
            var pad = course.pads().get(i);
            var tile = map.block(lane.x() + pad.x(), pad.floor(), lane.z() + pad.z()).getType();
            if (i == stage) check(tile != Material.AIR, "Checkpoint remains solid");
            else if (i == stage + 1)
                check(
                        tile == Material.SEA_LANTERN || tile == Material.VERDANT_FROGLIGHT,
                        "Next landing is lit");
            else if (i == stage + 2)
                check(tile == Material.GRAY_CONCRETE, "Second landing is muted");
            else check(tile == Material.AIR, "No invisible collision on other landings");
        }
        for (int i = 0; i < course.jumps().size(); i++)
            for (var bar : course.jumps().get(i).baffles())
                check(
                        map.block(lane.x() + bar.minX(), bar.floor(), lane.z() + bar.minZ())
                                        .getType()
                                == (i == stage ? Material.MAGENTA_CONCRETE : Material.AIR),
                        "Only active obstacles remain");
    }

    private static void isolatedLanes() {
        for (int i = 0; i < 12; i++) {
            var lane = DropTowerCourse.Lane.at(i);
            for (int j = 0; j < i; j++) {
                var other = DropTowerCourse.Lane.at(j);
                check(
                        Math.max(Math.abs(lane.x() - other.x()), Math.abs(lane.z() - other.z()))
                                >= 2 * DropTowerCourse.LANE_RADIUS + 2,
                        "Two lanes have distinct playable bounds");
            }
        }
    }

    private static void finishTimesAndProgress() {
        UUID fast = id(1), slow = id(2), tie = id(3), progress = id(4), start = id(5);
        Set<UUID> roster = Set.of(fast, slow, tie, progress, start);
        int last = DropTowerCourse.JUMPS;
        ParkourRace race = new ParkourRace(roster, last);
        check(!race.reach(progress, 2, 1), "A later pad cannot skip a checkpoint");
        check(race.reach(progress, 1, 5) && race.reset(progress), "First pad saves a checkpoint");
        check(race.checkpoint(progress) == 1, "Retry preserves the reached pad");
        for (int pad = 1; pad <= last; pad++) {
            check(race.reach(fast, pad, pad * 20L), "Fast finish");
            check(race.reach(tie, pad, pad * 20L), "Tied finish");
            check(race.reach(slow, pad, pad * 30L), "Slow finish");
        }
        PartyRoundResult result = race.result(roster);
        check(result.place(fast) == 1 && result.place(tie) == 1, "Exact tick ties share first");
        check(
                result.place(slow) == 3 && result.place(progress) == 4 && result.place(start) == 5,
                "Completion time precedes unfinished checkpoint progress");
        check(race.result(Set.of(slow, start)).place(slow) == 1, "Withdrawn players are excluded");
        race.close();
        check(!race.reach(start, 1, 200), "Closed race rejects progress");
    }

    private static void towerSky() {
        for (int racers : new int[] {1, 2, 4, 8, 12, 16}) {
            var course = DropTowerCourse.generate(new java.util.Random(racers));
            var lanes =
                    java.util.stream.IntStream.range(0, racers)
                            .mapToObj(DropTowerCourse.Lane::at)
                            .toList();
            Set<Integer> heights = new HashSet<>();
            DropTowerSky.draw(
                    (x, y, z, m) -> {
                        check(y >= -64 && y < 320, "Tower scenery within world build limits");
                        heights.add(y);
                        for (var lane : lanes)
                            check(
                                    Math.max(Math.abs(x - lane.x()), Math.abs(z - lane.z())) >= 16,
                                    "Leave clearance around every lane, including incomplete rows");
                    },
                    course,
                    racers);
            for (var pad : course.pads())
                check(
                        heights.stream().anyMatch(h -> Math.abs(h - pad.floor()) <= 12),
                        "Scenery along the full descent");
        }
    }

    private static void chickenWaves() {
        check(
                ChickenGallery.wave(0) == 0 && ChickenGallery.wave(99) == 0,
                "Opening birds stay five seconds");
        check(ChickenGallery.wave(100) == 1, "Every lane restocks on the same tick");
        Set<ChickenGallery.Motion> signatures = new HashSet<>();
        Set<Map<String, Material>> maps = new HashSet<>();
        for (var range : ChickenRange.values()) {
            var blocks = new HashMap<String, Material>();
            range.build(
                    (x, y, z, m) -> {
                        check(
                                Math.abs(x) <= 9 && z >= -5 && z <= 28,
                                "Decoration inside the lane allocation");
                        check(
                                y == 0 || Math.abs(x) >= 8 || z >= 22 || z <= -4,
                                "No blocks between deck and targets");
                        blocks.put(x + ":" + y + ":" + z, m);
                    });
            check(maps.add(blocks), "Every range has its own build");
            for (int x = -8; x <= 8; x++)
                for (int z = -4; z <= 22; z++) {
                    int high = Math.abs(x) == 8 || z == 22 ? 7 : z == -4 ? 2 : 0;
                    for (int y = 0; y <= high; y++)
                        check(
                                blocks.containsKey(x + ":" + y + ":" + z),
                                "Continuous floor and backstop");
                }
            var waves = ChickenGallery.waves(range);
            check(
                    signatures.add(waves.get(6).birds().getFirst().motion()),
                    "Every map has a signature flight");
            check(waves.equals(ChickenGallery.waves(range)), "Identical paths for all players");
            chickenPaths(waves);
        }
    }

    private static void chickenPaths(List<ChickenGallery.Wave> waves) {
        var opener = waves.getFirst();
        var center = opener.birds().getFirst();
        check(
                center.at(0).x() == 0
                        && center.at(50).equals(center.at(0))
                        && center.at(0).z() <= 8,
                "Close centered opener");
        var late = waves.getLast();
        check(
                late.scale() >= 1.45 && opener.scale() > late.scale(),
                "Even the final targets are enlarged");
        check(late.ticks() == 140 && late.ticks() > opener.ticks(), "Extra time for complex paths");
        check(
                late.birds().getFirst().depth() <= 10
                        && late.birds().getFirst().period() >= 110
                        && late.birds().getFirst().at(0).z() != late.birds().getFirst().at(20).z(),
                "Later chickens change depth at a manageable speed and range");
        var moves = new HashSet<ChickenGallery.Motion>();
        int elapsed = 0;
        for (int i = 0; i < waves.size(); i++) {

            var wave = waves.get(i);
            check(i == 0 || wave.ticks() >= waves.get(i - 1).ticks(), "Wave windows never shorten");
            check(
                    ChickenGallery.wave(elapsed) == i
                            && ChickenGallery.wave(elapsed + wave.ticks() - 1) == i,
                    "Every lane uses the same wave window");
            check(
                    wave.birds().size() == opener.birds().size(),
                    "Equal target count in each lane and wave");
            moves.add(wave.birds().getFirst().motion());
            for (int tick = 0; tick < wave.ticks(); tick++) {
                var positions = new java.util.ArrayList<ChickenGallery.Position>();
                for (var bird : wave.birds()) {
                    var at = bird.at(tick);
                    var next = bird.at(tick + 1);
                    check(
                            Math.abs(at.x()) < 7
                                    && at.z() > 4
                                    && at.z() < 21
                                    && at.y() >= -.84
                                    && at.y() < 4,
                            "In bounds for every tick, including vertical motion");
                    check(
                            Math.hypot(
                                            Math.hypot(next.x() - at.x(), next.z() - at.z()),
                                            next.y() - at.y())
                                    < .68,
                            "No jumps between successive target positions");
                    for (var other : positions)
                        check(
                                Math.max(Math.abs(other.x() - at.x()), Math.abs(other.z() - at.z()))
                                        > .4 * wave.scale(),
                                "Hitboxes remain separate");
                    positions.add(at);
                }
            }
            elapsed += wave.ticks();
        }
        check(moves.size() == 10, "Distinct choreography for every wave");
        check(
                elapsed == ChickenGallery.DURATION_TICKS && elapsed == 1200,
                "The round clock includes the complete final wave");
    }

    private static void chickenScoring() {
        UUID one = id(1), two = id(2), three = id(3), spectator = id(4);
        UUID firstBird = id(11), secondBird = id(12), expired = id(13);
        ChickenGallery gallery = new ChickenGallery(List.of(one, two, three));
        gallery.addBird(firstBird, one);
        gallery.addBird(secondBird, two);
        gallery.addBird(expired, one);
        gallery.removeBird(expired);
        check(
                !gallery.hit(two, firstBird) && !gallery.hit(spectator, firstBird),
                "Only the lane owner can score");
        check(!gallery.hit(one, expired), "A despawned target cannot score");
        check(
                gallery.hit(one, firstBird) && !gallery.hit(one, firstBird),
                "A bird scores exactly once");
        check(gallery.hit(two, secondBird), "Same scoring for every lane");
        PartyRoundResult ranking = gallery.result(Set.of(one, two, three, spectator));
        check(gallery.score(one) == 1 && gallery.score(two) == 1, "Each bird is worth one point");
        check(
                ranking.place(one) == 1 && ranking.place(two) == 1 && ranking.place(three) == 3,
                "Equal scores share place and zero scores remain eligible");
        check(
                ranking.place(spectator) == 0 && gallery.result(Set.of(two)).place(one) == 0,
                "Spectators and withdrawn players cannot place");
    }

    private static UUID id(long value) {
        return new UUID(0, value);
    }

    private static void check(boolean pass, String description) {
        if (!pass) throw new AssertionError(description);
    }
}
