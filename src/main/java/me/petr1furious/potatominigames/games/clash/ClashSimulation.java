package me.petr1furious.potatominigames.games.clash;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic, headless-testable 10 Hz (0.1s per step) Clash Royale combat simulation. Owns
 * active troops, buildings, delayed spells, freeze zones, and Crown Tower attacks, emitting
 * rendering callbacks through {@link Events} without depending on live Bukkit entities or worlds.
 */
final class ClashSimulation {
    static final double TICK_SECONDS = 0.1;
    static final int DEPLOY_TICKS = ClashUnit.DEFAULT_DEPLOY_TICKS;
    static final double AGGRO_RANGE = 11.0;
    static final double BUILDING_PULL_RANGE = 14.0;
    static final double FIREBALL_KNOCKBACK_DIST = 2.2;

    private static final double BOUND_MARGIN = 0.5;
    private static final double RANGED_THRESHOLD = 3.0;
    private static final int BARREL_GOBLIN_DEPLOY_TICKS = 3;

    /** In-flight spell projectile awaiting impact. */
    static final class PendingSpell {
        final int id;
        final ClashTeam team;
        final ClashCard card;
        final double originX;
        final double originZ;
        final double targetX;
        final double targetZ;
        final int totalTicks;
        int ticksRemaining;

        PendingSpell(
                int id,
                ClashTeam team,
                ClashCard card,
                double originX,
                double originZ,
                double targetX,
                double targetZ,
                int totalTicks) {
            this.id = id;
            this.team = team;
            this.card = card;
            this.originX = originX;
            this.originZ = originZ;
            this.targetX = targetX;
            this.targetZ = targetZ;
            this.totalTicks = Math.max(0, totalTicks);
            this.ticksRemaining = this.totalTicks;
        }

        int id() {
            return id;
        }

        ClashTeam team() {
            return team;
        }

        ClashCard card() {
            return card;
        }

        double originX() {
            return originX;
        }

        double originZ() {
            return originZ;
        }

        double targetX() {
            return targetX;
        }

        double targetZ() {
            return targetZ;
        }

        int totalTicks() {
            return totalTicks;
        }

        int ticksRemaining() {
            return ticksRemaining;
        }

        double progress() {
            if (totalTicks <= 0) {
                return 1.0;
            }
            return Math.clamp(1.0 - ((double) ticksRemaining / totalTicks), 0.0, 1.0);
        }
    }

    /** Active Freeze spell area for continuous visual rendering. */
    static final class FreezeZone {
        final int id;
        final ClashTeam team;
        final double x;
        final double z;
        final double radius;
        int ticksRemaining;

        FreezeZone(int id, ClashTeam team, double x, double z, double radius, int ticksRemaining) {
            this.id = id;
            this.team = team;
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.ticksRemaining = Math.max(0, ticksRemaining);
        }

        int id() {
            return id;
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

        double radius() {
            return radius;
        }

        int ticksRemaining() {
            return ticksRemaining;
        }
    }

    /** Observer hooks emitted during deploy and simulation steps for visuals, audio, and UI. */
    interface Events {
        Events NONE = new Events() {};

        default void onUnitSpawned(ClashUnit unit) {}

        default void onUnitMoved(ClashUnit unit) {}

        default void onUnitAttacked(
                ClashUnit attacker,
                double targetX,
                double targetY,
                double targetZ,
                boolean ranged,
                boolean charged,
                int infernoStage) {}

        default void onUnitDamaged(ClashUnit unit, double damage) {}

        default void onUnitDied(ClashUnit unit) {}

        default void onSpellCast(PendingSpell spell) {}

        default void onSpellTravel(PendingSpell spell, double progress) {}

        default void onSpellImpact(
                ClashTeam team, ClashCard card, double x, double z, double radius) {}

        default void onFreezeZoneTick(FreezeZone zone) {}

        default void onTowerShot(
                ClashMatchState.TowerSlot tower, double targetX, double targetY, double targetZ) {}

        default void onTowerDamaged(
                ClashMatchState.TowerSlot tower, ClashMatchState.DamageResult result) {}

        default void onTowerDestroyed(
                ClashMatchState.TowerSlot tower, ClashMatchState.DamageResult result) {}

        default void onKingActivated(ClashTeam team) {}

        default void onPhaseChanged(ClashMatchState.TickResult result) {}

        default void onMatchFinished(ClashTeam winner) {}
    }

    private record Target(ClashUnit unit, ClashMatchState.TowerState tower, double edgeDistance) {
        double x() {
            return unit != null ? unit.x : tower.x();
        }

        double y() {
            return unit != null
                    ? (unit.y + (unit.isFlying() ? 0.4 : 0.9))
                    : (ClashUnit.GROUND_Y + (tower.isKing() ? 3.5 : 2.8));
        }

        double z() {
            return unit != null ? unit.z : tower.z();
        }
    }

    private final ClashMatchState matchState;
    private final List<ClashUnit> units = new ArrayList<>();
    private final List<PendingSpell> pendingSpells = new ArrayList<>();
    private final List<FreezeZone> activeFreezeZones = new ArrayList<>();
    private final EnumMap<ClashMatchState.TowerSlot, Integer> towerCooldowns =
            new EnumMap<>(ClashMatchState.TowerSlot.class);
    private final EnumMap<ClashMatchState.TowerSlot, Integer> towerFreezeTicks =
            new EnumMap<>(ClashMatchState.TowerSlot.class);
    private final EnumMap<ClashMatchState.TowerSlot, Integer> towerStunTicks =
            new EnumMap<>(ClashMatchState.TowerSlot.class);
    private final EnumMap<ClashMatchState.TowerSlot, Integer> towerTargetUnitIds =
            new EnumMap<>(ClashMatchState.TowerSlot.class);

