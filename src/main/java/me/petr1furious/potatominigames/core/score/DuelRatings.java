package me.petr1furious.potatominigames.core.score;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Main-thread Elo ledger. Each match updates both players in one file replacement. */
public final class DuelRatings {
    public static final int START = 1200;
    private static final int K = 32;

    public record Record(int elo, int wins, int draws, int losses) {
        Record after(int delta, double score) {
            return new Record(
                    elo + delta,
                    wins + (score == 1 ? 1 : 0),
                    draws + (score == 0.5 ? 1 : 0),
                    losses + (score == 0 ? 1 : 0));
        }
    }

    private final Path file;
    private final YamlConfiguration data = new YamlConfiguration();

    public DuelRatings(Path file) {
        this.file = file;
        if (Files.exists(file)) {
            try {
                data.load(file.toFile());
            } catch (IOException | InvalidConfigurationException e) {
                throw new IllegalStateException(
                        "Cannot read duel ratings, leaving the file intact", e);
            }
        }
    }

    public Record get(String mode, UUID id) {
        String p = mode + "." + id + ".";
        return new Record(
                data.getInt(p + "elo", START),
                data.getInt(p + "wins"),
                data.getInt(p + "draws"),
                data.getInt(p + "losses"));
    }

    private void put(String mode, UUID id, Record entry) {
        String p = mode + "." + id + ".";
        data.set(p + "elo", entry.elo());
        data.set(p + "wins", entry.wins());
        data.set(p + "draws", entry.draws());
        data.set(p + "losses", entry.losses());
    }

    /** Oldest player gets the closest available opponent. Equal gaps keep arrival order. */
    public UUID opponent(String mode, List<UUID> waiting) {
        int rating = get(mode, waiting.getFirst()).elo();
        return waiting.stream()
                .skip(1)
                .min(Comparator.comparingInt(id -> Math.abs(get(mode, id).elo() - rating)))
                .orElseThrow();
    }

    /** Returns the first player's change. A null winner denotes a completed draw. */
    public int record(String mode, UUID first, UUID second, UUID winner) throws IOException {
        if (first.equals(second)
                || winner != null && !first.equals(winner) && !second.equals(winner))
            throw new IllegalArgumentException("Invalid duel result");
        Record a = get(mode, first), b = get(mode, second);
        double score = winner == null ? 0.5 : first.equals(winner) ? 1 : 0;
        double expected = 1.0 / (1.0 + Math.pow(10.0, (b.elo() - a.elo()) / 400.0));
        int delta = (int) Math.round(K * (score - expected));
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "duels-", ".tmp");
        try {
            put(mode, first, a.after(delta, score));
            put(mode, second, b.after(-delta, 1 - score));
            data.save(temp.toFile());
            try {
                Files.move(
                        temp,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            put(mode, first, a);
            put(mode, second, b);
            Files.deleteIfExists(temp);
            throw e;
        }
        return delta;
    }
}
