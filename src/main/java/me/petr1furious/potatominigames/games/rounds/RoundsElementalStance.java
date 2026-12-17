package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Combat handler for all 12 Elemental cards (EL_*) and 14 Positional/Stance/Stealth/Miss cards
 * (POS_*) in ROUNDS.
 */
final class RoundsElementalStance {
    private static final double FROST_CURSE_RADIUS = 3.5;
    private static final double PERSONAL_SPACE_OUTER_RADIUS = 4.5;
    private static final double PERSONAL_SPACE_CLOSE_RADIUS = 2.5;
    private static final long PERSONAL_SPACE_CLOSE_MS = 2_000L;
    private static final double DECOY_TRIGGER_RADIUS = 1.8;
    private static final long PARRY_WINDOW_MS = 550L;
    private static final long PARRY_LOCKOUT_MS = 1_500L;
    static final double PARRY_DAMAGE_FACTOR = 0.25;
    private static final double PARRY_CONE_MIN_DOT = 0.5; // cos(60 deg) -> 120 deg frontal cone
    private static final double BACKSTAB_MAX_DOT = -0.26; // cos(105 deg) -> >105 deg behind
    private static final int FROST_TRAIL_MAX_PER_PATCH = 5;
    private static final int FROST_TRAIL_MAX_OWNED_BLOCKS = 15;

    private static final Particle.DustOptions STICKY_SPARK =
            new Particle.DustOptions(Color.RED, 0.9f);

    record Decoy(UUID owner, Location at, long untilMs) {}

    private record PendingHitProcs(
            UUID victimId,
            long atMs,
            double baseWeaponDmg,
            boolean sideShot,
            RoundsCard projWeapon,
            double shotDistance,
            boolean catalystEligible,
            boolean backstabEligible,
            boolean shadowStepEligible,
            boolean boardingMarkEligible,
            boolean longshotProc,
            boolean pointBlankProc) {}

    private final RoundsCombatContext ctx;
    private final List<Decoy> decoys = new ArrayList<>();
    private final Map<UUID, Long> closeEnemySinceMs = new HashMap<>();
    private final Map<UUID, PendingHitProcs> pendingHits = new HashMap<>();
    private final Map<UUID, Long> lastPyroAuraMs = new HashMap<>();
    private final Map<UUID, Integer> hybridStreak = new HashMap<>();
    private long lastDecoyTickMs = -1L;

    RoundsElementalStance(RoundsCombatContext ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");
    }

    /** Periodic 2-tick (100ms) update for aura, stance, stealth, and decoy cards. */
    void tickPlayer(Player p, long nowMs) {
        if (p == null || !ctx.isFighting(p)) return;
        UUID id = p.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        if (state == null) return;
        double cdr = ctx.playerCdr(id);

        tickStaticCharge(p, id, state);
        tickPyroSkin(p, id, nowMs);
        tickFrostCurse(p, id, nowMs);
        tickSneakAndParry(p, id);
        tickAmbushSniper(p, id, state, nowMs);
        tickPersonalSpace(p, id, state, nowMs, cdr);

        if (nowMs != lastDecoyTickMs) {
            lastDecoyTickMs = nowMs;
            tickDecoys(nowMs);
        }
    }

    /** Sneak toggle hook for immediate 0ms-delay POS_SHIFT_PARRY window & lockout handling. */
    void onSneakToggle(Player p, boolean sneaking) {
        onToggleSneak(p, sneaking);
    }