    private int nextUnitId = 1;
    private int nextSpellId = 1;
    private long tickCount;

    ClashSimulation(ClashMatchState matchState) {
        this.matchState = Objects.requireNonNull(matchState, "matchState");
        for (ClashMatchState.TowerSlot slot : ClashMatchState.TowerSlot.values()) {
            towerCooldowns.put(slot, 0);
            towerFreezeTicks.put(slot, 0);
            towerStunTicks.put(slot, 0);
            towerTargetUnitIds.put(slot, -1);
        }
    }

    ClashMatchState matchState() {
        return matchState;
    }

    List<ClashUnit> units() {
        return List.copyOf(units);
    }

    List<ClashUnit> units(ClashTeam team) {
        Objects.requireNonNull(team, "team");
        List<ClashUnit> out = new ArrayList<>();
        for (ClashUnit unit : units) {
            if (unit.team == team && unit.isAlive()) {
                out.add(unit);
            }
        }
        return List.copyOf(out);
    }

    ClashUnit unitById(int id) {
        for (ClashUnit unit : units) {
            if (unit.id == id) {
                return unit;
            }
        }
        return null;
    }

    List<PendingSpell> pendingSpells() {
        return List.copyOf(pendingSpells);
    }

    List<FreezeZone> activeFreezeZones() {
        return List.copyOf(activeFreezeZones);
    }

    long tickCount() {
        return tickCount;
    }

    boolean isTowerFrozen(ClashMatchState.TowerSlot slot) {
        return towerFreezeTicks.getOrDefault(slot, 0) > 0;
    }

    Set<ClashMatchState.TowerSlot> frozenTowers() {
        EnumSet<ClashMatchState.TowerSlot> frozen = EnumSet.noneOf(ClashMatchState.TowerSlot.class);
        for (ClashMatchState.TowerSlot slot : ClashMatchState.TowerSlot.values()) {
            if (isTowerFrozen(slot)) {
                frozen.add(slot);
            }
        }
        return frozen;
    }

    boolean isTowerStunned(ClashMatchState.TowerSlot slot) {
        return towerStunTicks.getOrDefault(slot, 0) > 0;
    }

    /** Snapshots all alive active units into {@link ClashBot.Threat} records. */
    List<ClashBot.Threat> threats() {
        List<ClashBot.Threat> result = new ArrayList<>(units.size());
        for (ClashUnit unit : units) {
            if (unit.isAlive()) {
                result.add(unit.toThreat());
            }
        }
        return List.copyOf(result);
    }

    /** Validates and deploys a troop, building, or spell without a visual listener. */
    boolean deployCard(ClashTeam team, ClashCard card, double x, double z) {
        return deployCard(team, card, x, z, Events.NONE);
    }

    /**
     * Validates via {@link ClashMatchState#canDeploy} and spawns units or casts/schedules spell.
     */
    boolean deployCard(ClashTeam team, ClashCard card, double x, double z, Events listener) {
        if (!matchState.canDeploy(team, card, x, z)) {
            return false;
        }
        Events events = listener != null ? listener : Events.NONE;

        if (card.isSpell()) {
            ClashMatchState.TowerSlot king = ClashMatchState.TowerSlot.kingOf(team);
            PendingSpell spell =
                    new PendingSpell(
                            nextSpellId++,
                            team,
                            card,
                            king.x(),
                            king.z(),
                            x,
                            z,
                            card.travelTicks());
            events.onSpellCast(spell);
            if (card.travelTicks() <= 0) {
                List<ClashUnit> spawnedNow = new ArrayList<>();
                resolveSpell(spell, spawnedNow, events);
                cleanupDeadUnits(spawnedNow, events);
                flushSpawned(spawnedNow, events);
            } else {
                pendingSpells.add(spell);
            }
            return true;
        }

        if (card.isBuilding()) {
            double[] pos = sanitizeSpawnPosition(x, z, x, z, false, 1.35);
            ClashUnit building = ClashUnit.forCard(nextUnitId++, team, card, pos[0], pos[1]);
            units.add(building);
            events.onUnitSpawned(building);
            return true;
        }

        double[][] offsets = formationOffsets(card.count(), team);
        for (double[] offset : offsets) {
            double rawX = x + offset[0];
            double rawZ = z + offset[1];
            double[] pos =
                    sanitizeSpawnPosition(
                            rawX,
                            rawZ,
                            x,
                            z,
                            card.flying(),
                            card.unitStats().hp() >= 1400 ? 0.8 : 0.5);
            ClashUnit troop = ClashUnit.forCard(nextUnitId++, team, card, pos[0], pos[1]);
            units.add(troop);
            events.onUnitSpawned(troop);
        }
        return true;
    }

    /** Advances the simulation by 1 tick (0.1s) with no event observer. */
    void step() {
        step(Events.NONE);
    }

