package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.MechanicPanel.Kind.*;

import java.util.*;
import java.util.function.Predicate;

/** Puzzle data stays in two separate views. Only a submitted board is evaluated. */
abstract class MechanicPanel {
    enum Kind {
        PRIORITY,
        MIRROR,
        TUNER,
        SOCKETS,
        POWER,
        MASK,
        MAZE,
        SORT,
        CLOCK,
        MATRIX,
        RELAYS,
        GEARS
    }

    static final List<List<Kind>> STAGES =
            List.of(
                    List.of(PRIORITY, MIRROR, TUNER), List.of(SOCKETS, POWER, MASK),
                    List.of(MAZE, SORT, CLOCK), List.of(MATRIX, RELAYS, GEARS));

    final Kind kind;
    final List<String> instruments;
    final List<String> manual;
    final List<Integer> edits = new ArrayList<>();
    private final String[] keys;
    private final int limit;

    MechanicPanel(
            Kind kind, List<String> instruments, List<String> manual, String keys, int limit) {
        this.kind = kind;
        this.instruments = List.copyOf(instruments);
        this.manual = List.copyOf(manual);
        this.keys = keys.split("");
        this.limit = limit;
    }

    abstract boolean correct();

    abstract String display();

    String key(int index, long tick) {
        return keys[index].isBlank() ? "" : keys[index];
    }

    boolean lit(int index) {
        return false;
    }

    boolean edit(int index, long tick) {
        if (index == MechanicRound.UNDO) {
            if (edits.isEmpty()) return false;
            edits.removeLast();
        } else if (index == MechanicRound.CLEAR) {
            edits.clear();
        } else {
            if (index < 0 || index >= 9 || edits.size() >= limit || key(index, tick).isEmpty())
                return false;
            edits.add(kind == CLOCK ? phase(tick) : index);
        }
        return true;
    }

    private static int phase(long tick) {
        return (int) (tick / 20 % 8) + 1;
    }

    private static String shuffled(String symbols, Random rng) {
        List<String> values = new ArrayList<>(List.of(symbols.split("")));
        Collections.shuffle(values, rng);
        return String.join("", values);
    }

    private static String letters(Random rng, int n) {
        StringBuilder text = new StringBuilder();
        while (text.length() < n) text.append(shuffled("ABCD", rng));
        return text.substring(0, n);
    }

    static MechanicPanel create(Kind kind, Random rng) {
        return switch (kind) {
            case PRIORITY -> {
                String order = shuffled("ABCDEFGHJKLM", rng);
                String keys = shuffled(order, rng).substring(0, 6);
                StringBuilder answer = new StringBuilder();
                for (char ch : order.toCharArray()) if (keys.indexOf(ch) >= 0) answer.append(ch);
                yield new Sequence(
                        kind,
                        List.of(),
                        List.of(order.substring(0, 6) + " " + order.substring(6)),
                        keys + "   ",
                        answer.toString());
            }
            case CLOCK, MATRIX -> {
                boolean clock = kind == CLOCK;
                String code = letters(rng, clock ? 4 : 5);
                List<String> table = new ArrayList<>();
                StringBuilder answer = new StringBuilder();
                String phases = shuffled("12345678", rng);
                for (int i = 0; i < 4; i++)
                    table.add(
                            clock
                                    ? phases.substring(i, i + 1)
                                    : shuffled("12345678", rng).substring(0, 5));
                for (int i = 0; i < code.length(); i++)
                    answer.append(table.get(code.charAt(i) - 'A').charAt(clock ? 0 : i));
                for (int i = 0; i < 4; i++) table.set(i, (char) ('A' + i) + "  " + table.get(i));
                yield new Sequence(
                        kind,
                        List.of(code),
                        table,
                        clock ? "    *    " : "12345678 ",
                        answer.toString());
            }
            case SOCKETS -> {
                String sockets = shuffled("1234", rng);
                String routes = shuffled("EFGH", rng);
                var readings = new ArrayList<String>();
                var wiring = new ArrayList<String>();
                var pairs = new String[4];
                for (int i = 0; i < 4; i++) {
                    char source = (char) ('A' + i);
                    readings.add((char) ('E' + i) + " → " + sockets.charAt(i));
                    wiring.add(source + " → " + routes.charAt(i));
                    pairs[i] = "" + source + sockets.charAt(routes.charAt(i) - 'E');
                }
                yield new Sequence(
                        kind,
                        readings,
                        wiring,
                        "AB12 34CD",
                        8,
                        entered -> {
                            if (entered.length() != 8) return false;
                            var actual = new HashSet<String>();
                            for (int i = 0; i < 8; i += 2) actual.add(entered.substring(i, i + 2));
                            return actual.equals(Set.of(pairs));
                        });
            }
            case MIRROR, MASK, RELAYS -> new Lights(kind, rng);
            case TUNER, GEARS -> new Dials(kind, rng);
            case POWER -> new Power(rng);
            case MAZE -> new Maze(rng);
            case SORT -> new Sort(rng);
        };
    }

