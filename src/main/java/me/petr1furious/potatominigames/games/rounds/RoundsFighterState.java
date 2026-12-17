package me.petr1furious.potatominigames.games.rounds;

import org.bukkit.Location;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Per-player, per-round mutable combat state for ROUNDS, reset cleanly before every round. */
final class RoundsFighterState {
    private static final long HISTORY_RETENTION_MS = 6_000L;

    record HistoryPoint(long atMs, Location location, double health) {}

    final UUID playerId;
    final Map<RoundsCard, Long> perkIcdUntil = new HashMap<>();
    private final Set<RoundsCard> protectedCooldowns = EnumSet.noneOf(RoundsCard.class);

    final Map<UUID, Deque<RoundsBalance.TimedAmount>> burstDealtTo = new HashMap<>();
    final Deque<RoundsBalance.TimedAmount> sustainLog = new ArrayDeque<>();
    final Deque<RoundsBalance.TimedAmount> satiatedLog = new ArrayDeque<>();

    long antiHealUntilMs;
    long controlImmuneUntilMs;
    long darknessImmuneUntilMs;

    boolean cheatDeathUsed;
    double shieldStamina = RoundsBalance.SHIELD_MAX_STAMINA;
    long shieldBrokenUntilMs;
    long shieldLastBlockMs;

    int airJumpsUsed;
    boolean wallJumpUsed;
    boolean secondWindUsed;
    long secondWindJumpUntilMs;
    int hangTicks;
    int skyCharges;
    double groundHeat;
    long lastJumpPadMs;

    long lastSneakPressMs;
    long parryLockoutUntilMs;
    boolean wasSneaking;

    long stillSinceMs;
    Location lastMoveLoc;
    long ambushBuffUntilMs;

    int sprintTicks;
    boolean staticCharged;

    int whiffStacks;
    int resonanceStacks;
    int vampFeastStacks;
    int katanaHits;
    long katanaWindowUntilMs;
    int bloodAxeHealsRemaining;

    UUID tunnelTarget;
    int tunnelStacks;
    long tunnelLastHitMs;

    UUID flankLastTarget;
    long flankLastHitMs;

    long lastDamagedMs;
    double lastDamageTaken;
    UUID lastAttacker;
    long lastAttackerMs;
    final Map<UUID, Long> recentDamagers = new HashMap<>();
    final Map<UUID, Long> igniteCooldownByTarget = new HashMap<>();

    long kbTagUntilMs;
    long kbTagStartedMs;
    UUID kbTagAttacker;
    double kbTagSpeed;
    Location kbTagStartLoc;

    int stormHitCounter;
    long actionBarLockUntilMs;

    long dashBuffUntilMs;
    long voidPearlBuffUntilMs;
    long glideDashBuffUntilMs;
    long wallJumpBuffUntilMs;
    long enderTeleBuffUntilMs;
    int igniteHitCounter;
    boolean sparkArmed;
    long sparkUntilMs;

    long invisibleUntilMs;
    long lastCombatActivityMs;

    int echoUseCounter;
    int nextChaosRoll;

    String adaptiveType;
    long adaptiveUntilMs;

    RoundsCard mirroredCard;
    RoundsCard plagiarizedCard;

    long enderShotArmedUntilMs;
    boolean enderShotInFlight;

    Location lastPlacedWool;
    long lastPlacedWoolAtMs;

    UUID boardingMarkTarget;
    long boardingMarkUntilMs;

    UUID hybridLastTarget;
    long hybridLastAtMs;
    boolean hybridLastWasMelee;

    long maceLandSmashAtMs;
    UUID maceLandSmashTarget;

    UUID stickyBombAttacker;
    long stickyBombDetonateAtMs;
    BukkitTask stickyBombTask;

    final Deque<HistoryPoint> history = new ArrayDeque<>();

    long lastMineHitMs;
    long lastPitBounceMs;
    long invulnNoAttackUntilMs;

    RoundsFighterState(UUID playerId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
    }

