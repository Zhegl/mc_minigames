package me.petr1furious.potatominigames.games.clash;

import org.bukkit.Material;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

/**
 * Per-player 8-card Clash Royale deck with 4-card hand, 1 visible next card, FIFO 4-card draw queue
 * cycle, and continuous Elixir tracker (0..10).
 */
final class ClashDeck {
    static final int DECK_SIZE = 8;
    static final int HAND_SIZE = 4;
    static final double MAX_ELIXIR = 10.0;
    static final double DEFAULT_STARTING_ELIXIR = 5.0;
    static final double SECONDS_PER_ELIXIR_1X = 2.8;
    static final double SECONDS_PER_ELIXIR_2X = 1.4;
    static final double SECONDS_PER_ELIXIR_3X = 0.93;

    enum Preset {
        CLASSIC_BEATDOWN(
                Material.IRON_CHESTPLATE,
                List.of(
                        ClashCard.GIANT,
                        ClashCard.PRINCE,
                        ClashCard.MUSKETEER,
                        ClashCard.BABY_DRAGON,
                        ClashCard.SKELETON_ARMY,
                        ClashCard.TOMBSTONE,
                        ClashCard.FIREBALL,
                        ClashCard.ZAP)),
        HOG_CYCLE(
                Material.GOLDEN_AXE,
                List.of(
                        ClashCard.HOG_RIDER,
                        ClashCard.KNIGHT,
                        ClashCard.ARCHERS,
                        ClashCard.MINI_PEKKA,
                        ClashCard.CANNON,
                        ClashCard.MINIONS,
                        ClashCard.FIREBALL,
                        ClashCard.ZAP)),
        SPELL_BAIT(
                Material.BARREL,
                List.of(
                        ClashCard.GOBLIN_BARREL,
                        ClashCard.KNIGHT,
                        ClashCard.VALKYRIE,
                        ClashCard.SKELETON_ARMY,
                        ClashCard.INFERNO_TOWER,
                        ClashCard.ARCHERS,
                        ClashCard.ARROWS,
                        ClashCard.FREEZE)),
        AIR_SIEGE(
                Material.DRAGON_HEAD,
                List.of(
                        ClashCard.BABY_DRAGON,
                        ClashCard.MINIONS,
                        ClashCard.GIANT,
                        ClashCard.WIZARD,
                        ClashCard.VALKYRIE,
                        ClashCard.TOMBSTONE,
                        ClashCard.ARROWS,
                        ClashCard.FREEZE));

        private final Material icon;
        private final List<ClashCard> cards;

        Preset(Material icon, List<ClashCard> cards) {
            this.icon = icon;
            this.cards = List.copyOf(cards);
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        Material icon() {
            return icon;
        }

        List<ClashCard> cards() {
            return cards;
        }

        double averageCost() {
            int sum = 0;
            for (ClashCard card : cards) {
                sum += card.cost();
            }
            return sum / (double) cards.size();
        }

        String titleKey() {
            return "clash.deck." + id() + ".title";
        }

        String descriptionKey() {
            return "clash.deck." + id() + ".desc";
        }
    }

    private final List<ClashCard> allCards;
    private final ClashCard[] hand = new ClashCard[HAND_SIZE];
    private final Deque<ClashCard> queue = new ArrayDeque<>(HAND_SIZE);
    private double elixir;

    ClashDeck(Preset preset) {
        this(preset.cards(), DEFAULT_STARTING_ELIXIR, null);
    }

    ClashDeck(Preset preset, double startingElixir, Random random) {
        this(Objects.requireNonNull(preset, "preset").cards(), startingElixir, random);
    }

    ClashDeck(List<ClashCard> cards, double startingElixir) {
        this(cards, startingElixir, null);
    }