    /**
     * Advances the simulation by 1 tick (0.1s) and emits deterministic callbacks on {@code
     * listener}.
     */
    void step(Events listener) {
        Events events = listener != null ? listener : Events.NONE;
        if (matchState.isFinished()) {
            return;
        }
        tickCount++;

        ClashMatchState.TickResult timeResult = matchState.stepTime(TICK_SECONDS);
        if (timeResult.phaseChanged()) {
            events.onPhaseChanged(timeResult);
        }
        for (ClashMatchState.TowerSlot destroyed : timeResult.tiebreakerDestroyed()) {
            ClashMatchState.DamageResult synthetic =
                    new ClashMatchState.DamageResult(
                            destroyed,
                            0.0,
                            false,
                            true,
                            timeResult.matchFinished(),
                            timeResult.winner());
            events.onTowerDestroyed(destroyed, synthetic);
        }
        if (timeResult.matchFinished()) {
            events.onMatchFinished(timeResult.winner());
            return;
        }
        if (matchState.phase() == ClashMatchState.Phase.TIEBREAKER) {
            return;
        }

        List<ClashUnit> spawnedThisTick = new ArrayList<>();

        // 1. Active freeze zones (visual rings).
        Iterator<FreezeZone> freezeIt = activeFreezeZones.iterator();
        while (freezeIt.hasNext()) {
            FreezeZone zone = freezeIt.next();
            zone.ticksRemaining--;
            events.onFreezeZoneTick(zone);
            if (zone.ticksRemaining <= 0) {
                freezeIt.remove();
            }
        }

        // 2. Pending delayed spells.
        Iterator<PendingSpell> spellIt = pendingSpells.iterator();
        while (spellIt.hasNext()) {
            PendingSpell spell = spellIt.next();
            spell.ticksRemaining--;
            if (spell.ticksRemaining > 0) {
                events.onSpellTravel(spell, spell.progress());
            } else {
                spellIt.remove();
                resolveSpell(spell, spawnedThisTick, events);
                if (matchState.isFinished()) {
                    cleanupDeadUnits(spawnedThisTick, events);
                    flushSpawned(spawnedThisTick, events);
                    return;
                }
            }
        }

        // 3. Building lifetime HP decay and Tombstone periodic spawns.
        for (ClashUnit unit : units) {
            if (!unit.isAlive() || !unit.isBuilding) {
                continue;
            }
            if (unit.deployTicksRemaining > 0 || unit.freezeTicks > 0) {
                continue;
            }
            unit.lifetimeTicksRemaining = Math.max(0, unit.lifetimeTicksRemaining - 1);
            double decayPerTick = unit.maxHp / unit.maxLifetimeTicks;
            unit.applyDamage(decayPerTick);
            if (unit.lifetimeTicksRemaining <= 0) {
                unit.hp = 0.0;
                continue;
            }
            if (unit.card == ClashCard.TOMBSTONE && unit.stunTicks == 0) {
                unit.spawnerTicks++;
                if (unit.spawnerTicks >= ClashCard.TOMBSTONE_SPAWN_INTERVAL_TICKS) {
                    unit.spawnerTicks = 0;
                    double spawnZ = unit.z - unit.team.sign() * 1.4;
                    double[] pos =
                            sanitizeSpawnPosition(unit.x, spawnZ, unit.x, unit.z, false, 0.45);
                    spawnedThisTick.add(
                            ClashUnit.spawnedSkeleton(nextUnitId++, unit.team, pos[0], pos[1], 0));
                }
            }
        }

        // 4. Active units: deploy/stun/freeze countdowns, targeting, attacks, and movement.
        for (ClashUnit unit : units) {
            if (!unit.isAlive()) {
                continue;
            }
            updateUnit(unit, events);
            if (matchState.isFinished()) {
                cleanupDeadUnits(spawnedThisTick, events);
                flushSpawned(spawnedThisTick, events);
                return;
            }
        }

        // 5. Crown Towers acquire targets and fire.
        updateTowers(events);

        // 6. Remove dead units (triggering Tombstone death-spawn) and append newly spawned units.
        cleanupDeadUnits(spawnedThisTick, events);
        flushSpawned(spawnedThisTick, events);
    }

    private void resolveSpell(PendingSpell spell, List<ClashUnit> spawnedThisTick, Events events) {
        ClashCard card = spell.card;
        double tx = spell.targetX;
        double tz = spell.targetZ;
        double radius = card.spellRadius();
        events.onSpellImpact(spell.team, card, tx, tz, radius);

        if (card == ClashCard.GOBLIN_BARREL) {
            spawnGoblinBarrelGoblins(spell.team, tx, tz, spawnedThisTick);
            return;
        }

        if (card == ClashCard.FREEZE) {
            activeFreezeZones.add(
                    new FreezeZone(nextSpellId++, spell.team, tx, tz, radius, card.freezeTicks()));
        }

        for (ClashUnit unit : units) {
            if (!unit.isAlive() || unit.team == spell.team) {
                continue;
            }
            double dist = Math.hypot(unit.x - tx, unit.z - tz);
            if (dist > radius + unit.radius) {
                continue;
            }
            if (card.damage() > 0.0) {
                double applied = unit.applyDamage(card.damage());
                if (applied > 0.0) {
                    events.onUnitDamaged(unit, applied);
                }
            }
            if (card.stunTicks() > 0) {
                unit.applyStun(card.stunTicks());
            }
            if (card.freezeTicks() > 0) {
                unit.applyFreeze(card.freezeTicks());
            }
            if (card.knockback()
                    && !unit.isBuilding
                    && unit.card != ClashCard.GIANT
                    && unit.isAlive()) {
                applyKnockback(unit, tx, tz, FIREBALL_KNOCKBACK_DIST);
                events.onUnitMoved(unit);
            }
        }

        ClashTeam enemyTeam = spell.team.opposite();
        for (ClashMatchState.TowerSlot slot : ClashMatchState.TowerSlot.forTeam(enemyTeam)) {
            ClashMatchState.TowerState tower = matchState.tower(slot);
            if (!tower.alive()) {
                continue;
            }
            double dist = Math.hypot(tower.x() - tx, tower.z() - tz);
            if (dist > radius + tower.radius()) {
                continue;
            }
            if (card.stunTicks() > 0) {
                towerStunTicks.put(
                        slot, Math.max(towerStunTicks.getOrDefault(slot, 0), card.stunTicks()));
                towerTargetUnitIds.put(slot, -1);
            }
            if (card.freezeTicks() > 0) {
                towerFreezeTicks.put(
                        slot, Math.max(towerFreezeTicks.getOrDefault(slot, 0), card.freezeTicks()));
            }
            if (card.damage() > 0.0) {
                applyTowerDamage(slot, card.crownTowerDamage(), events);
                if (matchState.isFinished()) {
                    return;
                }
            }
        }
    }