    void reset() {
        perkIcdUntil.clear();
        protectedCooldowns.clear();
        burstDealtTo.clear();
        sustainLog.clear();
        satiatedLog.clear();

        antiHealUntilMs = 0L;
        controlImmuneUntilMs = 0L;
        darknessImmuneUntilMs = 0L;

        cheatDeathUsed = false;
        shieldStamina = RoundsBalance.SHIELD_MAX_STAMINA;
        shieldBrokenUntilMs = 0L;
        shieldLastBlockMs = 0L;

        airJumpsUsed = 0;
        wallJumpUsed = false;
        secondWindUsed = false;
        secondWindJumpUntilMs = 0L;
        hangTicks = 0;
        skyCharges = 0;
        groundHeat = 0.0;
        lastJumpPadMs = 0L;

        lastSneakPressMs = 0L;
        parryLockoutUntilMs = 0L;
        wasSneaking = false;

        stillSinceMs = 0L;
        lastMoveLoc = null;
        ambushBuffUntilMs = 0L;

        sprintTicks = 0;
        staticCharged = false;

        whiffStacks = 0;
        resonanceStacks = 0;
        vampFeastStacks = 0;
        katanaHits = 0;
        katanaWindowUntilMs = 0L;
        bloodAxeHealsRemaining = 0;

        tunnelTarget = null;
        tunnelStacks = 0;
        tunnelLastHitMs = 0L;

        flankLastTarget = null;
        flankLastHitMs = 0L;

        lastDamagedMs = 0L;
        lastDamageTaken = 0.0;
        lastAttacker = null;
        lastAttackerMs = 0L;
        recentDamagers.clear();
        igniteCooldownByTarget.clear();

        kbTagUntilMs = 0L;
        kbTagStartedMs = 0L;
        kbTagAttacker = null;
        kbTagSpeed = 0.0;
        kbTagStartLoc = null;

        stormHitCounter = 0;
        actionBarLockUntilMs = 0L;

        dashBuffUntilMs = 0L;
        voidPearlBuffUntilMs = 0L;
        glideDashBuffUntilMs = 0L;
        wallJumpBuffUntilMs = 0L;
        enderTeleBuffUntilMs = 0L;
        igniteHitCounter = 0;
        sparkArmed = false;
        sparkUntilMs = 0L;

        invisibleUntilMs = 0L;
        lastCombatActivityMs = 0L;

        echoUseCounter = 0;
        nextChaosRoll = 0;

        adaptiveType = null;
        adaptiveUntilMs = 0L;

        mirroredCard = null;
        plagiarizedCard = null;

        enderShotArmedUntilMs = 0L;
        enderShotInFlight = false;

        lastPlacedWool = null;
        lastPlacedWoolAtMs = 0L;

        boardingMarkTarget = null;
        boardingMarkUntilMs = 0L;

        hybridLastTarget = null;
        hybridLastAtMs = 0L;
        hybridLastWasMelee = false;

        maceLandSmashAtMs = 0L;
        maceLandSmashTarget = null;

        stickyBombAttacker = null;
        stickyBombDetonateAtMs = 0L;
        if (stickyBombTask != null) {
            stickyBombTask.cancel();
            stickyBombTask = null;
        }

        history.clear();

        lastMineHitMs = 0L;
        lastPitBounceMs = 0L;
        invulnNoAttackUntilMs = 0L;
    }

    boolean isReady(RoundsCard card, long nowMs) {
        return nowMs >= perkIcdUntil.getOrDefault(card, 0L);
    }

    void setCooldown(RoundsCard card, long nowMs, long baseMs, double cdr, boolean protectedCd) {
        if (card == null) return;
        long cd = RoundsBalance.applyCooldown(baseMs, cdr, protectedCd);
        perkIcdUntil.put(card, nowMs + cd);
        if (protectedCd) {
            protectedCooldowns.add(card);
        } else {
            protectedCooldowns.remove(card);
        }
    }

    long remainingMs(RoundsCard card, long nowMs) {
        return Math.max(0L, perkIcdUntil.getOrDefault(card, 0L) - nowMs);
    }

    void reduceNonProtectedCooldowns(long amountMs) {
        if (amountMs <= 0L) return;
        for (var entry : perkIcdUntil.entrySet()) {
            if (!protectedCooldowns.contains(entry.getKey())) {
                entry.setValue(Math.max(0L, entry.getValue() - amountMs));
            }
        }
    }