    /** Sneak toggle hook for immediate 0ms-delay POS_SHIFT_PARRY window & lockout handling. */
    void onToggleSneak(Player p, boolean sneaking) {
        if (p == null || !ctx.isFighting(p)) return;
        UUID id = p.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        boolean hasParry = ctx.hasCard(id, RoundsCard.POS_SHIFT_PARRY);
        if (sneaking) {
            if (ctx.arena().heightAboveGround(p.getLocation()) <= 0.35
                    && nowMs >= state.parryLockoutUntilMs) {
                state.lastSneakPressMs = nowMs;
                if (hasParry && state.isReady(RoundsCard.POS_SHIFT_PARRY, nowMs)) {
                    spawnParticle(
                            p.getLocation().add(0, 1.15, 0),
                            Particle.END_ROD,
                            3,
                            0.2,
                            0.2,
                            0.2,
                            0.01);
                    p.getWorld()
                            .playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 0.45f, 1.5f);
                }
            } else {
                state.lastSneakPressMs = 0L;
            }
        } else {
            if (hasParry && state.lastSneakPressMs > 0L) {
                state.parryLockoutUntilMs =
                        Math.max(state.parryLockoutUntilMs, nowMs + PARRY_LOCKOUT_MS);
            }
            state.lastSneakPressMs = 0L;
        }
    }

    /** Returns {@code true} while {@code POS_SHIFT_PARRY} frontal parry window is active. */
    boolean isParryActive(Player player, long nowMs) {
        if (player == null || !ctx.isFighting(player)) return false;
        UUID id = player.getUniqueId();
        if (!ctx.hasCard(id, RoundsCard.POS_SHIFT_PARRY)) return false;
        RoundsFighterState state = ctx.state(id);
        if (state == null || !state.isReady(RoundsCard.POS_SHIFT_PARRY, nowMs)) return false;
        return state.lastSneakPressMs > 0L && nowMs - state.lastSneakPressMs <= PARRY_WINDOW_MS;
    }

    /** Returns the post-parry damage multiplier exposed for {@code RoundsSession}. */
    static double parryDamageFactor() {
        return PARRY_DAMAGE_FACTOR;
    }

    /**
     * Attempts to parry a detonating {@code PERK_STICKY_BOMB}; reflects 5.5 damage + Slowness III.
     */
    boolean tryParryStickyBomb(Player victim, Player attacker, long nowMs) {
        if (!isParryActive(victim, nowMs)) return false;
        UUID victimId = victim.getUniqueId();
        RoundsFighterState victimState = ctx.state(victimId);
        if (victimState == null) return false;

        victimState.setCooldown(
                RoundsCard.POS_SHIFT_PARRY, nowMs, 6_000L, ctx.playerCdr(victimId), true);
        victimState.lastSneakPressMs = 0L;

        Location vLoc = victim.getLocation();
        victim.getWorld().playSound(vLoc, Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.1f);
        victim.getWorld().playSound(vLoc, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.6f);
        spawnParticle(victim.getEyeLocation(), Particle.ELECTRIC_SPARK, 12, 0.3, 0.3, 0.3, 0.06);

        if (attacker != null && !attacker.equals(victim) && ctx.isFighting(attacker)) {
            ctx.dealAbilityDamage(victim, attacker, 5.5, "magic", false);
            if (ctx.isFighting(attacker)) {
                ctx.applyControl(
                        attacker,
                        new PotionEffect(PotionEffectType.SLOWNESS, 40, 2, true, true, true));
            }
        }

        ctx.sendProcToast(victim, I18n.tr("rounds.proc.sticky_parried").color(NamedTextColor.AQUA));
        ctx.onConditionalProc(victim, RoundsCard.POS_SHIFT_PARRY);
        return true;
    }

    /** Pre-damage defensive hook for POS_SHIFT_PARRY. */
    boolean onIncomingAttack(Player victim, Player attacker, EntityDamageByEntityEvent event) {
        if (victim == null || attacker == null || event == null) return false;
        if (!ctx.isFighting(victim) || !ctx.isFighting(attacker)) return false;

        UUID victimId = victim.getUniqueId();
        if (!ctx.hasCard(victimId, RoundsCard.POS_SHIFT_PARRY)) return false;

        RoundsFighterState victimState = ctx.state(victimId);
        if (victimState == null) return false;

        long nowMs = ctx.nowMs();
        if (!victimState.isReady(RoundsCard.POS_SHIFT_PARRY, nowMs)) return false;
        if (victimState.lastSneakPressMs <= 0L
                || nowMs - victimState.lastSneakPressMs > PARRY_WINDOW_MS) {
            return false;
        }
        if (!isWithinFrontalCone(victim, attacker)) return false;

        victimState.setCooldown(
                RoundsCard.POS_SHIFT_PARRY, nowMs, 6_000L, ctx.playerCdr(victimId), true);
        victimState.lastSneakPressMs = 0L;

        ctx.dealAbilityDamage(victim, attacker, 5.5, "magic", false);
        if (ctx.isFighting(attacker)) {
            ctx.applyControl(
                    attacker, new PotionEffect(PotionEffectType.SLOWNESS, 40, 2, true, true, true));
        }

        Location vLoc = victim.getLocation();
        victim.getWorld().playSound(vLoc, Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.1f);
        if (!attacker.getWorld().equals(vLoc.getWorld())
                || attacker.getLocation().distanceSquared(vLoc) > 36.0) {
            attacker.playSound(attacker.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.8f, 1.1f);
        }
        victim.getWorld().playSound(vLoc, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.6f);
        Location sparkLoc =
                victim.getEyeLocation()
                        .toVector()
                        .midpoint(attacker.getEyeLocation().toVector())
                        .toLocation(victim.getWorld());
        spawnParticle(sparkLoc, Particle.ELECTRIC_SPARK, 12, 0.25, 0.25, 0.25, 0.06);

        ctx.sendProcToast(victim, I18n.tr("rounds.proc.parry").color(NamedTextColor.AQUA));
        ctx.onConditionalProc(victim, RoundsCard.POS_SHIFT_PARRY);
        return true;
    }

    /** Environmental damage hook granting full fire immunity for {@code EL_PYRO_SKIN}. */
    boolean onEnvironmentalDamage(Player victim, EntityDamageEvent event) {
        if (victim == null || event == null || !ctx.isFighting(victim)) return false;
        if (!ctx.hasCard(victim.getUniqueId(), RoundsCard.EL_PYRO_SKIN)) return false;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.FIRE
                || cause == EntityDamageEvent.DamageCause.FIRE_TICK
                || cause == EntityDamageEvent.DamageCause.LAVA) {
            event.setCancelled(true);
            victim.setFireTicks(0);
            return true;
        }
        return false;
    }

    /**
     * Returns {@code true} if {@code victim} currently suffers from any hostile status checked by
     * {@code EL_CATALYST}.
     */
    boolean hasHostileStatus(Player victim, long nowMs) {
        return hasHostileStatus(ctx, victim, nowMs);
    }

    static boolean hasHostileStatus(RoundsCombatContext ctx, Player victim, long nowMs) {
        if (victim == null) return false;
        if (victim.hasPotionEffect(PotionEffectType.SLOWNESS)) return true;
        return hasNonSlowHostileStatus(ctx, victim, nowMs);
    }

    static boolean hasNonSlowHostileStatus(RoundsCombatContext ctx, Player victim, long nowMs) {
        if (victim == null) return false;
        if (victim.getFireTicks() > 0) return true;
        if (victim.hasPotionEffect(PotionEffectType.GLOWING)
                || victim.hasPotionEffect(PotionEffectType.DARKNESS)
                || victim.hasPotionEffect(PotionEffectType.POISON)
                || victim.hasPotionEffect(PotionEffectType.WITHER)) {
            return true;
        }
        RoundsFighterState victimState = ctx != null ? ctx.state(victim.getUniqueId()) : null;
        if (victimState != null && victimState.hasAntiHeal(nowMs)) {
            return true;
        }
        Location loc = victim.getLocation();
        return loc.getBlock().getType() == Material.COBWEB
                || loc.clone().add(0.0, 0.9, 0.0).getBlock().getType() == Material.COBWEB;
    }

    /** Grants burn immunity (0 ticks) for {@code EL_PYRO_SKIN}. */
    int adjustBurnTicks(Player victim, int rawTicks, long nowMs) {
        return adjustBurnTicks(ctx, victim, rawTicks, nowMs);
    }

    static int adjustBurnTicks(RoundsCombatContext ctx, Player victim, int rawTicks, long nowMs) {
        if (ctx == null || victim == null || rawTicks <= 0) return Math.max(0, rawTicks);
        if (ctx.hasCard(victim.getUniqueId(), RoundsCard.EL_PYRO_SKIN)) {
            victim.setFireTicks(0);
            return 0;
        }
        return rawTicks;
    }

    /** Direct-hit damage, knockback, and shield-break modifiers before burst clamping. */
    void onAttackModifiers(RoundsCombatContext.HitCalculation hit, boolean isCrit, float bowForce) {
        onAttackModifiers(
                hit,
                null,
                isCrit,
                bowForce,
                hit != null && hasHostileStatus(hit.victim, ctx.nowMs()),
                hit != null ? hit.distance : 0.0);
    }

    /** Direct-hit modifiers with pre-hit status snapshot and shot distance. */
    void onAttackModifiers(
            RoundsCombatContext.HitCalculation hit,
            boolean isCrit,
            float bowForce,
            boolean victimHadStatusBeforeHit,
            double shotDistance) {
        onAttackModifiers(hit, null, isCrit, bowForce, victimHadStatusBeforeHit, shotDistance);
    }

    /**
     * Pure pre-block damage modifiers (does NOT consume cooldowns or apply post-block statuses).
     */
    void onAttackModifiers(
            RoundsCombatContext.HitCalculation hit,
            Projectile projectile,
            boolean isCrit,
            float bowForce) {
        onAttackModifiers(
                hit,
                projectile,
                isCrit,
                bowForce,
                hit != null && hasHostileStatus(hit.victim, ctx.nowMs()),
                -1.0);
    }

    /**
     * Pure pre-block damage modifiers (does NOT consume cooldowns or apply post-block statuses).
     */
    void onAttackModifiers(
            RoundsCombatContext.HitCalculation hit,
            Projectile projectile,
            boolean isCrit,
            float bowForce,
            boolean victimHadStatusBeforeHit,
            double explicitShotDistance) {
        if (hit == null || hit.attacker == null || hit.victim == null) return;
        Player attacker = hit.attacker;
        Player victim = hit.victim;
        UUID attackerId = attacker.getUniqueId();
        RoundsFighterState state = ctx.state(attackerId);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        boolean sideShot = projectile != null && RoundsAirbornePhysics.isSideShot(projectile);
        if (sideShot || ctx.inProcDamage()) {
            pendingHits.remove(attackerId);
            return;
        }

        RoundsCard projWeapon =
                projectile != null ? RoundsAirbornePhysics.resolveWeapon(projectile) : null;
        Location origin =
                projectile != null ? RoundsAirbornePhysics.resolveOrigin(projectile) : null;
        double shotDistance;
        if (explicitShotDistance >= 0.0) {
            shotDistance = explicitShotDistance;
        } else {
            shotDistance =
                    (origin != null
                                    && origin.getWorld() != null
                                    && origin.getWorld().equals(victim.getWorld()))
                            ? origin.distance(victim.getLocation())
                            : hit.distance;
        }

        if (ctx.hasCard(attackerId, RoundsCard.EL_PYRO_SKIN)
                && (attacker.getFireTicks() > 0 || hasBurningEnemyWithin(attacker, 4.0))) {
            hit.multiplier += 0.20;
        }

        if (ctx.hasCard(attackerId, RoundsCard.EL_FROST_CURSE)
                && hit.distance <= FROST_CURSE_RADIUS) {
            hit.multiplier += 0.15;
        }

        if (ctx.hasCard(attackerId, RoundsCard.POS_CRAB_STANCE)
                && attacker.isSneaking()
                && !attacker.isBlocking()) {
            hit.multiplier -= 0.15;
        }

        if (ctx.hasCard(attackerId, RoundsCard.POS_AMBUSH_SNIPER)
                && nowMs <= state.ambushBuffUntilMs) {
            hit.multiplier += 0.35;
        }

        int backstabStacks = ctx.effectiveStacks(attackerId, RoundsCard.POS_BACKSTAB);
        boolean backstabEligible =
                backstabStacks > 0
                        && isBehindTarget(attacker, victim)
                        && state.isReady(RoundsCard.POS_BACKSTAB, nowMs);
        if (backstabEligible) {
            hit.flatBonus += (backstabStacks == 1 ? 6.0 : 8.0);
        }

        if (ctx.hasCard(attackerId, RoundsCard.POS_WHIFF_REWARD) && state.whiffStacks > 0) {
            int stacks = Math.min(2, state.whiffStacks);
            hit.multiplier += stacks * 0.15;
        }

        if (ctx.hasCard(attackerId, RoundsCard.POS_EDGE_LORD)) {
            double edge = ctx.arena().distanceToEdge(victim.getLocation());
            if (edge < 8.0) {
                hit.knockbackMultiplier *= 1.0 + 0.5 * (1.0 - edge / 8.0);
            }
        }

        boolean longshotProc = false;
        if (hit.projectile && ctx.hasCard(attackerId, RoundsCard.POS_LONGSHOT)) {
            double t = Math.clamp((shotDistance - 4.0) / 12.0, 0.0, 1.0);
            hit.multiplier += 0.55 * t;
            longshotProc = t > 0.25;
        }

        boolean pointBlankProc = false;
        int pointBlankStacks = ctx.effectiveStacks(attackerId, RoundsCard.POS_POINT_BLANK);
        if (pointBlankStacks > 0 && hit.distance <= 4.0) {
            hit.multiplier += (pointBlankStacks == 1 ? 0.40 : 0.55);
            hit.shieldBreak = true;
            pointBlankProc = true;
        }

        int highGroundStacks = ctx.effectiveStacks(attackerId, RoundsCard.POS_HIGH_GROUND);
        if (highGroundStacks > 0
                && attacker.getLocation().getY() - victim.getLocation().getY() >= 1.5
                && state.isReady(RoundsCard.POS_HIGH_GROUND, nowMs)) {
            hit.flatBonus += (highGroundStacks == 1 ? 1.5 : 2.5);
            hit.knockbackMultiplier *= 1.15;
        }

        boolean shadowStepEligible =
                ctx.hasCard(attackerId, RoundsCard.POS_SHADOW_STEP)
                        && isShadowStepPrimed(state, nowMs)
                        && state.isReady(RoundsCard.POS_SHADOW_STEP, nowMs);
        if (shadowStepEligible) {
            hit.flatBonus += 6.0;
        }

        boolean catalystEligible = false;
        if (ctx.hasCard(attackerId, RoundsCard.EL_CATALYST)
                && (victimHadStatusBeforeHit || isCrit)
                && state.isReady(RoundsCard.EL_CATALYST, nowMs)) {
            hit.flatBonus += 5.0;
            catalystEligible = true;
        }

        boolean boardingMarkEligible =
                hit.melee
                        && ctx.hasCard(attackerId, RoundsCard.PERK_BOARDING_MARK)
                        && victim.getUniqueId().equals(state.boardingMarkTarget)
                        && nowMs <= state.boardingMarkUntilMs
                        && state.isReady(RoundsCard.PERK_BOARDING_MARK, nowMs);
        if (boardingMarkEligible) {
            hit.flatBonus += 4.0;
        }

        if (ctx.hasCard(attackerId, RoundsCard.POS_TUNNEL_VISION)) {
            UUID victimId = victim.getUniqueId();
            if (state.tunnelTarget != null
                    && state.tunnelTarget.equals(victimId)
                    && nowMs - state.tunnelLastHitMs <= 3_500L) {
                int nextStacks = Math.min(3, state.tunnelStacks + 1);
                hit.multiplier += nextStacks * 0.15;
            }
        }

        pendingHits.put(
                attackerId,
                new PendingHitProcs(
                        victim.getUniqueId(),
                        nowMs,
                        hit.baseDamage,
                        false,
                        projWeapon,
                        shotDistance,
                        catalystEligible,
                        backstabEligible,
                        shadowStepEligible,
                        boardingMarkEligible,
                        longshotProc,
                        pointBlankProc));
    }

    /** Post-hit status application, proc cooldown consumption, and v3 perks. */
    void onPostHit(
            Player attacker,
            Player victim,
            boolean melee,
            boolean projectile,
            boolean isCrit,
            boolean isCryoOrb,
            boolean isFlameBow,
            float bowForce) {
        onPostHit(
                attacker,
                victim,
                melee,
                projectile,
                isCrit,
                isCryoOrb,
                isFlameBow,
                bowForce,
                true,
                0.0,
                null);
    }

    void onPostHit(
            Player attacker,
            Player victim,
            boolean melee,
            boolean projectile,
            boolean isCrit,
            boolean isCryoOrb,
            boolean isFlameBow,
            float bowForce,
            double baseWeaponDmg,
            Projectile proj) {
        onPostHit(
                attacker,
                victim,
                melee,
                projectile,
                isCrit,
                isCryoOrb,
                isFlameBow,
                bowForce,
                true,
                baseWeaponDmg,
                proj);
    }

    void onPostHit(
            Player attacker,
            Player victim,
            boolean melee,
            boolean projectile,
            boolean isCrit,
            boolean isCryoOrb,
            boolean isFlameBow,
            float bowForce,
            boolean fullMeleeSwing,
            double baseWeaponDmg,
            Projectile proj) {
        if (attacker == null || victim == null) return;
        if (!ctx.isFighting(attacker) || !ctx.isFighting(victim)) return;
        if (ctx.inProcDamage()) return;
        if (proj != null && RoundsAirbornePhysics.isSideShot(proj)) return;

        UUID attackerId = attacker.getUniqueId();
        UUID victimId = victim.getUniqueId();
        RoundsFighterState state = ctx.state(attackerId);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        double cdr = ctx.playerCdr(attackerId);

        PendingHitProcs rawPending = pendingHits.remove(attackerId);
        PendingHitProcs pending =
                (rawPending != null
                                && victimId.equals(rawPending.victimId())
                                && nowMs - rawPending.atMs() <= 250L)
                        ? rawPending
                        : null;
        if (pending != null && pending.sideShot()) return;

        RoundsCard projWeapon =
                proj != null
                        ? RoundsAirbornePhysics.resolveWeapon(proj)
                        : (pending != null ? pending.projWeapon() : null);

        // 1. Consume post-block procs from onAttackModifiers.
        if (pending != null
                && pending.catalystEligible()
                && ctx.hasCard(attackerId, RoundsCard.EL_CATALYST)
                && state.isReady(RoundsCard.EL_CATALYST, nowMs)) {
            state.setCooldown(RoundsCard.EL_CATALYST, nowMs, 2_500L, cdr, false);
            Location vLoc = victim.getLocation();
            World w = vLoc.getWorld();
            if (w != null) {
                for (Player other : ctx.aliveFighters()) {
                    if (other.equals(attacker)
                            || other.equals(victim)
                            || !other.getWorld().equals(w)) {
                        continue;
                    }
                    if (other.getLocation().distanceSquared(vLoc) <= 3.0 * 3.0) {
                        ctx.dealAbilityDamage(attacker, other, 2.5, "magic", false);
                    }
                }
            }
            spawnParticle(vLoc.clone().add(0, 1.0, 0), Particle.END_ROD, 16, 0.5, 0.4, 0.5, 0.08);
            victim.getWorld().playSound(vLoc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.5f);
            ctx.sendProcToast(
                    attacker, I18n.tr("rounds.proc.catalyst").color(NamedTextColor.LIGHT_PURPLE));
            ctx.onConditionalProc(attacker, RoundsCard.EL_CATALYST);
        }

        int backstabStacks = ctx.effectiveStacks(attackerId, RoundsCard.POS_BACKSTAB);
        boolean backstabEligible =
                pending != null
                        ? pending.backstabEligible()
                        : (backstabStacks > 0 && isBehindTarget(attacker, victim));
        if (backstabEligible
                && backstabStacks > 0
                && state.isReady(RoundsCard.POS_BACKSTAB, nowMs)) {
            state.setCooldown(RoundsCard.POS_BACKSTAB, nowMs, 2_000L, cdr, false);
            state.reduceNonProtectedCooldowns(3_500L);
            attacker.addPotionEffect(
                    new PotionEffect(PotionEffectType.SPEED, 40, 1, true, false, true));
            spawnParticle(
                    victim.getLocation().add(0, 1.0, 0), Particle.CRIT, 12, 0.3, 0.4, 0.3, 0.1);
            ctx.sendProcToast(attacker, I18n.tr("rounds.proc.backstab").color(NamedTextColor.RED));
            ctx.onConditionalProc(attacker, RoundsCard.POS_BACKSTAB);
        }

        boolean shadowEligible =
                pending != null
                        ? pending.shadowStepEligible()
                        : (ctx.hasCard(attackerId, RoundsCard.POS_SHADOW_STEP)
                                && isShadowStepPrimed(state, nowMs));
        if (shadowEligible
                && ctx.hasCard(attackerId, RoundsCard.POS_SHADOW_STEP)
                && state.isReady(RoundsCard.POS_SHADOW_STEP, nowMs)) {
            state.setCooldown(RoundsCard.POS_SHADOW_STEP, nowMs, 2_500L, cdr, false);
            ctx.applyDarkness(victim, 30);
            attacker.addPotionEffect(
                    new PotionEffect(PotionEffectType.SPEED, 40, 1, true, false, true));
            spawnParticle(
                    victim.getLocation().add(0, 1.0, 0), Particle.SMOKE, 10, 0.3, 0.4, 0.3, 0.05);
            ctx.sendProcToast(
                    attacker,
                    I18n.tr("rounds.proc.generic", RoundsCard.POS_SHADOW_STEP.title())
                            .color(NamedTextColor.DARK_PURPLE));
            ctx.onConditionalProc(attacker, RoundsCard.POS_SHADOW_STEP);
        }

        if (pending != null && pending.longshotProc()) {
            ctx.onConditionalProc(attacker, RoundsCard.POS_LONGSHOT);
        }
        if (pending != null && pending.pointBlankProc()) {
            ctx.onConditionalProc(attacker, RoundsCard.POS_POINT_BLANK);
        }

        // 2. Elemental status applications.
        boolean bowOrCrossbow =
                projWeapon == RoundsCard.W_FLAME_BOW
                        || projWeapon == RoundsCard.W_RAIL_CROSSBOW
                        || (projWeapon == null && isFlameBow)
                        || (projWeapon == null
                                && projectile
                                && !isCryoOrb
                                && !(proj instanceof Trident));
        if (ctx.isFighting(victim)
                && ctx.hasCard(attackerId, RoundsCard.EL_IGNITE_CRIT)
                && ((melee && fullMeleeSwing)
                        || (projectile && bowForce >= RoundsBalance.MIN_BOW_FORCE))) {
            boolean critTrigger = isCrit || (projectile && bowOrCrossbow && bowForce >= 0.90f);
            if ((critTrigger || ++state.igniteHitCounter >= 2)
                    && state.isReady(RoundsCard.EL_IGNITE_CRIT, nowMs)) {
                state.igniteHitCounter = 0;
                state.setCooldown(RoundsCard.EL_IGNITE_CRIT, nowMs, 2_000L, cdr, false);
                int burnTicks = adjustBurnTicks(victim, 70, nowMs);
                if (burnTicks > 0) {
                    victim.setFireTicks(Math.max(victim.getFireTicks(), burnTicks));
                }
                ctx.dealAbilityDamage(attacker, victim, 2.5, "fire", false);
                spawnParticle(
                        victim.getLocation().add(0, 1.0, 0),
                        Particle.FLAME,
                        12,
                        0.3,
                        0.4,
                        0.3,
                        0.05);
                ctx.onConditionalProc(attacker, RoundsCard.EL_IGNITE_CRIT);
            }
        }

        if (ctx.isFighting(victim)
                && ctx.hasCard(attackerId, RoundsCard.EL_VENOM_TIPS)
                && ((melee && fullMeleeSwing)
                        || (projectile && bowForce >= RoundsBalance.MIN_BOW_FORCE))
                && state.isReady(RoundsCard.EL_VENOM_TIPS, nowMs)) {
            state.setCooldown(RoundsCard.EL_VENOM_TIPS, nowMs, 3_000L, cdr, false);
            ctx.applyAntiHeal(victim);
            victim.addPotionEffect(
                    new PotionEffect(PotionEffectType.POISON, 50, 1, true, true, true));
            spawnParticle(
                    victim.getLocation().add(0, 1.0, 0), Particle.WITCH, 8, 0.25, 0.4, 0.25, 0.02);
            ctx.onConditionalProc(attacker, RoundsCard.EL_VENOM_TIPS);
        }

        // 3. Storm Caller (every 3rd real direct hit).
        if (ctx.isFighting(victim) && ctx.hasCard(attackerId, RoundsCard.EL_STORM_CALLER)) {
            state.stormHitCounter++;
            if (state.stormHitCounter >= 3 && state.isReady(RoundsCard.EL_STORM_CALLER, nowMs)) {
                state.stormHitCounter = 0;
                triggerStormStrike(attacker, victim, state, nowMs, cdr);
            }
        }

        // 4. PERK_AFTERIMAGE (full melee hit only).
        if (melee
                && fullMeleeSwing
                && ctx.isFighting(victim)
                && ctx.hasCard(attackerId, RoundsCard.PERK_AFTERIMAGE)
                && state.isReady(RoundsCard.PERK_AFTERIMAGE, nowMs)) {
            double weaponBase =
                    baseWeaponDmg > 0.0
                            ? baseWeaponDmg
                            : (pending != null && pending.baseWeaponDmg() > 0.0
                                    ? pending.baseWeaponDmg()
                                    : resolveMeleeBaseDamage(attacker));
            triggerAfterimage(attacker, victim, state, weaponBase, nowMs, cdr);
        }

        // 5. PERK_STICKY_BOMB (full melee hit or primary projectile).
        if (ctx.isFighting(victim)
                && ctx.hasCard(attackerId, RoundsCard.PERK_STICKY_BOMB)
                && ((melee && fullMeleeSwing)
                        || (projectile && bowForce >= RoundsBalance.MIN_BOW_FORCE))
                && state.isReady(RoundsCard.PERK_STICKY_BOMB, nowMs)) {
            attachStickyBomb(attacker, state, victim, nowMs, cdr);
        }

        // 6. PERK_BOARDING_MARK (mark on any projectile/ability hit; teleport behind on melee hit).
        if (ctx.isFighting(victim) && ctx.hasCard(attackerId, RoundsCard.PERK_BOARDING_MARK)) {
            boolean boardingReady =
                    pending != null
                            ? pending.boardingMarkEligible()
                            : (melee
                                    && victimId.equals(state.boardingMarkTarget)
                                    && nowMs <= state.boardingMarkUntilMs
                                    && state.isReady(RoundsCard.PERK_BOARDING_MARK, nowMs));
            if (projectile || !melee) {
                state.boardingMarkTarget = victimId;
                state.boardingMarkUntilMs = nowMs + 4_000L;
                spawnParticle(
                        victim.getLocation().add(0, 1.3, 0), Particle.CRIT, 8, 0.2, 0.2, 0.2, 0.02);
            } else if (melee && boardingReady) {
                state.boardingMarkTarget = null;
                state.boardingMarkUntilMs = 0L;
                state.setCooldown(RoundsCard.PERK_BOARDING_MARK, nowMs, 4_000L, cdr, false);
                tryBoardingTeleport(attacker, victim);
            }
        }

        // 7. PERK_HYBRID_PULL (alternating melee/ranged OR every 3rd hit on same target within 3s).
        if (ctx.isFighting(victim)
                && ctx.hasCard(attackerId, RoundsCard.PERK_HYBRID_PULL)
                && ((melee && fullMeleeSwing)
                        || isSupportedHybridProjectile(projectile, bowForce, projWeapon))) {
            boolean triggered = false;
            boolean sameRecentTarget =
                    victimId.equals(state.hybridLastTarget)
                            && nowMs - state.hybridLastAtMs <= 3_000L;
            int nextStreak = sameRecentTarget ? hybridStreak.getOrDefault(attackerId, 1) + 1 : 1;
            if (sameRecentTarget
                    && (state.hybridLastWasMelee != melee || nextStreak >= 3)
                    && state.isReady(RoundsCard.PERK_HYBRID_PULL, nowMs)) {
                double shotDist =
                        pending != null
                                ? pending.shotDistance()
                                : (attacker.getWorld().equals(victim.getWorld())
                                        ? attacker.getLocation().distance(victim.getLocation())
                                        : 0.0);
                boolean isHarpoonYank =
                        projectile
                                && shotDist >= 7.0
                                && (projWeapon == RoundsCard.W_HARPOON
                                        || (projWeapon == null
                                                && !isCryoOrb
                                                && !isFlameBow
                                                && ctx.hasCard(attackerId, RoundsCard.W_HARPOON)
                                                && !ctx.hasCard(attackerId, RoundsCard.W_FLAME_BOW)
                                                && !ctx.hasCard(
                                                        attackerId, RoundsCard.W_RAIL_CROSSBOW)));
                if (!isHarpoonYank) {
                    state.setCooldown(RoundsCard.PERK_HYBRID_PULL, nowMs, 2_500L, cdr, false);
                    ctx.dealAbilityDamage(attacker, victim, 3.0, "physical", false);
                    if (ctx.isFighting(victim)) {
                        Vector delta =
                                attacker.getLocation()
                                        .toVector()
                                        .subtract(victim.getLocation().toVector())
                                        .setY(0.0);
                        if (delta.lengthSquared() > 1e-6) {
                            Vector yank = delta.normalize().multiply(0.95).setY(0.28);
                            victim.setVelocity(yank);
                            ctx.tagKnockback(victim, attacker, 0.95);
                        }
                    }
                    victim.getWorld()
                            .playSound(
                                    victim.getLocation(),
                                    Sound.ENTITY_FISHING_BOBBER_RETRIEVE,
                                    0.9f,
                                    1.2f);
                    spawnParticle(
                            victim.getLocation().add(0, 1.0, 0),
                            Particle.CRIT,
                            10,
                            0.3,
                            0.4,
                            0.3,
                            0.05);
                    ctx.sendProcToast(
                            attacker,
                            I18n.tr("rounds.proc.hybrid_pull").color(NamedTextColor.AQUA));
                    ctx.onConditionalProc(attacker, RoundsCard.PERK_HYBRID_PULL);
                    state.hybridLastTarget = null;
                    state.hybridLastAtMs = 0L;
                    hybridStreak.remove(attackerId);
                    triggered = true;
                }
            }
            if (!triggered) {
                state.hybridLastTarget = victimId;
                state.hybridLastAtMs = nowMs;
                state.hybridLastWasMelee = melee;
                hybridStreak.put(attackerId, nextStreak);
            }
        }

        // 8. Flank Speed target-swap reward (legacy inactive).
        if (ctx.isFighting(victim) && ctx.hasCard(attackerId, RoundsCard.POS_FLANK_SPEED)) {
            if (state.flankLastTarget != null
                    && !state.flankLastTarget.equals(victimId)
                    && nowMs - state.flankLastHitMs <= 4_000L
                    && state.isReady(RoundsCard.POS_FLANK_SPEED, nowMs)) {
                state.setCooldown(RoundsCard.POS_FLANK_SPEED, nowMs, 4_000L, cdr, false);
                attacker.addPotionEffect(
                        new PotionEffect(PotionEffectType.SPEED, 60, 1, true, false, true));
                ctx.grantAbsorption(attacker, 2.0, 60);
                ctx.sendProcToast(
                        attacker,
                        I18n.tr("rounds.proc.generic", RoundsCard.POS_FLANK_SPEED.title())
                                .color(NamedTextColor.GREEN));
                ctx.onConditionalProc(attacker, RoundsCard.POS_FLANK_SPEED);
            }
            state.flankLastTarget = victimId;
            state.flankLastHitMs = nowMs;
        }
    }

    /**
     * Detaches an active {@code PERK_STICKY_BOMB} to {@code oldSpot} (used on Time Anchor rewind).
     */
    void detachStickyBombToLocation(Player victim, Location oldSpot) {
        detachStickyBombToLocation(ctx, victim, oldSpot);
    }

    static void detachStickyBombToLocation(
            RoundsCombatContext ctx, Player victim, Location oldSpot) {
        if (ctx == null || victim == null || oldSpot == null || oldSpot.getWorld() == null) {
            return;
        }
        RoundsFighterState victimState = ctx.state(victim.getUniqueId());
        if (victimState == null || victimState.stickyBombAttacker == null) return;

        UUID attackerId = victimState.stickyBombAttacker;
        long remainingMs = Math.max(50L, victimState.stickyBombDetonateAtMs - ctx.nowMs());
        if (victimState.stickyBombTask != null) {
            victimState.stickyBombTask.cancel();
            victimState.stickyBombTask = null;
        }
        victimState.stickyBombAttacker = null;
        victimState.stickyBombDetonateAtMs = 0L;

        if (ctx.plugin() == null) return;
        Location bombSpot = oldSpot.clone();
        long totalTicks = Math.max(1L, Math.round(remainingMs / 50.0));
        final long[] elapsed = {0L};
        final BukkitTask[] handle = new BukkitTask[1];
        handle[0] =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                ctx.plugin(),
                                () -> {
                                    elapsed[0] += 6L;
                                    World w = bombSpot.getWorld();
                                    if (w == null) {
                                        if (handle[0] != null) handle[0].cancel();
                                        return;
                                    }
                                    if (elapsed[0] < totalTicks) {
                                        w.spawnParticle(
                                                Particle.DUST,
                                                bombSpot.clone().add(0.0, 0.6, 0.0),
                                                6,
                                                0.2,
                                                0.2,
                                                0.2,
                                                0.0,
                                                STICKY_SPARK);
                                        w.playSound(
                                                bombSpot, Sound.BLOCK_NOTE_BLOCK_HAT, 0.7f, 1.5f);
                                        return;
                                    }
                                    if (handle[0] != null) handle[0].cancel();
                                    detonateStickyBomb(ctx, ctx.player(attackerId), bombSpot);
                                },
                                0L,
                                6L);
        ctx.trackTask(handle[0]);
    }

    /** Callback fired on elemental reactions for EL_STORM_CALLER and EL_PLAGUE_SPREAD. */
    void onElementalReactionTrigger(Player attacker, Player victim, String statusTag) {
        if (attacker == null || victim == null || !ctx.isFighting(attacker)) return;
        UUID attackerId = attacker.getUniqueId();
        RoundsFighterState state = ctx.state(attackerId);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        double cdr = ctx.playerCdr(attackerId);

        if (ctx.hasCard(attackerId, RoundsCard.EL_STORM_CALLER)
                && state.isReady(RoundsCard.EL_STORM_CALLER, nowMs)) {
            triggerStormStrike(attacker, victim, state, nowMs, cdr);
        }

        if (ctx.hasCard(attackerId, RoundsCard.EL_PLAGUE_SPREAD)
                && state.isReady(RoundsCard.EL_PLAGUE_SPREAD, nowMs)) {
            boolean spreadSlow =
                    victim.hasPotionEffect(PotionEffectType.SLOWNESS)
                            || "thermal".equals(statusTag);
            boolean spreadPoison =
                    victim.hasPotionEffect(PotionEffectType.POISON)
                            || victim.hasPotionEffect(PotionEffectType.WITHER)
                            || "toxic".equals(statusTag);
            boolean spreadFire =
                    victim.getFireTicks() > 0
                            || "thermal".equals(statusTag)
                            || "toxic".equals(statusTag);
            triggerPlagueSpread(
                    attacker,
                    state,
                    victim,
                    victim.getLocation(),
                    spreadSlow,
                    spreadPoison,
                    spreadFire,
                    false,
                    nowMs,
                    cdr);
        }
    }

    /** Projectile miss hook for EL_FROST_TRAIL and POS_WHIFF_REWARD. */
    void onProjectileMiss(
            Player shooter,
            Location hitLoc,
            Projectile proj,
            boolean isSideShot,
            boolean isCryoOrb,
            float bowForce) {
        if (shooter == null || hitLoc == null || !ctx.isFighting(shooter)) return;
        if (isSideShot || isCryoOrb || bowForce < RoundsBalance.MIN_BOW_FORCE) return;

        UUID shooterId = shooter.getUniqueId();
        RoundsFighterState state = ctx.state(shooterId);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        double cdr = ctx.playerCdr(shooterId);

        if (ctx.hasCard(shooterId, RoundsCard.EL_FROST_TRAIL)) {
            applyFrostTrail(shooterId, hitLoc, nowMs);
        }

        if (ctx.hasCard(shooterId, RoundsCard.POS_WHIFF_REWARD)
                && hitLoc.getWorld() != null
                && hitLoc.getWorld().equals(shooter.getWorld())
                && hitLoc.distanceSquared(shooter.getLocation()) >= 6.0 * 6.0
                && state.isReady(RoundsCard.POS_WHIFF_REWARD, nowMs)) {
            state.setCooldown(RoundsCard.POS_WHIFF_REWARD, nowMs, 2_500L, cdr, false);
            spawnParticle(hitLoc, Particle.ELECTRIC_SPARK, 18, 0.9, 0.5, 0.9, 0.08);
            spawnParticle(hitLoc, Particle.END_ROD, 10, 0.6, 0.4, 0.6, 0.04);
            hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.7f, 1.6f);
            for (Player enemy : ctx.aliveFighters()) {
                if (enemy.equals(shooter)) continue;
                if (!enemy.getWorld().equals(hitLoc.getWorld())) continue;
                if (enemy.getLocation().distanceSquared(hitLoc) <= 2.5 * 2.5) {
                    ctx.dealAbilityDamage(shooter, enemy, 2.5, "magic", false);
                }
            }
            state.whiffStacks = Math.min(2, state.whiffStacks + 1);
            ctx.sendProcToast(
                    shooter,
                    I18n.tr("rounds.proc.generic", RoundsCard.POS_WHIFF_REWARD.title())
                            .color(NamedTextColor.YELLOW));
            ctx.onConditionalProc(shooter, RoundsCard.POS_WHIFF_REWARD);
        }
    }

    /** Mobility or heavy hit hook spawning a POS_CLONE_DODGE decoy. */
    void onMobilityOrBigHit(Player player) {
        if (player == null || !ctx.isFighting(player)) return;
        UUID id = player.getUniqueId();
        if (!ctx.hasCard(id, RoundsCard.POS_CLONE_DODGE)) return;
        RoundsFighterState state = ctx.state(id);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        if (!state.isReady(RoundsCard.POS_CLONE_DODGE, nowMs)) return;

        state.setCooldown(RoundsCard.POS_CLONE_DODGE, nowMs, 7_000L, ctx.playerCdr(id), false);
        Location at = player.getLocation().clone();
        decoys.add(new Decoy(id, at, nowMs + 5_000L));
        spawnParticle(at.clone().add(0, 1.0, 0), Particle.PORTAL, 16, 0.35, 0.5, 0.35, 0.4);
        player.getWorld().playSound(at, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8f, 1.2f);
        ctx.onConditionalProc(player, RoundsCard.POS_CLONE_DODGE);
    }

    /** Death-nearby hook triggering EL_PLAGUE_SPREAD for owners within 7 blocks. */
    void onDeathNearby(
            Player dead,
            Location deathLoc,
            boolean wasBurning,
            boolean wasPoisoned,
            boolean wasSlowed,
            Player killer) {
        if (dead == null || deathLoc == null) return;
        World w = deathLoc.getWorld();
        if (w == null) return;

        long nowMs = ctx.nowMs();
        for (Player owner : ctx.aliveFighters()) {
            if (owner.equals(dead)) continue;
            UUID ownerId = owner.getUniqueId();
            if (!ctx.hasCard(ownerId, RoundsCard.EL_PLAGUE_SPREAD)) continue;
            RoundsFighterState ownerState = ctx.state(ownerId);
            if (ownerState == null || !ownerState.isReady(RoundsCard.EL_PLAGUE_SPREAD, nowMs)) {
                continue;
            }
            if (!owner.getWorld().equals(w)) continue;
            if (owner.getLocation().distanceSquared(deathLoc) > 49.0) continue;

            triggerPlagueSpread(
                    owner,
                    ownerState,
                    dead,
                    deathLoc,
                    wasSlowed,
                    wasPoisoned,
                    wasBurning,
                    true,
                    nowMs,
                    ctx.playerCdr(ownerId));
        }
    }

    void clearRound() {
        decoys.clear();
        closeEnemySinceMs.clear();
        pendingHits.clear();
        lastPyroAuraMs.clear();
        hybridStreak.clear();
        lastDecoyTickMs = -1L;
    }

    // ── Tick Helpers ──────────────────────────────────────────────────────────

    private void tickStaticCharge(Player p, UUID id, RoundsFighterState state) {
        if (!ctx.hasCard(id, RoundsCard.EL_STATIC_CHARGE)) return;
        if (state.staticCharged) {
            spawnParticle(
                    p.getLocation().add(0, 1.0, 0),
                    Particle.ELECTRIC_SPARK,
                    3,
                    0.3,
                    0.4,
                    0.3,
                    0.02);
        } else if (p.isSprinting()) {
            state.sprintTicks += 2;
            if (state.sprintTicks >= 40) {
                state.staticCharged = true;
                state.sprintTicks = 0;
                spawnParticle(
                        p.getLocation().add(0, 1.0, 0),
                        Particle.ELECTRIC_SPARK,
                        12,
                        0.4,
                        0.5,
                        0.4,
                        0.05);
                p.getWorld()
                        .playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.8f);
                ctx.sendProcToast(
                        p, I18n.tr("rounds.proc.static_ready").color(NamedTextColor.YELLOW));
            }
        } else {
            state.sprintTicks = 0;
        }
    }

    private void tickPyroSkin(Player p, UUID id, long nowMs) {
        if (!ctx.hasCard(id, RoundsCard.EL_PYRO_SKIN)) return;

        Location center = p.getLocation();
        World w = center.getWorld();
        if (w != null && nowMs - lastPyroAuraMs.getOrDefault(id, 0L) >= 1_000L) {
            lastPyroAuraMs.put(id, nowMs);
            for (Player enemy : ctx.aliveFighters()) {
                if (enemy.equals(p) || !enemy.getWorld().equals(w)) continue;
                if (enemy.getLocation().distanceSquared(center) <= 3.0 * 3.0) {
                    int burnTicks = adjustBurnTicks(enemy, 40, nowMs);
                    if (burnTicks > 0) {
                        enemy.setFireTicks(Math.max(enemy.getFireTicks(), burnTicks));
                    }
                }
            }
            spawnParticle(center.clone().add(0, 0.4, 0), Particle.FLAME, 6, 1.2, 0.2, 1.2, 0.02);
        }

        if (p.getFireTicks() > 0 || hasBurningEnemyWithin(p, 4.0)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 25, 1, true, false, true));
            spawnParticle(
                    p.getLocation().add(0, 0.9, 0), Particle.FLAME, 3, 0.35, 0.45, 0.35, 0.02);
        }
    }

    private boolean hasBurningEnemyWithin(Player p, double radius) {
        Location center = p.getLocation();
        World w = center.getWorld();
        if (w == null) return false;
        double maxDistSq = radius * radius;
        for (Player enemy : ctx.aliveFighters()) {
            if (enemy.equals(p) || !enemy.getWorld().equals(w)) continue;
            if (enemy.getFireTicks() > 0
                    && enemy.getLocation().distanceSquared(center) <= maxDistSq) {
                return true;
            }
        }
        return false;
    }

    private static boolean isShadowStepPrimed(RoundsFighterState state, long nowMs) {
        return nowMs <= state.invisibleUntilMs
                || nowMs <= state.dashBuffUntilMs
                || nowMs <= state.voidPearlBuffUntilMs
                || nowMs <= state.glideDashBuffUntilMs
                || nowMs <= state.wallJumpBuffUntilMs
                || nowMs <= state.enderTeleBuffUntilMs;
    }

    private void tickFrostCurse(Player p, UUID id, long nowMs) {
        if (!ctx.hasCard(id, RoundsCard.EL_FROST_CURSE)) return;
        Location center = p.getLocation();
        World w = center.getWorld();
        if (w == null) return;

        double baseAngle = (nowMs / 120.0) % (Math.PI * 2.0);
        for (int i = 0; i < 6; i++) {
            double angle = baseAngle + (Math.PI * 2.0 * i) / 6.0;
            double x = center.getX() + Math.cos(angle) * FROST_CURSE_RADIUS;
            double z = center.getZ() + Math.sin(angle) * FROST_CURSE_RADIUS;
            w.spawnParticle(Particle.SNOWFLAKE, x, center.getY() + 0.25, z, 1, 0, 0, 0, 0.0);
        }

        double maxDistSq = FROST_CURSE_RADIUS * FROST_CURSE_RADIUS;
        for (Player enemy : ctx.aliveFighters()) {
            if (enemy.equals(p) || !enemy.getWorld().equals(w)) continue;
            if (enemy.getLocation().distanceSquared(center) <= maxDistSq) {
                PotionEffect current = enemy.getPotionEffect(PotionEffectType.SLOWNESS);
                if (current == null
                        || (current.getAmplifier() == 0 && current.getDuration() <= 15)) {
                    enemy.addPotionEffect(
                            new PotionEffect(PotionEffectType.SLOWNESS, 25, 0, true, false, true));
                }
            }
        }
    }

    private void tickSneakAndParry(Player p, UUID id) {
        if (ctx.hasCard(id, RoundsCard.POS_CRAB_STANCE) && p.isSneaking() && !p.isBlocking()) {
            p.addPotionEffect(
                    new PotionEffect(PotionEffectType.RESISTANCE, 25, 0, true, false, true));
        }
    }

    private void tickAmbushSniper(Player p, UUID id, RoundsFighterState state, long nowMs) {
        if (!ctx.hasCard(id, RoundsCard.POS_AMBUSH_SNIPER)) return;
        Location loc = p.getLocation();
        if (state.lastMoveLoc == null || !loc.getWorld().equals(state.lastMoveLoc.getWorld())) {
            state.lastMoveLoc = loc.clone();
            state.stillSinceMs = nowMs;
            return;
        }
        double dx = loc.getX() - state.lastMoveLoc.getX();
        double dz = loc.getZ() - state.lastMoveLoc.getZ();
        if (dx * dx + dz * dz < 0.08 * 0.08) {
            if (state.stillSinceMs == 0L) {
                state.stillSinceMs = nowMs;
            }
            if (nowMs - state.stillSinceMs >= 1_500L) {
                boolean newlyReady = state.ambushBuffUntilMs < nowMs;
                state.ambushBuffUntilMs = nowMs + 2_500L;
                if (newlyReady) {
                    ctx.sendProcToast(
                            p, I18n.tr("rounds.proc.ambush_ready").color(NamedTextColor.GREEN));
                }
                spawnParticle(
                        loc.clone().add(0, 1.0, 0), Particle.END_ROD, 2, 0.25, 0.35, 0.25, 0.01);
            }
        } else {
            state.lastMoveLoc = loc.clone();
            state.stillSinceMs = nowMs;
        }
    }

    private void tickPersonalSpace(
            Player p, UUID id, RoundsFighterState state, long nowMs, double cdr) {
        if (!ctx.hasCard(id, RoundsCard.POS_PERSONAL_SPACE)) {
            closeEnemySinceMs.remove(id);
            return;
        }

        Location pLoc = p.getLocation();
        World w = pLoc.getWorld();
        if (w == null) return;

        List<Player> inOuter = new ArrayList<>();
        boolean anyClose = false;
        double outerSq = PERSONAL_SPACE_OUTER_RADIUS * PERSONAL_SPACE_OUTER_RADIUS;
        double closeSq = PERSONAL_SPACE_CLOSE_RADIUS * PERSONAL_SPACE_CLOSE_RADIUS;

        for (Player enemy : ctx.aliveFighters()) {
            if (enemy.equals(p) || !enemy.getWorld().equals(w)) continue;
            double distSq = enemy.getLocation().distanceSquared(pLoc);
            if (distSq <= outerSq) {
                inOuter.add(enemy);
                if (distSq <= closeSq) {
                    anyClose = true;
                }
            }
        }

        if (anyClose) {
            closeEnemySinceMs.putIfAbsent(id, nowMs);
        } else {
            closeEnemySinceMs.remove(id);
        }

        if (!state.isReady(RoundsCard.POS_PERSONAL_SPACE, nowMs)) return;

        long closeDuration = anyClose ? nowMs - closeEnemySinceMs.getOrDefault(id, nowMs) : 0L;
        if (inOuter.size() >= 2 || (anyClose && closeDuration >= PERSONAL_SPACE_CLOSE_MS)) {
            state.setCooldown(RoundsCard.POS_PERSONAL_SPACE, nowMs, 3_500L, cdr, false);
            closeEnemySinceMs.remove(id);

            for (Player enemy : inOuter) {
                Vector push = enemy.getLocation().toVector().subtract(pLoc.toVector()).setY(0.0);
                if (push.lengthSquared() < 1e-6) {
                    push = new Vector(1.0, 0.0, 0.0);
                } else {
                    push.normalize();
                }
                push.multiply(1.05).setY(0.32);
                ctx.dealAbilityDamage(p, enemy, 5.0, "magic", false);
                if (ctx.isFighting(enemy)) {
                    enemy.setVelocity(push);
                    ctx.tagKnockback(enemy, p, 1.05);
                }
            }

            spawnParticle(pLoc.clone().add(0, 1.0, 0), Particle.CLOUD, 18, 1.2, 0.3, 1.2, 0.08);
            w.playSound(pLoc, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.4f);
            ctx.sendProcToast(
                    p,
                    I18n.tr("rounds.proc.generic", RoundsCard.POS_PERSONAL_SPACE.title())
                            .color(NamedTextColor.AQUA));
            ctx.onConditionalProc(p, RoundsCard.POS_PERSONAL_SPACE);
        }
    }

    private void tickDecoys(long nowMs) {
        double triggerDistSq = DECOY_TRIGGER_RADIUS * DECOY_TRIGGER_RADIUS;
        Iterator<Decoy> it = decoys.iterator();
        while (it.hasNext()) {
            Decoy decoy = it.next();
            if (nowMs >= decoy.untilMs()) {
                it.remove();
                continue;
            }
            Player owner = ctx.player(decoy.owner());
            if (owner == null || !ctx.isFighting(owner)) {
                it.remove();
                continue;
            }
            Location at = decoy.at();
            World w = at.getWorld();
            if (w == null) {
                it.remove();
                continue;
            }

            spawnParticle(at.clone().add(0, 1.0, 0), Particle.SMOKE, 4, 0.25, 0.5, 0.25, 0.01);
            spawnParticle(at.clone().add(0, 1.0, 0), Particle.PORTAL, 6, 0.3, 0.5, 0.3, 0.2);

            for (Player enemy : ctx.aliveFighters()) {
                if (enemy.getUniqueId().equals(decoy.owner()) || !enemy.getWorld().equals(w)) {
                    continue;
                }
                if (enemy.getLocation().distanceSquared(at) <= triggerDistSq) {
                    it.remove();
                    ctx.dealAbilityDamage(owner, enemy, 3.0, "magic", false);
                    if (ctx.isFighting(enemy)) {
                        ctx.applyDarkness(enemy, 14);
                    }
                    spawnParticle(
                            at.clone().add(0, 1.0, 0), Particle.CLOUD, 12, 0.4, 0.4, 0.4, 0.06);
                    w.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.4f);
                    ctx.sendProcToast(
                            owner,
                            I18n.tr("rounds.proc.generic", RoundsCard.POS_CLONE_DODGE.title())
                                    .color(NamedTextColor.LIGHT_PURPLE));
                    ctx.onConditionalProc(owner, RoundsCard.POS_CLONE_DODGE);
                    break;
                }
            }
        }
    }

    // ── Combat & Reaction Helpers ─────────────────────────────────────────────

    private void triggerStormStrike(
            Player attacker, Player victim, RoundsFighterState state, long nowMs, double cdr) {
        if (attacker == null || victim == null || state == null) return;
        state.setCooldown(RoundsCard.EL_STORM_CALLER, nowMs, 3_000L, cdr, false);
        Location strikeLoc = victim.getLocation().clone();
        World w = strikeLoc.getWorld();
        if (w == null) return;

        w.strikeLightningEffect(strikeLoc);
        w.playSound(strikeLoc, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.7f, 1.3f);
        ctx.dealAbilityDamage(attacker, victim, 5.5, "lightning", false);

        List<Player> chainTargets = new ArrayList<>();
        for (Player other : ctx.aliveFighters()) {
            if (other.equals(attacker) || other.equals(victim)) continue;
            if (!other.getWorld().equals(w)) continue;
            if (other.getLocation().distanceSquared(strikeLoc) <= 36.0) {
                chainTargets.add(other);
            }
        }
        chainTargets.sort(
                Comparator.comparingDouble(p -> p.getLocation().distanceSquared(strikeLoc)));
        int chained = 0;
        for (Player chainTarget : chainTargets) {
            if (chained >= 2) break;
            spawnArcParticles(
                    victim.getEyeLocation(), chainTarget.getEyeLocation(), Particle.ELECTRIC_SPARK);
            ctx.dealAbilityDamage(attacker, chainTarget, 4.0, "lightning", false);
            chained++;
        }

        ctx.sendProcToast(attacker, I18n.tr("rounds.proc.storm").color(NamedTextColor.YELLOW));
        ctx.onConditionalProc(attacker, RoundsCard.EL_STORM_CALLER);
    }

    private void triggerAfterimage(
            Player attacker,
            Player victim,
            RoundsFighterState state,
            double baseWeaponDmg,
            long nowMs,
            double cdr) {
        state.setCooldown(RoundsCard.PERK_AFTERIMAGE, nowMs, 2_500L, cdr, false);
        Location slashPos = victim.getLocation().clone();
        double phantomDmg = baseWeaponDmg * 0.80;
        spawnParticle(
                slashPos.clone().add(0.0, 1.0, 0.0), Particle.END_ROD, 6, 0.3, 0.3, 0.3, 0.02);
        if (ctx.plugin() == null) return;

        BukkitTask task =
                Bukkit.getScheduler()
                        .runTaskLater(
                                ctx.plugin(),
                                () -> {
                                    if (!ctx.isFighting(attacker)) return;
                                    World w = slashPos.getWorld();
                                    if (w == null) return;
                                    w.spawnParticle(
                                            Particle.SWEEP_ATTACK,
                                            slashPos.clone().add(0.0, 1.0, 0.0),
                                            2,
                                            0.2,
                                            0.2,
                                            0.2,
                                            0.0);
                                    w.playSound(
                                            slashPos, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);

                                    Player target =
                                            findAfterimageTarget(attacker, victim, slashPos, w);
                                    if (target != null) {
                                        ctx.dealAbilityDamage(
                                                attacker, target, phantomDmg, "melee", false);
                                    }
                                    ctx.onConditionalProc(attacker, RoundsCard.PERK_AFTERIMAGE);
                                },
                                10L);
        ctx.trackTask(task);
    }

    private Player findAfterimageTarget(
            Player attacker, Player victim, Location slashPos, World w) {
        Location slashEye = slashPos.clone().add(0.0, 1.0, 0.0);
        if (victim != null
                && !victim.equals(attacker)
                && ctx.isFighting(victim)
                && victim.getWorld().equals(w)
                && victim.getLocation().distanceSquared(slashPos) <= 9.0
                && hasLineOfSightBetween(w, slashEye, victim.getEyeLocation())) {
            return victim;
        }
        Player best = null;
        double bestDistSq = 9.0;
        for (Player enemy : ctx.aliveFighters()) {
            if (enemy.equals(attacker) || !enemy.getWorld().equals(w)) continue;
            double distSq = enemy.getLocation().distanceSquared(slashPos);
            if (distSq <= bestDistSq
                    && hasLineOfSightBetween(w, slashEye, enemy.getEyeLocation())) {
                bestDistSq = distSq;
                best = enemy;
            }
        }
        return best;
    }

    private void attachStickyBomb(
            Player attacker,
            RoundsFighterState attackerState,
            Player victim,
            long nowMs,
            double cdr) {
        RoundsFighterState victimState = ctx.state(victim.getUniqueId());
        if (victimState == null) return;
        attackerState.setCooldown(RoundsCard.PERK_STICKY_BOMB, nowMs, 3_000L, cdr, false);

        if (victimState.stickyBombTask != null) {
            victimState.stickyBombTask.cancel();
            victimState.stickyBombTask = null;
        }
        UUID attackerId = attacker.getUniqueId();
        victimState.stickyBombAttacker = attackerId;
        victimState.stickyBombDetonateAtMs = nowMs + 1_500L;

        ctx.sendProcToast(victim, I18n.tr("rounds.proc.sticky_attached").color(NamedTextColor.RED));
        ctx.onConditionalProc(attacker, RoundsCard.PERK_STICKY_BOMB);

        if (ctx.plugin() == null) return;
        final int[] steps = {0};
        final BukkitTask[] handle = new BukkitTask[1];
        handle[0] =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                ctx.plugin(),
                                () -> {
                                    if (!ctx.isFighting(victim)
                                            || !attackerId.equals(victimState.stickyBombAttacker)) {
                                        if (handle[0] != null) handle[0].cancel();
                                        return;
                                    }
                                    if (steps[0] < 5) {
                                        Location vLoc = victim.getLocation().add(0.0, 1.0, 0.0);
                                        spawnParticle(
                                                vLoc,
                                                Particle.DUST,
                                                6,
                                                0.25,
                                                0.3,
                                                0.25,
                                                0.0,
                                                STICKY_SPARK);
                                        victim.getWorld()
                                                .playSound(
                                                        vLoc,
                                                        Sound.BLOCK_NOTE_BLOCK_HAT,
                                                        0.8f,
                                                        1.2f + steps[0] * 0.15f);
                                        steps[0]++;
                                        return;
                                    }
                                    if (handle[0] != null) handle[0].cancel();
                                    victimState.stickyBombTask = null;
                                    victimState.stickyBombAttacker = null;
                                    victimState.stickyBombDetonateAtMs = 0L;

                                    Player owner = ctx.player(attackerId);
                                    if (tryParryStickyBomb(victim, owner, ctx.nowMs())) {
                                        return;
                                    }
                                    detonateStickyBomb(ctx, owner, victim.getLocation());
                                },
                                0L,
                                6L);
        victimState.stickyBombTask = handle[0];
        ctx.trackTask(handle[0]);
    }

    private static void detonateStickyBomb(
            RoundsCombatContext ctx, Player attacker, Location center) {
        if (ctx == null || center == null || center.getWorld() == null) return;
        World w = center.getWorld();
        w.spawnParticle(
                Particle.EXPLOSION, center.clone().add(0.0, 0.5, 0.0), 2, 0.4, 0.3, 0.4, 0.0);
        w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.3f);

        for (Player target : ctx.aliveFighters()) {
            if (attacker != null && target.equals(attacker)) continue;
            if (!target.getWorld().equals(w)) continue;
            if (target.getLocation().distanceSquared(center) <= 3.5 * 3.5) {
                ctx.dealAbilityDamage(attacker, target, 5.5, "explosion", false);
                if (ctx.isFighting(target)) {
                    Vector push =
                            target.getLocation().toVector().subtract(center.toVector()).setY(0.0);
                    if (push.lengthSquared() > 1e-6) {
                        push.normalize().multiply(0.45);
                    }
                    push.setY(Math.max(target.getVelocity().getY(), 0.62));
                    target.setVelocity(push);
                    if (attacker != null) {
                        ctx.tagKnockback(target, attacker, 0.45);
                    }
                }
            }
        }
    }

    private void tryBoardingTeleport(Player attacker, Player victim) {
        Location vLoc = victim.getLocation();
        World w = vLoc.getWorld();
        if (w == null) return;
        Vector facing = vLoc.getDirection().setY(0.0);
        if (facing.lengthSquared() < 1e-6) {
            facing = vLoc.toVector().subtract(attacker.getLocation().toVector()).setY(0.0);
        }
        if (facing.lengthSquared() < 1e-6) return;
        facing.normalize();

        Location behind = vLoc.clone().subtract(facing.multiply(1.6));
        if (!ctx.arena().contains(behind) || !w.getWorldBorder().isInside(behind)) {
            return;
        }
        Block feet = behind.getBlock();
        Block head = feet.getRelative(0, 1, 0);
        Block floor = feet.getRelative(0, -1, 0);
        if (!floor.isSolid()
                || !feet.isPassable()
                || feet.isLiquid()
                || !head.isPassable()
                || head.isLiquid()) {
            return;
        }

        Vector lookAtVictim = vLoc.toVector().subtract(behind.toVector());
        if (lookAtVictim.lengthSquared() > 1e-6) {
            behind.setDirection(lookAtVictim);
        }
        ctx.safeTeleport(attacker, behind);
        w.playSound(behind, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.3f);
        spawnParticle(behind.clone().add(0.0, 1.0, 0.0), Particle.PORTAL, 14, 0.3, 0.4, 0.3, 0.1);
        ctx.onMobilityTrigger(attacker);
        ctx.sendProcToast(
                attacker, I18n.tr("rounds.proc.boarding_mark").color(NamedTextColor.AQUA));
        ctx.onConditionalProc(attacker, RoundsCard.PERK_BOARDING_MARK);
    }

    private static boolean isSupportedHybridProjectile(
            boolean projectile, float bowForce, RoundsCard projWeapon) {
        if (!projectile) return false;
        if (projWeapon == null) return bowForce >= RoundsBalance.MIN_BOW_FORCE;
        return (projWeapon.isPrimaryProjectileWeapon() && bowForce >= RoundsBalance.MIN_BOW_FORCE)
                || projWeapon == RoundsCard.W_FROST_ORBS
                || projWeapon == RoundsCard.W_SPIDER_COCOON
                || projWeapon == RoundsCard.W_VOID_PEARLS;
    }

    private static double resolveMeleeBaseDamage(Player attacker) {
        if (attacker == null) return 5.0;
        RoundsCard card = cardFromItem(attacker.getInventory().getItemInMainHand());
        if (card == null) return 5.0;
        return switch (card) {
            case W_BLOOD_AXE -> 7.0;
            case W_MACE_WIND, W_SOUL_SCYTHE -> 6.0;
            case W_KATANA, W_BLINK_DAGGER, W_HARPOON -> 5.75;
            case W_CHARGE_SPEAR -> 5.5;
            default -> 5.0;
        };
    }

    private static RoundsCard cardFromItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id =
                item.getItemMeta()
                        .getPersistentDataContainer()
                        .get(RoundsWeaponPack.CARD_KEY, PersistentDataType.STRING);
        return RoundsCard.byId(id);
    }

    private static boolean hasLineOfSightBetween(World w, Location from, Location to) {
        if (w == null || !w.equals(to.getWorld())) return false;
        Vector dir = to.toVector().subtract(from.toVector());
        double len = dir.length();
        if (len < 1e-4) return true;
        return w.rayTraceBlocks(from, dir.normalize(), len, FluidCollisionMode.NEVER, true) == null;
    }

    private void triggerPlagueSpread(
            Player owner,
            RoundsFighterState ownerState,
            Player sourcePlayer,
            Location center,
            boolean spreadSlow,
            boolean spreadPoison,
            boolean spreadFire,
            boolean healWithoutSpreadTarget,
            long nowMs,
            double cdr) {
        World w = center.getWorld();
        if (w == null) return;

        Player nearest = null;
        double bestDistSq = 49.0;
        for (Player other : ctx.aliveFighters()) {
            if (other.equals(owner) || other.equals(sourcePlayer)) continue;
            if (!other.getWorld().equals(w)) continue;
            double distSq = other.getLocation().distanceSquared(center);
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                nearest = other;
            }
        }

        if (nearest == null && !healWithoutSpreadTarget) return;

        ownerState.setCooldown(RoundsCard.EL_PLAGUE_SPREAD, nowMs, 4_000L, cdr, false);
        if (nearest != null) {
            boolean spreadAny = false;
            if (spreadSlow) {
                nearest.addPotionEffect(
                        new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, true, true, true));
                spreadAny = true;
            }
            if (spreadPoison) {
                nearest.addPotionEffect(
                        new PotionEffect(PotionEffectType.POISON, 50, 0, true, true, true));
                spreadAny = true;
            }
            if (spreadFire) {
                nearest.setFireTicks(Math.max(nearest.getFireTicks(), 60));
                spreadAny = true;
            }
            if (!spreadAny) {
                nearest.addPotionEffect(
                        new PotionEffect(PotionEffectType.POISON, 50, 0, true, true, true));
                nearest.addPotionEffect(
                        new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, true, true, true));
            }
            spawnArcParticles(
                    center.clone().add(0, 1.0, 0), nearest.getEyeLocation(), Particle.WITCH);
        }

        ctx.grantHeal(owner, 2.0);
        ctx.onConditionalProc(owner, RoundsCard.EL_PLAGUE_SPREAD);
    }

    private void applyFrostTrail(UUID shooterId, Location hitLoc, long nowMs) {
        RoundsArena arena = ctx.arena();
        World w = hitLoc.getWorld();
        if (w == null) return;

        int cx = hitLoc.getBlockX();
        int cz = hitLoc.getBlockZ();
        int surfaceY = findSurfaceY(w, cx, hitLoc.getBlockY(), cz);
        if (surfaceY == Integer.MIN_VALUE) return;

        record Offset(int dx, int dz, int distSq) {}
        List<Offset> offsets = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int distSq = dx * dx + dz * dz;
                if (distSq <= 4) {
                    offsets.add(new Offset(dx, dz, distSq));
                }
            }
        }
        offsets.sort(Comparator.comparingInt(Offset::distSq));

        int placed = 0;
        for (Offset off : offsets) {
            if (placed >= FROST_TRAIL_MAX_PER_PATCH) break;
            Block block = w.getBlockAt(cx + off.dx(), surfaceY, cz + off.dz());
            if (!arena.contains(block.getLocation())) continue;
            if (!block.isSolid() || !block.getRelative(0, 1, 0).isPassable()) continue;
            Material type = block.getType();
            if (type == Material.BARRIER
                    || type == Material.SLIME_BLOCK
                    || arena.isJumpPad(block)) {
                continue;
            }
            BlockData data = block.getBlockData();
            if (data instanceof Slab || data instanceof Stairs) continue;
            RoundsArena.PlacedWool wool = arena.placedWool(block);
            if (wool != null && wool.armedMine()) continue;

            arena.addTempBlock(
                    shooterId,
                    block,
                    Material.PACKED_ICE,
                    nowMs + 4_000L,
                    FROST_TRAIL_MAX_OWNED_BLOCKS);
            placed++;
        }

        if (placed > 0) {
            spawnParticle(
                    hitLoc.clone().add(0, 0.3, 0), Particle.SNOWFLAKE, 12, 0.8, 0.2, 0.8, 0.02);
        }
    }

    private static int findSurfaceY(World w, int x, int startY, int z) {
        for (int y = startY + 1; y >= startY - 2; y--) {
            Block floor = w.getBlockAt(x, y, z);
            if (floor.isSolid() && floor.getRelative(0, 1, 0).isPassable()) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static boolean isWithinFrontalCone(Player victim, Player attacker) {
        Vector look = victim.getEyeLocation().getDirection();
        Vector toAttacker =
                attacker.getEyeLocation().toVector().subtract(victim.getEyeLocation().toVector());
        if (look.lengthSquared() < 1e-6 || toAttacker.lengthSquared() < 1e-6) {
            return true;
        }
        return look.normalize().dot(toAttacker.normalize()) >= PARRY_CONE_MIN_DOT;
    }

    private static boolean isBehindTarget(Player attacker, Player victim) {
        Vector victimLook = victim.getLocation().getDirection().setY(0.0);
        Vector victimToAttacker =
                attacker.getLocation()
                        .toVector()
                        .subtract(victim.getLocation().toVector())
                        .setY(0.0);
        if (victimLook.lengthSquared() < 1e-6 || victimToAttacker.lengthSquared() < 1e-6) {
            return false;
        }
        return victimLook.normalize().dot(victimToAttacker.normalize()) < BACKSTAB_MAX_DOT;
    }

    private static void spawnParticle(
            Location loc,
            Particle particle,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double extra) {
        if (loc == null || loc.getWorld() == null) return;
        loc.getWorld().spawnParticle(particle, loc, count, offsetX, offsetY, offsetZ, extra);
    }

    private static <T> void spawnParticle(
            Location loc,
            Particle particle,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double extra,
            T data) {
        if (loc == null || loc.getWorld() == null) return;
        loc.getWorld().spawnParticle(particle, loc, count, offsetX, offsetY, offsetZ, extra, data);
    }

    private static void spawnArcParticles(Location from, Location to, Particle particle) {
        if (from == null
                || to == null
                || from.getWorld() == null
                || !from.getWorld().equals(to.getWorld())) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        int steps = Math.max(4, Math.min(16, (int) Math.ceil(delta.length() * 2.5)));
        Vector step = delta.multiply(1.0 / steps);
        Location cursor = from.clone();
        World w = from.getWorld();
        for (int i = 0; i <= steps; i++) {
            w.spawnParticle(particle, cursor, 1, 0.05, 0.05, 0.05, 0.0);
            cursor.add(step);
        }
    }
}
