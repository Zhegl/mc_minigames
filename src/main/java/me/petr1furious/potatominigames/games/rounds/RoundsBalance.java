package me.petr1furious.potatominigames.games.rounds;

import java.util.Deque;

/**
 * Engine-level balance guardrails and pure combat math audited to prevent snowball one-shots,
 * immortality loops, and exploit chains.
 */
final class RoundsBalance {
    static final double MAX_DAMAGE_MULTIPLIER = 2.50;
    static final double MIN_DAMAGE_MULTIPLIER = 0.4;
    static final double MAX_FLAT_BONUS = 9.0;

    static final long BURST_WINDOW_MS = 500L;
    static final double MAX_BURST_DAMAGE = 18.0;

    static final double BASE_MAX_HP = 20.0;
    static final double MIN_MAX_HP = 10.0;
    static final double MAX_MAX_HP = 44.0;
    static final double GLASS_CANNON_CAP = 12.0;

    static final double MIN_SCALE = 0.65;
    static final double MAX_SCALE = 1.40;
    static final double MIN_SPEED_MOD = -0.25;
    static final double MAX_SPEED_MOD = 0.75;

    static final long SUSTAIN_WINDOW_MS = 5_000L;
    static final double MAX_SATIATED_PER_WINDOW = 3.5;
    static final double MAX_SUSTAIN_PER_WINDOW = 8.0;
    static final double ANTI_HEAL_MULT = 0.40;
    static final long ANTI_HEAL_DURATION_MS = 4_000L;

    static final double MAX_PASSIVE_DR = 0.50;
    static final double MAX_KB_MULT = 1.80;
    static final double MAX_CDR = 0.55;
    static final double MELEE_CRIT_SCALE = 1.35 / 1.50;

    static final long CONTROL_IMMUNITY_MS = 4_000L;
    static final long DARKNESS_IMMUNITY_MS = 6_000L;
    static final double AIRBORNE_MIN_HEIGHT = 0.60;
    static final float MIN_BOW_FORCE = 0.50f;
    static final double SHIELD_MAX_STAMINA = 14.0;
    static final long SHIELD_BREAK_MS = 4_000L;
    static final double BASE_KILL_HEAL = 2.0;
    static final double BOUNTY_KILL_HEAL = 4.0;
    static final int ANTI_CAMP_SECONDS = 22;
    static final int MAX_WEAPONS = 3;
    static final int MAX_ACTIVE_PERK_GADGETS = 2;
    static final int MAX_CURSED_CARDS = 1;
    static final int STARTING_WOOL = 12;
    static final int WOOL_DECAY_SECONDS = 12;
    static final float STARTING_SATURATION = 5.0f;
    static final int STARTING_STEAKS = 16;
    static final double AFFINITY_BIAS = 1.60;
    static final double MACE_SMASH_CAP = 6.0;
    static final long SHARED_DRAFT_TURN_SECONDS = 12L;
    static final int STARTER_CHOICE_COUNT = 3;

    private RoundsBalance() {}

    record TimedAmount(long atMs, double amount) {}

    /**
     * Clamps combined multiplier and perk flat bonus before applying to a hit, keeping separate
     * unmultiplied weapon bonuses (such as Mace smash or Rail distance bonus) outside the perk cap.
     */
    static double computeHitDamage(
            double baseDamage, double rawMultiplier, double weaponBonus, double rawFlatBonus) {
        double mult = Math.clamp(rawMultiplier, MIN_DAMAGE_MULTIPLIER, MAX_DAMAGE_MULTIPLIER);
        double flat = Math.clamp(rawFlatBonus, -baseDamage, MAX_FLAT_BONUS);
        return Math.max(0.0, baseDamage * mult + Math.max(0.0, weaponBonus) + flat);
    }

    /** Clamps combined multiplier and flat bonus before applying to a hit. */
    static double computeHitDamage(double baseDamage, double rawMultiplier, double rawFlatBonus) {
        return computeHitDamage(baseDamage, rawMultiplier, 0.0, rawFlatBonus);
    }

    /** Caps damage dealt by one attacker to one victim within the 500ms burst window. */
    static double applyBurstBudget(Deque<TimedAmount> window, long nowMs, double incoming) {
        if (incoming <= 0.0) return 0.0;
        prune(window, nowMs, BURST_WINDOW_MS);
        double spent = sum(window);
        double allowed = Math.max(0.0, MAX_BURST_DAMAGE - spent);
        double granted = Math.min(incoming, allowed);
        if (granted > 0.0) window.addLast(new TimedAmount(nowMs, granted));
        return granted;
    }

