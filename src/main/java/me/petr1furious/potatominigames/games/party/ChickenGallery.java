package me.petr1furious.potatominigames.games.party;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

/** Repeatable target paths and a score table shared by all the lanes. */
final class ChickenGallery {
    private static final int[] WAVE_TICKS = {100, 100, 90, 90, 80, 80, 80, 70, 70, 60};
    static final int DURATION_TICKS = Arrays.stream(WAVE_TICKS).sum();

    static List<Wave> waves(ChickenRange range) {
        return IntStream.range(0, WAVE_TICKS.length).mapToObj(i -> pattern(range, i)).toList();
    }

    private final Map<UUID, Integer> scores = new LinkedHashMap<>();
    private final Map<UUID, UUID> owners = new HashMap<>();

    ChickenGallery(Collection<UUID> players) {
        players.forEach(id -> scores.put(id, 0));
    }

    static int wave(long elapsed) {
        int index = 0;
        for (int ticks : WAVE_TICKS) {
            if (elapsed < ticks) return index;
            elapsed -= ticks;
            index++;
        }
        return index;
    }

    private static Wave pattern(ChickenRange range, int wave) {
        if (wave == 0)
            return new Wave(
                    WAVE_TICKS[0],
                    1.9,
                    List.of(
                            new Bird(Motion.STILL, 0, 7, 100, 0),
                            new Bird(Motion.STILL, -3, 9, 100, 0),
                            new Bird(Motion.STILL, 3, 9, 100, 0)));

        // Stagger depth so even birds crossing the full width cannot collide.
        int period = 108 - 5 * wave;
        double depth = 8 + wave * .5;
        return new Wave(
                WAVE_TICKS[wave],
                Math.max(.9, 1.63 - wave * .085),
                List.of(
                        new Bird(range.motion(wave, 0), 0, depth, period, 0),
                        new Bird(range.motion(wave, 1), -4.15, depth + 3.3, period + 7, .33),
                        new Bird(range.motion(wave, 2), 4.15, depth + 6.6, period + 3, .67)));
    }

    record Wave(int ticks, double scale, List<Bird> birds) {}

    record Position(double x, double y, double z) {}

    enum Motion {
        STILL,
        PECK,
        HOP,
        GLIDE,
        ORBIT,
        ZIGZAG,
        RUSH,
        EIGHT,
        CROSS,
        DIVE,
        FLUTTER,
        BOUNCE,
        SPIRAL,
        SWELL
    }

    record Bird(Motion motion, double center, double depth, int period, double phase) {
        Position at(long age) {
            double t = (phase + age / (double) period) % 1;
            double angle = t * 2 * Math.PI;
            double sin = Math.sin(angle), cos = Math.cos(angle);
            double span = center == 0 ? 3.3 : 2.3;
            double jump = t * 3 % 1;
            return switch (motion) {
                case STILL -> new Position(center, 0, depth);
                // Short bursts with time to take aim during the pauses.
                case PECK ->
                        new Position(
                                center + span * .7 * Math.clamp(sin * 1.7, -1., 1.),
                                -.63 + .18 * Math.cos(6 * angle),
                                depth + .5 * cos);
                case HOP ->
                        new Position(
                                center + span * sin,
                                -.68 + 7.6 * jump * (1 - jump),
                                depth + .85 * cos);
                case GLIDE ->
                        new Position(
                                center + span * sin,
                                .4 + .35 * cos,
                                depth + 1.05 * Math.sin(angle + .6));
                case ORBIT -> new Position(center + span * cos, .9 + 1.35 * sin, depth + .75 * cos);
                case ZIGZAG ->
                        new Position(
                                center + span * triangle(t * 2),
                                -.25 + .55 * Math.abs(sin),
                                depth + 1.15 * triangle(t + .25));
                case RUSH ->
                        new Position(
                                center + span * .52 * Math.sin(2 * angle),
                                -.22 + .55 * sin,
                                depth + 1.15 * Math.tanh(2 * cos));
                case EIGHT ->
                        new Position(
                                center + span * sin,
                                .82 + 1.26 * Math.sin(2 * angle),
                                depth + .9 * cos);
                case CROSS -> new Position(5.6 * sin, .95 + 1.4 * cos, depth + .72 * sin);
                // Farm: scramble along the ground, then flap over an imaginary fence.
                case FLUTTER ->
                        new Position(
                                center + span * triangle(t),
                                -.65 + Math.max(0, -cos) * (2.4 + .3 * Math.sin(6 * angle)),
                                depth + .8 * sin);
                // Canyon: bounce off opposite sides of the gallery at different heights.
                case BOUNCE ->
                        new Position(5.8 * triangle(t), -.45 + 2.8 * sin * sin, depth + 1.1 * cos);
                // Aurora: two turns of a spiral that opens and closes again.
                case SPIRAL -> {
                    double radius = .64 - .36 * cos;
                    yield new Position(
                            center + span * radius * Math.sin(2 * angle),
                            1 + 1.55 * radius * Math.cos(2 * angle),
                            depth + sin);
                }
                // Harbor: ride two crests of unequal height while drifting across the range.
                case SWELL ->
                        new Position(
                                4.7 * sin,
                                .9 + 1.05 * Math.cos(2 * angle) + .45 * cos,
                                depth + 1.1 * Math.sin(2 * angle));
                case DIVE ->
                        new Position(
                                center + span * sin,
                                2.7 - 3.25 * Math.pow((1 + cos) * .5, 4),
                                depth - 1.2 * cos);
            };
        }

        private static double triangle(double cycles) {
            return 1 - 4 * Math.abs(cycles % 1 - .5);
        }
    }

    void addBird(UUID bird, UUID owner) {
        if (scores.containsKey(owner)) owners.put(bird, owner);
    }

    void removeBird(UUID bird) {
        owners.remove(bird);
    }

    boolean hit(UUID shooter, UUID bird) {
        if (!owners.remove(bird, shooter)) return false;
        scores.computeIfPresent(shooter, (id, old) -> old + 1);
        return true;
    }

    int score(UUID player) {
        return scores.getOrDefault(player, 0);
    }

    PartyRoundResult result(Set<UUID> eligible) {
        return PartyRoundResult.ordered(
                scores.keySet().stream().filter(eligible::contains).toList(),
                Comparator.comparingInt(this::score).reversed());
    }
}