    private void spawnGoblinBarrelGoblins(
            ClashTeam team, double tx, double tz, List<ClashUnit> spawnedThisTick) {
        int count = Math.max(1, ClashCard.GOBLIN_BARREL.count());
        ClashMatchState.TowerState centeredTower = null;
        for (ClashMatchState.TowerState tower : matchState.towers()) {
            if (tower.alive()
                    && Math.hypot(tx - tower.x(), tz - tower.z()) <= tower.radius() + 1.0) {
                centeredTower = tower;
                break;
            }
        }

        double ringCenterX = centeredTower != null ? centeredTower.x() : tx;
        double ringCenterZ = centeredTower != null ? centeredTower.z() : tz;
        double ringRadius = centeredTower != null ? centeredTower.radius() + 0.75 : 1.25;
        double baseAngle = team == ClashTeam.BLUE ? -Math.PI / 2.0 : Math.PI / 2.0;

        for (int i = 0; i < count; i++) {
            double angle = baseAngle + (2.0 * Math.PI * i) / count;
            double gx = ringCenterX + Math.cos(angle) * ringRadius;
            double gz = ringCenterZ + Math.sin(angle) * ringRadius;
            double[] pos = sanitizeSpawnPosition(gx, gz, ringCenterX, ringCenterZ, false, 0.45);
            spawnedThisTick.add(
                    ClashUnit.spawnedGoblin(
                            nextUnitId++, team, pos[0], pos[1], BARREL_GOBLIN_DEPLOY_TICKS));
        }
    }

    private void applyKnockback(ClashUnit unit, double fromX, double fromZ, double distance) {
        double dx = unit.x - fromX;
        double dz = unit.z - fromZ;
        double len = Math.hypot(dx, dz);
        if (len < 1e-4) {
            dx = 0.0;
            dz = unit.team.sign();
            len = 1.0;
        }
        double nx = unit.x + (dx / len) * distance;
        double nz = unit.z + (dz / len) * distance;
        double[] safe = sanitizeSpawnPosition(nx, nz, unit.x, unit.z, unit.flying, unit.radius);
        unit.x = safe[0];
        unit.z = safe[1];
        unit.resetCharge();
    }

    private void updateUnit(ClashUnit unit, Events events) {
        if (unit.deployTicksRemaining > 0) {
            unit.deployTicksRemaining--;
            return;
        }
        if (unit.freezeTicks > 0) {
            unit.freezeTicks--;
            if (unit.stunTicks > 0) {
                unit.stunTicks--;
            }
            if (unit.attackCooldownTicks > 0) {
                unit.attackCooldownTicks--;
            }
            return;
        }
        if (unit.stunTicks > 0) {
            unit.stunTicks--;
            if (unit.attackCooldownTicks > 0) {
                unit.attackCooldownTicks--;
            }
            return;
        }
        if (unit.attackCooldownTicks > 0) {
            unit.attackCooldownTicks--;
        }

        if (unit.stats.targetRule() == ClashCard.TargetRule.NONE) {
            return;
        }

        Target target = acquireTarget(unit);
        if (target == null) {
            if (unit.card == ClashCard.INFERNO_TOWER) {
                unit.resetInfernoRamp();
            }
            if (unit.card == ClashCard.PRINCE) {
                unit.resetCharge();
            }
            return;
        }

        boolean inRange = target.edgeDistance() <= unit.stats.range();
        if (unit.card == ClashCard.INFERNO_TOWER) {
            updateInfernoLock(unit, inRange ? target : null);
        }

        if (inRange) {
            unit.faceToward(target.x(), target.z());
            if (unit.attackCooldownTicks <= 0) {
                performAttack(unit, target, events);
            }
            return;
        }

        if (unit.isBuilding) {
            return;
        }

        moveUnitToward(unit, target.x(), target.z(), events);
    }