    private static class Sequence extends MechanicPanel {
        private final Predicate<String> validates;

        Sequence(Kind kind, List<String> local, List<String> remote, String keys, String answer) {
            this(kind, local, remote, keys, answer.length(), answer::equals);
        }

        Sequence(
                Kind kind,
                List<String> local,
                List<String> remote,
                String keys,
                int length,
                Predicate<String> validates) {
            super(kind, local, remote, keys, length);
            this.validates = validates;
        }

        @Override
        String key(int index, long tick) {
            return kind == CLOCK && index == 4
                    ? Integer.toString(phase(tick))
                    : super.key(index, tick);
        }

        @Override
        String display() {
            StringBuilder entered = new StringBuilder();
            for (int i : edits) entered.append(kind == CLOCK ? Integer.toString(i) : key(i, 0));
            return entered.toString();
        }

        @Override
        boolean correct() {
            return validates.test(display());
        }
    }

    private static int sample(Random rng, int count) {
        String picks = shuffled("012345678", rng);
        int mask = 0;
        for (int i = 0; i < count; i++) mask |= 1 << (picks.charAt(i) - '0');
        return mask;
    }

    private static List<String> pattern(int mask) {
        var rows = new ArrayList<String>();
        for (int i = 0; i < 9; i += 3) {
            StringBuilder row = new StringBuilder();
            for (int j = 0; j < 3; j++) row.append((mask & (1 << (i + j))) != 0 ? "1 " : "0 ");
            rows.add(row.toString().strip());
        }
        return rows;
    }

    private static final class Lights extends MechanicPanel {
        private final int target;

        Lights(Kind kind, Random rng) {
            this(kind, sample(rng, 4), sample(rng, 4), rng.nextBoolean());
        }

        private Lights(Kind kind, int other, int local, boolean horizontal) {
            super(
                    kind,
                    switch (kind) {
                        case MASK -> pattern(other == local ? local ^ 511 : local);
                        case MIRROR -> List.of(horizontal ? "← →" : "↑ ↓");
                        default -> List.of();
                    },
                    pattern(other),
                    "123456789",
                    100);
            if (kind == MIRROR) {
                int reflected = 0;
                for (int i = 0; i < 9; i++)
                    if ((other & (1 << i)) != 0) {
                        int index = horizontal ? i / 3 * 3 + 2 - i % 3 : (2 - i / 3) * 3 + i % 3;
                        reflected |= 1 << index;
                    }
                target = reflected;
            } else target = kind == MASK ? (other == local ? 511 : other ^ local) : other;
        }

        private int state() {
            int mask = 0;
            for (int index : edits) {
                mask ^= 1 << index;
                if (kind == RELAYS) {
                    if (index % 3 != 0) mask ^= 1 << (index - 1);
                    if (index % 3 != 2) mask ^= 1 << (index + 1);
                    if (index >= 3) mask ^= 1 << (index - 3);
                    if (index < 6) mask ^= 1 << (index + 3);
                }
            }
            return mask;
        }

