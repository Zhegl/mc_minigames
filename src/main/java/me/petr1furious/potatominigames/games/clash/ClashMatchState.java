package me.petr1furious.potatominigames.games.clash;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

/**
 * Pure deterministic match state for Clash Royale: 6 Crown Towers, King activation, Crown scoring,
 * deploy-zone &amp; pocket validation, phase clock, Sudden Death overtime, and Tiebreaker drain.
 */
final class ClashMatchState {
    static final double HALF_X = 18.0;
    static final double HALF_Z = 32.0;
    static final double RIVER_HALF_Z = 2.0;
    static final double LEFT_BRIDGE_MIN_X = -11.5;
    static final double LEFT_BRIDGE_MAX_X = -7.5;
    static final double RIGHT_BRIDGE_MIN_X = 7.5;
    static final double RIGHT_BRIDGE_MAX_X = 11.5;
    static final double POCKET_MAX_Z = 12.0;

    static final double PRINCESS_RADIUS = 2.5;
    static final double KING_RADIUS = 3.5;
    static final double PRINCESS_MAX_HP = 2400.0;
    static final double KING_MAX_HP = 4000.0;

    static final double TOWER_RANGE = 14.0;
    static final double PRINCESS_DAMAGE = 90.0;
    static final int PRINCESS_HIT_INTERVAL_TICKS = 8;
    static final double KING_DAMAGE = 105.0;
    static final int KING_HIT_INTERVAL_TICKS = 10;

    static final int DEFAULT_REGULAR_SECONDS = 120;
    static final int DEFAULT_DOUBLE_ELIXIR_SECONDS = 60;
    static final int DEFAULT_OVERTIME_SECONDS = 60;
    static final double TIEBREAKER_DRAIN_PER_SECOND = 250.0;

    enum Phase {
        REGULAR,
        DOUBLE_ELIXIR,
        OVERTIME,
        TRIPLE_OVERTIME,
        TIEBREAKER,
        FINISHED
    }

    enum TowerSlot {
        BLUE_LEFT(ClashTeam.BLUE, -9.5, -19.5, false, -1),
        BLUE_RIGHT(ClashTeam.BLUE, 9.5, -19.5, false, 1),
        BLUE_KING(ClashTeam.BLUE, 0.0, -27.5, true, 0),
        RED_LEFT(ClashTeam.RED, -9.5, 19.5, false, -1),
        RED_RIGHT(ClashTeam.RED, 9.5, 19.5, false, 1),
        RED_KING(ClashTeam.RED, 0.0, 27.5, true, 0);

        private final ClashTeam team;
        private final double x;
        private final double z;
        private final boolean king;
        private final int laneSign;

        TowerSlot(ClashTeam team, double x, double z, boolean king, int laneSign) {
            this.team = team;
            this.x = x;
            this.z = z;
            this.king = king;
            this.laneSign = laneSign;
        }

        ClashTeam team() {
            return team;
        }

        double x() {
            return x;
        }

        double z() {
            return z;
        }

        boolean isKing() {
            return king;
        }

        boolean isPrincess() {
            return !king;
        }

        /** -1 for left lane (X &lt; 0), +1 for right lane (X &gt; 0), 0 for King. */
        int laneSign() {
            return laneSign;
        }

        double radius() {
            return king ? KING_RADIUS : PRINCESS_RADIUS;
        }

        double maxHp() {
            return king ? KING_MAX_HP : PRINCESS_MAX_HP;
        }

        double attackDamage() {
            return king ? KING_DAMAGE : PRINCESS_DAMAGE;
        }

        int hitIntervalTicks() {
            return king ? KING_HIT_INTERVAL_TICKS : PRINCESS_HIT_INTERVAL_TICKS;
        }

        static TowerSlot kingOf(ClashTeam team) {
            return Objects.requireNonNull(team, "team") == ClashTeam.BLUE ? BLUE_KING : RED_KING;
        }

        static TowerSlot leftPrincessOf(ClashTeam team) {
            return Objects.requireNonNull(team, "team") == ClashTeam.BLUE ? BLUE_LEFT : RED_LEFT;
        }

        static TowerSlot rightPrincessOf(ClashTeam team) {
            return Objects.requireNonNull(team, "team") == ClashTeam.BLUE ? BLUE_RIGHT : RED_RIGHT;
        }

        static List<TowerSlot> forTeam(ClashTeam team) {
            return Objects.requireNonNull(team, "team") == ClashTeam.BLUE
                    ? List.of(BLUE_LEFT, BLUE_RIGHT, BLUE_KING)
                    : List.of(RED_LEFT, RED_RIGHT, RED_KING);
        }
    }

    static final class TowerState {
        private final TowerSlot slot;
        private final double maxHp;
        private double hp;
        private boolean active;