    private Target acquireTarget(ClashUnit unit) {
        ClashCard.TargetRule rule = unit.stats.targetRule();

        // Inferno Tower keeps its locked target as long as it stays alive and in range.
        if (unit.card == ClashCard.INFERNO_TOWER) {
            Target locked = resolveLockedInfernoTarget(unit);
            if (locked != null) {
                return locked;
            }
        }

        if (unit.isBuilding) {
            ClashUnit bestUnit = null;
            double bestUnitDist = Double.POSITIVE_INFINITY;
            for (ClashUnit candidate : units) {
                if (!canTargetUnit(unit, candidate)) {
                    continue;
                }
                double edgeDist =
                        Math.max(
                                0.0,
                                Math.hypot(candidate.x - unit.x, candidate.z - unit.z)
                                        - candidate.radius);
                if (edgeDist <= unit.stats.range() && edgeDist < bestUnitDist) {
                    bestUnitDist = edgeDist;
                    bestUnit = candidate;
                }
            }
            if (bestUnit != null) {
                return new Target(bestUnit, null, bestUnitDist);
            }
            ClashMatchState.TowerState bestTower = null;
            double bestTowerDist = Double.POSITIVE_INFINITY;
            for (ClashMatchState.TowerState tower : matchState.aliveTowers(unit.team.opposite())) {
                double edgeDist =
                        Math.max(
                                0.0,
                                Math.hypot(tower.x() - unit.x, tower.z() - unit.z)
                                        - tower.radius());
                if (edgeDist <= unit.stats.range() && edgeDist < bestTowerDist) {
                    bestTowerDist = edgeDist;
                    bestTower = tower;
                }
            }
            return bestTower != null ? new Target(null, bestTower, bestTowerDist) : null;
        }

        double sightRange =
                rule == ClashCard.TargetRule.BUILDINGS_ONLY
                        ? BUILDING_PULL_RANGE
                        : Math.max(AGGRO_RANGE, unit.stats.range());

        ClashUnit nearestUnit = null;
        double nearestUnitDist = Double.POSITIVE_INFINITY;
        for (ClashUnit candidate : units) {
            if (!canTargetUnit(unit, candidate)) {
                continue;
            }
            double edgeDist =
                    Math.max(
                            0.0,
                            Math.hypot(candidate.x - unit.x, candidate.z - unit.z)
                                    - candidate.radius);
            if (edgeDist <= sightRange && edgeDist < nearestUnitDist) {
                nearestUnitDist = edgeDist;
                nearestUnit = candidate;
            }
        }

        ClashMatchState.TowerState nearestTower = null;
        double nearestTowerDist = Double.POSITIVE_INFINITY;
        for (ClashMatchState.TowerState tower : matchState.aliveTowers(unit.team.opposite())) {
            double edgeDist =
                    Math.max(
                            0.0,
                            Math.hypot(tower.x() - unit.x, tower.z() - unit.z) - tower.radius());
            if (edgeDist < nearestTowerDist) {
                nearestTowerDist = edgeDist;
                nearestTower = tower;
            }
        }

        if (nearestTower != null && nearestTowerDist <= unit.stats.range()) {
            if (nearestUnit != null && nearestUnitDist < nearestTowerDist) {
                return new Target(nearestUnit, null, nearestUnitDist);
            }
            return new Target(null, nearestTower, nearestTowerDist);
        }

        if (nearestUnit != null) {
            if (rule == ClashCard.TargetRule.BUILDINGS_ONLY) {
                if (nearestTower == null || nearestUnitDist < nearestTowerDist) {
                    return new Target(nearestUnit, null, nearestUnitDist);
                }
            } else {
                return new Target(nearestUnit, null, nearestUnitDist);
            }
        }

        return nearestTower != null ? new Target(null, nearestTower, nearestTowerDist) : null;
    }

    private Target resolveLockedInfernoTarget(ClashUnit inferno) {
        if (inferno.infernoTargetUnitId >= 0) {
            ClashUnit locked = unitById(inferno.infernoTargetUnitId);
            if (locked != null && canTargetUnit(inferno, locked)) {
                double edgeDist =
                        Math.max(
                                0.0,
                                Math.hypot(locked.x - inferno.x, locked.z - inferno.z)
                                        - locked.radius);
                if (edgeDist <= inferno.stats.range()) {
                    return new Target(locked, null, edgeDist);
                }
            }
        }
        if (inferno.infernoTargetTower != null) {
            ClashMatchState.TowerState tower = matchState.tower(inferno.infernoTargetTower);
            if (tower.alive()) {
                double edgeDist =
                        Math.max(
                                0.0,
                                Math.hypot(tower.x() - inferno.x, tower.z() - inferno.z)
                                        - tower.radius());
                if (edgeDist <= inferno.stats.range()) {
                    return new Target(null, tower, edgeDist);
                }
            }
        }
        return null;
    }

    private void updateInfernoLock(ClashUnit inferno, Target target) {
        if (target == null) {
            inferno.resetInfernoRamp();
            return;
        }
        int targetUnitId = target.unit() != null ? target.unit().id : -1;
        ClashMatchState.TowerSlot targetTower =
                target.tower() != null ? target.tower().slot() : null;
        if (targetUnitId != inferno.infernoTargetUnitId
                || targetTower != inferno.infernoTargetTower) {
            inferno.infernoRampTicks = 0;
            inferno.infernoTargetUnitId = targetUnitId;
            inferno.infernoTargetTower = targetTower;
        } else {
            inferno.infernoRampTicks++;
        }
    }

    private static boolean canTargetUnit(ClashUnit attacker, ClashUnit candidate) {
        if (candidate == null || !candidate.isAlive() || candidate.team == attacker.team) {
            return false;
        }
        return switch (attacker.stats.targetRule()) {
            case GROUND -> !candidate.flying;
            case AIR_AND_GROUND -> true;
            case BUILDINGS_ONLY -> candidate.isBuilding;
            case NONE -> false;
        };
    }

    private void performAttack(ClashUnit attacker, Target target, Events events) {
        boolean charged = attacker.isCharged();
        double damage;
        if (attacker.card == ClashCard.INFERNO_TOWER) {
            damage =
                    attacker.infernoCurrentDps()
                            * (attacker.stats.hitIntervalTicks() * TICK_SECONDS);
        } else if (charged) {
            damage = attacker.stats.damage() * ClashCard.PRINCE_CHARGE_DAMAGE_MULTIPLIER;
            attacker.resetCharge();
        } else {
            damage = attacker.stats.damage();
            if (attacker.card == ClashCard.PRINCE) {
                attacker.resetCharge();
            }
        }

        double splash = attacker.stats.splashRadius();
        if (splash > 0.0) {
            double centerX = attacker.card == ClashCard.VALKYRIE ? attacker.x : target.x();
            double centerZ = attacker.card == ClashCard.VALKYRIE ? attacker.z : target.z();
            applySplashDamage(attacker, centerX, centerZ, splash, damage, events);
        } else if (target.unit() != null) {
            double applied = target.unit().applyDamage(damage);
            if (applied > 0.0) {
                events.onUnitDamaged(target.unit(), applied);
            }
        } else if (target.tower() != null) {
            applyTowerDamage(target.tower().slot(), damage, events);
        }

        attacker.attackCooldownTicks = Math.max(1, attacker.stats.hitIntervalTicks());
        int infernoStage = attacker.card == ClashCard.INFERNO_TOWER ? attacker.infernoStage() : 0;
        events.onUnitAttacked(
                attacker,
                target.x(),
                target.y(),
                target.z(),
                attacker.stats.range() > RANGED_THRESHOLD,
                charged,
                infernoStage);
    }

