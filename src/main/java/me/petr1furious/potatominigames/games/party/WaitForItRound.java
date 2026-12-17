package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.WaitForItRound.Scoring.*;

import java.util.*;

/**
 * Everyone plays the same command. Native events only record progress, the clock awards it once.
 */
final class WaitForItRound {
    enum Scoring {
        ALL,
        SPEED,
        MOST
    }

    enum Family {
        GAZE,
        POSE,
        LINE,
        MATERIAL,
        PROPS,
        TOOLS,
        WORKSHOP,
        GATHER,
        HARVEST,
        ROUTE,
        BUILD,
        LANDING,
        ESCAPE,
        OBSTACLES,
        PUZZLE,
        AIM,
        CONTROL,
        BONUS
    }

    enum Task {
        SKY(Family.GAZE, ALL, 4, 1),
        NOD(Family.GAZE, ALL, 4, 4),
        SPIN(Family.GAZE, ALL, 4, 1),
        JUMPS(Family.POSE, ALL, 5, 3),
        BOW_DOWN(Family.POSE, ALL, 5, 1),
        FREEZE(Family.POSE, ALL, 5, 1),
        REVERSE(Family.LINE, ALL, 5, 1),
        SPRINT(Family.LINE, SPEED, 6, 1),
        SNEAK(Family.LINE, ALL, 6, 1),
        GOLD(Family.MATERIAL, ALL, 5, 2),
        ICE(Family.MATERIAL, ALL, 5, 2),
        HAY(Family.MATERIAL, ALL, 5, 2),
        BELL(Family.PROPS, SPEED, 6, 1),
        MUSIC(Family.PROPS, SPEED, 7, 1),
        LIGHT(Family.PROPS, ALL, 5, 2),
        FARM(Family.TOOLS, ALL, 5, 3),
        FISH(Family.TOOLS, ALL, 5, 3),
        MILK(Family.TOOLS, ALL, 5, 3),
        CRAFT(Family.WORKSHOP, SPEED, 14, 1),
        LADDER(Family.WORKSHOP, SPEED, 14, 1),
        BOOTS(Family.WORKSHOP, SPEED, 12, 1),
        STAIRS(Family.WORKSHOP, SPEED, 14, 1),
        LOGS(Family.GATHER, SPEED, 9, 4),
        DIAMOND(Family.GATHER, SPEED, 8, 1),
        MELON(Family.GATHER, ALL, 5, 2),
        GRASS(Family.HARVEST, MOST, 7, 0),
        SNOW(Family.HARVEST, MOST, 7, 0),
        WHEAT(Family.HARVEST, MOST, 7, 0),
        CHECKPOINTS(Family.ROUTE, SPEED, 10, 3),
        PARKOUR(Family.ROUTE, SPEED, 12, 3),
        SLALOM(Family.ROUTE, SPEED, 13, 5),
        BRIDGE(Family.BUILD, SPEED, 13, 4),
        TOWER(Family.BUILD, SPEED, 12, 4),
        STEPS(Family.BUILD, SPEED, 13, 4),
        DIVE(Family.LANDING, ALL, 6, 1),
        BOUNCE(Family.LANDING, ALL, 6, 1),
        BULLSEYE(Family.LANDING, SPEED, 9, 1),
        GATES(Family.ESCAPE, SPEED, 10, 1),
        TUNNEL(Family.ESCAPE, SPEED, 11, 1),
        WEBS(Family.ESCAPE, SPEED, 10, 1),
        HURDLES(Family.OBSTACLES, SPEED, 10, 1),
        BEAM(Family.OBSTACLES, SPEED, 12, 1),
        LAVA(Family.OBSTACLES, SPEED, 11, 1),
        ODD(Family.PUZZLE, ALL, 5, 1),
        MATCH(Family.PUZZLE, ALL, 4, 1),
        LAMP(Family.PUZZLE, SPEED, 7, 1),
        TARGETS(Family.AIM, SPEED, 13, 3),
        FOCUS(Family.AIM, ALL, 4, 1),
        PUMPKIN(Family.AIM, ALL, 5, 2),
        CLIMB(Family.CONTROL, SPEED, 10, 1),
        WELL(Family.CONTROL, ALL, 6, 2),
        CORNERS(Family.CONTROL, SPEED, 11, 2),
        SHUTTLE(Family.BONUS, MOST, 10, 0),
        PAINT(Family.BONUS, MOST, 9, 0),
        GARDEN(Family.BONUS, MOST, 8, 0);

        final Family family;
        final Scoring scoring;
        final int seconds, needed;
        final String key;

        Task(Family family, Scoring scoring, int seconds, int needed) {
            this.family = family;
            this.scoring = scoring;
            this.seconds = seconds;
            this.needed = needed;
            key = name().toLowerCase(Locale.ROOT);
        }

        boolean personal() {
            return family == Family.BUILD;
        }

        boolean field() {
            return family == Family.HARVEST || this == PAINT || this == GARDEN;
        }
    }