        private TowerState(TowerSlot slot) {
            this.slot = slot;
            this.maxHp = slot.maxHp();
            this.hp = this.maxHp;
            this.active = !slot.isKing();
        }

        TowerSlot slot() {
            return slot;
        }

        ClashTeam team() {
            return slot.team();
        }

        boolean isKing() {
            return slot.isKing();
        }

        boolean isPrincess() {
            return slot.isPrincess();
        }

        double x() {
            return slot.x();
        }

        double z() {
            return slot.z();
        }

        double radius() {
            return slot.radius();
        }

        double hp() {
            return hp;
        }

        double maxHp() {
            return maxHp;
        }

        double hpRatio() {
            return maxHp > 0.0 ? Math.max(0.0, hp / maxHp) : 0.0;
        }

        boolean alive() {
            return hp > 0.0;
        }

        boolean destroyed() {
            return hp <= 0.0;
        }

        boolean active() {
            return active && alive();
        }
    }

    record DamageResult(
            TowerSlot slot,
            double appliedDamage,
            boolean kingActivated,
            boolean towerDestroyed,
            boolean matchFinished,
            ClashTeam winner) {}

    record TickResult(
            Phase previousPhase,
            Phase currentPhase,
            List<TowerSlot> tiebreakerDestroyed,
            boolean matchFinished,
            ClashTeam winner) {
        boolean phaseChanged() {
            return previousPhase != currentPhase;
        }
    }

    private final int regularSeconds;
    private final int doubleElixirSeconds;
    private final int overtimeSeconds;
    private final EnumMap<TowerSlot, TowerState> towers = new EnumMap<>(TowerSlot.class);

    private Phase phase = Phase.REGULAR;
    private double elapsedSeconds;
    private int blueCrowns;
    private int redCrowns;
    private ClashTeam winner;

    ClashMatchState() {
        this(DEFAULT_REGULAR_SECONDS, DEFAULT_DOUBLE_ELIXIR_SECONDS, DEFAULT_OVERTIME_SECONDS);
    }

    ClashMatchState(ClashConfig config) {
        this(
                Objects.requireNonNull(config, "config").regularSeconds.get(),
                config.doubleElixirSeconds.get(),
                config.overtimeSeconds.get());
    }

    ClashMatchState(int regularSeconds, int doubleElixirSeconds, int overtimeSeconds) {
        if (regularSeconds <= 0 || doubleElixirSeconds <= 0 || overtimeSeconds <= 0) {
            throw new IllegalArgumentException("Phase durations must be positive");
        }
        this.regularSeconds = regularSeconds;
        this.doubleElixirSeconds = doubleElixirSeconds;
        this.overtimeSeconds = overtimeSeconds;
        for (TowerSlot slot : TowerSlot.values()) {
            towers.put(slot, new TowerState(slot));
        }
    }

    Phase phase() {
        return phase;
    }

    boolean isFinished() {
        return phase == Phase.FINISHED;
    }

    boolean isSuddenDeath() {
        return phase == Phase.OVERTIME || phase == Phase.TRIPLE_OVERTIME;
    }

    ClashTeam winner() {
        return winner;
    }

    double elapsedSeconds() {
        return elapsedSeconds;
    }

    int regularSeconds() {
        return regularSeconds;
    }

    int doubleElixirSeconds() {
        return doubleElixirSeconds;
    }

    int overtimeSeconds() {
        return overtimeSeconds;
    }

    /** Remaining clock seconds in the current regulation or overtime window. */
    double remainingClockSeconds() {
        double regulationEnd = regularSeconds + doubleElixirSeconds;
        double overtimeEnd = regulationEnd + overtimeSeconds;
        return switch (phase) {
            case REGULAR, DOUBLE_ELIXIR -> Math.max(0.0, regulationEnd - elapsedSeconds);
            case OVERTIME, TRIPLE_OVERTIME -> Math.max(0.0, overtimeEnd - elapsedSeconds);
            case TIEBREAKER, FINISHED -> 0.0;
        };
    }

    int elixirMultiplier() {
        return switch (phase) {
            case REGULAR -> 1;
            case DOUBLE_ELIXIR, OVERTIME -> 2;
            case TRIPLE_OVERTIME -> 3;
            case TIEBREAKER, FINISHED -> 0;
        };
    }

    int crowns(ClashTeam team) {
        return Objects.requireNonNull(team, "team") == ClashTeam.BLUE ? blueCrowns : redCrowns;
    }

    TowerState tower(TowerSlot slot) {
        return towers.get(Objects.requireNonNull(slot, "slot"));
    }

    List<TowerState> towers() {
        List<TowerState> result = new ArrayList<>(TowerSlot.values().length);
        for (TowerSlot slot : TowerSlot.values()) {
            result.add(towers.get(slot));
        }
        return List.copyOf(result);
    }