    private void applySplashDamage(
            ClashUnit attacker,
            double centerX,
            double centerZ,
            double splashRadius,
            double damage,
            Events events) {
        for (ClashUnit candidate : units) {
            if (!canTargetUnit(attacker, candidate)) {
                continue;
            }
            if (Math.hypot(candidate.x - centerX, candidate.z - centerZ)
                    <= splashRadius + candidate.radius) {
                double applied = candidate.applyDamage(damage);
                if (applied > 0.0) {
                    events.onUnitDamaged(candidate, applied);
                }
            }
        }
        for (ClashMatchState.TowerState tower : matchState.aliveTowers(attacker.team.opposite())) {
            if (Math.hypot(tower.x() - centerX, tower.z() - centerZ)
                    <= splashRadius + tower.radius()) {
                applyTowerDamage(tower.slot(), damage, events);
                if (matchState.isFinished()) {
                    return;
                }
            }
        }
    }

    private void moveUnitToward(ClashUnit unit, double targetX, double targetZ, Events events) {
        ClashArena.Waypoint wp =
                ClashArena.nextWaypoint(
                        unit.x, unit.z, targetX, targetZ, unit.crossesRiverDirectly());
        double dx = wp.x() - unit.x;
        double dz = wp.z() - unit.z;
        double dist = Math.hypot(dx, dz);

        if (unit.card == ClashCard.PRINCE) {
            unit.chargeTicks = Math.min(ClashCard.PRINCE_CHARGE_TICKS, unit.chargeTicks + 1);
        }

        double speed =
                unit.stats.moveSpeed()
                        * (unit.isCharged() ? ClashCard.PRINCE_CHARGE_SPEED_MULTIPLIER : 1.0);
        double step = speed * TICK_SECONDS;
        double moveDirX = 0.0;
        double moveDirZ = 0.0;
        double moved = 0.0;
        if (dist > 1e-6) {
            moveDirX = dx / dist;
            moveDirZ = dz / dist;
            moved = Math.min(step, dist);
            unit.x += moveDirX * moved;
            unit.z += moveDirZ * moved;
            unit.faceToward(wp.x(), wp.z());
        }

        applySeparationAndBounds(unit, moveDirX, moveDirZ, moved, events);

        if (unit.flying) {
            unit.y = ClashUnit.FLYING_Y;
        } else if (unit.jumpsRiver && ClashArena.isWater(unit.x, unit.z)) {
            double norm = unit.z / ClashArena.RIVER_HALF_Z;
            unit.y = ClashUnit.GROUND_Y + Math.max(0.0, 1.5 * (1.0 - norm * norm));
        } else {
            unit.y = ClashUnit.GROUND_Y;
        }
        events.onUnitMoved(unit);
    }

    private void applySeparationAndBounds(
            ClashUnit unit, double moveDirX, double moveDirZ, double moved, Events events) {
        double pushX = 0.0;
        double pushZ = 0.0;
        boolean hasMoveDir = moved > 1e-6;
        double perpX = -moveDirZ;
        double perpZ = moveDirX;

        for (ClashUnit other : units) {
            if (other == unit || !other.isAlive() || other.flying != unit.flying) {
                continue;
            }
            double dx = unit.x - other.x;
            double dz = unit.z - other.z;
            double minDist = (unit.radius + other.radius) * 0.65;
            double dist = Math.hypot(dx, dz);
            if (dist < minDist) {
                double overlap = (minDist - dist) * 0.25;
                double nx;
                double nz;
                if (dist > 1e-4) {
                    nx = dx / dist;
                    nz = dz / dist;
                } else {
                    double angle = (unit.id * 2.399963) % (Math.PI * 2.0);
                    nx = Math.cos(angle);
                    nz = Math.sin(angle);
                }

                // When moving directly into another unit, convert head-on blocking into a lateral
                // sidestep (and gently shoulder lighter non-building troops aside) so tanks never
                // deadlock on bridges.
                if (hasMoveDir) {
                    double forwardDot = nx * moveDirX + nz * moveDirZ;
                    if (forwardDot < -0.25) {
                        double sideDot = nx * perpX + nz * perpZ;
                        double sideSign =
                                Math.abs(sideDot) > 0.15
                                        ? Math.signum(sideDot)
                                        : (((unit.id + other.id) & 1) == 0 ? 1.0 : -1.0);
                        double sidestep = overlap * 1.15;
                        pushX += perpX * sideSign * sidestep;
                        pushZ += perpZ * sideSign * sidestep;
                        if (!other.isBuilding) {
                            double otherWeight = unit.maxHp / (unit.maxHp + other.maxHp);
                            double nudge = overlap * Math.max(0.35, otherWeight);
                            other.x -= perpX * sideSign * nudge;
                            other.z -= perpZ * sideSign * nudge;
                            clampToArenaAndTowers(other, 0.0, 0.0, 0.0);
                            events.onUnitMoved(other);
                        }
                        continue;
                    }
                }

                pushX += nx * overlap;
                pushZ += nz * overlap;
            }
        }

        if (hasMoveDir) {
            double alongMove = pushX * moveDirX + pushZ * moveDirZ;
            double maxBackward = moved * 0.3;
            if (alongMove < -maxBackward) {
                double excess = -maxBackward - alongMove;
                pushX += moveDirX * excess;
                pushZ += moveDirZ * excess;
            }
        }

        unit.x += pushX;
        unit.z += pushZ;
        clampToArenaAndTowers(unit, moveDirX, moveDirZ, moved);
    }