    RoundsCard reduceLongestAccelerableCooldown(long nowMs, long reductionMs) {
        if (reductionMs <= 0L) return null;
        RoundsCard best = null;
        long bestRem = 0L;
        for (var entry : perkIcdUntil.entrySet()) {
            RoundsCard card = entry.getKey();
            if (protectedCooldowns.contains(card)) continue;
            long rem = entry.getValue() - nowMs;
            if (rem > bestRem) {
                bestRem = rem;
                best = card;
            }
        }
        if (best == null) return null;
        perkIcdUntil.put(best, Math.max(nowMs, perkIcdUntil.get(best) - reductionMs));
        return best;
    }

    boolean hasAntiHeal(long nowMs) {
        return nowMs < antiHealUntilMs;
    }

    void applyAntiHeal(long nowMs) {
        antiHealUntilMs = Math.max(antiHealUntilMs, nowMs + RoundsBalance.ANTI_HEAL_DURATION_MS);
    }

    double applyBurstCap(UUID victim, long nowMs, double dmg) {
        if (dmg <= 0.0) return 0.0;
        if (victim == null) return dmg;
        Deque<RoundsBalance.TimedAmount> window =
                burstDealtTo.computeIfAbsent(victim, unused -> new ArrayDeque<>());
        return RoundsBalance.applyBurstBudget(window, nowMs, dmg);
    }

    double applySustainCap(long nowMs, double amount) {
        return RoundsBalance.applySustainBudget(sustainLog, nowMs, amount);
    }

    double applySatiatedCap(long nowMs, double amount) {
        return RoundsBalance.applySatiatedBudget(satiatedLog, sustainLog, nowMs, amount);
    }

    boolean canControl(long nowMs) {
        return nowMs >= controlImmuneUntilMs;
    }

    void markControlled(long nowMs) {
        controlImmuneUntilMs = nowMs + RoundsBalance.CONTROL_IMMUNITY_MS;
    }

    boolean canDarken(long nowMs) {
        return nowMs >= darknessImmuneUntilMs;
    }

    void markDarkened(long nowMs) {
        darknessImmuneUntilMs = nowMs + RoundsBalance.DARKNESS_IMMUNITY_MS;
    }

    boolean isShieldBroken(long nowMs) {
        return nowMs < shieldBrokenUntilMs;
    }

    void recordDamager(UUID attacker, long nowMs) {
        if (attacker == null || attacker.equals(playerId)) return;
        lastAttacker = attacker;
        lastAttackerMs = nowMs;
        recentDamagers.put(attacker, nowMs);
    }

    List<UUID> recentAssisters(UUID killer, long nowMs, long windowMs) {
        List<UUID> assisters = new ArrayList<>();
        Iterator<Map.Entry<UUID, Long>> it = recentDamagers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            if (nowMs - entry.getValue() > windowMs) {
                it.remove();
                continue;
            }
            if (killer == null || !killer.equals(entry.getKey())) {
                assisters.add(entry.getKey());
            }
        }
        return assisters;
    }

    void recordHistory(long nowMs, Location location, double health) {
        if (location == null) return;
        while (!history.isEmpty() && nowMs - history.peekFirst().atMs() > HISTORY_RETENTION_MS) {
            history.removeFirst();
        }
        history.addLast(new HistoryPoint(nowMs, location.clone(), health));
    }

    HistoryPoint historyAtOrBefore(long targetMs) {
        HistoryPoint best = null;
        for (HistoryPoint point : history) {
            if (point.atMs() <= targetMs) {
                best = point;
            } else {
                break;
            }
        }
        return best != null ? best : history.peekFirst();
    }

    double healthLostInLast(long nowMs, long windowMs, double currentHp) {
        if (history.isEmpty() || windowMs <= 0L) return 0.0;
        long cutoff = nowMs - windowMs;
        double maxHp = -1.0;
        for (HistoryPoint point : history) {
            if (point.atMs() >= cutoff && point.atMs() <= nowMs && point.health() > maxHp) {
                maxHp = point.health();
            }
        }
        if (maxHp < 0.0) return 0.0;
        return Math.max(0.0, maxHp - currentHp);
    }

    boolean invulnerableNoAttack(long nowMs) {
        return nowMs < invulnNoAttackUntilMs;
    }
}
