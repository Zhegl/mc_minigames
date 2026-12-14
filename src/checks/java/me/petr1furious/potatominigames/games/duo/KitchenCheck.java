package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.KitchenRound.Action.*;
import static me.petr1furious.potatominigames.games.duo.KitchenRound.Phase.*;

import org.bukkit.Location;
import org.bukkit.block.BlockFace;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

public final class KitchenCheck {
    public static void main(String[] args) {
        iconClearance();
        cuttingBoard();
        matchingOrders();
        multiplePairs();
        privateOrders();
        blindCooking();
        timedService();
        doubleRush();
        System.out.println(
                "Kitchen private orders, blind batches, timed service and delivery passed");
    }

    private static void iconClearance() {
        // A unit square can extend half its diagonal in any direction when facing the viewer.
        double radius = Math.sqrt(.5);
        for (BlockFace front :
                List.of(BlockFace.EAST, BlockFace.WEST, BlockFace.NORTH, BlockFace.SOUTH)) {
            Location station = new Location(null, -8, 82, 2);
            Location icon = KitchenArena.iconLocation(station, front);
            check(icon.getY() - radius > 83, "billboard clears station top");
            double forward =
                    (icon.getX() + 7.5) * front.getModX() + (icon.getZ() - 2.5) * front.getModZ();
            check(
                    .5 + forward > radius && forward < .5,
                    "billboard clears wall and stays above station");
            Location label = KitchenArena.labelLocation(station, front);
            double distance =
                    (label.getX() + 7.5) * front.getModX() + (label.getZ() - 2.5) * front.getModZ();
            check(
                    distance > .5
                            && distance < .6
                            && label.getDirection().dot(front.getDirection()) > .99,
                    "fixed label faces the aisle, just in front of the barrel");
            check(
                    label.getY() > 82 && label.getY() + .7 < icon.getY() - radius,
                    "two text lines below rotating icon");
        }
        var first = new KitchenArena(null, 0);
        for (int pair = 1; pair < 16; pair++) {
            var arena = new KitchenArena(null, pair);
            for (int chef = 0; chef < 2; chef++)
                check(
                        arena.spawn(chef).getX() - first.spawn(chef).getX()
                                == pair * KitchenArena.SPACING,
                        "independent kitchen origins");
        }
    }

    private static void prepare(KitchenRound game, int side, KitchenRound.Ingredient food) {
        check(
                game.take(side, food.index()) == TOOK && !game.hand(side).chopped(),
                "barrels always give whole items");
        if (food.chopped()) check(game.chop(side) == CHOPPED, "use cutting board");
        check(game.hand(side).equals(food), "requested preparation");
    }

    private static void cuttingBoard() {
        var game = kitchen(10);
        check(game.chop(0) == IGNORED, "empty hands");
        prepare(game, 0, new KitchenRound.Ingredient(3, true));
        check(game.chop(0) == IGNORED && game.hand(0).chopped(), "no accidental toggle");
        check(
                game.stove(0, 0, false, 10) == ADDED
                        && game.stove(0, 0, true, 20) == UNDONE
                        && game.hand(0).chopped(),
                "undo keeps the cut");
        prepare(game, 0, new KitchenRound.Ingredient(3, false));
    }

    private static void matchingOrders() {
        for (int seed = 0; seed < 50; seed++) {
            var race = KitchenRound.forPairs(seed, 2);
            var fast = race[0];
            var slow = race[1];
            check(fast.compareScore(slow) == 0, "tied at start");
            fast.advance(500);
            slow.advance(500);
            for (int i = 0; i < KitchenRound.TARGET; i++) {
                int lane = i % 2;
                long now = 500 + 100L * i;
                fast.advance(now);
                long due = slow.slip(0, lane).expires();
                for (int chef = 0; chef < 2; chef++) {
                    var a = fast.slip(chef, lane);
                    var b = slow.slip(chef, lane);
                    check(
                            a.number() == i + 1
                                    && b.number() == a.number()
                                    && a.forPartner().equals(b.forPartner()),
                            "same recipe at the same serial despite missed orders");
                }
                int count = relay(fast, 0, lane).size() + relay(fast, 1, lane).size();
                check(count == (i < 4 ? 2 : i < 7 ? 3 : 4), "race tiers follow ticket numbers");
                fill(fast, lane, now);
                fast.advance(now + KitchenRound.COOK);
                check(
                        fast.stove(1, lane, false, now + 80) == PICKED_UP
                                && fast.chop(1) == IGNORED,
                        "boards never affect plates");
                check(fast.serve(1, lane, now + 80) == SERVED, "first pair scores");
                slow.advance(due);
                check(
                        slow.served == 0 && fast.missed == 0 && slow.missed >= i + 1,
                        "timers and kitchens isolated");
            }
            check(fast.compareScore(slow) > 0 && slow.compareScore(fast) < 0, "higher score wins");
            slow.served = fast.served;
            check(fast.compareScore(slow) > 0, "fewer losses break a tie");
            slow.missed = fast.missed;
            check(fast.compareScore(slow) == 0, "exact draw");
        }
    }

