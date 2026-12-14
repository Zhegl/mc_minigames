package me.petr1furious.potatominigames.games.duo;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Both chefs commit blind. Only a finished batch can pass or fail the recipe check. */
final class KitchenRound {
    static final int SECONDS = 240;
    static final int TARGET = 10;
    static final int COOK = 80;
    static final int BURN = 240;
    static final int PANTRY_SIZE = 4;
    static final int SECOND_STOVE = 500;

    enum Phase {
        CLOSED,
        PREP,
        COOKING,
        READY,
        CARRIED
    }

    enum Action {
        TOOK,
        CHOPPED,
        ADDED,
        UNDONE,
        STARTED,
        PICKED_UP,
        SERVED,
        IGNORED
    }

    record Ingredient(int index, boolean chopped) {}

    // Never expose the viewer's own recipe, matches, or the other chef's input history.
    record Slip(
            int number,
            Phase phase,
            long expires,
            long readyAt,
            List<Ingredient> forPartner,
            int placed) {}

    private static final class Portion {
        final List<Ingredient> recipe;
        final List<Ingredient> placed = new ArrayList<>(2);

        Portion(List<Ingredient> recipe) {
            this.recipe = recipe;
        }

        boolean full() {
            return placed.size() == recipe.size();
        }
    }

    private static final class Ticket {
        final int number;
        final long deadline;
        final List<Portion> portions;
        Phase phase = Phase.PREP;
        long readyAt;
        int carrier = -1;

        Ticket(int number, long deadline, Portion vegetables, Portion protein) {
            this.number = number;
            this.deadline = deadline;
            portions = List.of(vegetables, protein);
        }

        long expires() {
            return phase == Phase.READY ? Math.min(deadline, readyAt + BURN) : deadline;
        }
    }

    private final Random random;
    private final boolean race;
    private final Ticket[] tickets = new Ticket[2];
    private final Ingredient[] hands = new Ingredient[2];
    private int serial;
    int served;
    int streak;
    int best;
    int missed;

    KitchenRound(Random random) {
        this(random, false);
    }

    private KitchenRound(Random random, boolean race) {
        this.random = random;
        this.race = race;
        open(0, 0);
    }

    static KitchenRound[] forPairs(long seed, int count) {
        if (count < 1) throw new IllegalArgumentException("No cooking pairs");
        KitchenRound[] rounds = new KitchenRound[count];
        for (int i = 0; i < count; i++) rounds[i] = new KitchenRound(new Random(seed), count > 1);
        return rounds;
    }

    // Compare all kitchens at the same tick so simultaneous deliveries are resolved together.
    static int winner(KitchenRound[] rounds) {
        if (rounds.length == 1) return rounds[0].served >= TARGET ? 0 : -1;
        int best = 0;
        boolean tied = false;
        for (int i = 1; i < rounds.length; i++) {
            int comparison = rounds[i].compareScore(rounds[best]);
            if (comparison > 0) {
                best = i;
                tied = false;
            } else if (comparison == 0) tied = true;
        }
        return tied ? -1 : best;
    }

    int compareScore(KitchenRound other) {
        int dishes = Integer.compare(served, other.served);
        return dishes == 0 ? Integer.compare(other.missed, missed) : dishes;
    }

    private Portion portion(boolean doublePortion, boolean allowChopping) {
        int first = random.nextInt(PANTRY_SIZE);
        Ingredient a = new Ingredient(first, allowChopping && random.nextBoolean());
        if (!doublePortion) return new Portion(List.of(a));
        int second = (first + 1 + random.nextInt(PANTRY_SIZE - 1)) % PANTRY_SIZE;
        return new Portion(
                List.of(a, new Ingredient(second, allowChopping && random.nextBoolean())));
    }

    private void open(int lane, long tick) {
        // A lost ticket must not change the random draw or tier of a pair's next race ticket.
        int progress = race ? Math.max(0, serial - 1) : served;
        int seconds = progress < 3 ? 60 : progress < 6 ? 55 : 50;
        boolean extraVeg = random.nextBoolean();
        tickets[lane] =
                new Ticket(
                        ++serial,
                        tick + seconds * 20L,
                        portion(progress >= 6 || (progress >= 3 && extraVeg), progress >= 6),
                        portion(progress >= 6 || (progress >= 3 && !extraVeg), progress >= 6));
    }

    Phase phase(int lane) {
        return tickets[lane] == null ? Phase.CLOSED : tickets[lane].phase;
    }

    Slip slip(int viewer, int lane) {
        Ticket t = tickets[lane];
        if (t == null) return new Slip(0, Phase.CLOSED, 0, 0, List.of(), 0);
        return new Slip(
                t.number,
                t.phase,
                t.expires(),
                t.readyAt,
                t.phase == Phase.PREP ? t.portions.get(1 - viewer).recipe : List.of(),
                t.portions.get(viewer).placed.size());
    }

    Ingredient hand(int side) {
        return hands[side];
    }

    int plate(int side) {
        for (int i = 0; i < 2; i++) if (tickets[i] != null && tickets[i].carrier == side) return i;
        return -1;
    }

    void advance(long tick) {
        if (tickets[1] == null && tick >= SECOND_STOVE) open(1, tick);
        for (int i = 0; i < 2; i++) {
            Ticket t = tickets[i];
            if (t == null) continue;
            if (t.phase == Phase.COOKING && tick >= t.readyAt) {
                if (t.portions.stream().allMatch(p -> p.placed.equals(p.recipe))) {
                    t.phase = Phase.READY;
                } else {
                    lose(i, tick);
                    continue;
                }
            }
            if (tick >= t.expires()) lose(i, tick);
        }
    }

    private void lose(int lane, long tick) {
        missed++;
        streak = 0;
        open(lane, tick);
    }

    Action take(int side, int index) {
        if (plate(side) >= 0) return Action.IGNORED;
        hands[side] = new Ingredient(index, false);
        return Action.TOOK;
    }

    Action chop(int side) {
        var item = hands[side];
        if (item == null || item.chopped()) return Action.IGNORED;
        hands[side] = new Ingredient(item.index(), true);
        return Action.CHOPPED;
    }

    Action stove(int side, int lane, boolean sneak, long tick) {
        Ticket t = tickets[lane];
        if (t == null || plate(side) >= 0) return Action.IGNORED;
        if (t.phase == Phase.READY) {
            t.carrier = side;
            t.phase = Phase.CARRIED;
            hands[side] = null;
            return Action.PICKED_UP;
        }
        if (t.phase != Phase.PREP) return Action.IGNORED;
        Portion p = t.portions.get(side);
        if (hands[side] == null) {
            if (!sneak || p.placed.isEmpty()) return Action.IGNORED;
            hands[side] = p.placed.removeLast();
            return Action.UNDONE;
        }
        if (p.full()) return Action.IGNORED;
        p.placed.add(hands[side]);
        hands[side] = null;
        if (!t.portions.get(1 - side).full() || !p.full()) return Action.ADDED;
        t.phase = Phase.COOKING;
        t.readyAt = tick + COOK;
        return Action.STARTED;
    }

    Action serve(int side, int lane, long tick) {
        if (plate(side) != lane || (race && served >= TARGET)) return Action.IGNORED;
        served++;
        best = Math.max(best, ++streak);
        open(lane, tick);
        if (tickets[1] == null) open(1, tick);
        return Action.SERVED;
    }
}