    private void clampToArenaAndTowers(
            ClashUnit unit, double moveDirX, double moveDirZ, double moved) {
        if (!unit.flying) {
            boolean hasMoveDir = moved > 1e-6;
            double perpX = -moveDirZ;
            double perpZ = moveDirX;
            for (ClashMatchState.TowerState tower : matchState.towers()) {
                if (!tower.alive()) {
                    continue;
                }
                double dx = unit.x - tower.x();
                double dz = unit.z - tower.z();
                double minDist = tower.radius() + unit.radius * 0.5;
                double dist = Math.hypot(dx, dz);
                if (dist < minDist) {
                    double nx;
                    double nz;
                    if (dist > 1e-4) {
                        nx = dx / dist;
                        nz = dz / dist;
                    } else {
                        nx = 0.0;
                        nz = -tower.team().sign();
                    }
                    unit.x = tower.x() + nx * minDist;
                    unit.z = tower.z() + nz * minDist;

                    // Slide tangentially around intact towers so troops deployed directly behind a
                    // tower route smoothly around it instead of stalling head-on.
                    if (hasMoveDir && (nx * moveDirX + nz * moveDirZ) < -0.35) {
                        double sideDot = nx * perpX + nz * perpZ;
                        double sideSign;
                        if (Math.abs(sideDot) > 0.1) {
                            sideSign = Math.signum(sideDot);
                        } else {
                            // Prefer sliding toward the center of the arena (x = 0).
                            double toCenterDot = -tower.x() * perpX;
                            sideSign =
                                    Math.abs(toCenterDot) > 1e-4 ? Math.signum(toCenterDot) : 1.0;
                        }
                        unit.x += perpX * sideSign * moved;
                        unit.z += perpZ * sideSign * moved;
                        double sdx = unit.x - tower.x();
                        double sdz = unit.z - tower.z();
                        double sdist = Math.hypot(sdx, sdz);
                        if (sdist > 1e-4 && sdist < minDist) {
                            unit.x = tower.x() + (sdx / sdist) * minDist;
                            unit.z = tower.z() + (sdz / sdist) * minDist;
                        }
                    }
                }
            }
        }

        unit.x =
                Math.clamp(
                        unit.x,
                        -ClashMatchState.HALF_X + BOUND_MARGIN,
                        ClashMatchState.HALF_X - BOUND_MARGIN);
        unit.z =
                Math.clamp(
                        unit.z,
                        -ClashMatchState.HALF_Z + BOUND_MARGIN,
                        ClashMatchState.HALF_Z - BOUND_MARGIN);

        if (!unit.crossesRiverDirectly() && ClashArena.isWater(unit.x, unit.z)) {
            double nearestBridge = ClashArena.nearestBridgeX(unit.x);
            if (Math.abs(unit.x - nearestBridge) <= ClashArena.BRIDGE_HALF_WIDTH + 0.6) {
                unit.x =
                        Math.clamp(
                                unit.x,
                                nearestBridge - ClashArena.BRIDGE_HALF_WIDTH + 0.3,
                                nearestBridge + ClashArena.BRIDGE_HALF_WIDTH - 0.3);
            } else {
                unit.z =
                        unit.z < 0.0
                                ? -ClashArena.RIVER_HALF_Z - 0.2
                                : ClashArena.RIVER_HALF_Z + 0.2;
            }
        }
    }

    private void updateTowers(Events events) {
        for (ClashMatchState.TowerSlot slot : ClashMatchState.TowerSlot.values()) {
            int cooldown = towerCooldowns.getOrDefault(slot, 0);
            if (cooldown > 0) {
                towerCooldowns.put(slot, cooldown - 1);
            }
            int freeze = towerFreezeTicks.getOrDefault(slot, 0);
            if (freeze > 0) {
                towerFreezeTicks.put(slot, freeze - 1);
            }
            int stun = towerStunTicks.getOrDefault(slot, 0);
            if (stun > 0) {
                towerStunTicks.put(slot, stun - 1);
            }

            ClashMatchState.TowerState tower = matchState.tower(slot);
            if (!tower.active() || freeze > 0 || stun > 0) {
                continue;
            }

            ClashUnit target = findTowerTarget(slot, tower);
            if (target == null) {
                towerTargetUnitIds.put(slot, -1);
                continue;
            }
            towerTargetUnitIds.put(slot, target.id);

            if (towerCooldowns.getOrDefault(slot, 0) <= 0) {
                double applied = target.applyDamage(slot.attackDamage());
                towerCooldowns.put(slot, slot.hitIntervalTicks());
                events.onTowerShot(
                        slot, target.x, target.y + (target.flying ? 0.4 : 0.9), target.z);
                if (applied > 0.0) {
                    events.onUnitDamaged(target, applied);
                }
            }
        }
    }