    private static void multiplePairs() {
        var solo = KitchenRound.forPairs(5, 1);
        check(KitchenRound.winner(solo) == -1, "single pair must reach quota");
        solo[0].served = KitchenRound.TARGET;
        check(KitchenRound.winner(solo) == 0, "single pair completes the cooperative goal");

        for (int count = 3; count <= 16; count++) {
            var race = KitchenRound.forPairs(17, count);
            check(race.length == count && KitchenRound.winner(race) == -1, "initial tie");
            var last = race[count - 1];
            fill(last, 0, 0);
            last.advance(KitchenRound.COOK);
            check(
                    last.stove(1, 0, false, 80) == PICKED_UP && last.serve(1, 0, 80) == SERVED,
                    "last pair can serve");
            check(KitchenRound.winner(race) == count - 1, "late leader after tied pairs");
            for (int i = 0; i < count - 1; i++) {
                var other = race[i];
                check(
                        other.phase(0) == PREP && other.phase(1) == CLOSED && other.served == 0,
                        "unrelated kitchens remain independent");
                fill(other, 0, 0);
                other.advance(KitchenRound.COOK);
                other.stove(0, 0, false, 80);
                other.serve(0, 0, 80);
                for (int viewer = 0; viewer < 2; viewer++)
                    for (int lane = 0; lane < 2; lane++)
                        check(
                                other.slip(viewer, lane).equals(last.slip(viewer, lane)),
                                "matching orders on both lanes");
            }
            check(KitchenRound.winner(race) == -1, "simultaneous tie");
            for (var kitchen : race) kitchen.missed = 1;
            race[1].missed = 0;
            check(KitchenRound.winner(race) == 1, "fewest lost orders");
            last.missed = 0;
            check(KitchenRound.winner(race) == -1, "tied leaders above remaining pairs");
            last.served = KitchenRound.TARGET;
            check(KitchenRound.winner(race) == count - 1, "first to target wins");
        }
    }

    private static KitchenRound kitchen(int seed) {
        return new KitchenRound(new Random(seed * 7919L));
    }

    // A player only gets their ingredient list by asking the other person.
    private static List<KitchenRound.Ingredient> relay(KitchenRound game, int side, int lane) {
        return game.slip(1 - side, lane).forPartner();
    }

    private static void privateOrders() {
        var openings = new HashSet<List<Integer>>();
        for (int seed = 0; seed < 256; seed++) {
            var game = kitchen(seed);
            openings.add(
                    List.of(
                            relay(game, 0, 0).getFirst().index(),
                            relay(game, 1, 0).getFirst().index()));
            check(
                    game.phase(1) == CLOSED && game.slip(0, 1).forPartner().isEmpty(),
                    "second ticket hidden");
            for (int viewer = 0; viewer < 2; viewer++) {
                var original = game.slip(viewer, 0);
                var otherView = game.slip(1 - viewer, 0);
                for (int n = 0; n < KitchenRound.PANTRY_SIZE; n++) {
                    game.take(viewer, n);
                    check(game.slip(viewer, 0).equals(original), "no hand-dependent hint");
                    check(
                            game.stove(viewer, 0, false, 0) == ADDED,
                            "no immediate correctness signal");
                    check(
                            game.slip(1 - viewer, 0).equals(otherView),
                            "partner sees no input or checkmark");
                    check(
                            game.slip(viewer, 0).forPartner().equals(original.forPartner())
                                    && game.slip(viewer, 0).placed() == 1,
                            "only actual placement count changes");
                    check(
                            game.stove(viewer, 0, true, 0) == UNDONE
                                    && game.hand(viewer).index() == n,
                            "same undo for every product");
                    check(game.slip(viewer, 0).equals(original), "undo is private");
                }
            }
        }
        check(
                openings.size() == 16,
                "every partner slip can correspond to all four own ingredients");
    }

