package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.MechanicRound.*;
import static me.petr1furious.potatominigames.games.duo.MechanicRound.Action.*;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import java.util.*;

/** Solve from visible labels and the two private screens, without consulting any target state. */
public final class MechanicCheck {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static int button(MechanicPanel p, char label) {
        for (int i = 0; i < 9; i++) if (p.key(i, 0).equals(String.valueOf(label))) return i;
        throw new AssertionError("No key " + label);
    }

    private static int bits(List<String> rows) {
        String text = String.join("", rows).replace(" ", "");
        int bits = 0;
        for (int i = 0; i < 9; i++) if (text.charAt(i) == '1') bits |= 1 << i;
        return bits;
    }

    private static int relay(int target) {
        for (int presses = 0; presses < 512; presses++) {
            int state = 0;
            for (int i = 0; i < 9; i++)
                if ((presses & (1 << i)) != 0)
                    for (int j = 0; j < 9; j++)
                        if (Math.abs(i / 3 - j / 3) + Math.abs(i % 3 - j % 3) <= 1) state ^= 1 << j;
            if (state == target) return presses;
        }
        throw new AssertionError("No relay solution");
    }

    private static int coord(String label) {
        return label.charAt(0) - 'A' + 5 * (label.charAt(1) - '1');
    }

    private static String path(MechanicPanel p) {
        String[] endpoints = p.instruments.getFirst().split(" → ");
        int from = coord(endpoints[0]), to = coord(endpoints[1]);
        var queue = new ArrayDeque<Integer>();
        var routes = new String[25];
        routes[from] = "";
        queue.add(from);
        while (!queue.isEmpty()) {
            int k = queue.remove();
            if (k == to) return routes[k];
            for (int direction : new int[] {1, 3, 5, 7}) {
                int x = k % 5 + (direction % 3 - 1), y = k / 5 + (direction / 3 - 1);
                if (x < 0 || x >= 5 || y < 0 || y >= 5 || routes[y * 5 + x] != null) continue;
                if (p.manual.get(y + 1).replace(" ", "").charAt(x + 1) == '1') continue;
                routes[y * 5 + x] = routes[k] + direction;
                queue.add(y * 5 + x);
            }
        }
        throw new AssertionError("Disconnected maze");
    }

    private static String rotations(String initial, String target) {
        var queue = new ArrayDeque<String>();
        var paths = new HashMap<String, String>();
        queue.add(initial);
        paths.put(initial, "");
        while (!queue.isEmpty()) {
            String s = queue.remove();
            if (s.equals(target)) return paths.get(s);
            for (int index = 0; index < 4; index++) {
                String next =
                        s.substring(0, index)
                                + s.substring(index + 1, index + 3)
                                + s.charAt(index)
                                + s.substring(index + 3);
                if (paths.putIfAbsent(next, paths.get(s) + index) == null) queue.add(next);
            }
        }
        throw new AssertionError("Unreachable conveyor order");
    }

    private static List<Integer> solution(MechanicPanel p) {
        var keys = new ArrayList<Integer>();
        int mask = 0;
        switch (p.kind) {
            case PRIORITY -> {
                for (char label : p.manual.getFirst().toCharArray())
                    for (int i = 0; i < 6; i++) if (p.key(i, 0).equals("" + label)) keys.add(i);
            }
            case TUNER, GEARS -> {
                boolean gears = p.kind == MechanicPanel.Kind.GEARS;
                int base = gears ? 0 : Integer.parseInt(p.instruments.getFirst().substring(4));
                int previous = 0;
                String[] dials = p.display().split("  ");
                for (int i = 0; i < dials.length; i++) {
                    int required =
                            base + Integer.parseInt(p.manual.get(i).substring(gears ? 4 : 8));
                    int shift =
                            Math.floorMod(
                                    required - Integer.parseInt(dials[i].substring(1)) - previous,
                                    gears ? 6 : 10);
                    for (int n = 0; n < shift; n++) keys.add(i);
                    previous = gears ? shift : 0;
                }
            }
            case SOCKETS -> {
                for (int i = 3; i >= 0; i--) {
                    keys.add(button(p, (char) ('A' + i)));
                    int socket = p.manual.get(i).charAt(4) - 'E';
                    keys.add(button(p, p.instruments.get(socket).charAt(4)));
                }
            }
            case POWER -> {
                int count = Integer.parseInt(p.manual.getFirst().substring(2));
                int target = Integer.parseInt(p.manual.getLast().substring(2));
                for (int i = 0; i < 512; i++)
                    if (Integer.bitCount(i) == count) {
                        int sum = 0;
                        for (int k = 0; k < 9; k++)
                            if ((i & (1 << k)) != 0) sum += Integer.parseInt(p.key(k, 0));
                        if (sum == target) {
                            mask = i;
                            break;
                        }
                    }
            }
            case MASK -> mask = bits(p.instruments) ^ bits(p.manual);
            case RELAYS -> mask = relay(bits(p.manual));
            case MIRROR -> {
                int original = bits(p.manual);
                for (int i = 0; i < 9; i++)
                    if ((original & (1 << i)) != 0) {
                        int j =
                                p.instruments.getFirst().startsWith("←")
                                        ? i + 2 - 2 * (i % 3)
                                        : i + 6 - 6 * (i / 3);
                        mask |= 1 << j;
                    }
            }
            case MATRIX -> {
                String code = p.instruments.getFirst();
                for (int i = 0; i < code.length(); i++)
                    keys.add(button(p, p.manual.get(code.charAt(i) - 'A').charAt(3 + i)));
            }
            case CLOCK -> {
                for (char letter : p.instruments.getFirst().toCharArray()) keys.add(4);
            }
            case SORT, MAZE -> {
                String route =
                        p.kind == MechanicPanel.Kind.MAZE
                                ? path(p)
                                : rotations(p.instruments.getFirst(), p.manual.getFirst());
                for (char ch : route.toCharArray()) keys.add(ch - '0');
            }
        }
        for (int i = 0; i < 9; i++) if ((mask & (1 << i)) != 0) keys.add(i);
        return keys;
    }

