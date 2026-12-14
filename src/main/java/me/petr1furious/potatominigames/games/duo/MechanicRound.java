package me.petr1furious.potatominigames.games.duo;

import java.util.*;

final class MechanicRound {
    static final int PANELS = 8, SECONDS = 360;
    static final int UNDO = 9, CLEAR = 10, SUBMIT = 11;

    enum Action {
        IGNORED,
        EDIT,
        RESET,
        SWAP,
        WIN
    }

    private final List<MechanicPanel> deck = new ArrayList<>();
    private final int first;
    private int solved, misses;
    private long lockedUntil;

    MechanicRound(Random random) {
        first = random.nextInt(2);
        for (var stage : MechanicPanel.STAGES) {
            var choices = new ArrayList<>(stage);
            Collections.shuffle(choices, random);
            for (int i = 0; i < 2; i++) deck.add(MechanicPanel.create(choices.get(i), random));
        }
    }

    /** Only completed panels count. One panel outweighs every possible mistake gap. */
    static int[] raceScores(List<MechanicRound> rounds) {
        int maxMisses = rounds.stream().mapToInt(MechanicRound::misses).max().orElse(0);
        return rounds.stream()
                .mapToInt(round -> round.solved * (maxMisses + 1) + maxMisses - round.misses)
                .toArray();
    }

    int solved() {
        return solved;
    }

    int misses() {
        return misses;
    }

    int mechanic() {
        return (first + solved) % 2;
    }

    boolean won() {
        return solved == PANELS;
    }

    MechanicPanel panel() {
        return deck.get(solved);
    }

    boolean locked(long tick) {
        return tick < lockedUntil;
    }

    // No shared input channel and no correctness oracle for individual edits.
    Action press(int side, int key, long tick) {
        if (won() || side != mechanic() || locked(tick)) return Action.IGNORED;
        var current = panel();
        if (key != SUBMIT) return current.edit(key, tick) ? Action.EDIT : Action.IGNORED;
        if (!current.correct()) {
            misses++;
            current.edit(CLEAR, tick);
            lockedUntil = tick + 100;
            return Action.RESET;
        }
        if (++solved == PANELS) return Action.WIN;
        lockedUntil = tick + 20;
        return Action.SWAP;
    }
}