    private static void blindCooking() {
        for (int mistake = 0; mistake < 3; mistake++) {
            var good = kitchen(14);
            var bad = kitchen(14);
            for (var game : List.of(good, bad)) {
                game.served = 6;
                game.streak = 4;
                game.advance(500);
                for (int side = 0; side < 2; side++) {
                    var list = relay(game, side, 1);
                    for (int i = 0; i < list.size(); i++) {
                        var item = list.get(i);
                        if (game == bad && side == 0) {
                            if (mistake == 0 && i == 0)
                                item =
                                        new KitchenRound.Ingredient(
                                                (item.index() + 1) % 4, item.chopped());
                            if (mistake == 1 && i == 0)
                                item = new KitchenRound.Ingredient(item.index(), !item.chopped());
                            if (mistake == 2) item = list.get(1 - i);
                        }
                        prepare(game, side, item);
                        check(
                                game.stove(side, 1, false, 500)
                                        == (side == 1 && i == 1 ? STARTED : ADDED),
                                "identical feedback");
                    }
                }
                game.advance(579);
                check(
                        game.stove(0, 1, true, 579) == IGNORED && game.phase(1) == COOKING,
                        "no undo during cooking");
            }
            for (int viewer = 0; viewer < 2; viewer++)
                check(good.slip(viewer, 1).equals(bad.slip(viewer, 1)), "no leaked check result");
            good.advance(580);
            bad.advance(580);
            check(
                    good.phase(1) == READY && bad.phase(1) == PREP,
                    "wrong product, cut or sequence loses batch");
            check(
                    bad.missed == 1
                            && bad.streak == 0
                            && bad.slip(0, 1).number() == 3
                            && bad.slip(1, 1).placed() == 0,
                    "fresh order, no retry oracle");
        }
    }

    private static void timedService() {
        boolean chopped = false;
        for (int seed = 0; seed < 100; seed++) {
            var game = kitchen(seed);
            for (int i = 0; i < KitchenRound.TARGET; i++) {
                int lane = i % 2;
                long now = i * 440L;
                int tier = i < 4 ? 0 : i < 7 ? 1 : 2;
                long opened = Math.max(0, i < 2 ? now : now - 440);
                check(
                        game.slip(0, lane).expires() == opened + (60 - 5 * tier) * 20L,
                        "scaled deadlines");
                int count = 0;
                for (int side = 0; side < 2; side++) {
                    for (var item : relay(game, side, lane)) {
                        count++;
                        if (item.chopped()) {
                            check(tier == 2, "chopping only in final tier");
                            chopped = true;
                        }
                    }
                }
                check(count == 2 + tier, "larger recipes only on renewal");
                // Allow 8s to exchange chat, 7s at the pantries, 4s cooking, 3s delivery.
                game.advance(now + 160);
                fill(game, lane, now + 300);
                game.advance(now + 380);
                check(
                        game.stove(lane, lane, false, now + 380) == PICKED_UP,
                        "either cook can carry");
                check(game.stove(1 - lane, lane, false, now + 380) == IGNORED, "one plate only");
                check(game.take(lane, 1) == IGNORED, "carried dish protected");
                check(
                        game.serve(1 - lane, lane, now + 380) == IGNORED,
                        "other player cannot serve");
                check(game.serve(lane, 1 - lane, now + 380) == IGNORED, "wrong counter");
                game.advance(now + 440);
                check(game.serve(lane, lane, now + 440) == SERVED, "delivery");
                check(game.serve(lane, lane, now + 440) == IGNORED, "cannot double score");
                check(game.phase(1) == PREP, "second lane opens");
            }
            check(
                    game.served == KitchenRound.TARGET
                            && game.best == game.served
                            && game.missed == 0
                            && game.served * 440 < KitchenRound.SECONDS * 20,
                    "quota reachable by chat");
        }
        check(chopped, "advanced orders vary preparation");
    }

    private static void doubleRush() {
        var game = kitchen(1);
        game.advance(499);
        check(game.phase(1) == CLOSED, "opening grace");
        game.advance(500);
        check(game.phase(1) == PREP, "second order opens even without first delivery");
        fill(game, 0, 500);
        fill(game, 1, 500);
        game.advance(580);
        check(game.stove(0, 1, false, 580) == PICKED_UP, "carry second dish");
        game.advance(819);
        check(game.phase(0) == READY, "full pickup window");
        game.advance(820);
        check(
                game.missed == 1 && game.phase(0) == PREP && game.plate(0) == 1,
                "only uncollected food burns");
        game.advance(1700);
        check(game.plate(0) == -1 && game.serve(0, 1, 1700) == IGNORED, "expired plate removed");
    }

    private static void fill(KitchenRound game, int lane, long tick) {
        for (int side = 0; side < 2; side++) {
            for (var item : relay(game, side, lane)) {
                prepare(game, side, item);
                game.stove(side, lane, false, tick);
            }
            if (side == 0) check(game.phase(lane) == PREP, "requires partner");
        }
        check(game.phase(lane) == COOKING, "full batch starts cooking");
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