    ClashDeck(List<ClashCard> cards, double startingElixir, Random random) {
        validateDeck(cards);
        List<ClashCard> order = new ArrayList<>(cards);
        this.allCards = List.copyOf(order);
        if (random != null) {
            Collections.shuffle(order, random);
        }
        for (int i = 0; i < HAND_SIZE; i++) {
            hand[i] = order.get(i);
        }
        for (int i = HAND_SIZE; i < DECK_SIZE; i++) {
            queue.addLast(order.get(i));
        }
        this.elixir = clampElixir(startingElixir);
    }

    static boolean isValidDeck(Collection<ClashCard> cards) {
        if (cards == null || cards.size() != DECK_SIZE) {
            return false;
        }
        EnumSet<ClashCard> seen = EnumSet.noneOf(ClashCard.class);
        for (ClashCard card : cards) {
            if (card == null || !seen.add(card)) {
                return false;
            }
        }
        return true;
    }

    static void validateDeck(Collection<ClashCard> cards) {
        if (!isValidDeck(cards)) {
            throw new IllegalArgumentException(
                    "Clash deck must contain exactly " + DECK_SIZE + " distinct non-null cards");
        }
    }

    static double secondsPerElixir(int multiplier) {
        if (multiplier <= 1) {
            return SECONDS_PER_ELIXIR_1X;
        }
        if (multiplier == 2) {
            return SECONDS_PER_ELIXIR_2X;
        }
        return SECONDS_PER_ELIXIR_3X;
    }

    double elixir() {
        return elixir;
    }

    int wholeElixir() {
        return (int) Math.floor(elixir + 1e-9);
    }

    /** Fractional progress toward the next whole Elixir in [0.0, 0.999] for HUD/XP bars. */
    float elixirProgress() {
        int whole = wholeElixir();
        if (whole >= (int) MAX_ELIXIR) {
            return 0.0f;
        }
        double frac = Math.max(0.0, elixir - whole);
        return (float) Math.min(0.999, frac);
    }

    double regenerate(double deltaSeconds, int multiplier) {
        if (deltaSeconds <= 0.0 || multiplier <= 0) {
            return elixir;
        }
        elixir = clampElixir(elixir + deltaSeconds / secondsPerElixir(multiplier));
        return elixir;
    }

    /** Advances Elixir by one 10 Hz simulation tick (0.1s). */
    double tick(int multiplier) {
        return regenerate(0.1, multiplier);
    }

    void addElixir(double amount) {
        elixir = clampElixir(elixir + amount);
    }

    boolean canAfford(ClashCard card) {
        return card != null && elixir + 1e-9 >= card.cost();
    }

    boolean canAffordSlot(int slot) {
        return canAfford(handCard(slot));
    }

    ClashCard handCard(int slot) {
        checkSlot(slot);
        return hand[slot];
    }

    List<ClashCard> hand() {
        return List.of(hand);
    }

    ClashCard nextCard() {
        return queue.peekFirst();
    }

    List<ClashCard> drawQueue() {
        return List.copyOf(queue);
    }

    List<ClashCard> allCards() {
        return allCards;
    }

    double averageCost() {
        int sum = 0;
        for (ClashCard card : allCards) {
            sum += card.cost();
        }
        return sum / (double) allCards.size();
    }

    /**
     * Plays the card in {@code slot} (0..3) if affordable: deducts its cost, draws the head of the
     * FIFO queue into {@code slot}, and appends the played card to the back of the queue.
     *
     * @return the played card, or {@code null} if the player lacks Elixir
     */
    ClashCard playSlot(int slot) {
        checkSlot(slot);
        ClashCard played = hand[slot];
        if (!canAfford(played)) {
            return null;
        }
        elixir = clampElixir(elixir - played.cost());
        ClashCard drawn = queue.removeFirst();
        hand[slot] = drawn;
        queue.addLast(played);
        return played;
    }

    private static void checkSlot(int slot) {
        if (slot < 0 || slot >= HAND_SIZE) {
            throw new IllegalArgumentException(
                    "Hand slot must be in 0.." + (HAND_SIZE - 1) + ", got " + slot);
        }
    }

    private static double clampElixir(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(MAX_ELIXIR, value));
    }
}