    static final int TASK_COUNT = Family.values().length;
    static final int RESULT_TICKS = 20;

    /** Server-thread feedback shared across matches. No player identifiers survive a match. */
    static final class Pace {
        private final Map<Task, Double> adjustments = new EnumMap<>(Task.class);

        int seconds(Task task) {
            return task.seconds + (int) Math.round(adjustments.getOrDefault(task, 0.0));
        }

        void observe(Task task, int finished, int players) {
            if (task.scoring != ALL || players < 2) return;
            // Aim for two in three over time. Smaller lobbies give a noisier signal.
            double error = 2.0 / 3.0 - (double) finished / players;
            double delta = error * Math.min(1.5, players * .25);
            double previous = adjustments.getOrDefault(task, 0.0);
            adjustments.put(task, Math.clamp(previous + delta, Math.max(3 - task.seconds, -2), 2));
        }
    }

    private final Pace pace;
    private final List<Task> deck;
    private final Map<UUID, Integer> totals = new LinkedHashMap<>();
    private final Map<UUID, Integer> counts = new HashMap<>();
    private final Map<UUID, Integer> order = new HashMap<>();
    private final Map<UUID, Integer> awards = new LinkedHashMap<>();
    private int index = -1, sequence;
    private long start, deadline, next;
    private boolean active;

    WaitForItRound(Collection<UUID> players, List<Task> tasks) {
        this(players, tasks, new Pace());
    }

    WaitForItRound(Collection<UUID> players, List<Task> tasks, Pace pace) {
        this.pace = pace;
        if (tasks.isEmpty() || players.isEmpty() || tasks.size() != Set.copyOf(tasks).size())
            throw new IllegalArgumentException("Empty or duplicate command list");
        deck = List.copyOf(tasks);
        for (UUID player : players) totals.put(player, 0);
    }

    static List<Task> selectTasks(Random random) {
        var deck = new ArrayList<Task>();
        for (var family : Family.values()) {
            var choices = Arrays.stream(Task.values()).filter(t -> t.family == family).toList();
            deck.add(choices.get(random.nextInt(choices.size())));
        }
        Collections.shuffle(deck, random);
        // A quick whole-group command introduces scoring before any precision tasks.
        int first = 0;
        while (deck.get(first).scoring != ALL || deck.get(first).seconds > 6) first++;
        Collections.swap(deck, 0, first);
        return List.copyOf(deck);
    }

    boolean advance(long tick) {
        if (active || tick < next || index + 1 >= deck.size()) return false;
        index++;
        start = tick;
        deadline = tick + pace.seconds(task()) * 20L;
        active = true;
        sequence = 0;
        counts.clear();
        order.clear();
        awards.clear();
        return true;
    }

    int number() {
        return index + 1;
    }

    Task task() {
        return index < 0 ? null : deck.get(index);
    }

    boolean active() {
        return active;
    }

    boolean ready(long tick) {
        return !active && tick >= next;
    }

    long left(long tick) {
        return Math.max(0, deadline - tick + 19) / 20;
    }

    int count(UUID id) {
        return counts.getOrDefault(id, 0);
    }

    int score(UUID id) {
        return totals.getOrDefault(id, 0);
    }

    int award(UUID id) {
        return awards.getOrDefault(id, 0);
    }

    boolean done(UUID id) {
        return task() != null && task().needed > 0 && count(id) >= task().needed;
    }

    boolean accepts(UUID id, long tick) {
        return active && tick >= start && tick < deadline && totals.containsKey(id) && !done(id);
    }

    boolean record(UUID id, long tick) {
        if (!accepts(id, tick)) return false;
        counts.merge(id, 1, Integer::sum);
        order.put(id, sequence++);
        return true;
    }

    boolean settle(long tick, Collection<UUID> playing) {
        if (!active) return false;
        if (tick < deadline) {
            int needed = task().scoring == SPEED ? Math.min(3, playing.size()) : playing.size();
            if (playing.stream().filter(this::done).count() < needed) return false;
        }
        active = false;
        next = tick + RESULT_TICKS;
        var kind = task().scoring;
        // Native event order breaks ties, including the first to reach an equal high count.
        var ranked =
                order.keySet().stream()
                        .filter(playing::contains)
                        .filter(id -> kind == MOST || done(id))
                        .sorted(
                                Comparator.comparingInt(this::count)
                                        .reversed()
                                        .thenComparingInt(order::get))
                        .limit(kind == ALL ? Long.MAX_VALUE : 3)
                        .toList();
        for (UUID id : ranked) {
            int points = kind == ALL ? 1 : 3 - awards.size();
            awards.put(id, points);
            totals.merge(id, points, Integer::sum);
        }
        pace.observe(task(), awards.size(), playing.size());
        return true;
    }

    PartyRoundResult result(Set<UUID> eligible) {
        return PartyRoundResult.ordered(
                totals.keySet().stream().filter(eligible::contains).toList(),
                Comparator.comparingInt(this::score).reversed());
    }
}
