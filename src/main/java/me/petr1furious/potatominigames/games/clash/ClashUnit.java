package me.petr1furious.potatominigames.games.clash;

import java.util.Objects;

/**
 * Pure simulation state for an active troop or building on the Clash Royale arena. Holds no live
 * Bukkit entity references so {@link ClashSimulation} can run deterministically headless.
 */
final class ClashUnit {
    static final int DEFAULT_DEPLOY_TICKS = 10;
    static final double GROUND_Y = ClashArena.FLOOR_Y + 1.0;
    static final double FLYING_Y_OFFSET = 3.5;
    static final double FLYING_Y = GROUND_Y + FLYING_Y_OFFSET;

    static final int INFERNO_STAGE2_TICKS = 20;
    static final int INFERNO_STAGE3_TICKS = 40;

    final int id;
    final ClashTeam team;
    final ClashCard card;
    final ClashCard.UnitStats stats;
    final boolean isBuilding;
    final boolean flying;
    final boolean jumpsRiver;
    final double radius;
    final double maxHp;
    final int maxLifetimeTicks;

    double x;
    double y;
    double z;
    float yaw;
    double hp;
    int deployTicksRemaining;
    int attackCooldownTicks;
    int stunTicks;
    int freezeTicks;
    int lifetimeTicksRemaining;
    int chargeTicks;
    int infernoRampTicks;
    int infernoTargetUnitId = -1;
    ClashMatchState.TowerSlot infernoTargetTower;
    int spawnerTicks;

    ClashUnit(
            int id,
            ClashTeam team,
            ClashCard card,
            ClashCard.UnitStats stats,
            boolean isBuilding,
            double x,
            double z,
            int deployTicksRemaining) {
        this.id = id;
        this.team = Objects.requireNonNull(team, "team");
        this.card = Objects.requireNonNull(card, "card");
        this.stats = Objects.requireNonNull(stats, "stats");
        this.isBuilding = isBuilding;
        this.flying = stats.flying();
        this.jumpsRiver = stats.jumpsRiver();
        this.radius = computeRadius(card, isBuilding, stats);
        this.maxHp = Math.max(1.0, stats.hp());
        this.hp = this.maxHp;
        this.x = x;
        this.y = this.flying ? FLYING_Y : GROUND_Y;
        this.z = z;
        this.yaw = team == ClashTeam.BLUE ? 0.0f : 180.0f;
        this.deployTicksRemaining = Math.max(0, deployTicksRemaining);
        this.maxLifetimeTicks = isBuilding ? Math.max(1, card.lifetimeSeconds() * 10) : 0;
        this.lifetimeTicksRemaining = this.maxLifetimeTicks;
    }

    static ClashUnit forCard(int id, ClashTeam team, ClashCard card, double x, double z) {
        Objects.requireNonNull(card, "card");
        return new ClashUnit(
                id, team, card, card.unitStats(), card.isBuilding(), x, z, DEFAULT_DEPLOY_TICKS);
    }

    static ClashUnit spawnedSkeleton(int id, ClashTeam team, double x, double z, int deployTicks) {
        return new ClashUnit(
                id,
                team,
                ClashCard.SKELETON_ARMY,
                ClashCard.SKELETON_STATS,
                false,
                x,
                z,
                deployTicks);
    }

    static ClashUnit spawnedGoblin(int id, ClashTeam team, double x, double z, int deployTicks) {
        return new ClashUnit(
                id,
                team,
                ClashCard.GOBLIN_BARREL,
                ClashCard.GOBLIN_STATS,
                false,
                x,
                z,
                deployTicks);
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

    ClashCard.UnitStats stats() {
        return stats;
    }

    boolean isBuilding() {
        return isBuilding;
    }

    boolean isFlying() {
        return flying;
    }

    boolean jumpsRiver() {
        return jumpsRiver;
    }

    boolean crossesRiverDirectly() {
        return flying || jumpsRiver;
    }

    boolean isGoblin() {
        return card == ClashCard.GOBLIN_BARREL && !isBuilding;
    }

    double radius() {
        return radius;
    }

    double x() {
        return x;
    }

    double y() {
        return y;
    }

    double z() {
        return z;
    }

    float yaw() {
        return yaw;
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

    boolean isAlive() {
        return hp > 1e-9;
    }

    int deployTicksRemaining() {
        return deployTicksRemaining;
    }

    boolean isDeploying() {
        return deployTicksRemaining > 0;
    }

    int attackCooldownTicks() {
        return attackCooldownTicks;
    }

    int stunTicks() {
        return stunTicks;
    }

    boolean isStunned() {
        return stunTicks > 0;
    }

    int freezeTicks() {
        return freezeTicks;
    }

    boolean isFrozen() {
        return freezeTicks > 0;
    }

    int lifetimeTicksRemaining() {
        return lifetimeTicksRemaining;
    }

    int maxLifetimeTicks() {
        return maxLifetimeTicks;
    }

    int chargeTicks() {
        return chargeTicks;
    }

    boolean isCharged() {
        return card == ClashCard.PRINCE && chargeTicks >= ClashCard.PRINCE_CHARGE_TICKS;
    }

    int infernoRampTicks() {
        return infernoRampTicks;
    }

    int infernoStage() {
        if (infernoRampTicks >= INFERNO_STAGE3_TICKS) {
            return 3;
        }
        if (infernoRampTicks >= INFERNO_STAGE2_TICKS) {
            return 2;
        }
        return 1;
    }

    double infernoCurrentDps() {
        return switch (infernoStage()) {
            case 3 -> ClashCard.INFERNO_STAGE3_DPS;
            case 2 -> ClashCard.INFERNO_STAGE2_DPS;
            default -> ClashCard.INFERNO_STAGE1_DPS;
        };
    }

    int spawnerTicks() {
        return spawnerTicks;
    }

    double applyDamage(double amount) {
        if (!Double.isFinite(amount) || amount <= 0.0 || !isAlive()) {
            return 0.0;
        }
        double applied = Math.min(hp, amount);
        hp = Math.max(0.0, hp - applied);
        if (hp <= 1e-9) {
            hp = 0.0;
        }
        return applied;
    }

    void resetCharge() {
        chargeTicks = 0;
    }

    void resetInfernoRamp() {
        infernoRampTicks = 0;
        infernoTargetUnitId = -1;
        infernoTargetTower = null;
    }

    void applyStun(int ticks) {
        if (ticks <= 0) {
            return;
        }
        stunTicks = Math.max(stunTicks, ticks);
        resetCharge();
        resetInfernoRamp();
    }

    void applyFreeze(int ticks) {
        if (ticks <= 0) {
            return;
        }
        freezeTicks = Math.max(freezeTicks, ticks);
    }

    void faceToward(double targetX, double targetZ) {
        double dx = targetX - x;
        double dz = targetZ - z;
        if (dx * dx + dz * dz > 1e-8) {
            this.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        }
    }

    ClashBot.Threat toThreat() {
        return new ClashBot.Threat(team, card, x, z, hp, flying, isBuilding);
    }

    private static double computeRadius(
            ClashCard card, boolean isBuilding, ClashCard.UnitStats stats) {
        if (isBuilding) {
            return 1.35;
        }
        if (card == ClashCard.GIANT) {
            return 0.95;
        }
        if (card == ClashCard.SKELETON_ARMY
                || card == ClashCard.GOBLIN_BARREL
                || card == ClashCard.MINIONS
                || card == ClashCard.ARCHERS) {
            return 0.45;
        }
        if (stats.hp() >= 1400.0) {
            return 0.75;
        }
        return 0.6;
    }
}