    List<TowerState> towers(ClashTeam team) {
        List<TowerSlot> slots = TowerSlot.forTeam(team);
        List<TowerState> result = new ArrayList<>(slots.size());
        for (TowerSlot slot : slots) {
            result.add(towers.get(slot));
        }
        return List.copyOf(result);
    }

    List<TowerState> aliveTowers(ClashTeam team) {
        List<TowerState> result = new ArrayList<>(3);
        for (TowerSlot slot : TowerSlot.forTeam(team)) {
            TowerState state = towers.get(slot);
            if (state.alive()) {
                result.add(state);
            }
        }
        return List.copyOf(result);
    }

    boolean isKingActive(ClashTeam team) {
        return tower(TowerSlot.kingOf(team)).active();
    }

    boolean isLeftPocketUnlocked(ClashTeam attacker) {
        return tower(TowerSlot.leftPrincessOf(attacker.opposite())).destroyed();
    }

    boolean isRightPocketUnlocked(ClashTeam attacker) {
        return tower(TowerSlot.rightPrincessOf(attacker.opposite())).destroyed();
    }

    static boolean isInArena(double x, double z) {
        return Double.isFinite(x)
                && Double.isFinite(z)
                && Math.abs(x) <= HALF_X
                && Math.abs(z) <= HALF_Z;
    }

    static boolean isInRiver(double z) {
        return Math.abs(z) <= RIVER_HALF_Z;
    }

    static boolean isOnBridge(double x) {
        return (x >= LEFT_BRIDGE_MIN_X && x <= LEFT_BRIDGE_MAX_X)
                || (x >= RIGHT_BRIDGE_MIN_X && x <= RIGHT_BRIDGE_MAX_X);
    }

    /**
     * Validates whether {@code team} can deploy {@code card} at {@code (x, z)}. Spells can target
     * anywhere inside the arena; troops and buildings require own side or an unlocked enemy pocket,
     * outside the river and intact tower footprints.
     */
    boolean canDeploy(ClashTeam team, ClashCard card, double x, double z) {
        if (team == null || card == null || !isInArena(x, z)) {
            return false;
        }
        if (phase == Phase.TIEBREAKER || phase == Phase.FINISHED) {
            return false;
        }
        if (card.isSpell()) {
            return true;
        }
        if (isInRiver(z)) {
            return false;
        }
        for (TowerState state : towers.values()) {
            if (state.alive() && Math.hypot(x - state.x(), z - state.z()) < state.radius() - 0.5) {
                return false;
            }
        }
        if (team == ClashTeam.BLUE) {
            if (z < -RIVER_HALF_Z) {
                return true;
            }
            if (z > RIVER_HALF_Z && z <= POCKET_MAX_Z) {
                return (x <= 0.0 && isLeftPocketUnlocked(ClashTeam.BLUE))
                        || (x >= 0.0 && isRightPocketUnlocked(ClashTeam.BLUE));
            }
            return false;
        }
        if (z > RIVER_HALF_Z) {
            return true;
        }
        if (z < -RIVER_HALF_Z && z >= -POCKET_MAX_Z) {
            return (x <= 0.0 && isLeftPocketUnlocked(ClashTeam.RED))
                    || (x >= 0.0 && isRightPocketUnlocked(ClashTeam.RED));
        }
        return false;
    }

    DamageResult damageTower(TowerSlot slot, double amount) {
        Objects.requireNonNull(slot, "slot");
        TowerState target = towers.get(slot);
        if (phase == Phase.FINISHED || !target.alive() || !Double.isFinite(amount) || amount <= 0) {
            return new DamageResult(slot, 0.0, false, false, phase == Phase.FINISHED, winner);
        }

        boolean kingActivated = false;
        if (slot.isKing() && !target.active) {
            target.active = true;
            kingActivated = true;
        }

        double applied = Math.min(target.hp, amount);
        target.hp = Math.max(0.0, target.hp - applied);
        if (target.hp > 1e-9) {
            return new DamageResult(slot, applied, kingActivated, false, false, winner);
        }

        target.hp = 0.0;
        target.active = false;
        ClashTeam attacker = slot.team().opposite();

        if (slot.isKing()) {
            setCrowns(attacker, 3);
            finishMatch(attacker);
            return new DamageResult(slot, applied, kingActivated, true, true, winner);
        }

        incrementCrowns(attacker);
        TowerState defenderKing = towers.get(TowerSlot.kingOf(slot.team()));
        if (defenderKing.alive() && !defenderKing.active) {
            defenderKing.active = true;
            kingActivated = true;
        }

        if (isSuddenDeath() && blueCrowns != redCrowns) {
            finishMatch(blueCrowns > redCrowns ? ClashTeam.BLUE : ClashTeam.RED);
        }
        return new DamageResult(
                slot, applied, kingActivated, true, phase == Phase.FINISHED, winner);
    }