    public static void main(String[] args) {
        Set<String> decks = new HashSet<>();
        var played = EnumSet.noneOf(MechanicPanel.Kind.class);
        for (int seed = 0; seed < 100; seed++) {
            var game = new MechanicRound(new Random(seed));
            var rival = new MechanicRound(new Random(seed));
            var rounds = new ArrayList<MechanicRound>();
            for (int i = 0; i < seed % 15; i++) rounds.add(new MechanicRound(new Random(seed)));
            rounds.add(game);
            rounds.add(rival);
            var tied = MechanicRound.raceScores(rounds);
            check(
                    tied.length == rounds.size() && Arrays.stream(tied).distinct().count() == 1,
                    "equal scores draw");
            int first = game.mechanic();
            var types = new LinkedHashSet<MechanicPanel.Kind>();
            long tick = 0;
            for (int panel = 0; panel < PANELS; panel++) {
                var p = game.panel();
                check(
                        types.add(p.kind) && MechanicPanel.STAGES.get(panel / 2).contains(p.kind),
                        "distinct staged panels");
                played.add(p.kind);
                int side = game.mechanic();
                var copy = rival.panel();
                check(
                        p != copy
                                && copy.kind == p.kind
                                && copy.manual.equals(p.manual)
                                && copy.instruments.equals(p.instruments)
                                && rival.mechanic() == side,
                        "same puzzle, independent state");
                for (int i = 0; i < 9; i++)
                    check(copy.key(i, tick).equals(p.key(i, tick)), "same control layout");
                check(side == (first + panel) % 2, "role swap");
                for (int key = 0; key <= SUBMIT; key++)
                    check(game.press(1 - side, key, tick) == IGNORED, "dispatcher cannot transmit");
                check(
                        game.press(side, SUBMIT, tick) == RESET && game.misses() == panel + 1,
                        "blank board fails " + p.kind);
                check(
                        game.press(side, SUBMIT, tick + 99) == IGNORED && game.panel() == p,
                        "retain puzzle during lock");
                int[] scores = MechanicRound.raceScores(rounds);
                check(
                        !rival.locked(tick)
                                && rival.misses() == 0
                                && scores[scores.length - 1] > scores[scores.length - 2],
                        "errors only break panel ties, lock only applies to one pair");
                tick += 100;
                var manual = MechanicSession.view(game, 1 - side, Component.empty());
                check(
                        manual.size() <= 15
                                && MechanicSession.view(game, side, Component.empty()).size() <= 15,
                        "sidebar fits");
                check(
                        MechanicSession.view(game, -1, Component.empty()).size() == 1,
                        "neutral audience view");
                var keys = solution(p);
                check(!keys.isEmpty(), "non-trivial " + p.kind);
                String old = p.display();
                check(
                        game.press(side, keys.getFirst(), tick) == EDIT
                                && game.press(side, UNDO, tick + 5) == EDIT
                                && p.display().equals(old),
                        "undo");
                tick += 10;
                var times = new ArrayList<Long>();
                int index = 0;
                for (int key : keys) {
                    if (p.kind == MechanicPanel.Kind.CLOCK) {
                        int row = p.instruments.getFirst().charAt(index) - 'A';
                        String phase = p.manual.get(row).substring(3);
                        while (!p.key(4, tick).equals(phase)) tick++;
                    }
                    check(game.press(side, key, tick) == EDIT, "no per-step verdict " + p.kind);
                    times.add(tick);
                    tick += 6;
                    index++;
                }
                check(
                        manual.equals(MechanicSession.view(game, 1 - side, Component.empty())),
                        "dispatcher cannot see input");
                check(
                        game.press(side, SUBMIT, tick) == (panel == PANELS - 1 ? WIN : SWAP),
                        "solve " + p.kind + " " + p.display());
                scores = MechanicRound.raceScores(rounds);
                check(copy.display().equals(old) && rival.solved() == panel, "edits stay local");
                for (int i = 0; i < scores.length; i++) {
                    if (i != scores.length - 2)
                        check(scores[scores.length - 2] > scores[i], "progress outranks mistakes");
                    if (i < scores.length - 2)
                        check(
                                rounds.get(i).solved() == 0 && rounds.get(i).misses() == 0,
                                "idle pairs keep independent states");
                }
                for (int k = 0; k < keys.size(); k++)
                    check(
                            rival.press(side, keys.get(k), times.get(k)) == EDIT,
                            "other pair can edit");
                check(
                        rival.press(side, SUBMIT, tick) == (panel == PANELS - 1 ? WIN : SWAP),
                        "same solution works for both pairs");
                tick += 20;
            }
            check(game.won() && game.press(first, SUBMIT, tick) == IGNORED, "terminal");
            decks.add(types.toString());
        }
        check(decks.size() > 90 && played.size() == 12, "replay diversity");
        for (var kind : played)
            for (String prefix : List.of("control.", "manual.", "title."))
                check(
                        I18n.has("duo.mechanic." + prefix + kind.name().toLowerCase(Locale.ROOT)),
                        "panel translation " + kind);
        System.out.println(
                "Mechanic: 100 races with 2–16 pairs, all 12 panel types solved from role data");
    }
}
