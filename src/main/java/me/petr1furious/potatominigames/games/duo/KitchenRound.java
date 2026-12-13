package me.petr1furious.potatominigames.games.duo;

import java.util.Random;

/** Two shared tickets. Only the owner of a pantry can supply its half of a recipe. */
final class KitchenRound {
    static final int SECONDS = 180;
    static final int TARGET = 10;
    static final int COOK = 60;
    static final int BURN = 200;
    static final int PANTRY_SIZE = 3;

    enum Phase {
        CLOSED,
        PREP,
        COOKING,
        READY,
        CARRIED
    }

    enum Action {
        TOOK,
        ADDED,
        STARTED,
        PICKED_UP,
        SERVED,
        WRONG,
        BUSY,
        CLOSED,
        NEED_PLATE,
        DELIVER_FIRST
    }

    static final class Ticket {
        final int[][] needs = new int[2][];
        Phase phase = Phase.CLOSED;
        long deadline;
        long readyAt;
        int carrier = -1;

        int next(int side) {
            for (int n : needs[side]) if (n >= 0) return n;
            return -1;
        }

        long expires() {
            return phase == Phase.READY ? Math.min(deadline, readyAt + BURN) : deadline;
        }
    }

    private final Random random;
    final Ticket[] tickets = {new Ticket(), new Ticket()};
    final int[] hand = {-1, -1};
    int served;
    int streak;
    int best;
    int missed;

    KitchenRound(Random random) {
        this.random = random;
        open(0, 0);
    }

    private void open(int lane, long tick) {
        var t = tickets[lane];
        t.phase = Phase.PREP;
        t.deadline = tick + (served < 3 ? 40 : served < 6 ? 32 : 25) * 20L;
        t.carrier = -1;
        int extra = random.nextInt(2);
        for (int side = 0; side < 2; side++) {
            int first = random.nextInt(PANTRY_SIZE);
            int second = (first + 1 + random.nextInt(PANTRY_SIZE - 1)) % PANTRY_SIZE;
            t.needs[side] =
                    served >= 6 || (served >= 3 && side == extra)
                            ? new int[] {first, second}
                            : new int[] {first};
        }
    }

    int plate(int side) {
        for (int i = 0; i < 2; i++) if (tickets[i].carrier == side) return i;
        return -1;
    }

    void advance(long tick) {
        if (tickets[1].phase == Phase.CLOSED && tick >= 400) open(1, tick);
        for (int i = 0; i < 2; i++) {
            Ticket t = tickets[i];
            if (t.phase == Phase.CLOSED) continue;
            if (t.phase == Phase.COOKING && tick >= t.readyAt) t.phase = Phase.READY;
            if (tick >= t.expires()) {
                missed++;
                streak = 0;
                open(i, tick);
            }
        }
    }

    Action take(int side, int item) {
        if (plate(side) >= 0) return Action.DELIVER_FIRST;
        hand[side] = item;
        return Action.TOOK;
    }

    Action stove(int side, int lane, long tick) {
        Ticket t = tickets[lane];
        if (plate(side) >= 0) return Action.DELIVER_FIRST;
        if (t.phase == Phase.CLOSED) return Action.CLOSED;
        if (t.phase == Phase.READY) {
            t.carrier = side;
            t.phase = Phase.CARRIED;
            hand[side] = -1;
            return Action.PICKED_UP;
        }
        if (t.phase != Phase.PREP) return Action.BUSY;
        for (int i = 0; i < t.needs[side].length; i++) {
            if (hand[side] < 0 || t.needs[side][i] != hand[side]) continue;
            t.needs[side][i] = -1;
            hand[side] = -1;
            if (t.next(0) >= 0 || t.next(1) >= 0) return Action.ADDED;
            t.phase = Phase.COOKING;
            t.readyAt = tick + COOK;
            return Action.STARTED;
        }
        return Action.WRONG;
    }

    Action serve(int side, int lane, long tick) {
        if (plate(side) != lane) return Action.NEED_PLATE;
        served++;
        best = Math.max(best, ++streak);
        open(lane, tick);
        if (tickets[1].phase == Phase.CLOSED) open(1, tick);
        return Action.SERVED;
    }
}