        @Override
        boolean lit(int index) {
            return (state() & (1 << index)) != 0;
        }

        @Override
        boolean correct() {
            return state() == target;
        }

        @Override
        String display() {
            return String.join(" / ", pattern(state()));
        }
    }

    private static final class Power extends MechanicPanel {
        private final int count, target;
        private final String values;

        Power(Random rng) {
            this(rng, shuffled("123456789", rng), rng.nextInt(3, 6));
        }

        private Power(Random rng, String keys, int n) {
            this(keys, n, shuffled(keys, rng).substring(0, n).chars().map(ch -> ch - '0').sum());
        }

        private Power(String keys, int count, int target) {
            super(POWER, List.of(), List.of("× " + count, "Σ " + target), keys, 100);
            this.count = count;
            this.target = target;
            values = keys;
        }

        @Override
        boolean lit(int index) {
            return Collections.frequency(edits, index) % 2 == 1;
        }

        private int total() {
            int sum = 0;
            for (int i = 0; i < 9; i++) if (lit(i)) sum += values.charAt(i) - '0';
            return sum;
        }

        private int selected() {
            int active = 0;
            for (int i = 0; i < 9; i++) if (lit(i)) active++;
            return active;
        }

        @Override
        boolean correct() {
            return selected() == count && total() == target;
        }

        @Override
        String display() {
            return "× " + selected() + "   Σ " + total();
        }
    }

    private static final class Dials extends MechanicPanel {
        private final int[] initial;
        private final int[] target;

        Dials(Kind kind, Random rng) {
            this(
                    kind,
                    rng.nextInt(10),
                    rng.ints(4, 0, kind == GEARS ? 6 : 10).toArray(),
                    rng.ints(4, 1, 6).toArray());
        }

        private Dials(Kind kind, int reference, int[] initial, int[] shifts) {
            super(
                    kind,
                    kind == TUNER ? List.of("R = " + reference) : List.of(),
                    spec(kind, initial, shifts),
                    kind == TUNER ? "ABC   abc" : "ABCD abcd",
                    100);
            this.initial = initial;
            target = initial.clone();
            for (int i = 0; i < width(); i++) {
                target[i] =
                        kind == GEARS ? (initial[i] + shifts[i]) % 6 : (reference + shifts[i]) % 10;
            }
            if (Arrays.equals(initial, target)) initial[0] = (initial[0] + 1) % 10;
        }

        static List<String> spec(Kind kind, int[] initial, int[] shifts) {
            var table = new ArrayList<String>();
            for (int i = 0; i < (kind == GEARS ? 4 : 3); i++) {
                String value =
                        kind == GEARS
                                ? Integer.toString((initial[i] + shifts[i]) % 6)
                                : "R + " + shifts[i];
                table.add((char) ('A' + i) + " = " + value);
            }
            return table;
        }

        int width() {
            return kind == GEARS ? 4 : 3;
        }

        @Override
        String key(int index, long tick) {
            String label = super.key(index, tick);
            if (label.isEmpty()) return label;
            return label.toUpperCase(Locale.ROOT) + (index < width() ? "+" : "−");
        }

        private int[] state() {
            int[] digits = initial.clone();
            for (int k : edits) {
                int i = k < width() ? k : k - (9 - width());
                int delta = k < width() ? 1 : -1;
                digits[i] = Math.floorMod(digits[i] + delta, kind == GEARS ? 6 : 10);
                if (kind == GEARS && i + 1 < width())
                    digits[i + 1] = Math.floorMod(digits[i + 1] + delta, 6);
            }
            return digits;
        }

        @Override
        boolean correct() {
            return Arrays.equals(state(), target);
        }

        @Override
        String display() {
            int[] digits = state();
            StringJoiner line = new StringJoiner("  ");
            for (int i = 0; i < width(); i++) line.add("" + (char) ('A' + i) + digits[i]);
            return line.toString();
        }
    }

    /** Rotate a three-letter section of the strip. Generated by legal moves. */
    private static final class Sort extends MechanicPanel {
        private final String initial, target;