    TickResult stepTime(double deltaSeconds) {
        Phase previous = phase;
        if (phase == Phase.FINISHED || !Double.isFinite(deltaSeconds) || deltaSeconds <= 0.0) {
            return new TickResult(previous, phase, List.of(), phase == Phase.FINISHED, winner);
        }

        double previousElapsed = elapsedSeconds;
        elapsedSeconds += deltaSeconds;

        double doubleStart = regularSeconds;
        double overtimeStart = regularSeconds + doubleElixirSeconds;
        double tripleStart = overtimeStart + (overtimeSeconds / 2.0);
        double tiebreakerStart = overtimeStart + overtimeSeconds;

        if (phase == Phase.REGULAR && elapsedSeconds >= doubleStart) {
            phase = Phase.DOUBLE_ELIXIR;
        }
        if (phase == Phase.DOUBLE_ELIXIR && elapsedSeconds >= overtimeStart) {
            if (blueCrowns != redCrowns) {
                finishMatch(blueCrowns > redCrowns ? ClashTeam.BLUE : ClashTeam.RED);
                return new TickResult(previous, phase, List.of(), true, winner);
            }
            phase = Phase.OVERTIME;
        }
        if (phase == Phase.OVERTIME && elapsedSeconds >= tripleStart) {
            phase = Phase.TRIPLE_OVERTIME;
        }
        if (phase == Phase.TRIPLE_OVERTIME && elapsedSeconds >= tiebreakerStart) {
            if (blueCrowns != redCrowns) {
                finishMatch(blueCrowns > redCrowns ? ClashTeam.BLUE : ClashTeam.RED);
                return new TickResult(previous, phase, List.of(), true, winner);
            }
            phase = Phase.TIEBREAKER;
        }

        List<TowerSlot> tiebreakerDestroyed = List.of();
        if (phase == Phase.TIEBREAKER) {
            double tiebreakerSeconds =
                    previous == Phase.TIEBREAKER
                            ? deltaSeconds
                            : Math.max(
                                    0.0,
                                    elapsedSeconds - Math.max(previousElapsed, tiebreakerStart));
            if (tiebreakerSeconds > 0.0) {
                tiebreakerDestroyed = applyTiebreakerDrain(tiebreakerSeconds);
            }
        }

        return new TickResult(
                previous, phase, tiebreakerDestroyed, phase == Phase.FINISHED, winner);
    }

    private List<TowerSlot> applyTiebreakerDrain(double seconds) {
        double remainingDrain = seconds * TIEBREAKER_DRAIN_PER_SECOND;
        List<TowerSlot> destroyed = new ArrayList<>();

        while (remainingDrain > 1e-9 && phase == Phase.TIEBREAKER) {
            double minAliveHp = Double.POSITIVE_INFINITY;
            for (TowerState state : towers.values()) {
                if (state.alive() && state.hp < minAliveHp) {
                    minAliveHp = state.hp;
                }
            }
            if (!Double.isFinite(minAliveHp)) {
                finishMatch(null);
                break;
            }

            double stepDrain = Math.min(remainingDrain, minAliveHp);
            remainingDrain -= stepDrain;

            for (TowerState state : towers.values()) {
                if (!state.alive()) {
                    continue;
                }
                state.hp = Math.max(0.0, state.hp - stepDrain);
                if (state.hp <= 1e-9) {
                    state.hp = 0.0;
                    state.active = false;
                    destroyed.add(state.slot);
                    ClashTeam attacker = state.team().opposite();
                    if (state.slot.isKing()) {
                        setCrowns(attacker, 3);
                    } else {
                        incrementCrowns(attacker);
                    }
                }
            }

            if (blueCrowns != redCrowns) {
                finishMatch(blueCrowns > redCrowns ? ClashTeam.BLUE : ClashTeam.RED);
                break;
            }

            boolean anyAlive = false;
            for (TowerState state : towers.values()) {
                if (state.alive()) {
                    anyAlive = true;
                    break;
                }
            }
            if (!anyAlive) {
                finishMatch(null);
                break;
            }
        }
        return List.copyOf(destroyed);
    }

    private void incrementCrowns(ClashTeam team) {
        if (team == ClashTeam.BLUE) {
            blueCrowns = Math.min(3, blueCrowns + 1);
        } else {
            redCrowns = Math.min(3, redCrowns + 1);
        }
    }

    private void setCrowns(ClashTeam team, int value) {
        int clamped = Math.max(0, Math.min(3, value));
        if (team == ClashTeam.BLUE) {
            blueCrowns = Math.max(blueCrowns, clamped);
        } else {
            redCrowns = Math.max(redCrowns, clamped);
        }
    }

    private void finishMatch(ClashTeam matchWinner) {
        this.winner = matchWinner;
        this.phase = Phase.FINISHED;
    }
}