    /** Caps combined healing and card-granted absorption within the 5s rolling sustain window. */
    static double applySustainBudget(Deque<TimedAmount> window, long nowMs, double requested) {
        if (requested <= 0.0) return 0.0;
        prune(window, nowMs, SUSTAIN_WINDOW_MS);
        double spent = sum(window);
        double allowed = Math.max(0.0, MAX_SUSTAIN_PER_WINDOW - spent);
        double granted = Math.min(requested, allowed);
        if (granted > 0.0) window.addLast(new TimedAmount(nowMs, granted));
        return granted;
    }

    /**
     * Caps natural hunger regeneration (SATIATED) by both its 3.5 HP/5s sub-limit and the shared
     * 8.0 HP/5s sustain window, recording any granted healing into both windows.
     */
    static double applySatiatedBudget(
            Deque<TimedAmount> satiatedWindow,
            Deque<TimedAmount> totalWindow,
            long nowMs,
            double requested) {
        if (requested <= 0.0) return 0.0;
        prune(satiatedWindow, nowMs, SUSTAIN_WINDOW_MS);
        prune(totalWindow, nowMs, SUSTAIN_WINDOW_MS);
        double satiatedRemaining = Math.max(0.0, MAX_SATIATED_PER_WINDOW - sum(satiatedWindow));
        double totalRemaining = Math.max(0.0, MAX_SUSTAIN_PER_WINDOW - sum(totalWindow));
        double granted = Math.min(requested, Math.min(satiatedRemaining, totalRemaining));
        if (granted > 0.0) {
            TimedAmount entry = new TimedAmount(nowMs, granted);
            satiatedWindow.addLast(entry);
            totalWindow.addLast(entry);
        }
        return granted;
    }

    static double remainingSustainBudget(Deque<TimedAmount> window, long nowMs) {
        if (window == null) return MAX_SUSTAIN_PER_WINDOW;
        prune(window, nowMs, SUSTAIN_WINDOW_MS);
        return Math.max(0.0, MAX_SUSTAIN_PER_WINDOW - sum(window));
    }

    static double computeEffectiveMaxHp(double bonusHp, boolean glassCannon, boolean bloodPact) {
        double raw = Math.clamp(BASE_MAX_HP + bonusHp, MIN_MAX_HP, MAX_MAX_HP);
        if (bloodPact) {
            raw = Math.max(MIN_MAX_HP, raw * 0.75);
        }
        return glassCannon ? Math.min(raw, GLASS_CANNON_CAP) : raw;
    }

    static double computeEffectiveMaxHp(double bonusHp, boolean glassCannon) {
        return computeEffectiveMaxHp(bonusHp, glassCannon, false);
    }

    static double clampScale(double scale) {
        return Math.clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    static double clampSpeedMod(double mod) {
        return Math.clamp(mod, MIN_SPEED_MOD, MAX_SPEED_MOD);
    }

    static double clampPassiveDr(double dr) {
        return Math.clamp(dr, 0.0, MAX_PASSIVE_DR);
    }

    static double clampKnockback(double mult) {
        return Math.clamp(mult, 0.25, MAX_KB_MULT);
    }

    /** Applies CDR up to MAX_CDR, excluding protected high-impact cooldowns. */
    static long applyCooldown(long baseMs, double rawCdr, boolean protectedCooldown) {
        if (protectedCooldown || rawCdr <= 0.0) return baseMs;
        double cdr = Math.clamp(rawCdr, 0.0, MAX_CDR);
        return Math.max(250L, Math.round(baseMs * (1.0 - cdr)));
    }

    /** Audited Mace smash bonus: +1.5 dmg/block fallen, capped at +6.0 HP. */
    static double maceSmashBonus(double fallDistance) {
        if (fallDistance < 1.5) return 0.0;
        return Math.min(MACE_SMASH_CAP, (fallDistance - 1.0) * 1.5);
    }

    /** Audited Meteor Slam damage: 5.0 to 8.5 based on fall height (>=2.5 blocks). */
    static double meteorDamage(double fallDistance) {
        if (fallDistance < 2.5) return 0.0;
        return Math.clamp(5.0 + (fallDistance - 2.5) * 0.8, 5.0, 8.5);
    }

    /** Remaining damage after standard ROUNDS armor (13 armor, 0 toughness). */
    static double armorAfter13(double raw) {
        if (raw <= 0.0) return 0.0;
        double effectiveArmor = Math.min(20.0, Math.max(13.0 / 5.0, 13.0 - raw / 2.0));
        return raw * (1.0 - effectiveArmor / 25.0);
    }

    private static void prune(Deque<TimedAmount> window, long nowMs, long spanMs) {
        while (!window.isEmpty() && nowMs - window.peekFirst().atMs() > spanMs) {
            window.removeFirst();
        }
    }

    private static double sum(Deque<TimedAmount> window) {
        double total = 0.0;
        for (TimedAmount entry : window) total += entry.amount();
        return total;
    }
}