        Sort(Random rng) {
            this(rng, shuffled("ABCDEF", rng));
        }

        Sort(Random rng, String start) {
            this(start, scramble(start, rng));
        }

        Sort(String start, String goal) {
            super(SORT, List.of(start), List.of(goal), "1234 5678", 60);
            initial = start;
            target = goal;
        }

        private static String scramble(String start, Random rng) {
            String result = start;
            do {
                for (int i = 0; i < 6; i++)
                    result = rotate(result, rng.nextInt(4), rng.nextBoolean());
            } while (result.equals(start));
            return result;
        }

        static String rotate(String s, int i, boolean left) {
            String part = s.substring(i, i + 3);
            int offset = left ? 1 : 2;
            return s.substring(0, i)
                    + part.substring(offset)
                    + part.substring(0, offset)
                    + s.substring(i + 3);
        }

        @Override
        String key(int i, long tick) {
            if (i == 4) return "";
            return (i < 4 ? "←" : "→") + (i < 4 ? i + 1 : i - 4);
        }

        @Override
        String display() {
            String s = initial;
            for (int i : edits) s = rotate(s, i < 4 ? i : i - 5, i < 4);
            return s;
        }

        @Override
        boolean correct() {
            return display().equals(target);
        }
    }

    private static final class Maze extends MechanicPanel {
        private record MapData(int from, int to, int walls) {
            List<String> rows() {
                var lines = new ArrayList<String>();
                lines.add("    A B C D E");
                for (int y = 0; y < 5; y++) {
                    StringBuilder row = new StringBuilder((y + 1) + "   ");
                    for (int x = 0; x < 5; x++)
                        row.append((walls & (1 << (y * 5 + x))) != 0 ? "1 " : "0 ");
                    lines.add(row.toString().strip());
                }
                return lines;
            }

            int move(int index, int key) {
                int x = index % 5 + key % 3 - 1, y = index / 5 + key / 3 - 1;
                if (x < 0 || y < 0 || x >= 5 || y >= 5 || (walls & (1 << (y * 5 + x))) != 0)
                    return -1;
                return y * 5 + x;
            }

            int shortest() {
                int[] dist = new int[25];
                Arrays.fill(dist, -1);
                dist[from] = 0;
                var queue = new ArrayDeque<Integer>();
                queue.add(from);
                while (!queue.isEmpty()) {
                    int p = queue.remove();
                    for (int key : new int[] {1, 3, 5, 7}) {
                        int next = move(p, key);
                        if (next >= 0 && dist[next] < 0) {
                            dist[next] = dist[p] + 1;
                            queue.add(next);
                        }
                    }
                }
                return dist[to];
            }
        }

        static MapData generate(Random rng) {
            for (int i = 0; i < 150; i++) {
                int from = rng.nextInt(25), to = rng.nextInt(25);
                int walls = 0;
                for (int j = 0; j < 11; j++) walls |= 1 << rng.nextInt(25);
                var maze = new MapData(from, to, walls & ~((1 << from) | (1 << to)));
                int length = maze.shortest();
                if (length >= 6 && length <= 10) return maze;
            }
            return new MapData(0, 24, (1 << 6) | (1 << 11) | (1 << 16) | (1 << 18));
        }

        private final MapData maze;

        Maze(Random rng) {
            this(generate(rng));
        }

        private static String cell(int pos) {
            return "" + (char) ('A' + pos % 5) + (pos / 5 + 1);
        }

        Maze(MapData map) {
            super(
                    MAZE,
                    List.of(cell(map.from) + " → " + cell(map.to)),
                    map.rows(),
                    " ↑ ← → ↓ ",
                    12);
            maze = map;
        }

        @Override
        String display() {
            StringBuilder b = new StringBuilder();
            for (int i : edits) b.append(key(i, 0));
            return b.toString();
        }

        @Override
        boolean correct() {
            int p = maze.from;
            for (int i : edits) {
                p = maze.move(p, i);
                if (p < 0) return false;
            }
            return p == maze.to;
        }
    }
}
