package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.KitchenRound.Action.*;
import static me.petr1furious.potatominigames.games.duo.KitchenRound.Phase.PREP;

import java.util.HashSet;
import java.util.Random;

public final class KitchenCheck {
    public static void main(String[] args) {
        var keys = new HashSet<Integer>();
        for (int seed = 0; seed < 100; seed++) {
            var game = new KitchenRound(new Random(seed));
            var a = game.tickets[0];
            keys.add(a.next(0) * 3 + a.next(1));
            check(game.stove(1, 1, 0) == CLOSED, "single ticket tutorial");
            check(game.stove(0, 0, 0) == WRONG, "empty hands");
            game.take(0, (a.next(0) + 1) % 3);
            check(game.stove(0, 0, 0) == WRONG && game.hand[0] >= 0, "wrong ingredient retained");
            for (int i = 0; i < KitchenRound.TARGET; i++) {
                int lane = i % 2;
                long now = i * 120L;
                var t = game.tickets[lane];
                game.advance(now);
                check(
                        t.needs[0].length + t.needs[1].length == (i < 4 ? 2 : i < 7 ? 3 : 4),
                        "orders grow only on renewal");
                fill(game, lane, now);
                game.advance(now + 59);
                check(game.stove(0, lane, now + 59) == BUSY, "cooking is timed");
                game.advance(now + 60);
                check(game.stove(lane, lane, now + 60) == PICKED_UP, "either player can collect");
                check(game.stove(1 - lane, lane, now + 60) == BUSY, "cannot duplicate a plate");
                check(game.take(lane, 1) == DELIVER_FIRST, "plate cannot be overwritten");
                check(game.serve(1 - lane, lane, now + 60) == NEED_PLATE, "wrong chef");
                check(game.serve(lane, 1 - lane, now + 60) == NEED_PLATE, "wrong counter");
                check(game.serve(lane, lane, now + 60) == SERVED, "serve");
                check(game.serve(lane, lane, now + 60) == NEED_PLATE, "cannot score twice");
                check(game.tickets[1].phase == PREP, "second stove opens");
            }
            check(
                    game.served == KitchenRound.TARGET && game.best == game.served,
                    "quota reachable with teamwork");
            game.advance(game.tickets[0].deadline);
            check(
                    game.streak == 0 && game.best == KitchenRound.TARGET && game.missed > 0,
                    "late orders break streak");
        }
        check(keys.size() == 9, "opening recipes vary");
        var game = new KitchenRound(new Random(1));
        game.advance(400);
        check(game.tickets[1].phase == PREP, "second order eventually opens");
        fill(game, 0, 400);
        fill(game, 1, 400);
        game.advance(460);
        check(game.stove(0, 1, 460) == PICKED_UP, "carry second dish");
        game.advance(660);
        check(
                game.missed == 1 && game.tickets[0].phase == PREP && game.plate(0) == 1,
                "only uncollected food burns");
        game.advance(1200);
        check(
                game.plate(0) == -1 && game.serve(0, 1, 1200) == NEED_PLATE,
                "expired plates removed");
        System.out.println("Kitchen recipes, cooperation, serving and deadlines passed");
    }

    private static void fill(KitchenRound game, int lane, long now) {
        var t = game.tickets[lane];
        for (int side = 0; side < 2; side++) {
            for (int n = t.needs[side].length - 1; n >= 0; n--) {
                int k = t.needs[side][n];
                check(k >= 0 && game.take(side, k) == TOOK, "take or swap");
                check(
                        game.stove(side, lane, now) == (side == 1 && n == 0 ? STARTED : ADDED),
                        "either ingredient order");
            }
            if (side == 0) check(t.phase == PREP, "requires partner");
        }
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