    private ClashUnit findTowerTarget(
            ClashMatchState.TowerSlot slot, ClashMatchState.TowerState tower) {
        int lockedId = towerTargetUnitIds.getOrDefault(slot, -1);
        if (lockedId >= 0) {
            ClashUnit locked = unitById(lockedId);
            if (locked != null
                    && locked.isAlive()
                    && locked.team != tower.team()
                    && Math.hypot(locked.x - tower.x(), locked.z - tower.z()) - locked.radius
                            <= ClashMatchState.TOWER_RANGE) {
                return locked;
            }
        }

        ClashUnit best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (ClashUnit candidate : units) {
            if (!candidate.isAlive() || candidate.team == tower.team()) {
                continue;
            }
            double dist =
                    Math.max(
                            0.0,
                            Math.hypot(candidate.x - tower.x(), candidate.z - tower.z())
                                    - candidate.radius);
            if (dist <= ClashMatchState.TOWER_RANGE && dist < bestDist) {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    private void applyTowerDamage(ClashMatchState.TowerSlot slot, double amount, Events events) {
        ClashMatchState.DamageResult result = matchState.damageTower(slot, amount);
        if (result.appliedDamage() > 0.0) {
            events.onTowerDamaged(slot, result);
        }
        if (result.kingActivated()) {
            events.onKingActivated(slot.team());
        }
        if (result.towerDestroyed()) {
            events.onTowerDestroyed(slot, result);
        }
        if (result.matchFinished()) {
            events.onMatchFinished(result.winner());
        }
    }

    private void cleanupDeadUnits(List<ClashUnit> spawnedThisTick, Events events) {
        Iterator<ClashUnit> it = units.iterator();
        while (it.hasNext()) {
            ClashUnit unit = it.next();
            if (unit.isAlive()) {
                continue;
            }
            it.remove();
            events.onUnitDied(unit);
            if (unit.isBuilding && unit.card == ClashCard.TOMBSTONE) {
                int deathCount = ClashCard.TOMBSTONE_DEATH_SPAWN_COUNT;
                for (int i = 0; i < deathCount; i++) {
                    double angle = (2.0 * Math.PI * i) / deathCount;
                    double sx = unit.x + Math.cos(angle) * 0.9;
                    double sz = unit.z + Math.sin(angle) * 0.9;
                    double[] pos = sanitizeSpawnPosition(sx, sz, unit.x, unit.z, false, 0.45);
                    spawnedThisTick.add(
                            ClashUnit.spawnedSkeleton(nextUnitId++, unit.team, pos[0], pos[1], 0));
                }
            }
        }
    }

    private void flushSpawned(List<ClashUnit> spawnedThisTick, Events events) {
        for (ClashUnit spawned : spawnedThisTick) {
            units.add(spawned);
            events.onUnitSpawned(spawned);
        }
        spawnedThisTick.clear();
    }

    private double[] sanitizeSpawnPosition(
            double x, double z, double fallbackX, double fallbackZ, boolean flying, double radius) {
        double sx =
                Math.clamp(
                        x,
                        -ClashMatchState.HALF_X + BOUND_MARGIN,
                        ClashMatchState.HALF_X - BOUND_MARGIN);
        double sz =
                Math.clamp(
                        z,
                        -ClashMatchState.HALF_Z + BOUND_MARGIN,
                        ClashMatchState.HALF_Z - BOUND_MARGIN);

        if (!flying && ClashArena.isWater(sx, sz)) {
            sz = fallbackZ;
            if (ClashArena.isWater(sx, sz)) {
                sx = fallbackX;
            }
        }

        if (!flying) {
            for (ClashMatchState.TowerState tower : matchState.towers()) {
                if (!tower.alive()) {
                    continue;
                }
                double dx = sx - tower.x();
                double dz = sz - tower.z();
                double minDist = tower.radius() + radius * 0.5;
                double dist = Math.hypot(dx, dz);
                if (dist < minDist) {
                    if (dist > 1e-4) {
                        sx = tower.x() + (dx / dist) * minDist;
                        sz = tower.z() + (dz / dist) * minDist;
                    } else {
                        sz = tower.z() - tower.team().sign() * minDist;
                    }
                }
            }
        }

        sx =
                Math.clamp(
                        sx,
                        -ClashMatchState.HALF_X + BOUND_MARGIN,
                        ClashMatchState.HALF_X - BOUND_MARGIN);
        sz =
                Math.clamp(
                        sz,
                        -ClashMatchState.HALF_Z + BOUND_MARGIN,
                        ClashMatchState.HALF_Z - BOUND_MARGIN);
        return new double[] {sx, sz};
    }

    private static double[][] formationOffsets(int count, ClashTeam team) {
        if (count <= 1) {
            return new double[][] {{0.0, 0.0}};
        }
        if (count == 2) {
            return new double[][] {{-0.9, 0.0}, {0.9, 0.0}};
        }
        if (count == 3) {
            double front = -0.75 * team.sign();
            double back = 0.6 * team.sign();
            return new double[][] {{0.0, front}, {-0.95, back}, {0.95, back}};
        }
        if (count == 8) {
            double[][] offsets = new double[8][2];
            offsets[0] = new double[] {-0.55, 0.0};
            offsets[1] = new double[] {0.55, 0.0};
            for (int i = 0; i < 6; i++) {
                double angle = (2.0 * Math.PI * i) / 6.0;
                offsets[i + 2] = new double[] {Math.cos(angle) * 1.65, Math.sin(angle) * 1.65};
            }
            return offsets;
        }
        double[][] offsets = new double[count][2];
        for (int i = 0; i < count; i++) {
            double angle = (2.0 * Math.PI * i) / count;
            offsets[i] = new double[] {Math.cos(angle) * 1.4, Math.sin(angle) * 1.4};
        }
        return offsets;
    }
}
