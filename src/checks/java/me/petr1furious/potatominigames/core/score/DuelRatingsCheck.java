package me.petr1furious.potatominigames.core.score;

import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

public final class DuelRatingsCheck {
    public static void main(String[] args) throws Exception {
        var directory = Files.createTempDirectory("duels-check");
        var file = directory.resolve("duels.yml");
        try {
            var ratings = new DuelRatings(file);
            var a = new UUID(0, 1);
            var b = new UUID(0, 2);
            var c = new UUID(0, 3);
            check(
                    ratings.get("pvp", a).elo() == 1200 && !Files.exists(file),
                    "Read-only initial rating");
            check(
                    ratings.opponent("pvp", List.of(a, b, c)).equals(b),
                    "Ties preserve arrival order");
            check(ratings.record("pvp", a, b, a) == 16, "Equal starting ratings");
            var loaded = new DuelRatings(file);
            check(
                    loaded.get("pvp", a).equals(new DuelRatings.Record(1216, 1, 0, 0))
                            && loaded.get("pvp", b).equals(new DuelRatings.Record(1184, 0, 0, 1)),
                    "Both records persist");
            check(
                    loaded.opponent("pvp", List.of(a, b, c)).equals(c),
                    "Closest rating for longest waiter");
            check(loaded.record("pvp", a, b, null) == -1, "Unequal draw");
            check(loaded.record("pvp", b, a, b) == 17, "Upset bonus");
            check(loaded.get("pvp", a).elo() + loaded.get("pvp", b).elo() == 2400, "Conservation");
            for (String mode : List.of("pillars", "sumo", "bridges", "rounds")) {
                check(
                        loaded.get(mode, a).equals(new DuelRatings.Record(1200, 0, 0, 0)),
                        "Independent rating " + mode);
                check(
                        loaded.record(mode, b, a, null) == 0 && loaded.get(mode, a).draws() == 1,
                        "Equal draw " + mode);
            }
            try {
                loaded.record("pvp", a, b, c);
                throw new AssertionError("Foreign winner accepted");
            } catch (IllegalArgumentException expected) {
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
